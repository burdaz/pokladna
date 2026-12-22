package cz.ok3nko.pokladna.core.mazani

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.pragma
import cz.ok3nko.pokladna.core.db.prodejni
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.export.ExportInfo
import cz.ok3nko.pokladna.core.export.ExportVysledek
import cz.ok3nko.pokladna.core.export.SbirkaCile
import cz.ok3nko.pokladna.core.platform.FakeHodiny
import kotlin.test.assertEquals
import kotlin.test.assertIs

// Pomůcky testů služby RocniMazani (docs/48 kap. 8, 15).

/** „Teď“ testů mazání: konec ledna 2027. */
internal val CAS_MAZANI = zacatekRoku(2027) + 30 * DEN

/** Otevřená pokladna s daty [napln] (výchozí [dvaRoky]) a hodinami [cas]. */
internal suspend fun pokladnaSDaty(
    adresar: String,
    cas: Long = CAS_MAZANI,
    prostredi: EetEnvironment = EetEnvironment.PLAYGROUND,
    napln: (TestDb) -> Unit = { it.dvaRoky() },
): Pair<Otevirac, PokladnaCore> {
    val o = Otevirac(adresar, FakeHodiny(cas))
    return o to o.prodejni(prostredi, priprava = napln)
}

/** Export roku zapsaný „do souboru“ a jeho zpětně přečtené bajty. */
internal suspend fun PokladnaCore.ulozExport(rok: Int): Pair<Long, ByteArray> {
    val id = assertIs<ExportVysledek.Ok<ExportInfo>>(export.zalozRocni(rok)).hodnota.id
    val cil = SbirkaCile()
    assertIs<ExportVysledek.Ok<ExportInfo>>(export.zapisRocni(id, cil))
    return id to cil.bajty
}

internal fun <T> MazaniVysledek<T>.ok(): T = assertIs<MazaniVysledek.Ok<T>>(this, "$this").hodnota

internal suspend fun PokladnaCore.navrhOk(rok: Int): NavrhMazani {
    val (id, bajty) = ulozExport(rok)
    return mazani.navrh(id, bajty).ok()
}

internal suspend fun PokladnaCore.smazRok(rok: Int): SmazanyRok = mazani.smaz(navrhOk(rok), "$rok").ok()

internal suspend fun PokladnaCore.prekazky(rok: Int): Set<PrekazkaMazani> = mazani.prehled(rok).ok().prekazky

/** Všechny řádky všech tabulek s `rowid` a hodnotami přes `quote()` (`tabulka → řádky`). */
internal fun PokladnaCore.obsah(): Map<String, List<String>> =
    driver.radky("SELECT name FROM sqlite_master WHERE type = 'table' AND name <> 'android_metadata'", 1)
        .associateWith { t ->
            val sloupce = driver.pragma("PRAGMA table_info($t)", 2).map { it.split("|")[1] }
            val sql = sloupce.joinToString(", ") { "quote($it)" }
            driver.radky("SELECT rowid, $sql FROM $t ORDER BY rowid", sloupce.size + 1)
        }

internal fun PokladnaCore.overIntegritu() {
    assertEquals(listOf("ok"), driver.pragma("PRAGMA integrity_check", 1))
    assertEquals(emptyList(), driver.pragma("PRAGMA foreign_key_check", 4))
}
