#!/usr/bin/env bash
# Kontrola dexu: žádné vývojové náhrady mimo debug (docs/32 kap. 8a.2, pravidlo P8 doplněné kontrolou artefaktu).
# V balíčku cz.ok3nko.pokladna.vyvoj smí v NE-debug APK být jen třída VyvojovaPlatformaKt (release sada vrací
# emptyList()); jakákoli jiná třída (VyvojovyTrezor, VyvojoveHodiny, VyvojovyPlanovac …) = porušení.
# Platí pro každou ne-debug variantu (release i každý budoucí build type) – spouštět na každém takovém APK.
# Předpoklad: názvy tříd v dexu jsou čitelné (release dnes bez minifikace, isMinifyEnabled = false); po zapnutí R8
# je nutné kontrolu převést na mapping.txt (jinak by prošla vždy) – proto skript vyžaduje, aby byla v dexu vidět
# třída VyvojovaPlatformaKt, jinak končí chybou (exit 2).
# Nástroj: apkanalyzer z $APKANALYZER, jinak $ANDROID_HOME (nebo $ANDROID_SDK_ROOT)/cmdline-tools/*/bin/apkanalyzer,
# jinak v PATH. Exit: 0 = v pořádku, 1 = porušení, 2 = chyba (chybí nástroj nebo APK, nečitelný dex).
#
# Použití:
#   tools/release/check-apk-vyvoj.sh <apk>…
#   tools/release/check-apk-vyvoj.sh --samotest     # logika nad falešným apkanalyzerem
set -euo pipefail

BALICEK="cz.ok3nko.pokladna.vyvoj"
POVOLENA="$BALICEK.VyvojovaPlatformaKt"

chyba() { echo "check-apk-vyvoj: $*" >&2; exit 2; }

najdi_nastroj() {
  if [ -n "${APKANALYZER:-}" ]; then
    printf '%s' "$APKANALYZER"
    return
  fi
  local sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}} nalez=""
  if [ -n "$sdk" ] && [ -d "$sdk/cmdline-tools" ]; then
    nalez=$(find "$sdk/cmdline-tools" -mindepth 3 -maxdepth 3 -name apkanalyzer -type f 2>/dev/null | sort -V | tail -1)
  fi
  if [ -n "$nalez" ]; then
    printf '%s' "$nalez"
  elif command -v apkanalyzer >/dev/null 2>&1; then
    command -v apkanalyzer
  fi
}

# zkontroluj <apk>; 0 = OK, 1 = porušení
zkontroluj() {
  local apk=$1 vystup zbytek
  [ -f "$apk" ] || chyba "APK neexistuje: $apk"
  vystup=$("$nastroj" dex packages --defined-only "$apk" 2>"$prac/err") ||
    chyba "apkanalyzer selhal: $apk; stderr: $(head -c 2000 "$prac/err" | tr '\n' ' ')"
  printf '%s\n' "$vystup" > "$prac/vystup.txt"
  grep -q -F "$POVOLENA" "$prac/vystup.txt" ||
    chyba "v dexu není vidět $POVOLENA (minifikace? nečitelný výstup?): $apk; řádky s „vyvoj“: $(grep -i vyvoj "$prac/vystup.txt" | head -n 10 | tr '\n' '|')"
  # každý token balíčku vyvoj musí být PŘESNĚ povolená třída (bez $ a přípon: Kt$1, Kt$x$1, KtX ap. = porušení);
  # holý řádek balíčku (bez tečky a názvu) token nevytvoří
  zbytek=$(grep -o -E "cz\\.ok3nko\\.pokladna\\.vyvoj\\.[^[:space:]]+" "$prac/vystup.txt" | grep -v -x -F "$POVOLENA" || true)
  if [ -n "$zbytek" ]; then
    echo "✖ $apk obsahuje vývojové náhrady mimo debug:" >&2
    printf '%s\n' "$zbytek" | head -n 20 >&2 || true
    return 1
  fi
  echo "APK $apk: v balíčku vyvoj jen VyvojovaPlatformaKt – OK"
}

prac=$(mktemp -d)
trap 'rm -rf "$prac"' EXIT

if [ "${1:-}" = "--samotest" ]; then
  selhalo=0
  falesny="$prac/apkanalyzer"
  printf '#!/usr/bin/env bash\ncat "$FALESNY_VYSTUP"\n' > "$falesny"
  chmod +x "$falesny"
  touch "$prac/a.apk"
  export APKANALYZER="$falesny" FALESNY_VYSTUP="$prac/vystup"
  nastroj=$falesny
  dobry="P d 1 1 1 1 $BALICEK
C d 1 1 1 1 $POVOLENA
M d 1 1 1 1 $POVOLENA java.util.List vyvojoveModuly()"
  spust() {
    local ocek=$1 popis=$2 rc
    set +e
    ( zkontroluj "$prac/a.apk" ) >/dev/null 2>&1
    rc=$?
    set -e
    if [ "$rc" -ne "$ocek" ]; then echo "samotest SELHAL: $popis (čekáno $ocek, bylo $rc)"; selhalo=$((selhalo + 1)); fi
  }
  printf '%s\n' "$dobry" > "$FALESNY_VYSTUP"
  spust 0 "release sada"
  printf '%s\nC d 1 1 1 1 %s.VyvojovyTrezor\n' "$dobry" "$BALICEK" > "$FALESNY_VYSTUP"
  spust 1 "VyvojovyTrezor v dexu"
  printf '%s\nC d 1 1 1 1 %s.VyvojoveHodiny\n' "$dobry" "$BALICEK" > "$FALESNY_VYSTUP"
  spust 1 "VyvojoveHodiny v dexu"
  for pripona in '$1' '$vyvojoveModuly$1' 'X'; do
    printf '%s\nC d 1 1 1 1 %s%s\n' "$dobry" "$POVOLENA" "$pripona" > "$FALESNY_VYSTUP"
    spust 1 "povolená třída s příponou $pripona"
  done
  printf 'P d 1 1 1 1 cz.ok3nko.pokladna\n' > "$FALESNY_VYSTUP"
  spust 2 "chybí VyvojovaPlatformaKt (nečitelný dex)"
  [ "$selhalo" -eq 0 ] || exit 1
  echo "samotest OK"
  exit 0
fi

[ "$#" -gt 0 ] || chyba "použití: $0 <apk>… | --samotest"
nastroj=$(najdi_nastroj)
[ -n "$nastroj" ] || chyba "apkanalyzer nenalezen (APKANALYZER, ANDROID_HOME/cmdline-tools, PATH)"
rc_celkem=0
for apk in "$@"; do
  zkontroluj "$apk" || rc_celkem=1
done
exit "$rc_celkem"
