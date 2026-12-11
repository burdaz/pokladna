# Zásady ochrany osobních údajů – Stánková pokladna

*Platné od verze 0.1, poslední změna 11. 12. 2026.*

Aplikace **neshromažďuje žádná data pro autora ani třetí strany** a nemá žádný server.

## Co aplikace ukládá a kam

Vše je **jen ve vašem zařízení**:

- tržby, položky, stav evidence EET, potvrzovací kódy (POK), uzávěrky;
- údaje prodávajícího pro účtenku a nastavení;
- pokladní certifikát: privátní klíč v systémovém úložišti klíčů (Android Keystore / iOS Keychain), nevyexportovatelný.

**Zálohu a export** vytváříte vy a ukládáte, kam sami zvolíte. Záloha není šifrovaná a obsahuje obchodní data, neobsahuje klíč certifikátu.

## S kým aplikace komunikuje

- **Finanční správa ČR**: odesílání údajů o tržbách podle zákona č. 180/2026 Sb. o evidenci tržeb (EIČ, číslo evidenční jednotky, pokladny, pořadové číslo, datum a čas, částka) a obnova certifikátu u CA EET.
- **Vaše tiskárna** přes Bluetooth: tisk účtenky.
- **E-mailová aplikace nebo sdílení** ve vašem zařízení, pokud zákazníkovi posíláte účtenku. E-mailovou adresu zákazníka aplikace **neukládá**.

## Co aplikace nedělá

- žádná analytika, telemetrie, reklama ani hlášení pádů na server;
- žádné sdílení dat s třetími stranami (kromě Finanční správy podle zákona).

Logy aplikace zůstávají v zařízení. Odeslat je můžete jen vy, ručně (export logu).

## Kontakt

Dotazy k ochraně údajů: issue v repozitáři [github.com/burdaz/pokladna](https://github.com/burdaz/pokladna).

---

# Privacy policy (English)

The app **does not collect any data** for the author or third parties and has no server. Sales records, settings and the cash-register certificate (private key in Android Keystore / iOS Keychain) stay **on your device**. The app communicates only with the **Czech Financial Administration** (legally required sales registration, certificate renewal), with your **Bluetooth printer**, and with your device's **e-mail/share** function when you send a receipt; customer e-mail addresses are not stored. No analytics, telemetry, ads or crash reporting. Backups and exports are created and stored by you (backups are unencrypted and do not contain the certificate key).
