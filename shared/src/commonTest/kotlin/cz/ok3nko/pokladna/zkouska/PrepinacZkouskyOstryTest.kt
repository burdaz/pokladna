package cz.ok3nko.pokladna.zkouska

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** docs/45 kap. 3.5: pořadí kroků vstupu a návratu a značka „zkouška proběhla“ při všech selháních platformy. */
@OptIn(ExperimentalCoroutinesApi::class)
class PrepinacZkouskyOstryTest {
    private val operace = FakeOperaceZkousky()
    private val prepinac = PrepinacZkouskyOstry(operace)

    /** Hlavní Activity znovu v popředí. */
    private fun PrepinacZkouskyOstry.poNavratu(): StavZnacky {
        overZnacku()
        return znacka.value
    }

    // --- vstup a návrat ---

    @Test
    fun vstupUkonciStaryProcesPakZapiseZnackuATeprvePotomSpusti() = runTest {
        operace.procesBezi = true
        assertEquals(StavZnacky.NENI, prepinac.poNavratu())
        val kontext = Any()

        assertEquals(VysledekOtevreni.OTEVRENA, prepinac.otevri(nova = true, kontext = kontext))

        assertEquals(listOf("ukonci", "zapis", "priprav", "spust-nova"), operace.kroky)
        assertSame(kontext, operace.posledniKontext)
        // ostrá navigace zmizí hned, ne až po návratu do popředí
        assertEquals(StavZnacky.JE, prepinac.znacka.value)
        assertEquals(StavZnacky.JE, prepinac.poNavratu())
    }

    @Test
    fun navratUkonciProcesDrivNezSmazeZnacku() = runTest {
        prepinac.overZnacku()
        prepinac.otevri(nova = true, kontext = null)
        operace.kroky.clear()

        prepinac.potvrdNavrat()

        assertEquals(listOf("ukonci", "smaz"), operace.kroky)
        assertFalse(operace.procesBezi)
        assertFalse(operace.znackaNaDisku)
        assertEquals(StavZnacky.NENI, prepinac.poNavratu())
    }

    @Test
    fun behemUkoncovaniProcesuZnackaTrvaAOstraNavigaceSeNeotevre() = runTest {
        prepinac.overZnacku()
        prepinac.otevri(nova = true, kontext = null)
        operace.branaUkonceni = CompletableDeferred()

        val navrat = launch { prepinac.potvrdNavrat() }
        runCurrent()
        assertTrue(operace.znackaNaDisku)
        assertEquals(StavZnacky.JE, prepinac.poNavratu())

        operace.branaUkonceni!!.complete(Unit)
        navrat.join()
        assertEquals(StavZnacky.NENI, prepinac.znacka.value)
    }

    @Test
    fun navratSNeukoncenymProcesemPresToUvolniOstrouCast() = runTest {
        prepinac.overZnacku()
        prepinac.otevri(nova = true, kontext = null)
        operace.ukonceniSelze = true

        prepinac.potvrdNavrat()

        // bez značky se zkouška po návratu do popředí sama ukončí; ostrý prodej čekat nesmí
        assertFalse(operace.znackaNaDisku)
        assertEquals(StavZnacky.NENI, prepinac.znacka.value)
    }

    @Test
    fun zpetDoZkouskyPokracujeSeStejnymiDaty() = runTest {
        operace.znackaNaDisku = true
        assertEquals(StavZnacky.JE, prepinac.poNavratu())

        assertEquals(VysledekOtevreni.OTEVRENA, prepinac.otevri(nova = false, kontext = null))

        assertEquals(listOf("ukonci", "zapis", "priprav", "spust-dal"), operace.kroky)
        assertEquals(StavZnacky.JE, prepinac.znacka.value)
        assertFalse(prepinac.nezacala.value)
    }

    // --- nespuštěno ---

    /**
     * Příprava na iPhonu trvá a může selhat. Kdyby ostrá část zmizela už při ní, zanikla by s ní i obrazovka vstupu
     * a obsluha by se o neúspěchu nedozvěděla.
     */
    @Test
    fun behemPripravyANeuspechuOstraCastZustava() = runTest {
        prepinac.overZnacku()
        val videno = mutableListOf<StavZnacky>()
        backgroundScope.launch { prepinac.znacka.collect { videno += it } }
        operace.branaPripravy = CompletableDeferred()
        operace.pripravaSelze = true
        val vysledek = async { prepinac.otevri(nova = true, kontext = null) }
        runCurrent()
        assertEquals(StavZnacky.NENI, prepinac.znacka.value)
        // aplikace na chvíli odešla na pozadí: značka na disku už je, zkouška ještě ne
        assertTrue(operace.znackaNaDisku)
        assertEquals(StavZnacky.NENI, prepinac.poNavratu())

        operace.branaPripravy!!.complete(Unit)

        assertEquals(VysledekOtevreni.NESPUSTENO, vysledek.await())
        runCurrent()
        assertEquals(listOf(StavZnacky.NENI), videno)
        assertEquals(listOf("ukonci", "zapis", "priprav", "smaz"), operace.kroky)
        assertFalse(operace.znackaNaDisku)
    }

