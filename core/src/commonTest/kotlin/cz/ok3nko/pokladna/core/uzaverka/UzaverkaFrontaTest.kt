package cz.ok3nko.pokladna.core.uzaverka

import cz.ok3nko.pokladna.core.db.cekejNa
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.ok
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.fronta.AktivitaFronty
import cz.ok3nko.pokladna.core.fronta.FrontaTest
import cz.ok3nko.pokladna.core.fronta.naIo
import cz.ok3nko.pokladna.core.fronta.nedoruceno
import cz.ok3nko.pokladna.core.fronta.pokusy
import cz.ok3nko.pokladna.core.fronta.prijatoPg
import cz.ok3nko.pokladna.core.fronta.skript
import cz.ok3nko.pokladna.core.fronta.stavyTrzeb
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/** Uzávěrka a fronta EET (docs/35 kap. 6.4, 12): doslání spouštěčem `UZAVERKA`, globální backoff, uzavřená směna. */
class UzaverkaFrontaTest {
    @Test
    fun navrhSpustiDoslaniSpoustecemUzaverkaAPotvrzenouTrzbuPocita() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        f.odesilac.skript(prijatoPg())
        val n = assertIs<UzaverkaVysledek.Ok<NavrhUzaverky>>(naIo { c.uzaverky.navrh() }).hodnota // výchozí limit
        assertEquals(listOf("POTVRZENA"), c.stavyTrzeb())
        assertEquals(listOf("UZAVERKA"), c.driver.radky("SELECT spoustec FROM pokus_odeslani", 1))
        assertEquals(1, n.souhrn.eetPotvrzeno)
        assertEquals(0, n.souhrn.eetCeka)
    }

    @Test
    fun vychoziLimitSeOdvodiOdMezniDobyAZacneDoslaniIPriDvaceti() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1) { t -> t.pokladna(mezniDobaMs = 20_000) }
        f.odesilac.skript(prijatoPg())
        // pevných 15 s nestačí (timeout opakování 20 s + rezerva fronty 2 s): fronta pokus nezačne
        naIo { c.uzaverky.navrh(15.seconds) }
        assertEquals(listOf("CEKA"), c.stavyTrzeb())
        assertEquals(emptyList(), c.pokusy())
        // výchozí limit = 20 s + 2 s + 3 s: doslání začne a tržba je potvrzená
        val n = assertIs<UzaverkaVysledek.Ok<NavrhUzaverky>>(naIo { c.uzaverky.navrh() }).hodnota
        assertEquals(listOf("POTVRZENA"), c.stavyTrzeb())
        assertEquals(1, n.souhrn.eetPotvrzeno)
    }

    @Test
    fun navrhRespektujeGlobalniBackoff() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 2)
        f.odesilac.skript(nedoruceno, prijatoPg())
        naIo { c.uzaverky.navrh() }
        // StavFronty se přepočítává asynchronně (notifikace DB, scope fronty) a fronta může po dávce ještě něco
        // dokončovat (interní požadavky): `stav.value` hned po návratu `navrh` je neurčité → počkat na klid fronty
        // a na přepočet backoffu (reálný čas, korutiny DB běží na IO)
        cekejNa { c.fronta.stav.value.aktivni == AktivitaFronty.Necinna && c.fronta.stav.value.backoffDoMs != null }
        val po1 = c.pokusy().size
        assertTrue(po1 >= 1)
        assertNotNull(c.fronta.stav.value.backoffDoMs, "po NEDORUCENO běží globální backoff")
        // další návrh hned po neúspěchu: backoff platí, žádný nový pokus
        val n = assertIs<UzaverkaVysledek.Ok<NavrhUzaverky>>(naIo { c.uzaverky.navrh() }).hodnota
        assertEquals(po1, c.pokusy().size)
        assertTrue(n.souhrn.eetCeka >= 1)
    }

    @Test
    fun stornoADoslaniTrzbyZUzavreneSmenyProjdou() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        val navrh = assertIs<UzaverkaVysledek.Ok<NavrhUzaverky>>(c.uzaverky.navrh(0.seconds)).hodnota
        val prvni = assertIs<UzaverkaVysledek.Ok<Uzaverka>>(c.uzaverky.uzavri(navrh, null, null)).hodnota
        assertEquals(1, prvni.souhrn.eetCeka) // směna uzavřena s tržbou čekající na FS
        // doslání tržby z uzavřené směny
        f.odesilac.skript(prijatoPg())
        naIo { c.fronta.zpracuj(Spoustec.PLAN) }
        assertEquals(listOf("POTVRZENA"), c.stavyTrzeb())
        // storno tržby z uzavřené směny
        c.prodej.storno(TrzbaId(1), h(3_000), ZpusobVraceni.HOTOVE).ok()
        assertEquals(2L, c.driver.dotazLong("SELECT count(*) FROM trzba"))
        // uzávěrka stále jen jedna, uzavřená směna se nezměnila; storno patří do další
        assertEquals(1L, c.driver.dotazLong("SELECT count(*) FROM uzaverka"))
        assertEquals(1, prvni.souhrn.eetCeka)
        val dalsi = assertIs<UzaverkaVysledek.Ok<NavrhUzaverky>>(c.uzaverky.navrh(0.seconds)).hodnota
        assertEquals(1, dalsi.souhrn.pocetStoren)
    }
}
