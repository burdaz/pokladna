package cz.ok3nko.eet

import io.ktor.client.HttpClient

/**
 * HTTP klient EET s platformním enginem (OkHttp na Androidu/JVM, Darwin na iOS; docs/19).
 * Internal (docs/20 B4): mimo `eet` se k síti EET jde jen přes `ktorEetOdesilacFactory`.
 */
internal expect fun defaultHttpClient(): HttpClient

/** Aktuální čas v sekundách od epochy. */
expect fun epochSecondsNow(): Long
