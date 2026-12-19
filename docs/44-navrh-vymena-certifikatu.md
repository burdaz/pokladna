# 44 – Návrh: výměna certifikátu, údaje pokladny a oznámení v Nastavení

**Verze 1, 19. 12. 2026 – ke schválení.** Zadání autora: „úkol výměny platného certifikátu, abych si mohl dát nový kdykoliv potřebuji.“ Doplněno o dva související nedostatky.

**Tři samostatná malá PR v pořadí:** výměna certifikátu (kap. 1–5) → A: údaje pokladny (kap. 7) → B: oznámení (kap. 8). Otázky autorovi jsou v kap. 6.

**Vazby:** `31` (import, kap. 4–5, rozhodnutí C8, C11, C12) · `16` kap. 5.10 · `28` (fronta) · `33` kap. 3.2 · `36` (test spojení). **[D]** = drobnost zvolená doporučenou variantou, **[Q n]** = otázka autorovi (kap. 6).

## 1. Stav a rozsah

`core` výměnu umí celou: `SpravaCertifikatu.importuj` (kontroly → klíč → transakce s auditem → háček fronty → úklid klíčů) a `aktivni()`. Chybí jen cesta v UI: import je dostupný z onboardingu, z blokace fronty a z neúspěšného testu spojení.

**Mění se jen `shared`.** `core`, `eet`, DDL, závislosti, oprávnění, `AppModule.kt` ani `Jadro.kt` se nemění.

**Mimo rozsah:** PIN, připomínka konce platnosti, seznam starých certifikátů, návrat ke starému bez jeho `.p12`, test nového certifikátu před aktivací (`overSpojeni` používá aktivní certifikát, vyžadovalo by změnu `core`).

## 2. Obrazovka

Nastavení › **Certifikát** (řádek se statickým popisem „Platnost a výměna“, bez čtení DB [D]) → nová trasa `Certifikat`:

1. **Aktivní certifikát:** EIČ, platnost od–do; do 21 dnů před koncem varování „brzy vyprší“, po konci chyba „vypršel“. Bez aktivního certifikátu text „Certifikát není nahraný“. Chyba čtení DB → chybový pruh, import zůstává dostupný.
2. **Nový certifikát:** výběr `.p12`, heslo, Načíst → EIČ a platnost nového (dnešní formulář z onboardingu, vytažený do společné komponenty).
3. **Vyměnit certifikát** → dialog: „Vyměnit certifikát? Nový: EIČ …, platí do …. Dosavadní (platí do …) se přestane používat. Čekající tržby se odešlou s novým.“ [Vyměnit] [Zrušit]. Bez PINu. Bez aktivního certifikátu se dialog neukáže.
4. Varování z `core` (neznámé OID, neodeslané tržby s jiným EIČ) zůstávají samostatným dialogem po kroku 3.
5. **Výsledek:** „Certifikát je uložen a aktivní“, nové údaje nahoře a karta **Test spojení** (`TestSpojeniKarta`). Test spustí obsluha, sám se nespouští. Odkaz „Certifikát“ z výsledku testu vrátí formulář importu.

## 3. Chování v jednotlivých situacích

| Situace | Chování | Kde |
|---|---|---|
| Špatné heslo, vadný soubor, zrušení dialogu, odchod z obrazovky | nic se nezapsalo, starý zůstává aktivní; `.p12` se zavře (odchod hned, jinak nejpozději za 5 min) | hotovo |
| Uložení klíče nebo zkušební podpis selže | DB beze změny, starý aktivní | hotovo |
| Pád mezi uložením klíče a transakcí | starý aktivní; nový klíč zůstane osiřelý a další import téhož `.p12` ho použije | hotovo |
| Pád po commitu | nový aktivní; frontu rozběhne dávka `START` | hotovo |
| Nejistý commit (`Chyba`) | obrazovka po **každém** výsledku znovu načte `aktivni()` a ukáže skutečný stav | **nové** |
| Tržby ve frontě | `Data` se nemění; podepíší se novým certifikátem při odeslání; háček spustí odeslání hned po aktivaci | hotovo |
| Pokus zabraný před výměnou (T4) | dokončí se se starým certifikátem a klíčem (klíč se nemaže); jeho případný kód 4 nový certifikát neblokuje (řez `pokus=` v auditu) | hotovo |
| Pokus připravený, ale nezabraný | T4 v transakci pozná jiný aktivní certifikát, nic neodešle; odešle dávka z háčku | hotovo |
| Jiné EIČ než pokladna | **zakázat** [Q1]; odkaz na Údaje pokladny | **nové** |
| Neodeslané tržby s jiným EIČ (po legitimní změně EIČ) | varování s počtem a potvrzením (C12) | hotovo |
| Jiné prostředí, produkční `.p12` v debug | odmítnuto | hotovo |
| Vypršelý, ještě neplatný (rezerva 600 s) | odmítnuto (C11) | hotovo |
| Týž certifikát znovu | klíč v pořádku → „Tento certifikát už je aktivní, nic se nezměnilo“; klíč chyběl → „Klíč certifikátu byl obnoven“ | text **nový** |
| Dřívější certifikát znovu (návrat) | import jeho `.p12` ho znovu aktivuje, platí-li | hotovo |

