package cz.ok3nko.pokladna.printing

import cz.ok3nko.pokladna.core.uctenka.VydanaUctenka
import cz.ok3nko.pokladna.core.uctenka.VysledekUctenky
import cz.ok3nko.pokladna.jadro.testUctenka
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Konec úlohy u SPP ve službě – meze a chyby (docs/47 kap. 13.4, O1): rezerva podle objemu a limit `L` včetně stropů,
 * doba tisku jako spodní mez, pomalé vyprázdnění v limitu, samovolný bajt po připojení, „Zrušit“ během visícího zápisu
 * dotazu, výjimka až při čekání, socket otevřený i bez odpovědi.
 *
 * Doba čekání se měří od zápisu dotazu (= konec zápisu dat; zápis je ve virtuálním čase okamžitý, jen s prodlevou).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TiskovaSluzbaKonecUlohyTest {
    private class Odpojeno : Exception()

    private class S(test: TestScope, profil: ProfilTiskarny = testProfil(), odpovida: Boolean = true, radku: Int = 60) {
        val denik = DenikTisku()
        val transport = FakeTransport(profil.druh, denik)
        val spojeni = transport.spojeni
        val prijem = spojeni.sPrijmem(test.testTimeSource).also { if (!odpovida) it.odpoved = null }
        val uloziste = FakeUloziste(profil)
        val vydavatel = FakeVydavatel(denik)
        val kreslic = FakeKreslic(vyska = radku)
        val sluzba = TiskovaSluzba(
            transporty = listOf(transport),
            uloziste = uloziste,
            zamek = FakeZamek(denik),
            kreslic = kreslic,
            vydavatel = vydavatel,
            podminky = FakePodminky(),
            textyStranky = { testTextyStranky() },
            scope = test,
            cas = test.testTimeSource,
        )
        val stav get() = sluzba.stav.value

        /** Virtuální čas zápisu dotazu `DLE EOT 1`. */
        var casDotazu = -1L

        init {
            spojeni.priZapisu = { _, blok ->
                if (blok.contentEquals(EscPos.dotazStavu())) casDotazu = test.testScheduler.currentTime
            }
        }

        /** Bajty dat úlohy (`Odeslano.bajtu`): bez výplně, `ESC @` a dotazu. */
        val bajtuDat get() = spojeni.data.size - EscPos.vypln().bajty.size - EscPos.init().bajty.size -
            EscPos.dotazStavu().size * spojeni.pocetDotazu
    }

    private fun TestScope.tisk(s: S, z: ZadaniTisku = testZadani()): StavTisku {
        assertTrue(s.sluzba.tiskni(z))
        advanceUntilIdle()
        return s.stav
    }

    /** Doba tisku rastru: výška / 480 bodů za sekundu, nejvýš 5 s. */
    private fun dobaTisku(radku: Int) = minOf(5_000L, radku * 1_000L / 480)

    private fun rezerva(bajtu: Int, dobaZapisuMs: Long) =
        (bajtu * 1_000L / 4_000 - dobaZapisuMs).coerceIn(1_000, 10_000)

    private fun limitL(bajtu: Int) = minOf(20_000L, 3_000 + bajtu * 1_000L / 2_000)

    private fun assertKolem(ocekavano: Long, skutecne: Long, co: String) =
        assertTrue(skutecne in ocekavano..ocekavano + CekaniNaKonec.KROK_MS, "$co: $skutecne, čekáno $ocekavano")

    // --- rezerva K-A u tiskárny, která neodpovídá

    @Test
    fun rezervaRosteSObjememDat() = runTest {
        val s = S(this, odpovida = false, radku = 500)
        val h = assertIs<StavTisku.Hotovo>(tisk(s))
        val ocekavano = rezerva(s.bajtuDat, h.dobaMs)
        assertTrue(ocekavano in 5_000..9_000, "rozsah testu: $ocekavano")
        assertTrue(ocekavano > dobaTisku(500))
        assertKolem(ocekavano, currentTime - s.casDotazu, "rezerva")
        assertFalse(h.nepotvrzenyKonec)
        assertEquals(false, s.uloziste.profil?.potvrzujeKonec)
    }

    @Test
    fun rezervaMaStrop10s() = runTest {
        val s = S(this, odpovida = false, radku = 1_500)
        val h = assertIs<StavTisku.Hotovo>(tisk(s))
        assertTrue(s.bajtuDat * 1_000L / 4_000 > 10_000, "objem nad strop")
        assertEquals(10_000, currentTime - s.casDotazu)
        assertFalse(h.nepotvrzenyKonec)
    }

    @Test
    fun rezervaOdectePomalyZapis() = runTest {
        val s = S(this, testProfil().copy(prodlevaMs = 20), odpovida = false, radku = 500)
        val h = assertIs<StavTisku.Hotovo>(tisk(s))
        assertTrue(h.dobaMs > 1_000, "zápis trval ${h.dobaMs} ms")
        val ocekavano = rezerva(s.bajtuDat, h.dobaMs)
        assertTrue(ocekavano < s.bajtuDat * 1_000L / 4_000, "doba zápisu se odečetla")
        assertTrue(ocekavano > dobaTisku(500), "rozsah testu: $ocekavano")
        assertKolem(ocekavano, currentTime - s.casDotazu, "rezerva po pomalém zápisu")
    }

    @Test
    fun dobaTiskuJeSpodniMezIBezOdpovediIPoPotvrzeni() = runTest {
        // velmi pomalý zápis: rezerva klesne na 1 s, doba tisku (2 000 řádků ≈ 4,2 s) je delší
        for (odpovida in listOf(false, true)) {
            val s = S(this, testProfil().copy(prodlevaMs = 100), odpovida = odpovida, radku = 2_000)
            val h = assertIs<StavTisku.Hotovo>(tisk(s))
            assertEquals(1_000, rezerva(s.bajtuDat, h.dobaMs), "rezerva na minimu")
            assertKolem(dobaTisku(2_000), currentTime - s.casDotazu, "odpovida=$odpovida")
            assertEquals(odpovida, s.uloziste.profil?.potvrzujeKonec)
            assertFalse(h.nepotvrzenyKonec)
        }
    }

    // --- limit L u tiskárny, která už odpověděla

    @Test
    fun limitRosteSObjememAMaStrop20s() = runTest {
        for ((radku, strop) in listOf(500 to false, 2_000 to true)) {
            val s = S(this, testProfil().copy(potvrzujeKonec = true), odpovida = false, radku = radku)
            val h = assertIs<StavTisku.Hotovo>(tisk(s))
            val l = limitL(s.bajtuDat)
            assertEquals(strop, l == 20_000L, "radku=$radku L=$l")
            assertKolem(l, currentTime - s.casDotazu, "L radku=$radku")
            assertTrue(h.nepotvrzenyKonec)
            assertEquals(false, s.uloziste.profil?.potvrzujeKonec)
        }
    }

    // --- pomalé vyprázdnění: odpověď pozdě, ale v limitu

    @Test
    fun ucenaTiskarnaOdpovedPozdeAleVLimituPotvrdiBezVarovani() = runTest {
        val s = S(this, testProfil().copy(potvrzujeKonec = true))
        s.prijem.zpozdeniMs = 4_000
        val h = assertIs<StavTisku.Hotovo>(tisk(s))
        assertTrue(4_000 < limitL(s.bajtuDat), "zpoždění je v limitu ${limitL(s.bajtuDat)}")
        assertKolem(4_000, currentTime - s.casDotazu, "pozdní odpověď")
        assertFalse(h.nepotvrzenyKonec)
        assertEquals(true, s.uloziste.profil?.potvrzujeKonec)
    }

    @Test
    fun ucenaTiskarnaOdpovedAzZaLimitemJeNepotvrzena() = runTest {
        val s = S(this, testProfil().copy(potvrzujeKonec = true))
        s.prijem.zpozdeniMs = 30_000
        val h = assertIs<StavTisku.Hotovo>(tisk(s))
        assertKolem(limitL(s.bajtuDat), currentTime - s.casDotazu, "limit")
        assertTrue(h.nepotvrzenyKonec)
        assertEquals(false, s.uloziste.profil?.potvrzujeKonec)
    }

    @Test
    fun novaTiskarnaOdpovedVRezerveNauciAOdpovedPoNiNe() = runTest {
        val vRezerve = S(this)
        vRezerve.prijem.zpozdeniMs = 800
        val h1 = assertIs<StavTisku.Hotovo>(tisk(vRezerve))
        assertKolem(800, currentTime - vRezerve.casDotazu, "odpověď během rezervy")
        assertFalse(h1.nepotvrzenyKonec)
        assertEquals(true, vRezerve.uloziste.profil?.potvrzujeKonec, "odpověď se během rezervy přijímá")

        val poRezerve = S(this)
        poRezerve.prijem.zpozdeniMs = 1_500
        val h2 = assertIs<StavTisku.Hotovo>(tisk(poRezerve))
        assertEquals(1_000, currentTime - poRezerve.casDotazu)
        assertFalse(h2.nepotvrzenyKonec)
        assertEquals(false, poRezerve.uloziste.profil?.potvrzujeKonec)
    }

    // --- samovolný bajt po připojení

    @Test
    fun samovolnyPlatnyBajtPoPripojeniNeniPotvrzeni() = runTest {
        for (ucena in listOf(false, true)) {
            val s = S(this, testProfil().copy(potvrzujeKonec = ucena), odpovida = false)
            s.prijem.samovolne = byteArrayOf(0x12)
            val h = assertIs<StavTisku.Hotovo>(tisk(s))
            val cekano = if (ucena) limitL(s.bajtuDat) else 1_000L
            assertKolem(cekano, currentTime - s.casDotazu, "ucena=$ucena")
            assertEquals(false, s.uloziste.profil?.potvrzujeKonec, "ucena=$ucena")
            assertEquals(ucena, h.nepotvrzenyKonec)
        }
    }

    // --- „Zrušit“ během visícího zápisu dotazu

    @Test
    fun zrusitBehemVisicihoZapisuDotazuDaHotovoAUvolniZamek() = runTest {
        val s = S(this, testProfil().copy(potvrzujeKonec = true, dotiskNavicMs = 30_000))
        var zapisZrusen = false
        var zapisVisi = false
        s.spojeni.priZapisu = { _, blok ->
            if (blok.contentEquals(EscPos.dotazStavu())) {
                zapisVisi = true
                try {
                    awaitCancellation()
                } finally {
                    zapisZrusen = true
                }
            }
        }
        assertTrue(s.sluzba.tiskni(testZadani()))
        runCurrent()
        while (!zapisVisi) advanceTimeBy(10)
        assertIs<StavTisku.Dotisk>(s.stav)
        advanceTimeBy(1_000)
        val zrusenoV = currentTime
        s.sluzba.zrus()
        advanceTimeBy(CekaniNaKonec.KROK_MS * 2)
        val h = assertIs<StavTisku.Hotovo>(s.stav)
        assertTrue(h.nepotvrzenyKonec)
        assertTrue(currentTime - zrusenoV <= CekaniNaKonec.KROK_MS * 2, "bez watchdogu i dotiskNavicMs")
        assertTrue(zapisZrusen, "zápis dotazu se zrušil (transport zavře socket)")
        assertEquals(1, s.spojeni.zavreno)
        assertEquals(listOf("zavri", "odemceno"), s.denik.udalosti.takeLast(2))
        assertEquals(true, s.uloziste.profil?.potvrzujeKonec, "učení se nemění")
        assertEquals(1, s.vydavatel.volani)
        s.spojeni.priZapisu = { _, _ -> }
        assertTrue(s.sluzba.tiskni(testZadani(2)), "zámek je volný")
        advanceUntilIdle()
        assertIs<StavTisku.Hotovo>(s.stav)
        assertEquals(2, s.vydavatel.volani)
    }

    @Test
    fun visiciZapisDotazuUNoveTiskarnyJeBezVarovani() = runTest {
        val s = S(this)
        s.spojeni.priZapisu = { _, blok -> if (blok.contentEquals(EscPos.dotazStavu())) awaitCancellation() }
        val od = currentTime
        val h = assertIs<StavTisku.Hotovo>(tisk(s))
        assertKolem(Odesilac.WATCHDOG_MS, currentTime - od, "watchdog")
        // NEPOTVRZENO: varování jen u tiskárny, která jindy odpovídá
        assertFalse(h.nepotvrzenyKonec)
        assertEquals(false, s.uloziste.profil?.potvrzujeKonec)
    }

    @Test
    fun poWatchdoguDotazuSeNaDotiskNavicNecekaSocketJeZavreny() = runTest {
        val s = S(this, testProfil().copy(dotiskNavicMs = 30_000))
        s.spojeni.priZapisu = { _, blok -> if (blok.contentEquals(EscPos.dotazStavu())) awaitCancellation() }
        val od = currentTime
        assertIs<StavTisku.Hotovo>(tisk(s))
        assertKolem(Odesilac.WATCHDOG_MS, currentTime - od, "jen watchdog, bez dotiskNavicMs")
        assertEquals(1, s.spojeni.zavreno)
    }

    // --- „Zrušit“ v dotisku: jen tam, kde ho UI nabízí

    @Test
    fun zrusitPoPotvrzeniJeHotovoBezVarovaniAPreskociDotiskNavic() = runTest {
        val s = S(this, testProfil().copy(potvrzujeKonec = true, dotiskNavicMs = 30_000), radku = 2_000)
        assertTrue(s.sluzba.tiskni(testZadani()))
        runCurrent()
        while (s.casDotazu < 0) advanceTimeBy(10)
        assertEquals(true, assertIs<StavTisku.Dotisk>(s.stav).cekaNaPotvrzeni)
        advanceTimeBy(1_000) // odpověď už přišla, doba tisku (≈ 4,2 s) ještě běží
        val zrusenoV = currentTime
        s.sluzba.zrus()
        advanceTimeBy(CekaniNaKonec.KROK_MS * 2)
        val h = assertIs<StavTisku.Hotovo>(s.stav)
        assertFalse(h.nepotvrzenyKonec, "tiskárna konec potvrdila")
        assertTrue(currentTime - zrusenoV <= CekaniNaKonec.KROK_MS * 2, "bez zbytku doby tisku i dotiskNavicMs")
        assertEquals(true, s.uloziste.profil?.potvrzujeKonec)
        assertEquals(1, s.spojeni.zavreno)
        assertEquals(1, s.vydavatel.volani)
    }

    /** Obsluha klepne „Zrušit“ při zápisu posledního bloku dat: [Odesilac] už nekontroluje, data odešla. */
    private fun S.zrusitPriPoslednimBloku(test: TestScope): () -> Long {
        var casKonce = -1L
        val puvodni = spojeni.priZapisu
        spojeni.priZapisu = { poradi, blok ->
            puvodni(poradi, blok)
            if (blok.contentEquals(EscPos.konec().bajty)) {
                casKonce = test.testScheduler.currentTime
                sluzba.zrus()
            }
        }
        return { casKonce }
    }

    @Test
    fun pozdniZrusitNeskratiDotiskUBle() = runTest {
        val s = S(this, testProfilBle().copy(dotiskNavicMs = 5_000))
        s.spojeni.prijem = null
        s.transport.jakoBle()
        val casKonce = s.zrusitPriPoslednimBloku(this)
        val h = assertIs<StavTisku.Hotovo>(tisk(s))
        assertTrue(casKonce() >= 0, "poslední blok se zapsal")
        assertTrue(currentTime - casKonce() >= dobaTisku(60) + 5_000, "doba tisku i dotiskNavicMs celé")
        assertFalse(h.nepotvrzenyKonec)
        assertEquals(0, s.spojeni.pocetDotazu)
    }

    @Test
    fun pozdniZrusitNeskratiCekaniUTiskarnyKteraNepotvrzuje() = runTest {
        val s = S(this, testProfil().copy(dotiskNavicMs = 5_000), odpovida = false)
        val casKonce = s.zrusitPriPoslednimBloku(this)
        val h = assertIs<StavTisku.Hotovo>(tisk(s))
        assertTrue(casKonce() >= 0)
        assertEquals(false, assertNotNull(s.uloziste.profil).potvrzujeKonec)
        // UI „Zrušit“ v dotisku nenabízí: rezerva (≥ 1 s) i dotiskNavicMs proběhnou celé
        assertTrue(currentTime - s.casDotazu >= 1_000 + 5_000, "${currentTime - s.casDotazu}")
        assertFalse(h.nepotvrzenyKonec)
    }

    @Test
    fun pozdniZrusitSeUNauceneTiskarnyZahodiAKonecSePotvrdi() = runTest {
        val s = S(this, testProfil().copy(potvrzujeKonec = true, dotiskNavicMs = 5_000))
        val casKonce = s.zrusitPriPoslednimBloku(this)
        val h = assertIs<StavTisku.Hotovo>(tisk(s))
        assertTrue(casKonce() >= 0)
        assertFalse(h.nepotvrzenyKonec, "zrušení z odesílání přišlo pozdě, konec se potvrdil")
        assertTrue(currentTime - s.casDotazu >= dobaTisku(60) + 5_000, "${currentTime - s.casDotazu}")
    }

    // --- chyby při čekání

    @Test
    fun vyjimkaCteniAzPoDotazuJePreruseni() = runTest {
        for (chyba in listOf<Exception>(Odpojeno(), ZapisOdmitnut())) {
            val s = S(this, testProfil().copy(potvrzujeKonec = true, dotiskNavicMs = 5_000))
            s.spojeni.prijem = object : PrijemTisku {
                override suspend fun precti(cil: ByteArray): Int = if (s.spojeni.dotazZapsan) throw chyba else 0
            }
            val c = assertIs<StavTisku.Chyba>(tisk(s))
            assertEquals(ChybaTisku.PRERUSENO, c.druh, chyba::class.simpleName)
            assertTrue(c.vydaniZapsano)
            assertEquals(1, s.spojeni.pocetDotazu)
            assertEquals(1, s.spojeni.zavreno)
            assertEquals(1, s.vydavatel.volani)
            assertEquals(s.casDotazu, currentTime, "při chybě se na dotiskNavicMs nečeká")
            assertEquals(true, s.uloziste.profil?.potvrzujeKonec, "chyba spojení učení nemění")
        }
    }

    @Test
    fun vyjimkaZapisuDotazuJePreruseni() = runTest {
        val s = S(this)
        s.spojeni.priZapisu = { _, blok -> if (blok.contentEquals(EscPos.dotazStavu())) throw Odpojeno() }
        val c = assertIs<StavTisku.Chyba>(tisk(s))
        assertEquals(ChybaTisku.PRERUSENO, c.druh)
        assertTrue(c.vydaniZapsano)
        assertEquals(1, s.vydavatel.volani)
        assertEquals(1, s.spojeni.zavreno)
    }

    // --- socket otevřený do konce dotiskNavicMs

    @Test
    fun socketOtevrenyDoKonceDotiskuNavicIBezOdpovedi() = runTest {
        val s = S(this, testProfil().copy(dotiskNavicMs = 8_000), odpovida = false)
        assertTrue(s.sluzba.tiskni(testZadani()))
        runCurrent()
        while (s.casDotazu < 0) advanceTimeBy(10)
        val od = s.casDotazu
        // rezerva 1 s + 8 s navíc
        advanceTimeBy(od + 1_000 + 7_900 - currentTime)
        assertEquals(0, s.spojeni.zavreno)
        assertIs<StavTisku.Dotisk>(s.stav)
        advanceTimeBy(200)
        runCurrent()
        assertEquals(1, s.spojeni.zavreno)
        assertFalse(assertIs<StavTisku.Hotovo>(s.stav).nepotvrzenyKonec)
    }

    // --- vydání a výsledek

    @Test
    fun nepotvrzenyKonecNemeniKopiiNouzoveAniVydanou() = runTest {
        val vydana = VydanaUctenka(testUctenka(), 7, zaznamenano = false, jeKopie = true)
        for (odpovida in listOf(true, false)) {
            val s = S(this, testProfil().copy(potvrzujeKonec = true), odpovida = odpovida)
            s.vydavatel.vysledek = { VysledekUctenky.Ok(vydana) }
            val h = assertIs<StavTisku.Hotovo>(tisk(s))
            assertEquals(!odpovida, h.nepotvrzenyKonec)
            assertTrue(h.kopie)
            assertTrue(h.nouzove)
            assertSame(vydana, h.vydana)
            assertEquals(1, s.vydavatel.volani)
            assertEquals(1, s.spojeni.pocetDotazu)
        }
    }

    @Test
    fun zkusebniStrankaUloziUceniIZmerenouRychlost() = runTest {
        val s = S(this)
        assertIs<StavTisku.Hotovo>(tisk(s, ZadaniTisku.ZkusebniStranka))
        val p = assertNotNull(s.uloziste.profil)
        assertTrue(p.potvrzujeKonec)
        assertNotNull(p.zmerenoBps)
        assertEquals(0, s.vydavatel.volani, "zkušební stránka nic nevydává")
        assertEquals(1, s.spojeni.pocetDotazu)
    }
}
