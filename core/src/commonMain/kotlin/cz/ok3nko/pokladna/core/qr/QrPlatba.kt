package cz.ok3nko.pokladna.core.qr

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.konfigurace.Iban
import cz.ok3nko.pokladna.core.konfigurace.VysledekUctu
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.prodej.RezervaceQr

/**
 * Výsledek sestavení QR platby pro UI (docs/34 kap. 4.4). Text pod QR ([castka], [vs], [ucet]) pochází z téže
 * instance IBAN a rezervace jako SPAYD. [toString] neobsahuje IBAN ani SPAYD (U16).
 */
sealed interface VysledekQrPlatby {
    /** [spayd] obsah QR, [matice] kód k vykreslení, [ucet] české číslo účtu pro text pod QR. */
    class Ok(val spayd: String, val matice: QrMatice, val castka: Halere, val vs: String, val ucet: String) :
        VysledekQrPlatby {
        override fun toString() = "VysledekQrPlatby.Ok(vs=$vs)"
    }

    data object UcetNenastaven : VysledekQrPlatby

    /** `prodejce.iban` neprojde [Iban.parsuj] (poškozená data). */
    data object UcetNeplatny : VysledekQrPlatby

    data class Spayd(val chyba: ChybaSpayd) : VysledekQrPlatby

    /** Kód nelze vytvořit (nemá nastat: SPAYD je vždy krátký a v alfanumerické sadě). */
    data object Kodovani : VysledekQrPlatby
}

/** Fasáda QR platby: pořadí volání `overPredRezervaci` → `rezervujQr` → `sestav` (selže-li, `zrusQr`). */
object QrPlatba {
    /**
     * Kontrola před spotřebováním čísla v `rezervujQr`: účet a částka QR části. `null` = lze rezervovat.
     * [ibanText] je hodnota `prodejce.iban`.
     */
    fun overPredRezervaci(ibanText: String?, castkaQr: Halere): VysledekQrPlatby? {
        val chybaUctu = ucet(ibanText).second
        return chybaUctu ?: when {
            castkaQr.hodnota <= 0 -> VysledekQrPlatby.Spayd(ChybaSpayd.CASTKA_NEKLADNA)
            castkaQr.hodnota > Spayd.MAX_CASTKA_HAL -> VysledekQrPlatby.Spayd(ChybaSpayd.CASTKA_NAD_LIMIT)
            else -> null
        }
    }

    /** [prostredi] je prostředí z DB (`PokladnaCore.prostredi`), nikdy z typu buildu (U19). */
    @Suppress("ReturnCount")
    fun sestav(
        ibanText: String?,
        rezervace: RezervaceQr,
        zprava: String?,
        prostredi: EetEnvironment,
        okamzitaPlatba: Boolean = true,
    ): VysledekQrPlatby {
        val (iban, chyba) = ucet(ibanText)
        if (iban == null) return chyba ?: VysledekQrPlatby.UcetNeplatny
        val platba = PlatbaQr(iban, rezervace.castkaQr, rezervace.poradCis, zprava, prostredi, okamzitaPlatba)
        val spayd = when (val s = Spayd.sestav(platba)) {
            is VysledekSpayd.Chyba -> return VysledekQrPlatby.Spayd(s.chyba)
            is VysledekSpayd.Ok -> s.text
        }
        return when (val q = QrKoder.koduj(spayd)) {
            is VysledekQr.Ok -> VysledekQrPlatby.Ok(
                spayd,
                q.matice,
                rezervace.castkaQr,
                rezervace.poradCis,
                iban.ceskeCislo(),
            )

            VysledekQr.PrilisDlouhe, VysledekQr.NepodporovanyZnak -> VysledekQrPlatby.Kodovani
        }
    }

    private fun ucet(ibanText: String?): Pair<Iban?, VysledekQrPlatby?> {
        if (ibanText.isNullOrBlank()) return null to VysledekQrPlatby.UcetNenastaven
        return when (val u = Iban.parsuj(ibanText)) {
            is VysledekUctu.Ok -> u.iban to null
            is VysledekUctu.Chyba -> null to VysledekQrPlatby.UcetNeplatny
        }
    }
}
