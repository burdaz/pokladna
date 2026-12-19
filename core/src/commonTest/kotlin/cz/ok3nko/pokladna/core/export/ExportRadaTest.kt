package cz.ok3nko.pokladna.core.export

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.STARSI
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.dataXml
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.dotazString
import cz.ok3nko.pokladna.core.db.lit
import cz.ok3nko.pokladna.core.db.poradCis
import cz.ok3nko.pokladna.core.db.pripravDb
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.model.DuvodPokusu
import cz.ok3nko.pokladna.core.model.StavCisla
import cz.ok3nko.pokladna.core.model.StavPokusu
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.model.UcelCisla
import kotlinx.coroutines.test.TestScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Obsah řádků exportu (docs/35 kap. 7.2, 7.3, 12): každé číslo jednou v pořadí `rowid`, události podle času a roku,
 * přechody Z, konce řad, potvrzení času, první pokus, `qr_puvodni_porad`, fail-closed `NekonzistentniRada` a
 * `NekonzistentniData`. Neúplný roční export nemá záznam; úplný roční viz `ExportDeterminismusTest`.
 */
class ExportRadaTest {
    private suspend fun TestScope.jadro(adresar: String, priprava: (TestDb) -> Unit): PokladnaCore {
        pripravDb(adresar) { t ->
            t.pokladna()
            priprava(t)
        }
        return Otevirac(adresar).ok()
    }

    private suspend fun PokladnaCore.neuplny(rok: Int = STARSI): TabulkaCsv {
        val s = SbirkaCile()
        assertIs<ExportVysledek.Ok<Unit>>(export.zapisRocniNeuplny(rok, s))
        return parsujCsv(s.bajty)
    }

    private fun TabulkaCsv.poradi() = radky.map { it["typ_radku"] + ":" + (it["porad_cis"] ?: it["cas_udalosti"]) }

    @Test
    fun kazdeCisloJednouVPoradiRowid() = sCore { adresar ->
        lateinit var p: List<String>
        val c = jadro(adresar) { t ->
            // rowid ≠ čas: třetí číslo má starší `pridelen` než druhé (hodiny šly zpět)
            p = listOf(
                t.cisloV(STARSI, T2),
                t.cisloV(STARSI, T3, UcelCisla.QR, StavCisla.PROPADLO),
                t.cisloV(STARSI, T1),
            )
            t.trzbaV(p[0], T2)
            t.cisloV(2027, T3) // jiný rok se neexportuje
        }
        val tab = c.neuplny()
        assertEquals(Sloupec.entries.map { it.nazev }, tab.hlavicka)
        assertEquals(listOf("EXPORT") + List(3) { "CISLO" }, tab.radky.map { it["typ_radku"] })
        assertEquals(p, tab.typ("CISLO").map { it["porad_cis"] })
        assertEquals(listOf("1", "2", "3"), tab.typ("CISLO").map { it["poradi"] })
        assertEquals(listOf("POUZITO", "PROPADLO", "POUZITO"), tab.typ("CISLO").map { it["stav_cisla"] })
        assertEquals("ZRUSENO", tab.typ("CISLO")[1]["duvod_propadnuti"])
        assertEquals(Csv.cas(T2), tab.typ("CISLO")[0]["pridelen"])
        val meta = assertIs<String>(tab.typ("EXPORT").single()["info"])
        val zacatek = "format=pokladna-export;verze=1;export=-;prostredi=PLAYGROUND;rok=$STARSI;stav=neuplny;"
        assertTrue(meta.startsWith(zacatek))
        assertTrue(meta.contains(";neutralizace=apostrof;odlozene_db=0"), meta)
    }

    @Test
    fun rocniNeuplnyExportMimoRozsahRokuAObdobi() = sCore { adresar ->
        val c = jadro(adresar) { }
        val s = SbirkaCile()
        assertEquals(ExportVysledek.NeplatneObdobi, c.export.zapisRocniNeuplny(2025, s))
        assertEquals(ExportVysledek.NeplatneObdobi, c.export.zapisRocniNeuplny(2100, s))
        assertEquals(ExportVysledek.NeplatneObdobi, c.export.zapisObdobi(10, 10, s))
        assertEquals(ExportVysledek.NeplatneObdobi, c.export.zapisObdobi(11, 10, s))
        assertEquals(0, s.zapisu)
        // rok bez čísel: jen hlavička a metadata
        assertEquals(listOf("EXPORT"), c.neuplny().radky.map { it["typ_radku"] })
    }

