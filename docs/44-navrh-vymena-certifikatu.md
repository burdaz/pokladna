# 44 – Návrh: výměna certifikátu, údaje pokladny a oznámení v Nastavení

**Verze 2.1 – schváleno autorem 19. 12. 2026** (Q1 A, Q2 A, Q3 B, kap. 6). Po jednom kole posouzení (`oponent` bez [BLOKUJE], `bezpecak` bez KRITICKÉ a VYSOKÉ), nálezy zapracované. Zadání autora: „úkol výměny platného certifikátu, abych si mohl dát nový kdykoliv potřebuji.“ Doplněno o dva související nedostatky.

**Tři samostatná malá PR v pořadí:** výměna certifikátu (kap. 1–5) → A: údaje pokladny (kap. 7) → B: oznámení (kap. 8). Otázky autorovi jsou v kap. 6.

**Vazby:** `31` (import, kap. 4–5, rozhodnutí C8, C11, C12) · `16` kap. 5.10 · `28` (fronta) · `32` kap. 7.8, Q7 · `33` kap. 3.2 · `36` (test spojení).

## 1. Stav a rozsah

`core` výměnu umí celou: `SpravaCertifikatu.importuj` (kontroly → klíč → transakce s auditem → háček fronty → úklid klíčů) a `aktivni()`. Chybí jen cesta v UI: import je dostupný z onboardingu, z blokace fronty a z neúspěšného testu spojení.

**Ve všech třech PR se mění jen `shared`.** Kód `core` a `eet`, DDL, závislosti, oprávnění ani manifest se nemění; v `core` přibudou jen testy.

**Mimo rozsah:** PIN, připomínka konce platnosti (doplnil ji `49`), seznam starých certifikátů, návrat ke starému bez jeho `.p12`, test nového certifikátu před aktivací (vyžadoval by změnu `core`).

## 2. Obrazovka

Nastavení › **Certifikát** („Platnost a výměna“) → nová trasa `Certifikat`:

1. **Aktivní certifikát:** EIČ, platnost od–do; do 30 dnů před koncem „brzy vyprší“ (7 dnů červeně), od 10 min před koncem „už nejde použít“ (prahy `PrahyCertifikatu`, `49` kap. 2.1; dříve 21 dnů). Bez certifikátu „Certifikát není nahraný“. Chyba čtení DB → chybový pruh, import zůstává dostupný.
2. **Nový certifikát:** výběr `.p12`, heslo, Načíst → EIČ a platnost nového (dnešní formulář, vytažený do společné komponenty).
3. **Vyměnit certifikát** → dialog bez PINu: „Nový: EIČ …, platí do …. Dosavadní (platí do …) se přestane používat, čekající tržby se odešlou s novým. Původní soubor .p12 si ponechte, dokud test spojení s novým neprojde.“ Končí-li nový dřív než dosavadní, dialog to zvýrazní. Bez aktivního certifikátu se dialog neukáže.
4. Varování z `core` (neznámé OID, neodeslané tržby s jiným EIČ) následují ve stávajícím dialogu.
5. **Výsledek:** „Certifikát je uložen a aktivní“, nové údaje nahoře a karta **Test spojení**. Test spouští obsluha. Odkaz „Certifikát“ z výsledku testu vrátí formulář importu.

## 3. Chování v jednotlivých situacích

| Situace | Chování | Kde |
|---|---|---|
| Špatné heslo, vadný soubor, zrušení dialogu, odchod **před** potvrzením | nic se nezapsalo, starý zůstává aktivní; `.p12` se zavře (odchod hned, jinak do 5 min) | hotovo |
| Odchod **během** ukládání | výměna se dokončí, zrušit ji nejde. Po dobu ukládání se proto skryje „←“ a na Androidu nefunguje ani systémové Zpět; při každém otevření obrazovka načte skutečný stav | **nové** |
| Uložení klíče nebo zkušební podpis selže | starý zůstává aktivní | hotovo |
| Pád mezi uložením klíče a transakcí | starý aktivní; osiřelý klíč použije další import téhož `.p12` | hotovo |
| Pád po zápisu do DB | nový aktivní; frontu rozběhne start aplikace | hotovo |
| Nejistý zápis (`Chyba`) | obrazovka po každém výsledku znovu načte `aktivni()` a ukáže skutečný stav | **nové** |
| Tržby ve frontě | `Data` se nemění; podepíší se novým certifikátem při odeslání, které se spustí hned po aktivaci | hotovo |
| Právě běžící odeslání | dokončí se se starým certifikátem a klíčem; jeho případný kód 4 nový certifikát neblokuje | hotovo, doplnit test |
| Jiné EIČ než pokladna | **zakázat** [Q1] | **nové** |
| Neodeslané tržby s jiným EIČ (po skutečné změně EIČ) | varování s počtem a potvrzením (C12) | hotovo |
| Jiné prostředí, produkční `.p12` v debug | odmítnuto | hotovo |
| Vypršelý, ještě neplatný (rezerva 600 s) | odmítnuto (C11) | hotovo |
| Týž certifikát znovu | „Tento certifikát už je aktivní, nic se nezměnilo“, případně „Klíč certifikátu byl obnoven“ | text **nový** |
| Dřívější certifikát (návrat) | import jeho `.p12` ho znovu aktivuje, platí-li | hotovo |

