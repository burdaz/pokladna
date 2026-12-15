package cz.ok3nko.pokladna.core.konfigurace

/**
 * Bankovní účet prodejce pro QR platbu (docs/34 kap. 3.1). Vstup je IBAN nebo české číslo účtu
 * `[předčíslí-]číslo/kód banky`; vždy se převede na CZ IBAN. V1 přijímá jen CZ IBAN (U5).
 *
 * Každé čtení `prodejce.iban` musí jít přes [parsuj]. [toString] číslo účtu neobsahuje (U16).
 */
class Iban private constructor(val hodnota: String) {
    /** České číslo účtu `19-2000145399/0800` (předčíslí jen je-li nenulové, bez úvodních nul). */
    fun ceskeCislo(): String {
        val banka = hodnota.substring(BANKA_OD, PREDCISLI_OD)
        val predcisli = hodnota.substring(PREDCISLI_OD, CISLO_OD).trimStart('0')
        val cislo = hodnota.substring(CISLO_OD).trimStart('0').ifEmpty { "0" }
        return (if (predcisli.isEmpty()) "" else "$predcisli-") + "$cislo/$banka"
    }

    /** IBAN po čtveřicích: `CZ65 0800 0000 1920 0014 5399`. */
    fun formatovany(): String = hodnota.chunked(SKUPINA).joinToString(" ")

    override fun equals(other: Any?): Boolean = other is Iban && other.hodnota == hodnota

    override fun hashCode(): Int = hodnota.hashCode()

    override fun toString(): String = "Iban(CZ…)"

