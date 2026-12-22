package cz.ok3nko.pokladna.export

import cz.ok3nko.pokladna.core.export.PrekazkaUplnosti
import cz.ok3nko.pokladna.core.mazani.MazaniVysledek
import cz.ok3nko.pokladna.jadro.NavrhRoku

/** Podle čeho UI vybere texty upozornění, výsledku a karty po sdílení (docs/41 E5); nový druh přidá vlastní hodnotu. */
enum class DruhTextuExportu { ROCNI, NEUPLNY, UZAVERKY, ZALOHA }

/**
 * Zmrazený příkaz exportu (docs/36 kap. 3.1): do `SavedStateHandle` jde jen [zakoduj]ný druh a parametry (rok, id),
 * nikdy bajty, URI ani cesty. [druhTextu] vybírá texty (docs/41 E5, E6).
 */
sealed interface PrikazExportu {
    val druhTextu: DruhTextuExportu

    /** Úplný roční export; [exportId] `null` = ještě nezaložený (nebo vynucený nový). */
    data class Rocni(val rok: Int, val exportId: Long?) : PrikazExportu {
        override val druhTextu get() = DruhTextuExportu.ROCNI
    }

    /**
     * Čerstvá kopie úplného exportu před smazáním roku (docs/48 kap. 5): generuje se jako [Rocni], ale po zpětném
     * přečtení z cíle ji ověřuje `RocniMazani.navrh`; vlastní klíč, aby se nepotkala s ukládáním z Exportu.
     */
    data class KopiePredMazanim(val rok: Int, val exportId: Long?) : PrikazExportu {
        override val druhTextu get() = DruhTextuExportu.ROCNI
    }

    data class RocniNeuplny(val rok: Int) : PrikazExportu {
        override val druhTextu get() = DruhTextuExportu.NEUPLNY
    }

    /** Všechny uzávěrky (`od = do = null`, EX1b). */
    data object Uzaverky : PrikazExportu {
        override val druhTextu get() = DruhTextuExportu.UZAVERKY
    }

    /** Záloha dat pokladny (docs/41); nese jen druh, stav přípravy (čas, otisk, max id) je v `export.stav`. */
    data object Zaloha : PrikazExportu {
        override val druhTextu get() = DruhTextuExportu.ZALOHA
    }

    fun zakoduj(): String = when (this) {
        is Rocni -> "R:$rok:${exportId ?: ""}"
        is KopiePredMazanim -> "M:$rok:${exportId ?: ""}"
        is RocniNeuplny -> "N:$rok"
        Uzaverky -> "U"
        Zaloha -> "Z"
    }

    companion object {
        /** `null` = neznámý nebo porušený zápis (stav se zahodí). */
        fun dekoduj(s: String?): PrikazExportu? {
            val c = s?.split(':') ?: return null
            return when (c.firstOrNull()) {
                "R" -> rocni(c)
                "M" -> rocni(c)?.let { KopiePredMazanim(it.rok, it.exportId) }
                "N" -> c.getOrNull(1)?.toIntOrNull()?.let { RocniNeuplny(it) }
                "U" -> Uzaverky
                "Z" -> Zaloha
                else -> null
            }
        }

        private fun rocni(c: List<String>): Rocni? {
            val rok = c.getOrNull(1)?.toIntOrNull()
            val idText = c.getOrNull(2).orEmpty()
            val id = idText.toLongOrNull()
            // prázdné id = ještě nezaložený export; nečíselné id je porušený zápis
            return if (rok == null || (idText.isNotEmpty() && id == null)) null else Rocni(rok, id)
        }
    }
}

/** Kam má výsledek jít. */
enum class CilAkce { ULOZIT, SDILET }

/** Jak tok skončil úspěšně. */
sealed interface VysledekToku {
    /** Soubor je zpětně přečtený a shodný s exportem; [otisk8] = prvních 8 znaků SHA-256 (rok nese příkaz). */
    data class Overeno(val otisk8: String) : VysledekToku

    /** Kopie před smazáním roku je zpětně přečtená a shodná; [navrh] smazání drží jen paměť (docs/48 kap. 5). */
    class KopieZkontrolovana(val navrh: NavrhRoku) : VysledekToku

