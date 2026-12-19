@file:OptIn(ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.zkouska

import cz.ok3nko.pokladna.prostredi.Provoz
import kotlinx.io.files.FileSystem
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemPathSeparator
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi

/**
 * Stav DB zkušebního procesu: `true`, jakmile se DB v procesu otevírala (nastavuje lambda `ulozisteDb` zkušebního
 * grafu). Po otevření se úklid zkoušky už nikdy nespustí (soubory může držet otevřený driver).
 */
class StavDbZkousky {
    private val otevrena = AtomicBoolean(false)

    fun oznacOtevreni() = otevrena.store(true)

    fun jeOtevrena(): Boolean = otevrena.load()
}

/**
 * Úklid zkušebních dat před novou zkouškou (docs/45 kap. 3.5). Smaže **jen adresář zkoušky** a jen když:
 * proces je zkušební, hlavní proces výslovně uvedl „nová“, DB v procesu ještě nebyla otevřená a adresář zkoušky
 * neleží v adresáři ostré evidence ani naopak a neobsahuje značku. Ostrá evidence ani značka se nikdy nesmažou.
 */
class UklidZkousky(private val fs: FileSystem = SystemFileSystem) {

    /** `true` = adresář zkoušky smazán (nebo neexistoval); `false` = podmínky nesplněny, nebo chyba. */
    @Suppress("TooGenericExceptionCaught", "SwallowedException", "LongParameterList")
    fun uklid(
        provoz: Provoz,
        nova: Boolean?,
        dbOtevrena: Boolean,
        adresarZkousky: Path,
        ostryAdresar: Path,
        znacka: Path,
    ): Boolean {
        val smiMazat = provoz == Provoz.ZKUSEBNI && nova == true && !dbOtevrena &&
            jeBezpecny(adresarZkousky, ostryAdresar, znacka)
        return smiMazat && try {
            smazObsah(adresarZkousky)
            fs.delete(adresarZkousky, mustExist = false)
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun jeBezpecny(zkouska: Path, ostry: Path, znacka: Path): Boolean {
        val z = zkouska.toString()
        val o = ostry.toString()
        val m = znacka.toString()
        return z.isNotEmpty() && o.isNotEmpty() && m.isNotEmpty() && !prekryva(z, o) && !prekryva(z, m)
    }

    /** Stejná cesta nebo jedna uvnitř druhé (po segmentech, ne po předponě znaků). */
    private fun prekryva(a: String, b: String): Boolean =
        a == b || a.startsWith(b + SystemPathSeparator) || b.startsWith(a + SystemPathSeparator)

    private fun smazObsah(adresar: Path) {
        if (!fs.exists(adresar)) return
        for (dite in fs.list(adresar)) {
            if (fs.metadataOrNull(dite)?.isDirectory == true) {
                smazObsah(dite)
                fs.delete(dite, mustExist = false)
            } else {
                fs.delete(dite, mustExist = false)
            }
        }
    }
}
