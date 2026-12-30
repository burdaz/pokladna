package cz.ok3nko.pokladna.core.platform

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.crypto.EetSigner
import cz.ok3nko.eet.odesilani.EetOdesilacFactory
import kotlin.time.Duration

// Platformní rozhraní fronty EET (docs/28 kap. 2.2) – implementuje `shared` (PR 4, PR 7); v PR 6 jen fake v testech.

/**
 * Úložiště klíče certifikátu [F7]: jen klíč; certifikát (id, alias, DER, platnost) čte `core` z DB. Bez I/O při
 * vytvoření; chyby klíče se projeví v `sign()` a klasifikuje je `eet` (`EetPodpisException`). `core` před voláním
 * ověří přesný tvar aliasu `AliasKlice` (prefix prostředí DB + otisk16 certifikátu, D12) a podepisovač vytvoří
 * pro každý pokus znovu (bz 6). Požadavky na PR 4/7: (a) veřejný klíč pod aliasem musí odpovídat [certifikatDer],
 * jinak `KLIC_CHYBI`; (b) iOS `kSecAttrService` podle prostředí; (c) klíč neexportovatelný, podepisovač bez
 * kešování přes změnu certifikátu.
 */
fun interface UlozisteKlicu {
    fun podepisovac(prostredi: EetEnvironment, alias: String, certifikatDer: ByteArray): EetSigner
}

/**
 * Plánování odesílání na pozadí (docs/16 kap. 3.4, 5.12; skutečné PR 7).
 *
 * Smlouva pro PR 7 (Q-4b-2 A, 15. 12. 2026): [naplanuj] má **jeden slot na prostředí** – nový plán **nahrazuje**
 * čekající (REPLACE, jako iOS `BGTaskScheduler`), nesčítá se ani neponechává starší. `core` na tom staví: plány,
 * které musí přežít (např. pokus na `platny_od` certifikátu), obnovuje při každém blokovaném průchodu dávky a prvním
 * pokusu, takže přepsání jiným plánem nebo posun hodin vyřeší další průchod. Výjimku z [naplanuj] `core` spolkne
 * (log W) a plán zopakuje při dalším průchodu.
 */
interface PlanovacOdesilani {
    /**
     * Spustit zpracování nejdříve za [nejdrive]; nahrazuje dřívější plán téhož prostředí. Spouštěč určí
     * platforma (`PLAN`, v popředí `POPREDI`).
     */
    fun naplanuj(prostredi: EetEnvironment, nejdrive: Duration)

    /** Upozornění na hranici 24 h (R7); `core` volá jen při změně hranice, v PLAYGROUNDU nikdy [D]. */
    fun naplanujUpozorneni(prostredi: EetEnvironment, cas: Long)

    /** Zrušit upozornění; nevolá se, dokud existují odložené DB (Q8 A). */
    fun zrusUpozorneni(prostredi: EetEnvironment)

    /**
     * Zobrazit ([plati]) nebo zrušit notifikaci „aktualizujte aplikaci“ (docs/49 kap. 13); `core` volá jen při změně
     * a při prvním přepočtu, v PLAYGROUNDU nikdy. Výchozí = nic (pruh v aplikaci na ní nezávisí).
     */
    fun vyzvaAktualizace(prostredi: EetEnvironment, plati: Boolean) = Unit
}

/**
 * Parametry fronty EET – **povinný** parametr `OtevreniParametry` (bez výchozí hodnoty: zapomenutá fronta = tichý
 * release bez odesílání, docs/28 kap. 2.2).
 *
 * @param odesilace z povolených prostředí buildu (docs/27 `povoleneDb`); `vytvor` jen při otevřené politice
 * @param verzeAplikace `versionCode`; aktualizace uvolní blokace `SYSTEMOVA` a `ODPOVED_PROSTREDI`
 */
class ParametryEet private constructor(
    val odesilace: EetOdesilacFactory,
    val klice: UlozisteKlicu,
    val planovac: PlanovacOdesilani,
    val verzeAplikace: Int,
    /**
     * `false` jen z [bezOdesilani]. Instanci z registru dostane jen graf se stejnou hodnotou (docs/56 kap. 3.4), jinak
     * by zkouška na iPhonu mohla převzít jádro s odesílačem.
     */
    internal val maOdesilani: Boolean,
) {
    constructor(
        odesilace: EetOdesilacFactory,
        klice: UlozisteKlicu,
        planovac: PlanovacOdesilani,
        verzeAplikace: Int,
    ) : this(odesilace, klice, planovac, verzeAplikace, maOdesilani = true)

    companion object {
        /**
         * Zkušební režim (docs/45 kap. 3.2): odesílání neexistuje. Továrna i podepisovač vyhodí
         * [IllegalArgumentException] – jako továrna při nepovoleném prostředí; fronta je pak nikdy nezavolá,
         * protože v DB zkoušky není certifikát (a při jakémkoli volání nic neodejde).
         */
        fun bezOdesilani(planovac: PlanovacOdesilani, verzeAplikace: Int): ParametryEet = ParametryEet(
            odesilace = EetOdesilacFactory { throw IllegalArgumentException(ZPRAVA_BEZ_ODESILANI) },
            klice = UlozisteKlicu { _, _, _ -> throw IllegalArgumentException(ZPRAVA_BEZ_ODESILANI) },
            planovac = planovac,
            verzeAplikace = verzeAplikace,
            maOdesilani = false,
        )

        private const val ZPRAVA_BEZ_ODESILANI = "Zkušební režim neodesílá"
    }
}
