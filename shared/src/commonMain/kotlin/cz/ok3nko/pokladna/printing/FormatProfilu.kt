package cz.ok3nko.pokladna.printing

/**
 * Formát souboru profilu (docs/47 kap. 7.3): řádky `klic=hodnota` v UTF-8, první `verze=1`. Neznámé klíče se
 * ignorují, jakákoli chyba (duplicitní klíč, rozsah, tvar adresy, neúplné `ble`) znamená `null`.
 *
 * **Výjimka:** klíče `potvrzujeKonec` a `posunEscJ` (docs/47 kap. 13.4) jsou nepovinné a neznámá nebo chybějící
 * hodnota dá výchozí, ne `null` profilu. Budoucí hodnoty (např. jednotky `ESC J`) tak ve starší verzi nesmažou
 * tiskárnu. `posunEscJ` se porovnává přesně s `name`, `potvrzujeKonec` je `true`, jinak `false`. Duplicitní klíč
 * dá `null` jako u ostatních.
 */
object FormatProfilu {
    const val MAX_BAJTU = 4 * 1024

    private const val BITU = 8
    private val reMac = Regex("^[0-9A-F]{2}(:[0-9A-F]{2}){5}$")
    private val reUuid = Regex("^[0-9A-Fa-f]{8}(-[0-9A-Fa-f]{4}){3}-[0-9A-Fa-f]{12}$")
    private val reCislo = Regex("^[0-9]{1,9}$")
    private val TYPY_ADRESY = 0..1
    private val BPS = 1..100_000_000

    fun zakoduj(p: ProfilTiskarny): ByteArray = buildString {
        fun radek(k: String, h: Any) = append(k).append('=').append(h).append('\n')
        radek("verze", p.verze)
        radek("druh", p.druh.name)
        radek("adresa", p.adresa)
        p.typAdresyLe?.let { radek("typAdresyLe", it) }
        radek("nazev", ocistiNazev(p.nazev))
        radek("sirkaBodu", p.sirkaBodu)
        radek("znakuNaRadek", p.znakuNaRadek)
        radek("paketB", p.paketB)
        radek("prodlevaMs", p.prodlevaMs)
        radek("dotiskNavicMs", p.dotiskNavicMs)
        radek("rezim", p.rezim.name)
        radek("prikazRastru", p.prikazRastru.name)
        radek("preskakovatPrazdne", p.preskakovatPrazdne)
        p.ble?.let {
            radek("ble.sluzba", it.sluzba)
            radek("ble.charakteristika", it.charakteristika)
            radek("ble.sOdezvou", it.sOdezvou)
        }
        radek("overeno", p.overeno)
        radek("mozneRozpracovano", p.mozneRozpracovano)
        p.zmerenoBps?.let { radek("zmerenoBps", it) }
        radek("potvrzujeKonec", p.potvrzujeKonec)
        radek("posunEscJ", p.posunEscJ.name)
    }.encodeToByteArray()

    /** Zapsaný profil půjde zase načíst; úložiště to ověří před zápisem. */
    fun jePlatny(p: ProfilTiskarny): Boolean = dekoduj(zakoduj(p)) != null

    @Suppress("ReturnCount") // limit, text a obsah
    fun dekoduj(bajty: ByteArray): ProfilTiskarny? {
        if (bajty.size > MAX_BAJTU) return null
        val pole = text(bajty)?.let(::rozdel) ?: return null
        return try {
            Cteni(pole).profil()
        } catch (@Suppress("SwallowedException") e: NeplatnyProfil) {
            null
        }
    }

    private fun text(bajty: ByteArray): String? = try {
        bajty.decodeToString(throwOnInvalidSequence = true)
    } catch (@Suppress("SwallowedException") e: CharacterCodingException) {
        null
    }

