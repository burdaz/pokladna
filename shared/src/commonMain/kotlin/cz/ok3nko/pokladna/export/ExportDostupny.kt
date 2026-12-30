package cz.ok3nko.pokladna.export

/** Má platforma implementaci souborů exportu? Android i iOS ano, jinde se položka nenabízí. */
expect fun exportDatDostupny(): Boolean
