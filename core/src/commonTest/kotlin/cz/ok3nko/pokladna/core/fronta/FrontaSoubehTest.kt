@file:OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.db.cekejNa
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.ok
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.model.Spoustec
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * docs/28 kap. 6.1 – testy souběhu (PODMÍNKA MERGE PR 6, v3.2): invarianty (1) jediná korutina dávky, (2) stav
 * požadavků pod jedním zámkem, (3) zrušení volajícího neruší dávku ani HTTP, (4) nikdo nečeká navždy, (5) vlastní
 * limit volajícího, (6) `zavri()` ruší pokus jen po limitu.
 */
class FrontaSoubehTest {
    /** Pomalá odpověď: [uvnitr] = HTTP běží, [pust] = odpověď smí přijít. */
    private class Zavora {
        val uvnitr = CompletableDeferred<Unit>()
        val pust = CompletableDeferred<Unit>()
    }

    private fun FrontaTest.pomale(prvnich: Int = 1): Zavora {
        val z = Zavora()
        var n = 0
        odesilac.odpoved = { zp, _ ->
            if (n++ < prvnich) {
                z.uvnitr.complete(Unit)
                z.pust.await()
            }
            odesilac.prijato(zp)
        }
        return z
    }

    private suspend fun PokladnaCore.prijatych(): Long =
        pocet("SELECT count(*) FROM pokus_odeslani WHERE stav = 'PRIJATO'")

