package cz.ok3nko.pokladna.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.ok3nko.pokladna.core.OdpovediOnboardingu
import cz.ok3nko.pokladna.core.RucniVylouceni
import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.core.VarovaniUdaju
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.jadro.CtenaPokladna
import cz.ok3nko.pokladna.jadro.Jadro
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.VolbaZ
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import cz.ok3nko.pokladna.pozadi.RelacePokladny
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlin.coroutines.cancellation.CancellationException
import kotlin.random.Random

/**
 * Kroky onboardingu v playgroundu (docs/33 kap. 5.3); v trase jako `@Serializable` argument. [PRODEJCE] = „Prodejce a
 * účet pro QR“ (docs/36 kap. 1): vlastní obrazovka s vlastním ViewModelem, [OnboardingObsah] ji nevykresluje.
 */
@Serializable
enum class KrokOnboardingu { ODPOVEDNOST, CERTIFIKAT, UDAJE, PRODEJCE, OVERENI }

/** Podkrok kroku [KrokOnboardingu.UDAJE] v PRODUKCI: formulář údajů → Zařízení (otázka „dříve“ a volba Z). */
enum class FazeUdaju { FORMULAR, ZARIZENI }

/**
 * Stav části „Zařízení“ (PRODUKCE, docs/36 kap. 2.5). [drivePouzivano] `null` = bez odpovědi (otázka nemá výchozí
 * hodnotu, K3/K6). [volba] = načtená volba Z (jinak se ukazuje otázka); [vybraneZ] = návrh nebo ruční volba.
 */
data class ZarizeniUiState(
    val drivePouzivano: Boolean? = null,
    /** Číslice 1–9 dříve použitých čísel zařízení (ruční vyloučení). */
    val drivePouzitaZ: String = "",
    val posledniCislo: String = "",
    val posledniNeplatne: Boolean = false,
    val volba: VolbaZ? = null,
    val vybraneZ: Int? = null,
    val potvrzeniNeuplne: Boolean = false,
    /**
     * Volba je neúplná, i když ji `core` nehlásí: „Ano, dříve“ bez údajů (`RucniVylouceni` prázdné) – Z se pak
     * nenavrhuje a obsluha ho potvrdí ručně (K3 A).
     */
    val neuplnaBezUdaju: Boolean = false,
    /** `zalozPokladnu` vrátilo `VyzadujePotvrzeni` i u úplné volby (např. nečitelný čas FS): potvrzení je nutné. */
    val potvrzeniVyzadovano: Boolean = false,
    /** Odpověď a ruční vyloučení z jednoho snímku, ze kterého je [volba] načtená (předají se `zalozPokladnu`). */
    val driveNactene: Boolean? = null,
    val rucneNactene: RucniVylouceni = RucniVylouceni(),
) {
    /** Je třeba výslovné potvrzení obsluhy (neúplná volba z `core`, chybějící údaje, nebo požadavek `core`). */
    val vyzadujePotvrzeni: Boolean get() = volba != null && (!volba.uplne || neuplnaBezUdaju || potvrzeniVyzadovano)

    /** Z lze založit: Z vybráno z volných a případné potvrzení udělené. */
    val lzeZalozit: Boolean
        get() = volba != null && vybraneZ != null && vybraneZ in volba.volnaZ &&
            (!vyzadujePotvrzeni || potvrzeniNeuplne)
}

/** Pole formuláře údajů (mapuje názvy polí z `core`). */
enum class PoleUdaju { EIC, ID_JEDNOTKY, ID_POKL }

/** Obsah formuláře; nikdy se neukládá do `SavedStateHandle` (EIČ je identifikační údaj). */
data class FormularUdaju(val eic: String = "", val idJednotky: String = "", val idPokl: String = "")

/** Výsledek uložení, který se zobrazí kartou (ne jen chybou pole); text z resources. */
enum class VysledekUdaju {
    /** `Zmeneno(znackaZapsana = false)`: prodej čeká na zápis značky zařízení (core zápis opakuje). */
    ZNACKA_ZAPISUJE_SE,
    NEAKTUALNI,
    Z_NENI_VOLNE,
    Z_VYCERPANO,
    ID_POKL_MUSI_BYT_NOVE,
    ZNACKA_NEZAPSANA,

