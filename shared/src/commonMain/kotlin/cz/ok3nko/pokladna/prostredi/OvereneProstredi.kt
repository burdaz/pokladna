package cz.ok3nko.pokladna.prostredi

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.RezimDb

// Runtime pojistka prostředí (docs/27). Prostředí vzniká jen při shodě typu binárky a ID aplikace,
// cokoli jiného (i nejistota) je Zablokovano. Jediné místo vzniku OvereneProstredi je [OvereneProstredi.vyhodnot].

/** ID aplikace v release (Android `applicationId`, iOS `BUNDLE_ID`). Napevno, ne z Gradlu ani xcconfig. */
internal const val ID_PRODUKCE = "cz.ok3nko.pokladna"

/** ID ladicí instalace (Android `applicationIdSuffix`, iOS `BUNDLE_ID_SUFFIX[config=Debug]`). */
internal const val ID_LADICI = "cz.ok3nko.pokladna.debug"

/**
 * Surové vstupy pojistky z platformního adaptéru; `null` = nezjištěno.
 * [chybaCteni] = jen `simpleName` výjimky při čtení (bez zprávy).
 */
internal class VstupyPojistky(val ladiciBinarka: Boolean?, val idAplikace: String?, val chybaCteni: String? = null)

/** Důvod blokace; [kod] se ukazuje na chybové obrazovce (`PROSTŘEDÍ-P5`) a zapisuje do logu. */
enum class DuvodBlokace(val kod: String) {
    CHYBA_CTENI("P1"),
    TYP_NEZJISTEN("P2"),
    ID_NEZJISTENO("P3"),
    CIZI_ID("P4"),
    LADICI_BINARKA_PRODUKCNI_ID("P5"),
    VYDANI_BINARKA_LADICI_ID("P6"),
}

/** Povolená dvojice prostředí + režim DB (R22). */
data class PovolenaDb(val prostredi: EetEnvironment, val rezim: RezimDb)

/**
 * Jediný zdroj prostředí pro DB a odesílač. Vzniká jen ve [vyhodnot]; záměrně ne `data class`
 * (`copy` by obešla konstruktor). Privátní konstruktor je pojistka proti omylu, ne bezpečnostní hranice.
 */
class OvereneProstredi private constructor(val prostredi: EetEnvironment) {

    val jeLadici: Boolean get() = prostredi == EetEnvironment.PLAYGROUND

    /**
     * Povolené DB procesu (R22). Debug: {PG/PLNY} (vývojářský režim se ignoruje). Release: {PRODUKCE/PLNY},
     * s [vyvojarskyRezim] navíc {PG/JEN_OVERENI} – nikdy PG/PLNY v release, nikdy PRODUKCE v debug.
     * PG/JEN_OVERENI v release žije jen ve scope vývojářského režimu (fáze 4), nikdy v kořenovém grafu.
     */
    fun povoleneDb(vyvojarskyRezim: Boolean): Set<PovolenaDb> = when (prostredi) {
        EetEnvironment.PLAYGROUND -> setOf(PovolenaDb(EetEnvironment.PLAYGROUND, RezimDb.PLNY))

        EetEnvironment.PRODUKCE -> if (vyvojarskyRezim) {
            setOf(
                PovolenaDb(EetEnvironment.PRODUKCE, RezimDb.PLNY),
                PovolenaDb(EetEnvironment.PLAYGROUND, RezimDb.JEN_OVERENI),
            )
        } else {
            setOf(PovolenaDb(EetEnvironment.PRODUKCE, RezimDb.PLNY))
        }
    }

    override fun toString(): String = "OvereneProstredi($prostredi)"

    internal companion object {
        /**
         * Rozhodovací tabulka docs/27 kap. 3. Čistá, nikdy nehází. Povoleno ⇔ (debug, ID_LADICI) nebo
         * (release, ID_PRODUKCE); porovnání ID přesné (`==`, bez trim, citlivé na velikost písmen).
         */
        fun vyhodnot(v: VstupyPojistky): StavStartu {
            val typ = when (v.ladiciBinarka) {
                true -> TYP_DEBUG
                false -> TYP_RELEASE
                null -> TYP_NEZNAMY
            }
            val prostredi = when {
                v.chybaCteni != null -> null
                v.ladiciBinarka == true && v.idAplikace == ID_LADICI -> EetEnvironment.PLAYGROUND
                v.ladiciBinarka == false && v.idAplikace == ID_PRODUKCE -> EetEnvironment.PRODUKCE
                else -> null
            }
            return if (prostredi != null) {
                StavStartu.Povoleno(OvereneProstredi(prostredi), typ)
            } else {
                StavStartu.Zablokovano(duvodBlokace(v), typ)
            }
        }

        /** Pořadí: chyba čtení → typ null → ID null → ID mimo {produkční, ladicí} → nesoulad. */
        private fun duvodBlokace(v: VstupyPojistky): DuvodBlokace = when {
            v.chybaCteni != null -> DuvodBlokace.CHYBA_CTENI
            v.ladiciBinarka == null -> DuvodBlokace.TYP_NEZJISTEN
            v.idAplikace == null -> DuvodBlokace.ID_NEZJISTENO
            v.idAplikace != ID_PRODUKCE && v.idAplikace != ID_LADICI -> DuvodBlokace.CIZI_ID
            v.idAplikace == ID_PRODUKCE -> DuvodBlokace.LADICI_BINARKA_PRODUKCNI_ID
            else -> DuvodBlokace.VYDANI_BINARKA_LADICI_ID
        }
    }
}

internal const val TYP_DEBUG = "debug"
internal const val TYP_RELEASE = "release"
internal const val TYP_NEZNAMY = "?"

/** Výsledek pojistky při startu procesu; v grafu Koinu je vždy (oba grafy). */
sealed interface StavStartu {
    /** Typ binárky: `debug` | `release` | `?`. */
    val typBinarky: String

    class Povoleno internal constructor(val overene: OvereneProstredi, override val typBinarky: String) : StavStartu {
        override fun toString(): String = "Povoleno(${overene.prostredi}, $typBinarky)"
    }

    data class Zablokovano(val duvod: DuvodBlokace, override val typBinarky: String) : StavStartu
}
