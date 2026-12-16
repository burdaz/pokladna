package cz.ok3nko.pokladna.cas

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

@Composable
internal actual fun platformniKontext(): Any? = LocalContext.current
