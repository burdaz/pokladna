package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.format.PragueTime
import cz.ok3nko.pokladna.core.UlozisteDb
import cz.ok3nko.pokladna.core.model.DuvodPropadnuti
import cz.ok3nko.pokladna.core.model.KOD_TYPU_QR_RESTART
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.prodej.AuditProdeje
import cz.ok3nko.pokladna.core.uctenka.KodekVzhledu
import cz.ok3nko.pokladna.core.vydani.VzhledUctenkyDb
import cz.ok3nko.pokladna.core.zaloha.ZaplacenaQr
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
    /** Trezor při záloze nebyl dostupný: volba Z po obnově je neúplná (`obnova.neuplna`). */
    val trezorNedostupny: Boolean = false,
) {
    override fun toString(): String = "VstupPripravy"
}

/** Co příprava udělala (počty pro audit a Z3c). */
internal class VysledekPripravy(
    val prerusenychPokusu: Int,
    val umelychPokusu: Int,
    val propadlychQr: Int,
    val zahozenychKlicu: Int,
    val zaplaceneQr: List<ZaplacenaQr> = emptyList(),
    /** Známý klíč vzhledu s neplatnou hodnotou: přepsán na `T1`, počítá se zvlášť od [zahozenychKlicu] (docs/51). */
    val zahozenyVzhled: Int = 0,
)

/**
 * Krok 5 obnovy (docs/43 kap. 2.4, 2.5): úprava ověřené kopie `….obnova.tmp` **jednou zápisovou transakcí**; po ní se
 * soubor zavře bez `-wal`/`-shm`/`-journal`. Soubor otevírá vlastním driverem ([DriverFactory.otevriObnovu]), ne
 * přes registr; obsluha poškození nic nemaže ani nezakládá příznak (brána zůstává v režimu otevírání), chyba
 * znamená jen neúspěšnou obnovu. Zápisy jdou přes [ZapisDb] (jediné místo transakcí) a stejné triggery jako v provozu.
 *
 * Kopie se starším schématem (docs/48 kap. 4.1) se při otevření zmigruje ve vlastní transakci (audit `MIGRACE`
 * s `snimek=zaloha`), ověří se otisk aktuální verze a teprve pak běží úprava.
 */
