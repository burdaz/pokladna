package cz.ok3nko.pokladna.core

import cz.ok3nko.pokladna.core.model.Pokladna
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import kotlin.random.Random

// Veřejné typy volby Z a konfigurace pokladny (docs/25 kap. 2.1, 6). Kontrakt výpisů: toString() bez EIČ,
// instalace, značky a aliasu (bezpecak; VypisyVolbyTest).

/**
 * Údaje pokladny zadané obsluhou (docs/25 kap. 6.5). Tvrdě se kontroluje formát (EIČ, `id_jednotky`, `id_pokl`
 * STRING20, mezní doba 2–20 s, § 19 ZoET); kontrolní součet EIČ a poslední cifra `id_jednotky` jsou jen
 * varování ([VarovaniUdaju]). `toString` bez EIČ.
 */
data class UdajePokladny(val eicPopl: String, val idJednotky: Int, val idPokl: String, val mezniDobaMs: Long) {
    override fun toString() = "UdajePokladny(idJednotky=$idJednotky, idPokl=$idPokl, mezniDobaMs=$mezniDobaMs)"

    companion object {
        /** Abeceda náhodné části výchozího `id_pokl` bez záměnných znaků 0/O, 1/I: `[A-HJ-NP-Z2-9]` (P4 A). */
        const val ABECEDA_ID_POKL = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        private const val PREFIX_ID_POKL = "MOBIL-"
        private const val NAHODNYCH_ZNAKU = 4

        /**
         * Výchozí `id_pokl` (P4 A): `MOBIL-` + 4 náhodné znaky z [ABECEDA_ID_POKL]; obsluha ho smí přepsat. Nikdy
         * se neodvozuje ze Z (docs/24 kap. 14, ke N3) – dvě zařízení se stejným `id_pokl` jsou typická chyba.
         */
        fun vychoziIdPokl(nahoda: Random = Random.Default): String =
            PREFIX_ID_POKL + (1..NAHODNYCH_ZNAKU).map { ABECEDA_ID_POKL[nahoda.nextInt(ABECEDA_ID_POKL.length)] }
                .joinToString("")
    }
}

/**
 * Odpovědi onboardingu PRODUKCE ([K3 A], [K6], docs/24 kap. 14): [drivePouzivano] je povinné, bez výchozí
 * hodnoty. `true` bez ručních údajů = neúplná volba; neúplnou volbu obsluha výslovně potvrdí
 * ([potvrzeniNeuplne]; odchylka 5b, docs/25 kap. 0.9).
 */
class OdpovediOnboardingu(
    val drivePouzivano: Boolean,
    val rucne: RucniVylouceni,
    val potvrzeniNeuplne: Boolean = false,
) {
    override fun toString() =
        "OdpovediOnboardingu(drivePouzivano=$drivePouzivano, $rucne, potvrzeniNeuplne=$potvrzeniNeuplne)"
}

/**
 * Odpovědi volby nového Z (docs/25 kap. 6.3, 6.4): [puvodniProdava] = „Prodává se na původním zařízení dál?“
 * (povinné u klonu – `JINA_INSTALACE`, `ZNACKA_CHYBI`; jinde se nepoužije); [potvrzeniNeuplne] = obsluha výslovně
 * potvrdila neúplnou volbu ([K3 A]).
 */
class OdpovediVolby(val puvodniProdava: Boolean?, val potvrzeniNeuplne: Boolean) {
    override fun toString() = "OdpovediVolby(puvodniProdava=$puvodniProdava, potvrzeniNeuplne=$potvrzeniNeuplne)"
}

/** Varování k údajům pokladny, která obsluha potvrdí (docs/25 kap. 6.5). */
enum class VarovaniUdaju {
    /** EIČ neprojde kontrolním součtem (IČO mod 11, RČ dělitelné 11); FS kontroluje jen strukturu (kontrolor 3). */
    EIC_KONTROLNI_SOUCET,

    /** Poslední cifra `id_jednotky` mimo 1–4 (provozovna nejspíš nepřidělená FS). */
    ID_JEDNOTKY_NEPRIDELENA,

    /** Změna EIČ při neodeslaných tržbách se starým EIČ (`CEKA`/`ODMITNUTA`; kontrolor N2). */
    EIC_NEODESLANE_TRZBY,

    /**
     * EIČ pokladny se liší od EIČ aktivního certifikátu (docs/31 kap. 5.6, docs/25 kap. 17): v `upravPokladnu` při
     * změně EIČ, v `zalozPokladnu` vždy, je-li aktivní certifikát s jiným EIČ. Jen varování s potvrzením.
     */
    EIC_JINY_NEZ_CERTIFIKAT,
}

