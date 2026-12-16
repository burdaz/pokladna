package cz.ok3nko.pokladna.core.export

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.crypto.Sha256
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.STARSI
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.dotazString
import cz.ok3nko.pokladna.core.db.exec
import cz.ok3nko.pokladna.core.db.pripravDb
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.model.StavCisla
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.model.UcelCisla
import kotlinx.coroutines.test.TestScope
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Úplný roční export (docs/35 kap. 3.6, 7.6, 12): založení a překážky úplnosti, determinismus (týž otisk po nových
 * tržbách, pokusech, vydáních a pozdějších auditech), zastaralost (obnova, smazání roku, nové číslo), potvrzení
 * a ověření uloženého souboru, `NekonzistentniExport`, `PrilisVelky`, `ChybaZapisu`, `JenOvereni`, nevěrohodné hodiny.
 */
class ExportDeterminismusTest {
    /** Rok 2026: dvě potvrzené tržby a jedno propadlé číslo – úplný; hodiny jádra jsou v lednu 2027. */
    private fun TestDb.uplnyRok() {
        pokladna()
        potvrd(trzbaV(cisloV(STARSI, T1), T1))
        cisloV(STARSI, T2, UcelCisla.QR, StavCisla.PROPADLO)
        potvrd(trzbaV(cisloV(STARSI, T3), T3))
    }

    private suspend fun TestScope.jadro(
        adresar: String,
        rezim: RezimDb = RezimDb.PLNY,
        priprava: TestDb.() -> Unit = { uplnyRok() },
    ): PokladnaCore {
        pripravDb(adresar, rezim = rezim) { t -> t.priprava() }
        return Otevirac(adresar).ok(rezim = rezim)
    }

    private fun PokladnaCore.fixtura() = TestDb(driver, EetEnvironment.PLAYGROUND)

