package cz.ok3nko.pokladna.core.export

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.format.EetFormat
import cz.ok3nko.eet.xml.EetXml
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.db.EIC
import cz.ok3nko.pokladna.core.db.ID_POKL
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.STARSI
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.castkaXml
import cz.ok3nko.pokladna.core.db.dataXml
import cz.ok3nko.pokladna.core.db.lit
import cz.ok3nko.pokladna.core.db.poradCis
import cz.ok3nko.pokladna.core.db.pripravDb
import cz.ok3nko.pokladna.core.db.prodejni
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.model.DuvodBezVazby
import cz.ok3nko.pokladna.core.model.DuvodPokusu
import cz.ok3nko.pokladna.core.model.DuvodPropadnuti
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.StavCisla
import cz.ok3nko.pokladna.core.model.StavPokusu
import cz.ok3nko.pokladna.core.model.TypTrzby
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
 * Doplněk dokladu logické řady (docs/35 kap. 7.2, 7.3, 12; docs/26 D5, D6; docs/25 kap. 0.9): více řad Z v roce
 * a návrat na použitou řadu, přechod Z s novou řadou až v příštím roce, rok události podle Prahy na přelomu roku,
 * platnost potvrzení času přes přechod na letní čas, QR po restartu napříč roky a odmítnutá, výsledky pokusů jen
 * kódy, storno s vazbou i bez, vratnost escapování položek, mezera na začátku řady a Data bez `dat_trzby`.
 */
class ExportRadaDoplnekTest {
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

    /** Řádky bez metadat jako `TYP:číslo` (čísla), `TYP:a->b` (přechod Z) nebo `TYP:čas` (ostatní události). */
    private fun TabulkaCsv.sled() = radky.drop(1).map { r ->
        val typ = r["typ_radku"]
        when {
            r["porad_cis"] != null -> "$typ:${r["porad_cis"]}"
            typ == "PRECHOD_Z" -> "$typ:${r["z_puvodni"] ?: ""}->${r["z"]}"
            else -> "$typ:${r["cas_udalosti"]}"
        }
    }

    @Test
    fun viceRadZVRokuChronologickyPrechodyANavratNaPouzitouRadu() = sCore { adresar ->
        lateinit var p: List<String>
        val c = Otevirac(adresar).prodejni(EetEnvironment.PRODUKCE, z = 3) { t ->
            val a1 = t.cisloV(STARSI, T1, z = 3)
            val a2 = t.cisloV(STARSI, T1 + 100, UcelCisla.QR, StavCisla.PROPADLO, z = 3)
            val rozhodnuti = "situace=${"d".repeat(16)};duvod=NOVA_DB;volba=NOVE_Z;z=3->7;konec=$a2"
            t.audit(TypUdalosti.ROZHODNUTI_ZARIZENI, rozhodnuti, T1 + 150)
            // Z = 7 (vyšší) vzniká po Z = 3: řazení podle rowid, ne podle Z
            val b1 = t.cisloV(STARSI, T1 + 200, z = 7)
            val b2 = t.cisloV(STARSI, T1 + 300, z = 7)
            t.audit(TypUdalosti.ZMENA_POKLADNY, "zmena;z=7->3;konec=$b2", T1 + 350) // návrat na použitou řadu
            val a3 = t.cisloV(STARSI, T1 + 400, z = 3)
            t.audit(TypUdalosti.KLON_INSTALACE, "situace=${"e".repeat(16)};z=3->1", T1 + 500)
            t.cisloV(STARSI + 1, CAS_PRIPRAVY, z = 1) // nová řada Z = 1 vznikla až příští rok
            p = listOf(a1, a2, b1, b2, a3)
        }
        assertEquals(listOf("2630000001", "2630000002", "2670000001", "2670000002", "2630000003"), p)
        // úplný export v PRODUKCI: název PROD, prostředí v metadatech
        val e = assertIs<ExportVysledek.Ok<ExportInfo>>(c.export.zalozRocni(STARSI)).hodnota
        assertEquals("pokladna_PROD_${STARSI}_e${e.id}_v1.csv", e.nazevSouboru)
        assertEquals(5, e.pocetCisel)
        val cil = SbirkaCile()
        assertIs<ExportVysledek.Ok<ExportInfo>>(c.export.zapisRocni(e.id, cil))
        val tab = parsujCsv(cil.bajty)
        assertTrue(tab.typ("EXPORT").single()["info"]!!.contains(";prostredi=PRODUKCE;rok=$STARSI;stav=uplny;"))
        assertEquals(
            listOf(
                "CISLO:${p[0]}",
                "CISLO:${p[1]}",
                "PRECHOD_Z:3->7",
                "CISLO:${p[2]}",
                "CISLO:${p[3]}",
                "PRECHOD_Z:7->3",
                "CISLO:${p[4]}",
                "PRECHOD_Z:3->1",
            ),
            tab.sled(),
        )
        val cisla = tab.typ("CISLO")
        assertEquals(listOf("3", "3", "7", "7", "3"), cisla.map { it["z"] })
        assertEquals(listOf("1", "2", "1", "2", "3"), cisla.map { it["poradi"] })
        val z = tab.typ("PRECHOD_Z")
        assertEquals(listOf(p[1], p[3], null), z.map { it["konec_stare_rady"] })
        // návrat na řadu 3: první číslo s pridelen ≥ čas přechodu je č. 3, ne první číslo řady
        assertEquals(listOf(p[2], p[4], null), z.map { it["prvni_nove_rady"] })
        assertEquals(
            listOf("ROZHODNUTI_ZARIZENI:NOVA_DB", "ZMENA_POKLADNY", "KLON_INSTALACE"),
            z.map { it["duvod_udalosti"] },
        )
        assertEquals(listOf("$STARSI"), z.map { it["rok"] }.distinct())
        assertEquals(listOf("0"), z.map { it["neuplne"] }.distinct())
    }

