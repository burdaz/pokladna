package cz.ok3nko.eet.odesilani

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.crypto.DruhChybyPodpisu
import cz.ok3nko.eet.crypto.EetPodpisException
import cz.ok3nko.eet.crypto.EetSigner
import cz.ok3nko.eet.crypto.PuvodChyby
import cz.ok3nko.eet.epochSecondsNow
import cz.ok3nko.eet.format.EetValidation
import cz.ok3nko.eet.model.TrzbaHlavicka
import cz.ok3nko.eet.xml.EetMessageBuilder
import cz.ok3nko.eet.xml.EetXml
import cz.ok3nko.eet.xml.MessageIds
import cz.ok3nko.eet.xml.MiniXml
import cz.ok3nko.eet.xml.Ocisteni
import cz.ok3nko.eet.xml.XmlParseException
import kotlin.time.TimeSource

/**
 * Čistá příprava zprávy bez HTTP (docs/20 kap. 3.1) a kontrola `<v4:Data>` (docs/25 P6 A).
 *
 * Produkce volá [priprav] přes [EetOdesilac.priprav] (`KtorEetOdesilac`); fake odesílače a testy ji volají přímo.
 * [kontrolaDat] volá `core` při vzniku tržby (Data se ukládají jednou a později se nemění), aby uložil jen Data,
 * která [priprav] přijme.
 */
object EetPriprava {

    /** Atributy `<v4:Data>` podle XSD `TrzbaDataType` (jiné → `SESTAVENI`). */
    private val POVOLENE_ATRIBUTY_DAT = setOf(
        "eic_popl", "eic_poverujiciho", "povereni_vice_popl", "id_jednotky", "id_pokl",
        "porad_cis", "dat_trzby", "celk_trzba", "urceno_cerp_zuct", "cerp_zuct",
    )

    fun priprav(prostredi: EetEnvironment, signer: EetSigner, hlavicka: TrzbaHlavicka, dataElement: String): Priprava =
        priprav(prostredi, signer, hlavicka, dataElement, TimeSource.Monotonic, ::epochSecondsNow)

    /**
     * @param cas monotónní zdroj času pro stáří zprávy (testy: virtuální čas).
     * @param realnyCas reálné hodiny v s od epochy pro stáří podle `dat_odesl` (testy: virtuální čas).
     * @param ids identifikátory WS-Security; v testech hook pro podstrčení chyby vlastního kódu.
     */
    internal fun priprav(
        prostredi: EetEnvironment,
        signer: EetSigner,
        hlavicka: TrzbaHlavicka,
        dataElement: String,
        cas: TimeSource.WithComparableMarks,
        realnyCas: () -> Long,
        ids: () -> MessageIds = { MessageIds.random() },
    ): Priprava {
        // Předběžná délka: bez parse a bez signeru (znaky ≤ bajty UTF-8).
        if (dataElement.length > LIMIT_ZPRAVY_B) {
            return Priprava.Chyba(DruhChybyPripravy.VELIKOST, "Data delší než limit $LIMIT_ZPRAVY_B B")
        }
        return try {
            val vadaVstupu = kontrolaVstupu(hlavicka, dataElement)
            if (vadaVstupu != null) {
                Priprava.Chyba(DruhChybyPripravy.SESTAVENI, popis(vadaVstupu))
            } else {
                // Data beze změny: do těla jde původní řetězec, ne znovu serializované atributy.
                val z = EetMessageBuilder(ChranenySigner(signer))
                    .build(EetXml.hlavickaAttributes(hlavicka), dataElement, ids())
                val bytes = z.bytes
                if (bytes.size > LIMIT_ZPRAVY_B) {
                    Priprava.Chyba(DruhChybyPripravy.VELIKOST, "zpráva ${bytes.size} B, limit $LIMIT_ZPRAVY_B B")
                } else {
                    Priprava.Ok(
                        PripravenaZprava(
                            prostredi = prostredi,
                            uuidZpravy = z.uuidZpravy,
                            datOdesl = hlavicka.datOdesl,
                            prvniZaslani = hlavicka.prvniZaslani,
                            overeni = hlavicka.overeni,
                            bytes = bytes,
                            vytvoreno = cas.markNow(),
                            realnyCas = realnyCas,
                        ),
                    )
                }
            }
        } catch (e: EetPodpisException) {
            // jen z ChranenySigner
            Priprava.Chyba(druhPripravy(e.druh), popis(e.message.orEmpty()))
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // vlastní kód (EetXml, MiniXml, EetMessageBuilder, hlavička…): opakování nepomůže
            Priprava.Chyba(DruhChybyPripravy.SESTAVENI, popis("sestavení: " + PuvodChyby.z(e)))
        }
    }

