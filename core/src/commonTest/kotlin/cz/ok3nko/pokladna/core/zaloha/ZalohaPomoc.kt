package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.UlozisteDb
import cz.ok3nko.pokladna.core.db.NazevSouboru
import cz.ok3nko.pokladna.core.db.STARSI
import cz.ok3nko.pokladna.core.db.SouborDb
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.pripravDb
import cz.ok3nko.pokladna.core.model.StavCisla
import cz.ok3nko.pokladna.core.model.StavPokusu
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.model.UcelCisla
import cz.ok3nko.pokladna.core.uctenka.KanalUctenky
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

// Pomůcky testů zálohy (docs/41 kap. 4.1, 8.3).

/** Obsah DB [n] v úložišti [u]; viz [ObsahDb.precti]. */
internal fun precti(u: UlozisteDb, n: NazevSouboru): ObsahDb = ObsahDb.precti(u, n)

/** Úložiště nad novým adresářem s rozbalenou DB ze ZIPu [zip] jako `pokladna-<p>.db`; vrací úložiště a adresář. */
internal fun rozbalDoAdresare(u: UlozisteDb, zip: ByteArray, p: EetEnvironment): Pair<UlozisteDb, String> {
    val adresar = platforma.novyAdresar()
    platforma.zapis("$adresar/${SouborDb(p).nazev}", u.baleni.rozbalDb(zip))
    return platforma.uloziste(adresar) to adresar
}

/** `Ok` z [PokladnaCore.zaloha], na platformě bez balení (iOS) `null` (test se přeskočí). */
internal suspend fun PokladnaCore.vytvorNeboNull(): VytvorenaZaloha? {
    val v = zaloha.vytvor()
    if (v is ZalohaVysledek.Nepodporovano) return null
    return assertIs<ZalohaVysledek.Ok<VytvorenaZaloha>>(v).hodnota
}

/** Soubory snímku zálohy v adresáři [adresar] (musí být prázdné po každé záloze). */
internal fun zbytkySnimku(adresar: String, prostredi: EetEnvironment): List<String> =
    platforma.vypis(adresar).filter { it.startsWith("${SouborDb(prostredi).nazev}.zaloha") }.sorted()

/**
 * Řádky ve všech 18 tabulkách schématu v1 (kap. 4.1): `CEKA`, `POTVRZENA`, `ODMITNUTA`, propadlé číslo, otevřená
 * rezervace, storno, ukončený pokus s varováním; vydání účtenky, uzávěrka, export roku, nastavení, prodejce, předvolba.
 * Běžící pokus (`PROBIHA`) přidá test po otevření (krok 8 otevření ho jinak převede).
 */
internal fun naplnVsechnyTabulky(t: TestDb): Long {
    t.pokladna()
    t.vloz("prodejce", t.prodejceRadek())
    t.certifikat()
    val predvolba = t.predvolba()
    // první tržba = jediná uzávěrka (součty odpovídají jedné tržbě 10 000)
    val potvrzena = t.trzba()
    t.polozka(potvrzena, predvolbaId = predvolba)
    t.potvrd(potvrzena)
    t.db.vydanaUctenkaQueries.vlozit(potvrzena, 1, KanalUctenky.DISPLEJ, t.cas, null)
    t.db.vydanaUctenkaQueries.vlozit(potvrzena, 2, KanalUctenky.PDF, t.cas, null)
    t.db.uzaverkaQueries.vlozit(
        t.cas, 0, potvrzena, t.cas, t.cas, 1, 0, 10_000, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, null, 0, 10_000, 1,
    )
    val ceka = t.trzba()
    t.polozka(ceka)
    val pokus = t.pokus(ceka)
    t.varovani(pokus)
    t.ukonci(pokus, StavPokusu.NEDORUCENO, t.vychoziDuvod(StavPokusu.NEDORUCENO))
    val odmitnuta = t.trzba()
    t.polozka(odmitnuta)
    t.odmitni(odmitnuta)
    t.storno(potvrzena, -5000)
    t.cislo(UcelCisla.QR, StavCisla.PROPADLO)
    t.rezervace(predvolbaId = predvolba)
    t.udalost(TypUdalosti.RESTART_RADY)
    t.db.exportQueries.vlozit(STARSI.toLong(), 1, ceka, 0, 0, 0, t.cas)
    t.sql("UPDATE export_dat SET otisk_sha256 = '${"0a".repeat(32)}'")
    t.db.konfiguraceQueries.ulozitNastaveni("qr.okamzita", "1")
    return ceka
}

/** Počet tabulek schématu v1 s aspoň jedním řádkem; test pokrytí (nová tabulka bez řádků musí shodit test). */
internal fun assertVsechnyTabulkyMajiRadky(o: ObsahDb, ocekavano: Int = TABULEK_V1) {
    val prazdne = o.tabulky.filterValues { it.isEmpty() }.keys
    assertEquals(emptySet(), prazdne, "tabulky bez řádků ve zdrojové DB (nepokryté testem): $prazdne")
    assertTrue(o.tabulky.size >= ocekavano, "tabulek ${o.tabulky.size} < $ocekavano")
}

internal const val TABULEK_V1 = 18

/** Připraví DB s naplněnými tabulkami v [adresar]; vrací id čekající tržby. */
internal fun pripravNaplnenou(adresar: String, prostredi: EetEnvironment = EetEnvironment.PLAYGROUND): Long {
    var ceka = 0L
    pripravDb(adresar, prostredi) { t -> ceka = naplnVsechnyTabulky(t) }
    return ceka
}
