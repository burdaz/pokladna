# 04 – Zákon č. 180/2026 Sb., o evidenci tržeb (ZoET): rozbor pro stánkovou Android pokladnu

Podklad pro open-source Android pokladnu pro stánkový prodej (hotovost + okamžitá QR platba na místě, offline fronta
s dosynchronizací). Stav k 7. 12. 2026.

**Zdroj:** úplný text zákona stažený ze zakonyprolidi.cz, soubor
`zdroje/legislativa/zakon_180_2026_Sb_zakonyprolidi.txt`, znění „Aktuální znění 08.10.2026 – 31.12.2026 (verze 1)“.
Rozbor pokrývá celý text zákona, tedy § 1–36 včetně novel jiných zákonů. Navigační balast webu je vynechán.

**Značení:**

- „§ X odst. Y“ bez dalšího označení odkazuje na část první zákona 180/2026 Sb. (ZoET).
- Doslovné citace jsou v uvozovkách nebo v blocích citace.
- **„zákon neupravuje“** znamená, že text zákona danou věc vůbec neobsahuje.
- **[náš výklad]** označuje naše závěry a doporučení. Nejde o text zákona.
- **[mimo text]** označuje informaci, která v tomto zákoně není (jiný předpis, obecná znalost). Je nutné ji ověřit.
- Odkazy na podklady FS přebírají zkratky ze souboru 03: [P s.N] je prezentace ze semináře, [PP str. N] metodika
  položek.

---

## 1. Základní údaje

| Údaj | Hodnota |
|---|---|
| Číslo a název | **Zákon č. 180/2026 Sb., o evidenci tržeb a o změně některých dalších zákonů** |
| Datum přijetí | zákon „ze dne 9. září 2026“ |
| Podpisy | Okamura v. r., Pavel v. r., Babiš v. r. |
| Platnost (vyhlášení) | 7. 10. 2026 (dle zakonyprolidi.cz) |
| Obecná účinnost | **1. 1. 2027** (§ 36) |
| Předsunutá účinnost | § 14, 15, 18, 21, 23, 25 a 26 „dnem následujícím po dni jeho vyhlášení“ (§ 36), tj. **8. 10. 2026**. Podle § 14, 15 a 18 se však postupuje „nejdříve od 1. listopadu 2026“ (§ 29). |
| Prováděcí předpisy | Zákon nezmocňuje k vydání vyhlášky ani nařízení. Technické detaily určuje a zveřejňuje **správce daně** (§ 14 odst. 3, § 16 odst. 5). |

### 1.1 Struktura

**ČÁST PRVNÍ – EVIDENCE TRŽEB (§ 1–29)**

- Hlava I – Úvodní ustanovení (§ 1 předmět úpravy).
- Hlava II – Vymezení evidence tržeb:
  - Díl 1 – Subjekt a předmět (§ 2 subjekt a předmět, § 3 evidenční jednotka);
  - Díl 2 – Evidovaná tržba (§ 4 vymezení, § 5 formální náležitosti, § 6 kontaktní platba, § 7 rozhodný příjem,
    § 8 storno a opravy, § 9 nepřímé zastoupení, § 10 pověření);
  - Díl 3 – Tržby vyloučené z evidence (§ 11 osobní vynětí, § 12 věcné vynětí, § 13 další vynětí);
  - Díl 4 – Evidenční povinnost (§ 14 certifikát, § 15 údaje o evidenčních jednotkách, § 16 obsah evidenční
    povinnosti, § 17 rozsah zasílaných údajů, § 18 EIČ, § 19 doba odezvy, § 20 postup při překročení mezní doby
    odezvy);
  - Díl 5 – Působnost (§ 21 výkon působnosti, § 22 informační povinnost správce daně).
- Hlava III – Přestupky (§ 23, § 24, § 25 příslušnost).
- Hlava IV – Společná ustanovení (§ 26 vztah k daňovému řádu, § 27 spolupráce orgánů, § 28 vztah k cizímu právu,
  § 29 přechodné ustanovení).

**ČÁST DRUHÁ – změna zákona č. 586/1992 Sb., o daních z příjmů (ZDP) (§ 30, přechodná ustanovení § 31)**

Pro EET jsou podstatné tyto změny:

- nový **§ 2b „Poplatník přihlášený k přirážce zprošťující povinnosti evidovat tržby“**, tzv. „EET OFF“;
- **přirážka 1 400 Kč** (§ 38lk odst. 8);
- oznámení o přihlášení a odhlášení (§ 38ldaa, § 38ldc);
- **sleva na evidenci tržeb 5 000 Kč** (§ 35be).

Mimo EET novela mění také:

- nové osvobození spropitného zaměstnanců ve stravovacích službách (§ 6 odst. 9 písm. g);
- slevu na studenta (§ 35bc) a slevu za umístění dítěte (§ 35bd);
- benefity zaměstnanců (§ 6 odst. 9 písm. d, příloha č. 4);
- limity v § 38g.

**ČÁST TŘETÍ – změna zákona č. 235/2004 Sb., o DPH (§ 32, přechodná ustanovení § 33)**

S EET nesouvisí. Mění:

- opravu základu daně u nedobytných pohledávek (§ 46);
- režim „vybraných osobních automobilů“ (§ 72, zrušení § 77a);
- lhůty v § 62, § 74b a § 82;
- **položku 56 přílohy č. 2** (stravovací služby): slova „nápojů jiných než pitné vody a vybraných“ se nahrazují
  slovem „alkoholických“. Definice pitné vody a vybraných nápojů se přesouvají do přílohy č. 3.
  [náš výklad: může ovlivnit sazbu DPH u občerstvení ve stánku. Výsledné znění položky 56 v tomto textu není,
  nutno ověřit v konsolidovaném ZDPH. Pro EET to nemá význam, protože zpráva údaje o DPH neobsahuje.]

**ČÁST ČTVRTÁ – změna zákona č. 456/2011 Sb., o Finanční správě ČR (§ 34)**

