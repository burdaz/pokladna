package cz.ok3nko.pokladna.obnova

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.zaloha.NahledCekajici
import cz.ok3nko.pokladna.core.zaloha.NahledObnovy
import cz.ok3nko.pokladna.core.zaloha.NahledPokladny
import cz.ok3nko.pokladna.core.zaloha.NahledProdejce
import cz.ok3nko.pokladna.core.zaloha.NahledQr
import cz.ok3nko.pokladna.core.zaloha.ObnovaVysledek
import cz.ok3nko.pokladna.core.zaloha.ObnovaZalohy
import cz.ok3nko.pokladna.core.zaloha.TokenObnovy
import cz.ok3nko.pokladna.core.zaloha.VarovaniCasuZalohy
import cz.ok3nko.pokladna.core.zaloha.VarovaniNahledu
import cz.ok3nko.pokladna.core.zaloha.VysledekObnovy

/**
 * UI kopie [NahledObnovy] bez tokenu (ten má interní konstruktor, v testech `shared` by nešel vyrobit). **Obsahuje
 * celý IBAN, EIČ, jméno a adresu**: smí jen na obrazovku; [toString] je nevypíše, do logu ani do `SavedStateHandle`
 * se nedostane.
 */
class NahledUi(
    val idZalohy: String,
    val prostredi: EetEnvironment,
    val vytvoreno: Long,
    val stariS: Long,
    val casTelefonu: Long,
    val casTelefonuDoUvahy: Boolean,
    val prodejce: NahledProdejce?,
    val pokladna: NahledPokladny?,
    val pocetTrzeb: Long,
    val posledniCislo: String?,
    val posledniCas: Long?,
    val ceka: Long,
    val odmitnuto: Long,
    val cekajici: NahledCekajici?,
    val qr: NahledQr?,
    val pocetPredvoleb: Long,
    val pocetNastaveni: Long,
    val pocetCertifikatu: Long,
    val varovani: Set<VarovaniNahledu>,
    val varovaniCasu: VarovaniCasuZalohy?,
    val trezorNedostupny: Boolean = false,
) {
    override fun toString(): String = "NahledUi(trzeb=$pocetTrzeb)"
}

/**
 * Výřez [ObnovaZalohy] pro `shared`: token posledního náhledu drží adaptér, UI ho nezná. Všechny metody jsou
 * serializované jádrem; volá je jen [SpravceObnovy] (aplikační scope).
 */
interface ObnovaPristup {
    /** Rozbalí a ověří [zip]; při `Ok` zůstane ověřená kopie na disku pro [obnov]. */
    suspend fun nacti(zip: ByteArray): ObnovaVysledek<NahledUi>

    /** Obsluha potvrdila „Čas tohoto telefonu je správný“ pro naposledy načtený náhled. */
    suspend fun potvrdCasTelefonu(): ObnovaVysledek<Unit>

    /** Kroky 4–6 (zavře `PokladnaCore`, vymění soubor). Po jakémkoli výsledku je token jednorázový. */
    suspend fun obnov(): ObnovaVysledek<VysledekObnovy>

    /** Smaže dočasnou kopii (zrušení, opuštění, po výsledku). */
    suspend fun uklid()

    /** Úklid při startu procesu (volá jen [cz.ok3nko.pokladna.pozadi.RelaceDb]). */
    suspend fun uklidPriStartu(dbOtevrena: Boolean)
}

/**
 * Náhrada [ObnovaPristup] tam, kde sestavení nemá žádnou PLNY databázi (např. ostrý provoz v iOS release): každá
 * metoda vrací `Nepodporovano`, nic se nečte ani nemaže. Neplatí pro `RelaceDb.sObnovou`, která v takovém sestavení
 * obnovu odmítne (`null`), aniž by spustila akci.
 */
internal object ObnovaPristupNepodporovana : ObnovaPristup {
    override suspend fun nacti(zip: ByteArray): ObnovaVysledek<NahledUi> = ObnovaVysledek.Nepodporovano

    override suspend fun potvrdCasTelefonu(): ObnovaVysledek<Unit> = ObnovaVysledek.Nepodporovano

    override suspend fun obnov(): ObnovaVysledek<VysledekObnovy> = ObnovaVysledek.Nepodporovano

    override suspend fun uklid() = Unit

    override suspend fun uklidPriStartu(dbOtevrena: Boolean) = Unit
}

/** [ObnovaPristup] nad skutečnou [ObnovaZalohy]; drží token z posledního úspěšného [nacti]. */
internal class ObnovaPristupCore(private val obnova: ObnovaZalohy) : ObnovaPristup {
    private var token: TokenObnovy? = null

    override suspend fun nacti(zip: ByteArray): ObnovaVysledek<NahledUi> {
        token = null
        return when (val v = obnova.nacti(zip)) {
            is ObnovaVysledek.Ok -> {
                token = v.hodnota.token
                ObnovaVysledek.Ok(v.hodnota.naUi())
            }

            else -> v.bezHodnoty()
        }
    }

    override suspend fun potvrdCasTelefonu(): ObnovaVysledek<Unit> =
        token?.let { obnova.potvrdCasTelefonu(it) } ?: ObnovaVysledek.NeplatnyFormat(CHYBI_TOKEN)

    override suspend fun obnov(): ObnovaVysledek<VysledekObnovy> {
        val t = token ?: return ObnovaVysledek.NeplatnyFormat(CHYBI_TOKEN)
        // token je po výsledku jednorázový (i po zrušení a chybě)
        token = null
        return obnova.obnov(t)
    }

    override suspend fun uklid() {
        token = null
        obnova.uklid()
    }

    override suspend fun uklidPriStartu(dbOtevrena: Boolean) = obnova.uklidPriStartu(dbOtevrena)

    private companion object {
        const val CHYBI_TOKEN = "token"
    }
}

private fun NahledObnovy.naUi() = NahledUi(
    idZalohy = idZalohy,
    prostredi = prostredi,
    vytvoreno = vytvoreno,
    stariS = stariS,
    casTelefonu = casTelefonu,
    casTelefonuDoUvahy = casTelefonuDoUvahy,
    prodejce = prodejce,
    pokladna = pokladna,
    pocetTrzeb = pocetTrzeb,
    posledniCislo = posledniCislo,
    posledniCas = posledniCas,
    ceka = ceka,
    odmitnuto = odmitnuto,
    cekajici = cekajici,
    qr = qr,
    pocetPredvoleb = pocetPredvoleb,
    pocetNastaveni = pocetNastaveni,
    pocetCertifikatu = pocetCertifikatu,
    varovani = varovani,
    varovaniCasu = varovaniCasu,
    trezorNedostupny = trezorNedostupny,
)

/** Každá jiná větev než `Ok` je `ObnovaVysledek<Nothing>`, jen jiného parametru. */
@Suppress("UNCHECKED_CAST")
private fun <T> ObnovaVysledek<*>.bezHodnoty(): ObnovaVysledek<T> = this as ObnovaVysledek<T>
