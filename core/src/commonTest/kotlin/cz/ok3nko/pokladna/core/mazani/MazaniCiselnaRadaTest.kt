package cz.ok3nko.pokladna.core.mazani

import cz.ok3nko.pokladna.core.OdpovediVolby
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.PROD
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.ok
import cz.ok3nko.pokladna.core.db.overInvariantRady
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.prod
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.db.volba
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.platform.FakeHodiny
import cz.ok3nko.pokladna.core.platform.FakeTrezor
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.zaloha.novyTelefonProdukce
import cz.ok3nko.pokladna.core.zaloha.obnovAOtevri
import cz.ok3nko.pokladna.core.zaloha.prodejPoPotvrzeni
import cz.ok3nko.pokladna.core.zaloha.vlozCertifikat
import cz.ok3nko.pokladna.core.zaloha.vytvorNeboNull
import cz.ok3nko.pokladna.core.zaloha.zvolPoObnove
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Číselná řada a hodiny po ročním mazání (docs/48 kap. 6): číslo smazaného roku nesmí vzniknout znovu. */
class MazaniCiselnaRadaTest {
    private val y = 2027
    private val cas = zacatekRoku(2028) + 30 * DEN

    /** 20. 12. smazaného a staršího roku (po datu vydání aplikace, jinak by zasáhlo dřívější pravidlo). */
    private val vracene = listOf(zacatekRoku(2028) - 12 * DEN, zacatekRoku(2027) - 12 * DEN)

    /** PRODUKCE se smazaným rokem [y]; trezor zná jeho řadu, pokud [sTrezorem]. */
    private suspend fun smazano(adresar: String, sTrezorem: Boolean = true): Pair<Otevirac, PokladnaCore> {
        val (o, c) = pokladnaSDaty(adresar, cas, PROD) { t ->
            vlozCertifikat(t)
            t.celyRok(y)
            t.prijatyProdej(2028)
            t.prijatyProdej(2028, den = 12)
        }
        c.smazRok(y)
        val stavy = if (sTrezorem) listOf(StavRady(y, 1, 8), StavRady(2028, 1, 2)) else emptyList()
        o.trezor.stavy[PROD] = stavy.toMutableList()
        o.hodiny.posun(60)
        return o to c
    }

    /** Hodiny ve smazaném nebo starším roce: nepotvrditelné, nic se nezapíše. */
    private suspend fun PokladnaCore.neprodava(popis: String) {
        val pred = driver.dotazLong("SELECT count(*) FROM cislo_dokladu")
        val posledni = TrzbaId(driver.dotazLong("SELECT max(id) FROM trzba")!!)
        val pokusy = listOf(
            "hotově" to prodej.prodejHotove(listOf(pol()), h(4_500)),
            "QR" to prodej.rezervujQr(listOf(pol()), h(4_500)),
            "storno" to prodej.storno(posledni, h(100), ZpusobVraceni.HOTOVE),
            "kontrola času" to prodej.overCas(),
        )
        for ((co, v) in pokusy) {
            val n = assertIs<ProdejVysledek.NeverohodnyCas>(v, "$popis, $co: $v")
            assertEquals(DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM, n.duvod, "$popis, $co")
            assertNull(n.potvrzeni, "$popis, $co: nejde potvrdit")
        }
        assertEquals(pred, driver.dotazLong("SELECT count(*) FROM cislo_dokladu"), popis)
        assertEquals(0L, driver.dotazLong("SELECT count(*) FROM ciselna_rada WHERE rok <= $y"), popis)
    }

    @Test
    fun hodinyZpetZaBehu() = sCore { a ->
        val (o, c) = smazano(a)
        for (t in vracene) {
            for (stavy in listOf(o.trezor.stavy[PROD], mutableListOf())) {
                o.trezor.stavy[PROD] = stavy!!
                o.hodiny.cas = t
                c.neprodava("$t, trezor ${stavy.size}")
            }
        }
        o.hodiny.cas = cas + 600
        assertIs<ProdejVysledek.Ok<*>>(c.prodej.prodejHotove(listOf(pol()), h(4_500)))
    }

    /** Start aplikace s hodinami ve smazaném roce: žádný falešný restart řady, prodej stojí jen na hodinách. */
    @Test
    fun hodinyZpetPriStartu() = sCore { a ->
        for (sTrezorem in listOf(true, false)) {
            val adresar = platforma.novyAdresar()
            val (o, c) = smazano(adresar, sTrezorem)
            val restartu = "SELECT count(*) FROM udalost WHERE typ = 'RESTART_RADY'"
            val pred = c.driver.dotazLong(restartu) // jeden je z fixtury
            c.zavri()
            for (t in vracene) {
                o.hodiny.cas = t
                val c2 = o.prod()
                val popis = "$t, trezor $sTrezorem ($a)"
                assertNull(c2.rozhodnutiZarizeni.value, popis)
                c2.neprodava(popis)
                assertEquals(pred, c2.driver.dotazLong(restartu), popis)
                c2.zavri()
            }
            // správné hodiny: prodej pokračuje v řadě 2028
            o.hodiny.cas = cas + 600
            val c3 = o.prod()
            assertNull(c3.rozhodnutiZarizeni.value)
            assertEquals("2810000003", c3.prodejPoPotvrzeni("po startu"))
            c3.zavri()
            platforma.smaz(adresar)
        }
    }

