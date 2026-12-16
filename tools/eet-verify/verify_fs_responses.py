"""Nezávislá analýza a ověření podpisu odpovědí FS (docs/37 kap. 3, krok 0).

Použití:
    .venv/bin/python tools/eet-verify/verify_fs_responses.py <adresář odpovědí> [--kotvy <adresář CA>]
    .venv/bin/python tools/eet-verify/verify_fs_responses.py --samotest

Pro každý soubor `*.xml` v adresáři (surové tělo HTTP odpovědi, např. z `ZachyceniOdpovediFsIT`
do `eet/build/eet-verify/odpovedi/`) vypíše profil P1–P14 a nezávisle ověří podpis:
exc-c14n podle `InclusiveNamespaces` z dokumentu (lxml/libxml2), digest a RSA podle algoritmů v dokumentu,
certifikát z `KeyInfo` (`BinarySecurityToken` přes `SecurityTokenReference`, nebo `X509Data`).
S `--kotvy` (DER/PEM soubory CA, rekurzivně) ověří i podpis leaf vydavatelem a vydavatele kořenem.

Kód návratu: 0 = všechny podepsané odpovědi ověřeny (a s `--kotvy` i řetězec), 1 = něco selhalo,
2 = chyba použití. Nepodepsané odpovědi a ne-XML (např. stránka WAF) se jen popíšou.
"""
import argparse
import base64
import datetime
import glob
import hashlib
import os
import re
import sys
import tempfile

from lxml import etree
from cryptography import x509
from cryptography.x509.oid import ExtensionOID, NameOID
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import padding, rsa

NS_SOAP = 'http://schemas.xmlsoap.org/soap/envelope/'
NS_V4 = 'http://fs.gov.cz/eet/schema/v4'
NS_DS = 'http://www.w3.org/2000/09/xmldsig#'
NS_EC = 'http://www.w3.org/2001/10/xml-exc-c14n#'
NS_WSSE = 'http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-secext-1.0.xsd'
NS_WSU = 'http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-utility-1.0.xsd'
VT_X509V3 = 'http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-x509-token-profile-1.0#X509v3'
ENC_B64 = 'http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-soap-message-security-1.0#Base64Binary'

# algoritmus → (exclusive, with_comments)
ALG_C14N = {
    'http://www.w3.org/2001/10/xml-exc-c14n#': (True, False),
    'http://www.w3.org/2001/10/xml-exc-c14n#WithComments': (True, True),
    'http://www.w3.org/TR/2001/REC-xml-c14n-20010315': (False, False),
    'http://www.w3.org/TR/2001/REC-xml-c14n-20010315#WithComments': (False, True),
}
ALG_SIG = {
    'http://www.w3.org/2001/04/xmldsig-more#rsa-sha256': hashes.SHA256,
    'http://www.w3.org/2000/09/xmldsig#rsa-sha1': hashes.SHA1,
    'http://www.w3.org/2001/04/xmldsig-more#rsa-sha384': hashes.SHA384,
    'http://www.w3.org/2001/04/xmldsig-more#rsa-sha512': hashes.SHA512,
}
ALG_DIG = {
    'http://www.w3.org/2001/04/xmlenc#sha256': 'sha256',
    'http://www.w3.org/2000/09/xmldsig#sha1': 'sha1',
    'http://www.w3.org/2001/04/xmldsig-more#sha384': 'sha384',
    'http://www.w3.org/2001/04/xmlenc#sha512': 'sha512',
}
MAX_ATRIBUTU = 16  # MiniXml (eet/commonMain), vč. deklarací xmlns
ID_JMENA = ('Id', 'ID', 'id')

RE_START = re.compile(r'<(?![?!/])([^\s/>]+)((?:\s+[^\s=/>]+\s*=\s*(?:"[^"]*"|\'[^\']*\'))*)\s*(/?)>')
RE_ATTR = re.compile(r'([^\s=/>]+)\s*=\s*("[^"]*"|\'[^\']*\')')


def parser():
    return etree.XMLParser(resolve_entities=False, no_network=True, load_dtd=False, huge_tree=False,
                           remove_blank_text=False, remove_comments=False, remove_pis=False)


def lokal(el):
    return etree.QName(el).localname if isinstance(el.tag, str) else None


def qn(el):
    """prefix:lokální {NS} – prefix podle dokumentu (None = výchozí NS)."""
    if not isinstance(el.tag, str):
        return repr(el)
    q = etree.QName(el)
    p = el.prefix
    return f'{p + ":" if p else ""}{q.localname} {{{q.namespace or ""}}}'


def cesta(el):
    out = []
    while el is not None:
        out.append(f'{el.prefix + ":" if el.prefix else ""}{lokal(el)}')
        el = el.getparent()
    return '/'.join(reversed(out))


def deti(el):
    return [c for c in el if isinstance(c.tag, str)]


def b64(text):
    return base64.b64decode(re.sub(r'[ \t\r\n]', '', text or ''), validate=True)


def prefix_list(el):
    """PrefixList z ≤ 1 dítěte InclusiveNamespaces; vrací (seznam, popis)."""
    inc = [c for c in deti(el) if lokal(c) == 'InclusiveNamespaces']
    if not inc:
        return None, 'bez InclusiveNamespaces'
    pl = inc[0].get('PrefixList')
    return (pl.split() if pl is not None else []), f'InclusiveNamespaces {qn(inc[0])} PrefixList="{pl}" (×{len(inc)})'


def c14n(el, alg, prefixes):
    exclusive, comments = ALG_C14N[alg]
    pf = [p for p in (prefixes or []) if p != '#default'] or None
    return etree.tostring(el, method='c14n', exclusive=exclusive, with_comments=comments, inclusive_ns_prefixes=pf)


