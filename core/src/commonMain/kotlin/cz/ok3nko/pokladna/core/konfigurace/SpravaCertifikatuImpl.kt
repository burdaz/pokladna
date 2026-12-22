package cz.ok3nko.pokladna.core.konfigurace

import cz.ok3nko.eet.certifikat.DerCteni
import cz.ok3nko.eet.certifikat.KontrolaProstrediCertifikatu
import cz.ok3nko.eet.certifikat.MAX_DER_CA_B
import cz.ok3nko.eet.certifikat.MAX_DER_CERTIFIKATU_B
import cz.ok3nko.eet.certifikat.OverenyCertifikat
import cz.ok3nko.eet.certifikat.VarovaniCertifikatu
import cz.ok3nko.eet.certifikat.VerdiktProstredi
import cz.ok3nko.eet.certifikat.VysledekDer
import cz.ok3nko.eet.crypto.DruhChybyPodpisu
import cz.ok3nko.eet.crypto.NactenyP12
import cz.ok3nko.eet.crypto.OvereniKlice
import cz.ok3nko.eet.crypto.UlozeniKlice
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.cas.VypocetCasu
import cz.ok3nko.pokladna.core.db.DbZavrenaException
import cz.ok3nko.pokladna.core.db.PokladnaDb
import cz.ok3nko.pokladna.core.db.kodDb
import cz.ok3nko.pokladna.core.fronta.Lhuty
import cz.ok3nko.pokladna.core.fronta.PrahyCertifikatu
import cz.ok3nko.pokladna.core.platform.SpravaKlicu
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

/**
 * Import a aktivace certifikátu (docs/31 kap. 5.2, N13) – **jediný soubor** se zápisem certifikátu a jeho auditu
 * (`zapsatImportCertifikatu`, `zapsatAktivaciCertifikatu`; kontrola-sql Z17).
 *
 * - Pod `PokladnaCore.zamekCertifikatu` (jeden na DB): kontroly → klíč → transakce → háček → úklid.
 * - Pořadí v transakci: v každé větvi je posledním záznamem `udalost` před `aktivovat` `CERTIFIKAT_AKTIVACE`
 *   s `id=<aktivovaný>;` (trigger `certifikat_aktivace_audit`); audit nese řez `pokus=<max id pokusu>` (kap. 5.7).
 * - Selhání transakce → klíč se nemaže (nejistý commit; další import je idempotentní).
 * - Log: I `id`, `zmena`; W jen `simpleName` – nikdy EIČ, alias, subjekt ani DER (kap. 4.5, 5.5).
 */
