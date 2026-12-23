package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.ZnameKliceNastaveni
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.pripravDb
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.platform.FakeHodiny
import cz.ok3nko.pokladna.core.uctenka.KodekVzhledu
import cz.ok3nko.pokladna.core.uctenka.LogoUctenky
import cz.ok3nko.pokladna.core.uctenka.OdstavecTextu
import cz.ok3nko.pokladna.core.uctenka.VelikostTextu
import cz.ok3nko.pokladna.core.uctenka.VysledekVzhledu
import cz.ok3nko.pokladna.core.uctenka.VzhledUctenky
import cz.ok3nko.pokladna.core.uctenka.Zarovnani
import cz.ok3nko.pokladna.core.vydani.VzhledUctenkyDb
import kotlin.io.encoding.Base64
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Kritické testy obnovy klíčů vzhledu účtenky (docs/51 kap. 10, 11 „upravená záloha“): platný klíč projde beze
 * změny, neplatný (každý typ poškození) se smaže a počítá do `zahozenyVzhled`, ne mezi neznámá nastavení; klíče
 * podobné klíči vzhledu jsou neznámé jako dřív.
 */
class ObnovaVzhleduTest {
    private val konec = VzhledUctenkyDb.KLIC_KONEC

    /** Poškozené hodnoty klíče konce (každý typ zvlášť). */
    private val poskozene: List<Pair<String, String>> = listOf(
        "neznámá verze" to "T2;M0C1:a",
        "prázdná" to "",
        "nepovolený znak" to "T1;M0C1:\u202E",
        "úvodní nula" to "T1;M0C01:a",
        "data za koncem" to "T1;M0C1:ab",
        "neznámý atribut" to "T1;M9C1:a",
        "9 odstavců" to "T1" + ";M0C1:a".repeat(9),
        "nad 2048" to "T1;M0C1:a" + "x".repeat(KodekVzhledu.MAX_DELKA_TEXTU),
        "obří (1 MB)" to "T1;M0C1:" + "a".repeat(1_000_000),
    )

    private val logo = VzhledUctenkyDb.KLIC_LOGO
    private val logoObjekt = LogoUctenky.z(8, 8, ByteArray(8) { 0x0F })!!
    private val platneLogo = KodekVzhledu.zakodujLogo(logoObjekt)

    /** Poškozené hodnoty klíče loga (každý typ zvlášť). */
    private val poskozenaLoga: List<Pair<String, String>> = listOf(
        "neznámá verze" to platneLogo.replaceFirst("L1", "L2"),
        "prázdná" to "",
        "úvodní nula v rozměru" to "L1;08;8;" + platneLogo.substringAfterLast(';'),
        "rozměr mimo meze" to "L1;7;8;" + platneLogo.substringAfterLast(';'),
        "špatná délka dat" to "L1;8;9;" + platneLogo.substringAfterLast(';'),
        "nekanonický base64" to "L1;8;8;DwcPDw8PDw8", // chybí padding
        "obří (1 MB)" to "L1;8;8;" + "A".repeat(1_000_000),
        // šířka 9: platí jen nejvyšší bit druhého bajtu řádku, 0x01 je výplň
        "nenulové výplňové bity" to "L1;9;8;" + Base64.Default.encode(ByteArray(16).also { it[15] = 0x81.toByte() }),
        // 385 × 8 se správnou délkou dat (49 B na řádek): odmítne rozměr, ne délka
        "šířka 385" to "L1;385;8;" + Base64.Default.encode(ByteArray(49 * 8)),
        "nad 15 400 znaků" to "L1;384;240;" + "A".repeat(KodekVzhledu.MAX_DELKA_LOGA),
    )

