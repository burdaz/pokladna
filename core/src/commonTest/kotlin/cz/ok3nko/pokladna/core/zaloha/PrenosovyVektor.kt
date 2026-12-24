package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.ParametryDb
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.SouborDb
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.VYTVORENO
import cz.ok3nko.pokladna.core.db.otevriDb
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.pouzij
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.StavPokusu
import kotlin.io.encoding.Base64

/**
 * Přenosový vektor zálohy (docs/53 kap. 5, kontrolor EET): záloha PLAYGROUNDU z JVM přes `BaleniZip` s pevnými
 * hodinami ([CAS_ZALOHY]) a `aplikace = 300` (0.3.0), commitnutá jako Base64 v [PrenosovyVektorV1]. Ověřuje směr
 * Android → iPhone: záloha z `BaleniZip` jde obnovit na iPhonu (stejný formát, stejná Data). Obrácený směr (záloha
 * z iPhonu obnovená na Androidu) je ruční test (docs/53 kap. 11.2, 11.3).
 *
 * Obsah evidence ([napln]): (1) potvrzená tržba s POK, (2) storno s vazbou na ni (`CEKA`), (3) tržba `CEKA` **bez
 * pokusu** (`prvni_zaslani` ještě nebylo; po obnově odejde jako opakování), (4) rozpracovaná QR rezervace (po obnově
 * `PROPADLO`). Smyšlená data, žádné reálné EIČ ani IBAN.
 *
 * **Generování** (jen při vědomé změně obsahu, autor): `POKLADNA_VEKTOR=1 tools/claude/gradle.sh :core:jvmTest
 * --tests '*PrenosovyVektorGenerator*' --rerun` (`PrenosovyVektorGeneratorTest`). Generátor je reprodukovatelný: pevné
 * hodiny, `instalace`, UUID pokusu, id zálohy i čas položek; bajty ZIPu závisí jen na verzi SQLite a zlib v JDK.
 */
internal object PrenosovyVektor {
    const val APLIKACE = 300
    const val INSTALACE = "6f1e2d3c-4b5a-4968-8776-a5b4c3d2e1f0"
    const val ID_ZALOHY = "0c8b7a69-5847-4362-a514-0f1e2d3c4b5a"
    const val UUID_POTVRZENA = "3d1f0e2c-4b5a-4968-8776-112233445566"
    val PG = EetEnvironment.PLAYGROUND

    /** Čísla dokladů a id tržeb ve zdrojové evidenci. */
    class Cisla(val potvrzena: Long, val storno: Long, val ceka: Long, val rezervace: String)

    fun zip(): ByteArray = Base64.decode(PrenosovyVektorV1.CASTI.joinToString(""))

    /** Evidence vektoru do prázdné DB PLAYGROUNDU. */
    fun napln(t: TestDb): Cisla {
        t.pokladna()
        t.vloz("prodejce", t.prodejceRadek())
        vlozCertifikat(t)
        val predvolba = t.predvolba()
        // (1) potvrzená tržba: pokus s pevným UUID → PRIJATO s POK → POTVRZENA
        val potvrzena = t.trzba()
        t.polozka(potvrzena, predvolbaId = predvolba)
        t.db.pokusQueries.zahajit(potvrzena, UUID_POTVRZENA, 1, t.cas, Spoustec.PRODEJ, 0, t.certPokusu)
        val pokus = t.maxId("pokus_odeslani")
        val pok = t.pokProstredi(UUID_POTVRZENA)
        t.ukonci(pokus, StavPokusu.PRIJATO, pok = pok, datPrij = t.cas)
        t.db.trzbaQueries.potvrdit(pok, t.cas, potvrzena)
        // (2) storno s vazbou, (3) CEKA bez pokusu, (4) otevřená QR rezervace
        val storno = t.storno(potvrzena, -5000)
        val ceka = t.trzba(celkem = 12_340)
        t.polozka(ceka)
        val rezervace = t.rezervace(castkaQr = 4_500, predvolbaId = predvolba)
        return Cisla(potvrzena, storno, ceka, rezervace)
    }

    /** Zdrojová DB vektoru v [adresar] (zavřená, ne ve WAL jako po `VACUUM INTO`) s pevnou instalací. */
    fun pripravDb(adresar: String): Cisla {
        var c: Cisla? = null
        otevriDb(platforma.tovarna(adresar), ParametryDb(PG, RezimDb.PLNY, INSTALACE, VYTVORENO)).pouzij { d ->
            c = napln(TestDb(d, PG))
        }
        platforma.naNeWal("$adresar/${SouborDb(PG).nazev}")
        return checkNotNull(c)
    }

    /** Manifest vektoru k DB s otiskem [otisk]. */
    fun manifest(otisk: OtiskSouboru): ByteArray = ManifestZalohy(
        id = ID_ZALOHY,
        vytvoreno = CAS_ZALOHY,
        prostredi = "PLAYGROUND",
        rezim = "PLNY",
        aplikace = APLIKACE,
        schema = cz.ok3nko.pokladna.core.db.PokladnaDb.Schema.version,
        dbBajtu = otisk.bajtu,
        dbSha256 = otisk.sha256,
        odlozeneDb = 0,
        trezorStav = TrezorStavZalohy.CHYBI,
        trezor = emptyList(),
    ).zapis()
}
