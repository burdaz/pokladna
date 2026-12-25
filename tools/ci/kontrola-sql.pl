#!/usr/bin/env perl
# Kontrola SQL v produkčních zdrojích (docs/16 kap. 4.2; návrh PR 2 kap. 9, Z1–Z11) a souborů DB (Z12, Z12b,
# docs/22 kap. 6.2: žádné mazání, přesun ani přepis obsahu souborů mimo implementace UpravySouboruDb).
#
# Rozsah Z12/Z12b: všechny produkční *.kt v repu (ne jen core/src) – mazání nebo přepis souboru DB by
# mohl přidat i shared nebo aplikace. Výjimky jsou vázané na přesné cesty (bz 2), ne na název souboru:
#   core/src/jvmCommon/kotlin/cz/ok3nko/pokladna/core/db/UpravySouboruFile.kt  (Android a JVM)
#   core/src/iosMain/kotlin/cz/ok3nko/pokladna/core/db/UpravySouboruIos.kt     (iOS)
#   shared/src/androidMain/kotlin/cz/ok3nko/pokladna/uctenka/PdfUctenkyAndroid.kt a
#   shared/src/iosMain/kotlin/cz/ok3nko/pokladna/uctenka/PdfUctenkyIos.kt      (PDF účtenky v cache/uctenky a úklid
#                                                                             po 24 h, docs/34, autor 15. 12. 2026)
#   shared/src/androidMain/kotlin/cz/ok3nko/pokladna/export/SouboryExportuAndroid.kt
#                                          (export CSV: zápis do systémového výběru, kopie pro sdílení v
#                                          cache/export-csv a úklid po 24 h, docs/40 kap. 6.5, autor 17. 12. 2026;
#                                          jen Android; od 19. 12. 2026 tudy prochází i ZIP zálohy s celou DB
#                                          (docs/41 kap. 7, souhlas autora schválením návrhu), pravidla a cesty
#                                          se nemění; openOutputStream/"wt" Z12b nehlídá)
#   shared/src/iosMain/kotlin/cz/ok3nko/pokladna/export/SouboryExportuIos.kt
#                                          (iOS obdoba: kopie pro sdílení v tmp/export-csv (.tmp → rename), úklid po
#                                          24 h včetně prázdných zástupných souborů saveru v tmp/, koordinovaný zápis
#                                          do výběru, docs/53 kap. 4.1, autor 24. 12. 2026; od 25. 12. 2026 i vytvoření
#                                          zástupného souboru saveru v kořeni tmp/ (writeToURL) a smazání vybraného
#                                          cíle (removeItemAtURL, jen regulární soubor), docs/53 kap. 2.1)
#   core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/log/*.kt               (rotace a export logu ve vlastním
#                                                                             adresáři logs/export-logu, nikdy adresář DB)
# PR 7a (docs/32 kap. 3.3) – jen konkrétní tokeny na konkrétních cestách, ne celý soubor:
#   core/src/androidMain/kotlin/cz/ok3nko/pokladna/core/platform/SouborTrezoru.android.kt   Z12 jen renameTo(, Z12b jen
#                                          FileOutputStream (soubor trezoru: .tmp → rename; nikdy mazání)
#   core/src/androidMain/kotlin/cz/ok3nko/pokladna/core/platform/AndroidZarizeniTrezor.kt   Z12 jen deleteEntry(
#                                          (stará značka instalace v AndroidKeyStore; aliasy podle regexu v kódu)
# PT2a (docs/47 kap. 7.3, autor 22. 12. 2026) – profil tiskárny noBackupFilesDir/tiskarna.cfg, jen přesné tvary:
#   shared/src/androidMain/kotlin/cz/ok3nko/pokladna/printing/UlozisteTiskarnySoubor.kt   Z12 jen tmp.renameTo(soubor)
#                                          a soubor.delete(), Z12b jen FileOutputStream(tmp)
# iOS-B B2 (docs/53 kap. 6.2, Q5 A, autor 24. 12. 2026) – tentýž profil na iPhonu (Application Support/tiskarna.cfg,
#   .tmp → rename, „Zapomenout tiskárnu“), jen tyto tokeny:
#   shared/src/iosMain/kotlin/cz/ok3nko/pokladna/printing/UlozisteTiskarnyIos.kt   Z12 jen removeItemAtPath a přesně
#                                          rename(tmp, soubor) (i import platform.posix.rename), Z12b jen writeToFile
#                                          (i import)
# PT4 (docs/47 kap. 13.5, autor 23. 12. 2026) – systémový tisk: zápis PDF do deskriptoru tiskové fronty (ne soubor):
#   shared/src/androidMain/kotlin/cz/ok3nko/pokladna/uctenka/SystemovyTisk.android.kt   Z12b jen FileOutputStream(fd)
# iOS-A (docs/52 kap. 3.4, autor 23. 12. 2026) – sonda chráněných dat Application Support/sonda-ochrany (1 B, mimo
#   adresář DB, NSDataWritingWithoutOverwriting – nikdy přepis):
#   core/src/iosMain/kotlin/cz/ok3nko/pokladna/core/db/SondaOchranyIos.kt   Z12b jen token writeToFile (volání
#                                          i import platform.Foundation.writeToFile); jiné tokeny Z12/Z12b ne
# Cesta se porovnává od kořene repa, kotveně ^ (git ls-files dává relativní cesty). Samotest předá
# KONTROLA_SQL_KOREN = dočasný adresář; z cesty se pak odřízne prefix „<koren>/<číslo vzorku>/“.
#
# Z13: tovární funkce NazevSouboru.*.zeSouboruDb( jen v core/.../db/ParametryDb.kt (SouborDb, bz 3).
# Z14a–d: čtení nedůvěryhodné DB (docs/24 kap. 5.3, 11): v CteniZarizeni.kt jen dotaz("literál"); v literálech
#      souborů zpevněného čtení žádný zápis ani PRAGMA mimo allowlist; ulozStavRady( se v core nevolá;
#      otevriNeduveryhodnou jen z CteniZarizeni.kt a zaloha/CteniZdroje.kt (docs/43 kap. 5; deklarace v UlozisteDb.kt);
#      Z14a a Z14b platí i pro CteniZdroje.kt, kde je navíc povoleno dotaz("literál", od, do) s identifikátory.
# Z14c, Z15–Z16 (docs/25 kap. 2.6), všechny produkční .kt: zápis stavu řady a času FS jen obal trezoru
#      a rada/StavRadyTrezor.kt; přidělení čísla jen rada/PrideleniCisla.kt [MERGE]; zápisy evidence
#      a konfigurace jen v prodej/ a rada/VolbaZ.kt; přístup k DB mimo core/src nikde; surové SQL (literály
#      s DML nad evidencí, řízení transakce, driver.execute/executeQuery) jen v db/; transakce jen v ZapisDb
#      a migracích. Z17: zápis udalost jen na určených místech, prefix „potvrzeno;“ a „;restart=1“ jen
#      AuditProdeje.kt, cisloPropadloPoRestartu jen rada/VolbaZ.kt. Z15b i zalozitPokladnu/upravitPokladnu.
# Z18 (docs/28 kap. 14.3, PR 6): fronta EET – zápisové labely jen RepozitarFronty.kt, konstanty B-2 a vyhodnotPro
#      jen PolitikaProstredi.kt (fáze 5: každá konstanta B-2 jediná `const val`; branaB2OtevrenaPro jen
#      EetTransport.kt), vytvor jen FrontaEet.kt, podpisOveren jen ze ZdrojOvereniPodpisu, vlastní
#      PodpisProcesu jen VYCHOZI, ve fronta/ a cas/ žádné .message ani throwable =. Z17 + AuditFronty.kt,
#      zdroj=POTVRZENI jen cas/HlidaniCasuZaklad.kt; Z14c + ZapisCasuFs/poPrijeti jen cas/, StavRadyTrezor, PokladnaCore.
# Z20 (docs/35 kap. 3.8, PR B): zápisové labely předvoleb jen core/…/predvolby/, vydanaUctenkaQueries.vlozit jen
#      core/…/vydani/EvidenceUctenekDb.kt (i typy PredvolbaQueries, VydanaUctenkaQueries).
# Z21 (docs/35 kap. 3.8): VACUUM bez INTO nikde, VACUUM INTO jen db/Snimkovac.kt; Z15c i nad tabulkami fáze 4.
# Použití: perl tools/ci/kontrola-sql.pl <soubory…>
#          perl tools/ci/kontrola-sql.pl --stdin0 < seznam   (názvy oddělené NUL, volá kontrola-sql.sh)
# Exit: 0 = v pořádku, 1 = porušení, 2 = chyba (nečitelný soubor, prázdný seznam, chybný seznam výjimek).
#
# .sq/.sqm: komentáře (-- a /* */) se nahradí mezerou; řetězce '…' i identifikátory "…" zůstanou.
# .kt: tokenizér zachová řetězce ("…", """…""", '…') a odstraní komentáře // a /* */ (i vnořené),
#      kód za komentářem na témž řádku se kontroluje. V raw stringu se odstraní okraj trimMargin (|)
#      a SQL komentáře /* */ uvnitř řetězců (SQLite by je ignorovalo).
#      Zbytkové riziko: řetězcové šablony ${…} s uvozovkami uvnitř a vlastní prefix trimMargin.
use strict;
use warnings;

