package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.crypto.Sha256
import cz.ok3nko.pokladna.core.db.SouborDb
import cz.ok3nko.pokladna.core.db.VERZE_KODU
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.sCore
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

/**
 * Podvržené ZIPy sestavené po bajtech (docs/43 kap. 2.7, docs/41 kap. 2.3): hlavičky, které `ZipOutputStream` nezapíše.
 * V `commonTest`, aby běžely i nad implementací `java.util.zip` v Androidu. Položky jsou uložené bez komprese
 * (metoda 0), velikosti v místní hlavičce.
 */
class ZipPodvrhyTest {
    /** Položka ZIPu; [velikost] = velikost v hlavičkách (výchozí skutečná), [crc] = CRC-32 v hlavičkách. */
    private class Polozka(
        val nazev: String,
        val data: ByteArray,
        val velikost: Int = data.size,
        val crc: Int = crc32(data),
    )

    private class Zapis {
        private val casti = mutableListOf<ByteArray>()
        var delka = 0
            private set

        fun bajty(b: ByteArray) = apply {
            casti += b
            delka += b.size
        }

        fun cislo(v: Int, bajtu: Int) = bajty(ByteArray(bajtu) { (v ushr (8 * it)).toByte() })

        fun hotovo(): ByteArray {
            val v = ByteArray(delka)
            var i = 0
            for (c in casti) {
                c.copyInto(v, i)
                i += c.size
            }
            return v
        }
    }

    private fun Zapis.mistni(p: Polozka) = cislo(0x04034b50, 4).spolecne(p).cislo(0, 2)
        .bajty(p.nazev.encodeToByteArray()).bajty(p.data)

    /** Pole společná místní a centrální hlavičce: verze, příznaky, metoda 0, čas, CRC, velikosti, délka názvu. */
    private fun Zapis.spolecne(p: Polozka) = cislo(20, 2).cislo(0, 2).cislo(0, 2).cislo(0, 2).cislo(0x21, 2)
        .cislo(p.crc, 4).cislo(p.velikost, 4).cislo(p.velikost, 4).cislo(p.nazev.length, 2)

    /** ZIP s [mistni] položkami v datech a [centralni] v centrálním adresáři (běžně tytéž). */
    private fun zip(mistni: List<Polozka>, centralni: List<Polozka> = mistni): ByteArray {
        val z = Zapis()
        val pozice = mutableMapOf<Polozka, Int>()
        for (p in mistni) {
            pozice[p] = z.delka
            z.mistni(p)
        }
        val zacatek = z.delka
        for (p in centralni) {
            z.cislo(0x02014b50, 4).cislo(20, 2).spolecne(p).cislo(0, 2).cislo(0, 2).cislo(0, 2).cislo(0, 2).cislo(0, 4)
                .cislo(pozice[p] ?: 0, 4).bajty(p.nazev.encodeToByteArray())
        }
        val delka = z.delka - zacatek
        z.cislo(0x06054b50, 4).cislo(0, 4).cislo(centralni.size, 2).cislo(centralni.size, 2)
            .cislo(delka, 4).cislo(zacatek, 4).cislo(0, 2)
        return z.hotovo()
    }

    private class Vstup(val manifest: Polozka, val db: Polozka)

    /** Platný manifest a DB (fixtura); [db] = co manifest popisuje. */
    private fun vstup(db: ByteArray = fixturaDb()): Vstup {
        val m = ManifestZalohy(
            "123e4567-e89b-42d3-a456-426614174000", CAS_ZALOHY, "PLAYGROUND", "PLNY", 0, VERZE_KODU, db.size.toLong(),
            Sha256.digest(db).toHexString(), 0, TrezorStavZalohy.CHYBI, emptyList(),
        ).zapis()
        return Vstup(Polozka("manifest.txt", m), Polozka("pokladna.db", db))
    }

    /** Výsledek načtení [zip] a dočasné soubory, které po něm zůstaly. */
    private suspend fun nacti(zip: ByteArray): Pair<String, List<String>> {
        val (v, novy) = nactiDoNovehoTelefonu(zip)
        try {
            return kodVysledku(v) to platforma.vypis(novy).filter { ".obnova" in it }
        } finally {
            platforma.smaz(novy)
        }
    }

    private suspend fun odmitne(zip: ByteArray, kod: String, popis: String) {
        assertEquals(kod to emptyList(), nacti(zip), popis)
    }