    @Test
    fun udalostiPodleCasuARokuPredPrvnimCislemSPridelenNeMensim() = sCore { adresar ->
        lateinit var p: List<String>
        val c = jadro(adresar) { t ->
            p = listOf(t.cisloV(STARSI, T1), t.cisloV(STARSI, T2), t.cisloV(STARSI, T3))
            // mezi 1. a 2. číslem; přesně na čase 2. čísla (shoda → událost první); po posledním; jiný rok
            t.audit(TypUdalosti.NEVEROHODNY_CAS, "potvrzeno;duvod=OVERIT_DATUM;ted=1;idT=1;idC=1", T1 + 10)
            t.audit(TypUdalosti.NEVEROHODNY_CAS, "potvrzeno;duvod=PRED_POSLEDNIM_ZAZNAMEM;ted=1;idT=1;idC=1", T2)
            t.audit(TypUdalosti.NEVEROHODNY_CAS, "potvrzeno;duvod=ROK_PRED_POTVRZENYM;ted=1;idT=1;idC=1", T3 + 5)
            t.audit(TypUdalosti.NEVEROHODNY_CAS, "potvrzeno;duvod=OVERIT_DATUM;ted=1;idT=1;idC=1", 1_700_000_000)
            t.audit(TypUdalosti.NEVEROHODNY_CAS, "duvod=OVERIT_DATUM;ted=1;mez=2", T1 + 20) // odmítnutí, ne potvrzení
        }
        val tab = c.neuplny()
        assertEquals(
            listOf(
                "EXPORT",
                "CISLO:${p[0]}",
                "POTVRZENI_CASU:${Csv.cas(T1 + 10)}",
                "POTVRZENI_CASU:${Csv.cas(T2)}",
                "CISLO:${p[1]}",
                "CISLO:${p[2]}",
                "POTVRZENI_CASU:${Csv.cas(T3 + 5)}",
            ),
            tab.radky.map { r ->
                val klic = r["porad_cis"] ?: r["cas_udalosti"]
                r["typ_radku"] + (klic?.let { ":$it" } ?: "")
            },
        )
        val potvrzeni = tab.typ("POTVRZENI_CASU")
        assertEquals("OVERIT_DATUM", potvrzeni[0]["duvod_udalosti"])
        assertEquals("duvod=OVERIT_DATUM;platnost=do_mereni", potvrzeni[0]["info"])
        assertEquals("$STARSI", potvrzeni[0]["rok"])
    }

    @Test
    fun potvrzeniOdchylkyOdFsMaPlatnost24HodinAZdrojFs() = sCore { adresar ->
        val c = jadro(adresar) { t ->
            t.cisloV(STARSI, T1)
            t.audit(
                TypUdalosti.NEVEROHODNY_CAS,
                "potvrzeno;duvod=ODCHYLKA_OD_FS;ted=1;idT=1;idC=1;odchylka=5;pokus=0;kryje=-",
                T2,
            )
            val fs = "potvrzeno;duvod=ROK_PRED_POTVRZENYM;ted=1;idT=1;idC=1;zdroj=FS;pokus=3"
            t.audit(TypUdalosti.NEVEROHODNY_CAS, fs, T3)
        }
        val p = c.neuplny().typ("POTVRZENI_CASU")
        assertEquals("duvod=ODCHYLKA_OD_FS;platnost=${Csv.cas(T2 + 86_400)}", p[0]["info"])
        assertEquals("duvod=ROK_PRED_POTVRZENYM;platnost=do_mereni;zdroj=FS", p[1]["info"])
    }

