package cz.ok3nko.eet.crypto

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.certifikat.AliasKlice
import cz.ok3nko.eet.certifikat.DerCteni
import cz.ok3nko.eet.certifikat.MAX_DER_CA_B
import cz.ok3nko.eet.certifikat.OverenyCertifikat
import cz.ok3nko.eet.certifikat.VysledekDer
import cz.ok3nko.eet.certifikat.X509Udaje

/** Výsledek [KlicoveUloziste.uloz] (docs/31 kap. 4.1, 4.1.1). */
sealed interface UlozeniKlice {
    /**
     * @param novy klíč byl tímto voláním zapsán (nový nebo vyměněný); jen takový smí `core` smazat při `Nesouhlasi`.
     * @param vymenen řízená výměna téhož páru (uložený klíč nepodepisoval).
     */
    data class Ulozeno(val novy: Boolean, val vymenen: Boolean = false) : UlozeniKlice

    /** Klíč z `.p12` netvoří pár s certifikátem – nic nezapsáno. */
    data object ParNesouhlasi : UlozeniKlice

    /** Pod aliasem je klíč jiného páru – nikdy se nenahradí. */
    data object JinyKlicPodAliasem : UlozeniKlice

    /** Úložiště dočasně nedostupné (iOS před prvním odemčením −25308, Android API 33+ přechodná chyba). */
    data class Nedostupne(val kod: Long?) : UlozeniKlice

    /**
     * Jiná chyba; [puvod] mj. `typKlice-pkcs1` (certifikát bez RSA), `typKlice-verejny` (klíč není RSA),
     * `typKlice-jca` / `typKlice-ios` (platforma nedostala svůj typ klíče), `vymena`, `atributy`, `vicePolozek`,
     * `metadata`, `nesoulad`, `testovaci`, `zavreno` nebo `simpleName` výjimky ([PuvodChyby.z]).
     * `produkceVDebug` doplní adaptér v `shared`.
     */
    data class Chyba(val puvod: String) : UlozeniKlice
}

/** Výsledek [KlicoveUloziste.overUlozeny]. */
sealed interface OvereniKlice {
    data object Ok : OvereniKlice

    /** Uložený klíč neodpovídá certifikátu (n, e) nebo jeho podpis certifikát neověří. */
    data object Nesouhlasi : OvereniKlice

    data class Chyba(val druh: DruhChybyPodpisu, val kod: Long?) : OvereniKlice
}

/** Výsledek [KlicoveUloziste.existuje]. */
sealed interface StavAliasu {
    data object Ano : StavAliasu
    data object Ne : StavAliasu
    data class Nedostupny(val kod: Long?) : StavAliasu
}

/**
 * Úložiště privátních klíčů pokladních certifikátů (docs/31 kap. 4, E9): Android AndroidKeyStore,
 * iOS Keychain (`kSecClassKey` + metadata, C2 A), JVM procesní mapa (testy).
 *
 * Invarianty (kap. 4.1.1):
 * - klíč pod aliasem se **nikdy nenahradí jiným párem**; pár se ověří v paměti (n, e + zkušební podpis) před zápisem;
 * - řízená výměna jen pro týž pár, když uložený klíč nepodepisuje;
 * - [uloz], [smaz], [aktualizujInstalaci] a [smazAliasSpiku] běží pod jedním procesním zámkem;
 * - aliasy se kontrolují [AliasKlice.platny] – jiný tvar nic nezmění.
 *
 * Všechny metody jsou BLOKUJÍCÍ (AndroidKeyStore = IPC, Keychain) – volat mimo hlavní vlákno.
 */
@Suppress("TooManyFunctions") // veřejné API úložiště (docs/31 kap. 4.1) + kroky algoritmu kap. 4.1.1 pohromadě
class KlicoveUloziste internal constructor(private val platforma: PlatformaKlicu) {

    constructor() : this(vychoziPlatformaKlicu())

    /** Uloží klíč z [p12] pod [OverenyCertifikat.alias] (kap. 4.1.1). Klíč v [p12] zůstává (zavře volající). */
    fun uloz(overeny: OverenyCertifikat, p12: NactenyP12, instalace: String): UlozeniKlice = ZAMEK_KLICU.s {
        try {
            ulozPodZamkem(overeny, p12, instalace)
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // pojistka: platforma hlásí chyby výsledkem; cokoli jiného = Chyba bez obsahu (kap. 4.5)
            UlozeniKlice.Chyba(PuvodChyby.z(e))
        }
    }

