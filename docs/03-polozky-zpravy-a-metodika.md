# 03 – Položky datové zprávy EET 2.0 a metodika evidence

Podklad pro vývoj open-source Android pokladny pro stánkový prodej (hotovost + QR platba na místě, offline fronta).
Stav k 7. 12. 2026. Zpracováno výhradně ze dvou oficiálních zdrojů Finanční správy (dále jen FS), viz níže.
Co v nich není, je označeno **„neuvedeno“**. Vlastní závěry a doporučení pro naši aplikaci jsou výslovně
označeny jako **[náš výklad]**.

## Zdroje a způsob citace

| Zkratka | Soubor | Poznámka |
|---|---|---|
| **[P s.N]** | `zdroje/oficialni/txt/EET2_Prezentace_Seminar_pro_vyvojare_23-.txt` (PDF: `zdroje/oficialni/eet.gov.cz/EET2_Prezentace_Seminar_pro_vyvojare_23-.pdf`) | Prezentace ze semináře pro vývojáře 23. 6. 2026 (PDF vytvořeno 30. 7. 2026), 78 snímků. **N = číslo snímku = číslo strany PDF.** Snímky 26–27, 30, 33, 35–36, 38, 40, 47–54 jsou v textovém převodu prázdné (obrázky); jejich obsah byl přečten z vyrenderovaného PDF. |
| **[PP str. N]** | `zdroje/oficialni/txt/EET_popis_polozek_datove_zpravy.txt` (PDF: `.../eet.gov.cz/EET_popis_polozek_datove_zpravy.pdf`) | „Popis položek datové zprávy s příklady jejich vyplnění“, verze 1.0 z 5. 10. 2026, 34 stran. N = číslo strany dle záhlaví „strana N (celkem 34)“. Dokument odkazuje na **zákon č. 180/2026 Sb., o evidenci tržeb (ZoET)** [PP str. 2]. |

Technická specifikace („Formát a struktura údajů o evidované tržbě a popis datového rozhraní…“, rozhraní v4.1), XSD
a WSDL nejsou předmětem tohoto dokumentu; přesné regulární výrazy a datové typy je nutné převzít odtud.
Oba zdroje na ni odkazují [PP str. 2; P s.18, s.42–43].

---

## 1. Položky datové zprávy

### 1.1 Struktura

Zpráva `Trzba` = `Hlavicka` (atributy zprávy) + `Data` (údaje o tržbě) [P s.46; PP str. 4]. Element `Trzba` je v SOAP
Body, namespace `http://fs.gov.cz/eet/schema/v4` [P s.48–49].

Obecná pravidla vyplnění [PP str. 4]:

- Položky označené `*` (povinné) musí být ve zprávě vždy.
- Ostatní položky se vyplní **jen pokud jsou pro danou tržbu relevantní**.
- Nerelevantní položky se **vůbec neuvádějí – ani s nulovou, ani s prázdnou hodnotou**.
- Lze evidovat i tržbu, kterou evidovat nemusíte (nekontaktní platba, výjimka). I pak platí stejná pravidla
  pro obsah položek.
- Zpráva **neobsahuje osobní údaje zákazníků** (jména, čísla karet), **položky nákupu ani údaje o DPH**.

Povinné údaje podle zákona (pohled prezentace) [P s.19]: EIČ, označení evidenční jednotky, označení pokladního
zařízení, pořadové číslo, datum a čas uskutečnění, celková částka v Kč a identifikace datové zprávy.
Povinné „ve vybraných případech“ [P s.22]: částka k následnému čerpání/zúčtování, částka čerpání/zúčtování,
EIČ pověřujícího nebo informace, že tržba plyne více poplatníkům.

### 1.2 Přehledová tabulka

| # | XML atribut | Oblast | Povinnost | Význam | Formát / omezení dle zdrojů | Zdroj |
|---|---|---|---|---|---|---|
| 1 | `uuid_zpravy` | Hlavicka | **povinné** | Jednoznačná identifikace **datové zprávy**, nikoli tržby. Generuje ji pokladní zařízení. Páruje odpověď s konkrétním pokusem o odeslání. | UUID v4 | P s.46; PP str. 4–5 |
| 2 | `dat_odesl` | Hlavicka | **povinné** | Okamžik, kdy pokladna zprávu skutečně odeslala | datum a čas, místní čas s **povinnou časovou zónou** (např. `+01:00`); vzor `2027-04-25T15:30:40+02:00` | P s.46; PP str. 5, 33 |
| 3 | `prvni_zaslani` | Hlavicka | **povinné** | `true` = první pokus o zaslání dané tržby (i když neuspěl), `false` = každý další pokus | boolean; prezentace píše `true/false`, příklad v PP `"1"`/`"0"` | P s.46; PP str. 5, 33 |
| 4 | `overeni` | Hlavicka | volitelné | `true` = ověřovací (testovací) mód. Údaje se neukládají a **nejde o splnění evidenční povinnosti** | boolean; v ostrém provozu vynechat nebo `false` | P s.46, s.49, s.54; PP str. 6 |
| 5 | `eic_popl` | Data | **povinné** | EIČ poplatníka, který tržbu eviduje (plní povinnost) | `CZ…`; DIČ, nebo `CZ`+RČ, nebo `CZ`+VČP | P s.20–21, s.46; PP str. 6 |
| 6 | `eic_poverujiciho` | Data | podmíněně | EIČ poplatníka, který pověřil evidencí jiného poplatníka (§ 10 odst. 1 ZoET) | formát EIČ | P s.22, s.46; PP str. 7 |
| 7 | `povereni_vice_popl` | Data | podmíněně | Příznak, že tržba plyne více poplatníkům (společníci, spoluvlastníci), kteří pověřili jednoho evidujícího | boolean, vyplňuje se `true` | P s.46; PP str. 7, 21–23 |
| 8 | `id_jednotky` | Data | **povinné** | Číslo evidenční jednotky (EJ), ve které je tržba uskutečněna | číslo; prezentace uvádí 1–999999999, PP „dvou- až devítimístné“ číslo. Přiděluje je správce daně v DIS+. | P s.46; PP str. 7 |
| 9 | `id_pokl` | Data | **povinné** | Označení pokladního zařízení, na kterém je tržba evidována | 1–20 znaků, alfanumerické + „vybrané speciální znaky“ (výčet neuvedeno) | P s.46; PP str. 8 |
| 10 | `porad_cis` | Data | **povinné** | Pořadové číslo tržby v logické řadě | max. 25 znaků; čísla, písmena, „vybrané znaky“ (výčet neuvedeno) | P s.46; PP str. 9–10 |
| 11 | `dat_trzby` | Data | **povinné** | Datum a čas uskutečnění tržby (přijetí platby, nebo dřívější příkaz k platbě) | jako `dat_odesl`, s časovou zónou | P s.46; PP str. 10 |
| 12 | `celk_trzba` | Data | **povinné** | Celková skutečně přijatá částka v Kč včetně daní | desetinné číslo, 2 desetinná místa (`250.00`), může být záporné i 0 | P s.46; PP str. 10–12, 25–27, 31 |
| 13 | `urceno_cerp_zuct` | Data | podmíněně | Část platby určená k následnému čerpání nebo zúčtování (nabití kreditu v omezené síti) | Kč, 2 desetinná místa; je **zároveň započtena v `celk_trzba`** | P s.22, s.46, s.67; PP str. 12–15 |
| 14 | `cerp_zuct` | Data | podmíněně | Část platby, která je čerpáním nebo zúčtováním dříve nabitého kreditu | Kč, 2 desetinná místa, může být záporné (storno čerpání); je **zároveň započtena v `celk_trzba`** | P s.22, s.46, s.67; PP str. 12–14 |

### 1.3 Poznámky k jednotlivým položkám

