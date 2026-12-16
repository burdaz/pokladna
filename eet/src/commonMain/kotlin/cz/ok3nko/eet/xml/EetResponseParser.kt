package cz.ok3nko.eet.xml

import cz.ok3nko.eet.api.DruhFaultu
import cz.ok3nko.eet.api.DuvodNedoruceni
import cz.ok3nko.eet.api.DuvodNeplatnosti
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.api.Varovani
import cz.ok3nko.eet.format.EetFormat
import cz.ok3nko.eet.format.EetValidation

/**
 * Převod odpovědi společného technického zařízení na [EetResult]
 * (Popis rozhraní v1.2, kap. 3.4 a 3.5; pravidla docs/18, kap. 3).
 *
 * - `Prijato` jen s důkazem: platný POK, platné a věrohodné `dat_prij`, právě jedno `Potvrzeni`.
 * - `Odmitnuto` jen z jednoznačné `Chyby` s kanonickým kódem; Fault je [EetResult.SoapFault] (R28).
 * - Sporná nebo poškozená odpověď → [EetResult.NeplatnaOdpoved], tržba se zopakuje.
 * - O výsledku rozhoduje tělo, ne HTTP status (kromě 3xx).
 * - [parse] nikdy nevyhodí výjimku.
 *
 * U `Prijato` parser ověří podpis odpovědi ([OvereniOdpovediFs], docs/37) a výsledek dá do
 * [EetResult.Prijato.podpis]; o reakci rozhoduje `core`. Brána B-2 (docs/19) zůstává, dokud ji autor nepřepne.
 */
object EetResponseParser {

    /** Obrana do hloubky; limit v transportu doplní PR 3c (E6). */
    const val MAX_DELKA_TELA = 65_536

    /** Věrohodné `dat_prij`: 2020-01-01T00:00:00Z ≤ t < 2100-01-01T00:00:00Z. */
    private const val DAT_PRIJ_OD = 1_577_836_800L
    private const val DAT_PRIJ_DO = 4_102_444_800L

    private const val MAX_VAROVANI = 10
    private const val DELKA_POK = 39

    private val KOD_CHYBY = Regex("0|-?[1-9][0-9]{0,2}")
    private val KOD_VAROVANI = Regex("[1-9][0-9]{0,2}")

    /** Atributy, jejichž zdvojení pod jiným QName (`pok` + `x:pok`) dělá odpověď spornou. */
    private val SLEDOVANE_ATRIBUTY = setOf("uuid_zpravy", "dat_prij", "pok", "test", "kod")

    /**
     * @param prostredi prostředí, do kterého zpráva šla – povinné (bez výchozí hodnoty), u `Prijato` podle něj
     *   ověření podpisu rozliší `Overen` a `JineProstredi`; null jen testy parseru (podpis `NEPROVEDENO`).
     */
    fun parse(status: Int, body: String?, transactionId: String?, prostredi: EetEnvironment?): EetResult {
        val vysledek = parseBezPodpisu(status, body, transactionId)
        // ověření mimo try parseru: OvereniOdpovediFs.over nikdy nehází (výjimka → Neoveren(INTERNI))
        return if (vysledek is EetResult.Prijato && prostredi != null && body != null) {
            vysledek.copy(podpis = OvereniOdpovediFs.over(body, prostredi))
        } else {
            vysledek
        }
    }

