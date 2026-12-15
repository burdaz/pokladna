@file:OptIn(TestovaciApiEet::class, ExperimentalCoroutinesApi::class)

package cz.ok3nko.pokladna.certifikat

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.certifikat.DerCteni
import cz.ok3nko.eet.certifikat.KontrolaProstrediCertifikatu
import cz.ok3nko.eet.certifikat.MAX_DER_CA_B
import cz.ok3nko.eet.certifikat.OverenyCertifikat
import cz.ok3nko.eet.certifikat.VerdiktProstredi
import cz.ok3nko.eet.certifikat.VysledekDer
import cz.ok3nko.eet.certifikat.X509Udaje
import cz.ok3nko.eet.crypto.ChybaP12
import cz.ok3nko.eet.crypto.EetSigner
import cz.ok3nko.eet.crypto.NactenyP12
import cz.ok3nko.eet.crypto.OvereniKlice
import cz.ok3nko.eet.crypto.TestovaciApiEet
import cz.ok3nko.eet.crypto.UlozeniKlice
import cz.ok3nko.eet.crypto.VysledekNacteni
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Diagnostika certifikátu (docs/31 kap. 6, 8.3 [C4 A]): produkční `.p12` se hned zavře, ukládá se jen PG. */
class DiagnostikaCertifikatuViewModelTest {

    private val d = UnconfinedTestDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(d)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /** Fake úložiště: počítá volání (adaptér v debug nesmí sáhnout na úložiště s PRODUKCE). */
    private class FakeUloziste : UlozisteKlicuPlatformy {
        val ulozeni = mutableListOf<EetEnvironment>()
        val klice = mutableMapOf<String, ByteArray>()
        var spikSmazan = false

        override fun uloz(overeny: OverenyCertifikat, p12: NactenyP12, instalace: String): UlozeniKlice {
            ulozeni += overeny.prostredi
            klice[overeny.alias] = overeny.leaf.der
            return UlozeniKlice.Ulozeno(novy = true)
        }

        override fun overUlozeny(prostredi: EetEnvironment, alias: String, certifikatDer: ByteArray) =
            if (klice[alias]?.contentEquals(certifikatDer) == true) OvereniKlice.Ok else OvereniKlice.Nesouhlasi

        override fun smaz(prostredi: EetEnvironment, alias: String) = klice.remove(alias) != null

        override fun zapsaneVTomtoBehu(): Set<String> = klice.keys.toSet()

        override fun seznam(prostredi: EetEnvironment) = klice.keys.toList()

        override fun ulozenyCertifikat(prostredi: EetEnvironment, alias: String) = klice[alias]

        override fun podepisovac(prostredi: EetEnvironment, alias: String, certifikatDer: ByteArray): EetSigner =
            object : EetSigner {
                override val certificateDer = certifikatDer
                override fun sign(data: ByteArray) = ByteArray(256)
            }

        override fun smazAliasSpiku(): Boolean {
            spikSmazan = true
            return true
        }
    }

    private fun vm(u: FakeUloziste, p12: VysledekNacteni, ladici: Boolean = true) =
        DiagnostikaCertifikatuViewModel(u, SpravaKlicuPlatforma(u, ladici), { _, _ -> p12 }, d, d)

    private fun ok(leaf: ByteArray, vararg ostatni: ByteArray) =
        VysledekNacteni.Ok(NactenyP12.testovaci(leaf, ostatni.toList()))

    private val prod get() = ok(SyntetickeCertifikaty.LEAF_PROD, VerejneCa.PROD_SUB, VerejneCa.PROD_ROOT)
    private val pg get() = ok(SyntetickeCertifikaty.LEAF_PG_BEZ_OID, VerejneCa.PG_SUB, VerejneCa.PG_ROOT)

    private fun udaje(der: ByteArray): X509Udaje =
        assertIs<VysledekDer.Ok>(DerCteni.certifikat(der, MAX_DER_CA_B)).udaje

    private fun overeny(leaf: ByteArray, vararg ostatni: ByteArray, cil: EetEnvironment): OverenyCertifikat =
        assertIs<VerdiktProstredi.Shoda>(
            KontrolaProstrediCertifikatu.vyhodnot(udaje(leaf), ostatni.map { udaje(it) }, cil),
        ).overeny