#### `uuid_zpravy` [PP str. 5; P s.57–58]
- UUID **nesmí být použito opakovaně**.
- **Nové UUID je nutné i při opakovaném zaslání** téže tržby, například po výpadku spojení.
- Ani storno nebo oprava nesmí použít UUID původní zprávy.
- **Rozpor ve zdrojích:** snímek „Doporučení pro vývojáře“ [P s.53] říká: „Pro chyby −1 a 8 zopakujte odeslání
  později **se stejným UUID** a prvni_zaslani=false“. Snímek „Výpadek internetového připojení 2/2“ [P s.57]
  i metodika [PP str. 5, 33] přitom uvádějí, že se UUID mění. Viz kap. 6.
- **Typické chyby:** opakované použití UUID při retry; UUID odvozené z tržby místo z pokusu o odeslání.
  [náš výklad: UUID patří k pokusu o odeslání, ne k tržbě.]

#### `dat_odesl` [PP str. 5; P s.57]
- Je to čas **odeslání zprávy**, ne čas tržby. Při opakovaném zaslání se mění [P s.57; PP str. 33].
- Pokladna musí zprávu odeslat nejpozději při uskutečnění tržby (§ 16 ZoET). Výjimkou je postup při překročení
  mezní doby odezvy (§ 20 ZoET) [PP str. 5].
- **Nepřípustné je, aby centrální server bezdůvodně hromadil zprávy a odesílal je dávkově** [PP str. 5].
- **Pozor na překlep ve zdroji:** PP str. 5 uvádí tvar „rrrr:mm:dd“ (s dvojtečkami). Všechny příklady však
  používají `rrrr-mm-ddThh:mm:ss±hh:mm` [PP str. 33]. Formát převezměte z XSD.
- **Typické chyby:** chybějící časová zóna; záměna s `dat_trzby` při retry.

#### `prvni_zaslani` [PP str. 5; P s.57]
- `true` se nastaví u prvního pokusu, i když neuspěl. Každý další pokus o zaslání téže tržby má `false`.
- Opakované zaslání se má použít jen tehdy, když pokladna **neobdržela POK**. Postup je stejný, ať zprávu
  server vůbec nepřijal, nebo ji přijal a POK odeslal, ale pokladna ho nedostala [PP str. 5].
- **Typické chyby:** `false` u první zprávy odeslané z offline fronty. [náš výklad: pokud první pokus vůbec
  neproběhl, například zařízení bylo offline už při prodeji, mělo by jít o `true`. PP str. 5 ale říká, že první
  pokus musí proběhnout nejpozději při uskutečnění tržby. Pokladna proto má pokus o odeslání (s timeoutem)
  provést vždy, i když síť pravděpodobně nefunguje. Viz kap. 6.]

#### `overeni` [PP str. 6; P s.49, s.51, s.54]
- Slouží jen k ověření nastavení a spojení. **Není zasláním údajů o evidované tržbě** ve smyslu § 16 ZoET.
- Údaje se neukládají a POK se nevrací. Úspěch se hlásí **chybovou zprávou s kódem 0**, neúspěch příslušným
  kódem chyby [PP str. 6; P s.51].
- **Typická chyba „Záměna módů“:** `overeni=true` v ostrém provozu znamená, že data se neukládají a POK není
  platný. V ostrém provozu atribut vynechte nebo nastavte `false` [P s.54].

#### `eic_popl` [PP str. 6; P s.20–21, s.44, s.50–52]
- EIČ může mít tři podoby:
  1. **DIČ**, pokud je poplatník registrován k jakékoli dani.
  2. **`CZ` + rodné číslo**, pokud jde o fyzickou osobu bez DIČ.
  3. **`CZ` + VČP** (vlastní číslo plátce), pokud fyzická osoba nemá české RČ. VČP zpřístupní správce daně v DIS+.
- Musí se shodovat s EIČ v pokladním certifikátu (CN = EIČ) [PP str. 6; P s.44]. Výjimky [PP str. 6]:
  - po změně EIČ lze dočasně podepisovat starým certifikátem, nový je ale nutné vystavit bez zbytečného
    odkladu;
  - zpožděně odesílané tržby z doby platnosti starého EIČ.
- Neshoda s certifikátem je **propustná kontrola K5**. Zpráva projde s **varováním 1** [P s.50, s.52].
- Chybná struktura je **kritická kontrola K9** a vrací **chybu 6** [P s.50–51].
- Při zastoupení či pověření je obsah položky jiný, viz 1.4.
- Testovací EIČ (jen playground): `CZ8551015704` (FO s RČ), `CZ00000019` (PO), `CZ683555118` (VČP)
  [P s.45; PP str. 2]. V produkci je nutné je nahradit skutečným EIČ.

#### `eic_poverujiciho` [PP str. 7, 20–23; P s.72–76]
- Povinné při pověření podle § 10 odst. 1 ZoET, pokud tržba plyne **jen jednomu** pověřujícímu.
- **Nesmí být vyplněno** při vlastní tržbě (ani stejným EIČ), při přímém i nepřímém zastoupení a při pověření
  více poplatníky z jejich vlastního okruhu [PP str. 18–19, 22; P s.73].
- Při pověření více poplatníky „třetí osoby“ mimo skupinu FS **doporučuje** uvést EIČ některého z poplatníků,
  kterým tržba plyne. Snímek P s.74 to uvádí jako „bude vyplněna“ [PP str. 22–23].
- Chybný formát je propustná kontrola K8 a vrací **varování 2** [P s.50, s.52].

#### `povereni_vice_popl` [PP str. 7, 21–23; P s.73–74]
- `true`, pokud tržba zakládá rozhodný příjem více osobám (spoluvlastníci, společníci podle § 2716 OZ)
  a ty pověří evidencí jednu z nich nebo třetí osobu.
- Pověřený eviduje celou tržbu jednou zprávou. Ostatní tutéž tržbu neevidují [PP str. 22].

#### `id_jednotky` [PP str. 7–8; P s.11–13, s.29, s.46]
- Číslo EJ **automaticky přiděluje správce daně** poté, co poplatník oznámí EJ v **DIS+** (portál MOJE daně).
  Najdete ho v detailu EJ nebo v přehledové tabulce EJ [PP str. 7].
- Uvádí se EJ, **ve které daná tržba skutečně proběhla**. U storna je to EJ, kde se peníze vracely, nikoli EJ
  původního nákupu [PP str. 27].
- Typy EJ [PP str. 7–8; P s.11]:
  - provozovna nebo její samostatná funkční část – **včetně mobilní provozovny** [PP str. 7]
    [náš výklad: sem patří stánek];
  - dopravní prostředek, pokud se v něm přijímají platby;
  - internetová stránka nebo aplikace;
  - „zbytková“ jednotka: poplatník v rozsahu činnosti mimo předchozí typy (např. řemeslník u zákazníka).
- Rozsah: 1–999999999 [P s.46] oproti „dvou- až devítimístnému číslu“ [PP str. 7]. Viz kap. 6.
- **Typické chyby:** použití čísla EJ zastoupeného místo vlastního nebo naopak (viz 1.4); natvrdo zadané
  `id_jednotky` u pokladny, která se fyzicky přesouvá mezi EJ.

#### `id_pokl` [PP str. 8–9]
- Pokladním zařízením může být PC, tablet, mobil nebo pokladna, případně i s centrálním serverem.
- **Unikátní pro poplatníka v rámci jedné EJ v daném čase.** Z jedné EJ se nesmí odesílat současně z více
  zařízení se stejným označením.
- Způsob platby na označení nemá vliv: hotovost i karta mohou mít stejné `id_pokl` (Příklad 1).
  Lze však zvolit i „POKLADNA HOTOVOST“ a „POKLADNA QR“ [PP str. 8].
