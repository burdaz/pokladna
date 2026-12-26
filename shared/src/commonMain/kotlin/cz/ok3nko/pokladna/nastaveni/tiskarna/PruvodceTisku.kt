package cz.ok3nko.pokladna.nastaveni.tiskarna

import cz.ok3nko.pokladna.printing.DruhPripojeni
import cz.ok3nko.pokladna.printing.PosunEscJ
import cz.ok3nko.pokladna.printing.PrikazRastru
import cz.ok3nko.pokladna.printing.ProfilTiskarny
import cz.ok3nko.pokladna.printing.RezimTisku

/** Odpověď obsluhy na „Jak zkušební stránka vypadá?“ (docs/47 kap. 7.1). */
enum class OdpovedTisku { V_PORADKU, NIC_NEVYJELO, NESMYSLY, USEKNUTE, ROZTAZENE }

/**
 * Odpověď na „Jsou mezery … stejně velké?“ (docs/47 kap. 13.4 O3, 13.6): [NECITELNE] = stránka je rozsypaná nebo
 * nevyjela (např. kvůli většímu bloku u BLE), jednotka se z ní nedá posoudit.
 */
enum class OdpovedZnacek { STEJNE, RUZNE, NECITELNE }

/** Jedna změna, kterou průvodce právě zkouší (pro text „Zkouším: …“). */
enum class ZmenaPruvodce { TYP_ZAPISU, PRIKAZ_RASTRU, POMALEJSI_PRENOS, DELSI_DOTISK, MENSI_BLOK, SIRKA, PRESKAKOVANI }

/**
 * Co už se zkusilo a z profilu to nejde poznat. Bez toho by se šířka přepínala 384 ↔ 576 dokola.
 *
 * @property puvodniSirka šířka a znaky na řádek před zkusmým přepnutím; `null` = nepřepnuto, nebo už vráceno
 * @property vychozi profil před prvním krokem; když nic nepomůže, vrátí se
 */
data class HistoriePruvodce(
    val zapisPrepnut: Boolean = false,
    val sirkaZkousena: Boolean = false,
    val puvodniSirka: Pair<Int, Int>? = null,
    val vychozi: ProfilTiskarny? = null,
)

/** Výsledek průvodce pro neúspěšnou zkušební stránku. */
sealed interface KrokPruvodce {
    /** Uložit [profil] (vždy `overeno=false`) a vytisknout zkušební stránku znovu. */
    data class Zkusit(val profil: ProfilTiskarny, val historie: HistoriePruvodce, val zmena: ZmenaPruvodce) :
        KrokPruvodce

    /** Konec žebříčku: uložit [profil] (vždy `overeno=false`) a netisknout. */
    sealed interface Konec : KrokPruvodce {
        val profil: ProfilTiskarny
    }

    /** Šířky předvoleb nepomohly: v [profil] je zpět původní, odkaz na ruční zadání v Pokročilých. */
    data class RucniSirka(override val profil: ProfilTiskarny) : Konec

    /** [profil] je ten z doby před průvodcem, aby nezůstalo nejpomalejší nastavení. */
    data class NicNepomuze(override val profil: ProfilTiskarny) : Konec
}

/**
 * Žebříčky průvodce (docs/47 kap. 7.1). Kroky se odvozují z hodnot profilu a jdou jen jedním směrem (pomalejší
 * přenos, menší blok, další příkaz rastru), proto každý žebříček skončí i při střídání odpovědí.
 */
object PruvodceTisku {
    private val PRODLEVY_NESMYSLY = listOf(25, 50, 100)
    private const val DOTISK_1 = 5_000
    private const val DOTISK_2 = 15_000
    private const val PRODLEVA_USEKNUTE_1 = 25
    private const val PRODLEVA_USEKNUTE_2 = 50
    private const val BLOK_STREDNI = 64

    /** Čísla pro odhad doby účtenky (docs/47 kap. 6.4). */
    private const val RADKU_UCTENKY = 800
    private const val BAJTU_TEXTEM = 1024
    private const val BITU = 8
    private const val PRAH_POMALEHO_S = 10

