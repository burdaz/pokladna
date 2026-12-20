#!/usr/bin/env python3
"""Nezávislé ověření exportu CSV verze 1 (docs/35 kap. 7, 12). Jen stdlib.

Kontroluje: BOM, CRLF, hlavičku (47 sloupců verze 1), tvar polí (texty v uvozovkách, čísla, částky
`-?[0-9]+,[0-9]{2}`, časy ISO s offsetem Prahy), úplnost a souvislost řady (každé číslo jednou, `porad_cis` ==
RRZNNNNNNN, pořadí bez mezer) a neutralizaci textů STEJNÝM algoritmem jako kap. 7.5 (core/export/Csv.kt):
neutralizuj(hodnota) == hodnota pro každé textové pole (idempotence, žádné řídicí znaky ani Cf, apostrof před `= + - @`).

Použití: .venv/bin/python tools/export-verify/verify_export.py soubor.csv [...]
         .venv/bin/python tools/export-verify/verify_export.py --selftest
Exit 0 = v pořádku, 1 = porušení, 2 = chyba použití.
"""
import re
import sys

SLOUPCE = [
    "typ_radku", "porad_cis", "rok", "z", "poradi", "stav_cisla", "ucel", "pridelen", "uzavren",
    "duvod_propadnuti", "qr_po_restartu", "zaevidovano_jako", "qr_puvodni_porad", "rezervace_qr_kc",
    "rezervace_celkem_kc", "typ_trzby", "dat_trzby", "celk_trzba_kc", "hotove_kc", "prevod_kc", "eic_popl",
    "id_jednotky", "id_pokl", "stav_eet", "pok", "dat_prij", "prijeti_po_s", "odchylka_casu_s", "pocet_pokusu",
    "prvni_pokus_odesl", "prvni_pokus_vysledek", "prvni_pokus_blokovan", "prijato_uuid", "prijato_dat_odesl",
    "prijato_transaction_id", "posledni_vysledek", "varovani_fs", "puvodni_porad_cis", "duvod_bez_vazby",
    "polozky", "cas_udalosti", "z_puvodni", "konec_stare_rady", "prvni_nove_rady", "duvod_udalosti", "neuplne",
    "info",
]
TEXT = {
    "typ_radku", "porad_cis", "stav_cisla", "ucel", "duvod_propadnuti", "zaevidovano_jako", "qr_puvodni_porad",
    "typ_trzby", "eic_popl", "id_pokl", "stav_eet", "pok", "prvni_pokus_vysledek", "prijato_uuid",
    "prijato_transaction_id", "posledni_vysledek", "varovani_fs", "puvodni_porad_cis", "duvod_bez_vazby", "polozky",
    "konec_stare_rady", "prvni_nove_rady", "duvod_udalosti", "info",
}
CISLO = {
    "rok", "z", "poradi", "qr_po_restartu", "id_jednotky", "prijeti_po_s", "odchylka_casu_s", "pocet_pokusu",
    "prvni_pokus_blokovan", "z_puvodni", "neuplne",
}
CASY = {"pridelen", "uzavren", "dat_trzby", "dat_prij", "prvni_pokus_odesl", "prijato_dat_odesl", "cas_udalosti"}
CASTKY = {"rezervace_qr_kc", "rezervace_celkem_kc", "celk_trzba_kc", "hotove_kc", "prevod_kc"}
SLOUPCE_UZ = [
    "typ_radku", "id", "vytvoreno", "trzba_po", "trzba_do", "cas_od", "cas_do", "pocet_prodeju", "pocet_storen",
    "prodej_hotove_kc", "prodej_qr_kc", "storno_hotove_kc", "storno_prevod_kc", "vratky_bez_vazby_kc",
    "pocet_propadlych", "eet_potvrzeno", "eet_ceka", "eet_odmitnuto", "fronta_ceka", "fronta_odmitnuto",
    "fronta_po24h", "fronta_po48h", "fronta_blokace", "hotovost_pocatek_kc", "hotovost_konec_kc",
    "rozdil_hotovosti_kc", "verze", "info",
]
UZ_TEXT = {"typ_radku", "fronta_blokace", "info"}
UZ_CASY = {"vytvoreno", "cas_od", "cas_do"}
UZ_CASTKY = {n for n in SLOUPCE_UZ if n.endswith("_kc")}
UZ_CISLO = set(SLOUPCE_UZ) - UZ_TEXT - UZ_CASY - UZ_CASTKY
TYPY_RADKU = {"EXPORT", "CISLO", "PRECHOD_Z", "KONCE_RAD", "POTVRZENI_CASU"}

