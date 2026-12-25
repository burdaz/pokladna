#!/usr/bin/env bash
# Kontrola práce s klíči certifikátu (docs/31 kap. 8.6, PR 4b). Blokující krok CI. Pojistka proti omylu (i agenta),
# ne bezpečnostní hranice; přesnost dávají testy úložiště (zpětné čtení atributů Keychainu, kontrakt úložiště).
#   K1  zakázané volby AndroidKeyStore (setUnlockedDeviceRequired, setUserAuthenticationRequired,
#       setUserAuthenticationParameters, setIsStrongBoxBacked, setUserConfirmationRequired,
#       setUserPresenceRequired, setInvalidatedByBiometricEnrollment) a jiné účely klíče než podpis
#       (`PURPOSE_ENCRYPT|DECRYPT|WRAP_KEY|AGREE_KEY`) v produkčních .kt
#   K2  iOS (`*/src/iosMain/**`): jediná povolená hodnota `kSecAttrAccessible…` je
#       `kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`; klíč `kSecAttrAccessible` jen spolu s ní na řádku
#       nebo (čtení) ve funkci `spravneAtributy`; `kSecAttrAccessGroup` nikde; `kSecAttrSynchronizable` jen
#       s `kCFBooleanFalse` na řádku nebo ve funkci `spravneAtributy`, žádné `kSecAttrSynchronizable…` (Any);
#       každý soubor se `SecItemAdd`/`SecItemUpdate` volá `zakladniAtributy(` (heuristika); žádný import
#       s aliasem (`as`); `kSecReturnData` jen ve funkci `ulozenyCertifikat` v `EI/crypto/KlicoveUloziste.ios.kt`
#       (veřejný DER z metadat) a ve funkci `cti` v `EI/crypto/PolozkyKeychainu.ios.kt` (data trezoru, docs/52
#       Q19 A, schválil autor); v `PolozkyKeychainu.ios.kt` jen třída `kSecClassGenericPassword` (jiné
#       `kSecClass[A-Z]…` jako `kSecClassKey`, `kSecClassIdentity`, `kSecClassCertificate` = porušení, i v importu)
#       a žádné `kSecValueRef` ani `SecKeyCopyExternalRepresentation` (EI = `eet/src/iosMain/kotlin/cz/ok3nko/eet`)
#   K3  `SecKeyCopyExternalRepresentation` jen ve funkcích `verejnyKlic` a `zapisKlicPresData` (všechny
#       produkční .kt), import bez aliasu; v `zapisKlicPresData` žádné `toByteArray`
#   K4  výpisy chyb (`.message`, `"$e"`, `${e}`, `$it`, `$err`, `$chyba`, `${….cause…}`, `e.toString()`,
#       `localizedDescription`, `localizedMessage`, `stackTraceToString`, `printStackTrace`) a `.cn`/`.eic`/`$eic`
#       v řádku logovacího volání v `eet/src/{*Main,jvmCommon}/**/{crypto,certifikat}/**`,
#       `SpravaCertifikatu*.kt`, `SpravaKlicuPlatforma.kt`, `DiagnostikaScreen.kt`,
#       `DiagnostikaCertifikatuViewModel.kt`
#   K5  `P12Loader` mimo testy jen v P12Loader.kt (definice)
#   K6  literály aliasu `eet-pg-`/`eet-prod-` mimo testy jen v AliasKlice.kt (.sq se nekontroluje)
#   K7  mimo `src/*Test`: `TestovaciApiEet` (i `@OptIn`, `@file:OptIn`, `optIn`/`-opt-in` v `*.kts`)
#       a `.testovaci(` jen v NactenyP12.kt (definice); `INVISIBLE_REFERENCE`/`INVISIBLE_MEMBER` nikde
#   K8  úložiště klíčů (`KlicoveUloziste(`, `::KlicoveUloziste`) vzniká mimo testy jen v ModulyProstredi.kt (graf
#       ostrého provozu a vývoje), DiagnostikaScreen.kt a v trezorech AndroidZarizeniTrezor.kt a ZarizeniTrezorIos.kt
#       (existence klíče); žádný import s aliasem ani typealias. Ve Swiftu má třída jméno `EetKlicoveUloziste`.
#       Zkušební graf uvnitř ModulyProstredi.kt (docs/45 kap. 3.2) hlídají testy grafu, ne K8.
#       Souvisí s P3 v kontrola-prostredi.sh (shared, androidApp, Swift; vlastní seznam): povolený soubor měnit v obou.
# Rozsah: sledované `*.kt` mimo testové sady přímo v modulu (`<modul>/src/*Test`, `<modul>/src/test`; vnořené
# cesty jako `…/src/commonMain/kotlin/src/jvmTest` se kontrolují) (u K6 i `*.kts` a Swift, u K8 i Swift, u K7 i `*.kts`
# a `gradle.properties`). Řádky jen s komentářem (`//`, `/*`, `*`) se u K1–K6 a K8 vynechávají, K7 je hlídá
# i v komentářích; importy se vynechávají jen u klíčů atributů v K2 a u K3 (nepovolené hodnoty K2 i v importu).
# Povolené soubory přesnou cestou.
# Exit: 0 = v pořádku, 1 = porušení, 2 = chyba (git, prázdný rozsah).
#
# Použití:
#   tools/ci/kontrola-klice.sh             # kontrola sledovaných souborů
#   tools/ci/kontrola-klice.sh --samotest  # ověří pravidla na dočasném git repu
set -euo pipefail
if ! top=$(git rev-parse --show-toplevel 2>/dev/null) || [ -z "$top" ]; then
  echo "kontrola-klice: není git repozitář (git rev-parse selhal)" >&2
  exit 2
fi
cd "$top" || exit 2

