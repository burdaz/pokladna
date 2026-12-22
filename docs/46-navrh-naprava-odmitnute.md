# 46 – Návrh: oprava a odeslání odmítnuté tržby

> **ODLOŽENO (autor 20. 12. 2026): oprava se nestaví, chybnému EIČ se předchází** (kap. 0). Zbytek dokumentu je návrh v1 pro případ, že by byla někdy potřeba; před použitím zapracovat připomínky z kap. 0.3.

## 0. Výsledek ověření a rozhodnutí

### 0.1 Co FS odmítá (playground 20. 12. 2026, `PlaygroundIT.odpovediNaEicKterePustiNastaveni`, certifikát `CZ00000019`)

| `eic_popl` / změna | Odpověď FS |
|---|---|
| `CZ683555118`, `CZ25596641` (správný součet, cizí) | přijato, varování 1 |
| `CZ12345678`, `CZ99999999` (8 číslic, špatný součet) | **chyba 6** „EIC poplatnika ma chybnou strukturu“ |
| `CZ999999999` (9 číslic), `CZ1234567890`, `CZ0000000000` (10 číslic) | **chyba 6** |
| jiná `id_jednotky` | přijato, varování 6 |
| jiná `id_pokl` | přijato bez varování |

Chybové odpovědi mají HTTP 200, `test=true` a `uuid_zpravy`. Pro PRODUKCI je to předpoklad, ne důkaz.

### 0.2 Rozhodnutí

- Jediné odmítnutí, které by oprava údajů napravila, je EIČ s chybnou kontrolní číslicí. Cizí EIČ ve správném tvaru, jednotku i pokladnu FS přijme; taková tržba je konečná a řeší se stornem. Kódy 2, 3, 7 a Fault znamenají chybu aplikace a čekají na její novou verzi.
- **EIČ s chybným kontrolním součtem nejde uložit**, pokud ho přesně tak nemá aktivní certifikát (FS ho poplatníkovi vydala, naše pravidlo ho nesmí zablokovat). U 9 číslic součet neznáme, zůstává varování při neshodě s certifikátem.
- `26` D1 (varianta a) platí dál jako způsob, kdyby se oprava stavěla.

### 0.3 Připomínky z posouzení návrhu v1 (oponent, bezpecak, kontrolor-eet; nic blokujícího)

- Opravovat jen EIČ, jen po jedné tržbě; bez hromadné opravy a změny konce dávky.
- Fronta opravená Data jen přečte, bajtovou shodu kontrolovat při zápisu a ve validátoru obnovy; nečitelná oprava = pokus `SESTAVENI`, nikdy tiché přeskočení.
- Po nejistém pokusu (timeout, Fault) nabídnout opravu až po druhém odmítnutí, jinak hrozí dvojí evidence.
- Nové EIČ musí souhlasit s certifikátem. Verze se zápisem opravy musí mít vyšší `versionCode` než předchozí (starší by ze zálohy poslala původní Data).

**Verze 1, 20. 12. 2026 – návrh architekta, čeká na `oponent`, `bezpecak`, `kontrolor-eet` a schválení autorem.**

**Vazby:** `26` D1 · `16` kap. 4.6, 5.2–5.4, 8 · `28` kap. 5.4 · `34` U21 · `35` kap. 7.3 · `43` kap. 2.4–2.7 · kód: `fronta/RepozitarFronty.kt`, `fronta/AuditFronty.kt`, `prodej/DataTrzby.kt`, `zaloha/ValidatorEvidence.kt`.

**Rozhodl autor (neměnit):** varianta (a) z `26` D1 – stejné `porad_cis`, původní `dat_trzby` a částka, opravená Data, `prvni_zaslani=false`. Opravit jde jen EIČ, jednotku a pokladnu podle Nastavení, případně tvar Dat novou verzí aplikace. Nejdřív se nabízí „Zařadit znovu“ se stejnými Daty.

## 0. Shrnutí

