package cz.ok3nko.pokladna.ui.navigation

import android.os.Bundle
import android.os.Parcel
import cz.ok3nko.pokladna.onboarding.KrokOnboardingu
import kotlin.enums.enumEntries
import kotlin.test.Test
import kotlin.test.assertEquals

/** Uložený stav trasy na Androidu (obnova zásobníku po smrti procesu). */
class NavTypEnumuAndroidTest {
    private val typ = NavTypEnumu(enumEntries<KrokOnboardingu>(), KrokOnboardingu.ODPOVEDNOST)

    private fun Bundle.presParcel(): Bundle {
        val parcel = Parcel.obtain()
        return try {
            parcel.writeBundle(this)
            parcel.setDataPosition(0)
            checkNotNull(parcel.readBundle(KrokOnboardingu::class.java.classLoader))
        } finally {
            parcel.recycle()
        }
    }

    @Test
    fun hodnotaPrezijeUlozeniStavu() {
        for (krok in KrokOnboardingu.entries) {
            val stav = Bundle().also { typ.put(it, "krok", krok) }.presParcel()
            assertEquals(krok, typ.get(stav, "krok"))
        }
    }

    /** Verze do 0.3.0 ukládaly enum jako `Serializable`: obnova po aktualizaci aplikace hodnotu zachová. */
    @Test
    fun stavZeStarsiVerzeSePrecte() {
        val stav = Bundle().apply { putSerializable("krok", KrokOnboardingu.UDAJE) }.presParcel()
        assertEquals(KrokOnboardingu.UDAJE, typ.get(stav, "krok"))
    }

    @Test
    fun neznamaNeboChybejiciHodnotaDaVychozi() {
        val neznama = Bundle().apply { putString("krok", "NEEXISTUJE") }.presParcel()
        assertEquals(KrokOnboardingu.ODPOVEDNOST, typ.get(neznama, "krok"))
        assertEquals(KrokOnboardingu.ODPOVEDNOST, typ.get(Bundle(), "krok"))
    }
}
