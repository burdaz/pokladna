package cz.ok3nko.pokladna.core.cas

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.ok
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.db.udalosti
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import cz.ok3nko.pokladna.core.prodej.NovaTrzba
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.prodej.TokenPotvrzeni
import cz.ok3nko.pokladna.core.prodej.VarovaniProdeje
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** docs/29 kap. 4: pravidlo 2a, potvrzení za PINem, spotřeba potvrzení, platnost, `StavCasu.blokujeProdej`. */
class Pravidlo2aTest {
    private fun ProdejVysledek<*>.verdikt(d: DuvodNeverohodnehoCasu): ProdejVysledek.NeverohodnyCas {
        val n = assertIs<ProdejVysledek.NeverohodnyCas>(this, "$this")
        assertEquals(d, n.duvod)
        return n
    }

    private suspend fun cz.ok3nko.pokladna.core.PokladnaCore.prodej2(): ProdejVysledek<NovaTrzba> =
        prodej.prodejHotove(listOf(pol()), h(4_500))

    @Test
    fun kotvaKritickeBlokujeProdejAPinOdemkne() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.mereni(c, napredS = 900)
        val s = c.cas.value
        assertEquals(PasmoCasu.KRITICKE, s.pasmo)
        assertTrue(s.zivy)
        assertTrue(s.blokujeProdej)
        assertFalse(s.potvrzeno)
        assertEquals(900L, s.odchylkaS)
        val ted = o.hodiny.cas
        val n = c.prodej2().verdikt(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS)
        // očekávaný čas FS jen pro informaci
        assertEquals(ted - 900, n.ocekavanyCas)
        assertTrue(n.kryje.isEmpty())
        assertEquals(listOf("duvod=ODCHYLKA_OD_FS;ted=$ted;mez=${ted - 900}"), c.auditTypu("NEVEROHODNY_CAS"))
        c.prodej.potvrdCasTelefonu(assertNotNull(n.potvrzeni)).ok()
        assertTrue(c.cas.value.potvrzeno)
        assertFalse(c.cas.value.blokujeProdej)
        val potvrzeni = c.auditTypu("NEVEROHODNY_CAS").last()
        assertTrue(
            Regex(
                "^potvrzeno;duvod=ODCHYLKA_OD_FS;ted=$ted;idT=0;idC=0;odchylka=900000;pokus=1;kryje=-$",
            ).matches(potvrzeni),
            potvrzeni,
        )
        val t = c.prodej2().ok()
        // potvrzená odchylka dál varuje (živá kotva, dolní mez > 120 s)
        assertTrue(t.varovani.any { it is VarovaniProdeje.OdchylkaCasu && it.odchylkaS == 900L }, "${t.varovani}")
    }

    @Test
    fun potvrzeniPlatiProTutezOdchylkuIPoRestartuKotvy() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.mereni(c, napredS = 900)
        val n = c.prodej2().verdikt(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS)
        c.prodej.potvrdCasTelefonu(assertNotNull(n.potvrzeni)).ok()
        // skutečný restart procesu: druhá PokladnaCore nad toutéž DB, potvrzení (DB) přežije, kotva ne
        c.zavri()
        val c2 = o.core()
        // obsluha posunula hodiny o dalších 100 s a nové měření (jiný pokus) to potvrdí: v toleranci ±120 s → platí dál
        o.hodiny.posun(30)
        o.hodiny.skok(100)
        o.mereni(c2, napredS = 1_000, pokusId = 2, trzbaId = 2)
        c2.prodej2().ok()
        // o dalších 300 s: mimo toleranci → blokace znovu, nové potvrzení
        o.hodiny.posun(30)
        o.hodiny.skok(300)
        o.mereni(c2, napredS = 1_300, pokusId = 3, trzbaId = 3)
        c2.prodej2().verdikt(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS)
    }

    @Test
    fun potvrditOpravitZnovuPosunoutZnovuBlokuje() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.mereni(c, napredS = 900)
        val n = c.prodej2().verdikt(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS)
        c.prodej.potvrdCasTelefonu(assertNotNull(n.potvrzeni)).ok()
        // obsluha opraví hodiny: pásmo OK, potvrzení se spotřebuje (vynucený audit pásma při nejbližším prodeji)
        o.hodiny.skok(-900)
        c.prodej2().ok()
        assertTrue(c.auditTypu("ODCHYLKA_CASU").last().startsWith("zdroj=FS;pasmo=OK;"), "${c.udalosti()}")
        // znovu posunuto o +15 min: stejná odchylka, ale potvrzení je spotřebované → nutné nové potvrzení
        o.hodiny.skok(900)
        val novy = c.prodej2().verdikt(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS)
        assertNotNull(novy.potvrzeni)
    }

    @Test
    fun spotrebaSeZapisePoPrepocitejCasAPoRestartuProcesuTezPlati() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.mereni(c, napredS = 900)
        val n = c.prodej2().verdikt(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS)
        c.prodej.potvrdCasTelefonu(assertNotNull(n.potvrzeni)).ok()
        o.hodiny.skok(-900)
        // jen přepočet stavu bez DB: spotřeba je zatím jen v paměti, audit čeká na nejbližší transakci
        c.hlidaniCasu.prepocitej()
        assertEquals(PasmoCasu.OK, c.cas.value.pasmo)
        assertTrue(c.hlidaniCasu.mamCekajiciSpotrebu())
        assertTrue(c.auditTypu("ODCHYLKA_CASU").none { it.startsWith("zdroj=FS;pasmo=OK;") })
        // první prodej po opravě audit spotřeby zapíše do DB
        c.prodej2().ok()
        assertEquals(1, c.auditTypu("ODCHYLKA_CASU").count { it.startsWith("zdroj=FS;pasmo=OK;") })
        // skutečný restart: spotřeba je v DB, potvrzení neoživne ani po novém posunu o +15 min
        c.zavri()
        val c2 = o.core()
        o.hodiny.skok(900)
        o.mereni(c2, napredS = 900, pokusId = 2, trzbaId = 2)
        c2.prodej2().verdikt(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS)
        assertEquals(1, c2.auditTypu("ODCHYLKA_CASU").count { it.startsWith("zdroj=FS;pasmo=OK;") })
    }

    /** bz 1: nové potvrzení maže čekající audit spotřeby starého (starý detail `pasmo=OK` by šel za nové potvrzení). */
    @Test
    fun poPotvrzeniMazeCekajiciSpotrebuStarehoPotvrzeni() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.mereni(c, napredS = 900)
        val n = c.prodej2().verdikt(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS)
        c.prodej.potvrdCasTelefonu(assertNotNull(n.potvrzeni)).ok()
        o.hodiny.skok(-900)
        c.hlidaniCasu.prepocitej()
        assertTrue(c.hlidaniCasu.mamCekajiciSpotrebu())
        o.hodiny.skok(900) // zpět +15 min bez prodeje
        c.hlidaniCasu.prepocitej()
        // nové potvrzení (po commitu) čekající spotřebu starého zahodí
        val nove = PotvrzeniOdchylky(id = 999, tS = o.hodiny.cas, odchylkaMs = 900_000, spotrebovano = false)
        c.hlidaniCasu.poPotvrzeni(nove)
        assertFalse(c.hlidaniCasu.mamCekajiciSpotrebu())
        assertEquals(nove, c.hlidaniCasu.potvrzeni())
    }

    /** Token 2a s odchylkou mimo ±120 s nebo s jiným `kryje` se odmítne (nový verdikt, nic se nezapíše). */
    @Test
    fun tokenSJinouOdchylkouNeboKryjeSeOdmitne() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.mereni(c, napredS = 900)
        val t = assertNotNull(c.prodej2().verdikt(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS).potvrzeni)
        val odch = assertNotNull(t.odchylkaMs)
        val mimo = TokenPotvrzeni(t.ted, t.duvod, t.prostredi, odch + 130_000, t.kryje)
        c.prodej.potvrdCasTelefonu(mimo).verdikt(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS)
        val jinyKryje = setOf(DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM)
        val kryje = TokenPotvrzeni(t.ted, t.duvod, t.prostredi, odch, jinyKryje)
        c.prodej.potvrdCasTelefonu(kryje).verdikt(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS)
        assertTrue(c.udalosti().none { it.contains("potvrzeno;") })
        // v toleranci (−119 s) se potvrdí
        c.prodej.potvrdCasTelefonu(TokenPotvrzeni(t.ted, t.duvod, t.prostredi, odch - 119_000, t.kryje)).ok()
        assertEquals(1, c.udalosti().count { it.contains("potvrzeno;duvod=ODCHYLKA_OD_FS") })
    }

    /** Jeden PIN pokryje 2a i pravidlo 3 (snímek idT/idC): hodiny zpět o hodinu za poslední tržbu. */
    @Test
    fun jedenPinPokryje2aIPravidlo3() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        c.prodej2().ok() // tržba v čase T
        o.hodiny.skok(-3_600) // hodiny o hodinu zpět: pravidlo 3 i odchylka od FS (FS je o hodinu napřed)
        o.mereni(c, napredS = -3_600)
        val n = c.prodej2().verdikt(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS)
        assertEquals(setOf(DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM), n.kryje)
        c.prodej.potvrdCasTelefonu(assertNotNull(n.potvrzeni)).ok()
        c.prodej2().ok() // žádné další potvrzení pravidla 3
        assertEquals(1, c.udalosti().count { it.contains("potvrzeno;") })
    }

    /** Spotřeba potvrzení se zapíše vynuceně, i když by anti-flap audit pásma potlačil (H1b). */
    @Test
    fun spotrebaVT5ZapisAuditBezAntiFlapu() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        fun okAudity() = c.auditTypu("ODCHYLKA_CASU").count { it.startsWith("zdroj=FS;pasmo=OK;") }
        o.mereni(c, napredS = 900)
        val p1 = assertIs<ProdejVysledek.NeverohodnyCas>(c.prodej2())
        c.prodej.potvrdCasTelefonu(assertNotNull(p1.potvrzeni)).ok()
        o.hodiny.skok(-900)
        o.mereni(c, napredS = 0, pokusId = 2, trzbaId = 2)
        assertEquals(1, okAudity())
        o.hodiny.skok(900)
        o.mereni(c, napredS = 900, pokusId = 3, trzbaId = 3)
        val p2 = assertIs<ProdejVysledek.NeverohodnyCas>(c.prodej2())
        c.prodej.potvrdCasTelefonu(assertNotNull(p2.potvrzeni)).ok()
        // v téže hodině (mono se nehnulo) by anti-flap druhý audit OK potlačil; nespotřebované potvrzení ho vynutí
        o.hodiny.skok(-900)
        o.mereni(c, napredS = 0, pokusId = 4, trzbaId = 4)
        assertEquals(2, okAudity())
        // znovu +900 bez nového potvrzení → blokace
        o.hodiny.skok(900)
        c.prodej2().verdikt(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS)
    }

    @Test
    fun pravidlo2aNeblokujeVolbuZ() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.mereni(c, napredS = 900)
        c.prodej2().verdikt(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS)
        // `hodinyVolby` rozhoduje jen podle nepotvrditelných pravidel: odchylka od FS volbu Z neblokuje
        val duvod = withContext(c.zapis.dispatcher) {
            c.zapis.zapisovaTransakce { with(c.prideleniCisla) { hodinyVolby(c.ted(), null, emptyList(), null) } }
        }
        assertNull(duvod)
    }

    @Test
    fun potvrzeniPlatiNejvys24h() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.mereni(c, napredS = 900)
        val n = c.prodej2().verdikt(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS)
        c.prodej.potvrdCasTelefonu(assertNotNull(n.potvrzeni)).ok()
        // hodiny i FS jdou dál o 24 h + 1 s (kotva je mladší než 24 h díky novému měření)
        o.hodiny.posun(86_401)
        o.mereni(c, napredS = 900, pokusId = 2, trzbaId = 2)
        c.prodej2().verdikt(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS)
    }

    @Test
    fun hodinyDozaduZaPotvrzeniNeplati() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.mereni(c, napredS = 900)
        val n = c.prodej2().verdikt(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS)
        c.prodej.potvrdCasTelefonu(assertNotNull(n.potvrzeni)).ok()
        // ted < t_P (posun dozadu o 5 s při stejné odchylce vůči FS: zdánlivě +895 s) → potvrzení neplatí
        o.hodiny.skok(-5)
        c.prodej2().verdikt(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS)
    }

    @Test
    fun pasmoVarovaniNeblokujeAMaVarovani() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.mereni(c, napredS = 300)
        assertEquals(PasmoCasu.VAROVANI, c.cas.value.pasmo)
        assertFalse(c.cas.value.blokujeProdej)
        val t = c.prodej2().ok()
        assertTrue(t.varovani.any { it is VarovaniProdeje.OdchylkaCasu }, "${t.varovani}")
    }

    @Test
    fun pasmoOkBezVarovani() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.mereni(c, napredS = 30)
        assertEquals(PasmoCasu.OK, c.cas.value.pasmo)
        assertTrue(c.prodej2().ok().varovani.none { it is VarovaniProdeje.OdchylkaCasu })
    }

    @Test
    fun blokaceZapisujeAuditJednouZa10MinPodleMono() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.mereni(c, napredS = 900)
        c.prodej2().verdikt(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS)
        // posun `ted` rate-limit neobejde (limit je v monotónních hodinách): monotonic se nehýbe
        o.hodiny.skok(7_200)
        c.prodej2().verdikt(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS)
        c.prodej2().verdikt(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS)
        assertEquals(1, c.auditTypu("NEVEROHODNY_CAS").size)
        // po 10 min monotónního času se zapíše znovu
        o.hodiny.monotonic += 600_000
        o.hodiny.cas += 600
        c.prodej2().verdikt(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS)
        assertEquals(2, c.auditTypu("NEVEROHODNY_CAS").size)
    }

    @Test
    fun jenOverovaniAbezPriznakuSpankuNeblokuje() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.mereni(c, napredS = 900)
        // PR 7 příznak vypne extrapolaci: stav drží pásmo posledního měření, `zivy = false`, bez blokace
        o.hodiny.monotonicVcetneSpanku = false
        c.hlidaniCasu.prepocitej()
        val s = c.cas.value
        assertFalse(s.zivy)
        assertEquals(PasmoCasu.KRITICKE, s.pasmo)
        assertFalse(s.blokujeProdej)
        c.prodej2().ok()
    }

    @Test
    fun produkceAPlaygroundBlokujiStejne() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core(EetEnvironment.PRODUKCE)
        o.mereni(c, napredS = 900, podpis = true)
        c.prodej2().verdikt(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS)
    }

    @Test
    fun tokenZJinehoDuvoduNeplati() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        c.prodej2().ok()
        o.hodiny.cas -= 86_400 // pravidlo 3
        val n3 = c.prodej2().verdikt(DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM)
        o.hodiny.cas += 86_400
        o.mereni(c, napredS = 900)
        // token pravidla 3 nepotvrdí 2a (jiný důvod): vrátí nový verdikt 2a s novým tokenem, nic se nezapíše
        val v = c.prodej.potvrdCasTelefonu(assertNotNull(n3.potvrzeni)).verdikt(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS)
        assertNotNull(v.potvrzeni)
        assertTrue(c.udalosti().none { it.contains("potvrzeno;") })
    }
}
