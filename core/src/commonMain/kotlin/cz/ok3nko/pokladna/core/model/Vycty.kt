package cz.ok3nko.pokladna.core.model

/**
 * Výčet uložený v DB jako `TEXT` s CHECK `IN (…)` (docs/16 kap. 4.2). [kod] je hodnota v DB,
 * výslovně, ne `name`: přejmenování konstanty nesmí potichu změnit data. Shodu množiny kódů
 * s CHECK v `sqlite_master` hlídá `VycetCheckTest`.
 */
interface KodDb {
    val kod: String
}

/** `trzba.stav_eet` (docs/16 kap. 5.1). */
enum class StavEet(override val kod: String) : KodDb {
    CEKA("CEKA"),
    POTVRZENA("POTVRZENA"),
    ODMITNUTA("ODMITNUTA"),
}

/** `trzba.typ`. */
enum class TypTrzby(override val kod: String) : KodDb {
    PRODEJ("PRODEJ"),
    STORNO("STORNO"),
}

/** `cislo_dokladu.ucel`. */
enum class UcelCisla(override val kod: String) : KodDb {
    HOTOVE("HOTOVE"),
    QR("QR"),
    STORNO("STORNO"),
}

/** `cislo_dokladu.stav`. */
enum class StavCisla(override val kod: String) : KodDb {
    REZERVOVANO("REZERVOVANO"),
    POUZITO("POUZITO"),
    PROPADLO("PROPADLO"),
}

/** `cislo_dokladu.duvod_propadnuti`. */
enum class DuvodPropadnuti(override val kod: String) : KodDb {
    ZRUSENO("ZRUSENO"),
    NEDOKONCENO("NEDOKONCENO"),
    OBNOVA_ZALOHY("OBNOVA_ZALOHY"),
}

/** `pokus_odeslani.spoustec` (docs/16 kap. 5.8); zatím jen hodnoty, logiku přidá PR 6. */
enum class Spoustec(override val kod: String) : KodDb {
    PRODEJ("PRODEJ"),
    SIT("SIT"),
    START("START"),
    POPREDI("POPREDI"),
    RUCNE("RUCNE"),
    PLAN("PLAN"),
    POZADI("POZADI"),
    UZAVERKA("UZAVERKA"),
}

/** `pokus_odeslani.stav` (docs/16 kap. 5.1). */
enum class StavPokusu(override val kod: String) : KodDb {
    PROBIHA("PROBIHA"),
    PRIJATO("PRIJATO"),
    DOCASNA_CHYBA("DOCASNA_CHYBA"),
    NEDORUCENO("NEDORUCENO"),
    NEPLATNA_ODPOVED("NEPLATNA_ODPOVED"),
    ODMITNUTO("ODMITNUTO"),
    PRERUSENO("PRERUSENO"),
    LOKALNI_CHYBA("LOKALNI_CHYBA"),
}

/**
 * `pokus_odeslani.duvod` (docs/16 kap. 5.2). `STRUKTURA`, `DAT_PRIJ_NEPLATNY` z PR 3a,
 * `SESTAVENI` (blokace `SYSTEMOVA`) a `ZASTARALA` (bez blokace) z PR 3b (docs/20).
 */
enum class DuvodPokusu(override val kod: String) : KodDb {
    KLIC_DOCASNE_NEDOSTUPNY("KLIC_DOCASNE_NEDOSTUPNY"),
    KLIC_CHYBI("KLIC_CHYBI"),
    PODPIS("PODPIS"),
    VELIKOST("VELIKOST"),
    SESTAVENI("SESTAVENI"),
    ZASTARALA("ZASTARALA"),
    POK_NEPLATNY("POK_NEPLATNY"),
    UUID_NESOUHLASI("UUID_NESOUHLASI"),
    TEST_PRIZNAK("TEST_PRIZNAK"),
    OVERENI_V_OSTREM("OVERENI_V_OSTREM"),
    DAT_PRIJ_NEPLATNY("DAT_PRIJ_NEPLATNY"),
    STRUKTURA("STRUKTURA"),
    FAULT_SERVER("FAULT_SERVER"),
    FAULT_CLIENT("FAULT_CLIENT"),
    TIMEOUT("TIMEOUT"),
    SIT("SIT"),
    HTTP("HTTP"),
    REDIRECT("REDIRECT"),
    NENI_XML("NENI_XML"),
    TELO_PRILIS_VELKE("TELO_PRILIS_VELKE"),
}

/** `udalost.typ` (audit). */
enum class TypUdalosti(override val kod: String) : KodDb {
    ZMENA_POKLADNY("ZMENA_POKLADNY"),
    ZMENA_PRODEJCE("ZMENA_PRODEJCE"),
    CERTIFIKAT_IMPORT("CERTIFIKAT_IMPORT"),
    CERTIFIKAT_AKTIVACE("CERTIFIKAT_AKTIVACE"),
    OBNOVA_ZALOHY("OBNOVA_ZALOHY"),
    KLON_INSTALACE("KLON_INSTALACE"),
    RESTART_RADY("RESTART_RADY"),
    ROZHODNUTI_ZARIZENI("ROZHODNUTI_ZARIZENI"),
    TREZOR_NEDOSTUPNY("TREZOR_NEDOSTUPNY"),
    TREZOR_ZNACKA_OBNOVENA("TREZOR_ZNACKA_OBNOVENA"),
    CISLO_PROPADLO("CISLO_PROPADLO"),
    OPRAVA_PLATBY("OPRAVA_PLATBY"),
    PRERUSENY_POKUS("PRERUSENY_POKUS"),
    BLOKACE("BLOKACE"),
    ZASAH_BLOKACE("ZASAH_BLOKACE"),
    ZASAH_ODMITNUTA("ZASAH_ODMITNUTA"),
    PRVNI_POKUS_BLOKOVAN("PRVNI_POKUS_BLOKOVAN"),
    NEPLATNA_ODPOVED("NEPLATNA_ODPOVED"),
    ZAPIS_POK_SELHAL("ZAPIS_POK_SELHAL"),
    ODCHYLKA_CASU("ODCHYLKA_CASU"),
    NEVEROHODNY_CAS("NEVEROHODNY_CAS"),
    MIGRACE("MIGRACE"),

    /** [Q1 A]: příznak poškození, `integrity_check` prošel (docs/22 kap. 6.3). */
    POSKOZENI_NEPOTVRZENO("POSKOZENI_NEPOTVRZENO"),

    /**
     * QR zaplacená před restartem řady (docs/25 kap. 0.9; rozhodnutí autora 14. 12. 2026, Q3–Q5 A): stisk Zaplaceno
     * s `RestartRady`, vazba na nové číslo, nebo odmítnutí. Hlídá trigger `qr_po_restartu`.
     */
    QR_PO_RESTARTU("QR_PO_RESTARTU"),
}
