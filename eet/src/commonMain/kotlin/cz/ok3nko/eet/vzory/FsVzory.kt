package cz.ok3nko.eet.vzory

import cz.ok3nko.eet.xml.EetXml
import cz.ok3nko.eet.xml.MessageIds

/**
 * Vzorové podepsané zprávy Finanční správy (veřejně ke stažení: eet.gov.cz → Pro vývojáře →
 * Dokumenty ke stažení, soubory CZ*.eet.v4.req.xml). Podepsány testovacími certifikáty
 * z CAEET_Playground_2026_v1.zip. Vygenerováno z originálů nástrojem v tools/eet-verify.
 *
 * Slouží jako golden data: náš kanonický Body musí dát stejný DigestValue a podpis
 * testovacím klíčem stejnou SignatureValue.
 */
data class FsVzor(
    val eic: String,
    val bodyId: String,
    val hlavicka: Map<String, String>,
    val data: Map<String, String>,
    val digestValue: String,
    val signatureValue: String,
    val certificateBase64: String,
) {
    /**
     * Celá podepsaná obálka vzoru FS (podpis a certifikát jsou součástí vzoru, nic se nepodepisuje).
     * Jen pro testy mimo `eet` (např. redakce logů v `core`); obálku s vlastními Daty lze vytvořit
     * výhradně přes `EetPriprava` (docs/20 kap. 0.0c, `EetXml` je internal).
     */
    fun obalka(ids: MessageIds = MessageIds.random()): String =
        EetXml.envelope(
            ids,
            certificateBase64,
            EetXml.signedInfo(bodyId, digestValue),
            signatureValue,
            EetXml.body(bodyId, EetXml.hlavickaElement(hlavicka), EetXml.dataElement(data)),
        )
}

object FsVzory {
    val CZ00000019 = FsVzor(
        eic = "CZ00000019",
        bodyId = "id-73E2DBECC9F62C5AB8177998819768224",
        hlavicka = mapOf("dat_odesl" to "2026-07-01T09:02:18Z", "overeni" to "false", "prvni_zaslani" to "true", "uuid_zpravy" to "03965780-6457-4842-bd80-5f9195c0b8c8"),
        data = mapOf("celk_trzba" to "188580.00", "cerp_zuct" to "302.00", "dat_trzby" to "2026-07-01T09:02:18Z", "eic_popl" to "CZ00000019", "id_jednotky" to "303", "id_pokl" to "/5604/MA65", "porad_cis" to "00/2224/SO57", "urceno_cerp_zuct" to "25.00"),
        digestValue = "+m1BdhR4W4TJ2UkS29raUpFO4l1NGyfK/usoHmH9Pqw=",
        signatureValue = "dP56DnTA5aH55CAzxFeW69GaMu934kDI3o1Th1rHG9cNrL0wgisr/5weIGzakgI4LyFQM9qDUA6tXR4IXLHuZ6H4sYP7/YBG8iPzXsWExxi0hpnOh88LYR9yo/rJjF0zb2FZLkEu41FXSVuUHw4MnhtsLWwRv6LFFCuLZRibCj2w8cnvmws7iP+hi7IS8RCjyUFkUd1wNWairmWekrWBEvBXnCHxiHaJwra5fFQwz0qFgdnfROV9B1sN94++FKoK+OSRef0ilFdUmnX9WmHKVBJYFR3CeeXun5UaqvY5AodOcWX8s8pTbgWVZO8kLZuoCFfU0n3UTWn635XshXd/Vg==",
        certificateBase64 =
            "MIIECjCCAvKgAwIBAgIUFVhMCoa7bmXMXHCXeSyyZIGppqwwDQYJKoZIhvcNAQELBQAwgZcxLzAtBgNVBAMMJnBsYXlncm91bmQg" +
                "RUVUdjIgTkNBIFN1YkNBIFJTQSAwNS8yMDI2MT4wPAYDVQQKDDVTcHLDoXZhIHN0w6F0bsOtY2ggc2x1xb5lYiB2eXR2w6HFmWVq" +
                "w61jw61jaCBkxa92xJtydTEXMBUGA1UEYQwOTlRSQ1otMTkxMjIwNjMxCzAJBgNVBAYTAkNaMB4XDTI2MDUxMzA5NDAyM1oXDTI3" +
                "MDUxNDA5NDAyM1owPDEYMBYGA1UEDQwPcHJhdm5pY2thIG9zb2JhMRMwEQYDVQQDDApDWjAwMDAwMDE5MQswCQYDVQQGEwJDWjCC" +
                "ASIwDQYJKoZIhvcNAQEBBQADggEPADCCAQoCggEBAJQcNn3UfeYVaZhRU3WD28CfOKr60Xmajr0BxoruZCHOzo68Yo1Z8OWM9jUr" +
                "mA67b2z7yhbu/hzVgWMigLoiKHy2SoOqHCv4gixDvEdLVXjfvgqVAkVfWvjbuzW5F3+WMvo9mGHSOVJ7LSpOM1vh8idOV/kWPAF8" +
                "o0DKt+dwbfLlHYQj6Ec83FaaeZulRyBBi2poJuTIrKKvxDPUdA97TzenyT/BaCMO7n0AQw7q9Z2YeEFTA6ICZGnQcOu/AaL4wQWf" +
                "UVAAHpv6YJLbkJAC21Ip7fCsNXZG//ek8/z2PzOoKCLXjkacfWUY7RhhNfoyn/Bo7rYmmtogZeXfpwxWnvsCAwEAAaOBpzCBpDBS" +
                "BgNVHSAESzBJMEcGDCqBS4mPjw8KAmYAATA3MDUGCCsGAQUFBwICMCkMJ1RvdG8gamUgY2VydCBwb3V6ZSBwcm8gdGVzdG92w6Fu" +
                "w60gRUVUMjAOBgNVHQ8BAf8EBAMCBsAwHQYDVR0OBBYEFOrteGeSVzqn0z5CUZf19HHucnvbMB8GA1UdIwQYMBaAFJ7COllA+NoI" +
                "ba0za0Uee2JISVF3MA0GCSqGSIb3DQEBCwUAA4IBAQCai+dsTeDMSw7FJdw8gytjDFVm5450zAmv/gqMoySH/Dn80pKV63N1BYYK" +
                "SAtAZnmddmstip6oparcU8OT9pC7stpILIdpHzs+iSeQ6u1RUduiINdelSoQT0sHwlAw8p5XYLh6fu6V+26m6EEvCFOmBjOjxDGu" +
                "urMqyz/WJ6n0sIDxEob1Vc9xOZXYnBoaq0yBSdz/MOJVAej+9fzyu+0BvTMJrOGUDyEMDOlKg0qlwn1ZYQgwcf0NxYWUqn4A6F16" +
                "lrg1Evc3rZXCOWRvcN2rXFEnMFYz4sH1I7bbNW/s+MgU+0P/O4IFA+oFHVWZohih0NdZAzdNap/S0zd5BfpZ",
    )