    @Test
    fun udalostPatriDoRokuPodleCasuVPrazeNaPrelomuRoku() = sCore { adresar ->
        val z26 = ExportDb.zacatekRoku(STARSI)
        val z27 = ExportDb.zacatekRoku(STARSI + 1)
        val potvrzeni = "potvrzeno;duvod=OVERIT_DATUM;ted=1;idT=1;idC=1"
        lateinit var a: String
        lateinit var b: String
        val c = jadro(adresar) { t ->
            a = t.cisloV(STARSI, T1)
            b = t.cisloV(STARSI + 1, z27 + 3_600)
            t.audit(TypUdalosti.NEVEROHODNY_CAS, potvrzeni, z26 - 1) // 31. 12. 2025 23:59:59 – rok 2025
            t.audit(TypUdalosti.NEVEROHODNY_CAS, potvrzeni, z26)
            t.audit(TypUdalosti.NEVEROHODNY_CAS, potvrzeni, z27 - 1) // 31. 12. 2026 23:59:59
            t.audit(TypUdalosti.NEVEROHODNY_CAS, potvrzeni, z27) // 1. 1. 2027 00:00:00
            t.audit(TypUdalosti.NEVEROHODNY_CAS, potvrzeni, z27 + 1_800) // v UTC ještě 2026, v Praze 2027
        }
        val r26 = c.neuplny(STARSI)
        assertEquals(
            listOf(
                "POTVRZENI_CASU:2026-01-01T00:00:00+01:00",
                "CISLO:$a",
                "POTVRZENI_CASU:2026-12-31T23:59:59+01:00",
            ),
            r26.sled(),
        )
        assertEquals(listOf("$STARSI"), r26.typ("POTVRZENI_CASU").map { it["rok"] }.distinct())
        val r27 = c.neuplny(STARSI + 1)
        assertEquals(
            listOf(
                "POTVRZENI_CASU:2027-01-01T00:00:00+01:00",
                "POTVRZENI_CASU:2027-01-01T00:30:00+01:00",
                "CISLO:$b",
                "PRECHOD_Z:->0", // audit první konfigurace fixtury (15. 1. 2027)
            ),
            r27.sled(),
        )
        assertEquals(listOf("${STARSI + 1}"), r27.typ("POTVRZENI_CASU").map { it["rok"] }.distinct())
        // průběžný export přes přelom: rok události podle Prahy, ne podle UTC
        val s = SbirkaCile()
        assertIs<ExportVysledek.Ok<Unit>>(c.export.zapisObdobi(z27 - 1, z27 + 1_801, s))
        val pr = parsujCsv(s.bajty).typ("POTVRZENI_CASU")
        assertEquals(listOf("$STARSI", "${STARSI + 1}", "${STARSI + 1}"), pr.map { it["rok"] })
    }

