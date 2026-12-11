# Bezpečnost / Security

## Hlášení zranitelností

Aplikace podepisuje a odesílá daňové údaje (EET 2.0) a pracuje s pokladním certifikátem. Zranitelnosti prosím **nehlaste veřejným issue**.

Použijte **GitHub Private vulnerability reporting**: záložka *Security* → *Report a vulnerability*. Odpověď do 7 dnů. Opravu koordinujeme s vámi a zveřejníme po vydání nové verze.

Zajímá nás zejména:

- únik nebo export privátního klíče pokladního certifikátu,
- odeslání tržby do jiného prostředí (playground/produkce), než ve kterém vznikla,
- chyby podpisu nebo kanonikalizace zprávy EET,
- ztráta nebo neodeslání tržby (fronta, lhůta 48 h),
- únik osobních údajů (e-mail zákazníka).

## Reporting a vulnerability (English)

Please do **not** open a public issue. Use GitHub *Security* → *Report a vulnerability* (private vulnerability reporting). We aim to respond within 7 days.

## Podporované verze

Do vydání 1.0 se opravy vydávají jen pro poslední verzi.
