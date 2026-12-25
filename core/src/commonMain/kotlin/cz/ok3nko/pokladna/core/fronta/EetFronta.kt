package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.pokladna.core.model.DuvodPokusu
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.StavPokusu
import cz.ok3nko.pokladna.core.model.TrzbaId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlin.time.Duration

/**
 * Fronta EET jedné DB (docs/28 kap. 2.1, docs/16 kap. 5). Stav tržby i pokusu je jen v DB; v paměti zůstává globální
 * backoff, stav dávky a čekající požadavky. Tržba se nikdy neodešle do jiného prostředí, než ve kterém vznikla (R1).
 */
interface EetFronta {
    /** Souhrn pro UI a plánování; počítá se průběžně ve scope core. Po zavření `aktivni = Neaktivni(ZAVRENO)`. */
    val stav: StateFlow<StavFronty>

    /**
     * [stav] po přepočtu, který začal až po zavolání (docs/52 kap. 4.5, iOS po dávce na pozadí): přepočet [stav] běží
     * asynchronně, takže hned po návratu ze [zpracuj] může [stav] ještě nést stav před dávkou (nebo
     * `prepocteno = false` po novém otevření DB). Jen čtení, nic nezařazuje navíc; po zavření nebo selhání přepočtu
     * vrací poslední známý [stav] (pak může být `prepocteno = false`). Výchozí implementace = [stav].
     */
    suspend fun aktualniStav(): StavFronty = stav.value

    /** Živý stav tržby; po zavření DB Flow skončí. */
    fun stavTrzby(id: TrzbaId): Flow<StavEetTrzby>

    /**
     * Požadavek na dávku (N4, F9, docs/28 kap. 6.1): čeká na výsledek průchodu dávky. Zrušení volajícího odebere jen
     * jeho požadavek – dávku ani běžící HTTP nikdy neruší. Nikdy nehází kromě zrušení volajícího.
     * [limit] = rozpočet úlohy na pozadí (iOS BG ≈ 25 s); bez limitu (i nekonečný) čeká do konce průchodu.
     */
    suspend fun zpracuj(spoustec: Spoustec, limit: Duration? = null): VysledekDavky

    /**
     * `ODMITNUTA` → `CEKA` se stejnými Daty; audit `ZASAH_ODMITNUTA("trzba=<id>;pokus=<maxId>")` v téže transakci.
     * Pak zařadí interní požadavek `RUCNE` a **nečeká** na odeslání: `Ok` = zásah je zapsaný, ne tržba odeslaná.
     */
    suspend fun znovuZaradit(id: TrzbaId): ZasahVysledek

    /**
     * Hromadné [znovuZaradit] (R29, docs/38 kap. 3): všechny tržby `ODMITNUTA` s `id ≤ max` v jedné transakci s jedním
     * auditem `ZASAH_ODMITNUTA("vse;do=<max>;pokus=<maxId>")`. Žádná odmítnutá → `NeniCo`, [HromadnyZasah.pocet] = 0,
     * bez auditu. Pak `RUCNE` bez čekání; spouštěč a přepočet se po commitu zařadí i při zrušení volajícího
     * (`NonCancellable`); totéž u [znovuZaradit]. Výjimka až po commitu vrátí skutečný [HromadnyZasah.pocet]
     * s `Chyba`. Data se nemění; opakovaný kód 2, 3, 7 nebo `FAULT_CLIENT` 2× po sobě založí blokaci `SYSTEMOVA`
     * (uvolnitelnou [uvolnitBlokaci]).
     */
    suspend fun znovuZaraditVse(): HromadnyZasah

    /**
     * Zásah u blokací z pokusů: `ZASAH_BLOKACE("blokace=<B>;pokus=<maxId>")`. Řez je **globální** (docs/16 kap. 5.3,
     * docs/28 kap. 5.1, op 8): uvolní všechny blokace odvozené z pokusů do `maxId`, ne jen [b] (bz 5 – schválený
     * návrh). Pak zařadí interní požadavek `RUCNE` a nečeká: `Ok` = zásah zapsaný, ne odesláno.
     */
    suspend fun uvolnitBlokaci(b: Blokace): ZasahVysledek
}

/** Blokace fronty (docs/28 kap. 5); hlavní = nejnižší [priorita]. */
@Suppress("MagicNumber") // priorita = pořadí hlavní blokace podle docs/28 kap. 2.1
enum class Blokace(val priorita: Int) {
    PROSTREDI_NEPOVOLENO(0),
    CERT_NEPOUZITELNY(1),
    PODPIS(2),
    CERTIFIKAT_ODMITNUT(3),
    ODPOVED_PROSTREDI(4),
    SYSTEMOVA(5),
    EIC(6),
}

