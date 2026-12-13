#!/usr/bin/env python3
"""bash-guard – PreToolUse hook Claude Code pro push a zápisové gh (docs/23).

PROTOTYP, NEAKTIVNÍ. Aktivace až po schválení (docs/23 kap. 6 a 8):
    /usr/bin/python3 -I -S <hlavní kopie>/tools/claude/hooks/bash-guard.py

Vstup: JSON události PreToolUse na stdin.
Výstup:
  - nic, exit 0 = hook nerozhoduje (běžný tok oprávnění);
  - jeden JSON s hookSpecificOutput.permissionDecision ask|deny, exit 0;
  - neplatný vstup nebo vnitřní chyba → exit 2 (blokace, fail-closed).
Hook nikdy nevrací allow. Jen stdlib, kompatibilní s Pythonem 3.9 (Xcode CLT).
Princip „prokaž neškodnost“: co není prokázaně neškodné ani kanonické, je nejasné (U).
Parser je záměrně přísnější než shell (víc kódu, ne méně): „#“ není komentář, oddělovač
v uvozovkách dělí segment, tělo heredocu bez rozpoznání = kód.
"""

import json
import os
import re
import stat
import sys

# ---------------------------------------------------------------- třídy (docs/23 3.2)
N, GA, P1, W1, U, M, K2, GX, H, S = "N", "GA", "P1", "W1", "U", "M", "K2", "GX", "H", "S"
VZDY_DENY = (K2, GX, H, S)
PRIORITA = {GA: 1, P1: 2, W1: 2, U: 3, M: 3, K2: 4, GX: 5, H: 6, S: 7}  # výběr důvodu

MAX_DELKA = 64 * 1024
MAX_HLOUBKA = 5
MAX_SOUBOR = 256 * 1024
PH_CS = "⟦CS⟧"  # zástupce za $( ), ` `, <( ), >( ) v "…"
PH_CSU = "⟦CSU⟧"  # totéž bez uvozovek (shell výstup rozdělí na víc argumentů)
PH_HD = "⟦HD%d⟧"  # zástupce za tělo heredocu
PH_HD_RE = re.compile("⟦HD(\\d+)⟧")
PUNCT = ";&|()<>\n"
REZIMY_INTERAKTIVNI = ("default", "acceptEdits", "auto", "plan")

# ---------------------------------------------------------------- vzory a množiny
VETEV_RE = r"(?:feat|fix|docs|chore|refactor|test)/[A-Za-z0-9._/-]+"
KAN_PUSH_RE = re.compile(
    r"[ \t\n]*git[ \t]+push[ \t]+(?:(?:-u|--set-upstream)[ \t]+)?origin[ \t]+(" + VETEV_RE + r")[ \t\n]*\Z")

SHELLY = {"sh", "bash", "zsh", "dash", "ksh", "fish", "csh", "tcsh"}
INTERPRETY_KOD = {"node", "perl", "ruby", "osascript", "php", "bun", "deno", "lua", "tclsh", "swift", "expect",
                  "java", "jshell", "busybox", "jrunscript"}
AWKY = {"awk", "gawk", "nawk", "mawk"}
INTERPRET_VOLBY = {  # rodina: (písmena s kódem, písmena s hodnotou)
    "python": ("c", "WXQ"), "perl": ("eE", "IMmxdDC"), "ruby": ("e", "rICTEF"), "node": ("ep", "r"),
    "bun": ("ep", "r"), "deno": ("", ""), "osascript": ("e", "ls"), "php": ("rRBE", "cdzfF"), "lua": ("e", "l"),
    "swift": ("e", ""), "tclsh": ("", ""), "expect": ("c", "f"),
}
PYTHON_RE = re.compile(r"^(?:python|pypy|perl|ruby|php|tclsh|lua|node)[0-9.]*$")
OBALY_JMENA = {
    "env", "command", "builtin", "exec", "nohup", "noglob", "nocorrect", "time", "timeout", "gtimeout",
    "nice", "stdbuf", "caffeinate", "sudo", "doas", "xcrun", "arch", "script", "unbuffer", "setsid",
    "ionice", "taskset", "flock", "direnv", "mise", "npx", "bunx", "uvx", "rlwrap",
}
# spouštěcí slova: porovnává se basename tokenu (cesta /Users/u/git/eet tedy „git“ není)
SPOUSTEC_JMENA = (
    {"git", "gh", "hub", "claude", "eval", "xargs", "parallel", "source", "watch", "ssh", "find",
     "alias", "export", "typeset", "declare", "trap", "hash", "setopt", "emulate", "print", "read", "readonly",
     "ed", "ex", "vi", "vim", "nvim", "view", "emacs", "make", "gmake", "sqlite3", "m4", "dc", "lldb", "gdb",
     "ftp", "sftp", "tmux", "screen", "at", "batch", "launchctl", "pwsh", "open", "tar", "bsdtar", "zip",
     "unzip", "sort", "rg", "less", "irb", "erb", "wish", "mail", "mailx", "automator", "shortcuts", "getopts"}
    | SHELLY | INTERPRETY_KOD | AWKY | OBALY_JMENA
)
SPOUSTEC_PODRETEZEC = re.compile(
    r"push|send-pack|hookspath|--no-veri|disableallhooks|allowmanagedhooks|compress-program|--pre\b|--to-command|"
    r"-tt\b|--unzip-command|rsh-command|checkpoint-action|lesskey|printf\s+-v")
ZAPISOVACI = {"cd", "pushd", "cp", "mv", "ln", "tee", "install", "dd", "rsync", "touch", "rm", "ditto", "truncate",
              "patch", "chmod", "chflags", "xattr"}
STDIN_INTERPRETY = {"ed", "ex", "vi", "vim", "nvim", "view", "emacs", "sqlite3", "m4", "dc", "lldb", "gdb", "ftp",
                    "sftp", "at", "batch", "tmux", "screen", "make", "gmake", "pwsh", "launchctl", "irb", "erb", "wish",
                    "mail", "mailx", "automator", "shortcuts"}
# slova v kódu interpretu (python -c, node -e…), která mohou spustit příkaz (ne shellová print/open/read)
KOD_SPOUSTEC_RE = re.compile(
    r"\b(?:git|gh|hub|claude|sh|bash|zsh|dash|ksh|fish|system|popen|subprocess|spawn|child_process|execSync|"
    r"execFile|exec[lv]p?e?|Open3|IO\.popen|pty|commands)\b|%x|`|push|hookspath|disableAllHooks",
    re.IGNORECASE)
SPOUSTEC_SUROVY = re.compile(r"\$\S|`")  # vypočítaný kód
TEXT_S_RE = re.compile(
    r"disableallhooks|allowmanagedhooks|\.claude/settings|shell-snapshots|claude_config_dir|claude_code_|"
    r"\.zshenv|\.zshrc|\.zprofile|\.bashrc|\.bash_profile|\.gitconfig|\.config/gh|\.config/git|"
    r"\.git/config|\.git/hooks",
    re.IGNORECASE)
HOOKSPATH_RE = re.compile(r"hookspath", re.IGNORECASE)
CHRANENY_KOD_RE = re.compile(r"tools/claude/hooks|tools/git-hooks", re.IGNORECASE)
GIT_PUSH = {"push", "send-pack", "http-push"}

GH_PODPRIKAZY = r"(?:pr|api|repo|release|secret|variable|workflow|run|auth|issue|gist|alias|label|cache|ruleset|extension)"
SKEN_RE = re.compile(
    r"\bgit\b.*\b(?:push|send-pack|http-push)\b"
    r"|\bgh\b.*\b" + GH_PODPRIKAZY + r"\b"
    r"|hookspath|disableallhooks|--no-verify",
    re.IGNORECASE,
)

SKEN_PREDFILTR = re.compile(r"push|send-pack|\bgh\b|hookspath|disableallhooks|no-verify", re.IGNORECASE)
TCC_ADRESARE = ("Documents", "Desktop", "Downloads", "Library", "Pictures", "Movies", "Music")

PRIRAZENI_RE = re.compile(r"^([A-Za-z_][A-Za-z0-9_]*)\+?=")
NEBEZPECNA_PROMENNA = re.compile(
    r"^(?:GIT_|GH_|SSH_|LD_|DYLD_|XDG_|PYTHON|NODE_|PERL|RUBY)"
    r"|^(?:PATH|BASH_ENV|ENV|ZDOTDIR|PROMPT_COMMAND|PS4|EDITOR|VISUAL|PAGER|SHELL|HOME|IFS|BROWSER|"
    r"GITHUB_TOKEN|CDPATH|FPATH|MANPATH|MODULE_PATH|DEVELOPER_DIR|SDKROOT|TOOLCHAINS|LESSOPEN|LESSCLOSE|LESSKEY|"
    r"ZIPOPT|JAVA_TOOL_OPTIONS|_JAVA_OPTIONS|JDK_JAVA_OPTIONS|GRADLE_OPTS|GRADLE_USER_HOME|JAVA_HOME|MANPAGER|"
    r"PROMPT|PS1|PS2|PS3|RPROMPT|PERIOD|TMOUT|precmd_functions|preexec_functions|chpwd_functions)$",
    re.IGNORECASE,
)
KLICOVA_SLOVA = {
    "if", "then", "else", "elif", "fi", "while", "until", "do", "done", "for", "in",
    "case", "esac", "select", "function", "{", "}", "!", "coproc", "[[", "]]",
}
# příkazy, které nespouští jiné příkazy (argumenty = data); sed = /usr/bin/sed (BSD, bez „e“)
BEZPECNE = set(
    "echo printf cat head tail wc ls grep egrep fgrep rg test [ pushd popd true false : pwd cd sort uniq "
    "cut tr diff cmp file stat du df which type whereis mkdir rmdir touch rm cp mv ln chmod basename "
    "dirname realpath readlink date sleep jq sed tee comm paste column nl od xxd hexdump shasum sha256sum "
    "md5 md5sum ps lsof less more tree unalias unset wait jobs kill uname whoami id hostname sw_vers fold "
    "expand rev seq yes base64 iconv plutil tar unzip zip gzip gunzip printenv shift "
    "return exit break continue".split()
)
# „bezpečné“ příkazy s volbami, které spouští příkaz (bezpecak K-3)
RIZIKOVE_VOLBY = {
    "tar": ("--use-compress-program", "-I", "--to-command", "--rsh-command", "--checkpoint-action", "--rmt-command"),
    "zip": ("-TT", "--unzip-command"),
    "sort": ("--compress-program",),
    "rg": ("--pre",),
    "printf": ("-v",),
    "less": ("-k", "--lesskey-file"),
}
PROMENNE_PRIKAZY = {"read", "readonly", "local", "set", "unset", "typeset", "declare", "export", "integer", "float",
                    "getopts"}
CTECI_PRO_S = {"grep", "egrep", "fgrep", "rg", "cat", "head", "tail", "less", "ls", "stat", "file", "wc", "diff",
               "test", "["}  # smí číst/hledat chráněné cesty a texty (bez výstupu do souboru)

GIT_SAFE = set(
    "status diff log show branch switch checkout add commit restore rm mv stash fetch pull merge rebase "
    "cherry-pick revert reset tag worktree rev-parse rev-list merge-base ls-files ls-tree ls-remote "
    "cat-file blame grep shortlog describe reflog config remote symbolic-ref show-ref for-each-ref "
    "check-ignore diff-tree name-rev range-diff format-patch apply am notes bisect clean init clone "
    "help version var count-objects fsck gc sparse-checkout submodule archive bundle "
    "difftool whatchanged cherry check-ref-format check-attr hash-object mktree write-tree read-tree "
    "update-index diff-index diff-files merge-file merge-tree show-branch verify-commit verify-tag".split()
)
GIT_MENI_STROM = {"switch", "checkout", "reset", "restore", "pull", "merge", "rebase", "apply", "am",
                  "cherry-pick", "revert", "read-tree", "bisect", "sparse-checkout", "checkout-index"}  # O12