    private fun ulozPodZamkem(overeny: OverenyCertifikat, p12: NactenyP12, instalace: String): UlozeniKlice {
        val vstup = when (val v = overVstupAPar(overeny, p12)) {
            is Vstup.Vada -> return v.vysledek
            is Vstup.Ok -> v
        }
        val klic = vstup.klic
        val pkcs1 = vstup.pkcs1
        val leaf = overeny.leaf
        val leafDer = leaf.der
        val p = overeny.prostredi
        val alias = overeny.alias
        return when (val c = platforma.cti(p, alias, pkcs1)) {
            // 2: pod aliasem nic → zapsat
            CteniKlice.Zadny -> zapsano(alias, platforma.zapis(p, alias, klic, pkcs1, leafDer, instalace), "zapis")

            is CteniKlice.Chyba -> nedostupneNeboChyba(c)

            // 3: pod aliasem klíč
            is CteniKlice.Klic -> when {
                !c.verejny.shoda(leaf) -> UlozeniKlice.JinyKlicPodAliasem
                else -> ulozenyTyzPar(p, alias, klic, pkcs1, leafDer, instalace)
            }
        }
    }

    private sealed interface Vstup {
        class Ok(val klic: KlicVPameti, val pkcs1: ByteArray) : Vstup
        class Vada(val vysledek: UlozeniKlice) : Vstup
    }

    /**
     * Kroky 0 a 1 (kap. 4.1.1): jen certifikát, který prošel N-4, s klíčem téhož `.p12`; pár v paměti – typ,
     * (n, e) a zkušební podpis klíčem z `.p12` ověřený veřejným klíčem z DER (bz d1). Nic nezapisuje.
     * Invariant: zkušební podpis je nepodmíněný – u klíče bez veřejného exponentu (e z leaf, [KlicVPameti.verejnyRsa])
     * shoda (n, e) prověří jen modul a pár dokazuje teprve podpis.
     */
    @Suppress("ReturnCount") // každá vada vstupu má vlastní výsledek (kap. 4.1.1 kroky 0–1)
    private fun overVstupAPar(overeny: OverenyCertifikat, p12: NactenyP12): Vstup {
        val leaf = overeny.leaf
        val leafDer = leaf.der
        if (!p12.certifikatSurovy.contentEquals(leafDer)) return Vstup.Vada(UlozeniKlice.Chyba("nesoulad"))
        if (!AliasKlice.platny(overeny.prostredi, overeny.alias)) return Vstup.Vada(UlozeniKlice.Chyba("alias"))
        val klic = p12.klic
            ?: return Vstup.Vada(UlozeniKlice.Chyba(if (p12.jeTestovaci) "testovaci" else "zavreno"))
        // typKlice-*: místo, kde typ neprošel (diagnostika); certifikát bez RSA / klíč bez (n, e)
        val pkcs1 = leaf.rsaPkcs1 ?: return Vstup.Vada(UlozeniKlice.Chyba("typKlice-pkcs1"))
        val verejny = klic.verejnyRsa(leaf) ?: return Vstup.Vada(UlozeniKlice.Chyba("typKlice-verejny"))
        val par = verejny.shoda(leaf) &&
            try {
                zkusebniPodpis(leafDer) { klic.podepis(it) }
            } catch (@Suppress("SwallowedException") _: EetPodpisException) {
                // klíč z .p12 nepodepíše = netvoří použitelný pár (bz d1)
                false
            }
        return if (par) Vstup.Ok(klic, pkcs1) else Vstup.Vada(UlozeniKlice.ParNesouhlasi)
    }

    /** Krok 3 se shodným (n, e): zkušební podpis uloženým klíčem, jinak řízená výměna téhož páru. */
    @Suppress("LongParameterList") // jeden krok algoritmu kap. 4.1.1 nad stejnými vstupy
    private fun ulozenyTyzPar(
        p: EetEnvironment,
        alias: String,
        klic: KlicVPameti,
        pkcs1: ByteArray,
        leafDer: ByteArray,
        instalace: String,
    ): UlozeniKlice {
        val podepisuje = try {
            zkusebniPodpis(leafDer) { platforma.podepis(p, alias, pkcs1, it) }
        } catch (e: EetPodpisException) {
            if (e.druh == DruhChybyPodpisu.KLIC_DOCASNE_NEDOSTUPNY) return UlozeniKlice.Nedostupne(e.platformniKod)
            false
        }
        return if (podepisuje) {
            when (val z = platforma.dopln(p, alias, pkcs1, leafDer, instalace)) {
                ZapisKlice.Ok -> UlozeniKlice.Ulozeno(novy = false)
                is ZapisKlice.Nedostupne -> UlozeniKlice.Nedostupne(z.kod)
                is ZapisKlice.Chyba -> UlozeniKlice.Chyba(z.puvod)
            }
        } else {
            // řízená výměna téhož páru (ověřen v kroku 1; op D3, op d2, bz d2)
            zapsano(alias, platforma.vymen(p, alias, klic, pkcs1, leafDer, instalace), "vymena", vymenen = true)
        }
    }

