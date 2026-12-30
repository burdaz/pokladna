@file:Suppress("MatchingDeclarationName", "TooManyFunctions") // soubor = sada komponent, výčet úrovně je jen pomocný

package cz.ok3nko.pokladna.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.jadro.BarvaChipu
import cz.ok3nko.pokladna.jadro.ChipFronty
import cz.ok3nko.pokladna.log.SdileniLoguViewModel
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.chip_action_needed
import cz.ok3nko.pokladna.resources.chip_all_done
import cz.ok3nko.pokladna.resources.chip_all_done_test
import cz.ok3nko.pokladna.resources.chip_all_done_test_short
import cz.ok3nko.pokladna.resources.chip_checking
import cz.ok3nko.pokladna.resources.chip_idle
import cz.ok3nko.pokladna.resources.chip_over_24h
import cz.ok3nko.pokladna.resources.chip_pending
import cz.ok3nko.pokladna.resources.chip_sending_off
import cz.ok3nko.pokladna.resources.chip_unknown
import cz.ok3nko.pokladna.resources.common_back
import cz.ok3nko.pokladna.resources.env_block_share_failed
import cz.ok3nko.pokladna.resources.env_block_share_log
import cz.ok3nko.pokladna.resources.playground_banner
import cz.ok3nko.pokladna.resources.report_log_note
import cz.ok3nko.pokladna.resources.zk_banner
import cz.ok3nko.pokladna.resources.zk_banner_description
import cz.ok3nko.pokladna.resources.zk_banner_end
import cz.ok3nko.pokladna.resources.zk_chip_short
import cz.ok3nko.pokladna.ui.formaty.formatKc
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import cz.ok3nko.pokladna.zkouska.LocalZkusebni
import cz.ok3nko.pokladna.zkouska.MistoZkousky
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** Úroveň stavového pruhu/karty; stav se nikdy neukazuje jen barvou (vždy ikona a text). */
enum class UrovenStavu { INFO, OK, VAROVANI, CHYBA }

private data class BarvyStavu(val pozadi: Color, val text: Color, val ikona: String)

@Composable
private fun barvy(u: UrovenStavu): BarvyStavu {
    val s = PokladnaTheme.stavy
    val m = MaterialTheme.colorScheme
    return when (u) {
        UrovenStavu.INFO -> BarvyStavu(m.surfaceVariant, m.onSurfaceVariant, "ℹ")
        UrovenStavu.OK -> BarvyStavu(s.okKontejner, s.naOkKontejner, "✔")
        UrovenStavu.VAROVANI -> BarvyStavu(s.varovaniKontejner, s.naVarovaniKontejner, "⚠")
        UrovenStavu.CHYBA -> BarvyStavu(m.errorContainer, m.onErrorContainer, "⛔")
    }
}

/**
 * Pruh „TEST – PLAYGROUND“ nad celou aplikací (jen ladicí sestavení, nejde zavřít). Stavový řádek si odsadí sám,
 * [PruhNadObsahem] s tím počítá.
 */
@Composable
fun PlaygroundPruh(modifier: Modifier = Modifier) {
    val s = PokladnaTheme.stavy
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(s.playground)
            .statusBarsPadding()
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(Res.string.playground_banner),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = s.naPlayground,
        )
    }
}

/**
 * Velký pruh „ZKUŠEBNÍ REŽIM“ nad celou aplikací místo pruhu playgroundu (docs/45 kap. 3.4): tmavý pruh s bílým tučným
 * textem na jeden řádek (čtečka čte i „tržby se neevidují“), nejde zavřít; [onUkoncit] = konec zkoušky. Výšku drží
 * „Ukončit“. Stavový řádek si odsadí sám, [PruhNadObsahem] s tím počítá.
 */
@Composable
fun ZkusebniPruh(modifier: Modifier = Modifier, onUkoncit: () -> Unit = {}) {
    val s = PokladnaTheme.stavy
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(s.zkouska)
            .statusBarsPadding()
            .padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val popis = stringResource(Res.string.zk_banner_description)
        JedenRadek(
            text = stringResource(Res.string.zk_banner),
            styl = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = s.naZkouska),
            modifier = Modifier.weight(1f).clearAndSetSemantics { contentDescription = popis },
        )
        TextButton(onClick = onUkoncit, modifier = Modifier.heightIn(min = PokladnaTheme.rozmery.dotykMin)) {
            Text(
                text = stringResource(Res.string.zk_banner_end),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = s.naZkouska,
                textDecoration = TextDecoration.Underline,
            )
        }
    }
}

