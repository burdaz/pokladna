package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.UlozisteDb
import cz.ok3nko.pokladna.core.model.DuvodPropadnuti
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.prodej.AuditProdeje
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * Vstup přípravy `.tmp` (docs/43 kap. 2.4): [idZalohy] a [casZalohy] z manifestu, [ted] čas obnovy, [vyloucenaZ]
 * hodnota pro `obnova.vylouceno` (`rok:Z` oddělené čárkou), [instalaceUuid] UUID nové `db_info.instalace`.
 */
internal class VstupPripravy(
    val idZalohy: String,
    val casZalohy: Long,
    val ted: Long,
    val vyloucenaZ: String,
    val instalaceUuid: String,
) {
    override fun toString(): String = "VstupPripravy"
}

/** Co příprava udělala (počty pro audit a Z3c). */
internal class VysledekPripravy(
    val prerusenychPokusu: Int,
    val umelychPokusu: Int,
    val propadlychQr: Int,
    val zahozenychKlicu: Int,
)

/**
 * Krok 5 obnovy (docs/43 kap. 2.4, 2.5): úprava ověřené kopie `….obnova.tmp` **jednou zápisovou transakcí**; po ní se
 * soubor zavře bez `-wal`/`-shm`/`-journal`. Soubor otevírá vlastním driverem ([DriverFactory.otevriObnovu]), ne
 * přes registr; obsluha poškození nic nemaže ani nezakládá příznak (brána zůstává v režimu otevírání), chyba
 * znamená jen neúspěšnou obnovu. Zápisy jdou přes [ZapisDb] (jediné místo transakcí) a stejné triggery jako v provozu.
 */
