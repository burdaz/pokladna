package cz.ok3nko.pokladna.core

import cz.ok3nko.pokladna.core.rada.TokenVolby
import kotlin.random.Random

// Veřejné typy kroku 7 – detekce klonu instalace a restartu řady (docs/24 kap. 2.1). Kontrakt výpisů:
// toString() bez značky, instalace, aliasu, podkladu, `situace` a cest (bz N1; VypisyZarizeniTest).

/** Důvod rozhodnutí o zařízení (docs/24 kap. 4; `NOVA_DB` se vyhodnocuje jako první). */
enum class DuvodRozhodnuti {
    NOVA_DB,
    JINA_INSTALACE,
    ZNACKA_CHYBI,
    RESTART_RADY,

    /**
     * DB právě obnovená ze zálohy (docs/43 kap. 2.4): vždy nové Z, nikdy „původní telefon“; nezáleží na značce ani
     * trezoru. Vyhodnocuje se jako první, příznak `obnova.ceka_volba` se smaže ve stejné transakci jako volba Z.
     */
    OBNOVA,
}

/** Rozdíl řady (rok, Z) mezi DB ([vDb], `null` = řada v DB chybí) a trezorem ([vTrezoru]). */
data class RozdilRady(val rok: Int, val z: Int, val vDb: Long?, val vTrezoru: Long)

/**
 * Rozhodnutí o zařízení (docs/24 kap. 2.1): v PRODUKCI zastaví prodej (PR 5) do vyřešení, frontu nikdy.
 * Záměrně ne `data class`: identita (`===`) je součást kontraktu (`nactiVolbuZ`, `potvrdPuvodniTelefon`).
 *
 * @property rok aktuální rok podle hodin; `null` = hodiny nevěrohodné
 * @property aktualniZ `pokladna.cislo_zarizeni`; `null` = nenakonfigurováno
 * @property rozdily jen u [DuvodRozhodnuti.RESTART_RADY]
 * @property trezorNedostupny `NOVA_DB` při nedostupném trezoru (detekce neúplná)
 * @property puvodniTelefonPovolen [K1 A]: jen `ZNACKA_CHYBI` na Androidu – nikdy jako výchozí volba
 */
class RozhodnutiZarizeni internal constructor(
    val duvod: DuvodRozhodnuti,
    val rok: Int?,
    val aktualniZ: Int?,
    val rozdily: List<RozdilRady>,
    val trezorNedostupny: Boolean,
    val puvodniTelefonPovolen: Boolean,
    /** 16 hex (docs/24 kap. 7.3); nikdy do výpisu ani logu. */
    internal val situace: String,
) {
    /** Stejná situace (docs/24 kap. 8, op N-N1): nová instance vzniká jen při změně. */
    internal fun stejne(jine: RozhodnutiZarizeni): Boolean = duvod == jine.duvod && situace == jine.situace &&
        rozdily == jine.rozdily && trezorNedostupny == jine.trezorNedostupny

    override fun toString() =
        "RozhodnutiZarizeni($duvod, rok=$rok, z=$aktualniZ, rozdily=${rozdily.size}, trezor=${!trezorNedostupny})"
}

/** Výsledek `PokladnaCore.potvrdPuvodniTelefon` (docs/24 kap. 7.2). */
sealed interface PotvrzeniZarizeni {
    /** [znackaZapsana] = `false` → prodej stojí (značka čeká), zápis se opakuje; po restartu otázka znovu. */
    data class Potvrzeno(val znackaZapsana: Boolean) : PotvrzeniZarizeni

    /** Rozhodnutí už neplatí (`r !==` aktuální, nebo se změnil důvod či situace); nic se nezapsalo. */
    data object Neaktualni : PotvrzeniZarizeni

    /** DB zavřená; nic se nezapsalo. */
    data object Zavreno : PotvrzeniZarizeni

    /** Jiná výjimka; [typ] = jen název třídy (jako docs/22 Q10 A). */
    data class Chyba(val typ: String) : PotvrzeniZarizeni
}

/**
 * Zdroj vyloučeného Z (docs/24 kap. 5.2); fáze 4 přidá historii obnov a zálohy (aditivně). [OBSLUHA] = ruční
 * vyloučení obsluhou (dříve použitá Z, poslední číslo účtenky; docs/25 kap. 6.2) – vždy tvrdě.
 */
enum class ZdrojZ { DB_POKLADNA, DB_RADA, TREZOR, ODLOZENA_POKLADNA, ODLOZENA_RADA, OBSLUHA }

/** Vyloučené Z (docs/24 kap. 5.2): [tvrda] = nikdy nenabízet; měkké jen, dokud zbývá volné Z ([K4 A]). */
data class VyloucenaZ(val z: Int, val rok: Int?, val zdroj: ZdrojZ, val tvrda: Boolean)