1. **Bez změny schématu.** Tržba zůstane jedním řádkem. Opravená Data se uloží celá do neměnného auditu (`udalost`, typ `ZASAH_ODMITNUTA`, detail `oprava;…`) a fronta pošle je místo původních.
2. **Hlavní důvod:** jedna tržba = jeden řádek, takže se nemá co počítat dvakrát a `prvni_zaslani=false` vyjde samo. U druhého řádku by trigger `pokus_vznik` vynutil `true`, a vyměnit ho seznam v `tools/ci` nedovoluje.
3. **Data se mění jen při přechodu `ODMITNUTA` → `CEKA`.** Čekající, nejistá ani potvrzená tržba se opravit nedá.
4. Historie, součty, uzávěrka, storno, lhůty, úplnost ročního exportu i obnova ze zálohy fungují beze změny. Upraví se jen místa, která čtou EIČ, jednotku, pokladnu nebo Data (kap. 4).
5. Tři PR, dohromady asi 3,5 dne. Před prvním krátké ověření na playgroundu (kap. 6).

## 1. Volba cesty

| | **A: audit s opravenými Daty (doporučeno)** | B: migrace v1 → v2, nový řádek `trzba` |
|---|---|---|
| Schéma | beze změny, otisk v1 platí | první `.sqm` vůbec, nový otisk, `2.db` |
| `prvni_zaslani=false` | samo, pokusy patří téže tržbě | `pokus_vznik` u nového řádku vyžaduje `true`; není vyměnitelný, muselo by se ustoupit z pojistky evidence |
| Dvojí započtení | nemůže vzniknout | asi 20 dotazů, trigger `export_dat_vznik` a validátor musí nahrazený řádek vynechat; zapomenuté místo = dvojí tržba |
| Uzávěrka | řádek zůstává ve své směně | nový řádek spadne do pozdější směny |
| Storno, položky, účtenka | beze změny (vazba na `trzba.id`) | přesměrovat nebo zkopírovat |
| Obnova | záloha nese audit sama | navíc obnova v1 do v2 (od PR 2 podle `48` kap. 4.1 ji obnova umí) |
| Původní Data | beze změny v `trzba.data_xml` | totéž |
| Co hlídá DB | audit nejde změnit ani smazat; `ODMITNUTA` → `CEKA` jen s auditem (`trzba_znovu_audit`); potvrzení jen s přijatým pokusem a v produkci s ověřeným podpisem | navíc CHECK shody opravených Dat se sloupci |
| Co hlídá jen kód | **shodu čísla, času a částky v opravených Datech s řádkem** (kap. 2.1) | vyloučení nahrazených řádků v dotazech |
| Velikost | asi 3,5 d | asi 8–10 d |

**Nevýhoda A:** u opravené tržby nesou `trzba.eic_popl`, `id_jednotky`, `id_pokl` a `data_xml` původní hodnoty. Kdo potřebuje údaje odeslané na FS, musí jít přes jediný objekt `OpravaDat`. Cesta není slepá: audit obsahuje vše, z čeho by se daly případné sloupce doplnit pozdější migrací.

**Zavržené A2 (tabulka `nastaveni`, jako `doslani.*` v `43` kap. 3.4):** záznam jde přepsat a POK by nechránily triggery.

### 1.1 Co by obnášela varianta B (pro úplnost)

```sql
-- 1.sqm, jen náčrt
ALTER TABLE trzba ADD COLUMN nahrazuje_trzba_id INTEGER REFERENCES trzba (id);
DROP INDEX trzba_porad_cis;
CREATE UNIQUE INDEX trzba_porad_cis ON trzba (porad_cis) WHERE nahrazuje_trzba_id IS NULL;
CREATE UNIQUE INDEX trzba_nahrazuje ON trzba (nahrazuje_trzba_id) WHERE nahrazuje_trzba_id IS NOT NULL;
-- nový trigger: náprava jen ODMITNUTA tržby, stejné číslo, čas, částky, typ a vazba storna
-- výměna trzba_storno, export_dat_vznik; pokus_vznik (dnes NEvyměnitelný) kvůli prvni_zaslani
```