    @Test
    fun neukoncenyProcesNovouZkouskuNespustiANicNezapise() = runTest {
        prepinac.overZnacku()
        operace.procesBezi = true
        operace.ukonceniSelze = true

        assertEquals(VysledekOtevreni.PROCES_BEZI, prepinac.otevri(nova = true, kontext = null))

        assertEquals(listOf("ukonci"), operace.kroky)
        assertFalse(operace.znackaNaDisku)
        // prodej naostro běží dál, hlášku má vstupní obrazovka
        assertEquals(StavZnacky.NENI, prepinac.poNavratu())
        assertFalse(prepinac.nezacala.value)
    }

    @Test
    fun nezapsanaZnackaZkouskuNespusti() = runTest {
        prepinac.overZnacku()
        operace.zapisSelze = true

        assertEquals(VysledekOtevreni.ZNACKA_NEZAPSANA, prepinac.otevri(nova = true, kontext = null))

        assertFalse(operace.procesBezi)
        assertTrue(operace.kroky.none { it.startsWith("spust") }, "${operace.kroky}")
        assertEquals(StavZnacky.NENI, prepinac.poNavratu())
    }

    @Test
    fun nespustenaNovaZkouskaPoSobeUklidiZnackuAOstraCastZustane() = runTest {
        prepinac.overZnacku()
        operace.spusteniSelze = true

        assertEquals(VysledekOtevreni.NESPUSTENO, prepinac.otevri(nova = true, kontext = null))

        assertFalse(operace.znackaNaDisku)
        assertEquals(StavZnacky.NENI, prepinac.poNavratu())
        assertFalse(prepinac.nezacala.value)

        // další pokus už projde
        operace.spusteniSelze = false
        assertEquals(VysledekOtevreni.OTEVRENA, prepinac.otevri(nova = true, kontext = null))
        assertEquals(StavZnacky.JE, prepinac.poNavratu())
    }

    @Test
    fun nespustenaNovaZkouskaSNesmazatelnouZnackouProdejNezablokuje() = runTest {
        prepinac.overZnacku()
        operace.spusteniSelze = true
        operace.smazaniSelze = true

        assertEquals(VysledekOtevreni.NESPUSTENO, prepinac.otevri(nova = true, kontext = null))

        assertTrue(operace.znackaNaDisku)
        assertEquals(StavZnacky.NENI, prepinac.poNavratu())
    }

    /** Zkouška proběhla: ať pokračování selže jakkoli, přechodová obrazovka zůstane a řekne proč. */
    @Test
    fun neuspesnePokracovaniNechaPrechodovouObrazovkuISData() = runTest {
        val selhani = listOf<Pair<VysledekOtevreni, (FakeOperaceZkousky) -> Unit>>(
            VysledekOtevreni.PROCES_BEZI to { it.ukonceniSelze = true },
            VysledekOtevreni.ZNACKA_NEZAPSANA to { it.zapisSelze = true },
            VysledekOtevreni.NESPUSTENO to { it.spusteniSelze = true },
        )
        for ((ocekavano, rozbij) in selhani) {
            val o = FakeOperaceZkousky(znackaNaDisku = true).also(rozbij)
            val p = PrepinacZkouskyOstry(o)
            p.overZnacku()

            assertEquals(ocekavano, p.otevri(nova = false, kontext = null))

            assertTrue(o.znackaNaDisku, "$ocekavano")
            assertTrue("smaz" !in o.kroky, "$ocekavano")
            assertEquals(StavZnacky.JE, p.poNavratu(), "$ocekavano")
            assertTrue(p.nezacala.value, "$ocekavano")

            // po potvrzení návratu hláška nezůstane pro příští zkoušku
            p.potvrdNavrat()
            assertFalse(p.nezacala.value, "$ocekavano")
        }
    }

    @Test
    fun hlaseniZeZkouskaNezacalaZmiziSDalsimOtevrenim() = runTest {
        prepinac.overZnacku()
        prepinac.otevri(nova = true, kontext = null)
        prepinac.zkouskaNezacala()
        assertTrue(prepinac.nezacala.value)
        assertEquals(StavZnacky.JE, prepinac.znacka.value)

        prepinac.otevri(nova = false, kontext = null)
        assertFalse(prepinac.nezacala.value)
    }

    // --- značku nejde smazat nebo přečíst ---