- nový § 12b (změna místní příslušnosti);
- v § 13d odst. 1 se doplňují slova „podle zákona upravujícího evidenci tržeb“;
- v § 18a odst. 1 nové písm. b) „od daňového subjektu při plnění jeho povinností při evidenci tržeb“.

Obsah těchto paragrafů zákona o FS v textu není, je tu jen novelizační věta.

**ČÁST PÁTÁ – změna zákona č. 17/2012 Sb., o Celní správě ČR (§ 35)**

- v § 11e odst. 1 se doplňuje písm. g) „evidenci tržeb“;
- drobná změna v § 38 odst. 2.

**ČÁST ŠESTÁ – účinnost (§ 36)**

### 1.2 Vztah k EET 1.0

Zákon č. 112/2016 Sb. se v textu zmiňuje jen jednou, v přechodném ustanovení k ZDP: tržby zaevidované podle něj
se pro slevu na evidenci tržeb nezohledňují (§ 31 bod 4). Zákon 180/2026 Sb. zákon č. 112/2016 Sb. **neruší**.
[mimo text: EET 1.0 byla zrušena již dříve, zákonem č. 349/2023 Sb. s účinností od 1. 1. 2023. Ověřit.]

---

## 2. Definice relevantní pro pokladnu

### 2.1 Poplatník (subjekt evidence)

> § 2 odst. 1: „Evidenci tržeb podléhá poplatník a) daně z příjmů fyzických osob a b) daně z příjmů právnických osob.“
> § 2 odst. 2: „Předmětem evidence tržeb jsou evidované tržby uskutečněné na území České republiky.“

**Evidenční identifikační číslo (EIČ)**, § 18:

- „Evidenčním identifikačním číslem je daňové identifikační číslo poplatníka.“ (§ 18 odst. 1);
- FO bez DIČ: „kódem ‚CZ‘ následovaným kmenovou částí, kterou tvoří a) rodné číslo poplatníka, nebo b) správcem
  daně zpřístupněný vlastní identifikátor poplatníka“ (§ 18 odst. 2). Identifikátor zpřístupní správce daně
  přes daňovou informační schránku (§ 18 odst. 3).

### 2.2 Evidovaná tržba

> § 4 odst. 1: „Evidovanou tržbou je platba, která splňuje formální náležitosti evidované tržby a zakládá rozhodný příjem.“

Evidovanou tržbou je i platba určená k následnému čerpání nebo zúčtování (kredit) a samotné čerpání či zúčtování
(§ 4 odst. 2).

Platba je evidovanou tržbou, jen pokud jsou splněny všechny tři podmínky:

1. **formální náležitosti** (§ 5): kontaktní platba některým z vyjmenovaných způsobů;
2. **rozhodný příjem** (§ 7);
3. **nejde o vynětí** (§ 11–13, § 28).

**Rozhodný příjem** (§ 7 odst. 1) je u FO příjem ze samostatné činnosti, která je podnikáním. Výjimkou je příjem,
který „1. není předmětem daně z příjmů, 2. je z hlediska obvykle přijímaných tržeb ojedinělý nebo 3. podléhá dani
vybírané srážkou podle zvláštní sazby daně“. U PO platí obdobně, navíc s výjimkou příjmu se samostatným základem
daně. U v. o. s. a k. s. je rozhodným příjmem příjem společnosti (§ 7 odst. 3).

### 2.3 Platba a platební prostředky (§ 5)

> § 5 odst. 1: „Formální náležitosti evidované tržby splňuje kontaktní platba poplatníkovi, která je uskutečněna
> a) v hotovosti, b) bezhotovostním převodem peněžních prostředků, c) prostřednictvím virtuálního aktiva […],
> d) šekem, směnkou nebo cestovním šekem, e) prostřednictvím prostředků, které jsou určeny pouze k zaplacení
> [omezená síť: v prostorách vydavatele / úzkému okruhu dodavatelů / úzkému okruhu zboží], nebo f) jiným způsobem,
> který je obdobný způsobům podle písmen a) až e).“

> § 5 odst. 2: Evidovanou tržbou je i platba „uskutečněna použitím kauce nebo obdobné jistoty složené poplatníkovi
> kontaktní platbou“.

| Platební prostředek | Pokrytí v zákoně |
|---|---|
| Hotovost | výslovně, písm. a) |
| Okamžitá platba přes QR kód (převod z účtu zákazníka) | Slovo „QR“ ani „okamžitá platba“ zákon nepoužívá. [náš výklad] Jde o „bezhotovostní převod peněžních prostředků“ (písm. b), tedy formální náležitosti splňuje. FS to tak vykládá výslovně: QR kód řadí mezi bezhotovostní převody [P s.9]. |
| Platební karta | Výslovně neuvedena. [náš výklad] Spadá pod písm. b) nebo f). FS kartu řadí pod bezhotovostní převod [P s.9]. |
| Bankovní převod | písm. b). Rozhoduje, zda jde o **kontaktní** platbu (§ 6). |
| Stravenky, kredity, čipové náramky („omezená síť“) | písm. e) |
| Kauce | jen její **použití** (započtení), a to pokud byla složena kontaktně (§ 5 odst. 2). Samotné složení kauce zákon jako evidovanou tržbu nevymezuje. |

### 2.4 Kontaktní platba (§ 6)

> § 6 odst. 1: Kontaktní platbou je platba „a) která je uskutečněna v rámci osobního kontaktu s poplatníkem nebo
> b) ke které dochází v provozovně nebo v dopravním prostředku poplatníka v souvislosti s dodáváním zboží nebo
> poskytováním služeb.“

> § 6 odst. 2: Kontaktní je také platba způsobem s **hmotnou podstatou** (např. hotovost) mimo odst. 1, ledaže je
> „zprostředkována jako poštovní služba provedením převodu peněžních prostředků na platební účet poplatníka“.

[náš výklad] U stánku jsou hotovost i QR platba zaplacená zákazníkem na místě kontaktní platbou podle § 6 odst. 1
písm. a), protože jde o osobní kontakt. Pokud stánek je provozovnou, platí i písm. b). Obě se tedy evidují.
Převod, který zákazník pošle později z domova bez osobního kontaktu, kontaktní platbou není. Hotovost je kontaktní
vždy (odst. 2).

