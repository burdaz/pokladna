package cz.ok3nko.pokladna.printing

import cz.ok3nko.pokladna.core.uctenka.BezDiakritiky
import cz.ok3nko.pokladna.core.uctenka.Radek
import cz.ok3nko.pokladna.core.uctenka.TextovaUctenka
import cz.ok3nko.pokladna.core.uctenka.Uctenka
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.print_test_block
import cz.ok3nko.pokladna.resources.print_test_command
import cz.ok3nko.pokladna.resources.print_test_connection
import cz.ok3nko.pokladna.resources.print_test_delay
import cz.ok3nko.pokladna.resources.print_test_first_line
import cz.ok3nko.pokladna.resources.print_test_mode
import cz.ok3nko.pokladna.resources.print_test_mode_raster
import cz.ok3nko.pokladna.resources.print_test_mode_text
import cz.ok3nko.pokladna.resources.print_test_no
import cz.ok3nko.pokladna.resources.print_test_pangram
import cz.ok3nko.pokladna.resources.print_test_skip
import cz.ok3nko.pokladna.resources.print_test_title
import cz.ok3nko.pokladna.resources.print_test_version
import cz.ok3nko.pokladna.resources.print_test_width
import cz.ok3nko.pokladna.resources.print_test_yes
import cz.ok3nko.pokladna.uctenka.CtecRetezcu
import org.jetbrains.compose.resources.getString

/** Texty zkušební stránky; [verze] dodává platforma. */
data class TextyZkusebniStranky(
    val prvniRadek: String,
    val nadpis: String,
    val pangram: String,
    val pripojeni: String,
    val sirka: String,
    val rezim: String,
    val rezimRastr: String,
    val rezimText: String,
    val blok: String,
    val prodleva: String,
    val prikaz: String,
    val preskakovat: String,
    val ano: String,
    val ne: String,
    val verzeAplikace: String,
    val verze: String,
)

/** Popisky zkušební stránky z Compose resources (`strings_tisk.xml`). */
suspend fun nactiTextyZkusebniStranky(verze: String, nacti: CtecRetezcu = { getString(it) }): TextyZkusebniStranky =
    TextyZkusebniStranky(
        prvniRadek = nacti(Res.string.print_test_first_line),
        nadpis = nacti(Res.string.print_test_title),
        pangram = nacti(Res.string.print_test_pangram),
        pripojeni = nacti(Res.string.print_test_connection),
        sirka = nacti(Res.string.print_test_width),
        rezim = nacti(Res.string.print_test_mode),
        rezimRastr = nacti(Res.string.print_test_mode_raster),
        rezimText = nacti(Res.string.print_test_mode_text),
        blok = nacti(Res.string.print_test_block),
        prodleva = nacti(Res.string.print_test_delay),
        prikaz = nacti(Res.string.print_test_command),
        preskakovat = nacti(Res.string.print_test_skip),
        ano = nacti(Res.string.print_test_yes),
        ne = nacti(Res.string.print_test_no),
        verzeAplikace = nacti(Res.string.print_test_version),
        verze = verze,
    )

/** Dávky zkušební stránky a jejich celkový počet řádků (pro průběh). */
class ObsahTisku(val davky: Sequence<DavkaTisku>, val radku: Int)

/**
 * Zkušební stránka (docs/47 kap. 7.2): první řádek textem (i když rastr selže, je vidět, že data přicházejí),
 * diakritika, pravítko, rámeček, šachovnice, diagonála, značky pro ověření jednotky `ESC J` a parametry profilu.
 * Nejsou na ní údaje prodejce a do DB nic nezapisuje. V textovém režimu je jen text.
 */
object ZkusebniStranka {
    private const val VYSKA_PRAVITKA = 24
    private const val VYSKA_OBRAZCE = 48
    private const val VYSKA_ZNACKY = 24
    private const val TLOUSTKA = 2
    private const val MEZERA_ZNACEK = 48
    private const val KROK_PRAVITKA = 8
    private const val VELKY_DILEK = 10
    private const val KRATKY_DILEK = 8
    private const val DLOUHY_DILEK = 16
    private const val POLE = 16
    private const val BITU = 8
    private const val NEJVYSSI_BIT = 0x80

    fun vytvor(p: ProfilTiskarny, texty: TextyZkusebniStranky, kreslic: KreslicRastru): ObsahTisku {
        val bloky = if (p.rezim == RezimTisku.RASTR) rastrove(p, texty, kreslic) else textove(p, texty)
        val vse = listOf(radkyTextu(listOf(BezDiakritiky.preved(texty.prvniRadek)))) + bloky + Blok(0, EscPos.konec())
        return ObsahTisku(vse.asSequence().flatMap { it.davky() }, vse.sumOf { it.radku })
    }

    /** Úsek stránky: počet řádků a líně vytvořené dávky. */
    private class Blok(val radku: Int, val davky: () -> Sequence<DavkaTisku>) {
        constructor(radku: Int, davka: DavkaTisku) : this(radku, { sequenceOf(davka) })
    }

    private fun radkyTextu(radky: List<String>) = Blok(radky.size) { EscPos.text(radky) }

