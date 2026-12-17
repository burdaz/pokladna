package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.eet.epochSecondsNow
import cz.ok3nko.eet.format.EetFormat
import kotlin.random.Random

/**
 * Vnitřní nastavení fronty pro testy (`HakyOtevreni.fronta`, op 15, bz 12): injektovaný reálný čas (`dat_odesl`),
 * UUID, náhoda backoffu, procesní podpis a zdroj ověření podpisu. Produkce (`PokladnaCore.otevri(p)`) používá vždy
 * výchozí hodnoty; zdroj ověření pak bere `PokladnaCore` povinně ze `ZdrojOvereniPodpisu.zdrojOvereniPro`.
 *
 * @param pasivni jen testy, které frontu netestují: první pokus, háček aktivace certifikátu, časovač ani přepočet
 *   stavu se nespouští
 *   (dávka na výslovné `zpracuj` běží)
 * @param zdrojOvereni jen testy (`ZdrojOvereniTest`); `null` = produkční výběr
 * @param branaB2OtevrenaTest jen testy (docs/37 kap. 10.3): fronta vyhodnotí bránu B-2 jako otevřenou
 *   (`PolitikaProstredi.vyhodnot(…, otevrenaTest)`), aby šla ověřit cesta PRODUKCE k `POTVRZENA` (trigger
 *   `trzba_potvrzeni_podpis`). Konstanty B-2 ani prodej v PRODUKCI se nemění; produkce vždy `false`. Od fáze 5
 *   (konstanty `true`) bez účinku; zůstává, aby testy kladné cesty platily i po případném zavření brány.
 */
internal class NastaveniFronty(
    val pasivni: Boolean = false,
    val realnyCas: () -> Long = ::epochSecondsNow,
    val uuid: () -> String = EetFormat::newUuid,
    val nahoda: Random = Random.Default,
    val podpis: PodpisProcesu = PodpisProcesu.VYCHOZI,
    val zdrojOvereni: ZdrojOvereniPodpisu? = null,
    val branaB2OtevrenaTest: Boolean = false,
)