def najdi_id(doc, hodnota):
    """Všechny prvky s atributem lokálního jména Id/ID/id (libovolný NS) = hodnota."""
    out = []
    for el in doc.iter():
        if not isinstance(el.tag, str):
            continue
        for k, v in el.attrib.items():
            if etree.QName(k).localname in ID_JMENA and v == hodnota:
                out.append((el, k))
    return out


# ---------------------------------------------------------------- surové bajty (P9, P10, P11)

def surovy_profil(raw):
    r = {}
    r['bom'] = raw.startswith(b'\xef\xbb\xbf')
    r['cr'] = raw.count(b'\r')
    r['lf'] = raw.count(b'\n')
    r['crlf'] = raw.count(b'\r\n')
    m = re.match(rb'(\xef\xbb\xbf)?<\?xml[^?]*\?>', raw)
    r['deklarace'] = m.group(0)[3 if r['bom'] else 0:].decode('ascii', 'replace') if m else None
    text = raw.decode('utf-8', 'replace')
    tagy = []
    for m in RE_START.finditer(text):
        atr = RE_ATTR.findall(m.group(2) or '')
        ns = [(k, v[1:-1]) for k, v in atr if k == 'xmlns' or k.startswith('xmlns:')]
        tagy.append({'jmeno': m.group(1), 'atributu': len(atr), 'xmlns': ns})
    r['tagy'] = tagy
    for nazev in ('SignedInfo', 'Body'):
        mm = re.search(r'<([\w.-]+:)?%s[\s>].*?</([\w.-]+:)?%s>' % (nazev, nazev), text, re.S)
        if mm:
            seg = mm.group(0)
            ws = re.findall(r'>([ \t\r\n]+)<', seg)
            r['seg_' + nazev] = {'cr': seg.count('\r'), 'lf': seg.count('\n'), 'bajtu': len(seg.encode()),
                                 'ws_uzly': ws}
    return r


# ---------------------------------------------------------------- certifikát (P12)

KU_JMENA = ['digital_signature', 'content_commitment', 'key_encipherment', 'data_encipherment',
            'key_agreement', 'key_cert_sign', 'crl_sign']


def popis_jmena(name):
    out = []
    for rdn in name.rdns:
        for a in rdn:
            out.append(f'{a.oid.dotted_string} ({a.oid._name}) = {a.value!r}')
    return out


def popis_certifikatu(cert, odsazeni='    '):
    o = odsazeni
    der = cert.public_bytes(serialization.Encoding.DER)
    spki = cert.public_key().public_bytes(serialization.Encoding.DER, serialization.PublicFormat.SubjectPublicKeyInfo)
    lines = []
    lines.append(f'{o}subject:')
    lines += [f'{o}  {s}' for s in popis_jmena(cert.subject)]
    lines.append(f'{o}issuer:')
    lines += [f'{o}  {s}' for s in popis_jmena(cert.issuer)]
    lines.append(f'{o}serial: {cert.serial_number} (0x{cert.serial_number:X}), verze {cert.version.name}')
    lines.append(f'{o}platnost: {cert.not_valid_before_utc.isoformat()} – {cert.not_valid_after_utc.isoformat()}')
    lines.append(f'{o}podpis certifikátu: {cert.signature_algorithm_oid.dotted_string} ({cert.signature_algorithm_oid._name})')
    pk = cert.public_key()
    if isinstance(pk, rsa.RSAPublicKey):
        lines.append(f'{o}klíč: RSA {pk.key_size} b, e = {pk.public_numbers().e}')
    else:
        lines.append(f'{o}klíč: {type(pk).__name__}')
    for ext in cert.extensions:
        v = ext.value
        oid = ext.oid
        krit = 'KRITICKÉ' if ext.critical else 'nekritické'
        if oid == ExtensionOID.KEY_USAGE:
            flags = [k for k in KU_JMENA if getattr(v, k)]
            if v.key_agreement:
                flags += [k for k in ('encipher_only', 'decipher_only') if getattr(v, k)]
            popis = ', '.join(flags)
        elif oid == ExtensionOID.EXTENDED_KEY_USAGE:
            popis = ', '.join(f'{u.dotted_string} ({u._name})' for u in v)
        elif oid == ExtensionOID.CERTIFICATE_POLICIES:
            pol = []
            for p in v:
                q = [str(x) if isinstance(x, str) else repr(x) for x in (p.policy_qualifiers or [])]
                pol.append(f'{p.policy_identifier.dotted_string}' + (f' {q}' if q else ''))
            popis = '; '.join(pol)
        elif oid == ExtensionOID.BASIC_CONSTRAINTS:
            popis = f'ca={v.ca}, path_length={v.path_length}'
        elif oid == ExtensionOID.AUTHORITY_KEY_IDENTIFIER:
            popis = f'keyid={v.key_identifier.hex() if v.key_identifier else None}'
        elif oid == ExtensionOID.SUBJECT_KEY_IDENTIFIER:
            popis = v.digest.hex()
        elif oid == ExtensionOID.SUBJECT_ALTERNATIVE_NAME:
            popis = ', '.join(repr(g) for g in v)
        elif oid == ExtensionOID.CRL_DISTRIBUTION_POINTS:
            popis = ', '.join(str(n.value) for dp in v for n in (dp.full_name or []))
        elif oid == ExtensionOID.AUTHORITY_INFORMATION_ACCESS:
            popis = ', '.join(f'{d.access_method._name}={d.access_location.value}' for d in v)
        else:
            popis = repr(v)[:200]
        lines.append(f'{o}ext {oid.dotted_string} ({oid._name}) [{krit}]: {popis}')
    lines.append(f'{o}SHA-256 certifikátu: {hashlib.sha256(der).hexdigest()}')
    lines.append(f'{o}SHA-256 SPKI:        {hashlib.sha256(spki).hexdigest()}')
    return lines


