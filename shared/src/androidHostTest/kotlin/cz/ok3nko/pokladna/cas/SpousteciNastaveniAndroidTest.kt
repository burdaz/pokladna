package cz.ok3nko.pokladna.cas

import cz.ok3nko.pokladna.di.PlatformaDb
import cz.ok3nko.pokladna.di.platformniModulPovoleno
import cz.ok3nko.pokladna.prostredi.DuvodBlokace
import cz.ok3nko.pokladna.prostredi.ID_LADICI
import cz.ok3nko.pokladna.prostredi.OvereneProstredi
import cz.ok3nko.pokladna.prostredi.StavStartu
import cz.ok3nko.pokladna.prostredi.VstupyPojistky
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame

class SpousteciNastaveniAndroidTest {
    private val platformaDb = PlatformaDb({ error("bez I/O") }, { error("bez I/O") })
    private val povoleno = OvereneProstredi.vyhodnot(VstupyPojistky(ladiciBinarka = true, idAplikace = ID_LADICI))

    @Test
    fun grafPovolenoDostaneAndroidSpoustec() {
        val app = koinApplication {
            modules(platformniModulPovoleno(povoleno, platformaDb, listOf(modulNastaveniCasu())))
        }
        try {
            assertIs<SpousteciNastaveniAndroid>(app.koin.getOrNull<SpousteciNastaveni>())
        } finally {
            app.close()
        }
    }

    @Test
    fun grafZablokovanoSpousteceNema() {
        val blokovano = StavStartu.Zablokovano(DuvodBlokace.entries.first(), "?")
        val app = koinApplication {
            modules(platformniModulPovoleno(blokovano, platformaDb, listOf(modulNastaveniCasu())))
        }
        try {
            assertNull(app.koin.getOrNull<SpousteciNastaveni>())
        } finally {
            app.close()
        }
    }

    @Test
    fun dodatecnyModulPlatformniPrebije() {
        val fake = object : SpousteciNastaveni {
            override val lzeOtevrit = true
            override val navod = NavodCasu.ANDROID

            override fun otevriNastaveniCasu(kontext: Any?) = true
        }
        val dodatecne = module { single<SpousteciNastaveni> { fake } }
        // platformní vazba je před dodatečnými moduly (jako v `startPokladnaDi`)
        val app = koinApplication {
            modules(platformniModulPovoleno(povoleno, platformaDb, listOf(modulNastaveniCasu(), dodatecne)))
        }
        try {
            assertSame(fake, app.koin.get<SpousteciNastaveni>())
        } finally {
            app.close()
        }
    }

    @Test
    fun bezActivityContextuNevyhodiAVratiFalse() {
        assertFalse(SpousteciNastaveniAndroid().otevriNastaveniCasu(null))
        assertFalse(SpousteciNastaveniAndroid().otevriNastaveniCasu("neni kontext"))
    }
}
