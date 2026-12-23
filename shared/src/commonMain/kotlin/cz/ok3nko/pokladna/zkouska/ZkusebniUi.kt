package cz.ok3nko.pokladna.zkouska

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.chip_idle
import cz.ok3nko.pokladna.resources.closure_confirm_note
import cz.ok3nko.pokladna.resources.closure_confirm_text_first
import cz.ok3nko.pokladna.resources.closure_detail_current
import cz.ok3nko.pokladna.resources.closure_detail_title
import cz.ok3nko.pokladna.resources.closure_eet_title
import cz.ok3nko.pokladna.resources.closure_eet_title_today
import cz.ok3nko.pokladna.resources.closure_eet_waiting
import cz.ok3nko.pokladna.resources.closure_footer
import cz.ok3nko.pokladna.resources.closure_list_eet_waiting
import cz.ok3nko.pokladna.resources.closure_list_title
import cz.ok3nko.pokladna.resources.closure_loading
import cz.ok3nko.pokladna.resources.closure_since_start
import cz.ok3nko.pokladna.resources.closure_title
import cz.ok3nko.pokladna.resources.confirm_eet_queued
import cz.ok3nko.pokladna.resources.confirm_sold
import cz.ok3nko.pokladna.resources.confirm_storno_title
import cz.ok3nko.pokladna.resources.confirm_vratka_title
import cz.ok3nko.pokladna.resources.detail_eet_waiting
import cz.ok3nko.pokladna.resources.eet_counts
import cz.ok3nko.pokladna.resources.evidence_generic
import cz.ok3nko.pokladna.resources.evidence_title
import cz.ok3nko.pokladna.resources.export_block_unconfirmed
import cz.ok3nko.pokladna.resources.export_dialog_closures
import cz.ok3nko.pokladna.resources.export_dialog_personal
import cz.ok3nko.pokladna.resources.export_playground_banner
import cz.ok3nko.pokladna.resources.export_state_running
import cz.ok3nko.pokladna.resources.export_title
import cz.ok3nko.pokladna.resources.history_eet_pending
import cz.ok3nko.pokladna.resources.history_title
import cz.ok3nko.pokladna.resources.komb_advice
import cz.ok3nko.pokladna.resources.komb_cancel_only_note
import cz.ok3nko.pokladna.resources.komb_cancel_text
import cz.ok3nko.pokladna.resources.komb_cancel_text_card
import cz.ok3nko.pokladna.resources.komb_card_text
import cz.ok3nko.pokladna.resources.komb_leave
import cz.ok3nko.pokladna.resources.komb_lost_decline_text
import cz.ok3nko.pokladna.resources.komb_lost_question
import cz.ok3nko.pokladna.resources.komb_lost_text
import cz.ok3nko.pokladna.resources.komb_paid_title
import cz.ok3nko.pokladna.resources.komb_qr_below
import cz.ok3nko.pokladna.resources.komb_reminder
import cz.ok3nko.pokladna.resources.komb_reminder_settled
import cz.ok3nko.pokladna.resources.komb_res_restart
import cz.ok3nko.pokladna.resources.komb_res_title
import cz.ok3nko.pokladna.resources.komb_sell_note
import cz.ok3nko.pokladna.resources.menu_export
import cz.ok3nko.pokladna.resources.printer_busy_other
import cz.ok3nko.pokladna.resources.printer_err_conflict
import cz.ok3nko.pokladna.resources.printer_err_limit
import cz.ok3nko.pokladna.resources.printer_err_too_long
import cz.ok3nko.pokladna.resources.printer_err_write_issue
import cz.ok3nko.pokladna.resources.qr_account
import cz.ok3nko.pokladna.resources.qr_cancel_confirm_text
import cz.ok3nko.pokladna.resources.qr_card_cancel_confirm_text
import cz.ok3nko.pokladna.resources.qr_card_text
import cz.ok3nko.pokladna.resources.qr_code_description
import cz.ok3nko.pokladna.resources.qr_lost_warning_title
import cz.ok3nko.pokladna.resources.qr_paid_confirm_text
import cz.ok3nko.pokladna.resources.qr_res_already_done
import cz.ok3nko.pokladna.resources.qr_res_late
import cz.ok3nko.pokladna.resources.qr_test_banner
import cz.ok3nko.pokladna.resources.receipt_action_open
import cz.ok3nko.pokladna.resources.receipt_eet_pending
import cz.ok3nko.pokladna.resources.receipt_number
import cz.ok3nko.pokladna.resources.receipt_paid_cash
import cz.ok3nko.pokladna.resources.receipt_paid_transfer
import cz.ok3nko.pokladna.resources.receipt_pdf_title_test
import cz.ok3nko.pokladna.resources.receipt_refund_to_document
import cz.ok3nko.pokladna.resources.receipt_refunded_cash
import cz.ok3nko.pokladna.resources.receipt_refunded_transfer
import cz.ok3nko.pokladna.resources.receipt_screen_description_help
import cz.ok3nko.pokladna.resources.receipt_screen_description_show
import cz.ok3nko.pokladna.resources.receipt_screen_emergency
import cz.ok3nko.pokladna.resources.receipt_screen_error_issue
import cz.ok3nko.pokladna.resources.receipt_screen_error_limit
import cz.ok3nko.pokladna.resources.receipt_screen_error_load
import cz.ok3nko.pokladna.resources.receipt_screen_error_too_long
import cz.ok3nko.pokladna.resources.receipt_screen_loading
import cz.ok3nko.pokladna.resources.receipt_screen_print_busy
import cz.ok3nko.pokladna.resources.receipt_screen_print_unconfirmed
import cz.ok3nko.pokladna.resources.receipt_screen_title
import cz.ok3nko.pokladna.resources.receipt_storno_of
import cz.ok3nko.pokladna.resources.receipt_test_environment
import cz.ok3nko.pokladna.resources.sale_cash
import cz.ok3nko.pokladna.resources.sale_qr
import cz.ok3nko.pokladna.resources.sale_saved_text
import cz.ok3nko.pokladna.resources.sale_saved_title
import cz.ok3nko.pokladna.resources.time_qr_note
import cz.ok3nko.pokladna.resources.zk_chip
import cz.ok3nko.pokladna.resources.zk_closure_confirm_note
import cz.ok3nko.pokladna.resources.zk_closure_confirm_text_first
import cz.ok3nko.pokladna.resources.zk_closure_detail_current
import cz.ok3nko.pokladna.resources.zk_closure_detail_title
import cz.ok3nko.pokladna.resources.zk_closure_eet_row
import cz.ok3nko.pokladna.resources.zk_closure_eet_title
import cz.ok3nko.pokladna.resources.zk_closure_eet_title_today
import cz.ok3nko.pokladna.resources.zk_closure_footer
import cz.ok3nko.pokladna.resources.zk_closure_list_eet
import cz.ok3nko.pokladna.resources.zk_closure_list_title
import cz.ok3nko.pokladna.resources.zk_closure_loading
import cz.ok3nko.pokladna.resources.zk_closure_since_start
import cz.ok3nko.pokladna.resources.zk_closure_title
import cz.ok3nko.pokladna.resources.zk_confirm_eet
import cz.ok3nko.pokladna.resources.zk_confirm_sold
import cz.ok3nko.pokladna.resources.zk_confirm_storno
import cz.ok3nko.pokladna.resources.zk_confirm_vratka
import cz.ok3nko.pokladna.resources.zk_eet_explain
import cz.ok3nko.pokladna.resources.zk_export_banner
import cz.ok3nko.pokladna.resources.zk_export_closures
import cz.ok3nko.pokladna.resources.zk_export_incomplete_only
import cz.ok3nko.pokladna.resources.zk_export_personal
import cz.ok3nko.pokladna.resources.zk_export_title
import cz.ok3nko.pokladna.resources.zk_export_unconfirmed
import cz.ok3nko.pokladna.resources.zk_history_eet
import cz.ok3nko.pokladna.resources.zk_history_title
import cz.ok3nko.pokladna.resources.zk_komb_advice
import cz.ok3nko.pokladna.resources.zk_komb_cancel_only_note
import cz.ok3nko.pokladna.resources.zk_komb_cancel_text
import cz.ok3nko.pokladna.resources.zk_komb_card_text
import cz.ok3nko.pokladna.resources.zk_komb_leave
import cz.ok3nko.pokladna.resources.zk_komb_lost_decline_text
import cz.ok3nko.pokladna.resources.zk_komb_lost_question
import cz.ok3nko.pokladna.resources.zk_komb_lost_text
import cz.ok3nko.pokladna.resources.zk_komb_paid_title
import cz.ok3nko.pokladna.resources.zk_komb_qr_below
import cz.ok3nko.pokladna.resources.zk_komb_reminder
import cz.ok3nko.pokladna.resources.zk_komb_reminder_settled
import cz.ok3nko.pokladna.resources.zk_komb_res_restart
import cz.ok3nko.pokladna.resources.zk_komb_res_title
import cz.ok3nko.pokladna.resources.zk_komb_sell_note
import cz.ok3nko.pokladna.resources.zk_printer_busy_other
import cz.ok3nko.pokladna.resources.zk_printer_err_conflict
import cz.ok3nko.pokladna.resources.zk_printer_err_limit
import cz.ok3nko.pokladna.resources.zk_printer_err_too_long
import cz.ok3nko.pokladna.resources.zk_printer_err_write_issue
import cz.ok3nko.pokladna.resources.zk_qr_account
import cz.ok3nko.pokladna.resources.zk_qr_already_done
import cz.ok3nko.pokladna.resources.zk_qr_banner
import cz.ok3nko.pokladna.resources.zk_qr_cancel_confirm_text
import cz.ok3nko.pokladna.resources.zk_qr_card_text
import cz.ok3nko.pokladna.resources.zk_qr_code_description
import cz.ok3nko.pokladna.resources.zk_qr_paid_confirm_text
import cz.ok3nko.pokladna.resources.zk_qr_res_late
import cz.ok3nko.pokladna.resources.zk_qr_save_title
import cz.ok3nko.pokladna.resources.zk_receipt_banner
import cz.ok3nko.pokladna.resources.zk_receipt_eet
import cz.ok3nko.pokladna.resources.zk_receipt_number
import cz.ok3nko.pokladna.resources.zk_receipt_paid_cash
import cz.ok3nko.pokladna.resources.zk_receipt_paid_transfer
import cz.ok3nko.pokladna.resources.zk_receipt_refund_to
import cz.ok3nko.pokladna.resources.zk_receipt_refunded_cash
import cz.ok3nko.pokladna.resources.zk_receipt_refunded_transfer
import cz.ok3nko.pokladna.resources.zk_receipt_screen_description_help
import cz.ok3nko.pokladna.resources.zk_receipt_screen_description_show
import cz.ok3nko.pokladna.resources.zk_receipt_screen_emergency
import cz.ok3nko.pokladna.resources.zk_receipt_screen_error_issue
import cz.ok3nko.pokladna.resources.zk_receipt_screen_error_limit
import cz.ok3nko.pokladna.resources.zk_receipt_screen_error_load
import cz.ok3nko.pokladna.resources.zk_receipt_screen_error_too_long
import cz.ok3nko.pokladna.resources.zk_receipt_screen_loading
import cz.ok3nko.pokladna.resources.zk_receipt_screen_print_busy
import cz.ok3nko.pokladna.resources.zk_receipt_screen_print_unconfirmed
import cz.ok3nko.pokladna.resources.zk_receipt_storno_of
import cz.ok3nko.pokladna.resources.zk_receipt_title
import cz.ok3nko.pokladna.resources.zk_sale_cash
import cz.ok3nko.pokladna.resources.zk_sale_qr
import cz.ok3nko.pokladna.resources.zk_sale_saved_text
import cz.ok3nko.pokladna.resources.zk_sale_saved_title
import cz.ok3nko.pokladna.resources.zk_start_chyba
import cz.ok3nko.pokladna.resources.zk_start_nadpis
import cz.ok3nko.pokladna.resources.zk_time_qr_note
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Běží aplikace ve zkušebním režimu (docs/45)? Nastavuje se jednou v kořeni `PokladnaApp` ze `SestaveniInfo`;
 * ostrý provoz a vývoj mají `false`, takže se jejich texty ani vzhled nemění. Vždy jen volba textu nebo skrytí
 * prvku, žádná doménová logika.
 */