    /** @param odpoved jiná než [OdpovedTisku.V_PORADKU] */
    fun dalsiKrok(p: ProfilTiskarny, odpoved: OdpovedTisku, historie: HistoriePruvodce): KrokPruvodce {
        // jiná tiskárna (uložil ji mezitím druhý proces): výchozí je až její profil
        val vychozi = historie.vychozi?.takeIf { it.druh == p.druh && it.adresa == p.adresa } ?: p
        val h = historie.copy(vychozi = vychozi)
        // rozbila to až zkusmá šířka: vrátit ji a řešit dál původní potíž
        if (h.puvodniSirka != null && (odpoved == OdpovedTisku.NIC_NEVYJELO || odpoved == OdpovedTisku.NESMYSLY)) {
            return roztazene(p, h)
        }
        return when (odpoved) {
            OdpovedTisku.NIC_NEVYJELO -> nicNevyjelo(p, h)
            OdpovedTisku.NESMYSLY -> nesmysly(p, h)
            OdpovedTisku.USEKNUTE -> useknute(p, h)
            OdpovedTisku.ROZTAZENE -> roztazene(p, h)
            OdpovedTisku.V_PORADKU -> error("V pořádku není krok průvodce")
        }
    }

    private fun nicNepomuze(p: ProfilTiskarny, h: HistoriePruvodce): KrokPruvodce {
        val vychozi = h.vychozi ?: p
        // příznaky a cíl BLE doplňuje služba při tisku, ty se nevracejí
        val profil = vychozi.copy(
            overeno = false,
            ble = vychozi.ble ?: p.ble,
            mozneRozpracovano = p.mozneRozpracovano,
            zmerenoBps = p.zmerenoBps,
            potvrzujeKonec = p.potvrzujeKonec,
            posunEscJ = p.posunEscJ,
        )
        return KrokPruvodce.NicNepomuze(profil)
    }

    private fun zkus(p: ProfilTiskarny, h: HistoriePruvodce, zmena: ZmenaPruvodce) =
        KrokPruvodce.Zkusit(p.copy(overeno = false), h, zmena)

    private fun nicNevyjelo(p: ProfilTiskarny, h: HistoriePruvodce): KrokPruvodce {
        val cil = p.ble
        if (p.druh == DruhPripojeni.BLE && cil != null && !h.zapisPrepnut) {
            val prepnuty = p.sCilem(cil.copy(sOdezvou = !cil.sOdezvou))
            return zkus(prepnuty, h.copy(zapisPrepnut = true), ZmenaPruvodce.TYP_ZAPISU)
        }
        val dalsi = when (p.prikazRastru) {
            PrikazRastru.GS_V_0 -> PrikazRastru.ESC_HVEZDICKA_24
            PrikazRastru.ESC_HVEZDICKA_24 -> PrikazRastru.ESC_HVEZDICKA_8
            PrikazRastru.ESC_HVEZDICKA_8 -> null
        }
        // v textovém režimu se příkaz rastru nepoužívá
        return if (dalsi == null || p.rezim != RezimTisku.RASTR) {
            nicNepomuze(p, h)
        } else {
            zkus(p.sPrikazem(dalsi), h, ZmenaPruvodce.PRIKAZ_RASTRU)
        }
    }

    private fun nesmysly(p: ProfilTiskarny, h: HistoriePruvodce): KrokPruvodce {
        val prodleva = if (p.paketB > ProfilTiskarny.PAKET_MIN) {
            maxOf(p.prodlevaMs, PRODLEVY_NESMYSLY.first())
        } else {
            PRODLEVY_NESMYSLY.firstOrNull { it > p.prodlevaMs }
        }
        return when {
            prodleva != null -> zkus(
                p.copy(paketB = ProfilTiskarny.PAKET_MIN, prodlevaMs = prodleva),
                h,
                ZmenaPruvodce.POMALEJSI_PRENOS,
            )

            p.rezim == RezimTisku.RASTR && p.prikazRastru == PrikazRastru.GS_V_0 ->
                zkus(p.copy(prikazRastru = PrikazRastru.ESC_HVEZDICKA_24), h, ZmenaPruvodce.PRIKAZ_RASTRU)

            else -> nicNepomuze(p, h)
        }
    }

    private fun useknute(p: ProfilTiskarny, h: HistoriePruvodce): KrokPruvodce = when {
        p.dotiskNavicMs < DOTISK_1 -> zkus(
            p.copy(dotiskNavicMs = DOTISK_1, prodlevaMs = maxOf(p.prodlevaMs, PRODLEVA_USEKNUTE_1)),
            h,
            ZmenaPruvodce.DELSI_DOTISK,
        )

        p.dotiskNavicMs < DOTISK_2 -> zkus(
            p.copy(dotiskNavicMs = DOTISK_2, prodlevaMs = maxOf(p.prodlevaMs, PRODLEVA_USEKNUTE_2)),
            h,
            ZmenaPruvodce.DELSI_DOTISK,
        )

        p.paketB > BLOK_STREDNI -> zkus(p.copy(paketB = BLOK_STREDNI), h, ZmenaPruvodce.MENSI_BLOK)

        p.paketB > ProfilTiskarny.PAKET_MIN ->
            zkus(p.copy(paketB = ProfilTiskarny.PAKET_MIN), h, ZmenaPruvodce.MENSI_BLOK)

        else -> nicNepomuze(p, h)
    }