**Starý klíč v AndroidKeyStore / Keychain:** zůstává do vypršení certifikátu (C8 A). Smaže ho první další import po vypršení, pokud neexistuje nevyřešená odložená DB. Řádek certifikátu v DB zůstává trvale (odkazují na něj pokusy).

**Audit:** beze změny, `CERTIFIKAT_IMPORT` a `CERTIFIKAT_AKTIVACE` v téže transakci (bez EIČ, aliasu a subjektu). Zrušené a odmítnuté importy se do DB nezapisují.

**Nový certifikát FS odmítne (kód 4):** tržby čekají, prodej běží dál. Náprava: test spojení nebo blokace ve Stavu EET → import správného, případně dosavadního `.p12`.

## 4. Jiné EIČ [Q1]

Dnes jen varování `EIC_JINY_NEZ_POKLADNA`. Při výměně v zavedené pokladně jde téměř vždy o záměnu souboru a tržby by podepisoval cizí certifikát (FS varování 1).

Návrh: obrazovka výměny varování nenabídne k potvrzení, `.p12` zavře a ukáže „EIČ v certifikátu se liší od EIČ pokladny. Změnilo-li se vám EIČ, upravte nejdřív Údaje pokladny.“ Při skutečné změně EIČ se tedy nejdřív upraví Údaje pokladny (dnešní varování a potvrzení) a pak certifikát, takže zákaz cestu neuzavírá. Platí i pro certifikát bez EIČ v CN. Pravidlo je jen v `CertifikatViewModel` (režim výměny); onboarding se nemění.

## 5. Kód a testy

- `certifikat/`: nové `CertifikatRoute.kt`, `CertifikatObsah.kt`, `FormularP12.kt` (formulář, výběr souboru, dialog varování a texty chyb přesunuté z `OnboardingObsah`/`OnboardingRoute`, obojí je použije). `CertifikatViewModel`: načtení `aktivni()`, režim výměny, `zmena` ve stavu výsledku.
- `NastaveniObsah`, `NastaveniRoute`, `Trasy.kt`, `PokladnaNavHost.kt`: řádek, trasa, navigace. Souběh se session „Uzávěrka, export, záloha“: tyto úpravy až nakonec po sloučení `origin/main`.
- Texty v Compose resources. EIČ jen na obrazovce, do logu nic nového.
- **[Q2]** Odkazy „Importovat certifikát“ ze Stavu EET, Potvrzení a testu v Nastavení povedou na novou obrazovku. Dnes ze Stavu EET a Potvrzení po importu pokračuje onboarding krokem Údaje. Onboarding zůstává beze změny.

**Testy (`shared`, fake jádro):** načtení aktivního (je, není, chyba); dialog až po Vyměnit, Zrušit nic nevolá; jiné EIČ → žádný druhý `importuj`, `.p12` zavřený; `EIC_FRONTA_JINY` dál jde potvrdit; všechny hodnoty `ZmenaCertifikatu` → text; po chybě i úspěchu znovu `aktivni()`; onboarding beze změny. `core` už pokrývají `N13Test`, `ImportCertifikatuTest`, `ZruseniImportuTest`, `HakAktivaceFrontaTest`; doplní se jen test pokusu zabraného před výměnou, pokud chybí.

**Emulátor (playground):** výměna za jiný testovací `.p12` téhož EIČ, špatné heslo, týž soubor, jiné EIČ, výměna s čekajícími tržbami, test spojení. Testy na Motorole se nedělají.

## 6. Otázky pro autora

| # | Otázka | Varianty (doporučená první) |
|---|---|---|
| **Q1** | Certifikát s jiným EIČ, než má pokladna, při výměně? | **A: zakázat**, nejdřív změnit EIČ v Údajích pokladny. · B: jako dnes, varování s potvrzením – rychlejší změna EIČ, ale záměnu souboru lze odkliknout. |
| **Q2** | Kam povedou odkazy „Importovat certifikát“ ze Stavu EET, Potvrzení a testu v Nastavení? | **A: na novou obrazovku** – po výměně zpět tam, odkud obsluha přišla. · B: ponechat dnešní krok onboardingu – menší změna, ale po importu obsluha pokračuje do Údajů pokladny. |
| **Q3** (PR B) | Kdy žádat o povolení oznámení? | **A: až po ťuknutí na [Povolit]** v posledním kroku onboardingu, v Nastavení nebo na pruhu ve Stavu EET – obsluha ví proč a systém dovolí jen omezený počet žádostí. · B: samo při prvním otevření Prodeje – dialog uvidí každý, ale uprostřed prodeje a bez souvislosti. |

## 7. PR A: Nastavení › Údaje pokladny

