package cz.ok3nko.eet.model

import cz.ok3nko.eet.format.EetFormat

/**
 * Oblast `<Data>` datové zprávy evidované tržby (rozhraní EET v4.1, XSD `TrzbaDataType`).
 *
 * Částky jsou v HALÉŘÍCH (Long), časy v sekundách od epochy (UTC) – bez závislosti na
 * BigDecimal/java.time, aby kód běžel stejně na Androidu, iOS i JVM.
 *
 * Po vytvoření se `Data` serializuje JEDNOU (EetXml.dataElement) a při opakovaném zaslání
 * se použije beze změny – FS páruje tržby podle jednoznačného kódu (Popis rozhraní, kap. 4).
 */
data class TrzbaData(
    /** EIČ poplatníka, `CZ[0-9]{8,10}`. */
    val eicPopl: String,
    /** Číslo evidenční jednotky z DIS+, 1..999 999 999. */
    val idJednotky: Int,
    /** Označení pokladního zařízení, max. 20 znaků z povolené sady. */
    val idPokl: String,
    /** Pořadové číslo tržby (= číslo účtenky = VS), max. 25 znaků. */
    val poradCis: String,
    /** Okamžik tržby (přijetí platby nebo vydání platebního příkazu), sekundy od epochy. */
    val datTrzby: Long,
    /** Celková částka v haléřích; záporná = storno/vratka. */
    val celkTrzbaHalere: Long,
    val eicPoverujiciho: String? = null,
    val povereniVicePopl: Boolean? = null,
    val urcenoCerpZuctHalere: Long? = null,
    val cerpZuctHalere: Long? = null,
)

/** Oblast `<Hlavicka>` – vzniká znovu při KAŽDÉM pokusu o odeslání. */
data class TrzbaHlavicka(
    val uuidZpravy: String,
    /** Okamžik odeslání, sekundy od epochy. */
    val datOdesl: Long,
    /** true jen při prvním pokusu o odeslání dané tržby. */
    val prvniZaslani: Boolean,
    /** true = ověřovací mód (tržba se neeviduje); null = atribut se neuvede (ostrý mód). */
    val overeni: Boolean? = null,
) {
    companion object {
        /**
         * První zaslání. [overeni] je povinný (docs/20 O11 A): `true` = ověřovací mód, `null` = ostrý mód
         * (atribut se neuvede); musí odpovídat režimu tržby uloženému v DB.
         */
        fun prvni(now: Long, overeni: Boolean?) =
            TrzbaHlavicka(EetFormat.newUuid(), now, prvniZaslani = true, overeni = overeni)

        /** Opakované zaslání: NOVÉ UUID, nový čas, prvni_zaslani=false, stejný režim [overeni] jako první pokus. */
        fun opakovani(now: Long, overeni: Boolean?) =
            TrzbaHlavicka(EetFormat.newUuid(), now, prvniZaslani = false, overeni = overeni)
    }
}
