"""Nezávislé ověření jedné podepsané obálky EET (docs/20 test 6.1/8).

Použití: .venv/bin/python tools/eet-verify/verify_envelope.py eet/build/eet-verify/obalka.xml

Ověří přes lxml a cryptography:
- struktura: bez DTD, kořen soapenv:Envelope, právě jedno soapenv:Body (přímý potomek kořene),
  právě jedno ds:SignedInfo s právě jednou ds:Reference, wsu:Id jednoznačná v celé obálce;
- vazby: ds:Reference/@URI == '#' + Body/@wsu:Id, wsse:SecurityTokenReference/wsse:Reference/@URI ==
  '#' + BinarySecurityToken/@wsu:Id;
- algoritmy: CanonicalizationMethod a Transform exc-c14n, SignatureMethod rsa-sha256, DigestMethod sha256;
- exc-c14n elementu, na který ukazuje Reference (InclusiveNamespaces v4) → SHA-256 = DigestValue,
  exc-c14n SignedInfo (soapenv v4) → RSA-SHA256 ověřený certifikátem z odkazovaného BinarySecurityToken,
  kanonický tvar Body a SignedInfo v obálce bajtově shodný s c14n a velikost ≤ 12 000 B.

Obsah obálky nevypisuje (Data). Návratový kód: 0 = vše OK, 1 = ověření selhalo, 2 = vadná struktura nebo vstup.
"""
import base64, hashlib, sys
from lxml import etree
from cryptography import x509
from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.asymmetric import padding

NS = {'soapenv': 'http://schemas.xmlsoap.org/soap/envelope/', 'ds': 'http://www.w3.org/2000/09/xmldsig#',
      'wsse': 'http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-secext-1.0.xsd',
      'wsu': 'http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-utility-1.0.xsd'}
WSU_ID = '{%s}Id' % NS['wsu']
EXC_C14N = 'http://www.w3.org/2001/10/xml-exc-c14n#'
RSA_SHA256 = 'http://www.w3.org/2001/04/xmldsig-more#rsa-sha256'
SHA256 = 'http://www.w3.org/2001/04/xmlenc#sha256'
LIMIT = 12_000


class Chyba(Exception):
    """Vadná struktura obálky nebo vstupu (návratový kód 2)."""


def jeden(rodic, cesta):
    """Právě jeden element podle XPath; jinak srozumitelná chyba (místo None z find)."""
    nalez = rodic.findall(cesta, NS)
    if len(nalez) != 1:
        raise Chyba(f'{cesta}: očekáván právě 1 element, nalezeno {len(nalez)}')
    return nalez[0]


def atribut(el, jmeno, popis):
    hodnota = el.get(jmeno)
    if not hodnota:
        raise Chyba(f'{popis}: chybí atribut {jmeno}')
    return hodnota


def algoritmus(rodic, cesta, ocekavano):
    hodnota = atribut(jeden(rodic, cesta), 'Algorithm', cesta)
    if hodnota != ocekavano:
        raise Chyba(f'{cesta}/@Algorithm = {hodnota}, očekáváno {ocekavano}')


def podle_id(doc, odkaz, popis):
    """Element, na který ukazuje odkaz '#Id' přes wsu:Id; Id musí být v obálce jednoznačné."""
    if not odkaz.startswith('#') or len(odkaz) < 2:
        raise Chyba(f'{popis}: URI {odkaz!r} není místní odkaz #Id')
    nalez = [e for e in doc.iter() if e.get(WSU_ID) == odkaz[1:]]
    if len(nalez) != 1:
        raise Chyba(f'{popis}: wsu:Id {odkaz[1:]} nalezeno {len(nalez)}×, očekáváno 1×')
    return nalez[0]


def text(el, popis):
    if el.text is None or not el.text.strip():
        raise Chyba(f'{popis}: prázdný text')
    return el.text


