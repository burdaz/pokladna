package cz.ok3nko.pokladna.core.log

import kotlinx.io.IOException
import kotlinx.io.Sink
import kotlinx.io.buffered
import kotlinx.io.files.FileSystem
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readLine
import kotlinx.io.writeString
import kotlin.time.Instant

/**
 * Údaje o zařízení do hlavičky exportu logu (dodá platformní vrstva). Prostředí doplní [Logovani]
 * ze záznamu [Logovani.zaznamenejProstredi]. Hodnoty projdou redakcí jako ostatní řádky.
 */
data class HlavickaExportu(
    val verzeAplikace: String,
    val os: String,
    val model: String,
    val typBuildu: String,
    val pasmo: String,
)

/** Sestavení a úklid souborů exportu logu. Čte i zapisuje po řádcích (stream), ne celé soubory. */
internal object ExportLogu {
    const val ADRESAR = "export-logu"
    const val PREDPONA = "pokladna-log-"
    const val PRIPONA = ".txt"
    const val MAX_STARI_S = 24L * 3600

    /** Soubory logu od nejstaršího (`pokladna-4.log`) po nejnovější (`pokladna.log`), i neexistující. */
    fun souboryLogu(n: NastaveniLogu): List<Path> = buildList {
        for (i in n.pocetSouboru - 1 downTo 1) add(Path(n.adresar, "${Logovani.NAZEV}-$i.log"))
        add(Path(n.adresar, "${Logovani.NAZEV}.log"))
    }

    fun nazevSouboru(ted: Instant): String = PREDPONA + UtcCas.kompaktni(ted.epochSeconds) + PRIPONA

    /** Čas exportu z názvu souboru (epoch s); `null` pro cizí soubory. */
    fun casZNazvu(nazev: String): Long? {
        if (!nazev.startsWith(PREDPONA) || !nazev.endsWith(PRIPONA)) return null
        return UtcCas.zKompaktniho(nazev.substring(PREDPONA.length, nazev.length - PRIPONA.length))
    }

    fun zapis(
        cilovyAdresar: Path,
        hlavicka: HlavickaExportu,
        prostredi: String?,
        zahozeno: Long,
        soubory: List<Path>,
        ted: Instant,
        fs: FileSystem = SystemFileSystem,
    ): Path {
        overAdresar(cilovyAdresar)
        fs.createDirectories(cilovyAdresar)
        val cil = Path(cilovyAdresar, nazevSouboru(ted))
        fs.sink(cil).buffered().use { out ->
            val radky = listOf(
                "Stánková pokladna – export logu",
                "vytvořeno: ${UtcCas.iso(ted.toEpochMilliseconds())}",
                "verze aplikace: ${hlavicka.verzeAplikace}",
                "OS: ${hlavicka.os}",
                "zařízení: ${hlavicka.model}",
                "typ buildu: ${hlavicka.typBuildu}",
                "prostředí: ${prostredi ?: "nezaznamenáno"}",
                "časové pásmo zařízení: ${hlavicka.pasmo} (časy v logu jsou v UTC)",
                "zahozené zprávy (plná fronta): $zahozeno",
                "upozornění: log se zapisuje i během exportu; při rotaci souborů může část záznamů chybět " +
                    "nebo se opakovat. Citlivé údaje jsou nahrazené značkami <…>.",
            )
            radky.forEach { out.radek(Redakce.radekExportu(it)) }
            for (soubor in soubory) {
                out.radek("")
                out.radek("===== ${soubor.name} =====")
                pripojSoubor(fs, soubor, out)
            }
        }
        return cil
    }

    private fun pripojSoubor(fs: FileSystem, soubor: Path, out: Sink) {
        val zdroj = try {
            if (!fs.exists(soubor)) return out.radek("(soubor neexistuje)")
            fs.source(soubor).buffered()
        } catch (e: IOException) {
            // rotace mezi exists() a otevřením
            return out.radek("(soubor nelze otevřít: ${e::class.simpleName})")
        }
        zdroj.use { src ->
            while (true) {
                val radek = src.readLine() ?: break
                out.radek(Redakce.radekExportu(radek))
            }
        }
    }

    fun uklid(cilovyAdresar: Path, ted: Instant, fs: FileSystem = SystemFileSystem) {
        overAdresar(cilovyAdresar)
        if (!fs.exists(cilovyAdresar)) return
        val exporty = fs.list(cilovyAdresar)
            .filter { fs.metadataOrNull(it)?.isRegularFile == true }
            .mapNotNull { p -> casZNazvu(p.name)?.let { p to it } }
            .sortedBy { it.second }
        val nejnovejsi = exporty.lastOrNull()?.first
        for ((soubor, cas) in exporty) {
            if (soubor == nejnovejsi) continue
            if (ted.epochSeconds - cas > MAX_STARI_S) {
                try {
                    fs.delete(soubor, mustExist = false)
                } catch (_: IOException) {
                    // úklid je best-effort; zkusí se znovu při dalším startu nebo exportu
                }
            }
        }
    }

    private fun overAdresar(adresar: Path) {
        require(adresar.name == ADRESAR) { "Cílový adresář exportu musí končit '$ADRESAR'" }
    }

    private fun Sink.radek(text: String) {
        writeString(text)
        writeString("\n")
    }
}
