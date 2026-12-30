package cz.ok3nko.pokladna.zkouska

import cz.ok3nko.pokladna.pozadi.pozorujOznameni
import platform.UIKit.UIApplicationWillEnterForegroundNotification

/**
 * Ověří značku „zkouška proběhla“ hned (při startu, dřív než vznikne UI) a pak před každým návratem do popředí; obdoba
 * `onStart` na Androidu (docs/56 kap. 4.1). Bez toho by stav zůstal `NEZJISTENO` a ostrá část by se nikdy neotevřela.
 * Ve stejnou chvíli [rizeni] ukončí zkoušku, která byla na pozadí příliš dlouho. Mimo [PrepinacZkouskyOstry] nic.
 */
internal fun sledujZnackuIos(
    prepinac: PrepinacZkousky,
    rizeni: BehZkousky?,
    pozoruj: (String?, () -> Unit) -> () -> Unit = ::pozorujOznameni,
) {
    val ostry = prepinac as? PrepinacZkouskyOstry ?: return
    ostry.overZnacku()
    pozoruj(UIApplicationWillEnterForegroundNotification) {
        ostry.overZnacku()
        rizeni?.predNavratem()
    }
}
