package cz.ok3nko.pokladna.core.db

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.StaticConfig
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.model.Pokladna
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Audit a výpisy prodeje (docs/25 kap. 8; `AuditProdejeTest`, `VypisyProdejTest`): bez EIČ, instalace, Dat. */
class VypisyProdejTest {
    private class Zachyt : LogWriter() {
        val zaznamy = mutableListOf<String>()
        override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) {
            zaznamy += "$severity $tag $message ${throwable?.stackTraceToString() ?: ""}"
        }
    }

    private val detail = Regex("^[A-Za-z0-9_;=.>-]{1,200}$")

    /** Detaily auditu: `klic=hodnota;…`, ASCII, ≤ 200, bez EIČ a instalace; logy jen typy. */
    @Test
    fun auditALogyBezCitlivychHodnot() = sCore { adresar ->
        val zachyt = Zachyt()
        val o = Otevirac(adresar, logger = Logger(StaticConfig(Severity.Verbose, listOf(zachyt))))
        o.trezor.stavy[PROD] = mutableListOf(StavRady(2030, 1, 1)) // odlehlý rok → ODCHYLKA_CASU
        var inst = ""
        val c = o.prodejni(EetEnvironment.PRODUKCE) { t -> inst = t.d.dbInfo().instalace }
        val p = c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        val r = c.prodej.rezervujQr(listOf(pol()), h(4_500)).ok()
        c.prodej.zrusQr(r.poradCis).ok()
        c.prodej.storno(p.id, h(100), ZpusobVraceni.HOTOVE).ok()
        o.hodiny.posun(-3_600)
        c.prodej.prodejHotove(listOf(pol()), h(4_500))
        o.hodiny.posun(3_600)
        c.sestavData = { _, _, _, _ -> throw IllegalStateException("TAJNE $EIC $inst") }
        c.prodej.prodejHotove(listOf(pol()), h(4_500))
        o.trezor.stavyVysledek = Trezor.Nedostupny(-5)
        val u = c.udalosti()
        for (z in u) {
            val d = z.substringAfter('|')
            if (z.startsWith("ZMENA_POKLADNY|")) continue // fixture
            assertTrue(detail.matches(d), "detail: $z")
            assertFalse(z.contains(EIC) || z.contains(inst), z)
        }
        assertTrue(u.contains("ODCHYLKA_CASU|zdroj=TREZOR;rok=2030"))
        assertTrue(u.any { it.startsWith("CISLO_PROPADLO|porad=") })
        assertTrue(u.any { it.startsWith("NEVEROHODNY_CAS|duvod=") })
        val logy = zachyt.zaznamy.joinToString("\n")
        assertFalse(logy.contains("TAJNE") || logy.contains(EIC) || logy.contains(inst), logy)
        assertTrue(logy.contains("IllegalStateException"))
    }

    /** `toString` veřejných typů bez EIČ a hodnoty tokenu. */
    @Test
    fun toStringBezEic() {
        val p = Pokladna(EIC, 1, "pokl-1", 1, 2000)
        assertFalse(p.toString().contains(EIC), p.toString())
        val n = ProdejVysledek.NeverohodnyCas(
            cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu.OVERIT_DATUM,
            cz.ok3nko.pokladna.core.prodej.TokenPotvrzeni(
                1_800_000_000,
                cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu.OVERIT_DATUM,
                EetEnvironment.PRODUKCE,
            ),
        )
        assertFalse(n.toString().contains("1800000000"), n.toString())
    }
}