@OptIn(ExperimentalUuidApi::class)
internal class PripravaObnovy(
    private val u: UlozisteDb,
    private val prostredi: EetEnvironment,
    private val log: Logger?,
) {
    fun proved(v: VstupPripravy): VysledekPripravy {
        val s = SouborDb(prostredi)
        val sprava = ZalozeniDb(
            ParametryDb(prostredi, RezimDb.PLNY, v.instalaceUuid, v.ted),
            povolitZalozeni = false,
            ted = { v.ted },
        )
        val d = u.tovarna.otevriObnovu(s, sprava)
        try {
            val db = pokladnaDb(d)
            val zapis = ZapisDb(d, db, u.tovarna::obnovPragmy, BranaDb(Odkladani(u.upravy, s) { v.ted }))
            val vysledek = zapis.zapisovaTransakce { uprav(d, v) }
            vratZurnalDoZakladu(d)
            return vysledek
        } finally {
            runCatching { d.close() }.onFailure { log?.w { "Zavření kopie obnovy selhalo: ${it::class.simpleName}" } }
        }
    }

    /** Jediná transakce kroků 1, 3–8 tabulky kap. 2.4 (krok 2, přenos `doslani.*`, patří do Z2). */
    private fun PokladnaDb.uprav(d: SqlDriver, v: VstupPripravy): VysledekPripravy {
        // 1 vyčistit nastavení: stav obnovy a poslední záloha patří starému telefonu
        d.execute(null, "DELETE FROM nastaveni WHERE klic LIKE 'obnova.%' OR klic = 'zaloha.posledni'", 0)
        val zahozenych = zahodNezname(d)
        // statistiky plánovače z cizího souboru se nepřebírají (přepočítají se podle skutečných dat)
        for (t in listOf("sqlite_stat1", "sqlite_stat4")) {
            if ((d.dotazLong("SELECT count(*) FROM sqlite_master WHERE name = '$t'") ?: 0L) > 0L) {
                d.execute(null, "DELETE FROM $t", 0)
            }
        }
        // odklad dalšího pokusu patřil času starého telefonu: čekající tržby jdou na řadu hned po obnově
        d.execute(
            null,
            "UPDATE trzba SET dalsi_pokus_po = NULL WHERE stav_eet = 'CEKA' AND dalsi_pokus_po IS NOT NULL",
            0,
        )
        val prerusenych = prerusBezici(v)
        val propadlych = propadniRezervace(d, v)
        val umelych = doplnUmelePokusy(d, v)
        // 6 příznak čekající volby Z a Z vyloučená podle `trezor=` manifestu
        konfiguraceQueries.ulozitNastaveni(KLIC_CEKA_VOLBA, v.idZalohy)
        konfiguraceQueries.ulozitNastaveni(KLIC_VYLOUCENO, v.vyloucenaZ)
        // 7 audit obnovy je POSLEDNÍ záznam před změnou instalace (oprávnění pro trigger db_info_instalace_audit)
        val trzeb = d.dotazLong("SELECT count(*) FROM trzba") ?: 0L
        udalostQueries.zapsat(
            v.ted,
            TypUdalosti.OBNOVA_ZALOHY,
            "id=${v.idZalohy};zaloha=${v.casZalohy};trzeb=$trzeb;pokusu=$prerusenych+$umelych;qr=$propadlych",
        )
        // 8 nová instalace: telefon po obnově není pokračováním původního
        d.execute(null, "UPDATE db_info SET instalace = ? WHERE id = 1", 1) { bindString(0, v.instalaceUuid) }
        return VysledekPripravy(prerusenych, umelych, propadlych, zahozenych)
    }

    /** Klíče `nastaveni`, které `core` nezná ([ZnameKliceNastaveni]), se zahodí; vrací jejich počet (kap. 2.4, řádek 1). */
    private fun zahodNezname(d: SqlDriver): Int {
        val radky = d.executeQuery(
            null,
            "SELECT klic, hodnota FROM nastaveni",
            { c ->
                val r = mutableListOf<Pair<String, String>>()
                while (c.next().value) r += (c.getString(0) ?: "") to (c.getString(1) ?: "")
                QueryResult.Value(r)
            },
            0,
        ).value
        val cizi = radky.filter { !ZnameKliceNastaveni.znamy(it.first, it.second) }
        for ((klic, _) in cizi) d.execute(null, "DELETE FROM nastaveni WHERE klic = ?", 1) { bindString(0, klic) }
        return cizi.size
    }

    /** 3 pokus `PROBIHA` → `PRERUSENO` s auditem (`zdroj=OBNOVA`). */
    private fun PokladnaDb.prerusBezici(v: VstupPripravy): Int {
        val bezici = pokusQueries.vsechnyBezici().executeAsList()
        for (b in bezici) {
            udalostQueries.zapsat(v.ted, TypUdalosti.PRERUSENY_POKUS, "pokus=${b.id};trzba=${b.trzba_id};zdroj=OBNOVA")
        }
        check(pokusQueries.prerusitBezici(v.ted).value == bezici.size.toLong()) { "Příprava obnovy: počet pokusů" }
        return bezici.size
    }

    /** 4 QR rezervace `REZERVOVANO` → `PROPADLO` (`OBNOVA_ZALOHY`) s auditem; položky rezervace se smažou. */
    private fun PokladnaDb.propadniRezervace(d: SqlDriver, v: VstupPripravy): Int {
        val otevrene = ciselnaRadaQueries.otevrenaRezervace().executeAsList()
        for (o in otevrene) {
            val p = o.porad_cis
            d.execute(
                null,
                "UPDATE cislo_dokladu SET stav = 'PROPADLO', uzavren = max(?, pridelen), duvod_propadnuti = ? " +
                    "WHERE porad_cis = ? AND stav = 'REZERVOVANO'",
                PARAMETRU_PROPADNUTI,
            ) {
                bindLong(0, v.ted)
                bindString(1, DuvodPropadnuti.OBNOVA_ZALOHY.kod)
                bindString(2, p)
            }
            ciselnaRadaQueries.smazatRezervacniPolozky(p)
            AuditProdeje.cisloPropadlo(this, p, DuvodPropadnuti.OBNOVA_ZALOHY, v.ted)
        }
        return otevrene.size
    }

    /**
     * 5 umělé pokusy (kap. 2.5): `CEKA` bez pokusu, který mohl opustit zařízení, dostane jeden pokus ukončený jako
     * `PRERUSENO` v čase zálohy, aby skutečné odeslání mělo `prvni_zaslani=false`. Bez certifikátu platného v čase
     * zálohy pokus nevznikne (přijaté riziko [ke]).
     */
    private fun PokladnaDb.doplnUmelePokusy(d: SqlDriver, v: VstupPripravy): Int {
        val cert = d.dotazLong(
            "SELECT id FROM certifikat WHERE aktivni = 1 AND platny_od <= ? AND platny_do > ? + 600 LIMIT 1",
            v.casZalohy,
            v.casZalohy,
        ) ?: return 0
        val trzby = d.dotazLongy(
            "SELECT t.id FROM trzba t WHERE t.stav_eet = 'CEKA' AND NOT EXISTS " +
                "(SELECT 1 FROM pokus_odeslani p WHERE p.trzba_id = t.id AND p.stav != 'LOKALNI_CHYBA') ORDER BY t.id",
        )
        for (t in trzby) {
            // `prvni_zaslani = 1`: trigger pokus_vznik vyžaduje 1 u tržby bez pokusu; skutečné odeslání už dostane 0
            d.execute(
                null,
                "INSERT INTO pokus_odeslani (trzba_id, uuid_zpravy, prvni_zaslani, dat_odesl, spoustec, pri_blokaci, " +
                    "certifikat_id, stav) VALUES (?, ?, 1, ?, 'START', 0, ?, 'PROBIHA')",
                PARAMETRU_POKUSU,
            ) {
                bindLong(0, t)
                bindString(1, Uuid.random().toString())
                bindLong(2, v.casZalohy)
                bindLong(PARAMETR_CERTIFIKATU, cert)
            }
            val id = d.dotazLong("SELECT max(id) FROM pokus_odeslani WHERE trzba_id = ?", t) ?: error("pokus")
            d.execute(
                null,
                "UPDATE pokus_odeslani SET stav = 'PRERUSENO', ukonceno = ? WHERE id = ? AND stav = 'PROBIHA'",
                2,
            ) {
                bindLong(0, v.casZalohy)
                bindLong(1, id)
            }
            udalostQueries.zapsat(v.ted, TypUdalosti.PRERUSENY_POKUS, "pokus=$id;trzba=$t;zdroj=OBNOVA")
        }
        return trzby.size
    }

    /** Po zápisu: kontrolní bod a návrat žurnálu, aby po zavření nezůstal `-wal` ani `-shm` (kap. 2.6 a). */
    private fun vratZurnalDoZakladu(d: SqlDriver) {
        runCatching { d.executeQuery(null, "PRAGMA wal_checkpoint(TRUNCATE)", { QueryResult.Value(Unit) }, 0) }
        runCatching { d.executeQuery(null, "PRAGMA journal_mode = DELETE", { QueryResult.Value(Unit) }, 0) }
    }

    private fun SqlDriver.dotazLong(sql: String, vararg p: Long): Long? = executeQuery(
        null,
        sql,
        { c -> QueryResult.Value(if (c.next().value) c.getLong(0) else null) },
        p.size,
    ) { p.forEachIndexed { i, x -> bindLong(i, x) } }.value

    private fun SqlDriver.dotazLongy(sql: String): List<Long> = executeQuery(
        null,
        sql,
        { c ->
            val r = mutableListOf<Long>()
            while (c.next().value) c.getLong(0)?.let(r::add)
            QueryResult.Value(r)
        },
        0,
    ).value

    companion object {
        private const val PARAMETRU_PROPADNUTI = 3
        private const val PARAMETRU_POKUSU = 4
        private const val PARAMETR_CERTIFIKATU = 3

        /** `nastaveni.klic`: obnova čeká na volbu Z; hodnota = `id` zálohy (docs/43 kap. 2.4). */
        const val KLIC_CEKA_VOLBA = "obnova.ceka_volba"

        /** `nastaveni.klic`: Z vyloučená podle `trezor=` zálohy, `rok:Z,…`. */
        const val KLIC_VYLOUCENO = "obnova.vylouceno"
    }
}
