package cz.ok3nko.pokladna.core.db

import kotlin.test.Test

/**
 * Reprodukce (tester, PR A docs/35): CHECKy tvaru přes `length(x) = n` a `x NOT GLOB '*[^…]*'` pustí hodnotu
 * s platným začátkem a NUL za ním – `length()` i `GLOB` v SQLite končí na prvním NUL. Textová pole bez pevného tvaru
 * to hlídají přes `instr(CAST(x AS BLOB), zeroblob(1)) = 0` (Konfigurace.sq), sloupce s tvarem ne. Oprava (návrh):
 * `length(CAST(x AS BLOB)) = n` (u ASCII tvaru zároveň vyloučí ne-ASCII) nebo doplnit `instr(…, zeroblob(1)) = 0`.
 * Opraveno: tvarová ASCII pole `length(x) = length(CAST(x AS BLOB))` (resp. `= n` v obou), volné texty `instr`.
 */
class NulVCheckuTest {

    private val chk = "CHECK constraint failed"

    /** prodejce.iban (docs/35 kap. 3.4a, P6; nový v PR A): 24 znaků „CZ“ + číslice, pak NUL a cokoli. */
    @Test
    fun ibanSNulZaPlatnymZacatkem() = sDb { t ->
        val iban = "'CZ6508000000192000145399' || char(0) || 'x'"
        t.odmitneSql(chk, t.insert("prodejce", t.prodejceRadek() + ("iban" to iban)), "prodejce")
    }

    /** prodejce.ico (beze změny v PR A, tabulka změněna): 8 číslic, pak NUL. */
    @Test
    fun icoSNulZaPlatnymZacatkem() = sDb { t ->
        t.odmitneSql(
            chk,
            t.insert("prodejce", t.prodejceRadek() + ("ico" to "'12345678' || char(0) || 'x'")),
            "prodejce",
        )
    }

    /**
     * uzaverka.fronta_blokace (nový v PR A): kódy A–Z_, pak NUL a cokoli. Přes INSERT – UPDATE uzávěrky odmítne už
     * uzaverka_nemenna dřív, než se CHECK vyhodnotí; platná hodnota bez NUL projde.
     */
    @Test
    fun frontaBlokaceSNul() = sDb { t ->
        val radek = mapOf(
            "vytvoreno" to "${t.cas}", "trzba_po" to "0", "trzba_do" to "0", "pocet_prodeju" to "0",
            "pocet_storen" to "0", "prodej_hotove" to "0", "prodej_qr" to "0", "storno_hotove" to "0",
            "storno_prevod" to "0", "vratky_bez_vazby" to "0", "pocet_propadlych" to "0", "eet_potvrzeno" to "0",
            "eet_ceka" to "0", "eet_odmitnuto" to "0", "fronta_ceka" to "0", "fronta_odmitnuto" to "0",
            "fronta_po24h" to "0", "fronta_po48h" to "0", "verze" to "1",
        )
        t.odmitneSql(chk, t.insert("uzaverka", radek + ("fronta_blokace" to "'KOD' || char(0) || 'x'")), "uzaverka")
        t.vloz("uzaverka", radek + ("fronta_blokace" to "'KOD'"))
    }

    /** pokladna.eic_popl a id_pokl (beze změny v PR A): platný začátek, pak NUL. */
    @Test
    fun pokladnaSNul() = sDb { t ->
        t.bezAudituZ()
        for (prepis in listOf(
            "eic_popl" to "'CZ00000019' || char(0) || 'x'",
            "id_pokl" to "'pokl-1' || char(0) || 'x'",
        )) {
            t.odmitneSql(chk, t.insert("pokladna", t.pokladnaRadek() + prepis), "pokladna")
        }
    }

    /** polozka.nazev (beze změny v PR A, NUL dosud bez kontroly; API řídicí znaky odmítá). */
    @Test
    fun nazevPolozkySNul() = sDb { t ->
        val tr = t.trzba()
        val radek = mapOf(
            "trzba_id" to "$tr",
            "poradi" to "1",
            "nazev" to "'Káva' || char(0) || 'x'",
            "mnozstvi_tisicin" to "1000",
            "cena_jednotkova" to "5000",
            "cena_celkem" to "5000",
        )
        t.odmitneSql(chk, t.insert("polozka", radek), "polozka")
    }

    /** QR_PO_RESTARTU: platný tvar 'zaplaceno;porad=<P>' + NUL neprojde tvarem (qr_po_restartu). */
    @Test
    fun qrPoRestartuSNul() = sDb { t ->
        val porad = t.rezervace()
        t.odmitneSql(
            "qr po restartu: neplatny zaznam",
            "INSERT INTO udalost (cas, typ, detail) VALUES (${t.cas}, 'QR_PO_RESTARTU', " +
                "'zaplaceno;porad=$porad' || char(0) || 'x')",
            "udalost",
        )
        t.sql("INSERT INTO udalost (cas, typ, detail) VALUES (${t.cas}, 'QR_PO_RESTARTU', 'zaplaceno;porad=$porad')")
    }

    /** export_dat.otisk_sha256 (nový v PR A): 64 malých hex, pak NUL (doplnitOtisk projde, otisk ≠ souboru). */
    @Test
    fun otiskExportuSNul() = sDb { t ->
        t.vloz(
            "export_dat",
            mapOf(
                "rok" to "$STARSI",
                "verze_formatu" to "1",
                "trzba_max" to "0",
                "udalost_max" to "0",
                "pocet_trzeb" to "0",
                "pocet_cisel" to "0",
                "vytvoreno" to "${t.cas}",
            ),
        )
        t.odmitneSql(chk, "UPDATE export_dat SET otisk_sha256 = '${"ab".repeat(32)}' || char(0) || 'x'", "export_dat")
    }

    /** certifikat.otisk_sha256 (beze změny v PR A): týž vzor; certifikat_alias_presny (substr) ho také pustí. */
    @Test
    fun otiskCertifikatuSNul() = sDb { t ->
        val alias = "eet-pg-0123456789abcdef"
        val otisk = "'0123456789abcdef${"a".repeat(48)}' || char(0) || 'x'"
        t.odmitneSql(
            chk,
            t.insert("certifikat", t.certifikatRadek(alias) + ("otisk_sha256" to otisk)),
            "certifikat",
        )
    }
}
