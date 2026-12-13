package cz.ok3nko.pokladna.core.db

/** Stav příznaku poškození (docs/22 kap. 6.3). */
internal enum class StavPriznaku { ZJISTENO, ODKLADANI }

/**
 * Příznak poškození = atomický žurnál odložení (docs/22 kap. 6.3). ASCII ≤ 256 B:
 * `v1;stav=<ZJISTENO|ODKLADANI>;cil=<cas>[-n];duvod=<DuvodPoskozeni>;cas=<epoch s>`.
 * `cil` není cesta: odložený soubor se vždy znovu sestaví ze [SouborDb.odlozeny] (bz N-a).
 * Nikdy neobsahuje data, instalaci ani cestu.
 */
internal data class Priznak(
    val stav: StavPriznaku,
    val cilCas: Long,
    val cilN: Int,
    val duvod: DuvodPoskozeni,
    val cas: Long,
) {
    fun text(): String = "v1;stav=$stav;cil=$cilCas${if (cilN == 1) "" else "-$cilN"};duvod=$duvod;cas=$cas"

    fun bajty(): ByteArray = text().encodeToByteArray().also { check(it.size <= MAX_DELKA) }

    companion object {
        const val MAX_DELKA = 256

        private val TVAR = Regex(
            """^v1;stav=(ZJISTENO|ODKLADANI);cil=(\d{1,12})(?:-(\d{1,4}))?;duvod=([A-Z_]{1,32});cas=(\d{1,12})$""",
        )

        /**
         * Striktní parser: kotvený regex, `cas` 1–12 číslic, `n` 1–9999, jen ASCII, ≤ 256 B.
         * Neplatný obsah → `null` (volající ho bere jako `ZJISTENO` s důvodem `PRIZNAK` a novým cílem).
         */
        fun parse(b: ByteArray): Priznak? {
            if (b.size > MAX_DELKA || b.any { it < 0x20 || it > 0x7E }) return null
            val m = TVAR.matchEntire(b.decodeToString()) ?: return null
            val n = m.groupValues[3].ifEmpty { "1" }.toInt()
            if (n !in 1..SouborDb.MAX_N) return null
            val duvod = DuvodPoskozeni.entries.firstOrNull { it.name == m.groupValues[4] } ?: return null
            return Priznak(
                StavPriznaku.valueOf(m.groupValues[1]),
                m.groupValues[2].toLong(),
                n,
                duvod,
                m.groupValues[5].toLong(),
            )
        }
    }
}

/**
 * Příznak a odložení poškozené DB (docs/22 kap. 6.3). Volá se pod zámkem záznamu registru a se
 * zavřeným driverem; jediná výjimka je [zapisZjisteno] za běhu (jen `CREATE_NEW` + přesun bez
 * přepsání). Nic se nemaže kromě příznaku a jeho `.tmp`; `.db` se přesouvá jako první.
 */
internal class Odkladani(private val u: UpravySouboruDb, private val s: SouborDb, private val ted: () -> Long) {

    /** Načte příznak; neplatný (i > 256 B) = `ZJISTENO` s důvodem `PRIZNAK` a cílem podle teď. */
    fun nactiPriznak(): Priznak? {
        val b = u.ctiPriznak(s.priznak) ?: return null
        return Priznak.parse(b) ?: Priznak(StavPriznaku.ZJISTENO, ted(), 1, DuvodPoskozeni.PRIZNAK, ted())
    }

    /**
     * Poškození za běhu (kap. 6.4): zapíše `ZJISTENO` **jen tam, kde příznak není** (přesun bez
     * přepsání; existující příznak = nic). Selhání se předá volajícímu.
     */
    fun zapisZjisteno(duvod: DuvodPoskozeni) {
        if (u.existuje(s.priznak)) return
        val cas = ted()
        zapisAtomicky(Priznak(StavPriznaku.ZJISTENO, cas, 1, duvod, cas), prepsat = false)
    }

    fun smazPriznak() {
        u.smaz(s.priznak)
        u.fsyncAdresare()
    }

    /**
     * Odložení (kap. 6.3): 1. příznak `ODKLADANI` s cílem T (pokud už není); 2. `.db → T` jako první;
     * 3. `-wal`, `-shm`, `-journal` → `T-…`, fsync adresáře; 4. smazat příznak, fsync adresáře.
     * Pád nebo chyba v 2–4 → příznak zůstane a další otevření dokončí se stejným T.
     *
     * @param rozpracovany příznak `ODKLADANI` z minulého běhu (dokončit se stejným T)
     * @return název T a zda je odložení dokončeno; chyba výpočtu T (I/O) se předá volajícímu
     */
    fun odloz(duvod: DuvodPoskozeni, rozpracovany: Priznak?): Pair<String, Boolean> {
        val t = if (rozpracovany?.stav == StavPriznaku.ODKLADANI) {
            s.odlozeny(rozpracovany.cilCas, rozpracovany.cilN)
        } else {
            volnyCil(ted())
        }
        if (rozpracovany?.stav != StavPriznaku.ODKLADANI) {
            try {
                zapisAtomicky(Priznak(StavPriznaku.ODKLADANI, t.cas, t.n, duvod, ted()), prepsat = true)
            } catch (e: Exception) {
                return t.nazev to false // nic nepřesouvat (bz N-a)
            }
        }
        return try {
            s.sPomocnymi(s.db).zip(s.sPomocnymi(t)).forEach { (z, na) -> u.presun(z, na) }
            u.fsyncAdresare()
            smazPriznak()
            t.nazev to true
        } catch (e: Exception) {
            t.nazev to false
        }
    }

