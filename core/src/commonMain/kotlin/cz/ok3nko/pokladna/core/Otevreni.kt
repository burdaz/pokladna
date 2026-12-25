package cz.ok3nko.pokladna.core

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.NeshodaPragmy
import cz.ok3nko.pokladna.core.db.RezimDb

// Veřejné typy otevření DB (docs/22 kap. 2.1). Kontrakt výpisů: toString() výsledků a upozornění
// neobsahuje cestu, instalaci, značku ani otisk (bz N-d, pož. 5; hlídá VypisyTest).

/** Krok 6 (docs/16 kap. 3.5): produkční DB se nezakládá potichu. */
enum class Zalozeni {
    /** Chybějící DB → `Chybi`, nic nevznikne (PRODUKCE před onboardingem). */
    NEZAKLADAT,

    /** Chybějící DB se založí (playground, `JEN_OVERENI`, PRODUKCE po onboardingu). */
    ZALOZIT,
}

/** Krok 4: `quick_check` podle pravidel (po migraci synchronně, jinak na pozadí), nebo vždy synchronně. */
enum class KontrolaDb {
    PODLE_PRAVIDEL,

    /** Výchozí hodnota se přepne, pokud měření ukáže < 100 ms na Androidu 12 (docs/22 kap. 3.4). */
    VZDY_SYNCHRONNE,
}

/** Zdraví otevřené DB (N-3): `POSKOZENA` → UI zastaví prodej i frontu; `ZAVRENA` po `zavri()`. */
enum class ZdraviDb { OK, POSKOZENA, ZAVRENA }

/** Výsledek `PokladnaCore.otevri` (docs/22 kap. 2.1, mapování kap. 4). */
sealed interface OtevreniVysledek {
    /** [upozorneni] = `core.upozorneni.value` v okamžiku otevření. */
    data class Ok(val core: PokladnaCore, val upozorneni: List<UpozorneniPriOtevreni>) : OtevreniVysledek

    /** iOS před prvním odemčením: nic se nezakládá ani nepřejmenovává (N-1). */
    data object NedostupnaDoOdemceni : OtevreniVysledek

    /**
     * DB byla odložena jako [odlozenySoubor] (název, ne cesta). `odlozeniDokonceno = false`: příznak
     * zůstal a další otevření odložení dokončí.
     */
    data class Poskozena(val odlozenySoubor: String, val odlozeniDokonceno: Boolean) : OtevreniVysledek

    /**
     * I/O a ostatní chyby bez poškození ([kod] = primární kód SQLite nebo 3/10 u chyb souborů): nic neměnit,
     * zkusit později. [cekaPriznak] = `true`: na disku zůstal příznak poškození `ZJISTENO` a kontrola po něm
     * neproběhla nebo se nepotvrdila (op nový 1) – trvalá chyba čtení (např. READONLY_ROLLBACK u horkého
     * žurnálu) se jinak opakuje bez východu; UI (PR 7) nabídne výslovné odložení obsluhou s auditem, nikdy
     * automaticky (docs/22 kap. 15).
     */
    data class ChybaIo(val kod: Int, val cekaPriznak: Boolean = false) : OtevreniVysledek

    /** DB neexistuje a zakládat se nemá; [odlozene] = dříve odložené soubory (signál „DB se používala“). */
    data class Chybi(val odlozene: List<String>, val prazdnySouborExistoval: Boolean) : OtevreniVysledek

    data class NovejsiSchema(val verze: Long) : OtevreniVysledek

    /** Migrace se vrátila (rollback); DB zůstala ve verzi [z], snímek před migrací zůstává. */
    data class MigraceSelhala(val z: Long, val na: Long) : OtevreniVysledek

    data class NesouladProstredi(val vDb: EetEnvironment) : OtevreniVysledek

    /** [Q2 A]: plná shoda režimu, ověřená před migrací i u instance z registru. */
    data class NesouladRezimu(val vDb: RezimDb) : OtevreniVysledek

    data class NevhodnaPlatforma(val neshody: List<NeshodaPragmy>) : OtevreniVysledek

    /**
     * Objekty schématu neodpovídají otisku (pozměněná DB nebo chyba aplikace); `quick_check` prošel (docs/32
     * kap. 5.3). Nic se nezapsalo ani nepřesunulo; trvalý záznam neshody je mimo DB. [verze] = ověřovaná verze
     * schématu, [rozdilu] = počet rozdílných objektů (bez názvů).
     */
    data class SchemaNeodpovida(val verze: Long, val rozdilu: Int) : OtevreniVysledek

    /** [Q10 A]: chyba programu; [typ] = jen název třídy výjimky, bez zprávy. Soubory beze změny. */
    data class NeocekavanaChyba(val typ: String) : OtevreniVysledek
}

/** Upozornění při otevření (docs/22 kap. 2.1): trvalá ([trvale]) se odvozují při každém otevření, jednorázová drží do `potvrd`. */
sealed interface UpozorneniPriOtevreni {
    /** Trvalé: nedokončená QR platba (číslo přidělené, rezervace otevřená). */
    data class NedokoncenaQr(val poradCis: String, val pridelen: Long, val castkaQr: Long?, val celkem: Long?) :
        UpozorneniPriOtevreni

