package cz.ok3nko.pokladna.prodej

import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.QrRezervace
import cz.ok3nko.pokladna.jadro.StavProdeje
import cz.ok3nko.pokladna.jadro.TypOperace
import cz.ok3nko.pokladna.jadro.VlastnikVysledku
import cz.ok3nko.pokladna.jadro.hotova
import cz.ok3nko.pokladna.jadro.testQr
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.predvolby.NactenePredvolby
import cz.ok3nko.pokladna.predvolby.Predvolba
import cz.ok3nko.pokladna.predvolby.PredvolbyZdroj
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.prostredi.overeneProTest
import cz.ok3nko.pokladna.qr.HlaskaZaplaceno
import cz.ok3nko.pokladna.qr.QrPlatbaViewModel
import cz.ok3nko.pokladna.qr.UdalostQr
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Kombinovaná platba přes Prodej i QR obrazovku nad **jednou** relací, jako v aplikaci (docs/50 kap. 5): nejasný
 * výsledek, dvojí stisk a potvrzení času nesmí převzatou hotovost ztratit ani zaevidovat dvakrát.
 */
@OptIn(JenProTesty::class)
class KombinovanaPlatbaTokTest {
    private class Predvolby : PredvolbyZdroj {
        override val predvolby: StateFlow<NactenePredvolby> = MutableStateFlow(NactenePredvolby(emptyList(), true))
    }

    private val hotove = Halere(10_000)
    private val rezervace = QrRezervace(CISLO, Halere(26_000), Halere(36_000), 1_800_000_000L)
    private val trzba = hotova(8, "2710000008", hotove)

    private class S(private val scope: TestScope, val jadro: FakeJadro) {
        private val zdroj = FakeZdroj(jadro)
        val relace = ProdejRelace(zdroj, scope.backgroundScope)

        /** Navigace na Potvrzení z obou obrazovek dohromady (`prodej:id`, `qr:id`). */
        val potvrzeni = mutableListOf<String>()
        val prodej = ProdejViewModel(
            zdroj,
            relace,
            Predvolby(),
            object : NastaveniProdeje {},
            qrZapnuto = true,
            vychoziPopisZdroj = { "Zboží" },
        )
        val fake get() = jadro.prodej
        val stav get() = prodej.uiState.value

        init {
            scope.backgroundScope.launch { prodej.otevreniPotvrzeni.collect { potvrzeni += "prodej:$it" } }
        }

        fun otevriQr(cislo: String = CISLO): QrPlatbaViewModel {
            val vm = QrPlatbaViewModel(cislo, zdroj, relace, SestaveniInfo(overeneProTest(true)))
            scope.backgroundScope.launch {
                vm.udalosti.collect { if (it is UdalostQr.Potvrzeni) potvrzeni += "qr:${it.trzbaId}" }
            }
            return vm
        }

        fun nejasny() {
            fake.hotovostZaQr = ProdejVysledek.Chyba("x")
            fake.posledniPoHotovostiZaQr = ProdejVysledek.Chyba("cteni")
        }

        fun neverohodnyCas() {
            fake.blokaceCasu = TestovaciTovarny.neverohodnyCas(potvrditLze = true)
        }

        fun zeptejSeAProdej() {
            prodej.zeptejSeNaZruseniQr(assertNotNull(stav.nedokoncenaQr))
            prodej.prodatZaHotove()
        }
    }

    /** Košík 360 Kč a jeho otevřená rezervace: 100 Kč hotově, 260 Kč QR. */
    private fun TestScope.sKombinaci(): S {
        val j = FakeJadro()
        j.prodej.rezervuj = ProdejVysledek.Ok(rezervace)
        j.prodej.sestav = ProdejVysledek.Ok(testQr(kc = 260))
        val s = S(this, j)
        repeat(2) { s.prodej.pridejPredvolbu(Predvolba(1, "Med", Halere(18_000))) }
        s.prodej.qr(hotove)
        assertEquals(CISLO, s.stav.rezervaceKosiku)
        return s
    }

