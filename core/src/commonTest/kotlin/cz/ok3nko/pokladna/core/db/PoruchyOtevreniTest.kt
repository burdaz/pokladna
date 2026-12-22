package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.Zalozeni
import cz.ok3nko.pokladna.core.model.TypUdalosti
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Porucha na k-té souborové operaci (k = 1..n) **včetně čtení** při odložení a snímku před migrací
 * (docs/22 kap. 6.3, 7, 11; bz pož. 1). Invariant: multimnožina SHA-256 souborů před ⊆ po; po opravě
 * poruchy se odložení dokončí se všemi bajty, snímek vznikne právě jeden.
 */
class PoruchyOtevreniTest {
    private val prod = SouborDb(EetEnvironment.PRODUKCE)
    private val pg = SouborDb(EetEnvironment.PLAYGROUND)

    /** Výsledky, které smí vrátit otevření s poruchou souboru (nikdy Ok, Chybi ani NeocekavanaChyba). */
    private fun overVysledekPoruchy(r: OtevreniVysledek, k: Int, operace: List<String>) {
        assertTrue(
            r is OtevreniVysledek.Poskozena || (r is OtevreniVysledek.ChybaIo && r.kod == KodSqlite.IOERR),
            "k=$k (${operace.getOrNull(k - 1)}): $r",
        )
    }

    /**
     * Poškozená DB (hlavička) se všemi čtyřmi soubory; porucha na každé operaci odložení. Druhé otevření
     * bez poruchy odložení dokončí (nebo už je hotové), třetí vrátí `Chybi([T])`; T* bajtově shodné.
     */
    @Test
    fun odlozeniPoruchaNaKazdeOperaci() = sCore { adresar ->
        var k = 1
        var posledniPocet = 0
        while (k < 80) {
            val a = cesta(adresar, "k$k")
            platforma.mkdir(a)
            val puvodni = mapOf(
                "" to deterministickeBajty(8192, k.toLong()),
                "-wal" to Random(k).nextBytes(4096),
                "-shm" to Random(k + 1000).nextBytes(32768),
                "-journal" to Random(k + 2000).nextBytes(512),
            )
            puvodni.forEach { (pripona, b) -> platforma.zapis(cesta(a, prod.nazev + pripona), b) }
            val pred = otiskyAdresare(a)
            val porucha = PoruchoveUpravyVse(platforma.uloziste(a).upravy, k)
            val o = Otevirac(a, upravy = { porucha })
            val r1 = o.otevri(EetEnvironment.PRODUKCE, zalozeni = Zalozeni.NEZAKLADAT)
            posledniPocet = porucha.operace.size
            if (!porucha.nastala) {
                assertIs<OtevreniVysledek.Poskozena>(r1, "bez poruchy")
                assertTrue(r1.odlozeniDokonceno)
                break
            }
            overVysledekPoruchy(r1, k, porucha.operace)
            overNicSeNesmazalo(pred, otiskyAdresare(a))
            o.upravy = { it }
            val r2 = o.otevri(EetEnvironment.PRODUKCE, zalozeni = Zalozeni.NEZAKLADAT)
            val t = when (r2) {
                is OtevreniVysledek.Poskozena -> {
                    assertTrue(r2.odlozeniDokonceno, "k=$k: $r1 → $r2")
                    // rozpracované odložení se dokončí se stejným T
                    if (r1 is OtevreniVysledek.Poskozena) assertEquals(r1.odlozenySoubor, r2.odlozenySoubor, "k=$k")
                    r2.odlozenySoubor
                }

                is OtevreniVysledek.Chybi -> r2.odlozene.single()

                // r1 přesunulo vše, selhal až úklid

                else -> error("k=$k (${porucha.operace[k - 1]}): $r1 → $r2")
            }
            puvodni.forEach { (pripona, b) ->
                assertContentEquals(b, platforma.cti(cesta(a, t + pripona)), "k=$k $pripona")
            }
            assertFalse(platforma.existuje(cesta(a, prod.nazev)), "k=$k: .db zůstal")
            assertFalse(platforma.existuje(cesta(a, prod.priznak.nazev)), "k=$k: příznak zůstal")
            // právě jedno odložení, žádný druhý T
            assertEquals(
                OtevreniVysledek.Chybi(listOf(t), false),
                o.otevri(EetEnvironment.PRODUKCE, zalozeni = Zalozeni.NEZAKLADAT),
            )
            overNicSeNesmazalo(pred, otiskyAdresare(a))
            k++
        }
        println("PoruchyOtevreni ${platforma.nazev} odložení: operací $posledniPocet, k do $k")
        assertTrue(k > 10, "málo operací: $k")
    }