**Starý klíč v AndroidKeyStore / Keychain:** zůstává do vypršení certifikátu (C8 A). Smaže ho první další import po vypršení, pokud neexistuje nevyřešená odložená DB. Výměna starý certifikát u FS nezneplatní; obrazovka jednou větou odkáže na portál pro případ, že soubor unikl.

**Audit:** beze změny, `CERTIFIKAT_IMPORT` a `CERTIFIKAT_AKTIVACE` v téže transakci (bez EIČ, aliasu a subjektu). Zrušené a odmítnuté importy se do DB nezapisují.

**Nový certifikát FS odmítne (kód 4):** tržby čekají, prodej běží dál. Náprava je import správného nebo (při stejném EIČ) dosavadního `.p12`; proto věta o ponechání souboru v dialogu.

**Jiný vybraný soubor:** nový výběr zahodí dříve načtený `.p12`, vyměnit jde tedy jen soubor, jehož název je na obrazovce.

## 4. Jiné EIČ [Q1]

Dnes jen varování. Při výměně v zavedené pokladně jde téměř vždy o záměnu souboru a tržby by podepisoval cizí certifikát (FS varování 1).

Návrh: má-li certifikát EIČ jiné než **už založená pokladna**, aplikace potvrzení nenabídne, `.p12` zavře a ukáže „EIČ v certifikátu se liší od EIČ pokladny. Změnilo-li se vám EIČ, upravte nejdřív Údaje pokladny.“ s odkazem. Pravidlo je v `CertifikatViewModel`, platí tedy pro všechny cesty importu; první onboarding neovlivní, protože pokladna ještě neexistuje. Při skutečné změně EIČ se upraví údaje a pak certifikát; podpis starým certifikátem v mezidobí FS připouští (`02` kap. 2.3).

**U dnešního varování s potvrzením zůstává** certifikát bez EIČ v CN a certifikát se stejným EIČ, jaké má aktivní (`kontrolor-eet`): ztratí-li telefon po změně EIČ klíč dřív, než poplatník dostane nový certifikát, musí jít dosavadní nahrát znovu.

**Známá mez:** první nahrání certifikátu se starým EIČ až po založení pokladny s novým EIČ zákaz nepustí; pomůže dočasně vrátit staré EIČ v Údajích pokladny.

## 5. Kód a testy

- `certifikat/`: nové `CertifikatRoute.kt`, `CertifikatObsah.kt`, `FormularP12.kt` (formulář, výběr souboru, dialog varování a texty chyb z onboardingu, použijí je obě místa).
- **Paměť:** bajty souboru a heslo jen v `remember`, nikdy `rememberSaveable`; nulování při odchodu, po aktivaci i po zákazu jiného EIČ. Chyba čtení souboru (např. z cloudu bez signálu) se zachytí a ukáže, nic z výjimky se neloguje.
- **`CertifikatViewModel`:** aktivní certifikát v samostatném `StateFlow`; dialog výměny ve stavu ViewModelu, aby ho vypršení 5 min zavřelo; nečitelný certifikát se hlásí rovnou bez dialogu; chyba jiného EIČ se vynuluje odchodem do Údajů pokladny; import běží v `NonCancellable` a po odchodu z obrazovky se dokončí; čtení aktivního certifikátu počká na otevření DB.
- **Test spojení:** aktivace zahodí starý výsledek, během testu nejde měnit certifikát.
- **[Q2]** Odkazy „Importovat certifikát“ vedou na novou obrazovku, i z testu spojení v posledním kroku onboardingu (jinak by u jiného EIČ chyběl odkaz na Údaje pokladny). Dnes ze Stavu EET a Potvrzení po importu pokračuje onboarding krokem Údaje.
- Úpravy `Nastaveni*`, `Trasy.kt` a `PokladnaNavHost.kt` až nakonec po sloučení `origin/main` (souběh se session „Uzávěrka, export, záloha“).

