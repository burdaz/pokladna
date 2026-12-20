package cz.ok3nko.pokladna.zkouska

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.fronta.AktivitaFronty
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.jadro.CtenaPokladna
import cz.ok3nko.pokladna.jadro.Jadro
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.StavProdeje
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Proč zkoušku teď nejde pustit (docs/45 kap. 3.5). */
sealed interface ZakazVstupu {
    /** Otevřená QR platba: zákazník může právě platit. */
    data class OtevrenaQr(val poradCis: String) : ZakazVstupu

    /** Propadlá nebo před obnovou zaplacená QR čeká na rozhodnutí obsluhy na obrazovce Prodej. */
    data object NedoresenaQr : ZakazVstupu

    /** Stav QR platby nejde přečíst. */
    data object QrNezjistena : ZakazVstupu

    /** Prodej se ukládá, nebo nejde ověřit, zda se uložil. */
    data object ProdejNejasny : ZakazVstupu

    /** Ostrá evidence neběží: zkouška nesmí nahrazovat nefunkční pokladnu. */
    data object EvidenceNebezi : ZakazVstupu
}

/** Smí se zkouška pustit a co je nutné o ostré evidenci říct předem. */
sealed interface PosudekVstupu {
    data object Zjistuji : PosudekVstupu

    data class Zakazano(val duvod: ZakazVstupu) : PosudekVstupu

    /**
     * [zalozena] = ostrá pokladna už existuje; [ceka] = ostré tržby, které se dál odesílají na pozadí; [neodesila] =
     * ostré tržby, které se teď neodesílají (blokace fronty, odmítnuté).
     */
    data class Povoleno(val zalozena: Boolean, val ceka: Int = 0, val neodesila: Int = 0) : PosudekVstupu
}

/** Podklady posudku nad otevřenou ostrou DB. */
internal class PodkladyVstupu(
    val pokladna: CtenaPokladna,
    val zdravi: ZdraviDb,
    val prodej: StavProdeje,
    /** `null` = nejde přečíst; jinak číslo otevřené rezervace, nebo prázdný řetězec. */
    val otevrenaQr: String?,
    val upozorneni: List<UpozorneniPriOtevreni>,
    val fronta: StavFronty,
)

/** Posudek nad otevřenou DB; pořadí: evidence → rozdělaný prodej → QR → fronta. */
internal fun posudVstup(p: PodkladyVstupu): PosudekVstupu {
    val qr = p.otevrenaQr
    return when {
        p.zdravi != ZdraviDb.OK || p.pokladna == CtenaPokladna.Nedostupna ->
            PosudekVstupu.Zakazano(ZakazVstupu.EvidenceNebezi)

        p.prodej is StavProdeje.Probiha || p.prodej is StavProdeje.Nejasny ->
            PosudekVstupu.Zakazano(ZakazVstupu.ProdejNejasny)

        qr == null -> PosudekVstupu.Zakazano(ZakazVstupu.QrNezjistena)

        qr.isNotEmpty() -> PosudekVstupu.Zakazano(ZakazVstupu.OtevrenaQr(qr))

        p.upozorneni.any(::jeNedoresenaQr) -> PosudekVstupu.Zakazano(ZakazVstupu.NedoresenaQr)

        p.pokladna == CtenaPokladna.Zadna -> PosudekVstupu.Povoleno(zalozena = false)

        else -> posudFrontu(p.fronta)
    }
}

private fun posudFrontu(f: StavFronty): PosudekVstupu {
    val zavrena = f.aktivni is AktivitaFronty.Neaktivni
    return when {
        // stav fronty není spočítaný: „nic nečeká“ by mohla být nepravda; zavřená fronta se už nespočítá
        !f.prepocteno && zavrena -> PosudekVstupu.Zakazano(ZakazVstupu.EvidenceNebezi)

        !f.prepocteno -> PosudekVstupu.Zjistuji

        zavrena || f.blokace.isNotEmpty() ->
            PosudekVstupu.Povoleno(zalozena = true, neodesila = f.odmitnute + f.cekajici)

        else -> PosudekVstupu.Povoleno(zalozena = true, ceka = f.cekajici, neodesila = f.odmitnute)
    }
}

