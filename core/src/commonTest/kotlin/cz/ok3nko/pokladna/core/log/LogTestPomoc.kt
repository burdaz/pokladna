package cz.ok3nko.pokladna.core.log

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import kotlinx.io.readString
import kotlinx.io.writeString
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.uuid.Uuid

/** 2026-12-12T09:15:30.123Z */
internal const val CAS_MS = 1_797_066_930_123L

internal class TestHodiny(var ms: Long = CAS_MS) : Clock {
    override fun now(): Instant = Instant.fromEpochMilliseconds(ms)
}

internal fun novyAdresar(): Path {
    val p = Path(SystemTemporaryDirectory, "core-log-" + Uuid.random())
    SystemFileSystem.createDirectories(p)
    return p
}

internal fun smazStrom(p: Path) {
    val meta = SystemFileSystem.metadataOrNull(p) ?: return
    if (meta.isDirectory) SystemFileSystem.list(p).forEach { smazStrom(it) }
    SystemFileSystem.delete(p, mustExist = false)
}

internal fun vAdresari(blok: (Path) -> Unit) {
    val p = novyAdresar()
    try {
        blok(p)
    } finally {
        smazStrom(p)
    }
}

internal suspend fun vAdresariS(blok: suspend (Path) -> Unit) {
    val p = novyAdresar()
    try {
        blok(p)
    } finally {
        smazStrom(p)
    }
}

internal fun zapis(p: Path, text: String) {
    SystemFileSystem.sink(p).buffered().use { it.writeString(text) }
}

internal fun cti(p: Path): String = SystemFileSystem.source(p).buffered().use { it.readString() }

/** Soubor může mezi kontrolou a čtením zmizet (rotace na vlákně writeru) → prázdný text, ne pád testu. */
internal fun ctiNeboPrazdne(p: Path): String = try {
    if (SystemFileSystem.exists(p)) cti(p) else ""
} catch (@Suppress("SwallowedException") _: kotlinx.io.IOException) {
    ""
}

internal fun nazvy(adresar: Path): Set<String> = SystemFileSystem.list(adresar).map { it.name }.toSet()

/** Čeká v reálném čase (zápis logu je asynchronní na vlastním vlákně). */
internal suspend fun cekej(timeout: Duration = 10.seconds, podminka: () -> Boolean) {
    withContext(Dispatchers.Default) {
        withTimeout(timeout) {
            while (!podminka()) delay(10)
        }
    }
}
