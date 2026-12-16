package cz.ok3nko.pokladna.core.export

import cz.ok3nko.pokladna.core.db.sCore
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContentEquals

/**
 * `tools/export-verify/golden-v1.csv` (vstup `verify_export.py`) musí být bajtově shodný s [GOLDEN_V1]. Při změně
 * formátu (nová verze) soubor přegenerujte: `EXPORT_GOLDEN_ZAPIS=1 tools/claude/gradle.sh :core:jvmTest --rerun`
 * (jen test `ExportGoldenSouborJvmTest`).
 */
class ExportGoldenSouborJvmTest {
    private val soubor = File("../tools/export-verify/golden-v1.csv")

    @Test
    fun souborProVerifyExportOdpovidaGoldenKonstante() = sCore { adresar ->
        if (System.getenv("EXPORT_GOLDEN_ZAPIS") == "1") soubor.writeBytes(vytvorGolden(adresar))
        assertContentEquals(GOLDEN_V1.encodeToByteArray(), soubor.readBytes())
    }
}
