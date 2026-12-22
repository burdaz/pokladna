package cz.ok3nko.pokladna.core.model

/**
 * Výčet uložený v DB jako `TEXT` s CHECK `IN (…)` (docs/16 kap. 4.2), nebo – u často měněných výčtů (O11 [F2],
 * docs/28 kap. 3.3) – s vyměnitelným triggerem `NOT IN (…)` pro INSERT i UPDATE. [kod] je hodnota v DB,
 * výslovně, ne `name`: přejmenování konstanty nesmí potichu změnit data. Shodu množiny kódů
 * s CHECK / triggery v `sqlite_master` hlídá `VycetCheckTest`.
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

/** `pokus_odeslani.spoustec` (docs/16 kap. 5.8; trigger `pokus_spoustec_*`); zatím jen hodnoty, logiku přidá PR 6. */
enum class Spoustec(override val kod: String) : KodDb {
    PRODEJ("PRODEJ"),
    SIT("SIT"),
    START("START"),
    POPREDI("POPREDI"),
    RUCNE("RUCNE"),
    PLAN("PLAN"),
    POZADI("POZADI"),
    UZAVERKA("UZAVERKA"),

    /** Po aktivaci certifikátu (D2 [F3], docs/28 kap. 3.2). */
    CERTIFIKAT("CERTIFIKAT"),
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
 * `pokus_odeslani.duvod` (docs/16 kap. 5.2; trigger `pokus_vysledek_*`). `STRUKTURA`, `DAT_PRIJ_NEPLATNY` z PR 3a,
 * `SESTAVENI` (blokace `SYSTEMOVA`) a `ZASTARALA` (bez blokace) z PR 3b (docs/20), `PRED_ODESLANIM`
 * a `PODPIS_NEOVEREN` ze schémového PR (docs/28 kap. 3.2).
 */
enum class DuvodPokusu(override val kod: String) : KodDb {
    KLIC_DOCASNE_NEDOSTUPNY("KLIC_DOCASNE_NEDOSTUPNY"),
    KLIC_CHYBI("KLIC_CHYBI"),
    PODPIS("PODPIS"),
    VELIKOST("VELIKOST"),
    SESTAVENI("SESTAVENI"),
    ZASTARALA("ZASTARALA"),

    /** `LOKALNI_CHYBA`: pokus zrušený před odesláním (O9 [F1]); další pokus má `prvni_zaslani = true` (R24). */
    PRED_ODESLANIM("PRED_ODESLANIM"),
    POK_NEPLATNY("POK_NEPLATNY"),
    UUID_NESOUHLASI("UUID_NESOUHLASI"),
    TEST_PRIZNAK("TEST_PRIZNAK"),
    OVERENI_V_OSTREM("OVERENI_V_OSTREM"),
    DAT_PRIJ_NEPLATNY("DAT_PRIJ_NEPLATNY"),
    STRUKTURA("STRUKTURA"),

    /** `NEPLATNA_ODPOVED`: `Prijato` bez ověřeného podpisu FS v PRODUKCI (docs/26 D11, bz 1; do fáze 5 nenastane). */
    PODPIS_NEOVEREN("PODPIS_NEOVEREN"),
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

    /**
     * Výsledek ověřovací zprávy (O12 B, docs/16 kap. 13): DB `JEN_OVERENI` i test spojení v onboardingu. Detail jen
     * `vysledek=<V>;kod=<k>;cert=<id>[;uuid=<uuid>]` – hlídá trigger `udalost_overeni_spojeni`.
     */
    OVERENI_SPOJENI("OVERENI_SPOJENI"),

    /**
     * Audit ročního mazání roku Y (docs/48 kap. 3.2): `rok=<Y>;trzba_max=<n>` opravňuje mazat a převést storna
     * z pozdějších let na „bez vazby“ (N11, `trzba_vazba_nemenna`), hned za ním je `hotovo;rok=<Y>;…`. Oba tvary
     * i podmínky hlídá trigger `udalost_rocni_mazani`, zapisuje jen balík `mazani`.
     */
    ROCNI_MAZANI("ROCNI_MAZANI"),

    /**
     * Audit po nápravě neshody otisku schématu (docs/32 kap. 5.3 a 5.6; rozhodnutí autora 16. 12. 2026, varianta A):
     * otisk při otevření sedí a existuje záznam neshody. Detail `rozdilu=<n>;zjisteno=<epoch s>` (jen ASCII čísla
     * ze záznamu neshody), při neplatném záznamu `null`. Nepočítá se do opakovaného poškození
     * (`POSKOZENI_NEPOTVRZENO`).
     */
    NESHODA_SCHEMATU("NESHODA_SCHEMATU"),
}

/** `trzba.duvod_bez_vazby` – storno bez vazby na prodej v této DB (O10, docs/16 kap. 13; trigger `trzba_storno`). */
enum class DuvodBezVazby(override val kod: String) : KodDb {
    /** Prodej evidovaný na jiném zařízení. */
    JINE_ZARIZENI("JINE_ZARIZENI"),

    /** Prodej v této DB není (smazaný rok – N11, nebo jiná DB). */
    PRODEJ_NEDOSTUPNY("PRODEJ_NEDOSTUPNY"),
}

/**
 * Kód typu auditu QR po restartu řady pro čtení ze zálohy: název typu má mimo audit jediné místo tady (kontrola SQL
 * Z17 zakazuje literál jinde; zda ho někdo napíše jinak, ale CI nehlídá).
 */
internal val KOD_TYPU_QR_RESTART: String = TypUdalosti.QR_PO_RESTARTU.kod
