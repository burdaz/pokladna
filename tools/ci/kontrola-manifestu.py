#!/usr/bin/env python3
"""Kontrola manifestu a XML pravidel Androidu (docs/32 kap. 6.2, PR 7c). Blokující krok CI.

Volá se přes tools/ci/kontrola-manifestu.sh (python3 -I). Pravidla M1-M10 viz hlavička toho skriptu.
Vstup: `aapt2 dump xmltree` a `aapt2 dump resources` nad APK; u AAB `bundletool build-apks --mode=universal`
(podepsané jen ladicím keystore) a stejná pravidla nad výsledným APK.
Exit: 0 = v pořádku, 1 = porušení, 2 = chyba (chybí nástroj, APK, nečitelný výstup, špatné argumenty).
Python 3.9+, jen standardní knihovna.
"""
import copy
import json
import os
import re
import shutil
import stat
import subprocess
import sys
import tempfile
import zipfile

APP_ID = "cz.ok3nko.pokladna"
# M2: jediný povolený element s android:process (docs/45 kap. 4)
ZKUSEBNI_ACTIVITY = APP_ID + ".ZkusebniActivity"
ZKUSEBNI_PROCES = ":zkouska"
TEAM_ID = "ZZZZZZZZZZ"  # zástupná hodnota do fáze „iOS release“; čistě číselný řetězec by AAPT2 převedl na int
ANDROID_NS = "http://schemas.android.com/apk/res/android"
PRIKAZ = "kontrola-manifestu"

DOMENY = frozenset([
    "root", "file", "database", "sharedpref", "external",
    "device_root", "device_file", "device_database", "device_sharedpref",
])
SEKCE = ("cloud-backup", "device-transfer", "cross-platform-transfer")
POVOLENA_OPRAVNENI = frozenset([
    "android.permission.INTERNET",
    "android.permission.ACCESS_NETWORK_STATE",
    "android.permission.WAKE_LOCK",
    "android.permission.RECEIVE_BOOT_COMPLETED",
    "android.permission.POST_NOTIFICATIONS",
    # tisk účtenky (docs/47 kap. 10.3, Q9 A autor 22. 12. 2026); podmínky hlídá M8b
    "android.permission.BLUETOOTH_CONNECT",
    "android.permission.BLUETOOTH_SCAN",
])
BT_SCAN = "android.permission.BLUETOOTH_SCAN"
BT_OPRAVNENI = ("android.permission.BLUETOOTH_CONNECT", BT_SCAN)
NEVER_FOR_LOCATION = 0x10000  # PackageInfo.REQUESTED_PERMISSION_NEVER_FOR_LOCATION v usesPermissionFlags
ZAKAZANA_OPRAVNENI_RE = re.compile(
    r"^android\.permission\.(FOREGROUND_SERVICE.*|.*LOCATION.*|REQUEST_IGNORE_BATTERY_OPTIMIZATIONS"
    r"|SCHEDULE_EXACT_ALARM|USE_EXACT_ALARM|QUERY_ALL_PACKAGES|SYSTEM_ALERT_WINDOW)$"
)
TAGY_OPRAVNENI = ("uses-permission", "uses-permission-sdk-23", "uses-permission-sdk-m")
TAGY_KOMPONENT = ("activity", "activity-alias", "service", "receiver", "provider")
# exportované komponenty: FQCN -> oprávnění (None = bez oprávnění); enabled musí být true
EXPORTOVANE = {
    "cz.ok3nko.pokladna.MainActivity": None,
    "androidx.profileinstaller.ProfileInstallReceiver": "android.permission.DUMP",
    "androidx.work.impl.background.systemjob.SystemJobService": "android.permission.BIND_JOB_SERVICE",  # od 7d2
}
VLASTNOST_ZALOHY = "android.app.backup.PROPERTY_USE_RESTRICTED_BACKUP_MODE"
FILEKIT_PROVIDER = "io.github.vinceglb.filekit.dialogs.fileprovider.FileKitFileProvider"
MAIN_ACTIVITY = APP_ID + ".MainActivity"
# M4b: jediný povolený obsah jediného intent-filtru MainActivity
FILTR_LAUNCHERU = [("action", "android.intent.action.MAIN"), ("category", "android.intent.category.LAUNCHER")]
# M5: inicializátory androidx.startup, které nesmí být ve sloučeném manifestu
ZAKAZANE_INICIALIZATORY = (
    "androidx.work.WorkManagerInitializer",
    "androidx.emoji2.text.EmojiCompatInitializer",
)
ZAKAZANE_KOMPONENTY = (
    "androidx.work.impl.foreground.SystemForegroundService",
    "androidx.work.impl.diagnostics.DiagnosticsReceiver",
    "androidx.work.impl.WorkManagerInitializer",
)
M10_VZOR = r"setForeground\(|setForegroundAsync\(|getForegroundInfo"
# Všechny zdroje modulů (`<modul>/src/…`) kromě testových sad (`*Test`, `test`, `testDebug`; ukotveno na modul, vnořený
# adresář `src/jvmTest` uvnitř produkční sady se nevyjímá). Nový adresář zdrojů (např. core/src/jvmCommon, který jde
# přes srcDir do androidMain) tak nikdy nevypadne; testové jvmCommonTest sedí na `*Test`.
M10_CESTY = (
    ":(glob)*/src/**/*.kt", ":(glob)*/src/**/*.java",
    ":(exclude,glob)*/src/*Test/**", ":(exclude,glob)*/src/test/**", ":(exclude,glob)*/src/testDebug/**",
)


class ChybaNastroje(Exception):
    """Chyba prostředí nebo vstupu (exit 2), ne porušení pravidla."""


# ---------------------------------------------------------------- parsování výstupu aapt2

class Uzel:
    def __init__(self, tag, radek):
        self.tag = tag
        self.radek = radek
        self.atr = {}
        self.deti = []

    def get(self, nazev):
        return self.atr.get(nazev)

    def potomci(self, tag=None):
        """Všichni potomci do hloubky (bez sebe), případně jen s daným tagem."""
        for d in self.deti:
            if tag is None or d.tag == tag:
                yield d
            for x in d.potomci(tag):
                yield x

    def deti_tagu(self, tag):
        return [d for d in self.deti if d.tag == tag]


# Přísná gramatika řádků `aapt2 dump xmltree` (bezpecak B): řádek se dělí jen na "\n" (U+2028, U+0085 a další
# znaky, na které dělí str.splitlines(), zůstávají v hodnotě); cokoli mimo tyto tvary = ChybaNastroje.
RE_N = re.compile(r"^( *)N: ([^\s=]*)=(\S*) \(line=\d+\)$")
RE_E = re.compile(r"^( *)E: (\S+) \(line=(\d+)\)$")
RE_A = re.compile(r"^( *)A: ([^\s=\"]+)=(.*)$")
RE_ID = re.compile(r"\(0x[0-9a-fA-F]+\)$")
RAW_DELIC = '" (Raw: "'
# netextové hodnoty (bez uvozovek): boolean, celé číslo dec/hex, odkaz na zdroj/atribut, typované hodnoty
RE_NETEXT = re.compile(
    r"^(?:true|false|-?\d+|0x[0-9a-fA-F]+|[@?]0x[0-9a-fA-F]{8}|@null|-?\d+(?:\.\d+)?(?:dp|sp|px|pt|in|mm|%|f)?"
    r"|\(type 0x[0-9a-fA-F]+\)0x[0-9a-fA-F]+)$")


def kratce(radek):
    return repr(radek[:100])


def jmeno_atributu(lhs):
    lhs = RE_ID.sub("", lhs)
    predpona = ANDROID_NS + ":"
    if lhs.startswith(predpona):
        return "android:" + lhs[len(predpona):]
    return lhs


def hodnota_atributu(zbytek, radek):
    """Hodnota z `A: …=zbytek`. Textová hodnota je `"h" (Raw: "h")` (jen prázdná i `""`); Raw se musí shodovat s hodnotou
    a oddělovač musí být jednoznačný (#78). Netextová hodnota (bez uvozovek) jen z gramatiky RE_NETEXT (bezpecak B).
    Cokoli jiného = ChybaNastroje (raději odmítnout než tiše přijmout)."""
    z = zbytek
    if z.startswith('"'):
        if z.endswith('")') and RAW_DELIC in z:
            if z.count(RAW_DELIC) != 1:
                raise ChybaNastroje("výstup aapt2: nejednoznačná hodnota atributu s (Raw: …): %s" % kratce(radek))
            hodnota, raw = z[1:-2].split(RAW_DELIC)
            if hodnota != raw:
                raise ChybaNastroje("výstup aapt2: hodnota atributu se neshoduje s Raw: %s" % kratce(radek))
            return hodnota
        if z == '""':  # prázdná hodnota; neprázdný text bez Raw by šel podvrhnout přes LF (bezpecak)
            return ""
        raise ChybaNastroje("výstup aapt2: neočekávaný tvar hodnoty atributu: %s" % kratce(radek))
    if RE_NETEXT.match(z):
        return z
    raise ChybaNastroje("výstup aapt2: hodnota atributu mimo gramatiku: %s" % kratce(radek))


def parsuj_xmltree(text):
    """Strom elementů z `aapt2 dump xmltree` (odsazení: potomek +4, atributy elementu +2).

    Přísně: řádky jen N:/E:/A: (a jediný prázdný řádek na konci), duplicitní atribut, atribut s jiným odsazením
    než element + 2 a hodnota mimo gramatiku jsou ChybaNastroje (nikdy tiché přeskočení nebo přepsání).
    """
    koren = None
    zasobnik = []  # (odsazení, uzel)
    radky = text.split("\n")
    if radky and radky[-1] == "":
        radky.pop()
    for radek in radky:
        m = RE_N.match(radek)
        if m:
            continue
        m = RE_E.match(radek)
        if m:
            odsazeni = len(m.group(1))
            uzel = Uzel(m.group(2), int(m.group(3)))
            while zasobnik and zasobnik[-1][0] >= odsazeni:
                zasobnik.pop()
            if zasobnik:
                zasobnik[-1][1].deti.append(uzel)
            elif koren is None:
                koren = uzel
            else:
                raise ChybaNastroje("výstup aapt2 má více kořenových elementů")
            zasobnik.append((odsazeni, uzel))
            continue
        m = RE_A.match(radek)
        if m:
            if not zasobnik:
                raise ChybaNastroje("výstup aapt2: atribut mimo element: %s" % kratce(radek))
            odsazeni_elementu, uzel = zasobnik[-1]
            if len(m.group(1)) != odsazeni_elementu + 2:
                raise ChybaNastroje("výstup aapt2: atribut má jiné odsazení než element + 2: %s" % kratce(radek))
            nazev = jmeno_atributu(m.group(2))
            if nazev in uzel.atr:
                raise ChybaNastroje("výstup aapt2: duplicitní atribut %s v elementu %s: %s" % (nazev, uzel.tag, kratce(radek)))
            uzel.atr[nazev] = hodnota_atributu(m.group(3), radek)
            continue
        raise ChybaNastroje("výstup aapt2: neznámý tvar řádku: %s" % kratce(radek))
    if koren is None:
        raise ChybaNastroje("výstup aapt2 neobsahuje žádný element")
    return koren


RE_ZDROJ = re.compile(r"^( *)resource (0x[0-9a-fA-F]+) (\S+)$")
RE_ZDROJ_VOLNE = re.compile(r"^\s*resource\s")
RE_SOUBOR = re.compile(r"^( +)\([^)]*\) \(file\) (\S+)(?: type=\S+)?$")
RE_SOUBOR_VOLNE = re.compile(r"^\s*\([^)]*\) \(file\)")
RE_BOOL = re.compile(r"^( +)\([^)]*\) (true|false)$")
RE_BOOL_VOLNE = re.compile(r"^\s*\([^)]*\) (?:true|false)\s*$")


def parsuj_zdroje(text):
    """id -> (jméno např. xml/foo, [cesty souborů], [boolean hodnoty všech konfigurací]) z `aapt2 dump resources`.

    Přísně (bezpecak): duplicitní id nebo jméno zdroje a řádky `resource …`, `(file)`, boolean mimo očekávaný tvar
    a odsazení (hodnota přímo pod `resource`, odsazení + 2) jsou ChybaNastroje – řetězec s LF nesmí podvrhnout
    zdroj ani jeho hodnotu. Ostatní řádky (řetězce, styly…) se přeskakují."""
    zdroje = {}
    jmena = set()
    aktualni = None
    odsazeni_zdroje = 0
    for radek in text.split("\n"):
        m = RE_ZDROJ.match(radek)
        if m:
            id_zdroje = m.group(2).lower()
            if id_zdroje in zdroje or m.group(3) in jmena:
                raise ChybaNastroje("výstup aapt2 dump resources: duplicitní zdroj: %s" % kratce(radek))
            aktualni = (m.group(3), [], [])
            odsazeni_zdroje = len(m.group(1))
            zdroje[id_zdroje] = aktualni
            jmena.add(m.group(3))
            continue
        if RE_ZDROJ_VOLNE.match(radek):
            raise ChybaNastroje("výstup aapt2 dump resources: řádek zdroje mimo očekávaný tvar: %s" % kratce(radek))
        m = RE_SOUBOR.match(radek)
        if m is None:
            m = RE_BOOL.match(radek)
            pole = 2
        else:
            pole = 1
        if m:
            if aktualni is None or len(m.group(1)) != odsazeni_zdroje + 2:
                raise ChybaNastroje("výstup aapt2 dump resources: hodnota zdroje s jiným odsazením: %s" % kratce(radek))
            aktualni[pole].append(m.group(2))
            continue
        if RE_SOUBOR_VOLNE.match(radek) or RE_BOOL_VOLNE.match(radek):
            raise ChybaNastroje("výstup aapt2 dump resources: hodnota zdroje mimo očekávaný tvar: %s" % kratce(radek))
    return zdroje


