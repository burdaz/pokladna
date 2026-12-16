package cz.ok3nko.eet.crypto

import cz.ok3nko.eet.api.EetEnvironment
import java.security.KeyFactory
import java.security.PrivateKey
import java.security.interfaces.RSAPrivateCrtKey
import java.security.spec.PKCS8EncodedKeySpec

/**
 * JVM (testy, nástroje): procesní úložiště v paměti (docs/31 kap. 4.4). Nová instance [KlicoveUloziste]
 * klíč najde; testy ho čistí [vycistitProTesty].
 */
@Suppress("TooManyFunctions") // implementace rozhraní PlatformaKlicu + dvě pomocné funkce testů
internal object JvmUloziste : PlatformaKlicu {

    private class Zaznam(val klic: PrivateKey, val der: ByteArray, var instalace: String)

    private val mapa = HashMap<String, Zaznam>()

    private fun klic(p: EetEnvironment, alias: String) = "${p.name}/$alias"

    private fun zaznam(p: EetEnvironment, alias: String): Zaznam? = synchronized(mapa) { mapa[klic(p, alias)] }

    /** Vyprázdní úložiště (jen testy). */
    internal fun vycistitProTesty() = synchronized(mapa) { mapa.clear() }

    /** Vloží klíč přímo, bez kontrol [KlicoveUloziste.uloz] (jen testy: poškozený klíč téhož páru, cizí klíč). */
    internal fun vlozProTesty(p: EetEnvironment, alias: String, klic: PrivateKey, der: ByteArray, instalace: String) =
        synchronized(mapa) { mapa[klic(p, alias)] = Zaznam(klic, der.copyOf(), instalace) }

    override fun cti(prostredi: EetEnvironment, alias: String, verejnyPkcs1: ByteArray): CteniKlice {
        val z = zaznam(prostredi, alias) ?: return CteniKlice.Zadny
        val v = (z.klic as? RSAPrivateCrtKey)?.let {
            RsaVerejny.z(it.modulus.toByteArray(), it.publicExponent.toByteArray())
        }
        return if (v == null) CteniKlice.Chyba(DruhChybyPodpisu.PODPIS, null, "typKlice") else CteniKlice.Klic(v)
    }

    override fun zapis(
        prostredi: EetEnvironment,
        alias: String,
        klic: KlicVPameti,
        verejnyPkcs1: ByteArray,
        certifikatDer: ByteArray,
        instalace: String,
    ): ZapisKlice {
        val k = (klic as? JcaKlic)?.privatni ?: return ZapisKlice.Chyba("typKlice-jca")
        // vlastní kopie (PKCS#8), nezávislá na zahození klíče v NactenyP12
        val kopie = KeyFactory.getInstance(k.algorithm).generatePrivate(PKCS8EncodedKeySpec(k.encoded))
        vlozProTesty(prostredi, alias, kopie, certifikatDer, instalace)
        return ZapisKlice.Ok
    }

    override fun vymen(
        prostredi: EetEnvironment,
        alias: String,
        klic: KlicVPameti,
        verejnyPkcs1: ByteArray,
        certifikatDer: ByteArray,
        instalace: String,
    ): ZapisKlice = zapis(prostredi, alias, klic, verejnyPkcs1, certifikatDer, instalace)

    override fun dopln(
        prostredi: EetEnvironment,
        alias: String,
        verejnyPkcs1: ByteArray,
        certifikatDer: ByteArray,
        instalace: String,
    ): ZapisKlice = synchronized(mapa) {
        mapa[klic(prostredi, alias)]?.instalace = instalace
        ZapisKlice.Ok
    }

    override fun podepis(
        prostredi: EetEnvironment,
        alias: String,
        verejnyPkcs1: ByteArray,
        data: ByteArray,
    ): ByteArray {
        val z = zaznam(prostredi, alias) ?: throw EetPodpisException(DruhChybyPodpisu.KLIC_CHYBI, null, "zadnyKlic")
        return podepisJca(z.klic, data)
    }

    override fun smaz(prostredi: EetEnvironment, alias: String): Boolean {
        synchronized(mapa) { mapa.remove(klic(prostredi, alias)) }
        return true
    }

    override fun existuje(prostredi: EetEnvironment, alias: String, instalace: String?): StavAliasu {
        val z = zaznam(prostredi, alias) ?: return StavAliasu.Ne
        return if (instalace == null || z.instalace == instalace) StavAliasu.Ano else StavAliasu.Ne
    }

    override fun aktualizujInstalaci(prostredi: EetEnvironment, alias: String, instalace: String): Boolean =
        synchronized(mapa) {
            val z = mapa[klic(prostredi, alias)] ?: return@synchronized false
            z.instalace = instalace
            true
        }

    override fun seznam(prostredi: EetEnvironment): List<String> = synchronized(mapa) {
        val prefix = "${prostredi.name}/"
        mapa.keys.filter { it.startsWith(prefix) }.map { it.removePrefix(prefix) }
    }

    override fun ulozenyCertifikat(prostredi: EetEnvironment, alias: String): ByteArray? =
        zaznam(prostredi, alias)?.der?.copyOf()

    override fun smazAliasSpiku(): Boolean = true
}

internal actual fun vychoziPlatformaKlicu(): PlatformaKlicu = JvmUloziste