/** Proč odložená DB nešla přečíst (docs/24 kap. 2.1, 5.3). */
enum class DuvodNecitelnosti {
    CHYBI_HLAVNI_SOUBOR,
    NENI_SOUBOR,
    PRILIS_VELKY,
    CASOVY_LIMIT,
    CHYBA_CTENI,
    NEZNAME_SCHEMA,
    JINE_PROSTREDI,
    NEVEROHODNA_DATA,

    /** K souboru existuje příznak nedokončeného odložení (op N-V2). */
    ODKLADANI_NEDOKONCENO,
}

/**
 * Ruční vyloučení Z obsluhou ([K3 A], [K6]; docs/25 kap. 6.2): [drivePouzitaZ] (1–9) a [posledniCislo] účtenky
 * (`RRZNNNNNNN` produkce) → `ZdrojZ.OBSLUHA` tvrdě (poslední číslo pro rok ≥ aktuální − 1). Zapíše se do auditu
 * volby a další volby ho čtou zpět. Hodnoty se ověří už při vzniku (`IllegalArgumentException`; UI ověří předem
 * přes [platneCislo]) – do auditu jde jen ověřené číslo (bezpecak).
 */
data class RucniVylouceni(val drivePouzitaZ: Set<Int> = emptySet(), val posledniCislo: String? = null) {
    init {
        require(drivePouzitaZ.all { it in Z_MIN..Z_MAX }) { "Číslo zařízení mimo 1–9" }
        require(posledniCislo == null || platneCislo(posledniCislo)) { "Neplatné číslo účtenky" }
    }

    companion object {
        private const val Z_MIN = 1
        private const val Z_MAX = 9
        private val CISLO = Regex("^(2[6-9]|[3-9][0-9])[1-9][0-9]{7}$")
        private const val ZACATEK_PORADI = 3

        /** Číslo účtenky produkce `RRZNNNNNNN` (R8): rok 2026–2099, Z 1–9, pořadí 1–9 999 999. */
        fun platneCislo(s: String): Boolean = CISLO.matches(s) && s.substring(ZACATEK_PORADI).toLong() > 0
    }
}

/** Neúplnost volby Z ([K3 A]: PR 5 pak Z automaticky nenabídne, prodejce potvrdí výslovně). */
sealed interface Neuplnost {
    /** [nazev] = název souboru (ne cesta). */
    data class OdlozenaNecitelna(val nazev: String, val duvod: DuvodNecitelnosti) : Neuplnost

    data class TrezorNedostupny(val kod: Int) : Neuplnost

    data object HodinyNeverohodne : Neuplnost

    /** Nepřečtené odložené DB (strop počtu souborů nebo celkový časový rozpočet). */
    data class Limit(val neprectenych: Int) : Neuplnost

    /**
     * Trezor mohl systém vrátit do staršího stavu (docs/54 kap. 7.3, R-Z1): na iPhonu v PRODUKCI u **každé** volby Z.
     * Do záznamu volby jde jen `neuplna=1` jako u ostatních důvodů; příčinu ukáže UI a log.
     */
    data object TrezorMuzeBytStary : Neuplnost
}

/**
 * Výsledek `PokladnaCore.nactiVolbuZ` (docs/24 kap. 2.1, 5; docs/25 kap. 2.1). [Volba] nese interní token
 * (rozhodnutí, generace volby, rok, nálezy odložených DB, ruční vyloučení) – vzniká jen v `core`; `zvolZ`
 * a `zalozPokladnu` ho ověří a volná Z přepočítají v transakci (docs/24 kap. 14, [MERGE]).
 */
sealed interface VolbaZVysledek {
    class Volba internal constructor(
        val vyloucena: List<VyloucenaZ>,
        val neuplnost: List<Neuplnost>,
        internal val token: TokenVolby? = null,
    ) : VolbaZVysledek {
        val uplne: Boolean get() = neuplnost.isEmpty()

        /**
         * Návrh Z náhodně z [volnaZ] (docs/24 kap. 14: ne nejnižší – dvě kopie by si vybraly stejné). `null` =
         * nic volného (vyčerpání, P5 A), nebo neúplná volba: Z se pak jako výchozí nenabídne ([K3 A], kap. 6.2).
         */
        fun navrhZ(nahoda: Random = Random.Default): Int? = if (uplne) volnaZ.randomOrNull(nahoda) else null

        /** 1–9 bez tvrdě i měkce vyloučených; když nic nezbude, jen bez tvrdě vyloučených ([K4 A]). */
        val volnaZ: List<Int>
            get() {
                val bez = (1..9) - vyloucena.map { it.z }.toSet()
                return bez.ifEmpty { (1..9) - vyloucena.filter { it.tvrda }.map { it.z }.toSet() }
            }

        override fun toString() = "Volba(vyloučeno=${vyloucena.size}, neúplnost=$neuplnost, volná=$volnaZ)"
    }

    /** `r` už není aktuální rozhodnutí (volba bez rozhodnutí při trvajícím rozhodnutí; PLAYGROUND nevolí). */
    data object Neaktualni : VolbaZVysledek
}
