package cz.ok3nko.pokladna.obnova

import cz.ok3nko.pokladna.core.zaloha.DuvodNelzeObnovit
import cz.ok3nko.pokladna.core.zaloha.ObnovaVysledek
import cz.ok3nko.pokladna.export.CteniSouboru
import cz.ok3nko.pokladna.export.FakeSouboryExportu
import cz.ok3nko.pokladna.export.LIMIT_64_MIB
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/** Společný kód nezná `java.lang.OutOfMemoryError`; správce ho pozná podle názvu typu (jako `TokUlozeni`). */
private class OutOfMemoryError : Error()

class SpravceObnovyTest {
    private class Prostredi(scope: TestScope) {
        val obnova = FakeObnovaPristup()
        val soubory = FakeSouboryExportu().also { it.cteni = { CteniSouboru.Ok(byteArrayOf(1, 2, 3)) } }
        val relace = FakeObnovaRelace()
        val spravce = novySpravce(scope, obnova, soubory, relace)
    }

    private fun TestScope.prostredi() = Prostredi(this)

    private fun Prostredi.vyber() {
        spravce.vybrano(umisteni())
    }

    private fun Prostredi.stav() = spravce.stav.value

    /** Dojde do náhledu a ten potvrdí zaškrtnutím (jako obrazovka). */
    private fun TestScope.donahledu(p: Prostredi): StavObnovy.Nahled {
        p.vyber()
        runCurrent()
        return assertIs<StavObnovy.Nahled>(p.stav())
    }

    @Test
    fun vyberCteSouborSLimitemAVedeNaNahled() = runTest {
        val p = prostredi()
        assertEquals(StavObnovy.Klid, p.stav())
        val n = donahledu(p)
        assertEquals("id-1", n.nahled.idZalohy)
        assertEquals(OdpovedCasu.NEZODPOVEZENO, n.cas)
        assertEquals(LIMIT_64_MIB, p.soubory.poslednLimit)
        assertEquals(1, p.obnova.pocetNacti)
    }

    @Test
    fun bajtyZalohySePoPredaniVynulujiANahledNevypisujeUdaje() = runTest {
        val p = prostredi()
        val n = donahledu(p)
        assertTrue(p.obnova.predaneZipy.single().all { it == 0.toByte() })
        val text = n.nahled.toString() + n.toString() + p.stav().toString()
        listOf("CZ65", "CZ12345678", "Novák", "Ulice").forEach { assertFalse(text.contains(it), it) }
    }

    @Test
    fun zruseniVyberuNicNespusti() = runTest {
        val p = prostredi()
        p.spravce.vybrano(null)
        runCurrent()
        assertEquals(StavObnovy.Klid, p.stav())
        assertEquals(0, p.soubory.pocetPrecti)
    }

    @Test
    fun druhyVyberZaBehuCteniNicNespusti() = runTest {
        val p = prostredi()
        p.obnova.branaNacti = CompletableDeferred()
        p.vyber()
        runCurrent()
        assertIs<StavObnovy.Cte>(p.stav())
        p.vyber()
        runCurrent()
        assertEquals(1, p.soubory.pocetPrecti)
        p.obnova.branaNacti!!.complete(Unit)
        runCurrent()
        assertIs<StavObnovy.Nahled>(p.stav())
    }

    @Test
    fun chybyCteniSouboruMajiVlastniDruh() = runTest {
        val tabulka = mapOf(
            CteniSouboru.PrilisVelky to DruhChybyObnovy.SOUBOR_PRILIS_VELKY,
            CteniSouboru.NeplatnyCil to DruhChybyObnovy.SOUBOR_NEPRECTEN,
            CteniSouboru.Chyba("IOException") to DruhChybyObnovy.SOUBOR_NEPRECTEN,
        )
        tabulka.forEach { (cteni, druh) ->
            val p = prostredi()
            p.soubory.cteni = { cteni }
            p.vyber()
            runCurrent()
            assertEquals(druh, assertIs<StavObnovy.Chyba>(p.stav()).chyba.druh)
            assertEquals(0, p.obnova.pocetNacti)
        }
    }

