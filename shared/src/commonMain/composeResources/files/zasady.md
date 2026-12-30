# Zásady ochrany osobních údajů – Stánková pokladna

*Platné od verze 0.3, poslední změna 30. 12. 2026.*

Aplikace **neposílá žádná data autorovi ani třetím stranám** a nemá žádný server. S údaji, které do ní zadáte, pracuje jen ve vašem telefonu. Sama odesílá ven jen tržby, protože to ukládá zákon, a zprávy testu spojení, obojí Finanční správě, a účtenky, když o tisk požádáte, na tiskárnu, kterou si vyberete. Export, zálohu, záznam pro hledání chyb a PDF účtenky uložíte, pošlete z telefonu nebo předáte k tisku jiné aplikaci jen vy. Autorem aplikace je OK3NKO (ok3nko.cz).

## Co aplikace ukládá a kam

Vše je **jen ve vašem telefonu**:

- prodeje a jejich položky, tlačítka zboží, storna, vydané účtenky, uzávěrky, exporty, stav odeslání do EET, potvrzovací kódy (POK) a záznam důležitých událostí, například odmítnuté odeslání nebo změna údajů,
- údaje prodávajícího a nastavení: jméno, adresa, IČO, číslo účtu pro QR platby, evidenční jednotka a **EIČ**, které u fyzické osoby obvykle obsahuje **rodné číslo**,
- pokladní certifikát. Jeho soukromý klíč je v systémovém úložišti klíčů. Na Androidu je to Android Keystore, odkud ho nejde vyexportovat, na iPhonu Keychain (viz níže). Soubor `.p12` ani heslo k němu aplikace neukládá. Soubor, který jste do telefonu zkopírovali, v něm ale zůstane, dokud ho nesmažete.

Logo a texty účtenky jsou uložené v aplikaci a v záloze a jsou i v každém sdíleném PDF a výtisku účtenky. Texty mohou obsahovat vaše kontaktní údaje. Původní obrázek ani jeho metadata (EXIF, poloha) se neukládají.

Údaje o zákaznících aplikace nevyžaduje. Nepište je proto ani do názvů položek a poznámek.

Databáze je **vyloučená ze zálohy telefonu**, sama se na Disk Google ani do nového telefonu nepřenese. Aplikace sama od sebe prodeje nemaže. Ukončený rok z ní můžete po uložení exportu smazat vy, pokud všechny jeho tržby potvrdila Finanční správa. Záznam událostí a uzávěrky zůstanou. Zbytky smazaných údajů ve volném místě databáze, kopie databáze uložené před aktualizací nebo obnovou a databáze odložené po poškození mohou v úložišti aplikace zůstat, dokud ji neodinstalujete nebo nesmažete její data. Tím se smaže všechno (na iPhonu kromě položek v Keychainu), i tržby, které se ještě neodeslaly. Co už dostala Finanční správa, aplikace smazat neumí.

Na iPhonu je soukromý klíč certifikátu, jeho veřejná část (s EIČ) a stav číselné řady uložen v Keychainu s ochranou „jen toto zařízení“. Mohou zůstat v telefonu i po odinstalaci aplikace a jsou součástí zálohy iPhonu (iCloud nebo počítač). Do jiného telefonu se tyto položky z obnovené zálohy nepřenesou. Než telefon předáte dál, smažte ho volbou Smazat obsah a nastavení. Databáze tržeb se do zálohy iPhonu neukládá.

## Komu aplikace údaje posílá

**Finanční správě ČR**, podle zákona č. 180/2026 Sb. o evidenci tržeb. U každé tržby odešle EIČ, číslo evidenční jednotky, označení pokladny, pořadové číslo, datum a čas a částku, k tomu technické číslo zprávy, čas odeslání a údaj, zda jde o první pokus. Zprávu podepíše vaším certifikátem. Jeho veřejná část je ve zprávě obsažená a nese EIČ a označení, které jste certifikátu dali v DIS+. Položky prodeje, číslo účtu ani jméno z nastavení se neposílají. Spojení je šifrované. Jako u každého spojení vidí Finanční správa i vaši IP adresu.

Test spojení v Nastavení pošle Finanční správě zkušební zprávu se stejnými druhy údajů, která se jako tržba nezaeviduje.

**QR platba:** aplikace zobrazí kód s číslem účtu, částkou, číslem dokladu a zprávou pro příjemce. Přečte ho telefon zákazníka a platbu provede jeho banka. Aplikace s bankou nekomunikuje.

