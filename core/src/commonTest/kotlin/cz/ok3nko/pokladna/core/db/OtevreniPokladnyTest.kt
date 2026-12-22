package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.SqlDriver
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.Zalozeni
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.platform.ERR_SEC_INTERACTION_NOT_ALLOWED
import cz.ok3nko.pokladna.core.platform.Trezor
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** `PokladnaCore.otevri` (docs/22 kap. 3, 5, 11 `OtevreniPokladnyTest`, `DostupnostTest`). */
class OtevreniPokladnyTest {
    private val pg = SouborDb(EetEnvironment.PLAYGROUND)
    private val prod = SouborDb(EetEnvironment.PRODUKCE)

    @Test
    fun playgroundZalozi() = sCore { adresar ->
        val c = Otevirac(adresar).ok()
        assertEquals(ZdraviDb.OK, c.zdravi.value)
        assertEquals(RezimDb.PLNY, c.rezim)
        assertEquals(emptyList(), c.upozorneni.value)
        c.zapis.zapis { udalostQueries.zapsat(1, TypUdalosti.MIGRACE, null) }
        assertTrue(platforma.existuje(cesta(adresar, pg.nazev)))
    }

    /** PRODUKCE `NEZAKLADAT`: `Chybi`, žádný soubor nevznikl (krok 6). */
    @Test
    fun produkceSeNezalozi() = sCore { adresar ->
        val r = Otevirac(adresar).otevri(EetEnvironment.PRODUKCE, zalozeni = Zalozeni.NEZAKLADAT)
        assertEquals(OtevreniVysledek.Chybi(emptyList(), false), r)
        assertEquals(emptySet(), platforma.vypis(adresar))
    }

    @Test
    fun prazdnySouborJeChybi() = sCore { adresar ->
        platforma.zapis(cesta(adresar, prod.nazev), ByteArray(0))
        val r = Otevirac(adresar).otevri(EetEnvironment.PRODUKCE, zalozeni = Zalozeni.NEZAKLADAT)
        assertEquals(OtevreniVysledek.Chybi(emptyList(), true), r)
        assertEquals(setOf(prod.nazev), platforma.vypis(adresar))
    }

    /** Platná hlavička, `user_version = 0`, prázdné schéma + `NEZAKLADAT` → `Chybi(…, true)`, nic nezaloženo (op S3). */
    @Test
    fun nulovaVerzeSeNezalozi() = sCore { adresar ->
        val p = parametry(EetEnvironment.PRODUKCE)
        val selze = object : CitaciSprava(ZalozeniDb(p)) {
            override fun zaloz(driver: SqlDriver) = throw IllegalStateException("pád při zakládání")
        }
        runCatching { otevriDb(platforma.tovarna(adresar), p.soubor, selze) }
        assertEquals(0L, userVersionZHlavicky(platforma.cti(cesta(adresar, prod.nazev))))
        val r = Otevirac(adresar).otevri(EetEnvironment.PRODUKCE, zalozeni = Zalozeni.NEZAKLADAT)
        assertEquals(OtevreniVysledek.Chybi(emptyList(), true), r)
        assertEquals(0L, userVersionZHlavicky(platforma.cti(cesta(adresar, prod.nazev))))
        assertIs<OtevreniVysledek.Ok>(Otevirac(adresar).otevri(EetEnvironment.PRODUKCE, zalozeni = Zalozeni.ZALOZIT))
    }