    private fun zapsano(alias: String, z: ZapisKlice, chyba: String, vymenen: Boolean = false): UlozeniKlice =
        when (z) {
            ZapisKlice.Ok -> {
                zapsane += alias
                UlozeniKlice.Ulozeno(novy = true, vymenen = vymenen)
            }

            is ZapisKlice.Nedostupne -> UlozeniKlice.Nedostupne(z.kod)

            // výměna: konkrétní příčinu nese log platformy, ven jen „vymena“ (→ UlozeniSelhalo, zkusit znovu)
            is ZapisKlice.Chyba -> UlozeniKlice.Chyba(if (vymenen) chyba else z.puvod)
        }

    private fun nedostupneNeboChyba(c: CteniKlice.Chyba): UlozeniKlice =
        if (c.druh == DruhChybyPodpisu.KLIC_DOCASNE_NEDOSTUPNY) {
            UlozeniKlice.Nedostupne(c.kod)
        } else {
            UlozeniKlice.Chyba(c.puvod)
        }

    /**
     * Ověří uložený klíč proti [certifikatDer]: shoda (n, e) a zkušební podpis ověřený veřejným klíčem z DER.
     * Klíč chybí → `Chyba(KLIC_CHYBI)`; nic nemaže.
     */
    fun overUlozeny(prostredi: EetEnvironment, alias: String, certifikatDer: ByteArray): OvereniKlice = try {
        overUlozenyBezPojistky(prostredi, alias, certifikatDer)
    } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") _: Exception) {
        // pojistka (kap. 4.5): cokoli jiného než EetPodpisException = PODPIS bez obsahu
        OvereniKlice.Chyba(DruhChybyPodpisu.PODPIS, null)
    }

    @Suppress("ReturnCount") // neplatný alias / DER před čtením úložiště, každé s vlastním výsledkem
    private fun overUlozenyBezPojistky(p: EetEnvironment, alias: String, der: ByteArray): OvereniKlice {
        if (!AliasKlice.platny(p, alias)) return OvereniKlice.Chyba(DruhChybyPodpisu.KLIC_CHYBI, null)
        val leaf = rozparsuj(der) ?: return OvereniKlice.Chyba(DruhChybyPodpisu.PODPIS, null)
        val pkcs1 = leaf.rsaPkcs1 ?: return OvereniKlice.Chyba(DruhChybyPodpisu.PODPIS, null)
        return when (val c = platforma.cti(p, alias, pkcs1)) {
            CteniKlice.Zadny -> OvereniKlice.Chyba(DruhChybyPodpisu.KLIC_CHYBI, null)

            is CteniKlice.Chyba -> OvereniKlice.Chyba(c.druh, c.kod)

            is CteniKlice.Klic -> if (!c.verejny.shoda(leaf)) {
                OvereniKlice.Nesouhlasi
            } else {
                try {
                    if (zkusebniPodpis(der) { platforma.podepis(p, alias, pkcs1, it) }) {
                        OvereniKlice.Ok
                    } else {
                        OvereniKlice.Nesouhlasi
                    }
                } catch (e: EetPodpisException) {
                    OvereniKlice.Chyba(e.druh, e.platformniKod)
                }
            }
        }
    }

    /** Smaže klíč (a na iOS metadata) pod aliasem; idempotentní (nic pod aliasem = true). */
    fun smaz(prostredi: EetEnvironment, alias: String): Boolean = ZAMEK_KLICU.s {
        if (!AliasKlice.platny(prostredi, alias)) return@s false
        bezpecne(false) { platforma.smaz(prostredi, alias) }.also { if (it) zapsane -= alias }
    }

    /** `Ano` jen s klíčem (a na iOS i metadaty se shodnou [instalace], je-li zadaná; PR 7). */
    fun existuje(prostredi: EetEnvironment, alias: String, instalace: String?): StavAliasu {
        if (!AliasKlice.platny(prostredi, alias)) return StavAliasu.Ne
        return bezpecne(StavAliasu.Nedostupny(null)) { platforma.existuje(prostredi, alias, instalace) }
    }

    /** iOS: přepíše instalaci v metadatech (PR 7); Android a JVM: true, když klíč existuje. */
    fun aktualizujInstalaci(prostredi: EetEnvironment, alias: String, instalace: String): Boolean = ZAMEK_KLICU.s {
        AliasKlice.platny(prostredi, alias) &&
            bezpecne(false) { platforma.aktualizujInstalaci(prostredi, alias, instalace) }
    }

    /** Aliasy klíčů prostředí [prostredi] v úložišti (jen platný tvar [AliasKlice]). */
    fun seznam(prostredi: EetEnvironment): List<String> =
        bezpecne(emptyList()) { platforma.seznam(prostredi) }.filter { AliasKlice.platny(prostredi, it) }

    /** Uložený certifikát (DER) k aliasu; null, když chybí. */
    fun ulozenyCertifikat(prostredi: EetEnvironment, alias: String): ByteArray? {
        if (!AliasKlice.platny(prostredi, alias)) return null
        return bezpecne(null) { platforma.ulozenyCertifikat(prostredi, alias) }
    }

    /** Aliasy zapsané v tomto běhu procesu (úklid ve fázi 4 je nesmí mazat). */
    fun zapsaneVTomtoBehu(): Set<String> = ZAMEK_KLICU.s { zapsane.toSet() }

    /** Smaže klíč spiku (Android `eet-pokladni-certifikat`); iOS a JVM nic nemají → true. */
    fun smazAliasSpiku(): Boolean = ZAMEK_KLICU.s { bezpecne(false) { platforma.smazAliasSpiku() } }

    /**
     * Podepisovač klíčem pod [alias] ([F7] `UlozisteKlicu.podepisovac`, docs/28 kap. 2.2). Bez I/O při vytvoření,
     * nic nekešuje; v každém [EetSigner.sign] ověří, že veřejný klíč pod aliasem odpovídá [certifikatDer] (n, e),
     * jinak `KLIC_CHYBI`. Chyby až v `sign()`, jen [EetPodpisException].
     */
    fun podepisovac(prostredi: EetEnvironment, alias: String, certifikatDer: ByteArray): EetSigner =
        UlozenyPodepisovac(platforma, prostredi, alias, certifikatDer.copyOf())

    private inline fun <T> bezpecne(vychozi: T, blok: () -> T): T = try {
        blok()
    } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") _: Exception) {
        // pojistka: chyba platformy mimo výsledek = výchozí hodnota (bez obsahu výjimky, kap. 4.5)
        vychozi
    }

    internal companion object {
        /** Zapsané aliasy v procesu (pod [ZAMEK_KLICU]). */
        private val zapsane = LinkedHashSet<String>()

        private val ZKUSEBNI_DATA = "cz.ok3nko.pokladna.eet:zkusebni-podpis".encodeToByteArray()

        /** Podpis [podepis] nad zkušebními daty ověřený veřejným klíčem z [certifikatDer]. */
        fun zkusebniPodpis(certifikatDer: ByteArray, podepis: (ByteArray) -> ByteArray): Boolean =
            OvereniPodpisuRsa.over(certifikatDer, ZKUSEBNI_DATA, podepis(ZKUSEBNI_DATA))

        fun rozparsuj(der: ByteArray): X509Udaje? = (DerCteni.certifikat(der, MAX_DER_CA_B) as? VysledekDer.Ok)?.udaje
    }
}

