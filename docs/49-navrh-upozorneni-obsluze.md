# 49 – Návrh: upozornění obsluze (opakovaná chyba 8, konec certifikátu)

Stav 22. 12. 2026: **návrh ke schválení**. Větev `feat/upozorneni-obsluze`. Navazuje na `26` (D3, D9), `28` (stav fronty), `29` (čas), `44` (výměna certifikátu).

**Rozhodnuto (autor, 22. 12. 2026):** automatická obnova certifikátu přes API CA EET se nedělá.

Cesty: `C/` = `core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/`, `S/` = `shared/src/commonMain/kotlin/cz/ok3nko/pokladna/`, `R/` = `shared/src/commonMain/composeResources/values/`.

## 0. Shrnutí

- **Chyba 8:** detekce, chip, pruh v Prodeji a skrytí „Odeslat nyní“ už existují. Chybí **postup pro obsluhu** (Stav EET, Detail). Jen UI a texty.
- **Certifikát:** vypršení už frontu blokuje a hlásí se červeně, ale v Prodeji bez tlačítka a s obecným textem. **Před vypršením Prodej ani Stav EET neříká nic**, upozorňuje jen obrazovka Certifikát.
- Doplní se jeden zdroj prahů v `core`: **30 dní** žlutě, **7 dní** červeně. Pruh nejde zavřít, prodej neblokuje.
- Bez změny schématu, oprávnění, závislostí a chování fronty. **Jedno PR.**

## 1. Co už je a co chybí

### 1.1 Opakovaná chyba 8

| Místo | Dnes | Chybí |
|---|---|---|
| `core` | `StavFronty.opakovana8`, `StavEetTrzby.Ceka.opakovana8` a `transactionId`: ≥ 5 pokusů s kódem 8, první starší než 24 h (`C/fronta/PrepocetStavu.kt:213-225, 354-363`) | nic |
| Chip | žlutý „Přes 24 h: N“ (`S/jadro/ChipFronty.kt:57-64`) | nic |
| Prodej | žlutý pruh „Opakovaná odpověď FS „zkuste později“…“ (`S/prodej/ProdejPruhy.kt:153-155`) | srozumitelný text a akce |
| Stav EET | jen počty; „Odeslat nyní“ zmizí bez vysvětlení (`S/staveet/PravidlaOdeslani.kt:13-17`) | **karta s postupem** (plán `36` kap. 4.3) |
| Detail | příznak se nečte; číslo transakce jen v seznamu pokusů (`S/historie/DetailObsah.kt:411-440, 501-511`) | věta a číslo transakce v kartě |
| Historie | filtr Čeká existuje (`Historie(ChipHistorie.CEKA)`) | jen odkaz ze Stavu EET |
| Potvrzení, Start, Nastavení | nic | nic (na Potvrzení nemůže být tržba starší 24 h) |
| Oznámení | tržba je zároveň přes 24 h, takže ji kryje `TRZBY_CEKAJI` (`UpozorneniWorker.kt:44`) | nic |

### 1.2 Konec platnosti certifikátu

| Místo | Před koncem | Po konci |
|---|---|---|
| Prodej | **nic** | červený pruh `CERT_NEPOUZITELNY`, obecný text, **bez tlačítka** (`ProdejPruhy.kt:140-142`) |
| Stav EET | **nic** | karta blokace s „Importovat certifikát“: hotovo |
| Chip | nic (ukazuje stav fronty, tak to zůstane) | „Zásah nutný“: hotovo |
| Nastavení, řádek Certifikát | jen „Platnost do …“ (`S/nastaveni/NastaveniObsah.kt:150-161`) | **totéž, bez zvýraznění** |
| Obrazovka Certifikát | „brzy vyprší“ od 21 dní (`S/certifikat/CertifikatViewModel.kt:423-430`) | „vypršel“ |
| Import | `BRZY_KONCI` od 21 dní (`C/konfigurace/SpravaCertifikatuImpl.kt:406-407`) | `Prosly`: odmítnut |
| Potvrzení, Detail | nic | řádek blokace: hotovo |
| Start | nic; ukazuje jen chyby otevření DB, upozornění sem nepatří | nic |

**Nalezená nesrovnalost:** práh 21 dní je v kódu dvakrát. Obrazovka Certifikát navíc počítá podle hodin telefonu a „vypršel“ hlásí až v `platny_do`, zatímco fronta končí o 10 min dřív podle `tedRef`. Návrh to sjednotí.

## 2. Certifikát

