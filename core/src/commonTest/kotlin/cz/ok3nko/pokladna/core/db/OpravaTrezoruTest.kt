package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OpravaTrezoru
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.platform.KOD_TREZOR_VADNY
import cz.ok3nko.pokladna.core.platform.KOD_VYJIMKA_TREZORU
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.prodej.DuvodBlokaceProdeje
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.rada.StavRadyTrezor
import cz.ok3nko.pokladna.core.zarizeni.StavZnacky
import cz.ok3nko.pokladna.core.zarizeni.VysledekKroku7
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

/**
 * docs/32 kap. 3.4, 11.2: `PokladnaCore.opravTrezor` – opětovné čtení pod zámkem, `NeniCo` pro jiné kódy a PG,
 * audit s výsledkem i při selhání, `op=OPRAVA` se nepočítá do K5; další prodej načte trezor znovu.
 */
class OpravaTrezoruTest {
    private val vadny = Trezor.Nedostupny(KOD_TREZOR_VADNY)

    private suspend fun Otevirac.produkce() = prodejni(EetEnvironment.PRODUKCE) { t -> t.trzba(porad = t.cislo(z = 1)) }

    @Test
    fun opravaOdlozisouborAProdejNacteTrezorZnovu() = sCore { a ->
        val o = Otevirac(a)
        val c = o.produkce()
        o.trezor.stavyVysledek = vadny
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok() // prodej běží i s vadným trezorem (K5 až po 72 h)
        assertTrue(c.udalosti().contains("TREZOR_NEDOSTUPNY|op=STAVY;kod=$KOD_TREZOR_VADNY"))
        val cteniPred = o.trezor.cteniStavu
        assertEquals(OpravaTrezoru.Ok, c.opravTrezor())
        assertEquals(1, o.trezor.odlozeno)
        assertTrue(c.udalosti().contains("TREZOR_NEDOSTUPNY|op=OPRAVA;kod=$KOD_TREZOR_VADNY;vysledek=OK"))
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        assertTrue(o.trezor.cteniStavu > cteniPred, "další prodej načte trezor znovu")
        // podruhé už není co opravovat (nová čtení nejsou vadná)
        assertEquals(OpravaTrezoru.NeniCo, c.opravTrezor())
        assertEquals(1, o.trezor.odlozeno)
    }

    @Test
    fun selhaniOdlozeniSeAuditujeSVysledkem() = sCore { a ->
        val o = Otevirac(a)
        val c = o.produkce()
        o.trezor.stavyVysledek = vadny
        o.trezor.odlozitUspeje = false
        assertEquals(OpravaTrezoru.Selhalo(KOD_TREZOR_VADNY), c.opravTrezor())
        assertTrue(c.udalosti().contains("TREZOR_NEDOSTUPNY|op=OPRAVA;kod=$KOD_TREZOR_VADNY;vysledek=SELHALO"))
        // i opakovaná oprava se auditují (každá je výslovná akce obsluhy)
        assertEquals(OpravaTrezoru.Selhalo(KOD_TREZOR_VADNY), c.opravTrezor())
        assertEquals(2, c.udalosti().count { it.startsWith("TREZOR_NEDOSTUPNY|op=OPRAVA;") })
    }

    @Test
    fun neniCoProJineKodyAPlayground() = sCore { a ->
        val o = Otevirac(a)
        val c = o.produkce()
        // jiný kód než KOD_TREZOR_VADNY
        o.trezor.stavyVysledek = Trezor.Nedostupny(-7)
        assertEquals(OpravaTrezoru.NeniCo, c.opravTrezor())
        // čitelný trezor
        o.trezor.stavyVysledek = null
        assertEquals(OpravaTrezoru.NeniCo, c.opravTrezor())
        assertEquals(0, o.trezor.odlozeno)
        assertEquals(0, c.udalosti().count { it.contains("op=OPRAVA") })
    }

    /** PLAYGROUND: i s vadným trezorem `NeniCo` a trezor se nevolá. */
    @Test
    fun playgroundNeniCo() = sCore { a ->
        val o = Otevirac(a)
        val pg = o.prodejni(EetEnvironment.PLAYGROUND)
        o.trezor.stavyVysledek = vadny
        val cteni = o.trezor.cteniStavu
        assertEquals(OpravaTrezoru.NeniCo, pg.opravTrezor())
        assertEquals(cteni, o.trezor.cteniStavu)
        assertEquals(0, o.trezor.odlozeno)
    }

