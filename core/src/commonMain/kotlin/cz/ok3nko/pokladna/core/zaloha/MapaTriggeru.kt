package cz.ok3nko.pokladna.core.zaloha

/** Řádek [MapaTriggeru]: trigger je pokryt pravidly validátoru, vědomě vynechán, nebo tabulka návrhu nestačí. */
internal sealed interface RadekMapy {
    class Pravidla(val pravidla: List<PravidloValidatoru>) : RadekMapy

    /** Hlídá změnu řádku, ne stav; v převzaté DB platí dál (docs/43 kap. 2.7). */
    class Vynechano(val duvod: String) : RadekMapy

    /** Tabulka v návrhu pro trigger nestačí nebo je nejasná; **nepokryto**, uvedeno ve zprávě k PR (kontrolor-eet). */
    class Nejasne(val duvod: String) : RadekMapy
}

/**
 * Tabulka triggerů schématu v1 (docs/43 kap. 2.7): každý z 87 triggerů má řádek. `MapaTriggeruTest` selže, když ve
 * schématu (čerstvá DB i `1.db`) trigger bez řádku vznikne, nebo řádek odkazuje na neexistující trigger. Nový trigger
 * tak nelze přidat, aniž by se rozhodlo, jak ho validátor pokryje.
 */
internal object MapaTriggeru {
    private fun p(vararg pravidla: PravidloValidatoru): RadekMapy = RadekMapy.Pravidla(pravidla.toList())

    private fun v(duvod: String): RadekMapy = RadekMapy.Vynechano(duvod)

    private fun n(duvod: String): RadekMapy = RadekMapy.Nejasne(duvod)

    private const val NEMENNOST = "nemennost a mazání: hlídá změnu řádku, v převzaté DB platí dál"
    private const val AUDIT = "audit přechodu: stav po přechodu pokrývají pravidla stavů, audit se neověřuje"
    private const val DETAIL = "tvar detailu události: tabulka návrhu neurčuje, které záznamy něco povolují"

