package cz.ok3nko.pokladna.core.rada

import cz.ok3nko.eet.format.PragueTime
import cz.ok3nko.pokladna.core.Neuplnost
import cz.ok3nko.pokladna.core.RozhodnutiZarizeni
import cz.ok3nko.pokladna.core.RucniVylouceni
import cz.ok3nko.pokladna.core.VolbaZVysledek
import cz.ok3nko.pokladna.core.ZdrojZ
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.zarizeni.NalezZ
import cz.ok3nko.pokladna.core.zarizeni.ZdrojDetekce
import cz.ok3nko.pokladna.core.zarizeni.vyloucena

/**
 * Token volby Z (docs/25 kap. 2.1): vzniká jen v `nactiVolbuZ`; `zvolZ`/`zalozPokladnu` ho ověří (identita [r],
 * [generace], rok hodin [rokTed]) a volná Z přepočítají v transakci z čerstvé vlastní DB, čerstvých stavů trezoru,
 * nálezů odložených DB z volby ([odlozene]) a ručního vyloučení (docs/24 kap. 14, [MERGE]). Ne data class
 * (`copy()`, bezpecak); `toString` bez `situace`.
 *
 * @param rok základ vylučování (rok rozhodnutí a hodin, menší z obou; `null` = vše tvrdě)
 * @param neuplnostOdlozenych neúplnost mimo čtení trezoru (odložené DB, limit, hodiny, iPhone) – trezor se čte znovu
 * @param rokOdl nejvyšší věrohodný rok řad odložených DB (do auditu `rokOdl`, kontrola hodin volby)
 * @param odlozeneKonce `(rok, Z)` → nejvyšší pořadí čísla v čitelných odložených DB (snímek konců řad, Q8 A)
 */
internal class TokenVolby(
    val r: RozhodnutiZarizeni?,
    val generace: Long,
    val rokTed: Int?,
    val rok: Int?,
    val odlozene: List<NalezZ>,
    val neuplnostOdlozenych: List<Neuplnost>,
    val rokOdl: Int?,
    val rucne: RucniVylouceni,
    val odlozeneKonce: Map<Pair<Int, Int>, Long> = emptyMap(),
) {
    override fun toString() = "TokenVolby(${r?.duvod}, generace=$generace, rok=$rok, odlozene=${odlozene.size})"
}

/**
 * Ruční vyloučení obsluhou ([K3 A], [K6]; docs/25 kap. 6.2): dříve použitá Z a poslední čísla účtenek (jen ověřená
 * `RRZNNNNNNN`), z parametrů i z auditu volby (`;rucne=`, `;posledni=`; oponent 15).
 *
 * @param z Z → rok, ke kterému se vyloučení váže (rozhodnutí autora 14. 12. 2026, Q6 A): z auditu rok jeho času,
 *   `null` = zadané v aktuální volbě (rok teď)
 */
internal class Obsluha(val z: Map<Int, Int?>, val cisla: Set<String>) {
    /** Sloučení: u téhož Z platí novější rok (`null` = teď je nejnovější). */
    operator fun plus(o: Obsluha): Obsluha {
        val vse = z.toMutableMap()
        for ((zz, r) in o.z) {
            val a = vse[zz]
            vse[zz] = when {
                zz !in vse -> r
                a == null || r == null -> null
                else -> maxOf(a, r)
            }
        }
        return Obsluha(vse, cisla + o.cisla)
    }

    val prazdne: Boolean get() = z.isEmpty() && cisla.isEmpty()

    /**
     * `OBSLUHA` tvrdě pro rok ≥ [rok] − 1, starší se ignoruje (`rok == null` → vždy) – Z i poslední číslo stejně
     * (Q6 A: překlep v onboardingu Z neblokuje navždy).
     */
    fun nalezy(rok: Int?): List<NalezZ> {
        val zadana = z.mapNotNull { (zz, r) ->
            val rr = r ?: rok
            if (rok == null || rr == null || rr >= rok - 1) NalezZ(zz, rr, ZdrojZ.OBSLUHA) else null
        }
        val zCisel = cisla.mapNotNull { c ->
            val rokCisla = ROK_STOLETI + c.take(CIFER_ROKU).toInt()
            if (rok == null || rokCisla >= rok - 1) NalezZ(c[CIFER_ROKU] - '0', rokCisla, ZdrojZ.OBSLUHA) else null
        }
        return zadana + zCisel
    }