    /** „Zkusit zapsat značku“ vrátilo `false`: zkusit za chvíli, zápis se zopakuje i při dalším otevření. */
    ZNACKA_ZATIM_NE,
    NEVEROHODNY_CAS,
    NEPOVOLENO,
    ZAVRENO,
    CHYBA,
    VYZADUJE_POTVRZENI,
}

/** Dialog potvrzení varování údajů (`VyzadujePotvrzeniUdaju`). */
data class DialogVarovaniUdaju(val varovani: Set<VarovaniUdaju>, val neodeslanych: Int)

/** Jedna změna uložených údajů k potvrzení („Evidenční jednotka: 282 → 291“); `toString` bez EIČ. */
class ZmenaUdaje(val pole: PoleUdaju, val stare: String, val nove: String) {
    override fun toString(): String = "ZmenaUdaje($pole)"
}

data class OnboardingUiState(
    val odpovednostPotvrzena: Boolean = false,
    /** PRODUKCE na iPhonu: karta o odesílání s povinným potvrzením (docs/54 Q11 A); jinde `false`. */
    val potvrditOdesilani: Boolean = false,
    /** Potvrzení karty o odesílání; bez výchozí hodnoty, nikam se nezapisuje. */
    val odesilaniPotvrzeno: Boolean = false,
    val formular: FormularUdaju = FormularUdaju(),
    val chybnaPole: Set<PoleUdaju> = emptySet(),
    val prace: Boolean = false,
    /** Pokladna už existuje → ukládání jde přes `upravPokladnu` (jinak `Nepovoleno`). */
    val uprava: Boolean = false,
    /** Je aktivní certifikát? `false` = krok přeskočen → varování, že se tržby neodešlou. */
    val certifikatAktivni: Boolean? = null,
    val dialog: DialogVarovaniUdaju? = null,
    /** Dialog „Změnit údaje pokladny?“ se změněnými poli (docs/44 kap. 7); `null` = není otevřený. */
    val zmeny: List<ZmenaUdaje>? = null,
    /** Uložené údaje nejdou načíst: formulář se neukáže (vypadal by jako první nastavení), jen „Zkusit znovu“. */
    val nacteniSelhalo: Boolean = false,
    /** Uložené EIČ se změnilo a aktivní certifikát má jiné: nabídnout jeho výměnu. */
    val nabidnoutCertifikat: Boolean = false,
    val vysledek: VysledekUdaju? = null,
    /** Údaje uložené a zápis značky hotový → pokračovat na Prodej. */
    val hotovo: Boolean = false,
    /** Onboarding PRODUKCE (DB se zakládá po potvrzení odpovědnosti, volba Z, dialog klonu). */
    val produkce: Boolean = false,
    val faze: FazeUdaju = FazeUdaju.FORMULAR,
    val zarizeni: ZarizeniUiState = ZarizeniUiState(),
    /** Jednorázově: odpovědnost potvrzena a evidence otevřena (PRODUKCE) → další krok. */
    val odpovednostHotova: Boolean = false,
    /** Otevření evidence selhalo → Start ukáže kartu „Evidence neběží“ (nikdy onboarding). */
    val evidenceNebezi: Boolean = false,
    /** PRODUKCE: dříve existovala odložená (poškozená) DB, která mohla obsahovat neodeslané tržby. */
    val predchoziOdlozena: Boolean = false,
) {
    /** Krok Odpovědnost jde opustit: potvrzené je vše, co se na něm potvrzuje. */
    val lzePokracovat: Boolean get() = !prace && odpovednostPotvrzena && (odesilaniPotvrzeno || !potvrditOdesilani)

    /** Formulář údajů je načtený a nic neběží. */
    val lzeUlozit: Boolean get() = !prace && !nacteniSelhalo
}

