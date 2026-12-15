package cz.ok3nko.pokladna.certifikat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.certifikat.DerCteni
import cz.ok3nko.eet.certifikat.KontrolaProstrediCertifikatu
import cz.ok3nko.eet.certifikat.MAX_DER_CA_B
import cz.ok3nko.eet.certifikat.MAX_DER_CERTIFIKATU_B
import cz.ok3nko.eet.certifikat.OverenyCertifikat
import cz.ok3nko.eet.certifikat.VerdiktProstredi
import cz.ok3nko.eet.certifikat.VysledekDer
import cz.ok3nko.eet.certifikat.X509Udaje
import cz.ok3nko.eet.crypto.EetSigner
import cz.ok3nko.eet.crypto.KlicoveUloziste
import cz.ok3nko.eet.crypto.NactenyP12
import cz.ok3nko.eet.crypto.OvereniKlice
import cz.ok3nko.eet.crypto.P12Import
import cz.ok3nko.eet.crypto.PuvodChyby
import cz.ok3nko.eet.crypto.UlozeniKlice
import cz.ok3nko.eet.crypto.VysledekNacteni
import cz.ok3nko.eet.format.PragueTime
import cz.ok3nko.eet.vzory.EetDiagnostika
import cz.ok3nko.pokladna.core.platform.SpravaKlicu
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

/**
 * Stav diagnostiky certifikátu (jen `debug`). [popis] = řádky načteného certifikátu (subjekt, EIČ – jen UI, nikdy
 * log); [podpis] = podepisovač **uloženým** klíčem (golden test, playground); [zpravy] = nejnovější první.
 * `toString` bez obsahu.
 */
class StavDiagnostikyCertifikatu internal constructor(
    val prace: Boolean = false,
    val popis: List<String> = emptyList(),
    val lzeUlozit: Boolean = false,
    val podpis: EetSigner? = null,
    val eicPodpisu: String? = null,
    val zpravy: List<String> = emptyList(),
) {
    internal fun s(
        prace: Boolean = this.prace,
        popis: List<String> = this.popis,
        lzeUlozit: Boolean = this.lzeUlozit,
        podpis: EetSigner? = this.podpis,
        eicPodpisu: String? = this.eicPodpisu,
        zpravy: List<String> = this.zpravy,
    ) = StavDiagnostikyCertifikatu(prace, popis, lzeUlozit, podpis, eicPodpisu, zpravy)

    override fun toString(): String = "StavDiagnostikyCertifikatu(prace=$prace, lzeUlozit=$lzeUlozit)"
}

/**
 * Diagnostika certifikátu (docs/31 kap. 6.2 [C4 A], jen `debug`): načtení `.p12`, N-4 dvěma explicitními voláními
 * (PRODUKCE, PLAYGROUND – ne přes výčet prostředí, CI P3), uložení klíče **jen** při `Shoda(PLAYGROUND)`, podpis
 * uloženým klíčem i po restartu, smazání aliasu spiku.
 *
 * - **`Shoda(PRODUKCE)` → `NactenyP12` se hned zavře** a zobrazí se jen [PRODUKCNI]: žádný golden test, uložení ani
 *   výpis subjektu. Poctivě: klíč produkčního `.p12` je v paměti debug procesu do okamžiku verdiktu.
 * - `NactenyP12` drží ViewModel jen do uložení, dalšího načtení nebo [onCleared]; heslo se po načtení vynuluje
 *   a nedrží se (nic z toho do `SavedStateHandle`).
 * - Chyby jen přes [PuvodChyby.z] (bez `message`, docs/31 kap. 4.5); texty natvrdo – debug obrazovka je výjimkou
 *   z „texty v resources“ ([ODCHYLKA docs/13] O-7).
 */
