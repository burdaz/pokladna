# 49 – Návrh: upozornění obsluze (opakovaná chyba 8, konec certifikátu)

Stav 22. 12. 2026: **v2 schválena autorem 22. 12. 2026** (Q1 A, Q2 A, Q3 A), **v `main`** (#145, odchylky v kap. 12). Navazuje na `26` (D3, D9), `28` (stav fronty), `29` (čas), `44` (výměna certifikátu).

**Rozhodnuto (autor, 22. 12. 2026):** automatická obnova certifikátu přes API CA EET se nedělá.

Cesty: `C/` = `core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/`, `S/` = `shared/src/commonMain/kotlin/cz/ok3nko/pokladna/`, `R/` = `shared/src/commonMain/composeResources/values/`.

## 0. Shrnutí

- **Chyba 8:** detekce, chip, pruh v Prodeji a skrytí „Odeslat nyní“ už existují. Chybí **postup pro obsluhu** (Stav EET, Detail). Jen UI a texty.
- **Certifikát:** vypršení už frontu blokuje a hlásí se červeně, ale v Prodeji bez tlačítka a s obecným textem. **Před vypršením Prodej ani Stav EET neříká nic**, upozorňuje jen obrazovka Certifikát.
- Doplní se jeden zdroj prahů v `core`: **30 dní** žlutě, **7 dní** červeně. Pruh nejde zavřít, prodej neblokuje.
- Bez změny schématu, oprávnění, závislostí, časovače a chování fronty. **Jedno PR.**

## 1. Co už je a co chybí

### 1.1 Opakovaná chyba 8

| Místo | Dnes | Chybí |
|---|---|---|
| `core` | `StavFronty.opakovana8`, `StavEetTrzby.Ceka.opakovana8`: ≥ 5 pokusů s kódem 8, první starší než 24 h (`C/fronta/PrepocetStavu.kt:213-225, 354-363`) | nic |
| Chip | žlutý „Přes 24 h: N“, po 48 h červený „Zásah nutný“ (`S/jadro/ChipFronty.kt:56-65`) | nic |
| Prodej | žlutý pruh „Opakovaná odpověď FS „zkuste později“…“ (`S/prodej/ProdejPruhy.kt:153-155`) | srozumitelný text a akce |
| Stav EET | jen počty; „Odeslat nyní“ zmizí bez vysvětlení (`S/staveet/PravidlaOdeslani.kt:13-17`) | **karta s postupem** (plán `36` kap. 4.3) |
| Detail | příznak se nečte (`S/historie/DetailObsah.kt:411-440`); seznam pokusů už ukazuje čas, kód a ID transakce (`:480-515`) | věta s odkazem na seznam pokusů |
| Historie | filtr Čeká existuje (`Historie(ChipHistorie.CEKA)`) | jen odkaz ze Stavu EET |
| Potvrzení, Uzávěrka, Start, Nastavení | nic zvláštního | nic |
| Oznámení | tržba je zároveň přes 24 h, takže ji kryje `TRZBY_CEKAJI` (`UpozorneniWorker.kt:44`) | nic |

### 1.2 Konec platnosti certifikátu

| Místo | Před koncem | Po konci |
|---|---|---|
| Prodej | **nic** | červený pruh `CERT_NEPOUZITELNY`, obecný text, **bez tlačítka** (`ProdejPruhy.kt:140-142`) |
| Stav EET | **nic** | karta blokace s „Importovat certifikát“: hotovo |
| Chip | nic (ukazuje stav fronty, tak to zůstane) | „Zásah nutný“: hotovo |
| Nastavení, řádek Certifikát | jen „Platnost do …“ (`S/nastaveni/NastaveniObsah.kt:150-161`) | **totéž, bez zvýraznění** |
| Obrazovka Certifikát | „brzy vyprší“ od 21 dní (`S/certifikat/CertifikatViewModel.kt:423-430`) | „vypršel“ |
| Import | `BRZY_KONCI` od 21 dní (`C/konfigurace/SpravaCertifikatuImpl.kt:215, 406-407`) | `Prosly`: odmítnut |
| Potvrzení, Detail, Historie | nic | obecný text blokace: stačí |
| Uzávěrka (`S/uzaverka/UzaverkaSoucty.kt:228`) | nic | obecný text blokace: stačí |
| Uložená uzávěrka (`S/uzaverka/DetailUzaverkyObsah.kt:185`) | – | obecný text; **historický stav, nesmí se měnit** |
| Start | nic; ukazuje jen chyby otevření DB, upozornění sem nepatří | nic |

**Nalezená nesrovnalost:** práh 21 dní je v kódu dvakrát. Obrazovka Certifikát navíc počítá podle hodin telefonu a „vypršel“ hlásí až v `platny_do`, zatímco fronta končí o 10 min dřív podle `tedRef`. Návrh to sjednotí.

## 2. Certifikát

### 2.1 Pásma a zdroj času

Jedna čistá funkce v `core` nad `platny_do` a `ref = Lhuty.tedRef(…)`, tedy se stejným časem jako blokace a import (`29`).

| Pásmo | Podmínka | Zobrazení |
|---|---|---|
| žádné | `platny_do > ref + 30 d` | nic |
| `BRZY` | `ref + 7 d < platny_do ≤ ref + 30 d` | žlutě, datum |
| `VELMI_BRZY` | `ref + 600 s < platny_do ≤ ref + 7 d` | červeně, datum a čas |
| `NEPOUZITELNY` | `platny_do ≤ ref + 600 s` | dosavadní blokace, přesnější text a tlačítko |

Funkci používají dvě místa:
- **`InfoCertifikatu.pasmo`** z `SpravaCertifikatu.aktivni()` → obrazovka Certifikát a Nastavení. Nečekají na přepočet fronty a pásmo vždy patří k zobrazenému certifikátu.
- **`StavFronty.konecCertifikatu`** z přepočtu fronty → Prodej a Stav EET.

Podrobnosti:
- Den = 86 400 s, bez kalendáře a letního času. Hranice patří do přísnějšího pásma. Dnešní import má ostré `<`; sjednotí se na `≤`.
- Texty uvádějí **konec platnosti, ne počet dní**, takže nezastarávají.
- `aktivni()` čte ověřený `dat_prij` ve stejném čtení DB a bere už načtený `stavRady.casFs`. **`nactiJednou()` nevolá** (import ano): zobrazení nemá čekat na trezor a fronta ho také čte jen z paměti.
- Hodiny napřed upozorní dřív (bezpečný směr, čas hlásí vlastní pruh). Hodiny pozadu srovná ověřený čas FS, je-li znám.
- **Časovač se nemění.** Přepočet běží při každé změně tabulek fronty a při každém průchodu, u hranic 30 a 7 dní to stačí. Nečinná otevřená aplikace pásmo změní až s příštím přepočtem. Hranice `platny_do − 600` v časovači zůstává.

### 2.2 Kde, priorita, zavření

- **Prodej:** nový pruh za pruhy fronty a času, před upozorněními z otevření DB. Jedna věta a tlačítko „Vyměnit certifikát“ → obrazovka Certifikát (`naCertifikat` v `PokladnaNavHost`), kde je postup.
- **Stav EET:** týž pruh pod počty.
- **Blokace mají přednost:** při `CERT_NEPOUZITELNY` nebo `CERTIFIKAT_ODMITNUT` (kód 4) se pruh `BRZY`/`VELMI_BRZY` neukáže. Je-li některá z nich hlavní blokací v Prodeji, dostane její pruh tlačítko „Importovat certifikát“ (stávající `cert_import_action`). Karta ve Stavu EET ho má už dnes.
- `NEPOUZITELNY` vždy znamená blokaci `CERT_NEPOUZITELNY`, **opačně to neplatí**: tu způsobí i chybějící certifikát a `platny_od` v budoucnu. Text o konci platnosti se proto ukáže jen při `pasmo == NEPOUZITELNY`, jinak zůstává obecný.
- **Přesný text jen v Prodeji a ve Stavu EET**, předaný nepovinným parametrem. Ostatní volání `textBlokace` a `textBlokaceSPoznamkou` (Potvrzení, Detail, Historie, obě uzávěrky) ho nepředají a ukážou obecný text.
- **Nastavení:** řádek Certifikát změní text a barvu. Chybějící klíč má přednost.
- **Pruh nejde zavřít.** Zmizí aktivací nového certifikátu. Zavírání by potřebovalo ukládat stav a šlo by proti „stálému upozornění“.
- Chybí-li klíč a zároveň končí certifikát, ukážou se oba pruhy. Obě informace platí a vedou na stejnou obrazovku.

### 2.3 Co se děje po vypršení

- **Prodej se technicky neblokuje.** Tržba se uloží jako `CEKA`, ale první pokus se neprovede (R27) a fronta stojí. Nezapíše se ani řádek pokusu.
- `Data` se nemění a podepisuje se až při odeslání. Po aktivaci nového certifikátu fronta čekající tržby odešle sama.
- Jde o překážku na straně poplatníka, ne o výpadek spojení. **Text proto nesmí slibovat 48 hodin a říká „neprodávejte“**, stejně jako návod (`26` D2, `17` kap. 4).
- Oznámení po 24 h bez evidence fungují i v tomto stavu.

## 3. Opakovaná chyba 8

Chování fronty se nemění: tržba má vlastní backoff 1 min až 1 h, ostatní odcházejí.

### 3.1 Postup pro obsluhu

1. **Nezadávat znovu a kvůli této chybě nestornovat.** Tržba je uložená a po nejistém pokusu by nový prodej mohl znamenat dvojí evidenci (`46` kap. 0). Storno je samostatná záporná tržba a FS ji může přijmout i bez původní; evidence by pak byla nižší než skutečnost. Storno patří jen ke skutečnému vrácení peněz.
2. Nechat telefon zapnutý a připojený, aplikace to zkouší sama. „Odeslat nyní“ se záměrně nenabízí.
3. **Otestovat spojení** a opravit případnou chybu v údajích nebo certifikátu. Oprava údajů platí jen pro další tržby, `Data` této se nemění.
4. Když tržba čeká dál, i když test prošel nebo hlásí dočasnou chybu, opsat číslo dokladu a z pokusu s kódem 8 jeho čas a ID a obrátit se na podporu EET. **Úspěšný test nevylučuje chybu dat této tržby:** posílá vlastní zprávu, ne uložená `Data`.

**Je to naléhavé:** FS tržbu nepotvrdila a doslat se má bezodkladně, nejpozději do 48 h. Karta trvá i po 48 h, proto text uvádí obecnou lhůtu a že se odesílá i potom, ne zbývající čas.

**Prodávat jde dál,** dokud se ostatní tržby potvrzují.

**Záměrně neuvádíme:**
- výměnu certifikátu jako řešení – jeho chyba je kód 4, ne 8;
- aktualizaci aplikace jako řešení – uložená `Data` neopraví;
- opravu dat – odložená (`46` kap. 0);
- příslib přijetí nebo dodržení 48 h.

### 3.2 Zobrazení

- **Prodej:** nový text dosavadního pruhu a akce „Co dělat“ → Stav EET. Je-li `opakovana8 ≥ cekajiciPres24h`, jde o tytéž tržby a pruh 24 h se vynechá. **Pruh 48 h zůstává vždy.**
- **Stav EET:** žlutá karta s postupem a tlačítkem „Zobrazit čekající tržby“ → `Historie(ChipHistorie.CEKA)`.
- **Detail:** ke kartě „čeká“ přibude odstavec, který odkáže na pokus s kódem 8 v seznamu pokusů. `Ceka.transactionId` a `kod` se nepoužijí, patří k poslednímu pokusu a ten nemusí mít kód 8. Text o 24/48 h zůstává.
- **Stojí-li odesílání** (`odesilaniStoji()`), pruh, karta ani odstavec se neukážou. Věta „zkouší to sama“ by nebyla pravda. V Prodeji se `opakovana8` nuluje už v `pruhy(v)`, aby kvůli `maDuvod` nevznikl prázdný pruh; pruh 24 h pak zůstává.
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

Nový soubor `R/strings_upozorneni.xml` (kvůli souběžným větvím).

| Klíč | Text |
|---|---|
| `cert_end_soon` (datum) | Certifikát platí jen do %1$s. |
| `cert_end_very_soon` (datum a čas) | Certifikát platí už jen do %1$s. Bez nového se tržby přestanou evidovat. |
| `cert_end_unusable` (datum a čas) | Certifikát už nejde použít, konec platnosti: %1$s. Dokud nenahrajete nový, neprodávejte. Tržby by se uložily, ale NEBYLY by evidované. |
| `cert_end_action` | Vyměnit certifikát |
| `cert_row_soon` (u `VELMI_BRZY` datum a čas) | Vyměňte ho, platí jen do %1$s |
| `cert_row_expired` | Už nejde použít, nahrajte nový |
| `repeated8_strip` | FS opakovaně nezpracovala tržby: %1$d. Nezadávejte je znovu. |
| `repeated8_action` | Co dělat |
| `repeated8_title` | FS tržbu opakovaně nezpracovala |
| `repeated8_text` | Týká se tržeb: %1$d. Finanční správa je zatím nepotvrdila. Jsou uložené a aplikace je zkouší odeslat dál sama, proto tu není tlačítko „Odeslat nyní“. Řešte to ještě dnes, tržba má být zaevidovaná do 48 hodin od prodeje. Odesílá se i potom. |
| `repeated8_steps` | 1. Tržbu nezadávejte znovu a kvůli této chybě ji nestornujte. Storno udělejte, jen když zákazníkovi opravdu vracíte peníze.\n2. Nechte telefon zapnutý a připojený k internetu.\n3. V Nastavení ťukněte na „Otestovat spojení“. Ukáže-li chybu v údajích nebo certifikátu, opravte ji. Oprava údajů platí jen pro další tržby.\n4. Když tržba čeká dál, i když test prošel nebo hlásí dočasnou chybu, opište si z jejího detailu číslo dokladu a u pokusu s kódem 8 čas a ID. Obraťte se na podporu EET: eet.gov.cz/cs/podpora. |
| `repeated8_open` | Zobrazit čekající tržby |
| `repeated8_detail` | Finanční správa tuto tržbu opakovaně nezpracovala a zatím ji nepotvrdila. Aplikace ji zkouší odeslat dál sama. Řešte to ještě dnes, tržba má být zaevidovaná do 48 hodin od prodeje. Odesílá se i potom. Nezadávejte ji znovu a kvůli této chybě ji nestornujte. Postup je ve Stavu EET, čas a ID pro podporu najdete níže u pokusu s kódem 8. |

- **`cert_end_unusable` je celý text blokace** a nahradí `block_certificate_unusable` i `block_note_not_recorded`. Spojení „neprodávejte“ s „Tržba se uloží… Opravte co nejdřív“ by si protiřečilo.
- „Konec platnosti: …“ místo „platil do“: pásmo začíná 10 min před koncem, minulý čas by v nich nebyl pravda. Tvar platí před koncem i po něm.
- `cert_current_soon` („Vytvořte si nový na portálu MOJE daně a nahrajte ho sem“) zůstává jako postup na obrazovce Certifikát pro obě pásma. `cert_current_expired` se ze stejného důvodu změní na „Certifikát už nejde použít. Tržby se do FS neodešlou, dokud nenahrajete platný.“
- `queue_repeated_8` se odstraní.
- Adresa podpory je v aplikaci prostý text bez telefonu a odkazu na článek s číselným ID; ty mohou zastarat, patří na web.

### 5.1 `web/navod.html`

**Certifikát** – řádek 240 nahradit (další text zůstává):

> Certifikát platí zhruba rok. Měsíc před koncem vás aplikace začne upozorňovat v Prodeji, ve Stavu EET a v Nastavení. Doporučujeme vyměnit ho aspoň dva až tři týdny předem.
>
> Nový vytvoříte v [DIS+](https://mojedane.gov.cz/pmd/home/prihlaseni-do-dis) ve Správě pokladních certifikátů EET ([postup Finanční správy](https://podpora.mojedane.gov.cz/cs/seznam-okruhu/elektronicka-evidence-trzeb-2-0/pokladni-certifikaty/jak-vygeneruji-pokladni-certifikat_-2-4771)). Obvykle je hotový do 30 sekund, někdy to trvá déle. Vyplňte při tom e-mail, portál vás na něj upozorní před koncem platnosti a později ho doplnit nejde. Soubor i heslo si uložte dřív, než na portálu potvrdíte převzetí. Potom už je znovu nestáhnete. Bez potvrzení tam zůstanou nejdéle 30 dní.

Do výstrahy (ř. 252) přidat na konec: „Když už certifikát vypršel, vytvořte si nový stejným postupem.“

**Stavy, „Čeká ve frontě“:**
- ř. 164, na konec: „Pokud tam tlačítko není, řiďte se kartou ve Stavu EET.“
- ř. 165 dnes při každém „Zásah nutný“ říká „do vyřešení neprodávejte“. Chip je ale červený i u opakované chyby 8 po 48 h, kdy se prodávat smí. Nově: „Když je ve Stavu EET karta „Blokace“, internetem to není. Řiďte se textem karty a do vyřešení neprodávejte. U karty „FS tržbu opakovaně nezpracovala“ prodávat můžete, dokud se ostatní tržby potvrzují.“ Odmítnutou tržbu řeší vlastní rámeček.

**Potíže** – přidat:

> **„FS tržbu opakovaně nezpracovala“**
> Finanční správa tržbu zatím nepotvrdila. Je uložená a aplikace ji zkouší odeslat dál sama. Řešte to ještě dnes, tržba má být zaevidovaná do 48 hodin od prodeje. Odesílá se i potom. Prodávat můžete dál, dokud se ostatní tržby potvrzují.
> 1. Tržbu nezadávejte znovu a kvůli této chybě ji nestornujte. Storno udělejte, jen když zákazníkovi opravdu vracíte peníze.
> 2. Nechte telefon zapnutý a připojený k internetu.
> 3. V Nastavení ťukněte na „Otestovat spojení“. Ukáže-li chybu v údajích nebo certifikátu, opravte ji. Oprava údajů platí jen pro další tržby.
> 4. Když tržba čeká dál, i když test prošel nebo hlásí dočasnou chybu, opište si z jejího detailu číslo dokladu a u pokusu s kódem 8 čas a ID. Obraťte se na [podporu EET](https://eet.gov.cz/cs/podpora) (953 109 109, Po–Čt 9–17, Pá 9–14). Chybu nahlaste i nám, bez EIČ a čísel dokladů.

Zdroj odkazů: badatel, 22. 12. 2026. U DIS+ je ověřené jen načtení stránky. Trvalost adresy článku FS nezaručuje, před vydáním ji znovu zkontrolovat. Kdy e-mail portálu přijde, nevíme, proto to návod neuvádí. Údaje z EET 1.0 nepoužívat.

## 6. Rozhraní a soubory

```
// C/fronta (veřejné typy)
enum class PasmoCertifikatu { BRZY, VELMI_BRZY, NEPOUZITELNY }   // null = platí déle než 30 dní
data class KonecCertifikatu(val pasmo: PasmoCertifikatu, val platnyDo: Long)
StavFronty.konecCertifikatu: KonecCertifikatu? = null   // null i bez certifikátu a před prvním přepočtem

// C/fronta, čistá funkce; jediné místo prahů
PrahyCertifikatu.BRZY_S = 30 d; VELMI_BRZY_S = 7 d
PrahyCertifikatu.pasmo(platnyDo: Long, ref: Long): PasmoCertifikatu?   // konec přes Lhuty.REZERVA_PLATNOSTI_S

// C/konfigurace
InfoCertifikatu.pasmo: PasmoCertifikatu? = null   // plní aktivni()

// S/jadro, S/prodej
PruhProdeje.Certifikat(konec: KonecCertifikatu)   // jen BRZY a VELMI_BRZY
PruhProdeje.Fronta.konecCertifikatu: KonecCertifikatu? = null   // jen NEPOUZITELNY, pro text
textBlokaceSPoznamkou(b, podpisAutomatPo, konec: KonecCertifikatu? = null)   // null = obecný text
```

- **Enum `PlatnostCertifikatu`** (`CertifikatViewModel.kt:86`) se odstraní i s `platnost(…)` a `BRZY_VYPRSI_S`. `AktivniCertifikat.Je.platnost` nahradí `pasmo: PasmoCertifikatu?`. Dva výčty pro totéž by se znovu rozešly.
- `VarovaniCertifikatu.BRZY_KONCI` se nepřejmenuje, je v triggerech `Udalost.sq`. **Schéma se nemění.**

| Oblast | Soubory |
|---|---|
| `core` | `EetFronta.kt`, nový `PrahyCertifikatu.kt`, `PrepocetStavu.kt`, `SpravaCertifikatu.kt`, `SpravaCertifikatuImpl.kt` |
| Prodej | `PripravenostProdeje.kt`, `ProdejPruhy.kt`; předání dvou akcí přes `ProdejObsah.kt`, `ProdejRoute.kt`, `PokladnaNavHost.kt` |
| Stav EET, Detail | `StavEetObsah.kt`, `StavEetRoute.kt`, `DetailObsah.kt` |
| Certifikát, Nastavení | `CertifikatViewModel.kt`, `CertifikatObsah.kt`, `NastaveniViewModel.kt`, `NastaveniObsah.kt` |
| Texty | nový `strings_upozorneni.xml`, `strings_certifikat.xml` (jeden text), `strings.xml` (jen odebrání klíče), `web/navod.html`, ukázky (`Previews*`) |

**Překryvy se souběžnými sessions:**
- kombinovaná platba: `ProdejObsah.kt`, `ProdejRoute.kt`, `strings.xml` – jen parametry akcí; slučovat až po ní;
- tisk, PDF účtenky a roční mazání: `NastaveniObsah.kt`, `NastaveniViewModel.kt`, `PokladnaNavHost.kt`, případně `DetailObsah.kt`;
- `printing`, `VydanaUctenka`, `Redakce` a `Trzba.sq` se nemění.

## 7. Testy

- **`PrahyCertifikatu` (JVM i iOS):** pro 30 d, 7 d a 600 s vždy −1 s, přesně, +1 s; dávno prošlý.
- **Fronta:** pásmo podle `tedRef` při hodinách pozadu (ověřený čas FS); přepočet po posunu hodin změní pásmo a **nezvýší počet odeslání**; aktivace nového certifikátu pásmo zruší; bez certifikátu `null`.
- **Vztah k blokaci:** `NEPOUZITELNY` ⇒ `CERT_NEPOUZITELNY`; chybějící certifikát a `platny_od` v budoucnu dají blokaci bez pásma `NEPOUZITELNY`, tedy obecný text.
- **`aktivni()`:** pásmo sedí i před prvním přepočtem fronty; nedostupný trezor čtení nezdrží.
- **`pripravenostProdeje`:** pořadí pruhů; pruh `BRZY`/`VELMI_BRZY` skrytý při `CERT_NEPOUZITELNY` (i kvůli `platny_od` v budoucnu) a při `CERTIFIKAT_ODMITNUT`; opakovaná 8 při stojícím odesílání nevytvoří prázdný pruh; sloučení s pruhem 24 h; pruh 48 h vždy.
- **Compose:** cíle tlačítek (Certifikát, Stav EET, Historie s filtrem Čeká); přesný text jen v Prodeji a Stavu EET, v obou uzávěrkách obecný; zkouška nic neukáže.
- **Upravit stávající:** `ImportCertifikatuDoplnekTest.hraniceBrzyKonci` (30 dní, `≤`), `VymenaCertifikatuTest` (zrušený enum). Beze změny projdou `ImportCertifikatuTest.brzyKonci` a `StavFrontyTest.n14CasovacACertifikat`.
- **Ručně na emulátoru:** žlutý, červený a prošlý stav, velké písmo na malém displeji.

**Postup:** jedno PR, koder v `core` a `shared`. Recenze diffu: oponent a `kontrolor-eet`. **`bezpecak` jen při volbě Q2 B:** změna čte `platny_do` z vlastní DB a nesahá na klíče, `.p12`, síť, oprávnění ani data. `CLAUDE.md` ho ale u certifikátů uvádí jako povinného, proto důvod vynechání patří do shrnutí úkolu. iOS testy lokálně.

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
| `13` ř. 26 | komunikace jen se servery EET, bez CA EET |
| `16`, `28` kap. 5.3 | pole `konecCertifikatu` |
| `17` kap. 5 (kód 8) | odkaz na postup v `49` |
| `26` D2 | zmírnění: místo automatické obnovy upozornění 30 a 7 dní předem |
| `26` D3, D9 | D3: postup podle `49`; D9: uzavřeno, nedělá se |
| `31` ř. 141, 1097 | obnova přes API CA EET: nebude |
| `31` ř. 550, 971; `44` ř. 15, 21 | práh 21 dní → 30 dní, zdroj `PrahyCertifikatu` |
| `36` kap. 4.2 bod 9, kap. 4.3 | karta opakované chyby 8 → `49` |
| `42` ř. 37, 67, 96 (B-D3), 108 | aplikace upozorní předem; automatická obnova se nedělá |

## 9. Rozhodnutí autora (22. 12. 2026)

**Q1 A** (30 dní žlutě, 7 dní červeně), **Q2 A** (bez oznámení systému), **Q3 A** (`bezpecak` se vynechá, důvod v PR: změna jen čte `platny_do` z vlastní DB, nesahá na klíče, `.p12`, síť ani oprávnění). Posuzované varianty Q1 a Q2:

**Q1. Od kdy upozorňovat na konec certifikátu?**
- **A (doporučeno): 30 dní žlutě, 7 dní červeně.** I prodejce s jedním trhem za měsíc upozornění nejspíš uvidí aspoň jednou včas.
- B: 21 a 7 dní. Méně rušivé, práh importu se nemění, ale nepravidelný prodejce ho snáz mine.
- C: jen 30 dní bez zesílení. Jednodušší, ale stálý žlutý pruh se snadno přehlédne.

**Q2. Přidat i oznámení systému o konci certifikátu?**
- **A (doporučeno): ne**, důvody v kap. 4.
- B: ano, jednou při 7 dnech, jen Android a PRODUKCE, ve stávajícím kanálu a bez nového oprávnění. Samostatné PR s `bezpecak`.

## 10. Nejistoty

- FS nemá samostatnou stránku k opakované chybě 8. Nevíme, zda takovou tržbu někdy přijme, ani zda ID transakce podpoře pomůže.
- Ruční obnovu vydáním nového certifikátu uvádí FS výslovně (postupy CAEET, s. 4). Úsudkem zůstává jen vydání stejným postupem **po vypršení** starého.
- Právní posouzení tržeb přijatých bez platného certifikátu je sporné (`26` D2). Aplikace i návod proto radí neprodávat.

## 11. Posudky

Oponent (O) a kontrolor EET (K), 22. 12. 2026, bez nálezu [BLOKUJE]. Oponent souhlasí s Q1 A i Q2 A, kontrolor k Q1 A nemá námitky.

| Nález | Vypořádání |
|---|---|
| O1 pásmo pro Certifikát a Nastavení z `aktivni()` | převzato; **odchylka:** `aktivni()` nevolá `nactiJednou()` jako import (kap. 2.1) |
| O2 časovač beze změny | převzato, kap. 2.1, 7 |
| O3 přesný text jen v Prodeji a Stavu EET, uzávěrky | převzato, kap. 1.2, 2.2; doplněna i Historie, používá tentýž text |
| O4, K3, K4 kroky 3 a 4 | převzato, kap. 3.1, 5 |
| O5 kolize názvu | `PrahyCertifikatu`; starý enum se odstraní, kap. 6 |
| O6 blokace neznamená konec platnosti | převzato, kap. 2.2, 7 |
| O7 popisky tlačítek | převzato, kap. 2.2 |
| O8, K9 číslo transakce | převzato, klíč vypuštěn, odkaz na pokus s kódem 8 |
| O9 prázdný pruh | převzato, kap. 3.2, 7 |
| O10 kratší text, sloučení s 24 h | převzato, kap. 3.2, 5 |
| O11 dotčené testy | převzato, ověřeno v kódu |
| K1 naléhavost, K2 storno | převzato, kap. 3.1, 5 |
| K5 „neprodávejte“ | převzato; **odchylka:** „konec platnosti: …“ místo minulého času a bez `block_note_not_recorded` (kap. 5) |
| K6 datum a čas u `VELMI_BRZY` | převzato |
| K7, K8 texty o vydání | převzato, bez „do 24 hodin“ |
| K10 kód 4 | převzato, kap. 2.2 |
| K11 návod | převzato; navíc oprava ř. 165, který by s tím byl v rozporu (kap. 5.1) |
| K12 ruční obnova | převzato, kap. 10 |
| K13 další dokumenty | převzato, kap. 8 |

## 12. Realizace

22. 12. 2026, v `main` jako #145 (squash; commity níže jsou z větve). `core` `fe7716c2`, `shared` `4616b709`, testy `65050d8b`, opravy `d7857fe9`, `12306a73`, návod `92adeed6`, `95cbcecc`, `6ce2b80e`.

Odchylky a doplnění proti kap. 1–8:

- **Compose testy (kap. 7) nejsou:** projekt na ně nemá infrastrukturu a nová závislost se nepřidává. Nahrazuje je ruční průchod na emulátoru (níže).
- **Pruhy v Prodeji nemají tlačítko** (certifikát, blokace certifikátu, opakovaná chyba 8): ťuknutelný je celý pruh se šipkou „›“, popisek akce čte jen čtečka obrazovky. Rozhodnutí autora 22. 12. 2026 po průchodu, při kterém pruh s tlačítkem zakryl na 360 dp košík. Platí místo „tlačítka“ v kap. 2 a 3; pruh certifikátu ve Stavu EET je stejný.
- **Odstavec v Detailu** se ukáže jen při běžící a přepočtené frontě (`odesilaniBezi`), tedy přísněji než `!odesilaniStoji()` z kap. 3.2.
- **`VELMI_BRZY` je červeně i na obrazovce Certifikát.**
- **Chybějící klíč v Nastavení** je červeně.
- **Návod (`web/navod.html`)** má navíc postup k chipu „Odesílání vypnuto“: restartovat telefon (jádro žije po dobu procesu) a do té doby neprodávat. Doplněný je i význam „Zásah nutný“ a chybějící tlačítko „Odeslat nyní“ (liší se od kap. 5.1).
- **`test_err_cert_unusable`** je přesnější („vypršel nebo vyprší do 10 minut“).

**Průchod na emulátoru** (22. 12. 2026, 360 × 800 dp, PLAYGROUND, posunuté hodiny):

- Prodej po zrušení tlačítka, písmo 1,0: žlutý pruh (20 dní předem) má jeden řádek a pod ním zbývá místo, červený (4 dny) je vidět celý, u prošlého je vidět „neprodávejte“ i šipka a zbytek textu po posunutí. Ťuknutí na červený a prošlý pruh otevře Certifikát.
- Prodej, písmo 1,3: z každého pruhu je bez posunutí vidět jen první řádek.
- Prodej, písmo 2,0: nad částkou nezbývá místo na žádný pruh ani košík. Je to starší vlastnost rozvržení, samostatný úkol.
- Šipka je po průchodu posunutá k prvnímu řádku a zvětšená jako v Nastavení (nález oponenta); tato poslední úprava na emulátoru viděná není.
- Stav EET a Nastavení (platný a prošlý certifikát) prošly před zrušením tlačítka.
- **Neověřeno:** opakovaná chyba 8 (pruh, karta, odstavec v Detailu a cíle ťuknutí; playground ji neumí vyvolat, autor to přijal), souběh prošlého certifikátu s chybějícím klíčem, červený stav ve Stavu EET a v Nastavení, čtečka obrazovky.

**Vztah k připomenutí ročního exportu** (`40` kap. 5, #144, doplněno při sloučení s `main`): pruh `VELMI_BRZY` připomenutí skryje, `BRZY` ne. Prošlý certifikát a kód 4 ho skrývají jako blokace.

Známé omezení: Detail může na kartu ve Stavu EET odkázat až o hodinu dřív, než se tam karta objeví.

## 13. Výzva k aktualizaci aplikace (25. 12. 2026)

Rozhodnutí autora 25. 12. 2026: pruh a notifikace. FS může změnit vydavatele certifikátu, kterým podepisuje odpovědi (`37` kap. 6.6). Aplikace pak potvrzení neumí ověřit, tržby správně čekají a pomůže jen její aktualizace. Obsluha to má vědět dřív než z upozornění po 24 h.

**Jen informace.** Klasifikace, brána B-2, fronta, backoff ani schéma DB se nemění. Neověřená odpověď se dál nepřijme a tržba čeká (fail-closed).

### 13.1 Kdy

- Jen PRODUKCE. V PLAYGROUNDU nikdy.
- Poslední **2 potvrzení FS po sobě** skončila `PODPIS_NEOVEREN` s důvodem z certifikátu FS: `VYDAVATEL`, `PLATNOST`, `SUBJEKT` nebo `CERTIFIKAT` (`37` kap. 6). Důvody se mohou lišit. Počítají se i dvě odpovědi k téže tržbě.
- Výpadky spojení a chybové kódy se přeskočí, výzvu nedají ani nezruší. Jiný důvod neověření (např. `DIGEST`, `PODPIS`) řadu přeruší.
- Zmizí po prvním ověřeném potvrzení.
- Zdroj je `pokus_odeslani.text` (`podpis: <důvod>…`, `37` kap. 8.2), takže výzva platí i po restartu. Čte ho `VyzvaAktualizace` při přepočtu fronty → `StavFronty.vyzvaAktualizace`.

### 13.2 Kde

| Místo | Zobrazení |
|---|---|
| Prodej | červený pruh hned za pruhem fronty, ťuknutí otevře Stav EET; prodej neblokuje, nejde zavřít |
| Stav EET | karta s postupem |
| Android | notifikace v kanálu evidence; po startu procesu až s novým neověřeným potvrzením, aby o aktualizaci nežádala právě nainstalovaná nová verze |
| iPhone | místní oznámení `eet-aktualizace-PRODUKCE`; kdy se zadá, platí totéž; v popředí ho systém nezobrazí, proto se zadá ještě jednou při nejbližším odchodu z aplikace |

Texty: `update_*` v `strings_upozorneni.xml`, `notif_update_*` v `strings_pozadi.xml`. Připomenutí ročního exportu se při výzvě neukazuje.

### 13.3 Omezení

- Po aktualizaci výzva trvá do prvního ověřeného potvrzení. Čekající tržba může mít odklad až 1 h, proto postup říká „Odeslat nyní“; uspíší to i nový prodej.
- Smazaná notifikace se může vrátit s dalším neověřeným potvrzením po restartu procesu (na Androidu i při doslání na pozadí, zhruba po hodině).
- S vypnutými oznámeními zbývá jen pruh a karta. Povolí-li je obsluha až potom, notifikace přijde nejdřív po restartu procesu.
- `VYDAVATEL` znamená každý certifikát, který nejde navázat na vestavěného vydavatele; `VYDAVATEL` i `PLATNOST` může způsobit také chyba na straně FS (prošlý certifikát). Aplikace to nerozliší, tržby v obou případech čekají a výzva po nápravě zmizí sama.
- Rozsah důvodů rozšířil autor 25. 12. 2026 o `SUBJEKT` (O, IČ nebo OID politiky) a `CERTIFIKAT` (druh klíče, rozšíření, ale i nečitelný certifikát). Ostatní důvody (např. `ALGORITMUS`, `STRUKTURA`, `PODPIS`) výzvu nedávají; zůstává upozornění po 24 h.

### 13.4 Posudky

`kontrolor-eet`, `bezpecak` a `oponent` nad diffem 25. 12. 2026, bez [BLOKUJE] a [KRITICKÉ]. Převzato: v textu, že se smí prodávat dál, odkud novou verzi vzít a co dělat, když není nebo chybí tlačítko; notifikace až s novým pokusem po restartu; test restartu a notifikace na Androidu.

### 13.5 Ověření

Emulátor API 37 (411 dp, písmo 1,0), PLAYGROUND s dočasně vynucenou výzvou, 25. 12. 2026: pruh v Prodeji (tři řádky, celý čitelný), ťuknutí na Stav EET, karta s postupem na jedné obrazovce, rozbalená notifikace. `NotifikaceAktualizaceTest` prošel tamtéž. Neověřeno: větší písmo, oznámení na skutečném iPhonu, skutečná odpověď FS s jiným vydavatelem. Návod na webu se doplní až s vydáním.
