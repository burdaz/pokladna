#!/usr/bin/env python3
"""Kontroly iOS balíku pro TestFlight (docs/54 kap. 5.1, 5.5, 10.3). Volá tools/release/check-bundle-id.sh.

Podpříkazy (exit 0 = v pořádku, 1 = porušení, 2 = chyba vstupu):
  entitlements <xml> <bundle-id> [<Config.local.xcconfig>]
      Entitlements z `codesign -d --entitlements - --xml` PŘESNĚ podle allowlistu (kap. 10.3): application-identifier
      = <TEAM>.<bundle-id>, com.apple.developer.team-identifier = <TEAM>, get-task-allow = false,
      beta-reports-active = true, nic jiného. Je-li dán lokální xcconfig, TEAM se musí shodovat s jeho TEAM_ID.
      Team ID se nikdy nevypisuje.
  info-zdroj <Info.plist>
      Zdrojový Info.plist projektu: bez UIFileSharingEnabled a LSSupportsOpeningDocumentsInPlace,
      ITSAppUsesNonExemptEncryption = false.
  info-app <Info.plist> <bundle-id> <verze>
      Info.plist v balíku: totéž, navíc CFBundleIdentifier, CFBundleShortVersionString i CFBundleVersion = verze
      a PokladnaSestavenoS celé číslo v rozumném rozsahu (Q6 A).
  privacy <PrivacyInfo.xcprivacy>
      Manifest soukromí: NSPrivacyTracking = false, prázdné NSPrivacyTrackingDomains a NSPrivacyCollectedDataTypes,
      důvody API jen z allowlistu DUVODY (kap. 5.5 bod 5).
  api <binárka> <PrivacyInfo.xcprivacy>
      Kategorie API s povinným důvodem nalezené v binárce (importy `nm -u`, selektory ObjC) = kategorie v manifestu.
  ipa-obsah <ipa>
      Seznam položek ZIP: jen Payload/<jediná>.app/…, volitelně Symbols/ a SwiftSupport/ bez obsahu mimo; žádné
      absolutní cesty, „..“, odkazy ani vnořený spustitelný kód (.app, .appex, .framework, .dylib) v aplikaci.
      Vypíše název .app.
  config-local <Config.local.xcconfig>
      Jen prázdné řádky, komentáře `//` a právě jeden `TEAM_ID = <10 znaků A-Z0-9>` (Q9 A).
  samotest
      Všechna pravidla nad falešnými daty.
Python 3.9+, jen standardní knihovna.
"""
import os
import plistlib
import re
import stat
import sys
import tempfile
import time
import zipfile

ZAKAZANE_INFO = ("UIFileSharingEnabled", "LSSupportsOpeningDocumentsInPlace")
KLIC_SESTAVENO = "PokladnaSestavenoS"
# 1. 12. 2026 0:00 UTC: starší čas sestavení je chyba (hodiny Macu, ruční zápis)
SESTAVENO_OD = 1_796_083_200
RE_TEAM = re.compile(r"^[A-Z0-9]{10}$")
RE_RADEK_TEAM = re.compile(r"^TEAM_ID *= *([A-Z0-9]{10})$")
RE_PRAZDNY = re.compile(r"^[ \t]*$")
RE_KOMENTAR = re.compile(r"^[ \t]*//")

# Povolené kategorie API s povinným důvodem a jejich důvody (docs/54 kap. 5.5 bod 5). Změnu schvaluje autor.
#   FileTimestamp C617.1: metadata souborů v kontejneru (stat/lstat DB, PDF účtenek, NSFileModificationDate);
#                 3B52.1: velikost souboru vybraného uživatelem (fstat po document pickeru, certifikát, záloha).
#   DiskSpace E174.1: volné místo před zápisem (NSFileSystemFreeSize, migrace a záloha DB).
#   UserDefaults CA92.1: knihovna Kable (BLE) ukládá ID pro obnovu stavu CBCentralManager jen pro aplikaci.
# SystemBootTime (35F9.1 v docs/54) se nedeklaruje: binárka nevolá mach_absolute_time ani systemUptime
# (CLOCK_MONOTONIC_RAW přes clock_gettime v seznamu Apple není, docs/52 N9).
DUVODY = {
    "NSPrivacyAccessedAPICategoryFileTimestamp": {"C617.1", "3B52.1"},
    "NSPrivacyAccessedAPICategoryDiskSpace": {"E174.1"},
    "NSPrivacyAccessedAPICategoryUserDefaults": {"CA92.1"},
}

