package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.format.EetFormat
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Kontrola hodin × přechod roku × letní čas (docs/25 kap. 3.6, 4.2–4.5): potvrzení času a vylučování podle
 * snímku `rowid` (ne podle času), časy SEČ/SELČ v Datech, dvojí hodina při přechodu na zimní čas.
 */
class HodinyPrechodRokuTest {

    private fun cas(s: String) = assertNotNull(EetFormat.parseDateTime(s), s)

    private fun neverohodny(v: ProdejVysledek<*>, duvod: DuvodNeverohodnehoCasu): ProdejVysledek.NeverohodnyCas {
        val n = assertIs<ProdejVysledek.NeverohodnyCas>(v, "$v")
        assertEquals(duvod, n.duvod)
        return n
    }

    /**
     * Silvestr: číslo roku 2028 v 0:02, hodiny se pak vrátí o 3,5 min (v toleranci 5 min) → pravidlo 3 projde,
     * pravidlo 5 `ROK_PRED_POTVRZENYM` (R jen z vlastních čísel → token). Po potvrzení vyloučí snímek `idC`
     * čísla roku 2028 vzniklá **před** potvrzením: prodej dostane další číslo řady 2027. Číslo roku 2028
     * vzniklé **po** potvrzení se počítá vždy (dotazy `…Po`) – další vrácení hodin se znovu chytí.
     */
    @Test
    fun potvrzeniPresNovyRokVylucujePodleRowid() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.hodiny.cas = cas("2027-12-31T23:50:00+01:00")
        val c = o.prodejni()
        assertEquals("2700000001", c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis)
        o.hodiny.cas = cas("2028-01-01T00:02:00+01:00")
        assertEquals("2800000001", c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis)
        // hodiny zpět o 210 s: přes Nový rok zpět
        o.hodiny.cas = cas("2027-12-31T23:58:30+01:00")
        val n = neverohodny(c.prodej.prodejHotove(listOf(pol()), h(4_500)), DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM)
        val token = assertNotNull(n.potvrzeni, "R jen z vlastních čísel → lze potvrdit")
        // odmítnutí nic nespotřebovalo
        assertEquals(
            listOf("2027|1", "2028|1"),
            c.driver.radky("SELECT rok, posledni FROM ciselna_rada ORDER BY rok", 2),
        )
        c.prodej.potvrdCasTelefonu(token).ok()
        val potvrzeni = c.udalosti().single { it.contains("potvrzeno;") }
        assertTrue(
            potvrzeni.matches(
                Regex("^NEVEROHODNY_CAS\\|potvrzeno;duvod=ROK_PRED_POTVRZENYM;ted=\\d+;idT=2;idC=2;mez=\\d{4}$"),
            ),
            potvrzeni,
        )
        // po potvrzení: další číslo řady 2027 (souvisle), čas Dat v SEČ
        val t27 = c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        assertEquals("2700000002", t27.poradCis)
        assertTrue(dataXml(c, t27.poradCis).contains("dat_trzby=\"2027-12-31T23:58:30+01:00\""))
        // číslo roku 2028 vzniklé po potvrzení (rowid > idC) se počítá vždy: zpět o 90 s → pravidlo 5 znovu
        o.hodiny.cas = cas("2028-01-01T00:01:00+01:00")
        assertEquals("2800000002", c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis)
        o.hodiny.cas = cas("2027-12-31T23:59:30+01:00")
        assertNotNull(
            neverohodny(c.prodej.prodejHotove(listOf(pol()), h(4_500)), DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM)
                .potvrzeni,
        )
        // a vrácení pod čas záznamu po snímku (o víc než 5 min) → pravidlo 3, staré potvrzení nepomůže
        o.hodiny.cas = cas("2028-01-01T00:10:00+01:00")
        assertEquals("2800000003", c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis)
        o.hodiny.cas = cas("2027-12-31T23:59:00+01:00")
        neverohodny(c.prodej.prodejHotove(listOf(pol()), h(4_500)), DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM)
        overInvariantRady(c.driver)
    }

    /**
     * Potvrzení vylučuje jen záznamy se `id ≤ idT` / `rowid ≤ idC` a časem nad `t + 300`: QR rezervace z doby
     * hodin napřed (`rowid ≤ idC`) zaplacená po potvrzení → tržba po snímku s časem po potvrzení; kontrola dál
     * projde a rezervace z „budoucnosti“ nehlásí `DokoncenoPozde` (záporný rozdíl).
     */
    @Test
    fun rezervaceZHodinNapredPoPotvrzeni() = sCore { adresar ->
        val o = Otevirac(adresar)
        val t0 = o.hodiny.cas
        val c = o.prodejni()
        o.hodiny.cas = t0 + 30 * 86_400L // hodiny o měsíc napřed
        val r = c.prodej.rezervujQr(listOf(pol()), h(4_500)).ok()
        o.hodiny.cas = t0 + 60
        val token = assertNotNull(
            neverohodny(c.prodej.prodejHotove(listOf(pol()), h(4_500)), DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM)
                .potvrzeni,
        )
        c.prodej.potvrdCasTelefonu(token).ok()
        val t = c.prodej.zaplacenoQr(r.poradCis, h(4_500), h(0)).ok()
        assertEquals(emptyList(), t.varovani)
        assertEquals(o.hodiny.cas, t.datTrzby)
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        // tržba z rezervace vznikla po snímku → vrácení hodin pod její čas se chytí
        o.hodiny.cas -= 3_600
        neverohodny(c.prodej.prodejHotove(listOf(pol()), h(4_500)), DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM)
        overInvariantRady(c.driver)
    }

    /**
     * Letní čas: Data nesou čas s posunem SELČ/SEČ (`+02:00`/`+01:00`). Přechod na zimní čas – hodina 2:00–3:00
     * nastane dvakrát: 2:30 SELČ a pak 2:10 SEČ (o 40 min později) nejsou „před posledním záznamem“.
     */
    @Test
    fun letniCasADvojiHodina() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.hodiny.cas = cas("2028-10-29T02:30:00+02:00")
        val c = o.prodejni()
        val a = c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        o.hodiny.cas = cas("2028-10-29T02:10:00+01:00")
        assertEquals(40 * 60L, o.hodiny.cas - a.datTrzby, "o 40 min později v UTC")
        val b = c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        assertTrue(dataXml(c, a.poradCis).contains("dat_trzby=\"2028-10-29T02:30:00+02:00\""), dataXml(c, a.poradCis))
        assertTrue(dataXml(c, b.poradCis).contains("dat_trzby=\"2028-10-29T02:10:00+01:00\""), dataXml(c, b.poradCis))
        // jarní přechod: 1:59:59 SEČ → o sekundu později 3:00:00 SELČ
        o.hodiny.cas = cas("2029-03-25T01:59:59+01:00")
        val d = c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        o.hodiny.cas += 1
        val e = c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        assertTrue(dataXml(c, d.poradCis).contains("dat_trzby=\"2029-03-25T01:59:59+01:00\""))
        assertTrue(dataXml(c, e.poradCis).contains("dat_trzby=\"2029-03-25T03:00:00+02:00\""))
        assertEquals(
            listOf("2800000001", "2800000002", "2900000001", "2900000002"),
            listOf(a, b, d, e).map { it.poradCis },
        )
        overInvariantRady(c.driver)
    }

    /** Rok podle Prahy, ne UTC: 31. 12. 23:30 UTC = 1. 1. 0:30 SEČ → číslo nového roku. */
    @Test
    fun rokPodlePrahyNeUtc() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.hodiny.cas = cas("2027-12-31T23:30:00+00:00")
        val c = o.prodejni()
        val t = c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        assertEquals("2800000001", t.poradCis)
        assertTrue(dataXml(c, t.poradCis).contains("dat_trzby=\"2028-01-01T00:30:00+01:00\""))
    }

    private fun dataXml(c: cz.ok3nko.pokladna.core.PokladnaCore, porad: String): String =
        assertNotNull(c.driver.dotazString("SELECT data_xml FROM trzba WHERE porad_cis = '$porad'"))
}
