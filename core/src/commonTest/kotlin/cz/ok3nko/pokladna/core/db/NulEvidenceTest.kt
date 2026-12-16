package cz.ok3nko.pokladna.core.db

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * NUL a ne-ASCII v evidenci (oponent Z1 k PR A, docs/35): hodnoty se skládají v SQL (`char(0)`), ne přes bind
 * parametr – nativní driver by řetězec s NUL mohl zkrátit. Tvarová ASCII pole (`pok`, `uuid_zpravy`) odmítnou NUL
 * i ne-ASCII se stejnou délkou v bajtech; volné texty (`data_xml`, název položky) jen NUL.
 */
class NulEvidenceTest {

    private val chk = "CHECK constraint failed"
    private val neplatna = "polozka rezervace je neplatna"

    /** Názvy pro NUL na začátku, uprostřed a na konci (SQL výrazy). */
    private val nazvySNul = listOf("char(0) || 'Káva'", "'Ká' || char(0) || 'va'", "'Káva' || char(0)")

    private fun rezervacniPolozka(porad: String, poradi: Int, nazev: String) =
        "INSERT INTO rezervace_polozka (porad_cis, poradi, nazev, mnozstvi_tisicin, cena_jednotkova, cena_celkem) " +
            "VALUES ('$porad', $poradi, $nazev, 1000, 5000, 5000)"

    private fun polozka(trzbaId: Long, poradi: Int, nazev: String) =
        "INSERT INTO polozka (trzba_id, poradi, nazev, mnozstvi_tisicin, cena_jednotkova, cena_celkem) " +
            "VALUES ($trzbaId, $poradi, $nazev, 1000, 5000, 5000)"

    @Test
    fun rezervacePolozkaSNul() = sDb { t ->
        val porad = t.rezervace(polozek = 0)
        for ((i, n) in nazvySNul.withIndex()) {
            t.odmitneSql(neplatna, rezervacniPolozka(porad, i + 1, n), "rezervace_polozka")
        }
        t.sql(rezervacniPolozka(porad, 1, "'Káva'"))
        assertEquals(1L, t.pocet("rezervace_polozka"))
    }

    /**
     * Parita (docs/25 kap. 2.5, nález 9): položka rezervace projde právě tehdy, když by prošla polozka – jinak by T2a
     * selhala až po zaplacení.
     */
    @Test
    fun paritaRezervaceAPolozky() = sDb { t ->
        val nazvy = listOf(
            "''",
            "'${"n".repeat(100)}'",
            "'${"n".repeat(101)}'",
            "'${"á".repeat(100)}'",
            "'${"á".repeat(101)}'",
            "'Káva s mlékem – čaj'",
        ) + nazvySNul
        val porad = t.rezervace(polozek = 0)
        val tr = t.trzba()
        for ((i, n) in nazvy.withIndex()) {
            val rezervace = runCatching { t.sql(rezervacniPolozka(porad, i + 1, n)) }.isSuccess
            val vPolozce = runCatching { t.sql(polozka(tr, i + 1, n)) }.isSuccess
            assertEquals(vPolozce, rezervace, "parita pro název $n")
        }
        assertEquals(3L, t.pocet("polozka"))
    }

    /** trzba.data_xml: platná Data s NUL za koncem neprojdou (strop 2048 i shoda atributů by NUL přehlédly). */
    @Test
    fun dataXmlSNul() = sDb { t ->
        val r = t.trzbaRadek(t.cislo())
        t.odmitneSql(chk, t.insert("trzba", r + ("data_xml" to r.getValue("data_xml") + " || char(0) || 'x'")), "trzba")
        t.vloz("trzba", r)
        assertEquals(1L, t.pocet("trzba"))
    }

    /** trzba.pok: 39 znaků + NUL i 39 bajtů s ne-ASCII (stráže potvrzení vypnuté, jde o CHECK). */
    @Test
    fun pokTrzby() = sDb { t ->
        val tr = t.trzba()
        t.sql("DROP TRIGGER trzba_potvrzeni")
        t.sql("DROP TRIGGER trzba_potvrzeni_podpis")
        val platny = "0123abcd-4567-89ef-0123-456789abcdef-ff"
        for (pok in listOf("'$platny' || char(0) || 'x'", "'${platny.dropLast(2)}á'")) {
            t.odmitneSql(
                chk,
                "UPDATE trzba SET stav_eet = 'POTVRZENA', pok = $pok, dat_prij = ${t.cas} WHERE id = $tr",
                "trzba",
            )
        }
        t.sql("UPDATE trzba SET stav_eet = 'POTVRZENA', pok = '$platny', dat_prij = ${t.cas} WHERE id = $tr")
        assertEquals("POTVRZENA", t.d.dotazString("SELECT stav_eet FROM trzba WHERE id = $tr"))
    }

    /** pokus_odeslani.uuid_zpravy: 36 znaků + NUL i 36 bajtů s ne-ASCII. */
    @Test
    fun uuidPokusu() = sDb { t ->
        val tr = t.trzba()
        val platny = "0123abcd-4567-89ef-0123-456789abcdef"
        for (uuid in listOf("'$platny' || char(0) || 'x'", "'${platny.dropLast(2)}á'")) {
            t.odmitneSql(chk, t.insert("pokus_odeslani", t.pokusRadek(tr) + ("uuid_zpravy" to uuid)), "pokus_odeslani")
        }
        t.vloz("pokus_odeslani", t.pokusRadek(tr) + ("uuid_zpravy" to "'$platny'"))
        assertEquals(1L, t.pocet("pokus_odeslani"))
    }

    /** pokus_odeslani.pok: 39 znaků + NUL i 39 bajtů s ne-ASCII. */
    @Test
    fun pokPokusu() = sDb { t ->
        val p = t.pokus(t.trzba())
        val platny = t.pokProstredi(t.uuid(p))
        val prijato = "stav = 'PRIJATO', dat_prij = ${t.cas}, test = ${t.testProstredi}, podpis_overen = 1, " +
            "ukonceno = ${t.cas}"
        for (pok in listOf("'$platny' || char(0) || 'x'", "'${platny.dropLast(2)}á'")) {
            t.odmitneSql(chk, "UPDATE pokus_odeslani SET $prijato, pok = $pok WHERE id = $p", "pokus_odeslani")
        }
        t.sql("UPDATE pokus_odeslani SET $prijato, pok = '$platny' WHERE id = $p")
        assertEquals(platny, t.d.dotazString("SELECT pok FROM pokus_odeslani WHERE id = $p"))
    }
}
