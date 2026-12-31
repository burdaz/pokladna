# Stánková pokladna

Jednoduchá open-source pokladna pro prodejce ve stánku s evidencí tržeb **EET 2.0** (ČR, od 1. 1. 2027). Pro **Android 12 a novější** a **iPhone s iOS 16 a novějším** (zatím v testování přes TestFlight), jen pro neplátce DPH. Návod a informace pro uživatele: [pokladna.ok3nko.cz](https://pokladna.ok3nko.cz).

**Umí:**

- prodej na pár ťuknutí, číselník a vlastní tlačítka pro zboží, bez účtu a přihlašování,
- platbu hotově, převodem přes QR kód (SPAYD) i kombinovanou (část hotově, zbytek přes QR). Jestli platba dorazila, kontroluje prodejce.
- odeslání každé tržby do EET 2.0 (bez signálu počká v telefonu a odešle se, až se připojení vrátí),
- storno (i části prodeje), vratku bez dokladu, historii a uzávěrku směny s kontrolou hotovosti,
- účtenku pro zákazníka: tisk na 58/80mm tiskárně ESC/POS přes Bluetooth (na Androidu LE i Classic, na iPhonu jen LE), systémový tisk Androidu nebo PDF k odeslání, s vlastním textem a logem,
- export tržeb do CSV, nešifrovanou zálohu dat do souboru a obnovu ze zálohy v telefonu bez tržeb,
- zkušební režim bez certifikátu, který nic neodesílá.

**Neumí:** DPH (jen pro neplátce), platební karty, ověření platby přes QR v bance, sklad a účetnictví, víc telefonů v jedné pokladně, přepínání telefonu mezi evidenčními jednotkami.

**iPhone:** verze pro iPhone se testuje přes TestFlight, v App Storu zatím není. [Připojit se k testování](https://testflight.apple.com/join/a8nmJcDG). Umí ostrý provoz EET i zkušební režim. Ostrý provoz běží jen v aplikaci nainstalované z TestFlightu, ne v sestavení z Xcode.

**Omezení na iPhonu.** iOS aplikacím nezaručuje práci na pozadí. Pokladna odešle čekající tržby při dalším prodeji, při otevření a krátce po odchodu z aplikace. Na pozadí to zkouší, ale systém to může odložit o hodiny. Zákon vyžaduje odeslat tržbu bezodkladně po obnovení spojení, nejpozději do 48 hodin od prodeje, a i potom ji odeslat. Po výpadku signálu proto Pokladnu otevřete, nezavírejte ji švihnutím, nechte zapnutou Aktualizaci na pozadí a povolte oznámení. Verze z TestFlightu platí 90 dní, pak je nutné nainstalovat novější.

> **Stav:** Android verze 0.5.1 (30. 12. 2026) je ke stažení jako soubor APK na [pokladna.ok3nko.cz](https://pokladna.ok3nko.cz), včetně otisku podpisového certifikátu pro ověření pravosti. Vydání na Google Play se připravuje. Verzi 0.1.0 autor 19. 12. 2026 vyzkoušel v ostrém prostředí Finanční správy.

## Technologie

Kotlin Multiplatform + Compose Multiplatform.

| Modul | Obsah |
|---|---|
| `eet/` | KMP knihovna EET 2.0: model, kanonická serializace (exc-c14n šablonou), SHA-256, Ktor klient, parser odpovědí, import `.p12` a podpis (AndroidKeyStore / iOS Security / JVM) |
| `core/` | jádro pokladny bez UI: databáze (SQLDelight), prodej, číselná řada, fronta EET, historie, uzávěrka |
| `shared/` | sdílená aplikace: Compose UI, ViewModely, práce na pozadí |
| `androidApp/` | Android aplikace |
| `iosApp/` | Xcode projekt |
| `tools/eet-verify/` | nezávislé ověření c14n/podpisu/SHA-256/času v Pythonu |
| `tools/ci/`, `tools/git-hooks/` | kontroly CI a git hooky |

Vývojová dokumentace (návrhy, rozhodnutí, plán) je interní a v repozitáři není. Pravidla EET, která kód dodržuje, popisují komentáře a testy v modulu `eet`.

## Build

Požadavky: JDK 17+, Android SDK, pro iOS Mac s Xcode.

```bash
./gradlew :eet:jvmTest :core:jvmTest :shared:testAndroidHostTest   # testy na JVM
./gradlew :eet:iosSimulatorArm64Test                               # testy EET na iOS simulátoru
./gradlew :androidApp:installDebug                                 # Android do připojeného telefonu
open iosApp/iosApp.xcodeproj                                       # iOS (TEAM_ID patří do iosApp/Configuration/Config.local.xcconfig)
```

Ladicí sestavení (`debug`) pracuje jen s testovacím prostředím Finanční správy (playground) a má žlutý pruh TEST. Kontroly, které běží v CI, jsou v `.github/workflows/ci.yml` a `tools/ci/`.

## Podklady FS a testovací certifikáty

Oficiální dokumenty Finanční správy, testovací certifikáty `.p12` a text zákona jsou **mimo git** (lokálně v `docs/zdroje/`, odtud je čtou lokální integrační testy a ověřovací skripty). Část dokumentů je označena TLP:AMBER. Veřejně dostupné soubory stáhnete z [eet.gov.cz – Dokumenty ke stažení](https://eet.gov.cz/cs/pro-vyvojare/dokumenty-ke-stazeni). Vzorové podepsané zprávy FS (veřejné) jsou jako golden data v `eet/src/commonMain/.../vzory/FsVzory.kt`.

## Upozornění

Software je poskytován **bez jakékoli záruky** (viz [LICENSE](LICENSE)). **Za správnost a úplnost evidence tržeb odpovídá poplatník**, ne autor aplikace. Aplikace není produktem Finanční správy ČR. Doporučujeme pravidelně kontrolovat evidované tržby ve výpisu v DIS+ (MOJE daně).

**Chyby a dotazy** přijímá autor jen přes [hlášení na GitHubu](https://github.com/burdaz/pokladna/issues). Jsou veřejná: nevkládejte do nich EIČ, číslo účtu, doklady ani log aplikace.

Ochrana osobních údajů: [PRIVACY.md](PRIVACY.md) · Hlášení zranitelností: [SECURITY.md](SECURITY.md) · Přispívání: [CONTRIBUTING.md](CONTRIBUTING.md)

## Licence

[Apache License 2.0](LICENSE). Xcode projekt v `iosApp/` vychází ze šablony [Kotlin/KMP-App-Template](https://github.com/Kotlin/KMP-App-Template) (JetBrains, Apache-2.0).

Projekt není produktem Finanční správy ČR a nemá s ní žádnou vazbu.
