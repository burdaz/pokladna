package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.SqlDriver
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.format.EetFormat
import cz.ok3nko.eet.xml.EetXml
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.NovaPolozka
import cz.ok3nko.pokladna.core.model.UcelCisla
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.rada.Prideleni
import kotlinx.coroutines.withContext
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

// Pomůcky testů prodeje (docs/25 kap. 11). Pokladna se v PR 5a nastavuje fixturou (volba Z = PR 5b).

/**
 * Otevře DB připravenou k prodeji: pokladna se Z ([z]), v PRODUKCI značka = instalace (krok 7 bez rozhodnutí)
 * a čas FS v trezoru (pravidlo 6 `OVERIT_DATUM` jinak vyžaduje potvrzení data u prázdné evidence).
 */
internal suspend fun Otevirac.prodejni(
    prostredi: EetEnvironment = EetEnvironment.PLAYGROUND,
    z: Int = if (prostredi == EetEnvironment.PRODUKCE) 1 else 0,
    casFs: Boolean = true,
    haky: HakyOtevreni = HakyOtevreni(),
    priprava: (TestDb) -> Unit = {},
): PokladnaCore {
    if (prostredi == EetEnvironment.PRODUKCE) {
        val inst = pripravProdukci(adresar) { t ->
            t.pokladna(z)
            priprava(t)
        }
        trezor.znacka = Trezor.Nalezeno(inst)
        if (casFs) trezor.casyFs[prostredi] = hodiny.cas - 60
        return prod(haky = haky)
    }
    pripravDb(adresar, prostredi) { t ->
        t.pokladna(z)
        priprava(t)
    }
    return ok(prostredi, haky = haky)
}

/** Přidělení přímo přes [PokladnaCore.prideleniCisla] (bez služby) na zápisovém dispečeru. */
internal suspend fun PokladnaCore.pridel(ucel: UcelCisla = UcelCisla.HOTOVE): Prideleni {
    stavRady.nactiJednou() // jako služba: stav řady a čas FS před transakcí (jen PRODUKCE)
    return withContext(zapis.dispatcher) { zapis.zapisovaTransakce { with(prideleniCisla) { prideleni(ucel) } } }
}

internal fun pol(nazev: String = "Káva", m: Long = 1000, cena: Long = 4_500, celkem: Long = cena * m / 1000) =
    NovaPolozka(nazev, m, Halere(cena), Halere(celkem))

internal fun h(x: Long) = Halere(x)

internal fun <T> ProdejVysledek<T>.ok(): T = assertIs<ProdejVysledek.Ok<T>>(this, "$this").hodnota

/**
 * Invariant řady a evidence (docs/25 kap. 11) po každém testu prodeje: `count = posledni`, nejvýš jedno
 * `REZERVOVANO`, tržba ↔ číslo (účel, čas, částky), `data_xml` = sloupce (bajtově `EetXml.dataElement`).
 */
internal fun overInvariantRady(d: SqlDriver) {
    assertEquals(
        emptyList(),
        d.radky(
            "SELECT r.rok, r.zarizeni, r.posledni, (SELECT count(*) FROM cislo_dokladu c " +
                "WHERE c.rok = r.rok AND c.zarizeni = r.zarizeni) AS n FROM ciselna_rada r WHERE n != r.posledni",
            4,
        ),
        "count(cislo_dokladu) != posledni",
    )
    assertTrue(d.dotazLong("SELECT count(*) FROM cislo_dokladu WHERE stav = 'REZERVOVANO'")!! <= 1)
    val nesoulad = d.radky(
        "SELECT t.id FROM trzba t JOIN cislo_dokladu c ON c.porad_cis = t.porad_cis " +
            "LEFT JOIN rezervace_qr r ON r.porad_cis = c.porad_cis WHERE c.stav != 'POUZITO' " +
            "OR (t.typ = 'PRODEJ' AND c.ucel NOT IN ('HOTOVE', 'QR')) OR (t.typ = 'STORNO' AND c.ucel != 'STORNO') " +
            "OR (c.ucel IN ('HOTOVE', 'STORNO') AND c.pridelen != t.dat_trzby) " +
            "OR (c.ucel = 'QR' AND (c.uzavren != t.dat_trzby OR r.celkem != t.celk_trzba " +
            "OR r.castka_qr != t.castka_qr))",
        1,
    )
    assertEquals(emptyList(), nesoulad, "tržba neodpovídá číslu")
    val trzby = d.radky(
        "SELECT eic_popl, id_jednotky, id_pokl, porad_cis, dat_trzby, celk_trzba, data_xml FROM trzba",
        7,
    )
    for (r in trzby) {
        val s = r.split('|')
        val ocekavano = EetXml.dataElement(
            mapOf(
                "eic_popl" to s[0],
                "id_jednotky" to s[1],
                "id_pokl" to s[2],
                "porad_cis" to s[3],
                "dat_trzby" to EetFormat.dateTime(s[4].toLong()),
                "celk_trzba" to EetFormat.amount(s[5].toLong()),
            ),
        )
        assertEquals(ocekavano, s[6], "data_xml ≠ sloupce")
    }
}
