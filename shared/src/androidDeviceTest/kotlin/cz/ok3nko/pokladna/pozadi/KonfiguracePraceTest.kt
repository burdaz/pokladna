package cz.ok3nko.pokladna.pozadi

import android.database.sqlite.SQLiteFullException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Chyba vlastní DB WorkManageru po startu (plné úložiště) se jen zaloguje; bez handleru by shodila aplikaci. */
class KonfiguracePraceTest {
    @Test
    fun chybaStartuSeJenZaloguje() {
        val log = mutableListOf<String>()
        val handler = assertNotNull(konfiguracePrace(log::add) { null }.initializationExceptionHandler)
        val plno = SQLiteFullException("database or disk is full (code 13 SQLITE_FULL)")
        handler.accept(IllegalStateException("The file system on the device is in a bad state.", plno))
        assertEquals(listOf("workmanager.start: SQLiteFullException kod=13"), log)
    }

    @Test
    fun vychoziLogovaniNehazi() {
        val handler = assertNotNull(konfiguracePrace { null }.initializationExceptionHandler)
        handler.accept(IllegalStateException("x"))
    }
}
