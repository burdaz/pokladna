package cz.ok3nko.pokladna.pozadi

import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.prostredi.DruhProcesu
import cz.ok3nko.pokladna.prostredi.druhProcesu

// Čisté funkce a konstanty práce na pozadí (docs/32 kap. 7.4); bez závislosti na WorkManageru, testované na hostiteli.

internal const val K_PROSTREDI = "p"
internal const val K_SPOUSTEC = "s"
internal const val K_CAS = "cas"

internal const val PREFIX_DOSLANI = "eet-doslani-"
internal const val PREFIX_SIT = "eet-sit-"
internal const val PREFIX_POJISTKA = "eet-pojistka-"
internal const val PREFIX_UPOZORNENI = "eet-upozorneni-"

/** Tag práce upozornění nese čas hranice (s od epochy); stejný čas = stejná hranice (kap. 7.8). */
internal fun tagCasu(casS: Long): String = "cas:$casS"

/**
 * Jen hlavní proces smí startovat graf, DB a práci na pozadí (docs/32 kap. 7.7). `null` = nejisté = ne.
 * Druh procesu se odvozuje jen v adaptéru pojistky ([druhProcesu]); zkušební proces (`:zkouska`) hlavní není.
 */
fun jeHlavniProces(nazevProcesu: String?, balicek: String): Boolean =
    druhProcesu(nazevProcesu, balicek) == DruhProcesu.HLAVNI

/** Spouštěč ze vstupu workeru explicitním `when` (ne `valueOf`); neznámý = `null` → `failure`. */
internal fun spoustecZVstupu(hodnota: String?): Spoustec? = when (hodnota) {
    "PLAN" -> Spoustec.PLAN
    "POZADI" -> Spoustec.POZADI
    "SIT" -> Spoustec.SIT
    else -> null
}

/** Název spouštěče pro vstup workeru (jen tři povolené). */
internal fun vstupSpoustece(s: Spoustec): String = when (s) {
    Spoustec.PLAN -> "PLAN"
    Spoustec.POZADI -> "POZADI"
    Spoustec.SIT -> "SIT"
    else -> error("Spouštěč ${s.kod} se na pozadí nepoužívá")
}