    /** Uloženo a délka souhlasí (neúplný export, uzávěrky). */
    data object Ulozeno : VysledekToku

    /** Záloha uložena, ale kontrola obnovitelnosti nalezla důvod odmítnutí při obnově (docs/41 kap. 3.1). */
    data object UlozenoSVarovanim : VysledekToku

    /** Kopie předaná systémovému sdílení; [ptatSe] = zobrazit kartu „Uložili jste soubor mimo telefon?“. */
    data class Sdileno(val ptatSe: Boolean, val velikostBajtu: Long = 0, val varovani: Boolean = false) : VysledekToku
}

/** Všechny chyby toku s vlastním textem (docs/40 kap. 4.2, 4.7); bez textů výjimek a hodnot z DB. */
sealed interface ChybaToku {
    data object Neexistuje : ChybaToku

    data class NeniUplny(val prekazky: Set<PrekazkaUplnosti>) : ChybaToku

    /** `zapisRocni`, `potvrd`, `overUlozeny` → [Vytvořit nový export]. */
    data object Zastaraly : ChybaToku

    data object ChybaProgramu : ChybaToku

    /** Generování přesáhlo 64 MiB. */
    data object PrilisVelky : ChybaToku

    /** Zpětné čtení přesáhlo limit nebo paměť. */
    data object PrilisVelkyPriOvereni : ChybaToku

    /** `zapisRocni`: obsah roku se od prvního exportu změnil → [Vytvořit nový export]. */
    data object ObsahSeZmenil : ChybaToku

    /** `overUlozeny`: uložený soubor se liší od exportu. */
    data object UlozenyNeodpovida : ChybaToku

    data class NekonzistentniRada(val rok: Int, val z: Int) : ChybaToku

    /** Id tržby jen do logu. */
    data object NekonzistentniData : ChybaToku

    data object Priprava : ChybaToku

    data object JenOvereni : ChybaToku

    data object NeverohodnyCas : ChybaToku

    data object DbNedostupna : ChybaToku

    data object Neocekavana : ChybaToku

    /** Zápis do cíle selhal; soubor v cíli může být neúplný. */
    data object Zapis : ChybaToku

    /** Zápis prošel, zpětné čtení selhalo (ověření neproběhlo). */
    data object Cteni : ChybaToku

    /** Zbytek starého obsahu v cíli (délka nesedí). */
    data object Zbytek : ChybaToku

    data object Vyprselo : ChybaToku

    /** Obnova po smrti procesu ve fázi zápisu nebo ověření; nic se neopakuje. */
    data object Preruseno : ChybaToku

    /** Tentýž příkaz se právě ukládá do jiného cíle; do nově vybraného souboru se nic nezapsalo. */
    data object JizBezi : ChybaToku

    data object Nepodporovano : ChybaToku

    data object NeplatnyCil : ChybaToku

    data object NeplatnyNazev : ChybaToku

    data object SdileniSelhalo : ChybaToku

    /** `RocniMazani.navrh` nad přečtenou kopií nevydal návrh; [vysledek] není `Ok`. */
    data class KopieOdmitnuta(val vysledek: MazaniVysledek<Nothing>) : ChybaToku

    /** Záloha: volné místo nestačí, [mb] = kolik uvolnit alespoň (zaokrouhleno nahoru). */
    data class MaloMista(val mb: Long) : ChybaToku

    /** Záloha překročila limit formátu (manifest, DB, ZIP 64 MiB). */
    data object ZalohaPrilisVelka : ChybaToku

    /** Kontrola snímku nebo ZIPu selhala; důvod jen v logu. */
    data object ZalohaKontrola : ChybaToku

    /** Úložiště vrátilo jiný obsah, než se zapsalo (záloha). */
    data object ZalohaNeshoda : ChybaToku
}

/** Rok příkazu pro texty (u příkazu bez roku `null`); obecná část toku rok nezná. */
fun PrikazExportu.rokNeboNull(): Int? = when (this) {
    is PrikazExportu.Rocni -> rok
    is PrikazExportu.KopiePredMazanim -> rok
    is PrikazExportu.RocniNeuplny -> rok
    PrikazExportu.Uzaverky, PrikazExportu.Zaloha -> null
}
