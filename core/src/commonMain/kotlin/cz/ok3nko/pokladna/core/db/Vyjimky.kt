package cz.ok3nko.pokladna.core.db

// Zprávy výjimek obsahují jen názvy pragmat, hodnoty, verze schématu a důvody – nikdy `instalace`,
// cesty k souborům ani data (B7).

/** Neshoda jedné pragmy při zpětném čtení (docs/16 3.5 krok 3); `skutecne = null` = hodnota chybí. */
internal data class NeshodaPragmy(val pragma: String, val ocekavano: String, val skutecne: String?)

/** Spojení nemá požadované pragmy; DB se nepoužije (v PR 2b výsledek `NevhodnaPlatforma`). */
internal class NeshodaPragmatException(val neshody: List<NeshodaPragmy>) : IllegalStateException(
    "Neshoda pragmat DB: " +
        neshody.joinToString { "${it.pragma} očekáváno ${it.ocekavano}, skutečně ${it.skutecne}" },
)

/** `user_version` v DB je vyšší než verze schématu v kódu (docs/16 3.5 krok 5, `NovejsiSchema`). */
internal class NovejsiSchemaException(val verzeVDb: Long, val verzeKodu: Long) : IllegalStateException(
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
}

/** Soubor DB je poškozený nebo cizí; nic se nemaže ani nepřepisuje (D5). Mapování na výsledek v PR 2b. */
internal class PoskozenaDbException(val duvod: DuvodPoskozeni) : IllegalStateException(
    "DB je poškozená nebo cizí: $duvod",
)

/** PR 1 migrace nemá (v1 je jediná verze); migrace se snímkem přijde s PR 2b. */
internal class MigraceNepodporovanaException(val z: Long, val na: Long) : IllegalStateException(
    "Migrace schématu z verze $z na $na není podporovaná",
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

        fun symlink() = ChybaSouboruException(KOD_SYMLINK, CORE, pristup = false)
    }
}