    @Test
    fun kazdyVysledekNactiMaSrozumitelnyDruh() = runTest {
        val tabulka: List<Pair<ObnovaVysledek<NahledUi>, DruhChybyObnovy>> = listOf(
            ObnovaVysledek.Nepodporovano to DruhChybyObnovy.NEPODPOROVANO,
            ObnovaVysledek.MaloMista(10_000_001) to DruhChybyObnovy.MALO_MISTA,
            ObnovaVysledek.PrilisVelka to DruhChybyObnovy.PRILIS_VELKA,
            ObnovaVysledek.NeplatnyFormat("zip") to DruhChybyObnovy.NEPLATNY_FORMAT,
            ObnovaVysledek.NovejsiVerze to DruhChybyObnovy.NOVEJSI_VERZE,
            ObnovaVysledek.StarsiSchema(1) to DruhChybyObnovy.STARSI_SCHEMA,
            ObnovaVysledek.JineProstredi to DruhChybyObnovy.JINE_PROSTREDI,
            ObnovaVysledek.KontrolaSelhala("fk") to DruhChybyObnovy.KONTROLA_SELHALA,
            ObnovaVysledek.BezPokladny to DruhChybyObnovy.BEZ_POKLADNY,
            ObnovaVysledek.NelzeObnovit(DuvodNelzeObnovit.EVIDENCE_NENI_PRAZDNA) to
                DruhChybyObnovy.EVIDENCE_NENI_PRAZDNA,
            ObnovaVysledek.NelzeObnovit(DuvodNelzeObnovit.PRIZNAK_POSKOZENI) to DruhChybyObnovy.PRIZNAK_POSKOZENI,
            ObnovaVysledek.CasovyLimit to DruhChybyObnovy.CASOVY_LIMIT,
            ObnovaVysledek.Chyba("IOException") to DruhChybyObnovy.CHYBA,
        )
        tabulka.forEach { (vysledek, druh) ->
            val p = prostredi()
            p.obnova.nactiVysledek = vysledek
            p.vyber()
            runCurrent()
            val chyba = assertIs<StavObnovy.Chyba>(p.stav()).chyba
            assertEquals(druh, chyba.druh)
            // zaokrouhleno nahoru, ať uživatel uvolní dost
            if (druh == DruhChybyObnovy.MALO_MISTA) assertEquals(11, chyba.chybiMb)
        }
    }

    @Test
    fun vyjimkaPriCteniJeChybaAKopieSeUklidi() = runTest {
        val p = prostredi()
        p.obnova.nactiVyjimka = IllegalStateException("tajná cesta /data/x")
        p.vyber()
        runCurrent()
        assertEquals(DruhChybyObnovy.CHYBA, assertIs<StavObnovy.Chyba>(p.stav()).chyba.druh)
        // jednou před čtením (zbytek po předchozím pokusu) a jednou po výjimce
        assertEquals(2, p.obnova.pocetUklid)
        assertFalse(p.stav().toString().contains("tajná"))
    }

    @Test
    fun poChybeSeDaVybratZnovu() = runTest {
        val p = prostredi()
        p.obnova.nactiVysledek = ObnovaVysledek.NeplatnyFormat("zip")
        p.vyber()
        runCurrent()
        assertIs<StavObnovy.Chyba>(p.stav())
        p.obnova.nactiVysledek = ObnovaVysledek.Ok(nahled())
        p.vyber()
        runCurrent()
        assertIs<StavObnovy.Nahled>(p.stav())
    }

    @Test
    fun obnovaBezZaskrtnutiUdajuNejde() = runTest {
        val p = prostredi()
        donahledu(p)
        p.spravce.obnov(udajeSpravne = false)
        runCurrent()
        assertIs<StavObnovy.Nahled>(p.stav())
        assertEquals(0, p.obnova.pocetObnov)
    }