# ---------------------------------------------------------------- kontext jedné kontroly

class Kontrola:
    def __init__(self, aapt2, apk, varianta, popisek):
        self.aapt2 = aapt2
        self.apk = apk
        self.varianta = varianta  # "debug" | "release"
        self.popisek = popisek
        self.porusenich = []
        self._zdroje = None

    def chyba(self, pravidlo, text):
        self.porusenich.append((pravidlo, text))

    def spust(self, *argumenty):
        try:
            p = subprocess.run([self.aapt2, "dump"] + list(argumenty) + [self.apk],
                               stdout=subprocess.PIPE, stderr=subprocess.PIPE, timeout=120)
        except (OSError, subprocess.SubprocessError) as e:
            raise ChybaNastroje("aapt2 nelze spustit (%s)" % type(e).__name__)
        if p.returncode != 0:
            raise ChybaNastroje("aapt2 dump %s selhal (%s): %s" % (
                " ".join(argumenty), self.apk, p.stderr.decode("utf-8", "replace")[:1000].replace("\n", " ")))
        return p.stdout.decode("utf-8", "replace")

    def xml(self, soubor):
        return parsuj_xmltree(self.spust("xmltree", "--file", soubor))

    def zdroje(self):
        if self._zdroje is None:
            self._zdroje = parsuj_zdroje(self.spust("resources"))
        return self._zdroje

    def cesty_zdroje(self, ref, ocekavane_jmeno, pravidlo, kde):
        """Soubory XML, na které odkazuje `ref` (@0x7f…); chyba při jiném jménu zdroje."""
        if ref is None or not re.match(r"^@0x[0-9a-fA-F]+$", ref):
            self.chyba(pravidlo, "%s: odkaz na zdroj %s chybí nebo nemá tvar @0x… (%r)" % (kde, ocekavane_jmeno, ref))
            return []
        nalez = self.zdroje().get(ref[1:].lower())
        if nalez is None:
            raise ChybaNastroje("zdroj %s z %s není ve výpisu aapt2 dump resources (%s)" % (ref, kde, self.apk))
        jmeno, cesty = nalez[0], nalez[1]
        if jmeno != ocekavane_jmeno:
            self.chyba(pravidlo, "%s: odkazuje na %s, čeká se %s" % (kde, jmeno, ocekavane_jmeno))
            return []
        if not cesty:
            raise ChybaNastroje("zdroj %s nemá soubor ve výpisu aapt2 dump resources (%s)" % (jmeno, self.apk))
        return cesty

    def hodnoty_enabled(self, c):
        """Hodnoty android:enabled komponenty ve všech konfiguracích; odkaz @0x… (WorkManager: @bool/…) se dohledá."""
        v = c.get("android:enabled")
        if v is None:
            return ["true"]
        if v in ("true", "false"):
            return [v]
        if re.match(r"^@0x[0-9a-fA-F]+$", v):
            nalez = self.zdroje().get(v[1:].lower())
            if nalez is not None and nalez[0].startswith("bool/") and nalez[2]:
                return list(nalez[2])
        return [v]


# ---------------------------------------------------------------- pravidla

def duvody_procesu(u, app):
    """M2: důvody, proč element s android:process není přesně povolená zkušební obrazovka (prázdný seznam = v pořádku)."""
    duvody = []
    if u.tag != "activity":
        duvody.append("proces smí mít jen activity")
    elif not any(d is u for d in app.deti):
        duvody.append("activity musí být přímý potomek application")
    if u.get("android:name") != ZKUSEBNI_ACTIVITY:
        duvody.append("jméno musí být přesně %s" % ZKUSEBNI_ACTIVITY)
    if u.get("android:process") != ZKUSEBNI_PROCES:
        duvody.append("proces musí být přesně %s" % ZKUSEBNI_PROCES)
    if u.get("android:exported") != "false":
        duvody.append("exported musí být výslovně false (je %r)" % u.get("android:exported"))
    if u.deti_tagu("intent-filter"):
        duvody.append("intent-filter je zakázán")
    for atr in ("android:taskAffinity", "android:launchMode"):
        if u.get(atr) is not None:
            duvody.append("%s je zakázán" % atr[8:])
    return duvody


def kontrola_filtru_launcheru(k, manifest):
    """M4b: MainActivity jen jako launcher – právě jeden intent-filter s MAIN + LAUNCHER, bez atributů a <data>."""
    hlavni = [u for u in manifest.potomci() if u.tag in TAGY_KOMPONENT and u.get("android:name") == MAIN_ACTIVITY]
    if len(hlavni) != 1 or hlavni[0].tag != "activity":
        k.chyba("M4b", "čeká se právě jedna activity %s (je %s)" % (MAIN_ACTIVITY, [u.tag for u in hlavni]))
        return
    filtry = hlavni[0].deti_tagu("intent-filter")
    if len(filtry) != 1:
        k.chyba("M4b", "MainActivity musí mít právě jeden intent-filter (je %d)" % len(filtry))
    for f in filtry:
        obsah = sorted((d.tag, d.get("android:name") or "") for d in f.deti)
        if obsah != FILTR_LAUNCHERU or f.atr:
            k.chyba("M4b", "intent-filter MainActivity smí mít jen action MAIN a category LAUNCHER bez atributů, je %s %s"
                    % (obsah, sorted(f.atr)))


def kontrola_manifest(k, manifest):
    app_list = manifest.deti_tagu("application")
    if len(app_list) != 1:
        k.chyba("M1", "manifest nemá právě jeden element application (%d)" % len(app_list))
        return None
    app = app_list[0]
    # ID aplikace: release (i universal APK z AAB) = produkční, debug = .debug
    ocekavane_id = APP_ID + (".debug" if k.varianta == "debug" else "")
    if manifest.get("package") != ocekavane_id:
        k.chyba("ID", "package=%r, čeká se %s (%s)" % (manifest.get("package"), ocekavane_id, k.varianta))
    # M1
    if app.get("android:allowBackup") != "false":
        k.chyba("M1", "application: allowBackup musí být false (je %r)" % app.get("android:allowBackup"))
    for atr in ("android:dataExtractionRules", "android:networkSecurityConfig"):
        if app.get(atr) is None:
            k.chyba("M1", "application: chybí %s" % atr)
    if app.get("android:usesCleartextTraffic") not in (None, "false"):
        k.chyba("M1", "application: usesCleartextTraffic=%s" % app.get("android:usesCleartextTraffic"))
    if manifest.get("android:sharedUserId") is not None:
        k.chyba("M1", "manifest: sharedUserId je zakázán")
    if app.get("android:backupAgent") is not None:
        k.chyba("M1", "application: backupAgent je zakázán")
    for atr in ("android:fullBackupOnly", "android:backupInForeground", "android:testOnly"):
        if app.get(atr) not in (None, "false"):
            k.chyba("M1", "application: %s=%s je zakázáno" % (atr[8:], app.get(atr)))
    if k.varianta == "release" and app.get("android:debuggable") not in (None, "false"):
        k.chyba("M1", "release: application je debuggable")
    vlastnosti = [p for p in app.deti_tagu("property") if p.get("android:name") == VLASTNOST_ZALOHY]
    if len(vlastnosti) != 1:
        k.chyba("M1", "application: chybí (nebo je vícekrát) property %s (přesný název; jiný systém tiše ignoruje)"
                % VLASTNOST_ZALOHY)
    elif vlastnosti[0].get("android:value") != "true":
        k.chyba("M1", "property %s musí mít hodnotu true (je %r)" % (VLASTNOST_ZALOHY, vlastnosti[0].get("android:value")))
    # M2: jediná výjimka (docs/45 kap. 4, schválil autor 19. 12. 2026) = zkušební obrazovka v odděleném procesu
    vsechny = [manifest] + list(manifest.potomci())
    s_procesem = [u for u in vsechny if u.get("android:process") is not None]
    if len(s_procesem) > 1:
        k.chyba("M2", "android:process má víc než jeden element (%d), povolen je právě jeden" % len(s_procesem))
    for u in s_procesem:
        for duvod in duvody_procesu(u, app):
            k.chyba("M2", "%s %s: android:process=%s – %s" % (u.tag, u.get("android:name"), u.get("android:process"), duvod))
    for u in vsechny:
        if u.get("android:name") == ZKUSEBNI_ACTIVITY and u.get("android:process") is None:
            k.chyba("M2", "%s %s musí běžet v procesu %s (chybí android:process)" % (u.tag, ZKUSEBNI_ACTIVITY, ZKUSEBNI_PROCES))
        if u.get("android:multiprocess") not in (None, "false"):
            k.chyba("M2", "%s %s: multiprocess=%s je zakázáno" % (u.tag, u.get("android:name"), u.get("android:multiprocess")))
    # M3
    for u in vsechny:
        if u.get("android:directBootAware") not in (None, "false"):
            k.chyba("M3", "%s %s: directBootAware=%s" % (u.tag, u.get("android:name"), u.get("android:directBootAware")))
        if u.get("android:defaultToDeviceProtectedStorage") not in (None, "false"):
            k.chyba("M3", "%s: defaultToDeviceProtectedStorage=%s" % (u.tag, u.get("android:defaultToDeviceProtectedStorage")))
    # M4
    for tag in TAGY_KOMPONENT:
        for c in app.deti_tagu(tag):
            jmeno = c.get("android:name")
            exportovana = c.get("android:exported")
            if exportovana is None:
                # bez atributu: provider ne (target >= 17), ostatní jen s intent-filter
                exportovana = "true" if (tag != "provider" and c.deti_tagu("intent-filter")) else "false"
            if exportovana == "false":
                continue  # cokoli jiného než literál false (i odkaz @0x… na zdroj) se bere jako exportováno
            opravneni = c.get("android:permission")
            enabled = k.hodnoty_enabled(c)
            povolene = jmeno in EXPORTOVANE and EXPORTOVANE[jmeno] == opravneni and all(v == "true" for v in enabled)
            if not povolene:
                k.chyba("M4", "exportovaná komponenta mimo povolené dvojice: %s %s (exported=%s, permission=%s, enabled=%s)"
                        % (tag, jmeno, c.get("android:exported"), opravneni, ",".join(enabled)))
    # M4b
    kontrola_filtru_launcheru(k, manifest)
    # M5
    for c in manifest.potomci():
        if c.get("android:name") in ZAKAZANE_KOMPONENTY and c.tag in TAGY_KOMPONENT + ("meta-data",):
            k.chyba("M5", "%s %s nesmí být ve sloučeném manifestu" % (c.tag, c.get("android:name")))
        if c.tag == "meta-data" and c.get("android:name") in ZAKAZANE_INICIALIZATORY:
            k.chyba("M5", "InitializationProvider obsahuje %s" % c.get("android:name"))
    # M8
    balicek = manifest.get("package") or ""
    dynamicke = balicek + ".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"
    for tag in TAGY_OPRAVNENI:
        for p in manifest.deti_tagu(tag):
            jmeno = p.get("android:name") or ""
            if ZAKAZANA_OPRAVNENI_RE.match(jmeno):
                k.chyba("M8", "zakázané oprávnění %s" % jmeno)
            elif jmeno != dynamicke and jmeno not in POVOLENA_OPRAVNENI:
                k.chyba("M8", "oprávnění mimo allowlist: %s" % jmeno)
            # M8b
            if jmeno in BT_OPRAVNENI and p.get("android:maxSdkVersion") is not None:
                k.chyba("M8b", "%s nesmí mít maxSdkVersion" % jmeno)
            if jmeno == BT_SCAN and _cislo(p.get("android:usesPermissionFlags")) != NEVER_FOR_LOCATION:
                k.chyba("M8b", "%s musí mít usesPermissionFlags přesně neverForLocation (0x10000), je %r"
                        % (jmeno, p.get("android:usesPermissionFlags")))
    # M8c
    for f in manifest.deti_tagu("uses-feature"):
        jmeno = f.get("android:name") or ""
        if jmeno.startswith("android.hardware.bluetooth") and f.get("android:required") != "false":
            k.chyba("M8c", "uses-feature %s musí mít required=false, je %r" % (jmeno, f.get("android:required")))
    for p in manifest.deti_tagu("permission"):
        jmeno = p.get("android:name")
        if jmeno != dynamicke:
            k.chyba("M8", "deklarace oprávnění mimo povolenou: %s" % jmeno)
        elif _cislo(p.get("android:protectionLevel")) != 0x2:
            k.chyba("M8", "%s musí mít protectionLevel=signature (0x2), je %r" % (jmeno, p.get("android:protectionLevel")))
    return app


