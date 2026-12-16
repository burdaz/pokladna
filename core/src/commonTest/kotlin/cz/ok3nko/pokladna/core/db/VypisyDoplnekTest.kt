package cz.ok3nko.pokladna.core.db

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.StaticConfig
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniParametry
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.Zalozeni
import cz.ok3nko.pokladna.core.platform.FakeHodiny
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.platform.ZarizeniTrezor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Kontrakt výpisů (docs/22 kap. 2.1, bz pož. 5) pro **všechny** výsledky, upozornění a výjimky
 * otevření a pro logy otevření (CLAUDE.md: nelogovat cesty, instalaci, značky). Doplněk `VypisyTest`.
 */
class VypisyDoplnekTest {
    private class Zachyt : LogWriter() {
        val zaznamy = mutableListOf<String>()
        override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) {
            zaznamy += "$severity $tag $message ${throwable?.stackTraceToString() ?: ""}"
        }
    }

    private val instalace = "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee"
    private val znacka = "99999999-8888-7777-6666-555555555555"

    private fun overText(t: String, zakazane: List<String>) {
        for (z in zakazane) assertFalse(t.contains(z), "výpis obsahuje citlivou hodnotu: $t")
    }

    @Test
    fun vsechnyVysledkyUpozorneniAVyjimky() = sCore { adresar ->
        val n = listOf(NeshodaPragmy("synchronous", "2", "1"))
        val objekty: List<Any> = listOf(
            OtevreniVysledek.NedostupnaDoOdemceni,
            OtevreniVysledek.ChybaIo(10),
            OtevreniVysledek.NovejsiSchema(9),
            OtevreniVysledek.MigraceSelhala(1, 2),
            OtevreniVysledek.NesouladProstredi(EetEnvironment.PRODUKCE),
            OtevreniVysledek.NesouladRezimu(RezimDb.JEN_OVERENI),
            OtevreniVysledek.NevhodnaPlatforma(n),
            OtevreniVysledek.NeocekavanaChyba("IllegalStateException"),
            UpozorneniPriOtevreni.NedokoncenaQr("2601000001", 1, 100, 200),
            UpozorneniPriOtevreni.PrerusenePokusy(2),
            UpozorneniPriOtevreni.Migrace(1, 2, SouborDb(EetEnvironment.PRODUKCE).snimek(1, 1).nazev),
            UpozorneniPriOtevreni.PoskozeniNepotvrzeno(true),
            Trezor.Nalezeno(znacka),
            Trezor.Nedostupny(-25308),
            PoskozenaDbException(DuvodPoskozeni.KONTROLA),
            NovejsiSchemaException(9, 1),
            NesouladProstrediException(EetEnvironment.PLAYGROUND),
            NesouladRezimuException(RezimDb.PLNY),
            NeshodaPragmatException(n),
            NeshodaPragmatZapisException(n),
            ZalozeniZakazanoException(),
            ChybaMistaException(),
            DbZavrenaException(),
            SqliteKodException(11),
            MigraceException(1, 2, SqliteKodException(13)),
            Priznak(StavPriznaku.ODKLADANI, 5, 2, DuvodPoskozeni.HLAVICKA, 5).text(),
            SouborDb(EetEnvironment.PLAYGROUND).odlozeny(5, 2),
            SouborDb(EetEnvironment.PLAYGROUND).snimekTmp(1, 1),
            DbInfoCteni("PRODUKCE", "PLNY", instalace),
            ParametryDb(EetEnvironment.PRODUKCE, RezimDb.PLNY, instalace, 1),
            platforma.uloziste(adresar),
            Otevirac(adresar).uloziste(),
        )
        for (o in objekty) {
            val t = o.toString() + ((o as? Throwable)?.stackTraceToString() ?: "")
            overText(t, listOf(adresar, instalace, znacka))
        }
    }

    /**
     * Logy otevření přes řadu výsledků (Ok, migrace, poškození, I/O, nesoulad, neočekávaná chyba
     * trezoru se zprávou obsahující cestu): žádná cesta, instalace ani značka.
     */
    @Test
    fun logyOtevreniBezCitlivychHodnot() = sCore { adresar ->
        val zachyt = Zachyt()
        val logger = Logger(StaticConfig(minSeverity = Severity.Verbose, logWriterList = listOf(zachyt)))
        val zakazane = mutableListOf(adresar, znacka)
        val o = Otevirac(adresar, logger = logger)
        o.trezor.znacka = Trezor.Nalezeno(znacka)
        // Ok + migrace
        pripravDb(adresar) { t -> t.trzba() }
        val c = o.ok(
            haky = HakyOtevreni(verze = 2, migrace = { d, _, _ ->
                d.execute(null, "CREATE TABLE test_v2 (a INTEGER)", 0)
            }),
        )
        zakazane += c.driver.dbInfo().instalace
        c.zavri()
        // nesoulad režimu, novější schéma
        o.otevri(rezim = RezimDb.JEN_OVERENI)
        o.otevri(haky = HakyOtevreni(verze = 1))
        // poškození → odložení, pak Chybi
        val a2 = cesta(adresar, "pod")
        platforma.mkdir(a2)
        platforma.zapis(cesta(a2, SouborDb(EetEnvironment.PRODUKCE).nazev), deterministickeBajty(4096, 3))
        val o2 = Otevirac(a2, logger = logger)
        o2.otevri(EetEnvironment.PRODUKCE, zalozeni = Zalozeni.NEZAKLADAT)
        o2.otevri(EetEnvironment.PRODUKCE, zalozeni = Zalozeni.NEZAKLADAT)
        o2.ok(EetEnvironment.PRODUKCE)
        // I/O: nepřístupný adresář
        val a3 = cesta(adresar, "zamceny")
        platforma.mkdir(a3)
        platforma.chmod(a3, 0)
        try {
            Otevirac(a3, logger = logger).otevri()
        } finally {
            platforma.chmod(a3, 0x1C0)
        }
        // docs/24 nález 14: výjimka trezoru se zprávou s cestou → Nedostupny(KOD_VYJIMKA_TREZORU), otevření pokračuje
        val zlyTrezor = object : ZarizeniTrezor {
            override fun znackaInstalace(prostredi: EetEnvironment): Trezor<String> =
                throw IllegalStateException("Keychain $adresar/$znacka")
            override fun ulozZnackuInstalace(prostredi: EetEnvironment, uuid: String) =
                throw IllegalStateException("Keychain $adresar/$znacka")
            override val podporujeStavRady = true
            override val produkcni = true
            override fun stavyRady(prostredi: EetEnvironment): Trezor<List<StavRady>> =
                throw IllegalStateException("Keychain $adresar/$znacka")
            override fun ulozStavRady(prostredi: EetEnvironment, stav: StavRady) = false
            override fun casFs(prostredi: EetEnvironment): Trezor<Long> = Trezor.Chybi
            override fun ulozCasFs(prostredi: EetEnvironment, cas: Long) = false
            override fun existujeAlias(alias: String, instalace: String): Trezor<Boolean> =
                throw IllegalStateException("Keychain $adresar/$znacka")
        }
        for (prostredi in EetEnvironment.entries) {
            val rt = PokladnaCore.otevri(
                OtevreniParametry(
                    prostredi,
                    RezimDb.PLNY,
                    platforma.uloziste(cesta(adresar, "trezor")),
                    zlyTrezor,
                    FakeHodiny(),
                    Zalozeni.ZALOZIT,
                    cz.ok3nko.pokladna.core.fronta.FakeEet().parametry,
                    logger = logger,
                ),
            )
            val c2 = assertIs<OtevreniVysledek.Ok>(rt, "$prostredi").core
            zakazane += c2.driver.dbInfo().instalace
            overText(rt.toString(), zakazane)
            c2.zavri()
        }
        // [Q10 A]: neočekávaná chyba se zprávou obsahující cestu → NeocekavanaChyba(typ) bez zprávy
        val zlaTovarna = Otevirac(cesta(adresar, "q10"), logger = logger)
        zlaTovarna.tovarna = { f ->
            object : DriverFactory by f {
                override fun otevri(soubor: SouborDb, sprava: SpravaSchematu, priPoskozeni: () -> Unit) =
                    throw IllegalStateException("Driver $adresar/$znacka")
            }
        }
        platforma.mkdir(cesta(adresar, "q10"))
        val r = zlaTovarna.otevri()
        assertEquals(OtevreniVysledek.NeocekavanaChyba("IllegalStateException"), r)
        overText(r.toString(), zakazane)
        assertTrue(zachyt.zaznamy.size >= 6, "málo záznamů: ${zachyt.zaznamy.size}")
        for (z in zachyt.zaznamy) overText(z, zakazane)
    }
}
