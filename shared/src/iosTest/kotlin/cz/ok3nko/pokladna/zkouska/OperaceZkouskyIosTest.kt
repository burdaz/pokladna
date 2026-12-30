package cz.ok3nko.pokladna.zkouska

import androidx.lifecycle.ViewModel
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.db.VysledekUklidu
import cz.ok3nko.pokladna.core.db.ZnackaZkousky
import cz.ok3nko.pokladna.core.db.ulozisteZnackyZkousky
import cz.ok3nko.pokladna.di.NAZEV_SCOPE_APLIKACE
import cz.ok3nko.pokladna.pozadi.Popredi
import cz.ok3nko.pokladna.pozadi.RelaceDb
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlin.concurrent.Volatile
import kotlin.coroutines.CoroutineContext
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * docs/56 kap. 3.1, 3.4, 4.3: začátek a konec běhu zkoušky na iPhonu přes skutečný [PrepinacZkouskyOstry]. Skutečný je
 * i [ZkusebniBeh] a značka na disku; falešná je jen evidence (soubory a registr zkušební DB).
 */
class OperaceZkouskyIosTest {
    private val domov = TestovaciDomov()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val hlavni = Dispatchers.Default.limitedParallelism(1)
    private val popredi = MutableStateFlow(Popredi(viditelne = true, odemceno = true))
    private val hodiny = RucniHodiny()
    private val log = ZaznamLogu()
    private val kroky = Zaznamy<String>()
    private val behy = Zaznamy<ZkusebniBeh>()
    private val evidence = FakeEvidence()
    private val znacka = ZnackaZkousky(ulozisteZnackyZkousky())

    /** Pojistka a sestavení grafu. */
    @Volatile
    private var tovarna: () -> ZkusebniBeh? = { novyZkusebniBeh(hlavni = hlavni) }

    private val operace = operace(scope)
    private val prepinac = PrepinacZkouskyOstry(operace)

    private fun operace(s: CoroutineScope) = OperaceZkouskyIos(
        znacka = { ZnackaZkousky(ulozisteZnackyZkousky()) },
        evidence = evidence,
        vytvorBeh = {
            zapisKrok("vytvor")
            tovarna()?.also(behy::pridej)
        },
        popredi = popredi,
        hodiny = hodiny,
        scope = s,
        logger = log.logger,
        hlavni = hlavni,
    )

    /** Krok s `+Z`, je-li v tu chvíli značka na disku; opakované dotazy na registr se slučují. */
    private fun zapisKrok(krok: String) {
        val s = if (znacka.existuje()) "$krok+Z" else krok
        if (kroky.vse().lastOrNull() != s) kroky.pridej(s)
    }

    private inner class FakeEvidence : EvidenceZkousky {
        @Volatile
        var jinyAdresar = true

        /** Registr drží instanci, kterou po sobě nechal minulý běh. */
        @Volatile
        var zbyla = false

        @Volatile
        var zavreniUvolni = true

        @Volatile
        var priZavirani: suspend () -> Unit = {}

        @Volatile
        var vysledekUklidu: VysledekUklidu = VysledekUklidu.Uklizeno

        override fun oddelena(): Boolean = jinyAdresar

        override suspend fun drzi(): Boolean {
            zapisKrok("drzi")
            return zbyla
        }

        override suspend fun zavriZbylou() {
            zapisKrok("zavriZbylou")
            priZavirani()
            if (zavreniUvolni) zbyla = false
        }

        override fun uklid(): VysledekUklidu {
            zapisKrok("uklid")
            return vysledekUklidu
        }
    }

    @AfterTest
    fun uklid() {
        scope.cancel()
        behy.vse().forEach { it.zavriGraf() }
        domov.smaz()
    }

    private suspend fun otevrena(nova: Boolean = true): ZkusebniBeh {
        prepinac.overZnacku()
        assertEquals(VysledekOtevreni.OTEVRENA, prepinac.otevri(nova, kontext = null))
        return assertNotNull(operace.beh.value)
    }

    private suspend fun cekejNaKonec(b: ZkusebniBeh) = cekejAz("konec běhu") {
        operace.beh.value == null && b.zavreny
    }

    private fun pobytNaPozadi(ms: Long) {
        popredi.value = Popredi(viditelne = false, odemceno = false)
        hodiny.mono += ms
        popredi.value = Popredi(viditelne = true, odemceno = true)
    }

    private fun konciPodleLogu() = log.radky.vse().filter { "zkouška končí" in it }

