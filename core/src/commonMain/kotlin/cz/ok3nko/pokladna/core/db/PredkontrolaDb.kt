package cz.ok3nko.pokladna.core.db

/**
 * Čtení souborů DB pro [PredkontrolaDb] (platformní; jen čtení, nikdy zápis). Názvy jsou relativní
 * k adresáři továrny, cesty se mimo platformní kód nesestavují.
 */
internal interface SouboryDb {
    /** Velikost v bajtech; `null` = soubor neexistuje. Chyba přístupu = výjimka, ne `null`. */
    fun velikost(nazev: String): Long?

    /** Nejvýš [n] bajtů od začátku souboru. */
    fun ctiZacatek(nazev: String, n: Int): ByteArray
}

/** Výsledek předkontroly pro krok 6a (docs/22 kap. 3.2). */
internal enum class StavSouboru {
    /** `.db` neexistuje (ENOENT). */
    CHYBI,

    /** `.db` má 0 B (nenese data). */
    PRAZDNY,

    /** platná hlavička, verze ≤ kód. */
    EXISTUJE,
}

/**
 * Předkontrola souborů **před** otevřením přes SQLite, na všech platformách (review PR 1).
 * SQLite i framework totiž při otevření umí zapisovat nebo mazat: osiřelý `-wal` u prázdného
 * `.db` smaže, neplatný `-wal` při zavření smaže a `-shm` přepíše.
 *
 * Hlavička slouží jen k **rychlému odmítnutí bez zápisu**: `user_version` v souboru nemusí odpovídat
 * stavu, pokud je poslední změna verze jen ve WAL. Rozhoduje proto znovu kontrola v SQLite
 * ([SpravaVerze], Android callback).
 *
 * Mezi předkontrolou a otevřením je okno (TOCTOU): v jednom procesu ho uzavírá zámek záznamu registru
 * (`RegistrDb`, jediný driver na soubor; docs/22 kap. 5.1). `quick_check` sem nepatří (předkontrola
 * SQLite neotevírá) – je v kroku 4 `OtevreniDb`, po příznaku `integrity_check` ([vyhodnotPriznak]).
 */
internal object PredkontrolaDb {
    const val DELKA_HLAVICKY = 100
    private val MAGIE = "SQLite format 3\u0000".encodeToByteArray()

    fun proved(soubory: SouboryDb, soubor: SouborDb, verzeKodu: Long): StavSouboru {
        val nazev = soubor.nazev
        val velikost = soubory.velikost(nazev)
        if (velikost == null || velikost == 0L) {
            // Osiřelý je jen -wal s daty (SQLite by ho u prázdné DB smazal). Rollback -journal u 0B DB
            // nenese nic, co by šlo ztratit (návrat = zase prázdný soubor), a je běžným přechodným
            // stavem při založení a přepnutí na WAL – souběžné otevření nebo pád v tom okně nesmí
            // vést na trvale „poškozenou“ DB (review oponenta, 4696× při 300 založeních).
            if ((soubory.velikost("$nazev-wal") ?: 0L) > 0L) throw PoskozenaDbException(DuvodPoskozeni.OSIRELY_ZURNAL)
            return if (velikost == null) StavSouboru.CHYBI else StavSouboru.PRAZDNY
        }
        if (velikost < DELKA_HLAVICKY) throw PoskozenaDbException(DuvodPoskozeni.KRATKY_SOUBOR)
        val h = soubory.ctiZacatek(nazev, DELKA_HLAVICKY)
        if (h.size != DELKA_HLAVICKY) { // I/O, ne poškození
            throw ChybaSouboruException(
                ChybaSouboruException.KOD_NEUPLNE_CTENI,
                ChybaSouboruException.CORE,
                pristup = false,
            )
        }
        if (!jeHlavickaSqlite(h)) throw PoskozenaDbException(DuvodPoskozeni.HLAVICKA)
        overVerzi(userVersionZHlavicky(h), verzeKodu)
        return StavSouboru.EXISTUJE
    }

    fun jeHlavickaSqlite(h: ByteArray): Boolean = h.size >= MAGIE.size && h.copyOf(MAGIE.size).contentEquals(MAGIE)

    /** `user_version` z hlavičky: bajty 60–63, big-endian, se znaménkem. */
    fun userVersionZHlavicky(h: ByteArray): Long = (
        ((h[60].toInt() and 0xFF) shl 24) or ((h[61].toInt() and 0xFF) shl 16) or
            ((h[62].toInt() and 0xFF) shl 8) or (h[63].toInt() and 0xFF)
        ).toLong()

    /** Společné pravidlo pro hlavičku i SQLite: záporná → poškozená, vyšší než kód → novější. */
    fun overVerzi(z: Long, verzeKodu: Long) {
        if (z < 0) throw PoskozenaDbException(DuvodPoskozeni.ZAPORNA_VERZE)
        if (z > verzeKodu) throw NovejsiSchemaException(z, verzeKodu)
    }
}