def _cislo(hodnota):
    try:
        return int(hodnota, 0)
    except (TypeError, ValueError):
        return None


def kontrola_nsc(k, cesty):
    for cesta in cesty:
        koren = k.xml(cesta)
        kde = "NSC (%s)" % cesta
        if koren.tag != "network-security-config":
            k.chyba("M6", "%s: kořen %s" % (kde, koren.tag))
            continue
        bases = koren.deti_tagu("base-config")
        if len(bases) != 1:
            k.chyba("M6", "%s: čeká se právě jeden base-config (%d)" % (kde, len(bases)))
        for b in bases:
            if b.get("cleartextTrafficPermitted") != "false":
                k.chyba("M6", "%s: base-config cleartextTrafficPermitted musí být false (je %r)"
                        % (kde, b.get("cleartextTrafficPermitted")))
            if not any(c.get("src") == "system" for c in b.potomci("certificates")):
                k.chyba("M6", "%s: base-config bez kotvy src=system" % kde)
        for d in koren.potomci("debug-overrides"):
            k.chyba("M6", "%s: debug-overrides je zakázáno (platí i pro debug)" % kde)
        for c in koren.potomci("certificates"):
            if c.get("src") != "system":
                k.chyba("M6", "%s: kotva src=%r (povolena jen system)" % (kde, c.get("src")))
        for d in koren.potomci("domain-config"):
            if d.get("cleartextTrafficPermitted") not in (None, "false"):
                k.chyba("M6", "%s: domain-config cleartextTrafficPermitted=%s" % (kde, d.get("cleartextTrafficPermitted")))


def kontrola_zaloha(k, cesty):
    for cesta in cesty:
        koren = k.xml(cesta)
        kde = "data_extraction_rules (%s)" % cesta
        if koren.tag != "data-extraction-rules":
            k.chyba("M7", "%s: kořen %s" % (kde, koren.tag))
            continue
        for i in koren.potomci("include"):
            k.chyba("M7", "%s: include je zakázáno" % kde)
        tagy = sorted(d.tag for d in koren.deti)
        if tagy != sorted(SEKCE):
            k.chyba("M7", "%s: sekce %s, čekají se právě %s" % (kde, tagy, list(SEKCE)))
            continue
        for tag in SEKCE:
            sekce = koren.deti_tagu(tag)[0]
            domeny = []
            for d in sekce.deti:
                if d.tag == "exclude":
                    domeny.append(d.get("domain"))
                    if d.get("path") != ".":
                        k.chyba("M7", "%s: %s exclude domain=%s path=%r (čeká se .)" % (kde, tag, d.get("domain"), d.get("path")))
                elif d.tag == "platform-specific-params" and tag == "cross-platform-transfer":
                    pass
                elif d.tag != "include":
                    k.chyba("M7", "%s: %s obsahuje nečekaný element %s" % (kde, tag, d.tag))
            if sorted(domeny, key=str) != sorted(DOMENY):
                k.chyba("M7", "%s: %s má domény %s, čeká se právě 9 unikátních %s" % (kde, tag, sorted(domeny, key=str), sorted(DOMENY)))
            if tag == "cross-platform-transfer":
                if sekce.get("platform") != "ios":
                    k.chyba("M7", "%s: cross-platform-transfer platform=%r" % (kde, sekce.get("platform")))
                psp = sekce.deti_tagu("platform-specific-params")
                if len(psp) != 1:
                    k.chyba("M7", "%s: chybí (nebo je vícekrát) platform-specific-params" % kde)
                else:
                    p = psp[0]
                    if p.get("bundleId") != APP_ID:
                        k.chyba("M7", "%s: bundleId=%r (čeká se %s)" % (kde, p.get("bundleId"), APP_ID))
                    if p.get("teamId") != TEAM_ID:
                        k.chyba("M7", "%s: teamId=%r (čeká se řetězec %s; číselná hodnota = AAPT2 ztratil text)"
                                % (kde, p.get("teamId"), TEAM_ID))
                    if p.get("contentVersion") != "0":
                        k.chyba("M7", "%s: contentVersion=%r (čeká se 0)" % (kde, p.get("contentVersion")))
            elif sekce.deti_tagu("platform-specific-params"):
                k.chyba("M7", "%s: platform-specific-params jen v cross-platform-transfer" % kde)


M9_POVOLENE = frozenset({("cache-path", "export-logu/"), ("cache-path", "uctenky/"), ("cache-path", "export-csv/")})
RE_M9_CESTA = re.compile(r"[a-z-]+/\Z")


def kontrola_fileprovider(k, app):
    nalezeno = False
    for p in app.deti_tagu("provider"):
        for m in p.deti_tagu("meta-data"):
            if m.get("android:name") != "android.support.FILE_PROVIDER_PATHS":
                continue
            kde = "provider %s" % p.get("android:name")
            if p.get("android:name") == FILEKIT_PROVIDER:
                nalezeno = True
            ocek = "xml/filekit_file_paths"
            for cesta in k.cesty_zdroje(m.get("android:resource"), ocek, "M9", kde):
                koren = k.xml(cesta)
                # FileProvider bere elementy v libovolné hloubce (parsePathStrategy) → kontrolovat všechny
                # potomky, nejen přímé děti (bezpecak, ověření M9); povolené položky nesmí mít děti.
                obsah = [(d.tag, d.get("path")) for d in koren.potomci()]
                if any(d.deti for d in koren.potomci()):
                    obsah.append(("zanořený element", None))
                # Povolené jsou jen tyto položky, každá nejvýš jednou (export logu; PDF účtenky, docs/34,
                # autor 15. 12. 2026; kopie exportu CSV pro sdílení, docs/40 kap. 6.5, autor 17. 12. 2026,
                # Q 4 A). Jiný typ, jiná cesta, duplicita nebo další položka = chyba.
                # Cesta musí mít tvar `^[a-z-]+/$` (bez uvozovek, `..`, vnoření) i bez ohledu na seznam povolených.
                if koren.tag != "paths" or not obsah or len(set(obsah)) != len(obsah) \
                        or any(o not in M9_POVOLENE for o in obsah) \
                        or any(p is None or not RE_M9_CESTA.match(p) for _, p in obsah):
                    k.chyba("M9", "%s (%s): povoleny jen %s, je %s" % (kde, cesta, sorted(M9_POVOLENE), obsah))
    if not nalezeno:
        k.chyba("M9", "provider %s s FILE_PROVIDER_PATHS nenalezen (FileKit změněn? upravit pravidlo M9)" % FILEKIT_PROVIDER)


def zkontroluj_apk(aapt2, apk, varianta, popisek):
    """Vrátí seznam porušení [(pravidlo, text)]; chyba prostředí = ChybaNastroje."""
    if not os.path.isfile(apk):
        raise ChybaNastroje("APK neexistuje: %s" % apk)
    k = Kontrola(aapt2, apk, varianta, popisek)
    manifest = k.xml("AndroidManifest.xml")
    if manifest.tag != "manifest":
        raise ChybaNastroje("AndroidManifest.xml v %s nemá kořen manifest" % apk)
    app = kontrola_manifest(k, manifest)
    if app is not None:
        zal = k.cesty_zdroje(app.get("android:dataExtractionRules"), "xml/data_extraction_rules", "M7", "dataExtractionRules")
        nsc = k.cesty_zdroje(app.get("android:networkSecurityConfig"), "xml/network_security_config", "M6", "networkSecurityConfig")
        kontrola_zaloha(k, zal)
        kontrola_nsc(k, nsc)
        kontrola_fileprovider(k, app)
    return k.porusenich


# ---------------------------------------------------------------- M10 (zdrojový grep)

def koren_repa():
    try:
        p = subprocess.run(["git", "rev-parse", "--show-toplevel"], stdout=subprocess.PIPE, stderr=subprocess.PIPE)
    except OSError:
        raise ChybaNastroje("git nelze spustit")
    top = p.stdout.decode("utf-8", "replace").strip()
    if p.returncode != 0 or not top:
        raise ChybaNastroje("není git repozitář (git rev-parse selhal)")
    return top


def kontrola_zdroju():
    """M10: žádné setForeground(, setForegroundAsync( ani getForegroundInfo v produkčních zdrojích. Vrací porušení."""
    top = koren_repa()
    seznam = subprocess.run(["git", "ls-files", "--"] + list(M10_CESTY), cwd=top,
                            stdout=subprocess.PIPE, stderr=subprocess.PIPE)
    if seznam.returncode != 0:
        raise ChybaNastroje("git ls-files selhal (M10)")
    if not seznam.stdout.strip():
        raise ChybaNastroje("M10: žádné soubory v rozsahu <modul>/src (přejmenovaný modul by pravidlo tiše vypnul)")
    p = subprocess.run(["git", "grep", "-n", "-E", "-e", M10_VZOR, "--"] + list(M10_CESTY), cwd=top,
                       stdout=subprocess.PIPE, stderr=subprocess.PIPE)
    if p.returncode == 1:
        return []
    if p.returncode != 0:
        raise ChybaNastroje("git grep selhal (M10, %d)" % p.returncode)
    return [("M10", "setForeground*/getForegroundInfo (WorkManager bez foreground služby): " + r)
            for r in p.stdout.decode("utf-8", "replace").splitlines()]


# ---------------------------------------------------------------- nástroje a vstupy

def najdi_aapt2():
    if os.environ.get("AAPT2"):
        return os.environ["AAPT2"]
    sdk = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
    if sdk and os.path.isdir(os.path.join(sdk, "build-tools")):
        nalezene = []
        for verze in os.listdir(os.path.join(sdk, "build-tools")):
            cesta = os.path.join(sdk, "build-tools", verze, "aapt2")
            if os.path.isfile(cesta):
                nalezene.append((_verze(verze), cesta))
        if nalezene:
            return sorted(nalezene)[-1][1]
    return shutil.which("aapt2")


def _verze(text):
    return tuple(int(x) if x.isdigit() else 0 for x in re.split(r"[.\-]", text))


def najdi_bundletool():
    cesta = os.environ.get("BUNDLETOOL") or shutil.which("bundletool")
    if not cesta:
        raise ChybaNastroje("bundletool nenalezen (proměnná BUNDLETOOL = cesta k bundletool(.jar), nebo bundletool v PATH)")
    if not os.path.isfile(cesta):
        raise ChybaNastroje("bundletool neexistuje: %s" % cesta)
    return ["java", "-jar", cesta] if cesta.endswith(".jar") else [cesta]


def najdi_ladici_keystore():
    cesta = os.environ.get("ANDROID_DEBUG_KEYSTORE") or os.path.join(os.path.expanduser("~"), ".android", "debug.keystore")
    if os.path.basename(cesta) != "debug.keystore":
        raise ChybaNastroje("podepisovat smí jen ladicí keystore (soubor debug.keystore), ne %s" % os.path.basename(cesta))
    if not os.path.isfile(cesta):
        raise ChybaNastroje("ladicí keystore %s neexistuje (vznikne prvním ladicím sestavením Androidu)" % cesta)
    return cesta


def apk_z_metadat(typ, meta):
    if not os.path.isfile(meta):
        raise ChybaNastroje("output-metadata.json neexistuje: %s" % meta)
    try:
        with open(meta, encoding="utf-8") as f:
            data = json.load(f)
    except (OSError, ValueError) as e:
        raise ChybaNastroje("nečitelný %s (%s)" % (meta, type(e).__name__))
    if not isinstance(data, dict) or data.get("variantName") != typ:
        raise ChybaNastroje("%s: variantName není %r" % (meta, typ))
    elements = data.get("elements")
    if not isinstance(elements, list) or not elements:
        raise ChybaNastroje("%s: žádný výstup v elements" % meta)
    adresar = os.path.dirname(meta) or "."
    vysledek = []
    for e in elements:
        soubor = e.get("outputFile") if isinstance(e, dict) else None
        if not isinstance(soubor, str) or not soubor or "/" in soubor or "\\" in soubor or "\n" in soubor \
                or soubor in (".", ".."):
            raise ChybaNastroje("%s: neplatný outputFile %r" % (meta, soubor))
        vysledek.append(os.path.join(adresar, soubor))
    return vysledek