Účtenku pošle tiskárně, kterou si vyberete (oddíl Tiskárna).

## Export a záloha

Soubory s exportem a zálohou vznikají, **jen když o ně požádáte**, a z telefonu se dostanou jen tak, že je sami uložíte na zvolené místo nebo pošlete přes sdílení. **Nejsou šifrované**, přečte je každý, kdo je získá.

- **Export tržeb (CSV)** obsahuje EIČ, evidenční jednotku a označení pokladny, prodeje a storna s položkami, částkami, časy a čísly dokladů, i zrušené QR platby, stav odeslání a identifikátory zpráv EET včetně POK.
- **Export uzávěrek (CSV)** obsahuje u každé uzávěrky čas, součty a počty prodejů, stav odeslání a hotovost v pokladně včetně rozdílu, pokud jste ji zadali.
- **Záloha (ZIP)** je úplná kopie databáze: všechno z exportu a navíc jméno, adresa, IČO, číslo účtu, nastavení, záznam událostí a veřejná část certifikátu. Soukromý klíč certifikátu ani heslo k souboru `.p12` v ní nejsou.

Zálohu můžete v novém telefonu obnovit. Aplikace si soubor zkopíruje a zkontroluje jen v telefonu a dočasnou kopii po obnovení, zrušení nebo při příštím spuštění smaže.

Při sdílení vznikne v úložišti aplikace kopie. Je-li starší než 24 hodin, aplikace ji smaže při příštím spuštění, při otevření obrazovky Export a záloha nebo při dalším sdílení. Soubory, které jste uložili nebo poslali, aplikace smazat neumí. Kam je uložíte a kdo se k nim dostane, záleží na vás a na zvolené službě.

Účtenka v PDF vznikne, jen když ji chcete poslat, uložit nebo vytisknout přes systém. Tisková fronta Androidu si PDF drží, dokud úlohu nedokončí nebo ji nezrušíte. Kopii v úložišti aplikace starší než 24 hodin aplikace smaže při příštím spuštění nebo při vytvoření další účtenky.

## Tiskárna

Vyberete-li v Nastavení tiskárnu, aplikace si v telefonu uloží její Bluetooth adresu, název a nastavení tisku. Tyto údaje nepatří do zálohy telefonu ani do zálohy z aplikace. Seznam spárovaných a okolních zařízení Bluetooth aplikace jen zobrazí k výběru a neukládá ho. Oprávnění „Zařízení v okolí“ používá jen k nalezení tiskárny a připojení k ní, nikdy k určení polohy. Na iPhonu se oprávnění jmenuje „Bluetooth“ a místo adresy si aplikace uloží identifikátor, který tiskárně přidělil telefon. Při tisku pošle tiskárně obsah účtenky: údaje prodávajícího, položky, částky, číslo dokladu a stav evidence s POK. Přenos přes Bluetooth nemusí být šifrovaný. Na Androidu tiskárnu sdílí pokladna i zkušební režim: konec zkoušky ji nesmaže, „Zapomenout tiskárnu“ ji smaže pro obojí.

**Tisk přes systém:** zvolíte-li v Androidu „Vytisknout přes systém…“, předá aplikace PDF účtenky tiskové službě, kterou vyberete v Androidu. Ta ho může poslat tiskárně po místní síti nebo přes internet a zpracovává ho podle vlastních zásad.

## Zkušební režim

Volba „Jen vyzkoušet“ otevře aplikaci ve zkušebním režimu, který **nic neodesílá**, ani Finanční správě, a nepodepisuje. Založená ostrá pokladna během zkoušky dál odesílá své tržby. Zkušební prodeje, předvolby a popisy zboží zůstanou v telefonu do začátku další zkoušky, která je smaže. Místní záznam pro hledání chyb a soubory, které jste uložili nebo poslali (export, PDF výtisku), ani vybranou tiskárnu konec zkoušky nesmaže. Ve zkoušce nezadávejte skutečné údaje.

## Co aplikace nedělá

- neměří, jak ji používáte, a neobsahuje reklamu,
- neposílá autorovi hlášení o pádech,
- sama nesdílí data s nikým kromě Finanční správy a tiskárny, kterou si vyberete.

Oznámení, například že tržba čeká na odeslání, vytváří telefon sám. Neobsahují částky, čísla dokladů ani EIČ a nikam se neposílají. Oznámení o tržbách se v iPhonu ukazují jen v ostrém provozu. Verze z TestFlightu navíc upozorní na konec své platnosti. Volba „Nezhasínat displej“ v iPhonu se ukládá v databázi pokladny v telefonu a je součástí zálohy z aplikace.

