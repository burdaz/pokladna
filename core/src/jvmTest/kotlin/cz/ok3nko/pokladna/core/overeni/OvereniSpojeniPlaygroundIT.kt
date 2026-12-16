package cz.ok3nko.pokladna.core.overeni

import cz.ok3nko.eet.api.EetEnvironment.PLAYGROUND
import cz.ok3nko.eet.certifikat.AliasKlice
import cz.ok3nko.eet.crypto.P12Loader
import cz.ok3nko.eet.odesilani.ktorEetOdesilacFactory
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.pripravDb
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.fronta.FakePlanovac
import cz.ok3nko.pokladna.core.fronta.NastaveniFronty
import cz.ok3nko.pokladna.core.fronta.udalostiTypu
import cz.ok3nko.pokladna.core.platform.ParametryEet
import cz.ok3nko.pokladna.core.platform.UlozisteKlicu
import java.io.File
import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/**
 * Skutečná ověřovací zpráva na playground FS přes `core.overeni.overSpojeni()` (DB `JEN_OVERENI`, certifikát z
 * testovacího `.p12`). Jen ručně a z české sítě (playground nepřijímá spojení z cloudových CI):
 *
 *     EET_PLAYGROUND=1 ./gradlew :core:jvmTest --tests '*OvereniSpojeniPlaygroundIT*'
 *
 * Bez `EET_PLAYGROUND=1` se test přeskočí. `.p12` a heslo čte test jako `PlaygroundIT` v `eet` (cesta od modulu).
 */
class OvereniSpojeniPlaygroundIT {
    private val dir = File("../docs/zdroje/oficialni/rozbalene/CAEET_Playground_2026_v1")

    @Test
    fun overovaciZpravaNaPlaygroundVratiKod0() = sCore { a ->
        if (System.getenv("EET_PLAYGROUND") != "1") {
            println("PŘESKOČENO: nastavte EET_PLAYGROUND=1")
            return@sCore
        }
        val pw = File(dir, "password_pokladni_cert_playground.txt")
        val p12 = File(dir, "CA_EET-Playground-CZ00000019.p12")
        check(pw.exists() && p12.exists()) { "Chybí testovací p12 v $dir" }
        val nacteny = P12Loader.load(p12.readBytes(), pw.readText().trim())
        val signer = nacteny.signer
        val der = signer.certificateDer
        val otisk = MessageDigest.getInstance("SHA-256").digest(der).joinToString("") { "%02x".format(it) }
        val alias = AliasKlice.pro(PLAYGROUND, otisk)
        val eic = nacteny.eic ?: "CZ00000019"

        pripravDb(a, PLAYGROUND, RezimDb.JEN_OVERENI) { t ->
            t.pokladna()
            t.db.konfiguraceQueries.upravitPokladnu(eic, PG_ID_JEDNOTKY, "TEST1", MEZNI_DOBA_MS, t.cas)
            t.db.certifikatQueries.vlozit(
                alias, der, otisk, "CN=Test", null, "CN=Vydavatel", null, null, null,
                PLATNY_OD, PLATNY_DO, t.cas, 0,
            )
            t.aktivujCertifikat(t.d.dotazLong("SELECT id FROM certifikat")!!)
        }
        val o = Otevirac(a)
        o.eet = ParametryEet(
            ktorEetOdesilacFactory(setOf(PLAYGROUND)),
            UlozisteKlicu { _, _, _ -> signer },
            FakePlanovac(),
            1,
        )
        o.fronta = NastaveniFronty()
        val c = assertIs<OtevreniVysledek.Ok>(o.otevri(PLAYGROUND, RezimDb.JEN_OVERENI)).core

        val v = realne(60.seconds) { c.overeni.overSpojeni() }
        println("Výsledek ověření spojení: $v")
        assertIs<VysledekOvereniSpojeni.Ok>(v)
        val audit = c.udalostiTypu("OVERENI_SPOJENI").single()
        assertTrue(audit.startsWith("vysledek=OK;kod=0;cert="), audit)
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM trzba"))
    }

    private companion object {
        const val PG_ID_JEDNOTKY = 181L
        const val MEZNI_DOBA_MS = 10_000L
        const val PLATNY_OD = 1_700_000_000L
        const val PLATNY_DO = 1_900_000_000L
    }
}
