package cz.ok3nko.pokladna.certifikat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.certifikat.DerCteni
import cz.ok3nko.eet.certifikat.KontrolaProstrediCertifikatu
import cz.ok3nko.eet.certifikat.MAX_DER_CA_B
import cz.ok3nko.eet.certifikat.MAX_DER_CERTIFIKATU_B
import cz.ok3nko.eet.certifikat.VarovaniCertifikatu
import cz.ok3nko.eet.certifikat.VerdiktProstredi
import cz.ok3nko.eet.certifikat.VysledekDer
import cz.ok3nko.eet.crypto.ChybaP12
import cz.ok3nko.eet.crypto.NactenyP12
import cz.ok3nko.eet.crypto.P12Import
import cz.ok3nko.eet.crypto.VysledekNacteni
import cz.ok3nko.eet.epochSecondsNow
import cz.ok3nko.pokladna.core.konfigurace.DuvodOdmitnutiImportu
import cz.ok3nko.pokladna.core.konfigurace.ImportVysledek
import cz.ok3nko.pokladna.core.konfigurace.StavKlice
import cz.ok3nko.pokladna.core.konfigurace.ZmenaCertifikatu
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

/** Údaje načteného certifikátu k zobrazení (jen UI, nikdy log). */
data class PopisCertifikatu(val eic: String?, val platnyDo: Long) {
    /** `toString` bez EIČ. */
    override fun toString(): String = "PopisCertifikatu(platnyDo=$platnyDo)"
}

/** Posouzení načteného `.p12`: [produkcni] = shoda s PRODUKCÍ (v debug se hned zavře). */
class PosudekP12(val produkcni: Boolean, val popis: PopisCertifikatu?)

/** Důvod neúspěchu, UI z něj skládá větu (docs/33 kap. 3.2, `31` kap. 7). */
enum class ChybaCertifikatu {
    P12_HESLO_NEBO_SOUBOR,
    P12_POSKOZENY,
    P12_PRILIS_VELKY,
    P12_BEZ_KLICE,
    P12_VICE_KLICU,
    P12_BEZ_CERTIFIKATU,
    P12_PLATFORMA,
    PRODUKCNI_V_DEBUG,
    VADNY_CERTIFIKAT,
    JINE_PROSTREDI,
    PROSLY,
    JESTE_NEPLATI,
    KLIC_NESOUHLASI,
    NEPOUZITELNY,
    KLIC_NEDOSTUPNY,
    ULOZENI_SELHALO,
    OVERENI_PODPISU,
    NEAKTUALNI,
    DB_NEDOSTUPNA,
    ZAVRENO,
    CHYBA,

    /** `.p12` se po 5 min zahodil z paměti (docs/31 kap. 5.1). */
    VYPRSELO,

    /** EIČ certifikátu se liší od EIČ už založené pokladny: nejdřív změnit údaje pokladny (docs/44 kap. 4). */
    JINE_EIC,
}

/** Platnost aktivního certifikátu podle hodin telefonu (jen zobrazení). */
enum class PlatnostCertifikatu { PLATI, BRZY_VYPRSI, VYPRSEL }

/** Aktivní certifikát v DB; zvlášť od [CertifikatUiState], kroky importu ho nepřepisují. */
sealed interface AktivniCertifikat {
    data object Nacita : AktivniCertifikat

    data object Zadny : AktivniCertifikat

    data object Nedostupny : AktivniCertifikat

    /** [klic]: je klíč certifikátu v tomto telefonu (po obnově ze zálohy na novém telefonu chybí). */
    data class Je(
        val eic: String?,
        val platnyOd: Long,
        val platnyDo: Long,
        val platnost: PlatnostCertifikatu,
        val klic: StavKlice = StavKlice.POUZITELNY,
    ) : AktivniCertifikat {
        /** `toString` bez EIČ. */
        override fun toString(): String = "Je(platnyDo=$platnyDo, $platnost)"
    }
}

/** Dialog potvrzení varování certifikátu (`VyzadujePotvrzeni`). */
data class DialogVarovaniCertifikatu(val varovani: Set<VarovaniCertifikatu>, val neodeslanychJinyEic: Int)