    @Test
    fun obnovaSPochybnymCasemVyzadujeAnoNaOtazku() = runTest {
        val p = prostredi()
        p.obnova.nactiVysledek = ObnovaVysledek.Ok(nahled(casDoUvahy = true))
        donahledu(p)
        p.spravce.obnov(udajeSpravne = true)
        runCurrent()
        assertEquals(0, p.obnova.pocetObnov)
        p.spravce.odpovezCas(ano = true)
        runCurrent()
        assertEquals(OdpovedCasu.ANO, assertIs<StavObnovy.Nahled>(p.stav()).cas)
        assertEquals(1, p.obnova.pocetCas)
        p.spravce.obnov(udajeSpravne = true)
        runCurrent()
        assertIs<StavObnovy.Hotovo>(p.stav())
    }

    @Test
    fun odpovedNeCasNepotvrdiAObnovuNepusti() = runTest {
        val p = prostredi()
        p.obnova.nactiVysledek = ObnovaVysledek.Ok(nahled(casDoUvahy = true))
        donahledu(p)
        p.spravce.odpovezCas(ano = false)
        runCurrent()
        assertEquals(OdpovedCasu.NE, assertIs<StavObnovy.Nahled>(p.stav()).cas)
        assertEquals(0, p.obnova.pocetCas)
        p.spravce.obnov(udajeSpravne = true)
        runCurrent()
        assertEquals(0, p.obnova.pocetObnov)
        // „Vybrat zálohu znovu“ = zrušit (kopie pryč) a vybrat
        val pred = p.obnova.pocetUklid
        assertTrue(p.spravce.zrusit())
        runCurrent()
        assertEquals(StavObnovy.Klid, p.stav())
        assertEquals(pred + 1, p.obnova.pocetUklid)
    }

    @Test
    fun selhaniPotvrzeniCasuJeChybaAKopieSeUklidi() = runTest {
        val p = prostredi()
        p.obnova.nactiVysledek = ObnovaVysledek.Ok(nahled(casDoUvahy = true))
        p.obnova.casVysledek = ObnovaVysledek.NeplatnyFormat("token")
        donahledu(p)
        p.spravce.odpovezCas(ano = true)
        runCurrent()
        assertIs<StavObnovy.Chyba>(p.stav())
        // jednou při načtení náhledu a jednou po selhání potvrzení času
        assertEquals(2, p.obnova.pocetUklid)
    }

    @Test
    fun obnovaBeziVRelaciAPoUspechuJeHotovo() = runTest {
        val p = prostredi()
        donahledu(p)
        p.spravce.obnov(udajeSpravne = true)
        runCurrent()
        val hotovo = assertIs<StavObnovy.Hotovo>(p.stav())
        assertEquals(2, hotovo.vysledek.umelychPokusu)
        assertEquals(1, p.relace.pocet)
        assertEquals(1, p.obnova.pocetObnov)
        // kopie se uklidí i po úspěchu, až po výměně: nejdřív obnov, pak uklid
        assertEquals(2, p.obnova.pocetUklid)
        assertEquals(listOf("uklid", "obnov", "uklid"), p.obnova.udalosti)
        assertEquals(listOf("relace-start", "relace-konec"), p.relace.udalosti)
        assertEquals(2L, hotovo.cekajici)
        assertTrue(hotovo.produkce)
    }

    @Test
    fun druheTukniNaObnovitZaBehuNespustiDruhouObnovu() = runTest {
        val p = prostredi()
        p.obnova.branaObnov = CompletableDeferred()
        donahledu(p)
        p.spravce.obnov(udajeSpravne = true)
        runCurrent()
        assertEquals(StavObnovy.Obnovuje, p.stav())
        p.spravce.obnov(udajeSpravne = true)
        p.spravce.obnov(udajeSpravne = true)
        runCurrent()
        assertEquals(1, p.obnova.pocetObnov)
        assertEquals(1, p.relace.pocet)
        p.obnova.branaObnov!!.complete(Unit)
        runCurrent()
        assertIs<StavObnovy.Hotovo>(p.stav())
    }

    @Test
    fun zaBehuVymenyNejdeOdejitAniZacitZnovu() = runTest {
        val p = prostredi()
        p.obnova.branaObnov = CompletableDeferred()
        donahledu(p)
        p.spravce.obnov(udajeSpravne = true)
        runCurrent()
        assertFalse(p.spravce.zrusit())
        p.vyber()
        runCurrent()
        assertEquals(StavObnovy.Obnovuje, p.stav())
        assertEquals(1, p.soubory.pocetPrecti)
        p.obnova.branaObnov!!.complete(Unit)
        runCurrent()
    }