def priprav_aab(aab, prac):
    """Universal APK z AAB podepsané jen ladicím keystore. Vrací (cesta k APK, výstup dump manifest)."""
    if not os.path.isfile(aab):
        raise ChybaNastroje("AAB neexistuje: %s" % aab)
    bt = najdi_bundletool()
    ks = najdi_ladici_keystore()
    # heslo ladicího keystore (veřejná výchozí hodnota AGP) jen přes soubor, nikdy v argumentech příkazu
    heslo = os.path.join(prac, "ks.pass")
    fd = os.open(heslo, os.O_WRONLY | os.O_CREAT | os.O_EXCL, stat.S_IRUSR | stat.S_IWUSR)
    with os.fdopen(fd, "w") as f:
        f.write("android\n")
    vystup = os.path.join(prac, "aab.apks")

    def bundletool(*argumenty):
        try:
            p = subprocess.run(bt + list(argumenty), stdout=subprocess.PIPE, stderr=subprocess.PIPE, timeout=600)
        except (OSError, subprocess.SubprocessError) as e:
            raise ChybaNastroje("bundletool nelze spustit (%s)" % type(e).__name__)
        if p.returncode != 0:
            raise ChybaNastroje("bundletool %s selhal: %s" % (argumenty[0], p.stderr.decode("utf-8", "replace")[:1000].replace("\n", " ")))
        return p.stdout.decode("utf-8", "replace")

    manifest = bundletool("dump", "manifest", "--bundle=" + aab)
    bundletool("build-apks", "--bundle=" + aab, "--output=" + vystup, "--mode=universal", "--ks=" + ks,
               "--ks-pass=file:" + heslo, "--ks-key-alias=androiddebugkey", "--key-pass=file:" + heslo)
    try:
        with zipfile.ZipFile(vystup) as z:
            data = z.read("universal.apk")
    except (OSError, KeyError, zipfile.BadZipFile) as e:
        raise ChybaNastroje("výstup build-apks neobsahuje universal.apk (%s)" % type(e).__name__)
    apk = os.path.join(prac, "universal.apk")
    with open(apk, "wb") as f:
        f.write(data)
    return apk, manifest


def kontrola_aab_manifestu(text):
    """Lehká kontrola výpisu `bundletool dump manifest` (rozhoduje universal APK)."""
    chyby = []
    if 'android:allowBackup="false"' not in text:
        chyby.append(("M1", "AAB manifest: allowBackup není false"))
    for atr in ("android:dataExtractionRules=", "android:networkSecurityConfig="):
        if atr not in text:
            chyby.append(("M1", "AAB manifest: chybí %s" % atr[:-1]))
    if 'usesCleartextTraffic="true"' in text:
        chyby.append(("M1", "AAB manifest: usesCleartextTraffic=true"))
    prop = re.search(r"<property\b[^>]*%s[^>]*>" % re.escape(VLASTNOST_ZALOHY), text, re.S)
    if not prop or 'android:value="true"' not in prop.group(0):
        chyby.append(("M1", "AAB manifest: chybí property %s=true" % VLASTNOST_ZALOHY))
    return chyby


# ---------------------------------------------------------------- hlavní běh

def nahlas(popisek, varianta, porusenich):
    for pravidlo, text in porusenich:
        sys.stderr.write("%s: PORUŠENÍ %s [%s %s] – %s\n" % (PRIKAZ, pravidlo, varianta, popisek, text))


def main(argv):
    ulohy = []  # (typ apk|aab, varianta, cesta)
    jen_zdroje = False
    if "--jen-zdroje" in argv and any(a in ("--debug", "--release", "--debug-metadata", "--release-metadata", "--aab")
                                      for a in argv):
        raise ChybaNastroje("--jen-zdroje nelze kombinovat s --debug/--release/--aab (artefakty by se mlčky přeskočily)")
    i = 0
    default_meta = {"debug": "androidApp/build/outputs/apk/debug/output-metadata.json",
                    "release": "androidApp/build/outputs/apk/release/output-metadata.json"}
    if not argv:
        argv = ["--debug-metadata", default_meta["debug"], "--release-metadata", default_meta["release"]]
    while i < len(argv):
        a = argv[i]
        if a == "--jen-zdroje":
            jen_zdroje = True
            i += 1
            continue
        if a in ("--debug", "--release", "--debug-metadata", "--release-metadata", "--aab"):
            if i + 1 >= len(argv):
                raise ChybaNastroje("%s bez hodnoty" % a)
            hodnota = argv[i + 1]
            typ = a[2:].replace("-metadata", "")
            if a == "--aab":
                ulohy.append(("aab", "release", hodnota))
            elif a.endswith("-metadata"):
                for apk in apk_z_metadat(typ, hodnota):
                    ulohy.append(("apk", typ, apk))
            else:
                ulohy.append(("apk", typ, hodnota))
            i += 2
            continue
        raise ChybaNastroje("neznámý argument: %s" % a)
    porusenich = 0
    if ulohy and not jen_zdroje:
        aapt2 = najdi_aapt2()
        if not aapt2 or not os.path.isfile(aapt2) or not os.access(aapt2, os.X_OK):
            raise ChybaNastroje("aapt2 nenalezen (AAPT2, $ANDROID_HOME/build-tools/*/aapt2 nebo PATH)")
        prac = tempfile.mkdtemp(prefix="kontrola-manifestu.")
        try:
            for druh, varianta, cesta in ulohy:
                if druh == "aab":
                    apk, manifest_text = priprav_aab(cesta, prac)
                    chyby = kontrola_aab_manifestu(manifest_text)
                    nahlas(cesta, "aab", chyby)
                    porusenich += len(chyby)
                    cesta = apk
                chyby = zkontroluj_apk(aapt2, cesta, varianta, os.path.basename(cesta))
                nahlas(cesta, varianta, chyby)
                porusenich += len(chyby)
                if not chyby:
                    print("%s: %s %s – M1–M9 OK" % (PRIKAZ, varianta, cesta))
        finally:
            shutil.rmtree(prac, ignore_errors=True)
    elif not ulohy and not jen_zdroje:
        raise ChybaNastroje("chybí vstup (--debug/--release <apk>, --*-metadata <json>, --aab <soubor>, --jen-zdroje)")
    chyby = kontrola_zdroju()
    nahlas("zdroje", "zdroje", chyby)
    porusenich += len(chyby)
    if porusenich:
        sys.stderr.write("%s: ✖ %d porušení\n" % (PRIKAZ, porusenich))
        return 1
    print("%s: OK" % PRIKAZ)
    return 0


# ---------------------------------------------------------------- samotest

class Raw(str):
    """Hodnota atributu bez uvozovek (číslo, boolean, odkaz)."""


class BezRaw(str):
    """Textová hodnota vypsaná bez (Raw: "…")."""


class RawJiny(str):
    """Textová hodnota, jejíž část (Raw: "…") se liší od hodnoty (výpis aapt2 se nesmí tiše přijmout)."""

    def __new__(cls, hodnota, raw):
        o = super().__new__(cls, hodnota)
        o.raw = raw
        return o


def E(tag, atr=None, deti=None):
    return {"tag": tag, "atr": dict(atr or {}), "deti": list(deti or [])}


def vykresli(uzel, odsazeni=2):
    radky = ["%sE: %s (line=1)" % (" " * odsazeni, uzel["tag"])]
    for nazev, hodnota in uzel["atr"].items():
        if nazev.startswith("android:"):
            lhs = "%s:%s(0x01010003)" % (ANDROID_NS, nazev[8:])
        else:
            lhs = nazev
        if isinstance(hodnota, Raw):
            rhs = str(hodnota)
        elif isinstance(hodnota, bool):
            rhs = "true" if hodnota else "false"
        elif isinstance(hodnota, BezRaw):
            rhs = '"%s"' % hodnota
        elif isinstance(hodnota, RawJiny):
            rhs = '"%s" (Raw: "%s")' % (hodnota, hodnota.raw)
        else:
            rhs = '"%s" (Raw: "%s")' % (hodnota, hodnota)
        radky.append("%sA: %s=%s" % (" " * (odsazeni + 2), lhs, rhs))
    for d in uzel["deti"]:
        radky.extend(vykresli(d, odsazeni + 4))
    return radky


def vykresli_dump(uzel):
    radky = ["N: android=%s (line=2)" % ANDROID_NS] if uzel["tag"] == "manifest" else []
    return "\n".join(radky + vykresli(uzel)) + "\n"


def dobra_pravidla():
    excl = [E("exclude", {"domain": d, "path": "."}) for d in sorted(DOMENY)]
    return E("data-extraction-rules", {}, [
        E("cloud-backup", {}, copy.deepcopy(excl)),
        E("device-transfer", {}, copy.deepcopy(excl)),
        E("cross-platform-transfer", {"platform": "ios"}, copy.deepcopy(excl) + [
            E("platform-specific-params", {"bundleId": APP_ID, "teamId": TEAM_ID, "contentVersion": Raw("0")})]),
    ])


def dobra_nsc():
    return E("network-security-config", {}, [
        E("base-config", {"cleartextTrafficPermitted": Raw("false")}, [E("trust-anchors", {}, [
            E("certificates", {"src": "system"})])])])


def dobre_cesty():
    return E("paths", {}, [E("cache-path", {"name": "export", "path": "export-logu/"})])


def dobry_manifest(balicek, ladici):
    perm = balicek + ".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"
    app_atr = {
        "android:name": "cz.ok3nko.pokladna.PokladnaApplication", "android:allowBackup": False,
        "android:networkSecurityConfig": Raw("@0x7f0f0002"), "android:dataExtractionRules": Raw("@0x7f0f0000"),
    }
    if ladici:
        app_atr["android:debuggable"] = True
    return E("manifest", {"package": balicek}, [
        E("uses-sdk", {"android:minSdkVersion": Raw("31"), "android:targetSdkVersion": Raw("37")}),
        E("uses-permission", {"android:name": "android.permission.INTERNET"}),
        E("uses-permission", {"android:name": "android.permission.ACCESS_NETWORK_STATE"}),
        E("permission", {"android:name": perm, "android:protectionLevel": Raw("0x00000002")}),
        E("uses-permission", {"android:name": perm}),
        E("application", app_atr, [
            E("property", {"android:name": VLASTNOST_ZALOHY, "android:value": True}),
            E("activity", {"android:name": "cz.ok3nko.pokladna.MainActivity", "android:exported": True}, [
                E("intent-filter", {}, [E("action", {"android:name": "android.intent.action.MAIN"}),
                                        E("category", {"android:name": "android.intent.category.LAUNCHER"})])]),
            E("activity", {"android:name": ZKUSEBNI_ACTIVITY, "android:exported": False,
                           "android:process": ZKUSEBNI_PROCES}),
            E("provider", {"android:name": "androidx.startup.InitializationProvider", "android:exported": False}, [
                E("meta-data", {"android:name": "androidx.lifecycle.ProcessLifecycleInitializer",
                                "android:value": "androidx.startup"})]),
            E("provider", {"android:name": FILEKIT_PROVIDER, "android:exported": False}, [
                E("meta-data", {"android:name": "android.support.FILE_PROVIDER_PATHS",
                                "android:resource": Raw("@0x7f0f0001")})]),
            E("service", {"android:name": "com.google.android.gms.metadata.ModuleDependencies",
                          "android:enabled": False, "android:exported": False}, [
                E("intent-filter", {}, [E("action", {"android:name": "com.google.android.gms.metadata.MODULE_DEPENDENCIES"})])]),
            E("receiver", {"android:name": "androidx.profileinstaller.ProfileInstallReceiver",
                           "android:permission": "android.permission.DUMP", "android:enabled": True,
                           "android:exported": True, "android:directBootAware": False}, [
                E("intent-filter", {}, [E("action", {"android:name": "androidx.profileinstaller.action.INSTALL_PROFILE"})])]),
        ]),
    ])


def dobry_apk(ladici, zkracene):
    """Obsah falešného APK: soubor -> text výpisu (JSON, čte ho falešné aapt2)."""
    xml = lambda n: "res/%s.xml" % n if zkracene else "res/xml/%s.xml" % n  # noqa: E731
    cesty = {"data_extraction_rules": xml("4j") if zkracene else xml("data_extraction_rules"),
             "filekit_file_paths": xml("v9") if zkracene else xml("filekit_file_paths"),
             "network_security_config": xml("8G") if zkracene else xml("network_security_config")}
    zdroje = ["      resource 0x7f0f0000 xml/data_extraction_rules", "        () (file) %s type=XML" % cesty["data_extraction_rules"],
              "      resource 0x7f0f0001 xml/filekit_file_paths", "        () (file) %s type=XML" % cesty["filekit_file_paths"],
              "      resource 0x7f0f0002 xml/network_security_config", "        () (file) %s type=XML" % cesty["network_security_config"]]
    balicek = APP_ID + (".debug" if ladici else "")
    return {
        "_cesty": cesty,
        "AndroidManifest.xml": dobry_manifest(balicek, ladici),
        cesty["data_extraction_rules"]: dobra_pravidla(),
        cesty["network_security_config"]: dobra_nsc(),
        cesty["filekit_file_paths"]: dobre_cesty(),
        "resources": "\n".join(["Package name=%s id=7f" % balicek, "  type xml id=0f entryCount=3"] + zdroje) + "\n",
    }


def uloz_apk(cesta, obsah):
    vystup = {}
    for klic, hodnota in obsah.items():
        if klic == "_cesty":
            continue
        vystup[klic] = hodnota if isinstance(hodnota, str) else vykresli_dump(hodnota)
    with open(cesta, "w", encoding="utf-8") as f:
        json.dump(vystup, f)


