package cz.ok3nko.pokladna.certifikat

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.io.Buffer
import kotlinx.io.RawSource
import kotlinx.io.readByteArray

/**
 * Přečte zdroj po blocích s vlastním počítadlem, nejvýš [limit] + 1 B; delší zdroj = `null`. Na velikost hlášenou
 * poskytovatelem souboru se nespoléhá (nemusí ji znát). Zdroj vždy zavře, chyby čtení předá volajícímu.
 *
 * Mimo `SouborP12.kt` a bez typů FileKitu: ten je přeložený pro Javu 21 a testy běží v CI na Javě 17.
 */
internal suspend fun prectiNejvys(limit: Int, otevri: () -> RawSource): ByteArray? = withContext(Dispatchers.IO) {
    otevri().use { zdroj ->
        val obsah = Buffer()
        while (obsah.size <= limit) {
            // opuštěné čtení (zavřená obrazovka) se ukončí po bloku
            ensureActive()
            if (zdroj.readAtMostTo(obsah, limit + 1L - obsah.size) < 0) break
        }
        if (obsah.size > limit) null else obsah.readByteArray()
    }
}
