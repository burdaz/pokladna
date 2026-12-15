@file:OptIn(TestovaciApiEet::class, ExperimentalCoroutinesApi::class)

package cz.ok3nko.pokladna.certifikat

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.certifikat.DerCteni
import cz.ok3nko.eet.certifikat.KontrolaProstrediCertifikatu
import cz.ok3nko.eet.certifikat.MAX_DER_CA_B
import cz.ok3nko.eet.certifikat.OverenyCertifikat
import cz.ok3nko.eet.certifikat.VerdiktProstredi
import cz.ok3nko.eet.certifikat.VysledekDer
import cz.ok3nko.eet.crypto.EetSigner
import cz.ok3nko.eet.crypto.NactenyP12
import cz.ok3nko.eet.crypto.OvereniKlice
import cz.ok3nko.eet.crypto.TestovaciApiEet
import cz.ok3nko.eet.crypto.UlozeniKlice
import cz.ok3nko.eet.crypto.VysledekNacteni
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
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

/**
 * Doplněk diagnostiky certifikátu (tester, docs/31 kap. 6, 8.3): produkční `.p12` nesáhne na úložiště vůbec
 * (žádné volání), heslo se vynuluje i při výjimce a při odmítnutém souběžném kroku, `Nedostupne` ponechá `.p12`
 * pro nový pokus, jiné výsledky uložení ho zavřou, adaptér v debug s PRODUKCE bez jakéhokoli volání úložiště.
 */
class DiagnostikaCertifikatuDoplnekTest {

    private val d = UnconfinedTestDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(d)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /** Fake úložiště, které zaznamená **každé** volání; výsledky uložení a ověření lze vnutit. */
    private class ZaznamUloziste : UlozisteKlicuPlatformy {
        val volani = mutableListOf<String>()
        var ulozeni: UlozeniKlice = UlozeniKlice.Ulozeno(novy = true)
        var overeni: OvereniKlice = OvereniKlice.Ok

        override fun uloz(overeny: OverenyCertifikat, p12: NactenyP12, instalace: String): UlozeniKlice {
            volani += "uloz:${overeny.prostredi}"
            return ulozeni
        }

        override fun overUlozeny(prostredi: EetEnvironment, alias: String, certifikatDer: ByteArray): OvereniKlice {
            volani += "overUlozeny"
            return overeni
        }

        override fun smaz(prostredi: EetEnvironment, alias: String): Boolean {
            volani += "smaz"
            return true
        }

        override fun zapsaneVTomtoBehu(): Set<String> {
            volani += "zapsane"
            return emptySet()
        }

        override fun seznam(prostredi: EetEnvironment): List<String> {
            volani += "seznam"
            return emptyList()
        }

        override fun ulozenyCertifikat(prostredi: EetEnvironment, alias: String): ByteArray? {
            volani += "ulozenyCertifikat"
            return null
        }

        override fun podepisovac(prostredi: EetEnvironment, alias: String, certifikatDer: ByteArray): EetSigner {
            volani += "podepisovac"
            return object : EetSigner {
                override val certificateDer = certifikatDer
                override fun sign(data: ByteArray) = ByteArray(256)
            }
        }

        override fun smazAliasSpiku(): Boolean {
            volani += "smazAliasSpiku"
            return true
        }
    }

    private fun ok(leaf: ByteArray, vararg ostatni: ByteArray) =
        VysledekNacteni.Ok(NactenyP12.testovaci(leaf, ostatni.toList()))

    private val prod get() = ok(SyntetickeCertifikaty.LEAF_PROD, VerejneCa.PROD_SUB, VerejneCa.PROD_ROOT)
    private val pg get() = ok(SyntetickeCertifikaty.LEAF_PG_BEZ_OID, VerejneCa.PG_SUB, VerejneCa.PG_ROOT)

    private fun vm(u: ZaznamUloziste, nacti: (ByteArray, CharArray) -> VysledekNacteni, ladici: Boolean = true) =
        DiagnostikaCertifikatuViewModel(u, SpravaKlicuPlatforma(u, ladici), nacti, d, d)

    private fun nulove(h: CharArray) = h.all { it == '\u0000' }