FALESNE_AAPT2 = '''#!%(py)s
import json, sys
a = sys.argv[1:]
if a[:2] == ["dump", "resources"] and len(a) == 3:
    klic, apk = "resources", a[2]
elif a[:3] == ["dump", "xmltree", "--file"] and len(a) == 5:
    klic, apk = a[3], a[4]
else:
    sys.exit(9)
try:
    with open(apk, encoding="utf-8") as f:
        d = json.load(f)
except Exception:
    sys.stderr.write("error: not an apk\\n")
    sys.exit(1)
if klic not in d:
    sys.stderr.write("znacka-stderr-aapt2: failed to find file.\\n")
    sys.exit(1)
sys.stdout.write(d[klic])
'''

FALESNY_BUNDLETOOL = '''#!%(py)s
import json, os, sys, zipfile
a = sys.argv[1:]
with open(os.environ["BUNDLETOOL_LOG"], "a", encoding="utf-8") as f:
    f.write(" ".join(a) + "\\n")
arg = dict(x[2:].split("=", 1) for x in a if x.startswith("--") and "=" in x)
with open(arg["bundle"], encoding="utf-8") as f:
    d = json.load(f)
if a[:2] == ["dump", "manifest"]:
    sys.stdout.write(d.get("bundle-manifest", ""))
elif a[0] == "build-apks":
    if not arg.get("ks-pass", "").startswith("file:") or not arg.get("key-pass", "").startswith("file:"):
        sys.stderr.write("heslo musi byt file:\\n")
        sys.exit(3)
    with zipfile.ZipFile(arg["output"], "w") as z:
        z.writestr("universal.apk", json.dumps(d["universal"]))
else:
    sys.exit(9)
'''