    /** `Shoda(PRODUKCE)` → `NactenyP12` zavřen, žádné uložení, text bez subjektu a EIČ. */
    @Test
    fun produkcniSeHnedZavre() {
        val u = FakeUloziste()
        val v = vm(u, prod)
        val heslo = "tajne".toCharArray()
        v.nacti(ByteArray(10), heslo)
        assertFalse(v.drziP12)
        val s = v.stav.value
        assertFalse(s.lzeUlozit)
        assertEquals(emptyList(), s.popis)
        assertEquals(listOf(DiagnostikaCertifikatuViewModel.PRODUKCNI), s.zpravy)
        assertTrue(heslo.all { it == '\u0000' }, "heslo vynulováno")
        v.ulozKlic()
        assertEquals(emptyList(), u.ulozeni)
        assertNull(v.stav.value.podpis)
        val vse = v.stav.value.zpravy + v.stav.value.popis
        assertFalse(vse.any { SyntetickeCertifikaty.EIC in it }, "$vse")
    }

    /** `Shoda(PLAYGROUND)` → popis, uložení přes adaptér, ověření, podepisovač uloženým klíčem; `.p12` zavřen. */
    @Test
    fun playgroundUlozeniAPodpis() {
        val u = FakeUloziste()
        val v = vm(u, pg)
        v.nacti(ByteArray(10), "x".toCharArray())
        assertTrue(v.drziP12)
        assertTrue(v.stav.value.lzeUlozit)
        assertTrue(v.stav.value.popis.any { SyntetickeCertifikaty.EIC in it })
        v.ulozKlic()
        assertEquals(listOf(EetEnvironment.PLAYGROUND), u.ulozeni)
        assertFalse(v.drziP12)
        assertNotNull(v.stav.value.podpis)
        assertEquals(SyntetickeCertifikaty.EIC, v.stav.value.eicPodpisu)
        // po „restartu“: nový ViewModel najde uložený klíč
        val v2 = vm(u, pg)
        v2.nactiUlozene()
        assertNotNull(v2.stav.value.podpis)
        v2.smazAliasSpiku()
        assertTrue(u.spikSmazan)
    }

    /** Neznámý vydavatel v PG → odmítnuto a zavřeno; chyba načtení jen druh, kód a původ. */
    @Test
    fun odmitnutyAChybaNacteni() {
        val u = FakeUloziste()
        val v = vm(
            u,
            ok(
                SyntetickeCertifikaty.LEAF_NEZNAMY,
                SyntetickeCertifikaty.NEZNAMA_SUB,
                SyntetickeCertifikaty.NEZNAMA_ROOT,
            ),
        )
        v.nacti(ByteArray(10), CharArray(1))
        assertFalse(v.drziP12)
        assertTrue(v.stav.value.zpravy.first().contains("NEZNAMY_VYDAVATEL"))
        val chyba = vm(u, VysledekNacteni.Chyba(ChybaP12.HESLO_NEBO_SOUBOR, null, "IOException"))
        chyba.nacti(ByteArray(10), CharArray(1))
        assertEquals(listOf("✖ .p12: HESLO_NEBO_SOUBOR, kód -, IOException"), chyba.stav.value.zpravy)
        assertEquals(emptyList(), u.ulozeni)
    }

    /** Adaptér v debug: PRODUKCE → `Chyba("produkceVDebug")` bez volání úložiště; v release deleguje. */
    @Test
    fun adapterOdmitneProdukciVDebug() {
        val u = FakeUloziste()
        val o =
            overeny(
                SyntetickeCertifikaty.LEAF_PROD,
                VerejneCa.PROD_SUB,
                VerejneCa.PROD_ROOT,
                cil = EetEnvironment.PRODUKCE,
            )
        val p12 = NactenyP12.testovaci(SyntetickeCertifikaty.LEAF_PROD, emptyList())
        assertEquals(UlozeniKlice.Chyba("produkceVDebug"), SpravaKlicuPlatforma(u, jeLadici = true).uloz(o, p12, "i"))
        assertEquals(emptyList(), u.ulozeni)
        assertIs<UlozeniKlice.Ulozeno>(SpravaKlicuPlatforma(u, jeLadici = false).uloz(o, p12, "i"))
        assertEquals(listOf(EetEnvironment.PRODUKCE), u.ulozeni)
        val pgO =
            overeny(
                SyntetickeCertifikaty.LEAF_PG_BEZ_OID,
                VerejneCa.PG_SUB,
                VerejneCa.PG_ROOT,
                cil = EetEnvironment.PLAYGROUND,
            )
        assertIs<UlozeniKlice.Ulozeno>(SpravaKlicuPlatforma(u, jeLadici = true).uloz(pgO, p12, "i"))
    }
}
