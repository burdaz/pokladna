package cz.ok3nko.eet.crypto

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetEnvironment.PLAYGROUND
import cz.ok3nko.eet.api.EetEnvironment.PRODUKCE
import cz.ok3nko.eet.certifikat.OverenyCertifikat
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Algoritmus [KlicoveUloziste] (docs/31 kap. 4.1.1, 4.5) nad platformou s vnucenými poruchami (tester): pár
 * nesouhlasí bez jakéhokoli volání platformy, přechodná chyba uloženého klíče ≠ výměna, nepřechodná → řízená
 * výměna (Android API 31/32), chyby čtení, zápisu, výměny a doplnění, výjimky platformy bez obsahu, `smaz` při
 * selhání ponechá alias v `zapsaneVTomtoBehu`, podepisovač bez I/O a bez keše. Platforma deleguje na skutečnou
 * (JVM mapa, iOS Keychain simulátoru, Android AKS).
 */
internal class UlozisteKlicuPoruchyTest {

    private val pouzite = mutableListOf<String>()
    private val otevrene = mutableListOf<NactenyP12>()
    private val p = Porucha(vychoziPlatformaKlicu())
    private val uloziste = KlicoveUloziste(p)

    @AfterTest
    fun uklid() {
        pouzite.forEach { KlicoveUloziste().smaz(PLAYGROUND, it) }
        otevrene.forEach { it.close() }
    }

    private inner class Pripad(val par: TestovaciPar = TestovaciKlice.rsa()) {
        val der: ByteArray = certifikatPro(par.modul, par.exponent)
        val overeny: OverenyCertifikat = overeny(PLAYGROUND, der)
        val alias: String = overeny.alias
        val p12: NactenyP12 = NactenyP12(par.klic, der, emptyList()).also { otevrene += it }

        init {
            pouzite += alias
        }
    }

    /** Platforma s poruchami: bez nastavené poruchy deleguje; [volani] = názvy volaných metod v pořadí. */
    @Suppress("TooManyFunctions")
    private class Porucha(private val r: PlatformaKlicu) : PlatformaKlicu {
        val volani = mutableListOf<String>()
        var cti: (() -> CteniKlice)? = null
        var zapis: (() -> ZapisKlice)? = null
        var vymen: (() -> ZapisKlice)? = null
        var dopln: (() -> ZapisKlice)? = null
        var podepis: ((ByteArray) -> ByteArray)? = null
        var smaz: (() -> Boolean)? = null
        var existuje: (() -> StavAliasu)? = null
        var vyjimka: Exception? = null

        private fun <T> v(nazev: String, porucha: (() -> T)?, skutecne: () -> T): T {
            volani += nazev
            vyjimka?.let { throw it }
            return porucha?.invoke() ?: skutecne()
        }

        override fun cti(prostredi: EetEnvironment, alias: String, verejnyPkcs1: ByteArray) =
            v("cti", cti) { r.cti(prostredi, alias, verejnyPkcs1) }

        override fun zapis(
            prostredi: EetEnvironment,
            alias: String,
            klic: KlicVPameti,
            verejnyPkcs1: ByteArray,
            certifikatDer: ByteArray,
            instalace: String,
        ) = v("zapis", zapis) { r.zapis(prostredi, alias, klic, verejnyPkcs1, certifikatDer, instalace) }

        override fun vymen(
            prostredi: EetEnvironment,
            alias: String,
            klic: KlicVPameti,
            verejnyPkcs1: ByteArray,
            certifikatDer: ByteArray,
            instalace: String,
        ) = v("vymen", vymen) { r.vymen(prostredi, alias, klic, verejnyPkcs1, certifikatDer, instalace) }

        override fun dopln(
            prostredi: EetEnvironment,
            alias: String,
            verejnyPkcs1: ByteArray,
            certifikatDer: ByteArray,
            instalace: String,
        ) = v("dopln", dopln) { r.dopln(prostredi, alias, verejnyPkcs1, certifikatDer, instalace) }

        override fun podepis(prostredi: EetEnvironment, alias: String, verejnyPkcs1: ByteArray, data: ByteArray) =
            v("podepis", podepis?.let { f -> { f(data) } }) { r.podepis(prostredi, alias, verejnyPkcs1, data) }