def over(raw):
    parser = etree.XMLParser(resolve_entities=False, no_network=True, load_dtd=False)
    try:
        doc = etree.fromstring(raw, parser=parser)
    except etree.XMLSyntaxError as e:
        raise Chyba(f'neplatné XML: {e}') from None
    if doc.getroottree().docinfo.doctype:
        raise Chyba('obálka nesmí obsahovat DTD')
    if doc.tag != '{%s}Envelope' % NS['soapenv']:
        raise Chyba(f'kořen {doc.tag} není soapenv:Envelope')

    body = jeden(doc, './/soapenv:Body')
    if body.getparent() is not doc:
        raise Chyba('soapenv:Body není přímý potomek Envelope')
    signature = jeden(doc, './/ds:Signature')
    si = jeden(doc, './/ds:SignedInfo')
    if si.getparent() is not signature:
        raise Chyba('ds:SignedInfo není v ds:Signature')
    ref = jeden(si, 'ds:Reference')

    algoritmus(si, 'ds:CanonicalizationMethod', EXC_C14N)
    algoritmus(si, 'ds:SignatureMethod', RSA_SHA256)
    algoritmus(ref, 'ds:DigestMethod', SHA256)
    algoritmus(ref, 'ds:Transforms/ds:Transform', EXC_C14N)

    ref_uri = atribut(ref, 'URI', 'ds:Reference')
    body_id = atribut(body, WSU_ID, 'soapenv:Body')
    if ref_uri != '#' + body_id:
        raise Chyba(f'ds:Reference/@URI {ref_uri} neukazuje na Body (#{body_id})')
    cil = podle_id(doc, ref_uri, 'ds:Reference')
    if cil is not body:
        raise Chyba('ds:Reference ukazuje na jiný element než soapenv:Body')

    str_ref = jeden(signature, 'ds:KeyInfo/wsse:SecurityTokenReference/wsse:Reference')
    bst_uri = atribut(str_ref, 'URI', 'wsse:SecurityTokenReference/wsse:Reference')
    bst = jeden(doc, './/wsse:BinarySecurityToken')
    bst_id = atribut(bst, WSU_ID, 'wsse:BinarySecurityToken')
    if bst_uri != '#' + bst_id:
        raise Chyba(f'wsse:Reference/@URI {bst_uri} neukazuje na BinarySecurityToken (#{bst_id})')
    if podle_id(doc, bst_uri, 'wsse:Reference') is not bst:
        raise Chyba('wsse:Reference ukazuje na jiný element než BinarySecurityToken')

    # digest nad elementem, na který reference ukazuje (ověřeno výše, že je to Body)
    c14n_cil = etree.tostring(cil, method='c14n', exclusive=True, inclusive_ns_prefixes=['v4'])
    c14n_si = etree.tostring(si, method='c14n', exclusive=True, inclusive_ns_prefixes=['soapenv', 'v4'])
    digest_ok = base64.b64encode(hashlib.sha256(c14n_cil).digest()).decode() == \
        text(jeden(ref, 'ds:DigestValue'), 'ds:DigestValue').strip()
    try:
        cert = x509.load_der_x509_certificate(base64.b64decode(text(bst, 'wsse:BinarySecurityToken')))
    except ValueError as e:
        raise Chyba(f'BinarySecurityToken není certifikát X.509: {e}') from None
    try:
        cert.public_key().verify(base64.b64decode(text(jeden(signature, 'ds:SignatureValue'), 'ds:SignatureValue')),
                                 c14n_si, padding.PKCS1v15(), hashes.SHA256())
        sig_ok = True
    except Exception:
        sig_ok = False
    vysledky = {
        'digest': digest_ok,
        'podpis': sig_ok,
        'Body kanonicky': c14n_cil in raw,
        'SignedInfo kanonicky': c14n_si in raw,
        f'velikost {len(raw)} B <= {LIMIT}': len(raw) <= LIMIT,
    }
    print(', '.join(f'{k} {v}' for k, v in vysledky.items()))
    return all(vysledky.values())


def main():
    if len(sys.argv) != 2:
        print('Použití: verify_envelope.py <obalka.xml>', file=sys.stderr)
        return 2
    try:
        with open(sys.argv[1], 'rb') as f:
            raw = f.read()
        return 0 if over(raw) else 1
    except (Chyba, OSError) as e:
        print(f'CHYBA: {e}', file=sys.stderr)
        return 2


if __name__ == '__main__':
    sys.exit(main())