GIT_CTECI_PRO_S = {"log", "grep", "show", "diff", "blame", "commit", "add", "status", "ls-files"}
GIT_GLOB_HODNOTA = {"-C", "-c", "--git-dir", "--work-tree", "--namespace", "--config-env",
                    "--super-prefix", "--exec-path", "--attr-source", "--list-cmds"}
GIT_KLIC_H = re.compile(r"hookspath|^alias\.", re.IGNORECASE)
# zápis těchto klíčů spouští kód nebo přesměruje push → deny (bezpecak V3)
GIT_KLIC_ZAPIS_H = re.compile(
    r"^core\.(fsmonitor|sshcommand|pager|editor|askpass|gitproxy|worktree)$|^credential\.|^remote\.|^url\.|"
    r"^branch\..*\.pushremote$|^push\.|^include|^filter\.|^diff\..*\.(command|textconv)$|^merge\..*\.driver$|"
    r"^gpg\..*program$|^sequence\.editor$|^init\.templatedir$|^uploadpack\.|^protocol\.",
    re.IGNORECASE)
GIT_KLIC_U = re.compile(
    r"command|cmd|program|editor|pager|sshcommand|askpass|helper|external|textconv|fsmonitor|hook|"
    r"include|insteadof|^url\.|^remote\.|exec|tool|^core\.worktree|^protocol\.|uploadpack|receivepack",
    re.IGNORECASE,
)

GH_CTENI = {
    ("issue", "list"), ("issue", "view"), ("issue", "status"),
    ("pr", "list"), ("pr", "view"), ("pr", "checks"), ("pr", "diff"), ("pr", "status"), ("pr", "checkout"),
    ("run", "list"), ("run", "view"), ("run", "watch"), ("run", "download"),
    ("workflow", "list"), ("workflow", "view"), ("repo", "view"),
    ("release", "list"), ("release", "view"), ("label", "list"), ("cache", "list"),
    ("ruleset", "list"), ("ruleset", "view"), ("ruleset", "check"), ("auth", "status"),
}
GH_W1 = {
    ("pr", "create"), ("pr", "edit"), ("pr", "comment"), ("pr", "close"),
    ("issue", "create"), ("issue", "comment"), ("issue", "edit"), ("issue", "close"),
}
# volby, které z kanonického zápisu dělají zakázanou operaci
GH_W1_ZAKAZ = {
    ("pr", "close"): ("--delete-branch", "d"),  # maže vzdálenou větev
    ("pr", "comment"): ("--delete-last", None),
    ("issue", "comment"): ("--delete-last", None),
}
JMENO_OK = re.compile(r"^[a-z_][a-z0-9_.-]{0,30}$")


DATOVE_VOLBY = {"-m", "--message", "-t", "--title", "-b", "--body", "--grep", "--author", "--format", "--pretty",
                "-S", "-G", "--notes", "--subject"}


def zastupce_mimo_data(args):
    """Zástupce substituce/heredocu smí být jen hodnotou datové volby (-m, --title, --body…) v uvozovkách."""
    for j, a in enumerate(args):
        if "⟦" not in a:
            continue
        if PH_CSU in a:
            return True
        if j > 0 and args[j - 1] in DATOVE_VOLBY:
            continue
        if "=" in a and a.split("=", 1)[0] in DATOVE_VOLBY:
            continue
        return True
    return False


class ParseError(Exception):
    pass


class Seg:
    """Segment příkazu: argv + co víme o přesměrování."""

    def __init__(self):
        self.argv = []
        self.ven = False  # výstup do souboru
        self.stdin = None  # text heredocu / here-stringu
        self.stdin_soubor = None
        self.cile = []  # cíle přesměrování výstupu


# ---------------------------------------------------------------- pomocné funkce
def bez_uvozovek(text):
    return text.replace("'", "").replace('"', "").replace("\\", "")


def bezpecne_jmeno(s):
    s = (s or "").lower()
    return s if JMENO_OK.match(s) else "?"


def zakladni_jmeno(a0):
    """basename v malých písmenech (APFS nerozlišuje velikost), bez zsh „=“."""
    return os.path.basename(a0).lstrip("=").lower()


def slova(text):
    return [w.lstrip("!:=@") for w in re.split(r"[\s;&|()<>`]+", bez_uvozovek(text)) if w.lstrip("!:=@")]


def ma_spoustec(text):
    t = bez_uvozovek(text).lower()
    if SPOUSTEC_PODRETEZEC.search(t):
        return True
    for w in slova(text):
        b = zakladni_jmeno(w)
        if b in SPOUSTEC_JMENA or PYTHON_RE.match(b):
            return True
    return False


NEDOSLOVNE_RE = re.compile(r"[^A-Za-z0-9._/+@:,-]")  # glob, brace, ~, =, ^, # … v názvu příkazu


def prvni_slova(text):
    """Hrubé první slovo každého segmentu (spouštěč T2)."""
    for seg in re.split(r"[;&|()\n`]|\$\(", text):
        for w in seg.split():
            if PRIRAZENI_RE.match(w) or w in KLICOVA_SLOVA:
                continue
            yield w
            break


def spoustec(cmd):
    if SPOUSTEC_SUROVY.search(cmd) or ma_spoustec(cmd) or TEXT_S_RE.search(cmd) or CHRANENY_KOD_RE.search(cmd):
        return True
    if ">" in cmd or any(zakladni_jmeno(w) in ZAPISOVACI for w in slova(cmd)):
        return True  # přesměrování a zapisovací příkazy: kontrola chráněných cest
    for w in prvni_slova(bez_uvozovek(cmd)):
        if "/" in w or w in (".", "source") or NEDOSLOVNE_RE.search(w):
            return True
    return False


DATA_HODNOTA_RE = re.compile(
    r"(?<!\S)(?:-m|--message|-t|--title|-b|--body|--grep|--subject)(?:=|\s+)"
    r"(?:\"(?:[^\"\\]|\\.)*\"|'[^']*'|\S+)")


def je_pushish(cmd):
    """Text příkazu zmiňuje git/hub + push nebo zápisové gh (po tokenech).

    Nepočítá hodnoty datových voleb (-m, --title, --body…), `stash push` ani čtecí gh –
    jinak by commit se slovem „push“ nebo `gh pr checks` zpřísnil celý příkaz (oponent V1).
    """
    t = DATA_HODNOTA_RE.sub(" ", cmd)
    t = re.sub(r"\bstash\s+push\b", "stash", t, flags=re.IGNORECASE)
    w = slova(t)
    jm = [zakladni_jmeno(x) for x in w]
    for i, j in enumerate(jm):
        if j == "gh":
            k = i + 1
            while k < len(w) and w[k].startswith("-"):
                k += 2 if w[k] in ("-R", "--repo") else 1
            s1 = w[k].lower() if k < len(w) else ""
            s2 = w[k + 1].lower() if k + 1 < len(w) else ""
            if not (s1 in ("", "help", "version", "search", "status", "--version")
                    or (s1, s2) in GH_CTENI):
                return True
    gitove = bool(set(jm) & {"git", "hub"}) or any(j.startswith("git-") for j in jm)
    return gitove and bool({x.lower() for x in w} & GIT_PUSH)


def vetev_ok(v):
    if ".." in v or "//" in v or v.endswith("/") or v.endswith(".") or v.endswith(".lock"):
        return False
    return not any(c.startswith(".") for c in v.split("/"))


def kanonicky_push(cmd):
    m = KAN_PUSH_RE.match(cmd)
    if m and vetev_ok(m.group(1)):
        return m.group(1)
    return None


def stav_pred_heredocem(pred):
    """Stav uvozovek na konci textu před `$(cat <<…`: '"' = uvnitř "…"; 'X' = nejisté (\, `, $(, <<, komentář)."""
    if any(z in pred for z in ("\\", "`", "$(", "<<")):
        return "X"
    stav = None
    for k, c in enumerate(pred):
        if stav == "'":
            if c == "'":
                stav = None
            continue
        if c == "'" and stav is None:
            stav = "'"
        elif c == '"':
            stav = None if stav == '"' else '"'
        elif c == "#" and stav is None and (k == 0 or pred[k - 1] in " \t\n;&|()<>"):
            return "X"
    return stav


def nahrad_heredocy_cat(cmd, tela):
    """Nahradí literální `$(cat <<'D'` … `D` `)` zástupcem; tělo je data (4.3).

    Přijme jen bezpečně rozpoznatelný výskyt: text před ním neobsahuje ', \\, `, $(, <<, #
    (jinak by mohl být uvnitř '…' nebo komentáře) a žádný řádek těla nezačíná oddělovačem
    (shell by mohl skončit dřív). Při pochybnosti skončí – zbytek rozebere obecný parser.
    """
    zac = re.compile(r"\$\(\s*cat[ \t]+<<[ \t]*(['\"])([A-Za-z_][A-Za-z0-9_]*)\1[ \t]*\n")
    out, pos = [], 0
    while True:
        m = zac.search(cmd, pos)
        if not m:
            break
        pred = "".join(out) + cmd[pos:m.start()]
        if stav_pred_heredocem(pred) != '"':
            break
        delim = m.group(2)
        i = j = m.end()
        konec = za = None
        while True:
            k = cmd.find("\n", j)
            radek = cmd[j:k] if k != -1 else cmd[j:]
            if radek == delim:
                konec, za = j, (k + 1 if k != -1 else len(cmd))
                break
            if radek.lstrip().startswith(delim) or k == -1:
                break
            j = k + 1
        if konec is None:
            break
        mz = re.compile(r"[ \t]*\)").match(cmd, za)
        if not mz or cmd[mz.end():mz.end() + 1] != '"':
            break  # jen "$(cat <<'EOF' … EOF)" v uvozovkách – bez nich shell výstup rozdělí na argumenty
        tela.append(cmd[i:konec - 1] if konec > i else "")
        out.append(cmd[pos:m.start()])
        out.append(PH_HD % (len(tela) - 1))
        pos = mz.end()
    out.append(cmd[pos:])
    return "".join(out)


def surove_konstrukce(s):
    """Stavový průchod: ($'…'/$"…" mimo uvozovky, zsh ${(…}/${~…}/$~ mimo '…', slovo case mimo uvozovky)."""
    ansi = zsh = case = False
    i, n, stav = 0, len(s), None
    while i < n:
        c = s[i]
        if stav == "'":
            if c == "'":
                stav = None
            i += 1
            continue
        if c == "\\":
            i += 2
            continue
        if c == "'" and stav is None:
            stav = "'"
        elif c == '"':
            stav = None if stav == '"' else '"'
        elif c == "$" and i + 1 < n:
            d = s[i + 1]
            if d in "'\"" and stav is None:
                ansi = True
            if d in "~^=" or (d == "{" and i + 2 < n and s[i + 2] in "(~^="):
                zsh = True
        elif stav is None and s.startswith("case", i) and (i == 0 or not (s[i - 1].isalnum() or s[i - 1] in "_-")) \
                and (i + 4 >= n or not (s[i + 4].isalnum() or s[i + 4] in "_-")):
            case = True
        i += 1
    return ansi, zsh, case


def rizikova_volba(a, v):
    """a odpovídá volbě v; dlouhé volby i jako jednoznačná zkratka (--use-c=…), krátké i s vloženou hodnotou."""
    if v.startswith("--"):
        jm = a.split("=", 1)[0]
        return jm.startswith("--") and len(jm) >= 5 and v.startswith(jm)
    return a == v or (a.startswith(v) and not a.startswith("--"))


