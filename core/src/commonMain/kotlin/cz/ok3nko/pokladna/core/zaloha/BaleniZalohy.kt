package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.pokladna.core.db.NazevSouboru
import cz.ok3nko.pokladna.core.db.ProudovyZapis

/** Překročen limit formátu (kap. 2.3): manifest, DB nebo ZIP. */
internal class ZalohaPrilisVelkaException : IllegalStateException("Záloha překročila limit formátu")

/** ZIP není platný (počet nebo názvy položek, CRC, poškození); [duvod] jen do logu. */
internal class ZalohaZipException(val duvod: String) : IllegalStateException("ZIP zálohy není platný")

/** Velikost a SHA-256 (hex, malá písmena) souboru nebo položky. */
internal class OtiskSouboru(val bajtu: Long, val sha256: String)

/** Zkontrolovaný ZIP: bajty manifestu a otisk rozbalené DB (počítaný proudově). */
internal class ObsahZip(val manifest: ByteArray, val db: OtiskSouboru)

/**
 * Balení zálohy (docs/41 kap. 6.4): ZIP s položkami `manifest.txt` a `pokladna.db` (v tomto pořadí a právě
 * dvě). Implementace na JVM a Androidu v `jvmCommon` přes `java.util.zip` a `MessageDigest`, na iOS
 * [BaleniZipKontejner] nad zlib a CommonCrypto. Paměť: DB se čte po blocích, v paměti je jen hotový ZIP.
 */
internal interface BaleniZalohy {
    val podporovano: Boolean

    /** Velikost a SHA-256 souboru v adresáři DB, čteno proudově. */
    fun otiskSouboru(n: NazevSouboru): OtiskSouboru

    /** SHA-256 (hex) bajtů. */
    fun otisk(bajty: ByteArray): String

    /**
     * ZIP v paměti: [manifest] a pak soubor [db]. Překročení limitů ([LimityZalohy]) = [ZalohaPrilisVelkaException].
     * [cas] = epoch s pro časové značky položek.
     */
    fun zabal(manifest: ByteArray, db: NazevSouboru, cas: Long): ByteArray

    /**
     * Projde ZIP znovu: právě dvě položky s přesnými názvy a pořadím, CRC, limity velikosti. Porušení =
     * [ZalohaZipException], překročení limitu = [ZalohaPrilisVelkaException].
     */
    fun zkontroluj(zip: ByteArray): ObsahZip

    /** Obsah položky `pokladna.db` v paměti (jen testy a malé DB; po [zkontroluj]). */
    fun rozbalDb(zip: ByteArray): ByteArray

    /**
     * Proudové rozbalení při obnově (docs/43 kap. 2.3, 2.7): právě dvě položky s přesnými názvy a manifestem první,
     * limity ([LimityZalohy]) se počítají ze **skutečně přečtených bajtů** (ne z hlavičky ZIPu), CRC se ověří na konci
     * položky. Položka `pokladna.db` jde po blocích do [db]; název položky se nikdy nepoužije jako cesta.
     * Vrací manifest a otisk (SHA-256, velikost) skutečně zapsaných bajtů; soubor je použitelný až po návratu.
     */
    fun rozbal(zip: ByteArray, db: ProudovyZapis): ObsahZip

    /**
     * Prvních nejvýš [LimityZalohy.MAX_MANIFEST] + 1 bajtů (o bajt víc, aby šlo poznat překročení) první položky
     * `manifest.txt` **bez dalších kontrol** (třetí
     * položka, DB, CRC dalších položek se nečtou); `null` = první položka není `manifest.txt`. Slouží ke zjištění verze
     * formátu dřív, než přísná kontrola odmítne záloha z budoucí verze jako „neplatný formát“ (docs/43 kap. 2.7).
     */
    fun prvniManifest(zip: ByteArray): ByteArray?

    /** Platforma bez balení: [podporovano] = `false`, ostatní volání jsou chyba programu. */
    object Nepodporovano : BaleniZalohy {
        override val podporovano: Boolean = false

        override fun otiskSouboru(n: NazevSouboru): OtiskSouboru = nepodporovano()

        override fun otisk(bajty: ByteArray): String = nepodporovano()

        override fun zabal(manifest: ByteArray, db: NazevSouboru, cas: Long): ByteArray = nepodporovano()

        override fun zkontroluj(zip: ByteArray): ObsahZip = nepodporovano()

        override fun rozbalDb(zip: ByteArray): ByteArray = nepodporovano()

        override fun rozbal(zip: ByteArray, db: ProudovyZapis): ObsahZip = nepodporovano()

        override fun prvniManifest(zip: ByteArray): ByteArray? = nepodporovano()

        private fun nepodporovano(): Nothing = throw UnsupportedOperationException("Balení zálohy není podporováno")
    }
}