    /**
     * Příznak `ZJISTENO` + skutečně poškozená stránka: kontrola jen pro čtení selže → odložení. Porucha na
     * každé operaci; `.db` se nikdy nezmění ani neztratí.
     */
    @Test
    fun priznakAPoskozenaStrankaPoruchy() = sCore { adresar ->
        var k = 1
        while (k < 80) {
            val a = cesta(adresar, "k$k")
            platforma.mkdir(a)
            pripravDb(a) { t -> repeat(30) { t.trzba() } }
            val root = otevriDb(platforma.tovarna(a), parametry()).pouzij {
                it.dotazLong("SELECT rootpage FROM sqlite_master WHERE type = 'table' AND name = 'trzba'")!!
            }
            val b = platforma.cti(cesta(a, pg.nazev))
            b[((root - 1) * velikostStranky(b)).toInt()] = 0
            platforma.zapis(cesta(a, pg.nazev), b)
            platforma.zapis(
                cesta(a, pg.priznak.nazev),
                Priznak(StavPriznaku.ZJISTENO, 7, 1, DuvodPoskozeni.SQLITE_CORRUPT, 7).bajty(),
            )
            val pred = otiskyAdresare(a)
            val porucha = PoruchoveUpravyVse(platforma.uloziste(a).upravy, k)
            val o = Otevirac(a, upravy = { porucha })
            val r1 = o.otevri()
            if (!porucha.nastala) {
                assertIs<OtevreniVysledek.Poskozena>(r1)
                break
            }
            overVysledekPoruchy(r1, k, porucha.operace)
            overNicSeNesmazalo(pred, otiskyAdresare(a))
            if (platforma.existuje(cesta(a, pg.nazev))) {
                assertContentEquals(b, platforma.cti(cesta(a, pg.nazev)), "k=$k")
            }
            o.upravy = { it }
            val t = when (val r2 = o.otevri(zalozeni = Zalozeni.NEZAKLADAT)) {
                is OtevreniVysledek.Poskozena -> r2.odlozenySoubor.also { assertTrue(r2.odlozeniDokonceno, "k=$k") }
                is OtevreniVysledek.Chybi -> r2.odlozene.single()
                else -> error("k=$k (${porucha.operace[k - 1]}): $r1 → $r2")
            }
            assertContentEquals(b, platforma.cti(cesta(a, t)), "k=$k")
            assertFalse(platforma.existuje(cesta(a, pg.priznak.nazev)), "k=$k")
            overNicSeNesmazalo(pred, otiskyAdresare(a))
            k++
        }
        assertTrue(k > 5, "málo operací: $k")
    }

