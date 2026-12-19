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
     * Tabulky, které se do otisku NEZAHRNUJÍ (přesný allowlist, rozlišuje velikost písmen): statistiky plánovače
     * (`ANALYZE`/`PRAGMA optimize`, bez triggerů a zápisů uživatele) a tabulka Androidu. Cokoli jiného – i objekt
     * s předponou `sqlite_` (trigger/pohled/index podstrčený přes `writable_schema`) – je součástí otisku.
     * `sqlite_sequence` a `sqlite_autoindex_*` (`sql IS NULL` → otisk prázdného textu) jsou deterministické,
     * proto se zahrnují.
     */
    internal val VYNECHANE_TABULKY: List<String> =
        listOf("sqlite_stat1", "sqlite_stat2", "sqlite_stat3", "sqlite_stat4", "android_metadata")

    private val DOTAZ: String = "SELECT type, name, tbl_name, sql FROM sqlite_master WHERE NOT (type = 'table' AND " +
        "name IN (${VYNECHANE_TABULKY.joinToString(", ") { "'$it'" }})) ORDER BY type, name"

    /**
     * `sqlite_master` bez [VYNECHANE_TABULKY]; klíč `typ:název:tabulka`, hodnota SHA-256 (hex)
     * ze SYROVÉHO `sql` (jen `\r\n` → `\n`, BZ-10). Duplicitní klíč (jen přes `writable_schema`) se nepřepíše:
     * další výskyt dostane klíč s příponou `#duplicita<n>`, takže skončí jako objekt „navíc“. Čte v transakci
     * na primárním spojení (pravidlo #26, [PragmySchematu]); výjimku z čtení nechává propadnout (mapuje ji [mapuj]).
     */
    fun spocti(d: SqlDriver): Map<String, String> {
        val cti = {
            d.executeQuery(
                null,
                DOTAZ,
                { c ->
                    val radky = mutableListOf<Pair<String, String>>()
                    while (c.next().value) {
                        radky += "${c.getString(0)}:${c.getString(1)}:${c.getString(2)}" to (c.getString(3) ?: "")
                    }
                    QueryResult.Value(sestav(radky))
                },
                0,
            ).value
        }
        return if (d.currentTransaction() != null) cti() else vTransakci(d, cti)
    }

    /** Řádky `klíč → SQL` na `klíč → otisk`; duplicitní klíč dostane příponu `#duplicita<n>` (nikdy se nepřepíše). */
    internal fun sestav(radky: List<Pair<String, String>>): Map<String, String> {
        val v = linkedMapOf<String, String>()
        for ((klic, sql) in radky) {
            var k = klic
            var n = 1
            while (k in v) k = "$klic#duplicita${n++}"
            v[k] = otisk(sql)
        }
        return v
    }

    /**
     * `null` = shoda s [otisky] pro [verze]. **Shoda** ⇔ množina klíčů je rovna povolené ∧ otisk každého objektu
     * patří do jeho povolené množiny; objekt navíc = neshoda. Chybí-li pro [verze] záznam, je to neshoda
     * (fail-closed): všechny objekty jsou „navíc“.
     */
    fun over(d: SqlDriver, verze: Long, otisky: Map<Long, Map<String, Set<String>>>): Neshoda? =
        porovnej(spocti(d), verze, otisky)

    /**
     * Řádky [DOTAZ] (`type, name, tbl_name, sql`) z jiného zdroje než driver (zálohový snímek čtený přes
     * `CteciSpojeni`, docs/41 kap. 3.1) → totéž porovnání jako [over].
     */
    fun overRadky(radky: List<List<String?>>, verze: Long, otisky: Map<Long, Map<String, Set<String>>>): Neshoda? =
        porovnej(sestav(radky.map { r -> "${r[0]}:${r[1]}:${r[2]}" to (r[SQL] ?: "") }), verze, otisky)

    /**
     * Přesné DDL tabulek, které otisk vynechává ([VYNECHANE_TABULKY]; whitespace normalizovaný). U **cizího** souboru
     * (záloha při obnově, docs/43 kap. 2.7) smí vynechaná tabulka mít jen toto znění, jinak je objekt „zmenený“.
     */
    internal val DDL_VYNECHANYCH: Map<String, String> = mapOf(
        "android_metadata" to "CREATE TABLE android_metadata (locale TEXT)",
        "sqlite_stat1" to "CREATE TABLE sqlite_stat1(tbl,idx,stat)",
        "sqlite_stat2" to "CREATE TABLE sqlite_stat2(tbl,idx,sampleno,sample)",
        "sqlite_stat3" to "CREATE TABLE sqlite_stat3(tbl,idx,neq,nlt,ndlt,sample)",
        "sqlite_stat4" to "CREATE TABLE sqlite_stat4(tbl,idx,neq,nlt,ndlt,sample)",
    )

    /**
     * Jako [overRadky] nad **všemi** řádky `sqlite_master` (`type, name, tbl_name, sql`) cizího souboru: řádky vynechaných
     * tabulek se vyřadí z otisku, ale jejich DDL musí přesně odpovídat [DDL_VYNECHANYCH] (jinak jsou ve `zmenene`).
     */
    fun overCizi(radky: List<List<String?>>, verze: Long, otisky: Map<Long, Map<String, Set<String>>>): Neshoda? {
        val spatne = mutableListOf<String>()
        val zbyle = radky.filter { r ->
            val vynechana = r[0] == "table" && r[1] in VYNECHANE_TABULKY
            if (vynechana && normalizujDdl(r[SQL].orEmpty()) != DDL_VYNECHANYCH[r[1]]) {
                spatne += "table:${r[1]}:${r[2]}"
            }
            !vynechana
        }
        val n = overRadky(zbyle, verze, otisky)
        if (spatne.isEmpty()) return n
        return Neshoda(n?.chybi.orEmpty(), n?.navic.orEmpty(), n?.zmenene.orEmpty() + spatne)
    }

    private fun normalizujDdl(sql: String): String = sql.trim().replace(Regex("""\s+"""), " ")

    /** Dotaz na `sqlite_master` pro [overRadky] (stejný jako [spocti]). */
    internal val DOTAZ_OBJEKTU: String get() = DOTAZ

    private fun porovnej(
        skutecne: Map<String, String>,
        verze: Long,
        otisky: Map<Long, Map<String, Set<String>>>,
    ): Neshoda? {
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

    /** Index sloupce `sql` v řádku [DOTAZ]. */
    private const val SQL = 3
    private const val HEX = "0123456789abcdef"
    private const val BAJT = 0xFF
    private const val NIBBLE = 4
    private const val NIBBLE_MASKA = 0xF
}