    @Test
    fun platnostPotvrzeniOdchylkyJe24HodinIPresPrechodNaLetniCas() = sCore { adresar ->
        // 27. 3. 2027 12:00 SEČ; o 24 h později už platí SELČ (28. 3. 2027 v 02:00 → 03:00)
        val cas = 1_806_145_200L
        lateinit var cislo: String
        val c = jadro(adresar) { t ->
            cislo = t.cisloV(STARSI + 1, cas)
            t.audit(TypUdalosti.NEVEROHODNY_CAS, "potvrzeno;duvod=ODCHYLKA_OD_FS;ted=1;idT=1;idC=1;odchylka=9", cas)
        }
        val tab = c.neuplny(STARSI + 1)
        assertEquals(
            listOf(
                "PRECHOD_Z:->0", // audit první konfigurace fixtury (15. 1. 2027)
                "POTVRZENI_CASU:2027-03-27T12:00:00+01:00", // shoda času s číslem: událost první
                "CISLO:$cislo",
            ),
            tab.sled(),
        )
        val p = tab.typ("POTVRZENI_CASU").single()
        assertEquals("duvod=ODCHYLKA_OD_FS;platnost=2027-03-28T13:00:00+02:00", p["info"])
    }

    @Test
    fun qrPoRestartuZaevidovanaVDalsimRokuOdmitnutaANezpusobila() = sCore { adresar ->
        lateinit var p1: String
        lateinit var nove: String
        lateinit var p2: String
        lateinit var p3: String
        val c = jadro(adresar) { t ->
            fun propadniPoRestartu(rok: Int): String {
                val p = t.rezervace(rok = rok)
                t.audit(TypUdalosti.QR_PO_RESTARTU, "zaplaceno;porad=$p")
                t.audit(TypUdalosti.CISLO_PROPADLO, "porad=$p;duvod=NEDOKONCENO;restart=1")
                t.audit(TypUdalosti.RESTART_RADY, "situace=${"a".repeat(16)};duvod=TEST")
                t.db.ciselnaRadaQueries.propadnout(t.cas, DuvodPropadnuti.NEDOKONCENO, p)
                return p
            }
            // QR roku 2026 zaplacená před restartem, zaevidovaná pod číslem roku 2027
            p1 = propadniPoRestartu(STARSI)
            nove = t.rezervace(rok = STARSI + 1)
            t.db.ciselnaRadaQueries.pouzitRezervaci(t.cas, nove)
            t.trzba(porad = nove, celkem = 10_000, hotove = 0, qr = 10_000)
            t.audit(TypUdalosti.QR_PO_RESTARTU, "porad=$nove;puvodni=$p1")
            // QR zaplacená před restartem, platbu obsluha odmítla
            p2 = propadniPoRestartu(STARSI)
            t.audit(TypUdalosti.QR_PO_RESTARTU, "odmitnuto;puvodni=$p2")
            // QR propadlá jako nedokončená bez restartu (nezpůsobilá)
            p3 = t.rezervace(rok = STARSI)
            t.db.ciselnaRadaQueries.propadnout(t.cas, DuvodPropadnuti.NEDOKONCENO, p3)
        }
        val r = c.neuplny(STARSI).typ("CISLO")
        assertEquals(listOf(p1, p2, p3), r.map { it["porad_cis"] })
        assertEquals(listOf("1", "1", "0"), r.map { it["qr_po_restartu"] })
        assertEquals(listOf(nove, null, null), r.map { it["zaevidovano_jako"] })
        assertEquals(listOf(null, null, null), r.map { it["qr_puvodni_porad"] })
        assertEquals(listOf("NEDOKONCENO"), r.map { it["duvod_propadnuti"] }.distinct())
        assertEquals(listOf("100,00"), r.map { it["rezervace_qr_kc"] }.distinct())
        val n = c.neuplny(STARSI + 1).typ("CISLO").single()
        assertEquals(nove, n["porad_cis"])
        assertEquals(p1, n["qr_puvodni_porad"])
        assertEquals("0", n["qr_po_restartu"])
        assertEquals("0,00", n["hotove_kc"])
        assertEquals("100,00", n["prevod_kc"])
        // vyřízená i odmítnutá QR úplnost nebrání (QRC)
        val rok = assertIs<ExportVysledek.Ok<List<RokEvidence>>>(c.export.roky()).hodnota.first { it.rok == STARSI }
        assertEquals(emptySet(), rok.prekazkyUplnosti)
    }

