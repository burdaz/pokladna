package cz.ok3nko.pokladna.uctenka

import cz.ok3nko.pokladna.core.uctenka.TextyUctenky
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.receipt_company_id
import cz.ok3nko.pokladna.resources.receipt_copy
import cz.ok3nko.pokladna.resources.receipt_currency
import cz.ok3nko.pokladna.resources.receipt_eet_pending
import cz.ok3nko.pokladna.resources.receipt_eet_pok
import cz.ok3nko.pokladna.resources.receipt_goods
import cz.ok3nko.pokladna.resources.receipt_non_vat_payer
import cz.ok3nko.pokladna.resources.receipt_number
import cz.ok3nko.pokladna.resources.receipt_paid_cash
import cz.ok3nko.pokladna.resources.receipt_paid_transfer
import cz.ok3nko.pokladna.resources.receipt_pdf_title
import cz.ok3nko.pokladna.resources.receipt_pdf_title_test
import cz.ok3nko.pokladna.resources.receipt_qr_payment_vs
import cz.ok3nko.pokladna.resources.receipt_refund
import cz.ok3nko.pokladna.resources.receipt_refund_to_document
import cz.ok3nko.pokladna.resources.receipt_refunded_cash
import cz.ok3nko.pokladna.resources.receipt_refunded_transfer
import cz.ok3nko.pokladna.resources.receipt_register
import cz.ok3nko.pokladna.resources.receipt_storno_of
import cz.ok3nko.pokladna.resources.receipt_storno_refund
import cz.ok3nko.pokladna.resources.receipt_taxpayer_id
import cz.ok3nko.pokladna.resources.receipt_test_environment
import cz.ok3nko.pokladna.resources.receipt_total
import cz.ok3nko.pokladna.resources.receipt_unit
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

/** Čtení jednoho řetězce z Compose resources. */
typealias CtecRetezcu = suspend (StringResource) -> String

/**
 * Popisky účtenky z Compose resources (`strings_uctenka.xml`) pro `core` (docs/34 U8). [nacti] čte jeden řetězec
 * (výchozí `getString`); test ho nahrazuje, protože resources se na hostiteli Androidu načíst nedají.
 */
suspend fun nactiTextyUctenky(nacti: CtecRetezcu = { getString(it) }): TextyUctenky = TextyUctenky(
    testovaciProstredi = nacti(Res.string.receipt_test_environment),
    kopie = nacti(Res.string.receipt_copy),
    ico = nacti(Res.string.receipt_company_id),
    neplatceDph = nacti(Res.string.receipt_non_vat_payer),
    stornoDokladu = nacti(Res.string.receipt_storno_of),
    stornoVraceni = nacti(Res.string.receipt_storno_refund),
    doklad = nacti(Res.string.receipt_number),
    celkem = nacti(Res.string.receipt_total),
    zaplacenoHotove = nacti(Res.string.receipt_paid_cash),
    zaplacenoQr = nacti(Res.string.receipt_paid_transfer),
    vracenoHotove = nacti(Res.string.receipt_refunded_cash),
    vracenoQr = nacti(Res.string.receipt_refunded_transfer),
    platbaQrVs = nacti(Res.string.receipt_qr_payment_vs),
    eetPok = nacti(Res.string.receipt_eet_pok),
    eetCeka = nacti(Res.string.receipt_eet_pending),
    ej = nacti(Res.string.receipt_unit),
    pokladna = nacti(Res.string.receipt_register),
    eic = nacti(Res.string.receipt_taxpayer_id),
    vraceniKDokladu = nacti(Res.string.receipt_refund_to_document),
    vraceni = nacti(Res.string.receipt_refund),
    zbozi = nacti(Res.string.receipt_goods),
    mena = nacti(Res.string.receipt_currency),
    pdfNazev = nacti(Res.string.receipt_pdf_title),
    pdfNazevTest = nacti(Res.string.receipt_pdf_title_test),
)
