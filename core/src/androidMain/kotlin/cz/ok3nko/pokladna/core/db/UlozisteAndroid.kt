package cz.ok3nko.pokladna.core.db

import android.content.Context
import cz.ok3nko.pokladna.core.UlozisteDb
import cz.ok3nko.pokladna.core.UlozisteDbImpl
import cz.ok3nko.pokladna.core.zaloha.BaleniZip
import java.io.File

/** Úložiště DB aplikace: `noBackupFilesDir/pokladna` (mimo zálohu; `dataExtractionRules` PR 7). */
fun ulozisteDb(context: Context): UlozisteDb = ulozisteDbVAdresari(context, File(context.noBackupFilesDir, "pokladna"))

/**
 * Úložiště DB zkušebního procesu (docs/45 kap. 3.1): `noBackupFilesDir/zkouska`, nikdy ne adresář ostré evidence
 * (`pokladna`); zkušební proces v ní nic nečte, nezakládá ani nemaže.
 */
fun ulozisteDbZkousky(context: Context): UlozisteDb =
    ulozisteDbVAdresari(context, File(context.noBackupFilesDir, NAZEV_ADRESARE_ZKOUSKY))

/**
 * Úložiště značky „zkouška proběhla“ (docs/45 kap. 3.5): vlastní adresář `noBackupFilesDir/zkouska-znacka`,
 * mimo adresář zkoušky i ostré evidence.
 */
fun ulozisteZnackyZkousky(context: Context): UlozisteDb =
    ulozisteDbVAdresari(context, File(context.noBackupFilesDir, NAZEV_ADRESARE_ZNACKY))

/** Název adresáře značky zkoušky v `noBackupFilesDir`. */
const val NAZEV_ADRESARE_ZNACKY: String = "zkouska-znacka"

/** Název adresáře zkušební DB v `noBackupFilesDir`; úklid v `core` ho dostává přes [ulozisteDbZkousky]. */
const val NAZEV_ADRESARE_ZKOUSKY: String = "zkouska"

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