    private fun podporovano(adresar: String) = platforma.uloziste(adresar).baleni.podporovano

    /**
     * Balení platformy je přísný ZIP kontejner (iOS, docs/53 kap. 4.2): přijme jen DEFLATE v souvislém rozložení
     * s adresářem a EOCD na konci, takže podvrhy s metodou 0, bez adresáře nebo s daty navíc odmítne už jako ZIP
     * (`format_zip`), kde `java.util.zip` čte lokální hlavičky postupně a rozhodne až otisk nebo obsah.
     */
    private fun prisny(adresar: String) = platforma.uloziste(adresar).baleni is BaleniZipKontejner

    /** Tytéž položky jako DEFLATE s datovým deskriptorem (tvar `BaleniZip`), který přijme i přísný kontejner. */
    private fun zipDeflate(v: Vstup) = StavitelZip(
        listOf(PolozkaStavitele(v.manifest.nazev, v.manifest.data), PolozkaStavitele(v.db.nazev, v.db.data)),
    ).sestav()

    @Test
    fun rucneSestavenyZipProjdeADbJeBajtoveStejna() = sCore { a ->
        if (!podporovano(a)) return@sCore
        val v = vstup()
        val u = platforma.uloziste(a)
        val o = ObnovaZalohy.vytvor(
            u,
            EetEnvironment.PLAYGROUND,
            cz.ok3nko.pokladna.core.platform.FakeHodiny(CAS_ZALOHY),
        )
        if (prisny(a)) {
            assertEquals("format_zip", kodVysledku(o.nacti(zip(listOf(v.manifest, v.db)))), "metoda 0")
        }
        val platny = if (prisny(a)) zipDeflate(v) else zip(listOf(v.manifest, v.db))
        assertEquals("Ok", kodVysledku(o.nacti(platny)))
        val tmp = "$a/${SouborDb(EetEnvironment.PLAYGROUND).obnovaTmp.nazev}"
        assertContentEquals(v.db.data, platforma.cti(tmp))
    }

    @Test
    fun dvojiNazevViceAJinePoradiPolozek() = sCore { a ->
        if (!podporovano(a)) return@sCore
        val v = vstup()
        val jina = Polozka("pokladna.db", ByteArray(4096) { 7 })
        val spatne = mapOf(
            "dvakrát pokladna.db" to listOf(v.manifest, v.db, v.db),
            "druhá pokladna.db s jiným obsahem" to listOf(v.manifest, v.db, jina),
            "první pokladna.db podvržená" to listOf(v.manifest, jina, v.db),
            "dvakrát manifest.txt" to listOf(v.manifest, v.manifest, v.db),
            "obrácené pořadí" to listOf(v.db, v.manifest),
            "položka navíc na začátku" to listOf(Polozka("x", ByteArray(0)), v.manifest, v.db),
            "prázdná položka na konci" to listOf(v.manifest, v.db, Polozka("x", ByteArray(0))),
            "jiná velikost písmen" to listOf(v.manifest, Polozka("Pokladna.db", v.db.data)),
            "NUL v názvu" to listOf(v.manifest, Polozka("pokladna.db\u0000.txt", v.db.data)),
            "bez položek" to emptyList(),
        )
        for ((popis, polozky) in spatne) odmitne(zip(polozky), "format_zip", popis)
    }

    /** Hlavička tvrdí méně, než v souboru je: useknutá DB nesouhlasí s CRC nebo s manifestem. */
    @Test
    fun velikostVHlavicceNizsiNezSkutecna() = sCore { a ->
        if (!podporovano(a)) return@sCore
        val v = vstup()
        val mene = v.db.data.size - 4096
        val crcCelku = Polozka("pokladna.db", v.db.data, velikost = mene)
        odmitne(zip(listOf(v.manifest, crcCelku)), "format_zip", "CRC celé DB")
        val crcZkracene = Polozka("pokladna.db", v.db.data, mene, crc32(v.db.data.copyOf(mene)))
        // přísný kontejner: metoda 0 a data za položkou = neplatný ZIP; java.util.zip pozná až otisk z manifestu
        odmitne(zip(listOf(v.manifest, crcZkracene)), if (prisny(a)) "format_zip" else "format_sha", "CRC zkrácené DB")
        val manifest = Polozka("manifest.txt", v.manifest.data, 10, crc32(v.manifest.data.copyOf(10)))
        odmitne(zip(listOf(manifest, v.db)), "format_zip", "zkrácený manifest")
    }

