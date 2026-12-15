package cz.ok3nko.pokladna.core.predvolby

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.db.BranaDb
import cz.ok3nko.pokladna.core.db.Odkladani
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.ZapisDb
import cz.ok3nko.pokladna.core.db.otevriDb
import cz.ok3nko.pokladna.core.db.parametry
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.zmenyTabulek
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.PredvolbaId
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Předvolby nad DB (docs/35 kap. 4): CRUD, archivace, limit, validace, pořadí a souběh. */
class PredvolbyDbTest {
    private val uklid = mutableListOf<() -> Unit>()

    @AfterTest
    fun zavri() {
        uklid.asReversed().forEach { it() }
        uklid.clear()
    }

    private class Prostredi(val t: TestDb, val brana: BranaDb, val predvolby: PredvolbyDb)

    private fun otevri(rezim: RezimDb = RezimDb.PLNY): Prostredi {
        val adresar = platforma.novyAdresar()
        val d = otevriDb(platforma.tovarna(adresar), parametry(EetEnvironment.PLAYGROUND))
        uklid += {
            d.close()
            platforma.smaz(adresar)
        }
        val t = TestDb(d, EetEnvironment.PLAYGROUND)
        val brana = BranaDb(Odkladani(platforma.uloziste(adresar).upravy, parametry().soubor, { 0 }))
        val zapis = ZapisDb(d, t.db, { }, brana)
        val predvolby = PredvolbyDb(zapis, t.db.predvolbaQueries, brana, rezim, d.zmenyTabulek("predvolba"), { t.cas })
        return Prostredi(t, brana, predvolby)
    }

    private fun nova(nazev: String = "Káva", cena: Long = 4_500) = NovaPredvolba(nazev, Halere(cena))

    private fun <T> PredvolbyVysledek<T>.ok(): T = assertIs<PredvolbyVysledek.Ok<T>>(this, "$this").hodnota

    private suspend fun Prostredi.nazvy() = predvolby.vsechny().ok().map { it.nazev }

    @Test
    fun pridaniUlozOrezanyNazevCenuAPoradi() = runTest {
        val p = otevri().predvolby
        val a = p.pridej(nova("  Káva  ", 4_500)).ok()
        val b = p.pridej(nova("Čaj", 3_000)).ok()
        assertEquals("Káva", a.nazev)
        assertEquals(Halere(4_500), a.cena)
        assertTrue(a.aktivni)
        assertEquals(listOf(0, 1), listOf(a.poradi, b.poradi))
        assertEquals(listOf("Káva", "Čaj"), p.vsechny().ok().map { it.nazev })
    }

    @Test
    fun aktivniFlowVydaSeznamPoZmene() = runTest {
        val p = otevri().predvolby
        assertEquals(emptyList(), p.aktivni.first())
        p.pridej(nova("Káva")).ok()
        assertEquals(listOf("Káva"), p.aktivni.first { it.isNotEmpty() }.map { it.nazev })
        p.pridej(nova("Čaj")).ok()
        assertEquals(listOf("Káva", "Čaj"), p.aktivni.first { it.size == 2 }.map { it.nazev })
    }

    @Test
    fun upravaMeniJenAktivniAHistoriiNemeni() = runTest {
        val o = otevri()
        val p = o.predvolby
        val a = p.pridej(nova("Káva", 4_500)).ok()
        val trzba = o.t.trzba()
        o.t.polozka(trzba, predvolbaId = a.id.hodnota)
        val upravena = p.uprav(a.id, nova("Káva velká", 5_500)).ok()
        assertEquals("Káva velká", upravena.nazev)
        assertEquals(Halere(5_500), upravena.cena)
        assertEquals(0, upravena.poradi, "úprava pořadí nemění")
        // položka tržby nese snímek: název a cena zůstaly, vazba také
        assertEquals(listOf("Káva|5000|${a.id.hodnota}"), o.t.d.let { d ->
            d.executeQuery(
                null,
                "SELECT nazev, cena_jednotkova, predvolba_id FROM polozka",
                { c ->
                    val v = mutableListOf<String>()
                    while (c.next().value) v += "${c.getString(0)}|${c.getLong(1)}|${c.getLong(2)}"
                    app.cash.sqldelight.db.QueryResult.Value(v)
                },
                0,
            ).value
        })
        p.archivuj(a.id).ok()
        assertEquals(PredvolbyVysledek.Neexistuje, p.uprav(a.id, nova("X")))
        assertEquals(PredvolbyVysledek.Neexistuje, p.uprav(PredvolbaId(999), nova("X")))
    }

