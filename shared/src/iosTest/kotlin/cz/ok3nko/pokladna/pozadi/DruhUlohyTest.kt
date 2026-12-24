package cz.ok3nko.pokladna.pozadi

import cz.ok3nko.eet.odesilani.EetOdesilac
import cz.ok3nko.pokladna.core.fronta.REZERVA_DAVKY_MS
import cz.ok3nko.pokladna.core.model.Spoustec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** `DruhUlohy` a `RegistraceUloh` (docs/52 kap. 4.2–4.4, D2, Q9 A). */
class DruhUlohyTest {
    /**
     * D2: rozpočet musí pojmout jednu výměnu při nejdelší mezní době (`MAX_TIMEOUT_MS + REZERVA_DAVKY_MS`; rezerva je
     * veřejná konstanta `core`, se kterou počítá dávka – `StavFrontyTest.rezervaDavkyJeVerejnaKonstanta`).
     */
    @Test
    fun limitObnovyPojmeNejdelsiVymenu() {
        val minimum = (EetOdesilac.MAX_TIMEOUT_MS + REZERVA_DAVKY_MS).milliseconds
        assertEquals(minimum, MIN_ROZPOCET_VYMENY)
        assertTrue(DruhUlohy.OBNOVA.limit >= minimum, "25 s ≥ ${minimum.inWholeSeconds} s")
        assertTrue(DruhUlohy.ZPRACOVANI.limit >= minimum)
    }

    @Test
    fun druhyMajiSpoustecALimitPodleNavrhu() {
        assertEquals(Spoustec.PLAN, DruhUlohy.OBNOVA.spoustec)
        assertEquals(25.seconds, DruhUlohy.OBNOVA.limit)
        assertEquals(Spoustec.SIT, DruhUlohy.ZPRACOVANI.spoustec, "ruší backoff jako eet-sit na Androidu")
        assertEquals(3.minutes, DruhUlohy.ZPRACOVANI.limit)
        assertEquals("cz.ok3nko.pokladna.doslani", DruhUlohy.OBNOVA.id)
        assertEquals("cz.ok3nko.pokladna.doslani-sit", DruhUlohy.ZPRACOVANI.id)
        assertEquals(DruhUlohy.ZPRACOVANI, DruhUlohy.zId("cz.ok3nko.pokladna.doslani-sit"))
        assertNull(DruhUlohy.zId("cz.ok3nko.pokladna.jine"))
    }

    private class FakeRegistrator(var ok: Boolean = true) : RegistratorUloh {
        val registrovano = mutableListOf<DruhUlohy>()
        val obsluhy = mutableMapOf<DruhUlohy, (DokonceniUlohy) -> Unit>()

        override fun registruj(druh: DruhUlohy, obsluha: (DokonceniUlohy) -> Unit): Boolean {
            registrovano += druh
            obsluhy[druh] = obsluha
            return ok
        }
    }

    @Test
    fun registraceProbehneJednouProObaIdentifikatory() {
        val r = FakeRegistrator()
        val spustene = mutableListOf<DruhUlohy>()
        val reg = RegistraceUloh(r, { druh, _ -> spustene += druh }, null)
        reg.zaregistruj()
        reg.zaregistruj()
        // druhá registrace téhož id by aplikaci ukončila
        assertEquals(DruhUlohy.entries.toList(), r.registrovano.toList())
        // obsluha dostane správný druh
        r.obsluhy.getValue(DruhUlohy.ZPRACOVANI)(DokonceniUlohy { })
        assertEquals(listOf(DruhUlohy.ZPRACOVANI), spustene)
    }

    @Test
    fun odmitnutaRegistraceNehazi() {
        val reg = RegistraceUloh(FakeRegistrator(ok = false), { _, _ -> }, null)
        reg.zaregistruj()
    }

    @Test
    fun kazdyDruhMaUnikatniId() {
        assertEquals(DruhUlohy.entries.size, DruhUlohy.entries.map { it.id }.toSet().size)
        assertFalse(DruhUlohy.entries.any { it.id.isBlank() })
    }
}
