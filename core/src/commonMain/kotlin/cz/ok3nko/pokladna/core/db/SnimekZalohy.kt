package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.SqlDriver
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.UlozisteDb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext

/** Málo volného místa pro snímek zálohy; [chybiBajtu] = kolik je potřeba uvolnit alespoň. */
internal class MaloMistaZalohyException(val chybiBajtu: Long) : IllegalStateException("Málo místa pro snímek zálohy")

/** Kontrola snímku selhala; [kontrola] = `integrity`, `fk`, `verze`, `prostredi`, `schema`, `obsah` (jen do logu). */
internal class KontrolaZalohyException(val kontrola: String) :
    IllegalStateException("Kontrola snímku zálohy selhala")

/** Výsledek kontroly souboru ([SnimekZalohy.over]): největší `trzba.id` a `user_version`. */
internal class NalezSnimku(val trzbaMax: Long, val schema: Long)

/**
 * Zkontrolovaný snímek: [trzbaMax] = největší `trzba.id`, [schema] = `user_version`, [vytvoreno] = čas **snímku**
 * (epoch s, vzatý na `zapis.dispatcher` těsně před `VACUUM INTO`; tržba vzniklá během kontrol má `dat_trzby` ≥ tomuto
 * času a v záloze není).
 */
internal class HotovySnimek(
    val nazev: NazevSouboru.Smazatelny.SnimekZalohy,
    val trzbaMax: Long,
    val schema: Long,
    val vytvoreno: Long,
)

/**
 * Snímek DB pro zálohu (docs/41 kap. 3.1 kroky 2–4). **Volající drží zámek zálohy** a po použití (i při chybě)
 * volá [uklid]. Krok 3 běží na `zapis.dispatcher` jako jedna operace brány mimo transakci: otisk obsahu běžící DB
 * a `VACUUM INTO` ([vacuumDoZalohy], pravidlo Z21) bez přerušení mezi nimi, takže se DB mezitím nezmění a neshoda
 * ve snímku znamená neúplný snímek. Krok 4 běží na `Dispatchers.IO` na čerstvém čtecím spojení jen nad snímkem.
 *
 * **Výjimka z pravidla docs/16 kap. 3.5 krok 4:** `foreign_key_check` (a `integrity_check`) tu běží na čtecím spojení
 * bez transakce ([PragmySchematu]); důvod pravidla (zastaralé schéma po DDL na jiném spojení) tu nenastává,
 * spojení je čerstvé a snímek už nikdo nemění.
 *
 * **CHECK:** SQLite u databáze otevřené jen pro čtení omezení CHECK nenačte, takže na takovém spojení `integrity_check`
 * porušený CHECK nehlásí. U vytváření zálohy to nevadí (běžící DB CHECK vynucuje při každém zápisu). Při obnově
 * ([over] volá `ObnovaZalohyDb` přes `CteniZdroje.overSnimek`) proto kontrola běží na spojení pro zápis privátní
 * dočasné kopie (`UlozisteDb.otevriNeduveryhodnouZapis`), po shodě otisku schématu, bez zápisu; docs/43 kap. 2.7.
 */
internal class SnimekZalohy(
    private val driver: SqlDriver,
    private val zapis: ZapisDb,
    private val brana: BranaDb,
    private val u: UlozisteDb,
    private val soubor: SouborDb,
    private val prostredi: EetEnvironment,
    private val rezim: RezimDb,
    /** Čas pro [HotovySnimek.vytvoreno] (hodiny aplikace). */
    private val ted: () -> Long,
) {
    val nazev: NazevSouboru.Smazatelny.SnimekZalohy get() = soubor.snimekZalohy

    /** Smaže snímek a jeho `-journal`, `-wal`, `-shm` (zbytek po pádu); neexistující = nic. */
    suspend fun uklid() = withContext(Dispatchers.IO) {
        for (n in soubor.snimekZalohyVse) u.upravy.smaz(n)
    }

    /** Kroky 2–4; výjimky: [MaloMistaZalohyException], [KontrolaZalohyException], chyby DB a souborů. */
    suspend fun vytvor(): HotovySnimek {
        withContext(Dispatchers.IO) {
            for (n in soubor.snimekZalohyVse) u.upravy.smaz(n)
            val velikost = (u.soubory.velikost(soubor.nazev) ?: 0L) + (u.soubory.velikost("${soubor.nazev}-wal") ?: 0L)
            val potreba = 2 * velikost + REZERVA
            val volne = u.upravy.volneMisto()
            if (volne < potreba) throw MaloMistaZalohyException(potreba - volne)
        }
        val (otiskA, vytvoreno) = withContext(zapis.dispatcher) {
            brana.operace {
                brana.hlidej {
                    val otisk = otiskObsahu { sql -> driver.radek(sql) }
                    val cas = ted() // čas snímku: nic po něm v záloze není
                    vacuumDoZalohy(driver, u, nazev)
                    otisk to cas
                }
            }
        }
        val hotovy = withContext(Dispatchers.IO) {
            over(u, nazev, prostredi, rezim, otiskA, PokladnaDb.Schema.version)
        }
        return HotovySnimek(nazev, hotovy.trzbaMax, hotovy.schema, vytvoreno)
    }

    internal companion object {
        private const val REZERVA = 10L * 1024 * 1024

        /**
         * Krok 4 nad souborem [nazev]: `integrity_check`, `foreign_key_check`, `user_version`, prostředí a režim,
         * otisk schématu = `otisky[verze]` a otisk obsahu = [otiskA] (otisk běžící DB těsně před snímkem; `null` =
         * bez porovnání, kopie DB ze zálohy při obnově, docs/43 kap. 2.7). [overenaVerze] = verze, kterou soubor musí
         * mít: u vlastní DB aktuální, u obnovy verze zálohy ověřená proti manifestu a otisku (docs/48 kap. 4.1).
         */
        @Suppress("LongParameterList") // vstupy jedné kontroly
        fun over(
            u: UlozisteDb,
            nazev: NazevSouboru,
            prostredi: EetEnvironment,
            rezim: RezimDb,
            otiskA: String?,
            overenaVerze: Long,
            otisky: Map<Long, Map<String, Set<String>>> = OTISKY,
            /** Otevření souboru: výchozí čtení jen pro čtení; obnova předá zpevněné spojení s vlastním rozpočtem. */
            otevri: (NazevSouboru) -> CteciSpojeni = u::otevriJenProCteni,
        ): NalezSnimku = otevri(nazev).use { s ->
            val c = CteciDb(s)
            if (!c.integrityCheck()) throw KontrolaZalohyException("integrity")
            if (s.dotaz("PRAGMA foreign_key_check").isNotEmpty()) throw KontrolaZalohyException("fk")
            val verze = c.userVersion()
            if (verze != overenaVerze) throw KontrolaZalohyException("verze")
            val info = c.dbInfo()
            if (info == null || info.prostredi != prostredi.kodDb || info.rezim != rezim.kod) {
                throw KontrolaZalohyException("prostredi")
            }
            if (OtiskSchematu.overRadky(s.dotaz(OtiskSchematu.DOTAZ_OBJEKTU), verze, otisky) != null) {
                throw KontrolaZalohyException("schema")
            }
            if (otiskA != null && c.otiskObsahu() != otiskA) throw KontrolaZalohyException("obsah")
            val trzbaMax = s.dotaz("SELECT coalesce(max(id), 0) FROM trzba").single().single()!!.toLong()
            NalezSnimku(trzbaMax, verze)
        }
    }
}