    @Test
    fun dvaSoubezneZruseniVolajiciDavkaBeziDal() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 2)
        val z = f.pomale()
        realne {
            coroutineScope {
                val v1 = launch(Dispatchers.Default) { c.fronta.zpracuj(Spoustec.RUCNE) }
                val v2 = launch(Dispatchers.Default) { c.fronta.zpracuj(Spoustec.POPREDI) }
                z.uvnitr.await()
                v1.cancelAndJoin()
                v2.cancelAndJoin()
                z.pust.complete(Unit)
            }
        }
        // pokus doběhl a zapsal se; dávka skončila mezi tržbami (nikdo nečeká) a naplánovala doslání
        cekejNa { c.prijatych() == 1L }
        cekejNa { !c.frontaImpl.pruchodBezi }
        assertEquals(listOf("POTVRZENA", "CEKA"), c.stavyTrzeb())
        assertEquals(1, f.odesilac.pocet)
        assertTrue(f.eet.planovac.plany.load().contains(1.minutes), "${f.eet.planovac.plany.load()}")
    }

    @Test
    fun novyVolajiciBehemDobehuObslouziTyzDavkovac() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 3)
        val davkovac = c.frontaImpl.davkovac
        val z = f.pomale()
        val v = realne {
            coroutineScope {
                val prvni = launch(Dispatchers.Default) { c.fronta.zpracuj(Spoustec.RUCNE) }
                z.uvnitr.await()
                prvni.cancelAndJoin()
                val druhy = async(Dispatchers.Default) { c.fronta.zpracuj(Spoustec.RUCNE) }
                z.pust.complete(Unit)
                druhy.await()
            }
        }
        assertEquals(VysledekDavky.Hotovo, v)
        assertSame(davkovac, c.frontaImpl.davkovac)
        assertTrue(davkovac!!.isActive)
        assertEquals(listOf("POTVRZENA", "POTVRZENA", "POTVRZENA"), c.stavyTrzeb())
        assertEquals(3, f.odesilac.pocet)
    }

    @Test
    fun zavriSCekajicimVolajicimNeaktivniNeCe() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        val z = f.pomale()
        val v = realne {
            coroutineScope {
                val cekajici = async(Dispatchers.Default) { c.fronta.zpracuj(Spoustec.RUCNE) }
                z.uvnitr.await()
                val zavirani = launch(Dispatchers.Default) { c.frontaImpl.zastavAPockej() }
                // nové požadavky po zastavení
                delay(300)
                assertEquals(VysledekDavky.Neaktivni(DuvodNeaktivity.ZAVRENO), c.fronta.zpracuj(Spoustec.RUCNE))
                z.pust.complete(Unit)
                zavirani.join()
                cekajici.await()
            }
        }
        // výsledek průchodu doběhl (HTTP zapsáno); čekající ho dostal, ne CancellationException
        assertTrue(v == VysledekDavky.Hotovo || v == VysledekDavky.Neaktivni(DuvodNeaktivity.ZAVRENO), "$v")
        assertEquals(1L, c.prijatych())
        assertEquals(listOf("POTVRZENA"), c.stavyTrzeb())
        assertTrue(c.frontaImpl.davkovac!!.isCompleted)
    }

    @Test
    fun bgZrusenUiCekaPruchodBezLimitu() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 2)
        val z = f.pomale()
        val v = realne {
            coroutineScope {
                val bg = launch(Dispatchers.Default) { c.fronta.zpracuj(Spoustec.POZADI, limit = 15.seconds) }
                z.uvnitr.await()
                val ui = async(Dispatchers.Default) { c.fronta.zpracuj(Spoustec.RUCNE) }
                delay(300)
                f.hodiny.monotonic += 10_000 // limit BG by na další tržbu nestačil
                bg.cancelAndJoin()
                z.pust.complete(Unit)
                ui.await()
            }
        }
        assertEquals(VysledekDavky.Hotovo, v)
        assertEquals(listOf("POTVRZENA", "POTVRZENA"), c.stavyTrzeb())
    }

    @Test
    fun uiZrusenBgCekaLimitBg() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 2)
        val z = f.pomale()
        val v = realne {
            coroutineScope {
                val ui = launch(Dispatchers.Default) { c.fronta.zpracuj(Spoustec.RUCNE) }
                z.uvnitr.await()
                val bg = async(Dispatchers.Default) { c.fronta.zpracuj(Spoustec.POZADI, limit = 15.seconds) }
                delay(300) // BG je zařazen (konec spočítán před posunem)
                f.hodiny.monotonic += 5_000 // zbývá 10 s < mezní doba opakování (10 s) + rezerva (2 s)
                ui.cancelAndJoin()
                z.pust.complete(Unit)
                bg.await()
            }
        }
        assertEquals(VysledekDavky.Limit, v)
        assertEquals(listOf("POTVRZENA", "CEKA"), c.stavyTrzeb())
    }

    @Test
    fun zruseniVolajicihoBehemHttpPokusDobehne() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        val z = f.pomale()
        realne {
            coroutineScope {
                val v = launch(Dispatchers.Default) { c.fronta.zpracuj(Spoustec.RUCNE) }
                z.uvnitr.await()
                v.cancelAndJoin()
                z.pust.complete(Unit)
            }
        }
        cekejNa { c.prijatych() == 1L }
        assertEquals(listOf("PRIJATO|||1"), c.pokusy())
    }

    @Test
    fun mrtvyDavkovacNikdoNevisi() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        val z = f.pomale()
        val v = realne {
            coroutineScope {
                val cekajici = async(Dispatchers.Default) { c.fronta.zpracuj(Spoustec.RUCNE) }
                z.uvnitr.await()
                c.frontaImpl.davkovac!!.cancelAndJoin() // zánik smyčky (cancel; Error viz níže)
                cekajici.await()
            }
        }
        assertEquals(VysledekDavky.Neaktivni(DuvodNeaktivity.CHYBA), v) // review PR 6: zánik mimo zavírání = CHYBA
        // nový požadavek nevisí
        assertEquals(
            VysledekDavky.Neaktivni(DuvodNeaktivity.CHYBA),
            realne(2.seconds) {
                c.fronta.zpracuj(Spoustec.RUCNE)
            },
        )
        cekejNa { c.fronta.stav.value.aktivni == AktivitaFronty.Neaktivni(DuvodNeaktivity.CHYBA) }
        // zrušený pokus: T9 (odesli už začalo → PRERUSENO)
        cekejNa { c.pokusy() == listOf("PRERUSENO|||1") }
    }

    @Test
    fun errorVPruchoduNeukonciSmycku() = sCore { a ->
        // review PR 6 (op 3 = bz 2): Error z enginu → Chyba, smyčka žije a další požadavek se obslouží
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        f.odesilac.odpoved = { _, _ -> throw NotImplementedError("Error z enginu") }
        val v = realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        assertEquals(VysledekDavky.Chyba("NotImplementedError"), v)
        cekejNa { c.pokusy() == listOf("PRERUSENO|||1") }
        assertTrue(c.frontaImpl.davkovac!!.isActive)
        f.odesilac.skript(prijatoPg())
        assertEquals(VysledekDavky.Hotovo, realne(5.seconds) { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("PRERUSENO|||1", "PRIJATO|||0"), c.pokusy())
    }

    @Test
    fun timeoutCancellationZPruchoduJeChybaSmyckaZije() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        f.odesilac.odpoved =
            { _, _ ->
                withTimeout(1.milliseconds) { CompletableDeferred<Unit>().await() }
                error("nedosažitelné")
            }
        val v = realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        assertIs<VysledekDavky.Chyba>(v)
        assertEquals("TimeoutCancellationException", v.typ)
        assertEquals(listOf(1.minutes), f.eet.planovac.plany.load(), "další průchod je v plánu")
        f.odesilac.odpoved = { zp, _ -> f.odesilac.prijato(zp) }
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("PRERUSENO|||1", "PRIJATO|||0"), c.pokusy())
    }

    @Test
    fun stoSoubeznychZpracujJedinecnaId() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 2)
        val v = realne(30.seconds) {
            coroutineScope {
                List(100) { i ->
                    async(Dispatchers.Default) {
                        c.fronta.zpracuj(
                            if (i % 2 ==
                                0
                            ) {
                                Spoustec.RUCNE
                            } else {
                                Spoustec.SIT
                            },
                        )
                    }
                }
                    .awaitAll()
            }
        }
        // kolize id by přepsala požadavek a jeho volající by visel (timeout)
        assertEquals(100, v.size)
        assertTrue(v.all { it == VysledekDavky.Hotovo }, "$v")
        assertEquals(2, f.odesilac.pocet)
    }

    @Test
    fun bgSLimitemAInterniPozadavekBgDostaneLimitVcas() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        val z = f.pomale()
        c.frontaImpl.zaradit(Spoustec.PRODEJ) // interní požadavek bez limitu
        realne { z.uvnitr.await() }
        val zacatek = TimeSource.Monotonic.markNow()
        val v = realne { c.fronta.zpracuj(Spoustec.POZADI, limit = 3.seconds) }
        val trvani = zacatek.elapsedNow()
        assertEquals(VysledekDavky.Limit, v)
        assertTrue(trvani < 3.seconds, "$trvani")
        assertTrue(c.frontaImpl.pruchodBezi) // průchod pro interní požadavek běží dál
        z.pust.complete(Unit)
        cekejNa { c.stavyTrzeb() == listOf("POTVRZENA") }
    }

    @Test
    fun zavriBezPruchoduOkamzite() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 0)
        val zacatek = TimeSource.Monotonic.markNow()
        realne { c.zavri() }
        assertTrue(zacatek.elapsedNow() < 3.seconds, "${zacatek.elapsedNow()}")
    }

    @Test
    fun zaraditPoZastaveniNicNevlozi() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        realne { c.frontaImpl.zastavAPockej() }
        val pred = c.frontaImpl.pruchodu
        c.frontaImpl.zaradit(Spoustec.PRODEJ)
        realne { delay(500) }
        assertEquals(pred, c.frontaImpl.pruchodu)
        assertEquals(0, f.odesilac.pocet)
        assertEquals(VysledekDavky.Neaktivni(DuvodNeaktivity.ZAVRENO), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
    }

    @Test
    fun padesatProdejuATriZpracujKazdaTrzbaJedenPrijato() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 0)
        realne(60.seconds) {
            coroutineScope {
                val prodeje =
                    List(50) { async(Dispatchers.Default) { c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok() } }
                val davky = List(3) { async(Dispatchers.Default) { c.fronta.zpracuj(Spoustec.RUCNE) } }
                prodeje.awaitAll()
                davky.awaitAll()
            }
        }
        realne(30.seconds) { c.fronta.zpracuj(Spoustec.RUCNE) }
        cekejNa(30.seconds) { c.stavyTrzeb().size == 50 && c.stavyTrzeb().all { it == "POTVRZENA" } }
        assertEquals(
            0L,
            c.pocet(
                "SELECT count(*) FROM (SELECT trzba_id FROM pokus_odeslani WHERE stav = 'PRIJATO' " +
                    "GROUP BY trzba_id HAVING count(*) != 1)",
            ),
        )
        assertEquals(50L, c.prijatych())
        assertEquals(0L, c.pocet("SELECT count(*) FROM pokus_odeslani WHERE stav = 'PROBIHA'"))
    }

    @Test
    fun prvniPokusXUklidOsirelych() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        val z = f.pomale()
        // první pokus (sledovaná úloha) drží PROBIHA; dávka mezitím uklízí osiřelé
        c.frontaImpl.odesliPrvni(cz.ok3nko.pokladna.core.model.TrzbaId(1))
        realne { z.uvnitr.await() }
        assertEquals(listOf("PROBIHA|||1"), c.pokusy())
        realne { withContext(Dispatchers.Default) { c.fronta.zpracuj(Spoustec.RUCNE) } }
        assertEquals(listOf("PROBIHA|||1"), c.pokusy()) // registrovaný pokus úklid nepřevedl
        z.pust.complete(Unit)
        cekejNa { c.pokusy() == listOf("PRIJATO|||1") }
        assertTrue(c.udalostiTypu("PRERUSENY_POKUS").isEmpty())
    }
}
