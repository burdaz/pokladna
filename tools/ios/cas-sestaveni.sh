#!/bin/sh
# Fáze sestavení Xcode „Cas sestaveni (Release)“ (docs/54 Q6 A): do Info.plist balíku zapíše PokladnaSestavenoS
# (celé číslo, sekundy od epochy). Aplikace z něj u instalace z TestFlightu počítá konec platnosti buildu
# (sestaveno + 90 dní; sestavení je dřív než nahrání, odhad je tedy konzervativní). Debug klíč nemá.
# Běží po kroku Resources a před podpisem; zpracovaný Info.plist je vstup fáze, takže na něj Xcode počká.
set -eu

[ "${CONFIGURATION:-}" = Release ] || exit 0
plist="${TARGET_BUILD_DIR:?}/${INFOPLIST_PATH:?}"
[ -f "$plist" ] || { echo "error: Info.plist balíku chybí: $plist" >&2; exit 1; }
cas=$(date +%s)
case "$cas" in
  '' | *[!0-9]*) echo "error: date +%s nevrátil číslo" >&2; exit 1 ;;
esac
/usr/libexec/PlistBuddy -c "Delete :PokladnaSestavenoS" "$plist" >/dev/null 2>&1 || true
/usr/libexec/PlistBuddy -c "Add :PokladnaSestavenoS integer $cas" "$plist"
echo "PokladnaSestavenoS=$cas"
