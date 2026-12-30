# Bezpečnost / Security

## Hlášení zranitelností

Aplikace podepisuje a odesílá daňové údaje (EET 2.0) a pracuje s pokladním certifikátem. Zranitelnosti prosím **nehlaste veřejným issue**.

Použijte **GitHub Private vulnerability reporting**: záložka *Security* → *Report a vulnerability*. Odpověď do 7 dnů. Opravu koordinujeme s vámi a zveřejníme po vydání nové verze.

Zajímá nás zejména:

- únik nebo export privátního klíče pokladního certifikátu,
- odeslání tržby do jiného prostředí (playground/produkce), než ve kterém vznikla,
- chyby podpisu nebo kanonikalizace zprávy EET,
- přijetí podvržené odpovědi Finanční správy (ověření podpisu odpovědi),
- ztráta nebo neodeslání tržby (fronta, lhůta 48 h),
- změna dat tržby při opakovaném odeslání nebo duplicitní číslo dokladu,
- únik osobních údajů prodejce (EIČ, které u fyzické osoby obvykle obsahuje rodné číslo, číslo účtu, adresa) ze zálohy, exportu, logu nebo sdílené kopie souboru,
- přístup jiné aplikace k souborům nebo komponentám pokladny (sdílení PDF, exportované komponenty),
- zpracování podvrženého souboru zálohy nebo certifikátu `.p12`.

Do hlášení nevkládejte skutečné EIČ, doklady, svůj certifikát ani jeho heslo. Stačí popis a postup, jak chybu vyvolat.

## Reporting a vulnerability (English)

Please do **not** open a public issue. Use GitHub *Security* → *Report a vulnerability* (private vulnerability reporting). We aim to respond within 7 days and will coordinate the fix with you before publishing it.

We are particularly interested in:

- leaking or exporting the private key of the cash register certificate,
- a sale being sent to a different environment (playground/production) than the one it was created in,
- errors in signing or canonicalization of the EET message,
- accepting a forged response from the Financial Administration (response signature verification),
- losing a sale or failing to send it (queue, 48-hour limit),
- changing sale data on resend, or a duplicate receipt number,
- leaking the seller's personal data (tax ID, which for individuals usually contains the birth number, bank account, address) from a backup, export, log or shared copy of a file,
- another app accessing the register's files or components (PDF sharing, exported components),
- processing a forged backup file or `.p12` certificate.

Do not include real tax IDs, receipts, your certificate or its password in the report. A description and steps to reproduce are enough.

## iPhone

Ostrá evidence běží jen v aplikaci nainstalované z TestFlightu nebo App Storu. Sestavení z Xcode, simulátor a Mac ji zablokují (kódy PROSTŘEDÍ-P9 až P12). Soukromý klíč certifikátu je v Keychainu s ochranou „jen toto zařízení“. Na rozdíl od Android Keystore je to softwarový klíč, který jde technicky přečíst. Kdo by měl podpisovou identitu autora a odemčený spárovaný iPhone, mohl by se k němu vlastním sestavením dostat. Riziko je známé a přijaté.

The live register runs only in the app installed from TestFlight or the App Store. Builds from Xcode, the simulator and a Mac block it (codes PROSTŘEDÍ-P9 to P12). The certificate's private key is stored in the Keychain with "this device only" protection. Unlike in Android Keystore, it is a software key that can technically be read. Someone holding the author's signing identity and an unlocked paired iPhone could reach it with their own build. This risk is known and accepted.

## Podporované verze / Supported versions

Do vydání 1.0 se opravy vydávají jen pro poslední verzi. Until version 1.0, fixes are released for the latest version only.
