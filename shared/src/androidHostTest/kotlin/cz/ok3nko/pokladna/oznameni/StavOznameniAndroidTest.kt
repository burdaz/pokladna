package cz.ok3nko.pokladna.oznameni

import android.app.NotificationManager.IMPORTANCE_DEFAULT
import android.app.NotificationManager.IMPORTANCE_NONE
import kotlin.test.Test
import kotlin.test.assertEquals

class StavOznameniAndroidTest {
    @Test
    fun mapovani() {
        // kanál vzniká až s první notifikací: `null` není „vypnuto“
        assertEquals(StavOznameni.ZAPNUTA, stavOznameni(opravneni = true, povolena = true, dulezitostKanalu = null))
        assertEquals(StavOznameni.ZAPNUTA, stavOznameni(true, true, IMPORTANCE_DEFAULT))
        assertEquals(StavOznameni.VYPNUTA_V_TELEFONU, stavOznameni(true, true, IMPORTANCE_NONE))
        // Android 12: oprávnění neexistuje (`true`), vypnout jde jen v telefonu
        assertEquals(StavOznameni.VYPNUTA_V_TELEFONU, stavOznameni(true, false, null))
        assertEquals(StavOznameni.CHYBI_OPRAVNENI, stavOznameni(false, false, null))
    }
}