# Symboly API s povinným důvodem (seznam Apple „Describing use of required reason API“): importy (`nm -u`)
# a selektory ObjC (`__objc_methname`). Kategorie nalezená v binárce musí být v manifestu a naopak.
API_IMPORTY = {
    "NSPrivacyAccessedAPICategoryFileTimestamp": {
        "_stat", "_fstat", "_lstat", "_fstatat", "_getattrlist", "_fgetattrlist", "_getattrlistat",
        "_getattrlistbulk", "_NSFileCreationDate", "_NSFileModificationDate", "_NSURLContentModificationDateKey",
        "_NSURLCreationDateKey", "_NSURLAttributeModificationDateKey"},
    "NSPrivacyAccessedAPICategorySystemBootTime": {"_mach_absolute_time"},
    "NSPrivacyAccessedAPICategoryDiskSpace": {
        "_statfs", "_statvfs", "_fstatfs", "_fstatvfs", "_NSFileSystemFreeSize", "_NSFileSystemSize",
        "_NSURLVolumeAvailableCapacityKey", "_NSURLVolumeAvailableCapacityForImportantUsageKey",
        "_NSURLVolumeAvailableCapacityForOpportunisticUsageKey", "_NSURLVolumeTotalCapacityKey"},
    "NSPrivacyAccessedAPICategoryUserDefaults": {"_OBJC_CLASS_$_NSUserDefaults"},
}
API_SELEKTORY = {
    "NSPrivacyAccessedAPICategoryFileTimestamp": {"creationDate", "modificationDate", "fileModificationDate",
                                                  "contentModificationDateKey", "creationDateKey"},
    "NSPrivacyAccessedAPICategorySystemBootTime": {"systemUptime"},
    "NSPrivacyAccessedAPICategoryDiskSpace": {"volumeAvailableCapacityKey", "systemFreeSize", "systemSize",
                                              "volumeAvailableCapacityForImportantUsageKey",
                                              "volumeAvailableCapacityForOpportunisticUsageKey",
                                              "volumeTotalCapacityKey"},
    "NSPrivacyAccessedAPICategoryActiveKeyboards": {"activeInputModes"},
    "NSPrivacyAccessedAPICategoryUserDefaults": {"standardUserDefaults"},
}

ENTITLEMENTS_KLICE = {
    "application-identifier",
    "com.apple.developer.team-identifier",
    "get-task-allow",
    "beta-reports-active",
}


class Chyba(Exception):
    """Chyba vstupu (exit 2)."""


def nacti_plist(cesta):
    try:
        with open(cesta, "rb") as f:
            data = plistlib.load(f)
    except (OSError, plistlib.InvalidFileException, ValueError) as e:
        raise Chyba("%s: nejde přečíst jako plist (%s)" % (cesta, type(e).__name__)) from None
    if not isinstance(data, dict):
        raise Chyba("%s: kořen není slovník" % cesta)
    return data


