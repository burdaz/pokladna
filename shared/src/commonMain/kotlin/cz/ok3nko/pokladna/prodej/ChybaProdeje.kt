package cz.ok3nko.pokladna.prodej

import cz.ok3nko.pokladna.core.prodej.DuvodBlokaceProdeje
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek

/** Důvod, proč tržba nevznikla (docs/33 kap. 2.6); text skládá Composable z Compose resources. */
enum class ChybaProdeje {
    /** Zařízení čeká na rozhodnutí (dialog klonu je další PR). */
    ZARIZENI_CEKA,

    /** Úložiště klíčů nebo značka zařízení nedostupné. */
    TREZOR,

    /** Čas telefonu není věrohodný – zkontrolovat datum a čas. */
    CAS,

    /** Řada dokladů se musí restartovat (další PR). */
    RESTART_RADY,

    NENAKONFIGUROVANO,

    /** `NeplatnaData`, `RadaVycerpana`: prodej nelze dokončit (+ log). */
    NELZE_DOKONCIT,

    DB_NEDOSTUPNA,

    /** Nečekaná obecná chyba jádra (rollback; tržba nevznikla). */
    CHYBA,

    /** V telefonu došlo místo (tržba nevznikla); po uvolnění místa jde prodej zopakovat. */
    PLNE_ULOZISTE,

    /** Větve, které `prodejHotove` nevrací: chyba programu (+ log). */
    CHYBA_PROGRAMU,

    /** `ProstrediNepovoleno` (zavřená brána B-2, nebo vypnutý `QR_V_PRODUKCI`): tržba ani rezervace nevznikne. */
    PROSTREDI_NEPOVOLENO,

    /**
     * `zrusQr` odmítlo zrušit rezervaci se stiskem „Zaplaceno“ před restartem řady: platba mohla přijít; vede se k QR
     * (Zaplaceno), nebo k rozhodnutí o zařízení.
     */
    ZAPLACENO_PRED_RESTARTEM,
}

/** Vyčerpávající `when` bez `else`: nová větev `core` rozbije překlad (docs/33 kap. 2.6). */
@Suppress("CyclomaticComplexMethod") // vyčerpávající mapování výsledků
fun ProdejVysledek<*>.naChybu(): ChybaProdeje = when (this) {
    is ProdejVysledek.Ok -> ChybaProdeje.CHYBA_PROGRAMU

    is ProdejVysledek.ZarizeniNeovereno -> when (duvod) {
        DuvodBlokaceProdeje.ROZHODNUTI_ZARIZENI -> ChybaProdeje.ZARIZENI_CEKA

        DuvodBlokaceProdeje.ZNACKA_NEZAPSANA,
        DuvodBlokaceProdeje.TREZOR_DLOUHODOBE,
        DuvodBlokaceProdeje.ZNACKA_DLOUHODOBE,
        DuvodBlokaceProdeje.TREZOR_BEZ_PODPORY,
        -> ChybaProdeje.TREZOR
    }

    is ProdejVysledek.NeverohodnyCas -> ChybaProdeje.CAS

    ProdejVysledek.RestartRady -> ChybaProdeje.RESTART_RADY

    ProdejVysledek.Nenakonfigurovano -> ChybaProdeje.NENAKONFIGUROVANO

    ProdejVysledek.NeplatnaData, ProdejVysledek.RadaVycerpana -> ChybaProdeje.NELZE_DOKONCIT

    is ProdejVysledek.DbNedostupna -> ChybaProdeje.DB_NEDOSTUPNA

    is ProdejVysledek.Chyba -> if (plneUloziste) ChybaProdeje.PLNE_ULOZISTE else ChybaProdeje.CHYBA

    ProdejVysledek.ProstrediNepovoleno -> ChybaProdeje.PROSTREDI_NEPOVOLENO

    ProdejVysledek.ZaplacenoPredRestartem -> ChybaProdeje.ZAPLACENO_PRED_RESTARTEM

    ProdejVysledek.JenOvereni,
    is ProdejVysledek.NeplatnyVstup,
    is ProdejVysledek.RezervaceExistuje,
    ProdejVysledek.RezervaceNeplatna,
    is ProdejVysledek.UzVyrizeno,
    ProdejVysledek.NesouladCastky,
    is ProdejVysledek.StornoNelze,
    -> ChybaProdeje.CHYBA_PROGRAMU
}
