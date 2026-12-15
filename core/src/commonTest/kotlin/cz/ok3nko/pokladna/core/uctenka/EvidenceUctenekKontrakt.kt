package cz.ok3nko.pokladna.core.uctenka

import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypTrzby
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Příprava dat pro kontrakt portu [EvidenceUctenek] (docs/34 kap. 9.2). Fake ji implementuje v paměti, implementace
 * nad DB (docs/35) přes testovací fixtury (zápis tržby, prodejce, nastavení, audit). Každé volání [priprava]
 * vrací čerstvou, prázdnou evidenci **s nastaveným prodejcem** (jméno [JMENO_PRODEJCE]) a bez volby EIČ.
 */
interface PripravaUctenek {
    val evidence: EvidenceUctenek

    /**
     * Prodej s [polozky] (jejich součet se rovná [celkem]; bez položek jen částka), zbytek po [hotove] je QR.
     * Stav EET `CEKA`.
     */
    suspend fun trzba(
        polozky: List<PolozkaUctenky> = listOf(MED),
        celkem: Long = 36_000,
        hotove: Long = celkem,
    ): TrzbaId

    /**
     * Storno (záporné částky, hotově): [polozky] se součtem [celkem] (< 0) nebo bez položek;
     * [puvodniPoradCis] nebo `null` = bez vazby.
     */
    suspend fun trzbaStorno(polozky: List<PolozkaUctenky>, celkem: Long, puvodniPoradCis: String? = null): TrzbaId

    /** Odstraní prodejce (po něm `ProdejceNenastaven`). */
    suspend fun bezProdejce()

    suspend fun zmenProdejce(jmeno: String)

    /** Oprava rozpadu platby (audit `OPRAVA_PLATBY`): hotově [hotove], zbytek QR. */
    suspend fun opravPlatbu(trzba: TrzbaId, hotove: Long)

    /** Nastavení `uctenka.eic`: `true` = 1, `false` = 0; výchozí stav (chybí) = vypnuto. */
    suspend fun nastavZobrazitEic(zobrazit: Boolean)

    suspend fun potvrd(trzba: TrzbaId, pok: String)

    /** Fixture umí QR po restartu řady ([qrPoRestartu]); jinak se test přeskočí. */
    val podporujeQrPoRestartu: Boolean get() = true

    /** QR po restartu řady: zákazník platil s `vs`, tržba má jiné číslo (audit `QR_PO_RESTARTU`). */
    suspend fun qrPoRestartu(trzba: TrzbaId, vs: String) {
        error("qrPoRestartu není podporováno")
    }

    /** Řetězec nápravy (docs/26 D1) je k dispozici; do doby, než ho [35] má, `false` (testy se přeskočí). */
    val podporujeNapravu: Boolean get() = false

    /** Náprava (docs/26 D1): nová tržba nahrazující [puvodni]. */
    suspend fun naprava(puvodni: TrzbaId): TrzbaId {
        error("naprava není podporována")
    }

    /** Další `zaznamenejVydani` pro [trzba] narazí na souběžný zápis (→ `Soubeh`); `false` = nelze simulovat. */
    suspend fun pripravSoubeh(trzba: TrzbaId): Boolean
}

const val JMENO_PRODEJCE = "Včelařství Novák"

/**
 * Abstraktní sada kontraktu portu [EvidenceUctenek]; poběží nad fake (core) i nad implementací nad DB (docs/35).
 * Potomek dodá jen [priprava].
 */
abstract class EvidenceUctenekKontrakt {
    protected abstract suspend fun priprava(): PripravaUctenek

    private suspend fun PripravaUctenek.vydani(t: TrzbaId, k: KanalUctenky = KanalUctenky.PDF, popis: String? = null) =
        assertIs<VysledekUctenky.Ok<Vydani>>(evidence.zaznamenejVydani(t, k, CAS, popis)).hodnota

    @Test
    fun prvniVydaniJeOriginalDalsiKopie() = runTest {
        val p = priprava()
        val t = p.trzba()
        val a = p.vydani(t)
        val b = p.vydani(t, KanalUctenky.TISK)
        val c = p.vydani(t, KanalUctenky.EMAIL)
        assertEquals(listOf(1, 2, 3), listOf(a.poradi, b.poradi, c.poradi))
        assertEquals(listOf(false, true, true), listOf(a.jeKopie, b.jeKopie, c.jeKopie))
    }

