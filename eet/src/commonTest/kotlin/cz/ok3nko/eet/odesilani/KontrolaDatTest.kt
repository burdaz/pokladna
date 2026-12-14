package cz.ok3nko.eet.odesilani

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.model.TrzbaData
import cz.ok3nko.eet.odesilani.Pripravky.EIC
import cz.ok3nko.eet.odesilani.Pripravky.data
import cz.ok3nko.eet.odesilani.Pripravky.dataEl
import cz.ok3nko.eet.odesilani.Pripravky.hlavicka
import cz.ok3nko.eet.xml.EetXml
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** `EetPriprava.kontrolaDat` (docs/25 P6 A, kap. 11): diferenciálně proti `priprav`, jen jména atributů. */
class KontrolaDatTest {

    private val pg = EetEnvironment.PLAYGROUND

    private fun el(d: TrzbaData) = EetXml.dataElement(EetXml.dataAttributes(d))

    private val bezKonce = dataEl.removeSuffix("></v4:Data>")

    /** Platná Data (různé kombinace atributů a hraniční hodnoty). */
    private val platna = listOf(
        dataEl,
        el(data.copy(celkTrzbaHalere = -1)),
        el(data.copy(celkTrzbaHalere = 0)),
        el(data.copy(celkTrzbaHalere = 9_999_999_999)),
        el(data.copy(celkTrzbaHalere = -9_999_999_999)),
        el(data.copy(idPokl = "A/1 #2;x:y", poradCis = "2710000123.,-_")),
        el(data.copy(eicPoverujiciho = "CZ683555118", povereniVicePopl = true)),
        el(data.copy(povereniVicePopl = false, urcenoCerpZuctHalere = 10_000, cerpZuctHalere = 0)),
        el(data.copy(idJednotky = 999_999_999, eicPopl = "CZ1234567890")),
    )

    /** Vadná Data: struktura, neznámé a duplicitní atributy, masky XSD, nekanonický tvar. */
    private val vadna = mapOf(
        "prázdný řetězec" to "",
        "neplatné XML" to "<v4:Data",
        "jiný kořen" to dataEl.replace("v4:Data", "v4:Hlavicka"),
        "obsahuje prvek" to "$bezKonce><x/></v4:Data>",
        "obsahuje text" to "$bezKonce>TAJNE</v4:Data>",
        "neznámý atribut" to "$bezKonce zzz=\"TAJNE-$EIC\"></v4:Data>",
        "duplicitní atribut" to "$bezKonce id_pokl=\"TAJNE\"></v4:Data>",
        "neplatné id_pokl" to dataEl.replace("id_pokl=\"MOBIL1\"", "id_pokl=\"TAJNE+$EIC\""),
        "id_pokl 21 znaků" to el(data.copy(idPokl = "A".repeat(21))),
        "id_jednotky 0" to el(data.copy(idJednotky = 0)),
        "eic bez CZ" to el(data.copy(eicPopl = "SK00000019")),
        "částka 10^10" to dataEl.replace("celk_trzba=\"450.00\"", "celk_trzba=\"100000000.00\""),
        "porad_cis 26 znaků" to el(data.copy(poradCis = "1".repeat(26))),
        "porad_cis s &" to el(data.copy(poradCis = "A&B\"C")),
        "povereni_vice_popl jiné" to "$bezKonce povereni_vice_popl=\"ano\"></v4:Data>",
        "chybí celk_trzba" to EetXml.dataElement(EetXml.dataAttributes(data) - "celk_trzba"),
        "komentář za Daty" to "$dataEl<!-- x -->",
        "BOM" to "﻿$dataEl",
        "nový řádek na konci" to "$dataEl\n",
        "samouzavírací tag" to "$bezKonce/>",
        "znakový odkaz" to dataEl.replace("porad_cis=\"2710000123\"", "porad_cis=\"&#50;710000123\""),
        "tabulátor mezi atributy" to dataEl.replace(" porad_cis=", "\tporad_cis="),
        "pořadí atributů" to bezKonce.replace(" celk_trzba=\"450.00\"", "") + " celk_trzba=\"450.00\"></v4:Data>",
        "delší než limit" to "$bezKonce zzz=\"${"x".repeat(12_000)}\"></v4:Data>",
    )

    @Test
    fun platnaDataProjdou() {
        platna.forEach { assertNull(EetPriprava.kontrolaDat(it), it) }
    }

    @Test
    fun vadnaDataNeprojdouAPopisJeBezHodnot() {
        vadna.forEach { (nazev, x) ->
            val vada = assertNotNull(EetPriprava.kontrolaDat(x), nazev)
            assertTrue(vada.length <= 200 || nazev == "delší než limit", "$nazev: ${vada.length}")
            assertFalse(vada.contains("TAJNE") || vada.contains(EIC) || vada.contains("2710000123"), "$nazev: $vada")
        }
    }

    /** Jen jména atributů: neplatná hodnota → jméno atributu v popisu. */
    @Test
    fun vraciJmenaAtributu() {
        assertTrue(EetPriprava.kontrolaDat(vadna.getValue("neplatné id_pokl"))!!.contains("id_pokl"))
        assertTrue(EetPriprava.kontrolaDat(vadna.getValue("neznámý atribut"))!!.contains("zzz"))
        assertTrue(EetPriprava.kontrolaDat(vadna.getValue("chybí celk_trzba"))!!.contains("celk_trzba"))
    }

    /** Diferenciálně: `kontrolaDat` == null ⇔ `priprav` = Ok; vada → `SESTAVENI` se stejným popisem (`VELIKOST`). */
    @Test
    fun diferencialneShodneSPriprav() {
        (platna + vadna.values).forEach { x ->
            val s = FakeSigner()
            val p = EetPriprava.priprav(pg, s, hlavicka(), x)
            val k = EetPriprava.kontrolaDat(x)
            if (k == null) {
                assertIs<Priprava.Ok>(p, x)
            } else {
                val c = assertIs<Priprava.Chyba>(p, x)
                assertEquals(0, s.volaniSign, x)
                if (x.length > 12_000) {
                    assertEquals(DruhChybyPripravy.VELIKOST, c.druh)
                } else {
                    assertEquals(DruhChybyPripravy.SESTAVENI, c.druh, c.popis)
                    assertEquals(k, c.popis, x)
                }
            }
        }
    }
}
