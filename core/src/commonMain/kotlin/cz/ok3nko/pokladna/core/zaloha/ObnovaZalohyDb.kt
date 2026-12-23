package cz.ok3nko.pokladna.core.zaloha

import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.UlozisteDb
import cz.ok3nko.pokladna.core.db.CasovyLimitCteniException
import cz.ok3nko.pokladna.core.db.KontrolaZalohyException
import cz.ok3nko.pokladna.core.db.NazevSouboru
import cz.ok3nko.pokladna.core.db.OtiskSchematu
import cz.ok3nko.pokladna.core.db.PripravaObnovy
import cz.ok3nko.pokladna.core.db.RegistrDb
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.SchemaKodu
import cz.ok3nko.pokladna.core.db.SchemaNeodpovidaException
import cz.ok3nko.pokladna.core.db.SouborDb
import cz.ok3nko.pokladna.core.db.VstupPripravy
import cz.ok3nko.pokladna.core.db.Zaznam
import cz.ok3nko.pokladna.core.db.kodDb
import cz.ok3nko.pokladna.core.db.sqliteKod
import cz.ok3nko.pokladna.core.platform.Hodiny
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** Ověřená dočasná kopie DB ze zálohy, připravená pro Z3b (docs/43 kap. 2.4). */
internal class OverenaZaloha(
    val manifest: ManifestZalohy,
    val tmp: NazevSouboru.Smazatelny.ObnovaTmp,
    /** Čas telefonu byl při načtení víc než 5 min před zálohou: potřeba kladná odpověď obsluhy. */
    val casDoUvahy: Boolean = false,
) {
    @kotlin.concurrent.Volatile
    var casPotvrzen: Boolean = !casDoUvahy

    /** `rok:Z,…` z náhledu pro `obnova.vylouceno` (naplní se při sestavení náhledu). */
    @kotlin.concurrent.Volatile
    var vyloucenaZ: String = ""
}

/** Interní výsledek čtení cizího souboru, který není náhledem. */
private class Konec(val vysledek: ObnovaVysledek<Nothing>) : RuntimeException("Obnova skončila")

/**
 * [ObnovaZalohy] nad úložištěm (docs/43 kap. 2.3–2.8). Zámek i ověřená kopie jsou **jednou na úložiště a prostředí**
 * ([ZamekUloziste]), ne na instanci. Kroky: verze formátu z manifestu → manifest a limity ze skutečných bajtů → volné
 * místo → proudové rozbalení do `….db.obnova.tmp` → SHA-256 a velikost → zpevněné čtení ([CteniZdroje]): verze, otisk
 * celého schématu → [cz.ok3nko.pokladna.core.db.SnimekZalohy.over] (vlastní spojení a rozpočet) →
 * [ValidatorEvidence] (další spojení a rozpočet) → náhled. Rozpočet každého čtení odvozuje [CteniZdroje.rozpocet] od
 * velikosti DB. Log: jen název kontroly a `simpleName`. Záloha se starší známou verzí schématu se celá ověří nad svou
 * verzí a migruje se až při obnově v [PripravaObnovy] (docs/48 kap. 4.1).
 */
