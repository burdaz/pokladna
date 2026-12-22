package cz.ok3nko.pokladna.core.uctenka

import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.log.Tagy
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.prodej.ValidaceProdeje
import kotlin.coroutines.cancellation.CancellationException

/** Náhled před vydáním (jen čtení): je to kopie, chybí popis sortimentu, jaký popis navrhnout. */
data class NahledVydani(val jeKopie: Boolean, val potrebaPopisu: Boolean, val navrhPopisu: String?) {
    override fun toString() = "NahledVydani(kopie=$jeKopie, potrebaPopisu=$potrebaPopisu)"
}

/**
 * Vydaná účtenka. [poradi] a [zaznamenano] = `null`/`false` u nouzového vydání (U17): účtenku se nepodařilo
 * zaznamenat, nese označení „KOPIE“ a UI ukáže varování. [jeKopie] = účtenka nese „KOPIE“ (podle U3 z evidence,
 * nouzové vydání vždy).
 */
class VydanaUctenka(val uctenka: Uctenka, val poradi: Int?, val zaznamenano: Boolean, val jeKopie: Boolean) {
    override fun toString() = "VydanaUctenka(poradi=$poradi, zaznamenano=$zaznamenano, jeKopie=$jeKopie)"
}

/**
 * Vydání účtenky na žádost (docs/34 kap. 9.1). Vydání nic neeviduje a nejde přes `predProdejem` (U20): neřeší blokace
 * řady ani hlídání času.
 */
interface UctenkyService {
    /** Náhled; [texty] kvůli výchozímu popisu storna (U9). */
    suspend fun pripravit(trzba: TrzbaId, texty: TextyUctenky): VysledekUctenky<NahledVydani>

    /** Zaznamená vydání a sestaví účtenku; [popisSortimentu] jen u tržby bez položek (u dalších vydání se ignoruje). */
    suspend fun vydej(
        trzba: TrzbaId,
        kanal: KanalUctenky,
        popisSortimentu: String?,
        texty: TextyUctenky,
    ): VysledekUctenky<VydanaUctenka>

    companion object {
        /** Služba nad portem; [cas] = epoch s (hodiny zařízení, zaznamenává se jen informativně). */
        fun vytvor(evidence: EvidenceUctenek, cas: () -> Long, logger: Logger? = null): UctenkyService =
            UctenkyServiceImpl(evidence, cas, logger?.withTag(Tagy.PRODEJ))
    }
}

internal class UctenkyServiceImpl(
    private val evidence: EvidenceUctenek,
    private val cas: () -> Long,
    private val logger: Logger?,
) : UctenkyService {
    override suspend fun pripravit(trzba: TrzbaId, texty: TextyUctenky): VysledekUctenky<NahledVydani> =
        when (val n = evidence.nacti(trzba)) {
            is VysledekUctenky.Ok -> {
                val v = n.hodnota
                val bezPolozek = v.polozky.isEmpty() && v.popisSortimentu == null
                val storno = v.doklad.typ == TypTrzby.STORNO
                // U9: u storna je návrh výchozí popis storna, `vychoziPopis` prodejce se nepoužije
                val navrh = if (storno) vychoziPopisStorna(v, texty) else v.prodejce.vychoziPopis
                VysledekUctenky.Ok(NahledVydani(v.jeKopie, bezPolozek && !storno, navrh))
            }

            else -> n.bezHodnoty()
        }

    @Suppress("ReturnCount") // vstup → zápis → nouzová větev
    override suspend fun vydej(
        trzba: TrzbaId,
        kanal: KanalUctenky,
        popisSortimentu: String?,
        texty: TextyUctenky,
    ): VysledekUctenky<VydanaUctenka> {
        val popis = if (popisSortimentu == null) {
            popisStornaBezPolozek(trzba, texty)
        } else {
            ValidaceProdeje.ocistiPopis(popisSortimentu) ?: return VysledekUctenky.NeplatnyPopis
        }
        return when (val z = evidence.zaznamenejVydani(trzba, kanal, cas(), popis)) {
            is VysledekUctenky.Ok -> {
                val v = z.hodnota
                val sestavena = SestaveniUctenky.sestav(v, texty)
                VysledekUctenky.Ok(VydanaUctenka(sestavena, v.poradi, zaznamenano = true, jeKopie = v.jeKopie))
            }

            is VysledekUctenky.DbNedostupna, is VysledekUctenky.Chyba -> nouzove(trzba, popis, texty, z)

            else -> z.bezHodnoty()
        }
    }

    /** U17: zápis selhal, ale tržbu jde přečíst → účtenka „KOPIE“ bez záznamu. Do logu jen typ chyby a `trzba.id`. */
    private suspend fun nouzove(
        trzba: TrzbaId,
        popis: String?,
        texty: TextyUctenky,
        puvodni: VysledekUctenky<*>,
    ): VysledekUctenky<VydanaUctenka> {
        logger?.w { "Vydání účtenky se nezaznamenalo (trzba=${trzba.hodnota}, ${puvodni::class.simpleName})" }
        val cteni = try {
            evidence.nacti(trzba)
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // záměrně obecně: nouzová větev nesmí vyhodit další výjimku, do logu jen typ
            logger?.w { "Nouzové vydání účtenky selhalo (trzba=${trzba.hodnota}, ${e::class.simpleName})" }
            return puvodni.bezHodnoty()
        }
        return when (cteni) {
            is VysledekUctenky.Ok -> {
                val v = cteni.hodnota.copy(jeKopie = true, popisSortimentu = cteni.hodnota.popisSortimentu ?: popis)
                val sestavena = SestaveniUctenky.sestav(v, texty)
                VysledekUctenky.Ok(VydanaUctenka(sestavena, poradi = null, zaznamenano = false, jeKopie = true))
            }

            else -> puvodni.bezHodnoty()
        }
    }

    /**
     * Storno bez položek a bez popisu (první vydání) dostane výchozí popis storna (U9); uloží se jako popis originálu.
     * Selhání čtení se ignoruje: o chybě rozhodne zápis.
     */
    private suspend fun popisStornaBezPolozek(trzba: TrzbaId, texty: TextyUctenky): String? {
        val v = try {
            (evidence.nacti(trzba) as? VysledekUctenky.Ok)?.hodnota
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            logger?.w { "Předběžné čtení účtenky selhalo (trzba=${trzba.hodnota}, ${e::class.simpleName})" }
            null
        }
        val stornoBezPolozek = v != null && v.doklad.typ == TypTrzby.STORNO && v.polozky.isEmpty()
        return if (v != null && stornoBezPolozek && v.popisSortimentu == null) vychoziPopisStorna(v, texty) else null
    }

    private fun vychoziPopisStorna(v: Vydani, t: TextyUctenky): String =
        v.doklad.puvodniPoradCis?.let { "${t.vraceniKDokladu} $it" } ?: t.vraceni

    /** Neúspěšný výsledek bez hodnoty přetypovaný na jiný typ hodnoty. */
    @Suppress("UNCHECKED_CAST")
    private fun <T> VysledekUctenky<*>.bezHodnoty(): VysledekUctenky<T> = when (this) {
        is VysledekUctenky.Ok -> error("Výsledek s hodnotou nelze přetypovat")
        else -> this as VysledekUctenky<T>
    }
}
