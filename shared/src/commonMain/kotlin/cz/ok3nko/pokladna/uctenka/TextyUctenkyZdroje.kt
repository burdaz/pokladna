package cz.ok3nko.pokladna.uctenka

import cz.ok3nko.pokladna.core.uctenka.TextyUctenky
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.receipt_company_id
import cz.ok3nko.pokladna.resources.receipt_copy
import cz.ok3nko.pokladna.resources.receipt_currency
import cz.ok3nko.pokladna.resources.receipt_eet_pok
import cz.ok3nko.pokladna.resources.receipt_goods
import cz.ok3nko.pokladna.resources.receipt_non_vat_payer
import cz.ok3nko.pokladna.resources.receipt_pdf_title
import cz.ok3nko.pokladna.resources.receipt_qr_payment_vs
import cz.ok3nko.pokladna.resources.receipt_refund
import cz.ok3nko.pokladna.resources.receipt_register
import cz.ok3nko.pokladna.resources.receipt_storno_refund
import cz.ok3nko.pokladna.resources.receipt_taxpayer_id
import cz.ok3nko.pokladna.resources.receipt_total
import cz.ok3nko.pokladna.resources.receipt_unit
import cz.ok3nko.pokladna.zkouska.MistoZkousky
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

/** Čtení jednoho řetězce z Compose resources. */
typealias CtecRetezcu = suspend (StringResource) -> String

/** Texty účtenky podle provozu; dodává ho graf, aby test ověřil, že zkouška má zkušební znění. */
internal class ZdrojTextuUctenky(val zkusebni: Boolean) {
    suspend fun nacti(): TextyUctenky = nactiTextyUctenky(zkusebni)
}

/**
 * Popisky účtenky z Compose resources (`strings_uctenka.xml`) pro `core` (docs/34 U8). [nacti] čte jeden řetězec
 * (výchozí `getString`); test ho nahrazuje, protože resources se na hostiteli Androidu načíst nedají.
 *
 * [zkusebni] (docs/45 kap. 3.3): texty z [MistoZkousky] mají zkušební znění – výtisk nesmí vypadat jako účtenka ani
 * doklad o platbě. Zkušební DB je PLAYGROUND, `core` proto upozornění dává nahoru i dolů a do názvu PDF `pdfNazevTest`.
 */
suspend fun nactiTextyUctenky(zkusebni: Boolean, nacti: CtecRetezcu = { getString(it) }): TextyUctenky = TextyUctenky(
    testovaciProstredi = nacti(MistoZkousky.UCTENKA_UPOZORNENI.klic(zkusebni)),
    kopie = nacti(Res.string.receipt_copy),
    ico = nacti(Res.string.receipt_company_id),
    neplatceDph = nacti(Res.string.receipt_non_vat_payer),
    stornoDokladu = nacti(MistoZkousky.UCTENKA_STORNO.klic(zkusebni)),
    stornoVraceni = nacti(Res.string.receipt_storno_refund),
    doklad = nacti(MistoZkousky.UCTENKA_CISLO.klic(zkusebni)),
    celkem = nacti(Res.string.receipt_total),
    zaplacenoHotove = nacti(MistoZkousky.UCTENKA_ZAPLACENO_HOTOVE.klic(zkusebni)),
    zaplacenoQr = nacti(MistoZkousky.UCTENKA_ZAPLACENO_QR.klic(zkusebni)),
    vracenoHotove = nacti(MistoZkousky.UCTENKA_VRACENO_HOTOVE.klic(zkusebni)),
    vracenoQr = nacti(MistoZkousky.UCTENKA_VRACENO_QR.klic(zkusebni)),
    platbaQrVs = nacti(Res.string.receipt_qr_payment_vs),
    eetPok = nacti(Res.string.receipt_eet_pok),
    eetCeka = nacti(MistoZkousky.UCTENKA_EET.klic(zkusebni)),
    ej = nacti(Res.string.receipt_unit),
    pokladna = nacti(Res.string.receipt_register),
    eic = nacti(Res.string.receipt_taxpayer_id),
    vraceniKDokladu = nacti(MistoZkousky.UCTENKA_VRACENI.klic(zkusebni)),
    vraceni = nacti(Res.string.receipt_refund),
    zbozi = nacti(Res.string.receipt_goods),
    mena = nacti(Res.string.receipt_currency),
    pdfNazev = nacti(Res.string.receipt_pdf_title),
    pdfNazevTest = nacti(MistoZkousky.UCTENKA_PDF_NAZEV.klic(zkusebni)),
)