- Index „nad nenahrazenými tržbami“ z `26` D1 takto napsat nejde: podmínka částečného indexu nesmí obsahovat poddotaz a řádek sám neví, že byl nahrazen. Proto kořen + lineární řetěz.
- **Otevření a selhání:** snímek `VACUUM INTO`, kontrola otisku v1, migrace v transakci, audit a `quick_check` už existují (`SpravaSchematu.kt`, `22` kap. 7). Chyba = `MigraceSelhala`, rollback, DB zůstane v1 a aplikace neprodává, dokud nevyjde oprava. Se skutečnou migrací to nikdy neběželo.
- **Obnova:** v1 do v2 by migrovala kopii `.tmp` po kontrole otisku v1 a před přípravou (`43` kap. 2.4), validátor by musel umět obě verze. V2 do starší aplikace odmítne `NovejsiVerze`, to je hotové.
- **CI:** záznamy výměn v `kontrola-sql-povoleno.txt`, `verifyMigrations`, test upgradu se vzorovou DB v1.

První migrace přijde s funkcí, která ji opravdu potřebuje. Řádek `vymenitelny trzba_porad_cis` v seznamu zůstává.

## 2. Operace v `core`

### 2.1 Záznam opravy

```
ZASAH_ODMITNUTA  oprava;trzba=<id>;pokus=<p>;data=<v4:Data … />
p = max(id) pokusů v okamžiku opravy; data jsou vždy poslední (id_pokl smí obsahovat středník)
```

- **Platná Data tržby** = `data` z poslední opravy, jinak `trzba.data_xml`. Pokus s `id > p` poslal Data z opravy s největším takovým `p`, takže je zpětně zřejmé, co který pokus odeslal.
- Serializují se **jednou** při opravě přes `DataTrzby.sestav` a pak se nemění. Pravidlo „Data se při opakování nemění“ platí dál, oprava je jediná výjimka (`26` D1).
- Číslo, čas a částka se berou **z řádku tržby**, nikdy od volajícího.
- Čte a zapisuje je jediný objekt `OpravaDat`. Při čtení znovu sestaví Data z řádku a z EIČ, jednotky a pokladny v záznamu a porovná je bajtově. **Neshoda nebo nečitelný záznam = `LOKALNI_CHYBA`/`SESTAVENI`** (blokace `SYSTEMOVA`); původní Data se místo opravených nikdy nepošlou.
- Nový čtecí dotaz **nesmí** mít řez „jen po poslední obnově“, který má `posledniTypuSPrefixem`: oprava platí i po obnově ze zálohy.
- Audit fronty dosud EIČ ani Data nenesl (`AuditFronty.kt`). Výjimka je vědomá: táž DB je má v `trzba`, export detail nevypisuje a do logu nejde. [posoudí `bezpecak`]

### 2.2 Rozhraní

```kotlin
enum class PoleOpravy { EIC, ID_JEDNOTKY, ID_POKL }
data class ZmenaPole(val pole: PoleOpravy, val z: String, val na: String)   // toString bez hodnot

// DetailTrzby: nabidkaOpravy: List<ZmenaPole> (prázdná = nenabízet), opravy: List<ProvedenaOprava>
// EetFronta:
suspend fun opravit(id: TrzbaId, zmeny: List<ZmenaPole>): ZasahVysledek        // nově i ZmeniloSe
suspend fun nabidkaOpravyEic(): List<SkupinaOpravy>                            // staré EIČ, nové EIČ, počet
suspend fun opravitEicVse(skupiny: List<SkupinaOpravy>): HromadnyZasah
```

### 2.3 Jedna transakce

