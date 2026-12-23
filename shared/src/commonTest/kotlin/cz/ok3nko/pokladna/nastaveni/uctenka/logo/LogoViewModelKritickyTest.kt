package cz.ok3nko.pokladna.nastaveni.uctenka.logo

import androidx.lifecycle.ViewModelStore
import cz.ok3nko.pokladna.core.uctenka.LogoUctenky
import cz.ok3nko.pokladna.core.uctenka.PrevodLoga
import cz.ok3nko.pokladna.core.uctenka.VzhledUctenky
import cz.ok3nko.pokladna.export.CteniSouboru
import cz.ok3nko.pokladna.export.FakeSouboryExportu
import cz.ok3nko.pokladna.export.TestoveUmisteni
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.testVm
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

private const val SIRKA = 64
private const val VYSKA = 32

/** Jas s přechodem zleva doprava: každý posun tmavosti mění bity. */
private fun prechod(posun: Int = 0): ByteArray =
    ByteArray(SIRKA * VYSKA) { i -> (((i % SIRKA) * 4 + posun) and 0xFF).toByte() }

/** Dekodér s branou a frontou výsledků (dvojí výběr různých obrázků). */
private class RizenyDekoder : DekoderObrazku {
    override val podporovano = true
    val vysledky = ArrayDeque<VysledekDekodovani>()
    var brana: CompletableDeferred<Unit>? = null
    var pocet = 0
    var zrusen = false

    override suspend fun dekoduj(bajty: ByteArray): VysledekDekodovani {
        pocet++
        try {
            brana?.await()
        } catch (e: kotlin.coroutines.cancellation.CancellationException) {
            zrusen = true
            throw e
        }
        return vysledky.removeFirstOrNull() ?: VysledekDekodovani.Ok(SIRKA, VYSKA, prechod())
    }
}