    val CZ683555118 = FsVzor(
        eic = "CZ683555118",
        bodyId = "id-DBE0538BA085C258AC177998609572844",
        hlavicka = mapOf("dat_odesl" to "2026-07-01T09:00:10Z", "overeni" to "false", "prvni_zaslani" to "true", "uuid_zpravy" to "b16b955b-5913-4edc-b3cc-51e058c70684"),
        data = mapOf("celk_trzba" to "32277.00", "cerp_zuct" to "302.00", "dat_trzby" to "2026-07-01T09:00:10Z", "eic_popl" to "CZ683555118", "eic_poverujiciho" to "CZ00000019", "id_jednotky" to "101", "id_pokl" to "/6304/WN90", "porad_cis" to "00/3115/HO47", "povereni_vice_popl" to "true", "urceno_cerp_zuct" to "25.00"),
        digestValue = "cSMCtMCnz0u07YqjU/2BmpbMR7etiD5kRBiGu6dhxlE=",
        signatureValue = "vc+4gidqtltXxhZjGyMEKX87wU789LSKqFFcUyRRAsz5eNCJdo04J0i4k4j1kMZzZ9iQk560KMOqTOvq419tLaz1k9jbbr0C1nowvND2NsooSHPPGccsGgZfT3+MJLif0ZZSQoVFAy2c0uMHeI9oCBqqCL4Dx5PvubHcA74kxOK/E443Q8Ba5ifzxHqJoURPBYL0ouh5jJvcB2Y99iwOawlaLGfv87b1XXYzi7jD/9KcNmOnYIPyI2/nlufxI/0trNY1YrICcul+IWEAboVIIhBq0NaL5tZ4zssivbgiqltZ3Uz3xHgxk4KNYKLDrUpDqzW6XTa5bIHzN9+VTvia3g==",
        certificateBase64 =
            "MIIECDCCAvCgAwIBAgIUFVhMCoa7bmXMXHCXeSyyZIGppq0wDQYJKoZIhvcNAQELBQAwgZcxLzAtBgNVBAMMJnBsYXlncm91bmQg" +
                "RUVUdjIgTkNBIFN1YkNBIFJTQSAwNS8yMDI2MT4wPAYDVQQKDDVTcHLDoXZhIHN0w6F0bsOtY2ggc2x1xb5lYiB2eXR2w6HFmWVq" +
                "w61jw61jaCBkxa92xJtydTEXMBUGA1UEYQwOTlRSQ1otMTkxMjIwNjMxCzAJBgNVBAYTAkNaMB4XDTI2MDUxMzA5NDMzOVoXDTI3" +
                "MDUxNDA5NDMzOVowOjEVMBMGA1UEDQwMY2lzbG8gcGxhdGNlMRQwEgYDVQQDDAtDWjY4MzU1NTExODELMAkGA1UEBhMCQ1owggEi" +
                "MA0GCSqGSIb3DQEBAQUAA4IBDwAwggEKAoIBAQDqFa4c361/sKdKvbSfkYcoyk8B7bZAYkvHp3umT0V3uGzlmcF+YPrihVybboPW" +
                "qaFBCTXo7XP4iU57BGRfQxBRiCrO20G2wGZm3rKyb8pk8f3P9S4ZPaeNW+UB0tupsBHf+aB97UE809FxJl1SWKKQ9nUUhYR/BgTv" +
                "w70V1Pzlbv589DVxJkIfBewNn7g6rXVkfU/gt+n7vVGa51tgNTE6oZbKt5t3N3Rf8HPAJRYMM5HksecDI6cWBtCTwxTnz0Wk7P+d" +
                "0KQm+CrUN6C7Ou2QeMw4qEfxiWUSCx5UZ0Wi2sDCIEgLo/tiJWVHOc8NpDC9iIvvFAghpbZQd5WqBGC7AgMBAAGjgacwgaQwUgYD" +
                "VR0gBEswSTBHBgwqgUuJj48PCgJmAAEwNzA1BggrBgEFBQcCAjApDCdUb3RvIGplIGNlcnQgcG91emUgcHJvIHRlc3RvdsOhbsOt" +
                "IEVFVDIwDgYDVR0PAQH/BAQDAgbAMB0GA1UdDgQWBBRJo+CyD30BhsKmwbtrzzkvtSk7nDAfBgNVHSMEGDAWgBSewjpZQPjaCG2t" +
                "M2tFHntiSElRdzANBgkqhkiG9w0BAQsFAAOCAQEAT126rAMSim4N7coYt8PZXAgtxEzUFIKF6G+Xgot3F7GYdH2rucZZowEBXp6c" +
                "p2OhLtTRfHcKC86Yt+oIo6FUtuP3oxw2z4KxkH6o+wPxTMFwU7muiz56fM6tG3BexSSVzRj7QP9anStbyqkIwcrcUDAzy6fj252s" +
                "oaBLK9H4/TBOXrLIGqTOuoXsm5dVIRAX0wu2jjZIQ8c4k+n6u+TnJw2y5w6KCDVZODidfWj8hOxaLtoyOjnLSquId1WF12O+srjn" +
                "ia0j+isoAhKlH6ni9hY5iCNzoRXy011+iN+kAj+ktNpw4y8+l8qXq1vnAuJvRqC+xHHul8ux+B4fmyUUqQ==",
    )