    /** Obnoví zálohu DB připravené [pripravit] do nového telefonu; [poOtevreni] dostane otevřené jádro. */
    private suspend fun obnov(
        a: String,
        pripravit: (TestDb) -> Unit,
        poOtevreni: suspend (VysledekObnovy, PokladnaCore) -> Unit,
    ) {
        pripravDb(a) { t ->
            naplnVsechnyTabulky(t)
            pripravit(t)
        }
        if (!platforma.uloziste(a).baleni.podporovano) return
        val zip = zabalDb(a)
        val novy = platforma.novyAdresar()
        try {
            val hodiny = FakeHodiny(CAS_ZALOHY)
            assertIs<OtevreniVysledek.Ok>(Otevirac(novy, hodiny).otevri()).core.zavri()
            val ob = ObnovaZalohyDb(platforma.uloziste(novy), EetEnvironment.PLAYGROUND, hodiny, 0, null)
            val n = assertIs<ObnovaVysledek.Ok<NahledObnovy>>(ob.nacti(zip)).hodnota
            val v = assertIs<ObnovaVysledek.Ok<VysledekObnovy>>(ob.obnov(n.token)).hodnota
            val c = assertIs<OtevreniVysledek.Ok>(Otevirac(novy, hodiny).otevri()).core
            try {
                poOtevreni(v, c)
            } finally {
                c.zavri()
            }
        } finally {
            platforma.smaz(novy)
        }
    }

    private fun TestDb.vloz(klic: String, hodnota: String) = db.konfiguraceQueries.ulozitNastaveni(klic, hodnota)

    private fun PokladnaCore.hodnoty(): List<String> =
        driver.radky("SELECT klic, length(hodnota) FROM nastaveni WHERE klic LIKE 'uctenka.%' ORDER BY klic", 2)

    @Test
    fun platnaHodnotaKazdehoKliceVzhleduPodleZnameKlice() {
        assertEquals(
            setOf(konec, logo),
            ZnameKliceNastaveni.VZHLED,
            "nový klíč vzhledu potřebuje vlastní ověření i test",
        )
        val platne = mapOf(konec to "T1", logo to platneLogo)
        for (k in ZnameKliceNastaveni.VZHLED) {
            assertTrue(ZnameKliceNastaveni.znamyKlic(k))
            for ((nazev, h) in poskozene + poskozenaLoga) {
                assertFalse(ZnameKliceNastaveni.platnaHodnota(k, h), "$k: $nazev")
            }
            assertTrue(ZnameKliceNastaveni.platnaHodnota(k, platne.getValue(k)))
        }
        // ostatní známé klíče se hodnotou neověřují (čtou se tolerantně), i s hodnotou, která by vzhledu neprošla
        for (k in ZnameKliceNastaveni.PRESNE + "pripominka_exportu.2027") {
            for ((nazev, h) in poskozene) assertTrue(ZnameKliceNastaveni.platnaHodnota(k, h), "$k: $nazev")
        }
        // klíče podobné klíči vzhledu nejsou známé (shoda je přesná)
        for (k in listOf(
            "uctenka.text.KONEC",
            "uctenka.text.konec ",
            " uctenka.text.konec",
            "uctenka.text.konec2",
            "uctenka.text",
            "uctenka.text.hlavicka",
            "uctenka.LOGO",
            "uctenka.logo2",
            "uctenka.logo ",
            "uctenka.text.konec.zaloha",
        )) {
            assertFalse(ZnameKliceNastaveni.znamyKlic(k), "'$k'")
        }
    }

    @Test
    fun kazdyTypPoskozeniSeSmazeAPocitaZvlast() = sCore { _ ->
        for ((nazev, hodnota) in poskozene) {
            val adresar = platforma.novyAdresar()
            try {
                obnov(adresar, { t ->
                    t.vloz(konec, hodnota)
                    t.vloz("cizi.klic", "x")
                }) { v, c ->
                    assertEquals(1, v.zahozenyVzhled, nazev)
                    assertEquals(1, v.zahozenychKlicu, "$nazev: jen cizí klíč")
                    assertEquals(listOf("$konec|2"), c.hodnoty(), "$nazev: přepsáno na T1")
                    // po obnově je vzhled bez konce a nepoškozený; stará patička se nevrací (klíč je `T1`)
                    val vz = assertIs<VysledekVzhledu.Ok<VzhledUctenky>>(c.vzhledUctenky.nacti()).hodnota
                    assertFalse(vz.poskozeno, nazev)
                    assertEquals(emptyList(), vz.konec, nazev)
                }
            } finally {
                platforma.smaz(adresar)
            }
        }
    }