- Náhradní zařízení po poruše může převzít původní označení (Příklad 2).
- Koncová zařízení za společným serverem musí mít každé vlastní označení (Příklad 3).
- U responzivní webové aplikace, kde se zpráva tvoří a podepisuje na serveru, může být pokladním zařízením
  sama aplikace a označení může být pro všechny zaměstnance stejné (Příklad 4) [PP str. 9].
- **Typická chyba:** dva telefony se stejným `id_pokl` ve stejné EJ odesílají paralelně.
  [náš výklad: `id_pokl` musí být v aplikaci konfigurovatelné a ideálně odvozené z instalace.]

#### `porad_cis` [PP str. 9–10, 27]
- Přiřazuje ho pokladní zařízení. Čísla musí tvořit **logickou řadu (spojitou či nespojitou)**. Musí z ní být
  patrné, které číslo tržbě předcházelo a které bude následovat.
- Konstrukci volí poplatník: řada může být navázaná na den, týden, měsíc nebo rok (např. `xx/03/2027`).
  Může být společná pro všechny EJ, nebo samostatná pro každou EJ či pokladnu. Lze ji sjednotit s číslováním
  dokladů podle jiných předpisů (např. zákon č. 634/1992 Sb., o ochraně spotřebitele) [PP str. 9].
- Nespojitá řada je přípustná, pokud mezery tvoří neevidované tržby. **Poplatník ji však musí umět správci daně
  prokázat** [PP str. 10].
- **Storno má vlastní pořadové číslo** [PP str. 27].
- Při opakovaném zaslání se `porad_cis` **nemění** (oblast Data zůstává stejná) [PP str. 33; P s.57].
- **Typické chyby:** nové pořadové číslo při retry; řada, kterou nelze rekonstruovat (např. více telefonů
  sdílí jedno počítadlo bez prefixu).
- Pozor: některé příklady v PP používají stejné `porad_cis` pro různé tržby (fitness `3210` [PP str. 13])
  a jsou jen ilustrativní [PP str. 2].

#### `dat_trzby` [PP str. 10, 25; P s.17, s.49, s.52–53, s.58]
- Odpovídá okamžiku **přijetí** platby, nebo **vydání příkazu k platbě**, pokud byl dřívější. PP výslovně uvádí
  „typicky při platbě kartou nebo **QR kódem**“ [PP str. 10].
- Evidovat předem (před uskutečněním) lze jen při **konkrétní objednávce**. Evidence „do zásoby“ s pozdějším
  stornem je nepřípustná [PP str. 10].
- Při opakovaném zaslání se **nemění** [P s.57; PP str. 33].
- U storna a opravy se uvádí čas vrácení peněz, resp. aktuální čas, **ne čas původní tržby** [P s.58;
  PP str. 25, 27].
- Meze kontrolované serverem [P s.49, s.52]:
  - více než +2 h do budoucnosti oproti přijetí → **varování 4** (K11);
  - více než 2 roky do minulosti → **varování 5** (K12);
  - porovnává se v GMT.
- Doporučení: synchronizovat hodiny přes NTP [P s.53]; dbát na správné nastavení času v pokladně [PP str. 10].
- Nejdřívější přijímané datum tržby: Playground `01.07.2026 20:00`, Produkce `01.01.2027 20:00`
  („přechod 01.11.2026“) [P s.43]. Viz kap. 6.
- Pozor: jeden příklad v PP má neplatný čas `2028-01-13T9:10:27+01:00` (jednociferná hodina) [PP str. 28].
  Příklady nekopírujte doslova.

#### `celk_trzba` [PP str. 10–12, 25–27, 30–32; P s.59–63]
- Celková výše platby, nikoli jednotlivé položky. **Vždy v Kč.** Cizí měna se přepočte podle obecných pravidel
  pro kurzový přepočet rozhodného příjmu [PP str. 10].
- Obsahuje daně (DPH, spotřební daň) [PP str. 11].
- Uvádí se **skutečně přijatá částka** [PP str. 11; P s.59–60]:
  - Hotovost zaokrouhlená na celé Kč: eviduje se zaokrouhlená částka (81,60 → **82.00**).
  - Karta: přesná částka (**81.60**).
  - Zákazník nechá „drobné“ (78,90 útrata, platí 80 a nechce vrátit): eviduje se **80**.
  - Sleva: eviduje se jen částka po slevě, DPH se neřeší [P s.60; PP str. 30].
- Kombinaci více platebních prostředků (stravenka + karta, hotovost + karta) **lze zaevidovat jednou zprávou**
  s celkovou částkou, provádí-li zákazník platbu současně [PP str. 11; P s.62].
- Více postupných plateb (záloha, splátky, doplatek) jsou samostatné tržby, každá se svým časem [PP str. 10].
- [náš výklad] Nedokončenou kombinovanou QR platbu dokončenou později bereme jako jednu platbu; při větším odstupu
  hrozí výklad postupných plateb [PP str. 10], proto karta vyzývá k okamžitému vyřešení (`50` kap. 2.5).
- Záporná hodnota znamená storno, vratku nebo vratný obal [PP str. 25–27, 31].
- **Nula** je technicky možná. U zápočtu obalů na 0 Kč FS doporučuje raději dvě zprávy, +100 a −100
  [PP str. 31].
- Zahrnuje i částky `urceno_cerp_zuct` a `cerp_zuct` [PP str. 12].
- Formát: 2 desetinná místa, desetinná tečka (`1000.00`, `-5450.00`) podle příkladů. Rozsah (min/max)
  neuvedeno.

#### `urceno_cerp_zuct` / `cerp_zuct` [PP str. 12–15; P s.67–70]
- Používají se **jen pro platební prostředky v „omezené síti“**: elektronické peněženky, čipové karty a náramky,
  kredit, voucher na blíže nespecifikované zboží. Evidují se obě transakce (nabití i čerpání), pokud proběhly
  kontaktně [PP str. 12; P s.67–68].
- **Neplatí pro dárkový poukaz na konkrétní zboží nebo službu.** Eviduje se jen jeho nákup (bez těchto položek),
  uplatnění se neeviduje vůbec [PP str. 12, 15; P s.69].
- Každé stržení kreditu je samostatná zpráva. Souhrnná evidence čerpání není možná [PP str. 12].
- Příklady [PP str. 13–15]:
  - nabití 1000 + nápoj 50: `celk_trzba=1050.00`, `urceno_cerp_zuct=1000.00`;
  - čerpání 290: `celk_trzba=290.00`, `cerp_zuct=290.00`;
  - vrácení zboží zpět na kartu: `celk_trzba=-121.00`, `cerp_zuct=-121.00`. Alternativně FS akceptuje dvě
    zprávy: storno −121 a nabití +121 s `urceno_cerp_zuct=121.00`.
- Mimo EET (nejde o platbu): vyúčtování závodního stravování, fleetové a CCS karty. Pozdější vyrovnání se
  eviduje jen tehdy, je-li kontaktní [P s.70].

### 1.4 Zastoupení a pověření – co patří do položek

[P s.76; PP str. 18–24]

| Situace | `eic_popl` | `eic_poverujiciho` | `povereni_vice_popl` | `id_jednotky` | Certifikát |
|---|---|---|---|---|---|
| Vlastní tržba (i zaměstnanec) | vlastní | **nesmí** | – | vlastní | vlastní |
| Přímé zastoupení (jménem a na účet; mandát) | **zastoupeného** | **nesmí** | – | zastoupeného | **zastoupeného** (ten ho zástupci poskytne) |
| Nepřímé zastoupení (vlastním jménem na cizí účet; komise) | zástupce | **nesmí** | – | zástupce | zástupce. Eviduje celou částku včetně marže. |
| Pověření jedním poplatníkem (§ 10) | pověřeného | EIČ pověřujícího | – | pověřeného | pověřeného |
| Pověření více poplatníky – jeden z nich | pověřeného | ne | `true` | pověřeného | pověřeného |
| Pověření více poplatníky – třetí osoba | pověřeného | EIČ některého ze skupiny (doporučeno) | `true` | pověřeného | pověřeného |