Nainstalujete-li aplikaci z obchodu Google Play, zpracovává Google údaje o instalaci podle vlastních zásad. Autorovi může ukázat souhrnné statistiky a technické údaje o pádech z telefonů, jejichž majitelé sdílení těchto údajů v Androidu povolili. Aplikace sama k tomu nic nepřidává.

Při instalaci přes TestFlight předává Apple vývojáři podle svých pravidel zprávy o pádech, údaje o používání a zpětnou vazbu, kterou sami odešlete. Aplikace k nim nic nepřidává.

## Záznam pro hledání chyb (log)

Aplikace si v telefonu vede technický záznam. Obsahuje časy, čísla dokladů, výsledky odeslání, druhy chyb a po pádu aplikace její verzi a místo v programu, kde k němu došlo. Hesla, klíče, e-maily, čísla účtů, EIČ a obsah zpráv pro Finanční správu se do něj nezapisují. Pro jistotu aplikace před zápisem skrývá údaje, které pozná podle tvaru. Úplně to zaručit nejde. Záznam zabere nejvýš 2,5 MB (zkušební režim má vlastní, stejně velký), nejstarší část se průběžně maže a do zálohy telefonu nepatří.

Z telefonu odejde, **jen když ho sami sdílíte**. Sdílený soubor navíc obsahuje verzi aplikace a systému telefonu, model telefonu a časové pásmo. Jeho kopie zůstane v telefonu, dokud ji nenahradí novější. Do veřejného hlášení na GitHubu ho nevkládejte.

Po pádu aplikace si navíc systém telefonu sám uloží vlastní technický záznam o chybě. Na rozdíl od záznamu aplikace může obsahovat i text chyby. Aplikace ho nemůže ovlivnit a sama ho nikomu neposílá. Jiné aplikace ho bez zvláštního oprávnění nepřečtou, přečíst ho jde z počítače, kterému jste přístup k telefonu povolili. Z telefonu odejde jen podle toho, jak máte v systému nastavené sdílení diagnostických údajů. Povolíte-li sdílení s vývojáři aplikací (v Androidu u instalace z Google Play, v iPhonu volba „Sdílet s vývojáři aplikací“), může Google nebo Apple technické údaje o pádu ukázat i autorovi.

## Kontakt