    @Test
    fun kazdyTypPoskozeniLogaSeSmazeAPocitaZvlast() = sCore { _ ->
        for ((nazev, hodnota) in poskozenaLoga) {
            val adresar = platforma.novyAdresar()
            try {
                obnov(adresar, { t ->
                    t.vloz(logo, hodnota)
                    t.vloz("cizi.klic", "x")
                }) { v, c ->
                    assertEquals(1, v.zahozenyVzhled, nazev)
                    assertEquals(1, v.zahozenychKlicu, "$nazev: jen cizí klíč")
                    assertEquals(emptyList(), c.hodnoty(), "$nazev: logo smazáno")
                    val vz = assertIs<VysledekVzhledu.Ok<VzhledUctenky>>(c.vzhledUctenky.nacti()).hodnota
                    assertFalse(vz.poskozeno, nazev)
                    assertEquals(null, vz.logo, nazev)
                }
            } finally {
                platforma.smaz(adresar)
            }
        }
    }

    @Test
    fun platneLogoZustaneBezeZmeny() = sCore { a ->
        obnov(a, { t -> t.vloz(logo, platneLogo) }) { v, c ->
            assertEquals(0, v.zahozenyVzhled)
            assertEquals(0, v.zahozenychKlicu)
            val vz = assertIs<VysledekVzhledu.Ok<VzhledUctenky>>(c.vzhledUctenky.nacti()).hodnota
            assertEquals(logoObjekt, vz.logo)
            assertFalse(vz.poskozeno)
        }
    }

    @Test
    fun nejvetsiLogoSKoncemProjdeZnakNaZnak() = sCore { a ->
        val d = Random(51).nextBytes(48 * 240)
        val velke = KodekVzhledu.zakodujLogo(LogoUctenky.z(384, 240, d)!!)
        val text = KodekVzhledu.zakodujText(listOf(OdstavecTextu("Děkujeme", VelikostTextu.M)))
        obnov(a, { t ->
            t.vloz(logo, velke)
            t.vloz(konec, text)
        }) { v, c ->
            assertEquals(0, v.zahozenyVzhled)
            assertEquals(0, v.zahozenychKlicu)
            assertEquals(listOf(velke), c.driver.radky("SELECT hodnota FROM nastaveni WHERE klic = '$logo'", 1))
            assertEquals(listOf(text), c.driver.radky("SELECT hodnota FROM nastaveni WHERE klic = '$konec'", 1))
            val vz = assertIs<VysledekVzhledu.Ok<VzhledUctenky>>(c.vzhledUctenky.nacti()).hodnota
            assertTrue(d.contentEquals(assertNotNull(vz.logo).data()), "bity loga beze změny")
            assertEquals(KodekVzhledu.dekodujText(text), vz.konec)
        }
    }

    @Test
    fun neplatneLogoSPlatnymKoncemZahodiJenLogo() = sCore { _ ->
        val text = KodekVzhledu.zakodujText(listOf(OdstavecTextu("Na shledanou", VelikostTextu.S)))
        for ((nazev, hodnota) in poskozenaLoga) {
            val adresar = platforma.novyAdresar()
            try {
                obnov(adresar, { t ->
                    t.vloz(logo, hodnota)
                    t.vloz(konec, text)
                }) { v, c ->
                    assertEquals(1, v.zahozenyVzhled, nazev)
                    assertEquals(0, v.zahozenychKlicu, nazev)
                    assertEquals(listOf("$konec|${text.length}"), c.hodnoty(), "$nazev: konec zůstal, logo smazáno")
                    val vz = assertIs<VysledekVzhledu.Ok<VzhledUctenky>>(c.vzhledUctenky.nacti()).hodnota
                    assertEquals(null, vz.logo, nazev)
                    assertEquals(KodekVzhledu.dekodujText(text), vz.konec, nazev)
                    assertFalse(vz.poskozeno, nazev)
                }
            } finally {
                platforma.smaz(adresar)
            }
        }
    }

