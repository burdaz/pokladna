@file:OptIn(TestovaciApiEet::class, ExperimentalCoroutinesApi::class)

package cz.ok3nko.pokladna.certifikat

import androidx.lifecycle.viewModelScope
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.certifikat.OverenyCertifikat
import cz.ok3nko.eet.crypto.EetSigner
import cz.ok3nko.eet.crypto.NactenyP12
import cz.ok3nko.eet.crypto.OvereniKlice
import cz.ok3nko.eet.crypto.TestovaciApiEet
import cz.ok3nko.eet.crypto.UlozeniKlice
import cz.ok3nko.eet.crypto.VysledekNacteni
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Review 4b (bz 1, op 5, 6, 10): načtený `.p12` se při zrušení nikdy neztratí otevřený – vždy ho převezme
 * ViewModel, nebo se zavře právě jednou; zavírá se mimo hlavní vlákno.
 */
class DiagnostikaZavreniP12Test {

    private val d = UnconfinedTestDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(d)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class Uloziste : UlozisteKlicuPlatformy {
        override fun uloz(overeny: OverenyCertifikat, p12: NactenyP12, instalace: String) =
            UlozeniKlice.Ulozeno(novy = true)

        override fun overUlozeny(prostredi: EetEnvironment, alias: String, certifikatDer: ByteArray) = OvereniKlice.Ok
        override fun smaz(prostredi: EetEnvironment, alias: String) = true
        override fun zapsaneVTomtoBehu(): Set<String> = emptySet()
        override fun seznam(prostredi: EetEnvironment): List<String> = emptyList()
        override fun ulozenyCertifikat(prostredi: EetEnvironment, alias: String): ByteArray? = null
        override fun podepisovac(prostredi: EetEnvironment, alias: String, certifikatDer: ByteArray): EetSigner =
            error("nepoužito")

        override fun smazAliasSpiku() = true
    }

    private val pg
        get() = VysledekNacteni.Ok(
            NactenyP12.testovaci(SyntetickeCertifikaty.LEAF_PG_BEZ_OID, listOf(VerejneCa.PG_SUB, VerejneCa.PG_ROOT)),
        )

    private val prod
        get() = VysledekNacteni.Ok(
            NactenyP12.testovaci(SyntetickeCertifikaty.LEAF_PROD, listOf(VerejneCa.PROD_SUB, VerejneCa.PROD_ROOT)),
        )

    /** Produkční `.p12` → `close` právě jednou, nic se nedrží. */
    @Test
    fun produkcniZavrenPraveJednou() {
        val zavreno = mutableListOf<NactenyP12>()
        val u = Uloziste()
        val v = DiagnostikaCertifikatuViewModel(u, SpravaKlicuPlatforma(u, true), { _, _ -> prod }, d, d) {
            zavreno += it
        }
        v.nacti(ByteArray(10), CharArray(1))
        assertEquals(1, zavreno.size)
        assertFalse(v.drziP12)
    }

    /** Zrušení během načítání (výpočetní dispečer ještě neběžel) → načtený PG `.p12` se zavře, nepřevezme. */
    @Test
    fun zruseniBehemNacitani() {
        val pomaly = StandardTestDispatcher(d.scheduler)
        val zavreno = mutableListOf<NactenyP12>()
        val u = Uloziste()
        val v = DiagnostikaCertifikatuViewModel(u, SpravaKlicuPlatforma(u, true), { _, _ -> pg }, pomaly, d) {
            zavreno += it
        }
        v.nacti(ByteArray(10), CharArray(1))
        assertTrue(v.stav.value.prace)
        v.viewModelScope.cancel()
        d.scheduler.advanceUntilIdle()
        assertEquals(1, zavreno.size)
        assertFalse(v.drziP12)
    }

    /** Zrušení mezi načtením a posouzením (během `nactiP12`) → `.p12` zavřen právě jednou, nepřevzat. */
    @Test
    fun zruseniMeziKroky() {
        val zavreno = mutableListOf<NactenyP12>()
        val u = Uloziste()
        lateinit var v: DiagnostikaCertifikatuViewModel
        v = DiagnostikaCertifikatuViewModel(
            u,
            SpravaKlicuPlatforma(u, true),
            { _, _ ->
                v.viewModelScope.cancel()
                pg
            },
            d,
            d,
        ) { zavreno += it }
        v.nacti(ByteArray(10), CharArray(1))
        assertEquals(1, zavreno.size)
        assertFalse(v.drziP12)
    }

    /** Bez zrušení se PG `.p12` převezme (nezavře) a zavře se až dalším načtením – právě jednou. */
    @Test
    fun prevzetiAZavreniDalsimNactenim() {
        val zavreno = mutableListOf<NactenyP12>()
        val u = Uloziste()
        var vysledek: VysledekNacteni = pg
        val v = DiagnostikaCertifikatuViewModel(u, SpravaKlicuPlatforma(u, true), { _, _ -> vysledek }, d, d) {
            zavreno += it
        }
        v.nacti(ByteArray(10), CharArray(1))
        assertTrue(v.drziP12)
        assertEquals(0, zavreno.size)
        val prvni = (vysledek as VysledekNacteni.Ok).p12
        vysledek = prod
        v.nacti(ByteArray(10), CharArray(1))
        assertEquals(2, zavreno.size)
        assertTrue(zavreno[0] === prvni, "nejdřív předchozí PG, pak produkční")
        assertFalse(v.drziP12)
    }
}
