package cz.ok3nko.pokladna.jadro

import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.PredvolbaId
import cz.ok3nko.pokladna.core.predvolby.NovaPredvolba
import cz.ok3nko.pokladna.core.predvolby.Predvolba
import cz.ok3nko.pokladna.core.predvolby.Predvolby
import cz.ok3nko.pokladna.core.predvolby.PredvolbyVysledek
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** Mapování adaptéru [PredvolbyPristupCore] na `core.predvolby` (`Predvolba` z jádra nejde vyrobit, jen ID a vstup). */
class PredvolbyPristupCoreTest {
    private class ZaznamCore : Predvolby {
        var vysledek: PredvolbyVysledek<Nothing> = PredvolbyVysledek.Neexistuje
        val vstupy = mutableListOf<Any>()

        override val aktivni: Flow<List<Predvolba>> = emptyFlow()

        override suspend fun vsechny(): PredvolbyVysledek<List<Predvolba>> = PredvolbyVysledek.Ok(emptyList())

        override suspend fun pridej(p: NovaPredvolba): PredvolbyVysledek<Predvolba> {
            vstupy += p
            return vysledek
        }

        override suspend fun uprav(id: PredvolbaId, p: NovaPredvolba): PredvolbyVysledek<Predvolba> {
            vstupy += id
            vstupy += p
            return vysledek
        }

        override suspend fun archivuj(id: PredvolbaId): PredvolbyVysledek<Unit> {
            vstupy += id
            return PredvolbyVysledek.Ok(Unit)
        }

        override suspend fun obnov(id: PredvolbaId): PredvolbyVysledek<Unit> {
            vstupy += id
            return PredvolbyVysledek.PrilisMnoho
        }

        override suspend fun serad(poradi: List<PredvolbaId>): PredvolbyVysledek<Unit> {
            vstupy.add(poradi)
            return PredvolbyVysledek.Ok(Unit)
        }
    }

    @Test
    fun pridejPredaNazevACenuAVysledekPropusti() = runTest {
        val core = ZaznamCore().apply { vysledek = PredvolbyVysledek.NeplatnyVstup(listOf("nazev", "cena")) }
        val v = PredvolbyPristupCore(core).pridej("Med", Halere(18_000))
        assertEquals(listOf<Any>(NovaPredvolba("Med", Halere(18_000))), core.vstupy)
        assertEquals(PredvolbyVysledek.NeplatnyVstup(listOf("nazev", "cena")), v)
    }

    @Test
    fun upravPredaIdNazevACenu() = runTest {
        val core = ZaznamCore().apply { vysledek = PredvolbyVysledek.DbNedostupna(ZdraviDb.POSKOZENA) }
        val v = PredvolbyPristupCore(core).uprav(7, "Čaj", Halere(8_000))
        assertEquals(listOf<Any>(PredvolbaId(7), NovaPredvolba("Čaj", Halere(8_000))), core.vstupy)
        assertIs<PredvolbyVysledek.DbNedostupna>(v)
    }

    @Test
    fun archivujObnovAseradPredajiPrevedenaId() = runTest {
        val core = ZaznamCore()
        val p = PredvolbyPristupCore(core)
        assertEquals(PredvolbyVysledek.Ok(Unit), p.archivuj(3))
        assertEquals(PredvolbyVysledek.PrilisMnoho, p.obnov(4))
        assertEquals(PredvolbyVysledek.Ok(Unit), p.serad(listOf(2, 1, 3)))
        assertEquals(
            listOf<Any>(PredvolbaId(3), PredvolbaId(4), listOf(PredvolbaId(2), PredvolbaId(1), PredvolbaId(3))),
            core.vstupy,
        )
    }

    @Test
    fun vsechnyPrazdnyVysledekJeOkSPrazdnymSeznamem() = runTest {
        assertEquals(PredvolbyVysledek.Ok(emptyList<PredvolbaRadek>()), PredvolbyPristupCore(ZaznamCore()).vsechny())
    }
}