### 2.5 Okamžik uskutečnění tržby (§ 16 odst. 2)

> „Uskutečněním evidované tržby je a) přijetí evidované tržby, nebo b) vydání příkazu k jejímu provedení, pokud byl
> tento příkaz vydán dříve, než byla tato evidovaná tržba přijata.“

[náš výklad] U hotovosti je okamžikem uskutečnění převzetí peněz. U QR okamžité platby je to **vydání platebního
příkazu zákazníkem** v bankovní aplikaci, protože příkaz předchází připsání. Viz kap. 6.3 a 7.

### 2.6 Evidenční jednotka (§ 3)

> „Evidenční jednotkou se pro účely tohoto zákona rozumí a) provozovna, popřípadě její samostatná funkční část
> (dále jen ‚provozovna‘), b) internetová stránka, část internetové stránky nebo aplikace, které umožňují přístup ke
> zboží nebo službám, c) dopravní prostředek využívaný k dodávání zboží nebo poskytování služeb, d) poplatník
> v rozsahu, ve kterém vykonává podnikatelskou činnost mimo evidenční jednotky podle písmen a) až c).“

Pojem „provozovna“ ZoET sám nedefinuje. Na živnostenský zákon odkazuje jen u prodejního automatu (§ 13 odst. 3).

[náš výklad + mimo text] Stánek bude typicky „provozovnou“ podle písm. a). Živnostenský zákon (§ 17) zná mobilní
provozovnu, např. stánek. Prodej na trzích na různých místech lze případně pojmout podle písm. d). Konkrétní zařazení
je věcí oznámení v DIS+. Aplikace musí jen umět pracovat s jedním nebo více `id_jednotky`.

### 2.7 Pokladní zařízení

Zákon **pojem nedefinuje**. Používá ho jen:

- v § 17 odst. 1 písm. c): „označení pokladního zařízení, na kterém je tržba evidována“;
- v § 19: doba odezvy se měří „z pokladního zařízení poplatníka“ a mezní dobu odezvy nastavuje poplatník „pro
  pokladní zařízení“.

Zákon neupravuje:

- certifikaci pokladního SW;
- technické požadavky na zařízení, s výjimkou mezní doby odezvy;
- registraci pokladen.

### 2.8 Pověření, nepřímé zastoupení

- **Nepřímé zastoupení** (§ 9 odst. 1): „Jedná-li poplatník svým jménem na účet jiného poplatníka, je povinen
  evidovat tržbu ten, kdo jedná svým jménem na účet jiného.“
- **Pověření** (§ 10 odst. 1): pověřený poplatník v rozsahu pověření „a) má povinnost evidovat tržbu pověřujícího
  poplatníka a odpovídá za porušení této povinnosti, b) plní i ostatní povinnosti pověřujícího poplatníka“.
- § 10 odst. 2: „Pověřující poplatník neodpovídá za porušení povinnosti, kterou má plnit pověřený poplatník,
  **s výjimkou povinnosti evidovat tržbu**.“ Za evidenci tedy odpovídají oba.
- Ve zprávě se pak uvádí „evidenční identifikační číslo poplatníka, který pověřil […], nebo informace, že evidovaná
  tržba plyne více poplatníkům“ (§ 17 odst. 2 písm. c).
- Formu pověření ani jeho oznámení zákon neupravuje. Oznamuje se jen, že EJ „eviduje tržby v nepřímém zastoupení“
  (§ 15 odst. 2 písm. e).

### 2.9 Storno a opravy (§ 8)

> „Vrací-li se evidovaná tržba nebo její část nebo provádí-li se její opravy, použijí se ustanovení týkající se
> evidence tržeb obdobně s tím, že je tato tržba evidována jako záporná.“

[náš výklad] Na storno se „obdobně“ vztahují i lhůty, tedy nejpozději při vrácení peněz a 48 h při výpadku.

### 2.10 Výjimky a „EET OFF“

**Osobní vynětí (§ 11)** se týká:

- státu, státních fondů, ÚSC, DSO, příspěvkových organizací, VŠ, školských PO, ČNB a držitele poštovní licence
  (odst. 1);
- bank, družstevních záložen, pojišťoven, investičních společností a fondů, obchodníků s CP, penzijních společností
  aj. (odst. 2);
- **FO v paušálním režimu přihlášené k přirážce** (odst. 3), tj. **„EET OFF“**, viz 2.11;
- FO s průkazem ZTP/ZTP-P z důvodu oboustranné těžké ztráty zraku, nevidomosti nebo hluchoslepoty, za podmínek
  odst. 4 písm. a)–d) a odst. 5. Podmínkou je mimo jiné, že nemá zaměstnance ani spolupracující osoby, ledaže
  podmínku splňují také.

**Věcné vynětí (§ 12)** se týká tržeb:

- z drobné vedlejší činnosti veřejně prospěšných poplatníků;
- ze vztahů souvisejících s pracovněprávním vztahem;
- ze školního stravování a ubytování;
- z jízdného ve veřejné dopravě a na palubě letadel, z železniční osobní přepravy a z obchodní letecké dopravy;
- z poštovních služeb (odst. 1);
- z hazardních her, energetiky, vodovodů a kanalizací, nebankovních úvěrů, platebních institucí, institucí
  elektronických peněz, správců nevýkonných úvěrů a poskytovatelů služeb souvisejících s kryptoaktivy (odst. 2).

**Další vynětí (§ 13):**

- PO do přidělení DIČ a 10 dní po něm (odst. 1);
- prodejní automat, definovaný v odst. 3 (odst. 2);
- samoobslužné zařízení mimo provozovnu, kde evidence není možná ani při přiměřených nákladech (odst. 4);
- platby přes mobilní síť, které jsou čerpáním jiné platby;
- veřejné toalety;
- **„prodej sladkovodních ryb a souvisejících služeb uskutečněné vždy v období od 18. do 24. prosince v provozovně,
  ve které se v tomto období uskutečňují pouze tyto tržby“** (odst. 5 písm. c). Pro stánkaře je to relevantní:
  vánoční prodej kaprů.

