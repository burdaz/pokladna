package cz.ok3nko.pokladna.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme

/** Hlavní akce obrazovky: celá šířka, výška PokladnaTheme.rozmery.hlavniAkceVyska (roste s písmem). */
@Composable
fun PrimaryActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = PokladnaTheme.rozmery.hlavniAkceVyska),
    ) {
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}