        override fun smaz(prostredi: EetEnvironment, alias: String) = v("smaz", smaz) { r.smaz(prostredi, alias) }

        override fun existuje(prostredi: EetEnvironment, alias: String, instalace: String?) =
            v("existuje", existuje) { r.existuje(prostredi, alias, instalace) }

        override fun aktualizujInstalaci(prostredi: EetEnvironment, alias: String, instalace: String) =
            v("aktualizujInstalaci", null) { r.aktualizujInstalaci(prostredi, alias, instalace) }

        override fun seznam(prostredi: EetEnvironment) = v("seznam", null) { r.seznam(prostredi) }

        override fun ulozenyCertifikat(prostredi: EetEnvironment, alias: String) =
            v("ulozenyCertifikat", null) { r.ulozenyCertifikat(prostredi, alias) }

        override fun smazAliasSpiku() = v("smazAliasSpiku", null) { r.smazAliasSpiku() }
    }

    private fun chyba(druh: DruhChybyPodpisu, kod: Long? = null): Nothing = throw EetPodpisException(druh, kod, "test")

    /** Krok 1 (bz d1, op d5): vadný pár ani jiný typ klíče se nedostanou k platformě – nic se nečte ani nezapíše. */
    @Test
    fun vadnyParBezVolaniPlatformy() {
        val a = Pripad()
        val b = Pripad()
        assertEquals(UlozeniKlice.ParNesouhlasi, uloziste.uloz(b.overeny, p12(a.par.klic, b.der), INSTALACE))
        val poskozeny = p12(TestovaciKlice.poskozeny(a.par), a.der)
        assertEquals(UlozeniKlice.ParNesouhlasi, uloziste.uloz(a.overeny, poskozeny, INSTALACE))
        val ec = p12(TestovaciKlice.ec(), a.der)
        assertEquals(UlozeniKlice.Chyba("typKlice-verejny"), uloziste.uloz(a.overeny, ec, INSTALACE))
        // alias jiného prostředí než ověřený certifikát (chyba volajícího) → nic
        val cizi = OverenyCertifikat(PRODUKCE, a.overeny.leaf, a.alias)
        assertEquals(UlozeniKlice.Chyba("alias"), uloziste.uloz(cizi, a.p12, INSTALACE))
        assertEquals(emptyList(), p.volani)
        assertFalse(a.alias in uloziste.zapsaneVTomtoBehu())
        assertFalse(b.alias in uloziste.zapsaneVTomtoBehu())
    }

    /** Uložený klíč dočasně nedostupný (iOS −25308, Android 33+) → `Nedostupne`, žádná výměna ani zápis. */
    @Test
    fun docasneNedostupnyUlozenyKlicNeniVymena() {
        val c = Pripad()
        assertEquals(UlozeniKlice.Ulozeno(novy = true), uloziste.uloz(c.overeny, c.p12, INSTALACE))
        p.volani.clear()
        p.podepis = { chyba(DruhChybyPodpisu.KLIC_DOCASNE_NEDOSTUPNY, -25308) }
        assertEquals(UlozeniKlice.Nedostupne(-25308), uloziste.uloz(c.overeny, c.p12, INSTALACE))
        assertEquals(listOf("cti", "podepis"), p.volani)
        assertEquals(
            OvereniKlice.Chyba(DruhChybyPodpisu.KLIC_DOCASNE_NEDOSTUPNY, -25308),
            uloziste.overUlozeny(PLAYGROUND, c.alias, c.der),
        )
    }

    /**
     * Uložený klíč téhož páru nepodepisuje nepřechodnou chybou (Android API 31/32 neodliší) nebo dá neplatný podpis
     * → řízená výměna týmž párem, `Ulozeno(novy, vymenen)`, alias v `zapsaneVTomtoBehu`.
     */
    @Test
    fun neprechodnaChybaRizenaVymena() {
        for (porucha in listOf<(ByteArray) -> ByteArray>({ chyba(DruhChybyPodpisu.PODPIS) }, { ByteArray(256) })) {
            val c = Pripad()
            assertEquals(UlozeniKlice.Ulozeno(novy = true), uloziste.uloz(c.overeny, c.p12, INSTALACE))
            p.volani.clear()
            p.podepis = porucha
            assertEquals(
                UlozeniKlice.Ulozeno(novy = true, vymenen = true),
                uloziste.uloz(c.overeny, c.p12, INSTALACE),
            )
            assertEquals(listOf("cti", "podepis", "vymen"), p.volani)
            assertTrue(c.alias in uloziste.zapsaneVTomtoBehu())
            p.podepis = null
            assertEquals(OvereniKlice.Ok, uloziste.overUlozeny(PLAYGROUND, c.alias, c.der))
        }
    }

