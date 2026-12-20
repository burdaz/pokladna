package cz.ok3nko.pokladna.jadro

import cz.ok3nko.pokladna.core.zaloha.InfoZalohy
import cz.ok3nko.pokladna.core.zaloha.ZalohaVysledek
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotSame
import kotlin.test.assertSame

/** docs/45 kap. 3.7: ve zkoušce záloha není, žádná její operace se nesmí provést (nestačí skrýt tlačítko). */
class ZkusebniZalohaTest {
    private val info = InfoZalohy("zaloha.zip", 1L, "otisk", 1L)

    @Test
    fun zadnaOperaceNicNedela() = runTest {
        assertEquals(ZalohaVysledek.Nepodporovano, ZkusebniZaloha.posledni())
        assertEquals(ZalohaVysledek.Nepodporovano, ZkusebniZaloha.vytvor())
        assertEquals(ZalohaVysledek.Nepodporovano, ZkusebniZaloha.zkontrolujUlozenou(info, ByteArray(1)))
        assertEquals(ZalohaVysledek.Nepodporovano, ZkusebniZaloha.potvrdSdilenou(info))
        ZkusebniZaloha.uklid()
    }

    /** Výběr v `JadroCore`: ve zkoušce náhrady, jinak skutečné objekty (stejná instance). */
    @Test
    fun vyberFrontyAZalohyPodleRezimu() {
        val skutecnaFronta = ZkusebniFronta() // libovolná jiná instance `EetFronta`
        val skutecnaZaloha = FakeZaloha()
        assertIs<ZkusebniFronta>(frontaProUi(zkusebni = true, skutecna = skutecnaFronta))
        assertNotSame(skutecnaFronta, frontaProUi(zkusebni = true, skutecna = skutecnaFronta))
        assertSame(skutecnaFronta, frontaProUi(zkusebni = false, skutecna = skutecnaFronta))
        assertSame(ZkusebniZaloha, zalohaProUi(zkusebni = true, skutecna = skutecnaZaloha))
        assertSame(skutecnaZaloha, zalohaProUi(zkusebni = false, skutecna = skutecnaZaloha))
    }
}