**Chyby a dotazy k aplikaci** přijímá autor jen přes [hlášení na GitHubu](https://github.com/burdaz/pokladna/issues). **Hlášení je veřejné.** Nevkládejte do něj EIČ, číslo účtu, doklady, log ani snímky, na kterých jsou vidět. Co do hlášení napíšete, zpracovává autor jen proto, aby vám odpověděl, a GitHub podle vlastních zásad.

**Osobní údaje:** s dotazem k nim pište neveřejně na [pokladna@ok3nko.cz](mailto:pokladna@ok3nko.cz). Zprávu autor použije jen k vyřízení dotazu. Podpora k aplikaci na této adrese není. Vložíte-li osobní údaje omylem do hlášení na GitHubu, smažte je a napište na tuto adresu, autor odstraní i starší znění. Co si už někdo přečetl nebo dostal e-mailem, vzít zpět nejde.

---

# Privacy policy (English)

The app **sends no data to the author or third parties** and has no server. It is developed by OK3NKO (ok3nko.cz). Apart from printing receipts on a printer you select (see below), it communicates only with the **Czech Financial Administration**, as required by Act No. 180/2026 Coll.: for each sale it sends your tax ID (EIČ, which for individuals usually contains the birth number), business unit number, cash register ID, receipt number, date and time, and amount, plus a technical message number, the time of sending and whether it is the first attempt, signed with your certificate (which carries your tax ID and the label you gave it). Connection tests send a similar message that is not registered as a sale. Items, bank account and name are not sent. The connection is encrypted. The Administration sees your IP address, as with any connection.

Sales, closures, an event log, seller details (name, address, company ID, bank account for QR payments) and settings are stored **only on your phone**. On Android, the private key of your certificate is kept in Android Keystore and cannot be exported. On iPhone it is kept in the Keychain (see below). The `.p12` file and its password are not stored. The database is excluded from phone backup and, on Android, from device transfer. The app never deletes sales on its own. After saving an export you can delete a closed year from the app, provided the Financial Administration has confirmed all its sales. The event log and closings remain. Traces of deleted data in free database space, database copies made before an update or restore and databases set aside after corruption may stay in the app's storage until you uninstall the app or clear its data. Uninstalling the app or clearing its data deletes everything (except the Keychain items on iPhone), including sales not yet sent. Data already received by the Administration cannot be deleted by the app.

On iPhone, the certificate's private key, its public part (with your EET ID) and the receipt numbering state are stored in the Keychain with "this device only" protection. They may remain on the phone after the app is uninstalled and are included in an iPhone backup (iCloud or computer). These items are not transferred to a different phone from a restored backup. Before handing the phone over, use Erase All Content and Settings. The sales database is not included in the iPhone backup.

The logo and texts on the receipt are stored in the app and in the backup, and they appear in every shared receipt PDF and printout. The texts may contain your contact details. The original image and its metadata (EXIF, location) are not stored.

Exports and backups are created only when you ask for them and leave the phone only when you save or share them. They are **not encrypted**. A CSV export contains your tax ID, business unit number and cash register ID, sales and refunds with items, amounts, times and receipt numbers, cancelled QR payments, sending status and message identifiers including confirmation codes. A CSV export of closures contains the time, sales totals and counts, and sending status of each closure, and the cash in the till including any difference, if you entered it. A backup (ZIP) is a full copy of the database, including your name, address, company ID, bank account, settings, event log and the public part of the certificate, but not its private key or the `.p12` password. A copy made for sharing that is older than 24 hours is deleted when the app next starts, when you open the export and backup screen, or when you share again. The app cannot delete files you saved or sent.

**Printer.** If you select a printer, the app stores its Bluetooth address, name and print settings on the phone. They are excluded from phone and app backups. Paired and nearby Bluetooth devices are only listed for selection and are not stored. The "Nearby devices" permission is never used to determine your location. On iPhone the permission is called "Bluetooth", and instead of an address the app stores an identifier assigned to the printer by the phone. When you print, the receipt content (seller details, items, amounts, receipt number, registration status and confirmation code) is sent to the printer over Bluetooth, which may be unencrypted. On Android the printer is shared by the register and trial mode. Ending a trial does not remove it, "Forget printer" removes it for both. **Print via system:** on Android, "Print via system…" hands the receipt PDF to the Android print service you choose, which may send it to a printer over the local network or the internet under its own policy. The Android print queue keeps a copy until the job finishes or you cancel it. The app's own copy is deleted after 24 hours like other receipt PDFs.

Trial mode ("Just try it") sends nothing, not even to the Financial Administration. A live cash register already set up on the phone keeps sending its own sales during a trial. Trial sales, presets and item names stay on the phone until the next trial starts and deletes them. The local log and files you saved or shared (export, PDF printout) and the selected printer are not deleted when a trial ends. Do not enter real data in a trial.

No analytics, ads or crash reporting to the author. If you install the app from Google Play, Google processes installation data under its own policy and may show the author aggregate statistics and crash details from users who agreed to share them in Android.

If you install via TestFlight, Apple passes crash reports, usage data and any feedback you send to the developer under its own terms. The app adds nothing to them.

Local notifications, for example that a sale is waiting to be sent, are created on the phone, contain no amounts or receipt numbers and are not sent anywhere. On iPhone, sale notifications appear only in live use, and a TestFlight version also warns before it expires.

A local diagnostic log leaves the phone only when you share it yourself. It contains times, receipt numbers, results, error types and, after a crash, the app version and code location. It takes at most 2.5 MB, and trial mode keeps its own log of the same size. Passwords, keys, e-mails, account numbers, tax IDs and messages are not logged, and recognised patterns are masked as a precaution, which cannot be fully guaranteed. The shared file also contains the app and operating system version, phone model and time zone. After a crash, the phone's operating system also keeps its own technical crash record, which, unlike the app's log, may include the error text. The app cannot change it and does not send it to anyone. Other apps cannot read it without special permission. A computer you have allowed to access the phone can. It leaves the phone only according to your system's diagnostics sharing settings. If you allow sharing with app developers (Google Play on Android, "Share With App Developers" on iPhone), Google or Apple may show crash details to the author.

Contact: [GitHub issues](https://github.com/burdaz/pokladna/issues). **Issues are public**: do not post your tax ID, account number, receipts, the log or screenshots showing them. For personal data matters only, write privately to [pokladna@ok3nko.cz](mailto:pokladna@ok3nko.cz). Your message is used only to handle your request.
