package cz.ok3nko.pokladna.core.zaloha

/** Řádek [MapaTriggeru]: trigger je pokryt pravidly validátoru, nebo vědomě vynechán s důvodem (třetí možnost není). */
internal sealed interface RadekMapy {
    class Pravidla(val pravidla: List<PravidloValidatoru>) : RadekMapy

    /** Hlídá změnu řádku, ne stav; v převzaté DB platí dál (docs/43 kap. 2.7). */
    class Vynechano(val duvod: String) : RadekMapy
}

/**
 * Tabulka triggerů aktuálního schématu (docs/43 kap. 2.7): každý z 89 triggerů má řádek. `MapaTriggeruTest` selže,
 * když ve schématu trigger bez řádku vznikne, nebo řádek odkazuje na neexistující trigger. Nový trigger
 * tak nelze přidat, aniž by se rozhodlo, jak ho validátor pokryje.
 */
internal object MapaTriggeru {
    private fun p(vararg pravidla: PravidloValidatoru): RadekMapy = RadekMapy.Pravidla(pravidla.toList())

    private fun v(duvod: String): RadekMapy = RadekMapy.Vynechano(duvod)

    private const val NEMENNOST = "nemennost a mazání: hlídá změnu řádku, v převzaté DB platí dál"
    private const val AUDIT = "audit přechodu: stav po přechodu pokrývají pravidla stavů, audit se neověřuje"
    private const val DETAIL_CERT =
        "tvar detailu audit certifikátu: nic nepovoluje (podpis, aktivní certifikát a platnost řeší jiná pravidla)"
    private const val DETAIL_SPOJENI =
        "tvar detailu ověření spojení: nic nepovoluje (informativní záznam)"

    /**
     * Pravidla mimo triggery, která se po obnově řeší jinde. `NEVEROHODNY_CAS` s `potvrzeno` (potvrzení času
     * obsluhou) se po obnově **neuznává**: potvrzení patřilo hodinám starého telefonu (Z3b).
     */
    val PO_OBNOVE: Map<String, String> = mapOf(
        "udalost NEVEROHODNY_CAS s potvrzeno" to "po obnově se neuznává (Z3b)",
    )

    /**
     * Vědomě neověřované vlastnosti (bez triggeru a pravidla): součty uzávěrky proti tržbám (tržby se ročně mažou,
     * docs/43 R2), rozlišení zaplaceno/odmítnuto u tržeb (záloha není podepsaná, R2) a oprava platby (v aplikaci není;
     * `trzba_platba_oprava` jen hlídá změnu řádku).
     */
    val NEOVERUJE_SE: List<String> = listOf("uzaverka_soucty", "zaplaceno_odmitnuto", "oprava_platby")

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
        "cislo_z_rady" to p(PravidloValidatoru.RADA_BEZ_MEZER, PravidloValidatoru.CISLO_ROK),
        "db_info_instalace_audit" to v("audit změny instalace: instalace se při obnově mění vždy"),
        "db_info_instalace_spotreba" to v("záznam spotřeby instalace: instalace se při obnově mění vždy"),
        "db_info_jediny" to p(PravidloValidatoru.DB_INFO),
        "db_info_nemazat" to v(NEMENNOST),
        "db_info_nemenne" to v(NEMENNOST),
        "export_dat_doplneni" to v("exporty: po obnově jsou všechny zastaralé"),
        "export_dat_id_nemenne" to v("exporty: po obnově jsou všechny zastaralé"),
        "export_dat_nemazat" to v("exporty: po obnově jsou všechny zastaralé"),
        "export_dat_nemenny" to v("exporty: po obnově jsou všechny zastaralé"),
        "export_dat_vznik" to p(PravidloValidatoru.EXPORT_MAXIMA),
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
        "qr_po_restartu" to p(PravidloValidatoru.QR_RESTART_VAZBA),
        "rada_identita_nemenna" to v(NEMENNOST),
        "rada_jen_plny" to p(PravidloValidatoru.DB_INFO),
        "rada_neklesa" to v(NEMENNOST),
        "rada_nemazat" to v(NEMENNOST),
        "rada_od_nuly" to p(PravidloValidatoru.RADA_BEZ_MEZER),
        "rada_po_jedne" to p(PravidloValidatoru.RADA_BEZ_MEZER),
        "rada_smazany_rok" to p(PravidloValidatoru.ROCNI_MAZANI),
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
        "trzba_potvrzeni" to p(
            PravidloValidatoru.TRZBA_POTVRZENA,
            PravidloValidatoru.TRZBA_PRIJATO,
            PravidloValidatoru.POK_SHODA,
        ),
        "trzba_potvrzeni_podpis" to p(PravidloValidatoru.TRZBA_POTVRZENA),
        "trzba_shoda_cisla" to p(PravidloValidatoru.TRZBA_SHODA),
        "trzba_storno" to p(
            PravidloValidatoru.STORNO_VAZBA,
            PravidloValidatoru.STORNO_SOUCET,
            PravidloValidatoru.STORNO_TVAR,
        ),
        "trzba_vazba_nemenna" to v(NEMENNOST),
        "trzba_vznik" to p(
            PravidloValidatoru.TRZBA_CISLO,
            PravidloValidatoru.PROSTREDI_TRZBA,
            PravidloValidatoru.DB_INFO,
            PravidloValidatoru.CISLO_BEZ_TRZBY,
            PravidloValidatoru.TRZBA_ID,
        ),
        "trzba_znovu_audit" to v("přechod ODMITNUTA na CEKA: výsledný stav pokrývají pravidla stavů tržby"),
        "udalost_append_only_d" to v(NEMENNOST),
        "udalost_append_only_u" to v(NEMENNOST),
        "udalost_certifikat_detail" to v(DETAIL_CERT),
        "udalost_certifikat_rez" to p(PravidloValidatoru.UDALOST_CERT_REZ),
        "udalost_overeni_spojeni" to v(DETAIL_SPOJENI),
        "udalost_rocni_mazani" to p(PravidloValidatoru.ROCNI_MAZANI),
        "udalost_typ_i" to p(PravidloValidatoru.UDALOST_TYP, PravidloValidatoru.NEVEROHODNY_CAS_ID),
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