@Suppress("TooManyFunctions") // kroky kap. 5.2 v jednom souboru (Z17 hlídá cestu zápisu certifikátu a auditu)
internal class SpravaCertifikatuImpl(private val core: PokladnaCore, private val klice: SpravaKlicu) :
    SpravaCertifikatu {

    /** Test: na konci transakce (výjimka = rollback, „selhání transakce → klíč se nemaže“, docs/31 kap. 8.3). */
    internal var hakVTransakci: (() -> Unit)? = null

    override suspend fun importuj(p12: NactenyP12, potvrzena: Set<VarovaniCertifikatu>): ImportVysledek =
        core.zamekCertifikatu.withLock { vysledek { importujPodZamkem(p12, potvrzena) } }

    /** Krok postupu: pokračovat s [Krok.Dal.h], nebo skončit výsledkem [Krok.Konec.v]. */
    private sealed interface Krok<out T> {
        class Dal<T>(val h: T) : Krok<T>
        class Konec(val v: ImportVysledek) : Krok<Nothing>
    }

    /** Výsledek kroků 0–2 (kontroly před klíčem). */
    private class Pripraveno(
        val shoda: VerdiktProstredi.Shoda,
        val cteni: Cteni,
        val varovani: Set<VarovaniCertifikatu>,
        val tedRef: Long,
    )

    @Suppress("ReturnCount") // kroky kap. 5.2 v pořadí, každý s vlastním výsledkem
    private suspend fun importujPodZamkem(p12: NactenyP12, potvrzena: Set<VarovaniCertifikatu>): ImportVysledek {
        val p = when (val k = predKlicem(p12, potvrzena)) {
            is Krok.Konec -> return k.v
            is Krok.Dal -> k.h
        }
        val ov = p.shoda.overeny
        // 3.–5. klíč
        val novy = when (val k = ulozKlic(ov, p12, p.cteni.instalace)) {
            is Krok.Konec -> return k.v
            is Krok.Dal -> k.h
        }
        overKlic(ov, novy)?.let { return it }
        // 6. transakce
        val z = Zapis(ov, p.shoda.zdroj.name, p.shoda.rootOtisk, p.varovani, p.cteni.radekId, novy)
        // transakce i kroky po commitu v JEDNOM NonCancellable bloku (vzor ProdejServiceImpl.transakce): zrušení
        // volajícího se projeví až na výstupu – commit, úklid i háček proběhnou, ztratí se jen návratová hodnota
        // (dvojí withContext by výsledek commitu zahodil na hranici prvního bloku a poCommitu by neproběhl)
        return withContext(NonCancellable) {
            val tx = withContext(core.zapis.dispatcher) {
                core.brana.operace {
                    core.zapis.zapisovaTransakce { aktivuj(z, core.ted()).also { hakVTransakci?.invoke() } }
                }
            }
            when (tx) {
                is Tx.Odmitnuto -> tx.vysledek
                is Tx.Aktivovano -> poCommitu(tx, p.varovani, p.tedRef)
            }
        }
    }

    /** Kroky 0–2 (kap. 5.2): zdraví DB, počet certifikátů, parser a N-4, čtení DB, platnost, varování, alias. */
    @Suppress("ReturnCount") // kroky kap. 5.2 v pořadí, každý s vlastním výsledkem
    private suspend fun predKlicem(p12: NactenyP12, potvrzena: Set<VarovaniCertifikatu>): Krok<Pripraveno> {
        core.zdravi.value.let { if (it != ZdraviDb.OK) return Krok.Konec(ImportVysledek.DbNedostupna(it)) }
        val ostatniDer = p12.ostatniDer
        if (ostatniDer.size > DuvodOdmitnutiImportu.MAX_OSTATNICH) {
            return konec(DuvodOdmitnutiImportu.PrilisMnohoCertifikatu)
        }
        // 1. eet, čisté
        val shoda = when (val k = withContext(Dispatchers.Default) { kontrola(p12.certifikatDer, ostatniDer) }) {
            is Kontrola.Odmitnuto -> return konec(k.duvod)
            is Kontrola.Ok -> k.shoda
        }
        val ov = shoda.overeny
        // 2. čtení času FS a DB; tedRef stejně jako fronta (docs/28 kap. 8.1 [F5], docs/31 O-35): čas FS ze stavu
        // řady (jen PRODUKCE; načtení jednou za běh jako prodej a volba Z), ověřený dat_prij z týchž labelů
        core.stavRady.nactiJednou()
        val cteni = withContext(core.zapis.dispatcher) {
            core.brana.operace { core.brana.hlidej { core.db.cti(ov) } }
        }
        val tedRef = Lhuty.tedRef(core.ted(), core.stavRady.casFs, cteni.datPrij)
        if (ov.leaf.platnyDo <= tedRef + Lhuty.REZERVA_PLATNOSTI_S) return konec(DuvodOdmitnutiImportu.Prosly)
        if (ov.leaf.platnyOd > tedRef + Lhuty.REZERVA_PLATNOSTI_S) return konec(DuvodOdmitnutiImportu.JesteNeplati)
        val varovani = varovani(shoda, cteni, tedRef)
        val nepotvrzena = varovani.filter { it.vyzadujePotvrzeni }.toSet() - potvrzena
        if (nepotvrzena.isNotEmpty()) {
            val n = if (VarovaniCertifikatu.EIC_FRONTA_JINY in nepotvrzena) cteni.neodeslanychJinyEic.toInt() else 0
            return Krok.Konec(ImportVysledek.VyzadujePotvrzeni(nepotvrzena, n))
        }
        if (cteni.radekId == null && cteni.aliasExistuje) return konec(DuvodOdmitnutiImportu.KolizeAliasu)
        return Krok.Dal(Pripraveno(shoda, cteni, varovani, tedRef))
    }

    /** Krok 3–4: uložení klíče; `Dal(novy)` = klíč zapsán tímto voláním. */
    private suspend fun ulozKlic(ov: OverenyCertifikat, p12: NactenyP12, instalace: String): Krok<Boolean> =
        when (val u = withContext(Dispatchers.IO) { klice.uloz(ov, p12, instalace) }) {
            is UlozeniKlice.Ulozeno -> Krok.Dal(u.novy)
            UlozeniKlice.ParNesouhlasi -> konec(DuvodOdmitnutiImportu.ParNesouhlasi)
            UlozeniKlice.JinyKlicPodAliasem -> konec(DuvodOdmitnutiImportu.KlicNesouhlasi)
            is UlozeniKlice.Nedostupne -> Krok.Konec(ImportVysledek.KlicNedostupny(u.kod))
            is UlozeniKlice.Chyba -> Krok.Konec(ImportVysledek.UlozeniSelhalo(u.puvod))
        }

    private fun konec(d: DuvodOdmitnutiImportu): Krok<Nothing> = Krok.Konec(odmitni(d))

    /** Krok 5: ověření uloženého klíče; nově zapsaný klíč se smaže jen při `Nesouhlasi` (op d2). */
    private suspend fun overKlic(ov: OverenyCertifikat, novy: Boolean): ImportVysledek? = withContext(Dispatchers.IO) {
        when (val o = klice.overUlozeny(ov.prostredi, ov.alias, ov.leaf.der)) {
            OvereniKlice.Ok -> null

            OvereniKlice.Nesouhlasi -> {
                if (novy && !klice.smaz(ov.prostredi, ov.alias)) core.log?.w { "Smazání neshodného klíče selhalo" }
                ImportVysledek.OvereniPodpisuSelhalo
            }

            // klíč ověřeného páru zůstává; jiná chyba → další import provede řízenou výměnu
            is OvereniKlice.Chyba -> if (o.druh == DruhChybyPodpisu.KLIC_DOCASNE_NEDOSTUPNY) {
                ImportVysledek.KlicNedostupny(o.kod)
            } else {
                ImportVysledek.OvereniPodpisuSelhalo
            }
        }
    }

    // --- kontrola (eet) ---

    private sealed interface Kontrola {
        class Ok(val shoda: VerdiktProstredi.Shoda) : Kontrola
        class Odmitnuto(val duvod: DuvodOdmitnutiImportu) : Kontrola
    }

    /** Parser leaf s limitem obálky, parser řetězce, N-4 proti prostředí DB (docs/31 kap. 5.2 krok 1). */
    @Suppress("ReturnCount") // vadný leaf / vadný certifikát řetězce / verdikt N-4
    private fun kontrola(leafDer: ByteArray, ostatniDer: List<ByteArray>): Kontrola {
        val leaf = when (val v = DerCteni.certifikat(leafDer, MAX_DER_CERTIFIKATU_B)) {
            is VysledekDer.Chyba -> return Kontrola.Odmitnuto(DuvodOdmitnutiImportu.Parser(v.duvod, false))
            is VysledekDer.Ok -> v.udaje
        }
        val retezec = ostatniDer.map { der ->
            when (val v = DerCteni.certifikat(der, MAX_DER_CA_B)) {
                is VysledekDer.Chyba -> return Kontrola.Odmitnuto(DuvodOdmitnutiImportu.Parser(v.duvod, true))
                is VysledekDer.Ok -> v.udaje
            }
        }
        return when (val v = KontrolaProstrediCertifikatu.vyhodnot(leaf, retezec, core.prostredi)) {
            is VerdiktProstredi.Odmitnuto -> Kontrola.Odmitnuto(DuvodOdmitnutiImportu.Prostredi(v.duvod))
            is VerdiktProstredi.Shoda -> Kontrola.Ok(v)
        }
    }

    // --- čtení před transakcí ---

    /** Čtení DB před klíčem (kap. 5.2 krok 2). Ne data class: `toString` bez EIČ a instalace. */
    private class Cteni(
        val pokladnaEic: String?,
        val neodeslanychJinyEic: Long,
        val radekId: Long?,
        val aliasExistuje: Boolean,
        val instalace: String,
        val datPrij: Long?,
    ) {
        override fun toString() = "Cteni(radek=$radekId, neodeslanych=$neodeslanychJinyEic)"
    }

    private fun PokladnaDb.cti(ov: OverenyCertifikat): Cteni = Cteni(
        pokladnaEic = konfiguraceQueries.pokladna().executeAsOneOrNull()?.eic_popl,
        neodeslanychJinyEic = trzbaQueries.neodeslaneJinyEic(ov.leaf.eic).executeAsOne(),
        radekId = certifikatQueries.podleOtisku(ov.leaf.otiskSha256).executeAsOneOrNull()?.id,
        aliasExistuje = certifikatQueries.aliasExistuje(ov.alias).executeAsOne(),
        instalace = dbInfoQueries.nacist().executeAsOne().instalace,
        datPrij = pokusQueries.datPrijOvereny(VypocetCasu.MEZ_DB_S).executeAsOneOrNull()?.dat_prij,
    )

    /** Varování kap. 5.2: N-4 + EIČ pokladny + fronta s jiným EIČ [C12 A] + brzký konec platnosti. */
    private fun varovani(s: VerdiktProstredi.Shoda, c: Cteni, tedRef: Long): Set<VarovaniCertifikatu> = buildSet {
        addAll(s.varovani)
        val eic = s.overeny.leaf.eic
        if (c.pokladnaEic != null && eic != c.pokladnaEic) add(VarovaniCertifikatu.EIC_JINY_NEZ_POKLADNA)
        if (c.neodeslanychJinyEic > 0) add(VarovaniCertifikatu.EIC_FRONTA_JINY)
        if (PrahyCertifikatu.pasmo(s.overeny.leaf.platnyDo, tedRef) != null) add(VarovaniCertifikatu.BRZY_KONCI)
    }

    // --- transakce ---

    /** Vstupy transakce (ověřený certifikát, zdroj N-4, potvrzená varování, předchozí čtení, výsledek klíče). */
    private class Zapis(
        val ov: OverenyCertifikat,
        val zdroj: String,
        val rootOtisk: String?,
        val varovani: Set<VarovaniCertifikatu>,
        val radekPred: Long?,
        val klicNovy: Boolean,
    )

    private sealed interface Tx {
        class Aktivovano(val id: Long, val zmena: ZmenaCertifikatu) : Tx
        class Odmitnuto(val vysledek: ImportVysledek) : Tx
    }

    /** Krok 6 (kap. 5.2): větve N13; [ted] = `importovan` i čas auditu. */
    @Suppress("ReturnCount") // stráže stavu v transakci, každá s vlastním výsledkem
    private fun PokladnaDb.aktivuj(z: Zapis, ted: Long): Tx {
        if (dbInfoQueries.nacist().executeAsOne().prostredi != core.prostredi.kodDb) {
            return Tx.Odmitnuto(ImportVysledek.Neaktualni)
        }
        val leaf = z.ov.leaf
        val otisk16 = leaf.otiskSha256.take(OTISK16)
        val pred = certifikatQueries.aktivni().executeAsOneOrNull()?.id
        val radek = certifikatQueries.podleOtisku(leaf.otiskSha256).executeAsOneOrNull()
        if (radek?.id != z.radekPred) return Tx.Odmitnuto(ImportVysledek.Neaktualni)
        val rez = pokusQueries.maxId().executeAsOne() // řez certifikátu (kap. 5.7), týž label jako řez zásahu fronty
        val klic = if (z.klicNovy) "OBNOVEN" else "EXISTOVAL"
        return when {
            // opakovaný import aktivního (op D-v2-1: ne null == null)
            radek != null && radek.id == pred -> {
                udalostQueries.zapsatImportCertifikatu(ted, opakovany(radek.id, otisk16, klic, rez))
                Tx.Aktivovano(radek.id, if (z.klicNovy) ZmenaCertifikatu.KLIC_OBNOVEN else ZmenaCertifikatu.BEZ_ZMENY)
            }

            // znovu aktivovaný (op D-v2-3): IMPORT → AKTIVACE → deaktivovat → aktivovat
            radek != null -> {
                if (z.klicNovy) udalostQueries.zapsatImportCertifikatu(ted, opakovany(radek.id, otisk16, klic, rez))
                udalostQueries.zapsatAktivaciCertifikatu(ted, aktivace(radek.id, pred, "ZNOVU", rez))
                certifikatQueries.deaktivovat()
                check(certifikatQueries.aktivovat(radek.id).value == 1L) { "Certifikát se neaktivoval" }
                Tx.Aktivovano(radek.id, ZmenaCertifikatu.ZNOVU_AKTIVOVAN)
            }

            certifikatQueries.aliasExistuje(z.ov.alias).executeAsOne() ->
                Tx.Odmitnuto(ImportVysledek.Odmitnut(DuvodOdmitnutiImportu.KolizeAliasu))

            // nový (op D1): deaktivovat → vložit → IMPORT → AKTIVACE → aktivovat
            else -> {
                certifikatQueries.deaktivovat()
                certifikatQueries.vlozit(
                    z.ov.alias, leaf.der, leaf.otiskSha256, leaf.subjekt.zobrazeni(), leaf.eic,
                    leaf.vydavatel.zobrazeni(), leaf.aki?.let(::hex), z.rootOtisk, politiky(leaf.politiky),
                    leaf.platnyOd, leaf.platnyDo, ted, 0,
                )
                val id = certifikatQueries.vlozenoId().executeAsOne()
                val potvrzeno = z.varovani.filter { it.vyzadujePotvrzeni }.sortedBy { it.ordinal }
                    .joinToString(",") { it.name }.ifEmpty { "-" }
                udalostQueries.zapsatImportCertifikatu(
                    ted,
                    "id=$id;otisk=$otisk16;zdroj=${z.zdroj};potvrzeno=$potvrzeno",
                )
                udalostQueries.zapsatAktivaciCertifikatu(ted, aktivace(id, pred, "NOVY", rez))
                check(certifikatQueries.aktivovat(id).value == 1L) { "Certifikát se neaktivoval" }
                Tx.Aktivovano(id, ZmenaCertifikatu.NOVY)
            }
        }
    }

    private fun opakovany(id: Long, otisk16: String, klic: String, rez: Long) =
        "id=$id;otisk=$otisk16;opakovany=1;klic=$klic;pokus=$rez"

    private fun aktivace(id: Long, pred: Long?, zmena: String, rez: Long) =
        "id=$id;predchozi=${pred ?: "-"};zmena=$zmena;pokus=$rez"

    // --- po commitu ---

    /**
     * Kroky po commitu (v `NonCancellable`): háček, pak úklid [C8 A]; chyba = log W, výsledek zůstává `Aktivovan`.
     * Háček (jen `scope.launch`) jde **před** úklidem (review po merge PR 6): úklid dělá I/O na úložišti klíčů
     * a zaseknutí nesmí oddálit doslání tržeb.
     */
    private suspend fun poCommitu(tx: Tx.Aktivovano, varovani: Set<VarovaniCertifikatu>, tedRef: Long): ImportVysledek {
        core.log?.i { "Certifikát aktivován: id=${tx.id}, ${tx.zmena}" }
        try {
            core.poAktivaciCertifikatu.po(tx.zmena)
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // po commitu je háček jen doplněk: výsledek importu nemění (kap. 7 „po commitu“)
            core.log?.w { "Háček po aktivaci certifikátu selhal: ${e::class.simpleName}" }
        }
        uklid(tedRef)
        return ImportVysledek.Aktivovan(tx.id, tx.zmena, varovani.filterNot { it.vyzadujePotvrzeni }.toSet())
    }

    /**
     * Úklid klíčů [C8 A]: smaže jen klíče neaktivních certifikátů této DB s `platny_do < tedRef`; nic, dokud existují
     * nevyřešené odložené DB (jejich tržby mohou klíč potřebovat); nikdy aliasy zapsané v tomto běhu.
     */
    private suspend fun uklid(tedRef: Long) {
        try {
            if (withContext(Dispatchers.IO) { core.maOdlozeneDb() }) return
            val aliasy = withContext(core.zapis.dispatcher) {
                core.brana.operace {
                    core.brana.hlidej { core.db.certifikatQueries.proslychNeaktivnich(tedRef).executeAsList() }
                }
            }
            if (aliasy.isEmpty()) return
            withContext(Dispatchers.IO) {
                // V cestě C8 je to dnes mrtvá větev (prošlý certifikát nejde importovat, jeho klíč se v tomto běhu
                // nezapíše); pojistka míří na úklid osiřelých klíčů ve fázi 4 (docs/31 kap. 14), ten ji potřebuje.
                val chranene = klice.zapsaneVTomtoBehu()
                val nesmazano = aliasy.count { it !in chranene && !klice.smaz(core.prostredi, it) }
                if (nesmazano > 0) core.log?.w { "Úklid klíčů: nesmazáno $nesmazano" }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // po commitu je úklid jen doplněk; další import ho zopakuje
            core.log?.w { "Úklid klíčů selhal: ${e::class.simpleName}" }
        }
    }

    // --- čtení aktivního ---

    override suspend fun aktivni(): ProdejVysledek<InfoCertifikatu?> = try {
        ProdejVysledek.Ok(
            withContext(core.zapis.dispatcher) {
                core.brana.operace {
                    core.brana.hlidej {
                        core.db.certifikatQueries.aktivni().executeAsOneOrNull()?.let {
                            // jako fronta (docs/49 kap. 2.1): čas FS jen z paměti, bez čtení trezoru
                            val datPrij = core.db.pokusQueries.datPrijOvereny(VypocetCasu.MEZ_DB_S)
                                .executeAsOneOrNull()?.dat_prij
                            val tedRef = Lhuty.tedRef(core.ted(), core.stavRady.casFs, datPrij)
                            InfoCertifikatu(
                                it.id,
                                it.eic,
                                it.platny_od,
                                it.platny_do,
                                it.otisk_sha256.take(OTISK16),
                                it.vydavatel,
                                PrahyCertifikatu.pasmo(it.platny_do, tedRef),
                            )
                        }
                    }
                }
            },
        )
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("SwallowedException") e: DbZavrenaException) {
        // zavřená DB je očekávaný stav, ne chyba
        ProdejVysledek.DbNedostupna(core.zdravi.value)
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        // zpráva SQLite může nést hodnoty → jen typ
        core.log?.w { "Čtení certifikátu selhalo: ${e::class.simpleName}" }
        if (core.zdravi.value != ZdraviDb.OK) {
            ProdejVysledek.DbNedostupna(core.zdravi.value)
        } else {
            ProdejVysledek.Chyba(e::class.simpleName ?: "?")
        }
    }

    // --- pomocné ---

    private fun odmitni(d: DuvodOdmitnutiImportu): ImportVysledek {
        core.log?.i { "Import certifikátu odmítnut: ${d::class.simpleName}" }
        return ImportVysledek.Odmitnut(d)
    }

    /** Typovaný výsledek: ven propadá jen zrušení (před transakcí); logy jen `simpleName`. */
    private suspend inline fun vysledek(blok: () -> ImportVysledek): ImportVysledek = try {
        blok()
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("SwallowedException") e: DbZavrenaException) {
        // zavřená DB je očekávaný stav, ne chyba
        ImportVysledek.Zavreno
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        // jiná chyba (i nejistý commit) → typovaný výsledek; klíč se nemaže (kap. 5.2 krok 6)
        core.log?.w { "Import certifikátu selhal: ${e::class.simpleName}" }
        if (core.zdravi.value != ZdraviDb.OK) {
            ImportVysledek.DbNedostupna(core.zdravi.value)
        } else {
            ImportVysledek.Chyba(e::class.simpleName ?: "?")
        }
    }

    internal companion object {
        const val OTISK16 = 16

        /** Sloupec `politika_oid`: OID oddělené čárkou, jen celé, nejvýš [MAX_POLITIKY] znaků (docs/31 kap. 5.4). */
        const val MAX_POLITIKY = 200

        fun politiky(oid: List<String>): String? {
            val sb = StringBuilder()
            for (o in oid) {
                val dalsi = if (sb.isEmpty()) o.length else sb.length + 1 + o.length
                if (dalsi > MAX_POLITIKY) break
                if (sb.isNotEmpty()) sb.append(',')
                sb.append(o)
            }
            return sb.toString().ifEmpty { null }
        }

        private const val HEX = "0123456789abcdef"
        private const val PUL_BAJTU = 4
        private const val NIZSI = 0x0f

        fun hex(b: ByteArray): String = buildString(b.size * 2) {
            for (x in b) {
                val v = x.toInt()
                append(HEX[(v shr PUL_BAJTU) and NIZSI])
                append(HEX[v and NIZSI])
            }
        }
    }
}
