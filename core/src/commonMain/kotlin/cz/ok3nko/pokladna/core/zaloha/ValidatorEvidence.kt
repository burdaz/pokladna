package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.crypto.Sha256
import cz.ok3nko.pokladna.core.model.DuvodPropadnuti
import cz.ok3nko.pokladna.core.model.Pokladna
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.prodej.DataTrzby

/**
 * Kontext validace (docs/43 kap. 2.7): [prostredi] očekávané prostředí, [vytvorenoZalohy] čas z manifestu, [ted] čas
 * telefonu (`null` u odložené DB = jen čas telefonu, viz [mezCasu]).
 */
internal class KontextValidace(val prostredi: EetEnvironment, val vytvorenoZalohy: Long?, val ted: Long) {
    /** Nejpozdější čas v evidenci: 5 minut po záloze i po čase telefonu (kap. 2.7). */
    val mezCasu: Long get() = minOf(vytvorenoZalohy ?: Long.MAX_VALUE, ted) + TOLERANCE_S

    companion object {
        const val TOLERANCE_S = 300L
    }
}

/**
 * Společný validátor evidence (docs/43 kap. 2.7), používá ho obnova na celou DB a doslání na převáděné tržby.
 * Dotazy jsou v [ZdrojDb]; tady je pořadí, výčty a znovusestavení Dat. Výsledek je kód **prvního porušeného
 * pravidla** (`null` = bez nálezu), nikdy hodnota z cizího souboru. Každý trigger schématu je v [MapaTriggeru]
 * přiřazen k pravidlu, nebo má důvod vynechání (`MapaTriggeruTest`).
 *
 * Neprokáže, že důsledně a konzistentně upravená záloha je pravdivá: není podepsaná (docs/43 R2).
 */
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
        PravidloValidatoru.CASY_TRZBA,
        PravidloValidatoru.CASY_POKUS,
        PravidloValidatoru.CASY_UDALOST,
        PravidloValidatoru.CASY_CISLO,
        PravidloValidatoru.CASY_OSTATNI,
        PravidloValidatoru.DAT_PRIJ,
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
        PravidloValidatoru.CERTIFIKAT_ALIAS,
        PravidloValidatoru.UZAVERKA_NAVAZNOST,
        PravidloValidatoru.VYDANA_PORADI,
        PravidloValidatoru.VYDANA_POPIS,
    )

    /** Pravidla validátoru čtená počtem (pořadí kontroly). */
    val SQL_PRAVIDLA: List<PravidloValidatoru> get() = POCTY

    /** Celá DB; `null` = bez nálezu, jinak kód pravidla. */
    fun over(z: ZdrojDb, k: KontextValidace): String? {
        for (p in POCTY) {
            if (z.porusena(p, k.mezCasu) != 0L) return p.kod
        }
        return vyctyADer(z) ?: dataTrzeb(z, k.prostredi)
    }

    private fun vyctyADer(z: ZdrojDb): String? {
        val duvody = z.duvodyPropadnuti() ?: return PravidloValidatoru.CISLO_PROPADNUTI.kod
        if (duvody.any { d -> DuvodPropadnuti.entries.none { it.kod == d } }) return PravidloValidatoru.CISLO_PROPADNUTI.kod
        val typy = z.typyUdalosti() ?: return PravidloValidatoru.UDALOST_TYP.kod
        if (typy.any { t -> TypUdalosti.entries.none { it.kod == t } }) return PravidloValidatoru.UDALOST_TYP.kod
        val certy = z.certifikaty() ?: return PravidloValidatoru.CERTIFIKAT_DER.kod
        if (certy.any { (otisk, hex) -> !derSedi(otisk, hex) }) return PravidloValidatoru.CERTIFIKAT_DER.kod
        return null
    }

    /** SHA-256 DER = `otisk_sha256` a DER začíná SEQUENCE (0x30); parsování X.509 patří importu (kap. 5.1 `31`). */
    private fun derSedi(otisk: String, hex: String): Boolean {
        val der = rozlozHex(hex) ?: return false
        return der.isNotEmpty() && der[0] == SEQUENCE && soucet(Sha256.digest(der)) == otisk
    }

    private fun soucet(b: ByteArray) = b.joinToString("") { (it.toInt() and BAJT).toString(HEX).padStart(2, '0') }

    private fun rozlozHex(s: String): ByteArray? {
        if (s.length % 2 != 0) return null
        val v = ByteArray(s.length / 2)
        for (i in v.indices) {
            val h = s[2 * i].digitToIntOrNull(HEX) ?: return null
            val l = s[2 * i + 1].digitToIntOrNull(HEX) ?: return null
            v[i] = (h * HEX + l).toByte()
        }
        return v
    }

    /** Data každé tržby se znovu sestaví ze sloupců a musí být bajtově stejná (kap. 2.7). */
    private fun dataTrzeb(z: ZdrojDb, prostredi: EetEnvironment): String? {
        val max = z.maxIdTrzby()
        val zCislo = if (prostredi == EetEnvironment.PRODUKCE) 1 else 0
        var od = 1L
        while (od <= max) {
            val doo = od + ZdrojDb.STRANKA - 1
            for (r in z.trzby(od, doo)) {
                val jednotka = r.idJednotky.toIntOrNull() ?: return PravidloValidatoru.DATA_XML.kod
                val sestaveno = DataTrzby.sestav(Pokladna(r.eic, jednotka, r.idPokl, zCislo, MEZNI_DOBA_MS), r.poradCis, r.datTrzby, r.celkTrzba)
                if (sestaveno != r.dataXml) return PravidloValidatoru.DATA_XML.kod
            }
            od = doo + 1
        }
        return null
    }

    private const val SEQUENCE: Byte = 0x30
    private const val BAJT = 0xFF
    private const val HEX = 16
    private const val MEZNI_DOBA_MS = 2000L
}
