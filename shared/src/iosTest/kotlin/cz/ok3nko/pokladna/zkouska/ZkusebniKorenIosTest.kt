package cz.ok3nko.pokladna.zkouska

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.di.zakladniModulIos
import cz.ok3nko.pokladna.pozadi.RelaceDb
import cz.ok3nko.pokladna.prostredi.DuvodBlokace
import cz.ok3nko.pokladna.prostredi.PovolenaDb
import cz.ok3nko.pokladna.prostredi.Provoz
import cz.ok3nko.pokladna.prostredi.StavStartu
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import org.koin.compose.KoinIsolatedContext
import org.koin.compose.getKoin
import org.koin.compose.koinInject
import org.koin.core.Koin
import org.koin.core.module.Module
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * docs/56 kap. 3.3, 4.1: kořen zkoušky pustí obsah jen nad grafem svého běhu a hlásí řízení, odkdy a dokdy strom graf
 * čte. Okolní strom má ostrý graf i ostré úložiště ViewModelů, jako v aplikaci.
 */
class ZkusebniKorenIosTest {
    private val domov = TestovaciDomov()
    private val log = ZaznamLogu()
    private val udalosti = mutableListOf<String>()
    private val behy = mutableListOf<ZkusebniBeh>()
    private val ostraRelace = relace(EetEnvironment.PRODUKCE)
    private val ostryVlastnik = VlastnikVmTestu()
    private val ostry = koinApplication {
        modules(
            module {
                single<StavStartu> { stavHlavni() }
                single { ostraRelace }
            },
        )
    }

    @AfterTest
    fun uklid() {
        behy.forEach { it.zavriGraf() }
        ostry.close()
        domov.smaz()
    }

    private fun relace(vararg prostredi: EetEnvironment) = RelaceDb(
        povolene = prostredi.map { PovolenaDb(it, RezimDb.PLNY) }.toSet(),
        produkcePovolena = false,
        scope = CoroutineScope(Job()),
        logger = null,
    ) { _, _ -> error("DB se v testu neotevírá") }

    /** Běh se skutečným grafem zkoušky; [podvrh] v něm nahradí vybrané služby. */
    private fun beh(podvrh: Module = module { }): ZkusebniBeh {
        val zaklad = module { includes(zakladniModulIos(null, log.logger), podvrh) }
        return assertNotNull(novyZkusebniBeh(zaklad = zaklad)).also(behy::add)
    }

    /** Graf, který hlásí každé čtení stavu startu. */
    private fun sledovanyBeh(nazev: String = "") = beh(
        module {
            factory<StavStartu> {
                udalosti += "graf$nazev"
                stavZkousky()
            }
        },
    ).also { udalosti.clear() }

    @Composable
    private fun VOstreCasti(obsah: @Composable () -> Unit) = KoinIsolatedContext(ostry) {
        CompositionLocalProvider(LocalViewModelStoreOwner provides ostryVlastnik) {
            PokladnaTheme(darkTheme = false, content = obsah)
        }
    }

    /** Obsah, který hlásí složení i každý způsob, jakým se po odebrání dozví o konci. */
    @Composable
    private fun SledovanyObsah(nazev: String = "") {
        remember { udalosti += "obsah$nazev" }
        remember { OhlasZapomenuti("zapomenuto$nazev") }
        DisposableEffect(Unit) { onDispose { udalosti += "dispose$nazev" } }
    }

    private inner class OhlasZapomenuti(private val nazev: String) : RememberObserver {
        override fun onRemembered() = Unit

        override fun onForgotten() {
            udalosti += nazev
        }

        override fun onAbandoned() = Unit
    }

    // --- graf a ViewModely ---

    @Test
    fun obsahVidiJenGrafAViewModelySvehoBehu() {
        val beh = beh()
        var koin: Koin? = null
        var stav: StavStartu? = null
        var relace: RelaceDb? = null
        var vlastnik: ViewModelStoreOwner? = null
        sObrazem({
            VOstreCasti {
                ZkusebniKoren(beh, FakeRizeniZkousky()) {
                    koin = getKoin()
                    stav = koinInject()
                    relace = koinInject()
                    vlastnik = LocalViewModelStoreOwner.current
                }
            }
        }) {}
        assertSame(beh.koin, koin)
        assertEquals(Provoz.ZKUSEBNI, assertIs<StavStartu.Povoleno>(stav).overene.provoz)
        assertSame(beh.relace, relace)
        assertEquals(EetEnvironment.PLAYGROUND, relace?.prostredi)
        assertSame(beh.vlastnikVm, vlastnik)
        assertEquals(emptyList(), log.radky.vse())
    }

    @Test
    fun overKorenPoznaKazdyPodvrh() {
        val beh = beh()
        val stav = stavZkousky()
        assertNull(overKoren(beh, beh.koin, stav, beh.relace))

        assertEquals(ChybaKorene.JINY_KOIN, overKoren(beh, ostry.koin, stav, beh.relace))
        assertEquals(ChybaKorene.JINY_KOIN, overKoren(beh, beh().koin, stav, beh.relace), "jiný běh zkoušky")

        val spatneStavy = listOf(
            stavHlavni(),
            stavHlavni(ladici = false),
            StavStartu.Zablokovano(DuvodBlokace.CHYBA_CTENI, "debug"),
        )
        for (s in spatneStavy) assertEquals(ChybaKorene.JINY_PROVOZ, overKoren(beh, beh.koin, s, beh.relace), "$s")

        // i stejné prostředí: rozhoduje instance, jiná relace = jiná evidence
        assertEquals(ChybaKorene.JINA_RELACE, overKoren(beh, beh.koin, stav, relace(EetEnvironment.PLAYGROUND)))

        for (r in listOf(relace(EetEnvironment.PRODUKCE), relace())) {
            val podvrzeny = beh(module { single { r } })
            assertEquals(
                ChybaKorene.JINE_PROSTREDI,
                overKoren(podvrzeny, podvrzeny.koin, stav, podvrzeny.relace),
                "${r.prostredi}",
            )
        }
    }

