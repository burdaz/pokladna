#!/usr/bin/env python3
"""Zlaté vektory QR pro `QrKoderTest` (docs/34 kap. 5, U14).

Orákulum je knihovna segno (verze a otisk v requirements.txt), alfanumerický režim, korekce M, bez boost_error.
Vektory jsou matice bez tiché zóny, řádky odshora, bity MSB first, hex malými písmeny.

Před generováním se opraví chyba segno 1.6.6 (`oprav_segno`): `segno.encoder.write_padding_bits` přidá při
`length % 8 == 0` celý nulový bajt, ISO/IEC 18004:2015 kap. 7.4.10 chce doplnit nuly jen do hranice bajtu
(`(8 - length % 8) % 8`) a pak pad slova EC 11. Žádný vektor se proto nevynechává (včetně plné kapacity v40
a SPAYD bez MSG).

  .venv/bin/python tools/qr-verify/generuj_vektory.py             # přepíše core/src/commonTest/.../qr/QrZlateVektory.kt
  .venv/bin/python tools/qr-verify/generuj_vektory.py --kontrola   # jen porovná soubor s čerstvě vygenerovaným (exit 1 = liší se)

Instalace: .venv/bin/pip install --require-hashes --only-binary :all: -r tools/qr-verify/requirements.txt
"""
import sys
from pathlib import Path

import segno
from segno import consts

SEGNO_VERZE = "1.6.6"
KOREN = Path(__file__).resolve().parents[2]
CIL = KOREN / "core/src/commonTest/kotlin/cz/ok3nko/pokladna/core/qr/QrZlateVektory.kt"
ALNUM = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ $%*+-./:"
MAX_ZNAKU_V40_M = 3391  # kapacita alfanumerického režimu, verze 40, korekce M

IBAN_A = "CZ6508000000192000145399"
IBAN_B = "CZ6907101781240000004159"
IBAN_C = "CZ5530300000001325090010"


def spayd(iban, castka, vs, zprava=None, okamzita=False):
    casti = ["SPD", "1.0", "ACC:" + iban, "AM:" + castka, "CC:CZK"]
    if okamzita:
        casti.append("PT:IP")
    if zprava is not None:
        casti.append("MSG:" + zprava)
    casti.append("X-VS:" + vs)
    return "*".join(casti)


REALNE = [
    spayd(IBAN_A, "0.01", "2700000001"),
    spayd(IBAN_A, "1.00", "2700000002"),
    spayd(IBAN_A, "45.00", "2700000003"),
    spayd(IBAN_A, "180.50", "2700000004", "MED KVETOVY"),
    spayd(IBAN_A, "999.99", "2710000123"),
    spayd(IBAN_A, "1234.56", "2710000124", "STANEK NOVAK"),
    spayd(IBAN_B, "10000.00", "2720000005"),
    spayd(IBAN_B, "250.00", "2730000006", "TEST"),
    spayd(IBAN_B, "250.00", "2730000007", "TEST VCELARSTVI NOVAK"),
    spayd(IBAN_B, "99999.99", "2740000008", "DEKUJEME ZA NAKUP"),
    spayd(IBAN_C, "7.50", "2750000009"),
    spayd(IBAN_C, "12.00", "2760000010", "A+B-C.D/E 0123456789"),
    spayd(IBAN_C, "3000.00", "2770000011", "KOLACE A KAVA"),
    spayd(IBAN_C, "9999999.99", "2780000012"),
    spayd(IBAN_C, "9999999.99", "2790000013", "TEST " + "X" * 55),
    spayd(IBAN_A, "5.00", "2700000014", "X" * 60),
    spayd(IBAN_A, "600.00", "2700000015", "TEST JABLKA 3 KG + HRUSKY 2 KG"),
    spayd(IBAN_B, "42.00", "2710000016", "MEDOVINA 0.5 L"),
    spayd(IBAN_B, "0.50", "2720000017", "A"),
    spayd(IBAN_C, "123456.78", "2730000018", "SVATEK 24/12 - VANOCNI TRH"),
    # okamžitá platba PT:IP (výchozí chování aplikace), s MSG i bez ní
    spayd(IBAN_A, "45.00", "2700000019", okamzita=True),
    spayd(IBAN_A, "180.50", "2700000020", "MED KVETOVY", okamzita=True),
    spayd(IBAN_B, "250.00", "2730000021", "TEST VCELARSTVI NOVAK", okamzita=True),
    spayd(IBAN_C, "9999999.99", "2790000022", okamzita=True),
    spayd(IBAN_C, "9999999.99", "2790000023", "TEST " + "X" * 55, okamzita=True),
]

KRATKY = "SPD*1.0*CC:CZK"  # vejde se do verze 1 (14 znaků)


def vektory():
    """Seznam (text, pevna_verze, pevna_maska)."""
    v = []
    # mřížka masek 0-7: verze 1, 7 a 40 (verze se vynutí)
    for maska in range(8):
        v.append((KRATKY, 1, maska))
    for maska in range(8):
        v.append((REALNE[11], 7, maska))
    for maska in range(8):
        v.append((REALNE[4], 40, maska))
    # ostatní vynucené verze, maska podle penalizace
    for verze in (2, 3):
        v.append((KRATKY, verze, None))
    for verze in (4, 5, 6, 10, 27):
        v.append((REALNE[3], verze, None))
    # reálné SPAYD, verze i maska automaticky
    for t in REALNE:
        v.append((t, None, None))
    # všech 45 znaků na různých pozicích: rotace sady
    for i in range(len(ALNUM)):
        v.append((ALNUM[i:] + ALNUM[:i], None, None))
    # hranice kapacity: 20 znaků (verze 1) a 21 (verze 2), maximum verze 40
    cyklus = (ALNUM * 80)
    for n in (20, 21, MAX_ZNAKU_V40_M):
        v.append((cyklus[:n], None, None))
    return v


