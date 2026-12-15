package cz.ok3nko.eet.certifikat

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.crypto.Sha256

/** Důvod odmítnutí certifikátu kontrolou leaf ([KontrolaLeaf]) nebo prostředí (N-4). */
enum class DuvodOdmitnuti {
    /** DER leaf nad [MAX_DER_CERTIFIKATU_B] (pojistka, i když volající parsoval s [MAX_DER_CA_B]). */
    LEAF_PRILIS_VELKY,
    JE_CA,
    KEY_USAGE,
    KLIC_NENI_RSA,
    KLIC_VELIKOST,
    KRITICKE_NEZNAME,
    JINE_PROSTREDI,
    ZNAK_TESTU,
    NEZNAMY_VYDAVATEL,
    ROZPOR_RETEZCE,
}

/** Podle čeho N-4 určila prostředí. */
enum class ZdrojUrceni { ROOT, SUBCA, AKI, ZNAK_TESTU }

/**
 * Varování k certifikátu (docs/31 kap. 5.1). N-4 vrací jen [OID_NEZNAME] a [VYDAVATEL_PG_NEZNAMY], ostatní
 * doplňuje import v `core`; [vyzadujePotvrzeni] = import bez výslovného potvrzení neproběhne.
 */
enum class VarovaniCertifikatu(val vyzadujePotvrzeni: Boolean) {
    /** Produkční vydavatel, ale OID politiky leaf není `…10.1.102.*` (OID produkce neověřené, O8). */
    OID_NEZNAME(true),
    EIC_JINY_NEZ_POKLADNA(true),

    /** Ve frontě čekají tržby s jiným EIČ (C12 A). */
    EIC_FRONTA_JINY(true),

    /** Playground: neznámá CA se znakem testu (C10 A). */
    VYDAVATEL_PG_NEZNAMY(false),
    BRZY_KONCI(false),
}

/**
 * Certifikát, který prošel N-4 pro [prostredi] (prostředí DB). Jediný vstup pro uložení klíče (PR 4b);
 * vzniká jen ve [VerdiktProstredi.Shoda]. [alias] = [AliasKlice.pro] pro [prostredi].
 */
class OverenyCertifikat internal constructor(val prostredi: EetEnvironment, val leaf: X509Udaje, val alias: String) {
    override fun toString(): String = "OverenyCertifikat($prostredi, $leaf)"
}

/** Výsledek N-4. */
sealed interface VerdiktProstredi {
    /** @param rootOtisk otisk známého rootu z řetězce `.p12` (sloupec `root_otisk`); null bez něj. */
    class Shoda internal constructor(
        val overeny: OverenyCertifikat,
        val zdroj: ZdrojUrceni,
        val rootOtisk: String?,
        varovani: Set<VarovaniCertifikatu>,
    ) : VerdiktProstredi {
        /** Nemodifikovatelná kopie (nejde změnit přetypováním na `MutableSet`). */
        val varovani: Set<VarovaniCertifikatu> = NemennaMnozina(varovani)

        override fun toString(): String = "Shoda($zdroj, $varovani, $overeny)"
    }

    data class Odmitnuto(val duvod: DuvodOdmitnuti) : VerdiktProstredi
}

/**
 * Kontrola prostředí certifikátu podle vydavatele (N-4, docs/31 kap. 3.2; docs/16 kap. 5.10).
 *
 * Pořadí zdrojů: root → SubCA → AKI + vydavatel (jen bez certifikátu vydavatele v `.p12`); jen provázané
 * certifikáty (subjekt ≡ vydavatel, SKI ≡ AKI). OID politiky jen u leaf a jen doplňkově; v playgroundu stačí
 * znak testu (C10 A), neznámý vydavatel v produkci se odmítne (C3 A). **N-4 není bezpečnostní hranice**
 * (docs/16 kap. 5.10 bod 5) – chrání před záměnou `.p12`, ne před útočníkem.
 */
object KontrolaProstrediCertifikatu {

    /** Prefixy OID politiky leaf (s tečkou na konci: `…10.1.1020.x` mezi ně nepatří). */
    const val OID_PROD: String = "1.2.203.19122063.10.1.102."
    val OID_PG: List<String> = NemennySeznam(listOf("1.2.203.19122063.10.2.102.", "1.2.203.19122063.10.4.102."))

    private const val ZNAK_PG_V_CN = "playground"

    /**
     * @param leaf pokladní certifikát z `.p12`.
     * @param ostatni ostatní certifikáty z `.p12` (smí obsahovat leaf i duplicity, ty se odstraní).
     * @param cil prostředí DB, do které se importuje (`core.prostredi`).
     */
    fun vyhodnot(leaf: X509Udaje, ostatni: List<X509Udaje>, cil: EetEnvironment): VerdiktProstredi =
        vyhodnot(leaf, ostatni, cil, ZnameCa.VYCHOZI)

