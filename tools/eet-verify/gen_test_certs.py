"""Testovací vektory certifikátů pro modul eet (docs/31 kap. 8.5, rozhodnutí C6 A).

Spuštění (z kořene repozitáře):
  .venv/bin/python tools/eet-verify/gen_test_certs.py docs/zdroje/oficialni/eet.gov.cz \
      eet/src/commonTest/kotlin/cz/ok3nko/eet/certifikat/TestovaciCertifikaty.kt

Výstup zapíše i kopie výběru vektorů pro testy `core` a `shared` (docs/31 kap. 14, PR 4b; tytéž bajty, jen
`commonTest`, nikdy `commonMain`) – cesty a balíčky v KOPIE. Jen obnovit kopie z existujícího výstupu `eet`
(bez nového generování a bez docs/zdroje):
  .venv/bin/python tools/eet-verify/gen_test_certs.py --kopie \
      eet/src/commonTest/kotlin/cz/ok3nko/eet/certifikat/TestovaciCertifikaty.kt

Vstup: veřejné CA certifikáty EET (PEM) z eet.gov.cz. Skript ověří jejich SHA-256 proti docs/02 kap. 2.1
a do výstupu je zapíše jako DER (base64) s URL zdroje, datem stažení a otiskem.

Syntetické certifikáty (matice N-4 a KontrolaLeaf, docs/31 kap. 3.3 a 8.1):
- fiktivní EIČ CZ9900000001, `description` = „SYNTETICKY – jen test“;
- vydavatel, AKI a OID politiky podle matice; u napodobenin skutečných CA stejný subjekt a SKI, jiný klíč;
- každá syntetická CA (i napodobenina) nese značku SYNTETICKY v kvalifikátoru politiky;
- podpis je FIKTIVNÍ: efemérní klíč, který se nikam neukládá ani nevypisuje (podpisy řetězce aplikace
  neověřuje, docs/16 kap. 5.10 bod 5); veřejné klíče (SPKI) jsou z efemérních párů, privátní části zaniknou
  s procesem;
- výstup NENÍ deterministický (nové klíče a sériová čísla při každém spuštění); commituje se vygenerovaný
  soubor, testy na konkrétních bajtech syntetických certifikátů nezávisí.

Privátní klíče skript nevypisuje ani neukládá. Soubory z docs/zdroje se do gitu nedávají, jen veřejné CA
v DER uvnitř vygenerovaného souboru (rozhodnutí C6 A).
"""
import base64
import datetime
import hashlib
import os
import re
import sys

from cryptography import x509
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import ec, rsa
from cryptography.x509.oid import NameOID

URL = "https://eet.gov.cz/cs/pro-vyvojare/dokumenty-ke-stazeni"
STAZENO = "nejpozději 7. 12. 2026 (stav zdrojů docs/02)"

# (konstanta, soubor, SHA-256 DER podle docs/02 kap. 2.1)
CA = [
    ("PROD_ROOT", "ca_eet-root_prod.pem",
     "639554D87815D6893ECA4419EC25E8C919984A3D89E92F144CECAEB611197A2F"),
    ("PROD_SUB", "ca_eet-sub_prod.pem",
     "9F54D1FE6DF6869D3565E15B86C4EB2D9B93B558420EA1A046F1BC85BC884AE0"),
    ("PG_ROOT", "ca_eet-root_cert-playground.crt",
     "61C1E3C7229E9D3289F56D5293DB2D7909B849FFCE871B5EA01C690A7C604619"),
    ("PG_SUB", "ca_eet-sub_cert-playground.crt",
     "464FFC1FC4810CAEF379310C857B163BE1CA3288EBBE3A5DE3413E24D60627CA"),
]

EIC = "CZ9900000001"
ZNACKA = "SYNTETICKY – jen test"
OID_DESCRIPTION = x509.ObjectIdentifier("2.5.4.13")
UTC = datetime.timezone.utc

OID_PROD = "1.2.203.19122063.10.1.102.1.1"
OID_PG = "1.2.203.19122063.10.2.102.0.1"
OID_PG_10_4 = "1.2.203.19122063.10.4.102.1"
OID_1020 = "1.2.203.19122063.10.1.1020.1"
OID_JINE = "1.2.203.19122063.10.9.1"
OID_ANY = "2.5.29.32.0"


