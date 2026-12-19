package cz.ok3nko.pokladna.overeni

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.ok3nko.eet.api.DuvodNedoruceni
import cz.ok3nko.pokladna.core.overeni.VysledekOvereniSpojeni
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/** Druh výsledku testu spojení pro UI (docs/36 kap. 2.5, U10b); text skládá UI z resources. */
enum class DruhTestu {
    /** `Ok` bez varování 1 a 6: „spojení navázáno“, ne „ověřeno FS“ (chybu 0 FS nepodepisuje). */
    SPOJENI_NAVAZANO,

    /** `Ok` s jiným varováním než 1 a 6 (kódy v [VysledekTestu.kody]). */
    SPOJENI_S_VAROVANIM,

    /** Varování 1: EIČ pokladny ≠ EIČ certifikátu → oprava údajů pokladny nebo certifikátu. */
    NASTAVENI_EIC,

    /** Varování 6: `id_jednotky` → oprava údajů pokladny. */
    NASTAVENI_JEDNOTKA,

    /** Varování 1 i 6. */
    NASTAVENI_EIC_A_JEDNOTKA,

    /** `Ok` s varováním 4 nebo 5 (čas tržby): zkontrolovat datum a čas telefonu; není to zelené „v pořádku“. */
    CAS_VAROVANI,

    /** `Odmitnuto(4)`: neplatný podpis zprávy → certifikát a klíč. */
    CERTIFIKAT_KLIC,

    /** `Odmitnuto(6)`: EIČ → Údaje pokladny / certifikát. */
    ODMITNUTO_EIC,
    ODMITNUTO,
    ODMITNUTO_BEZ_KODU,
    DOCASNA_CHYBA,
    SIT,
    TIMEOUT,
    NEDORUCENO,

    /** Brána B-2 zavřená (PRODUKCE); od fáze 5 otevřená, `core` `Zavreno` nevrací. */
    ZAVRENO,
    NEPOVOLENO,
    ODESILAC_NEDOSTUPNY,
    NENAKONFIGUROVANO,
    CERTIFIKAT_CHYBI,
    CERTIFIKAT_NEPOUZITELNY,
    LOKALNI_CHYBA,
    NEPLATNA_ODPOVED,
    PROSTREDI_NESEDI,
    DB_NEDOSTUPNA,
    CHYBA,
}

/** Výsledek bez textů FS: [kody] = kódy varování (jen `SPOJENI_S_VAROVANIM`), [kod] = kód odmítnutí. */
data class VysledekTestu(val druh: DruhTestu, val kod: Int? = null, val kody: List<Int> = emptyList()) {
    /** Chyba nastavení s odkazem na Údaje pokladny / certifikát (varování 1 a 6, kód 4). */
    val odkazUdaje: Boolean
        get() = druh == DruhTestu.NASTAVENI_EIC || druh == DruhTestu.NASTAVENI_JEDNOTKA ||
            druh == DruhTestu.NASTAVENI_EIC_A_JEDNOTKA || druh == DruhTestu.NENAKONFIGUROVANO ||
            druh == DruhTestu.ODMITNUTO_EIC

    val odkazCertifikat: Boolean
        get() = druh == DruhTestu.NASTAVENI_EIC || druh == DruhTestu.NASTAVENI_EIC_A_JEDNOTKA ||
            druh == DruhTestu.CERTIFIKAT_KLIC || druh == DruhTestu.CERTIFIKAT_CHYBI ||
            druh == DruhTestu.CERTIFIKAT_NEPOUZITELNY || druh == DruhTestu.LOKALNI_CHYBA ||
            druh == DruhTestu.ODMITNUTO_EIC

    /** Kódy varování už jsou v hlavním textu výsledku (jinak se ukážou zvlášť). */
    val kodyVTextu: Boolean get() = druh == DruhTestu.SPOJENI_S_VAROVANIM || druh == DruhTestu.CAS_VAROVANI