**Cizí právo (§ 28):** evidovanou tržbou není tržba poplatníka, který ji eviduje srovnatelně podle práva státu,
se kterým má ČR smlouvu o výměně informací.

### 2.11 „EET OFF“ – přirážka (ZDP § 2b, § 38lk odst. 8, § 38ldaa, § 38ldc)

Výraz „EET OFF“ zákon nepoužívá. Jde o institut „poplatník přihlášený k přirážce zprošťující povinnosti evidovat
tržby“.

- **Kdo:** „Poplatník v prvním pásmu paušálního režimu“, jehož příjmy ze samostatné činnosti
  „v bezprostředně předcházejícím zdaňovacím období […] nepřesáhly 1000000 Kč“ (ZDP § 2b odst. 1 písm. a).
  Do příjmů se nezapočítávají příjmy osvobozené, příjmy, které nejsou předmětem daně, ani příjmy zdaněné srážkou
  (§ 2b odst. 5).
- **Jak:** oznámením „do desátého dne tohoto zdaňovacího období“, nebo v oznámení o vstupu do paušálního režimu či
  o změně pásma (§ 2b odst. 1 písm. b; § 38ldaa odst. 1). Oznámení podané po lhůtě „je neúčinné. Tuto lhůtu nelze
  navrátit v předešlý stav.“ (§ 38ldaa odst. 3).
- Při **zahájení činnosti** v průběhu roku se poplatník přihlašuje v oznámení o vstupu do paušálního režimu, a to od
  prvního dne měsíce zahájení (§ 2b odst. 2).
- **Výše a periodicita:** „Přirážka činí 1400 Kč.“ (§ 38lk odst. 8). Zvyšuje měsíční zálohu (§ 38lk odst. 7
  písm. a) a daň se zvyšuje o „součin počtu kalendářních měsíců zdaňovacího období, ve kterých byl poplatník přihlášen
  k přirážce, a přirážky“ (§ 7a odst. 7, § 16ab odst. 4). Přirážka je tedy **1 400 Kč za každý měsíc**.
- **Konec přihlášení** nastává uplynutím (§ 2b odst. 4):
  - a) zdaňovacího období, ve kterém příjmy přesáhly 1 000 000 Kč;
  - b) měsíce nebo období, kdy poplatník přestal být v 1. pásmu paušálního režimu;
  - c) období uvedeného v oznámení o odhlášení. Odhlášení se podává do 10. dne následujícího období
    (§ 38ldc).
- **Sleva na evidenci tržeb** (ZDP § 35be) pro FO, které evidují:
  - výše až **5 000 Kč**, omezená rozdílem 15 % dílčího základu ze samostatné činnosti a základní slevy na poplatníka;
  - uplatnit ji lze „pouze v prvním zdaňovacím období, ve kterém poplatník zaevidoval tržbu, kterou má […] povinnost
    evidovat“;
  - tržby z EET 1.0 se nezohledňují (§ 31 bod 4).

---

## 3. Povinnosti poplatníka při evidenci

### 3.1 Certifikát (§ 14)

> § 14 odst. 1: „Poplatník je povinen před přijetím první evidované tržby získat prostřednictvím daňové informační
> schránky potřebný počet certifikátů pro evidenci tržeb tak, aby byl schopen zajistit řádnou evidenci tržeb.“

- Certifikáty „slouží k autentizaci datových zpráv obsahujících údaje o evidované tržbě“ (odst. 2).
- Podmínky a postup pro získání a správu certifikátu určí a zveřejní správce daně (odst. 3). Činnosti související se
  správou certifikátů může na základě veřejnoprávní smlouvy vykonávat Správa státních služeb vytvářejících důvěru
  (§ 21 odst. 3).

> § 14 odst. 4: „Poplatník je povinen a) zacházet s certifikátem pro evidenci tržeb tak, aby nemohlo dojít k jeho
> zneužití, b) bez zbytečného odkladu oznámit správci daně zneužití nebo hrozící nebezpečí zneužití certifikátu.“

Zákon neupravuje:

- platnost certifikátu, jeho technické parametry a počet zařízení na jeden certifikát;
- obnovu certifikátu.

### 3.2 Oznámení evidenčních jednotek (§ 15)

> § 15 odst. 1: „Poplatník je povinen prostřednictvím daňové informační schránky **před získáním certifikátu** pro
> evidenci tržeb oznámit údaje o **všech** svých evidenčních jednotkách, prostřednictvím nichž jsou uskutečňovány
> tržby, pokud alespoň v jedné z nich uskutečňuje evidované tržby.“

Oznamují se tyto údaje (odst. 2):

- a) identifikace EJ;
- b) druh EJ;
- c) převažující druh činnosti;
- d) zda se v EJ uskutečňují evidované tržby;
- e) zda EJ eviduje v nepřímém zastoupení.

> § 15 odst. 3: Změnu je nutné oznámit „před uskutečněním první evidované tržby prostřednictvím této evidenční jednotky
> uskutečněné poté, kdy změna nastala, nejpozději však do 15 dnů ode dne, kdy změna nastala.“

Číslo EJ (`id_jednotky`) a způsob jeho přidělení zákon neupravuje. Podle FS ho přiděluje DIS+ [PP str. 7].

### 3.3 Způsob evidence (§ 16)

> § 16 odst. 1: „Poplatník je povinen evidovat tržbu **nejpozději při jejím uskutečnění**, a to zasláním údajů
> o evidované tržbě správci daně datovou zprávou autentizovanou certifikátem pro evidenci tržeb.“

> § 16 odst. 3: „Zaslání údajů o evidované tržbě není podáním a zaslané údaje nejsou písemností podle daňového řádu.“

> § 16 odst. 4: „Údaje o evidované tržbě poplatník zasílá pouze datovou zprávou ve formátu XML a požadované datové
> struktuře na společné technické zařízení správce daně určené správcem daně.“

