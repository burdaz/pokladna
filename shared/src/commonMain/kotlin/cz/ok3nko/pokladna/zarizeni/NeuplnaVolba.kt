@file:Suppress("MatchingDeclarationName") // společné části volby Z pro onboarding a dialog rozhodnutí

package cz.ok3nko.pokladna.zarizeni

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import cz.ok3nko.pokladna.jadro.VolbaZ
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.dev_z_old_backup
import cz.ok3nko.pokladna.resources.onb_dev_last_number
import cz.ok3nko.pokladna.resources.onb_dev_last_number_invalid
import cz.ok3nko.pokladna.resources.onb_dev_used_z
import cz.ok3nko.pokladna.resources.onb_dev_z_incomplete
import cz.ok3nko.pokladna.ui.components.StavovyPruh
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import org.jetbrains.compose.resources.stringResource

/** Číslo účtenky `RRZNNNNNNN` má 10 číslic. */
private const val DELKA_CISLA = 10

/** Vstup „dříve použitá čísla zařízení“: jen číslice 1–9, bez opakování, vzestupně. */
internal fun cislaZ(v: String): String = v.filter { it in '1'..'9' }.toSet().sorted().joinToString("")

/** Vstup „poslední číslo účtenky“: jen číslice, nejvýš 10. */
internal fun cislicePosledniho(v: String): String = v.filter { it in '0'..'9' }.take(DELKA_CISLA)

/**
 * Proč je volba Z neúplná: na iPhonu obnova telefonu ze zálohy (docs/54 kap. 7.3, R-Z1), jinak obecný text.
 * [jinyDuvod] = neúplnost, kterou `core` ve volbě nehlásí (chybějící údaje, vyžádané potvrzení).
 */
@Composable
internal fun DuvodyNeuplnosti(volba: VolbaZ, jinyDuvod: Boolean) {
    if (volba.trezorMuzeBytStary) StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.dev_z_old_backup))
    if (!volba.trezorMuzeBytStary || volba.neuplnaJinak || jinyDuvod) {
        StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.onb_dev_z_incomplete))
    }
}

/** Vstupy ručního vyloučení: dříve použitá Z a poslední číslo účtenky. */
@Composable
internal fun PoleDrivejsichCisel(
    drivePouzitaZ: String,
    posledniCislo: String,
    posledniNeplatne: Boolean,
    enabled: Boolean,
    onDrivePouzitaZ: (String) -> Unit,
    onPosledniCislo: (String) -> Unit,
) {
    OutlinedTextField(
        value = drivePouzitaZ,
        onValueChange = onDrivePouzitaZ,
        enabled = enabled,
        label = { Text(stringResource(Res.string.onb_dev_used_z)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = posledniCislo,
        onValueChange = onPosledniCislo,
        enabled = enabled,
        label = { Text(stringResource(Res.string.onb_dev_last_number)) },
        isError = posledniNeplatne,
        supportingText = if (posledniNeplatne) {
            ({ Text(stringResource(Res.string.onb_dev_last_number_invalid)) })
        } else {
            null
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
    )
}
