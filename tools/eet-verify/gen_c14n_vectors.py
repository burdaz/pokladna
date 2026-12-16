"""Testovací vektory exc-c14n pro `ExcC14n` (docs/37 kap. 5.4): orákulum lxml (libxml2).

Použití (z kořene repa):
    .venv/bin/python tools/eet-verify/gen_c14n_vectors.py                 # zdroj Kotlinu na stdout
    .venv/bin/python tools/eet-verify/gen_c14n_vectors.py --kontrola \\
        eet/src/commonTest/kotlin/cz/ok3nko/eet/xml/C14nVektory.kt           # shoda commitnutého souboru

Výstup je zdroj `C14nVektory.kt` (commonTest); soubor se do repa ukládá ručně (Write), skript nic nepřepisuje.
`--kontrola` ověří, že commitnutý soubor odpovídá vektorům i lxml (kód 0 = shoda, 1 = rozdíl, 2 = chyba použití).

Obsah:
  1. ODPOVEDI – surová těla odpovědí PG z kroku 0 (`vektory/odpovedi-pg/*.xml`, bajty beze změny jako Base64
     + SHA-256); u podepsaných kanonické bajty `soapenv:Body` (reference) a `SignedInfo` z lxml exc-c14n.
     Kontroly: SHA-256(c14n Body) = DigestValue v dokumentu (= co podepsala FS); žádné EIČ (`CZ` + 8–10 číslic).
  2. OKRAJE – malé textové XML pokrývající profil kroku 0 (výchozí NS, `xmlns=""`, předeklarace, nepoužité
     deklarace, alias URI, řazení, escapování, normalizace konců řádků a atributů, bílé uzly, `xml:*` na předcích,
     apex s předky, Unicode). `apex` = pořadí prvku v dokumentu (pre-order, kořen 0).
"""
import argparse
import base64
import glob
import hashlib
import os
import re
import sys

from lxml import etree

KOREN = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ADR_ODPOVEDI = os.path.join(KOREN, 'tools', 'eet-verify', 'vektory', 'odpovedi-pg')

NS_SOAP = 'http://schemas.xmlsoap.org/soap/envelope/'
NS_DS = 'http://www.w3.org/2000/09/xmldsig#'
RE_EIC = re.compile(rb'CZ[0-9]{8,10}')

# (název, XML, apex). Vstup je text XML (Python str → UTF-8); \r a \t doslovně (normalizace parseru).
OKRAJE = [
    ('vychozi_ns',
     '<r xmlns="urn:a"><a><b/></a></r>', 1),
    ('xmlns_prazdny_pod_vychozim',
     '<r xmlns="urn:a"><a><b xmlns=""><c/></b></a></r>', 1),
    ('xmlns_prazdny_apex',
     '<r xmlns="urn:a"><a><b xmlns=""><c/></b></a></r>', 2),
    ('xmlns_prazdny_pres_prefixovany',
     '<a xmlns="urn:1"><p:b xmlns:p="urn:p"><c xmlns=""/></p:b></a>', 0),
    ('str_jako_keyinfo',
     '<r xmlns:w="urn:w"><Sig xmlns="urn:ds"><KI><w:STR xmlns=""><w:Ref URI="#x"/></w:STR></KI></Sig></r>', 1),
    ('predeklarace_prefixu',
     '<p:r xmlns:p="urn:1"><p:a><p:b xmlns:p="urn:2"><p:c xmlns:p="urn:1"/></p:b></p:a></p:r>', 1),
    ('zmena_vychoziho',
     '<a xmlns="urn:1"><b xmlns="urn:2"><c xmlns="urn:1"/></b></a>', 0),
    ('vychozi_az_u_potomka',
     '<a xmlns="urn:1" xmlns:p="urn:p"><p:b><c/></p:b></a>', 1),
    ('nepouzite_deklarace',
     '<r xmlns:x="urn:x" xmlns:y="urn:y"><a xmlns:z="urn:z" xmlns:q="urn:q" q:at="1"><b/></a></r>', 1),
    ('alias_uri_soap_soapenv',
     '<soapenv:E xmlns:soap="urn:s" xmlns:soapenv="urn:s"><soapenv:B><soap:X/><soapenv:Y/></soapenv:B>'
     '</soapenv:E>', 1),
    ('stejny_prefix_prvek_atribut',
     '<r xmlns:p="urn:p"><p:a p:x="1"><p:b p:y="2"/></p:a></r>', 1),
    ('razeni_atributu_a_ns',
     '<a xmlns:b="urn:b" xmlns:a="urn:a" z="1" b:y="2" a:y="3" a:x="4" y="5"/>', 0),
    ('razeni_podle_uri_ne_prefixu',
     '<e xmlns:z="urn:a" xmlns:a="urn:z" a:k="1" z:k="2" k="3"/>', 0),
    ('razeni_velka_mala',
     '<a xmlns:p="urn:a" xmlns:Q="urn:B" p:x="1" Q:x="2" b="3" B="4" _="5"/>', 0),
    ('escapovani',
     '<a at="&amp;&lt;&gt;&quot;\'&#9;&#10;&#13;">&amp;&lt;&gt;"\'&#13;&#9;\t</a>', 0),
    ('apostrofy_v_atributu',
     '<a b=\'x"y\' c="\'"/>', 0),
    ('normalizace_atributu',
     '<a at="x\ty\nz\r\nw\rv" bt="&#9;&#10;&#13;&#32;"/>', 0),
    ('normalizace_koncu_radku',
     '<a>l1\r\nl2\rl3\n\r\n</a>', 0),
    ('bile_uzly',
     '<r>\n  <a>\n    <b> </b>\n\t<c/>\n  </a>\n</r>', 1),
    ('xml_atributy_na_predcich',
     '<r xml:lang="cs" xml:space="preserve"><a><b/></a></r>', 1),
    ('apex_hluboko_s_predky',
     '<r xmlns="urn:d" xmlns:p="urn:p"><m><p:n><k p:at="1"/></p:n></m></r>', 2),
    ('prazdne_hodnoty',
     '<a b=""><c></c></a>', 0),
    ('unicode',
     '<a t="žluťoučký &#x1F600;">kůň 😀 &#x10FFFF;</a>', 0),
    ('signedinfo_jako_odpoved',
     '<Envelope xmlns:ds="urn:ds"><Signature xmlns="urn:ds">\n<SignedInfo>\n  <M A="x"/>\n  <R URI="#B">\n'
     '    <T><X A="y"/></T>\n  </R>\n</SignedInfo>\n    <V>v</V></Signature></Envelope>', 2),
]