```
opravit(id, zmeny):
  tržba není ODMITNUTA                                  → NeniCo
  platna = OpravaDat.platnaData(id)
  některá změna nesedí (z ≠ platná, na ≠ Nastavení)     → ZmeniloSe      (údaje se změnily pod dialogem)
  nova = DataTrzby.sestav(platné údaje + zmeny, porad_cis, dat_trzby, celk_trzba z řádku)
  nova == null → Chyba;  nova == platna                 → NeniCo
  audit 'oprava;trzba=;pokus=;data='
  audit 'trzba=;pokus='                                 poslední, oprávnění pro trzba_znovu_audit
  UPDATE ODMITNUTA → CEKA (stávající znovuZaradit), právě 1 řádek
po commitu: stávající zaradPoZasahu (RUCNE), stavTrzby ukáže výsledek
```

Hromadná oprava dělá totéž pro všechny vybrané tržby v jedné transakci. Původní řádek se mění jen ve stavu.

### 2.4 Fronta, blokace, lhůty

| Oblast | Chování |
|---|---|
| Pokusy | pokračují u téže tržby, historie zůstává; `prvni_zaslani=false` podle `pokus_vznik` |
| T4 | v transakci ověří, že se platná Data od načtení nezměnila, jinak pokus nevznikne (`UzOdeslano`) |
| `EIC` | porovnává EIČ, se kterým **ten pokus** odešel (kap. 2.1), ne sloupec tržby. Změna EIČ v Nastavení blokaci uvolní jako dnes; odmítne-li FS i opravené Data kódem 6, blokace vznikne znovu |
| `SYSTEMOVA` | beze změny; oprava ji neuvolní, uvolní ji aktualizace nebo „Zkusit znovu“ ve Stavu EET |
| Konec dávky | **změna:** kód 6 u tržby, jejíž EIČ se liší od Nastavení, dávku neukončí. Jinak by se po opravě EIČ každá čekající tržba se starým EIČ odmítla až při dalším spouštěči |
| 24 h / 48 h | dál od původního `dat_trzby`; po 48 h se posílá také |
| Znovu odmítnuto | běžné `ODMITNUTA`; „Zařadit znovu“ pošle **poslední opravená** Data, další oprava je možná, jen když se zase liší |
| Kód 4 a opakovaná 8 | tržba je `CEKA`, oprava se nenabízí |
| Varování počtu tržeb s jiným EIČ | `neodeslaneEic` a `neodeslaneJinyEic` počítají s platným EIČ |

### 2.5 Storno

Beze změny: vazba je na `trzba.id`, číslo zůstává. Opravit jde prodej i storno samostatně (obojí je tržba s vlastním číslem). Byl-li odmítnutý prodej mezitím stornován a storno FS přijala, prodej se má opravit také, jinak by v evidenci zbyla jen záporná částka. [ověří `kontrolor-eet`]

### 2.6 Dvojí zaevidování

FS páruje podle šestice EIČ, jednotka, pokladna, číslo, čas, částka (`26` D4). Změna kteréhokoli ze tří opravovaných údajů je pro FS **jiná tržba**.

| Situace | Ochrana |
|---|---|
| Předchozí pokus mohl dojít a odpověď se ztratila | tržba je `CEKA`, opravit nejde; posílají se táž Data, dokud FS nerozhodne |
| Po nejistém pokusu přišlo odmítnutí týchž Dat | FS tatáž Data odmítá, dřív je tedy přijmout nemohla (kontroly jsou nad obsahem) |
| **Podvržené nebo chybné odmítnutí** (odpověď není podepsaná, `19` B-3) | musel by selhat i TLS; první nabídka je „Zařadit znovu“: kdyby FS tržbu měla, vrátí POK. Zbytkové riziko **přijmout**, náprava storno po kontrole v DIS+ |
| Obsluha tržbu už zaevidovala novým prodejem (prozatímní postup v `42` kap. 3) | varování v dialogu; radu v `42` změnit s vydáním |
| Tatáž tržba opravená na starém i obnoveném telefonu | při stejných údajích stejná šestice, FS ji spojí |