my $povolene_soubor = $ENV{KONTROLA_SQL_POVOLENO} // 'tools/ci/kontrola-sql-povoleno.txt';

# Z11 (O11 [F2], review schémového PR bz 3, op 3): povolení po objektech, ne po souborech. Řádky seznamu:
#   vymenitelny<TAB>objekt<TAB>důvod                      – objekt schématu, který smí .sqm vyměnit;
#   cesta/k/souboru.sqm<TAB>objekt<TAB>důvod<TAB>review   – v tomto .sqm smí být DROP objektu (jen vyměnitelného),
#                                                           a to jen s CREATE téhož typu a názvu v témže .sqm;
#                                                           ALTER TABLE … RENAME/DROP jen s řádkem pro tabulku.
# Objekt neuvedený jako vyměnitelný (např. trzba_data_nemenna) nejde povolit nikdy: chybný seznam = exit 2.
my (%vymenitelny, %drop_povoleno);
if (-e $povolene_soubor) {
    open(my $p, '<:raw', $povolene_soubor) or do { print STDERR "kontrola-sql: nelze číst $povolene_soubor: $!\n"; exit 2 };
    my @zaznamy;
    while (my $r = <$p>) {
        next if $r =~ /^\s*(#|$)/;
        chomp $r;
        my @c = split /\t/, $r, -1;
        if (@c == 3 && $c[0] eq 'vymenitelny' && $c[1] =~ /^\w+$/ && length $c[2]) {
            $vymenitelny{lc $c[1]} = 1;
        } elsif (@c == 4 && $c[0] =~ /\.sqm$/ && $c[1] =~ /^\w+$/ && length $c[2] && length $c[3]) {
            push @zaznamy, [$c[0], lc $c[1], $r];
        } else {
            print STDERR "kontrola-sql: chybný řádek v $povolene_soubor (čekáno vymenitelny<TAB>objekt<TAB>důvod "
                . "nebo soubor.sqm<TAB>objekt<TAB>důvod<TAB>review): $r\n";
            exit 2;
        }
    }
    close $p;
    for my $z (@zaznamy) {
        my ($soubor, $objekt, $r) = @$z;
        unless ($vymenitelny{$objekt}) {
            print STDERR "kontrola-sql: objekt není vyměnitelný (chybí řádek vymenitelny) v $povolene_soubor: $r\n";
            exit 2;
        }
        $drop_povoleno{$soubor}{$objekt} = 1;
    }
}

# Text právě kontrolovaného souboru (bez komentářů) pro Z11: CREATE téhož objektu v témže .sqm
my $aktualni_text = '';
my $aktualni_pozice = 0;    # začátek aktuálního nálezu v $aktualni_text (pro pravidla závislá na okolí)

# Pozice uvnitř těla triggeru (poslední CREATE TRIGGER před ní je novější než poslední END;): Z20 – těla triggerů
# smějí číst i měnit jiné tabulky, jen samostatné DML mimo vlastní .sq ne.
sub v_tele_triggeru {
    my ($text, $poz) = @_;
    my $pred = substr($text, 0, $poz);
    my ($a, $b) = (-1, -1);
    while ($pred =~ /\bCREATE\s+TRIGGER\b/gi) { $a = $-[0] }
    while ($pred =~ /\bEND\s*;/gi) { $b = $-[0] }
    return $a > $b ? 1 : 0;
}

sub z11_povoleno {
    my ($f, $m) = @_;
    return 0 unless $f =~ /\.sqm$/;
    my $p = $drop_povoleno{$f} or return 0;
    if ($m =~ /^DROP\s+(TABLE|TRIGGER|INDEX)\b(?:\s+IF\s+EXISTS\b)?\s*[`"\[]?(\w+)/i) {
        my ($typ, $objekt) = (uc $1, lc $2);
        return 0 unless $p->{$objekt};
        my $create = $typ eq 'INDEX' ? qr/CREATE\s+(?:UNIQUE\s+)?INDEX/i : qr/CREATE\s+$typ/i;
        return $aktualni_text =~ /\b$create\s+(?:IF\s+NOT\s+EXISTS\s+)?[`"\[]?\Q$objekt\E\b/i ? 1 : 0;
    }
    if ($m =~ /^ALTER\s+TABLE\s+[`"\[]?(\w+)/i) {
        return $p->{lc $1} ? 1 : 0;
    }
    return 0;
}

sub zaklad { my ($f) = @_; $f =~ s{.*/}{}; return $f }

# Cesta od kořene repa: v hlavním režimu beze změny, v samotestu bez prefixu dočasného adresáře.
my $koren = $ENV{KONTROLA_SQL_KOREN};
sub relativni {
    my ($f) = @_;
    $f =~ s{^\Q$koren\E/\d+/}{} if defined $koren && length $koren;
    return $f;
}

# Z12/Z12b: jen .kt; výjimky vázané na přesné cesty (viz hlavička)
my $BALICEK = 'kotlin/cz/ok3nko/pokladna/core';
my $PROFIL_TISKARNY = 'shared/src/androidMain/kotlin/cz/ok3nko/pokladna/printing/UlozisteTiskarnySoubor.kt';
my $PROFIL_TISKARNY_IOS = 'shared/src/iosMain/kotlin/cz/ok3nko/pokladna/printing/UlozisteTiskarnyIos.kt';
my $SYSTEMOVY_TISK = 'shared/src/androidMain/kotlin/cz/ok3nko/pokladna/uctenka/SystemovyTisk.android.kt';
my $SONDA_OCHRANY = "core/src/iosMain/$BALICEK/db/SondaOchranyIos.kt";
sub vyjimka_souboru {
    my ($f) = @_;
    return 1 if $f !~ /\.kt$/;
    my $r = relativni($f);
    return $r =~ m{^core/src/jvmCommon/\Q$BALICEK\E/db/UpravySouboruFile\.kt$}
        || $r =~ m{^core/src/iosMain/\Q$BALICEK\E/db/UpravySouboruIos\.kt$}
        || $r =~ m{^core/src/commonMain/\Q$BALICEK\E/log/[^/]+\.kt$}
        || $r eq 'shared/src/androidMain/kotlin/cz/ok3nko/pokladna/uctenka/PdfUctenkyAndroid.kt'
        || $r eq 'shared/src/iosMain/kotlin/cz/ok3nko/pokladna/uctenka/PdfUctenkyIos.kt'
        || $r eq 'shared/src/androidMain/kotlin/cz/ok3nko/pokladna/export/SouboryExportuAndroid.kt'
        || $r eq 'shared/src/iosMain/kotlin/cz/ok3nko/pokladna/export/SouboryExportuIos.kt';
}

my $CTENI_ZARIZENI = "core/src/commonMain/\Q$BALICEK\E/zarizeni/CteniZarizeni\\.kt";
# docs/43 kap. 5: druhý soubor čtení nedůvěryhodné DB (kopie DB ze zálohy při obnově); autor schválil 19. 12. 2026
my $CTENI_ZDROJE = "core/src/commonMain/\Q$BALICEK\E/zaloha/CteniZdroje\\.kt";
# docs/25 kap. 2.6: kořen balíčku core v commonMain a soubory balíčku db/ (všechny zdrojové sady)
my $CORE = "core/src/commonMain/\Q$BALICEK\E";
my $DB_KT = "core/src/\\w+/\Q$BALICEK\E/db/[^/]+\\.kt";

my @ZAKAZY = (
    { id => 'Z1',  re => qr/\bOR\s+(?:REPLACE|IGNORE|FAIL|ROLLBACK)\b(?!\s*\()/i, povoleno => sub { 0 } },
    { id => 'Z2',  re => qr/\bREPLACE\s+INTO\b/i, povoleno => sub { 0 } },
    { id => 'Z3',  re => qr/\bON\s+CONFLICT\b(?:\s*\([^)]*\)\s*DO\s+UPDATE\b)?/i,
      povoleno => sub { my ($f, $m) = @_; zaklad($f) eq 'Konfigurace.sq' && $m =~ /\bDO\s+UPDATE\b/i } },
    { id => 'Z4',  re => qr/\bDO\s+NOTHING\b/i, povoleno => sub { 0 } },
    { id => 'Z5',  re => qr/\bRAISE\s*\(\s*IGNORE\b/i, povoleno => sub { 0 } },
    { id => 'Z6',  re => qr/\bCONFLICT_(?:REPLACE|IGNORE|FAIL|ROLLBACK)\b|\b(?:insert|update)WithOnConflict\b|\breplaceOrThrow\b|\.replace\s*\(\s*"[^"]*"\s*,\s*null\b/i,
      povoleno => sub { 0 } },
    { id => 'Z7',  re => qr/\bOR\s*"\s*\+\s*"\s*(?:REPLACE|IGNORE|FAIL|ROLLBACK)\b|\bREPLACE\s*"\s*\+\s*"\s*INTO\b/i, povoleno => sub { 0 } },
    # Z8: shoda včetně jednoho znaku kontextu; v PragmyDb.kt povolený jen přesný token
    #     "ignore_check_constraints" (klíč mapy pro zpětné čtení), ne zápis ani spojování řetězců
    { id => 'Z8',  re => qr/.?(?:ignore_check_constraints|writable_schema|defer_foreign_keys).?/is,
      povoleno => sub { my ($f, $m) = @_; zaklad($f) eq 'PragmyDb.kt' && $m eq '"ignore_check_constraints"' } },
    # Z9: zápis FK a rekurzivních triggerů jen v továrnách driverů; přesný klíč "foreign_keys" /
    #     "recursive_triggers" i v PragmyDb.kt (mapa očekávaných hodnot pro zpětné čtení)
    { id => 'Z9',  re => qr/\b(?:foreign_keys|recursive_triggers)(?:\s*[=(]|"\s*\+)|"(?:foreign_keys|recursive_triggers)"|\bsetForeignKeyConstraintsEnabled\b|\benforceForeignKeys\b|\bforeignKeyConstraints\s*=|\bSQLiteConfig\.Pragma\.FOREIGN_KEYS\b/i,
      povoleno => sub {
          my ($f, $m) = @_;
          zaklad($f) =~ /DriverFactory\.kt$/ || (zaklad($f) eq 'PragmyDb.kt' && $m =~ /^"(?:foreign_keys|recursive_triggers)"$/);
      } },
    { id => 'Z10', re => qr/\bTEMP(?:ORARY)?\s+TRIGGER\b/i, povoleno => sub { 0 } },
    # Z11: přestavba a mazání objektů schématu (S3, bezpecak S-1); ADD COLUMN povolený
    #      (shoda zahrnuje i název objektu – povolení po objektech, z11_povoleno)
    { id => 'Z11', re => qr/\bDROP\s+(?:TABLE|TRIGGER|INDEX)\b(?:\s+IF\s+EXISTS\b)?\s*[`"\[]?\w*|\bALTER\s+TABLE\b[^;]*?\b(?:RENAME|DROP)\b/i,
      povoleno => \&z11_povoleno },
    # Z12: mazání a přepis souborů (bz pož. 2, docs/22 kap. 6.2) jen v implementacích UpravySouboruDb
    #      (smaz, zápis příznaku); jen .kt (SQL DELETE v .sq řeší triggery). Výjimky: viz hlavička.
    #      PR 4b (docs/31 kap. 4.2): KeyStore.deleteEntry( (mazání klíče v AndroidKeyStore, ne souboru) jen
    #      v eet/…/crypto/AndroidKlice.kt
    { id => 'Z12', re => qr/\b\w+\s*\.\s*(?:delete\w*|renameTo)\s*\(\s*\w*\s*\)|\bdelete\w*\s*\(|\bREPLACE_EXISTING\b|\bATOMIC_MOVE\b|\bremoveItemAt(?:Path|URL)\b|\breplaceItemAt\w*|\brenameTo\s*\(|\brename\s*\(\s*tmp\s*,\s*soubor\s*\)|\b(?:rename|renameat|unlink|unlinkat|rmdir)\s*\(|\bplatform\.posix\.(?:rename\w*|unlink\w*|remove|rmdir|\*)|\bOs\.(?:remove|unlink|rename|rmdir)\b/,
      povoleno => sub {
          my ($f, $m) = @_;
          vyjimka_souboru($f)
              || (relativni($f) eq 'eet/src/androidMain/kotlin/cz/ok3nko/eet/crypto/AndroidKlice.kt' && $m =~ /^(?:\w+\s*\.\s*)?deleteEntry\s*\(/)
              # PR 7a (docs/32 kap. 3.3): trezor zařízení – jen přesné tvary volání: přejmenování souboru trezoru
              # (`tmp.renameTo(soubor)` při zápisu, `soubor.renameTo(cil)` při odložení vadného) a mazání starých
              # značek instalace v AndroidKeyStore (`ks.deleteEntry(a)`); nikdy mazání souboru
              || (relativni($f) eq "core/src/androidMain/$BALICEK/platform/SouborTrezoru.android.kt"
                  && $m =~ /^(?:tmp\s*\.\s*renameTo\s*\(\s*soubor\s*\)|soubor\s*\.\s*renameTo\s*\(\s*cil\s*\))$/)
              || (relativni($f) eq "core/src/androidMain/$BALICEK/platform/AndroidZarizeniTrezor.kt"
                  && $m =~ /^ks\s*\.\s*deleteEntry\s*\(\s*a\s*\)$/)
              # PT2a (docs/47 kap. 7.3): profil tiskárny – zápis .tmp → rename a „Zapomenout tiskárnu“
              || (relativni($f) eq $PROFIL_TISKARNY
                  && $m =~ /^(?:tmp\s*\.\s*renameTo\s*\(\s*soubor\s*\)|soubor\s*\.\s*delete\s*\(\s*\))$/)
              # B2 (docs/53 kap. 6.2): profil tiskárny na iPhonu
              || (relativni($f) eq $PROFIL_TISKARNY_IOS
                  && ($m =~ /^(?:removeItemAtPath|rename\s*\(\s*tmp\s*,\s*soubor\s*\))$/
                      || ($m eq 'platform.posix.rename' && substr($aktualni_text, 0, $aktualni_pozice) =~ /(?:\A|\n)import\s+\z/)));
      } },
    # Z12b: přepis obsahu, zkrácení, kopie a přesun souborů (bz 1); stejné výjimky jako Z12.
    #       appendText záměrně ne (koliduje s MiniXml / StringBuilder).
    { id => 'Z12b', re => qr/\bFileOutputStream\s*\(\s*\w+\s*\)|\b(?:writeBytes|writeText|appendBytes|FileOutputStream|FileWriter|RandomAccessFile|newOutputStream|newBufferedWriter|setLength|truncate\w*|TRUNCATE_EXISTING|O_TRUNC|ftruncate|writeToFile|writeToURL|createFileAtPath|atomicMove|copyTo|copyRecursively|copyItemAt\w*|moveItemAt\w*|trashItemAt\w*|openFileOutput|sqlite3_backup_\w+)\b|\.sink\s*\(|\bFiles\.(?:write\w*|copy|move)\s*\(|::(?:delete\w*|renameTo)\b|\b(?:creat|fopen)\s*\(|\b(?:restore\s+from|backup\s+to)\b/,
      povoleno => sub {
          my ($f, $m) = @_;
          # PR 7a: soubor trezoru zapisuje jen SouborTrezoru.android.kt a jen přes FileOutputStream (.tmp → rename)
          vyjimka_souboru($f)
              || (relativni($f) eq "core/src/androidMain/$BALICEK/platform/SouborTrezoru.android.kt" && $m =~ /^FileOutputStream\s*\(\s*tmp\s*\)$/)
              || (relativni($f) eq $PROFIL_TISKARNY && $m =~ /^FileOutputStream\s*\(\s*tmp\s*\)$/)
              || (relativni($f) eq $PROFIL_TISKARNY_IOS && $m eq 'writeToFile')
              # PT4: PrintDocumentAdapter.onWrite zapisuje do deskriptoru, který dal tiskový systém
              || (relativni($f) eq $SYSTEMOVY_TISK && $m =~ /^FileOutputStream\s*\(\s*fd\s*\)$/)
              # iOS-A (docs/52 kap. 3.4): založení sondy chráněných dat bez přepisu (NSDataWritingWithoutOverwriting)
              || (relativni($f) eq $SONDA_OCHRANY && $m eq 'writeToFile');
      } },
    # Z13: typované názvy souborů DB vznikají jen v SouborDb (bz 3, ověření oprav 2b); přesná cesta
    { id => 'Z13', re => qr/\bzeSouboruDb\s*\(|::\s*zeSouboruDb\b/,
      povoleno => sub { relativni($_[0]) =~ m{^core/src/commonMain/\Q$BALICEK\E/db/ParametryDb\.kt$} } },
    # Z14a (část): v CteniZarizeni.kt a CteniZdroje.kt žádná reference ::dotaz (obejití kontroly literálu níže)
    { id => 'Z14a', re => qr/::\s*dotaz\b/,
      povoleno => sub { relativni($_[0]) !~ m{^(?:$CTENI_ZARIZENI|$CTENI_ZDROJE)$} } },
    # Z14c (docs/25 kap. 2.6): stav řady a čas FS v trezoru zapisuje jen obal trezoru a rada/StavRadyTrezor.kt,
    #       nikdy detekce (krok 7, zarizeni/); všechny produkční .kt, deklarace (fun …) kdekoli (implementace PR 7)
    { id => 'Z14c', jen_kt => 1, re => qr/(?<!fun )\b(?:ulozStavRady|ulozCasFs)\b/,
      povoleno => sub { relativni($_[0]) =~ m{^$CORE/(?:platform/BezpecnyTrezor|rada/StavRadyTrezor)\.kt$} } },
    #       typ StavRadyTrezor: jen rada/ (StavRadyTrezor, PrideleniCisla) a jeho vznik v PokladnaCore.kt
    { id => 'Z14c', jen_kt => 1, re => qr/\bStavRadyTrezor\b/,
      povoleno => sub { relativni($_[0]) =~ m{^$CORE/(?:rada/(?:StavRadyTrezor|PrideleniCisla)|PokladnaCore)\.kt$} } },
    #       stavRady.poCommitu (zápis stavu řady po commitu) jen v prodej/; obecný identifikátor poCommitu volný
    #       (oponent N6)
    { id => 'Z14c', jen_kt => 1, re => qr/\bstavRady\s*\.\s*poCommitu\b|::\s*poCommitu\b/,
      povoleno => sub { relativni($_[0]) =~ m{^$CORE/prodej/[^/]+\.kt$} } },
    # Z15 [MERGE] (docs/25 kap. 2.6, docs/24 kap. 14): jediné místo přidělení čísla rada/PrideleniCisla.kt;
    #      predProdejem( a overRezervaciProtiTrezoru( i v prodej/ProdejServiceImpl.kt; deklarace
    #      overZarizeniProProdej v PokladnaCore.kt (fun …). I reference ::…
    { id => 'Z15', jen_kt => 1, re => qr/\b(?:zalozitRadu|zvysitRadu|vlozitCislo)\b|(?<!fun )\boverZarizeniProProdej\s*\(|::\s*overZarizeniProProdej\b/,
      povoleno => sub { relativni($_[0]) =~ m{^$CORE/rada/PrideleniCisla\.kt$} } },
    { id => 'Z15', jen_kt => 1, re => qr/\b(?:predProdejem|overRezervaciProtiTrezoru)\s*\(|::\s*(?:predProdejem|overRezervaciProtiTrezoru)\b/,
      povoleno => sub { relativni($_[0]) =~ m{^$CORE/(?:rada/PrideleniCisla|prodej/ProdejServiceImpl)\.kt$} } },
    # Z15b: zápisy evidence a konfigurace jen na určených místech; upsert pokladny jen v testech
    { id => 'Z15b', jen_kt => 1, re => qr/\bulozitPokladnu\b/, povoleno => sub { 0 } },
    { id => 'Z15b', jen_kt => 1, re => qr/\btrzbaQueries\s*\.\s*vlozit\b|\bpouzitRezervaci\b/,
      povoleno => sub { relativni($_[0]) =~ m{^$CORE/prodej/[^/]+\.kt$} } },
    { id => 'Z15b', jen_kt => 1, re => qr/\bpropadnout\b/,
      povoleno => sub { relativni($_[0]) =~ m{^$CORE/(?:prodej/[^/]+|rada/VolbaZ)\.kt$} } },
    { id => 'Z15b', jen_kt => 1, re => qr/\b(?:zmenitZarizeni|novaInstalace)\b/,
      povoleno => sub { relativni($_[0]) =~ m{^$CORE/rada/VolbaZ\.kt$} } },
    #       review 5b (bezpecak 4): první nastavení a úprava pokladny jen ve volbě Z / konfiguraci
    { id => 'Z15b', jen_kt => 1, re => qr/\b(?:zalozitPokladnu|upravitPokladnu)\b/,
      povoleno => sub { relativni($_[0]) =~ m{^$CORE/rada/VolbaZ\.kt$} } },
    #       přímý přístup k DB (PokladnaDb, Schema, *Queries) mimo core/src nikde
    { id => 'Z15b', jen_kt => 1, re => qr/\bPokladnaDb\s*\(|\bPokladnaDb\s*\.\s*Schema\b|\b\w+Queries\b/,
      povoleno => sub { relativni($_[0]) =~ m{^core/src/} } },
    # Z15d: surové SQL (driver.execute/executeQuery) jen v db/; výjimka zarizeni/CteniZarizeni.kt (hlídá Z14a)
    #       (bezpecak 1) i reference ::execute, volání bez tečky (with(d) { execute(null, …) })
    { id => 'Z15d', jen_kt => 1, re => qr/\bdriver\s*\.\s*execute\s*\(|\bexecuteQuery\s*\(|\.\s*execute\s*\(\s*(?:null|-?\d+)\s*,|\bexecute\s*\(\s*null\s*,|::\s*execute(?:Query)?\b/,
      povoleno => sub { relativni($_[0]) =~ m{^(?:$DB_KT|$CTENI_ZARIZENI)$} } },
    #       driver (SqlDriver) mimo db/ jen PokladnaCore.kt (drží ho), CteniZarizeni.kt a PrideleniCisla.kt
    #       (currentTransaction()) – jinak with(driver) { … } obejde vzory výše (bezpecak 1)
    { id => 'Z15d', jen_kt => 1, re => qr/\bdriver\b|\bSqlDriver\b/,
      povoleno => sub { relativni($_[0]) =~ m{^(?:$DB_KT|$CORE/(?:PokladnaCore|rada/PrideleniCisla)\.kt|$CTENI_ZARIZENI)$} } },
    # Z16: transakce jen v db/BranaDb.kt (ZapisDb) a db/SpravaSchematu.kt (migrace, oponent 12); i s typovým
    #      argumentem, newTransaction() a reference ::transaction (bezpecak 1)
    #      Dočasně (autor 22. 12. 2026) v androidMain db/AndroidDriverFactory.kt jen deklarace „override fun
    #      newTransaction“ (vlastní správa transakce ovladače); volání tam zůstává zakázané. Odstranit spolu
    #      s vlastním řešením po vydání SQLDelight s #6387 a #6406 (docs/12)
    #      Stejně dočasně (autor 24. 12. 2026, docs/53 kap. 4.2) v iosMain db/IosDriverFactory.kt jen deklarace
    #      „override fun newTransaction“ driveru kopie obnovy (DriverObnovyIos, jediné spojení); odstranit
    #      spolu s výjimkou pro Android
    { id => 'Z16', jen_kt => 1, re => qr/\btransaction(?:WithResult)?\s*(?:<[^>{}]*>\s*)?[({]|\bnewTransaction\b|::\s*transaction(?:WithResult)?\b/,
      povoleno => sub {
          my ($f, $m) = @_; my $r = relativni($f);
          $r =~ m{^$CORE/db/(?:BranaDb|SpravaSchematu)\.kt$}
              || ($r =~ m{^core/src/(?:androidMain/\Q$BALICEK\E/db/AndroidDriverFactory|iosMain/\Q$BALICEK\E/db/IosDriverFactory)\.kt$} && $m eq 'newTransaction'
                  && substr($aktualni_text, 0, $aktualni_pozice) =~ /\boverride\s+fun\s+\z/);
      } },
    # Z17 (bezpecak 2): audit funguje jako oprávnění (potvrzení času, audit změny Z) → zápis udalost jen
    #      na určených místech; prefix „potvrzeno;“ jen v AuditProdeje.kt
    { id => 'Z17', jen_kt => 1, re => qr/\budalostQueries\s*\.\s*zapsat\b|::\s*zapsat\b/,
      povoleno => sub { relativni($_[0]) =~ m{^(?:$DB_KT|$CORE/(?:prodej/AuditProdeje|rada/StavRadyTrezor|rada/VolbaZ|zarizeni/KrokZarizeni|fronta/AuditFronty|PokladnaCore)\.kt)$} } },
    #      docs/28 kap. 14.3: značka potvrzení času z FS jen hlídání času (core.cas)
    { id => 'Z17', jen_kt => 1, re => qr/zdroj=POTVRZENI/,
      povoleno => sub { relativni($_[0]) =~ m{^$CORE/cas/HlidaniCasuZaklad\.kt$} } },
    { id => 'Z17', jen_kt => 1, re => qr/"potvrzeno;/,
      povoleno => sub { relativni($_[0]) =~ m{^$CORE/prodej/AuditProdeje\.kt$} } },
    #      review 5b (bezpecak 1): propadnutí po restartu řady (oprávnění k zaevidování zaplacené QR) zapisuje jen
    #      volba Z; literál „;restart=1“ jen AuditProdeje.kt; deklarace (fun …) v AuditProdeje.kt
    { id => 'Z17', jen_kt => 1, re => qr/(?<!fun )\bcisloPropadloPoRestartu\b/,
      povoleno => sub { relativni($_[0]) =~ m{^$CORE/rada/VolbaZ\.kt$} } },
    { id => 'Z17', jen_kt => 1, re => qr/;restart=1/,
      povoleno => sub { relativni($_[0]) =~ m{^$CORE/prodej/AuditProdeje\.kt$} } },
    #      PR 7a, Q6 A (docs/32 kap. 3.10): značka neúplné kontroly hodin „hodiny=NEUPLNE“ jen AuditProdeje.kt
    { id => 'Z17', jen_kt => 1, re => qr/hodiny=NEUPLNE/,
      povoleno => sub { relativni($_[0]) =~ m{^$CORE/prodej/AuditProdeje\.kt$} } },
    #      Q5 A: audit QR po restartu řady (stisk, vazba, odmítnutí) jen AuditProdeje.kt; výčet v model/Vycty.kt
    { id => 'Z17', jen_kt => 1, re => qr/\bQR_PO_RESTARTU\b/,
      povoleno => sub { relativni($_[0]) =~ m{^$CORE/(?:prodej/AuditProdeje|model/Vycty)\.kt$} } },
    #      review 5b (bezpecak D3): zápis auditu QR po restartu (stisk, vazba, odmítnutí) volá jen prodej;
    #      label ciselnaRadaQueries.zaplacenoPredRestartem (čtení) je volný
    { id => 'Z17', jen_kt => 1, re => qr/\bAuditProdeje\s*\.\s*(?:zaplacenoPredRestartem|qrPoRestartu\w+)\b|::\s*(?:zaplacenoPredRestartem|qrPoRestartu\w+)\b/,
      povoleno => sub { relativni($_[0]) =~ m{^$CORE/prodej/ProdejServiceImpl\.kt$} } },
    #      docs/31 kap. 5.5 (PR 4b): audit importu a aktivace certifikátu (oprávnění pro certifikat_aktivace_audit)
    #      jen import certifikátu; vlastní labely s typem pevně v SQL, i reference ::…
    { id => 'Z17', jen_kt => 1, re => qr/\b(?:zapsatImportCertifikatu|zapsatAktivaciCertifikatu)\b/,
      povoleno => sub { relativni($_[0]) =~ m{^$CORE/konfigurace/SpravaCertifikatuImpl\.kt$} } },
    #      review 4b (op 2): typ auditu certifikátu (obejití labelů přes obecné zapsat) jen v importu, ve výčtu
    #      (model/Vycty.kt; definice „CERTIFIKAT_…(“ vzor nechytá); i import člena výčtu. Fronta čte řez
    #      certifikátu jen labely s typem v SQL (posledniAktivaceCertifikatu, posledniOpakovanyImport; docs/31 O-46,
    #      review po merge PR 6) – výjimka pro fronta/RepozitarFronty.kt zrušena
    { id => 'Z17', jen_kt => 1, re => qr/\bTypUdalosti\s*\.\s*CERTIFIKAT_(?:IMPORT|AKTIVACE)\b/,
      povoleno => sub { relativni($_[0]) =~ m{^$CORE/(?:konfigurace/SpravaCertifikatuImpl|model/Vycty)\.kt$} } },
    #      a zápis certifikátu (vložení, aktivace, deaktivace) taky jen tam
    { id => 'Z17', jen_kt => 1, re => qr/\bcertifikatQueries\s*\.\s*(?:vlozit|aktivovat|deaktivovat)\b|::\s*(?:aktivovat|deaktivovat)\b/,
      povoleno => sub { relativni($_[0]) =~ m{^$CORE/konfigurace/SpravaCertifikatuImpl\.kt$} } },
    # Z14c (docs/28 kap. 14.3): zápis času FS po přijetí jen přes ZapisCasuFs – deklarace a použití v cas/,
    #       implementace rada/StavRadyTrezor.kt, předání v PokladnaCore.kt
    { id => 'Z14c', jen_kt => 1, re => qr/\b(?:ZapisCasuFs|poPrijeti)\b/,
      povoleno => sub { relativni($_[0]) =~ m{^$CORE/(?:cas/[^/]+|rada/StavRadyTrezor|PokladnaCore)\.kt$} } },
    # Z17 (docs/29 kap. 5.1, 12; PR 8): detail ODCHYLKA_CASU z hlídání času tvoří jen cas/AuditCasu.kt;
    #      „zdroj=FS“ (i v potvrzeno;…;zdroj=FS) smí být i v AuditProdeje.kt (potvrzeniKotvou), „zdroj=TRZBA“ jen AuditCasu.kt,
    #      „zdroj=TREZOR|ZAPLACENO“ jen AuditProdeje.kt; potvrzeniKotvou volá jen rada/PrideleniCisla.kt
    { id => 'Z17', jen_kt => 1, re => qr/zdroj=FS\b/,
      povoleno => sub { relativni($_[0]) =~ m{^$CORE/(?:cas/AuditCasu|prodej/AuditProdeje)\.kt$} } },
    { id => 'Z17', jen_kt => 1, re => qr/zdroj=TRZBA\b/,
      povoleno => sub { relativni($_[0]) =~ m{^$CORE/cas/AuditCasu\.kt$} } },
    { id => 'Z17', jen_kt => 1, re => qr/zdroj=(?:TREZOR|ZAPLACENO)\b/,
      povoleno => sub { relativni($_[0]) =~ m{^$CORE/prodej/AuditProdeje\.kt$} } },
    { id => 'Z17', jen_kt => 1, re => qr/(?<!fun )\bpotvrzeniKotvou\b/,
      povoleno => sub { relativni($_[0]) =~ m{^$CORE/rada/PrideleniCisla\.kt$} } },
    #      review PR 8 (bz 2, op 4): konstanta PREFIX_POTVRZENO (oprávnění „potvrzeno;“) jen AuditProdeje, PrideleniCisla
    #      a HlidaniCasuZaklad (tam jen čtení); AuditProdeje.pasmoFs volá jen rada/PrideleniCisla.kt
    { id => 'Z17', jen_kt => 1, re => qr/\bPREFIX_POTVRZENO\b/,
      povoleno => sub { relativni($_[0]) =~ m{^$CORE/(?:prodej/AuditProdeje|rada/PrideleniCisla|cas/HlidaniCasuZaklad)\.kt$} } },
    { id => 'Z17', jen_kt => 1, re => qr/(?<!fun )\bpasmoFs\b/,
      povoleno => sub { relativni($_[0]) =~ m{^$CORE/rada/PrideleniCisla\.kt$} } },
    # Z19 (docs/29 kap. 12): balíček core.cas nezná frontu, transport, trezor řady ani zápis stavu řady po commitu
    #      (zápis událostí z cas/ hlídá Z17, ulozCasFs/ulozStavRady Z14c)
    { id => 'Z19', jen_kt => 1, re => qr/\bcore\s*\.\s*fronta\b|\bEetOdesilac\b|\bStavRadyTrezor\b|\bpoCommitu\b|\bio\s*\.\s*ktor\b/,
      povoleno => sub { relativni($_[0]) !~ m{^$CORE/cas/[^/]+\.kt$} } },
    # Z21 (docs/35 kap. 3.8, bz): VACUUM bez INTO nikde (.kt, .sq, .sqm) – SQLite připouští, že změní rowid tabulek
    #      bez INTEGER PRIMARY KEY (cislo_dokladu, snímek idC docs/25 kap. 4.5); i „VACUUM main“ a spojení „VACUUM " +“.
    #      VACUUM INTO jen db/Snimkovac.kt (přesná cesta; záloha fáze 4 se přidá svou cestou).
    { id => 'Z21', re => qr/\bVACUUM\b(?!\s+INTO\b)/i, povoleno => sub { 0 } },
    { id => 'Z21', re => qr/\bVACUUM\s+INTO\b/i,
      povoleno => sub { relativni($_[0]) =~ m{^$CORE/db/Snimkovac\.kt$} } },
    # Z20 (docs/35 kap. 3.8, PR B; uzaverka/export přibudou s PR C a D): obrácené pravidlo (review PR B: with(…) {},
    #      run/let/apply, proměnná s *Queries by pravidlo nad zápisovými labely obešly). Mimo povolené soubory je
    #      zakázaný každý výskyt predvolbaQueries / PredvolbaQueries (resp. vydanaUctenkaQueries / VydanaUctenkaQueries),
    #      pokud za ním přímo nenásleduje „.“ a čtecí label. Předvolby: jen predvolby/; vydání: jen
    #      vydani/EvidenceUctenekDb.kt.
    { id => 'Z20', jen_kt => 1,
      re => qr/\b[pP]redvolbaQueries\b(?!\s*\.\s*(?:aktivni|vsechny|podleId|pocetAktivnich|maxPoradi|vlozenoId)\b)/,
      povoleno => sub { relativni($_[0]) =~ m{^$CORE/predvolby/[^/]+\.kt$} } },
    { id => 'Z20', jen_kt => 1,
      re => qr/\b[vV]ydanaUctenkaQueries\b(?!\s*\.\s*(?:podleTrzby|dalsiPoradi|existujeVydaniKopie|popisPrvniho)\b)/,
      povoleno => sub { relativni($_[0]) =~ m{^$CORE/vydani/EvidenceUctenekDb\.kt$} } },
    #      DML nad tabulkami v .sq: predvolba jen v Predvolba.sq, vydana_uctenka jen ve VydanaUctenka.sq
    #      (těla triggerů jsou výjimka); .kt hlídá Z15c
    { id => 'Z20', re => qr/\b(?:INSERT\s+(?:OR\s+\w+\s+)?INTO|REPLACE\s+INTO|UPDATE(?:\s+OR\s+\w+)?|DELETE\s+FROM)\s+[`"\[]?predvolba\b/i,
      povoleno => sub { $_[0] !~ /\.sqm?$/ || $_[0] =~ m{(?:^|/)Predvolba\.sq$} || v_tele_triggeru($aktualni_text, $aktualni_pozice) } },
    { id => 'Z20', re => qr/\b(?:INSERT\s+(?:OR\s+\w+\s+)?INTO|REPLACE\s+INTO|UPDATE(?:\s+OR\s+\w+)?|DELETE\s+FROM)\s+[`"\[]?vydana_uctenka\b/i,
      povoleno => sub { $_[0] !~ /\.sqm?$/ || $_[0] =~ m{(?:^|/)VydanaUctenka\.sq$} || v_tele_triggeru($aktualni_text, $aktualni_pozice) } },
    # Z18 (docs/28 kap. 14.3): fronta EET
    #      zápisové labely fronty jen fronta/RepozitarFronty.kt (i reference ::)
    { id => 'Z18', jen_kt => 1, re => qr/\bpokusQueries\s*(?:\.|::)\s*(?:zahajit|ukoncit|naLokalniChybu|prerusit)\b|\btrzbaQueries\s*(?:\.|::)\s*(?:potvrdit|odmitnout|neuspech|znovuZaradit|zrusitBackoffKodu8)\b/,
      povoleno => sub { relativni($_[0]) =~ m{^$CORE/fronta/RepozitarFronty\.kt$} } },
    #      konstanty brány B-2 a zákazu QR v core jen fronta/PolitikaProstredi.kt; *Pro (výslovné hodnoty) jen tamtéž
    #      a testy
    { id => 'Z18', jen_kt => 1, re => qr/\b(?:OVERENI_PODPISU_ODPOVEDI|OSTRY_PROVOZ_CORE|QR_V_PRODUKCI|vyhodnotPro|overeniPovolenoPro|qrZakazanoPro)\b/,
      povoleno => sub { my $r = relativni($_[0]); $r !~ m{^core/src/} || $r =~ m{^$CORE/fronta/PolitikaProstredi\.kt$} } },
    #      fáze 5 (docs/37 kap. 13): každá konstanta brány B-2 jediná a `const val` (vlastnost s getterem, `var`
    #      nebo druhá deklarace = obejití) – OVERENI_PODPISU_ODPOVEDI jen eet transport/EetTransport.kt,
    #      OSTRY_PROVOZ_CORE jen fronta/PolitikaProstredi.kt
    { id => 'Z18', jen_kt => 1, re => qr/(?:\bconst\s+)?\b(?:va[lr]|fun)\s+(?:OVERENI_PODPISU_ODPOVEDI|OSTRY_PROVOZ_CORE)\b/,
      povoleno => sub {
          my ($f, $m) = @_; my $r = relativni($f);
          ($r eq 'eet/src/commonMain/kotlin/cz/ok3nko/eet/transport/EetTransport.kt' && $m =~ /^const\s+val\s+OVERENI_PODPISU_ODPOVEDI$/)
              || ($r =~ m{^$CORE/fronta/PolitikaProstredi\.kt$} && $m =~ /^const\s+val\s+OSTRY_PROVOZ_CORE$/);
      } },
    #      predikát brány B-2 s výslovnou hodnotou v eet jen transport/EetTransport.kt (a testy)
    { id => 'Z18', jen_kt => 1, re => qr/\bbranaB2OtevrenaPro\b/,
      povoleno => sub { relativni($_[0]) eq 'eet/src/commonMain/kotlin/cz/ok3nko/eet/transport/EetTransport.kt' } },
    #      továrna odesílačů jen fronta/FrontaEet.kt
    { id => 'Z18', jen_kt => 1, re => qr/\bodesilace\s*(?:\.|::)\s*vytvor\b/,
      povoleno => sub { relativni($_[0]) =~ m{^$CORE/fronta/FrontaEet\.kt$} } },
    #      podpisOveren (bz 1): klasifikace jen ve FrontaEet.kt s posledním argumentem proměnnou podpisOveren
    { id => 'Z18', jen_kt => 1, re => qr/\bKlasifikace\s*(?:\.\s*vyhodnot\s*\((?:[^()]|\([^()]*\))*\)|::\s*vyhodnot\b)/,
      povoleno => sub { my ($f, $m) = @_; relativni($f) =~ m{^$CORE/fronta/FrontaEet\.kt$} && $m =~ /,\s*podpisOveren\s*,?\s*\)\z/ } },
    #      … proměnná podpisOveren vzniká jen ze zdroje; pojmenovaný argument jen z ní (FrontaEet) nebo do sloupce
    #      pokusu z parametru (RepozitarFronty)
    { id => 'Z18', jen_kt => 1, re => qr/\bva[lr]\s+podpisOveren\b[^=\n]*=(?!=)[^\n]*/,
      povoleno => sub { my ($f, $m) = @_; relativni($f) =~ m{^$CORE/fronta/FrontaEet\.kt$} && $m =~ /=\s*zdrojOvereni\s*\.\s*overeno\s*\(\s*\w+\s*\)\s*$/ } },
    { id => 'Z18', jen_kt => 1, re => qr/(?<![\w.])podpisOveren\s*=(?!=)\s*[^,)\n]*/,
      povoleno => sub {
          my ($f, $m) = @_; my $r = relativni($f);
          ($r =~ m{^$CORE/fronta/FrontaEet\.kt$} && $m =~ /=\s*podpisOveren\s*$/)
              || ($r =~ m{^$CORE/fronta/RepozitarFronty\.kt$} && $m =~ /=\s*overeno\s*\?\.\s*cislo\(\)?\s*$/);
      } },
    #      nová implementace zdroje (lambda, object :, třída, konstruktor fun interface) jen fronta/ZdrojOvereniPodpisu.kt
    { id => 'Z18', jen_kt => 1, re => qr/\bZdrojOvereniPodpisu\s*[{(]|\b(?:object|class\s+\w+(?:\s*\([^()]*\))?)\s*:\s*ZdrojOvereniPodpisu\b|,\s*ZdrojOvereniPodpisu\s*(?:[{,]|$)/m,
      povoleno => sub { relativni($_[0]) =~ m{^$CORE/fronta/ZdrojOvereniPodpisu\.kt$} } },
    #      review PR 6 (bz 1): zdroj ověření podpisu se frontě předává jen na jediném místě – PokladnaCore.kt
    #      se zdrojOvereniPro(prostredi); NastaveniFronty s argumenty, pasivni a testovací háčky jen v testech
    { id => 'Z18', jen_kt => 1, re => qr/\bzdrojOvereni\s*=(?!=)[^\n]*/,
      povoleno => sub { my ($f, $m) = @_; relativni($f) =~ m{^$CORE/PokladnaCore\.kt$} && $m =~ /\bZdrojOvereniPodpisu\s*\.\s*zdrojOvereniPro\s*\(\s*prostredi\s*\)/ } },
    { id => 'Z18', jen_kt => 1, re => qr/(?<!class )\bNastaveniFronty\s*\((?!\s*\))|(?<![\w.])pasivni\s*=(?!=)|\bhakPoZabrani\s*=(?!=)|\.\s*hak\s*=(?!=)/,
      povoleno => sub { 0 } },
    #      cílené ověření bz 1: frontu (a tím zdroj ověření) sestavuje jen PokladnaCore.kt – volání FrontaEet( tam musí
    #      předat zdroj pojmenovaným argumentem ze zdrojOvereniPro (poziční lambda ani reference neprojde);
    #      ::FrontaEet nikde; deklarace jen FrontaEet.kt
    { id => 'Z18', jen_kt => 1, re => qr/(?<!class )\bFrontaEet\s*\((?:[^()]|\((?:[^()]|\([^()]*\))*\))*\)|::\s*FrontaEet\b/,
      povoleno => sub {
          my ($f, $m) = @_;
          relativni($f) =~ m{^$CORE/PokladnaCore\.kt$} && $m =~ /^FrontaEet\s*\(/
              && $m =~ /\bzdrojOvereni\s*=\s*nastaveniFronty\s*\.\s*zdrojOvereni\s*\?:\s*ZdrojOvereniPodpisu\s*\.\s*zdrojOvereniPro\s*\(\s*prostredi\s*\)/;
      } },
    #      alias importu by obešel vzory podle jména
    { id => 'Z18', jen_kt => 1, re => qr/\bimport\s+[\w.]*\b(?:FrontaEet|NastaveniFronty|ZdrojOvereniPodpisu|PodpisProcesu|PolitikaProstredi|Klasifikace)\s+as\b/,
      povoleno => sub { 0 } },
    #      procesní podpis: vlastní instance jen fronta/PodpisProcesu.kt (VYCHOZI) a testy
    { id => 'Z18', jen_kt => 1, re => qr/\bPodpisProcesu\s*\(|::\s*PodpisProcesu\b/,
      povoleno => sub { relativni($_[0]) =~ m{^$CORE/fronta/PodpisProcesu\.kt$} } },
    #      bz 11: ve fronta/ a cas/ žádné zprávy výjimek ani throwable do logu
    { id => 'Z18', jen_kt => 1, re => qr/\.\s*message\b|\bthrowable\s*=/,
      povoleno => sub { relativni($_[0]) !~ m{^$CORE/(?:fronta|cas)/} } },
    # Z14d: zpevněné spojení otevírá jen CteniZarizeni a CteniZdroje (deklarace a implementace v UlozisteDb.kt)
    { id => 'Z14d', re => qr/\botevriNeduveryhodnou(?:Zapis)?\b/,
      povoleno => sub { relativni($_[0]) =~ m{^(?:$CTENI_ZARIZENI|$CTENI_ZDROJE|core/src/commonMain/\Q$BALICEK\E/UlozisteDb\.kt)$} } },
    # Z14d: platformní zpevněné spojení vzniká jen v továrnách úložiště (Uloziste*.kt); deklarace třídy povolena
    { id => 'Z14d', re => qr/(?<!class )\bCteciSpojeni\w*Neduveryhodne\b/,
      povoleno => sub { relativni($_[0]) =~ m{^core/src/\w+/\Q$BALICEK\E/db/Uloziste\w*\.kt$} } },
);

# Z14a: v CteniZarizeni.kt jen dotaz("literál") – celý literál bez šablony ($), případně spojení literálů „+“,
# hned za ním „,“ nebo „)“ (bz 1, op 6)
my $Z14A_LITERAL = qr/"(?:[^"\\\$\n]|\\.)*"/;
my $Z14A_OK = qr/\G\s*$Z14A_LITERAL(?:\s*\+\s*$Z14A_LITERAL)*\s*,?\s*\)/;
# CteniZdroje.kt (docs/43 kap. 5): navíc dotaz("literál", od, do) – právě dva parametry jako jednoduché identifikátory
# (rozsah id nebo mez času), nikdy výraz ani skládání SQL
my $Z14A_OK_ZDROJ = qr/\G\s*$Z14A_LITERAL(?:\s*\+\s*$Z14A_LITERAL)*\s*(?:,\s*[A-Za-z_]\w*\s*,\s*[A-Za-z_]\w*)?\s*,?\s*\)/;

# Z14b: v řetězcových literálech souborů čtení nedůvěryhodné DB žádný zápis ani nepovolené PRAGMA
# (allowlist: user_version, integrity_check, trusted_schema=OFF, cell_size_check=ON, mmap_size=0 a jejich čtení)
# ani funkce čtení/zápisu souborů a rozšíření (bz 1)
my $Z14B_ZAPIS = qr/\b(?:VACUUM|ATTACH|INSERT|UPDATE|DELETE|REPLACE|CREATE|DROP|ALTER|load_extension|sqlite_dbpage|fts3_tokenizer|readfile|writefile)\b/i;
my $Z14B_PRAGMA = qr/\bPRAGMA\s+(?!(?:user_version|integrity_check(?:\(\d+\))?|trusted_schema(?:=OFF)?|cell_size_check(?:=ON)?|mmap_size(?:=0)?)"*\z)/i;
sub z14b_soubor {
    my $r = relativni($_[0]);
    return $r =~ m{^(?:$CTENI_ZARIZENI|$CTENI_ZDROJE|core/src/commonMain/\Q$BALICEK\E/db/UpravySouboruDb\.kt|core/src/iosMain/\Q$BALICEK\E/db/CteciSpojeniIos\w*\.kt|core/src/jvmMain/\Q$BALICEK\E/db/CteciSpojeniJdbc\.kt|core/src/androidMain/\Q$BALICEK\E/db/CteciSpojeniAndroid\.kt)$};
}

# Z15c: zápis do tabulek evidence a konfigurace (docs/35 kap. 3.8: i predvolba, vydana_uctenka, uzaverka, export_dat);
# řízení transakce (literál začíná klíčovým slovem a je to SQL – „release“ jako typ buildu ne, „RELEASE sp“ ano)
my $Z15C_DML = qr/\b(?:INSERT|UPDATE|DELETE|REPLACE)\b.*?\b(?:ciselna_rada|cislo_dokladu|rezervace_\w+|trzba|polozka|pokladna|db_info|udalost|predvolba|vydana_uctenka|uzaverka|export_dat)\b/is;
my $Z15C_TX = qr/^\s*(?:(?:BEGIN|COMMIT|END|ROLLBACK)(?:\s+(?:DEFERRED|IMMEDIATE|EXCLUSIVE|TRANSACTION|WORK))*\s*(?:;|$)|(?:SAVEPOINT|RELEASE)\s+\w|ROLLBACK\s+TO\b)/i;

# Komentáře v .kt pryč (nahradit mezerou, konce řádků zachovat kvůli číslům řádků), řetězce zachovat.
sub mezery { my ($x) = @_; $x =~ s/[^\n]/ /g; return $x }

sub retezec_kt {
    my ($x, $raw) = @_;
    $x =~ s{/\*.*?\*/}{mezery($&)}gse;                  # SQL komentář uvnitř řetězce
    $x =~ s{\\(?:[ntrb]|u00(?:09|0[aAdD]|20))}{ }g unless $raw;   # escape bílých znaků ("OR\nREPLACE")
    $x =~ s{(^|\n)([ \t]*)\|}{$1$2 }g if $raw;          # okraj trimMargin
    return $x;
}

sub kt_bez_komentaru {
    my ($t) = @_;
    my ($o, $i, $n) = ('', 0, length $t);
    while ($i < $n) {
        my $c = substr($t, $i, 1);
        my $c2 = substr($t, $i, 2);
        if (substr($t, $i, 3) eq '"""') {
            my $j = index($t, '"""', $i + 3);
            $j = $j < 0 ? $n : $j + 3;
            $j++ while $j < $n && substr($t, $j, 1) eq '"';    # """…"""" – uvozovky navíc patří do řetězce
            $o .= retezec_kt(substr($t, $i, $j - $i), 1);
            $i = $j;
        } elsif ($c eq '"' || $c eq "'") {
            my $j = $i + 1;
            while ($j < $n) {
                my $d = substr($t, $j, 1);
                if ($d eq '\\') { $j += 2; next }
                last if $d eq $c || $d eq "\n";
                $j++;
            }
            $j++ if $j < $n && substr($t, $j, 1) eq $c;
            $o .= retezec_kt(substr($t, $i, $j - $i), 0);
            $i = $j;
        } elsif ($c2 eq '//') {
            my $j = index($t, "\n", $i);
            $j = $n if $j < 0;
            $o .= mezery(substr($t, $i, $j - $i));
            $i = $j;
        } elsif ($c2 eq '/*') {
            my ($j, $hloubka) = ($i + 2, 1);
            while ($j < $n && $hloubka > 0) {
                if (substr($t, $j, 2) eq '/*') { $hloubka++; $j += 2 }
                elsif (substr($t, $j, 2) eq '*/') { $hloubka--; $j += 2 }
                else { $j++ }
            }
            $o .= mezery(substr($t, $i, $j - $i));
            $i = $j;
        } else {
            $o .= $c;
            $i++;
        }
    }
    return $o;
}

my @soubory = @ARGV;
if (@soubory && $soubory[0] eq '--stdin0') {
    local $/ = "\0";
    binmode STDIN, ':raw';
    @soubory = grep { length } map { chomp; $_ } <STDIN>;
    unless (@soubory) { print STDERR "kontrola-sql: prázdný seznam souborů\n"; exit 2 }
}

my $chyb = 0;
for my $f (@soubory) {
    # běžný soubor (ne adresář ani gitlink pojmenovaný *.kt); prázdný soubor vrací '' (definované)
    -f $f or do { print STDERR "kontrola-sql: není běžný soubor: $f\n"; exit 2 };
    open(my $fh, '<:raw', $f) or do { print STDERR "kontrola-sql: nelze číst $f: $!\n"; exit 2 };
    my $t = do { local $/; <$fh> };
    defined $t or do { print STDERR "kontrola-sql: nelze přečíst obsah $f: $!\n"; exit 2 };
    close($fh) or do { print STDERR "kontrola-sql: chyba čtení $f: $!\n"; exit 2 };
    if ($f =~ /\.sqm?$/) {
        # chráněné: řetězce '…' a identifikátory "…", `…`, […]
        $t =~ s{('(?:[^']|'')*'|"(?:[^"]|"")*"|`(?:[^`]|``)*`|\[[^\]]*\])|--[^\n]*|/\*.*?\*/}{defined $1 ? $1 : mezery($&)}gse;
    } else {
        $t = kt_bez_komentaru($t);
    }
    $aktualni_text = $t;
    my $z21_nalezeno = 0;
    for my $z (@ZAKAZY) {
        next if $z->{jen_kt} && $f !~ /\.kt$/;
        while ($t =~ /$z->{re}/g) {
            my $m = $&;
            $aktualni_pozice = $-[0];
            next if $z->{povoleno}->($f, $m);
            $z21_nalezeno = 1 if $z->{id} eq 'Z21';
            my $radek = 1 + (() = substr($t, 0, $-[0]) =~ /\n/g);
            (my $ukazka = $m) =~ s/\s+/ /g;
            print "kontrola-sql: $z->{id} $f:$radek: $ukazka\n";
            $chyb++;
        }
    }
    if ($f =~ /\.kt$/ && relativni($f) =~ m{^(?:$CTENI_ZARIZENI|$CTENI_ZDROJE)$}) {
        my $ok_re = relativni($f) =~ m{^$CTENI_ZDROJE$} ? $Z14A_OK_ZDROJ : $Z14A_OK;
        while ($t =~ /\bdotaz\s*\(/g) {
            my $konec = pos($t);
            my $ok = $t =~ /$ok_re/gc;
            pos($t) = $konec;
            next if $ok;
            my $radek = 1 + (() = substr($t, 0, $konec) =~ /\n/g);
            (my $ukazka = substr($t, $konec - 6, 60)) =~ s/\s+/ /g;
            print "kontrola-sql: Z14a $f:$radek: $ukazka\n";
            $chyb++;
        }
    }
    if ($f =~ /\.kt$/ && z14b_soubor($f)) {
        # literály spojené „+“ nejdřív slít ("ATT" + "ACH …" = "ATTACH …", bz); řádky se pak mohou posunout
        my $s = $t;
        1 while $s =~ s/("(?:[^"\\\n]|\\.)*)"\s*\+\s*"/$1/;
        # literály po sobě (""" … """ i "…"), komentáře už jsou pryč
        while ($s =~ /("""(?s:.*?)"""|"(?:[^"\\\n]|\\.)*")/g) {
            my ($lit, $zac) = ($1, $-[0]);
            next unless $lit =~ $Z14B_ZAPIS || $lit =~ $Z14B_PRAGMA;
            my $radek = 1 + (() = substr($s, 0, $zac) =~ /\n/g);
            (my $ukazka = $lit) =~ s/\s+/ /g;
            print "kontrola-sql: Z14b $f:$radek: $ukazka\n";
            $chyb++;
        }
    }
    # Z21 i nad slitými literály .kt (bezpecak 1 k PR A: "VAC" + "UUM" by vzor nad textem obešlo); hlásí se jen,
    # když hlavní průchod v souboru Z21 nenašel (bez dvojího hlášení téhož)
    if ($f =~ /\.kt$/ && !$z21_nalezeno) {
        my $s = $t;
        1 while $s =~ s/("(?:[^"\\\n]|\\.)*)"\s*\+\s*"/$1/;
        my $snimkovac = relativni($f) =~ m{^$CORE/db/Snimkovac\.kt$};
        while ($s =~ /("""(?s:.*?)"""|"(?:[^"\\\n]|\\.)*")/g) {
            my ($lit, $zac) = ($1, $-[0]);
            next unless $lit =~ /\bVACUUM\b(?!\s+INTO\b)/i || ($lit =~ /\bVACUUM\s+INTO\b/i && !$snimkovac);
            my $radek = 1 + (() = substr($s, 0, $zac) =~ /\n/g);
            (my $ukazka = $lit) =~ s/\s+/ /g;
            print "kontrola-sql: Z21 $f:$radek: $ukazka\n";
            $chyb++;
        }
    }
    # Z15c (docs/25 kap. 2.6, bezpecak S5): surové SQL v literálech .kt mimo db/ – zápis do tabulek evidence
    # a konfigurace nebo řízení transakce. Literály spojené „+“ se nejdřív slijí (obejití rozdělením řetězce).
    if ($f =~ /\.kt$/ && relativni($f) !~ m{^$DB_KT$}) {
        my $s = $t;
        1 while $s =~ s/("(?:[^"\\\n]|\\.)*)"\s*\+\s*"/$1/;
        while ($s =~ /("""(?s:.*?)"""|"(?:[^"\\\n]|\\.)*")/g) {
            my ($lit, $zac) = ($1, $-[0]);
            (my $obsah = $lit) =~ s/^"(?:"")?|"(?:"")?$//g;
            next unless $obsah =~ $Z15C_DML || $obsah =~ $Z15C_TX;
            my $radek = 1 + (() = substr($s, 0, $zac) =~ /\n/g);
            (my $ukazka = $lit) =~ s/\s+/ /g;
            print "kontrola-sql: Z15c $f:$radek: $ukazka\n";
            $chyb++;
        }
    }
}
print "kontrola-sql: porušení: $chyb\n" if $chyb;
exit($chyb ? 1 : 0);
