package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import kotlin.test.Test
import kotlin.test.assertEquals

/** `prodejce`, `pokladna`, `nastaveni` (docs/16 kap. 4.3; S7, R8; PR 3b mezní doba). */
class KonfiguraceSchemaTest {

    private val chk = "CHECK constraint failed"
    private val z = "cislo zarizeni neodpovida prostredi"

    @Test
    fun checkProdejce() = sDb { t ->
        val r = t.prodejceRadek()
        for (prepis in listOf(
            "id" to "2", "ico" to "'1234567'", "ico" to "'1234567a'", "ico" to "'123456789'",
            "iban" to "'CZ12345678901'", "iban" to "'${"C".repeat(35)}'",
            "qr_zprava" to "'a*b'", "qr_zprava" to "'${"x".repeat(61)}'",
        )) t.odmitneSql(chk, t.insert("prodejce", r + prepis), "prodejce")
        t.vloz("prodejce", r + ("ico" to "'12345678'") + ("iban" to "'CZ6508000000192000145399'") + ("qr_zprava" to "'${"x".repeat(60)}'"))
        assertEquals(1L, t.pocet("prodejce"))
    }

    @Test
    fun checkPokladny() = sDb { t ->
        val r = t.pokladnaRadek()
        for (prepis in listOf(
            "id" to "2", "eic_popl" to "'SK00000019'", "eic_popl" to "'CZ1234567'", "eic_popl" to "'CZ12345678901'",
            "id_jednotky" to "0", "id_jednotky" to "1000000000", "id_pokl" to "''", "id_pokl" to "'${"p".repeat(21)}'",
            "mezni_doba_ms" to "1999", "mezni_doba_ms" to "20001",
        )) t.odmitneSql(chk, t.insert("pokladna", r + prepis), "pokladna")
        t.vloz("pokladna", r + ("mezni_doba_ms" to "20000"))
        assertEquals(20000L, t.d.dotazLong("SELECT mezni_doba_ms FROM pokladna"))
    }

    /** PR 3b: mezní doba 2000–20000 ms i přes upsert (větev DO UPDATE). */
    @Test
    fun mezniDobaHraniceUpsertem() = sDb { t ->
        t.pokladna(mezniDobaMs = 2000)
        t.pokladna(mezniDobaMs = 20000)
        assertEquals(20000L, t.d.dotazLong("SELECT mezni_doba_ms FROM pokladna"))
        t.odmitne(chk, "pokladna") { t.pokladna(mezniDobaMs = 1999) }
        t.odmitne(chk, "pokladna") { t.pokladna(mezniDobaMs = 20001) }
        t.pokladna(mezniDobaMs = 2000)
        assertEquals(2000L, t.d.dotazLong("SELECT mezni_doba_ms FROM pokladna"))
    }

    @Test
    fun zeroJenVPlaygroundu() = sDb { t ->
        t.odmitneSql(z, t.insert("pokladna", t.pokladnaRadek(1)), "pokladna")
        t.odmitne(z, "pokladna") { t.pokladna(z = 1) }
        t.pokladna(z = 0)
        t.odmitneSql(z, "UPDATE pokladna SET cislo_zarizeni = 1", "pokladna")
        t.odmitne(z, "pokladna") { t.pokladna(z = 2) }
        t.pokladna(z = 0) // upsert beze změny Z projde
        assertEquals(1L, t.pocet("pokladna"))
    }

    @Test
    fun produkceBezZeroAZDeset() = sDb(EetEnvironment.PRODUKCE) { t ->
        t.odmitneSql(z, t.insert("pokladna", t.pokladnaRadek(0)), "pokladna")
        t.odmitne(z, "pokladna") { t.pokladna(z = 0) }
        t.odmitneSql(chk, t.insert("pokladna", t.pokladnaRadek(10)), "pokladna")
        t.pokladna(z = 1)
        t.odmitneSql(z, "UPDATE pokladna SET cislo_zarizeni = 0", "pokladna")
        t.odmitne(z, "pokladna") { t.pokladna(z = 0) }
        t.pokladna(z = 9) // změna Z v produkci (dialog 6.6.1) projde
        assertEquals(9L, t.d.dotazLong("SELECT cislo_zarizeni FROM pokladna"))
    }

    /** S7: bez db_info je každé Z odmítnuto (fail-closed). */
    @Test
    fun bezDbInfoSelzeKazdeZ() = sDbBezDbInfo { t ->
        for (zz in 0..9) t.odmitneSql(z, t.insert("pokladna", t.pokladnaRadek(zz)), "pokladna")
    }

    @Test
    fun upsertKonfigurace() = sDb { t ->
        val q = t.db.konfiguraceQueries
        q.ulozitNastaveni("tema", "svetle")
        q.ulozitNastaveni("tema", "tmave")
        q.ulozitNastaveni("jazyk", "cs")
        assertEquals(listOf("jazyk|cs", "tema|tmave"), t.d.radky("SELECT klic, hodnota FROM nastaveni ORDER BY klic", 2))
        q.ulozitProdejce("A", null, "Adresa", null, null, null, null, null, 1)
        q.ulozitProdejce("B", "12345678", "Adresa 2", null, null, null, null, null, 2)
        assertEquals(listOf("1|B|12345678|2"), t.d.radky("SELECT id, jmeno, ico, zmeneno FROM prodejce", 4))
    }
}