    @Test
    fun prechodZSPrazdnymNovymZaDopocteneNeboPrazdnePrvniCislo() = sCore { adresar ->
        lateinit var p: List<String>
        val c = jadro(adresar) { t ->
            p = listOf(t.cisloV(STARSI, T2), t.cisloV(STARSI, T3))
            t.audit(TypUdalosti.ZMENA_POKLADNY, "prvni;z=->0;drivePouzivano=0", T1) // první nastavení před 1. číslem
            t.audit(TypUdalosti.ZMENA_POKLADNY, "zmena;z=0->0;pole=x", T2) // a = b: není přechod
            val situace = "situace=${"b".repeat(16)};duvod=NOVA_DB;volba=NOVE_Z;z=0->7;konec=2600000001"
            t.audit(TypUdalosti.ROZHODNUTI_ZARIZENI, situace, T3 + 1)
            t.audit(TypUdalosti.RESTART_RADY, "zjisteno;rok=$STARSI;z=0;vDb=1;vTrezoru=3", T3 + 2) // není přechod
        }
        val z = c.neuplny().typ("PRECHOD_Z")
        assertEquals(2, z.size)
        // 1. přechod: první číslo Z = 0 s pridelen ≥ čas přechodu
        assertEquals(null, z[0]["z_puvodni"])
        assertEquals("0", z[0]["z"])
        assertEquals(p[0], z[0]["prvni_nove_rady"])
        assertEquals("ZMENA_POKLADNY", z[0]["duvod_udalosti"])
        // 2. přechod 0 → 7: žádné číslo Z = 7 ⇒ prázdné; konec staré řady z auditu
        assertEquals("0", z[1]["z_puvodni"])
        assertEquals("7", z[1]["z"])
        assertEquals("2600000001", z[1]["konec_stare_rady"])
        assertNull(z[1]["prvni_nove_rady"])
        assertEquals("ROZHODNUTI_ZARIZENI:NOVA_DB", z[1]["duvod_udalosti"])
    }

    @Test
    fun konceRadSAllowlistemHodnot() = sCore { adresar ->
        val c = jadro(adresar) { t ->
            t.cisloV(STARSI, T1)
            t.audit(TypUdalosti.ZMENA_POKLADNY, "konce;rady=2600000001,2610000002;neuplna=1", T2)
            t.audit(TypUdalosti.ZMENA_POKLADNY, "konce;rady=2600000001", T2 + 1)
            t.audit(TypUdalosti.ZMENA_POKLADNY, "konce;rady==cmd|x", T2 + 2) // mimo allowlist: nevypíše se
            t.audit(TypUdalosti.ZMENA_POKLADNY, "konce;rady=2600000001,2600000002,", T2 + 3) // koncová čárka
        }
        val k = c.neuplny().typ("KONCE_RAD")
        assertEquals(2, k.size)
        assertEquals("rady=2600000001,2610000002", k[0]["info"])
        assertEquals("1", k[0]["neuplne"])
        assertEquals("rady=2600000001", k[1]["info"])
        assertEquals("0", k[1]["neuplne"])
    }

    @Test
    fun detailAudituSeNikdyNevypisujeSurove() = sCore { adresar ->
        val c = jadro(adresar) { t ->
            t.cisloV(STARSI, T1)
            t.audit(TypUdalosti.ROZHODNUTI_ZARIZENI, "situace=${"c".repeat(16)};duvod==HYPERLINK(1);volba=X;z=1->2", T2)
            t.audit(TypUdalosti.NEVEROHODNY_CAS, "potvrzeno;duvod=@cmd;ted=1", T3)
        }
        val tab = c.neuplny()
        val z = tab.typ("PRECHOD_Z").single()
        assertEquals("ROZHODNUTI_ZARIZENI", z["duvod_udalosti"]) // duvod mimo [A-Z0-9_] se vynechá
        assertTrue(tab.typ("POTVRZENI_CASU").isEmpty()) // neplatný důvod = řádek se nevypíše
    }