    @Test
    fun neplatnyKonecSVyplnenouPatickouPoObnoveNevratiStarouPatickuNaUctenku() = sCore { a ->
        obnov(a, { t ->
            val ulozProdejce = t.db.konfiguraceQueries::ulozitProdejce
            ulozProdejce("Novák", "12345678", "Adresa 1", null, "Stará patička", null, null, null, 1)
            t.vloz(konec, "T2;M0C1:x")
        }) { v, c ->
            assertEquals(1, v.zahozenyVzhled)
            val vz = assertIs<VysledekVzhledu.Ok<VzhledUctenky>>(c.vzhledUctenky.nacti()).hodnota
            assertEquals(emptyList(), vz.konec, "bez konce a bez záložní patičky")
            val sql = "SELECT coalesce(text_paticka, '-') FROM prodejce"
            assertEquals(listOf("Stará patička"), c.driver.radky(sql, 1), "prodejce obnova nemění")
        }
    }

    @Test
    fun platneHodnotyZustanouBezeZmeny() = sCore { _ ->
        val odstavce = listOf(
            OdstavecTextu("Děkujeme; přijďte zas:", VelikostTextu.L, true, Zarovnani.VLEVO),
            OdstavecTextu("a\n\nb", VelikostTextu.S),
        )
        for (hodnota in listOf("T1", KodekVzhledu.zakodujText(odstavce))) {
            val adresar = platforma.novyAdresar()
            try {
                obnov(adresar, { t -> t.vloz(konec, hodnota) }) { v, c ->
                    assertEquals(0, v.zahozenyVzhled)
                    assertEquals(0, v.zahozenychKlicu)
                    assertEquals(
                        listOf(hodnota),
                        c.driver.radky("SELECT hodnota FROM nastaveni WHERE klic = '$konec'", 1),
                    )
                    val vz = assertIs<VysledekVzhledu.Ok<VzhledUctenky>>(c.vzhledUctenky.nacti()).hodnota
                    assertEquals(KodekVzhledu.dekodujText(hodnota), vz.konec)
                    assertFalse(vz.poskozeno)
                }
            } finally {
                platforma.smaz(adresar)
            }
        }
    }

    @Test
    fun podobneKliceJsouNeznameAPocitajiSeJakoDriv() = sCore { a ->
        val podobne = listOf(
            "uctenka.text.KONEC",
            "uctenka.text.konec ",
            "uctenka.text.konec2",
            "uctenka.text.hlavicka",
            "uctenka.LOGO",
        )
        obnov(a, { t ->
            t.vloz(konec, "T1;M0C2:ok")
            for (k in podobne) t.vloz(k, "T1;M0C2:ok")
        }) { v, c ->
            assertEquals(podobne.size, v.zahozenychKlicu, "podobné klíče jsou neznámé")
            assertEquals(0, v.zahozenyVzhled, "platný klíč vzhledu se nepočítá")
            assertEquals(listOf("$konec|10"), c.hodnoty())
        }
    }

    @Test
    fun neplatnyVzhledSeNepocitaDoNeznamychANeznameDoVzhledu() = sCore { a ->
        obnov(a, { t ->
            t.vloz(konec, "T2")
            t.vloz("cizi.a", "1")
            t.vloz("cizi.b", "T2")
            t.vloz("uctenka.eic", "1")
            t.vloz("pripominka_exportu.2027", "T2")
        }) { v, c ->
            assertEquals(3, v.zahozenychKlicu, "cizi.a, cizi.b, zrušená volba EIČ")
            assertEquals(1, v.zahozenyVzhled)
            assertEquals(listOf("$konec|2"), c.hodnoty())
            // jiný známý klíč s hodnotou, která by vzhledu neprošla, zůstane (hodnotu ověřují jen klíče vzhledu)
            assertEquals(
                listOf("pripominka_exportu.2027|T2"),
                c.driver.radky("SELECT klic, hodnota FROM nastaveni WHERE klic = 'pripominka_exportu.2027'", 2),
            )
        }
    }
}