    private fun QrPlatbaViewModel.potvrdCasTelefonu() {
        hodinySpravne()
        zmenVstupCasu(assertNotNull(uiState.value.cas.dialog).datum)
        potvrdCas()
    }

    // --- navigace a košík ---

    @Test
    fun uspechOtevrePotvrzeniJednouPodleVlastnika() = testVm {
        val zQr = sKombinaci()
        zQr.otevriQr().prodatZaHotove()
        assertEquals(listOf("qr:8"), zQr.potvrzeni)
        assertTrue(zQr.stav.kosik.isEmpty())

        val zProdeje = sKombinaci()
        zProdeje.otevriQr()
        zProdeje.zeptejSeAProdej()
        assertEquals(listOf("prodej:8"), zProdeje.potvrzeni)
        assertTrue(zProdeje.stav.kosik.isEmpty())
    }

    /** Košík nejde po rezervaci změnit; tržba za převzatou hotovost ho vyprázdní celý. */
    @Test
    fun kosikSOtevrenouKombinaciNejdeZmenit() = testVm {
        val s = sKombinaci()
        s.prodej.pridejPredvolbu(Predvolba(2, "Čaj", Halere(8_000)))
        assertEquals(listOf("Med"), s.stav.kosik.map { it.nazev })
        s.zeptejSeAProdej()
        assertEquals(listOf("prodej:8"), s.potvrzeni)
        assertTrue(s.stav.kosik.isEmpty())
    }

    /** Košík, který k otevřené QR nepatří (po restartu aplikace), je jiný nákup: tržba za hotovost ho nesmí smazat. */
    @Test
    fun jinyKosikProdejHotovostiNesmaze() = testVm {
        val j = FakeJadro()
        j.prodej.rezervace = rezervace
        j.prodej.hotovostZaQr = ProdejVysledek.Ok(trzba)
        val s = S(this, j)
        s.prodej.pridejPredvolbu(Predvolba(2, "Čaj", Halere(8_000)))
        s.zeptejSeAProdej()
        assertEquals(listOf("prodej:8"), s.potvrzeni)
        assertEquals(listOf("Čaj"), s.stav.kosik.map { it.nazev })
    }

    /** Kombinace zrušená na QR obrazovce a z téhož košíku nová QR: košík drží nová a „Zaplaceno“ dá jednu tržbu. */
    @Test
    fun druhaQrPoZruseniPrvniProdaJednou() = testVm {
        val s = sKombinaci()
        val prvni = s.otevriQr()
        prvni.zrus()
        assertTrue(s.stav.lzeMenitKosik && s.stav.lzeHotove)

        val nova = "2710000003"
        s.fake.rezervuj = ProdejVysledek.Ok(QrRezervace(nova, Halere(36_000), Halere(36_000), 1_800_000_100L))
        s.fake.zaplaceno = ProdejVysledek.Ok(hotova(5, nova, Halere(36_000)))
        s.prodej.qr()
        val druha = s.otevriQr(nova)
        prvni.potvrdZaplaceno() // obrazovka zrušené QR už nic nezaeviduje
        assertEquals(0, s.fake.pocetZaplaceno)
        s.prodej.pridejPredvolbu(Predvolba(2, "Čaj", Halere(8_000)))
        s.prodej.hotove()
        assertEquals(nova, s.stav.rezervaceKosiku)
        assertEquals(2, s.stav.kosik.single().mnozstvi)

        druha.potvrdZaplaceno()
        druha.potvrdZaplaceno()
        assertEquals(listOf(Triple(nova, Halere(36_000), Halere(0))), s.fake.zaplacenoVolani)
        assertEquals(listOf("qr:5"), s.potvrzeni)
        assertTrue(s.stav.kosik.isEmpty())
        assertEquals(0, s.fake.pocetProdeju)
    }

