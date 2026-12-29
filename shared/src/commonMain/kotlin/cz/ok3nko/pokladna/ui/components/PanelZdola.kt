package cz.ok3nko.pokladna.ui.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Panel vysunutý zdola; `ModalBottomSheet` se jinde přímo nepoužívá. Otevře se vždy celý: v polovičním stavu zůstala
 * spodní tlačítka pod systémovou lištou a nešlo na ně ťuknout. Odsazení od lišty a klávesnice řeší `ModalBottomSheet`
 * sám; [obsah] má mít vlastní `verticalScroll` (velké písmo, klávesnice).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PanelZdola(onZavrit: () -> Unit, modifier: Modifier = Modifier, obsah: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onZavrit,
        modifier = modifier,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        content = obsah,
    )
}
