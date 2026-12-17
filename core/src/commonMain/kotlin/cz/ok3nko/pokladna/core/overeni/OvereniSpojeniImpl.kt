package cz.ok3nko.pokladna.core.overeni

import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.model.TrzbaHlavicka
import cz.ok3nko.eet.odesilani.DruhChybyPripravy
import cz.ok3nko.eet.odesilani.EetOdesilac
import cz.ok3nko.eet.odesilani.Priprava
import cz.ok3nko.eet.odesilani.PripravenaZprava
import cz.ok3nko.pokladna.core.cas.VypocetCasu
import cz.ok3nko.pokladna.core.db.BranaDb
import cz.ok3nko.pokladna.core.db.DbZavrenaException
import cz.ok3nko.pokladna.core.db.PokladnaDb
import cz.ok3nko.pokladna.core.db.ZapisDb
import cz.ok3nko.pokladna.core.fronta.AuditFronty
import cz.ok3nko.pokladna.core.fronta.CertifikatPokusu
import cz.ok3nko.pokladna.core.fronta.Lhuty
import cz.ok3nko.pokladna.core.fronta.OdesilacProOvereni
import cz.ok3nko.pokladna.core.fronta.PodpisProcesu
import cz.ok3nko.pokladna.core.fronta.PodpisVysledek
import cz.ok3nko.pokladna.core.fronta.PolitikaProstredi
import cz.ok3nko.pokladna.core.log.Tagy
import cz.ok3nko.pokladna.core.model.Pokladna
import cz.ok3nko.pokladna.core.platform.ParametryEet
import cz.ok3nko.pokladna.core.prodej.DataTrzby
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

/**
 * [OvereniSpojeni] nad DB jedné instance `core`. Nic z číselné řady, `trzba` ani `pokus_odeslani` se nepoužije ani
 * nezapíše; jediný zápis je audit `OVERENI_SPOJENI` (trigger `udalost_overeni_spojeni`, tvar
 * `vysledek=<V>[;kod=<k>];cert=<id>[;uuid=<uuid>]`).
 *
 * Údaje Dat: EIČ, `id_jednotky`, `id_pokl` z pokladny v DB; `porad_cis` = [PORAD_CIS] (ne číslo z řady, nikdy
 * nekoliduje s `RRZNNNNNNN`), `dat_trzby` = `dat_odesl`, `celk_trzba` = [CELKEM_HALERE].
 *
 * Mapování na hodnoty `V` triggeru: [VyhodnoceniOvereni]; chyba přípravy zprávy = `LOKALNI_CHYBA`, výjimka z `odesli`
 * = `PRERUSENO`.
 *
 * @param zdrojOdesilace jediný zdroj odesílače: `FrontaEet.odesilacProOvereni` (továrnu volá jen fronta, kontrola Z18)
 * @param povoleno B-2 pro ověřovací zprávu; produkce [PolitikaProstredi.overeniPovoleno], jinak jen testy
 */