val LocalZkusebni = staticCompositionLocalOf { false }

/**
 * Místa z docs/45 kap. 3.3 a 3.4, kde se ve zkoušce ukazuje jiný text než v ostrém provozu a ve vývoji. Dvojice
 * stejných zástupných znaků (`%1$s`, `%1$d`) – Composable volá jen [text]. Test hlídá, že každé místo má vlastní
 * zkušební klíč `zk_*` a původní klíč zůstává beze změny.
 */
internal enum class MistoZkousky(val puvodni: StringResource, val zkusebni: StringResource) {
    /** Chip fronty v liště a ve Stavu EET (kap. 3.3: „Zkouška – neodesílá se“). */
    CHIP_FRONTY(Res.string.chip_idle, Res.string.zk_chip),

    /** Hlavní akce Prodeje (kap. 3.4). */
    PRODEJ_HOTOVE(Res.string.sale_cash, Res.string.zk_sale_cash),
    PRODEJ_QR(Res.string.sale_qr, Res.string.zk_sale_qr),

    /** Karta „Tržba uložena“ po obnoveném prodeji (kap. 3.3: obnovený prodej). */
    PRODEJ_ULOZENO_NADPIS(Res.string.sale_saved_title, Res.string.zk_sale_saved_title),
    PRODEJ_ULOZENO(Res.string.sale_saved_text, Res.string.zk_sale_saved_text),

