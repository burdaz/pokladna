package cz.ok3nko.pokladna.core.zaloha

import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.UlozisteDb
import cz.ok3nko.pokladna.core.db.CasovyLimitCteniException
import cz.ok3nko.pokladna.core.db.KontrolaZalohyException
import cz.ok3nko.pokladna.core.db.NazevSouboru
import cz.ok3nko.pokladna.core.db.OTISKY
import cz.ok3nko.pokladna.core.db.OtiskSchematu
import cz.ok3nko.pokladna.core.db.PokladnaDb
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.SnimekZalohy
import cz.ok3nko.pokladna.core.db.SouborDb
import cz.ok3nko.pokladna.core.db.kodDb
import cz.ok3nko.pokladna.core.platform.Hodiny
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

/** Ověřená dočasná kopie DB ze zálohy, připravená pro Z3b (docs/43 kap. 2.4). */
internal class OverenaZaloha(val manifest: ManifestZalohy, val tmp: NazevSouboru.Smazatelny.ObnovaTmp)

/** Interní výsledek čtení cizího souboru, který není náhledem. */
private class Konec(val vysledek: ObnovaVysledek<Nothing>) : RuntimeException("Obnova skončila")

/**
 * [ObnovaZalohy] nad úložištěm (docs/43 kap. 2.3–2.8). Kroky: manifest a limity ze skutečných bajtů → volné místo →
 * proudové rozbalení do `….db.obnova.tmp` → SHA-256 a velikost → zpevněné čtení ([CteniZdroje]): verze, otisk celého
 * schématu → [SnimekZalohy.over] → [ValidatorEvidence] → náhled. Log: jen název kontroly a `simpleName`.
 */
