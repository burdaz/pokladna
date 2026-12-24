package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.OdpovediVolby
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.UlozisteDb
import cz.ok3nko.pokladna.core.Zalozeni
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.PROD
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.instalaceDb
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.prod
import cz.ok3nko.pokladna.core.db.prodejni
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.db.volba
import cz.ok3nko.pokladna.core.platform.FakeHodiny
import cz.ok3nko.pokladna.core.platform.FakeTrezor
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

// Pomůcky testů obnovy (docs/43 kap. 2.3–2.6, 6.2): stav telefonu po restartu, starý a nový telefon PRODUKCE.

/** Co je v telefonu: Data tržeb (`porad_cis|data_xml`), počet auditů obnovy a instalace. */
internal class StavTelefonu(val data: List<String>, val obnov: Long, val instalace: String)

/** Data všech tržeb v pořadí id. */
internal fun PokladnaCore.dataTrzeb(): List<String> =
    driver.radky("SELECT porad_cis, data_xml FROM trzba ORDER BY id", 2)

/** Všechna čísla dokladu, která kdy tato evidence přidělila. */
internal fun PokladnaCore.cisla(): List<String> = driver.radky("SELECT porad_cis FROM cislo_dokladu ORDER BY rowid", 1)

internal fun PokladnaCore.stavTelefonu(): StavTelefonu {
    val obnov = driver.dotazLong("SELECT count(*) FROM udalost WHERE typ = 'OBNOVA_ZALOHY'")!!
    return StavTelefonu(dataTrzeb(), obnov, instalaceDb())
}

/**
 * Restart aplikace: otevře existující DB (nezakládá) a zase ji zavře; `null` = DB není (onboarding). Jiný výsledek
 * otevření = pokladna, která nejde otevřít, a test selže.
 */
internal suspend fun restart(
    adresar: String,
    cas: Long,
    prostredi: EetEnvironment = EetEnvironment.PLAYGROUND,
    popis: String = "",
): StavTelefonu? = when (val v = Otevirac(adresar, FakeHodiny(cas)).otevri(prostredi, zalozeni = Zalozeni.NEZAKLADAT)) {
    is OtevreniVysledek.Ok -> v.core.stavTelefonu().also { v.core.zavri() }
    is OtevreniVysledek.Chybi -> null
    else -> error("$popis: pokladna nejde otevřít: $v")
}

internal fun obnovaNad(
    u: UlozisteDb,
    cas: Long,
    prostredi: EetEnvironment = EetEnvironment.PLAYGROUND,
    hak: (String) -> Unit = {},
) = ObnovaZalohyDb(u, prostredi, FakeHodiny(cas), 0, null, hakVymeny = hak)

/** Náhled (a kladná odpověď na otázku o čase telefonu, je-li potřeba). */
internal suspend fun ObnovaZalohy.nahled(zip: ByteArray): NahledObnovy {
    val v = nacti(zip)
    val n = assertIs<ObnovaVysledek.Ok<NahledObnovy>>(v, "náhled: ${kodVysledku(v)}").hodnota
    if (n.casTelefonuDoUvahy) assertIs<ObnovaVysledek.Ok<Unit>>(potvrdCasTelefonu(n.token))
    return n
}

/** Celá obnova od načtení po výměnu, musí uspět; vrací náhled. */
internal suspend fun obnovOk(
    adresar: String,
    cas: Long,
    zip: ByteArray,
    prostredi: EetEnvironment = EetEnvironment.PLAYGROUND,
): NahledObnovy {
    val o = obnovaNad(platforma.uloziste(adresar), cas, prostredi)
    val n = o.nahled(zip)
    val v = o.obnov(n.token)
    assertIs<ObnovaVysledek.Ok<VysledekObnovy>>(v, "obnova: ${kodVysledku(v)} ${(v as? ObnovaVysledek.Chyba)?.typ}")
    return n
}

/** Starý telefon PRODUKCE po zavření: záloha, hodiny, přidělená čísla, instalace, alias certifikátu, Data tržeb. */
internal class StaryTelefon(
    val zip: ByteArray,
    val hodiny: FakeHodiny,
    val cisla: List<String>,
    val instalace: String,
    val alias: String,
    val data: List<String>,
)

