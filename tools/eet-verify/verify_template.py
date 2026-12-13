# Doslovný přepis šablon z EetXml.kt do Pythonu; kontrola proti lxml c14n, XSD a podpisu.
import sys, os, re, base64, hashlib, glob, uuid, datetime
from lxml import etree
from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.asymmetric import padding
from cryptography.hazmat.primitives.serialization import pkcs12

SRC=sys.argv[1]; KT=sys.argv[2]
kt=open(KT,encoding='utf-8').read()
consts=dict(re.findall(r'const val (\w+) =\s*"([^"]*)"', kt))
consts.update({k:v for k,v in re.findall(r'const val (\w+) =\s*\n\s*"([^"]*)"', kt)})
g=lambda k: consts[k]
NS_SOAP,NS_V4,NS_WSSE,NS_WSU,NS_DS,NS_EC=[g(k) for k in ['NS_SOAP','NS_V4','NS_WSSE','NS_WSU','NS_DS','NS_EC']]
ALG_EXC_C14N,ALG_RSA,ALG_SHA=g('ALG_EXC_C14N'),g('ALG_RSA_SHA256'),g('ALG_SHA256')
ENC_B64,VT=g('ENC_BASE64'),g('VT_X509V3')
def esc(v): return v.replace('&','&amp;').replace('<','&lt;').replace('"','&quot;').replace('\t','&#x9;').replace('\n','&#xA;').replace('\r','&#xD;')
def v4el(name,attrs): return f'<v4:{name}'+''.join(f' {k}="{esc(v)}"' for k,v in sorted(attrs.items()))+f'></v4:{name}>'
def body(bid,h,d): return (f'<soapenv:Body xmlns:soapenv="{NS_SOAP}" xmlns:v4="{NS_V4}" xmlns:wsu="{NS_WSU}" wsu:Id="{esc(bid)}">'
    f'<v4:Trzba>{h}{d}</v4:Trzba></soapenv:Body>')
def si(bid,dg): return (f'<ds:SignedInfo xmlns:ds="{NS_DS}" xmlns:soapenv="{NS_SOAP}" xmlns:v4="{NS_V4}">'
    f'<ds:CanonicalizationMethod Algorithm="{ALG_EXC_C14N}"><ec:InclusiveNamespaces xmlns:ec="{NS_EC}" PrefixList="soapenv v4"></ec:InclusiveNamespaces></ds:CanonicalizationMethod>'
    f'<ds:SignatureMethod Algorithm="{ALG_RSA}"></ds:SignatureMethod><ds:Reference URI="#{esc(bid)}">'
    f'<ds:Transforms><ds:Transform Algorithm="{ALG_EXC_C14N}"><ec:InclusiveNamespaces xmlns:ec="{NS_EC}" PrefixList="v4"></ec:InclusiveNamespaces></ds:Transform></ds:Transforms>'
    f'<ds:DigestMethod Algorithm="{ALG_SHA}"></ds:DigestMethod><ds:DigestValue>{dg}</ds:DigestValue></ds:Reference></ds:SignedInfo>')
def env(ids,cert,sinfo,sig,b): return ('<?xml version="1.0" encoding="UTF-8"?>'
    f'<soapenv:Envelope xmlns:soapenv="{NS_SOAP}" xmlns:v4="{NS_V4}"><soapenv:Header>'
    f'<wsse:Security xmlns:wsse="{NS_WSSE}" xmlns:wsu="{NS_WSU}">'
    f'<wsse:BinarySecurityToken EncodingType="{ENC_B64}" ValueType="{VT}" wsu:Id="{ids[1]}">{cert}</wsse:BinarySecurityToken>'
    f'<ds:Signature xmlns:ds="{NS_DS}" Id="{ids[2]}">{sinfo}<ds:SignatureValue>{sig}</ds:SignatureValue>'
    f'<ds:KeyInfo Id="{ids[3]}"><wsse:SecurityTokenReference wsu:Id="{ids[4]}"><wsse:Reference URI="#{ids[1]}" ValueType="{VT}"/></wsse:SecurityTokenReference></ds:KeyInfo>'
    f'</ds:Signature></wsse:Security></soapenv:Header>{b}</soapenv:Envelope>')
