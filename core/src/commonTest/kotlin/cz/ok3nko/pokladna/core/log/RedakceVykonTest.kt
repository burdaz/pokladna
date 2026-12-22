package cz.ok3nko.pokladna.core.log

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/** Nepřátelské vstupy (ReDoS) pro každé pravidlo redakce, delší než tvrdý limit vstupu. */
internal fun nepratelskeVstupy(): Map<String, String> {
    val n = Redakce.LIMIT_VSTUPU + 4_000
    fun opak(vzor: String) = vzor.repeat(n / vzor.length + 1).take(n)
    val nahoda = Random(42)
    val znaky = "<@=:/-_aA1. \"'+(),\n"
    return mapOf(
        "email bez @" to opak("a.") + ":",
        "email mnoho @" to opak("a".repeat(64) + "@" + "a.".repeat(120)),
        "email @ a tečky" to "a@" + opak("a."),
        "email tld" to opak("a@a.") + "a",
        "pem bez konce" to opak("-----BEGIN "),
        "pem hlavička" to "-----BEGIN A-----" + opak("x"),
        "pem mnoho" to opak("-----BEGIN A-----\n"),
        "pem bez pomlček" to opak("-----BEGIN AAAA"),
        "xml jméno bez dvojtečky" to opak("<" + "a".repeat(70)),
        "xml dlouhé jméno" to "<" + opak("a"),
        "xml jen <" to opak("<"),
        "xml a<" to opak("a<"),
        "xml <a:" to opak("<a:"),
        "base64 63" to opak("A".repeat(63) + "!"),
        "base64 cesta" to "/" + opak("ab/"),
        "base64 dlouhé" to opak("Ab9+"),
        "hex" to opak("a"),
        "iban mezery" to opak("CZ12 "),
        "iban skupiny" to "CZ12" + opak(" 1234"),
        "eic" to opak("CZ1234567 "),
        "rc" to opak("123456/"),
        "účet předčíslí" to opak("1-"),
        "účet" to opak("1234567890/123 "),
        "účet číslice" to opak("1") + "/",
        "heslo klíč bez =" to opak("pass"),
        "heslo dlouhé slovo" to opak("a") + "pass",
        "heslo uvozovka bez konce" to "pass=\"" + opak("x"),
        "heslo mnoho uvozovek" to opak("pass:'"),
        "heslo identifikátor" to opak("x_") + "pin=1",
        "heslo mezery" to opak("pass          "),
        "heslo pin=" to opak("pin="),
        "mac řada" to opak("aa:"),
        "mac bez konce" to opak("aa:aa:aa:aa:aa:g"),
        "řídicí znaky" to opak("\u0001"),
        "náhodný mix" to CharArray(n) { znaky[nahoda.nextInt(znaky.length)] }.concatToString(),
    )
}

/** Doba nejpomalejšího ze tří způsobů redakce (zpráva, stacktrace, řádek exportu). */
internal fun nejdelsiRedakce(vstup: String): Duration {
    var nejdele = Duration.ZERO
    listOf<(String) -> String>(Redakce::zprava, Redakce::stacktrace, Redakce::radekExportu).forEach { f ->
        val start = TimeSource.Monotonic.markNow()
        f(vstup)
        val doba = start.elapsedNow()
        if (doba > nejdele) nejdele = doba
    }
    return nejdele
}

class RedakceVykonTest {
    /** Hrubá pojistka na všech platformách (K/N regex je pomalejší); přísný limit 200 ms v JVM testu. */
    @Test
    fun nepratelskyVstupBezKatastrofalnihoNavraceni() {
        val doby = nepratelskeVstupy().mapValues { (_, v) -> nejdelsiRedakce(v) }
        val nejpomalejsi = doby.entries.sortedByDescending { it.value }.take(5)
        println("nejpomalejší redakce: " + nejpomalejsi.joinToString { "${it.key}=${it.value}" })
        doby.forEach { (nazev, doba) -> assertTrue(doba < 3.seconds, "$nazev: $doba") }
    }
}
