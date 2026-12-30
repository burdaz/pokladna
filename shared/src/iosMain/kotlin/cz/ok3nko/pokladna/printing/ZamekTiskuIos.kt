package cz.ok3nko.pokladna.printing

import kotlinx.coroutines.sync.Mutex

/** Jediný zámek tisku v procesu, společný ostrému i zkušebnímu grafu. */
internal val zamekTiskuProcesu = Mutex()

/** Jediný zámek zápisu profilu tiskárny v procesu. */
internal val zamekProfiluProcesu = Mutex()

/**
 * Zámek tisku na iPhonu: aplikace má jeden proces, stačí zámek v paměti (docs/53 kap. 6.2). Zámek drží po celou
 * úlohu (připojení, odesílání i dotisk), proto se po tu dobu nezhasíná displej: po automatickém zamčení by iOS
 * aplikaci uspal a tisk přerušil.
 *
 * @param zamek aplikace předává [zamekTiskuProcesu]: tiskárna je jedna i pro zkušební graf (docs/56 kap. 3.1)
 * @param nezhasinat `true` po získání zámku, `false` při uvolnění (i po chybě a zrušení)
 */
internal class ZamekTiskuIos(private val zamek: Mutex = Mutex(), private val nezhasinat: (Boolean) -> Unit = {}) :
    ZamekTisku {

    override suspend fun <T> pod(blok: suspend () -> T): T? {
        if (!zamek.tryLock()) return null
        return try {
            nezhasinat(true)
            blok()
        } finally {
            nezhasinat(false)
            zamek.unlock()
        }
    }
}
