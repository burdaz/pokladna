package cz.ok3nko.pokladna.export

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import cz.ok3nko.pokladna.jeIos
import cz.ok3nko.pokladna.oaplikaci.HlaseniALog
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.backup_err_check
import cz.ok3nko.pokladna.resources.backup_err_jen_overeni
import cz.ok3nko.pokladna.resources.backup_err_mismatch
import cz.ok3nko.pokladna.resources.backup_err_prepare
import cz.ok3nko.pokladna.resources.backup_err_program
import cz.ok3nko.pokladna.resources.backup_err_space
import cz.ok3nko.pokladna.resources.backup_err_too_big
import cz.ok3nko.pokladna.resources.backup_err_unsupported
import cz.ok3nko.pokladna.resources.common_try_again
import cz.ok3nko.pokladna.resources.delete_err_failed
import cz.ok3nko.pokladna.resources.export_action_incomplete
import cz.ok3nko.pokladna.resources.export_action_new
import cz.ok3nko.pokladna.resources.export_close
import cz.ok3nko.pokladna.resources.export_err_content_changed
import cz.ok3nko.pokladna.resources.export_err_data
import cz.ok3nko.pokladna.resources.export_err_db
import cz.ok3nko.pokladna.resources.export_err_interrupted
import cz.ok3nko.pokladna.resources.export_err_leftover
import cz.ok3nko.pokladna.resources.export_err_mismatch
import cz.ok3nko.pokladna.resources.export_err_name
import cz.ok3nko.pokladna.resources.export_err_not_complete
import cz.ok3nko.pokladna.resources.export_err_not_found
import cz.ok3nko.pokladna.resources.export_err_outdated
import cz.ok3nko.pokladna.resources.export_err_outdated_incomplete
import cz.ok3nko.pokladna.resources.export_err_prepare
import cz.ok3nko.pokladna.resources.export_err_program
import cz.ok3nko.pokladna.resources.export_err_read
import cz.ok3nko.pokladna.resources.export_err_running
import cz.ok3nko.pokladna.resources.export_err_series
import cz.ok3nko.pokladna.resources.export_err_share
import cz.ok3nko.pokladna.resources.export_err_target
import cz.ok3nko.pokladna.resources.export_err_timeout
import cz.ok3nko.pokladna.resources.export_err_too_big
import cz.ok3nko.pokladna.resources.export_err_too_big_verify
import cz.ok3nko.pokladna.resources.export_err_unexpected
import cz.ok3nko.pokladna.resources.export_err_unsupported
import cz.ok3nko.pokladna.resources.export_err_untrusted_time
import cz.ok3nko.pokladna.resources.export_err_write
import cz.ok3nko.pokladna.resources.export_err_write_ios
import cz.ok3nko.pokladna.resources.export_go_sale
import cz.ok3nko.pokladna.resources.export_jen_overeni
import cz.ok3nko.pokladna.ui.components.PlnaAkce
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.stringResource

/**
 * Text chyby toku podle druhu textu příkazu (docs/40 kap. 4.2, 4.7, docs/41 kap. 6.3): u zálohy se neříká „export“.
 * Bez hodnot z DB a bez textů výjimek.
 */
@Composable
internal fun textChyby(c: ChybaToku, druh: DruhTextuExportu?): String =
    (if (druh == DruhTextuExportu.ZALOHA) textChybyZalohy(c) else null) ?: textChybyExportu(c)

/** Odlišné texty zálohy; ostatní chyby jsou společné (`null`). */
@Composable
private fun textChybyZalohy(c: ChybaToku): String? = when (c) {
    ChybaToku.Priprava -> stringResource(Res.string.backup_err_prepare)
    ChybaToku.ChybaProgramu -> stringResource(Res.string.backup_err_program)
    ChybaToku.JenOvereni -> stringResource(Res.string.backup_err_jen_overeni)
    ChybaToku.Nepodporovano -> stringResource(Res.string.backup_err_unsupported)
    else -> null
}