@Suppress("LongParameterList") // závislosti služby; sestavuje je jediné místo (PokladnaCore)
internal class OvereniSpojeniImpl(
    private val prostredi: EetEnvironment,
    private val zapis: ZapisDb,
    private val brana: BranaDb,
    private val db: PokladnaDb,
    private val p: ParametryEet,
    private val zdrojOdesilace: suspend () -> OdesilacProOvereni,
    private val podpis: PodpisProcesu,
    private val ted: () -> Long,
    private val casFs: () -> Long?,
    private val realnyCas: () -> Long,
    private val uuid: () -> String,
    logger: Logger?,
    private val povoleno: (EetEnvironment) -> Boolean = PolitikaProstredi::overeniPovoleno,
) : OvereniSpojeni {
    private val log = logger?.withTag(Tagy.EET)

    /** Ověření se řadí za sebe (jedno rozpracované na DB). */
    private val zamek = Mutex()

    override suspend fun overSpojeni(): VysledekOvereniSpojeni {
        // B-2 před jakýmkoli I/O: při zavřené bráně se v PRODUKCI nevytvoří odesílač ani podepisovač
        if (!povoleno(prostredi)) return VysledekOvereniSpojeni.Zavreno
        val v = zamek.withLock { zachyt { postup() } }
        log?.i { "Ověření spojení: ${v::class.simpleName}" }
        return v
    }

    /** Hranice služby: nikdy nehází kromě zrušení volajícího. */
    @Suppress("TooGenericExceptionCaught")
    private suspend fun zachyt(blok: suspend () -> VysledekOvereniSpojeni): VysledekOvereniSpojeni = try {
        blok()
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("SwallowedException") e: DbZavrenaException) {
        VysledekOvereniSpojeni.DbNedostupna(brana.zdravi.value)
    } catch (e: Exception) {
        log?.w { "Ověření spojení selhalo: ${e::class.simpleName}" }
        VysledekOvereniSpojeni.Chyba(e::class.simpleName ?: "?")
    }

    private class Podklad(val pokladna: Pokladna?, val cert: CertifikatPokusu?, val datPrij: Long?)

    @Suppress("ReturnCount") // postupné kontroly před odesláním
    private suspend fun postup(): VysledekOvereniSpojeni {
        val podklad = withContext(zapis.dispatcher) { brana.operace { brana.hlidej { db.podklad() } } }
        val pokladna = podklad.pokladna ?: return VysledekOvereniSpojeni.Nenakonfigurovano
        val cert = podklad.cert ?: return VysledekOvereniSpojeni.CertifikatChybi
        val datOdesl = realnyCas()
        nepouzitelny(cert, datOdesl, podklad.datPrij)?.let { return VysledekOvereniSpojeni.CertifikatNepouzitelny(it) }
        val dataXml = DataTrzby.sestav(pokladna, PORAD_CIS, datOdesl, CELKEM_HALERE)
            ?: return lokalni(cert, DruhChybyPripravy.SESTAVENI)
        val odesilac = when (val z = zdrojOdesilace()) {
            is OdesilacProOvereni.Ok -> z.odesilac
            OdesilacProOvereni.Zavreno -> return VysledekOvereniSpojeni.Zavreno
            OdesilacProOvereni.Nepovoleno -> return VysledekOvereniSpojeni.Nepovoleno
            OdesilacProOvereni.Nedostupny -> return VysledekOvereniSpojeni.OdesilacNedostupny
        }
        val h = TrzbaHlavicka(uuid(), datOdesl, prvniZaslani = true, overeni = true)
        val zprava = when (val pr = podpis.priprav { priprav(odesilac, cert, h, dataXml) }) {
            is PodpisVysledek.Ok -> when (val r = pr.priprava) {
                is Priprava.Ok -> r.zprava
                is Priprava.Chyba -> return lokalni(cert, r.druh)
            }

            // limit, zaseknutý předchozí podpis nebo výjimka podepisovače (jen typ, zpráva může nést alias)
            else -> return lokalni(cert, DruhChybyPripravy.PODPIS)
        }
        if (!zprava.jeCerstva()) return lokalni(cert, DruhChybyPripravy.SESTAVENI)
        return odesli(odesilac, zprava, cert, pokladna.mezniDobaMs)
    }

    private fun PokladnaDb.podklad(): Podklad = Podklad(
        konfiguraceQueries.pokladna().executeAsOneOrNull()?.let {
            Pokladna(it.eic_popl, it.id_jednotky.toInt(), it.id_pokl, it.cislo_zarizeni.toInt(), it.mezni_doba_ms)
        },
        certifikatQueries.aktivni().executeAsOneOrNull()
            ?.let { CertifikatPokusu(it.id, it.alias, it.der, it.platny_od, it.platny_do, it.otisk_sha256) },
        pokusQueries.datPrijOvereny(VypocetCasu.MEZ_DB_S).executeAsOneOrNull()?.dat_prij,
    )

    /** Jako první pokus fronty (`odesliJednu`): `tedRef` s ověřeným `dat_prij`, rezerva platnosti, alias. */
    private fun nepouzitelny(cert: CertifikatPokusu, datOdesl: Long, datPrij: Long?): DuvodNepouzitelnosti? {
        val platiDo = Lhuty.tedRef(ted(), casFs(), datPrij) + Lhuty.REZERVA_PLATNOSTI_S
        return when {
            cert.platnyDo <= platiDo -> DuvodNepouzitelnosti.VYPRSI
            cert.platnyOd > datOdesl -> DuvodNepouzitelnosti.NEPLATI_JESTE
            !PolitikaProstredi.aliasOdpovida(cert.alias, cert.otiskSha256, prostredi) -> DuvodNepouzitelnosti.ALIAS
            else -> null
        }
    }

    /** Blokující podpis (AndroidKeyStore = IPC) běží v [PodpisProcesu], sdíleném s frontou. */
    private fun priprav(odesilac: EetOdesilac, cert: CertifikatPokusu, h: TrzbaHlavicka, dataXml: String): Priprava {
        val signer = p.klice.podepisovac(prostredi, cert.alias, cert.der)
        return odesilac.priprav(signer, h, dataXml)
    }

    @Suppress("ReturnCount")
    private suspend fun odesli(
        odesilac: EetOdesilac,
        zprava: PripravenaZprava,
        cert: CertifikatPokusu,
        mezniDobaMs: Long,
    ): VysledekOvereniSpojeni {
        val timeout = mezniDobaMs.coerceIn(EetOdesilac.MIN_TIMEOUT_MS, EetOdesilac.MAX_TIMEOUT_MS)
        val o = try {
            odesilac.odesli(zprava, timeout)
        } catch (e: CancellationException) {
            // po zahájení `odesli`: zrušení se zapíše (zpráva mohla odejít) a pošle dál; zámek se uvolní
            withContext(NonCancellable) { zapisAudit("PRERUSENO", null, cert.id, zprava.uuidZpravy) }
            throw e // CancellationException je podtřída ISE – první
        } catch (e: IllegalArgumentException) {
            return chybaOdesli(e, cert, zprava)
        } catch (e: IllegalStateException) {
            return chybaOdesli(e, cert, zprava)
        }
        val v = VyhodnoceniOvereni.vyhodnot(o, zprava.uuidZpravy, prostredi)
        withContext(NonCancellable) { zapisAudit(v.audit, v.kod, cert.id, zprava.uuidZpravy) }
        return v.vysledek
    }

    /** Chyba programu z kontrol před I/O (stáří, prostředí): nic neodešlo. */
    private suspend fun chybaOdesli(
        e: Exception,
        cert: CertifikatPokusu,
        zprava: PripravenaZprava,
    ): VysledekOvereniSpojeni {
        withContext(NonCancellable) { zapisAudit("LOKALNI_CHYBA", null, cert.id, zprava.uuidZpravy) }
        return VysledekOvereniSpojeni.Chyba(e::class.simpleName ?: "?")
    }

    private suspend fun lokalni(cert: CertifikatPokusu, druh: DruhChybyPripravy): VysledekOvereniSpojeni {
        zapisAudit("LOKALNI_CHYBA", null, cert.id, null)
        return VysledekOvereniSpojeni.LokalniChyba(druh)
    }

    /** Selhání auditu výsledek neskrývá (zpráva už odešla); jen log. */
    @Suppress("TooGenericExceptionCaught")
    private suspend fun zapisAudit(vysledek: String, kod: Int?, cert: Long, uuidZpravy: String?) {
        val detail = buildString {
            append("vysledek=").append(vysledek)
            if (kod != null) append(";kod=").append(kod)
            append(";cert=").append(cert)
            if (uuidZpravy != null) append(";uuid=").append(uuidZpravy.lowercase())
        }
        try {
            val cas = ted()
            zapis.zapis { AuditFronty.overeniSpojeni(this, detail, cas) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log?.w { "Audit ověření spojení selhal: ${e::class.simpleName}" }
        }
    }

    companion object {
        /**
         * Číslo v Datech ověřovací zprávy: písmena nikdy nekolidují s číslem z řady (`RRZNNNNNNN`, 10 číslic) a zpráva
         * se neeviduje, takže unikátnost nehraje roli. Znaky podle XSD `string25`.
         */
        const val PORAD_CIS = "OVERENI"

        /** Celková částka v Datech (1,00 Kč v haléřích) – ověřovací zpráva se neeviduje. */
        const val CELKEM_HALERE = 100L
    }
}
