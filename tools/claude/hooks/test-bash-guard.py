"""Runner testů bash-guard (docs/23 kap. 7). Spouštět přes test-bash-guard.sh.

V dočasném adresáři postaví falešnou hlavní kopii (MAIN/.git je adresář), worktree,
jiný projekt a „linked worktree“ s kopií hooku; pro každý případ z bash-guard-cases.tsv
spustí hook jako samostatný proces (/usr/bin/python3 -I -S, jako v ostrém nasazení)
a porovná rozhodnutí. Druhý průchod (invariant): totéž v procesu bez rychlé cesty –
rychlá cesta nesmí nikdy propustit to, co by rozbor zachytil.
Soubor záměrně neobsahuje testované příkazy (sken spouštěných skriptů v hooku).
"""

import importlib.util
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import time

TU = os.path.dirname(os.path.abspath(__file__))
HOOK = os.path.join(TU, "bash-guard.py")
CASES = os.path.join(TU, "bash-guard-cases.tsv")
PY = "/usr/bin/python3"


def odescapuj(s):
    return re.sub(r"\\(n|t|\\)", lambda m: {"n": "\n", "t": "\t", "\\": "\\"}[m.group(1)], s)


def priprav(t):
    main = os.path.join(t, "main")
    wt = os.path.join(main, ".claude", "worktrees", "x")
    for d in (os.path.join(main, ".git"), wt, os.path.join(main, "tools", "claude", "hooks"),
              os.path.join(main, "tmp"), os.path.join(main, ".venv", "bin"),
              os.path.join(main, "tools", "eet-verify"), os.path.join(main, "tools", "git-hooks"), os.path.join(t, "jiny"),
              os.path.join(t, "linked", "tools", "claude", "hooks"), os.path.join(t, "venku")):
        os.makedirs(d, exist_ok=True)
    with open(os.path.join(main, ".git", "HEAD"), "w") as f:
        f.write("ref: refs/heads/main\n")
    main2 = os.path.join(t, "main2")  # hlavní kopie na jiné větvi
    os.makedirs(os.path.join(main2, ".git"), exist_ok=True)
    os.makedirs(os.path.join(main2, "tools", "claude", "hooks"), exist_ok=True)
    with open(os.path.join(main2, ".git", "HEAD"), "w") as f:
        f.write("ref: refs/heads/feat/x\n")
    shutil.copy(HOOK, os.path.join(main2, "tools", "claude", "hooks", "bash-guard.py"))
    with open(os.path.join(main, ".git", "config"), "w") as f:
        f.write('[remote "origin"]\n\turl = git@github.com:vlastnik/repo.git\n')
    os.makedirs(os.path.join(main, ".git", "worktrees", "venku"), exist_ok=True)
    with open(os.path.join(wt, ".git"), "w") as f:
        f.write("gitdir: " + os.path.join(main, ".git", "worktrees", "x") + "\n")
    with open(os.path.join(t, "venku", ".git"), "w") as f:  # linked worktree mimo hlavní kopii
        f.write("gitdir: " + os.path.join(main, ".git", "worktrees", "venku") + "\n")
    with open(os.path.join(t, "linked", ".git"), "w") as f:  # hook spuštěný z worktree (chybná konfigurace)
        f.write("gitdir: /neexistuje\n")
    shutil.copy(HOOK, os.path.join(main, "tools", "claude", "hooks", "bash-guard.py"))
    shutil.copy(HOOK, os.path.join(t, "linked", "tools", "claude", "hooks", "bash-guard.py"))
    slovo = "pu" + "sh"
    soubory = {
        "tmp/x.sh": "#!/bin/sh\ngi" + "t " + slovo + " origin feat/x\n",
        "tmp/ok.sh": "#!/bin/sh\necho ahoj\n",
        "gradlew": "#!/bin/sh\necho gradle \"$@\"\n",
        "tools/claude/gradle.sh": "#!/bin/bash\n./gradlew \"$@\"\n",
        "tools/eet-verify/verify_template.py": "import sys\nprint(sys.argv)\n",
        "tools/eet-verify/verify_fs_samples.py": "import sys\nprint(sys.argv)\n",
        "tmp/redos.sh": "gi" + "t " * 70000 + "\n",
        "tmp/redos2.sh": "gi" + "t " * 70000 + slovo + "\n",
        "tools/git-hooks/pre-" + slovo: "#!/bin/sh\n# gi" + "t " + slovo + " -u origin\n",
        "tools/claude/hooks/test-bash-guard.sh": "#!/bin/sh\necho test\n",
        "tmp/nul.sh": "#!/bin/sh\n\0\ngi" + "t " + slovo + " origin feat/x\n",
    }
    for cesta, obsah in soubory.items():
        with open(os.path.join(main, cesta), "w") as f:
            f.write(obsah)
    os.symlink(PY, os.path.join(main, ".venv", "bin", "python"))
    return main, wt