### 2.1 Pásma a zdroj času

Počítá `core` v přepočtu stavu fronty z `platny_do` aktivního certifikátu a `ref = Lhuty.tedRef(…)`, tedy ze stejného času jako blokace (`29`).

| Pásmo | Podmínka | Zobrazení |
|---|---|---|
| žádné | `platny_do > ref + 30 d` | nic |
| `BRZY` | `ref + 7 d < platny_do ≤ ref + 30 d` | žlutý pruh |
| `VELMI_BRZY` | `ref + 600 s < platny_do ≤ ref + 7 d` | červený pruh |
| `NEPOUZITELNY` | `platny_do ≤ ref + 600 s` | dosavadní blokace, přesnější text a tlačítko |

- Den = 86 400 s, bez kalendáře a letního času. Hranice patří do přísnějšího pásma. Dnešní import má ostré `<`; sjednotí se na `≤`, jinak by přepočet naplánovaný přesně na hranici pásmo nezměnil.
- Texty uvádějí **datum konce, ne počet dní**, takže nezastarávají.
- Telefon s hodinami napřed upozorní dřív (bezpečný směr, čas hlásí vlastní pruh). Hodiny pozadu srovná ověřený čas FS, je-li znám.
- `probuzeni()` dostane i hranice −30 d a −7 d. Jen přepočítají stav, nic neodesílají.

### 2.2 Kde, priorita, zavření

- **Prodej:** nový pruh za pruhy fronty a času, před upozorněními z otevření DB. Akce „Vyměnit certifikát“ vede na obrazovku Certifikát (`naCertifikat` v `PokladnaNavHost`). U blokace `CERT_NEPOUZITELNY` se pruh neopakuje, jen dostane totéž tlačítko.
- **Stav EET:** týž pruh pod počty. Blokační karta beze změny, jen s přesnějším textem.
- **Nastavení:** řádek Certifikát změní text a barvu. Chybějící klíč má přednost.
- **Obrazovka Certifikát:** pásmo převezme ze `StavFronty`, vlastní výpočet a konstanta zmizí.
- **Pruh nejde zavřít.** Zmizí aktivací nového certifikátu. Zavírání by potřebovalo ukládat stav a šlo by proti „stálému upozornění“.
- Chybí-li klíč a zároveň končí certifikát, ukážou se oba pruhy. Obě informace platí a vedou na stejnou obrazovku.

### 2.3 Co se děje po vypršení

- **Prodej běží dál.** Tržba se uloží jako `CEKA`, ale první pokus se neprovede (R27) a fronta stojí. Nezapíše se ani řádek pokusu.
- `Data` se nemění a podepisuje se až při odeslání. Po aktivaci nového certifikátu fronta čekající tržby odešle sama.
- Jde o překážku na straně poplatníka, ne o výpadek spojení. **Text proto nesmí slibovat 48 hodin**; návod už správně říká, že se lhůta nevztahuje a že se nemá prodávat (`26` D2, `17` kap. 4).
- Oznámení po 24 h bez evidence fungují i v tomto stavu.

## 3. Opakovaná chyba 8

Chování fronty se nemění: tržba má vlastní backoff 1 min až 1 h, ostatní odcházejí.

### 3.1 Postup pro obsluhu

1. **Nic nezadávat znovu a nestornovat.** Tržba je uložená a po nejistém pokusu by nový prodej mohl znamenat dvojí evidenci (`46` kap. 0).
2. Nechat telefon zapnutý a připojený, aplikace to zkouší sama. „Odeslat nyní“ se záměrně nenabízí.
3. V Nastavení **Otestovat spojení**. Ukáže-li chybu v údajích nebo certifikátu, opravit ji.
4. Když test projde a tržba dál čeká, opsat z detailu číslo dokladu, kód, číslo transakce a čas a obrátit se na podporu EET.

**Záměrně neuvádíme:**
- výměnu certifikátu – jeho chyba je kód 4, ne 8;
- aktualizaci aplikace jako řešení – uložená `Data` se nemění, takže tuto tržbu neopraví;
- opravu dat – odložená (`46` kap. 0);
- příslib přijetí nebo dodržení 48 h.

### 3.2 Zobrazení