EC=eet/src/commonMain/kotlin/cz/ok3nko/eet
ALIAS=$EC/certifikat/AliasKlice.kt
NACTENY=$EC/crypto/NactenyP12.kt
LOADER=$EC/crypto/P12Loader.kt
SH=shared/src/commonMain/kotlin/cz/ok3nko/pokladna
DIAG=$SH/DiagnostikaScreen.kt
MODULY=$SH/di/ModulyProstredi.kt
TREZOR_A=core/src/androidMain/kotlin/cz/ok3nko/pokladna/core/platform/AndroidZarizeniTrezor.kt
TREZOR_I=core/src/iosMain/kotlin/cz/ok3nko/pokladna/core/platform/ZarizeniTrezorIos.kt
DIAG_VM=$SH/certifikat/DiagnostikaCertifikatuViewModel.kt

NETEST=( ':(glob)**/*.kt' ':(exclude,glob)*/src/*Test/**' ':(exclude,glob)*/src/test/**' )
IOS=( ':(glob)**/src/iosMain/**/*.kt' )
K4_ROZSAH=( ':(glob)eet/src/*Main/**/crypto/**/*.kt' ':(glob)eet/src/*Main/**/certifikat/**/*.kt'
  ':(glob)eet/src/jvmCommon/**/crypto/**/*.kt' ':(glob)core/src/*Main/**/SpravaCertifikatu*.kt'
  ':(glob)shared/src/*Main/**/SpravaKlicuPlatforma.kt' ':(glob)shared/src/*Main/**/DiagnostikaScreen.kt'
  ':(glob)shared/src/*Main/**/DiagnostikaCertifikatuViewModel.kt' )
BUILD=( ':(glob)**/*.kts' ':(glob)**/gradle.properties' )
SWIFT=( ':(glob)iosApp/**/*.swift' )

S='[[:space:]]*'
N='([^A-Za-z0-9_]|$)'
K1_VZOR="(setUnlockedDeviceRequired|setUserAuthenticationRequired|setUserAuthenticationParameters|setIsStrongBoxBacked|setUserConfirmationRequired|setUserPresenceRequired|setInvalidatedByBiometricEnrollment)$S\\(|PURPOSE_(ENCRYPT|DECRYPT|WRAP_KEY|AGREE_KEY)$N"
K4_VZOR="\\.message$N|localizedDescription|localizedMessage|stackTraceToString|printStackTrace|\\\$e$N|\\\$\\{e\\}|\\\$it([^A-Za-z0-9_.]|\$)|\\\$\\{it\\}|(^|[^A-Za-z0-9_.])(e|t|it|ex)\\.toString$S\\(|\\\$\\{[^}]*\\.cause|\\\$(err|chyba)$N|\\\$\\{(err|chyba)\\}"
K4_LOG="(log|logger|Logger)[?]?\\.(v|d|i|w|e|a)$S[({].*(\\.(cn|eic)|\\\$\\{?(cn|eic))$N"
K5_VZOR='P12Loader'
K6_VZOR='eet-(pg|prod)-'
K7_OPTIN='TestovaciApiEet'
K7_TESTOVACI="\\.${S}testovaci$S\\(|::${S}testovaci$N"
K7_INVISIBLE='INVISIBLE_(REFERENCE|MEMBER)'
K8_VZNIK="(^|[^A-Za-z0-9_])(Eet)?KlicoveUloziste(\\.init)?$S\\(|::${S}KlicoveUloziste$N"
K8_ALIAS="KlicoveUloziste[[:space:]]+as[[:space:]]|typealias[[:space:]].*=(.*[^A-Za-z0-9_])?KlicoveUloziste$N"

# K2 a K3: sledování funkce podle `fun název(` a počtu složených závorek (heuristika; výraz na jednom řádku
# končí s řádkem). Výstup „soubor:řádek: pravidlo – popis“; exit 1 = porušení.
read -r -d '' AWK_K23 <<'AWK' || true
BEGIN { KLICE = "eet/src/iosMain/kotlin/cz/ok3nko/eet/crypto/KlicoveUloziste.ios.kt"
        POLOZKY = "eet/src/iosMain/kotlin/cz/ok3nko/eet/crypto/PolozkyKeychainu.ios.kt" }