    // --- začátek ---

    @Test
    fun novaZkouskaUkonciStarouZapiseZnackuUklidiAPakSestaviGraf() = vRealnemCase {
        val b = otevrena()
        assertEquals(listOf("drzi", "drzi+Z", "uklid+Z", "vytvor+Z"), kroky.vse())
        assertEquals(StavZnacky.JE, prepinac.znacka.value)
        assertFalse(b.zavreny)
    }

    @Test
    fun pokracovaniDataNeuklidi() = vRealnemCase {
        znacka.zapis()
        otevrena(nova = false)
        assertEquals(listOf("drzi+Z", "vytvor+Z"), kroky.vse())
    }

    /** Dokud registr drží instanci minulého běhu, nezačne nová zkouška ani pokračování a data se neuklidí. */
    @Test
    fun novyBehAzPoUvolneniRegistru() = vRealnemCase {
        prepinac.overZnacku()
        for (nova in listOf(true, false)) {
            kroky.vymaz()
            evidence.zbyla = true
            evidence.zavreniUvolni = false
            assertEquals(VysledekOtevreni.PROCES_BEZI, prepinac.otevri(nova, null))
            // i kdyby pořadí kroků někdo změnil, příprava sama odmítne a `spust` bez ní nic nespustí
            assertFalse(operace.priprav(nova))
            assertFalse(operace.spust(nova, null))
            assertNull(operace.beh.value)
            assertTrue(kroky.vse().none { it.startsWith("uklid") || it.startsWith("vytvor") }, "${kroky.vse()}")
            assertFalse(znacka.existuje())

            evidence.zavreniUvolni = true
            assertEquals(VysledekOtevreni.OTEVRENA, prepinac.otevri(nova, null))
            val k = kroky.vse()
            assertTrue(k.indexOf("zavriZbylou") < k.indexOf("vytvor+Z"), "$k")
            prepinac.potvrdNavrat()
        }
    }

    /** Ve stejném adresáři by úklid smazal ostrou evidenci (v ladicí verzi mají DB stejné názvy). */
    @Test
    fun bezOddelenehoUlozisteSeNicNeuklidiANesestavi() = vRealnemCase {
        evidence.jinyAdresar = false
        prepinac.overZnacku()
        for (nova in listOf(true, false)) {
            assertEquals(VysledekOtevreni.NESPUSTENO, prepinac.otevri(nova, null))
        }
        assertEquals(listOf("drzi", "drzi+Z", "drzi", "drzi+Z"), kroky.vse())
        assertNeotevreno()
    }

    @Test
    fun neuspesnyUklidZkouskuNepusti() = vRealnemCase {
        prepinac.overZnacku()
        for (v in listOf(VysledekUklidu.CiziObsah(1), VysledekUklidu.Chyba)) {
            evidence.vysledekUklidu = v
            assertEquals(VysledekOtevreni.NESPUSTENO, prepinac.otevri(nova = true, kontext = null))
            assertNeotevreno()
        }
        assertTrue(kroky.vse().none { it.startsWith("vytvor") })
    }

    @Test
    fun odmitnutiPojistkouIVyjimkaZnackuUklidiAJdeToZnovu() = vRealnemCase {
        prepinac.overZnacku()
        val dobra = tovarna
        for (spatna in listOf<() -> ZkusebniBeh?>({ null }, { error("graf") })) {
            tovarna = spatna
            assertEquals(VysledekOtevreni.NESPUSTENO, prepinac.otevri(nova = true, kontext = null))
            assertNeotevreno()
        }
        tovarna = dobra
        otevrena()
    }

    /** Odmítnuté „Zpět do zkoušky“ značku nechá: přechodová obrazovka zůstane a řekne, že se zkouška neotevřela. */
    @Test
    fun odmitnutePokracovaniNechaPrechodovouObrazovku() = vRealnemCase {
        znacka.zapis()
        prepinac.overZnacku()
        tovarna = { null }
        assertEquals(VysledekOtevreni.NESPUSTENO, prepinac.otevri(nova = false, kontext = null))
        assertTrue(znacka.existuje())
        assertEquals(StavZnacky.JE, prepinac.znacka.value)
        assertTrue(prepinac.nezacala.value)
    }

    private fun assertNeotevreno() {
        assertNull(operace.beh.value)
        assertFalse(znacka.existuje(), "značka zkoušky, která nezačala")
        assertEquals(StavZnacky.NENI, prepinac.znacka.value)
    }

