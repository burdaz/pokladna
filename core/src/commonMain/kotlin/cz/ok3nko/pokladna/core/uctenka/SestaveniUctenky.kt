package cz.ok3nko.pokladna.core.uctenka

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.prodej.NazvyDoplnku

/**
 * Sestavení účtenky (docs/34 kap. 6). Totální: z libovolného [Vydani] vzniká účtenka, předpoklady (popis u tržby bez
 * položek, existence prodejce) hlídá port [EvidenceUctenek]. Obsah je strukturovaný a nezávislý na šířce.
 */
object SestaveniUctenky {
    private const val TISICIN_KUS = 1000L

    fun sestav(v: Vydani, t: TextyUctenky): Uctenka {
        val d = v.doklad
        val test = d.prostredi == EetEnvironment.PLAYGROUND
        val r = mutableListOf<Radek>()
        if (test) r += Radek.Upozorneni(t.testovaciProstredi)
        if (v.jeKopie) r += Radek.Upozorneni(t.kopie)
        hlavicka(v, t, r)
        r += Radek.Oddelovac
        if (d.typ == TypTrzby.STORNO) {
            r += Radek.Text(d.puvodniPoradCis?.let { "${t.stornoDokladu} $it" } ?: t.stornoVraceni, tucne = true)
        }
        r += Radek.Hodnota("${t.doklad} ${d.poradCis}", FormatUctenky.datum(d.datTrzby))
        r += Radek.Oddelovac
        polozky(v, t, r)
        r += Radek.Oddelovac
        r += Radek.Hodnota(t.celkem, "${FormatUctenky.castka(d.celkem.hodnota)} ${t.mena}", tucne = true)
        platba(v, t, r)
        r += Radek.Oddelovac
        eet(v, t, r)
        v.prodejce.paticka?.let {
            r += Radek.Oddelovac
            r += Radek.Text(it, Zarovnani.STRED)
        }
        if (test) r += Radek.Upozorneni(t.testovaciProstredi)
        return Uctenka(r)
    }

    private fun hlavicka(v: Vydani, t: TextyUctenky, r: MutableList<Radek>) {
        val p = v.prodejce
        r += Radek.Nadpis(p.jmeno)
        val ico = p.ico?.let { "${t.ico} $it · " } ?: ""
        r += Radek.Text(ico + t.neplatceDph, Zarovnani.STRED)
        r += Radek.Text(p.adresa, Zarovnani.STRED)
        p.provozovna?.let { r += Radek.Text(it, Zarovnani.STRED) }
    }

    private fun polozky(v: Vydani, t: TextyUctenky, r: MutableList<Radek>) {
        val d = v.doklad
        if (v.polozky.isEmpty()) {
            r += Radek.Polozka(popisBezPolozek(v, t), null, FormatUctenky.castka(d.celkem.hodnota))
            return
        }
        for ((i, p) in v.polozky.withIndex()) {
            val castka = FormatUctenky.castka(p.cenaCelkem.hodnota)
            val doplnek = i == v.polozky.lastIndex && p.mnozstviTisicin == TISICIN_KUS && NazvyDoplnku.jeDoplnek(p.nazev)
            r += when {
                doplnek -> Radek.Hodnota(p.nazev, castka)

                p.mnozstviTisicin == TISICIN_KUS && p.cenaJednotkova == p.cenaCelkem -> Radek.Polozka(p.nazev, null, castka)

                else -> Radek.Polozka(
                    p.nazev,
                    "${FormatUctenky.mnozstvi(p.mnozstviTisicin)} × ${FormatUctenky.castka(p.cenaJednotkova.hodnota)}",
                    castka,
                )
            }
        }
    }

    /** Popis tržby bez položek: zadaný popis, u storna výchozí „Vrácení k dokladu č. X“ (U9). */
    private fun popisBezPolozek(v: Vydani, t: TextyUctenky): String {
        val d = v.doklad
        return v.popisSortimentu ?: when {
            d.typ != TypTrzby.STORNO -> t.zbozi
            d.puvodniPoradCis != null -> "${t.vraceniKDokladu} ${d.puvodniPoradCis}"
            else -> t.vraceni
        }
    }

    private fun platba(v: Vydani, t: TextyUctenky, r: MutableList<Radek>) {
        val d = v.doklad
        val storno = d.typ == TypTrzby.STORNO
        val hotove = velikost(d.hotove.hodnota)
        val qr = velikost(d.qr.hodnota)
        val popisHotove = if (storno) t.vracenoHotove else t.zaplacenoHotove
        val popisQr = if (storno) t.vracenoQr else t.zaplacenoQr
        when {
            hotove > 0 && qr > 0 -> {
                r += Radek.Hodnota(popisHotove, "${FormatUctenky.castka(hotove)} ${t.mena}")
                r += Radek.Hodnota(popisQr, "${FormatUctenky.castka(qr)} ${t.mena}")
            }

            qr > 0 -> r += Radek.Text(popisQr)

            else -> r += Radek.Text(popisHotove)
        }
        d.vsPlatby?.let { r += Radek.Text("${t.platbaQrVs} $it") }
    }

    private fun velikost(h: Long) = if (h < 0) -h else h

    private fun eet(v: Vydani, t: TextyUctenky, r: MutableList<Radek>) {
        val d = v.doklad
        val pok = d.pok
        if (d.stavEet == StavEet.POTVRZENA && pok != null) {
            r += Radek.Kod(t.eetPok, pok)
        } else {
            r += Radek.Text(t.eetCeka, Zarovnani.STRED)
        }
        r += Radek.Text("${t.ej} ${d.idJednotky} · ${t.pokladna} ${d.idPokl}", Zarovnani.STRED)
        if (v.zobrazitEic) r += Radek.Text("${t.eic} ${d.eicPopl}", Zarovnani.STRED)
    }
}
