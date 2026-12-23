package cz.ok3nko.pokladna.nastaveni.uctenka.logo

/** iOS: dekodér loga přijde ve fázi „iOS release“ (docs/51 kap. 7.2); do té doby se výběr loga nenabízí. */
class DekoderObrazkuIos : PlatformniDekoder {
    override val podporovano: Boolean = false

    override suspend fun dekoduj(bajty: ByteArray, format: FormatObrazku): VysledekDekodovani =
        VysledekDekodovani.NepodporovanyFormat
}