def team_z_config(cesta):
    """TEAM_ID z lokálního xcconfig; jiný řádek než prázdný, komentář nebo jeden TEAM_ID = Chyba."""
    try:
        with open(cesta, "r", encoding="utf-8", newline="") as f:
            text = f.read()
    except (OSError, UnicodeDecodeError) as e:
        raise Chyba("Config.local.xcconfig nejde přečíst (%s)" % type(e).__name__) from None
    if "\r" in text:
        raise Chyba("Config.local.xcconfig: konce řádků CR/CRLF")
    nalez = []
    for c, radek in enumerate(text.split("\n"), 1):
        if RE_PRAZDNY.match(radek) or RE_KOMENTAR.match(radek):
            continue
        m = RE_RADEK_TEAM.match(radek)
        if not m:
            # obsah řádku se nevypisuje (mohl by obsahovat Team ID)
            raise Chyba("Config.local.xcconfig ř. %d: povolený je jen „TEAM_ID = <10 znaků A-Z0-9>“, "
                        "komentář nebo prázdný řádek (Q9 A; žádné #include ani [config=…])" % c)
        nalez.append(m.group(1))
    if len(nalez) != 1:
        raise Chyba("Config.local.xcconfig: čeká se právě jeden řádek TEAM_ID, nalezeno %d" % len(nalez))
    return nalez[0]


def chyby_entitlements(ent, bundle_id, team_cfg=None):
    if not isinstance(ent, dict):
        return ["entitlements nejsou slovník"]
    chyby = []
    navic = sorted(set(ent) - ENTITLEMENTS_KLICE)
    chybi = sorted(ENTITLEMENTS_KLICE - set(ent))
    if navic:
        chyby.append("entitlements mimo allowlist: %s (docs/54 kap. 10.3; změnu allowlistu schvaluje autor)"
                     % ", ".join(navic))
    if chybi:
        chyby.append("chybí entitlements: %s" % ", ".join(chybi))
    team = ent.get("com.apple.developer.team-identifier")
    if not (isinstance(team, str) and RE_TEAM.match(team)):
        chyby.append("com.apple.developer.team-identifier není 10 znaků A-Z0-9")
        team = None
    app_id = ent.get("application-identifier")
    if team is not None and app_id != team + "." + bundle_id:
        chyby.append("application-identifier není <team>.%s" % bundle_id)
    if team is not None and team_cfg is not None and team != team_cfg:
        chyby.append("tým podpisu se liší od TEAM_ID v Config.local.xcconfig")
    if ent.get("get-task-allow") is not False:
        chyby.append("get-task-allow musí být false (build pro App Store Connect)")
    if ent.get("beta-reports-active") is not True:
        chyby.append("beta-reports-active musí být true (build pro App Store Connect)")
    return chyby


def chyby_info_zdroj(info):
    chyby = ["Info.plist obsahuje %s (sdílení dokumentů aplikace v Souborech, docs/52 kap. 11)" % k
             for k in ZAKAZANE_INFO if k in info]
    if info.get("ITSAppUsesNonExemptEncryption") is not False:
        chyby.append("ITSAppUsesNonExemptEncryption musí být false (docs/54 kap. 5.5 bod 9)")
    return chyby


def chyby_info_app(info, bundle_id, verze, ted=None):
    chyby = chyby_info_zdroj(info)
    if info.get("CFBundleIdentifier") != bundle_id:
        chyby.append("CFBundleIdentifier není %s" % bundle_id)
    for k in ("CFBundleShortVersionString", "CFBundleVersion"):
        if info.get(k) != verze:
            chyby.append("%s „%s“ ≠ version.properties „%s“" % (k, info.get(k), verze))
    s = info.get(KLIC_SESTAVENO)
    ted = int(time.time()) if ted is None else ted
    if type(s) is not int:
        chyby.append("%s chybí nebo není celé číslo (fáze sestavení, docs/54 Q6 A)" % KLIC_SESTAVENO)
    elif not SESTAVENO_OD <= s <= ted + 86_400:
        chyby.append("%s=%d mimo rozsah (hodiny Macu?)" % (KLIC_SESTAVENO, s))
    return chyby