def nacti_ca(adresar):
    vysledek = {}
    for nazev, soubor, otisk in CA:
        with open(os.path.join(adresar, soubor), "rb") as f:
            cert = x509.load_pem_x509_certificate(f.read())
        der = cert.public_bytes(serialization.Encoding.DER)
        skutecny = hashlib.sha256(der).hexdigest().upper()
        if skutecny != otisk:
            sys.exit(f"{soubor}: SHA-256 {skutecny} nesouhlasí s docs/02 kap. 2.1 ({otisk})")
        vysledek[nazev] = (soubor, otisk, cert, der)
    return vysledek


def ski_z(cert):
    return cert.extensions.get_extension_for_class(x509.SubjectKeyIdentifier).value.digest


# Efemérní páry: podpisový (fiktivní podpis všech syntetických certifikátů) a pár, jehož veřejná část je
# pevným SPKI syntetických leaf v jednom běhu. Privátní části se nikam nezapisují.
_PODPISOVY = rsa.generate_private_key(public_exponent=65537, key_size=2048)
_LEAF = rsa.generate_private_key(public_exponent=65537, key_size=2048).public_key()
_CA = rsa.generate_private_key(public_exponent=65537, key_size=2048).public_key()

LEAF_OD = datetime.datetime(2026, 11, 2, 8, 0, 0, tzinfo=UTC)
LEAF_DO = LEAF_OD + datetime.timedelta(days=366)
CA_OD = datetime.datetime(2026, 5, 5, 0, 0, 0, tzinfo=UTC)
CA_DO = datetime.datetime(2050, 6, 1, 0, 0, 0, tzinfo=UTC)  # ≥ 2050 → GeneralizedTime

SUBJEKT_LEAF = x509.Name([
    x509.NameAttribute(OID_DESCRIPTION, ZNACKA),
    x509.NameAttribute(NameOID.COMMON_NAME, EIC),
    x509.NameAttribute(NameOID.COUNTRY_NAME, "CZ"),
])


def jmeno_ca(cn):
    return x509.Name([
        x509.NameAttribute(NameOID.COMMON_NAME, cn),
        x509.NameAttribute(NameOID.ORGANIZATION_NAME, ZNACKA),
        x509.NameAttribute(NameOID.COUNTRY_NAME, "CZ"),
    ])


def politiky(oid):
    return x509.CertificatePolicies([
        x509.PolicyInformation(x509.ObjectIdentifier(oid), ["Toto je SYNTETICKY certifikat jen pro test"]),
    ])


def leaf(vydavatel, aki, oid=None, verejny=_LEAF, ku="ds_nr", ca=False, nezname=None, s_aki=True):
    b = (x509.CertificateBuilder()
         .subject_name(SUBJEKT_LEAF).issuer_name(vydavatel).public_key(verejny)
         .serial_number(x509.random_serial_number())
         .not_valid_before(LEAF_OD).not_valid_after(LEAF_DO))
    if oid:
        b = b.add_extension(politiky(oid), critical=False)
    if ku:
        b = b.add_extension(x509.KeyUsage(
            digital_signature=True, content_commitment=(ku == "ds_nr"), key_encipherment=False,
            data_encipherment=False, key_agreement=False, key_cert_sign=(ku == "ds_certsign"), crl_sign=False,
            encipher_only=False, decipher_only=False), critical=True)
    if ca:
        b = b.add_extension(x509.BasicConstraints(ca=True, path_length=None), critical=True)
    if nezname is not None:
        b = b.add_extension(x509.UnrecognizedExtension(x509.ObjectIdentifier("1.3.6.1.4.1.99999.1"), b"\x05\x00"),
                            critical=nezname)
    b = b.add_extension(x509.SubjectKeyIdentifier.from_public_key(verejny), critical=False)
    if s_aki:
        b = b.add_extension(x509.AuthorityKeyIdentifier(aki, None, None), critical=False)
    return b.sign(_PODPISOVY, hashes.SHA256())


def ca(subjekt, vydavatel, ski, aki, oid=OID_ANY):
    # Každá syntetická CA (i napodobenina skutečné se stejným subjektem a SKI) nese značku SYNTETICKY
    # v kvalifikátoru politiky (u anyPolicy i jiného OID); N-4 politiky CA nečte, matice se nemění.
    b = (x509.CertificateBuilder()
         .subject_name(subjekt).issuer_name(vydavatel).public_key(_CA)
         .serial_number(x509.random_serial_number())
         .not_valid_before(CA_OD).not_valid_after(CA_DO)
         .add_extension(politiky(oid), critical=False)
         .add_extension(x509.BasicConstraints(ca=True, path_length=None), critical=True)
         .add_extension(x509.KeyUsage(
             digital_signature=False, content_commitment=False, key_encipherment=False, data_encipherment=False,
             key_agreement=False, key_cert_sign=True, crl_sign=True, encipher_only=False, decipher_only=False),
             critical=True))
    if ski is not None:
        b = b.add_extension(x509.SubjectKeyIdentifier(ski), critical=False)
    if aki is not None:
        b = b.add_extension(x509.AuthorityKeyIdentifier(aki, None, None), critical=False)
    return b.sign(_PODPISOVY, hashes.SHA256())