def nacti_kotvy(adresar):
    kotvy = {}
    for f in sorted(glob.glob(os.path.join(adresar, '**', '*'), recursive=True)):
        if not os.path.isfile(f):
            continue
        data = open(f, 'rb').read()
        certs = []
        try:
            if b'-----BEGIN CERTIFICATE-----' in data:
                certs = x509.load_pem_x509_certificates(data)
            else:
                certs = [x509.load_der_x509_certificate(data)]
        except ValueError:
            continue
        for c in certs:
            h = hashlib.sha256(c.public_bytes(serialization.Encoding.DER)).hexdigest()
            kotvy.setdefault(h, (c, []))[1].append(os.path.relpath(f, adresar))
    return kotvy


def over_retez(leaf, kotvy, cas):
    """Vrátí (ok, řádky). Leaf → vydavatel (podle jména a podpisu) → … → self-signed kořen."""
    lines = []
    aktualni = leaf
    ok = True
    for _ in range(5):
        kandidati = [c for c, _ in kotvy.values() if c.subject == aktualni.issuer]
        if not kandidati:
            lines.append(f'    vydavatel {aktualni.issuer.rfc4514_string()} mezi kotvami NENÍ')
            return False, lines
        overeno = None
        for ca in kandidati:
            try:
                aktualni.verify_directly_issued_by(ca)
                overeno = ca
                break
            except Exception as e:  # noqa: BLE001 – vypisuje se
                lines.append(f'    podpis vydavatelem {ca.subject.rfc4514_string()} SELHAL: {e!r}')
        if overeno is None:
            return False, lines
        h = hashlib.sha256(overeno.public_bytes(serialization.Encoding.DER)).hexdigest()
        aki = ski = None
        try:
            aki = aktualni.extensions.get_extension_for_class(x509.AuthorityKeyIdentifier).value.key_identifier
            ski = overeno.extensions.get_extension_for_class(x509.SubjectKeyIdentifier).value.digest
        except x509.ExtensionNotFound:
            pass
        platna = overeno.not_valid_before_utc <= cas <= overeno.not_valid_after_utc
        ok = ok and platna
        lines.append(f'    OK podpis {aktualni.subject.get_attributes_for_oid(NameOID.COMMON_NAME)[0].value!r} ← '
                     f'{overeno.subject.get_attributes_for_oid(NameOID.COMMON_NAME)[0].value!r} '
                     f'(SHA-256 {h}; AKI=SKI {aki == ski if aki and ski else "?"}; platná k času {platna})')
        if overeno.subject == overeno.issuer:
            try:
                overeno.verify_directly_issued_by(overeno)
                lines.append('    kořen self-signed, vlastní podpis OK')
            except Exception as e:  # noqa: BLE001
                lines.append(f'    kořen: vlastní podpis SELHAL {e!r}')
                ok = False
            return ok, lines
        aktualni = overeno
    lines.append('    řetěz delší než 5')
    return False, lines


# ---------------------------------------------------------------- analýza jednoho souboru

class Vysledek:
    def __init__(self, nazev):
        self.nazev = nazev
        self.xml = False
        self.podepsano = False
        self.digest_ok = None
        self.podpis_ok = None
        self.retez_ok = None
        self.chyby = []
        self.profil = {}
        self.udaje = {}
        self.radky = []

    def p(self, s=''):
        self.radky.append(s)

    @property
    def ok(self):
        if not self.podepsano:
            return True
        return bool(self.digest_ok and self.podpis_ok and self.retez_ok is not False and not self.chyby)


