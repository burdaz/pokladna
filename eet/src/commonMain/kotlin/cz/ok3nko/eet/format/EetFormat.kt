package cz.ok3nko.eet.format

import kotlin.uuid.Uuid

/** Textová reprezentace položek podle XSD v4.1 a Popisu rozhraní v1.2, kap. 3.3.3. */
object EetFormat {

    /** |částka| < 100 000 000 Kč = 10 000 000 000 haléřů. */
    private const val MAX_ABS_HALERE = 10_000_000_000L

    /**
     * Částka z haléřů: právě 2 desetinná místa, bez úvodních nul, bez `-0.00`.
     * Příklady: 45000 → "450.00", -18720 → "-187.20", 56 → "0.56", 0 → "0.00".
     */
    fun amount(halere: Long): String {
        require(halere > -MAX_ABS_HALERE && halere < MAX_ABS_HALERE) { "Částka mimo rozsah EET: $halere hal." }
        val sign = if (halere < 0) "-" else ""
        val abs = if (halere < 0) -halere else halere
        return "$sign${abs / 100}.${(abs % 100).toString().padStart(2, '0')}"
    }

    /** Lokální čas ČR s vyznačením zóny (SEČ/SELČ). */
    fun dateTime(epochSeconds: Long): String = PragueTime.format(epochSeconds)

    fun bool(value: Boolean): String = if (value) "true" else "false"

    /** UUID verze 4 (doporučená), malými písmeny. */
    fun newUuid(): String = Uuid.random().toString()
}
