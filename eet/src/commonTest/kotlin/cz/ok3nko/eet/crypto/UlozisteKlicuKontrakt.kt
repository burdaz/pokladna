package cz.ok3nko.eet.crypto

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetEnvironment.PLAYGROUND
import cz.ok3nko.eet.certifikat.OverenyCertifikat
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Kontrakt [KlicoveUloziste] (docs/31 kap. 4.1.1, 8.1) – stejné případy pro JVM (procesní mapa), iOS (Keychain
 * na simulátoru) a Android (AndroidKeyStore na zařízení). Klíče a certifikáty jsou efemérní ([TestovaciKlice],
 * DerStavitel). Každý test po sobě smaže všechny aliasy, které použil.
 */
internal abstract class UlozisteKlicuKontrakt {

    private val pouzite = mutableListOf<Pair<EetEnvironment, String>>()
    private val otevrene = mutableListOf<NactenyP12>()

    protected val uloziste = KlicoveUloziste()

    @AfterTest
    fun uklidKontraktu() {
        pouzite.forEach { (p, a) -> uloziste.smaz(p, a) }
        otevrene.forEach { it.close() }
    }

    /** Pár + syntetický certifikát + `.p12` v paměti + [OverenyCertifikat]; alias se po testu smaže. */
    protected inner class Pripad(val prostredi: EetEnvironment = PLAYGROUND, par: TestovaciPar = TestovaciKlice.rsa()) {
        val par: TestovaciPar = par
        val der: ByteArray = certifikatPro(par.modul, par.exponent)
        val overeny: OverenyCertifikat = overeny(prostredi, der)
        val alias: String = overeny.alias
        val p12: NactenyP12 = p12(par.klic, der)

        init {
            pouzite += prostredi to alias
        }
    }

    protected fun p12(klic: KlicVPameti?, der: ByteArray): NactenyP12 =
        NactenyP12(klic, der, emptyList()).also { otevrene += it }

    protected fun overPodpis(der: ByteArray, signer: EetSigner) {
        val data = "SignedInfo".encodeToByteArray()
        assertTrue(OvereniPodpisuRsa.over(der, data, signer.sign(data)), "podpis uloženým klíčem neověřen")
        assertContentEquals(der, signer.certificateDer)
    }

    @Test
    fun zapisAOpakovani() {
        val c = Pripad()
        assertEquals(UlozeniKlice.Ulozeno(novy = true), uloziste.uloz(c.overeny, c.p12, INSTALACE))
        assertEquals(UlozeniKlice.Ulozeno(novy = false), uloziste.uloz(c.overeny, c.p12, INSTALACE))
        assertEquals(StavAliasu.Ano, uloziste.existuje(PLAYGROUND, c.alias, INSTALACE))
        assertEquals(StavAliasu.Ne, uloziste.existuje(EetEnvironment.PRODUKCE, c.alias, INSTALACE))
        assertEquals(OvereniKlice.Ok, uloziste.overUlozeny(PLAYGROUND, c.alias, c.der))
        assertContentEquals(c.der, uloziste.ulozenyCertifikat(PLAYGROUND, c.alias))
        assertTrue(c.alias in uloziste.seznam(PLAYGROUND))
        assertTrue(c.alias in uloziste.zapsaneVTomtoBehu())
        overPodpis(c.der, uloziste.podepisovac(PLAYGROUND, c.alias, c.der))
    }

    @Test
    fun ciziCertifikatParNesouhlasiNicNezapsano() {
        val a = Pripad()
        val b = Pripad()
        // .p12 s klíčem A a certifikátem B
        val p12 = p12(a.par.klic, b.der)
        assertEquals(UlozeniKlice.ParNesouhlasi, uloziste.uloz(b.overeny, p12, INSTALACE))
        assertEquals(StavAliasu.Ne, uloziste.existuje(PLAYGROUND, b.alias, null))
        assertFalse(b.alias in uloziste.zapsaneVTomtoBehu())
    }

    @Test
    fun spravneNeChybneDParNesouhlasi() {
        val c = Pripad()
        val p12 = p12(TestovaciKlice.poskozeny(c.par), c.der)
        assertEquals(UlozeniKlice.ParNesouhlasi, uloziste.uloz(c.overeny, p12, INSTALACE))
        assertEquals(StavAliasu.Ne, uloziste.existuje(PLAYGROUND, c.alias, null))
    }

    @Test
    fun jinyTypKlice() {
        val c = Pripad()
        val p12 = p12(TestovaciKlice.ec(), c.der)
        assertEquals(UlozeniKlice.Chyba("typKlice-verejny"), uloziste.uloz(c.overeny, p12, INSTALACE))
        assertEquals(StavAliasu.Ne, uloziste.existuje(PLAYGROUND, c.alias, null))
    }

