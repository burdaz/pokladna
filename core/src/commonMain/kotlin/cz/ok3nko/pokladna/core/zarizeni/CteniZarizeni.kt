package cz.ok3nko.pokladna.core.zarizeni

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.DuvodNecitelnosti
import cz.ok3nko.pokladna.core.UlozisteDb
import cz.ok3nko.pokladna.core.VyloucenaZ
import cz.ok3nko.pokladna.core.ZdrojZ
import cz.ok3nko.pokladna.core.db.CasovyLimitCteniException
import cz.ok3nko.pokladna.core.db.CteciSpojeni
import cz.ok3nko.pokladna.core.db.NazevSouboru
import cz.ok3nko.pokladna.core.db.SouborDb
import cz.ok3nko.pokladna.core.db.UpravySouboruDb
import cz.ok3nko.pokladna.core.db.kodDb
import kotlin.coroutines.cancellation.CancellationException

/** Objekt schématu `(type, name, tbl_name, sql)` s normalizovaným `sql` (allowlist DDL, docs/24 kap. 5.3). */
internal data class ObjektDdl(val typ: String, val nazev: String, val tabulka: String, val sql: String?) {
    companion object {
        fun z(typ: String?, nazev: String?, tabulka: String?, sql: String?) =
            ObjektDdl(typ.orEmpty(), nazev.orEmpty(), tabulka.orEmpty(), sql?.let(::normalizuj))

        /** Bílé znaky → jedna mezera (DDL po `ALTER TABLE` může mít jiné zalomení). */
        fun normalizuj(sql: String): String = sql.trim().replace(Regex("""\s+"""), " ")
    }
}

/** Nález Z pro volbu (docs/24 kap. 5.2); [vynutitTvrde] jen u `ODLOZENA_POKLADNA` (K4 A). */
internal data class NalezZ(val z: Int, val rok: Int?, val zdroj: ZdrojZ, val vynutitTvrde: Boolean = false)

/** Výsledek čtení jedné odložené DB. */
internal sealed interface CteniZ {
    /**
     * @param zPokladna věrohodná nastavená Z (`pokladna`)
     * @param rady věrohodné `(rok, Z)` z `ciselna_rada`, `cislo_dokladu` a `trzba.porad_cis`
     * @param radyNeverohodne některé řady mimo rozsah nebo dosažený `LIMIT` (řady nejde plně přečíst)
     * @param neverohodne jakákoli nevěrohodná data → navíc `OdlozenaNecitelna(NEVEROHODNA_DATA)`
     * @param konce `(rok, Z)` → nejvyšší věrohodné pořadí čísla v `cislo_dokladu` (konce starých řad pro audit,
     *   rozhodnutí autora 14. 12. 2026 Q8 A, `26` D6)
     */
    class Precteno(
        val zPokladna: Set<Int>,
        val rady: Set<Pair<Int, Int>>,
        val radyNeverohodne: Boolean,
        val neverohodne: Boolean,
        val konce: Map<Pair<Int, Int>, Long> = emptyMap(),
    ) : CteniZ {
        /** Nálezy pro aktuální rok [rok] (`null` = nevěrohodné hodiny). */
        fun nalezy(rok: Int?): List<NalezZ> {
            val tvrde = radyNeverohodne || rok == null || rady.any { it.first >= rok - 1 }
            return rady.map { (r, z) -> NalezZ(z, r, ZdrojZ.ODLOZENA_RADA) } +
                zPokladna.map { NalezZ(it, null, ZdrojZ.ODLOZENA_POKLADNA, vynutitTvrde = tvrde) }
        }

        override fun toString() = "Precteno(z=${zPokladna.size}, rady=${rady.size}, neverohodne=$neverohodne)"
    }

    data class Necitelne(val duvod: DuvodNecitelnosti) : CteniZ
}

/**
 * Čtení nedůvěryhodné odložené DB (docs/24 kap. 5.3, bz S2/S3/N4/N5): `lstat` (jen regulární soubory),
 * limit velikosti, zpevněné spojení ([UlozisteDb.otevriNeduveryhodnou]) a jen literální `SELECT` s `LIMIT`.
 * **Bez [cz.ok3nko.pokladna.core.db.BranaDb]**: CORRUPT odloženého souboru nesmí přepnout zdraví aktuální DB;
 * každá výjimka kromě zrušení → [CteniZ.Necitelne]. Volá se jen z `nactiVolbuZ` pod zámkem záznamu.
 *
 * @param allowlist objekty schématu čtených tabulek z vlastní DB (stejná verze kódu)
 * @param verze verze schématu kódu; jiná `user_version` odložené DB → `NEZNAME_SCHEMA`
 */
