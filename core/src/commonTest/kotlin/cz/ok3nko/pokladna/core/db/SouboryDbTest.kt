package cz.ok3nko.pokladna.core.db

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Typované chyby souborů (docs/22 kap. 1 nálezy 1 a 2, kap. 12 krok 2). */
class SouboryDbTest {
    private val p = parametry()
    private val nazev = p.soubor.nazev

    @Test
    fun neexistujiciSouborJeNull() = vAdresari { adresar ->
        assertNull(platforma.tovarna(adresar).soubory.velikost(nazev))
    }

    /** Symbolický odkaz místo `.db` → výjimka (lstat), ne velikost cíle ani `null`; předkontrola totéž. */
    @Test
    fun symlinkMistoDbJeChyba() = vAdresari { adresar ->
        platforma.zapis(cesta(adresar, "cil.db"), ByteArray(4096))
        platforma.symlink(cesta(adresar, nazev), cesta(adresar, "cil.db"))
        val f = platforma.tovarna(adresar)
        val e = assertFailsWith<ChybaSouboruException> { f.soubory.velikost(nazev) }
        assertEquals(ChybaSouboruException.KOD_SYMLINK, e.kod)
        assertFalse(e.pristup)
        assertFailsWith<ChybaSouboruException> { PredkontrolaDb.proved(f.soubory, p.soubor, 1) }
        // ani odkaz na neexistující cíl není „neexistuje“
        platforma.symlink(cesta(adresar, "$nazev-wal"), cesta(adresar, "nikde"))
        assertFailsWith<ChybaSouboruException> { f.soubory.velikost("$nazev-wal") }
    }

    /**
     * Nepřístupný adresář DB → výjimka s příznakem přístupu, nikdy `null` (= `Chybi`, op S10).
     * iOS dříve: `fileExistsAtPath == false` → `null`.
     */
    @Test
    fun nepristupnyAdresarNeniChybi() = vAdresari { adresar ->
        val pod = cesta(adresar, "pod")
        platforma.mkdir(pod)
        platforma.zapis(cesta(pod, nazev), ByteArray(4096))
        platforma.chmod(pod, 0)
        try {
            val e = assertFailsWith<ChybaSouboruException> { platforma.tovarna(pod).soubory.velikost(nazev) }
            assertTrue(e.pristup, "čekána chyba přístupu: ${e.domena} ${e.kod}")
        } finally {
            platforma.chmod(pod, 0x1C0)
        }
    }

    /** Zpráva ani `toString` výjimky neobsahuje cestu (B7) a nemá `cause`. */
    @Test
    fun chybaBezCesty() = vAdresari { adresar ->
        platforma.symlink(cesta(adresar, nazev), cesta(adresar, "cil.db"))
        val e = assertFailsWith<ChybaSouboruException> { platforma.tovarna(adresar).soubory.velikost(nazev) }
        assertNull(e.cause)
        assertFalse(e.toString().contains(adresar), e.toString())
    }
}