    /** Zeleně jen „spojení navázáno“ (i s jiným varováním než 1, 4, 5, 6); zavřená brána je informace. */
    val uspech: Boolean get() = druh == DruhTestu.SPOJENI_NAVAZANO || druh == DruhTestu.SPOJENI_S_VAROVANIM
}

sealed interface StavTestu {
    data object Nespusteno : StavTestu

    /** Test běží: tlačítko je zakázané (jeden test najednou). */
    data object Bezi : StavTestu

    data class Hotovo(val vysledek: VysledekTestu) : StavTestu
}

/**
 * ViewModel testu spojení ověřovacím módem (`core.overeni.overSpojeni()`): krok onboardingu a řádek v Nastavení.
 * Doménu nerozhoduje – jen mapuje výsledek `core` na [DruhTestu]. Při zavřené bráně B-2 by v PRODUKCI přišlo
 * `Zavreno`, což onboarding neblokuje; od fáze 5 test v PRODUKCI volá `eet`.
 */
class TestSpojeniViewModel(private val zdroj: ZdrojJadra) : ViewModel() {
    private val _stav = MutableStateFlow<StavTestu>(StavTestu.Nespusteno)
    val stav: StateFlow<StavTestu> = _stav.asStateFlow()

    /**
     * Návrat na obrazovku (např. po opravě údajů nebo certifikátu): starý výsledek přestal platit → „neotestováno“.
     * Test se sám nespouští (posílá zprávu do FS) a běžící test se nepřerušuje.
     */
    fun vynuluj() {
        _stav.update { if (it is StavTestu.Hotovo) StavTestu.Nespusteno else it }
    }

    private var oprava = false

    /** Odchod na údaje pokladny nebo certifikát: výsledek testu po návratu už neplatí. */
    fun odchodNaOpravu() {
        oprava = true
        vynuluj()
    }

    /**
     * Návrat na obrazovku (`ON_RESUME`). Zahodí jen výsledek z doby před opravou (i test, který doběhl mezitím);
     * systémový dialog oprávnění nebo přepnutí aplikace platný výsledek nesmaže (docs/44 kap. 6).
     */
    fun poNavratu() {
        if (oprava) vynuluj()
        oprava = false
    }

    fun otestuj() {
        if (_stav.value == StavTestu.Bezi) return
        val j = (zdroj.stav.value as? StavJadra.Otevreno)?.jadro
        if (j == null) {
            _stav.value = StavTestu.Hotovo(VysledekTestu(DruhTestu.DB_NEDOSTUPNA))
            return
        }
        _stav.value = StavTestu.Bezi
        viewModelScope.launch {
            val v = try {
                mapuj(j.overeni.overSpojeni())
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
                VysledekTestu(DruhTestu.CHYBA)
            }
            _stav.value = StavTestu.Hotovo(v)
        }
    }