    companion object {
        private const val ROK_STOLETI = 2000
        private const val CIFER_ROKU = 2
        private const val Z_MIN = 1
        private const val Z_MAX = 9
        const val KLIC_RUCNE = "rucne"
        const val KLIC_POSLEDNI = "posledni"

        /** Zadané v aktuální volbě (rok teď). */
        fun z(r: RucniVylouceni) = Obsluha(r.drivePouzitaZ.associateWith { null }, setOfNotNull(r.posledniCislo))

        /**
         * Z auditu volby ([zaznamy] = čas a detail); Z se váže na rok času auditu (Q6 A). Neplatné hodnoty se ignorují
         * (audit skládá jen core z ověřených hodnot).
         */
        fun zAuditu(zaznamy: List<Pair<Long, String>>): Obsluha {
            var o = Obsluha(emptyMap(), emptySet())
            for ((cas, d) in zaznamy) {
                val rok = PragueTime.rok(cas)
                val z = mutableSetOf<Int>()
                val cisla = mutableSetOf<String>()
                for (cast in d.split(';')) {
                    val klic = cast.substringBefore('=', "")
                    val hodnoty = cast.substringAfter('=', "").split(',')
                    when (klic) {
                        KLIC_RUCNE -> hodnoty.mapNotNullTo(z) { it.toIntOrNull()?.takeIf { x -> x in Z_MIN..Z_MAX } }
                        KLIC_POSLEDNI -> hodnoty.filterTo(cisla) { RucniVylouceni.platneCislo(it) }
                    }
                }
                o += Obsluha(z.associateWith { rok }, cisla)
            }
            return o
        }
    }
}

/** Nálezy a přepočet volby Z (docs/24 kap. 5.1, 5.2; docs/25 kap. 6.1–6.3) – sdílí `nactiVolbuZ` a transakce. */
internal object PrepocetVolby {
    private const val ROK_MIN = 2026
    private const val Z_MIN = 1
    private const val Z_MAX = 9

    /** `DB_POKLADNA` (nastavené Z) a `DB_RADA` (řady od roku [rok] − 1; `null` → od 2026). */
    fun nalezyVlastniDb(zdroj: ZdrojDetekce, rok: Int?): List<NalezZ> = buildList {
        zdroj.cisloZarizeni()?.takeIf { it in Z_MIN..Z_MAX }?.let { add(NalezZ(it, null, ZdrojZ.DB_POKLADNA)) }
        zdroj.radyOd(rok?.minus(1) ?: ROK_MIN).filter { it.second in Z_MIN..Z_MAX }
            .forEach { (rr, z, _) -> add(NalezZ(z, rr, ZdrojZ.DB_RADA)) }
    }

    /** Stavy řady z trezoru → nálezy `TREZOR`; nedostupné → neúplnost (nikdy úplná volba „bez trezoru“, bz N4). */
    fun nalezyTrezoru(t: Trezor<List<StavRady>>): Pair<List<NalezZ>, Neuplnost?> = when (t) {
        is Trezor.Nalezeno -> t.hodnota.map { NalezZ(it.z, it.rok, ZdrojZ.TREZOR) } to null
        is Trezor.Nedostupny -> emptyList<NalezZ>() to Neuplnost.TrezorNedostupny(t.kod)
        Trezor.Chybi -> emptyList<NalezZ>() to null
    }

    /**
     * Volba z nálezů: [vlastni] (vlastní DB), stavy [trezor], nálezy a neúplnost odložených DB z tokenu, ruční
     * vyloučení [obsluha]. [bezDbPokladna] = vynechat `DB_POKLADNA` (jen `NOVA_DB` s podmínkami (a)–(c), kap. 6.1).
     */
    fun volba(
        t: TokenVolby,
        vlastni: List<NalezZ>,
        trezor: Trezor<List<StavRady>>,
        obsluha: Obsluha,
        bezDbPokladna: Boolean,
    ): VolbaZVysledek.Volba {
        val (zTrezoru, neuplnostTrezoru) = nalezyTrezoru(trezor)
        val vse = vlastni.filterNot { bezDbPokladna && it.zdroj == ZdrojZ.DB_POKLADNA } + zTrezoru + t.odlozene +
            obsluha.nalezy(t.rok)
        return VolbaZVysledek.Volba(vyloucena(vse, t.rok), t.neuplnostOdlozenych + listOfNotNull(neuplnostTrezoru), t)
    }
}