    /** Kombinace z košíku propadla po volbě nového čísla: drží ho, dokud se nezaeviduje převzatá hotovost. */
    @Test
    fun propadlaKombinaceProdejemHotovostiKosikVyprazdni() = testVm {
        val s = sKombinaci()
        s.fake.rezervace = null
        s.jadro.upozorneniFlow.value =
            listOf(UpozorneniPriOtevreni.PropadlaQrPoRestartu(CISLO, 1_800_000_000L, 26_000L, 36_000L))
        s.relace.oznamZmenuRezervace()
        s.prodej.hotove()
        assertEquals(0, s.fake.pocetProdeju)
        assertEquals(CISLO, s.stav.rezervaceKosiku)

        s.prodej.zeptejSeNaNeprislou(s.stav.propadleQr.single())
        s.prodej.prodatPropadlouZaHotove()
        s.jadro.upozorneniFlow.value = emptyList() // core kartu po odmítnutí odebere
        assertEquals(listOf(CISLO), s.fake.odmitnutaSHotovosti)
        assertEquals(listOf("prodej:8"), s.potvrzeni)
        assertTrue(s.stav.kosik.isEmpty())
        s.relace.novy()
        s.prodej.hotove()
        assertEquals(0, s.fake.pocetProdeju, "prázdný košík nejde prodat podruhé")
    }

    // --- nejasný výsledek ---

    /** Nejasný výsledek z QR obrazovky, obsluha odešla: vyřeší ho karta v Prodeji, bez druhého prodeje a navigace. */
    @Test
    fun nejasnyZQrObrazovkySeVyresiVProdeji() = testVm {
        val s = sKombinaci()
        val karta = assertNotNull(s.stav.nedokoncenaQr)
        s.nejasny()
        s.fake.rezervace = null // commit proběhl, ztratil se jen výsledek
        s.relace.zrusQrProdejHotove(CISLO, hotove, VlastnikVysledku.QR)
        assertEquals(TypOperace.QR_PRODEJ_HOTOVE, assertIs<StavProdeje.Nejasny>(s.stav.stavProdeje).typ)
        assertEquals(2, s.stav.kosik.single().mnozstvi, "do ověření košík zůstává")
        assertEquals(false, s.stav.ciselnikVidet, "zakázaný číselník uvolní místo kartě")
        // dokud není jasno, nejde prodat ani zrušit nic dalšího (ani z dialogu otevřeného dřív)
        s.prodej.hotove()
        s.prodej.zeptejSeNaZruseniQr(karta)
        s.prodej.prodatZaHotove()
        assertEquals(HlaskaQr.Obsazeno, s.stav.qrHlaska)
        assertEquals(0, s.fake.pocetProdeju)
        assertEquals(1, s.fake.zrusenaSHotovosti.size)

        s.fake.posledni = ProdejVysledek.Ok(trzba)
        s.prodej.overZnovu()
        assertTrue(assertIs<StavProdeje.Hotovo>(s.stav.stavProdeje).dohledana)
        assertEquals(8L, s.stav.hotovoId?.hodnota, "karta nabídne otevření tržby")
        assertTrue(s.stav.kosik.isEmpty())
        assertNull(s.stav.nedokoncenaQr)
        assertEquals(emptyList(), s.potvrzeni)
        assertEquals(1, s.fake.zrusenaSHotovosti.size, "ověření nic neprodává")
    }

    /** Ověření zjistí, že se nic neuložilo: košík i karta zůstanou a prodej hotovosti jde zopakovat. */
    @Test
    fun nejasnyKteryNevzniklJdeZopakovat() = testVm {
        val s = sKombinaci()
        s.nejasny()
        s.relace.zrusQrProdejHotove(CISLO, hotove, VlastnikVysledku.QR)
        s.fake.posledni = ProdejVysledek.Ok(null)
        s.prodej.overZnovu()
        assertIs<StavProdeje.Selhal>(s.relace.stav.value)
        assertEquals(2, s.stav.kosik.single().mnozstvi)
        assertEquals(hotove, s.stav.nedokoncenaQr?.castHotove, "převzatá hotovost je dál na kartě")

        s.fake.posledniPoHotovostiZaQr = null
        s.fake.hotovostZaQr = ProdejVysledek.Ok(trzba)
        s.zeptejSeAProdej()
        assertEquals(listOf("prodej:8"), s.potvrzeni)
        assertTrue(s.stav.kosik.isEmpty())
    }

