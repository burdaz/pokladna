package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * `prodejce`, `pokladna`, `nastaveni` (docs/16 kap. 4.3; S7, R8; PR 3b mezní doba). Testy CHECK a Z ↔ prostředí
 * přímým SQL ruší triggery auditu změny Z (`bezAudituZ`), které by je zakryly; audit ověřuje `SchemaPr5Test`.
 */
class KonfiguraceSchemaTest {

    private val chk = "CHECK constraint failed"
    private val z = "cislo zarizeni neodpovida prostredi"

    /** Limity prodejce (docs/34 kap. 3.2, docs/35 kap. 3.4a): délky, CZ IBAN (24 znaků, za CZ číslice), bez NUL. */
    @Test
    fun checkProdejce() = sDb { t ->
        val r = t.prodejceRadek()
        val nul = "'a' || char(0) || 'b'"
        for (prepis in listOf(
            "id" to "2",
            "ico" to "'1234567'",
            "ico" to "'1234567a'",
            "ico" to "'123456789'",
            "iban" to "'CZ12345678901'",
            "iban" to "'${"C".repeat(35)}'",
            "iban" to "'CZ650800000019200014539'",
            "iban" to "'CZ65080000001920001453990'",
            "iban" to "'cz6508000000192000145399'",
            "iban" to "'SK6508000000192000145399'",
            "iban" to "'CZ65080000001920001453 9'",
            "iban" to "'CZ650800000019200014539A'",
            "iban" to "'DE89370400440532013000'",
            "qr_zprava" to "'a*b'",
            "qr_zprava" to "'${"x".repeat(61)}'",
            "qr_zprava" to "''",
            "qr_zprava" to nul,
            "jmeno" to "''",
            "jmeno" to "'${"j".repeat(101)}'",
            "jmeno" to nul,
            "adresa" to "''",
            "adresa" to "'${"a".repeat(201)}'",
            "adresa" to nul,
            "provozovna" to "''",
            "provozovna" to "'${"p".repeat(101)}'",
            "provozovna" to nul,
            "text_paticka" to "''",
            "text_paticka" to "'${"t".repeat(201)}'",
            "text_paticka" to nul,
            "vychozi_popis" to "''",
            "vychozi_popis" to "'${"v".repeat(101)}'",
            "vychozi_popis" to nul,
        )) {
            t.odmitneSql(chk, t.insert("prodejce", r + prepis), "prodejce")
        }
        t.vloz(
            "prodejce",
            r + ("ico" to "'12345678'") + ("iban" to "'CZ6508000000192000145399'") +
                ("qr_zprava" to "'${"x".repeat(60)}'") + ("jmeno" to "'${"j".repeat(100)}'") +
                ("adresa" to "'${"á".repeat(200)}'") + ("provozovna" to "'${"p".repeat(100)}'") +
                ("text_paticka" to "'${"t".repeat(200)}'") + ("vychozi_popis" to "'${"v".repeat(100)}'"),
        )
        assertEquals(1L, t.pocet("prodejce"))
    }