    @Test
    fun vysledkyPokusuJenKodyBezTextuFs() = sCore { adresar ->
        val texty = listOf("=HYPERLINK(\"http://x\")", "Chyba 8 =cmd", "Fault @SUM(1)", "Odmítnuto -6", "=VAROVANI")
        var b = 0L
        val c = jadro(adresar) { t ->
            val a = t.trzbaV(t.cisloV(STARSI, T1), T1)
            t.ukonci(t.pokus(a), StavPokusu.NEDORUCENO, duvod = DuvodPokusu.TIMEOUT, text = texty[0])
            t.ukonci(t.pokus(a), StavPokusu.DOCASNA_CHYBA, kodChyby = 8, text = texty[1])
            t.ukonci(t.pokus(a), StavPokusu.NEPLATNA_ODPOVED, duvod = DuvodPokusu.POK_NEPLATNY)
            t.ukonci(t.pokus(a), StavPokusu.ODMITNUTO, duvod = DuvodPokusu.FAULT_CLIENT, text = texty[2])
            val posledni = t.pokus(a, Spoustec.RUCNE)
            t.ukonci(posledni, StavPokusu.ODMITNUTO, kodChyby = 6, text = texty[3])
            t.db.pokusQueries.vlozitVarovani(posledni, 1, 5, texty[4])
            t.db.pokusQueries.vlozitVarovani(posledni, 2, 2, texty[4])
            t.sql("UPDATE trzba SET stav_eet = 'ODMITNUTA' WHERE id = $a")
            // přijato s transaction_id: tisknutelné ASCII projde (neutralizované), s mezerou se vynechá
            b = t.trzbaV(t.cisloV(STARSI, T2), T2)
            val p = t.pokus(b)
            t.ukonci(p, StavPokusu.PRIJATO, pok = t.pokProstredi(t.uuid(p)), datPrij = T2 + 5, transactionId = "=1+1")
            t.db.trzbaQueries.potvrdit(t.pokProstredi(t.uuid(p)), T2 + 5, b)
            val d = t.trzbaV(t.cisloV(STARSI, T3), T3)
            val q = t.pokus(d)
            t.ukonci(q, StavPokusu.PRIJATO, pok = t.pokProstredi(t.uuid(q)), datPrij = T3 + 1, transactionId = "a b")
        }
        val s = SbirkaCile()
        assertIs<ExportVysledek.Ok<Unit>>(c.export.zapisRocniNeuplny(STARSI, s))
        val text = s.text
        texty.forEach { assertFalse(text.contains(it), "text FS v exportu: $it") }
        assertFalse(text.contains("HYPERLINK"))
        val r = parsujCsv(s.bajty).typ("CISLO")
        assertEquals("ODMITNUTA", r[0]["stav_eet"])
        assertEquals("5", r[0]["pocet_pokusu"])
        assertEquals("NEDORUCENO:TIMEOUT", r[0]["prvni_pokus_vysledek"])
        assertEquals("ODMITNUTO:6", r[0]["posledni_vysledek"])
        assertEquals("5|2", r[0]["varovani_fs"])
        assertNull(r[0]["prijato_uuid"])
        assertNull(r[0]["pok"])
        assertNull(r[0]["dat_prij"])
        assertNull(r[0]["prijeti_po_s"])
        assertEquals("'=1+1", r[1]["prijato_transaction_id"])
        assertEquals("5", r[1]["prijeti_po_s"])
        assertEquals(Csv.cas(T2 + 5), r[1]["dat_prij"])
        assertNull(r[2]["prijato_transaction_id"])
        assertEquals("CEKA", r[2]["stav_eet"]) // přijatý pokus bez potvrzení tržby
        assertEquals("PRIJATO", r[2]["posledni_vysledek"])
        // každý výsledek má tvar STAV nebo STAV:kód/důvod
        val tvar = Regex("[A-Z_]+(:(-?[0-9]+|[A-Z_]+))?")
        r.flatMap { listOfNotNull(it["prvni_pokus_vysledek"], it["posledni_vysledek"]) }
            .forEach { assertTrue(tvar.matches(it), it) }
    }

