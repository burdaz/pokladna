package cz.ok3nko.pokladna.printing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Stav Bluetooth pro obrazovku Tiskárna (docs/47 kap. 10.2). */
internal enum class StavBluetoothUi {
    /** Telefon Bluetooth nemá (nebo platforma tisk zatím neumí). */
    NEDOSTUPNY,

    /** Chybí `BLUETOOTH_CONNECT` („Zařízení v okolí“). */
    CHYBI_OPRAVNENI,
    VYPNUTY,
    ZAPNUTY,

    /** Omezený správcem telefonu nebo rodičovskou kontrolou (jen iOS); v aplikaci to obsluha nezmění. */
    OMEZENY,
}

/**
 * Chyba, kterou obsluha mezitím odstranila povolením oprávnění nebo zapnutím Bluetooth (obrazovky Účtenka i
 * Tiskárna). Tisk se po tom sám nespouští (docs/47 kap. 13.4, O5).
 */
internal fun ChybaTisku.pominula(bluetooth: StavBluetoothUi): Boolean = when (this) {
    ChybaTisku.CHYBI_OPRAVNENI -> bluetooth != StavBluetoothUi.CHYBI_OPRAVNENI
    ChybaTisku.BT_VYPNUTY -> bluetooth == StavBluetoothUi.ZAPNUTY
    ChybaTisku.BT_OMEZENY -> bluetooth != StavBluetoothUi.OMEZENY
    else -> false
}

/** Co umí platforma. */
internal interface BluetoothPlatformy {
    /** iPhone: jiné názvy oprávnění a kroky v textech (docs/53 kap. 6.3); SPP ani párování tam nejsou. */
    val ios: Boolean get() = false

    fun stav(): StavBluetoothUi

    /** Systémová žádost o oprávnění; po jejím skončení platforma zavolá [BluetoothStav.poZadosti]. */
    fun zadejOpravneni()

    /** Systémový dotaz „Zapnout Bluetooth?“; `false` = nešel otevřít. */
    fun zapni(): Boolean

    /** Nastavení telefonu › Bluetooth (párování); `false` = nešlo otevřít. */
    fun otevriParovani(): Boolean

    /** Nastavení aplikace v telefonu (trvale zamítnuté oprávnění); `false` = nešlo otevřít. */
    fun otevriNastaveniAplikace(): Boolean

    /** Smí se hledat v okolí (Android: `BLUETOOTH_SCAN`, žádá se až s hledáním, docs/47 kap. 13.2). */
    fun smiHledat(): Boolean = true

    /** Systémová žádost o oprávnění k hledání; po jejím skončení platforma zavolá [BluetoothStav.poZadostiHledani]. */
    fun zadejHledani() = Unit
}

/**
 * Stav a kroky Bluetooth bez ukládání (vzor `OznameniStav`). Trvalé zamítnutí nejde předem poznat, proto rozhoduje
 * výsledek žádosti: skončí-li bez povolení, přibude cesta do nastavení aplikace.
 */
internal class BluetoothStav(private val platforma: BluetoothPlatformy) {
    val ios: Boolean get() = platforma.ios

    var stav by mutableStateOf(platforma.stav())
        private set
    var odmitnuto by mutableStateOf(false)
        private set

    /** Nastavení telefonu nešlo otevřít: UI ukáže slovní návod. */
    var nastaveniSelhalo by mutableStateOf(false)
        private set

    /** Oprávnění k hledání v okolí (BLE). */
    var hledaniPovoleno by mutableStateOf(platforma.smiHledat())
        private set

    /** Žádost o hledání skončila bez povolení: UI nabídne nastavení aplikace. */
    var hledaniOdmitnuto by mutableStateOf(false)
        private set

    /** Návrat na obrazovku (i z nastavení telefonu). */
    fun obnov() {
        stav = platforma.stav()
        hledaniPovoleno = platforma.smiHledat()
        if (stav != StavBluetoothUi.CHYBI_OPRAVNENI) odmitnuto = false
        if (hledaniPovoleno) hledaniOdmitnuto = false
        if (stav == StavBluetoothUi.ZAPNUTY) nastaveniSelhalo = false
    }

    fun povolitHledani() = platforma.zadejHledani()

    fun poZadostiHledani() {
        obnov()
        hledaniOdmitnuto = !hledaniPovoleno
    }

    fun povolit() = platforma.zadejOpravneni()

    fun poZadosti() {
        obnov()
        odmitnuto = stav == StavBluetoothUi.CHYBI_OPRAVNENI
    }

    fun zapnout() {
        nastaveniSelhalo = !platforma.zapni()
    }

    fun otevriParovani() {
        nastaveniSelhalo = !platforma.otevriParovani()
    }

    fun otevriNastaveniAplikace() {
        nastaveniSelhalo = !platforma.otevriNastaveniAplikace()
    }
}

/** [BluetoothStav] pro tuto obrazovku; stav se obnoví při každém návratu. */
@Composable
internal expect fun rememberBluetooth(): BluetoothStav