    private fun parseBezPodpisu(status: Int, body: String?, transactionId: String?): EetResult {
        val tx = try {
            Ocisteni.id(transactionId)
        } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
            // vadné X-Global-Transaction-Id nesmí ovlivnit výsledek; id je jen diagnostika
            null
        }
        return try {
            parseInner(status, body, tx)
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // [parse] nikdy nevyhodí (viz KDoc): jakákoli chyba parseru = NeplatnaOdpoved, tržba se zopakuje
            EetResult.NeplatnaOdpoved(
                duvod = DuvodNeplatnosti.STRUKTURA,
                surovyPok = null,
                uuidZpravy = null,
                popis = popis("interní chyba parseru: ${e::class.simpleName}"),
                httpStatus = status,
                transactionId = tx,
            )
        }
    }

    private fun parseInner(status: Int, body: String?, tx: String?): EetResult {
        fun nedoruceno(duvod: DuvodNedoruceni, text: String) =
            EetResult.Nedoruceno(duvod, popis("HTTP $status: $text"), status, tx)

        if (status in 300..399) return nedoruceno(DuvodNedoruceni.REDIRECT, "přesměrování")
        if (body == null) return nedoruceno(DuvodNedoruceni.HTTP, "bez těla odpovědi")
        if (body.length > MAX_DELKA_TELA) {
            return nedoruceno(DuvodNedoruceni.TELO_PRILIS_VELKE, "tělo odpovědi je příliš velké")
        }
        if (body.all { isXmlWs(it) }) return nedoruceno(DuvodNedoruceni.HTTP, "bez těla odpovědi")

        val root = try {
            MiniXml.parse(body)
        } catch (e: XmlParseException) {
            return nedoruceno(DuvodNedoruceni.NENI_XML, "odpověď není XML: ${e.message}")
        }
        if (root.localName != "Envelope") return nedoruceno(DuvodNedoruceni.NENI_XML, "kořen není Envelope")
        val body1 = root.deti("Body").singleOrNull()
            ?: return nedoruceno(DuvodNedoruceni.NENI_XML, "Envelope nemá právě jedno Body")
        val p = body1.children.filter { it.localName == "Odpoved" || it.localName == "Fault" }
        return when {
            p.isEmpty() -> nedoruceno(DuvodNedoruceni.NENI_XML, "Body neobsahuje Odpoved ani Fault")
            p.size > 1 -> neplatna(DuvodNeplatnosti.STRUKTURA, "Body obsahuje více Odpoved/Fault", status, tx)
            p[0].localName == "Fault" -> soapFault(p[0], status, tx)
            else -> odpoved(p[0], status, tx)
        }
    }

    /**
     * „See what is signed“ (docs/37 kap. 4.2 krok 7, bz D1): kanonické bajty ověřeného `soapenv:Body` (UTF-8,
     * přísně) výchozím parserem a stejnými pravidly `Odpoved` jako [parse]; null = nejsou platné potvrzení
     * (neplatné UTF-8, XML, struktura, jiný výsledek než `Prijato`).
     */
    internal fun prijatoZKanonickehoBody(kanonicke: ByteArray): EetResult.Prijato? = try {
        val koren = MiniXml.parse(kanonicke.decodeToString(throwOnInvalidSequence = true))
        val p = koren.children.filter { it.localName == "Odpoved" || it.localName == "Fault" }
        if (koren.localName == "Body" && p.size == 1 && p[0].localName == "Odpoved") {
            odpoved(p[0], 0, null) as? EetResult.Prijato
        } else {
            null
        }
    } catch (@Suppress("SwallowedException") e: XmlParseException) {
        null
    } catch (@Suppress("SwallowedException") e: CharacterCodingException) {
        null
    }

    // ------------------------------------------------------------------ Odpoved

    private fun odpoved(odpoved: XmlElement, status: Int, tx: String?): EetResult {
        val hlavicky = odpoved.deti("Hlavicka")
        val potvrzeni = odpoved.deti("Potvrzeni")
        val chyby = odpoved.deti("Chyba")
        val hlavicka = hlavicky.firstOrNull()
        val uuid = Ocisteni.id(hlavicka?.attr("uuid_zpravy"))
        val surovyPok = potvrzeni.firstOrNull()?.attr("pok")?.let { Ocisteni.identifikator(it) }

        fun neplatna(duvod: DuvodNeplatnosti, text: String, pok: String? = surovyPok) =
            EetResult.NeplatnaOdpoved(duvod, pok, uuid, popis(text), status, tx)

        if (hlavicky.size > 1) return neplatna(DuvodNeplatnosti.STRUKTURA, "více prvků Hlavicka")
        if (potvrzeni.size + chyby.size != 1) {
            return neplatna(DuvodNeplatnosti.STRUKTURA, "Odpoved nemá právě jedno Potvrzeni nebo Chyba")
        }
        if ((hlavicky + potvrzeni + chyby).any { e -> e.duplicitniAtributy.any { it in SLEDOVANE_ATRIBUTY } }) {
            return neplatna(DuvodNeplatnosti.STRUKTURA, "zdvojený atribut pod jiným prefixem")
        }

        val (varovani, zkracena) = varovani(odpoved)
        val prvek = potvrzeni.firstOrNull() ?: chyby.first()
        val test = parseTest(prvek.attr("test"))
            ?: return neplatna(DuvodNeplatnosti.STRUKTURA, "neplatná hodnota atributu test")

        val p = potvrzeni.firstOrNull()
        if (p != null) {
            if (hlavicka == null) return neplatna(DuvodNeplatnosti.STRUKTURA, "Potvrzeni bez Hlavicka")
            val pok = p.attr("pok")
            if (pok == null || pok.length != DELKA_POK || !EetValidation.POK.matches(pok)) {
                return neplatna(DuvodNeplatnosti.POK_NEPLATNY, "neplatný formát POK")
            }
            val datPrij = hlavicka.attr("dat_prij")?.let { EetFormat.parseDateTime(it) }
            if (datPrij == null || datPrij < DAT_PRIJ_OD || datPrij >= DAT_PRIJ_DO) {
                return neplatna(DuvodNeplatnosti.DAT_PRIJ_NEPLATNY, "chybějící, neplatné nebo nevěrohodné dat_prij")
            }
            return EetResult.Prijato(pok, uuid, datPrij, test, varovani, zkracena, status, tx)
        }

        val ch = chyby.first()
        val kodText = ch.attr("kod")?.let { EetFormat.trimXmlWs(it) }
        if (kodText == null || kodText.length > 4 || !KOD_CHYBY.matches(kodText)) {
            return neplatna(DuvodNeplatnosti.STRUKTURA, "chybějící nebo neplatný kód chyby")
        }
        val kod = kodText.toInt()
        val text = Ocisteni.text(ch.text, Ocisteni.LIMIT_TEXT)
        return when {
            kod == 0 -> EetResult.OverenoOk(test, uuid, varovani, zkracena, status, tx)
            kod < 0 || kod == 8 -> EetResult.DocasnaChyba(kod, text, uuid, test, status, tx)
            else -> EetResult.Odmitnuto(kod, text, uuid, test, status, tx)
        }
    }

    /** `test`: chybí → false; `true`/`1` → true; `false`/`0` → false; jinak null (= STRUKTURA). */
    private fun parseTest(raw: String?): Boolean? {
        if (raw == null) return false
        val t = EetFormat.trimXmlWs(raw)
        if (t.length > 5) return null
        return when (t) {
            "true", "1" -> true
            "false", "0" -> false
            else -> null
        }
    }

    /** Jen přímé děti `Odpoved`, nejvýš [MAX_VAROVANI]; neplatný `kod_varov` → 0. */
    private fun varovani(odpoved: XmlElement): Pair<List<Varovani>, Boolean> {
        val vsechna = odpoved.deti("Varovani")
        val prvni = vsechna.take(MAX_VAROVANI).map { v ->
            val kod = v.attr("kod_varov")?.let { EetFormat.trimXmlWs(it) }
                ?.takeIf { it.length <= 3 && KOD_VAROVANI.matches(it) }
                ?.toInt() ?: 0
            Varovani(kod, Ocisteni.text(v.text, Ocisteni.LIMIT_TEXT))
        }
        return prvni to (vsechna.size > MAX_VAROVANI)
    }

    // ------------------------------------------------------------------ Fault (R28)

    private fun soapFault(fault: XmlElement, status: Int, tx: String?): EetResult {
        val faultcodes = fault.deti("faultcode")
        val faultstrings = fault.deti("faultstring")
        val codes12 = fault.deti("Code")
        val values12 = codes12.firstOrNull()?.deti("Value").orEmpty()
        if (faultcodes.size > 1 || faultstrings.size > 1 || codes12.size > 1 || values12.size > 1) {
            return neplatna(
                DuvodNeplatnosti.STRUKTURA,
                "Fault se zdvojeným faultcode, faultstring, Code nebo Value",
                status,
                tx,
            )
        }
        if (faultcodes.isNotEmpty() && codes12.isNotEmpty()) {
            return neplatna(DuvodNeplatnosti.STRUKTURA, "Fault s faultcode i Code", status, tx)
        }
        val code = faultcodes.firstOrNull()?.text
            ?: values12.firstOrNull()?.text
        // rozhodnutí autora (12. 12. 2026): Fault bez kódu nebo s prázdným kódem je neplatná odpověď,
        // NEROZPOZNANY jen pro přítomný neprázdný neznámý QName
        if (code == null || EetFormat.trimXmlWs(code).isEmpty()) {
            return neplatna(DuvodNeplatnosti.STRUKTURA, "Fault bez kódu", status, tx)
        }
        val reason = faultstrings.firstOrNull()?.text
            ?: fault.deti("Reason").firstOrNull()?.deti("Text")?.firstOrNull()?.text
        return EetResult.SoapFault(
            druh = druhFaultu(code),
            faultcode = Ocisteni.text(code.orEmpty(), Ocisteni.LIMIT_FAULTCODE),
            faultstring = Ocisteni.text(reason.orEmpty(), Ocisteni.LIMIT_TEXT),
            httpStatus = status,
            transactionId = tx,
        )
    }

    /**
     * R28: lokální část QName před první tečkou, rozlišuje velikost písmen; prefix ani namespace se nekontrolují.
     * Prázdný kód sem nedojde (Fault bez kódu je NeplatnaOdpoved); pro jistotu dává NEROZPOZNANY.
     */
    internal fun druhFaultu(code: String?): DruhFaultu {
        val q = code?.let { EetFormat.trimXmlWs(it) }
        if (q.isNullOrEmpty()) return DruhFaultu.NEROZPOZNANY
        val casti = q.split(':')
        if (casti.size > 2) return DruhFaultu.NEROZPOZNANY
        return when (casti.last().substringBefore('.')) {
            "Server", "Receiver" -> DruhFaultu.SERVER
            "Client", "Sender" -> DruhFaultu.CLIENT
            else -> DruhFaultu.NEROZPOZNANY
        }
    }

    // ------------------------------------------------------------------ pomocné

    private fun neplatna(duvod: DuvodNeplatnosti, text: String, status: Int, tx: String?) =
        EetResult.NeplatnaOdpoved(duvod, null, null, popis(text), status, tx)

    private fun popis(text: String) = Ocisteni.text(text, Ocisteni.LIMIT_POPIS)

    private fun isXmlWs(c: Char) = c == ' ' || c == '\t' || c == '\r' || c == '\n'
}