    /** Potvrzení: nadpis „Prodáno“ a řádek EET (kap. 3.3, 3.4). */
    POTVRZENI_NADPIS(Res.string.confirm_sold, Res.string.zk_confirm_sold),
    POTVRZENI_EET(Res.string.confirm_eet_queued, Res.string.zk_confirm_eet),

    /** Detail: karta EET, stejná věta jako Potvrzení. */
    DETAIL_EET(Res.string.detail_eet_waiting, Res.string.zk_confirm_eet),

    /** Historie: nadpis a chip stavu EET v řádku. */
    HISTORIE_NADPIS(Res.string.history_title, Res.string.zk_history_title),
    HISTORIE_CHIP_EET(Res.string.history_eet_pending, Res.string.zk_history_eet),

    /** QR: potvrzení „Zaplaceno“, opakované „Zaplaceno“, pozdní evidence, pruh nad kódem, řádek účtu. */
    QR_ZAPLACENO(Res.string.qr_paid_confirm_text, Res.string.zk_qr_paid_confirm_text),
    QR_UZ_VYRIZENO(Res.string.qr_res_already_done, Res.string.zk_qr_already_done),
    QR_POZDE(Res.string.qr_res_late, Res.string.zk_qr_res_late),
    QR_PRUH(Res.string.qr_test_banner, Res.string.zk_qr_banner),
    QR_UCET(Res.string.qr_account, Res.string.zk_qr_account),
    QR_KARTA(Res.string.qr_card_text, Res.string.zk_qr_card_text),
    QR_ZRUSIT(Res.string.qr_cancel_confirm_text, Res.string.zk_qr_cancel_confirm_text),
    QR_KARTA_ZRUSIT(Res.string.qr_card_cancel_confirm_text, Res.string.zk_qr_cancel_confirm_text),
    QR_ULOZIT(Res.string.qr_lost_warning_title, Res.string.zk_qr_save_title),
    QR_POPIS_KODU(Res.string.qr_code_description, Res.string.zk_qr_code_description),

