package cz.ok3nko.pokladna.export

import androidx.lifecycle.SavedStateHandle
import co.touchlab.kermit.Logger
import io.github.vinceglb.filekit.PlatformFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Stav toku uložení a sdílení (docs/40 kap. 4.2). Nedrží bajty, URI ani cesty. */
sealed interface StavToku {
    data object Klid : StavToku

    /** Dialog s upozorněním; [odlozeneDb] > 0 počet, −1 nezjištěno. Do potvrzení se nevolá `core` ani launcher. */
    data class PotvrditUdaje(val prikaz: PrikazExportu, val cil: CilAkce, val odlozeneDb: Int) : StavToku

    data object Pripravuje : StavToku

    /** UI spustí systémový výběr právě jednou ([spusteno] nastaví [TokUlozeni.launcherSpusten]). */
    data class VybratUmisteni(val nazev: String, val spusteno: Boolean = false) : StavToku

    data object Zapisuje : StavToku

    data object Overuje : StavToku

    data class Hotovo(val vysledek: VysledekToku) : StavToku

    data class Chyba(val chyba: ChybaToku, val prikaz: PrikazExportu? = null) : StavToku
}

private enum class Faze { VYBRAT, ZAPISUJE, OVERUJE, SDILENO_ANO, SDILENO_NE }

/**
 * Tok „připravit → vybrat umístění → zapsat → zpětně přečíst → ověřit“ nebo „připravit → sdílet“ (docs/40 kap. 4.2).
 *
 * Instance na ViewModelu. Příprava běží v [vmScope], zápis a ověření v [aplikace] (odchod z obrazovky je nezruší;
 * výsledek se zapíše do DB i bez ViewModelu). Obecný: nezná `Export` ani `core`, o limitu, kontrole, textech a
 * potvrzení sdílení rozhoduje [OperaceExportu] podle příkazu (docs/41 E3–E7).
 *
 * `SavedStateHandle` nese jen příkaz (druh + rok + id), cíl, fázi a krátký stav přípravy; nikdy bajty, URI ani cesty.
 * Po smrti procesu ve [Faze.VYBRAT] se obsah připraví znovu (bez nového `zalozRocni`), ve [Faze.ZAPISUJE] a
 * [Faze.OVERUJE] je výsledek `Chyba(Preruseno)` a nic se neopakuje.
 */
