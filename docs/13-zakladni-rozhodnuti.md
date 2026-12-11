# 13 – Základní rozhodnutí (ADR, 11. 12. 2026)

Rozhodnuto autorem po konzultaci (body 1–25). Platí pro celý vývoj a mění se jen s doloženým důvodem. Implementace patří do fáze 2 plánu (`12-plan-vyvoje.md`).

| # | Oblast | Rozhodnutí | Poznámky k implementaci |
|---|---|---|---|
| 1 | **Podpisový klíč Android** | **Vlastní keystore** (app signing key je u autora) | Google Play od 2021 vyžaduje Play App Signing. Při registraci aplikace zvolit **„Use existing app signing key“** a nahrát vlastní klíč (nástroj PEPK). Play i APK na GitHubu pak mají **stejný podpis**. Keystore + hesla ve správci hesel, ≥ 2 offline zálohy. **Nikdy do gitu.** V CI jen přes šifrované secrets. Ztráta = konec aktualizací. |
| 2 | **Distribuce** | Android: **Google Play + APK v GitHub Releases**. iOS: **TestFlight → App Store** | Účty: Google Play Console (jednorázově 25 USD), Apple Developer Program (99 USD/rok). F-Droid případně později (vyžaduje reprodukovatelný build). |
| 3 | **Prostředí FS** | **Podle typu buildu:** `debug` = playground, `release` = produkce | Release umí playground jen ve skrytém vývojářském režimu s výrazným označením v UI (pruh „TEST – PLAYGROUND“). Debug má `applicationIdSuffix .debug`, jde nainstalovat vedle release. Prostředí se ukládá k tržbě; tržba z jednoho prostředí se nikdy neodešle do druhého. |
| 4 | **ID aplikace** | **`cz.ok3nko.pokladna`** (Android `applicationId` i iOS `BUNDLE_ID`) | Konečné, po zveřejnění neměnit. |
| 5 | **Architektura UI** | **MVVM:** jedna Activity, jen Compose, ViewModel + `StateFlow`, jednosměrný tok dat | `lifecycle-viewmodel` (KMP). Stav obrazovky = immutable data class; akce = metody ViewModelu; žádná logika v Composable. |
| 6 | **Moduly** | **`eet` + `core` + `shared`** (+ `androidApp`, `iosApp`) | `eet` = EET jádro. `core` = doména a data: SQLDelight, fronta EET, číselná řada, účtenka (model), **bez Compose**, testy na JVM. `shared` = Compose UI, ViewModely, tisk, platformní integrace. |
| 7 | **DI** | **Ručně v doméně, Koin v aplikaci** | `eet` a `core` bez DI frameworku (konstruktory); Koin moduly jen v `shared` (skládání, ViewModely). |
| 8 | **Navigace** | **Navigation Compose** (JetBrains), typově bezpečné trasy | Verzi převzít z aktuální šablony KMP-App-Template. |
| 9 | **Texty** | **Compose Multiplatform resources**, zatím jen čeština | Žádné texty natvrdo v UI kódu. Klíče anglicky (`sale_pay_cash`), hodnoty česky. |
| 10 | **Vzhled** | **Vlastní téma Material 3** | Velká tlačítka (min. 56 dp na hlavní akce), vysoký kontrast pro venkovní světlo, světlý i tmavý režim, ovládání jednou rukou; stejné na Androidu i iOS. |
| 11 | **Logy a pády** | **Kermit + lokální rotační log, bez telemetrie** | Export logu z aplikace (sdílení) pro podporu. Nelogovat heslo `.p12`, klíče ani e-maily zákazníků. Žádná data mimo telefon. |
| 12 | **Migrace DB** | **Migrace `.sqm` od první verze + ověření v CI** | `verifyMigrations` v CI a test upgradu se vzorovou DB předchozí verze. Data tržeb se při aktualizaci nesmí ztratit. |
| 13 | **Kvalita kódu a Git** | **ktlint + detekt v CI, větve + PR do `main`, Conventional Commits** | `main` je vždy zelený; zprávy `feat:`, `fix:`, `docs:`, `refactor:`, `test:`, `chore:`; formátování přes Gradle úlohu (např. Spotless/ktlint), detekt s baseline. |
| 14 | **Verzování** | **SemVer, 0.x do pilotu**; `versionCode` odvozený z verze | `versionCode = MAJOR*10000 + MINOR*100 + PATCH`. Jedno místo pravdy v Gradle, iOS `CFBundleShortVersionString`/`CFBundleVersion` ze stejné hodnoty. 1.0.0 = start pilotu. Tag `vX.Y.Z` = release. |
| 15 | **Repozitář** | **Veřejný hned** (open-source od začátku) | Tajemství jsou mimo git (`docs/zdroje/`, `.p12`, keystore). Před prvním pushem ověřit `git status` a zapnout GitHub secret scanning + push protection. |
| 16 | **Ochrana `main`** | **PR + zelené CI, zákaz force-push a mazání** | Nastavit v GitHub → Settings → Rules. Admin může v nouzi obejít. |
| 17 | **Aktualizace závislostí** | **Renovate** | `.github/renovate.json5`: Gradle version catalog, plán 1× týdně, automerge jen patch při zeleném CI. Skupina Kotlin + Compose MP + KSP + KMP knihovny s nativními klib (Kable, FileKit) se nikdy nemerguje automaticky (klib novějšího Kotlinu nebo CMP rozbije iOS); AGP a Ktor mají vlastní skupiny. |
| 18 | **Evidence práce** | **GitHub Issues + milník pro každou fázi plánu** | Štítky `eet`, `tisk`, `ios`, `android`, `db`, `ui`, `bug`, `docs`. Claude Code přes `gh`. `docs/12` zůstává jako přehled fází. |
| 19 | **Open-source náležitosti** | **SECURITY.md + CONTRIBUTING.md + šablony issue a PR** | SECURITY.md: GitHub private vulnerability reporting. CONTRIBUTING.md: styl, větve, Conventional Commits, testy. Code of Conduct až s komunitou. |
| 20 | **Zásady ochrany osobních údajů** | **`PRIVACY.md` v repozitáři**, odkaz do obchodů na GitHub | Česky + anglicky: data jen v telefonu, žádná telemetrie, komunikace jen se servery FS (EET, CA EET) a s tiskárnou, e-mail zákazníka se neukládá. |
| 21 | **Odpovědnost** | **README i aplikace** (O aplikaci + potvrzení v onboardingu) | Bez záruky; za správnost evidence odpovídá poplatník; nejde o produkt FS; doporučení kontrolovat evidenci v DIS+. |
| 22 | **Testovací zařízení / minimální Android** | **minSdk zvýšen na 31 (Android 12)** místo testování starých verzí | Odpadá oprávnění k poloze pro BLE a starší BLE API. Testuje se na vlastním Androidu 12+ a iPhonu s iOS 16+. (Mění dřívější rozhodnutí minSdk 29.) |
| 23 | **Uchovávání tržeb** | **Bez omezení + roční export** | Po skončení roku připomenout export. Ruční smazání starých let jen po potvrzeném exportu; nepotvrzené tržby nikdy. |
| 24 | **Záloha** | **Nešifrovaná**, verzovaný formát, bez klíče certifikátu | Aplikace při vytvoření zálohy upozorní, že soubor obsahuje obchodní data. Formát s číslem verze – staré zálohy musí jít obnovit. |
| 25 | **Název a ikona** | **Ověřit kolize a navrhnout** (pracovně „Stánková pokladna“) | Před fází 4: kolize v Google Play / App Store a ochranné známky, 3–5 návrhů názvu a vektorová ikona k výběru. |
