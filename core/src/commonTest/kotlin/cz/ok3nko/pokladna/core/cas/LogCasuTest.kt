package cz.ok3nko.pokladna.core.cas

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.StaticConfig
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.EIC
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.ok
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.db.udalosti
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.platform.FakeHodiny
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * docs/29 kap. 5.1, 13 a CLAUDE.md (logy): hlídání času neloguje zprávy výjimek (mohou nést hodnoty), jen typ s tagem;
 * detaily auditů času jsou jen `klic=hodnota` z čísel a výčtů, ASCII, ≤ 200 znaků, bez EIČ.
 */
class LogCasuTest {
    private class Zachyt : LogWriter() {
        val zaznamy = mutableListOf<String>()
        override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) {
            zaznamy += "$severity $tag $message ${throwable?.let { "THROWABLE" } ?: ""}"
        }
    }

    private val tajne = "TAJNE $EIC heslo=x"

    /** Výjimky v `poZapisu` (zápis `casFs`, přepočet upozornění) → jen typ, bez zprávy a throwable; nehází. */
    @Test
    fun poZapisuVyjimkyJenTyp() = runTest {
        val z = Zachyt()
        val log = Logger(StaticConfig(Severity.Verbose, listOf(z)), "Cas")
        val h = HlidaniCasuZaklad(
            zapisCasuFs = { _, _ -> throw IllegalStateException(tajne) },
            log = log,
            prostredi = EetEnvironment.PRODUKCE,
            hodiny = FakeHodiny(TED).also { it.monotonicVcetneSpanku = true },
            poZmeneUpozorneni = { throw UnsupportedOperationException(tajne) },
        )
        val p = prijeti(prostredi = EetEnvironment.PRODUKCE, podpis = true)
        val zaver = h.vyhodnot(p, KontextCasu(null, uzVyhodnoceno = false))
        assertTrue(zaver.ulozitCasFs)
        val s = ZaverCasu(
            listOf(UdalostCasu(TypUdalosti.ODCHYLKA_CASU, "zdroj=FS;pasmo=OK")),
            ulozitCasFs = true,
            odchylkaPokusuS = 0,
            mereni = zaver.mereni,
            pasmo = zaver.pasmo,
        )
        h.poZapisu(p, s) // nehází
        val text = z.zaznamy.joinToString("\n")
        assertTrue(text.contains("IllegalStateException"), text)
        assertTrue(text.contains("UnsupportedOperationException"), text)
        assertFalse(text.contains("TAJNE") || text.contains(EIC) || text.contains("THROWABLE"), text)
        assertTrue(z.zaznamy.all { it.contains(" Cas ") }, text)
        // paměť se aktualizovala i přes selhání dalších kroků (pořadí: paměť první)
        assertEquals(PasmoCasu.OK, h.stav.value.pasmo)
    }

    private val detail = Regex("^[A-Za-z0-9_;=+-]{1,200}$")

    /** Scénář přes všechny tvary auditu času (pásmo, TRZBA, zahození, mono, blokace, PIN, kotva): tvary a log. */
    @Test
    fun auditCasuTvaryALogBezCitlivych() = sCore { a ->
        val z = Zachyt()
        val o = Otevirac(a, logger = Logger(StaticConfig(Severity.Verbose, listOf(z))))
        val c = o.core(EetEnvironment.PRODUKCE)
        // zahození 3× (PRODUKCE bez podpisu)
        repeat(3) { o.mereni(c, napredS = 0, podpis = null, pokusId = it + 1L) }
        // hodiny +1 h: KRITICKE, TRZBA, blokace, PIN, prodej, oprava → automatické splnění pravidla 3
        o.hodiny.skok(3_600)
        o.mereni(c, napredS = 3_600, datTrzby = o.hodiny.cas + 200, pokusId = 4, trzbaId = 1)
        val n = assertIs<ProdejVysledek.NeverohodnyCas>(c.prodej.prodejHotove(listOf(pol()), h(4_500)))
        c.prodej.potvrdCasTelefonu(assertNotNull(n.potvrzeni)).ok()
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        o.hodiny.skok(-3_600)
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        // stojící monotónní hodiny při spánku → mono=NESPOLEHLIVE
        o.hodiny.spanek(3_600, monoPocita = false)
        o.mereni(c, napredS = 0, pokusId = 5, trzbaId = 2)
        c.stavRady.dokonci()
        val u = c.udalosti().filter { it.startsWith("ODCHYLKA_CASU|") || it.startsWith("NEVEROHODNY_CAS|") }
        val druhy = listOf(
            "ODCHYLKA_CASU|zdroj=FS;zahozeno=PODPIS;pocet=3",
            "ODCHYLKA_CASU|zdroj=FS;pasmo=KRITICKE;",
            "ODCHYLKA_CASU|zdroj=TRZBA;",
            "NEVEROHODNY_CAS|duvod=ODCHYLKA_OD_FS;",
            "NEVEROHODNY_CAS|potvrzeno;duvod=ODCHYLKA_OD_FS;",
            "ODCHYLKA_CASU|zdroj=FS;pasmo=OK;",
            "NEVEROHODNY_CAS|potvrzeno;duvod=PRED_POSLEDNIM_ZAZNAMEM;",
            "ODCHYLKA_CASU|zdroj=FS;mono=NESPOLEHLIVE;rozdil=",
        )
        for (d in druhy) assertTrue(u.any { it.startsWith(d) }, "chybí $d: $u")
        for (x in u) {
            val d = x.substringAfter('|')
            assertTrue(detail.matches(d), "detail: $x")
            assertFalse(d.contains(EIC), x)
        }
        val text = z.zaznamy.joinToString("\n")
        assertFalse(text.contains(EIC) || text.contains("THROWABLE"), text)
    }
}
