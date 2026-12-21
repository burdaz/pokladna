package cz.ok3nko.pokladna.zkouska

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.cas.StavCasu
import cz.ok3nko.pokladna.core.fronta.AktivitaFronty
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.jadro.CtenaPokladna
import cz.ok3nko.pokladna.jadro.Jadro
import cz.ok3nko.pokladna.jadro.KartaProdeje
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.StavProdeje
import cz.ok3nko.pokladna.jadro.VstupPripravenosti
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import cz.ok3nko.pokladna.jadro.cekajiciPres24h
import cz.ok3nko.pokladna.jadro.odesilaniStoji
import cz.ok3nko.pokladna.jadro.pripravenostProdeje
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
    val pokladna: CtenaPokladna,
    val zdravi: ZdraviDb,
    val prodej: StavProdeje,
    /** `null` = nejde přečíst; jinak číslo otevřené rezervace, nebo prázdný řetězec. */
    val otevrenaQr: String?,
    val upozorneni: List<UpozorneniPriOtevreni>,
    val fronta: StavFronty,
    val cas: StavCasu = StavCasu.NEOVERENO,
    val rozhodnutiZarizeniCeka: Boolean = false,
    /** Ostrá DB je PRODUKCE (odložené DB jsou pak kritické). */
    val produkce: Boolean = false,
)

/**
 * Posudek nad otevřenou DB; pořadí: evidence → rozdělaný prodej → QR → fronta. „Evidence neběží“ znamená totéž co
 * karta, která v ostré části zastaví prodej (`pripravenostProdeje`), a navíc zavřenou nebo chybnou frontu.
 */
internal fun posudVstup(p: PodkladyVstupu): PosudekVstupu {
    zakazVstupu(p)?.let { return PosudekVstupu.Zakazano(it) }
    return when {
        // pokladna ještě není, ale odložená PRODUKČNÍ DB může obsahovat neodeslané tržby
        p.pokladna == CtenaPokladna.Zadna ->
            PosudekVstupu.Povoleno(zalozena = false, odlozeneDb = p.produkce && p.upozorneni.any(::jeOdlozenaDb))

        // stav fronty není spočítaný: „nic nečeká“ by mohla být nepravda
        !p.fronta.prepocteno -> PosudekVstupu.Zjistuji

        kartaProdeje(p) != null -> PosudekVstupu.Zakazano(ZakazVstupu.EvidenceNebezi)

        else -> posudFrontu(p.fronta, odlozeneDb = p.produkce && p.upozorneni.any(::jeOdlozenaDb))
    }
}

private fun zakazVstupu(p: PodkladyVstupu): ZakazVstupu? {
    val qr = p.otevrenaQr
    return when {
        p.zdravi != ZdraviDb.OK || p.pokladna == CtenaPokladna.Nedostupna -> ZakazVstupu.EvidenceNebezi
        p.fronta.aktivni is AktivitaFronty.Neaktivni && p.pokladna != CtenaPokladna.Zadna -> ZakazVstupu.EvidenceNebezi
        p.prodej is StavProdeje.Probiha || p.prodej is StavProdeje.Nejasny -> ZakazVstupu.ProdejNejasny
        qr == null -> ZakazVstupu.QrNezjistena
        qr.isNotEmpty() -> ZakazVstupu.OtevrenaQr(qr)
        p.upozorneni.any(::jeNedoresenaQr) -> ZakazVstupu.NedoresenaQr
        else -> null
    }
}

private fun jeOdlozenaDb(u: UpozorneniPriOtevreni) = u is UpozorneniPriOtevreni.OdlozeneDb

private fun jeNedoresenaQr(u: UpozorneniPriOtevreni) =
    u is UpozorneniPriOtevreni.PropadlaQrPoRestartu || u is UpozorneniPriOtevreni.ZaplacenaQrPoObnove

private fun kartaProdeje(p: PodkladyVstupu): KartaProdeje? = pripravenostProdeje(
    VstupPripravenosti(
        zdravi = p.zdravi,
        rozhodnutiZarizeniCeka = p.rozhodnutiZarizeniCeka,
        upozorneni = p.upozorneni,
        cas = p.cas,
        fronta = p.fronta,
        pokladnaExistuje = true,
        produkce = p.produkce,
    ),
).karta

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
            combine(
                listOf(
                    j.fronta.stav,
                    j.zdravi,
                    j.upozorneni,
                    j.cas,
                    j.rozhodnutiZarizeni,
                    prodej.stav,
                    prodej.zmenaRezervace,
                ),
            ) { a -> a.toList() }
        }
    }

    /** `ZadnaDb` vzniká jen v PRODUKCI (playground si DB zakládá sám), odložené soubory tedy varují vždy. */
    private suspend fun posud(): PosudekVstupu = when (val s = zdroj.stav.value) {
        StavJadra.Neotevreno, StavJadra.Otevira -> PosudekVstupu.Zjistuji
        is StavJadra.ZadnaDb -> PosudekVstupu.Povoleno(zalozena = false, odlozeneDb = s.odlozene)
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
                cas = j.cas.value,
                rozhodnutiZarizeniCeka = j.rozhodnutiZarizeni.value != null,
                produkce = j.prostredi == EetEnvironment.PRODUKCE,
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