    @Test
    fun kazdyVysledekVymenyJeSrozumitelnaChybaAProdejSeNeodemyka() = runTest {
        val tabulka: List<Pair<ObnovaVysledek<cz.ok3nko.pokladna.core.zaloha.VysledekObnovy>, DruhChybyObnovy>> =
            listOf(
                ObnovaVysledek.NelzeObnovit(DuvodNelzeObnovit.EVIDENCE_NENI_PRAZDNA, instanceZavrena = true) to
                    DruhChybyObnovy.EVIDENCE_NENI_PRAZDNA,
                ObnovaVysledek.NelzeObnovit(DuvodNelzeObnovit.PRIZNAK_POSKOZENI) to DruhChybyObnovy.PRIZNAK_POSKOZENI,
                ObnovaVysledek.NeplatnyFormat("cas") to DruhChybyObnovy.NEPLATNY_FORMAT,
                ObnovaVysledek.KontrolaSelhala("hash") to DruhChybyObnovy.KONTROLA_SELHALA,
                ObnovaVysledek.MaloMista(1) to DruhChybyObnovy.MALO_MISTA,
                // chyba nebo vypršení času po kroku 4: evidence je buď původní, nebo už obnovená
                ObnovaVysledek.Chyba("IOException") to DruhChybyObnovy.CHYBA_PRI_OBNOVE,
                ObnovaVysledek.CasovyLimit to DruhChybyObnovy.CHYBA_PRI_OBNOVE,
            )
        tabulka.forEach { (vysledek, druh) ->
            val p = prostredi()
            p.obnova.obnovVysledek = vysledek
            donahledu(p)
            p.spravce.obnov(udajeSpravne = true)
            runCurrent()
            assertEquals(druh, assertIs<StavObnovy.Chyba>(p.stav()).chyba.druh)
            // relace dostala výsledek, takže DB po něm znovu otevře
            assertEquals(1, p.relace.pocet)
            assertEquals(listOf("uklid", "obnov", "uklid"), p.obnova.udalosti)
            assertTrue(assertIs<StavObnovy.Chyba>(p.stav()).chyba.poVymene)
        }
    }

    @Test
    fun vyjimkaPriVymeneJeChybaPriObnoveAKopieSeUklidi() = runTest {
        val p = prostredi()
        p.obnova.obnovVyjimka = IllegalStateException("tajná cesta")
        donahledu(p)
        p.spravce.obnov(udajeSpravne = true)
        runCurrent()
        assertEquals(DruhChybyObnovy.CHYBA_PRI_OBNOVE, assertIs<StavObnovy.Chyba>(p.stav()).chyba.druh)
        assertEquals(1, p.relace.pocet)
        assertEquals(2, p.obnova.pocetUklid)
        assertEquals(listOf("uklid", "obnov", "uklid"), p.obnova.udalosti)
    }

    @Test
    fun evidenceKteraSeNeotevrelaNeniObnoveno() = runTest {
        val p = prostredi()
        p.relace.otevreno = false
        donahledu(p)
        p.spravce.obnov(udajeSpravne = true)
        runCurrent()
        // záloha je v telefonu, ale „Obnoveno“ by lhalo: neprodávat, restart
        val chyba = assertIs<StavObnovy.Chyba>(p.stav()).chyba
        assertEquals(DruhChybyObnovy.EVIDENCE_NEOTEVRENA, chyba.druh)
        assertTrue(chyba.poVymene)
    }

    @Test
    fun nepovolenaDbObnovuNespustiAKopieSeUklidi() = runTest {
        val p = prostredi()
        p.relace.povolena = false
        donahledu(p)
        p.spravce.obnov(udajeSpravne = true)
        runCurrent()
        assertEquals(DruhChybyObnovy.NEPODPOROVANO, assertIs<StavObnovy.Chyba>(p.stav()).chyba.druh)
        assertEquals(0, p.obnova.pocetObnov)
        assertEquals(2, p.obnova.pocetUklid)
    }

