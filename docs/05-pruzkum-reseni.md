# 05 – Průzkum existujících řešení (open-source a komerční)

Stav k 7. 12. 2026. **[O]** = ověřeno přímo na stránce, v repozitáři nebo v registru (npm, PyPI, Packagist, F-Droid). **[V]** = známe jen z výsledků vyhledávání. Počty hvězd a data commitů pocházejí z GitHubu k datu průzkumu.

Co se nepodařilo prohledat: GitHub API a topic search (rate limit), Codeberg a GitLab API (robots.txt), Maven Central (blokováno), Google Play (nedostupné). Pro Go, Rust, Flutter/Dart ani KMP se žádný klient EET 2.0 nenašel.

## Závěr v jedné větě

**Hotová open-source Android aplikace pro EET 2.0 neexistuje.** Neexistuje ani Android/Kotlin knihovna, která by se dala rovnou použít. Existuje ale řada mladých (0.x) knihoven v TS, PHP, Pythonu, C# a Javě a jeden kvalitní open-source základ pokladny pro stánek ve Flutteru. Žádný projekt zatím není ověřený proti produkci.

---

## A) Open-source pro EET 2.0

| Projekt | Jazyk / licence | Stav | Co umí | Pro Android |
|---|---|---|---|---|
| [landsman/eet-client](https://github.com/landsman/eet-client) **[O]** | Java 8+ s Kotlin API, Apache-2.0 | release v0.4.0, poslední commit 7. 12. 2026 | Podpis WS-Security, odeslání, ověření podpisu odpovědi. Stavy Accepted/Uncertain/Rejected/Verified, `resend()`, storno, obnova certifikátu přes API CA. Bez fronty. Ověřeno na playgroundu. | **Jediný JVM klient, na Androidu ale přímo nepoběží.** Používá JSR-105 (`javax.xml.crypto.dsig`) a `javax.naming.ldap`. Podpis je nutné přepsat. Doménový model a sémantiku resendu lze převzít. Soubor `llms.txt` obsahuje dobrý souhrn pravidel. |
| [finitoapp/eet-client](https://github.com/finitoapp/eet-client) **[O]** | TypeScript, MIT, npm `@finitoapp/eet-client` 0.4.0 | 4 hvězdy, poslední commit 19. 10. 2026 | Vlastní XML, C14N a XMLDSig bez závislostí, parsování PKCS#12, ověření podpisu odpovědi, experimentální obnova certifikátu. | **Export pro React Native/Hermes** (`react-native-quick-crypto`). Dobrá předloha pro přepis c14n do Kotlinu. |
| [saliven/eet-ts](https://github.com/saliven/eet-ts) **[O]** | TypeScript, MIT | 0.1.1, 3. 11. 2026 | Validace, podpis, PEM i P12, vyměnitelný transport i podpisovač (Web Crypto / čistý JS) | Podle README běží v RN/Expo |
| [hospodskej-cz/eet-2-0](https://github.com/hospodskej-cz/eet-2-0) **[O]** | TypeScript (Bun/Node/Deno), MIT | npm `@eet-gateway/*` 0.2.0, 31. 10. 2026 | **Brána:** HTTP API (OpenAPI 3.1), CLI, **SQLite fronta**, doposílání s novým UUID a `prvni_zaslani=false`, hlídání 48 h, idempotence, více pokladen a certifikátů, upozornění na expiraci certifikátu | Neběží na zařízení. **Nejlépe zdokumentovaná logika offline fronty (ADR-003).** Model „tenký klient + server“. |
| [ma-zal/node-eet2](https://github.com/ma-zal/node-eet2) **[O]** | TypeScript, MIT | npm `eet2-core` 0.1.0, 4. 11. 2026 | Podpis, odeslání, `.p12`, **klient CA EET pro automatickou obnovu certifikátu**, Docker podepisovací služba. Frontu záměrně nechává na pokladně (ADR-001). | Vzor obnovy certifikátu |
| [HightowerCZ/Selpo.EET2.0](https://github.com/HightowerCZ/Selpo.EET2.0) **[O]** | C# (.NET Std 2.0 / 4.8.1 / 10), MIT | 24. 11. 2026 | WS-Security, PKCS#12, ověření odpovědi, automatický resend | Teoreticky přes .NET MAUI |
| [archdvx/eetpp](https://github.com/archdvx/eetpp) **[O]** | C++17, LGPL-3.0 | 24. 11. 2026 | OpenSSL + libcurl | Přes NDK, náročné |
| [JakubSilny/eet2-php](https://github.com/JakubSilny/eet2-php) **[O]** | PHP 8.1+, MIT | 26. 9. 2026 | Podpis, playground, `.p12` s legacy RC2. Fronta jen v placené verzi „Pro“. | Server |
| [ondrejnov/eet](https://github.com/ondrejnov/eet) **[O]** | PHP, MIT (107 hvězd z éry 1.0) | 1. 11. 2026, přepsáno na v4.1 | Podpis, odeslání, ověření | Server |
| [krasnyd/eet-client-php](https://github.com/krasnyd/eet-client-php) **[O]** | PHP 8.2+, MIT | 29. 8. 2026 | SOAP v4.1 | Server |
| [GuNNeR42/laravel-eet-module](https://github.com/GuNNeR42/laravel-eet-module) **[O]** | PHP/Laravel, MIT | 6. 12. 2026 | DB model (poplatníci, jednotky, pokladny, certifikáty), auto-resend, `deadline_at`, storna | **Vzor datového modelu** |
| [sloukapetr/eet-laravel-package](https://github.com/sloukapetr/eet-laravel-package) **[O]** | PHP, MIT | 16. 11. 2026 | Odeslání + obnova přes CAEET | Server |
| [gitlab.com/cmelda/eet](https://gitlab.com/cmelda/eet) **[O]** | PHP 8.4+, MIT | 1 commit, 16. 7. 2026 | Podpis + ověření | Server |
| [furstma/eet-client](https://github.com/furstma/eet-client) **[O]** | Python, MIT, PyPI | 18. 11. 2026 | Podpis, odeslání, ověření | Server |
| [ondrejnov/eet-py](https://github.com/ondrejnov/eet-py) **[O]** | Python, MIT | 1. 11. 2026 | Port ondrejnov/eet | Server |
| [cmeldas/cz_eet](https://github.com/cmeldas/cz_eet) **[O]** | Odoo 19 POS modul, LGPL-3 | 13. 9. 2026 | POK k objednávce a na účtenku, PG/produkce pro každou pokladnu | Vzor UX nastavení |
| [novakmi/eetlite](https://github.com/novakmi/eetlite) **[O]** | Groovy, MIT | 16. 9. 2026 | Desktopová ukázka v4, jen online | – |
| [i-am-fatik/eet2-kb](https://github.com/i-am-fatik/eet2-kb) **[O]** | znalostní báze + MCP server | 11. 10. 2026 | Rejstřík oficiální dokumentace v4.1 s citacemi | Pomůcka při vývoji |

**Poznámka k testování:** playground podle `hospodskej-cz` i `landsman` nepřijímá spojení z cloudových CI runnerů (GitHub Actions apod.) **[O]**. Integrační testy je potřeba pouštět z české sítě nebo přes self-hosted runner.

## B) Projekty z éry EET 1.0 a obecné Android/mobilní POS

| Projekt | Licence | Poslední aktivita | Co lze převzít |
|---|---|---|---|
| [l-ra/openeet-android](https://github.com/l-ra/openeet-android) **[O]** | Apache-2.0 | 11/2016, autor označuje za unmaintained | Proof of concept (online + offline registrace, přehled tržeb, v3). Kód je zastaralý, převzít jde jen myšlenku. |
| [l-ra/openeet](https://github.com/l-ra/openeet) (openeet-lite) **[O]** | Apache-2.0 | README 7/2026 | **XMLDSig + WS-Security bez závislostí v 16 kB JAR (Java 7)**, funkční na Androidu. Autor update na v4 neplánuje. **Nejlepší předloha pro vlastní podpis na Androidu.** |
| [todvora/eet-client](https://github.com/todvora/eet-client) **[O]** | MIT | 12/2021 | Java v3 klient, reference |
| [onepiece92/openPOS](https://github.com/onepiece92/openPOS) **[O]** | MIT | 7. 12. 2026, 476 commitů | **Flutter + drift (SQLite), offline-first pokladna pro stánky, trhy a kavárny**, Android i iOS. Bez EET a SPAYD. **Nejlepší open-source základ UI a lokální DB.** |
| [Taler Merchant POS](https://f-droid.org/en/packages/net.taler.merchantpos/) **[O]** | GPL-3.0+ | F-Droid 1.6.6, 10/2026 | Nativní Android POS (Kotlin). Inspirace pro skládání objednávky a QR/NFC. GPL je copyleft. |
| [pospile/EET](https://github.com/pospile/EET), [ubaliringim/android-pos](https://github.com/ubaliringim/android-pos) **[O]** | bez licence | – | Nepoužitelné |
| [hackdaworld/cashreg](https://github.com/hackdaworld/cashreg) **[O]** | GPL-3.0 | 2018 | Cordova, ESC/POS, zastaralé |

## C) QR platba (SPAYD) a potvrzení platby

| Knihovna | Jazyk / licence | Stav | Poznámka |
|---|---|---|---|
| [step-up-labs/spayd-kmp](https://github.com/step-up-labs/spayd-kmp) **[O]** | Kotlin Multiplatform, MIT | 9/2026 | **Doporučeno pro Android.** Generuje SPAYD řetězec, obrázek QR přes ZXing. |
| [step-up-labs/pay-via-bank-app](https://github.com/step-up-labs/pay-via-bank-app) **[O]** | KMP, MIT | 7/2026 | Otevření bankovní aplikace (spíš strana zákazníka) |
| [martiner/spayd](https://github.com/martiner/spayd) `cz.geek:geek-spayd` **[O]** | Java, Apache-2.0 | 10/2026 | Generování PNG je pravděpodobně přes AWT, na Androidu neověřeno |
| [inmite/spayd-sdk](https://github.com/inmite/spayd-sdk), [spayd/spayd-java](https://github.com/spayd/spayd-java) **[O]** | Apache-2.0 | 2015–2016 | Referenční, staré |

**Automatické potvrzení příchozí QR platby:**

- **Fio API** ([API_Bankovnictvi.pdf v1.9](https://www.fio.cz/docs/cz/API_Bankovnictvi.pdf)) **[O]**:
  - REST `…/rest/last/{token}/transactions.{fmt}`;
  - minimální interval dotazu na jeden token je **30 s**;
  - token platí max. 180 dní a jde omezit jen na čtení;
  - typ pohybu „Okamžitá příchozí platba“;
  - Java klient [martiner/fio-java](https://github.com/martiner/fio-java) (BSD).
- **Vzor:** unikátní variabilní symbol pro každý QR, párování pollingem. Token ideálně na serveru, ne v telefonu. Tak to dělá [Ucetio](https://ucetio.cz/pokladna-eet.html) **[O]**.
- Push API nebo webhooky ostatních bank pro okamžité příchozí platby se nenašly. Bez napojení na banku je jediná možnost **ruční potvrzení prodejcem** (vidí notifikaci z bankovní aplikace).
- **Právně:** QR platba provedená na místě se eviduje, převod „z domova“ ne ([iDoklad](https://www.idoklad.cz/eet-2-0), [Comgate](https://help.comgate.eu/docs/eet-2-0)) **[O]**. Okamžik tržby = vydání platebního příkazu zákazníkem (§ 16 odst. 2 zákona 180/2026 Sb., viz 04).

**[naše] Důsledek pro UX:** QR tržbu je nutné evidovat **při vydání příkazu**, ne až po připsání na účet. Prakticky: prodejce potvrdí „zaplaceno“, když zákazník ukáže odeslanou platbu, a tím vznikne tržba. Párování s bankou slouží jen ke kontrole, ne ke spuštění evidence. Výjimkou je případ, kdy připsání přijde okamžitě, ještě na místě.

## D) Komerční a uzavřené aplikace (inspirace)

| Aplikace | Platforma | Cena | Offline | QR | Zajímavé |
|---|---|---|---|---|---|
| **MOJE eet** (FS) [O] | **webová aplikace** [mojeeet.gov.cz](https://www.mojeeet.gov.cz) | zdarma | oficiálně „s připojením k internetu“; rozpracovaný prodej přežije výpadek [V] | ano | max. 2 evidenční jednotky a 4 zaměstnanci; přihlášení Identita občana / Google / Apple / e-mail; katalog, PDF doklad, storna, export. **Přímá konkurence pro malé prodejce.** Pozor na soukromý [mojeeet.online](https://www.mojeeet.online/en) [V]. |
| **eÚčtenka** (Adam & Adam) [O] [euctenka.cz](https://euctenka.cz/) | Android + iOS | 100 Kč/měs bez DPH za IČO | **ano, hromadné doposlání** | **ano, bez terminálu** | **Nejbližší vzor pro stánek.** Režimy Vypnuto / Ověřovací / Ostrý, test spojení, záloha certifikátu do cloudu, ESC/POS přes BT/Wi-Fi/USB/Sunmi, SumUp. |
| **Ucetio Pokladna** [O] [ucetio.cz](https://ucetio.cz/pokladna-eet.html) | PWA | do 31. 1. 2027 zdarma, pak 99 Kč/měs | ano, server dosílá každých 5 min, idempotentní `uid` | **ano + automatické potvrzení přes Fio** | **Podepisuje na serveru** (certifikát šifrovaně na serveru), API `POST /api/v1/sales`, storno = záporná tržba |
| **Dotykačka** [O] [manuál](https://manual.dotykacka.cz/eet.html) | Android (vlastní HW) | EET zdarma ve všech licencích | ano, automatický pokus cca každých 30 min, ruční doposlání, hlídání 48 h | [V] | Certifikát se nahrává vzdáleně, odesílání se samo zapne 1. 1. 2027 |
| **KASA FIK** [O] [blog](https://www.kasafik.cz/web/cs/2026/09/eet-2-0-aktualizace-pro-vsechny-licence/) | nativní Android | EET zdarma v LITE/STANDARD/PREMIUM | „nepotřebuje síť“ [V] | QR na účtence [O] | SoftPOS, certifikát v BackOffice i v pokladně |
| **Fakturoid** [O] | web + mobil | placené tarify | – | – | Evidence faktur placených na místě, nastavení EET OFF |
| **iDoklad** [O] | web + mobil | – | 48 h obecně | – | EET 2.0 „již brzy“ |
| **Money S3 Kasa** [V] | prohlížeč | 2 990 Kč/rok | ano | ? | – |
| **Comgate** [O] | terminály, Comgate Tap | EET modul zdarma | ? | – | ostrý provoz u nich až od 1. 2. 2027 |
| Storyous, Teya, AndaPOS, Pokladna EET 2.0, Faktigo, Pohoda/mPohoda [V] | | | | | neověřeno |

Pojmy „DokladBot“ a „Pokladna v mobilu“ jako produkt se nenašly. DokladBot ale provozuje web eet-2-0.cz a nabízí „evidence tržeb zdarma“ (viz patička webu).

---

## Co z toho plyne pro náš projekt

1. **Protokolová vrstva** pro Android neexistuje, napíšeme ji. Předlohy: `openeet-lite` (podpis bez závislostí, Apache-2.0), `finitoapp/eet-client` (c14n v4.1, MIT), `landsman/eet-client` (API a sémantika, Apache-2.0). Golden testy z vzorových zpráv FS.
2. **Fronta a doposlání:** pravidla podle metodiky FS + ADR-003 `hospodskej-cz` + `llms.txt` z `landsman`.
3. **UI a lokální DB:** buď nativní Kotlin/Compose + Room (vlastní), nebo fork `openPOS` (Flutter + drift, MIT). V druhém případě by se EET vrstva psala v Dartu nebo jako platform channel do Kotlinu.
4. **QR:** `spayd-kmp` + ZXing. Potvrzení ručně, volitelně přes Fio API (lépe přes server).
5. **Konkurence:** MOJE eet je zdarma a pro malé prodejce dostačující. Naše přidaná hodnota musí být v **offline odolnosti, rychlosti a nativním UX** (a v otevřenosti).