/** [EetSigner] nad uloženým klíčem (docs/31 kap. 4.1.1 „`sign()` při každém volání“). */
private class UlozenyPodepisovac(
    private val platforma: PlatformaKlicu,
    private val prostredi: EetEnvironment,
    private val alias: String,
    private val der: ByteArray,
) : EetSigner {

    // čisté parsování (bez I/O); chyba se ohlásí až v sign()
    private val leaf: X509Udaje? = KlicoveUloziste.rozparsuj(der)

    override val certificateDer: ByteArray get() = der.copyOf()

    override fun sign(data: ByteArray): ByteArray = try {
        podepis(data)
    } catch (e: EetPodpisException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        // jiná výjimka než EetPodpisException → PODPIS (docs/20 kap. 3.3)
        throw EetPodpisException(DruhChybyPodpisu.PODPIS, null, PuvodChyby.z(e))
    }

    @Suppress("ThrowsCount") // každá kontrola před podpisem s vlastním druhem chyby (docs/20 kap. 3.3)
    private fun podepis(data: ByteArray): ByteArray {
        if (!AliasKlice.platny(prostredi, alias)) throw EetPodpisException(DruhChybyPodpisu.KLIC_CHYBI, null, "alias")
        val l = leaf ?: throw EetPodpisException(DruhChybyPodpisu.PODPIS, null, "certifikatDer")
        val pkcs1 = l.rsaPkcs1 ?: throw EetPodpisException(DruhChybyPodpisu.PODPIS, null, "typKlice")
        when (val c = platforma.cti(prostredi, alias, pkcs1)) {
            CteniKlice.Zadny -> throw EetPodpisException(DruhChybyPodpisu.KLIC_CHYBI, null, "zadnyKlic")

            is CteniKlice.Chyba -> throw EetPodpisException(c.druh, c.kod, c.puvod)

            is CteniKlice.Klic -> if (!c.verejny.shoda(l)) {
                throw EetPodpisException(DruhChybyPodpisu.KLIC_CHYBI, null, "neshodaKlice")
            }
        }
        return platforma.podepis(prostredi, alias, pkcs1, data)
    }

    override fun toString(): String = "UlozenyPodepisovac($prostredi)"
}

