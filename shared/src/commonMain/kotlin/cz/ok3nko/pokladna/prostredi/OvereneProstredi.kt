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
 * Druh procesu (docs/45 kap. 3.1); určuje ho jen platformní adaptér pojistky. Android z názvu procesu; iOS má proces
 * jeden a [ZKOUSKA] dostane jen zkušební graf (docs/56 kap. 3.5).
 */
internal enum class DruhProcesu { HLAVNI, ZKOUSKA, JINY }

/**
 * Odkud je aplikace nainstalovaná (docs/54 kap. 4.1). Do ostrého provozu pustí release binárku jen [OBCHOD]
 * a [NEPOUZIVA_SE].
 */
internal enum class InstalaceIos {
    /** iOS: instalace z App Storu nebo TestFlightu (bez vývojového profilu). */
    OBCHOD,

    /** iOS: instalace z Xcode (s vývojovým profilem). */
    VYVOJOVA,

    /** iOS: binárka přeložená pro simulátor. */
    SIMULATOR,

    /** iOS: aplikace pro iPhone spuštěná na Macu. */
    MAC,

    /** iOS: nešlo ověřit (fail-closed). */
    NEZJISTENO,

    /** Jen Android: instalace se nezjišťuje. */
    NEPOUZIVA_SE,
}

/**
 * Surové vstupy pojistky z platformního adaptéru; `null` = nezjištěno.
 * [chybaCteni] = jen `simpleName` výjimky při čtení (bez zprávy). [druhProcesu], [instalace] a [zkouskaVGrafu] jsou
 * povinné, bez výchozí hodnoty.
 *
 * [zkouskaVGrafu] = zkouška na této platformě neběží ve vlastním procesu, ale jako izolovaný graf vedle ostrého
 * (iOS `true`, Android `false`; docs/56 kap. 3.5). [druhProcesu] pak znamená druh grafu.
 */
internal class VstupyPojistky(
    val ladiciBinarka: Boolean?,
    val idAplikace: String?,
    val chybaCteni: String? = null,
    val druhProcesu: DruhProcesu,
    val instalace: InstalaceIos,
    val zkouskaVGrafu: Boolean,
)

/** Důvod blokace; [kod] se ukazuje na chybové obrazovce (`PROSTŘEDÍ-P5`) a zapisuje do logu. */
enum class DuvodBlokace(val kod: String) {
    CHYBA_CTENI("P1"),
    TYP_NEZJISTEN("P2"),
    ID_NEZJISTENO("P3"),
    CIZI_ID("P4"),
    LADICI_BINARKA_PRODUKCNI_ID("P5"),
    VYDANI_BINARKA_LADICI_ID("P6"),

    /** Zkušební **proces** v ladicí binárce: playground by otevřely dva procesy (docs/45 kap. 3.1); jen Android. */
    ZKOUSKA_V_LADICI_BINARCE("P7"),

    /** Jiný než hlavní a zkušební proces: nic se nespustí (jako dnes). */
    JINY_PROCES("P8"),

    /** Vydaná binárka na simulátoru. */
    PRODUKCE_NA_SIMULATORU("P9"),

    /** Vydaná binárka na Macu. */
    PRODUKCE_NA_MACU("P10"),

    /** Vydaná binárka nainstalovaná z Xcode. */
    VYVOJOVA_INSTALACE("P11"),

    /** Vydaná binárka, u které nešlo ověřit původ instalace. */
    INSTALACE_NEZJISTENA("P12"),
}

/** Provoz procesu (docs/45 kap. 3.1); vzniká jen ve [OvereneProstredi.vyhodnot]. */
enum class Provoz {
    /** Hlavní proces ladicí binárky: playground, vývoj. */
    VYVOJ,

    /** Hlavní proces vydané binárky: PRODUKCE. */
    OSTRY,

    /**
     * Zkouška: zkušební proces vydané binárky (Android), nebo zkušební graf (iOS, i v ladicí binárce). DB playground,
     * nikdy neodesílá ani nepodepisuje.
     */
    ZKUSEBNI,
}

/** Povolená dvojice prostředí + režim DB (R22). */
data class PovolenaDb(val prostredi: EetEnvironment, val rezim: RezimDb)

/**
 * Jediný zdroj prostředí pro DB a odesílač. Vzniká jen ve [vyhodnot]; záměrně ne `data class`
 * (`copy` by obešla konstruktor). Privátní konstruktor je pojistka proti omylu, ne bezpečnostní hranice.
 */
class OvereneProstredi private constructor(val prostredi: EetEnvironment, val provoz: Provoz) {

    /** Ladicí chování (logy, diagnostika, kontrola `.p12`): jen vývoj, ne zkouška ve vydané aplikaci. */
    val jeLadici: Boolean get() = provoz == Provoz.VYVOJ

    val jeZkusebni: Boolean get() = provoz == Provoz.ZKUSEBNI

    /** Testovací chování UI (pruh, popisky): cokoli kromě ostrého provozu. */
    val jeTest: Boolean get() = provoz != Provoz.OSTRY