    @Test
    fun mezivysledkyPokusuDocasnaChybaKod8AFault() = sCore { adresar ->
        val c = jadro(adresar) { t ->
            val a = t.trzbaV(t.cisloV(STARSI, T1), T1)
            t.ukonci(t.pokus(a), StavPokusu.ODMITNUTO, duvod = DuvodPokusu.FAULT_CLIENT)
            val b = t.trzbaV(t.cisloV(STARSI, T2), T2)
            t.ukonci(t.pokus(b), StavPokusu.DOCASNA_CHYBA, kodChyby = 8)
            t.ukonci(t.pokus(b), StavPokusu.DOCASNA_CHYBA, duvod = DuvodPokusu.FAULT_SERVER)
            val d = t.trzbaV(t.cisloV(STARSI, T3), T3)
            t.pokus(d) // běžící pokus: otevření DB ho po pádu ukončí jako PRERUSENO
        }
        val r = c.neuplny().typ("CISLO")
        assertEquals("ODMITNUTO:FAULT_CLIENT", r[0]["prvni_pokus_vysledek"])
        assertEquals("ODMITNUTO:FAULT_CLIENT", r[0]["posledni_vysledek"])
        assertEquals("DOCASNA_CHYBA:8", r[1]["prvni_pokus_vysledek"])
        assertEquals("DOCASNA_CHYBA:FAULT_SERVER", r[1]["posledni_vysledek"])
        assertEquals("2", r[1]["pocet_pokusu"])
        assertEquals("PRERUSENO", r[2]["prvni_pokus_vysledek"])
        assertEquals("PRERUSENO", r[2]["posledni_vysledek"])
        assertEquals("1", r[2]["pocet_pokusu"])
    }

    @Test
    fun stornoSVazbouABezVazbyZaporneCastkyBezApostrofu() = sCore { adresar ->
        lateinit var prodej: String
        val c = jadro(adresar) { t ->
            prodej = t.cisloV(STARSI, T1)
            val a = t.trzbaV(prodej, T1, celkem = 12_345)
            fun storno(cas: Long, castka: Long, vazba: Long?, duvod: DuvodBezVazby?, puvodni: String?) {
                val porad = t.cisloV(STARSI, cas, UcelCisla.STORNO)
                t.db.trzbaQueries.vlozit(
                    t.prostredi!!, TypTrzby.STORNO, porad, EIC, 1, ID_POKL, cas, castka, castka, 0,
                    dataXml(porad, castka, datTrzby = cas), vazba, duvod, puvodni, cas,
                )
            }
            storno(T2, -2_400, a, null, prodej)
            storno(T3, -5, null, DuvodBezVazby.JINE_ZARIZENI, "-A1") // cizí číslo, které by bylo vzorcem
            storno(T3 + 10, -100_000, null, DuvodBezVazby.PRODEJ_NEDOSTUPNY, "2500000001")
        }
        val s = SbirkaCile()
        assertIs<ExportVysledek.Ok<Unit>>(c.export.zapisRocniNeuplny(STARSI, s))
        val r = parsujCsv(s.bajty).typ("CISLO")
        assertEquals(listOf("PRODEJ", "STORNO", "STORNO", "STORNO"), r.map { it["typ_trzby"] })
        assertEquals(listOf("HOTOVE", "STORNO", "STORNO", "STORNO"), r.map { it["ucel"] })
        assertEquals(listOf("123,45", "-24,00", "-0,05", "-1000,00"), r.map { it["celk_trzba_kc"] })
        assertEquals(listOf("123,45", "-24,00", "-0,05", "-1000,00"), r.map { it["hotove_kc"] })
        assertEquals(listOf("0,00"), r.map { it["prevod_kc"] }.distinct())
        assertEquals(listOf(null, prodej, "'-A1", "2500000001"), r.map { it["puvodni_porad_cis"] })
        assertEquals(listOf(null, null, "JINE_ZARIZENI", "PRODEJ_NEDOSTUPNY"), r.map { it["duvod_bez_vazby"] })
        // záporná částka je číselné pole bez uvozovek a bez apostrofu
        assertTrue(s.text.contains(";-24,00;-24,00;0,00;"), "záporná částka")
        assertFalse(s.text.contains("'-24,00"))
    }

    @Test
    fun polozkySeZvlastnimiZnakyJdouJednoznacneRozlozit() = sCore { adresar ->
        val nazvy = listOf("a | b", "x\\", "\\|", "|", " | ", "a\\|b", "c × 2 = 3", "\\\\", "konec|", "Káva \"velká\"")
        val c = jadro(adresar) { t ->
            val tr = t.trzbaV(t.cisloV(STARSI, T1), T1)
            nazvy.forEachIndexed { i, n -> t.db.polozkaQueries.vlozit(tr, i + 1L, n, 1500, 2_000, 3_000, null) }
        }
        val pole = assertIs<String>(c.neuplny().typ("CISLO").single()["polozky"])
        val casti = rozdelPolozky(pole)
        val tvar = Regex("(.*) (-?[0-9]+(?:,[0-9]+)?) × (-?[0-9]+,[0-9]{2}) = (-?[0-9]+,[0-9]{2})")
        val rozlozene = casti.map { assertIs<MatchResult>(tvar.matchEntire(it), it).groupValues }
        assertEquals(nazvy, rozlozene.map { it[1] })
        assertEquals(listOf("1,5 20,00 30,00"), rozlozene.map { "${it[2]} ${it[3]} ${it[4]}" }.distinct())
    }

