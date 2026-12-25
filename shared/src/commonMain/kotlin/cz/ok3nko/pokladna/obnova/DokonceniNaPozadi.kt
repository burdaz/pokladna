package cz.ok3nko.pokladna.obnova

/**
 * Dokončení výměny DB při obnově, i když aplikace odejde na pozadí (docs/53 kap. 2.4). Android: [Zadne] (obnova běží
 * v procesu aplikace beze změny chování). iOS: systémová úloha na pozadí (`beginBackgroundTask`).
 */
interface DokonceniNaPozadi {
    suspend fun <T> pod(blok: suspend () -> T): T

    /** Bez úlohy na pozadí (Android, testy). */
    data object Zadne : DokonceniNaPozadi {
        override suspend fun <T> pod(blok: suspend () -> T): T = blok()
    }
}