    @Test
    fun archivaceObnovaAIdempotence() = runTest {
        val o = otevri()
        val p = o.predvolby
        val a = p.pridej(nova("A")).ok()
        val b = p.pridej(nova("B")).ok()
        p.archivuj(a.id).ok()
        p.archivuj(a.id).ok() // idempotentní
        assertEquals(listOf("B"), p.aktivni.first().map { it.nazev })
        assertEquals(listOf("B", "A"), o.nazvy(), "archivované jsou za aktivními")
        assertEquals(PredvolbyVysledek.Neexistuje, p.archivuj(PredvolbaId(999)))
        p.obnov(a.id).ok()
        p.obnov(a.id).ok() // idempotentní
        assertEquals(listOf("B", "A"), p.aktivni.first().map { it.nazev }, "obnovená na konci aktivních")
        assertEquals(PredvolbyVysledek.Neexistuje, p.obnov(PredvolbaId(999)))
        assertTrue(p.vsechny().ok().all { it.aktivni })
        assertEquals(setOf(a.id, b.id), p.vsechny().ok().map { it.id }.toSet())
    }

    @Test
    fun pouzitaPredvolbaSeNemaze() = runTest {
        val o = otevri()
        val a = o.predvolby.pridej(nova()).ok()
        o.t.polozka(o.t.trzba(), predvolbaId = a.id.hodnota)
        o.t.odmitneSql("nelze smazat", "DELETE FROM predvolba WHERE id = ${a.id.hodnota}", "predvolba")
    }

    @Test
    fun limit200Aktivnich() = runTest {
        val p = otevri().predvolby
        val prvni = p.pridej(nova("P0")).ok()
        repeat(Predvolby.MAX_AKTIVNICH - 1) { p.pridej(nova("P${it + 1}")).ok() }
        assertEquals(PredvolbyVysledek.PrilisMnoho, p.pridej(nova("navic")))
        p.archivuj(prvni.id).ok()
        val nova = p.pridej(nova("navic")).ok()
        assertEquals(PredvolbyVysledek.PrilisMnoho, p.obnov(prvni.id), "obnova nad limit")
        p.archivuj(nova.id).ok()
        p.obnov(prvni.id).ok()
        assertEquals(Predvolby.MAX_AKTIVNICH, p.aktivni.first().size)
    }

    @Test
    fun soubehPridaniNepreleziLimitANezdvojiPoradi() = runTest {
        val p = otevri().predvolby
        repeat(Predvolby.MAX_AKTIVNICH - 5) { p.pridej(nova("P$it")).ok() }
        val vysledky = (1..12).map { i -> async { p.pridej(nova("S$i")) } }.awaitAll()
        assertEquals(5, vysledky.count { it is PredvolbyVysledek.Ok })
        assertEquals(7, vysledky.count { it == PredvolbyVysledek.PrilisMnoho })
        val poradi = p.aktivni.first().map { it.poradi }
        assertEquals(Predvolby.MAX_AKTIVNICH, poradi.size)
        assertEquals((0 until Predvolby.MAX_AKTIVNICH).toList(), poradi, "pořadí souvislé bez duplicit")
    }

    @Test
    fun neplatnyVstup() = runTest {
        val p = otevri().predvolby
        for (nazev in listOf("", "   ", "a".repeat(101), "a\u0000b", "řádek\nřádek", "x‎y", "Zaokrouhlení", " Spropitné ")) {
            assertEquals(PredvolbyVysledek.NeplatnyVstup(listOf("nazev")), p.pridej(nova(nazev)), "název ${nazev.length}")
        }
        for (cena in listOf(0L, -1L, 10_000_000_000L, Long.MIN_VALUE, Long.MAX_VALUE)) {
            assertEquals(PredvolbyVysledek.NeplatnyVstup(listOf("cena")), p.pridej(nova(cena = cena)), "cena $cena")
        }
        assertEquals(PredvolbyVysledek.NeplatnyVstup(listOf("nazev", "cena")), p.pridej(nova("", 0)))
        val a = p.pridej(nova()).ok()
        assertEquals(PredvolbyVysledek.NeplatnyVstup(listOf("cena")), p.uprav(a.id, nova(cena = 0)))
        assertEquals("a".repeat(100), p.pridej(nova("a".repeat(100), 9_999_999_999)).ok().nazev)
        assertEquals(1, p.vsechny().ok().count { it.nazev == "Káva" }, "neplatné vstupy nic nezapsaly")
    }