    @Test
    fun vedleBeziciZkouskyDruhaNevznikne() = vRealnemCase {
        val b = otevrena()
        assertFalse(operace.spust(nova = true, kontext = null))
        assertSame(b, operace.beh.value)
        assertEquals(1, behy.vse().size)
    }

    // --- konec ---

    @Test
    fun potvrzenyKonecUkonciBehAUvolniVse() = vRealnemCase {
        val b = otevrena()
        val relace = b.koin.get<RelaceDb>()
        val scopeBehu = b.koin.get<CoroutineScope>(NAZEV_SCOPE_APLIKACE)
        assertEquals(1, popredi.subscriptionCount.value)

        b.koin.get<KonecZkousky>().ukonci()
        cekejNaKonec(b)

        assertFalse(scopeBehu.isActive)
        assertEquals(OtevreniVysledek.NeocekavanaChyba("RelaceUkoncena"), relace.znovuOtevrit())
        assertTrue(znacka.existuje(), "ostrá část se vrátí až po potvrzení obsluhy")
        // pozorovatelé běhu nežijí dál
        cekejAz("konec pozorovatelů") { popredi.subscriptionCount.value == 0 }
        cekejAz("konec úloh") { scope.coroutineContext.job.children.none { it.isActive } }
        val cteno = hodiny.ctenoMono
        pobytNaPozadi(MAX_NA_POZADI_MS + 1)
        assertEquals(cteno, hodiny.ctenoMono)
        assertEquals(emptyList(), konciPodleLogu())
    }

    @Test
    fun potvrzeniNavratuUkonciBehASmazeZnacku() = vRealnemCase {
        val b = otevrena()
        prepinac.potvrdNavrat()
        assertNull(operace.beh.value)
        assertFalse(znacka.existuje())
        assertEquals(StavZnacky.NENI, prepinac.znacka.value)
        cekejNaKonec(b)
    }

    /** Otevírání, které konec běhu nestihl, nechá instanci v registru; konec ji zavře (N2). */
    @Test
    fun konecZavreZbylouInstanci() = vRealnemCase {
        val b = otevrena()
        val scopeBehu = b.koin.get<CoroutineScope>(NAZEV_SCOPE_APLIKACE)
        var scopeZil = true
        evidence.zbyla = true
        evidence.priZavirani = { scopeZil = scopeBehu.isActive }
        b.koin.get<KonecZkousky>().ukonci()
        cekejNaKonec(b)
        assertFalse(evidence.zbyla)
        assertFalse(scopeZil, "nejdřív konec otevírání, pak zbylá instance")
        assertTrue(operace.ukonciProces())
    }

    /** Selhání nebo uváznutí zavírání nesmí shodit ani zablokovat ostrou část; zkouška jen nezačne. */
    @Test
    fun chybaAUvaznutiZavreniZbyleInstanceKonciFalse() = vRealnemCase {
        assertTrue(operace.ukonciProces(), "bez běhu a s volným registrem")
        evidence.zbyla = true
        evidence.priZavirani = { error("disk") }
        assertFalse(operace.ukonciProces())

        val brana = CompletableDeferred<Unit>()
        evidence.priZavirani = { brana.await() }
        assertFalse(operace.ukonciProces(), "po limitu se nečeká")
        brana.complete(Unit)
        cekejAz("zavření doběhlo samo") { !evidence.zbyla }
        assertTrue(operace.ukonciProces())
    }

    // --- pozadí ---

    @Test
    fun kratsiPobytNaPozadiZkouskuNekonciDelsiAno() = vRealnemCase {
        val b = otevrena()
        // rozhodnutí se dělá (a loguje) přímo při události, není na co čekat
        repeat(3) { pobytNaPozadi(MAX_NA_POZADI_MS) }
        assertEquals(emptyList(), konciPodleLogu())
        assertSame(b, operace.beh.value)
        assertFalse(b.zavreny)

        pobytNaPozadi(MAX_NA_POZADI_MS + 1)
        assertEquals(1, konciPodleLogu().size)
        cekejNaKonec(b)
        assertTrue(znacka.existuje())
    }