    @Suppress("CyclomaticComplexMethod") // vyčerpávající mapování `VysledekOvereniSpojeni`
    internal fun mapuj(v: VysledekOvereniSpojeni): VysledekTestu = when (v) {
        is VysledekOvereniSpojeni.Ok -> mapujOk(v)

        VysledekOvereniSpojeni.Zavreno -> VysledekTestu(DruhTestu.ZAVRENO)

        VysledekOvereniSpojeni.Nepovoleno -> VysledekTestu(DruhTestu.NEPOVOLENO)

        VysledekOvereniSpojeni.OdesilacNedostupny -> VysledekTestu(DruhTestu.ODESILAC_NEDOSTUPNY)

        VysledekOvereniSpojeni.Nenakonfigurovano -> VysledekTestu(DruhTestu.NENAKONFIGUROVANO)

        VysledekOvereniSpojeni.CertifikatChybi -> VysledekTestu(DruhTestu.CERTIFIKAT_CHYBI)

        is VysledekOvereniSpojeni.CertifikatNepouzitelny -> VysledekTestu(DruhTestu.CERTIFIKAT_NEPOUZITELNY)

        is VysledekOvereniSpojeni.LokalniChyba -> VysledekTestu(DruhTestu.LOKALNI_CHYBA)

        is VysledekOvereniSpojeni.Odmitnuto -> when (v.kod) {
            KOD_PODPIS -> VysledekTestu(DruhTestu.CERTIFIKAT_KLIC, v.kod)
            KOD_EIC_CHYBA -> VysledekTestu(DruhTestu.ODMITNUTO_EIC, v.kod)
            null -> VysledekTestu(DruhTestu.ODMITNUTO_BEZ_KODU)
            else -> VysledekTestu(DruhTestu.ODMITNUTO, v.kod)
        }

        is VysledekOvereniSpojeni.DocasnaChyba -> VysledekTestu(DruhTestu.DOCASNA_CHYBA, v.kod)

        is VysledekOvereniSpojeni.Nedoruceno -> VysledekTestu(
            when (v.duvod) {
                DuvodNedoruceni.TIMEOUT -> DruhTestu.TIMEOUT
                DuvodNedoruceni.SIT -> DruhTestu.SIT
                else -> DruhTestu.NEDORUCENO
            },
        )

        VysledekOvereniSpojeni.NeplatnaOdpoved -> VysledekTestu(DruhTestu.NEPLATNA_ODPOVED)

        VysledekOvereniSpojeni.ProstrediNesedi -> VysledekTestu(DruhTestu.PROSTREDI_NESEDI)

        is VysledekOvereniSpojeni.DbNedostupna -> VysledekTestu(DruhTestu.DB_NEDOSTUPNA)

        is VysledekOvereniSpojeni.Chyba -> VysledekTestu(DruhTestu.CHYBA)
    }

    /** Varování 1 (EIČ) a 6 (`id_jednotky`) jsou chyba nastavení, ne „OK“; jiná varování jen informace. */
    private fun mapujOk(v: VysledekOvereniSpojeni.Ok): VysledekTestu {
        val eic = KOD_EIC in v.varovani
        val jednotka = KOD_JEDNOTKA in v.varovani
        val ostatni = v.varovani.filter { it != KOD_EIC && it != KOD_JEDNOTKA }.distinct()
        // ostatní kódy se neztrácejí: [VysledekTestu.kody] nesou i chyby nastavení a varování o čase
        return when {
            eic && jednotka -> VysledekTestu(DruhTestu.NASTAVENI_EIC_A_JEDNOTKA, kody = ostatni)

            eic -> VysledekTestu(DruhTestu.NASTAVENI_EIC, kody = ostatni)

            jednotka -> VysledekTestu(DruhTestu.NASTAVENI_JEDNOTKA, kody = ostatni)

            ostatni.any { it == KOD_CAS_NAPRED || it == KOD_CAS_MIN_DATUM } ->
                VysledekTestu(DruhTestu.CAS_VAROVANI, kody = ostatni)

            ostatni.isNotEmpty() -> VysledekTestu(DruhTestu.SPOJENI_S_VAROVANIM, kody = ostatni)

            else -> VysledekTestu(DruhTestu.SPOJENI_NAVAZANO)
        }
    }

    private companion object {
        /** Kód varování FS: DIČ poplatníka ≠ certifikát (docs/17). */
        const val KOD_EIC = 1

        /** Kód varování FS: id provozovny (`id_jednotky`). */
        const val KOD_JEDNOTKA = 6

        /** Chyba 4: neplatný podpis zprávy. */
        const val KOD_PODPIS = 4

        /** Chyba 6: EIČ (blokace `EIC`, docs/17). */
        const val KOD_EIC_CHYBA = 6

        /** Varování 4: `dat_trzby` v budoucnosti (hodiny napřed); 5: tržba před minimálním datem. */
        const val KOD_CAS_NAPRED = 4
        const val KOD_CAS_MIN_DATUM = 5
    }
}