@OptIn(ExperimentalUuidApi::class)
internal class PripravaObnovy(
    private val u: UlozisteDb,
    private val prostredi: EetEnvironment,
    private val log: Logger?,
    private val schema: SchemaKodu = SchemaKodu(),
) {
    fun proved(v: VstupPripravy): VysledekPripravy {
        val s = SouborDb(prostredi)
        val sprava = ZalozeniDb(
            ParametryDb(prostredi, RezimDb.PLNY, v.instalaceUuid, v.ted),
            povolitZalozeni = false,
            kryti = Snimek.ZeZalohy,
            ted = { v.ted },
            verze = schema.verze,
            migrace = schema.migrace,
            otisky = schema.otisky,
        )
        // zbytky pomocných souborů z dřívějších otevření `.tmp` (ověření kopie) se před zápisem smažou
        for (n in s.obnovaTmpVse.drop(1)) if (u.upravy.existuje(n)) u.upravy.smaz(n)
        val d = u.tovarna.otevriObnovu(s, sprava)
        try {
            // první přístup k driveru: Android až tady soubor otevře a zmigruje
            check(SpravaVerze.userVersion(d) == schema.verze) { "Příprava obnovy: verze schématu" }
            if (sprava.provedena != null) overPoMigraci(d)
            val db = pokladnaDb(d)
            val brana = BranaDb(Odkladani(u.upravy, s) { v.ted })
            val zapis = ZapisDb(d, db, u.tovarna::obnovPragmy, brana, PragmyDb.kontrola(u.tovarna))
            val vysledek = zapis.zapisovaTransakce { uprav(d, v) }
            u.tovarna.vratZurnalDoZakladu(d)
            return vysledek
        } finally {
            runCatching { d.close() }.onFailure { log?.w { "Zavření kopie obnovy selhalo: ${it::class.simpleName}" } }
        }
    }

    /** Výsledek migrace kopie před jakoukoli úpravou: otisk aktuální verze, `quick_check`, `foreign_key_check`. */
    private fun overPoMigraci(d: SqlDriver) {
        OtiskSchematu.vynut(d, schema.verze, schema.otisky)
        if (!PragmySchematu.quickCheckOk(d)) throw KontrolaZalohyException("integrity")
        if (!PragmySchematu.ciziKliceOk(d)) throw KontrolaZalohyException("fk")
    }

    /** Po zavření kopie: `fsync` souboru `.tmp`, aby se výměna nikdy nezapsala před daty. */
    fun zapisNaDisk() = u.upravy.fsyncSouboru(SouborDb(prostredi).obnovaTmp)

    /** Jediná transakce kroků 1, 3–8 tabulky kap. 2.4 (krok 2, přenos `doslani.*`, patří do Z2). */
    private fun PokladnaDb.uprav(d: SqlDriver, v: VstupPripravy): VysledekPripravy {
        // seznam vyloučených Z a neúplnost z dřívější obnovy (záloha už obnoveného telefonu) se sloučí, ne smaže
        val stare = d.dotazRetezec("SELECT hodnota FROM nastaveni WHERE klic = '$KLIC_VYLOUCENO'").orEmpty()
        val stareNeuplna = d.dotazRetezec("SELECT hodnota FROM nastaveni WHERE klic = '$KLIC_NEUPLNA'")?.toIntOrNull()
        val stareZaplacene = ZaplacenaQr.parsuj(
            d.dotazRetezec("SELECT hodnota FROM nastaveni WHERE klic = '${ZaplacenaQr.KLIC}'"),
        )
        // 1 vyčistit nastavení: stav obnovy a poslední záloha patří starému telefonu
        d.execute(null, "DELETE FROM nastaveni WHERE klic LIKE 'obnova.%' OR klic = 'zaloha.posledni'", 0)
        val (zahozenych, zahozenyVzhled) = zahodNezname(d)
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
        val zaplacene = mutableListOf<ZaplacenaQr>()
        val propadlych = propadniRezervace(d, v, zaplacene)
        val umelych = doplnUmelePokusy(d, v)
        // 6 příznak čekající volby Z a Z vyloučená podle `trezor=` manifestu
        konfiguraceQueries.ulozitNastaveni(KLIC_CEKA_VOLBA, v.idZalohy)
        // Z pokladny zálohy patří do roku obnovy (letos ji starý telefon používal); nedostupný trezor = neúplná volba
        val zPokladny = d.dotazLong("SELECT cislo_zarizeni FROM pokladna WHERE id = 1")?.takeIf { it > 0 }
            ?.let { "${PragueTime.rok(v.ted)}:$it" }
        // jen PRODUKCE: v PLAYGROUNDu se Z nevolí, klíče by zbytečně zablokovaly založení řady
        if (prostredi == EetEnvironment.PRODUKCE) {
            // ze starého seznamu (cizí soubor) jen položky tvaru `rok 2026–2099 : Z 1–9`
            val platne = stare.split(',').filter { PLATNA_POLOZKA.matches(it) }
            val sloucene = (platne + v.vyloucenaZ.split(',') + listOfNotNull(zPokladny))
                .filter { it.isNotBlank() }.distinct()
            konfiguraceQueries.ulozitNastaveni(KLIC_VYLOUCENO, sloucene.joinToString(","))
            // neúplnost nese rok obnovy a platí jen po dobu, po kterou platí vyloučená Z (rok a rok po něm)
            val rokObnovy = PragueTime.rok(v.ted)
            if (v.trezorNedostupny) {
                konfiguraceQueries.ulozitNastaveni(KLIC_NEUPLNA, rokObnovy.toString())
            } else if (stareNeuplna != null && stareNeuplna in ROK_MIN..rokObnovy) {
                konfiguraceQueries.ulozitNastaveni(KLIC_NEUPLNA, stareNeuplna.toString())
            }
        }
        // zaplacené QR před restartem řady: přežijí pád po obnově i další obnovu (slučují se, odebírá je zaevidování)
        val zapl = (stareZaplacene + zaplacene).distinctBy { it.poradCis }
        if (zapl.isNotEmpty()) konfiguraceQueries.ulozitNastaveni(ZaplacenaQr.KLIC, ZaplacenaQr.format(zapl))
        // 7 audit obnovy je POSLEDNÍ záznam před změnou instalace (oprávnění pro trigger db_info_instalace_audit)
        val trzeb = d.dotazLong("SELECT count(*) FROM trzba") ?: 0L
        udalostQueries.zapsat(
            v.ted,
            TypUdalosti.OBNOVA_ZALOHY,
            "id=${v.idZalohy};zaloha=${v.casZalohy};trzeb=$trzeb;pokusu=$prerusenych+$umelych;qr=$propadlych",
        )
        // 8 nová instalace: telefon po obnově není pokračováním původního
        d.execute(null, "UPDATE db_info SET instalace = ? WHERE id = 1", 1) { bindString(0, v.instalaceUuid) }
        return VysledekPripravy(prerusenych, umelych, propadlych, zahozenych, zaplacene, zahozenyVzhled)
    }

    private fun SqlDriver.dotazRetezec(sql: String): String? = executeQuery(
        null,
        sql,
        { c -> QueryResult.Value(if (c.next().value) c.getString(0) else null) },
        0,
    ).value

    /**
     * Klíče `nastaveni`, které `core` nezná ([ZnameKliceNastaveni]), se zahodí; známý klíč vzhledu účtenky s neplatnou
     * hodnotou se přepíše na výslovně prázdnou `T1` (ne smaže), ale počítá se zvlášť (docs/51). Vrací počty
     * (neznámé, vzhled).
     */
    private fun zahodNezname(d: SqlDriver): Pair<Int, Int> {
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
        val cizi = radky.filter { !ZnameKliceNastaveni.znamyKlic(it.first) }
        val neplatne = radky.filter {
            ZnameKliceNastaveni.znamyKlic(it.first) && !ZnameKliceNastaveni.platnaHodnota(it.first, it.second)
        }
        for ((klic, _) in cizi) d.execute(null, "DELETE FROM nastaveni WHERE klic = ?", 1) { bindString(0, klic) }
        // neplatný konec se přepíše na výslovně prázdný (`T1`), ne smaže: chybějící klíč by vrátil starou patičku;
        // jiný neplatný klíč vzhledu (bez záložní hodnoty) se smaže
        val prazdnyKonec = KodekVzhledu.zakodujText(emptyList())
        for ((klic, _) in neplatne) {
            if (klic == VzhledUctenkyDb.KLIC_KONEC) {
                d.execute(null, "UPDATE nastaveni SET hodnota = ? WHERE klic = ?", 2) {
                    bindString(0, prazdnyKonec)
                    bindString(1, klic)
                }
            } else {
                d.execute(null, "DELETE FROM nastaveni WHERE klic = ?", 1) { bindString(0, klic) }
            }
        }
        return cizi.size to neplatne.size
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

    /**
     * 4 QR rezervace `REZERVOVANO` → `PROPADLO` (`OBNOVA_ZALOHY`) s auditem; položky rezervace se smažou, **kromě**
     * rezervace s už zapsaným stiskem „Zaplaceno“ před restartem řady: její položky zůstanou a číslo, částka a čas se
     * vrátí v [zaplacene] („zaplaceno, zaevidujte“).
     */
    private fun PokladnaDb.propadniRezervace(d: SqlDriver, v: VstupPripravy, zaplacene: MutableList<ZaplacenaQr>): Int {
        val otevrene = ciselnaRadaQueries.otevrenaRezervace().executeAsList()
        for (o in otevrene) {
            val p = o.porad_cis
            // typ se porovnává parametrem z `Vycty.kt` (token typu patří jen do `AuditProdeje`/`Vycty`, kontrola Z17)
            val casStisku = d.executeQuery(
                null,
                "SELECT min(cas) FROM udalost WHERE typ = ? AND detail = ?",
                { c -> QueryResult.Value(if (c.next().value) c.getLong(0) else null) },
                2,
            ) {
                bindString(0, KOD_TYPU_QR_RESTART)
                bindString(1, "zaplaceno;porad=$p")
            }.value
            val zaplaceno = casStisku != null
            if (casStisku != null) zaplacene += ZaplacenaQr(p, o.celkem ?: o.castka_qr ?: 0L, casStisku)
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
            if (!zaplaceno) ciselnaRadaQueries.smazatRezervacniPolozky(p)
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
            // `umely=1`: pokus nevznikl odesláním (export ho nezapočítá do `pocet_pokusu`, historie ho označí)
            udalostQueries.zapsat(v.ted, TypUdalosti.PRERUSENY_POKUS, "pokus=$id;trzba=$t;zdroj=OBNOVA;umely=1")
        }
        return trzby.size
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

        /** `nastaveni.klic`: Z vyloučená podle `trezor=` zálohy, `rok:Z,…` (slučuje se při opakované obnově). */
        const val KLIC_VYLOUCENO = "obnova.vylouceno"

        private val PLATNA_POLOZKA = Regex("^20(2[6-9]|[3-9][0-9]):[1-9]$")
        private const val ROK_MIN = 2026

        /** `nastaveni.klic`: trezor při záloze nebyl dostupný, vyloučení je neúplné (volba Z žádá potvrzení). */
        const val KLIC_NEUPLNA = "obnova.neuplna"
    }
}
