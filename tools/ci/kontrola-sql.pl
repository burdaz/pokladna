#!/usr/bin/env perl
# Kontrola SQL v produkčních zdrojích (docs/16 kap. 4.2; návrh PR 2 kap. 9, Z1–Z11).
# Použití: perl tools/ci/kontrola-sql.pl <soubory…>  (volá tools/ci/kontrola-sql.sh)
# Exit: 0 = v pořádku, 1 = porušení, 2 = chyba (nečitelný soubor, chybný seznam výjimek).
#
# .sq/.sqm: komentáře (-- a /* */) se nahradí mezerou, řetězce '…' zůstanou.
# .kt: odstraní se jen celořádkové komentáře (//, /*, *); komentář za kódem na témž řádku zůstane
#      a může dát falešný poplach – o zakázaném SQL psát komentář jen na samostatný řádek.
use strict;
use warnings;

my $povolene_soubor = $ENV{KONTROLA_SQL_POVOLENO} // 'tools/ci/kontrola-sql-povoleno.txt';

# Z11: seznam povolených výjimek pro DROP TABLE/TRIGGER v .sqm: „cesta<TAB>důvod<TAB>odkaz na review“
my %drop_povoleno;
if (-e $povolene_soubor) {
    open(my $p, '<:raw', $povolene_soubor) or do { print STDERR "kontrola-sql: nelze číst $povolene_soubor: $!\n"; exit 2 };
    while (my $r = <$p>) {
        next if $r =~ /^\s*(#|$)/;
        chomp $r;
        my @c = split /\t/, $r;
        unless (@c == 3 && $c[0] =~ /\.sqm$/ && length $c[1] && length $c[2]) {
            print STDERR "kontrola-sql: chybný řádek v $povolene_soubor (čekáno soubor.sqm<TAB>důvod<TAB>review): $r\n";
            exit 2;
        }
        $drop_povoleno{$c[0]} = 1;
    }
    close $p;
}

sub zaklad { my ($f) = @_; $f =~ s{.*/}{}; return $f }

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
    { id => 'Z8',  re => qr/ignore_check_constraints|writable_schema|defer_foreign_keys/i,
      povoleno => sub { my ($f, $m) = @_; zaklad($f) eq 'PragmyDb.kt' && lc($m) eq 'ignore_check_constraints' } },
    { id => 'Z9',  re => qr/\bforeign_keys\s*=|\brecursive_triggers\s*=/i,
      povoleno => sub { my ($f) = @_; zaklad($f) =~ /DriverFactory\.kt$/ } },
    { id => 'Z10', re => qr/\bTEMP(?:ORARY)?\s+TRIGGER\b/i, povoleno => sub { 0 } },
    { id => 'Z11', re => qr/\bDROP\s+(?:TABLE|TRIGGER)\b/i,
      povoleno => sub { my ($f) = @_; $f =~ /\.sqm$/ && $drop_povoleno{$f} } },
);

my $chyb = 0;
for my $f (@ARGV) {
    open(my $fh, '<:raw', $f) or do { print STDERR "kontrola-sql: nelze číst $f: $!\n"; exit 2 };
    my $t = do { local $/; <$fh> };
    close($fh) or do { print STDERR "kontrola-sql: chyba čtení $f: $!\n"; exit 2 };
    $t = '' unless defined $t;
    if ($f =~ /\.sqm?$/) {
        $t =~ s{('(?:[^']|'')*')|--[^\n]*|/\*.*?\*/}{defined $1 ? $1 : ' '}gse;
    } else {
        $t =~ s{^[ \t]*(?://|/\*|\*).*$}{ }mg;
    }
    for my $z (@ZAKAZY) {
        while ($t =~ /$z->{re}/g) {
            my $m = $&;
            next if $z->{povoleno}->($f, $m);
            my $radek = 1 + (() = substr($t, 0, $-[0]) =~ /\n/g);
            (my $ukazka = $m) =~ s/\s+/ /g;
            print "kontrola-sql: $z->{id} $f:$radek: $ukazka\n";
            $chyb++;
        }
    }
}
print "kontrola-sql: porušení: $chyb\n" if $chyb;
exit($chyb ? 1 : 0);
