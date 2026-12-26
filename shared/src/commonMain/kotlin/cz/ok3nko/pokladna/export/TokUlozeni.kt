package cz.ok3nko.pokladna.export

import androidx.lifecycle.SavedStateHandle
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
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

    /**
     * UI spustí systémový výběr právě jednou ([spusteno] nastaví [TokUlozeni.launcherSpusten]). Obnovený stav s
     * `spusteno = true` (výběr běžel před smrtí procesu) UI automaticky nespouští, jen nabídne tlačítko.
     */
    data class VybratUmisteni(val nazev: String, val spusteno: Boolean = false) : StavToku

    data object Zapisuje : StavToku

    data object Overuje : StavToku

    /** [prikaz] určuje texty výsledku a karty (docs/41 E5); `null` jen u starých zápisů. */
    data class Hotovo(val vysledek: VysledekToku, val prikaz: PrikazExportu? = null) : StavToku

    /** [cil] = akce, kterou „Zkusit znovu“ zopakuje (uložit, nebo sdílet). */
    data class Chyba(val chyba: ChybaToku, val prikaz: PrikazExportu? = null, val cil: CilAkce = CilAkce.ULOZIT) :
        StavToku
}

private enum class Faze { VYBRAT, ZAPISUJE, OVERUJE, SDILENO_ANO, SDILENO_NE }

/** Jednorázový držák bajtů: vyjmutím se z něj odstraní, takže je nedrží ani stav, ani lambda, ani korutina. */
private class DrzakBajtu {
    private var data: ByteArray? = null

    var delka: Int = 0
        private set

    val prazdny: Boolean get() = data == null

    fun uloz(b: ByteArray) {
        data = b
        delka = b.size
    }

    fun vyjmi(): ByteArray? = data.also { data = null }

    fun zahod() {
        data = null
    }
}

/**
 * Držitel běžících operací zápisu a ověření: jeden na proces (Koin `single`), mimo ViewModely. Operace běží v
 * aplikačním scope a výsledek zveřejňuje tady podle klíče příkazu; ViewModel vzniklý po zániku obrazovky (bez smrti
 * procesu) se na ni připojí a převezme výsledek. `Preruseno` je jen tehdy, když v procesu žádná operace není
 * (skutečná smrt procesu). Dvě souběžné operace téhož příkazu nevzniknou. Volá se jen na hlavním vlákně.
 */
class BeziciExporty {
    private val operace = mutableMapOf<String, MutableStateFlow<StavToku>>()
    private val zmenyFlow = MutableStateFlow(0)

    /** Počitadlo dokončených zápisů a potvrzení sdílení: kdo ukazuje stav exportů, načte ho znovu. */
    val zmeny: StateFlow<Int> = zmenyFlow.asStateFlow()

    /** Zápis (s ověřením) nebo potvrzení sdílení skončilo; v `core` se mohl změnit stav exportu. */
    fun oznamZmenu() {
        zmenyFlow.update { it + 1 }
    }

    /** Běžící nebo skončená (dosud nepřevzatá) operace příkazu [klic]. */
    fun najdi(klic: String): MutableStateFlow<StavToku>? = operace[klic]

    /** Běží (ještě neskončila) operace příkazu [klic]? */
    fun bezi(klic: String): Boolean = operace[klic]?.value?.let { !jeKonec(it) } ?: false

    /** Zaregistruje novou operaci; `null`, když tentýž příkaz už běží (skončená se nahradí). */
    fun zaregistruj(klic: String): MutableStateFlow<StavToku>? {
        val stara = operace[klic]
        if (stara != null && !jeKonec(stara.value)) return null
        return MutableStateFlow<StavToku>(StavToku.Zapisuje).also { operace[klic] = it }
    }

    /** Odstraní skončenou operaci (výsledek byl převzat a zavřen). */
    fun odeber(klic: String) {
        if (operace[klic]?.value?.let(::jeKonec) == true) operace.remove(klic)
    }

    private fun jeKonec(s: StavToku) = s is StavToku.Hotovo || s is StavToku.Chyba
}

/** Výsledek systémového výběru doručený dřív, než se po obnově znovu připravil obsah. */
private class PrichoziVyber(val soubor: VybraneUmisteni?)

/** Karta po sdílení odložená, dokud obsluha dělá jinou akci; po jejím zrušení se obnoví. */
private class OdlozenaKarta(val karta: StavToku.Hotovo, val stavPripravy: String?)

