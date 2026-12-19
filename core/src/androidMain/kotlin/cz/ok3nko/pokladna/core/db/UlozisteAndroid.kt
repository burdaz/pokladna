package cz.ok3nko.pokladna.core.db

import android.content.Context
import cz.ok3nko.pokladna.core.UlozisteDb
import cz.ok3nko.pokladna.core.UlozisteDbImpl
import cz.ok3nko.pokladna.core.zaloha.BaleniZip
import java.io.File

/** Úložiště DB aplikace: `noBackupFilesDir/pokladna` (mimo zálohu; `dataExtractionRules` PR 7). */
fun ulozisteDb(context: Context): UlozisteDb = ulozisteDbVAdresari(context, File(context.noBackupFilesDir, "pokladna"))

/** Testy na zařízení: libovolný adresář aplikace. */
internal fun ulozisteDbVAdresari(
    context: Context,
    adresar: File,
    upravy: UpravySouboruDb = UpravySouboruFile(adresar, ::fsyncAdresareAndroid),
): UlozisteDb = UlozisteDbImpl(
    klic = adresar.absoluteFile.normalize().path,
    tovarna = AndroidDriverFactory(context.applicationContext, adresar),
    upravy = upravy,
    cteni = { n -> CteciSpojeniAndroid(File(adresar, n.nazev).absolutePath) },
    jeIos = false,
    baleni = BaleniZip(adresar),
    neduveryhodne = { n, _, rozpocet ->
        CteciSpojeniAndroidNeduveryhodne(File(adresar, n.nazev).absolutePath, rozpocet)
    },
    neduveryhodneZapis = { n, rozpocet ->
        CteciSpojeniAndroidNeduveryhodne(File(adresar, n.nazev).absolutePath, rozpocet, zapis = true)
    },
)