function hlas(r, text) { printf "%s:%d: %s\n", soubor, r, text; n++ }
function konec() { if (ios && zapis && !zaklad) hlas(0, "K2 SecItemAdd/SecItemUpdate bez zakladniAtributy(") }
FNR == 1 { if (NR > 1) konec(); soubor = FILENAME; ios = (FILENAME ~ /(^|\/)src\/iosMain\//)
           zapis = 0; zaklad = 0; f = ""; hl = 0; zac = 0 }
{
  r = $0
  if (r ~ /^[[:space:]]*(\/\/|\/\*|\*)/) next
  imp = (r ~ /^[[:space:]]*import[[:space:]]/)
  if (f == "" && match(r, /fun[[:space:]]+[A-Za-z0-9_]+[[:space:]]*\(/)) {
    f = substr(r, RSTART, RLENGTH); sub(/^fun[[:space:]]+/, "", f); sub(/[[:space:]]*\($/, "", f); hl = 0; zac = 0
  }
  if (ios) {
    if (r ~ /kSecAttrAccessGroup/) hlas(FNR, "K2 kSecAttrAccessGroup")
    t = r
    while (match(t, /kSecAttrAccessible[A-Za-z0-9_]+/)) {
      tok = substr(t, RSTART, RLENGTH)
      if (tok != "kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly") hlas(FNR, "K2 nepovolená dostupnost " tok)
      t = substr(t, RSTART + RLENGTH)
    }
    if (r ~ /kSecAttrSynchronizable[A-Za-z0-9_]/) hlas(FNR, "K2 kSecAttrSynchronizable s příponou")
    if (imp && r ~ /[[:space:]]as[[:space:]]/) hlas(FNR, "K2 import s aliasem (as) v iosMain")
    if (!imp && r ~ /kSecReturnData/ &&
        !((f == "ulozenyCertifikat" && soubor == KLICE) || (f == "cti" && soubor == POLOZKY)))
      hlas(FNR, "K2 kSecReturnData mimo ulozenyCertifikat (KlicoveUloziste.ios.kt) a cti (PolozkyKeychainu.ios.kt)")
    if (soubor == POLOZKY) {
      t = r
      while (match(t, /kSecClass[A-Z][A-Za-z0-9_]*/)) {
        tok = substr(t, RSTART, RLENGTH)
        if (tok != "kSecClassGenericPassword") hlas(FNR, "K2 jiná třída než kSecClassGenericPassword v trezoru: " tok)
        t = substr(t, RSTART + RLENGTH)
      }
      if (r ~ /kSecValueRef/) hlas(FNR, "K2 kSecValueRef v trezoru (PolozkyKeychainu.ios.kt)")
      if (r ~ /SecKeyCopyExternalRepresentation/) hlas(FNR, "K2 SecKeyCopyExternalRepresentation v trezoru")
    }
    if (!imp && r ~ /kSecAttrAccessible([^A-Za-z0-9_]|$)/ && r !~ /kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly/ &&
        f != "spravneAtributy") hlas(FNR, "K2 kSecAttrAccessible bez AfterFirstUnlockThisDeviceOnly")
    if (!imp && r ~ /kSecAttrSynchronizable([^A-Za-z0-9_]|$)/ && r !~ /kCFBooleanFalse/ && f != "spravneAtributy")
      hlas(FNR, "K2 kSecAttrSynchronizable bez kCFBooleanFalse")
    if (!imp && r ~ /(^|[^A-Za-z0-9_])SecItem(Add|Update)([^A-Za-z0-9_]|$)/) zapis = 1
    if (r ~ /zakladniAtributy[[:space:]]*\(/) zaklad = 1
  }
  if (imp && r ~ /SecKeyCopyExternalRepresentation/ && r ~ /[[:space:]]as[[:space:]]/)
    hlas(FNR, "K3 import SecKeyCopyExternalRepresentation s aliasem (as)")
  if (!imp && r ~ /SecKeyCopyExternalRepresentation/ && f != "verejnyKlic" && f != "zapisKlicPresData")
    hlas(FNR, "K3 SecKeyCopyExternalRepresentation mimo verejnyKlic/zapisKlicPresData")
  if (f == "zapisKlicPresData" && r ~ /toByteArray/) hlas(FNR, "K3 toByteArray v zapisKlicPresData")
  o = gsub(/\{/, "{", r); z = gsub(/\}/, "}", r)
  hl += o - z
  if (o > 0) zac = 1
  if (f != "" && (zac == 0 || hl <= 0)) { f = ""; hl = 0; zac = 0 }
}
END { if (NR > 0) konec(); exit (n > 0) }
AWK

poruseni=0

# rozsah <název> <pathspec…> – rozsah nesmí být prázdný (přejmenovaný modul by pravidlo tiše vypnul)
rozsah() {
  local nazev=$1 pocet
  shift
  pocet=$(git ls-files -- "$@" | wc -l | tr -d ' ') || { echo "kontrola-klice: git ls-files selhal ($nazev)" >&2; exit 2; }
  [ "$pocet" -gt 0 ] || { echo "kontrola-klice: $nazev – žádné soubory v rozsahu" >&2; exit 2; }
}

# hledej <název> <popis> <komentáře: kod|vse> <vzor> <pathspec…> – shoda = porušení; „kod“ vynechá řádky jen
# s komentářem a importy
hledej() {
  local nazev=$1 popis=$2 rezim=$3 vzor=$4 vystup rc
  shift 4
  set +e
  vystup=$(git grep -a -n -E -e "$vzor" -- "$@") # -a: i soubory s `-diff` v .gitattributes jako text
  rc=$?
  set -e
  [ "$rc" -le 1 ] || { echo "kontrola-klice: git grep selhal ($nazev, $rc)" >&2; exit 2; }
  if [ "$rezim" = kod ] && [ -n "$vystup" ]; then
    vystup=$(printf '%s\n' "$vystup" | grep -v -E '^[^:]+:[0-9]+:[[:space:]]*(//|/\*|\*)' || true)
  fi
  if [ -n "$vystup" ]; then
    printf '%s\n' "$vystup" >&2
    echo "kontrola-klice: PORUŠENÍ $nazev – $popis" >&2
    poruseni=$((poruseni + 1))
  fi
}

if [ "${1:-}" != "--samotest" ]; then
  rozsah "produkční .kt" "${NETEST[@]}"
  rozsah "iosMain" "${IOS[@]}"
  rozsah "K4" "${K4_ROZSAH[@]}"

  hledej K1 "zakázaná volba AndroidKeyStore" kod "$K1_VZOR" "${NETEST[@]}"
  # K2, K3
  set +e
  vystup=$(git ls-files -z -- "${NETEST[@]}" | xargs -0 awk "$AWK_K23")
  rc=$?
  set -e
  # xargs vrací 123, když některé volání awk skončí nenulově: porušení = nenulový kód s výpisem nálezů
  if [ "$rc" -ne 0 ] && printf '%s\n' "$vystup" | grep -q -E ': K[23] '; then
    printf '%s\n' "$vystup" >&2
    echo "kontrola-klice: PORUŠENÍ K2/K3 – atributy Keychainu nebo export klíče" >&2
    poruseni=$((poruseni + 1))
  elif [ "$rc" -ne 0 ]; then
    echo "kontrola-klice: awk selhal (K2/K3, $rc)" >&2
    exit 2
  fi
  hledej K4 "výpis chyby (message, toString, localizedDescription …)" kod "$K4_VZOR" "${K4_ROZSAH[@]}"
  hledej K4 "CN nebo EIČ v logovacím volání" kod "$K4_LOG" "${K4_ROZSAH[@]}"
  hledej K5 "P12Loader mimo testy" kod "$K5_VZOR" "${NETEST[@]}" ":(exclude,literal)$LOADER"
  hledej K6 "literál aliasu mimo AliasKlice.kt" kod "$K6_VZOR" "${NETEST[@]}" "${BUILD[@]}" "${SWIFT[@]}" \
    ":(exclude,literal)$ALIAS"
  hledej K7 "testovací API eet mimo testy" vse "$K7_OPTIN" "${NETEST[@]}" "${BUILD[@]}" ":(exclude,literal)$NACTENY"
  hledej K7 "NactenyP12.testovaci mimo testy" kod "$K7_TESTOVACI" "${NETEST[@]}" ":(exclude,literal)$NACTENY"
  hledej K7 "potlačení viditelnosti (INVISIBLE_*)" vse "$K7_INVISIBLE" "${NETEST[@]}" "${BUILD[@]}"

  hledej K8 "vytvoření KlicoveUloziste mimo povolené soubory" kod "$K8_VZNIK" "${NETEST[@]}" "${SWIFT[@]}" \
    ":(exclude,literal)$MODULY" ":(exclude,literal)$DIAG" ":(exclude,literal)$TREZOR_A" ":(exclude,literal)$TREZOR_I"
  hledej K8 "KlicoveUloziste pod jiným jménem (alias)" kod "$K8_ALIAS" "${NETEST[@]}"

  if [ "$poruseni" -gt 0 ]; then exit 1; fi
  echo "kontrola-klice: OK"
  exit 0
fi

# --- samotest: dočasné git repo s minimální strukturou, každý případ zvlášť ---
unset GIT_DIR GIT_WORK_TREE GIT_INDEX_FILE GIT_COMMON_DIR GIT_OBJECT_DIRECTORY # nikdy nesahat na index skutečného repa
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
repo="$tmp/repo"
mkdir -p "$repo/tools/ci"
cp tools/ci/kontrola-klice.sh "$repo/tools/ci/"
git -C "$repo" init -q
selhalo=0

EI=eet/src/iosMain/kotlin/cz/ok3nko/eet/crypto
EA=eet/src/androidMain/kotlin/cz/ok3nko/eet/crypto
CK=core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/konfigurace
SP=$SH/certifikat/SpravaKlicuPlatforma.kt

zapis() {
  mkdir -p "$(dirname "$repo/$1")"
  printf '%s\n' "$2" > "$repo/$1"
}

zaklad() {
  zapis "$ALIAS" 'object AliasKlice {
    private fun prefix(p: EetEnvironment) = if (p == EetEnvironment.PLAYGROUND) "eet-pg-" else "eet-prod-"
}'
  zapis "$NACTENY" '/** API jen pro testy (TestovaciApiEet). */
annotation class TestovaciApiEet
class NactenyP12 {
    companion object {
        @TestovaciApiEet
        fun testovaci(der: ByteArray): NactenyP12 = NactenyP12()
    }
}'
  zapis "$LOADER" 'object P12Loader { fun load(p: ByteArray) = P12Import.nacti(p) }'
  zapis "$EC/crypto/KlicoveUloziste.kt" 'class KlicoveUloziste {
    fun uloz(): UlozeniKlice = try { x() } catch (e: Exception) { UlozeniKlice.Chyba(PuvodChyby.z(e)) }
    private fun log() = log?.w { "Zápis klíče selhal: ${e::class.simpleName}" }
}'
  zapis "$EI/Keychain.ios.kt" 'import platform.Security.SecItemAdd
import platform.Security.SecItemUpdate
import platform.Security.SecKeyCopyExternalRepresentation
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
import platform.Security.kSecAttrSynchronizable
// SecKeyCopyExternalRepresentation jen ve verejnyKlic a zapisKlicPresData; kSecAttrAccessGroup se nepoužije
internal object SystemovyKeychain {
    fun pridej(a: CFDictionaryRef): Int = SecItemAdd(a, null)
    fun uprav(d: CFDictionaryRef, z: CFDictionaryRef): Int = SecItemUpdate(d, z)
}
internal fun zakladniAtributy(d: CFMutableDictionaryRef) {
    d.nastav(kSecAttrAccessible, kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly)
    d.nastav(kSecAttrSynchronizable, kCFBooleanFalse)
}
internal fun verejnyKlic(klic: SecKeyRef): ByteArray? {
    val data = SecKeyCopyExternalRepresentation(klic, null) ?: return null
    return try {
        bajty(data)
    } finally {
        CFRelease(data)
    }
}'
  zapis "$EI/ZapisKlicePresData.ios.kt" 'import platform.Security.SecKeyCopyExternalRepresentation
internal fun zapisKlicPresData(api: KeychainApi, a: CFMutableDictionaryRef, klic: SecKeyRef): Int {
    val data = SecKeyCopyExternalRepresentation(klic, null) ?: return -1
    return try {
        a.nastav(kSecValueData, data)
        api.pridej(a)
    } finally {
        CFRelease(data)
    }
}'
  zapis "$EI/KlicoveUloziste.ios.kt" 'class Ios {
    fun zapis(a: CFMutableDictionaryRef) {
        zakladniAtributy(a)
        chyba(s, "SecItemAdd")
    }
}
internal fun spravneAtributy(a: CFDictionaryRef): Boolean {
    val pristup = CFDictionaryGetValue(a, kSecAttrAccessible)
    val sync = CFDictionaryGetValue(a, kSecAttrSynchronizable)
    return cfRovno(pristup, kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly) && sync == null
}
class Metadata {
    override fun ulozenyCertifikat(p: EetEnvironment, alias: String): ByteArray? = CfObor().use { cf ->
        val q = dotazMetadat(cf, p, alias)
        q.nastav(kSecReturnData, kCFBooleanTrue)
        bajty(q)
    }
}'
  zapis "$EI/PolozkyKeychainu.ios.kt" 'import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecReturnData
class PolozkyKeychainu {
    fun cti(p: EetEnvironment, ucet: Ucet, maxBajtu: Int): Cteni = CfObor().use { cf ->
        val q = dotaz(cf, p, ucet)
        q.nastav(kSecReturnData, kCFBooleanTrue)
        prevod(api.najdi(q))
    }
    fun zapis(p: EetEnvironment, ucet: Ucet, data: ByteArray): Int = CfObor().use { cf ->
        val a = dotaz(cf, p, ucet)
        zakladniAtributy(a)
        api.pridej(a)
    }
    private fun dotaz(cf: CfObor, p: EetEnvironment, ucet: Ucet): CFMutableDictionaryRef {
        val d = cf.slovnik()
        d.nastav(kSecClass, kSecClassGenericPassword)
        return d
    }
}'
  zapis "$EA/AndroidKlice.kt" '/** Bez `setUserAuthenticationRequired` a `setIsStrongBoxBacked`. */
val ochrana = KeyProtection.Builder(KeyProperties.PURPOSE_SIGN).setDigests(KeyProperties.DIGEST_SHA256).build()'
  zapis "$CK/SpravaCertifikatuImpl.kt" 'class SpravaCertifikatuImpl {
    fun f() = core.log?.i { "Certifikát aktivován: id=${tx.id}, ${tx.zmena}" }
    fun g() = core.log?.w { "Import certifikátu selhal: ${e::class.simpleName}" }
    fun popis() = "Subjekt: ${leaf.subjekt.zobrazeni()}, EIČ ${leaf.eic}"
}'
  zapis "$SP" 'class SpravaKlicuPlatforma { override fun toString() = "SpravaKlicuPlatforma(ladici=$jeLadici)" }'
  zapis "$MODULY" 'val modulOdesilani = module { single { SpravaKlicuPlatforma(KlicoveUloziste(), get()) } }'
  zapis "$TREZOR_A" 'val t = AndroidZarizeniTrezor(klice = KlicoveUloziste())'
  zapis "$TREZOR_I" 'val klice = KlicoveUloziste()'
  zapis "$DIAG" 'val certVm = viewModel { DiagnostikaCertifikatuViewModel(KlicoveUloziste(), sestaveni) }
fun run() { say("✖ $label: ${PuvodChyby.z(e)}") }
val podpis = certStav.podpis'
  zapis "$DIAG_VM" 'class DiagnostikaCertifikatuViewModel {
    fun z() = zprava("✖ $nazev: ${PuvodChyby.z(e)}")
    fun p(l: X509Udaje) = listOf("EIČ: ${l.eic ?: "-"}", "Zdroj: ${it.zdroj}")
}'
  zapis eet/src/commonTest/kotlin/T.kt '@file:OptIn(TestovaciApiEet::class)