    @Test
    fun prvniPokusNormalniBlokovanyAUdalostBlokace() = sCore { adresar ->
        lateinit var uuid: String
        val c = jadro(adresar) { t ->
            val a = t.trzbaV(t.cisloV(STARSI, T1), T1)
            val lokalni = t.pokus(a)
            t.lokalniChyba(lokalni, DuvodPokusu.PODPIS) // nepočítá se
            t.ukonci(t.pokus(a), StavPokusu.DOCASNA_CHYBA) // první zaslání: kód −1
            t.potvrd(a)
            uuid = t.d.dotazString("SELECT uuid_zpravy FROM pokus_odeslani WHERE trzba_id = $a AND stav = 'PRIJATO'")!!
            t.varovani(t.d.dotazLong("SELECT id FROM pokus_odeslani WHERE trzba_id = $a AND stav = 'PRIJATO'")!!)
            val b = t.trzbaV(t.cisloV(STARSI, T2), T2)
            val pok = t.pokProstredi("x".repeat(36))
            t.ukonci(t.pokus(b, priBlokaci = true), StavPokusu.PRIJATO, pok = pok, datPrij = T2 + 3)
            val d = t.trzbaV(t.cisloV(STARSI, T3), T3) // bez pokusu, ale s auditem blokace
            t.audit(TypUdalosti.PRVNI_POKUS_BLOKOVAN, "trzba=$d;blokace=SYSTEMOVA")
            t.audit(TypUdalosti.PRVNI_POKUS_BLOKOVAN, "trzba=${d}1;blokace=SYSTEMOVA") // jiné id se stejným prefixem
            t.audit(TypUdalosti.PRVNI_POKUS_BLOKOVAN, "trzba=${a}9;duvod=X") // prefix id tržby a ≠ id tržby a
            check(a < b && b < d)
        }
        val r = c.neuplny().typ("CISLO")
        assertEquals("2", r[0]["pocet_pokusu"])
        assertEquals(Csv.cas(CAS_PRIPRAVY), r[0]["prvni_pokus_odesl"]) // pokusy fixtury vznikají v čase přípravy
        assertEquals("DOCASNA_CHYBA:-1", r[0]["prvni_pokus_vysledek"])
        assertEquals("0", r[0]["prvni_pokus_blokovan"])
        assertEquals(uuid, r[0]["prijato_uuid"])
        assertEquals(Csv.cas(CAS_PRIPRAVY), r[0]["prijato_dat_odesl"])
        assertEquals("PRIJATO", r[0]["posledni_vysledek"])
        assertEquals("1", r[0]["varovani_fs"])
        assertEquals("POTVRZENA", r[0]["stav_eet"])
        assertEquals("${CAS_PRIPRAVY - T1}", r[0]["prijeti_po_s"])
        assertEquals("1", r[1]["prvni_pokus_blokovan"]) // pri_blokaci = 1
        assertEquals("PRIJATO", r[1]["prvni_pokus_vysledek"])
        assertEquals("0", r[2]["pocet_pokusu"])
        assertEquals("1", r[2]["prvni_pokus_blokovan"]) // jen audit PRVNI_POKUS_BLOKOVAN
        assertNull(r[2]["prvni_pokus_odesl"])
        assertNull(r[2]["prijato_uuid"])
    }

    @Test
    fun varovaniFsSeRadiCiselnePodlePoradiOdDesiti() = sCore { adresar ->
        val c = jadro(adresar) { t ->
            val a = t.trzbaV(t.cisloV(STARSI, T1), T1)
            t.potvrd(a)
            val pokus = t.d.dotazLong("SELECT id FROM pokus_odeslani WHERE trzba_id = $a AND stav = 'PRIJATO'")!!
            // pořadí vložení záměrně promíchané; kód = pořadí × 100
            for (p in listOf(12, 3, 1, 10, 2, 11, 9, 4, 8, 5, 7, 6)) {
                t.db.pokusQueries.vlozitVarovani(pokus, p.toLong(), p * 100L, "x")
            }
        }
        val r = c.neuplny().typ("CISLO").single()
        assertEquals((1..12).joinToString("|") { "${it * 100}" }, r["varovani_fs"])
    }

    @Test
    fun polozkyEscapujiAneutralizuji() = sCore { adresar ->
        val c = jadro(adresar) { t ->
            val tr = t.trzbaV(t.cisloV(STARSI, T1), T1)
            t.db.polozkaQueries.vlozit(tr, 1, "=cmd|x\\y", 1000, 5000, 5000, null)
            t.db.polozkaQueries.vlozit(tr, 2, "Káva", 1500, 4000, 6000, null)
        }
        val r = c.neuplny().typ("CISLO").single()
        assertEquals("'=cmd\\|x\\\\y 1 × 50,00 = 50,00 | Káva 1,5 × 40,00 = 60,00", r["polozky"])
    }

