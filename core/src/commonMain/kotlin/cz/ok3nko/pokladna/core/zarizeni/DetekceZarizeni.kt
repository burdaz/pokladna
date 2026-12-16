package cz.ok3nko.pokladna.core.zarizeni

import cz.ok3nko.eet.crypto.Sha256
import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.RozdilRady
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor

/**
 * Vstupy detekce (docs/24 kap. 2.3). Ne `data class`: `toString` bez značky a instalace (bz N1).
 *
 * @param alias výsledek `existujeAlias` aktivního certifikátu; `null` = nezjišťoval se (kap. 3.2)
 * @param nevyresenyKlon [K2 A]: v auditu je `KLON_INSTALACE(zjisteno)` bez pozdějšího vyřešení
 */
internal class VstupyZarizeni(
    val znacka: Trezor<String>,
    val instalace: String,
    val zalozeno: Boolean,
    val odlozene: List<String>,
    val evidencePrazdna: Boolean,
    val nakonfigurovano: Boolean,
    val alias: Trezor<Boolean>?,
    val maAktivniCertifikat: Boolean,
    val nevyresenyKlon: Boolean,
    val jeIos: Boolean,
) {
    override fun toString() =
        "VstupyZarizeni(zalozeno=$zalozeno, odlozene=${odlozene.size}, prazdna=$evidencePrazdna, " +
            "konfigurace=$nakonfigurovano, certifikat=$maAktivniCertifikat, klon=$nevyresenyKlon, ios=$jeIos)"
}

/** Důvod auditu `TREZOR_ZNACKA_OBNOVENA("duvod=…")` (docs/24 kap. 7.1). */
internal enum class DuvodObnovy { BEZ_KONFIGURACE, ALIAS, PO_ROZHODNUTI }

/**
 * Operace trezoru v auditu `TREZOR_NEDOSTUPNY("op=…;kod=…")` (docs/24 kap. 7.1). `ZAPIS` = zápis značky,
 * `ZAPIS_RADY` = zápis stavu řady po prodeji (docs/25 kap. 3.4; krok 7 ho nepoužívá). `OPRAVA` = odložení vadného
 * souboru trezoru (docs/32 kap. 3.4): audit s výsledkem, do K5 se nepočítá (K5 počítá podle prefixu operace).
 */
internal enum class OperaceTrezoru { ZNACKA, ALIAS, STAVY, ZAPIS, ZAPIS_RADY, ZAPIS_CASU, OPRAVA }

/**
 * Podklad situace (docs/24 kap. 7.3). Potlačit smí jen podklad s hodnotou vázanou na zařízení
 * ([CiziZnacka] nese značku z trezoru) – [potlacitelny]. `toString` bez hodnot (bz N1).
 */
internal sealed class Podklad(val potlacitelny: Boolean) {
    /** Text pro `situace`; nikdy do logu. */
    abstract val text: String

    override fun toString(): String = this::class.simpleName ?: "Podklad"

    /** Ř. 4, 5: cizí značka. */
    class CiziZnacka(instalace: String, znacka: String) : Podklad(potlacitelny = true) {
        override val text = "CIZI_ZNACKA|$instalace|$znacka"
    }

    /** Ř. 3: nová DB vedle odložených. */
    class NovaDbOdlozene(instalace: String, odlozene: List<String>) : Podklad(potlacitelny = false) {
        override val text = "NOVA_DB|O|$instalace|" + odlozene.sorted().joinToString(",")
    }

    /** Ř. 10: značka chybí – nikdy se nepotlačuje [ŘS 1] (podklad se kopíruje s DB). */
    class ZnackaChybi(instalace: String) : Podklad(potlacitelny = false) {
        override val text = "ZNACKA_CHYBI|$instalace"
    }

    /** Restart řady; po „novém Z“ zmizí sám. */
    class RestartRady(instalace: String, z: Int, rozdily: List<RozdilRady>) : Podklad(potlacitelny = false) {
        override val text = "RESTART_RADY|$instalace|$z|" +
            rozdily.joinToString(",") { "${it.rok}:${it.z}:${it.vDb ?: "-"}:${it.vTrezoru}" }
    }
}

/** Závěr čisté detekce (docs/24 kap. 2.3, 4). */
internal sealed interface ZaverZarizeni {
    /** [zapsatZjisteni] = [K2 A] `KLON_INSTALACE(zjisteno)` (ř. 5, 10), jen bez nevyřešeného záznamu. */
    data class Rozhodnuti(val duvod: DuvodRozhodnuti, val podklad: Podklad, val zapsatZjisteni: Boolean) :
        ZaverZarizeni

    /** Ř. 7–9: zapsat značku ([audit] `null` = ř. 7 bez auditu), u ř. 9 pak kontrola řady. */
    data class ZapsatZnacku(val audit: DuvodObnovy?, val kontrolaRady: Boolean) : ZaverZarizeni

    /** Ř. 2, 11: přeskočit zbytek detekce, audit `TREZOR_NEDOSTUPNY`. */
    data class Preskoceno(val operace: OperaceTrezoru, val kod: Int) : ZaverZarizeni

    /** Ř. 6: značka = instalace → kontrola řady. */
    data object Ok : ZaverZarizeni
}

/** Čistá rozhodovací logika kroku 7 (docs/24 kap. 4, 6.2); tabulkově testovaná. */
internal object DetekceZarizeni {