- **Prodej:** nový text dosavadního pruhu a akce „Co dělat“ → Stav EET. Pořadí pruhů beze změny.
- **Stav EET:** karta (žlutá) s postupem a tlačítkem „Zobrazit čekající tržby“ → `Historie(ChipHistorie.CEKA)`.
- **Detail:** k dosavadní kartě „čeká“ přibude odstavec a číslo transakce, je-li známé. Text o 24/48 h zůstává.
- **Stojí-li odesílání** (blokace nebo neaktivní fronta), pruh ani karta se neukážou a v Detailu má přednost blokace. Věta „zkouší to sama“ by nebyla pravda.
- Nejde zavřít, zmizí s přijetím tržby.

## 4. Oznámení systému a zvláštní režimy

**Oznámení o konci certifikátu: doporučeno nepřidávat.**
- Kdo aplikaci otevře, vidí pruh každý prodejní den po celý měsíc. Kdo ji neotevře, neprodává a tržby mu nevznikají.
- Nový certifikát jde obvykle vydat do 30 s, takže i sezónní prodejce to po otevření aplikace vyřeší na místě.
- Čekající tržby po vypršení už po 24 h oznámení vyvolají.
- Cena přidání: nový důvod (mění výpočet ID v `NotifikaceEvidence`), další plánovaná práce a její rušení při výměně, texty žádosti o povolení; na iOS by nefungovalo.

| Režim | Chování |
|---|---|
| Zkušební (`45`) | nic: `ZkusebniFronta` vrací výchozí `StavFronty`; pruhy s akcí hlídá i `LocalZkusebni` |
| Playground | stejně jako PRODUKCE |
| iOS | totéž uvnitř aplikace, jen společný kód |

## 5. Texty

Nový soubor `R/strings_upozorneni.xml` (kvůli souběžným větvím). `%1$s` u certifikátu je datum, u `cert_end_unusable` datum a čas.

| Klíč | Text |
|---|---|
| `cert_end_soon` | Certifikát platí jen do %1$s. Vytvořte si nový na portálu MOJE daně a nahrajte ho do aplikace. |
| `cert_end_very_soon` | Certifikát platí už jen do %1$s. Bez nového se tržby přestanou evidovat. Vyměňte ho co nejdřív. |
| `cert_end_unusable` | Certifikát už nejde použít, platí jen do %1$s. |
| `cert_end_action` | Vyměnit certifikát |
| `cert_row_soon` | Vyměňte ho, platí jen do %1$s |
| `cert_row_expired` | Už nejde použít, nahrajte nový |
| `repeated8_strip` | FS opakovaně nezpracovala tržby: %1$d. Nezadávejte je znovu. |
| `repeated8_action` | Co dělat |
| `repeated8_title` | FS tržbu opakovaně nezpracovala |
| `repeated8_text` | Týká se tržeb: %1$d. Jsou uložené a aplikace je zkouší odeslat dál sama, proto tu není tlačítko „Odeslat nyní“. |
| `repeated8_steps` | 1. Tržbu nezadávejte znovu ani nestornujte.\n2. Nechte telefon zapnutý a připojený k internetu.\n3. V Nastavení ťukněte na „Otestovat spojení“. Ukáže-li chybu, opravte ji.\n4. Když test projde a tržba dál čeká, opište si z jejího detailu číslo dokladu, kód chyby, číslo transakce a čas a obraťte se na podporu EET: eet.gov.cz/cs/podpora. |
| `repeated8_open` | Zobrazit čekající tržby |
| `repeated8_detail` | FS tuto tržbu opakovaně nezpracovala. Aplikace ji zkouší odeslat dál. Nezadávejte ji znovu ani nestornujte, postup je ve Stavu EET. |
| `repeated8_transaction` | Číslo transakce: %1$s |

- `cert_end_unusable` se použije místo `block_certificate_unusable`, když je důvodem konec platnosti. Následuje dosavadní `block_note_not_recorded` („Tržba se uloží, ale NEBUDE evidována…“). Věta platí i v posledních 10 minutách. Obecný text zůstává pro chybějící a ještě neplatný certifikát.
- `cert_current_soon` a `cert_current_expired` zůstávají. `queue_repeated_8` se odstraní.
- Adresa podpory je v aplikaci prostý text bez telefonu a odkazu na článek s číselným ID; ty mohou zastarat, patří na web.

### 5.1 `web/navod.html`

Řádek 240 nahradit (další text a výstraha zůstávají):

