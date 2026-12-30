package cz.ok3nko.pokladna.zkouska

import cz.ok3nko.eet.epochSecondsNow
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.db.ZnackaZkousky
import cz.ok3nko.pokladna.core.db.drziZkusebniInstanci
import cz.ok3nko.pokladna.core.db.ulozisteDb
import cz.ok3nko.pokladna.core.db.ulozisteDbZkousky
import cz.ok3nko.pokladna.core.db.ulozisteZnackyZkousky
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.NovaPolozka
import cz.ok3nko.pokladna.core.platform.systemoveHodiny
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.di.FalesnyTrezor
import cz.ok3nko.pokladna.di.NAZEV_SCOPE_APLIKACE
import cz.ok3nko.pokladna.di.PlatformaPozadi
import cz.ok3nko.pokladna.di.platformniModulPovoleno
import cz.ok3nko.pokladna.di.zakladniModulIos
import cz.ok3nko.pokladna.pozadi.PG
import cz.ok3nko.pokladna.pozadi.PlanovacBgTask
import cz.ok3nko.pokladna.pozadi.RelaceDb
import cz.ok3nko.pokladna.pozadi.StavRelace
import cz.ok3nko.pokladna.pozadi.ZaznamOznameni
import cz.ok3nko.pokladna.pozadi.ZaznamUloh
import cz.ok3nko.pokladna.prostredi.modulyGrafu
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.koin.core.Koin
import org.koin.core.KoinApplication
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.koinApplication
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Ostrá část aplikace (ladicí PLAYGROUND bez certifikátu, takže bez sítě) se skutečnou DB a s řízením zkoušky jako
 * v `startPokladnaDi`. Náhradou je jen to, co by sahalo na systém: popředí, plán úloh a Keychain.
 *
 * @param globalni jako v aplikaci přes `startKoin`
 * @param pojistka `false` = pojistka prostředí zkoušku nepovolí (`vytvorBeh` vrátí `null`); volá se mimo hlavní vlákno
 * @param hlavni náhrada za `Dispatchers.Main`
 */
internal class OstryGrafIos(
    private val globalni: Boolean = false,
    pojistka: () -> Boolean = { true },
    hlavni: CoroutineDispatcher = Dispatchers.Default.limitedParallelism(1),
) {
    private val hodiny = systemoveHodiny()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Společné oběma grafům; viditelné, takže zkouška si DB otevře hned po spuštění. */
    val popredi = RizenePopredi(viditelne = true)
    val ulohy = ZaznamUloh()
    val planovac = PlanovacBgTask(ulohy, ZaznamOznameni(), setOf(PG), ::epochSecondsNow, { false }, null)

    private val operace = OperaceZkouskyIos(
        znacka = { ZnackaZkousky(ulozisteZnackyZkousky()) },
        evidence = EvidenceZkouskyCore(zkouska = ::ulozisteDbZkousky, ostra = ::ulozisteDb),
        vytvorBeh = {
            if (pojistka()) novyZkusebniBeh(popredi = popredi, hodiny = hodiny, hlavni = hlavni) else null
        },
        popredi = popredi.stav,
        hodiny = hodiny,
        scope = scope,
        logger = null,
        hlavni = hlavni,
    )
    val prepinac = PrepinacZkouskyOstry(operace)

    private val platforma = PlatformaPozadi(
        ulozisteDb = ::ulozisteDb,
        trezor = { FalesnyTrezor },
        hodiny = hodiny,
        stavPopredi = popredi,
        pozadi = planovac,
        verzeAplikace = { 1 },
        produkcePovolena = false,
        prepinacZkousky = prepinac,
        behZkousky = operace,
    )

    val app: KoinApplication = stavHlavni().let { stav ->
        val moduly = modulyGrafu(stav) + zakladniModulIos(null) +
            platformniModulPovoleno(stav, platforma, dodatecneModuly())
        if (globalni) startKoin { modules(moduly) } else koinApplication { modules(moduly) }
    }
    val koin: Koin get() = app.koin
    val relace: RelaceDb get() = koin.get()

    /** Otevře ostrou DB a založí v ní pokladnu, ať jde prodávat. */
    suspend fun otevri(): PokladnaCore {
        val core = assertIs<OtevreniVysledek.Ok>(relace.znovuOtevrit()).core
        val zdroje = ZdrojeUkazkovychDatCore(core.konfigurace, core.nastaveni, core.predvolby)
        assertTrue(zalozUkazkovaData(core.prostredi, zdroje))
        return core
    }

    suspend fun zacniZkousku(nova: Boolean = true): ZkusebniBeh {
        assertEquals(VysledekOtevreni.OTEVRENA, prepinac.otevri(nova, kontext = null))
        return assertNotNull(operace.beh.value)
    }

    /** Ukončí zkoušku tak, jak to dělá začátek další: bez čekání na otevření. */
    suspend fun ukonciZkousku() = assertTrue(operace.ukonciProces(), "zkušební DB se neuvolnila")

    /** Konec zkoušky doběhl: registr je volný a graf zavřený. */
    suspend fun cekejNaUvolneni(b: ZkusebniBeh) =
        cekejAz("uvolnění zkoušky") { b.zavreny && !ulozisteDbZkousky().drziZkusebniInstanci() }

    suspend fun zavri() {
        operace.ukonciProces()
        relace.zavriKvuliKonci()
        koin.get<CoroutineScope>(NAZEV_SCOPE_APLIKACE).cancel()
        scope.cancel()
        if (globalni) stopKoin() else app.close()
    }
}

/** Jádro zkušebního grafu, jakmile si ho běh sám otevře. */
internal suspend fun ZkusebniBeh.cekejNaJadro(): PokladnaCore {
    val stav = koin.get<RelaceDb>().stav
    cekejAz("otevření zkušební DB") { stav.value is StavRelace.Otevreno || stav.value is StavRelace.Chyba }
    return assertIs<StavRelace.Otevreno>(stav.value).core
}

internal val KAVA = listOf(NovaPolozka("Káva", 1_000, Halere(4_500), Halere(4_500)))
internal val CENA_KAVY = Halere(4_500)

internal suspend fun PokladnaCore.prodejKavu() {
    assertIs<ProdejVysledek.Ok<*>>(prodej.prodejHotove(KAVA, CENA_KAVY))
}

/** Počet tržeb podle fronty (bez certifikátu všechny čekají). */
internal suspend fun PokladnaCore.pocetTrzeb(): Int {
    assertEquals(ZdraviDb.OK, zdravi.value)
    return fronta.aktualniStav().cekajici
}