def parser():
    return etree.XMLParser(resolve_entities=False, no_network=True, load_dtd=False, huge_tree=False,
                           remove_blank_text=False, remove_comments=False, remove_pis=False)


def exc_c14n(el):
    return etree.tostring(el, method='c14n', exclusive=True, with_comments=False)


def prvky(doc):
    return [e for e in doc.iter() if isinstance(e.tag, str)]


def odpovedi():
    out = []
    for cesta in sorted(glob.glob(os.path.join(ADR_ODPOVEDI, '*.xml'))):
        raw = open(cesta, 'rb').read()
        nazev = os.path.splitext(os.path.basename(cesta))[0]
        if RE_EIC.search(raw):
            raise SystemExit(f'{nazev}: vektor obsahuje EIČ – do repa nepatří (docs/37 Q3)')
        doc = etree.fromstring(raw, parser())
        sis = doc.findall(f'.//{{{NS_DS}}}SignedInfo')
        body = signed_info = None
        if sis:
            if len(sis) != 1:
                raise SystemExit(f'{nazev}: SignedInfo není právě 1')
            bodies = doc.findall(f'{{{NS_SOAP}}}Body')
            if len(bodies) != 1:
                raise SystemExit(f'{nazev}: Body není právě 1')
            body = exc_c14n(bodies[0])
            signed_info = exc_c14n(sis[0])
            dv = sis[0].find(f'.//{{{NS_DS}}}DigestValue').text
            if base64.b64encode(hashlib.sha256(body).digest()).decode() != dv:
                raise SystemExit(f'{nazev}: SHA-256(c14n Body) ≠ DigestValue')
        out.append((nazev, raw, body, signed_info))
    if not out:
        raise SystemExit(f'žádné vektory v {ADR_ODPOVEDI}')
    return out


def okraje():
    out = []
    for nazev, xml, apex in OKRAJE:
        doc = etree.fromstring(xml.encode('utf-8'), parser())
        out.append((nazev, xml, apex, exc_c14n(prvky(doc)[apex]).decode('utf-8')))
    return out


def kt_znaky(s):
    """Escapované znaky řetězcového literálu Kotlinu (každý prvek je celek, dělit jde jen mezi nimi).

    Znaky mimo ASCII jako `${Char(0x…)}` (UTF-16, páry surrogátů), ne `\\u…`: soubor je čistě ASCII a escape
    `\\u` by při ručním přenosu výstupu (Write) mohl být nahrazen samotným znakem.
    """
    out = []
    for ch in s:
        cp = ord(ch)
        if ch in '\\"$':
            out.append('\\' + ch)
        elif ch == '\n':
            out.append('\\n')
        elif ch == '\r':
            out.append('\\r')
        elif ch == '\t':
            out.append('\\t')
        elif 0x20 <= cp < 0x7F:
            out.append(ch)
        elif cp < 0x10000:
            out.append(f'${{Char(0x{cp:04X})}}')
        else:
            v = cp - 0x10000
            out.append(f'${{Char(0x{0xD800 + (v >> 10):04X})}}${{Char(0x{0xDC00 + (v & 0x3FF):04X})}}')
    return out