    /** K5 počítá podle prefixu operace: opravy (`op=OPRAVA`) mezi chyby čtení (`op=STAVY`) nepatří. */
    @Test
    fun k5NepocitaOpravu() = sCore { a ->
        val o = Otevirac(a)
        val c = o.produkce()
        o.trezor.stavyVysledek = vadny
        o.trezor.odlozitUspeje = false
        repeat(4) { assertEquals(OpravaTrezoru.Selhalo(KOD_TREZOR_VADNY), c.opravTrezor()) }
        val pocet = c.driver.dotazLong(
            "SELECT count(*) FROM udalost WHERE typ = '${TypUdalosti.TREZOR_NEDOSTUPNY}' AND detail LIKE 'op=STAVY;%'",
        )
        assertEquals(0L, pocet)
        o.trezor.odlozitUspeje = true
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok() // K5 neblokuje: prodej běží
    }

    /**
     * [OP-14b] Opětovné čtení, ne „poslední čtení v běhu“: trezor se v běhu načetl v pořádku a vadným se stal až
     * potom (žádné další čtení) → oprava ho přesto zjistí a odloží.
     */
    @Test
    fun opravaZnovuCteIPoUspesnemNacteni() = sCore { a ->
        val o = Otevirac(a)
        val c = o.produkce()
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok() // trezor načten v pořádku
        o.trezor.stavyVysledek = vadny
        val cteniPred = o.trezor.cteniStavu
        assertEquals(OpravaTrezoru.Ok, c.opravTrezor())
        assertEquals(cteniPred + 1, o.trezor.cteniStavu, "oprava čte trezor znovu")
        assertEquals(1, o.trezor.odlozeno)
        assertTrue(c.udalosti().contains("TREZOR_NEDOSTUPNY|op=OPRAVA;kod=$KOD_TREZOR_VADNY;vysledek=OK"))
    }

    /** Opak: poslední čtení v běhu bylo vadné, soubor je ale už platný → `NeniCo`, nic se neodloží ani nezapíše. */
    @Test
    fun posledniCteniVadneAleTrezorUzPlatny() = sCore { a ->
        val o = Otevirac(a)
        val c = o.produkce()
        o.trezor.stavyVysledek = vadny
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        assertTrue(c.udalosti().contains("TREZOR_NEDOSTUPNY|op=STAVY;kod=$KOD_TREZOR_VADNY"))
        o.trezor.stavyVysledek = null
        assertEquals(OpravaTrezoru.NeniCo, c.opravTrezor())
        assertEquals(0, o.trezor.odlozeno)
        assertEquals(0, c.udalosti().count { it.contains("op=OPRAVA") })
    }

    /**
     * K5 jen z běhu (`StavRadyTrezor.k5Cteni`; při otevření byl trezor v pořádku): prodej stojí, po opravě blokující
     * upozornění zmizí hned (ne až po restartu) a prodej běží.
     */
    @Test
    fun opravaUvolniK5ZBehu() = sCore { a ->
        val o = Otevirac(a)
        val ted = o.hodiny.cas
        val c = o.prodejni(EetEnvironment.PRODUKCE) { t ->
            t.trzba(porad = t.cislo(z = 1))
            for (i in 1..3) {
                t.db.udalostQueries.zapsat(ted - (4 - i) * DEN_S, TypUdalosti.TREZOR_NEDOSTUPNY, k5Detail)
            }
        }
        assertEquals(null, c.krok7.trezorNedostupny, "při otevření trezor v pořádku")
        o.trezor.stavyVysledek = vadny
        assertEquals(k5, c.prodej.prodejHotove(listOf(pol()), h(4_500)))
        assertTrue(c.upozorneni.value.contains(UpozorneniPriOtevreni.TrezorNedostupny(KOD_TREZOR_VADNY, true, true)))
        assertEquals(OpravaTrezoru.Ok, c.opravTrezor())
        assertTrue(c.upozorneni.value.none { it is UpozorneniPriOtevreni.TrezorNedostupny }, "${c.upozorneni.value}")
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
    }

