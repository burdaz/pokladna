package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.crypto.Sha256
import cz.ok3nko.eet.format.PragueTime
import cz.ok3nko.pokladna.core.export.ExportDb
import cz.ok3nko.pokladna.core.fronta.PolitikaProstredi
import cz.ok3nko.pokladna.core.model.DuvodPropadnuti
import cz.ok3nko.pokladna.core.model.Pokladna
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.prodej.DataTrzby

/**
 * Kontext validace (docs/43 kap. 2.7): [prostredi] očekávané prostředí, [vytvorenoZalohy] čas z manifestu. **Čas nového
 * telefonu do kontrol obsahu nevstupuje** (špatné hodiny obnovu nezastaví); [mezCasu] jen určuje, od kdy časy varují.
 * [verzeSchematu] = verze zdroje **ověřená otiskem schématu**, ne hodnota jen z manifestu (docs/48 kap. 4.2).
 */
internal class KontextValidace(val prostredi: EetEnvironment, val vytvorenoZalohy: Long, val verzeSchematu: Long) {
    /** Čas záznamu pozdější než záloha + 5 min = varování (kap. 2.7). */
    val mezCasu: Long get() = vytvorenoZalohy + TOLERANCE_S

    companion object {
        const val TOLERANCE_S = 300L
    }
}

/** Výsledek [ValidatorEvidence.over]: [odmitnuti] = kód prvního porušeného pravidla; [casy] = varování časů. */
internal class VysledekValidace(val odmitnuti: String?, val casy: VarovaniCasuZalohy?)

/**
 * Společný validátor evidence (docs/43 kap. 2.7), používá ho obnova na celou DB a doslání na převáděné tržby.
 * Dotazy jsou v [ZdrojDb]; tady je pořadí, výčty a znovusestavení Dat. Výsledek je kód **prvního porušeného
 * pravidla** (`null` = bez nálezu), nikdy hodnota z cizího souboru. Každý trigger schématu je v [MapaTriggeru]
 * přiřazen k pravidlu, nebo má důvod vynechání (`MapaTriggeruTest`).
 *
 * Neprokáže, že důsledně a konzistentně upravená záloha je pravdivá: není podepsaná (docs/43 R2).
 */
@Suppress("TooManyFunctions") // malé kontroly jednoho pravidla
internal object ValidatorEvidence {
    /** Pořadí: nejdřív `typeof` a identita, potom vazby; levné počty před čtením Data. */
    private val POCTY: List<PravidloValidatoru> = listOf(
        PravidloValidatoru.DB_INFO,
        PravidloValidatoru.TYPEOF_TRZBA,
        PravidloValidatoru.TYPEOF_CISLO,
        PravidloValidatoru.TYPEOF_POKUS,
        PravidloValidatoru.TYPEOF_OSTATNI,
        PravidloValidatoru.POKLADNA_JEDNA,
        PravidloValidatoru.PROSTREDI_TRZBA,
        PravidloValidatoru.Z_TRZBA,
        PravidloValidatoru.Z_RADY,
        PravidloValidatoru.CASY_ROK,
        PravidloValidatoru.RADA_BEZ_MEZER,
        PravidloValidatoru.REZERVACE_QR,
        PravidloValidatoru.REZERVACE_POLOZKY,
        PravidloValidatoru.TRZBA_CISLO,
        PravidloValidatoru.TRZBA_SHODA,
        PravidloValidatoru.STORNO_VAZBA,
        PravidloValidatoru.STORNO_SOUCET,
        PravidloValidatoru.TRZBA_POTVRZENA,
        PravidloValidatoru.TRZBA_ODMITNUTA,
        PravidloValidatoru.POKUS_VYSLEDEK,
        PravidloValidatoru.POKUS_SPOUSTEC,
        PravidloValidatoru.POKUS_PRVNI,
        PravidloValidatoru.POKUS_CERTIFIKAT,
        PravidloValidatoru.CERTIFIKAT_AKTIVNI,
        PravidloValidatoru.UZAVERKA_NAVAZNOST,
        PravidloValidatoru.VYDANA_PORADI,
        PravidloValidatoru.VYDANA_POPIS,
        PravidloValidatoru.TRZBA_ID,
        PravidloValidatoru.CISLO_BEZ_TRZBY,
        PravidloValidatoru.TRZBA_PRIJATO,
        PravidloValidatoru.STORNO_TVAR,
        PravidloValidatoru.UDALOST_CERT_REZ,
        PravidloValidatoru.QR_RESTART_VAZBA,
        PravidloValidatoru.SEKVENCE,
        PravidloValidatoru.NEVEROHODNY_CAS_ID,
        PravidloValidatoru.POK_SHODA,
        PravidloValidatoru.TEXTY_ZNAKY,
        PravidloValidatoru.EXPORT_MAXIMA,
    )