    val CZ8551015704 = FsVzor(
        eic = "CZ8551015704",
        bodyId = "id-DBE0538BA085C258AC177998700701663",
        hlavicka = mapOf("dat_odesl" to "2026-07-01T09:01:15Z", "overeni" to "false", "prvni_zaslani" to "true", "uuid_zpravy" to "b16b955b-5913-4edc-b3cc-51e058c70684"),
        data = mapOf("celk_trzba" to "32277.00", "cerp_zuct" to "302.00", "dat_trzby" to "2026-07-01T09:01:13Z", "eic_popl" to "CZ8551015704", "eic_poverujiciho" to "CZ00000019", "id_jednotky" to "202", "id_pokl" to "/6304/NA90", "porad_cis" to "00/3115/SO47", "povereni_vice_popl" to "true", "urceno_cerp_zuct" to "25.00"),
        digestValue = "zDAhjqy8olvnkAqoKvxQOoWcs4EAwHpImeN35si7gsk=",
        signatureValue = "xVF0Vl6kvni6iRhpvM1jmzUMyF+eK3ohZFytlWN/goEqXtzCEf0mPZYTDMBQFKHvh9z5cg8e5ydDsfoopHXwWF/UyveTWEWXqe8iDAlGaS1FxLBvu/N8jZKHbKoUxlPHwZMIZn4D1HcFMxgtTySvdFzhtHu0xZWbFxmHsPngfiJJ6cH89WLD1xagk1+GgMFqN5bJeMJXXO5pFugakAE4l/l92KsJ0DYb3qH7NBiIMY/Pdc3N8fXyYY5WBYkIoo5mGLfpF26KnDHOxbN9ibKaY/C1psdjttrSIv3eAONtDJzO3CMc0BQWHt8PgYCbVpIZeS33T6BI0+dYTFnlKbQ+YQ==",
        certificateBase64 =
            "MIIECjCCAvKgAwIBAgIUFVhMCoa7bmXMXHCXeSyyZIGppq4wDQYJKoZIhvcNAQELBQAwgZcxLzAtBgNVBAMMJnBsYXlncm91bmQg" +
                "RUVUdjIgTkNBIFN1YkNBIFJTQSAwNS8yMDI2MT4wPAYDVQQKDDVTcHLDoXZhIHN0w6F0bsOtY2ggc2x1xb5lYiB2eXR2w6HFmWVq" +
                "w61jw61jaCBkxa92xJtydTEXMBUGA1UEYQwOTlRSQ1otMTkxMjIwNjMxCzAJBgNVBAYTAkNaMB4XDTI2MDUxMzA5NDUxOVoXDTI3" +
                "MDUxNDA5NDUxOVowPDEWMBQGA1UEDQwNZnl6aWNrYSBvc29iYTEVMBMGA1UEAwwMQ1o4NTUxMDE1NzA0MQswCQYDVQQGEwJDWjCC" +
                "ASIwDQYJKoZIhvcNAQEBBQADggEPADCCAQoCggEBAMt37zRbZQ3Kvx1+MleFDV1vYeMZDko8+7BYe7k2bs7apLCJa4Hy1dLBnuvy" +
                "2o5Cv1psSzczpeuuRRnYATExk9SubV01Gfv+upjaeiezJWUj9JC89AcI6Uouuoatfy5AfHby1Og9+lJEjYb72Wfw1pTnQvn9Ye9j" +
                "W9N39iC2YsA5LBfElAFnjefAhpBMKVB2euCetrroONcwm8vYPWaQjIdQhKRZMZ8BtHpsOJWfs5zhnVkJmXi4lEq8Bpq//AxTxaP/" +
                "TSmqw7motTpmeTIwhzvJnVzLBp1G6uQXAfLJylPYM/fM/ZFVbR7loeRvzFDBCWKqCYBkf9WsU1J6ED3QJ2ECAwEAAaOBpzCBpDBS" +
                "BgNVHSAESzBJMEcGDCqBS4mPjw8KAmYAATA3MDUGCCsGAQUFBwICMCkMJ1RvdG8gamUgY2VydCBwb3V6ZSBwcm8gdGVzdG92w6Fu" +
                "w60gRUVUMjAOBgNVHQ8BAf8EBAMCBsAwHQYDVR0OBBYEFKzmU+eeq0qPlWIrsmruEaONGYgOMB8GA1UdIwQYMBaAFJ7COllA+NoI" +
                "ba0za0Uee2JISVF3MA0GCSqGSIb3DQEBCwUAA4IBAQC1IFV3VqMsiO+XHQxe1kXjf/fvC8Q+TqxKXiLNRFUfTthy/+/M/fkrZjlM" +
                "YJDBGVLy7yUXfFJEyJ92Qul9dfAnGRSkx3uWVDD/nMfTT1CvCH6P6gPy3m4v5VUduYavz+hi3z30AMlRqlUOSfxnanSBRLnf7FAJ" +
                "LunGfeQLMxPLSTGI4PhPQqdgTEfVhxmmVnAFO+Dyd7wlt4OGRt5TLOFJeoAFVieDEOrduUTBxFh2BfTJ+qR9UnJvU0YYsAg1uePB" +
                "ivD+U7X9p7ujGzPE6jgwbU5k9Q5r1hivY2lElWlFRwQL6uPfpi2sQ/kgZPwTDhs6uJCGucU8lup94Z4hsYdq",
    )

    val ALL = listOf(CZ00000019, CZ683555118, CZ8551015704)
}