def chyby_privacy(p):
    chyby = []
    if p.get("NSPrivacyTracking") is not False:
        chyby.append("NSPrivacyTracking musí být false")
    for k in ("NSPrivacyTrackingDomains", "NSPrivacyCollectedDataTypes"):
        if p.get(k) != []:
            chyby.append("%s musí být prázdné pole" % k)
    navic = sorted(set(p) - {"NSPrivacyTracking", "NSPrivacyTrackingDomains", "NSPrivacyCollectedDataTypes",
                             "NSPrivacyAccessedAPITypes"})
    if navic:
        chyby.append("neznámé klíče: %s" % ", ".join(navic))
    typy = p.get("NSPrivacyAccessedAPITypes")
    if not isinstance(typy, list):
        return chyby + ["NSPrivacyAccessedAPITypes musí být pole"]
    videno = set()
    for t in typy:
        if not isinstance(t, dict) or set(t) != {"NSPrivacyAccessedAPIType", "NSPrivacyAccessedAPITypeReasons"}:
            chyby.append("položka NSPrivacyAccessedAPITypes má jiné klíče než typ a důvody")
            continue
        kat, duv = t["NSPrivacyAccessedAPIType"], t["NSPrivacyAccessedAPITypeReasons"]
        if kat not in DUVODY:
            chyby.append("kategorie %s mimo allowlist" % kat)
            continue
        if kat in videno:
            chyby.append("kategorie %s dvakrát" % kat)
        videno.add(kat)
        if not (isinstance(duv, list) and duv and all(isinstance(d, str) for d in duv)
                and set(duv) <= DUVODY[kat] and len(set(duv)) == len(duv)):
            chyby.append("důvody %s: %s mimo allowlist %s" % (kat, duv, sorted(DUVODY[kat])))
    return chyby


def kategorie_z_binarky(importy, selektory):
    """Kategorie API s povinným důvodem podle importů a selektorů binárky."""
    nalez = {k for k, s in API_IMPORTY.items() if s & importy}
    nalez |= {k for k, s in API_SELEKTORY.items() if s & selektory}
    return nalez


def chyby_api(nalezene, privacy):
    deklarovane = {t.get("NSPrivacyAccessedAPIType") for t in privacy.get("NSPrivacyAccessedAPITypes", [])
                   if isinstance(t, dict)}
    chyby = ["binárka používá %s, manifest soukromí ji nedeklaruje" % k for k in sorted(nalezene - deklarovane)]
    chyby += ["manifest deklaruje %s, binárka ji nepoužívá (odebrat)" % k for k in sorted(deklarovane - nalezene)]
    return chyby


def symboly_binarky(cesta):
    import subprocess
    try:
        nm = subprocess.run(["/usr/bin/xcrun", "nm", "-u", "-j", cesta], capture_output=True, text=True,
                            check=True).stdout
        ot = subprocess.run(["/usr/bin/xcrun", "otool", "-v", "-s", "__TEXT", "__objc_methname", cesta],
                            capture_output=True, text=True, check=True).stdout
    except (OSError, subprocess.CalledProcessError) as e:
        raise Chyba("nm/otool nad binárkou selhal (%s)" % type(e).__name__) from None
    importy = {r.strip() for r in nm.splitlines() if r.strip()}
    selektory = set()
    for r in ot.splitlines():
        casti = r.split(None, 1)
        if len(casti) == 2:
            selektory.add(casti[1].strip())
    if not importy:
        raise Chyba("binárka bez importů (není to spustitelný soubor aplikace?)")
    return importy, selektory


VNORENY_KOD = (".app", ".appex", ".framework", ".dylib", ".xpc", ".bundle")