def vstup_pro(ktx, prikaz, main, wt, t):
    """Vrátí (stdin bajty, env, cesta hooku) pro kontext."""
    hook = os.path.join(main, "tools", "claude", "hooks", "bash-guard.py")
    proj, cwd, rezim, agent = main, main, "default", None
    if ktx == "A":
        rezim = "auto"
    elif ktx == "S":
        agent = "a123"
    elif ktx == "W":
        proj = cwd = wt
    elif ktx == "E":
        cwd = wt
    elif ktx == "D":
        rezim = "dontAsk"
    elif ktx == "B":
        rezim = "bypassPermissions"
    elif ktx == "M":
        rezim = None
    elif ktx == "O":
        proj = cwd = os.path.join(t, "jiny")
    elif ktx == "V":
        proj = cwd = os.path.join(t, "venku")
    elif ktx == "X":
        hook = os.path.join(t, "linked", "tools", "claude", "hooks", "bash-guard.py")
        proj = cwd = main
    elif ktx == "SUB":
        cwd = os.path.join(main, "tools")
    elif ktx == "HB":
        hook = os.path.join(t, "main2", "tools", "claude", "hooks", "bash-guard.py")
        proj = cwd = os.path.join(t, "main2")
    elif ktx == "CASE":
        proj = cwd = os.path.join(os.path.dirname(main), "MAIN")
    elif ktx in ("MONS",):
        agent = "a123"
    elif ktx == "SD":
        agent, rezim = "a123", "dontAsk"
    prikaz = prikaz.replace("{MAIN}", main).replace("{TMP}", os.path.join(t, "tmp-neexistuje"))
    prikaz = prikaz.replace("{DLOUHY}", "echo " + "a" * 70000)
    env = {"PATH": "/usr/bin:/bin", "HOME": os.path.expanduser("~"), "CLAUDE_PROJECT_DIR": proj}
    if ktx == "NOPROJ":
        del env["CLAUDE_PROJECT_DIR"]
    if ktx == "J":
        return prikaz.encode("utf-8"), env, hook, None
    d = {"session_id": "s", "transcript_path": "/dev/null", "cwd": cwd, "hook_event_name": "PreToolUse",
         "tool_name": "Bash", "tool_use_id": "t", "tool_input": {"command": prikaz, "description": "x"}}
    if rezim:
        d["permission_mode"] = rezim
    if agent:
        d["agent_id"] = agent
        d["agent_type"] = "tester"
    if ktx == "NC":
        d["tool_input"] = {"description": "x"}
    if ktx == "T":
        d["tool_name"] = "Read"
    if ktx in ("MON", "MONS", "MONWS"):
        d["tool_name"] = "Monitor"
        if ktx == "MONWS":
            d["tool_input"] = {"ws": "wss://x", "description": "x"}
    if ktx == "PS":
        d["tool_name"] = "PowerShell"
    return json.dumps(d).encode("utf-8"), env, hook, d


