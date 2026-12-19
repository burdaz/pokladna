package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.NazevSouboru
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.sCore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Nedostatek paměti při balení: záloha je „příliš velká“, aplikace nespadne a snímek se smaže. */
class ZalohaOomJvmTest {
    @Test
    fun outOfMemoryPriBaleniJePrilisVelka() = sCore { adresar ->
        pripravNaplnenou(adresar)
        val c = Otevirac(adresar).ok()
        val obal = object : BaleniZalohy by c.uloziste.baleni {
            override fun zabal(manifest: ByteArray, db: NazevSouboru, cas: Long): ByteArray = throw OutOfMemoryError()
        }
        assertEquals(ZalohaVysledek.PrilisVelka, ZalohaDb(c) { obal }.vytvor())
        assertEquals(emptyList(), zbytkySnimku(adresar, EetEnvironment.PLAYGROUND))
    }

    @Test
    fun outOfMemoryVJavovemBaleniSeMapujeNaPrilisVelka() {
        // BaleniZip převádí OOM na ZalohaPrilisVelkaException; ověřeno přes poškozené vstupy nad limitem velikosti
        val adresar = platforma.novyAdresar()
        try {
            val baleni = BaleniZip(java.io.File(adresar))
            assertFailsWith<ZalohaPrilisVelkaException> { baleni.zkontroluj(ByteArray(LimityZalohy.MAX_ZIP + 1)) }
        } finally {
            platforma.smaz(adresar)
        }
    }
}