    /** Kombinovaná platba (docs/50): texty o penězích (strings_kombinovana.xml). */
    KOMB_POD_CASTKOU(Res.string.komb_qr_below, Res.string.zk_komb_qr_below),
    KOMB_ZAPLACENO_NADPIS(Res.string.komb_paid_title, Res.string.zk_komb_paid_title),
    KOMB_RADA(Res.string.komb_advice, Res.string.zk_komb_advice),
    KOMB_ODCHOD(Res.string.komb_leave, Res.string.zk_komb_leave),
    KOMB_ZRUSENI(Res.string.komb_cancel_text, Res.string.zk_komb_cancel_text),
    KOMB_ZRUSENI_KARTA(Res.string.komb_cancel_text_card, Res.string.zk_komb_cancel_text),
    KOMB_JEN_ZRUSIT(Res.string.komb_cancel_only_note, Res.string.zk_komb_cancel_only_note),
    KOMB_PRODAT(Res.string.komb_sell_note, Res.string.zk_komb_sell_note),
    KOMB_NEULOZENO_NADPIS(Res.string.komb_res_title, Res.string.zk_komb_res_title),
    KOMB_NEULOZENO_RESTART(Res.string.komb_res_restart, Res.string.zk_komb_res_restart),
    KOMB_PRIPOMINKA(Res.string.komb_reminder, Res.string.zk_komb_reminder),
    KOMB_PRIPOMINKA_BEZ_DOPLATKU(Res.string.komb_reminder_settled, Res.string.zk_komb_reminder_settled),
    KOMB_KARTA(Res.string.komb_card_text, Res.string.zk_komb_card_text),
    KOMB_KARTA_PROPADLA(Res.string.komb_lost_text, Res.string.zk_komb_lost_text),
    KOMB_PRISLA(Res.string.komb_lost_question, Res.string.zk_komb_lost_question),
    KOMB_PROPADLA(Res.string.komb_lost_decline_text, Res.string.zk_komb_lost_decline_text),

