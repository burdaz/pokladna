package cz.ok3nko.pokladna.zkouska

// Pravidlo spuštění zkoušky (docs/45 kap. 3.5): čistá funkce, bez Androidu. Zkouška se spouští jen ručně a nikdy sama.

/** Nejvyšší stáří údaje o spuštění, který přijme čerstvý zkušební proces. */
const val MAX_STARI_SPUSTENI_MS: Long = 30_000

/** Nejdelší doba na pozadí, po které zkouška ještě pokračuje. */
const val MAX_NA_POZADI_MS: Long = 30 * 60_000L

/**
 * Vstup rozhodnutí o spuštění `ZkusebniActivity`.
 *
 * @param cerstvyProces zkušební proces teprve vznikl (žádné dřívější přijetí spuštění)
 * @param ulozenyStav Activity se obnovuje z uloženého stavu (systém ji znovu vytvořil)
 * @param spusteniMs čas spuštění z hlavního procesu (`elapsedRealtime`), `null` = chybí
 * @param tedMs `elapsedRealtime` teď
 * @param znackaExistuje značka „zkouška proběhla“ je na disku (chyba čtení se počítá jako existuje)
 * @param nova údaj z hlavního procesu: `true` = nová zkouška (smazat staré údaje), `false` = pokračovat, `null` = chybí
 */
class VstupSpusteni(
    val cerstvyProces: Boolean,
    val ulozenyStav: Boolean,
    val spusteniMs: Long?,
    val tedMs: Long,
    val znackaExistuje: Boolean,
    val nova: Boolean?,
)

/** Proč zkouška skončila (`ZkusebniActivity` pak otevře ostrou část). */
enum class DuvodUkonceni {
    CHYBI_ZNACKA,
    ULOZENY_STAV,
    CHYBI_CAS_SPUSTENI,
    SPUSTENI_NENI_CERSTVE,

    /** Nové spuštění do už běžícího zkušebního procesu (jen obnovení z uloženého stavu se přijme). */
    PROCES_UZ_BEZI,
    PRILIS_DLOUHO_NA_POZADI,
}

/** Výsledek rozhodnutí o spuštění. */
sealed interface RozhodnutiSpusteni {
    /** Přijmout; [uklidit] = smazat zkušební data před otevřením (jen s údajem „nová“, jinak nikdy). */
    data class Prijmout(val uklidit: Boolean) : RozhodnutiSpusteni

    /** Neotevírat zkoušku, otevřít ostrou část a ukončit zkušební proces. */
    data class Ukoncit(val duvod: DuvodUkonceni) : RozhodnutiSpusteni
}

/**
 * Pravidlo spuštění. Zkouška vyžaduje značku (zapsal ji hlavní proces před spuštěním). Čerstvý proces přijme jen
 * spuštění **bez uloženého stavu** a staré 0 až [MAX_STARI_SPUSTENI_MS]; jinak (po zabití procesu, restartu,
 * z přehledu úloh) se zkouška neotevře. Už přijatý proces (nové vytvoření Activity v jeho běhu) značku jen ověřuje.
 * Úklid jen s výslovným údajem „nová“; chybí-li, nic se nemaže.
 */
@Suppress("ReturnCount") // pravidlo po větvích, každá končí rozhodnutím
fun rozhodniSpusteni(v: VstupSpusteni): RozhodnutiSpusteni {
    if (!v.znackaExistuje) return RozhodnutiSpusteni.Ukoncit(DuvodUkonceni.CHYBI_ZNACKA)
    if (!v.cerstvyProces) {
        // žijící proces: přijmout jen obnovení Activity (systém ji znovu vytvořil); nové spuštění (nová i pokračovat)
        // do už běžícího zkušebního procesu nepatří
        return if (v.ulozenyStav) {
            RozhodnutiSpusteni.Prijmout(uklidit = false)
        } else {
            RozhodnutiSpusteni.Ukoncit(DuvodUkonceni.PROCES_UZ_BEZI)
        }
    }
    if (v.ulozenyStav) return RozhodnutiSpusteni.Ukoncit(DuvodUkonceni.ULOZENY_STAV)
    val spusteni = v.spusteniMs ?: return RozhodnutiSpusteni.Ukoncit(DuvodUkonceni.CHYBI_CAS_SPUSTENI)
    val stari = v.tedMs - spusteni
    if (stari < 0 || stari > MAX_STARI_SPUSTENI_MS) {
        return RozhodnutiSpusteni.Ukoncit(DuvodUkonceni.SPUSTENI_NENI_CERSTVE)
    }
    return RozhodnutiSpusteni.Prijmout(uklidit = v.nova == true)
}

/**
 * Návrat do popředí (`onStart`): zkouška pokračuje jen s existující značkou a po nejvýš [MAX_NA_POZADI_MS] na pozadí.
 * [naPozadiMs] `null` = zatím nebyla na pozadí. Záporná doba (hodiny) = nejistota → konec.
 */
fun rozhodniNavrat(znackaExistuje: Boolean, naPozadiMs: Long?): DuvodUkonceni? = when {
    !znackaExistuje -> DuvodUkonceni.CHYBI_ZNACKA
    naPozadiMs != null && (naPozadiMs < 0 || naPozadiMs > MAX_NA_POZADI_MS) -> DuvodUkonceni.PRILIS_DLOUHO_NA_POZADI
    else -> null
}