/** Výsledek volby Z a konfigurace pokladny (docs/25 kap. 2.1, 6). */
sealed interface ZmenaZVysledek {
    /**
     * Zapsáno (commit proběhl – i když volající mezitím zrušil, nebo se DB po commitu zavřela). [znackaZapsana]
     * = `false` → prodej stojí (značka nové instalace čeká, `CEKA_BLOKUJE`), zápis se opakuje.
     */
    data class Zmeneno(val znackaZapsana: Boolean) : ZmenaZVysledek

    /** Volba už neplatí (rozhodnutí, generace volby, rok nebo situace se změnily); nic se nezapsalo. */
    data object Neaktualni : ZmenaZVysledek

    /** Zvolené Z není ve volných Z přepočtených v transakci. */
    data object ZNeniVolne : ZmenaZVysledek

    /** Neúplná volba bez výslovného potvrzení obsluhou ([K3 A]). */
    data object VyzadujePotvrzeni : ZmenaZVysledek

    /**
     * Žádné volné Z (O15, P5 A): prodej stojí, v1 bez únikové cesty – UI ukáže srozumitelnou hlášku a kontakt na
     * podporu.
     */
    data object ZVycerpano : ZmenaZVysledek

    /** Klon s odpovědí „originál prodává dál“: `id_pokl` musí být nové (≠ dosavadní; docs/25 kap. 6.4). */
    data object IdPoklMusiBytNove : ZmenaZVysledek

    /** První konfigurace: čekající značku instalace se nepodařilo zapsat (ř. 7/8 nejdřív značka). */
    data object ZnackaNezapsana : ZmenaZVysledek

    /** [neodeslanych] = počet `CEKA`/`ODMITNUTA` se starým EIČ (jen u [VarovaniUdaju.EIC_NEODESLANE_TRZBY]). */
    data class VyzadujePotvrzeniUdaju(val varovani: Set<VarovaniUdaju>, val neodeslanych: Int = 0) : ZmenaZVysledek

    /** Hodiny nevěrohodné pro volbu (rok mimo rozsah, před časem FS, rok pod potvrzeným rokem odložených DB). */
    data class NeverohodnyCas(val duvod: DuvodNeverohodnehoCasu) : ZmenaZVysledek

    /** Tvrdě neplatné údaje; [pole] = jen názvy polí, nikdy hodnoty. */
    data class NeplatneUdaje(val pole: List<String>) : ZmenaZVysledek

    /** Operace v tomto prostředí, režimu nebo stavu nejde (PLAYGROUND `zvolZ`, pokladna už existuje …). */
    data object Nepovoleno : ZmenaZVysledek

    data object Zavreno : ZmenaZVysledek

    /** Chyba programu; [typ] = jen název třídy výjimky. */
    data class Chyba(val typ: String) : ZmenaZVysledek
}

/**
 * Konfigurace pokladny (docs/25 kap. 6.5, 9). Z se mění **jen přes volbu** (`zalozPokladnu`, `PokladnaCore.zvolZ`;
 * DB triggery odmítnou změnu bez auditu). PLAYGROUND: `zalozPokladnu(null, …, z = 0)`; `JEN_OVERENI` jen konfigurace.
 */
interface KonfiguracePokladny {
    /**
     * Aktuální pokladna: `Ok(null)` = nenakonfigurováno; chyba čtení (zavřená DB, I/O) = `DbNedostupna`/`Chyba`,
     * nikdy výjimka ani `null` (precedent docs/25 kap. 0.8, oponent S2; review 5b oponent D4).
     */
    suspend fun pokladna(): ProdejVysledek<Pokladna?>

    /**
     * První konfigurace (docs/25 kap. 6.5). PRODUKCE: [volba] z `nactiVolbuZ` (bez rozhodnutí, nebo rozhodnutí
     * `NOVA_DB`), Z z volných Z přepočtených v transakci, odpovědi onboardingu povinné. PLAYGROUND: `volba = null`,
     * `z = 0`.
     */
    suspend fun zalozPokladnu(
        volba: VolbaZVysledek.Volba?,
        udaje: UdajePokladny,
        z: Int,
        onboarding: OdpovediOnboardingu,
        potvrzenaVarovani: Set<VarovaniUdaju>,
    ): ZmenaZVysledek

    /** Úprava údajů bez Z (audit jen názvů změněných polí, docs/25 kap. 6.5). */
    suspend fun upravPokladnu(udaje: UdajePokladny, potvrzenaVarovani: Set<VarovaniUdaju>): ZmenaZVysledek
}