/** Proč fronta neodesílá; [CHYBA] = smyčka dávky skončila mimo zavírání (chyba programu, review PR 6). */
enum class DuvodNeaktivity { JEN_OVERENI, ZAVRENO, POSKOZENA, CHYBA }

/** Činnost fronty. */
sealed interface AktivitaFronty {
    data object Bezi : AktivitaFronty

    data object Necinna : AktivitaFronty

    data class Neaktivni(val duvod: DuvodNeaktivity) : AktivitaFronty
}

/** Pásmo konce platnosti certifikátu (docs/49 kap. 2.1); prahy v [PrahyCertifikatu]. */
enum class PasmoCertifikatu { BRZY, VELMI_BRZY, NEPOUZITELNY }

/** Konec platnosti aktivního certifikátu, je-li do 30 dnů nebo už je. */
data class KonecCertifikatu(val pasmo: PasmoCertifikatu, val platnyDo: Long)

/**
 * Souhrn fronty (docs/28 kap. 2.1, 8). Lhůty od `tedRef = max(teď, čas FS, ověřený dat_prij)` [F5]; `CEKA`
 * i `ODMITNUTA` se počítají do [po24h]/[po48h] (R7), tržba s `dat_trzby > tedRef + 300 s` do [po24h]
 * i [vBudoucnosti]. Odchylka času tu není: jen `PokladnaCore.cas` (PR 8, docs/29 O-C6).
 */
data class StavFronty(
    val aktivni: AktivitaFronty,
    val cekajici: Int,
    val odmitnute: Int,
    val po24h: Int,
    val po48h: Int,
    val vBudoucnosti: Int,
    /** D3 [F4]: tržby `CEKA` s ≥ 5 pokusy s kódem 8, první starší než 24 h. */
    val opakovana8: Int,
    val nejstarsiBezPok: Long?,
    val blokace: Set<Blokace>,
    /** N14: čas automatického pokusu při blokaci `PODPIS` (s od epochy). */
    val podpisAutomatPo: Long?,
    val posledniPrijeti: Long?,
    /** Zbývající globální backoff (informace pro UI). */
    val backoffDoMs: Long?,
    /**
     * Noční rozhodnutí (vstupy F10 (a)): poslední pokusy fronty skončily ≥ [OPAKOVANA_CHYBA_SIT_PRAH]× po sobě
     * `NEDORUCENO`/`SIT` s výjimkou programu (`IllegalArgumentException`/`IllegalStateException`) – podezření na
     * chybu programu nebo prostředí, upozornit dřív než R7 (24 h).
     */
    val opakovanaChybaSite: Boolean = false,
    /**
     * `false` = od otevření ještě neproběhl první přepočet (hodnoty jsou jen výchozí [POCATECNI], ne skutečný stav);
     * UI ukáže „Zjišťuji stav…“ místo klidného „Nic nečeká“. Každý stav z přepočtu má `true`. Přednost v UI mají
     * `aktivni is Neaktivni` (fronta zavřená, `JEN_OVERENI`, chyba) a `ZdraviDb ≠ OK`: i při `prepocteno = false`
     * se zobrazí ony, ne „Zjišťuji stav…“ (přepočet, který selhal, `prepocteno` nezvedne).
     */
    val prepocteno: Boolean = true,
    /**
     * Kolik z [po24h] je `ODMITNUTA` (bez tržeb s časem v budoucnosti). Odmítnutá se sama neodesílá: text „čeká“ nebo
     * „odesílá se dál“ ji nesmí počítat.
     */
    val odmitnutePo24h: Int = 0,
    /** Kolik z [po48h] je `ODMITNUTA`. */
    val odmitnutePo48h: Int = 0,
    /** `null` i bez certifikátu a před prvním přepočtem (docs/49). */
    val konecCertifikatu: KonecCertifikatu? = null,
    /**
     * Nejstarší `dat_trzby` mezi všemi tržbami `CEKA` (i blokovanými), **bez `ODMITNUTA`** (docs/52 kap. 4.2, K2):
     * podklad pro oznámení „lhůta končí“ (§ 20 se na odmítnuté nevztahuje). `null` = nic nečeká. Používá jen iOS.
     */
    val nejstarsiCeka: Long? = null,
    /**
     * Nejbližší konec backoffu tržby (`min(dalsi_pokus_po)`, s od epochy), nebo `null` (docs/52 kap. 4.5, O2): časovač
     * přepočtu ho hlídá jen v běžícím procesu, iOS podle něj naplánuje úlohu na pozadí. Používá jen iOS.
     */
    val konecBackoffuTrzeb: Long? = null,
    /**
     * PRODUKCE: aplikace opakovaně neumí ověřit podpis odpovědí FS z důvodu, který řeší jen její aktualizace
     * (docs/49 kap. 13). Jen informace pro obsluhu; tržby dál čekají a odesílají se.
     */
    val vyzvaAktualizace: Boolean = false,
) {
    /** Hlavní blokace (nejnižší priorita), nebo `null`. */
    val hlavniBlokace: Blokace? get() = blokace.minByOrNull { it.priorita }

    companion object {
        /** Stav před prvním přepočtem ([prepocteno] = `false`). */
        val POCATECNI = StavFronty(
            AktivitaFronty.Necinna, 0, 0, 0, 0, 0, 0, null, emptySet(), null, null, null,
            prepocteno = false,
        )
    }
}