    /** Karty chyb Startu: jeden text (docs/45 kap. 3.3, ostrých tržeb se zkouška netýká). */
    START_NADPIS(Res.string.evidence_title, Res.string.zk_start_nadpis),
    START_CHYBA(Res.string.evidence_generic, Res.string.zk_start_chyba),
    POTVRZENI_STORNO(Res.string.confirm_storno_title, Res.string.zk_confirm_storno),
    POTVRZENI_VRATKA(Res.string.confirm_vratka_title, Res.string.zk_confirm_vratka),

    /** Karta času po „Zaplaceno“ (strings_cas.xml). */
    CAS_QR_POZNAMKA(Res.string.time_qr_note, Res.string.zk_time_qr_note),

    /** Uzávěrka: nadpis, načítání, EET, poznámka v dialogu, patička, seznam. */
    UZAVERKA_NADPIS(Res.string.closure_title, Res.string.zk_closure_title),
    UZAVERKA_DETAIL_NADPIS(Res.string.closure_detail_title, Res.string.zk_closure_detail_title),
    UZAVERKA_SEZNAM_NADPIS(Res.string.closure_list_title, Res.string.zk_closure_list_title),
    UZAVERKA_NACITAM(Res.string.closure_loading, Res.string.zk_closure_loading),
    UZAVERKA_OD_ZACATKU(Res.string.closure_since_start, Res.string.zk_closure_since_start),
    UZAVERKA_POTVRZENI_PRVNI(Res.string.closure_confirm_text_first, Res.string.zk_closure_confirm_text_first),
    UZAVERKA_EET_NADPIS(Res.string.closure_eet_title, Res.string.zk_closure_eet_title),
    UZAVERKA_EET_DNES(Res.string.closure_eet_title_today, Res.string.zk_closure_eet_title_today),
    UZAVERKA_EET_RADEK(Res.string.closure_eet_waiting, Res.string.zk_closure_eet_row),
    UZAVERKA_POTVRZENI(Res.string.closure_confirm_note, Res.string.zk_closure_confirm_note),
    UZAVERKA_AKTUALNI(Res.string.closure_detail_current, Res.string.zk_closure_detail_current),
    UZAVERKA_PATICKA(Res.string.closure_footer, Res.string.zk_closure_footer),
    UZAVERKA_SEZNAM_EET(Res.string.closure_list_eet_waiting, Res.string.zk_closure_list_eet),

