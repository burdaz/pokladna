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
    private const val MAX_CIFER_PORADI = 6

    /** Soubory logu od nejstaršího (`pokladna-4.log`) po nejnovější (`pokladna.log`), i neexistující. */
    fun souboryLogu(n: NastaveniLogu): List<Path> = buildList {
        for (i in n.pocetSouboru - 1 downTo 1) add(Path(n.adresar, "${Logovani.NAZEV}-$i.log"))
        add(Path(n.adresar, "${Logovani.NAZEV}.log"))
    }

    /** Rozpracovaný export; na [PRIPONA] se přejmenuje až po úplném zápisu (atomicMove). */
    const val PRIPONA_TMP = ".tmp"

    fun nazevSouboru(ted: Instant): String = PREDPONA + UtcCas.kompaktniMs(ted.toEpochMilliseconds()) + PRIPONA

    /** Čas exportu z názvu souboru (epoch s), i s pořadím `…Z-2.txt`; `null` pro cizí soubory. */
    fun casZNazvu(nazev: String, pripona: String = PRIPONA): Long? {
        if (!nazev.startsWith(PREDPONA) || !nazev.endsWith(pripona)) return null
        val stred = nazev.substring(PREDPONA.length, nazev.length - pripona.length)
        val pomlcka = stred.indexOf('-')
        val casovaCast = if (pomlcka >= 0) stred.substring(0, pomlcka) else stred
        val poradiOk = pomlcka < 0 || jePoradi(stred.substring(pomlcka + 1))
        return if (poradiOk) UtcCas.zKompaktniho(casovaCast) else null
    }

    private fun jePoradi(poradi: String) =
        poradi.isNotEmpty() && poradi.length <= MAX_CIFER_PORADI && poradi.all { it in '0'..'9' }

    fun zapis(
        cilovyAdresar: Path,
        hlavicka: HlavickaExportu,
        prostredi: String?,
        zahozeno: Long,
        soubory: List<Path>,
        ted: Instant,
        fs: FileSystem = SystemFileSystem,
        problemy: List<String> = emptyList(),
    ): Path {
        overAdresar(cilovyAdresar)
        fs.createDirectories(cilovyAdresar)
        // stejná milisekunda (souběžné nebo rychle opakované exporty) → pořadí -2, -3 …
        val zaklad = nazevSouboru(ted).removeSuffix(PRIPONA)
        var cil = Path(cilovyAdresar, zaklad + PRIPONA)
        var poradi = 2
        while (fs.exists(cil)) cil = Path(cilovyAdresar, "$zaklad-${poradi++}$PRIPONA")
        val docasny = Path(cilovyAdresar, cil.name.removeSuffix(PRIPONA) + PRIPONA_TMP)
        try {
            zapisObsah(fs, docasny, hlavicka, prostredi, zahozeno, soubory, ted, problemy)
            fs.atomicMove(docasny, cil)
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // záměrně obecně: při jakékoli chybě se smaže rozepsaný soubor a výjimka se znovu vyhodí
            try {
                fs.delete(docasny, mustExist = false)
            } catch (@Suppress("SwallowedException") _: IOException) {
                // zbytek smaže úklid po 24 h
            }
            throw e
        }
        return cil
    }

    private fun zapisObsah(
        fs: FileSystem,
        cil: Path,
        hlavicka: HlavickaExportu,
        prostredi: String?,
        zahozeno: Long,
        soubory: List<Path>,
        ted: Instant,
        problemy: List<String>,
    ) {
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
                "problémy logování: ${if (problemy.isEmpty()) "žádné" else problemy.joinToString("; ")}",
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
        val soubory = fs.list(cilovyAdresar).filter { fs.metadataOrNull(it)?.isRegularFile == true }
        val exporty = soubory
            .mapNotNull { p -> casZNazvu(p.name)?.let { p to it } }
            .sortedBy { it.second }
        val nejnovejsi = exporty.lastOrNull()?.first
        // rozpracované exporty (pád uprostřed zápisu) – jen staré, ať se nesmaže právě zapisovaný
        val docasne = soubory.mapNotNull { p -> casZNazvu(p.name, PRIPONA_TMP)?.let { p to it } }
        for ((soubor, cas) in exporty + docasne) {
            if (soubor == nejnovejsi) continue
            if (ted.epochSeconds - cas > MAX_STARI_S) {
                try {
                    fs.delete(soubor, mustExist = false)
                } catch (@Suppress("SwallowedException") _: IOException) {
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