def obsah_ipa(cesta):
    """Vrátí (název .app, chyby) podle seznamu položek ZIP; nic se nerozbaluje."""
    try:
        zf = zipfile.ZipFile(cesta)
    except (OSError, zipfile.BadZipFile) as e:
        raise Chyba("%s: není ZIP (%s)" % (cesta, type(e).__name__)) from None
    chyby, aplikace = [], set()
    with zf:
        for i in zf.infolist():
            n = i.filename
            if n.startswith("/") or "\\" in n or any(c in ("..", ".", "") for c in n.rstrip("/").split("/")):
                chyby.append("podezřelá cesta v ZIP: %r" % n)
                continue
            typ = (i.external_attr >> 16) & 0o170000
            if typ == stat.S_IFLNK:
                chyby.append("odkaz v ZIP: %s" % n)
            casti = n.rstrip("/").split("/")
            if casti[0] in ("Symbols", "SwiftSupport") and len(casti) <= 2:
                continue
            if casti == ["Payload"] and n.endswith("/") and typ != stat.S_IFLNK:
                continue  # adresářová položka Payload/ (ZIP z ditto i z exportu Xcode)
            if casti[0] != "Payload" or len(casti) < 2 or not casti[1].endswith(".app"):
                chyby.append("položka mimo Payload/<aplikace>.app: %s" % n)
                continue
            aplikace.add(casti[1])
            if any(c.endswith(VNORENY_KOD) for c in casti[2:]):
                chyby.append("vnořený spustitelný kód v aplikaci: %s" % n)
    if len(aplikace) != 1:
        chyby.append("čeká se právě jedna Payload/*.app, nalezeno %d" % len(aplikace))
        return None, chyby
    return aplikace.pop(), chyby


def vypis(chyby, ok):
    for c in chyby:
        print("✖ " + c, file=sys.stderr)
    if not chyby:
        print(ok)
    return 1 if chyby else 0


# --- samotest ---