    /** Výměna selže: chyba → `Chyba("vymena")` (bez kódu platformy), zamčeno → `Nedostupne`. */
    @Test
    fun selhaniVymeny() {
        val c = Pripad()
        assertEquals(UlozeniKlice.Ulozeno(novy = true), uloziste.uloz(c.overeny, c.p12, INSTALACE))
        p.podepis = { chyba(DruhChybyPodpisu.PODPIS) }
        p.vymen = { ZapisKlice.Chyba("SecItemAdd-4") }
        assertEquals(UlozeniKlice.Chyba("vymena"), uloziste.uloz(c.overeny, c.p12, INSTALACE))
        p.vymen = { ZapisKlice.Nedostupne(-25308) }
        assertEquals(UlozeniKlice.Nedostupne(-25308), uloziste.uloz(c.overeny, c.p12, INSTALACE))
    }

    /** Chyba čtení: přechodná → `Nedostupne`, jiná → `Chyba(puvod)`; nic se nezapíše. */
    @Test
    fun chybyCteni() {
        val c = Pripad()
        p.cti = { CteniKlice.Chyba(DruhChybyPodpisu.KLIC_DOCASNE_NEDOSTUPNY, -25308, "SecItemCopyMatching") }
        assertEquals(UlozeniKlice.Nedostupne(-25308), uloziste.uloz(c.overeny, c.p12, INSTALACE))
        p.cti = { CteniKlice.Chyba(DruhChybyPodpisu.PODPIS, null, "vicePolozek") }
        assertEquals(UlozeniKlice.Chyba("vicePolozek"), uloziste.uloz(c.overeny, c.p12, INSTALACE))
        assertEquals(listOf("cti", "cti"), p.volani)
        assertFalse(c.alias in uloziste.zapsaneVTomtoBehu())
    }

    /** Zápis nového klíče selže → výsledek platformy, alias **není** v `zapsaneVTomtoBehu`. */
    @Test
    fun chybyZapisu() {
        val c = Pripad()
        p.zapis = { ZapisKlice.Nedostupne(-25308) }
        assertEquals(UlozeniKlice.Nedostupne(-25308), uloziste.uloz(c.overeny, c.p12, INSTALACE))
        p.zapis = { ZapisKlice.Chyba("metadata") }
        assertEquals(UlozeniKlice.Chyba("metadata"), uloziste.uloz(c.overeny, c.p12, INSTALACE))
        assertFalse(c.alias in uloziste.zapsaneVTomtoBehu())
    }

    /** Existující funkční klíč, doplnění (iOS atributy/metadata) selže → chyba; `vymen`/`zapis` se nevolá. */
    @Test
    fun chybyDoplneni() {
        val c = Pripad()
        assertEquals(UlozeniKlice.Ulozeno(novy = true), uloziste.uloz(c.overeny, c.p12, INSTALACE))
        p.volani.clear()
        p.dopln = { ZapisKlice.Chyba("atributy") }
        assertEquals(UlozeniKlice.Chyba("atributy"), uloziste.uloz(c.overeny, c.p12, INSTALACE))
        p.dopln = { ZapisKlice.Nedostupne(-25308) }
        assertEquals(UlozeniKlice.Nedostupne(-25308), uloziste.uloz(c.overeny, c.p12, INSTALACE))
        assertTrue(p.volani.none { it == "zapis" || it == "vymen" }, "${p.volani}")
    }