**Testy (`shared`):** aktivní je / není / chyba; Zrušit nic nevolá; vypršení při otevřeném dialogu; jiné EIČ → žádný druhý `importuj`, `.p12` zavřený; certifikát bez EIČ a `EIC_FRONTA_JINY` dál jdou potvrdit; všechny hodnoty `ZmenaCertifikatu`; znovunačtení po chybě i úspěchu; onboarding beze změny. **V `core`:** pokus zabraný před výměnou a ukončený kódem 4 až po ní.

**Emulátor (playground):** výměna za jiný `.p12` téhož EIČ, špatné heslo, týž soubor, jiné EIČ, výměna s čekajícími tržbami, test spojení. Motorola se nepoužije.

## 6. Otázky pro autora – rozhodnuto

**Rozhodnutí 19. 12. 2026:** Q1 A a Q3 B autor, Q2 A řídicí session. **Podmínka k Q1:** skutečná změna EIČ téhož poplatníka (DIČ ↔ RČ) musí projít v pořadí Údaje pokladny → certifikát, aniž by pokladna zůstala bez použitelného certifikátu: starý je aktivní a podepisuje až do aktivace nového. Pokrývá test v `core`. **Upřesnění Q1 z review (k vědomí autora):** certifikát se stejným EIČ, jaké má aktivní, jde potvrdit jako dosud, i když se liší od EIČ pokladny (kap. 4). **K Q3 B:** systémový dialog oprávnění vyvolá `ON_RESUME`, který dnes maže výsledek testu spojení; v PR B ho nesmí smazat. Výsledek proto zneplatní jen odchod na opravu údajů nebo certifikátu, a to i u testu, který při odchodu ještě běží.

| # | Otázka | Varianty (doporučená první) |
|---|---|---|
| **Q1** | Certifikát s jiným EIČ, než má založená pokladna? | **A: zakázat**, nejdřív změnit EIČ v Údajích pokladny. · B: jako dnes, varování s potvrzením – rychlejší změna EIČ, ale záměnu souboru lze odkliknout. |
| **Q2** | Kam povedou odkazy „Importovat certifikát“ ze Stavu EET, Potvrzení a testu v Nastavení? | **A: na novou obrazovku** – po výměně zpět tam, odkud obsluha přišla. · B: ponechat krok onboardingu – menší změna, ale po importu ze Stavu EET a Potvrzení obsluha pokračuje do Údajů pokladny. |
| **Q3** (PR B) | Kdy žádat o povolení oznámení? | **A: až po ťuknutí na [Povolit]** v Nastavení nebo na pruhu ve Stavu EET – obsluha ví proč, nejmenší změna. · B: jako A a navíc v posledním kroku onboardingu – nový uživatel to nepřehlédne, víc práce. · C: samo při prvním otevření Prodeje – dialog uvidí každý, ale uprostřed prodeje a bez souvislosti. |

## 7. PR A: Nastavení › Údaje pokladny

**Co už je:** `core` umí `upravPokladnu` (kontrola formátu, varování s potvrzením, audit `ZMENA_POKLADNY("pole=…")` jen s názvy polí, vše v jedné transakci). Formulář údajů má režim úpravy, ale vede k němu jen odkaz z neúspěšného testu spojení.

**Doplní se:**

1. **Řádky v Nastavení s uloženými hodnotami:** „Údaje pokladny – evidenční jednotka 282, pokladna STANEK1“ a „Certifikát – platí do …“, po návratu na obrazovku načtené znovu.
2. **Formulář** (dnešní, předvyplněný: EIČ, evidenční jednotka, ID pokladny). U jednotky věta „Číslo opište z DIS+. Záměnu za jiné platné číslo aplikace ani test spojení nepozná.“
3. **Potvrzení dialogem** (bez PINu) při každé změně, jen změněná pole: „Evidenční jednotka: 282 → 291. Nové údaje platí pro další tržby. Čekající tržby se odešlou s původními údaji, odeslané se nezmění.“ Při změně ID pokladny nebo jednotky navíc „Stejné ID nesmí mít v téže evidenční jednotce jiný telefon.“ Varování z `core` následují ve stávajícím dialogu. Beze změny hodnot se nic neukládá.
4. **Chyba čtení:** nejdou-li údaje načíst, formulář se dnes tváří jako první nastavení. Nově ukáže chybu a „Zkusit znovu“, uložit nepůjde.
5. **Po změně EIČ** nabídne výměnu certifikátu, pokud má certifikát jiné EIČ: „Dokud nový nemáte, podepisuje se dosavadním.“ Test spojení v mezidobí hlásí varování FS 1 jako chybu nastavení, text to vysvětlí.