@Suppress("CyclomaticComplexMethod") // vyčerpávající `when` nad `ChybaToku`: jedna větev = jeden text
@Composable
private fun textChybyExportu(c: ChybaToku): String = when (c) {
    ChybaToku.Neexistuje -> stringResource(Res.string.export_err_not_found)

    is ChybaToku.NeniUplny -> stringResource(Res.string.export_err_not_complete)

    ChybaToku.Zastaraly -> stringResource(Res.string.export_err_outdated)

    // kopii před smazáním mapuje obrazovka mazání na vlastní text; sem se nedostane
    is ChybaToku.KopieOdmitnuta -> stringResource(Res.string.delete_err_failed)

    ChybaToku.ChybaProgramu -> stringResource(Res.string.export_err_program)

    ChybaToku.PrilisVelky -> stringResource(Res.string.export_err_too_big)

    ChybaToku.PrilisVelkyPriOvereni -> stringResource(Res.string.export_err_too_big_verify)

    ChybaToku.ObsahSeZmenil -> stringResource(Res.string.export_err_content_changed)

    ChybaToku.UlozenyNeodpovida -> stringResource(Res.string.export_err_mismatch)

    is ChybaToku.NekonzistentniRada -> stringResource(Res.string.export_err_series, c.rok, c.z)

    ChybaToku.NekonzistentniData -> stringResource(Res.string.export_err_data)

    ChybaToku.Priprava -> stringResource(Res.string.export_err_prepare)

    ChybaToku.JenOvereni -> stringResource(Res.string.export_jen_overeni)

    ChybaToku.NeverohodnyCas -> stringResource(Res.string.export_err_untrusted_time)

    ChybaToku.DbNedostupna -> stringResource(Res.string.export_err_db)

    ChybaToku.Neocekavana -> stringResource(Res.string.export_err_unexpected)

    ChybaToku.Zapis -> stringResource(if (jeIos()) Res.string.export_err_write_ios else Res.string.export_err_write)

    ChybaToku.Cteni -> stringResource(Res.string.export_err_read)

    ChybaToku.Zbytek -> stringResource(Res.string.export_err_leftover)

    ChybaToku.Vyprselo -> stringResource(Res.string.export_err_timeout)

    ChybaToku.Preruseno -> stringResource(Res.string.export_err_interrupted)

    ChybaToku.JizBezi -> stringResource(Res.string.export_err_running)

    ChybaToku.Nepodporovano -> stringResource(Res.string.export_err_unsupported)

    ChybaToku.NeplatnyCil -> stringResource(Res.string.export_err_target)

    ChybaToku.NeplatnyNazev -> stringResource(Res.string.export_err_name)

    ChybaToku.SdileniSelhalo -> stringResource(Res.string.export_err_share)

    is ChybaToku.MaloMista -> stringResource(Res.string.backup_err_space, c.mb)

    ChybaToku.ZalohaPrilisVelka -> stringResource(Res.string.backup_err_too_big)

    ChybaToku.ZalohaKontrola -> stringResource(Res.string.backup_err_check)

    ChybaToku.ZalohaNeshoda -> stringResource(Res.string.backup_err_mismatch)
}

/** Chyby, které uživatel sám nevyřeší: nabídne se nahlášení chyby a log. */
internal fun nabizetLog(c: ChybaToku): Boolean = when (c) {
    ChybaToku.ChybaProgramu, ChybaToku.PrilisVelky, ChybaToku.ObsahSeZmenil, ChybaToku.Neocekavana,
    ChybaToku.NekonzistentniData, is ChybaToku.NekonzistentniRada,
    ChybaToku.ZalohaPrilisVelka, ChybaToku.ZalohaKontrola,
    -> true

    else -> false
}

/** Karta chyby s akcemi podle druhu chyby (docs/40 kap. 4.7). */
@Composable
internal fun ChybaBlok(tok: StavToku.Chyba, akce: ExportAkce, modifier: Modifier = Modifier) {
    val rozmery = PokladnaTheme.rozmery
    val c = tok.chyba
    val rok = when (val p = tok.prikaz) {
        is PrikazExportu.Rocni -> p.rok
        is PrikazExportu.RocniNeuplny -> p.rok
        else -> null
    }
    // neúplný export se nezakládá: po zastarání se opakuje tentýž (docs/48 kap. 11.1)
    val neuplnyZastaraly = tok.prikaz is PrikazExportu.RocniNeuplny &&
        (c == ChybaToku.Zastaraly || c == ChybaToku.ObsahSeZmenil)
    OutlinedCard(modifier = modifier) {
        Column(modifier = Modifier.padding(rozmery.okraj), verticalArrangement = Arrangement.spacedBy(rozmery.mezera)) {
            Text(
                text = if (neuplnyZastaraly) {
                    stringResource(Res.string.export_err_outdated_incomplete)
                } else {
                    textChyby(c, tok.prikaz?.druhTextu)
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.error,
            )
            if (neuplnyZastaraly) {
                SekundarniAkce(stringResource(Res.string.common_try_again), akce.onZkusitZnovuTok)
            } else {
                AkceChyby(c, rok, akce)
            }
            if (nabizetLog(c)) HlaseniALog()
            SekundarniAkce(stringResource(Res.string.export_close), akce.onZavritVysledek)
        }
    }
}

@Composable
private fun AkceChyby(c: ChybaToku, rok: Int?, akce: ExportAkce) {
    when (c) {
        ChybaToku.Zastaraly, ChybaToku.ObsahSeZmenil -> if (rok != null) {
            PlnaAkce(stringResource(Res.string.export_action_new), { akce.onNovy(rok) })
        }

        is ChybaToku.NeniUplny -> if (rok != null) {
            SekundarniAkce(stringResource(Res.string.export_action_incomplete), { akce.onNeuplny(rok) })
        }

        ChybaToku.NeverohodnyCas -> SekundarniAkce(stringResource(Res.string.export_go_sale), akce.onProdej)

        ChybaToku.DbNedostupna, ChybaToku.Neocekavana, ChybaToku.Zapis, ChybaToku.Cteni, ChybaToku.Zbytek,
        ChybaToku.Vyprselo, ChybaToku.Preruseno, ChybaToku.UlozenyNeodpovida, ChybaToku.NeplatnyCil,
        ChybaToku.SdileniSelhalo, ChybaToku.JizBezi, ChybaToku.ZalohaNeshoda, is ChybaToku.MaloMista,
        ChybaToku.Priprava, ChybaToku.PrilisVelkyPriOvereni,
        -> SekundarniAkce(stringResource(Res.string.common_try_again), akce.onZkusitZnovuTok)

        else -> Unit
    }
}