def analyzuj(nazev, raw, kotvy=None, meta=None):
    v = Vysledek(nazev)
    p = v.p
    p(f'=== {nazev} ({len(raw)} B, SHA-256 {hashlib.sha256(raw).hexdigest()})')
    if meta:
        for k in ('popis', 'http.status', 'hlavicka.content-type', 'parser'):
            if k in meta:
                p(f'  meta {k}: {meta[k]}')
    sp = surovy_profil(raw)
    p(f'  P10 bajty: BOM={sp["bom"]}, deklarace={sp["deklarace"]!r}, CR={sp["cr"]}, LF={sp["lf"]}, CRLF={sp["crlf"]}')
    try:
        doc = etree.fromstring(raw, parser())
    except etree.XMLSyntaxError as e:
        p(f'  NENÍ XML: {e}')
        p(f'  začátek: {raw[:120]!r}')
        v.profil['xml'] = False
        return v
    v.xml = True
    tree = doc.getroottree()
    if tree.docinfo.doctype:
        p(f'  DOCTYPE: {tree.docinfo.doctype!r}')

    # P9 + P11: deklarace NS a počty atributů ze surového textu
    p('  P9/P11 prvky (deklarace xmlns, atributů vč. xmlns):')
    max_atr = 0
    for t in sp['tagy']:
        max_atr = max(max_atr, t['atributu'])
        if t['xmlns'] or t['atributu'] > 3:
            decl = ', '.join(f'{k}="{u}"' for k, u in t['xmlns'])
            p(f'    <{t["jmeno"]}> atributů {t["atributu"]}' + (f'; {decl}' if decl else ''))
    nad = [t['jmeno'] for t in sp['tagy'] if t['atributu'] > MAX_ATRIBUTU]
    p(f'  P11 max. atributů na prvku: {max_atr} (limit MiniXml {MAX_ATRIBUTU}; nad limitem: {nad or "žádný"})')
    vychozi = [t['jmeno'] for t in sp['tagy'] for k, _ in t['xmlns'] if k == 'xmlns']
    p(f'  P9 výchozí NS (xmlns=) deklarován na: {vychozi or "nikde"}')
    v.profil['xmlns'] = [(t['jmeno'], tuple(t['xmlns'])) for t in sp['tagy'] if t['xmlns']]
    v.profil['max_atributu'] = max_atr

    # struktura obálky
    p(f'  kořen: {qn(doc)}; děti: {[qn(c) for c in deti(doc)]}')
    header = [c for c in deti(doc) if lokal(c) == 'Header']
    bodies = [c for c in deti(doc) if lokal(c) == 'Body']
    body = bodies[0] if len(bodies) == 1 else None
    if header:
        p(f'  Header děti: {[qn(c) for c in deti(header[0])]}')
    if body is not None:
        p(f'  Body atributy: {dict(body.attrib)}')
        p(f'  Body obsah: {[(cesta(e), dict(e.attrib)) for e in body.iter() if isinstance(e.tag, str) and e is not body]}')
        for e in body.iter():
            if lokal(e) == 'Hlavicka':
                v.udaje.update({k: e.get(k) for k in ('uuid_zpravy', 'dat_prij', 'dat_odmit') if e.get(k)})
            if lokal(e) == 'Potvrzeni':
                v.udaje.update({k: e.get(k) for k in ('pok', 'test')})
            if lokal(e) == 'Chyba':
                v.udaje.update({'chyba_kod': e.get('kod'), 'test': e.get('test'), 'chyba_text': e.text})
            if lokal(e) == 'Varovani':
                v.udaje.setdefault('varovani', []).append((e.get('kod_varov'), e.text))
        p(f'  údaje: {v.udaje}')
    # P7: PI a komentáře
    pis = [e for e in doc.iter() if isinstance(e, (etree._ProcessingInstruction, etree._Comment))]
    v_body = [e for e in (body.iter() if body is not None else []) if isinstance(e, (etree._ProcessingInstruction, etree._Comment))]
    p(f'  P7 PI/komentáře v dokumentu: {len(pis)}, v Body: {len(v_body)}')
    v.profil['pi_body'] = len(v_body)

    # P6: Timestamp
    ts = [e for e in doc.iter() if lokal(e) == 'Timestamp']
    p(f'  P6 Timestamp: {[cesta(e) for e in ts] or "ne"}')
    v.profil['timestamp'] = len(ts)

    # P1: podpisy
    sigs = [e for e in doc.iter() if lokal(e) == 'Signature']
    p(f'  P1 Signature: {len(sigs)}× ' + str([f'{cesta(s)} {qn(s)}' for s in sigs]))
    v.profil['signature'] = [(cesta(s), qn(s)) for s in sigs]
    bsts = [e for e in doc.iter() if lokal(e) == 'BinarySecurityToken']
    v.profil['bst'] = len(bsts)
    if not sigs:
        p('  P14 BEZ PODPISU')
        return v
    v.podepsano = True
    if len(sigs) > 1:
        v.chyby.append('víc podpisů')
    sig = sigs[0]
    p(f'  Signature děti: {[qn(c) for c in deti(sig)]}; atributy {dict(sig.attrib)}')
    si = [c for c in deti(sig) if lokal(c) == 'SignedInfo']
    if len(si) != 1:
        v.chyby.append('SignedInfo není právě 1')
        return v
    si = si[0]
    p(f'  SignedInfo děti: {[qn(c) for c in deti(si)]}')
    cm = [c for c in deti(si) if lokal(c) == 'CanonicalizationMethod'][0]
    sm = [c for c in deti(si) if lokal(c) == 'SignatureMethod'][0]
    alg_c = cm.get('Algorithm')
    pl_si, pl_si_popis = prefix_list(cm)
    p(f'  P2 CanonicalizationMethod {alg_c}; {pl_si_popis}')
    p(f'  P2 SignatureMethod {sm.get("Algorithm")}; dětí {len(deti(sm))}')
    v.profil['c14n_si'] = (alg_c, pl_si_popis)
    v.profil['sigmethod'] = sm.get('Algorithm')

    refs = [c for c in deti(si) if lokal(c) == 'Reference']
    p(f'  P3 Reference: {len(refs)}')
    v.profil['refs'] = []
    vsechny_ref_ok = True
    for ref in refs:
        uri = ref.get('URI')
        tr = [t for t in ref.iter() if lokal(t) == 'Transform']
        dm = [c for c in deti(ref) if lokal(c) == 'DigestMethod'][0]
        dv = [c for c in deti(ref) if lokal(c) == 'DigestValue'][0]
        trp = [(t.get('Algorithm'), prefix_list(t)[1]) for t in tr]
        p(f'    URI={uri!r} atributy={dict(ref.attrib)}')
        p(f'    Transforms: {trp}')
        p(f'    DigestMethod: {dm.get("Algorithm")}; DigestValue {dv.text!r}')
        cil = None
        if uri and uri.startswith('#'):
            nalez = najdi_id(doc, uri[1:])
            p(f'    cíl: {len(nalez)}× ' + str([f'{cesta(e)} přes atribut {etree.QName(k).text}' for e, k in nalez]))
            if len(nalez) == 1:
                cil = nalez[0][0]
                v.profil['refs'].append((cesta(cil), etree.QName(nalez[0][1]).namespace, trp, dm.get('Algorithm')))
            else:
                v.chyby.append(f'reference {uri}: {len(nalez)} cílů')
        else:
            v.chyby.append(f'nepodporovaná URI {uri!r}')
        if cil is None:
            vsechny_ref_ok = False
            continue
        if cil is not body:
            p('    POZOR: cíl reference NENÍ jediné Body obálky')
        if len(tr) != 1 or tr[0].get('Algorithm') not in ALG_C14N:
            v.chyby.append(f'nepodporované transformace {trp}')
            vsechny_ref_ok = False
            continue
        pl_ref, _ = prefix_list(tr[0])
        kan = c14n(cil, tr[0].get('Algorithm'), pl_ref)
        h = hashlib.new(ALG_DIG[dm.get('Algorithm')], kan).digest()
        ok = h == b64(dv.text)
        p(f'    c14n cíle ({len(kan)} B): {kan.decode()}')
        p(f'    DIGEST {"OK" if ok else "NESOUHLASÍ"} (spočteno {base64.b64encode(h).decode()})')
        vsechny_ref_ok = vsechny_ref_ok and ok
    v.digest_ok = vsechny_ref_ok and bool(refs)

    # P10: whitespace v SignedInfo a Body
    for nazev in ('SignedInfo', 'Body'):
        seg = sp.get('seg_' + nazev)
        if seg:
            p(f'  P10 {nazev}: {seg["bajtu"]} B, CR={seg["cr"]}, LF={seg["lf"]}, '
              f'bílé textové uzly {len(seg["ws_uzly"])}: {[w for w in seg["ws_uzly"]][:12]}')
            v.profil['ws_' + nazev] = tuple(seg['ws_uzly'])

    # P4/P5: KeyInfo → certifikát
    ki = [c for c in deti(sig) if lokal(c) == 'KeyInfo']
    leaf = None
    if len(ki) != 1:
        v.chyby.append('KeyInfo není právě 1')
    else:
        ki = ki[0]
        tvar = [(qn(e), dict(e.attrib)) for e in ki.iter() if isinstance(e.tag, str) and e is not ki]
        p(f'  P4 KeyInfo {qn(ki)} → {tvar}')
        raw_ki = re.search(r'<([\w.-]+:)?KeyInfo[\s>].*?</([\w.-]+:)?KeyInfo>', raw.decode('utf-8', 'replace'), re.S)
        if raw_ki:
            p(f'  P4 KeyInfo surově: {raw_ki.group(0)}')
        v.profil['keyinfo'] = [(etree.QName(e).text, tuple(sorted(k for k in e.attrib))) for e in ki.iter()
                               if isinstance(e.tag, str)]
        der_list = []
        strs = [e for e in ki.iter() if lokal(e) == 'SecurityTokenReference']
        x5c = [e for e in ki.iter() if lokal(e) == 'X509Certificate']
        if strs:
            for r in [e for e in strs[0] if lokal(e) == 'Reference']:
                nalez = najdi_id(doc, (r.get('URI') or '#')[1:])
                p(f'    STR Reference {r.get("URI")} → {len(nalez)}× ' +
                  str([f'{cesta(e)} přes {etree.QName(k).text}' for e, k in nalez]))
                if len(nalez) == 1:
                    tok = nalez[0][0]
                    p(f'    token: {qn(tok)}, ValueType={tok.get("ValueType")!r}, EncodingType={tok.get("EncodingType")!r},'
                      f' sourozenec Signature: {tok.getparent() is sig.getparent()}, pořadí v Security: '
                      f'{[lokal(c) for c in deti(tok.getparent())]}')
                    der_list.append(b64(tok.text))
            for k in [e for e in strs[0] if lokal(e) == 'KeyIdentifier']:
                p(f'    STR KeyIdentifier ValueType={k.get("ValueType")!r} (bez certifikátu)')
        for c in x5c:
            der_list.append(b64(c.text))
        p(f'  P5 tokenů BST v dokumentu: {len(bsts)}, certifikátů z KeyInfo: {len(der_list)}')
        if der_list:
            try:
                leaf = x509.load_der_x509_certificate(der_list[0])
                p(f'    certifikát je čisté DER: {leaf.public_bytes(serialization.Encoding.DER) == der_list[0]}')
            except ValueError as e:
                v.chyby.append(f'token není X.509 DER: {e!r}')
    if leaf is None:
        v.chyby.append('certifikát podpisu nenalezen')
        v.podpis_ok = False
        return v

    # podpis SignedInfo
    kan_si = c14n(si, alg_c, pl_si)
    p(f'  c14n SignedInfo ({len(kan_si)} B): {kan_si.decode()!r}')
    sv = [c for c in deti(sig) if lokal(c) == 'SignatureValue'][0]
    try:
        leaf.public_key().verify(b64(sv.text), kan_si, padding.PKCS1v15(), ALG_SIG[sm.get('Algorithm')]())
        v.podpis_ok = True
    except Exception as e:  # noqa: BLE001 – vypisuje se
        v.podpis_ok = False
        p(f'  podpis: {e!r}')
    p(f'  PODPIS SignedInfo {"OK" if v.podpis_ok else "NEPLATNÝ"}')

    # P8/P12: leaf
    p('  P12 leaf:')
    for s in popis_certifikatu(leaf):
        p(s)
    v.profil['leaf'] = hashlib.sha256(leaf.public_bytes(serialization.Encoding.DER)).hexdigest()
    cas = None
    if v.udaje.get('dat_prij'):
        cas = datetime.datetime.fromisoformat(v.udaje['dat_prij']).astimezone(datetime.timezone.utc)
        platny = leaf.not_valid_before_utc <= cas <= leaf.not_valid_after_utc
        p(f'  leaf platný k dat_prij {v.udaje["dat_prij"]}: {platny}')
        if not platny:
            v.chyby.append('leaf neplatný k dat_prij')
    if kotvy is not None:
        ok, lines = over_retez(leaf, kotvy, cas or datetime.datetime.now(datetime.timezone.utc))
        v.retez_ok = ok
        p('  ŘETĚZ:')
        for s in lines:
            p(s)
        p(f'  ŘETĚZ {"OK" if ok else "SELHAL"}')
    return v