    /**
     * docs/35 kap. 3.4a (P6): IBAN přesně 24 znaků, „CZ“ a 22 ASCII číslic – písmena kdekoli za CZ, ne-ASCII číslice,
     * bílé znaky ne; textová pole bez NUL i na konci (length() končí na NUL, hlídá instr nad BLOB); totéž v UPDATE
     * i v upsertu labelu ulozitProdejce.
     */
    @Test
    fun prodejceIbanANul() = sDb { t ->
        val r = t.prodejceRadek()
        val platny = "CZ6508000000192000145399"
        for (iban in listOf(
            "CZ12AB000000192000145399",
            "CZAB08000000192000145399",
            // plnošířkové číslice U+FF19 a arabsko-indická číslice U+0669
            "CZ65080000001920001453９９",
            "CZ650800000019200014539٩",
            "CZ6508000000192000145\n99",
            "CZ6508000000192000145\t99",
            " CZ650800000019200014539",
            "CZ-508000000192000145399",
            "CZ+508000000192000145399",
        )) {
            t.odmitneSql(chk, t.insert("prodejce", r + ("iban" to lit(iban))), "prodejce")
        }
        for (s in listOf("jmeno", "adresa", "provozovna", "text_paticka", "vychozi_popis", "qr_zprava")) {
            for (nul in listOf("'ab' || char(0)", "'ab' || char(0) || 'c'", "char(0) || 'ab'", "char(0)")) {
                t.odmitneSql(chk, t.insert("prodejce", r + (s to nul)), "prodejce")
            }
        }
        t.vloz("prodejce", r + ("iban" to lit(platny)))
        // UPDATE a upsert (DO UPDATE) drží stejné CHECKy
        t.odmitneSql(chk, "UPDATE prodejce SET iban = 'CZ12AB000000192000145399'", "prodejce")
        t.odmitneSql(chk, "UPDATE prodejce SET jmeno = 'x' || char(0)", "prodejce")
        val q = t.db.konfiguraceQueries
        t.odmitne(chk, "prodejce") {
            q.ulozitProdejce("A", null, "Adresa", null, null, null, "CZ12AB000000192000145399", null, 2)
        }
        // Vázaný parametr s NUL: JVM ho předá celý a CHECK ho odmítne; nativní driver iOS ho na NUL tiše ořízne
        // a uloží začátek (Android neověřeno). NUL se do DB nedostane; ořez na iOS musí zachytit API.
        val nul: List<Triple<String, String, () -> Unit>> = listOf(
            Triple("jmeno", "A", { q.ulozitProdejce("A\u0000B", null, "Adresa", null, null, null, null, null, 2) }),
            Triple("qr_zprava", "zpr", {
                q.ulozitProdejce("A", null, "Adresa", null, null, null, null, "zpr\u0000x", 2)
            }),
        )
        for ((sloupec, zacatek, zapis) in nul) {
            if (platforma.nazev == "iOS") {
                zapis()
                assertEquals(
                    listOf("$zacatek|${zacatek.length}"),
                    t.d.radky("SELECT $sloupec, length(CAST($sloupec AS BLOB)) FROM prodejce", 2),
                    "iOS: $sloupec oříznuté na NUL",
                )
            } else {
                t.odmitne(chk, "prodejce") { zapis() }
            }
        }
        q.ulozitProdejce("Ž".repeat(100), null, "Adresa", null, null, null, platny, "Děkujeme", 3)
        assertEquals(listOf("100|$platny|3"), t.d.radky("SELECT length(jmeno), iban, zmeneno FROM prodejce", 3))
    }

    @Test
    fun checkPokladny() = sDb { t ->
        t.bezAudituZ()
        val r = t.pokladnaRadek()
        for (prepis in listOf(
            "id" to "2", "eic_popl" to "'SK00000019'", "eic_popl" to "'CZ1234567'", "eic_popl" to "'CZ12345678901'",
            "id_jednotky" to "0", "id_jednotky" to "1000000000", "id_pokl" to "''", "id_pokl" to "'${"p".repeat(21)}'",
            "mezni_doba_ms" to "1999", "mezni_doba_ms" to "20001",
        )) {
            t.odmitneSql(chk, t.insert("pokladna", r + prepis), "pokladna")
        }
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
        t.bezAudituZ()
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
        t.bezAudituZ()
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
        assertEquals(
            listOf("jazyk|cs", "tema|tmave"),
            t.d.radky("SELECT klic, hodnota FROM nastaveni ORDER BY klic", 2),
        )
        q.ulozitProdejce("A", null, "Adresa", null, null, null, null, null, 1)
        q.ulozitProdejce("B", "12345678", "Adresa 2", null, null, null, null, null, 2)
        assertEquals(listOf("1|B|12345678|2"), t.d.radky("SELECT id, jmeno, ico, zmeneno FROM prodejce", 4))
    }