RE_CISLO = re.compile(r"-?[0-9]+")
RE_CASTKA = re.compile(r"-?[0-9]+,[0-9]{2}")
RE_CAS = re.compile(r"[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}\+0[12]:00")
NEBEZPECNE = set("=+-@\t\r\n＝＋－＠")

# Pevná tabulka kategorií Unicode 15.1 (UnicodeData.txt 15.1.0) – stejná jako core/export/UnicodeTabulka.kt; nezávisí
# na verzi Pythonu ani platformy (docs/35 kap. 7.5). Dvojice (od, do) včetně.
CF = [
    (0x00AD, 0x00AD), (0x0600, 0x0605), (0x061C, 0x061C), (0x06DD, 0x06DD), (0x070F, 0x070F), (0x0890, 0x0891),
    (0x08E2, 0x08E2), (0x180E, 0x180E), (0x200B, 0x200F), (0x202A, 0x202E), (0x2060, 0x2064), (0x2066, 0x206F),
    (0xFEFF, 0xFEFF), (0xFFF9, 0xFFFB), (0x110BD, 0x110BD), (0x110CD, 0x110CD), (0x13430, 0x1343F),
    (0x1BCA0, 0x1BCA3), (0x1D173, 0x1D17A), (0xE0001, 0xE0001), (0xE0020, 0xE007F),
]
ZS = [
    (0x0020, 0x0020), (0x00A0, 0x00A0), (0x1680, 0x1680), (0x2000, 0x200A), (0x202F, 0x202F), (0x205F, 0x205F),
    (0x3000, 0x3000),
]


def v_rozsahu(tabulka, cp):
    return any(od <= cp <= do for od, do in tabulka)


def neutralizuj(s):
    """Kroky 1–4 z kap. 7.5 (uvozovky přidává zapisovač): surogáty, řídicí/Zl/Zp, Cf, apostrof."""
    out = []
    for ch in s:
        cp = ord(ch)
        if 0xD800 <= cp <= 0xDFFF:
            out.append("�")
        elif cp < 0x20 or 0x7F <= cp <= 0x9F or cp in (0x2028, 0x2029):  # C0, C1 (Cc), Zl, Zp
            out.append(" ")
        elif v_rozsahu(CF, cp):
            continue
        else:
            out.append(ch)
    vysledek = "".join(out)
    prvni = next((c for c in vysledek if not (c == " " or v_rozsahu(ZS, ord(c)))), None)
    if prvni is not None and prvni in NEBEZPECNE:
        vysledek = "'" + vysledek
    return vysledek


def parsuj(data):
    """Vrátí (radky) jako seznam seznamů (hodnota, uvozeno); chyby formátu = ValueError."""
    if not data.startswith(b"\xef\xbb\xbf"):
        raise ValueError("chybí UTF-8 BOM")
    text = data[3:].decode("utf-8")
    radky, pole, buf = [], [], []
    uvozeno = v_uvozovkach = False
    i = 0

    def konec_pole():
        nonlocal buf, uvozeno
        pole.append(("".join(buf), uvozeno))
        buf, uvozeno = [], False

    while i < len(text):
        c = text[i]
        if v_uvozovkach:
            if c == '"':
                if i + 1 < len(text) and text[i + 1] == '"':
                    buf.append('"')
                    i += 1
                else:
                    v_uvozovkach = False
            else:
                buf.append(c)
        elif c == '"':
            if buf or uvozeno:
                raise ValueError("uvozovka uprostřed pole")
            v_uvozovkach = uvozeno = True
        elif c == ";":
            konec_pole()
        elif c == "\r":
            if text[i + 1:i + 2] != "\n":
                raise ValueError("CR bez LF")
            konec_pole()
            radky.append(pole)
            pole = []
            i += 1
        elif c == "\n":
            raise ValueError("LF bez CR (řádky musí končit CRLF)")
        else:
            buf.append(c)
        i += 1
    if v_uvozovkach or pole or buf:
        raise ValueError("soubor nekončí CRLF nebo má neuzavřené uvozovky")
    return radky