    /** Se zadanou sadou CA – jen testy `eet` (bz d7). */
    internal fun vyhodnot(
        leaf: X509Udaje,
        ostatni: List<X509Udaje>,
        cil: EetEnvironment,
        zname: ZnameCa,
    ): VerdiktProstredi {
        val vadaLeaf = KontrolaLeaf.over(leaf)
        val retezec = if (vadaLeaf == null) Retezec.sestav(leaf, ostatni, zname) else null
        val rozpor = retezec?.let { it.rozpor || it.znaky.size > 1 }
        return when {
            vadaLeaf != null -> VerdiktProstredi.Odmitnuto(vadaLeaf)
            retezec == null -> VerdiktProstredi.Odmitnuto(DuvodOdmitnuti.ROZPOR_RETEZCE)
            rozpor == true -> VerdiktProstredi.Odmitnuto(DuvodOdmitnuti.ROZPOR_RETEZCE)
            else -> rozhodni(leaf, retezec, cil)
        }
    }

    /** Kroky 4–6: znaky testu a ostrého provozu (OID jen u leaf), rozhodnutí podle prostředí DB. */
    private fun rozhodni(leaf: X509Udaje, r: Retezec, cil: EetEnvironment): VerdiktProstredi {
        val oidPg = leaf.politiky.any { p -> OID_PG.any { p.startsWith(it) } }
        val oidProd = leaf.politiky.any { it.startsWith(OID_PROD) }
        val cnPg = leaf.vydavatel.cn?.contains(ZNAK_PG_V_CN, ignoreCase = true) == true
        val pg = r.zdroj?.takeIf { EetEnvironment.PLAYGROUND in r.znaky }
        val prod = r.zdroj?.takeIf { EetEnvironment.PRODUKCE in r.znaky }
        val test = pg != null || oidPg || cnPg
        val ostra = prod != null || oidProd
        return when (cil) {
            EetEnvironment.PLAYGROUND -> proPlayground(leaf, r, pg, test, ostra)
            EetEnvironment.PRODUKCE -> proProdukci(leaf, r, prod, test, oidProd)
        }
    }

    /** Playground (C10 A): ostrý znak → odmítnout; známá PG CA → Shoda; jen znak testu → Shoda + info. */
    private fun proPlayground(
        leaf: X509Udaje,
        r: Retezec,
        pg: ZdrojUrceni?,
        test: Boolean,
        ostra: Boolean,
    ): VerdiktProstredi {
        val prod = EetEnvironment.PRODUKCE in r.znaky
        val neznamaPg = setOf(VarovaniCertifikatu.VYDAVATEL_PG_NEZNAMY)
        return when {
            ostra -> odmitni(if (prod) DuvodOdmitnuti.JINE_PROSTREDI else DuvodOdmitnuti.ROZPOR_RETEZCE)
            pg != null -> shoda(leaf, EetEnvironment.PLAYGROUND, pg, r.rootOtisk, emptySet())
            test -> shoda(leaf, EetEnvironment.PLAYGROUND, ZdrojUrceni.ZNAK_TESTU, null, neznamaPg)
            else -> odmitni(DuvodOdmitnuti.NEZNAMY_VYDAVATEL)
        }
    }

    /** Produkce: znak testu → odmítnout; známá PROD CA → Shoda (bez OID produkce varování); jinak C3 A. */
    private fun proProdukci(
        leaf: X509Udaje,
        r: Retezec,
        prod: ZdrojUrceni?,
        test: Boolean,
        oidProd: Boolean,
    ): VerdiktProstredi {
        val varovani = if (oidProd) emptySet() else setOf(VarovaniCertifikatu.OID_NEZNAME)
        return when {
            test -> odmitni(DuvodOdmitnuti.ZNAK_TESTU)
            prod != null -> shoda(leaf, EetEnvironment.PRODUKCE, prod, r.rootOtisk, varovani)
            else -> odmitni(DuvodOdmitnuti.NEZNAMY_VYDAVATEL)
        }
    }

    private fun odmitni(d: DuvodOdmitnuti) = VerdiktProstredi.Odmitnuto(d)

    private fun shoda(
        leaf: X509Udaje,
        cil: EetEnvironment,
        zdroj: ZdrojUrceni,
        rootOtisk: String?,
        varovani: Set<VarovaniCertifikatu>,
    ) = VerdiktProstredi.Shoda(
        OverenyCertifikat(cil, leaf, AliasKlice.pro(cil, leaf.otiskSha256)),
        zdroj,
        rootOtisk,
        varovani,
    )