    /**
     * Snímek před migrací na [FALESNA_VERZE]: porucha na každé operaci → `ChybaIo`, DB v původní verzi se stejnou
     * evidencí, nebo (porucha až po commitu migrace) v nové verzi s platným snímkem. Další otevření bez
     * poruchy → nová verze, **právě jeden** snímek se stejnou evidencí a jedna `udalost(MIGRACE)`.
     */
    @Suppress("CyclomaticComplexMethod") // výčet tolerovaných operací při jednorázové poruše
    @Test
    fun snimekPoruchaNaKazdeOperaci() = sCore { adresar ->
        val falesna = hakyFalesneMigrace()
        val upozorneniMigrace =
            listOf(UpozorneniPriOtevreni.Migrace(VERZE_KODU, FALESNA_VERZE, pg.snimek(VERZE_KODU, 1).nazev))
        var k = 1
        var posledniPocet = 0
        while (k < 80) {
            val a = cesta(adresar, "k$k")
            platforma.mkdir(a)
            var otisk = ""
            pripravDb(a) { t ->
                repeat(5) { t.pokus(t.trzba()) }
                otisk = otiskObsahu { sql -> t.d.radek(sql) }
            }
            val porucha = PoruchoveUpravyVse(platforma.uloziste(a).upravy, k)
            val o = Otevirac(a, upravy = { porucha })
            val r1 = o.otevri(haky = falesna)
            posledniPocet = porucha.operace.size
            if (!porucha.nastala) {
                assertIs<OtevreniVysledek.Ok>(r1)
                break
            }
            if (r1 is OtevreniVysledek.Ok) {
                // Android: androidx helper po výjimce z callbacku zkusí otevření za 500 ms znovu (O5) –
                // jednorázová porucha snímku tak skončí úspěchem; snímek musí být i tak platný a jediný
                // Porucha čtení záznamu neshody (po migraci) otevření nezastaví: audit se přeskočí (docs/32 kap. 5.3)
                val operace = porucha.operace[k - 1]
                val cteniZaznamu = "ctiSmazatelny" in operace && "neshoda-schematu" in operace
                // úklid `pred-obnovou` po úspěšném otevření (`existuje`, `vypis`) chybu polyká, otevření nezastaví
                val uklidPoOtevreni = (operace == "existuje ${pg.nazev}" || operace.startsWith("vypis")) &&
                    porucha.operace.drop(k).all { it.startsWith("vypis") }
                assertTrue(
                    platforma.nazev.startsWith("Android") || cteniZaznamu || uklidPoOtevreni,
                    "k=$k ($operace): $r1",
                )
                assertEquals(
                    upozorneniMigrace,
                    r1.upozorneni.filterIsInstance<UpozorneniPriOtevreni.Migrace>(),
                    "k=$k",
                )
                r1.core.zavri()
            } else {
                assertEquals(OtevreniVysledek.ChybaIo(KodSqlite.IOERR), r1, "k=$k (${porucha.operace[k - 1]})")
            }
            val verze = userVersionZHlavicky(platforma.cti(cesta(a, pg.nazev)))
            assertTrue(verze == VERZE_KODU || verze == FALESNA_VERZE, "k=$k: verze $verze")
            val snimky = platforma.vypis(a).filter { "pred-migraci" in it && !it.endsWith(".tmp") }
            if (verze == FALESNA_VERZE) {
                assertEquals(listOf(pg.snimek(VERZE_KODU, 1).nazev), snimky, "k=$k: migrace bez snímku")
            }
            for (sn in snimky) overSnimek(a, sn, otisk, k)
            o.upravy = { it }
            val c = o.ok(haky = falesna)
            assertEquals(FALESNA_VERZE, c.driver.userVersion(), "k=$k")
            assertEquals(
                1L,
                c.driver.dotazLong("SELECT count(*) FROM udalost WHERE typ = '${TypUdalosti.MIGRACE}'"),
                "k=$k",
            )
            val migrace = c.upozorneni.value.filterIsInstance<UpozorneniPriOtevreni.Migrace>()
            if (verze == VERZE_KODU) assertEquals(upozorneniMigrace, migrace, "k=$k")
            // evidence beze změny migrací (testovací DDL jen přidá tabulku); PROBIHA → PRERUSENO až v kroku 8
            assertEquals(5L, c.driver.dotazLong("SELECT count(*) FROM trzba"), "k=$k")
            assertEquals(5L, c.driver.dotazLong("SELECT count(*) FROM pokus_odeslani"), "k=$k")
            c.zavri()
            assertEquals(
                listOf(pg.snimek(VERZE_KODU, 1).nazev),
                platforma.vypis(a).filter { "pred-migraci" in it && !it.endsWith(".tmp") },
                "k=$k: čekán právě jeden snímek",
            )
            overSnimek(a, pg.snimek(VERZE_KODU, 1).nazev, otisk, k)
            k++
        }
        println("PoruchyOtevreni ${platforma.nazev} snímek: operací $posledniPocet, k do $k")
        assertTrue(k > 5, "málo operací: $k")
    }

    private fun overSnimek(a: String, nazev: String, otisk: String, k: Int) {
        val poradi = nazev.substringAfter("v$VERZE_KODU").removePrefix("-").ifEmpty { "1" }.toInt()
        val n = pg.snimek(VERZE_KODU, poradi)
        CteciDb(platforma.uloziste(a).otevriJenProCteni(n)).use { c ->
            assertEquals(VERZE_KODU, c.userVersion(), "k=$k $nazev")
            assertEquals(otisk, c.otiskObsahu(), "k=$k $nazev")
            assertTrue(c.integrityCheck(), "k=$k $nazev")
        }
    }

    /** Porucha čtení příznaku nebo výpisu při `Chybi` → `ChybaIo`, nikdy `Chybi` (nebo produkce „bez DB“). */
    @Test
    fun poruchaCteniNikdyNeniChybi() = sCore { adresar ->
        var k = 1
        while (k < 20) {
            val a = cesta(adresar, "k$k")
            platforma.mkdir(a)
            platforma.zapis(cesta(a, "${prod.nazev}.poskozena-5"), byteArrayOf(1))
            val porucha = PoruchoveUpravyVse(platforma.uloziste(a).upravy, k)
            val r = Otevirac(a, upravy = { porucha }).otevri(EetEnvironment.PRODUKCE, zalozeni = Zalozeni.NEZAKLADAT)
            if (!porucha.nastala) {
                assertEquals(OtevreniVysledek.Chybi(listOf("${prod.nazev}.poskozena-5"), false), r)
                break
            }
            assertEquals(OtevreniVysledek.ChybaIo(KodSqlite.IOERR), r, "k=$k (${porucha.operace[k - 1]})")
            assertEquals(setOf("${prod.nazev}.poskozena-5"), platforma.vypis(a), "k=$k")
            k++
        }
        assertTrue(k > 2, "málo operací: $k")
    }
}