    /**
     * **Nález (DŮLEŽITÉ, padá):** vadný soubor zjištěný už při otevření (krok 7, K5 > 72 h → `krok7.k5BlokujeCteni`).
     * Oprava soubor odloží (`Ok`), ale `krok7` se nepřepočítá – prodej dál stojí `TREZOR_DLOUHODOBE` a trvá upozornění
     * `TrezorNedostupny(-1002)` až do dalšího otevření DB. docs/32 kap. 3.4 bod 4: po opravě „další prodej načte
     * prázdný stav“ (oprava má prodej uvolnit).
     */
    @Test
    fun opravaUvolniK5ZKroku7() = sCore { a ->
        val o = Otevirac(a)
        val ted = o.hodiny.cas
        o.trezor.stavyVysledek = vadny // vadný už při otevření
        val c = o.prodejni(EetEnvironment.PRODUKCE) { t ->
            t.trzba(porad = t.cislo(z = 1))
            for (i in 1..3) {
                t.db.udalostQueries.zapsat(ted - (4 - i) * DEN_S, TypUdalosti.TREZOR_NEDOSTUPNY, k5Detail)
            }
        }
        assertTrue(c.krok7.k5BlokujeCteni, "K5 z kroku 7")
        assertEquals(k5, c.prodej.prodejHotove(listOf(pol()), h(4_500)))
        assertEquals(OpravaTrezoru.Ok, c.opravTrezor())
        assertTrue(c.udalosti().contains("TREZOR_NEDOSTUPNY|op=OPRAVA;kod=$KOD_TREZOR_VADNY;vysledek=OK"))
        realne { c.prepocetPoOprave?.join() } // přepočet kroku 7 běží asynchronně po vrácení výsledku
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        assertTrue(c.upozorneni.value.none { it is UpozorneniPriOtevreni.TrezorNedostupny }, "${c.upozorneni.value}")
        assertEquals(false, c.krok7.k5BlokujeCteni)
    }

    /** D3: po opravě se příznaky čtení z kroku 7 zahazují (`poZapisu` jinak přebírá staré K5). */
    @Test
    fun bezCteniTrezoruZahodiPriznakyCteni() {
        val k = VysledekKroku7(
            null,
            KOD_TREZOR_VADNY,
            StavZnacky.CEKA_BLOKUJE,
            uplny = false,
            dlouhodobe = true,
            k5BlokujeCteni = true,
            vyreseno = true,
        )
        val b = k.bezCteniTrezoru()
        assertEquals(null, b.trezorNedostupny)
        assertEquals(false, b.uplny, "uplny zůstává: po zapsání značky se celý krok 7 zopakuje")
        assertEquals(false, b.k5BlokujeCteni)
        assertEquals(false, b.dlouhodobe)
        assertEquals(StavZnacky.CEKA_BLOKUJE, b.znacka)
        assertTrue(b.poVyreseni, "vyřešení rozhodnutí se zachovává")
    }

    /** K5 z čtení jiného původu (značka) oprava vadného souboru nezahazuje. */
    @Test
    fun opravaNezahodiK5JinehoPuvodu() = sCore { a ->
        val o = Otevirac(a)
        val ted = o.hodiny.cas
        o.trezor.hazet = setOf("znackaInstalace") // značka nečitelná → trezorNedostupny = KOD_VYJIMKA_TREZORU
        val c = o.prodejni(EetEnvironment.PRODUKCE) { t ->
            t.trzba(porad = t.cislo(z = 1))
            for (i in 1..3) {
                t.db.udalostQueries.zapsat(
                    ted - (4 - i) * DEN_S,
                    TypUdalosti.TREZOR_NEDOSTUPNY,
                    "op=ZNACKA;kod=$KOD_VYJIMKA_TREZORU",
                )
            }
        }
        assertEquals(KOD_VYJIMKA_TREZORU, c.krok7.trezorNedostupny)
        assertTrue(c.krok7.k5BlokujeCteni, "K5 ze čtení značky")
        o.trezor.stavyVysledek = vadny
        assertEquals(OpravaTrezoru.Ok, c.opravTrezor())
        realne { c.prepocetPoOprave?.join() }
        assertTrue(c.krok7.k5BlokujeCteni, "K5 jiného původu přežije opravu souboru stavu")
        assertEquals(KOD_VYJIMKA_TREZORU, c.krok7.trezorNedostupny)
    }

    /**
     * Přejmenování proběhlo, ale zápis auditu selhal: `Selhalo`, best-effort audit v samostatné operaci a zapomenutí
     * načtení jako po `Ok` (K5 nezůstane).
     */
    @Test
    fun odlozenoBezAudituSeZotavi() = sCore { a ->
        val o = Otevirac(a)
        val c = o.produkce()
        o.trezor.stavyVysledek = vadny
        var pady = 0
        o.hodiny.padaTed = { o.trezor.odlozeno > 0 && pady++ == 0 } // selže jen INSERT v transakci po přejmenování
        assertEquals(OpravaTrezoru.Selhalo(KOD_VYJIMKA_TREZORU), c.opravTrezor())
        o.hodiny.padaTed = null
        assertEquals(1, o.trezor.odlozeno)
        assertEquals(null, c.stavRady.k5Cteni)
        val audit = "TREZOR_NEDOSTUPNY|op=OPRAVA;kod=$KOD_TREZOR_VADNY;vysledek=OK"
        assertTrue(c.udalosti().contains(audit), "best-effort audit")
        assertEquals(1, c.udalosti().count { it.contains("op=OPRAVA") })
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok() // další prodej čte trezor znovu
    }