    @Test
    fun velikostVHlavicceVyssiAVadneCrc() = sCore { a ->
        if (!podporovano(a)) return@sCore
        val v = vstup()
        val vic = Polozka("pokladna.db", v.db.data, velikost = v.db.data.size + 1_000_000)
        odmitne(zip(listOf(v.manifest, vic)), "format_zip", "vyšší velikost")
        val zaporna = Polozka("pokladna.db", v.db.data, velikost = -1)
        odmitne(zip(listOf(v.manifest, zaporna)), "format_zip", "velikost 4 GiB − 1")
        odmitne(zip(listOf(v.manifest, Polozka("pokladna.db", v.db.data, crc = 1))), "format_zip", "vadné CRC")
    }

    /** Hlavička DB ve WAL (bajty 18, 19 = 2): otevření pro zápis by ji přepsalo, takže se odmítne před čtením. */
    @Test
    fun dbVeWalSeOdmitne() = sCore { a ->
        if (!podporovano(a)) return@sCore
        val db = fixturaDb().also {
            it[18] = 2
            it[19] = 2
        }
        val v = vstup(db)
        odmitne(if (prisny(a)) zipDeflate(v) else zip(listOf(v.manifest, v.db)), "wal", "hlavička WAL")
    }

    /** Useknutí kdekoli v datech položek; bez centrálního adresáře jsou data celá a ověřená otiskem. */
    @Test
    fun useknutySoubor() = sCore { a ->
        if (!podporovano(a)) return@sCore
        val v = vstup()
        val cely = zip(listOf(v.manifest, v.db))
        val konecDat = zip(listOf(v.manifest, v.db), emptyList()).size - KONEC_B
        for (delka in listOf(1, 20, 60, v.manifest.data.size, cely.size / 2, konecDat - 1)) {
            odmitne(cely.copyOf(delka), "format_zip", "useknuto na $delka B")
        }
        // bez centrálního adresáře: java.util.zip data přečte (ověří je otisk), přísný kontejner adresář vyžaduje
        val bezAdresare = if (prisny(a)) "format_zip" else "Ok"
        assertEquals(bezAdresare, nacti(cely.copyOf(konecDat)).first, "chybí jen centrální adresář")
    }

    /**
     * Data za koncem a lživý centrální adresář: čte se proudově podle místních hlaviček, takže obsah navíc se nikdy
     * nepoužije – DB je vždy ta, kterou potvrzuje SHA-256 z manifestu.
     */
    @Test
    fun dataZaKoncemACentralniAdresarSeNepouziji() = sCore { a ->
        if (!podporovano(a)) return@sCore
        val v = vstup()
        val cely = zip(listOf(v.manifest, v.db))
        val navic = Polozka("dalsi.db", ByteArray(100) { 1 })
        // přísný kontejner (iOS) data navíc ani lživý adresář nepřijme vůbec (EOCD na konci, právě 2 záznamy)
        val ocekavano = if (prisny(a)) "format_zip" else "Ok"
        assertEquals(ocekavano, nacti(cely + ByteArray(5_000) { 9 }).first, "smetí za koncem")
        assertEquals(ocekavano, nacti(cely + zip(listOf(navic))).first, "druhý ZIP za koncem")
        val lzivy = zip(listOf(v.manifest, v.db), listOf(v.manifest, v.db, navic))
        assertEquals(ocekavano, nacti(lzivy).first, "adresář navíc")
        if (prisny(a)) {
            val d = zipDeflate(v)
            assertEquals("format_zip", nacti(d + ByteArray(5_000) { 9 }).first, "smetí za koncem DEFLATE")
            assertEquals("Ok", nacti(d).first, "kontrola: platný DEFLATE projde")
        }
    }

    private companion object {
        /** Délka záznamu konce centrálního adresáře. */
        const val KONEC_B = 22

        fun crc32(b: ByteArray): Int {
            var c = -1
            for (x in b) {
                c = c xor (x.toInt() and 0xFF)
                repeat(8) { c = if (c and 1 != 0) (c ushr 1) xor 0xEDB88320.toInt() else c ushr 1 }
            }
            return c.inv()
        }
    }
}