# kontrola, že šablony v Kotlinu obsahují stejné literály jako tento přepis
for frag in ['PrefixList=\\"soapenv v4\\"','PrefixList=\\"v4\\"','<v4:Trzba>$hlavickaElement$dataElement</v4:Trzba>','wsu:Id=\\"${escapeAttr(bodyId)}\\">']:
    assert frag in kt, frag
NS={'soapenv':NS_SOAP,'ds':NS_DS,'v4':NS_V4}
pw=open(os.path.join(SRC,'rozbalene/CAEET_Playground_2026_v1/password_pokladni_cert_playground.txt')).read().strip()
key,cert,_=pkcs12.load_key_and_certificates(open(os.path.join(SRC,'rozbalene/CAEET_Playground_2026_v1/CA_EET-Playground-CZ00000019.p12'),'rb').read(),pw.encode())
from cryptography.hazmat.primitives.serialization import Encoding
certb64=base64.b64encode(cert.public_bytes(Encoding.DER)).decode()
# 1) nová tržba z "modelu" (EetFormat: čas v Europe/Prague, částka 2 des. místa)
now=datetime.datetime(2027,1,7,14,32,5,tzinfo=datetime.timezone(datetime.timedelta(hours=1)))
h={'uuid_zpravy':str(uuid.uuid4()),'dat_odesl':now.isoformat(),'prvni_zaslani':'true'}
d={'eic_popl':'CZ00000019','id_jednotky':'181','id_pokl':'MOBIL1','porad_cis':'2710000123','dat_trzby':now.isoformat(),'celk_trzba':'450.00'}
ids=('id-'+'A'*32,'X509-'+'B'*32,'SIG-'+'C'*32,'KI-'+'D'*32,'STR-'+'E'*32)
b=body(ids[0],v4el('Hlavicka',h),v4el('Data',d))
dg=base64.b64encode(hashlib.sha256(b.encode()).digest()).decode()
s=si(ids[0],dg)
sig=base64.b64encode(key.sign(s.encode(),padding.PKCS1v15(),hashes.SHA256())).decode()
xml=env(ids,certb64,s,sig,b)
doc=etree.fromstring(xml.encode())
# server-side c14n našeho dokumentu musí dát přesně podepsané bajty
srv_body=etree.tostring(doc.find('.//soapenv:Body',NS),method='c14n',exclusive=True,inclusive_ns_prefixes=['v4']).decode()
srv_si=etree.tostring(doc.find('.//ds:SignedInfo',NS),method='c14n',exclusive=True,inclusive_ns_prefixes=['soapenv','v4']).decode()
print('body c14n == template:', srv_body==b)
assert srv_body==b, 'c14n Body neodpovídá šabloně'
print('signedinfo c14n == template:', srv_si==s)
assert srv_si==s, 'c14n SignedInfo neodpovídá šabloně'
cert.public_key().verify(base64.b64decode(sig), srv_si.encode(), padding.PKCS1v15(), hashes.SHA256()); print('signature verifies over server c14n: True')
# XSD validace e-tržby
xsd=etree.XMLSchema(etree.parse(os.path.join(SRC,'eet.gov.cz/EETXMLSchema.xsd.xml')))
trzba=doc.find('.//v4:Trzba',NS)
xsd_ok=xsd.validate(etree.fromstring(etree.tostring(trzba)))
print('XSD valid:', xsd_ok, xsd.error_log.last_error)
assert xsd_ok, 'e-tržba neprošla XSD'
print('size bytes:', len(xml.encode()))
assert len(xml.encode()) <= 12000, 'zpráva přesahuje 12 000 B (LIMIT_ZPRAVY_B)'
print('OK')
