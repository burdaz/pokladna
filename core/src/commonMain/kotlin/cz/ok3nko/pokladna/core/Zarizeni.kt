package cz.ok3nko.pokladna.core

// Veřejné typy kroku 7 – detekce klonu instalace a restartu řady (docs/24 kap. 2.1). Kontrakt výpisů:
// toString() bez značky, instalace, aliasu, podkladu, `situace` a cest (bz N1; VypisyZarizeniTest).

/** Důvod rozhodnutí o zařízení (docs/24 kap. 4; `NOVA_DB` se vyhodnocuje jako první). */
enum class DuvodRozhodnuti { NOVA_DB, JINA_INSTALACE, ZNACKA_CHYBI, RESTART_RADY }

/** Rozdíl řady (rok, Z) mezi DB ([vDb], `null` = řada v DB chybí) a trezorem ([vTrezoru]). */
data class RozdilRady(val rok: Int, val z: Int, val vDb: Long?, val vTrezoru: Long)

/**
 * Rozhodnutí o zařízení (docs/24 kap. 2.1): v PRODUKCI zastaví prodej (PR 5) do vyřešení, frontu nikdy.
 * Záměrně ne `data class`: identita (`===`) je součást kontraktu (`nactiVolbuZ`, `potvrdPuvodniTelefon`).
 *
 * @property rok aktuální rok podle hodin; `null` = hodiny nevěrohodné
 * @property aktualniZ `pokladna.cislo_zarizeni`; `null` = nenakonfigurováno
 * @property rozdily jen u [DuvodRozhodnuti.RESTART_RADY]
 * @property trezorNedostupny `NOVA_DB` při nedostupném trezoru (detekce neúplná)
 * @property puvodniTelefonPovolen [K1 A]: jen `ZNACKA_CHYBI` na Androidu – nikdy jako výchozí volba
 */
class RozhodnutiZarizeni internal constructor(
    val duvod: DuvodRozhodnuti,
    val rok: Int?,
    val aktualniZ: Int?,
    val rozdily: List<RozdilRady>,
    val trezorNedostupny: Boolean,
    val puvodniTelefonPovolen: Boolean,
    /** 16 hex (docs/24 kap. 7.3); nikdy do výpisu ani logu. */
    internal val situace: String,
) {
    /** Stejná situace (docs/24 kap. 8, op N-N1): nová instance vzniká jen při změně. */
    internal fun stejne(jine: RozhodnutiZarizeni): Boolean = duvod == jine.duvod && situace == jine.situace &&
        rozdily == jine.rozdily && trezorNedostupny == jine.trezorNedostupny

    override fun toString() =
        "RozhodnutiZarizeni($duvod, rok=$rok, z=$aktualniZ, rozdily=${rozdily.size}, trezor=${!trezorNedostupny})"
}

/** Výsledek `PokladnaCore.potvrdPuvodniTelefon` (docs/24 kap. 7.2). */
sealed interface PotvrzeniZarizeni {
    /** [znackaZapsana] = `false` → prodej stojí (značka čeká), zápis se opakuje; po restartu otázka znovu. */
    data class Potvrzeno(val znackaZapsana: Boolean) : PotvrzeniZarizeni

    /** Rozhodnutí už neplatí (`r !==` aktuální, nebo se změnil důvod či situace); nic se nezapsalo. */
    data object Neaktualni : PotvrzeniZarizeni

    /** DB zavřená; nic se nezapsalo. */
    data object Zavreno : PotvrzeniZarizeni

    /** Jiná výjimka; [typ] = jen název třídy (jako docs/22 Q10 A). */
    data class Chyba(val typ: String) : PotvrzeniZarizeni
}