/**
 * Stavový pruh: ikona + text + volitelná akce; nahoře obrazovky nebo v seznamu pruhů. S [celyKlikaci] je místo
 * tlačítka ťuknutelný celý pruh se šipkou a [akce] čte jen čtečka: tlačítko by na úzkém telefonu vytlačilo text
 * nebo košík (docs/49 kap. 12).
 */
@Composable
fun StavovyPruh(
    uroven: UrovenStavu,
    text: String,
    modifier: Modifier = Modifier,
    akce: String? = null,
    onAkce: (() -> Unit)? = null,
    celyKlikaci: Boolean = false,
) {
    val b = barvy(uroven)
    val rozmery = PokladnaTheme.rozmery
    val sAkci = akce != null && onAkce != null
    val klik = if (celyKlikaci && akce != null && onAkce != null) {
        Modifier.clickable(onClickLabel = akce, role = Role.Button, onClick = onAkce).heightIn(min = rozmery.dotykMin)
    } else {
        Modifier
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = b.pozadi,
        contentColor = b.text,
        shape = MaterialTheme.shapes.small,
    ) {
        Row(
            modifier = klik.padding(rozmery.mezera),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(rozmery.mezera),
        ) {
            Text(text = b.ikona, style = MaterialTheme.typography.titleMedium)
            Text(text = text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            when {
                !sAkci -> Unit

                celyKlikaci -> Text(
                    text = "›",
                    style = MaterialTheme.typography.headlineSmall,
                    // Nahoře: z vysokého pruhu bývá na malém displeji vidět jen první řádek.
                    modifier = Modifier.align(Alignment.Top).clearAndSetSemantics {},
                )

                else -> TlacitkoPruhu(akce.orEmpty(), onAkce ?: {}, b.text)
            }
        }
    }
}

@Composable
private fun TlacitkoPruhu(akce: String, onAkce: () -> Unit, barva: Color) {
    TextButton(onClick = onAkce, modifier = Modifier.heightIn(min = PokladnaTheme.rozmery.dotykMin)) {
        Text(text = akce, style = MaterialTheme.typography.labelMedium, color = barva)
    }
}

/** Karta se zprávou, která zakazuje pokračování (místo číselníku, onboardingu apod.). */
@Composable
fun KartaBlokace(
    titulek: String,
    text: String,
    modifier: Modifier = Modifier,
    uroven: UrovenStavu = UrovenStavu.CHYBA,
    obsah: @Composable () -> Unit = {},
) {
    val b = barvy(uroven)
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = b.pozadi,
        contentColor = b.text,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(2.dp, b.text),
    ) {
        Column(
            modifier = Modifier.padding(PokladnaTheme.rozmery.okraj),
            verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera)) {
                Text(text = b.ikona, style = MaterialTheme.typography.titleLarge)
                Text(text = titulek, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            }
            Text(text = text, style = MaterialTheme.typography.bodyLarge)
            obsah()
        }
    }
}

/** Hlavička podobrazovky: Zpět (≥ 56 dp) a titulek. */
@Composable
fun ObrazovkaHlavicka(titulek: String, onZpet: (() -> Unit)?, modifier: Modifier = Modifier) {
    val zpet = stringResource(Res.string.common_back)
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        // bez předchozí obrazovky (první krok onboardingu) se Zpět neukazuje – vedlo by na prázdný zásobník
        if (onZpet != null) {
            TextButton(
                onClick = onZpet,
                modifier = Modifier
                    .heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska)
                    .widthIn(min = PokladnaTheme.rozmery.tlacitkoVyska)
                    .semantics { contentDescription = zpet },
            ) {
                Text(text = "←", style = MaterialTheme.typography.headlineSmall)
            }
        }
        Text(text = titulek, style = MaterialTheme.typography.titleLarge)
    }
}

