package cz.ok3nko.pokladna.zkouska

import cz.ok3nko.pokladna.core.UlozisteDb
import cz.ok3nko.pokladna.core.db.VysledekUklidu
import cz.ok3nko.pokladna.core.db.drziZkusebniInstanci
import cz.ok3nko.pokladna.core.db.stejneUloziste
import cz.ok3nko.pokladna.core.db.uklidZkusebniDb
import cz.ok3nko.pokladna.core.db.zavriZkusebniInstanci
import kotlinx.coroutines.flow.StateFlow

/**
 * Běžící zkouška ve stejném procesu (jen iPhone, docs/56 kap. 3.1). Kořen UI ji bere z **ostrého** grafu; na Androidu
 * v grafu není.
 */
internal interface BehZkousky {
    /** Běh, který se má zobrazit; `null` = zkouška neběží nebo právě končí. */
    val beh: StateFlow<ZkusebniBeh?>

    /** Zkouška se právě sestavuje: přechodová obrazovka by na okamžik tvrdila, že skončila. */
    val spousti: StateFlow<Boolean>

    /**
     * Aplikace se vrací do popředí (`willEnterForeground`, hlavní vlákno), ale ještě nepřijímá dotyky: zkouška, která
     * byla na pozadí příliš dlouho, zmizí hned.
     */
    fun predNavratem()

    /**
     * Kořen se chystá složit strom zkoušky [beh] (hlavní vlákno, dřív než strom sáhne na graf). `false` = běh už
     * skončil, strom se nesmí složit.
     */
    fun stromSlozen(beh: ZkusebniBeh): Boolean

    /** Strom zkoušky [beh] opustil kompozici (`onDispose`, hlavní vlákno); teprve pak se graf zavře. */
    fun stromOdebran(beh: ZkusebniBeh)
}

/** Soubory a registr zkušební DB pro řízení běhu (v testech náhrada). */
internal interface EvidenceZkousky {
    /** Je adresář zkoušky jiný než adresář ostré evidence? Jinak se nesmí nic uklízet ani spustit. */
    fun oddelena(): Boolean

    /** Drží registr zkušební DB (otevřená, otevírá se, zavírá se)? */
    suspend fun drzi(): Boolean

    /** Zavře instanci, která po konci běhu zůstala v registru; počká na rozběhnuté otevírání. */
    suspend fun zavriZbylou()

    /** Smaže zkušební data před novou zkouškou; jen `Uklizeno` ji dovolí začít. */
    fun uklid(): VysledekUklidu
}

internal class EvidenceZkouskyCore(private val zkouska: () -> UlozisteDb, private val ostra: () -> UlozisteDb) :
    EvidenceZkousky {
    override fun oddelena(): Boolean = !zkouska().stejneUloziste(ostra())

    override suspend fun drzi(): Boolean = zkouska().drziZkusebniInstanci()

    override suspend fun zavriZbylou() = zkouska().zavriZkusebniInstanci()

    override fun uklid(): VysledekUklidu = if (oddelena()) zkouska().uklidZkusebniDb() else VysledekUklidu.Chyba
}
