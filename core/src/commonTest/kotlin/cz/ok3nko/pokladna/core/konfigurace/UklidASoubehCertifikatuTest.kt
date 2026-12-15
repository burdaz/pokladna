package cz.ok3nko.pokladna.core.konfigurace

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.SouborDb
import cz.ok3nko.pokladna.core.db.cesta
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** Úklid klíčů [C8 A] a zámek importu (docs/31 kap. 5.2 krok 7, 5.1, 8.3). */
class UklidASoubehCertifikatuTest {

    /** Neaktivní řádky fixture: prošlý (platny_do < tedRef) a neprošlý; vrací jejich aliasy. */
    private fun cz.ok3nko.pokladna.core.PokladnaCore.neaktivni(): Pair<String, String> {
        val t = t()
        val prosly = t.aliasProstredi()
        val platny = t.aliasProstredi()
        t.vlozCertifikat(t.certifikatRadek(prosly) + ("platny_do" to "1750000000"))
        t.vlozCertifikat(t.certifikatRadek(platny))
        return prosly to platny
    }

    /** Neaktivní neprošlý zůstane, prošlý se smaže; aktivní a právě zapsaný nikdy. */
    @Test
    fun uklidJenProslychNeaktivnich() = sCore { adresar ->
        val c = Otevirac(adresar).ok()
        val (prosly, platny) = c.neaktivni()
        val k = FakeSpravaKlicu()
        assertIs<ImportVysledek.Aktivovan>(c.spravaCertifikatu(k).importuj(PG_A))
        assertEquals(listOf(prosly), k.smazane)
        assertEquals(false, platny in k.smazane)
    }

    /** Review po merge PR 6 (op 6): háček (jen `scope.launch`) proběhne před úklidem klíčů (I/O úložiště). */
    @Test
    fun hacekPredUklidem() = sCore { adresar ->
        val c = Otevirac(adresar).ok()
        val (prosly, _) = c.neaktivni()
        val k = FakeSpravaKlicu()
        val smazanoPriHacku = mutableListOf<Int>()
        c.poAktivaciCertifikatu = PoAktivaciCertifikatu { smazanoPriHacku += k.smazane.size }
        assertIs<ImportVysledek.Aktivovan>(c.spravaCertifikatu(k).importuj(PG_A))
        assertEquals(listOf(0), smazanoPriHacku)
        assertEquals(listOf(prosly), k.smazane)
    }

    /** Aliasy zapsané v tomto běhu se nemažou ani prošlé. */
    @Test
    fun uklidNesmazeZapsaneVTomtoBehu() = sCore { adresar ->
        val c = Otevirac(adresar).ok()
        val (prosly, _) = c.neaktivni()
        val k = FakeSpravaKlicu()
        k.zapsane += prosly
        assertIs<ImportVysledek.Aktivovan>(c.spravaCertifikatu(k).importuj(PG_A))
        assertEquals(emptyList(), k.smazane)
    }

    /** S nevyřešenými odloženými DB se nemaže nic. */
    @Test
    fun uklidSOdlozenymiDbNic() = sCore { adresar ->
        val c = Otevirac(adresar).ok()
        c.neaktivni()
        platforma.zapis(
            cesta(adresar, SouborDb(EetEnvironment.PLAYGROUND).odlozeny(1_700_000_000, 1).nazev),
            byteArrayOf(1),
        )
        val k = FakeSpravaKlicu()
        assertIs<ImportVysledek.Aktivovan>(c.spravaCertifikatu(k).importuj(PG_A))
        assertEquals(emptyList(), k.smazane)
    }

    /** Zámek na DB: dvě instance správy a souběžné importy se serializují (nejvýš jeden `uloz` najednou). */
    @Test
    fun soubezneImportySeSerializuji() = sCore { adresar ->
        val c = Otevirac(adresar).ok()
        val k = FakeSpravaKlicu()
        k.cekaniMs = 150
        val (ra, rb) = realne {
            coroutineScope {
                val a = async(Dispatchers.Default) { c.spravaCertifikatu(k).importuj(PG_A) }
                val b = async(Dispatchers.Default) { c.spravaCertifikatu(k).importuj(PG_B) }
                a.await() to b.await()
            }
        }
        assertEquals(ZmenaCertifikatu.NOVY, assertIs<ImportVysledek.Aktivovan>(ra).zmena)
        assertEquals(ZmenaCertifikatu.NOVY, assertIs<ImportVysledek.Aktivovan>(rb).zmena)
        assertEquals(2, k.pocetUlozeni)
        assertEquals(1, k.maxSoubezne)
        assertEquals(2L, c.pocetCertifikatu())
    }
}
