package cz.ok3nko.pokladna.nastaveni.uctenka.logo

/** Nejvyšší velikost vybraného souboru loga, který se vůbec přečte (docs/51 kap. 7.1). */
const val LIMIT_SOUBORU_LOGA: Int = 10 * 1024 * 1024

/**
 * Dekódování obrázku loga (docs/51 kap. 7.2). Vstup je nedůvěryhodný soubor od obsluhy: implementace před
 * platformním dekodérem ověří magické bajty (jen PNG a JPEG), rozměry z hlavičky před alokací, dekóduje jen jedno
 * najednou (Mutex) a nikdy nehodí výjimku kromě `CancellationException`. Volá se jen v hlavním procesu a jen při
 * výběru souboru; obnova, vydání ani tisk dekodér nevolají.
 */
interface DekoderObrazku {
    /** `false` (iOS do fáze „iOS release“) → výběr loga se v editoru nezobrazí. */
    val podporovano: Boolean

    /**
     * Dekóduje [bajty] a zmenší je do rámečku loga se zachováním poměru (`PrevodLoga.cilovaVelikost`).
     * Výsledný jas je 8bitový (0 = černá, 255 = bílá), průhlednost na bílé, EXIF orientace použita.
     */
    suspend fun dekoduj(bajty: ByteArray): VysledekDekodovani
}

sealed interface VysledekDekodovani {
    /** [jas] má délku [sirka] × [vyska], řádky shora, bez metadat. */
    class Ok(val sirka: Int, val vyska: Int, val jas: ByteArray) : VysledekDekodovani {
        override fun toString() = "VysledekDekodovani.Ok(${sirka}x$vyska)"
    }

    /** Magické bajty nejsou PNG ani JPEG. */
    data object NepodporovanyFormat : VysledekDekodovani

    /** Hlavička hlásí šířku nebo výšku nad [MezeRozmeru.MAX_STRANA] (2000) bodů. */
    data object PrilisVelkeRozmery : VysledekDekodovani

    /** Jakákoli jiná chyba dekódování (do logu jen typ výjimky). */
    data object Poskozeny : VysledekDekodovani

    /** Dekódování trvalo přes 10 s; nativní volání může dobíhat a drží zámek. */
    data object CasVyprsel : VysledekDekodovani

    /** Předchozí dekódování ještě drží zámek. */
    data object Zaneprazdneno : VysledekDekodovani
}
