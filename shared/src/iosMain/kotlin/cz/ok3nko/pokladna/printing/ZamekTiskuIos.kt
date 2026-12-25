package cz.ok3nko.pokladna.printing

import kotlinx.coroutines.sync.Mutex

/** Zámek tisku na iPhonu: aplikace má jeden proces, stačí zámek v paměti (docs/53 kap. 6.2). */
internal class ZamekTiskuIos : ZamekTisku {
    private val zamek = Mutex()

    override suspend fun <T> pod(blok: suspend () -> T): T? {
        if (!zamek.tryLock()) return null
        return try {
            blok()
        } finally {
            zamek.unlock()
        }
    }
}
