package cz.ok3nko.pokladna.core.log

import platform.Foundation.NSRecursiveLock

internal actual fun zamekLogu(): ZamekLogu = object : ZamekLogu {
    private val zamek = NSRecursiveLock()

    override fun <T> drz(blok: () -> T): T {
        zamek.lock()
        try {
            return blok()
        } finally {
            zamek.unlock()
        }
    }
}