Povinné „nejdřív Zařadit znovu“ nenavrhuji: u kódu 6 jen přidá krok, který určitě selže.

## 3. Kdy se oprava nabídne

- Tržba je `ODMITNUTA` a aspoň jeden ze tří údajů v platných Datech se liší od Nastavení.
- **EIČ** je předvybrané jen u kódu 6, **jednotka a pokladna nikdy** [Q1]. Důvody: stánkař mohl mezitím změnit místo a starší tržba patří pod původní jednotku; po úřední změně EIČ patří starší tržba pod původní EIČ (`26` D2).
- **Hromadně** jen EIČ, jen tržby s posledním odmítnutím kódem 6 a s jiným EIČ než v Nastavení.
- **Kódy 2, 3, 7 a Fault** jsou v praxi chyba aplikace. Dnes existuje jediný tvar Dat, takže bez rozdílu v údajích zůstává jen „Zařadit znovu“. Podmínka `nova ≠ platna` s novým tvarem počítá; jeho nabídku, text a rozlišení ve validátoru přidá až PR, který tvar Dat změní (viz komentář v `DataTrzby.kt`).

## 4. Dopady

| Oblast | Změna |
|---|---|
| Historie, součty, uzávěrka, roční export (úplnost) | žádná; tržba je stále jeden řádek. `eet_odmitnuto` ve starší uzávěrce je snímek své doby |
| Detail | `nabidkaOpravy`, `opravy` (čas a změny) |
| CSV | `eic_popl`, `id_jednotky`, `id_pokl` = **platné** hodnoty (opravy s `udalost.id ≤ udalostMax`, načtené jednou). Původní jsou v `info` řádku `CISLO`: `oprava=<počet>;eic=<původní>;jednotka=<původní>;pokladna=<původní>`. Sloupce ani verze formátu se nemění, doplní se `35` kap. 7.3 |
| `verify_export.py` | `info` u `CISLO` je prázdné, nebo přesně v tomto tvaru; + samotest |
| Účtenka (U21) | jednotka, pokladna a případné EIČ z platných Dat, POK z tržby, pořadí vydání beze změny. Řetěz kořen/poslední článek odpadá |
| Záloha | formát beze změny, opravy jsou v `udalost` |
| Obnova | oprava se převezme se souborem. Validátor dostane pravidlo `oprava_dat`: tržba existuje, `p ≤ max(pokus)`, poslední pokus tržby do `p` je `ODMITNUTO` s kódem ≠ 4, Data bajtově odpovídají řádku a údajům v záznamu. Záloha s opravou jde jen do stejné nebo novější aplikace (`NovejsiVerze`, hotovo) |
| Doslání Z2 (`43` kap. 3.2) | **požadavek:** ze zdroje číst platná Data, ne `trzba.data_xml` |
| Zkušební režim (`45`) | netýká se, nic neodesílá |
| `tools/ci` | beze změny: zápis auditu už smí `AuditFronty.kt`, `znovuZaradit` `RepozitarFronty.kt`, čtení cizí DB `CteniZdroje.kt` |

## 5. UI

**Detail odmítnuté tržby:** první tlačítko [Zařadit znovu] (dnešní), pod ním [Opravit a odeslat], jen když je co opravit. U kódu 6 bez rozdílu místo tlačítka: „Je-li EIČ špatně, opravte ho v Nastavení › Údaje pokladny. Potom půjde tržba opravit tady.“

> **Opravit a odeslat tržbu?**
> FS tržbu odmítla, není zaevidovaná. Odešle se znovu pod stejným číslem {číslo}, s původním časem a částkou. Změní se jen zaškrtnuté údaje:
> ☑ EIČ: {původní} → {nové}
> ☐ Evidenční jednotka: {původní} → {nová}
> ☐ Pokladna: {původní} → {nová}
> Měňte jen údaj, který byl při prodeji zapsaný špatně. Pokud jste mezitím změnili místo prodeje nebo vám úřad změnil EIČ, nechte původní.
> Neopravujte tržbu, kterou jste už zaevidovali novým prodejem, byla by v evidenci dvakrát.
> [Opravit a odeslat] [Zrušit]

