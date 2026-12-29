#!/usr/bin/env bash
# Archiv a export iPhone aplikace pro TestFlight (docs/54 kap. 2.2, 5.5, Q16 A; docs/21 kap. 6). Jen lokálně na Macu
# autora, ne v CI. NIC NENAHRÁVÁ: nahrání do App Store Connect dělá autor v Xcode Organizer (bez klíče API).
#
# Stráže před sestavením:
#   - čistý strom (`git status --porcelain` prázdný, i bez nesledovaných souborů) na pojmenované větvi,
#     HEAD = origin/<větev> po `git fetch` (archiv jen z pushnutého commitu, SHA jde do poznámky buildu a do docs/09);
#   - tools/release/check-bundle-id.sh (bundle ID, entitlements v projektu, Info.plist, PrivacyInfo,
#     Config.local.xcconfig jen s TEAM_ID) a Config.local.xcconfig existuje (bez týmu nejde App Store podpis);
#   - OVERRIDE_KOTLIN_BUILD_IDE_SUPPORTED nenastavené (jinak by krok Xcode přeskočil Gradle a vzal starý framework).
# Pak: `xcodebuild archive` (Release, čistá DerivedData, smaže se i při chybě) do build/ios-archiv/<verze>-<sha>/,
# kontrola archivu (ID, verze, PokladnaSestavenoS, dSYM), `-exportArchive` (App Store Connect, jen export)
# a tools/release/check-bundle-id.sh --ipa nad výsledkem. Teprve po všech kontrolách dostane archiv komentář
# (commit, větev) a přesune se do výchozí složky archivů Xcode, kde ho uvidí Organizer. Team ID se nevypisuje.
# Exit: 0 = v pořádku, 1 = selhaný krok nebo kontrola, 2 = nesplněná stráž nebo špatné argumenty.
#
# Použití: tools/ios/archivuj.sh
set -euo pipefail

root=$(cd "$(dirname "$0")/../.." && pwd)
proj="$root/iosApp/iosApp.xcodeproj"
release_id="cz.ok3nko.pokladna"
PB=/usr/libexec/PlistBuddy

stop() {
  echo "✖ $1" >&2
  exit "${2:-2}"
}

# Chyby podpisu z Xcode obsahují Team ID (např. „No Account for Team …“): na konzoli jen maskované, celé jen v logu
# v build/ (mimo git).
maskuj() { sed -E 's/[A-Z0-9]{10}/<TÝM>/g'; }

