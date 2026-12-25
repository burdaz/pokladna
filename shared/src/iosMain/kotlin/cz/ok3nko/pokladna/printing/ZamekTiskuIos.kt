package cz.ok3nko.pokladna.printing

import kotlinx.coroutines.sync.Mutex

/**
 * Zámek tisku na iPhonu: aplikace má jeden proces, stačí zámek v paměti (docs/53 kap. 6.2). Zámek drží po celou
 * úlohu (připojení, odesílání i dotisk), proto se po tu dobu nezhasíná displej: po automatickém zamčení by iOS
 * aplikaci uspal a tisk přerušil.
 *
 * @param nezhasinat `true` po získání zámku, `false` při uvolnění (i po chybě a zrušení)
 */
internal class ZamekTiskuIos(private val nezhasinat: (Boolean) -> Unit = {}) : ZamekTisku {
    private val zamek = Mutex()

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
