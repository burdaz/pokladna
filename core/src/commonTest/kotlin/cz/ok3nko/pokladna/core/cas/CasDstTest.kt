package cz.ok3nko.pokladna.core.cas

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.format.EetFormat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** docs/29 kap. 6: přechod letního času a formát `dat_prij` (offset převádí parser, výpočet je v epoch s/ms). */
class CasDstTest {
    private fun s(text: String) = assertNotNull(EetFormat.parseDateTime(text), text)

    private fun mereni(datPrij: String, ted: Long): Mereni.Platne {
        val p = prijeti(datPrij = s(datPrij), tedOdeslani = ted, datOdesl = ted)
        return assertIs(VypocetCasu.zmer(p, EetEnvironment.PLAYGROUND))
    }

    private fun pasmo(m: Mereni.Platne) = VypocetCasu.pasmo(m.odchylkaMs, m.nejistotaMs, PasmoCasu.NEOVERENO)

    @Test
    fun jarniPrechod28Brezna2027() {
        // 01:59:59+01:00 → 03:00:00+02:00 je 1 s
        val m = mereni("2027-03-28T01:59:59+01:00", s("2027-03-28T03:00:00+02:00"))
        assertEquals(1_000, m.odchylkaMs)
        assertEquals(PasmoCasu.OK, pasmo(m))
    }

    @Test
    fun podzimniPrechod31Rijna2027() {
        val fs = "2027-10-31T02:30:00+02:00"
        // správné hodiny: stejný okamžik
        assertEquals(PasmoCasu.OK, pasmo(mereni(fs, s("2027-10-31T02:30:00+02:00"))))
        // 02:30:00+01:00 je o 3 600 s později: hodiny napřed o hodinu (ruční chyba pásma) → KRITICKE
        val napred = mereni(fs, s("2027-10-31T02:30:00+01:00"))
        assertEquals(3_600_000, napred.odchylkaMs)
        assertEquals(PasmoCasu.KRITICKE, pasmo(napred))
        // −3 600 s
        val pozadu = mereni("2027-10-31T02:30:00+01:00", s("2027-10-31T02:30:00+02:00"))
        assertEquals(-3_600_000, pozadu.odchylkaMs)
        assertEquals(PasmoCasu.KRITICKE, pasmo(pozadu))
    }

    @Test
    fun kotvaPresPrechodBezeZmeny() {
        val kotva = Kotva(s("2027-03-28T01:59:30+01:00") * 1000 + 500, 100_000, 1_000, 1, 1)
        // 60 s monotónního času později je na hodinách 03:00:30+02:00 (pokus o posun o hodinu by byl chyba)
        val o = assertNotNull(
            VypocetCasu.odhad(kotva, s("2027-03-28T03:00:30+02:00"), 160_000, zivy = true, maxTrzbaIdPriStartu = 0),
        )
        assertEquals(0, o.odchylkaMs)
    }

    @Test
    fun datPrijSeZlomkySeZahodiAOffsetSeJenPrevede() {
        assertEquals(s("2027-03-01T12:00:00Z"), s("2027-03-01T12:00:00.987654Z"))
        assertEquals(s("2027-03-01T12:00:00Z"), s("2027-03-01T13:00:00+01:00"))
        assertEquals(s("2027-03-01T12:00:00Z"), s("2027-03-01T07:00:00-05:00"))
        // neplatný: bez zóny a 24:00:00 – parser vrátí null, `NeplatnaOdpoved` (nic se neměří)
        assertNull(EetFormat.parseDateTime("2027-03-01T12:00:00"))
        assertNull(EetFormat.parseDateTime("2027-03-01T24:00:00Z"))
    }
}
