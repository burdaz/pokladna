package cz.ok3nko.pokladna.core.export

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.STARSI
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.dotazString
import cz.ok3nko.pokladna.core.db.exec
import cz.ok3nko.pokladna.core.db.pripravDb
import cz.ok3nko.pokladna.core.db.sCore
import kotlinx.coroutines.test.TestScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

/**
 * Export, který zastaral po první kontrole (mezi čtením a zápisem), se nesmí potvrdit ani ověřit: kontrola
 * zastaralosti je ve stejné zápisové transakci jako zápis `potvrzeno` / `overeno` (podklad mazání roku).
 */
class ExportZastaraniVTransakciTest {
    private suspend fun TestScope.jadro(adresar: String): PokladnaCore {
        pripravDb(adresar) { t ->
            t.pokladna()
            val a = t.trzbaV(t.cisloV(STARSI, T1), T1)
            t.polozka(a)
            t.potvrd(a)
            t.potvrd(t.trzbaV(t.cisloV(STARSI, T3), T3))
        }
        return Otevirac(adresar).ok()
    }

    /** Obejití jako v `ExportDeterminismusDoplnekTest`: tržba roku smazána a vložena znovu (id nad `trzba_max`). */
    private fun PokladnaCore.zastarej() {
        val porad = driver.dotazString("SELECT porad_cis FROM trzba WHERE id = 2")!!
        driver.exec("DROP TRIGGER trzba_nemazat")
        driver.exec("DELETE FROM trzba WHERE id = 2")
        val t = TestDb(driver, EetEnvironment.PLAYGROUND)
        t.potvrd(t.trzbaV(porad, T3))
    }

    private suspend fun PokladnaCore.pripravExport(): Pair<Long, ByteArray> {
        val info = assertIs<ExportVysledek.Ok<ExportInfo>>(export.zalozRocni(STARSI)).hodnota
        val cil = SbirkaCile()
        assertIs<ExportVysledek.Ok<ExportInfo>>(export.zapisRocni(info.id, cil))
        return info.id to cil.bajty
    }

    @Test
    fun overUlozenyZastaraleBehemOvereniNezapiseOvereno() = sCore { adresar ->
        val c = jadro(adresar)
        val (id, bajty) = c.pripravExport()
        (c.export as ExportDb).predZapisem = { c.zastarej() }
        assertEquals(ExportVysledek.Zastaraly, c.export.overUlozeny(id, bajty))
        assertNull(c.driver.dotazLong("SELECT overeno FROM export_dat WHERE id = $id"))
    }

    @Test
    fun potvrdZastaraleBehemPotvrzeniNezapisePotvrzeno() = sCore { adresar ->
        val c = jadro(adresar)
        val (id, _) = c.pripravExport()
        (c.export as ExportDb).predZapisem = { c.zastarej() }
        assertEquals(ExportVysledek.Zastaraly, c.export.potvrd(id))
        assertNull(c.driver.dotazLong("SELECT potvrzeno FROM export_dat WHERE id = $id"))
    }

    @Test
    fun nezastaralyExportSeOveriANeniOznacenZastaraly() = sCore { adresar ->
        val c = jadro(adresar)
        val (id, bajty) = c.pripravExport()
        val ok = assertIs<ExportVysledek.Ok<ExportInfo>>(c.export.overUlozeny(id, bajty)).hodnota
        assertEquals(false, ok.zastaraly)
        assertIs<ExportVysledek.Ok<ExportInfo>>(c.export.potvrd(id))
    }
}
