package cz.ok3nko.pokladna.core.log

internal actual fun zamekLogu(): ZamekLogu = object : ZamekLogu {
    private val zamek = Any()

    override fun <T> drz(blok: () -> T): T = synchronized(zamek) { blok() }
}
