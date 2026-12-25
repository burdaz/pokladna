package cz.ok3nko.pokladna.di

// Jen ASCII číslice: `\d` na Androidu (ICU) přijme i jiné číslice Unicode.
private val VZOR_VERZE = Regex("^([0-9]{1,2})\\.([0-9]{1,2})\\.([0-9]{1,2})$")

private const val NASOBEK_MAJOR = 10_000
private const val NASOBEK_MINOR = 100

/**
 * Kód verze aplikace stejným schématem jako Android `versionCode` (docs/21): `MAJOR*10000 + MINOR*100 + PATCH`
 * z řetězce `X.Y.Z` (`"0.3.0"` → 300). Každá složka má jednu nebo dvě číslice; jiný tvar (prázdný, předpona, přípona,
 * více složek) = `null`. Používá ho iOS pro `CFBundleShortVersionString` (docs/53 kap. 1.1).
 */
internal fun kodVerze(marketing: String): Int? {
    val m = VZOR_VERZE.matchEntire(marketing) ?: return null
    val (major, minor, patch) = m.destructured
    return major.toInt() * NASOBEK_MAJOR + minor.toInt() * NASOBEK_MINOR + patch.toInt()
}
