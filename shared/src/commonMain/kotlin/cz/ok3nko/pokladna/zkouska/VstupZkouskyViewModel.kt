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
import cz.ok3nko.pokladna.jadro.cekajiciPres24h
import cz.ok3nko.pokladna.jadro.odesilaniStoji
import cz.ok3nko.pokladna.pozadi.StavPozadi
import cz.ok3nko.pokladna.pozadi.StavPozadiPlatformy
import cz.ok3nko.pokladna.pozadi.StavPozadiVzdyDostupne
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
     * ostré tržby, které se neodesílají nebo čekají příliš dlouho (viz `posudFrontu`).
     */
    data class Povoleno(
        val zalozena: Boolean,
        val ceka: Int = 0,
        val neodesila: Int = 0,
        /** PRODUKCE s odloženou DB: může obsahovat neodeslané tržby, které se zatím neodesílají. */
        val odlozeneDb: Boolean = false,
    ) : PosudekVstupu {
        /** Ostrá evidence má problém, o kterém musí obsluha vědět před zkouškou ([Stav EET] / [Přesto vyzkoušet]). */
        val varovat: Boolean get() = neodesila > 0 || odlozeneDb
    }
}

/** Podklady posudku nad otevřenou ostrou DB. */
internal class PodkladyVstupu(
    val ostra: PodkladyOstre,
    val prodej: StavProdeje,
    /** `null` = nejde přečíst; jinak číslo otevřené rezervace, nebo prázdný řetězec. */
    val otevrenaQr: String?,
)

/**
 * Posudek nad otevřenou DB; pořadí: evidence → rozdělaný prodej → QR → fronta. „Evidence neběží“ znamená totéž co
 * karta, která v ostré části zastaví prodej (`pripravenostProdeje`), a navíc zavřenou nebo chybnou frontu.
 */
internal fun posudVstup(p: PodkladyVstupu): PosudekVstupu {
    zakazVstupu(p)?.let { return PosudekVstupu.Zakazano(it) }
    val o = p.ostra
    return when {
        // pokladna ještě není, ale odložená PRODUKČNÍ DB může obsahovat neodeslané tržby
        o.pokladna == CtenaPokladna.Zadna -> PosudekVstupu.Povoleno(zalozena = false, odlozeneDb = o.odlozeneDb)

        // stav fronty není spočítaný: „nic nečeká“ by mohla být nepravda
        !o.fronta.prepocteno -> PosudekVstupu.Zjistuji

        o.karta != null -> PosudekVstupu.Zakazano(ZakazVstupu.EvidenceNebezi)

        else -> posudFrontu(o.fronta, o.odlozeneDb)
    }
}

private fun zakazVstupu(p: PodkladyVstupu): ZakazVstupu? {
    val o = p.ostra
    val qr = p.otevrenaQr
    return when {
        o.zdravi != ZdraviDb.OK || o.pokladna == CtenaPokladna.Nedostupna -> ZakazVstupu.EvidenceNebezi
        o.fronta.aktivni is AktivitaFronty.Neaktivni && o.pokladna != CtenaPokladna.Zadna -> ZakazVstupu.EvidenceNebezi
        p.prodej is StavProdeje.Probiha || p.prodej is StavProdeje.Nejasny -> ZakazVstupu.ProdejNejasny
        qr == null -> ZakazVstupu.QrNezjistena
        qr.isNotEmpty() -> ZakazVstupu.OtevrenaQr(qr)
        o.upozorneni.any(::jeNedoresenaQr) -> ZakazVstupu.NedoresenaQr
        else -> null
    }
}

private fun jeNedoresenaQr(u: UpozorneniPriOtevreni) =
    u is UpozorneniPriOtevreni.PropadlaQrPoRestartu || u is UpozorneniPriOtevreni.ZaplacenaQrPoObnove

/**
 * Čekající tržby, které se dál odesílají, zkoušku nebrzdí. Varuje se před každou, na kterou upozorňuje i ostrý Prodej:
 * blokace nebo zavřená fronta (pak všechny čekající), odmítnuté, čekající přes 24 h, opakovaný kód 8 a čas
 * v budoucnosti.
 */
