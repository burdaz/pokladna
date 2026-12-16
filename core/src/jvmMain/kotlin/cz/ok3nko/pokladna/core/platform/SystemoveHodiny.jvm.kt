package cz.ok3nko.pokladna.core.platform

/** JVM: jen testy; `nanoTime` nezaručuje spánek, příznak `false`. */
actual fun systemoveHodiny(): Hodiny = SystemoveHodiny({ System.nanoTime() / NS_NA_MS }, false)

private const val NS_NA_MS = 1_000_000L
