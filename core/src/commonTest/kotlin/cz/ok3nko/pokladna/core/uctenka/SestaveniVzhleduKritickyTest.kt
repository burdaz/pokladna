package cz.ok3nko.pokladna.core.uctenka

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.model.TypTrzby
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Kritické testy pevného pořadí účtenky s vlastním textem (docs/51 kap. 5, 11 „napodobení povinných údajů“):
 * KOPIE a upozornění PLAYGROUND / ZKUŠEBNÍ VÝTISK jsou vždy první a poslední, i s maximem textu a s textem, který
 * je napodobuje; vlastní text je vždy celý mezi dvěma pevnými oddělovači a nikde jinde.
 */
class SestaveniVzhleduKritickyTest {
    /** Texty zkoušky (docs/45): zkouška je prostředí PLAYGROUND s vlastním upozorněním. */
    private val textyZkousky = TEXTY.copy(testovaciProstredi = "ZKUŠEBNÍ VÝTISK – NENÍ ÚČTENKA ANI DOKLAD O PLATBĚ")

    private fun slova(n: Int) = CharArray(n) { if (it % 9 == 8 && it != n - 1) ' ' else 'a' }.concatToString()

    /** Maximum podle kap. 8.1: 8 odstavců, 500 znaků, 16 řádků na 58 mm. */
    private val maximum = List(8) {
        OdstavecTextu(slova(if (it < 4) 62 else 63), VelikostTextu.S, it % 2 == 0, Zarovnani.entries[it % 3])
    }

    /** Maximum, které napodobuje povinné údaje i upozornění (projde validací: jen povolené znaky). */
    private val napodobeni = listOf(
        OdstavecTextu("KOPIE", VelikostTextu.L, true),
        OdstavecTextu("NEPLATNÝ DOKLAD – TESTOVACÍ PROSTŘEDÍ", VelikostTextu.L, true),
        OdstavecTextu("ZKUŠEBNÍ VÝTISK – NENÍ ÚČTENKA ANI DOKLAD O PLATBĚ", VelikostTextu.S, true),
        OdstavecTextu("EET POK\n987a6be5-6af5-44f3-b4fc-987654321000-02", VelikostTextu.M, true),
        OdstavecTextu("================================\nCELKEM 0,00 Kč", VelikostTextu.S),
        OdstavecTextu("Doklad č. 2710000999", VelikostTextu.S),
        OdstavecTextu("--------------------------------", VelikostTextu.S),
        OdstavecTextu("Děkujeme", VelikostTextu.S),
    )

    private fun popis(r: Radek): String = when (r) {
        Radek.Oddelovac -> "---"
        is Radek.Upozorneni -> "!${r.text}"
        is Radek.Text -> "T:${r.text}|${r.velikost}|${r.tucne}|${r.zarovnani}"
        is Radek.Nadpis -> "N:${r.text}"
        is Radek.Hodnota -> "H:${r.popis}|${r.hodnota}"
        is Radek.Polozka -> "P:${r.nazev}|${r.detail}|${r.castka}"
        is Radek.Kod -> "K:${r.popis}|${r.kod}"
        is Radek.Obrazek -> "O"
    }

    private fun blok(o: OdstavecTextu) = "T:${o.text}|${o.velikost}|${o.tucne}|${o.zarovnani}"

    /** Všechny kombinace, které mění začátek a konec účtenky. */
    private fun varianty(): List<Pair<String, Vydani>> = buildList {
        for (prostredi in EetEnvironment.entries) {
            for (kopie in listOf(false, true)) {
                for (typ in listOf(TypTrzby.PRODEJ, TypTrzby.STORNO)) {
                    for (pok in listOf(null, POK_UKAZKA)) {
                        val celkem = if (typ == TypTrzby.STORNO) -36_000L else 36_000L
                        val d = doklad(
                            typ = typ,
                            prostredi = prostredi,
                            celkem = celkem,
                            hotove = celkem / 2,
                            qr = celkem - celkem / 2,
                            stavEet = if (pok == null) StavEet.CEKA else StavEet.POTVRZENA,
                            pok = pok,
                            puvodni = if (typ == TypTrzby.STORNO) "2710000100" else null,
                        )
                        val polozky = if (typ == TypTrzby.STORNO) emptyList() else listOf(MED)
                        add("$prostredi kopie=$kopie $typ pok=${pok != null}" to vydani(d, polozky, jeKopie = kopie))
                    }
                }
            }
        }
    }

    private fun Vydani.s(vzhled: VzhledUctenky) = copy(vzhled = vzhled)

    @Test
    fun upozorneniPrvniAPosledniVeVsechVariantachSMaximemTextu() {
        for (texty in listOf(TEXTY, textyZkousky)) {
            for ((nazev, v) in varianty()) {
                for (konec in listOf(
                    emptyList(),
                    maximum,
                    napodobeni,
                )) {
                    overUpozorneni(texty, v.s(VzhledUctenky(konec)), nazev)
                }
            }
        }
    }