    @Test
    fun trzbaSAmotnouCastkouAIdentifikaceNeutralizovane() = sCore { adresar ->
        val c = jadro(adresar) { t ->
            t.trzbaV(t.cisloV(STARSI, T1), T1, celkem = 12_345, hotove = 10_000, qr = 2_345)
        }
        val r = c.neuplny().typ("CISLO")
        assertEquals("123,45", r[0]["celk_trzba_kc"])
        assertEquals("100,00", r[0]["hotove_kc"])
        assertEquals("23,45", r[0]["prevod_kc"])
        assertEquals("PRODEJ", r[0]["typ_trzby"])
        assertEquals(Csv.cas(T1), r[0]["dat_trzby"])
        assertEquals("CEKA", r[0]["stav_eet"])
        assertEquals("1", r[0]["id_jednotky"])
        assertEquals("pokl-1", r[0]["id_pokl"])
        assertEquals("CZ00000019", r[0]["eic_popl"])
    }

    @Test
    fun qrPuvodniPoradAZaevidovanoJakoPoRestartu() = sCore { adresar ->
        lateinit var par: Pair<String, String?>
        val c = jadro(adresar) { t -> par = t.qrPoRestartu(STARSI, vyrizeno = true) }
        val r = c.neuplny().typ("CISLO")
        val puvodni = r.first { it["porad_cis"] == par.first }
        val nove = r.first { it["porad_cis"] == par.second }
        assertEquals("NEDOKONCENO", puvodni["duvod_propadnuti"])
        assertEquals("1", puvodni["qr_po_restartu"])
        assertEquals(par.second, puvodni["zaevidovano_jako"])
        assertNull(puvodni["qr_puvodni_porad"])
        assertEquals(par.first, nove["qr_puvodni_porad"])
        assertEquals("0", nove["qr_po_restartu"])
        assertNull(nove["zaevidovano_jako"])
    }

    @Test
    fun mezeraVRadeMimoPropadleJeNekonzistentniRada() = sCore { adresar ->
        val c = jadro(adresar) { t ->
            t.cisloV(STARSI, T1)
            // obejití triggerů řady: číslo č. 3 bez č. 2 (obnova ze vadné zálohy, ruční zásah)
            t.bezTriggeru("cislo_z_rady", "rada_po_jedne") {
                t.sql("UPDATE ciselna_rada SET posledni = 3 WHERE rok = $STARSI")
                t.db.ciselnaRadaQueries.vlozitCislo(
                    poradCis(STARSI, 0, 3),
                    STARSI.toLong(),
                    0,
                    3,
                    UcelCisla.HOTOVE,
                    StavCisla.POUZITO,
                    T2,
                    T2,
                )
            }
        }
        val s = SbirkaCile()
        assertEquals(ExportVysledek.NekonzistentniRada(STARSI, 0), c.export.zapisRocniNeuplny(STARSI, s))
        // průběžný export souvislost neověřuje (čísla se filtrují podle času)
        assertIs<ExportVysledek.Ok<Unit>>(c.export.zapisObdobi(T1, T3, SbirkaCile()))
    }

    @Test
    fun datTrzbyZDatSeMusiShodovatSeSloupcem() = sCore { adresar ->
        var id = 0L
        val c = jadro(adresar) { t ->
            val porad = t.cisloV(STARSI, T1)
            // sloupec dat_trzby = T1 (shoda s číslem, trigger), Data nesou T1 + 5
            t.vloz(
                "trzba",
                t.trzbaRadek(porad) + ("dat_trzby" to "$T1") + ("vytvoreno" to "$T1") +
                    ("data_xml" to lit(dataXml(porad, 10_000, datTrzby = T1 + 5))),
            )
            id = t.maxId("trzba")
        }
        assertEquals(ExportVysledek.NekonzistentniData(id), c.export.zapisRocniNeuplny(STARSI, SbirkaCile()))
    }