    /** Produkční `.p12`: žádné volání úložiště ani podepisovače; golden test se nespustí; zprávy bez EIČ. */
    @Test
    fun produkcniBezJakehokoliVolaniUloziste() {
        val u = ZaznamUloziste()
        val v = vm(u, { _, _ -> prod })
        v.nacti(ByteArray(10), "tajne".toCharArray())
        v.ulozKlic()
        v.goldenTest()
        assertEquals(emptyList(), u.volani)
        assertFalse(v.drziP12)
        assertNull(v.stav.value.podpis)
        assertEquals(
            listOf(
                "✖ Nejdřív uložte klíč nebo načtěte uložený",
                "✖ Není načtený playground certifikát",
                DiagnostikaCertifikatuViewModel.PRODUKCNI,
            ),
            v.stav.value.zpravy,
        )
        // PG načtený po produkčním: produkční stav nic nezanechal
        val v2 = vm(u, { _, _ -> pg })
        v2.nacti(ByteArray(10), CharArray(1))
        assertTrue(v2.drziP12)
    }

    /** Další načtení zavře předchozí playground `.p12`: produkční po PG → nic se nedrží, nelze uložit. */
    @Test
    fun produkcniPoPlaygroundZavrePredchozi() {
        val u = ZaznamUloziste()
        var vysledek: VysledekNacteni = pg
        val v = vm(u, { _, _ -> vysledek })
        v.nacti(ByteArray(10), CharArray(1))
        assertTrue(v.drziP12)
        assertTrue(v.stav.value.lzeUlozit)
        vysledek = prod
        v.nacti(ByteArray(10), CharArray(1))
        assertFalse(v.drziP12)
        assertFalse(v.stav.value.lzeUlozit)
        assertEquals(emptyList(), v.stav.value.popis, "popis PG certifikátu se smaže")
        v.ulozKlic()
        assertEquals(emptyList(), u.volani)
    }

    /** Výjimka z načtení `.p12` → zpráva jen se `simpleName`, heslo vynulováno, krok skončí. */
    @Test
    fun hesloVynulovanoPriVyjimce() {
        val u = ZaznamUloziste()
        val v = vm(u, { _, _ -> throw IllegalStateException("TAJNE heslo") })
        val h = "tajne".toCharArray()
        v.nacti(ByteArray(10), h)
        assertTrue(nulove(h))
        // JVM: obnova stack trace korutin může přidat kopii výjimky jako příčinu (`…<IllegalStateException`)
        val z = v.stav.value.zpravy.single()
        assertTrue(z.startsWith("✖ Načtení .p12: IllegalStateException"), z)
        assertFalse("TAJNE" in z, z)
        assertFalse(v.stav.value.prace)
    }

    /** Běží-li jiný krok, nové načtení se odmítne a jeho heslo se vynuluje hned; po doběhnutí i první heslo. */
    @Test
    fun hesloVynulovanoIPriOdmitnutemKroku() {
        val u = ZaznamUloziste()
        val pomaly = StandardTestDispatcher(d.scheduler)
        val volani = mutableListOf<Int>()
        val v = DiagnostikaCertifikatuViewModel(
            u,
            SpravaKlicuPlatforma(u, true),
            { _, h ->
                volani += h.size
                pg
            },
            pomaly,
            pomaly,
        )
        val prvni = "prvni".toCharArray()
        v.nacti(ByteArray(10), prvni)
        assertTrue(v.stav.value.prace, "první krok čeká na výpočetní dispečer")
        val druhe = "druhe-heslo".toCharArray()
        v.nacti(ByteArray(10), druhe)
        assertTrue(nulove(druhe), "odmítnuté načtení heslo hned vynuluje")
        d.scheduler.advanceUntilIdle()
        assertTrue(nulove(prvni))
        assertFalse(v.stav.value.prace)
        assertEquals(listOf(5), volani, "načetl se jen první soubor")
        assertTrue(v.drziP12)
    }

