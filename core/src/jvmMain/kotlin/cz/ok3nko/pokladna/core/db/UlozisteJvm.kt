package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.UlozisteDb
import cz.ok3nko.pokladna.core.UlozisteDbImpl
import cz.ok3nko.pokladna.core.zaloha.BaleniZip
import java.io.File

/** JVM: jen testy a nástroje (docs/22 kap. 2.1). */
internal fun ulozisteDbVAdresari(
    adresar: File,
    tovarna: DriverFactory = JvmDriverFactory(adresar),
    upravy: UpravySouboruDb = UpravySouboruFile(adresar, ::fsyncAdresareJvm),
): UlozisteDb = UlozisteDbImpl(
    klic = adresar.absoluteFile.normalize().path,
    tovarna = tovarna,
    upravy = upravy,
    cteni = { n -> CteciSpojeniJdbc(File(adresar, n.nazev).absolutePath) },
    jeIos = false,
    baleni = BaleniZip(adresar),
    // NOFOLLOW odmítá odkaz v kterékoli části cesty (macOS /var → /private/var): adresář kanonicky
    neduveryhodne = { n, immutable, rozpocet ->
        CteciSpojeniJdbcNeduveryhodne(File(adresar.canonicalFile, n.nazev).path, immutable, rozpocet)
    },
    neduveryhodneZapis = { n, rozpocet ->
        CteciSpojeniJdbcNeduveryhodne(File(adresar.canonicalFile, n.nazev).path, false, rozpocet, zapis = true)
    },
)
