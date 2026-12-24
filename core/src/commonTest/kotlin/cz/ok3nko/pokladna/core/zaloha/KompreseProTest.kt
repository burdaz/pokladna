package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.pokladna.core.db.NazevSouboru
import cz.ok3nko.pokladna.core.db.platforma

// Platformní primitiva ZIP kontejneru v testech (docs/53 kap. 11.1): JVM a Android `java.util.zip` a `MessageDigest`
// (`jvmTest`, kopie v `androidDeviceTest`), iOS **produkční** `KompreseZlibIos` a `Sha256CommonCrypto`. Stejná
// sada testů kontejneru tak běží v CI na JVM a lokálně na simulátoru nad systémovou zlib.

/** Raw DEFLATE a CRC-32 platformy. */
internal expect fun kompreseProTest(): KompreseZip

/** Proudový SHA-256 platformy. */
internal expect fun shaProTest(): ProudovySha256

/** Nastaví časové pásmo procesu ([zona] `null` = výchozí systému) a vrátí předchozí (pro `finally`). */
internal expect fun nastavPasmoProcesu(zona: String?): String?

/** Čtení souboru v adresáři přes [platforma] po malých blocích (kontejner nad libovolnou platformou testů). */
internal class CteniDbSouboruTest(private val adresar: String) : CteniDbSouboru {
    override fun <T> proudove(n: NazevSouboru, blok: (ctiBlok: (ByteArray) -> Int) -> T): T {
        val obsah = platforma.cti("$adresar/${n.nazev}")
        var i = 0
        return blok { buf ->
            if (i >= obsah.size) {
                -1
            } else {
                // nejvýš 10 000 B: kontejner musí zvládnout i čtení kratší, než je jeho blok
                val n2 = minOf(buf.size, obsah.size - i, CAST_B)
                obsah.copyInto(buf, 0, i, i + n2)
                i += n2
                n2
            }
        }
    }

    private companion object {
        const val CAST_B = 10_000
    }
}

/** Kontejner nad primitivy platformy a souborem v [adresar]. */
internal fun kontejnerProTest(adresar: String): BaleniZipKontejner =
    BaleniZipKontejner(kompreseProTest(), ::shaProTest, CteniDbSouboruTest(adresar))