def rozbor_voleb_shellu(args):
    """Volby sh/bash/zsh: (−c, −n, −s, index prvního pozičního argumentu); shluk končící o/O bere hodnotu."""
    i, c, n, s_ = 0, False, False, False
    while i < len(args) and args[i].startswith(("-", "+")) and args[i] not in ("-", "--"):
        o = args[i]
        if o in ("--rcfile", "--init-file"):
            i += 2
            continue
        if o.startswith("--"):
            i += 1
            continue
        pism = o[1:]
        c = c or "c" in pism
        n = n or (o.startswith("-") and "n" in pism)
        s_ = s_ or "s" in pism
        i += 2 if pism[-1:] in ("o", "O") else 1
    if args[i:i + 1] == ["--"]:
        i += 1
    return c, n, s_, i


def najdi_konec(s, i):
    """Index uzavírací „)“ k „(“ na pozici i-1; respektuje uvozovky a vnoření."""
    hloubka, stav, n = 1, None, len(s)
    while i < n:
        c = s[i]
        if stav == "'":
            if c == "'":
                stav = None
        elif c == "\\":
            i += 1
        elif c == "$" and i + 1 < n and s[i + 1] == "(":
            i = najdi_konec(s, i + 2)
        elif c == "`":
            i = najdi_backtick(s, i + 1)
        elif c == "'" and stav is None:
            stav = "'"
        elif c == '"':
            stav = None if stav == '"' else '"'
        elif stav is None and c == "(":
            hloubka += 1
        elif stav is None and c == ")":
            hloubka -= 1
            if hloubka == 0:
                return i
        i += 1
    raise ParseError("nevyvážené závorky")


def najdi_backtick(s, i):
    n = len(s)
    while i < n:
        if s[i] == "\\":
            i += 2
            continue
        if s[i] == "`":
            return i
        i += 1
    raise ParseError("nevyvážené zpětné apostrofy")


HD_OP_RE = re.compile(
    r"<<(-?)[ \t]*(?:'([^'\n]+)'|\"([^\"\n]+)\"|(\\?)([A-Za-z0-9_.-]+))(?=[\s;&|()<>]|\Z)")


def vyjmi_heredocy(s, tela):
    """Obecné heredocy (mimo $( ) a uvozovky): tělo do `tela`, v textu `<< ⟦HDn⟧`.

    Vrací (text, [indexy těl bez uvozovek s expanzí $( ) nebo ` `]).
    Nerozpoznaný tvar nebo chybějící oddělovač → ParseError (= U).
    """
    out, i, n, stav, cekajici, expanze = [], 0, len(s), None, [], []
    while i < n:
        c = s[i]
        if stav == "'":
            out.append(c)
            if c == "'":
                stav = None
            i += 1
            continue
        if c == "\\":
            out.append(s[i:i + 2])
            i += 2
            continue
        if c == "'" and stav is None:
            stav = "'"
        elif c == '"':
            stav = None if stav == '"' else '"'
        elif c == "$" and s[i + 1:i + 2] == "(":
            j = najdi_konec(s, i + 2)
            out.append(s[i:j + 1])
            i = j + 1
            continue
        elif c == "`":
            j = najdi_backtick(s, i + 1)
            out.append(s[i:j + 1])
            i = j + 1
            continue
        elif stav is None and s.startswith("<<<", i):
            out.append("<<<")
            i += 3
            continue
        elif stav is None and s.startswith("<<", i):
            m = HD_OP_RE.match(s, i)
            if not m:
                raise ParseError("nerozpoznaný heredoc")
            delim = m.group(2) or m.group(3) or m.group(5)
            s_uvozovkami = m.group(5) is None or m.group(4) == "\\"
            tela.append("")
            cekajici.append((len(tela) - 1, delim, m.group(1) == "-", s_uvozovkami))
            out.append("<< " + PH_HD % (len(tela) - 1) + " ")
            i = m.end()
            continue
        elif c == "\n" and stav is None and cekajici:
            out.append("\n")
            i += 1
            for idx, delim, pomlcka, s_uvozovkami in cekajici:
                radky = []
                while True:
                    if i >= n:
                        raise ParseError("heredoc bez konce")
                    k = s.find("\n", i)
                    radek = s[i:k] if k != -1 else s[i:]
                    i = k + 1 if k != -1 else n
                    if (radek.lstrip("\t") if pomlcka else radek) == delim:
                        break
                    radky.append(radek)
                telo = "\n".join(radky)
                tela[idx] = telo
                if not s_uvozovkami and ("$(" in telo or "`" in telo or "${(" in telo or "${~" in telo):
                    expanze.append(idx)
            cekajici = []
            continue
        out.append(c)
        i += 1
    if cekajici or stav is not None:
        raise ParseError("neukončený heredoc nebo uvozovky")
    return "".join(out), expanze


KOMENTAR_RE = re.compile(r"(?:^|[\s;&|()<>])#")


def odstran_komentare(s):
    """Odstraní komentáře (# na začátku slova mimo uvozovky) do konce řádku – plochý průchod.

    Druhá varianta rozboru (shell s komentáři); výsledky obou variant se sjednotí,
    protože komentář může skrýt nový řádek uvnitř $( ) a změnit, co je kód.
    """
    out, i, n, stav = [], 0, len(s), None
    while i < n:
        c = s[i]
        if stav == "'":
            if c == "'":
                stav = None
        elif c == "\\":
            out.append(s[i:i + 2])
            i += 2
            continue
        elif c == "'" and stav is None:
            stav = "'"
        elif c == '"':
            stav = None if stav == '"' else '"'
        elif c == "#" and stav is None and (i == 0 or s[i - 1] in " \t\n;&|()<>"):
            k = s.find("\n", i)
            i = n if k == -1 else k
            continue
        out.append(c)
        i += 1
    return "".join(out)


def vyjmi_substituce(s):
    """Vyjme $( ), ` `, <( ), >( ) mimo '…'; vrátí (text se zástupci, [vnitřní skripty])."""
    out, vnitrni, i, n, stav = [], [], 0, len(s), None
    while i < n:
        c = s[i]
        if stav == "'":
            out.append(c)
            if c == "'":
                stav = None
            i += 1
            continue
        if c == "\\":
            out.append(s[i:i + 2])
            i += 2
            continue
        if c == "'" and stav is None:
            stav = "'"
        elif c == '"':
            stav = None if stav == '"' else '"'
        elif c == "`":
            j = najdi_backtick(s, i + 1)
            vnitrni.append(s[i + 1:j].replace("\\`", "`"))
            out.append(PH_CS if stav == '"' else PH_CSU)
            i = j + 1
            continue
        elif i + 1 < n and s[i + 1] == "(" and (c == "$" or (c in "<>" and stav is None)):
            j = najdi_konec(s, i + 2)
            vnitrni.append(s[i + 2:j])
            out.append(PH_CS if stav == '"' else PH_CSU)
            i = j + 1
            continue
        out.append(c)
        i += 1
    if stav is not None:
        raise ParseError("nevyvážené uvozovky")
    return "".join(out), vnitrni


def tokenizuj(text):
    import shlex  # až za rychlou cestou (start hooku)

    lex = shlex.shlex(text, posix=True, punctuation_chars=PUNCT)
    lex.whitespace = " \t\r"
    lex.whitespace_split = True
    lex.commenters = ""  # „#“ nikdy jako komentář: přísnější než shell
    return list(lex)


OPERATOR_RE = re.compile(r"&&|\|\||;;|;&|;\||\|&|&\||&!|<<<|<<-?|<>|>>|>\||&>>?|>&|<&|[;&|\n()<>]")


def rozloz_operatory(tokeny):
    """shlex slučuje sousední interpunkci (`;<`, `|&>`, `\n>`) – rozložit na operátory shellu."""
    out = []
    for t in tokeny:
        if t and all(c in PUNCT for c in t):
            ops = OPERATOR_RE.findall(t)
            if "".join(ops) != t:
                raise ParseError("nerozpoznaný operátor")
            out.extend(ops)
        else:
            out.append(t)
    return out


def segmenty(tokeny, tela):
    tokeny = rozloz_operatory(tokeny)
    seg, i = Seg(), 0
    while i < len(tokeny):
        t = tokeny[i]
        if t and all(c in PUNCT for c in t):
            if "<" in t or ">" in t:  # přesměrování: cíl se zapamatuje (kontrola chráněných cest)
                cil = tokeny[i + 1] if i + 1 < len(tokeny) else ""
                if cil and all(c in PUNCT for c in cil):
                    raise ParseError("přesměrování bez cíle")
                if seg.argv and seg.argv[-1].isdigit():
                    seg.argv.pop()  # číslo fd (2>&1)
                if t == "<<":
                    m = PH_HD_RE.fullmatch(cil)
                    seg.stdin = tela[int(m.group(1))] if m and int(m.group(1)) < len(tela) else ""
                elif t == "<<<":
                    seg.stdin = PH_HD_RE.sub(lambda x: tela[int(x.group(1))] if int(x.group(1)) < len(tela)
                                             else x.group(0), cil)
                elif t == "<":
                    seg.stdin_soubor = cil
                elif ">" in t and not (t in (">&", "<&") and (cil.isdigit() or cil == "-")):
                    seg.ven = True
                    seg.cile.append(cil[1:] if cil.startswith("!") else cil)  # zsh >! / >>!
                if t == "<>":
                    seg.cile.append(cil)
                i += 2
                continue
            if seg.argv:
                yield seg
            seg = Seg()
            i += 1
            continue
        seg.argv.append(t)
        i += 1
    if seg.argv:
        yield seg