/**
 * Tok „připravit → vybrat umístění → zapsat → zpětně přečíst → ověřit“ nebo „připravit → sdílet“ (docs/40 kap. 4.2).
 *
 * Instance na ViewModelu. Příprava běží v [vmScope], zápis a ověření v [aplikace] (odchod z obrazovky je nezruší;
 * výsledek se zapíše do DB i bez ViewModelu). Změny stavu a `SavedStateHandle` probíhají na [hlavni]; mimo něj jen
 * I/O a kontrola. Zpětné čtení je samostatná úloha v [aplikace] na [io] (výjimka zachycená uvnitř): limit
 * [limitOvereni] se uplatní jen na čekání na výsledek, i když čtení samo blokuje; pozdní výsledek se zahodí.
 * Obecný: nezná `Export` ani `core`, o limitu, kontrole, textech a potvrzení sdílení rozhoduje [OperaceExportu]
 * podle příkazu (docs/41 E3–E7).
 *
 * `SavedStateHandle` nese jen příkaz (druh + rok + id), cíl, fázi, příznak spuštěného výběru a krátký stav
 * poslední přípravy; nikdy bajty, URI ani cesty. Po smrti procesu ve [Faze.VYBRAT] se obsah připraví znovu (bez
 * nového `zalozRocni`; výsledek výběru doručený během přípravy se podrží a použije až po ní), ve [Faze.ZAPISUJE] a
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
    private val hlavni: CoroutineDispatcher = Dispatchers.Main.immediate,
    private val io: CoroutineDispatcher = Dispatchers.Default,
    private val bezici: BeziciExporty = BeziciExporty(),
) {
    private val stavFlow = MutableStateFlow<StavToku>(StavToku.Klid)
    val stav: StateFlow<StavToku> = stavFlow.asStateFlow()

    /** Příkaz posledního toku (i po zrušeném výběru umístění), s doplněným id založeného exportu. */
    val posledniPrikaz: PrikazExportu? get() = prikaz

    private val neulozenoFlow = MutableStateFlow(false)

    /** Obsluha zrušila systémový výběr: „Neuloženo“ (info, zavře [zavriNeulozeno]). */
    val neulozeno: StateFlow<Boolean> = neulozenoFlow.asStateFlow()

    private val drzak = DrzakBajtu()
    private var prikaz: PrikazExportu? = null
    private var cil: CilAkce = CilAkce.ULOZIT
    private var stavPripravy: String? = null
    private var obnovenoSpusteno = false
    private var prichozi: PrichoziVyber? = null
    private var odlozena: OdlozenaKarta? = null

    /** Název kopie z `pripravUlozeni` (iOS), která čeká na výsledek výběru; po něm se smaže. */
    private var nazevUlozeni: String? = null

    /** Druh textů právě běžícího (nebo posledního) příkazu: UI podle něj volí texty průběhu. */
    val druhTextu: DruhTextuExportu? get() = prikaz?.druhTextu

    /** Jen pro testy: drží tok ještě bajty exportu? (po zápisu nesmí). */
    internal val drziBajty: Boolean get() = !drzak.prazdny

    init {
        obnov()
        // ViewModel zanikl ve výběru (odchod z obrazovky): nepoužitá kopie (celá záloha) se smaže hned, ne až úklidem
        vmScope.coroutineContext[Job]?.invokeOnCompletion { runCatching { zahodKopii() } }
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
                obnovenoSpusteno = handle.get<String>(KLIC_SPUSTENO) != null
                pripravuj()
            }

            Faze.ZAPISUJE, Faze.OVERUJE -> {
                val beh = bezici.najdi(p.zakoduj())
                if (beh != null) {
                    // obrazovka zanikla bez smrti procesu: operace běží dál v aplikačním scope, převezmeme ji
                    prikaz = p
                    zrcadli(beh)
                } else {
                    zahodStav()
                    stavFlow.value = StavToku.Chyba(ChybaToku.Preruseno, p)
                }
            }

            Faze.SDILENO_ANO -> stavFlow.value = StavToku.Hotovo(VysledekToku.Sdileno(ptatSe = true), p)

            Faze.SDILENO_NE -> stavFlow.value = StavToku.Hotovo(VysledekToku.Sdileno(ptatSe = false), p)
        }
    }

    private fun zahodStav() {
        handle.remove<String>(KLIC_PRIKAZ)
        handle.remove<String>(KLIC_FAZE)
        handle.remove<String>(KLIC_STAV)
        handle.remove<String>(KLIC_SPUSTENO)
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
        val aktualni = stavFlow.value
        if (aktualni is StavToku.Hotovo && aktualni.vysledek is VysledekToku.Sdileno && aktualni.vysledek.ptatSe) {
            odlozena = OdlozenaKarta(aktualni, stavPripravy)
        }
        neulozenoFlow.value = false
        stavFlow.value = StavToku.PotvrditUdaje(prikaz, cil, odlozeneDb)
    }

    private fun lzeZahajit() = when (stavFlow.value) {
        StavToku.Klid, is StavToku.PotvrditUdaje, is StavToku.Hotovo, is StavToku.Chyba -> true
        else -> false
    }

    fun zrusit() {
        if (stavFlow.value is StavToku.PotvrditUdaje) {
            stavFlow.value = StavToku.Klid
            obnovKartu()
        }
    }

    /** Zrušení jiné akce vrátí kartu po sdílení, která čeká na odpověď. */
    private fun obnovKartu() {
        val o = odlozena ?: return
        odlozena = null
        prikaz = o.karta.prikaz
        stavPripravy = o.stavPripravy
        uloz(Faze.SDILENO_ANO)
        stavFlow.value = o.karta
    }

    /** „Pokračovat“ v dialogu. */
    fun pokracuj() {
        val s = stavFlow.value as? StavToku.PotvrditUdaje ?: return
        prikaz = s.prikaz
        cil = s.cil
        stavPripravy = null
        obnovenoSpusteno = false
        prichozi = null
        pripravuj()
    }

    private fun pripravuj() {
        val p = prikaz ?: return
        stavFlow.value = StavToku.Pripravuje
        vmScope.launch(hlavni) {
            when (val v = operace.priprav(p, stavPripravy)) {
                is VysledekPripravy.Chyba -> chyba(v.chyba, v.prikaz)
                is VysledekPripravy.Ok -> pripraveno(v.soubor)
            }
        }
    }

    private suspend fun pripraveno(s: PripravenySoubor) {
        prikaz = s.prikaz
        stavPripravy = s.stav
        if (cil == CilAkce.ULOZIT && bezici.bezi(s.prikaz.zakoduj())) {
            // ještě před systémovým výběrem: ten by založil prázdný soubor, do kterého se nic nezapíše
            chyba(ChybaToku.JizBezi)
            return
        }
        if (cil == CilAkce.ULOZIT) {
            // iOS: hotová kopie pro systémový výběr (asCopy) ještě před ním; Android nic nedělá
            val chybaKopie = pripravKopii(s)
            if (chybaKopie != null) {
                chyba(chybaKopie)
                return
            }
            nazevUlozeni = s.nazev
        }
        drzak.uloz(s.bajty)
        if (cil == CilAkce.ULOZIT) {
            uloz(Faze.VYBRAT)
            val spusteno = obnovenoSpusteno
            obnovenoSpusteno = false
            stavFlow.value = StavToku.VybratUmisteni(s.nazev, spusteno)
            // výsledek výběru doručený během přípravy (po obnově) se použije teď
            prichozi?.let {
                prichozi = null
                umisteniVybrano(it.soubor)
            }
        } else {
            sdilej(s)
        }
    }

    /** `null` = kopie připravená (nebo platforma žádnou nepotřebuje), jinak chyba přípravy. */
    private suspend fun pripravKopii(s: PripravenySoubor): ChybaToku? {
        val k = try {
            soubory.pripravUlozeni(s.nazev, s.bajty)
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            logger?.w { "export priprava kopie vyjimka=${e::class.simpleName}" }
            VysledekSouboru.Chyba(e::class.simpleName ?: "Exception")
        }
        return when (k) {
            is VysledekSouboru.Ok -> null
            VysledekSouboru.NeplatnyNazev -> ChybaToku.NeplatnyNazev
            VysledekSouboru.NeplatnyCil -> ChybaToku.Priprava
            is VysledekSouboru.Chyba -> naChybuSouboru(k.typ, ChybaToku.Priprava)
        }
    }

    /** Smaže kopii z `pripravUlozeni`; `false` = nejde smazat (i výjimka). */
    private suspend fun uvolniKopii(nazev: String): Boolean = try {
        soubory.uvolniUlozeni(nazev)
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        logger?.w { "export uvolneni kopie vyjimka=${e::class.simpleName}" }
        false
    }

    /** Kopie, která se do cíle nezkopíruje (zrušený výběr, `JizBezi`): smazat hned, jinak ji uklidí úklid po 24 h. */
    private fun zahodKopii() {
        val n = nazevUlozeni ?: return
        nazevUlozeni = null
        aplikace.launch(hlavni) { uvolniKopii(n) }
    }

    // --- sdílení ---

    private suspend fun sdilej(s: PripravenySoubor) {
        val data = drzak.vyjmi() ?: return
        when (val k = soubory.kopieProSdileni(s.nazev, data)) {
            is VysledekSouboru.Ok -> {
                val cesta = k.cesta
                if (cesta == null) chyba(ChybaToku.Priprava) else spustSdileni(cesta, s.prikaz, data.size.toLong())
            }

            VysledekSouboru.NeplatnyNazev -> chyba(ChybaToku.NeplatnyNazev)

            VysledekSouboru.NeplatnyCil -> chyba(ChybaToku.NeplatnyCil)

            is VysledekSouboru.Chyba -> chyba(naChybuSouboru(k.typ, ChybaToku.Priprava))
        }
    }

    private suspend fun spustSdileni(cesta: String, p: PrikazExportu, velikost: Long) {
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
        odlozena = null
        logger?.i { "export sdileno" }
        // velikost jen u zálohy: UI nad 15 MiB varuje, že e-mailová služba soubor nemusí přijmout (docs/41 kap. 2.3)
        val zobrazVelikost = if (p.druhTextu == DruhTextuExportu.ZALOHA) velikost else 0L
        // kontrola obnovitelnosti zálohy (docs/41 kap. 3.1) se ukáže i u sdílené zálohy
        val varovani = p.druhTextu == DruhTextuExportu.ZALOHA && OperaceZalohy.varovani(stavPripravy)
        stavFlow.value = StavToku.Hotovo(VysledekToku.Sdileno(ptatSe, zobrazVelikost, varovani), p)
    }

    /**
     * „Ano“ na kartě po sdílení: `potvrd`; po úspěchu klid, po neúspěchu karta zůstane (jde odpovědět znovu).
     * „Ne“ kartu zavře.
     */
    fun potvrdSdileni(ano: Boolean) {
        val karta = stavFlow.value as? StavToku.Hotovo
        if (karta?.vysledek !is VysledekToku.Sdileno) return
        val p = karta.prikaz ?: prikaz
        if (ano && p != null) {
            stavFlow.value = StavToku.Pripravuje
            val stavP = stavPripravy
            aplikace.launch(hlavni) {
                val ch = operace.potvrdSdileni(p, stavP)
                bezici.oznamZmenu()
                if (ch == null) {
                    zahodStav()
                    stavFlow.value = StavToku.Klid
                } else {
                    logger?.w { "export potvrzeni sdileni ${ch::class.simpleName}" }
                    stavFlow.value = karta
                }
            }
        } else {
            zahodStav()
            stavFlow.value = StavToku.Klid
        }
    }

    // --- systémový výběr, zápis, ověření ---

    /** UI spustilo systémový výběr; příznak brání opakovanému spuštění po překreslení i po obnově procesu. */
    fun launcherSpusten() {
        if (stavFlow.value is StavToku.VybratUmisteni) handle[KLIC_SPUSTENO] = "1"
        stavFlow.update { if (it is StavToku.VybratUmisteni) it.copy(spusteno = true) else it }
    }

    /** Tlačítko „Vybrat umístění“ po obnově: výběr se spustí znovu. */
    fun znovuVybrat() {
        handle.remove<String>(KLIC_SPUSTENO)
        stavFlow.update { if (it is StavToku.VybratUmisteni) it.copy(spusteno = false) else it }
    }

    /** Výsledek systémového výběru; `null` = obsluha výběr zrušila. Během přípravy (po obnově) se podrží. */
    fun umisteniVybrano(soubor: VybraneUmisteni?) {
        val s = stavFlow.value
        val p = prikaz
        when {
            s == StavToku.Pripravuje && cil == CilAkce.ULOZIT && p != null -> prichozi = PrichoziVyber(soubor)
            s !is StavToku.VybratUmisteni -> Unit
            soubor == null || p == null || drzak.prazdny -> zrusVyber(soubor == null, p)
            else -> spustZapis(soubor, p)
        }
    }

    private fun zrusVyber(zruseno: Boolean, p: PrikazExportu?) {
        zahodKopii()
        drzak.zahod()
        zahodStav()
        neulozenoFlow.value = zruseno
        stavFlow.value = if (zruseno) StavToku.Klid else StavToku.Chyba(ChybaToku.Preruseno, p)
        if (zruseno) obnovKartu()
    }

    private fun spustZapis(soubor: VybraneUmisteni, p: PrikazExportu) {
        odlozena = null
        val beh = bezici.zaregistruj(p.zakoduj())
        if (beh == null) {
            // tentýž příkaz už v procesu běží (do jiného cíle): převzít jeho výsledek by tvrdilo „zkontrolováno“
            // o nově vybraném souboru, do kterého se nic nezapsalo
            zahodKopii()
            chyba(ChybaToku.JizBezi)
            return
        }
        val kopie = nazevUlozeni
        nazevUlozeni = null
        uloz(Faze.ZAPISUJE)
        zrcadli(beh, aplikace)
        aplikace.launch(hlavni) {
            zapisAOver(soubor, p, beh, kopie)
            bezici.oznamZmenu()
        }
    }

    /**
     * Přenáší stav operace z držitele do tohoto toku až do jejího konce; skončí-li, zahodí uložený stav. Tok, který
     * operaci spustil, ji sleduje v [aplikace] (dokončí se i po zániku ViewModelu); tok, který se na ni jen připojil,
     * ve [vmScope].
     */
    private fun zrcadli(beh: StateFlow<StavToku>, scope: CoroutineScope = vmScope) {
        scope.launch(hlavni) {
            beh.onEach { s ->
                stavFlow.value = s
                if (s is StavToku.Hotovo || s is StavToku.Chyba) {
                    drzak.zahod()
                    zahodStav()
                    odlozena = null
                }
            }.first { it is StavToku.Hotovo || it is StavToku.Chyba }
        }
    }

    private fun chybaBehu(beh: MutableStateFlow<StavToku>, c: ChybaToku) {
        logger?.w { "export chyba ${c::class.simpleName}" }
        beh.value = StavToku.Chyba(c, prikaz, cil)
    }

    private suspend fun zapisAOver(
        soubor: VybraneUmisteni,
        p: PrikazExportu,
        beh: MutableStateFlow<StavToku>,
        kopie: String?,
    ) {
        val delka = drzak.delka
        // iOS: vlastní kopie se smaže dřív, než se čte cíl; kdyby zůstala, ověření by mohlo přečíst ji (B1b)
        if (kopie != null && !uvolniKopii(kopie)) {
            drzak.zahod()
            chybaBehu(beh, ChybaToku.Zapis)
            return
        }
        val zapis = try {
            soubory.zapis(soubor, requireNotNull(drzak.vyjmi()))
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            logger?.w { "export zapis vyjimka=${e::class.simpleName}" }
            VysledekSouboru.Chyba(e::class.simpleName ?: "Exception")
        }
        when (zapis) {
            is VysledekSouboru.Ok -> {
                uloz(Faze.OVERUJE)
                beh.value = StavToku.Overuje
                over(soubor, p, delka, beh)
            }

            VysledekSouboru.NeplatnyCil -> chybaBehu(beh, ChybaToku.NeplatnyCil)

            VysledekSouboru.NeplatnyNazev -> chybaBehu(beh, ChybaToku.NeplatnyNazev)

            is VysledekSouboru.Chyba -> chybaBehu(beh, naChybuSouboru(zapis.typ, ChybaToku.Zapis))
        }
    }

    private suspend fun over(
        soubor: VybraneUmisteni,
        p: PrikazExportu,
        zapsanoDelka: Int,
        beh: MutableStateFlow<StavToku>,
    ) {
        val stavP = stavPripravy
        val limit = operace.limitCteni(p)
        // čtení je samostatná úloha: i blokující čtení nezdrží limit, pozdní výsledek se zahodí
        val cteni = aplikace.async(io) { cti(soubor, limit) }
        val vysledek = try {
            withTimeout(limitOvereni) { kontrola(cteni.await(), p, zapsanoDelka, stavP) }
        } catch (@Suppress("SwallowedException") e: TimeoutCancellationException) {
            cteni.cancel()
            VysledekKontroly.Chyba(ChybaToku.Vyprselo)
        } catch (e: CancellationException) {
            cteni.cancel()
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
            logger?.w { "export overeni vyjimka=${e::class.simpleName}" }
            val pamet = jeNedostatekPameti(e)
            VysledekKontroly.Chyba(if (pamet) ChybaToku.PrilisVelkyPriOvereni else ChybaToku.Neocekavana)
        }
        when (vysledek) {
            is VysledekKontroly.Ok -> {
                logger?.i { "export hotovo ${vysledek.vysledek::class.simpleName}" }
                beh.value = StavToku.Hotovo(vysledek.vysledek, p)
            }

            is VysledekKontroly.Chyba -> chybaBehu(beh, vysledek.chyba)
        }
    }

    /** Čtení s výjimkou zachycenou uvnitř úlohy (nepropaguje se do nadřazeného scope). */
    private suspend fun cti(soubor: VybraneUmisteni, limit: Int): CteniSouboru = try {
        soubory.precti(soubor, limit)
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
        logger?.w { "export cteni vyjimka=${e::class.simpleName}" }
        if (jeNedostatekPameti(e)) CteniSouboru.PrilisVelky else CteniSouboru.Chyba(e::class.simpleName ?: "Throwable")
    }

    private suspend fun kontrola(
        c: CteniSouboru,
        p: PrikazExportu,
        zapsanoDelka: Int,
        stavP: String?,
    ): VysledekKontroly = when (c) {
        is CteniSouboru.Ok -> operace.zkontroluj(p, c.bajty, zapsanoDelka, stavP)
        CteniSouboru.PrilisVelky -> VysledekKontroly.Chyba(ChybaToku.PrilisVelkyPriOvereni)
        CteniSouboru.NeplatnyCil -> VysledekKontroly.Chyba(ChybaToku.NeplatnyCil)
        is CteniSouboru.Chyba -> VysledekKontroly.Chyba(naChybuSouboru(c.typ, ChybaToku.Cteni))
    }

    private fun naChybuSouboru(typ: String, vychozi: ChybaToku): ChybaToku =
        if (typ == TYP_NEPODPOROVANO) ChybaToku.Nepodporovano else vychozi

    private fun chyba(c: ChybaToku, p: PrikazExportu? = null) {
        drzak.zahod()
        zahodStav()
        odlozena = null
        // id exportu založeného před chybou se zachová: „Zkusit znovu“ nezaloží další
        if (p != null) prikaz = p
        logger?.w { "export chyba ${c::class.simpleName}" }
        stavFlow.value = StavToku.Chyba(c, prikaz, cil)
    }

    /** Zavře výsledek nebo chybu (návrat do klidu). */
    fun zavri() {
        val s = stavFlow.value
        if (s is StavToku.Hotovo || s is StavToku.Chyba) {
            if (s is StavToku.Hotovo && s.vysledek is VysledekToku.Sdileno) return
            // JizBezi patří operaci, kterou tento tok nespustil: její výsledek si má převzít ten, kdo ji spustil
            val cizi = s is StavToku.Chyba && s.chyba == ChybaToku.JizBezi
            if (!cizi) prikaz?.let { bezici.odeber(it.zakoduj()) }
            stavFlow.value = StavToku.Klid
        }
    }

    /** „Zkusit znovu“ po chybě: znovu dialog s upozorněním pro týž příkaz a tutéž akci (uložit, nebo sdílet). */
    fun zkusitZnovu(odlozeneDb: Int = 0) {
        val s = stavFlow.value as? StavToku.Chyba ?: return
        val p = s.prikaz ?: return
        zahaj(p, s.cil, odlozeneDb)
    }

    fun zavriNeulozeno() {
        neulozenoFlow.value = false
    }

    private companion object {
        const val KLIC_PRIKAZ = "export.prikaz"
        const val KLIC_FAZE = "export.faze"
        const val KLIC_STAV = "export.stav"
        const val KLIC_SPUSTENO = "export.spusteno"
    }
}

/** `OutOfMemoryError` se v common kódu nedá pojmenovat; pozná se podle názvu typu (na Androidu `java.lang`). */
internal fun jeNedostatekPameti(e: Throwable): Boolean = e::class.simpleName == "OutOfMemoryError"
