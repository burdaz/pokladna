package cz.ok3nko.pokladna.core.export

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.STARSI
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.dataXml
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.dotazString
import cz.ok3nko.pokladna.core.db.exec
import cz.ok3nko.pokladna.core.db.lit
import cz.ok3nko.pokladna.core.db.pripravDb
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.model.DuvodPropadnuti
import cz.ok3nko.pokladna.core.model.StavCisla
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.model.UcelCisla
import kotlinx.coroutines.test.TestScope
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Doplněk determinismu a otisku úplného ročního exportu (docs/35 kap. 7.6, 12): stránkování nemění obsah, nové
 * audity k exportovaným číslům a tržbám (id > `udalost_max`) obsah nemění, změna obsahu = `NekonzistentniExport`
 * (fail-closed), zastaralost (c) přes `maxIdRoku > trzba_max`, nový export po zastarání, `trzba_max` globální,
 * `overUlozeny` s upravenými bajty, opakovaný zápis po znovuotevření DB, hranice roku při založení a neúplné
 * exporty bez záznamu.
 */
class ExportDeterminismusDoplnekTest {
    private suspend fun TestScope.jadro(adresar: String, priprava: TestDb.() -> Unit): PokladnaCore {
        pripravDb(adresar) { t -> t.priprava() }
        return Otevirac(adresar).ok()
    }

    /** Rok 2026: dvě potvrzené tržby (první s položkou), propadlá QR (NEDOKONCENO, bez restartu). */
    private fun TestDb.rokSPolozkou(): Pair<Long, String> {
        pokladna()
        val a = trzbaV(cisloV(STARSI, T1), T1)
        polozka(a)
        potvrd(a)
        val q = cisloV(STARSI, T2, UcelCisla.QR, StavCisla.REZERVOVANO)
        db.ciselnaRadaQueries.propadnout(T2 + 1, DuvodPropadnuti.NEDOKONCENO, q)
        potvrd(trzbaV(cisloV(STARSI, T3), T3))
        return a to q
    }

    private fun PokladnaCore.fixtura() = TestDb(driver, EetEnvironment.PLAYGROUND)

    private suspend fun PokladnaCore.zaloz(rok: Int = STARSI) =
        assertIs<ExportVysledek.Ok<ExportInfo>>(export.zalozRocni(rok)).hodnota

    private suspend fun PokladnaCore.zapis(id: Long): Pair<ExportInfo, ByteArray> {
        val cil = SbirkaCile()
        val info = assertIs<ExportVysledek.Ok<ExportInfo>>(export.zapisRocni(id, cil)).hodnota
        return info to cil.bajty
    }

    private fun PokladnaCore.otisk(id: Long) = driver.dotazString("SELECT otisk_sha256 FROM export_dat WHERE id = $id")

    @Test
    fun strankovaniNemeniObsah() = sCore { adresar ->
        pripravDb(adresar) { t ->
            t.goldenRok()
            t.audit(TypUdalosti.NEVEROHODNY_CAS, "potvrzeno;duvod=OVERIT_DATUM;ted=1", T3)
            t.audit(TypUdalosti.ZMENA_POKLADNY, "konce;rady=2600000003", T3 + 1)
            t.audit(TypUdalosti.NEVEROHODNY_CAS, "potvrzeno;duvod=OVERIT_DATUM;ted=1", ExportDb.zacatekRoku(2027) - 1)
        }
        val c = Otevirac(adresar).ok()
        val d = c.driver
        val trzbaMax = d.dotazLong("SELECT max(id) FROM trzba")!!
        val udalostMax = d.dotazLong("SELECT max(id) FROM udalost")!!
        val ridMax = d.dotazLong("SELECT max(rowid) FROM cislo_dokladu")!!
        val rocni = RozsahExportu(
            STARSI, STARSI, Long.MIN_VALUE, Long.MAX_VALUE, trzbaMax, udalostMax, ridMax,
            ExportDb.zacatekRoku(STARSI), ExportDb.zacatekRoku(STARSI + 1), prisneRada = true, metadata = "test",
        )
        val prubezny = RozsahExportu(
            2026, 2099, T1, CAS_PRIPRAVY + 1, trzbaMax, udalostMax, ridMax, T1, CAS_PRIPRAVY + 1,
            prisneRada = false, metadata = "test",
        )
        for (r in listOf(rocni, prubezny)) {
            suspend fun generuj(strana: Int) = assertIs<ExportVysledek.Ok<Vygenerovano>>(
                ExportGenerator(c.export as ExportDb, r, strana = strana).generuj(),
            ).hodnota
            val vzor = generuj(ExportGenerator.STRANA)
            assertTrue(parsujCsv(vzor.bajty).radky.size > 8, "fixtura musí mít víc řádků než stránek")
            for (strana in listOf(1, 2, 3)) {
                val g = generuj(strana)
                assertContentEquals(vzor.bajty, g.bajty, "strana $strana")
                assertEquals(vzor.pocetCisel, g.pocetCisel)
                assertEquals(vzor.pocetTrzeb, g.pocetTrzeb)
            }
        }
    }

