package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.pripravDb
import cz.ok3nko.pokladna.core.db.sCore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** Starší záloha nesmí v `zaloha.posledni` přepsat novější (např. pozdě potvrzené sdílení; docs/41 kap. 4.3). */
class ZalohaPosledniPoradiTest {
    private val otisk1 = "a".repeat(64)
    private val otisk2 = "b".repeat(64)

    private fun info(cas: Long, otisk: String) = InfoZalohy("pokladna_TEST_zaloha_20261219_1805_v1.zip", cas, otisk, 7)

    private suspend fun cz.ok3nko.pokladna.core.PokladnaCore.posledni() =
        assertIs<ZalohaVysledek.Ok<PrehledZalohy>>(zaloha.posledni()).hodnota.posledni

    @Test
    fun starsiZalohaNepreprisenovejsi() = sCore { adresar ->
        pripravDb(adresar) { it.pokladna() }
        val c = Otevirac(adresar).ok()
        assertIs<ZalohaVysledek.Ok<Unit>>(c.zaloha.potvrdSdilenou(info(200, otisk2)))
        // záloha z dřívějšího snímku se potvrdí později (dvě zařízení toku, pozdní „Ano“)
        assertIs<ZalohaVysledek.Ok<Unit>>(c.zaloha.potvrdSdilenou(info(100, otisk1)))
        val p = c.posledni()
        assertEquals(200L, p?.vytvoreno)
        assertEquals(otisk2, p?.otisk)
    }

    @Test
    fun novejsiPrepiseStarsiATentyzSnimekZmeniPotvrzeni() = sCore { adresar ->
        pripravDb(adresar) { it.pokladna() }
        val c = Otevirac(adresar).ok()
        assertIs<ZalohaVysledek.Ok<Unit>>(c.zaloha.potvrdSdilenou(info(100, otisk1)))
        assertIs<ZalohaVysledek.Ok<Unit>>(c.zaloha.potvrdSdilenou(info(200, otisk2)))
        assertEquals(200L, c.posledni()?.vytvoreno)
        // tentýž snímek: potvrzení se aktualizuje
        assertIs<ZalohaVysledek.Ok<Unit>>(c.zaloha.potvrdSdilenou(info(200, otisk2)))
        assertEquals(PotvrzeniZalohy.SDILENO, c.posledni()?.potvrzeni)
    }
}