    @Test
    fun prubeznyExportFiltrujeCislaPodlePridelenAUdalostiPodleCasu() = sCore { adresar ->
        lateinit var p: List<String>
        val c = jadro(adresar) { t ->
            p = listOf(t.cisloV(STARSI, T1), t.cisloV(STARSI, T2), t.cisloV(STARSI, T3))
            t.audit(TypUdalosti.NEVEROHODNY_CAS, "potvrzeno;duvod=OVERIT_DATUM;ted=1", T1 + 1)
            t.audit(TypUdalosti.NEVEROHODNY_CAS, "potvrzeno;duvod=OVERIT_DATUM;ted=1", T3 + 1)
        }
        val s = SbirkaCile()
        assertIs<ExportVysledek.Ok<Unit>>(c.export.zapisObdobi(T2, T3, s))
        val tab = parsujCsv(s.bajty)
        assertEquals(listOf("CISLO"), tab.radky.drop(1).map { it["typ_radku"] })
        assertEquals(p[1], tab.typ("CISLO").single()["porad_cis"])
        val meta = tab.typ("EXPORT").single()["info"]!!
        assertTrue(meta.contains(";stav=prubezny;od=${Csv.cas(T2)};do=${Csv.cas(T3)};"), meta)
        assertTrue(!meta.contains(";rok="), meta)
    }

    @Test
    fun konceRadBezCiselJenSNeuplnouVolbou() = sCore { adresar ->
        val c = jadro(adresar) { t ->
            t.cisloV(STARSI, T1)
            // NOVA_DB bez čitelných zdrojů: ZMENA_POKLADNY("konce;rady=;neuplna=1") (VolbaZ, docs/25 kap. 0.9 Q8 A)
            t.audit(TypUdalosti.ZMENA_POKLADNY, "konce;rady=;neuplna=1", T2)
            t.audit(TypUdalosti.ZMENA_POKLADNY, "konce;rady=", T2 + 1) // prázdné bez neuplna: neplatné, nevypíše se
        }
        val k = c.neuplny().typ("KONCE_RAD")
        assertEquals(1, k.size)
        assertEquals("rady=", k[0]["info"])
        assertEquals("1", k[0]["neuplne"])
    }

    @Test
    fun jePlatnyPrijmeVsechnyGenerovaneNazvyAOdmitneOstatni() {
        val prod = EetEnvironment.PRODUKCE
        val pg = EetEnvironment.PLAYGROUND
        val z = ExportDb.zacatekRoku(2027)
        val generovane = listOf(
            NazvyExportu.rocni(prod, 2027, 7),
            NazvyExportu.rocni(pg, 2027, 123_456),
            NazvyExportu.rocniNeuplny(prod, 2027),
            NazvyExportu.obdobi(pg, z, z + 31 * 86_400),
            NazvyExportu.uzaverky(prod, null, null),
            NazvyExportu.uzaverky(pg, z, z + 31 * 86_400),
        )
        generovane.forEach { assertTrue(NazvyExportu.jePlatny(it), it) }
        listOf(
            "",
            "../pokladna_PROD_2027_e7_v1.csv",
            "a/pokladna_PROD_2027_e7_v1.csv",
            "pokladna_PROD_2027_e7_v1.csv.tmp",
            "pokladna_PROD_2027_e7_v1.csv\n",
            "pokladna_PROD_2027_e_v1.csv",
            "pokladna_XXX_2027_e7_v1.csv",
            "pokladna_PROD_2027_neuplny_v1.pdf",
            "uctenka-2710000001.pdf",
        ).forEach { assertFalse(NazvyExportu.jePlatny(it), it) }
    }

    @Test
    fun nazvySouboru() {
        val prod = EetEnvironment.PRODUKCE
        val pg = EetEnvironment.PLAYGROUND
        assertEquals("pokladna_PROD_2027_e7_v1.csv", NazvyExportu.rocni(prod, 2027, 7))
        assertEquals("pokladna_TEST_2027_e7_v1.csv", NazvyExportu.rocni(pg, 2027, 7))
        assertEquals("pokladna_PROD_2027_neuplny_v1.csv", NazvyExportu.rocniNeuplny(prod, 2027))
        assertEquals(
            "pokladna_TEST_20270101_20270131_v1.csv",
            NazvyExportu.obdobi(pg, ExportDb.zacatekRoku(2027), ExportDb.zacatekRoku(2027) + 31 * 86_400),
        )
    }
}