**Dopady:**

| Oblast | Dopad |
|---|---|
| Čekající tržby | uložená `Data` se nemění, odejdou s původní jednotkou a ID pokladny |
| Odmítnuté tržby | `Data` se také nemění; samy neodejdou, jen po ručním zařazení (`17` kap. 5) |
| Jednoznačnost u FS (`eic\|id_jednotky\|id_pokl\|porad_cis\|dat_trzby\|celk_trzba`) | na jednom telefonu `porad_cis` pokračuje v téže řadě a neopakuje se, změna údajů duplicitu nevytvoří; opakované odeslání má stejnou šestici. Dva telefony se stejným číslem zařízení i ID by se shodovat mohly, proto upozornění v dialogu |
| Otevřená QR platba | `Data` vznikají až stiskem „Zaplaceno“, nesou údaje platné v tu chvíli |
| Storno starší tržby | nese aktuální jednotku a ID; metodika rozdíl připouští (`03`, storno) |
| Fronta zablokovaná kvůli EIČ (kód 6) | změna EIČ blokaci zruší a nové tržby odejdou; čekající mají dál stejná `Data`, FS je odmítne znovu a potřebují nápravu podle `26` D1 |
| Tržby odeslané se špatnou jednotkou | aplikace je zpětně neopraví; hromadná oprava je mimo rozsah |

**Testy:** chyba čtení a opakování; dialog jen při změně a jen se změněnými poli; Zrušit nic neuloží; varování `core` dál vyžadují potvrzení. V `core`, pokud chybí: po změně jednotky odejde čekající tržba s původními `Data` a nová s novými.

## 8. PR B: oznámení (Android 13+)

**Co už je:** notifikace „tržby čekají déle než 24 h“, „evidence neběží“ a „starší databáze“ (kanál `evidence`, `32` kap. 7.8) a oprávnění v manifestu. Žádost o oprávnění byla odložena do fáze 4 (`32` Q7 A), takže se na Androidu 13+ upozornění jen zalogují.

**Doplní se:**

1. **Nastavení › Oznámení:** „Zapnutá“ / „Vypnutá – nedozvíte se o tržbách, které čekají na odeslání“. Vypnutá = chybí oprávnění, jsou vypnutá pro aplikaci, nebo je vypnutý kanál `evidence`. Kanál vzniká až s první notifikací; dokud neexistuje, počítá se jako zapnutý. Stav se obnoví při návratu na obrazovku.
2. **Vysvětlení před žádostí:** „Aplikace vás upozorní, když tržby čekají na odeslání déle než 24 hodin nebo když evidence neběží.“ [Povolit] [Teď ne]. Systémový dialog se otevře až po [Povolit].
3. **Odmítnutí:** prodej ani evidence se neomezí. Trvalé odmítnutí nejde předem spolehlivě poznat, proto skončí-li žádost bez povolení, přibude [Otevřít nastavení telefonu]. Nic se neukládá. Upozornění, které se kvůli vypnutým oznámením nezobrazilo, se při dalším startu aplikace naplánuje znovu (dřív se bralo jako vyřízené).
4. **Kde se nabídne [Q3 B]:** konec prvního nastavení (krok testu spojení), Nastavení a pruh ve Stavu EET, dokud jsou oznámení vypnutá. Všude totéž vysvětlení.
5. **Android 12 a 12L:** oprávnění neexistuje, vypnutá oznámení vedou rovnou do nastavení telefonu. **iOS:** notifikace zatím nejsou, řádek ani pruh se neukážou.

**Testy:** povoleno, nepovoleno, vypnutý a neexistující kanál, Android 12, iOS; „Teď ne“ systémový dialog neotevře; pruh po povolení zmizí. Emulátor API 33+: povolení, opakované odmítnutí, cesta do nastavení.
