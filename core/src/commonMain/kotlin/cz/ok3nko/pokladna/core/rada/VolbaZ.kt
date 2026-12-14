@file:OptIn(ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.rada

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.KonfiguracePokladny
import cz.ok3nko.pokladna.core.OdpovediOnboardingu
import cz.ok3nko.pokladna.core.OdpovediVolby
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.RozhodnutiZarizeni
import cz.ok3nko.pokladna.core.RucniVylouceni
import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.core.VarovaniUdaju
import cz.ok3nko.pokladna.core.VolbaZVysledek
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.db.DbZavrenaException
import cz.ok3nko.pokladna.core.db.PokladnaDb
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.model.DuvodPropadnuti
import cz.ok3nko.pokladna.core.model.Pokladna
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.prodej.AuditProdeje
import cz.ok3nko.pokladna.core.zarizeni.KrokZarizeni
import cz.ok3nko.pokladna.core.zarizeni.Podklad
import cz.ok3nko.pokladna.core.zarizeni.Situace
import cz.ok3nko.pokladna.core.zarizeni.StavZnacky
import cz.ok3nko.pokladna.core.zarizeni.ZdrojDetekceDb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.update
import kotlin.coroutines.cancellation.CancellationException
import kotlin.uuid.Uuid

/**
 * Čerstvé čtení před transakcí volby (docs/25 kap. 6.3): instalace a aktivní certifikát z DB, značka, alias
 * a stavy řady z trezoru (mimo zápisový dispečer, op N5). Ne data class; `toString` bez značky a instalace.
 */
internal class CteniVolby(
    val instalace: String,
    val aktivni: String?,
    val znacka: Trezor<String>,
    val alias: Trezor<Boolean>?,
    val stavy: Trezor<List<StavRady>>,
) {
    override fun toString() = "CteniVolby(stavy=${stavy::class.simpleName})"
}

/** Výsledek transakce volby: zapsáno (nová instalace, propadlá čísla), nebo odmítnuto bez zápisu. */
private sealed interface VysledekTx {
    class Zapsano(val novaInstalace: String?, val propadla: List<String>) : VysledekTx

    class Odmitnuto(val vysledek: ZmenaZVysledek) : VysledekTx
}

/**
 * Volba Z a konfigurace pokladny (docs/25 kap. 6, 8, 9, 10) – **jediný soubor** se změnou Z a instalace
 * (`zmenitZarizeni`, `novaInstalace`; kontrola Z15b) a s auditem volby (Z17).
 *
 * - Zápis běží na `zapis.dispatcher` v `NonCancellable` a `brana.operace`; token volby (`r ===`, generace, rok)
 *   se ověří na dispečeru, situace, volná Z a hodiny znovu **v transakci** ([MERGE], docs/24 kap. 14).
 * - Pořadí v transakci: `CISLO_PROPADLO` → audit vyřešení → `zmenitZarizeni`/`zalozitPokladnu` →
 *   `novaInstalace`, vše se stejným `ted` (triggery `pokladna_z_audit*`, `db_info_instalace_audit`).
 * - Po commitu: rozhodnutí `null`, generace volby, teprve potom značka (nové) instalace – i po zavření DB přímo
 *   přes trezor; po commitu je výsledek vždy [ZmenaZVysledek.Zmeneno] (oponent 7).
 * - Detail auditu jen z enumů, čísel a ověřených čísel účtenek (kap. 8): nikdy EIČ, instalace, značka, alias.
 */
@Suppress("TooManyFunctions") // volba Z a konfigurace v jednom souboru (kontroly Z15b, Z17 hlídají cestu)
internal class VolbaZ(private val core: PokladnaCore) : KonfiguracePokladny {

    /** Test: mezi commitem a zápisem značky (`zavri()` po commitu, oponent 7). */
    internal var hakPoCommitu: (suspend () -> Unit)? = null

    // --- volba nového Z (kap. 6.3) ---

    @Suppress("ReturnCount") // strážní podmínky před transakcí, každá s vlastním výsledkem
    suspend fun zvolZ(
        volba: VolbaZVysledek.Volba,
        z: Int,
        idPokl: String,
        odp: OdpovediVolby,
    ): ZmenaZVysledek = vysledek("Volba Z") {
        if (core.prostredi != EetEnvironment.PRODUKCE || core.rezim != RezimDb.PLNY) {
            return@vysledek ZmenaZVysledek.Nepovoleno
        }
        val t = volba.token ?: return@vysledek ZmenaZVysledek.Neaktualni
        if (!ValidacePokladny.idPoklOk(idPokl)) {
            return@vysledek ZmenaZVysledek.NeplatneUdaje(listOf(ValidacePokladny.POLE_ID_POKL))
        }
        if (jeKlon(t.r) && odp.puvodniProdava == null) {
            return@vysledek ZmenaZVysledek.NeplatneUdaje(listOf(POLE_PUVODNI_PRODAVA))
        }
        core.stavRady.nactiJednou() // čas FS a stavy řady pro kontrolu hodin (jako prodej)
        val cteni = ctiPredTransakci(t.r)
        withContext(core.zapis.dispatcher + NonCancellable) {
            core.brana.operace {
                val ted = core.ted()
                if (!tokenPlati(t, ted)) return@withContext ZmenaZVysledek.Neaktualni
                when (val p = core.zapis.zapisovaTransakce { noveZ(t, cteni, NoveZ(z, idPokl, odp), ted) }) {
                    is VysledekTx.Odmitnuto -> p.vysledek
                    is VysledekTx.Zapsano -> poCommitu(t, cteni, p)
                }
            }
        }
    }

    /** Parametry nového Z (obsluha). */
    private class NoveZ(val z: Int, val idPokl: String, val odp: OdpovediVolby)

    @Suppress("ReturnCount") // kroky transakce v pořadí kap. 6.3, každý s vlastním výsledkem
    private fun PokladnaDb.noveZ(t: TokenVolby, cteni: CteniVolby, n: NoveZ, ted: Long): VysledekTx {
        val r = t.r
        if (r != null && !platiStale(r, cteni)) return odmitni(ZmenaZVysledek.Neaktualni)
        val stare = pokladna() ?: return odmitni(ZmenaZVysledek.Nepovoleno) // bez pokladny → zalozPokladnu
        val vol = volbaVTransakci(t, cteni)
        kontrolaVolby(vol, n.z, n.odp.potvrzeniNeuplne, neuplnaNavic = false, ted, t.rokOdl)?.let {
            return odmitni(it)
        }
        val klon = jeKlon(r)
        // kap. 6.4: jen u klonu („originál prodává dál“ = ano → nové id_pokl); mimo klon se odpověď nepoužije
        if (klon && n.odp.puvodniProdava == true && n.idPokl == stare.idPokl) {
            return odmitni(ZmenaZVysledek.IdPoklMusiBytNove)
        }
        val novaInst = if (klon) Uuid.random().toString() else null
        // kap. 5.4: klon „originál prodává dál“ → rezervace propadne; „ne“ → zůstane; RESTART_RADY → vždy [D]
        val restart = r?.duvod == DuvodRozhodnuti.RESTART_RADY
        val propadla = propadniRezervaci((klon && n.odp.puvodniProdava == true) || restart, restart, ted)
        auditNovehoZ(t, cteni, n, stare, !vol.uplne, novaInst, ted) // PŘED změnou (bezpecak S4)
        check(konfiguraceQueries.zmenitZarizeni(n.z.toLong(), n.idPokl, ted).value == 1L) { "Pokladna se nezměnila" }
        // až po Z: trigger db_info_instalace_audit váže audit vyřešení na čas změny Z (bz N-2.1)
        novaInst?.let { check(dbInfoQueries.novaInstalace(it).value == 1L) { "Instalace se nezměnila" } }
        return VysledekTx.Zapsano(novaInst, propadla)
    }

    /**
     * Volná Z v transakci (docs/24 kap. 14 [MERGE]); kap. 6.1 (a)–(c): `DB_POKLADNA` vynechat jen u `NOVA_DB`,
     * úplné volby a prázdné evidence (v této transakci).
     */
    private fun PokladnaDb.volbaVTransakci(t: TokenVolby, cteni: CteniVolby): VolbaZVysledek.Volba {
        val vlastni = PrepocetVolby.nalezyVlastniDb(ZdrojDetekceDb(this, core.brana), t.rok)
        val obsluha = Obsluha.z(t.rucne) + obsluhaZAuditu()
        val vol = PrepocetVolby.volba(t, vlastni, cteni.stavy, obsluha, bezDbPokladna = false)
        val novaDb = t.r?.duvod == DuvodRozhodnuti.NOVA_DB
        return if (novaDb && vol.uplne && ciselnaRadaQueries.evidencePrazdna().executeAsOne()) {
            PrepocetVolby.volba(t, vlastni, cteni.stavy, obsluha, bezDbPokladna = true)
        } else {
            vol
        }
    }

    /** Audit nového Z (kap. 6.1, 8): vyřešení rozhodnutí, nebo `zmena;z=<a>-><b>` z nastavení. */
    @Suppress("LongParameterList") // údaje auditu z transakce (token, čtení, obsluha, stav, nová instalace, čas)
    private fun PokladnaDb.auditNovehoZ(
        t: TokenVolby,
        cteni: CteniVolby,
        n: NoveZ,
        stare: Pokladna,
        neuplna: Boolean,
        novaInst: String?,
        ted: Long,
    ) {
        val r = t.r
        val zmenaZ = "z=${stare.z}->${n.z}"
        val zaklad = if (r == null) {
            "zmena;$zmenaZ"
        } else {
            AuditVolby.vyreseni(r, situaceAuditu(r, cteni, novaInst), zmenaZ) +
                if (jeKlon(r)) ";puvodniProdava=${if (n.odp.puvodniProdava == true) 1 else 0}" else ""
        }
        val idPokl = ";idPokl=" + if (n.idPokl == stare.idPokl) "BEZE_ZMENY" else "NOVE"
        val udaje = AuditVolby.Udaje(Obsluha.z(t.rucne), neuplna, t.rokOdl, konecRady(stare.z))
        AuditVolby.zapis(this, AuditVolby.typ(r), zaklad + idPokl + AuditVolby.spolecne(udaje), ted)
    }

    // --- konfigurace (kap. 6.5) ---

    override suspend fun pokladna(): Pokladna? = withContext(core.zapis.dispatcher) {
        core.brana.operace { core.brana.hlidej { core.db.pokladna() } }
    }

    @Suppress("ReturnCount") // strážní podmínky kap. 6.5 v pořadí, každá s výsledkem
    override suspend fun zalozPokladnu(
        volba: VolbaZVysledek.Volba?,
        udaje: UdajePokladny,
        z: Int,
        onboarding: OdpovediOnboardingu,
        potvrzenaVarovani: Set<VarovaniUdaju>,
    ): ZmenaZVysledek = vysledek("První konfigurace") {
        val prod = core.prostredi == EetEnvironment.PRODUKCE
        // bezpecak N4: PRODUKCE jen s volbou; PLAYGROUND bez volby (Z = 0)
        if (prod != (volba != null)) return@vysledek ZmenaZVysledek.Nepovoleno
        val chyby = ValidacePokladny.neplatnaPole(udaje) +
            listOfNotNull(POLE_Z.takeIf { if (prod) z !in Z_MIN..Z_MAX else z != 0 })
        if (chyby.isNotEmpty()) return@vysledek ZmenaZVysledek.NeplatneUdaje(chyby)
        val varovani = ValidacePokladny.varovani(udaje) - potvrzenaVarovani
        if (varovani.isNotEmpty()) return@vysledek ZmenaZVysledek.VyzadujePotvrzeniUdaju(varovani)
        if (!prod) return@vysledek zalozPlayground(udaje)
        val t = volba?.token ?: return@vysledek ZmenaZVysledek.Neaktualni
        val r = t.r
        if (r != null && r.duvod != DuvodRozhodnuti.NOVA_DB) return@vysledek ZmenaZVysledek.Neaktualni
        // ř. 7/8 bez rozhodnutí: čekající značka napřed, bez ní se nepokračuje (docs/24 kap. 14, op S2)
        if (r == null && !znackaNapred()) return@vysledek ZmenaZVysledek.ZnackaNezapsana
        core.stavRady.nactiJednou()
        val cteni = ctiPredTransakci(r)
        withContext(core.zapis.dispatcher + NonCancellable) {
            core.brana.operace {
                val ted = core.ted()
                if (!tokenPlati(t, ted)) return@withContext ZmenaZVysledek.Neaktualni
                val p = core.zapis.zapisovaTransakce { zalozeni(t, cteni, Zalozeni(udaje, z, onboarding), ted) }
                when (p) {
                    is VysledekTx.Odmitnuto -> p.vysledek
                    is VysledekTx.Zapsano -> poCommitu(t, cteni, p)
                }
            }
        }
    }

    /** Parametry první konfigurace (obsluha). */
    private class Zalozeni(val udaje: UdajePokladny, val z: Int, val onb: OdpovediOnboardingu)

    @Suppress("ReturnCount") // kroky transakce v pořadí kap. 6.5, každý s vlastním výsledkem
    private fun PokladnaDb.zalozeni(t: TokenVolby, cteni: CteniVolby, p: Zalozeni, ted: Long): VysledekTx {
        if (pokladna() != null) return odmitni(ZmenaZVysledek.Nepovoleno)
        val r = t.r
        if (r != null && !platiStale(r, cteni)) return odmitni(ZmenaZVysledek.Neaktualni)
        val zadana = Obsluha.z(t.rucne) + Obsluha.z(p.onb.rucne)
        val vlastni = PrepocetVolby.nalezyVlastniDb(ZdrojDetekceDb(this, core.brana), t.rok)
        val vol = PrepocetVolby.volba(t, vlastni, cteni.stavy, zadana + obsluhaZAuditu(), bezDbPokladna = false)
        // [K3 A]: „dříve používáno“ bez ručních údajů = neúplná volba (kap. 6.2)
        val bezUdaju = p.onb.drivePouzivano && zadana.prazdne
        kontrolaVolby(vol, p.z, p.onb.potvrzeniNeuplne, bezUdaju, ted, t.rokOdl)?.let { return odmitni(it) }
        val zaklad = if (r == null) "prvni;z=->${p.z}" else AuditVolby.vyreseni(r, r.situace, "z=->${p.z}")
        val udaje = AuditVolby.Udaje(zadana, neuplna = !vol.uplne || bezUdaju, rokOdl = t.rokOdl, konec = null)
        val drive = ";drivePouzivano=" + if (p.onb.drivePouzivano) 1 else 0
        AuditVolby.zapis(this, AuditVolby.typ(r), zaklad + drive + AuditVolby.spolecne(udaje), ted) // PŘED zápisem
        val u = p.udaje
        konfiguraceQueries.zalozitPokladnu(u.eicPopl, u.idJednotky.toLong(), u.idPokl, p.z.toLong(), u.mezniDobaMs, ted)
        return VysledekTx.Zapsano(null, emptyList())
    }

    /** PLAYGROUND (kap. 9): Z = 0 bez volby, audit `prvni;z=->0` (trigger `pokladna_z_audit_insert` platí i v PG). */
    private suspend fun zalozPlayground(u: UdajePokladny): ZmenaZVysledek =
        withContext(core.zapis.dispatcher + NonCancellable) {
            core.brana.operace {
                val ted = core.ted()
                core.zapis.zapisovaTransakce {
                    if (pokladna() != null) {
                        ZmenaZVysledek.Nepovoleno
                    } else {
                        AuditVolby.zapis(this, TypUdalosti.ZMENA_POKLADNY, "prvni;z=->0", ted)
                        val j = u.idJednotky.toLong()
                        konfiguraceQueries.zalozitPokladnu(u.eicPopl, j, u.idPokl, 0, u.mezniDobaMs, ted)
                        ZmenaZVysledek.Zmeneno(true)
                    }
                }
            }
        }

    override suspend fun upravPokladnu(udaje: UdajePokladny, potvrzenaVarovani: Set<VarovaniUdaju>): ZmenaZVysledek =
        vysledek("Úprava pokladny") {
            val chyby = ValidacePokladny.neplatnaPole(udaje)
            if (chyby.isNotEmpty()) return@vysledek ZmenaZVysledek.NeplatneUdaje(chyby)
            withContext(core.zapis.dispatcher + NonCancellable) {
                core.brana.operace {
                    val ted = core.ted()
                    core.zapis.zapisovaTransakce { uprava(udaje, potvrzenaVarovani, ted) }
                }
            }
        }

    /**
     * Úprava bez Z (kap. 6.5): audit `ZMENA_POKLADNY("pole=…")` jen s názvy změněných sloupců. Změna EIČ při
     * neodeslaných tržbách se starým EIČ jen po potvrzení (kontrolor N2: Data se nemění, odejdou s varováním 1).
     */
    @Suppress("ReturnCount") // nic ke změně / nepotvrzená varování / zapsáno
    private fun PokladnaDb.uprava(u: UdajePokladny, potvrzena: Set<VarovaniUdaju>, ted: Long): ZmenaZVysledek {
        val s = pokladna() ?: return ZmenaZVysledek.Nepovoleno
        val eic = u.eicPopl != s.eicPopl
        val idJednotky = u.idJednotky != s.idJednotky
        val pole = buildList {
            if (eic) add("eic_popl")
            if (idJednotky) add("id_jednotky")
            if (u.idPokl != s.idPokl) add("id_pokl")
            if (u.mezniDobaMs != s.mezniDobaMs) add("mezni_doba_ms")
        }
        if (pole.isEmpty()) return ZmenaZVysledek.Zmeneno(true)
        val neodeslanych = if (eic) trzbaQueries.neodeslaneEic(s.eicPopl).executeAsOne() else 0L
        val varovani = ValidacePokladny.varovani(u, eic, idJednotky) +
            listOfNotNull(VarovaniUdaju.EIC_NEODESLANE_TRZBY.takeIf { neodeslanych > 0 })
        val nepotvrzena = varovani - potvrzena
        if (nepotvrzena.isNotEmpty()) {
            val n = if (VarovaniUdaju.EIC_NEODESLANE_TRZBY in nepotvrzena) neodeslanych.toInt() else 0
            return ZmenaZVysledek.VyzadujePotvrzeniUdaju(nepotvrzena, n)
        }
        AuditVolby.zapis(this, TypUdalosti.ZMENA_POKLADNY, "pole=" + pole.joinToString(","), ted)
        val zmeneno = konfiguraceQueries.upravitPokladnu(u.eicPopl, u.idJednotky.toLong(), u.idPokl, u.mezniDobaMs, ted)
        check(zmeneno.value == 1L) { "Pokladna se nezměnila" }
        return ZmenaZVysledek.Zmeneno(true)
    }

    // --- společné ---

    /**
     * Po commitu (na dispečeru, v `NonCancellable`): propadlá čísla pryč ze snímku běhu, rozhodnutí `null`,
     * generace; značka jen po vyřešení `NOVA_DB`/klonu (u `RESTART_RADY` a bez rozhodnutí ne, oponent 21).
     */
    private suspend fun poCommitu(t: TokenVolby, cteni: CteniVolby, p: VysledekTx.Zapsano): ZmenaZVysledek {
        if (p.propadla.isNotEmpty()) core.rezervaceTohotoBehu.update { it - p.propadla.toSet() }
        val znacka = t.r != null && t.r.duvod != DuvodRozhodnuti.RESTART_RADY
        core.poVyreseniVolby(znacka)
        hakPoCommitu?.invoke()
        if (!znacka) return ZmenaZVysledek.Zmeneno(core.krok7.znacka != StavZnacky.CEKA_BLOKUJE)
        return ZmenaZVysledek.Zmeneno(zapisZnacku(p.novaInstalace ?: cteni.instalace))
    }

    /** Značka (nové) instalace po vyřešení; po zavření DB přímo přes trezor (oponent 7), jinak chyba = `false`. */
    private suspend fun zapisZnacku(inst: String): Boolean = try {
        core.zkusZapsatZnacku()
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("SwallowedException") e: DbZavrenaException) {
        // zavri() mezi commitem a značkou: značka na DB nezávisí (docs/24 kap. 8)
        core.trezor.ulozZnackuInstalace(core.prostredi, inst).ok
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        // po commitu vždy Zmeneno: chyba značky = prodej stojí (CEKA_BLOKUJE), zápis se opakuje (fail-closed)
        core.log?.w { "Zápis značky po volbě Z selhal: ${e::class.simpleName}" }
        false
    }

    /** ř. 7/8: čekající značka napřed; přeskočená detekce (`NEZJISTENO`, trezor nečitelný) → ne (fail-closed). */
    private suspend fun znackaNapred(): Boolean = when (core.krok7.znacka) {
        StavZnacky.ZAPSANA -> true
        StavZnacky.CEKA_BLOKUJE, StavZnacky.CEKA_NEBLOKUJE -> core.zkusZapsatZnacku()
        StavZnacky.NEZJISTENO -> false
    }

    /** Token volby na dispečeru (docs/24 kap. 14 [MERGE]): identita `r`, generace volby, rok hodin. */
    private fun tokenPlati(t: TokenVolby, ted: Long): Boolean = t.r === core.rozhodnutiZarizeni.value &&
        t.generace == core.generaceVolby && KrokZarizeni.rokZ(ted) == t.rokTed

    /** Trezor a DB čerstvě před transakcí; značka a alias jen u `NOVA_DB` a klonu (ověření situace v transakci). */
    private suspend fun ctiPredTransakci(r: RozhodnutiZarizeni?): CteniVolby {
        val zdroj = ZdrojDetekceDb(core.db, core.brana)
        val (aktivni, inst) = withContext(core.zapis.dispatcher) {
            core.brana.operace { zdroj.aktivniAlias() to zdroj.instalace() }
        }
        val detekce = r != null && r.duvod != DuvodRozhodnuti.RESTART_RADY
        return withContext(Dispatchers.IO) {
            val znacka = if (detekce) core.trezor.znackaInstalace(core.prostredi) else Trezor.Chybi
            val alias = if (detekce) aktivni?.let { core.trezor.existujeAlias(it, inst) } else null
            CteniVolby(inst, aktivni, znacka, alias, core.trezor.stavyRady(core.prostredi))
        }
    }

    /**
     * Rozhodnutí stále platí (kap. 6.3): `NOVA_DB` a klon – detekce s čerstvými vstupy dá stejný důvod i situaci;
     * `RESTART_RADY` – `posledni` v DB je stále pod trezorem pro řadu rozdílu (i rok rozdílu ≠ rok rozhodnutí –
     * T2a přes přelom roku, kap. 0.8).
     */
    private fun PokladnaDb.platiStale(r: RozhodnutiZarizeni, cteni: CteniVolby): Boolean = when (r.duvod) {
        DuvodRozhodnuti.RESTART_RADY -> r.rozdily.any { d ->
            (ciselnaRadaQueries.posledniVRade(d.rok.toLong(), d.z.toLong()).executeAsOneOrNull() ?: 0L) < d.vTrezoru
        }

        else -> core.krokZarizeni(this).znovu(cteni.znacka, cteni.aktivni, cteni.alias)
            .let { it != null && it.first == r.duvod && it.second == r.situace }
    }

    /** Volná Z, neúplnost a hodiny (kap. 6.3); `null` = volbu lze zapsat. */
    private fun PokladnaDb.kontrolaVolby(
        vol: VolbaZVysledek.Volba,
        z: Int,
        potvrzeno: Boolean,
        neuplnaNavic: Boolean,
        ted: Long,
        rokOdl: Int?,
    ): ZmenaZVysledek? = when {
        vol.volnaZ.isEmpty() -> ZmenaZVysledek.ZVycerpano
        z !in vol.volnaZ -> ZmenaZVysledek.ZNeniVolne
        (!vol.uplne || neuplnaNavic) && !potvrzeno -> ZmenaZVysledek.VyzadujePotvrzeni
        else -> with(core.prideleniCisla) { hodinyVolby(ted, rokOdl) }?.let { ZmenaZVysledek.NeverohodnyCas(it) }
    }

    /**
     * Otevřená rezervace propadne (`NEDOKONCENO`, kap. 5.4): klon „originál prodává dál“ a `RESTART_RADY`. Po restartu
     * (Q1 A) zůstanou položky rezervace a audit nese `;restart=1`: zaplacenou QR jde jednou zaevidovat pod novým
     * číslem (`ProdejService.zaevidujPropadlouQr`).
     */
    private fun PokladnaDb.propadniRezervaci(propadnout: Boolean, poRestartu: Boolean, ted: Long): List<String> {
        if (!propadnout) return emptyList()
        return ciselnaRadaQueries.otevrenaRezervace().executeAsList().map { o ->
            val n = ciselnaRadaQueries.propadnout(ted, DuvodPropadnuti.NEDOKONCENO, o.porad_cis).value
            check(n == 1L) { "Rezervace se nezměnila" }
            if (!poRestartu) ciselnaRadaQueries.smazatRezervacniPolozky(o.porad_cis)
            AuditProdeje.cisloPropadlo(this, o.porad_cis, DuvodPropadnuti.NEDOKONCENO, ted, poRestartu)
            o.porad_cis
        }
    }

    /** Poslední číslo staré řady Z (docs/26 D6: audit přechodu nese konec staré řady); `null` = Z bez čísel. */
    private fun PokladnaDb.konecRady(z: Int): String? = ciselnaRadaQueries.radyOd(ROK_MIN.toLong()).executeAsList()
        .filter { it.zarizeni == z.toLong() && it.posledni > 0 }
        .maxByOrNull { it.rok }
        ?.let { PrideleniCisla.formatPoradCis(it.rok.toInt(), z, it.posledni) }

    /** U klonu `CIZI_ZNACKA` se `situace` auditu počítá z nové instalace (docs/24 kap. 7.3, 14). */
    private fun situaceAuditu(r: RozhodnutiZarizeni, cteni: CteniVolby, novaInst: String?): String {
        val znacka = cteni.znacka
        return if (r.duvod == DuvodRozhodnuti.JINA_INSTALACE && novaInst != null && znacka is Trezor.Nalezeno) {
            Situace.spocti(Podklad.CiziZnacka(novaInst, znacka.hodnota))
        } else {
            r.situace
        }
    }

    private fun PokladnaDb.obsluhaZAuditu(): Obsluha =
        Obsluha.zAuditu(udalostQueries.auditVolbyOd(0).executeAsList().mapNotNull { it.detail })

    private fun PokladnaDb.pokladna(): Pokladna? = konfiguraceQueries.pokladna().executeAsOneOrNull()?.let {
        Pokladna(it.eic_popl, it.id_jednotky.toInt(), it.id_pokl, it.cislo_zarizeni.toInt(), it.mezni_doba_ms)
    }

    private fun odmitni(v: ZmenaZVysledek) = VysledekTx.Odmitnuto(v)

    private fun jeKlon(r: RozhodnutiZarizeni?): Boolean =
        r != null && (r.duvod == DuvodRozhodnuti.JINA_INSTALACE || r.duvod == DuvodRozhodnuti.ZNACKA_CHYBI)

    /** Typovaný výsledek: ven propadá jen zrušení (před vstupem do transakce); logy jen `simpleName`. */
    private suspend inline fun vysledek(nazev: String, blok: () -> ZmenaZVysledek): ZmenaZVysledek = try {
        blok()
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("SwallowedException") e: DbZavrenaException) {
        // zavřená DB je očekávaný stav, ne chyba
        ZmenaZVysledek.Zavreno
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        // jiná chyba → typovaný výsledek, ne pád; zpráva SQLite může nést hodnoty → jen typ
        core.log?.w { "$nazev selhala: ${e::class.simpleName}" }
        ZmenaZVysledek.Chyba(e::class.simpleName ?: "?")
    }

    private companion object {
        const val POLE_Z = "z"
        const val POLE_PUVODNI_PRODAVA = "puvodniProdava"
        const val Z_MIN = 1
        const val Z_MAX = 9
        const val ROK_MIN = 2026
    }
}

/**
 * Audit volby Z a konfigurace (docs/25 kap. 8; Z17: zápis jen zde). Detail `klic=hodnota` oddělené `;`, ASCII,
 * ≤ 200 znaků, jen z enumů, čísel a ověřených čísel účtenek – nikdy EIČ, instalace, značka, alias.
 */
internal object AuditVolby {
    /** Společná část detailu (kap. 6.1, 6.2, 4.3; docs/26 D6). */
    class Udaje(val obsluha: Obsluha, val neuplna: Boolean, val rokOdl: Int?, val konec: String?)

    private const val MAX_DELKA = 200
    private val ASCII = ' '..'~'

    /** Typ auditu vyřešení podle důvodu (bez rozhodnutí = `ZMENA_POKLADNY`). */
    fun typ(r: RozhodnutiZarizeni?): TypUdalosti = when (r?.duvod) {
        null -> TypUdalosti.ZMENA_POKLADNY
        DuvodRozhodnuti.NOVA_DB -> TypUdalosti.ROZHODNUTI_ZARIZENI
        DuvodRozhodnuti.JINA_INSTALACE, DuvodRozhodnuti.ZNACKA_CHYBI -> TypUdalosti.KLON_INSTALACE
        DuvodRozhodnuti.RESTART_RADY -> TypUdalosti.RESTART_RADY
    }

    /** `situace=<16hex>;duvod=<D>;volba=NOVE_Z;<zmenaZ>` (docs/24 kap. 7.1: prefix `situace=` = vyřešeno). */
    fun vyreseni(r: RozhodnutiZarizeni, situace: String, zmenaZ: String): String =
        "situace=$situace;duvod=${r.duvod};volba=NOVE_Z;$zmenaZ"

    /** `[;neuplna=1][;rucne=…][;posledni=…][;rokOdl=…][;konec=…]`. */
    fun spolecne(u: Udaje): String = buildString {
        if (u.neuplna) append(";neuplna=1")
        if (u.obsluha.z.isNotEmpty()) append(";${Obsluha.KLIC_RUCNE}=").append(u.obsluha.z.sorted().joinToString(","))
        val cisla = u.obsluha.cisla.filter { RucniVylouceni.platneCislo(it) }.sorted() // bezpecak: jen ověřená
        if (cisla.isNotEmpty()) append(";${Obsluha.KLIC_POSLEDNI}=").append(cisla.joinToString(","))
        u.rokOdl?.let { append(";rokOdl=").append(it) }
        u.konec?.let { append(";konec=").append(it) }
    }

    fun zapis(db: PokladnaDb, typ: TypUdalosti, detail: String, ted: Long) {
        check(detail.length <= MAX_DELKA && detail.all { it in ASCII }) { "Detail auditu volby" }
        db.udalostQueries.zapsat(ted, typ, detail)
    }
}