def nacti_meta(cesta_xml):
    m = cesta_xml[:-4] + '.meta.txt'
    if not os.path.exists(m):
        return None
    out = {}
    for radek in open(m, encoding='utf-8'):
        if ': ' in radek:
            k, val = radek.rstrip('\n').split(': ', 1)
            out.setdefault(k, val)
    return out


def porovnej_profily(vysledky):
    """P13: liší se profil podepsaných odpovědí od první?"""
    pod = [v for v in vysledky if v.podepsano]
    if len(pod) < 2:
        return ['P13: méně než 2 podepsané odpovědi, nelze porovnat']
    vzor = pod[0]
    out = [f'P13: porovnání profilu s {vzor.nazev}']
    for v in pod[1:]:
        rozdil = [k for k in sorted(set(vzor.profil) | set(v.profil)) if vzor.profil.get(k) != v.profil.get(k)]
        if not rozdil:
            out.append(f'  {v.nazev}: shodný')
            continue
        out.append(f'  {v.nazev}: liší se {rozdil}')
        for k in rozdil:
            if k in ('ws_Body',):
                continue
            out.append(f'    {k}: {vzor.profil.get(k)!r}  ×  {v.profil.get(k)!r}')
    return out


def zpracuj_adresar(adresar, kotvy_adr):
    kotvy = None
    if kotvy_adr:
        kotvy = nacti_kotvy(kotvy_adr)
        print(f'KOTVY z {kotvy_adr}:')
        for h, (c, soubory) in kotvy.items():
            print(f'  {c.subject.rfc4514_string()}')
            print(f'    serial 0x{c.serial_number:X}, {c.not_valid_before_utc.date()} – {c.not_valid_after_utc.date()}, '
                  f'SHA-256 {h}, soubory {soubory}')
    soubory = sorted(glob.glob(os.path.join(adresar, '*.xml')))
    if not soubory:
        print(f'žádné *.xml v {adresar}')
        return 2
    vysledky = []
    for f in soubory:
        v = analyzuj(os.path.basename(f), open(f, 'rb').read(), kotvy, nacti_meta(f))
        vysledky.append(v)
        print('\n'.join(v.radky))
        if v.chyby:
            print(f'  CHYBY: {v.chyby}')
        print()
    for s in porovnej_profily(vysledky):
        print(s)
    print()
    print('SOUHRN (soubor | XML | podpis | digest | RSA | řetěz | uuid_zpravy | dat_prij/dat_odmit | pok/kód)')
    for v in vysledky:
        u = v.udaje
        print(f'  {v.nazev:22} | {v.xml!s:5} | {v.podepsano!s:5} | {v.digest_ok!s:5} | {v.podpis_ok!s:5} | '
              f'{v.retez_ok!s:5} | {u.get("uuid_zpravy")} | {u.get("dat_prij") or u.get("dat_odmit")} | '
              f'{u.get("pok") or u.get("chyba_kod")}')
    selhalo = [v.nazev for v in vysledky if not v.ok]
    print(f'VÝSLEDEK: {"OK" if not selhalo else "SELHALO " + str(selhalo)}')
    return 0 if not selhalo else 1