# ---------------------------------------------------------------- analýza příkazu
class Analyza:
    def __init__(self, cmd, cwd):
        self.tela = []
        self.cwd = cwd
        self.main = hlavni_kopie()
        self.cwd_zmenen = False
        self.zapisuje = False  # dřívější segment mohl vytvořit soubor (zápis, interpret, neznámý příkaz)
        self.venv = False
        self.pushish = je_pushish(cmd)
        self.nalezy = []

    def pridej(self, trida, detail=""):
        self.nalezy.append((trida, detail))

    def rozvin(self, s):
        """Vrátí zástupce heredoců zpět (pro text předaný interpretu)."""
        return PH_HD_RE.sub(lambda m: self.tela[int(m.group(1))] if int(m.group(1)) < len(self.tela)
                            else m.group(0), s)

    def rozeber(self, text, hl):
        if hl > MAX_HLOUBKA:
            self.pridej(U, "příliš hluboké vnoření")
            return
        try:
            text, expanze = vyjmi_heredocy(text, self.tela)
        except (ParseError, ValueError, RecursionError):
            self.pridej(U, "nevyvážené uvozovky, závorky nebo heredoc")
            return
        if expanze:
            self.pridej(U, "heredoc bez uvozovek s $( )")
        varianty = [text]
        if KOMENTAR_RE.search(text):  # shell s komentáři i bez nich – sjednotit
            varianty.append(odstran_komentare(text))
        cwd, zmenen = self.cwd, self.cwd_zmenen
        for var in varianty:
            self.cwd, self.cwd_zmenen = cwd, zmenen
            try:
                var = var.replace("\\\n", "")
                var, vnitrni = vyjmi_substituce(var)
                tokeny = tokenizuj(var)
            except (ParseError, ValueError, RecursionError):
                self.pridej(U, "nevyvážené uvozovky nebo závorky")
                continue
            for v in vnitrni:
                self.rozeber(v, hl + 1)
            try:
                segs = list(segmenty(tokeny, self.tela))
            except ParseError:
                self.pridej(U, "nerozpoznaný operátor shellu")
                continue
            for seg in segs:
                self.klasifikuj(seg.argv, hl, seg)

    # -- segment
    def klasifikuj(self, argv, hl, seg=None):
        seg = seg or Seg()
        while argv and (argv[0] in KLICOVA_SLOVA or PRIRAZENI_RE.match(argv[0])):
            if PRIRAZENI_RE.match(argv[0]):
                self.prirazeni(argv[0], hl)
            argv = argv[1:]
        if not argv:
            return
        a0 = argv[0]
        base = zakladni_jmeno(a0)
        args = argv[1:]
        for c in seg.cile:
            if re.search(r"[$⟦*?\[{]", c):
                self.pridej(U, "vypočítaný cíl přesměrování")
        if seg.cile or not (base in BEZPECNE or base in ("cd", "pushd", "popd", "git", "hub", "gh")):
            zapisuje_dal = True
        else:
            zapisuje_dal = False
        cile = self.cile_zapisu(base, args, seg)
        if cile is not None:  # známý příkaz: kontrolují se jen cíle zápisu
            slova_cil, rezim, zdroje_ln = cile
            if self.chraneny_cil(slova_cil, rezim, zdroje_ln):
                self.pridej(S, "zápis do chráněné cesty (nastavení, hooky, rc soubory, PATH)")
            t_cil = " ".join(slova_cil)
            if TEXT_S_RE.search(t_cil):
                self.pridej(S, "zápis do cesty nastavení")
            if HOOKSPATH_RE.search(t_cil):
                self.pridej(H, "hooksPath")
            kontrola = ""
        else:
            kontrola = self.text_bez_spousteneho(a0, base, args, seg)
            if seg.cile:
                kontrola += " " + " ".join(seg.cile)
        if kontrola and not self.jen_hleda_text(base, args, seg):
            if self.zminuje_chraneny_kod(kontrola):
                self.pridej(S, "zápis do skriptu hooku nebo git hooků v hlavní kopii")
            if TEXT_S_RE.search(kontrola):
                self.pridej(S, "zápis nebo spuštění s cestou k nastavení / vypnutí hooků")
            if HOOKSPATH_RE.search(kontrola) and base not in ("git", "hub"):
                self.pridej(H, "hooksPath")
        try:
            self.klasifikuj_prikaz(argv, a0, base, args, hl, seg)
        finally:
            if zapisuje_dal and not (self.venv and PYTHON_RE.match(base)):
                self.zapisuje = True

    def klasifikuj_prikaz(self, argv, a0, base, args, hl, seg):
        if NEDOSLOVNE_RE.search(a0.lstrip("=").replace("~/", "/", 1) if a0.startswith(("~/", "=")) else a0):
            return self.pridej(U, "název příkazu se vypočítává")
        seg_spoustec = ma_spoustec(" ".join(argv))

        if base in ("git", "hub") or base.startswith("git-"):
            return self.git(argv, base, hl)
        if base == "gh":
            return self.gh(args)
        if base == "claude":
            return self.claude(args)
        if base in OBALY:
            zbytek = OBALY[base](self, args)
            if zbytek is None:
                return self.obecna_pojistka(argv)
            if zbytek:
                return self.klasifikuj(zbytek, hl, seg)
            return
        if base == "eval":
            return self.rozeber(self.rozvin(" ".join(args)), hl + 1)
        if base in SHELLY:
            return self.shell(args, hl, seg)
        if PYTHON_RE.match(base) or base in INTERPRETY_KOD:
            return self.interpret(base, args, seg)
        if base in AWKY:
            return self.awk(args)
        if base in ("source", "."):
            return self.pridej(*self.sken(args[0], True)) if args else self.pridej(U, "source bez souboru")
        if base in ("xargs", "parallel"):
            return self.xargs(args, hl)
        if base == "find":
            return self.find(args, hl)
        if base in ("watch", "ssh"):
            return self.vzdaleny(base, args, hl)
        if base == "alias":
            for a in args:
                if "=" in a:
                    self.rozeber(self.rozvin(a.split("=", 1)[1]), hl + 1)
            return
        if base in PROMENNE_PRIKAZY:
            return self.promenne_prikaz(base, args, hl)
        if base == "trap":
            kod = args[1:] if args[:1] == ["--"] else args
            if kod:
                self.rozeber(self.rozvin(kod[0]), hl + 1)
            return
        if base == "hash":
            if any("=" in a for a in args):
                self.pridej(U, "hash přesměruje příkaz")
            return
        if base in ("setopt", "unsetopt", "emulate", "enable", "disable", "autoload", "zmodload", "bindkey"):
            return self.pridej(U, "změna chování shellu " + base)
        if base == "print" and any(a.startswith("-") and "P" in a for a in args):
            return self.pridej(U, "print -P")
        if base in ("cd", "pushd", "popd"):
            self.zmen_adresar(base, args)
            return
        if base in RIZIKOVE_VOLBY and any(rizikova_volba(a, v) for a in args for v in RIZIKOVE_VOLBY[base]):
            if base == "printf":
                return self.promenne_prikaz("printf", args, hl)
            return self.pridej(U, base + " s volbou, která spouští příkaz")
        if base in BEZPECNE and "/" not in a0:
            return
        if base == "open" and args and all(re.search(r"\.(xcodeproj|xcworkspace)/?$|^https?://", a) for a in args):
            return
        if base in STDIN_INTERPRETY:
            return self.pridej(K2 if self.pushish else U, base + " spouští příkazy")
        if "/" in a0 or a0.startswith("~"):
            return self.pridej(*self.sken(a0, seg_spoustec))
        if seg_spoustec or self.pushish:
            self.pridej(U, "neznámý příkaz " + bezpecne_jmeno(base))

    def prirazeni(self, a, hl):
        """VAR=hodnota: proměnné, které spouští kód nebo mění konfiguraci → U + rozbor hodnoty."""
        m = PRIRAZENI_RE.match(a)
        jmeno, hodnota = m.group(1), a[m.end():]
        if jmeno.upper().startswith(("CLAUDE_CONFIG_DIR", "CLAUDE_CODE_")):
            return self.pridej(S, "proměnná Claude Code")
        if HOOKSPATH_RE.search(hodnota):
            self.pridej(H, "hooksPath v proměnné")
        if neskodna_promenna(jmeno, hodnota):
            return
        if NEBEZPECNA_PROMENNA.match(jmeno):
            self.pridej(U, "nastavení proměnné " + bezpecne_jmeno(jmeno))
            if hodnota and ma_spoustec(hodnota):
                self.rozeber(self.rozvin(hodnota), hl + 1)

    def promenne_prikaz(self, base, args, hl):
        """read/readonly/local/set -A/printf -v/export…: nastavení nebezpečné proměnné → U."""
        jmena = []
        for j, a in enumerate(args):
            if PRIRAZENI_RE.match(a):
                self.prirazeni(a, hl)
            elif base == "printf" and a == "-v" and j + 1 < len(args):
                jmena.append(args[j + 1])
            elif base in ("read", "set") and not a.startswith(("-", "+")):
                jmena.append(a.split("?", 1)[0])  # zsh read 'JMENO?výzva'
            elif base == "getopts" and j == 1:
                jmena.append(a)
        if base == "set" and not any(a in ("-A", "+A") for a in args):
            jmena = []
        for jm in jmena:
            if NEBEZPECNA_PROMENNA.match(jm):
                self.pridej(U, "nastavení proměnné " + bezpecne_jmeno(jm))

    def zmen_adresar(self, base, args):
        """Sleduje cd kvůli relativním cestám spouštěných souborů; neznámý cíl → None (= U)."""
        self.cwd_zmenen = True
        poz = [a for a in args if not a.startswith("-") or a == "-"]
        if base == "popd" or (poz and (poz[0] == "-" or "$" in poz[0] or "⟦" in poz[0])):
            self.cwd = None
            return
        cil = os.path.expanduser(poz[0] if poz else "~")
        if not os.path.isabs(cil):
            cil = os.path.join(self.cwd, cil) if self.cwd else None
        self.cwd = cil

    def chranene_koreny(self):
        dom = os.path.realpath(os.path.expanduser("~"))
        m = self.main
        return [os.path.join(m, x) for x in (
            ".git", "tools/claude/hooks", "tools/git-hooks", ".claude/settings.json", ".claude/settings.local.json",
            ".claude/agents", ".claude/commands", ".claude/skills", ".mcp.json")] + [
            os.path.join(dom, x) for x in (
                ".claude.json", ".claude/settings.json", ".claude/settings.local.json", ".claude/shell-snapshots",
                ".claude/plugins", ".claude/agents", ".claude/commands", ".claude/skills", ".claude/hooks",
                ".ssh", ".gitconfig", ".config/git", ".config/gh", ".zshenv", ".zshrc", ".zprofile", ".zlogin",
                ".bashrc", ".bash_profile", ".profile", ".local/bin", "bin")] + [
            "/opt/homebrew/bin", "/usr/local/bin"]

    def cile_zapisu(self, base, args, seg):
        """Cíle zápisu známého příkazu: (slova, režim adresáře, zdroje ln); None = neznámý příkaz (celý text)."""
        cile = list(seg.cile)
        poz = [a for a in args if not a.startswith("-")]
        if base in ("git", "hub"):
            for j, a in enumerate(args):
                if a.startswith("--output="):
                    cile.append(a.split("=", 1)[1])
                elif a in ("--output", "-o") and j + 1 < len(args):
                    cile.append(args[j + 1])
            return cile, None, []
        if base == "gh":
            return cile, None, []
        if base in ("cp", "mv", "install", "ln", "rsync", "ditto"):
            cil_t = None
            for j, a in enumerate(args):
                if a in ("-t", "--target-directory") and j + 1 < len(args):
                    cil_t = args[j + 1]
                elif a.startswith("--target-directory="):
                    cil_t = a.split("=", 1)[1]
            dest = cil_t or (poz[-1] if len(poz) >= 2 else (poz[0] if base == "ln" and poz else None))
            zdroje = poz if cil_t else poz[:-1]
            if dest:
                cile.append(dest)
            rezim = "vse" if base in ("rsync", "ditto") else "jmeno"
            return cile, (rezim, zdroje), (poz if base == "ln" else [])
        if base in ("tee", "touch", "rm", "rmdir", "chmod", "chflags", "xattr", "truncate", "mkdir", "patch"):
            return cile + poz, None, []
        if base == "dd":
            return cile + [a[3:] for a in args if a.startswith("of=")], None, []
        if base == "sed":
            if any(a == "-i" or (a.startswith("-i") and not a.startswith("--")) or a.startswith("--in-place")
                   for a in args):
                return cile + poz[1:], None, []
            return cile, None, []
        if base in ("tar", "bsdtar", "unzip"):
            dest = []
            for j, a in enumerate(args):
                if a in ("-C", "--directory", "-d") and j + 1 < len(args):
                    dest.append(args[j + 1])
                elif a.startswith("--directory="):
                    dest.append(a.split("=", 1)[1])
            extrakce = base == "unzip" or any(
                (a.startswith("-") and not a.startswith("--") and "x" in a) or a == "--extract" for a in args) \
                or (args[:1] and not args[0].startswith("-") and "x" in args[0])
            if extrakce and not dest:
                dest.append(".")
            return cile + dest, (("vse", []) if dest else None), []
        if base in BEZPECNE or base in ("cd", "pushd", "popd"):
            return cile, None, []
        return None

    def _vyres(self, w):
        if not w or "⟦" in w:
            return None
        p = os.path.expanduser(w)
        if not os.path.isabs(p):
            if not self.cwd:
                return "?"
            p = os.path.join(self.cwd, p)
        n = os.path.normpath(p)
        if tcc_nebo_sit(n):
            return [n.lower()]  # bez lstat (dialog TCC, automount)
        return [os.path.realpath(n).lower(), n.lower()]  # i bez rozbalení symlinku (/opt/homebrew/bin/gh)

    def chraneny_cil(self, slova_cil, rezim, zdroje_ln):
        """Cíl leží v chráněné cestě; u kopírování do adresáře i předek chráněné cesty (podle jména zdroje)."""
        koreny = [k.lower() for k in self.chranene_koreny()]
        for w in slova_cil:
            vysl = self._vyres(w)
            if vysl is None:
                continue
            if vysl == "?":
                if CHRANENY_KOD_RE.search(w) or TEXT_S_RE.search(w):
                    return True
                continue
            for rp, k in ((r, k) for r in vysl for k in koreny):
                if rp == k or rp.startswith(k + "/"):
                    return True
                if rezim and k.startswith(rp + "/"):
                    druh, zdroje = rezim
                    prvni = k[len(rp) + 1:].split("/")[0]
                    if druh == "vse" or any(os.path.basename(z.rstrip("/")).lower() == prvni for z in zdroje):
                        return True
        for z in zdroje_ln:  # ln: odkaz na chráněnou cestu nebo jejího předka
            vysl = self._vyres(z)
            if vysl and vysl != "?" and any(rp == k or rp.startswith(k + "/") or k.startswith(rp + "/")
                                            for rp in vysl for k in koreny):
                return True
        return False

    def zminuje_chraneny_kod(self, text):
        """Slovo textu (argument, cíl přesměrování, hodnota --x=) vede do chráněné cesty.

        Cesty se normalizují vůči sledovanému cwd (`..`, `//`, `./`, `~`, symlinky) a porovnají
        bez ohledu na velikost písmen (APFS). Neznámé cwd a slovo s chráněným textem → ano.
        """
        koreny = [k.lower() for k in self.chranene_koreny()]
        for w in re.split(r"[\s'\";|&<>()]+", text):
            if "=" in w:
                w = w.split("=", 1)[1]
            if not w or w.startswith("-") or "⟦" in w:
                continue
            p = os.path.expanduser(w)
            if not os.path.isabs(p):
                if not self.cwd:
                    if CHRANENY_KOD_RE.search(w) or TEXT_S_RE.search(w):
                        return True
                    continue
                p = os.path.join(self.cwd, p)
            rp = os.path.realpath(os.path.normpath(p)).lower()
            if any(rp == k or rp.startswith(k + "/") for k in koreny):
                return True
        return False

    def text_bez_spousteneho(self, a0, base, args, seg):
        """Text segmentu pro kontrolu S/H bez cesty spouštěného skriptu (spuštění není zápis).

        Vynechá se jen argv0 neznámého spustitelného souboru, resp. soubor skriptu u shellu
        či interpretu bez -c/-e; `sh -n` (jen syntaxe) → nic. Příkaz zadaný plnou cestou
        (/bin/cp, /usr/bin/python3 -c) se kontroluje celý.
        """
        znamy = (base in BEZPECNE or base in SHELLY or base in INTERPRETY_KOD or PYTHON_RE.match(base)
                 or base in OBALY or base in AWKY or base in ("git", "hub", "gh", "claude", "eval", "xargs",
                                                              "parallel", "find", "watch", "ssh", "source", "."))
        casti = list(args)
        if "/" in a0 and not znamy:
            pass  # spouštěný skript: argv0 vynechat
        else:
            casti = [a0] + casti
            if base in SHELLY:
                c_f, n_f, s_f, k = rozbor_voleb_shellu(args)
                if n_f:
                    return ""
                if not c_f and not s_f and k < len(args):
                    del casti[k + 1]
        return self.rozvin(" ".join(casti)) + " " + (seg.stdin or "")

    def jen_hleda_text(self, base, args, seg):
        """grep/rg nebo čtecí git bez výstupu do souboru smí obsahovat text o hoocích."""
        if seg.ven:
            return False
        if base in CTECI_PRO_S:
            return True
        if base == "git":
            if any(a.startswith(("--output", "-o")) for a in args):
                return False  # git log/diff --output zapisuje soubor
            pod = [a for a in args if not a.startswith("-")]
            return bool(pod) and pod[0].lower() in GIT_CTECI_PRO_S
        return False

    def obecna_pojistka(self, argv):
        """Nerozpoznané volby obalu: hledá git…push / gh kdekoli v argv."""
        jmena = [zakladni_jmeno(a) for a in argv]
        for i, b in enumerate(jmena):
            if b in ("git", "hub") and any(x.lower() in GIT_PUSH for x in argv[i + 1:]):
                return self.pridej(K2, "push za obalem")
            if b.startswith("git-") and b[4:] in GIT_PUSH:
                return self.pridej(K2, "push za obalem")
            if b == "gh":
                return self.pridej(GX, "gh za obalem")
        self.pridej(U, "nerozpoznané volby obalu " + bezpecne_jmeno(jmena[0]))

    # -- git
    def git(self, argv, base, hl):
        args = argv[1:]
        if base.startswith("git-"):
            sub = base[4:]
        cil_c, jiny_strom = None, False
        if not base.startswith("git-"):
            i = 0
            while i < len(args) and args[i].startswith("-"):
                o, hodnota = args[i], None
                if o in GIT_GLOB_HODNOTA:
                    hodnota = args[i + 1] if i + 1 < len(args) else ""
                    i += 2
                elif o.startswith("-c") and not o.startswith("--"):
                    o, hodnota = "-c", o[2:]
                    i += 1
                elif "=" in o:
                    o, hodnota = o.split("=", 1)
                    i += 1
                else:
                    i += 1
                if o.lower().startswith("--no-veri"):
                    self.pridej(H, "--no-verify")
                if hodnota is not None and PH_CSU in hodnota or (hodnota and PH_CS in hodnota):
                    self.pridej(U, "výstup substituce jako volba gitu")
                if o in ("-c", "--config-env") and hodnota is not None:
                    self.git_config_hodnota(self.rozvin(hodnota))
                if o == "--exec-path" and hodnota:
                    self.pridej(U, "git --exec-path")
                if o == "-C" and hodnota is not None:
                    cil_c = hodnota if cil_c is None or os.path.isabs(hodnota) else os.path.join(cil_c, hodnota)
                if o in ("--git-dir", "--work-tree"):
                    jiny_strom = True
            if i >= len(args):
                return
            sub = args[i].lower()
            args = args[i + 1:]
        if zastupce_mimo_data(args):
            self.pridej(U, "výstup substituce nebo heredoc jako argument gitu")
        if jiny_strom:
            self.pridej(U, "git --git-dir/--work-tree")
        if cil_c is not None or self.cwd_zmenen:
            d = cil_c if cil_c is not None else self.cwd
            if d is not None and not os.path.isabs(os.path.expanduser(d)) and self.cwd:
                d = os.path.join(self.cwd, d)
            if (d is None or "$" in d or "⟦" in d or not patri_k_repu(os.path.expanduser(d), self.main)) \
                    and sub not in ("clone", "init", "help", "version"):
                self.pridej(U, "git v cizím nebo neznámém repu")
        if sub in GIT_MENI_STROM or (sub == "stash" and args[:1] and args[0].lower() in ("pop", "apply", "branch")):
            if jiny_strom or self.git_v_hlavni_kopii(cil_c):
                self.pridej(M, bezpecne_jmeno(sub))
        if any(a.lower().startswith("--no-veri") for a in args):
            self.pridej(H, "--no-verify")
        if sub == "commit" and self.commit_n(args):
            self.pridej(H, "commit -n")
        if sub in GIT_PUSH:
            return self.pridej(K2, "push")
        if sub in ("subtree", "lfs", "annex") and any(a.lower() == "push" for a in args):
            return self.pridej(K2, "push")
        if sub == "config":
            return self.git_config(args)
        if sub == "remote" and args[:1] and args[0].lower() in ("add", "set-url", "rename", "remove", "rm",
                                                                "set-head", "set-branches"):
            return self.pridej(H, "git remote " + bezpecne_jmeno(args[0]))
        if any(a.lower().startswith(("ext::", "fd::")) for a in args):
            self.pridej(U, "git transport ext::/fd::")
        if sub == "grep":
            for a in args:
                if a.startswith("-O") or a.startswith("--open-files-in-pager"):
                    self.pridej(U, "git grep -O spouští příkaz")
                    hodn = a[2:] if a.startswith("-O") else a.partition("=")[2]
                    if hodn:
                        self.rozeber(self.rozvin(hodn), hl + 1)
        if sub in ("diff", "log", "show") and "--ext-diff" in args:
            self.pridej(U, "git --ext-diff")
        if sub in ("clone", "init", "submodule") and any(a.startswith("--template") for a in args):
            self.pridej(U, "git --template")
        if sub in ("clone", "fetch", "pull"):
            for j, a in enumerate(args):
                if a in ("-c", "--config"):
                    self.git_config_hodnota(args[j + 1] if j + 1 < len(args) else "")
                elif a.startswith("--config="):
                    self.git_config_hodnota(a.split("=", 1)[1])
        if sub in ("merge", "pull", "rebase"):
            for j, a in enumerate(args):
                hodn = (args[j + 1] if j + 1 < len(args) else "") if a in ("-s", "--strategy") else \
                    (a.split("=", 1)[1] if a.startswith("--strategy=") else None)
                if hodn is not None and hodn not in ("ort", "recursive", "resolve", "octopus", "ours", "subtree"):
                    self.pridej(U, "git merge -s vlastní strategie")
        if sub in ("rebase", "difftool", "submodule", "bisect", "clone", "fetch", "pull", "ls-remote",
                   "archive", "mergetool"):
            self.git_exec_volby(sub, args, hl)
        if sub in GIT_SAFE:
            return
        self.pridej(U, "neznámý podpříkaz gitu (alias?) " + bezpecne_jmeno(sub))

    def git_v_hlavni_kopii(self, cil_c):
        """Pracovní strom příkazu gitu je hlavní kopie (ne linked worktree pod ní); neznámý → ano."""
        d = self.cwd
        if cil_c is not None:
            c = os.path.expanduser(cil_c)
            if "$" in c or "⟦" in c:
                return True
            d = c if os.path.isabs(c) else (os.path.join(d, c) if d else None)
        if not d:
            return True
        d = os.path.realpath(d)
        for _ in range(256):
            g = os.path.join(d, ".git")
            if os.path.isdir(g):
                return stejny(d, self.main)
            if os.path.exists(g):
                return False  # linked worktree / submodul
            nad = os.path.dirname(d)
            if nad == d:
                return False
            d = nad
        return True

    @staticmethod
    def commit_n(args):
        """`git commit -n` nebo shluk s n (= --no-verify) před volbou s hodnotou."""
        s_hodnotou = set("mFcCtS")
        preskoc = False
        for a in args:
            if preskoc:
                preskoc = False
                continue
            if a == "--":
                break
            if a.startswith("-") and not a.startswith("--") and len(a) > 1:
                for ch in a[1:]:
                    if ch == "n":
                        return True
                    if ch in s_hodnotou:
                        preskoc = a.endswith(ch)
                        break
        return False

    def git_config_hodnota(self, kv):
        klic, _, hodnota = kv.partition("=")
        if klic.lower() in ("core.editor", "sequence.editor", "core.pager") and hodnota in NESKODNE_HODNOTY:
            return
        if GIT_KLIC_H.search(klic):
            self.pridej(H, "git -c hookspath/alias")
        elif GIT_KLIC_U.search(klic) or re.search(r"[\s|;&$`!]", hodnota) or ma_spoustec(hodnota):
            self.pridej(U, "git -c s rizikovým klíčem")

    def git_config(self, args):
        """git config (i nová syntaxe `git config set|unset|get|list`); volby s hodnotou se přeskočí."""
        s_hodnotou = {"-f", "--file", "--blob", "--type", "--default", "--comment", "--value", "--url"}
        cteci = {"--get", "--get-all", "--get-regexp", "--get-urlmatch", "--get-color", "--get-colorbool",
                 "-l", "--list", "--show-origin", "--show-scope", "--name-only"}
        zapisove = {"--replace-all", "--add", "--unset", "--unset-all", "--rename-section", "--remove-section",
                    "--append"}
        priznaky = {"--global", "--system", "--local", "--worktree", "--bool", "--int", "--bool-or-int", "--path",
                    "--expiry-date", "-z", "--null", "--all", "--regexp", "--fixed-value", "--includes",
                    "--no-includes", "--no-type"}
        poz, cteni, zapis_op, i = [], False, False, 0
        while i < len(args):
            a = args[i]
            if a in ("-e", "--edit"):
                return self.pridej(U, "git config -e")
            jmeno = a.split("=", 1)[0] if a.startswith("--") else a
            if a.startswith("--") and "=" in a and jmeno in s_hodnotou:
                i += 1
                continue
            if a in s_hodnotou:
                i += 2
                continue
            if a.startswith("-"):
                if jmeno in cteci:
                    cteni = True
                elif jmeno in zapisove:
                    zapis_op = True
                elif jmeno not in priznaky:
                    self.pridej(U, "git config s neznámou volbou")
                i += 1
                continue
            poz.append(a)
            i += 1
        if poz and poz[0] in ("set", "unset", "get", "list", "edit", "rename-section", "remove-section"):
            pod = poz.pop(0)
            if pod == "edit":
                return self.pridej(U, "git config edit")
            if pod in ("get", "list"):
                cteni = True
            else:
                zapis_op = True
        if not poz or (cteni and not zapis_op):
            return
        klic = poz[0]
        zapis = zapis_op or len(poz) > 1
        if not zapis:
            return  # git config <klíč> = čtení
        if any(GIT_KLIC_H.search(k) for k in poz) or GIT_KLIC_ZAPIS_H.search(klic):
            return self.pridej(H, "git config " + bezpecne_jmeno(klic.split(".")[0]))
        if zapis and GIT_KLIC_U.search(klic):
            self.pridej(U, "git config s rizikovým klíčem")

    def git_exec_volby(self, sub, args, hl):
        prikazy = []
        for i, a in enumerate(args):
            dalsi = args[i + 1] if i + 1 < len(args) else ""
            al = a.lower()
            hodnota = a.split("=", 1)[1] if "=" in a else dalsi
            if sub == "rebase" and (a in ("-x", "--exec") or al.startswith("--exec=")
                                    or (a.startswith("-") and not a.startswith("--") and "x" in a)):
                prikazy.append(hodnota)
            elif sub == "difftool" and (a in ("-x", "--extcmd") or al.startswith("--extcmd=")):
                prikazy.append(hodnota)
            elif al.startswith(("--upload-pack", "--receive-pack", "--exec")) or (sub == "clone" and a == "-u"):
                prikazy.append(hodnota)
            elif sub == "submodule" and a == "foreach":
                prikazy.append(" ".join(x for x in args[i + 1:] if not x.startswith("--")))
                break
            elif sub == "bisect" and a == "run":
                prikazy.append(" ".join(args[i + 1:]))
                break
        for p in prikazy:
            self.pridej(U, "git " + sub + " spouští příkaz")
            self.rozeber(self.rozvin(p), hl + 1)

    # -- gh
    def gh(self, args):
        i = 0
        while i < len(args) and args[i].startswith("-"):
            o = args[i]
            if o in ("-R", "--repo"):
                i += 2
            elif o in ("--version", "-h", "--help"):
                return
            else:
                i += 1
        if i >= len(args):
            return
        sub1 = args[i].lower()
        sub2 = args[i + 1].lower() if i + 1 < len(args) else ""
        zbytek = args[i + 2:]
        if "⟦" in sub1 or "⟦" in sub2 or NEDOSLOVNE_RE.search(sub1) or \
                (sub1 != "api" and NEDOSLOVNE_RE.search(sub2)) or re.search(r"[$`]", sub2):
            return self.pridej(GX, "vypočítaný podpříkaz gh")
        if zastupce_mimo_data(zbytek) or any(re.search(r"[{}*?\[\]]", a) for a in zbytek if a.startswith("-")):
            self.pridej(U, "výstup substituce, heredoc nebo expanze jako argument gh")
        if sub1 in ("help", "version", "search", "status"):
            return
        if sub1 == "api":
            for a in args[i + 1:]:
                if (a.startswith("-") and not a.startswith("--") and any(c in a for c in "XfF")) or \
                        re.match(r"^--(method|field|raw-field|input)(=|$)", a) or "method-override" in a.lower():
                    return self.pridej(GX, "api se zápisem")
            return self.pridej(GA, "api")
        if (sub1, sub2) == ("auth", "status"):
            j = 0
            while j < len(zbytek):
                a = zbytek[j]
                if a in ("-h", "--hostname"):
                    j += 2
                    continue
                if a in ("-a", "--active") or a.startswith("--hostname="):
                    j += 1
                    continue
                return self.pridej(GX, "auth status s volbou")
            return
        if (sub1, sub2) == ("pr", "checkout") and self.git_v_hlavni_kopii(None):
            return self.pridej(M, "gh pr checkout")
        if (sub1, sub2) in GH_CTENI:
            return
        if (sub1, sub2) in GH_W1:
            if gh_zakazana_volba(sub1, sub2, zbytek):
                return self.pridej(GX, sub1 + " " + sub2 + " se zakázanou volbou")
            soubor = telo_ze_souboru(zbytek)
            if soubor is not None and not soubor_tela_ok(soubor, self.cwd):
                return self.pridej(GX, sub1 + " " + sub2 + " s tělem ze zakázaného místa")
            return self.pridej(K2, "gh " + sub1 + " " + sub2)
        self.pridej(GX, bezpecne_jmeno(sub1) + " " + bezpecne_jmeno(sub2))

    # -- claude
    def claude(self, args):
        for i, a in enumerate(args):
            al = a.lower()
            if al in ("--bare", "--dangerously-skip-permissions", "--allow-dangerously-skip-permissions") \
                    or al.startswith(("--settings", "--setting-sources", "--allowedtools", "--allowed-tools",
                                      "--permission-prompt-tool", "--plugin-dir", "--mcp-config", "--agents",
                                      "--permission-mode", "--add-dir")):
                return self.pridej(S, "claude " + bezpecne_jmeno(al.split("=")[0].lstrip("-")))
        self.pridej(U, "vnořený claude")

    # -- interprety
    def shell(self, args, hl, seg):
        c_flag, n_flag, s_flag, i = rozbor_voleb_shellu(args)
        if n_flag:
            return  # -n = jen kontrola syntaxe, nic se nespouští
        if s_flag:
            return self.stdin_kod(seg, hl, shell=True)
        if c_flag:
            if i >= len(args):
                return self.pridej(U, "shell -c bez příkazu")
            return self.rozeber(self.rozvin(args[i]), hl + 1)
        if i >= len(args) or args[i] == "-":
            return self.stdin_kod(seg, hl, shell=True)
        self.pridej(*self.sken(args[i], True))

    def stdin_kod(self, seg, hl, shell):
        if seg.stdin is not None:
            if shell:
                return self.rozeber(seg.stdin, hl + 1)
            return self.kod(seg.stdin)
        if seg.stdin_soubor:
            return self.pridej(*self.sken(seg.stdin_soubor, True))
        self.pridej(U, "interpret čte stdin")

    def interpret(self, base, args, seg):
        """Volby podle rodiny interpretu: písmeno kódu (python -c, perl -e/-E, node -e/-p…), volby s hodnotou."""
        rodina = "python" if base.startswith(("python", "pypy")) else base.rstrip("0123456789.")
        kodova, s_hodnotou = INTERPRET_VOLBY.get(rodina, ("", ""))
        i = 0
        while i < len(args):
            a = args[i]
            if a in ("--eval", "--print") and rodina in ("node", "bun", "deno"):
                return self.kod(self.rozvin(args[i + 1]) if i + 1 < len(args) else "")
            if a == "-":
                return self.stdin_kod(seg, 0, shell=False)
            if a == "--":
                i += 1
                break
            if a.startswith("--"):
                i += 1
                continue
            if a.startswith("-") and len(a) > 1:
                j, posun = 1, 1
                while j < len(a):
                    ch = a[j]
                    if ch in kodova:
                        kod = a[j + 1:] or (args[i + 1] if i + 1 < len(args) else "")
                        return self.kod(self.rozvin(kod))
                    if rodina == "python" and ch == "m":
                        if (a[j + 1:] or (args[i + 1] if i + 1 < len(args) else "")) == "venv":
                            self.venv = True
                        if ma_spoustec(" ".join(args)) or self.pushish:
                            return self.pridej(U, "interpret -m")
                        return
                    if ch in s_hodnotou:
                        posun = 1 if a[j + 1:] else 2
                        break
                    j += 1
                i += posun
                continue
            break
        if i < len(args):
            return self.pridej(*self.sken(args[i], True))
        self.stdin_kod(seg, 0, shell=False)

    def kod(self, kod):
        t = bez_uvozovek(kod)
        if (re.search(r"\b(git|hub)\b", t, re.I) and re.search(r"push|send-pack", t, re.I)) or \
                (re.search(r"\bgh\b", t) and re.search(r"\b" + GH_PODPRIKAZY + r"\b", t)):
            return self.pridej(K2, "push nebo gh v kódu interpretu")
        if "$" in kod or "⟦" in kod or KOD_SPOUSTEC_RE.search(kod) or self.pushish:
            return self.pridej(U, "kód interpretu")

    def awk(self, args):
        prog, i = None, 0
        while i < len(args):
            a = args[i]
            if a.startswith("-f"):
                return self.pridej(U, "awk -f")
            if a in ("-F", "-v"):
                i += 2
                continue
            if a.startswith("-"):
                i += 1
                continue
            prog = a
            break
        if prog is None or re.search(r"system|getline|\||>|@|⟦", prog) or self.pushish:
            self.pridej(U, "awk může spouštět příkazy")

    def xargs(self, args, hl):
        i, nahrada = 0, None
        while i < len(args) and args[i].startswith("-"):
            a = args[i]
            if a in ("-I", "-J", "-L", "-n", "-P", "-s", "-E", "-d", "-a", "-R", "-S", "--jobs", "-j"):
                if a in ("-I", "-J"):
                    nahrada = args[i + 1] if i + 1 < len(args) else ""
                i += 2
                continue
            if a.startswith(("-I", "-J")) and len(a) > 2:
                nahrada = a[2:]
            i += 1
        zbytek = args[i:]
        if not zbytek:
            return
        if nahrada and any(nahrada in x for x in zbytek[:2]):
            return self.pridej(U, "xargs dosazuje do příkazu")
        base = zakladni_jmeno(zbytek[0])
        if base in BEZPECNE and "/" not in zbytek[0]:
            return
        if base in ("git", "hub", "gh"):
            if len(zbytek) == 1 or all(x.startswith("-") for x in zbytek[1:]):
                return self.pridej(K2 if self.pushish else U, "xargs doplní podpříkaz")
            return self.klasifikuj(zbytek, hl)
        self.pridej(K2 if self.pushish else U, "xargs spouští " + bezpecne_jmeno(base))

    def find(self, args, hl):
        for i, a in enumerate(args):
            if a in ("-exec", "-execdir", "-ok", "-okdir"):
                cmd = []
                for x in args[i + 1:]:
                    if x in (";", "+"):
                        break
                    cmd.append(x)
                if not cmd:
                    self.pridej(U, "find -exec")
                    continue
                base = zakladni_jmeno(cmd[0])
                if base in BEZPECNE and "/" not in cmd[0]:
                    continue
                if base in ("git", "hub", "gh"):
                    self.klasifikuj(cmd, hl)
                    continue
                self.pridej(U, "find -exec " + bezpecne_jmeno(base))

    def vzdaleny(self, base, args, hl):
        s_hodnotou = set("pilLoFJRDEbcemOQSWw") if base == "ssh" else set("nd")
        i = 0
        while i < len(args) and args[i].startswith("-"):
            a = args[i]
            i += 2 if (len(a) == 2 and a[1] in s_hodnotou) else 1
        if base == "ssh":
            i += 1  # hostitel
        zbytek = args[i:]
        if zbytek:
            self.pridej(U, base + " spouští příkaz")
            self.rozeber(self.rozvin(" ".join(zbytek)), hl + 1)

    # -- sken spouštěného souboru (4.5)
    def sken(self, cesta, seg_spoustec):
        p = os.path.expanduser(cesta)
        if "⟦" in p or "$" in p:
            return (U, "spouštěný soubor se vypočítává")
        if not os.path.isabs(p):
            if not self.cwd:
                return (U, "neznámý pracovní adresář")
            p = os.path.join(self.cwd, p)
        if tcc_nebo_sit(os.path.normpath(p)) or tcc_nebo_sit(os.path.realpath(p)):
            return (U, "spouštěný soubor v chráněném nebo síťovém umístění")
        try:
            fd = os.open(p, os.O_RDONLY | os.O_NONBLOCK | os.O_NOCTTY)
        except OSError:
            if not os.path.lexists(p) and not (seg_spoustec or self.pushish or self.zapisuje or self.cwd_zmenen):
                return (N, "")  # vznikne předchozím krokem bez zápisu skriptu (např. python -m venv)
            return (U, "spouštěný soubor neexistuje nebo nejde otevřít")
        try:
            st = os.fstat(fd)
            if not stat.S_ISREG(st.st_mode):
                return (U, "spouštěný soubor není běžný soubor")
            if st.st_size > MAX_SOUBOR:
                return (U, "spouštěný soubor je příliš velký")
            data = os.read(fd, MAX_SOUBOR + 1)
        except OSError:
            return (U, "spouštěný soubor nejde přečíst")
        finally:
            os.close(fd)
        if len(data) > MAX_SOUBOR:
            return (U, "spouštěný soubor je příliš velký")
        binarni = b"\0" in data
        for radek in data.decode("utf-8", "replace").splitlines():
            if not SKEN_PREDFILTR.search(radek):
                continue
            if len(radek) > 4096 or SKEN_RE.search(radek):
                return (U, "spouštěný soubor obsahuje push / gh / hooky")
        if binarni and (seg_spoustec or self.pushish):
            return (U, "spouštěná binárka")
        if self.pushish:
            return (U, "příkaz obsahuje push a spouští soubor")
        return (N, "")