def _samotest():
    selhani = []

    def ocekavej(nazev, chyby, ma_projit):
        if bool(chyby) == ma_projit:
            selhani.append("%s: %s" % (nazev, chyby or "prošlo, mělo selhat"))

    bid = "cz.ok3nko.pokladna"
    t = "ABCDE12345"
    dobre = {"application-identifier": t + "." + bid, "com.apple.developer.team-identifier": t,
             "get-task-allow": False, "beta-reports-active": True}
    ocekavej("ent ok", chyby_entitlements(dict(dobre), bid), True)
    ocekavej("ent ok s cfg", chyby_entitlements(dict(dobre), bid, t), True)
    ocekavej("ent jiný tým cfg", chyby_entitlements(dict(dobre), bid, "ZZZZZ12345"), False)
    for k in ENTITLEMENTS_KLICE:
        d = dict(dobre)
        del d[k]
        ocekavej("ent bez " + k, chyby_entitlements(d, bid), False)
    for k, v in (("keychain-access-groups", [t + ".*"]), ("com.apple.security.application-groups", []),
                 ("aps-environment", "production"), ("com.apple.developer.icloud-services", ["*"])):
        d = dict(dobre)
        d[k] = v
        ocekavej("ent navíc " + k, chyby_entitlements(d, bid), False)
    for k, v in (("get-task-allow", True), ("get-task-allow", 0), ("beta-reports-active", False),
                 ("beta-reports-active", 1), ("application-identifier", t + "." + bid + ".debug"),
                 ("application-identifier", "*"), ("com.apple.developer.team-identifier", "abcde12345"),
                 ("application-identifier", "ZZZZZ12345." + bid)):
        d = dict(dobre)
        d[k] = v
        ocekavej("ent %s=%r" % (k, v), chyby_entitlements(d, bid), False)
    ocekavej("ent ne slovník", chyby_entitlements([], bid), False)

    ted = 1_800_000_000
    info = {"CFBundleIdentifier": bid, "CFBundleShortVersionString": "0.4.1", "CFBundleVersion": "0.4.1",
            "ITSAppUsesNonExemptEncryption": False, KLIC_SESTAVENO: ted - 60}
    ocekavej("info ok", chyby_info_app(dict(info), bid, "0.4.1", ted), True)
    ocekavej("zdroj ok", chyby_info_zdroj({"ITSAppUsesNonExemptEncryption": False}), True)
    for k, v in (("UIFileSharingEnabled", True), ("UIFileSharingEnabled", False),
                 ("LSSupportsOpeningDocumentsInPlace", False), ("ITSAppUsesNonExemptEncryption", True),
                 ("ITSAppUsesNonExemptEncryption", "NO"), ("CFBundleIdentifier", bid + ".debug"),
                 ("CFBundleVersion", "0.4.2"), ("CFBundleShortVersionString", "0.4"),
                 (KLIC_SESTAVENO, "1800000000"), (KLIC_SESTAVENO, 1.8e9), (KLIC_SESTAVENO, True),
                 (KLIC_SESTAVENO, SESTAVENO_OD - 1), (KLIC_SESTAVENO, ted + 86_401)):
        d = dict(info)
        d[k] = v
        ocekavej("info %s=%r" % (k, v), chyby_info_app(d, bid, "0.4.1", ted), False)
    for k in ("ITSAppUsesNonExemptEncryption", KLIC_SESTAVENO, "CFBundleIdentifier"):
        d = dict(info)
        del d[k]
        ocekavej("info bez " + k, chyby_info_app(d, bid, "0.4.1", ted), False)

    pv = {"NSPrivacyTracking": False, "NSPrivacyTrackingDomains": [], "NSPrivacyCollectedDataTypes": [],
          "NSPrivacyAccessedAPITypes": [
              {"NSPrivacyAccessedAPIType": "NSPrivacyAccessedAPICategoryFileTimestamp",
               "NSPrivacyAccessedAPITypeReasons": ["C617.1"]}]}
    ocekavej("privacy ok", chyby_privacy(dict(pv)), True)
    for k, v in (("NSPrivacyTracking", True), ("NSPrivacyTrackingDomains", ["x.cz"]),
                 ("NSPrivacyCollectedDataTypes", [{}]), ("NSPrivacyAccessedAPITypes", {}),
                 ("Neco", 1)):
        d = dict(pv)
        d[k] = v
        ocekavej("privacy %s" % k, chyby_privacy(d), False)
    for typ, duv in (("NSPrivacyAccessedAPICategoryActiveKeyboards", ["54BD.1"]),
                     ("NSPrivacyAccessedAPICategoryFileTimestamp", ["DDA9.1"]),
                     ("NSPrivacyAccessedAPICategoryFileTimestamp", []),
                     ("NSPrivacyAccessedAPICategoryFileTimestamp", ["C617.1", "C617.1"])):
        d = dict(pv)
        d["NSPrivacyAccessedAPITypes"] = [{"NSPrivacyAccessedAPIType": typ, "NSPrivacyAccessedAPITypeReasons": duv}]
        ocekavej("privacy %s %s" % (typ, duv), chyby_privacy(d), False)
    d = dict(pv)
    d["NSPrivacyAccessedAPITypes"] = pv["NSPrivacyAccessedAPITypes"] * 2
    ocekavej("privacy dvakrát", chyby_privacy(d), False)

    ft, us = "NSPrivacyAccessedAPICategoryFileTimestamp", "NSPrivacyAccessedAPICategoryUserDefaults"
    if kategorie_z_binarky({"_fstat", "_open"}, {"standardUserDefaults", "init"}) != {ft, us}:
        selhani.append("api kategorie")
    if kategorie_z_binarky({"_open", "_clock_gettime"}, {"init"}):
        selhani.append("api bez kategorií")
    ocekavej("api shoda", chyby_api({ft}, pv), True)
    ocekavej("api chybí deklarace", chyby_api({ft, us}, pv), False)
    ocekavej("api deklarace navíc", chyby_api(set(), pv), False)

    with tempfile.TemporaryDirectory() as tmp:
        def cfg(text):
            p = os.path.join(tmp, "Config.local.xcconfig")
            with open(p, "w", encoding="utf-8", newline="") as f:
                f.write(text)
            try:
                return team_z_config(p)
            except Chyba:
                return None
        for text, ok in (("TEAM_ID=%s\n" % t, True), ("// tým\n\nTEAM_ID = %s" % t, True),
                         ("TEAM_ID=%s\nTEAM_ID=%s\n" % (t, t), False), ("", False),
                         ('#include "x.xcconfig"\nTEAM_ID=%s\n' % t, False),
                         ("TEAM_ID[config=Release]=%s\n" % t, False), ("TEAM_ID=%s \n" % t, False),
                         ("TEAM_ID=%s\r\n" % t, False), ("BUNDLE_ID=x\nTEAM_ID=%s\n" % t, False),
                         ("TEAM_ID=abcde12345\n", False), ("TEAM_ID=%s1\n" % t, False)):
            if (cfg(text) == t) != ok:
                selhani.append("config-local %r" % text)

        def ipa(polozky, odkaz=None):
            p = os.path.join(tmp, "t.ipa")
            with zipfile.ZipFile(p, "w") as z:
                for n in polozky:
                    z.writestr(n, b"")
                if odkaz:
                    zi = zipfile.ZipInfo(odkaz)
                    zi.external_attr = (stat.S_IFLNK | 0o777) << 16
                    z.writestr(zi, b"/etc/passwd")
            return obsah_ipa(p)
        app = "Payload/Pokladna.app/"
        nazev, ch = ipa(["Payload/", app, app + "Pokladna", app + "Info.plist", app + "_CodeSignature/CodeResources",
                         "Symbols/", "Symbols/ABC.symbols"])
        if ch or nazev != "Pokladna.app":
            selhani.append("ipa ok: %s %s" % (nazev, ch))
        for polozky, odkaz, nazev_t in (
                ([app + "x", "Payload/Jina.app/x"], None, "dvě aplikace"),
                ([app + "x", "Navic/x"], None, "mimo Payload"),
                ([app + "x", "Symbols/a/b"], None, "hluboko v Symbols"),
                ([app + "PlugIns/X.appex/X"], None, "appex"),
                ([app + "Frameworks/X.framework/X"], None, "framework"),
                ([app + "Frameworks/libx.dylib"], None, "dylib"),
                ([app + "../x"], None, "tečky"),
                (["/Payload/Pokladna.app/x"], None, "absolutní"),
                ([app + "x"], app + "odkaz", "odkaz"),
                ([], None, "prázdné")):
            _, ch = ipa(polozky, odkaz)
            if not ch:
                selhani.append("ipa %s prošlo" % nazev_t)

    for s in selhani:
        print("✖ samotest: " + s, file=sys.stderr)
    if selhani:
        return 1
    print("kontrola_ios samotest: OK")
    return 0


