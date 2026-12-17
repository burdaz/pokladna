"""Vektory ověření podpisu odpovědi FS (docs/37 kap. 10.2) a nezávislé přísné ověření v Pythonu.

Použití (z kořene repa):
    .venv/bin/python tools/eet-verify/gen_xsw_vectors.py --koren-ica <rca22_rsa.der> [--vystup SOUBOR_KT]
    .venv/bin/python tools/eet-verify/gen_xsw_vectors.py --kontrola \\
        eet/src/commonTest/kotlin/cz/ok3nko/eet/xml/OdpovediFsVektory.kt

Generování zapíše zdroj `OdpovediFsVektory.kt` do `eet/build/eet-verify/` (výchozí `--vystup`); do
`eet/src/commonTest/…` se přenese bajtově (`cp`) a ověří `--kontrola`. `--koren-ica` = DER kořene
`I.CA Root CA/RSA 05/2022` (AIA `http://r.ica.cz/rca22_rsa.cer`), jen pro testy (docs/37 kap. 6.1); skript ověří otisk.
Mezilehlou kotvu čte z `KotvyFs.kt` (commonMain) a ověří pin.

Vektory (všechny z pravé odpovědi PG `a_prijato`, Body beze změny):
  1. XSW – podpis FS beze změny (kryptograficky platné, JDK `DOMValidateContext` je přijme): podepsané Body
     přesunuté do Header + podvržené Body, druhé Body, podepsané Body uvnitř podvrženého, duplicitní `wsu:Id`,
     druhá `Signature`.
  2. SYNT – BinarySecurityToken nahrazený syntetickým certifikátem od testovací kotvy (`TEST_KOTVY`), SignedInfo
     znovu podepsané jeho klíčem: CN obou prostředí a neznámé, sha256/384/512 a PSS u podpisu vydavatelem,
     O v BMPString, jiné O/IČ/OID, keyUsage, cA, kritické neznámé rozšíření, RSA 1024, meze platnosti k dat_prij,
     cizí vydavatel, stejné jméno jiný klíč, self-signed s atributy GFŘ, prošlá kotva.
  3. PROFIL – kryptograficky platné, ale mimo profil kroku 0: rsa-sha1, digest sha1, `InclusiveNamespaces`,
     druhá Reference, `Object`, `X509Data`.
  4. SYNT s jiným Body (`synt_body_*`): Body upravené bajtově, DigestValue přepočtené (lxml c14n), SignedInfo
     podepsané syntetickým klíčem – čas `dat_prij` (SEČ/SELČ, `Z`, zlomek sekundy, chybí, bez zóny) u mezí platnosti.
  Skutečné odpovědi PG (`vektory/odpovedi-pg`) jsou ve výstupu jen odkazem (`zdroj`), bajty má `C14nVektory`.

MUTACE (diferenciální fuzz Kotlin × Python): změny pravé odpovědi PG `a_prijato` (podpis FS beze změny) uložené jako
seznam změn `od:po:Base64` proti jejím bajtům (difflib) – pojmenované (přesun Body, `wsu:Id`, druhá Signature,
Reference, algoritmy, Transform, KeyInfo, BinarySecurityToken, Id bez NS, atributy navíc, text/komentáře/CDATA, DTD,
nepodepsané změny) a náhodné se semínkem SEMINKO (záměrné rozdíly proti lxml vynechané, viz mutace_nahodne).
Očekávání = verdikt nezávislého Pythonu (hrubý tvar); u pojmenovaných navíc přesný důvod Kotlinu. Mutace jsou
deterministické (--kontrola je vyrobí znovu a porovná se souborem).

Klíče syntetických certifikátů jsou efemérní (nikam se neukládají), výstup proto není deterministický (mimo MUTACE).
**Regenerace přepíše všechny syntetické vektory** (nové klíče a certifikáty): znamená nové review vektorů
a `--kontrola`. Generovat jen při změně profilu ověření nebo kotev, ne kvůli kosmetice.

`--kontrola`: pro každý vektor a mutaci nezávislé přísné ověření (lxml exc-c14n, cryptography) v obou prostředích =
hrubý tvar očekávání v souboru (OVEREN, OVEREN_CN_NEZNAME, JINE_PROSTREDI, NEOVEREN); tatáž očekávání (přesně,
s důvodem) ověřuje Kotlin (`OdpovediFsVektoryTest`) – tím Kotlin = Python na všech vektorech (docs/37 kap. 10.2).
Dále piny kotev, otisk základu mutací, MUTACE = znovu vyrobené ze semínka a žádné EIČ. Kód 0 = shoda, 1 = rozdíl,
2 = chyba použití.
"""
import argparse
import base64
import copy
import datetime
import difflib
import glob
import hashlib
import os
import random
import re
import sys
import warnings

from cryptography import x509
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import padding, rsa
from cryptography.x509.name import _ASN1Type
from cryptography.x509.oid import ExtendedKeyUsageOID, ExtensionOID, NameOID, SignatureAlgorithmOID
from lxml import etree

# CN_VYDAVATELE_RIDICI je záměrně delší než ub-common-name (64)
warnings.filterwarnings('ignore', message="Attribute's length must be")
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from gen_c14n_vectors import kt_argument  # noqa: E402 – sdílené formátování literálů

KOREN = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ADR_ODPOVEDI = os.path.join(KOREN, 'tools', 'eet-verify', 'vektory', 'odpovedi-pg')
KOTVY_FS_KT = os.path.join(KOREN, 'eet', 'src', 'commonMain', 'kotlin', 'cz', 'ok3nko', 'eet', 'certifikat', 'KotvyFs.kt')
VYSTUP = os.path.join(KOREN, 'eet', 'build', 'eet-verify', 'OdpovediFsVektory.kt')

PIN_MEZILEHLA = 'df5baf6d7e1a7d14e9911c5b8c676ec6ebcad9354a74f4ac7314e133e07a94de'
PIN_KOREN = 'd279c01a12e8dd9a6230e459faa447ceb336998477338c2ee4135c96737418eb'

NS_SOAP = 'http://schemas.xmlsoap.org/soap/envelope/'
NS_DS = 'http://www.w3.org/2000/09/xmldsig#'
NS_EC = 'http://www.w3.org/2001/10/xml-exc-c14n#'
NS_WSSE = 'http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-secext-1.0.xsd'
NS_WSU = 'http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-utility-1.0.xsd'
ALG_EXC = 'http://www.w3.org/2001/10/xml-exc-c14n#'
ALG_RSA_SHA256 = 'http://www.w3.org/2001/04/xmldsig-more#rsa-sha256'
ALG_RSA_SHA1 = 'http://www.w3.org/2000/09/xmldsig#rsa-sha1'
ALG_SHA256 = 'http://www.w3.org/2001/04/xmlenc#sha256'
ALG_SHA1 = 'http://www.w3.org/2000/09/xmldsig#sha1'
VT_X509V3 = 'http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-x509-token-profile-1.0#X509v3'
ENC_B64 = 'http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-soap-message-security-1.0#Base64Binary'

O_GFR = 'Generální finanční ředitelství'
ORG_ID_GFR = 'NTRCZ-72080043'
OID_POLITIKY_GFR = '1.3.6.1.4.1.23624.10.1.71.1.1'
CN_PG = 'NEOSTRE - playground prostredi EET'
CN_PRODUKCE = 'Spolecne technicke zarizeni spravce dane EET'
OID_ORG_ID = x509.ObjectIdentifier('2.5.4.97')
ZNAMA_ROZSIRENI = {ExtensionOID.KEY_USAGE, ExtensionOID.BASIC_CONSTRAINTS, ExtensionOID.SUBJECT_KEY_IDENTIFIER,
                   ExtensionOID.AUTHORITY_KEY_IDENTIFIER, ExtensionOID.CERTIFICATE_POLICIES}
PODPIS_VYDAVATELE = {SignatureAlgorithmOID.RSA_WITH_SHA256, SignatureAlgorithmOID.RSA_WITH_SHA384,
                     SignatureAlgorithmOID.RSA_WITH_SHA512}
RE_EIC = re.compile(rb'CZ[0-9]{8,10}')
RE_ID = re.compile(r'#[A-Za-z_][A-Za-z0-9._-]*\Z')
UTC = datetime.timezone.utc
# dat_prij jako EetFormat.parseDateTime: zlomek sekundy se zahodí (celé sekundy), zóna Z nebo ±hh:mm (≤ 14:00)
RE_CAS = re.compile(r'([0-9]{4})-([0-9]{2})-([0-9]{2})T([0-9]{2}):([0-9]{2}):([0-9]{2})(\.[0-9]{1,9})?'
                    r'(Z|[+-][0-9]{2}:[0-9]{2})\Z')
RE_POK = re.compile(r'[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-4[0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}-'
                    r'[0-9a-fA-F]{2}\Z')
DAT_PRIJ_OD = datetime.datetime(2020, 1, 1, tzinfo=UTC)
DAT_PRIJ_DO = datetime.datetime(2100, 1, 1, tzinfo=UTC)
CN_TYPY = (_ASN1Type.UTF8String, _ASN1Type.PrintableString)  # docs/31 kap. 2.2: CN jen tyto, jinak vadný DER
PARAMETRY_RSA = (b'', b'\x05\x00')  # parametry AlgorithmIdentifier RSA PKCS#1 v1.5: chybí nebo NULL
SEMINKO = 20261216
POCET_NAHODNYCH = 240
# CN vydavatele mimo kotvy: C0 (NUL, ESC, CR, LF, TAB), DEL, C1 (NEL), bidi (RLO), ZWSP, LS, emoji (pár surogátů)
# kolem 120. kódového bodu detailu; ≤ 256 B UTF-8 (limit hodnoty jména, docs/31 kap. 2.2)
CN_VYDAVATELE_RIDICI = ('TEST\x00vydavatel\x1b[31m\u202eobraceny\u200b\u2028\x7f\x85\r\n\t' + 'Ž' * 80 +
                        '\U0001F642' + 'x' * 20)


def parser():
    return etree.XMLParser(resolve_entities=False, no_network=True, load_dtd=False, huge_tree=False,
                           remove_blank_text=False, remove_comments=False, remove_pis=False, strip_cdata=False)


def c14n(el, prefixy=None):
    return etree.tostring(el, method='c14n', exclusive=True, with_comments=False, inclusive_ns_prefixes=prefixy)


def b64_prisne(text):
    s = re.sub(r'[ \t\r\n]', '', text or '')
    b = base64.b64decode(s, validate=True)
    if base64.b64encode(b).decode() != s:
        raise ValueError('nekanonický Base64')
    return b


def cas_prisne(text):
    """`dat_prij` stejně přísně jako Kotlin (EetFormat.parseDateTime + rozsah parseru); None = neplatné."""
    m = RE_CAS.match((text or '').strip(' \t\r\n'))
    if not m:
        return None
    r, mes, d, h, mi, s, _zlomek, zona = m.groups()
    try:
        t = datetime.datetime(int(r), int(mes), int(d), int(h), int(mi), int(s), tzinfo=UTC)
    except ValueError:
        return None
    if zona != 'Z':
        oh, om = int(zona[1:3]), int(zona[4:6])
        if om > 59 or oh * 60 + om > 14 * 60:
            return None
        t -= (-1 if zona[0] == '-' else 1) * datetime.timedelta(hours=oh, minutes=om)
    return t if DAT_PRIJ_OD <= t < DAT_PRIJ_DO else None


# ---------------------------------------------------------------- DER (jen úprava a kontrola AlgorithmIdentifier)

def der_tlv(b, i):
    """(tag, délka hlavičky, délka obsahu, konec) TLV na pozici i (jen krátká a dlouhá forma délky)."""
    tag, d, h = b[i], b[i + 1], 2
    if d & 0x80:
        n = d & 0x7f
        d, h = int.from_bytes(b[i + 2:i + 2 + n], 'big'), 2 + n
    return tag, h, d, i + h + d


def der_obsah(t):
    _tag, h, d, _konec = der_tlv(t, 0)
    return t[h:h + d]


def der_deti(obsah):
    deti, i = [], 0
    while i < len(obsah):
        k = der_tlv(obsah, i)[3]
        deti.append(obsah[i:k])
        i = k
    return deti