    @Test
    fun noveAudityKExportovanymCislumATrzbamObsahNemeni() = sCore { adresar ->
        lateinit var par: Pair<Long, String>
        val c = jadro(adresar) { par = rokSPolozkou() }
        val (a, q) = par
        val e = c.zaloz()
        val (prvni, bajty) = c.zapis(e.id)
        val t = c.fixtura()
        // audity, které by bez meze udalost_max změnily řádky exportovaných čísel a tržeb nebo přidaly události roku
        t.audit(TypUdalosti.PRVNI_POKUS_BLOKOVAN, "trzba=$a;blokace=SYSTEMOVA")
        t.audit(TypUdalosti.CISLO_PROPADLO, "porad=$q;duvod=NEDOKONCENO;restart=1")
        t.audit(TypUdalosti.RESTART_RADY, "situace=${"f".repeat(16)};duvod=TEST")
        t.audit(TypUdalosti.NEVEROHODNY_CAS, "potvrzeno;duvod=OVERIT_DATUM;ted=1", T1 + 5)
        t.audit(TypUdalosti.ZMENA_POKLADNY, "konce;rady=2600000001", T2 + 5)
        t.audit(TypUdalosti.ROZHODNUTI_ZARIZENI, "situace=${"g".repeat(16)};duvod=NOVA_DB;z=0->5", T2 + 6)
        val (druhy, bajty2) = c.zapis(e.id)
        assertContentEquals(bajty, bajty2)
        assertEquals(prvni.otisk, druhy.otisk)
        assertFalse(druhy.zastaraly)
        val tab = parsujCsv(bajty2)
        assertEquals(listOf("CISLO"), tab.radky.drop(1).map { it["typ_radku"] }.distinct())
        assertEquals(listOf("0"), tab.typ("CISLO").map { it["prvni_pokus_blokovan"] }.distinct())
        assertEquals(listOf("0"), tab.typ("CISLO").map { it["qr_po_restartu"] }.distinct())
        // neúplný export (aktuální snímek) nové audity naopak ukáže
        val s = SbirkaCile()
        assertIs<ExportVysledek.Ok<Unit>>(c.export.zapisRocniNeuplny(STARSI, s))
        val aktualni = parsujCsv(s.bajty)
        assertEquals("1", aktualni.typ("CISLO").first { it["porad_cis"] == q }["qr_po_restartu"])
        assertEquals("1", aktualni.typ("CISLO").first()["prvni_pokus_blokovan"])
        assertEquals(
            setOf("CISLO", "POTVRZENI_CASU", "KONCE_RAD", "PRECHOD_Z"),
            aktualni.radky.drop(1).map { it["typ_radku"] }.toSet(),
        )
    }