Bez zaškrtnutého údaje je tlačítko neaktivní.

**Historie, filtr Odmítnuto:** „Opravit EIČ u odmítnutých ({n})“ →

> **Opravit EIČ u {n} tržeb?**
> FS je odmítla kvůli EIČ (kód 6). Odešlou se znovu pod stejnými čísly, s původním časem a částkou.
> EIČ: {původní} → {nové} ({počet})
> Pokud vám úřad EIČ změnil, starší tržby patří pod původní a neopravujte je. Neopravujte ani tržby, které jste už zaevidovali novým prodejem.
> [Opravit a odeslat] [Zrušit]

| Výsledek | Text |
|---|---|
| `Ok` | „Opraveno, zařazeno k odeslání.“ + dnešní poznámka při blokaci |
| `NeniCo` | „Tržba už není odmítnutá nebo není co opravit.“ |
| `ZmeniloSe` | „Údaje pokladny se mezitím změnily. Zkontrolujte opravu znovu.“ |
| `Chyba` | „Oprava se nepodařila. Zkuste to znovu.“ |
| v Detailu po opravě | „Opraveno {datum a čas}: EIČ {původní} → {nové}“ |
| po uložení nového EIČ, jsou-li takové tržby | „Odmítnuté tržby s původním EIČ: {n}.“ [Otevřít Historii] |

Počty přes `plurals`. Texty schválí `kontrolor-eet`.

## 6. Realizace

**Krok 0, před PR 1 (lokální `PlaygroundIT`, asi 0,5 d):** zdroje u kódu 6 uvádějí jen „chybná struktura EIČ“ a aplikace tvar `CZ` + 8 až 10 číslic hlídá už v Nastavení. Poslat EIČ se špatným kontrolním součtem a zapsat, zda přijde 6, nebo jen varování 1; pak opravená Data s `false` → POK. **Když FS pro tvar, který Nastavení pustí, kód 6 nikdy nevrátí,** z PR 2 a 3 vypustit hromadnou opravu a změnu konce dávky. Oprava jedné tržby zůstane jako pojistka.

| PR | Obsah | Odhad | Agenti |
|---|---|---|---|
| **1** `core` čtení | `OpravaDat`, platná Data ve frontě, T4, `EIC` podle pokusu, počty jiného EIČ, export + `verify_export.py`, účtenka, pravidlo validátoru; opravy vkládá jen test | 1,5 d, asi 400 ř. + testy | koder sonnet, **tester opus**, oponent, **bezpecak**, **kontrolor-eet** |
| **2** `core` zásah | `opravit`, `opravitEicVse`, nabídky, `DetailTrzby`, konec dávky u kódu 6 | 1 d, asi 250 ř. + testy | jako PR 1 |
| **3** `shared` | Detail, Historie, odkaz po změně EIČ, texty | 1 d, asi 350 ř. | designer, tester, oponent, kontrolor-eet (texty); bezpecak netřeba, nezasahuje do dat ani sítě |

PR 1 bez PR 2 nic nemění, PR 2 není bez PR 3 dostupný. Pořadí čtení → zápis zaručí, že žádná verze neumí opravu zapsat a přitom ji neumí číst. Dokumentarista na konci PR 3: `26` D1 (nový řádek → audit, poznámka k indexu), `16` kap. 4.6 a 5.4, `17`, `34` U21, `35` kap. 7.3, `42` kap. 3 (prozatímní postup), `43` kap. 3.2, `12`, věta o výjimce v `CLAUDE.md`.

**Povinné testy:**

