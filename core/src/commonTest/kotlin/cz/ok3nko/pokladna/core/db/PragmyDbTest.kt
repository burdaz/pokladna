package cz.ok3nko.pokladna.core.db

import kotlin.test.Test
import kotlin.test.assertEquals

/** 13: porovnání pragmat (čistá funkce, O10). */
class PragmyDbTest {
    private val ok = mapOf("foreign_keys" to "1", "journal_mode" to "wal", "synchronous" to "2", "recursive_triggers" to "1")

    @Test
    fun shoda() = assertEquals(emptyList(), PragmyDb.porovnej(PragmyDb.OCEKAVANE, ok))

    @Test
    fun velikostPismenJournalMode() =
        assertEquals(emptyList(), PragmyDb.porovnej(PragmyDb.OCEKAVANE, ok + ("journal_mode" to "WAL")))

    @Test
    fun jinyRezimZurnalu() = assertEquals(
        listOf(NeshodaPragmy("journal_mode", "wal", "delete")),
        PragmyDb.porovnej(PragmyDb.OCEKAVANE, ok + ("journal_mode" to "delete")),
    )

    @Test
    fun nullJeNeshoda() = assertEquals(
        listOf(NeshodaPragmy("synchronous", "2", null)),
        PragmyDb.porovnej(PragmyDb.OCEKAVANE, ok + ("synchronous" to null)),
    )

    @Test
    fun chybejiciKlicJeNeshoda() = assertEquals(
        listOf(NeshodaPragmy("recursive_triggers", "1", null)),
        PragmyDb.porovnej(PragmyDb.OCEKAVANE, ok - "recursive_triggers"),
    )

    @Test
    fun viceNeshodVPoradiOcekavanych() = assertEquals(
        listOf("foreign_keys", "synchronous"),
        PragmyDb.porovnej(PragmyDb.OCEKAVANE, ok + ("synchronous" to "1") + ("foreign_keys" to "0")).map { it.pragma },
    )

    @Test
    fun zpravaVyjimkyObsahujeJenPragmyAHodnoty() {
        val e = NeshodaPragmatException(listOf(NeshodaPragmy("synchronous", "2", "1")))
        assertEquals("Neshoda pragmat DB: synchronous očekáváno 2, skutečně 1", e.message)
    }
}
