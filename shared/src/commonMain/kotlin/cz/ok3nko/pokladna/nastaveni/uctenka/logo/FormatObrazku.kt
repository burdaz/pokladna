package cz.ok3nko.pokladna.nastaveni.uctenka.logo

/** Podporované formáty loga (docs/51 kap. 7.1, Q9 A): jen PNG a JPEG, poznané podle magických bajtů. */
enum class FormatObrazku { PNG, JPEG }

private val MAGIE_PNG = intArrayOf(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
private val MAGIE_JPEG = intArrayOf(0xFF, 0xD8, 0xFF)

/** Formát podle prvních bajtů (přípona ani typ MIME se nevěří), nebo `null`. */
fun rozpoznejFormat(bajty: ByteArray): FormatObrazku? = when {
    zacina(bajty, MAGIE_PNG) -> FormatObrazku.PNG
    zacina(bajty, MAGIE_JPEG) -> FormatObrazku.JPEG
    else -> null
}

private fun zacina(bajty: ByteArray, magie: IntArray): Boolean =
    bajty.size >= magie.size && magie.indices.all { (bajty[it].toInt() and BAJT) == magie[it] }

private const val BAJT = 0xFF
