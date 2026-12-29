package cz.ok3nko.pokladna.core.db

import platform.Foundation.NSFileProtectionComplete
import platform.Foundation.NSFileProtectionCompleteUntilFirstUserAuthentication
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Ochrana souborů DB na iOS (docs/52 kap. 5.2, 5.5): CUFUA na adresář a všechny soubory DB, vyloučení adresáře ze
 * zálohy hned po prvním otevření, zpětné čtení, příznak pro sondu a helper [OchranaSouboruIos.nastavTridu].
 * Simulátor atribut třídy nevrací (`null`) – skutečnou třídu ověřuje zápis přes [OperaceOchrany] a krok 3 na iPhonu.
 */
class OchranaSouboruIosTest {
    @AfterTest
    fun reset() = OchranaSouboruIos.resetProTest()

    private val sys = OchranaSouboruIos.SystemoveOperace

    /** Záznam volání nad skutečným systémem; [trida] a [zaloha] jdou podvrhnout. */
    private class Zaznam(val trida: (String) -> Any? = { sys().trida(it) }, val zaloha: Boolean = true) :
        OperaceOchrany {
        val nastavene = mutableListOf<String>()

        override fun soubory(adresar: String) = sys().soubory(adresar)
        override fun nastavTridu(cesta: String): Boolean {
            nastavene += cesta.substringAfterLast('/')
            return sys().nastavTridu(cesta)
        }
        override fun trida(cesta: String): Any? = trida.invoke(cesta)
        override fun vylucZalohu(adresar: String) = zaloha && sys().vylucZalohu(adresar)
        override fun zalohaVyloucena(adresar: String) = if (zaloha) sys().zalohaVyloucena(adresar) else false
        override fun existuje(cesta: String) = sys().existuje(cesta)

        private companion object {
            fun sys() = OchranaSouboruIos.SystemoveOperace
        }
    }

    private fun tridaOk(t: Any?) = t == null || t == NSFileProtectionCompleteUntilFirstUserAuthentication

    @Test
    fun novyAdresarJePoPrvnimOtevreniMimoZalohu() = sCore { a ->
        val adresar = "$a/pokladna"
        assertFalse(platforma.existuje(adresar), "adresář ještě neexistuje (založí ho krok 1b)")
        val core = Otevirac(adresar).ok()
        try {
            assertEquals(true, sys.zalohaVyloucena(adresar), "vyloučeno hned po prvním otevření")
            assertTrue(tridaOk(sys.trida(adresar)))
            val soubory = sys.soubory(adresar)
            assertTrue(soubory.any { it.endsWith(".db") }, "$soubory")
            assertTrue(soubory.any { it.endsWith("-wal") }, "$soubory")
            for (n in soubory) assertTrue(tridaOk(sys.trida("$adresar/$n")), n)
            assertFalse(OchranaSouboruIos.tridaNeopravitelna)
        } finally {
            core.zavri()
        }
    }

    @Test
    fun vsechnySouboryDbDostanouTriduAOdkazyNe() = sCore { a ->
        val db = "pokladna-playground.db"
        val nazvy = listOf(db, "$db-wal", "$db-shm", "$db-journal", "odkladani.priznak", "snimek.tmp")
        nazvy.forEach { platforma.zapis("$a/$it", byteArrayOf(1)) }
        platforma.mkdir("$a/podadresar")
        platforma.symlink("$a/odkaz", "$a/${nazvy[0]}")
        val z = Zaznam()
        assertEquals(emptyList(), OchranaSouboruIos.zajistiSoubory(a, z))
        assertEquals((listOf(a.substringAfterLast('/')) + nazvy).toSet(), z.nastavene.toSet(), "adresář + soubory")
        assertFalse("podadresar" in z.nastavene)
        assertFalse("odkaz" in z.nastavene)
        assertEquals(true, sys.zalohaVyloucena(a))
    }

    /** Zkouška běží ve stejném procesu: její soubory nesmí ostré DB vypnout sondu ani přepsat diagnostiku. */
    @Test
    fun problemZkouskySeOstreDbNetyka() = sCore { a ->
        val zkouska = "$a/$NAZEV_ADRESARE_ZKOUSKY"
        platforma.mkdir(zkouska)
        platforma.zapis("$zkouska/x.db", byteArrayOf(1))
        assertEquals(emptyList(), OchranaSouboruIos.zajistiSoubory(a))
        val spatna = Zaznam(trida = { if (it.endsWith("x.db")) NSFileProtectionComplete else null })
        assertEquals(listOf(Problem.SOUBOR_TRIDA), OchranaSouboruIos.zajistiSoubory(zkouska, spatna))
        assertFalse(OchranaSouboruIos.tridaNeopravitelna)
        assertEquals(emptyList(), OchranaSouboruIos.posledniProblemy)
        assertEquals(true, chranenaDataDostupnaIos())
    }