/**
 * ViewModel onboardingu PG (docs/33 kap. 5.3). Resume se odvozuje ze stavu `core` (existuje pokladna? aktivní
 * certifikát?), ne z příznaku v UI. Nepoužívá `SavedStateHandle`: heslo, `.p12` ani EIČ se nikam neukládají.
 */
@Suppress("TooManyFunctions") // akce kroků onboardingu (docs/33 kap. 5.3, docs/36 kap. 2.5)
class OnboardingViewModel(
    private val zdroj: ZdrojJadra,
    private val nahoda: Random = Random.Default,
    /** PRODUKCE: relace, přes kterou se DB zakládá (`otevri(ZALOZIT)`); v PG `null`. */
    private val relace: RelacePokladny? = null,
    produkce: Boolean = false,
    /** Platforma nezaručuje odesílání na pozadí (iPhone): v PRODUKCI to obsluha potvrzuje. */
    omezeneOdesilani: Boolean = false,
) : ViewModel() {
    private val _stav = MutableStateFlow(
        OnboardingUiState(
            produkce = produkce,
            potvrditOdesilani = produkce && omezeneOdesilani,
            predchoziOdlozena = (zdroj.stav.value as? StavJadra.ZadnaDb)?.odlozene == true,
        ),
    )
    val stav: StateFlow<OnboardingUiState> = _stav.asStateFlow()

    private var potvrzena: Set<VarovaniUdaju> = emptySet()
    private var predvyplneno = false

    /** Údaje uložené v DB (porovnání pro dialog změn); `null` = pokladna ještě není založená. */
    private var ulozene: UdajePokladny? = null

    /** Údaje, jejichž změnu obsluha potvrdila; jiná hodnota ve formuláři se potvrzuje znovu. */
    private var potvrzeneUdaje: UdajePokladny? = null

    private var eicCertifikatu: String? = null

    /** Mezní doba odezvy: výchozí 3 s (`FrontaEet.MEZNI_DOBA_VYCHOZI_MS`), u existující pokladny její hodnota. */
    private var mezniDobaMs = MEZNI_DOBA_MS

    private fun jadro(): Jadro? = (zdroj.stav.value as? StavJadra.Otevreno)?.jadro

    fun potvrdOdpovednost(ano: Boolean) {
        _stav.update { it.copy(odpovednostPotvrzena = ano) }
    }

    /** „Rozumím“ na kartě o odesílání na iPhonu; jen stav obrazovky, do DB se nic nezapisuje. */
    fun potvrdOdesilani(ano: Boolean) {
        _stav.update { it.copy(odesilaniPotvrzeno = ano) }
    }

    /**
     * „Pokračovat“ po odpovědnosti. PG: rovnou dál. PRODUKCE: DB se zakládá až teď, po potvrzení odpovědnosti
     * (`RelacePokladny.otevri(ZALOZIT)`, docs/32 kap. 8a); selhání otevření → karta „Evidence neběží“, ne onboarding.
     */
    @Suppress("ReturnCount") // stráže stavu (bez odpovědnosti, bez relace) před spuštěním otevření
    fun pokracujPoOdpovednosti() {
        val s = _stav.value
        if (!s.lzePokracovat) return
        if (!s.produkce) {
            _stav.update { it.copy(odpovednostHotova = true) }
            return
        }
        val r = relace ?: return _stav.update { it.copy(evidenceNebezi = true) }
        _stav.update { it.copy(prace = true) }
        viewModelScope.launch {
            val otevreno = try {
                r.zalozEvidenci()
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
                false
            }
            _stav.update {
                if (otevreno) {
                    it.copy(prace = false, odpovednostHotova = true)
                } else {
                    it.copy(prace = false, evidenceNebezi = true)
                }
            }
        }
    }

    /** Událost „další krok“ byla zpracována (při návratu zpět na krok se nespustí znovu). */
    fun odpovednostSpotrebovana() {
        _stav.update { it.copy(odpovednostHotova = false, evidenceNebezi = false) }
    }

    /**
     * Při vstupu na krok údajů: předvyplní formulář z uložené pokladny (po „Zpět“ → úprava), jinak EIČ z aktivního
     * certifikátu a výchozí `id_pokl`. Opakované volání formulář nepřepisuje.
     */
    fun nactiUdaje() {
        if (predvyplneno) return
        predvyplneno = true
        // během načítání `uprava` se nesmí ukládat (jinak by se zvolil špatný režim zalozPokladnu/upravPokladnu)
        _stav.update { it.copy(prace = true, nacteniSelhalo = false) }
        viewModelScope.launch {
            // obnova procesu otevře formulář dřív než DB: počkat
            val s0 = zdroj.stav.first { it != StavJadra.Neotevreno && it != StavJadra.Otevira }
            val j = (s0 as? StavJadra.Otevreno)?.jadro
            val ctena = j?.pokladna() ?: CtenaPokladna.Nedostupna
            if (j == null || ctena == CtenaPokladna.Nedostupna) {
                predvyplneno = false
                _stav.update { it.copy(prace = false, nacteniSelhalo = true) }
                return@launch
            }
            val existujici = (ctena as? CtenaPokladna.Existuje)?.udaje
            val cert = (j.certifikaty.aktivni() as? ProdejVysledek.Ok)?.hodnota
            existujici?.let { mezniDobaMs = it.mezniDobaMs }
            ulozene = existujici
            eicCertifikatu = cert?.eic
            _stav.update { s ->
                s.copy(
                    prace = false,
                    certifikatAktivni = cert != null,
                    uprava = existujici != null,
                    formular = if (existujici != null) {
                        FormularUdaju(existujici.eicPopl, existujici.idJednotky.toString(), existujici.idPokl)
                    } else {
                        FormularUdaju(cert?.eic.orEmpty(), "", UdajePokladny.vychoziIdPokl(nahoda))
                    },
                )
            }
        }
    }

    fun zmenEic(v: String) = zmen { it.copy(eic = v.trim().uppercase()) }

    fun zmenIdJednotky(v: String) = zmen { it.copy(idJednotky = v.filter(Char::isDigit).take(MAX_CISLIC_EJ)) }

    fun zmenIdPokl(v: String) = zmen { it.copy(idPokl = v.trim()) }

    private fun zmen(f: (FormularUdaju) -> FormularUdaju) {
        // během načítání by se vstup přepsal, během ukládání by se lišil od ukládaných údajů
        if (_stav.value.prace) return
        // potvrzená varování patřila k předchozím hodnotám: po změně pole se potvrzují znovu
        potvrzena = emptySet()
        _stav.update { it.copy(formular = f(it.formular), chybnaPole = emptySet(), vysledek = null) }
    }

    /** Uloží údaje: `zalozPokladnu(null, …)`; po úspěchu každé další uložení jde přes `upravPokladnu`. */
    @Suppress("ReturnCount") // stráže: běží práce, neplatný formulář, chybí certifikát
    fun uloz() {
        val s = _stav.value
        if (s.prace) return
        val udaje = sestav(s.formular) ?: return
        if (s.produkce && !s.uprava) {
            // PRODUKCE: certifikát je povinný; pokladna se zakládá až s volbou Z (část Zařízení)
            if (s.certifikatAktivni != true) return
            _stav.update { it.copy(faze = FazeUdaju.ZARIZENI, vysledek = null) }
            return
        }
        val puvodni = ulozene
        if (s.uprava && puvodni != null && udaje != potvrzeneUdaje) {
            // beze změny se nic neukládá, změna se nejdřív potvrdí (docs/44 kap. 7)
            val zmeny = zmeny(puvodni, udaje)
            _stav.update { if (zmeny.isEmpty()) it.copy(hotovo = true) else it.copy(zmeny = zmeny) }
            return
        }
        provedUlozeni(udaje, potvrzena)
    }

    /** Obsluha potvrdila změny z dialogu; varování z `core` pak mají vlastní dialog. */
    fun potvrdZmeny() {
        if (_stav.value.zmeny == null) return
        potvrzeneUdaje = sestav(_stav.value.formular)
        _stav.update { it.copy(zmeny = null) }
        uloz()
    }

    /**
     * Událost „hotovo“ byla zpracována (návrat zpět na krok ji nespustí znovu). Při návratu se údaje načtou znovu
     * z DB, mezitím je mohla změnit jiná obrazovka; volba čísla zařízení už založené pokladny se neukazuje.
     */
    fun hotovoSpotrebovano() {
        predvyplneno = false
        _stav.update {
            it.copy(
                hotovo = false,
                nabidnoutCertifikat = false,
                faze = FazeUdaju.FORMULAR,
                zarizeni = ZarizeniUiState(),
            )
        }
    }

    private fun zmeny(a: UdajePokladny, b: UdajePokladny): List<ZmenaUdaje> = buildList {
        if (a.eicPopl != b.eicPopl) add(ZmenaUdaje(PoleUdaju.EIC, a.eicPopl, b.eicPopl))
        if (a.idJednotky != b.idJednotky) {
            add(ZmenaUdaje(PoleUdaju.ID_JEDNOTKY, a.idJednotky.toString(), b.idJednotky.toString()))
        }
        if (a.idPokl != b.idPokl) add(ZmenaUdaje(PoleUdaju.ID_POKL, a.idPokl, b.idPokl))
    }

    /** Zpět z části Zařízení na formulář údajů. */
    fun zpetNaFormular() {
        potvrzena = emptySet()
        _stav.update { it.copy(faze = FazeUdaju.FORMULAR, vysledek = null, zarizeni = ZarizeniUiState()) }
    }

    // --- Zařízení (PRODUKCE, docs/36 kap. 2.5) ---

    /** Odpověď na „Používali jste aplikaci dříve?“ (bez výchozí hodnoty); změna odpovědi zahodí načtenou volbu. */
    fun odpovedDrive(ano: Boolean) = zmenVstup { it.copy(drivePouzivano = ano, volba = null, vybraneZ = null) }

    fun zmenDrivePouzitaZ(v: String) = zmenVstup {
        it.copy(drivePouzitaZ = v.filter { c -> c in '1'..'9' }.toSet().sorted().joinToString(""), volba = null)
    }

    fun zmenPosledniCislo(v: String) = zmenVstup {
        it.copy(posledniCislo = v.filter(Char::isDigit).take(DELKA_CISLA), posledniNeplatne = false, volba = null)
    }

    private fun zmenZarizeni(f: (ZarizeniUiState) -> ZarizeniUiState) {
        _stav.update { it.copy(zarizeni = f(it.zarizeni), vysledek = null) }
    }

    /** Vstup obsluhy: během práce (načítání volby, zakládání) se ignoruje, aby se výsledek nevztáhl k jiným vstupům. */
    private fun zmenVstup(f: (ZarizeniUiState) -> ZarizeniUiState) {
        _stav.update { if (it.prace) it else it.copy(zarizeni = f(it.zarizeni), vysledek = null) }
    }

    /** Přepnutí zpět na otázku „dříve“ (z Z). */
    fun zmenOdpoved() = zmenVstup {
        it.copy(volba = null, vybraneZ = null, potvrzeniNeuplne = false, potvrzeniVyzadovano = false)
    }

    /**
     * `nactiVolbuZ(rucne)` z odpovědi „dříve“ (`RucniVylouceni`; formát čísla ověřen předem, jinak by core vyhodilo
     * `IllegalArgumentException`) → návrh Z (`navrhZ`, jen úplná volba); neúplná volba vyžaduje ruční potvrzení.
     */
    @Suppress("ReturnCount", "CyclomaticComplexMethod") // stráže + vyhodnocení snímku vstupů a volby
    fun nactiVolbu() {
        val s = _stav.value
        val z = s.zarizeni
        val ano = z.drivePouzivano ?: return
        if (s.prace) return
        val posledni = z.posledniCislo.takeIf { ano && it.isNotBlank() }
        if (posledni != null && !RucniVylouceni.platneCislo(posledni)) {
            return zmenZarizeni { it.copy(posledniNeplatne = true) }
        }
        val vylouceni = RucniVylouceni(
            drivePouzitaZ = if (ano) z.drivePouzitaZ.map { it.digitToInt() }.toSet() else emptySet(),
            posledniCislo = posledni,
        )
        val j = jadro() ?: return _stav.update { it.copy(vysledek = VysledekUdaju.ZAVRENO) }
        _stav.update { it.copy(prace = true, vysledek = null) }
        // `ano` a `vylouceni` jsou jeden snímek: stejné se uloží k volbě a předají `zalozPokladnu`
        val snimek = Triple(ano, z.drivePouzitaZ, z.posledniCislo)
        viewModelScope.launch {
            val volba = try {
                // v onboardingu může trvat `NOVA_DB`: volba pak jde s rozhodnutím (docs/25 kap. 6.1)
                j.zarizeni.nactiVolbuZ(j.rozhodnutiZarizeni.value, vylouceni)
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
                null
            }
            _stav.update { s ->
                val ted = s.zarizeni
                // vstupy se od snímku změnily (nebo obsluha odešla na formulář): výsledek se zahodí
                val shoda = s.faze == FazeUdaju.ZARIZENI &&
                    Triple(ted.drivePouzivano, ted.drivePouzitaZ, ted.posledniCislo) == snimek
                when {
                    !shoda -> s.copy(prace = false)

                    volba == null -> s.copy(prace = false, vysledek = VysledekUdaju.NEAKTUALNI)

                    else -> {
                        // „Ano, dříve“ bez údajů nelze vyloučit kolizi → neúplná volba, Z se nenavrhuje
                        val bezUdaju = ano && vylouceni.drivePouzitaZ.isEmpty() && vylouceni.posledniCislo == null
                        s.copy(
                            prace = false,
                            zarizeni = ted.copy(
                                volba = volba,
                                vybraneZ = volba.navrhZ(nahoda).takeIf { !bezUdaju },
                                potvrzeniNeuplne = false,
                                potvrzeniVyzadovano = false,
                                neuplnaBezUdaju = bezUdaju,
                                driveNactene = ano,
                                rucneNactene = vylouceni,
                            ),
                        )
                    }
                }
            }
        }
    }

    fun vyberZ(z: Int) = zmenVstup { s -> if (s.volba?.volnaZ?.contains(z) == true) s.copy(vybraneZ = z) else s }

    fun potvrdNeuplnou(ano: Boolean) = zmenVstup { it.copy(potvrzeniNeuplne = ano) }

    /**
     * `zalozPokladnu(volba, údaje, Z, odpovědi, potvrzená varování)`: jediné místo, kde PRODUKCE zakládá pokladnu.
     * Výsledek jde stejnou cestou jako v PG ([zpracuj]); `Neaktualni` navíc zahodí volbu (znovu načíst).
     */
    @Suppress("ReturnCount", "ComplexCondition") // stráže před jediným místem, kde PRODUKCE zakládá pokladnu
    fun zaloz() {
        val s = _stav.value
        val z = s.zarizeni
        val volba = z.volba
        val vybrane = z.vybraneZ
        val ano = z.driveNactene
        if (s.prace || ano == null || volba == null || vybrane == null || !z.lzeZalozit) return
        val udaje = sestav(s.formular) ?: return
        val j = jadro() ?: return _stav.update { it.copy(vysledek = VysledekUdaju.ZAVRENO) }
        val odpovedi = OdpovediOnboardingu(ano, z.rucneNactene, z.potvrzeniNeuplne)
        _stav.update { it.copy(prace = true, vysledek = null, chybnaPole = emptySet()) }
        viewModelScope.launch {
            val v = try {
                j.zarizeni.zalozPokladnu(volba, udaje, vybrane, odpovedi, potvrzena)
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
                ZmenaZVysledek.Chyba(e::class.simpleName ?: "Vyjimka")
            }
            zapisUlozene(v, udaje)
            zpracuj(v)
            // hláška z `zpracuj` zůstává; mění se jen část Zařízení
            when (v) {
                // volba už neplatí: načíst znovu
                ZmenaZVysledek.Neaktualni ->
                    _stav.update { it.copy(zarizeni = it.zarizeni.copy(volba = null, vybraneZ = null)) }

                // `core` žádá potvrzení i u úplné volby (např. nečitelný čas FS): zaškrtávátko je pak povinné
                ZmenaZVysledek.VyzadujePotvrzeni ->
                    _stav.update { it.copy(zarizeni = it.zarizeni.copy(potvrzeniVyzadovano = true)) }

                else -> Unit
            }
        }
    }

    /** Obsluha potvrdila varování z dialogu; uložení se opakuje s jejich sjednocením. */
    fun potvrdVarovani() {
        val d = _stav.value.dialog ?: return
        potvrzena = potvrzena + d.varovani
        _stav.update { it.copy(dialog = null) }
        if (_stav.value.produkce && !_stav.value.uprava) zaloz() else uloz()
    }

    fun zrusDialog() {
        potvrzeneUdaje = null
        _stav.update { it.copy(dialog = null, zmeny = null) }
    }

    /**
     * „Zkusit zapsat značku“ (`core.zkusZapsatZnacku`) po `ZNACKA_ZAPISUJE_SE` / `ZNACKA_NEZAPSANA`. `true`: pokladna
     * už je založená → pokračovat, jinak se zbývá znovu zadat Založit; `false` → hláška (zápis se zopakuje i při
     * dalším otevření). Během volání je tlačítko zakázané (`prace`).
     */
    fun zkusZapsatZnacku() {
        val s = _stav.value
        val j = jadro() ?: return
        if (s.prace) return
        _stav.update { it.copy(prace = true) }
        viewModelScope.launch {
            val ok = try {
                j.zarizeni.zkusZapsatZnacku()
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
                false
            }
            _stav.update {
                when {
                    !ok -> it.copy(prace = false, vysledek = VysledekUdaju.ZNACKA_ZATIM_NE)
                    it.uprava -> it.copy(prace = false, vysledek = null, hotovo = true)
                    else -> it.copy(prace = false, vysledek = null)
                }
            }
        }
    }

    /** Po kartě „značka se zapisuje“: pokračovat na Prodej (prodej stojí, dokud `core` značku nezapíše). */
    fun pokracuj() {
        _stav.update { it.copy(hotovo = true) }
    }

    private fun sestav(f: FormularUdaju): UdajePokladny? {
        val ej = f.idJednotky.toIntOrNull()
        val chybna = buildSet {
            if (f.eic.isBlank()) add(PoleUdaju.EIC)
            if (ej == null) add(PoleUdaju.ID_JEDNOTKY)
            if (f.idPokl.isBlank()) add(PoleUdaju.ID_POKL)
        }
        if (chybna.isNotEmpty() || ej == null) {
            _stav.update { it.copy(chybnaPole = chybna) }
            return null
        }
        return UdajePokladny(f.eic, ej, f.idPokl, mezniDobaMs)
    }

    private fun provedUlozeni(udaje: UdajePokladny, potvrzenaVarovani: Set<VarovaniUdaju>) {
        val j = jadro() ?: return _stav.update { it.copy(vysledek = VysledekUdaju.ZAVRENO) }
        val uprava = _stav.value.uprava
        _stav.update { it.copy(prace = true, vysledek = null, chybnaPole = emptySet()) }
        viewModelScope.launch {
            val v = try {
                if (uprava) {
                    j.konfigurace.upravPokladnu(udaje, potvrzenaVarovani)
                } else {
                    j.konfigurace.zalozPokladnu(null, udaje, 0, ODPOVEDI, potvrzenaVarovani)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
                ZmenaZVysledek.Chyba(e::class.simpleName ?: "Vyjimka")
            }
            zapisUlozene(v, udaje)
            zpracuj(v)
        }
    }

    /** Po uložení: nový základ pro porovnání změn a nabídka výměny certifikátu po změně EIČ. */
    private fun zapisUlozene(v: ZmenaZVysledek, udaje: UdajePokladny) {
        if (v !is ZmenaZVysledek.Zmeneno) return
        val zmenaEic = ulozene?.let { it.eicPopl != udaje.eicPopl } == true
        val jinyCertifikat = eicCertifikatu?.let { it != udaje.eicPopl } == true
        ulozene = udaje
        potvrzeneUdaje = null
        _stav.update { it.copy(nabidnoutCertifikat = zmenaEic && jinyCertifikat) }
    }

    @Suppress("CyclomaticComplexMethod") // vyčerpávající mapování `ZmenaZVysledek` (každou větev core ošetřit)
    private fun zpracuj(v: ZmenaZVysledek) {
        _stav.update { s ->
            val konec = s.copy(prace = false)
            when (v) {
                is ZmenaZVysledek.Zmeneno ->
                    // pokladna už existuje: další uložení = úprava; značka nezapsána → prodej čeká, zůstat na kroku
                    if (v.znackaZapsana) {
                        konec.copy(uprava = true, hotovo = true)
                    } else {
                        konec.copy(uprava = true, vysledek = VysledekUdaju.ZNACKA_ZAPISUJE_SE)
                    }

                is ZmenaZVysledek.NeplatneUdaje -> konec.copy(chybnaPole = v.pole.mapNotNull(::pole).toSet())

                is ZmenaZVysledek.VyzadujePotvrzeniUdaju ->
                    konec.copy(dialog = DialogVarovaniUdaju(v.varovani, v.neodeslanych))

                ZmenaZVysledek.Neaktualni -> konec.copy(vysledek = VysledekUdaju.NEAKTUALNI)

                ZmenaZVysledek.ZNeniVolne -> konec.copy(vysledek = VysledekUdaju.Z_NENI_VOLNE)

                ZmenaZVysledek.VyzadujePotvrzeni -> konec.copy(vysledek = VysledekUdaju.VYZADUJE_POTVRZENI)

                ZmenaZVysledek.ZVycerpano -> konec.copy(vysledek = VysledekUdaju.Z_VYCERPANO)

                ZmenaZVysledek.IdPoklMusiBytNove -> konec.copy(vysledek = VysledekUdaju.ID_POKL_MUSI_BYT_NOVE)

                ZmenaZVysledek.ZnackaNezapsana -> konec.copy(vysledek = VysledekUdaju.ZNACKA_NEZAPSANA)

                is ZmenaZVysledek.NeverohodnyCas -> konec.copy(vysledek = VysledekUdaju.NEVEROHODNY_CAS)

                ZmenaZVysledek.Nepovoleno -> konec.copy(vysledek = VysledekUdaju.NEPOVOLENO)

                ZmenaZVysledek.Zavreno -> konec.copy(vysledek = VysledekUdaju.ZAVRENO)

                is ZmenaZVysledek.Chyba -> konec.copy(vysledek = VysledekUdaju.CHYBA)
            }
        }
    }

    private fun pole(nazev: String): PoleUdaju? = when (nazev) {
        "eicPopl" -> PoleUdaju.EIC
        "idJednotky" -> PoleUdaju.ID_JEDNOTKY
        "idPokl" -> PoleUdaju.ID_POKL
        else -> null
    }

    private companion object {
        const val MAX_CISLIC_EJ = 9

        /** Číslo účtenky `RRZNNNNNNN` má 10 číslic. */
        const val DELKA_CISLA = 10

        /** Výchozí mezní doba odezvy 3 s (`FrontaEet.MEZNI_DOBA_VYCHOZI_MS`; změna je další PR). */
        const val MEZNI_DOBA_MS = 3_000L

        /** PG onboarding: bez volby Z (číslo zařízení 0), bez „používali jste dříve“ (jen PRODUKCE). */
        val ODPOVEDI = OdpovediOnboardingu(drivePouzivano = false, rucne = RucniVylouceni())
    }
}
