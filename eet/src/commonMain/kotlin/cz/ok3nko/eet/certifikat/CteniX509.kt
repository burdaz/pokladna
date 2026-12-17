package cz.ok3nko.eet.certifikat

import cz.ok3nko.eet.crypto.Sha256

/**
 * Struktura X.509 v3 (RFC 5280 kap. 4.1, docs/31 kap. 2.2):
 * `Certificate ::= SEQUENCE { tbsCertificate, signatureAlgorithm, signatureValue }`, bez dat za koncem.
 */
internal class CteniX509(private val b: ByteArray) {

    fun precti(): X509Udaje {
        val vrchol = DerCtecka(b, 0, b.size, 0)
        val certTlv = vrchol.dalsi(DerTag.SEQUENCE)
        vrchol.konec()
        val cert = vrchol.uvnitr(certTlv)
        val tbsTlv = cert.dalsi(DerTag.SEQUENCE)
        val tbs = cert.uvnitr(tbsTlv)
        verze(tbs)
        val serio = DerHodnoty.integer(b, tbs.dalsi(DerTag.INTEGER))
        if (serio.delka > MAX_SERIOVE_B) chybaDer(ChybaDer.NENI_DER, serio.zacatek)
        val algTbs = tbs.dalsi(DerTag.SEQUENCE)
        DerHodnoty.algoritmus(b, tbs, algTbs)
        val vydavatel = CteniJmena.precti(b, tbs)
        val platnost = platnost(tbs)
        val subjekt = CteniJmena.precti(b, tbs)
        val spkiTlv = tbs.dalsi(DerTag.SEQUENCE)
        val (algKlice, rsa) = verejnyKlic(tbs.uvnitr(spkiTlv))
        val rozsireni = zbytekTbs(tbs)

        val algVnejsi = cert.dalsi(DerTag.SEQUENCE)
        val algPodpisu = DerHodnoty.algoritmus(b, cert, algVnejsi)
        if (!b.tlvBajty(algTbs).contentEquals(b.tlvBajty(algVnejsi))) {
            chybaDer(ChybaDer.ALGORITMUS_NESHODA, algVnejsi.zacatek)
        }
        val podpisTlv = cert.dalsi(DerTag.BIT_STRING)
        val podpisOd = DerHodnoty.bitString0(b, podpisTlv)
        cert.konec()

        return X509Udaje(
            PoleX509(
                der = b,
                otisk = Sha256.digest(b).naHex(),
                serioveCislo = b.copyOfRange(serio.od, serio.konec).naHex(),
                vydavatel = vydavatel,
                subjekt = subjekt,
                platnyOd = platnost.first,
                platnyDo = platnost.second,
                algoritmusKlice = algKlice,
                spki = b.tlvBajty(spkiTlv),
                rsa = rsa,
                rozsireni = rozsireni,
                podpis = PodpisX509(
                    tbs = b.tlvBajty(tbsTlv),
                    algoritmus = algPodpisu,
                    parametry = parametryAlgoritmu(algVnejsi),
                    hodnota = b.copyOfRange(podpisOd, podpisTlv.konec),
                ),
            ),
        )
    }

    /** Tag parametrů AlgorithmIdentifier (už zkontrolovaného [DerHodnoty.algoritmus]), −1 = parametry chybí. */
    private fun parametryAlgoritmu(t: Tlv): Int {
        val a = DerCtecka(b, t.od, t.konec, 0)
        a.dalsi(DerTag.OID)
        return a.dalsiTag()
    }

    /** `[0] EXPLICIT INTEGER` = 2 (v3); chybí nebo jiná → [ChybaDer.VERZE]. */
    private fun verze(tbs: DerCtecka) {
        if (tbs.dalsiTag() != DerTag.KONTEXT_0) chybaDer(ChybaDer.VERZE, tbs.pos)
        val v = tbs.uvnitr(tbs.dalsi(DerTag.KONTEXT_0))
        val cislo = DerHodnoty.integer(b, v.dalsi(DerTag.INTEGER))
        v.konec()
        if (cislo.delka != 1 || b[cislo.od].toInt() != VERZE_3) chybaDer(ChybaDer.VERZE, cislo.zacatek)
    }

    /** `Validity ::= SEQUENCE { notBefore Time, notAfter Time }`, notAfter > notBefore. */
    private fun platnost(tbs: DerCtecka): Pair<Long, Long> {
        val t = tbs.dalsi(DerTag.SEQUENCE)
        val v = tbs.uvnitr(t)
        val od = CasDer.cas(b, v.dalsi())
        val doTlv = v.dalsi()
        val doCas = CasDer.cas(b, doTlv)
        v.konec()
        if (doCas <= od) chybaDer(ChybaDer.CAS, doTlv.zacatek)
        return od to doCas
    }

    /** SubjectPublicKeyInfo; u rsaEncryption se čte `RSAPublicKey { modulus, publicExponent }` (kladné). */
    private fun verejnyKlic(s: DerCtecka): Pair<String, RsaKlic?> {
        val alg = DerHodnoty.algoritmus(b, s, s.dalsi(DerTag.SEQUENCE))
        val bs = s.dalsi(DerTag.BIT_STRING)
        s.konec()
        val od = DerHodnoty.bitString0(b, bs)
        if (alg != X509Udaje.OID_RSA) return alg to null
        val k = DerCtecka(b, od, bs.konec, s.hloubka + 1)
        val klicTlv = k.dalsi(DerTag.SEQUENCE)
        k.konec()
        val r = k.uvnitr(klicTlv)
        val modul = DerHodnoty.kladnyInteger(b, r.dalsi(DerTag.INTEGER))
        val exponent = DerHodnoty.kladnyInteger(b, r.dalsi(DerTag.INTEGER))
        r.konec()
        return alg to RsaKlic(modul, exponent, b.copyOfRange(od, bs.konec))
    }

    /** issuerUniqueID `[1]`, subjectUniqueID `[2]` (přeskočí se), extensions `[3]`; nic dalšího. */
    private fun zbytekTbs(tbs: DerCtecka): Rozsireni {
        if (tbs.dalsiTag() == DerTag.KONTEXT_1_PRIM) tbs.dalsi(DerTag.KONTEXT_1_PRIM)
        if (tbs.dalsiTag() == DerTag.KONTEXT_2_PRIM) tbs.dalsi(DerTag.KONTEXT_2_PRIM)
        val rozsireni = if (tbs.dalsiTag() == DerTag.KONTEXT_3) {
            CteniRozsireni.precti(b, tbs.uvnitr(tbs.dalsi(DerTag.KONTEXT_3)))
        } else {
            Rozsireni()
        }
        tbs.konec()
        return rozsireni
    }

    private companion object {
        const val MAX_SERIOVE_B = 21
        const val VERZE_3 = 2
    }
}
