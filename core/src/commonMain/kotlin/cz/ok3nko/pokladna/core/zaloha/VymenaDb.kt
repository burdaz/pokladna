package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.UlozisteDb
import cz.ok3nko.pokladna.core.db.ChybaSouboruException
import cz.ok3nko.pokladna.core.db.NazevSouboru
import cz.ok3nko.pokladna.core.db.SouborDb

/**
 * Souborové kroky obnovy (docs/43 kap. 2.6): kontrola prázdné evidence, odsun prázdné DB a výměna `.tmp` za DB.
 * **Selhání v kterémkoli kroku nechá telefon buď ve starém stavu, nebo v obnoveném** (tabulka pádů v kap. 2.6);
 * nic se nemaže dřív než po úspěšném otevření ([uklidPoOtevreni]) a jen DB, u které se ověřilo, že je bez tržeb.
 * [hak] se volá před a po každém kroku (`pred-…`, `po-…`) a slouží testům k simulaci pádu (výjimka = pád).
 * Volající drží `ZamekUloziste.zamek` i zámek záznamu registru.
 */
@Suppress("TooManyFunctions") // kroky výměny kap. 2.6 a pomocné kontroly jedné třídy
internal class VymenaDb(private val u: UlozisteDb, prostredi: EetEnvironment, private val hak: (String) -> Unit = {}) {
    private val s = SouborDb(prostredi)

    /** Evidence je prázdná, nebo DB neexistuje (docs/43 kap. 2.2): žádná `ciselna_rada` a žádná `trzba`. */
    fun evidenciPrazdna(): Boolean {
        val velikost = u.upravy.velikostRegularniho(s.db) ?: 0L
        // `.db` chybí nebo má 0 B, ale pomocný soubor má data: evidence není prázdná (nic se nesmí smazat)
        if (velikost == 0L && maPomocnaData()) return false
        return velikost == 0L || u.otevriJenProCteni(s.db).use {
            val r = it.dotaz("SELECT (SELECT count(*) FROM ciselna_rada) + (SELECT count(*) FROM trzba)")
            r.single().single() == "0"
        }
    }

    /** Existuje příznak poškození nebo odkládání (obnova se musí odmítnout, nejdřív se dokončí běžné otevření). */
    fun jePriznak(): Boolean = u.upravy.existuje(s.priznak) ||
        ((u.upravy.velikostRegularniho(s.db) ?: 0L) == 0L && maPomocnaData())

    /**
     * Osiřelý je jen `-wal` s daty (shodně s `PredkontrolaDb`): zbytek DB, který musí vyřešit běžné otevření (odloží
     * ho). Rollback `-journal` u 0B DB nenese nic, co by šlo ztratit.
     */
    private fun maPomocnaData(): Boolean {
        val wal = s.sPomocnymi(s.db).single { it.nazev.endsWith("-wal") }
        return (u.upravy.velikostRegularniho(wal) ?: 0L) > 0L
    }

    /** Pomocné soubory `.tmp` po přípravě: musí být pryč (nebo prázdné), jinak výměna nesmí začít (kap. 2.6 a). */
    fun overTmpBezPomocnych() {
        for (n in s.obnovaTmpVse.drop(1)) {
            if (!u.upravy.existuje(n)) continue
            if ((u.upravy.velikostRegularniho(n) ?: 0L) == 0L) u.upravy.smaz(n) else throw existuje()
        }
    }

    /** Kroky b až d: odsun prázdné DB (pomocné soubory, `.db` nakonec), kontrola cíle, přejmenování `.tmp` na DB. */
    fun vymen(cas: Long) {
        val cil = s.predObnovou(cas, volnyN(cas))
        if (u.upravy.existuje(s.db) || s.sPomocnymi(s.db).any { u.upravy.existuje(it) }) {
            odsun(cil)
        }
        hak("pred-kontrola")
        // c: cílová DB ani pomocné soubory už nesmí existovat
        navratPriChybe { if (s.sPomocnymi(s.db).any { u.upravy.existuje(it) }) throw existuje() }
        hak("pred-prejmenovani")
        navratPriChybe { check(u.upravy.presun(s.obnovaTmp, s.db)) { "Výměna: kopie `.tmp` neexistuje" } }
        // po úspěšném přejmenování se už nikdy nic nevrací (staré `-wal` vedle obnovené DB by ji poškodilo)
        odsunute.clear()
        u.upravy.fsyncAdresare()
        hak("po-prejmenovani")
    }

