package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment

/** Režim DB (docs/16 kap. 7, R22): `JEN_OVERENI` jen v playgroundu, bez prodeje. [kod] = hodnota v `db_info`. */
enum class RezimDb(val kod: String) {
    PLNY("PLNY"),
    JEN_OVERENI("JEN_OVERENI"),
}

/**
 * Hodnota `db_info.prostredi`. Výslovné mapování, ne `name`: přejmenování konstanty v `eet`
 * nesmí potichu změnit data ani název souboru (kontrolor-eet).
 */
internal val EetEnvironment.kodDb: String
    get() = when (this) {
        EetEnvironment.PLAYGROUND -> "PLAYGROUND"
        EetEnvironment.PRODUKCE -> "PRODUKCE"
    }

/**
 * Jediný zdroj prostředí a režimu DB (O3): název souboru ([soubor]) i řádek `db_info`
 * vznikají z téhož objektu. `instalace` (UUID) a `vytvoreno` (epoch s) dodá volající.
 * Záměrně ne `data class`: `toString()` nesmí vypsat `instalace` (B7).
 */
internal class ParametryDb(
    val prostredi: EetEnvironment,
    val rezim: RezimDb,
    val instalace: String,
    val vytvoreno: Long,
) {
    init {
        // zrcadlí CHECK (rezim = 'PLNY' OR prostredi = 'PLAYGROUND') v db_info
        require(rezim == RezimDb.PLNY || prostredi == EetEnvironment.PLAYGROUND) {
            "Režim ${rezim.kod} je povolený jen v prostředí PLAYGROUND"
        }
    }

    val soubor: SouborDb get() = SouborDb(prostredi)
}

/**
 * Soubor DB jednoho prostředí. Názvy vznikají jen výslovným mapováním z enumu (B5), nikdy ze vstupu
 * (docs/22 kap. 6.1). Snímky před migrací, odložené poškozené soubory a příznak poškození leží ve
 * stejném adresáři (B3):
 * - `pokladna-<p>.db` (+ `-wal`, `-shm`, `-journal`);
 * - příznak `pokladna-<p>.poskozena` (+ `.tmp` pro atomický zápis);
 * - odložený `pokladna-<p>.db.poskozena-<epoch s>[-n]` (+ pomocné soubory se stejnými příponami);
 * - snímek `pokladna-<p>.db.pred-migraci-v<z>[-n]` (+ `.tmp`).
 * Pořadí `n` začíná 1 (bez přípony), kolize → `-2`, `-3` … (nejvýš [MAX_N]).
 */
internal class SouborDb(val prostredi: EetEnvironment) {
    private val zaklad: String
        get() = when (prostredi) {
            EetEnvironment.PLAYGROUND -> "pokladna-playground"
            EetEnvironment.PRODUKCE -> "pokladna-produkce"
        }

    val nazev: String get() = "$zaklad.db"

    val db: NazevSouboru.Db get() = NazevSouboru.Db(nazev)
    val priznak: NazevSouboru.Smazatelny.Priznak get() = NazevSouboru.Smazatelny.Priznak("$zaklad.poskozena")
    val priznakTmp: NazevSouboru.Smazatelny.PriznakTmp get() = NazevSouboru.Smazatelny.PriznakTmp("$zaklad.poskozena.tmp")

    fun odlozeny(cas: Long, n: Int): NazevSouboru.Odlozeny {
        require(cas in 0..MAX_CAS && n in 1..MAX_N) { "Neplatný název odloženého souboru" }
        return NazevSouboru.Odlozeny("$nazev.poskozena-$cas${pripona(n)}", cas, n)
    }

    fun snimek(z: Long, n: Int): NazevSouboru.Snimek {
        require(z >= 1 && n in 1..MAX_N) { "Neplatný název snímku" }
        return NazevSouboru.Snimek("$nazev.pred-migraci-v$z${pripona(n)}", z, n)
    }

    fun snimekTmp(z: Long, n: Int): NazevSouboru.Smazatelny.SnimekTmp =
        NazevSouboru.Smazatelny.SnimekTmp(snimek(z, n).nazev + ".tmp")

    /** Hlavní soubor DB nebo odložený soubor a jeho `-wal`, `-shm`, `-journal` (pořadí přesunu, kap. 6.3). */
    fun sPomocnymi(hlavni: NazevSouboru): List<NazevSouboru> =
        listOf(hlavni) + POMOCNE.map { NazevSouboru.Pomocny(hlavni.nazev + it) }

    /** Odložené soubory tohoto prostředí z výpisu adresáře (kotvený regex, bz N-b, op N2). */
    fun odlozeneZVypisu(nazvy: Collection<String>): List<NazevSouboru.Odlozeny> = nazvy.mapNotNull { n ->
        val m = ODLOZENY.matchEntire(n) ?: return@mapNotNull null
        if (m.groupValues[1] != zaklad) return@mapNotNull null
        val cas = m.groupValues[2].toLong()
        val poradi = m.groupValues[3].ifEmpty { "1" }.toInt()
        if (poradi !in 1..MAX_N) null else odlozeny(cas, poradi)
    }.distinctBy { it.nazev }.sortedWith(compareBy({ it.cas }, { it.n }))

    companion object {
        const val MAX_N = 9999
        const val MAX_CAS = 999_999_999_999L
        val POMOCNE = listOf("-wal", "-shm", "-journal")

        // hlavní soubor i jeho pomocné (u OSIRELY_ZURNAL existuje jen T-wal) → jeden záznam (cas, n)
        private val ODLOZENY =
            Regex("""^(pokladna-(?:playground|produkce))\.db\.poskozena-(\d{1,12})(?:-(\d{1,4}))?(?:-wal|-shm|-journal)?$""")

        private fun pripona(n: Int) = if (n == 1) "" else "-$n"
    }
}

/**
 * Typovaný název souboru v adresáři DB (docs/22 kap. 6.1); vzniká jen ze [SouborDb]. Mazat lze jen
 * [Smazatelny] (příznak, jeho `.tmp` a `.tmp` snímku) – typově, žádný jiný soubor (bz pož. 2).
 * `toString` = název (ne cesta).
 */
internal sealed class NazevSouboru(val nazev: String) {
    override fun toString(): String = nazev

    class Db internal constructor(nazev: String) : NazevSouboru(nazev)
    class Pomocny internal constructor(nazev: String) : NazevSouboru(nazev)
    class Odlozeny internal constructor(nazev: String, val cas: Long, val n: Int) : NazevSouboru(nazev)
    class Snimek internal constructor(nazev: String, val z: Long, val n: Int) : NazevSouboru(nazev)

    sealed class Smazatelny(nazev: String) : NazevSouboru(nazev) {
        class Priznak internal constructor(nazev: String) : Smazatelny(nazev)
        class PriznakTmp internal constructor(nazev: String) : Smazatelny(nazev)
        class SnimekTmp internal constructor(nazev: String) : Smazatelny(nazev)
    }
}