Správce daně podle § 16 odst. 5 zveřejní:

- a) adresu technického zařízení;
- b) datovou strukturu, „která odpovídá zákonem stanovenému formátu a údajům“;
- c) „podmínky a způsob přijímání, potvrzování a dalšího zpracování datové zprávy“.

Technická specifikace FS (SOAP v4.1, XSD) je tedy závazná přes § 16 odst. 4 a 5.

### 3.4 Obsah zprávy (§ 17) – úplný výčet

Povinné údaje (odst. 1):

- a) EIČ poplatníka;
- b) označení EJ;
- c) označení pokladního zařízení;
- d) **pořadové číslo** evidované tržby;
- e) datum a čas uskutečnění;
- f) **celková částka v české měně**;
- g) „identifikace této datové zprávy“.

Údaje „také“ zasílané (odst. 2), pokud jsou relevantní:

- a) částka plateb určených k následnému čerpání nebo zúčtování;
- b) částka plateb, které jsou čerpáním nebo zúčtováním;
- c) EIČ pověřujícího, nebo informace, že tržba plyne více poplatníkům.

**Ve výčtu není** (z pohledu zákona se tedy neposílá):

- **způsob platby** (hotovost / QR / karta);
- položky nákupu;
- DPH;
- údaje o zákazníkovi;
- BKP/PKP ani jiný podpisový kód pokladny.

### 3.5 Lhůty zaslání

| Situace | Pravidlo | Ustanovení |
|---|---|---|
| Běžný režim | „nejpozději při jejím uskutečnění“ | § 16 odst. 1 |
| Překročena mezní doba odezvy (výpadek sítě, nedostupný server, potvrzení nedorazilo) | „bezodkladně po pominutí příčiny, která vedla k překročení mezní doby odezvy, **nejpozději však do 48 hodin od uskutečnění evidované tržby**“ | § 20 |
| Storno, oprava | „obdobně“, záporná částka | § 8 |
| Uplynutí 48 h bez zaslání | Zákon výslovně neupravuje. Povinnost zaslat (§ 16) nezaniká. Porušení povinnosti zaslat je přestupkem podle § 24. FS uvádí, že povinnost zaslat trvá i po 48 h [P s.57; PP str. 33]. | § 16, § 20, § 24 |
| Zpráva odmítnutá serverem (chyba) | Zákon neupravuje. § 20 se váže jen na „překročení mezní doby odezvy“, ne na odmítnutí. Viz kap. 7, bod 9. | – |

**Doba odezvy (§ 19):**

> § 19 odst. 1: „Dobou odezvy se rozumí doba mezi **pokusem o odeslání** údajů o evidované tržbě z pokladního
> zařízení poplatníka a **přijetím potvrzovacího kódu** ze společného technického zařízení správce daně na pokladním
> zařízení poplatníka.“

> § 19 odst. 2: „Mezní dobu odezvy nastaví poplatník pro pokladní zařízení v délce **nejméně 2 sekund** podle druhu
> a způsobu vykonávané činnosti tak, aby se jejím stanovením nemařil průběh evidence tržeb vzhledem k druhu a kvalitě
> připojení k veřejné datové síti.“

**Co když poplatník nedostane potvrzení?** Nepřijetí potvrzovacího kódu v mezní době je z definice překročením mezní
doby odezvy (§ 19 odst. 1). Uplatní se tedy § 20: znovu zaslat bezodkladně po pominutí příčiny, nejpozději do 48 h.

Zákon neupravuje:

- jaký kód se vrací a jak vypadá („potvrzovací kód“ se objevuje jen v § 19 odst. 1; zkratka POK ani FIK v zákoně
  není);
- zda a jak ho poplatník uchovává.

### 3.6 Účtenka

**Zákon neupravuje.** Text zákona neobsahuje:

- povinnost vydat účtenku nebo doklad;
- náležitosti dokladu;
- povinnost uvést na dokladu potvrzovací kód, FIK, BKP, PKP, EIČ ani číslo EJ;
- zjednodušený režim (offline evidence s PKP);
- povinnost zobrazit potvrzení zákazníkovi.

[mimo text] Povinnost vydat doklad může plynout z jiných předpisů, například:

- zákona č. 634/1992 Sb., o ochraně spotřebitele (doklad o zakoupení na žádost spotřebitele);
- ZDPH (daňový doklad na žádost u plátce);
- účetních předpisů.

Tyto povinnosti nejsou předmětem ZoET.

### 3.7 Informační povinnost (oznámení na provozovně)

**Zákon neupravuje.** Poplatník nemá podle ZoET povinnost vyvěsit informační oznámení ani jinak informovat zákazníky.
Informační povinnost je v zákoně jen opačným směrem: správce daně poskytuje poplatníkovi přes daňovou informační
schránku informace o jeho evidovaných tržbách (§ 22).

### 3.8 Uchovávání údajů

**Zákon neupravuje.** Zákon nestanoví povinnost uchovávat odeslané zprávy, potvrzovací kódy ani logy pokladny.
Neupravuje ani lhůtu uchování.

Zákon nevyžaduje ani „logickou řadu“ pořadových čísel. § 17 odst. 1 písm. d) říká jen „pořadové číslo evidované
tržby“. Požadavek prokazatelné logické řady je jen v metodice FS [PP str. 9–10].

[náš výklad] Doporučujeme data uchovávat přesto:

- důkazní břemeno v řízení o přestupku podle § 24 a obrana při prověřování (§ 26: postup podle daňového řádu);
- archivační povinnosti podle ZDP, účetních předpisů a ZDPH (mimo text).

### 3.9 Další povinnosti

- **Pověřený a nepřímý zástupce** plní povinnosti za zastoupeného (§ 9, § 10).
- Změny údajů o EJ se oznamují do 15 dnů (§ 15 odst. 3).
- Zákon neupravuje:
  - registraci nebo schválení pokladního SW;
  - povinnost mít pokladnu v určitém stavu;
  - povinnost umožnit kontrolní nákup.

