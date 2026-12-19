@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.obnova

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.odesilani.EetOdesilacFactory
import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.OdpovediOnboardingu
import cz.ok3nko.pokladna.core.OdpovediVolby
import cz.ok3nko.pokladna.core.OtevreniParametry
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.RucniVylouceni
import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.core.UlozisteDb
import cz.ok3nko.pokladna.core.VarovaniUdaju
import cz.ok3nko.pokladna.core.VolbaZVysledek
import cz.ok3nko.pokladna.core.Zalozeni
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.platform.Hodiny
import cz.ok3nko.pokladna.core.platform.ParametryEet
import cz.ok3nko.pokladna.core.platform.PlanovacOdesilani
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.platform.UlozisteKlicu
import cz.ok3nko.pokladna.core.platform.ZarizeniTrezor
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.ulozisteDbProTesty
import cz.ok3nko.pokladna.core.zaloha.ObnovaZalohy
import cz.ok3nko.pokladna.core.zaloha.VytvorenaZaloha
import cz.ok3nko.pokladna.core.zaloha.ZalohaVysledek
import cz.ok3nko.pokladna.export.CteniSouboru
import cz.ok3nko.pokladna.export.FakeSouboryExportu
import cz.ok3nko.pokladna.pozadi.RelaceDb
import cz.ok3nko.pokladna.pozadi.StavRelace
import cz.ok3nko.pokladna.prostredi.PovolenaDb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import java.io.File
import java.util.UUID
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * Obnova v PRODUKCI na zařízení (docs/43 kap. 2.4, 6.3, API 31) s vlastním malým fake trezorem (`podporujeStavRady`,
 * stavy řady) a **fake sítí** (odesílač vždy vyhodí, nic neodejde na FS). Skutečná záloha z PRODUKČNÍ DB, jejíž trezor
 * byl při záloze nedostupný → výsledek → rozhodnutí `OBNOVA` bez nabídky „původní telefon“ → volba Z je neúplná a jde
 * jen s potvrzením → rozhodnutí zmizí. Jistič PRODUKCE v `core` splňuje fake trezor (`produkcni = true`, jako testy
 * `core`); pojistka prostředí aplikace (`OvereneProstredi`) se nezapojuje, protože test staví `RelaceDb` přímo.
 *
 * **Nejde zde:** prodej a zaplacená QR po volbě Z. Prodej v PRODUKCI je zavřený bránou B-2 (`HakyOtevreni` je v `core`
 * `internal`) a bránu obejít nelze; tuto část kryjí testy `core` (`ObnovaCislaTest`, `ProdejService`) a ruční scénář.
 */
class ObnovaProdukceAndroidTest {
    private val ctx: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val koren = File(ctx.noBackupFilesDir, "obnova-prod-test-" + UUID.randomUUID())
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val prod = PovolenaDb(EetEnvironment.PRODUKCE, RezimDb.PLNY)

    @AfterTest
    fun uklid() {
        scope.cancel()
        koren.deleteRecursively()
    }

    private object Hodinky : Hodiny {
        override fun ted(): Long = System.currentTimeMillis() / MS
        override fun monotonicMs(): Long = System.nanoTime() / NS_NA_MS
    }

    /** Malý fake trvalého trezoru zařízení: značka instalace a stavy řady (`podporujeStavRady = true`). */
    private class FakeTrezorProdukce : ZarizeniTrezor {
        private val znacky = mutableMapOf<EetEnvironment, String>()
        private val stavy = mutableMapOf<Pair<Int, Int>, Long>()

        /** `true` = čtení stavů řady selže (trezor zálohovaného telefonu byl při záloze nedostupný). */
        @Volatile
        var stavyNedostupne = false

        override val produkcni: Boolean = true
        override val podporujeStavRady: Boolean = true

        override fun znackaInstalace(prostredi: EetEnvironment): Trezor<String> =
            znacky[prostredi]?.let { Trezor.Nalezeno(it) } ?: Trezor.Chybi

