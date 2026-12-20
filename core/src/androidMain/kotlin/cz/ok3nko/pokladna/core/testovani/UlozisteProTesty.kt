package cz.ok3nko.pokladna.core.testovani

import android.content.Context
import cz.ok3nko.pokladna.core.UlozisteDb
import cz.ok3nko.pokladna.core.db.ulozisteDbVAdresari
import java.io.File

/**
 * Úložiště DB v **izolovaném adresáři** pro instrumentační testy `shared` (skutečné `PokladnaCore` bez dotyku dat
 * aplikace). **Jen pro testy** ([JenProTesty]); nikdy nad adresářem aplikace: adresář shodný s produkčním úložištěm
 * (`noBackupFilesDir/pokladna`, viz `ulozisteDb(context)`) se odmítne výjimkou [IllegalArgumentException].
 * Ostatní parametry otevření (`OtevreniParametry`: fake `ZarizeniTrezor`, `Hodiny`, `ParametryEet`, prostředí) jsou
 * veřejné a sestaví se v testu.
 */
@JenProTesty
fun ulozisteDbProTesty(context: Context, adresar: File): UlozisteDb {
    val produkcni = File(context.noBackupFilesDir, "pokladna").absoluteFile.normalize()
    require(adresar.absoluteFile.normalize() != produkcni) { "Adresář aplikace nesmí sloužit testům" }
    return ulozisteDbVAdresari(context, adresar)
}