    /** Výjimka platformy mimo výsledek (kap. 4.5): bez `message`, veřejné metody nehází. */
    @Test
    fun vyjimkaPlatformyBezObsahu() {
        val c = Pripad()
        p.vyjimka = IllegalStateException("TAJNE CZ9900000001 ${c.alias}")
        val u = uloziste.uloz(c.overeny, c.p12, INSTALACE)
        assertEquals(UlozeniKlice.Chyba("IllegalStateException"), u)
        assertEquals(
            OvereniKlice.Chyba(DruhChybyPodpisu.PODPIS, null),
            uloziste.overUlozeny(PLAYGROUND, c.alias, c.der),
        )
        assertEquals(StavAliasu.Nedostupny(null), uloziste.existuje(PLAYGROUND, c.alias, null))
        assertFalse(uloziste.smaz(PLAYGROUND, c.alias))
        assertFalse(uloziste.aktualizujInstalaci(PLAYGROUND, c.alias, "x"))
        assertEquals(emptyList(), uloziste.seznam(PLAYGROUND))
        assertNull(uloziste.ulozenyCertifikat(PLAYGROUND, c.alias))
        assertFalse(uloziste.smazAliasSpiku())
        val e = assertFailsWith<EetPodpisException> {
            uloziste.podepisovac(PLAYGROUND, c.alias, c.der).sign(byteArrayOf(1))
        }
        assertEquals(DruhChybyPodpisu.PODPIS, e.druh)
        assertEquals("IllegalStateException", e.puvod)
        assertFalse("TAJNE" in (e.message ?: ""), e.message)
        assertNull(e.cause)
    }

    /** `smaz` selže → false a alias zůstává v `zapsaneVTomtoBehu` (úklid ho dál nesmí mazat). */
    @Test
    fun selhaniSmazaniPonechaZapsane() {
        val c = Pripad()
        assertEquals(UlozeniKlice.Ulozeno(novy = true), uloziste.uloz(c.overeny, c.p12, INSTALACE))
        p.smaz = { false }
        assertFalse(uloziste.smaz(PLAYGROUND, c.alias))
        assertTrue(c.alias in uloziste.zapsaneVTomtoBehu())
        assertEquals(OvereniKlice.Ok, uloziste.overUlozeny(PLAYGROUND, c.alias, c.der))
        p.smaz = null
        assertTrue(uloziste.smaz(PLAYGROUND, c.alias))
        assertFalse(c.alias in uloziste.zapsaneVTomtoBehu())
    }

    /** [F7] podepisovač: vytvoření bez I/O, každý `sign()` čte úložiště znovu (nekešuje), chyby typované. */
    @Test
    fun podepisovacBezIoANekesuje() {
        val c = Pripad()
        assertEquals(UlozeniKlice.Ulozeno(novy = true), uloziste.uloz(c.overeny, c.p12, INSTALACE))
        p.volani.clear()
        val s = uloziste.podepisovac(PLAYGROUND, c.alias, c.der)
        assertEquals(emptyList(), p.volani, "vytvoření podepisovače bez I/O")
        s.sign(byteArrayOf(1))
        s.sign(byteArrayOf(2))
        assertEquals(listOf("cti", "podepis", "cti", "podepis"), p.volani)
        p.cti = { CteniKlice.Chyba(DruhChybyPodpisu.KLIC_DOCASNE_NEDOSTUPNY, -25308, "SecItemCopyMatching") }
        val e = assertFailsWith<EetPodpisException> { s.sign(byteArrayOf(3)) }
        assertEquals(DruhChybyPodpisu.KLIC_DOCASNE_NEDOSTUPNY, e.druh)
        assertEquals(-25308L, e.platformniKod)
        p.cti = null
        p.podepis = { throw IllegalArgumentException("x") }
        assertEquals(DruhChybyPodpisu.PODPIS, assertFailsWith<EetPodpisException> { s.sign(byteArrayOf(4)) }.druh)
        // klíč smazán mezi podpisy → KLIC_CHYBI (nekešuje)
        p.podepis = null
        assertTrue(uloziste.smaz(PLAYGROUND, c.alias))
        assertEquals(DruhChybyPodpisu.KLIC_CHYBI, assertFailsWith<EetPodpisException> { s.sign(byteArrayOf(5)) }.druh)
    }

    private fun p12(klic: KlicVPameti, der: ByteArray) = NactenyP12(klic, der, emptyList()).also { otevrene += it }

    private companion object {
        const val INSTALACE = "instalace-poruchy"
    }
}