> Certifikát platí zhruba rok. Měsíc před koncem vás aplikace začne upozorňovat v Prodeji, ve Stavu EET a v Nastavení. Doporučujeme vyměnit ho aspoň dva až tři týdny předem.
>
> Nový vytvoříte v [DIS+](https://mojedane.gov.cz/pmd/home/prihlaseni-do-dis): Evidence tržeb → Pokladní certifikáty → Vytvořit nový certifikát ([postup Finanční správy](https://podpora.mojedane.gov.cz/cs/seznam-okruhu/elektronicka-evidence-trzeb-2-0/pokladni-certifikaty/jak-vygeneruji-pokladni-certifikat_-2-4771)). Obvykle je hotový do 30 sekund, nejpozději do 24 hodin. Soubor i heslo si uložte hned, stáhnout je jde nejdéle 30 dní. Když při vytvoření vyplníte e-mail, portál vás na konec platnosti upozorní. Později ho doplnit nejde.

Do výstrahy (ř. 252) přidat na konec: „Když už certifikát vypršel, vytvořte si nový stejným postupem.“

Do `#potize` přidat:

> **„FS tržbu opakovaně nezpracovala“**
> Tržba je uložená a aplikace ji zkouší odeslat dál. Nezadávejte ji znovu a nestornujte. Nechte telefon připojený a v Nastavení ťukněte na „Otestovat spojení“. Ukáže-li chybu, opravte ji. Když test projde a tržba dál čeká, opište si z jejího detailu číslo dokladu, kód chyby, číslo transakce a čas a obraťte se na [podporu EET](https://eet.gov.cz/cs/podpora) (953 109 109, Po–Čt 9–17, Pá 9–14). Chybu nahlaste i nám, bez EIČ a čísel dokladů.

Zdroj odkazů a lhůt: badatel, 22. 12. 2026. U DIS+ je ověřené jen načtení stránky. Trvalost adresy článku FS nezaručuje, před vydáním ji znovu zkontrolovat. Kdy e-mail portálu přijde, nevíme, proto to návod neuvádí. Údaje z EET 1.0 nepoužívat.

## 6. Rozhraní a soubory

```
// C/fronta (veřejné typy)
enum class PasmoCertifikatu { BRZY, VELMI_BRZY, NEPOUZITELNY }
data class KonecCertifikatu(val pasmo: PasmoCertifikatu, val platnyDo: Long)
StavFronty.konecCertifikatu: KonecCertifikatu? = null   // null = nic, žádný certifikát, nebo nespočítáno

// C/fronta, čistá funkce; jediné místo prahů
PlatnostCertifikatu.BRZY_S = 30 d; VELMI_BRZY_S = 7 d
PlatnostCertifikatu.pasmo(platnyDo: Long, ref: Long): PasmoCertifikatu?   // konec přes Lhuty.REZERVA_PLATNOSTI_S
PlatnostCertifikatu.dalsiHranice(platnyDo: Long, ref: Long): Long?        // pro probuzeni()

// S/jadro
PruhProdeje.Certifikat(konec: KonecCertifikatu)   // jen BRZY a VELMI_BRZY
PruhProdeje.Fronta + konecCertifikatu             // text blokace
```

| Oblast | Soubory |
|---|---|
| `core` | `EetFronta.kt` (pole), nový `PlatnostCertifikatu.kt`, `PrepocetStavu.kt`, `SpravaCertifikatuImpl.kt` (práh z jednoho místa) |
| Prodej | `PripravenostProdeje.kt`, `ProdejPruhy.kt`; předání dvou akcí přes `ProdejObsah.kt`, `ProdejRoute.kt`, `PokladnaNavHost.kt` |
| Stav EET, Detail | `StavEetObsah.kt`, `StavEetRoute.kt`, `DetailObsah.kt` |
| Certifikát, Nastavení | `CertifikatViewModel.kt`, `CertifikatObsah.kt`, `NastaveniViewModel.kt`, `NastaveniObsah.kt` |
| Texty | nový `strings_upozorneni.xml`, `strings.xml` (jen odebrání klíče), `web/navod.html`, ukázky (`Previews*`) |

- `VarovaniCertifikatu.BRZY_KONCI` se nepřejmenuje, je v triggerech `Udalost.sq`. **Schéma se nemění.**
- Obrazovka Certifikát použije `konecCertifikatu`, jen když se jeho `platnyDo` shoduje se zobrazeným certifikátem (krátký souběh po aktivaci).

**Překryvy se souběžnými sessions:**
- kombinovaná platba: `ProdejObsah.kt`, `ProdejRoute.kt`, `strings.xml` – jen parametry akcí; slučovat až po ní;
- tisk, PDF účtenky a roční mazání: `NastaveniObsah.kt`, `NastaveniViewModel.kt`, `PokladnaNavHost.kt`, případně `DetailObsah.kt`;
- `printing`, `VydanaUctenka`, `Redakce` a `Trzba.sq` se nemění.

## 7. Testy

- **`PlatnostCertifikatu` (JVM i iOS):** pro 30 d, 7 d a 600 s vždy hranice −1 s, přesně, +1 s; dávno prošlý; `dalsiHranice` v každém pásmu a po konci `null`.
- **Fronta:** pásmo podle `tedRef` při hodinách pozadu (ověřený čas FS); časovač přejde přes hranici bez vnějšího podnětu a nic neodešle; aktivace nového certifikátu pásmo zruší; bez certifikátu `null`; `NEPOUZITELNY` ⇔ blokace `CERT_NEPOUZITELNY` u platného `platny_od`.
- **Upravit stávající:** `StavFrontyTest.n14CasovacACertifikat` (probuzení nově na −30 d), hranice v `ImportCertifikatuTest` a `ImportCertifikatuDoplnekTest`, `VymenaCertifikatuTest`.
- **Pravidla UI:** pořadí pruhů; při blokaci žádný druhý pruh certifikátu; opakovaná 8 skrytá, když odesílání stojí; po 48 h obě informace.
- **Compose:** tlačítka vedou na Certifikát, Stav EET a Historii s filtrem Čeká; Detail s číslem transakce i bez něj; zkouška nic neukáže.
- **Ručně na emulátoru:** žlutý, červený a prošlý stav, velké písmo na malém displeji.

**Postup:** jedno PR, koder v `core` a `shared`. Recenze: oponent, `bezpecak` (oblast certifikátu), `kontrolor-eet` (texty o 48 h a chybě 8). iOS testy lokálně.

## 8. Změny ostatních dokumentů (až s realizací)

| Dokument | Změna |
|---|---|
| `00` | řádek `49`; u zjištění 6 a rozporů 4 a 5 poznámka, že automatická obnova se nedělá |
| `02` kap. 2.7 | „FS doporučuje 2–3 týdny předem“ platí jen pro **automatizovanou obnovu**; pro ruční výměnu je to naše doporučení |
| `02` kap. 3.6 | plán automatické obnovy označit jako nerealizovaný (popis API ponechat) |
| `06` ř. 58 | obnova přes API ve v1.x: vyřadit |
| `12` ř. 116 | upozornění u opakované chyby 8 → `49` |
| `12` ř. 131 | nově „Upozornění na konec platnosti certifikátu (`49`)“; automatická obnova vyřazena, autor 22. 12. 2026 |
| `12` ř. 135 | ověření obnovy na serveru CA EET: vyřadit |
| `16`, `28` kap. 5.3, 7.4 | pole `konecCertifikatu`, hranice časovače |
| `26` D3, D9 | D3: postup podle `49`; D9: uzavřeno, nedělá se |
| `31`, `44` ř. 15, 21 | práh 21 dní → 30 dní, zdroj `PlatnostCertifikatu` |
| `36` kap. 4.2 bod 9, kap. 4.3 | karta opakované chyby 8 → `49` |
| `42` B-D3 | automatická obnova: nedělá se |

## 9. Rozhodnutí pro autora

**Q1. Od kdy upozorňovat na konec certifikátu?**
- **A (doporučeno): 30 dní žlutě, 7 dní červeně.** I prodejce s jedním trhem za měsíc upozornění nejspíš uvidí aspoň jednou včas.
- B: 21 a 7 dní. Méně rušivé, práh importu se nemění, ale nepravidelný prodejce ho snáz mine.
- C: jen 30 dní bez zesílení. Jednodušší, ale stálý žlutý pruh se snadno přehlédne.

**Q2. Přidat i oznámení systému o konci certifikátu?**
- **A (doporučeno): ne**, důvody v kap. 4.
- B: ano, jednou při 7 dnech, jen Android a PRODUKCE, ve stávajícím kanálu a bez nového oprávnění. Samostatné PR.

## 10. Nejistoty

- FS nemá samostatnou stránku k opakované chybě 8. Nevíme, zda takovou tržbu někdy přijme, ani zda číslo transakce podpoře pomůže.
- Že jde nový certifikát vydat za platnosti starého a že starý není nutné zneplatnit, je odvozeno z povoleného souběhu certifikátů (`02` kap. 2.3). FS to výslovně neříká. Stejně tak je úsudkem vydání po vypršení stejným postupem.
- Právní posouzení tržeb přijatých bez platného certifikátu je sporné (`26` D2). Návod proto dál radí neprodávat.
