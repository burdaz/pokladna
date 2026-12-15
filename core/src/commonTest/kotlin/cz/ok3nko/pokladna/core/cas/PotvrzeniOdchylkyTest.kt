package cz.ok3nko.pokladna.core.cas

import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.ok
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.prodej.DataTrzby
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import cz.ok3nko.pokladna.core.prodej.NovaTrzba
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.prodej.TokenPotvrzeni
import kotlinx.coroutines.withContext
import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * docs/29 kap. 4.2, 4.4, 13 (`PotvrzeniOdchylkyTest`, tester): potvrzení 2a za PINem – zánik návratem k `VAROVANI`,
 * přežití restartu jen do spotřeby, `mono=NESPOLEHLIVE`, opakování nespotřebuje, hranice 24 h; stav v paměti po
 * rollbacku transakce; automatické splnění pravidel 3 a 5 kotvou v provozu.
 */
class PotvrzeniOdchylkyTest {
    private suspend fun PokladnaCore.prodej2(): ProdejVysledek<NovaTrzba> = prodej.prodejHotove(listOf(pol()), h(4_500))

    private fun ProdejVysledek<*>.verdikt(d: DuvodNeverohodnehoCasu): ProdejVysledek.NeverohodnyCas {
        val n = assertIs<ProdejVysledek.NeverohodnyCas>(this, "$this")
        assertEquals(d, n.duvod)
        return n
    }

    /** Hodiny +[napredS] → měření → blokace 2a → PIN; vrací token, kterým se potvrdilo. */
    private suspend fun Otevirac.potvrzenaOdchylka(c: PokladnaCore, napredS: Long = 900): TokenPotvrzeni {
        mereni(c, napredS = napredS)
        val t = assertNotNull(c.prodej2().verdikt(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS).potvrzeni)
        c.prodej.potvrdCasTelefonu(t).ok()
        assertTrue(c.cas.value.potvrzeno)
        return t
    }

    private fun PokladnaCore.auditPasma(p: PasmoCasu) = auditTypu("ODCHYLKA_CASU").filter {
        it.startsWith("zdroj=FS;pasmo=$p;")
    }

    // ---------------------------------------------------------------- zánik a přežití restartu