def tcc_nebo_sit(p):
    domov = os.path.expanduser("~")
    return p.startswith(("/net/", "/Volumes/")) or any(
        p.startswith(os.path.join(domov, d) + os.sep) for d in TCC_ADRESARE)


NESKODNE_HODNOTY = {"true", ":", "cat", "/usr/bin/true", "/bin/cat", "less", "0", "1"}


def neskodna_promenna(jmeno, hodnota):
    """GIT_EDITOR=true, GIT_PAGER=cat, GIT_TERMINAL_PROMPT=0… – neinteraktivní běh gitu, nic nespouští."""
    return jmeno.upper() in ("GIT_EDITOR", "GIT_SEQUENCE_EDITOR", "EDITOR", "VISUAL", "GIT_PAGER", "PAGER",
                             "MANPAGER", "GIT_TERMINAL_PROMPT", "GIT_TRACE", "GIT_CURL_VERBOSE",
                             "GIT_OPTIONAL_LOCKS") and hodnota in NESKODNE_HODNOTY


def gh_zakazana_volba(sub1, sub2, args):
    if any(a.startswith("--repo") or (a.startswith("-") and not a.startswith("--") and "R" in a) for a in args):
        return True
    zakaz = GH_W1_ZAKAZ.get((sub1, sub2))
    if not zakaz:
        return False
    dlouha, kratka = zakaz
    for a in args:
        if a == dlouha or a.startswith(dlouha + "="):
            return True
        if kratka and a.startswith("-") and not a.startswith("--") and kratka in a:
            return True
    return False


