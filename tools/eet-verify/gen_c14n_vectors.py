"""Testovací vektory exc-c14n pro `ExcC14n` (docs/37 kap. 5.4): orákulum lxml (libxml2).

Použití (z kořene repa):
    .venv/bin/python tools/eet-verify/gen_c14n_vectors.py                 # zdroj Kotlinu na stdout
    .venv/bin/python tools/eet-verify/gen_c14n_vectors.py --kontrola \\
        eet/src/commonTest/kotlin/cz/ok3nko/eet/xml/C14nVektory.kt           # shoda commitnutého souboru

Výstup je zdroj `C14nVektory.kt` (commonTest); skript sám nic nepřepisuje. Bajtově jistá cesta je přesměrování
`… gen_c14n_vectors.py > eet/src/commonTest/kotlin/cz/ok3nko/eet/xml/C14nVektory.kt`; ruční přenos (editor,
nástroj) ověřit `--kontrola`.
`--kontrola` ověří, že commitnutý soubor odpovídá vektorům i lxml (kód 0 = shoda, 1 = rozdíl, 2 = chyba použití).

Obsah:
  1. ODPOVEDI – surová těla odpovědí PG z kroku 0 (`vektory/odpovedi-pg/*.xml`, bajty beze změny jako Base64
     + SHA-256); u podepsaných kanonické bajty `soapenv:Body` (reference) a `SignedInfo` z lxml exc-c14n.
     Kontroly: SHA-256(c14n Body) = DigestValue v dokumentu (= co podepsala FS); žádné EIČ (`CZ` + 8–10 číslic).
  2. OKRAJE – malé textové XML pokrývající profil kroku 0 (výchozí NS, `xmlns=""`, předeklarace, nepoužité
     deklarace, alias URI, řazení, escapování, normalizace konců řádků a atributů, bílé uzly, `xml:*` na předcích,
     apex s předky, Unicode; prefix jen atributem, deklarace vykreslená o úrovně níž, znakové odkazy CR/TAB/LF,
     Base64 s `&#13;`, prázdné prvky, řazení atributů, `InclusiveNamespaces` jen jako data). `apex` = pořadí prvku
     v dokumentu (pre-order, kořen 0).
  3. NAHODNE – náhodné dokumenty v profilu s pevným semínkem (různé prefixy, alias URI, `xmlns=""`, bílé znaky
     ve značkách, uvozovky, entity a znakové odkazy) – diferenciální srovnání Kotlin × lxml.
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
    # diferenciální okraje (tester, docs/37 kap. 10.1)
    ('prefix_jen_atributem_predeklarovany_u_potomka',
     '<r xmlns:p="urn:1"><a p:x="1"><b xmlns:p="urn:2" p:y="2"><c p:z="3"/></b></a></r>', 1),
    ('prefix_jen_atributem_stejna_predeklarace',
     '<r xmlns:p="urn:1"><a p:x="1"><b xmlns:p="urn:1" p:y="2"><c xmlns:p="urn:2"/></b></a></r>', 1),
    ('dva_prefixy_stejne_uri_prvek_atribut',
     '<r xmlns:p="urn:s" xmlns:q="urn:s"><p:a q:x="1" p:y="2"><q:b p:z="3"/></p:a></r>', 1),
    ('dva_prefixy_stejne_uri_razeni',
     '<a xmlns:q="urn:s" xmlns:p="urn:s" xmlns:r="urn:r" q:b="1" r:a="2" p:a="3"/>', 0),
    ('xmlns_prazdny_u_prefixovaneho_pod_vychozim',
     '<a xmlns="urn:d"><p:b xmlns:p="urn:p" xmlns=""><c/><p:d/></p:b><e/></a>', 0),
    ('xmlns_prazdny_u_prefixovaneho_apex',
     '<a xmlns="urn:d"><p:b xmlns:p="urn:p" xmlns=""><c/><p:d/></p:b><e/></a>', 1),
    ('vychozi_nepouzity_prefixovanym_prvkem_ani_atributem',
     '<p:a xmlns="urn:d" xmlns:p="urn:p" x="1"><b y="2"/></p:a>', 0),
    ('deklarace_o_dve_urovne_vys',
     '<p:r xmlns:p="urn:p" xmlns="urn:d"><a><b><c p:x="1"><p:d/></c></b></a></p:r>', 0),
    ('deklarace_o_dve_urovne_vys_apex_uprostred',
     '<p:r xmlns:p="urn:p" xmlns="urn:d"><a><b><c p:x="1"><p:d/></c></b></a></p:r>', 2),
    ('deklarace_predka_az_u_sourozencu',
     '<r xmlns:p="urn:p"><a><b><p:c><p:d/></p:c><p:e/></b></a></r>', 1),
    ('sourozenci_nepreberou_deklarace',
     '<r><a xmlns="urn:1"/><b/><p:a xmlns:p="urn:1"/><p:a xmlns:p="urn:2"/><c><p:f xmlns:p="urn:2"/></c></r>', 0),
    ('znakove_odkazy_cr_tab_lf',
     '<a x="&#13;&#9;&#10;" y="a&#13;&#10;b&#9;c" z="&#xD;&#xA;&#x9;">&#13;&#9;&#10;x&#13;&#10;y&#xD;</a>', 0),
    ('znakove_odkazy_vs_doslovne',
     '<a x="\t\n\r\n" y="&#9;&#10;&#13;&#10;">\t\n\r\n|&#9;&#10;&#13;&#10;</a>', 0),
    ('specialni_znaky_text_atribut',
     '<a x="&gt;&amp;&lt;&quot;" y=\'"&gt;>\' z="&apos;\'">&gt;&amp;&lt;&quot;"&apos;\'>]&gt;</a>', 0),
    ('base64_s_cr_lf',
     '<v a="QUJD&#13;\nREVG">QUJD&#13;\nREVG&#13;\nR0g=</v>', 0),
    ('base64_s_cr_lf_v_potomcich',
     '<r xmlns="urn:ds"><SignatureValue>QUJD&#13;\nREVG&#13;\n</SignatureValue>'
     '<X509Certificate>\nTUlJ&#xD;\n</X509Certificate></r>', 0),
    ('prazdne_prvky_samouzavrene_vs_par',
     '<r><a/><a></a><a> </a><a\n/><a\t></a\n></r>', 0),
    ('razeni_atributu_uri_a_lokalni_jmeno',
     '<a xmlns:z="urn:a" xmlns:y="urn:b" xmlns:x="urn:a2" y:b="1" z:c="2" x:a="3" z:a="4" c="5" a="6"/>', 0),
    ('razeni_uri_ascii_interpunkce',
     '<a xmlns:a="urn:x-" xmlns:b="urn:x." xmlns:c="urn:x_" xmlns:d="urn:xA" d:k="1" c:k="2" b:k="3" a:k="4"/>', 0),
    ('atributy_bez_ns_a_s_ns_stejne_lokalni',
     '<a xmlns:p="urn:p" p:a="1" a="2" b="3" p:b="4"><b xmlns:q="urn:p" q:b="5" b="6"/></a>', 0),
    ('inclusive_namespaces_jen_data',
     '<ds:SignedInfo xmlns:ds="urn:ds" xmlns:soap="urn:s" xmlns="urn:d"><ds:CanonicalizationMethod '
     'Algorithm="http://www.w3.org/2001/10/xml-exc-c14n#"><ec:InclusiveNamespaces '
     'xmlns:ec="http://www.w3.org/2001/10/xml-exc-c14n#" PrefixList="#default soap"/></ds:CanonicalizationMethod>'
     '</ds:SignedInfo>', 0),
]

# Náhodné dokumenty v profilu (pevné semínko): diferenciální srovnání s lxml. Absolutní URI (relativní lxml odmítne),
# bez `xml:*`, komentářů, PI a CDATA; ']' se nepoužívá (']]>' v textu není well-formed).
NAHODNE_SEMINKO = 20261216
NAHODNE_POCET = 24
N_PREFIXY = ['p', 'q', 'soap', 'soapenv', 'A', '_x', 'p.1']
N_URI = ['urn:a', 'urn:b', 'urn:a:b', 'http://x.cz/n#', 'urn:A', 'urn:a-']
N_LOKALNI = ['a', 'b', 'x', 'Id', 'B', '_', 'a-b', 'a.b']
N_TEXT = ['x', 'Ž', ' ', '\n', '\t', '\r\n', '\r', '&amp;', '&lt;', '>', '&gt;', '"', "'", '&#13;', '&#9;', '&#10;',
          '&#xD;&#xA;', '😀', '&#x1F600;', 'QUJD&#13;\n', '&quot;', '&apos;']
N_HODNOTA = ['x', ' ', '\t', '\n', '\r\n', '\r', '&amp;', '&lt;', '>', '&gt;', '&#9;', '&#10;', '&#13;', '&#32;',
             'ž', '&#x1F600;', '=', '/', '#']
N_BILE = [' ', '\n', '\t', '  ', '\r\n', '\r']


def nahodny_dokument(rnd):
    """(XML, apex): náhodný well-formed dokument v profilu; apex = pořadí prvku (pre-order)."""
    pocet = [0]

    def hodnota(uvozovka):
        out = []
        for _ in range(rnd.randrange(0, 5)):
            f = rnd.choice(N_HODNOTA + ['"', "'"])
            if f == uvozovka:
                f = '&quot;' if f == '"' else '&apos;'
            out.append(f)
        return ''.join(out)

    def prvek(hloubka, rozsah):
        pocet[0] += 1
        polozky = []  # (qName, hodnota) deklarací i atributů
        novy = dict(rozsah)
        deklarovane = set()
        for _ in range(rnd.choice([0, 0, 1, 1, 2, 3])):
            p = rnd.choice(N_PREFIXY + ['', ''])
            if p in deklarovane:
                continue
            deklarovane.add(p)
            uri = '' if p == '' and rnd.random() < 0.3 else rnd.choice(N_URI)
            novy[p] = uri
            polozky.append(('xmlns' if p == '' else 'xmlns:' + p, uri))
        vazane = sorted(p for p, u in novy.items() if p)
        prefix = rnd.choice(vazane) if vazane and rnd.random() < 0.5 else None
        klice = set()
        atributy = []
        for _ in range(rnd.choice([0, 0, 1, 1, 2, 3])):
            loc = rnd.choice(N_LOKALNI)
            ap = rnd.choice(vazane) if vazane and rnd.random() < 0.5 else None
            if (novy[ap] if ap else None, loc) in klice:
                continue
            klice.add((novy[ap] if ap else None, loc))
            atributy.append((ap + ':' + loc) if ap else loc)
        polozky += [(a, None) for a in atributy]
        rnd.shuffle(polozky)
        qname = (prefix + ':' if prefix else '') + rnd.choice(N_LOKALNI)
        tag = ['<', qname]
        for jmeno, h in polozky:
            u = rnd.choice(['"', "'"])
            tag += [rnd.choice(N_BILE), jmeno, '=', u, hodnota(u) if h is None else h, u]
        obsah = []
        for _ in range(rnd.choice([0, 1, 2, 3, 3, 4])):
            if hloubka < 6 and pocet[0] < 10 and rnd.random() < (0.7 if hloubka < 2 else 0.45):
                obsah.append(prvek(hloubka + 1, novy))
            else:
                obsah.append(''.join(rnd.choice(N_TEXT) for _ in range(rnd.randrange(1, 4))))
        if not obsah and rnd.random() < 0.5:
            tag += [rnd.choice(['', ' ', '\n']), '/>']
            return ''.join(tag)
        tag.append('>')
        return ''.join(tag) + ''.join(obsah) + '</' + qname + rnd.choice(['', ' ', '\n']) + '>'

    xml = prvek(0, {})
    return xml, rnd.randrange(pocet[0])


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


def nahodne(pocet=NAHODNE_POCET):
    import random
    rnd = random.Random(NAHODNE_SEMINKO)
    out = []
    for k in range(pocet):
        xml, apex = nahodny_dokument(rnd)
        doc = etree.fromstring(xml.encode('utf-8'), parser())
        out.append((f'n{k:02d}', xml, apex, exc_c14n(prvky(doc)[apex]).decode('utf-8')))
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
    p('')
    p(f'    /** Náhodné dokumenty v profilu (semínko {NAHODNE_SEMINKO}) pro diferenciální srovnání s lxml. */')
    p('    val NAHODNE: List<Okraj> = listOf(')
    for nazev, xml, apex, c in nahodne():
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