def synteticke(vzory):
    prod_root, prod_sub = vzory["PROD_ROOT"][2], vzory["PROD_SUB"][2]
    pg_root, pg_sub = vzory["PG_ROOT"][2], vzory["PG_SUB"][2]
    s = {}
    ps, pk = prod_sub.subject, ski_z(prod_sub)
    gs, gk = pg_sub.subject, ski_z(pg_sub)
    # vydavatel = skutečná PROD SubCA (vlastní AKI = její SKI)
    s["LEAF_PROD"] = ("leaf, vydavatel PROD SubCA, OID 10.1.102.1.1", leaf(ps, pk, OID_PROD))
    s["LEAF_PROD_BEZ_OID"] = ("leaf, vydavatel PROD SubCA, bez politiky", leaf(ps, pk))
    s["LEAF_PROD_OID_JINE"] = ("leaf, vydavatel PROD SubCA, OID 10.9.1", leaf(ps, pk, OID_JINE))
    s["LEAF_PROD_OID_1020"] = ("leaf, vydavatel PROD SubCA, OID 10.1.1020.1 (prefix bez tečky)",
                               leaf(ps, pk, OID_1020))
    s["LEAF_PROD_OID_PG"] = ("leaf, vydavatel PROD SubCA, OID 10.2.102.0.1", leaf(ps, pk, OID_PG))
    # vydavatel = skutečná PG SubCA
    s["LEAF_PG_OID_PROD"] = ("leaf, vydavatel PG SubCA, OID 10.1.102.1.1", leaf(gs, gk, OID_PROD))
    s["LEAF_PG_OID_10_4"] = ("leaf, vydavatel PG SubCA, OID 10.4.102.1", leaf(gs, gk, OID_PG_10_4))
    s["LEAF_PG_BEZ_OID"] = ("leaf, vydavatel PG SubCA, bez politiky", leaf(gs, gk))
    s["LEAF_PG_BEZ_AKI"] = ("leaf, vydavatel PG SubCA, bez AKI a bez politiky", leaf(gs, gk, s_aki=False))
    # nová (neznámá) PG sada
    npr_s, npr_k = jmeno_ca("playground EETv2 NCA RootCA RSA 01/2030 SYNTETICKA"), b"\x11" * 20
    nps_s, nps_k = jmeno_ca("playground EETv2 NCA SubCA RSA 01/2030 SYNTETICKA"), b"\x12" * 20
    s["NOVA_PG_ROOT"] = ("neznámý PG root (CN „playground“), self-signed", ca(npr_s, npr_s, npr_k, npr_k))
    s["NOVA_PG_SUB"] = ("neznámá PG SubCA (CN „playground“) pod NOVA_PG_ROOT", ca(nps_s, npr_s, nps_k, npr_k))
    s["LEAF_NOVA_PG"] = ("leaf pod NOVA_PG_SUB, bez politiky", leaf(nps_s, nps_k))
    # neznámý vydavatel bez znaku testu
    nr_s, nr_k = jmeno_ca("SYNTETICKA Root CA"), b"\x21" * 20
    ns_s, ns_k = jmeno_ca("SYNTETICKA SubCA"), b"\x22" * 20
    s["NEZNAMA_ROOT"] = ("neznámý root bez znaku testu, self-signed", ca(nr_s, nr_s, nr_k, nr_k))
    s["NEZNAMA_SUB"] = ("neznámá SubCA bez znaku testu pod NEZNAMA_ROOT", ca(ns_s, nr_s, ns_k, nr_k))
    s["LEAF_NEZNAMY"] = ("leaf pod NEZNAMA_SUB, bez politiky", leaf(ns_s, ns_k))
    s["LEAF_NEZNAMY_OID_1020"] = ("leaf pod NEZNAMA_SUB, OID 10.1.1020.1", leaf(ns_s, ns_k, OID_1020))
    s["LEAF_NEZNAMY_OID_PROD"] = ("leaf pod NEZNAMA_SUB, OID 10.1.102.1.1", leaf(ns_s, ns_k, OID_PROD))
    s["LEAF_NEZNAMY_OID_PG"] = ("leaf pod NEZNAMA_SUB, OID 10.2.102.0.1", leaf(ns_s, ns_k, OID_PG))
    # nová SubCA pod skutečným PROD rootem; politika CA = OID PG (OID se čte jen u leaf)
    nprs_s, nprs_k = jmeno_ca("EETv2 NCA SubCA RSA 01/2030 SYNTETICKA"), b"\x31" * 20
    s["NOVA_PROD_SUB"] = ("nová SubCA pod skutečným PROD rootem, politika CA = OID PG",
                          ca(nprs_s, prod_root.subject, nprs_k, ski_z(prod_root), OID_PG))
    s["LEAF_NOVA_PROD_SUB"] = ("leaf pod NOVA_PROD_SUB, OID 10.1.102.1.1", leaf(nprs_s, nprs_k, OID_PROD))
    # napodobeniny skutečných CA (stejný subjekt a SKI, jiný klíč a otisk)
    s["PODVRZENA_PG_SUB"] = ("napodobenina PG SubCA (subjekt a SKI), vydavatel PG root",
                             ca(gs, pg_root.subject, gk, ski_z(pg_root)))
    s["PG_SUB_POD_PROD_ROOT"] = ("napodobenina PG SubCA (subjekt a SKI) pod skutečným PROD rootem",
                                 ca(gs, prod_root.subject, gk, ski_z(prod_root)))
    s["PODVRZENY_PG_ROOT"] = ("napodobenina PG rootu (subjekt a SKI), self-signed",
                              ca(pg_root.subject, pg_root.subject, ski_z(pg_root), ski_z(pg_root)))
    # obnovená SubCA (Q-4a-1 A): stejný subjekt a SKI, nový otisk, pod skutečným rootem téhož prostředí
    s["OBNOVENA_PROD_SUB"] = ("obnovená PROD SubCA (subjekt a SKI) pod skutečným PROD rootem",
                              ca(ps, prod_root.subject, pk, ski_z(prod_root)))
    s["OBNOVENA_PG_SUB"] = ("obnovená PG SubCA (subjekt a SKI) pod skutečným PG rootem",
                            ca(gs, pg_root.subject, gk, ski_z(pg_root)))
    s["PROD_SUB_POD_PG_ROOT"] = ("napodobenina PROD SubCA (subjekt a SKI) pod skutečným PG rootem",
                                 ca(ps, pg_root.subject, pk, ski_z(pg_root)))
    s["PG_SUB_POD_NEZNAMYM_ROOTEM"] = ("napodobenina PG SubCA (subjekt a SKI) pod NEZNAMA_ROOT",
                                       ca(gs, nr_s, gk, nr_k))
    jiny = jmeno_ca("playground EETv2 NCA SubCA RSA 05/2026 JINY SUBJEKT")
    s["PG_SUB_JINY_SUBJEKT"] = ("SubCA se SKI PG SubCA, ale jiným subjektem, pod skutečným PG rootem",
                                ca(jiny, pg_root.subject, gk, ski_z(pg_root)))
    s["LEAF_PG_SUB_JINY_SUBJEKT"] = ("leaf pod PG_SUB_JINY_SUBJEKT (AKI = SKI PG SubCA)", leaf(jiny, gk))
    s["PG_SUB_BEZ_SKI"] = ("napodobenina PG SubCA (subjekt) bez SKI",
                           ca(gs, pg_root.subject, None, ski_z(pg_root)))
    # KontrolaLeaf (vydavatel PG SubCA)
    s["LEAF_JE_CA"] = ("leaf s basicConstraints CA:TRUE", leaf(gs, gk, OID_PG, ca=True))
    s["LEAF_BEZ_KU"] = ("leaf bez keyUsage", leaf(gs, gk, OID_PG, ku=None))
    s["LEAF_KU_CERT_SIGN"] = ("leaf s keyUsage digitalSignature + keyCertSign",
                              leaf(gs, gk, OID_PG, ku="ds_certsign"))
    s["LEAF_EC"] = ("leaf s klíčem EC P-256",
                    leaf(gs, gk, OID_PG, verejny=ec.generate_private_key(ec.SECP256R1()).public_key()))
    s["LEAF_RSA_1024"] = ("leaf s RSA 1024", leaf(gs, gk, OID_PG, verejny=_rsa(1024)))
    s["LEAF_RSA_4096"] = ("leaf s RSA 4096", leaf(gs, gk, OID_PG, verejny=_rsa(4096)))
    s["LEAF_RSA_4160"] = ("leaf s RSA 4160", leaf(gs, gk, OID_PG, verejny=_rsa(4160)))
    s["LEAF_KRITICKE_NEZNAME"] = ("leaf s neznámým kritickým rozšířením", leaf(gs, gk, OID_PG, nezname=True))
    s["LEAF_NEKRITICKE_NEZNAME"] = ("leaf s neznámým nekritickým rozšířením", leaf(gs, gk, OID_PG, nezname=False))
    return s


