package cz.ok3nko.pokladna.core.konfigurace

import cz.ok3nko.pokladna.core.OdpovediOnboardingu
import cz.ok3nko.pokladna.core.RucniVylouceni
import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.core.VarovaniUdaju
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.sCore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** `VarovaniUdaju.EIC_JINY_NEZ_CERTIFIKAT` v konfiguraci pokladny (docs/31 kap. 5.6, docs/25 kap. 17). */
class KonfiguraceEicTest {

    private val jiny = UdajePokladny("CZ00000019", 11, "MOBIL-AB23", 2000)
    private val stejny = UdajePokladny(SyntetickeCertifikaty.EIC, 11, "MOBIL-AB23", 2000)
    private val onb = OdpovediOnboardingu(false, RucniVylouceni())
    private val ostatni = VarovaniUdaju.entries.toSet() - VarovaniUdaju.EIC_JINY_NEZ_CERTIFIKAT

    /** Bez certifikátu se varování nehlásí; se stejným EIČ taky ne. */
    @Test
    fun bezCertifikatuAStejnyEic() = sCore { adresar ->
        val c = Otevirac(adresar).ok()
        val r = c.konfigurace.zalozPokladnu(null, jiny, 0, onb, ostatni)
        assertEquals(ZmenaZVysledek.Zmeneno(true), r)
        assertIs<ImportVysledek.Aktivovan>(
            c.spravaCertifikatu(
                FakeSpravaKlicu(),
            ).importuj(PG_A, setOf(cz.ok3nko.eet.certifikat.VarovaniCertifikatu.EIC_JINY_NEZ_POKLADNA)),
        )
        // úprava na EIČ certifikátu: bez varování
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.konfigurace.upravPokladnu(stejny, ostatni))
    }

    /** `zalozPokladnu` s aktivním certifikátem jiného EIČ: vždy varování, po potvrzení zapsáno. */
    @Test
    fun zalozeniSJinymEic() = sCore { adresar ->
        val c = Otevirac(adresar).ok()
        assertIs<ImportVysledek.Aktivovan>(c.spravaCertifikatu(FakeSpravaKlicu()).importuj(PG_A))
        val r =
            assertIs<ZmenaZVysledek.VyzadujePotvrzeniUdaju>(c.konfigurace.zalozPokladnu(null, jiny, 0, onb, ostatni))
        assertEquals(setOf(VarovaniUdaju.EIC_JINY_NEZ_CERTIFIKAT), r.varovani)
        assertEquals(
            ZmenaZVysledek.Zmeneno(true),
            c.konfigurace.zalozPokladnu(null, jiny, 0, onb, VarovaniUdaju.entries.toSet()),
        )
    }

    /**
     * docs/46 kap. 0: EIČ s chybným součtem (`SyntetickeCertifikaty.EIC` ho má) projde jen shodný s aktivním
     * certifikátem, bez certifikátu nebo s jiným certifikátem je chyba pole.
     */
    @Test
    fun chybnySoucetJenSCertifikatem() = sCore { adresar ->
        val c = Otevirac(adresar).ok()
        val nepl = ZmenaZVysledek.NeplatneUdaje(listOf("eicPopl"))
        assertEquals(nepl, c.konfigurace.zalozPokladnu(null, stejny, 0, onb, VarovaniUdaju.entries.toSet()))
        assertIs<ImportVysledek.Aktivovan>(c.spravaCertifikatu(FakeSpravaKlicu()).importuj(PG_A))
        val spatnyJiny = jiny.copy(eicPopl = "CZ00000018")
        assertEquals(nepl, c.konfigurace.zalozPokladnu(null, spatnyJiny, 0, onb, VarovaniUdaju.entries.toSet()))
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.konfigurace.zalozPokladnu(null, stejny, 0, onb, ostatni))
        assertEquals(nepl, c.konfigurace.upravPokladnu(spatnyJiny, VarovaniUdaju.entries.toSet()))
    }

    /** `upravPokladnu`: jen při změně EIČ na jiný než certifikát. */
    @Test
    fun upravaEic() = sCore { adresar ->
        val c = Otevirac(adresar).ok()
        assertIs<ImportVysledek.Aktivovan>(c.spravaCertifikatu(FakeSpravaKlicu()).importuj(PG_A))
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.konfigurace.zalozPokladnu(null, stejny, 0, onb, ostatni))
        // změna jiného pole bez změny EIČ: bez varování
        assertEquals(
            ZmenaZVysledek.Zmeneno(true),
            c.konfigurace.upravPokladnu(stejny.copy(idPokl = "MOBIL-CD67"), ostatni),
        )
        val r = assertIs<ZmenaZVysledek.VyzadujePotvrzeniUdaju>(c.konfigurace.upravPokladnu(jiny, ostatni))
        assertTrue(VarovaniUdaju.EIC_JINY_NEZ_CERTIFIKAT in r.varovani)
        assertFalse(VarovaniUdaju.EIC_NEODESLANE_TRZBY in r.varovani)
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.konfigurace.upravPokladnu(jiny, VarovaniUdaju.entries.toSet()))
    }
}
