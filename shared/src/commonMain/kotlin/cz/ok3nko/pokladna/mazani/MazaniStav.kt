package cz.ok3nko.pokladna.mazani

import cz.ok3nko.pokladna.core.mazani.PrehledMazani
import cz.ok3nko.pokladna.core.mazani.SmazanyRok
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.export.ChybaToku
import cz.ok3nko.pokladna.jadro.NavrhRoku

/** Proč rok smazat nejde; každý důvod má vlastní text i s tím, co s tím (docs/48 kap. 11.1). */
sealed interface DuvodNelze {
    /** Rok už v pokladně není. */
    data object NeniVEvidenci : DuvodNelze

    data object Neukonceny : DuvodNelze

    data class NejdrivStarsi(val rok: Int) : DuvodNelze

    /** Starší rok [rok] smazat nejde vůbec: odmítnuté tržby, jinak storno prodeje z pozdějšího roku. */
    data class StarsiUvizl(val rok: Int, val odmitnute: Boolean) : DuvodNelze

    data object DalsiProdej : DuvodNelze

    data object CekajiciTrzby : DuvodNelze

    data class OdmitnuteTrzby(val pocet: Int) : DuvodNelze

    data object OtevrenaQr : DuvodNelze

    data object NevyrizenaQr : DuvodNelze

    data object QrVNovemRoce : DuvodNelze

    data object StornoPozdejsiho : DuvodNelze
}

/** Co se nepovedlo; po žádném z nich se nic nesmazalo. */
sealed interface ProblemMazani {
    /** Uložený export neodpovídá verzi aplikace nebo obsahu roku (i zastaral). */
    data object NovyExport : ProblemMazani

    /** Od kontroly souboru uplynulo víc než 30 minut. */
    data object Vyprsel : ProblemMazani

    data object Nesouhlasi : ProblemMazani

    data object Cas : ProblemMazani

    data class MaloMista(val mb: Long) : ProblemMazani

    data object JenOvereni : ProblemMazani

    data object Db : ProblemMazani

    data object Selhalo : ProblemMazani

    data object RokNeopsan : ProblemMazani

    /** Rok má novější ověřený export [nazev]; kopie se uloží z něj. */
    data class StarsiExport(val nazev: String) : ProblemMazani

    /** Aplikace zanikla během mazání; transakce se vrátila. */
    data object Prerusene : ProblemMazani

    /** Obsluha zrušila výběr umístění. */
    data object Neulozeno : ProblemMazani

    /** Chyba ukládání nebo zpětného čtení kopie. */
    data class Ulozeni(val chyba: ChybaToku) : ProblemMazani
}

/** Kde obrazovka mazání je (docs/48 kap. 11.1). */
sealed interface FazeMazani {
    data object Nacita : FazeMazani

    /** Nic nelze nabídnout, protože se ani nenačetl přehled; `problem` říká proč. */
    data object Nenacteno : FazeMazani

    data class Nelze(val duvody: List<DuvodNelze>) : FazeMazani

    /** Nabídka uložit čerstvou kopii (a během ukládání její průběh). */
    data class Kopie(val prehled: PrehledMazani) : FazeMazani

    /** Kopie je zkontrolovaná; [castka] = tržby s datem v roce po odečtení storen, `null` = nezjištěno. */
    data class Souhrn(val navrh: NavrhRoku, val castka: Halere?) : FazeMazani

    data object Maze : FazeMazani

    /** [exportyZnovu] = v pokladně je další ukončený rok, jehož export tímto zastaral. */
    data class Hotovo(val smazany: SmazanyRok, val exportyZnovu: Boolean) : FazeMazani
}

data class MazaniUiState(
    val rok: Int,
    val faze: FazeMazani = FazeMazani.Nacita,
    val problem: ProblemMazani? = null,
    /** Otevřený potvrzovací dialog a text opsaný do něj. */
    val dialog: Boolean = false,
    val opsano: String = "",
) {
    /** Tlačítko „Smazat“ v dialogu. */
    val rokOpsan: Boolean get() = opsano == rok.toString()
}