private fun posudFrontu(f: StavFronty, odlozeneDb: Boolean): PosudekVstupu {
    val stoji = f.odesilaniStoji()
    val problem = f.odmitnute + if (stoji) f.cekajici else maxOf(f.cekajiciPres24h(), f.opakovana8, f.vBudoucnosti)
    return PosudekVstupu.Povoleno(
        zalozena = true,
        ceka = if (stoji) 0 else f.cekajici,
        neodesila = problem,
        odlozeneDb = odlozeneDb,
    )
}

data class VstupZkouskyUi(
    val posudek: PosudekVstupu = PosudekVstupu.Zjistuji,
    val souhlas: Boolean = false,
    val prace: Boolean = false,
    /** Otevření se nepovedlo (nikdy `OTEVRENA`). */
    val chyba: VysledekOtevreni? = null,
    /** Zkouška poběží ve stejném procesu (iPhone): ostré tržby se odesílají hlavně s otevřenou aplikací. */
    val vProcesu: Boolean = false,
    /** Systém práci na pozadí omezuje (iPhone). */
    val pozadiOmezene: Boolean = false,
) {
    val lzeSpustit: Boolean get() = posudek is PosudekVstupu.Povoleno && souhlas && !prace
}

/**
 * Vstup do zkoušky (docs/45 kap. 3.5): posudek ostré evidence se sleduje průběžně a těsně před spuštěním se zjistí
 * znovu. Nic neukládá; zkoušku otevírá [PrepinacZkousky].
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class VstupZkouskyViewModel(
    private val zdroj: ZdrojJadra,
    private val prodej: ProdejRelace,
    private val prepinac: PrepinacZkousky,
    private val soubory: SouboryProdukce,
    pozadi: StavPozadiPlatformy = StavPozadiVzdyDostupne,
    vProcesu: Boolean = false,
) : ViewModel() {
    private val stav = MutableStateFlow(VstupZkouskyUi(vProcesu = vProcesu))
    val ui: StateFlow<VstupZkouskyUi> = stav.asStateFlow()

    init {
        viewModelScope.launch { zmeny().mapLatest { posud() }.collect { p -> stav.update { it.copy(posudek = p) } } }
        viewModelScope.launch {
            pozadi.stav.collect { p -> stav.update { it.copy(pozadiOmezene = p == StavPozadi.OMEZENE) } }
        }
    }

    /** Cokoli, co může posudek změnit. */
    private fun zmeny(): Flow<Any?> = zdroj.stav.flatMapLatest { s ->
        val j = (s as? StavJadra.Otevreno)?.jadro
        if (j == null) {
            flowOf(Unit)
        } else {
            combine(j.zmenyOstre() + listOf(prodej.stav, prodej.zmenaRezervace)) { a -> a.toList() }
        }
    }

    /** `ZadnaDb` vzniká jen v PRODUKCI (playground si DB zakládá sám), odložené soubory tedy varují vždy. */
    private suspend fun posud(): PosudekVstupu = when (val s = zdroj.stav.value) {
        StavJadra.Neotevreno, StavJadra.Otevira -> PosudekVstupu.Zjistuji

        is StavJadra.ZadnaDb -> PosudekVstupu.Povoleno(zalozena = false, odlozeneDb = s.odlozene)

        // iPhone bez ostrého provozu: není co vyřešit ani co nahradit (docs/56 kap. 6.1)
        is StavJadra.Chyba ->
            if (s.ostryProvozNeni(soubory)) {
                PosudekVstupu.Povoleno(zalozena = false)
            } else {
                PosudekVstupu.Zakazano(ZakazVstupu.EvidenceNebezi)
            }

        is StavJadra.Otevreno -> posudOtevrenou(s.jadro)
    }

    private suspend fun posudOtevrenou(j: Jadro): PosudekVstupu {
        // rozdělaný prodej drží zámek operací: na rezervaci se při něm nečeká
        val prodejTed = prodej.stav.value
        val volno = prodejTed !is StavProdeje.Probiha && prodejTed !is StavProdeje.Nejasny
        val qr = if (volno) prodej.nactiRezervaci() else null
        return posudVstup(
            PodkladyVstupu(
                ostra = j.podkladyOstre(),
                prodej = prodej.stav.value,
                otevrenaQr = (qr as? ProdejVysledek.Ok)?.let { it.hodnota?.poradCis.orEmpty() },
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
