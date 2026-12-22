package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.SouborDb
import cz.ok3nko.pokladna.core.db.VERZE_KODU
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.pripravDb
import cz.ok3nko.pokladna.core.db.sCore
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs

/**
 * Vstup obnovy: podvržené ZIPy (docs/43 kap. 2.7, 6.2 „Vstup“) – třetí položka, pořadí a názvy, cesta v názvu,
 * limity ze skutečných bajtů, nesoulad SHA-256 a velikosti. Sestavení ZIPu přes `java.util.zip` (jen JVM).
 */
class ObnovaVstupJvmTest {
    private fun zip(vararg polozky: Pair<String, ByteArray>): ByteArray {
        val v = ByteArrayOutputStream()
        ZipOutputStream(v).use { z ->
            for ((n, b) in polozky) {
                z.putNextEntry(ZipEntry(n))
                z.write(b)
                z.closeEntry()
            }
        }
        return v.toByteArray()
    }

    /** Platná DB (fixtura) a její platný manifest; vrací `(db, manifest bajty)`. */
    private fun dbAManifest(adresar: String, uprav: (Parametry) -> Parametry = { it }): Pair<ByteArray, ByteArray> {
        pripravNaplnenou(adresar)
        platforma.naNeWal(File(adresar, SouborDb(EetEnvironment.PLAYGROUND).nazev).path)
        val db = File(adresar, SouborDb(EetEnvironment.PLAYGROUND).nazev).readBytes()
        val o = platforma.uloziste(adresar).baleni.otiskSouboru(SouborDb(EetEnvironment.PLAYGROUND).db)
        val p = uprav(Parametry(o.bajtu, o.sha256))
        val m = ManifestZalohy(
            "123e4567-e89b-42d3-a456-426614174000", CAS_ZALOHY, "PLAYGROUND", "PLNY", 0, VERZE_KODU, p.bajtu, p.sha, 0,
            TrezorStavZalohy.CHYBI, emptyList(),
        ).zapis()
        return db to m
    }

    private class Parametry(val bajtu: Long, val sha: String)

    private suspend fun vysledek(zip: ByteArray) = nactiDoNovehoTelefonu(zip)

    private fun zbytky(adresar: String) = platforma.vypis(adresar).filter { ".obnova" in it }

    @Test
    fun platnyRucneSestavenyZipProjde() = sCore { adresar ->
        val (db, m) = dbAManifest(adresar)
        val (v, novy) = vysledek(zip("manifest.txt" to m, "pokladna.db" to db))
        try {
            assertIs<ObnovaVysledek.Ok<NahledObnovy>>(v)
        } finally {
            platforma.smaz(novy)
        }
    }

    @Test
    fun tretiPolozkaPoradiANazvy() = sCore { adresar ->
        val (db, m) = dbAManifest(adresar)
        val spatne = listOf(
            zip("manifest.txt" to m, "pokladna.db" to db, "dalsi.txt" to ByteArray(3)),
            zip("pokladna.db" to db, "manifest.txt" to m),
            zip("manifest.txt" to m),
            zip("manifest.txt" to m, "../pokladna.db" to db),
            zip("manifest.txt" to m, "/pokladna.db" to db),
            zip("manifest.txt" to m, "adr/pokladna.db" to db),
            zip("manifest.txt" to m, "pokladna.db/" to ByteArray(0)),
        )
        for (z in spatne) {
            val (v, novy) = vysledek(z)
            try {
                assertIs<ObnovaVysledek.NeplatnyFormat>(v)
                assertEquals(emptyList(), zbytky(novy))
            } finally {
                platforma.smaz(novy)
            }
        }
    }

    @Test
    fun nazevPolozkyNeniCestaNicSeNezapisemimoAdresar() = sCore { adresar ->
        val (db, m) = dbAManifest(adresar)
        val cil = File(platforma.novyAdresar())
        try {
            val (v, novy) = vysledek(zip("manifest.txt" to m, "../${cil.name}/utek.db" to db))
            try {
                assertIs<ObnovaVysledek.NeplatnyFormat>(v)
                assertFalse(File(cil, "utek.db").exists())
            } finally {
                platforma.smaz(novy)
            }
        } finally {
            platforma.smaz(cil.absolutePath)
        }
    }