def samotest(skript):
    tmp = tempfile.mkdtemp(prefix="kontrola-manifestu-samotest.")
    selhalo = [0]
    pocet = [0]
    try:
        aapt2 = os.path.join(tmp, "aapt2")
        bundletool = os.path.join(tmp, "bundletool")
        for cesta, sablona in ((aapt2, FALESNE_AAPT2), (bundletool, FALESNY_BUNDLETOOL)):
            with open(cesta, "w", encoding="utf-8") as f:
                f.write(sablona % {"py": sys.executable})
            os.chmod(cesta, 0o755)
        ks = os.path.join(tmp, "ks", "debug.keystore")
        os.makedirs(os.path.dirname(ks))
        with open(ks, "wb") as f:
            f.write(b"x")
        log = os.path.join(tmp, "bundletool.log")
        repo = os.path.join(tmp, "repo")
        os.makedirs(os.path.join(repo, "shared", "src", "androidMain", "kotlin"))
        os.makedirs(os.path.join(repo, "tools", "ci"))
        for rel, obsah in (("shared/src/androidMain/kotlin/A.kt", "val x = 1\n"),):
            with open(os.path.join(repo, rel), "w", encoding="utf-8") as f:
                f.write(obsah)
        git = ["git", "-c", "user.name=t", "-c", "user.email=t@t", "-c", "commit.gpgsign=false"]
        env_git = {k: v for k, v in os.environ.items() if not k.startswith("GIT_")}
        subprocess.run(git + ["init", "-q"], cwd=repo, check=True, env=env_git)
        subprocess.run(["git", "add", "-A"], cwd=repo, check=True, env=env_git)

        def spust(argumenty, extra_env=None, cwd=repo):
            env = dict(env_git)
            env.update({"AAPT2": aapt2, "BUNDLETOOL": bundletool, "BUNDLETOOL_LOG": log, "ANDROID_DEBUG_KEYSTORE": ks})
            env.update(extra_env or {})
            p = subprocess.run([sys.executable, "-I", skript] + argumenty, cwd=cwd, env=env,
                               stdout=subprocess.PIPE, stderr=subprocess.PIPE)
            return p.returncode, p.stderr.decode("utf-8", "replace")

        def ocekavej(popis, rc_ocek, rc, err, pravidlo=None):
            pocet[0] += 1
            if rc != rc_ocek or (pravidlo and rc_ocek == 1 and ("PORUŠENÍ %s " % pravidlo) not in err):
                sys.stdout.write("samotest SELHAL: %s (čekáno exit %d%s, bylo %d; %s)\n" % (
                    popis, rc_ocek, " " + pravidlo if pravidlo else "", rc, err.strip()[:300].replace("\n", " | ")))
                selhalo[0] += 1

        cislo = [0]

        def apk_pripad(popis, rc_ocek, mutace=None, pravidlo=None, ladici=False, zkracene=True):
            obsah = dobry_apk(ladici, zkracene)
            if mutace:
                mutace(obsah)
            cislo[0] += 1
            apk = os.path.join(tmp, "a%d.apk" % cislo[0])
            uloz_apk(apk, obsah)
            rc, err = spust(["--debug" if ladici else "--release", apk])
            ocekavej(popis, rc_ocek, rc, err, pravidlo)

        def najdi(strom, tag, jmeno=None, atr="android:name"):
            for u in [strom] + list(_vsichni(strom)):
                if u["tag"] == tag and (jmeno is None or u["atr"].get(atr) == jmeno):
                    return u
            raise KeyError((tag, jmeno))

        def _vsichni(uzel):
            for d in uzel["deti"]:
                yield d
                for x in _vsichni(d):
                    yield x

        def man(o):
            return o["AndroidManifest.xml"]

        def app(o):
            return najdi(man(o), "application")

        def pravidla(o):
            return o[o["_cesty"]["data_extraction_rules"]]

        def nsc(o):
            return o[o["_cesty"]["network_security_config"]]

        def pridej_app(o, uzel):
            app(o)["deti"].append(uzel)

        def pridej_perm(o, jmeno, **atr):
            a = {"android:name": jmeno}
            a.update(atr)
            man(o)["deti"].append(E("uses-permission", a))

        # základ
        apk_pripad("release OK (zkrácené názvy zdrojů)", 0)
        apk_pripad("release OK (původní názvy zdrojů)", 0, zkracene=False)
        apk_pripad("debug OK (debuggable, .debug)", 0, ladici=True)
        # M1
        apk_pripad("M1 allowBackup true", 1, lambda o: app(o)["atr"].update({"android:allowBackup": True}), "M1")
        apk_pripad("M1 chybí allowBackup", 1, lambda o: app(o)["atr"].pop("android:allowBackup"), "M1")
        apk_pripad("M1 chybí dataExtractionRules", 1, lambda o: app(o)["atr"].pop("android:dataExtractionRules"), "M1")
        apk_pripad("M1 chybí networkSecurityConfig", 1, lambda o: app(o)["atr"].pop("android:networkSecurityConfig"), "M1")
        apk_pripad("M1 usesCleartextTraffic true", 1, lambda o: app(o)["atr"].update({"android:usesCleartextTraffic": True}), "M1")
        apk_pripad("M1 sharedUserId", 1, lambda o: man(o)["atr"].update({"android:sharedUserId": "x.y"}), "M1")
        apk_pripad("M1 backupAgent", 1, lambda o: app(o)["atr"].update({"android:backupAgent": "x.A"}), "M1")
        apk_pripad("M1 fullBackupOnly true", 1, lambda o: app(o)["atr"].update({"android:fullBackupOnly": True}), "M1")
        apk_pripad("M1 backupInForeground true", 1, lambda o: app(o)["atr"].update({"android:backupInForeground": True}), "M1")
        apk_pripad("M1 testOnly true", 1, lambda o: app(o)["atr"].update({"android:testOnly": True}), "M1")
        apk_pripad("M1 release debuggable", 1, lambda o: app(o)["atr"].update({"android:debuggable": True}), "M1")
        apk_pripad("M1 chybí property zálohy", 1, lambda o: app(o)["deti"].remove(najdi(app(o), "property")), "M1")
        apk_pripad("M1 property jiný název", 1, lambda o: najdi(app(o), "property")["atr"].update(
            {"android:name": "android.app.backup.USE_RESTRICTED_BACKUP_MODE"}), "M1")
        apk_pripad("M1 property hodnota false", 1, lambda o: najdi(app(o), "property")["atr"].update({"android:value": False}), "M1")
        apk_pripad("M1 dataExtractionRules na jiný zdroj", 1, lambda o: app(o)["atr"].update(
            {"android:dataExtractionRules": Raw("@0x7f0f0001")}), "M7")
        # M2, M3
        apk_pripad("M2 process na komponentě", 1, lambda o: najdi(app(o), "provider", FILEKIT_PROVIDER)["atr"].update(
            {"android:process": ":x"}), "M2")
        # M2: jediná výjimka = ZkusebniActivity (kladný případ je základ výše; tady záporné varianty)
        zk = lambda o: najdi(app(o), "activity", ZKUSEBNI_ACTIVITY)  # noqa: E731
        apk_pripad("M2 zkušební activity: jiný proces", 1, lambda o: zk(o)["atr"].update(
            {"android:process": ":jiny"}), "M2")
        apk_pripad("M2 zkušební activity: proces bez dvojtečky", 1, lambda o: zk(o)["atr"].update(
            {"android:process": "zkouska"}), "M2")
        apk_pripad("M2 zkušební activity: bez procesu", 1, lambda o: zk(o)["atr"].pop("android:process"), "M2")
        apk_pripad("M2 zkušební activity: jiné jméno s procesem", 1, lambda o: zk(o)["atr"].update(
            {"android:name": "cz.ok3nko.pokladna.JinaActivity"}), "M2")
        apk_pripad("M2 zkušební activity: exported true", 1, lambda o: zk(o)["atr"].update(
            {"android:exported": True}), "M2")
        apk_pripad("M2 zkušební activity: bez exported", 1, lambda o: zk(o)["atr"].pop("android:exported"), "M2")
        apk_pripad("M2 zkušební activity: intent-filter", 1, lambda o: zk(o)["deti"].append(
            E("intent-filter", {}, [E("action", {"android:name": "android.intent.action.VIEW"})])), "M2")
        apk_pripad("M2 zkušební activity: taskAffinity", 1, lambda o: zk(o)["atr"].update(
            {"android:taskAffinity": ":zkouska"}), "M2")
        apk_pripad("M2 zkušební activity: launchMode", 1, lambda o: zk(o)["atr"].update(
            {"android:launchMode": Raw("1")}), "M2")
        apk_pripad("M2 zkušební activity: multiprocess", 1, lambda o: zk(o)["atr"].update(
            {"android:multiprocess": True}), "M2")
        apk_pripad("M2 druhý element s procesem (service)", 1, lambda o: pridej_app(o, E("service", {
            "android:name": "x.Sluzba", "android:exported": False, "android:process": ":zkouska"})), "M2")
        apk_pripad("M2 druhá activity se stejným procesem", 1, lambda o: pridej_app(o, E("activity", {
            "android:name": "cz.ok3nko.pokladna.Druha", "android:exported": False,
            "android:process": ":zkouska"})), "M2")
        def zkusebni_mimo_application(o):
            u = zk(o)
            app(o)["deti"].remove(u)
            man(o)["deti"].append(u)

        apk_pripad("M2 zkušební activity mimo application", 1, zkusebni_mimo_application, "M2")
        apk_pripad("M2 multiprocess na provideru", 1, lambda o: najdi(app(o), "provider", FILEKIT_PROVIDER)[
            "atr"].update({"android:multiprocess": True}), "M2")
        apk_pripad("M2 multiprocess false je v pořádku", 0, lambda o: najdi(app(o), "provider", FILEKIT_PROVIDER)[
            "atr"].update({"android:multiprocess": False}))
        apk_pripad("M2 debug OK se zkušební activity", 0, ladici=True)
        apk_pripad("M3 directBootAware true", 1, lambda o: najdi(app(o), "activity")["atr"].update(
            {"android:directBootAware": True}), "M3")
        apk_pripad("M3 defaultToDeviceProtectedStorage", 1, lambda o: app(o)["atr"].update(
            {"android:defaultToDeviceProtectedStorage": True}), "M3")
        # M4
        apk_pripad("M4 exportovaná služba navíc", 1, lambda o: pridej_app(o, E("service", {
            "android:name": "x.Sluzba", "android:exported": True})), "M4")
        apk_pripad("M4 služba bez exported s intent-filter", 1, lambda o: pridej_app(o, E("service", {
            "android:name": "x.Sluzba"}, [E("intent-filter", {}, [E("action", {"android:name": "x"})])])), "M4")
        apk_pripad("M4 exportovaný provider", 1, lambda o: najdi(app(o), "provider", FILEKIT_PROVIDER)["atr"].update(
            {"android:exported": True}), "M4")
        apk_pripad("M4 ProfileInstallReceiver bez oprávnění", 1, lambda o: najdi(app(o), "receiver")["atr"].pop("android:permission"), "M4")
        apk_pripad("M4 ProfileInstallReceiver jiné oprávnění", 1, lambda o: najdi(app(o), "receiver")["atr"].update(
            {"android:permission": "android.permission.READ_LOGS"}), "M4")
        apk_pripad("M4 MainActivity s oprávněním", 1, lambda o: najdi(app(o), "activity")["atr"].update(
            {"android:permission": "android.permission.DUMP"}), "M4")
        apk_pripad("M4 MainActivity enabled=false", 1, lambda o: najdi(app(o), "activity")["atr"].update(
            {"android:enabled": False}), "M4")
        apk_pripad("M4 SystemJobService s BIND_JOB_SERVICE (7d2) OK", 0, lambda o: pridej_app(o, E("service", {
            "android:name": "androidx.work.impl.background.systemjob.SystemJobService",
            "android:permission": "android.permission.BIND_JOB_SERVICE", "android:exported": True})))
        apk_pripad("M4 SystemJobService bez oprávnění", 1, lambda o: pridej_app(o, E("service", {
            "android:name": "androidx.work.impl.background.systemjob.SystemJobService", "android:exported": True})), "M4")
        apk_pripad("M4 exported jako odkaz na zdroj", 1, lambda o: pridej_app(o, E("service", {
            "android:name": "x.Sluzba", "android:exported": Raw("@0x7f050000")})), "M4")

        # M4b: MainActivity jen jako launcher (kladný případ je základ výše)
        def hlavni(o):
            return najdi(app(o), "activity", MAIN_ACTIVITY)

        def filtr(*polozky):
            return E("intent-filter", {}, [E(tag, {"android:name": "android.intent." + jmeno}) for tag, jmeno in polozky])

        def pridej_do_filtru(o, *deti):
            hlavni(o)["deti"][0]["deti"].extend(deti)

        odkaz = (("action", "action.VIEW"), ("category", "category.DEFAULT"), ("category", "category.BROWSABLE"))
        for ladici in (False, True):
            apk_pripad("M4b VIEW + BROWSABLE v dalším filtru (%s)" % ("debug" if ladici else "release"), 1,
                       lambda o: hlavni(o)["deti"].append(filtr(*odkaz)), "M4b", ladici=ladici)
        apk_pripad("M4b VIEW + BROWSABLE ve filtru launcheru", 1, lambda o: pridej_do_filtru(
            o, *filtr(*odkaz)["deti"]), "M4b")
        apk_pripad("M4b SEND v dalším filtru", 1, lambda o: hlavni(o)["deti"].append(
            filtr(("action", "action.SEND"), ("category", "category.DEFAULT"))), "M4b")
        apk_pripad("M4b category navíc", 1, lambda o: pridej_do_filtru(
            o, E("category", {"android:name": "android.intent.category.DEFAULT"})), "M4b")
        apk_pripad("M4b data ve filtru launcheru", 1, lambda o: pridej_do_filtru(
            o, E("data", {"android:scheme": "pokladna"})), "M4b")
        apk_pripad("M4b autoVerify", 1, lambda o: hlavni(o)["deti"][0]["atr"].update(
            {"android:autoVerify": True}), "M4b")
        apk_pripad("M4b druhý stejný filtr", 1, lambda o: hlavni(o)["deti"].append(
            copy.deepcopy(hlavni(o)["deti"][0])), "M4b")
        apk_pripad("M4b bez filtru", 1, lambda o: hlavni(o)["deti"].clear(), "M4b")
        apk_pripad("M4b bez LAUNCHER", 1, lambda o: hlavni(o)["deti"][0]["deti"].pop(), "M4b")
        apk_pripad("M4b chybí MainActivity", 1, lambda o: app(o)["deti"].remove(hlavni(o)), "M4b")
        apk_pripad("M4b druhá MainActivity", 1, lambda o: pridej_app(o, copy.deepcopy(hlavni(o))), "M4b")
        apk_pripad("M4b MainActivity jako activity-alias", 1, lambda o: hlavni(o).update(
            {"tag": "activity-alias"}), "M4b")

        def job_sluzba(o, hodnoty):
            # skutečný tvar WorkManageru: enabled odkazuje na bool, hodnoty (i podle konfigurace) jsou v resources
            o["resources"] += "".join(["    resource 0x7f040010 bool/enable_system_job_service_default\n"] + [
                "      (%s) %s\n" % (cfg, h) for cfg, h in hodnoty])
            pridej_app(o, E("service", {
                "android:name": "androidx.work.impl.background.systemjob.SystemJobService",
                "android:permission": "android.permission.BIND_JOB_SERVICE",
                "android:enabled": Raw("@0x7f040010"), "android:exported": True}))

        apk_pripad("M4 SystemJobService s enabled=@bool (true) OK", 0, lambda o: job_sluzba(o, [("", "true"), ("v34", "true")]))
        apk_pripad("M4 SystemJobService s enabled=@bool (v jedné konfiguraci false)", 1,
                   lambda o: job_sluzba(o, [("", "true"), ("v34", "false")]), "M4")
        apk_pripad("M4 SystemJobService s enabled=@bool bez hodnoty", 1, lambda o: job_sluzba(o, []), "M4")
        # ID aplikace
        apk_pripad("ID release s package .debug", 1, lambda o: man(o)["atr"].update({"package": APP_ID + ".debug"}), "ID")
        apk_pripad("ID debug bez .debug", 1, lambda o: man(o)["atr"].update({"package": APP_ID}), "ID", ladici=True)
        apk_pripad("ID cizí balíček", 1, lambda o: man(o)["atr"].update({"package": "org.fork.pokladna"}), "ID")
        # aapt2 skončí s rc 0, ale výstup nemá žádné řádky E:
        apk_pripad("chyba: nečitelný výstup aapt2 (rc 0 bez E:)", 2, lambda o: o.update({"AndroidManifest.xml": "nic užitečného\n"}))
        # M5
        apk_pripad("M5 SystemForegroundService", 1, lambda o: pridej_app(o, E("service", {
            "android:name": "androidx.work.impl.foreground.SystemForegroundService", "android:exported": False})), "M5")
        apk_pripad("M5 DiagnosticsReceiver", 1, lambda o: pridej_app(o, E("receiver", {
            "android:name": "androidx.work.impl.diagnostics.DiagnosticsReceiver", "android:exported": False})), "M5")
        for inicializator in ("androidx.work.WorkManagerInitializer", "androidx.emoji2.text.EmojiCompatInitializer"):
            for ladici in (False, True):
                apk_pripad("M5 %s (%s)" % (inicializator, "debug" if ladici else "release"), 1, lambda o, i=inicializator: najdi(
                    app(o), "provider", "androidx.startup.InitializationProvider")["deti"].append(
                        E("meta-data", {"android:name": i, "android:value": "androidx.startup"})), "M5", ladici=ladici)
        # M6
        apk_pripad("M6 cleartext true", 1, lambda o: najdi(nsc(o), "base-config")["atr"].update(
            {"cleartextTrafficPermitted": Raw("true")}), "M6")
        apk_pripad("M6 chybí cleartext", 1, lambda o: najdi(nsc(o), "base-config")["atr"].pop("cleartextTrafficPermitted"), "M6")
        apk_pripad("M6 debug-overrides", 1, lambda o: nsc(o)["deti"].append(E("debug-overrides", {}, [E("trust-anchors", {}, [
            E("certificates", {"src": "system"})])])), "M6")
        apk_pripad("M6 uživatelská CA", 1, lambda o: najdi(nsc(o), "trust-anchors")["deti"].append(
            E("certificates", {"src": "user"})), "M6")
        apk_pripad("M6 vlastní CA z raw", 1, lambda o: najdi(nsc(o), "trust-anchors")["deti"].append(
            E("certificates", {"src": Raw("@0x7f100000")})), "M6")
        apk_pripad("M6 domain-config s jinou kotvou", 1, lambda o: nsc(o)["deti"].append(E("domain-config", {}, [
            E("domain", {"includeSubdomains": True}), E("trust-anchors", {}, [E("certificates", {"src": "user"})])])), "M6")
        apk_pripad("M6 domain-config s cleartext true", 1, lambda o: nsc(o)["deti"].append(E("domain-config", {
            "cleartextTrafficPermitted": Raw("true")}, [E("domain", {})])), "M6")
        apk_pripad("M6 bez base-config", 1, lambda o: nsc(o)["deti"].clear(), "M6")
        # M7
        apk_pripad("M7 chybí cross-platform-transfer", 1, lambda o: pravidla(o)["deti"].pop(), "M7")
        apk_pripad("M7 chybí device-transfer", 1, lambda o: pravidla(o)["deti"].pop(1), "M7")
        apk_pripad("M7 sekce navíc", 1, lambda o: pravidla(o)["deti"].append(E("cloud-backup", {})), "M7")
        apk_pripad("M7 jen 8 domén", 1, lambda o: najdi(pravidla(o), "device-transfer")["deti"].pop(0), "M7")
        apk_pripad("M7 duplicitní doména", 1, lambda o: najdi(pravidla(o), "cloud-backup")["deti"].__setitem__(
            0, copy.deepcopy(najdi(pravidla(o), "cloud-backup")["deti"][1])), "M7")
        apk_pripad("M7 path není tečka", 1, lambda o: najdi(pravidla(o), "cloud-backup")["deti"][0]["atr"].update(
            {"path": "sharedpref/"}), "M7")
        apk_pripad("M7 include", 1, lambda o: najdi(pravidla(o), "cloud-backup")["deti"].append(
            E("include", {"domain": "file", "path": "."})), "M7")
        apk_pripad("M7 bez platform-specific-params", 1, lambda o: najdi(pravidla(o), "cross-platform-transfer")["deti"].pop(), "M7")
        apk_pripad("M7 teamId jako číslo (AAPT2 ztratil text)", 1, lambda o: najdi(pravidla(o), "platform-specific-params")[
            "atr"].update({"teamId": Raw("0")}), "M7")
        apk_pripad("M7 jiný bundleId", 1, lambda o: najdi(pravidla(o), "platform-specific-params")["atr"].update(
            {"bundleId": "cz.cizi.app"}), "M7")
        apk_pripad("M7 platform-specific-params v cloud-backup", 1, lambda o: najdi(pravidla(o), "cloud-backup")["deti"].append(
            E("platform-specific-params", {})), "M7")
        apk_pripad("M7 jiná platforma", 1, lambda o: najdi(pravidla(o), "cross-platform-transfer")["atr"].update(
            {"platform": "windows"}), "M7")
        # M8
        apk_pripad("M8 povolená oprávnění z 7d2 OK", 0, lambda o: [pridej_perm(o, "android.permission." + x) for x in (
            "WAKE_LOCK", "RECEIVE_BOOT_COMPLETED", "POST_NOTIFICATIONS")])
        apk_pripad("M8 CAMERA", 1, lambda o: pridej_perm(o, "android.permission.CAMERA"), "M8")
        apk_pripad("M8 FOREGROUND_SERVICE", 1, lambda o: pridej_perm(o, "android.permission.FOREGROUND_SERVICE"), "M8")
        apk_pripad("M8 FOREGROUND_SERVICE_DATA_SYNC", 1, lambda o: pridej_perm(o, "android.permission.FOREGROUND_SERVICE_DATA_SYNC"), "M8")
        apk_pripad("M8 ACCESS_FINE_LOCATION", 1, lambda o: pridej_perm(o, "android.permission.ACCESS_FINE_LOCATION"), "M8")
        apk_pripad("M8 SCHEDULE_EXACT_ALARM", 1, lambda o: pridej_perm(o, "android.permission.SCHEDULE_EXACT_ALARM"), "M8")
        apk_pripad("M8 REQUEST_IGNORE_BATTERY_OPTIMIZATIONS", 1, lambda o: pridej_perm(
            o, "android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS"), "M8")
        apk_pripad("M8 QUERY_ALL_PACKAGES", 1, lambda o: pridej_perm(o, "android.permission.QUERY_ALL_PACKAGES"), "M8")
        apk_pripad("M8 sdk-23 varianta", 1, lambda o: man(o)["deti"].append(E("uses-permission-sdk-23", {
            "android:name": "android.permission.SYSTEM_ALERT_WINDOW"})), "M8")
        # M8b, M8c: tvar atributů podle skutečného výstupu aapt2 nad debug APK
        scan, connect = "android.permission.BLUETOOTH_SCAN", "android.permission.BLUETOOTH_CONNECT"
        bez_polohy = {"android:usesPermissionFlags": Raw("0x00010000")}

        def pridej_tisk(o):
            pridej_perm(o, connect)
            pridej_perm(o, scan, **bez_polohy)
            for f in ("android.hardware.bluetooth", "android.hardware.bluetooth_le"):
                man(o)["deti"].append(E("uses-feature", {"android:name": f, "android:required": Raw("false")}))

        def pridej_sdk23(o, jmeno, **atr):
            man(o)["deti"].append(E("uses-permission-sdk-23", dict({"android:name": jmeno}, **atr)))

        apk_pripad("M8b tisk OK", 0, pridej_tisk)
        apk_pripad("M8b tisk OK (debug)", 0, pridej_tisk, ladici=True)
        apk_pripad("M8b SCAN bez příznaku", 1, lambda o: pridej_perm(o, scan), "M8b")
        apk_pripad("M8b SCAN 0x10001", 1, lambda o: pridej_perm(
            o, scan, **{"android:usesPermissionFlags": Raw("0x10001")}), "M8b")
        apk_pripad("M8b SCAN 0x0", 1, lambda o: pridej_perm(
            o, scan, **{"android:usesPermissionFlags": Raw("0x0")}), "M8b")
        apk_pripad("M8b SCAN sdk-23 bez příznaku", 1, lambda o: pridej_sdk23(o, scan), "M8b")
        apk_pripad("M8b SCAN podruhé bez příznaku", 1, lambda o: (pridej_tisk(o), pridej_sdk23(o, scan)), "M8b")
        apk_pripad("M8b SCAN s maxSdkVersion", 1, lambda o: pridej_perm(
            o, scan, **dict(bez_polohy, **{"android:maxSdkVersion": Raw("33")})), "M8b")
        apk_pripad("M8b CONNECT s maxSdkVersion", 1, lambda o: pridej_perm(
            o, connect, **{"android:maxSdkVersion": Raw("33")}), "M8b")
        apk_pripad("M8b CONNECT sdk-23 s maxSdkVersion", 1, lambda o: pridej_sdk23(
            o, connect, **{"android:maxSdkVersion": Raw("33")}), "M8b")
        apk_pripad("M8 BLUETOOTH (legacy)", 1, lambda o: pridej_perm(o, "android.permission.BLUETOOTH"), "M8")
        apk_pripad("M8 BLUETOOTH_ADMIN", 1, lambda o: pridej_perm(o, "android.permission.BLUETOOTH_ADMIN"), "M8")
        apk_pripad("M8 BLUETOOTH_ADVERTISE", 1, lambda o: pridej_perm(o, "android.permission.BLUETOOTH_ADVERTISE"), "M8")
        apk_pripad("M8 poloha vedle SCAN", 1, lambda o: (
            pridej_tisk(o), pridej_perm(o, "android.permission.ACCESS_FINE_LOCATION")), "M8")
        for f in ("android.hardware.bluetooth", "android.hardware.bluetooth_le"):
            apk_pripad("M8c %s required=true" % f, 1, lambda o, f=f: man(o)["deti"].append(E("uses-feature", {
                "android:name": f, "android:required": Raw("true")})), "M8c")
            apk_pripad("M8c %s bez required" % f, 1, lambda o, f=f: man(o)["deti"].append(E("uses-feature", {
                "android:name": f})), "M8c")
        apk_pripad("M8 cizí balíčková dynamic permission", 1, lambda o: pridej_perm(o, "cz.cizi.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"), "M8")
        apk_pripad("M8 dynamic permission normal", 1, lambda o: najdi(man(o), "permission")["atr"].update(
            {"android:protectionLevel": Raw("0x00000000")}), "M8")
        apk_pripad("M8 deklarace jiného oprávnění", 1, lambda o: man(o)["deti"].append(E("permission", {
            "android:name": "cz.ok3nko.pokladna.X", "android:protectionLevel": Raw("0x2")})), "M8")
        # M9
        apk_pripad("M9 filekit_file_paths s files-path", 1, lambda o: o[o["_cesty"]["filekit_file_paths"]]["deti"].append(
            E("files-path", {"name": "f", "path": "."})), "M9")
        apk_pripad("M9 cache-path jiná cesta", 1, lambda o: o[o["_cesty"]["filekit_file_paths"]]["deti"][0]["atr"].update(
            {"path": "."}), "M9")
        apk_pripad("M9 cache-path uctenky/ povolena", 0, lambda o: o[o["_cesty"]["filekit_file_paths"]]["deti"].append(
            E("cache-path", {"name": "u", "path": "uctenky/"})), "M9")
        apk_pripad("M9 uctenky/ jako files-path", 1, lambda o: o[o["_cesty"]["filekit_file_paths"]]["deti"].append(
            E("files-path", {"name": "u", "path": "uctenky/"})), "M9")
        apk_pripad("M9 cache-path uctenky/x", 1, lambda o: o[o["_cesty"]["filekit_file_paths"]]["deti"].append(
            E("cache-path", {"name": "u", "path": "uctenky/x"})), "M9")
        apk_pripad("M9 cache-path ../", 1, lambda o: o[o["_cesty"]["filekit_file_paths"]]["deti"].append(
            E("cache-path", {"name": "u", "path": "../"})), "M9")
        apk_pripad("M9 duplicitní uctenky/", 1, lambda o: o[o["_cesty"]["filekit_file_paths"]]["deti"].extend([
            E("cache-path", {"name": "u", "path": "uctenky/"}), E("cache-path", {"name": "v", "path": "uctenky/"})]), "M9")
        apk_pripad("M9 třetí položka", 1, lambda o: o[o["_cesty"]["filekit_file_paths"]]["deti"].extend([
            E("cache-path", {"name": "u", "path": "uctenky/"}), E("cache-path", {"name": "x", "path": "jine/"})]), "M9")
        apk_pripad("M9 zanořený root-path v cache-path", 1, lambda o: o[o["_cesty"]["filekit_file_paths"]]["deti"][0][
            "deti"].append(E("root-path", {"name": "r", "path": ""})), "M9")
        apk_pripad("M9 zanořená povolená položka", 1, lambda o: o[o["_cesty"]["filekit_file_paths"]]["deti"][0][
            "deti"].append(E("cache-path", {"name": "u", "path": "uctenky/"})), "M9")
        # export-csv/ (docs/40 kap. 6.5): povoleno jen jako cache-path, jednou, bez potomků a jiné cesty
        apk_pripad("M9 cache-path export-csv/ povolena", 0, lambda o: o[o["_cesty"]["filekit_file_paths"]]["deti"].append(
            E("cache-path", {"name": "c", "path": "export-csv/"})), "M9")
        apk_pripad("M9 export-csv/ jako files-path", 1, lambda o: o[o["_cesty"]["filekit_file_paths"]]["deti"].append(
            E("files-path", {"name": "c", "path": "export-csv/"})), "M9")
        apk_pripad("M9 cache-path export-csv/x", 1, lambda o: o[o["_cesty"]["filekit_file_paths"]]["deti"].append(
            E("cache-path", {"name": "c", "path": "export-csv/x"})), "M9")
        apk_pripad("M9 duplicitní export-csv/", 1, lambda o: o[o["_cesty"]["filekit_file_paths"]]["deti"].extend([
            E("cache-path", {"name": "c", "path": "export-csv/"}), E("cache-path", {"name": "d", "path": "export-csv/"})]), "M9")
        apk_pripad("M9 export-csv/ s ../", 1, lambda o: o[o["_cesty"]["filekit_file_paths"]]["deti"].extend([
            E("cache-path", {"name": "c", "path": "export-csv/"}), E("cache-path", {"name": "d", "path": "../"})]), "M9")
        apk_pripad("M9 zanořená export-csv/", 1, lambda o: o[o["_cesty"]["filekit_file_paths"]]["deti"][0][
            "deti"].append(E("cache-path", {"name": "c", "path": "export-csv/"})), "M9")
        for popis, cesta in (("s uvozovkou", 'u"x/'), ("../", "../"), ("Export/", "Export/"), ("a/b/", "a/b/"),
                             ("bez lomítka", "uctenky"), ("prázdná", "")):
            apk_pripad("M9 path %s" % popis, 1, lambda o, c=cesta: o[o["_cesty"]["filekit_file_paths"]]["deti"][0][
                "atr"].update({"path": c}), "M9")
        # hodnoty atributů z aapt2: Raw se musí shodovat s hodnotou (jinak chyba nástroje, exit 2)
        apk_pripad("hodnota s Raw shodným je OK", 0, lambda o: app(o)["atr"].update(
            {"android:label": RawJiny("Pokladna", "Pokladna")}))
        apk_pripad("hodnota s uvozovkou a shodným Raw je OK", 0, lambda o: app(o)["atr"].update(
            {"android:label": 'Poklad"na'}))
        apk_pripad("hodnota s Raw odlišným = chyba nástroje", 2, lambda o: app(o)["atr"].update(
            {"android:label": RawJiny("Pokladna", "Jina")}))
        apk_pripad("hodnota s nejednoznačným Raw oddělovačem = chyba nástroje", 2, lambda o: app(o)["atr"].update(
            {"android:label": 'a" (Raw: "a'}))
        # textová hodnota bez Raw jen prázdná (jinak by LF podvrhl atribut; bezpecak)
        apk_pripad("prázdná hodnota bez Raw je OK", 0, lambda o: app(o)["atr"].update({"android:label": BezRaw("")}))
        apk_pripad("prázdná hodnota s Raw je OK", 0, lambda o: app(o)["atr"].update({"android:label": ""}))
        apk_pripad("neprázdná hodnota bez Raw = chyba nástroje", 2, lambda o: app(o)["atr"].update(
            {"android:label": BezRaw("Pokladna")}))

        def podvrh_allow_backup(o, hodnota):
            app(o)["atr"].pop("android:allowBackup")
            app(o)["atr"]["android:label"] = hodnota(
                'x"\n' + " " * 8 + "A: " + ANDROID_NS + ":allowBackup(0x01010003)=false\n" + " " * 8 + 'A: foo="y')

        apk_pripad("podvržený allowBackup přes LF v hodnotě bez Raw = chyba nástroje", 2,
                   lambda o: podvrh_allow_backup(o, BezRaw))
        apk_pripad("podvržený allowBackup přes LF v hodnotě s Raw = chyba nástroje", 2,
                   lambda o: podvrh_allow_backup(o, str))
        # přísný parser aapt2 dump resources: podvržený/duplicitní zdroj a hodnota se špatným odsazením (bezpecak)
        def pridej_zdroje(o, *radky):
            o["resources"] += "\n".join(radky) + "\n"

        apk_pripad("zdroje: nový bool zdroj se správným odsazením je OK", 0, lambda o: pridej_zdroje(
            o, "      resource 0x7f040001 bool/x", "        () true"))
        apk_pripad("zdroje: duplicitní id se `() true` = chyba nástroje", 2, lambda o: pridej_zdroje(
            o, "      resource 0x7f0f0002 bool/x", "        () true"))
        apk_pripad("zdroje: duplicitní id s jiným zápisem hex = chyba nástroje", 2, lambda o: pridej_zdroje(
            o, "      resource 0x7F0F0002 bool/x", "        () true"))
        apk_pripad("zdroje: duplicitní jméno = chyba nástroje", 2, lambda o: pridej_zdroje(
            o, "      resource 0x7f040001 xml/network_security_config"))
        apk_pripad("zdroje: bool se špatným odsazením = chyba nástroje", 2, lambda o: pridej_zdroje(
            o, "      resource 0x7f040001 bool/x", "          () true"))
        apk_pripad("zdroje: bool mimo resource = chyba nástroje", 2, lambda o: o.update(
            {"resources": "        () true\n" + o["resources"]}))
        apk_pripad("zdroje: (file) se špatným odsazením = chyba nástroje", 2, lambda o: pridej_zdroje(
            o, "      resource 0x7f040001 xml/x", "      () (file) res/x.xml type=XML"))
        apk_pripad("zdroje: řádek resource mimo tvar = chyba nástroje", 2, lambda o: pridej_zdroje(
            o, "      resource 0x7f040001"))
        apk_pripad("zdroje: bool s jinou hodnotou = chyba nástroje", 2, lambda o: pridej_zdroje(
            o, "      resource 0x7f040001 bool/x", "        () true  "))
        apk_pripad("M9 prázdné paths", 1, lambda o: o[o["_cesty"]["filekit_file_paths"]]["deti"].clear(), "M9")
        apk_pripad("M9 provider chybí", 1, lambda o: app(o)["deti"].remove(najdi(app(o), "provider", FILEKIT_PROVIDER)), "M9")
        apk_pripad("M9 provider ukazuje na jiný zdroj", 1, lambda o: najdi(app(o), "provider", FILEKIT_PROVIDER)["deti"][0][
            "atr"].update({"android:resource": Raw("@0x7f0f0000")}), "M9")
        # přísný parser výpisu xmltree (bezpecak B): podvržený atribut, neznámý řádek, duplicita, hodnota mimo gramatiku
        def text_manifestu(o, uprava):
            o["AndroidManifest.xml"] = uprava(vykresli_dump(man(o)))

        odsaz_atr = " " * 12  # atributy komponenty v application
        pod_exported = ANDROID_NS + ":exported(0x01010010)=false"
        apk_pripad("parser: hodnota s \\n a podvržený řádek (neuzavřený řetězec)", 2, lambda o: pridej_app(o, E("service", {
            "android:name": "x.Sluzba", "android:exported": True,
            "android:label": "x\n" + odsaz_atr + "A: " + pod_exported})))
        apk_pripad("parser: hodnota s \\n, uzavřená uvozovka, podvržený exported (duplicita)", 2, lambda o: pridej_app(
            o, E("service", {"android:name": "x.Sluzba", "android:exported": True,
                             "android:label": 'x"\n' + odsaz_atr + "A: " + pod_exported + "\n" + odsaz_atr + 'A: foo="y'})))
        apk_pripad("parser: hodnota s \\n, podvržený exported u komponenty bez exported", 2, lambda o: pridej_app(
            o, E("service", {"android:name": "x.Sluzba",
                             "android:label": 'x"\n' + odsaz_atr + "A: " + pod_exported + "\n" + odsaz_atr + 'A: foo="y'},
                 [E("intent-filter", {}, [E("action", {"android:name": "x"})])])))
        apk_pripad("parser: U+2028 v hodnotě nepodvrhne atribut (exportovaná služba zůstane exported=true)", 1,
                   lambda o: pridej_app(o, E("service", {
                       "android:name": "x.Sluzba", "android:exported": True,
                       "android:label": "x " + odsaz_atr + "A: " + pod_exported})), "M4")
        apk_pripad("parser: U+0085 v hodnotě nepodvrhne atribut", 1, lambda o: pridej_app(o, E("service", {
            "android:name": "x.Sluzba", "android:exported": True,
            "android:label": "x\u0085" + odsaz_atr + "A: " + pod_exported})), "M4")
        apk_pripad("parser: neznámý tvar řádku", 2, lambda o: text_manifestu(o, lambda t: t + "Z: neco\n"))
        apk_pripad("parser: prázdný řádek uprostřed", 2, lambda o: text_manifestu(o, lambda t: t.replace(
            "  E: manifest", "\n  E: manifest", 1)))
        apk_pripad("parser: text T: (neznámý tvar)", 2, lambda o: text_manifestu(o, lambda t: t + "      T: 'x'\n"))
        apk_pripad("parser: duplicitní atribut", 2, lambda o: text_manifestu(o, lambda t: t.replace(
            '    A: package=', '    A: package="x" (Raw: "x")\n    A: package=', 1)))
        apk_pripad("parser: hodnota atributu mimo gramatiku", 2, lambda o: text_manifestu(o, lambda t: t.replace(
            "=31\n", "=maybe\n", 1)))
        apk_pripad("parser: neuzavřený řetězec", 2, lambda o: text_manifestu(o, lambda t: t.replace(
            '(Raw: "cz.ok3nko.pokladna")', '(Raw: "cz.ok3nko.pokladna', 1)))
        apk_pripad("parser: špatné odsazení atributu", 2, lambda o: text_manifestu(o, lambda t: t + "   A: x=true\n"))
        apk_pripad("parser: atribut mimo element", 2, lambda o: text_manifestu(o, lambda t: "A: x=true\n" + t))
        apk_pripad("parser: dva kořenové elementy", 2, lambda o: text_manifestu(o, lambda t: t + "  E: manifest (line=9)\n"))
        # chyby prostředí (exit 2)
        apk_pripad("chyba: chybí zdroj v APK", 2, lambda o: o.pop(o["_cesty"]["network_security_config"]))
        apk_pripad("chyba: odkaz na neexistující zdroj", 2, lambda o: app(o)["atr"].update(
            {"android:networkSecurityConfig": Raw("@0x7f0fffff")}))
        rc, err = spust(["--release", os.path.join(tmp, "neexistuje.apk")])
        ocekavej("chyba: APK neexistuje", 2, rc, err)
        rc, err = spust(["--release", os.path.join(tmp, "a1.apk")], {"AAPT2": os.path.join(tmp, "neexistuje")})
        ocekavej("chyba: aapt2 neexistuje", 2, rc, err)
        rc, err = spust(["--foo"])
        ocekavej("chyba: neznámý argument", 2, rc, err)
        rc, err = spust(["--release"])
        ocekavej("chyba: přepínač bez hodnoty", 2, rc, err)
        rc, err = spust(["--jen-zdroje", "--release", os.path.join(tmp, "a1.apk")])
        ocekavej("chyba: --jen-zdroje spolu s --release", 2, rc, err)
        rc, err = spust(["--jen-zdroje", "--aab", os.path.join(tmp, "x.aab")])
        ocekavej("chyba: --jen-zdroje spolu s --aab", 2, rc, err)
        rc, err = spust(["--jen-zdroje", "--foo"])
        ocekavej("chyba: neznámý argument s --jen-zdroje", 2, rc, err)
        with open(os.path.join(tmp, "a1.apk"), encoding="utf-8") as f:
            nejde_json = f.read()[:5]
        spatne = os.path.join(tmp, "spatne.apk")
        with open(spatne, "w", encoding="utf-8") as f:
            f.write(nejde_json)
        rc, err = spust(["--release", spatne])
        ocekavej("chyba: nečitelný výstup aapt2", 2, rc, err)
        # metadata
        meta = os.path.join(tmp, "meta")
        os.makedirs(meta)
        os.replace(os.path.join(tmp, "a1.apk"), os.path.join(meta, "androidApp-release-unsigned.apk"))
        for var, elements in (("release", [{"outputFile": "androidApp-release-unsigned.apk"}]),):
            with open(os.path.join(meta, "output-metadata.json"), "w", encoding="utf-8") as f:
                json.dump({"version": 3, "variantName": var, "elements": elements}, f)
        rc, err = spust(["--release-metadata", os.path.join(meta, "output-metadata.json")])
        ocekavej("metadata release OK", 0, rc, err)
        rc, err = spust(["--debug-metadata", os.path.join(meta, "output-metadata.json")])
        ocekavej("metadata: varianta release jako debug", 2, rc, err)
        with open(os.path.join(meta, "output-metadata.json"), "w", encoding="utf-8") as f:
            json.dump({"variantName": "release", "elements": [{"outputFile": "../x.apk"}]}, f)
        rc, err = spust(["--release-metadata", os.path.join(meta, "output-metadata.json")])
        ocekavej("metadata: outputFile s cestou", 2, rc, err)
        rc, err = spust([], cwd=repo)
        ocekavej("bez argumentů: chybí výchozí metadata", 2, rc, err)

        # AAB
        def aab_pripad(popis, rc_ocek, mutace=None, pravidlo=None, env=None, bez_manifestu=False):
            apk = dobry_apk(False, False)
            if mutace:
                mutace(apk)
            univ = {k: v if isinstance(v, str) else vykresli_dump(v) for k, v in apk.items() if k != "_cesty"}
            dump = "" if bez_manifestu else (
                '<manifest><application android:allowBackup="false" android:dataExtractionRules="@xml/d" '
                'android:networkSecurityConfig="@xml/n"><property android:name="%s" android:value="true"/></application></manifest>'
                % VLASTNOST_ZALOHY)
            cislo[0] += 1
            soubor = os.path.join(tmp, "b%d.aab" % cislo[0])
            with open(soubor, "w", encoding="utf-8") as f:
                json.dump({"universal": univ, "bundle-manifest": dump}, f)
            rc, err = spust(["--aab", soubor], env)
            ocekavej(popis, rc_ocek, rc, err, pravidlo)

        if os.path.exists(log):
            os.remove(log)
        aab_pripad("AAB OK", 0)
        with open(log, encoding="utf-8") as f:
            zapis = f.read()
        pocet[0] += 1
        if "pass:" in zapis.replace("file:", "") or "--ks-pass=file:" not in zapis or "debug.keystore" not in zapis:
            sys.stdout.write("samotest SELHAL: AAB: heslo v argumentech nebo chybí ladicí keystore (%s)\n" % zapis.strip()[:300])
            selhalo[0] += 1
        aab_pripad("AAB: universal APK s porušením M7", 1, lambda o: pravidla(o)["deti"].pop(), "M7")
        aab_pripad("AAB: manifest bez property zálohy", 1, bez_manifestu=True, pravidlo="M1")
        aab_pripad("AAB: FOREGROUND_SERVICE v universal", 1, lambda o: pridej_perm(
            o, "android.permission.FOREGROUND_SERVICE"), "M8")
        ks_jiny = os.path.join(tmp, "ks", "release.p12")
        with open(ks_jiny, "wb") as f:
            f.write(b"x")
        aab_pripad("AAB: jiný keystore než debug.keystore", 2, env={"ANDROID_DEBUG_KEYSTORE": ks_jiny})
        aab_pripad("AAB: ladicí keystore neexistuje", 2, env={"ANDROID_DEBUG_KEYSTORE": os.path.join(tmp, "nic", "debug.keystore")})
        aab_pripad("AAB: bundletool neexistuje", 2, env={"BUNDLETOOL": os.path.join(tmp, "neexistuje")})
        rc, err = spust(["--aab", os.path.join(tmp, "neexistuje.aab")])
        ocekavej("AAB: soubor neexistuje", 2, rc, err)

        # M9: tvar cesty přímo na regexu (případy APK výše zachytí už seznam M9_POVOLENE, regex je druhá pojistka)
        for cesta, ocek in (("uctenky/", True), ("export-logu/", True), ("export-csv/", True), ("uctenky/\n", False), ("Uctenky/", False),
                            ("a/b/", False), ("../", False), ('u"x/', False), ("uctenky", False), ("", False),
                            ("/", False)):
            pocet[0] += 1
            if bool(RE_M9_CESTA.match(cesta)) != ocek:
                sys.stdout.write("samotest SELHAL: RE_M9_CESTA %r (čekáno %s)\n" % (cesta, ocek))
                selhalo[0] += 1

        # M10: zdrojový grep v dočasném repu
        def zdroj_pripad(popis, rc_ocek, soubor, obsah, pravidlo=None):
            cesta = os.path.join(repo, soubor)
            os.makedirs(os.path.dirname(cesta), exist_ok=True)
            with open(cesta, "w", encoding="utf-8") as f:
                f.write(obsah)
            subprocess.run(["git", "add", "-A"], cwd=repo, check=True, env=env_git)
            rc, err = spust(["--jen-zdroje"])
            ocekavej(popis, rc_ocek, rc, err, pravidlo)
            subprocess.run(["git", "rm", "-q", "--cached", "-f", soubor], cwd=repo, check=True, env=env_git)
            os.remove(cesta)

        rc, err = spust(["--jen-zdroje"])
        ocekavej("M10 čisté zdroje", 0, rc, err)
        zdroj_pripad("M10 setForeground( v shared/androidMain", 1, "shared/src/androidMain/kotlin/B.kt", "w.setForeground(info)", "M10")
        zdroj_pripad("M10 setForegroundAsync( v core/commonMain", 1, "core/src/commonMain/kotlin/B.kt", "w.setForegroundAsync(i)", "M10")
        zdroj_pripad("M10 getForegroundInfo v eet/jvmMain", 1, "eet/src/jvmMain/kotlin/B.kt", "override suspend fun getForegroundInfo()", "M10")
        zdroj_pripad("M10 getForegroundInfo v androidApp/main", 1, "androidApp/src/main/kotlin/B.kt", "fun getForegroundInfo()", "M10")
        zdroj_pripad("M10 setForeground( v androidApp/debug (Java)", 1, "androidApp/src/debug/java/B.java", "w.setForeground(i);", "M10")
        zdroj_pripad("M10 setForeground( v core/jvmCommon (srcDir do androidMain)", 1, "core/src/jvmCommon/kotlin/B.kt",
                     "w.setForeground(info)", "M10")
        zdroj_pripad("M10 setForeground( v eet/jvmCommon", 1, "eet/src/jvmCommon/kotlin/B.kt", "w.setForeground(info)", "M10")
        zdroj_pripad("M10 v core/jvmCommonTest (testová sada) povoleno", 0, "core/src/jvmCommonTest/kotlin/B.kt",
                     "w.setForeground(info)")
        zdroj_pripad("M10 v androidApp/testDebug povoleno", 0, "androidApp/src/testDebug/kotlin/B.kt", "w.setForeground(info)")
        zdroj_pripad("M10 ve vnořeném src/jvmTest uvnitř produkční sady", 1,
                     "shared/src/androidMain/kotlin/src/jvmTest/B.kt", "w.setForeground(info)", "M10")
        zdroj_pripad("M10 v novém adresáři zdrojů", 1, "shared/src/nova/kotlin/B.kt", "w.setForeground(info)", "M10")
        zdroj_pripad("M10 v testu povoleno", 0, "shared/src/androidHostTest/kotlin/B.kt", "w.setForeground(info)")
        zdroj_pripad("M10 setForegroundX bez závorky povoleno", 0, "shared/src/androidMain/kotlin/B.kt", "val setForegroundColor = 1")
        # chyba: prázdný rozsah (žádné zdroje *Main)
        subprocess.run(["git", "rm", "-rq", "--cached", "shared"], cwd=repo, check=True, env=env_git)
        rc, err = spust(["--jen-zdroje"])
        ocekavej("M10 prázdný rozsah", 2, rc, err)
        # mimo git repozitář
        mimo = os.path.join(tmp, "mimo")
        os.makedirs(mimo)
        rc, err = spust(["--jen-zdroje"], {"GIT_CEILING_DIRECTORIES": tmp}, cwd=mimo)
        ocekavej("M10 mimo git repozitář", 2, rc, err)
    finally:
        shutil.rmtree(tmp, ignore_errors=True)
    if selhalo[0]:
        sys.stdout.write("%s --samotest: selhalo %d z %d\n" % (PRIKAZ, selhalo[0], pocet[0]))
        return 1
    sys.stdout.write("%s --samotest: OK (%d případů)\n" % (PRIKAZ, pocet[0]))
    return 0


if __name__ == "__main__":
    try:
        if sys.argv[1:] == ["--samotest"]:
            sys.exit(samotest(os.path.abspath(__file__)))
        sys.exit(main(sys.argv[1:]))
    except ChybaNastroje as e:
        sys.stderr.write("%s: %s\n" % (PRIKAZ, e))
        sys.exit(2)