- Pokud jedna platba zakládá příjem více poplatníkům v různých situacích, posílá se **samostatná zpráva
  za každého** (např. benzín v pověření + káva vlastní) [P s.77; PP str. 23].
- Jednou zprávou lze evidovat **jen** tyto případy [P s.77; PP str. 23–24]:
  - vlastní tržbu spolu s tržbou v nepřímém zastoupení;
  - více tržeb v nepřímém zastoupení.
- Software nebo obsluha musí situace rozpoznat [PP str. 24].

---

## 2. Které tržby se evidují a které ne

### 2.1 Definice evidované tržby

Platba je evidovanou tržbou, pokud splňuje **všechny tři** podmínky [P s.7]:

1. **Zakládá rozhodný příjem**, tj. příjem z podnikání. Výjimkou je příjem, který není předmětem daně, je
   ojedinělý nebo podléhá srážkové dani. Evidovanou tržbou je také započtení kauce složené kontaktní platbou.
2. **Je kontaktní platbou** [P s.10]. Platí kterákoli z variant:
   - platba v osobním kontaktu s poplatníkem nebo s osobou jednající jeho jménem (i se zaměstnancem);
   - platba v provozovně nebo dopravním prostředku poplatníka v souvislosti s dodáním zboží či služby
     (cílí na samoobslužné pokladny);
   - platba mimo osobní kontakt i provozovnu, má-li hmotnou podstatu (typicky hotovost). Výjimkou je platba
     zprostředkovaná poštovní službou převodem na účet poplatníka.
3. **Nespadá do výjimky** [P s.14–16].

Formy platby, které mohou být kontaktní platbou [P s.9]:

- hotovost;
- bezhotovostní převod: **karta, QR kód**, bankovní převod, inkaso;
- šek, směnka, cestovní šek;
- virtuální aktivum;
- prostředky pro „omezenou síť“.

Zdůvodnění FS: daňová neutralita a úplný přehled v rámci EJ [P s.9]. Cílem není evidovat vše, ale tržby, kde je
riziko krácení daně nejvyšší, tedy při osobním kontaktu. Distanční prodej se primárně necílí [P s.8; PP str. 8].

Předmětem evidence jsou tržby uskutečněné na území ČR. Výjimkou je poplatník, který eviduje srovnatelně v jiném
státě se smlouvou o výměně informací [P s.6].

### 2.2 Přehled podle druhu platby a situace

| Situace | Evidovat? | Jak | Zdroj |
|---|---|---|---|
| **Hotovost** na místě | **ano** | skutečně přijatá částka (po zaokrouhlení, včetně „nechte si drobné“) | P s.9, s.59; PP str. 11 |
| **Karta** na místě | **ano** | přesná částka, `dat_trzby` = příkaz k platbě, je-li dřívější | P s.9; PP str. 10–11 |
| **QR platba na místě** (zákazník platí u stánku) | **ano** (forma „bezhotovostní převod – QR kód“; kontaktní díky osobnímu kontaktu nebo provozovně) | `dat_trzby` = okamžik **vydání příkazu** k platbě, „typicky … QR kódem“ | P s.9–10; PP str. 10 |
| Bankovní převod na dálku (bez osobního kontaktu) | **ne** (lze dobrovolně) | – | P s.63; PP str. 10, 29–30 |
| Faktura: část kartou v provozovně, zbytek převodem z domu | jen kontaktní část | 200 Kč ano, 800 Kč ne | P s.63 |
| Kombinace stravenka + karta v jedné platbě | ano, **jedna zpráva** | celková částka | P s.62; PP str. 11 |
| **Záloha / doplatek** | každá kontaktní platba zvlášť, bez vzájemné vazby | samostatné zprávy, každá s vlastním časem | P s.61; PP str. 10, 29–30 |
| **Storno / vratka** evidované tržby vrácená kontaktně | **ano**, záporná částka | viz 2.3 | P s.58; PP str. 25–27 |
| Vratka platby, která nebyla evidovanou tržbou (např. e-shop převodem, vráceno v hotovosti na prodejně) | **ne** (dobrovolně lze) | – | PP str. 25, 27 |
| Vratka evidované tržby vrácená bezkontaktně (převodem na účet) | **ne** (dobrovolně lze) | – | PP str. 25, 27 |
| Reklamace a výměna s doplatkem | ano, jen doplatek (FS akceptuje i storno celé částky + nový nákup) | | PP str. 26 |
| **Sleva** | ano, částka po slevě | | P s.60; PP str. 30 |
| **Dárkový poukaz na konkrétní zboží či službu** | nákup ano (kontaktně), uplatnění **ne** | bez položek čerpání | P s.69; PP str. 15 |
| **Kredit, peněženka, voucher na nespecifikované zboží (omezená síť)** | nabití i čerpání ano | `urceno_cerp_zuct` / `cerp_zuct` | P s.67–68; PP str. 12–15 |
| Záznam útraty s pozdějším vyúčtováním (závodní stravování, fleetové karty) | ne, vyrovnání jen kontaktně | | P s.70 |
| **Kauce** – složení / vrácení | **ne** (ani storno) | | P s.64; PP str. 28 |
| Kauce – započtení (byla složena kontaktně) | ano, v okamžiku započtení | | P s.64; PP str. 28–29 |
| **Vratné obaly** (záloha je příjmem poplatníka) | ano, včetně zálohy. Vrácení obalu = záporná tržba nebo zápočet v jedné zprávě | | PP str. 30–31 |
| **Spropitné** | záleží, komu je příjmem, viz 2.4 | | P s.65–66; PP str. 31–32 |
| Platba přes poštovní službu převodem na účet | ne | | P s.10; PP str. 19 |
| Řidič dopravce vybírá pro poplatníka (ne poštovní služba) | ano, eviduje poplatník | | PP str. 19 |

### 2.3 Storno, oprava, záporné tržby

[P s.17, s.58; PP str. 25–27]

- Storno a oprava se evidují **obdobně jako tržba, se zápornou částkou** (§ 8 ZoET). Vrací-li se evidovaná
  tržba, je evidence storna **povinná** [PP str. 25].
- Storno **nemá žádnou technickou vazbu** na původní tržbu: neobsahuje UUID ani jiné údaje původní zprávy
  [P s.17, s.58; PP str. 25].
- Storno má **nové UUID** a **vlastní `porad_cis`** [P s.58; PP str. 27].
- `dat_trzby` storna je okamžik vrácení peněz. Pokud k platbě nedošlo (omyl, předem zaevidováno a nezaplaceno),
  je to aktuální čas, „bez zbytečného odkladu po zjištění“ [PP str. 25; P s.58].
- `id_jednotky` a `id_pokl` storna odpovídají tomu, kde a čím se peníze skutečně vracely. Mohou se lišit
  od původní tržby [PP str. 27].
- Oprava chybně zaevidované tržby [P s.58]:
  - a) storno a poté správná zpráva, nebo
  - b) „rozdílová“ zpráva.
- Částečné storno: eviduje se jen vrácená část (např. −24,00 za mléko po zaokrouhlení dolů) [PP str. 26–27].
- Použití: vrácení zboží bez udání důvodu, reklamace, omylem zaevidovaná tržba, předem zaevidovaná a nezaplacená
  tržba [PP str. 25].

### 2.4 Spropitné

[P s.65–66; PP str. 31–32]

- Pokud je spropitné **příjmem z podnikání** (ponechá si ho poplatník nebo OSVČ), je součástí evidované tržby.
  Eviduje ten, komu je příjmem [P s.65; PP str. 32 Příklad 1: 322 Kč útrata, 350 Kč zaplaceno → evidovat 350].
- Pokud je **příjmem zaměstnanců**, evidovat se nemusí, ale lze dobrovolně, např. kvůli přehledu pro osvobození
  [P s.65; PP str. 32 Příklad 2].