    @Test
    fun nesmazatelnaZnackaPoPotvrzeniProdejDoKonceProcesuNezablokuje() = runTest {
        operace.znackaNaDisku = true
        operace.smazaniSelze = true
        assertEquals(StavZnacky.JE, prepinac.poNavratu())

        prepinac.potvrdNavrat()

        assertEquals(StavZnacky.NENI, prepinac.znacka.value)
        repeat(3) { assertEquals(StavZnacky.NENI, prepinac.poNavratu()) }
        // restart aplikace: potvrzení neplatí, radši se ukáže znovu
        assertEquals(StavZnacky.JE, PrepinacZkouskyOstry(operace).poNavratu())
    }

    @Test
    fun poNesmazatelneZnacceDalsiZkouskaPrechodZaseUkaze() = runTest {
        operace.znackaNaDisku = true
        operace.smazaniSelze = true
        prepinac.overZnacku()
        prepinac.potvrdNavrat()

        assertEquals(VysledekOtevreni.OTEVRENA, prepinac.otevri(nova = true, kontext = null))

        assertEquals(StavZnacky.JE, prepinac.znacka.value)
        assertEquals(StavZnacky.JE, prepinac.poNavratu())
    }

    /** Potvrzení z dřívějška platí dál, když se další zkouška neotevře (ať na kterémkoli kroku). */
    @Test
    fun neotevrenaDalsiZkouskaDrivejsiPotvrzeniNezrusi() = runTest {
        val selhani = listOf<(FakeOperaceZkousky) -> Unit>(
            { it.ukonceniSelze = true },
            { it.zapisSelze = true },
            { it.spusteniSelze = true },
        )
        selhani.forEachIndexed { i, rozbij ->
            val o = FakeOperaceZkousky(znackaNaDisku = true).also { it.smazaniSelze = true }
            val p = PrepinacZkouskyOstry(o)
            p.overZnacku()
            p.potvrdNavrat()
            rozbij(o)

            assertTrue(p.otevri(nova = true, kontext = null) != VysledekOtevreni.OTEVRENA, "$i")

            assertEquals(StavZnacky.NENI, p.poNavratu(), "$i")
        }
    }

    @Test
    fun chybaCteniZnackyJePrechod() {
        operace.cteniSelze = true
        assertEquals(StavZnacky.NEZJISTENO, prepinac.znacka.value)
        assertEquals(StavZnacky.JE, prepinac.poNavratu())
    }

    // --- souběh ---

    @Test
    fun dvojiTuknutiSpustiJedinouZkousku() = runTest {
        prepinac.overZnacku()
        operace.branaUkonceni = CompletableDeferred()
        val prvni = async { prepinac.otevri(nova = true, kontext = null) }
        runCurrent()

        assertEquals(VysledekOtevreni.NESPUSTENO, prepinac.otevri(nova = true, kontext = null))

        operace.branaUkonceni!!.complete(Unit)
        assertEquals(VysledekOtevreni.OTEVRENA, prvni.await())
        assertEquals(listOf("ukonci", "zapis", "priprav", "spust-nova"), operace.kroky)
        assertFalse(prepinac.nezacala.value)
    }

    /** Rychle po sobě obě tlačítka přechodu: návrat nesmí smazat značku zkoušce, která se právě otevírá. */
    @Test
    fun potvrzeniNavratuBehemOtevreniZnackuNesmaze() = runTest {
        operace.znackaNaDisku = true
        prepinac.overZnacku()
        operace.branaSpusteni = CompletableDeferred()
        val otevreni = async { prepinac.otevri(nova = false, kontext = null) }
        runCurrent()

        prepinac.potvrdNavrat()
        assertTrue(operace.znackaNaDisku)
        assertEquals(StavZnacky.JE, prepinac.znacka.value)

        operace.branaSpusteni!!.complete(Unit)
        assertEquals(VysledekOtevreni.OTEVRENA, otevreni.await())
        assertTrue(operace.procesBezi && operace.znackaNaDisku)
    }

    @Test
    fun overeniZnackyBehemOtevirani() = runTest {
        prepinac.overZnacku()
        operace.branaUkonceni = CompletableDeferred()
        operace.branaSpusteni = CompletableDeferred()
        operace.spusteniSelze = true
        val otevreni = async { prepinac.otevri(nova = true, kontext = null) }
        runCurrent()
        // značka ještě není: ostrá část zůstává
        assertEquals(StavZnacky.NENI, prepinac.poNavratu())

        operace.branaUkonceni!!.complete(Unit)
        runCurrent()
        // značka je zapsaná, zkouška se teprve spouští
        assertEquals(StavZnacky.JE, prepinac.poNavratu())

        // systém ji nespustil: návrat do popředí mezitím nesmí nechat ostrou část zavřenou
        operace.branaSpusteni!!.complete(Unit)
        assertEquals(VysledekOtevreni.NESPUSTENO, otevreni.await())
        assertEquals(StavZnacky.NENI, prepinac.poNavratu())
    }
}
