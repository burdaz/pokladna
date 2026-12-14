package cz.ok3nko.pokladna

import androidx.compose.ui.window.ComposeUIViewController

// Název volá Swift (iosApp/ContentView.swift: MainViewControllerKt.MainViewController()), konvence šablony CMP.
@Suppress("ktlint:standard:function-naming")
fun MainViewController() = ComposeUIViewController { App() }
