# Zásady ochrany osobních údajů – Stánková pokladna

*Platné od verze 0.1, poslední změna 19. 12. 2026.*

Aplikace **neshromažďuje žádná data pro autora ani třetí strany** a nemá žádný server.

## Co aplikace ukládá a kam

Vše je **jen ve vašem zařízení**:

- tržby, položky, stav evidence EET, potvrzovací kódy (POK), uzávěrky a záznam událostí (audit: např. odmítnuté odeslání, zásahy, obnova zálohy);
- údaje prodávajícího pro účtenku a nastavení: jméno, adresa, IČO, **EIČ** (u fyzické osoby obvykle obsahuje **rodné číslo**), IBAN pro QR platby;
- pokladní certifikát: privátní klíč v systémovém úložišti klíčů (Android Keystore / iOS Keychain), nevyexportovatelný; v databázi jen veřejný certifikát.

Databáze je **vyloučená ze systémových a cloudových záloh** (Android: automatická záloha i přenos na nové zařízení; iPhone: zálohy do iCloudu a počítače).

**Zálohu a export** vytváříte vy a ukládáte je jen tam, kam sami zvolíte (systémový výběr umístění nebo sdílení). Záloha obsahuje stejné údaje jako databáze (včetně EIČ, IBAN, adresy a tržeb), **není šifrovaná** a neobsahuje klíč certifikátu. Šifrování heslem přibude v pozdější verzi.

**Export CSV** obsahuje EIČ (u fyzické osoby často rodné číslo), položky, částky a časy prodejů, POK, stavy EET, UUID zpráv a `transaction_id`. Export uzávěrek obsahuje jen součty. Soubor se ukládá jen systémovým výběrem umístění nebo sdílením. Kopie pro sdílení zůstává v úložišti aplikace a smaže se při dalším spuštění nebo exportu, je-li starší 24 h. Uložené či sdílené soubory aplikace smazat nemůže.

**Záloha** (ZIP s úplnou kopií databáze a údaji o aplikaci) obsahuje vše z databáze: EIČ, jméno, IČO, adresu, IBAN, tržby s položkami, záznamy vydaných účtenek, záznam událostí (audit), předvolby, veřejný certifikát, UUID zpráv a `transaction_id`; privátní klíč certifikátu, heslo k `.p12` ani tokeny v ní nejsou. ZIP **není šifrovaný**: otevře ho každý, kdo ho získá. Ukládá se jen systémovým výběrem umístění nebo sdílením. Kopie pro sdílení zůstává v úložišti aplikace a smaže se při dalším spuštění nebo exportu, je-li starší než 24 h. Uložené a odeslané soubory aplikace smazat nemůže.

## S kým aplikace komunikuje

- **Finanční správa ČR**: odesílání údajů o tržbách podle zákona č. 180/2026 Sb. o evidenci tržeb (EIČ, číslo evidenční jednotky, pokladny, pořadové číslo, datum a čas, částka) a obnova certifikátu u CA EET.
- **Vaše tiskárna** přes Bluetooth: tisk účtenky.
- **E-mailová aplikace nebo sdílení** ve vašem zařízení, pokud zákazníkovi posíláte účtenku. E-mailovou adresu zákazníka aplikace **neukládá**.

## Co aplikace nedělá

- žádná analytika, telemetrie, reklama ani hlášení pádů na server;
- žádné sdílení dat s třetími stranami (kromě Finanční správy podle zákona).

Lokální log aplikace (diagnostika chyb) zůstává v zařízení, mimo zálohy. Obsahuje čísla účtenek, částky a časy, ale ne hesla, klíče, e-maily, XML zprávy ani EIČ (ty se před zápisem skrývají); rotuje v nejvýše 5 souborech po 512 kB (≤ 2,5 MB). Z telefonu odejde jen tehdy, když ho sami ručně sdílíte (export logu, ve kterém se citlivé údaje skrývají znovu). Žádná telemetrie.

## Kontakt

Dotazy k ochraně údajů: issue v repozitáři [github.com/burdaz/pokladna](https://github.com/burdaz/pokladna).

---

# Privacy policy (English)

The app **does not collect any data** for the author or third parties and has no server. Sales records, settings and the cash-register certificate (private key in Android Keystore / iOS Keychain) stay **on your device**. The app communicates only with the **Czech Financial Administration** (legally required sales registration, certificate renewal), with your **Bluetooth printer**, and with your device's **e-mail/share** function when you send a receipt; customer e-mail addresses are not stored. No analytics, telemetry, ads or crash reporting. The database and backups contain your tax ID (EIČ, which for individuals usually contains the birth number), IBAN, address, sales and an audit log. A local diagnostic log (receipt numbers, amounts and times, but no passwords, keys, e-mails, XML messages or tax ID; rotating, at most 2.5 MB, excluded from backups) stays on the device and leaves it only when you share it manually (the export is redacted again). The database is excluded from system and cloud backups (Android Auto Backup and device transfer; iCloud and computer backups of the iPhone). Backups and exports are created by you and go only where you save or share them; backups are unencrypted and do not contain the certificate key. A CSV export contains the tax ID (EIČ, for individuals often the birth number), items, amounts and times of sales, confirmation codes (POK), EET states, message UUIDs and `transaction_id`; a closures export contains totals only. A file is saved only through the system location picker or shared. The copy made for sharing stays in the app's storage and is deleted at the next start or export once it is older than 24 hours. The app cannot delete files you saved or shared. A backup (a ZIP with a full copy of the database and app information) contains everything from the database: tax ID (EIČ), name, company ID (IČO), address, IBAN, sales with their items, records of issued receipts, the event (audit) log, preferences, the public certificate, message UUIDs and `transaction_id`; it contains no private key, `.p12` password or tokens. The ZIP is **not encrypted**: anyone who obtains it can open it. It is saved only through the system location picker or shared; the copy made for sharing stays in the app's storage and is deleted at the next start or export once it is older than 24 hours, and the app cannot delete backups you saved or sent.
