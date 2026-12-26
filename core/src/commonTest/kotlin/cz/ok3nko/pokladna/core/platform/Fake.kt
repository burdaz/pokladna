package cz.ok3nko.pokladna.core.platform

import cz.ok3nko.eet.api.EetEnvironment

/** Hodiny pro testy: [ted] nastavitelné, monotónní čas roste s [posun]. */
internal class FakeHodiny(var cas: Long = 1_800_000_000L) : Hodiny {
    var monotonic = 0L

    /** Pevná hodnota implementace (PR 8, docs/29 kap. 2.3); testy hlídání času ji zapínají. */
    override var monotonicVcetneSpanku: Boolean = false

    /** Test selhání zápisu: `true` → [ted] vyhodí výjimku (např. uvnitř transakce). */
    var padaTed: (() -> Boolean)? = null

    override fun ted(): Long {
        check(padaTed?.invoke() != true) { "ted() selhalo (test)" }
        return cas
    }

    override fun monotonicMs(): Long = monotonic
    fun posun(sekund: Long) {
        cas += sekund
        monotonic += sekund * 1000
    }

    /** Jen reálné hodiny `ted` (obsluha je přestaví); monotónní čas se nemění. */
    fun skok(sekund: Long) {
        cas += sekund
    }

    /**
     * Spánek zařízení: reálný čas jde dál o [sekund]; monotónní čas jen když hodiny spánek počítají ([monoPocita]),
     * jinak stojí (vadné hodiny).
     */
    fun spanek(sekund: Long, monoPocita: Boolean = monotonicVcetneSpanku) {
        cas += sekund
        if (monoPocita) monotonic += sekund * 1000
    }
}

/**
 * Programovatelný trezor (docs/22 kap. 11, docs/24 kap. 10): vrací nastavené hodnoty, počítá čtení
 * i zápisy a plní smlouvu [ZarizeniTrezor] (`FakeTrezorKontraktTest`).
 *
 * - [znacka] = značka pro prostředí bez vlastního zápisu; nastavení zahodí zapsané značky;
 * - [hazet] = názvy metod (i `podporujeStavRady`), které vyhodí výjimku se zprávou obsahující [TAJEMSTVI]
 *   (test logů);
 * - smlouva bz 6: zápis značky jen s UUID, alias mimo vzor `eet-<prostředí>-<16 hex>` = `Nalezeno(false)`.
 */
