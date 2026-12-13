package cz.ok3nko.eet.transport

import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.IntVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import platform.posix.AF_INET
import platform.posix.POLLIN
import platform.posix.SHUT_RDWR
import platform.posix.SOCK_STREAM
import platform.posix.SOL_SOCKET
import platform.posix.SO_NOSIGPIPE
import platform.posix.SO_REUSEADDR
import platform.posix.accept
import platform.posix.bind
import platform.posix.close
import platform.posix.getsockname
import platform.posix.listen
import platform.posix.poll
import platform.posix.pollfd
import platform.posix.recv
import platform.posix.send
import platform.posix.setsockopt
import platform.posix.shutdown
import platform.posix.sockaddr_in
import platform.posix.socket
import platform.posix.socklen_tVar
import kotlin.concurrent.AtomicInt
import kotlin.concurrent.AtomicReference

/** Požadavek, jak ho viděl server na drátě. Názvy hlaviček malými písmeny. */
class DratPozadavek(val radek: String, val hlavicky: List<Pair<String, String>>, val telo: ByteArray) {
    fun hlavicka(nazev: String): String? = hlavicky.firstOrNull { it.first == nazev.lowercase() }?.second
}

/** Jedno přijaté spojení; [cislo] = pořadí požadavku na tomto spojení (od 1). */
@OptIn(ExperimentalForeignApi::class)
class Spojeni(private val fd: Int) {
    var cislo = 0
        internal set

    fun posli(bajty: ByteArray) {
        var odeslano = 0
        bajty.usePinned { p ->
            while (odeslano < bajty.size) {
                val n = send(fd, p.addressOf(odeslano), (bajty.size - odeslano).convert(), 0)
                if (n <= 0) return
                odeslano += n.toInt()
            }
        }
    }

    fun posli(text: String) = posli(text.encodeToByteArray())

    /** Zavře spojení bez odpovědi. */
    fun zavri() {
        shutdown(fd, SHUT_RDWR)
    }

    /** Mlčí, dokud klient spojení nezavře; vrátí true, pokud ho zavřel klient. */
    fun cekejNaZavreni(): Boolean {
        while (true) {
            val b = ctiBajt(fd)
            if (b < 0) return true
        }
    }
}

/**
 * Minimální HTTP/1.1 server nad POSIX sockety pro testy Darwin enginu (docs/19 kap. 7): jen 127.0.0.1,
 * náhodný port, každé spojení ve vlastním vlákně (Dispatchers.IO), počítá spojení i požadavky.
 * Spojení se drží (keep-alive), dokud ho [obsluha] nebo klient nezavře.
 */
@OptIn(ExperimentalForeignApi::class)
class PosixServer(private val obsluha: (DratPozadavek, Spojeni) -> Unit) : AutoCloseable {
    private val fd: Int = socket(AF_INET, SOCK_STREAM, 0)
    private val bezi = AtomicInt(1)

    /** Otevřená klientská spojení; čte a mění se jen pod [zamek] spolu s `close`/`shutdown` deskriptoru. */
    private val klientske = mutableSetOf<Int>()
    private val zamek = AtomicInt(0)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val zachycene = AtomicReference<List<DratPozadavek>>(emptyList())
    val spojeni = AtomicInt(0)
    val zavrenoKlientem = AtomicInt(0)
    val port: Int

    val pozadavky: List<DratPozadavek> get() = zachycene.value

    init {
        check(fd >= 0) { "socket()" }
        nastav(fd, SO_REUSEADDR)
        port = memScoped {
            val a = alloc<sockaddr_in>()
            a.sin_len = sizeOf<sockaddr_in>().convert()
            a.sin_family = AF_INET.convert()
            a.sin_port = 0u
            a.sin_addr.s_addr = 0x0100007Fu // 127.0.0.1 v síťovém pořadí bajtů (arm64 je little-endian)
            check(bind(fd, a.ptr.reinterpret(), sizeOf<sockaddr_in>().convert()) == 0) { "bind()" }
            check(listen(fd, 50) == 0) { "listen()" }
            val delka = alloc<socklen_tVar>()
            delka.value = sizeOf<sockaddr_in>().convert()
            check(getsockname(fd, a.ptr.reinterpret(), delka.ptr) == 0) { "getsockname()" }
            val p = a.sin_port.toInt()
            ((p and 0xFF) shl 8) or ((p shr 8) and 0xFF)
        }
        scope.launch { prijimej() }
    }