    /**
     * Povolené DB procesu (R22, docs/45 kap. 3.1). Vývoj a zkouška: {PG/PLNY}; ostrý provoz: {PRODUKCE/PLNY}.
     * Nikdy PRODUKCE ve vývoji ani ve zkoušce, nikdy PG/PLNY v ostrém provozu.
     */
    fun povoleneDb(): Set<PovolenaDb> = when (provoz) {
        Provoz.VYVOJ, Provoz.ZKUSEBNI -> setOf(PovolenaDb(EetEnvironment.PLAYGROUND, RezimDb.PLNY))
        Provoz.OSTRY -> setOf(PovolenaDb(EetEnvironment.PRODUKCE, RezimDb.PLNY))
    }

    override fun toString(): String = "OvereneProstredi($prostredi, $provoz)"

    internal companion object {
        /**
         * Rozhodovací tabulka docs/27 kap. 3. Čistá, nikdy nehází. Povoleno ⇔ (debug, ID_LADICI) nebo
         * (release, ID_PRODUKCE); porovnání ID přesné (`==`, bez trim, citlivé na velikost písmen). Vydaná binárka
         * navíc musí mít povolenou instalaci (docs/54 kap. 4.3), i pro zkoušku; ladicí ne.
         *
         * Pořadí blokací: nejdřív [duvodBlokace] (P1–P8), teprve pak [duvodInstalace] (P9–P12).
         */
        fun vyhodnot(v: VstupyPojistky): StavStartu {
            val typ = when (v.ladiciBinarka) {
                true -> TYP_DEBUG
                false -> TYP_RELEASE
                null -> TYP_NEZNAMY
            }
            val provoz = provozPro(v)
                ?: return StavStartu.Zablokovano(duvodBlokace(v), typ)
            // podle binárky, ne podle provozu: zkouška v ladicí binárce (iOS) běží i na simulátoru (docs/56 kap. 3.5)
            val instalace = if (v.jeLadici()) null else duvodInstalace(v.instalace)
            return if (instalace == null) {
                StavStartu.Povoleno(OvereneProstredi(prostrediProvozu(provoz), provoz), typ)
            } else {
                StavStartu.Zablokovano(instalace, typ)
            }
        }

        /** Důvod blokace vydané binárky podle původu instalace; `null` = smí běžet. Bez `else` schválně. */
        private fun duvodInstalace(instalace: InstalaceIos): DuvodBlokace? = when (instalace) {
            InstalaceIos.OBCHOD, InstalaceIos.NEPOUZIVA_SE -> null
            InstalaceIos.SIMULATOR -> DuvodBlokace.PRODUKCE_NA_SIMULATORU
            InstalaceIos.MAC -> DuvodBlokace.PRODUKCE_NA_MACU
            InstalaceIos.VYVOJOVA -> DuvodBlokace.VYVOJOVA_INSTALACE
            InstalaceIos.NEZJISTENO -> DuvodBlokace.INSTALACE_NEZJISTENA
        }

        private fun VstupyPojistky.jeLadici(): Boolean = ladiciBinarka == true && idAplikace == ID_LADICI

        /** Tabulka docs/45 kap. 3.1 a docs/56 kap. 3.5: vstupy → provoz; vše ostatní je blokace (`null`). */
        private fun provozPro(v: VstupyPojistky): Provoz? {
            val ladici = v.jeLadici()
            val vydani = v.ladiciBinarka == false && v.idAplikace == ID_PRODUKCE
            return when {
                v.chybaCteni != null -> null
                ladici && v.druhProcesu == DruhProcesu.HLAVNI -> Provoz.VYVOJ
                ladici && v.druhProcesu == DruhProcesu.ZKOUSKA && v.zkouskaVGrafu -> Provoz.ZKUSEBNI
                vydani && v.druhProcesu == DruhProcesu.HLAVNI -> Provoz.OSTRY
                vydani && v.druhProcesu == DruhProcesu.ZKOUSKA -> Provoz.ZKUSEBNI
                else -> null
            }
        }

        /** Prostředí DB a odesílače: ostrý provoz PRODUKCE, vývoj i zkouška PLAYGROUND (zkouška neodesílá). */
        private fun prostrediProvozu(provoz: Provoz): EetEnvironment = when (provoz) {
            Provoz.OSTRY -> EetEnvironment.PRODUKCE
            Provoz.VYVOJ, Provoz.ZKUSEBNI -> EetEnvironment.PLAYGROUND
        }

        /**
         * Pořadí: chyba čtení → typ null → ID null → ID mimo {produkční, ladicí} → nesoulad typu a ID → druh procesu
         * (zkouška v ladicí binárce, jiný proces).
         */
        private fun duvodBlokace(v: VstupyPojistky): DuvodBlokace = when {
            v.chybaCteni != null -> DuvodBlokace.CHYBA_CTENI
            v.ladiciBinarka == null -> DuvodBlokace.TYP_NEZJISTEN
            v.idAplikace == null -> DuvodBlokace.ID_NEZJISTENO
            v.idAplikace != ID_PRODUKCE && v.idAplikace != ID_LADICI -> DuvodBlokace.CIZI_ID
            v.idAplikace == ID_PRODUKCE && v.ladiciBinarka == true -> DuvodBlokace.LADICI_BINARKA_PRODUKCNI_ID
            v.idAplikace == ID_LADICI && v.ladiciBinarka == false -> DuvodBlokace.VYDANI_BINARKA_LADICI_ID
            v.druhProcesu == DruhProcesu.ZKOUSKA -> DuvodBlokace.ZKOUSKA_V_LADICI_BINARCE
            else -> DuvodBlokace.JINY_PROCES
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