private fun jeNedoresenaQr(u: UpozorneniPriOtevreni) =
    u is UpozorneniPriOtevreni.PropadlaQrPoRestartu || u is UpozorneniPriOtevreni.ZaplacenaQrPoObnove

data class VstupZkouskyUi(
    val posudek: PosudekVstupu = PosudekVstupu.Zjistuji,
    val souhlas: Boolean = false,
    val prace: Boolean = false,
    /** Otevření se nepovedlo (nikdy `OTEVRENA`). */
    val chyba: VysledekOtevreni? = null,
) {
    val lzeSpustit: Boolean get() = posudek is PosudekVstupu.Povoleno && souhlas && !prace
}

/**
 * Vstup do zkoušky (docs/45 kap. 3.5): posudek ostré evidence se sleduje průběžně a těsně před spuštěním se zjistí
 * znovu. Nic neukládá; zkoušku otevírá [PrepinacZkousky].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class VstupZkouskyViewModel(
    private val zdroj: ZdrojJadra,
    private val prodej: ProdejRelace,
    private val prepinac: PrepinacZkousky,
) : ViewModel() {
    private val stav = MutableStateFlow(VstupZkouskyUi())
    val ui: StateFlow<VstupZkouskyUi> = stav.asStateFlow()

    init {
        viewModelScope.launch { zmeny().mapLatest { posud() }.collect { p -> stav.update { it.copy(posudek = p) } } }
    }

    /** Cokoli, co může posudek změnit. */
    private fun zmeny(): Flow<Any?> = zdroj.stav.flatMapLatest { s ->
        val j = (s as? StavJadra.Otevreno)?.jadro
        if (j == null) {
            flowOf(Unit)
        } else {
            combine(j.fronta.stav, j.zdravi, j.upozorneni, prodej.stav, prodej.zmenaRezervace) { a -> a.toList() }
        }
    }

    private suspend fun posud(): PosudekVstupu = when (val s = zdroj.stav.value) {
        StavJadra.Neotevreno, StavJadra.Otevira -> PosudekVstupu.Zjistuji
        is StavJadra.ZadnaDb -> PosudekVstupu.Povoleno(zalozena = false)
        is StavJadra.Chyba -> PosudekVstupu.Zakazano(ZakazVstupu.EvidenceNebezi)
        is StavJadra.Otevreno -> posudOtevrenou(s.jadro)
    }

    private suspend fun posudOtevrenou(j: Jadro): PosudekVstupu {
        // rozdělaný prodej drží zámek operací: na rezervaci se při něm nečeká
        val prodejTed = prodej.stav.value
        val volno = prodejTed !is StavProdeje.Probiha && prodejTed !is StavProdeje.Nejasny
        val qr = if (volno) prodej.nactiRezervaci() else null
        return posudVstup(
            PodkladyVstupu(
                pokladna = j.pokladna(),
                zdravi = j.zdravi.value,
                prodej = prodej.stav.value,
                otevrenaQr = (qr as? ProdejVysledek.Ok)?.let { it.hodnota?.poradCis.orEmpty() },
                upozorneni = j.upozorneni.value,
                fronta = j.fronta.stav.value,
            ),
        )
    }

    fun souhlas(ano: Boolean) = stav.update { it.copy(souhlas = ano) }

    /** Návrat na obrazovku (např. z QR platby): posoudit znovu a zahodit starou chybu. */
    fun obnov() {
        viewModelScope.launch {
            val p = posud()
            stav.update { it.copy(posudek = p, chyba = null) }
        }
    }

    fun spust(kontext: Any?) {
        if (!stav.value.lzeSpustit) return
        stav.update { it.copy(prace = true, chyba = null) }
        viewModelScope.launch {
            try {
                val p = posud()
                stav.update { it.copy(posudek = p) }
                if (p !is PosudekVstupu.Povoleno) return@launch
                val v = prepinac.otevri(nova = true, kontext = kontext)
                stav.update { it.copy(chyba = v.takeIf { r -> r != VysledekOtevreni.OTEVRENA }) }
            } finally {
                stav.update { it.copy(prace = false) }
            }
        }
    }
}
