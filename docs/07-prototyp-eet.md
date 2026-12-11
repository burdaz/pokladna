# 07 – Prototyp EET modulu (`eet-core`) – NAHRAZENO

> **Stav:** JVM prototyp `eet-core` byl 7. 12. 2026 zahozen při přechodu na Kotlin Multiplatform (`08-volba-technologie.md`). Princip (kanonická serializace šablonou) a jeho ověření níže **platí dál** – kód je nyní v `eet/src/commonMain/.../xml/EetXml.kt` (šablony beze změny), testy v `eet/src/commonTest` a `eet/src/jvmTest`. Aktuální stav a postup: `09-overovaci-prototypy.md`.

Stav k 7. 12. 2026. Modul sestaví, podepíše a odešle datovou zprávu EET 2.0 a vyhodnotí odpověď. Fronta a opakování (eet-android) zatím nejsou.

## Klíčové rozhodnutí: kanonický tvar generujeme sami

Na Androidu chybí JSR-105 (`javax.xml.crypto.dsig`) a Santuario je těžké. Zpráva EET má ale pevnou strukturu (Body → Trzba → Hlavicka + Data, jen atributy). Proto `EetXml` zapisuje `<soap:Body>` a `<ds:SignedInfo>` **rovnou v kanonickém tvaru exc-c14n** a do dokumentu je vkládá beze změny. To, co podepisujeme, je bajtově totéž, co server spočítá kanonikalizací přijatého dokumentu.

## Ověření (provedeno v sandboxu přes Python + lxml + cryptography)

| Kontrola | Výsledek |
|---|---|
| exc-c14n Body (PrefixList `v4`) ze 3 vzorů FS → SHA-256 = DigestValue | ✅ 3/3 |
| exc-c14n SignedInfo (PrefixList `soapenv v4`) → ověření SignatureValue certifikátem ze vzoru | ✅ 3/3 |
| Nový podpis testovacím `.p12` z `CAEET_Playground_2026_v1.zip` = SignatureValue vzoru (RSA PKCS#1 v1.5 je deterministický) | ✅ 3/3 |
| **Naše šablona** (doslovný přepis `EetXml.kt`): lxml c14n Body i SignedInfo z naší obálky = podepsané bajty | ✅ |
| Podpis naší zprávy ověřen nad c14n spočítaným lxml | ✅ |
| E-tržba z naší zprávy projde `EETXMLSchema.xsd` | ✅ |
| Velikost zprávy | 4 511 B (limit 12 kB) |

Skripty: `tools/eet-verify/verify_fs_samples.py` a `tools/eet-verify/verify_template.py`. Argumenty: cesta k `docs/zdroje/oficialni` a k `EetXml.kt`.

Kotlin kód jsem **nemohl zkompilovat** (v sandboxu není Android SDK ani přístup k Maven). Shodu šablon s Python přepisem kontroluje skript přímo nad zdrojákem `EetXml.kt`, ale kompilaci a testy je potřeba pustit lokálně.

## Co je v `eet-core`

| Soubor | Účel |
|---|---|
| `model/Trzba.kt` | `TrzbaData` (neměnná), `TrzbaHlavicka` + `prvni()` / `opakovani()` |
| `format/EetFormat.kt`, `EetValidation.kt` | formáty a masky podle XSD 4.1 |
| `xml/EetXml.kt` | kanonický Body, SignedInfo, obálka WS-Security |
| `xml/EetMessageBuilder.kt` | digest → podpis → obálka, kontrola 12 kB |
| `xml/EetResponseParser.kt` | potvrzení / chyba / varování / SOAP Fault → `EetResult` |
| `crypto/Pkcs12Signer.kt` | podpis z `.p12` (JVM, testy, nástroje) |
| `transport/HttpEetTransport.kt` | `HttpURLConnection`, timeout ≥ 2 s, `X-Global-Transaction-Id` |
| `EetClient.kt` | jeden pokus: podpis + odeslání + vyhodnocení → `Pokus` |

`dataElement` (`<v4:Data …>`) se má uložit k tržbě a při opakování použít beze změny. Mění se jen hlavička: nové UUID, `dat_odesl`, `prvni_zaslani=false`.

## Testy

```bash
./gradlew :eet-core:test
```

- `EetXmlGoldenTest`:
  - digest a podpis proti 3 vzorům FS (vzory jsou veřejné, leží v `src/test/resources/fs-vzory/`);
  - přesný kanonický tvar;
  - well-formed obálka;
  - podpis testovacím `.p12`. Ten se přeskočí, pokud chybí `docs/zdroje/…`, což je případ CI.
- `EetResponseParserTest`: příklady odpovědí ze specifikace.
- `EetFormatTest`, `SpaydTest`.
- `PlaygroundIT`: **skutečné odeslání na playground**, jen ručně a z české sítě:

```bash
EET_PLAYGROUND=1 ./gradlew :eet-core:test --tests '*PlaygroundIT*'
```

Očekávání: ostrý mód → `Prijato`, POK končí `-ff`, `test=true`; opakování s novým UUID → `Prijato`; ověřovací mód → `OverenoOk` (chyba 0).

## Další kroky

1. Lokálně spustit `./gradlew :eet-core:test` a `PlaygroundIT` a opravit případné chyby kompilace.
2. Ověřit podpis potvrzovací zprávy (certifikát GFŘ / I.CA).
3. `eet-android`:
   - import `.p12` do AndroidKeyStore (riziko legacy RC2-40);
   - Room entity tržby a pokusů;
   - WorkManager fronta (trigger na síť, backoff, hlídání 48 h).
