package cz.ok3nko.eet.certifikat

/** Sestavení DER v testech (docs/31 kap. 8.1): TLV, primitivní hodnoty, certifikát s vyměnitelnými částmi. */
internal object Der {
    const val OID_SHA256_RSA = "1.2.840.113549.1.1.11"
    const val OID_RSA = "1.2.840.113549.1.1.1"
    const val OID_CN = "2.5.4.3"
    const val OID_C = "2.5.4.6"
    const val OID_O = "2.5.4.10"
    const val OID_DESCRIPTION = "2.5.4.13"
    const val OID_SKI = "2.5.29.14"
    const val OID_KU = "2.5.29.15"
    const val OID_BC = "2.5.29.19"
    const val OID_POLITIKY = "2.5.29.32"
    const val OID_AKI = "2.5.29.35"

    fun spoj(vararg casti: ByteArray): ByteArray = casti.fold(ByteArray(0)) { a, c -> a + c }

    fun delka(n: Int): ByteArray = when {
        n < 0x80 -> byteArrayOf(n.toByte())
        n < 0x100 -> byteArrayOf(0x81.toByte(), n.toByte())
        else -> byteArrayOf(0x82.toByte(), (n shr 8).toByte(), n.toByte())
    }

    fun tlv(tag: Int, vararg obsah: ByteArray): ByteArray {
        val o = spoj(*obsah)
        return byteArrayOf(tag.toByte()) + delka(o.size) + o
    }

    fun seq(vararg c: ByteArray) = tlv(0x30, *c)
    fun set(vararg c: ByteArray) = tlv(0x31, *c)
    fun bajty(vararg v: Int): ByteArray = ByteArray(v.size) { v[it].toByte() }
    fun hex(s: String): ByteArray = s.replace(" ", "").chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    fun int(vararg v: Int) = tlv(0x02, bajty(*v))
    fun nul() = bajty(0x05, 0x00)
    fun octet(vararg c: ByteArray) = tlv(0x04, *c)
    fun bool() = bajty(0x01, 0x01, 0xFF)
    fun utf8(s: String) = tlv(0x0C, s.encodeToByteArray())
    fun printable(s: String) = tlv(0x13, s.encodeToByteArray())
    fun ia5(s: String) = tlv(0x16, s.encodeToByteArray())
    fun utc(s: String) = tlv(0x17, s.encodeToByteArray())
    fun gen(s: String) = tlv(0x18, s.encodeToByteArray())
    fun bitString(nevyuzite: Int, vararg data: ByteArray) = tlv(0x03, bajty(nevyuzite), *data)

    fun oid(s: String): ByteArray {
        val arcy = s.split('.').map { it.toLong() }
        val obsah = mutableListOf<Byte>()
        fun arc(v: Long) {
            val skupiny = mutableListOf<Int>()
            var x = v
            do {
                skupiny += (x and 0x7F).toInt()
                x = x ushr 7
            } while (x != 0L)
            skupiny.reversed().forEachIndexed { i, g ->
                obsah += (if (i < skupiny.size - 1) g or 0x80 else g).toByte()
            }
        }
        arc(arcy[0] * 40 + arcy[1])
        arcy.drop(2).forEach { arc(it) }
        return tlv(0x06, obsah.toByteArray())
    }

    fun alg(oid: String = OID_SHA256_RSA) = seq(oid(oid), nul())

    fun atv(oid: String, hodnota: ByteArray) = seq(oid(oid), hodnota)
    fun rdn(vararg atv: ByteArray) = set(*atv)
    fun jmeno(vararg rdn: ByteArray) = seq(*rdn)
    fun jmenoCn(cn: String) = jmeno(rdn(atv(OID_CN, utf8(cn))), rdn(atv(OID_C, printable("CZ"))))

    fun ext(oid: String, hodnota: ByteArray, kriticke: Boolean = false) =
        if (kriticke) seq(oid(oid), bool(), octet(hodnota)) else seq(oid(oid), octet(hodnota))

    /** keyUsage digitalSignature + nonRepudiation (`03 02 06 C0`), kritické. */
    val KU_LEAF = ext(OID_KU, bajty(0x03, 0x02, 0x06, 0xC0), kriticke = true)
    val SKI = ext(OID_SKI, octet(ByteArray(20) { 0x11 }))
    val AKI = ext(OID_AKI, seq(tlv(0x80, ByteArray(20) { 0x22 })))

    fun politiky(vararg oid: String) = ext(OID_POLITIKY, seq(*oid.map { seq(oid(it)) }.toTypedArray()))

    /** Modul RSA o [bitu] bitech (nejvyšší bit nastavený), jako INTEGER s úvodní nulou. */
    fun rsaSpki(bitu: Int = 2048, exponent: ByteArray = int(0x01, 0x00, 0x01)): ByteArray {
        val modul = ByteArray(bitu / 8) { if (it == 0) 0xC5.toByte() else (it * 7 + 1).toByte() }
        return seq(alg(OID_RSA), bitString(0, seq(tlv(0x02, bajty(0x00), modul), exponent)))
    }
}

/** Certifikát z částí; každou lze v testu vyměnit (`copy`). */
internal data class CertDer(
    val verze: ByteArray = Der.tlv(0xA0, Der.int(0x02)),
    val serio: ByteArray = Der.int(0x01, 0x23, 0x45),
    val algTbs: ByteArray = Der.alg(),
    val vydavatel: ByteArray = Der.jmenoCn("Test SubCA"),
    val platnost: ByteArray = Der.seq(Der.utc("261101080000Z"), Der.utc("271103080000Z")),
    val subjekt: ByteArray = Der.jmenoCn("CZ1234567890"),
    val spki: ByteArray = Der.rsaSpki(),
    val uniqueId: ByteArray = ByteArray(0),
    val rozsireni: List<ByteArray>? = listOf(Der.KU_LEAF, Der.SKI, Der.AKI),
    val algVnejsi: ByteArray = Der.alg(),
    val podpis: ByteArray = Der.bitString(0, ByteArray(256) { 0x5A }),
    val zaTbs: ByteArray = ByteArray(0),
    val zaKoncem: ByteArray = ByteArray(0),
) {
    fun tbs(): ByteArray = Der.seq(
        verze, serio, algTbs, vydavatel, platnost, subjekt, spki, uniqueId,
        rozsireni?.let { Der.tlv(0xA3, Der.seq(*it.toTypedArray())) } ?: ByteArray(0),
        zaTbs,
    )

    fun der(): ByteArray = Der.seq(tbs(), algVnejsi, podpis) + zaKoncem
}