    @Test
    fun seraditAZachovaneNechtene() = runTest {
        val p = otevri().predvolby
        val a = p.pridej(nova("A")).ok().id
        val b = p.pridej(nova("B")).ok().id
        val c = p.pridej(nova("C")).ok().id
        p.serad(listOf(c, a, b)).ok()
        assertEquals(listOf("C", "A", "B"), p.aktivni.first().map { it.nazev })
        // seznam neúplný (mezitím vznikla další předvolba): zbylé za ním v dosavadním pořadí
        p.serad(listOf(b)).ok()
        assertEquals(listOf("B", "C", "A"), p.aktivni.first().map { it.nazev })
        assertEquals(listOf(0, 1, 2), p.aktivni.first().map { it.poradi })
    }

    @Test
    fun seraditNeplatnyVstup() = runTest {
        val o = otevri()
        val p = o.predvolby
        val a = p.pridej(nova("A")).ok().id
        val b = p.pridej(nova("B")).ok().id
        p.archivuj(b).ok()
        val neplatne = PredvolbyVysledek.NeplatnyVstup(listOf("poradi"))
        assertEquals(neplatne, p.serad(listOf(a, a)))
        assertEquals(neplatne, p.serad(listOf(PredvolbaId(999))))
        assertEquals(neplatne, p.serad(listOf(b)), "archivovaná se neřadí")
        assertEquals(neplatne, p.serad((1L..201L).map(::PredvolbaId)))
        assertEquals(listOf("A"), p.aktivni.first().map { it.nazev })
    }

    @Test
    fun vycerpaniRozsahuPoradiPrecisluje() = runTest {
        val o = otevri()
        val p = o.predvolby
        val a = p.pridej(nova("A")).ok()
        val b = p.pridej(nova("B")).ok()
        val c = p.pridej(nova("C")).ok()
        o.t.sql("UPDATE predvolba SET poradi = 5 WHERE id = ${b.id.hodnota}")
        o.t.sql("UPDATE predvolba SET poradi = 9999 WHERE id = ${c.id.hodnota}")
        val d = p.pridej(nova("D")).ok()
        assertEquals(listOf("A", "B", "C", "D"), p.aktivni.first().map { it.nazev })
        assertEquals(listOf(0, 1, 2, 3), p.aktivni.first().map { it.poradi })
        assertEquals(a.id, p.aktivni.first().first().id)
        assertEquals(3, d.poradi)
    }

    @Test
    fun jenOvereniNicNemeni() = runTest {
        val o = otevri(RezimDb.JEN_OVERENI)
        assertEquals(PredvolbyVysledek.JenOvereni, o.predvolby.pridej(nova()))
        assertEquals(PredvolbyVysledek.JenOvereni, o.predvolby.archivuj(PredvolbaId(1)))
        assertEquals(0L, o.t.pocet("predvolba"))
    }

    @Test
    fun zavrenaDbVraciDbNedostupna() = runTest {
        val o = otevri()
        val a = o.predvolby.pridej(nova()).ok()
        o.brana.zavri()
        val ocekavane = PredvolbyVysledek.DbNedostupna(ZdraviDb.ZAVRENA)
        assertEquals(ocekavane, o.predvolby.pridej(nova("B")))
        assertEquals(ocekavane, o.predvolby.vsechny())
        assertEquals(ocekavane, o.predvolby.archivuj(a.id))
    }

    @Test
    fun schemaNedovoliSmazatNeboZmenitId() = runTest {
        val o = otevri()
        val a = o.predvolby.pridej(nova()).ok()
        o.t.odmitneSql("id predvolby je nemenne", "UPDATE predvolba SET id = 99 WHERE id = ${a.id.hodnota}", "predvolba")
    }
}