    /**
     * Klíč jen `RSAPrivateKey` bez veřejného exponentu (Android 12: Conscrypt `OpenSSLRSAPrivateKey` z PKCS12):
     * e z certifikátu, pár potvrdí zkušební podpis; uloží se a podepíše. iOS takový klíč nemá (null = nic).
     */
    @Test
    fun klicBezVerejnehoExponentuSeUlozi() {
        val c = Pripad()
        val klic = TestovaciKlice.bezVerejnehoExponentu(c.par) ?: return
        assertEquals(UlozeniKlice.Ulozeno(novy = true), uloziste.uloz(c.overeny, p12(klic, c.der), INSTALACE))
        assertEquals(OvereniKlice.Ok, uloziste.overUlozeny(PLAYGROUND, c.alias, c.der))
        overPodpis(c.der, uloziste.podepisovac(PLAYGROUND, c.alias, c.der))
    }

    /** Klíč bez exponentu: cizí modul, i stejný modul s jiným e v certifikátu → ParNesouhlasi, nic nezapsáno. */
    @Test
    fun klicBezVerejnehoExponentuCiziParNesouhlasi() {
        val a = Pripad()
        val b = Pripad()
        val klic = TestovaciKlice.bezVerejnehoExponentu(a.par) ?: return
        assertEquals(UlozeniKlice.ParNesouhlasi, uloziste.uloz(b.overeny, p12(klic, b.der), INSTALACE))
        // stejný modul, jiný e (3): shoda (n, e) projde jen díky e z certifikátu → rozhodne zkušební podpis
        val jinyE = Pripad(par = TestovaciPar(a.par.klic, a.par.modul, byteArrayOf(3)))
        assertEquals(UlozeniKlice.ParNesouhlasi, uloziste.uloz(jinyE.overeny, p12(klic, jinyE.der), INSTALACE))
        assertEquals(StavAliasu.Ne, uloziste.existuje(PLAYGROUND, b.alias, null))
        assertEquals(StavAliasu.Ne, uloziste.existuje(PLAYGROUND, jinyE.alias, null))
    }

    @Test
    fun jinyParPodAliasemSeNenahradi() {
        val a = Pripad()
        val b = Pripad()
        // pod aliasem A leží klíč B (zapsaný mimo uloz, bez kontrol)
        assertEquals(ZapisKlice.Ok, vlozPrimo(a.alias, b.par.klic, b.der))
        assertEquals(UlozeniKlice.JinyKlicPodAliasem, uloziste.uloz(a.overeny, a.p12, INSTALACE))
        assertEquals(OvereniKlice.Nesouhlasi, uloziste.overUlozeny(PLAYGROUND, a.alias, a.der))
        // klíč B pod aliasem zůstal
        assertEquals(OvereniKlice.Ok, uloziste.overUlozeny(PLAYGROUND, a.alias, b.der))
    }

    @Test
    fun rizenaVymenaTehozParu() {
        val c = Pripad()
        // pod aliasem klíč téhož (n, e), který platně nepodepíše
        assertEquals(ZapisKlice.Ok, vlozNepodepisujici(c))
        assertTrue(uloziste.overUlozeny(PLAYGROUND, c.alias, c.der) != OvereniKlice.Ok)
        assertEquals(UlozeniKlice.Ulozeno(novy = true, vymenen = true), uloziste.uloz(c.overeny, c.p12, INSTALACE))
        assertEquals(OvereniKlice.Ok, uloziste.overUlozeny(PLAYGROUND, c.alias, c.der))
        overPodpis(c.der, uloziste.podepisovac(PLAYGROUND, c.alias, c.der))
    }

    @Test
    fun novaInstanceKlicNajde() {
        val c = Pripad()
        assertEquals(UlozeniKlice.Ulozeno(novy = true), uloziste.uloz(c.overeny, c.p12, INSTALACE))
        c.p12.close()
        val nova = KlicoveUloziste()
        assertEquals(StavAliasu.Ano, nova.existuje(PLAYGROUND, c.alias, null))
        assertEquals(OvereniKlice.Ok, nova.overUlozeny(PLAYGROUND, c.alias, c.der))
        overPodpis(c.der, nova.podepisovac(PLAYGROUND, c.alias, c.der))
    }

    @Test
    fun podpisPoZmeneDerKlicChybi() {
        val a = Pripad()
        val b = Pripad()
        assertEquals(UlozeniKlice.Ulozeno(novy = true), uloziste.uloz(a.overeny, a.p12, INSTALACE))
        // podepisovač je bez I/O: vytvoří se i pro chybějící / nesouhlasný klíč, chyba až v sign()
        val jinyDer = uloziste.podepisovac(PLAYGROUND, a.alias, b.der)
        val e = assertFailsWith<EetPodpisException> { jinyDer.sign(byteArrayOf(1)) }
        assertEquals(DruhChybyPodpisu.KLIC_CHYBI, e.druh)
        val bezKlice = uloziste.podepisovac(PLAYGROUND, b.alias, b.der)
        assertEquals(
            DruhChybyPodpisu.KLIC_CHYBI,
            assertFailsWith<EetPodpisException> {
                bezKlice.sign(byteArrayOf(1))
            }.druh,
        )
        val vadnyDer = uloziste.podepisovac(PLAYGROUND, a.alias, byteArrayOf(0x30, 0x00))
        assertEquals(
            DruhChybyPodpisu.PODPIS,
            assertFailsWith<EetPodpisException> {
                vadnyDer.sign(byteArrayOf(1))
            }.druh,
        )
        // klíč A dál podepisuje se svým DER
        overPodpis(a.der, uloziste.podepisovac(PLAYGROUND, a.alias, a.der))
    }

