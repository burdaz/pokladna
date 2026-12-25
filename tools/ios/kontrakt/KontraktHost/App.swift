// Prázdná hostitelská aplikace kontraktu trezoru (docs/54 kap. 3.2): slouží JEN k získání vývojového profilu
// a podpisové identity pro cz.ok3nko.pokladna.kontrakt. Nic nedělá; testovací binárku K/N do obalu vloží
// tools/ios/kontrakt-zarizeni.sh místo jejího spustitelného souboru.
import SwiftUI

@main
struct KontraktHostApp: App {
    var body: some Scene {
        WindowGroup {
            Text("Kontrakt trezoru")
        }
    }
}
