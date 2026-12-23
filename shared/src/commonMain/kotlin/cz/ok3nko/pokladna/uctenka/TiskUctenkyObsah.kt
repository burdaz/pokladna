package cz.ok3nko.pokladna.uctenka

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import cz.ok3nko.pokladna.nastaveni.tiskarna.Opravneni
import cz.ok3nko.pokladna.nastaveni.tiskarna.PrubehUkazatel
import cz.ok3nko.pokladna.nastaveni.tiskarna.textChyby
import cz.ok3nko.pokladna.printing.BluetoothStav
import cz.ok3nko.pokladna.printing.ChybaTisku
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.printer_bt_on
import cz.ok3nko.pokladna.resources.printer_bt_settings_failed
import cz.ok3nko.pokladna.resources.printer_connecting
import cz.ok3nko.pokladna.resources.printer_finishing
import cz.ok3nko.pokladna.resources.printer_retry
import cz.ok3nko.pokladna.resources.printer_waiting_confirm
import cz.ok3nko.pokladna.resources.receipt_screen_print
import cz.ok3nko.pokladna.resources.receipt_screen_print_busy_test_page
import cz.ok3nko.pokladna.resources.receipt_screen_print_next_copy
import cz.ok3nko.pokladna.resources.receipt_screen_printed
import cz.ok3nko.pokladna.resources.receipt_screen_printed_copy
import cz.ok3nko.pokladna.resources.receipt_screen_printer_setup
import cz.ok3nko.pokladna.resources.receipt_screen_printing
import cz.ok3nko.pokladna.resources.receipt_screen_send_pdf
import cz.ok3nko.pokladna.ui.components.PlnaAkce
import cz.ok3nko.pokladna.ui.components.PrimaryActionButton
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.components.StavovyPruh
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import cz.ok3nko.pokladna.zkouska.MistoZkousky
import org.jetbrains.compose.resources.stringResource

/**
 * Průběh a výsledek tisku v rolované části obrazovky Účtenka (docs/47 kap. 8.1). Při změně stavu se přiroluje,
 * aby ho obsluha viděla i s účtenkou posunutou dolů.
 */
@Composable
internal fun StavTiskuUctenky(tisk: TiskUctenky, bluetooth: BluetoothStav?, akce: UctenkaAkce) {
    val prubeh = tisk.prubeh
    if (prubeh == PrubehUctenky.Nic) return
    val doZorneho = remember { BringIntoViewRequester() }
    // po řádcích se neroluje, jen při změně fáze
    LaunchedEffect(prubeh::class) { doZorneho.bringIntoView() }
    Column(
        modifier = Modifier.fillMaxWidth().bringIntoViewRequester(doZorneho),
        verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera),
    ) {
        when (prubeh) {
            PrubehUctenky.Nic -> Unit

            PrubehUctenky.Pripojovani ->
                PrubehUkazatel(stringResource(Res.string.printer_connecting), null, akce.onZrusitTisk)

            is PrubehUctenky.Odesilani -> PrubehUkazatel(
                stringResource(Res.string.receipt_screen_printing),
                prubeh.radek.toFloat() / prubeh.radku.coerceAtLeast(1),
                akce.onZrusitTisk,
            )

            // data už odešla: zrušit jde jen čekání na potvrzení tiskárny, výtisk ne
            is PrubehUctenky.Dotisk -> if (prubeh.cekaNaPotvrzeni) {
                PrubehUkazatel(stringResource(Res.string.printer_waiting_confirm), null, akce.onZrusitTisk)
            } else {
                PrubehUkazatel(stringResource(Res.string.printer_finishing), null, null)
            }

            is PrubehUctenky.CiziUloha -> StavovyPruh(
                UrovenStavu.INFO,
                if (prubeh.zkusebniStranka) {
                    stringResource(Res.string.receipt_screen_print_busy_test_page)
                } else {
                    MistoZkousky.UCTENKA_TISK_JINY.text()
                },
            )

            is PrubehUctenky.Hotovo -> {
                StavovyPruh(
                    UrovenStavu.OK,
                    stringResource(
                        if (prubeh.kopie) {
                            Res.string.receipt_screen_printed_copy
                        } else {
                            Res.string.receipt_screen_printed
                        },
                    ),
                )
                // vydání je zapsané, takže věta o KOPII je součástí varování
                if (prubeh.nepotvrzenyKonec) {
                    StavovyPruh(UrovenStavu.VAROVANI, MistoZkousky.TISK_NEPOTVRZENY_KONEC.text())
                }
            }

            is PrubehUctenky.Chyba -> ChybaUctenky(prubeh, tisk.dostupnost, bluetooth, akce)
        }
    }
}

