package cz.ok3nko.pokladna.obnova

import cz.ok3nko.pokladna.core.zaloha.DuvodNelzeObnovit
import cz.ok3nko.pokladna.core.zaloha.ObnovaVysledek

/** Druh selhání obnovy; UI skládá větu z resources (docs/43 kap. 2.8 a 4). */
enum class DruhChybyObnovy {
    /** Soubor se nepodařilo přečíst (nebo výběr vrátil cizí/vlastní umístění). */
    SOUBOR_NEPRECTEN,

    /** Soubor je delší než 64 MiB. */
    SOUBOR_PRILIS_VELKY,

    /** Volné místo nestačí ([ChybaObnovy.chybiMb]). */
    MALO_MISTA,

    /** Záloha překračuje limit formátu (manifest, DB, počet položek). */
    PRILIS_VELKA,

    /** Soubor není záloha této aplikace, nebo je poškozený (ZIP, manifest, kontrolní součty). */
    NEPLATNY_FORMAT,

    /** Záloha je z novější verze aplikace. */
    NOVEJSI_VERZE,

    /** Záloha je ze starší verze schématu (migrace zatím není). */
    STARSI_SCHEMA,

    /** Záloha je z jiného prostředí (zkušební × ostrý provoz). */
    JINE_PROSTREDI,

    /** Obsah zálohy neprošel kontrolou (evidence je porušená nebo upravená). */
    KONTROLA_SELHALA,

    /** Záloha je z telefonu bez nastavené pokladny. */
    BEZ_POKLADNY,

    /** V tomto telefonu už jsou tržby nebo číselná řada. */
    EVIDENCE_NENI_PRAZDNA,

    /** V tomto telefonu je příznak poškození nebo odkládání databáze; nejdřív musí proběhnout běžné otevření. */
    PRIZNAK_POSKOZENI,

    /** Čtení souboru trvalo příliš dlouho. */
    CASOVY_LIMIT,

    /** Tato platforma obnovu zatím neumí. */
    NEPODPOROVANO,

    /** Neočekávaná chyba při načtení a ověření zálohy. */
    CHYBA,

    /** Neočekávaná chyba při obnově: evidence nemusí být beze změny, může být i už obnovená. */
    CHYBA_PRI_OBNOVE,

    /** Záloha je v telefonu, ale evidence se po výměně neotevřela: neprodávat, aplikaci zavřít a otevřít. */
    EVIDENCE_NEOTEVRENA,
}

/**
 * Selhání obnovy pro UI; [chybiMb] jen u [DruhChybyObnovy.MALO_MISTA]. [poVymene] = výsledek vznikl až v krocích
 * 4–6 (DB mohla být zavřena a znovu otevřena, stav evidence se mohl změnit): Zpět pak vede na Start, ne na předchozí
 * obrazovku. Žádná cesta, název souboru ani výjimka.
 */
class ChybaObnovy(val druh: DruhChybyObnovy, val chybiMb: Long = 0, val poVymene: Boolean = false) {
    override fun toString(): String = "ChybaObnovy($druh)"
}

private const val BAJTU_V_MB = 1_000_000L

/**
 * Převod výsledku `core` na chybu UI; [priObnove] = výsledek kroků 4–6 (neočekávaná chyba a vypršený čas pak mají
 * vlastní text o stavu evidence). `Ok` se sem nedostane.
 */
@Suppress("CyclomaticComplexMethod") // jedna větev na každý výsledek `ObnovaVysledek`
internal fun ObnovaVysledek<*>.naChybu(priObnove: Boolean): ChybaObnovy = when (this) {
    is ObnovaVysledek.Ok -> ChybaObnovy(DruhChybyObnovy.CHYBA)

    ObnovaVysledek.Nepodporovano -> ChybaObnovy(DruhChybyObnovy.NEPODPOROVANO)

    // zaokrouhleno nahoru, ať uživatel uvolní dost
    is ObnovaVysledek.MaloMista ->
        ChybaObnovy(DruhChybyObnovy.MALO_MISTA, (chybiBajtu + BAJTU_V_MB - 1) / BAJTU_V_MB)

    ObnovaVysledek.PrilisVelka -> ChybaObnovy(DruhChybyObnovy.PRILIS_VELKA)

    is ObnovaVysledek.NeplatnyFormat -> ChybaObnovy(DruhChybyObnovy.NEPLATNY_FORMAT)

    ObnovaVysledek.NovejsiVerze -> ChybaObnovy(DruhChybyObnovy.NOVEJSI_VERZE)

    is ObnovaVysledek.StarsiSchema -> ChybaObnovy(DruhChybyObnovy.STARSI_SCHEMA)

    ObnovaVysledek.JineProstredi -> ChybaObnovy(DruhChybyObnovy.JINE_PROSTREDI)

    is ObnovaVysledek.KontrolaSelhala -> ChybaObnovy(DruhChybyObnovy.KONTROLA_SELHALA)

    ObnovaVysledek.BezPokladny -> ChybaObnovy(DruhChybyObnovy.BEZ_POKLADNY)

    is ObnovaVysledek.NelzeObnovit -> ChybaObnovy(
        when (duvod) {
            DuvodNelzeObnovit.EVIDENCE_NENI_PRAZDNA -> DruhChybyObnovy.EVIDENCE_NENI_PRAZDNA
            DuvodNelzeObnovit.PRIZNAK_POSKOZENI -> DruhChybyObnovy.PRIZNAK_POSKOZENI
        },
    )

    ObnovaVysledek.CasovyLimit ->
        ChybaObnovy(if (priObnove) DruhChybyObnovy.CHYBA_PRI_OBNOVE else DruhChybyObnovy.CASOVY_LIMIT)

    is ObnovaVysledek.Chyba ->
        ChybaObnovy(if (priObnove) DruhChybyObnovy.CHYBA_PRI_OBNOVE else DruhChybyObnovy.CHYBA)
}
