package cz.ok3nko.pokladna.core.log

/**
 * Tagy logu (oblasti). Použití: `logger.withTag(Tagy.FRONTA)`. V souboru se tag zapíše
 * v závorce za úrovní: `2026-12-12T09:15:30.123Z Info: (Fronta) …`.
 */
object Tagy {
    const val EET = "Eet"
    const val FRONTA = "Fronta"
    const val DB = "Db"
    const val CAS = "Cas"
    const val RADA = "Rada"
    const val PRODEJ = "Prodej"
    const val TISK = "Tisk"
    const val UI = "Ui"
    const val LOG = "Log"

    /** Zkouška na iPhonu píše do logu ostré evidence: její řádky mají `Zkouska` nebo `Zkouska.<oblast>` (docs/56). */
    const val ZKOUSKA = "Zkouska"
}