    @Test
    fun smazJeIdempotentni() {
        val c = Pripad()
        assertEquals(UlozeniKlice.Ulozeno(novy = true), uloziste.uloz(c.overeny, c.p12, INSTALACE))
        assertTrue(uloziste.smaz(PLAYGROUND, c.alias))
        assertTrue(uloziste.smaz(PLAYGROUND, c.alias))
        assertEquals(StavAliasu.Ne, uloziste.existuje(PLAYGROUND, c.alias, null))
        assertEquals(
            OvereniKlice.Chyba(DruhChybyPodpisu.KLIC_CHYBI, null),
            uloziste.overUlozeny(PLAYGROUND, c.alias, c.der),
        )
        assertNull(uloziste.ulozenyCertifikat(PLAYGROUND, c.alias))
        assertFalse(c.alias in uloziste.zapsaneVTomtoBehu())
        assertFalse(c.alias in uloziste.seznam(PLAYGROUND))
        // po smazání znovu zapsat jde
        assertEquals(UlozeniKlice.Ulozeno(novy = true), uloziste.uloz(c.overeny, c.p12, INSTALACE))
    }

    @Test
    fun testovaciZavrenyANesouladni() {
        val c = Pripad()

        @OptIn(TestovaciApiEet::class)
        val testovaci = NactenyP12.testovaci(c.der, emptyList())
        assertEquals(UlozeniKlice.Chyba("testovaci"), uloziste.uloz(c.overeny, testovaci, INSTALACE))
        val z = Pripad()
        z.p12.close()
        z.p12.close() // idempotentní
        assertEquals(UlozeniKlice.Chyba("zavreno"), uloziste.uloz(z.overeny, z.p12, INSTALACE))
        val jiny = Pripad()
        assertEquals(UlozeniKlice.Chyba("nesoulad"), uloziste.uloz(jiny.overeny, c.p12, INSTALACE))
        assertEquals(StavAliasu.Ne, uloziste.existuje(PLAYGROUND, c.alias, null))
    }

    @Test
    fun neplatnyAliasNicNezmeni() {
        assertFalse(uloziste.smaz(PLAYGROUND, "eet-pokladni-certifikat"))
        assertFalse(uloziste.smaz(PLAYGROUND, "eet-prod-0123456789abcdef"))
        assertEquals(StavAliasu.Ne, uloziste.existuje(PLAYGROUND, "cizi", null))
        assertNull(uloziste.ulozenyCertifikat(PLAYGROUND, "cizi"))
        val c = Pripad()
        val e =
            assertFailsWith<EetPodpisException> { uloziste.podepisovac(PLAYGROUND, "cizi", c.der).sign(byteArrayOf(1)) }
        assertEquals(DruhChybyPodpisu.KLIC_CHYBI, e.druh)
    }

    @Test
    fun vypisyBezObsahu() {
        val c = Pripad()
        assertEquals("NactenyP12(***)", c.p12.toString())
        assertFalse(c.overeny.toString().contains("CZ9900000001"))
        assertFalse(uloziste.podepisovac(PLAYGROUND, c.alias, c.der).toString().contains(c.alias))
    }

    /**
     * Pod alias případu [c] uloží klíč téhož páru (n, e), který náš podpis neudělá (řízená výměna). Výchozí:
     * poškozené `d`/CRT ([TestovaciKlice.poskozeny]); Android ho přepíše – KeyMint takový klíč neimportuje.
     */
    protected open fun vlozNepodepisujici(c: Pripad): ZapisKlice =
        vlozPrimo(c.alias, TestovaciKlice.poskozeny(c.par), c.der)

    /** Zápis bez kontrol algoritmu (cizí nebo poškozený klíč pod alias) – přímo platformou. */
    protected fun vlozPrimo(
        alias: String,
        klic: KlicVPameti,
        der: ByteArray,
        p: EetEnvironment = PLAYGROUND,
    ): ZapisKlice {
        val pkcs1 = assertIs<RsaPkcs1>(RsaPkcs1.z(der)).bajty
        return vychoziPlatformaKlicu().vymen(p, alias, klic, pkcs1, der, INSTALACE)
    }

    protected companion object {
        const val INSTALACE = "instalace-test"
    }
}

/** `RSAPublicKey` certifikátu (pomocník testů). */
internal class RsaPkcs1(val bajty: ByteArray) {
    companion object {
        fun z(der: ByteArray): RsaPkcs1? = KlicoveUloziste.rozparsuj(der)?.rsaPkcs1?.let { RsaPkcs1(it) }
    }
}