def _rsa(bitu):
    return rsa.generate_private_key(public_exponent=65537, key_size=bitu).public_key()


def kotlin_der(der, odsazeni):
    b64 = base64.b64encode(der).decode("ascii")
    radky = [b64[i:i + 100] for i in range(0, len(b64), 100)]
    vnitrni = " " * (odsazeni + 4)
    return "zBase64(\n" + "".join(f'{vnitrni}"{r}",\n' for r in radky) + " " * odsazeni + ")"


def vystup(vzory, synt):
    o = []
    o.append("// VYGENEROVÁNO nástrojem tools/eet-verify/gen_test_certs.py – needitovat ručně (docs/31 kap. 8.5).")
    o.append("package cz.ok3nko.eet.certifikat")
    o.append("")
    o.append("import kotlin.io.encoding.Base64")
    o.append("")
    o.append("/**")
    o.append(" * Veřejné CA certifikáty EET v DER (rozhodnutí C6 A). Zdroj:")
    o.append(" * $URL")
    o.append(f" * (staženo {STAZENO}); SHA-256 ověřené proti docs/02 kap. 2.1 při generování.")
    o.append(" */")
    o.append("internal object VerejneCa {")
    for nazev, (soubor, otisk, _, der) in vzory.items():
        o.append("    /**")
        o.append(f"     * `{soubor}`,")
        o.append(f"     * SHA-256 (DER) `{otisk}`.")
        o.append("     */")
        o.append(f"    val {nazev}: ByteArray = {kotlin_der(der, 4)}")
        o.append("")
    o.append("    /** Otisky SHA-256 podle docs/02 kap. 2.1 (velká hex bez dvojteček). */")
    o.append("    val OTISKY_DOCS_02: Map<String, String> = mapOf(")
    for nazev, (_, otisk, _, _) in vzory.items():
        o.append(f'        "{nazev}" to "{otisk}",')
    o.append("    )")
    o.append("}")
    o.append("")
    o.append("/**")
    o.append(f" * Syntetické certifikáty (docs/31 kap. 8.5): fiktivní EIČ `{EIC}`, `description` = „{ZNACKA}“,")
    o.append(" * fiktivní podpis efemérním klíčem, bez privátních klíčů. Obsah se při každém generování liší.")
    o.append(" */")
    o.append("internal object SyntetickeCertifikaty {")
    o.append(f'    const val EIC = "{EIC}"')
    o.append("")
    for nazev, (popis, cert) in synt.items():
        o.append(f"    /** {popis}. */")
        o.append(f"    val {nazev}: ByteArray = {kotlin_der(cert.public_bytes(serialization.Encoding.DER), 4)}")
        o.append("")
    o[-1] = "}"
    o.append("")
    o.append('private fun zBase64(vararg casti: String): ByteArray = Base64.decode(casti.joinToString(""))')
    return "\n".join(o).replace("$URL", URL) + "\n"