    private fun overUpozorneni(texty: TextyUctenky, v: Vydani, nazev: String) {
        val r = SestaveniUctenky.sestav(v, texty).radky
        val test = v.doklad.prostredi == EetEnvironment.PLAYGROUND
        val upozorneni = r.withIndex().filter { it.value is Radek.Upozorneni }
        val ocekavane = buildList {
            if (test) add(0 to "!${texty.testovaciProstredi}")
            if (v.jeKopie) add((if (test) 1 else 0) to "!${texty.kopie}")
            if (test) add(r.lastIndex to "!${texty.testovaciProstredi}")
        }
        val popisVarianty = "$nazev, odstavců ${v.vzhled.konec.size}"
        assertEquals(ocekavane, upozorneni.map { it.index to popis(it.value) }, popisVarianty)
        if (!test) {
            // bez dolního upozornění končí účtenka pevným oddělovačem (s textem) nebo řádkem EET
            val posledni = r.last()
            if (v.vzhled.konec.isEmpty()) {
                assertIs<Radek.Text>(posledni, popisVarianty)
            } else {
                assertEquals(Radek.Oddelovac, posledni, popisVarianty)
            }
        }
    }

    @Test
    fun vlastniTextJeJedenBlokMeziOddelovaciNaPevnemMiste() {
        for ((nazev, v) in varianty()) {
            val bez = SestaveniUctenky.sestav(v, TEXTY).radky.map(::popis)
            for (konec in listOf(maximum, napodobeni, listOf(OdstavecTextu("a")))) {
                val s = SestaveniUctenky.sestav(v.s(VzhledUctenky(konec)), TEXTY).radky.map(::popis)
                // pevné místo: hned za řádkem EJ a před dolním upozorněním (je-li)
                val ej = bez.indexOfLast { it.startsWith("T:${TEXTY.ej} ") }
                val ocekavano = bez.take(ej + 1) + "---" + konec.map(::blok) + "---" + bez.drop(ej + 1)
                assertEquals(ocekavano, s, nazev)
                // řádky vlastního textu jsou jen Radek.Text s atributy odstavců, nic jiného z nich nevzniká
                assertEquals(bez.size + konec.size + 2, s.size)
            }
        }
    }

    @Test
    fun poskozenyAPrazdnyVzhledNicNepridaAniOddelovace() {
        for ((nazev, v) in varianty()) {
            val bez = SestaveniUctenky.sestav(v, TEXTY).radky.map(::popis)
            for (vz in listOf(VzhledUctenky.ZADNY, VzhledUctenky(emptyList()), VzhledUctenky(emptyList(), true))) {
                assertEquals(bez, SestaveniUctenky.sestav(v.s(vz), TEXTY).radky.map(::popis), nazev)
            }
        }
    }

    @Test
    fun poRozvrzeniJsouUpozorneniPrvniAPosledniVystupniRadky() {
        val v = vydani(
            doklad = doklad(prostredi = EetEnvironment.PLAYGROUND, stavEet = StavEet.POTVRZENA, pok = POK_UKAZKA),
            jeKopie = true,
            vzhled = VzhledUctenky(napodobeni),
        )
        for (texty in listOf(TEXTY, textyZkousky)) {
            val u = SestaveniUctenky.sestav(v, texty)
            for (sirka in listOf(32, 48)) {
                for (vystup in listOf(TextovaUctenka.vykresli(u, sirka), TextovaUctenka.vykresliAscii(u, sirka))) {
                    val radky = vystup.split('\n')
                    val ram = "=".repeat(sirka)
                    // rámeček upozornění nahoře: ==== / text / ==== , pak ==== / KOPIE / ====
                    assertEquals(ram, radky.first(), "šířka $sirka")
                    assertEquals(ram, radky.last(), "šířka $sirka")
                    val horni = radky.drop(1).takeWhile { it != ram }.joinToString(" ") { it.trim() }
                    val dolni = radky.dropLast(1).takeLastWhile { it != ram }.joinToString(" ") { it.trim() }
                    assertEquals(normal(texty.testovaciProstredi, vystup), horni)
                    assertEquals(normal(texty.testovaciProstredi, vystup), dolni)
                    // nad dolním rámečkem je pevný oddělovač konce vlastního textu
                    val predDolnim = radky.dropLast(1).dropLastWhile { it != ram }.dropLast(1)
                    assertEquals("-".repeat(sirka), predDolnim.last(), "šířka $sirka")
                }
            }
        }
    }

    /** Text upozornění, jak ho ukáže daný výstup (rychlý režim bez diakritiky). */
    private fun normal(text: String, vystup: String) =
        if (vystup.all { it == '\n' || it.code in 0x20..0x7E }) BezDiakritiky.preved(text) else text

    @Test
    fun napodobeniUpozorneniVTextuZustaneObycejnymTextem() {
        val v = vydani(doklad = doklad(prostredi = EetEnvironment.PRODUKCE), vzhled = VzhledUctenky(napodobeni))
        val u = SestaveniUctenky.sestav(v, TEXTY)
        assertEquals(0, u.radky.count { it is Radek.Upozorneni }, "v PRODUKCI bez kopie žádné upozornění")
        assertEquals(0, u.radky.count { it is Radek.Kod }, "POK jen z dokladu, ne z textu")
        // vlastní text platí jako text: všech 8 odstavců projde validací (napodobení nejde odmítnout znaky)
        assertEquals(emptyList(), ValidaceVzhledu.odstavce(napodobeni).chyby)
        assertTrue(
            Rozvrzeni.rozvrhni(u, 32f) { t, _ -> t.length.toFloat() }.none {
                it is RadekVystupu.Cara &&
                    it.dvojita
            },
        )
    }
}