    /** Souběh opravy se zavřením: přejmenování a audit jsou jedna zápisová operace, zavření na ni počká. */
    @OptIn(DelicateCoroutinesApi::class)
    @Test
    fun opravaSoubezneSeZavrenimMaAudit() = sCore { a ->
        val o = Otevirac(a)
        val c = o.produkce()
        o.trezor.stavyVysledek = vadny
        var zavreni: Deferred<Unit>? = null
        o.trezor.priOdlozeni = {
            zavreni = GlobalScope.async(Dispatchers.Default) { c.zavri() }
            // zavření už zavřelo bránu a čeká na rozběhnutou zápisovou operaci (aktivní čekání s limitem)
            val od = TimeSource.Monotonic.markNow()
            while (c.zdravi.value == ZdraviDb.OK && od.elapsedNow() < 3_000.milliseconds) {
                // čekání na zavření brány
            }
            assertTrue(c.zdravi.value != ZdraviDb.OK, "brána zavřena během opravy")
        }
        assertEquals(OpravaTrezoru.Ok, c.opravTrezor())
        realne { zavreni?.await() }
        assertEquals(1, o.trezor.odlozeno)
        val c2 = o.prod()
        assertTrue(c2.udalosti().contains("TREZOR_NEDOSTUPNY|op=OPRAVA;kod=$KOD_TREZOR_VADNY;vysledek=OK"))
    }

    /** `Selhalo(KOD_CASOVY_LIMIT)`: zaseklé čtení trezoru. */
    @Test
    fun opravaLimitCteni() = sCore { a ->
        val o = Otevirac(a)
        val c = o.produkce()
        c.stavRady.limitCteni = 300.milliseconds
        o.trezor.stavyVysledek = vadny
        o.trezor.priCteniStavu = { drz(1_500) }
        assertEquals(OpravaTrezoru.Selhalo(StavRadyTrezor.KOD_CASOVY_LIMIT), c.opravTrezor())
        assertEquals(0, o.trezor.odlozeno)
        assertEquals(0, c.udalosti().count { it.contains("op=OPRAVA") })
    }

    /** `Selhalo(KOD_CASOVY_LIMIT)`: zámek zápisu drží pomalý zápis stavu. */
    @Test
    fun opravaLimitZamku() = sCore { a ->
        val o = Otevirac(a)
        val c = o.produkce()
        c.stavRady.limitCteni = 300.milliseconds
        o.trezor.stavyVysledek = vadny
        o.trezor.priZapisuStavu = { drz(1_500) }
        c.stavRady.poCommitu(StavRady(ROK, 1, 5)) // rozběhne zápis, který drží zámek
        assertEquals(OpravaTrezoru.Selhalo(StavRadyTrezor.KOD_CASOVY_LIMIT), c.opravTrezor())
        assertEquals(0, o.trezor.odlozeno)
    }

    /**
     * Zastaralé čtení (rozběhnuté před opravou) se po opravě zruší a nepoužije; `cteniSelhalo` oprava nenuluje –
     * vynuluje ho až úspěšné čtení při dalším prodeji.
     */
    @Test
    fun opravaZrusiZastaraleCteniANenulujeCteniSelhalo() = sCore { a ->
        val o = Otevirac(a)
        val c = o.produkce()
        c.stavRady.limitCteni = 300.milliseconds
        var n = 0
        o.trezor.priCteniStavu = { if (n++ == 0) drz(1_500) }
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok() // čtení vyprší, prodej běží
        assertTrue(c.stavRady.cteniSelhalo)
        val stare = checkNotNull(c.stavRady.bezicimCtenim)
        o.trezor.stavyVysledek = vadny
        assertEquals(OpravaTrezoru.Ok, c.opravTrezor())
        assertTrue(stare.isCancelled, "zastaralé čtení zrušeno")
        assertEquals(null, c.stavRady.bezicimCtenim)
        assertTrue(c.stavRady.cteniSelhalo, "oprava příznak nenuluje")
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        assertEquals(false, c.stavRady.cteniSelhalo, "úspěšné čtení ho vynuluje")
    }