    @Test
    fun zmenaObsahuPoExportuJeNekonzistentniExportAUCilNicNezapise() = sCore { adresar ->
        val c = jadro(adresar) { rokSPolozkou() }
        val e = c.zaloz()
        val (prvni, bajty) = c.zapis(e.id)
        // obejití neměnnosti položek (vadná obnova, ruční zásah): obsah už neodpovídá otisku
        c.driver.exec("DROP TRIGGER polozka_nemenna")
        c.driver.exec("UPDATE polozka SET nazev = 'Jiná' WHERE id = (SELECT min(id) FROM polozka)")
        val cil = SbirkaCile()
        assertEquals(ExportVysledek.NekonzistentniExport, c.export.zapisRocni(e.id, cil))
        assertEquals(0, cil.zapisu)
        assertEquals(prvni.otisk, c.otisk(e.id)) // uložený otisk se nepřepíše
        // dříve uložený soubor se dál ověří (otisk souboru), export není zastaralý
        val o = assertIs<ExportVysledek.Ok<ExportInfo>>(c.export.overUlozeny(e.id, bajty)).hodnota
        assertFalse(o.zastaraly)
    }

    @Test
    fun noveVarovaniKUkoncenemuPokusuZmeniObsahAZapisSelzeFailClosed() = sCore { adresar ->
        lateinit var par: Pair<Long, String>
        val c = jadro(adresar) { par = rokSPolozkou() }
        val e = c.zaloz()
        c.zapis(e.id)
        // schéma nebrání vložení varování k ukončenému pokusu potvrzené tržby (aplikace ho píše jen s pokusem)
        val prijato = c.driver.dotazLong(
            "SELECT id FROM pokus_odeslani WHERE trzba_id = ${par.first} AND stav = 'PRIJATO'",
        )!!
        c.fixtura().varovani(prijato)
        val cil = SbirkaCile()
        assertEquals(ExportVysledek.NekonzistentniExport, c.export.zapisRocni(e.id, cil))
        assertEquals(0, cil.zapisu)
    }

    @Test
    fun zastaraloKdyzMaxIdTrzbyRokuPrekrociTrzbaMaxPriStejnychPoctech() = sCore { adresar ->
        val c = jadro(adresar) { rokSPolozkou() }
        val e = c.zaloz()
        val (_, bajty) = c.zapis(e.id)
        val porad = c.driver.dotazString("SELECT porad_cis FROM trzba WHERE id = 2")!!
        // obejití: tržba roku smazána a znovu vložena k témuž číslu – počty sedí, id je nad trzba_max
        c.driver.exec("DROP TRIGGER trzba_nemazat")
        c.driver.exec("DELETE FROM trzba WHERE id = 2")
        val t = c.fixtura()
        val nova = t.trzbaV(porad, T3)
        t.potvrd(nova)
        assertTrue(nova > 2)
        assertEquals(2L, c.driver.dotazLong("SELECT pocet_trzeb FROM export_dat WHERE id = ${e.id}"))
        val rok = assertIs<ExportVysledek.Ok<List<RokEvidence>>>(c.export.roky()).hodnota.single()
        assertEquals(2, rok.pocetTrzeb)
        assertTrue(rok.exporty.single().zastaraly)
        assertEquals(ExportVysledek.Zastaraly, c.export.zapisRocni(e.id, SbirkaCile()))
        assertEquals(ExportVysledek.Zastaraly, c.export.potvrd(e.id))
        assertEquals(ExportVysledek.Zastaraly, c.export.overUlozeny(e.id, bajty))
    }

