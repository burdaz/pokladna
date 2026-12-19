package cz.ok3nko.pokladna.export

/**
 * iOS: stub (docs/40 kap. 6.3). Export dat se na iOS nenabízí; implementace souborů (kopie, úklid, ochrana souboru)
 * přijde až ve fázi iOS novým návrhem. Bez výjimky Z12/Z12b.
 */
class SouboryExportuIos : SouboryExportu {
    override suspend fun zapis(cil: VybraneUmisteni, bajty: ByteArray): VysledekSouboru =
        VysledekSouboru.Chyba(TYP_NEPODPOROVANO)

    override suspend fun precti(zdroj: VybraneUmisteni, limit: Int): CteniSouboru =
        CteniSouboru.Chyba(TYP_NEPODPOROVANO)

    override suspend fun kopieProSdileni(nazev: String, bajty: ByteArray): VysledekSouboru =
        VysledekSouboru.Chyba(TYP_NEPODPOROVANO)

    override suspend fun uklid() = Unit
}