# ---------------------------------------------------------------- samotest

def _cert(subject_cn, issuer_cert, issuer_key, key, ca, hash_alg, serial):
    jmeno = x509.Name([x509.NameAttribute(NameOID.COMMON_NAME, subject_cn),
                       x509.NameAttribute(NameOID.ORGANIZATION_NAME, 'Samotest')])
    now = datetime.datetime.now(datetime.timezone.utc)
    b = (x509.CertificateBuilder().subject_name(jmeno)
         .issuer_name(issuer_cert.subject if issuer_cert else jmeno)
         .public_key(key.public_key()).serial_number(serial)
         .not_valid_before(now - datetime.timedelta(days=1)).not_valid_after(now + datetime.timedelta(days=30))
         .add_extension(x509.BasicConstraints(ca=ca, path_length=None), critical=True)
         .add_extension(x509.KeyUsage(digital_signature=not ca, content_commitment=not ca, key_encipherment=False,
                                      data_encipherment=False, key_agreement=False, key_cert_sign=ca, crl_sign=ca,
                                      encipher_only=False, decipher_only=False), critical=True))
    return b.sign(issuer_key or key, hash_alg())


SAMO_SABLONA = (
    '<?xml version="1.0" encoding="UTF-8"?>\r\n'
    '<soapenv:Envelope xmlns:eet="' + NS_V4 + '" xmlns:ds="' + NS_DS + '" xmlns:wsu="' + NS_WSU + '" '
    'xmlns:wsse="' + NS_WSSE + '" xmlns:soapenv="' + NS_SOAP + '"><soapenv:Header>'
    '<wsse:Security soapenv:mustUnderstand="1">'
    '<wsse:BinarySecurityToken wsu:Id="SecurityToken-1" EncodingType="' + ENC_B64 + '" ValueType="' + VT_X509V3 + '">'
    '@CERT@</wsse:BinarySecurityToken><Signature xmlns="' + NS_DS + '">\r\n<SignedInfo>\r\n'
    '  <CanonicalizationMethod Algorithm="http://www.w3.org/2001/10/xml-exc-c14n#"/>\r\n'
    '  <SignatureMethod Algorithm="http://www.w3.org/2001/04/xmldsig-more#rsa-sha256"/>\r\n'
    '  <Reference URI="#Body-1">\r\n    <Transforms>\r\n'
    '      <Transform Algorithm="http://www.w3.org/2001/10/xml-exc-c14n#"/>\r\n    </Transforms>\r\n'
    '    <DigestMethod Algorithm="http://www.w3.org/2001/04/xmlenc#sha256"/>\r\n'
    '    <DigestValue>@DIGEST@</DigestValue>\r\n  </Reference>\r\n</SignedInfo>\r\n'
    '    <SignatureValue>@SIG@</SignatureValue><KeyInfo><wsse:SecurityTokenReference xmlns="">'
    '<wsse:Reference URI="#SecurityToken-1" ValueType="' + VT_X509V3 + '"/></wsse:SecurityTokenReference></KeyInfo>'
    '</Signature></wsse:Security></soapenv:Header>'
    '<soapenv:Body wsu:Id="Body-1"><eet:Odpoved><eet:Hlavicka uuid_zpravy="11111111-1111-4111-8111-111111111111" '
    'dat_prij="@DATPRIJ@"/><eet:Potvrzeni pok="22222222-2222-4222-8222-222222222222-ff" test="true"/>'
    '@NAVIC@</eet:Odpoved></soapenv:Body></soapenv:Envelope>'
)
SAMO_BODY_C14N = (
    '<soapenv:Body xmlns:soapenv="' + NS_SOAP + '" xmlns:wsu="' + NS_WSU + '" wsu:Id="Body-1">'
    '<eet:Odpoved xmlns:eet="' + NS_V4 + '"><eet:Hlavicka dat_prij="@DATPRIJ@" '
    'uuid_zpravy="11111111-1111-4111-8111-111111111111"></eet:Hlavicka>'
    '<eet:Potvrzeni pok="22222222-2222-4222-8222-222222222222-ff" test="true"></eet:Potvrzeni>'
    '</eet:Odpoved></soapenv:Body>'
)


