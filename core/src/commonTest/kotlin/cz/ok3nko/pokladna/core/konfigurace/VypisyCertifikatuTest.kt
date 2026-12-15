package cz.ok3nko.pokladna.core.konfigurace

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.StaticConfig
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.certifikat.AliasKlice
import cz.ok3nko.eet.certifikat.VarovaniCertifikatu
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.sCore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Výpisy importu certifikátu (docs/31 kap. 4.5, 5.5, 8.3 `VypisyCertifikatuTest`) a import v režimu `JEN_OVERENI`
 * (kap. 5.2 „`JEN_OVERENI` i zavřená B-2 import povolí“; tester).
 */
class VypisyCertifikatuTest {

    private class Zachyt : LogWriter() {
        val zaznamy = mutableListOf<String>()
        override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) {
            zaznamy += "$severity $tag $message ${throwable?.stackTraceToString() ?: ""}"
        }
    }

    private val leafA = udaje(SyntetickeCertifikaty.LEAF_PG_BEZ_OID)
    private val aliasA = AliasKlice.pro(EetEnvironment.PLAYGROUND, leafA.otiskSha256)

    /** Audit jen `klic=hodnota;…` (ASCII, ≤ 200); logy ani výsledky bez EIČ, aliasu, subjektu, otisku a `message`. */
    @Test
    fun logyAAuditBezCitlivychHodnot() = sCore { adresar ->
        val zachyt = Zachyt()
        val o = Otevirac(adresar, logger = Logger(StaticConfig(Severity.Verbose, listOf(zachyt))))
        val c = o.ok()
        val t = c.t()
        val prosly = t.aliasProstredi()
        t.vlozCertifikat(t.certifikatRadek(prosly) + ("platny_do" to "1750000000"))
        val tajne = "TAJNE ${SyntetickeCertifikaty.EIC} $aliasA"
        val k = FakeSpravaKlicu()
        val s = assertIs<SpravaCertifikatuImpl>(c.spravaCertifikatu(k))
        c.poAktivaciCertifikatu = PoAktivaciCertifikatu { error(tajne) }
        val vysledky = mutableListOf<ImportVysledek>()
        s.hakVTransakci = { error(tajne) }
        vysledky += s.importuj(PG_A)
        s.hakVTransakci = null
        vysledky += s.importuj(PG_A)
        vysledky += s.importuj(PG_A)
        t.trzba()
        vysledky += s.importuj(PG_B)
        vysledky += s.importuj(PG_B, setOf(VarovaniCertifikatu.EIC_FRONTA_JINY))
        o.hodiny.cas = leafA.platnyDo
        vysledky += s.importuj(PG_A)
        assertIs<ImportVysledek.Chyba>(vysledky[0])
        assertIs<ImportVysledek.Aktivovan>(vysledky[1])
        assertIs<ImportVysledek.VyzadujePotvrzeni>(vysledky[3])
        assertIs<ImportVysledek.Odmitnut>(vysledky.last())

        val citlive = listOf(
            "TAJNE",
            SyntetickeCertifikaty.EIC,
            aliasA,
            prosly,
            "SYNTETICKY",
            leafA.otiskSha256,
            leafA.subjekt.zobrazeni(),
        )
        val logy = zachyt.zaznamy.joinToString("\n")
        assertTrue(logy.contains("IllegalStateException"), logy)
        assertTrue(logy.contains("Certifikát aktivován"), logy)
        for (x in citlive) assertFalse(x in logy, "log obsahuje „$x“:\n$logy")
        val vypisy = vysledky.joinToString("\n")
        for (x in citlive) assertFalse(x in vypisy, "výsledek obsahuje „$x“: $vypisy")
        val detail = Regex("^[A-Za-z0-9_,;=-]{1,200}$")
        for (a in c.auditCertifikatu()) {
            val d = a.substringAfter('|')
            assertTrue(detail.matches(d), a)
            for (x in citlive) assertFalse(x in d, a)
        }
    }

    /** Režim `JEN_OVERENI` (playground jen ověřovací zprávy, R22): import i aktivace projdou. */
    @Test
    fun importVRezimuJenOvereni() = sCore { adresar ->
        val c = Otevirac(adresar).ok(rezim = RezimDb.JEN_OVERENI)
        val k = FakeSpravaKlicu()
        val r = assertIs<ImportVysledek.Aktivovan>(c.spravaCertifikatu(k).importuj(PG_A))
        assertEquals(ZmenaCertifikatu.NOVY, r.zmena)
        assertEquals(r.id, c.aktivniId())
        assertEquals(setOf(aliasA), k.klice.keys)
    }
}
