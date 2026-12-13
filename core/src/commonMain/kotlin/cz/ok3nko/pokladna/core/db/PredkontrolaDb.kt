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

/**
 * Předkontrola souborů **před** otevřením přes SQLite, na všech platformách (review PR 1).
 * SQLite i framework totiž při otevření umí zapisovat nebo mazat: osiřelý `-wal` u prázdného
 * `.db` smaže, neplatný `-wal` při zavření smaže a `-shm` přepíše.
 *
 * Hlavička slouží jen k **rychlému odmítnutí bez zápisu**: `user_version` v souboru nemusí odpovídat
 * stavu, pokud je poslední změna verze jen ve WAL. Rozhoduje proto znovu kontrola v SQLite
 * ([SpravaVerze], Android callback).
 *
 * Mezi předkontrolou a otevřením je okno (TOCTOU): v jednom procesu ho uzavře serializace [otevriDb]
 * pro každý soubor (mutex, jediný driver na soubor – PR 2b, `PokladnaCore`).
 *
 * PR 2b sem přidá `quick_check` po příznaku poškození nebo po migraci a mapování na `OtevreniVysledek`.
 */
internal object PredkontrolaDb {
    private const val DELKA_HLAVICKY = 100
    private val MAGIE = "SQLite format 3\u0000".encodeToByteArray()

    fun proved(soubory: SouboryDb, soubor: SouborDb, verzeKodu: Long) {
        val nazev = soubor.nazev
        val velikost = soubory.velikost(nazev)
        if (velikost == null || velikost == 0L) {
            // Osiřelý je jen -wal s daty (SQLite by ho u prázdné DB smazal). Rollback -journal u 0B DB
            // nenese nic, co by šlo ztratit (návrat = zase prázdný soubor), a je běžným přechodným
            // stavem při založení a přepnutí na WAL – souběžné otevření nebo pád v tom okně nesmí
            // vést na trvale „poškozenou“ DB (review oponenta, 4696× při 300 založeních).
            if ((soubory.velikost("$nazev-wal") ?: 0L) > 0L) throw PoskozenaDbException(DuvodPoskozeni.OSIRELY_ZURNAL)
            return
        }
        if (velikost < DELKA_HLAVICKY) throw PoskozenaDbException(DuvodPoskozeni.KRATKY_SOUBOR)
        val h = soubory.ctiZacatek(nazev, DELKA_HLAVICKY)
        if (h.size != DELKA_HLAVICKY) { // I/O, ne poškození
            throw ChybaSouboruException(ChybaSouboruException.KOD_NEUPLNE_CTENI, ChybaSouboruException.CORE, pristup = false)
        }
        if (!h.copyOf(MAGIE.size).contentEquals(MAGIE)) throw PoskozenaDbException(DuvodPoskozeni.HLAVICKA)
        overVerzi(userVersionZHlavicky(h), verzeKodu)
        // PR 2b: quick_check (po příznaku poškození nebo po migraci)
    }

    /** `user_version` z hlavičky: bajty 60–63, big-endian, se znaménkem. */
    fun userVersionZHlavicky(h: ByteArray): Long =
        (
            ((h[60].toInt() and 0xFF) shl 24) or ((h[61].toInt() and 0xFF) shl 16) or
                ((h[62].toInt() and 0xFF) shl 8) or (h[63].toInt() and 0xFF)
            ).toLong()

    /** Společné pravidlo pro hlavičku i SQLite: záporná → poškozená, vyšší než kód → novější. */
    fun overVerzi(z: Long, verzeKodu: Long) {
        if (z < 0) throw PoskozenaDbException(DuvodPoskozeni.ZAPORNA_VERZE)
        if (z > verzeKodu) throw NovejsiSchemaException(z, verzeKodu)
    }
}
