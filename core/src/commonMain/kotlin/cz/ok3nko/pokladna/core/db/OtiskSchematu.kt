package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import cz.ok3nko.eet.crypto.Sha256

/** Rozdíly mezi objekty schématu v DB a povolenými otisky (docs/32 kap. 5.2); položky = klíče `typ:název:tabulka`. */
internal data class Neshoda(val chybi: List<String>, val navic: List<String>, val zmenene: List<String>) {
    val pocet: Int get() = chybi.size + navic.size + zmenene.size

    /** Všechny rozdílné klíče (chybí, navíc, změněné) pro log; vždy až přes [sanitujNazev]. */
    fun klice(): List<String> = chybi + navic + zmenene
}

/**
 * Otisk `sqlite_master` (docs/32 kap. 5): zachytí trvale odebraný, zeslabený nebo přidaný objekt schématu
 * i chybu migrace. Neochrání před rootem, který objekt vrátí ve stejném znění.
 */
internal object OtiskSchematu {
    /**
     * `sqlite_master` bez `sqlite_%` a `android_metadata`; klíč `typ:název:tabulka`, hodnota SHA-256 (hex)
     * ze SYROVÉHO `sql` (jen `\r\n` → `\n`, BZ-10). Čte v transakci na primárním spojení (pravidlo #26,
     * [PragmySchematu]); výjimku z čtení nechává propadnout (mapuje ji [mapuj]).
     */
    fun spocti(d: SqlDriver): Map<String, String> {
        val cti = {
            d.executeQuery(
                null,
                "SELECT type, name, tbl_name, sql FROM sqlite_master WHERE name NOT LIKE 'sqlite\\_%' ESCAPE '\\' " +
                    "AND NOT (type = 'table' AND name = 'android_metadata') ORDER BY type, name",
                { c ->
                    val v = linkedMapOf<String, String>()
                    while (c.next().value) {
                        val sql = c.getString(3) ?: ""
                        v["${c.getString(0)}:${c.getString(1)}:${c.getString(2)}"] = otisk(sql)
                    }
                    QueryResult.Value(v)
                },
                0,
            ).value
        }
        return if (d.currentTransaction() != null) cti() else vTransakci(d, cti)
    }

    /**
     * `null` = shoda s [otisky] pro [verze]. **Shoda** ⇔ množina klíčů je rovna povolené ∧ otisk každého objektu
     * patří do jeho povolené množiny; objekt navíc = neshoda. Chybí-li pro [verze] záznam, je to neshoda
     * (fail-closed): všechny objekty jsou „navíc“.
     */
    fun over(d: SqlDriver, verze: Long, otisky: Map<Long, Map<String, Set<String>>>): Neshoda? {
        val skutecne = spocti(d)
        val povolene = otisky[verze] ?: return Neshoda(emptyList(), skutecne.keys.sorted(), emptyList())
        val chybi = (povolene.keys - skutecne.keys).sorted()
        val navic = (skutecne.keys - povolene.keys).sorted()
        val zmenene = skutecne.filter { (k, o) -> k in povolene && o !in povolene.getValue(k) }.keys.sorted()
        return if (chybi.isEmpty() && navic.isEmpty() && zmenene.isEmpty()) null else Neshoda(chybi, navic, zmenene)
    }

    /**
     * Sdílená kontrola pro hák před migrací i krok 6c: při neshodě **se stále otevřeným driverem** provede
     * `quick_check` a hodí [SchemaNeodpovidaException]. Selže-li čtení nebo `quick_check`, výjimka propadne.
     */
    fun vynut(d: SqlDriver, verze: Long, otisky: Map<Long, Map<String, Set<String>>>) {
        val n = over(d, verze, otisky) ?: return
        throw SchemaNeodpovidaException(n, verze, PragmySchematu.quickCheckOk(d))
    }

    fun otisk(sql: String): String = buildString {
        for (b in Sha256.digest(sql.replace("\r\n", "\n").encodeToByteArray())) {
            val c = b.toInt() and BAJT
            append(HEX[c shr NIBBLE])
            append(HEX[c and NIBBLE_MASKA])
        }
    }

    /** Název pro log (BZ-9): jen `[A-Za-z0-9_:]`, nejvýš 64 znaků, jinak `<jiný>`. */
    fun sanitujNazev(nazev: String): String {
        val platny = nazev.length <= MAX_NAZEV &&
            nazev.all { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' || it == '_' || it == ':' }
        return if (platny) nazev else "<jiný>"
    }

    private const val MAX_NAZEV = 64
    private const val HEX = "0123456789abcdef"
    private const val BAJT = 0xFF
    private const val NIBBLE = 4
    private const val NIBBLE_MASKA = 0xF
}