    val RADKY: Map<String, RadekMapy> = mapOf(
        "certifikat_aktivace_audit" to v(AUDIT),
        "certifikat_alias_presny" to p(PravidloValidatoru.CERTIFIKAT_ALIAS, PravidloValidatoru.CERTIFIKAT_DER),
        "certifikat_id_nemenne" to v(NEMENNOST),
        "certifikat_nemazat" to v(NEMENNOST),
        "certifikat_nemenny" to v(NEMENNOST),
        "certifikat_prostredi" to p(PravidloValidatoru.CERTIFIKAT_ALIAS),
        "certifikat_vznik_neaktivni" to p(PravidloValidatoru.CERTIFIKAT_AKTIVNI),
        "cislo_identita_nemenna" to v(NEMENNOST),
        "cislo_jen_plny" to p(PravidloValidatoru.DB_INFO),
        "cislo_konecny_stav" to v(NEMENNOST),
        "cislo_nemazat" to v(NEMENNOST),
        "cislo_propadnuti_i" to p(PravidloValidatoru.CISLO_PROPADNUTI),
        "cislo_propadnuti_u" to p(PravidloValidatoru.CISLO_PROPADNUTI),
        "cislo_z_rady" to p(PravidloValidatoru.RADA_BEZ_MEZER),
        "db_info_instalace_audit" to v("audit změny instalace: instalace se při obnově mění vždy"),
        "db_info_instalace_spotreba" to v("záznam spotřeby instalace: instalace se při obnově mění vždy"),
        "db_info_jediny" to p(PravidloValidatoru.DB_INFO),
        "db_info_nemazat" to v(NEMENNOST),
        "db_info_nemenne" to v(NEMENNOST),
        "export_dat_doplneni" to v("exporty: po obnově jsou všechny zastaralé"),
        "export_dat_id_nemenne" to v("exporty: po obnově jsou všechny zastaralé"),
        "export_dat_nemazat" to v("exporty: po obnově jsou všechny zastaralé"),
        "export_dat_nemenny" to v("exporty: po obnově jsou všechny zastaralé"),
        "export_dat_vznik" to v("exporty: po obnově jsou všechny zastaralé"),
        "pokladna_z_audit" to v("audit změny Z: Z se při obnově mění vždy"),
        "pokladna_z_audit_insert" to v("audit změny Z: Z se při obnově mění vždy"),
        "pokladna_z_insert" to p(PravidloValidatoru.Z_RADY, PravidloValidatoru.POKLADNA_JEDNA),
        "pokladna_z_update" to p(PravidloValidatoru.Z_RADY, PravidloValidatoru.POKLADNA_JEDNA),
        "pokus_hlavicka_nemenna" to v(NEMENNOST),
        "pokus_id_nemenne" to v(NEMENNOST),
        "pokus_konecny" to v(NEMENNOST),
        "pokus_nemazat" to v(NEMENNOST),
        "pokus_spoustec_i" to p(PravidloValidatoru.POKUS_SPOUSTEC),
        "pokus_spoustec_u" to p(PravidloValidatoru.POKUS_SPOUSTEC),
        "pokus_vysledek_i" to p(PravidloValidatoru.POKUS_VYSLEDEK),
        "pokus_vysledek_u" to p(PravidloValidatoru.POKUS_VYSLEDEK),
        "pokus_vznik" to p(PravidloValidatoru.POKUS_PRVNI, PravidloValidatoru.POKUS_CERTIFIKAT),
        "polozka_id_nemenne" to v(NEMENNOST),
        "polozka_nemazat" to v(NEMENNOST),
        "polozka_nemenna" to v(NEMENNOST),
        "predvolba_id_nemenne" to v(NEMENNOST),
        "predvolba_nemazat" to v(NEMENNOST),
        "qr_po_restartu" to n(DETAIL),
        "rada_identita_nemenna" to v(NEMENNOST),
        "rada_jen_plny" to p(PravidloValidatoru.DB_INFO),
        "rada_neklesa" to v(NEMENNOST),
        "rada_nemazat" to v(NEMENNOST),
        "rada_od_nuly" to p(PravidloValidatoru.RADA_BEZ_MEZER),
        "rada_po_jedne" to p(PravidloValidatoru.RADA_BEZ_MEZER),
        "rada_z_prostredi" to p(PravidloValidatoru.Z_RADY),
        "rezervace_polozka_kontrola" to p(PravidloValidatoru.REZERVACE_POLOZKY),
        "rezervace_polozka_nemazat" to v(NEMENNOST),
        "rezervace_polozka_nemenna" to v(NEMENNOST),
        "rezervace_polozka_vznik" to p(PravidloValidatoru.REZERVACE_POLOZKY),
        "rezervace_qr_nemazat" to v(NEMENNOST),
        "rezervace_qr_nemenna" to v(NEMENNOST),
        "rezervace_qr_vznik" to p(PravidloValidatoru.REZERVACE_QR),
        "trzba_data_nemenna" to v(NEMENNOST),
        "trzba_id_nemenne" to v(NEMENNOST),
        "trzba_nemazat" to v(NEMENNOST),
        "trzba_odmitnuti" to p(PravidloValidatoru.TRZBA_ODMITNUTA),
        "trzba_platba_oprava" to v(NEMENNOST),
        "trzba_potvrzena_konecna" to v(NEMENNOST),
        "trzba_potvrzeni" to p(PravidloValidatoru.TRZBA_POTVRZENA),
        "trzba_potvrzeni_podpis" to p(PravidloValidatoru.TRZBA_POTVRZENA),
        "trzba_shoda_cisla" to p(PravidloValidatoru.TRZBA_SHODA),
        "trzba_storno" to p(PravidloValidatoru.STORNO_VAZBA, PravidloValidatoru.STORNO_SOUCET),
        "trzba_vazba_nemenna" to v(NEMENNOST),
        "trzba_vznik" to p(
            PravidloValidatoru.TRZBA_CISLO,
            PravidloValidatoru.PROSTREDI_TRZBA,
            PravidloValidatoru.DB_INFO,
        ),
        "trzba_znovu_audit" to v("přechod ODMITNUTA na CEKA: výsledný stav pokrývají pravidla stavů tržby"),
        "udalost_append_only_d" to v(NEMENNOST),
        "udalost_append_only_u" to v(NEMENNOST),
        "udalost_certifikat_detail" to n(DETAIL),
        "udalost_certifikat_rez" to n(DETAIL),
        "udalost_overeni_spojeni" to n(DETAIL),
        "udalost_typ_i" to p(PravidloValidatoru.UDALOST_TYP),
        "udalost_typ_u" to p(PravidloValidatoru.UDALOST_TYP),
        "uzaverka_navaznost" to p(PravidloValidatoru.UZAVERKA_NAVAZNOST),
        "uzaverka_nemazat" to v(NEMENNOST),
        "uzaverka_nemenna" to v(NEMENNOST),
        "varovani_nemazat" to v(NEMENNOST),
        "varovani_nemenne" to v(NEMENNOST),
        "vydana_uctenka_nemazat" to v(NEMENNOST),
        "vydana_uctenka_nemenna" to v(NEMENNOST),
        "vydana_uctenka_popis_povinny" to p(PravidloValidatoru.VYDANA_POPIS),
        "vydana_uctenka_popis_prvni" to p(PravidloValidatoru.VYDANA_POPIS),
        "vydana_uctenka_poradi" to p(PravidloValidatoru.VYDANA_PORADI),
    )
}