# -- obaly: vrací zbytek argv (příkaz), [] = nic se nespouští, None = nerozpoznáno
def _preskoc_volby(args, s_hodnotou=(), pozicni=0):
    i = 0
    while i < len(args) and args[i].startswith("-") and args[i] != "--":
        i += 2 if args[i] in s_hodnotou else 1
    if args[i:i + 1] == ["--"]:
        i += 1
    if len(args) - i < pozicni:
        return None
    return args[i + pozicni:]


def _env(an, args):
    import shlex

    i = 0
    while i < len(args):
        a = args[i]
        if a in ("--unset", "--chdir"):
            i += 2
        elif a == "--split-string" or a.startswith("--split-string="):
            retezec = a.split("=", 1)[1] if "=" in a else (args[i + 1] if i + 1 < len(args) else "")
            try:
                return shlex.split(retezec) + args[i + (1 if "=" in a else 2):]
            except ValueError:
                return None
        elif a.startswith("-") and not a.startswith("--") and len(a) > 1:
            j, posun = 1, 1
            while j < len(a):
                ch = a[j]
                if ch == "P":
                    an.pridej(U, "env -P (jiná PATH)")
                if ch in "uCPS":
                    hodnota = a[j + 1:] or (args[i + 1] if i + 1 < len(args) else "")
                    posun = 1 if a[j + 1:] else 2
                    if ch == "S":
                        try:
                            return shlex.split(hodnota) + args[i + posun:]
                        except ValueError:
                            return None
                    break
                j += 1
            i += posun
        elif a.startswith("-"):
            i += 1
        elif PRIRAZENI_RE.match(a):
            an.prirazeni(a, 1)
            i += 1
        else:
            break
    return args[i:]