@OptIn(ExperimentalUuidApi::class)
@Suppress("TooManyFunctions") // kroky obnovy jako malé metody
internal class ObnovaZalohyDb(
    private val u: UlozisteDb,
    private val prostredi: EetEnvironment,
    private val hodiny: Hodiny,
    private val verzeAplikace: Int,
    private val log: Logger?,
    /** Testy: pevný rozpočet jednoho čtení v ms; produkce `null` = [CteniZdroje.rozpocet] podle velikosti DB. */
    private val rozpocetMs: Long? = null,
    /** Testy: volá se před a po každém kroku přípravy a výměny (`pred-…`, `po-…`); výjimka = simulovaný pád. */
    private val hakVymeny: (String) -> Unit = {},
    /** Testy: falešná novější verze schématu; produkce = schéma v kódu. */
    private val schemaKodu: SchemaKodu = SchemaKodu(),
) : ObnovaZalohy {
    private val stav = ZamekUloziste.pro(u, prostredi)
    private val zamek = stav.zamek
    private val soubor = SouborDb(prostredi)

    /** Poslední ověřená kopie (pro Z3b) pro toto úložiště a prostředí; mění se jen pod zámkem. */
    internal val overena: OverenaZaloha? get() = stav.overena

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
            } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
                // nedostatek paměti = příliš velký soubor (společný kód nezná java.lang.OutOfMemoryError → podle názvu)
                if (e::class.simpleName != "OutOfMemoryError") throw e
                ObnovaVysledek.PrilisVelka
            } finally {
                if (!ok) {
                    withContext(NonCancellable) { smazTmp() }
                    stav.overena = null
                }
            }
        }
    }

    override suspend fun overitKopii(token: TokenObnovy): ObnovaVysledek<Unit> = zamek.withLock {
        try {
            withContext(Dispatchers.IO) { overKopii(token) }
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            mapuj(e)
        }
    }

    override suspend fun potvrdCasTelefonu(token: TokenObnovy): ObnovaVysledek<Unit> = zamek.withLock {
        val o = stav.overena
        if (o == null || o !== token.overena) {
            ObnovaVysledek.NeplatnyFormat("token")
        } else {
            o.casPotvrzen = true
            ObnovaVysledek.Ok(Unit)
        }
    }

    override suspend fun obnov(token: TokenObnovy): ObnovaVysledek<VysledekObnovy> = zamek.withLock {
        try {
            val z = RegistrDb.zaznam(u.klic + "/" + soubor.nazev)
            z.zamkni { withContext(NonCancellable + Dispatchers.IO) { obnovPodZamky(token, z) } }
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            stav.overena = null
            // výjimka z kteréhokoli kroku (ověření kopie, příznaky, zavření instance): `.tmp` se neponechává
            runCatching { smazTmp() }
            mapuj(e)
        }
    }

    /**
     * Kroky 4–6 pod zámkem úložiště i záznamu registru: [overKopii] (vnitřní, bez dalšího zamykání) a výměna souboru
     * jsou jedno držení zámku, takže mezi ověřením a výměnou nemůže jiná instance kopii nahradit.
     */
    @Suppress("UNCHECKED_CAST", "ReturnCount")
    private suspend fun obnovPodZamky(token: TokenObnovy, z: Zaznam): ObnovaVysledek<VysledekObnovy> {
        val overeni = overKopii(token)
        if (overeni !is ObnovaVysledek.Ok) return overeni as ObnovaVysledek<VysledekObnovy>
        val o = checkNotNull(stav.overena)
        val vymena = VymenaDb(u, prostredi, hakVymeny)
        if (vymena.jePriznak()) return ObnovaVysledek.NelzeObnovit(DuvodNelzeObnovit.PRIZNAK_POSKOZENI)
        if (!vymena.evidenciPrazdna()) return ObnovaVysledek.NelzeObnovit(DuvodNelzeObnovit.EVIDENCE_NENI_PRAZDNA)
        // 4 zavřít instanci a nad zavřeným souborem znovu ověřit prázdnou evidenci
        z.instance?.let {
            it.zavriPodZamkem()
            z.instance = null
        }
        // zavření instance mohlo zapsat příznak poškození (jinak by poškozená evidence skončila v `pred-obnovou`)
        val zavrena = z.instance == null
        if (vymena.jePriznak()) return ObnovaVysledek.NelzeObnovit(DuvodNelzeObnovit.PRIZNAK_POSKOZENI, zavrena)
        if (!vymena.evidenciPrazdna()) {
            return ObnovaVysledek.NelzeObnovit(DuvodNelzeObnovit.EVIDENCE_NENI_PRAZDNA, zavrena)
        }
        // 5 příprava `.tmp` jednou transakcí; od teď kopie už neodpovídá manifestu, token je spotřebovaný
        val ted = hodiny.ted()
        stav.overena = null
        hakVymeny("pred-priprava")
        val vstup = VstupPripravy(
            o.manifest.id,
            o.manifest.vytvoreno,
            ted,
            o.vyloucenaZ,
            Uuid.random().toString(),
            o.manifest.trezorStav == TrezorStavZalohy.NEDOSTUPNY,
        )
        // chyba do výměny: `.tmp` se smaže, evidence zůstává ve starém stavu (výměna vrací odsunuté soubory)
        val priprava = try {
            val pripr = PripravaObnovy(u, prostredi, log, schemaKodu)
            val p = pripr.proved(vstup)
            pripr.zapisNaDisk()
            vymena.overTmpBezPomocnych()
            hakVymeny("po-priprava")
            // 6 výměna souboru
            vymena.vymen(ted)
            p
        } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
            smazTmp()
            throw e
        }
        return ObnovaVysledek.Ok(
            VysledekObnovy(
                o.manifest.id,
                priprava.prerusenychPokusu,
                priprava.umelychPokusu,
                priprava.propadlychQr,
                priprava.zahozenychKlicu,
                priprava.zaplaceneQr,
                priprava.zahozenyVzhled,
            ),
        )
    }

    override suspend fun uklidPriStartu(dbOtevrena: Boolean) {
        zamek.withLock {
            withContext(NonCancellable + Dispatchers.IO) {
                stav.overena = null
                VymenaDb(u, prostredi, hakVymeny).uklid(dbOtevrena)
            }
        }
    }

    override suspend fun uklid() {
        zamek.withLock {
            withContext(NonCancellable + Dispatchers.IO) {
                stav.overena = null
                smazTmp()
            }
        }
    }

    /** Znovu spočítá SHA-256 a velikost kopie proti manifestu; neshoda nebo cizí token = kopie se zahodí. */
    private fun overKopii(token: TokenObnovy): ObnovaVysledek<Unit> {
        val o = stav.overena
        val shoda = o != null && o === token.overena && u.baleni.otiskSouboru(o.tmp).let {
            it.sha256 == o.manifest.dbSha256 && it.bajtu == o.manifest.dbBajtu
        }
        return when {
            shoda && o != null && !o.casPotvrzen -> ObnovaVysledek.NeplatnyFormat("cas")

            shoda -> ObnovaVysledek.Ok(Unit)

            o == null || o !== token.overena -> ObnovaVysledek.NeplatnyFormat("token")

            else -> {
                stav.overena = null
                smazTmp()
                ObnovaVysledek.NeplatnyFormat("sha")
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
        stav.overena = null
        val baleni = u.baleni
        // 0) verze formátu z manifestu dřív než přísná kontrola: budoucí formát (i s jinou strukturou ZIPu)
        val verzeFormatu = baleni.prvniManifest(zip)?.let(ManifestZalohy::verzeFormatu)
        if (verzeFormatu != null && verzeFormatu > LimityZalohy.VERZE_FORMATU) konec(ObnovaVysledek.NovejsiVerze)
        // 1) celý ZIP: přesné položky, limity z reálných bajtů, CRC; SHA-256 DB pro porovnání s manifestem
        val prohlidka = baleni.zkontroluj(zip)
        val manifest = ManifestZalohy.parse(prohlidka.manifest)
        if (manifest.prostredi != prostredi.kodDb || manifest.rezim != RezimDb.PLNY.kod) {
            konec(ObnovaVysledek.JineProstredi)
        }
        if (manifest.dbBajtu != prohlidka.db.bajtu || manifest.dbSha256 != prohlidka.db.sha256) {
            konec(ObnovaVysledek.NeplatnyFormat("sha"))
        }
        if (manifest.schema > schemaKodu.verze || novejsiAplikace(manifest)) konec(ObnovaVysledek.NovejsiVerze)
        // čas telefonu do kontrol obsahu nevstupuje; před zálohou = povinná otázka obsluze (stav v tokenu)
        val casTelefonu = hodiny.ted()
        val casDoUvahy = casTelefonu < manifest.vytvoreno - KontextValidace.TOLERANCE_S
        // 2) volné místo
        val potreba = 2 * manifest.dbBajtu + REZERVA
        val volne = u.upravy.volneMisto()
        if (volne < potreba) konec(ObnovaVysledek.MaloMista(potreba - volne))
        // 3) proudové rozbalení; soubor se používá až po konci ZIPu a porovnání otisku
        rozbalDoTmp(zip, manifest)
        // 4) zpevněné čtení, každý krok na vlastním spojení a s vlastním rozpočtem
        val rozpocet = rozpocetMs ?: CteniZdroje.rozpocet(manifest.dbBajtu)
        val cteni = CteniZdroje(u)
        val verze = cteni.otevri(soubor.obnovaTmp, immutable = true, rozpocetMs = rozpocet) { z ->
            overSchema(z, manifest)
        }
        overIntegritu(cteni, rozpocet, manifest, verze)
        val overena = OverenaZaloha(manifest, soubor.obnovaTmp, casDoUvahy)
        val nahled = cteni.otevri(soubor.obnovaTmp, immutable = true, rozpocetMs = rozpocet) { z ->
            validuj(z, manifest, verze, TokenObnovy(overena), CasTelefonu(casTelefonu, casDoUvahy))
        }
        stav.overena = overena
        return ObnovaVysledek.Ok(nahled)
    }

    /**
     * Verze a otisk celého schématu před čímkoli dalším. Vrací `user_version` ověřenou proti manifestu i otisku téže
     * verze; starší známá verze projde, neznámá a novější ne (docs/48 kap. 4.1).
     */
    private fun overSchema(z: ZdrojDb, manifest: ManifestZalohy): Long {
        val verze = z.verze() ?: konec(ObnovaVysledek.KontrolaSelhala("verze"))
        if (verze != manifest.schema) konec(ObnovaVysledek.KontrolaSelhala("verze"))
        if (verze > schemaKodu.verze) konec(ObnovaVysledek.NovejsiVerze)
        val schema = z.schema() ?: konec(ObnovaVysledek.KontrolaSelhala("schema"))
        // neznámá verze nemá otisk = neshoda
        if (OtiskSchematu.overCizi(schema, verze, schemaKodu.otisky) != null) {
            konec(ObnovaVysledek.KontrolaSelhala("schema"))
        }
        return verze
    }

    /**
     * `integrity_check` a další kontroly snímku na spojení **pro zápis** privátní kopie (po shodě otisku schématu, tedy
     * schéma i triggery jsou naše): na spojení jen pro čtení SQLite omezení CHECK nenačte a `integrity_check` je
     * nehlásí. Nic se nezapisuje; po kontrole se smažou pomocné soubory (`-journal`, `-wal`, `-shm`) a ověří, že
     * SHA-256 a velikost kopie jsou pořád podle manifestu.
     */
    private fun overIntegritu(cteni: CteniZdroje, rozpocet: Long, manifest: ManifestZalohy, verze: Long) {
        try {
            cteni.overSnimek(soubor.obnovaTmp, prostredi, rozpocet, verze, schemaKodu.otisky)
        } catch (e: KontrolaZalohyException) {
            val jine = e.kontrola == "prostredi"
            konec(if (jine) ObnovaVysledek.JineProstredi else ObnovaVysledek.KontrolaSelhala(e.kontrola))
        } finally {
            smazPomocne()
        }
        val otisk = u.baleni.otiskSouboru(soubor.obnovaTmp)
        if (otisk.sha256 != manifest.dbSha256 || otisk.bajtu != manifest.dbBajtu) {
            konec(ObnovaVysledek.KontrolaSelhala("sha"))
        }
    }

    /** Proudové rozbalení DB do `.tmp`, SHA-256 a velikost podle manifestu a hlavička mimo WAL (bajty 18, 19 = 1). */
    private fun rozbalDoTmp(zip: ByteArray, manifest: ManifestZalohy) {
        val hlavicka = ByteArray(HLAVICKA_B)
        var zachyceno = 0
        val zapsano = u.upravy.zapisProudove(soubor.obnovaTmp) { sink ->
            u.baleni.rozbal(zip) { bajty, od, delka ->
                val kolik = minOf(delka, HLAVICKA_B - zachyceno).coerceAtLeast(0)
                if (kolik > 0) bajty.copyInto(hlavicka, zachyceno, od, od + kolik)
                zachyceno += kolik
                sink.zapis(bajty, od, delka)
            }
        }
        if (zapsano.db.sha256 != manifest.dbSha256 || zapsano.db.bajtu != manifest.dbBajtu) {
            konec(ObnovaVysledek.NeplatnyFormat("sha"))
        }
        // soubor ve WAL (bajty 18 a 19 hlavičky = 2) by otevření pro zápis přepsalo; záloha z VACUUM INTO je 1, 1
        if (zachyceno < HLAVICKA_B || hlavicka[VERZE_ZAPISU] != 1.toByte() || hlavicka[VERZE_CTENI] != 1.toByte()) {
            konec(ObnovaVysledek.KontrolaSelhala("wal"))
        }
    }

    private fun smazPomocne() {
        for (n in soubor.obnovaTmpVse.drop(1)) {
            try {
                u.upravy.smaz(n)
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                log?.w { "Obnova: smazání pomocného souboru selhalo: ${e::class.simpleName}" }
            }
        }
    }

    /** [verze] = verze ověřená [overSchema]. */
    private fun validuj(
        z: ZdrojDb,
        manifest: ManifestZalohy,
        verze: Long,
        token: TokenObnovy,
        telefon: CasTelefonu,
    ): NahledObnovy {
        val v = ValidatorEvidence.over(z, KontextValidace(prostredi, manifest.vytvoreno, verze))
        v.odmitnuti?.let { konec(ObnovaVysledek.KontrolaSelhala("validator_$it")) }
        val udaje = z.udaje()
        // záloha bez nakonfigurované pokladny nenese evidenci: obnova se odmítne, žádný nový onboarding
        if (udaje.pokladna == null) konec(ObnovaVysledek.BezPokladny)
        return NahledSestaveni.sestav(manifest, udaje, telefon, prostredi, token, v.casy).also { n ->
            token.overena.vyloucenaZ = n.vyloucenaZ.joinToString(",") { "${it.rok}:${it.z}" }
        }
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
            log?.w { "Obnova selhala: ${popisChyby(e)}" }
            ObnovaVysledek.Chyba(e::class.simpleName ?: "?")
        }
    }

    /** Chyba pro log: jen typy výjimek, kód SQLite, kód kontroly a počty rozdílů schématu; nikdy text výjimky. */
    private fun popisChyby(e: Exception): String {
        val retez = generateSequence<Throwable>(e) { it.cause }.take(MAX_PRICIN).toList()
        // korutiny na JVM výjimku kopírují a originál dají jako příčinu: stejný typ za sebou se neopakuje
        val typy = retez.map { it::class.simpleName ?: "?" }
            .fold(emptyList<String>()) { v, t -> if (v.lastOrNull() == t) v else v + t }.joinToString(" < ")
        val kod = retez.firstNotNullOfOrNull(::sqliteKod)?.let { ", SQLite $it" }.orEmpty()
        val detail = when (e) {
            is KontrolaZalohyException -> ", kontrola ${e.kontrola}"

            is SchemaNeodpovidaException -> e.neshoda.let {
                ", chybí ${it.chybi.size}, navíc ${it.navic.size}, změněno ${it.zmenene.size}"
            }

            else -> ""
        }
        return typy + kod + detail
    }

    private companion object {
        /** Nejvýš tolik výjimek z řetězu příčin v logu. */
        const val MAX_PRICIN = 5
        const val REZERVA = 10L * 1024 * 1024
        const val HLAVICKA_B = 20
        const val VERZE_ZAPISU = 18
        const val VERZE_CTENI = 19
    }
}
