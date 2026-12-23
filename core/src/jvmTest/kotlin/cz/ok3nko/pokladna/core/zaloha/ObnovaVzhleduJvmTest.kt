package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.pokladna.core.db.ZnameKliceNastaveni
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Obnova vzhledu účtenky ze zálohy (docs/51 kap. 10, 11): každý klíč `uctenka.*` deklarovaný v `core` má ověření
 * hodnoty ([ZnameKliceNastaveni.VZHLED]) a `core` v žádné sadě zdrojů nedekóduje obrázky (dekodér je jen
 * v `shared` při výběru loga, nikdy při obnově).
 */
class ObnovaVzhleduJvmTest {
    private val zdroje = listOf("commonMain", "jvmCommon", "jvmMain", "androidMain", "iosMain")
        .map { File("src/$it/kotlin") }
        .filter { it.isDirectory }

    private fun soubory() = zdroje.flatMap { koren ->
        koren.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
    }

    @Test
    fun kazdyKlicUctenkyVKoduSeOverujeHodnotou() {
        val deklarace = Regex("""const val KLIC_[A-Z_]+\s*=\s*"(uctenka\.[^"]*)"""")
        val klice = soubory().flatMap { f -> deklarace.findAll(f.readText()).map { it.groupValues[1] } }.toSet()
        assertTrue("uctenka.text.konec" in klice, "sken musí najít klíč konce")
        assertTrue("uctenka.logo" in klice, "sken musí najít klíč loga")
        assertEquals(klice, ZnameKliceNastaveni.VZHLED, "klíč `uctenka.*` bez ověření hodnoty při obnově")
    }

    @Test
    fun coreNedekodujeObrazky() {
        val zakazane = listOf(
            "BitmapFactory", "ImageDecoder", "android.graphics.Bitmap", "decodeByteArray", "javax.imageio", "ImageIO",
            "UIImage", "CGImageSource", "NSImage", "platform.UIKit", "platform.ImageIO",
        )
        val nalezy = soubory().flatMap { f ->
            val text = f.readText()
            zakazane.filter { it in text }.map { "${f.path}: $it" }
        }
        assertTrue(soubory().size > 50, "sken musí projít zdroje core")
        assertEquals(emptyList(), nalezy)
    }
}