    @Test
    fun displejNezakladaKopii() = runTest {
        val p = priprava()
        val t = p.trzba()
        assertFalse(p.vydani(t, KanalUctenky.DISPLEJ).jeKopie)
        val pdf = p.vydani(t, KanalUctenky.PDF)
        assertEquals(2, pdf.poradi)
        assertFalse(pdf.jeKopie, "dřívější DISPLEJ kopii nezakládá")
        val dalsi = p.vydani(t, KanalUctenky.DISPLEJ)
        assertEquals(3, dalsi.poradi)
        assertTrue(dalsi.jeKopie, "po PDF je další vydání kopie")
    }

    @Test
    fun nactiNicNezapisuje() = runTest {
        val p = priprava()
        val t = p.trzba()
        val prvni = assertIs<VysledekUctenky.Ok<Vydani>>(p.evidence.nacti(t)).hodnota
        val druhy = assertIs<VysledekUctenky.Ok<Vydani>>(p.evidence.nacti(t)).hodnota
        assertEquals(1, prvni.poradi)
        assertEquals(1, druhy.poradi)
        assertFalse(prvni.jeKopie)
        p.vydani(t)
        val po = assertIs<VysledekUctenky.Ok<Vydani>>(p.evidence.nacti(t)).hodnota
        assertEquals(2, po.poradi)
        assertTrue(po.jeKopie)
    }

    @Test
    fun popisJenVPrvnimZaznamu() = runTest {
        val p = priprava()
        val t = p.trzba(polozky = emptyList(), celkem = 5_000)
        assertEquals(VysledekUctenky.ChybiPopis, p.evidence.zaznamenejVydani(t, KanalUctenky.PDF, CAS, null))
        assertEquals(1, assertIs<VysledekUctenky.Ok<Vydani>>(p.evidence.nacti(t)).hodnota.poradi, "chyba nic nezapsala")
        val prvni = p.vydani(t, popis = "Med a svíčky")
        assertEquals("Med a svíčky", prvni.popisSortimentu)
        val druhe = p.vydani(t, popis = "Něco jiného")
        assertEquals("Med a svíčky", druhe.popisSortimentu, "popis zůstává z prvního záznamu")
        assertEquals("Med a svíčky", p.vydani(t, KanalUctenky.DISPLEJ, popis = null).popisSortimentu)
    }

    @Test
    fun trzbaSPolozkamiPopisNepotrebuje() = runTest {
        val p = priprava()
        val v = p.vydani(p.trzba(), popis = null)
        assertNull(v.popisSortimentu)
        assertEquals(listOf(MED), v.polozky)
    }

    @Test
    fun prodejceNenastaven() = runTest {
        val p = priprava()
        val t = p.trzba()
        p.bezProdejce()
        assertEquals(VysledekUctenky.ProdejceNenastaven, p.evidence.zaznamenejVydani(t, KanalUctenky.PDF, CAS, null))
        assertEquals(VysledekUctenky.ProdejceNenastaven, p.evidence.nacti(t))
    }

    @Test
    fun trzbaNeexistuje() = runTest {
        val p = priprava()
        val neexistujici = TrzbaId(9_999)
        assertEquals(
            VysledekUctenky.TrzbaNeexistuje,
            p.evidence.zaznamenejVydani(neexistujici, KanalUctenky.PDF, CAS, null),
        )
        assertEquals(VysledekUctenky.TrzbaNeexistuje, p.evidence.nacti(neexistujici))
    }

    @Test
    fun eicVychoziVypnutoAPodleNastaveni() = runTest {
        val p = priprava()
        val t = p.trzba()
        assertFalse(p.vydani(t).zobrazitEic, "chybějící nastavení = 0")
        p.nastavZobrazitEic(true)
        assertTrue(p.vydani(t).zobrazitEic)
        p.nastavZobrazitEic(false)
        assertFalse(p.vydani(t).zobrazitEic)
    }

    @Test
    fun soubehVraciSoubeh() = runTest {
        val p = priprava()
        val t = p.trzba()
        if (!p.pripravSoubeh(t)) return@runTest
        assertEquals(VysledekUctenky.Soubeh, p.evidence.zaznamenejVydani(t, KanalUctenky.PDF, CAS, null))
    }