    @Test
    fun vPlaygrounduVysledekNevyzadujeVolbuZ() = runTest {
        val p = prostredi()
        p.obnova.nactiVysledek = ObnovaVysledek.Ok(nahled(prostredi = cz.ok3nko.eet.api.EetEnvironment.PLAYGROUND))
        donahledu(p)
        p.spravce.obnov(udajeSpravne = true)
        runCurrent()
        assertFalse(assertIs<StavObnovy.Hotovo>(p.stav()).produkce)
    }

    @Test
    fun blokujiciCteniSouboruNezdrzujeZrusit() = runTest {
        val p = prostredi()
        p.soubory.cteni = { kotlinx.coroutines.awaitCancellation() }
        p.vyber()
        runCurrent()
        assertIs<StavObnovy.Cte>(p.stav())
        assertTrue(p.spravce.zrusit())
        runCurrent()
        // úklid nečekal na visící čtení
        assertEquals(StavObnovy.Klid, p.stav())
    }

    @Test
    fun visiciCteniVyprsiACasovyLimitJeSrozumitelnaChyba() = runTest {
        val p = prostredi()
        p.soubory.cteni = { kotlinx.coroutines.awaitCancellation() }
        p.vyber()
        runCurrent()
        advanceTimeBy(61.seconds)
        runCurrent()
        assertEquals(DruhChybyObnovy.CASOVY_LIMIT, assertIs<StavObnovy.Chyba>(p.stav()).chyba.druh)
        assertEquals(0, p.obnova.pocetNacti)
    }

    @Test
    fun nedostatekPametiPriCteniJePrilisVelkySoubor() = runTest {
        val p = prostredi()
        p.soubory.cteni = { throw OutOfMemoryError() }
        // (`precti` hází pomocný typ téhož jména)
        p.vyber()
        runCurrent()
        assertEquals(DruhChybyObnovy.SOUBOR_PRILIS_VELKY, assertIs<StavObnovy.Chyba>(p.stav()).chyba.druh)
    }

    @Test
    fun zruseniNahleduSmazeKopiiAVratiKlid() = runTest {
        val p = prostredi()
        donahledu(p)
        val pred = p.obnova.pocetUklid
        assertTrue(p.spravce.zrusit())
        runCurrent()
        assertEquals(StavObnovy.Klid, p.stav())
        assertEquals(pred + 1, p.obnova.pocetUklid)
    }

    @Test
    fun zruseniZaBehuCteniVysledekZastaralehoCteniNeprepise() = runTest {
        val p = prostredi()
        p.obnova.branaNacti = CompletableDeferred()
        p.vyber()
        runCurrent()
        assertIs<StavObnovy.Cte>(p.stav())
        assertTrue(p.spravce.zrusit())
        // brána se uvolní až po zrušení: zrušená úloha nesmí stav přepsat náhledem
        p.obnova.branaNacti!!.complete(Unit)
        runCurrent()
        assertEquals(StavObnovy.Klid, p.stav())
        // jednou před čtením a jednou při zrušení; zrušená úloha po sobě kopii nenechá
        assertEquals(2, p.obnova.pocetUklid)
    }

    @Test
    fun novyVyberPoZruseniNesmazeNovouKopii() = runTest {
        val p = prostredi()
        donahledu(p)
        p.spravce.zrusit()
        // do dokončení úklidu je stav `Cte`: nový výběr se nespustí a nesmaže ho
        p.vyber()
        runCurrent()
        assertEquals(StavObnovy.Klid, p.stav())
        p.vyber()
        runCurrent()
        assertIs<StavObnovy.Nahled>(p.stav())
    }

    @Test
    fun poZanikuProcesuJeNovaSpravceVKlidu() = runTest {
        val p = prostredi()
        p.obnova.branaObnov = CompletableDeferred()
        donahledu(p)
        p.spravce.obnov(udajeSpravne = true)
        runCurrent()
        // „smrt procesu“: nová instance nezná nic z předchozí; o stavu rozhodne nové otevření DB (RelaceDb)
        val po = novySpravce(this, FakeObnovaPristup(), p.soubory, FakeObnovaRelace())
        assertEquals(StavObnovy.Klid, po.stav.value)
    }
}