    /**
     * Kontrola `<v4:Data>` bez hlavičky a bez podpisu (docs/25 P6 A); Data se NEMĚNÍ, jen ověří.
     * Stejná funkce běží v [priprav] – co projde zde, projde i tam (kromě hlavičky a podpisu).
     *
     * Kontroluje: XML s jediným kořenem `Data` bez obsahu, žádné duplicitní ani neznámé atributy
     * ([POVOLENE_ATRIBUTY_DAT]), masky XSD, `povereni_vice_popl` a zpětnou kanonickou shodu s [EetXml.dataElement].
     *
     * @return null = Data jsou v pořádku; jinak popis vady s nejvýš **jmény** atributů, nikdy s hodnotami
     *   (popis se smí logovat a ukládat).
     */
    @Suppress("ReturnCount") // řetěz kontrol s časným návratem; první vada rozhoduje (dříve kontrolaVstupu)
    fun kontrolaDat(dataElement: String): String? {
        // Předběžná délka bez parse (znaky ≤ bajty UTF-8); priprav ji kontroluje už před voláním.
        if (dataElement.length > LIMIT_ZPRAVY_B) return "Data: delší než limit $LIMIT_ZPRAVY_B B"
        val el = try {
            MiniXml.parse(dataElement) // jediný kořen; zpráva MiniXml je bez obsahu vstupu (3a)
        } catch (e: XmlParseException) {
            return "Data: neplatné XML (${e.message})"
        }
        if (el.localName != "Data") return "Data: kořen není Data"
        if (el.children.isNotEmpty()) return "Data: obsahuje prvky"
        if (el.text.isNotEmpty()) return "Data: obsahuje text"
        if (el.duplicitniAtributy.isNotEmpty()) {
            return "Data: duplicitní atributy; atributy: ${jmena(el.duplicitniAtributy)}"
        }
        val nezname = el.attributes.keys - POVOLENE_ATRIBUTY_DAT
        if (nezname.isNotEmpty()) return "Data: neznámý atribut; atributy: ${jmena(nezname)}"

        // `EetValidation` hodnotu ve zprávě má, bere se z ní jen jméno atributu.
        val chyby = EetValidation.validateData(el.attributes)
        if (chyby.isNotEmpty()) {
            return "Data: neplatné hodnoty; atributy: ${jmena(chyby.map { it.substringBefore(':') })}"
        }
        el.attributes["povereni_vice_popl"]?.let {
            if (it != "true" && it != "false") return "Data: neplatné hodnoty; atributy: povereni_vice_popl"
        }
        // Kanonický tvar: zachytí prefix, pořadí atributů, mezery, apostrofy, escapování, namespace navíc.
        if (EetXml.dataElement(el.attributes) != dataElement) return "Data: nekanonický tvar"
        return null
    }

    /**
     * Kontrola vstupu (K1, B2, O4): Data přes [kontrolaDat], pak hlavička. Vrací kategorii vady se jmény
     * atributů (nikdy hodnoty), nebo null.
     */
    private fun kontrolaVstupu(hlavicka: TrzbaHlavicka, dataElement: String): String? {
        kontrolaDat(dataElement)?.let { return it }
        val chyby = EetValidation.validateHlavicka(EetXml.hlavickaAttributes(hlavicka))
        if (chyby.isNotEmpty()) {
            return "Hlavička: neplatné hodnoty; atributy: ${jmena(chyby.map { it.substringBefore(':') })}"
        }
        return null
    }

    private fun jmena(j: Collection<String>) = j.joinToString(",")

    private fun popis(text: String) = Ocisteni.text(text, Ocisteni.LIMIT_POPIS)

    private fun druhPripravy(d: DruhChybyPodpisu): DruhChybyPripravy = when (d) {
        DruhChybyPodpisu.KLIC_DOCASNE_NEDOSTUPNY -> DruhChybyPripravy.KLIC_DOCASNE_NEDOSTUPNY
        DruhChybyPodpisu.KLIC_CHYBI -> DruhChybyPripravy.KLIC_CHYBI
        DruhChybyPodpisu.PODPIS -> DruhChybyPripravy.PODPIS
    }
}

/**
 * Delegát signeru (O3): cizí výjimka z `certificateDer` i `sign` → [EetPodpisException] (`PODPIS`).
 * Do `catch (Exception)` v [EetPriprava.priprav] se tak dostane jen chyba vlastního kódu → `SESTAVENI`,
 * i když cizí signer nedrží kontrakt. `Error` propadne.
 */
internal class ChranenySigner(private val vnitrni: EetSigner) : EetSigner {
    override val certificateDer: ByteArray get() = chran { vnitrni.certificateDer }

    override fun sign(data: ByteArray): ByteArray = chran { vnitrni.sign(data) }

    private inline fun <T> chran(blok: () -> T): T = try {
        blok()
    } catch (e: EetPodpisException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        // cizí výjimka signeru → PODPIS (O3, viz KDoc třídy)
        throw EetPodpisException(DruhChybyPodpisu.PODPIS, null, PuvodChyby.z(e))
    }
}