- Kódy 2, 3, 6, 7, 9 a Fault `Client`: oprava → odeslaná Data mají nové EIČ a **stejné** číslo, čas a částku, nové UUID, `prvni_zaslani=false`; `trzba.data_xml` beze změny.
- Nejde opravit: `CEKA` (i po timeoutu a kódu 4), `POTVRZENA`, beze změny údajů, údaje změněné pod dialogem.
- Po opravě: `data_xml` v transakci pokusu jiná než načtená → pokus nevznikne; pád mezi commitem a odesláním → po startu odejdou opravená Data.
- Opravená znovu odmítnutá → „Zařadit znovu“ pošle opravená; druhá oprava vychází z první; blokace `EIC` před opravou, po ní a po novém kódu 6.
- Poškozený záznam opravy (jiná částka, číslo, useknutý) → nic neodejde, `SYSTEMOVA`; validátor zálohu odmítne.
- Součty období, uzávěrka, počet řádků exportu a `pocet_trzeb` jsou před opravou a po ní stejné; po přijetí projde roční export.
- Záloha → obnova → fronta pošle opravená Data, i když je audit opravy starší než `OBNOVA_ZALOHY`. Zlatá záloha v1 projde beze změny.
- Storno opravené tržby, oprava odmítnutého storna, účtenka a CSV s platnými údaji, `id_pokl` se středníkem.
- Hromadně: dvě různá stará EIČ, jiné kódy se nedotknou; 50 čekajících se starým EIČ projde jednou dávkou.
- Otisk schématu a `1.db` beze změny. UI: zaškrtnutí podle kódu, dvojí ťuk = jedna oprava.

## 7. Rizika

| # | Riziko | Opatření |
|---|---|---|
| R1 | Nové místo v kódu přečte EIČ ze sloupce místo platných Dat | jediný `OpravaDat`, kontraktní test fronta + export + účtenka + detail; důsledek je chybný údaj, ne dvojí tržba |
| R2 | Obsah opravy nehlídá trigger | jediné místo zápisu, kontrola při každém čtení i v záloze, audit nejde změnit |
| R3 | Dvojí zaevidování po falešném odmítnutí | kap. 2.6, přijato |
| R4 | Obsluha změní údaj, který byl správně | nepředvybrané, text, hromadně jen kód 6 |
| R5 | FS by po změně údajů s `false` čekala předchozí tržbu | `prvni_zaslani` není mezi kontrolami (`26` D7); ověří krok 0 |
| R6 | Odmítnutá tržba bez opravy drží svůj rok: nejde smazat ten rok ani žádný pozdější (`48` kap. 2) | přijato (`48` Q2 A), v UI vysvětlení; vyřešila by to až tato oprava |

## 8. Otázky pro autora

| # | Otázka | Varianty |
|---|---|---|
| **Q1** | Prodávali jste na jednom místě, FS tržbu odmítla a mezitím jste v Nastavení přepsali evidenční jednotku nebo pokladnu. Má je oprava staré tržby převzít také? | **A (doporučeno): jen když to obsluha zaškrtne**, jinak se opraví pouze EIČ. Jednotku může mít starší tržba správně a FS na ni neupozorní. · B: převzít vždy všechny tři údaje – jednodušší, ale může přepsat správnou jednotku. · C: jednotku a pokladnu neopravovat nikdy. |
| **Q2** | Prodávali jste bez signálu se špatným EIČ a na odeslání čeká třeba 50 tržeb, které FS ještě neviděla. Co s nimi po opravě EIČ? | **A (doporučeno): odešlou se, FS je odmítne a vy je opravíte jedním tlačítkem.** Data se mění jen u prokazatelně odmítnutých tržeb. · B: nabídnout opravu rovnou, bez zbytečného odmítnutí; rychlejší, ale rozšiřuje vaše rozhodnutí i na neodmítnuté tržby a přidá další pravidla. |

**Ke schválení bez otázky:** opravená Data v auditu místo nového řádku (mění popis v `26` D1) a změna konce dávky u kódu 6 (kap. 2.4).
