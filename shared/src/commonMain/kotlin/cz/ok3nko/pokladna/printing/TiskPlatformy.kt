package cz.ok3nko.pokladna.printing

/**
 * Tisk v tomto procesu: jedna instance v Koin grafu `Povoleno`. Registruje ji jen platforma, která tisk umí (Android,
 * i ve zkušebním procesu); jinde v grafu není a UI tisk nenabízí.
 */
class TiskPlatformy(
    val sluzba: TiskovaSluzba,
    val uloziste: UlozisteTiskarny,
    val transporty: List<TransportTisku>,
)
