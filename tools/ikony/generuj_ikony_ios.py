#!/usr/bin/env python3
"""Vygeneruje ikony iOS (PNG 1024 × 1024 bez alfa kanálu) z vektorů adaptivní ikony Androidu.

Zdroj pravdy jsou androidí vektory; PNG v iosApp se ručně neupravují:
  androidApp/src/main/res/drawable/ic_launcher_{background,foreground}.xml  → AppIcon (Release, produkce)
  androidApp/src/debug/res/drawable/ic_launcher_{background,foreground}.xml → AppIconTest (Debug, test)

Výřez: z plátna 108 dp ukazuje launcher Androidu středových 72 dp (18–90), stejný čtverec je celá ikona
iOS. Rohy zaobluje až systém. Umí jen to, co vektory používají (plné barvy, příkazy M L H V Z); na cokoli
jiného skončí chybou, aby se ikona potichu nerozešla s Androidem. Jen standardní knihovna.

Použití:
  .venv/bin/python tools/ikony/generuj_ikony_ios.py             # přepíše PNG
  .venv/bin/python tools/ikony/generuj_ikony_ios.py --kontrola  # jen porovná PNG s vektory (exit 1 při rozdílu)
"""
import re
import struct
import sys
import xml.etree.ElementTree as ET
import zlib
from pathlib import Path

KOREN = Path(__file__).resolve().parents[2]
KATALOG = KOREN / "iosApp/iosApp/Assets.xcassets"
SADY = {"main": "AppIcon", "debug": "AppIconTest"}

VELIKOST = 1024
PLATNO = 108.0
VYREZ_OD, VYREZ_STRANA = 18.0, 72.0
PODRADKY = 8  # vyhlazení svisle; vodorovně se pokrytí počítá přesně

ANDROID = "{http://schemas.android.com/apk/res/android}"
ATRIBUTY_VEKTORU = {ANDROID + a for a in ("width", "height", "viewportWidth", "viewportHeight")}
ATRIBUTY_CESTY = {ANDROID + a for a in ("fillColor", "pathData")}


def body_cesty(data):
    """Rozloží pathData na uzavřené mnohoúhelníky v dp."""
    tokeny = re.findall(r"[A-Za-z]|-?(?:\d+\.?\d*|\.\d+)", data)
    if re.sub(r"[\s,]", "", data) != "".join(tokeny):
        raise ValueError(f"nečitelná pathData: {data}")
    cesty, body, x, y, i, prikaz = [], [], 0.0, 0.0, 0, None
    while i < len(tokeny):
        if tokeny[i].isalpha():
            prikaz = tokeny[i]
            i += 1
            if prikaz in "Zz":
                cesty.append(body)
                x, y = body[0]
                body, prikaz = [], None
                continue
        if prikaz is None or prikaz not in "MLHVmlhv":
            raise ValueError(f"nepodporovaný příkaz „{prikaz}“ v pathData: {data}")
        if not body and prikaz not in "Mm":
            raise ValueError(f"cesta nezačíná příkazem M v pathData: {data}")
        rel = prikaz.islower()
        if prikaz in "Hh":
            x = float(tokeny[i]) + (x if rel else 0)
            i += 1
        elif prikaz in "Vv":
            y = float(tokeny[i]) + (y if rel else 0)
            i += 1
        else:
            if prikaz in "Mm" and body:
                raise ValueError(f"neuzavřená cesta v pathData: {data}")
            x, y = float(tokeny[i]) + (x if rel else 0), float(tokeny[i + 1]) + (y if rel else 0)
            i += 2
            prikaz = {"M": "L", "m": "l"}.get(prikaz, prikaz)
        body.append((x, y))
    if body:
        raise ValueError(f"neuzavřená cesta v pathData: {data}")
    return cesty


def nacti_vektor(soubor):
    """Vrátí [(barva RGB, mnohoúhelníky)] v pořadí kreslení."""
    vektor = ET.parse(soubor).getroot()
    rozmery = [float(vektor.get(ANDROID + a, 0)) for a in ("viewportWidth", "viewportHeight")]
    if vektor.tag != "vector" or rozmery != [PLATNO, PLATNO]:
        raise ValueError(f"{soubor}: čeká se <vector> s plátnem {PLATNO:g} × {PLATNO:g}")
    if set(vektor.attrib) != ATRIBUTY_VEKTORU:
        raise ValueError(f"{soubor}: nepodporované atributy <vector> {sorted(vektor.attrib)}")
    vrstvy = []
    for cesta in vektor:
        barva = cesta.get(ANDROID + "fillColor", "")
        if cesta.tag != "path" or len(cesta) or set(cesta.attrib) != ATRIBUTY_CESTY:
            raise ValueError(f"{soubor}: nepodporovaný prvek <{cesta.tag}> {sorted(cesta.attrib)}")
        if not re.fullmatch(r"#[0-9A-Fa-f]{6}", barva):
            raise ValueError(f"{soubor}: barva „{barva}“ není #RRGGBB")
        vrstvy.append((bytes.fromhex(barva[1:]), body_cesty(cesta.get(ANDROID + "pathData"))))
    return vrstvy


