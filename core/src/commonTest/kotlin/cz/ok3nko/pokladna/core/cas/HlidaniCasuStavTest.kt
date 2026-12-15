package cz.ok3nko.pokladna.core.cas

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.cesta
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.ok
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.platform.FakeHodiny
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** docs/29 kap. 2–3, 7, 8, 13: spánek, restart, podpis, prostředí, signály z tržeb, `StavCasu`, souběh. */
class HlidaniCasuStavTest {
    private suspend fun cz.ok3nko.pokladna.core.PokladnaCore.prodej2() = prodej.prodejHotove(listOf(pol()), h(4_500))

    // ---------------------------------------------------------------- spánek (kap. 2.3)

    @Test
    fun spanekSPocitajicimiHodinamiBezeZmeny() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.mereni(c, napredS = 30)
        o.hodiny.spanek(8 * 3_600)
        c.hlidaniCasu.prepocitej()
        val s = c.cas.value
        assertTrue(s.zivy)
        assertEquals(PasmoCasu.OK, s.pasmo)
        assertEquals(30L, s.odchylkaS)
        // další měření po spánku nic nehlásí
        o.mereni(c, napredS = 30, pokusId = 2, trzbaId = 2)
        assertTrue(c.auditTypu("ODCHYLKA_CASU").none { it.contains("mono=NESPOLEHLIVE") })
        assertTrue(c.cas.value.zivy)
    }

    @Test
    fun spanekSeStojicimiHodinamiVypneKotvuAJednouAuditu() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.mereni(c, napredS = 30)
        // příznak „true“, ale hodiny spánek nepočítají (chyba platformy): monotonic stojí, reálný čas jde o 8 h
        o.hodiny.spanek(8 * 3_600, monoPocita = false)
        o.mereni(c, napredS = 30, pokusId = 2, trzbaId = 2)
        val s = c.cas.value
        assertFalse(s.zivy) // `zivy = false` do restartu procesu
        assertEquals(1, c.auditTypu("ODCHYLKA_CASU").count { it.startsWith("zdroj=FS;mono=NESPOLEHLIVE;rozdil=") })
        // další měření audit neopakuje a 2a je vypnuto: ani odchylka 900 s neblokuje
        o.hodiny.skok(870)
        o.mereni(c, napredS = 900, pokusId = 3, trzbaId = 3)
        assertEquals(1, c.auditTypu("ODCHYLKA_CASU").count { it.contains("mono=NESPOLEHLIVE") })
        assertFalse(c.cas.value.blokujeProdej)
        c.prodej2().ok()
    }

    @Test
    fun zmenaTedMeziMerenimiKontroluNeovlivni() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.mereni(c, napredS = 30)
        o.hodiny.posun(100)
        o.hodiny.skok(3_600) // obsluha přestavila hodiny: FS šel o 100 s dál, `ted` o 3 700 s
        o.mereni(c, napredS = 3_630, pokusId = 2, trzbaId = 2)
        assertTrue(c.auditTypu("ODCHYLKA_CASU").none { it.contains("mono=NESPOLEHLIVE") })
        assertTrue(c.cas.value.zivy)
    }

    // ---------------------------------------------------------------- skok hodin, restart

    @Test
    fun skokHodinPoPrepocitejCasAOpravaHned() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.mereni(c, napredS = 0)
        assertEquals(PasmoCasu.OK, c.cas.value.pasmo)
        o.hodiny.skok(900) // obsluha přestavila hodiny o +15 min
        c.hlidaniCasu.prepocitej()
        assertEquals(PasmoCasu.KRITICKE, c.cas.value.pasmo)
        assertTrue(c.cas.value.blokujeProdej)
        // i v prodeji bez dalšího měření
        assertIs<ProdejVysledek.NeverohodnyCas>(c.prodej2())
        o.hodiny.skok(-900) // oprava → OK hned, bez nové odpovědi
        c.hlidaniCasu.prepocitej()
        assertEquals(PasmoCasu.OK, c.cas.value.pasmo)
        assertFalse(c.cas.value.blokujeProdej)
        c.prodej2().ok()
    }

    @Test
    fun restartProcesuJeNeovereno() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.mereni(c, napredS = 900)
        assertTrue(c.cas.value.blokujeProdej)
        c.zavri()
        val c2 = o.core()
        assertEquals(StavCasu.NEOVERENO, c2.cas.value)
        c2.prodej2().ok() // bez kotvy žádná blokace (zbytkové riziko kap. 2.5)
    }

    @Test
    fun prePocetBezKotvyNicNedela() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        c.prepocitejCas()
        assertEquals(StavCasu.NEOVERENO, c.cas.value)
    }

    // ---------------------------------------------------------------- podpis a prostředí (kap. 1.5, 8)

    @Test
    fun produkceBezOvereneHoPodpisuMereniZahodi() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core(EetEnvironment.PRODUKCE)
        for (podpis in listOf(null, false)) {
            val z = o.mereni(c, napredS = 900, podpis = podpis)
            assertEquals(DuvodZahozeni.PODPIS, assertIs<Mereni.Zahozene>(z.mereni).duvod)
            assertNull(z.odchylkaPokusuS)
            assertFalse(z.ulozitCasFs)
        }
        assertEquals(PasmoCasu.NEOVERENO, c.cas.value.pasmo)
        c.prodej2().ok() // 2a bez kotvy neplatí
        // s ověřeným podpisem se měří
        val z = o.mereni(c, napredS = 10, podpis = true)
        assertIs<Mereni.Platne>(z.mereni)
        assertTrue(z.ulozitCasFs) // |o| + n ≤ 300 s
        assertEquals(PasmoCasu.OK, c.cas.value.pasmo)
        c.stavRady.dokonci()
    }

    @Test
    fun playgroundPodpisNevyzaduje() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        val z = o.mereni(c, napredS = 10, podpis = null)
        assertIs<Mereni.Platne>(z.mereni)
        assertFalse(z.ulozitCasFs) // casFs jen PRODUKCE
    }

    @Test
    fun prijetiJinehoProstrediSeZahodiAStavyJsouOddelene() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core(EetEnvironment.PRODUKCE)
        val z = o.mereni(c, napredS = 900, prostredi = EetEnvironment.PLAYGROUND)
        assertEquals(DuvodZahozeni.PROSTREDI, assertIs<Mereni.Zahozene>(z.mereni).duvod)
        assertEquals(StavCasu.NEOVERENO, c.cas.value)
        // druhá instance (PG) má vlastní stav a nic z produkční nevidí
        val o2 = Otevirac(cesta(a, "pg").also { platforma.mkdir(it) }, FakeHodiny())
        val pg = o2.core()
        o2.mereni(pg, napredS = 30)
        assertEquals(PasmoCasu.OK, pg.cas.value.pasmo)
        assertEquals(StavCasu.NEOVERENO, c.cas.value)
    }

    // ---------------------------------------------------------------- signály z tržeb (kap. 7)

    @Test
    fun signalTrzbyHranice120A121Sekund() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.mereni(c, napredS = 0, datTrzby = o.hodiny.cas + 120)
        assertTrue(c.auditTypu("ODCHYLKA_CASU").none { it.startsWith("zdroj=TRZBA") })
        assertNull(c.cas.value.trzbaNapredS)
        o.mereni(c, napredS = 0, datTrzby = o.hodiny.cas + 121, pokusId = 2, trzbaId = 2)
        assertEquals(listOf("zdroj=TRZBA;pokus=2;napred=121"), c.auditTypu("ODCHYLKA_CASU").filter { "TRZBA" in it })
        assertEquals(121L, c.cas.value.trzbaNapredS)
    }

    @Test
    fun signalTrzbyJeNejvyse1xZaHodinuPodleMonoAPlatiIProOpakovani() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.mereni(c, napredS = 0, datTrzby = o.hodiny.cas + 500, prvni = false, datPrij = o.hodiny.cas)
        o.mereni(c, napredS = 0, datTrzby = o.hodiny.cas + 500, prvni = false, datPrij = o.hodiny.cas, pokusId = 2)
        // `ted` posunutý o den limit neobejde (mono se nehýbe)
        o.hodiny.skok(86_400)
        o.mereni(c, napredS = 0, datTrzby = o.hodiny.cas + 500, prvni = false, datPrij = o.hodiny.cas, pokusId = 3)
        assertEquals(1, c.auditTypu("ODCHYLKA_CASU").count { it.startsWith("zdroj=TRZBA") })
        o.hodiny.monotonic += 3_600_000
        o.mereni(c, napredS = 0, datTrzby = o.hodiny.cas + 500, prvni = false, datPrij = o.hodiny.cas, pokusId = 4)
        assertEquals(2, c.auditTypu("ODCHYLKA_CASU").count { it.startsWith("zdroj=TRZBA") })
    }

    @Test
    fun varovani4A5SeSbiraji() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.mereni(c, napredS = 0, varovani = setOf(1, 4))
        assertEquals(setOf(4), c.cas.value.varovaniFs)
        o.mereni(c, napredS = 0, varovani = setOf(5, 7), pokusId = 2)
        assertEquals(setOf(4, 5), c.cas.value.varovaniFs)
    }

    // ---------------------------------------------------------------- audit pásma (kap. 5.2)

    @Test
    fun auditPasmaZmenaAntiFlapAKritickeVzdy() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        fun pasma() = c.auditTypu("ODCHYLKA_CASU").filter { it.startsWith("zdroj=FS;pasmo=") }
            .map { it.removePrefix("zdroj=FS;pasmo=").substringBefore(';') }
        o.mereni(c, napredS = 10) // OK bez předchozího auditu → bez záznamu
        assertEquals(emptyList(), pasma())
        o.hodiny.skok(300)
        o.mereni(c, napredS = 310, pokusId = 2) // VAROVANI
        assertEquals(listOf("VAROVANI"), pasma())
        o.hodiny.skok(-300)
        o.mereni(c, napredS = 10, pokusId = 3) // zpět OK: P ≠ A, ale VAROVANI→OK je první audit OK v běhu
        assertEquals(listOf("VAROVANI", "OK"), pasma())
        o.hodiny.skok(300)
        o.mereni(c, napredS = 310, pokusId = 4) // znovu VAROVANI do hodiny: anti-flap
        assertEquals(listOf("VAROVANI", "OK"), pasma())
        o.hodiny.skok(600)
        o.mereni(c, napredS = 910, pokusId = 5) // KRITICKE vždy
        assertEquals(listOf("VAROVANI", "OK", "KRITICKE"), pasma())
    }

    @Test
    fun pripominka24hPodleMono() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        fun pasma() = c.auditTypu("ODCHYLKA_CASU").count { it.startsWith("zdroj=FS;pasmo=KRITICKE") }
        o.mereni(c, napredS = 900)
        assertEquals(1, pasma())
        // stejné pásmo: první měření po startu se nepřipomíná, ani do 24 h, ani posunem `ted`
        o.hodiny.skok(86_400)
        o.hodiny.skok(-86_400)
        o.hodiny.posun(100)
        o.mereni(c, napredS = 900, pokusId = 2)
        assertEquals(1, pasma())
        o.hodiny.posun(86_400)
        o.mereni(c, napredS = 900, pokusId = 3)
        assertEquals(2, pasma())
    }

    @Test
    fun zahozeniTriKratPoSobeAudit() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core(EetEnvironment.PRODUKCE)
        fun zahozeno() = c.auditTypu("ODCHYLKA_CASU").filter { it.startsWith("zdroj=FS;zahozeno=") }
        o.mereni(c, napredS = 0, podpis = null)
        o.mereni(c, napredS = 0, podpis = null, pokusId = 2)
        assertEquals(emptyList(), zahozeno())
        // opakování se nepočítá a řadu nepřeruší
        o.mereni(c, napredS = 0, prvni = false, pokusId = 3)
        o.mereni(c, napredS = 0, podpis = null, pokusId = 4)
        assertEquals(listOf("zdroj=FS;zahozeno=PODPIS;pocet=3"), zahozeno())
        // další zahození téhož důvodu do 24 h audit neopakuje
        o.mereni(c, napredS = 0, podpis = null, pokusId = 5)
        assertEquals(1, zahozeno().size)
    }

    // ---------------------------------------------------------------- StavCasu a blokujeProdej

    @Test
    fun blokujeProdejOdpovidaVerdiktu2aProVsechnaPasma() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        var napred = 0L
        for (cil in listOf(0L, 100L, 119L, 121L, 300L, 599L, 601L, 602L, 1_000L)) {
            o.hodiny.skok(cil - napred)
            napred = cil
            o.mereni(c, napredS = cil, pokusId = cil + 1, trzbaId = cil + 1)
            val s = c.cas.value
            val ocekavano = cil >= 602 // |o| − n = cil·1000 − 1000 > 600 000
            assertEquals(ocekavano, s.blokujeProdej, "napřed $cil")
            val v = c.prodej2()
            assertEquals(ocekavano, v is ProdejVysledek.NeverohodnyCas, "napřed $cil: $v")
            if (ocekavano) {
                assertEquals(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS, (v as ProdejVysledek.NeverohodnyCas).duvod)
            }
        }
    }

    // ---------------------------------------------------------------- souběh (kap. 3.2)

    @Test
    fun poZapisuAktualizujePametDrivNezSeVrati() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.mereni(c, napredS = 0)
        o.hodiny.posun(10)
        o.mereni(c, napredS = 0, pokusId = 2, trzbaId = 2)
        // `StavCasu` po návratu z prvního i druhého poZapisu už odpovídá novějšímu měření
        assertEquals(PasmoCasu.OK, c.cas.value.pasmo)
        assertEquals(0L, c.cas.value.odchylkaS)
    }

    @Test
    fun soubehMereniPrepoctuAProdejeZustaneKonzistentni() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.mereni(c, napredS = 0)
        o.hodiny.monotonic += 1_000 // hodiny jsou pozdě za všemi měřeními níže (kotva z budoucna by nedávala odhad)
        val mono0 = o.hodiny.monotonic - 500
        withContext(Dispatchers.Default) {
            val ulohy = (1..6).map { i ->
                async {
                    when (i % 3) {
                        0 -> c.prijmiT5(
                            prijeti(
                                prostredi = EetEnvironment.PLAYGROUND,
                                datPrij = o.hodiny.cas,
                                tedOdeslani = o.hodiny.cas,
                                monoOdeslani = mono0 + i,
                                pokusId = i.toLong() + 10,
                                trzbaId = i.toLong() + 10,
                            ),
                        )

                        1 -> {
                            c.prepocitejCas()
                            null
                        }

                        else -> c.prodej2()
                    }
                }
            }
            ulohy.awaitAll()
        }
        c.hlidaniCasu.prepocitej()
        val s = c.cas.value
        // kotva je z nejnovějšího měření (nejvyšší mono) a stav odpovídá jednomu snímku
        assertEquals(PasmoCasu.OK, s.pasmo)
        assertEquals(0L, s.odchylkaS)
        assertTrue(s.zivy)
    }
}