    /** Pravidla validátoru čtená počtem (pořadí kontroly). */
    val SQL_PRAVIDLA: List<PravidloValidatoru> get() = POCTY

    /** Celá DB: kód prvního porušeného pravidla, jinak (bez porušení) varování časů. */
    fun over(z: ZdrojDb, k: KontextValidace): VysledekValidace {
        val porusene = POCTY.firstOrNull { z.porusena(it) != 0L }?.kod
            ?: vyctyADer(z, k.prostredi)
            ?: PravidloValidatoru.ROCNI_MAZANI.kod.takeIf { !mazaniOk(z, k.verzeSchematu) }
            ?: dataTrzeb(z, k.prostredi)
        return VysledekValidace(porusene, if (porusene == null) z.casyPoZaloze(k.mezCasu) else null)
    }

    /** Výčty a certifikáty čtené do Kotlinu; nečitelné nebo cizí hodnoty = porušení. */
    private fun vyctyADer(z: ZdrojDb, prostredi: EetEnvironment): String? = when {
        !duvodyOk(z) -> PravidloValidatoru.CISLO_PROPADNUTI.kod
        !typyOk(z) -> PravidloValidatoru.UDALOST_TYP.kod
        !rokyOk(z) -> PravidloValidatoru.CISLO_ROK.kod
        else -> certifikatyOk(z, prostredi)
    }

    /**
     * Rok v čísle nesmí být pozdější než rok (Praha) času přidělení: číslo vzniká s `pridelen = ted` a rokem z téhož
     * `ted`. Starší rok je legitimní (QR rezervovaná před přelomem roku a zaplacená po něm), proto se jen toleruje.
     */
    private fun rokyOk(z: ZdrojDb): Boolean = z.rokyCisel()?.all { (rok, od) ->
        rok <= PragueTime.rok(od).toLong()
    } == true

    private fun duvodyOk(z: ZdrojDb): Boolean =
        z.duvodyPropadnuti()?.all { d -> DuvodPropadnuti.entries.any { it.kod == d } } == true

    private fun typyOk(z: ZdrojDb): Boolean =
        z.typyUdalosti()?.all { t -> TypUdalosti.entries.any { it.kod == t } } == true

    /**
     * Audity ročního mazání (docs/48 kap. 4.2): podvržené `hotovo;rok=2099` by po obnově natrvalo zablokovalo prodej.
     * Schéma v1 mazat neumělo, žádný záznam v něm být nesmí. Od v2 jen dvojice přesných tvarů s následujícím `id`,
     * roky ostře vzestupně a před rokem auditu; evidence musí smazání odpovídat a FS pozdější rok potvrdit.
     */
    private fun mazaniOk(z: ZdrojDb, verzeSchematu: Long): Boolean {
        val audity = z.audityMazani()
        return when {
            audity == null -> false
            audity.isEmpty() -> true
            verzeSchematu < SCHEMA_S_MAZANIM -> false
            else -> dvojiceOk(z, audity)
        }
    }

    private fun dvojiceOk(z: ZdrojDb, audity: List<AuditMazaniZdroje>): Boolean {
        val roky = audity.chunked(2) { dvojice -> rokDvojice(dvojice) }
        val vzestupne = roky.zipWithNext().all { (a, b) -> a != null && b != null && a < b }
        val posledni = roky.last()
        return vzestupne && posledni != null && z.poMazaniSedi(posledni.toLong(), ExportDb.zacatekRoku(posledni + 1))
    }

    /** Rok platné dvojice oprávnění a `hotovo`, jinak `null`. */
    private fun rokDvojice(d: List<AuditMazaniZdroje>): Int? {
        if (d.size != 2) return null
        val (opravneni, hotovo) = d
        val rok = MAZANI_OPRAVNENI.matchEntire(opravneni.detail)?.groupValues?.get(1)?.toInt()
        val rokHotovo = MAZANI_HOTOVO.matchEntire(hotovo.detail)?.groupValues?.get(1)?.toInt()
        // čas mimo rozsah let se nepřevádí (cizí hodnota)
        val casyOk = d.all { it.cas in CASY_AUDITU && rok != null && rok < PragueTime.rok(it.cas) }
        return rok?.takeIf { it == rokHotovo && hotovo.id == opravneni.id + 1 && casyOk }
    }

