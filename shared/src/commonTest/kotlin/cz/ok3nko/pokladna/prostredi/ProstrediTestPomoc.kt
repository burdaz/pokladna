package cz.ok3nko.pokladna.prostredi

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Severity
import cz.ok3nko.pokladna.core.log.Logovani
import cz.ok3nko.pokladna.core.log.NastaveniLogu
import kotlinx.io.files.Path
import kotlinx.io.files.SystemTemporaryDirectory
import kotlin.uuid.Uuid

/** Ověřené prostředí pro testy – jen přes [OvereneProstredi.vyhodnot] (jediné místo vzniku). */
internal fun overeneProTest(ladici: Boolean): OvereneProstredi {
    val stav = OvereneProstredi.vyhodnot(VstupyPojistky(ladici, if (ladici) ID_LADICI else ID_PRODUKCE))
    return (stav as StavStartu.Povoleno).overene
}

/** Zachytí řádky logu (po redakci) do [udalosti] jako `log:<úroveň>:<tag>:<zpráva>`. */
internal class ZachytLogu(private val udalosti: MutableList<String>) : LogWriter() {
    override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) {
        udalosti += "log:$severity:$tag:$message"
    }
}

/**
 * Logování pro testy: ladicí úroveň s platformním writerem [ZachytLogu] (synchronní), soubory
 * v novém dočasném adresáři.
 */
internal fun logovaniProTest(udalosti: MutableList<String>): Logovani {
    val adresar = Path(SystemTemporaryDirectory, "shared-log-" + Uuid.random()).toString()
    return Logovani.vytvor(NastaveniLogu(adresar, ladiciBuild = true), platformniWriter = { ZachytLogu(udalosti) })
}
