# 10 – Výběr testovací tiskárny (58 mm, BLE, ESC/POS)

Stav 11. 12. 2026. Cíl: levná 58mm termotiskárna, která tiskne z **Androidu i iPhonu** přes **Bluetooth Low Energy** příkazy **ESC/POS**. Důvody viz `08-volba-technologie.md`: iOS nepustí klasický Bluetooth SPP bez MFi.

## Doporučení

| Pořadí | Model | Cena (CZ, orientačně) | Proč | Rizika |
|---|---|---|---|---|
| **1 (doporučeno)** | **GOOJPRT PT-210** | cca 470–1 050 Kč ([Zboží.cz](https://www.zbozi.cz/vyrobek/goojprt-pt-210/): Allegro od 470 Kč; [Kaufland](https://www.kaufland.cz/product/342889447/) cca 960 Kč; [Fruugo](https://www.fruugo.cz/58mm-thermal-receipt-printer-bluetooth-wireless-mini-bill-printer-portable-pocket-ticket-printer-compatible-with-android-devices-with-storage-bag/p-421409165-887573195)) | BT 4.0 (klasický + BLE), manuál uvádí iOS ([manuals.plus](https://manuals.plus/asin/B09BYC2K1T)); prokazatelně funguje s open-source BLE knihovnami ([KevinGong2013/Printer #82](https://github.com/KevinGong2013/Printer/issues/82), [Waitlist App](https://waitlistapp.org/page/printing-setup-guide)) | GATT služba se liší podle firmwaru: ISSC `49535343…`, `FF00`, `18F0` nebo `E7810A71…` ([PyPI goojprt-pt210-sdk](https://pypi.org/project/goojprt-pt210-sdk/0.1.3/), [gist](https://gist.github.com/JakubAndrysek/caf19af777b460c420612f692e9f16e8)). Prodejci z marketplace, kvalita kusů kolísá. |
| 2 | **Dotykačka – Mobilní Dual Bluetooth tiskárna 58 mm** (HW008008, podle fotek Rongta RONPR58) | 2 490 Kč bez DPH / 3 013 Kč s DPH ([dotykacka.cz](https://dotykacka.cz/e-shop/mobilni-dual-bluetooth-tiskarna-58-mm/)) | český prodejce a podpora, výslovně „Bluetooth 2.0 a 4.0, ESC/POS, Android i iOS“, 384 bodů/řádek, baterie 2 000 mAh, pouzdro na opasek | nelze koupit online (kontaktní formulář); GATT UUID neznámé |
| 3 | **Gprinter GP-58 (BLE varianta)** | neověřeno | ověřeno s BLE knihovnou ([KevinGong2013/Printer #82](https://github.com/KevinGong2013/Printer/issues/82)): služby `18F0`, ISSC i `E7810A71…`, tiskne přes `E7810A71…/BEF8D6C9…` | **pakety max. 20 B**, jinak tiskne nesmysly; dostupnost v ČR neověřena |
| později | MFi tiskárny s oficiálním SDK: Epson TM-P20II, Star SM-L200, Bixolon SPP-C200iK (cca 5 000–5 400 Kč, [bixolon.cz](https://bixolon.cz/tiskarny-mobilni/), [Suntech](https://www.suntech.cz/kancelar-pokladni-systemy-pokladni-tiskarny-mobilni_c11480166.html)) | 5 000 Kč a víc | spolehlivé, s podporou výrobce | MFi = vlastní SDK výrobce místo obecného BLE ESC/POS, tedy další integrace. Až pro „profesionální“ variantu. |

**Návrh:** koupit **2× PT-210** (levné, dva kusy pro porovnání firmwaru). Pokud chcete jistotu českého prodejce, přidat Dotykačka Dual.

## Čemu se vyhnout

- Modely „jen Android“ (např. [Dotykačka Mobilní Bluetooth 58 mm](https://dotykacka.cz/e-shop/mobilni-bluetooth-tiskarna-58-mm/)), MUNBYN IMP006 a další, kde je výslovně „not compatible with iOS“. Mají jen klasický SPP: na Androidu použitelné přes SPP (`47`), na iPhonu ne.
- Rongta RPP02/RPP02N: prodejci uvádějí jen Android/Windows, BLE neověřeno.
- „Cat printers“ / PUQU Q00/Q20: BLE, ale proprietární protokol místo ESC/POS. S knihovnami nefungují ([#82](https://github.com/KevinGong2013/Printer/issues/82)).
- Levné listingy na Kauflandu a Allegru typu „Aibecy 58mm, kompatibilní s iOS“: bez modelového označení nejde ověřit, zda je to BLE.

## Kontrola před nákupem / po vybalení

1. Inzerát uvádí **iOS** nebo **Bluetooth 4.0 / BLE / dual mode** a **ESC/POS**.
2. Po vybalení ověřit v aplikaci **nRF Connect** (Android i iOS) nebo **LightBlue** (iOS), že tiskárna inzeruje GATT službu a zapisovatelnou charakteristiku. Zapsat UUID sem do tabulky níže.
3. V aplikaci vytisknout zkušební stránku (Nastavení › Tiskárna, `47` kap. 7).

## Známé GATT služby a charakteristiky tiskáren

| Služba | Zápis | Typicky |
|---|---|---|
| `E7810A71-73AE-499D-8C15-FAA9AEF0C3F2` | `BEF8D6C9-9C21-4C9E-B632-BD58C1009F9F` | Gprinter, Xprinter, Munbyn, Cashino PTP-II |
| `49535343-FE7D-4AE5-8FA9-9FAFD205E455` | `49535343-8841-43F4-A8D4-ECBE34729BB3` | Microchip ISSC (GOOJPRT, mnoho 58mm) |
| `000018F0-…` | `00002AF1-…` | „generic“, Epson-kompatibilní |
| `0000FFE0-…` / `0000FF00-…` | `FFE1` / `FF02` | HM-10 / Telink UART můstky |

Zdroj: [KevinGong2013/Printer #82](https://github.com/KevinGong2013/Printer/issues/82). `VyberCharakteristiky` (docs/47 kap. 5.1) hledá služby v tomto pořadí, pak vzor UART a nakonec první zapisovatelnou charakteristiku ve službě se 128bitovým UUID.

## Důsledky pro kód (provedeno 11. 12. 2026)

- `VyberCharakteristiky` (dříve `BlePrinter`, od PT2b `BleTransport`): pořadí známých služeb podle tabulky výše (`E7810A71…` → ISSC → `18F0` → `FFE0` → `FF00`).
- Výchozí velikost BLE paketu **20 B** (bezpečná pro všechny; Gprinter s většími pakety tiskne nesmysly). Větší bloky jen jako volitelná optimalizace po ověření konkrétní tiskárny.

- Zápis s odezvou má přednost před zápisem bez odezvy; deny-list služeb DFU/OTA při výběru charakteristiky; propustnost (B/s) se měří při zkušebním tisku (`47`).

## Referenční tiskárna: Cashino PTP-II DUAL BT (self-test 22. 12. 2026)

Zdroj: self-test tiskárny (autor), bez MAC adresy a sériového čísla kusu. Návrh využití: `47`.

- Systém `PTP-II/BT24`, FW `V5.15 20200305`; sekce `[BT_SPP + BLE]` (dual mode: SPP i BLE), název `PTP-II`, PIN `0000`.
- Výchozí písmo 12×24 (32 znaků na řádek při 384 bodech), výchozí kódová stránka **CP437**, takže čeština textem nejde a účtenka se tiskne rastrem.
- **UART 9600 8N1 s HW flow control** (self-test): obavu ze stropu asi 960 B/s S5 u SPP nepotvrdila, viz níže; u BLE neověřeno.
- Idle 60 s, automatické vypnutí po 120 min.
- **S5 přes SPP (23. 12. 2026, `09` kap. 11; build před #159):**
  - GATT: služba `E7810A71-73AE-499D-8C15-FAA9AEF0C3F2`, v ní jediná charakteristika `BEF8D6C9-9C21-4C9E-B632-BD58C1009F9F` (read, write, write without response, notify, indicate); inzeruje ji, BLE adresa je shodná s klasickou;
  - rychlost SPP asi 7–10 kB/s (aplikace hlásí nejvýš 10 258 B/s, horní odhad), rastrová účtenka asi 4–6 s (odhad);
  - `GS v 0` s výchozím přenosem: rastr v pořádku = výchozí profil; jednou useknutý konec stránky, oprava #159 na tiskárně neověřena;
  - `ESC *` (8 i 24) jen s pomalým přenosem (20 B / 25 ms), jinak rozsypaný;
  - jednotka `ESC J` je asi 1/360″, ne 1 bod (odhad z fotek výtisku), proto „Zrychlit tisk“ zužoval mezery;
  - `DLE EOT 1` přes SPP (#159, `47` kap. 13.4) na tiskárně ještě neověřeno.
- **BLE zatím neověřeno** (S5 krok 3).

## Výsledky testů (doplnit)

| Tiskárna | FW / název BLE | Služba / charakteristika | Paket | B/s | Android | iOS | CP852 | Rastr | Pozn. |
|---|---|---|---|---|---|---|---|---|---|
| Cashino PTP-II (BT24, V5.15) | `PTP-II` | `E7810A71…` / `BEF8D6C9…` | SPP blok 256 B; BLE neověřeno | SPP asi 7–10 kB/s | SPP ✅ (jednou useknutý konec, #159 neověřeno), BLE ☐ | ☐ | netestováno (rastr) | `GS v 0` rastr ✅; `ESC *` jen pomalu | `ESC J` asi 1/360″ |