def over(data):
    """Seznam nálezů (prázdný = v pořádku)."""
    chyby = []
    try:
        radky = parsuj(data)
    except ValueError as e:
        return [str(e)]
    if not radky:
        return ["prázdný soubor"]
    hlavicka = [h for h, _ in radky[0]]
    uzaverky = hlavicka == SLOUPCE_UZ
    if hlavicka != SLOUPCE and not uzaverky:
        return ["hlavička neodpovídá verzi 1 (47 sloupců čísel nebo 28 sloupců uzávěrek)"]
    sloupce, text, cisla, casy, castky = (
        (SLOUPCE_UZ, UZ_TEXT, UZ_CISLO, UZ_CASY, UZ_CASTKY) if uzaverky else (SLOUPCE, TEXT, CISLO, CASY, CASTKY)
    )
    radky = radky[1:]
    for n, r in enumerate(radky, start=2):
        if len(r) != len(sloupce):
            chyby.append(f"řádek {n}: {len(r)} polí místo {len(sloupce)}")
            continue
        for nazev, (hodnota, uvozeno) in zip(sloupce, r):
            misto = f"řádek {n}, {nazev}"
            if nazev in text:
                if not hodnota and not uvozeno:
                    continue  # chybějící hodnota
                if not uvozeno:
                    chyby.append(f"{misto}: text bez uvozovek")
                elif neutralizuj(hodnota) != hodnota:
                    chyby.append(f"{misto}: neneutralizovaný text")
            elif uvozeno:
                chyby.append(f"{misto}: číselné nebo časové pole v uvozovkách")
            elif not hodnota:
                continue
            elif nazev in cisla and not RE_CISLO.fullmatch(hodnota):
                chyby.append(f"{misto}: neplatné číslo")
            elif nazev in castky and not RE_CASTKA.fullmatch(hodnota):
                chyby.append(f"{misto}: neplatná částka")
            elif nazev in casy and not RE_CAS.fullmatch(hodnota):
                chyby.append(f"{misto}: neplatný čas")
    if chyby:
        return chyby
    if uzaverky:
        typy = [r[0][0] for r in radky]
        if not typy or typy[0] != "EXPORT" or any(t != "UZAVERKA" for t in typy[1:]):
            chyby.append("uzávěrky: první řádek EXPORT, další UZAVERKA")
        elif not radky[0][-1][0].startswith("format=pokladna-uzaverky;verze=1;"):
            chyby.append("uzávěrky: metadata nezačínají format=pokladna-uzaverky;verze=1")
        return chyby
    radky = [{k: v for k, (v, _) in zip(SLOUPCE, r)} for r in radky]
    return chyby + over_obsah(radky)


def over_obsah(radky):
    chyby = []
    if not radky or radky[0]["typ_radku"] != "EXPORT":
        return ["první datový řádek musí být EXPORT"]
    meta = radky[0]["info"]
    if not meta.startswith("format=pokladna-export;verze=1;"):
        chyby.append("metadata: chybí format=pokladna-export;verze=1")
    if "neutralizace=apostrof" not in meta:
        chyby.append("metadata: chybí neutralizace=apostrof")
    stav = re.search(r";stav=(uplny|neuplny|prubezny);", meta)
    if not stav:
        chyby.append("metadata: chybí stav")
    videno = set()
    posledni = {}
    for n, r in enumerate(radky[1:], start=3):
        if r["typ_radku"] not in TYPY_RADKU - {"EXPORT"}:
            chyby.append(f"řádek {n}: neznámý typ_radku {r['typ_radku']!r}")
            continue
        if r["typ_radku"] == "KONCE_RAD":
            m = re.fullmatch(r"rady=((?:[0-9]{10})(?:,[0-9]{10}){0,15})?", r["info"])
            if not m:
                chyby.append(f"řádek {n}: KONCE_RAD s neplatným info")
            elif not m.group(1) and r["neuplne"] != "1":
                chyby.append(f"řádek {n}: KONCE_RAD bez čísel smí být jen s neuplne=1")
        if r["typ_radku"] != "CISLO":
            continue
        porad = r["porad_cis"]
        if porad in videno:
            chyby.append(f"řádek {n}: číslo {porad} podruhé")
        videno.add(porad)
        rok, z, poradi = int(r["rok"]), int(r["z"]), int(r["poradi"])
        if porad != f"{rok % 100:02d}{z}{poradi:07d}":
            chyby.append(f"řádek {n}: porad_cis {porad} neodpovídá roku, Z a pořadí")
        if stav and stav.group(1) != "prubezny":  # průběžný export čísla filtruje podle času
            if poradi != posledni.get((rok, z), 0) + 1:
                chyby.append(f"řádek {n}: mezera v řadě {rok}/{z} před pořadím {poradi}")
            posledni[(rok, z)] = poradi
        for sloupec in ("celk_trzba_kc", "hotove_kc", "prevod_kc"):
            if r["typ_trzby"] and not r[sloupec]:
                chyby.append(f"řádek {n}: chybí {sloupec}")
        # umělý pokus z obnovy ze zálohy (docs/43 kap. 2.5): bez času a bez započtení do `pocet_pokusu`
        if r["prvni_pokus_vysledek"] == "DOPLNENO_OBNOVOU" and r["prvni_pokus_odesl"]:
            chyby.append(f"řádek {n}: DOPLNENO_OBNOVOU musí mít prázdné prvni_pokus_odesl")
        if r["posledni_vysledek"] == "DOPLNENO_OBNOVOU" and r["prvni_pokus_vysledek"] != "DOPLNENO_OBNOVOU":
            chyby.append(f"řádek {n}: posledni_vysledek DOPLNENO_OBNOVOU jen s umělým prvním pokusem")
    return chyby


