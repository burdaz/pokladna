package cz.ok3nko.pokladna.core.uctenka

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypTrzby

// Model účtenky (docs/34 kap. 6). Všechny typy mají `toString` bez citlivých údajů (U16): do logu patří jen id tržby
// a číslo dokladu.

/**
 * Údaje dokladu pro účtenku. EET údaje (stav, POK, EIČ, jednotka, pokladna) jsou z posledního článku řetězce nápravy,
 * číslo, datum a rozpad platby z kořene (U21).
 */
data class DokladUctenky(
    val trzbaId: TrzbaId,
    val typ: TypTrzby,
    val prostredi: EetEnvironment,
    val poradCis: String,
    /** `dat_trzby`, epoch s. */
    val datTrzby: Long,
    val celkem: Halere,
    val hotove: Halere,
    val qr: Halere,
    /** Snímek z tržby; na účtenku se nikdy netiskne (docs/34 kap. 9.3). */
    val eicPopl: String,
    val idJednotky: Int,
    val idPokl: String,
    val stavEet: StavEet,
    val pok: String?,
    val puvodniPoradCis: String?,
    /** VS, kterým zákazník platil QR, je-li jiný než číslo dokladu (U22). */
    val vsPlatby: String?,
) {
    override fun toString() = "DokladUctenky(trzba=${trzbaId.hodnota}, poradCis=$poradCis)"
}

/** Řádek dokladu. [mnozstviTisicin] = množství × 1000. */
data class PolozkaUctenky(
    val nazev: String,
    val mnozstviTisicin: Long,
    val cenaJednotkova: Halere,
    val cenaCelkem: Halere,
) {
    override fun toString() = "PolozkaUctenky"
}

/** Aktuální údaje prodejce (U2). */
data class ProdejceUctenky(
    val jmeno: String,
    val ico: String?,
    val adresa: String,
    val provozovna: String?,
    val paticka: String?,
    /** `prodejce.vychozi_popis`: návrh popisu sortimentu u tržby bez položek. */
    val vychoziPopis: String? = null,
) {
    override fun toString() = "ProdejceUctenky"
}

/**
 * Vše, z čeho se účtenka sestaví. [poradi] = pořadí vydání (od 1), [jeKopie] podle U3. [popisSortimentu] =
 * popis zadaný při prvním vydání (tržba bez položek).
 */
data class Vydani(
    val poradi: Int,
    val jeKopie: Boolean,
    val doklad: DokladUctenky,
    val polozky: List<PolozkaUctenky>,
    val prodejce: ProdejceUctenky,
    val popisSortimentu: String?,
    /** Vlastní texty účtenky (docs/51); [VzhledUctenky.ZADNY] = žádné (zkouška, starší volající). */
    val vzhled: VzhledUctenky = VzhledUctenky.ZADNY,
) {
    override fun toString() = "Vydani(trzba=${doklad.trzbaId.hodnota}, poradi=$poradi, kopie=$jeKopie)"
}

/** Zarovnání řádku s textem. */
enum class Zarovnani { VLEVO, STRED, VPRAVO }

/** Sestavená účtenka: řádky nezávislé na šířce (zalamuje až [Rozvrzeni]). */
class Uctenka(val radky: List<Radek>) {
    override fun toString() = "Uctenka(radku=${radky.size})"
}

/** Strukturovaný řádek účtenky; texty jsou už hotové (formátované částky, popisky z [TextyUctenky]). */
sealed interface Radek {
    class Nadpis(val text: String) : Radek {
        override fun toString() = "Radek.Nadpis"
    }

    class Text(
        val text: String,
        val zarovnani: Zarovnani = Zarovnani.VLEVO,
        val tucne: Boolean = false,
        val velikost: VelikostTextu = VelikostTextu.M,
    ) : Radek {
        override fun toString() = "Radek.Text"
    }

    /** Popis vlevo, hodnota vpravo (na jednom řádku, nevejdou-li se, hodnota na dalším). */
    class Hodnota(val popis: String, val hodnota: String, val tucne: Boolean = false) : Radek {
        override fun toString() = "Radek.Hodnota"
    }

    /** Název přes celou šířku, [detail] (např. `2 × 180,00`) a [castka] vpravo. */
    class Polozka(val nazev: String, val detail: String?, val castka: String) : Radek {
        override fun toString() = "Radek.Polozka"
    }

    /** Kód (POK) – zalamuje se jen za `-`. */
    class Kod(val popis: String, val kod: String) : Radek {
        override fun toString() = "Radek.Kod"
    }

    class Upozorneni(val text: String) : Radek {
        override fun toString() = "Radek.Upozorneni"
    }

    data object Oddelovac : Radek

    /** Logo prodejce, vždy na střed (docs/51 kap. 5). */
    class Obrazek(val logo: LogoUctenky) : Radek {
        override fun toString() = "Radek.Obrazek"
    }
}

/** Velikost vlastního textu účtenky (docs/51 kap. 3); `M` je dnešní běžné písmo. */
enum class VelikostTextu { S, M, L }

/**
 * Odstavec vlastního textu: [text] 1–200 znaků z [ZnakyUctenky], LF = tvrdé zalomení. `toString` neobsahuje text
 * (může nést kontaktní údaje, U16).
 */
data class OdstavecTextu(
    val text: String,
    val velikost: VelikostTextu = VelikostTextu.M,
    val tucne: Boolean = false,
    val zarovnani: Zarovnani = Zarovnani.STRED,
) {
    override fun toString() = "OdstavecTextu(znaku=${text.length}, $velikost, tucne=$tucne, $zarovnani)"
}

/**
 * Vlastní vzhled účtenky: texty na konci ([konec]), [logo] na začátku a příznaky poškození: [poskozeno] (uložený text
 * se nedal přečíst, konec je prázdný, bez záložní hodnoty, docs/51 kap. 4.3) a [poskozeneLogo] (uložené logo se
 * nedalo přečíst, [logo] je `null`). Obě poškození jsou nezávislá. Běžná třída se strukturním `equals`. `toString`
 * bez textů a obsahu loga.
 */
class VzhledUctenky(
    konec: List<OdstavecTextu>,
    val poskozeno: Boolean = false,
    val logo: LogoUctenky? = null,
    val poskozeneLogo: Boolean = false,
) {
    /** Obranná kopie: seznam se nedá změnit zvenčí. */
    val konec: List<OdstavecTextu> = konec.toList()

    override fun equals(other: Any?): Boolean = this === other ||
        (
            other is VzhledUctenky && konec == other.konec && poskozeno == other.poskozeno && logo == other.logo &&
                poskozeneLogo == other.poskozeneLogo
            )

    override fun hashCode(): Int =
        31 * (31 * (31 * konec.hashCode() + poskozeno.hashCode()) + (logo?.hashCode() ?: 0)) + poskozeneLogo.hashCode()

    override fun toString() = "VzhledUctenky(odstavcu=${konec.size}, poskozeno=$poskozeno, logo=${logo != null}, " +
        "poskozeneLogo=$poskozeneLogo)"

    companion object {
        /** Žádné vlastní texty, nic poškozeno. */
        val ZADNY = VzhledUctenky(emptyList(), false)
    }
}