    /** Dělí na první `=`; duplicitní klíč, řádek bez `=` nebo jiný první řádek než `verze` = `null`. */
    @Suppress("ReturnCount") // jedna kontrola = jeden návrat
    private fun rozdel(text: String): Map<String, String>? {
        val pole = mutableMapOf<String, String>()
        val radky = text.split('\n').map { it.removeSuffix("\r") }.filter { it.isNotEmpty() }
        if (radky.firstOrNull()?.startsWith("verze=") != true) return null
        for (r in radky) {
            val i = r.indexOf('=')
            if (i < 0) return null
            val klic = r.substring(0, i)
            if (klic in pole) return null
            pole[klic] = r.substring(i + 1)
        }
        return pole
    }

    private class NeplatnyProfil : Exception()

    private class Cteni(private val pole: Map<String, String>) {
        fun profil(): ProfilTiskarny {
            cislo("verze", ProfilTiskarny.VERZE..ProfilTiskarny.VERZE)
            val druh = vycet("druh", DruhPripojeni.entries)
            val adresa = text("adresa")
            overit(reMac.matches(adresa) || (druh == DruhPripojeni.BLE && reUuid.matches(adresa)))
            val sirka = cislo("sirkaBodu", ProfilTiskarny.SIRKA_MIN..ProfilTiskarny.SIRKA_MAX)
            overit(sirka % BITU == 0)
            return ProfilTiskarny(
                druh = druh,
                adresa = adresa,
                typAdresyLe = pole["typAdresyLe"]?.let { cislo("typAdresyLe", TYPY_ADRESY) },
                nazev = ocistiNazev(text("nazev")),
                sirkaBodu = sirka,
                znakuNaRadek = cislo("znakuNaRadek", ProfilTiskarny.ZNAKU_MIN..ProfilTiskarny.ZNAKU_MAX),
                paketB = cislo("paketB", ProfilTiskarny.PAKET_MIN..ProfilTiskarny.PAKET_MAX),
                prodlevaMs = cislo("prodlevaMs", 0..ProfilTiskarny.PRODLEVA_MAX),
                dotiskNavicMs = cislo("dotiskNavicMs", 0..ProfilTiskarny.DOTISK_NAVIC_MAX),
                rezim = vycet("rezim", RezimTisku.entries),
                prikazRastru = vycet("prikazRastru", PrikazRastru.entries),
                preskakovatPrazdne = ano("preskakovatPrazdne"),
                ble = ble(druh),
                overeno = ano("overeno"),
                mozneRozpracovano = ano("mozneRozpracovano"),
                zmerenoBps = pole["zmerenoBps"]?.let { cislo("zmerenoBps", BPS) },
                potvrzujeKonec = pole["potvrzujeKonec"] == "true",
                posunEscJ = PosunEscJ.entries.firstOrNull { it.name == pole["posunEscJ"] } ?: PosunEscJ.NEOVERENO,
            )
        }

        /** `ble` jen celé (3 hodnoty) nebo vůbec, u SPP nikdy. */
        private fun ble(druh: DruhPripojeni): BleCil? {
            val klice = listOf("ble.sluzba", "ble.charakteristika", "ble.sOdezvou")
            if (klice.none { it in pole }) return null
            overit(druh == DruhPripojeni.BLE)
            val sluzba = text(klice[0])
            val charakteristika = text(klice[1])
            overit(reUuid.matches(sluzba) && reUuid.matches(charakteristika))
            return BleCil(sluzba, charakteristika, ano(klice[2]))
        }

        private fun text(klic: String): String = pole[klic] ?: throw NeplatnyProfil()

        private fun ano(klic: String): Boolean = text(klic).toBooleanStrictOrNull() ?: throw NeplatnyProfil()

        private fun cislo(klic: String, rozsah: IntRange): Int {
            val n = text(klic).takeIf(reCislo::matches)?.toInt() ?: throw NeplatnyProfil()
            overit(n in rozsah)
            return n
        }

        private fun <T : Enum<T>> vycet(klic: String, hodnoty: List<T>): T {
            val h = text(klic)
            return hodnoty.firstOrNull { it.name == h } ?: throw NeplatnyProfil()
        }

        private fun overit(podminka: Boolean) {
            if (!podminka) throw NeplatnyProfil()
        }
    }
}