    /**
     * Provázání leaf → SubCA → root a znaky prostředí (kroky 1–3 algoritmu). `null` z [sestav] = víc kandidátů
     * na SubCA nebo root ([DuvodOdmitnuti.ROZPOR_RETEZCE]).
     */
    private class Retezec(
        val znaky: Set<EetEnvironment>,
        val zdroj: ZdrojUrceni?,
        val rootOtisk: String?,
        val rozpor: Boolean,
    ) {
        companion object {
            fun sestav(leaf: X509Udaje, ostatni: List<X509Udaje>, zname: ZnameCa): Retezec? {
                // 1. bez leaf a bez duplicit
                val certy = ostatni.filterNot { it.derSurove.contentEquals(leaf.derSurove) }
                    .distinctBy { it.otiskSha256 }
                val leafAki = leaf.akiSurove
                // 2. SubCA: subjekt ≡ vydavatel leaf, SKI ≡ AKI leaf
                val subKandidati = certy.filter { c ->
                    leafAki != null && c.subjekt.derSurove.contentEquals(leaf.vydavatel.derSurove) &&
                        c.skiSurove?.contentEquals(leafAki) == true
                }
                val sub = subKandidati.singleOrNull()
                val subAki = sub?.akiSurove
                val rootKandidati = certy.filter { c ->
                    sub != null && c !== sub && subAki != null && c.jeSelfSigned &&
                        c.subjekt.derSurove.contentEquals(sub.vydavatel.derSurove) &&
                        c.skiSurove?.contentEquals(subAki) == true
                }
                val root = rootKandidati.singleOrNull()
                return if (subKandidati.size > 1 || rootKandidati.size > 1) {
                    null
                } else {
                    znaky(leaf, certy, sub, root, zname)
                }
            }

            // 3. znaky prostředí z otisků (root, SubCA) a fallback AKI + vydavatel; zdroj = první v tomto pořadí
            private fun znaky(
                leaf: X509Udaje,
                certy: List<X509Udaje>,
                sub: X509Udaje?,
                root: X509Udaje?,
                zname: ZnameCa,
            ): Retezec {
                val rootZnamy = root?.let { zname.najdi(it.otiskSha256, ZnamaCa.Role.ROOT) }
                val subZnamy = sub?.let { zname.najdi(it.otiskSha256, ZnamaCa.Role.SUB) }
                val leafAkiHex = leaf.akiSurove?.naHex()
                val vydavatelVP12 = certy.any { it.subjekt.derSurove.contentEquals(leaf.vydavatel.derSurove) }
                val podleAki = when {
                    vydavatelVP12 || leafAkiHex == null -> emptyList()
                    else -> fallbackAki(leaf, leafAkiHex, zname)
                }
                val zdroje = listOfNotNull(
                    rootZnamy?.let { it.prostredi to ZdrojUrceni.ROOT },
                    subZnamy?.let { it.prostredi to ZdrojUrceni.SUBCA },
                ) + podleAki.map { it.prostredi to ZdrojUrceni.AKI }
                // SubCA se známým SKI, ale cizím otiskem: rozpor, pokud nejde o obnovenou SubCA (Q-4a-1 A);
                // známá SubCA pod neznámým rootem: rozpor
                val ciziSubSeZnamymSki = sub != null && subZnamy == null && zname.jeZnameSki(leafAkiHex.orEmpty()) &&
                    !obnovenaSub(sub, rootZnamy, zname)
                val znamaSubPodCizimRootem = subZnamy != null && root != null && rootZnamy == null
                return Retezec(
                    znaky = zdroje.map { it.first }.toSet(),
                    zdroj = zdroje.firstOrNull()?.second,
                    rootOtisk = root?.takeIf { rootZnamy != null }?.otiskSha256,
                    rozpor = ciziSubSeZnamymSki || znamaSubPodCizimRootem,
                )
            }

            /**
             * Obnovená SubCA (rozhodnutí autora Q-4a-1 A, 15. 12. 2026): nový otisk, ale stejné SKI i subjekt
             * jako známá SubCA a provázaný známý root **téhož prostředí**. Jinak (jiný subjekt, jiné prostředí,
             * bez rootu nebo s neznámým rootem) je SubCA se známým SKI rozpor řetězce.
             */
            private fun obnovenaSub(sub: X509Udaje, rootZnamy: ZnamaCa?, zname: ZnameCa): Boolean {
                val skiHex = sub.skiSurove?.naHex()
                val subjektSha = Sha256.digest(sub.subjekt.derSurove).naHex()
                return rootZnamy != null && skiHex != null && zname.ca.any {
                    it.role == ZnamaCa.Role.SUB && it.ski == skiHex && it.subjektSha256 == subjektSha &&
                        it.prostredi == rootZnamy.prostredi
                }
            }

            /** [ODCHYLKA 16 5.10 bod 1] jen bez certifikátu vydavatele v `.p12`: AKI ≡ SKI a subjekt ≡ známá SubCA. */
            private fun fallbackAki(leaf: X509Udaje, leafAkiHex: String, zname: ZnameCa): List<ZnamaCa> {
                val vydavatelSha = Sha256.digest(leaf.vydavatel.derSurove).naHex()
                return zname.ca.filter {
                    it.role == ZnamaCa.Role.SUB && it.ski == leafAkiHex && it.subjektSha256 == vydavatelSha
                }
            }
        }
    }
}