/**
 * Starý telefon PRODUKCE (Z = 1): [prodeju] prodejů skutečnou službou (stav řady jde i do trezoru), pak záloha.
 * [stavy] = další položky trezoru (např. Z ze ztracené DB). `null` na platformě bez balení.
 */
internal suspend fun staryTelefon(
    adresar: String,
    prodeju: Int = 3,
    stavy: List<StavRady> = emptyList(),
    trezorPriZaloze: (FakeTrezor) -> Unit = {},
    priprava: (TestDb) -> Unit = {},
    provoz: suspend PokladnaCore.(FakeHodiny) -> Unit = {},
): StaryTelefon? {
    val o = Otevirac(adresar)
    o.trezor.stavy[PROD] = stavy.toMutableList()
    val c = o.prodejni(PROD) { t ->
        vlozCertifikat(t)
        priprava(t)
    }
    repeat(prodeju) {
        c.prodejPoPotvrzeni("starý telefon")
        o.hodiny.posun(60)
    }
    c.provoz(o.hodiny)
    trezorPriZaloze(o.trezor)
    val z = c.vytvorNeboNull()
    val alias = checkNotNull(c.driver.radky("SELECT alias FROM certifikat WHERE aktivni = 1", 1).singleOrNull())
    val t = z?.let { StaryTelefon(it.bajty, o.hodiny, c.cisla(), c.instalaceDb(), alias, c.dataTrzeb()) }
    c.zavri()
    return t
}

/** Prodej hotově; čas, který jde potvrdit, se potvrdí (nejvýš 3×). Vrací číslo účtenky. */
internal suspend fun PokladnaCore.prodejPoPotvrzeni(popis: String): String {
    var p = prodej.prodejHotove(listOf(pol()), h(4_500))
    var pokusu = 0
    while (p is ProdejVysledek.NeverohodnyCas && pokusu++ < 3) {
        val token = assertNotNull(p.potvrzeni, "$popis: čas (${p.duvod}) nejde potvrdit, pokladna nemůže prodávat")
        prodej.potvrdCasTelefonu(token)
        p = prodej.prodejHotove(listOf(pol()), h(4_500))
    }
    return assertIs<ProdejVysledek.Ok<*>>(p, "$popis: $p").let { (p as ProdejVysledek.Ok).hodnota.poradCis }
}

/** Volba nového Z po obnově; neúplnou volbu potvrdí. [z] = výběr z volných. Vrací zvolené Z. */
internal suspend fun PokladnaCore.zvolPoObnove(popis: String, z: (List<Int>) -> Int = { it.first() }): Int {
    val r = assertNotNull(rozhodnutiZarizeni.value, "$popis: po obnově chybí rozhodnutí")
    assertEquals(DuvodRozhodnuti.OBNOVA, r.duvod, popis)
    val v = volba(r)
    val nove = z(v.volnaZ)
    var zm = zvolZ(v, nove, "MOBIL-NEW$nove", OdpovediVolby(null, false))
    if (zm is ZmenaZVysledek.VyzadujePotvrzeni) zm = zvolZ(v, nove, "MOBIL-NEW$nove", OdpovediVolby(null, true))
    assertIs<ZmenaZVysledek.Zmeneno>(zm, "$popis: $zm")
    return nove
}

/** Nový telefon PRODUKCE bez DB s vlastním trezorem. */
internal fun novyTelefonProdukce(cas: Long, trezor: FakeTrezor = FakeTrezor(produkcni = true)) =
    Otevirac(platforma.novyAdresar(), FakeHodiny(cas), trezor)

/** Obnova do [Otevirac.adresar] a otevření PRODUKCE. */
internal suspend fun Otevirac.obnovAOtevri(zip: ByteArray): PokladnaCore {
    obnovOk(adresar, hodiny.cas, zip, PROD)
    return prod(zalozeni = Zalozeni.NEZAKLADAT)
}

/** Značka, kterou má trezor právě zapsanou. */
internal fun FakeTrezor.znackaProd(): String? = (znackaInstalace(PROD) as? Trezor.Nalezeno)?.hodnota
