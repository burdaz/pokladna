package cz.ok3nko.eet.transport

import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/** Požadavek, jak ho viděl server na drátě. Názvy hlaviček malými písmeny. */
class Pozadavek(val radek: String, val hlavicky: List<Pair<String, String>>, val telo: ByteArray) {
    fun hlavicka(nazev: String): String? = hlavicky.firstOrNull { it.first == nazev.lowercase() }?.second
}

/**
 * Minimální HTTP/1.1 server pro testy transportu (docs/19 kap. 7, T12–T13): jen 127.0.0.1, náhodný port,
 * každé spojení ve vlastním vlákně, počítá spojení i požadavky. Odpověď píše [obsluha] přímo do socketu.
 */
class LokalniServer(
    private val obsluha: (pozadavek: Pozadavek, socket: Socket, vstup: InputStream, vystup: OutputStream) -> Unit,
) : AutoCloseable {
    private val server = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
    private val sockety = CopyOnWriteArrayList<Socket>()
    val pozadavky = CopyOnWriteArrayList<Pozadavek>()
    val spojeni = AtomicInteger()
    val port: Int get() = server.localPort

    init {
        thread(isDaemon = true, name = "lokalni-server-$port") {
            while (!server.isClosed) {
                val s = try {
                    server.accept()
                } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") _: Exception) {
                    // server zavřen → konec smyčky
                    break
                }
                spojeni.incrementAndGet()
                sockety += s
                thread(isDaemon = true) { obsluz(s) }
            }
        }
    }

    private fun obsluz(s: Socket) {
        try {
            s.use {
                val vstup = BufferedInputStream(s.getInputStream())
                val vystup = s.getOutputStream()
                while (!s.isClosed) {
                    val p = nactiPozadavek(vstup) ?: break
                    pozadavky += p
                    obsluha(p, s, vstup, vystup)
                    vystup.flush()
                }
            }
        } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") _: Exception) {
            // klient zavřel spojení
        }
    }

    private fun nactiPozadavek(vstup: InputStream): Pozadavek? {
        val hlava = ByteArrayOutputStream()
        var konec = 0
        while (konec < 4) {
            val b = vstup.read()
            if (b < 0) return null
            hlava.write(b)
            konec = if ((b == '\r'.code && konec % 2 == 0) || (b == '\n'.code && konec % 2 == 1)) konec + 1 else 0
        }
        val radky = hlava.toString(Charsets.ISO_8859_1).trimEnd().split("\r\n")
        val hlavicky = radky.drop(1).map {
            val i = it.indexOf(':')
            it.substring(0, i).trim().lowercase() to it.substring(i + 1).trim()
        }
        val p = Pozadavek(radky.first(), hlavicky, ByteArray(0))
        val telo = when {
            p.hlavicka("transfer-encoding")?.contains("chunked", ignoreCase = true) == true -> nactiChunked(vstup)
            else -> vstup.readNBytes(p.hlavicka("content-length")?.toInt() ?: 0)
        }
        return Pozadavek(p.radek, hlavicky, telo)
    }

    private fun nactiChunked(vstup: InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        while (true) {
            val delka = radek(vstup).substringBefore(';').trim().toInt(16)
            if (delka == 0) {
                radek(vstup)
                return out.toByteArray()
            }
            out.write(vstup.readNBytes(delka))
            radek(vstup)
        }
    }

    private fun radek(vstup: InputStream): String {
        val sb = StringBuilder()
        while (true) {
            val b = vstup.read()
            if (b < 0 || b == '\n'.code) return sb.toString().trimEnd('\r')
            sb.append(b.toChar())
        }
    }

    override fun close() {
        server.close()
        sockety.forEach { runCatching { it.close() } }
    }

    companion object {
        /** Odpověď s `Content-Length`. */
        fun odpoved(status: String, telo: ByteArray = ByteArray(0), vararg hlavicky: String): ByteArray {
            val hlava = buildString {
                append("HTTP/1.1 $status\r\n")
                hlavicky.forEach { append(it).append("\r\n") }
                append("Content-Length: ${telo.size}\r\n\r\n")
            }
            return hlava.toByteArray(Charsets.ISO_8859_1) + telo
        }
    }
}