    /** `Nedostupne` (úložiště zamčené) → `.p12` zůstává pro nový pokus; druhý pokus uloží a zavře. */
    @Test
    fun nedostupnePonechaP12() {
        val u = ZaznamUloziste()
        val v = vm(u, { _, _ -> pg })
        v.nacti(ByteArray(10), CharArray(1))
        u.ulozeni = UlozeniKlice.Nedostupne(-25308)
        v.ulozKlic()
        assertTrue(v.drziP12)
        assertTrue(v.stav.value.lzeUlozit)
        assertEquals(listOf("uloz:PLAYGROUND"), u.volani, "bez ověření")
        assertNull(v.stav.value.podpis)
        u.ulozeni = UlozeniKlice.Ulozeno(novy = false)
        v.ulozKlic()
        assertFalse(v.drziP12)
        assertEquals(listOf("uloz:PLAYGROUND", "uloz:PLAYGROUND", "overUlozeny", "podepisovac"), u.volani)
        assertNotNull(v.stav.value.podpis)
    }

    /** Jiný neúspěch uložení → `.p12` zavřen, bez ověření a bez podepisovače. */
    @Test
    fun neuspechUlozeniZavre() {
        for (vysledek in listOf(UlozeniKlice.ParNesouhlasi, UlozeniKlice.JinyKlicPodAliasem, UlozeniKlice.Chyba("x"))) {
            val u = ZaznamUloziste()
            u.ulozeni = vysledek
            val v = vm(u, { _, _ -> pg })
            v.nacti(ByteArray(10), CharArray(1))
            v.ulozKlic()
            assertFalse(v.drziP12, "$vysledek")
            assertFalse(v.stav.value.lzeUlozit, "$vysledek")
            assertEquals(listOf("uloz:PLAYGROUND"), u.volani, "$vysledek")
            assertNull(v.stav.value.podpis)
        }
    }

    /** Ověření uloženého klíče neprojde → žádný podepisovač (golden test se nespustí). */
    @Test
    fun overeniNesouhlasiBezPodepisovace() {
        val u = ZaznamUloziste()
        u.overeni = OvereniKlice.Nesouhlasi
        val v = vm(u, { _, _ -> pg })
        v.nacti(ByteArray(10), CharArray(1))
        v.ulozKlic()
        assertNull(v.stav.value.podpis)
        assertFalse(u.volani.contains("podepisovac"))
        v.goldenTest()
        assertEquals("✖ Nejdřív uložte klíč nebo načtěte uložený", v.stav.value.zpravy.first())
    }

    /** Adaptér v debug s PRODUKCE: `Chyba("produkceVDebug")` bez **jakéhokoli** volání úložiště. */
    @Test
    fun adapterVDebugBezJakehokoliVolani() {
        val u = ZaznamUloziste()
        val leaf = assertIs<VysledekDer.Ok>(DerCteni.certifikat(SyntetickeCertifikaty.LEAF_PROD, MAX_DER_CA_B)).udaje
        val ca = listOf(VerejneCa.PROD_SUB, VerejneCa.PROD_ROOT).map {
            assertIs<VysledekDer.Ok>(DerCteni.certifikat(it, MAX_DER_CA_B)).udaje
        }
        val o = assertIs<VerdiktProstredi.Shoda>(
            KontrolaProstrediCertifikatu.vyhodnot(leaf, ca, EetEnvironment.PRODUKCE),
        ).overeny
        val p12 = NactenyP12.testovaci(SyntetickeCertifikaty.LEAF_PROD, emptyList())
        val a = SpravaKlicuPlatforma(u, jeLadici = true)
        assertEquals(UlozeniKlice.Chyba(SpravaKlicuPlatforma.PRODUKCE_V_DEBUG), a.uloz(o, p12, "i"))
        assertEquals(emptyList(), u.volani)
        assertEquals("SpravaKlicuPlatforma(ladici=true)", a.toString())
        // ostatní metody delegují (ověření, mazání a zapsané nejsou zápis klíče)
        assertEquals(OvereniKlice.Ok, a.overUlozeny(EetEnvironment.PRODUKCE, o.alias, o.leaf.der))
        assertTrue(a.smaz(EetEnvironment.PRODUKCE, o.alias))
        assertEquals(emptySet(), a.zapsaneVTomtoBehu())
        assertEquals(listOf("overUlozeny", "smaz", "zapsane"), u.volani)
    }
}