---

## 4. Sankce a kontrolní oprávnění

### 4.1 Přestupky (Hlava III)

| § | Skutková podstata | Pachatel | Pokuta |
|---|---|---|---|
| **§ 23 odst. 1** | „závažným způsobem **úmyslně** ztěžuje nebo maří evidenci tržeb“ | fyzická osoba | **do 500 000 Kč** (§ 23 odst. 3) |
| **§ 23 odst. 2** | „závažným způsobem ztěžuje nebo maří evidenci tržeb“ (bez požadavku úmyslu) | právnická nebo podnikající fyzická osoba | **do 500 000 Kč** (§ 23 odst. 3) |
| **§ 24 odst. 1** | „poruší povinnost zaslat datovou zprávou údaje o evidované tržbě správci daně“ | právnická nebo podnikající fyzická osoba | **do 500 000 Kč** (§ 24 odst. 2) |

Zákon nestanoví samostatný přestupek za porušení těchto povinností:

- certifikát (§ 14);
- oznámení EJ (§ 15);
- nastavení mezní doby odezvy (§ 19).

[náš výklad] Jejich závažné porušení lze podřadit pod § 23. Zda lze za ně uložit pokutu podle daňového řádu (§ 26),
zákon výslovně neřeší. Nejasné.

**Uzavření provozovny, pozastavení činnosti, zákaz činnosti a jiná opatření kromě pokuty zákon neupravuje.**
[mimo text: obecná pravidla zákona č. 250/2016 Sb., o odpovědnosti za přestupky, se uplatní subsidiárně.]

### 4.2 Kontrolní a sankční orgány

- Působnost mají orgány **Finanční správy ČR** (§ 21 odst. 1).
- Orgány **Celní správy ČR** mají působnost „prověřovat plnění povinností při evidenci tržeb a ukládat pokuty
  za přestupky podle tohoto zákona **příkazem na místě**“ (§ 21 odst. 2; § 25 odst. 2). Souvisí s tím i novela
  zákona o Celní správě (§ 35: § 11e odst. 1 písm. g „evidenci tržeb“).
- O přestupcích jedná **finanční úřad** (§ 25 odst. 1). Místně příslušný je ten, kdo prověřování prováděl
  (§ 25 odst. 3). Celní úřad, který věc nevyřídil příkazem na místě, ji předá finančnímu úřadu (§ 25 odst. 4).
- **Procesně** se postupuje podle **daňového řádu**, „s výjimkou řízení o přestupcích“ (§ 26).
  [mimo text: v úvahu tak přicházejí postupy daňového řádu, např. místní šetření a vyhledávací činnost.]
- Jiné orgány veřejné moci oznamují zjištěná porušení správci daně (§ 27).
- Konkrétní kontrolní nástroje, např. kontrolní nákup nebo kontrolu účtenky u zákazníka, zákon **nevyjmenovává**.

---

## 5. Přechodná ustanovení a termíny

| Datum | Co nastává | Zdroj |
|---|---|---|
| 9. 9. 2026 | přijetí zákona | záhlaví |
| 7. 10. 2026 | vyhlášení (platnost) | zakonyprolidi.cz |
| **8. 10. 2026** | účinnost § 14 (certifikát), § 15 (EJ), § 18 (EIČ), § 21 (působnost), § 23 (přestupek ztěžování), § 25 (příslušnost), § 26 (daňový řád) | § 36 |
| **1. 11. 2026** | podle § 14, 15 a 18 „se postupuje nejdříve“ od tohoto dne: oznamování EJ, získávání certifikátů a EIČ | § 29 |
| **1. 1. 2027** | obecná účinnost: § 16–17 (povinnost evidovat), § 19–20 (doba odezvy, 48 h), § 24 (přestupek nezaslání), novely ZDP (přirážka / EET OFF, sleva), ZDPH, ZFS a zákona o Celní správě | § 36 |
| **10. 1. 2027** | [náš výklad] poslední den pro přihlášení k přirážce (EET OFF) na rok 2027 u poplatníka, který už je v paušálním režimu. Odvozeno z „do desátého dne tohoto zdaňovacího období“. | ZDP § 2b odst. 1 písm. b), § 38ldaa |

Přechodná ustanovení k ZDP (§ 31):

- pro zdaňovací období započatá před účinností platí dosavadní ZDP (bod 1);
- tržby z EET 1.0 se pro slevu na evidenci tržeb nezohledňují (bod 4).

Zákon neupravuje:

- **fázování** podle oborů;
- přechodné „tolerační“ období nebo mírnější sankce v prvních měsících;
- „pilotní provoz“.

Povinnost evidovat platí od 1. 1. 2027 pro všechny poplatníky, kteří nejsou vyňati.

---

## 6. Implikace pro naši aplikaci [náš výklad]

### 6.1 Co aplikace MUSÍ umět

1. **Okamžitý online pokus o odeslání při každé tržbě** (§ 16 odst. 1 „nejpozději při jejím uskutečnění“).
   - Offline režim není v zákoně alternativou. Je to jen náhradní postup při „překročení mezní doby odezvy“ (§ 20).
   - Dávkové odesílání „až večer“ zákonu neodpovídá.
   - Pokus se má provést, i když zařízení hlásí, že není připojeno. § 19 odst. 1 měří dobu od „pokusu o odeslání“.
2. **Konfigurovatelná mezní doba odezvy, minimum 2 s** (§ 19 odst. 2).
   - Hodnotu nastavuje poplatník. Aplikace mu musí nastavení umožnit a nesmí dovolit hodnotu pod 2 s.
   - Rozumný default: 2–3 s pro stánek s mobilními daty, aby fronta zákazníků nestála. Delší timeout je možný, ale
     nesmí „mařit průběh evidence“.
