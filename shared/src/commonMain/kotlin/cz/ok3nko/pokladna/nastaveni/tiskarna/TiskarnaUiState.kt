package cz.ok3nko.pokladna.nastaveni.tiskarna

import cz.ok3nko.pokladna.printing.ChybaTisku
import cz.ok3nko.pokladna.printing.KandidatTiskarny
import cz.ok3nko.pokladna.printing.ProfilTiskarny

/** Stav obrazovky Nastavení › Tiskárna. */
data class TiskarnaUiState(
    /** `false` = profil se ještě čte ze souboru. */
    val nacteno: Boolean = false,
    val profil: ProfilTiskarny? = null,
    val vyber: VyberUi = VyberUi(),
    /** Čeká na potvrzení odeslání do zařízení, které možná není tiskárna (B1). */
    val potvrditKandidata: KandidatTiskarny? = null,
    val tisk: TiskUi = TiskUi.Nic,
    val zprava: ZpravaTiskarny? = null,
    /** Po „V pořádku“: nabídnout „Zrychlit tisk“. */
    val lzeZrychlit: Boolean = false,
    /** Zrychlení se nepovedlo (jen pro tuto obrazovku a tiskárnu): trvalá nabídka se skryje. */
    val zrychleniSelhalo: Boolean = false,
    /** Spojení nedovolilo větší blok (jen pro tuto obrazovku a tiskárnu). */
    val blokNedostupny: Boolean = false,
    val pokrocile: PokrocileUi? = null,
    val potvrditZapomenuti: Boolean = false,
    /** Poslední zápis profilu se nepodařil. */
    val chybaUlozeni: Boolean = false,
) {
    /** Běží úloha (naše i cizí): profil se nesmí měnit a další tisk nejde spustit. */
    val tiskBezi: Boolean
        get() = tisk == TiskUi.Pripojovani || tisk is TiskUi.Odesilani || tisk is TiskUi.Dotisk ||
            tisk == TiskUi.CiziUloha

    /** Otázka nebo chyba s vlastními tlačítky: spodní hlavní akce by je zdvojovala. Bez tiskárny zbývá jen výběr. */
    val cekaNaObsluhu: Boolean get() = profil != null && (maOtazku || tisk is TiskUi.Chyba)

    /** Stránka odešla a obsluha má odpovědět (na značky, nebo „Jak vypadá?“). */
    val maOtazku: Boolean get() = tisk is TiskUi.Otazka || tisk is TiskUi.OtazkaZnacek

    /** Ukázat „Zrychlit tisk“ (docs/47 kap. 13.7). */
    val nabidnoutZrychleni: Boolean
        get() = profil != null &&
            NabidkaZrychleni.nabidnout(profil, lzeZrychlit, zrychleniSelhalo, blokNedostupny)

    /** „Tisknout s diakritikou“ zkusí rovnou větší blok. */
    val zpetSVetsimBlokem: Boolean
        get() = profil != null &&
            NabidkaZrychleni.sDiakritikouSBlokem(profil, zrychleniSelhalo, blokNedostupny) != null
}

/** Výběr tiskárny: spárované (SPP) a „Hledat v okolí“ (BLE). */
data class VyberUi(
    val otevreny: Boolean = false,
    val sparovane: List<KandidatTiskarny> = emptyList(),
    val zobrazitVse: Boolean = false,
    /** Seznam se nepodařilo přečíst. */
    val chyba: Boolean = false,
    /** Platforma umí hledat v okolí (BLE transport). */
    val lzeHledat: Boolean = false,
    /** Platforma má spárované tiskárny (SPP transport, jen Android). */
    val lzeSparovat: Boolean = true,
    /** Nalezené v okolí (BLE); zůstávají i po skončení hledání. */
    val okoli: List<KandidatTiskarny> = emptyList(),
    /** Hledání v okolí právě běží. */
    val hledani: Boolean = false,
    /** Aspoň jedno hledání doběhlo (prázdný seznam = nic nenalezeno). */
    val prohledano: Boolean = false,
    /** Hledání selhalo (oprávnění, vypnutý Bluetooth). */
    val chybaHledani: Boolean = false,
)

/** Průběh zkušebního tisku. */
sealed interface TiskUi {
    data object Nic : TiskUi

    data object Pripojovani : TiskUi

    data class Odesilani(val radek: Int, val radku: Int) : TiskUi

    /** [cekaNaPotvrzeni] = čeká se na odpověď tiskárny (SPP): nabízí se „Zrušit“. */
    data class Dotisk(val cekaNaPotvrzeni: Boolean = false) : TiskUi

    /** Tiskne se něco jiného (účtenka). */
    data object CiziUloha : TiskUi

    /** Stránka odešla: „Jak zkušební stránka vypadá?“ [nepotvrzenyKonec] = tiskárna nepotvrdila konec úlohy. */
    data class Otazka(val dobaMs: Long, val nepotvrzenyKonec: Boolean = false) : TiskUi

    /**
     * Po zkušební stránce „Zrychlit tisk“ nejdřív: „Jsou mezery mezi horním a dolním párem čar stejně velké?“
     * (jednotka `ESC J` odpovídá bodu?). Po odpovědi „Ano“ následuje [Otazka] se stejnými hodnotami.
     */
    data class OtazkaZnacek(val dobaMs: Long, val nepotvrzenyKonec: Boolean = false) : TiskUi

    data class Chyba(val druh: ChybaTisku) : TiskUi
}

/** Co se stalo po odpovědi nebo změně. */
sealed interface ZpravaTiskarny {
    data object Overeno : ZpravaTiskarny

    data class Zkousim(val zmena: ZmenaPruvodce) : ZpravaTiskarny

    data object NicNepomuze : ZpravaTiskarny

    data object RucniSirka : ZpravaTiskarny

    /** Zrychlení nebo textový režim se neosvědčily. */
    data object Vraceno : ZpravaTiskarny

    /** Zrychlení se nepovedlo a nabídka se skryla. */
    data object ZrychleniSelhalo : ZpravaTiskarny

    /** Návrat k diakritice s větším blokem se nepovedl, vrátil se rychlý text. */
    data object ZustavaText : ZpravaTiskarny

    /** Uložený profil už není ten, který se tiskl. */
    data object ProfilZmenen : ZpravaTiskarny

    /** Mezery značek nesedí: jednotka `ESC J` neodpovídá bodu, přeskakování prázdných řádků se vypnulo. */
    data object JednotkaNesedi : ZpravaTiskarny
}

/** Ručně zadávané hodnoty v Pokročilých. */
enum class PoleProfilu { SIRKA, ZNAKU, BLOK, PRODLEVA }

/** Rozbalené Pokročilé: rozepsané texty polí; přepínače a volby se ukládají hned. */
data class PokrocileUi(
    val texty: Map<PoleProfilu, String>,
    val chyby: Set<PoleProfilu> = emptySet(),
    /** Přepnutí na `ESC *` právě zpomalilo přenos (blok a prodleva se opravdu změnily). */
    val pomalyPrenos: Boolean = false,
)
