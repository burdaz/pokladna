package cz.ok3nko.pokladna.cas

import androidx.compose.runtime.Composable

/** Platformní kontext pro systémové akce z UI: Android = `LocalContext.current` (Activity), iOS = `null`. */
@Composable
internal expect fun platformniKontext(): Any?