/** Chip fronty v liště: barva podle [ChipFronty.barva] + ikona + text; ťuk otevře Stav EET. */
@Composable
fun FrontaChip(chip: ChipFronty, test: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val s = PokladnaTheme.stavy
    val m = MaterialTheme.colorScheme
    val (pozadi, text, ikona) = when (chip.barva) {
        BarvaChipu.NEUTRALNI -> Triple(m.surfaceVariant, m.onSurfaceVariant, "●")
        BarvaChipu.ZELENA -> Triple(s.okKontejner, s.naOkKontejner, "✔")
        BarvaChipu.ZLUTA -> Triple(s.varovaniKontejner, s.naVarovaniKontejner, "⚠")
        BarvaChipu.CERVENA -> Triple(m.errorContainer, m.onErrorContainer, "⛔")
    }
    // čtečka čte plný text, v liště je místo jen na krátký
    val popis = textChipu(chip, test)
    val viditelny = when {
        LocalZkusebni.current -> stringResource(Res.string.zk_chip_short)
        test && chip == ChipFronty.VseEvidovano -> stringResource(Res.string.chip_all_done_test_short)
        else -> popis
    }
    // viditelně jen po výšku textu; dotykových 48 dp drží `Surface(onClick)` sama
    Surface(
        onClick = onClick,
        modifier = modifier.semantics { contentDescription = popis },
        color = pozadi,
        contentColor = text,
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp).clearAndSetSemantics {},
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(text = ikona, style = MaterialTheme.typography.labelSmall)
            Text(
                text = viditelny,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Text na jeden řádek: písmo klesá z velikosti [styl]u až na [nejmensi], sám se nikdy nezalomí. [radku] > 1 jen pro
 * text se zalomením `\n`.
 */
@Composable
internal fun JedenRadek(
    text: String,
    styl: TextStyle,
    modifier: Modifier = Modifier,
    zarovnani: TextAlign = TextAlign.Start,
    nejmensi: TextUnit = MIN_PISMO_POPISKU,
    radku: Int = 1,
) {
    BasicText(
        text = text,
        style = styl.copy(color = styl.color.takeOrElse { LocalContentColor.current }, textAlign = zarovnani),
        maxLines = radku,
        softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = nejmensi, maxFontSize = styl.fontSize),
        modifier = modifier,
    )
}

private val MIN_PISMO_POPISKU = 12.sp

/** Text chipu fronty; ve zkoušce vždy „Zkouška – neodesílá se“ (docs/45 kap. 3.3), žádný stav fronty. */
@Composable
fun textChipu(chip: ChipFronty, test: Boolean): String = if (LocalZkusebni.current) {
    MistoZkousky.CHIP_FRONTY.text()
} else {
    textChipuOstry(chip, test)
}

@Composable
private fun textChipuOstry(chip: ChipFronty, test: Boolean): String = when (chip) {
    ChipFronty.NicNeceka -> stringResource(Res.string.chip_idle)

    ChipFronty.Neznamy -> stringResource(Res.string.chip_unknown)

    ChipFronty.Zjistuji -> stringResource(Res.string.chip_checking)

    ChipFronty.OdesilaniVypnuto -> stringResource(Res.string.chip_sending_off)

    ChipFronty.ZasahNutny -> stringResource(Res.string.chip_action_needed)

    is ChipFronty.CekaPres24h -> stringResource(Res.string.chip_over_24h, chip.pocet)

    is ChipFronty.Ceka -> stringResource(Res.string.chip_pending, chip.pocet)

    ChipFronty.VseEvidovano ->
        stringResource(if (test) Res.string.chip_all_done_test else Res.string.chip_all_done)
}

/** Částka velkým písmem (jednotný formát přes `formatKc`). */
@Composable
fun CastkaText(castka: Halere, modifier: Modifier = Modifier, velka: Boolean = true) {
    Text(
        text = formatKc(castka),
        style = if (velka) MaterialTheme.typography.displaySmall else MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.End,
        modifier = modifier,
    )
}

/** Tlačítko „Sdílet log“ s vlastním ViewModelem (stav běží/chyba). */
@Composable
fun SdiletLogTlacitko(modifier: Modifier = Modifier, viewModel: SdileniLoguViewModel = koinViewModel()) {
    val stav by viewModel.stav.collectAsStateWithLifecycle()
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera)) {
        OutlinedButton(
            onClick = viewModel::sdilej,
            enabled = !stav.bezi,
            modifier = Modifier.fillMaxWidth().heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska),
        ) {
            Text(text = stringResource(Res.string.env_block_share_log), style = MaterialTheme.typography.labelLarge)
        }
        Text(text = stringResource(Res.string.report_log_note), style = MaterialTheme.typography.bodyMedium)
        if (stav.chyba) {
            Text(
                text = stringResource(Res.string.env_block_share_failed),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

/** Sekundární akce karty (56 dp). */
@Composable
fun SekundarniAkce(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska),
    ) {
        Text(text = text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

/** Plná akce 56 dp (jiná než hlavní 64 dp). */
@Composable
fun PlnaAkce(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = TVAR_PLNE_AKCE,
        modifier = modifier.fillMaxWidth().heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska),
    ) {
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}

/** Do výšky 72 dp shodné s plným zaoblením M3; vyšší (velké písmo) tlačítko už nezakulatí roh přes text. */
private val TVAR_PLNE_AKCE = RoundedCornerShape(36.dp)
