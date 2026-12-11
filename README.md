# Stánková pokladna

Jednoduchá open-source pokladna pro prodejce ve stánku, **Android i iPhone**, s evidencí tržeb **EET 2.0** (ČR, od 1. 1. 2027).

- prodej na pár ťuknutí, bez online přihlašování;
- hotovost a okamžitá platba QR kódem (SPAYD);
- evidence do EET 2.0 s offline frontou a automatickým dosláním;
- účtenka na žádost: tisk na Bluetooth (BLE) termotiskárnu, PDF e-mailem;
- historie, uzávěrka, export a záloha.

> **Stav:** ověřovací prototypy (0.1.0-spike). EET jádro a diagnostická obrazovka (import certifikátu, podpis, playground, BLE tisk). Není určeno k ostrému provozu.

## Technologie

Kotlin Multiplatform + Compose Multiplatform (viz [docs/08-volba-technologie.md](docs/08-volba-technologie.md)).

| Modul | Obsah |
|---|---|
| `eet/` | KMP knihovna EET 2.0: model, kanonická serializace (exc-c14n šablonou), SHA-256, Ktor klient, parser odpovědí, import `.p12` a podpis (AndroidKeyStore / iOS Security / JVM) |
| `shared/` | sdílená aplikace: Compose UI, tisk ESC/POS přes BLE (Kable) |
| `androidApp/` | Android aplikace |
| `iosApp/` | Xcode projekt |
| `docs/` | podklady: rozhraní EET, certifikáty, metodika, zákon, průzkum, zadání, rozhodnutí |
| `tools/eet-verify/` | nezávislé ověření c14n/podpisu/SHA-256/času v Pythonu |

Začněte dokumentem [docs/00-README.md](docs/00-README.md).

## Build

Požadavky: JDK 17+, Android SDK, pro iOS Mac s Xcode.

Gradle wrapper zatím není v repozitáři. Vygenerujte ho jednou Gradlem 9.6.1:

```bash
mkdir /tmp/w && cd /tmp/w && gradle wrapper --gradle-version 9.6.1
cp -R gradlew gradlew.bat gradle <repo>/
```

```bash
./gradlew :eet:jvmTest                 # testy EET jádra (golden testy proti vzorům FS)
./gradlew :eet:iosSimulatorArm64Test   # totéž na iOS simulátoru
./gradlew :androidApp:installDebug     # Android do připojeného telefonu
open iosApp/iosApp.xcodeproj           # iOS (nastavte Team v Signing)
```

Postup ověření na zařízeních: [docs/09-overovaci-prototypy.md](docs/09-overovaci-prototypy.md).

## Podklady FS a testovací certifikáty

Oficiální dokumenty Finanční správy, testovací certifikáty `.p12` a text zákona patří do `docs/zdroje/`, které jsou **mimo git**. Část dokumentů je označena TLP:AMBER. Veřejně dostupné soubory stáhnete z [eet.gov.cz – Dokumenty ke stažení](https://eet.gov.cz/cs/pro-vyvojare/dokumenty-ke-stazeni). Vzorové podepsané zprávy FS (veřejné) jsou jako golden data v `eet/src/commonMain/.../vzory/FsVzory.kt`.

## Upozornění

Software je poskytován **bez jakékoli záruky** (viz [LICENSE](LICENSE)). **Za správnost a úplnost evidence tržeb odpovídá poplatník**, ne autor aplikace. Aplikace není produktem Finanční správy ČR. Doporučujeme pravidelně kontrolovat evidované tržby ve výpisu v DIS+ (MOJE daně).

Ochrana osobních údajů: [PRIVACY.md](PRIVACY.md) · Hlášení zranitelností: [SECURITY.md](SECURITY.md) · Přispívání: [CONTRIBUTING.md](CONTRIBUTING.md)

## Licence

[Apache License 2.0](LICENSE). Xcode projekt v `iosApp/` vychází ze šablony [Kotlin/KMP-App-Template](https://github.com/Kotlin/KMP-App-Template) (JetBrains, Apache-2.0).

Projekt není produktem Finanční správy ČR a nemá s ní žádnou vazbu.