    /** Podvržený graf: prodej se nesloží, důvod je v logu a tlačítko na kartě zkoušku ukončí. */
    @Test
    fun podvrzenyGrafUkazeMistoProdejeKartuSUkoncenim() {
        val podvrhy = mapOf(
            ChybaKorene.JINY_PROVOZ to module { single<StavStartu> { stavHlavni() } },
            ChybaKorene.JINA_RELACE to module { factory { relace(EetEnvironment.PLAYGROUND) } },
            ChybaKorene.JINE_PROSTREDI to module { single { relace(EetEnvironment.PRODUKCE) } },
        )
        for ((chyba, podvrh) in podvrhy) {
            val beh = beh(podvrh)
            var slozen = false
            log.radky.vymaz()
            sObrazem({ VOstreCasti { ZkusebniKoren(beh, FakeRizeniZkousky()) { slozen = true } } }) { obraz ->
                assertFalse(slozen, "$chyba")
                assertEquals(listOf("$TAG_ZKOUSKY kořen zkoušky: ${chyba.name}"), log.radky.vse())
                assertFalse(beh.ukonceno.value)
                for (y in 0 until ObrazIos.VYSKA step KROK_DOTYKU) {
                    if (!beh.ukonceno.value) obraz.tukni(ObrazIos.SIRKA / 2, y)
                }
                assertTrue(beh.ukonceno.value, "$chyba: karta nejde ukončit")
                assertFalse(slozen, "$chyba")
            }
        }
    }

    // --- hlášení stromu ---

    @Test
    fun stromSeHlasiPredPrvnimCtenimGrafu() {
        val beh = sledovanyBeh()
        sObrazem({ VOstreCasti { ZkusebniKoren(beh, FakeRizeniZkousky(udalosti)) { SledovanyObsah() } } }) { obraz ->
            obraz.prekresli()
            assertEquals(listOf("slozen", "graf", "obsah"), udalosti)
        }
    }

    /** Odebrání z kompozice i zánik celé kompozice (zavřené okno): hlášení až po všem, co obsah drží. */
    @Test
    fun stromSeOdhlasiAzPoUkliduCelehoObsahu() {
        for (zanikOkna in listOf(false, true)) {
            val beh = sledovanyBeh()
            var veZkousce by mutableStateOf(true)
            sObrazem({
                VOstreCasti {
                    if (veZkousce) ZkusebniKoren(beh, FakeRizeniZkousky(udalosti)) { SledovanyObsah() }
                }
            }) { obraz ->
                udalosti.clear()
                if (!zanikOkna) {
                    veZkousce = false
                    obraz.prekresli()
                    assertEquals(OBSAH_PAK_ODEBRAN, udalosti.uklid())
                }
            }
            assertEquals(OBSAH_PAK_ODEBRAN, udalosti.uklid(), "zánik okna: $zanikOkna")
        }
    }

    /** Pořadí uvnitř obsahu je věc Compose; záleží na tom, že odhlášení je poslední a jediné. */
    private fun List<String>.uklid() = dropLast(1).toSet() to lastOrNull()

    @Test
    fun skoncenyBehSeNeslozi() {
        val beh = sledovanyBeh()
        val rizeni = FakeRizeniZkousky(udalosti, pusti = false)
        sObrazem({ VOstreCasti { ZkusebniKoren(beh, rizeni) { SledovanyObsah() } } }) { obraz ->
            obraz.prekresli()
            // ani obsah, ani čtení grafu (kontrola kořene)
            assertEquals(listOf("slozen"), udalosti)
        }
    }

    /** Složení, které skončilo výjimkou: nehlášený strom by zavření grafu zdržel navždy. */
    @Test
    fun nedokonceneSlozeniSeOdhlasi() {
        val beh = sledovanyBeh()
        val rizeni = FakeRizeniZkousky(udalosti)
        assertFails { sObrazem({ VOstreCasti { ZkusebniKoren(beh, rizeni) { error("obsah") } } }) {} }
        assertEquals(listOf("slozen", "graf", "odebran"), udalosti)
    }

    /** Nový běh hned po starém: jeho strom začne od nuly a starý se odhlásí až po svém úklidu. */
    @Test
    fun novyBehMaVlastniStrom() {
        val prvni = sledovanyBeh("1")
        val druhy = sledovanyBeh("2")
        val nazev = { b: ZkusebniBeh -> if (b === prvni) "1" else "2" }
        val rizeni = FakeRizeniZkousky(udalosti, nazev = nazev)
        var beh by mutableStateOf(prvni)
        val videne = mutableListOf<Koin>()
        sObrazem({
            VOstreCasti {
                val b = beh
                ZkusebniKoren(b, rizeni) {
                    val koin = getKoin()
                    remember { videne += koin }
                    SledovanyObsah(nazev(b))
                }
            }
        }) { obraz ->
            udalosti.clear()
            beh = druhy
            obraz.prekresli()
            assertEquals(listOf("slozen2", "graf2", "obsah2"), udalosti.filter { it.endsWith("2") })
            assertEquals(setOf("dispose1", "zapomenuto1") to "odebran1", udalosti.filter { it.endsWith("1") }.uklid())
            assertEquals(listOf(prvni.koin, druhy.koin), videne)
        }
    }

    private companion object {
        /** Menší než výška tlačítka. */
        const val KROK_DOTYKU = 20
        val OBSAH_PAK_ODEBRAN = setOf("dispose", "zapomenuto") to "odebran"
    }
}