def pokryti_radku(mnohouhelniky, radek):
    """Pokrytí pixelů řádku (0–1), pravidlo nonZero (výchozí fillType Androidu)."""
    pokryti = [0.0] * VELIKOST
    for k in range(PODRADKY):
        yy = radek + (k + 0.5) / PODRADKY
        pruseciky = []
        for body in mnohouhelniky:
            for (x1, y1), (x2, y2) in zip(body, body[1:] + body[:1]):
                if (y1 <= yy) != (y2 <= yy):
                    pruseciky.append((x1 + (yy - y1) * (x2 - x1) / (y2 - y1), 1 if y2 > y1 else -1))
        pruseciky.sort()
        useky, obtoceni = [], 0
        for x, smer in pruseciky:
            if obtoceni == 0:
                zacatek = x
            obtoceni += smer
            if obtoceni == 0:
                useky.append((zacatek, x))
        for od, do in useky:
            od, do = max(od, 0.0), min(do, float(VELIKOST))
            for px in range(int(od), min(int(do) + 1, VELIKOST)):
                pokryti[px] += max(0.0, min(do, px + 1) - max(od, px)) / PODRADKY
    return pokryti


def vykresli(vrstvy):
    """Vrátí nekomprimovaná data PNG (řádky RGB s filtrem 0)."""
    def na_pixely(hodnota):
        return (hodnota - VYREZ_OD) * VELIKOST / VYREZ_STRANA

    vrstvy = [(b, [[(na_pixely(x), na_pixely(y)) for x, y in m] for m in ms]) for b, ms in vrstvy]
    vystup = bytearray()
    for radek in range(VELIKOST):
        # None = pixel bez barvy; pozadí musí pokrýt celou plochu, jinak by ikona byla průhledná
        pixely = [None] * VELIKOST
        for barva, mnohouhelniky in vrstvy:
            for px, p in enumerate(pokryti_radku(mnohouhelniky, radek)):
                if p > 1 - 1e-9:
                    pixely[px] = barva
                elif p > 1e-9 and pixely[px] is not None:
                    pixely[px] = bytes(round(s + (n - s) * p) for s, n in zip(pixely[px], barva))
        if None in pixely:
            raise ValueError("pozadí nepokrývá celou ikonu")
        vystup += b"\0" + b"".join(pixely)
    return bytes(vystup)


def blok(typ, data):
    return struct.pack(">I", len(data)) + typ + data + struct.pack(">I", zlib.crc32(typ + data))


PODPIS = b"\x89PNG\r\n\x1a\n"
HLAVICKA = struct.pack(">IIBBBBB", VELIKOST, VELIKOST, 8, 2, 0, 0, 0)  # 8 bitů, typ 2 = RGB bez alfa


def png(data):
    return (PODPIS + blok(b"IHDR", HLAVICKA) + blok(b"sRGB", b"\0")
            + blok(b"IDAT", zlib.compress(data, 9)) + blok(b"IEND", b""))


def shodne(soubor, data):
    """Porovná obsah, ne bajty souboru: komprese se může mezi verzemi zlib lišit."""
    if not soubor.is_file():
        return False
    obsah, bloky, i = soubor.read_bytes(), [], len(PODPIS)
    while i + 8 <= len(obsah):
        delka, typ = struct.unpack(">I4s", obsah[i:i + 8])
        bloky.append((typ, obsah[i + 8:i + 8 + delka]))
        i += 12 + delka
    if obsah != PODPIS + b"".join(blok(typ, d) for typ, d in bloky):  # podpis, CRC, nic navíc
        return False
    if [typ for typ, _ in bloky] != [b"IHDR", b"sRGB", b"IDAT", b"IEND"] or bloky[0][1] != HLAVICKA:
        return False
    try:
        return zlib.decompress(bloky[2][1]) == data
    except zlib.error:
        return False


def main():
    if sys.argv[1:] not in ([], ["--kontrola"]):
        sys.exit(__doc__)
    kontrola = bool(sys.argv[1:])
    chyba = False
    for zdroj, sada in SADY.items():
        drawable = KOREN / "androidApp/src" / zdroj / "res/drawable"
        data = vykresli([vrstva for cast in ("background", "foreground")
                         for vrstva in nacti_vektor(drawable / f"ic_launcher_{cast}.xml")])
        cil = KATALOG / f"{sada}.appiconset" / f"{sada}.png"
        if not kontrola:
            cil.write_bytes(png(data))
            print(f"{cil.relative_to(KOREN)} – vygenerováno")
        elif shodne(cil, data):
            print(f"{cil.relative_to(KOREN)} – OK")
        else:
            print(f"✖ {cil.relative_to(KOREN)} neodpovídá vektorům Androidu, spusť skript bez --kontrola",
                  file=sys.stderr)
            chyba = True
    sys.exit(1 if chyba else 0)


if __name__ == "__main__":
    main()