@Suppress("TooManyFunctions") // akce obrazovky (5) + kroky a pomocné funkce diagnostiky pohromadě
class DiagnostikaCertifikatuViewModel internal constructor(
    private val uloziste: UlozisteKlicuPlatformy,
    private val spravaKlicu: SpravaKlicu,
    private val nactiP12: (ByteArray, CharArray) -> VysledekNacteni,
    private val vypocet: CoroutineDispatcher,
    private val io: CoroutineDispatcher,
    /** Zavření `.p12` (blokující – čeká na zámek klíčů); test ho počítá. Volá se jen mimo hlavní vlákno. */
    private val zavri: (NactenyP12) -> Unit = { it.close() },
) : ViewModel() {

    private constructor(obal: UlozisteKlicuPlatformy, jeLadici: Boolean) :
        this(obal, SpravaKlicuPlatforma(obal, jeLadici), P12Import::nacti, Dispatchers.Default, Dispatchers.IO)

    constructor(uloziste: KlicoveUloziste, sestaveni: SestaveniInfo) :
        this(KlicoveUlozisteObal(uloziste), sestaveni.jeLadici)

    private val _stav = MutableStateFlow(StavDiagnostikyCertifikatu())
    val stav: StateFlow<StavDiagnostikyCertifikatu> = _stav.asStateFlow()

    /** Načtený `.p12` s `Shoda(PLAYGROUND)` čekající na uložení klíče. */
    private var cekajici: Pair<NactenyP12, OverenyCertifikat>? = null

    /** Test: ViewModel drží načtený `.p12` (klíč v paměti). */
    internal val drziP12: Boolean get() = cekajici != null

    /** Načte `.p12` a vyhodnotí ho (N-4). [heslo] se vždy vynuluje. */
    fun nacti(soubor: ByteArray, heslo: CharArray) {
        val spusteno = spust("Načtení .p12") {
            try {
                nactiAVyhodnot(soubor, heslo)
            } finally {
                heslo.fill('\u0000')
            }
        }
        if (!spusteno) heslo.fill('\u0000')
    }

    /** Uloží klíč načteného playground `.p12` přes [SpravaKlicu] a ověří ho (docs/31 kap. 6.2 bod 3). */
    fun ulozKlic() {
        spust("Uložení klíče") { ulozCekajici() }
    }

    /** Najde uložené playground klíče (i po restartu) a připraví podepisovač toho s nejdelší platností. */
    fun nactiUlozene() {
        spust("Uložené klíče") { vyberUlozeny() }
    }

    /** Golden test uloženým klíčem (jen testovací certifikáty FS). */
    fun goldenTest() {
        spust("Golden test") {
            val p = _stav.value.podpis
            if (p == null) {
                zprava("✖ Nejdřív uložte klíč nebo načtěte uložený")
            } else {
                val v = withContext(io) { EetDiagnostika.goldenTest(p) }
                zprava(
                    when {
                        v == null -> "✖ Certifikát není testovací certifikát ze vzorů FS"
                        v.shoda -> "✔ SHODA se vzorem FS (uložený klíč)"
                        else -> "✖ NESHODA (digest ${ok(v.digestOk)}, podpis ${ok(v.podpisOk)})"
                    },
                )
            }
        }
    }

    /** Smaže klíč spiku (Android `eet-pokladni-certifikat`; iOS nic). */
    fun smazAliasSpiku() {
        spust("Smazání aliasu spiku") {
            val ok = withContext(io) { uloziste.smazAliasSpiku() }
            zprava(if (ok) "✔ Alias spiku smazán (nebo neexistoval)" else "✖ Alias spiku se nepodařilo smazat")
        }
    }

    /**
     * Review 4b (op 6): `NactenyP12.close()` čeká na procesní zámek klíčů (rozběhnuté uložení v AndroidKeyStore =
     * IPC); na hlavním vlákně by mohl zablokovat UI (ANR). Zavírá se proto mimo hlavní vlákno ve vlastním scope
     * mimo `viewModelScope` (ten se při `onCleared` ruší – zavření musí doběhnout i po něm).
     */
    private val uklid = CoroutineScope(io + SupervisorJob())

    override fun onCleared() {
        zavriCekajici()
        super.onCleared()
    }

    // --- kroky ---

    /** Výsledek posouzení načteného `.p12`: konec (`.p12` už zavřen), nebo převzetí `Shoda(PLAYGROUND)`. */
    private sealed interface Posudek {
        class Konec(val zprava: String, val popis: List<String> = emptyList()) : Posudek
        class Prevzit(val p12: NactenyP12, val ov: OverenyCertifikat, val popis: List<String>, val zprava: String) :
            Posudek
    }

    /**
     * Review 4b (bz 1, op 5, 10): načtení a posouzení v **jednom** bloku `NonCancellable` – načtený `.p12` se vždy
     * buď převezme, nebo zavře, i když se volající mezitím zruší. Převzetí jen na hlavním vlákně (vnořený blok
     * zůstává `NonCancellable`) a jen dokud volající běží; jinak se `.p12` zavře.
     */
    private suspend fun nactiAVyhodnot(soubor: ByteArray, heslo: CharArray) {
        zavriCekajici()
        _stav.update { it.s(popis = emptyList(), lzeUlozit = false) }
        val volajici = currentCoroutineContext()[Job]
        withContext(vypocet + NonCancellable) {
            val posudek = when (val v = nactiP12(soubor, heslo)) {
                is VysledekNacteni.Chyba -> Posudek.Konec(
                    "✖ .p12: ${v.druh}, kód ${v.platformniKod ?: "-"}, ${v.puvod}",
                )

                is VysledekNacteni.Ok -> posudNeboZavri(v.p12)
            }
            withContext(Dispatchers.Main.immediate) { prevezmi(posudek, volajici) }
        }
    }

    /** [posud]; výjimka (pojistka – parser nehází) `.p12` zavře. */
    private fun posudNeboZavri(p: NactenyP12): Posudek = try {
        posud(p)
    } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
        // pojistka: cokoli z posouzení .p12 zavře (klíč v paměti nesmí zůstat bez vlastníka), výjimka pokračuje
        zavri(p)
        throw e
    }

    /** N-4: nejdřív PRODUKCE (produkční `.p12` se hned zavře), pak PLAYGROUND. Běží mimo hlavní vlákno. */
    @Suppress("ReturnCount") // vadný leaf / vadný řetězec / produkční certifikát
    private fun posud(p: NactenyP12): Posudek {
        val leaf = when (val l = DerCteni.certifikat(p.certifikatDer, MAX_DER_CERTIFIKATU_B)) {
            is VysledekDer.Chyba -> return konec(p, "✖ Certifikát: ${l.duvod} (offset ${l.offset})")
            is VysledekDer.Ok -> l.udaje
        }
        val otisk = listOf("Otisk: ${leaf.otiskSha256.take(OTISK16)}")
        val retezec = p.ostatniDer.map { der ->
            when (val c = DerCteni.certifikat(der, MAX_DER_CA_B)) {
                is VysledekDer.Chyba -> return konec(p, "✖ Řetězec: ${c.duvod} (offset ${c.offset})", otisk)
                is VysledekDer.Ok -> c.udaje
            }
        }
        val prod = KontrolaProstrediCertifikatu.vyhodnot(leaf, retezec, EetEnvironment.PRODUKCE)
        if (prod is VerdiktProstredi.Shoda) return konec(p, PRODUKCNI)
        // review 4b (bz d2): subjekt a EIČ jen u Shoda(PLAYGROUND), jinak jen důvod a otisk16
        return when (val pg = KontrolaProstrediCertifikatu.vyhodnot(leaf, retezec, EetEnvironment.PLAYGROUND)) {
            is VerdiktProstredi.Shoda ->
                Posudek.Prevzit(p, pg.overeny, popis(leaf, pg), "✔ Playground (${pg.zdroj}) – klíč lze uložit")

            is VerdiktProstredi.Odmitnuto -> konec(p, "✖ Playground: ${pg.duvod}", otisk)
        }
    }

    private fun konec(p: NactenyP12, text: String, popis: List<String> = emptyList()): Posudek {
        zavri(p)
        return Posudek.Konec(text, popis)
    }

    /** Na hlavním vlákně: převzít, jen když volající (viewModelScope) ještě běží; jinak `.p12` zavřít. */
    private fun prevezmi(po: Posudek, volajici: Job?) {
        val bezi = volajici?.isActive != false
        when (po) {
            is Posudek.Konec -> if (bezi) {
                _stav.update { it.s(popis = po.popis) }
                zprava(po.zprava)
            }

            is Posudek.Prevzit -> if (bezi) {
                cekajici = po.p12 to po.ov
                _stav.update { it.s(popis = po.popis, lzeUlozit = true) }
                zprava(po.zprava)
            } else {
                zavriNaPozadi(po.p12)
            }
        }
    }

    @Suppress("ReturnCount") // nic načteno / úložiště zamčené (zkusit znovu) / neuloženo
    private suspend fun ulozCekajici() {
        val (p, ov) = cekajici ?: return zprava("✖ Není načtený playground certifikát")
        val u = withContext(io) { spravaKlicu.uloz(ov, p, INSTALACE) }
        zprava("Uložení klíče: $u")
        if (u is UlozeniKlice.Nedostupne) return // úložiště zamčené: .p12 zůstává pro nový pokus
        zavriCekajici()
        if (u !is UlozeniKlice.Ulozeno) return
        val o = withContext(io) { spravaKlicu.overUlozeny(ov.prostredi, ov.alias, ov.leaf.der) }
        zprava("Ověření uloženého klíče: $o")
        if (o == OvereniKlice.Ok) nastavPodpis(ov.alias, ov.leaf)
    }

    private suspend fun vyberUlozeny() {
        val ulozene = withContext(io) {
            uloziste.seznam(PG).mapNotNull { a -> uloziste.ulozenyCertifikat(PG, a)?.let { a to it } }
        }
        zprava("Uložené playground klíče: ${ulozene.size}")
        val (alias, leaf) = ulozene.mapNotNull { (a, der) -> udaje(der)?.let { a to it } }
            .maxByOrNull { it.second.platnyDo } ?: return
        _stav.update { it.s(popis = popis(leaf, null)) }
        nastavPodpis(alias, leaf)
    }

    private fun nastavPodpis(alias: String, leaf: X509Udaje) {
        _stav.update { it.s(podpis = uloziste.podepisovac(PG, alias, leaf.der), eicPodpisu = leaf.eic) }
        zprava("✔ Podepisovač uloženým klíčem připraven (platnost do ${PragueTime.format(leaf.platnyDo)})")
    }

    // --- pomocné ---

    /** Spustí krok, pokud neběží jiný; chyba = zpráva jen s [PuvodChyby.z]. */
    private fun spust(nazev: String, blok: suspend () -> Unit): Boolean {
        if (_stav.value.prace) return false
        _stav.update { it.s(prace = true) }
        viewModelScope.launch {
            try {
                blok()
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                // diagnostika: chyba platformy jen jako řetězec simpleName (docs/31 kap. 4.5)
                zprava("✖ $nazev: ${PuvodChyby.z(e)}")
            } finally {
                _stav.update { it.s(prace = false) }
            }
        }
        return true
    }

    /** Zavře `.p12` mimo hlavní vlákno (op 6); scope [uklid] přežije `onCleared`. */
    private fun zavriNaPozadi(p: NactenyP12) {
        uklid.launch { zavri(p) }
    }

    /** Jen na hlavním vlákně. */
    private fun zavriCekajici() {
        cekajici?.first?.let { zavriNaPozadi(it) }
        cekajici = null
        _stav.update { it.s(lzeUlozit = false) }
    }

    private fun zprava(text: String) {
        _stav.update { it.s(zpravy = (listOf(text) + it.zpravy).take(MAX_ZPRAV)) }
    }

    internal companion object {
        /** Jediný text o produkčním certifikátu (docs/31 kap. 6.2): bez subjektu, EIČ i dalších údajů. */
        const val PRODUKCNI = "Produkční certifikát – v debug se nezpracovává"

        /** Instalace v metadatech Keychainu pro diagnostiku (PR 7 ji při skutečném importu přepíše). */
        const val INSTALACE = "diagnostika"

        private val PG = EetEnvironment.PLAYGROUND
        private const val MAX_ZPRAV = 30
        private const val OTISK16 = 16

        private fun ok(b: Boolean) = if (b) "OK" else "chyba"

        private fun udaje(der: ByteArray): X509Udaje? =
            (DerCteni.certifikat(der, MAX_DER_CA_B) as? VysledekDer.Ok)?.udaje

        /** Řádky popisu (docs/31 kap. 6.2): subjekt/EIČ, platnost, otisk16, CN vydavatele, OID, zdroj nebo důvod. */
        fun popis(leaf: X509Udaje, pg: VerdiktProstredi?): List<String> = listOfNotNull(
            "Subjekt: ${leaf.subjekt.zobrazeni()}",
            "EIČ: ${leaf.eic ?: "-"}",
            "Platnost: ${PragueTime.format(leaf.platnyOd)} – ${PragueTime.format(leaf.platnyDo)}",
            "Otisk: ${leaf.otiskSha256.take(OTISK16)}",
            "Vydavatel: ${leaf.vydavatel.cn ?: leaf.vydavatel.zobrazeni()}",
            "OID: ${leaf.politiky.joinToString(", ").ifEmpty { "-" }}",
            when (pg) {
                is VerdiktProstredi.Shoda -> "N-4 playground: shoda (${pg.zdroj}${info(pg)})"
                is VerdiktProstredi.Odmitnuto -> "N-4 playground: odmítnuto (${pg.duvod})"
                null -> null
            },
        )

        private fun info(s: VerdiktProstredi.Shoda) =
            if (s.varovani.isEmpty()) "" else ", " + s.varovani.joinToString(", ")
    }
}
