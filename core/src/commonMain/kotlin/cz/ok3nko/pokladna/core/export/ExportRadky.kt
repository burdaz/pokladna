package cz.ok3nko.pokladna.core.export

/** Sloupce CSV verze 1 (docs/35 kap. 7.3); pořadí = pořadí v souboru, nové sloupce jen na konec se zvýšením verze. */
internal enum class Sloupec(val nazev: String) {
    TYP_RADKU("typ_radku"),
    PORAD_CIS("porad_cis"),
    ROK("rok"),
    Z("z"),
    PORADI("poradi"),
    STAV_CISLA("stav_cisla"),
    UCEL("ucel"),
    PRIDELEN("pridelen"),
    UZAVREN("uzavren"),
    DUVOD_PROPADNUTI("duvod_propadnuti"),
    QR_RESTART("qr_po_restartu"),
    ZAEVIDOVANO_JAKO("zaevidovano_jako"),
    QR_PUVODNI_PORAD("qr_puvodni_porad"),
    REZERVACE_QR_KC("rezervace_qr_kc"),
    REZERVACE_CELKEM_KC("rezervace_celkem_kc"),
    TYP_TRZBY("typ_trzby"),
    DAT_TRZBY("dat_trzby"),
    CELK_TRZBA_KC("celk_trzba_kc"),
    HOTOVE_KC("hotove_kc"),
    PREVOD_KC("prevod_kc"),
    EIC_POPL("eic_popl"),
    ID_JEDNOTKY("id_jednotky"),
    ID_POKL("id_pokl"),
    STAV_EET("stav_eet"),
    POK("pok"),
    DAT_PRIJ("dat_prij"),
    PRIJETI_PO_S("prijeti_po_s"),
    ODCHYLKA_CASU_S("odchylka_casu_s"),
    POCET_POKUSU("pocet_pokusu"),
    PRVNI_POKUS_ODESL("prvni_pokus_odesl"),
    PRVNI_POKUS_VYSLEDEK("prvni_pokus_vysledek"),
    PRVNI_POKUS_BLOKOVAN("prvni_pokus_blokovan"),
    PRIJATO_UUID("prijato_uuid"),
    PRIJATO_DAT_ODESL("prijato_dat_odesl"),
    PRIJATO_TRANSACTION_ID("prijato_transaction_id"),
    POSLEDNI_VYSLEDEK("posledni_vysledek"),
    VAROVANI_FS("varovani_fs"),
    PUVODNI_PORAD_CIS("puvodni_porad_cis"),
    DUVOD_BEZ_VAZBY("duvod_bez_vazby"),
    POLOZKY("polozky"),
    CAS_UDALOSTI("cas_udalosti"),
    Z_PUVODNI("z_puvodni"),
    KONEC_STARE_RADY("konec_stare_rady"),
    PRVNI_NOVE_RADY("prvni_nove_rady"),
    DUVOD_UDALOSTI("duvod_udalosti"),
    NEUPLNE("neuplne"),
    INFO("info"),
    ;

    companion object {
        /** Verze formátu (metadata, název souboru, `export_dat.verze_formatu`). */
        const val VERZE = 1

        /** První řádek souboru (bez BOM), zakončený CRLF. */
        fun hlavicka(): String = entries.joinToString(Csv.ODDELOVAC.toString()) { it.nazev } + Csv.KONEC_RADKU
    }
}

/** Jeden řádek CSV: pole předformátovaná [Csv], neuvedená jsou prázdná. */
internal class RadekCsv(typ: String) {
    private val pole = Array(Sloupec.entries.size) { "" }

    init {
        pole[Sloupec.TYP_RADKU.ordinal] = Csv.text(typ)
    }

    operator fun set(s: Sloupec, hodnota: String) {
        pole[s.ordinal] = hodnota
    }

    fun serializuj(): String = pole.joinToString(Csv.ODDELOVAC.toString()) + Csv.KONEC_RADKU
}

/** Bajtový buffer exportu s horním limitem (kap. 7.6: soubor se drží v paměti, nad limit `PrilisVelky`). */
internal class BajtovyBufer(private val limit: Int) {
    // kousky pevné velikosti: růst bez kopírování a bez zdvojnásobování (špička paměti ≈ obsah + jeden kousek)
    private val kousky = ArrayList<ByteArray>()
    private var vKousku = KOUSEK
    var delka = 0
        private set

    /** `false`, když by přidání překročilo limit (nic se nepřidá). */
    fun pridej(b: ByteArray): Boolean {
        if (b.size.toLong() + delka > limit) return false
        var od = 0
        while (od < b.size) {
            if (vKousku == KOUSEK) {
                kousky += ByteArray(KOUSEK)
                vKousku = 0
            }
            val n = minOf(KOUSEK - vKousku, b.size - od)
            b.copyInto(kousky.last(), vKousku, od, od + n)
            vKousku += n
            od += n
        }
        delka += b.size
        return true
    }

    fun pridej(s: String): Boolean = pridej(s.encodeToByteArray())

    /**
     * Jediné pole přesné délky ([delka]) pro hash a zápis (bez další kopie). Kousky se po zkopírování uvolňují,
     * buffer je pak prázdný; volá se nejvýš jednou.
     */
    fun bajty(): ByteArray {
        val out = ByteArray(delka)
        var od = 0
        for (i in kousky.indices) {
            val n = minOf(KOUSEK, delka - od)
            kousky[i].copyInto(out, od, 0, n)
            kousky[i] = EMPTY
            od += n
        }
        kousky.clear()
        delka = 0
        vKousku = KOUSEK
        return out
    }

    private companion object {
        const val KOUSEK = 256 * 1024
        val EMPTY = ByteArray(0)
    }
}

/**
 * Detail auditu `klíč=hodnota;…` (docs/35 kap. 7.3): do CSV se dostanou jen hodnoty vybraných klíčů a ověřené tvarem
 * (allowlist), nikdy surový detail.
 */
internal class DetailAuditu(detail: String?) {
    private val klice: Map<String, String> = (detail ?: "").split(';').filter { it.isNotEmpty() }.associate {
        val i = it.indexOf('=')
        if (i < 0) it to "" else it.substring(0, i) to it.substring(i + 1)
    }

    fun ma(klic: String) = klice.containsKey(klic)

    /** Hodnota klíče, jen když celá odpovídá [tvar]; jinak `null`. */
    fun hodnota(klic: String, tvar: Regex): String? = klice[klic]?.takeIf { tvar.matches(it) }

    companion object {
        val PORAD = Regex("[0-9]{10}")
        val VYCET = Regex("[A-Z0-9_]{1,40}")

        /** `<a>-><b>` (a prázdné u prvního nastavení): původní a nové Z. */
        val PRECHOD = Regex("([0-9]?)->([0-9])")
    }
}