    /** Kód porušeného pravidla certifikátů (DER, alias), jinak `null`. */
    private fun certifikatyOk(z: ZdrojDb, prostredi: EetEnvironment): String? {
        val c = z.certifikaty() ?: return PravidloValidatoru.CERTIFIKAT_DER.kod
        return when {
            !c.all { derSedi(it.otisk, it.derHex) } -> PravidloValidatoru.CERTIFIKAT_DER.kod

            // alias = prefix prostředí + otisk16 (literály jen v AliasKlice; kontrola-klice K6)
            !c.all { PolitikaProstredi.aliasOdpovida(it.alias, it.otisk, prostredi) } ->
                PravidloValidatoru.CERTIFIKAT_ALIAS.kod

            else -> null
        }
    }

    /**
     * SHA-256 DER = `otisk_sha256`; DER je jediná SEQUENCE (0x30) s délkou odpovídající velikosti (krátká tvar, nebo
     * 0x81/0x82 dlouhý). Úplné parsování X.509 patří importu (kap. 5.1 `31`).
     */
    private fun derSedi(otisk: String, hex: String): Boolean {
        val der = rozlozHex(hex) ?: return false
        return der.isNotEmpty() && der[0] == SEQUENCE && delkaDerSedi(der) && soucet(Sha256.digest(der)) == otisk
    }

    /** Délka v DER: krátký tvar (1 B), `0x81 nn` nebo `0x82 nn nn`; celková velikost musí odpovídat. */
    private fun delkaDerSedi(der: ByteArray): Boolean {
        val b = der.getOrNull(1)?.toInt()?.and(BAJT) ?: return false
        val pocetBajtuDelky = if (b < DLOUHA_DELKA) 0 else b - DLOUHA_DELKA
        val hlavicka = 2 + pocetBajtuDelky
        val delka = if (pocetBajtuDelky == 0) {
            b
        } else {
            (2 until hlavicka).fold(0) { acc, i -> (acc shl BITU_V_BAJTU) or (der.getOrElse(i) { 0 }.toInt() and BAJT) }
        }
        return pocetBajtuDelky <= MAX_BAJTU_DELKY && der.size == hlavicka + delka
    }

    private fun soucet(b: ByteArray) = b.joinToString("") { (it.toInt() and BAJT).toString(HEX).padStart(2, '0') }

    private fun rozlozHex(s: String): ByteArray? =
        if (s.length % 2 != 0 || s.any { it.digitToIntOrNull(HEX) == null }) {
            null
        } else {
            ByteArray(s.length / 2) { s.substring(2 * it, 2 * it + 2).toInt(HEX).toByte() }
        }

    /** Data každé tržby se znovu sestaví ze sloupců a musí být bajtově stejná (kap. 2.7). */
    private fun dataTrzeb(z: ZdrojDb, prostredi: EetEnvironment): String? {
        val max = z.maxIdTrzby()
        val zCislo = if (prostredi == EetEnvironment.PRODUKCE) 1 else 0
        var od = 1L
        var zkontrolovano = 0L
        while (od <= max) {
            val doo = od + ZdrojDb.STRANKA - 1
            val radky = z.trzby(od, doo)
            if (radky.any { !dataSedi(it, zCislo) }) return PravidloValidatoru.DATA_XML.kod
            zkontrolovano += radky.size
            od = doo + 1
        }
        // každá tržba (i s id mimo rozsah 1..max) musí být zkontrolovaná; id < 1 odmítá pravidlo `trzba_id`
        return if (zkontrolovano == z.pocetTrzeb()) null else PravidloValidatoru.TRZBA_ID.kod
    }

    private fun dataSedi(r: RadekTrzby, zCislo: Int): Boolean {
        val jednotka = r.idJednotky.toIntOrNull() ?: return false
        val pokladna = Pokladna(r.eic, jednotka, r.idPokl, zCislo, MEZNI_DOBA_MS)
        return DataTrzby.sestav(pokladna, r.poradCis, r.datTrzby, r.celkTrzba) == r.dataXml
    }

    private const val SEQUENCE: Byte = 0x30
    private const val BAJT = 0xFF
    private const val DLOUHA_DELKA = 0x80
    private const val BITU_V_BAJTU = 8
    private const val MAX_BAJTU_DELKY = 2
    private const val HEX = 16
    private const val MEZNI_DOBA_MS = 2000L

    /** První verze schématu s ročním mazáním. */
    private const val SCHEMA_S_MAZANIM = 2L

    /** Časy auditu mazání 2026-01-01 až 2099-12-31 UTC (stejně jako `casy_rok`). */
    private val CASY_AUDITU = 1_767_225_600L..4_102_444_799L
    private const val POCET = "(?:0|[1-9][0-9]{0,18})"
    private val MAZANI_OPRAVNENI = Regex("rok=([0-9]{4});trzba_max=$POCET")
    private val MAZANI_HOTOVO =
        Regex("hotovo;rok=([0-9]{4});trzeb=$POCET;cisel=$POCET;rady=[0-9]:$POCET(?:,[0-9]:$POCET)*")
}