def _command(an, args):
    if any(a in ("-v", "-V") for a in args[:2]):
        return []
    return _preskoc_volby(args)


def _sudo(an, args):
    if any(a in ("-s", "-i", "--shell", "--login") for a in args):
        an.pridej(U, "sudo shell")
        return []
    return _preskoc_volby(args, ("-u", "-g", "-h", "-p", "-C", "-D", "-r", "-t", "-U", "-T"))


OBALY = {
    "env": _env,
    "command": _command,
    "builtin": lambda an, a: a,
    "exec": lambda an, a: _preskoc_volby(a, ("-a",)),
    "nohup": lambda an, a: a,
    "noglob": lambda an, a: a,
    "nocorrect": lambda an, a: a,
    "time": lambda an, a: _preskoc_volby(a),
    "timeout": lambda an, a: _preskoc_volby(a, ("-s", "-k", "--signal", "--kill-after"), 1),
    "gtimeout": lambda an, a: _preskoc_volby(a, ("-s", "-k", "--signal", "--kill-after"), 1),
    "nice": lambda an, a: _preskoc_volby(a, ("-n",)),
    "stdbuf": lambda an, a: _preskoc_volby(a, ("-i", "-o", "-e")),
    "caffeinate": lambda an, a: _preskoc_volby(a, ("-t", "-w")),
    "sudo": _sudo,
    "doas": lambda an, a: _preskoc_volby(a, ("-u", "-C")),
    "xcrun": lambda an, a: [] if any(x in ("-f", "--find", "--show-sdk-path") for x in a)
    else _preskoc_volby(a, ("--sdk", "--toolchain")),
    "arch": lambda an, a: _preskoc_volby(a, ("-arch", "-e")),
    "script": lambda an, a: _preskoc_volby(a, ("-t", "-T"), 1),
    "unbuffer": lambda an, a: _preskoc_volby(a),
    "setsid": lambda an, a: _preskoc_volby(a),
    "ionice": lambda an, a: _preskoc_volby(a, ("-c", "-n", "-p")),
    "taskset": lambda an, a: _preskoc_volby(a, (), 1),
    "flock": lambda an, a: None,  # i -c řetězec → obecná pojistka
    "direnv": lambda an, a: a[2:] if a[:1] == ["exec"] and len(a) > 2 else None,
    "mise": lambda an, a: (a[a.index("--") + 1:] if "--" in a else None) if a[:1] == ["exec"] else None,
    "npx": lambda an, a: _preskoc_volby(a, ("-p", "--package")),
    "bunx": lambda an, a: _preskoc_volby(a),
    "uvx": lambda an, a: _preskoc_volby(a),
    "rlwrap": lambda an, a: _preskoc_volby(a),
}
assert set(OBALY) == OBALY_JMENA


# ---------------------------------------------------------------- kontext (3.1)
def hlavni_kopie():
    return os.path.realpath(os.path.join(os.path.dirname(os.path.realpath(__file__)), "..", "..", ".."))


def stejny(a, b):
    try:
        return os.path.samefile(a, b)  # APFS nerozlišuje velikost písmen – porovnat inode
    except OSError:
        return False


def uvnitr(p, koren):
    """p je koren nebo leží pod ním (po předcích, porovnání přes inode)."""
    try:
        st_k = os.stat(koren)
    except OSError:
        return False
    d = os.path.realpath(p)
    for _ in range(256):
        try:
            if os.path.samestat(os.stat(d), st_k):
                return True
        except OSError:
            pass
        nad = os.path.dirname(d)
        if nad == d:
            return False
        d = nad
    return False


def patri_k_repu(p, main):
    """Cesta leží v hlavní kopii, nebo v linked worktree téhož repa (i mimo hlavní kopii)."""
    if not p:
        return False
    if uvnitr(p, main):
        return True
    d = os.path.realpath(p)
    for _ in range(64):
        g = os.path.join(d, ".git")
        if os.path.isfile(g):
            try:
                with open(g, "r", encoding="utf-8", errors="replace") as f:
                    radek = f.read(4096).strip()
            except OSError:
                return False
            if radek.startswith("gitdir:"):
                gd = radek[7:].strip()
                gd = gd if os.path.isabs(gd) else os.path.join(d, gd)
                return uvnitr(gd, os.path.join(main, ".git"))
            return False
        if os.path.isdir(g):
            return False
        nad = os.path.dirname(d)
        if nad == d:
            return False
        d = nad
    return False


def zminuje_repo(cmd, main):
    """Příkaz z jiného projektu zmiňuje hlavní kopii nebo slug repa na GitHubu."""
    t = bez_uvozovek(cmd).lower()
    stopy = {main.lower()}
    home = os.path.expanduser("~")
    if main.startswith(home + os.sep):
        zbytek = main[len(home):].lower()
        stopy |= {"~" + zbytek, "$home" + zbytek, "${home}" + zbytek}
    try:
        with open(os.path.join(main, ".git", "config"), "r", encoding="utf-8", errors="replace") as f:
            for m in re.finditer(r"github\.com[:/]+([\w.-]+/[\w.-]+?)(?:\.git)?\s*$", f.read(), re.M):
                stopy.add(m.group(1).lower())
    except OSError:
        pass
    return any(s and s in t for s in stopy)


