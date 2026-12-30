package cz.ok3nko.pokladna.di

import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.log.Logovani
import cz.ok3nko.pokladna.nastaveni.uctenka.logo.BezpecnyDekoder
import cz.ok3nko.pokladna.nastaveni.uctenka.logo.DekoderObrazku
import cz.ok3nko.pokladna.nastaveni.uctenka.logo.DekoderObrazkuIos
import cz.ok3nko.pokladna.uctenka.PdfUctenky
import cz.ok3nko.pokladna.uctenka.PdfUctenkyIos
import org.koin.core.module.Module
import org.koin.dsl.module

/**
 * Základní služby iOS (docs/56 kap. 3.1): soubory, PDF, dekodér obrázků a logování. Stejný modul má ostrý i zkušební
 * graf, takže zkoušce nic nechybí. [logger] = pod čím se zapisuje (zkouška řádky označuje).
 */
internal fun zakladniModulIos(logovani: Logovani?, logger: Logger? = logovani?.logger): Module = module {
    includes(modulSouboruIos())
    single<PdfUctenky> { PdfUctenkyIos() }
    single<DekoderObrazku> { BezpecnyDekoder(DekoderObrazkuIos(), getOrNull<Logger>()) }
    if (logovani != null) single { logovani }
    if (logger != null) single { logger }
}