    /** Znovu otevřená QR obrazovka (stisk si nepamatuje) převezme ověřený výsledek a naviguje jednou. */
    @Test
    fun nejasnyOverenyZNoveQrObrazovkyNavigujeJednou() = testVm {
        val s = sKombinaci()
        s.nejasny()
        s.relace.zrusQrProdejHotove(CISLO, hotove, VlastnikVysledku.QR)
        val vm = s.otevriQr()
        assertTrue(vm.uiState.value.nejasnaHotovost)
        s.fake.posledni = ProdejVysledek.Ok(trzba)
        vm.overZnovu()
        assertEquals(listOf("qr:8"), s.potvrzeni)
        assertTrue(s.stav.kosik.isEmpty())
    }

    @Test
    fun nejasnaPropadlaSeOveriZKarty() = testVm {
        val j = FakeJadro()
        j.upozorneniFlow.value =
            listOf(UpozorneniPriOtevreni.PropadlaQrPoRestartu(CISLO, 1_700_000_000L, 26_000L, 36_000L))
        val s = S(this, j)
        s.nejasny()
        s.prodej.zeptejSeNaNeprislou(s.stav.propadleQr.single())
        s.prodej.prodatPropadlouZaHotove()
        assertIs<StavProdeje.Nejasny>(s.stav.stavProdeje)
        s.fake.posledni = ProdejVysledek.Ok(trzba)
        s.prodej.overZnovu()
        assertEquals(listOf("prodej:8"), s.potvrzeni)
        assertEquals(1, s.fake.odmitnutaSHotovosti.size)
    }

    // --- dvojí stisk ---

    @Test
    fun dvojiStiskProdaJednou() = testVm {
        val s = sKombinaci()
        val vm = s.otevriQr()
        s.fake.branaQr = CompletableDeferred()
        vm.prodatZaHotove()
        vm.prodatZaHotove()
        vm.potvrdZaplaceno()
        s.zeptejSeAProdej()
        s.fake.branaQr!!.complete(Unit)
        assertEquals(listOf(CISLO), s.fake.zrusenaSHotovosti)
        assertEquals(0, s.fake.pocetZaplaceno)
        assertEquals(listOf("qr:8"), s.potvrzeni)
        // stisk na starém dialogu po dokončení už také nic nespustí
        vm.prodatZaHotove()
        assertEquals(1, s.fake.zrusenaSHotovosti.size)
    }

    // --- potvrzení času ---

    /** V Prodeji se po potvrzení času nic samo neopakuje; košík i karta zůstanou a obsluha akci spustí znovu. */
    @Test
    fun vProdejiSePoPotvrzeniCasuNicNeopakuje() = testVm {
        val s = sKombinaci()
        s.neverohodnyCas()
        s.zeptejSeAProdej()
        assertTrue(s.stav.cas.blokuje)
        assertEquals(StavProdeje.Volny, s.relace.stav.value)
        s.prodej.hodinySpravne()
        s.prodej.zmenVstupCasu(assertNotNull(s.stav.cas.dialog).datum)
        s.prodej.potvrdCas()
        assertEquals(1, s.fake.pocetPotvrdCas)
        assertEquals(1, s.fake.zrusenaSHotovosti.size)
        assertEquals(2, s.stav.kosik.single().mnozstvi)

        s.zeptejSeAProdej()
        assertEquals(2, s.fake.zrusenaSHotovosti.size)
        assertEquals(listOf("prodej:8"), s.potvrzeni)
    }