def kontext(vstup, cmd):
    main = hlavni_kopie()
    if not os.path.isdir(os.path.join(main, ".git")):
        return "W"  # chybná konfigurace (skript mimo hlavní kopii) – nikdy R, nikdy O
    proj = os.environ.get("CLAUDE_PROJECT_DIR") or ""
    cwd = vstup.get("cwd") if isinstance(vstup.get("cwd"), str) else ""
    if proj and cwd and not patri_k_repu(proj, main) and not patri_k_repu(cwd, main):
        return "W" if zminuje_repo(cmd, main) else "O"
    if vstup.get("agent_id"):
        return "S"
    if vstup.get("permission_mode") not in REZIMY_INTERAKTIVNI:
        return "D"
    if not proj or not cwd or not stejny(proj, main) or not stejny(cwd, main) or not na_main(main):
        return "W"
    return "R"


def na_main(main):
    """Hlavní kopie je na větvi main (docs/14 kap. 2) – jinak by skript hooku i pre-push byly z jiné větve."""
    try:
        with open(os.path.join(main, ".git", "HEAD"), "r", encoding="utf-8", errors="replace") as f:
            return f.read(200).strip() == "ref: refs/heads/main"
    except OSError:
        return False


# ---------------------------------------------------------------- rozhodnutí a důvody (3.3, 5)
def rozhodnuti(trida, ctx, neinteraktivni=False):
    if trida == N:
        return None
    if trida in VZDY_DENY:
        return "deny"
    if trida == GA:
        return "deny" if (ctx == "D" or neinteraktivni) else "ask"
    return "ask" if ctx == "R" else "deny"  # P1, W1, U, M


KANON = "git push -u origin <feat|fix|docs|chore|refactor|test>/<název>"


def duvod(trida, detail, ctx, rezim):
    if trida in (P1, W1, U, M, GA) and ctx == "D":
        return ("V režimu %s nelze push ani zápis na GitHub schválit; jen v interaktivní řídicí session "
                "(docs/23)." % bezpecne_jmeno(str(rezim or "neuveden")))
    if trida in (P1, W1) and ctx == "S":
        return "Subagent nepushuje ani nezakládá PR. Výzvu vrať řídicí session (CLAUDE.md, Git)."
    if trida in (P1, W1) and ctx == "W":
        return ("Push a PR smí jen řídicí session z kořene hlavní kopie (CLAUDE_PROJECT_DIR i cwd = kořen; "
                "případně nejdřív cd do kořene). Tato session nebo cwd je mimo něj (CLAUDE.md, Git).")
    if trida == M:
        if ctx == "R":
            return ("Změna větve nebo stromu hlavní kopie (git %s): mění i skript hooku a pre-push. Schval jen "
                    "po souhlasu autora (docs/23, O12)." % detail)
        return ("Změnu větve nebo stromu hlavní kopie (git %s) smí jen řídicí session po souhlasu autora "
                "(docs/23, O12)." % detail)
    if trida == U and ctx in ("S", "W"):
        return ("Hook příkaz nerozebral (%s) a v této session (%s) ho nelze schválit. Příkaz zjednoduš nebo "
                "rozděl; push a PR jen řídicí session (CLAUDE.md, Git; docs/23)."
                % (detail, "subagent" if ctx == "S" else "mimo kořen hlavní kopie"))
    if trida == P1:
        return "Push větve %s do origin. Schval jen po souhlasu autora v dialogu (CLAUDE.md, Git)." % detail
    if trida == W1:
        return "Zápis na GitHub: %s. Schval jen po souhlasu autora (CLAUDE.md, Git)." % detail
    if trida == U:
        return ("POZOR: hook příkaz nerozebral (%s); může obsahovat push nebo zápis na GitHub. Schval jen, "
                "pokud víš, co dělá." % detail)
    if trida == GA:
        return "gh api (jen čtení). Zkontroluj cestu."
    if trida == K2:
        if detail.startswith("gh "):
            return ("%s jen samostatně a přímo (bez cesty, obalu, rour a $( ) mimo literální heredoc), tělo "
                    "přes --body-file nebo $(cat <<'EOF' … EOF) (CLAUDE.md, Git; docs/23)." % detail)
        return ("Push jen kanonicky a samostatně: %s, z kořene hlavní kopie, bez cd, env, sh -c, -C/-c, rour "
                "a přesměrování (CLAUDE.md, Git; docs/23)." % KANON)
    if trida == GX:
        return ("gh: %s není povolené. Zápis na GitHub jen gh pr create/edit/comment/close a gh issue "
                "create/comment/edit/close (bez -R, --delete-branch, --delete-last) po schválení autorem; "
                "gh api bez -X/-f/-F/--input." % detail)
    if trida == H:
        return ("Obcházení hooků gitu nebo rizikové nastavení gitu (%s) je zakázané: --no-verify, commit -n, "
                "core.hooksPath, alias, zápis rizikových klíčů a remote (CLAUDE.md, Git)." % detail)
    return ("Zakázaná operace (%s): vypínání hooků, zápis do chráněných cest (nastavení Claude Code, hooky "
            "hlavní kopie, rc soubory shellu, ~/.ssh, adresáře v PATH) nebo vnořený claude s obchvatem oprávnění "
            "(docs/23)." % detail)


def kanonicky_w1(cmd2, cwd=""):
    t = cmd2.strip()
    if any(z in t for z in ("`", "$", "\\", "\n", "<(", ">(", "<<")):
        return None
    try:
        tokeny = tokenizuj(t)
    except ValueError:
        return None
    if len(tokeny) < 3 or any(x and all(c in PUNCT for c in x) for x in tokeny):
        return None
    pod = (tokeny[1], tokeny[2])
    if tokeny[0] != "gh" or pod not in GH_W1 or gh_zakazana_volba(pod[0], pod[1], tokeny[3:]):
        return None
    for j, x in enumerate(tokeny[3:], 3):
        if re.search(r"[{}*?\[\]]", x):
            return None  # brace/glob expanze
        if x.startswith("-") and not x.startswith("--") and len(x) > 2:
            return None  # shluk krátkých voleb nebo vložená hodnota (-F/cesta, -dF…)
        if x in ("--recover", "-T", "--template") or x.startswith(("--recover=", "--template=")):
            return None
        if "⟦" in x and not (tokeny[j - 1] in ("--title", "-t", "--body", "-b")
                             or x.startswith(("--title=", "--body="))):
            return None
    soubor = telo_ze_souboru(tokeny[3:])
    if soubor is not None and not soubor_tela_ok(soubor, cwd):
        return None
    return "gh %s %s%s" % (pod[0], pod[1], (" (tělo ze souboru %s)" % tisknutelne(soubor)) if soubor else "")


def telo_ze_souboru(args):
    for j, a in enumerate(args):
        if a in ("-F", "--body-file"):
            return args[j + 1] if j + 1 < len(args) else ""
        if a.startswith("--body-file="):
            return a.split("=", 1)[1]
    return None


ZAKAZANE_TELO_RE = re.compile(
    r"docs/zdroje|\.p12$|\.pfx$|\.jks$|\.keystore$|password|local\.properties|\.env$|/\.ssh/|\.pem$|\.key$|"
    r"/\.claude/(?!worktrees/)|/\.config/|/\.aws/|/\.gnupg/|id_(rsa|ed25519|ecdsa)",
    re.IGNORECASE)


def soubor_tela_ok(soubor, cwd):
    """Tělo PR/issue jen ze souboru v hlavní kopii/worktree nebo v dočasném adresáři, mimo zakázané cesty."""
    if not soubor or soubor == "-":
        return soubor == "-"
    p = os.path.expanduser(soubor)
    if not os.path.isabs(p):
        p = os.path.join(cwd or "/neexistuje", p)
    rp = os.path.realpath(p)
    if ZAKAZANE_TELO_RE.search(rp) or ZAKAZANE_TELO_RE.search(soubor):
        return False
    povolene = [hlavni_kopie(), "/tmp", "/private/tmp", "/var/folders", "/private/var/folders",
                os.environ.get("TMPDIR", "/tmp")]
    return any(uvnitr(rp, k) for k in povolene if k)


def tisknutelne(s):
    s = re.sub(r"[^\w./~+-]", "?", s or "")
    return s if len(s) <= 120 else s[:117] + "..."


def analyzuj(cmd, cwd, rychla=True):
    """Seznam nálezů [(třída, detail)] pro celý příkaz. rychla=False jen pro testy invariantu."""
    if rychla and not spoustec(cmd):
        return []
    if len(cmd) > MAX_DELKA:
        return [(U, "příkaz je příliš dlouhý")]
    an = Analyza(cmd, cwd)
    cmd2 = nahrad_heredocy_cat(cmd, an.tela)
    an.pushish = je_pushish(cmd2)
    ansi, zsh_priznaky, case_slovo = surove_konstrukce(cmd2)
    if ansi:
        an.pridej(U, "uvozovky $'…' nebo $\"…\"")
    if zsh_priznaky:
        an.pridej(U, "expanze zsh s příznaky")
    if case_slovo and re.search(r"[$<>=]\(|`", cmd2):
        an.pridej(U, "case uvnitř substituce")
    vetev = kanonicky_push(cmd2)
    if vetev:
        return [(P1, vetev)]
    w1 = kanonicky_w1(cmd2, cwd)
    if w1:
        return [(W1, w1)]  # titulek a tělo PR jsou data
    an.rozeber(cmd2, 0)
    return an.nalezy


def rozhodni(vstup, rychla=True):
    """Vrátí None (bez rozhodnutí) nebo (ask|deny, důvod). Výjimky propadají volajícímu."""
    nastroj = vstup.get("tool_name")
    if nastroj not in ("Bash", "Monitor", "PowerShell"):
        return None
    ti = vstup.get("tool_input")
    if not isinstance(ti, dict):
        raise ValueError("chybí tool_input")
    if nastroj == "Monitor" and "command" not in ti:
        return None  # Monitor se zdrojem ws apod.
    if not isinstance(ti.get("command"), str):
        raise ValueError("chybí tool_input.command")
    cmd = ti["command"]
    if not cmd.strip():
        return None
    ctx = kontext(vstup, cmd)
    if ctx == "O":
        return None
    cwd = vstup.get("cwd") if isinstance(vstup.get("cwd"), str) else ""
    if nastroj == "PowerShell":  # syntaxi PowerShellu nerozebíráme
        nalezy = [(U, "PowerShell (nerozebírá se)")]
    else:
        nalezy = analyzuj(cmd, cwd, rychla)
    nej = None
    for trida, detail in nalezy:
        rozh = rozhodnuti(trida, ctx, vstup.get("permission_mode") not in REZIMY_INTERAKTIVNI)
        if rozh is None:
            continue
        rank = (2 if rozh == "deny" else 1, PRIORITA[trida])
        if nej is None or rank > nej[0]:
            nej = (rank, rozh, duvod(trida, detail, ctx, vstup.get("permission_mode")))
    return (nej[1], nej[2]) if nej else None


def main():
    try:
        vstup = json.loads(sys.stdin.buffer.read().decode("utf-8", "replace"))
        if not isinstance(vstup, dict):
            raise ValueError("vstup není objekt")
    except Exception:
        sys.stderr.write("bash-guard: neplatný vstup hooku\n")
        return 2
    try:
        vysledek = rozhodni(vstup)
    except Exception as e:  # fail-closed
        sys.stderr.write("bash-guard: chyba %s\n" % type(e).__name__)
        return 2
    if vysledek:
        data = {"hookSpecificOutput": {"hookEventName": "PreToolUse",
                                       "permissionDecision": vysledek[0],
                                       "permissionDecisionReason": vysledek[1]}}
        sys.stdout.write(json.dumps(data, ensure_ascii=True))
        sys.stdout.flush()
    return 0


if __name__ == "__main__":
    sys.exit(main())