data class CertifikatUiState(
    val prace: Boolean = false,
    /** `.p12` načtený a čekající na uložení a aktivaci. */
    val nacteny: PopisCertifikatu? = null,
    val dialog: DialogVarovaniCertifikatu? = null,
    val chyba: ChybaCertifikatu? = null,
    /** Aktivace proběhla; [aktivovanoInfo] = informační poznámky (`BRZY_KONCI` apod.), [zmena] = co se změnilo. */
    val aktivovano: Boolean = false,
    val aktivovanoInfo: Set<VarovaniCertifikatu> = emptySet(),
    val zmena: ZmenaCertifikatu? = null,
    /** Dialog „Vyměnit certifikát?“; ve stavu, aby ho zavřelo i zahození `.p12` po 5 min. */
    val vymena: Boolean = false,
) {
    /** Běží uložení a aktivace (ne načítání `.p12`): nejde zrušit, obrazovku nejde opustit tlačítkem Zpět. */
    val uklada: Boolean get() = prace && nacteny != null
}

/**
 * ViewModel importu certifikátu (docs/33 kap. 3.2, `31` kap. 5–6). `NactenyP12` drží jen do aktivace, dalšího
 * načtení, 5 min nebo [onCleared]; zavírá se mimo hlavní vlákno ve scope, který přežije `onCleared`. Heslo ani
 * `.p12` se nikdy neukládá do `SavedStateHandle` ani stavu (heslo se po načtení vynuluje).
 */
