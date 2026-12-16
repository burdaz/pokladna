package cz.ok3nko.pokladna.core.export

import cz.ok3nko.pokladna.core.db.Uzaverka as RadekUzaverky

/**
 * Soubor exportu uzávěrek (docs/35 kap. 7.1): stejný formát jako export čísel (BOM, `;`, CRLF, texty v uvozovkách
 * a neutralizované, částky `-?[0-9]+,[0-9]{2}`, časy ISO s offsetem Prahy), ale vlastní hlavička. Řádek `EXPORT`
 * (metadata) a pak řádek `UZAVERKA` na každou uzávěrku podle id.
 */
internal object UzaverkyCsv {
    /** Názvy sloupců verze 1; `typ_radku` první, `info` poslední. */
    val SLOUPCE = listOf(
        "typ_radku", "id", "vytvoreno", "trzba_po", "trzba_do", "cas_od", "cas_do", "pocet_prodeju", "pocet_storen",
        "prodej_hotove_kc", "prodej_qr_kc", "storno_hotove_kc", "storno_prevod_kc", "vratky_bez_vazby_kc",
        "pocet_propadlych", "eet_potvrzeno", "eet_ceka", "eet_odmitnuto", "fronta_ceka", "fronta_odmitnuto",
        "fronta_po24h", "fronta_po48h", "fronta_blokace", "hotovost_pocatek_kc", "hotovost_konec_kc",
        "rozdil_hotovosti_kc", "verze", "info",
    )

    fun hlavicka(): String = SLOUPCE.joinToString(Csv.ODDELOVAC.toString()) + Csv.KONEC_RADKU

    fun metadata(info: String): String {
        val pole = Array(SLOUPCE.size) { "" }
        pole[0] = Csv.text("EXPORT")
        pole[SLOUPCE.size - 1] = Csv.text(info)
        return pole.joinToString(Csv.ODDELOVAC.toString()) + Csv.KONEC_RADKU
    }

    /**
     * Řádek uzávěrky. `rozdil_hotovosti_kc` = konec − (počátek + prodej hotově + storno hotově), když je počátek
     * i konec; blokace oddělené `|`.
     */
    fun radek(u: RadekUzaverky): String {
        val rozdil = if (u.hotovost_pocatek != null && u.hotovost_konec != null) {
            u.hotovost_konec - (u.hotovost_pocatek + u.prodej_hotove + u.storno_hotove)
        } else {
            null
        }
        val pole = listOf(
            Csv.text("UZAVERKA"), Csv.cislo(u.id), Csv.cas(u.vytvoreno), Csv.cislo(u.trzba_po), Csv.cislo(u.trzba_do),
            Csv.cas(u.cas_od), Csv.cas(u.cas_do), Csv.cislo(u.pocet_prodeju), Csv.cislo(u.pocet_storen),
            Csv.castka(u.prodej_hotove), Csv.castka(u.prodej_qr), Csv.castka(u.storno_hotove),
            Csv.castka(u.storno_prevod), Csv.castka(u.vratky_bez_vazby), Csv.cislo(u.pocet_propadlych),
            Csv.cislo(u.eet_potvrzeno), Csv.cislo(u.eet_ceka), Csv.cislo(u.eet_odmitnuto), Csv.cislo(u.fronta_ceka),
            Csv.cislo(u.fronta_odmitnuto), Csv.cislo(u.fronta_po24h), Csv.cislo(u.fronta_po48h),
            Csv.text(u.fronta_blokace?.replace(',', '|')), Csv.castka(u.hotovost_pocatek),
            Csv.castka(u.hotovost_konec), Csv.castka(rozdil), Csv.cislo(u.verze), "",
        )
        check(pole.size == SLOUPCE.size) { "Sloupce uzávěrky" }
        return pole.joinToString(Csv.ODDELOVAC.toString()) + Csv.KONEC_RADKU
    }
}