    /** Nejmenší `n ≥ 1` bez T, T-wal, T-shm i T-journal. */
    private fun volnyCil(cas: Long): NazevSouboru.Odlozeny {
        for (n in 1..SouborDb.MAX_N) {
            val t = s.odlozeny(cas, n)
            if (s.sPomocnymi(t).none { u.existuje(it) }) return t
        }
        throw ChybaSouboruException(ChybaSouboruException.EEXIST, ChybaSouboruException.POSIX, pristup = false)
    }

    /**
     * Atomický zápis (op S4, bz N-a): zbylý `.tmp` smazat, `.tmp` s `CREATE_NEW` + fsync, přejmenovat,
     * fsync adresáře. [prepsat] smí jen `ODKLADANI` a jen přes příznak, který **není** `ODKLADANI`.
     * Pád uprostřed nechá starý platný příznak, nebo žádný – nikdy 0B příznak.
     */
    private fun zapisAtomicky(p: Priznak, prepsat: Boolean) {
        val stavajici = if (prepsat) u.ctiPriznak(s.priznak)?.let { Priznak.parse(it) } else null
        check(!prepsat || p.stav == StavPriznaku.ODKLADANI) { "Přepsat smí jen ODKLADANI" }
        check(stavajici?.stav != StavPriznaku.ODKLADANI) { "Příznak ODKLADANI se nepřepisuje" }
        u.smaz(s.priznakTmp)
        u.zapisNovy(s.priznakTmp, p.bajty())
        if (prepsat) {
            u.nahradPriznak(s.priznakTmp, s.priznak)
        } else if (!u.presun(s.priznakTmp, s.priznak)) {
            throw ChybaSouboruException(ChybaSouboruException.ENOENT, ChybaSouboruException.POSIX, pristup = false)
        }
        u.fsyncAdresare()
    }

    /** Odložené soubory tohoto prostředí (pro `Chybi` a `OdlozeneDb`). */
    fun odlozene(): List<String> = s.odlozeneZVypisu(u.vypis()).map { it.nazev }
}

/** Rozhodnutí po příznaku poškození (docs/22 kap. 6.3, [Q1 A]). */
internal sealed interface PoPriznaku {
    /** `.db` neexistuje: příznak smazán, standardní cesta (→ `Chybi` / založení). */
    data object Pokracovat : PoPriznaku

    /** `integrity_check` prošel: příznak smazán; po otevření `udalost(POSKOZENI_NEPOTVRZENO)` + upozornění. */
    data object Nepotvrzeno : PoPriznaku

    /** Odložit (dokončit odložení u `ODKLADANI`). */
    data class Odlozit(val duvod: DuvodPoskozeni, val priznak: Priznak) : PoPriznaku
}

/**
 * Krok 2a (docs/22 kap. 6.3): `ODKLADANI` → dokončit odložení; `ZJISTENO` a `.db` chybí → smazat příznak;
 * hlavička neplatná nebo `user_version` < verze kódu → odložit **bez kontroly** (migrace nad podezřelou DB
 * by byla zápis); jinak `integrity_check` přes spojení jen pro čtení **bez správy schématu a bez zápisu**.
 * Selže, CORRUPT/NOTADB nebo trvalá chyba čtení (`CANTOPEN`/`READONLY`) → odložit; jiná chyba (I/O) se
 * předá k mapování a příznak zůstane.
 */
internal fun vyhodnotPriznak(
    prz: Priznak,
    soubory: SouboryDb,
    upravy: UpravySouboruDb,
    s: SouborDb,
    odkladani: Odkladani,
    verzeKodu: Long,
    otevriJenProCteni: (NazevSouboru) -> CteciSpojeni,
): PoPriznaku {
    if (prz.stav == StavPriznaku.ODKLADANI) return PoPriznaku.Odlozit(prz.duvod, prz)
    if (!upravy.existuje(s.db)) {
        odkladani.smazPriznak()
        return PoPriznaku.Pokracovat
    }
    val velikost = soubory.velikost(s.nazev) ?: 0L
    if (velikost < PredkontrolaDb.DELKA_HLAVICKY) return PoPriznaku.Odlozit(DuvodPoskozeni.KRATKY_SOUBOR, prz)
    val h = soubory.ctiZacatek(s.nazev, PredkontrolaDb.DELKA_HLAVICKY)
    if (!PredkontrolaDb.jeHlavickaSqlite(h)) return PoPriznaku.Odlozit(DuvodPoskozeni.HLAVICKA, prz)
    if (PredkontrolaDb.userVersionZHlavicky(h) < verzeKodu) return PoPriznaku.Odlozit(prz.duvod, prz)
    val ok = try {
        CteciDb(otevriJenProCteni(s.db)).use { it.integrityCheck() }
    } catch (t: Exception) {
        if (jeKorupce(t) || jeTrvalaChybaCteni(t)) false else throw t
    }
    if (!ok) return PoPriznaku.Odlozit(DuvodPoskozeni.KONTROLA, prz)
    odkladani.smazPriznak()
    return PoPriznaku.Nepotvrzeno
}
