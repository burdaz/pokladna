package cz.ok3nko.pokladna.core.db

// Zprávy výjimek obsahují jen názvy pragmat, hodnoty a verze schématu – nikdy `instalace`,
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

/** PR 1 migrace nemá (v1 je jediná verze); migrace se snímkem přijde s PR 2b. */
internal class MigraceNepodporovanaException(val z: Long, val na: Long) : IllegalStateException(
    "Migrace schématu z verze $z na $na není podporovaná",
)