OCEKAVANY_EXIT2 = ("bash-guard: neplatný vstup hooku", "bash-guard: chyba ValueError")


def spust(stdin, env, hook):
    try:
        p = subprocess.run([PY, "-I", "-S", hook], input=stdin, env=env, capture_output=True, timeout=10)
    except subprocess.TimeoutExpired:
        return "timeout", ""
    if p.returncode == 2:
        err = p.stderr.decode("utf-8", "replace").strip()
        if err in OCEKAVANY_EXIT2:
            return "exit2", ""
        return "exit2!", err[:200]  # neočekávaný pád hooku
    if p.returncode != 0:
        return "exit%d" % p.returncode, p.stderr.decode("utf-8", "replace")
    if not p.stdout.strip():
        return "-", ""
    o = json.loads(p.stdout.decode("utf-8"))["hookSpecificOutput"]
    return o["permissionDecision"], o["permissionDecisionReason"]


def nacti_modul(cesta):
    spec = importlib.util.spec_from_file_location("bash_guard", cesta)
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


def main():
    verbose = "-v" in sys.argv
    t = os.path.realpath(tempfile.mkdtemp(prefix="bash-guard-test."))
    try:
        main_dir, wt = priprav(t)
        mod = nacti_modul(os.path.join(main_dir, "tools", "claude", "hooks", "bash-guard.py"))
        chyby, celkem, casy, invariant, idcka = 0, 0, [], 0, set()
        with open(CASES, encoding="utf-8") as f:
            for cislo, radek in enumerate(f, 1):
                radek = radek.rstrip("\n")
                if not radek.strip() or radek.startswith("#"):
                    continue
                casti = radek.split("\t", 3)
                if len(casti) != 4:
                    print("✖ ř. %d: špatný formát" % cislo)
                    chyby += 1
                    continue
                cid, ktx, ocek, prikaz = casti
                if cid in idcka:
                    print("✖ ř. %d: duplicitní id %s" % (cislo, cid))
                    chyby += 1
                idcka.add(cid)
                prikaz = odescapuj(prikaz)
                stdin, env, hook, d = vstup_pro(ktx, prikaz, main_dir, wt, t)
                t0 = time.time()
                vysl, duvod = spust(stdin, env, hook)
                casy.append(time.time() - t0)
                celkem += 1
                if vysl != ocek:
                    chyby += 1
                    print("✖ %s [%s] čekáno %s, je %s – %r%s" % (cid, ktx, ocek, vysl, prikaz[:90],
                                                             (" | " + duvod[:120]) if duvod else ""))
                elif verbose:
                    print("✓ %s [%s] %s%s" % (cid, ktx, vysl, (" | " + duvod[:100]) if duvod else ""))
                # invariant: bez rychlé cesty stejný výsledek (jen kontexty s JSON vstupem)
                if d is not None and ktx not in ("X", "NC", "T", "HB", "NOPROJ"):
                    os.environ["CLAUDE_PROJECT_DIR"] = env["CLAUDE_PROJECT_DIR"]
                    try:
                        r = mod.rozhodni(d, rychla=False)
                        bez = r[0] if r else "-"
                    except Exception as e:  # noqa: BLE001
                        bez = "exit2(%s)" % type(e).__name__
                    if bez != vysl:
                        invariant += 1
                        print("⚠ invariant %s [%s]: s rychlou cestou %s, bez ní %s – %r"
                              % (cid, ktx, vysl, bez, prikaz[:90]))
        prumer = 1000 * sum(casy) / max(len(casy), 1)
        print("Případů: %d, chyb: %d, porušení invariantu: %d, průměr %.0f ms/volání (max %.0f ms)"
              % (celkem, chyby, invariant, prumer, 1000 * max(casy or [0])))
        if prumer > 100:
            print("⚠ průměrná doba nad 100 ms")
        return 1 if (chyby or invariant) else 0
    finally:
        shutil.rmtree(t, ignore_errors=True)


if __name__ == "__main__":
    sys.exit(main())
