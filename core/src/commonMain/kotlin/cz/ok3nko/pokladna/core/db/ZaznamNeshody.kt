package cz.ok3nko.pokladna.core.db

/**
 * Záznam neshody schématu mimo DB `pokladna-<p>.neshoda-schematu` (docs/32 kap. 5.3). ASCII ≤ 256 B:
 * `v1;cas=<epoch s>;rozdilu=<n>`. Nikdy neobsahuje SQL, názvy objektů ani cesty. Čte se jako nedůvěryhodný:
 * neplatný obsah = záznam existuje, ale [cas] i [rozdilu] jsou `null`.
 */
internal data class ZaznamNeshody(val cas: Long?, val rozdilu: Int?) {
    fun text(): String = "v1;cas=$cas;rozdilu=$rozdilu"

    fun bajty(): ByteArray {
        require(cas != null && rozdilu != null) { "Zapisuje se jen platný záznam" }
        return text().encodeToByteArray().also { check(it.size <= MAX_DELKA) }
    }

    companion object {
        const val MAX_DELKA = 256

        /** Záznam existuje, ale obsah je neplatný nebo příliš dlouhý. */
        val NEZNAMY = ZaznamNeshody(null, null)

        private val TVAR = Regex("""^v1;cas=(\d{1,12});rozdilu=(\d{1,9})$""")

        /** Striktní parser bez výjimek: kotvený regex, jen tisknutelné ASCII, ≤ 256 B; jinak [NEZNAMY]. */
        fun parse(b: ByteArray): ZaznamNeshody {
            if (b.size > MAX_DELKA || b.any { it < 0x20 || it > 0x7E }) return NEZNAMY
            val m = TVAR.matchEntire(b.decodeToString()) ?: return NEZNAMY
            return ZaznamNeshody(m.groupValues[1].toLong(), m.groupValues[2].toInt())
        }
    }
}