    @Test
    fun poZastaraniJdeZalozitNovyExportStaryZustaneZastaraly() = sCore { adresar ->
        val c = jadro(adresar) { rokSPolozkou() }
        val stary = c.zaloz()
        val (s1, b1) = c.zapis(stary.id)
        c.fixtura().audit(TypUdalosti.OBNOVA_ZALOHY, "x")
        val novy = c.zaloz()
        assertNotEquals(stary.id, novy.id)
        assertFalse(novy.zastaraly)
        val (n1, b2) = c.zapis(novy.id)
        assertNotEquals(s1.otisk, n1.otisk) // metadata (export, udalost_max) se liší
        // obsah čísel je stejný, liší se jen metadata
        assertEquals(parsujCsv(b1).radky.drop(1), parsujCsv(b2).radky.drop(1))
        val exporty = assertIs<ExportVysledek.Ok<List<RokEvidence>>>(c.export.roky()).hodnota.single().exporty
        assertEquals(listOf(stary.id to true, novy.id to false), exporty.map { it.id to it.zastaraly })
        assertEquals(ExportVysledek.Zastaraly, c.export.potvrd(stary.id))
        assertIs<ExportVysledek.Ok<ExportInfo>>(c.export.potvrd(novy.id))
        assertIs<ExportVysledek.Ok<ExportInfo>>(c.export.overUlozeny(novy.id, b2))
        assertEquals(ExportVysledek.NekonzistentniExport, c.export.overUlozeny(novy.id, b1))
    }

    @Test
    fun trzbaMaxJeGlobalniMaximumITrzbyJinehoRokuSeNeexportuji() = sCore { adresar ->
        val c = jadro(adresar) {
            rokSPolozkou()
            trzbaV(cisloV(STARSI + 1, CAS_PRIPRAVY), CAS_PRIPRAVY) // tržba roku 2027 (čeká) už před exportem
        }
        val e = c.zaloz()
        assertEquals(3L, c.driver.dotazLong("SELECT trzba_max FROM export_dat WHERE id = ${e.id}"))
        assertEquals(2, e.pocetTrzeb)
        val (po, bajty) = c.zapis(e.id)
        assertFalse(po.zastaraly)
        val tab = parsujCsv(bajty)
        assertTrue(tab.typ("EXPORT").single()["info"]!!.contains(";trzba_max=3;"))
        assertEquals(3, tab.typ("CISLO").size)
        assertEquals(listOf("$STARSI"), tab.typ("CISLO").map { it["rok"] }.distinct())
    }

    @Test
    fun overUlozenyOdmitneUpraveneBajty() = sCore { adresar ->
        val c = jadro(adresar) { rokSPolozkou() }
        val e = c.zaloz()
        val (_, bajty) = c.zapis(e.id)
        val text = bajty.decodeToString()
        val varianty = mapOf(
            "bez BOM" to bajty.copyOfRange(3, bajty.size),
            "CRLF → LF" to text.replace("\r\n", "\n").encodeToByteArray(),
            "přidaný CRLF" to bajty + "\r\n".encodeToByteArray(),
            "přidaný bajt" to bajty + byteArrayOf(0),
            "chybí poslední bajt" to bajty.copyOf(bajty.size - 1),
            "prázdný" to ByteArray(0),
            "středník → čárka" to text.replace(";", ",").encodeToByteArray(),
        )
        for ((nazev, v) in varianty) {
            assertEquals(ExportVysledek.NekonzistentniExport, c.export.overUlozeny(e.id, v), nazev)
        }
        assertNull(c.driver.dotazLong("SELECT overeno FROM export_dat WHERE id = ${e.id}"))
        // dekódování a opětovné kódování UTF-8 bajty nemění (soubor je platné UTF-8)
        val prekodovany = text.encodeToByteArray()
        assertContentEquals(bajty, prekodovany)
        assertIs<ExportVysledek.Ok<ExportInfo>>(c.export.overUlozeny(e.id, prekodovany))
    }

