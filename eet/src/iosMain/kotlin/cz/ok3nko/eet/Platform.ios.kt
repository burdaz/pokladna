package cz.ok3nko.eet

import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import platform.Foundation.NSDate
import platform.Foundation.timeIntervalSince1970

actual fun defaultHttpClient(): HttpClient = HttpClient(Darwin)

actual fun epochSecondsNow(): Long = NSDate().timeIntervalSince1970.toLong()