internal class FakeTrezor(
    znacka: Trezor<String> = Trezor.Chybi,
    var zapisUspeje: Boolean = true,
    var podpora: Boolean = true,
    /** Jistič PRODUKCE (docs/32 kap. 3.1): skutečný trezor `true`; výchozí `false`, testy PRODUKCE ho zapínají. */
    override val produkcni: Boolean = false,
    /** `true` = jako iPhone (docs/54 R-Z1): každá volba Z v PRODUKCI je neúplná. */
    var staryStav: Boolean = false,
) : ZarizeniTrezor {
    override val muzeVratitStarsiStav: Boolean
        get() {
            hod("muzeVratitStarsiStav")
            return staryStav
        }

    /** Počet odložení vadného stavu a jejich úspěch ([odlozVadnyStav]). */
    var odlozeno = 0
    var odlozitUspeje = true

    /** Těsně před přejmenováním vadného souboru (souběh opravy se zavřením). */
    var priOdlozeni: (() -> Unit)? = null

    /** Jako skutečný trezor: odloží jen vadný stav (`stavyVysledek` = `Nedostupny(KOD_TREZOR_VADNY)`). */
    override fun odlozVadnyStav(prostredi: EetEnvironment): Boolean {
        hod("odlozVadnyStav")
        val vadny = (stavyVysledek as? Trezor.Nedostupny)?.kod == KOD_TREZOR_VADNY
        if (!vadny || !odlozitUspeje) return false
        priOdlozeni?.invoke()
        odlozeno++
        stavyVysledek = null
        stavy[prostredi]?.clear()
        return true
    }

    var znacka: Trezor<String> = znacka
        set(v) {
            field = v
            zapsane.clear()
        }
    private val zapsane = mutableMapOf<EetEnvironment, Trezor<String>>()

    /** Stavy řady podle prostředí v pořadí prvního zápisu. */
    val stavy = mutableMapOf<EetEnvironment, MutableList<StavRady>>()

    /** Přepíše výsledek [stavyRady] (např. `Nedostupny`). */
    var stavyVysledek: Trezor<List<StavRady>>? = null

    /** `false` → [ulozStavRady] vrátí `false` (trvale selhávající zápis stavu, docs/25 kap. 3.4). */
    var zapisStavuUspeje = true

    /** Před vrácením stavů (souběh `nactiJednou`). */
    var priCteniStavu: (() -> Unit)? = null

    /** Na začátku [ulozStavRady] (zaseklý nebo pomalý zápis stavu × `zavri`). */
    var priZapisuStavu: (() -> Unit)? = null

    /** Alias → výsledek [existujeAlias]; neznámý alias = `Nalezeno(false)`. */
    val aliasy = mutableMapOf<String, Trezor<Boolean>>()
    var hazet: Set<String> = emptySet()
    override var prechodneKody: Set<Int> = emptySet()

    var cteniZnacky = 0
    var zapisyZnacky = 0
    var cteniStavu = 0
    var zapisyStavu = 0
    var dotazyAlias = 0
    val zapisy = mutableListOf<Pair<EetEnvironment, String>>()

    /** Před vrácením značky (souběh mezi detekcí a potvrzením). */
    var priCteniZnacky: (() -> Unit)? = null

    /** Při zápisu značky (pořadí audit → trezor). */
    var priZapisuZnacky: (() -> Unit)? = null

    private fun hod(metoda: String) {
        if (metoda in hazet) throw IllegalStateException("Trezor $metoda: $TAJEMSTVI")
    }

    override fun znackaInstalace(prostredi: EetEnvironment): Trezor<String> {
        cteniZnacky++
        priCteniZnacky?.invoke()
        hod("znackaInstalace")
        zapsane[prostredi]?.let { return it }
        return znacka
    }

    override fun ulozZnackuInstalace(prostredi: EetEnvironment, uuid: String): Boolean {
        zapisyZnacky++
        zapisy += prostredi to uuid
        priZapisuZnacky?.invoke()
        hod("ulozZnackuInstalace")
        if (!UUID.matches(uuid)) return false
        if (zapisUspeje) zapsane[prostredi] = Trezor.Nalezeno(uuid)
        return zapisUspeje
    }

    override val podporujeStavRady: Boolean
        get() {
            hod("podporujeStavRady")
            return podpora
        }

    override fun stavyRady(prostredi: EetEnvironment): Trezor<List<StavRady>> {
        cteniStavu++
        priCteniStavu?.invoke()
        hod("stavyRady")
        if (!podpora) return Trezor.Nalezeno(emptyList())
        stavyVysledek?.let { return it }
        return Trezor.Nalezeno(stavy[prostredi].orEmpty().toList())
    }

    @Suppress("ReturnCount") // fake: bez podpory, selhání, zápis
    override fun ulozStavRady(prostredi: EetEnvironment, stav: StavRady): Boolean {
        zapisyStavu++
        priZapisuStavu?.invoke()
        hod("ulozStavRady")
        if (!podpora) return false
        if (!zapisStavuUspeje) return false
        val l = stavy.getOrPut(prostredi) { mutableListOf() }
        val i = l.indexOfFirst { it.rok == stav.rok && it.z == stav.z }
        if (i >= 0) {
            if (stav.posledni > l[i].posledni) l[i] = stav // nikdy nesníží, pořadí prvního zápisu zůstane
        } else {
            l += stav
            while (l.size > ZarizeniTrezor.MAX_STAVU_RADY) l.remove(kVykliditi(l, stav.rok))
        }
        return true
    }

    /** Čas FS (P1 A) podle prostředí; [casFsVysledek] přepíše výsledek čtení. */
    val casyFs = mutableMapOf<EetEnvironment, Long>()
    var casFsVysledek: Trezor<Long>? = null
    var cteniCasuFs = 0

    override fun casFs(prostredi: EetEnvironment): Trezor<Long> {
        cteniCasuFs++
        hod("casFs")
        casFsVysledek?.let { return it }
        return casyFs[prostredi]?.let { Trezor.Nalezeno(it) } ?: Trezor.Chybi
    }

    override fun ulozCasFs(prostredi: EetEnvironment, cas: Long): Boolean {
        hod("ulozCasFs")
        // 1. 1. 2026 00:00 SEČ až 1. 1. 2100 00:00 SEČ (mimo), na Long: `PragueTime.rok` přetéká Int
        if (cas !in 1_767_222_000L until 4_102_441_200L) return false
        casyFs[prostredi] = maxOf(cas, casyFs[prostredi] ?: cas)
        return true
    }

    override fun existujeAlias(alias: String, instalace: String): Trezor<Boolean> {
        dotazyAlias++
        hod("existujeAlias")
        if (!ALIAS.matches(alias)) return Trezor.Nalezeno(false)
        return aliasy[alias] ?: Trezor.Nalezeno(false)
    }

    companion object {
        /**
         * Pořadí vyklízení při stropu (docs/25 kap. 2.2): roky < [rok] − 1 (nejstarší), budoucí > [rok]
         * (nejvzdálenější), pak [rok] − 1; rok zapisované položky nikdy. V rámci roku dříve založená.
         */
        fun kVykliditi(l: List<StavRady>, rok: Int): StavRady = l.filter { it.rok < rok - 1 }.minByOrNull { it.rok }
            ?: l.filter { it.rok > rok }.maxByOrNull { it.rok }
            ?: l.first { it.rok == rok - 1 }

        const val TAJEMSTVI = "/tajna/cesta"
        private val UUID = Regex("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$")
        private val ALIAS = Regex("^eet-(?:pg|prod)-[0-9a-f]{16}$")
    }
}
