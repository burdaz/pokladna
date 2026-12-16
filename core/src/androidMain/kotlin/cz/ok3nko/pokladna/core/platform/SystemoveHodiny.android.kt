package cz.ok3nko.pokladna.core.platform

import android.os.SystemClock

/**
 * Příznak [Hodiny.monotonicVcetneSpanku] pro Android. **Zůstává `false`** (rozhodnutí autora Q5 B, docs/32 kap. 4.1,
 * 15. 12. 2026): do pilotu odchylka hodin od FS jen varuje, pravidlo 2a ani automatické splnění pravidel 3 a 5
 * neblokují. `elapsedRealtime` spánek počítá (dokumentace Androidu), ale kontraktní test spánku na zařízení
 * (`SpanekHodinTest`, ≥ 5 min) je zatím jen záznam. Přepnutí na `true` je samostatná malá změna po pilotu,
 * opřená o výsledek tohoto testu.
 */
private const val SPANEK_OVEREN_ANDROID = false

actual fun systemoveHodiny(): Hodiny = SystemoveHodiny(SystemClock::elapsedRealtime, SPANEK_OVEREN_ANDROID)