def main(argv):
    if len(argv) < 2:
        raise Chyba("chybí podpříkaz")
    cmd, a = argv[1], argv[2:]
    if cmd == "samotest" and not a:
        return _samotest()
    if cmd == "config-local" and len(a) == 1:
        team_z_config(a[0])
        print("Config.local.xcconfig: jen TEAM_ID – OK")
        return 0
    if cmd == "entitlements" and len(a) in (2, 3):
        team_cfg = team_z_config(a[2]) if len(a) == 3 else None
        return vypis(chyby_entitlements(nacti_plist(a[0]), a[1], team_cfg), "entitlements: přesně allowlist – OK")
    if cmd == "info-zdroj" and len(a) == 1:
        return vypis(chyby_info_zdroj(nacti_plist(a[0])), "Info.plist (zdroj): OK")
    if cmd == "info-app" and len(a) == 3:
        return vypis(chyby_info_app(nacti_plist(a[0]), a[1], a[2]), "Info.plist (balík): OK")
    if cmd == "privacy" and len(a) == 1:
        return vypis(chyby_privacy(nacti_plist(a[0])), "PrivacyInfo.xcprivacy: OK")
    if cmd == "api" and len(a) == 2:
        importy, selektory = symboly_binarky(a[0])
        return vypis(chyby_api(kategorie_z_binarky(importy, selektory), nacti_plist(a[1])),
                     "API s povinným důvodem: binárka = manifest – OK")
    if cmd == "ipa-obsah" and len(a) == 1:
        nazev, chyby = obsah_ipa(a[0])
        if chyby:
            return vypis(chyby, "")
        print(nazev)
        return 0
    raise Chyba("neznámý podpříkaz nebo počet argumentů: %s" % cmd)


if __name__ == "__main__":
    try:
        sys.exit(main(sys.argv))
    except Chyba as e:
        print("✖ " + str(e), file=sys.stderr)
        sys.exit(2)
