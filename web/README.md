# Web Stánkové pokladny (pokladna.ok3nko.cz)

Statický web: čisté HTML a CSS, bez sestavování a cizích zdrojů. Jediný JavaScript je krátký vložený skript přepínače den/noc v `<head>` (stejný na všech stránkách, viz [Přepínač den/noc a otisk v CSP](#přepínač-dennoc-a-otisk-v-csp)); bez něj se web řídí nastavením systému. Otevře se i lokálně poklepáním na `index.html`.

| Soubor | Obsah |
|---|---|
| `index.html` | o aplikaci a **stažení** (jediné místo s odkazy ke stažení) |
| `navod.html` | uživatelský návod |
| `soukromi.html` | přepis `PRIVACY.md` (zdroj pravdy je `PRIVACY.md`); adresa zásad pro Google Play |
| `styl.css`, `ikona.svg` | vzhled, ikona podle ikony aplikace |
| `obrazky/` | snímky aplikace (testovací verze z emulátoru) |
| `stahnout/` | APK, jen na serveru; `*.apk` je v `.gitignore` |

## Nahrání

Z kořene repozitáře (`server` a cestu nahradit):

```bash
rsync -av --exclude README.md --exclude .DS_Store web/ server:/var/www/pokladna/
```

Bez `--delete`, jinak by rsync smazal `stahnout/` na serveru.

## nginx

Hlavičky do samostatného souboru, protože `add_header` v bloku `location` zruší všechny zděděné.

`/etc/nginx/snippets/pokladna-hlavicky.conf`:

```nginx
add_header Content-Security-Policy "default-src 'none'; script-src 'sha256-sODF/OO19Dn7vkBoDlIljQOP69rq5IB0ixRhB48YFwA='; style-src 'self'; img-src 'self'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'" always;
add_header Strict-Transport-Security "max-age=31536000" always;
add_header X-Content-Type-Options "nosniff" always;
add_header Referrer-Policy "no-referrer" always;
add_header Permissions-Policy "camera=(), microphone=(), geolocation=()" always;
```

Vhost:

```nginx
server {
    listen 80;
    listen [::]:80;
    server_name pokladna.ok3nko.cz;
    location /.well-known/acme-challenge/ { root /var/www/acme; }
    location / { return 301 https://$host$request_uri; }
}

server {
    listen 443 ssl;
    listen [::]:443 ssl;
    http2 on;                       # nginx starší než 1.25.1: místo toho „listen 443 ssl http2;“
    server_name pokladna.ok3nko.cz;

    ssl_certificate     /etc/letsencrypt/live/pokladna.ok3nko.cz/fullchain.pem;
    ssl_certificate_key /etc/letsencrypt/live/pokladna.ok3nko.cz/privkey.pem;
    ssl_protocols TLSv1.2 TLSv1.3;

    root /var/www/pokladna;
    index index.html;
    charset utf-8;
    server_tokens off;
    include snippets/pokladna-hlavicky.conf;

    location / {
        try_files $uri $uri/ =404;
        expires 1h;
    }

    location ~ \.apk$ {
        types { }
        default_type application/vnd.android.package-archive;
        add_header Content-Disposition "attachment" always;
        include snippets/pokladna-hlavicky.conf;
        try_files $uri =404;
    }

    location ~ /\.      { return 404; }
    location = /README.md { return 404; }
}
```

Certifikát pro HTTPS například `certbot certonly --webroot -w /var/www/acme -d pokladna.ok3nko.cz`. Poprvé zapnout jen blok pro port 80, vydat certifikát a pak přidat blok pro 443. Po změně `nginx -t` a `systemctl reload nginx`.

Kontrola po nasazení:

```bash
curl -sI https://pokladna.ok3nko.cz/ | grep -i 'content-security\|strict-transport'
curl -sI https://pokladna.ok3nko.cz/stahnout/pokladna-X.Y.Z.apk | grep -i 'content-type\|disposition\|content-security'
```

CSP povoluje jen vlastní CSS, obrázky a jeden skript podle otisku. Vložený `style="…"`, atribut `onclick=…`, jiný `<script>` nebo obrázek odjinud proto nebude fungovat, a to je záměr.

## Přepínač den/noc a otisk v CSP

Skript v `<head>` čte a ukládá volbu režimu v `localStorage` (klíč `pokladna-rezim`, hodnoty `svetly`/`tmavy`), nastaví atribut `data-rezim` na `<html>` a odkryje tlačítko v hlavičce. Bez skriptu (vypnutý JavaScript, chybějící nebo špatný otisk v CSP) zůstane tlačítko skryté a barvy se řídí systémem. Kdo jednou přepne, má volbu uloženou trvale; k řízení podle systému se vrátí jen smazáním dat webu v prohlížeči.

**Otisk se mění s každou změnou skriptu**, i o mezeru nebo konec řádku. Skript musí být na všech stránkách bajtově stejný. Po změně z kořene repozitáře přepočítat (otisk obsahu mezi `<script>` a `</script>`, bez značek):

```bash
grep -c '<script' web/*.html    # na každé stránce právě 1
for f in web/*.html; do perl -0777 -ne 'print $1 if /<script>(.*?)<\/script>/s' "$f" | openssl dgst -sha256 -binary | base64; done
```

Všechny řádky musí vyjít stejně. Otisk `47DEQpj8HBSa+/TImW+5JCeuQeRkm5NMpJWZG3hSuFU=` je otisk prázdného textu: skript se nenašel (chybí, nebo má `<script>` atribut). Výsledek zapsat do řádku CSP výše jako `script-src 'sha256-…'` a shodu ověřit `grep -c "sha256-<otisk>" web/README.md` (musí vyjít 1). Řádek CSP pak přenést do `pokladna-hlavicky.conf` na serveru, nasadit spolu s webem a po `systemctl reload nginx` ověřit:

```bash
curl -sI https://pokladna.ok3nko.cz/navod.html | grep -io "script-src '[^']*'"
```

Nesedí-li otisk, prohlížeč skript zablokuje (v konzoli hlásí porušení CSP) a web se chová jako bez JavaScriptu. CI otisk nekontroluje.

## Vydání nové verze

Všechno je v `index.html` v části označené **STAŽENÍ**. Postup sestavení je v `docs/21`.

1. **APK:** z `build/release/` zkopírovat `pokladna-X.Y.Z.apk` na server do `stahnout/`. SHA-256 souboru na serveru porovnat s výstupem sestavení (`sha256sum`).
2. **`index.html`, STAŽENÍ 2 z 2:** změnit číslo verze (v textu i v odkazu), datum a SHA-256.
3. **`index.html`, STAŽENÍ 1 z 2 (Google Play):** vydání v obchodě se připravuje (`docs/42`), na webu je zatím jen „Připravuje se“ bez odkazu. Odkomentovat, až v něm bude aplikace veřejná. Teprve potom případně přidat oficiální odznak podle pravidel Googlu. Obrázek uložit sem, ne odkazovat na cizí server.
4. **Otisk podpisového certifikátu** se mezi verzemi nemění. Musí souhlasit s `tools/release/cert-sha256.txt`.
5. **Návod a seznam funkcí:** projít místa `K OVĚŘENÍ` (`grep -n "K OVĚŘENÍ" web/*.html`) a texty aplikace v `class="ui"` porovnat s resources.
6. **`PRIVACY.md`** se změnil? Promítnout do `soukromi.html` včetně data poslední změny.
7. Nahrát web a stažený soubor zkusit nainstalovat v telefonu.

## Snímky aplikace

Jen z emulátoru a testovací verze, s vymyšlenými údaji, bez EIČ a POK. Zmenšit na 576 × 1280 bodů a `pngquant`, uložit do `obrazky/` pod stejnými názvy a upravit `alt` v `index.html` v části **SNÍMKY APLIKACE**. Text o pruhu TEST ponechat.

## Co na web nepatří

EIČ, číslo evidenční jednotky, POK, číslo účtu ani e-mail autora (výjimka: `pokladna@ok3nko.cz` v zásadách soukromí, jen pro osobní údaje), nic z `docs/zdroje/`, logo ani vzhled Finanční správy, cizí skripty, písma a měření návštěvnosti.
