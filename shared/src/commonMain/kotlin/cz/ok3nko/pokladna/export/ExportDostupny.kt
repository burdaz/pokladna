package cz.ok3nko.pokladna.export

/** Má platforma implementaci souborů exportu? Android ano; iOS zatím ne (docs/40 kap. 4.6), položka se tam nenabízí. */
expect fun exportDatDostupny(): Boolean
