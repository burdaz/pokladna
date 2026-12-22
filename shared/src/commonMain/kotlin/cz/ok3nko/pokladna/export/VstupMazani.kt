package cz.ok3nko.pokladna.export

import cz.ok3nko.pokladna.core.export.PrekazkaUplnosti

/** Proč nejstarší rok smazat nejde vůbec, takže na něm uvázly i mladší. */
enum class UvaznutiRoku { ODMITNUTE_TRZBY, STORNO }

/** Co karta roku v Exportu říká o smazání z aplikace (docs/48 kap. 11.1); jen text, případně tlačítko. */
sealed interface VstupMazaniRoku {
    data object Zadny : VstupMazaniRoku

    data object Tlacitko : VstupMazaniRoku

    /** Nejstarší rok: napřed musí být ověřeně uložený úplný export. */
    data object PoOverenemExportu : VstupMazaniRoku

    /** Nejstarší rok má čekající nebo odmítnuté tržby. */
    data object Nepotvrzene : VstupMazaniRoku

    /** Nejstarší rok zatím nejde celý vyexportovat (QR platba). */
    data object BezUplnehoExportu : VstupMazaniRoku

    data class NejdrivStarsi(val rok: Int) : VstupMazaniRoku

    data class StarsiUvizl(val rok: Int, val duvod: UvaznutiRoku) : VstupMazaniRoku
}

/** [nejstarsiRok] je nejstarší rok v pokladně; [uvaznuti] jeho trvalá překážka, je-li známá. */
fun vstupMazani(karta: KartaRoku, nejstarsiRok: Int, uvaznuti: UvaznutiRoku?, zkusebni: Boolean): VstupMazaniRoku =
    when {
        zkusebni || karta.stav == StavRoku.Probiha -> VstupMazaniRoku.Zadny

        karta.rok != nejstarsiRok -> uvaznuti?.let { VstupMazaniRoku.StarsiUvizl(nejstarsiRok, it) }
            ?: VstupMazaniRoku.NejdrivStarsi(nejstarsiRok)

        else -> vstupNejstarsiho(karta.stav)
    }

private fun vstupNejstarsiho(stav: StavRoku): VstupMazaniRoku = when {
    stav is StavRoku.Overeno -> VstupMazaniRoku.Tlacitko
    stav !is StavRoku.Blokovano -> VstupMazaniRoku.PoOverenemExportu
    PrekazkaUplnosti.NEPOTVRZENE_TRZBY in stav.prekazky -> VstupMazaniRoku.Nepotvrzene
    else -> VstupMazaniRoku.BezUplnehoExportu
}