def kt_argument(jmeno, s, sirka=90, odsazeni=12):
    """`jmeno = "…",` – dlouhý literál na dalších řádcích po částech spojených `+` (ktlint/detekt: řádek ≤ 120)."""
    if s is None:
        return f'{" " * odsazeni}{jmeno} = null,'
    znaky = kt_znaky(s)
    casti, akt = [], ''
    for z in znaky:
        if len(akt) + len(z) > sirka:
            casti.append(akt)
            akt = ''
        akt += z
    casti.append(akt)
    radky = [f'{" " * odsazeni}{jmeno} = "{casti[0]}"'] + [f'{" " * (odsazeni + 4)}"{c}"' for c in casti[1:]]
    text = ' +\n'.join(radky) + ','
    if any(len(r) > 120 for r in text.split('\n')):
        raise SystemExit(f'{jmeno}: řádek > 120 znaků, zmenšit šířku')
    return text


def generuj():
    r = []
    p = r.append
    p('// Vygenerováno: .venv/bin/python tools/eet-verify/gen_c14n_vectors.py (docs/37 kap. 5.4). Ručně neupravovat;')
    p('// shodu se zdroji a lxml ověří: gen_c14n_vectors.py --kontrola <tento soubor>.')
    p('package cz.ok3nko.eet.xml')
    p('')
    p('/** Vektory exc-c14n: skutečné odpovědi PG z kroku 0 a okraje profilu; očekávané bajty z lxml (libxml2). */')
    p('internal object C14nVektory {')
    p('')
    p('    /**')
    p('     * Surové tělo odpovědi PG ([b64] = Base64, bajty beze změny, [sha256] hex). U podepsané [body] a [signedInfo] =')
    p('     * exc-c14n `soapenv:Body` a `SignedInfo` z lxml (UTF-8); SHA-256([body]) = DigestValue v dokumentu.')
    p('     */')
    p('    class Odpoved(val nazev: String, val sha256: String, val b64: String, val body: String?, val signedInfo: String?)')
    p('')
    p('    /** Textové XML [xml], prvek [apex] v pořadí dokumentu (kořen 0), [c14n] = exc-c14n z lxml. */')
    p('    class Okraj(val nazev: String, val xml: String, val apex: Int, val c14n: String)')
    p('')
    p('    val ODPOVEDI: List<Odpoved> = listOf(')
    for nazev, raw, body, si in odpovedi():
        p('        Odpoved(')
        p(f'            nazev = "{nazev}",')
        p(f'            sha256 = "{hashlib.sha256(raw).hexdigest()}",')
        p(kt_argument('b64', base64.b64encode(raw).decode(), sirka=96))
        p(kt_argument('body', body.decode('utf-8') if body is not None else None))
        p(kt_argument('signedInfo', si.decode('utf-8') if si is not None else None))
        p('        ),')
    p('    )')
    p('')
    p('    val OKRAJE: List<Okraj> = listOf(')
    for nazev, xml, apex, c in okraje():
        p('        Okraj(')
        p(f'            nazev = "{nazev}",')
        p(kt_argument('xml', xml))
        p(f'            apex = {apex},')
        p(kt_argument('c14n', c))
        p('        ),')
    p('    )')
    p('}')
    return '\n'.join(r) + '\n'


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument('--kontrola', metavar='SOUBOR_KT', help='porovnat se souborem místo výpisu')
    a = ap.parse_args()
    text = generuj()
    if not a.kontrola:
        sys.stdout.write(text)
        return 0
    try:
        stavajici = open(a.kontrola, encoding='utf-8').read()
    except OSError as e:
        print(f'nelze číst {a.kontrola}: {e}', file=sys.stderr)
        return 2
    if stavajici == text:
        print(f'OK: {a.kontrola} odpovídá vektorům a lxml')
        return 0
    s, t = stavajici.split('\n'), text.split('\n')
    for k in range(max(len(s), len(t))):
        x = s[k] if k < len(s) else '<konec>'
        y = t[k] if k < len(t) else '<konec>'
        if x != y:
            print(f'ROZDÍL na řádku {k + 1}:\n  soubor:  {x}\n  očekáv.: {y}', file=sys.stderr)
            break
    return 1


if __name__ == '__main__':
    sys.exit(main())