    private fun parametry(p: ProfilTiskarny, t: TextyZkusebniStranky): List<String> = listOf(
        "${t.pripojeni}: ${p.druh.name}",
        "${t.sirka}: ${p.sirkaBodu}",
        "${t.rezim}: ${if (p.rezim == RezimTisku.RASTR) t.rezimRastr else t.rezimText}",
        "${t.blok}: ${p.paketB}",
        "${t.prodleva}: ${p.prodlevaMs}",
        "${t.prikaz}: ${nazevPrikazu(p.prikazRastru)}",
        "${t.preskakovat}: ${if (p.preskakovatPrazdne) t.ano else t.ne}",
        "${t.verzeAplikace}: ${t.verze}",
    )

    private fun nazevPrikazu(p: PrikazRastru) = when (p) {
        PrikazRastru.GS_V_0 -> "GS v 0"
        PrikazRastru.ESC_HVEZDICKA_24 -> "ESC * 24"
        PrikazRastru.ESC_HVEZDICKA_8 -> "ESC * 8"
    }

    private fun textove(p: ProfilTiskarny, t: TextyZkusebniStranky): List<Blok> {
        val u = Uctenka(
            listOf<Radek>(Radek.Nadpis(t.nadpis), Radek.Text(t.pangram)) +
                Radek.Oddelovac + parametry(p, t).map { Radek.Text(it) },
        )
        val radky = TextovaUctenka.vykresliAscii(u, p.znakuNaRadek).split('\n')
        val pravitko = "1234567890".repeat(p.znakuNaRadek / VELKY_DILEK + 1).take(p.znakuNaRadek)
        return listOf(radkyTextu(listOf(pravitko) + radky))
    }

    private fun rastrove(p: ProfilTiskarny, t: TextyZkusebniStranky, kreslic: KreslicRastru): List<Blok> {
        val w = p.sirkaBodu
        fun obraz(plan: PlanRastru, preskakovat: Boolean = p.preskakovatPrazdne) =
            Blok(plan.vyska) { EscPos.rastr(plan, w, p.prikazRastru, preskakovat) }

        fun napis(vararg radky: Radek) = obraz(kreslic.plan(Uctenka(radky.toList()), w))
        return listOf(
            napis(Radek.Nadpis(t.nadpis), Radek.Text(t.pangram)),
            obraz(plan(w, VYSKA_PRAVITKA) { x, y -> pravitko(x, y) }),
            obraz(plan(w, VYSKA_OBRAZCE) { x, y -> ramecek(x, y, w, VYSKA_OBRAZCE) }),
            obraz(plan(w, VYSKA_OBRAZCE) { x, y -> sachovnice(x, y, w) }),
            // Horní pár značek: mezera z `ESC J`; dolní pár: mezera z prázdných řádků rastru (nikdy `ESC J`).
            obraz(plan(w, VYSKA_ZNACKY) { _, y -> y >= VYSKA_ZNACKY - TLOUSTKA }, preskakovat = false),
            Blok(MEZERA_ZNACEK) { EscPos.posuv(MEZERA_ZNACEK) },
            obraz(plan(w, VYSKA_ZNACKY) { _, y -> y < TLOUSTKA }, preskakovat = false),
            obraz(plan(w, 2 * VYSKA_ZNACKY + MEZERA_ZNACEK) { _, y -> dolniZnacky(y) }, preskakovat = false),
            napis(*parametry(p, t).map { Radek.Text(it) }.toTypedArray()),
        )
    }

    private fun pravitko(x: Int, y: Int): Boolean {
        if (y >= VYSKA_PRAVITKA - TLOUSTKA) return true
        val vyskaDilku = if (x % (KROK_PRAVITKA * VELKY_DILEK) == 0) DLOUHY_DILEK else KRATKY_DILEK
        return x % KROK_PRAVITKA == 0 && y >= VYSKA_PRAVITKA - vyskaDilku
    }

    private fun ramecek(x: Int, y: Int, sirka: Int, vyska: Int) =
        x < TLOUSTKA || x >= sirka - TLOUSTKA || y < TLOUSTKA || y >= vyska - TLOUSTKA

    /** Levá polovina šachovnice, pravá diagonála. */
    private fun sachovnice(x: Int, y: Int, sirka: Int): Boolean {
        val pulka = sirka / 2
        if (x < pulka) return (x / POLE + y / POLE) % 2 == 0
        return kotlin.math.abs((x - pulka) * VYSKA_OBRAZCE / (sirka - pulka) - y) < TLOUSTKA
    }

    private fun dolniZnacky(y: Int): Boolean = y in VYSKA_ZNACKY - TLOUSTKA until VYSKA_ZNACKY ||
        y in VYSKA_ZNACKY + MEZERA_ZNACEK until VYSKA_ZNACKY + MEZERA_ZNACEK + TLOUSTKA

    /** Obrazec kreslený v common: [cerny] pro bod (x, y). */
    private fun plan(sirka: Int, vyska: Int, cerny: (x: Int, y: Int) -> Boolean) = PlanRastru(vyska) { odY, h ->
        val naRadek = sirka / BITU
        val vystup = ByteArray(naRadek * h)
        for (y in 0 until h) {
            for (x in 0 until sirka) {
                if (cerny(x, odY + y)) {
                    val i = y * naRadek + x / BITU
                    vystup[i] = (vystup[i].toInt() or (NEJVYSSI_BIT shr (x % BITU))).toByte()
                }
            }
        }
        vystup
    }
}
