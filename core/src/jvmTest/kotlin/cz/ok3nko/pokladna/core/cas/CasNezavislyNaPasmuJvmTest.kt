package cz.ok3nko.pokladna.core.cas

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.format.EetFormat
import java.util.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/**
 * docs/29 kap. 6: měření a pásma nezávisí na časovém pásmu zařízení. Mění výchozí pásmo JVM, proto jen v `try/finally`
 * a jen sériově (třída nesdílí stav s jinými testy; paralelní spouštění tříd Gradle v jednom JVM nepoužívá).
 */
class CasNezavislyNaPasmuJvmTest {
    @Test
    fun vysledekJeStejnyVTriPasmech() {
        val puvodni = TimeZone.getDefault()
        val vysledky = mutableListOf<Pair<Long, PasmoCasu>>()
        try {
            for (zona in listOf("UTC", "Europe/Prague", "Pacific/Kiritimati")) {
                TimeZone.setDefault(TimeZone.getTimeZone(zona))
                val ted = EetFormat.parseDateTime("2027-03-28T03:00:00+02:00")!!
                val fs = EetFormat.parseDateTime("2027-03-28T01:59:59+01:00")!!
                val p = prijeti(datPrij = fs, tedOdeslani = ted, datOdesl = ted)
                val m = assertIs<Mereni.Platne>(VypocetCasu.zmer(p, EetEnvironment.PLAYGROUND))
                vysledky += m.odchylkaMs to VypocetCasu.pasmo(m.odchylkaMs, m.nejistotaMs, PasmoCasu.NEOVERENO)
            }
        } finally {
            TimeZone.setDefault(puvodni)
        }
        assertEquals(1, vysledky.toSet().size, "$vysledky")
        assertEquals(1_000L to PasmoCasu.OK, vysledky.first())
    }
}