def der_obal(tag, obsah):
    n = len(obsah)
    if n < 0x80:
        return bytes([tag, n]) + obsah
    nb = n.to_bytes((n.bit_length() + 7) // 8, 'big')
    return bytes([tag, 0x80 | len(nb)]) + nb + obsah


def algoritmy_podpisu(der):
    """(vnitřní AlgorithmIdentifier z tbsCertificate, vnější) jako DER TLV."""
    tbs, alg, _podpis = der_deti(der_obsah(der))
    return der_deti(der_obsah(tbs))[2], alg


def preparametruj(der, klic_vydavatele, hash_alg, vnitrni, vnejsi):
    """Certifikát s parametry AlgorithmIdentifier podpisu [vnitrni] v tbsCertificate a [vnejsi] venku (b'' = chybí),
    tbsCertificate znovu podepsané [klic_vydavatele] (RSA PKCS#1 v1.5, [hash_alg])."""
    tbs, alg, _podpis = der_deti(der_obsah(der))
    oid = der_deti(der_obsah(alg))[0]
    pole = der_deti(der_obsah(tbs))
    pole[2] = der_obal(0x30, oid + vnitrni)
    novy_tbs = der_obal(0x30, b''.join(pole))
    podpis = klic_vydavatele.sign(novy_tbs, padding.PKCS1v15(), hash_alg())
    return der_obal(0x30, novy_tbs + der_obal(0x30, oid + vnejsi) + der_obal(0x03, b'\x00' + podpis))


# ---------------------------------------------------------------- nezávislé přísné ověření (docs/37 kap. 4, 6)

class Ne(Exception):
    pass


def verdikt(raw, kotvy, prostredi):
    """OVEREN | OVEREN_CN_NEZNAME | JINE_PROSTREDI | NEOVEREN:<proč>; [kotvy] = seznam x509.Certificate."""
    try:
        return _verdikt(raw, kotvy, prostredi)
    except Ne as e:
        return f'NEOVEREN:{e}'


def _verdikt(raw, kotvy, prostredi):  # noqa: C901 – kroky v pořadí návrhu
    def ne(proc):
        raise Ne(proc)

    if b'<![CDATA[' in raw:
        ne('CDATA')
    try:
        doc = etree.fromstring(raw, parser())
    except etree.XMLSyntaxError:
        ne('XML')
    if doc.getroottree().docinfo.doctype:
        ne('DOCTYPE')  # MiniXml DTD odmítá (XXE), lxml s load_dtd=False ho jen přeskočí

    def q(e):
        return (etree.QName(e).namespace, etree.QName(e).localname) if isinstance(e.tag, str) else None

    def prvky(e):
        return [x for x in e.iter() if isinstance(x.tag, str)]

    def bile(s):
        return not (s or '').strip(' \t\r\n')

    def presne(e, *jmena):
        d = list(e)
        ok = all(isinstance(x.tag, str) for x in d) and [q(x) for x in d] == list(jmena) and bile(e.text) and \
            all(bile(x.tail) for x in d)
        if not ok:
            ne(f'děti {etree.QName(e).localname}')
        return d

    def atributy(e, *jmena):
        if set(e.attrib.keys()) != set(jmena):
            ne(f'atributy {etree.QName(e).localname}')

    def algoritmus(e, alg):
        atributy(e, 'Algorithm')
        if len(e) or not bile(e.text) or e.get('Algorithm') != alg:
            ne(f'algoritmus {etree.QName(e).localname}')

    if q(doc) != (NS_SOAP, 'Envelope'):
        ne('kořen')
    atributy(doc)
    header, body = presne(doc, (NS_SOAP, 'Header'), (NS_SOAP, 'Body'))
    if sum(1 for e in prvky(doc) if q(e) == (NS_SOAP, 'Body')) != 1:
        ne('Body')
    if len([e for e in prvky(doc) if etree.QName(e).localname == 'Signature']) != 1:
        ne('počet Signature')
    atributy(header)
    (security,) = presne(header, (NS_WSSE, 'Security'))
    if set(security.attrib.keys()) - {f'{{{NS_SOAP}}}mustUnderstand'}:
        ne('atributy Security')
    token, sig = presne(security, (NS_WSSE, 'BinarySecurityToken'), (NS_DS, 'Signature'))
    atributy(sig)
    si, sv, ki = presne(sig, (NS_DS, 'SignedInfo'), (NS_DS, 'SignatureValue'), (NS_DS, 'KeyInfo'))
    atributy(si)
    cm, sm, ref = presne(si, (NS_DS, 'CanonicalizationMethod'), (NS_DS, 'SignatureMethod'), (NS_DS, 'Reference'))
    algoritmus(cm, ALG_EXC)
    algoritmus(sm, ALG_RSA_SHA256)
    atributy(ref, 'URI')
    uri = ref.get('URI')
    if not RE_ID.match(uri):
        ne('URI')
    tr, dm, dv = presne(ref, (NS_DS, 'Transforms'), (NS_DS, 'DigestMethod'), (NS_DS, 'DigestValue'))
    atributy(tr)
    (t,) = presne(tr, (NS_DS, 'Transform'))
    algoritmus(t, ALG_EXC)
    algoritmus(dm, ALG_SHA256)
    atributy(dv)
    try:
        digest = b64_prisne(dv.text)
    except ValueError:
        ne('DigestValue')
    if len(dv) or len(digest) != 32:
        ne('DigestValue')

    ids = {}
    for e in prvky(doc):
        for k, v in e.attrib.items():
            ns, ln = etree.QName(k).namespace, etree.QName(k).localname
            wsu = ns == NS_WSU and ln == 'Id'
            if ln in ('Id', 'ID', 'id') and not wsu:
                ne('jiné Id')
            if wsu:
                if v in ids:
                    ne('duplicitní wsu:Id')
                ids[v] = e
    if ids.get(uri[1:]) is not body:
        ne('reference')
    atributy(body, f'{{{NS_WSU}}}Id')
    if any(not isinstance(e.tag, str) for e in body.iter()) or any(not isinstance(e.tag, str) for e in si.iter()):
        ne('komentář/PI v podpisu')
    kan_body = c14n(body)
    if hashlib.sha256(kan_body).digest() != digest:
        ne('digest')

    atributy(ki)
    (strf,) = presne(ki, (NS_WSSE, 'SecurityTokenReference'))
    atributy(strf)
    (r,) = presne(strf, (NS_WSSE, 'Reference'))
    atributy(r, 'URI', 'ValueType')
    if len(r) or not bile(r.text) or r.get('ValueType') != VT_X509V3 or not RE_ID.match(r.get('URI')) or \
            ids.get(r.get('URI')[1:]) is not token:
        ne('STR')
    atributy(token, f'{{{NS_WSU}}}Id', 'EncodingType', 'ValueType')
    if token.get('EncodingType') != ENC_B64 or token.get('ValueType') != VT_X509V3 or len(token):
        ne('BST')
    try:
        der = b64_prisne(token.text)
        podpis = b64_prisne(sv.text)
        leaf = x509.load_der_x509_certificate(der)
    except ValueError:
        ne('Base64/DER')
    if len(sv) or sv.attrib or len(der) > 8192:
        ne('SignatureValue/velikost')
    # DER navíc proti cryptography (RFC 5280 4.1.1.2, docs/31 kap. 2.2): vnitřní = vnější AlgorithmIdentifier,
    # CN subjektu i vydavatele jen UTF8String/PrintableString
    vnitrni, vnejsi = algoritmy_podpisu(der)
    if vnitrni != vnejsi:
        ne('AlgorithmIdentifier vnitřní ≠ vnější')
    if any(a.oid == NameOID.COMMON_NAME and a._type not in CN_TYPY for a in list(leaf.subject) + list(leaf.issuer)):
        ne('typ řetězce CN')
    try:
        leaf.public_key().verify(podpis, c14n(si), padding.PKCS1v15(), hashes.SHA256())
    except Exception:  # noqa: BLE001 – jakákoli chyba = neplatný podpis
        ne('podpis SignedInfo')

    # see what is signed: hodnoty z kanonických bajtů Body
    b = etree.fromstring(kan_body, parser())
    odp = [x for x in b if isinstance(x.tag, str) and etree.QName(x).localname in ('Odpoved', 'Fault')]
    if len(odp) != 1 or etree.QName(odp[0]).localname != 'Odpoved':
        ne('Odpoved')

    def deti_jmenem(e, jmeno):
        return [x for x in e if isinstance(x.tag, str) and etree.QName(x).localname == jmeno]

    hl, po = deti_jmenem(odp[0], 'Hlavicka'), deti_jmenem(odp[0], 'Potvrzeni')
    if len(hl) != 1 or len(po) != 1 or deti_jmenem(odp[0], 'Chyba'):
        ne('Potvrzeni')
    if not RE_POK.match(po[0].get('pok') or '') or \
            (po[0].get('test') or 'false').strip(' \t\r\n') not in ('true', '1', 'false', '0'):
        ne('pok/test')
    cas = cas_prisne(hl[0].get('dat_prij'))
    if cas is None:
        ne('dat_prij')
    if not (hl[0].get('uuid_zpravy') or '').strip(' \t\r\n'):
        ne('uuid_zpravy')

    def aki(c):
        try:
            return c.extensions.get_extension_for_class(x509.AuthorityKeyIdentifier).value.key_identifier
        except x509.ExtensionNotFound:
            return None

    def ski(c):
        try:
            return c.extensions.get_extension_for_class(x509.SubjectKeyIdentifier).value.digest
        except x509.ExtensionNotFound:
            return None

    kandidati = [k for k in kotvy if k.subject.public_bytes() == leaf.issuer.public_bytes() and
                 aki(leaf) is not None and aki(leaf) == ski(k)]
    if not kandidati:
        ne('vydavatel')
    if leaf.signature_algorithm_oid not in PODPIS_VYDAVATELE or \
            b''.join(der_deti(der_obsah(vnejsi))[1:]) not in PARAMETRY_RSA:
        ne('algoritmus vydavatele')

    def podepsala(k):
        try:
            k.public_key().verify(leaf.signature, leaf.tbs_certificate_bytes, padding.PKCS1v15(),
                                  leaf.signature_hash_algorithm)
            return True
        except Exception:  # noqa: BLE001
            return False

    # první kotva se shodným subjektem a SKI, jejíž klíč podpis ověří a která platí k dat_prij (ke D3)
    podepsane = [k for k in kandidati if podepsala(k)]
    if not podepsane:
        ne('podpis vydavatele')
    platne = [k for k in podepsane if k.not_valid_before_utc <= cas <= k.not_valid_after_utc]
    if not platne or not leaf.not_valid_before_utc <= cas <= leaf.not_valid_after_utc:
        ne('platnost')
    try:
        if leaf.extensions.get_extension_for_class(x509.BasicConstraints).value.ca:
            ne('CA')
    except x509.ExtensionNotFound:
        pass
    try:
        if not leaf.extensions.get_extension_for_class(x509.KeyUsage).value.digital_signature:
            ne('KU')
    except x509.ExtensionNotFound:
        ne('KU')
    pk = leaf.public_key()
    if not isinstance(pk, rsa.RSAPublicKey) or not 2048 <= pk.key_size <= 4096:
        ne('klíč')
    if any(e.critical and e.oid not in ZNAMA_ROZSIRENI for e in leaf.extensions):
        ne('kritické rozšíření')
    o = leaf.subject.get_attributes_for_oid(NameOID.ORGANIZATION_NAME)
    ic = leaf.subject.get_attributes_for_oid(OID_ORG_ID)
    if len(o) != 1 or o[0].value != O_GFR or len(ic) != 1 or ic[0].value != ORG_ID_GFR:
        ne('O/IČ')
    try:
        politiky = [p.policy_identifier.dotted_string for p in
                    leaf.extensions.get_extension_for_class(x509.CertificatePolicies).value]
    except x509.ExtensionNotFound:
        politiky = []
    if OID_POLITIKY_GFR not in politiky:
        ne('OID politiky')
    if any(leaf.subject.get_attributes_for_oid(o) for o in (NameOID.GIVEN_NAME, NameOID.SURNAME, NameOID.PSEUDONYM)):
        ne('atribut fyzické osoby')
    cn = leaf.subject.get_attributes_for_oid(NameOID.COMMON_NAME)
    env = {CN_PG: 'PLAYGROUND', CN_PRODUKCE: 'PRODUKCE'}.get(cn[0].value) if len(cn) == 1 else None
    if env is not None and env != prostredi:
        return 'JINE_PROSTREDI'
    return 'OVEREN' if env == prostredi else 'OVEREN_CN_NEZNAME'


def hruby(ocekavani):
    return 'NEOVEREN' if ocekavani.startswith('NEOVEREN') else ocekavani


# ---------------------------------------------------------------- kotvy

def kotva_ica():
    """Mezilehlá z KotvyFs.kt (Base64 v konstantě ICA_PUBLIC_RSA_06_2022), ověřená pinem."""
    text = open(KOTVY_FS_KT, encoding='utf-8').read()
    m = re.search(r'const val ICA_PUBLIC_RSA_06_2022 =\s*((?:"[A-Za-z0-9+/=]*"\s*\+?\s*)+)', text)
    if not m:
        raise SystemExit(f'{KOTVY_FS_KT}: konstanta ICA_PUBLIC_RSA_06_2022 nenalezena')
    der = base64.b64decode(''.join(re.findall(r'"([^"]*)"', m.group(1))), validate=True)
    if hashlib.sha256(der).hexdigest() != PIN_MEZILEHLA:
        raise SystemExit('KotvyFs.kt: DER mezilehlé nesedí s pinem')
    return x509.load_der_x509_certificate(der)


# ---------------------------------------------------------------- generování

def odpoved_a():
    raw = open(os.path.join(ADR_ODPOVEDI, 'a_prijato.xml'), 'rb').read()
    doc = etree.fromstring(raw, parser())
    hl = doc.find(f'.//{{{doc.nsmap["eet"]}}}Hlavicka')
    return raw, datetime.datetime.fromisoformat(hl.get('dat_prij')).astimezone(UTC)


def jmeno(cn, o=O_GFR, ic=ORG_ID_GFR, o_typ=_ASN1Type.UTF8String):
    a = [x509.NameAttribute(NameOID.COMMON_NAME, cn), x509.NameAttribute(NameOID.COUNTRY_NAME, 'CZ')]
    if o is not None:
        a.append(x509.NameAttribute(NameOID.ORGANIZATION_NAME, o, _type=o_typ))
    if ic is not None:
        a.append(x509.NameAttribute(OID_ORG_ID, ic, _type=_ASN1Type.UTF8String))
    return x509.Name(a)


def ca(cn, od, do, klic=None, ski=None, vydavatel=None):
    klic = klic or rsa.generate_private_key(public_exponent=65537, key_size=2048)
    # _validate=False: CN s řídicími znaky a delší než 64 znaků (vydavatel v detailu odmítnutí, bz N7)
    subjekt = x509.Name([x509.NameAttribute(NameOID.COMMON_NAME, cn, _validate=False),
                         x509.NameAttribute(NameOID.COUNTRY_NAME, 'CZ'),
                         x509.NameAttribute(NameOID.ORGANIZATION_NAME, 'SYNTETICKY – jen test')])
    ski_ext = x509.SubjectKeyIdentifier(ski) if ski else x509.SubjectKeyIdentifier.from_public_key(klic.public_key())
    c = (x509.CertificateBuilder().subject_name(subjekt).issuer_name(vydavatel or subjekt)
         .public_key(klic.public_key()).serial_number(x509.random_serial_number())
         .not_valid_before(od).not_valid_after(do)
         .add_extension(x509.BasicConstraints(ca=True, path_length=0), critical=True)
         .add_extension(x509.KeyUsage(False, False, False, False, False, True, True, False, False), critical=True)
         .add_extension(ski_ext, critical=False)
         .sign(klic, hashes.SHA256()))
    return c, klic


def leaf(vydavatel, klic_vydavatele, cas, cn=CN_PG, o=O_GFR, ic=ORG_ID_GFR, o_typ=_ASN1Type.UTF8String,
         politika=True, ku_ds=True, je_ca=False, nezname=False, bitu=2048, hash_alg=hashes.SHA512, pss=False,
         od=None, do=None, self_signed=False, subjekt=None):
    klic = rsa.generate_private_key(public_exponent=65537, key_size=bitu)
    subjekt = subjekt or jmeno(cn, o, ic, o_typ)
    od = od or cas - datetime.timedelta(days=191)
    do = do or cas + datetime.timedelta(days=174)
    vyd_klic = klic if self_signed else klic_vydavatele
    aki = (x509.AuthorityKeyIdentifier.from_issuer_public_key(klic.public_key()) if self_signed else
           x509.AuthorityKeyIdentifier(vydavatel.extensions.get_extension_for_class(
               x509.SubjectKeyIdentifier).value.digest, None, None))
    b = (x509.CertificateBuilder().subject_name(subjekt)
         .issuer_name(subjekt if self_signed else vydavatel.subject)
         .public_key(klic.public_key()).serial_number(x509.random_serial_number())
         .not_valid_before(od).not_valid_after(do)
         .add_extension(x509.KeyUsage(ku_ds, True, True, False, False, False, False, False, False), critical=True)
         .add_extension(x509.BasicConstraints(ca=je_ca, path_length=None), critical=False)
         .add_extension(x509.SubjectKeyIdentifier.from_public_key(klic.public_key()), critical=False)
         .add_extension(aki, critical=False)
         .add_extension(x509.ExtendedKeyUsage([ExtendedKeyUsageOID.EMAIL_PROTECTION,
                                               ExtendedKeyUsageOID.CLIENT_AUTH]), critical=False))
    if politika:
        b = b.add_extension(x509.CertificatePolicies([x509.PolicyInformation(
            x509.ObjectIdentifier(OID_POLITIKY_GFR), None)]), critical=False)
    if nezname:
        b = b.add_extension(x509.UnrecognizedExtension(x509.ObjectIdentifier('1.3.6.1.4.1.99999.1'), b'\x05\x00'),
                            critical=True)
    if pss:
        c = b.sign(vyd_klic, hashes.SHA256(), rsa_padding=padding.PSS(padding.MGF1(hashes.SHA256()), 32))
    else:
        c = b.sign(vyd_klic, hash_alg())
    return c, klic


def najdi(doc, ns, local):
    return doc.find(f'.//{{{ns}}}{local}')


def podepis(raw, klic, cert, uprav=None, hash_alg=hashes.SHA256, prefixy=None):
    """Kopie odpovědi a: BST = [cert], volitelná úprava stromu, SignedInfo znovu podepsané [klic]."""
    doc = etree.fromstring(raw, parser())
    najdi(doc, NS_WSSE, 'BinarySecurityToken').text = base64.b64encode(
        cert.public_bytes(serialization.Encoding.DER)).decode()
    if uprav:
        uprav(doc, cert)
    si = najdi(doc, NS_DS, 'SignedInfo')
    sig = klic.sign(c14n(si, prefixy), padding.PKCS1v15(), hash_alg())
    najdi(doc, NS_DS, 'SignatureValue').text = base64.b64encode(sig).decode()
    return etree.tostring(doc, xml_declaration=True, encoding='UTF-8')


def nahrad_jednou(text, co, cim):
    if text.count(co) != 1:
        raise SystemExit(f'„{co!r}“ není v textu právě jednou')
    return text.replace(co, cim)


def podepis_surove(raw, klic, der, body_nahrady=()):
    """Kopie odpovědi a bez přeserializace: náhrady v Body (bajtově), DigestValue přepočtené z lxml c14n,
    BST = [der], SignedInfo podepsané [klic] (RSA-SHA256)."""
    m = re.search(rb'<soapenv:Body .*?</soapenv:Body>', raw, re.S)
    body = m.group(0)
    for co, cim in body_nahrady:
        body = nahrad_jednou(body, co, cim)
    x = raw[:m.start()] + body + raw[m.end():]
    digest = base64.b64encode(hashlib.sha256(c14n(etree.fromstring(x, parser()).find(f'{{{NS_SOAP}}}Body'))).digest())
    x = re.sub(rb'<DigestValue>[^<]*</DigestValue>', lambda _: b'<DigestValue>' + digest + b'</DigestValue>', x,
               count=1)
    x = re.sub(rb'(<wsse:BinarySecurityToken [^>]*>)[^<]*(</wsse:BinarySecurityToken>)',
               lambda t: t.group(1) + base64.b64encode(der) + t.group(2), x, count=1)
    sig = klic.sign(c14n(najdi(etree.fromstring(x, parser()), NS_DS, 'SignedInfo')), padding.PKCS1v15(),
                    hashes.SHA256())
    return re.sub(rb'<SignatureValue>[^<]*</SignatureValue>',
                  lambda _: b'<SignatureValue>' + base64.b64encode(sig) + b'</SignatureValue>', x, count=1)


def der_certifikatu(c):
    return c.public_bytes(serialization.Encoding.DER)


def xsw(raw):
    """XSW z pravé odpovědi (podpis FS beze změny)."""
    m = re.search(rb'<soapenv:Body wsu:Id="([^"]+)">.*?</soapenv:Body>', raw, re.S)
    podepsane, body_id = m.group(0), m.group(1)
    podvrzene = re.sub(rb' wsu:Id="[^"]+"', b'', podepsane).replace(b'pok="c', b'pok="d')
    if podvrzene == podepsane or b'pok="d' not in podvrzene:
        raise SystemExit('a_prijato: podvržené Body se nepodařilo vyrobit')
    sig = re.search(rb'<Signature xmlns="[^"]+">.*?</Signature>', raw, re.S).group(0)
    vnorene = podvrzene.replace(b'</soapenv:Body>', b'') + podepsane + b'</soapenv:Body>'
    return [
        ('xsw_body_v_headeru', 'podepsané Body v Header, podvržené Body v obálce',
         raw.replace(podepsane, podvrzene).replace(b'</wsse:Security></soapenv:Header>',
                                                   b'</wsse:Security>' + podepsane + b'</soapenv:Header>'),
         'NEOVEREN_STRUKTURA'),
        ('xsw_druhe_body', 'podvržené Body před podepsaným', raw.replace(podepsane, podvrzene + podepsane),
         'NEOVEREN_STRUKTURA'),
        ('xsw_body_v_podvrzenem', 'podepsané Body jako dítě podvrženého', raw.replace(podepsane, vnorene),
         'NEOVEREN_STRUKTURA'),
        ('xsw_duplicitni_wsu_id', 'wsu:Id Body zdvojené na KeyInfo',
         raw.replace(b'<KeyInfo>', b'<KeyInfo wsu:Id="' + body_id + b'">'), 'NEOVEREN_REFERENCE'),
        ('vice_podpisu', 'druhá kopie Signature v Security', raw.replace(sig, sig + sig), 'NEOVEREN_VICE_PODPISU'),
    ]


def profil_upravy(raw):
    def sha1_digest(doc, _):
        najdi(doc, NS_DS, 'DigestMethod').set('Algorithm', ALG_SHA1)
        body = doc.find(f'{{{NS_SOAP}}}Body')
        najdi(doc, NS_DS, 'DigestValue').text = base64.b64encode(hashlib.sha1(c14n(body)).digest()).decode()

    def rsa_sha1(doc, _):
        najdi(doc, NS_DS, 'SignatureMethod').set('Algorithm', ALG_RSA_SHA1)

    def inclusive(doc, _):
        cm = najdi(doc, NS_DS, 'CanonicalizationMethod')
        inc = etree.SubElement(cm, f'{{{NS_EC}}}InclusiveNamespaces', nsmap={'ec': NS_EC})
        inc.set('PrefixList', 'eet')

    def dve_reference(doc, _):
        ref = najdi(doc, NS_DS, 'Reference')
        druha = copy.deepcopy(ref)
        token = najdi(doc, NS_WSSE, 'BinarySecurityToken')
        druha.set('URI', '#' + token.get(f'{{{NS_WSU}}}Id'))
        druha.find(f'{{{NS_DS}}}DigestValue').text = base64.b64encode(hashlib.sha256(c14n(token)).digest()).decode()
        ref.addnext(druha)

    def objekt(doc, _):
        ki = najdi(doc, NS_DS, 'KeyInfo')
        o = etree.Element(f'{{{NS_DS}}}Object')
        o.text = 'x'
        ki.addnext(o)

    def x509data(doc, cert):
        ki = najdi(doc, NS_DS, 'KeyInfo')
        for d in list(ki):
            ki.remove(d)
        xd = etree.SubElement(ki, f'{{{NS_DS}}}X509Data')
        etree.SubElement(xd, f'{{{NS_DS}}}X509Certificate').text = base64.b64encode(
            cert.public_bytes(serialization.Encoding.DER)).decode()

    return [
        ('prof_digest_sha1', 'DigestMethod sha1 (DigestValue i podpis platné)', sha1_digest, hashes.SHA256, None,
         'NEOVEREN_ALGORITMUS', False),
        ('prof_rsa_sha1', 'SignatureMethod rsa-sha1 (podpis SHA-1 platný)', rsa_sha1, hashes.SHA1, None,
         'NEOVEREN_ALGORITMUS', False),
        ('prof_inclusive_ns', 'InclusiveNamespaces PrefixList="eet" u CanonicalizationMethod', inclusive,
         hashes.SHA256, ['eet'], 'NEOVEREN_ALGORITMUS', True),
        ('prof_dve_reference', 'druhá Reference na BinarySecurityToken', dve_reference, hashes.SHA256, None,
         'NEOVEREN_STRUKTURA', True),
        ('prof_object', 'Object v Signature', objekt, hashes.SHA256, None, 'NEOVEREN_STRUKTURA', True),
        ('prof_x509data', 'KeyInfo s X509Data místo SecurityTokenReference', x509data, hashes.SHA256, None,
         'NEOVEREN_KLIC_INFO', True),
    ]


# ---------------------------------------------------------------- MUTACE (diferenciální fuzz Kotlin × Python)

def mutace_pojmenovane(raw):  # noqa: C901 – katalog
    """Pojmenované mutace pravé odpovědi a (podpis FS beze změny): (název, popis, bajty, přesný výsledek Kotlinu
    v PLAYGROUND). V PRODUKCI: OVEREN → JINE_PROSTREDI (certifikát PG), NEOVEREN_* beze změny."""
    def n(co, cim, x=raw):
        return nahrad_jednou(x, co, cim)

    m_body = re.search(rb'<soapenv:Body wsu:Id="([^"]+)">.*?</soapenv:Body>', raw, re.S)
    body, bid = m_body.group(0), m_body.group(1)
    m_tok = re.search(rb'<wsse:BinarySecurityToken wsu:Id="([^"]+)"[^>]*>([^<]+)</wsse:BinarySecurityToken>', raw)
    token, tid, tb64 = m_tok.group(0), m_tok.group(1), m_tok.group(2)
    sig = re.search(rb'<Signature xmlns="[^"]+">.*?</Signature>', raw, re.S).group(0)
    sv64 = re.search(rb'<SignatureValue>([^<]+)</SignatureValue>', raw).group(1)
    keyinfo = re.search(rb'<KeyInfo>.*?</KeyInfo>', raw, re.S).group(0)
    strf = re.search(rb'<wsse:SecurityTokenReference .*?</wsse:SecurityTokenReference>', raw).group(0)
    strref = re.search(rb'<wsse:Reference [^>]*/>', raw).group(0)
    header = re.search(rb'<soapenv:Header>.*?</soapenv:Header>', raw, re.S).group(0)
    decl = b'<?xml version="1.0" encoding="UTF-8"?>\n'
    sec = b'<wsse:Security soapenv:mustUnderstand="1">'
    podvrzene = re.sub(rb' wsu:Id="[^"]+"', b'', body).replace(b'pok="c', b'pok="d')
    uri_b, uri_t = b'URI="#' + bid + b'"', b'URI="#' + tid + b'"'
    c14n_el = b'<CanonicalizationMethod Algorithm="http://www.w3.org/2001/10/xml-exc-c14n#"/>'
    sm_el = b'<SignatureMethod Algorithm="http://www.w3.org/2001/04/xmldsig-more#rsa-sha256"/>'
    tr_el = b'<Transform Algorithm="http://www.w3.org/2001/10/xml-exc-c14n#"/>'
    dm_el = b'<DigestMethod Algorithm="http://www.w3.org/2001/04/xmlenc#sha256"/>'
    atr_tok = re.search(rb' EncodingType="[^"]+" ValueType="[^"]+"', token).group(0)
    der = base64.b64decode(tb64)
    ica_der = der_certifikatu(kotva_ica())

    def zalom(b64, sirka, sep):
        return sep.join(b64[i:i + sirka] for i in range(0, len(b64), sirka))

    def tok_text(novy):
        return n(b'>' + tb64 + b'<', b'>' + novy + b'<')

    ok, st, rf, kl, al = 'OVEREN', 'NEOVEREN_STRUKTURA', 'NEOVEREN_REFERENCE', 'NEOVEREN_KLIC_INFO', \
        'NEOVEREN_ALGORITMUS'
    vp, dg, cn, pd = 'NEOVEREN_VICE_PODPISU', 'NEOVEREN_DIGEST', 'NEOVEREN_C14N', 'NEOVEREN_PODPIS'
    wsu_decl = b' xmlns:u="' + NS_WSU.encode() + b'"'
    return [
        # -------- nepodepsané změny: podpis FS platí a hodnoty se nemění (docs/37 kap. 4.2 krok 7)
        ('u_bez_deklarace', 'bez XML deklarace', n(decl, b''), ok),
        ('u_bom', 'BOM UTF-8 na začátku', b'\xef\xbb\xbf' + raw, ok),
        ('u_komentar_pred_korenem', 'komentář a PI před kořenem', n(decl, decl + b'<!--k--><?pi x?>\n'), ok),
        ('u_komentar_za_korenem', 'komentář a PI za kořenem', raw + b'\n<!--k--><?pi x?>\n', ok),
        ('u_crlf', 'konce řádků CRLF (i v SignedInfo; XML 1.0 §2.11)', raw.replace(b'\n', b'\r\n'), ok),
        ('u_cr', 'konce řádků CR', raw.replace(b'\n', b'\r'), ok),
        ('u_bile_v_obalce', 'bílé znaky mezi prvky obálky, Header, Security a KeyInfo',
         n(b'</KeyInfo>', b'\n</KeyInfo>', n(b'<KeyInfo>', b'<KeyInfo>\n\t', n(b'</Signature>', b'</Signature>\n',
           n(sec, sec + b'\n  ', n(b'<soapenv:Header>', b'<soapenv:Header>\n',
             n(b'</soapenv:Header>', b'</soapenv:Header>\n\t',
               n(b'</soapenv:Body>', b'</soapenv:Body>\n'))))))), ok),
        ('u_bile_v_str', 'bílé znaky v SecurityTokenReference', n(strref, b'\n ' + strref + b' \n'), ok),
        ('u_deklarace_navic_obalka', 'nepoužité deklarace NS a výchozí NS na Envelope',
         n(b'<soapenv:Envelope ', b'<soapenv:Envelope xmlns:x="urn:x" xmlns="urn:vychozi" '), ok),
        ('u_deklarace_na_body', 'nepoužitá deklarace a výchozí NS na Body (exc-c14n je nevykreslí)',
         n(b'<soapenv:Body ', b'<soapenv:Body xmlns:x="urn:x" xmlns="urn:y" '), ok),
        ('u_redeklarace_soapenv_body', 'Body znovu deklaruje soapenv (stejné URI)',
         n(b'<soapenv:Body ', b'<soapenv:Body xmlns:soapenv="' + NS_SOAP.encode() + b'" '), ok),
        ('u_redeklarace_wsu_body', 'Body znovu deklaruje wsu (stejné URI)',
         n(b'<soapenv:Body ', b'<soapenv:Body xmlns:wsu="' + NS_WSU.encode() + b'" '), ok),
        ('u_prefix_obalky', 'Envelope s jiným prefixem téhož URI',
         n(b'</soapenv:Envelope>', b'</S:Envelope>',
           n(b'<soapenv:Envelope ', b'<S:Envelope xmlns:S="' + NS_SOAP.encode() + b'" ')), ok),
        ('u_header_alias_soap', 'Header s prefixem soap (alias URI soapenv)',
         n(b'</soapenv:Header>', b'</soap:Header>', n(b'<soapenv:Header>', b'<soap:Header>')), ok),
        ('u_signature_s_prefixem', 'Signature s prefixem ds, děti ve výchozím NS',
         n(b'</Signature>', b'</ds:Signature>', n(b'<Signature xmlns=', b'<ds:Signature xmlns=')), ok),
        ('u_str_bez_xmlns_prazdne', 'SecurityTokenReference bez xmlns=""', n(b' xmlns=""', b''), ok),
        ('u_str_jiny_vychozi', 'SecurityTokenReference s jiným výchozím NS', n(b' xmlns=""', b' xmlns="urn:x"'), ok),
        ('u_mustunderstand_alias', 'mustUnderstand s prefixem soap', n(b'soapenv:mustUnderstand', b'soap:mustUnderstand'),
         ok),
        ('u_mustunderstand_0', 'mustUnderstand="0"', n(b'mustUnderstand="1"', b'mustUnderstand="0"'), ok),
        ('u_bez_mustunderstand', 'Security bez mustUnderstand', n(b' soapenv:mustUnderstand="1"', b''), ok),
        # docs/37 kap. 4.2: bílé znaky XML se před dekódováním Base64 odstraní → MIME zalomení přijmout
        ('u_bst_mime_crlf', 'BinarySecurityToken s MIME zalomením CRLF po 76 znacích (docs/37 kap. 4.2)',
         tok_text(b'\r\n' + zalom(tb64, 76, b'\r\n') + b'\r\n'), ok),
        ('u_bst_lf_64', 'BinarySecurityToken zalomený LF po 64 znacích (PEM)', tok_text(zalom(tb64, 64, b'\n')), ok),
        ('u_bst_mezery_taby', 'BinarySecurityToken s mezerami a tabulátory', tok_text(b' \t' + zalom(tb64, 4, b' ') +
                                                                                     b'\t '), ok),
        ('u_bst_odkazy_crlf', 'BinarySecurityToken zalomený znakovými odkazy &#13;&#10;',
         tok_text(zalom(tb64, 76, b'&#13;&#10;')), ok),
        ('u_bst_odkaz_znaku', 'první znak BinarySecurityToken jako znakový odkaz',
         tok_text(b'&#%d;' % tb64[0] + tb64[1:]), ok),
        ('u_sv_mime_crlf', 'SignatureValue s MIME zalomením CRLF po 76 znacích',
         n(b'>' + sv64 + b'<', b'>\r\n' + zalom(sv64, 76, b'\r\n') + b'\r\n<'), ok),
        ('u_bst_poradi_atributu', 'BinarySecurityToken s jiným pořadím atributů',
         n(b'<wsse:BinarySecurityToken wsu:Id="' + tid + b'"' + atr_tok + b'>',
           b'<wsse:BinarySecurityToken' + atr_tok + b' wsu:Id="' + tid + b'">'), ok),
        ('u_bst_jiny_prefix', 'BinarySecurityToken a wsu:Id s jinými prefixy týchž URI',
         n(b'</wsse:BinarySecurityToken>', b'</t:BinarySecurityToken>',
           n(b'<wsse:BinarySecurityToken wsu:Id=', b'<t:BinarySecurityToken xmlns:t="' + NS_WSSE.encode() + b'"' +
             wsu_decl + b' u:Id=')), ok),
        ('u_apostrofy_str', 'atributy wsse:Reference v apostrofech', n(strref, strref.replace(b'"', b"'")), ok),
        ('u_odkaz_v_uri_str', 'URI v SecurityTokenReference se znakovým odkazem',
         n(uri_t, uri_t.replace(b'-', b'&#45;', 1)), ok),
        ('u_odkaz_v_uri_reference', 'URI v podepsané Reference se znakovým odkazem (c14n stejné)',
         n(uri_b, uri_b.replace(b'-', b'&#45;', 1)), ok),
        ('u_si_par_misto_prazdneho', 'prázdné prvky SignedInfo jako pár tagů (c14n stejné)',
         n(c14n_el, c14n_el[:-2] + b'></CanonicalizationMethod>'), ok),
        ('u_si_redundantni_xmlns', 'SignedInfo znovu deklaruje výchozí NS (stejné URI)',
         n(b'<SignedInfo>', b'<SignedInfo xmlns="' + NS_DS.encode() + b'">'), ok),
        ('u_si_redundantni_xmlns_dite', 'Transform znovu deklaruje výchozí NS (stejné URI)',
         n(tr_el, tr_el.replace(b'<Transform ', b'<Transform xmlns="' + NS_DS.encode() + b'" ')), ok),
        ('u_si_nepouzita_deklarace', 'nepoužitá deklarace na SignedInfo', n(b'<SignedInfo>', b'<SignedInfo '
                                                                            b'xmlns:x="urn:x">'), ok),
        ('u_body_par_misto_prazdneho', 'Hlavicka jako pár tagů', n(b'+01:00"/>', b'+01:00"></eet:Hlavicka>'), ok),
        ('u_body_apostrofy', 'pok v apostrofech', n(b'pok="c', b"pok='c", n(b'-ff" test', b"-ff' test")), ok),
        ('u_body_poradi_atributu', 'test před pok', n(b'pok="c', b'test="true" pok="c', n(b' test="true"', b'')), ok),
        ('u_body_znakove_odkazy', 'pok a uuid_zpravy se znakovými odkazy',
         n(b'pok="c05178b7-', b'pok="c05178b7&#45;', n(b'uuid_zpravy="33a4', b'uuid_zpravy="&#51;3a4')), ok),
        ('u_body_mezery_v_tagu', 'mezery a LF mezi atributy a před />',
         n(b'<eet:Potvrzeni pok=', b'<eet:Potvrzeni\n  pok=', n(b'test="true"/>', b'test="true"  />')), ok),
        ('u_body_mezera_v_koncovem_tagu', 'mezera v koncovém tagu', n(b'</eet:Odpoved>', b'</eet:Odpoved >'), ok),
        ('u_odpoved_redundantni_eet', 'Odpoved znovu deklaruje eet (stejné URI)',
         n(b'<eet:Odpoved>', b'<eet:Odpoved xmlns:eet="http://fs.gov.cz/eet/schema/v4">'), ok),
        ('u_eet_jen_na_odpovedi', 'deklarace eet přesunutá z Envelope na Odpoved',
         n(b'<eet:Odpoved>', b'<eet:Odpoved xmlns:eet="http://fs.gov.cz/eet/schema/v4">',
           n(b' xmlns:eet="http://fs.gov.cz/eet/schema/v4"', b'')), ok),
        ('u_body_hex_odkazy', 'pok s hexadecimálním znakovým odkazem', n(b'pok="c05178b7-', b'pok="c05178b7&#x2d;'), ok),
        ('u_body_mezera_pred_gt', 'mezera a LF před > v tagu Body',
         n(b'<soapenv:Body wsu:Id="' + bid + b'">', b'<soapenv:Body\n wsu:Id="' + bid + b'" >'), ok),
        ('u_si_lf_v_tagu', 'LF a mezery mezi jménem a atributem v podepsané Reference',
         n(b'<Reference ' + uri_b, b'<Reference\n      ' + uri_b), ok),
        ('u_si_apostrofy', 'atribut SignatureMethod v apostrofech', n(sm_el, sm_el.replace(b'"', b"'")), ok),

        # -------- přesun Body (XSW)
        ('r_body_pred_header', 'Body před Header', n(header + body, body + header), st),
        ('r_body_v_security', 'podepsané Body v Security, podvržené v obálce',
         n(b'</Signature></wsse:Security>', b'</Signature>' + body + b'</wsse:Security>', n(body, podvrzene)), st),
        ('r_body_v_headeru_pred_security', 'podepsané Body první v Header, podvržené v obálce',
         n(b'<soapenv:Header>', b'<soapenv:Header>' + body, n(body, podvrzene)), st),
        ('r_body_jen_v_headeru', 'podepsané Body v Header, obálka bez Body',
         n(b'</soapenv:Header>' + body, body + b'</soapenv:Header>'), st),
        ('r_body_v_keyinfo', 'podepsané Body v KeyInfo, podvržené v obálce',
         n(b'</KeyInfo>', body + b'</KeyInfo>', n(body, podvrzene)), st),
        ('r_body_v_obalovem_prvku', 'Body zabalené do cizího prvku',
         n(body, b'<x:Obal xmlns:x="urn:x">' + body + b'</x:Obal>'), st),
        ('r_body_soap12', 'Body v NS SOAP 1.2',
         n(b'</soapenv:Body>', b'</s12:Body>',
           n(b'<soapenv:Body ', b'<s12:Body xmlns:s12="http://www.w3.org/2003/05/soap-envelope" ')), st),
        ('r_obalka_soap12', 'celá obálka v NS SOAP 1.2',
         n(b'xmlns:soapenv="' + NS_SOAP.encode(), b'xmlns:soapenv="http://www.w3.org/2003/05/soap-envelope'), st),
        ('r_body_alias_soap', 'Body s prefixem soap (c14n vykreslí jiný prefix)',
         n(b'</soapenv:Body>', b'</soap:Body>', n(b'<soapenv:Body ', b'<soap:Body ')), dg),

        # -------- wsu:Id
        ('r_body_bez_id', 'Body bez wsu:Id', n(b'<soapenv:Body wsu:Id="' + bid + b'"', b'<soapenv:Body'), rf),
        ('r_token_bez_id', 'BinarySecurityToken bez wsu:Id', n(b' wsu:Id="' + tid + b'"', b''), kl),
        ('r_token_id_body', 'BinarySecurityToken s Id Body, STR na něj (duplicitní wsu:Id)',
         n(uri_t, uri_b, n(b' wsu:Id="' + tid + b'"', b' wsu:Id="' + bid + b'"')), rf),
        ('r_id_body_na_str', 'wsu:Id Body zdvojené na SecurityTokenReference',
         n(b'<wsse:SecurityTokenReference ', b'<wsse:SecurityTokenReference wsu:Id="' + bid + b'" '), rf),
        ('r_id_body_na_signaturevalue', 'wsu:Id Body zdvojené na SignatureValue',
         n(b'<SignatureValue>', b'<SignatureValue wsu:Id="' + bid + b'">'), rf),
        ('r_id_body_na_header', 'wsu:Id Body zdvojené na Header',
         n(b'<soapenv:Header>', b'<soapenv:Header wsu:Id="' + bid + b'">'), st),
        ('r_id_body_na_obalce', 'wsu:Id Body zdvojené na Envelope',
         n(b'<soapenv:Envelope ', b'<soapenv:Envelope wsu:Id="' + bid + b'" '), st),
        ('r_id_body_na_security', 'wsu:Id Body zdvojené na Security',
         n(sec, sec.replace(b'>', b' wsu:Id="' + bid + b'">')), st),
        ('r_id_body_na_signature', 'wsu:Id Body zdvojené na Signature',
         n(b'<Signature xmlns=', b'<Signature wsu:Id="' + bid + b'" xmlns='), st),
        ('r_id_body_na_signedinfo', 'wsu:Id na SignedInfo', n(b'<SignedInfo>', b'<SignedInfo wsu:Id="si">'), st),
        ('r_id_tokenu_jine', 'BinarySecurityToken s jiným wsu:Id než STR',
         n(b' wsu:Id="' + tid + b'"', b' wsu:Id="SecurityToken-x"'), kl),
        ('r_id_body_jiny_prefix', 'wsu:Id Body s jiným prefixem (c14n vykreslí jiný prefix)',
         n(b'<soapenv:Body wsu:Id=', b'<soapenv:Body' + wsu_decl + b' u:Id='), dg),
        ('r_uri_jina_velikost', 'Reference URI s velkými písmeny', n(uri_b, uri_b.upper()), rf),
        ('r_wsu_id_na_strref', 'wsu:Id navíc na wsse:Reference', n(b'<wsse:Reference ', b'<wsse:Reference '
                                                                     b'wsu:Id="r" '), kl),

        # -------- Id bez NS
        ('r_id_bez_ns_body', 'Body s Id bez NS místo wsu:Id', n(b'<soapenv:Body wsu:Id=', b'<soapenv:Body Id='), st),
        ('r_id_bez_ns_token', 'BinarySecurityToken s Id bez NS', n(b' wsu:Id="' + tid + b'"', b' Id="' + tid + b'"'),
         st),
        ('r_ID_na_tokenu', 'ID navíc na BinarySecurityToken', n(b'<wsse:BinarySecurityToken ',
                                                                 b'<wsse:BinarySecurityToken ID="t" '), st),
        ('r_id_na_keyinfo', 'Id na KeyInfo', n(b'<KeyInfo>', b'<KeyInfo Id="k">'), st),
        ('r_id_cizi_ns_token', 'x:Id v cizím NS na BinarySecurityToken',
         n(b'<wsse:BinarySecurityToken ', b'<wsse:BinarySecurityToken xmlns:x="urn:x" x:Id="t" '), st),

        # -------- druhá Signature
        ('r_signature_v_body', 'Signature v podepsaném Body',
         n(b'<eet:Odpoved>', b'<eet:Odpoved><Signature xmlns="urn:x"/>'), vp),
        ('r_signature_cizi_ns', 'prázdná Signature v cizím NS v Header',
         n(b'<soapenv:Header>', b'<soapenv:Header><x:Signature xmlns:x="urn:x"/>'), vp),
        ('r_signature_kopie_v_headeru', 'kopie Signature v Header za Security',
         n(b'</wsse:Security>', b'</wsse:Security>' + sig), vp),
        ('r_signature_mimo_security', 'Signature v Header mimo Security',
         n(b'</wsse:Security>', b'</wsse:Security>' + sig, n(sig, b'')), st),
        ('r_signature_pred_tokenem', 'Signature před BinarySecurityToken', n(token + sig, sig + token), st),

        # -------- Reference na jiný prvek
        ('r_ref_na_token', 'Reference na BinarySecurityToken', n(uri_b, uri_t), rf),
        ('r_ref_prazdna', 'Reference URI=""', n(uri_b, b'URI=""'), rf),
        ('r_ref_xpointer', 'Reference URI="#xpointer(/)"', n(uri_b, b'URI="#xpointer(/)"'), rf),
        ('r_ref_bez_krizku', 'Reference URI bez #', n(uri_b, b'URI="' + bid + b'"'), rf),
        ('r_ref_mezera', 'Reference URI s mezerou na konci', n(uri_b, b'URI="#' + bid + b' "'), rf),
        ('r_ref_dva_krizky', 'Reference URI ##', n(uri_b, b'URI="##' + bid + b'"'), rf),
        ('r_ref_bez_uri', 'Reference bez URI', n(b' ' + uri_b, b''), rf),
        ('r_ref_type', 'Reference s atributem Type', n(uri_b, uri_b + b' Type="' + NS_DS.encode() + b'Object"'), rf),

        # -------- algoritmy
        ('r_alg_c14n_inkluzivni', 'CanonicalizationMethod c14n 1.0',
         n(c14n_el, b'<CanonicalizationMethod Algorithm="http://www.w3.org/TR/2001/REC-xml-c14n-20010315"/>'), al),
        ('r_alg_c14n_s_komentari', 'CanonicalizationMethod exc-c14n WithComments',
         n(c14n_el, c14n_el.replace(b'c14n#"', b'c14n#WithComments"')), al),
        ('r_alg_rsa_sha512', 'SignatureMethod rsa-sha512', n(sm_el, sm_el.replace(b'sha256', b'sha512')), al),
        ('r_alg_hmac', 'SignatureMethod hmac-sha1',
         n(sm_el, b'<SignatureMethod Algorithm="http://www.w3.org/2000/09/xmldsig#hmac-sha1"/>'), al),
        ('r_alg_hmac_delka', 'SignatureMethod s HMACOutputLength',
         n(sm_el, sm_el[:-2] + b'><HMACOutputLength>8</HMACOutputLength></SignatureMethod>'), al),
        ('r_alg_digest_sha512', 'DigestMethod sha512', n(dm_el, dm_el.replace(b'sha256', b'sha512')), al),
        ('r_alg_digest_sha1', 'DigestMethod sha1',
         n(dm_el, b'<DigestMethod Algorithm="http://www.w3.org/2000/09/xmldsig#sha1"/>'), al),
        ('r_alg_mezera', 'Algorithm s mezerou na konci', n(sm_el, sm_el.replace(b'sha256"', b'sha256 "')), al),
        ('r_alg_atribut_navic', 'CanonicalizationMethod s atributem navíc', n(c14n_el, c14n_el[:-2] + b' x="1"/>'),
         al),

        # -------- Transform navíc
        ('r_transform_enveloped', 'Transform enveloped-signature místo exc-c14n',
         n(tr_el, b'<Transform Algorithm="http://www.w3.org/2000/09/xmldsig#enveloped-signature"/>'), al),
        ('r_transform_navic', 'druhý Transform enveloped-signature',
         n(tr_el, b'<Transform Algorithm="http://www.w3.org/2000/09/xmldsig#enveloped-signature"/>' + tr_el), al),
        ('r_transform_dvakrat', 'exc-c14n dvakrát', n(tr_el, tr_el + tr_el), al),
        ('r_transform_xpath', 'Transform s XPath', n(tr_el, tr_el[:-2] + b'><XPath>1</XPath></Transform>'), al),
        ('r_transform_inclusive_ns', 'Transform s InclusiveNamespaces',
         n(tr_el, tr_el[:-2] + b'><ec:InclusiveNamespaces xmlns:ec="' + NS_EC.encode() + b'" PrefixList="eet"/>'
           b'</Transform>'), al),
        ('r_bez_transforms', 'Reference bez Transforms',
         re.sub(rb'<Transforms>.*?</Transforms>\s*', b'', raw, count=1, flags=re.S), st),

        # -------- KeyInfo jiný tvar
        ('r_ki_keyname', 'KeyInfo s KeyName', n(keyinfo, b'<KeyInfo><KeyName>FS</KeyName></KeyInfo>'), kl),
        ('r_ki_x509data', 'KeyInfo s X509Data (tentýž certifikát)',
         n(keyinfo, b'<KeyInfo><X509Data><X509Certificate>' + tb64 + b'</X509Certificate></X509Data></KeyInfo>'), kl),
        ('r_ki_keyvalue', 'KeyInfo s KeyValue', n(keyinfo, b'<KeyInfo><KeyValue/></KeyInfo>'), kl),
        ('r_ki_prazdny', 'prázdné KeyInfo', n(keyinfo, b'<KeyInfo/>'), kl),
        ('r_ki_dva_str', 'dvě SecurityTokenReference', n(strf, strf + strf), kl),
        ('r_ki_keyidentifier', 'STR s KeyIdentifier',
         n(strref, b'<wsse:KeyIdentifier ValueType="' + VT_X509V3.encode() + b'">' + tb64[:20] +
           b'</wsse:KeyIdentifier>'), kl),
        ('r_ki_embedded', 'STR s Embedded kopií tokenu (duplicitní wsu:Id)',
         n(strref, b'<wsse:Embedded>' + token + b'</wsse:Embedded>'), rf),
        ('r_ki_str_bez_valuetype', 'wsse:Reference bez ValueType', n(strref, re.sub(rb' ValueType="[^"]+"', b'',
                                                                                     strref)), kl),
        ('r_ki_str_valuetype_jiny', 'wsse:Reference s ValueType PKCS7',
         n(strref, strref.replace(b'#X509v3', b'#X509PKIPathv1')), kl),
        ('r_ki_str_uri_bez_krizku', 'wsse:Reference URI bez #', n(uri_t, b'URI="' + tid + b'"'), kl),
        ('r_ki_str_dite', 'wsse:Reference s dítětem', n(strref, strref[:-2] + b'><x:a xmlns:x="urn:x"/>'
                                                                               b'</wsse:Reference>'), kl),
        ('r_ki_text', 'text v KeyInfo', n(b'<KeyInfo>', b'<KeyInfo>x'), kl),

        # -------- BinarySecurityToken jinde nebo jinak
        ('r_bst_v_headeru', 'BinarySecurityToken v Header před Security', n(sec + token, token + sec), st),
        ('r_bst_za_security', 'BinarySecurityToken v Header za Security',
         n(b'</wsse:Security>', b'</wsse:Security>' + token, n(token, b'')), st),
        ('r_bst_v_signature', 'BinarySecurityToken v Signature za KeyInfo',
         n(b'</KeyInfo></Signature>', b'</KeyInfo>' + token + b'</Signature>', n(token, b'')), st),
        ('r_bst_misto_str', 'BinarySecurityToken v KeyInfo místo STR',
         n(strf, token, n(token + sig, sig)), st),
        ('r_bst_cizi_ns', 'BinarySecurityToken v cizím NS',
         n(b'</wsse:BinarySecurityToken>', b'</x:BinarySecurityToken>',
           n(b'<wsse:BinarySecurityToken ', b'<x:BinarySecurityToken xmlns:x="urn:x" ')), st),
        ('r_bst_encoding_jiny', 'EncodingType HexBinary', n(b'#Base64Binary"', b'#HexBinary"'), kl),
        ('r_bst_valuetype_jiny', 'ValueType tokenu PKCS7', n(b'#X509v3">' + tb64, b'#PKCS7">' + tb64), kl),
        ('r_bst_bez_encodingtype', 'BinarySecurityToken bez EncodingType',
         n(re.search(rb' EncodingType="[^"]+"', token).group(0), b''), kl),
        ('r_bst_url_safe', 'Base64 URL-safe abeceda', tok_text(tb64.replace(b'+', b'-').replace(b'/', b'_')), kl),
        ('r_bst_bez_paddingu', 'Base64 bez výplně =', tok_text(tb64.rstrip(b'=')) if tb64.endswith(b'=') else
         tok_text(tb64 + b'='), kl),
        ('r_bst_padding_uprostred', 'Base64 ze dvou částí s výplní uprostřed',
         tok_text(base64.b64encode(der[:100]) + base64.b64encode(der[100:])), kl),
        ('r_bst_nbsp', 'NBSP (&#160;) v Base64', tok_text(tb64[:40] + b'&#160;' + tb64[40:]), kl),
        ('r_bst_amp', 'znak & v Base64', tok_text(tb64[:40] + b'&amp;' + tb64[40:]), kl),
        ('r_bst_prazdny', 'prázdný BinarySecurityToken', tok_text(b''), kl),
        ('r_bst_jiny_certifikat', 'BinarySecurityToken = mezilehlá I.CA (jiný klíč)',
         tok_text(base64.b64encode(ica_der)), pd),

        # -------- atributy navíc
        ('r_attr_envelope_encodingstyle', 'soapenv:encodingStyle na Envelope',
         n(b'<soapenv:Envelope ', b'<soapenv:Envelope soapenv:encodingStyle="urn:x" '), st),
        ('r_attr_header', 'atribut na Header', n(b'<soapenv:Header>', b'<soapenv:Header a="1">'), st),
        ('r_attr_security_actor', 'soapenv:actor na Security', n(sec, sec.replace(b'>', b' soapenv:actor="x">')), st),
        ('r_attr_security_cizi', 'x:a na Security', n(sec, sec.replace(b'>', b' xmlns:x="urn:x" x:a="1">')), st),
        ('r_attr_bst', 'atribut navíc na BinarySecurityToken', n(b'<wsse:BinarySecurityToken ',
                                                                  b'<wsse:BinarySecurityToken a="1" '), kl),
        ('r_attr_signature', 'atribut na Signature', n(b'<Signature xmlns=', b'<Signature a="1" xmlns='), st),
        ('r_attr_signaturevalue', 'atribut na SignatureValue', n(b'<SignatureValue>', b'<SignatureValue a="1">'),
         st),
        ('r_attr_keyinfo', 'atribut na KeyInfo', n(b'<KeyInfo>', b'<KeyInfo a="1">'), kl),
        ('r_attr_str', 'atribut na SecurityTokenReference', n(b'<wsse:SecurityTokenReference ',
                                                               b'<wsse:SecurityTokenReference a="1" '), kl),
        ('r_attr_str_tokentype', 'wsse11:TokenType na SecurityTokenReference',
         n(b'<wsse:SecurityTokenReference ', b'<wsse:SecurityTokenReference xmlns:w11="urn:w11" w11:TokenType="x" '),
         kl),
        ('r_attr_strref', 'atribut na wsse:Reference', n(b'<wsse:Reference ', b'<wsse:Reference a="1" '), kl),
        ('r_attr_body', 'atribut na Body', n(b'<soapenv:Body ', b'<soapenv:Body a="1" '), st),
        ('r_attr_body_xml_lang', 'xml:lang na Body', n(b'<soapenv:Body ', b'<soapenv:Body xml:lang="cs" '), st),
        ('r_attr_body_cizi', 'x:a na Body', n(b'<soapenv:Body ', b'<soapenv:Body xmlns:x="urn:x" x:a="1" '), st),
        ('r_attr_odpoved_xml_lang', 'xml:lang v podepsaném podstromu', n(b'<eet:Odpoved>',
                                                                          b'<eet:Odpoved xml:lang="cs">'), cn),

        # -------- text, komentáře, CDATA, PI mimo profil
        ('r_text_v_obalce', 'text v Envelope', n(b'</soapenv:Header>', b'</soapenv:Header>x'), st),
        ('r_text_v_headeru', 'text v Header', n(b'<soapenv:Header>', b'<soapenv:Header>x'), st),
        ('r_text_v_security', 'text v Security', n(sec, sec + b'x'), st),
        ('r_text_v_signature', 'text v Signature', n(b'</SignatureValue>', b'</SignatureValue>x'), st),
        ('r_komentar_v_obalce', 'komentář v Envelope', n(b'</soapenv:Header>', b'</soapenv:Header><!--k-->'), st),
        ('r_komentar_v_headeru', 'komentář v Header', n(b'<soapenv:Header>', b'<soapenv:Header><!--k-->'), st),
        ('r_komentar_v_security', 'komentář v Security', n(sec, sec + b'<!--k-->'), st),
        ('r_pi_v_signature', 'PI v Signature', n(b'</SignatureValue>', b'</SignatureValue><?pi x?>'), st),
        ('r_komentar_v_keyinfo', 'komentář v KeyInfo', n(b'<KeyInfo>', b'<KeyInfo><!--k-->'), kl),
        ('r_komentar_v_str', 'komentář v SecurityTokenReference', n(strref, b'<!--k-->' + strref), kl),
        ('r_komentar_v_strref', 'komentář v wsse:Reference', n(strref, strref[:-2] + b'><!--k--></wsse:Reference>'),
         kl),
        ('r_komentar_v_bst', 'komentář v BinarySecurityToken', tok_text(tb64[:40] + b'<!--k-->' + tb64[40:]), kl),
        ('r_cdata_v_bst', 'Base64 tokenu v CDATA', tok_text(b'<![CDATA[' + tb64 + b']]>'), kl),
        ('r_cdata_v_signaturevalue', 'SignatureValue v CDATA', n(b'>' + sv64 + b'<', b'><![CDATA[' + sv64 + b']]><'),
         pd),

        # -------- DTD a dokument
        ('r_doctype', 'DOCTYPE bez entit', n(decl, decl + b'<!DOCTYPE soapenv:Envelope>\n'), st),
        ('r_doctype_entita', 'DOCTYPE s interní entitou', n(decl, decl + b'<!DOCTYPE x [<!ENTITY e "a">]>\n'), st),
        ('r_dva_koreny', 'druhý kořenový prvek', raw + b'<x/>', st),
        ('r_text_za_korenem', 'text za kořenem', raw + b'x', st),
    ]


def jen_neplatne_uri_ns(x):
    """lxml odmítne dokument jen kvůli neplatnému URI jmenného prostoru (libxml2 WAR_NS_URI)."""
    p = parser()
    try:
        etree.fromstring(x, p)
        return False
    except etree.XMLSyntaxError:
        # log parseru (ne e.error_log: ten může nést i chyby předchozích parsování)
        log = list(p.error_log)
        return len(log) > 0 and all(z.type_name == 'WAR_NS_URI' for z in log)


def mutace_nahodne(raw, pocet=POCET_NAHODNYCH, seminko=SEMINKO):
    """Náhodné bajtové mutace (smazání, vložení, záměna znaku z abecedy XML) se semínkem, změny v okně ±16 B.

    Záměrné rozdíly Kotlin × lxml, které do fuzzu nepatří (Kotlin je řeší jinde, viz OvereniOdpovediFsOkrajeTest):
    - XML deklarace: Kotlin dostává text dekódovaný transportem jako UTF-8 a deklaraci přeskočí jako PI (kódování
      z ní nečte), lxml ji vyhodnocuje (`encoding="UTF-"` odmítne) → pozice až od Envelope;
    - URI jmenného prostoru: Kotlin (MiniXml, exc-c14n) bere URI jako řetězec, lxml odmítne syntakticky neplatné URI
      (WAR_NS_URI) i v nepoužité deklaraci → takové mutace se přeskočí.
    85 % pozic mimo Base64 (token, SignatureValue, DigestValue), aby mutace zasahovaly strukturu."""
    rnd = random.Random(seminko)
    abeceda = b'<>&"\'=:;/ \n\t#x-'
    zacatek = raw.index(b'<soapenv:Envelope')
    base64_pozice = set()
    for m in re.finditer(rb'>([A-Za-z0-9+/=]{20,})<', raw):
        base64_pozice.update(range(m.start(1), m.end(1)))
    mimo = [p for p in range(zacatek, len(raw)) if p not in base64_pozice]
    uvnitr = sorted(base64_pozice)
    out = []
    while len(out) < pocet:
        i = len(out)
        b = bytearray(raw)
        stred = rnd.choice(mimo) if rnd.random() < 0.85 else rnd.choice(uvnitr)
        for _ in range(rnd.randint(1, 3)):
            # změny blízko sebe (okno ±16 B): záznam v souboru zůstane malý
            p = min(max(stred + rnd.randint(-16, 16), zacatek), len(b) - 1)
            op = rnd.randrange(3)
            if op == 0:
                del b[p]
            elif op == 1:
                b.insert(p, rnd.choice(abeceda))
            else:
                b[p] = rnd.choice(abeceda)
        if not jen_neplatne_uri_ns(bytes(b)):
            out.append((f'n{i:03d}', '', bytes(b), None))
    return out


def zmeny(a, b):
    """Změny a → b jako text `od:po:Base64(vložit)` oddělené `;` (pozice v a, vzestupně, nepřekrývají se)."""
    ops = difflib.SequenceMatcher(None, a, b, autojunk=False).get_opcodes()
    return ';'.join(f'{i1}:{i2}:{base64.b64encode(b[j1:j2]).decode()}' for tag, i1, i2, j1, j2 in ops if tag != 'equal')


def aplikuj(a, text):
    """Inverze [zmeny] (stejně jako Kotlin v OdpovediFsVektoryTest)."""
    out, pos = [], 0
    for z in text.split(';') if text else []:
        od, po, b64 = z.split(':')
        od, po = int(od), int(po)
        if od < pos or po < od or po > len(a):
            raise ValueError(f'změna {od}:{po} mimo pořadí nebo rozsah')
        out += [a[pos:od], base64.b64decode(b64, validate=True)]
        pos = po
    return b''.join(out + [a[pos:]])


def mutace(raw, ica):
    """MUTACE: (název, popis, změny, pg, produkce); pg/produkce = přesný výsledek Kotlinu u pojmenovaných (Python ho
    ověří v hrubém tvaru), u náhodných hrubý verdikt Pythonu."""
    out = []
    for nazev, popis, x, kotlin in mutace_pojmenovane(raw) + mutace_nahodne(raw):
        if kotlin is None:
            pg, pr = (verdikt(x, ica, p).split(':')[0] for p in ('PLAYGROUND', 'PRODUKCE'))
        else:
            pg, pr = kotlin, ('JINE_PROSTREDI' if kotlin == 'OVEREN' else kotlin)
        z = zmeny(raw, x)
        if aplikuj(raw, z) != x:
            raise SystemExit(f'{nazev}: změny nevratné')
        out.append((nazev, popis, z, pg, pr))
    return out


def generuj(koren_der):
    if hashlib.sha256(koren_der).hexdigest() != PIN_KOREN:
        raise SystemExit('--koren-ica: otisk nesedí s I.CA Root CA/RSA 05/2022 (docs/37 kap. 6.1)')
    ica = kotva_ica()
    raw, cas = odpoved_a()
    s = datetime.timedelta(seconds=1)

    kotva, kk = ca('TEST I.CA Public CA', datetime.datetime(2026, 1, 1, tzinfo=UTC),
                   datetime.datetime(2030, 1, 1, tzinfo=UTC))
    prosla, kp = ca('TEST CA prosla', datetime.datetime(2024, 1, 1, tzinfo=UTC),
                    datetime.datetime(2026, 6, 1, tzinfo=UTC))
    ski = kotva.extensions.get_extension_for_class(x509.SubjectKeyIdentifier).value.digest
    jina, kj = ca('TEST I.CA Public CA', datetime.datetime(2026, 1, 1, tzinfo=UTC),
                  datetime.datetime(2030, 1, 1, tzinfo=UTC), ski=ski)
    cizi, kc = ca('TEST cizi CA', datetime.datetime(2026, 1, 1, tzinfo=UTC), datetime.datetime(2030, 1, 1, tzinfo=UTC))

    PG, PR, JP, NZ = 'OVEREN', 'OVEREN', 'JINE_PROSTREDI', 'OVEREN_CN_NEZNAME'
    synt = [
        # nazev, popis, leaf(...), pg, produkce
        ('synt_pg', 'CN playground', dict(), PG, JP),
        ('synt_produkce', 'CN produkce', dict(cn=CN_PRODUKCE), JP, PR),
        ('synt_cn_nezname', 'neznámé CN', dict(cn='EET nove CN'), NZ, NZ),
        ('synt_sha256', 'vydavatel podepsal sha256WithRSA', dict(hash_alg=hashes.SHA256), PG, JP),
        ('synt_sha384', 'vydavatel podepsal sha384WithRSA', dict(hash_alg=hashes.SHA384), PG, JP),
        ('synt_pss', 'vydavatel podepsal RSASSA-PSS', dict(pss=True), 'NEOVEREN_VYDAVATEL', 'NEOVEREN_VYDAVATEL'),
        ('synt_o_bmp', 'O jako BMPString', dict(o_typ=_ASN1Type.BMPString), PG, JP),
        ('synt_jine_o', 'jiné O', dict(o='Financni sprava'), 'NEOVEREN_SUBJEKT', 'NEOVEREN_SUBJEKT'),
        ('synt_jine_ic', 'jiný organizationIdentifier', dict(ic='NTRCZ-72080044'), 'NEOVEREN_SUBJEKT',
         'NEOVEREN_SUBJEKT'),
        ('synt_bez_ic', 'bez organizationIdentifier', dict(ic=None), 'NEOVEREN_SUBJEKT', 'NEOVEREN_SUBJEKT'),
        ('synt_bez_oid', 'bez OID politiky GFŘ', dict(politika=False), 'NEOVEREN_SUBJEKT', 'NEOVEREN_SUBJEKT'),
        ('synt_ku_bez_ds', 'keyUsage bez digitalSignature', dict(ku_ds=False), 'NEOVEREN_CERTIFIKAT',
         'NEOVEREN_CERTIFIKAT'),
        ('synt_ca_true', 'basicConstraints cA=true', dict(je_ca=True), 'NEOVEREN_CERTIFIKAT', 'NEOVEREN_CERTIFIKAT'),
        ('synt_kriticke_nezname', 'neznámé kritické rozšíření', dict(nezname=True), 'NEOVEREN_CERTIFIKAT',
         'NEOVEREN_CERTIFIKAT'),
        ('synt_rsa_1024', 'RSA 1024', dict(bitu=1024), 'NEOVEREN_CERTIFIKAT', 'NEOVEREN_CERTIFIKAT'),
        ('synt_plat_do_rovno', 'notAfter = dat_prij (mez včetně)', dict(do=cas), PG, JP),
        ('synt_plat_od_rovno', 'notBefore = dat_prij (mez včetně)', dict(od=cas), PG, JP),
        ('synt_prosly', 'notAfter = dat_prij − 1 s', dict(do=cas - s), 'NEOVEREN_PLATNOST', 'NEOVEREN_PLATNOST'),
        ('synt_budouci', 'notBefore = dat_prij + 1 s', dict(od=cas + s), 'NEOVEREN_PLATNOST', 'NEOVEREN_PLATNOST'),
        ('synt_self_signed_gfr', 'self-signed s O, IČ a OID GFŘ', dict(self_signed=True), 'NEOVEREN_VYDAVATEL',
         'NEOVEREN_VYDAVATEL'),
    ]
    vektory = []
    for nazev, popis, kw, pg, pr in synt:
        c, k = leaf(kotva, kk, cas, **kw)
        vektory.append((nazev, popis, 'TEST', pg, pr, True, None, podepis(raw, k, c)))
    c, k = leaf(jina, kj, cas)
    vektory.append(('synt_jina_ca_stejne_jmeno', 'vydavatel se jménem a SKI kotvy, jiný klíč', 'TEST',
                    'NEOVEREN_VYDAVATEL', 'NEOVEREN_VYDAVATEL', True, None, podepis(raw, k, c)))
    c, k = leaf(cizi, kc, cas)
    vektory.append(('synt_cizi_vydavatel', 'vydavatel mimo kotvy', 'TEST', 'NEOVEREN_VYDAVATEL',
                    'NEOVEREN_VYDAVATEL', True, None, podepis(raw, k, c)))
    c, k = leaf(prosla, kp, cas)
    vektory.append(('synt_kotva_prosla', 'kotva neplatí k dat_prij', 'TEST', 'NEOVEREN_PLATNOST',
                    'NEOVEREN_PLATNOST', True, None, podepis(raw, k, c)))
    for nazev, popis, uprav, h, prefixy, ocek, jdk in profil_upravy(raw):
        c, k = leaf(kotva, kk, cas)
        vektory.append((nazev, popis, 'TEST', ocek, ocek, jdk, None, podepis(raw, k, c, uprav, h, prefixy)))

    # -------- více kotev, meze platnosti kotvy, vydavatel s řídicími znaky (docs/37 kap. 6.1, 6.3, 6.6)
    rok = datetime.timedelta(days=365)
    kotva2, kk2 = ca('TEST I.CA Public CA', datetime.datetime(2026, 1, 1, tzinfo=UTC),
                     datetime.datetime(2030, 1, 1, tzinfo=UTC))
    kotva_do, kkd = ca('TEST CA notAfter = dat_prij', cas - rok, cas)
    kotva_do_m, kkdm = ca('TEST CA notAfter = dat_prij - 1 s', cas - rok, cas - s)
    kotva_od, kko = ca('TEST CA notBefore = dat_prij', cas, cas + 3 * rok)
    kotva_od_p, kkop = ca('TEST CA notBefore = dat_prij + 1 s', cas + s, cas + 3 * rok)
    ridici, kr = ca(CN_VYDAVATELE_RIDICI, datetime.datetime(2026, 1, 1, tzinfo=UTC),
                    datetime.datetime(2030, 1, 1, tzinfo=UTC))
    for nazev, popis, (c, k), pg, pr in [
        ('synt_druha_kotva_stejne_jmeno', 'vydavatel = třetí testovací kotva se jménem první, jiný klíč a SKI',
         leaf(kotva2, kk2, cas), PG, JP),
        ('synt_kotva_do_rovno', 'kotva notAfter = dat_prij (mez včetně)', leaf(kotva_do, kkd, cas), PG, JP),
        ('synt_kotva_do_minus', 'kotva notAfter = dat_prij − 1 s', leaf(kotva_do_m, kkdm, cas), 'NEOVEREN_PLATNOST',
         'NEOVEREN_PLATNOST'),
        ('synt_kotva_od_rovno', 'kotva notBefore = dat_prij (mez včetně)', leaf(kotva_od, kko, cas), PG, JP),
        ('synt_kotva_od_plus', 'kotva notBefore = dat_prij + 1 s', leaf(kotva_od_p, kkop, cas), 'NEOVEREN_PLATNOST',
         'NEOVEREN_PLATNOST'),
        ('synt_vydavatel_ridici_znaky', 'vydavatel mimo kotvy, CN s řídicími a bidi znaky (detail očištěný, ≤ 120)',
         leaf(ridici, kr, cas), 'NEOVEREN_VYDAVATEL', 'NEOVEREN_VYDAVATEL'),
    ]:
        vektory.append((nazev, popis, 'TEST', pg, pr, True, None, podepis_surove(raw, k, der_certifikatu(c))))

    # -------- CN (docs/37 kap. 6.4: prostředí jen podle přesného CN, jinak neznámé)
    def subjekt(*cn):
        return x509.Name([x509.NameAttribute(NameOID.COMMON_NAME, h, _type=t) for h, t in cn] +
                         list(jmeno('x'))[1:])

    u8, pr_s, bmp = _ASN1Type.UTF8String, _ASN1Type.PrintableString, _ASN1Type.BMPString
    for nazev, popis, sub, pg, pr in [
        ('synt_dve_cn', 'dvě CN (playground a produkce) → neznámé', subjekt((CN_PG, u8), (CN_PRODUKCE, u8)), NZ, NZ),
        ('synt_cn_velka_mala', 'CN playground velkými písmeny → neznámé', subjekt((CN_PG.upper(), u8)), NZ, NZ),
        ('synt_cn_printable_produkce', 'CN produkce jako PrintableString', subjekt((CN_PRODUKCE, pr_s)), JP, PR),
        ('synt_cn_bmp', 'CN playground jako BMPString (docs/31: CN jen UTF8String/PrintableString → vadný DER)',
         subjekt((CN_PG, bmp)), 'NEOVEREN_CERTIFIKAT', 'NEOVEREN_CERTIFIKAT'),
        ('synt_given_name', 'subjekt s givenName (fyzická osoba, bz N2)',
         x509.Name(list(jmeno(CN_PG)) + [x509.NameAttribute(NameOID.GIVEN_NAME, 'Jan')]),
         'NEOVEREN_SUBJEKT', 'NEOVEREN_SUBJEKT'),
        ('synt_surname', 'subjekt se surname (fyzická osoba, bz N2)',
         x509.Name(list(jmeno(CN_PG)) + [x509.NameAttribute(NameOID.SURNAME, 'Novak')]),
         'NEOVEREN_SUBJEKT', 'NEOVEREN_SUBJEKT'),
        ('synt_pseudonym', 'subjekt s pseudonym (bz N2)',
         x509.Name(list(jmeno(CN_PG)) + [x509.NameAttribute(NameOID.PSEUDONYM, 'X')]),
         'NEOVEREN_SUBJEKT', 'NEOVEREN_SUBJEKT'),
    ]:
        c, k = leaf(kotva, kk, cas, subjekt=sub)
        vektory.append((nazev, popis, 'TEST', pg, pr, True, None, podepis_surove(raw, k, der_certifikatu(c))))

    # -------- parametry AlgorithmIdentifier podpisu vydavatele (RFC 4055: NULL, smí chybět)
    for nazev, popis, vnitrni, vnejsi, pg, pr, jdk in [
        ('synt_alg_param_null', 'parametry podpisu vydavatele NULL (jako I.CA)', b'\x05\x00', b'\x05\x00', PG, JP,
         True),
        ('synt_alg_param_chybi', 'parametry podpisu vydavatele chybí', b'', b'', PG, JP, True),
        ('synt_alg_param_jine', 'parametry podpisu vydavatele prázdná SEQUENCE', b'\x30\x00', b'\x30\x00',
         'NEOVEREN_VYDAVATEL', 'NEOVEREN_VYDAVATEL', True),
        ('synt_alg_param_nesoulad', 'vnitřní AlgorithmIdentifier s NULL, vnější bez parametrů (vadný DER)',
         b'\x05\x00', b'', 'NEOVEREN_CERTIFIKAT', 'NEOVEREN_CERTIFIKAT', False),
    ]:
        c, k = leaf(kotva, kk, cas)
        d = preparametruj(der_certifikatu(c), kk, hashes.SHA512, vnitrni, vnejsi)
        vektory.append((nazev, popis, 'TEST', pg, pr, jdk, None, podepis_surove(raw, k, d)))

    # -------- jiné podepsané Body: čas dat_prij k mezím platnosti (R8, SEČ/SELČ), see what is signed
    dp = b'dat_prij="2026-12-16T15:18:09+01:00"'
    for nazev, popis, kw, nahrady, pg, pr in [
        ('synt_body_selc_na_notafter', 'dat_prij v +02:00, týž okamžik = notAfter', dict(do=cas),
         [(dp, b'dat_prij="2026-12-16T16:18:09+02:00"')], PG, JP),
        ('synt_body_selc_po_notafter', 'dat_prij v +02:00 = notAfter + 1 s', dict(do=cas),
         [(dp, b'dat_prij="2026-12-16T16:18:10+02:00"')], 'NEOVEREN_PLATNOST', 'NEOVEREN_PLATNOST'),
        ('synt_body_utc_na_notbefore', 'dat_prij se zónou Z = notBefore', dict(od=cas),
         [(dp, b'dat_prij="2026-12-16T14:18:09Z"')], PG, JP),
        ('synt_body_utc_pred_notbefore', 'dat_prij se zónou Z = notBefore − 1 s', dict(od=cas),
         [(dp, b'dat_prij="2026-12-16T14:18:08Z"')], 'NEOVEREN_PLATNOST', 'NEOVEREN_PLATNOST'),
        ('synt_body_zlomek_na_notafter', 'dat_prij notAfter + 0,999 s: zlomek se zahodí (celé sekundy)',
         dict(do=cas), [(dp, b'dat_prij="2026-12-16T15:18:09.999+01:00"')], PG, JP),
        ('synt_body_letni_cas', 'dat_prij v letním čase (+02:00) uvnitř platnosti', dict(),
         [(dp, b'dat_prij="2026-07-01T12:00:00+02:00"')], PG, JP),
        ('synt_body_dat_prij_chybi', 'podepsané Body bez dat_prij', dict(), [(b' ' + dp, b'')],
         'NEOVEREN_STRUKTURA', 'NEOVEREN_STRUKTURA'),
        ('synt_body_dat_prij_bez_zony', 'dat_prij bez časové zóny', dict(),
         [(dp, b'dat_prij="2026-12-16T15:18:09"')], 'NEOVEREN_STRUKTURA', 'NEOVEREN_STRUKTURA'),
        ('synt_body_dat_prij_2100', 'dat_prij 2100-01-01T00:00Z (mimo věrohodný rozsah)', dict(),
         [(dp, b'dat_prij="2100-01-01T01:00:00+01:00"')], 'NEOVEREN_STRUKTURA', 'NEOVEREN_STRUKTURA'),
        ('synt_body_chyba', 'podepsané Body s Chyba (kód 0) místo Potvrzeni', dict(),
         [(re.search(rb'<eet:Potvrzeni [^>]*/>', raw).group(0), b'<eet:Chyba kod="0" test="true">OK</eet:Chyba>')],
         'NEOVEREN_STRUKTURA', 'NEOVEREN_STRUKTURA'),
        ('synt_body_dve_potvrzeni', 'podepsané Body se dvěma Potvrzeni', dict(),
         [(b'</eet:Odpoved>', re.search(rb'<eet:Potvrzeni [^>]*/>', raw).group(0) + b'</eet:Odpoved>')],
         'NEOVEREN_STRUKTURA', 'NEOVEREN_STRUKTURA'),
        ('synt_body_bez_test', 'podepsané Body bez atributu test (test = false)', dict(), [(b' test="true"', b'')],
         PG, JP),
        ('synt_body_uuid_chybi', 'podepsané Body bez uuid_zpravy (uuid povinné, op 2)', dict(),
         [(re.search(rb' uuid_zpravy="[^"]+"', raw).group(0), b'')], 'NEOVEREN_STRUKTURA', 'NEOVEREN_STRUKTURA'),
    ]:
        c, k = leaf(kotva, kk, cas, **kw)
        vektory.append((nazev, popis, 'TEST', pg, pr, True, None,
                        podepis_surove(raw, k, der_certifikatu(c), nahrady)))

    for nazev, popis, x, ocek in xsw(raw):
        vektory.append((nazev, popis, 'ICA', ocek, ocek, True, None, x))
    for cesta in sorted(glob.glob(os.path.join(ADR_ODPOVEDI, '*.xml'))):
        nazev = os.path.splitext(os.path.basename(cesta))[0]
        podepsana = b'<Signature' in open(cesta, 'rb').read()
        pg, pr = ('OVEREN', 'JINE_PROSTREDI') if podepsana else ('NEOVEREN_CHYBI', 'NEOVEREN_CHYBI')
        vektory.append((nazev, 'skutečná odpověď PG (krok 0)', 'ICA', pg, pr, podepsana, nazev, None))

    # -------- obnovená kotva: dvě kotvy se stejným subjektem, klíčem a SKI; první (stará) k dat_prij neplatí (ke D3)
    obnovena_stara, kob = ca('TEST CA obnovena', datetime.datetime(2024, 1, 1, tzinfo=UTC),
                             datetime.datetime(2026, 6, 1, tzinfo=UTC))
    obnovena_nova, _ = ca('TEST CA obnovena', datetime.datetime(2026, 5, 1, tzinfo=UTC),
                          datetime.datetime(2030, 1, 1, tzinfo=UTC), klic=kob)
    c, k = leaf(obnovena_nova, kob, cas)
    vektory.append(('synt_kotva_obnovena', 'stará kotva (neplatí k dat_prij) před obnovenou se stejným klíčem',
                    'TEST', PG, JP, True, None, podepis_surove(raw, k, der_certifikatu(c))))

    test_kotvy = [kotva, prosla, kotva2, kotva_do, kotva_do_m, kotva_od, kotva_od_p, obnovena_stara, obnovena_nova]
    muts = mutace(raw, [ica])
    kontrola_vektoru(vektory, [ica], test_kotvy)
    kontrola_mutaci(muts, raw, [ica])
    return vystup(vektory, test_kotvy, koren_der, cas, muts, hashlib.sha256(raw).hexdigest())


def kontrola_mutaci(muts, raw, ica):
    """Python (přísně) = hrubý tvar očekávání každé mutace v obou prostředích."""
    chyby = []
    for nazev, _popis, z, pg, pr in muts:
        x = aplikuj(raw, z)
        for prostredi, ocek in (('PLAYGROUND', pg), ('PRODUKCE', pr)):
            v = verdikt(x, ica, prostredi)
            if v.split(':')[0] != hruby(ocek):
                chyby.append(f'{nazev} {prostredi}: Python {v} × očekávání {ocek}')
    if chyby:
        raise SystemExit('NESHODA MUTACÍ:\n  ' + '\n  '.join(chyby))


def kontrola_vektoru(vektory, ica, test_kotvy):
    """Python (přísně) = hrubý tvar očekávání v obou prostředích; žádné EIČ."""
    chyby = []
    for nazev, _popis, kotvy, pg, pr, _jdk, zdroj, raw in vektory:
        if raw is None:
            raw = open(os.path.join(ADR_ODPOVEDI, zdroj + '.xml'), 'rb').read()
        if RE_EIC.search(raw):
            chyby.append(f'{nazev}: obsahuje EIČ')
        k = ica if kotvy == 'ICA' else test_kotvy
        for prostredi, ocek in (('PLAYGROUND', pg), ('PRODUKCE', pr)):
            v = verdikt(raw, k, prostredi)
            if (v.split(':')[0]) != hruby(ocek):
                chyby.append(f'{nazev} {prostredi}: Python {v} × očekávání {ocek}')
    if chyby:
        raise SystemExit('NESHODA:\n  ' + '\n  '.join(chyby))


def kt_text(s):
    return '"' + s.replace('\\', '\\\\').replace('"', '\\"').replace('$', '\\$') + '"'


def vystup(vektory, test_kotvy, koren_der, cas, muts, zaklad_sha):
    r = []
    p = r.append
    p('// Vygenerováno: .venv/bin/python tools/eet-verify/gen_xsw_vectors.py (docs/37 kap. 10.2). Ručně neupravovat;')
    p('// očekávání ověří Python: gen_xsw_vectors.py --kontrola <tento soubor>, Kotlin: OdpovediFsVektoryTest.')
    p('package cz.ok3nko.eet.xml')
    p('')
    p('/**')
    p(' * Vektory ověření podpisu odpovědi FS (docs/37 kap. 10.2), všechny odvozené z pravé odpovědi PG `a_prijato`')
    p(' * (Body beze změny): XSW s podpisem FS, syntetické certifikáty od [TEST_KOTVY] a profil mimo krok 0.')
    p(' */')
    p('internal object OdpovediFsVektory {')
    p('')
    p('    /**')
    p('     * [kotvy] `ICA` = `KotvyFs.VYCHOZI`, `TEST` = [TEST_KOTVY]; [pg], [produkce] = očekávaný výsledek v prostředí:')
    p('     * `OVEREN`, `OVEREN_CN_NEZNAME`, `JINE_PROSTREDI` nebo `NEOVEREN_<DuvodNeovereni>`. [jdkPlatny] = JDK')
    p('     * `DOMValidateContext` podpis přijme (kryptograficky platný). [zdroj] = název v `C14nVektory.ODPOVEDI`')
    p('     * (pak [b64] null), jinak [b64] = surové tělo.')
    p('     */')
    p('    class Vektor(')
    p('        val nazev: String,')
    p('        val popis: String,')
    p('        val kotvy: String,')
    p('        val pg: String,')
    p('        val produkce: String,')
    p('        val jdkPlatny: Boolean,')
    p('        val zdroj: String?,')
    p('        val b64: String?,')
    p('    )')
    p('')
    p(f'    /** `dat_prij` odpovědi `a_prijato` ({cas.isoformat()}), s od epochy. */')
    p(f'    const val DAT_PRIJ_A: Long = {int(cas.timestamp())}L')
    p('')
    p('    /**')
    p('     * Syntetické kotvy (DER, Base64): platná, prošlá k [DAT_PRIJ_A], druhá se jménem první, meze platnosti')
    p('     * k [DAT_PRIJ_A] (notAfter =, −1 s, notBefore =, +1 s), obnovená kotva (stará neplatná, pak nová se stejným')
    p('     * klíčem); klíče zanikly s generátorem.')
    p('     */')
    p('    val TEST_KOTVY: List<String> = listOf(')
    for c in test_kotvy:
        p(kt_argument('der', base64.b64encode(c.public_bytes(serialization.Encoding.DER)).decode(), sirka=96,
                      odsazeni=8).replace('der = ', '', 1))
    p('    )')
    p('')
    p(f'    /** `I.CA Root CA/RSA 05/2022` (DER, Base64), SHA-256 {PIN_KOREN[:16]}…; jen testy (docs/37 kap. 6.1). */')
    p(kt_argument('const val KOREN_ICA_05_2022: String', base64.b64encode(koren_der).decode(), sirka=72,
                  odsazeni=4).rstrip(','))
    p('')
    p('    val VEKTORY: List<Vektor> = listOf(')
    for nazev, popis, kotvy, pg, pr, jdk, zdroj, raw in vektory:
        p('        Vektor(')
        p(f'            nazev = "{nazev}",')
        p(f'            popis = {kt_text(popis)},')
        p(f'            kotvy = "{kotvy}",')
        p(f'            pg = "{pg}",')
        p(f'            produkce = "{pr}",')
        p(f'            jdkPlatny = {"true" if jdk else "false"},')
        p(f'            zdroj = {kt_text(zdroj) if zdroj else "null"},')
        p(kt_argument('b64', base64.b64encode(raw).decode() if raw is not None else None, sirka=96))
        p('        ),')
    p('    )')
    p('')
    p('    /**')
    p('     * Mutace odpovědi [ZAKLAD_MUTACI] (podpis FS beze změny). [zmeny] = `od:po:Base64` oddělené `;`: úsek základu')
    p('     * [od, po) se nahradí dekódovaným Base64 (pozice v základu, vzestupně). [pg], [produkce] = očekávaný')
    p('     * výsledek s `KotvyFs.VYCHOZI`: přesně (`NEOVEREN_<důvod>`) u pojmenovaných, hrubě (`NEOVEREN`) u náhodných')
    p('     * `nNNN` – tam je to verdikt nezávislého Pythonu.')
    p('     */')
    p('    class Mutace(val nazev: String, val popis: String, val zmeny: String, val pg: String, val produkce: String)')
    p('')
    p('    /** Základ mutací: název v `C14nVektory.ODPOVEDI` a SHA-256 jeho bajtů. */')
    p('    const val ZAKLAD_MUTACI: String = "a_prijato"')
    p(f'    const val ZAKLAD_MUTACI_SHA256: String = "{zaklad_sha}"')
    p('')
    p(f'    /** Semínko náhodných mutací (`gen_xsw_vectors.py`, {POCET_NAHODNYCH} mutací). */')
    p(f'    const val SEMINKO: Int = {SEMINKO}')
    p('')
    p('    val MUTACE: List<Mutace> = listOf(')
    for nazev, popis, z, pg, pr in muts:
        radek = f'        Mutace("{nazev}", {kt_text(popis)}, "{z}", "{pg}", "{pr}"),'
        if len(radek) <= 120:
            p(radek)
            continue
        p('        Mutace(')
        p(f'            nazev = "{nazev}",')
        p(f'            popis = {kt_text(popis)},')
        p(kt_argument('zmeny', z, sirka=90))
        p(f'            pg = "{pg}",')
        p(f'            produkce = "{pr}",')
        p('        ),')
    p('    )')
    p('}')
    dlouhe = [x for x in '\n'.join(r).split('\n') if len(x) > 120]
    if dlouhe:
        raise SystemExit('řádky > 120 znaků (zkrátit popis):\n  ' + '\n  '.join(dlouhe))
    return '\n'.join(r) + '\n'


# ---------------------------------------------------------------- kontrola commitnutého souboru

def nacti_kt(cesta):
    text = open(cesta, encoding='utf-8').read()

    def retezce(s):
        return ''.join(re.findall(r'"((?:[^"\\]|\\.)*)"', s))

    kotvy_blok = re.search(r'val TEST_KOTVY: List<String> = listOf\((.*?)\n    \)', text, re.S).group(1)
    test_kotvy = [x509.load_der_x509_certificate(base64.b64decode(retezce(b)))
                  for b in re.split(r',\n', kotvy_blok) if '"' in b]
    koren = base64.b64decode(retezce(re.search(r'const val KOREN_ICA_05_2022: String = (.*?)\n\n', text,
                                               re.S).group(1)))
    vektory = []
    for blok in re.findall(r'        Vektor\((.*?)\n        \),', text, re.S):
        pole = {}
        for jmeno_pole in ('nazev', 'popis', 'kotvy', 'pg', 'produkce', 'zdroj'):
            m = re.search(rf'\n            {jmeno_pole} = (null|"(?:[^"\\]|\\.)*"),', blok)
            pole[jmeno_pole] = None if m.group(1) == 'null' else retezce(m.group(1))
        pole['jdk'] = re.search(r'jdkPlatny = (true|false)', blok).group(1) == 'true'
        m = re.search(r'\n            b64 = (null|(?:"[^"]*"(?: \+\s*)?)+),', blok, re.S)
        pole['raw'] = None if m.group(1) == 'null' else base64.b64decode(retezce(m.group(1)), validate=True)
        vektory.append((pole['nazev'], pole['popis'], pole['kotvy'], pole['pg'], pole['produkce'], pole['jdk'],
                        pole['zdroj'], pole['raw']))
    zaklad_sha = re.search(r'const val ZAKLAD_MUTACI_SHA256: String = "([0-9a-f]{64})"', text).group(1)
    def text_literalu(literal):
        return re.sub(r'\\(.)', r'\1', retezce(literal))  # jen escapy kt_text: \\ \" \$

    lit = r'("(?:[^"\\]|\\.)*")'
    muts = []
    blok_mutaci = text[text.index('    val MUTACE: List<Mutace> = listOf('):]
    for m in re.finditer(rf'        Mutace\({lit}, {lit}, {lit}, {lit}, {lit}\),\n|        Mutace\(\n(.*?)\n        \),\n',
                         blok_mutaci, re.S):
        if m.group(6) is None:
            muts.append(tuple(text_literalu(m.group(i)) for i in range(1, 6)))
            continue
        blok = '\n' + m.group(6)
        pole = {j: text_literalu(re.search(rf'\n            {j} = {lit},', blok).group(1))
                for j in ('nazev', 'popis', 'pg', 'produkce')}
        pole['zmeny'] = retezce(re.search(r'\n            zmeny = ((?:"[^"]*"(?: \+\s*)?)+),', blok, re.S).group(1))
        muts.append((pole['nazev'], pole['popis'], pole['zmeny'], pole['pg'], pole['produkce']))
    return vektory, test_kotvy, koren, muts, zaklad_sha


def kontrola(cesta):
    try:
        vektory, test_kotvy, koren, muts, zaklad_sha = nacti_kt(cesta)
    except (OSError, AttributeError, ValueError) as e:
        print(f'nelze načíst {cesta}: {e!r}', file=sys.stderr)
        return 2
    if hashlib.sha256(koren).hexdigest() != PIN_KOREN:
        print('KOREN_ICA_05_2022: otisk nesedí', file=sys.stderr)
        return 1
    ica = kotva_ica()
    if ica.issuer.public_bytes() != x509.load_der_x509_certificate(koren).subject.public_bytes():
        print('mezilehlá nevydaná kořenem 05/2022', file=sys.stderr)
        return 1
    ica.verify_directly_issued_by(x509.load_der_x509_certificate(koren))
    raw, _cas = odpoved_a()
    if hashlib.sha256(raw).hexdigest() != zaklad_sha:
        print('ZAKLAD_MUTACI_SHA256: nesedí s vektory/odpovedi-pg/a_prijato.xml', file=sys.stderr)
        return 1
    # mutace jsou deterministické: soubor = generátor (stejné změny, očekávání i pořadí)
    if mutace(raw, [ica]) != muts:
        print('MUTACE: soubor neodpovídá generátoru (znovu vygenerovat)', file=sys.stderr)
        return 1
    try:
        kontrola_vektoru(vektory, [ica], test_kotvy)
        kontrola_mutaci(muts, raw, [ica])
    except SystemExit as e:
        print(e, file=sys.stderr)
        return 1
    print(f'OK: {len(vektory)} vektorů a {len(muts)} mutací, Python = očekávání v obou prostředích; piny kotev '
          f'v pořádku')
    return 0


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument('--koren-ica', metavar='DER', help='DER I.CA Root CA/RSA 05/2022 (generování)')
    ap.add_argument('--vystup', metavar='SOUBOR_KT', default=VYSTUP, help=f'výstup (výchozí {VYSTUP})')
    ap.add_argument('--kontrola', metavar='SOUBOR_KT', help='ověřit vygenerovaný soubor')
    a = ap.parse_args()
    if a.kontrola:
        return kontrola(a.kontrola)
    if not a.koren_ica:
        ap.print_usage()
        return 2
    text = generuj(open(a.koren_ica, 'rb').read())
    os.makedirs(os.path.dirname(a.vystup), exist_ok=True)
    with open(a.vystup, 'w', encoding='utf-8', newline='\n') as f:
        f.write(text)
    print(f'zapsáno {a.vystup}')
    return 0


if __name__ == '__main__':
    sys.exit(main())
