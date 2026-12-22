package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.format.PragueTime
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.db.DbZavrenaException
import cz.ok3nko.pokladna.core.db.KontrolaZalohyException
import cz.ok3nko.pokladna.core.db.MaloMistaZalohyException
import cz.ok3nko.pokladna.core.db.NazevSouboru
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.kodDb
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException
import kotlin.uuid.Uuid

/**
 * [Zaloha] nad DB (docs/41 kap. 3, 4.3, 6.4). Vytvoření a úklid jdou pod jedním zámkem ([zamek]): jedna záloha
 * naráz a `uklid()` nikdy nesmaže rozdělaný snímek. Nic v DB neměníme, jen `nastaveni.zaloha.posledni`.
 * Log: jen název selhané kontroly a `simpleName` výjimky, nikdy cesta, název cíle, otisk ani manifest.
 */
@Suppress("TooManyFunctions") // kroky vytvoření zálohy jako malé metody
internal class ZalohaDb(
    private val core: PokladnaCore,
    /** Testy: obal balení (porucha, pozastavení); produkce `UlozisteDb.baleni`. */
    private val baleniZdroj: () -> BaleniZalohy = { core.uloziste.baleni },
) : Zaloha {
    /** Jeden zámek na úložiště a prostředí, sdílený všemi instancemi (společné dočasné soubory). */
    private val zamek: Mutex = ZamekUloziste.pro(core.uloziste, core.prostredi).zamek

    private val baleni get() = baleniZdroj()

    override suspend fun posledni(): ZalohaVysledek<PrehledZalohy> = osetri {
        val odlozene = withContext(Dispatchers.IO) { core.pocetOdlozenychDb() }
        val prehled = withContext(core.zapis.dispatcher) {
            core.brana.operace {
                core.brana.hlidej {
                    val posledni = core.db.konfiguraceQueries.nastaveni(KLIC_POSLEDNI).executeAsOneOrNull()
                        ?.let(::parsujPosledni)
                    val od = posledni?.let { core.db.trzbaQueries.pocetPoId(it.trzbaMax).executeAsOne() }
                    PrehledZalohy(posledni, od ?: core.db.trzbaQueries.pocetPoId(0).executeAsOne(), odlozene)
                }
            }
        }
        ZalohaVysledek.Ok(prehled)
    }

    override suspend fun vytvor(): ZalohaVysledek<VytvorenaZaloha> = osetri {
        when {
            core.rezim == RezimDb.JEN_OVERENI -> ZalohaVysledek.JenOvereni
            !baleni.podporovano -> ZalohaVysledek.Nepodporovano
            else -> zamek.withLock { vytvorPodZamkem() }
        }
    }

    private suspend fun vytvorPodZamkem(): ZalohaVysledek<VytvorenaZaloha> {
        try {
            val snimek = core.snimekZalohy.vytvor() // kroky 2–4
            val vytvoreno = snimek.vytvoreno
            val db = withContext(Dispatchers.IO) { baleni.otiskSouboru(snimek.nazev) } // krok 5
            if (db.bajtu > LimityZalohy.MAX_DB) return ZalohaVysledek.PrilisVelka
            val odlozene = withContext(Dispatchers.IO) { core.pocetOdlozenychDb() }
            val (trezorStav, trezor) = withContext(Dispatchers.IO) { stavTrezoru() }
            val manifest = ManifestZalohy(
                id = Uuid.random().toString(),
                vytvoreno = vytvoreno,
                prostredi = core.prostredi.kodDb,
                rezim = core.rezim.kod,
                aplikace = core.verzeAplikace,
                schema = snimek.schema,
                dbBajtu = db.bajtu,
                dbSha256 = db.sha256,
                odlozeneDb = odlozene,
                trezorStav = trezorStav,
                trezor = trezor,
            ).zapis()
            val zip = withContext(Dispatchers.IO) { baleni.zabal(manifest, snimek.nazev, vytvoreno) }
            val obsah = withContext(Dispatchers.IO) { baleni.zkontroluj(zip) } // krok 6
            if (!obsah.manifest.contentEquals(manifest) || obsah.db.sha256 != db.sha256 || obsah.db.bajtu != db.bajtu) {
                throw KontrolaZalohyException("zip")
            }
            val otisk = withContext(Dispatchers.IO) { baleni.otisk(zip) }
            val info = InfoZalohy(nazevSouboru(core.prostredi, vytvoreno), vytvoreno, otisk, snimek.trzbaMax)
            val kontext = KontextValidace(core.prostredi, vytvoreno, snimek.schema)
            val varovani = withContext(Dispatchers.IO) { kontrolaObnovitelnosti(snimek.nazev, kontext, db.bajtu) }
            return ZalohaVysledek.Ok(VytvorenaZaloha(info, zip, varovani))
        } finally {
            // krok 7: snímek se maže vždy, i při zrušení; chyba mazání zálohu už nemění (zbytek smaže uklid())
            withContext(NonCancellable) {
                try {
                    core.snimekZalohy.uklid()
                } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                    core.log?.w { "Záloha: smazání snímku selhalo: ${e::class.simpleName}" }
                }
            }
        }
    }

    /**
     * Validátor obnovy nad snímkem (docs/43 kap. 2.7): nález zálohu **nezastaví**, vrátí se jako varování. Při chybě
     * nebo vypršení rozpočtu se vrátí `null` (bez varování) a do logu jde jen `simpleName` (neznámá obnovitelnost).
     */
    private fun kontrolaObnovitelnosti(n: NazevSouboru, k: KontextValidace, dbBajtu: Long): VarovaniZalohy? = try {
        CteniZdroje(core.uloziste).otevri(n, true, CteniZdroje.rozpocet(dbBajtu)) { z ->
            val v = ValidatorEvidence.over(z, k)
            if (v.odmitnuti == null && v.casy == null) null else VarovaniZalohy(v.odmitnuti, v.casy)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        core.log?.w { "Záloha: kontrola obnovitelnosti neproběhla: ${e::class.simpleName}" }
        null
    }

    override suspend fun zkontrolujUlozenou(info: InfoZalohy, bajty: ByteArray): ZalohaVysledek<Unit> = osetri {
        when {
            core.rezim == RezimDb.JEN_OVERENI -> ZalohaVysledek.JenOvereni
            !baleni.podporovano -> ZalohaVysledek.Nepodporovano
            !platna(info) -> ZalohaVysledek.KontrolaSelhala
            bajty.size > LimityZalohy.MAX_ZIP -> ZalohaVysledek.PrilisVelka
            withContext(Dispatchers.IO) { baleni.otisk(bajty) } != info.otisk -> ZalohaVysledek.Neshoda
            else -> zapisPosledni(info, PotvrzeniZalohy.ZKONTROLOVANO)
        }
    }

    override suspend fun potvrdSdilenou(info: InfoZalohy): ZalohaVysledek<Unit> = osetri {
        when {
            core.rezim == RezimDb.JEN_OVERENI -> ZalohaVysledek.JenOvereni
            !platna(info) -> ZalohaVysledek.KontrolaSelhala
            else -> zapisPosledni(info, PotvrzeniZalohy.SDILENO)
        }
    }

    override suspend fun uklid() {
        try {
            zamek.withLock { core.snimekZalohy.uklid() }
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            core.log?.w { "Záloha: úklid snímku selhal: ${e::class.simpleName}" }
        }
    }

    private suspend fun zapisPosledni(info: InfoZalohy, potvrzeni: PotvrzeniZalohy): ZalohaVysledek<Unit> {
        val hodnota = "$VERZE_ZAZNAMU;${info.vytvoreno};${info.otisk};${info.trzbaMax};${potvrzeni.kod}"
        core.zapis.zapis {
            // starší záloha (např. pozdě potvrzené sdílení) nesmí přepsat novější: porovnání ve stejné transakci
            val soucasna = konfiguraceQueries.nastaveni(KLIC_POSLEDNI).executeAsOneOrNull()?.let(::parsujPosledni)
            if (soucasna == null || soucasna.vytvoreno <= info.vytvoreno) {
                konfiguraceQueries.ulozitNastaveni(KLIC_POSLEDNI, hodnota)
            }
        }
        return ZalohaVysledek.Ok(Unit)
    }

    /** Stav trezoru pro manifest (kap. 2.2): PLAYGROUND a trezor bez stavu = `chybi`, nedostupný nic nezastaví. */
    private fun stavTrezoru(): Pair<TrezorStavZalohy, List<StavRady>> {
        if (core.prostredi != EetEnvironment.PRODUKCE) return TrezorStavZalohy.CHYBI to emptyList()
        return when (val t = core.trezor.stavyRady(core.prostredi)) {
            // víc než 27 stavů: zapíše se nejnovějších 27 (nejvyšší rok, pak Z), seřazených vzestupně
            is Trezor.Nalezeno -> when {
                t.hodnota.isEmpty() -> TrezorStavZalohy.CHYBI to emptyList()
                else -> TrezorStavZalohy.OK to nejnovejsi(t.hodnota)
            }

            Trezor.Chybi -> TrezorStavZalohy.CHYBI to emptyList()

            is Trezor.Nedostupny -> TrezorStavZalohy.NEDOSTUPNY to emptyList()
        }
    }

    private fun nejnovejsi(stavy: List<StavRady>): List<StavRady> =
        stavy.sortedWith(compareBy({ it.rok }, { it.z })).takeLast(LimityZalohy.MAX_STAVU_TREZORU)

    private fun platna(info: InfoZalohy) = HEX64.matches(info.otisk) && info.vytvoreno >= 0 && info.trzbaMax >= 0

    private suspend fun <T> osetri(blok: suspend () -> ZalohaVysledek<T>): ZalohaVysledek<T> = try {
        blok()
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("SwallowedException") e: DbZavrenaException) {
        ZalohaVysledek.DbNedostupna(core.zdravi.value)
    } catch (@Suppress("SwallowedException") e: ZalohaPrilisVelkaException) {
        ZalohaVysledek.PrilisVelka
    } catch (@Suppress("SwallowedException") e: MaloMistaZalohyException) {
        ZalohaVysledek.MaloMista(e.chybiBajtu)
    } catch (e: KontrolaZalohyException) {
        core.log?.w { "Záloha: kontrola ${e.kontrola} selhala" }
        ZalohaVysledek.KontrolaSelhala
    } catch (e: ZalohaZipException) {
        core.log?.w { "Záloha: kontrola zip selhala (${e.duvod})" }
        ZalohaVysledek.KontrolaSelhala
    } catch (e: ManifestNeplatnyException) {
        core.log?.w { "Záloha: kontrola manifest selhala (${e.duvod})" }
        ZalohaVysledek.KontrolaSelhala
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        // zpráva SQLite nebo souboru může nést cestu → jen typ
        core.log?.w { "Záloha selhala: ${e::class.simpleName}" }
        if (core.zdravi.value != ZdraviDb.OK) {
            ZalohaVysledek.DbNedostupna(core.zdravi.value)
        } else {
            ZalohaVysledek.Chyba(e::class.simpleName ?: "?")
        }
    } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
        // OutOfMemoryError při balení velkého souboru: záloha je prostě příliš velká, aplikace nespadne
        // (společný kód nezná java.lang.OutOfMemoryError → podle názvu, jako v EX1a); jiné Error se předají dál
        if (e::class.simpleName != "OutOfMemoryError") throw e
        core.log?.w { "Záloha: nedostatek paměti" }
        ZalohaVysledek.PrilisVelka
    }

    private val PotvrzeniZalohy.kod: String
        get() = when (this) {
            PotvrzeniZalohy.ZKONTROLOVANO -> "zkontrolovano"
            PotvrzeniZalohy.SDILENO -> "sdileno"
        }

    companion object {
        /** Klíč v tabulce `nastaveni` (kap. 4.3): `1;<čas snímku>;<otisk>;<max id tržby>;<zkontrolovano|sdileno>`. */
        internal const val KLIC_POSLEDNI = "zaloha.posledni"
        private const val VERZE_ZAZNAMU = 1
        private val HEX64 = Regex("[0-9a-f]{64}")
        private val ZAZNAM = Regex("1;([0-9]{1,18});([0-9a-f]{64});([0-9]{1,18});(zkontrolovano|sdileno)")

        /** Neplatná hodnota = žádná záloha (`null`). */
        internal fun parsujPosledni(hodnota: String): PosledniZaloha? {
            val m = ZAZNAM.matchEntire(hodnota) ?: return null
            return PosledniZaloha(
                vytvoreno = m.groupValues[1].toLong(),
                otisk = m.groupValues[2],
                trzbaMax = m.groupValues[3].toLong(),
                potvrzeni = if (m.groupValues[4] == "zkontrolovano") {
                    PotvrzeniZalohy.ZKONTROLOVANO
                } else {
                    PotvrzeniZalohy.SDILENO
                },
            )
        }

        /** `pokladna_<PROD|TEST>_zaloha_<RRRRMMDD>_<HHMM>_v1.zip` (pražský čas, kap. 2.3). */
        internal fun nazevSouboru(prostredi: EetEnvironment, cas: Long): String {
            val t = PragueTime.format(cas) // 2027-01-09T04:25:28+01:00
            val znacka = if (prostredi == EetEnvironment.PRODUKCE) "PROD" else "TEST"
            val den = t.substring(0, 10).replace("-", "")
            val cas4 = t.substring(11, 13) + t.substring(14, 16)
            return "pokladna_${znacka}_zaloha_${den}_${cas4}_v${LimityZalohy.VERZE_FORMATU}.zip"
        }
    }
}