def selftest():
    """Samotest: neutralizace a vynucení chyb na zkažené kopii golden souboru (v paměti)."""
    pripady = {
        "=1+1": "'=1+1", "​=1": "'=1", " =cmd": "' =cmd", "\u0085=x": "' =x", " @x": "' @x",
        "＝1": "'＝1", "abc=1": "abc=1", "\U000e0001=x": "'=x", "\t=x": "' =x", "a​b": "ab", "࢐=1": "'=1", "࢑@": "'@", "  x": "  x",
    }
    for vstup, ocekavano in pripady.items():
        if neutralizuj(vstup) != ocekavano:
            print(f"samotest: neutralizuj({vstup!r}) = {neutralizuj(vstup)!r}, čekáno {ocekavano!r}")
            return 1
        if neutralizuj(ocekavano) != ocekavano:
            print(f"samotest: není idempotentní pro {ocekavano!r}")
            return 1
    hlavicka = ";".join(SLOUPCE) + "\r\n"
    meta = '"EXPORT"' + ";" * (len(SLOUPCE) - 1) +'"format=pokladna-export;verze=1;stav=uplny;neutralizace=apostrof"\r\n'
    zaklad = ("﻿" + hlavicka + meta).encode("utf-8")
    if over(zaklad):
        print("samotest: minimální soubor má projít", over(zaklad))
        return 1
    n = len(SLOUPCE_UZ)
    meta_uz = '"EXPORT"' + ";" * (n - 1) + '"format=pokladna-uzaverky;verze=1;prostredi=PLAYGROUND;pocet=1"\r\n'
    radek_uz = ('"UZAVERKA";1;2027-01-15T09:00:00+01:00' + ";" * (n - 3) + "\r\n").replace(";;", ";0;", 0)
    uz = ("﻿" + ";".join(SLOUPCE_UZ) + "\r\n" + meta_uz + radek_uz).encode("utf-8")
    if over(uz):
        print("samotest: minimální soubor uzávěrek má projít", over(uz))
        return 1
    if not over(uz.replace(b";1;2027", b";x;2027", 1)):
        print("samotest: neplatné číslo v uzávěrkách má selhat")
        return 1
    zkazene = {
        "bez BOM": zaklad[3:],
        "LF místo CRLF": zaklad.replace(b"\r\n", b"\n"),
        "špatná hlavička": zaklad.replace(b"typ_radku", b"typ_radka", 1),
        "neneutralizovaný text": ("﻿" + hlavicka + meta.replace('"format=', '"=format=', 1)).encode(),
        "kratší řádek": zaklad + b'"CISLO";"2600000001"\r\n',
    }
    for popis, data in zkazene.items():
        if not over(data):
            print(f"samotest: '{popis}' má selhat")
            return 1
    print("samotest: OK")
    return 0


def main(argv):
    if argv == ["--selftest"]:
        return selftest()
    if not argv:
        print(__doc__)
        return 2
    kod = 0
    for soubor in argv:
        with open(soubor, "rb") as f:
            chyby = over(f.read())
        if chyby:
            kod = 1
            for ch in chyby[:50]:
                print(f"{soubor}: {ch}")
        else:
            print(f"{soubor}: OK")
    return kod


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