    @Test
    fun zmenaProdejceARozpaduPlatbySeProjeviVKopii() = runTest {
        val p = priprava()
        val t = p.trzba(listOf(polozka("Káva", 1000, 10_000, 10_000)), celkem = 10_000, hotove = 10_000)
        val puvodni = p.vydani(t)
        assertEquals(JMENO_PRODEJCE, puvodni.prodejce.jmeno)
        assertEquals(10_000L, puvodni.doklad.hotove.hodnota)
        p.zmenProdejce("Nové jméno")
        p.opravPlatbu(t, hotove = 4_000)
        val kopie = p.vydani(t)
        assertTrue(kopie.jeKopie)
        assertEquals("Nové jméno", kopie.prodejce.jmeno)
        assertEquals(4_000L to 6_000L, kopie.doklad.hotove.hodnota to kopie.doklad.qr.hodnota)
        assertEquals(10_000L, kopie.doklad.celkem.hodnota)
    }

    @Test
    fun stavEetAPokJsouAktualni() = runTest {
        val p = priprava()
        val t = p.trzba()
        assertEquals(StavEet.CEKA, p.vydani(t, KanalUctenky.DISPLEJ).doklad.stavEet)
        p.potvrd(t, POK_UKAZKA)
        val v = p.vydani(t)
        assertEquals(StavEet.POTVRZENA, v.doklad.stavEet)
        assertEquals(POK_UKAZKA, v.doklad.pok)
    }

    @Test
    fun vsPlatbyJeJenUQrPoRestartu() = runTest {
        val p = priprava()
        val kava = listOf(polozka("Káva", 1000, 5_000, 5_000))
        val bezRestartu = p.trzba(kava, celkem = 5_000, hotove = 0)
        assertNull(p.vydani(bezRestartu).doklad.vsPlatby)
        if (!p.podporujeQrPoRestartu) return@runTest
        val po = p.trzba(kava, celkem = 5_000, hotove = 0)
        p.qrPoRestartu(po, "2710000124")
        assertEquals("2710000124", p.vydani(po).doklad.vsPlatby)
    }

    @Test
    fun retezecNapravyMaStavZPoslednihoClankuAPoradiUKorene() = runTest {
        val p = priprava()
        if (!p.podporujeNapravu) return@runTest // řetězec nápravy zatím není (docs/26 D1)
        val koren = p.trzba()
        val prvni = p.vydani(koren)
        val novy = p.naprava(koren)
        p.potvrd(novy, POK_UKAZKA)
        val dalsi = p.vydani(novy)
        assertEquals(prvni.poradi + 1, dalsi.poradi, "pořadí vydání se počítá u kořene řetězce")
        assertEquals(StavEet.POTVRZENA, dalsi.doklad.stavEet, "stav a POK z posledního článku")
        assertEquals(POK_UKAZKA, dalsi.doklad.pok)
        assertEquals(prvni.doklad.poradCis, dalsi.doklad.poradCis, "číslo dokladu z kořene")
        assertTrue(dalsi.jeKopie)
        val zKorene = assertIs<VysledekUctenky.Ok<Vydani>>(p.evidence.nacti(koren)).hodnota
        assertEquals(dalsi.poradi + 1, zKorene.poradi)
        assertEquals(POK_UKAZKA, zKorene.doklad.pok)
    }

    @Test
    fun stornoMaTypZapornouCastkuAVazbu() = runTest {
        val p = priprava()
        val sVazbou = p.trzbaStorno(listOf(polozka("Med", -1000, 36_000, -36_000)), -36_000, "2710000100")
        val v = p.vydani(sVazbou)
        assertEquals(TypTrzby.STORNO, v.doklad.typ)
        assertEquals(-36_000L, v.doklad.celkem.hodnota)
        assertEquals("2710000100", v.doklad.puvodniPoradCis)
        val bezVazby = p.trzbaStorno(emptyList(), -5_000)
        assertNull(p.vydani(bezVazby, popis = "Vrácení").doklad.puvodniPoradCis)
    }

    @Test
    fun kombinovanaPlatbaMaObaDily() = runTest {
        val p = priprava()
        val v = p.vydani(p.trzba(listOf(polozka("Stan", 1000, 100_000, 100_000)), 100_000, hotove = 40_000))
        assertEquals(40_000L to 60_000L, v.doklad.hotove.hodnota to v.doklad.qr.hodnota)
    }

    private companion object {
        const val CAS = 1_800_000_000L
    }
}