    /** iOS proces po odchodu na pozadí uspí: čas se musí přečíst ještě během ohlášení odchodu. */
    @Test
    fun casOdchoduSeZapiseHnedAJenPrvni() = vRealnemCase {
        val b = otevrena()
        assertEquals(0, hodiny.ctenoMono)
        popredi.value = Popredi(viditelne = false, odemceno = true)
        assertEquals(1, hodiny.ctenoMono)
        // další změna na pozadí počátek neposune
        hodiny.mono = MAX_NA_POZADI_MS
        popredi.value = Popredi(viditelne = false, odemceno = false)
        assertEquals(1, hodiny.ctenoMono)
        hodiny.mono = MAX_NA_POZADI_MS + 1
        popredi.value = Popredi(viditelne = true, odemceno = true)
        cekejNaKonec(b)
    }

    /** `willEnterForeground` přichází před prvním dotykem: zkouška po limitu zmizí hned, ne až po aktivaci. */
    @Test
    fun poLimituZkouskaZmiziUzPredNavratem() = vRealnemCase {
        val b = otevrena()
        assertTrue(operace.stromSlozen(b))
        popredi.value = Popredi(viditelne = false, odemceno = false)
        hodiny.mono = MAX_NA_POZADI_MS
        operace.predNavratem()
        assertSame(b, operace.beh.value, "přesně limit ještě pokračuje")

        hodiny.mono = MAX_NA_POZADI_MS + 1
        operace.predNavratem()
        // synchronně, bez čekání na konec běhu
        assertNull(operace.beh.value)
        assertFalse(operace.stromSlozen(b), "končící běh se nesmí složit znovu")
        operace.stromOdebran(b)
        popredi.value = Popredi(viditelne = true, odemceno = true)
        cekejNaKonec(b)
        assertEquals(1, konciPodleLogu().size)
    }

    /** Návrat, který aktivací neskončil (hned zpět na pozadí), počátek pobytu nevynuluje. */
    @Test
    fun navratBezAktivacePobytNaPozadiNeprerusi() = vRealnemCase {
        val b = otevrena()
        popredi.value = Popredi(viditelne = false, odemceno = false)
        hodiny.mono = MAX_NA_POZADI_MS - 1
        operace.predNavratem()
        assertSame(b, operace.beh.value)
        hodiny.mono = MAX_NA_POZADI_MS + 1
        operace.predNavratem()
        assertNull(operace.beh.value)
        cekejNaKonec(b)
    }

    /** Ostrá část zmizí až ve chvíli, kdy je co ukázat; `spust` běh zveřejní bez přepnutí vlákna. */
    @Test
    fun ostraCastZustavaAzDoSestaveniGrafu() = vRealnemCase {
        val videno = Zaznamy<StavZnacky>()
        val puvodni = tovarna
        tovarna = {
            videno.pridej(prepinac.znacka.value)
            puvodni()
        }
        otevrena()
        assertEquals(listOf(StavZnacky.NENI), videno.vse())
    }

    /** Připravený běh, ze kterého nic nebylo, po sobě uklidí; samotné `spust` bez přípravy nic nespustí. */
    @Test
    fun nespustenyPripravenyBehSeZavre() = vRealnemCase {
        assertFalse(operace.spust(nova = true, kontext = null))
        assertTrue(operace.priprav(nova = true))
        assertNull(operace.beh.value)
        val b = behy.vse().single()
        assertTrue(operace.ukonciProces())
        cekejAz("zavření připraveného") { b.zavreny }
        assertFalse(operace.spust(nova = true, kontext = null))
        assertNull(operace.beh.value)
    }

    @Test
    fun navratBezZnackyZkouskuUkonci() = vRealnemCase {
        val b = otevrena()
        znacka.smaz()
        pobytNaPozadi(1)
        cekejNaKonec(b)
    }

    // --- strom Compose ---

    private inner class ZnackovyVm : ViewModel() {
        override fun onCleared() = kroky.pridej("vm")
    }

    /** Kořen strom odebere hned: evidence a ViewModely se zavřou až po něm. */
    @Test
    fun evidenceSeZavreAzPoOdebraniStromu() = vRealnemCase {
        val b = otevrena()
        assertTrue(operace.stromSlozen(b))
        b.vlastnikVm.viewModelStore.put("vm", ZnackovyVm())
        val ui = launch(Dispatchers.Unconfined) {
            operace.beh.collect {
                if (it == null) {
                    kroky.pridej("strom")
                    operace.stromOdebran(b)
                }
            }
        }
        kroky.vymaz()
        assertTrue(operace.ukonciProces())
        ui.cancel()
        assertEquals(listOf("strom", "vm"), kroky.vse().filter { it == "strom" || it == "vm" })
        cekejNaKonec(b)
        assertFalse(operace.stromSlozen(b), "zavřený graf se nesmí složit")
    }

