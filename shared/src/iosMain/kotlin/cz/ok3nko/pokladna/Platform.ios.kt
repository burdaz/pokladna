package cz.ok3nko.pokladna

import cz.ok3nko.pokladna.core.db.stavOchranySouboruIos
import cz.ok3nko.pokladna.pozadi.UIKitOmezeniPozadi
import platform.UIKit.UIDevice

actual fun platformName(): String =
    "${UIDevice.currentDevice.systemName} ${UIDevice.currentDevice.systemVersion}, ${UIDevice.currentDevice.model}"

internal actual fun stavOchranySouboru(): String? = stavOchranySouboruIos()

internal actual fun jeIos(): Boolean = true

internal actual fun stavPozadiProDiagnostiku(): String? = UIKitOmezeniPozadi.popisProDiagnostiku()