    /** Maxima zapsaná po opravě = paměť běhu: načtená z trezoru v běhu ∪ přidělená v běhu; nikdy DB. */
    @Test
    fun opravaZapiseNactenaIPrideleneMaximaZBehu() = sCore { a ->
        val o = Otevirac(a)
        o.trezor.stavy[EetEnvironment.PRODUKCE] = mutableListOf(StavRady(ROK, 2, 50), StavRady(STARSI, 1, 50))
        val c = o.prodejni(EetEnvironment.PRODUKCE) { t -> t.trzba(porad = t.cislo(z = 1)) }
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok() // načte trezor, přidělí (ROK, 1, 2)
        realne { c.stavRady.dokonci() }
        o.trezor.stavyVysledek = vadny
        assertEquals(OpravaTrezoru.Ok, c.opravTrezor())
        realne { c.stavRady.dokonci() }
        val v = o.trezor.stavy[EetEnvironment.PRODUKCE].orEmpty().toSet()
        assertEquals(setOf(StavRady(ROK, 2, 50), StavRady(STARSI, 1, 50), StavRady(ROK, 1, 2)), v)
    }

    /**
     * Varianta A (autor): po opravě se do nového souboru hned zapíšou maxima přidělená v TOMTO běhu, nic jen z DB.
     * DB nese i řadu minulého roku (2026), kterou běh nepřidělil – v trezoru po opravě být nesmí; další prodej
     * přidělí DB + 1.
     */
    @Test
    fun opravaZapiseMaximaZBehuNeZDb() = sCore { a ->
        val o = Otevirac(a)
        val c = o.prodejni(EetEnvironment.PRODUKCE) { t ->
            t.trzba(porad = t.cislo(rok = STARSI, z = 1))
            t.trzba(porad = t.cislo(z = 1))
        }
        val prvni = c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        assertEquals("27100000" + "02", prvni.poradCis)
        realne { c.stavRady.dokonci() }
        o.trezor.stavyVysledek = vadny
        assertEquals(OpravaTrezoru.Ok, c.opravTrezor())
        assertEquals(1, o.trezor.odlozeno)
        realne { c.stavRady.dokonci() }
        assertEquals(
            listOf(StavRady(ROK, 1, 2)),
            o.trezor.stavy[EetEnvironment.PRODUKCE]?.toList(),
            "jen běh, ne řada 2026 z DB",
        )
        val dalsi = c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        assertEquals("27100000" + "03", dalsi.poradCis, "DB + 1")
    }

    /** Oprava po zavření DB: `Selhalo`, nic se nepřejmenuje ani neauditovalo. */
    @Test
    fun opravaPoZavreniSelheBezPrejmenovani() = sCore { a ->
        val o = Otevirac(a)
        val c = o.produkce()
        o.trezor.stavyVysledek = vadny
        c.zavri()
        assertEquals(OpravaTrezoru.Selhalo(KOD_VYJIMKA_TREZORU), c.opravTrezor())
        assertEquals(0, o.trezor.odlozeno)
    }

    /** Oprava je odolná vůči zrušení volajícího: doběhne a audit se zapíše. */
    @Test
    fun opravaDobehneIPriZruseniVolajiciho() = sCore { a ->
        val o = Otevirac(a)
        val c = o.produkce()
        o.trezor.stavyVysledek = vadny
        val job = launch(start = CoroutineStart.UNDISPATCHED) { c.opravTrezor() }
        job.cancel()
        job.join()
        assertEquals(1, o.trezor.odlozeno, "přejmenování proběhlo")
        assertTrue(c.udalosti().contains("TREZOR_NEDOSTUPNY|op=OPRAVA;kod=$KOD_TREZOR_VADNY;vysledek=OK"))
    }

    /** Aktivní čekání (commonTest nemá blokující `sleep`): zaseklé čtení nebo zápis trezoru. */
    private fun drz(ms: Long) {
        val od = TimeSource.Monotonic.markNow()
        @Suppress("ControlFlowWithEmptyBody")
        while (od.elapsedNow() < ms.milliseconds) {
            // zaseklý Keychain/AndroidKeyStore
        }
    }

    private val k5 = ProdejVysledek.ZarizeniNeovereno(DuvodBlokaceProdeje.TREZOR_DLOUHODOBE)
    private val k5Detail = "op=STAVY;kod=$KOD_TREZOR_VADNY"

    private companion object {
        const val DEN_S = 86_400L
    }
}