# Kopie výběru vektorů pro testy core a shared (docs/31 kap. 14): (cesta, balíček). Jen commonTest.
KOPIE = [
    ("core/src/commonTest/kotlin/cz/ok3nko/pokladna/core/konfigurace/TestovaciCertifikaty.kt",
     "cz.ok3nko.pokladna.core.konfigurace"),
    ("shared/src/commonTest/kotlin/cz/ok3nko/pokladna/certifikat/TestovaciCertifikaty.kt",
     "cz.ok3nko.pokladna.certifikat"),
]
KOPIE_CA = ["PROD_ROOT", "PROD_SUB", "PG_ROOT", "PG_SUB"]
KOPIE_SYNT = ["LEAF_PROD", "LEAF_PG_BEZ_OID", "LEAF_PG_OID_10_4", "LEAF_PG_BEZ_AKI", "NOVA_PG_ROOT", "NOVA_PG_SUB",
              "LEAF_NOVA_PG", "NEZNAMA_ROOT", "NEZNAMA_SUB", "LEAF_NEZNAMY", "LEAF_EC"]


def vystup_kopie(balicek, ca, synt):
    """Kopie vektorů (tytéž bajty jako výstup eet) pro jiný modul; ca, synt = {název: DER}."""
    o = []
    o.append("// VYGENEROVÁNO nástrojem tools/eet-verify/gen_test_certs.py – needitovat ručně (docs/31 kap. 8.5, 14).")
    o.append(f"package {balicek}")
    o.append("")
    o.append("import kotlin.io.encoding.Base64")
    o.append("")
    o.append("/**")
    o.append(" * Kopie veřejných CA EET z `eet` (eet/src/commonTest/…/certifikat/TestovaciCertifikaty.kt, tytéž bajty).")
    o.append(" * Zdroj, datum stažení a otisky viz tam (rozhodnutí C6 A). Jen testy, nikdy commonMain.")
    o.append(" */")
    o.append("internal object VerejneCa {")
    for nazev in KOPIE_CA:
        o.append(f"    val {nazev}: ByteArray = {kotlin_der(ca[nazev], 4)}")
        o.append("")
    o[-1] = "}"
    o.append("")
    o.append("/**")
    o.append(f" * Výběr syntetických certifikátů z `eet` (tytéž bajty): fiktivní EIČ `{EIC}`, značka SYNTETICKY,")
    o.append(" * fiktivní podpis, bez privátních klíčů. Popis jednotlivých vektorů viz zdroj v `eet`.")
    o.append(" */")
    o.append("internal object SyntetickeCertifikaty {")
    o.append(f'    const val EIC = "{EIC}"')
    o.append("")
    for nazev in KOPIE_SYNT:
        o.append(f"    val {nazev}: ByteArray = {kotlin_der(synt[nazev], 4)}")
        o.append("")
    o[-1] = "}"
    o.append("")
    o.append('private fun zBase64(vararg casti: String): ByteArray = Base64.decode(casti.joinToString(""))')
    return "\n".join(o) + "\n"