- Osvobození spropitného v ZDP [P s.66]:
  - platí jen pro zaměstnance, ne pro majitele či OSVČ;
  - **neplatí pro stánky, food trucky a take-away**;
  - limit 7 % měsíčních tržeb;
  - musí jít o dobrovolné spropitné;
  - hotovost i karta.
- [náš výklad pro stánek: u OSVČ bez zaměstnanců je spropitné příjmem z podnikání, eviduje se tedy celá přijatá
  částka. Výsledek je stejný jako u pravidla „nechte si drobné“ na P s.59.]

### 2.5 Výjimky z evidence (výběr dle prezentace)

[P s.14–16]

- **Podle poplatníka:** stát, obce, kraje, příspěvkové organizace, ČNB, vysoké školy; banky, pojišťovny a další
  subjekty dozorované ČNB; nevidomé a hluchoslepé osoby.
- **Podle činnosti:**
  - drobná vedlejší činnost veřejně prospěšných poplatníků;
  - pracovněprávní vztahy, stravování a ubytování žáků, jízdné, poštovní služby;
  - hazard, energetika, vodovody a kanalizace.
- **Specifické:**
  - prodejní automat: samoobslužné zařízení, které je samostatnou provozovnou (např. automat na kávu,
    **ne** samoobslužná čerpací stanice);
  - samoobslužné zařízení mimo provozovnu, kde evidence není rozumně možná („lesní bar“);
  - veřejné toalety;
  - **předvánoční prodej sladkovodních ryb** a souvisejících služeb;
  - „atd.“ – úplný výčet je v zákoně, v těchto zdrojích neuvedeno.
- **„EET OFF“**, viz 4.4.

---

## 3. Pravidla odeslání

### 3.1 Online (standardní) režim

- Tržbu je nutné evidovat **nejpozději při jejím uskutečnění**, tedy při přijetí platby, nebo při vydání příkazu
  k platbě, pokud byl dřívější [P s.17, s.56; PP str. 5, 33].
- Komunikace probíhá **synchronně**, jednou operací `OdeslaniTrzby` (SOAP 1.1 document/literal, HTTPS TLS 1.2+,
  WS-Security X.509, XML-DSig RSA-SHA256) [P s.42, s.48–49].
- **Mezní doba odezvy** (timeout čekání na potvrzení) se v pokladně nastaví **nejméně na 2 sekundy**, podle
  druhu činnosti a kvality připojení tak, aby „nemařila průběh evidence“ (§ 19 ZoET) [P s.17; PP str. 33].
- Odpověď [P s.47; PP str. 16–17]:
  - `Hlavicka`: `uuid_zpravy` + `dat_prij` (přijetí) nebo `dat_odmit` (odmítnutí);
  - `Potvrzeni`: atribut `pok`, volitelně `test=true`;
  - `Chyba`: atribut `kod`, volitelně `test`, textový obsah;
  - `Varovani`: 0–10×, atribut `kod_varov`, text bez diakritiky, max. 100 znaků.
- **POK** (potvrzovací kód):
  - unikátní pro každou potvrzenou zprávu, **39 znaků**, např. `b3a09b52-7c87-4014-a496-4c7a53cf9125-03`;
  - na playgroundu končí `ff` („Fiktivní Fiktivní“) a **není platný** [PP str. 16; P s.43];
  - příznak `test` se v produkci neuvádí, prázdná hodnota není přípustná [PP str. 16–17].
- Server **podepisuje odpověď** systémovým certifikátem SSSVD. Klient má ověřit podpis a atribut
  **O = Generální finanční ředitelství**; certifikát se může kdykoli změnit při zachování atributů
  [P s.44, s.53].
- Každá odpověď (kladná i záporná) nese HTTP hlavičku **`X-Global-Transaction-Id`**. Doporučuje se ji logovat
  pro komunikaci s podporou [P s.54].

### 3.2 Kontroly, chyby a varování

[P s.50–52]

**Kritické kontroly** (zpráva neprojde, vrací se `Chyba`):

| Kontrola | Popis | Kód |
|---|---|---|
| K2 | XML/UTF-8 | 2 |
| K3 | XSD | 3 |
| K4 | podpis SOAP, cert, CRL | 4 |
| K9 | struktura EIČ poplatníka (kontrola integrity EIČ včetně kontrolní číslice; ověřeno na playgroundu 20. 12. 2026, `46` kap. 0.1) | 6 |
| K10 | velikost > 12 KB | 7 |
| K13 | ADIS vrátil HTTP 400 | 8 |

**Propustné kontroly** (zpráva projde, přidá se `Varovani`):

| Kontrola | Popis | Kód varování |
|---|---|---|
| K5 | EIČ ve zprávě ≠ EIČ v certifikátu | 1 |
| K8 | formát EIČ pověřujícího | 2 |
| K11 | datum tržby > +2 h | 4 |
| K12 | datum tržby výrazně v minulosti | 5 |

**Chybové kódy** [P s.51]:

| Kód | Text (bez diakritiky) | Souvislost |
|---|---|---|
| −1 | Docasna technicka chyba zpracovani – odeslete zpravu pozdeji | neuloženo do DB / bez odpovědi ADIS |
| 0 | Datovou zpravu v overovacim modu se podarilo zpracovat | `overeni=true`, prošly kritické kontroly |
| 3 | XML zprava nevyhovela kontrole XML schematu | K3 |
| 4 | Neplatny podpis SOAP zpravy | K4 |
| 6 | EIC poplatnika ma chybnou strukturu | K9 |
| 7 | Datova zprava je prilis velka | K10 (12 KB) |
| 8 | Datova zprava nebyla zpracovana – technicka chyba/chyba dat | K13 (ADIS HTTP 400) |

Tabulka na P s.51 neobsahuje kód 2, přestože P s.50 ho u K2 uvádí. Jde o „výběr“ [P s.50]; úplný číselník je
v technické specifikaci.

### 3.3 Nedostupnost, dodatečné a opakované zaslání (offline režim)

[P s.17, s.56–57; PP str. 5, 33]

- Při překročení mezní doby odezvy (např. výpadek připojení) se zpráva musí zaslat **bezodkladně po pominutí
  příčiny, nejpozději do 48 hodin od uskutečnění tržby**. **Povinnost zaslat trvá i po uplynutí 48 hodin**
  [P s.57; PP str. 33].
- Opakovat se má **„ne kdykoliv, ale bezodkladně po pominutí příčiny výpadku“**, a to až do obdržení POK
  [P s.57].
- Co se při opakovaném zaslání mění [P s.57; PP str. 33]:
  - **`uuid_zpravy` → nové**;
  - **`prvni_zaslani` → `false` (0)**;
  - **`dat_odesl` → aktuální čas odeslání**;
  - **oblast `Data` se nemění** („tělo původní, hlavička nová“), tedy ani `dat_trzby` ani `porad_cis`.
- Stejný postup platí i v případě, kdy server zprávu přijal, ale POK do pokladny nedorazil [PP str. 5].
- Pro chyby **−1 a 8** FS doporučuje „zopakujte odeslání později“ a **nezahlcujte systém** [P s.53]. Rozpor
  ohledně UUID je popsán v kap. 6.
- Bezdůvodné hromadění a dávkové odesílání zpráv přes centrální server je nepřípustné [PP str. 5].
- Vzor z metodiky [PP str. 33]:

```xml
<!-- 1. pokus (bez odpovědi) -->
<Hlavicka uuid_zpravy="b3a09b52-7c87-4014-a496-4c7a53cf9125" dat_odesl="2027-04-25T15:30:40+02:00" prvni_zaslani="1" />
<Data eic_popl="CZ00000019" id_jednotky="282" id_pokl="25" porad_cis="5616" dat_trzby="2027-04-25T15:30:40+02:00" celk_trzba="350.00" />
<!-- opakované zaslání druhý den -->
<Hlavicka uuid_zpravy="e23e5a5a-08d7-4a08-844d-2b6c6b60621d" dat_odesl="2027-04-26T09:30:40+02:00" prvni_zaslani="0" />
<Data eic_popl="CZ00000019" id_jednotky="282" id_pokl="25" porad_cis="5616" dat_trzby="2027-04-25T15:30:40+02:00" celk_trzba="350.00" />
```

**[náš výklad – důsledky pro Android aplikaci]**

1. Při každé tržbě **vždy proveďte okamžitý první pokus** (`prvni_zaslani=true`) s timeoutem ≥ 2 s, i když
   síť vypadá nedostupná.
2. Nepotvrzené tržby ukládejte do perzistentní fronty jako neměnné `Data`. Každý další pokus dostane novou
   `Hlavicka` (nové UUID, nový `dat_odesl`, `false`).
3. Retry spouštějte při obnovení konektivity (ConnectivityManager callback nebo WorkManager s constraint
   NETWORK), ne periodickým bombardováním. Pro chyby −1 a 8 použijte backoff.
4. Hlídejte 48h lhůtu: upozorněte uživatele, když se tržba blíží 48 h bez POK. Po 48 h ale pokračujte
   v odesílání.
5. Nevyřazujte tržbu z fronty kvůli varování (1, 2, 4, 5). Uložte POK i varování a varování zobrazte [P s.54].
6. Tržby se zprávou odmítnutou kritickou chybou 2, 3, 4, 6 a 7 nelze opravit opakováním stejných dat
   (kód 2 podle úplného číselníku ROZH 3.5.4; místo něj může přijít SOAP Fault nebo žádná odpověď). Vyžadují zásah
   (oprava konfigurace nebo certifikátu). Co s takto odmítnutou tržbou z hlediska lhůty, zdroje neuvádějí.
7. Lze očekávat duplicitní doručení (první pokus přijat, POK nedorazil). FS duplicity páruje podle
   `eic_popl|id_jednotky|id_pokl|porad_cis|dat_trzby|celk_trzba` (ROZH 4), viz `01` kap. 3.

### 3.4 Ověřovací režim (`overeni=true`)

- Slouží jen k testu spojení a nastavení. Data se neukládají, nejde o splnění povinnosti. Úspěch = chyba 0
  [PP str. 6; P s.49, s.51].
- V ostrém provozu atribut vynechat nebo nastavit `false` [P s.54].
- Playground je jiná věc než ověřovací mód: jde o samostatný endpoint, kde POK končí `ff` a není platný
  [P s.43; PP str. 16].

### 3.5 Účtenka, zobrazení zákazníkovi, informační povinnost

**V obou zdrojích neuvedeno.** Konkrétně:

- Povinnost vydat účtenku nebo doklad kvůli EET: **neuvedeno**.
- Povinné náležitosti účtenky (POK, FIK, EIČ, `id_jednotky`, …): **neuvedeno**.
- Povinnost tisknout nebo zobrazovat POK zákazníkovi: **neuvedeno**.
- Povinnost informovat zákazníka (informační oznámení v provozovně apod.): **neuvedeno**.

Co zdroje o dokladech říkají:

- `porad_cis` lze synchronizovat s číslováním dokladů, které je poplatník povinen vystavit **podle jiných
  předpisů**, např. zákona č. 634/1992 Sb., o ochraně spotřebitele [PP str. 9]. Povinnost dokladu tak může
  plynout z jiných zákonů, nikoli z těchto podkladů k EET.
- MOJE EET umožňuje „generování dokladu v PDF“ [P s.34]. V mock-upu je nastavení „vzhled účtenek, způsob
  zaokrouhlování a platba QR kódem“ [P s.35, obrázek].
- POK je součástí **detailního výpisu tržeb** v DIS+ (CSV) [P s.39]. Jeho primárním účelem dle zdrojů je
  potvrzení přijetí zprávy pokladně.
- Zaslání údajů o tržbě **není podáním** a údaje nejsou písemností podle daňového řádu [P s.18].

Toto je nutné ověřit v textu zákona č. 180/2026 Sb. nebo v dalších materiálech FS (viz kap. 6).

---

## 4. Co seminář a metodika říkají o dalších tématech

### 4.1 Evidenční jednotka, oznámení, DIS+

- Pojem evidenční jednotky (EJ) [P s.11–12; PP str. 7–8]:
  - jde o materiální vymezení provozovny v širším smyslu;
  - poplatník může mít více EJ a rozlišit jimi segmenty činnosti;
  - rozhoduje, zda v dané EJ dochází ke kontaktní platbě (e-shop + výdejna, řemeslník + montáž, pizzerie
    + rozvoz).
- **Oznamovací povinnost** [P s.13]:
  - Před získáním certifikátu je nutné v DIS+ oznámit **všechny** EJ, pokud v alespoň jedné probíhají evidované
    tržby.
  - Oznamuje se:
    - identifikace a druh EJ;
    - převažující druh činnosti;
    - zda se v EJ uskutečňují evidované tržby;
    - zda EJ eviduje v nepřímém zastoupení.
  - Změny je nutné oznámit **do 15 dnů**.
- **Postup v DIS+** [P s.28–29]:
  - přihlášení do DIS+;
  - **Aktivace EET** (tlačítko nebo banner; může ji provést poplatník nebo jím pověřená osoba);
  - zpřístupní se oblast EVIDENCE TRŽEB;
  - v části **Správa evidenčních jednotek** založit alespoň jednu EJ (lze i import ze souboru);
  - požádat o **pokladní certifikát** na portálu CA EET.
  - Ukončit EET lze; poplatník přitom neztrácí přístup k součtům a výpisům a lze znovu aktivovat [P s.28].
- Číslo EJ (`id_jednotky`) přiděluje správce daně automaticky a najdete ho v detailu nebo přehledu EJ v DIS+
  [PP str. 7].
- Při přímém zastoupení zakládá EJ zastoupený; při nepřímém zastoupení a pověření ji zakládá zástupce,
  resp. pověřený [PP str. 19–21].
- Pověřující poplatník může mít povinnost oznamovat EJ, přes které jdou jiné než evidované tržby
  (např. jeho web) [PP str. 21].

### 4.2 Certifikáty

[P s.31–32, s.44–45; PP str. 34]

- **Pokladní certifikát:**
  - vydává CA EET poplatníkovi;
  - RSA 2048, **CN = EIČ**, KeyUsage digitalSignature + nonRepudiation;
  - platnost **366 dnů** [P s.44], resp. „1 rok“ [P s.32];
  - stahuje se jako PKCS#12 (.p12) včetně soukromého klíče, kořenového a mezilehlého certifikátu [P s.32].
- Jeden certifikát lze použít pro **jedno nebo více** pokladních zařízení [P s.31].
- **API CA EET** umožňuje automatickou obnovu před koncem platnosti [P s.32].
- Správa certifikátů (generování, zneplatnění, přehled žádostí) je dostupná z DIS+ [P s.31].
- Hierarchie: Root CA (RSA 4096, 10 let) → SubCA (RSA 2048, 4 roky) → pokladní certifikát.
  OID politiky: PROD `1.2.203.19122063.10.1.102.x.y`, PG podle skutečných certifikátů `…10.2.102.*`
  (`02` kap. 2.2, 4.3; PG-CZ 3.1.5). **Rozpor:** snímek [P s.45] uvádí pro PG `…10.4.102.x.y`.
  **[naše]** Aplikace v PG akceptuje oba tvary a prostředí certifikátu určuje primárně podle vydavatele
  (`02` kap. 2.1, `16` kap. 5.10); produkční OID ověřit (`16` kap. 13 O8).
