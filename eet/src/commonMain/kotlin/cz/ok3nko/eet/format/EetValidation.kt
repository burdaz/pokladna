package cz.ok3nko.eet.format

/**
 * Masky datových formátů převzaté z EETXMLSchema.xsd (verze 4.1).
 * Číslice jen ASCII `[0-9]`, nikdy `\d` (docs/18, kap. 3.3); používat jen `matches`/`matchEntire`.
 */
object EetValidation {

    val UUID = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[1-5][0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}$")
    val EIC = Regex("^CZ[0-9]{8,10}$")
    val ID_JEDNOTKY = Regex("^[1-9][0-9]{0,8}$")
    val STRING20 = Regex("^[0-9a-zA-Z.,:;/#\\-_ ]{1,20}$")
    val STRING25 = Regex("^[0-9a-zA-Z.,:;/#\\-_ ]{1,25}$")
    val DATE_TIME = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}(Z|[+\\-][0-9]{2}:[0-9]{2})$")
    val CASTKA = Regex("^((0|-?[1-9][0-9]{0,7})\\.[0-9]{2}|-0\\.(0[1-9]|[1-9][0-9]))$")
    val POK =
        Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-4[0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}-[0-9a-fA-F]{2}$")

    /** Propustná kontrola FS (varování 6): ≥ 2 cifry a poslední cifra 1–4. */
    fun idJednotkyLooksAssigned(id: Int): Boolean = id >= 10 && (id % 10) in 1..4

    /** Validace atributů hlavičky a dat; prázdný seznam = projde XSD. */
    fun validate(hlavicka: Map<String, String>, data: Map<String, String>): List<String> =
        validateHlavicka(hlavicka) + validateData(data)

    /** Validace atributů hlavičky; prázdný seznam = projde XSD. */
    fun validateHlavicka(hlavicka: Map<String, String>): List<String> {
        val errors = mutableListOf<String>()
        check(errors, hlavicka, "uuid_zpravy", UUID)
        check(errors, hlavicka, "dat_odesl", DATE_TIME)
        return errors
    }

    /** Validace atributů `<Data>` (docs/25 P6 A); prázdný seznam = projde XSD. */
    fun validateData(data: Map<String, String>): List<String> {
        val errors = mutableListOf<String>()
        check(errors, data, "eic_popl", EIC)
        check(errors, data, "eic_poverujiciho", EIC, required = false)
        check(errors, data, "id_jednotky", ID_JEDNOTKY)
        check(errors, data, "id_pokl", STRING20)
        check(errors, data, "porad_cis", STRING25)
        check(errors, data, "dat_trzby", DATE_TIME)
        check(errors, data, "celk_trzba", CASTKA)
        check(errors, data, "urceno_cerp_zuct", CASTKA, required = false)
        check(errors, data, "cerp_zuct", CASTKA, required = false)
        return errors
    }

    private fun check(
        errors: MutableList<String>,
        map: Map<String, String>,
        name: String,
        regex: Regex,
        required: Boolean = true,
    ) {
        val v = map[name]
        when {
            v == null -> if (required) errors += "$name: chybí"
            !regex.matches(v) -> errors += "$name: neplatná hodnota '$v'"
        }
    }
}