    /** Odsunuté soubory (zdroj, cíl) v pořadí odsunu; při běžné chybě před přejmenováním se vrátí zpět. */
    private val odsunute = mutableListOf<Pair<NazevSouboru, NazevSouboru>>()

    /**
     * Běžná chyba souborové operace (ne pád procesu): vrátí odsunuté soubory na původní místo, aby telefon zůstal ve
     * starém stavu. [hak] sem nepatří: jeho výjimka simuluje pád, po kterém se nic nevrací (řeší start aplikace).
     */
    private fun navratPriChybe(blok: () -> Unit) {
        try {
            blok()
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            vratOdsunute()
            throw e
        }
    }

    private fun vratOdsunute() {
        // začíná `.db` (odsunutá poslední) a při prvním neúspěchu končí: zbytek zůstane v `pred-obnovou`, aby se
        // pomocné soubory nikdy neocitly vedle cizí DB
        for ((z, na) in odsunute.asReversed()) {
            if (runCatching { u.upravy.presun(na, z) }.getOrDefault(false).not()) break
        }
        runCatching { u.upravy.fsyncAdresare() }
        odsunute.clear()
    }

    private fun odsun(cil: NazevSouboru.Smazatelny.PredObnovou) {
        val zdroje = s.sPomocnymi(s.db).drop(1) + s.db // pomocné nejdřív, `.db` poslední
        val cile = s.predObnovouVse(cil)
        for (z in zdroje) {
            val na = cile.first { it.nazev == "${cil.nazev}${z.nazev.removePrefix(s.nazev)}" }
            hak("pred-odsun:${z.nazev}")
            navratPriChybe {
                // `false` = zdroj neexistuje: u pomocných souborů v pořádku, u samotné `.db` je to chyba
                val presunuto = u.upravy.presun(z, na)
                check(presunuto || z.nazev != s.nazev) { "Výměna: DB zmizela před odsunem" }
                if (presunuto) odsunute += z to na
            }
            hak("po-odsun:${z.nazev}")
        }
        navratPriChybe { u.upravy.fsyncAdresare() }
        hak("po-odsunu")
    }

    /** Nejmenší `n`, při kterém neexistuje odsunutá DB ani její pomocné soubory. */
    private fun volnyN(cas: Long): Int {
        for (n in 1..SouborDb.MAX_N) {
            if (s.predObnovouVse(s.predObnovou(cas, n)).none { u.upravy.existuje(it) }) return n
        }
        throw existuje()
    }

    private fun existuje() = ChybaSouboruException(ChybaSouboruException.EEXIST, ChybaSouboruException.POSIX, false)

    /**
     * Úklid `.tmp` (**jednou za proces při startu, nikdy z `Activity`**: smazal by kopii právě ověřovanou jiným
     * krokem) a (po úspěšném otevření DB) odsunutých DB `pred-obnovou`; DB samotnou nikdy nemaže.
     */
    fun uklid(dbOtevrena: Boolean) {
        for (n in s.obnovaTmpVse) u.upravy.smaz(n)
        if (dbOtevrena) uklidPredObnovou()
    }

    /** Smaže odsunuté DB `pred-obnovou`, ale jen když běžná DB existuje (volá se po úspěšném otevření DB). */
    fun uklidPredObnovou() {
        if (!u.upravy.existuje(s.db)) return
        for (n in s.predObnovouZVypisu(u.upravy.vypis())) u.upravy.smaz(n)
    }
}