        override fun ulozZnackuInstalace(prostredi: EetEnvironment, uuid: String): Boolean {
            znacky[prostredi] = uuid
            return true
        }

        override fun stavyRady(prostredi: EetEnvironment): Trezor<List<StavRady>> =
            if (stavyNedostupne) {
                Trezor.Nedostupny(KOD_NEDOSTUPNY)
            } else {
                Trezor.Nalezeno(stavy.map { (k, p) -> StavRady(k.first, k.second, p) })
            }

        override fun ulozStavRady(prostredi: EetEnvironment, stav: StavRady): Boolean {
            val k = stav.rok to stav.z
            stavy[k] = maxOf(stavy[k] ?: 0L, stav.posledni)
            return true
        }

        override fun casFs(prostredi: EetEnvironment): Trezor<Long> = Trezor.Chybi
        override fun ulozCasFs(prostredi: EetEnvironment, cas: Long): Boolean = false
        override fun existujeAlias(alias: String, instalace: String): Trezor<Boolean> = Trezor.Nalezeno(false)
    }

    private object PlanovacNic : PlanovacOdesilani {
        override fun naplanuj(prostredi: EetEnvironment, nejdrive: Duration) = Unit
        override fun naplanujUpozorneni(prostredi: EetEnvironment, cas: Long) = Unit
        override fun zrusUpozorneni(prostredi: EetEnvironment) = Unit
    }

    private fun parametry(uloziste: UlozisteDb, trezor: ZarizeniTrezor, zalozeni: Zalozeni) = OtevreniParametry(
        prostredi = EetEnvironment.PRODUKCE,
        rezim = RezimDb.PLNY,
        uloziste = uloziste,
        trezor = trezor,
        hodiny = Hodinky,
        zalozeni = zalozeni,
        eet = ParametryEet(
            // fake síť: odesílač se nikdy nevytvoří, nic neodejde na FS
            EetOdesilacFactory { error("síť v testu není") },
            UlozisteKlicu { _, _, _ -> error("podpis se v tomto testu nepoužije") },
            PlanovacNic,
            VERZE,
        ),
    )

    private fun noveUloziste(nazev: String): UlozisteDb =
        ulozisteDbProTesty(ctx, File(koren, nazev).also { check(it.mkdirs()) })

    /** PRODUKČNÍ zdroj: založená pokladna s Z z volby; pak trezor „nedostupný“ a záloha. Vrací zálohu a Z zdroje. */
    private suspend fun zalohaZProdukce(): Pair<VytvorenaZaloha, Int> {
        val trezor = FakeTrezorProdukce()
        val ok = PokladnaCore.otevri(parametry(noveUloziste("zdroj"), trezor, Zalozeni.ZALOZIT))
        val core = assertIs<OtevreniVysledek.Ok>(ok).core
        val r = core.rozhodnutiZarizeni.value
        val volba = assertIs<VolbaZVysledek.Volba>(
            if (r != null) core.nactiVolbuZ(r, RucniVylouceni()) else core.nactiVolbuZ(RucniVylouceni()),
        )
        val z = volba.volnaZ.first()
        val zmena = core.konfigurace.zalozPokladnu(
            volba = volba,
            udaje = UdajePokladny(EIC, 1, "MOBIL-TEST", 2_000),
            z = z,
            onboarding = OdpovediOnboardingu(drivePouzivano = false, rucne = RucniVylouceni()),
            potvrzenaVarovani = VarovaniUdaju.entries.toSet(),
        )
        assertIs<ZmenaZVysledek.Zmeneno>(zmena)
        trezor.stavyNedostupne = true
        val v = assertIs<ZalohaVysledek.Ok<VytvorenaZaloha>>(core.zaloha.vytvor())
        core.zavri()
        return v.hodnota to z
    }

