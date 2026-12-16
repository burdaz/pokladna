package cz.ok3nko.pokladna.core.export

import cz.ok3nko.pokladna.core.db.sCore
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Golden soubor CSV verze 1 (docs/35 kap. 12): malý roční export pevné fixtury ([goldenRok]) musí být bajt po bajtu
 * stejný na JVM, Androidu i iOS. Kopie souboru pro `tools/export-verify/verify_export.py` je v
 * `tools/export-verify/golden-v1.csv` (shodu hlídá `ExportGoldenSouborJvmTest`). Změna formátu = nová verze.
 */
class ExportGoldenTest {
    @Test
    fun rocniExportOdpovidaGoldenSouboruVerze1() = sCore { adresar ->
        val bajty = vytvorGolden(adresar)
        assertEquals(GOLDEN_V1.encodeToByteArray().toList(), bajty.toList(), bajty.decodeToString())
    }
}

/** Obsah golden souboru: BOM, řádky odděleny CRLF, soubor končí CRLF. */
internal val GOLDEN_V1: String = "﻿" + """
typ_radku;porad_cis;rok;z;poradi;stav_cisla;ucel;pridelen;uzavren;duvod_propadnuti;qr_po_restartu;zaevidovano_jako;qr_puvodni_porad;rezervace_qr_kc;rezervace_celkem_kc;typ_trzby;dat_trzby;celk_trzba_kc;hotove_kc;prevod_kc;eic_popl;id_jednotky;id_pokl;stav_eet;pok;dat_prij;prijeti_po_s;odchylka_casu_s;pocet_pokusu;prvni_pokus_odesl;prvni_pokus_vysledek;prvni_pokus_blokovan;prijato_uuid;prijato_dat_odesl;prijato_transaction_id;posledni_vysledek;varovani_fs;puvodni_porad_cis;duvod_bez_vazby;polozky;cas_udalosti;z_puvodni;konec_stare_rady;prvni_nove_rady;duvod_udalosti;neuplne;info
"EXPORT";;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;"format=pokladna-export;verze=1;export=1;prostredi=PLAYGROUND;rok=2026;stav=uplny;vytvoreno=2027-01-15T09:00:00+01:00;trzba_max=3;udalost_max=9;neutralizace=apostrof"
"PRECHOD_Z";;2026;0;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;2026-05-28T22:25:00+02:00;;;"2600000001";"ZMENA_POKLADNY";0;
"CISLO";"2600000001";2026;0;1;"POUZITO";"HOTOVE";2026-05-28T22:26:40+02:00;2026-05-28T22:26:40+02:00;;0;;;;;"PRODEJ";2026-05-28T22:26:40+02:00;123,45;123,45;0,00;"CZ00000019";1;"pokl-1";"POTVRZENA";"22222222-2222-4222-8222-222222222222-ff";2027-01-15T09:00:02+01:00;20000002;;2;2027-01-15T09:00:00+01:00;"DOCASNA_CHYBA:-1";0;"22222222-2222-4222-8222-222222222222";2027-01-15T09:00:00+01:00;;"PRIJATO";"1";;;"'=Párek \| ""hot-dog"" 2 × 40,00 = 80,00 | Káva 1,5 × 28,90 = 43,45";;;;;;;
"POTVRZENI_CASU";;2026;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;2026-05-28T22:28:20+02:00;;;;"OVERIT_DATUM";;"duvod=OVERIT_DATUM;platnost=do_mereni"
"CISLO";"2600000002";2026;0;2;"PROPADLO";"QR";2026-05-28T22:43:20+02:00;2026-05-28T22:43:21+02:00;"ZRUSENO";0;;;;;;;;;;;;;;;;;;;;;0;;;;;;;;;;;;;;;
"KONCE_RAD";;2026;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;2026-05-28T22:43:30+02:00;;;;;0;"rady=2600000001,2600000002"
"CISLO";"2600000003";2026;0;3;"POUZITO";"HOTOVE";2026-05-28T23:00:00+02:00;2026-05-28T23:00:00+02:00;;0;;;;;"PRODEJ";2026-05-28T23:00:00+02:00;50,00;50,00;0,00;"CZ00000019";1;"pokl-1";"POTVRZENA";"33333333-3333-4333-8333-333333333333-ff";2027-01-15T09:00:02+01:00;19998002;;1;2027-01-15T09:00:00+01:00;"PRIJATO";0;"33333333-3333-4333-8333-333333333333";2027-01-15T09:00:00+01:00;;"PRIJATO";;;;"";;;;;;;
"CISLO";"2600000004";2026;0;4;"PROPADLO";"QR";2027-01-15T09:00:00+01:00;2027-01-15T09:00:00+01:00;"NEDOKONCENO";1;"2600000005";;100,00;100,00;;;;;;;;;;;;;;;;;0;;;;;;;;;;;;;;;
"CISLO";"2600000005";2026;0;5;"POUZITO";"QR";2027-01-15T09:00:00+01:00;2027-01-15T09:00:00+01:00;;0;;"2600000004";100,00;100,00;"PRODEJ";2027-01-15T09:00:00+01:00;100,00;0,00;100,00;"CZ00000019";1;"pokl-1";"POTVRZENA";"44444444-4444-4444-8444-444444444444-ff";2027-01-15T09:00:02+01:00;2;;1;2027-01-15T09:00:00+01:00;"PRIJATO";0;"44444444-4444-4444-8444-444444444444";2027-01-15T09:00:00+01:00;;"PRIJATO";;;;"";;;;;;;
""".trimStart('\n').replace("\n", "\r\n")
