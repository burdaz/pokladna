package cz.ok3nko.pokladna.zkouska

import kotlinx.io.buffered
import kotlinx.io.files.FileSystem
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.writeString

/**
 * Značka „zkouška proběhla“ (docs/45 kap. 3.5): soubor **mimo** adresář zkoušky i adresář ostré evidence.
 * Zapíše ji hlavní proces **před** otevřením zkoušky, smaže ji jen potvrzení návratu do ostrého provozu. Neurčuje
 * provoz, jen říká, že je nutné ukázat přechodovou obrazovku.
 *
 * Fail-closed: chyba čtení = značka **existuje** (přechodová obrazovka se ukáže); nejde-li zapsat, zkouška se neotevře.
 */
class ZnackaZkousky(
    private val soubor: Path,
    private val fs: FileSystem = SystemFileSystem,
    /** Čtení existence; šev pro test chyby čtení. */
    private val cteni: (Path) -> Boolean = { fs.exists(it) },
) {

    /** `true` = značka je na disku; nejde-li ji zapsat (I/O chyba), `false` a zkouška se **neotevře**. */
    @Suppress("TooGenericExceptionCaught", "SwallowedException") // chyba I/O = nezapsáno (fail-closed)
    fun zapis(): Boolean = try {
        soubor.parent?.let { fs.createDirectories(it) }
        fs.sink(soubor).buffered().use { it.writeString(OBSAH) }
        fs.exists(soubor)
    } catch (e: Exception) {
        false
    }

    /** `true` = značka po volání neexistuje (idempotentní); `false` = nejde smazat (zůstane, ukáže se znovu). */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    fun smaz(): Boolean = try {
        fs.delete(soubor, mustExist = false)
        !fs.exists(soubor)
    } catch (e: Exception) {
        false
    }

    /** Existuje-li značka; **chyba čtení = existuje** (obrazovka se ukáže). */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    fun existuje(): Boolean = try {
        cteni(soubor)
    } catch (e: Exception) {
        true
    }

    override fun toString(): String = "ZnackaZkousky"

    private companion object {
        const val OBSAH = "1"
    }
}
