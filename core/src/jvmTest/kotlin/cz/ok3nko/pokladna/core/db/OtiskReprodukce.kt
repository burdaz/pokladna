package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import java.io.File
import java.nio.file.Files
import java.util.SortedMap
import java.util.SortedSet
import kotlin.test.assertTrue
import kotlin.test.fail

/** Verze → objekt (`typ:název:tabulka`) → povolené otisky; stejný tvar jako [OTISKY]. */
internal typealias MapaOtisku = Map<Long, Map<String, Set<String>>>

/**
 * Výpočet otisků schématu (docs/32 kap. 5.4) **bez zápisu** – sdílí ho generátor ([OtiskSchematuGenerator]) a test
 * opakovatelnosti (`OtiskReprodukceTest`), takže žádná varianta v [OTISKY] nemusí být ručně podstrčená.
 *
 * - Množinu objektů (klíče `typ:název:tabulka`) bere vždy z referenční DB verze: čerstvá DB pro aktuální verzi,
 *   jinak `databases/N.db`. Migrovaná DB s chybějícím nebo přebytečným objektem, nebo se strukturní neshodou
 *   (normalizované SQL) = chyba, nic se nepočítá dál.
 * - `OTISKY[n]` = otisk referenční DB verze `n` ∪ každá `M.db` (`M < n`) zmigrovaná na `n` ∪ `OTISKY_VYDANE[n]`.
 * - Nic navíc se nelegalizuje: u vydané verze ([OTISKY_VYDANE]) musí klíče `OTISKY_VYDANE[v]` přesně odpovídat
 *   referenční `N.db` (vydaná verze nezíská ani neztratí objekt) a každá vydaná verze musí mít `databases/N.db`.
 */
internal object OtiskReprodukce {
    class Vysledek(val otisky: SortedMap<Long, SortedMap<String, SortedSet<String>>>, val dumpy: Map<Long, String>)

    private class Nacteno(val snimek: List<ObjektSchematu>, val otisky: Map<String, String>)

    fun spocti(databases: File, vydane: MapaOtisku): Vysledek {
        assertTrue(databases.isDirectory, "adresář databases neexistuje")
        val aktualni = PokladnaDb.Schema.version
        val dbSoubory = databases.listFiles().orEmpty()
            .mapNotNull { f -> Regex("""(\d+)\.db""").matchEntire(f.name)?.let { it.groupValues[1].toLong() to f } }
            .sortedBy { it.first }
        assertTrue(dbSoubory.isNotEmpty(), "žádné databases/N.db")
        assertTrue(dbSoubory.all { it.first <= aktualni }, "databases/N.db novější než verze schématu")

        // verzi určuje název souboru (SQLDelight `user_version` do N.db nezapisuje)
        val ctene = dbSoubory.associate { (n, soubor) -> n to zKopie(soubor) { d -> nacti(d) } }
        val cerstva = cerstvaDb()
        val reference: Map<Long, Nacteno> = ctene + (aktualni to cerstva)

        val vysledek = sortedMapOf<Long, SortedMap<String, SortedSet<String>>>()
        for ((t, ref) in reference) vysledek[t] = jednoducheOtisky(ref.otisky)
        ctene[aktualni]?.let { srovnej(aktualni, cerstva.snimek, it.snimek) }
        for ((m, ctena) in ctene) {
            if (m == aktualni) {
                assertTrue(ctena.otisky.keys == cerstva.otisky.keys, "$m.db: jiná množina objektů než čerstvá DB")
                for ((k, o) in ctena.otisky) vysledek.getValue(aktualni).getValue(k) += o
            }
            for (t in reference.keys.filter { it > m }) {
                val soubor = dbSoubory.first { it.first == m }.second
                val migrovana = zKopie(soubor) { d ->
                    vTransakci(d) { PokladnaDb.Schema.migrate(d, m, t).value }
                    nacti(d)
                }
                val ref = reference.getValue(t)
                srovnej(m, t, ref.snimek, migrovana.snimek)
                assertTrue(migrovana.otisky.keys == ref.otisky.keys, "po migraci z $m.db na v$t jiná množina objektů")
                for ((k, o) in migrovana.otisky) vysledek.getValue(t).getValue(k) += o
            }
        }
        for ((v, objekty) in vydane) pridejVydanou(vysledek, reference, v, objekty)
        val dumpy = ctene.mapValues { (_, c) -> DumpSchematu.format(c.snimek) }
        return Vysledek(vysledek, dumpy)
    }

    private fun pridejVydanou(
        vysledek: SortedMap<Long, SortedMap<String, SortedSet<String>>>,
        reference: Map<Long, Nacteno>,
        v: Long,
        objekty: Map<String, Set<String>>,
    ) {
        val ref = reference[v] ?: fail("vydaná verze $v nemá databases/$v.db")
        if (objekty.keys != ref.otisky.keys) {
            fail(
                "vydaná verze $v: klíče OTISKY_VYDANE se liší od referenční DB " +
                    "(navíc ve vydaných: ${objekty.keys - ref.otisky.keys}, " +
                    "chybí: ${ref.otisky.keys - objekty.keys}); " +
                    "vydaná verze nesmí získat ani ztratit objekt; nic nezapsáno",
            )
        }
        for ((k, o) in objekty) vysledek.getValue(v).getValue(k) += o
    }

    private fun nacti(d: SqlDriver) = Nacteno(snimekSchematu(d), OtiskSchematu.spocti(d))

    /** Objekt → množina s jediným otiskem (řazená mapa pro deterministický výstup). */
    private fun jednoducheOtisky(otisky: Map<String, String>): SortedMap<String, SortedSet<String>> {
        val m = sortedMapOf<String, SortedSet<String>>()
        for ((k, o) in otisky) m[k] = sortedSetOf(o)
        return m
    }

    private fun cerstvaDb(): Nacteno {
        var r: Nacteno? = null
        vAdresari { adresar ->
            otevriDb(platforma.tovarna(adresar), parametry()).pouzij { d -> r = nacti(d) }
        }
        return r!!
    }

    private fun <T> zKopie(soubor: File, blok: (SqlDriver) -> T): T {
        val adresar = Files.createTempDirectory("otisk-gen-").toFile()
        try {
            val kopie = File(adresar, "db.db")
            soubor.copyTo(kopie)
            return JdbcSqliteDriver("jdbc:sqlite:${kopie.absolutePath}").pouzij(blok)
        } finally {
            adresar.deleteRecursively()
        }
    }

    private fun srovnej(n: Long, cerstva: List<ObjektSchematu>, jina: List<ObjektSchematu>) =
        srovnej(n, null, cerstva, jina)

    /** Stejné objekty a stejné normalizované SQL jako referenční DB; jinak chyba (varianta se nelegalizuje). */
    private fun srovnej(n: Long, na: Long?, cerstva: List<ObjektSchematu>, jina: List<ObjektSchematu>) {
        val c = cerstva.associateBy { it.klic }
        val j = jina.associateBy { it.klic }
        val chyby = buildList {
            addAll((c.keys - j.keys).map { "chybí: $it" })
            addAll((j.keys - c.keys).map { "navíc: $it" })
            for (k in c.keys.intersect(j.keys)) {
                if (c.getValue(k).sql != j.getValue(k).sql) add("strukturní neshoda: $k")
            }
        }
        if (chyby.isNotEmpty()) {
            val kam = if (na == null) "čerstvé DB" else "referenční DB v$na"
            fail("$n.db po migraci neodpovídá $kam; nic nezapsáno:\n" + chyby.sorted().joinToString("\n"))
        }
    }
}