def hexmatice(matice):
    bity = [bool(b) for radek in matice for b in radek]
    bity += [False] * (-len(bity) % 8)
    bajty = bytearray()
    for i in range(0, len(bity), 8):
        b = 0
        for bit in bity[i:i + 8]:
            b = (b << 1) | int(bit)
        bajty.append(b)
    return bajty.hex()


def kotlin_text(s):
    return '"' + s.replace("\\", "\\\\").replace('"', '\\"').replace("$", "\\$") + '"'


def oprav_segno():
    """Oprava chyby segno 1.6.6 před generováním (žádný vektor se nevynechává).

    `segno.encoder.write_padding_bits` doplňuje nuly do hranice bajtu vzorcem `8 - (length % 8)`, takže když proud
    bitů po ukončovači končí přesně na hranici bajtu (`length % 8 == 0`), přidá celý nulový bajt 00 místo žádných
    bitů. ISO/IEC 18004:2015 kap. 7.4.10 žádá doplnit nuly jen do hranice slova, tedy `(8 - length % 8) % 8`
    (a pak pad slova EC 11 do kapacity). Micro QR (M1, M3) se nemění. Opravený tvar odpovídá normě a kodéru
    v `QrKoder.datoveBajty`; cílený test: `QrKoderTest.proudKonciNaHraniciBajtuPokracujePadSlovyEc11`."""
    puvodni = segno.encoder.write_padding_bits

    def write_padding_bits(buff, version, length):
        if version not in (consts.VERSION_M1, consts.VERSION_M3):
            buff.extend([0] * ((8 - (length % 8)) % 8))

    if puvodni.__name__ != "write_padding_bits":
        sys.exit("segno.encoder.write_padding_bits nenalezeno, oprava se nedá použít")
    segno.encoder.write_padding_bits = write_padding_bits


def vygeneruj():
    if segno.__version__ != SEGNO_VERZE:
        sys.exit("Očekáváno segno %s, nainstalováno %s" % (SEGNO_VERZE, segno.__version__))
    oprav_segno()
    radky = []
    for text, verze, maska in vektory():
        qr = segno.make(text, error="m", version=verze, mode="alphanumeric", mask=maska, micro=False,
                        boost_error=False)
        velikost = len(qr.matrix)
        assert velikost == 17 + 4 * qr.version, (velikost, qr.version)
        radky.append(
            "    ZlatyVektor(\n"
            "        text = %s,\n"
            "        pevnaVerze = %s,\n"
            "        pevnaMaska = %s,\n"
            "        verze = %d,\n"
            "        maska = %d,\n"
            "        velikost = %d,\n"
            "        hex = \"%s\",\n"
            "    ),"
            % (kotlin_text(text), "null" if verze is None else verze,
               "null" if maska is None else maska, qr.version, qr.mask, velikost,
               hexmatice(qr.matrix)))
    hlavicka = (
        "// GENEROVÁNO nástrojem tools/qr-verify/generuj_vektory.py (segno %s, alfanumerický režim, korekce M).\n"
        "// Neupravovat ručně; kontrola: .venv/bin/python tools/qr-verify/generuj_vektory.py --kontrola\n"
        "// Před generováním opravena chyba segno 1.6.6: write_padding_bits přidá při length %% 8 == 0 celý nulový bajt;\n"
        "// ISO/IEC 18004:2015 kap. 7.4.10 chce nuly jen do hranice bajtu ((8 - length %% 8) %% 8), pak pad slova EC 11.\n"
        "@file:Suppress(\"ktlint:standard:max-line-length\", \"MaxLineLength\", \"MatchingDeclarationName\")\n\n"
        "package cz.ok3nko.pokladna.core.qr\n\n"
        "/** Zlatý vektor: vstup ([pevnaVerze], [pevnaMaska] null = automaticky), očekávaná [verze], [maska] a matice. */\n"
        "internal class ZlatyVektor(\n"
        "    val text: String,\n"
        "    val pevnaVerze: Int?,\n"
        "    val pevnaMaska: Int?,\n"
        "    val verze: Int,\n"
        "    val maska: Int,\n"
        "    val velikost: Int,\n"
        "    val hex: String,\n"
        ")\n\n"
        "internal val ZLATE_VEKTORY: List<ZlatyVektor> = listOf(\n" % SEGNO_VERZE)
    return hlavicka + "\n".join(radky) + "\n)\n"


def main():
    obsah = vygeneruj()
    if "--kontrola" in sys.argv:
        if not CIL.exists() or CIL.read_text(encoding="utf-8") != obsah:
            print("QrZlateVektory.kt se liší od čerstvě vygenerovaného (segno %s)" % segno.__version__)
            sys.exit(1)
        print("OK: vektory odpovídají segno %s (%d vektorů)" % (segno.__version__, obsah.count("\n    ZlatyVektor(")))
        return
    CIL.parent.mkdir(parents=True, exist_ok=True)
    CIL.write_text(obsah, encoding="utf-8")
    print("Zapsáno %s (%d B)" % (CIL, len(obsah.encode("utf-8"))))


if __name__ == "__main__":
    main()
