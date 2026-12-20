package cz.ok3nko.pokladna.zkouska

import cz.ok3nko.pokladna.export.StavRoku
import cz.ok3nko.pokladna.historie.ChipHistorie
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.closure_expired
import cz.ok3nko.pokladna.resources.closure_list_eet_ok
import cz.ok3nko.pokladna.resources.closure_list_eet_unrecorded
import cz.ok3nko.pokladna.resources.zk_closure_expired
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.StringResource

// Rozhodnutí obrazovek ve zkoušce bez Compose (docs/45 kap. 3.3): čisté funkce, které Composable jen volá a test
// ověřuje přímo. Ostrý provoz a vývoj ([zkusebni] = `false`) dostávají vždy původní chování.

/** Filtry Historie: ve zkoušce jen Vše a Storna, filtry podle stavu EET (Čeká, Odmítnuto, Přijato) jsou skryté. */
internal fun chipyHistorie(zkusebni: Boolean): List<ChipHistorie> =
    ChipHistorie.entries.filter { !zkusebni || it == ChipHistorie.VSE || it == ChipHistorie.STORNA }

/** Karta EET v Detailu tržby: věta zkoušky (stejná jako na Potvrzení), nebo skutečný stav z fronty. */
internal enum class KartaEetDetailu { ZKUSEBNI, STAV_FRONTY }

internal fun kartaEetDetailu(zkusebni: Boolean): KartaEetDetailu =
    if (zkusebni) KartaEetDetailu.ZKUSEBNI else KartaEetDetailu.STAV_FRONTY

/** Text EET v řádku seznamu uzávěrek podle ikony (`✕` nezaevidováno, `!` čeká, jinak potvrzeno). */
internal fun popisEetUzaverky(ikona: String, zkusebni: Boolean): StringResource = when (ikona) {
    "✕" -> Res.string.closure_list_eet_unrecorded
    "!" -> MistoZkousky.UZAVERKA_SEZNAM_EET.klic(zkusebni)
    else -> Res.string.closure_list_eet_ok
}

/** Propadlá čísla QR v uzávěrce: ve zkoušce bez zmínky o evidenci. */
internal fun klicPropadlych(zkusebni: Boolean): PluralStringResource =
    if (zkusebni) Res.plurals.zk_closure_expired else Res.plurals.closure_expired

/** Ve zkoušce jde uložit jen neúplný export: platí pro běžící i blokovaný rok. */
internal fun jenNeuplnyExport(stav: StavRoku, zkusebni: Boolean): Boolean =
    zkusebni && (stav == StavRoku.Probiha || stav is StavRoku.Blokovano)

/** Věta „Zkušební, neodesláno: N“ u běžícího roku (blokovaný rok ji má mezi překážkami). */
internal fun vetaNeodeslanoRoku(stav: StavRoku, zkusebni: Boolean): Boolean = zkusebni && stav == StavRoku.Probiha
