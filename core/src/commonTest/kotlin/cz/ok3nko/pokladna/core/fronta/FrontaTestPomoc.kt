@file:OptIn(ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.fronta

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.StaticConfig
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.odesilani.OdeslaniVysledek
import cz.ok3nko.eet.odesilani.PripravenaZprava
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.pripravDb
import cz.ok3nko.pokladna.core.db.pripravProdukci
import cz.ok3nko.pokladna.core.db.prod
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.platform.Trezor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.update

/** Zachycení logu (kap. 14.1): bez throwable – fronta ho nikdy nepředává. */
internal class LogFronty : LogWriter() {
    val zaznamy = AtomicReference<List<String>>(emptyList())

    override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) {
        zaznamy.update { it + "$severity $tag $message ${throwable?.let { "THROWABLE" } ?: ""}" }
    }

    fun text(): String = zaznamy.load().joinToString("\n")
}

/**
 * Prostředí testu fronty: fake odesílač, klíče, plánovač, DB s pokladnou, aktivním certifikátem a [trzeb] tržbami
 * `CEKA` (fixture, bez prvního pokusu). Fronta je aktivní (ne pasivní) s injektovaným nastavením.
 */
internal class FrontaTest(val adresar: String, val prostredi: EetEnvironment = EetEnvironment.PLAYGROUND) {
    val eet = FakeEet(prostredi)
    val odesilac get() = eet.odesilac
    val log = LogFronty()
    val o = Otevirac(adresar).also {
        it.eet = eet.parametry
        it.logger = Logger(StaticConfig(Severity.Verbose, listOf(log)))
    }
    val hodiny get() = o.hodiny

    suspend fun otevri(
        trzeb: Int = 1,
        cert: Boolean = true,
        nastaveni: NastaveniFronty = NastaveniFronty(),
        priprava: (TestDb) -> Unit = {},
    ): PokladnaCore {
        o.fronta = nastaveni
        val pr: (TestDb) -> Unit = { t ->
            t.pokladna()
            if (cert) t.certifikat(aktivni = true)
            repeat(trzeb) { t.trzba() }
            priprava(t)
        }
        if (prostredi == EetEnvironment.PRODUKCE) {
            val inst = pripravProdukci(adresar, pr)
            o.trezor.znacka = Trezor.Nalezeno(inst)
            o.trezor.casyFs[prostredi] = o.hodiny.cas - 60
            return o.prod()
        }
        pripravDb(adresar, prostredi, blok = pr)
        return o.ok(prostredi)
    }
}

/** Skript odpovědí podle pořadí odeslání (poslední se opakuje). */
internal fun FakeOdesilac.skript(vararg r: (PripravenaZprava) -> EetResult) {
    var i = 0
    odpoved = { z, _ ->
        val f = r[minOf(i, r.size - 1)]
        i++
        OdeslaniVysledek(f(z), 40, z.velikostB)
    }
}

internal fun docasna(kod: Int): (PripravenaZprava) -> EetResult = { z ->
    EetResult.DocasnaChyba(kod, "x", z.uuidZpravy, false, 200, null)
}

internal fun odmitnuto(kod: Int): (PripravenaZprava) -> EetResult = { z ->
    EetResult.Odmitnuto(kod, "x", z.uuidZpravy, false, 200, null)
}

internal val nedoruceno: (PripravenaZprava) -> EetResult = {
    EetResult.Nedoruceno(cz.ok3nko.eet.api.DuvodNedoruceni.SIT, "UnknownHostException", null, null)
}

internal fun prijatoPg(datPrij: Long? = null): (PripravenaZprava) -> EetResult = { z ->
    EetResult.Prijato(
        pokPro(z.uuidZpravy, EetEnvironment.PLAYGROUND),
        z.uuidZpravy,
        datPrij ?: z.datOdesl,
        true,
        emptyList(),
        false,
        200,
        "tx",
    )
}

/** Pokusy jako `stav|duvod|kod|prvni` v pořadí id. */
internal fun PokladnaCore.pokusy(): List<String> =
    driver.radky("SELECT stav, duvod, kod_chyby, prvni_zaslani FROM pokus_odeslani ORDER BY id", 4).map {
        it.replace("∅", "")
    }

internal fun PokladnaCore.stavyTrzeb(): List<String> = driver.radky("SELECT stav_eet FROM trzba ORDER BY id", 1)

internal fun PokladnaCore.pocet(sql: String): Long = driver.dotazLong(sql)!!

internal fun PokladnaCore.udalostiTypu(typ: String): List<String> =
    driver.radky("SELECT detail FROM udalost WHERE typ = '$typ' ORDER BY id", 1)

/** Volání v reálném čase (DB korutiny běží na Dispatchers.IO). */
internal suspend fun <T> naIo(blok: suspend () -> T): T = withContext(Dispatchers.Default) { blok() }