def zapis_kopie(ca, synt):
    for cesta, balicek in KOPIE:
        os.makedirs(os.path.dirname(cesta), exist_ok=True)
        with open(cesta, "w", encoding="utf-8") as f:
            f.write(vystup_kopie(balicek, ca, synt))
        print(f"kopie → {cesta}")


def nacti_vystup(cesta):
    """DER všech `val NAZEV: ByteArray = zBase64(…)` z vygenerovaného souboru eet: {název: DER}."""
    with open(cesta, encoding="utf-8") as f:
        text = f.read()
    der = {}
    for m in re.finditer(r"val (\w+): ByteArray = zBase64\((.*?)\)", text, re.S):
        der[m.group(1)] = base64.b64decode("".join(re.findall(r'"([A-Za-z0-9+/=]*)"', m.group(2))))
    return der


def main():
    if len(sys.argv) == 3 and sys.argv[1] == "--kopie":
        der = nacti_vystup(sys.argv[2])
        zapis_kopie(der, der)
        return
    if len(sys.argv) != 3:
        sys.exit("použití: gen_test_certs.py <adresář s CA (eet.gov.cz)> <výstupní .kt>\n"
                 "         gen_test_certs.py --kopie <výstupní .kt eet>")
    vzory = nacti_ca(sys.argv[1])
    synt = synteticke(vzory)
    with open(sys.argv[2], "w", encoding="utf-8") as f:
        f.write(vystup(vzory, synt))
    zapis_kopie({n: v[3] for n, v in vzory.items()},
                {n: c.public_bytes(serialization.Encoding.DER) for n, (_, c) in synt.items()})
    for nazev, (soubor, otisk, cert, der) in vzory.items():
        subj = cert.subject.public_bytes()
        cn = cert.subject.get_attributes_for_oid(NameOID.COMMON_NAME)[0].value
        print(f"{nazev}: otisk={otisk.lower()} ski={ski_z(cert).hex()} "
              f"subjektSha256={hashlib.sha256(subj).hexdigest()} cn={cn}")
    print(f"zapsáno {len(synt)} syntetických + {len(vzory)} CA → {sys.argv[2]}")


if __name__ == "__main__":
    main()