val p = NactenyP12.testovaci(der); val a = "eet-prod-0000000000000001"; val e = x.message; val l = P12Loader.load(b)'
  zapis eet/src/jvmCommonTest/kotlin/U.kt 'val s = "eet-pg-0000000000000001"'
  zapis core/src/commonTest/kotlin/C.kt '@file:OptIn(TestovaciApiEet::class)
val p = NactenyP12.testovaci(leaf, emptyList())'
  zapis build.gradle.kts 'plugins { }'
  zapis gradle.properties 'org.gradle.jvmargs=-Xmx4096M'
  git -C "$repo" add -A
}

# spust <očekávaný exit> <popis>
spust() {
  local ocek=$1 popis=$2 rc
  git -C "$repo" add -A
  set +e
  (cd "$repo" && env -u GIT_DIR -u GIT_WORK_TREE -u GIT_INDEX_FILE tools/ci/kontrola-klice.sh) >/dev/null 2>&1
  rc=$?
  set -e
  if [ "$rc" -ne "$ocek" ]; then
    echo "samotest SELHAL: $popis (čekáno $ocek, bylo $rc)"
    selhalo=$((selhalo + 1))
  fi
}

vrat() {
  git -C "$repo" rm -rq --cached . && rm -rf "$repo/eet" "$repo/core" "$repo/shared" "$repo/androidApp" \
    "$repo/iosApp" "$repo/build.gradle.kts" "$repo/gradle.properties" "$repo/x.gradle.kts"
  zaklad
}