3. **Perzistentní offline fronta** s dosláním „bezodkladně po pominutí příčiny“ (§ 20).
   - Odeslání spouštět událostí obnovy konektivity, ne až ručně.
   - **Hlídat 48h lhůtu** od `dat_trzby` (výrazné varování uživateli, např. od 24 h) a odesílat i po 48 h.
   - Fronta musí přežít restart, pád aplikace a vybití baterie.
   - Doporučujeme zálohu nebo export nepotvrzených tržeb. Ztráta telefonu s neodeslanou frontou znamená riziko
     přestupku podle § 24 (do 500 000 Kč).
4. **Obsah zprávy přesně podle § 17:**
   - EIČ (DIČ, nebo CZ+RČ, nebo CZ+identifikátor; § 18);
   - `id_jednotky`;
   - `id_pokl`;
   - pořadové číslo;
   - datum a čas uskutečnění;
   - celková částka v Kč;
   - UUID zprávy.
   Volitelně čerpání/zúčtování a pověření. Formát převzít z XSD (§ 16 odst. 4–5).
5. **Správné „datum a čas uskutečnění“ (§ 16 odst. 2):**
   - hotovost: okamžik převzetí;
   - QR okamžitá platba: okamžik vydání platebního příkazu zákazníkem. Ten stánek přesně nezná, viz kap. 7, bod 16.
   - Doporučení pro QR: zaevidovat v okamžiku, kdy prodavač potvrdí „zaplaceno“, tedy když zákazník ukáže
     odeslanou platbu nebo dorazí notifikace z banky. Časem tržby je tento okamžik.
   - Alternativa v souladu s „nejpozději“: evidovat už při zobrazení QR a při nezaplacení provést storno (§ 8).
     Tato varianta je administrativně horší.
   - Hodiny zařízení synchronizovat (NTP / síťový čas).
6. **Storno a vratky jako záporné tržby** (§ 8), se stejnými lhůtami a s vlastní zprávou.
7. **Ochrana certifikátu** (§ 14 odst. 4 písm. a):
   - soukromý klíč v Android Keystore nebo šifrovaně;
   - žádný export v čitelné podobě a žádné logování;
   - ochrana zámkem aplikace;
   - v aplikaci návod „Co dělat při ztrátě nebo zneužití“: oznámit správci daně bez zbytečného odkladu
     (§ 14 odst. 4 písm. b), zneplatnit certifikát.
8. **Onboarding v pořadí podle zákona:** oznámení EJ v DIS+ (§ 15) → certifikát (§ 14) → první tržba.
   Aplikace má uživatele provést a ověřit, že má `id_jednotky` a certifikát dřív, než povolí ostrou tržbu.
9. **Více EJ a změny EJ.** Při změně místa nebo druhu činnosti upozornit na 15denní lhůtu a na povinnost oznámit
   změnu před první tržbou po změně (§ 15 odst. 3).

### 6.2 Co aplikace NEMUSÍ (z pohledu ZoET)

- **Tisknout nebo zobrazovat účtenku s POK/FIK/BKP/PKP.** Zákon nic takového nevyžaduje (kap. 3.6). Účtenka může být
  volitelná funkce pro jiné předpisy, např. doklad na žádost zákazníka. Doporučujeme ji nabídnout jako PDF, sdílení
  nebo zobrazení na displeji.
- **Informační oznámení** pro zákazníky (kap. 3.7).
- **Posílat položky, DPH nebo způsob platby.** Zákon je mezi údaji nemá (§ 17). Hotovost a QR lze evidovat stejnou
  zprávou i stejnou pokladnou. Kombinovaná platba hotovost + QR za jeden nákup = jedna tržba s celkovou částkou
  (tak i FS [PP str. 11]).
- **Zjednodušený režim** ani podpisový kód pokladny (PKP) pro offline účtenky. Zákon nic takového nezná. Autentizace
  zprávy probíhá certifikátem (§ 16 odst. 1).
- **Certifikace nebo registrace pokladního SW.** Zákon ji nezná.
- **Uchovávání dat podle ZoET.** Zákon ho nevyžaduje, doporučujeme ho ale jako důkaz (kap. 3.8).

### 6.3 Doporučené (nad rámec povinností)

- Lokální deník všech zpráv: UUID, `dat_odesl`, odpověď, potvrzovací kód, varování a `X-Global-Transaction-Id`
  s exportem (CSV). Slouží k obraně v řízení (§ 24, § 26) a k prokázání pořadové řady podle metodiky FS.
- Režim **„EET OFF / neevidující poplatník“**:
  - aplikace funguje jako obyčejná pokladna bez odesílání;
  - informuje, že přihlášení k přirážce se dělá v ZDP do 10. dne zdaňovacího období (§ 38ldaa ZDP) a že po překročení
    1 mil. Kč přihlášení končí uplynutím daného období (§ 2b odst. 4 písm. a ZDP).
  - Pro typického stánkaře v 1. pásmu paušálu jde o reálnou alternativu: 1 400 Kč měsíčně.
- Přepínač „tržba vyňata z evidence“ pro jednotlivé tržby, např. vánoční kapři 18.–24. 12. (§ 13 odst. 5
  písm. c). Lze ho použít jen tehdy, když se v provozovně v tom období prodávají pouze ryby. Pozor na zneužití,
  ponechat to na uživateli s varováním.
- Podpora pověření (§ 10, § 17 odst. 2 písm. c) až ve 2. fázi. Pro stánek jde o okrajový případ, např. společný stánek
  více OSVČ.
- Kredity a čerpání (§ 4 odst. 2, § 17 odst. 2 písm. a, b) mimo MVP.
- Kauce (§ 5 odst. 2): eviduje se jen její započtení, pokud byla složena kontaktně.

---

## 7. Odpovědi na otevřené otázky ze souboru 03 (kap. 6) a co zůstává nejasné