@Suppress("LongParameterList", "TooManyFunctions") // jeden automat s vlastními závislostmi
class TokUlozeni(
    private val operace: OperaceExportu,
    private val soubory: SouboryExportu,
    private val vmScope: CoroutineScope,
    private val aplikace: CoroutineScope,
    private val handle: SavedStateHandle,
    private val sdilet: suspend (cesta: String) -> Unit,
    private val logger: Logger? = null,
    private val limitOvereni: Duration = 60.seconds,
) {
    private val stavFlow = MutableStateFlow<StavToku>(StavToku.Klid)
    val stav: StateFlow<StavToku> = stavFlow.asStateFlow()

    private val neulozenoFlow = MutableStateFlow(false)

    /** Obsluha zrušila systémový výběr: „Neuloženo“ (info, zavře [zavriNeulozeno]). */
    val neulozeno: StateFlow<Boolean> = neulozenoFlow.asStateFlow()

    private var bajty: ByteArray? = null
    private var nazev: String? = null
    private var prikaz: PrikazExportu? = null
    private var cil: CilAkce = CilAkce.ULOZIT
    private var stavPripravy: String? = null

    /** Jen pro testy: drží tok ještě bajty exportu? (po zápisu nesmí). */
    internal val drziBajty: Boolean get() = bajty != null

    init {
        obnov()
    }

    // --- obnova po smrti procesu ---

    private fun obnov() {
        val p = PrikazExportu.dekoduj(handle.get<String>(KLIC_PRIKAZ))
        val faze = handle.get<String>(KLIC_FAZE)?.let { f -> Faze.entries.firstOrNull { it.name == f } }
        if (p == null || faze == null) {
            zahodStav()
            return
        }
        prikaz = p
        stavPripravy = handle.get<String>(KLIC_STAV)
        when (faze) {
            Faze.VYBRAT -> {
                cil = CilAkce.ULOZIT
                pripravuj()
            }

            Faze.ZAPISUJE, Faze.OVERUJE -> {
                zahodStav()
                stavFlow.value = StavToku.Chyba(ChybaToku.Preruseno, p)
            }

            Faze.SDILENO_ANO -> stavFlow.value = StavToku.Hotovo(VysledekToku.Sdileno(ptatSe = true))

            Faze.SDILENO_NE -> stavFlow.value = StavToku.Hotovo(VysledekToku.Sdileno(ptatSe = false))
        }
    }

    private fun zahodStav() {
        handle.remove<String>(KLIC_PRIKAZ)
        handle.remove<String>(KLIC_FAZE)
        handle.remove<String>(KLIC_STAV)
    }

    private fun uloz(faze: Faze) {
        handle[KLIC_PRIKAZ] = prikaz?.zakoduj()
        handle[KLIC_FAZE] = faze.name
        handle[KLIC_STAV] = stavPripravy
    }

    // --- vstup ---

    /** Zahájí tok: ukáže dialog s upozorněním. Nic dalšího se nevolá, dokud obsluha nepotvrdí. */
    fun zahaj(prikaz: PrikazExportu, cil: CilAkce, odlozeneDb: Int = 0) {
        if (!lzeZahajit()) return
        neulozenoFlow.value = false
        stavFlow.value = StavToku.PotvrditUdaje(prikaz, cil, odlozeneDb)
    }

    private fun lzeZahajit() = when (stavFlow.value) {
        StavToku.Klid, is StavToku.PotvrditUdaje, is StavToku.Hotovo, is StavToku.Chyba -> true
        else -> false
    }

    fun zrusit() {
        if (stavFlow.value is StavToku.PotvrditUdaje) stavFlow.value = StavToku.Klid
    }

    /** „Pokračovat“ v dialogu. */
    fun pokracuj() {
        val s = stavFlow.value as? StavToku.PotvrditUdaje ?: return
        prikaz = s.prikaz
        cil = s.cil
        stavPripravy = null
        pripravuj()
    }

    private fun pripravuj() {
        val p = prikaz ?: return
        stavFlow.value = StavToku.Pripravuje
        vmScope.launch {
            when (val v = operace.priprav(p, stavPripravy)) {
                is VysledekPripravy.Chyba -> chyba(v.chyba)
                is VysledekPripravy.Ok -> pripraveno(v.soubor)
            }
        }
    }

    private suspend fun pripraveno(s: PripravenySoubor) {
        prikaz = s.prikaz
        stavPripravy = s.stav
        nazev = s.nazev
        bajty = s.bajty
        if (cil == CilAkce.ULOZIT) {
            uloz(Faze.VYBRAT)
            stavFlow.value = StavToku.VybratUmisteni(s.nazev)
        } else {
            sdilej(s)
        }
    }

    // --- sdílení ---

    private suspend fun sdilej(s: PripravenySoubor) {
        val data = bajty ?: return
        bajty = null
        when (val k = soubory.kopieProSdileni(s.nazev, data)) {
            is VysledekSouboru.Ok -> {
                val cesta = k.cesta
                if (cesta == null) {
                    chyba(ChybaToku.Priprava)
                    return
                }
                spustSdileni(cesta, s.prikaz)
            }

            VysledekSouboru.NeplatnyNazev -> chyba(ChybaToku.NeplatnyNazev)

            VysledekSouboru.NeplatnyCil -> chyba(ChybaToku.NeplatnyCil)

            is VysledekSouboru.Chyba -> chyba(naChybuSouboru(k.typ, ChybaToku.Priprava))
        }
    }

    private suspend fun spustSdileni(cesta: String, p: PrikazExportu) {
        try {
            sdilet(cesta)
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            logger?.w { "export sdileni vyjimka=${e::class.simpleName}" }
            chyba(ChybaToku.SdileniSelhalo)
            return
        }
        val ptatSe = operace.sdileniPotvrzuje(p)
        if (ptatSe) uloz(Faze.SDILENO_ANO) else zahodStav()
        logger?.i { "export sdileno" }
        stavFlow.value = StavToku.Hotovo(VysledekToku.Sdileno(ptatSe))
    }

    /** „Ano“ na kartě po sdílení: `potvrd`. „Ne“ i úspěch kartu zavřou. */
    fun potvrdSdileni(ano: Boolean) {
        val s = stavFlow.value as? StavToku.Hotovo
        val p = prikaz
        if (s?.vysledek !is VysledekToku.Sdileno) return
        zahodStav()
        if (ano && p != null) {
            stavFlow.value = StavToku.Pripravuje
            aplikace.launch {
                val ch = operace.potvrdSdileni(p)
                if (ch == null) stavFlow.value = StavToku.Klid else chyba(ch)
            }
        } else {
            stavFlow.value = StavToku.Klid
        }
    }

    // --- systémový výběr, zápis, ověření ---

    /** UI spustilo systémový výběr; příznak brání opakovanému spuštění po překreslení. */
    fun launcherSpusten() {
        stavFlow.update { if (it is StavToku.VybratUmisteni) it.copy(spusteno = true) else it }
    }

    /** Výsledek systémového výběru; `null` = obsluha výběr zrušila. */
    fun umisteniVybrano(soubor: PlatformFile?) {
        if (stavFlow.value !is StavToku.VybratUmisteni) return
        val p = prikaz
        val data = bajty
        if (soubor == null || p == null || data == null) {
            bajty = null
            zahodStav()
            neulozenoFlow.value = soubor == null
            stavFlow.value = if (soubor == null) StavToku.Klid else StavToku.Chyba(ChybaToku.Preruseno, p)
            return
        }
        bajty = null
        uloz(Faze.ZAPISUJE)
        stavFlow.value = StavToku.Zapisuje
        aplikace.launch { zapisAOver(soubor, data, p) }
    }

    private suspend fun zapisAOver(soubor: PlatformFile, data: ByteArray, p: PrikazExportu) {
        val delka = data.size
        val zapis = try {
            soubory.zapis(soubor, data)
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            logger?.w { "export zapis vyjimka=${e::class.simpleName}" }
            VysledekSouboru.Chyba(e::class.simpleName ?: "Exception")
        }
        when (zapis) {
            is VysledekSouboru.Ok -> {
                uloz(Faze.OVERUJE)
                stavFlow.value = StavToku.Overuje
                over(soubor, p, delka)
            }

            VysledekSouboru.NeplatnyCil -> chyba(ChybaToku.NeplatnyCil)

            VysledekSouboru.NeplatnyNazev -> chyba(ChybaToku.NeplatnyNazev)

            is VysledekSouboru.Chyba -> chyba(naChybuSouboru(zapis.typ, ChybaToku.Zapis))
        }
    }

    private suspend fun over(soubor: PlatformFile, p: PrikazExportu, zapsanoDelka: Int) {
        val vysledek = try {
            withTimeout(limitOvereni) { kontrola(soubor, p, zapsanoDelka) }
        } catch (@Suppress("SwallowedException") e: TimeoutCancellationException) {
            VysledekKontroly.Chyba(ChybaToku.Vyprselo)
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
            // OutOfMemoryError se v common kódu nedá pojmenovat; ostatní chyby jdou do logu jen typem
            val typ = e::class.simpleName
            logger?.w { "export overeni vyjimka=$typ" }
            val pamet = typ == "OutOfMemoryError"
            VysledekKontroly.Chyba(if (pamet) ChybaToku.PrilisVelkyPriOvereni else ChybaToku.Neocekavana)
        }
        when (vysledek) {
            is VysledekKontroly.Ok -> {
                zahodStav()
                logger?.i { "export hotovo ${vysledek.vysledek::class.simpleName}" }
                stavFlow.value = StavToku.Hotovo(vysledek.vysledek)
            }

            is VysledekKontroly.Chyba -> chyba(vysledek.chyba)
        }
    }

    private suspend fun kontrola(soubor: PlatformFile, p: PrikazExportu, zapsanoDelka: Int): VysledekKontroly =
        when (val c = soubory.precti(soubor, operace.limitCteni(p))) {
            is CteniSouboru.Ok -> operace.zkontroluj(p, c.bajty, zapsanoDelka)
            CteniSouboru.PrilisVelky -> VysledekKontroly.Chyba(ChybaToku.PrilisVelkyPriOvereni)
            CteniSouboru.NeplatnyCil -> VysledekKontroly.Chyba(ChybaToku.NeplatnyCil)
            is CteniSouboru.Chyba -> VysledekKontroly.Chyba(naChybuSouboru(c.typ, ChybaToku.Cteni))
        }

    private fun naChybuSouboru(typ: String, vychozi: ChybaToku): ChybaToku =
        if (typ == TYP_NEPODPOROVANO) ChybaToku.Nepodporovano else vychozi

    private fun chyba(c: ChybaToku) {
        bajty = null
        zahodStav()
        logger?.w { "export chyba ${c::class.simpleName}" }
        stavFlow.value = StavToku.Chyba(c, prikaz)
    }

    /** Zavře výsledek nebo chybu (návrat do klidu). */
    fun zavri() {
        val s = stavFlow.value
        if (s is StavToku.Hotovo || s is StavToku.Chyba) {
            if (s is StavToku.Hotovo && s.vysledek is VysledekToku.Sdileno) return
            stavFlow.value = StavToku.Klid
        }
    }

    /** „Zkusit znovu“ po chybě: znovu dialog s upozorněním pro týž příkaz (ukládání, ne sdílení). */
    fun zkusitZnovu(odlozeneDb: Int = 0) {
        val p = (stavFlow.value as? StavToku.Chyba)?.prikaz ?: return
        zahaj(p, CilAkce.ULOZIT, odlozeneDb)
    }

    fun zavriNeulozeno() {
        neulozenoFlow.value = false
    }

    private companion object {
        const val KLIC_PRIKAZ = "export.prikaz"
        const val KLIC_FAZE = "export.faze"
        const val KLIC_STAV = "export.stav"
    }
}