[ $# -eq 0 ] || stop "Použití: $0 (bez argumentů)"
[ "$(uname -s)" = Darwin ] || stop "jen na macOS"
[ -z "${OVERRIDE_KOTLIN_BUILD_IDE_SUPPORTED:-}" ] || stop "OVERRIDE_KOTLIN_BUILD_IDE_SUPPORTED je nastavené (přeskočilo by Gradle)"
cd "$root"

# --- čistý pushnutý commit ---
vetev=$(git symbolic-ref --quiet --short HEAD) || stop "HEAD není na větvi (archiv jen z pojmenované pushnuté větve)"
[ -z "$(git status --porcelain --untracked-files=all)" ] || stop "strom není čistý (git status), archiv jen z čistého worktree"
git fetch --quiet origin "$vetev" || stop "git fetch origin $vetev selhal (větev není pushnutá?)"
sha=$(git rev-parse HEAD)
[ "$sha" = "$(git rev-parse "origin/$vetev")" ] || stop "HEAD se liší od origin/$vetev (nejdřív push, nebo pull)"
verze=$(sed -n 's/^MARKETING_VERSION=\([0-9.]*\)$/\1/p' version.properties)
[ -n "$verze" ] || stop "version.properties bez MARKETING_VERSION"

# --- kontroly projektu ---
[ -f iosApp/Configuration/Config.local.xcconfig ] || stop "chybí iosApp/Configuration/Config.local.xcconfig (TEAM_ID, docs/54 Q9 A)"
tools/release/check-bundle-id.sh || stop "check-bundle-id.sh selhal"


kratke=${sha:0:8}
datum=$(date +%Y-%m-%d)
vystup="$root/build/ios-archiv/$verze-$kratke"
# Archiv vzniká ve výstupu a do složky archivů Xcode (Organizer) se přesune až po všech kontrolách: archiv, který
# kontrolou neprošel, se v Organizer k nahrání neobjeví.
archiv="$vystup/Pokladna.xcarchive"
archivy="$HOME/Library/Developer/Xcode/Archives/$datum"
cil="$archivy/Pokladna $verze ($kratke).xcarchive"
[ ! -e "$vystup" ] || stop "výstup už existuje: $vystup (smazat ručně)"
[ ! -e "$cil" ] || stop "archiv už v Organizer je: $cil"
mkdir -p "$vystup"
dd="$vystup/DerivedData"
log="$vystup/xcodebuild.log"
trap 'rm -rf "$dd"' EXIT

echo "Archiv: $verze, větev $vetev, commit $kratke (log: $log)"
if ! xcodebuild -project "$proj" -scheme iosApp -configuration Release -destination 'generic/platform=iOS' \
    -derivedDataPath "$dd" -archivePath "$archiv" -allowProvisioningUpdates archive >"$log" 2>&1; then
  grep -E 'error:|BUILD FAILED|ARCHIVE FAILED' "$log" | tail -20 | maskuj >&2 || true
  stop "xcodebuild archive selhal" 1
fi

# --- kontrola archivu ---
pa() { "$PB" -c "Print :$1" "$2" 2>/dev/null || true; }
[ "$(pa ApplicationProperties:CFBundleIdentifier "$archiv/Info.plist")" = "$release_id" ] ||
  stop "archiv nemá ID $release_id" 1
app="$archiv/Products/Applications/Pokladna.app"
[ -d "$app" ] || stop "v archivu chybí Products/Applications/Pokladna.app" 1
[ "$(pa CFBundleVersion "$app/Info.plist")" = "$verze" ] || stop "CFBundleVersion archivu ≠ $verze" 1
sestaveno=$(pa PokladnaSestavenoS "$app/Info.plist")
[[ $sestaveno =~ ^[0-9]{10}$ ]] || stop "archiv bez PokladnaSestavenoS (fáze sestavení Release)" 1
[ -d "$archiv/dSYMs/Pokladna.app.dSYM" ] || stop "archiv bez dSYMs/Pokladna.app.dSYM" 1

# --- export (jen soubor .ipa, nic se nenahrává) ---
cat >"$vystup/ExportOptions.plist" <<'EOF'
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
  <key>method</key>
  <string>app-store-connect</string>
  <key>destination</key>
  <string>export</string>
  <key>signingStyle</key>
  <string>automatic</string>
  <key>manageAppVersionAndBuildNumber</key>
  <false/>
  <key>uploadSymbols</key>
  <true/>
</dict>
</plist>
EOF
if ! xcodebuild -exportArchive -archivePath "$archiv" -exportPath "$vystup/export" \
    -exportOptionsPlist "$vystup/ExportOptions.plist" -allowProvisioningUpdates >>"$log" 2>&1; then
  grep -E 'error:|EXPORT FAILED' "$log" | tail -20 | maskuj >&2 || true
  stop "xcodebuild -exportArchive selhal" 1
fi
ipa="$vystup/export/Pokladna.ipa"
[ -f "$ipa" ] || stop "export bez Pokladna.ipa" 1
tools/release/check-bundle-id.sh --ipa "$ipa" || stop "kontrola .ipa selhala – nenahrávat" 1

# --- až po kontrolách: popisek v Organizer a přesun do složky archivů Xcode ---
# Organizer ukazuje název schématu („iosApp“); komentář archivu rozliší buildy stejné verze.
"$PB" -c "Delete :Comment" "$archiv/Info.plist" >/dev/null 2>&1 || true
"$PB" -c "Add :Comment string Pokladna $verze, commit $kratke, větev $vetev" "$archiv/Info.plist"
shasum -a 256 "$ipa" | sed "s#  .*#  Pokladna.ipa#" >"$vystup/Pokladna.ipa.sha256"
{
  echo "verze=$verze"
  echo "vetev=$vetev"
  echo "commit=$sha"
  echo "sestaveno_s=$sestaveno"
  echo "archiv=$cil"
} >"$vystup/build.txt"
mkdir -p "$archivy"
mv "$archiv" "$cil"

if [ "$vetev" = main ]; then
  metoda="App Store Connect"
else
  metoda="TestFlight Internal Only (build z větve, docs/54 Q16 A)"
fi
cat <<EOF

Kontroly archivu i .ipa: OK
  archiv:  $cil
  .ipa:    $ipa (kontrolní export; Organizer při nahrání exportuje a podepíše znovu se stejným nastavením)
  údaje:   $vystup/build.txt
Nahrání (autor): Xcode › Window › Organizer › Archives › „iosApp“ s komentářem „Pokladna $verze, commit ${kratke}“ ›
  Distribute App › $metoda › Upload; „Manage Version and Build Number“ vypnout.
  Poznámka buildu v App Store Connect: commit $kratke, větev $vetev.
EOF