/** Stav klíče pod aliasem z pohledu platformy. */
internal sealed interface CteniKlice {
    data object Zadny : CteniKlice

    /** Klíč (právě jeden) s veřejnou částí [verejny]. */
    class Klic(val verejny: RsaVerejny) : CteniKlice

    /** Chyba čtení; [druh] jako u podpisu (`KLIC_DOCASNE_NEDOSTUPNY`, `PODPIS`; iOS víc položek = `PODPIS`). */
    class Chyba(val druh: DruhChybyPodpisu, val kod: Long?, val puvod: String) : CteniKlice
}

/** Výsledek zápisu na platformě. */
internal sealed interface ZapisKlice {
    data object Ok : ZapisKlice
    data class Nedostupne(val kod: Long?) : ZapisKlice
    data class Chyba(val puvod: String) : ZapisKlice
}

/**
 * Platformní část úložiště (Android AKS, iOS Keychain, JVM mapa). Algoritmus kap. 4.1.1 je společný
 * v [KlicoveUloziste]; platforma jen čte, zapisuje, podepisuje a maže. [verejnyPkcs1] = `RSAPublicKey`
 * očekávaného páru (iOS z něj odvodí `ApplicationLabel`, ostatní ho nepotřebují).
 */
@Suppress("TooManyFunctions") // rozhraní platformy = metody veřejného API úložiště
internal interface PlatformaKlicu {
    fun cti(prostredi: EetEnvironment, alias: String, verejnyPkcs1: ByteArray): CteniKlice

    @Suppress("LongParameterList")
    fun zapis(
        prostredi: EetEnvironment,
        alias: String,
        klic: KlicVPameti,
        verejnyPkcs1: ByteArray,
        certifikatDer: ByteArray,
        instalace: String,
    ): ZapisKlice

    /** Řízená výměna téhož páru: Android atomicky `setEntry`, iOS smazání klíče + zápis. */
    @Suppress("LongParameterList")
    fun vymen(
        prostredi: EetEnvironment,
        alias: String,
        klic: KlicVPameti,
        verejnyPkcs1: ByteArray,
        certifikatDer: ByteArray,
        instalace: String,
    ): ZapisKlice

    /** Klíč existuje a podepisuje: iOS kontrola a oprava atributů + metadata; jinde nic. */
    fun dopln(
        prostredi: EetEnvironment,
        alias: String,
        verejnyPkcs1: ByteArray,
        certifikatDer: ByteArray,
        instalace: String,
    ): ZapisKlice

    /** Podpis uloženým klíčem (bez kontroly (n, e) – tu dělá volající). Hází jen [EetPodpisException]. */
    fun podepis(prostredi: EetEnvironment, alias: String, verejnyPkcs1: ByteArray, data: ByteArray): ByteArray

    fun smaz(prostredi: EetEnvironment, alias: String): Boolean
    fun existuje(prostredi: EetEnvironment, alias: String, instalace: String?): StavAliasu
    fun aktualizujInstalaci(prostredi: EetEnvironment, alias: String, instalace: String): Boolean
    fun seznam(prostredi: EetEnvironment): List<String>
    fun ulozenyCertifikat(prostredi: EetEnvironment, alias: String): ByteArray?
    fun smazAliasSpiku(): Boolean
}

internal expect fun vychoziPlatformaKlicu(): PlatformaKlicu
