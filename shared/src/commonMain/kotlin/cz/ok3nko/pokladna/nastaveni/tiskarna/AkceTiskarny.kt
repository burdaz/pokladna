package cz.ok3nko.pokladna.nastaveni.tiskarna

import cz.ok3nko.pokladna.printing.KandidatTiskarny
import cz.ok3nko.pokladna.printing.PrikazRastru
import cz.ok3nko.pokladna.printing.RezimTisku

/** Akce obrazovky; jedna lambda = jedna akce ViewModelu. */
internal class AkceTiskarny(
    val onOtevritVyber: () -> Unit = {},
    val onZavritVyber: () -> Unit = {},
    val onZobrazitVse: () -> Unit = {},
    val onHledat: () -> Unit = {},
    val onVybrat: (KandidatTiskarny) -> Unit = {},
    val onPotvrditKandidata: () -> Unit = {},
    val onZrusitKandidata: () -> Unit = {},
    val onZkusebniTisk: () -> Unit = {},
    val onZrusitTisk: () -> Unit = {},
    val onOdpoved: (OdpovedTisku) -> Unit = {},
    val onOdpovedZnacky: (OdpovedZnacek) -> Unit = {},
    val onZrychlit: () -> Unit = {},
    val onRychlyText: () -> Unit = {},
    val onSDiakritikou: () -> Unit = {},
    val onZapomenout: () -> Unit = {},
    val onPotvrditZapomenuti: () -> Unit = {},
    val onNezapominat: () -> Unit = {},
    val pokrocile: AkcePokrocile = AkcePokrocile(),
)

internal class AkcePokrocile(
    val onPrepnout: () -> Unit = {},
    val onPole: (PoleProfilu, String) -> Unit = { _, _ -> },
    val onUlozitPole: () -> Unit = {},
    val onSirka: (sirka80: Boolean) -> Unit = {},
    val onRezim: (RezimTisku) -> Unit = {},
    val onPrikaz: (PrikazRastru) -> Unit = {},
    val onPreskakovat: (Boolean) -> Unit = {},
    val onSOdezvou: (Boolean) -> Unit = {},
)
