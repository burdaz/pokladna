"""Nezávislé ověření jedné podepsané obálky EET (docs/20 test 6.1/8).

Použití: .venv/bin/python tools/eet-verify/verify_envelope.py eet/build/eet-verify/obalka.xml

Ověří přes lxml a cryptography: exc-c14n Body (InclusiveNamespaces v4) → SHA-256 = DigestValue,
exc-c14n SignedInfo (soapenv v4) → RSA-SHA256 ověřený certifikátem z BinarySecurityToken,
kanonický tvar Body a SignedInfo v obálce bajtově shodný s c14n a velikost ≤ 12 000 B.
Obsah obálky nevypisuje (Data). Návratový kód 0 = vše OK.
"""
import base64, hashlib, sys
from lxml import etree
from cryptography import x509
from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.asymmetric import padding

NS = {'soapenv': 'http://schemas.xmlsoap.org/soap/envelope/', 'ds': 'http://www.w3.org/2000/09/xmldsig#',
      'wsse': 'http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-secext-1.0.xsd'}
LIMIT = 12_000

raw = open(sys.argv[1], 'rb').read()
doc = etree.fromstring(raw, parser=etree.XMLParser(resolve_entities=False, no_network=True))
body = doc.find('.//soapenv:Body', NS)
si = doc.find('.//ds:SignedInfo', NS)
c14n_body = etree.tostring(body, method='c14n', exclusive=True, inclusive_ns_prefixes=['v4'])
c14n_si = etree.tostring(si, method='c14n', exclusive=True, inclusive_ns_prefixes=['soapenv', 'v4'])
digest_ok = base64.b64encode(hashlib.sha256(c14n_body).digest()).decode() == doc.find('.//ds:DigestValue', NS).text
cert = x509.load_der_x509_certificate(base64.b64decode(doc.find('.//wsse:BinarySecurityToken', NS).text))
try:
    cert.public_key().verify(base64.b64decode(doc.find('.//ds:SignatureValue', NS).text), c14n_si,
                             padding.PKCS1v15(), hashes.SHA256())
    sig_ok = True
except Exception:
    sig_ok = False
body_kanon = c14n_body in raw
si_kanon = c14n_si in raw
size_ok = len(raw) <= LIMIT
print(f'digest {digest_ok}, podpis {sig_ok}, Body kanonicky {body_kanon}, SignedInfo kanonicky {si_kanon}, '
      f'velikost {len(raw)} B <= {LIMIT} {size_ok}')
sys.exit(0 if all([digest_ok, sig_ok, body_kanon, si_kanon, size_ok]) else 1)