@Suppress("TooManyFunctions") // akce importu (nacti, aktivuj, potvrdVarovani, zahod…) a jejich kroky pohromadě
class CertifikatViewModel internal constructor(
    private val zdroj: ZdrojJadra,
    private val jeLadici: Boolean,
    private val nactiP12: (ByteArray, CharArray) -> VysledekNacteni,
    private val posud: (NactenyP12, Boolean) -> PosudekP12,
    private val io: CoroutineDispatcher,
    private val zavri: (NactenyP12) -> Unit = { it.close() },
    private val platnostP12Ms: Long = PLATNOST_P12_MS,
    private val ted: () -> Long = ::epochSecondsNow,
) : ViewModel() {

    constructor(zdroj: ZdrojJadra, sestaveni: SestaveniInfo) :
        this(zdroj, sestaveni.jeLadici, P12Import::nacti, { p, ladici -> posudP12(p, ladici) }, Dispatchers.IO)

    private val _stav = MutableStateFlow(CertifikatUiState())
    val stav: StateFlow<CertifikatUiState> = _stav.asStateFlow()

    private val _aktivni = MutableStateFlow<AktivniCertifikat>(AktivniCertifikat.Nacita)
    val aktivni: StateFlow<AktivniCertifikat> = _aktivni.asStateFlow()
    private var cteniAktivniho: Job? = null

    private var cekajici: NactenyP12? = null
    private var potvrzena: Set<VarovaniCertifikatu> = emptySet()
    private var casovac: Job? = null
    private var prace: Job? = null
    private val uklid = CoroutineScope(io + SupervisorJob())

    /** Test: ViewModel drží načtený `.p12`. */
    internal val drziP12: Boolean get() = cekajici != null

    /** Načte `.p12`; [heslo] se vždy vynuluje. */
    fun nacti(soubor: ByteArray, heslo: CharArray) {
        if (_stav.value.prace) {
            heslo.fill('\u0000')
            return
        }
        zavriCekajici()
        potvrzena = emptySet()
        _stav.value = CertifikatUiState(prace = true)
        prace = viewModelScope.launch {
            // Na IO jen načtení a posouzení (NonCancellable); výsledek se uloží do držáku ještě uvnitř bloku, takže
            // ho `finally` zavře i když zrušení dorazí při návratu z `withContext`. Převzetí je na hlavním vlákně.
            val drzak = Drzak()
            try {
                withContext(io + NonCancellable) { drzak.vysledek = nactiAPosud(soubor, heslo) }
                prevezmi(requireNotNull(drzak.vysledek))
                drzak.vysledek = null
            } finally {
                heslo.fill('\u0000')
                // nepřevzato (zrušení, výjimka) → `.p12` se zavře
                (drzak.vysledek as? Vysledek.Nacteno)?.let { zavriNaPozadi(it.p12) }
            }
        }
    }

    private class Drzak {
        @kotlin.concurrent.Volatile
        var vysledek: Vysledek? = null
    }

    /** Běží na IO: načte `.p12` a posoudí ho (v debug se produkční `.p12` hned zavře). */
    private fun nactiAPosud(soubor: ByteArray, heslo: CharArray): Vysledek = when (val v = nactiP12(soubor, heslo)) {
        is VysledekNacteni.Chyba -> Vysledek.Chyba(chybaP12(v.druh))

        is VysledekNacteni.Ok -> {
            val p = posudNeboZavri(v.p12)
            if (p.produkcni && jeLadici) {
                zavri(v.p12)
                Vysledek.Chyba(ChybaCertifikatu.PRODUKCNI_V_DEBUG)
            } else {
                Vysledek.Nacteno(v.p12, p.popis)
            }
        }
    }

    /** Uloží klíč a aktivuje certifikát; varování, která obsluha už potvrdila, se při opakování sjednocují. */
    @Suppress("ReturnCount") // chráněné předčasné návraty (nic načteno / jádro neběží / práce běží)
    fun aktivuj() {
        val p12 = cekajici ?: return
        val j = (zdroj.stav.value as? StavJadra.Otevreno)?.jadro ?: return _stav.update {
            it.copy(chyba = ChybaCertifikatu.DB_NEDOSTUPNA, dialog = null, vymena = false)
        }
        if (_stav.value.prace) return
        // během importu se `.p12` nesmí zavřít časovačem (znovu se spustí po výsledku, který `.p12` ponechá)
        casovac?.cancel()
        casovac = null
        _stav.update { it.copy(prace = true, chyba = null, dialog = null, vymena = false) }
        prace = viewModelScope.launch {
            val v = try {
                // potvrzená výměna se po odchodu z obrazovky (gesto zpět na iOS) dokončí, ne přeruší v půlce
                withContext(NonCancellable) { j.certifikaty.importuj(p12, potvrzena) }
                    // bez změny dispečeru `withContext` zrušení sám nevyhodí; časovač už by `.p12` nezavřel
                    .also { currentCoroutineContext().ensureActive() }
            } catch (e: CancellationException) {
                // obrazovka mezitím skončila: `.p12` zavírá až dokončený import (viz [onCleared])
                zavriCekajici()
                throw e
            } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
                ImportVysledek.Chyba(e::class.simpleName ?: "Vyjimka")
            }
            zpracuj(v)
            // po každém výsledku skutečný stav z DB (i po nejistém commitu, docs/44 kap. 3)
            nactiAktivni()
        }
    }

    /**
     * „Vyměnit certifikát“: s aktivním certifikátem (i když ho nejde přečíst) jen otevře dialog [CertifikatUiState.vymena],
     * bez aktivního rovnou uloží. Nečitelný certifikát se ohlásí hned, dialog by neměl co ukázat.
     */
    fun vymen() {
        val s = _stav.value
        val popis = s.nacteny
        when {
            s.prace || cekajici == null || popis == null -> Unit
            popis.platnyDo == 0L -> konecSChybou(ChybaCertifikatu.VADNY_CERTIFIKAT)
            _aktivni.value == AktivniCertifikat.Zadny -> aktivuj()
            else -> _stav.update { it.copy(vymena = true, chyba = null) }
        }
    }

    /** Obsluha potvrdila dialog výměny. */
    fun potvrdVymenu() {
        if (_stav.value.vymena) aktivuj()
    }

    /** Obsluha odchází opravit údaje pokladny: hláška o jiném EIČ po návratu už neplatí. */
    fun zapomenJineEic() {
        _stav.update { if (it.chyba == ChybaCertifikatu.JINE_EIC) it.copy(chyba = null) else it }
    }

    /** Načte aktivní certifikát z DB; volá se při každém zobrazení obrazovky a po každém výsledku importu. */
    fun nactiAktivni() {
        cteniAktivniho?.cancel()
        cteniAktivniho = viewModelScope.launch {
            // obnova procesu otevře obrazovku dřív než DB: počkat, ne hlásit chybu čtení
            val s = zdroj.stav.first { it != StavJadra.Neotevreno && it != StavJadra.Otevira }
            val jadro = (s as? StavJadra.Otevreno)?.jadro
            _aktivni.value = when (val v = jadro?.certifikaty?.aktivni()) {
                is ProdejVysledek.Ok -> v.hodnota?.let {
                    val platnost = platnost(it.platnyDo, ted())
                    AktivniCertifikat.Je(it.eic, it.platnyOd, it.platnyDo, platnost, jadro.stavKlice())
                } ?: AktivniCertifikat.Zadny

                else -> AktivniCertifikat.Nedostupny
            }
        }
    }

    /**
     * Jiné EIČ než u založené pokladny se nepotvrzuje (docs/44 kap. 4, Q1 A); `core` varování bez pokladny nevydá,
     * první nastavení se tedy nezastaví. K potvrzení zůstává certifikát bez EIČ v CN a certifikát se stejným EIČ,
     * jaké má aktivní: po změně EIČ jím poplatník smí podepisovat, dokud nemá nový (docs/02 kap. 2.3), a ztracený
     * klíč musí jít obnovit.
     */
    private fun zakazatJineEic(varovani: Set<VarovaniCertifikatu>): Boolean {
        val eic = _stav.value.nacteny?.eic ?: return false
        return VarovaniCertifikatu.EIC_JINY_NEZ_POKLADNA in varovani &&
            eic != (_aktivni.value as? AktivniCertifikat.Je)?.eic
    }

    /** Obsluha potvrdila varování z dialogu; import se opakuje s jejich sjednocením. */
    fun potvrdVarovani() {
        val d = _stav.value.dialog ?: return
        potvrzena = potvrzena + d.varovani
        aktivuj()
    }

    fun zrusDialog() {
        _stav.update { it.copy(dialog = null, vymena = false) }
    }

    /** Zahodí načtený `.p12` (Přeskočit, zpět); během načítání nebo importu se ignoruje (zavře ho dokončení práce). */
    fun zahod() {
        if (_stav.value.prace) return
        zavriCekajici()
        _stav.value = CertifikatUiState()
    }

    override fun onCleared() {
        // běžící import `.p12` ještě potřebuje; zavře ho sám po dokončení
        if (!_stav.value.uklada) zavriCekajici()
        super.onCleared()
    }

    // --- kroky ---

    private sealed interface Vysledek {
        class Chyba(val chyba: ChybaCertifikatu) : Vysledek

        class Nacteno(val p12: NactenyP12, val popis: PopisCertifikatu?) : Vysledek
    }

    private fun posudNeboZavri(p: NactenyP12): PosudekP12 = try {
        posud(p, jeLadici)
    } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
        // pojistka: klíč v paměti nesmí zůstat bez vlastníka
        zavri(p)
        throw e
    }

    /** Jen na hlavním vlákně (volající nezrušen – zrušení řeší `finally` v [nacti]). */
    private fun prevezmi(v: Vysledek) {
        when (v) {
            is Vysledek.Chyba -> _stav.value = CertifikatUiState(chyba = v.chyba)

            is Vysledek.Nacteno -> {
                cekajici = v.p12
                _stav.value = CertifikatUiState(nacteny = v.popis ?: PopisCertifikatu(null, 0))
                spustCasovac()
            }
        }
    }

    /** Za 5 min se `.p12` zahodí z paměti (docs/31 kap. 5.1). */
    private fun spustCasovac() {
        casovac?.cancel()
        casovac = viewModelScope.launch {
            delay(platnostP12Ms)
            zavriCekajici()
            _stav.value = CertifikatUiState(chyba = ChybaCertifikatu.VYPRSELO)
        }
    }

    private fun zpracuj(v: ImportVysledek) {
        when (v) {
            is ImportVysledek.Aktivovan -> {
                zavriCekajici()
                _stav.value = CertifikatUiState(aktivovano = true, aktivovanoInfo = v.info, zmena = v.zmena)
            }

            is ImportVysledek.VyzadujePotvrzeni -> if (zakazatJineEic(v.varovani)) {
                konecSChybou(ChybaCertifikatu.JINE_EIC)
            } else {
                spustCasovac()
                _stav.update {
                    it.copy(prace = false, dialog = DialogVarovaniCertifikatu(v.varovani, v.neodeslanychJinyEic))
                }
            }

            is ImportVysledek.Odmitnut -> {
                zavriCekajici()
                _stav.value = CertifikatUiState(chyba = duvod(v.duvod))
            }

            is ImportVysledek.KlicNedostupny -> chybaSOpakovanim(ChybaCertifikatu.KLIC_NEDOSTUPNY)

            is ImportVysledek.UlozeniSelhalo -> chybaSOpakovanim(ChybaCertifikatu.ULOZENI_SELHALO)

            ImportVysledek.OvereniPodpisuSelhalo -> chybaSOpakovanim(ChybaCertifikatu.OVERENI_PODPISU)

            is ImportVysledek.DbNedostupna -> chybaSOpakovanim(ChybaCertifikatu.DB_NEDOSTUPNA)

            is ImportVysledek.Chyba -> chybaSOpakovanim(ChybaCertifikatu.CHYBA)

            ImportVysledek.Neaktualni -> konecSChybou(ChybaCertifikatu.NEAKTUALNI)

            ImportVysledek.Zavreno -> konecSChybou(ChybaCertifikatu.ZAVRENO)
        }
    }

    /** Dočasná chyba: `.p12` zůstává pro nový pokus (do vypršení 5 min). */
    private fun chybaSOpakovanim(c: ChybaCertifikatu) {
        spustCasovac()
        _stav.update { it.copy(prace = false, chyba = c) }
    }

    private fun konecSChybou(c: ChybaCertifikatu) {
        zavriCekajici()
        _stav.value = CertifikatUiState(chyba = c)
    }

    /** Zavře `.p12` mimo hlavní vlákno; scope [uklid] přežije `onCleared`. */
    private fun zavriNaPozadi(p: NactenyP12) {
        uklid.launch { zavri(p) }
    }

    private fun zavriCekajici() {
        casovac?.cancel()
        casovac = null
        cekajici?.let { zavriNaPozadi(it) }
        cekajici = null
    }

    internal companion object {
        /** `NactenyP12` se zahodí nejpozději za 5 min (docs/31 kap. 5.1). */
        const val PLATNOST_P12_MS = 5 * 60 * 1_000L

        /** „Brzy vyprší“: 21 dní před koncem platnosti, stejně jako `BRZY_KONCI` v `core` (docs/31 kap. 12 [D]). */
        const val BRZY_VYPRSI_S = 21L * 86_400

        fun platnost(platnyDo: Long, ted: Long): PlatnostCertifikatu = when {
            platnyDo <= ted -> PlatnostCertifikatu.VYPRSEL
            platnyDo < ted + BRZY_VYPRSI_S -> PlatnostCertifikatu.BRZY_VYPRSI
            else -> PlatnostCertifikatu.PLATI
        }

        fun chybaP12(d: ChybaP12): ChybaCertifikatu = when (d) {
            ChybaP12.PRILIS_VELKY -> ChybaCertifikatu.P12_PRILIS_VELKY
            ChybaP12.HESLO_NEBO_SOUBOR -> ChybaCertifikatu.P12_HESLO_NEBO_SOUBOR
            ChybaP12.POSKOZENY -> ChybaCertifikatu.P12_POSKOZENY
            ChybaP12.BEZ_KLICE -> ChybaCertifikatu.P12_BEZ_KLICE
            ChybaP12.VICE_KLICU -> ChybaCertifikatu.P12_VICE_KLICU
            ChybaP12.BEZ_CERTIFIKATU -> ChybaCertifikatu.P12_BEZ_CERTIFIKATU
            ChybaP12.PLATFORMA -> ChybaCertifikatu.P12_PLATFORMA
        }

        fun duvod(d: DuvodOdmitnutiImportu): ChybaCertifikatu = when (d) {
            is DuvodOdmitnutiImportu.Parser -> ChybaCertifikatu.VADNY_CERTIFIKAT

            is DuvodOdmitnutiImportu.Prostredi -> ChybaCertifikatu.JINE_PROSTREDI

            DuvodOdmitnutiImportu.Prosly -> ChybaCertifikatu.PROSLY

            DuvodOdmitnutiImportu.JesteNeplati -> ChybaCertifikatu.JESTE_NEPLATI

            DuvodOdmitnutiImportu.ParNesouhlasi, DuvodOdmitnutiImportu.KlicNesouhlasi ->
                ChybaCertifikatu.KLIC_NESOUHLASI

            DuvodOdmitnutiImportu.KolizeAliasu, DuvodOdmitnutiImportu.PrilisMnohoCertifikatu ->
                ChybaCertifikatu.NEPOUZITELNY
        }

        /**
         * Posouzení načteného `.p12`: popis (EIČ, platnost) pro UI a v debug shoda s PRODUKCÍ (N-4; produkční
         * `.p12` se pak hned zavře a popis se nevrací). Chyba parseru → bez popisu (import ji ohlásí sám).
         */
        @Suppress("ReturnCount") // vadný leaf / produkční shoda / popis
        fun posudP12(p: NactenyP12, jeLadici: Boolean): PosudekP12 {
            val leaf = (DerCteni.certifikat(p.certifikatDer, MAX_DER_CERTIFIKATU_B) as? VysledekDer.Ok)?.udaje
                ?: return PosudekP12(false, null)
            if (jeLadici) {
                val retezec = p.ostatniDer.mapNotNull {
                    (DerCteni.certifikat(it, MAX_DER_CA_B) as? VysledekDer.Ok)?.udaje
                }
                val prod = KontrolaProstrediCertifikatu.vyhodnot(leaf, retezec, EetEnvironment.PRODUKCE)
                if (prod is VerdiktProstredi.Shoda) return PosudekP12(true, null)
            }
            return PosudekP12(false, PopisCertifikatu(leaf.eic, leaf.platnyDo))
        }
    }
}
