package cz.ok3nko.eet.certifikat

import cz.ok3nko.eet.api.EetEnvironment
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertIs

/**
 * Kolekce z veřejného API `certifikat` nejdou změnit přetypováním na `Mutable*` (nález testera PR 4a):
 * `X509Udaje` po N-4 (`OverenyCertifikat`), `ZnameCa.VYCHOZI.ca`, `KontrolaProstrediCertifikatu.OID_PG`.
 */
class NemenneKolekceTest {

    private fun u(der: ByteArray) = assertIs<VysledekDer.Ok>(DerCteni.certifikat(der, MAX_DER_CA_B)).udaje

    @Suppress("UNCHECKED_CAST")
    private fun <T> zmenSeznam(l: List<T>, prvek: T) {
        assertFails("add") { (l as MutableList<T>).add(prvek) }
        assertFails("set") { (l as MutableList<T>)[0] = prvek }
        assertFails("remove iterátorem") {
            val it = l.iterator() as MutableIterator<T>
            it.next()
            it.remove()
        }
    }

    @Test
    fun x509UdajePoN4() {
        val leaf = u(SyntetickeCertifikaty.LEAF_KRITICKE_NEZNAME)
        val retezec = listOf(u(VerejneCa.PG_ROOT), u(VerejneCa.PG_SUB))
        val v = KontrolaProstrediCertifikatu.vyhodnot(leaf, retezec, EetEnvironment.PLAYGROUND)
        assertIs<VerdiktProstredi.Odmitnuto>(v) // kritické neznámé → odmítnuto; kolekce se nesmí dát „opravit“
        zmenSeznam(leaf.kritickaNeznama, "x")
        assertEquals(listOf("1.3.6.1.4.1.99999.1"), leaf.kritickaNeznama)

        val pg = u(SyntetickeCertifikaty.LEAF_PG_OID_10_4)
        val shoda = assertIs<VerdiktProstredi.Shoda>(
            KontrolaProstrediCertifikatu.vyhodnot(pg, listOf(u(VerejneCa.PG_SUB)), EetEnvironment.PLAYGROUND),
        )
        val overeny = shoda.overeny.leaf
        zmenSeznam(overeny.politiky, "1.2.203.19122063.10.1.102.1.1")
        assertEquals(listOf("1.2.203.19122063.10.4.102.1"), overeny.politiky)

        val ku = overeny.keyUsage!!
        assertFails("add") { (ku as MutableSet<KeyUsage>).add(KeyUsage.KEY_CERT_SIGN) }
        assertFails("remove iterátorem") {
            val it = ku.iterator() as MutableIterator<KeyUsage>
            it.next()
            it.remove()
        }
        assertEquals(setOf(KeyUsage.DIGITAL_SIGNATURE, KeyUsage.NON_REPUDIATION), overeny.keyUsage)
    }

    @Test
    fun varovaniShody() {
        // produkční leaf bez OID → Shoda s varováním OID_NEZNAME; varování nejde „odebrat“ přetypováním
        val leaf = u(SyntetickeCertifikaty.LEAF_PROD_BEZ_OID)
        val retezec = listOf(u(VerejneCa.PROD_ROOT), u(VerejneCa.PROD_SUB))
        val shoda = assertIs<VerdiktProstredi.Shoda>(
            KontrolaProstrediCertifikatu.vyhodnot(leaf, retezec, EetEnvironment.PRODUKCE),
        )
        val v = shoda.varovani
        assertFails("clear") { (v as MutableSet<VarovaniCertifikatu>).clear() }
        assertFails("remove iterátorem") {
            val it = v.iterator() as MutableIterator<VarovaniCertifikatu>
            it.next()
            it.remove()
        }
        assertEquals(setOf(VarovaniCertifikatu.OID_NEZNAME), shoda.varovani)
        // i prázdná množina (Shoda bez varování) je nemodifikovatelná
        val bez = assertIs<VerdiktProstredi.Shoda>(
            KontrolaProstrediCertifikatu.vyhodnot(u(SyntetickeCertifikaty.LEAF_PROD), retezec, EetEnvironment.PRODUKCE),
        )
        assertFails("add") { (bez.varovani as MutableSet<VarovaniCertifikatu>).add(VarovaniCertifikatu.BRZY_KONCI) }
        assertEquals(emptySet(), bez.varovani)
    }

    @Test
    fun znameCaAPrefixyOid() {
        val ca = ZnameCa.VYCHOZI.ca
        zmenSeznam(ca, ca[1])
        assertEquals(4, ZnameCa.VYCHOZI.ca.size)
        assertEquals(EetEnvironment.PRODUKCE, ZnameCa.VYCHOZI.ca[0].prostredi)
        zmenSeznam(KontrolaProstrediCertifikatu.OID_PG, KontrolaProstrediCertifikatu.OID_PROD)
        assertEquals(
            listOf("1.2.203.19122063.10.2.102.", "1.2.203.19122063.10.4.102."),
            KontrolaProstrediCertifikatu.OID_PG,
        )
    }
}