    /** Návrat hodin do `VAROVANI` (ne jen `OK`) potvrzení spotřebuje (kap. 4.2: „OK nebo VAROVANI“). */
    @Test
    fun navratKVarovaniPotvrzeniSpotrebuje() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.potvrzenaOdchylka(c)
        o.hodiny.skok(-600) // +300 s: VAROVANI
        c.hlidaniCasu.prepocitej()
        assertEquals(PasmoCasu.VAROVANI, c.cas.value.pasmo)
        assertFalse(c.cas.value.potvrzeno)
        c.prodej2().ok()
        assertEquals(1, c.auditPasma(PasmoCasu.VAROVANI).size, "${c.auditTypu("ODCHYLKA_CASU")}")
        o.hodiny.skok(600) // zpět +900 s: stejná odchylka, ale potvrzení je spotřebované
        c.hlidaniCasu.prepocitej()
        assertTrue(c.cas.value.blokujeProdej)
        assertNotNull(c.prodej2().verdikt(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS).potvrzeni)
    }

    /** Nespotřebované potvrzení je v DB a po restartu procesu platí pro tutéž odchylku dál (kap. 2.4). */
    @Test
    fun nespotrebovanePotvrzeniPrezijeRestart() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.potvrzenaOdchylka(c)
        c.zavri()
        val c2 = o.core()
        assertEquals(StavCasu.NEOVERENO, c2.cas.value) // kotva jen v paměti
        o.mereni(c2, napredS = 900, pokusId = 2, trzbaId = 2)
        val s = c2.cas.value
        assertEquals(PasmoCasu.KRITICKE, s.pasmo)
        assertTrue(s.potvrzeno)
        assertFalse(s.blokujeProdej)
        c2.prodej2().ok()
    }

    /** Spotřebované potvrzení (audit pásma `OK` v DB) po restartu neoživne. */
    @Test
    fun spotrebovanePotvrzeniPoRestartuNeplati() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.potvrzenaOdchylka(c)
        o.hodiny.skok(-900)
        c.prodej2().ok() // spotřeba: vynucený audit pásma OK
        assertEquals(1, c.auditPasma(PasmoCasu.OK).size)
        c.zavri()
        val c2 = o.core()
        o.hodiny.skok(900)
        o.mereni(c2, napredS = 900, pokusId = 2, trzbaId = 2)
        assertTrue(c2.cas.value.blokujeProdej)
        c2.prodej2().verdikt(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS)
    }

    /** `mono=NESPOLEHLIVE` po potvrzení potvrzení zneplatní – v DB, takže ani po restartu neplatí (kap. 2.3). */
    @Test
    fun monoNespolehlivePotvrzeniZneplatniIPoRestartu() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.potvrzenaOdchylka(c)
        // příznak „true“, ale monotónní hodiny spánek nepočítají: další měření kotvě neodpovídá
        o.hodiny.spanek(8 * 3_600, monoPocita = false)
        o.mereni(c, napredS = 900, pokusId = 2, trzbaId = 2)
        assertEquals(1, c.auditTypu("ODCHYLKA_CASU").count { it.startsWith("zdroj=FS;mono=NESPOLEHLIVE;") })
        assertFalse(c.cas.value.zivy)
        c.zavri()
        val c2 = o.core()
        o.mereni(c2, napredS = 900, pokusId = 3, trzbaId = 3)
        assertTrue(c2.cas.value.zivy)
        assertTrue(c2.cas.value.blokujeProdej)
        c2.prodej2().verdikt(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS)
    }

    /** Opakování (`fsNemohlVidet = false`) se správným `dat_prij` potvrzení nespotřebuje (měření se zahodí). */
    @Test
    fun opakovaniPotvrzeniNespotrebuje() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.potvrzenaOdchylka(c)
        val z = o.mereni(c, napredS = 0, prvni = false, pokusId = 2, trzbaId = 2)
        assertEquals(DuvodZahozeni.OPAKOVANI, assertIs<Mereni.Zahozene>(z.mereni).duvod)
        assertTrue(c.auditPasma(PasmoCasu.OK).isEmpty())
        assertTrue(c.cas.value.potvrzeno)
        c.prodej2().ok()
    }

    /** Platnost potvrzení je `t_P ≤ ted ≤ t_P + 86 400` včetně hrany (nové měření drží kotvu živou). */
    @Test
    fun potvrzeniPlatiPresne24hAPakUz() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.potvrzenaOdchylka(c)
        o.hodiny.posun(86_400)
        o.mereni(c, napredS = 900, pokusId = 2, trzbaId = 2)
        assertTrue(c.cas.value.potvrzeno)
        c.prodej2().ok()
        o.hodiny.posun(1)
        o.mereni(c, napredS = 900, pokusId = 3, trzbaId = 3)
        assertTrue(c.cas.value.blokujeProdej)
        c.prodej2().verdikt(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS)
    }

    /** Token 2a platí jen pro tutéž odchylku ±120 s: posun hodin mezi verdiktem a PINem o 121 s → nový token. */
    @Test
    fun tokenMimoToleranciVratiNovyVerdikt() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.mereni(c, napredS = 900)
        val t = assertNotNull(c.prodej2().verdikt(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS).potvrzeni)
        o.hodiny.skok(121)
        val n = c.prodej.potvrdCasTelefonu(t).verdikt(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS)
        assertNotNull(n.potvrzeni)
        assertTrue(c.auditTypu("NEVEROHODNY_CAS").none { it.startsWith("potvrzeno;") })
        // ±120 s ještě projde
        o.hodiny.skok(-1)
        c.prodej.potvrdCasTelefonu(t).ok()
        assertEquals(1, c.auditTypu("NEVEROHODNY_CAS").count { it.startsWith("potvrzeno;duvod=ODCHYLKA_OD_FS;") })
    }

    // ---------------------------------------------------------------- rollback a stav v paměti

    /**
     * CHYBA (tester): spotřeba potvrzení 2a se ztratí, když prodejní transakce, která zapsala vynucený audit pásma,
     * skončí rollbackem. `PrideleniCisla.predProdejem` volá `vyzvedniSpotrebu()` (paměť: `spotrebaAudit = null`)
     * a zapíše audit v transakci; výjimka později (zde `sestavData`) audit vrátí, paměť ale zůstane „zapsáno“.
     * Další transakce už nic nezapíše, DB tvrdí „nespotřebováno“ a po restartu procesu potvrzení oživne
     * (kap. 4.2: „restart potvrzení přežije jen do návratu k OK“).
     */
    @Ignore // chyba produkčního kódu: HlidaniCasuZaklad.vyzvedniSpotrebu mění paměť před commitem
    @Test
    fun spotrebaPotvrzeniSeNeztratiRollbackemProdeje() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.potvrzenaOdchylka(c)
        o.hodiny.skok(-900) // hodiny opraveny → OK, spotřeba čeká na zápis
        c.sestavData = { _, _, _, _ -> throw IllegalStateException("rollback") }
        assertIs<ProdejVysledek.Chyba>(c.prodej2())
        c.sestavData = DataTrzby::sestav
        c.prodej2().ok()
        val audity = c.auditTypu("ODCHYLKA_CASU")
        c.zavri()
        val c2 = o.core()
        o.hodiny.skok(900)
        o.mereni(c2, napredS = 900, pokusId = 2, trzbaId = 2)
        // po restartu potvrzení nesmí oživnout (s chybou: potvrzeno = true a prodej s hodinami +15 min projde)
        assertFalse(c2.cas.value.potvrzeno, "${c2.cas.value}")
        c2.prodej2().verdikt(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS)
        assertEquals(1, audity.count { it.startsWith("zdroj=FS;pasmo=OK;") }, "audit spotřeby po rollbacku: $audity")
    }

    /**
     * CHYBA (tester, „fantomové“ potvrzení): `PrideleniCisla.potvrdCas` volá `hlidaniCasu.poPotvrzeni` uvnitř
     * transakce. Když transakce nedojde ke commitu (zde výjimka po `potvrdCas`, v provozu selhání commitu), paměť
     * potvrzení drží, DB ne: `StavCasu` ukáže `potvrzeno = true`, `blokujeProdej = false`, ale prodej blokuje
     * (kontrola bere potvrzení z DB). Rozpor s kap. 3.2 (`blokujeProdej` = verdikt 2a); směr bezpečný.
     */
    @Ignore // chyba produkčního kódu: poPotvrzeni mění paměť před commitem
    @Test
    fun potvrzeniPoRollbackuNeniVPameti() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.mereni(c, napredS = 900)
        val t = assertNotNull(c.prodej2().verdikt(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS).potvrzeni)
        val r = withContext(c.zapis.dispatcher) {
            runCatching {
                c.zapis.zapisovaTransakce {
                    with(c.prideleniCisla) { potvrdCas(t) }
                    throw IllegalStateException("commit selhal")
                }
            }
        }
        assertTrue(r.isFailure)
        assertTrue(c.auditTypu("NEVEROHODNY_CAS").none { it.startsWith("potvrzeno;") }, "rollback")
        c.prodej2().verdikt(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS) // DB: nepotvrzeno → blokuje
        val s = c.cas.value
        assertFalse(s.potvrzeno, "$s")
        assertTrue(s.blokujeProdej, "$s")
    }

    // ---------------------------------------------------------------- automatické splnění 3 a 5 (O-C8)

    /**
     * Hodiny o rok napřed → PIN → tržba s rokem 2028 → oprava: živá kotva z tohoto běhu splní pravidlo 3 i 5
     * (jen vlastní čísla) najednou, každé s vlastním auditem `potvrzeno;…;zdroj=FS;pokus=<kotva>`.
     */
    @Test
    fun kotvaSplniPravidlo3I5SAuditemKazdeho() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        val rok = 365L * 86_400
        o.hodiny.skok(rok)
        o.potvrzenaOdchylka(c, napredS = rok)
        c.prodej2().ok()
        o.hodiny.skok(-rok)
        c.prodej2().ok()
        val auto = c.auditTypu("NEVEROHODNY_CAS").filter { it.contains(";zdroj=FS;") }
        assertEquals(2, auto.size, "$auto")
        for (d in listOf(DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM, DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM)) {
            val vzor = Regex("^potvrzeno;duvod=$d;ted=\\d+;idT=\\d+;idC=\\d+;zdroj=FS;pokus=1$")
            assertTrue(auto.any { vzor.matches(it) }, "$d: $auto")
        }
    }

    /** Bez příznaku `monotonicVcetneSpanku` kotva nežije a pravidlo 3 po opravě hodin chce PIN (P2 A). */
    @Test
    fun bezPriznakuSpankuAutomatickeSplneniNeni() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.potvrzenaOdchylka(c, napredS = 3_600)
        c.prodej2().ok()
        o.hodiny.monotonicVcetneSpanku = false
        o.hodiny.skok(-3_600)
        val n = c.prodej2().verdikt(DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM)
        assertNotNull(n.potvrzeni)
        assertTrue(c.auditTypu("NEVEROHODNY_CAS").none { it.contains(";zdroj=FS;") })
    }

    /** Kotva v pásmu `VAROVANI` (|o| + n > 120 s) pravidlo 3 nesplní; PIN pravidla 3 pak funguje jako dřív. */
    @Test
    fun kotvaVeVarovaniPravidlo3NesplniPinAno() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.potvrzenaOdchylka(c, napredS = 3_600)
        c.prodej2().ok()
        o.hodiny.skok(-3_600 + 200) // opraveno jen napůl: +200 s
        val n = c.prodej2().verdikt(DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM)
        c.prodej.potvrdCasTelefonu(assertNotNull(n.potvrzeni)).ok()
        c.prodej2().ok()
        assertTrue(c.auditTypu("NEVEROHODNY_CAS").none { it.contains(";zdroj=FS;") })
    }
}
