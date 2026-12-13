package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.platform.Trezor
import kotlin.test.Test
import kotlin.test.assertFalse

/** Kontrakt výpisů (docs/22 kap. 2.1, bz pož. 5): bez cesty, instalace a značky. */
class VypisyTest {
    @Test
    fun vypisyBezCitlivychHodnot() = sCore { adresar ->
        val instalace = "11111111-2222-3333-4444-555555555555"
        val c = Otevirac(adresar).ok()
        val texty = listOf(
            Trezor.Nalezeno(instalace),
            OtevreniVysledek.Ok(c, c.upozorneni.value),
            OtevreniVysledek.Poskozena(SouborDb(EetEnvironment.PRODUKCE).odlozeny(1, 1).nazev, true),
            OtevreniVysledek.Chybi(listOf("pokladna-produkce.db.poskozena-1"), false),
            UpozorneniPriOtevreni.OdlozeneDb(listOf("pokladna-produkce.db.poskozena-1")),
            ChybaSouboruException(13, "POSIX", true),
            ChybaSouboruException.symlink(),
            MigraceException(1, 2, IllegalStateException("x")),
            DbInfoCteni("PLAYGROUND", "PLNY", instalace),
            platforma.uloziste(adresar),
            parametry(),
        ).map { it.toString() + ((it as? Throwable)?.stackTraceToString() ?: "") }
        for (t in texty) {
            assertFalse(t.contains(adresar), t)
            assertFalse(t.contains(instalace), t)
        }
        assertFalse(c.driver.dbInfo().instalace.let { i -> texty.any { it.contains(i) } })
    }
}