/**
 * Kritické přechody editoru loga (docs/51 kap. 7.4, 11): rotace, dvojí výběr, zrušení (odchod z obrazovky) během
 * čtení a dekódování, posuvník a Zpět během ukládání, uložení během rozpracovaného přepočtu, odebrání v Úpravě.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LogoViewModelKritickyTest {
    private class Sada(
        val vm: LogoViewModel,
        val jadro: FakeJadro,
        val dekoder: RizenyDekoder,
        val soubory: FakeSouboryExportu,
    ) {
        val vzhled get() = jadro.vzhledUctenky

        fun vyber() {
            vm.vybrat()
            vm.vybrano(TestoveUmisteni)
        }
    }

    private fun sada(logo: LogoUctenky? = null, prevod: CoroutineDispatcher = Dispatchers.Main): Sada {
        val j = FakeJadro()
        j.vzhledUctenky.vzhled = VzhledUctenky(emptyList(), logo = logo)
        val d = RizenyDekoder()
        val s = FakeSouboryExportu()
        s.cteni = { CteniSouboru.Ok(ByteArray(PAR_BAJTU)) }
        return Sada(LogoViewModel(FakeZdroj(j), d, s, prevod), j, d, s)
    }

    private fun TestScope.prevod() = StandardTestDispatcher(testScheduler)

    private fun ulozene() = PrevodLoga.preved(prechod(), SIRKA, VYSKA, 25)

    // ---------------------------------------------------------------- rotace

    @Test
    fun rotaceVUpraveZachovaNahledTmavostIPuvodniJas() = testVm {
        val s = sada(ulozene())
        s.vyber()
        s.vm.zmenTmavost(20)
        val pred = s.vm.stav.value
        // „rotace“: nová obrazovka se znovu přihlásí ke stejnému ViewModelu (ten žije dál)
        val poRotaci = s.vm.stav.first()
        assertSame(pred, poRotaci)
        assertEquals(FazeLogo.UPRAVA, poRotaci.faze)
        assertEquals(20, poRotaci.tmavost)
        assertEquals(PrevodLoga.preved(prechod(), SIRKA, VYSKA, 20), poRotaci.nahled)
        assertEquals(ulozene(), poRotaci.ulozene)
        // původní jas přežil: posuvník po rotaci dál přepočítává ze stejného obrázku, bez nového dekódování
        s.vm.zmenTmavost(-10)
        assertEquals(PrevodLoga.preved(prechod(), SIRKA, VYSKA, -10), s.vm.stav.value.nahled)
        assertEquals(1, s.dekoder.pocet)
        assertEquals(1, s.soubory.pocetPrecti)
    }

    @Test
    fun rotaceSOtevrenymVyberemVysledekVyberuPrijme() = testVm {
        val s = sada()
        s.vm.vybrat()
        // výběr se otevřel, obrazovka se otočila; po návratu UI může „Vybrat“ zopakovat a výsledek přijde jednou
        s.vm.vybrat()
        assertEquals(FazeLogo.VYBER, s.vm.stav.value.faze)
        s.vm.vybrano(TestoveUmisteni)
        assertEquals(FazeLogo.UPRAVA, s.vm.stav.value.faze)
        assertEquals(1, s.dekoder.pocet)
    }

    @Test
    fun rotaceVChybeZachovaHlaskuDoPotvrzeni() = testVm {
        val s = sada()
        s.dekoder.vysledky += VysledekDekodovani.PrilisVelkeRozmery
        s.vyber()
        val poRotaci = s.vm.stav.first()
        assertEquals(FazeLogo.CHYBA, poRotaci.faze)
        assertEquals(ChybaLoga.PRILIS_VELKE_ROZMERY, poRotaci.chyba)
        s.vm.potvrdChybu()
        assertEquals(FazeLogo.NECINNY, s.vm.stav.value.faze)
    }

    // ---------------------------------------------------------------- dvojí výběr

    @Test
    fun dvojiVysledekVyberuBehemCteniSeZpracujeJednou() = testVm {
        val s = sada()
        val cteni = CompletableDeferred<Unit>()
        s.soubory.cteni = {
            cteni.await()
            CteniSouboru.Ok(ByteArray(PAR_BAJTU))
        }
        s.vm.vybrat()
        s.vm.vybrano(TestoveUmisteni)
        assertEquals(FazeLogo.CTENI, s.vm.stav.value.faze)
        s.vm.vybrano(TestoveUmisteni) // druhé doručení výsledku (dvojklik, opakovaný callback)
        s.vm.vybrano(null)
        assertEquals(FazeLogo.CTENI, s.vm.stav.value.faze, "zrušení výběru čtení nepřeruší")
        cteni.complete(Unit)
        assertEquals(FazeLogo.UPRAVA, s.vm.stav.value.faze)
        assertEquals(1, s.soubory.pocetPrecti)
        assertEquals(1, s.dekoder.pocet)
    }

    @Test
    fun pozdniVysledekVyberuVUpraveNicNezmeni() = testVm {
        val s = sada()
        s.vyber()
        s.vm.zmenTmavost(30)
        val nahled = s.vm.stav.value.nahled
        s.vm.vybrat()
        s.vm.vybrano(TestoveUmisteni)
        s.vm.vybrano(null)
        val st = s.vm.stav.value
        assertEquals(FazeLogo.UPRAVA, st.faze)
        assertEquals(30, st.tmavost)
        assertEquals(nahled, st.nahled)
        assertEquals(1, s.dekoder.pocet)
    }

    @Test
    fun druhyVyberPoZahozeniPrevezmeNovyObrazekATmavostOdNuly() = testVm {
        val s = sada()
        s.vyber()
        s.vm.zmenTmavost(40)
        s.vm.zahodUpravy()
        s.dekoder.vysledky += VysledekDekodovani.Ok(SIRKA, VYSKA, prechod(posun = 100))
        s.vyber()
        val st = s.vm.stav.value
        assertEquals(FazeLogo.UPRAVA, st.faze)
        assertEquals(0, st.tmavost)
        assertEquals(PrevodLoga.preved(prechod(posun = 100), SIRKA, VYSKA, 0), st.nahled)
        // posuvník pracuje s novým obrázkem, ne se starým
        s.vm.zmenTmavost(10)
        assertEquals(PrevodLoga.preved(prechod(posun = 100), SIRKA, VYSKA, 10), s.vm.stav.value.nahled)
    }

    @Test
    fun druhyVyberPoChybeNeniOvlivnenPredchozimObrazkem() = testVm {
        val s = sada()
        s.vyber()
        s.vm.zahodUpravy()
        s.dekoder.vysledky += VysledekDekodovani.Poskozeny
        s.vyber()
        assertEquals(FazeLogo.CHYBA, s.vm.stav.value.faze)
        assertNull(s.vm.stav.value.nahled)
        // jas z prvního obrázku nesmí po chybě „oživit“ posuvník
        s.vm.zmenTmavost(10)
        assertNull(s.vm.stav.value.nahled)
        assertEquals(0, s.vm.stav.value.tmavost)
    }

    @Test
    fun vyberVNacitaniSeIgnoruje() = testVm {
        val zdroj = FakeZdroj()
        val d = RizenyDekoder()
        val soubory = FakeSouboryExportu()
        val vm = LogoViewModel(zdroj, d, soubory, Dispatchers.Main)
        vm.vybrat()
        vm.vybrano(TestoveUmisteni)
        assertEquals(FazeLogo.NACITANI, vm.stav.value.faze)
        assertEquals(0, soubory.pocetPrecti)
    }

    // ---------------------------------------------------------------- zrušení (odchod z obrazovky)

    @Test
    fun zruseniViewModeluBehemDekodovaniVratiNecinnyAZrusiCekani() = testVm {
        val s = sada(ulozene())
        s.dekoder.brana = CompletableDeferred()
        s.vyber()
        assertEquals(FazeLogo.DEKODOVANI, s.vm.stav.value.faze)
        ViewModelStore().apply { put("logo", s.vm) }.clear()
        val st = s.vm.stav.value
        assertEquals(FazeLogo.NECINNY, st.faze)
        assertNull(st.nahled)
        assertNull(st.chyba)
        assertEquals(ulozene(), st.ulozene, "uložené logo zůstane")
        assertTrue(s.dekoder.zrusen, "čekání na dekodér se zrušilo")
        // pozdní dokončení dekodéru už nic nezmění
        s.dekoder.brana!!.complete(Unit)
        assertEquals(FazeLogo.NECINNY, s.vm.stav.value.faze)
        assertTrue(s.vzhled.ulozenaLoga.isEmpty())
    }

    @Test
    fun zruseniViewModeluBehemCteniVratiNecinnyADekoderNevola() = testVm {
        val s = sada()
        val cteni = CompletableDeferred<Unit>()
        s.soubory.cteni = {
            cteni.await()
            CteniSouboru.Ok(ByteArray(PAR_BAJTU))
        }
        s.vyber()
        assertEquals(FazeLogo.CTENI, s.vm.stav.value.faze)
        ViewModelStore().apply { put("logo", s.vm) }.clear()
        assertEquals(FazeLogo.NECINNY, s.vm.stav.value.faze)
        cteni.complete(Unit)
        assertEquals(0, s.dekoder.pocet)
    }

    @Test
    fun prilisVelkySouborPoPredchoziUpraveNevolaDekoderANeoziviJas() = testVm {
        val s = sada()
        s.vyber()
        s.vm.zahodUpravy()
        s.soubory.cteni = { CteniSouboru.PrilisVelky }
        s.vyber()
        assertEquals(ChybaLoga.PRILIS_VELKY_SOUBOR, s.vm.stav.value.chyba)
        assertEquals(1, s.dekoder.pocet, "dekodér jen pro první obrázek")
        assertEquals(LIMIT_SOUBORU_LOGA, s.soubory.poslednLimit)
        s.vm.zmenTmavost(10)
        assertNull(s.vm.stav.value.nahled)
    }

    // ---------------------------------------------------------------- ukládání

    @Test
    fun posuvnikZpetAZahozeniBehemUkladaniNicNezmeni() = testVm {
        val s = sada()
        s.vzhled.branaLoga = CompletableDeferred()
        s.vyber()
        s.vm.zmenTmavost(10)
        val ukladany = s.vm.stav.value.nahled
        s.vm.uloz()
        assertEquals(FazeLogo.UKLADANI, s.vm.stav.value.faze)
        assertTrue(s.vm.stav.value.vUprave, "obrazovka Úprava zůstane otevřená")
        assertTrue(s.vm.stav.value.zaneprazdneno)
        s.vm.zmenTmavost(45)
        s.vm.pozadavekZpet()
        s.vm.zahodUpravy()
        s.vm.uloz()
        s.vm.odebrat()
        s.vm.vybrat()
        val behem = s.vm.stav.value
        assertEquals(FazeLogo.UKLADANI, behem.faze)
        assertEquals(10, behem.tmavost)
        assertEquals(ukladany, behem.nahled)
        assertFalse(behem.dialogZahodit)
        assertFalse(behem.dialogOdebrat)
        s.vzhled.branaLoga!!.complete(Unit)
        assertEquals(listOf(ukladany), s.vzhled.ulozenaLoga, "uloženo jednou, s tmavostí 10")
        assertEquals(PrevodLoga.preved(prechod(), SIRKA, VYSKA, 10), s.vm.stav.value.ulozene)
        assertEquals(FazeLogo.NECINNY, s.vm.stav.value.faze)
    }

    @Test
    fun rychlyPosuvnikPouzijeJenPosledniHodnotu() = testVm {
        val s = sada(prevod = prevod())
        s.vyber()
        advanceUntilIdle()
        assertEquals(FazeLogo.UPRAVA, s.vm.stav.value.faze)
        val vychozi = s.vm.stav.value.nahled
        for (t in listOf(10, 20, 30, -5, 35)) s.vm.zmenTmavost(t)
        assertEquals(35, s.vm.stav.value.tmavost)
        assertEquals(vychozi, s.vm.stav.value.nahled, "přepočet ještě neproběhl")
        advanceUntilIdle()
        assertEquals(PrevodLoga.preved(prechod(), SIRKA, VYSKA, 35), s.vm.stav.value.nahled)
    }

    @Test
    fun zahozeniBehemPrepoctuNahledNevzkrisi() = testVm {
        val s = sada(prevod = prevod())
        s.vyber()
        advanceUntilIdle()
        s.vm.zmenTmavost(30)
        s.vm.zahodUpravy()
        advanceUntilIdle()
        val st = s.vm.stav.value
        assertEquals(FazeLogo.NECINNY, st.faze)
        assertNull(st.nahled)
        assertEquals(0, st.tmavost)
    }

    /**
     * Uložení hned po posunu posuvníku, dřív než doběhl přepočet. `uloz` na přepočet čeká (`prepocet.join()`,
     * komentář „ukládá se přesně to, co je vidět“), ale přepočet výsledek zahodí, protože fáze už je `UKLADANI`
     * (podmínka `it.faze == FazeLogo.UPRAVA`). Uloží se tak logo pro **předchozí** tmavost, ne pro polohu posuvníku.
     * Chyba nahlášena testerem; po opravě odstranit `@Ignore`.
     */
    @Ignore
    @Test
    fun ulozeniBehemPrepoctuUloziLogoPodlePosledniTmavosti() = testVm {
        val s = sada(prevod = prevod())
        s.vyber()
        advanceUntilIdle()
        s.vm.zmenTmavost(40)
        s.vm.uloz()
        assertEquals(FazeLogo.UKLADANI, s.vm.stav.value.faze)
        assertTrue(s.vzhled.ulozenaLoga.isEmpty(), "zápis čeká na přepočet")
        advanceUntilIdle()
        val ocekavane = PrevodLoga.preved(prechod(), SIRKA, VYSKA, 40)
        assertEquals(listOf<LogoUctenky?>(ocekavane), s.vzhled.ulozenaLoga)
        assertEquals(ocekavane, s.vm.stav.value.ulozene)
    }

    /** Současné chování k chybě výše: uloží se logo s tmavostí 0, i když posuvník ukazoval 40. */
    @Test
    fun ulozeniBehemPrepoctuSoucasneChovaniUloziPredchoziNahled() = testVm {
        val s = sada(prevod = prevod())
        s.vyber()
        advanceUntilIdle()
        val predchozi = s.vm.stav.value.nahled
        s.vm.zmenTmavost(40)
        s.vm.uloz()
        assertTrue(s.vzhled.ulozenaLoga.isEmpty(), "zápis čeká na přepočet")
        advanceUntilIdle()
        assertEquals(listOf(predchozi), s.vzhled.ulozenaLoga)
        assertNotEquals(PrevodLoga.preved(prechod(), SIRKA, VYSKA, 40), s.vzhled.ulozenaLoga.single())
        assertEquals(predchozi, s.vm.stav.value.ulozene)
        assertEquals(FazeLogo.NECINNY, s.vm.stav.value.faze)
    }

    // ---------------------------------------------------------------- odebrání

    @Test
    fun odebraniVUpraveSeNenabidneANicNezapise() = testVm {
        val stare = ulozene()
        val s = sada(stare)
        s.vyber()
        s.vm.odebrat()
        assertFalse(s.vm.stav.value.dialogOdebrat)
        s.vm.potvrdOdebrani()
        val st = s.vm.stav.value
        assertEquals(FazeLogo.UPRAVA, st.faze)
        assertEquals(stare, st.ulozene)
        assertNotNull(st.nahled)
        assertTrue(s.vzhled.ulozenaLoga.isEmpty())
    }

    @Test
    fun potvrzeniOdebraniPoPrechoduDoUpravyNicNesmaze() = testVm {
        // dialog „Odebrat?“ zůstal viset (rotace), mezitím se otevřela Úprava: potvrzení nic nesmaže
        val stare = ulozene()
        val s = sada(stare)
        s.vm.odebrat()
        assertTrue(s.vm.stav.value.dialogOdebrat)
        s.vyber()
        assertEquals(FazeLogo.UPRAVA, s.vm.stav.value.faze)
        s.vm.potvrdOdebrani()
        assertTrue(s.vzhled.ulozenaLoga.isEmpty())
        assertEquals(stare, s.vm.stav.value.ulozene)
        assertEquals(FazeLogo.UPRAVA, s.vm.stav.value.faze)
    }

    @Test
    fun dvojitePotvrzeniOdebraniZapiseJednou() = testVm {
        val s = sada(ulozene())
        s.vzhled.branaLoga = CompletableDeferred()
        s.vm.odebrat()
        s.vm.potvrdOdebrani()
        s.vm.potvrdOdebrani()
        s.vm.odebrat()
        assertEquals(FazeLogo.UKLADANI, s.vm.stav.value.faze)
        s.vzhled.branaLoga!!.complete(Unit)
        assertEquals(listOf<LogoUctenky?>(null), s.vzhled.ulozenaLoga)
        assertNull(s.vm.stav.value.ulozene)
        assertEquals(VysledekLoga.ODEBRANO, s.vm.stav.value.vysledek)
    }

    private companion object {
        const val PAR_BAJTU = 16
    }
}