    private fun hex(b: ByteArray) =
        Sha256.digest(b).joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }

    private suspend fun PokladnaCore.zaloz(rok: Int = STARSI) =
        assertIs<ExportVysledek.Ok<ExportInfo>>(export.zalozRocni(rok)).hodnota

    private suspend fun PokladnaCore.zapis(id: Long, cil: SbirkaCile = SbirkaCile()) =
        assertIs<ExportVysledek.Ok<ExportInfo>>(export.zapisRocni(id, cil)).hodnota to cil

    @Test
    fun zalozeniAZapisUplnehoRocnihoExportuSOtiskem() = sCore { adresar ->
        val c = jadro(adresar)
        val e = c.zaloz()
        assertEquals(STARSI, e.rok)
        assertEquals("pokladna_TEST_${STARSI}_e${e.id}_v1.csv", e.nazevSouboru)
        assertEquals(3, e.pocetCisel)
        assertEquals(2, e.pocetTrzeb)
        assertEquals(CAS_PRIPRAVY, e.vytvoreno)
        assertNull(e.otisk)
        assertNull(e.potvrzeno)
        assertNull(e.overeno)
        assertFalse(e.zastaraly)

        val (po, cil) = c.zapis(e.id)
        assertEquals(hex(cil.bajty), po.otisk)
        assertEquals(64, po.otisk!!.length)
        val tab = parsujCsv(cil.bajty)
        assertEquals(3, tab.typ("CISLO").size)
        val meta = tab.typ("EXPORT").single()["info"]!!
        val zacatek = "format=pokladna-export;verze=1;export=${e.id};prostredi=PLAYGROUND;rok=$STARSI;stav=uplny;"
        assertTrue(meta.startsWith(zacatek), meta)
        assertTrue(meta.contains("vytvoreno=${Csv.cas(CAS_PRIPRAVY)};trzba_max=2;"), meta)
        assertTrue(meta.endsWith(";neutralizace=apostrof"), meta) // bez odlozene_db: obsah je deterministický
        // roky() ukáže export s otiskem a roku bez překážek
        val rok = assertIs<ExportVysledek.Ok<List<RokEvidence>>>(c.export.roky()).hodnota.single()
        assertEquals(STARSI, rok.rok)
        assertEquals(3, rok.pocetCisel)
        assertEquals(2, rok.pocetTrzeb)
        assertEquals(0, rok.nepotvrzene)
        assertEquals(emptySet(), rok.prekazkyUplnosti)
        assertEquals(po.otisk, rok.exporty.single().otisk)
    }

    @Test
    fun tentyzOtiskPoNovychTrzbachPokusechVydanichAAuditech() = sCore { adresar ->
        val c = jadro(adresar) {
            uplnyRok()
            qrPoRestartu(STARSI, vyrizeno = true) // vyřízená QR po restartu patří do obsahu
            potvrd(maxId("trzba"))
        }
        val e = c.zaloz()
        val (prvni, cil1) = c.zapis(e.id)
        val t = c.fixtura()

        // po exportu: nové tržby a čísla příštího roku, pokus a vydání cizí tržby, audity všeho druhu
        val dalsi = t.trzbaV(t.cisloV(2027, CAS_PRIPRAVY), CAS_PRIPRAVY)
        t.pokus(dalsi)
        t.d.exec(
            "INSERT INTO vydana_uctenka (trzba_id, poradi, kanal, cas, popis_sortimentu) " +
                "VALUES ($dalsi, 1, 'DISPLEJ', $CAS_PRIPRAVY, 'Popis')",
        )
        t.audit(TypUdalosti.MIGRACE, "x")
        t.audit(TypUdalosti.ZMENA_POKLADNY, "prvni;z=->0", T2) // čas patří do roku exportu, ale id > udalost_max
        t.audit(TypUdalosti.NEVEROHODNY_CAS, "potvrzeno;duvod=OVERIT_DATUM;ted=1", T3)
        t.qrPoRestartu(2027, vyrizeno = true) // vazba QR po exportu (jiný rok) obsah nemění

        val (druhy, cil2) = c.zapis(e.id)
        assertContentEquals(cil1.bajty, cil2.bajty)
        assertEquals(prvni.otisk, druhy.otisk)
        assertFalse(druhy.zastaraly)
    }

    @Test
    fun odlozeneDbSeDoUplnehoExportuNedava() = sCore { adresar ->
        val c = jadro(adresar)
        val e = c.zaloz()
        val (_, cil) = c.zapis(e.id)
        assertFalse(cil.text.contains("odlozene_db"))
        // průběžný a neúplný ho mají (varování pro UI)
        val s = SbirkaCile()
        c.export.zapisRocniNeuplny(STARSI, s)
        assertTrue(s.text.contains("odlozene_db=0"))
    }

    private suspend fun PokladnaCore.zastaralost(druh: String) {
        val e = zaloz()
        val (po, cil) = zapis(e.id)
        assertFalse(po.zastaraly)
        val t = fixtura()
        when (druh) {
            "OBNOVA" -> t.audit(TypUdalosti.OBNOVA_ZALOHY, "x")
            "MAZANI" -> t.audit(TypUdalosti.ROCNI_MAZANI, "hotovo;rok=2025;trzeb=1;cisel=1")
            else -> t.cisloV(STARSI, T3 + 1)
        }
        val rok = assertIs<ExportVysledek.Ok<List<RokEvidence>>>(export.roky()).hodnota.single()
        assertTrue(rok.exporty.single().zastaraly, druh)
        assertEquals(ExportVysledek.Zastaraly, export.zapisRocni(e.id, SbirkaCile()))
        assertEquals(ExportVysledek.Zastaraly, export.potvrd(e.id))
        assertEquals(ExportVysledek.Zastaraly, export.overUlozeny(e.id, cil.bajty))
    }

    @Test
    fun zastaraloPoObnoveZalohy() = sCore { adresar -> jadro(adresar).zastaralost("OBNOVA") }

    @Test
    fun zastaraloPoDokonceniMazaniRoku() = sCore { adresar -> jadro(adresar).zastaralost("MAZANI") }

    @Test
    fun zastaraloPoNovemCisleRoku() = sCore { adresar -> jadro(adresar).zastaralost("CISLO") }

    @Test
    fun obnovaPredExportemExportNezastaral() = sCore { adresar ->
        val c = jadro(adresar) {
            uplnyRok()
            audit(TypUdalosti.OBNOVA_ZALOHY, "x")
        }
        val e = c.zaloz()
        assertFalse(e.zastaraly)
        assertFalse(c.zapis(e.id).first.zastaraly)
    }

    @Test
    fun potvrzeniAOvereniUlozenehoSouboru() = sCore { adresar ->
        val c = jadro(adresar)
        val e = c.zaloz()
        // před prvním zápisem export nemá otisk: nelze potvrdit ani ověřit
        assertEquals(ExportVysledek.NekonzistentniExport, c.export.potvrd(e.id))
        assertEquals(ExportVysledek.NekonzistentniExport, c.export.overUlozeny(e.id, ByteArray(3)))
        val (_, cil) = c.zapis(e.id)

        val chybny = cil.bajty.copyOf().also { it[it.size - 3] = (it[it.size - 3] + 1).toByte() }
        assertEquals(ExportVysledek.NekonzistentniExport, c.export.overUlozeny(e.id, chybny))
        val zkraceny = cil.bajty.copyOf(cil.bajty.size - 2)
        assertEquals(ExportVysledek.NekonzistentniExport, c.export.overUlozeny(e.id, zkraceny))
        assertNull(c.driver.dotazLong("SELECT overeno FROM export_dat WHERE id = ${e.id}"))

        val potvrzeny = assertIs<ExportVysledek.Ok<ExportInfo>>(c.export.potvrd(e.id)).hodnota
        assertEquals(CAS_PRIPRAVY, potvrzeny.potvrzeno)
        assertNull(potvrzeny.overeno)
        val overeny = assertIs<ExportVysledek.Ok<ExportInfo>>(c.export.overUlozeny(e.id, cil.bajty)).hodnota
        assertEquals(CAS_PRIPRAVY, overeny.overeno)
        assertEquals(CAS_PRIPRAVY, overeny.potvrzeno)
        // idempotence: opakované potvrzení a ověření nic nemění
        assertIs<ExportVysledek.Ok<ExportInfo>>(c.export.potvrd(e.id))
        assertIs<ExportVysledek.Ok<ExportInfo>>(c.export.overUlozeny(e.id, cil.bajty))
        assertEquals(ExportVysledek.Neexistuje, c.export.potvrd(999))
        assertEquals(ExportVysledek.Neexistuje, c.export.overUlozeny(999, cil.bajty))
        assertEquals(ExportVysledek.Neexistuje, c.export.zapisRocni(999, SbirkaCile()))
    }

    @Test
    fun odlisnyOtiskVDbJeNekonzistentniExportAUCilNicNezapise() = sCore { adresar ->
        val c = jadro(adresar)
        val e = c.zaloz()
        c.zapis(e.id)
        c.driver.exec("DROP TRIGGER export_dat_doplneni")
        c.driver.exec("UPDATE export_dat SET otisk_sha256 = '${"0".repeat(64)}' WHERE id = ${e.id}")
        val cil = SbirkaCile()
        assertEquals(ExportVysledek.NekonzistentniExport, c.export.zapisRocni(e.id, cil))
        assertEquals(0, cil.zapisu)
    }

    @Test
    fun chybaZapisuADruhyZapisPoOprave() = sCore { adresar ->
        val c = jadro(adresar)
        val e = c.zaloz()
        assertEquals(ExportVysledek.ChybaZapisu, c.export.zapisRocni(e.id, SbirkaCile(selze = true)))
        // otisk je uložený i po selhání cíle; opakovaný zápis musí dát týž
        val ulozeny = c.driver.dotazString("SELECT otisk_sha256 FROM export_dat WHERE id = ${e.id}")
        assertEquals(64, ulozeny!!.length)
        val (po, cil) = c.zapis(e.id)
        assertEquals(ulozeny, po.otisk)
        assertEquals(ulozeny, hex(cil.bajty))
    }

    @Test
    fun nadLimitPrilisVelkyAUCilNicNezapise() = sCore { adresar ->
        val c = jadro(adresar)
        val e = c.zaloz()
        (c.export as ExportDb).limitBajtu = 300
        val cil = SbirkaCile()
        // první zápis: soubor přesáhne limit dřív, než se uloží otisk
        assertEquals(ExportVysledek.PrilisVelky, c.export.zapisRocni(e.id, cil))
        assertNull(c.driver.dotazString("SELECT otisk_sha256 FROM export_dat WHERE id = ${e.id}"))
        assertEquals(ExportVysledek.PrilisVelky, c.export.zapisRocniNeuplny(STARSI, cil))
        assertEquals(ExportVysledek.PrilisVelky, c.export.zapisObdobi(0, Long.MAX_VALUE, cil))
        assertEquals(0, cil.zapisu)
        // ověření uloženého souboru: větší než limit je PrilisVelky až po kontrole otisku
        (c.export as ExportDb).limitBajtu = ExportGenerator.LIMIT_BAJTU
        c.zapis(e.id)
        (c.export as ExportDb).limitBajtu = 300
        assertEquals(ExportVysledek.PrilisVelky, c.export.overUlozeny(e.id, ByteArray(301)))
    }

    @Test
    fun prekazkyUplnostiRoku() = sCore { adresar ->
        val c = jadro(adresar) {
            pokladna()
            potvrd(trzbaV(cisloV(STARSI, T1), T1))
            trzbaV(cisloV(STARSI, T2), T2) // nepotvrzená
            qrPoRestartu(STARSI, vyrizeno = false) // nevyřízená QR po restartu (číslo propadne)
            rezervace(rok = STARSI) // otevřená rezervace (nejvýš jedna naráz)
        }
        val r = assertIs<ExportVysledek.Ok<List<RokEvidence>>>(c.export.roky()).hodnota.single()
        assertEquals(
            setOf(
                PrekazkaUplnosti.NEPOTVRZENE_TRZBY,
                PrekazkaUplnosti.OTEVRENA_REZERVACE,
                PrekazkaUplnosti.NEVYRIZENA_QR,
            ),
            r.prekazkyUplnosti,
        )
        assertEquals(1, r.nepotvrzene)
        val v = assertIs<ExportVysledek.NeniUplny>(c.export.zalozRocni(STARSI))
        assertEquals(r.prekazkyUplnosti, v.prekazky)
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM export_dat"))
    }

    @Test
    fun aktualniRokNeniUplnyAMimoRozsahJeNeplatne() = sCore { adresar ->
        val c = jadro(adresar) {
            pokladna()
            potvrd(trzbaV(cisloV(2027, CAS_PRIPRAVY), CAS_PRIPRAVY))
        }
        assertEquals(
            ExportVysledek.NeniUplny(setOf(PrekazkaUplnosti.ROK_NEUKONCEN)),
            c.export.zalozRocni(2027),
        )
        assertEquals(ExportVysledek.NeplatneObdobi, c.export.zalozRocni(2025))
        assertEquals(ExportVysledek.NeplatneObdobi, c.export.zalozRocni(2100))
    }

    @Test
    fun nevyrizenaQrPoRestartuBlokujeAVyrizenaNe() = sCore { adresar ->
        val blokuje = jadro(adresar) {
            pokladna()
            qrPoRestartu(STARSI, vyrizeno = false)
        }
        assertEquals(
            ExportVysledek.NeniUplny(setOf(PrekazkaUplnosti.NEVYRIZENA_QR)),
            blokuje.export.zalozRocni(STARSI),
        )
    }

    @Test
    fun vyrizenaQrPoRestartuNeblokuje() = sCore { adresar ->
        val c = jadro(adresar) {
            pokladna()
            qrPoRestartu(STARSI, vyrizeno = true)
            potvrd(maxId("trzba"))
        }
        val e = c.zaloz()
        val tab = parsujCsv(c.zapis(e.id).second.bajty)
        assertEquals(2, tab.typ("CISLO").size)
        assertTrue(tab.typ("CISLO").any { it["zaevidovano_jako"] != null })
    }

    @Test
    fun rokBezCiselApiNezaloziAleZaznamPrimoOExportovatJde() = sCore { adresar ->
        val c = jadro(adresar) { pokladna() }
        assertEquals(ExportVysledek.Neexistuje, c.export.zalozRocni(STARSI))
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM export_dat"))
        // trigger záznam pro rok bez čísel připouští (obnova smazaného roku); export pak nese jen metadata
        c.driver.exec(
            "INSERT INTO export_dat (rok, verze_formatu, trzba_max, udalost_max, pocet_trzeb, pocet_cisel, " +
                "vytvoreno) VALUES ($STARSI, 1, 0, 0, 0, 0, $CAS_PRIPRAVY)",
        )
        val id = c.driver.dotazLong("SELECT id FROM export_dat")!!
        val tab = parsujCsv(c.zapis(id).second.bajty)
        assertEquals(listOf("EXPORT"), tab.radky.map { it["typ_radku"] })
    }

    @Test
    fun neverohodneHodinyExportNezalozi() = sCore { adresar ->
        pripravDb(adresar) { t -> t.uplnyRok() }
        val o = Otevirac(adresar)
        o.hodiny.cas = 1_700_000_000L // před posledním záznamem DB
        val c = o.ok()
        assertEquals(ExportVysledek.NeverohodnyCas, c.export.zalozRocni(STARSI))
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM export_dat"))
    }

    @Test
    fun jenOvereniNicNezaznamenaAniNeexportuje() = sCore { adresar ->
        val c = jadro(adresar, rezim = RezimDb.JEN_OVERENI) { pokladna() } // v JEN_OVERENI nevzniká řada ani číslo
        val s = SbirkaCile()
        assertEquals(ExportVysledek.JenOvereni, c.export.zalozRocni(STARSI))
        assertEquals(ExportVysledek.JenOvereni, c.export.zapisRocni(1, s))
        assertEquals(ExportVysledek.JenOvereni, c.export.potvrd(1))
        assertEquals(ExportVysledek.JenOvereni, c.export.overUlozeny(1, ByteArray(1)))
        assertEquals(ExportVysledek.JenOvereni, c.export.zapisRocniNeuplny(STARSI, s))
        assertEquals(ExportVysledek.JenOvereni, c.export.zapisObdobi(0, 10, s))
        assertEquals(0, s.zapisu)
    }

    @Test
    fun nekonzistentniRadaPriZapisuUplnehoExportu() = sCore { adresar ->
        val c = jadro(adresar) {
            pokladna()
            potvrd(trzbaV(cisloV(STARSI, T1), T1))
        }
        val e = c.zaloz()
        c.driver.exec("DROP TRIGGER cislo_z_rady")
        c.driver.exec("DROP TRIGGER rada_po_jedne")
        // číslo č. 3 bez č. 2 po vytvoření exportu; počet čísel v záznamu se upraví, aby export nebyl zastaralý
        c.driver.exec("DROP TRIGGER export_dat_nemenny")
        c.driver.exec("UPDATE ciselna_rada SET posledni = 3 WHERE rok = $STARSI")
        c.driver.exec(
            "INSERT INTO cislo_dokladu (porad_cis, rok, zarizeni, poradi, ucel, stav, pridelen, uzavren) " +
                "VALUES ('2600000003', $STARSI, 0, 3, 'HOTOVE', 'POUZITO', $T2, $T2)",
        )
        c.driver.exec("UPDATE export_dat SET pocet_cisel = 2 WHERE id = ${e.id}")
        assertEquals(ExportVysledek.NekonzistentniRada(STARSI, 0), c.export.zapisRocni(e.id, SbirkaCile()))
        assertNull(c.driver.dotazString("SELECT otisk_sha256 FROM export_dat WHERE id = ${e.id}"))
    }

    @Test
    fun exportMaVzdyVerziFormatu1VZaznamu() = sCore { adresar ->
        val c = jadro(adresar)
        val e = c.zaloz()
        assertEquals(1L, c.driver.dotazLong("SELECT verze_formatu FROM export_dat WHERE id = ${e.id}"))
        assertEquals(2L, c.driver.dotazLong("SELECT trzba_max FROM export_dat WHERE id = ${e.id}"))
        assertEquals(
            c.driver.dotazLong("SELECT max(id) FROM udalost") ?: 0L,
            c.driver.dotazLong("SELECT udalost_max FROM export_dat WHERE id = ${e.id}"),
        )
    }
}
