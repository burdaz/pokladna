package cz.ok3nko.eet.crypto

/**
 * Procesní zámek úložiště klíčů (docs/31 kap. 4.1.1, bz D6, op d3): JVM/Android `ReentrantLock`, iOS `NSLock`.
 * Bez nové závislosti. Blokující – volat mimo hlavní vlákno.
 */
internal expect class ZamekKlicu() {
    fun <T> s(blok: () -> T): T
}

/** Jediný zámek pro všechny instance [KlicoveUloziste] i [NactenyP12.close] v procesu. */
internal val ZAMEK_KLICU: ZamekKlicu = ZamekKlicu()