**Co už je:** `core` umí `upravPokladnu` (kontrola formátu, varování s potvrzením, audit `ZMENA_POKLADNY("pole=…")` jen s názvy polí, vše v jedné transakci). Formulář údajů má režim úpravy, ale vede k němu jen odkaz z neúspěšného testu spojení. `core` ani DDL se nemění.

**Doplní se:**

1. **Řádky v Nastavení s hodnotami:** „Údaje pokladny – evidenční jednotka 282, pokladna STANEK1“ a „Certifikát – platí do …“. Čte je `NastaveniViewModel` (jeden argument navíc, `AppModule.kt` podle potřeby), po návratu na obrazovku znovu.
2. **Formulář** (dnešní, režim úpravy): nahoře uložené hodnoty, pod nimi pole. U jednotky věta „Číslo opište z DIS+. Záměnu za jiné platné číslo aplikace ani test spojení nepozná.“ Uložené hodnoty a táž věta budou i na kartě Test spojení v Nastavení.
3. **Potvrzení dialogem** (bez PINu) při každé změně: „Evidenční jednotka: 282 → 291“, jen změněná pole, a dopad: „Nové údaje platí pro další tržby. Čekající tržby se odešlou s původními údaji, odeslané se nezmění.“ Varování z `core` následují ve stávajícím dialogu. Beze změny hodnot se nic neukládá.
4. **Chyba čtení:** nejde-li uložené údaje načíst, formulář se dnes tváří jako první nastavení. V režimu úpravy místo toho ukáže chybu a uložit nepůjde.

**Dopady:**

| Oblast | Dopad |
|---|---|
| Čekající a odmítnuté tržby | uložená `Data` se nemění, odejdou s původní jednotkou a ID pokladny |
| Jednoznačnost u FS (`eic\|id_jednotky\|id_pokl\|porad_cis\|dat_trzby\|celk_trzba`) | `porad_cis` pokračuje v téže řadě a neopakuje se, změna údajů proto nevytvoří duplicitu; opakované odeslání staré tržby má stejnou šestici |
| ID pokladny | v jedné jednotce musí být pro každé zařízení jiné; o ostatních zařízeních aplikace neví, proto jen nápověda u pole |
| Otevřená QR platba | `Data` vznikají až stiskem „Zaplaceno“, nesou tedy údaje platné v tu chvíli |
| Storno starší tržby | nese aktuální jednotku a ID; metodika rozdíl připouští (`03`, storno) |
| Tržby odeslané se špatnou jednotkou | aplikace je zpětně neopraví; hromadná oprava je mimo rozsah |

**Testy:** načtení hodnot a chyba čtení; dialog jen při změně a jen se změněnými poli; Zrušit nic neuloží; varování `core` dál vyžadují potvrzení. V `core`, pokud chybí: po změně jednotky odejde čekající tržba s původními `Data` a nová s novými.

## 8. PR B: oznámení (Android 13+)

**Co už je:** kanál `evidence` a notifikace „tržby čekají déle než 24 h“, „evidence neběží“ a „starší databáze“ (`32` kap. 7.8), oprávnění v manifestu i v allowlistu CI. Žádost o oprávnění byla odložena do fáze 4 (`32` Q7 A), takže se na Androidu 13+ upozornění jen zalogují.

**Doplní se bez nové závislosti a bez změny manifestu:**

1. **Nastavení › Oznámení:** „Zapnutá“ / „Vypnutá – nedozvíte se o tržbách, které čekají na odeslání“. Vypnutá = chybí oprávnění, jsou vypnutá pro celou aplikaci, nebo je vypnutý kanál `evidence`. Stav se obnoví při návratu na obrazovku.
2. **Vysvětlení před žádostí:** „Aplikace vás upozorní, když tržby čekají na odeslání déle než 24 hodin nebo když evidence neběží. Nic jiného neposílá.“ [Povolit] [Teď ne]. Systémový dialog se otevře až po [Povolit].
3. **Odmítnutí:** prodej ani evidence se neomezí. Když systém dialog už neukáže, vede tlačítko do nastavení oznámení aplikace v telefonu.
4. **Kde se nabídne [Q3]:** poslední krok onboardingu, Nastavení a pruh ve Stavu EET, dokud jsou oznámení vypnutá. Pruh je potřeba kvůli stávajícím instalacím, které onboardingem už neprojdou.
5. **Android 12 a 12L:** oprávnění neexistuje; vypnutá oznámení vedou rovnou do nastavení telefonu. **iOS:** notifikace zatím nejsou, řádek ani pruh se neukážou.

Stav a žádost jsou za rozhraním v `shared` (Android skutečné, iOS „nepodporováno“). Notifikace zůstávají bez částek, čísel účtenek a EIČ.

**Testy:** mapování stavů (povoleno, nerozhodnuto, odmítnuto, vypnutý kanál, Android 12, iOS); „Teď ne“ systémový dialog neotevře; pruh po povolení zmizí. Emulátor API 33+: povolení, odmítnutí, opakované odmítnutí, cesta do nastavení.
