package cz.ok3nko.pokladna.nastaveni.uctenka.logo

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

private val MAGIE_PNG = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
private val MAGIE_JPEG = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())
private val OK = VysledekDekodovani.Ok(1, 1, byteArrayOf(0))

/** Platforma pod kontrolou testu: počítá volání, pamatuje formát a vstup, chování se dá měnit. */
private class RizenaPlatforma(var chovani: suspend (ByteArray, FormatObrazku) -> VysledekDekodovani = { _, _ -> OK }) :
    PlatformniDekoder {
    override val podporovano = true
    var volani = 0
    val formaty = mutableListOf<FormatObrazku>()

    override suspend fun dekoduj(bajty: ByteArray, format: FormatObrazku): VysledekDekodovani {
        volani++
        formaty += format
        return chovani(bajty, format)
    }
}

/** Chyba mimo `Exception` (jako `OutOfMemoryError` nebo `StackOverflowError` na JVM). */
private class ZavaznaChyba : Error("nativní zdroj vyčerpán")

/**
 * Kritické testy [BezpecnyDekoder] jako ochrany nad nedůvěryhodným vstupem (docs/51 kap. 7.1, 7.2, 11): magické
 * bajty před platformou, zámek přes zrušení volajícího i vypršení limitu, převod chyb (i `Error`) na `Poskozeny`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BezpecnyDekoderKritickyTest {
    private fun TestScope.dekoder(p: PlatformniDekoder) =
        BezpecnyDekoder(p, limit = 10.seconds, dispatcher = StandardTestDispatcher(testScheduler))

    // ---------------------------------------------------------------- magické bajty

    @Test
    fun prazdneAKratkeVstupyPlatformuNevolaji() = runTest {
        val p = RizenaPlatforma()
        val d = dekoder(p)
        // každá předpona podpisu PNG (0–7 bajtů) a JPEG (0–2 bajty) je moc krátká
        for (n in 0 until MAGIE_PNG.size) {
            assertEquals(VysledekDekodovani.NepodporovanyFormat, d.dekoduj(MAGIE_PNG.copyOf(n)), "PNG $n B")
            assertNull(rozpoznejFormat(MAGIE_PNG.copyOf(n)))
        }
        for (n in 0 until MAGIE_JPEG.size) {
            assertEquals(VysledekDekodovani.NepodporovanyFormat, d.dekoduj(MAGIE_JPEG.copyOf(n)), "JPEG $n B")
        }
        for (n in 1..7) {
            assertEquals(VysledekDekodovani.NepodporovanyFormat, d.dekoduj(ByteArray(n)), "nuly $n B")
            assertEquals(VysledekDekodovani.NepodporovanyFormat, d.dekoduj(ByteArray(n) { -1 }), "0xFF $n B")
        }
        assertEquals(0, p.volani)
    }

    @Test
    fun presnePodpisyBezDatJdouNaPlatformuSeSpravnymFormatem() = runTest {
        val p = RizenaPlatforma()
        val d = dekoder(p)
        // 8 bajtů PNG a 3 bajty JPEG už jsou „formát“: zbytek posoudí platforma (a kontrola hlavičky)
        assertIs<VysledekDekodovani.Ok>(d.dekoduj(MAGIE_PNG))
        assertIs<VysledekDekodovani.Ok>(d.dekoduj(MAGIE_JPEG))
        assertEquals(listOf(FormatObrazku.PNG, FormatObrazku.JPEG), p.formaty)
    }

    @Test
    fun magieSNesmyslemDostanePlatformaAJejiChybaJePoskozeny() = runTest {
        val p = RizenaPlatforma { _, _ -> error("libpng: IHDR CRC error") }
        val d = dekoder(p)
        val nahodne = kotlin.random.Random(51)
        for (magie in listOf(MAGIE_PNG, MAGIE_JPEG)) {
            for (delka in listOf(0, 1, 13, 1000)) {
                assertEquals(VysledekDekodovani.Poskozeny, d.dekoduj(magie + nahodne.nextBytes(delka)), "$delka")
            }
        }
        assertEquals(8, p.volani)
        assertEquals(List(4) { FormatObrazku.PNG } + List(4) { FormatObrazku.JPEG }, p.formaty)
    }

    @Test
    fun skoroPodpisyANeznameFormatyPlatformuNevolaji() = runTest {
        val p = RizenaPlatforma()
        val d = dekoder(p)
        val zmeneneBajty = MAGIE_PNG.indices.map { i -> MAGIE_PNG.copyOf().also { it[i] = (it[i] + 1).toByte() } } +
            MAGIE_JPEG.indices.map { i -> MAGIE_JPEG.copyOf().also { it[i] = (it[i] - 1).toByte() } }
        val nezname = listOf(
            "GIF87a".encodeToByteArray(),
            "GIF89a".encodeToByteArray(),
            "RIFF\u0000\u0000\u0000\u0000WEBPVP8 ".encodeToByteArray(),
            byteArrayOf(0, 0, 0, 0x18) + "ftypheic".encodeToByteArray(),
            "BM".encodeToByteArray() + ByteArray(30),
            byteArrayOf(0x49, 0x49, 0x2A, 0), // TIFF LE
            byteArrayOf(0x4D, 0x4D, 0, 0x2A), // TIFF BE
            "<svg xmlns=\"http://www.w3.org/2000/svg\"/>".encodeToByteArray(),
            "%PDF-1.7".encodeToByteArray(),
            byteArrayOf(0, 0, 1, 0), // ICO
            // podpis až za úvodním bajtem (soubor s předponou) se nehledá
            byteArrayOf(0) + MAGIE_PNG,
            byteArrayOf(0) + MAGIE_JPEG,
        )
        for (vstup in zmeneneBajty + nezname) {
            assertEquals(VysledekDekodovani.NepodporovanyFormat, d.dekoduj(vstup), vstup.joinToString())
        }
        assertEquals(0, p.volani)
    }

    @Test
    fun neznamyFormatSeOdmitneIBehemBezicihoDekodovani() = runTest {
        // kontrola formátu je před zámkem: obsluha dostane věcnou hlášku, ne „zaneprázdněno“
        val brana = CompletableDeferred<Unit>()
        val p = RizenaPlatforma { _, _ ->
            brana.await()
            OK
        }
        val d = dekoder(p)
        val prvni = async { d.dekoduj(MAGIE_PNG) }
        runCurrent()
        assertEquals(VysledekDekodovani.NepodporovanyFormat, d.dekoduj("GIF89a".encodeToByteArray()))
        assertEquals(VysledekDekodovani.Zaneprazdneno, d.dekoduj(MAGIE_JPEG))
        brana.complete(Unit)
        assertIs<VysledekDekodovani.Ok>(prvni.await())
        assertEquals(1, p.volani)
    }

    // ---------------------------------------------------------------- zámek a zrušení

    @Test
    fun zruseniVolajicihoNechaPlatformuDobehnoutAZamekPustiAzPak() = runTest {
        val brana = CompletableDeferred<Unit>()
        var dobehlo = false
        val p = RizenaPlatforma { _, _ ->
            brana.await()
            dobehlo = true
            OK
        }
        val d = dekoder(p)
        val volajici = launch { d.dekoduj(MAGIE_PNG) }
        runCurrent()
        assertEquals(1, p.volani)
        volajici.cancel()
        runCurrent()
        assertTrue(volajici.isCancelled)
        // nativní volání běží dál a drží zámek: další výběr nedekóduje souběžně
        assertEquals(VysledekDekodovani.Zaneprazdneno, d.dekoduj(MAGIE_PNG))
        assertEquals(VysledekDekodovani.Zaneprazdneno, d.dekoduj(MAGIE_JPEG))
        assertFalse(dobehlo)
        assertEquals(1, p.volani)
        // úloha platformy se zrušením volajícího nezrušila: doběhne a teprve pak pustí zámek
        brana.complete(Unit)
        runCurrent()
        assertTrue(dobehlo)
        assertIs<VysledekDekodovani.Ok>(d.dekoduj(MAGIE_PNG))
        assertEquals(2, p.volani)
    }

    @Test
    fun zaneprazdneneVolaniCiziZamekNeuvolni() = runTest {
        val brana = CompletableDeferred<Unit>()
        val p = RizenaPlatforma { _, _ ->
            brana.await()
            OK
        }
        val d = dekoder(p)
        // první volání vyprší, druhé (Zaneprazdneno) nesmí zámek uvolnit, ani když jeho volajícího zrušíme
        val prvni = async { d.dekoduj(MAGIE_PNG) }
        runCurrent()
        advanceTimeBy(10_001)
        assertEquals(VysledekDekodovani.CasVyprsel, prvni.await())
        val druhy = async { d.dekoduj(MAGIE_PNG) }
        runCurrent()
        assertEquals(VysledekDekodovani.Zaneprazdneno, druhy.await())
        assertEquals(VysledekDekodovani.Zaneprazdneno, d.dekoduj(MAGIE_PNG))
        brana.complete(Unit)
        runCurrent()
        assertIs<VysledekDekodovani.Ok>(d.dekoduj(MAGIE_PNG))
        assertEquals(2, p.volani)
    }

    @Test
    fun limitPlatiNaKazdeVolaniZvlast() = runTest {
        // pomalé, ale pod limitem: 9,9 s → Ok; zámek po každém volání volný
        val p = RizenaPlatforma { _, _ ->
            kotlinx.coroutines.delay(9_900)
            OK
        }
        val d = dekoder(p)
        repeat(3) { assertIs<VysledekDekodovani.Ok>(d.dekoduj(MAGIE_PNG)) }
        assertEquals(3, p.volani)
    }

    /**
     * Platforma hodí `CancellationException`, ač volajícího nikdo nezrušil (např. nativní knihovna přes
     * `java.util.concurrent.CancellationException`). **Současné chování:** obal ji propustí volajícímu jako zrušení
     * (v editoru tichý návrat do Nečinný bez hlášky), ne `Poskozeny`; zámek se ale uvolní. Nahlášeno testerem.
     */
    @Test
    fun cancellationZPlatformyBezZruseniProjdeKVolajicimuAZamekSeUvolni() = runTest {
        val p = RizenaPlatforma { _, _ -> throw CancellationException("falešné zrušení") }
        val d = dekoder(p)
        val vysledek = runCatching { d.dekoduj(MAGIE_PNG) }
        assertIs<CancellationException>(vysledek.exceptionOrNull(), "současné chování: výjimka projde")
        p.chovani = { _, _ -> OK }
        assertIs<VysledekDekodovani.Ok>(d.dekoduj(MAGIE_PNG), "zámek se uvolnil")
    }

    // ---------------------------------------------------------------- chyby platformy

    @Test
    fun errorAJineVyjimkyJsouPoskozenyAZamekSeUvolni() = runTest {
        val chyby: List<() -> Throwable> = listOf(
            { ZavaznaChyba() },
            { AssertionError("x") },
            { NotImplementedError() },
            { IllegalStateException("Bitmap") },
            { IndexOutOfBoundsException() },
            { ArithmeticException("/ by zero") },
            { RuntimeException(null as String?) },
        )
        val p = RizenaPlatforma()
        val d = dekoder(p)
        for (chyba in chyby) {
            p.chovani = { _, _ -> throw chyba() }
            assertEquals(VysledekDekodovani.Poskozeny, d.dekoduj(MAGIE_PNG), "${chyba()::class.simpleName}")
            p.chovani = { _, _ -> OK }
            assertIs<VysledekDekodovani.Ok>(d.dekoduj(MAGIE_JPEG), "zámek po ${chyba()::class.simpleName}")
        }
    }

    @Test
    fun prilisVelkeRozmeryAzPoSuspenziJsouPrilisVelkeRozmery() = runTest {
        // výjimka hlavičky vyhozená z jiného vlákna nebo po suspendu se převede stejně
        val p = RizenaPlatforma { _, _ ->
            kotlinx.coroutines.yield()
            throw PrilisVelkeRozmeryVyjimka()
        }
        val d = dekoder(p)
        assertEquals(VysledekDekodovani.PrilisVelkeRozmery, d.dekoduj(MAGIE_PNG))
        p.chovani = { _, _ -> OK }
        assertIs<VysledekDekodovani.Ok>(d.dekoduj(MAGIE_PNG))
    }

    @Test
    fun vysledekPlatformyProjdeBezeZmenyVcetneChyb() = runTest {
        val p = RizenaPlatforma()
        val d = dekoder(p)
        for (v in listOf(
            VysledekDekodovani.Poskozeny,
            VysledekDekodovani.PrilisVelkeRozmery,
            VysledekDekodovani.NepodporovanyFormat,
        )) {
            p.chovani = { _, _ -> v }
            assertEquals(v, d.dekoduj(MAGIE_PNG))
        }
    }

    @Test
    fun meze40MpxA12000() {
        assertTrue(MezeRozmeru.vyhovuje(12_000, 1))
        assertTrue(MezeRozmeru.vyhovuje(1, 12_000))
        assertTrue(MezeRozmeru.vyhovuje(8_000, 5_000), "přesně 40 Mpx")
        assertTrue(MezeRozmeru.vyhovuje(12_000, 3_333))
        assertFalse(MezeRozmeru.vyhovuje(5_000, 8_001), "40 Mpx + 5000")
        assertFalse(MezeRozmeru.vyhovuje(12_000, 3_334))
        assertFalse(MezeRozmeru.vyhovuje(7_000, 6_000))
        assertFalse(MezeRozmeru.vyhovuje(12_001, 10))
        assertFalse(MezeRozmeru.vyhovuje(10, 12_001))
        assertFalse(MezeRozmeru.vyhovuje(30_000, 30_000))
        assertFalse(MezeRozmeru.vyhovuje(0, 10))
        assertFalse(MezeRozmeru.vyhovuje(10, 0))
        assertFalse(MezeRozmeru.vyhovuje(-1, 10))
        assertFalse(MezeRozmeru.vyhovuje(Int.MAX_VALUE, Int.MAX_VALUE), "bez přetečení Int")
        assertFalse(MezeRozmeru.vyhovuje(Int.MIN_VALUE, Int.MIN_VALUE))
    }
}