@Composable
private fun ChybaUctenky(
    chyba: PrubehUctenky.Chyba,
    dostupnost: DostupnostTisku,
    bluetooth: BluetoothStav?,
    akce: UctenkaAkce,
) {
    val zrusen = chyba.druh == ChybaTisku.ZRUSENO
    StavovyPruh(if (zrusen) UrovenStavu.INFO else UrovenStavu.CHYBA, textChyby(chyba.druh))
    if (chyba.vydaniZapsano) {
        Text(stringResource(Res.string.receipt_screen_print_next_copy), style = MaterialTheme.typography.bodyLarge)
    }
    when (chyba.druh) {
        ChybaTisku.CHYBI_OPRAVNENI -> bluetooth?.let { Opravneni(it) }

        ChybaTisku.BT_VYPNUTY -> bluetooth?.let { PlnaAkce(stringResource(Res.string.printer_bt_on), it::zapnout) }

        // bez ověřené tiskárny je „Nastavit tiskárnu“ už dole
        ChybaTisku.NEOVERENO, ChybaTisku.BEZ_TISKARNY, ChybaTisku.NEKOMPATIBILNI ->
            if (dostupnost == DostupnostTisku.OVERENA) {
                SekundarniAkce(stringResource(Res.string.receipt_screen_printer_setup), akce.onTiskarna)
            }

        else -> Unit
    }
    if (bluetooth?.nastaveniSelhalo == true) {
        StavovyPruh(UrovenStavu.INFO, stringResource(Res.string.printer_bt_settings_failed))
    }
}

/** Jen po chybě, kterou může spravit nový pokus, je hlavní tlačítko „Zkusit znovu“. */
private fun PrubehUctenky.zkusitZnovu(): Boolean = this is PrubehUctenky.Chyba && druh !in BEZ_OPAKOVANI

private val BEZ_OPAKOVANI = setOf(
    ChybaTisku.CHYBI_OPRAVNENI,
    ChybaTisku.BT_VYPNUTY,
    ChybaTisku.NEOVERENO,
    ChybaTisku.BEZ_TISKARNY,
    ChybaTisku.BT_NEPODPOROVAN,
    ChybaTisku.NEPODPOROVANO_PLATFORMOU,
    ChybaTisku.LIMIT,
    ChybaTisku.PRILIS_DLOUHA,
)

/**
 * Spodní tlačítka: s ověřenou tiskárnou „Vytisknout“ a PDF sekundárně, jinak PDF hlavní (a cesta k tiskárně, umí-li
 * platforma tisknout). Během tisku jsou vypnutá, aby se druhé ťuknutí netrefilo do jiné akce.
 */
@Composable
internal fun TlacitkaVystupu(uiState: UctenkaUiState, akce: UctenkaAkce) {
    val tisk = uiState.tisk
    val volno = !uiState.bezi && !tisk.tiskne
    val pdf = stringResource(Res.string.receipt_screen_send_pdf)
    if (tisk.dostupnost == DostupnostTisku.OVERENA) {
        PrimaryActionButton(
            text = stringResource(
                if (tisk.prubeh.zkusitZnovu()) Res.string.printer_retry else Res.string.receipt_screen_print,
            ),
            onClick = akce.onVytisknout,
            enabled = volno && tisk.prubeh !is PrubehUctenky.CiziUloha,
        )
        SekundarniAkce(pdf, akce.onPoslatPdf, enabled = volno)
    } else {
        PrimaryActionButton(text = pdf, onClick = akce.onPoslatPdf, enabled = volno)
        if (tisk.dostupnost == DostupnostTisku.BEZ_OVERENE) {
            SekundarniAkce(stringResource(Res.string.receipt_screen_printer_setup), akce.onTiskarna)
        }
    }
}