    @Test
    fun opakovanyZapisPoPotvrzeniOvereniAZnovuotevreniDbDaTyzSoubor() = sCore { adresar ->
        val c = jadro(adresar) { rokSPolozkou() }
        val e = c.zaloz()
        val (prvni, bajty) = c.zapis(e.id)
        assertIs<ExportVysledek.Ok<ExportInfo>>(c.export.potvrd(e.id))
        assertIs<ExportVysledek.Ok<ExportInfo>>(c.export.overUlozeny(e.id, bajty))
        assertContentEquals(bajty, c.zapis(e.id).second) // potvrzení a ověření obsah nemění
        c.zavri()
        val c2 = Otevirac(adresar).ok()
        val (po, bajty2) = c2.zapis(e.id)
        assertContentEquals(bajty, bajty2)
        assertEquals(prvni.otisk, po.otisk)
        assertEquals(CAS_PRIPRAVY, po.potvrzeno)
        assertEquals(CAS_PRIPRAVY, po.overeno)
        assertFalse(po.zastaraly)
    }

    @Test
    fun zalozeniNaHraniciRokuVPraze() = sCore { adresar ->
        val rok = STARSI + 1
        pripravDb(adresar) { t ->
            t.pokladna()
            t.potvrd(t.trzbaV(t.cisloV(rok, CAS_PRIPRAVY), CAS_PRIPRAVY))
        }
        val o = Otevirac(adresar)
        val c = o.ok()
        val novyRok = ExportDb.zacatekRoku(rok + 1) // 1. 1. 2028 00:00 SEČ = 31. 12. 2027 23:00 UTC
        o.hodiny.cas = novyRok - 1
        assertEquals(ExportVysledek.NeniUplny(setOf(PrekazkaUplnosti.ROK_NEUKONCEN)), c.export.zalozRocni(rok))
        val r = assertIs<ExportVysledek.Ok<List<RokEvidence>>>(c.export.roky()).hodnota.single()
        assertEquals(setOf(PrekazkaUplnosti.ROK_NEUKONCEN), r.prekazkyUplnosti)
        o.hodiny.cas = novyRok
        val e = assertIs<ExportVysledek.Ok<ExportInfo>>(c.export.zalozRocni(rok)).hodnota
        assertEquals(novyRok, e.vytvoreno)
        val tab = parsujCsv(c.zapis(e.id).second)
        assertTrue(tab.typ("EXPORT").single()["info"]!!.contains(";vytvoreno=2028-01-01T00:00:00+01:00;"))
    }

    @Test
    fun neuplnyAPrubeznyExportNemajiZaznam() = sCore { adresar ->
        val c = jadro(adresar) {
            rokSPolozkou()
            trzbaV(cisloV(STARSI + 1, CAS_PRIPRAVY), CAS_PRIPRAVY) // rok 2027 má překážky úplnosti
        }
        for (rok in listOf(STARSI, STARSI + 1)) {
            assertIs<ExportVysledek.Ok<Unit>>(c.export.zapisRocniNeuplny(rok, SbirkaCile()))
        }
        assertIs<ExportVysledek.Ok<Unit>>(c.export.zapisObdobi(0, Long.MAX_VALUE, SbirkaCile()))
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM export_dat"))
        val roky = assertIs<ExportVysledek.Ok<List<RokEvidence>>>(c.export.roky()).hodnota
        assertEquals(listOf(STARSI, STARSI + 1), roky.map { it.rok })
        assertTrue(roky.all { it.exporty.isEmpty() })
    }

    @Test
    fun nekonzistentniDataVUplnemExportuBezOtisku() = sCore { adresar ->
        var id = 0L
        val c = jadro(adresar) {
            pokladna()
            val porad = cisloV(STARSI, T1)
            vloz(
                "trzba",
                trzbaRadek(porad) + ("dat_trzby" to "$T1") +
                    ("data_xml" to lit(dataXml(porad, 10_000, datTrzby = T1 + 1))),
            )
            id = maxId("trzba")
            potvrd(id)
        }
        val e = c.zaloz()
        val cil = SbirkaCile()
        assertEquals(ExportVysledek.NekonzistentniData(id), c.export.zapisRocni(e.id, cil))
        assertEquals(0, cil.zapisu)
        assertNull(c.otisk(e.id))
        assertEquals(ExportVysledek.NekonzistentniExport, c.export.potvrd(e.id)) // bez otisku nelze potvrdit
    }
}
