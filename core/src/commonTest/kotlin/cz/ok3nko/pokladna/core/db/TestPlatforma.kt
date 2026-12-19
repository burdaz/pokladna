package cz.ok3nko.pokladna.core.db

/**
 * Platformní část testů DB (JVM, iOS simulátor, Android zařízení – S7). Cesty jsou řetězce
 * se separátorem `/`. Každý test pracuje ve vlastním čerstvém adresáři se souborovou DB (WAL).
 */
internal interface TestPlatforma {
    val nazev: String

    /**
     * Tabulky, které do zdravé DB zakládá platforma, ne naše schéma: Android `android_metadata`
     * (locale, framework ji založí při otevření zapisovatelného spojení). Jinde prázdné.
     */
    val frameworkoveTabulky: Set<String> get() = emptySet()

    /** Opt-in měření (`MereniKontrolyTest`): JVM/iOS proměnná `POKLADNA_MERENI=1`, Android argument `mereni=1`. */
    val mereni: Boolean
    fun novyAdresar(): String
    fun tovarna(adresar: String): DriverFactory

    /** Úložiště nad [adresar]; [upravy] obalí platformní zápis souborů (poruchy, počítání). */
    fun uloziste(
        adresar: String,
        upravy: (UpravySouboruDb) -> UpravySouboruDb = { it },
    ): cz.ok3nko.pokladna.core.UlozisteDb
    fun existuje(cesta: String): Boolean
    fun jeSoubor(cesta: String): Boolean
    fun cti(cesta: String): ByteArray
    fun zapis(cesta: String, data: ByteArray)
    fun vypis(adresar: String): Set<String>
    fun smaz(adresar: String)

    fun mkdir(cesta: String)

    /** Symbolický odkaz [cesta] → [cil] (test lstat, docs/22 kap. 6.2). */
    fun symlink(cesta: String, cil: String)

    /** Práva souboru nebo adresáře (např. `0` = nepřístupný, `0x1C0` = 0700). */
    fun chmod(cesta: String, prava: Int)

    /**
     * Vloží do DB v souboru [cestaDb] (zavřené, schéma v1) položku odkazující na neexistující tržbu: cizí klíče
     * jsou na tomto spojení mimo aplikaci vypnuté (docs/41 kap. 3.2, test `foreign_key_check`). `false` = platforma
     * to neumí (iOS), test se přeskočí.
     */
    fun porusCiziKlic(cestaDb: String): Boolean = false

    /**
     * Zapíše do DB v souboru [cestaDb] IBAN prodejce o 27 znacích při vypnuté kontrole CHECK
     * (`ignore_check_constraints` platí jen na tomto spojení). `false` = platforma to neumí (iOS).
     */
    fun porusCheck(cestaDb: String): Boolean = false

    /** Převede DB v souboru [cestaDb] (zavřenou) z WAL na `journal_mode=DELETE` jako výstup `VACUUM INTO`. */
    fun naNeWal(cestaDb: String) {}
}

internal expect fun testovaciPlatforma(): TestPlatforma