| # (03/kap. 6) | Otázka | Co říká zákon | Stav |
|---|---|---|---|
| 1 | UUID při opakovaném zaslání | § 17 odst. 1 písm. g): údajem je „identifikace **této datové zprávy**“. Identifikuje se zpráva, ne tržba. | Částečně. Zákon podporuje výklad „každá zpráva = nové UUID“ (metodika PP). Rozpor s P s.53 zákon výslovně neřeší. [náš výklad: nové UUID.] |
| 2 | Účtenka, POK na dokladu, informování zákazníka | **Zákon neupravuje** žádnou z těchto povinností (kap. 3.6–3.7). | **Vyřešeno:** ZoET povinnost nestanoví. Zbývá ověřit jiné předpisy (ochrana spotřebitele, ZDPH) a případné pokyny FS. |
| 3 | `prvni_zaslani` v úplném offline | Zákon neupravuje. § 19 odst. 1 ale počítá s „pokusem o odeslání“. | [náš výklad] Vždy provést pokus. Pak je i úplný offline „překročením mezní doby odezvy“ a další odeslání je opakované. |
| 4 | Duplicitní doručení | Zákon neupravuje. | **Vyřešeno technicky:** FS páruje podle klíče z ROZH 4, viz `01` kap. 3. |
| 5 | Rozsah `id_jednotky` | Zákon neupravuje. Jen „označení evidenční jednotky“ (§ 17 odst. 1 písm. b). | Řídit se XSD. |
| 6 | Min. datum tržby „01.01.2027 20:00“ | Povinnost evidovat (§ 16) je účinná od **1. 1. 2027** (§ 36), tedy od 0:00. Zákon žádnou hodinu nezná. | **Rozpor s technickým údajem FS.** Tržby 1. 1. 2027 od 0:00 je zákonem povinné evidovat. Pokud je produkce odmítne, měla by se uplatnit logika výpadku a doslat je. Ověřit u FS (UTC? překlep?). |
| 7 | Ověřovací mód a POK | Zákon neupravuje. Povinnost splní jen zaslání údajů „správci daně“ podle § 16. Režim `overeni` je věc technické specifikace. | Beze změny. |
| 8 | Kód chyby 2 | Zákon neupravuje. | Technická specifikace. |
| 9 | Kritická chyba (2, 3, 4, 6, 7; kód 2 podle ROZH 3.5.4) v ostrém provozu | Povinnost je zaslat údaje „ve formátu XML a požadované datové struktuře“ (§ 16 odst. 4). Odmítnutá zpráva tento požadavek pravděpodobně nesplňuje. § 20 (48 h) se váže jen na překročení mezní doby odezvy, ne na odmítnutí. | [náš výklad] Odmítnutá tržba **není zaevidována**. Opravit a doslat bez odkladu. Formálně nemá ochranu 48h lhůty, hrozí § 24. Proto validovat XSD lokálně před odesláním, hlídat platnost certifikátu a důkladně testovat. Náprava = rozhodnutí autora (`26` D1). |
| 10 | „Pilotní“ provoz 1/2027 | Zákon neupravuje žádné přechodné tolerované období ani fázování. | Pilot je nanejvýš technický nebo správní přístup FS, zákonnou úlevou není. |
| 11 | EET OFF: periodicita, lhůta, EJ | Přirážka 1 400 Kč **za každý měsíc** přihlášení (ZDP § 7a odst. 7, § 16ab odst. 4, § 38lk odst. 7–8). Přihlásit se lze **do 10. dne zdaňovacího období** nebo v oznámení o vstupu do paušálu. Pozdní oznámení je neúčinné (§ 38ldaa). Přihlášení končí uplynutím období s příjmy nad 1 mil. Kč (§ 2b odst. 4). Vztah k EJ: povinnost oznamovat EJ vzniká jen poplatníkovi, který má alespoň v jedné EJ evidované tržby (§ 15 odst. 1). | **Vyřešeno**, kromě toho, jak v DIS+ technicky naložit s již založenými EJ (zákon neupravuje). |
| 12 | Sankce a kontroly | § 23 a § 24: pokuta do 500 000 Kč. Finanční správa a Celní správa (příkaz na místě). Postup podle daňového řádu. | **Vyřešeno.** Uzavření provozovny zákon nezná. Kontrolní nástroje nevyjmenovává. |
| 13 | Formát data a času | Zákon neupravuje, jen „datum a čas uskutečnění“. | XSD. |
| 14 | Povolené znaky `id_pokl` a `porad_cis` | Zákon neupravuje. | XSD. |
| 15 | Platnost certifikátu | Zákon neupravuje (§ 14 odst. 3 to svěřuje správci daně). | Číst z certifikátu. |
| 16 | QR platba a čas tržby | § 16 odst. 2 písm. b): okamžikem je „vydání příkazu“, pokud předchází přijetí. Jak ho stánek zjistí, zákon neupravuje. Povinnost je evidovat „nejpozději“ při uskutečnění, takže dřívější evidence je přípustná. | Částečně. [náš výklad] viz 6.1 bod 5. Rozhodnuto v `26` D5: stačí čas potvrzení prodavačem („Zaplaceno“). |
| 17 | Retry backoff | „bezodkladně po pominutí příčiny“ (§ 20). | Konkrétní intervaly zákon neupravuje. |

### 7.1 Nové nejasnosti vyplývající ze zákona

- **Odmítnutá zpráva a lhůta** (viz bod 9): zákon nemá žádnou „ochrannou“ lhůtu pro technicky odmítnutou zprávu.
- **§ 23 účinný od 8. 10. 2026**, zatímco evidenční povinnost (§ 16) platí až od 1. 1. 2027. Praktický dopad před
  1. 1. 2027 je nejasný.
- **Sankce za § 14, § 15 a § 19:** chybí samostatná skutková podstata. Nejasné je, zda lze postihnout podle daňového
  řádu přes § 26.
- **„Pokladní zařízení“** není definováno. Zákon neřeší, zda pokladním zařízením je telefon, instance aplikace, nebo
  server. Rozhoduje metodika FS [PP str. 8–9].
- **Rozdělení odpovědnosti při provozu přes cloud** našeho projektu: zákon neupravuje. Odpovídá poplatník (§ 16, § 24),
  případně pověřený (§ 10). Poskytovatel SW v zákoně jako subjekt nefiguruje.
- **Výjimka „ojedinělý příjem“** (§ 7 odst. 1 písm. a bod 2) není kvantifikována.
