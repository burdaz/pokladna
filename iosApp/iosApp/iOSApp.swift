import SwiftUI
import Shared

@main
struct iOSApp: App {
    init() {
        // Graf DI jednou za proces, před první kompozicí (PokladnaDi.ios.kt)
        PokladnaDi_iosKt.startPokladnaDi()
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
        }
    }
}