    /** Po obnově by jinak šel odlehlý rok potvrdit (docs/43 Q3 A); smazaný rok ne. */
    @Test
    fun hodinyZpetPoObnove() = sCore { a ->
        val (o, c) = smazano(a)
        val zip = c.vytvorNeboNull()?.bajty ?: return@sCore
        c.zavri()
        val novy = novyTelefonProdukce(o.hodiny.cas)
        val c2 = novy.obnovAOtevri(zip)
        c2.zvolPoObnove("po mazání")
        for (t in vracene) {
            novy.hodiny.cas = t
            c2.neprodava("po obnově $t")
        }
        novy.hodiny.cas = cas + 600
        c2.prodejPoPotvrzeni("po obnově")
        assertEquals(listOf(y), c2.mazani.smazane().ok().map { it.rok }, "záznam mazání přešel v DB")
        c2.zavri()
        platforma.smaz(novy.adresar)
    }

    /**
     * Záloha z doby **před** mazáním na novém telefonu (nové Z): smazaný rok se vrátí, po novém exportu ho jde smazat
     * znovu a hodiny vrácené do něj pak zase nejde potvrdit.
     */
    @Test
    fun obnovaZDobyPredMazanim() = sCore { a ->
        val (o, c) = pokladnaSDaty(a, cas, PROD) { t ->
            vlozCertifikat(t)
            t.celyRok(y)
            t.prijatyProdej(2028)
            t.prijatyProdej(2028, den = 12)
        }
        val zip = c.vytvorNeboNull()?.bajty ?: return@sCore
        o.hodiny.posun(60)
        c.smazRok(y)
        c.zavri()

        val novy = novyTelefonProdukce(cas + 600)
        val c2 = novy.obnovAOtevri(zip)
        val z = c2.zvolPoObnove("před mazáním")
        assertEquals(emptyList(), c2.mazani.smazane().ok())
        assertEquals("28${z}0000001", c2.prodejPoPotvrzeni("nové Z"), "číslo starého telefonu se neopakuje")
        novy.hodiny.posun(60)
        c2.smazRok(y)
        c2.overIntegritu()
        for (t in vracene) {
            novy.hodiny.cas = t
            c2.neprodava("po druhém smazání $t")
        }
        c2.zavri()
        platforma.smaz(novy.adresar)
    }

    @Test
    fun provozPoMazani() = sCore { a ->
        val (o, c) = smazano(a)
        suspend fun dal() = o.hodiny.posun(60)
        val hotove = c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        assertEquals("2810000003", hotove.poradCis)
        dal()
        val qr = c.prodej.rezervujQr(listOf(pol()), h(4_500)).ok()
        assertEquals("2810000004", qr.poradCis)
        dal()
        c.prodej.zaplacenoQr(qr.poradCis, h(4_500), h(0)).ok()
        assertEquals("2810000005", c.prodej.storno(hotove.id, h(500), ZpusobVraceni.HOTOVE).ok().poradCis)
        dal()
        // volba nového Z: řada 2028 nového Z od jedničky, smazaný rok nevadí
        val v = c.volba()
        val z = v.volnaZ.first()
        var zm = c.zvolZ(v, z, "MOBIL-NEW$z", OdpovediVolby(null, false))
        if (zm is ZmenaZVysledek.VyzadujePotvrzeni) zm = c.zvolZ(v, z, "MOBIL-NEW$z", OdpovediVolby(null, true))
        assertIs<ZmenaZVysledek.Zmeneno>(zm, "$zm")
        dal()
        assertEquals("28${z}0000001", c.prodejPoPotvrzeni("nové Z"))
        overInvariantRady(c.driver)
        c.overIntegritu()
    }

    /** Tentýž telefon s prázdným trezorem (nová značka) nepovažuje pokladnu po mazání za prázdnou. */
    @Test
    fun evidencePoMazaniNeniPrazdna() = sCore { a ->
        val (o, c) = smazano(a, sTrezorem = false)
        val instalace = (o.trezor.znacka as Trezor.Nalezeno).hodnota
        c.zavri()
        val o2 = Otevirac(a, FakeHodiny(cas + 600), FakeTrezor(produkcni = true))
        o2.trezor.znacka = Trezor.Nalezeno(instalace)
        val c2 = o2.prod()
        assertTrue(c2.driver.dotazLong("SELECT count(*) FROM trzba")!! > 0)
        assertEquals("2810000003", c2.prodejPoPotvrzeni("prázdný trezor"))
    }
}