    /** R8, S7 (tester): každé Z 0–9 v obou prostředích pro INSERT, UPDATE i upsert. */
    @Test
    fun zVsechnyHodnoty() {
        for (p in EetEnvironment.entries) {
            sDb(p) { t ->
                t.bezAudituZ()
                val povolene = if (p == EetEnvironment.PLAYGROUND) setOf(0) else (1..9).toSet()
                for (zz in 0..9) {
                    if (zz !in povolene) {
                        t.odmitneSql(z, t.insert("pokladna", t.pokladnaRadek(zz)), "pokladna")
                        t.odmitne(z, "pokladna") { t.pokladna(z = zz) }
                    }
                }
                t.pokladna(z = povolene.first())
                for (zz in 0..9) {
                    if (zz in povolene) {
                        t.sql("UPDATE pokladna SET cislo_zarizeni = $zz")
                        t.pokladna(z = zz)
                    } else {
                        t.odmitneSql(z, "UPDATE pokladna SET cislo_zarizeni = $zz", "pokladna")
                        t.odmitne(z, "pokladna") { t.pokladna(z = zz) }
                    }
                }
                assertEquals(povolene.last().toLong(), t.d.dotazLong("SELECT cislo_zarizeni FROM pokladna"))
            }
        }
    }

    /** Konfigurace není evidence: REPLACE se nemaže stráží, ale Z ↔ prostředí platí i pro něj. */
    @Test
    fun replacePokladnyNeobejdeZ() = sDb { t ->
        t.bezAudituZ()
        t.pokladna()
        t.odmitneSql(z, t.insert("pokladna", t.pokladnaRadek(3), "INSERT OR REPLACE"), "pokladna")
        t.odmitneSql(z, "UPDATE OR REPLACE pokladna SET cislo_zarizeni = 3", "pokladna")
        t.sql(t.insert("pokladna", t.pokladnaRadek(0) + ("id_pokl" to "'pokl-2'"), "INSERT OR REPLACE"))
        assertEquals(listOf("0|pokl-2"), t.d.radky("SELECT cislo_zarizeni, id_pokl FROM pokladna", 2))
    }

    /** D5: jednořádkové tabulky (db_info, prodejce, pokladna) drží `CHECK (id = 1)` i proti `SET rowid=`/`_rowid_`/`oid`. */
    @Test
    fun idJednaIPresRowid() = sDb { t ->
        t.pokladna()
        t.vloz("prodejce", t.prodejceRadek())
        for (sl in listOf("id", "rowid", "_rowid_", "oid")) {
            for (tab in listOf("prodejce", "pokladna")) t.odmitneSql(chk, "UPDATE $tab SET $sl = 2", tab)
            t.odmitneNekterou(listOf(chk, "db_info je nemenne"), "UPDATE db_info SET $sl = 2", "db_info")
            t.odmitneNekterou(listOf(chk, "db_info je nemenne"), "UPDATE OR REPLACE db_info SET $sl = 2", "db_info")
        }
        assertEquals(
            listOf("1|1|1"),
            t.d.radky("SELECT (SELECT id FROM db_info), (SELECT id FROM prodejce), (SELECT id FROM pokladna)", 3),
        )
    }

    /** Kontrolor bod 7: EIČ = CZ + 8–10 číslic, id_pokl jen znaky string20 z XSD. */
    @Test
    fun formatEicAIdPokl() = sDb { t ->
        t.bezAudituZ()
        val r = t.pokladnaRadek()
        for (prepis in listOf(
            "eic_popl" to "'CZ0000001A'", "eic_popl" to "'CZ 0000019'", "eic_popl" to "'CZ00000019 '",
            "eic_popl" to "'cz00000019'",
            "id_pokl" to "'pokl+1'", "id_pokl" to "'pokladnaá'", "id_pokl" to "'a\"b'", "id_pokl" to "'a[1]'",
            "id_pokl" to "'a^b'", "id_pokl" to "'a\\b'", "id_pokl" to "'a&b'", "id_pokl" to "'a<b'",
        )) {
            t.odmitneSql(chk, t.insert("pokladna", r + prepis), "pokladna")
        }
        for (ok in listOf("CZ00000019", "CZ0000001900", "CZ699001182")) {
            t.vloz("pokladna", r + ("eic_popl" to "'$ok'"))
            t.sql("DELETE FROM pokladna")
        }
        t.vloz("pokladna", r + ("id_pokl" to "'Aa0.,:;/#-_ z'"))
        assertEquals(1L, t.pocet("pokladna"))
    }
}