    @Test
    fun nesouladManifestuSkutecnychBajtu() = sCore { adresar ->
        val (db, mSha) = dbAManifest(adresar) { Parametry(it.bajtu, "0".repeat(64)) }
        val (_, mVelikost) = dbAManifest(platforma.novyAdresar()) { Parametry(it.bajtu - 1, it.sha) }
        for (m in listOf(mSha, mVelikost)) {
            val (v, novy) = vysledek(zip("manifest.txt" to m, "pokladna.db" to db))
            try {
                assertEquals("sha", assertIs<ObnovaVysledek.NeplatnyFormat>(v).kontrola)
                assertEquals(emptyList(), zbytky(novy))
            } finally {
                platforma.smaz(novy)
            }
        }
    }

    @Test
    fun manifestNadOsmKiBAManifestBezDb() = sCore { adresar ->
        val (db, _) = dbAManifest(adresar)
        val velky = ByteArray(LimityZalohy.MAX_MANIFEST + 1) { 'a'.code.toByte() }
        val (v, novy) = vysledek(zip("manifest.txt" to velky, "pokladna.db" to db))
        try {
            assertIs<ObnovaVysledek.PrilisVelka>(v)
        } finally {
            platforma.smaz(novy)
        }
        val bezKlicu = "POKLADNA-ZALOHA 1\n".encodeToByteArray()
        val (v2, novy2) = vysledek(zip("manifest.txt" to bezKlicu, "pokladna.db" to db))
        try {
            assertIs<ObnovaVysledek.NeplatnyFormat>(v2)
        } finally {
            platforma.smaz(novy2)
        }
    }

    /** Hlavička ZIPu lže o velikosti: limit se počítá ze skutečných bajtů (ZIP bomba < 64 MiB, > 512 MiB rozbaleno). */
    @Test
    fun zipBombaSeZastaviNaLimituDb() = sCore { adresar ->
        val (_, m) = dbAManifest(adresar)
        val v = ByteArrayOutputStream()
        ZipOutputStream(v).use { z ->
            z.putNextEntry(ZipEntry("manifest.txt"))
            z.write(m)
            z.closeEntry()
            z.putNextEntry(ZipEntry("pokladna.db"))
            val nuly = ByteArray(1024 * 1024)
            repeat(520) { z.write(nuly) }
            z.closeEntry()
        }
        val bomba = v.toByteArray()
        assertEquals(true, bomba.size < LimityZalohy.MAX_ZIP, "bomba je pod limitem ZIPu: ${bomba.size}")
        val (vysl, novy) = vysledek(bomba)
        try {
            assertIs<ObnovaVysledek.PrilisVelka>(vysl)
            assertEquals(emptyList(), zbytky(novy))
        } finally {
            platforma.smaz(novy)
        }
    }

    @Test
    fun zipNadSedesatCtyriMiB() = sCore { _ ->
        val (v, novy) = vysledek(ByteArray(LimityZalohy.MAX_ZIP + 1))
        try {
            assertIs<ObnovaVysledek.PrilisVelka>(v)
        } finally {
            platforma.smaz(novy)
        }
    }

    @Test
    fun podvrzenaDbSeZmenenymSchematemSeOdmitneDriveNezSeCteObsah() = sCore { adresar ->
        pripravDb(adresar) { t ->
            naplnVsechnyTabulky(t)
            t.sql("DROP TRIGGER trzba_nemazat") // změněné schéma: chybí trigger
        }
        val (v, novy) = vysledek(zabalDb(adresar))
        try {
            assertEquals("schema", assertIs<ObnovaVysledek.KontrolaSelhala>(v).kontrola)
            assertEquals(emptyList(), zbytky(novy))
        } finally {
            platforma.smaz(novy)
        }
    }
}
