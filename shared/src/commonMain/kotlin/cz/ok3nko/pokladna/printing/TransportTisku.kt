package cz.ok3nko.pokladna.printing

import kotlinx.coroutines.flow.Flow

/**
 * Nalezená nebo spárovaná tiskárna. [konecAdresy] = poslední 2 bajty pro UI; `toString` bez adresy a názvu.
 *
 * @property pravdepodobneTiskarna známá tisková služba nebo třída zařízení IMAGING; jinak se před prvním
 * odesláním zeptáme (B1)
 * @property jineZarizeni podle třídy to tiskárna nejspíš není (sluchátka, telefon, počítač…): UI ho ukáže jen pod
 * „Zobrazit všechna zařízení“
 */
class KandidatTiskarny(
    val druh: DruhPripojeni,
    val adresa: String,
    val nazev: String,
    val konecAdresy: String,
    val rssi: Int?,
    val pravdepodobneTiskarna: Boolean,
    val jineZarizeni: Boolean = false,
) {
    override fun toString() = "KandidatTiskarny(druh=$druh, tiskarna=$pravdepodobneTiskarna)"
}

/** Transport jednoho druhu připojení (BLE: docs/47 kap. 5.1, SPP: kap. 5.2). */
interface TransportTisku {
    val druh: DruhPripojeni

    /** Průběžně doplňovaný seznam, nejvýš [SberKandidatu.MAX] položek. */
    fun kandidati(trvaniMs: Long): Flow<List<KandidatTiskarny>>

    /**
     * Připojí se k tiskárně z profilu. Zrušení korutiny (i timeout volajícího) spojení zavře a nic nenechá otevřené:
     * výsledek zahozený zrušením si transport uklidí sám.
     */
    suspend fun pripoj(p: ProfilTiskarny): VysledekPripojeni

    /** Ukončí běžící hledání v tomto procesu (před připojením jakýmkoli transportem); vrátí se až po ukončení. */
    suspend fun zastavHledani() = Unit
}

sealed interface VysledekPripojeni {
    /**
     * @property zjistenyBle cíl zápisu po discovery: u BLE povinný a vybraný s ohledem na `profil.ble`
     * ([VyberCharakteristiky.vyber] s uloženým cílem), u SPP `null`
     * @property maxZapisB nejdelší zápis spojení (blok = `min(paketB, maxZapisB)`, nejméně 20)
     * @property zabezpecene jen do logu (`null` = neznámo)
     */
    class Ok(val spojeni: PripojeniTisku, val zjistenyBle: BleCil?, val maxZapisB: Int, val zabezpecene: Boolean?) :
        VysledekPripojeni {
        override fun toString() = "VysledekPripojeni.Ok"
    }

    data object Nedostupna : VysledekPripojeni

    data object Nekompatibilni : VysledekPripojeni

    /** [typ] je jen název typu chyby, nikdy její text. */
    data class Chyba(val typ: String) : VysledekPripojeni
}

/**
 * Otevřené spojení. Z tiskárny se čte jen potvrzení konce úlohy ([prijem], docs/47 kap. 13.4); hodnoty bajtů se
 * nevykládají ani nelogují.
 */
interface PripojeniTisku {
    /** Příjem od tiskárny; `null` = transport nečte (BLE) a dotaz na stav se neposílá. */
    val prijem: PrijemTisku? get() = null

    /**
     * `false` = spojení se rozpadlo; služba se ptá na konci dotisku, aby odpojení po posledním bloku nedalo „Hotovo“.
     * Transport, který to hlásí jen výjimkou zápisu nebo čtení, nechává `true`.
     */
    val spojeno: Boolean get() = true

    /**
     * Zapíše jeden blok (nejvýš `maxZapisB`). **Musí jít zrušit:** blokující transport při zrušení korutiny zavře
     * socket, jinak by watchdog (10 s) neměl účinek.
     *
     * Chyby spojení (odpojení, I/O) hlásí obyčejnou výjimkou (`Exception`, ne `RuntimeException`); služba z ní udělá
     * „přerušeno“ nebo „nedostupná“. [ZapisOdmitnut] = tiskárna zápis nepřijímá. `RuntimeException` se bere jako
     * chyba programu.
     */
    suspend fun zapis(blok: ByteArray)

    /**
     * **Musí jít zrušit** jako [zapis]: služba čeká nejvýš 5 s, ale blokující zavření by dál drželo zámek a další
     * tisk by nešel spustit.
     */
    suspend fun zavri()
}

/** Příjem od tiskárny. */
interface PrijemTisku {
    /**
     * Přečte do [cil] dostupné bajty (nejvýš `cil.size`), vrací jejich počet, 0 = nic; **neblokuje**. Chyba spojení =
     * výjimka jako u [PripojeniTisku.zapis] (musí jít zrušit stejným způsobem).
     */
    suspend fun precti(cil: ByteArray): Int
}

/** Tiskárna zápis odmítla (např. chybí párování): služba hlásí „nekompatibilní“. */
class ZapisOdmitnut : Exception()

/** Zámek tisku mezi procesy (pokladna a zkouška, docs/47 D13). */
interface ZamekTisku {
    /** Spustí [blok] se zámkem a uvolní ho; `null` = drží ho jiný proces. */
    suspend fun <T> pod(blok: suspend () -> T): T?
}
