import sys, base64, hashlib, glob, os
from lxml import etree
from cryptography import x509
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import padding
from cryptography.hazmat.primitives.serialization import pkcs12

SRC = sys.argv[1]
NS = {'soapenv':'http://schemas.xmlsoap.org/soap/envelope/','v4':'http://fs.gov.cz/eet/schema/v4',
      'ds':'http://www.w3.org/2000/09/xmldsig#',
      'wsse':'http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-secext-1.0.xsd',
      'wsu':'http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-utility-1.0.xsd'}
pw = open(os.path.join(SRC,'rozbalene/CAEET_Playground_2026_v1/password_pokladni_cert_playground.txt')).read().strip()
for f in sorted(glob.glob(os.path.join(SRC,'eet.gov.cz/*.eet.v4.req.xml'))):
    doc = etree.parse(f)
    body = doc.find('.//soapenv:Body', NS)
    c14n_body = etree.tostring(body, method='c14n', exclusive=True, inclusive_ns_prefixes=['v4'])
    digest = base64.b64encode(hashlib.sha256(c14n_body).digest()).decode()
    dv = doc.find('.//ds:DigestValue', NS).text
    si = doc.find('.//ds:SignedInfo', NS)
    c14n_si = etree.tostring(si, method='c14n', exclusive=True, inclusive_ns_prefixes=['soapenv','v4'])
    sigval = base64.b64decode(doc.find('.//ds:SignatureValue', NS).text)
    cert = x509.load_der_x509_certificate(base64.b64decode(doc.find('.//wsse:BinarySecurityToken', NS).text))
    try:
        cert.public_key().verify(sigval, c14n_si, padding.PKCS1v15(), hashes.SHA256()); ver='OK'
    except Exception as e: ver='FAIL '+repr(e)
    eic = os.path.basename(f).split('.')[0]
    p12f = glob.glob(os.path.join(SRC,f'rozbalene/CAEET_Playground_2026_v1/*{eic}.p12'))[0]
    try:
        key, c, extra = pkcs12.load_key_and_certificates(open(p12f,'rb').read(), pw.encode())
        mysig = key.sign(c14n_si, padding.PKCS1v15(), hashes.SHA256())
        same = (mysig == sigval); certsame = (c.public_bytes(serialization.Encoding.DER)==cert.public_bytes(serialization.Encoding.DER))
    except Exception as e:
        same = 'p12 load fail '+repr(e); certsame='?'
    print(eic, 'digest', digest==dv, 'sigverify', ver, 'resign_equal', same, 'cert_equal', certsame)
    print('  BODY:', c14n_body.decode())
    print('  SI  :', c14n_si.decode())
