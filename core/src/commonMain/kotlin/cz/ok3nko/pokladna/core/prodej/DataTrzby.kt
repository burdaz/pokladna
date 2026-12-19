package cz.ok3nko.pokladna.core.prodej

import cz.ok3nko.eet.model.TrzbaData
import cz.ok3nko.eet.odesilani.EetPriprava
import cz.ok3nko.eet.xml.EetXml
import cz.ok3nko.pokladna.core.model.Pokladna

/**
 * `<v4:Data>` tržby (docs/25 kap. 5.6): sestaví se **jednou** z aktuální konfigurace a času, uloží se k tržbě
 * a při odesílání se nemění (CLAUDE.md, EET). Kontroluje se stejnou funkcí jako v `priprav` (P6 A), takže
 * uložená Data `priprav` přijme. Nic z certifikátu se nepotřebuje.
 *
 * **Tvar Dat verze 1 musí zůstat rekonstruovatelný:** validátor obnovy ze zálohy (`zaloha/ValidatorEvidence`) Data
 * každé tržby znovu sestaví touto funkcí ze sloupců a porovná bajtově. Změna tvaru (pořadí, atributy, formát čísel
 * a času) by odmítla všechny dosavadní zálohy; nový tvar proto jen jako nová verze Dat s rozlišením podle záznamu,
 * ne přepsáním této funkce.
 */
internal object DataTrzby {
    /** v1 Data ~200 B; s rezervou pro obálku ≤ 12 000 B (kontrolor 8, požadavek PR 4). */
    const val LIMIT_B = 512

    /** `null` = Data neprošla (hodnota mimo masku XSD, délka) → `NeplatnaData`, číslo se nespotřebuje. */
    fun sestav(p: Pokladna, porad: String, datTrzby: Long, celkem: Long): String? {
        val xml = try {
            EetXml.dataElement(
                EetXml.dataAttributes(TrzbaData(p.eicPopl, p.idJednotky, p.idPokl, porad, datTrzby, celkem)),
            )
        } catch (@Suppress("SwallowedException") e: IllegalArgumentException) {
            return null // částka mimo rozsah EET (EetFormat.amount); hodnoty ani zprávu nelogovat
        }
        return xml.takeIf { it.encodeToByteArray().size <= LIMIT_B && EetPriprava.kontrolaDat(it) == null }
    }
}