- **SSL certifikát serveru:** komerční EV (DigiCert), **bez klientské TLS autentizace**. Kontrolovat atributy
  (CA, typ EV, doména) [P s.44].
- **Cloud:** odesílání přes server poskytovatele je možné. Soukromý klíč však musí být chráněn (§ 14 ZoET)
  a odpovědnost zůstává poplatníkovi. Svěření certifikátu samo o sobě nezakládá zastoupení [PP str. 34].

### 4.3 Pověřování a zastoupení

Shrnuto v 1.4 [P s.23, s.71–77; PP str. 18–24]:

- Při **přímém zastoupení** nese plnou odpovědnost zastoupený.
- Při **nepřímém zastoupení** nese plnou odpovědnost zástupce (§ 9 ZoET).
- Při **pověření** (§ 10 ZoET) odpovídá pověřený. Pověřující se však odpovědnosti za evidenci nezbavuje
  (sdílená odpovědnost) [PP str. 21].
- Pověřující vidí součty v DIS+ a může žádat o detailní výpis [PP str. 22].

### 4.4 „EET OFF“

[P s.16]

- Poplatník v **paušálním režimu** se může zprostit evidenční povinnosti, pokud zvolí zvýšení paušální zálohy
  o přirážku **1 400 Kč**.
- Podmínky:
  - **první pásmo** paušálního režimu;
  - příjmy ze samostatné činnosti za předchozí období **≤ 1 mil. Kč**;
  - **včasné oznámení** přihlášení k přirážce.
- Za jaké období se přirážka platí (měsíc?), lhůta pro oznámení a postup při překročení limitu: **neuvedeno**.

### 4.5 MOJE EET

[P s.33–35]

- Bezplatná responzivní webová aplikace FS pro evidenci tržeb. Vyžaduje propojení s DIS+.
- Je určena pro **malé podnikatele: max. 2 EJ, max. 2 zaměstnanci**.
- Nabízí katalog zboží a služeb a **doklad v PDF**.
- Mock-upy [P s.35, obrázek] ukazují:
  - registraci e-mailem, Identitou občana, Google nebo Apple;
  - propojení s DIS+ jednorázovým odkazem nebo QR;
  - nastavení dokladů a plateb (vzhled účtenek, zaokrouhlování, **platba QR kódem**);
  - správu pracovníků;
  - seznam tržeb s čísly typu `EJ11_12345/2026` a zápornými částkami.
- Spuštění: na snímku termínů je u bloku „Pokladní zařízení a systémy (MOJE EET / HW poplatníka)“ datum
  **1. 12. 2026** [P s.40, obrázek]. Přesný význam tohoto data neuvedeno.
- [náš výklad: MOJE EET je přímý „konkurent“ naší aplikace pro stánkaře. Odlišit se můžeme offline režimem.
  Jak MOJE EET řeší výpadek spojení, zdroje neuvádějí.]

### 4.6 Příjem a zpracování na straně FS, výstupy pro poplatníka

[P s.37, s.39, s.42–43]

- Transakční systém EET provede kontroly, uloží data do ADIS, vrátí POK nebo chybu a předá data
  ke zpracování [P s.37, s.42].
- Řešení je technologicky neutrální: přímé napojení pokladny i serverové řešení [P s.37].
- Výstupy pro poplatníka [P s.39]:
  - v DIS+ (MOJE daně, sekce EVIDENCE TRŽEB) jsou **součty tržeb** s filtry;
  - lze požádat o **detailní výpis** za období a EJ;
  - výpis obsahuje všechny položky zprávy **včetně POK** a stahuje se jako **CSV**.
- Endpointy [P s.43]:

| Prostředí | Endpoint | Dostupnost | Min. datum tržby | Poznámka |
|---|---|---|---|---|
| **Playground** | `https://pg.trzbyeet.gov.cz/eet/services/EETServiceSOAP/v4` | 24×7, 99,5 % ročně | `01.07.2026 20:00` | jen pro vývojáře, POK neplatný |
| **Produkce** | `https://trzbyeet.gov.cz/eet/services/EETServiceSOAP/v4` | 24×7, 99,99 %, kritická závada do 4 h | `01.01.2027 20:00` (přechod 01.11.2026) | HA 2 DC SPCSS Active-Active, DNS balancing |

- Rozhraní a verze [P s.43, s.49]:
  - Verze rozhraní je **4.1**. Souběh nové a předchozí verze je podporován (od 4.0).
  - Nové verze se zveřejňují na eet.gov.cz.
  - SOAPAction: `http://fs.gov.cz/eet/OdeslaniTrzby`.
- DNS [P s.43, s.53–54]:
  - Používejte vždy DNS jméno a respektujte TTL.
  - IP adresa se mění; napevno zadaná IP rozbije HA a failover.
- Podpis [P s.48, s.54]:
  - WS-Security 1.0, `BinarySecurityToken` (X.509v3 Base64), XML-DSig 1.1;
  - podepisuje se **jen `soapenv:Body` s `wsu:Id`** přes `ds:Reference`;
  - exkluzivní C14N s PrefixList `soapenv v4`, RSA-SHA256, digest SHA-256;
  - podpis celé obálky vede k **chybě 4**.
- Limit velikosti SOAP zprávy je **12 KB** (chyba 7) [P s.49, s.54].
- Texty zpráv jsou **bez diakritiky** [P s.52, s.54].

### 4.7 Harmonogram

[P s.4–5, s.40]

| Datum | Událost |
|---|---|
| 4. 5. 2026 | schválení vládou |
| 11. 5. 2026 | předložení PS (sněmovní tisk 189/0) |
| 5. 6. 2026 | zveřejnění technické specifikace (eet.gov.cz) |
| 23. 6. 2026 | workshop pro vývojáře |
| červenec 2026 / 1. 7. 2026 | Playground |
| konec října / listopad 2026 | vyhlášení zákona ve Sbírce (v PP již uveden jako č. 180/2026 Sb. [PP str. 2]) |
| **1. 11. 2026** | předsunutá účinnost přípravných ustanovení (stažení certifikátu, oznámení EJ); CA EET a DIS+ (P s.40) |
| listopad 2026 | DIS+ – certifikáty, EJ |
| 1. 12. 2026 | „Pokladní zařízení a systémy“ / MOJE EET (P s.40, obrázek) |
| **1. 1. 2027** | účinnost, **povinnost evidovat pro všechny, bez fázování**; produkce |
| leden 2027 | „pilotní“ provoz (obsah neuvedeno) |

### 4.8 Testování

[P s.41–45, s.53; PP str. 2, 16]

- **Playground** je určen výhradně pro vývojáře. POK končí `ff` a není platný. Odpověď nese `test=true`.
- Na PG se používají sdílené testovací .p12 pro tři EIČ: `CZ8551015704` (FO s RČ), `CZ00000019` (PO),
  `CZ683555118` (VČP) [P s.45].
- FS doporučuje otestovat všechny identity (FO, PO, VČP) včetně pověření (`eic_poverujiciho`,
  `povereni_vice_popl`) [P s.53].
- `overeni=true` slouží k ověření spojení i v produkci [PP str. 6].
- Certifikace pokladního SW nebo schvalovací proces: **neuvedeno**.

### 4.9 Kontroly FS a sankce

- Kontrolní činnost FS (místní šetření, kontrolní nákupy, …): **neuvedeno**. Zdroje jen zmiňují:
  - „orgány příslušné k prověřování plnění povinností podle ZoET“, které akceptují určité postupy
    [PP str. 25–26];
  - kontrolní postup správce daně při rozdílu mezi evidovanými tržbami a příjmy [PP str. 22];
  - povinnost **prokázat logickou řadu** pořadových čísel [PP str. 10];
  - potřebu dbát na nastavení času kvůli „prověřování včasného plnění evidenční povinnosti“ [PP str. 10].
- **Sankce (pokuty, uzavření provozovny): neuvedeno.**