def podepis_sablonu(key, leaf, navic=''):
    datprij = datetime.datetime.now(datetime.timezone.utc).replace(microsecond=0).isoformat()
    s = (SAMO_SABLONA.replace('@CERT@', base64.b64encode(leaf.public_bytes(serialization.Encoding.DER)).decode())
         .replace('@DATPRIJ@', datprij).replace('@NAVIC@', navic))
    doc = etree.fromstring(s.replace('@DIGEST@', '').replace('@SIG@', '').encode(), parser())
    body = [c for c in doc if lokal(c) == 'Body'][0]
    kan_body = c14n(body, 'http://www.w3.org/2001/10/xml-exc-c14n#', None)
    s = s.replace('@DIGEST@', base64.b64encode(hashlib.sha256(kan_body).digest()).decode())
    doc = etree.fromstring(s.replace('@SIG@', '').encode(), parser())
    si = [e for e in doc.iter() if lokal(e) == 'SignedInfo'][0]
    kan_si = c14n(si, 'http://www.w3.org/2001/10/xml-exc-c14n#', None)
    sig = key.sign(kan_si, padding.PKCS1v15(), hashes.SHA256())
    return s.replace('@SIG@', base64.b64encode(sig).decode()).encode(), kan_body, kan_si, datprij


def samotest():
    selhani = []

    def ocekavej(podminka, popis):
        print(f'  {"OK " if podminka else "CHYBA"} {popis}')
        if not podminka:
            selhani.append(popis)

    print('SAMOTEST: syntetické CA, mezilehlá, leaf a podepsaná odpověď ve tvaru FS (výchozí NS ds, xmlns="", CRLF)')
    kroot = rsa.generate_private_key(public_exponent=65537, key_size=2048)
    kmez = rsa.generate_private_key(public_exponent=65537, key_size=2048)
    kleaf = rsa.generate_private_key(public_exponent=65537, key_size=2048)
    root = _cert('Samotest Root', None, None, kroot, True, hashes.SHA256, 1)
    mez = _cert('Samotest Public CA', root, kroot, kmez, True, hashes.SHA256, 2)
    leaf = _cert('Samotest leaf', mez, kmez, kleaf, False, hashes.SHA512, 3)
    jina_root = _cert('Samotest Root', None, None, kmez, True, hashes.SHA256, 9)  # stejné jméno, jiný klíč

    with tempfile.TemporaryDirectory() as tmp:
        kotvy_adr = os.path.join(tmp, 'kotvy')
        os.makedirs(kotvy_adr)
        for n, c in (('root.der', root), ('mez.pem', mez)):
            enc = serialization.Encoding.PEM if n.endswith('pem') else serialization.Encoding.DER
            open(os.path.join(kotvy_adr, n), 'wb').write(c.public_bytes(enc))
        kotvy = nacti_kotvy(kotvy_adr)
        ocekavej(len(kotvy) == 2, 'načtení kotev DER i PEM')

        raw, kan_body, kan_si, datprij = podepis_sablonu(kleaf, leaf)
        ocekavej(kan_body.decode() == SAMO_BODY_C14N.replace('@DATPRIJ@', datprij),
                 'exc-c14n Body: NS jen kde viditelně použité, atributy seřazené, prázdné prvky rozepsané')
        ocekavej(b'\r' not in kan_si and kan_si.startswith(b'<SignedInfo xmlns="' + NS_DS.encode() + b'">\n'),
                 'exc-c14n SignedInfo: výchozí NS, CRLF normalizováno na LF')
        v = analyzuj('platna.xml', raw, kotvy)
        ocekavej(v.podepsano and v.digest_ok and v.podpis_ok and v.retez_ok and v.ok, 'platná odpověď ověřena celá')
        ocekavej(v.profil.get('max_atributu') == 5, 'P11 počet atributů vč. xmlns (Envelope 5 xmlns) max 5')
        ocekavej(any(t == 'Signature' for t, ns in v.profil['xmlns'] for k, _ in ns if k == 'xmlns'),
                 'P9 výchozí NS na Signature rozpoznán')

        v = analyzuj('pozmeneny_pok.xml', raw.replace(b'-ff"', b'-fe"'), kotvy)
        ocekavej(v.digest_ok is False and not v.ok, 'změněný POK → digest nesouhlasí')

        raw_sig = re.sub(rb'<SignatureValue>(.)', lambda m: b'<SignatureValue>' + (b'B' if m.group(1) == b'A' else b'A'), raw)
        v = analyzuj('pozmeneny_podpis.xml', raw_sig, kotvy)
        ocekavej(v.digest_ok and v.podpis_ok is False and not v.ok, 'změněná SignatureValue → RSA neplatný')

        raw_ws = raw.replace(b'<SignedInfo>\r\n', b'<SignedInfo>\r\n ', 1)
        v = analyzuj('whitespace_signedinfo.xml', raw_ws, kotvy)
        ocekavej(v.podpis_ok is False, 'přidaná mezera v SignedInfo → RSA neplatný (whitespace je podepsaný)')

        # XSW: duplicitní Id – kopie Body se stejným wsu:Id v Header
        dup = raw.replace(b'<soapenv:Header>', b'<soapenv:Header><x:Kopie xmlns:x="urn:x" wsu:Id="Body-1"/>', 1)
        v = analyzuj('duplicitni_id.xml', dup, kotvy)
        ocekavej(not v.ok and any('cílů' in c for c in v.chyby), 'duplicitní Id → odmítnuto')

        v = analyzuj('cizi_koren.xml', raw, nacti_kotvy_z([jina_root, mez], tmp))
        ocekavej(v.retez_ok is False and not v.ok, 'mezilehlá nepodepsaná kořenem v kotvách → řetěz selže')

        v = analyzuj('bez_kotev.xml', raw, {})
        ocekavej(v.retez_ok is False, 'bez kotev → řetěz selže')

        chyba = (b'<?xml version="1.0" encoding="UTF-8"?><soapenv:Envelope xmlns:soapenv="' + NS_SOAP.encode() +
                 b'" xmlns:eet="' + NS_V4.encode() + b'"><soapenv:Header/><soapenv:Body><eet:Odpoved>'
                 b'<eet:Hlavicka dat_odmit="2026-12-16T15:18:15+01:00"/><eet:Chyba kod="3" test="true">x</eet:Chyba>'
                 b'</eet:Odpoved></soapenv:Body></soapenv:Envelope>')
        v = analyzuj('chyba.xml', chyba, kotvy)
        ocekavej(v.xml and not v.podepsano and v.ok and v.udaje.get('chyba_kod') == '3', 'chyba bez podpisu jen popsána')

        v = analyzuj('waf.html', b'<!DOCTYPE html>\n<html><head><meta charset="UTF-8"></head><body>x</body></html>', kotvy)
        ocekavej(not v.xml and v.ok, 'ne-XML (WAF) jen popsáno')

        xxe = (b'<?xml version="1.0"?><!DOCTYPE r [<!ENTITY e SYSTEM "file:///etc/passwd">]><r>&e;</r>')
        try:
            d = etree.fromstring(xxe, parser())
            ocekavej('root:' not in (d.text or ''), 'externí entita se nerozvine')
        except etree.XMLSyntaxError:
            ocekavej(True, 'externí entita se nerozvine (odmítnuto)')

        # adresářový běh nad platnou a chybovou odpovědí
        adr = os.path.join(tmp, 'odpovedi')
        os.makedirs(adr)
        open(os.path.join(adr, 'a.xml'), 'wb').write(raw)
        open(os.path.join(adr, 'd.xml'), 'wb').write(chyba)
        rc = zpracuj_adresar_tise(adr, kotvy_adr)
        ocekavej(rc == 0, 'běh nad adresářem → 0')
        open(os.path.join(adr, 'x.xml'), 'wb').write(raw_sig)
        ocekavej(zpracuj_adresar_tise(adr, kotvy_adr) == 1, 'běh nad adresářem s neplatným podpisem → 1')

    print(f'SAMOTEST: {"OK" if not selhani else "SELHALO " + str(selhani)}')
    return 0 if not selhani else 1


def nacti_kotvy_z(certs, tmp):
    adr = tempfile.mkdtemp(dir=tmp)
    for i, c in enumerate(certs):
        open(os.path.join(adr, f'{i}.der'), 'wb').write(c.public_bytes(serialization.Encoding.DER))
    return nacti_kotvy(adr)


def zpracuj_adresar_tise(adr, kotvy_adr):
    stdout = sys.stdout
    try:
        sys.stdout = open(os.devnull, 'w')
        return zpracuj_adresar(adr, kotvy_adr)
    finally:
        sys.stdout.close()
        sys.stdout = stdout


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument('adresar', nargs='?', help='adresář se surovými odpověďmi *.xml')
    ap.add_argument('--kotvy', help='adresář s certifikáty CA (DER/PEM) pro ověření řetězce')
    ap.add_argument('--samotest', action='store_true', help='syntetický test skriptu')
    a = ap.parse_args()
    if a.samotest:
        return samotest()
    if not a.adresar:
        ap.print_usage()
        return 2
    return zpracuj_adresar(a.adresar, a.kotvy)


if __name__ == '__main__':
    sys.exit(main())
