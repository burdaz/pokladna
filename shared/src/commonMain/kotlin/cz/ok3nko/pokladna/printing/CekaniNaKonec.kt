package cz.ok3nko.pokladna.printing

import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.yield
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** Jak skončilo čekání na konec úlohy (docs/47 kap. 13.4, O1). */
enum class KonecUlohy {
    /** Tiskárna odpověděla na stavový dotaz po jeho zápisu: dotaz přijalo rozhraní a s ním vše před ním. */
    POTVRZENO,

    /** Odpověď nepřišla (limit, watchdog zápisu dotazu, zahlcení cizími bajty). */
    NEPOTVRZENO,

    /** Obsluha stiskla „Zrušit“ během čekání. */
    UKONCENO_OBSLUHOU,

    /** Transport nečte, dotaz se neposílal. */
    BEZ_DOTAZU,
}

/**
 * Po datech úlohy pošle `DLE EOT 1` a čeká na platnou odpověď tiskárny. Odpověď (bajt s `(b and 0x93) == 0x12`)
 * znamená, že dotaz přijalo rozhraní tiskárny, a s ním všechno, co bylo odesláno před ním; neznamená „vytištěno“,
 * proto se čeká i na spodní mez [over] (doba tisku). Hodnota stavu se nevykládá a nikdy se nelogují bajty.
 *
 * Limit hlídá smyčka porovnáním s hodinami, ne zrušení čtení: zrušení by přes blokující transport zavřelo socket
 * dřív, než uplyne čekání služby po dotisku. Strop [STROP_B] chrání jen paměť (přečtené bajty se zahazují).
 *
 * @param cas hodiny; v testech virtuální čas
 */
internal class CekaniNaKonec(private val cas: TimeSource) {
    /** Kolik bajtů se od tiskárny přečetlo (jen počet, do logu). */
    var prijato: Int = 0
        private set

    /** Zápis dotazu se zrušil (watchdog nebo „Zrušit“) a transport tím zavřel socket: dál se nečeká. */
    var socketZavren: Boolean = false
        private set

    /** Jak dlouho čekání trvalo (od konce zápisu dat). */
    var cekaniMs: Long = 0
        private set

    /**
     * Vyčte a zahodí dostupné bajty, zapíše dotaz a čeká na platnou odpověď. Čas se počítá od volání (= od konce
     * zápisu dat). Na odpověď se čeká do max([limitMs], [minimumMs]); přijde-li, vrátí se nejdřív po [minimumMs].
     *
     * Chyby spojení (výjimky [PrijemTisku.precti] a [PripojeniTisku.zapis]) probublají volajícímu.
     *
     * @param ukoncit „Zrušit“ obsluhy
     */
    @Suppress("ReturnCount", "LongMethod") // fáze: vyčtení, dotaz, čekání
    suspend fun over(
        spojeni: PripojeniTisku,
        prijem: PrijemTisku,
        limitMs: Long,
        minimumMs: Long,
        ukoncit: () -> Boolean,
    ): KonecUlohy {
        val zacatek = cas.markNow()
        prijato = 0
        socketZavren = false
        val buffer = ByteArray(BUFFER_B)
        val konec = try {
            vycti(prijem, buffer)?.let { return it }
            val zapis = zapisDotaz(spojeni, ukoncit)
            socketZavren = zapis != ZapisDotazu.OK
            when (zapis) {
                ZapisDotazu.ZRUSENO -> return KonecUlohy.UKONCENO_OBSLUHOU
                ZapisDotazu.WATCHDOG -> return KonecUlohy.NEPOTVRZENO
                ZapisDotazu.OK -> Unit
            }
            ceka(prijem, buffer, zacatek, limitMs, minimumMs, ukoncit)
        } finally {
            cekaniMs = zacatek.elapsedNow().inWholeMilliseconds
        }
        return konec
    }

    /** Samovolné bajty před dotazem se zahodí; `null` = zbytek nic nepřišel. */
    private suspend fun vycti(prijem: PrijemTisku, buffer: ByteArray): KonecUlohy? {
        while (true) {
            val n = prijem.precti(buffer)
            if (n <= 0) return null
            prijato += n
            if (prijato > STROP_B) return KonecUlohy.NEPOTVRZENO
        }
    }

    /** Zápis dotazu může viset (plný buffer RFCOMM): watchdog jako u dat a „Zrušit“ socket zavře. */
    private suspend fun zapisDotaz(spojeni: PripojeniTisku, ukoncit: () -> Boolean): ZapisDotazu = supervisorScope {
        val zapis = async { spojeni.zapis(EscPos.dotazStavu()) }
        val hodiny = cas.markNow()
        var vysledek = ZapisDotazu.OK
        yield() // zápis, který projde hned, nemá čekat na první krok smyčky
        while (zapis.isActive) {
            if (ukoncit()) {
                vysledek = ZapisDotazu.ZRUSENO
            } else if (hodiny.elapsedNow().inWholeMilliseconds >= Odesilac.WATCHDOG_MS) {
                vysledek = ZapisDotazu.WATCHDOG
            }
            if (vysledek != ZapisDotazu.OK) {
                zapis.cancel()
                return@supervisorScope vysledek
            }
            delay(KROK_MS)
        }
        zapis.await()
        ZapisDotazu.OK
    }

    @Suppress("ReturnCount", "LongParameterList") // jedna smyčka s několika konci
    private suspend fun ceka(
        prijem: PrijemTisku,
        buffer: ByteArray,
        zacatek: TimeMark,
        limitMs: Long,
        minimumMs: Long,
        ukoncit: () -> Boolean,
    ): KonecUlohy {
        var potvrzeno = false
        while (true) {
            // po potvrzení už Zrušit jen zkrátí čekání na dobu tisku, konec zůstává potvrzený
            if (ukoncit()) return if (potvrzeno) KonecUlohy.POTVRZENO else KonecUlohy.UKONCENO_OBSLUHOU
            val uplynulo = zacatek.elapsedNow().inWholeMilliseconds
            if (potvrzeno && uplynulo >= minimumMs) return KonecUlohy.POTVRZENO
            // čte se i po limitu, dokud neuplyne doba tisku: pozdní odpověď se tak ještě naučí
            if (!potvrzeno && uplynulo >= maxOf(limitMs, minimumMs)) return KonecUlohy.NEPOTVRZENO
            if (!potvrzeno) {
                val n = prijem.precti(buffer)
                if (n > 0) {
                    prijato += n
                    if (prijato > STROP_B) return KonecUlohy.NEPOTVRZENO
                    potvrzeno = (0 until n).any { jePlatnaOdpoved(buffer[it]) }
                    continue
                }
            }
            delay(KROK_MS)
        }
    }

    private enum class ZapisDotazu { OK, WATCHDOG, ZRUSENO }

    companion object {
        /** Strop přečtených bajtů na úlohu: chrání jen paměť. */
        const val STROP_B = 4 * 1024
        const val BUFFER_B = 64
        const val KROK_MS = 50L
        private const val MASKA = 0x93
        private const val PEVNE_BITY = 0x12

        /** Pevné bity stavového bajtu ESC/POS; hodnota se nevykládá. */
        fun jePlatnaOdpoved(b: Byte): Boolean = (b.toInt() and MASKA) == PEVNE_BITY
    }
}