    /** Registr: tatáž zdravá instance; jiný režim → `NesouladRezimu` ([Q2 A]); po `zavri` nová instance. */
    @Test
    fun registrAZavreni() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c1 = o.ok()
        assertSame(c1, o.ok())
        assertEquals(OtevreniVysledek.NesouladRezimu(RezimDb.PLNY), o.otevri(rezim = RezimDb.JEN_OVERENI))
        c1.zavri()
        c1.zavri() // idempotentní
        assertEquals(ZdraviDb.ZAVRENA, c1.zdravi.value)
        assertFailsWith<DbZavrenaException> { c1.zapis.zapis { udalostQueries.zapsat(1, TypUdalosti.MIGRACE, null) } }
        val c2 = o.ok()
        assertNotSame(c1, c2)
        assertEquals(1L, c2.db.dbInfoQueries.nacist().executeAsList().size.toLong())
    }

    /** Soubor playgroundu pod jménem produkce s nižší verzí: `NesouladProstredi` před migrací – bez snímku a zápisu (op V5). */
    @Test
    fun nesouladProstrediPredMigraci() = sCore { adresar ->
        vAdresari { jinde ->
            pripravDb(jinde)
            platforma.zapis(cesta(adresar, prod.nazev), platforma.cti(cesta(jinde, pg.nazev)))
        }
        val pred = platforma.cti(cesta(adresar, prod.nazev))
        val r = Otevirac(adresar).otevri(
            EetEnvironment.PRODUKCE,
            haky = HakyOtevreni(verze = FALESNA_VERZE, migrace = { _, _, _ ->
                error("ne")
            }),
        )
        assertEquals(OtevreniVysledek.NesouladProstredi(EetEnvironment.PLAYGROUND), r)
        assertContentEquals(pred, platforma.cti(cesta(adresar, prod.nazev)))
        assertTrue(platforma.vypis(adresar).none { "pred-migraci" in it }, "vznikl snímek")
    }

    @Test
    fun nesouladRezimuZDbPredMigraci() = sCore { adresar ->
        pripravDb(adresar, rezim = RezimDb.JEN_OVERENI)
        val pred = platforma.cti(cesta(adresar, pg.nazev))
        val haky = HakyOtevreni(verze = FALESNA_VERZE, migrace = { _, _, _ -> error("ne") })
        val r = Otevirac(adresar).otevri(haky = haky)
        assertEquals(OtevreniVysledek.NesouladRezimu(RezimDb.JEN_OVERENI), r)
        assertContentEquals(pred, platforma.cti(cesta(adresar, pg.nazev)))
        assertTrue(platforma.vypis(adresar).none { "pred-migraci" in it })
    }

    /** Smazaný řádek `db_info` → `Poskozena` (cizí nebo poškozený soubor), odloženo bajtově shodné. */
    @Test
    fun bezDbInfoJePoskozena() = sCore { adresar ->
        pripravDb(adresar) { t ->
            t.sql("DROP TRIGGER db_info_nemazat")
            t.sql("DELETE FROM db_info")
        }
        val pred = otiskyAdresare(adresar)
        val r = assertIs<OtevreniVysledek.Poskozena>(Otevirac(adresar).otevri())
        assertTrue(r.odlozeniDokonceno)
        overNicSeNesmazalo(pred, otiskyAdresare(adresar))
        assertFalse(platforma.existuje(cesta(adresar, pg.nazev)))
    }

    /** Trezor −25308 → `NedostupnaDoOdemceni`, výpis i bajty beze změny. */
    @Test
    fun trezorPredOdemcenim() = sCore { adresar ->
        pripravDb(adresar)
        val vypis = platforma.vypis(adresar)
        val pred = platforma.cti(cesta(adresar, pg.nazev))
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nedostupny(ERR_SEC_INTERACTION_NOT_ALLOWED)
        assertEquals(OtevreniVysledek.NedostupnaDoOdemceni, o.otevri())
        assertEquals(vypis, platforma.vypis(adresar))
        assertContentEquals(pred, platforma.cti(cesta(adresar, pg.nazev)))
        // jiný kód trezoru krok 1 nezastaví (detekce v 2c)
        o.trezor.znacka = Trezor.Nedostupny(-34018)
        assertIs<OtevreniVysledek.Ok>(o.otevri())
    }

    /** Symlink místo `.db` nebo adresáře → I/O (iOS podle [Q9]); nikdy `Chybi` ani odložení. */
    @Test
    fun symlinkJeChybaIo() = sCore { adresar ->
        pripravDb(adresar)
        platforma.symlink(cesta(adresar, prod.nazev), cesta(adresar, pg.nazev))
        val o = Otevirac(adresar)
        assertEquals(
            OtevreniVysledek.ChybaIo(10),
            o.otevri(EetEnvironment.PRODUKCE, zalozeni = Zalozeni.NEZAKLADAT, chranena = true),
        )
        val ocekavano = if (platforma.nazev == "iOS") {
            OtevreniVysledek.NedostupnaDoOdemceni
        } else {
            OtevreniVysledek.ChybaIo(10)
        }
        assertEquals(ocekavano, o.otevri(EetEnvironment.PRODUKCE, zalozeni = Zalozeni.NEZAKLADAT, chranena = null))
        platforma.mkdir(cesta(adresar, "jinde"))
        platforma.symlink(cesta(adresar, "jinde/odkaz"), adresar)
        assertEquals(OtevreniVysledek.ChybaIo(10), Otevirac(cesta(adresar, "jinde/odkaz")).otevri(chranena = true))
        assertTrue(platforma.existuje(cesta(adresar, pg.nazev)))
    }

    /** Neexistující adresář se založí (krok 1b). */
    @Test
    fun adresarSeZalozi() = sCore { adresar ->
        val c = Otevirac(cesta(adresar, "pokladna")).ok()
        assertEquals(ZdraviDb.OK, c.zdravi.value)
        assertTrue(platforma.existuje(cesta(cesta(adresar, "pokladna"), pg.nazev)))
    }

    /** Zámek záznamu není reentrantní (op N9). */
    @Test
    fun zamekNeniReentrantni() = sCore { _ ->
        val z = Zaznam("x")
        assertFailsWith<IllegalStateException> { z.zamkni { z.zamkni { } } }
        assertEquals(1, z.zamkni { 1 })
        // op N6: vnoření A → B → A se pozná (prvek kontextu drží množinu klíčů); A → B samo projde
        val b = Zaznam("y")
        assertFailsWith<IllegalStateException> { z.zamkni { b.zamkni { z.zamkni { } } } }
        assertEquals(2, z.zamkni { b.zamkni { 2 } })
    }

    /** Souběžná otevření a zavírání: jedna instance, bez use-after-close. */
    @Test
    fun soubezneOtevreniAZavreni() = sCore { adresar ->
        val o = Otevirac(adresar)
        val instance = coroutineScope { (1..8).map { async { o.ok() } }.awaitAll() }
        assertTrue(instance.all { it === instance[0] })
        coroutineScope {
            listOf(async { instance[0].zavri() }, async { o.ok() }, async { o.ok().zavri() }).awaitAll()
        }
        val c = o.ok()
        c.zapis.zapis { udalostQueries.zapsat(1, TypUdalosti.MIGRACE, null) }
    }
}