    companion object {
        private const val KOD_NBSP = 0x00A0
        private const val KOD_UZKY_NBSP = 0x202F
        private const val ZACATEK_IBAN = 4
        private const val SKUPINA = 4
        private const val ZNAKY_PISMENE = 100
        private const val ZNAKY_CISLICE = 10
        private const val DELKA = 24
        private const val BANKA_OD = 4
        private const val PREDCISLI_OD = 8
        private const val CISLO_OD = 14
        private const val MAX_PREDCISLI = 6
        private const val MAX_CISLO = 10
        private const val DELKA_BANKY = 4
        private const val MIN_NENULOVYCH = 2
        private const val MOD_IBAN = 97
        private const val MOD_CISLO = 11
        private const val ZBYTEK_IBAN = 1
        private const val CZ_KOD = "1235" // C = 12, Z = 35
        private const val ZEME_CZ = "CZ"
        private const val OFFSET_PISMENA = 10
        private const val VAHY_IBAN_DEN = 98
        private val VAHY_PREDCISLI = intArrayOf(10, 5, 8, 4, 2, 1)
        private val VAHY_CISLO = intArrayOf(6, 3, 7, 9, 10, 5, 8, 4, 2, 1)

        /** Zpracuje vstup od obsluhy (mezery a NBSP se ignorují, velikost písmen ne). */
        fun parsuj(vstup: String): VysledekUctu {
            val s = vstup.filter { !it.isWhitespace() && it.code != KOD_NBSP && it.code != KOD_UZKY_NBSP }.uppercase()
            return when {
                s.isEmpty() -> VysledekUctu.Chyba(ChybaUctu.PRAZDNY)
                zacinaIbanem(s) -> parsujIban(s)
                else -> parsujCeskeCislo(s)
            }
        }

        /** Dvě písmena a dvě číslice (země a kontrolní číslice), jinak se vstup bere jako české číslo. */
        private fun zacinaIbanem(s: String) =
            s.length >= ZACATEK_IBAN && s.take(2).all { it.jePismeno() } && s.substring(2, ZACATEK_IBAN).jenCislice()

        private fun Char.jePismeno() = this in 'A'..'Z'

        private fun Char.jeCislice() = this in '0'..'9'

        private fun String.jenCislice() = isNotEmpty() && all { it.jeCislice() }

        @Suppress("ReturnCount")
        private fun parsujIban(s: String): VysledekUctu {
            if (s.substring(0, 2) != ZEME_CZ) return VysledekUctu.Chyba(ChybaUctu.NENI_CZ)
            if (s.length != DELKA) return VysledekUctu.Chyba(ChybaUctu.IBAN_DELKA)
            if (!s.substring(2).jenCislice()) return VysledekUctu.Chyba(ChybaUctu.NEZNAMY_FORMAT)
            // ISO 13616: první čtyři znaky na konec, písmena na dvojčíslí; zbytek po dělení 97 musí být 1
            if (zbytek97(s.substring(ZACATEK_IBAN) + s.substring(0, ZACATEK_IBAN)) != ZBYTEK_IBAN) {
                return VysledekUctu.Chyba(ChybaUctu.IBAN_KONTROLNI_SOUCET)
            }
            // stejná kontrola čísla účtu jako u převodu z českého čísla (min. dvě nenulové číslice)
            if (s.substring(CISLO_OD).count { it != '0' } < MIN_NENULOVYCH) {
                return VysledekUctu.Chyba(ChybaUctu.CISLO_MALO_CISLIC)
            }
            val varovani = if (mod11Ok(s.substring(PREDCISLI_OD, CISLO_OD), VAHY_PREDCISLI) &&
                mod11Ok(s.substring(CISLO_OD), VAHY_CISLO)
            ) {
                emptySet()
            } else {
                setOf(VarovaniUctu.VNITRNI_MOD11)
            }
            return VysledekUctu.Ok(Iban(s), ZdrojUctu.IBAN, varovani)
        }

        @Suppress("ReturnCount")
        private fun parsujCeskeCislo(s: String): VysledekUctu {
            val casti = s.split('/')
            if (casti.size != 2 || casti[1].length != DELKA_BANKY || !casti[1].jenCislice()) {
                return VysledekUctu.Chyba(ChybaUctu.NEZNAMY_FORMAT)
            }
            val banka = casti[1]
            val levaCast = casti[0].split('-')
            if (levaCast.size > 2) return VysledekUctu.Chyba(ChybaUctu.NEZNAMY_FORMAT)
            val cislo = levaCast.last()
            val predcisli = if (levaCast.size == 2) levaCast[0] else ""
            val tvarOk = cislo.jenCislice() && cislo.length <= MAX_CISLO &&
                (levaCast.size == 1 || (predcisli.jenCislice() && predcisli.length <= MAX_PREDCISLI))
            if (!tvarOk) return VysledekUctu.Chyba(ChybaUctu.NEZNAMY_FORMAT)
            if (cislo.count { it != '0' } < MIN_NENULOVYCH) return VysledekUctu.Chyba(ChybaUctu.CISLO_MALO_CISLIC)
            val p6 = predcisli.padStart(MAX_PREDCISLI, '0')
            val c10 = cislo.padStart(MAX_CISLO, '0')
            if (!mod11Ok(p6, VAHY_PREDCISLI)) return VysledekUctu.Chyba(ChybaUctu.PREDCISLI_KONTROLNI_SOUCET)
            if (!mod11Ok(c10, VAHY_CISLO)) return VysledekUctu.Chyba(ChybaUctu.CISLO_KONTROLNI_SOUCET)
            val bban = banka + p6 + c10
            val kontrola = VAHY_IBAN_DEN - zbytek97(bban + CZ_KOD + "00")
            val iban = ZEME_CZ + kontrola.toString().padStart(2, '0') + bban
            return VysledekUctu.Ok(Iban(iban), ZdrojUctu.CESKE_CISLO, emptySet())
        }

        private fun mod11Ok(cislice: String, vahy: IntArray): Boolean {
            var soucet = 0
            for (i in cislice.indices) soucet += (cislice[i] - '0') * vahy[i]
            return soucet % MOD_CISLO == 0
        }

        /** Zbytek po dělení 97 řetězce číslic a písmen (A = 10 … Z = 35) po znacích, bez velkých čísel. */
        private fun zbytek97(s: String): Int {
            var zbytek = 0
            for (c in s) {
                zbytek = if (c.jeCislice()) {
                    (zbytek * ZNAKY_CISLICE + (c - '0')) % MOD_IBAN
                } else {
                    (zbytek * ZNAKY_PISMENE + (c - 'A' + OFFSET_PISMENA)) % MOD_IBAN
                }
            }
            return zbytek
        }
    }
}

sealed interface VysledekUctu {
    /** [iban] platný CZ IBAN, [zdroj] tvar zadaný obsluhou, [varovani] nezakazují použití. */
    class Ok(val iban: Iban, val zdroj: ZdrojUctu, val varovani: Set<VarovaniUctu>) : VysledekUctu {
        override fun toString() = "VysledekUctu.Ok(…)"
    }

    data class Chyba(val chyba: ChybaUctu) : VysledekUctu
}

enum class ZdrojUctu { IBAN, CESKE_CISLO }

enum class ChybaUctu {
    PRAZDNY,
    NEZNAMY_FORMAT,
    NENI_CZ,
    IBAN_DELKA,
    IBAN_KONTROLNI_SOUCET,
    PREDCISLI_KONTROLNI_SOUCET,
    CISLO_KONTROLNI_SOUCET,
    CISLO_MALO_CISLIC,
}

enum class VarovaniUctu {
    /** IBAN prošel mod 97, ale české číslo v něm neprojde kontrolou mod 11 (tuzemské účty bez mod 11 existují). */
    VNITRNI_MOD11,
}