# pripad <očekávaný exit> <popis> <soubor> <obsah> – připíše řádky k souboru (nebo ho vytvoří), ověří, vrátí základ
pripad() {
  local ocek=$1 popis=$2 soubor=$3 obsah=$4
  mkdir -p "$(dirname "$repo/$soubor")"
  printf '%s\n' "$obsah" >> "$repo/$soubor"
  spust "$ocek" "$popis"
  vrat
}

N=$EC/crypto/Novy.kt
NI=$EI/Novy.ios.kt
zaklad
spust 0 "základ (povolené tvary)"
# K1
pripad 1 "K1 setUserAuthenticationRequired"     "$EA/A.kt" 'val b = builder.setUserAuthenticationRequired(true)'
pripad 1 "K1 setIsStrongBoxBacked s mezerou"     "$EA/A.kt" 'val b = builder.setIsStrongBoxBacked (true)'
pripad 1 "K1 setUnlockedDeviceRequired v shared" shared/src/androidMain/kotlin/A.kt 'b.setUnlockedDeviceRequired(true)'
pripad 1 "K1 setUserConfirmationRequired"        "$EA/A.kt" 'b.setUserConfirmationRequired(true)'
pripad 1 "K1 setUserPresenceRequired"            "$EA/A.kt" 'b.setUserPresenceRequired(true)'
pripad 0 "K1 v testu povoleno"                   eet/src/androidDeviceTest/kotlin/A.kt 'b.setUserAuthenticationRequired(true)'
pripad 1 "K1 setUserAuthenticationParameters"    "$EA/A.kt" 'b.setUserAuthenticationParameters(0, KeyProperties.AUTH_DEVICE_CREDENTIAL)'
pripad 1 "K1 setInvalidatedByBiometricEnrollment" "$EA/A.kt" 'b.setInvalidatedByBiometricEnrollment(false)'
pripad 1 "K1 PURPOSE_ENCRYPT"                    "$EA/A.kt" 'val u = KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_ENCRYPT'
pripad 1 "K1 PURPOSE_DECRYPT"                    "$EA/A.kt" 'KeyProtection.Builder(PURPOSE_DECRYPT)'
pripad 1 "K1 PURPOSE_WRAP_KEY"                   "$EA/A.kt" 'val u = KeyProperties.PURPOSE_WRAP_KEY'
pripad 1 "K1 PURPOSE_AGREE_KEY"                  "$EA/A.kt" 'val u = KeyProperties.PURPOSE_AGREE_KEY'
pripad 0 "K1 PURPOSE_SIGN povolen"               "$EA/A.kt" 'val u = KeyProperties.PURPOSE_SIGN'
# K2
pripad 1 "K2 kSecAttrAccessibleAlways"           "$NI" 'd.nastav(kSecAttrAccessible, kSecAttrAccessibleAlways)'
pripad 1 "K2 AfterFirstUnlock bez ThisDeviceOnly" "$NI" 'val a = kSecAttrAccessibleAfterFirstUnlock'
pripad 1 "K2 import WhenUnlocked"                "$NI" 'import platform.Security.kSecAttrAccessibleWhenUnlocked'
pripad 1 "K2 kSecAttrAccessible jinou hodnotou"  "$NI" 'd.nastav(kSecAttrAccessible, hodnota)'
pripad 1 "K2 kSecAttrAccessGroup"                "$NI" 'd.nastav(kSecAttrAccessGroup, skupina)'
pripad 1 "K2 import kSecAttrAccessGroup"         "$NI" 'import platform.Security.kSecAttrAccessGroup'
pripad 1 "K2 kSecAttrSynchronizable true"        "$NI" 'd.nastav(kSecAttrSynchronizable, kCFBooleanTrue)'
pripad 1 "K2 kSecAttrSynchronizableAny"          "$NI" 'd.nastav(kSecAttrSynchronizable, kSecAttrSynchronizableAny)'
pripad 1 "K2 čtení Accessible mimo spravneAtributy" "$NI" 'fun jine(a: CFDictionaryRef) = CFDictionaryGetValue(a, kSecAttrAccessible)'
pripad 1 "K2 SecItemAdd bez zakladniAtributy"    "$NI" 'fun f(a: CFDictionaryRef) = SecItemAdd(a, null)'
pripad 1 "K2 SecItemUpdate bez zakladniAtributy" "$NI" 'fun f(a: CFDictionaryRef, z: CFDictionaryRef) {
    SecItemUpdate(a, z)
}'
pripad 0 "K2 SecItemAdd se zakladniAtributy"     "$NI" 'fun f(a: CFMutableDictionaryRef) {
    zakladniAtributy(a)
    SecItemAdd(a, null)
}'
pripad 1 "K2 import kSecAttr s aliasem"          "$NI" 'import platform.Security.kSecAttrAccessibleAlways as Pristup'
pripad 1 "K2 import jiného symbolu s aliasem"    "$NI" 'import platform.Security.kSecAttrAccessible as A'
pripad 1 "K2 kSecReturnData mimo ulozenyCertifikat" "$NI" 'fun klic(q: CFMutableDictionaryRef) {
    q.nastav(kSecReturnData, kCFBooleanTrue)
}'
pripad 1 "K2 kSecReturnData za koncem ulozenyCertifikat" "$EI/KlicoveUloziste.ios.kt" 'val x = q.nastav(kSecReturnData, kCFBooleanTrue)'
pripad 0 "K2 import kSecReturnData povolen"      "$NI" 'import platform.Security.kSecReturnData'
# K2 výjimka trezoru (docs/52 Q19 A): kSecReturnData jen v `cti` přesné cesty, v souboru jen GenericPassword
PK=$EI/PolozkyKeychainu.ios.kt
pripad 1 "K2 cti v jiném souboru"                "$NI" 'fun cti(q: CFMutableDictionaryRef) {
    q.nastav(kSecReturnData, kCFBooleanTrue)
}'
pripad 1 "K2 cti ve stejně pojmenovaném souboru jinde" core/src/iosMain/kotlin/cz/ok3nko/eet/crypto/PolozkyKeychainu.ios.kt 'fun cti(q: CFMutableDictionaryRef) {
    q.nastav(kSecReturnData, kCFBooleanTrue)
}'
pripad 1 "K2 kSecReturnData v jiné funkci trezoru" "$PK" 'fun ctiVse(q: CFMutableDictionaryRef) {
    q.nastav(kSecReturnData, kCFBooleanTrue)
}'
pripad 1 "K2 kSecReturnData za koncem cti"       "$PK" 'val x = q.nastav(kSecReturnData, kCFBooleanTrue)'
pripad 1 "K2 ulozenyCertifikat v trezoru"        "$PK" 'fun ulozenyCertifikat(q: CFMutableDictionaryRef) {
    q.nastav(kSecReturnData, kCFBooleanTrue)
}'
pripad 1 "K2 ulozenyCertifikat mimo KlicoveUloziste.ios.kt" "$NI" 'fun ulozenyCertifikat(q: CFMutableDictionaryRef) {
    q.nastav(kSecReturnData, kCFBooleanTrue)
}'
pripad 1 "K2 kSecClassKey v trezoru"             "$PK" 'fun f(d: CFMutableDictionaryRef) = d.nastav(kSecClass, kSecClassKey)'
pripad 1 "K2 kSecClassIdentity v trezoru"        "$PK" 'fun f(d: CFMutableDictionaryRef) = d.nastav(kSecClass, kSecClassIdentity)'
pripad 1 "K2 kSecClassCertificate v trezoru"     "$PK" 'fun f(d: CFMutableDictionaryRef) = d.nastav(kSecClass, kSecClassCertificate)'
pripad 1 "K2 import kSecClassKey v trezoru"      "$PK" 'import platform.Security.kSecClassKey'
pripad 1 "K2 kSecValueRef v trezoru"             "$PK" 'fun f(d: CFMutableDictionaryRef, k: SecKeyRef) = d.nastav(kSecValueRef, k)'
pripad 1 "K2 export klíče v trezoru i v povolené funkci" "$PK" 'internal fun verejnyKlic(k: SecKeyRef) = SecKeyCopyExternalRepresentation(k, null)'
pripad 0 "K2 GenericPassword v jiné funkci trezoru" "$PK" 'fun g(d: CFMutableDictionaryRef) = d.nastav(kSecClass, kSecClassGenericPassword)'
pripad 0 "K2 kSecClassKey jen v komentáři trezoru" "$PK" '// kSecClassKey se tu nepoužívá'
pripad 0 "K2 kSecClassKey v KlicoveUloziste povolen" "$EI/KlicoveUloziste.ios.kt" 'fun k(d: CFMutableDictionaryRef) = d.nastav(kSecClass, kSecClassKey)'
pripad 0 "K2 v iosTest povoleno"                 eet/src/iosTest/kotlin/A.kt 'd.nastav(kSecAttrAccessible, kSecAttrAccessibleAlways)'
pripad 1 "K2 i v core iosMain"                   core/src/iosMain/kotlin/A.kt 'd.nastav(kSecAttrAccessible, kSecAttrAccessibleAlways)'
# K3
pripad 1 "K3 export mimo povolené funkce"        "$NI" 'fun exportuj(k: SecKeyRef) = SecKeyCopyExternalRepresentation(k, null)'
pripad 1 "K3 export za koncem verejnyKlic"       "$EI/Keychain.ios.kt" 'val x = SecKeyCopyExternalRepresentation(k, null)'
pripad 1 "K3 export v androidMain"               "$EA/A.kt" 'fun f() = SecKeyCopyExternalRepresentation(k, null)'
pripad 1 "K3 toByteArray v zapisKlicPresData"    "$EI/ZapisKlicePresData.ios.kt" 'internal fun zapisKlicPresData(k: SecKeyRef) {
    val d = SecKeyCopyExternalRepresentation(k, null)
    val b = d.toByteArray()
}'
pripad 1 "K3 import exportu s aliasem"           "$EA/A.kt" 'import platform.Security.SecKeyCopyExternalRepresentation as exportuj'
pripad 0 "K3 zmínka v komentáři"                 "$NI" '// SecKeyCopyExternalRepresentation se tu nevolá'
# K4
pripad 1 "K4 e.message v crypto"                 "$EC/crypto/A.kt" 'val t = "chyba: ${e.message}"'
pripad 1 "K4 \"\$e\" v certifikat"               "$EC/certifikat/A.kt" 'log.w("chyba $e")'
pripad 1 "K4 \${e} v jvmCommon"                  eet/src/jvmCommon/kotlin/cz/ok3nko/eet/crypto/A.kt 'val t = "x ${e}"'
pripad 1 "K4 e.toString() v SpravaCertifikatuImpl" "$CK/SpravaCertifikatuImpl.kt" 'val t = e.toString()'
pripad 1 "K4 localizedDescription v iosMain"     "$EI/A.kt" 'val t = chyba.localizedDescription'
pripad 1 "K4 stackTraceToString v diagnostice"   "$DIAG" 'say(e.stackTraceToString())'
pripad 1 "K4 it.message v diagnostice"           "$DIAG" 'onError = { say("✖ Výběr souboru: ${it.message}") }'
pripad 1 "K4 \$it v diagnostice"                 "$DIAG" 'onError = { say("✖ Výběr: $it") }'
pripad 1 "K4 message ve ViewModelu"              "$DIAG_VM" 'zprava(e.message ?: "")'
pripad 1 "K4 message v SpravaKlicuPlatforma"     "$SP" 'fun f(e: Exception) = UlozeniKlice.Chyba(e.message!!)'
pripad 1 "K4 .eic v logu"                        "$CK/SpravaCertifikatuImpl.kt" 'core.log?.i { "aktivován ${leaf.eic}" }'
pripad 1 "K4 .cn v logu"                         "$EC/certifikat/A.kt" 'log.w("vydavatel ${v.cn}")'
pripad 1 "K4 \$eic v logu"                       "$DIAG_VM" 'logger.i { "EIČ $eic" }'
pripad 1 "K4 localizedMessage"                   "$EC/crypto/A.kt" 'val t = e.localizedMessage'
pripad 1 "K4 cause v šabloně"                    "$DIAG_VM" 'zprava("✖ ${e.cause}")'
pripad 1 "K4 cause hlouběji v šabloně"           "$CK/SpravaCertifikatuImpl.kt" 'val t = "x ${e.cause?.toString()}"'
pripad 1 "K4 \$err"                              "$SP" 'val t = "chyba $err"'
pripad 1 "K4 \$chyba"                            "$EC/certifikat/A.kt" 'val t = "x: $chyba."'
pripad 1 "K4 \${chyba}"                          "$DIAG" 'say("✖ ${chyba}")'
pripad 0 "K4 cause mimo šablonu povolen"         "$EC/crypto/A.kt" 'while (t != null) t = t.cause'
pripad 0 "K4 \$chybaP12 povolen"                 "$EC/crypto/A.kt" 'val t = "druh ${chyba.druh}"'
pripad 0 "K4 mimo rozsah povoleno"               "$EC/odesilani/A.kt" 'val t = e.message'
pripad 0 "K4 v testu povoleno"                   eet/src/commonTest/kotlin/cz/ok3nko/eet/crypto/A.kt 'val t = e.message'
# K5
pripad 1 "K5 P12Loader v core"                   "$CK/A.kt" 'val c = P12Loader.load(b, h)'
pripad 1 "K5 import P12Loader v shared"          "$SH/A.kt" 'import cz.ok3nko.eet.crypto.P12Loader
val x = 1'
pripad 1 "K5 P12Loader v diagnostice"            "$DIAG" 'val c = P12Loader.load(b, h)'
pripad 1 "K5 P12Loader ve ViewModelu"            "$DIAG_VM" 'val c = P12Loader.load(b, h)'
pripad 0 "K5 P12Loader v testu"                  shared/src/commonTest/kotlin/A.kt 'val c = P12Loader.load(b, h)'
pripad 0 "K5 P12Loader v shared/src/jvmTest"     shared/src/jvmTest/kotlin/A.kt 'val c = P12Loader.load(b, h)'
pripad 0 "K5 P12Loader v androidApp/src/test"    androidApp/src/test/kotlin/A.kt 'val c = P12Loader.load(b, h)'
pripad 1 "K5 vnořené …/src/commonMain/kotlin/src/jvmTest" shared/src/commonMain/kotlin/src/jvmTest/A.kt 'val c = P12Loader.load(b, h)'
pripad 1 "K5 vnořené …/src/main/kotlin/src/test"  androidApp/src/main/kotlin/src/test/A.kt 'val c = P12Loader.load(b, h)'
pripad 0 "K5 P12Loader v komentáři"              "$EC/crypto/EetSigner.kt" '/** Výsledek [P12Loader.load]. */'
# K6
pripad 1 "K6 literál eet-pg- v core"             "$CK/A.kt" 'val a = "eet-pg-" + otisk'
pripad 1 "K6 literál eet-prod- v shared"         "$SH/A.kt" 'val a = "eet-prod-0000000000000001"'
pripad 1 "K6 literál v kts"                      x.gradle.kts 'val a = "eet-prod-x"'
pripad 1 "K6 literál ve Swiftu"                  iosApp/iosApp/A.swift 'let a = "eet-pg-1"'
pripad 0 "K6 eet-pokladni-certifikat povolen"    "$EA/A.kt" 'val a = "eet-pokladni-certifikat"'
# K7
pripad 1 "K7 @OptIn mimo testy"                  "$CK/A.kt" '@OptIn(TestovaciApiEet::class)
fun f() = 1'
pripad 1 "K7 @file:OptIn mimo testy"             "$SH/A.kt" '@file:OptIn(cz.ok3nko.eet.crypto.TestovaciApiEet::class)'
pripad 1 "K7 optIn v Gradlu"                     x.gradle.kts 'kotlin { compilerOptions { optIn.add("cz.ok3nko.eet.crypto.TestovaciApiEet") } }'
pripad 1 "K7 -opt-in v gradle.properties"        gradle.properties 'kotlin.compiler.args=-opt-in=cz.ok3nko.eet.crypto.TestovaciApiEet'
pripad 1 "K7 NactenyP12.testovaci mimo testy"    "$CK/A.kt" 'val p = NactenyP12.testovaci(der, emptyList())'
pripad 1 "K7 ::testovaci"                        "$SH/A.kt" 'val f = NactenyP12::testovaci'
pripad 1 "K7 INVISIBLE_REFERENCE"                "$SH/A.kt" '@Suppress("INVISIBLE_REFERENCE", "INVISIBLE_MEMBER")'
pripad 1 "K7 INVISIBLE_MEMBER v eet"             "$EC/crypto/A.kt" '@file:Suppress("INVISIBLE_MEMBER")'
pripad 1 "K7 TestovaciApiEet v komentáři"        "$CK/A.kt" '// @OptIn(TestovaciApiEet::class) jen dočasně'
pripad 0 "K7 v androidHostTest povoleno"         shared/src/androidHostTest/kotlin/A.kt '@file:OptIn(TestovaciApiEet::class)'
# K8
pripad 1 "K8 vytvoření v shared"                 "$SH/zkouska/A.kt" 'val u = KlicoveUloziste()'
pripad 1 "K8 vytvoření s mezerou"                "$SH/A.kt" 'val u = KlicoveUloziste ()'
pripad 1 "K8 plně kvalifikované jméno"           "$SH/A.kt" 'val u = cz.ok3nko.eet.crypto.KlicoveUloziste()'
pripad 1 "K8 v androidApp"                       androidApp/src/main/kotlin/A.kt 'val u = KlicoveUloziste()'
pripad 1 "K8 v core"                             "$CK/A.kt" 'val u = KlicoveUloziste()'
pripad 1 "K8 v eet"                              "$EC/crypto/A.kt" 'val u = KlicoveUloziste()'
pripad 1 "K8 ve Swiftu (jméno z frameworku)"      iosApp/iosApp/A.swift 'let u = EetKlicoveUloziste()'
pripad 1 "K8 ve Swiftu .init"                    iosApp/iosApp/A.swift 'let u = EetKlicoveUloziste.init()'
pripad 1 "K8 odkaz na konstruktor"               "$SH/A.kt" 'val f = ::KlicoveUloziste'
pripad 1 "K8 import s aliasem"                   "$SH/A.kt" 'import cz.ok3nko.eet.crypto.KlicoveUloziste as U'
pripad 1 "K8 typealias"                          "$SH/A.kt" 'typealias U = cz.ok3nko.eet.crypto.KlicoveUloziste'
pripad 1 "K8 typealias bez mezery"               "$SH/A.kt" 'typealias U=KlicoveUloziste'
pripad 1 "K8 stejně pojmenovaný soubor jinde"    "$SH/zkouska/ModulyProstredi.kt" 'val u = KlicoveUloziste()'
pripad 1 "K8 vnořené …/src/commonMain/kotlin/src/jvmTest" shared/src/commonMain/kotlin/src/jvmTest/A.kt 'val u = KlicoveUloziste()'
pripad 0 "K8 v testu povoleno"                   shared/src/commonTest/kotlin/A.kt 'val u = KlicoveUloziste()'
pripad 0 "K8 v komentáři"                        "$SH/A.kt" '// KlicoveUloziste() vzniká v ModulyProstredi.kt'
pripad 0 "K8 typ parametru a import"             "$SH/A.kt" 'import cz.ok3nko.eet.crypto.KlicoveUloziste
internal class KlicoveUlozisteObal(private val u: KlicoveUloziste)
val o = KlicoveUlozisteObal(u)'
# chyba: prázdný rozsah iosMain (přejmenovaný modul nesmí pravidlo tiše vypnout)
git -C "$repo" rm -rq --cached eet/src/iosMain core/src/iosMain && rm -rf "$repo/eet/src/iosMain" "$repo/core/src/iosMain"
spust 2 "chybějící iosMain (prázdný rozsah)"
vrat

if [ "$selhalo" -gt 0 ]; then
  echo "kontrola-klice --samotest: selhalo $selhalo"
  exit 1
fi
echo "kontrola-klice --samotest: OK"