### 4.10 FAQ / dotazy vývojářů

- Prezentace má v obsahu bod „05 Dotazy“ [P s.2], **odpovědi ale v podkladech nejsou** (neuvedeno).
- Praktické FAQ-like body jsou na snímcích „Doporučení pro vývojáře“ [P s.53] a „Časté chyby při integraci“
  [P s.54]:
  - podpis nad celou obálkou → chyba 4;
  - zpráva nad 12 KB → chyba 7;
  - ignorování varování;
  - špatné kódování diakritiky;
  - záměna módů;
  - napevno zadaná IP;
  - logování `X-Global-Transaction-Id`.

---

## 5. Rozdíly oproti EET 1.0

Co uvádějí zdroje:

- **Vypuštěn BKP, příznak běžného/zjednodušeného režimu a položky DPH** [P s.22]. Metodika potvrzuje, že
  zpráva neobsahuje údaje o DPH [PP str. 4].
- **PKP:** zdroje ho nikde nezmiňují. Datový model [P s.46] obsahuje jen položky z kap. 1, žádný PKP ani BKP.
  Autenticita zprávy se zajišťuje **podpisem celého SOAP Body pokladním certifikátem** (WS-Security, XML-DSig)
  [P s.48]. [náš výklad: podpis na straně pokladny tedy zůstává, ale jen jako podpis zprávy. Samostatný
  PKP/BKP kód pro účtenku ve zdrojích není.]
- **Potvrzení = POK** (39 znaků, formát `UUID-xx`) [PP str. 16]. Slovo **FIK** se objevuje jedinkrát, a to
  ve spojení „potvrzení (FIK/POK)“ [P s.42]; všude jinde se mluví jen o POK [P s.37, s.42, s.57; PP str. 16].
- **Kontaktní platba** zahrnuje i bezhotovostní formy (karta, QR, převod, inkaso), pokud je platba kontaktní
  [P s.9–10].
- **Žádné fázování**: start 1. 1. 2027 pro všechny [P s.4].
- Nové pojmy a mechanismy: „EET OFF“ [P s.16], MOJE EET [P s.34], evidenční jednotka místo „provozovny“
  s automaticky přiděleným číslem [P s.11; PP str. 7], EIČ místo DIČ [P s.20], pověření více poplatníky
  [P s.22].
- **Mezní doba odezvy „nejméně 2 sekundy“** [P s.17; PP str. 33].
- 48h lhůta pro dodatečné zaslání [P s.17].
- Rozhraní v4 (namespace `…/schema/v4`), pokladní certifikát od nové CA EET (EETv2 NCA) [P s.45, s.48].

Ostatní srovnání s EET 1.0 (např. srovnání lhůt nebo formátu FIK v EET 1.0, povinnost tisku FIK/BKP na účtenku
v EET 1.0) zdroje neobsahují: **neuvedeno**.

---

## 6. Otevřené otázky a nejasnosti

1. **UUID při opakovaném zaslání – rozpor.**
   - P s.53 doporučuje pro chyby −1 a 8 opakovat „se stejným UUID a prvni_zaslani=false“.
   - P s.57 a PP str. 5 a 33 vyžadují nové UUID („UUID nesmí být použito opakovaně“).
   - [náš výklad: řídit se metodikou PP (novější, 5. 10. 2026, a výslovná), tedy vždy nové UUID. Rozhodnuto
     v `26` D4.]
2. **Účtenka, POK na dokladu a informování zákazníka** – v obou zdrojích neuvedeno. Je nutné dohledat v zákoně
   č. 180/2026 Sb. nebo v dalších materiálech na eet.gov.cz. Zásadní pro UI stánkové aplikace.
3. **`prvni_zaslani` u tržby přijaté v úplném offline režimu.** Pokud zařízení odeslat vůbec nemohlo, je první
   skutečné odeslání `true`, nebo `false`? Zdroje mluví o „prvním pokusu“ [PP str. 5]. Doporučení:
   při tržbě vždy provést pokus a pak ho označit jako proběhlý. Rozhodnuto v `26` D7 (`true`, dokud žádný
   pokus neopustil zařízení, R24).
4. **Duplicitní doručení** (zpráva přijata, POK ztracen, odeslána znovu): **vyřešeno** v popisu rozhraní –
   FS páruje podle `eic_popl|id_jednotky|id_pokl|porad_cis|dat_trzby|celk_trzba` (ROZH 4), viz `01` kap. 3.
   Metodika a seminář to neuvádějí.
5. **Rozsah `id_jednotky`:** 1–999999999 [P s.46] oproti „dvou- až devítimístnému číslu“ [PP str. 7]. Pro
   validaci vycházet z XSD.
6. **„Min. datum tržby 01.01.2027 20:00 (přechod 01.11.2026)“** [P s.43]: co se stane s tržbou 1. 1. 2027
   v 0:00–20:00? Jde o hodnotu v UTC, nebo o chybu na snímku? Co znamená „přechod 01.11.2026“? Jak bude
   produkce reagovat na `dat_trzby` před tímto datem (chyba, nebo varování)? Neuvedeno.
   Stejný rozpor je u playgroundu: seminář 01.07.2026 20:00 [P s.43] vs. přístupové informace 01.07.2026 00:00.
   Přístupové informace uvádějí 0:00 pro obě prostředí a kontrola je jen propustná (varování 5), viz `00`
   Rozpory bod 2 a `02` kap. 1.1. Rozhodnuto v `26` D8 (0:00 místního času).
7. **Ověřovací mód:** PP str. 6 říká, že se POK nezasílá (vrací se chyba 0). P s.54 hovoří o tom, že „POK není
   platný“. Pravděpodobně jde o nepřesnost snímku; ověřit na PG.
8. **Kód chyby 2** (K2 – XML/UTF-8) je na P s.50, ale chybí v tabulce kódů na P s.51. Úplný číselník je
   v technické specifikaci.
9. **Chování při kritické chybě (2, 3, 4, 6, 7)** u tržby v ostrém provozu: je tržba „zaevidována“? Jak splnit
   lhůtu? Neuvedeno.
10. **„Pilotní“ provoz v lednu 2027** [P s.5]: zda jde o mírnější přístup ke kontrolám, nebo jen o technický
    pilot, neuvedeno.
11. **EET OFF:** periodicita přirážky 1 400 Kč, lhůta oznámení a vztah k již registrovaným EJ – neuvedeno.
12. **Sankce a kontroly** – neuvedeno.
13. **Formát data a času:** PP str. 5 uvádí „rrrr:mm:dd“ (zjevný překlep). Kotvou jsou příklady
    `2027-04-25T15:30:40+02:00` a XSD. Příklad `T9:10:27` na PP str. 28 je neplatný.
14. **Přesná množina povolených znaků** pro `id_pokl` a `porad_cis` („vybrané speciální znaky“) – v těchto
    zdrojích neuvedeno, převzít z XSD. Příklady obsahují `/`, `-`, `_` a mezeru („POKLADNA 1“).
15. **Platnost certifikátu:** „1 rok“ [P s.32] oproti „366 dnů“ [P s.44]. Prakticky totéž, ale pro plánování
    obnovy přes API CA EET je potřeba přesné datum z certifikátu.
16. **QR platba a čas tržby:** `dat_trzby` = „vydání příkazu k platbě“ [PP str. 10]. U okamžité QR platby
    (zákazník potvrdí v bankovní aplikaci) není z pohledu stánku jasné, kdy přesně příkaz vznikl. Zdroje
    neřeší, zda stačí čas, kdy prodavač platbu potvrdí. Neuvedeno. Rozhodnuto v `26` D5 (čas „Zaplaceno“).
17. **Retry backoff:** konkrétní doporučené intervaly opakování neuvedeno, jen „bezodkladně po pominutí
    příčiny“ a „nezahlcujte systém“ [P s.53, s.57].
