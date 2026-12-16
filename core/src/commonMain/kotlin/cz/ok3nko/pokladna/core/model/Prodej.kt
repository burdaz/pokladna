package cz.ok3nko.pokladna.core.model

import kotlin.jvm.JvmInline

// Veřejné typy prodeje (docs/25 kap. 2.1). Částky v haléřích, čas v s od epochy.

/** Id tržby (`trzba.id`). */
@JvmInline
value class TrzbaId(val hodnota: Long)

/** Částka v haléřích; v EET `|h| < 10^10` (EetFormat). */
@JvmInline
value class Halere(val hodnota: Long)

/** Id předvolby (`predvolba.id`, docs/35 kap. 4). */
@JvmInline
value class PredvolbaId(val hodnota: Long)

/**
 * Položka prodeje. [mnozstviTisicin] = množství × 1000 (1 ks = 1000); [cenaCelkem] = `m × cena / 1000`
 * zaokrouhlené na haléře (polovina od nuly), kontroluje `core` (docs/25 kap. 5.1). [predvolba] = volitelná vazba
 * na předvolbu pro přehledy (docs/35 kap. 3.3); název a cena jsou snímek v položce, vazba je nemění. Neexistující nebo
 * nekladné id = `ChybaVstupu.Polozka(index)`, nikdy tichý zápis bez vazby.
 */
data class NovaPolozka(
    val nazev: String,
    val mnozstviTisicin: Long,
    val cenaJednotkova: Halere,
    val cenaCelkem: Halere,
    val predvolba: PredvolbaId? = null,
)

/** Rozdíl skutečně přijaté částky proti součtu položek (docs/03 1.3, 2.3, 2.4); jen hotovostní část. */
sealed interface Doplnek {
    /** Částku spočítá `core`: celá hotovostní částka na celé Kč, polovina od nuly (symetricky), |x| ≤ 50 hal. */
    data object Zaokrouhleni : Doplnek

    /** Spropitné ([castka] > 0) v hotovosti; u QR nejvýš hotovostní část, u storna není. */
    data class Spropitne(val castka: Halere) : Doplnek
}

/** Způsob vrácení peněz při stornu (rozpad `castka_hotove` / `castka_qr`). */
enum class ZpusobVraceni { HOTOVE, PREVOD }

/**
 * Údaje pokladny pro Data tržby (docs/25 kap. 2.1). Konstruktor `internal`: vzniká jen v `core` z DB.
 * `toString` bez EIČ.
 */
class Pokladna internal constructor(
    val eicPopl: String,
    val idJednotky: Int,
    val idPokl: String,
    val z: Int,
    val mezniDobaMs: Long,
) {
    override fun toString() = "Pokladna(idJednotky=$idJednotky, idPokl=$idPokl, z=$z)"
}
