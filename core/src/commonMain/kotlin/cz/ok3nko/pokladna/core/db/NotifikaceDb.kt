package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.Query
import app.cash.sqldelight.db.SqlDriver
import cz.ok3nko.pokladna.core.PokladnaCore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate

/**
 * Notifikace změn tabulek ze SQLDelight (docs/28 kap. 8.2): po commitu transakce, která tabulku měnila. Jen podnět
 * k přepočtu – nic nečte. Posluchač se odregistruje se zrušením sběru.
 */
internal fun SqlDriver.zmenyTabulek(vararg tabulky: String): Flow<Unit> = callbackFlow {
    val l = Query.Listener { trySend(Unit) }
    addListener(*tabulky, listener = l)
    awaitClose { removeListener(*tabulky, listener = l) }
}.conflate()

/**
 * Jako [zmenyTabulek], ale první signál vyšle až **po** registraci posluchače: čtení po něm nemůže minout změnu
 * mezi počátečním čtením a registrací (docs/35 kap. 4, review PR B).
 */
internal fun SqlDriver.zmenyTabulekSPocatkem(vararg tabulky: String): Flow<Unit> = callbackFlow {
    val l = Query.Listener { trySend(Unit) }
    addListener(*tabulky, listener = l)
    trySend(Unit)
    awaitClose { removeListener(*tabulky, listener = l) }
}.conflate()

/**
 * Signál změn pro historii tržeb (docs/38): `trzba`, `pokus_odeslani` a `udalost` (audit zásahů), první hodnota hned.
 * Je tady, protože `driver` smí držet jen `db/` a `PokladnaCore` (kontrola Z15d).
 */
internal fun PokladnaCore.zmenyHistorie(): Flow<Unit> =
    driver.zmenyTabulekSPocatkem("trzba", "pokus_odeslani", "udalost")

/** Tabulky, jejichž změna mění stav fronty. */
internal val TABULKY_FRONTY = arrayOf("trzba", "pokus_odeslani", "udalost", "certifikat", "pokladna")
