package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment

// Zprávy výjimek obsahují jen názvy pragmat, hodnoty, verze schématu a důvody – nikdy `instalace`,
// cesty k souborům ani data (B7).

/** Neshoda jedné pragmy při zpětném čtení (docs/16 3.5 krok 3); `skutecne = null` = hodnota chybí. */
data class NeshodaPragmy(val pragma: String, val ocekavano: String, val skutecne: String?)

/** Spojení nemá požadované pragmy; DB se nepoužije (výsledek `NevhodnaPlatforma`). */
internal class NeshodaPragmatException(val neshody: List<NeshodaPragmy>) :
    IllegalStateException(
        "Neshoda pragmat DB: " +
            neshody.joinToString { "${it.pragma} očekáváno ${it.ocekavano}, skutečně ${it.skutecne}" },
    )

/** `user_version` v DB je vyšší než verze schématu v kódu (docs/16 3.5 krok 5, `NovejsiSchema`). */
internal class NovejsiSchemaException(val verzeVDb: Long, val verzeKodu: Long) :
    IllegalStateException(
        "Schéma DB má verzi $verzeVDb, kód podporuje nejvýš $verzeKodu",
    )

/** Proč je soubor DB považován za poškozený nebo cizí (docs/16 3.5 krok 2). */
internal enum class DuvodPoskozeni {
    /** `.db` chybí nebo má 0 B, ale `-wal` má data – SQLite by ho zahodil. */
    OSIRELY_ZURNAL,

    /** 0 < velikost < 100 B (kratší než hlavička SQLite). */
    KRATKY_SOUBOR,

    /** Hlavička není `SQLite format 3\0`. */
    HLAVICKA,

    /** Záporná `user_version`. */
    ZAPORNA_VERZE,

    /** `user_version = 0`, ale `sqlite_master` není prázdné (cizí soubor nebo vynulovaná verze). */
    NEPRAZDNE_SCHEMA,

    /** Verze ≥ 1 bez řádku nebo tabulky `db_info` (trigger `db_info_nemazat` → cizí nebo poškozený soubor). */
    DB_INFO_CHYBI,

    /** `db_info` s neznámým kódem prostředí nebo režimu (porušený CHECK). */
    DB_INFO_NEPLATNE,

    /** `quick_check` / `integrity_check` nevrátil `ok`. */
    KONTROLA,

    /** SQLite hlásilo `SQLITE_CORRUPT` / `SQLITE_NOTADB` (i Android `onCorruption`). */
    SQLITE_CORRUPT,

    /** Neplatný příznak poškození (docs/22 kap. 6.3). */
    PRIZNAK,

    /**
     * Objekty `sqlite_master` neodpovídají otisku (docs/32 kap. 5.3) a `quick_check` prošel; jen PLAYGROUND
     * (vývoj v1 před zmrazením). V PRODUKCI nikdy – tam `SchemaNeodpovida` bez odložení.
     */
    SCHEMA,
}

/** Soubor DB je poškozený nebo cizí; nic se nemaže ani nepřepisuje (D5); mapuje se na odložení (docs/22 kap. 4). */
internal class PoskozenaDbException(val duvod: DuvodPoskozeni) :
    IllegalStateException(
        "DB je poškozená nebo cizí: $duvod",
    )

/**
 * Chyba přístupu k souboru nebo adresáři DB (docs/22 kap. 1 nález 2, kap. 4): typovaná, **bez `cause`
 * a bez cesty** (zpráva platformní výjimky cestu obsahuje – B7). [pristup] = chybí oprávnění
 * (`EPERM`, `EACCES`, `NSFileReadNoPermissionError`). Nikdy nevede na `Chybi` ani `Poskozena`.
 */
internal class ChybaSouboruException(val kod: Int, val domena: String, val pristup: Boolean) :
    Exception("Chyba souboru DB: $domena $kod") {
    companion object {
        const val POSIX = "POSIX"
        const val CORE = "core"
        const val EPERM = 1
        const val ENOENT = 2
        const val EIO = 5
        const val EACCES = 13
        const val EEXIST = 17

        /** Symbolický odkaz místo souboru nebo adresáře DB (lstat, bz N-c). */
        const val KOD_SYMLINK = 1

        /** Soubor kratší, než ukázala velikost (neúplné čtení hlavičky). */
        const val KOD_NEUPLNE_CTENI = 2

        /** Na místě souboru DB je jiný typ než regulární soubor (adresář …; iOS `fstat`, bz 4). */
        const val KOD_NENI_SOUBOR = 3

        fun symlink() = ChybaSouboruException(KOD_SYMLINK, CORE, pristup = false)

        fun neniSoubor() = ChybaSouboruException(KOD_NENI_SOUBOR, CORE, pristup = false)
    }
}

/** `db_info.prostredi` ≠ očekávané (docs/22 kap. 3.3); ověřuje se před migrací, nic se nezapíše. */
internal class NesouladProstrediException(val vDb: EetEnvironment) :
    IllegalStateException("Prostředí DB neodpovídá: $vDb")

/** `db_info.rezim` ≠ očekávaný ([Q2 A], plná shoda); ověřuje se před migrací. */
internal class NesouladRezimuException(val vDb: RezimDb) : IllegalStateException("Režim DB neodpovídá: ${vDb.kod}")

/**
 * Objekty schématu neodpovídají otisku (docs/32 kap. 5). [integritaOk] = výsledek `quick_check` zjištěný
 * se **stále otevřeným** driverem. Zpráva bez SQL a bez názvů objektů.
 */
internal class SchemaNeodpovidaException(val neshoda: Neshoda, val verze: Long, val integritaOk: Boolean) :
    IllegalStateException("Schéma DB verze $verze neodpovídá otisku (rozdílů ${neshoda.pocet})")

/** Pragmy zapisujícího spojení se nepodařilo obnovit (D2 = B1, docs/22 kap. 10). */
internal class NeshodaPragmatZapisException(val neshody: List<NeshodaPragmy>) :
    IllegalStateException(
        "Neshoda pragmat v zápisové transakci: " + neshody.joinToString { "${it.pragma}=${it.skutecne}" },
    )

/** `Zalozeni.NEZAKLADAT` a `user_version = 0` (prázdný soubor, pád při zakládání): nezakládat (op S3). */
internal class ZalozeniZakazanoException : IllegalStateException("Založení DB není povolené")

/** Migrace selhala (rollback); výsledek rozhoduje kód příčiny (docs/22 kap. 4.1). */
internal class MigraceException(val z: Long, val na: Long, cause: Throwable) :
    IllegalStateException("Migrace schématu z verze $z na $na selhala", cause)

/** Málo místa pro snímek před migrací (bz N-g) → `ChybaIo(13)`. */
internal class ChybaMistaException : IllegalStateException("Málo místa pro snímek DB")

/** Operace nad zavřenou nebo poškozenou instancí (docs/22 kap. 5.3). */
internal class DbZavrenaException : IllegalStateException("DB je zavřená")

/**
 * Chyba SQLite s kódem z vlastního volání C API (iOS čtení jen pro čtení) nebo z testů.
 * [errno] = `sqlite3_system_errno` (jen kde je k dispozici, iOS); `null` = neznámé.
 */
internal class SqliteKodException(val kod: Int, cause: Throwable? = null, val errno: Int? = null) :
    IllegalStateException("SQLite chyba (code $kod)", cause)