    private suspend fun SpravceObnovy.cekejNa(podminka: (StavObnovy) -> Boolean): StavObnovy {
        val zacatek = TimeSource.Monotonic.markNow()
        while (!podminka(stav.value)) {
            check(zacatek.elapsedNow() < LIMIT) { "obnova nedošla do cílového stavu: ${stav.value}" }
            delay(POLL_MS)
        }
        return stav.value
    }

    @Test
    fun zeSkutecneProdukcniZalohyKNoveVolbeZSPotvrzenimNeuplneVolby() = runBlocking<Unit> {
        val (zaloha, zZdroje) = zalohaZProdukce()
        val cil = noveUloziste("cil")
        val trezor = FakeTrezorProdukce()
        val relace = RelaceDb(setOf(prod), true, scope, null) { _, zalozeni ->
            PokladnaCore.otevri(parametry(cil, trezor, zalozeni))
        }

        // nový telefon bez evidence: PRODUKCE se nezakládá (zakládal by onboarding), žádná DB
        relace.znovuOtevrit()
        assertIs<StavRelace.ZadnaDb>(relace.stav.value)

        val soubory = FakeSouboryExportu().also { it.cteni = { CteniSouboru.Ok(zaloha.bajty.copyOf()) } }
        val obnova = ObnovaPristupCore(ObnovaZalohy.vytvor(cil, EetEnvironment.PRODUKCE, Hodinky, VERZE))
        val spravce = SpravceObnovy(obnova, soubory, relace, scope)
        spravce.vybrano(umisteni())
        val nahled = assertIs<StavObnovy.Nahled>(spravce.cekejNa { it is StavObnovy.Nahled || it is StavObnovy.Chyba })
        // trezor při záloze nedostupný: vyloučení Z je neúplné
        assertTrue(nahled.nahled.trezorNedostupny)
        spravce.obnov(udajeSpravne = nahled.nahled.casTelefonuDoUvahy.not())
        val hotovo = assertIs<StavObnovy.Hotovo>(spravce.cekejNa { it is StavObnovy.Hotovo || it is StavObnovy.Chyba })
        assertTrue(hotovo.produkce)

        // výsledek → rozhodnutí OBNOVA, nikdy „původní telefon“; prodej stojí do volby
        val core = assertNotNull(relace.otevrena(EetEnvironment.PRODUKCE))
        val r = assertNotNull(core.rozhodnutiZarizeni.value)
        assertEquals(DuvodRozhodnuti.OBNOVA, r.duvod)
        assertFalse(r.puvodniTelefonPovolen)

        // volba Z: Z zdroje se nenabízí, volba je kvůli nedostupnému trezoru neúplná
        val volba = assertIs<VolbaZVysledek.Volba>(core.nactiVolbuZ(r, RucniVylouceni()))
        assertFalse(zZdroje in volba.volnaZ)
        assertFalse(volba.uplne)
        assertNull(volba.navrhZ())
        val z = volba.volnaZ.first()
        val idPokl = "MOBIL-TEST"

        // neúplná volba bez potvrzení nejde, s potvrzením ano
        val bez = core.zvolZ(volba, z, idPokl, OdpovediVolby(puvodniProdava = null, potvrzeniNeuplne = false))
        assertEquals(ZmenaZVysledek.VyzadujePotvrzeni, bez)
        assertNotNull(core.rozhodnutiZarizeni.value)
        val s = core.zvolZ(volba, z, idPokl, OdpovediVolby(puvodniProdava = null, potvrzeniNeuplne = true))
        assertIs<ZmenaZVysledek.Zmeneno>(s)
        assertNull(core.rozhodnutiZarizeni.value)
        core.zavri()
    }

    private companion object {
        const val VERZE = 1
        const val EIC = "CZ12345678"
        const val KOD_NEDOSTUPNY = 7
        const val MS = 1000L
        const val NS_NA_MS = 1_000_000L
        const val POLL_MS = 50L
        val LIMIT = 60.seconds
    }
}