    /**
     * Šířka se zkusí přepnout jednou. Nepomůže-li to, vrátí se spolu s dalším krokem na původní, aby se další
     * pokusy nedělaly s cizí šířkou.
     */
    private fun roztazene(p: ProfilTiskarny, h: HistoriePruvodce): KrokPruvodce {
        if (!h.sirkaZkousena) {
            val (sirka, znaku) = jinaSirka(p.sirkaBodu)
            val historie = h.copy(sirkaZkousena = true, puvodniSirka = p.sirkaBodu to p.znakuNaRadek)
            return zkus(p.copy(sirkaBodu = sirka, znakuNaRadek = znaku), historie, ZmenaPruvodce.SIRKA)
        }
        val zaklad = h.puvodniSirka?.let { p.copy(sirkaBodu = it.first, znakuNaRadek = it.second) } ?: p
        val historie = h.copy(puvodniSirka = null)
        val rastr = p.rezim == RezimTisku.RASTR
        return when {
            rastr && p.preskakovatPrazdne ->
                zkus(zaklad.copy(preskakovatPrazdne = false), historie, ZmenaPruvodce.PRESKAKOVANI)

            rastr && p.prikazRastru == PrikazRastru.GS_V_0 -> zkus(
                zaklad.sPrikazem(PrikazRastru.ESC_HVEZDICKA_24),
                historie,
                ZmenaPruvodce.PRIKAZ_RASTRU,
            )

            else -> KrokPruvodce.RucniSirka(zaklad.copy(overeno = false))
        }
    }

    private fun jinaSirka(sirka: Int): Pair<Int, Int> =
        if (sirka < (ProfilTiskarny.SIRKA_58 + ProfilTiskarny.SIRKA_80) / 2) {
            ProfilTiskarny.SIRKA_80 to ProfilTiskarny.ZNAKU_80
        } else {
            ProfilTiskarny.SIRKA_58 to ProfilTiskarny.ZNAKU_58
        }

    /**
     * Profil pro „Zrychlit tisk“ (`overeno=false`); `null` = není co zrychlit. U BLE s blokem pod 180 B se zvětší
     * jen blok (docs/47 kap. 13.7); teprve další krok zapne přeskakování. U tiskárny, jejíž jednotka `ESC J`
     * neodpovídá bodu ([PosunEscJ.NESEDI]), se přeskakování nezapíná.
     *
     * @param blokNedostupny spojení větší blok nedovolilo: krok s blokem se vynechá
     */
    fun zrychli(p: ProfilTiskarny, blokNedostupny: Boolean = false): ProfilTiskarny? {
        if (p.rezim != RezimTisku.RASTR) return null
        val rychly = if (NabidkaZrychleni.jeKrokBloku(p) && !blokNedostupny) {
            p.copy(paketB = NabidkaZrychleni.cilovyBlok(p))
        } else {
            p.copy(preskakovatPrazdne = p.preskakovatPrazdne || p.posunEscJ != PosunEscJ.NESEDI)
        }
        return if (rychly == p) null else rychly.copy(overeno = false)
    }

    /**
     * Odhad doby přenosu účtenky v sekundách z naměřené propustnosti; `null` = neměřeno. U SPP je propustnost horní
     * odhad, výsledek je tedy „nejméně“.
     */
    fun odhadSekund(p: ProfilTiskarny): Int? {
        val bps = p.zmerenoBps?.takeIf { it > 0 } ?: return null
        val bajtu = if (p.rezim == RezimTisku.RASTR) {
            val rastr = RADKU_UCTENKY * p.sirkaBodu / BITU
            if (p.preskakovatPrazdne) rastr * 2 / 3 else rastr
        } else {
            BAJTU_TEXTEM
        }
        return maxOf(1, (bajtu + bps - 1) / bps)
    }

    /** Nabídnout „Rychlý tisk bez diakritiky“ (Q10). */
    fun jePomaly(p: ProfilTiskarny): Boolean = p.rezim == RezimTisku.RASTR && (odhadSekund(p) ?: 0) > PRAH_POMALEHO_S
}