internal class ObnovaZalohyDb(
    private val u: UlozisteDb,
    private val prostredi: EetEnvironment,
    private val hodiny: Hodiny,
    private val verzeAplikace: Int,
    private val log: Logger?,
    /** Časový rozpočet zpevněného čtení cizího souboru; testy ho zkracují. */
    private val rozpocetMs: Long = CteniZdroje.ROZPOCET_MS,
) : ObnovaZalohy {
    private val zamek = Mutex()
    private val soubor = SouborDb(prostredi)

    /** Poslední úspěšně ověřená kopie (pro Z3b); mění se jen pod [zamek]. */
    @kotlin.concurrent.Volatile
    internal var overena: OverenaZaloha? = null
        private set

    override suspend fun nacti(zip: ByteArray): ObnovaVysledek<NahledObnovy> {
        if (!u.baleni.podporovano) return ObnovaVysledek.Nepodporovano
        return zamek.withLock {
            var ok = false
            try {
                withContext(Dispatchers.IO) { nactiPodZamkem(zip) }.also { ok = it is ObnovaVysledek.Ok }
            } catch (e: CancellationException) {
                throw e
            } catch (k: Konec) {
                k.vysledek
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                mapuj(e)
            } finally {
                if (!ok) {
                    withContext(NonCancellable) { smazTmp() }
                    overena = null
                }
            }
        }
    }

    override suspend fun uklid() {
        zamek.withLock {
            withContext(NonCancellable + Dispatchers.IO) {
                overena = null
                smazTmp()
            }
        }
    }

    private fun smazTmp() {
        for (n in soubor.obnovaTmpVse) {
            try {
                u.upravy.smaz(n)
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                log?.w { "Obnova: smazání dočasné kopie selhalo: ${e::class.simpleName}" }
            }
        }
    }

    @Suppress("ThrowsCount") // každá kontrola vstupu má svůj výsledek
    private fun nactiPodZamkem(zip: ByteArray): ObnovaVysledek<NahledObnovy> {
        smazTmp()
        overena = null
        val baleni = u.baleni
        // 1) celý ZIP: přesné položky, limity z reálných bajtů, CRC; SHA-256 DB pro porovnání s manifestem
        val prohlidka = baleni.zkontroluj(zip)
        val manifest = ManifestZalohy.parse(prohlidka.manifest)
        if (manifest.prostredi != prostredi.kodDb || manifest.rezim != RezimDb.PLNY.kod) {
            konec(ObnovaVysledek.JineProstredi)
        }
        if (manifest.dbBajtu != prohlidka.db.bajtu || manifest.dbSha256 != prohlidka.db.sha256) {
            konec(ObnovaVysledek.NeplatnyFormat("sha"))
        }
        if (manifest.schema > PokladnaDb.Schema.version || novejsiAplikace(manifest)) konec(ObnovaVysledek.NovejsiVerze)
        // 2) volné místo
        val potreba = 2 * manifest.dbBajtu + REZERVA
        val volne = u.upravy.volneMisto()
        if (volne < potreba) konec(ObnovaVysledek.MaloMista(potreba - volne))
        // 3) proudové rozbalení; soubor se používá až po konci ZIPu a porovnání otisku
        val zapsano = u.upravy.zapisProudove(soubor.obnovaTmp) { sink -> baleni.rozbal(zip, sink) }
        if (zapsano.db.sha256 != manifest.dbSha256 || zapsano.db.bajtu != manifest.dbBajtu) {
            konec(ObnovaVysledek.NeplatnyFormat("sha"))
        }
        // 4) zpevněné čtení: verze, otisk schématu, pak integrita a validátor
        val nahled = CteniZdroje(u).otevri(soubor.obnovaTmp, immutable = true, rozpocetMs = rozpocetMs) { z ->
            over(z, manifest)
        }
        overena = OverenaZaloha(manifest, soubor.obnovaTmp)
        return ObnovaVysledek.Ok(nahled)
    }

    @Suppress("ThrowsCount")
    private fun over(z: ZdrojDb, manifest: ManifestZalohy): NahledObnovy {
        val verze = z.verze() ?: konec(ObnovaVysledek.KontrolaSelhala("verze"))
        if (verze != manifest.schema) konec(ObnovaVysledek.KontrolaSelhala("verze"))
        if (verze > PokladnaDb.Schema.version) konec(ObnovaVysledek.NovejsiVerze)
        val schema = z.schema() ?: konec(ObnovaVysledek.KontrolaSelhala("schema"))
        // otisk celého schématu před čímkoli dalším; neznámá verze nemá otisk = neshoda
        if (OtiskSchematu.overCizi(schema, verze, OTISKY) != null) konec(ObnovaVysledek.KontrolaSelhala("schema"))
        if (verze < PokladnaDb.Schema.version) konec(ObnovaVysledek.StarsiSchema(verze))
        try {
            SnimekZalohy.over(u, soubor.obnovaTmp, prostredi, RezimDb.PLNY, null)
        } catch (e: KontrolaZalohyException) {
            val jine = e.kontrola == "prostredi"
            konec(if (jine) ObnovaVysledek.JineProstredi else ObnovaVysledek.KontrolaSelhala(e.kontrola))
        }
        val kontext = KontextValidace(prostredi, manifest.vytvoreno, hodiny.ted())
        ValidatorEvidence.over(z, kontext)?.let { konec(ObnovaVysledek.KontrolaSelhala("validator_$it")) }
        return NahledSestaveni.sestav(manifest, z.udaje(), hodiny.ted(), prostredi)
    }

    private fun novejsiAplikace(m: ManifestZalohy) = verzeAplikace > 0 && m.aplikace > verzeAplikace

    private fun konec(v: ObnovaVysledek<Nothing>): Nothing = throw Konec(v)

    private fun mapuj(e: Exception): ObnovaVysledek<Nothing> = when (e) {
        is ZalohaPrilisVelkaException -> ObnovaVysledek.PrilisVelka

        is ZalohaZipException -> {
            log?.w { "Obnova: kontrola zip selhala (${e.duvod})" }
            ObnovaVysledek.NeplatnyFormat("zip")
        }

        is ManifestNeplatnyException -> {
            log?.w { "Obnova: kontrola manifest selhala (${e.duvod})" }
            ObnovaVysledek.NeplatnyFormat("manifest")
        }

        is CasovyLimitCteniException -> ObnovaVysledek.CasovyLimit

        else -> {
            log?.w { "Obnova selhala: ${e::class.simpleName}" }
            ObnovaVysledek.Chyba(e::class.simpleName ?: "?")
        }
    }

    private companion object {
        const val REZERVA = 10L * 1024 * 1024
    }
}