    /**
     * Rozhodovací tabulka PRODUKCE (docs/24 kap. 4). Pořadí: 3 → 2 → 4/5 → 6 → 7 → 8 → 9/10/11
     * (ř. 1 a P řeší volající). Fail-closed: nejasný stav vede na rozhodnutí, ne na OK.
     */
    fun vyhodnot(v: VstupyZarizeni): ZaverZarizeni {
        val z = v.znacka
        val vlastni = z is Trezor.Nalezeno && z.hodnota == v.instalace
        // ř. 3: nezávisí na trezoru (i Nedostupny); jen při značce ≠ instalace (nález 10)
        if (v.odlozene.isNotEmpty() && v.evidencePrazdna && !vlastni) {
            return ZaverZarizeni.Rozhodnuti(
                DuvodRozhodnuti.NOVA_DB,
                Podklad.NovaDbOdlozene(v.instalace, v.odlozene),
                zapsatZjisteni = false,
            )
        }
        return when (z) {
            // ř. 2
            is Trezor.Nedostupny -> ZaverZarizeni.Preskoceno(OperaceTrezoru.ZNACKA, z.kod)

            is Trezor.Nalezeno -> when {
                // ř. 6
                vlastni -> ZaverZarizeni.Ok

                v.evidencePrazdna -> ZaverZarizeni.Rozhodnuti( // ř. 4
                    DuvodRozhodnuti.NOVA_DB,
                    Podklad.CiziZnacka(v.instalace, z.hodnota),
                    zapsatZjisteni = false,
                )

                else -> ZaverZarizeni.Rozhodnuti( // ř. 5
                    DuvodRozhodnuti.JINA_INSTALACE,
                    Podklad.CiziZnacka(v.instalace, z.hodnota),
                    zapsatZjisteni = true,
                )
            }

            Trezor.Chybi -> chybi(v)
        }
    }

    /** Ř. 7–11 (značka chybí). */
    private fun chybi(v: VstupyZarizeni): ZaverZarizeni {
        if (v.zalozeno) return ZaverZarizeni.ZapsatZnacku(audit = null, kontrolaRady = false) // ř. 7
        if (!v.nakonfigurovano && v.evidencePrazdna) { // ř. 8 (22 Q7 A)
            return ZaverZarizeni.ZapsatZnacku(DuvodObnovy.BEZ_KONFIGURACE, kontrolaRady = false)
        }
        val znackaChybi = ZaverZarizeni.Rozhodnuti(
            DuvodRozhodnuti.ZNACKA_CHYBI,
            Podklad.ZnackaChybi(v.instalace),
            zapsatZjisteni = true,
        )
        // ř. 10: nevyřešený klon [K2 A] nebo bez aktivního certifikátu
        if (v.nevyresenyKlon || !v.maAktivniCertifikat) return znackaChybi
        return when (val a = v.alias) {
            is Trezor.Nalezeno -> if (a.hodnota) {
                ZaverZarizeni.ZapsatZnacku(DuvodObnovy.ALIAS, kontrolaRady = true) // ř. 9
            } else {
                znackaChybi // ř. 10
            }

            // ř. 11
            is Trezor.Nedostupny -> ZaverZarizeni.Preskoceno(OperaceTrezoru.ALIAS, a.kod)

            // alias se nezjišťoval, ač měl (chyba volajícího) → fail-closed jako ř. 10
            Trezor.Chybi, null -> znackaChybi
        }
    }

    /** Zda se má zjišťovat alias aktivního certifikátu (docs/24 kap. 3.2): jen pro ř. 9–11. */
    fun zjistovatAlias(
        znacka: Trezor<String>,
        zalozeno: Boolean,
        nakonfigurovano: Boolean,
        evidencePrazdna: Boolean,
        nevyresenyKlon: Boolean,
        maAktivniCertifikat: Boolean,
    ): Boolean = znacka is Trezor.Chybi && !zalozeno && !(!nakonfigurovano && evidencePrazdna) &&
        !nevyresenyKlon && maAktivniCertifikat

    /**
     * Restart řady (docs/24 kap. 6.2) pro aktuální [z] a rok [rok]: položka trezoru `(r, z)` s `r ≥ rok`
     * a `(vDb ?: 0) < posledni` → rozdíl. Předchozí rok se nehlásí. Budoucí rok (`r > rok`) jen
     * **potvrzený**: má ho řada v DB (libovolné Z), nebo ≥ 2 položky trezoru s různým Z (bz S-b);
     * osamělý odlehlý rok se ignoruje.
     *
     * @param radyDb `(rok, Z) → posledni` z vlastní DB (rok ≥ [rok])
     */
    fun porovnejRadu(stavy: List<StavRady>, radyDb: Map<Pair<Int, Int>, Long>, z: Int, rok: Int): List<RozdilRady> {
        val rokyDb = radyDb.keys.map { it.first }.toSet()
        fun potvrzeny(r: Int) = r in rokyDb || stavy.filter { it.rok == r }.map { it.z }.toSet().size >= 2
        return stavy
            .filter { it.z == z && it.rok >= rok && (it.rok == rok || potvrzeny(it.rok)) }
            .mapNotNull { s ->
                val vDb = radyDb[s.rok to z]
                if ((vDb ?: 0) < s.posledni) RozdilRady(s.rok, z, vDb, s.posledni) else null
            }
            .sortedWith(compareBy({ it.rok }, { it.z }))
    }
}

/** `situace` = prvních 16 hex `Sha256("v1|" + podklad)` (docs/24 kap. 7.3). */
internal object Situace {
    fun spocti(p: Podklad): String = Sha256.digest(("v1|" + p.text).encodeToByteArray()).take(8)
        .joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }

    /** Prefix vyřešení v detailu auditu (25 znaků, `rozhodnutiSituace`). */
    fun prefix(situace: String): String = "situace=$situace;"
}