    /** Dva nevěrohodné pokusy po sobě: opakuje se ten poslední, ne ten, který obsluha opustila. */
    @Test
    fun poZmeneVolbySeOpakujeJenPosledniOperace() = testVm {
        val naZaplaceno = sKombinaci()
        naZaplaceno.neverohodnyCas()
        naZaplaceno.otevriQr().run {
            prodatZaHotove()
            zaplaceno()
            potvrdZaplaceno()
            potvrdCasTelefonu()
        }
        assertEquals(1, naZaplaceno.fake.zrusenaSHotovosti.size)
        assertEquals(2, naZaplaceno.fake.pocetZaplaceno)

        val naHotovost = sKombinaci()
        naHotovost.neverohodnyCas()
        naHotovost.otevriQr().run {
            zaplaceno()
            potvrdZaplaceno()
            zeptejSeNaZruseni()
            prodatZaHotove()
            potvrdCasTelefonu()
        }
        assertEquals(2, naHotovost.fake.zrusenaSHotovosti.size)
        assertEquals(1, naHotovost.fake.pocetZaplaceno)
        assertEquals(listOf("qr:8"), naHotovost.potvrzeni)
    }

    /** Volba změněná, zatímco se potvrzení času zapisuje, opakování zahodí. */
    @Test
    fun volbaBehemPotvrzovaniCasuZahodiOpakovani() = testVm {
        val s = sKombinaci()
        s.neverohodnyCas()
        s.fake.branaPotvrdCas = CompletableDeferred()
        s.otevriQr().run {
            prodatZaHotove()
            potvrdCasTelefonu()
            zaplaceno()
        }
        s.fake.branaPotvrdCas!!.complete(Unit)
        assertEquals(1, s.fake.zrusenaSHotovosti.size)
        assertEquals(0, s.fake.pocetZaplaceno)
    }

    @Test
    fun dvojiPotvrzeniCasuZopakujeProdejJednou() = testVm {
        val s = sKombinaci()
        s.neverohodnyCas()
        s.fake.branaPotvrdCas = CompletableDeferred()
        s.otevriQr().run {
            prodatZaHotove()
            potvrdCasTelefonu()
            potvrdCas()
        }
        s.fake.branaPotvrdCas!!.complete(Unit)
        assertEquals(1, s.fake.pocetPotvrdCas)
        assertEquals(2, s.fake.zrusenaSHotovosti.size)
        assertEquals(listOf("qr:8"), s.potvrzeni)
    }

    /** Opakovaný prodej narazí na nový nevěrohodný čas: i druhé potvrzení opakuje prodej hotovosti. */
    @Test
    fun opakovanyNeverohodnyCasDrziTutezOperaci() = testVm {
        val s = sKombinaci()
        val vm = s.otevriQr()
        s.neverohodnyCas()
        vm.prodatZaHotove()
        vm.hodinySpravne()
        vm.zmenVstupCasu(assertNotNull(vm.uiState.value.cas.dialog).datum)
        // potvrzení projde a čas se zdá v pořádku, prodej ale dostane nový verdikt
        s.fake.potvrdCasVynuceny = ProdejVysledek.Ok(Unit)
        s.fake.overCasVynuceny = ProdejVysledek.Ok(Unit)
        vm.potvrdCas()
        assertEquals(2, s.fake.zrusenaSHotovosti.size)
        assertEquals(HlaskaZaplaceno.NEVEROHODNY_CAS, vm.uiState.value.hlaska)
        assertTrue(vm.uiState.value.hlaskaHotovosti)

        s.fake.potvrdCasVynuceny = null
        s.fake.overCasVynuceny = null
        vm.potvrdCasTelefonu()
        assertEquals(3, s.fake.zrusenaSHotovosti.size)
        assertEquals(0, s.fake.pocetZaplaceno)
        assertEquals(listOf("qr:8"), s.potvrzeni)
    }

    private companion object {
        const val CISLO = "2710000002"
    }
}
