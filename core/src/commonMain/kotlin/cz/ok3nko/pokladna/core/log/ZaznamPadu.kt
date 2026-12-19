package cz.ok3nko.pokladna.core.log

import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readString
import kotlinx.io.writeString

/**
 * Soubor se záznamem posledního pádu v adresáři logů (docs/42 B-D5). Zapisuje se synchronně, protože fronta logu
 * se při pádu ztratí; další start obsah převezme do logu. Export logu ho nečte. Obsah (bez textu výjimky a osobních
 * údajů) skládá volající.
 *
 * @param adresar adresář logů procesu ([NastaveniLogu.adresar]), musí existovat
 */
class ZaznamPadu(adresar: String) {
    private val soubor = Path(adresar, NAZEV)

    /** Přepíše předchozí záznam. @throws kotlinx.io.IOException soubor nejde zapsat */
    fun zapis(text: String) {
        SystemFileSystem.sink(soubor).buffered().use { it.writeString(text) }
    }

    /**
     * Vrátí záznam (nejvýš prvních [MAX_DELKA] bajtů, i z poškozeného souboru) a smaže ho; `null` = žádný není.
     *
     * @throws kotlinx.io.IOException soubor nejde přečíst nebo smazat
     */
    fun prevezmi(): String? {
        val meta = SystemFileSystem.metadataOrNull(soubor)?.takeIf { it.isRegularFile } ?: return null
        val text = SystemFileSystem.source(soubor).buffered().use { it.readString(minOf(meta.size, MAX_DELKA)) }
        SystemFileSystem.delete(soubor, mustExist = false)
        return text
    }

    companion object {
        const val NAZEV = "pad.txt"
        const val MAX_DELKA = 64L * 1024
    }
}
