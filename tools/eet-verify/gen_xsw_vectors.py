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
  Skutečné odpovědi PG (`vektory/odpovedi-pg`) jsou ve výstupu jen odkazem (`zdroj`), bajty má `C14nVektory`.

Klíče syntetických certifikátů jsou efemérní (nikam se neukládají), výstup proto není deterministický.

`--kontrola`: pro každý vektor nezávislé přísné ověření (lxml exc-c14n, cryptography) v obou prostředích = hrubý
tvar očekávání v souboru (OVEREN, OVEREN_CN_NEZNAME, JINE_PROSTREDI, NEOVEREN); tatáž očekávání (přesně, s důvodem)
ověřuje Kotlin (`OdpovediFsVektoryTest`) – tím Kotlin = Python na všech vektorech (docs/37 kap. 10.2). Dále piny
kotev a žádné EIČ. Kód 0 = shoda, 1 = rozdíl, 2 = chyba použití.
"""
import argparse
import base64
import copy
import datetime
import glob
import hashlib
import os
import re
import sys

from cryptography import x509
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import padding, rsa
from cryptography.x509.name import _ASN1Type
from cryptography.x509.oid import ExtendedKeyUsageOID, ExtensionOID, NameOID, SignatureAlgorithmOID
from lxml import etree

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
    try:
        leaf.public_key().verify(podpis, c14n(si), padding.PKCS1v15(), hashes.SHA256())
    except Exception:  # noqa: BLE001 – jakákoli chyba = neplatný podpis
        ne('podpis SignedInfo')

    # see what is signed: hodnoty z kanonických bajtů Body
    b = etree.fromstring(kan_body, parser())
    odp = [x for x in b if isinstance(x.tag, str)]
    if len(odp) != 1 or etree.QName(odp[0]).localname != 'Odpoved':
        ne('Odpoved')
    hl = [x for x in odp[0] if isinstance(x.tag, str) and etree.QName(x).localname == 'Hlavicka']
    po = [x for x in odp[0] if isinstance(x.tag, str) and etree.QName(x).localname == 'Potvrzeni']
    if len(hl) != 1 or len(po) != 1 or not hl[0].get('dat_prij') or not po[0].get('pok'):
        ne('Potvrzeni')
    cas = datetime.datetime.fromisoformat(hl[0].get('dat_prij')).astimezone(UTC)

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
    kotva = kandidati[0]
    if leaf.signature_algorithm_oid not in PODPIS_VYDAVATELE:
        ne('algoritmus vydavatele')
    try:
        kotva.public_key().verify(leaf.signature, leaf.tbs_certificate_bytes, padding.PKCS1v15(),
                                  leaf.signature_hash_algorithm)
    except Exception:  # noqa: BLE001
        ne('podpis vydavatele')
    for c in (kotva, leaf):
        if not c.not_valid_before_utc <= cas <= c.not_valid_after_utc:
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
    subjekt = x509.Name([x509.NameAttribute(NameOID.COMMON_NAME, cn), x509.NameAttribute(NameOID.COUNTRY_NAME, 'CZ'),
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
         od=None, do=None, self_signed=False):
    klic = rsa.generate_private_key(public_exponent=65537, key_size=bitu)
    subjekt = jmeno(cn, o, ic, o_typ)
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
    for nazev, popis, x, ocek in xsw(raw):
        vektory.append((nazev, popis, 'ICA', ocek, ocek, True, None, x))
    for cesta in sorted(glob.glob(os.path.join(ADR_ODPOVEDI, '*.xml'))):
        nazev = os.path.splitext(os.path.basename(cesta))[0]
        podepsana = b'<Signature' in open(cesta, 'rb').read()
        pg, pr = ('OVEREN', 'JINE_PROSTREDI') if podepsana else ('NEOVEREN_CHYBI', 'NEOVEREN_CHYBI')
        vektory.append((nazev, 'skutečná odpověď PG (krok 0)', 'ICA', pg, pr, podepsana, nazev, None))

    test_kotvy = [kotva, prosla]
    kontrola_vektoru(vektory, [ica], test_kotvy)
    return vystup(vektory, test_kotvy, koren_der, cas)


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


def vystup(vektory, test_kotvy, koren_der, cas):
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
    p('    /** Syntetické kotvy (DER, Base64): platná a prošlá k [DAT_PRIJ_A]; klíče zanikly s generátorem. */')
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
    p('}')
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
    return vektory, test_kotvy, koren


def kontrola(cesta):
    try:
        vektory, test_kotvy, koren = nacti_kt(cesta)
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
    try:
        kontrola_vektoru(vektory, [ica], test_kotvy)
    except SystemExit as e:
        print(e, file=sys.stderr)
        return 1
    print(f'OK: {len(vektory)} vektorů, Python = očekávání v obou prostředích; piny kotev v pořádku')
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