/** Noční rozhodnutí (vstupy F10 (a), potvrdit autorem): práh opakovaného `SIT` s výjimkou programu. */
const val OPAKOVANA_CHYBA_SIT_PRAH = 3

/**
 * Rezerva dávky (ms) na zápis výsledku před koncem limitu: další výměna začne jen při zbytku limitu
 * > `timeout + REZERVA_DAVKY_MS`. Veřejná kvůli rozpočtu úloh na pozadí iOS (docs/52 kap. 4.2, D2).
 */
const val REZERVA_DAVKY_MS = 2_000L

/** Stav EET jedné tržby (docs/28 kap. 2.1). */
sealed interface StavEetTrzby {
    data object Neexistuje : StavEetTrzby

    data class Ceka(
        val pokusu: Int,
        val posledni: StavPokusu?,
        val duvod: DuvodPokusu?,
        val kod: Int?,
        val odesilaSe: Boolean,
        val dalsiPokusPo: Long?,
        val lhuta: Lhuta,
        val opakovana8: Boolean,
        /**
         * `X-Global-Transaction-Id` posledního ukončeného pokusu (B-3, pro podporu), nebo `null`. Hodnota je
         * nedůvěryhodný text FS: v UI jen jako prostý text.
         */
        val transactionId: String? = null,
    ) : StavEetTrzby

    /** `toString` bez POK (bz 11): POK nepatří do logu. */
    class Potvrzena(val pok: String, val datPrij: Long, val varovani: List<VarovaniFs>) : StavEetTrzby {
        override fun toString(): String = "Potvrzena(datPrij=$datPrij, varovani=${varovani.size})"

        override fun equals(other: Any?): Boolean =
            other is Potvrzena && other.pok == pok && other.datPrij == datPrij && other.varovani == varovani

        override fun hashCode(): Int = (pok.hashCode() * HASH + datPrij.hashCode()) * HASH + varovani.hashCode()

        private companion object {
            const val HASH = 31
        }
    }

    /** [transactionId] jako u [Ceka] (nedůvěryhodný text FS, v UI jen prostý text). */
    data class Odmitnuta(val kod: Int?, val duvod: DuvodPokusu?, val lhuta: Lhuta, val transactionId: String? = null) :
        StavEetTrzby
}

/** Varování FS u potvrzené tržby (text je nedůvěryhodný vstup – v UI jen prostý text, bz 7). */
data class VarovaniFs(val kod: Int, val text: String)

/** Lhůta R7 (docs/16 kap. 5.9). */
enum class Lhuta { OK, VAROVANI_24H, KRITICKE_48H }

/** Výsledek [EetFronta.zpracuj]. */
sealed interface VysledekDavky {
    data object Hotovo : VysledekDavky

    data class Backoff(val zbyvaMs: Long) : VysledekDavky

    data object CekaNaOdemceni : VysledekDavky

    data class Blokovano(val blokace: Blokace) : VysledekDavky

    data object KonecPoOdmitnuti : VysledekDavky

    /** Rozpočet volajícího nestačí na další pokus. */
    data object Limit : VysledekDavky

    data class Neaktivni(val duvod: DuvodNeaktivity) : VysledekDavky

    /** [typ] = jen `simpleName` výjimky (op 4). */
    data class Chyba(val typ: String) : VysledekDavky
}

/**
 * Výsledek [EetFronta.znovuZaraditVse]: [pocet] znovu zařazených tržeb a [vysledek] zásahu. `NeniCo` a chyba před
 * commitem ⇒ 0; `Chyba` po commitu nese skutečný počet zařazených.
 */
data class HromadnyZasah(val pocet: Int, val vysledek: ZasahVysledek)

/** Výsledek zásahu ([EetFronta.znovuZaradit], [EetFronta.uvolnitBlokaci]). */
sealed interface ZasahVysledek {
    data object Ok : ZasahVysledek

    data object NeniCo : ZasahVysledek

    /** Blokaci nelze uvolnit zásahem (`CERT_NEPOUZITELNY`, `PROSTREDI_NEPOVOLENO`). */
    data object NelzeUvolnit : ZasahVysledek

    data object Zavreno : ZasahVysledek

    data class Chyba(val typ: String) : ZasahVysledek
}