internal class CteniZarizeni(
    private val u: UlozisteDb,
    private val s: SouborDb,
    private val allowlist: Set<ObjektDdl>,
    private val verze: Long,
) {
    fun precti(n: NazevSouboru.Odlozeny, prostredi: EetEnvironment, rozpocetMs: Long): CteniZ {
        val (hlavni, wal, shm, zurnal) = s.sPomocnymi(n)
        val velikosti = try {
            listOf(hlavni, wal, shm, zurnal).map { u.upravy.velikostRegularniho(it) }
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // cizí soubor: jakákoli chyba = nečitelný
            if (e is CancellationException) throw e
            return CteniZ.Necitelne(DuvodNecitelnosti.CHYBA_CTENI)
        }
        val vDb = velikosti[0] ?: return CteniZ.Necitelne(DuvodNecitelnosti.CHYBI_HLAVNI_SOUBOR)
        if (velikosti.any { it == UpravySouboruDb.NENI_REGULARNI }) {
            return CteniZ.Necitelne(DuvodNecitelnosti.NENI_SOUBOR)
        }
        val vWal = velikosti[1]
        if (vDb + (vWal ?: 0L) > MAX_VELIKOST) return CteniZ.Necitelne(DuvodNecitelnosti.PRILIS_VELKY)
        // immutable=1 jen bez rámců WAL a bez žurnálu (op N-N6, bz N-c): jinak by obsah potichu ignoroval
        val immutable = (vWal == null || vWal == 0L) && velikosti[3] == null
        return try {
            u.otevriNeduveryhodnou(n, immutable, rozpocetMs).use { c -> cti(c, prostredi) }
        } catch (@Suppress("SwallowedException") e: CasovyLimitCteniException) {
            CteniZ.Necitelne(DuvodNecitelnosti.CASOVY_LIMIT)
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // cizí soubor: jakákoli chyba = nečitelný
            if (e is CancellationException) throw e
            CteniZ.Necitelne(DuvodNecitelnosti.CHYBA_CTENI)
        }
    }

    private fun cti(c: CteciSpojeni, prostredi: EetEnvironment): CteniZ {
        val uv = c.dotaz("PRAGMA user_version").singleOrNull()?.singleOrNull()?.toLongOrNull()
        if (uv == null || uv != verze) return CteniZ.Necitelne(DuvodNecitelnosti.NEZNAME_SCHEMA)
        // bz 2: každá čtená hodnota omezená (substr, typeof); delší sql než 8192 znaků → neznámé schéma
        val schema = c.dotaz(
            "SELECT substr(type, 1, 16), substr(name, 1, 128), substr(tbl_name, 1, 128), substr(sql, 1, 8192), " +
                "length(sql) > 8192 FROM sqlite_master " +
                "WHERE tbl_name IN ('db_info', 'pokladna', 'ciselna_rada', 'cislo_dokladu', 'trzba') LIMIT 64",
        )
        if (!schemaZnama(schema)) return CteniZ.Necitelne(DuvodNecitelnosti.NEZNAME_SCHEMA)
        val p = c.dotaz("SELECT substr(prostredi, 1, 16) FROM db_info WHERE id = 1 LIMIT 2")
        if (p.size != 1 || p[0].singleOrNull() != prostredi.kodDb) {
            return CteniZ.Necitelne(DuvodNecitelnosti.JINE_PROSTREDI)
        }

        var neverohodne = false
        val zPokladna = mutableSetOf<Int>()
        val pokladna = c.dotaz(
            "SELECT CASE WHEN typeof(cislo_zarizeni) = 'integer' THEN cislo_zarizeni END FROM pokladna LIMIT 2",
        )
        if (pokladna.size > 1) neverohodne = true
        for (r in pokladna) {
            val z = r.singleOrNull()?.toIntOrNull()
            if (z != null && z in 1..9) zPokladna += z else neverohodne = true
        }
        var radyNeverohodne = false
        val rady = mutableSetOf<Pair<Int, Int>>()
        fun pridej(radky: List<List<String?>>, rozloz: (List<String?>) -> Pair<Int, Int>?) {
            if (radky.size >= LIMIT_RAD) radyNeverohodne = true
            for (r in radky) {
                val rz = rozloz(r)
                if (rz != null && rz.first in 2026..2099 && rz.second in 1..9) rady += rz else radyNeverohodne = true
            }
        }
        val rokZ = { r: List<String?> ->
            val rok = r.getOrNull(0)?.toIntOrNull()
            val z = r.getOrNull(1)?.toIntOrNull()
            if (r.size == 2 && rok != null && z != null) rok to z else null
        }
        pridej(
            c.dotaz(
                "SELECT DISTINCT CASE WHEN typeof(rok) = 'integer' THEN rok END, " +
                    "CASE WHEN typeof(zarizeni) = 'integer' THEN zarizeni END FROM ciselna_rada LIMIT 200",
            ),
            rokZ,
        )
        pridej(
            c.dotaz(
                "SELECT DISTINCT CASE WHEN typeof(rok) = 'integer' THEN rok END, " +
                    "CASE WHEN typeof(zarizeni) = 'integer' THEN zarizeni END FROM cislo_dokladu LIMIT 200",
            ),
            rokZ,
        )
        pridej(
            c.dotaz(
                "SELECT DISTINCT CASE WHEN typeof(porad_cis) = 'text' THEN substr(porad_cis, 1, 3) END " +
                    "FROM trzba LIMIT 200",
            ),
        ) { r ->
            val t = r.singleOrNull()
            if (t != null && t.length == 3 && t.all { it in '0'..'9' }) {
                (2000 + t.take(2).toInt()) to (t[2] - '0')
            } else {
                null
            }
        }
        val konce = konceRad(c).also { if (it == null) radyNeverohodne = true }
        return CteniZ.Precteno(zPokladna, rady, radyNeverohodne, neverohodne || radyNeverohodne, konce.orEmpty())
    }

    /**
     * Q8 A: nejvyšší pořadí čísla pro `(rok, Z)` z `cislo_dokladu`; jen věrohodné hodnoty (rok 2026–2099, Z 1–9,
     * pořadí 1–9 999 999). `null` = některý řádek nevěrohodný nebo dosažený `LIMIT` (věrohodné se pak nepoužijí).
     */
    @Suppress("ReturnCount") // limit / nevěrohodný řádek / výsledek
    private fun konceRad(c: CteciSpojeni): Map<Pair<Int, Int>, Long>? {
        val radky = c.dotaz(
            "SELECT CASE WHEN typeof(rok) = 'integer' THEN rok END, " +
                "CASE WHEN typeof(zarizeni) = 'integer' THEN zarizeni END, " +
                "max(CASE WHEN typeof(poradi) = 'integer' THEN poradi END) FROM cislo_dokladu " +
                "GROUP BY 1, 2 LIMIT 200",
        )
        if (radky.size >= LIMIT_RAD) return null
        val konce = mutableMapOf<Pair<Int, Int>, Long>()
        for (r in radky) {
            val rok = r.getOrNull(0)?.toIntOrNull()
            val z = r.getOrNull(1)?.toIntOrNull()
            val n = r.getOrNull(2)?.toLongOrNull()
            val ok = r.size == 3 && rok != null && z != null && n != null && rok in ROKY && z in 1..9 &&
                n in 1..MAX_PORADI
            if (!ok) return null
            konce[checkNotNull(rok) to checkNotNull(z)] = checkNotNull(n)
        }
        return konce
    }

    /**
     * Každý řádek `sqlite_master` s `tbl_name` čtených tabulek musí být v allowlistu (bz N-b: i index
     * a trigger) a každá čtená tabulka musí existovat jako `table`; view, virtuální tabulka, cizí DDL
     * nebo dosažený `LIMIT` → neznámé schéma.
     */
    private fun schemaZnama(radky: List<List<String?>>): Boolean {
        if (radky.size >= LIMIT_SCHEMATU) return false
        val objekty = radky.map { r ->
            if (r.size != 5 || r[4] == "1") return false // sql delší než 8192 znaků (bz 2)
            ObjektDdl.z(r[0], r[1], r[2], r[3])
        }
        if (!objekty.all { it in allowlist }) return false
        return TABULKY.all { t -> objekty.any { it.typ == "table" && it.nazev == t && it.tabulka == t } }
    }

    companion object {
        val TABULKY = listOf("db_info", "pokladna", "ciselna_rada", "cislo_dokladu", "trzba")

        /** [D] 512 MiB (`.db` + `-wal`): otevření (obnovu WAL indexu) nejde přerušit. */
        const val MAX_VELIKOST = 512L * 1024 * 1024
        const val LIMIT_SCHEMATU = 64
        const val LIMIT_RAD = 200
        private val ROKY = 2026..2099
        private const val MAX_PORADI = 9_999_999L

        /** [D] docs/24 kap. 5.1: nejvýš 8 souborů, 2 s na soubor, 5 s celkem. */
        const val MAX_ODLOZENYCH = 8
        const val ROZPOCET_SOUBORU_MS = 2_000L
        const val ROZPOCET_CELKEM_MS = 5_000L
    }
}

/**
 * Vylučování Z (docs/24 kap. 5.2, [K4 A]): `DB_POKLADNA` vždy tvrdě; řady (DB, trezor, odložené) s rokem
 * ≥ aktuální tvrdě, předchozí rok měkce, starší se ignorují; `ODLOZENA_POKLADNA` podle [NalezZ.vynutitTvrde];
 * `OBSLUHA` (ruční vyloučení, docs/25 kap. 6.2) vždy tvrdě; `rok == null` → vše tvrdě.
 */
internal fun vyloucena(nalezy: List<NalezZ>, rok: Int?): List<VyloucenaZ> = nalezy.mapNotNull { n ->
    val tvrda = when {
        rok == null -> true
        n.zdroj == ZdrojZ.DB_POKLADNA || n.zdroj == ZdrojZ.OBSLUHA -> true
        n.zdroj == ZdrojZ.ODLOZENA_POKLADNA -> n.vynutitTvrde
        n.rok == null -> true
        n.rok >= rok -> true
        n.rok == rok - 1 -> false
        else -> return@mapNotNull null
    }
    VyloucenaZ(n.z, n.rok, n.zdroj, tvrda)
}.distinct()