    private fun prijimej() {
        memScoped {
            val p = alloc<pollfd>()
            p.fd = fd
            p.events = POLLIN.convert()
            while (bezi.value == 1) {
                if (poll(p.ptr, 1u, 50) <= 0) continue
                val c = accept(fd, null, null)
                if (c < 0) continue
                nastav(c, SO_NOSIGPIPE)
                spojeni.incrementAndGet()
                val prijato = zamceno {
                    // close() už mohl proběhnout: spojení by nikdo neobsloužil ani nezavřel
                    if (bezi.value == 1) klientske.add(c) else false
                }
                // ATOMIC: obsluz() se spustí i po scope.cancel() a deskriptor zavře
                if (prijato) scope.launch(start = CoroutineStart.ATOMIC) { obsluz(c) } else close(c)
            }
        }
        close(fd)
    }

    private fun obsluz(c: Int) {
        val s = Spojeni(c)
        try {
            while (bezi.value == 1) {
                val p = nactiPozadavek(c)
                if (p == null) {
                    zavrenoKlientem.incrementAndGet()
                    break
                }
                pridej(zachycene, p)
                s.cislo++
                obsluha(p, s)
            }
        } finally {
            // Odebrat a zavřít atomicky vůči close(): uvolněné číslo deskriptoru může hned dostat jiný socket
            // a shutdown() by pak zasáhl cizí spojení.
            zamceno {
                klientske.remove(c)
                close(c)
            }
        }
    }

    private fun nactiPozadavek(c: Int): DratPozadavek? {
        val hlava = StringBuilder()
        while (!hlava.endsWith("\r\n\r\n")) {
            val b = ctiBajt(c)
            if (b < 0) return null
            hlava.append(b.toChar())
        }
        val radky = hlava.toString().trimEnd().split("\r\n")
        val hlavicky = radky.drop(1).map {
            val i = it.indexOf(':')
            it.substring(0, i).trim().lowercase() to it.substring(i + 1).trim()
        }
        val delka = hlavicky.firstOrNull { it.first == "content-length" }?.second?.toInt() ?: 0
        val telo = ByteArray(delka)
        for (i in 0 until delka) {
            val b = ctiBajt(c)
            if (b < 0) return null
            telo[i] = b.toByte()
        }
        return DratPozadavek(radky.first(), hlavicky, telo)
    }

    override fun close() {
        zamceno {
            bezi.value = 0
            klientske.forEach { shutdown(it, SHUT_RDWR) } // jen ještě otevřená; close() udělá obsluz()
        }
        scope.cancel()
    }

    /** Jednoduchý spinlock (testy, krátké kritické sekce bez blokujících volání). */
    private inline fun <T> zamceno(blok: () -> T): T {
        while (!zamek.compareAndSet(0, 1)) {
            // čekání
        }
        try {
            return blok()
        } finally {
            zamek.value = 0
        }
    }

    private companion object {
        fun nastav(fd: Int, volba: Int) = memScoped {
            val jedna = alloc<IntVar>()
            jedna.value = 1
            setsockopt(fd, SOL_SOCKET, volba, jedna.ptr, sizeOf<IntVar>().convert())
        }

        fun <T> pridej(ref: AtomicReference<List<T>>, prvek: T) {
            while (true) {
                val stary = ref.value
                if (ref.compareAndSet(stary, stary + prvek)) return
            }
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun ctiBajt(fd: Int): Int = memScoped {
    val b = alloc<ByteVar>()
    val n = recv(fd, b.ptr, 1u, 0)
    if (n <= 0) -1 else (b.value.toInt() and 0xFF)
}