    @Test
    fun neopravitelnaTridaSouboruNastaviPriznakProSondu() = sCore { a ->
        platforma.zapis("$a/x.db", byteArrayOf(1))
        assertEquals(true, chranenaDataDostupnaIos(), "výchozí stav")
        val spatna = Zaznam(trida = { if (it.endsWith("x.db")) NSFileProtectionComplete else null })
        assertEquals(listOf(Problem.SOUBOR_TRIDA), OchranaSouboruIos.zajistiSoubory(a, spatna))
        assertTrue(OchranaSouboruIos.tridaNeopravitelna)
        assertEquals(null, chranenaDataDostupnaIos(), "B5: sonda v tomto běhu null")
        // příznak platí do konce běhu i po dalším úspěšném zajištění
        assertEquals(emptyList(), OchranaSouboruIos.zajistiSoubory(a))
        assertEquals(null, chranenaDataDostupnaIos())
    }

    /**
     * R-Z2 (docs/54 kap. 7.3): vyloučení se při dotazu znovu nastaví a přečte; `true` jen když ani potom neplatí.
     * Problém třídy ochrany se zálohou nesouvisí.
     */
    @Test
    fun dbVZalozeTelefonuPoOprave() = sCore { a ->
        fun vZaloze(op: OperaceOchrany) = ulozisteDbVAdresari(a, ochrana = op).dbVZalozeTelefonu()
        assertFalse(vZaloze(sys), "systém vyloučení nastaví")
        assertEquals(true, sys.zalohaVyloucena(a))
        assertTrue(vZaloze(Zaznam(zaloha = false)), "nejde nastavit")
        val necitelne = object : OperaceOchrany by sys {
            override fun zalohaVyloucena(adresar: String): Boolean? = null
        }
        assertTrue(vZaloze(necitelne), "nejde ověřit")
        val hazejici = object : OperaceOchrany by sys {
            override fun vylucZalohu(adresar: String): Boolean = error("test")
        }
        assertTrue(vZaloze(hazejici), "výjimka jen upozorní")
        assertFalse(vZaloze(Zaznam(trida = { NSFileProtectionComplete })), "jen třída ochrany")
    }

    @Test
    fun problemyAdresareNenastaviPriznak() = sCore { a ->
        val bezZalohy = Zaznam(zaloha = false)
        assertEquals(listOf(Problem.ADRESAR_ZALOHA), OchranaSouboruIos.zajistiSoubory(a, bezZalohy))
        val spatnyAdresar = Zaznam(trida = { if (it == a) NSFileProtectionComplete else null })
        assertEquals(listOf(Problem.ADRESAR_TRIDA), OchranaSouboruIos.zajistiAdresar(a, spatnyAdresar))
        assertFalse(OchranaSouboruIos.tridaNeopravitelna)
    }

    @Test
    fun neexistujiciAdresarNicNedela() = sCore { a ->
        val z = Zaznam()
        assertEquals(emptyList(), OchranaSouboruIos.zajistiSoubory("$a/neni", z))
        assertTrue(z.nastavene.isEmpty())
        assertFalse(platforma.existuje("$a/neni"))
    }

    @Test
    fun nastavTriduNaPrazdnemSouboru() = sCore { a ->
        platforma.zapis("$a/novy.tmp", ByteArray(0))
        OchranaSouboruIos.nastavTridu("$a/novy.tmp")
        assertTrue(tridaOk(sys.trida("$a/novy.tmp")))
        assertFailsWith<ChybaSouboruException> { OchranaSouboruIos.nastavTridu("$a/neexistuje") }
        platforma.mkdir("$a/adresar")
        assertFailsWith<ChybaSouboruException> { OchranaSouboruIos.nastavTridu("$a/adresar") }
        platforma.symlink("$a/odkaz", "$a/novy.tmp")
        assertFailsWith<ChybaSouboruException> { OchranaSouboruIos.nastavTridu("$a/odkaz") }
    }
}