    /** Účtenka na žádost a její PDF (kap. 3.3): ve zkoušce výtisk, který není účtenka ani doklad o platbě. */
    UCTENKA_OTEVRIT(Res.string.receipt_action_open, Res.string.zk_receipt_title),
    UCTENKA_NADPIS(Res.string.receipt_screen_title, Res.string.zk_receipt_title),
    UCTENKA_UPOZORNENI(Res.string.receipt_test_environment, Res.string.zk_receipt_banner),
    UCTENKA_CISLO(Res.string.receipt_number, Res.string.zk_receipt_number),
    UCTENKA_EET(Res.string.receipt_eet_pending, Res.string.zk_receipt_eet),
    UCTENKA_STORNO(Res.string.receipt_storno_of, Res.string.zk_receipt_storno_of),
    UCTENKA_VRACENI(Res.string.receipt_refund_to_document, Res.string.zk_receipt_refund_to),
    UCTENKA_PDF_NAZEV(Res.string.receipt_pdf_title_test, Res.string.zk_receipt_title),
    UCTENKA_ZAPLACENO_HOTOVE(Res.string.receipt_paid_cash, Res.string.zk_receipt_paid_cash),
    UCTENKA_ZAPLACENO_QR(Res.string.receipt_paid_transfer, Res.string.zk_receipt_paid_transfer),
    UCTENKA_VRACENO_HOTOVE(Res.string.receipt_refunded_cash, Res.string.zk_receipt_refunded_cash),
    UCTENKA_VRACENO_QR(Res.string.receipt_refunded_transfer, Res.string.zk_receipt_refunded_transfer),
    UCTENKA_NACITAM(Res.string.receipt_screen_loading, Res.string.zk_receipt_screen_loading),
    UCTENKA_POPIS(Res.string.receipt_screen_description_help, Res.string.zk_receipt_screen_description_help),
    UCTENKA_ZOBRAZIT(Res.string.receipt_screen_description_show, Res.string.zk_receipt_screen_description_show),
    UCTENKA_NOUZOVE(Res.string.receipt_screen_emergency, Res.string.zk_receipt_screen_emergency),
    UCTENKA_CHYBA_NACTENI(Res.string.receipt_screen_error_load, Res.string.zk_receipt_screen_error_load),
    UCTENKA_CHYBA_LIMIT(Res.string.receipt_screen_error_limit, Res.string.zk_receipt_screen_error_limit),
    UCTENKA_CHYBA_VYDANI(Res.string.receipt_screen_error_issue, Res.string.zk_receipt_screen_error_issue),
    UCTENKA_CHYBA_DLOUHA(Res.string.receipt_screen_error_too_long, Res.string.zk_receipt_screen_error_too_long),

    /** Tisk (docs/47 kap. 9): věty, které jmenují účtenku nebo její vydání. */
    UCTENKA_TISK_JINY(Res.string.receipt_screen_print_busy, Res.string.zk_receipt_screen_print_busy),
    TISKARNA_TISK_JINY(Res.string.printer_busy_other, Res.string.zk_printer_busy_other),
    TISK_NEPOTVRZENY_KONEC(
        Res.string.receipt_screen_print_unconfirmed,
        Res.string.zk_receipt_screen_print_unconfirmed,
    ),
    TISK_CHYBA_VYDANI(Res.string.printer_err_write_issue, Res.string.zk_printer_err_write_issue),
    TISK_CHYBA_SOUBEH(Res.string.printer_err_conflict, Res.string.zk_printer_err_conflict),
    TISK_CHYBA_LIMIT(Res.string.printer_err_limit, Res.string.zk_printer_err_limit),
    TISK_CHYBA_DLOUHA(Res.string.printer_err_too_long, Res.string.zk_printer_err_too_long),

    /** Export: položka menu a nadpis bez zálohy (ve zkoušce není), pruh nahoře a věta o nepotvrzených tržbách roku. */
    EXPORT_MENU(Res.string.menu_export, Res.string.zk_export_title),
    EXPORT_NADPIS(Res.string.export_title, Res.string.zk_export_title),
    EXPORT_PRUH(Res.string.export_playground_banner, Res.string.zk_export_banner),
    EXPORT_OSOBNI(Res.string.export_dialog_personal, Res.string.zk_export_personal),
    EXPORT_UZAVERKY(Res.string.export_dialog_closures, Res.string.zk_export_closures),
    EXPORT_STAV_ROKU(Res.string.export_state_running, Res.string.zk_export_incomplete_only),
    EXPORT_NEPOTVRZENE(Res.string.export_block_unconfirmed, Res.string.zk_export_unconfirmed),

    /** Stav EET: vysvětlující odstavec místo počtů fronty. */
    STAV_EET_ODSTAVEC(Res.string.eet_counts, Res.string.zk_eet_explain),
    ;

    /** Klíč textu pro daný režim. */
    fun klic(zkusebni: Boolean): StringResource = if (zkusebni) this.zkusebni else puvodni

    /** Text místa podle aktuálního režimu ([LocalZkusebni]). */
    @Composable
    fun text(vararg args: Any): String = stringResource(klic(LocalZkusebni.current), *args)
}