    /** Trvalé: odložené (poškozené) DB tohoto prostředí; v PRODUKCI kritické – mohou obsahovat tržby `CEKA` (kap. 6.6). */
    data class OdlozeneDb(val nazvy: List<String>) : UpozorneniPriOtevreni

    /** Jednorázové: pokusy `PROBIHA` z minulého běhu změněné na `PRERUSENO` (krok 8). */
    data class PrerusenePokusy(val pocet: Int) : UpozorneniPriOtevreni

    /** Jednorázové: proběhla migrace, [snimek] = název snímku před migrací. */
    data class Migrace(val z: Long, val na: Long, val snimek: String) : UpozorneniPriOtevreni

    /**
     * [Q1 A]: příznak poškození, `integrity_check` prošel. `opakovane = false` = jednorázové (do `potvrd`);
     * `opakovane = true` = **trvalé**, odvozené při každém otevření z `udalost`: ≥ 2× `POSKOZENI_NEPOTVRZENO`
     * za posledních 30 dní (čas v budoucnosti se počítá do okna); zmizí samo, až v okně zbude < 2.
     */
    data class PoskozeniNepotvrzeno(val opakovane: Boolean) : UpozorneniPriOtevreni

    /**
     * TRVALÉ (z posledního běhu kroku 7, docs/24 kap. 2.1): trezor nedostupný, detekce neúplná. [dlouhodobe] =
     * [K5 A] chyba trvá > 72 h (kritické upozornění); [blokuje] = navíc evidence neprázdná a kód není známý
     * přechodný → prodej stojí, odesílání a doslání běží.
     */
    data class TrezorNedostupny(val kod: Int, val dlouhodobe: Boolean = false, val blokuje: Boolean = false) :
        UpozorneniPriOtevreni

    /**
     * TRVALÉ: značka instalace není zapsaná (docs/24 kap. 7.1). [blokuje] = `true` u ř. 7/8 (první konfigurace
     * pokladny stojí), po vyřešení rozhodnutí a po potlačení (prodej stojí) a [K5 A] po > 72 h; `false` u ř. 9
     * (jen opakovat). Zápis se zkouší při každém `otevri`.
     */
    data class ZnackaNezapsana(val blokuje: Boolean) : UpozorneniPriOtevreni

    /**
     * TRVALÉ (docs/25 kap. 0.9, Q4 A): QR propadlá po restartu řady, u které obsluha stiskla Zaplaceno, čeká na
     * rozhodnutí – zaevidovat (`ProdejService.zaevidujPropadlouQr`) nebo odmítnout (`odmitniPropadlouQr`). Odvozuje se
     * z DB, takže přežije restart aplikace.
     */
    data class PropadlaQrPoRestartu(val poradCis: String, val pridelen: Long, val castkaQr: Long, val celkem: Long) :
        UpozorneniPriOtevreni

    /**
     * TRVALÉ (docs/43 kap. 2.4): QR zaplacená před restartem řady starého telefonu a propadlá obnovou ze zálohy čeká na
     * rozhodnutí – zaevidovat (`ProdejService.zaevidujQrPoObnove`) nebo odmítnout (`odmitniQrPoObnove`). [castka] =
     * celá částka tržby (haléře), [cas] = čas stisku „Zaplaceno“. Odvozuje se z `obnova.zaplacene_qr`, takže přežije
     * restart aplikace; nevyřízená položka brání úplnému ročnímu exportu (`PrekazkaUplnosti.NEVYRIZENA_QR`).
     */
    data class ZaplacenaQrPoObnove(val poradCis: String, val castka: Long, val cas: Long) : UpozorneniPriOtevreni

    /**
     * TRVALÉ (docs/28 kap. 13.4 [D]): první přijetí FS po potvrzení času obsluhou ukázalo odchylku hodin > 600 s
     * (`ODCHYLKA_CASU(zdroj=POTVRZENI)`); zmizí po přijetí se shodným časem. Odvozuje se z DB.
     */
    data object OdchylkaPoPotvrzeniCasu : UpozorneniPriOtevreni

    /**
     * TRVALÉ, kritické, jen PRODUKCE na iOS (docs/54 kap. 7.3, R-Z2): adresář DB nejde vyloučit ze zálohy telefonu ani
     * po opravě. Obnova telefonu by vrátila starou DB i s odpovídajícím trezorem a řada by pokračovala od zálohy
     * (duplicitní čísla). Prodej neblokuje; ověřuje se při každém `otevri`.
     */
    data object DbVZalozeTelefonu : UpozorneniPriOtevreni

    val trvale: Boolean
        get() = this is NedokoncenaQr || this is OdlozeneDb || (this is PoskozeniNepotvrzeno && opakovane) ||
            this is TrezorNedostupny || this is ZnackaNezapsana || this is PropadlaQrPoRestartu ||
            this is ZaplacenaQrPoObnove || this is OdchylkaPoPotvrzeniCasu ||
            this is DbVZalozeTelefonu
}
