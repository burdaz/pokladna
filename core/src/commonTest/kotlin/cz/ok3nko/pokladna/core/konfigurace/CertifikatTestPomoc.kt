@file:OptIn(TestovaciApiEet::class, ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.konfigurace

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.certifikat.DerCteni
import cz.ok3nko.eet.certifikat.MAX_DER_CA_B
import cz.ok3nko.eet.certifikat.OverenyCertifikat
import cz.ok3nko.eet.certifikat.VysledekDer
import cz.ok3nko.eet.certifikat.X509Udaje
import cz.ok3nko.eet.crypto.DruhChybyPodpisu
import cz.ok3nko.eet.crypto.NactenyP12
import cz.ok3nko.eet.crypto.OvereniKlice
import cz.ok3nko.eet.crypto.TestovaciApiEet
import cz.ok3nko.eet.crypto.UlozeniKlice
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.platform.SpravaKlicu
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.decrementAndFetch
import kotlin.concurrent.atomics.fetchAndIncrement
import kotlin.concurrent.atomics.incrementAndFetch
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

// Pomůcky testů importu certifikátu (docs/31 kap. 8.3): fake úložiště klíčů, `.p12` bez klíče (opt-in),
// syntetické vektory z `TestovaciCertifikaty.kt` (kopie z eet, tytéž bajty).

/** PG leaf pod skutečnou PG SubCA (N-4: Shoda ROOT). */
internal val PG_A: NactenyP12
    get() = p12(SyntetickeCertifikaty.LEAF_PG_BEZ_OID, VerejneCa.PG_SUB, VerejneCa.PG_ROOT)

/** Jiný PG leaf (jiný otisk) s OID 10.4. */
internal val PG_B: NactenyP12
    get() = p12(SyntetickeCertifikaty.LEAF_PG_OID_10_4, VerejneCa.PG_SUB, VerejneCa.PG_ROOT)

internal fun p12(leaf: ByteArray, vararg ostatni: ByteArray): NactenyP12 = NactenyP12.testovaci(leaf, ostatni.toList())

internal fun udaje(der: ByteArray): X509Udaje = assertIs<VysledekDer.Ok>(DerCteni.certifikat(der, MAX_DER_CA_B)).udaje

internal fun otisk16(der: ByteArray): String = udaje(der).otiskSha256.take(16)

/**
 * Fake úložiště klíčů (docs/31 kap. 8.3): mapa alias → DER. [vysledekUlozeni]/[overeni] vnutí výsledek;
 * [cekaniMs] = blokující čekání v `uloz` (test zámku), [maxSoubezne] = nejvíc souběžných `uloz`.
 */
internal class FakeSpravaKlicu : SpravaKlicu {
    val klice = mutableMapOf<String, ByteArray>()
    val zapsane = mutableSetOf<String>()
    val smazane = mutableListOf<String>()
    val prostrediUlozeni = mutableListOf<EetEnvironment>()
    var vysledekUlozeni: UlozeniKlice? = null
    var overeni: OvereniKlice? = null
    var cekaniMs = 0L
    private val ulozeni = AtomicInt(0)
    private val soubezne = AtomicInt(0)
    private val maxSoub = AtomicInt(0)

    val pocetUlozeni: Int get() = ulozeni.load()
    val maxSoubezne: Int get() = maxSoub.load()

    override fun uloz(overeny: OverenyCertifikat, p12: NactenyP12, instalace: String): UlozeniKlice {
        ulozeni.fetchAndIncrement()
        val n = soubezne.incrementAndFetch()
        while (true) {
            val m = maxSoub.load()
            if (n <= m || maxSoub.compareAndSet(m, n)) break
        }
        try {
            if (cekaniMs > 0) {
                val z = TimeSource.Monotonic.markNow()
                while (z.elapsedNow() < cekaniMs.milliseconds) { /* blokující čekání jako AndroidKeyStore */ }
            }
            prostrediUlozeni += overeny.prostredi
            vysledekUlozeni?.let { return it }
            val alias = overeny.alias
            return if (alias in klice) {
                UlozeniKlice.Ulozeno(novy = false)
            } else {
                klice[alias] = overeny.leaf.der
                zapsane += alias
                UlozeniKlice.Ulozeno(novy = true)
            }
        } finally {
            soubezne.decrementAndFetch()
        }
    }

    override fun overUlozeny(prostredi: EetEnvironment, alias: String, certifikatDer: ByteArray): OvereniKlice =
        overeni ?: when {
            alias !in klice -> OvereniKlice.Chyba(DruhChybyPodpisu.KLIC_CHYBI, null)
            klice.getValue(alias).contentEquals(certifikatDer) -> OvereniKlice.Ok
            else -> OvereniKlice.Nesouhlasi
        }

    override fun smaz(prostredi: EetEnvironment, alias: String): Boolean {
        smazane += alias
        klice.remove(alias)
        return true
    }

    override fun zapsaneVTomtoBehu(): Set<String> = zapsane.toSet()
}

internal fun PokladnaCore.t(): TestDb = TestDb(driver, prostredi)

/** Události certifikátu jako `TYP|detail` v pořadí. */
internal fun PokladnaCore.auditCertifikatu(): List<String> =
    driver.radky("SELECT typ, detail FROM udalost WHERE typ LIKE 'CERTIFIKAT_%' ORDER BY id", 2)

/** Poslední záznam `udalost` jako `TYP|detail`. */
internal fun PokladnaCore.posledniUdalost(): String =
    driver.radky("SELECT typ, detail FROM udalost ORDER BY id DESC LIMIT 1", 2).single()

internal fun PokladnaCore.aktivniId(): Long? = driver.dotazLong("SELECT id FROM certifikat WHERE aktivni = 1")

internal fun PokladnaCore.pocetCertifikatu(): Long = driver.dotazLong("SELECT count(*) FROM certifikat")!!