    /** Rozdělí pole `polozky` podle neescapovaného ` | ` a zruší escapování `\\` a `\|` (docs/35 kap. 7.3). */
    private fun rozdelPolozky(s: String): List<String> {
        val casti = mutableListOf<String>()
        val sb = StringBuilder()
        var i = 0
        while (i < s.length) {
            val ch = s[i]
            when {
                ch == '\\' -> {
                    assertTrue(i + 1 < s.length && s[i + 1] in "\\|", "neplatné escapování na pozici $i")
                    sb.append(s[i + 1])
                    i += 2
                }

                ch == '|' -> {
                    assertTrue(sb.endsWith(" ") && i + 1 < s.length && s[i + 1] == ' ', "oddělovač bez mezer")
                    casti += sb.substring(0, sb.length - 1)
                    sb.clear()
                    i += 2
                }

                else -> {
                    sb.append(ch)
                    i++
                }
            }
        }
        casti += sb.toString()
        return casti
    }

    @Test
    fun mezeraNaZacatkuRadyJenVDotcenemRoce() = sCore { adresar ->
        val c = jadro(adresar) { t ->
            t.cisloV(STARSI, T1)
            t.cisloV(STARSI, T2, UcelCisla.QR, StavCisla.PROPADLO) // propadlé číslo mezeru netvoří
            // rok 2027 začíná číslem č. 2 (č. 1 chybí – obnova z vadné zálohy)
            t.rada(STARSI + 1)
            t.bezTriggeru("cislo_z_rady", "rada_po_jedne") {
                t.sql("UPDATE ciselna_rada SET posledni = 2 WHERE rok = ${STARSI + 1}")
                t.db.ciselnaRadaQueries.vlozitCislo(
                    poradCis(STARSI + 1, 0, 2),
                    STARSI + 1L,
                    0,
                    2,
                    UcelCisla.HOTOVE,
                    StavCisla.POUZITO,
                    CAS_PRIPRAVY,
                    CAS_PRIPRAVY,
                )
            }
        }
        assertEquals(2, c.neuplny(STARSI).typ("CISLO").size)
        val s = SbirkaCile()
        assertEquals(ExportVysledek.NekonzistentniRada(STARSI + 1, 0), c.export.zapisRocniNeuplny(STARSI + 1, s))
        assertEquals(0, s.zapisu)
    }

    @Test
    fun dataBezDatTrzbyNeboSJinymOffsetemJsouNekonzistentni() = sCore { adresar ->
        var bez = 0L
        var utc = 0L
        val c = jadro(adresar) { t ->
            // Data bez atributu dat_trzby (CHECK shody ho nekontroluje)
            val p1 = t.cisloV(STARSI, T1)
            val data1 = EetXml.dataElement(
                mapOf(
                    "eic_popl" to EIC,
                    "id_jednotky" to "1",
                    "id_pokl" to ID_POKL,
                    "porad_cis" to p1,
                    "celk_trzba" to castkaXml(10_000),
                ),
            )
            t.vloz("trzba", t.trzbaRadek(p1) + ("dat_trzby" to "$T1") + ("data_xml" to lit(data1)))
            bez = t.maxId("trzba")
            // týž okamžik zapsaný s offsetem UTC místo Prahy: textová shoda je povinná
            val p2 = t.cisloV(STARSI + 1, CAS_PRIPRAVY)
            val data2 = dataXml(p2, 10_000, datTrzby = CAS_PRIPRAVY)
                .replace(EetFormat.dateTime(CAS_PRIPRAVY), "2027-01-15T08:00:00+00:00")
            check(data2.contains("+00:00"))
            t.vloz("trzba", t.trzbaRadek(p2) + ("data_xml" to lit(data2)))
            utc = t.maxId("trzba")
        }
        val s = SbirkaCile()
        assertEquals(ExportVysledek.NekonzistentniData(bez), c.export.zapisRocniNeuplny(STARSI, s))
        assertEquals(ExportVysledek.NekonzistentniData(utc), c.export.zapisRocniNeuplny(STARSI + 1, s))
        assertEquals(ExportVysledek.NekonzistentniData(bez), c.export.zapisObdobi(T1, T1 + 1, s))
        assertEquals(0, s.zapisu)
    }
}
