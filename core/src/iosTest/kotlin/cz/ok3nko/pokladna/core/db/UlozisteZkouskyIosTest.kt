@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.UlozisteDb
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSFileProtectionCompleteUntilFirstUserAuthentication
import platform.posix.setenv
import platform.posix.unsetenv
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * docs/56 kap. 3.2: adresáře zkoušky a značky na iPhonu. V ladicí verzi mají ostrá i zkušební DB stejné názvy souborů,
 * takže je odděluje jen adresář. Domov se přesměruje přes `CFFIXED_USER_HOME`.
 */
class UlozisteZkouskyIosTest {
    private val domov = platforma.novyAdresar().also { setenv("CFFIXED_USER_HOME", it, 1) }
    private val podpora = "$domov/Library/Application Support"
    private val sys = OchranaSouboruIos.SystemoveOperace

    @AfterTest
    fun uklid() {
        unsetenv("CFFIXED_USER_HOME")
        platforma.smaz(domov)
        OchranaSouboruIos.resetProTest()
    }

    private fun overOchranu(adresar: String) {
        assertEquals(true, sys.zalohaVyloucena(adresar), "vyloučení ze zálohy")
        // simulátor atribut třídy nevrací
        assertTrue(sys.trida(adresar).let { it == null || it == NSFileProtectionCompleteUntilFirstUserAuthentication })
    }

    @Test
    fun triUlozisteMajiRuzneAdresare() {
        val uloziste = listOf(ulozisteDb(), ulozisteDbZkousky(), ulozisteZnackyZkousky())
        assertEquals(
            listOf("$podpora/pokladna", "$podpora/zkouska", "$podpora/zkouska-znacka"),
            uloziste.map { it.klic },
        )
        uloziste.forEachIndexed { i, x ->
            uloziste.forEachIndexed { j, y -> assertEquals(i == j, x.stejneUloziste(y), "$i × $j") }
        }
        assertFalse(platforma.existuje("$podpora/zkouska"), "adresář vznikne až při použití")
        assertFalse(platforma.existuje("$podpora/zkouska-znacka"))
    }

    /** Zkouška píše do společného logu: řádky o jejích souborech nesmí vypadat jako z ostré evidence (docs/56 Q7 A). */
    @Test
    fun radkyLoguOSouborechZkouskySePoznaji() {
        assertEquals("Zkouska.Db", loggerSouboru("/x/$NAZEV_ADRESARE_ZKOUSKY").tag)
        assertEquals("Zkouska.Db", loggerSouboru("/x/$NAZEV_ADRESARE_ZNACKY").tag)
        assertEquals("Db", loggerSouboru("/x/pokladna").tag)
        assertEquals("Db", loggerSouboru("/$NAZEV_ADRESARE_ZKOUSKY/pokladna").tag)
    }

    /** Hned po založení, ne až po otevření driveru: v adresáři značky se driver neotevře nikdy. */
    @Test
    fun adresarJeMimoZalohuHnedPoZalozeni() {
        for ((nazev, uloziste) in listOf<Pair<String, () -> UlozisteDb>>(
            "zkouska" to ::ulozisteDbZkousky,
            "zkouska-znacka" to ::ulozisteZnackyZkousky,
        )) {
            uloziste().upravy.zalozAdresar()
            overOchranu("$podpora/$nazev")
        }
    }

    @Test
    fun zapisZnackyZaloziChranenyAdresar() {
        val znacka = ZnackaZkousky(ulozisteZnackyZkousky())
        assertFalse(znacka.existuje())
        assertTrue(znacka.zapis())
        assertTrue(ZnackaZkousky(ulozisteZnackyZkousky()).existuje())
        overOchranu("$podpora/zkouska-znacka")
        assertFalse(platforma.existuje("$podpora/zkouska"))
        assertFalse(platforma.existuje("$podpora/pokladna"))
    }

    /** Adresář, který o vyloučení přišel (nebo ho nedostal), ho dostane při dalším použití. */
    @Test
    fun existujiciAdresarDostaneOchranuPriPouziti() {
        for ((nazev, uloziste) in listOf<Pair<String, () -> UlozisteDb>>(
            "zkouska" to ::ulozisteDbZkousky,
            "zkouska-znacka" to ::ulozisteZnackyZkousky,
        )) {
            platforma.mkdir("$podpora/$nazev")
            assertEquals(false, sys.zalohaVyloucena("$podpora/$nazev"), "výchozí stav")
            uloziste()
            overOchranu("$podpora/$nazev")
        }
    }

    @Test
    fun uklidZkouskyNechaOstryPlaygroundAZnacku() {
        val nazvy = listOf("pokladna-playground.db", "pokladna-playground.db-wal", "pokladna-playground.poskozena")
        for (adresar in listOf("pokladna", "zkouska")) {
            platforma.mkdir("$podpora/$adresar")
            nazvy.forEach { platforma.zapis("$podpora/$adresar/$it", "$adresar/$it".encodeToByteArray()) }
        }
        val znacka = ZnackaZkousky(ulozisteZnackyZkousky())
        assertTrue(znacka.zapis())

        assertEquals(VysledekUklidu.Uklizeno, ulozisteDbZkousky().uklidZkusebniDb())

        assertEquals(emptySet(), platforma.vypis("$podpora/zkouska"))
        assertEquals(nazvy.toSet(), platforma.vypis("$podpora/pokladna"))
        for (n in nazvy) {
            assertContentEquals("pokladna/$n".encodeToByteArray(), platforma.cti("$podpora/pokladna/$n"))
        }
        assertTrue(znacka.existuje())
        assertEquals(true, ulozisteDb().maSouboryProstredi(EetEnvironment.PLAYGROUND))
        assertEquals(false, ulozisteDbZkousky().maSouboryProstredi(EetEnvironment.PLAYGROUND))
    }

    /** Otevřená zkouška zapisuje jen do svého adresáře; ostrý vůbec nevznikne. */
    @Test
    fun otevreniZkouskyZakladaJenAdresarZkousky() = sCore {
        val c = Otevirac("$podpora/zkouska").ok()
        assertTrue(ulozisteDbZkousky().drziZkusebniInstanci())
        assertFalse(ulozisteDb().drziZkusebniInstanci())
        c.zavri()
        assertTrue(platforma.existuje("$podpora/zkouska/pokladna-playground.db"))
        assertFalse(platforma.existuje("$podpora/pokladna"))
        overOchranu("$podpora/zkouska")
    }
}