    /** N3: iOS po návratu z pozadí nekreslí, strom zůstane; evidence se zavře, graf až po odebrání stromu. */
    @Test
    fun grafSePodSlozenymStromemNezavre() = vRealnemCase {
        val b = otevrena()
        val scopeBehu = b.koin.get<CoroutineScope>(NAZEV_SCOPE_APLIKACE)
        assertTrue(operace.stromSlozen(b))

        assertTrue(operace.ukonciProces(), "konec na strom čeká jen do limitu")
        assertNull(operace.beh.value)
        assertFalse(scopeBehu.isActive)
        assertFalse(b.zavreny)
        assertFalse(operace.stromSlozen(b), "skončený běh se nesmí složit, ani když graf ještě žije")
        assertNotNull(b.koin.get<KonecZkousky>(), "složený strom smí dál číst graf")

        // nová zkouška na zapomenutý strom nečeká a jeho pozdní odebrání se jí nedotkne
        val nova = otevrena()
        assertNotSame(b, nova)
        assertFalse(b.zavreny)
        operace.stromOdebran(b)
        cekejAz("zavření starého grafu") { b.zavreny }
        assertFalse(operace.stromSlozen(b))
        assertSame(nova, operace.beh.value)
        assertFalse(nova.zavreny)

        // odebrání cizího stromu graf nové zkoušky neuvolní
        assertTrue(operace.stromSlozen(nova))
        operace.stromOdebran(b)
        assertTrue(operace.ukonciProces())
        assertFalse(nova.zavreny)
        operace.stromOdebran(nova)
        cekejNaKonec(nova)
    }

    /** N3: obsluha konec potvrdila, starý strom ještě visí a už běží nová zkouška; ta ukončení nezdědí. */
    @Test
    fun novaZkouskaNezdediPotvrzenyKonecStare() = vRealnemCase {
        val stary = otevrena()
        assertTrue(operace.stromSlozen(stary))
        stary.koin.get<KonecZkousky>().ukonci()
        cekejAz("konec starého běhu") { operace.beh.value == null }

        val nova = otevrena(nova = false)
        assertFalse(nova.ukonceno.value)
        operace.stromOdebran(stary)
        cekejAz("zavření starého grafu") { stary.zavreny }
        assertSame(nova, operace.beh.value)
        assertFalse(nova.zavreny)
    }

    // --- souběh ---

    /** Úlohy čekají, dokud je test nepustí. */
    private class ZadrzenyDispatcher : CoroutineDispatcher() {
        private val fronta = Zaznamy<Runnable>()

        @Volatile
        private var pusteno = false

        val ceka: Int get() = fronta.vse().size

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            if (pusteno) Dispatchers.Default.dispatch(context, block) else fronta.pridej(block)
        }

        fun pust() {
            pusteno = true
            fronta.vse().forEach { it.run() }
        }
    }

    /** Konec starého běhu (potvrzení i dlouhý pobyt na pozadí) se dostane na řadu až při nové zkoušce. */
    @Test
    fun pozdniKonecStarehoBehuNovyNezavre() = vRealnemCase {
        val zadrzeny = ZadrzenyDispatcher()
        val s = CoroutineScope(SupervisorJob() + zadrzeny)
        val op = operace(s)
        assertTrue(znacka.zapis())
        try {
            assertTrue(op.priprav(nova = true) && op.spust(nova = true, kontext = null))
            val stary = assertNotNull(op.beh.value)
            pobytNaPozadi(MAX_NA_POZADI_MS + 1)
            stary.koin.get<KonecZkousky>().ukonci()
            assertEquals(2, zadrzeny.ceka, "oba konce čekají")

            assertTrue(op.ukonciProces())
            assertTrue(op.priprav(nova = true) && op.spust(nova = true, kontext = null))
            val novy = assertNotNull(op.beh.value)
            assertNotSame(stary, novy)

            val pozdni = s.coroutineContext.job.children.toList()
            zadrzeny.pust()
            // zbude jen sledování nového běhu
            cekejAz("pozdní konce doběhly") { pozdni.count { it.isActive } == 1 }
            assertSame(novy, op.beh.value)
            assertFalse(novy.zavreny)
            cekejAz("zavření starého grafu") { stary.zavreny }
            assertTrue(op.ukonciProces())
        } finally {
            s.cancel()
        }
    }
}
