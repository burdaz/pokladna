# Stánková pokladna

Jednoduchá open-source pokladna pro prodejce ve stánku s evidencí tržeb **EET 2.0** (ČR, od 1. 1. 2027). Pro **Android 12 a novější**, jen pro neplátce DPH. Návod a informace pro uživatele: [pokladna.ok3nko.cz](https://pokladna.ok3nko.cz).

**Umí:**

- prodej na pár ťuknutí, číselník a vlastní tlačítka pro zboží, bez účtu a přihlašování;
- platbu hotově, převodem přes QR kód (SPAYD) i kombinovanou (část hotově, zbytek přes QR); jestli platba dorazila, kontroluje prodejce;
- odeslání každé tržby do EET 2.0; bez signálu tržba počká v telefonu a odešle se, až se připojení vrátí;
- storno (i části prodeje), vratku bez dokladu, historii a uzávěrku směny s kontrolou hotovosti;
- účtenku pro zákazníka: tisk na 58/80mm tiskárně ESC/POS přes Bluetooth (LE i Classic), systémový tisk Androidu nebo PDF k odeslání, s vlastním textem a logem;
- export tržeb do CSV, nešifrovanou zálohu dat do souboru a obnovu ze zálohy v telefonu bez tržeb;
- zkušební režim bez certifikátu, který nic neodesílá.

**Neumí:** DPH (jen pro neplátce), platební karty, ověření platby přes QR v bance, sklad a účetnictví, víc telefonů v jedné pokladně, přepínání telefonu mezi evidenčními jednotkami.

**iPhone:** verze pro iPhone zatím vydaná není. V `main` už jsou hotové její části (mimo jiné export, záloha a obnova přes soubory a tisk přes Bluetooth LE) a sdílený kód se pro ni průběžně překládá a testuje.

> **Stav:** Android verze 0.3.0 (24. 12. 2026) je ke stažení jako soubor APK na [pokladna.ok3nko.cz](https://pokladna.ok3nko.cz), včetně otisku podpisového certifikátu pro ověření pravosti. Vydání na Google Play se připravuje. Verzi 0.1.0 autor 19. 12. 2026 vyzkoušel v ostrém prostředí Finanční správy ([docs/39](docs/39-prvni-ostry-test.md)).

## Technologie

Kotlin Multiplatform + Compose Multiplatform (viz [docs/08-volba-technologie.md](docs/08-volba-technologie.md)).

| Modul | Obsah |
|---|---|
| `eet/` | KMP knihovna EET 2.0: model, kanonická serializace (exc-c14n šablonou), SHA-256, Ktor klient, parser odpovědí, import `.p12` a podpis (AndroidKeyStore / iOS Security / JVM) |
| `core/` | jádro pokladny bez UI: databáze (SQLDelight), prodej, číselná řada, fronta EET, historie, uzávěrka |
| `shared/` | sdílená aplikace: Compose UI, ViewModely, práce na pozadí |
| `androidApp/` | Android aplikace |
| `iosApp/` | Xcode projekt |
| `docs/` | podklady: rozhraní EET, certifikáty, metodika, zákon, průzkum, zadání, rozhodnutí |
| `tools/eet-verify/` | nezávislé ověření c14n/podpisu/SHA-256/času v Pythonu |
| `web/` | stránky [pokladna.ok3nko.cz](https://pokladna.ok3nko.cz): úvod, návod, soukromí |

Začněte dokumentem [docs/00-README.md](docs/00-README.md).

## Build

Požadavky: JDK 17+, Android SDK, pro iOS Mac s Xcode.

```bash
./gradlew :eet:jvmTest :core:jvmTest :shared:testAndroidHostTest   # testy na JVM
./gradlew :eet:iosSimulatorArm64Test                               # testy EET na iOS simulátoru
./gradlew :androidApp:installDebug                                 # Android do připojeného telefonu
open iosApp/iosApp.xcodeproj                                       # iOS (nastavte Team v Signing)
```

Ladicí sestavení (`debug`) pracuje jen s testovacím prostředím Finanční správy (playground) a má žlutý pruh TEST. Všechny příkazy a vývojové prostředí: [docs/11-vyvojove-prostredi.md](docs/11-vyvojove-prostredi.md).

## Podklady FS a testovací certifikáty

Oficiální dokumenty Finanční správy, testovací certifikáty `.p12` a text zákona patří do `docs/zdroje/`, které jsou **mimo git**. Část dokumentů je označena TLP:AMBER. Veřejně dostupné soubory stáhnete z [eet.gov.cz – Dokumenty ke stažení](https://eet.gov.cz/cs/pro-vyvojare/dokumenty-ke-stazeni). Vzorové podepsané zprávy FS (veřejné) jsou jako golden data v `eet/src/commonMain/.../vzory/FsVzory.kt`.

## Upozornění

Software je poskytován **bez jakékoli záruky** (viz [LICENSE](LICENSE)). **Za správnost a úplnost evidence tržeb odpovídá poplatník**, ne autor aplikace. Aplikace není produktem Finanční správy ČR. Doporučujeme pravidelně kontrolovat evidované tržby ve výpisu v DIS+ (MOJE daně).

**Chyby a dotazy** přijímá autor jen přes [hlášení na GitHubu](https://github.com/burdaz/pokladna/issues). Jsou veřejná: nevkládejte do nich EIČ, číslo účtu, doklady ani log aplikace.

Ochrana osobních údajů: [PRIVACY.md](PRIVACY.md) · Hlášení zranitelností: [SECURITY.md](SECURITY.md) · Přispívání: [CONTRIBUTING.md](CONTRIBUTING.md)

## Licence

[Apache License 2.0](LICENSE). Xcode projekt v `iosApp/` vychází ze šablony [Kotlin/KMP-App-Template](https://github.com/Kotlin/KMP-App-Template) (JetBrains, Apache-2.0).

Projekt není produktem Finanční správy ČR a nemá s ní žádnou vazbu.
