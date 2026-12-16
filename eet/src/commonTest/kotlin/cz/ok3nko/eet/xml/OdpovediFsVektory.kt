// Vygenerováno: .venv/bin/python tools/eet-verify/gen_xsw_vectors.py (docs/37 kap. 10.2). Ručně neupravovat;
// očekávání ověří Python: gen_xsw_vectors.py --kontrola <tento soubor>, Kotlin: OdpovediFsVektoryTest.
package cz.ok3nko.eet.xml

/**
 * Vektory ověření podpisu odpovědi FS (docs/37 kap. 10.2), všechny odvozené z pravé odpovědi PG `a_prijato`
 * (Body beze změny): XSW s podpisem FS, syntetické certifikáty od [TEST_KOTVY] a profil mimo krok 0.
 */
internal object OdpovediFsVektory {

    /**
     * [kotvy] `ICA` = `KotvyFs.VYCHOZI`, `TEST` = [TEST_KOTVY]; [pg], [produkce] = očekávaný výsledek v prostředí:
     * `OVEREN`, `OVEREN_CN_NEZNAME`, `JINE_PROSTREDI` nebo `NEOVEREN_<DuvodNeovereni>`. [jdkPlatny] = JDK
     * `DOMValidateContext` podpis přijme (kryptograficky platný). [zdroj] = název v `C14nVektory.ODPOVEDI`
     * (pak [b64] null), jinak [b64] = surové tělo.
     */
    class Vektor(
        val nazev: String,
        val popis: String,
        val kotvy: String,
        val pg: String,
        val produkce: String,
        val jdkPlatny: Boolean,
        val zdroj: String?,
        val b64: String?,
    )

    /** `dat_prij` odpovědi `a_prijato` (2026-12-16T14:18:09+00:00), s od epochy. */
    const val DAT_PRIJ_A: Long = 1797430689L

    /** Syntetické kotvy (DER, Base64): platná a prošlá k [DAT_PRIJ_A]; klíče zanikly s generátorem. */
    val TEST_KOTVY: List<String> = listOf(
        "MIIDbTCCAlWgAwIBAgIUX7U1I2K154+JEA9w0lIWNdhBSX0wDQYJKoZIhvcNAQELBQAwTTEcMBoGA1UEAwwTVEVTVCBJLkNB" +
            "IFB1YmxpYyBDQTELMAkGA1UEBhMCQ1oxIDAeBgNVBAoMF1NZTlRFVElDS1kg4oCTIGplbiB0ZXN0MB4XDTI2MDEwMTAwMDAw" +
            "MFoXDTMwMDEwMTAwMDAwMFowTTEcMBoGA1UEAwwTVEVTVCBJLkNBIFB1YmxpYyBDQTELMAkGA1UEBhMCQ1oxIDAeBgNVBAoM" +
            "F1NZTlRFVElDS1kg4oCTIGplbiB0ZXN0MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAtkdk2IX9zz3EwsIqvIkC" +
            "bR2t8LJyJXNfYsLpzTNDEGua3aFjrnKdp8Lbmgjvel9qTtc4TrK1SUYQkaYqD8KIN8iuWNz0i9FWFS3imYb/5+xqeWFNG8vH" +
            "P+FrtlirVmZ9NvomQoQ6DNeQaNkDYIpVUfjW6e9Qgk9uYsScdcUCnvcEGEUZfMmWuZdGe8Ho5JtWbN4oIiM8NGDkiyUqe0wc" +
            "RiG4hvu8S8QFK4r4wKqkLz7LQaXUDCkKuYzi2d5xREwdp0ZH3KVUVrnWIeI31ELl+cdeazWnI/T6lkm6SpJcMmA6xQY43Q3L" +
            "aid4FA/k1YPsD1qYJ7EEchSFkEP4CjHd0wIDAQABo0UwQzASBgNVHRMBAf8ECDAGAQH/AgEAMA4GA1UdDwEB/wQEAwIBBjAd" +
            "BgNVHQ4EFgQUJYblMirFbZsloB/TPqrN3nvE82owDQYJKoZIhvcNAQELBQADggEBADVtn5llPFAbBaPxYOUF0edZqOAQnjUZ" +
            "2Yfg/jhwVh7Kymgk3/FsExUtHV2IU4ydKaawYjySmptWvsVnBqnu41CnWc6JpJ+rUJHU/JEDLxpt57tnrCWlHtFR0YO9YALG" +
            "OUAiw8VWx+uibWEVYLInzUkEkEo9d3+RpW5iQ1LclIV+yIhOMkSBVH4+COCAOOwF772rWYcxKfMG1ta/foinwt+DQiK1XJdJ" +
            "qIUsZgPWVLUVBrJ6RBuO7NlKSG2SZnUOUBntVj2jww2YY1zZgzh2nJHrfnRFTcq5XFP2/+F1N0t9c8dj896YfnEDQniuf6li" +
            "JzhNTfcbJqcVriiYYoVzWIA=",
        "MIIDYzCCAkugAwIBAgIUT/xXJ1hf9sjxvSp7FlEX9e12DXMwDQYJKoZIhvcNAQELBQAwSDEXMBUGA1UEAwwOVEVTVCBDQSBw" +
            "cm9zbGExCzAJBgNVBAYTAkNaMSAwHgYDVQQKDBdTWU5URVRJQ0tZIOKAkyBqZW4gdGVzdDAeFw0yNDAxMDEwMDAwMDBaFw0y" +
            "NjA2MDEwMDAwMDBaMEgxFzAVBgNVBAMMDlRFU1QgQ0EgcHJvc2xhMQswCQYDVQQGEwJDWjEgMB4GA1UECgwXU1lOVEVUSUNL" +
            "WSDigJMgamVuIHRlc3QwggEiMA0GCSqGSIb3DQEBAQUAA4IBDwAwggEKAoIBAQDGNoCO/g2mnjyp6XY5g+GsmT2fApUmKOys" +
            "0gRxipwKpGfCAiaTh+Cw8yjRqaMM/doDuXncamwK7TybQW9kq7CEHaOuI6vMeKlpeZeFVpjfE0DDIrvJP1zog+l0MYRKKDs4" +
            "IyilxCbH6S1+nyiMy1moT2naM5TF8mQ4n3ERqZwpu3rezUsrUjUPD+YNN7ubW3vxwjZ1B6VNPGFkPZEwWd3Btgk+qL7DSnzL" +
            "t9+q1eo6YJvZQlYpHGQmI+1XULfDVB9H+oZA+jvvAitPiany2XGonNWVI4oJZODekpnEuAcdjZHJrfnOUPCiy8fD5uXNjMWE" +
            "TIRLS4zPYljI3wz5rkYvAgMBAAGjRTBDMBIGA1UdEwEB/wQIMAYBAf8CAQAwDgYDVR0PAQH/BAQDAgEGMB0GA1UdDgQWBBQI" +
            "XMPlbgrwSosx9T0c0kndZvVPWDANBgkqhkiG9w0BAQsFAAOCAQEAHCXJEXsIJ21tCUu8xMRHCirrorWhyRiyCfU+YvYopRdF" +
            "GTzwccoiMC0cdmRDCC34RLv+d9rErow70ilw6zVtFTVglOkjM2cZT0DmZQfYA0Ur5pcAJpEyZhcXb/z8Xg8udclNTuF8Uz9t" +
            "XNIcwLIg+y6WWkiP9meIxHEt87PT5EI0RUUVx7iv9d4QdXa1TcRWNZHbg/bKrWD+Z1A2RgLctdCXbApfgoEXTSfFNIMdiN0Y" +
            "EvzsHHt6PScEPZzO16QkoL57o+B/C/0dpGeZ9QpWEerDYvuEatWJdAgQz6HqNAm2Teqeb3IbHSleY5HxU0ViOD9lTVaPdcM3" +
            "ZQkJqr7EVQ==",
    )

    /** `I.CA Root CA/RSA 05/2022` (DER, Base64), SHA-256 d279c01a12e8dd9a…; jen testy (docs/37 kap. 6.1). */
    const val KOREN_ICA_05_2022: String = "MIIFwzCCA6ugAwIBAgIEBfXhAjANBgkqhkiG9w0BAQ0FADB4MSEwHwYDVQQDDBhJLkNBIFJv" +
        "b3QgQ0EvUlNBIDA1LzIwMjIxLTArBgNVBAoMJFBydm7DrSBjZXJ0aWZpa2HEjW7DrSBhdXRv" +
        "cml0YSwgYS5zLjEXMBUGA1UEYQwOTlRSQ1otMjY0MzkzOTUxCzAJBgNVBAYTAkNaMB4XDTIy" +
        "MDUwMzEyMDUwMFoXDTQ3MDUwMzEyMDUwMFoweDEhMB8GA1UEAwwYSS5DQSBSb290IENBL1JT" +
        "QSAwNS8yMDIyMS0wKwYDVQQKDCRQcnZuw60gY2VydGlmaWthxI1uw60gYXV0b3JpdGEsIGEu" +
        "cy4xFzAVBgNVBGEMDk5UUkNaLTI2NDM5Mzk1MQswCQYDVQQGEwJDWjCCAiIwDQYJKoZIhvcN" +
        "AQEBBQADggIPADCCAgoCggIBALI/FKJKQK/bDCQ4rD4u2Y3X3Zo4vey4yPbde1t0CRgVlZnR" +
        "1y5inR4vB41NFBxi/QOVsos0n68i/Ap2yI8TJWrOTxKCo6gELj1H4cL7zJ4XrheMdbQZ9bkM" +
        "3j5jbg1dg1fU+zjmQjLPJbQyk9sImf/eq7x/hjPsNr1Uo2Mz1XBa6KY7Svmlx2Bt+P22Iptm" +
        "GAgANpZO91s5TwfHXBJCUSG5s5xr/CdKd/AeXAlh1d7bcfhjkBEMyaAcILqK/TKOh9L8rFKt" +
        "94s2a98qPXFKIh5fof/qp6hzlIGrnJMibK0g8uEJGv9vqQgdECQ4tJfAF+b2vAFHtYsrBEbH" +
        "9uxYmu01SKa0KK5XzVvpvHhdm6AnEPG3wSnkKnoteITnS765oxryT6xz9c+E0sO+B3Mau8bd" +
        "HUUOLwc0Mprn17esgEyGFaivx21NdKRh7hrBoEqTgo4jrS9C+ipqM1x+jbKudDxDG7rv2GQO" +
        "nJkHctxkUSEh7clq7rrwetU1A/x4Udr2EC+lOhEhse0FS9ffLsux1NpyJv4fEr1n+fg/P4Cz" +
        "rowIpiB+8UTPBAkFafjbUFkLQ5GdNZMkAbkyVBZSC5HdBA9/JmHT/I+lgGzQVUwaL6hba2W+" +
        "Li3bQB04o6OXj9gLWjmqdSHEiYB9qWXN/dXwPgRwmJyjaBr2syfSVjHo6PZnAgMBAAGjVTBT" +
        "MBEGA1UdIAQKMAgwBgYEVR0gADAPBgNVHRMBAf8EBTADAQH/MA4GA1UdDwEB/wQEAwIBBjAd" +
        "BgNVHQ4EFgQU+87+8S3hiIuKF0aIaqm67qoibOcwDQYJKoZIhvcNAQENBQADggIBAFnSddf9" +
        "L7Ll0uqS+B5+t4vG9c0FigKTOqbal7dfZTbzlxLmd2lMT+97FAkcb7KaXpzSW3ofw0/4yqRx" +
        "S2RHYwKGzcetZPBho33tgWd+Sq4WB8vcYSpFwnwg7SCFKMNbIQskQJoyLHPQAeEZ6NZd4Tsn" +
        "+UfRvvuKpHCakYXiw2SNRZrWfwCkmEpECc2wjQPqcwhpuw4POYHdUFlehLVsJJvVRrT8cjua" +
        "rM86G5RFNUN3mt9o7cAtlRomkbZwHymWkkyTDP0wCanfu09krPdxiHgj9Ti5y+/H6+akmSWu" +
        "wARvwuY5y47Sxv4e0Icc4HJyzZLduzMMGLn93gVe5SXC6ika3wp2fP+FakFYKUlFO8hqUVSl" +
        "6Mx+rmzzhsCP2B5cSLFpxdQeomZEh7EZ+rxpb0wE0y9MR7ebn1NJHdoRouq+T2LYR5faoXH6" +
        "EAh9GFnp8WpTnqogZiYouakkwjUnkpD77nSF0vaUHbiXOPDN6IujHRlT3bTlJu5u/pNg3wJf" +
        "EP7Dfh5EDvcSsNT8cTZU9pzoqgwQW/7jJ5jjILRQvNSczzUrKstlu4D2iRYfEo7YmOYWH/KH" +
        "6n2FJkrZV2L2lxpwrVZz/DCjK6qklzSHBTDguFZ6JcNaPPluO21Zr2CPXwm5JhBwqzyAcF4/" +
        "c7+vXjOtwYGxiLmIq1RZUjtQ1iJz"

    val VEKTORY: List<Vektor> = listOf(
        Vektor(
            nazev = "synt_pg",
            popis = "CN playground",
            kotvy = "TEST",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
            jdkPlatny = true,
            zdroj = null,
            b64 = "PD94bWwgdmVyc2lvbj0nMS4wJyBlbmNvZGluZz0nVVRGLTgnPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOmRzPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcj" +
                "IiB4bWxuczp3c3U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3Mtd3Nz" +
                "ZWN1cml0eS11dGlsaXR5LTEuMC54c2QiIHhtbG5zOndzc2U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0" +
                "LzAxL29hc2lzLTIwMDQwMS13c3Mtd3NzZWN1cml0eS1zZWNleHQtMS4wLnhzZCIgeG1sbnM6c29hcGVuYz0iaHR0cDovL3Nj" +
                "aGVtYXMueG1sc29hcC5vcmcvc29hcC9lbmNvZGluZy8iIHhtbG5zOnNvYXBlbnY9Imh0dHA6Ly9zY2hlbWFzLnhtbHNvYXAu" +
                "b3JnL3NvYXAvZW52ZWxvcGUvIiB4bWxuczpzb2FwPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VudmVsb3Bl" +
                "LyI+PHNvYXBlbnY6SGVhZGVyPjx3c3NlOlNlY3VyaXR5IHNvYXBlbnY6bXVzdFVuZGVyc3RhbmQ9IjEiPjx3c3NlOkJpbmFy" +
                "eVNlY3VyaXR5VG9rZW4gd3N1OklkPSJTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3" +
                "ZCIgRW5jb2RpbmdUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3Nz" +
                "LXNvYXAtbWVzc2FnZS1zZWN1cml0eS0xLjAjQmFzZTY0QmluYXJ5IiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9w" +
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQr" +
                "RENDQXVDZ0F3SUJBZ0lVTVhjc0NiY2pWV2xrL0s3MGx4Y1dKVGZYNnFnd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUF2" +
                "eit5YkR1OUtvNzZ1UDYxZ2JBN3hyeFZGbjY3SE10VU10SGRrY1UyNlI5UEx2RHN5TWh3VlltZDNiVGFIWElUbVFKR082NUpW" +
                "blRUajEvWHdCRlcyUmdMSUpDWkw3YUJRVklINHRGQmEwZnZWZGxBaVdBWEtmQjJEUnRrZVM5bHkrVnNubGZ2M3EwNWdzSUcv" +
                "QytHaGhVZndKZWMvd256SGY1L1ZXQXBST1p3TjVWVFRiajBTYjdkRkQ4QzUyTjVpajdHbVlpTTNtZHhmQ3ZodXRjMlhoNUxD" +
                "V2NwbFVnMU5nd2tBTG5Ndi96K1VTNnZQVkhpQTdlakNBbnQzYVRJMGpQYjVZdzZ3RjErbHRKdndUYjQxRlRxcUNHYTZwUVV2" +
                "SnpXSUFXazNmRVZldENEV2liZjl1VUkvM0I1REZLbVUvc1BycW1pM1N2WEFzVnJMbFVZV3dJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCU2ZlTHlVelVOZHVGQndZWFFYNlhmNmo1TmtW" +
                "REFmQmdOVkhTTUVHREFXZ0JRbGh1VXlLc1Z0bXlXZ0g5TStxczNlZThUemFqQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFBK2ZVVm5IdW9uUEVjNzFnK2F2YTVHU1JCSXAyNUZsYnBCa2xzbTRJN0hRb09CZU9ybGtoYUhCQzk0MGxHdEFKU1BD" +
                "RFdMWWNSYWZoUHVQdW50TmxVZUhxaVFmRTlOTjM5dm54cnVHTVc5blkrU29XTDRoaG1LME9xaUNLMm9ydW1HWWJnYzhHbldC" +
                "dTJBSXlpMFJINXhrdWhjbkl4ZHJWNlRaYlg0eThiMmNhLzFTMlBCaGQvaXp2Z1p4b0ZtVEp1YVNyY2doZ0NFYWZsbWFMaXo1" +
                "Rk9ra05tS1FTVW9hdFRKcTJUbzA3NUtxVmlZc01YK1R3QWIrLzVkTUE5RFBWVURtSUg0cXVEbm50WDlDcWRFcEZteGYwVTJ5" +
                "RXV4dnRkQ0RoTzVLVDBBOGZMMEYraDd5SEpTUEhDSmVHSGhtZTJ6elkwZlFUTHlESlZzZFZHMlVJc0M8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5qSThHSCtoWlZCYzRZRmdDQVFVRVFEWmxwZWZNejIweXdRLzEz" +
                "aENXTlNqVlRhcHFDZDhHSUpaY2tva1dZSEh4WmR6K1NlVVNYaTEzV29JUFVoLzhDeVFRSE0zMkY3OVVMK0dIZTUyNHEwUUhy" +
                "ZHJjWEdRLzdPalJQVkl5SzBjajB0RElxWWFRVTI4enpJa1lKQUpOQ095L0I2L0k2aHBGaFFsSytvNVhiYlVmRE51dGUxOExD" +
                "Q2ZuTWtXS04yMjN5R09MQVVWbGdmclFjUG5kTEJ3NC9NaGVoNGN2YjAvd0pFYzY2aG11aWkvVHUvM2N3NlBwSjRhV2w2Yms1" +
                "RzZHVWlyNmxoWHhCeWFuZzdMbXdnaGVSdWlTemQ2UVAwdFZqNUc5OGlRL0R4enVsVUw3VytGenhQaEV5R1A2M0k5bDBiMTZj" +
                "d2xyVXlnWWZteTBnb3N1K0E9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
                "ZSB4bWxucz0iIj48d3NzZTpSZWZlcmVuY2UgVVJJPSIjU2VjdXJpdHlUb2tlbi0yMzhlNDM4Ny04YWM0LTQxMTAtOGQ5MS05" +
                "ODZhNjJiY2EwN2QiIFZhbHVlVHlwZT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAw" +
                "NDAxLXdzcy14NTA5LXRva2VuLXByb2ZpbGUtMS4wI1g1MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlPjwv" +
                "S2V5SW5mbz48L1NpZ25hdHVyZT48L3dzc2U6U2VjdXJpdHk+PC9zb2FwZW52OkhlYWRlcj48c29hcGVudjpCb2R5IHdzdTpJ" +
                "ZD0iQm9keS03M2UxN2RiOS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIiPjxlZXQ6T2Rwb3ZlZD48ZWV0OkhsYXZpY2th" +
                "IHV1aWRfenByYXZ5PSIzM2E0ZGUxOS0wMjg5LTQ3MzQtYTM4ZC1hYThmYzY5OGNjZTUiIGRhdF9wcmlqPSIyMDI2LTEyLTE2" +
                "VDE1OjE4OjA5KzAxOjAwIi8+PGVldDpQb3R2cnplbmkgcG9rPSJjMDUxNzhiNy02MDM5LTQ4OWUtYWQ1Zi05ODZhNjJiYzFi" +
                "OTEtZmYiIHRlc3Q9InRydWUiLz48L2VldDpPZHBvdmVkPjwvc29hcGVudjpCb2R5Pjwvc29hcGVudjpFbnZlbG9wZT4=",
        ),
        Vektor(
            nazev = "synt_produkce",
            popis = "CN produkce",
            kotvy = "TEST",
            pg = "JINE_PROSTREDI",
            produkce = "OVEREN",
            jdkPlatny = true,
            zdroj = null,
            b64 = "PD94bWwgdmVyc2lvbj0nMS4wJyBlbmNvZGluZz0nVVRGLTgnPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOmRzPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcj" +
                "IiB4bWxuczp3c3U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3Mtd3Nz" +
                "ZWN1cml0eS11dGlsaXR5LTEuMC54c2QiIHhtbG5zOndzc2U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0" +
                "LzAxL29hc2lzLTIwMDQwMS13c3Mtd3NzZWN1cml0eS1zZWNleHQtMS4wLnhzZCIgeG1sbnM6c29hcGVuYz0iaHR0cDovL3Nj" +
                "aGVtYXMueG1sc29hcC5vcmcvc29hcC9lbmNvZGluZy8iIHhtbG5zOnNvYXBlbnY9Imh0dHA6Ly9zY2hlbWFzLnhtbHNvYXAu" +
                "b3JnL3NvYXAvZW52ZWxvcGUvIiB4bWxuczpzb2FwPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VudmVsb3Bl" +
                "LyI+PHNvYXBlbnY6SGVhZGVyPjx3c3NlOlNlY3VyaXR5IHNvYXBlbnY6bXVzdFVuZGVyc3RhbmQ9IjEiPjx3c3NlOkJpbmFy" +
                "eVNlY3VyaXR5VG9rZW4gd3N1OklkPSJTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3" +
                "ZCIgRW5jb2RpbmdUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3Nz" +
                "LXNvYXAtbWVzc2FnZS1zZWN1cml0eS0xLjAjQmFzZTY0QmluYXJ5IiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9w" +
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUVB" +
                "akNDQXVxZ0F3SUJBZ0lVSU81azlLYkZuSSt4UnhqbWJtai9KbjFsUjRvd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZd3hO" +
                "VEF6QmdOVkJBTU1MRk53YjJ4bFkyNWxJSFJsWTJodWFXTnJaU0I2WVhKcGVtVnVhU0J6Y0hKaGRtTmxJR1JoYm1VZ1JVVlVN" +
                "UXN3Q1FZRFZRUUdFd0pEV2pFdE1Dc0dBMVVFQ2d3a1IyVnVaWExEb1d4dXc2MGdabWx1WVc3RWpXN0RyU0RGbVdWa2FYUmxi" +
                "SE4wZHNPdE1SY3dGUVlEVlFSaERBNU9WRkpEV2kwM01qQTRNREEwTXpDQ0FTSXdEUVlKS29aSWh2Y05BUUVCQlFBRGdnRVBB" +
                "RENDQVFvQ2dnRUJBS1VtRGpDejY2MzBiQ1FUQ1N4SG9HUnBUQktPQWJhRElLYlo0aGdVVGl6UXF5Y0RVR2VrdTdab2JzdlUx" +
                "UmFmRW5DZlJQY2k5Z2FmQlZsWlExN3pmbVM1aEJQV29XTDJDOFYzdHlrWkhzTVZLdm9od2JKcFFsL3BHNzAzMEpTZ05JUEFx" +
                "b0J3ZW5ZY284ZXVtckgxdk9SQ3VhVjlaTDlESk1IeU1OZVJ1ZFo3MzlBQkxIc2dVbmc1WXIxWXdSTk1kbFp5SDJacWFZZzB6" +
                "bVRGSVdFWHlMc1hieXBrNzV2ZjJYd0c0Y3JCT2R0eks1RC9obUorMVVzczdjSytKRCtGYmlPOEEwZjFWc2UxSVUrbm5OVXE1" +
                "aTR1dzV2Q0UrWnJLR3FRVjlpakljTktSL3B5ZDBtWXRmWldKVW55Y3c4UDVybEZrZGtZT1hoUW9GL3NBZGMrSy9zQ0F3RUFB" +
                "YU9CbVRDQmxqQU9CZ05WSFE4QkFmOEVCQU1DQmVBd0NRWURWUjBUQkFJd0FEQWRCZ05WSFE0RUZnUVVzNmMrSmIzQWV3bVVX" +
                "U2F0L1Y5Qyt5NzNFWWN3SHdZRFZSMGpCQmd3Rm9BVUpZYmxNaXJGYlpzbG9CL1RQcXJOM252RTgyb3dIUVlEVlIwbEJCWXdG" +
                "QVlJS3dZQkJRVUhBd1FHQ0NzR0FRVUZCd01DTUJvR0ExVWRJQVFUTUJFd0R3WU5Ld1lCQkFHQnVFZ0tBVWNCQVRBTkJna3Fo" +
                "a2lHOXcwQkFRMEZBQU9DQVFFQUlrQk1RbFRXeVk4VG1mYzdGdWlaTm5wTnRVZkkyRDQ5V1puY1cwcVFCZ2FQNHJXdnZjMGw4" +
                "aTI3VTRJdlN1K1J2SzFlTGdjNlhvcUladXVHaWNxVVZKa0Q2TnlzRFRpMVcvYm9SWFBwMy94V2RRQUlFZVY4S1poUHFlMERs" +
                "OWtKbjFsWGNTMmdIQjhLR1BVbjNrRXQ3bFA2N2FWU3RoaHYxU0xHSmU2S09GU0hwS2NkOWtPTTFzdjl3bFU2eFViQlZ4MGdq" +
                "YmF0MjdodlYvTlBQb2V6TkYxQ3d5eHorZFRTQ1I1aTNicjJCYnVPK0hISEhRWkNJWWM5dEhoR2M0MUFKeXNNUkJ5aFhTYUFn" +
                "dnp0VWJSenpHRndJbWJSWGl0K0YwMFJnRlVDd25VOFpNaFpUWXgzMVpkSzM2dmx6dTZFQjRRVks2WDQ3bW1ERnVuNG5VQWdL" +
                "dz09PC93c3NlOkJpbmFyeVNlY3VyaXR5VG9rZW4+PFNpZ25hdHVyZSB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC8w" +
                "OS94bWxkc2lnIyI+CjxTaWduZWRJbmZvPgogIDxDYW5vbmljYWxpemF0aW9uTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3" +
                "dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgPFNpZ25hdHVyZU1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93" +
                "d3cudzMub3JnLzIwMDEvMDQveG1sZHNpZy1tb3JlI3JzYS1zaGEyNTYiLz4KICA8UmVmZXJlbmNlIFVSST0iI0JvZHktNzNl" +
                "MTdkYjktMDViNi00YjRkLThhMmMtOTg2YTYyYmNkZWZiIj4KICAgIDxUcmFuc2Zvcm1zPgogICAgICA8VHJhbnNmb3JtIEFs" +
                "Z29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgICA8L1RyYW5zZm9ybXM+CiAg" +
                "ICA8RGlnZXN0TWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8wNC94bWxlbmMjc2hhMjU2Ii8+CiAg" +
                "ICA8RGlnZXN0VmFsdWU+Wk1vTnVtNFBBdW1BWitoZkVqMUVjeE0xUEpMb2taejZFd002MnpHV1lpdz08L0RpZ2VzdFZhbHVl" +
                "PgogIDwvUmVmZXJlbmNlPgo8L1NpZ25lZEluZm8+CiAgICA8U2lnbmF0dXJlVmFsdWU+bWFGUTdNYVlSZ2cyOVhDQWM4N1Az" +
                "MTNubzV2SDhHd3BxMld3RWRDdUhiOWs3aU1ydTY1eThmSDNVRy9penZyekRvWmlWenFHUDFrdVFJRVNKbVpWcVJWcWVMTTcr" +
                "ZEtnRmtSbXVHSHN3TGE4c2kybW5SQU9XTVRSWjdZUTJOcFRsMnNZVk9aQzErQm9ha3NHNHBMcmQxZlJGU04rS3dwNHg3S1Rw" +
                "Vmo5OFVCMU8wZmV4M05NbDgvUDU3SmdPUDhnWFdUL2tVUDkxbVovOTVrUnpVTUhyZmZMVzY0RUd2U2ZjZHZOaytiTXRKcjNq" +
                "eXpyNytEZm45amtXUHhleWI1U0gzYUxoc21aaDB2UDljTVFxY3pzeXVZYnB3ZkxLSzJxeXAySUJvSEtBWUEwTW53UVYranZ2" +
                "azF4U2FmaFErUTM0cy9tRVZqNEs0SnZjb1JzK2hwdnpnPT08L1NpZ25hdHVyZVZhbHVlPjxLZXlJbmZvPjx3c3NlOlNlY3Vy" +
                "aXR5VG9rZW5SZWZlcmVuY2UgeG1sbnM9IiI+PHdzc2U6UmVmZXJlbmNlIFVSST0iI1NlY3VyaXR5VG9rZW4tMjM4ZTQzODct" +
                "OGFjNC00MTEwLThkOTEtOTg2YTYyYmNhMDdkIiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8y" +
                "MDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiLz48L3dzc2U6U2VjdXJpdHlU" +
                "b2tlblJlZmVyZW5jZT48L0tleUluZm8+PC9TaWduYXR1cmU+PC93c3NlOlNlY3VyaXR5Pjwvc29hcGVudjpIZWFkZXI+PHNv" +
                "YXBlbnY6Qm9keSB3c3U6SWQ9IkJvZHktNzNlMTdkYjktMDViNi00YjRkLThhMmMtOTg2YTYyYmNkZWZiIj48ZWV0Ok9kcG92" +
                "ZWQ+PGVldDpIbGF2aWNrYSB1dWlkX3pwcmF2eT0iMzNhNGRlMTktMDI4OS00NzM0LWEzOGQtYWE4ZmM2OThjY2U1IiBkYXRf" +
                "cHJpaj0iMjAyNi0xMi0xNlQxNToxODowOSswMTowMCIvPjxlZXQ6UG90dnJ6ZW5pIHBvaz0iYzA1MTc4YjctNjAzOS00ODll" +
                "LWFkNWYtOTg2YTYyYmMxYjkxLWZmIiB0ZXN0PSJ0cnVlIi8+PC9lZXQ6T2Rwb3ZlZD48L3NvYXBlbnY6Qm9keT48L3NvYXBl" +
                "bnY6RW52ZWxvcGU+",
        ),
        Vektor(
            nazev = "synt_cn_nezname",
            popis = "neznámé CN",
            kotvy = "TEST",
            pg = "OVEREN_CN_NEZNAME",
            produkce = "OVEREN_CN_NEZNAME",
            jdkPlatny = true,
            zdroj = null,
            b64 = "PD94bWwgdmVyc2lvbj0nMS4wJyBlbmNvZGluZz0nVVRGLTgnPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOmRzPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcj" +
                "IiB4bWxuczp3c3U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3Mtd3Nz" +
                "ZWN1cml0eS11dGlsaXR5LTEuMC54c2QiIHhtbG5zOndzc2U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0" +
                "LzAxL29hc2lzLTIwMDQwMS13c3Mtd3NzZWN1cml0eS1zZWNleHQtMS4wLnhzZCIgeG1sbnM6c29hcGVuYz0iaHR0cDovL3Nj" +
                "aGVtYXMueG1sc29hcC5vcmcvc29hcC9lbmNvZGluZy8iIHhtbG5zOnNvYXBlbnY9Imh0dHA6Ly9zY2hlbWFzLnhtbHNvYXAu" +
                "b3JnL3NvYXAvZW52ZWxvcGUvIiB4bWxuczpzb2FwPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VudmVsb3Bl" +
                "LyI+PHNvYXBlbnY6SGVhZGVyPjx3c3NlOlNlY3VyaXR5IHNvYXBlbnY6bXVzdFVuZGVyc3RhbmQ9IjEiPjx3c3NlOkJpbmFy" +
                "eVNlY3VyaXR5VG9rZW4gd3N1OklkPSJTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3" +
                "ZCIgRW5jb2RpbmdUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3Nz" +
                "LXNvYXAtbWVzc2FnZS1zZWN1cml0eS0xLjAjQmFzZTY0QmluYXJ5IiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9w" +
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQ0" +
                "RENDQXNpZ0F3SUJBZ0lVQXJDc2c5SktxNWYrUGZVVFhhSjlKTjFlMzlRd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2F6RVVN" +
                "QklHQTFVRUF3d0xSVVZVSUc1dmRtVWdRMDR4Q3pBSkJnTlZCQVlUQWtOYU1TMHdLd1lEVlFRS0RDUkhaVzVsY3NPaGJHN0Ry" +
                "U0JtYVc1aGJzU05ic090SU1XWlpXUnBkR1ZzYzNSMnc2MHhGekFWQmdOVkJHRU1EazVVVWtOYUxUY3lNRGd3TURRek1JSUJJ" +
                "akFOQmdrcWhraUc5dzBCQVFFRkFBT0NBUThBTUlJQkNnS0NBUUVBajdLQzIyZVVwNjdHTHczTVNDa1pscG9qcE91N21IV08r" +
                "MExTdjU2dmp3VVJLZEptMDFyNDZha29IaG5za0hmSXRyZGx2c0Z5Zjd2dDNXN2xDTlJTOTBHSXNWdGpsU25PWkNyQnZqdEFa" +
                "YUZEdXgrUllHNHRCWE16aHJtR3RjVmxwc1RuaFlHa20zRG9JaStlSUZzQ205NUxNeDdhMGRLUnlHUTRqVmszZ1FOakZjTDJy" +
                "QWM1TWdGdUkzdE11RExDdHNUSHRnQkVCZHAzVU93d2xhcnFwZ2hsZC9NUE54VGRmUkxPSmxMUjZzWnRWbEM5ZzJrTXR5RGRM" +
                "THFaNGlKcE1uL2t1NjB0dzlQaFN5K0xSaWpjT0N4ZEN5T1VLNmoxNnREZ1U0V2p3UTZzOUptUzl6ZUZ6VGR3bUM1c2w0L0sx" +
                "d3QxRnJZVm0wR0plYmpuQTBEYlVRSURBUUFCbzRHWk1JR1dNQTRHQTFVZER3RUIvd1FFQXdJRjREQUpCZ05WSFJNRUFqQUFN" +
                "QjBHQTFVZERnUVdCQlN0UzlmRS9JcFRSQVU0dS9YTlJSWlpEQ3hQS0RBZkJnTlZIU01FR0RBV2dCUWxodVV5S3NWdG15V2dI" +
                "OU0rcXMzZWU4VHphakFkQmdOVkhTVUVGakFVQmdnckJnRUZCUWNEQkFZSUt3WUJCUVVIQXdJd0dnWURWUjBnQkJNd0VUQVBC" +
                "ZzByQmdFRUFZRzRTQW9CUndFQk1BMEdDU3FHU0liM0RRRUJEUVVBQTRJQkFRQmdYOVlCeEJ5SUpuRmdXTzhLWTNLNGpuY0ln" +
                "YzV2ME5NQ0V5eXBVZXVVY1ZQOFFoTysyTkxJWWg1ZkcxNlNHMzFVSGVOSVNRYmgzbXdDQVh1eHBTZi9WWm4zZ0tFQkxMaHh2" +
                "ZllBbXJ2RUFCajBlOVlFa3ZxNWZhVWNkQlpyeGx2Zkx2cXJEWE1jVFQvMnpoYXBJdUZEUjJHdmFoVk9ZRk0yUGMyT01TT3V2" +
                "Q1lWbjQ3K2c1UCsrTWh2dW9lSE9pajdvaHR6ZWhwYWJBUW4wQW1RQ1RXRmRjc0RKbnNKc2MwSzBUa3lMc2dYOENuSU85ZEJN" +
                "VmtSVGV6bHdsY3EvTnFMc3NpQlQvTzNiMmRPUUt6S2JpNTJ5d21tRktQbG1IYXRWUmZHeCtXTHBEaHpDaVNQZFNydGJHMVpU" +
                "RG5Oakk1TXpFVzZ6Rmh2NE1hZnN1eVNJTEFhPC93c3NlOkJpbmFyeVNlY3VyaXR5VG9rZW4+PFNpZ25hdHVyZSB4bWxucz0i" +
                "aHR0cDovL3d3dy53My5vcmcvMjAwMC8wOS94bWxkc2lnIyI+CjxTaWduZWRJbmZvPgogIDxDYW5vbmljYWxpemF0aW9uTWV0" +
                "aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgPFNpZ25hdHVyZU1l" +
                "dGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZHNpZy1tb3JlI3JzYS1zaGEyNTYiLz4KICA8" +
                "UmVmZXJlbmNlIFVSST0iI0JvZHktNzNlMTdkYjktMDViNi00YjRkLThhMmMtOTg2YTYyYmNkZWZiIj4KICAgIDxUcmFuc2Zv" +
                "cm1zPgogICAgICA8VHJhbnNmb3JtIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4j" +
                "Ii8+CiAgICA8L1RyYW5zZm9ybXM+CiAgICA8RGlnZXN0TWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAw" +
                "MS8wNC94bWxlbmMjc2hhMjU2Ii8+CiAgICA8RGlnZXN0VmFsdWU+Wk1vTnVtNFBBdW1BWitoZkVqMUVjeE0xUEpMb2taejZF" +
                "d002MnpHV1lpdz08L0RpZ2VzdFZhbHVlPgogIDwvUmVmZXJlbmNlPgo8L1NpZ25lZEluZm8+CiAgICA8U2lnbmF0dXJlVmFs" +
                "dWU+U2JMQlNkU0tESWp2cVFLRmg2UjhxSHBWaktQRDdNaFBtVEZLaTFueXVJbnpnUkV0dTc2b1kwTE93Z0Q1Y2NzYWMxYTJ5" +
                "eEdGSkQ5N01MMmUrcW5tNW1wVFlRNHhLaVdoWHpIUTYvb1FMeG9QY2JmQnRCZkhjaDRMeXcyS21lcm9DcHhpcElRU0JzazlC" +
                "aDV2bXdhVXE2OU1JNWRvSEhsNkcxTFVIY05Rdk5Ka3JSQVRITnA2Ylk4MVRjOFdTZ3czMmpoVHYxTEJrS0phNzFSUTBBalpy" +
                "Kzl2Rmdub1l2SkhvMFdGcnh2NE9NYWhOYzA2MEl0ZDR3dDN1TXBiUFd3TDVYcFFiUjEzTThEeGY0a3dKRGtnYkxXVU5NTlFO" +
                "aU0reTI5ZWdtTWJ2b0twTTh2MzhmRDgrV3haY2RiMmpLZ0dZNHZIQ3k0N0MyQytETUIrVmZwZ3NnPT08L1NpZ25hdHVyZVZh" +
                "bHVlPjxLZXlJbmZvPjx3c3NlOlNlY3VyaXR5VG9rZW5SZWZlcmVuY2UgeG1sbnM9IiI+PHdzc2U6UmVmZXJlbmNlIFVSST0i" +
                "I1NlY3VyaXR5VG9rZW4tMjM4ZTQzODctOGFjNC00MTEwLThkOTEtOTg2YTYyYmNhMDdkIiBWYWx1ZVR5cGU9Imh0dHA6Ly9k" +
                "b2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNY" +
                "NTA5djMiLz48L3dzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5jZT48L0tleUluZm8+PC9TaWduYXR1cmU+PC93c3NlOlNlY3Vy" +
                "aXR5Pjwvc29hcGVudjpIZWFkZXI+PHNvYXBlbnY6Qm9keSB3c3U6SWQ9IkJvZHktNzNlMTdkYjktMDViNi00YjRkLThhMmMt" +
                "OTg2YTYyYmNkZWZiIj48ZWV0Ok9kcG92ZWQ+PGVldDpIbGF2aWNrYSB1dWlkX3pwcmF2eT0iMzNhNGRlMTktMDI4OS00NzM0" +
                "LWEzOGQtYWE4ZmM2OThjY2U1IiBkYXRfcHJpaj0iMjAyNi0xMi0xNlQxNToxODowOSswMTowMCIvPjxlZXQ6UG90dnJ6ZW5p" +
                "IHBvaz0iYzA1MTc4YjctNjAzOS00ODllLWFkNWYtOTg2YTYyYmMxYjkxLWZmIiB0ZXN0PSJ0cnVlIi8+PC9lZXQ6T2Rwb3Zl" +
                "ZD48L3NvYXBlbnY6Qm9keT48L3NvYXBlbnY6RW52ZWxvcGU+",
        ),
        Vektor(
            nazev = "synt_sha256",
            popis = "vydavatel podepsal sha256WithRSA",
            kotvy = "TEST",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
            jdkPlatny = true,
            zdroj = null,
            b64 = "PD94bWwgdmVyc2lvbj0nMS4wJyBlbmNvZGluZz0nVVRGLTgnPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOmRzPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcj" +
                "IiB4bWxuczp3c3U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3Mtd3Nz" +
                "ZWN1cml0eS11dGlsaXR5LTEuMC54c2QiIHhtbG5zOndzc2U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0" +
                "LzAxL29hc2lzLTIwMDQwMS13c3Mtd3NzZWN1cml0eS1zZWNleHQtMS4wLnhzZCIgeG1sbnM6c29hcGVuYz0iaHR0cDovL3Nj" +
                "aGVtYXMueG1sc29hcC5vcmcvc29hcC9lbmNvZGluZy8iIHhtbG5zOnNvYXBlbnY9Imh0dHA6Ly9zY2hlbWFzLnhtbHNvYXAu" +
                "b3JnL3NvYXAvZW52ZWxvcGUvIiB4bWxuczpzb2FwPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VudmVsb3Bl" +
                "LyI+PHNvYXBlbnY6SGVhZGVyPjx3c3NlOlNlY3VyaXR5IHNvYXBlbnY6bXVzdFVuZGVyc3RhbmQ9IjEiPjx3c3NlOkJpbmFy" +
                "eVNlY3VyaXR5VG9rZW4gd3N1OklkPSJTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3" +
                "ZCIgRW5jb2RpbmdUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3Nz" +
                "LXNvYXAtbWVzc2FnZS1zZWN1cml0eS0xLjAjQmFzZTY0QmluYXJ5IiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9w" +
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQr" +
                "RENDQXVDZ0F3SUJBZ0lVUGRtTWVWNkJ3ZjVkcDErWHlSeTBGL1lBbmpNd0RRWUpLb1pJaHZjTkFRRUxCUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFz" +
                "eXRKcDhFRTBMdDhCQW1oSjFsZmEyVXRWQ3hzbXJidi84bHFmejFOajNXTVc1NUdQMHdFU0g3enRsUkRSMjRxQWxrL2FCQ0Fp" +
                "cm51TGdqRk5WV012UURLaWNWR1pWTTF2ZnFyQ25FOEE5NU80WDh6Q2NtU1hhYk5GYk91NGIzT3BJVzBQMHFHNndvMGRkMVJO" +
                "TUlxN3BoQ1IwTG91SkhkdncwTGpDUThxTlZ6R2Rqb2VnVll1dnVubEVCUkU3UnQreUkvLy9RRlVjVStoaWZudFJidGdvVEd3" +
                "WGx3Z0F1WkwrRmtPSkx5cGoyS0JOdEd0NVJubzdwU09VMDRrUnBZamw3U1ZyZnNLWTdZVGt0YWllNDloeTlGSmxKalFydE5W" +
                "Q1JidUt2UHRnbFczZFRYZVR1b0RCcmUyMkRXTWcyNFFHRWhiRVlCelB0RTdDMzd4a0JHNndJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUU83eHRjTThrSzlyV1luYVhNL2hTa25vMnFt" +
                "REFmQmdOVkhTTUVHREFXZ0JRbGh1VXlLc1Z0bXlXZ0g5TStxczNlZThUemFqQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkN3VUFB" +
                "NElCQVFBOUZKOE1Kam9XdEU1QVhXaVljWnRvVE9JdjFQREsybFc1QUZmblplb3ErSnFDclBmTHZLQkpYNnR3UmNid2tLZDZv" +
                "RWVHZHl4MnorWFcrdDhSTy8veXRERkxiV2dBWHZrMnY0enNlWWorWjNFbWRjc2YxUnZCQ1F5RCsxMFRXK1NXTnphenVjdGJi" +
                "UndZT1l2WE9QS004NUtWcjcydlQ0NGw1MzcrTkE5SThTem1rMDBXNTBEMnJSUUNkZmFDSmNodVNSY2xEdkFZZEQvMm91WVFO" +
                "OGJMaFFTdHVadWc2bUhQeE5ScWQrbWErMExkekdsQmtHb2JQL1NXUFFTT2VIOXRpTHI5cnBUL1diMmJSZjQyYjlyVWEwZXFD" +
                "dy9YRWFhTjJRSUgweUFVUTlEaEFEV2E1RlUwdWNuenZnN3NOMzlLaEhIalFxem1RblVoY01MZzMzVHk8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5QT2tSSmIrTTlHc2lrbVdEcW82ZHJpeHNLZHNCWVNFSkhWMU0v" +
                "UzdpaFJFbHRCTG9la1Ftc1BYWFVuamtWb0cra2xuTzJST0NRTXFvM2I5cDRvZ1BVQ3hkVDRoVE5Ba0MrK25zZXF6UVYxZ2lV" +
                "OFpUdUVVZWdYUGMxMmlQYTZUM29qMjhaeWNBR1RGa3M4d00zNVhhYldCUmxTZTdTM3B3Q1JlUy9rNFVsOVdJVGlFd1U5SkJ6" +
                "SUgzQytwVXVCeDQxZFBlWHVyVXpPMTdzd3hlLytYbE1lTXdzcmhJb1V4T05rZEpLUkNPa3FtWW9HUjd0Rk1mMDVxaTJkTU9P" +
                "VXgzSFVjZzlIb01wV2orc2tiTEZWRW5vRGdSRmMyRnExM29xY3V5aGtMUXNwaG5VNTdBYzdGUUVJVEFpNHRHSXJwclgyRlJM" +
                "THpHQWdkRXFOTEZHOW1jM3c9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
                "ZSB4bWxucz0iIj48d3NzZTpSZWZlcmVuY2UgVVJJPSIjU2VjdXJpdHlUb2tlbi0yMzhlNDM4Ny04YWM0LTQxMTAtOGQ5MS05" +
                "ODZhNjJiY2EwN2QiIFZhbHVlVHlwZT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAw" +
                "NDAxLXdzcy14NTA5LXRva2VuLXByb2ZpbGUtMS4wI1g1MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlPjwv" +
                "S2V5SW5mbz48L1NpZ25hdHVyZT48L3dzc2U6U2VjdXJpdHk+PC9zb2FwZW52OkhlYWRlcj48c29hcGVudjpCb2R5IHdzdTpJ" +
                "ZD0iQm9keS03M2UxN2RiOS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIiPjxlZXQ6T2Rwb3ZlZD48ZWV0OkhsYXZpY2th" +
                "IHV1aWRfenByYXZ5PSIzM2E0ZGUxOS0wMjg5LTQ3MzQtYTM4ZC1hYThmYzY5OGNjZTUiIGRhdF9wcmlqPSIyMDI2LTEyLTE2" +
                "VDE1OjE4OjA5KzAxOjAwIi8+PGVldDpQb3R2cnplbmkgcG9rPSJjMDUxNzhiNy02MDM5LTQ4OWUtYWQ1Zi05ODZhNjJiYzFi" +
                "OTEtZmYiIHRlc3Q9InRydWUiLz48L2VldDpPZHBvdmVkPjwvc29hcGVudjpCb2R5Pjwvc29hcGVudjpFbnZlbG9wZT4=",
        ),
        Vektor(
            nazev = "synt_sha384",
            popis = "vydavatel podepsal sha384WithRSA",
            kotvy = "TEST",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
            jdkPlatny = true,
            zdroj = null,
            b64 = "PD94bWwgdmVyc2lvbj0nMS4wJyBlbmNvZGluZz0nVVRGLTgnPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOmRzPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcj" +
                "IiB4bWxuczp3c3U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3Mtd3Nz" +
                "ZWN1cml0eS11dGlsaXR5LTEuMC54c2QiIHhtbG5zOndzc2U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0" +
                "LzAxL29hc2lzLTIwMDQwMS13c3Mtd3NzZWN1cml0eS1zZWNleHQtMS4wLnhzZCIgeG1sbnM6c29hcGVuYz0iaHR0cDovL3Nj" +
                "aGVtYXMueG1sc29hcC5vcmcvc29hcC9lbmNvZGluZy8iIHhtbG5zOnNvYXBlbnY9Imh0dHA6Ly9zY2hlbWFzLnhtbHNvYXAu" +
                "b3JnL3NvYXAvZW52ZWxvcGUvIiB4bWxuczpzb2FwPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VudmVsb3Bl" +
                "LyI+PHNvYXBlbnY6SGVhZGVyPjx3c3NlOlNlY3VyaXR5IHNvYXBlbnY6bXVzdFVuZGVyc3RhbmQ9IjEiPjx3c3NlOkJpbmFy" +
                "eVNlY3VyaXR5VG9rZW4gd3N1OklkPSJTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3" +
                "ZCIgRW5jb2RpbmdUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3Nz" +
                "LXNvYXAtbWVzc2FnZS1zZWN1cml0eS0xLjAjQmFzZTY0QmluYXJ5IiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9w" +
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQr" +
                "RENDQXVDZ0F3SUJBZ0lVTEc2TTdmY1F1YWwvc1pSOStjM2lhVzFiU1lNd0RRWUpLb1pJaHZjTkFRRU1CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUEy" +
                "dUx6YkR0Q2I0NFBBcG55SzZCajUyZTdxd3ZCRURRZXZSN2RXZUJDOHdBT0NXcDdISjdDczJMMXo1NUpTNHprZ2svdU1LMFhj" +
                "bVhrcVNSeFdWNlp3SHB0aG9CZFdWVU5XRGV5cmRJWGhRN0ZDZURkRFNXSUV0WnpOVmpUZXdLSGl1Tjg2b2hVdWZoV2RYay8z" +
                "UTNTaHNXeThiSUMwWUJxakNibDEyeG1vcVdDWHZ2V00vS3NqaEwrZk5yMkZpbVhXRTF2NldybHYzeksrMkVDNlBaTlYwUnAy" +
                "eWI0VGJXeHg3SjFVd3FBMGJxRHJuWm1KakdSSFJBRGRteWY1T09NN2N5ZlA2VUVwa1o0QVpwM0RPcU9jYWpsWXNhZkxiSVhr" +
                "R2pYeU1ONzJJWGNDMzkyMnJOUHVLT3FVZTJmNjJJQ1hPaVY5NXgwVCtzeUh0eWpJaWxhOXdJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCVGlGa1k2c25TUXRQdFA1dHR2dnhOYU85UGVk" +
                "akFmQmdOVkhTTUVHREFXZ0JRbGh1VXlLc1Z0bXlXZ0g5TStxczNlZThUemFqQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRBVUFB" +
                "NElCQVFDakhsSDUrTGlXVG1Db2RHMVhWb29TV1d6L1pzMGNSb1pqMDdQZElaVlNnalA0T1NUdWN5d2FEVGxvTW90dHMrMHFj" +
                "TEg0TFZ0eGxvdXVURlF6SGdKZE44Z0txZWNtUXdOWEZKdTYxMlo5Z1RvVnNIbGNWSXYrV2RGMTVlYnNaTFNIbm55cWNwQWRO" +
                "cjhTblFLZlpyN2s4RTVjNG5VcFU1UGRPME1jMk9pSElwa1lkODBzQjR2Q0lLRHUzK2JJQ1BKeVo1ZFpjMnBXRzRnMTJjTjNF" +
                "bHlGeGJoYWhMblZ2dTNaZFpvaUI4ZzBob0lVVUVpemxKU0NabzgvdHVCRUdNeG9ueTdQcjRWUkJVN2VLV0YxOFREdHNodGhI" +
                "MWdzSFIyM1hpa0w0Q1ZkMndwbTVvZytzSFg4cjFheDZYak1KTWJkaDRlNmlNemVNdG5FeVBRTzJlaGc8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5nc2loUERXcjFrOFRsVDNvRVlINUhwb1BzQzhkdUk1Z1pXUUdv" +
                "RURGMVJFSlNjazBhelQ3SlE2bmVhVTVCYm0xMHB3cFNkT080VlVvNEI1dmljbEVOL0wxcXdROElOVC9wbTh4d0U3cDd6aUJW" +
                "M1F4MmlQZ29nTVBPYlRzRFZnT0F4OVVyYzRFZzYvVFE3d2N2UVhwY1ZOSFQzVUpBSUt2UFYrWFh5eVdxSkZZb2djZmd1ZStP" +
                "OEVzNXk0ck5vTnRRM0lCMU1SYS9WQUtTcTZUWjA1NGx0REVOUktZWDljalBjR3YyZUU2RXBmL1R6UGdxSjIzc2duay8vM2ZN" +
                "Rlh2WHMySm9oWURjemc1RlExSVF3VFQvWHNPMUM3eXptbm9zaXNIc29YZFJpLzlXUU91cDB3U3pDN0JFV0pRS2NaWmxwVlR0" +
                "VzU4MDl1NlpIVDZGckVYcXc9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
                "ZSB4bWxucz0iIj48d3NzZTpSZWZlcmVuY2UgVVJJPSIjU2VjdXJpdHlUb2tlbi0yMzhlNDM4Ny04YWM0LTQxMTAtOGQ5MS05" +
                "ODZhNjJiY2EwN2QiIFZhbHVlVHlwZT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAw" +
                "NDAxLXdzcy14NTA5LXRva2VuLXByb2ZpbGUtMS4wI1g1MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlPjwv" +
                "S2V5SW5mbz48L1NpZ25hdHVyZT48L3dzc2U6U2VjdXJpdHk+PC9zb2FwZW52OkhlYWRlcj48c29hcGVudjpCb2R5IHdzdTpJ" +
                "ZD0iQm9keS03M2UxN2RiOS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIiPjxlZXQ6T2Rwb3ZlZD48ZWV0OkhsYXZpY2th" +
                "IHV1aWRfenByYXZ5PSIzM2E0ZGUxOS0wMjg5LTQ3MzQtYTM4ZC1hYThmYzY5OGNjZTUiIGRhdF9wcmlqPSIyMDI2LTEyLTE2" +
                "VDE1OjE4OjA5KzAxOjAwIi8+PGVldDpQb3R2cnplbmkgcG9rPSJjMDUxNzhiNy02MDM5LTQ4OWUtYWQ1Zi05ODZhNjJiYzFi" +
                "OTEtZmYiIHRlc3Q9InRydWUiLz48L2VldDpPZHBvdmVkPjwvc29hcGVudjpCb2R5Pjwvc29hcGVudjpFbnZlbG9wZT4=",
        ),
        Vektor(
            nazev = "synt_pss",
            popis = "vydavatel podepsal RSASSA-PSS",
            kotvy = "TEST",
            pg = "NEOVEREN_VYDAVATEL",
            produkce = "NEOVEREN_VYDAVATEL",
            jdkPlatny = true,
            zdroj = null,
            b64 = "PD94bWwgdmVyc2lvbj0nMS4wJyBlbmNvZGluZz0nVVRGLTgnPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOmRzPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcj" +
                "IiB4bWxuczp3c3U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3Mtd3Nz" +
                "ZWN1cml0eS11dGlsaXR5LTEuMC54c2QiIHhtbG5zOndzc2U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0" +
                "LzAxL29hc2lzLTIwMDQwMS13c3Mtd3NzZWN1cml0eS1zZWNleHQtMS4wLnhzZCIgeG1sbnM6c29hcGVuYz0iaHR0cDovL3Nj" +
                "aGVtYXMueG1sc29hcC5vcmcvc29hcC9lbmNvZGluZy8iIHhtbG5zOnNvYXBlbnY9Imh0dHA6Ly9zY2hlbWFzLnhtbHNvYXAu" +
                "b3JnL3NvYXAvZW52ZWxvcGUvIiB4bWxuczpzb2FwPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VudmVsb3Bl" +
                "LyI+PHNvYXBlbnY6SGVhZGVyPjx3c3NlOlNlY3VyaXR5IHNvYXBlbnY6bXVzdFVuZGVyc3RhbmQ9IjEiPjx3c3NlOkJpbmFy" +
                "eVNlY3VyaXR5VG9rZW4gd3N1OklkPSJTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3" +
                "ZCIgRW5jb2RpbmdUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3Nz" +
                "LXNvYXAtbWVzc2FnZS1zZWN1cml0eS0xLjAjQmFzZTY0QmluYXJ5IiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9w" +
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUVZ" +
                "RENDQXhTZ0F3SUJBZ0lVTUVPcWRWbEJXVThSOU1FazllV0lCWTFVVWt3d1FRWUpLb1pJaHZjTkFRRUtNRFNnRHpBTkJnbGdo" +
                "a2dCWlFNRUFnRUZBS0VjTUJvR0NTcUdTSWIzRFFFQkNEQU5CZ2xnaGtnQlpRTUVBZ0VGQUtJREFnRWdNRTB4SERBYUJnTlZC" +
                "QU1NRTFSRlUxUWdTUzVEUVNCUWRXSnNhV01nUTBFeEN6QUpCZ05WQkFZVEFrTmFNU0F3SGdZRFZRUUtEQmRUV1U1VVJWUkpR" +
                "MHRaSU9LQWt5QnFaVzRnZEdWemREQWVGdzB5TmpBMk1EZ3hOREU0TURsYUZ3MHlOekEyTURneE5ERTRNRGxhTUlHQ01Tc3dL" +
                "UVlEVlFRRERDSk9SVTlUVkZKRklDMGdjR3hoZVdkeWIzVnVaQ0J3Y205emRISmxaR2tnUlVWVU1Rc3dDUVlEVlFRR0V3SkRX" +
                "akV0TUNzR0ExVUVDZ3drUjJWdVpYTERvV3h1dzYwZ1ptbHVZVzdFalc3RHJTREZtV1ZrYVhSbGJITjBkc090TVJjd0ZRWURW" +
                "UVJoREE1T1ZGSkRXaTAzTWpBNE1EQTBNekNDQVNJd0RRWUpLb1pJaHZjTkFRRUJCUUFEZ2dFUEFEQ0NBUW9DZ2dFQkFOaHhu" +
                "QitINW1UOEMxMWFaWEFzS3NhK2JaU3QyWFdvZW0rSE9QZkVFRlQ2UnZPS213cGRpYUdadS9aYnRCdVExaGpkMHkyaTZQWkha" +
                "S2Rkd1BSdmg2aEF6bjNybDl6QTZhajJaeXA5NmxXMjRmaU1lWWx0dnh0b1h6cHArZkhHYjFUM0xBbkFGbHh1SlMwWnFkeTR4" +
                "MDduWUQvb1owVlgwOXhZM05KWWMySVJYd0tlQ3Q5cytNdUNwN1E3YXlHeVdUT0JVMjhsY1pyc2k4YVpkQ2ZoQTZUb0tsSXZl" +
                "WTBsOGlNeTkyTUVrY29CeGp5RW9POUEyU251S0l0MG9KL3lOUnloSERRdUxIMVowWXl0bHpPSXAwR3NuL2pKcjRBcFhTUHN4" +
                "ZW1nbFpQeTlBa3ZqN3p5RVAzaVJEOHJVb2ttdDVWRlhyZ2VSbFp3MnNqQkZjZThLdE1DQXdFQUFhT0JtVENCbGpBT0JnTlZI" +
                "UThCQWY4RUJBTUNCZUF3Q1FZRFZSMFRCQUl3QURBZEJnTlZIUTRFRmdRVThQZ0NTbFRXcDQ3SzdGS0o3NjF3ZlFkWDFaWXdI" +
                "d1lEVlIwakJCZ3dGb0FVSllibE1pckZiWnNsb0IvVFBxck4zbnZFODJvd0hRWURWUjBsQkJZd0ZBWUlLd1lCQlFVSEF3UUdD" +
                "Q3NHQVFVRkJ3TUNNQm9HQTFVZElBUVRNQkV3RHdZTkt3WUJCQUdCdUVnS0FVY0JBVEJCQmdrcWhraUc5dzBCQVFvd05LQVBN" +
                "QTBHQ1dDR1NBRmxBd1FDQVFVQW9Sd3dHZ1lKS29aSWh2Y05BUUVJTUEwR0NXQ0dTQUZsQXdRQ0FRVUFvZ01DQVNBRGdnRUJB" +
                "SitIUmtQYWwwMGZGaExGVmFYeWk1SWtQSGJsV2lrTnZCd0hEOVM2bXFINnFWcnh4U0dZd0VnOVMyaE91b05uTzVYaUlJakY5" +
                "RDk4VDNTeHRvTWlRUXpBeHUvL3FRU1FhSkp6YS93RVQ4L09ETWZFNDNGeHhDTVFpRmNmdTNkSUEyRUZEOFlQL2tCUUVRdlZ4" +
                "bUZzZ1F0N1dXTW41djlURlM0ZmVZZkpkTDREaHU4eXBxVXZkMzRPd3Y5UTBBbTlYQ1lPU3RQNklUVkZBRnZvL2Z6VkNlWW5a" +
                "akUyb2pMMlhoSWFuTmtYaHNJMGNKRVJDV2ZBUWdBbHFRZm53OENXRWNDKy9SNUI0aDgxZjBPZkxkUzlhSno0YVFNRCtQbWhR" +
                "bEV2bkl5S05CQUVpSFYrOGVLM1pCWVUzYXNrSFB2VCt4WWZJaDNsMkk3WTVVa05qNFdHcEhRPTwvd3NzZTpCaW5hcnlTZWN1" +
                "cml0eVRva2VuPjxTaWduYXR1cmUgeG1sbnM9Imh0dHA6Ly93d3cudzMub3JnLzIwMDAvMDkveG1sZHNpZyMiPgo8U2lnbmVk" +
                "SW5mbz4KICA8Q2Fub25pY2FsaXphdGlvbk1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1s" +
                "LWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1cmVNZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3ht" +
                "bGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+CiAgPFJlZmVyZW5jZSBVUkk9IiNCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJj" +
                "LTk4NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAgICAgPFRyYW5zZm9ybSBBbGdvcml0aG09Imh0dHA6Ly93d3cu" +
                "dzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAgPC9UcmFuc2Zvcm1zPgogICAgPERpZ2VzdE1ldGhvZCBBbGdv" +
                "cml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZW5jI3NoYTI1NiIvPgogICAgPERpZ2VzdFZhbHVlPlpNb051" +
                "bTRQQXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZaXc9PC9EaWdlc3RWYWx1ZT4KICA8L1JlZmVyZW5jZT4KPC9T" +
                "aWduZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPlNkQWdaWGkweU8wNjFNc3pibFRjcHNwb0FRVGFuY3Y3MWtWVG1xUXhu" +
                "UHFNcVArcC9VR2hCSU1qdjdqTG1DT1M5ekZjZ2dYVzNKRDBuOTZWVkFDMXBYbTBDSWtJSG9LRlNQSlNMZ3crM0lrRGVpNmR4" +
                "T0JndkhVbVRML2Q0YnE3Vm40SGtzTGFTWWY0WUx0QkQzZ0NDekJvR2c1S3dydDlVSDVIaHdkZ2ZJK3hLSDRLbkZoVlJxa2hB" +
                "SXVweHJubXpick42RjlVcXBRdHlKWTJmcVhZMjdPcUpTWDZERW1ndFBXajM1ajk5TExDNTUvVmxrWTEzRHZRSi9qZHQvcWFG" +
                "dGpCWUxFQW55ejQ4bUZsS0NheHdSSFlsVi9mK2k4QzhYQzFBM08rbHNXNDhWVElHRVhIOGlQdGF0WVBSei9vTG1pdVcrQWRx" +
                "UDB0SzM5WnNEd1g2Zz09PC9TaWduYXR1cmVWYWx1ZT48S2V5SW5mbz48d3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlIHht" +
                "bG5zPSIiPjx3c3NlOlJlZmVyZW5jZSBVUkk9IiNTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2" +
                "MmJjYTA3ZCIgVmFsdWVUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEt" +
                "d3NzLXg1MDktdG9rZW4tcHJvZmlsZS0xLjAjWDUwOXYzIi8+PC93c3NlOlNlY3VyaXR5VG9rZW5SZWZlcmVuY2U+PC9LZXlJ" +
                "bmZvPjwvU2lnbmF0dXJlPjwvd3NzZTpTZWN1cml0eT48L3NvYXBlbnY6SGVhZGVyPjxzb2FwZW52OkJvZHkgd3N1OklkPSJC" +
                "b2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJjLTk4NmE2MmJjZGVmYiI+PGVldDpPZHBvdmVkPjxlZXQ6SGxhdmlja2EgdXVp" +
                "ZF96cHJhdnk9IjMzYTRkZTE5LTAyODktNDczNC1hMzhkLWFhOGZjNjk4Y2NlNSIgZGF0X3ByaWo9IjIwMjYtMTItMTZUMTU6" +
                "MTg6MDkrMDE6MDAiLz48ZWV0OlBvdHZyemVuaSBwb2s9ImMwNTE3OGI3LTYwMzktNDg5ZS1hZDVmLTk4NmE2MmJjMWI5MS1m" +
                "ZiIgdGVzdD0idHJ1ZSIvPjwvZWV0Ok9kcG92ZWQ+PC9zb2FwZW52OkJvZHk+PC9zb2FwZW52OkVudmVsb3BlPg==",
        ),
        Vektor(
            nazev = "synt_o_bmp",
            popis = "O jako BMPString",
            kotvy = "TEST",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
            jdkPlatny = true,
            zdroj = null,
            b64 = "PD94bWwgdmVyc2lvbj0nMS4wJyBlbmNvZGluZz0nVVRGLTgnPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOmRzPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcj" +
                "IiB4bWxuczp3c3U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3Mtd3Nz" +
                "ZWN1cml0eS11dGlsaXR5LTEuMC54c2QiIHhtbG5zOndzc2U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0" +
                "LzAxL29hc2lzLTIwMDQwMS13c3Mtd3NzZWN1cml0eS1zZWNleHQtMS4wLnhzZCIgeG1sbnM6c29hcGVuYz0iaHR0cDovL3Nj" +
                "aGVtYXMueG1sc29hcC5vcmcvc29hcC9lbmNvZGluZy8iIHhtbG5zOnNvYXBlbnY9Imh0dHA6Ly9zY2hlbWFzLnhtbHNvYXAu" +
                "b3JnL3NvYXAvZW52ZWxvcGUvIiB4bWxuczpzb2FwPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VudmVsb3Bl" +
                "LyI+PHNvYXBlbnY6SGVhZGVyPjx3c3NlOlNlY3VyaXR5IHNvYXBlbnY6bXVzdFVuZGVyc3RhbmQ9IjEiPjx3c3NlOkJpbmFy" +
                "eVNlY3VyaXR5VG9rZW4gd3N1OklkPSJTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3" +
                "ZCIgRW5jb2RpbmdUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3Nz" +
                "LXNvYXAtbWVzc2FnZS1zZWN1cml0eS0xLjAjQmFzZTY0QmluYXJ5IiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9w" +
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUVF" +
                "RENDQXZpZ0F3SUJBZ0lVY0lRY0oxT1VUejJjMGlKQ3RnQTJKWWw4U3Qwd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dab3hL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVVVd1F3WURWUVFLSGp3QVJ3QmxBRzRBWlFCeUFPRUFiQUJ1QU8wQUlBQm1BR2tBYmdCaEFHNEJEUUJ1QU8wQUlBRlpB" +
                "R1VBWkFCcEFIUUFaUUJzQUhNQWRBQjJBTzB4RnpBVkJnTlZCR0VNRGs1VVVrTmFMVGN5TURnd01EUXpNSUlCSWpBTkJna3Fo" +
                "a2lHOXcwQkFRRUZBQU9DQVE4QU1JSUJDZ0tDQVFFQXNZOU0xUHlRS2tMNjFEeFJjUWRVMy9Ycm01YnFLb2l6THRlM2EycHdS" +
                "TzZsc08xSk1pUXU2NURmRzBtY1pGRjl2bXdGNFFzUkV5a2dKdE1jZ2o3MGxSK0ZENnR0SXV2cnZwNHdNRmY5SkZ0WEk5ZU5n" +
                "YTBDODJ2b040RCthVjI4RzZGUm9nN0orUkg0ZXZVS25CbkEvcmw3Nm5tdDZaQTI2K3o2YXg1c3g2Q3B2TmpaaHlxN2k4akhm" +
                "NFAybkFybm51OTVkVVB2d05ubUk0dlVGUW5Na0hrM3RMbmVNSkRybmVUY0hGOUFzQkdLU09RVERTaEdsR1NKL2QyQlJ0aEtQ" +
                "VGJ1YnhtQU80YldZTVNLZW4yeUYrVUFMVGhwWkdudWNJQ0tCWGk1MHFHUDMyQlR3NTRXMy9HdDNvS2paNnlyblFGdU4zazM2" +
                "SkNIMkE2aTZGSVBkUUlEQVFBQm80R1pNSUdXTUE0R0ExVWREd0VCL3dRRUF3SUY0REFKQmdOVkhSTUVBakFBTUIwR0ExVWRE" +
                "Z1FXQkJTeUxXUjN6TlJGbkNJTDQxTGQzcTFibER5bEJ6QWZCZ05WSFNNRUdEQVdnQlFsaHVVeUtzVnRteVdnSDlNK3FzM2Vl" +
                "OFR6YWpBZEJnTlZIU1VFRmpBVUJnZ3JCZ0VGQlFjREJBWUlLd1lCQlFVSEF3SXdHZ1lEVlIwZ0JCTXdFVEFQQmcwckJnRUVB" +
                "WUc0U0FvQlJ3RUJNQTBHQ1NxR1NJYjNEUUVCRFFVQUE0SUJBUUFXQXVJcWVjOEpJQUYxOEJNaGY3a0h4em4xS3VQL00wbTRT" +
                "QUFUSDhPQVdyQjE3QVRHNmRUbmgwQ1dCRDZBRVlyM1FXS0dMVzZHNXRsUGhEYTB3VVZOdExtaWdIRFB5ejF4UGJqS29rVHBv" +
                "ZzJVMFZCdlRndmdCZUJhRmFCbDlGeW4wZ2ZXa004a0dadHV6Nmxta1ozdkNsZFdCZE5Kcjd3TTNKQTdXa0hjZ3gyd2ZRdmdY" +
                "SG00TG9yL2pHaTlML1dPWXRzSW9jcDlHZlJIZ0dQSmJiVWtRQVBuemNoMjVleWhkZ3Z5dm82TEVyd2RhK01sSjBWWW1WMzJu" +
                "ZHRMUnd5Tm5LY29zSlZINU9vbGhtc0x4dk5qazVuYTMzRVRlT1RJZmlBcEFQYUUvcnJKQXNkWkVrYkRBYWt6RE1VNXpYNjBh" +
                "aEFOb2RMWkNYWWh3VjRPL05INzwvd3NzZTpCaW5hcnlTZWN1cml0eVRva2VuPjxTaWduYXR1cmUgeG1sbnM9Imh0dHA6Ly93" +
                "d3cudzMub3JnLzIwMDAvMDkveG1sZHNpZyMiPgo8U2lnbmVkSW5mbz4KICA8Q2Fub25pY2FsaXphdGlvbk1ldGhvZCBBbGdv" +
                "cml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1cmVNZXRob2QgQWxn" +
                "b3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+CiAgPFJlZmVyZW5j" +
                "ZSBVUkk9IiNCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJjLTk4NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAg" +
                "ICAgPFRyYW5zZm9ybSBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAg" +
                "PC9UcmFuc2Zvcm1zPgogICAgPERpZ2VzdE1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1s" +
                "ZW5jI3NoYTI1NiIvPgogICAgPERpZ2VzdFZhbHVlPlpNb051bTRQQXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZ" +
                "aXc9PC9EaWdlc3RWYWx1ZT4KICA8L1JlZmVyZW5jZT4KPC9TaWduZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPklMeXNP" +
                "dDU1ckR6YTB5ZzZ0K09Yc29lQUVvdi9MU0J0c28vTkdnalN2M3pyZDBiUFpXaVNMbVFJYmQzUmkrZjZhdGhPOFltaENlU002" +
                "dFlCdXRQNEU1eDVwNjByTXZrTDAyQXY5cW1GYlhoNWRPVkZheCtaMzBFc3c3ZFZ4Qk04LzhxVUFmSnZwamdvaHE3ZkRVT1pY" +
                "ZjR2clVNMjQ3cGVyc1c3MzRHaHdSVlJkV0Vxc0JkYnZFeXJqV3ptNXEzZGUxQnhQaEd1UEtMSkVaeHVGczhyc2V6YS9rTUtx" +
                "QTVKWUJhNVR2SHppeUxqVG43eFB2cEtQc1BEWkVNWlhnSmlGbWQxeG5XTjRmYWZzK004SW45R1ZBeWhoUnNwRkI5V1loK3V6" +
                "eVJjOUNYL1NQTE9yc3FOUHJuZUhBYVNnVXJueVN5d21GWEtSRU9HcmRzcVpwYmdGZz09PC9TaWduYXR1cmVWYWx1ZT48S2V5" +
                "SW5mbz48d3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlIHhtbG5zPSIiPjx3c3NlOlJlZmVyZW5jZSBVUkk9IiNTZWN1cml0" +
                "eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3ZCIgVmFsdWVUeXBlPSJodHRwOi8vZG9jcy5vYXNp" +
                "cy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3NzLXg1MDktdG9rZW4tcHJvZmlsZS0xLjAjWDUwOXYzIi8+" +
                "PC93c3NlOlNlY3VyaXR5VG9rZW5SZWZlcmVuY2U+PC9LZXlJbmZvPjwvU2lnbmF0dXJlPjwvd3NzZTpTZWN1cml0eT48L3Nv" +
                "YXBlbnY6SGVhZGVyPjxzb2FwZW52OkJvZHkgd3N1OklkPSJCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJjLTk4NmE2MmJj" +
                "ZGVmYiI+PGVldDpPZHBvdmVkPjxlZXQ6SGxhdmlja2EgdXVpZF96cHJhdnk9IjMzYTRkZTE5LTAyODktNDczNC1hMzhkLWFh" +
                "OGZjNjk4Y2NlNSIgZGF0X3ByaWo9IjIwMjYtMTItMTZUMTU6MTg6MDkrMDE6MDAiLz48ZWV0OlBvdHZyemVuaSBwb2s9ImMw" +
                "NTE3OGI3LTYwMzktNDg5ZS1hZDVmLTk4NmE2MmJjMWI5MS1mZiIgdGVzdD0idHJ1ZSIvPjwvZWV0Ok9kcG92ZWQ+PC9zb2Fw" +
                "ZW52OkJvZHk+PC9zb2FwZW52OkVudmVsb3BlPg==",
        ),
        Vektor(
            nazev = "synt_jine_o",
            popis = "jiné O",
            kotvy = "TEST",
            pg = "NEOVEREN_SUBJEKT",
            produkce = "NEOVEREN_SUBJEKT",
            jdkPlatny = true,
            zdroj = null,
            b64 = "PD94bWwgdmVyc2lvbj0nMS4wJyBlbmNvZGluZz0nVVRGLTgnPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOmRzPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcj" +
                "IiB4bWxuczp3c3U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3Mtd3Nz" +
                "ZWN1cml0eS11dGlsaXR5LTEuMC54c2QiIHhtbG5zOndzc2U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0" +
                "LzAxL29hc2lzLTIwMDQwMS13c3Mtd3NzZWN1cml0eS1zZWNleHQtMS4wLnhzZCIgeG1sbnM6c29hcGVuYz0iaHR0cDovL3Nj" +
                "aGVtYXMueG1sc29hcC5vcmcvc29hcC9lbmNvZGluZy8iIHhtbG5zOnNvYXBlbnY9Imh0dHA6Ly9zY2hlbWFzLnhtbHNvYXAu" +
                "b3JnL3NvYXAvZW52ZWxvcGUvIiB4bWxuczpzb2FwPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VudmVsb3Bl" +
                "LyI+PHNvYXBlbnY6SGVhZGVyPjx3c3NlOlNlY3VyaXR5IHNvYXBlbnY6bXVzdFVuZGVyc3RhbmQ9IjEiPjx3c3NlOkJpbmFy" +
                "eVNlY3VyaXR5VG9rZW4gd3N1OklkPSJTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3" +
                "ZCIgRW5jb2RpbmdUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3Nz" +
                "LXNvYXAtbWVzc2FnZS1zZWN1cml0eS0xLjAjQmFzZTY0QmluYXJ5IiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9w" +
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQ0" +
                "akNDQXNxZ0F3SUJBZ0lVZFk3VXduSGlPT1pWclRRNkVqaE4zUDd0Umcwd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2JURXJN" +
                "Q2tHQTFVRUF3d2lUa1ZQVTFSU1JTQXRJSEJzWVhsbmNtOTFibVFnY0hKdmMzUnlaV1JwSUVWRlZERUxNQWtHQTFVRUJoTUNR" +
                "MW94R0RBV0JnTlZCQW9NRDBacGJtRnVZMjVwSUhOd2NtRjJZVEVYTUJVR0ExVUVZUXdPVGxSU1Exb3ROekl3T0RBd05ETXdn" +
                "Z0VpTUEwR0NTcUdTSWIzRFFFQkFRVUFBNElCRHdBd2dnRUtBb0lCQVFDMWl0WGJBT0dQVEp4REY4YWorZXBvQUlXckxCM2du" +
                "NFlMSTdpeFQrcDNZdUIwZUhDNjRsYkxOT1hDQVV5YlEwN0lGcFJjWDdvbTlKM3BsTm5BYnpteEVHVlBVWUZQOGt4V2MzWnor" +
                "M29IUU8vbXVJYWE1WEhzRGZHMVorUGlnVnViQzhzczZoSjVKZkJ6L0pmR2tXZFlpVk45Tkh5V3FKeFNHakVJU0JYRGRpRjBO" +
                "NXVYbk9wVklvWGE5dk0vdndLTzN2cmdKb2RBb3ZMVldFVGIxYVFMOXhibWN0dFU1VVAwN3hmYUsxMGYvcnFKRXgvOFBUbmRs" +
                "VlNSWXlNS3kwZzVtZ3N6WHpOQVJNWlVsUWh6a2NXMGNFeFh6cit5YzIxU0lWZFJ4L1h5cVdrc2oxZndEOXJCMXBURHBnMmFm" +
                "NzRxS3JGeVBiOWtRT3hOV2IxV2lzYVRBZ01CQUFHamdaa3dnWll3RGdZRFZSMFBBUUgvQkFRREFnWGdNQWtHQTFVZEV3UUNN" +
                "QUF3SFFZRFZSME9CQllFRkdjN3NKTXQvdk1RMDRDdnFEU3FRZFhiMmZDWE1COEdBMVVkSXdRWU1CYUFGQ1dHNVRJcXhXMmJK" +
                "YUFmMHo2cXpkNTd4UE5xTUIwR0ExVWRKUVFXTUJRR0NDc0dBUVVGQndNRUJnZ3JCZ0VGQlFjREFqQWFCZ05WSFNBRUV6QVJN" +
                "QThHRFNzR0FRUUJnYmhJQ2dGSEFRRXdEUVlKS29aSWh2Y05BUUVOQlFBRGdnRUJBRDR3eFVHeE1Ub3VVRS9qQU9HbE9vUzhL" +
                "cFE1WmF2RHBGUkRjSjJJd2x1SEJGR000YVBOVTRsS1RRVGROMHBoMEZWZWhJWjZWOGs1MjNnUmFQbEMrS0R0YnQ3alFsd3hu" +
                "eVpZK0JuWFFheTdhMjZNSWs5KzNpOFVvNm1XbXpORHBtSURWWi91S1VPT1ZaVFk0SnI2VHhiaEQrQXloQlRXNmZQc1ZsNmJ3" +
                "NnZDblA4Nm1sT2FBSVR4aEZUbUtBcmRWNFVwNXAwU3ZzbjdrMHVlK1JWbXFiR0d5cEhqTTlEbU8yci9UZlpyb2RBRVYwY3hr" +
                "RUJGeVQ4SHpCbVFmTm91R1RTWVlMMm1jT2k4R1NDc2NTekh5WnM5cEJCamRaZVVROXVoWitPM1BNcm9SY2d5OStLWkg2RTA1" +
                "YVFXeTJ5RTRzcHhPbE96OUE2QWdFWnBmVGNiZ1gwPTwvd3NzZTpCaW5hcnlTZWN1cml0eVRva2VuPjxTaWduYXR1cmUgeG1s" +
                "bnM9Imh0dHA6Ly93d3cudzMub3JnLzIwMDAvMDkveG1sZHNpZyMiPgo8U2lnbmVkSW5mbz4KICA8Q2Fub25pY2FsaXphdGlv" +
                "bk1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1" +
                "cmVNZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+" +
                "CiAgPFJlZmVyZW5jZSBVUkk9IiNCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJjLTk4NmE2MmJjZGVmYiI+CiAgICA8VHJh" +
                "bnNmb3Jtcz4KICAgICAgPFRyYW5zZm9ybSBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1j" +
                "MTRuIyIvPgogICAgPC9UcmFuc2Zvcm1zPgogICAgPERpZ2VzdE1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3Jn" +
                "LzIwMDEvMDQveG1sZW5jI3NoYTI1NiIvPgogICAgPERpZ2VzdFZhbHVlPlpNb051bTRQQXVtQVoraGZFajFFY3hNMVBKTG9r" +
                "Wno2RXdNNjJ6R1dZaXc9PC9EaWdlc3RWYWx1ZT4KICA8L1JlZmVyZW5jZT4KPC9TaWduZWRJbmZvPgogICAgPFNpZ25hdHVy" +
                "ZVZhbHVlPk1ET0p5TDludHpvWkVjaE9wbTJyOG1ER20wajdNZStjS3BwbU9zRzc4VkgrTmVOQVRTaDJ4amxpUTNKSnNORmNs" +
                "NXBLMGcwdlVjejhKdEZIaE5FL054amg0V2RScWEyN0ZWUCtINnJNSzh4aGZJRHU1QVZRM3l0eUxkZ1ZlbGEyYnR0ZXlwOFdl" +
                "N1RCQnZvdFREaUpCSzl4b25Ob3dXc2RoNkZaMXVISXN0dmpjTGVsWjZMbG9wbTRuNTFKTW9uaFFlRXFWUDVvUE9EK1hGY1Bo" +
                "SFBMVHdsTVprYkhoeU5SMmdVOHN4ZG52djNFdGxYdDFBM3NmaUpwWWNEcTdLRVMxeUFZY1ROdWZNTm45NHZBVHhUczFjSUNm" +
                "blNUdzNMOXVmK3FMdXhpVU11eE5xRlNZZGVGeElRQUsyN2tGUEdYNXhRZGVMTm55c1V1eGd1WDRxblg2Zz09PC9TaWduYXR1" +
                "cmVWYWx1ZT48S2V5SW5mbz48d3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlIHhtbG5zPSIiPjx3c3NlOlJlZmVyZW5jZSBV" +
                "Ukk9IiNTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3ZCIgVmFsdWVUeXBlPSJodHRw" +
                "Oi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3NzLXg1MDktdG9rZW4tcHJvZmlsZS0x" +
                "LjAjWDUwOXYzIi8+PC93c3NlOlNlY3VyaXR5VG9rZW5SZWZlcmVuY2U+PC9LZXlJbmZvPjwvU2lnbmF0dXJlPjwvd3NzZTpT" +
                "ZWN1cml0eT48L3NvYXBlbnY6SGVhZGVyPjxzb2FwZW52OkJvZHkgd3N1OklkPSJCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04" +
                "YTJjLTk4NmE2MmJjZGVmYiI+PGVldDpPZHBvdmVkPjxlZXQ6SGxhdmlja2EgdXVpZF96cHJhdnk9IjMzYTRkZTE5LTAyODkt" +
                "NDczNC1hMzhkLWFhOGZjNjk4Y2NlNSIgZGF0X3ByaWo9IjIwMjYtMTItMTZUMTU6MTg6MDkrMDE6MDAiLz48ZWV0OlBvdHZy" +
                "emVuaSBwb2s9ImMwNTE3OGI3LTYwMzktNDg5ZS1hZDVmLTk4NmE2MmJjMWI5MS1mZiIgdGVzdD0idHJ1ZSIvPjwvZWV0Ok9k" +
                "cG92ZWQ+PC9zb2FwZW52OkJvZHk+PC9zb2FwZW52OkVudmVsb3BlPg==",
        ),
        Vektor(
            nazev = "synt_jine_ic",
            popis = "jiný organizationIdentifier",
            kotvy = "TEST",
            pg = "NEOVEREN_SUBJEKT",
            produkce = "NEOVEREN_SUBJEKT",
            jdkPlatny = true,
            zdroj = null,
            b64 = "PD94bWwgdmVyc2lvbj0nMS4wJyBlbmNvZGluZz0nVVRGLTgnPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOmRzPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcj" +
                "IiB4bWxuczp3c3U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3Mtd3Nz" +
                "ZWN1cml0eS11dGlsaXR5LTEuMC54c2QiIHhtbG5zOndzc2U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0" +
                "LzAxL29hc2lzLTIwMDQwMS13c3Mtd3NzZWN1cml0eS1zZWNleHQtMS4wLnhzZCIgeG1sbnM6c29hcGVuYz0iaHR0cDovL3Nj" +
                "aGVtYXMueG1sc29hcC5vcmcvc29hcC9lbmNvZGluZy8iIHhtbG5zOnNvYXBlbnY9Imh0dHA6Ly9zY2hlbWFzLnhtbHNvYXAu" +
                "b3JnL3NvYXAvZW52ZWxvcGUvIiB4bWxuczpzb2FwPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VudmVsb3Bl" +
                "LyI+PHNvYXBlbnY6SGVhZGVyPjx3c3NlOlNlY3VyaXR5IHNvYXBlbnY6bXVzdFVuZGVyc3RhbmQ9IjEiPjx3c3NlOkJpbmFy" +
                "eVNlY3VyaXR5VG9rZW4gd3N1OklkPSJTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3" +
                "ZCIgRW5jb2RpbmdUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3Nz" +
                "LXNvYXAtbWVzc2FnZS1zZWN1cml0eS0xLjAjQmFzZTY0QmluYXJ5IiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9w" +
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQr" +
                "RENDQXVDZ0F3SUJBZ0lVVzFNV3dUYnRnNGNGYVQ4L3o4eFhGaDNncm5Rd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFEwTUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUEy" +
                "UkZSY3JDWW94b3REK0luSklXY01VR1l1cjVXT09tOXoxbFJxUWRSUXZRUm9nZ3I1akppZGFodE5zY01tZVVuMkFmcWFNVUZ1" +
                "L0d4QXdzK3ZJNXBxcnVtMXhyOVhFOUE3NmdTTURYSHNRbUttQ3NtODg5YTM2VFJsanZJSXpjUW00RlRkUXN2Y2pLUkhwNWs4" +
                "YU1tTXpGYlliZ3UwdUI3SDM3dCtkSVl2d2t5R2xMcWJScDNLV0N0YXEzWTg4c2kwUzByRE0rOXZXQlhTZVRLb1R1aW1UMGRu" +
                "MjlrL0N2ZTJhb1ZhZERQd3lTVHNhd2lPZDFwdFZZSDNPbHZGbW9leEZRZ3duS0diZ25JbHhTZXBOeWNDRHRaQnFTdndOSXdh" +
                "T3l6MHhuM3EwTjYyL0h0MWtKbll3d2x5ZmthVFg1eHhzbmZzZ1MrTEdaT0V0UnIxTHByblFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUXdVQ1ZNczkycm1iQUZnMjVBTUxSei9yUjQ5" +
                "REFmQmdOVkhTTUVHREFXZ0JRbGh1VXlLc1Z0bXlXZ0g5TStxczNlZThUemFqQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFCcXVsSFFNdk5ndTAvaVZKY1hhTjVwbnNrdmh5bEJMcVUzdnkvMktVOHVXWVVyK3lFVzdQbkdjZU1DMnpRZjIrVUYy" +
                "TFR1OEw1UmNuZEhLV2xJSU5HRTRpMEhVTnc1ZGcrbFAyTnpKNVA3bHZmSjNJcXJBWTdmSVZaVVlhM244VG1HK3cxV3JwaWtZ" +
                "RmYrTXRKVDdhdGl5Wjc5aDY5ZUJpSmlMTUwxRkF2M0Vla1pzOHZVc3BDNElUcWFwZjBEN1dMK21HRDhQNW9LVEw2MWZWaldF" +
                "ZTVUM3JLeWJQM0FmZXRoeDdoODFMYUZhL0tudll1VUZjOXRHdGpkTmlPNXByeHQxWnMyczRsSmIyQTRoMXZWcDRuc0hEMG15" +
                "WWtFUzJ3SlhUaXhxWWt5SVgwaXI0Z2lhTm9vOHVWUjhRK2tGUm1XOWxmT2tlM2xodCtTL2owU2JIWXM8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5nQ3VENFRtdDR3UDFxQmRTdUhEMjB3V3kyUU5RWlN0eFdqbW9s" +
                "UU5POGxZVVlhZDgwWWpUYmFNMGQycUg3RTRBM3BvZEJiaXZkMXNubGFoT2N6U3U3OFYzWTk3bWltaTY1Y3pWSWF4T1IyTzk5" +
                "RDJvZE94K2FRM2UzM1Q1WG43Zm1JUXZ4ZGVLN21HODF0TTVYUzFwNzc5MERieWxHVXN6ajM5U29oUGRVM1ptTW80T2FxaTBh" +
                "T2dFTXRCd2ljbG91MnZsUDlzN3FjS3plYUZHR1BmSnRLOXZyeGRDWGZja2VYQkQ0Rm51WlBOT2kxdmVUeXBVbXNPL1FObk1i" +
                "WmkvazQwUnp1MTBJelVTcXk3aTRTUFNUTzFOR040UTNXZmhjV0gzenM1MXhJY24zOWhaa1lLSnE4QVN3SUdJTXFaZDgvV1JR" +
                "dWQrcUlnNWM1SVJSN3JDMGc9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
                "ZSB4bWxucz0iIj48d3NzZTpSZWZlcmVuY2UgVVJJPSIjU2VjdXJpdHlUb2tlbi0yMzhlNDM4Ny04YWM0LTQxMTAtOGQ5MS05" +
                "ODZhNjJiY2EwN2QiIFZhbHVlVHlwZT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAw" +
                "NDAxLXdzcy14NTA5LXRva2VuLXByb2ZpbGUtMS4wI1g1MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlPjwv" +
                "S2V5SW5mbz48L1NpZ25hdHVyZT48L3dzc2U6U2VjdXJpdHk+PC9zb2FwZW52OkhlYWRlcj48c29hcGVudjpCb2R5IHdzdTpJ" +
                "ZD0iQm9keS03M2UxN2RiOS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIiPjxlZXQ6T2Rwb3ZlZD48ZWV0OkhsYXZpY2th" +
                "IHV1aWRfenByYXZ5PSIzM2E0ZGUxOS0wMjg5LTQ3MzQtYTM4ZC1hYThmYzY5OGNjZTUiIGRhdF9wcmlqPSIyMDI2LTEyLTE2" +
                "VDE1OjE4OjA5KzAxOjAwIi8+PGVldDpQb3R2cnplbmkgcG9rPSJjMDUxNzhiNy02MDM5LTQ4OWUtYWQ1Zi05ODZhNjJiYzFi" +
                "OTEtZmYiIHRlc3Q9InRydWUiLz48L2VldDpPZHBvdmVkPjwvc29hcGVudjpCb2R5Pjwvc29hcGVudjpFbnZlbG9wZT4=",
        ),
        Vektor(
            nazev = "synt_bez_ic",
            popis = "bez organizationIdentifier",
            kotvy = "TEST",
            pg = "NEOVEREN_SUBJEKT",
            produkce = "NEOVEREN_SUBJEKT",
            jdkPlatny = true,
            zdroj = null,
            b64 = "PD94bWwgdmVyc2lvbj0nMS4wJyBlbmNvZGluZz0nVVRGLTgnPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOmRzPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcj" +
                "IiB4bWxuczp3c3U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3Mtd3Nz" +
                "ZWN1cml0eS11dGlsaXR5LTEuMC54c2QiIHhtbG5zOndzc2U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0" +
                "LzAxL29hc2lzLTIwMDQwMS13c3Mtd3NzZWN1cml0eS1zZWNleHQtMS4wLnhzZCIgeG1sbnM6c29hcGVuYz0iaHR0cDovL3Nj" +
                "aGVtYXMueG1sc29hcC5vcmcvc29hcC9lbmNvZGluZy8iIHhtbG5zOnNvYXBlbnY9Imh0dHA6Ly9zY2hlbWFzLnhtbHNvYXAu" +
                "b3JnL3NvYXAvZW52ZWxvcGUvIiB4bWxuczpzb2FwPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VudmVsb3Bl" +
                "LyI+PHNvYXBlbnY6SGVhZGVyPjx3c3NlOlNlY3VyaXR5IHNvYXBlbnY6bXVzdFVuZGVyc3RhbmQ9IjEiPjx3c3NlOkJpbmFy" +
                "eVNlY3VyaXR5VG9rZW4gd3N1OklkPSJTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3" +
                "ZCIgRW5jb2RpbmdUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3Nz" +
                "LXNvYXAtbWVzc2FnZS1zZWN1cml0eS0xLjAjQmFzZTY0QmluYXJ5IiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9w" +
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQz" +
                "akNDQXNhZ0F3SUJBZ0lVYzNsUjJkWnNqQjBxSnYzbW1FbXIvdCt0clZFd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2FURXJN" +
                "Q2tHQTFVRUF3d2lUa1ZQVTFSU1JTQXRJSEJzWVhsbmNtOTFibVFnY0hKdmMzUnlaV1JwSUVWRlZERUxNQWtHQTFVRUJoTUNR" +
                "MW94TFRBckJnTlZCQW9NSkVkbGJtVnl3NkZzYnNPdElHWnBibUZ1eEkxdXc2MGd4WmxsWkdsMFpXeHpkSGJEclRDQ0FTSXdE" +
                "UVlKS29aSWh2Y05BUUVCQlFBRGdnRVBBRENDQVFvQ2dnRUJBSnpJdnZWNnNjRUlVRkViSVlvM0dyaVRUYWZmMTM1dnBsYTJz" +
                "NWJiSDBTYkNhRE1sdmI1YkdrTTdHbFpxTzRsbk14WkhtOEN4K2N6ZGIvOFhIM3loSlc5U1N5b3d6dlEwZ3FuQlozdEh3bCtC" +
                "SDFtT0dDUjgyQ3JiTU1DanFxeUY4aDNEaFlrLzVzRWIvdHJYMDFnWms3QkhVMTRUUVhUYUc5eFNwdzBJeGJBSE9oS3R6LzJh" +
                "Ujd5eWt3V1l3dHl2UGRlbTYvRU5XS0RudGhvUGcwSXJ4U0hKMWhBYjFaV3FuOHFmSEllbThwb3lncFdZRWQ4TElLbDZSUWpE" +
                "MUlvTXd2bGJzdUN4OVEva3dabU5wV0FueFRqSjE4cGVsNFNvbGVvL1pHVXQvbUlxZ2hJemk5OERnSGlybThLeEFiZVF2MWd4" +
                "bVNxOTM0R2dJZlRaWjVmdzhrQ0F3RUFBYU9CbVRDQmxqQU9CZ05WSFE4QkFmOEVCQU1DQmVBd0NRWURWUjBUQkFJd0FEQWRC" +
                "Z05WSFE0RUZnUVVkOVVGb0hmQW5BYUtVN1k4QjhSWXo1V205eTh3SHdZRFZSMGpCQmd3Rm9BVUpZYmxNaXJGYlpzbG9CL1RQ" +
                "cXJOM252RTgyb3dIUVlEVlIwbEJCWXdGQVlJS3dZQkJRVUhBd1FHQ0NzR0FRVUZCd01DTUJvR0ExVWRJQVFUTUJFd0R3WU5L" +
                "d1lCQkFHQnVFZ0tBVWNCQVRBTkJna3Foa2lHOXcwQkFRMEZBQU9DQVFFQXI5cUFPOXFZS293d1g1cDg5TzBxTVhlczJSN01O" +
                "dUtHYjNmeGZ5a3c4bGkweUZPeWRrN0RYcEJFaU83VDlCdGI1VVNhd3hSNGt1SlZPR3BMSERub0ZHV1AycFZQcjJrWHl4c1F5" +
                "bUc4dHAreEZldFlYUnVnWFpNZngySUhhV0RVcGFzWENyeStyd1FXaGMwVEhvNkFrVThRSHFuYXB1aFllSW1qeDhJeFJUUFNs" +
                "c09KRVZ4ZUU4WlEydXlGMVVNQ0twb214dmpvV01Od2g5U1N6RkhxQzZZZDlpMWdlQk02NlFBMXMybk84am9wbzNNN2lvaS9R" +
                "a1M4WlVneEdJZVZsM0FaSXpPUk0wYUxkSWF5Wjc5cGtxcFp1aTdLQXVEbjYwdFBEOE10ck1KZXhQUlFhdFByeHZQYTlHcHp5" +
                "bTg0SmpMbDFTWW1qanZJRTQ2KzB5T0R2dz09PC93c3NlOkJpbmFyeVNlY3VyaXR5VG9rZW4+PFNpZ25hdHVyZSB4bWxucz0i" +
                "aHR0cDovL3d3dy53My5vcmcvMjAwMC8wOS94bWxkc2lnIyI+CjxTaWduZWRJbmZvPgogIDxDYW5vbmljYWxpemF0aW9uTWV0" +
                "aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgPFNpZ25hdHVyZU1l" +
                "dGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZHNpZy1tb3JlI3JzYS1zaGEyNTYiLz4KICA8" +
                "UmVmZXJlbmNlIFVSST0iI0JvZHktNzNlMTdkYjktMDViNi00YjRkLThhMmMtOTg2YTYyYmNkZWZiIj4KICAgIDxUcmFuc2Zv" +
                "cm1zPgogICAgICA8VHJhbnNmb3JtIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4j" +
                "Ii8+CiAgICA8L1RyYW5zZm9ybXM+CiAgICA8RGlnZXN0TWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAw" +
                "MS8wNC94bWxlbmMjc2hhMjU2Ii8+CiAgICA8RGlnZXN0VmFsdWU+Wk1vTnVtNFBBdW1BWitoZkVqMUVjeE0xUEpMb2taejZF" +
                "d002MnpHV1lpdz08L0RpZ2VzdFZhbHVlPgogIDwvUmVmZXJlbmNlPgo8L1NpZ25lZEluZm8+CiAgICA8U2lnbmF0dXJlVmFs" +
                "dWU+Y3cxOURrelFISEpKWmFxM2ZmWDR6Q0tHMEJjanpheWR6S3hLbWFSMXczaTROU1FyTE9ZUGdtM214cmozQmZhaGFlajFa" +
                "am10cVozZHJ5LzlnVVJZai9EaXN3TWV0aTZoeTZUSFBlblAvWXZ2MEhSQXc1cE1EZUl5eStVc0RNYTRzUFBTU1p5SS9mTS9C" +
                "OUpYeUY2TlVJVy84MEtaWXdIR29uam9CMFpnZVJmWFJXTXExNjVOVk02NEIwcjJIVHgyWGxPRkFuWUJMZlpCeWdBM3c1NHFl" +
                "MExQMmJNUm1SZnExa25nNFFrN01IemV0L2lqOFN4VFI5dVBvTS9rbVRnWjFjQXQrZ1IwNWFLdS9Xb1hrUVUvczMxckRPTzZ0" +
                "clJCckRKdHZ1TEtvblUrdEFmSTBxcUs0VFF4UTRNWGdtSjM4aXdiYlBkSUFLcGQ5STcrYk9VaEd3PT08L1NpZ25hdHVyZVZh" +
                "bHVlPjxLZXlJbmZvPjx3c3NlOlNlY3VyaXR5VG9rZW5SZWZlcmVuY2UgeG1sbnM9IiI+PHdzc2U6UmVmZXJlbmNlIFVSST0i" +
                "I1NlY3VyaXR5VG9rZW4tMjM4ZTQzODctOGFjNC00MTEwLThkOTEtOTg2YTYyYmNhMDdkIiBWYWx1ZVR5cGU9Imh0dHA6Ly9k" +
                "b2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNY" +
                "NTA5djMiLz48L3dzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5jZT48L0tleUluZm8+PC9TaWduYXR1cmU+PC93c3NlOlNlY3Vy" +
                "aXR5Pjwvc29hcGVudjpIZWFkZXI+PHNvYXBlbnY6Qm9keSB3c3U6SWQ9IkJvZHktNzNlMTdkYjktMDViNi00YjRkLThhMmMt" +
                "OTg2YTYyYmNkZWZiIj48ZWV0Ok9kcG92ZWQ+PGVldDpIbGF2aWNrYSB1dWlkX3pwcmF2eT0iMzNhNGRlMTktMDI4OS00NzM0" +
                "LWEzOGQtYWE4ZmM2OThjY2U1IiBkYXRfcHJpaj0iMjAyNi0xMi0xNlQxNToxODowOSswMTowMCIvPjxlZXQ6UG90dnJ6ZW5p" +
                "IHBvaz0iYzA1MTc4YjctNjAzOS00ODllLWFkNWYtOTg2YTYyYmMxYjkxLWZmIiB0ZXN0PSJ0cnVlIi8+PC9lZXQ6T2Rwb3Zl" +
                "ZD48L3NvYXBlbnY6Qm9keT48L3NvYXBlbnY6RW52ZWxvcGU+",
        ),
        Vektor(
            nazev = "synt_bez_oid",
            popis = "bez OID politiky GFŘ",
            kotvy = "TEST",
            pg = "NEOVEREN_SUBJEKT",
            produkce = "NEOVEREN_SUBJEKT",
            jdkPlatny = true,
            zdroj = null,
            b64 = "PD94bWwgdmVyc2lvbj0nMS4wJyBlbmNvZGluZz0nVVRGLTgnPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOmRzPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcj" +
                "IiB4bWxuczp3c3U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3Mtd3Nz" +
                "ZWN1cml0eS11dGlsaXR5LTEuMC54c2QiIHhtbG5zOndzc2U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0" +
                "LzAxL29hc2lzLTIwMDQwMS13c3Mtd3NzZWN1cml0eS1zZWNleHQtMS4wLnhzZCIgeG1sbnM6c29hcGVuYz0iaHR0cDovL3Nj" +
                "aGVtYXMueG1sc29hcC5vcmcvc29hcC9lbmNvZGluZy8iIHhtbG5zOnNvYXBlbnY9Imh0dHA6Ly9zY2hlbWFzLnhtbHNvYXAu" +
                "b3JnL3NvYXAvZW52ZWxvcGUvIiB4bWxuczpzb2FwPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VudmVsb3Bl" +
                "LyI+PHNvYXBlbnY6SGVhZGVyPjx3c3NlOlNlY3VyaXR5IHNvYXBlbnY6bXVzdFVuZGVyc3RhbmQ9IjEiPjx3c3NlOkJpbmFy" +
                "eVNlY3VyaXR5VG9rZW4gd3N1OklkPSJTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3" +
                "ZCIgRW5jb2RpbmdUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3Nz" +
                "LXNvYXAtbWVzc2FnZS1zZWN1cml0eS0xLjAjQmFzZTY0QmluYXJ5IiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9w" +
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQy" +
                "akNDQXNLZ0F3SUJBZ0lVSEFhOTNZb1JTdTRKN09hcXJyYS9JRkN1a3Uwd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUF5" +
                "L1plYTF2Sjg1YjFtVmNqMlJDZnBXMWhWT2M5VUV6RXZtY0dYOHJQRDhTUURGTmpOVEtDa2lKazdQWVU2ajVEZHlTc0NLNDEy" +
                "Z1VFTzFLeXBUVHVDV0M4aHR1dlhsS3VCYVVIVUIydEpFeEN1WUVTNlgxSXdYZWUybmdPZlpYWlBaTElXWXJ5Wjhlc2V2ZlFw" +
                "MkJUQndTWlpQVG10YzVCYXh5czh6dndmYU1zNjN0eVg1aWx0RUphN2JWdXFFSnc0ZUZ0L3J2a3BMS0FhMlY0Z1RaR29LQTk3" +
                "U3N6Q0IwSXQ5TCszeWhvc2FwNDA3NFByS0ZGY0gzY1BObUFaVkMyQldhWmQ4Y1U0cHRwcFkrNTI3OEsreWpxL2RVWHMrZndn" +
                "VlRadUp5ejZJYnl6Y1pEdGN2NjVrbTRQQ0FPcmFjZTlQdmlDVXlTQWZBZldGaTIxQ1BUZ3dJREFRQUJvM3d3ZWpBT0JnTlZI" +
                "UThCQWY4RUJBTUNCZUF3Q1FZRFZSMFRCQUl3QURBZEJnTlZIUTRFRmdRVW1iTUtkUEo5RTVyZXhMbUNhWXJacGFtZWg2b3dI" +
                "d1lEVlIwakJCZ3dGb0FVSllibE1pckZiWnNsb0IvVFBxck4zbnZFODJvd0hRWURWUjBsQkJZd0ZBWUlLd1lCQlFVSEF3UUdD" +
                "Q3NHQVFVRkJ3TUNNQTBHQ1NxR1NJYjNEUUVCRFFVQUE0SUJBUUJrdlpGRVlUYmpZVFpacHA3dU4wMVdIUFdRVVNsNTRrMjhY" +
                "Qkw0cmZhM0ZxeWxlUVFsVVE3RWJPOWhWeCtkR1Q3Y3lUL1kzb3RyVEQ2WFdvR3FCRkxiSm1FZGVIeEhNdThjSk1tUHFFVlEr" +
                "NGhPMGNiZnBSckpCMmtxN3lMNEgzTExoQURUVzdnL0R0Y3lTTW9BYlhRUVJ6SGRLaU1tUjhMb0NMaFJSckdRV2szQ3U2OG50" +
                "V2prZEFjK2xJRmxVUzZoK1M5anZra1NiVjQ2WEpvTnhiZ1RzUG1uSTRlWmFyTWs4MDlGVDNDMkx3SlhlblQ1ZE5GcGhrT1VB" +
                "emthV0R0MlcreEhkemlKSG1SMEZtODB1Si9mekdDZ3BRQWpzSzJZUzNuR2VadVlISHl0NVJmdWtLRGQ5eG55alBoQzBWS0pR" +
                "THYzTGZ3UXU1QXZaUmNFNHpCLzwvd3NzZTpCaW5hcnlTZWN1cml0eVRva2VuPjxTaWduYXR1cmUgeG1sbnM9Imh0dHA6Ly93" +
                "d3cudzMub3JnLzIwMDAvMDkveG1sZHNpZyMiPgo8U2lnbmVkSW5mbz4KICA8Q2Fub25pY2FsaXphdGlvbk1ldGhvZCBBbGdv" +
                "cml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1cmVNZXRob2QgQWxn" +
                "b3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+CiAgPFJlZmVyZW5j" +
                "ZSBVUkk9IiNCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJjLTk4NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAg" +
                "ICAgPFRyYW5zZm9ybSBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAg" +
                "PC9UcmFuc2Zvcm1zPgogICAgPERpZ2VzdE1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1s" +
                "ZW5jI3NoYTI1NiIvPgogICAgPERpZ2VzdFZhbHVlPlpNb051bTRQQXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZ" +
                "aXc9PC9EaWdlc3RWYWx1ZT4KICA8L1JlZmVyZW5jZT4KPC9TaWduZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPk42c2VK" +
                "bEtUeG56TlZrblAxaTQ5cllob0JuUDc3eUtGR2RQdFZQRzRSY002MHYzZzhiQXBFRDdqYTJRSExweGNLREh0L3dBQlNvK0hW" +
                "aHlMTkFrMTNDRlFiYkhuRHN6L2hhUjU1RnVVWU95US8zK1pGMFNncmFqNTFTZU5rdFhNNTUzZzVxV3pockZteW45S1g0eUxI" +
                "ZXQvdm1aT1lhYUR5NnVrZEc0dC9BL0duQ0NXS1BOUnMwcnlTSXFtM0FUMG04QWRmR1owT1ZBTjI0R3hlN0NlVWt0cmJscDNL" +
                "RDBCdjBJL242UERjMkJxZzluSUN2OUc4dk1ZckNLb1lJa1N5Y3R4WTB4ZXNIS2ZrRlQrNFBJNE91Z1h3c09aSnJDb2d2NzlE" +
                "TmszaTlWZHAybGpTRnRnOG5vNit0UnhFVkczWEVkSXlhK3Q2MmdkVVRVWXlBaWcyQT09PC9TaWduYXR1cmVWYWx1ZT48S2V5" +
                "SW5mbz48d3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlIHhtbG5zPSIiPjx3c3NlOlJlZmVyZW5jZSBVUkk9IiNTZWN1cml0" +
                "eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3ZCIgVmFsdWVUeXBlPSJodHRwOi8vZG9jcy5vYXNp" +
                "cy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3NzLXg1MDktdG9rZW4tcHJvZmlsZS0xLjAjWDUwOXYzIi8+" +
                "PC93c3NlOlNlY3VyaXR5VG9rZW5SZWZlcmVuY2U+PC9LZXlJbmZvPjwvU2lnbmF0dXJlPjwvd3NzZTpTZWN1cml0eT48L3Nv" +
                "YXBlbnY6SGVhZGVyPjxzb2FwZW52OkJvZHkgd3N1OklkPSJCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJjLTk4NmE2MmJj" +
                "ZGVmYiI+PGVldDpPZHBvdmVkPjxlZXQ6SGxhdmlja2EgdXVpZF96cHJhdnk9IjMzYTRkZTE5LTAyODktNDczNC1hMzhkLWFh" +
                "OGZjNjk4Y2NlNSIgZGF0X3ByaWo9IjIwMjYtMTItMTZUMTU6MTg6MDkrMDE6MDAiLz48ZWV0OlBvdHZyemVuaSBwb2s9ImMw" +
                "NTE3OGI3LTYwMzktNDg5ZS1hZDVmLTk4NmE2MmJjMWI5MS1mZiIgdGVzdD0idHJ1ZSIvPjwvZWV0Ok9kcG92ZWQ+PC9zb2Fw" +
                "ZW52OkJvZHk+PC9zb2FwZW52OkVudmVsb3BlPg==",
        ),
        Vektor(
            nazev = "synt_ku_bez_ds",
            popis = "keyUsage bez digitalSignature",
            kotvy = "TEST",
            pg = "NEOVEREN_CERTIFIKAT",
            produkce = "NEOVEREN_CERTIFIKAT",
            jdkPlatny = true,
            zdroj = null,
            b64 = "PD94bWwgdmVyc2lvbj0nMS4wJyBlbmNvZGluZz0nVVRGLTgnPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOmRzPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcj" +
                "IiB4bWxuczp3c3U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3Mtd3Nz" +
                "ZWN1cml0eS11dGlsaXR5LTEuMC54c2QiIHhtbG5zOndzc2U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0" +
                "LzAxL29hc2lzLTIwMDQwMS13c3Mtd3NzZWN1cml0eS1zZWNleHQtMS4wLnhzZCIgeG1sbnM6c29hcGVuYz0iaHR0cDovL3Nj" +
                "aGVtYXMueG1sc29hcC5vcmcvc29hcC9lbmNvZGluZy8iIHhtbG5zOnNvYXBlbnY9Imh0dHA6Ly9zY2hlbWFzLnhtbHNvYXAu" +
                "b3JnL3NvYXAvZW52ZWxvcGUvIiB4bWxuczpzb2FwPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VudmVsb3Bl" +
                "LyI+PHNvYXBlbnY6SGVhZGVyPjx3c3NlOlNlY3VyaXR5IHNvYXBlbnY6bXVzdFVuZGVyc3RhbmQ9IjEiPjx3c3NlOkJpbmFy" +
                "eVNlY3VyaXR5VG9rZW4gd3N1OklkPSJTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3" +
                "ZCIgRW5jb2RpbmdUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3Nz" +
                "LXNvYXAtbWVzc2FnZS1zZWN1cml0eS0xLjAjQmFzZTY0QmluYXJ5IiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9w" +
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQr" +
                "RENDQXVDZ0F3SUJBZ0lVU2xBaWZTWjhiTEpiaWs1bEt1SVloOUNpRE5jd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUE1" +
                "K3R6ekFBUlNkYklUZE9yRS9CZ2hvK0laVVU0ZEJRZWV0SmdhL0lGVVhzRlZBOUE5d3FpWW9xMHdndEU0aENwRWs2WCsvbm1i" +
                "ZjRnOWZackkyU2QybWZnY1FOS3YzcURaN1ZLQmZqd2x0TDcwaW1CSVM1R3ZaOHliRkRjSFN5UTUxRW5KVEh2RFk3WmtJN2s4" +
                "VkdCMnJJZEJFWGdRaEllZ05tSENxNjU4Y3lJTnNBUjhKSXF5bUY4RDI2RmpoU0hGY3BON3ROc0FkUUxlSVZhUlFPc0ZxV1cw" +
                "WDFoZVdGMzRhRG1haE5nUVJ0bG1hbWlHUm1aK0RhL3JiY3ZDY054SlBudGFGNEpYcjY3Q2FPVnFsREhOT1pBMW9Hb3lOKzF4" +
                "MDhON0xvV2l0aGNadm96OWlGNWNTaVhuUlhqZyt6TDZFU3hrQWcrZDNOM21sK0E0VmRZOVFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGWURBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCU2tHZ2dodGlaaUNKODd0bjlZN2xBeURIMER5" +
                "VEFmQmdOVkhTTUVHREFXZ0JRbGh1VXlLc1Z0bXlXZ0g5TStxczNlZThUemFqQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFBZm8vektxaHB3RkR3eWdyc0RGcUQyeGw2QkpuejRKTXQwZjlGdVU5YWNOaDdIRU5pblZ3TXlQa1p5dXRwNXd1Undp" +
                "akFSMXJJc1RMVHAydWd0WURTalBmZnNGOWRIREV0WEZSSkdUb3g5d2RSUmxEWEp0VkJMRGpJaFF6d2IvRG9WenlSaEZEVGE0" +
                "MFNUVkZ6MkFtZmhmb3JORXh1VlFUcHJrVXVYT1NtRWR0Vk9RVDJIcHV6TE5xYW1tWG1HSTVya3ZjN3FWOWNwamZGWHdIQ2hn" +
                "b0FhQkU1MGFuTjRyUTNTSWxZRWsrcnJRdDBGcXQ3b1ZWc0dpMUFMU005V2xCeVh3SGhxOHpva2xlZjA0Y3QrNFFNaWl3MUs5" +
                "UldUdzkzV2ZkVXFvUmxCWE02cHduUGRuN0dXdGp0TjZOckRsdDc1L1VXei9ic1lEWC9wdStQTW1nb1g8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5hTnVjYTVKalRxSXZPNmVNRDZ5UmJVa2VHdGlnbTl4U21pdVZL" +
                "RGlzZlNyRURXSXlqbHNSejZGRDViZ25Ua0VYeGlRNXhqZGhSRGlGa0NhM0xuSEM0bmdSK2IzWHhKTi9YQXJPVlBuWjBJbFF2" +
                "bTJrVkcxa21GQkNEalhVQjE5SHlKb1JYcmoxSUh1UE9qSGdQY0I1RVd4VHl3d2tlL28vY2VXK3V5T2FudEZ2QjFEVzVlT0U5" +
                "eU4vVHhyTThTQWRPdkMvOG9NcXRGUVNBVkYvZlpQK3dTNUx3WGkvYWVNakJIMll3dk5EdGs0S2l5eVBlRW13TG5oV1h2cy9P" +
                "QU41QWpmeFBLRjFDVFh3ZWMyMUtOVzhoUSszL1hLVUNBbVVQUWRHUGpHWE91S0dlVFBKb2IyQlRWMzNlYXJZb2lzZG40eUlH" +
                "azZ1OEFVczNzZjFtTjZ5Vmc9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
                "ZSB4bWxucz0iIj48d3NzZTpSZWZlcmVuY2UgVVJJPSIjU2VjdXJpdHlUb2tlbi0yMzhlNDM4Ny04YWM0LTQxMTAtOGQ5MS05" +
                "ODZhNjJiY2EwN2QiIFZhbHVlVHlwZT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAw" +
                "NDAxLXdzcy14NTA5LXRva2VuLXByb2ZpbGUtMS4wI1g1MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlPjwv" +
                "S2V5SW5mbz48L1NpZ25hdHVyZT48L3dzc2U6U2VjdXJpdHk+PC9zb2FwZW52OkhlYWRlcj48c29hcGVudjpCb2R5IHdzdTpJ" +
                "ZD0iQm9keS03M2UxN2RiOS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIiPjxlZXQ6T2Rwb3ZlZD48ZWV0OkhsYXZpY2th" +
                "IHV1aWRfenByYXZ5PSIzM2E0ZGUxOS0wMjg5LTQ3MzQtYTM4ZC1hYThmYzY5OGNjZTUiIGRhdF9wcmlqPSIyMDI2LTEyLTE2" +
                "VDE1OjE4OjA5KzAxOjAwIi8+PGVldDpQb3R2cnplbmkgcG9rPSJjMDUxNzhiNy02MDM5LTQ4OWUtYWQ1Zi05ODZhNjJiYzFi" +
                "OTEtZmYiIHRlc3Q9InRydWUiLz48L2VldDpPZHBvdmVkPjwvc29hcGVudjpCb2R5Pjwvc29hcGVudjpFbnZlbG9wZT4=",
        ),
        Vektor(
            nazev = "synt_ca_true",
            popis = "basicConstraints cA=true",
            kotvy = "TEST",
            pg = "NEOVEREN_CERTIFIKAT",
            produkce = "NEOVEREN_CERTIFIKAT",
            jdkPlatny = true,
            zdroj = null,
            b64 = "PD94bWwgdmVyc2lvbj0nMS4wJyBlbmNvZGluZz0nVVRGLTgnPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOmRzPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcj" +
                "IiB4bWxuczp3c3U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3Mtd3Nz" +
                "ZWN1cml0eS11dGlsaXR5LTEuMC54c2QiIHhtbG5zOndzc2U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0" +
                "LzAxL29hc2lzLTIwMDQwMS13c3Mtd3NzZWN1cml0eS1zZWNleHQtMS4wLnhzZCIgeG1sbnM6c29hcGVuYz0iaHR0cDovL3Nj" +
                "aGVtYXMueG1sc29hcC5vcmcvc29hcC9lbmNvZGluZy8iIHhtbG5zOnNvYXBlbnY9Imh0dHA6Ly9zY2hlbWFzLnhtbHNvYXAu" +
                "b3JnL3NvYXAvZW52ZWxvcGUvIiB4bWxuczpzb2FwPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VudmVsb3Bl" +
                "LyI+PHNvYXBlbnY6SGVhZGVyPjx3c3NlOlNlY3VyaXR5IHNvYXBlbnY6bXVzdFVuZGVyc3RhbmQ9IjEiPjx3c3NlOkJpbmFy" +
                "eVNlY3VyaXR5VG9rZW4gd3N1OklkPSJTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3" +
                "ZCIgRW5jb2RpbmdUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3Nz" +
                "LXNvYXAtbWVzc2FnZS1zZWN1cml0eS0xLjAjQmFzZTY0QmluYXJ5IiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9w" +
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQr" +
                "ekNDQXVPZ0F3SUJBZ0lVYXllbEc2VGJhdkhKbzMyY0pDdVZwaEZkZTJjd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFx" +
                "ZHlRZndmQ0tUcXVQSDhTQ3hITWEyTmUvR3EvTXRsS25HdWtsa2ZVS3AyREVKOWE1UzNLZzBsckczenhQeFdKSnRBcGwyYlZj" +
                "bDJBOEZLeStwT2ROL1lPMzlZdkltdDVubnZxMlpUTlB4enJ0dHEvaWdFR2QzYjF5Q1QwTDlNRGJqMkc0UUV3dFpvQ1NodXIr" +
                "c21HZXVvMFFEUXR3d1JGZFplT2xvT0FXZlc3TGtucjlHWFVOT2c4WUpsaXV6c3BzWWpjL3VUVzFJOHdVcTFETnlTNk8va3hi" +
                "VG9ZMHN3UkZ3SUlYWUVrdU5uMmcrM09kckY2MCtpMDZTS3ZJWVRWZXBUby92M3AzQmJhOE5BWDdOVkZLemZxSEpXZEYzQy9W" +
                "VHlRVS9zNjJvS20zMmVnTXhRLzhMODdxOC9YaGlkQlloemhZcWF3ZGx0a3dUNDQ4K1N5NlFJREFRQUJvNEdjTUlHWk1BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBTUJnTlZIUk1FQlRBREFRSC9NQjBHQTFVZERnUVdCQlF2RVEweEdNMVJZZ3BWYUMyV1VnZVlJ" +
                "UmYxMWpBZkJnTlZIU01FR0RBV2dCUWxodVV5S3NWdG15V2dIOU0rcXMzZWU4VHphakFkQmdOVkhTVUVGakFVQmdnckJnRUZC" +
                "UWNEQkFZSUt3WUJCUVVIQXdJd0dnWURWUjBnQkJNd0VUQVBCZzByQmdFRUFZRzRTQW9CUndFQk1BMEdDU3FHU0liM0RRRUJE" +
                "UVVBQTRJQkFRQmNnUlE2SUZYK0hvaVUzNTlvbldNa3JkNDV4WjB1Z1RGVHIzV1NjZ29nVmhUVjU4NkVMUFBZVmZ2QWdISmVM" +
                "Nk1PTW52cEdIN05kemNZTU8yVlpwUXl0andNQXN4Z2xhRzVsK0pFQyt4NmRuRXpBYVZJcFRrYnQ1ZnVDNmlxUVZBQmFQblVI" +
                "VWpnOUgrQmZ0UVoxb1Q5ajA3MWhTYmFudkwxd0pXM2pldWFML0s5eFRvRk9hcXFxc2N3NTV0WWhLMEVwWW9nWjE2VExSc2FX" +
                "QTVBc0VpTnVaaUgxYWw0QmhuRmFEcUlEOG5ldHVzSUcwOS9URmlwN1RhSGVGcWlTNFQ0UFROL0l4U29uRGp4aCt4amxXSksy" +
                "QXFSOWtIN0JtQ2tFeSt4c0c1VUhzcWd2OGFScGxkbERGcG1pbG1nRjZJRzVBQitpV1pVWS9rZk8wUHFsajNvPC93c3NlOkJp" +
                "bmFyeVNlY3VyaXR5VG9rZW4+PFNpZ25hdHVyZSB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC8wOS94bWxkc2lnIyI+" +
                "CjxTaWduZWRJbmZvPgogIDxDYW5vbmljYWxpemF0aW9uTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAw" +
                "MS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgPFNpZ25hdHVyZU1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIw" +
                "MDEvMDQveG1sZHNpZy1tb3JlI3JzYS1zaGEyNTYiLz4KICA8UmVmZXJlbmNlIFVSST0iI0JvZHktNzNlMTdkYjktMDViNi00" +
                "YjRkLThhMmMtOTg2YTYyYmNkZWZiIj4KICAgIDxUcmFuc2Zvcm1zPgogICAgICA8VHJhbnNmb3JtIEFsZ29yaXRobT0iaHR0" +
                "cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgICA8L1RyYW5zZm9ybXM+CiAgICA8RGlnZXN0TWV0" +
                "aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8wNC94bWxlbmMjc2hhMjU2Ii8+CiAgICA8RGlnZXN0VmFs" +
                "dWU+Wk1vTnVtNFBBdW1BWitoZkVqMUVjeE0xUEpMb2taejZFd002MnpHV1lpdz08L0RpZ2VzdFZhbHVlPgogIDwvUmVmZXJl" +
                "bmNlPgo8L1NpZ25lZEluZm8+CiAgICA8U2lnbmF0dXJlVmFsdWU+Uk11QWozQzhLZzF1S25NZVd2U212cTVUQ1ZsZVlsMVRj" +
                "ZXdoUGE2SnVOa1lRVnhSbzl4NlpRYWJXNjdDYlhvK2FvL0NHSXNQd2NFYTUzTWFrQkJUb0NQYnBMcVgxMzBOQWJHNjhqSk41" +
                "amk2YWJQZTVtSzdYZ1cyWDZiSHM0dnNYVHB0OWUwM21sNHd6UnlBRTFQbFVxbHZRblBuNHliYU1uU0kvV1cwcjhTY2ZQYzRu" +
                "WW8zZUE4cTFWSWlwRlF0bUh1dFJPYnZoaUhaNWtRazBXVFgvRHZaOHc4VzNIWkIyTVQvSWRvRHBma3YvVFBjQU9zK1laVEc3" +
                "TnJrcisvRkIva2VrbG8wT01LcUQrMmFkeVBFL1lUeG8xSGl6N2J5WlUyQU9pMVpWMVNwczBmVk1rcnQrbnRJM2xZUkZRSFQ3" +
                "S0xQSXRra1F1c0QwVm9UM3hrYUxBPT08L1NpZ25hdHVyZVZhbHVlPjxLZXlJbmZvPjx3c3NlOlNlY3VyaXR5VG9rZW5SZWZl" +
                "cmVuY2UgeG1sbnM9IiI+PHdzc2U6UmVmZXJlbmNlIFVSST0iI1NlY3VyaXR5VG9rZW4tMjM4ZTQzODctOGFjNC00MTEwLThk" +
                "OTEtOTg2YTYyYmNhMDdkIiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lz" +
                "LTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiLz48L3dzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
                "ZT48L0tleUluZm8+PC9TaWduYXR1cmU+PC93c3NlOlNlY3VyaXR5Pjwvc29hcGVudjpIZWFkZXI+PHNvYXBlbnY6Qm9keSB3" +
                "c3U6SWQ9IkJvZHktNzNlMTdkYjktMDViNi00YjRkLThhMmMtOTg2YTYyYmNkZWZiIj48ZWV0Ok9kcG92ZWQ+PGVldDpIbGF2" +
                "aWNrYSB1dWlkX3pwcmF2eT0iMzNhNGRlMTktMDI4OS00NzM0LWEzOGQtYWE4ZmM2OThjY2U1IiBkYXRfcHJpaj0iMjAyNi0x" +
                "Mi0xNlQxNToxODowOSswMTowMCIvPjxlZXQ6UG90dnJ6ZW5pIHBvaz0iYzA1MTc4YjctNjAzOS00ODllLWFkNWYtOTg2YTYy" +
                "YmMxYjkxLWZmIiB0ZXN0PSJ0cnVlIi8+PC9lZXQ6T2Rwb3ZlZD48L3NvYXBlbnY6Qm9keT48L3NvYXBlbnY6RW52ZWxvcGU+",
        ),
        Vektor(
            nazev = "synt_kriticke_nezname",
            popis = "neznámé kritické rozšíření",
            kotvy = "TEST",
            pg = "NEOVEREN_CERTIFIKAT",
            produkce = "NEOVEREN_CERTIFIKAT",
            jdkPlatny = true,
            zdroj = null,
            b64 = "PD94bWwgdmVyc2lvbj0nMS4wJyBlbmNvZGluZz0nVVRGLTgnPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOmRzPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcj" +
                "IiB4bWxuczp3c3U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3Mtd3Nz" +
                "ZWN1cml0eS11dGlsaXR5LTEuMC54c2QiIHhtbG5zOndzc2U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0" +
                "LzAxL29hc2lzLTIwMDQwMS13c3Mtd3NzZWN1cml0eS1zZWNleHQtMS4wLnhzZCIgeG1sbnM6c29hcGVuYz0iaHR0cDovL3Nj" +
                "aGVtYXMueG1sc29hcC5vcmcvc29hcC9lbmNvZGluZy8iIHhtbG5zOnNvYXBlbnY9Imh0dHA6Ly9zY2hlbWFzLnhtbHNvYXAu" +
                "b3JnL3NvYXAvZW52ZWxvcGUvIiB4bWxuczpzb2FwPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VudmVsb3Bl" +
                "LyI+PHNvYXBlbnY6SGVhZGVyPjx3c3NlOlNlY3VyaXR5IHNvYXBlbnY6bXVzdFVuZGVyc3RhbmQ9IjEiPjx3c3NlOkJpbmFy" +
                "eVNlY3VyaXR5VG9rZW4gd3N1OklkPSJTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3" +
                "ZCIgRW5jb2RpbmdUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3Nz" +
                "LXNvYXAtbWVzc2FnZS1zZWN1cml0eS0xLjAjQmFzZTY0QmluYXJ5IiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9w" +
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUVE" +
                "RENDQXZTZ0F3SUJBZ0lVQWFhY2tJMmk1R2dHb0pTMEJPdTArVHJEWUs4d0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUF1" +
                "elRyUEtxRW5yVTZmcml1SG50QXdKVForMHYvSGFmVmJlYmtGQTZqZkJuZTRUUWlkd3JmWkVFL0k0cHMvWkxJUjUxTEhFZTBL" +
                "bHRuQ2gzY2V1b2RPRkt2N1Y4V3ArNTEwRGE3WVhUcml4aDZPL2xReHRNYzUvenl4RFNBRlZnaWRUYUprZFVpbFRON0hEVksy" +
                "WUxmYklqVnVLeFU0UGdyeGp5WU9VbUx6QW9IeVFPVjk2YUFra2tQY3g1K0h2UElweGtHMjZCY3R3bUw0U2k1bll1SElTR0w4" +
                "OVg1Z2VXVlMrNGVjU2hYM0JUaDNYUnordkJwcG5VSGQ3RXBmT2FDbk1hNzRRQXEybjRTWXYzNUhqOEZ2RURrNkd2UjhMYklx" +
                "RmFubmZEd05ldDlqckxJMXdzVWFubDl6UWdPckVJL0p6eWRna3VhNU9WWWU2K3lPMWt6MHdJREFRQUJvNEd0TUlHcU1BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUm1jSjJSWkpNY21WS2MxT0lYKzhKQlowbnZm" +
                "REFmQmdOVkhTTUVHREFXZ0JRbGh1VXlLc1Z0bXlXZ0g5TStxczNlZThUemFqQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUJJR0NTc0dBUVFCaG8wZkFRRUIv" +
                "d1FDQlFBd0RRWUpLb1pJaHZjTkFRRU5CUUFEZ2dFQkFDZ0F6SmhubWE4T2F2clRGaWN4aCtkSVcva1hnbExGT2NMUk5wMm1s" +
                "OW9vcStCRHZpWUllZUM1WWJLSkQrbWRDQTZQZWlya0RrQlAwYXE5bmd3TTJiWVJTZEh3VVk1Z1pDVFpOUjNKdmR6WUNjYity" +
                "YnU2bmN2ZmZReXAzZU9KVFhBd3dQZERWTUJkWlMvdXpCV1BEVVRaaHFMcXJ4RTZoRjZ4eDhpRjgycDJwRHpkM28zQi9XWEF0" +
                "aU5OMzV4amhYV1lzMzFQbVJWelR6ZnhvY2dsTXpQemtIcGt1WW5DekI4amJvb3RWdFZEemk2TWRIVUhPWFRIcVBZQ2ZhNS9S" +
                "cFRkdlRMNkZqZGtQUGRrMHlFRkowdTg0WEJ1QVE1OCtKbjBmMGR0ZDJuMzErTngyeHBaL1lyYnZHYmRQUGg3VFd3M3cxVVc5" +
                "RWNYTzlMRjUwbmt5U1U9PC93c3NlOkJpbmFyeVNlY3VyaXR5VG9rZW4+PFNpZ25hdHVyZSB4bWxucz0iaHR0cDovL3d3dy53" +
                "My5vcmcvMjAwMC8wOS94bWxkc2lnIyI+CjxTaWduZWRJbmZvPgogIDxDYW5vbmljYWxpemF0aW9uTWV0aG9kIEFsZ29yaXRo" +
                "bT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgPFNpZ25hdHVyZU1ldGhvZCBBbGdvcml0" +
                "aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZHNpZy1tb3JlI3JzYS1zaGEyNTYiLz4KICA8UmVmZXJlbmNlIFVS" +
                "ST0iI0JvZHktNzNlMTdkYjktMDViNi00YjRkLThhMmMtOTg2YTYyYmNkZWZiIj4KICAgIDxUcmFuc2Zvcm1zPgogICAgICA8" +
                "VHJhbnNmb3JtIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgICA8L1Ry" +
                "YW5zZm9ybXM+CiAgICA8RGlnZXN0TWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8wNC94bWxlbmMj" +
                "c2hhMjU2Ii8+CiAgICA8RGlnZXN0VmFsdWU+Wk1vTnVtNFBBdW1BWitoZkVqMUVjeE0xUEpMb2taejZFd002MnpHV1lpdz08" +
                "L0RpZ2VzdFZhbHVlPgogIDwvUmVmZXJlbmNlPgo8L1NpZ25lZEluZm8+CiAgICA8U2lnbmF0dXJlVmFsdWU+bFFrckZWckV0" +
                "R3hGMFBXOFhIRk5WV2RnRStQclQwWDRlN1FmZXZiRU15RnNoeEQ2TEFwR3FaVlordWpRVlpCZGljOGVJUEVTTC9QWmJaTTJD" +
                "YWRYSlFzanpmeUJOYnZlM1grSDRFdzVtb3VjY3k0YnR5YVF0WHoxSDN3cE9GVTVRUFN4bSswOFNndmNZdEljR080cWxjSkQ3" +
                "SE9RVkRTeCtJMmxTcDFxSWJhWGxFa2ZHaWxQc3c3alNmejlnYWFoUFF3ZXR6UFVXVFJDL1hibnNwWmY4Tmw5cVRYaFJkVHpC" +
                "cGVMVGowem5aSmZldkp4Z1M2Wk9SbW93SVNJMXA5RUZEeXRRa25nRHhDc2xEMFduZXJ4bktEdHlvZEE0aDFBL1ltUEdLL3Qz" +
                "THBwdklveGFtYW5GM1lCNXBUcTBtQzJtSG1lM29NbjVQN3ZDRlB0U2xSQklRPT08L1NpZ25hdHVyZVZhbHVlPjxLZXlJbmZv" +
                "Pjx3c3NlOlNlY3VyaXR5VG9rZW5SZWZlcmVuY2UgeG1sbnM9IiI+PHdzc2U6UmVmZXJlbmNlIFVSST0iI1NlY3VyaXR5VG9r" +
                "ZW4tMjM4ZTQzODctOGFjNC00MTEwLThkOTEtOTg2YTYyYmNhMDdkIiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9w" +
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiLz48L3dz" +
                "c2U6U2VjdXJpdHlUb2tlblJlZmVyZW5jZT48L0tleUluZm8+PC9TaWduYXR1cmU+PC93c3NlOlNlY3VyaXR5Pjwvc29hcGVu" +
                "djpIZWFkZXI+PHNvYXBlbnY6Qm9keSB3c3U6SWQ9IkJvZHktNzNlMTdkYjktMDViNi00YjRkLThhMmMtOTg2YTYyYmNkZWZi" +
                "Ij48ZWV0Ok9kcG92ZWQ+PGVldDpIbGF2aWNrYSB1dWlkX3pwcmF2eT0iMzNhNGRlMTktMDI4OS00NzM0LWEzOGQtYWE4ZmM2" +
                "OThjY2U1IiBkYXRfcHJpaj0iMjAyNi0xMi0xNlQxNToxODowOSswMTowMCIvPjxlZXQ6UG90dnJ6ZW5pIHBvaz0iYzA1MTc4" +
                "YjctNjAzOS00ODllLWFkNWYtOTg2YTYyYmMxYjkxLWZmIiB0ZXN0PSJ0cnVlIi8+PC9lZXQ6T2Rwb3ZlZD48L3NvYXBlbnY6" +
                "Qm9keT48L3NvYXBlbnY6RW52ZWxvcGU+",
        ),
        Vektor(
            nazev = "synt_rsa_1024",
            popis = "RSA 1024",
            kotvy = "TEST",
            pg = "NEOVEREN_CERTIFIKAT",
            produkce = "NEOVEREN_CERTIFIKAT",
            jdkPlatny = true,
            zdroj = null,
            b64 = "PD94bWwgdmVyc2lvbj0nMS4wJyBlbmNvZGluZz0nVVRGLTgnPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOmRzPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcj" +
                "IiB4bWxuczp3c3U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3Mtd3Nz" +
                "ZWN1cml0eS11dGlsaXR5LTEuMC54c2QiIHhtbG5zOndzc2U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0" +
                "LzAxL29hc2lzLTIwMDQwMS13c3Mtd3NzZWN1cml0eS1zZWNleHQtMS4wLnhzZCIgeG1sbnM6c29hcGVuYz0iaHR0cDovL3Nj" +
                "aGVtYXMueG1sc29hcC5vcmcvc29hcC9lbmNvZGluZy8iIHhtbG5zOnNvYXBlbnY9Imh0dHA6Ly9zY2hlbWFzLnhtbHNvYXAu" +
                "b3JnL3NvYXAvZW52ZWxvcGUvIiB4bWxuczpzb2FwPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VudmVsb3Bl" +
                "LyI+PHNvYXBlbnY6SGVhZGVyPjx3c3NlOlNlY3VyaXR5IHNvYXBlbnY6bXVzdFVuZGVyc3RhbmQ9IjEiPjx3c3NlOkJpbmFy" +
                "eVNlY3VyaXR5VG9rZW4gd3N1OklkPSJTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3" +
                "ZCIgRW5jb2RpbmdUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3Nz" +
                "LXNvYXAtbWVzc2FnZS1zZWN1cml0eS0xLjAjQmFzZTY0QmluYXJ5IiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9w" +
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSURk" +
                "RENDQWx5Z0F3SUJBZ0lVSWltMmhGbjlVWUdVUG9ON28rKzZlS3pFQmVvd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlHZk1BMEdDU3FHU0liM0RRRUJBUVVBQTRHTkFEQ0JpUUtCZ1FEUGhHc3FU" +
                "eUZJeHNoUWNlM3pXMWtETnJjR0lJZ0VaUE9JbitObWc3OGtBUG5WSmtnRTRGcGhqQVRjUStmek10blR1KzBTbXhJV0hJTUcv" +
                "azdLcFY4VzMvTjgyQkpTejRDRXFEV2p0T2cxRHZrcWRGTGNRQ05BM2QwcHpYSUNRTUtVS0phdXlDVEJOa3I1ODcyWFNuYWll" +
                "YU1ybDZ2VEFoS3AySnY5ejhBMzN3SURBUUFCbzRHWk1JR1dNQTRHQTFVZER3RUIvd1FFQXdJRjREQUpCZ05WSFJNRUFqQUFN" +
                "QjBHQTFVZERnUVdCQlJzd3dpMEtqd0pNMitwUmsvaTB0c0RJODFCMkRBZkJnTlZIU01FR0RBV2dCUWxodVV5S3NWdG15V2dI" +
                "OU0rcXMzZWU4VHphakFkQmdOVkhTVUVGakFVQmdnckJnRUZCUWNEQkFZSUt3WUJCUVVIQXdJd0dnWURWUjBnQkJNd0VUQVBC" +
                "ZzByQmdFRUFZRzRTQW9CUndFQk1BMEdDU3FHU0liM0RRRUJEUVVBQTRJQkFRQnRnTGdOSDF0TUVXUmoxakxicTdKMlkyMlcy" +
                "T1RERVpUTEtpMzZGMTM5Y3FDeHYyS3dJdWQzMTE5d3BRYjE5MldYVFVlZlJuR09qMXpvVkxNbVZmWEo2cGUzaVhuak5XNWRu" +
                "WlNSZkNMYTh6a2p2bmlPQXNNRTZiaW5iYis0bzF1L2hiSDdsaUFmZWNNY3lkMmVETmFyU3BDZlNGV2xNTjJVczJxK2Fub1Fm" +
                "REFlSVpYZU9mSWdMZ3piVDVWbWdtdUEyWHMxNjhhc3NFNThMdXJXY0g5dk5LV0toTXptR3N4OWJtMHJkZ2szaklLV2h1VXIr" +
                "SGw5MDFNYVZ5TWVoUWd3ZFRXWHQ1aVArdHVjaERpbHM4elVwVkJ5cHZ2elB3cjdjU1NKSWpKN09TSGNwVEhXYUJiZzRQSHlV" +
                "TnYzRzRtb0NISHhYZ29VR2p5alQvN05ZNUxuPC93c3NlOkJpbmFyeVNlY3VyaXR5VG9rZW4+PFNpZ25hdHVyZSB4bWxucz0i" +
                "aHR0cDovL3d3dy53My5vcmcvMjAwMC8wOS94bWxkc2lnIyI+CjxTaWduZWRJbmZvPgogIDxDYW5vbmljYWxpemF0aW9uTWV0" +
                "aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgPFNpZ25hdHVyZU1l" +
                "dGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZHNpZy1tb3JlI3JzYS1zaGEyNTYiLz4KICA8" +
                "UmVmZXJlbmNlIFVSST0iI0JvZHktNzNlMTdkYjktMDViNi00YjRkLThhMmMtOTg2YTYyYmNkZWZiIj4KICAgIDxUcmFuc2Zv" +
                "cm1zPgogICAgICA8VHJhbnNmb3JtIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4j" +
                "Ii8+CiAgICA8L1RyYW5zZm9ybXM+CiAgICA8RGlnZXN0TWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAw" +
                "MS8wNC94bWxlbmMjc2hhMjU2Ii8+CiAgICA8RGlnZXN0VmFsdWU+Wk1vTnVtNFBBdW1BWitoZkVqMUVjeE0xUEpMb2taejZF" +
                "d002MnpHV1lpdz08L0RpZ2VzdFZhbHVlPgogIDwvUmVmZXJlbmNlPgo8L1NpZ25lZEluZm8+CiAgICA8U2lnbmF0dXJlVmFs" +
                "dWU+dHRXTzhlVCtNRjNWL2FUbDlVYkdyaC9rWlIwWU1OTnNpYkxlRkRHRTMwN0w1RnE0ZUJlOUdjT3NoTWhiMVpVV3BObEFU" +
                "QnYrU01DT0c2ZWZ3SUQvNmp5ZEVLNjdnZC8zZkNwVzFwWUQwVVRJeW5PdXZjRXNEQjVnM2NoRlYxNC9lVGRQVWtkKzAydUU4" +
                "YTV4RVZ1WnBNdCs1QVdrSzhvcHRFNXg4eUxPcnJRPTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlU" +
                "b2tlblJlZmVyZW5jZSB4bWxucz0iIj48d3NzZTpSZWZlcmVuY2UgVVJJPSIjU2VjdXJpdHlUb2tlbi0yMzhlNDM4Ny04YWM0" +
                "LTQxMTAtOGQ5MS05ODZhNjJiY2EwN2QiIFZhbHVlVHlwZT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQv" +
                "MDEvb2FzaXMtMjAwNDAxLXdzcy14NTA5LXRva2VuLXByb2ZpbGUtMS4wI1g1MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2Vu" +
                "UmVmZXJlbmNlPjwvS2V5SW5mbz48L1NpZ25hdHVyZT48L3dzc2U6U2VjdXJpdHk+PC9zb2FwZW52OkhlYWRlcj48c29hcGVu" +
                "djpCb2R5IHdzdTpJZD0iQm9keS03M2UxN2RiOS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIiPjxlZXQ6T2Rwb3ZlZD48" +
                "ZWV0OkhsYXZpY2thIHV1aWRfenByYXZ5PSIzM2E0ZGUxOS0wMjg5LTQ3MzQtYTM4ZC1hYThmYzY5OGNjZTUiIGRhdF9wcmlq" +
                "PSIyMDI2LTEyLTE2VDE1OjE4OjA5KzAxOjAwIi8+PGVldDpQb3R2cnplbmkgcG9rPSJjMDUxNzhiNy02MDM5LTQ4OWUtYWQ1" +
                "Zi05ODZhNjJiYzFiOTEtZmYiIHRlc3Q9InRydWUiLz48L2VldDpPZHBvdmVkPjwvc29hcGVudjpCb2R5Pjwvc29hcGVudjpF" +
                "bnZlbG9wZT4=",
        ),
        Vektor(
            nazev = "synt_plat_do_rovno",
            popis = "notAfter = dat_prij (mez včetně)",
            kotvy = "TEST",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
            jdkPlatny = true,
            zdroj = null,
            b64 = "PD94bWwgdmVyc2lvbj0nMS4wJyBlbmNvZGluZz0nVVRGLTgnPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOmRzPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcj" +
                "IiB4bWxuczp3c3U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3Mtd3Nz" +
                "ZWN1cml0eS11dGlsaXR5LTEuMC54c2QiIHhtbG5zOndzc2U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0" +
                "LzAxL29hc2lzLTIwMDQwMS13c3Mtd3NzZWN1cml0eS1zZWNleHQtMS4wLnhzZCIgeG1sbnM6c29hcGVuYz0iaHR0cDovL3Nj" +
                "aGVtYXMueG1sc29hcC5vcmcvc29hcC9lbmNvZGluZy8iIHhtbG5zOnNvYXBlbnY9Imh0dHA6Ly9zY2hlbWFzLnhtbHNvYXAu" +
                "b3JnL3NvYXAvZW52ZWxvcGUvIiB4bWxuczpzb2FwPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VudmVsb3Bl" +
                "LyI+PHNvYXBlbnY6SGVhZGVyPjx3c3NlOlNlY3VyaXR5IHNvYXBlbnY6bXVzdFVuZGVyc3RhbmQ9IjEiPjx3c3NlOkJpbmFy" +
                "eVNlY3VyaXR5VG9rZW4gd3N1OklkPSJTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3" +
                "ZCIgRW5jb2RpbmdUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3Nz" +
                "LXNvYXAtbWVzc2FnZS1zZWN1cml0eS0xLjAjQmFzZTY0QmluYXJ5IiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9w" +
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQr" +
                "RENDQXVDZ0F3SUJBZ0lVTURaRHpOejZ5K1o5VDRKd0pOa1lmelBiOXVnd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkyTVRJeE5qRTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFs" +
                "c3JSUlI2VzNyenZuS0UyNTBQVkRUS2V6UXA1U2pKT3V2ajZQWXhzNWIyTjRTMTFyY3lvOUpUa2YxdytlbnBUNWZkaVI0QWtm" +
                "YitBckpZdzVUVGhad01Mc2ZMTW9YaS9mZVVBMnNYWjkzdzEweStXZkVlUUkweFNjaGQ4bzJYZXg4bnpxVnVYaHlqb2hkZlFZ" +
                "MHBtWDMxR3VuK1BpYmpKemx4K3hNTCtnMTVHellLOGYvRlRrSjBMTkFZU0k3endubDVOYXNlYkwxOXMwcjBnY1d3aFlKQWFu" +
                "aDFnOWNCeUFobUZsb3lFclNLWHA0T1pTVHpndStnbHFWektHT1BwM3QzSjFwTUFmMmhleVA1TW5hSHYvUC9SZ0dYdjk4cGRz" +
                "YXdBZWM2RzcwNzVxdzVEcEh6aUVqVTRudnZORXlJQ25jdkV3Q2Vnck5md09ESFB5Q2Y2bXdJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCU2tnNU4wQ3lSMVVvOG9LQ3EwalFJRWNXV1JG" +
                "akFmQmdOVkhTTUVHREFXZ0JRbGh1VXlLc1Z0bXlXZ0g5TStxczNlZThUemFqQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFCSGEvdUpvTGxFVURYMVc1TFFmNGtFUjZXaU43UUVmVWY0TEtKVitxQUQvSEZ2R0pOWXpCRjNqRnp3RHBET1d3Vlgw" +
                "em15ZXZVbDhtTStSUm1uVDYvekQwUm1hWGFXSGM2bThzQ253ZGxSQVdITDBqc1BmcXc2OXpzNkQ2MVJINnY4a3BUZit3Z1Fr" +
                "UkoyL0cwenZnTStuSEJjdEQ0NElla2pLOW4wQUFyTWpoR3FMNEhHYjRtV0dYZlFDVzZHUUNqdkY2MlFKbmRBMW03eERBaG9q" +
                "VFhRM0E2MXpEUk04b2NTOEdubjBrUkZ6Q2liVXBvOEsycFRNRFV2aFM0UHo1Y21OYWtkem1ZUHVyV2hVbnI5bXZzMjFvK2lw" +
                "UEN2QitGR2JldTZra0lmYWw3T2FlcndqSkVvY0lScWlRYS92UVR6NHZSdTVCQzBZU1ZpbFpYbE1aa0U8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5SK3IxZHNOUWpTMzRFVkdjVUJ5L1J0dDE5Vmg1SkxGZGVXQjVr" +
                "c2lGN1g4UTlCQUliQ09xYWN0c3cxRVB0cHFXNk9sM1NiUS8xSVB5NmoyWHYvTm1xcmszWTBBSWl0dnZneUttRml0OGw1LzRs" +
                "aEgzMUVmblBKNnorVzB3NFB5Y3Z6NEdkZWU5Y2JLSHlzalBUQWxySUYyWC9JTERYSG9YOEZOSlJ1NUhlYXFlWFBUeUxSWXdT" +
                "bk1ud3ZNMkNCT01YQlo1OWJoSGY3R3d2ZUVuSWliU0F3bXZiNi9IUmVnaXAzaXBCNUY0amZnb2g4M2RWSm03Tk96K1Bhak85" +
                "QUxPRFU2S0FaYWVGNHZDQjFkSjlORWRPY05IeWtxSFJJNnpRRE1xa3FpajhvSGFKUlJSRExGRGkzSXVxc2wyVGpZbE1ncnZt" +
                "Ym1ETWF4dHg0Y0VOUkhyOWc9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
                "ZSB4bWxucz0iIj48d3NzZTpSZWZlcmVuY2UgVVJJPSIjU2VjdXJpdHlUb2tlbi0yMzhlNDM4Ny04YWM0LTQxMTAtOGQ5MS05" +
                "ODZhNjJiY2EwN2QiIFZhbHVlVHlwZT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAw" +
                "NDAxLXdzcy14NTA5LXRva2VuLXByb2ZpbGUtMS4wI1g1MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlPjwv" +
                "S2V5SW5mbz48L1NpZ25hdHVyZT48L3dzc2U6U2VjdXJpdHk+PC9zb2FwZW52OkhlYWRlcj48c29hcGVudjpCb2R5IHdzdTpJ" +
                "ZD0iQm9keS03M2UxN2RiOS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIiPjxlZXQ6T2Rwb3ZlZD48ZWV0OkhsYXZpY2th" +
                "IHV1aWRfenByYXZ5PSIzM2E0ZGUxOS0wMjg5LTQ3MzQtYTM4ZC1hYThmYzY5OGNjZTUiIGRhdF9wcmlqPSIyMDI2LTEyLTE2" +
                "VDE1OjE4OjA5KzAxOjAwIi8+PGVldDpQb3R2cnplbmkgcG9rPSJjMDUxNzhiNy02MDM5LTQ4OWUtYWQ1Zi05ODZhNjJiYzFi" +
                "OTEtZmYiIHRlc3Q9InRydWUiLz48L2VldDpPZHBvdmVkPjwvc29hcGVudjpCb2R5Pjwvc29hcGVudjpFbnZlbG9wZT4=",
        ),
        Vektor(
            nazev = "synt_plat_od_rovno",
            popis = "notBefore = dat_prij (mez včetně)",
            kotvy = "TEST",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
            jdkPlatny = true,
            zdroj = null,
            b64 = "PD94bWwgdmVyc2lvbj0nMS4wJyBlbmNvZGluZz0nVVRGLTgnPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOmRzPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcj" +
                "IiB4bWxuczp3c3U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3Mtd3Nz" +
                "ZWN1cml0eS11dGlsaXR5LTEuMC54c2QiIHhtbG5zOndzc2U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0" +
                "LzAxL29hc2lzLTIwMDQwMS13c3Mtd3NzZWN1cml0eS1zZWNleHQtMS4wLnhzZCIgeG1sbnM6c29hcGVuYz0iaHR0cDovL3Nj" +
                "aGVtYXMueG1sc29hcC5vcmcvc29hcC9lbmNvZGluZy8iIHhtbG5zOnNvYXBlbnY9Imh0dHA6Ly9zY2hlbWFzLnhtbHNvYXAu" +
                "b3JnL3NvYXAvZW52ZWxvcGUvIiB4bWxuczpzb2FwPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VudmVsb3Bl" +
                "LyI+PHNvYXBlbnY6SGVhZGVyPjx3c3NlOlNlY3VyaXR5IHNvYXBlbnY6bXVzdFVuZGVyc3RhbmQ9IjEiPjx3c3NlOkJpbmFy" +
                "eVNlY3VyaXR5VG9rZW4gd3N1OklkPSJTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3" +
                "ZCIgRW5jb2RpbmdUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3Nz" +
                "LXNvYXAtbWVzc2FnZS1zZWN1cml0eS0xLjAjQmFzZTY0QmluYXJ5IiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9w" +
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQr" +
                "RENDQXVDZ0F3SUJBZ0lVTldRQlczTFFBOVZUY21QbUNCSUpUTTFWbVg4d0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1USXhOakUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFx" +
                "clNQN3EzRkZnWnBTTkVLWFg2dlVOay8yUFpqczNOSkVkQ1FaNll4M0NTdlRWb0NXbXZzS215d0FiUjhiV25CbngvOEEyOGl1" +
                "TjI4N2JMUGxoY0dKMFFid1NaZVROcGlZdXE4ZjhxeE0wVEF3WThMNEhKdVZuTytDQ1d1MC9GTDlnUlFpL3NnR3c0bWxVbi9X" +
                "YzRndlc0T1pLWkp6OG5iNUZRR1N2bmtRUSt2QTZaOGRIa2Q5NFpuRjUrQnhKdUJTUTV6NXZUOE95NDNCQXR4Q3JCa05pVDBC" +
                "WVJhSDRXZWZCNkRiOUl4QU1kRWJxdHFWQTd5L0dMT1dGUi9tL3VrZVBUVUM0TCsrMjlOMFJGT3pMTHJZbytzQVlscWtZbndW" +
                "Y2pJYTYrcG4yZ3E2R0lxTkRvUXRoakp6MUJld05HWWVhTHhvVS9DdWlMcjArVDkrYmdqdFFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCU1FGbVJrNjRuZTBYQlNCYk81cVJYYXRSSXBF" +
                "ekFmQmdOVkhTTUVHREFXZ0JRbGh1VXlLc1Z0bXlXZ0g5TStxczNlZThUemFqQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFBS2tPY3JPS28yaVg3RnE2RTE3a21KbkZaM2FONGJWR3crMlJBYm5YUTNDbzU5cVRLOVJuMVUxZVc5MzRJdWZWem1h" +
                "QWZJUWRaZzVFTEh5STY1NHZuMnBFUVRzMUxrVGZzMk91U3NtcFUzek1IOUR2VkthcWZHSGw1RWc4WjFNVHNqTVZZbUZETjI5" +
                "dUVoL1Y2N3F6Q3FaU3lkQURkc0owTmNKQmVhT3hqVktIa3hxZGZqQzQ5UzcxZHUzeng5N0dDeXJETzNMRmtDczZkV0cxSEht" +
                "YVMxYTNZbWIzRHNtVFVzQ1kvZXd3S1ZlU1BFUXc4Z1haS1hpVmZoR3FCNzN3OEdnN1k0d05HOG5FNzRQNEdGaXJITGlyRnR5" +
                "UEc1NDJOMDMzNnBXSzZ4di9VYmhobnFCQm5RbEt0ejE3b0xsT0NPTFY1a2ZEQjlFLzdHdWNQRzhkVnk8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5ockFFVFBKZTVvYnBQZERlZE84U3VIc3YyUUdwYXJZVzl0VUtP" +
                "SU5hZllYc0lqYUVQMWY0TUhJWGI5SkNlWXRaL0JFaVRZWEpNU3dGRXk0b3MvamhwR3lqdERLSm9YcWNSc2pGS3pwU0xVSDlt" +
                "UjFyUnIrelB1SWdSS2NUL2lIYTE0enlTVUp5di9wR1E5citOa0t5VkNyL3RJb1NJbUFXbDFuY1BFaDNBeHh6bGNQV0xsYXB5" +
                "N0pCZ3gzYU1iNnJOeGVRdWRJdUFtcThiTFRsblFBSURHRXRtM1VkTnd6bS9xRnpMSEgxajRWeUlWd3ZZVG5vVm43d0h6NUJh" +
                "OUtVb0drNFpyUkhya0ZIUExRMlRVUm42dkNpS2l1QkswSEdXNEFlS0tMZ3RmQXVvM2c1cHZ4dGlabndTTEltb3FqZnc2SGRo" +
                "Njk2cHlzYXF0T0VPZDBTcnc9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
                "ZSB4bWxucz0iIj48d3NzZTpSZWZlcmVuY2UgVVJJPSIjU2VjdXJpdHlUb2tlbi0yMzhlNDM4Ny04YWM0LTQxMTAtOGQ5MS05" +
                "ODZhNjJiY2EwN2QiIFZhbHVlVHlwZT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAw" +
                "NDAxLXdzcy14NTA5LXRva2VuLXByb2ZpbGUtMS4wI1g1MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlPjwv" +
                "S2V5SW5mbz48L1NpZ25hdHVyZT48L3dzc2U6U2VjdXJpdHk+PC9zb2FwZW52OkhlYWRlcj48c29hcGVudjpCb2R5IHdzdTpJ" +
                "ZD0iQm9keS03M2UxN2RiOS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIiPjxlZXQ6T2Rwb3ZlZD48ZWV0OkhsYXZpY2th" +
                "IHV1aWRfenByYXZ5PSIzM2E0ZGUxOS0wMjg5LTQ3MzQtYTM4ZC1hYThmYzY5OGNjZTUiIGRhdF9wcmlqPSIyMDI2LTEyLTE2" +
                "VDE1OjE4OjA5KzAxOjAwIi8+PGVldDpQb3R2cnplbmkgcG9rPSJjMDUxNzhiNy02MDM5LTQ4OWUtYWQ1Zi05ODZhNjJiYzFi" +
                "OTEtZmYiIHRlc3Q9InRydWUiLz48L2VldDpPZHBvdmVkPjwvc29hcGVudjpCb2R5Pjwvc29hcGVudjpFbnZlbG9wZT4=",
        ),
        Vektor(
            nazev = "synt_prosly",
            popis = "notAfter = dat_prij − 1 s",
            kotvy = "TEST",
            pg = "NEOVEREN_PLATNOST",
            produkce = "NEOVEREN_PLATNOST",
            jdkPlatny = true,
            zdroj = null,
            b64 = "PD94bWwgdmVyc2lvbj0nMS4wJyBlbmNvZGluZz0nVVRGLTgnPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOmRzPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcj" +
                "IiB4bWxuczp3c3U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3Mtd3Nz" +
                "ZWN1cml0eS11dGlsaXR5LTEuMC54c2QiIHhtbG5zOndzc2U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0" +
                "LzAxL29hc2lzLTIwMDQwMS13c3Mtd3NzZWN1cml0eS1zZWNleHQtMS4wLnhzZCIgeG1sbnM6c29hcGVuYz0iaHR0cDovL3Nj" +
                "aGVtYXMueG1sc29hcC5vcmcvc29hcC9lbmNvZGluZy8iIHhtbG5zOnNvYXBlbnY9Imh0dHA6Ly9zY2hlbWFzLnhtbHNvYXAu" +
                "b3JnL3NvYXAvZW52ZWxvcGUvIiB4bWxuczpzb2FwPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VudmVsb3Bl" +
                "LyI+PHNvYXBlbnY6SGVhZGVyPjx3c3NlOlNlY3VyaXR5IHNvYXBlbnY6bXVzdFVuZGVyc3RhbmQ9IjEiPjx3c3NlOkJpbmFy" +
                "eVNlY3VyaXR5VG9rZW4gd3N1OklkPSJTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3" +
                "ZCIgRW5jb2RpbmdUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3Nz" +
                "LXNvYXAtbWVzc2FnZS1zZWN1cml0eS0xLjAjQmFzZTY0QmluYXJ5IiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9w" +
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQr" +
                "RENDQXVDZ0F3SUJBZ0lVVnowdWp0WTk2UHVxZCtoQjI1a2l6RWNLc2FRd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkyTVRJeE5qRTBNVGd3T0Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUEy" +
                "OEdUZ2JWUzBZaUlUYTZDZFJYaG50dlQwa2poMkt2VWQ5RG9KSkhwY0NtMFAySHE1OEtrNHJxSldqeWNZZk83OUVMTitydGdl" +
                "Lyt3L0YzWXlDS3J6SXpsTmlYeE1yeGQyTnJicjhVTnByZlJ6bEZxSVVqeWY0ek1RL1FFYUczT0NUeXVZSVpsOHhJTFA0bDRq" +
                "QU5Nd0dIamIvT3Y4OEdtbGlSZWYwYmpFS2hQaHp3b0o2WjBqZ05FVzBTaEoyRmpDV094dVJwQ3dpRjA0UzgraW1nempPM1li" +
                "bWFPQnZvK2dobi9XWnNTU3JQRVcyM2ZjNUFWb2NUVjgzUHpTK3lvWW10MjVFeEF5NTRiOWRYRnVTaGhmMk9IODREbE82aTUz" +
                "QVJYTk1BUEJhc2JLVGQ5OFVWWi9tVzYvZ1JuaTZTVVR1b0xlUmlxdDN0ZktiU2liTXhpa3dJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUzhGazhjVUF5aURZdURLNnM4UFhNSU9YSG9Z" +
                "ekFmQmdOVkhTTUVHREFXZ0JRbGh1VXlLc1Z0bXlXZ0g5TStxczNlZThUemFqQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFBN1RKd25DUGprOFVFME1vc0JrVllYaGkxMmszZG1nbEJWZWltL2huZDE4REE0Ni9WZFZOekxZZ1RvT1dMdzNlbEFa" +
                "ZndvSThmczlFcXNZMWZQa1AwL2JuREVXTWV0ZzB3T0RBdFZtUEpUYStDUk5GYmczL3BpUVNOTmZuVVZhUGFwZTUySzliMjdq" +
                "TUxPbUEwbHVWRWx5QXQxUzlhUGJzbXpjU016RnhNSmptRkRFdklRMlNXckU5R0lqTlVnQ1REZjd2cnJXajFKL0tvWkNWc05r" +
                "akFnbCsvQXNwcWJ3SU5rRGM1S0ZoK2s1V1FjaXhnZWppakVQSExYK2Z0Z2oyaUgyeWw3ZVg0SnhLTVl6UC9jeTEyQmtCbGZQ" +
                "emtSdmtyQkJYbmpQSUphcndiUHhRVWk3U1hzMTE2VjdGdU5GbWN6UldsQVBxd2N5NnpCUHN2R2VkZGo8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT52UTlPeWt2R0VCTHhHL0hmaDFHbzVhK28vbzlTbkZTS3pvMUVj" +
                "dkJHZmwwU0hQUFNuSzhKK3VneExlTmFwTlZxNURzOU03bnRGamFhbWZ0U1JWT1RCWnZzeng4TnErTTJBKzZkd0tORDJpL1FB" +
                "eGxYUFVSbUVQZHZRZjBaVWM4cnpjZ0pUaTlpWGRQVGpHNmQ5TzVBN28ya2R5TU1nT0k1b3ZKKzg2Q0ViVnVZVzd4MjhaRnVy" +
                "WGhhZURZUU04NFl2ZDQwYzJVbzN0Nlp1amd4czVLcU5JazBqYko5V0gzb1lCVE5FcHB0ZlNIeXZqalNWeGdyVERWMnNqT1N5" +
                "aFhodWF0c0pKZjdQcCt0RzlCSlFSQWpmUS94Y0hhd1MyZlg4K1REbE82OUVQSjNNUExxYVhmUGh4S3pjdWRIRlpJeVp6czdN" +
                "dXNqV1NxVDNLS25WbXkxVGc9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
                "ZSB4bWxucz0iIj48d3NzZTpSZWZlcmVuY2UgVVJJPSIjU2VjdXJpdHlUb2tlbi0yMzhlNDM4Ny04YWM0LTQxMTAtOGQ5MS05" +
                "ODZhNjJiY2EwN2QiIFZhbHVlVHlwZT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAw" +
                "NDAxLXdzcy14NTA5LXRva2VuLXByb2ZpbGUtMS4wI1g1MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlPjwv" +
                "S2V5SW5mbz48L1NpZ25hdHVyZT48L3dzc2U6U2VjdXJpdHk+PC9zb2FwZW52OkhlYWRlcj48c29hcGVudjpCb2R5IHdzdTpJ" +
                "ZD0iQm9keS03M2UxN2RiOS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIiPjxlZXQ6T2Rwb3ZlZD48ZWV0OkhsYXZpY2th" +
                "IHV1aWRfenByYXZ5PSIzM2E0ZGUxOS0wMjg5LTQ3MzQtYTM4ZC1hYThmYzY5OGNjZTUiIGRhdF9wcmlqPSIyMDI2LTEyLTE2" +
                "VDE1OjE4OjA5KzAxOjAwIi8+PGVldDpQb3R2cnplbmkgcG9rPSJjMDUxNzhiNy02MDM5LTQ4OWUtYWQ1Zi05ODZhNjJiYzFi" +
                "OTEtZmYiIHRlc3Q9InRydWUiLz48L2VldDpPZHBvdmVkPjwvc29hcGVudjpCb2R5Pjwvc29hcGVudjpFbnZlbG9wZT4=",
        ),
        Vektor(
            nazev = "synt_budouci",
            popis = "notBefore = dat_prij + 1 s",
            kotvy = "TEST",
            pg = "NEOVEREN_PLATNOST",
            produkce = "NEOVEREN_PLATNOST",
            jdkPlatny = true,
            zdroj = null,
            b64 = "PD94bWwgdmVyc2lvbj0nMS4wJyBlbmNvZGluZz0nVVRGLTgnPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOmRzPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcj" +
                "IiB4bWxuczp3c3U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3Mtd3Nz" +
                "ZWN1cml0eS11dGlsaXR5LTEuMC54c2QiIHhtbG5zOndzc2U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0" +
                "LzAxL29hc2lzLTIwMDQwMS13c3Mtd3NzZWN1cml0eS1zZWNleHQtMS4wLnhzZCIgeG1sbnM6c29hcGVuYz0iaHR0cDovL3Nj" +
                "aGVtYXMueG1sc29hcC5vcmcvc29hcC9lbmNvZGluZy8iIHhtbG5zOnNvYXBlbnY9Imh0dHA6Ly9zY2hlbWFzLnhtbHNvYXAu" +
                "b3JnL3NvYXAvZW52ZWxvcGUvIiB4bWxuczpzb2FwPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VudmVsb3Bl" +
                "LyI+PHNvYXBlbnY6SGVhZGVyPjx3c3NlOlNlY3VyaXR5IHNvYXBlbnY6bXVzdFVuZGVyc3RhbmQ9IjEiPjx3c3NlOkJpbmFy" +
                "eVNlY3VyaXR5VG9rZW4gd3N1OklkPSJTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3" +
                "ZCIgRW5jb2RpbmdUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3Nz" +
                "LXNvYXAtbWVzc2FnZS1zZWN1cml0eS0xLjAjQmFzZTY0QmluYXJ5IiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9w" +
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQr" +
                "RENDQXVDZ0F3SUJBZ0lVR05YbWg3YnNJdDhUdk9JZndEZk91SnBaVTVJd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1USXhOakUwTVRneE1Gb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUE4" +
                "QWU5V1NMdkIvQnVIMEJabEJIbHVwUmRoZWV4WE5EYWVlRmhla3djcGZneVI2dzlTNHNUVFVncHVhMGFvK2ZHalQ1djVyaExV" +
                "dThLcnhocXg2SHVJakdidG5HelBqenNoRTk4VHJ3L0xFRnlERlRpZXNRYnRRZVNnTnVFNUdhOUZrbXlHT0xSY2xEeFpOVi9X" +
                "SnBzNjl4cmNzN091K2RuSnFhamNCYU0xS0paRExDZEdydzNWT2VjcUpkU0pnT1FCZXZvWStqQ3phbVJKa0pHVlZ4M0N3Q0pK" +
                "MzdDZHdOVFZPbm9FUmp6MHhmMWVNaFVpZGtndkUzMFVFZ1ZEdWlmZ05EMUNSREFKMmdxOGNpKzdQdGlKK0VNNE1uelhHeFh3" +
                "WDE0NzdPYUo4V2ZnS2gvQXpySHp2Q0FKZ3RweWdoQnN0b1FqcmZPdFRsNDQwRUtwaThSNFFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCU21zNVU1bndrTWZ6eFM1Z0xoWUV1VGdZN09E" +
                "VEFmQmdOVkhTTUVHREFXZ0JRbGh1VXlLc1Z0bXlXZ0g5TStxczNlZThUemFqQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFCNTdobE1RSzBvZ1RMQkdYV1M5TTFGb0V2Rk1uR0JnanN4TEkxZzN3MCs4OWREYXhqZlhVVmIwQVhyRjM4QmhJaGpD" +
                "UnJpUjM1aHJGai9wZHJQNEJ4TDZ2TnNxSFFZR3BTNEV0Q1hSK3gyamRydVVzNUpIYURzektBNHlJUDRIQktjUHZLQzUweVVr" +
                "Z3B6UlhjVk5NT2tTOXRYQ0VadDJHOUJkQ3M0Y2tnbmdJYmR6blhLL0NmdVBrdnh3RVRZWC9PbHQxRnMySE9Uc3VFUWpZR3Rz" +
                "YkZLL0xUdTkvQWdSSmZJU1BnRVR6MitWQWROUVcyUkx5UHNwdG5iVTN2ZTQ5blNIY3JRbWZ1M25DdmExcXErZ2ZSR2RBY3hl" +
                "TlR6bWZxSXZaN2Vjb0Z2QS9VOTB1eTNmR0ZLOGxEVUpKN3oyd1RMQzZBYUtadzYwQklIVXhJdkpDemo8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5EMEpRRUU1b1JXS1hmL2twTjVKU0UvT3grOXVoN29ZTXNFS2VJ" +
                "QWt5Q3BTbkFjNTBUY05UdXVWYlhCeHgxMVFDTWtOejZuVUpSa3BDS1dFZE1lWVlxN2pVSlFvSmQzN2xkMjVodGdTbk02TUZH" +
                "eDF6Qml5Y1IxNHkrM0Z3NUNJQzA2RWJ3cWFnYW85UnB0c1g2Y2pHUzhlTjZ0M3g5MlF4ZkZPVEhMZ3dTeFVqRzJLbVJHWHRV" +
                "a0pHaU10UUUvczRaVGp4dGlIeklmZGtvc1Y1VWR6clBEU2VBTmxDbXlDK01XZUZEUW5oNEdOK29hakRqYzFXbWxCRDYxSDFH" +
                "SHg0WXJ3MUR1RUJ1L3Q3MUFscjQzYWVNS0hCTVBHWHBlZkk2WkxUdmFlck9lK2dIU3I0aXUvSk5LSU1pOGwxYjlxZ0ljSFBX" +
                "TkMrK1FTb3JyNEFocW1LVGc9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
                "ZSB4bWxucz0iIj48d3NzZTpSZWZlcmVuY2UgVVJJPSIjU2VjdXJpdHlUb2tlbi0yMzhlNDM4Ny04YWM0LTQxMTAtOGQ5MS05" +
                "ODZhNjJiY2EwN2QiIFZhbHVlVHlwZT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAw" +
                "NDAxLXdzcy14NTA5LXRva2VuLXByb2ZpbGUtMS4wI1g1MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlPjwv" +
                "S2V5SW5mbz48L1NpZ25hdHVyZT48L3dzc2U6U2VjdXJpdHk+PC9zb2FwZW52OkhlYWRlcj48c29hcGVudjpCb2R5IHdzdTpJ" +
                "ZD0iQm9keS03M2UxN2RiOS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIiPjxlZXQ6T2Rwb3ZlZD48ZWV0OkhsYXZpY2th" +
                "IHV1aWRfenByYXZ5PSIzM2E0ZGUxOS0wMjg5LTQ3MzQtYTM4ZC1hYThmYzY5OGNjZTUiIGRhdF9wcmlqPSIyMDI2LTEyLTE2" +
                "VDE1OjE4OjA5KzAxOjAwIi8+PGVldDpQb3R2cnplbmkgcG9rPSJjMDUxNzhiNy02MDM5LTQ4OWUtYWQ1Zi05ODZhNjJiYzFi" +
                "OTEtZmYiIHRlc3Q9InRydWUiLz48L2VldDpPZHBvdmVkPjwvc29hcGVudjpCb2R5Pjwvc29hcGVudjpFbnZlbG9wZT4=",
        ),
        Vektor(
            nazev = "synt_self_signed_gfr",
            popis = "self-signed s O, IČ a OID GFŘ",
            kotvy = "TEST",
            pg = "NEOVEREN_VYDAVATEL",
            produkce = "NEOVEREN_VYDAVATEL",
            jdkPlatny = true,
            zdroj = null,
            b64 = "PD94bWwgdmVyc2lvbj0nMS4wJyBlbmNvZGluZz0nVVRGLTgnPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOmRzPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcj" +
                "IiB4bWxuczp3c3U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3Mtd3Nz" +
                "ZWN1cml0eS11dGlsaXR5LTEuMC54c2QiIHhtbG5zOndzc2U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0" +
                "LzAxL29hc2lzLTIwMDQwMS13c3Mtd3NzZWN1cml0eS1zZWNleHQtMS4wLnhzZCIgeG1sbnM6c29hcGVuYz0iaHR0cDovL3Nj" +
                "aGVtYXMueG1sc29hcC5vcmcvc29hcC9lbmNvZGluZy8iIHhtbG5zOnNvYXBlbnY9Imh0dHA6Ly9zY2hlbWFzLnhtbHNvYXAu" +
                "b3JnL3NvYXAvZW52ZWxvcGUvIiB4bWxuczpzb2FwPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VudmVsb3Bl" +
                "LyI+PHNvYXBlbnY6SGVhZGVyPjx3c3NlOlNlY3VyaXR5IHNvYXBlbnY6bXVzdFVuZGVyc3RhbmQ9IjEiPjx3c3NlOkJpbmFy" +
                "eVNlY3VyaXR5VG9rZW4gd3N1OklkPSJTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3" +
                "ZCIgRW5jb2RpbmdUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3Nz" +
                "LXNvYXAtbWVzc2FnZS1zZWN1cml0eS0xLjAjQmFzZTY0QmluYXJ5IiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9w" +
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUVM" +
                "akNDQXhhZ0F3SUJBZ0lVQ21BMm5sVkpzQmZ0eGpzZG41RHZEM2I2d3ZBd0RRWUpLb1pJaHZjTkFRRU5CUUF3Z1lJeEt6QXBC" +
                "Z05WQkFNTUlrNUZUMU5VVWtVZ0xTQndiR0Y1WjNKdmRXNWtJSEJ5YjNOMGNtVmthU0JGUlZReEN6QUpCZ05WQkFZVEFrTmFN" +
                "UzB3S3dZRFZRUUtEQ1JIWlc1bGNzT2hiRzdEclNCbWFXNWhic1NOYnNPdElNV1paV1JwZEdWc2MzUjJ3NjB4RnpBVkJnTlZC" +
                "R0VNRGs1VVVrTmFMVGN5TURnd01EUXpNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFz" +
                "SERwTmpWZEhaTWV2SmR0YnB5ZWJFTUNUYlZnbXJXL0dVSnlVcmQ1QlpmemxsNWdwUzNaVnhIQW1iS3djMGErZFZmL1djclNa" +
                "UDlOdG1nTWJCQnlsRmZna1dpSGJGc3B4L1Y0WmVNV216aHk3YUlWdE52Ukxmd3ZYTGF2ZFZyTHlGYjhpRUJwc3BIRGZGTmxF" +
                "WU9zSjRmK2xLa0VaNjdFRW94M3JFTVhJSWVSUU1Hd1k0SEx3bjBqTnlLNUs0NXhvZGMxeHUwOTdGQjJCeCtaNzZzV2FuNVFp" +
                "b21uYkRibjA4R1czZEFvUXVUYUpTbzc4Qm02YlF0UVhwZTFrREg2bnF0RVZnZ1dRRDIzQUxJY05HOGlVUmtsK1piYVd4Rndz" +
                "UUdjYjV3SXVMOXNUWVArZ2E5L0hKRWxyNDM1Z3dyOW5MTFdrazNPb0tmZW1hNG0yNDNqd3dJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCVFIxMTU5VmhMQnpEbTIwRnQwNFI0enlIWnY1" +
                "REFmQmdOVkhTTUVHREFXZ0JUUjExNTlWaExCekRtMjBGdDA0UjR6eUhadjVEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFDTVVxYW9oNDhzcXdCNVI1MWxGQ0hGZDc1L0pjQS9KSHMwU0tDc1BBaStHWmVBT3ZITXVObG5Fd3BxV3NnemxEeHZQ" +
                "Q0Y2VUxLeHV6OEczaTRrbHNCRXVONlFkN08xN0pONHUyUkpRaUZjcWlyS3lEdmxYUDNoOUhtbEwvUit5cmwxWWMvYUFzWUFF" +
                "cWM1Z05sdXhkYUdIWjR1YVo1K3BndlFOd1Rpd1g4NzhabjM5dThsVXY0OUx6Y2ZPdEJwdURlVzVpaCtNZzF2RUhIZUYrN1JS" +
                "MnlPWHBYUjN2Nm9GOEtSUktlZzVKRzc0bWNKWTN1Rk9OcDVrQUQ2SWQ3c1ZDN1B5ZGwyamtKeFNTclJnVlpTTVFQSXNLRFhX" +
                "N1o0SDErK2ZtL2FGaGtrNmQyWWUyRjMyMlR4QVZlbnEwRm1BQXBUNnN2NDlLQTRlOU5SWU1pd1hMeUc8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5UOWhvbDZlZTg0aVcvM3psTWFnTi80a2xERWVLSVFBOGtvQkk4" +
                "ZTVJaTRrdHM4c2grN0FLZ2RuZGV6djlnendoM2NNcWVXQ0FiT0ltNFhOcTEvZ3F3anBiQnloRVdKUU1QZlJzV0tSdFJCa2RM" +
                "dnlqZTlzQzgyNllHazNPdWFMVGswWmJEZFF3ekltZzZjK0lPQTh2L1hRZkI1WTc0NWhNNHFlVVFRV3l6QVVoRHREc1VQa0Mw" +
                "S1Z5YWozdnoxN3hPL3VPbi9ZcWJDSWZNZThKY1EyS2w2WjFBdTNMS2Jkb3VZZCtkb2c5WUtFV0pBN2pFeEZXK0tGRWU2L2gz" +
                "dU5qNEVYcHJRZFAxaDBKZmhRdTVFUVhobVZGMlIrVHZtM1dQN3crNHdWcG96bjVPVEp5MWZFR3RBcUlXWDZaaFc3Mngvenlp" +
                "cDZVMW1YUVkxNEpxQ3d0L1E9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
                "ZSB4bWxucz0iIj48d3NzZTpSZWZlcmVuY2UgVVJJPSIjU2VjdXJpdHlUb2tlbi0yMzhlNDM4Ny04YWM0LTQxMTAtOGQ5MS05" +
                "ODZhNjJiY2EwN2QiIFZhbHVlVHlwZT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAw" +
                "NDAxLXdzcy14NTA5LXRva2VuLXByb2ZpbGUtMS4wI1g1MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlPjwv" +
                "S2V5SW5mbz48L1NpZ25hdHVyZT48L3dzc2U6U2VjdXJpdHk+PC9zb2FwZW52OkhlYWRlcj48c29hcGVudjpCb2R5IHdzdTpJ" +
                "ZD0iQm9keS03M2UxN2RiOS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIiPjxlZXQ6T2Rwb3ZlZD48ZWV0OkhsYXZpY2th" +
                "IHV1aWRfenByYXZ5PSIzM2E0ZGUxOS0wMjg5LTQ3MzQtYTM4ZC1hYThmYzY5OGNjZTUiIGRhdF9wcmlqPSIyMDI2LTEyLTE2" +
                "VDE1OjE4OjA5KzAxOjAwIi8+PGVldDpQb3R2cnplbmkgcG9rPSJjMDUxNzhiNy02MDM5LTQ4OWUtYWQ1Zi05ODZhNjJiYzFi" +
                "OTEtZmYiIHRlc3Q9InRydWUiLz48L2VldDpPZHBvdmVkPjwvc29hcGVudjpCb2R5Pjwvc29hcGVudjpFbnZlbG9wZT4=",
        ),
        Vektor(
            nazev = "synt_jina_ca_stejne_jmeno",
            popis = "vydavatel se jménem a SKI kotvy, jiný klíč",
            kotvy = "TEST",
            pg = "NEOVEREN_VYDAVATEL",
            produkce = "NEOVEREN_VYDAVATEL",
            jdkPlatny = true,
            zdroj = null,
            b64 = "PD94bWwgdmVyc2lvbj0nMS4wJyBlbmNvZGluZz0nVVRGLTgnPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOmRzPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcj" +
                "IiB4bWxuczp3c3U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3Mtd3Nz" +
                "ZWN1cml0eS11dGlsaXR5LTEuMC54c2QiIHhtbG5zOndzc2U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0" +
                "LzAxL29hc2lzLTIwMDQwMS13c3Mtd3NzZWN1cml0eS1zZWNleHQtMS4wLnhzZCIgeG1sbnM6c29hcGVuYz0iaHR0cDovL3Nj" +
                "aGVtYXMueG1sc29hcC5vcmcvc29hcC9lbmNvZGluZy8iIHhtbG5zOnNvYXBlbnY9Imh0dHA6Ly9zY2hlbWFzLnhtbHNvYXAu" +
                "b3JnL3NvYXAvZW52ZWxvcGUvIiB4bWxuczpzb2FwPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VudmVsb3Bl" +
                "LyI+PHNvYXBlbnY6SGVhZGVyPjx3c3NlOlNlY3VyaXR5IHNvYXBlbnY6bXVzdFVuZGVyc3RhbmQ9IjEiPjx3c3NlOkJpbmFy" +
                "eVNlY3VyaXR5VG9rZW4gd3N1OklkPSJTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3" +
                "ZCIgRW5jb2RpbmdUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3Nz" +
                "LXNvYXAtbWVzc2FnZS1zZWN1cml0eS0xLjAjQmFzZTY0QmluYXJ5IiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9w" +
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQr" +
                "RENDQXVDZ0F3SUJBZ0lVRVF1Q0dJUVRmbmt4em83K0MyRERWYzZFNVVrd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFq" +
                "anlvcWxvU3RUY1A2dCszOE5OUisyaW5wOEdsQVlVUWYzMTZkUURpSEYwOWFyQkFEOEtDcHYrd1RCeFp1clVpZktCZEJYQ1lv" +
                "Nldoc25BQlJOMVRnY2NxY0RrRzM3Y2FKeGdZUGxXaGw0TTlQeEYxcmJwNTlSWGhDZmNmUFJ3b2hvSCt1Slg2aDB4ODJpNDBZ" +
                "RnBVcDU3amk4S0tXRlhtdlowc1poM0V2ZTlQWnI5ekM2Wk51VHZCblpISGhMeFd5TTJtRytGL2cyZE53Qjd3M0tCam5TbSt2" +
                "YStyQjNzYUN5OEEyK3hMd2prYnF3UkV5bTEvS3FDcmEvaUxaZk81QW4rSElvUnBtcmtPUEZSVmNMQXZLeFZldWQrQnR0UUJn" +
                "ekN1dkxYczFybGd6anBZd2hIZDdLOENtWDBuWkJMR3JrRVRFeTFQTDNoUjg5MWVSOWtCbFFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUVN3dkcvT21MRWtIbkJRR1VjS1pQQ3VabHFm" +
                "ekFmQmdOVkhTTUVHREFXZ0JRbGh1VXlLc1Z0bXlXZ0g5TStxczNlZThUemFqQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFCY0VNalhzY2xYQmR2cXlzVDVaQUdCNlpYUm1Xd28vRHFjN1RSRXg2RTcxVENZRG9XeUQxMmNCRytWN09KZzZ3WlJ3" +
                "VDU0VXhvVm05MW5kbWRTeEpGT0JmYmEzb0drRmc5Q2dOYytESjdJSWp5anRiRjU0dE9FR2J0WEk4NENpVDNLOU1uOU1KMFVq" +
                "b2toMGVMWE1IU2hiUVRGaCtLbWs3WlBYeFNocGIzUmZsT052cUhYS2FOOXo0ZHFLdkhNaVFQcnRpMXlPT1dHSnh3MjZPVldG" +
                "aHZwQTlPaXZodjFTT1NaNEhKREluUmkydHQvQUgwV2FhckZmelFXejRscDhVVUo1ajJTdWdxSktlTnpkaHpqM1p1RHZNaFdD" +
                "S1FBVnZtYUtXSVgxKzhtZnNKeEpiMjhQb1pMU1laZS8rTXFJWDF1MUk0eG9zd0l1SUtHY01keEt1L048L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5VZGVSbitQU21JZ1JPSHlrM2VNTi9LdHBhamFHQ2VCbWN6NHdq" +
                "cytJc3NWVGJaSVNKSGlCeXJ6Q2xMVDBQeXBia1JvTFZGbjNoam04V096Ni9NTEJSbUZXaHg5MUtHMmd6TTBjOVJzZlVXdmdT" +
                "dXVSOUFucEM1L1QrWTYrQ2U4QlZlcmlsL3llWUpOYVMycUYyUTlUUVAvM2hEdUZQbkExejArUDc1YkQ3Qk9zRWxuU0FKNUor" +
                "QnZWMEpQUHUyUmdtWnAyMzNObWUwa05qWGZMWGM3M04yVElMUjBuMUJ4UXNIVE9WWWxlNVRhcmVpS1BYdjlhZVFINnBKdHlO" +
                "REo4emw0TXQ1K3k4c29mNi93cWZCU1BpaXAzR2FQeHNjekZSMUs4QTU5eUFqbmM5aWt4Z0pTUnEycHgwMDA5b0VvWkFlMkJV" +
                "Uy9jNlB0REJtVFhJNEY4eEE9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
                "ZSB4bWxucz0iIj48d3NzZTpSZWZlcmVuY2UgVVJJPSIjU2VjdXJpdHlUb2tlbi0yMzhlNDM4Ny04YWM0LTQxMTAtOGQ5MS05" +
                "ODZhNjJiY2EwN2QiIFZhbHVlVHlwZT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAw" +
                "NDAxLXdzcy14NTA5LXRva2VuLXByb2ZpbGUtMS4wI1g1MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlPjwv" +
                "S2V5SW5mbz48L1NpZ25hdHVyZT48L3dzc2U6U2VjdXJpdHk+PC9zb2FwZW52OkhlYWRlcj48c29hcGVudjpCb2R5IHdzdTpJ" +
                "ZD0iQm9keS03M2UxN2RiOS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIiPjxlZXQ6T2Rwb3ZlZD48ZWV0OkhsYXZpY2th" +
                "IHV1aWRfenByYXZ5PSIzM2E0ZGUxOS0wMjg5LTQ3MzQtYTM4ZC1hYThmYzY5OGNjZTUiIGRhdF9wcmlqPSIyMDI2LTEyLTE2" +
                "VDE1OjE4OjA5KzAxOjAwIi8+PGVldDpQb3R2cnplbmkgcG9rPSJjMDUxNzhiNy02MDM5LTQ4OWUtYWQ1Zi05ODZhNjJiYzFi" +
                "OTEtZmYiIHRlc3Q9InRydWUiLz48L2VldDpPZHBvdmVkPjwvc29hcGVudjpCb2R5Pjwvc29hcGVudjpFbnZlbG9wZT4=",
        ),
        Vektor(
            nazev = "synt_cizi_vydavatel",
            popis = "vydavatel mimo kotvy",
            kotvy = "TEST",
            pg = "NEOVEREN_VYDAVATEL",
            produkce = "NEOVEREN_VYDAVATEL",
            jdkPlatny = true,
            zdroj = null,
            b64 = "PD94bWwgdmVyc2lvbj0nMS4wJyBlbmNvZGluZz0nVVRGLTgnPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOmRzPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcj" +
                "IiB4bWxuczp3c3U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3Mtd3Nz" +
                "ZWN1cml0eS11dGlsaXR5LTEuMC54c2QiIHhtbG5zOndzc2U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0" +
                "LzAxL29hc2lzLTIwMDQwMS13c3Mtd3NzZWN1cml0eS1zZWNleHQtMS4wLnhzZCIgeG1sbnM6c29hcGVuYz0iaHR0cDovL3Nj" +
                "aGVtYXMueG1sc29hcC5vcmcvc29hcC9lbmNvZGluZy8iIHhtbG5zOnNvYXBlbnY9Imh0dHA6Ly9zY2hlbWFzLnhtbHNvYXAu" +
                "b3JnL3NvYXAvZW52ZWxvcGUvIiB4bWxuczpzb2FwPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VudmVsb3Bl" +
                "LyI+PHNvYXBlbnY6SGVhZGVyPjx3c3NlOlNlY3VyaXR5IHNvYXBlbnY6bXVzdFVuZGVyc3RhbmQ9IjEiPjx3c3NlOkJpbmFy" +
                "eVNlY3VyaXR5VG9rZW4gd3N1OklkPSJTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3" +
                "ZCIgRW5jb2RpbmdUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3Nz" +
                "LXNvYXAtbWVzc2FnZS1zZWN1cml0eS0xLjAjQmFzZTY0QmluYXJ5IiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9w" +
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQ4" +
                "VENDQXRtZ0F3SUJBZ0lVSCtGV0ZTbnIzNWRsbEtpSEgzQXFuQUJYVktnd0RRWUpLb1pJaHZjTkFRRU5CUUF3UmpFVk1CTUdB" +
                "MVVFQXd3TVZFVlRWQ0JqYVhwcElFTkJNUXN3Q1FZRFZRUUdFd0pEV2pFZ01CNEdBMVVFQ2d3WFUxbE9WRVZVU1VOTFdTRGln" +
                "Sk1nYW1WdUlIUmxjM1F3SGhjTk1qWXdOakE0TVRReE9EQTVXaGNOTWpjd05qQTRNVFF4T0RBNVdqQ0JnakVyTUNrR0ExVUVB" +
                "d3dpVGtWUFUxUlNSU0F0SUhCc1lYbG5jbTkxYm1RZ2NISnZjM1J5WldScElFVkZWREVMTUFrR0ExVUVCaE1DUTFveExUQXJC" +
                "Z05WQkFvTUpFZGxibVZ5dzZGc2JzT3RJR1pwYm1GdXhJMXV3NjBneFpsbFpHbDBaV3h6ZEhiRHJURVhNQlVHQTFVRVlRd09U" +
                "bFJTUTFvdE56SXdPREF3TkRNd2dnRWlNQTBHQ1NxR1NJYjNEUUVCQVFVQUE0SUJEd0F3Z2dFS0FvSUJBUURWM0h4VTFTRWhL" +
                "MzFFSHNXZndkL0NqOC9uSjVuWFNVKzV4QXNlZnFjQ0YrM2xuUFgvcEVwblJPaFJ3cHZ2dDR4dkFsRjlyRWZzajI2bityRGtM" +
                "Sk9lekpjdVRpQjJKRDExWnVKU25GQmZENG45V1VQZVRuMUx3V256bmhDaEh3ZUhKWUxNRkpUWWRRdlpveUJaWnNXUDRqU09j" +
                "SlU0QlhBUWIzRTNULzBWTm5xaGdmdlB1SU5BenhNVmxMMHg2U0RrZ2o3YXBiTjV6NlY5L1FGWDBVUlpWMXpiVUlEWW5PVjh1" +
                "ZUVFdC9NY3NGZ2tPRm5CMGNybEdUdWx4ZUkrOGhKcFZQUTZZeEh2Z2tzL3k0cVBEdDNaZ1g5R1pJWThoQ2JKRExXcDFFUTNW" +
                "K01ER1M4UGpxR3FvR1NZWjlWclBjanZjRzZXNkFZb3EvaS9PSFd0b2FKZkFnTUJBQUdqZ1prd2daWXdEZ1lEVlIwUEFRSC9C" +
                "QVFEQWdYZ01Ba0dBMVVkRXdRQ01BQXdIUVlEVlIwT0JCWUVGTFN5NlNnRG5UWk5PMTZTMXRqQWpZYytnTHBnTUI4R0ExVWRJ" +
                "d1FZTUJhQUZDdjJhNUd2UmhSRlRvUGE1Qnc0MmRTcHo4ZjJNQjBHQTFVZEpRUVdNQlFHQ0NzR0FRVUZCd01FQmdnckJnRUZC" +
                "UWNEQWpBYUJnTlZIU0FFRXpBUk1BOEdEU3NHQVFRQmdiaElDZ0ZIQVFFd0RRWUpLb1pJaHZjTkFRRU5CUUFEZ2dFQkFEY3c2" +
                "NTM0YnhabkpsV1ZWQWY0OHhRTmJ4aDdBK3pGUDVpZndSV1JQMlZZekpIaGlPcEd1KzFQbVFqUUk3Q0xhZEIrRHBjd3VCWTVp" +
                "bHVBcEpacFZqbktLYVhxZCs5MUNpelRGakJBRnQxd3V3ZmlkdGdmYjFQU1VaS0dtQ0w2UW15Qi9GNXljYittRjZKcGgrY08v" +
                "M0pQcTBRVDE2QnNtaVIzOXlGZjhob0JBZUpEWnIwUWY1bUZ0a3dSbTV1eExYY1Y0bUJ2cXYwQVhSbzgzYkZrcU9tMnlrQmJ6" +
                "b2xaamJuOTNGTmxJL2FBQlBDa2pUOHhlWjNMOGtvYXdUOGhTTzNxY1dORXN0UkdNdGhNVThNS3c3N2w1RHFiWStYNmdkSjlT" +
                "RG9pcUxVRnBzOTJTZFQ0MS9YdGNTdWNHdDBpZ25nSTFRdDdxZGRNUGJGT0JwRGpBSFk9PC93c3NlOkJpbmFyeVNlY3VyaXR5" +
                "VG9rZW4+PFNpZ25hdHVyZSB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC8wOS94bWxkc2lnIyI+CjxTaWduZWRJbmZv" +
                "PgogIDxDYW5vbmljYWxpemF0aW9uTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhj" +
                "LWMxNG4jIi8+CiAgPFNpZ25hdHVyZU1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZHNp" +
                "Zy1tb3JlI3JzYS1zaGEyNTYiLz4KICA8UmVmZXJlbmNlIFVSST0iI0JvZHktNzNlMTdkYjktMDViNi00YjRkLThhMmMtOTg2" +
                "YTYyYmNkZWZiIj4KICAgIDxUcmFuc2Zvcm1zPgogICAgICA8VHJhbnNmb3JtIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5v" +
                "cmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgICA8L1RyYW5zZm9ybXM+CiAgICA8RGlnZXN0TWV0aG9kIEFsZ29yaXRo" +
                "bT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8wNC94bWxlbmMjc2hhMjU2Ii8+CiAgICA8RGlnZXN0VmFsdWU+Wk1vTnVtNFBB" +
                "dW1BWitoZkVqMUVjeE0xUEpMb2taejZFd002MnpHV1lpdz08L0RpZ2VzdFZhbHVlPgogIDwvUmVmZXJlbmNlPgo8L1NpZ25l" +
                "ZEluZm8+CiAgICA8U2lnbmF0dXJlVmFsdWU+YnFpTDNzTDh2U2NBb25Wc21zYjU3WFFMOTZTSXljbjduMzBSQ3NncEFmQVdh" +
                "Zlp3Vmw2QS9Ic0VZZDJFbmd5QkdHUnFyUVBKZDJPK2s5T2hDd09VMmtycEw2eWtDT01kOC9NOHFnYlNydnRLbVhmczlKVUpD" +
                "VUNtanJaaVdRUzEzdTlVdlduVnArb3l5S2d5LzFPUmJRbjA5NEJNRWtPbWR3Q0o0c0l0d0VNVm04bHloRm02c1FqYW9vSzVq" +
                "T09aSkhwZ296dmpRU3Y3dW9YdEhDRTVoWGY0cERSNGJCZEVENUJsR1VhUEIyUEJ3aFFFeHNmZFhhN3ZEWkdqM1VyVlZ2ZXV6" +
                "Z244V2dJMXVmazN5RUtHWHByOXI0TmxiV011UUZsWEJEeE12VElEVStaK20rVU55TjFvRmJnRDZDM25CV0h1dTRnYjczQ2FQ" +
                "LzJYdEc3UmJBPT08L1NpZ25hdHVyZVZhbHVlPjxLZXlJbmZvPjx3c3NlOlNlY3VyaXR5VG9rZW5SZWZlcmVuY2UgeG1sbnM9" +
                "IiI+PHdzc2U6UmVmZXJlbmNlIFVSST0iI1NlY3VyaXR5VG9rZW4tMjM4ZTQzODctOGFjNC00MTEwLThkOTEtOTg2YTYyYmNh" +
                "MDdkIiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3Mt" +
                "eDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiLz48L3dzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5jZT48L0tleUluZm8+" +
                "PC9TaWduYXR1cmU+PC93c3NlOlNlY3VyaXR5Pjwvc29hcGVudjpIZWFkZXI+PHNvYXBlbnY6Qm9keSB3c3U6SWQ9IkJvZHkt" +
                "NzNlMTdkYjktMDViNi00YjRkLThhMmMtOTg2YTYyYmNkZWZiIj48ZWV0Ok9kcG92ZWQ+PGVldDpIbGF2aWNrYSB1dWlkX3pw" +
                "cmF2eT0iMzNhNGRlMTktMDI4OS00NzM0LWEzOGQtYWE4ZmM2OThjY2U1IiBkYXRfcHJpaj0iMjAyNi0xMi0xNlQxNToxODow" +
                "OSswMTowMCIvPjxlZXQ6UG90dnJ6ZW5pIHBvaz0iYzA1MTc4YjctNjAzOS00ODllLWFkNWYtOTg2YTYyYmMxYjkxLWZmIiB0" +
                "ZXN0PSJ0cnVlIi8+PC9lZXQ6T2Rwb3ZlZD48L3NvYXBlbnY6Qm9keT48L3NvYXBlbnY6RW52ZWxvcGU+",
        ),
        Vektor(
            nazev = "synt_kotva_prosla",
            popis = "kotva neplatí k dat_prij",
            kotvy = "TEST",
            pg = "NEOVEREN_PLATNOST",
            produkce = "NEOVEREN_PLATNOST",
            jdkPlatny = true,
            zdroj = null,
            b64 = "PD94bWwgdmVyc2lvbj0nMS4wJyBlbmNvZGluZz0nVVRGLTgnPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOmRzPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcj" +
                "IiB4bWxuczp3c3U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3Mtd3Nz" +
                "ZWN1cml0eS11dGlsaXR5LTEuMC54c2QiIHhtbG5zOndzc2U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0" +
                "LzAxL29hc2lzLTIwMDQwMS13c3Mtd3NzZWN1cml0eS1zZWNleHQtMS4wLnhzZCIgeG1sbnM6c29hcGVuYz0iaHR0cDovL3Nj" +
                "aGVtYXMueG1sc29hcC5vcmcvc29hcC9lbmNvZGluZy8iIHhtbG5zOnNvYXBlbnY9Imh0dHA6Ly9zY2hlbWFzLnhtbHNvYXAu" +
                "b3JnL3NvYXAvZW52ZWxvcGUvIiB4bWxuczpzb2FwPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VudmVsb3Bl" +
                "LyI+PHNvYXBlbnY6SGVhZGVyPjx3c3NlOlNlY3VyaXR5IHNvYXBlbnY6bXVzdFVuZGVyc3RhbmQ9IjEiPjx3c3NlOkJpbmFy" +
                "eVNlY3VyaXR5VG9rZW4gd3N1OklkPSJTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3" +
                "ZCIgRW5jb2RpbmdUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3Nz" +
                "LXNvYXAtbWVzc2FnZS1zZWN1cml0eS0xLjAjQmFzZTY0QmluYXJ5IiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9w" +
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQ4" +
                "ekNDQXR1Z0F3SUJBZ0lVVzdZWGY3OGt0Zmw1Z25waWR2VGVrR08zWkdJd0RRWUpLb1pJaHZjTkFRRU5CUUF3U0RFWE1CVUdB" +
                "MVVFQXd3T1ZFVlRWQ0JEUVNCd2NtOXpiR0V4Q3pBSkJnTlZCQVlUQWtOYU1TQXdIZ1lEVlFRS0RCZFRXVTVVUlZSSlEwdFpJ" +
                "T0tBa3lCcVpXNGdkR1Z6ZERBZUZ3MHlOakEyTURneE5ERTRNRGxhRncweU56QTJNRGd4TkRFNE1EbGFNSUdDTVNzd0tRWURW" +
                "UVFERENKT1JVOVRWRkpGSUMwZ2NHeGhlV2R5YjNWdVpDQndjbTl6ZEhKbFpHa2dSVVZVTVFzd0NRWURWUVFHRXdKRFdqRXRN" +
                "Q3NHQTFVRUNnd2tSMlZ1WlhMRG9XeHV3NjBnWm1sdVlXN0VqVzdEclNERm1XVmthWFJsYkhOMGRzT3RNUmN3RlFZRFZRUmhE" +
                "QTVPVkZKRFdpMDNNakE0TURBME16Q0NBU0l3RFFZSktvWklodmNOQVFFQkJRQURnZ0VQQURDQ0FRb0NnZ0VCQU5aWkpjV1dD" +
                "THhtdFJRMnViUiszSnZQSTZuNmRWM3g3dTErRmlkSHN1TjQ1SUViS0crcnZST2N1VURzWjVQakxJVUpwcldXWXpnSmRXR2tv" +
                "WFRSZUZCTkxKTHIxaUkzRG9ZNlh2bkU0MXN4ekRTMXBPMmNPQlZ1RTY5cXZ1M0o2NFJRSk9CclkydEVFa3dzdHNQYXN1V1dM" +
                "bk10T1hiS3J6enBIS0VwZjdlYTdTV3ZXczg4akg1Y1JOUU9pWVdmYmpKWmVxZEhoeUx0OW9janZiWVVueUpaL0g1K1A2ei9Y" +
                "ZHJNeFN3M1gyOU01QVVuaURiRUdPTCt3RzczOWpWOVJRdHpyeVdQcjJZL3A0LzBxeDRqR09ZZ0NrU0I5Sm8raGZLeEtLeENh" +
                "ZDV4djM2UjRSSWF5MVl5N2htMjFpOFY2U1VyU1hPRERpZEw4R0lSekUvUVBVa0NBd0VBQWFPQm1UQ0JsakFPQmdOVkhROEJB" +
                "ZjhFQkFNQ0JlQXdDUVlEVlIwVEJBSXdBREFkQmdOVkhRNEVGZ1FVQW9IM3RMNkZlWDdET2V4ZTdPazNjclB0eTk0d0h3WURW" +
                "UjBqQkJnd0ZvQVVDRnpENVc0SzhFcUxNZlU5SE5KSjNXYjFUMWd3SFFZRFZSMGxCQll3RkFZSUt3WUJCUVVIQXdRR0NDc0dB" +
                "UVVGQndNQ01Cb0dBMVVkSUFRVE1CRXdEd1lOS3dZQkJBR0J1RWdLQVVjQkFUQU5CZ2txaGtpRzl3MEJBUTBGQUFPQ0FRRUFu" +
                "c21rRHlYNTNVbmgrU0RGUGVoeU9oQ0t6MDB4SWRxSWFUdG55bm9wS1dpNGt6SG14VEIvWkk4MTYyZ2ZpbnIrTU9UMHZFcjlW" +
                "RUN0cGErVDlKU0d1TW1xNGFia09TSWlvVlFzcWpvUTNiN2NtRDA0QUlJVUp0dFp2WVZDemZDY3V4a24xYXh4Z1R0Zi9ZSUhi" +
                "aWVQRS9UNm1md1lOZ21TWVZQNjlJUzFvMTV2NXpZYzFjcmliOWUrZ1ZnclpLMkhYZ3N1R1h6enR6dFdaM21WUkt4eXlld2pv" +
                "S1hHM2F0SXExOVlvMGFWcTdEaVhMazQ0T3lzWTYzcGdUNGE1WFdla0FlM1JSVy9DNEdWZkVQelhmRERTYjUxc3NSbURUNDB6" +
                "MERyRkxMRUpMQUVSTERGeW5NSkIwalcyTFlqYTdObkZPOGtvVHppaW9neHZzTFdwdElHMnc9PTwvd3NzZTpCaW5hcnlTZWN1" +
                "cml0eVRva2VuPjxTaWduYXR1cmUgeG1sbnM9Imh0dHA6Ly93d3cudzMub3JnLzIwMDAvMDkveG1sZHNpZyMiPgo8U2lnbmVk" +
                "SW5mbz4KICA8Q2Fub25pY2FsaXphdGlvbk1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1s" +
                "LWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1cmVNZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3ht" +
                "bGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+CiAgPFJlZmVyZW5jZSBVUkk9IiNCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJj" +
                "LTk4NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAgICAgPFRyYW5zZm9ybSBBbGdvcml0aG09Imh0dHA6Ly93d3cu" +
                "dzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAgPC9UcmFuc2Zvcm1zPgogICAgPERpZ2VzdE1ldGhvZCBBbGdv" +
                "cml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZW5jI3NoYTI1NiIvPgogICAgPERpZ2VzdFZhbHVlPlpNb051" +
                "bTRQQXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZaXc9PC9EaWdlc3RWYWx1ZT4KICA8L1JlZmVyZW5jZT4KPC9T" +
                "aWduZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPkoxVmIvczNlSXJySHNubDhQOS9WcXFpRWRUcThpWi8ycVludUIyaHFv" +
                "NWJKV01JZzRrZzFSQUp0MDRFWm1yTVliMWFvd1JTWk9IczRVRG9zUXBhT1hoRmZQNi9lbnpKV1Nuc2hwWFZaSGoycDhGem0x" +
                "aFFabUhlU3ovK0pqUVM2TUdWQWVsQ0c2RHNTZXRtdFBMdjZ5Rlo5VmJHdmRjR2MrMGt6MUI3bkNoNkoyL2V2S0gzQkNtQ0Q5" +
                "bDJ2S3o2VmNqaDdYYkMrZHRoekIrdDRMdW5tck1SUXcybWJuaG1sQ3BEcFQvUnlZQUxzaUduc0hoTll3OGpNVUMrOW4vdWFV" +
                "bmlJc0I5dUVmVGhPL3JvNGhSTCtHZUpyRXI4QmdEcHh1VFYrTm1kNFg1blFROTZzOVVyRzFucmU5UDFSYkNzUlptRmdHVWFE" +
                "S1JMS2dJbjI0WDQ0UT09PC9TaWduYXR1cmVWYWx1ZT48S2V5SW5mbz48d3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlIHht" +
                "bG5zPSIiPjx3c3NlOlJlZmVyZW5jZSBVUkk9IiNTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2" +
                "MmJjYTA3ZCIgVmFsdWVUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEt" +
                "d3NzLXg1MDktdG9rZW4tcHJvZmlsZS0xLjAjWDUwOXYzIi8+PC93c3NlOlNlY3VyaXR5VG9rZW5SZWZlcmVuY2U+PC9LZXlJ" +
                "bmZvPjwvU2lnbmF0dXJlPjwvd3NzZTpTZWN1cml0eT48L3NvYXBlbnY6SGVhZGVyPjxzb2FwZW52OkJvZHkgd3N1OklkPSJC" +
                "b2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJjLTk4NmE2MmJjZGVmYiI+PGVldDpPZHBvdmVkPjxlZXQ6SGxhdmlja2EgdXVp" +
                "ZF96cHJhdnk9IjMzYTRkZTE5LTAyODktNDczNC1hMzhkLWFhOGZjNjk4Y2NlNSIgZGF0X3ByaWo9IjIwMjYtMTItMTZUMTU6" +
                "MTg6MDkrMDE6MDAiLz48ZWV0OlBvdHZyemVuaSBwb2s9ImMwNTE3OGI3LTYwMzktNDg5ZS1hZDVmLTk4NmE2MmJjMWI5MS1m" +
                "ZiIgdGVzdD0idHJ1ZSIvPjwvZWV0Ok9kcG92ZWQ+PC9zb2FwZW52OkJvZHk+PC9zb2FwZW52OkVudmVsb3BlPg==",
        ),
        Vektor(
            nazev = "prof_digest_sha1",
            popis = "DigestMethod sha1 (DigestValue i podpis platné)",
            kotvy = "TEST",
            pg = "NEOVEREN_ALGORITMUS",
            produkce = "NEOVEREN_ALGORITMUS",
            jdkPlatny = false,
            zdroj = null,
            b64 = "PD94bWwgdmVyc2lvbj0nMS4wJyBlbmNvZGluZz0nVVRGLTgnPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOmRzPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcj" +
                "IiB4bWxuczp3c3U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3Mtd3Nz" +
                "ZWN1cml0eS11dGlsaXR5LTEuMC54c2QiIHhtbG5zOndzc2U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0" +
                "LzAxL29hc2lzLTIwMDQwMS13c3Mtd3NzZWN1cml0eS1zZWNleHQtMS4wLnhzZCIgeG1sbnM6c29hcGVuYz0iaHR0cDovL3Nj" +
                "aGVtYXMueG1sc29hcC5vcmcvc29hcC9lbmNvZGluZy8iIHhtbG5zOnNvYXBlbnY9Imh0dHA6Ly9zY2hlbWFzLnhtbHNvYXAu" +
                "b3JnL3NvYXAvZW52ZWxvcGUvIiB4bWxuczpzb2FwPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VudmVsb3Bl" +
                "LyI+PHNvYXBlbnY6SGVhZGVyPjx3c3NlOlNlY3VyaXR5IHNvYXBlbnY6bXVzdFVuZGVyc3RhbmQ9IjEiPjx3c3NlOkJpbmFy" +
                "eVNlY3VyaXR5VG9rZW4gd3N1OklkPSJTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3" +
                "ZCIgRW5jb2RpbmdUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3Nz" +
                "LXNvYXAtbWVzc2FnZS1zZWN1cml0eS0xLjAjQmFzZTY0QmluYXJ5IiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9w" +
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQr" +
                "RENDQXVDZ0F3SUJBZ0lVRi9XK0ZOc1o0TEVEMUN2WDluRkwvOEdKcUg4d0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUF0" +
                "cUNLakhEaXpBQ0lEUU13L1BuZ3pjeFl3K08xeWg4R1hrblByU2xsb1hlSWl4ZWV2R0pDWWMrdTN3cnBHYU1mV0wzZ0pjcEla" +
                "aTNaSGtMZWpmcUFQUlA5ZTBENmtIUURDeUMyK2prWUtJWUxvR1dFRm5vdWpBdys4MmtPSkIxSTMzK0p5eEZLNjAwVkdWeC8y" +
                "cm1QTDdZdGRlTlB5OGE2cVNlZk5XZlJiNk1oczlVT2N2WE05WGJZSmo0YWREblJGSU9uOEV0SjJGVElNdVVYVWVBLzZWenpx" +
                "K3h2MnhSdjh3ZnU0cFkvK0JLUklTdWNVN1BYTHhtQnEyVjJjZ2xMSXNINXBodEwyOG8vQUl6RlM2Tm8ySXdKYklYWEdxZU9P" +
                "UWpUZTNUVllYbDZmeFBaSWxqeFdJSk9KSktUVnZLdzRLR0RFYkUweWdYNm0xa0svYi9tQlFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUlYwN3BaZ0tMYlp6RnJpaHlQZHJwTlZxMDZQ" +
                "akFmQmdOVkhTTUVHREFXZ0JRbGh1VXlLc1Z0bXlXZ0g5TStxczNlZThUemFqQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFDQlVlYU9XT3B1MGxnQ2tsc21XTkkwNmdxRmxGLzJDQXIrakFZRjdvUytkM3lKVHpQaFZKaW90R2EzRjl2OWRpZTNo" +
                "NHNUbTRESXg5QjVMSGhHU1VWQ2phMEdZUlFKdXd3RENYb2JkOTlScXA1WkhKRW8wczNOckx3S3RkTXJPVW55V3VIZHI1WHJu" +
                "N3BONDhEUEZnY3RDMVJ6VTJPQVFMQ2txTThlbHVKT1RMV0k0Tjc2akFkb3VzU0ZKbVF2cGxhL1FjbzJvaWh2RlQ4RmlESFJv" +
                "T0JFdStmcEtIUzBMWDdWL2Uwemkwb3hIT3RsRUlrN29zcHQwVjFyMVVHTEJDajVYaXhHZStCRlg3YXdUMmFYQVBxR0xnUFg3" +
                "NWQxK1Q1RFpJTFNKb0kzV01oTDZCMjBpWTZYMDMyeXlRbGx0bUUydytKbHJUM2FVT2dJaW10TVR2cmU8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjc2hhMSIvPgogICAgPERpZ2VzdFZhbHVlPnNJ" +
                "djJoM3BpcDRuZW1NMkN0cFNJckZtMjVyRT08L0RpZ2VzdFZhbHVlPgogIDwvUmVmZXJlbmNlPgo8L1NpZ25lZEluZm8+CiAg" +
                "ICA8U2lnbmF0dXJlVmFsdWU+aSthd29HcXoza0FMdVBVcjJpNEU1RTROeWVuTWJvK2orMUcxNGlUWmdzM1BtOEFnYU10NnUz" +
                "bVVvZnMvVEovZlA4ZE94alpRYkludUVDZnpMUW91NmFXR3lzMHdXWjZjNEpJYjRRWUw0dHRqWGgyeTVjM3pDVFZyVnRNYUFZ" +
                "eE8vaDRJajVVTUlnZVhZZEtlOHM2L1c2a3Eyd0s3TDdJK2R2bUZ6ZTJaUnNkQVhsSzE2R2xSRG00MFdBWFNCL0pmMU1tU05o" +
                "ckQvUkJWQW5VSzNPWUdFQ09VbTNaRnl2UWhQYXh4OVVOdnB0SXhWaFNsenRXUTIrdEFUU1QyazhTYm9Hd1lWeTVGclFuMEdJ" +
                "ZDZobCtFcEpOcmx2SC9WMFd1VWZqVzVudCt1OUxTV3FlZmk3aXhwNHA0RGpYajV4azZPbVQ5clN2djZVcUNUNUQ4NW5qZndB" +
                "PT08L1NpZ25hdHVyZVZhbHVlPjxLZXlJbmZvPjx3c3NlOlNlY3VyaXR5VG9rZW5SZWZlcmVuY2UgeG1sbnM9IiI+PHdzc2U6" +
                "UmVmZXJlbmNlIFVSST0iI1NlY3VyaXR5VG9rZW4tMjM4ZTQzODctOGFjNC00MTEwLThkOTEtOTg2YTYyYmNhMDdkIiBWYWx1" +
                "ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tl" +
                "bi1wcm9maWxlLTEuMCNYNTA5djMiLz48L3dzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5jZT48L0tleUluZm8+PC9TaWduYXR1" +
                "cmU+PC93c3NlOlNlY3VyaXR5Pjwvc29hcGVudjpIZWFkZXI+PHNvYXBlbnY6Qm9keSB3c3U6SWQ9IkJvZHktNzNlMTdkYjkt" +
                "MDViNi00YjRkLThhMmMtOTg2YTYyYmNkZWZiIj48ZWV0Ok9kcG92ZWQ+PGVldDpIbGF2aWNrYSB1dWlkX3pwcmF2eT0iMzNh" +
                "NGRlMTktMDI4OS00NzM0LWEzOGQtYWE4ZmM2OThjY2U1IiBkYXRfcHJpaj0iMjAyNi0xMi0xNlQxNToxODowOSswMTowMCIv" +
                "PjxlZXQ6UG90dnJ6ZW5pIHBvaz0iYzA1MTc4YjctNjAzOS00ODllLWFkNWYtOTg2YTYyYmMxYjkxLWZmIiB0ZXN0PSJ0cnVl" +
                "Ii8+PC9lZXQ6T2Rwb3ZlZD48L3NvYXBlbnY6Qm9keT48L3NvYXBlbnY6RW52ZWxvcGU+",
        ),
        Vektor(
            nazev = "prof_rsa_sha1",
            popis = "SignatureMethod rsa-sha1 (podpis SHA-1 platný)",
            kotvy = "TEST",
            pg = "NEOVEREN_ALGORITMUS",
            produkce = "NEOVEREN_ALGORITMUS",
            jdkPlatny = false,
            zdroj = null,
            b64 = "PD94bWwgdmVyc2lvbj0nMS4wJyBlbmNvZGluZz0nVVRGLTgnPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOmRzPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcj" +
                "IiB4bWxuczp3c3U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3Mtd3Nz" +
                "ZWN1cml0eS11dGlsaXR5LTEuMC54c2QiIHhtbG5zOndzc2U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0" +
                "LzAxL29hc2lzLTIwMDQwMS13c3Mtd3NzZWN1cml0eS1zZWNleHQtMS4wLnhzZCIgeG1sbnM6c29hcGVuYz0iaHR0cDovL3Nj" +
                "aGVtYXMueG1sc29hcC5vcmcvc29hcC9lbmNvZGluZy8iIHhtbG5zOnNvYXBlbnY9Imh0dHA6Ly9zY2hlbWFzLnhtbHNvYXAu" +
                "b3JnL3NvYXAvZW52ZWxvcGUvIiB4bWxuczpzb2FwPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VudmVsb3Bl" +
                "LyI+PHNvYXBlbnY6SGVhZGVyPjx3c3NlOlNlY3VyaXR5IHNvYXBlbnY6bXVzdFVuZGVyc3RhbmQ9IjEiPjx3c3NlOkJpbmFy" +
                "eVNlY3VyaXR5VG9rZW4gd3N1OklkPSJTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3" +
                "ZCIgRW5jb2RpbmdUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3Nz" +
                "LXNvYXAtbWVzc2FnZS1zZWN1cml0eS0xLjAjQmFzZTY0QmluYXJ5IiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9w" +
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQr" +
                "RENDQXVDZ0F3SUJBZ0lVY0d2V0xVUVNoYTQ0TWJFaWJRcFAzcWNTVVRBd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFz" +
                "NUYzeWJ1eEY3TktCd2cyZUlyeU1MbWdkQ1hyWGdnMUtRakp6b2ZGNnNjZUNZZG9ZdVFoM2hhSTRjV0VUNk1IWFdxUkNDSWxt" +
                "OS9NWnU5YmtYNXFvTzlXZVdYd1U0Tk9KVTZqc05wZm5EQ3VyZ1RScHAzZitUUnJEblhhUFJCaG4zREY5UmpTL0FNckJLR3R5" +
                "WXMxM3ZzU3llLzNEbitkOEVIQnZEWGlVSXBueUlZY3pheUZUNWFERGNwTjNldFFjVEdBS0hSbC9vYnM0TVlaL2srT1B5MEEw" +
                "ZnJud25sV0dsd0t4dDV0YUltMUNRQlZ5MzJZMWZwRzk1a0VkeEQ2bGJzbi9Ib2lVclkvYThHVXBIenBDWkpkUy90UEJnNkt3" +
                "b0hkSlJSQnRWa2pISXlENmZJMzhOcW4wMy9HelNDNktSRVRtVjdKQitlSGhBWVRjSTFsandJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUkFxbGNqMFM2cDJyN3VxYy9HZnBXRUxNMDZE" +
                "REFmQmdOVkhTTUVHREFXZ0JRbGh1VXlLc1Z0bXlXZ0g5TStxczNlZThUemFqQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFBbzdHVlp3L2Via2NvbHNXQitCV2NwbmgzVFJ6VHFyVGNrQmE4ZjAvL3BCZngvTE40Y3cwK0FLN1MvY0c4aHhHOFgw" +
                "Y0FkUnZLZlVLb3lOa0xhK2IvVjJTRUdETFZESmR1L3p2N1psTWpQZmVPdUtXdDdmM241ZW1LWGZsYVp2WkxVT0xDNHdkWHVr" +
                "SzdkMjJoVDZ0VGpoendxQS9CYU9kUDFsWGdGbnh5K2hGa2RGUFdNZXJYcjAzejlkSE43U3djak5Qb2FBWFRoN2xRMnlOdDNJ" +
                "aklKajBiOGFVN0FTRUJldnlzZ3FNSndMaDkvWFh0UndDRVFIc08vaFUveFJpYjZWMEpEYUgyM2lodHN2bHJ6NTQxQjMzaWlO" +
                "ZnQ3NjlRK0p1aXZNSGlqbXloUjJ4aE9Vc2Y3bjVjME1rUDB1TzNWVkxpcVFEZmw5SnBWYUNYOHJ3UXA8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMC8w" +
                "OS94bWxkc2lnI3JzYS1zaGExIi8+CiAgPFJlZmVyZW5jZSBVUkk9IiNCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJjLTk4" +
                "NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAgICAgPFRyYW5zZm9ybSBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMu" +
                "b3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAgPC9UcmFuc2Zvcm1zPgogICAgPERpZ2VzdE1ldGhvZCBBbGdvcml0" +
                "aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZW5jI3NoYTI1NiIvPgogICAgPERpZ2VzdFZhbHVlPlpNb051bTRQ" +
                "QXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZaXc9PC9EaWdlc3RWYWx1ZT4KICA8L1JlZmVyZW5jZT4KPC9TaWdu" +
                "ZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPlZQK1hQazY4UEV4b0VKRVBtTU5TaXpVZFJZWkZ6TEdLMUM4MWxXNWN4dkdz" +
                "R0dpOWY2MWZjMzVpbEZwU0toc2YxY0FrZ0o3bVJZWmg0d01uSW1yMGk1bmpBdGo1dE9VbUtISHM0NHlkeFJjamJ6NU1jNUNG" +
                "SVZpY2RrWlJpSkVkUUdGWWUva0w2a25Xb1pZTWVQMmhBb090cVowTURITVhtWDNQYVpvUWtLeGZ3VjZ3QzRJWDl1RHYvNUZo" +
                "TkRQMDA3SHNPKzMyRXdOZWFsdU9uaFpHdDh5azl6ZDVjTWJZLzdtUWwrNkRuY2FWcmtOT2I0R1BoNEt0VFBkbGMvOGcxaktT" +
                "Z1JtL1pUOTV1eVBhd2svelZIWnJlUW1uaHpGTGsrK3BFb0JjM3hEbmtIdmJ1dTdzblNHQko1SDZTRUIzeEx0UE1zK1YxZnJO" +
                "RDJFbHhMbHNPUT09PC9TaWduYXR1cmVWYWx1ZT48S2V5SW5mbz48d3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlIHhtbG5z" +
                "PSIiPjx3c3NlOlJlZmVyZW5jZSBVUkk9IiNTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJj" +
                "YTA3ZCIgVmFsdWVUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3Nz" +
                "LXg1MDktdG9rZW4tcHJvZmlsZS0xLjAjWDUwOXYzIi8+PC93c3NlOlNlY3VyaXR5VG9rZW5SZWZlcmVuY2U+PC9LZXlJbmZv" +
                "PjwvU2lnbmF0dXJlPjwvd3NzZTpTZWN1cml0eT48L3NvYXBlbnY6SGVhZGVyPjxzb2FwZW52OkJvZHkgd3N1OklkPSJCb2R5" +
                "LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJjLTk4NmE2MmJjZGVmYiI+PGVldDpPZHBvdmVkPjxlZXQ6SGxhdmlja2EgdXVpZF96" +
                "cHJhdnk9IjMzYTRkZTE5LTAyODktNDczNC1hMzhkLWFhOGZjNjk4Y2NlNSIgZGF0X3ByaWo9IjIwMjYtMTItMTZUMTU6MTg6" +
                "MDkrMDE6MDAiLz48ZWV0OlBvdHZyemVuaSBwb2s9ImMwNTE3OGI3LTYwMzktNDg5ZS1hZDVmLTk4NmE2MmJjMWI5MS1mZiIg" +
                "dGVzdD0idHJ1ZSIvPjwvZWV0Ok9kcG92ZWQ+PC9zb2FwZW52OkJvZHk+PC9zb2FwZW52OkVudmVsb3BlPg==",
        ),
        Vektor(
            nazev = "prof_inclusive_ns",
            popis = "InclusiveNamespaces PrefixList=\"eet\" u CanonicalizationMethod",
            kotvy = "TEST",
            pg = "NEOVEREN_ALGORITMUS",
            produkce = "NEOVEREN_ALGORITMUS",
            jdkPlatny = true,
            zdroj = null,
            b64 = "PD94bWwgdmVyc2lvbj0nMS4wJyBlbmNvZGluZz0nVVRGLTgnPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOmRzPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcj" +
                "IiB4bWxuczp3c3U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3Mtd3Nz" +
                "ZWN1cml0eS11dGlsaXR5LTEuMC54c2QiIHhtbG5zOndzc2U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0" +
                "LzAxL29hc2lzLTIwMDQwMS13c3Mtd3NzZWN1cml0eS1zZWNleHQtMS4wLnhzZCIgeG1sbnM6c29hcGVuYz0iaHR0cDovL3Nj" +
                "aGVtYXMueG1sc29hcC5vcmcvc29hcC9lbmNvZGluZy8iIHhtbG5zOnNvYXBlbnY9Imh0dHA6Ly9zY2hlbWFzLnhtbHNvYXAu" +
                "b3JnL3NvYXAvZW52ZWxvcGUvIiB4bWxuczpzb2FwPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VudmVsb3Bl" +
                "LyI+PHNvYXBlbnY6SGVhZGVyPjx3c3NlOlNlY3VyaXR5IHNvYXBlbnY6bXVzdFVuZGVyc3RhbmQ9IjEiPjx3c3NlOkJpbmFy" +
                "eVNlY3VyaXR5VG9rZW4gd3N1OklkPSJTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3" +
                "ZCIgRW5jb2RpbmdUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3Nz" +
                "LXNvYXAtbWVzc2FnZS1zZWN1cml0eS0xLjAjQmFzZTY0QmluYXJ5IiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9w" +
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQr" +
                "RENDQXVDZ0F3SUJBZ0lVUFk3bSticVI0R0R3TFNuZkhCOTgxOVNsUnBjd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFw" +
                "b1ZndVBudGFuL3lnNWo5a29xMVpTQ1paaVJ2ZjhZQ3BaakpyMVdzOVF6THc1Yzh4akVzS0hLaWhDMmoxajhsMXpSV2NkNEV2" +
                "TnV6QVJHMVhDY2QvZkwwMCtmTDJpRG9KckduZkxIT2xVTDRHRm90cWlHbmRCVDNkTzFkelhwSjF2NzArMzRrYk5VRDI3NHFM" +
                "UTFmRnkvY2Jkc2ZvVHVXTU1IYWczSkF3eHBJM3lOMVRJT1NkVEhyWFFwMXlhSGRTcXFtWmhDRVFoS0RHK3JqSXFFd1I1NDhE" +
                "UlZTdGtkMENPMDhPdWc0N0lSVmgyb0pMd2NERjg4UWpqakVOTUJXQkhQRXBIYVJIMjlZbFZBYlN3SHVqaUtuMlk5bTA2ZzBM" +
                "djV6MjNsNmhvZmkyZTdxZWxkWFkwSVlueUlFdmd6NGpnNEVrREEwRXJRMHBhNGhPbnFIMlFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCU2xTalpCK1RmSW45ZHJwbGw4WHhXWjFNTzdz" +
                "akFmQmdOVkhTTUVHREFXZ0JRbGh1VXlLc1Z0bXlXZ0g5TStxczNlZThUemFqQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFBbXBqLyt0OHhvelZOWHNPZUxmSTU2RWdmVmpET3hEd3kzanZjV3hpcjJKdDV3d0hBbXplbjdqUXF6bjFFbm1xTjBr" +
                "aVUxemIwZmdYdWxoWTNFbVZaUjZnVjNUOGZKUE0yU1ZDbWJnNW8xY0dnendYd1RQYjBPQk1QN0FSalFQcTluc0JtMXdEczlp" +
                "OGZZaTNGeDN6NEdzYzlOb1k2c3N6angzeEhSbkpHMUZJV2I2K3dRRnlPMVY5aXUvNEtWeGV4c2VCRklCdzMvMmtMQThKYVIz" +
                "cmVsRXEwSVJhWU8ydC9QT0pydUxDNWNkVDI1eGZPQng4eEVtUE5iMlloOThxdnU4NlMvcElSL2xYVSswL2Z0VllFa2Q1UWVF" +
                "Qnh1aGxzaG1KWVVFU0tXZFNIVzhjdjQ3UmQxOG9VQUk2ZXE4UldLejQ2OVExSnhoTlI5WUNNbUg0OSs8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiPjxlYzpJbmNsdXNpdmVOYW1lc3BhY2VzIHhtbG5zOmVjPSJodHRwOi8vd3d3LnczLm9yZy8yMDAx" +
                "LzEwL3htbC1leGMtYzE0biMiIFByZWZpeExpc3Q9ImVldCIvPjwvQ2Fub25pY2FsaXphdGlvbk1ldGhvZD4KICA8U2lnbmF0" +
                "dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8wNC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIv" +
                "PgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRy" +
                "YW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMt" +
                "YzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9y" +
                "Zy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5aTW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxv" +
                "a1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1" +
                "cmVWYWx1ZT5uZ1FPalYvOWhmbHV5RTM1cjJwMTE0aW9uWFRFSlA4b1BnV2Y2a25jUzZocmQ0U0d3a0pJWTc1MG10V1NoY0p1" +
                "V3JBNXkwMlAxeHBrZ091N01pTTFEK2ZmZGJ2OHovRTFUc0JhS3d2UXNZbUYrTGZYWWliR3dKdTlNTDFTNFV0ZkJ3Q2VwOFVL" +
                "dkNRYk5UUWttSVBHdUdmUzZvSlprclJBaGR0K3AyNDJwd1doeWVVM1lqaDBwK2FCYlMranNiQUJpSmFkeHFiajNMbWpqdTB2" +
                "THppbzFXcTZOZzNPTUpxb3VxNEVPd2xPM3FnVFRzMUJuWUFHVXowbEhxV2ViQ2puc2d5RGU4b3l3cnlRUlhVQ3luUmVtM1E2" +
                "VytHU3FTZmU0TTRHWTY3QmpidWt6SzNyaC9PRDI3UHBXTWVEamVwRWpzakhrYVdlNWdZNXF6UkRIcXFHZEE9PTwvU2lnbmF0" +
                "dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5jZSB4bWxucz0iIj48d3NzZTpSZWZlcmVuY2Ug" +
                "VVJJPSIjU2VjdXJpdHlUb2tlbi0yMzhlNDM4Ny04YWM0LTQxMTAtOGQ5MS05ODZhNjJiY2EwN2QiIFZhbHVlVHlwZT0iaHR0" +
                "cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAwNDAxLXdzcy14NTA5LXRva2VuLXByb2ZpbGUt" +
                "MS4wI1g1MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlPjwvS2V5SW5mbz48L1NpZ25hdHVyZT48L3dzc2U6" +
                "U2VjdXJpdHk+PC9zb2FwZW52OkhlYWRlcj48c29hcGVudjpCb2R5IHdzdTpJZD0iQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPjxlZXQ6T2Rwb3ZlZD48ZWV0OkhsYXZpY2thIHV1aWRfenByYXZ5PSIzM2E0ZGUxOS0wMjg5" +
                "LTQ3MzQtYTM4ZC1hYThmYzY5OGNjZTUiIGRhdF9wcmlqPSIyMDI2LTEyLTE2VDE1OjE4OjA5KzAxOjAwIi8+PGVldDpQb3R2" +
                "cnplbmkgcG9rPSJjMDUxNzhiNy02MDM5LTQ4OWUtYWQ1Zi05ODZhNjJiYzFiOTEtZmYiIHRlc3Q9InRydWUiLz48L2VldDpP" +
                "ZHBvdmVkPjwvc29hcGVudjpCb2R5Pjwvc29hcGVudjpFbnZlbG9wZT4=",
        ),
        Vektor(
            nazev = "prof_dve_reference",
            popis = "druhá Reference na BinarySecurityToken",
            kotvy = "TEST",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
            jdkPlatny = true,
            zdroj = null,
            b64 = "PD94bWwgdmVyc2lvbj0nMS4wJyBlbmNvZGluZz0nVVRGLTgnPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOmRzPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcj" +
                "IiB4bWxuczp3c3U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3Mtd3Nz" +
                "ZWN1cml0eS11dGlsaXR5LTEuMC54c2QiIHhtbG5zOndzc2U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0" +
                "LzAxL29hc2lzLTIwMDQwMS13c3Mtd3NzZWN1cml0eS1zZWNleHQtMS4wLnhzZCIgeG1sbnM6c29hcGVuYz0iaHR0cDovL3Nj" +
                "aGVtYXMueG1sc29hcC5vcmcvc29hcC9lbmNvZGluZy8iIHhtbG5zOnNvYXBlbnY9Imh0dHA6Ly9zY2hlbWFzLnhtbHNvYXAu" +
                "b3JnL3NvYXAvZW52ZWxvcGUvIiB4bWxuczpzb2FwPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VudmVsb3Bl" +
                "LyI+PHNvYXBlbnY6SGVhZGVyPjx3c3NlOlNlY3VyaXR5IHNvYXBlbnY6bXVzdFVuZGVyc3RhbmQ9IjEiPjx3c3NlOkJpbmFy" +
                "eVNlY3VyaXR5VG9rZW4gd3N1OklkPSJTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3" +
                "ZCIgRW5jb2RpbmdUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3Nz" +
                "LXNvYXAtbWVzc2FnZS1zZWN1cml0eS0xLjAjQmFzZTY0QmluYXJ5IiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9w" +
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQr" +
                "RENDQXVDZ0F3SUJBZ0lVSlVOR3ZMQysyN3VPUHllMU5QeTIzSFNucllBd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFy" +
                "ODlDSjBYVFZRbDFmVlp3eDhGSzlxVE05R1J0TGJrSGlod1B6c0l4bUZuTHlpanVMWDlnQjlXbmt0STVGVEZmN3I4akY2ZG55" +
                "TCtxbFh5QW15R0xWVVJscXhlcFBKTVFlc0R2VjBNM0JxTENOTkxUcGV4MlpqbDZXZHhoUWo3Z0NnY2lIcjZCZUU2aDB2dXds" +
                "TWNibmJFT0phWjZVK2d2L3pyVm1SakpXRnJTNDlqVzJTSUM3K3JyV1JBYldyNnkrdC9nSzhyeUVKZHl0aFRuOUFtaWsrNXJP" +
                "K29xVzZTUUwvcEg2RU9kMWtDQlIvamdGbk4rRWdWM3hnY2lzcllVc0lKM0dDc01SRWZ0RVU0TDR1TWJ0eUFnME9JYmY5U2s0" +
                "VGExY0FUTHVlVEx2TkVNSms5OUFwMEU3anp4Vy9rMURIUGpsakFlcWthTElSa3hVNHF4V3dJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCVGhkWFV4M21BM3drR2QxeTBGeGM4alE1VTNy" +
                "ekFmQmdOVkhTTUVHREFXZ0JRbGh1VXlLc1Z0bXlXZ0g5TStxczNlZThUemFqQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFCTldOTVJUbGVqaVVPQ3RjUWZ4bEpTdWZES3podnVKdXNKNnh2eS83NjNHcWRVU1lPV0ZNeiswMUpHdWppeUh3dmZI" +
                "THF0WnRhQ2w3djBHbUd4TzFGYzdVbjgxeUFLREp3Q2Y1UzFvUXlldU8reWptU0NiZE1HNmdOR0Y1enVXVFR4MFlaRHVhdXRu" +
                "Q3dYbGgyV1ZhNXU5cUNtUWhZSnJMeTBmZDg1dGEvQ2VtaG42OGxlU1QwRmFIZ281Y2w2aVEzNlNOMDFhM0hCbE1xOVNtUmll" +
                "NmZnNUpGQ0pxL3crKzY4Z3Z0UUNJUTBlMUlXdzZTQ1JEaUxZUkJxc3piYmE2S2dzZGVGTEJ5VmlReUZ0bHJBSExpdFBRaEVr" +
                "aU9oNlcwMGRNWXhWS2FKT1g5RWtkb2ZibFVEY1p0QUc5Vm54SEFodXpFSEpJZmhXbDVyNHo0VG5XbVM8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjxSZWZlcmVuY2UgVVJJPSIjU2VjdXJpdHlUb2tlbi0yMzhlNDM4Ny04YWM0LTQxMTAtOGQ5MS05ODZhNjJiY2EwN2QiPgog" +
                "ICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEwL3ht" +
                "bC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3" +
                "LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT44R3VjMmNCd1NTNXdDaGh2VGgrRDZU" +
                "UWp2SWhtSFRjdkJDQjNBK1F2bWlVPTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+CjwvU2lnbmVkSW5mbz4KICAgIDxT" +
                "aWduYXR1cmVWYWx1ZT5WNC9BYWluSkh4a2ovSUFMYkw5OEdLY1pwVGp2eEhVWlFDc29TOG03ZHM1RThIZDdSTTF2VWRwMmtp" +
                "T2QrMFdQUFo4b0J4MXNzSHZwa1MrT1EvU1o1Y1hPQmZ0SStiSEVWTm5GZUYyZFo0bW9Mcy9ITExUcFFmTGhTUDRaVEhEc01u" +
                "dHg1OFk1UEhmMmM0eDAwd3FzczVETnczUmdqczk5VUNVd0xScGE3ZXhvL2tTVnNONVRYV2pJQVA4dHlEUktUNFhQSnkvVnJj" +
                "RU1UcTdxU1lvNWpaYXdXbnJFUzlDaXdqdXZQdjhEYUY5N1R5dWFDNndxc1NScXY5Zlk4WllGVkpCVDZaWVBUQlZvcGVxWXhO" +
                "ZnJEK28zNDBkMU9vaDB0d0tkU2NhMXRhWmpPeE9zcUZlb2daclRnaVJ3QVFhbHJucHlsRjRTVXNBUkM3S053M0FNSmc9PTwv" +
                "U2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5jZSB4bWxucz0iIj48d3NzZTpSZWZl" +
                "cmVuY2UgVVJJPSIjU2VjdXJpdHlUb2tlbi0yMzhlNDM4Ny04YWM0LTQxMTAtOGQ5MS05ODZhNjJiY2EwN2QiIFZhbHVlVHlw" +
                "ZT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAwNDAxLXdzcy14NTA5LXRva2VuLXBy" +
                "b2ZpbGUtMS4wI1g1MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlPjwvS2V5SW5mbz48L1NpZ25hdHVyZT48" +
                "L3dzc2U6U2VjdXJpdHk+PC9zb2FwZW52OkhlYWRlcj48c29hcGVudjpCb2R5IHdzdTpJZD0iQm9keS03M2UxN2RiOS0wNWI2" +
                "LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIiPjxlZXQ6T2Rwb3ZlZD48ZWV0OkhsYXZpY2thIHV1aWRfenByYXZ5PSIzM2E0ZGUx" +
                "OS0wMjg5LTQ3MzQtYTM4ZC1hYThmYzY5OGNjZTUiIGRhdF9wcmlqPSIyMDI2LTEyLTE2VDE1OjE4OjA5KzAxOjAwIi8+PGVl" +
                "dDpQb3R2cnplbmkgcG9rPSJjMDUxNzhiNy02MDM5LTQ4OWUtYWQ1Zi05ODZhNjJiYzFiOTEtZmYiIHRlc3Q9InRydWUiLz48" +
                "L2VldDpPZHBvdmVkPjwvc29hcGVudjpCb2R5Pjwvc29hcGVudjpFbnZlbG9wZT4=",
        ),
        Vektor(
            nazev = "prof_object",
            popis = "Object v Signature",
            kotvy = "TEST",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
            jdkPlatny = true,
            zdroj = null,
            b64 = "PD94bWwgdmVyc2lvbj0nMS4wJyBlbmNvZGluZz0nVVRGLTgnPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOmRzPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcj" +
                "IiB4bWxuczp3c3U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3Mtd3Nz" +
                "ZWN1cml0eS11dGlsaXR5LTEuMC54c2QiIHhtbG5zOndzc2U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0" +
                "LzAxL29hc2lzLTIwMDQwMS13c3Mtd3NzZWN1cml0eS1zZWNleHQtMS4wLnhzZCIgeG1sbnM6c29hcGVuYz0iaHR0cDovL3Nj" +
                "aGVtYXMueG1sc29hcC5vcmcvc29hcC9lbmNvZGluZy8iIHhtbG5zOnNvYXBlbnY9Imh0dHA6Ly9zY2hlbWFzLnhtbHNvYXAu" +
                "b3JnL3NvYXAvZW52ZWxvcGUvIiB4bWxuczpzb2FwPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VudmVsb3Bl" +
                "LyI+PHNvYXBlbnY6SGVhZGVyPjx3c3NlOlNlY3VyaXR5IHNvYXBlbnY6bXVzdFVuZGVyc3RhbmQ9IjEiPjx3c3NlOkJpbmFy" +
                "eVNlY3VyaXR5VG9rZW4gd3N1OklkPSJTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3" +
                "ZCIgRW5jb2RpbmdUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3Nz" +
                "LXNvYXAtbWVzc2FnZS1zZWN1cml0eS0xLjAjQmFzZTY0QmluYXJ5IiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9w" +
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQr" +
                "RENDQXVDZ0F3SUJBZ0lVZEpCUVRvcGdMNW51TU5wVG92ek5KRThmS1hVd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUF2" +
                "L2ZiTHVpVlZYZzhBWUlhdGQzL1pMWnU5bmIvN1B5aTBRR0MvZzNQQlZuVTJrU2hlcitXRGRIZXlrS2RPeWFpQ04vd3hzTitI" +
                "L2VFS0RMTU00WGNZMXo1RTI0elc3TS90VUNCTyt0QTRSd2pzVUtPZXJpSTQ3enhJWVVYbXZYNW04NFJvS05XbTkxdUJReVdJ" +
                "bkxhUm11aWJwQ3BQYWJmaGNmQTlGMHUxVzhvWlJsZGNlL2pDaUNBYU02blFkeTRVczZUYnhJZUxvdHVyRFI1NDVHN2xNYzly" +
                "SkZzWmRkZWhyak1ZV1NrMFF0c00yVUNRZHJiMWN5NjM2Rkd6L1kxQjI5K3pKcllKMzZOcFMwTkMwQkVrdm82SjExSGVSa3E3" +
                "TXB0ZFJLOW05T2ZWVlFwWVlHVzVXcWYwSy8rdHdKTW5kYUsrbkdqMU9Qa3pQaEJTN3pKVXdJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCVHJTSEFKTCtxT3BTTUM5dDhVOTFURWMvTUVZ" +
                "REFmQmdOVkhTTUVHREFXZ0JRbGh1VXlLc1Z0bXlXZ0g5TStxczNlZThUemFqQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFCclZHWjBYQlZiUVlPdFVQWGM0L250T0s3WFZCMHdWWFBQOTZSSVFBc01UbkNFdVRuVHp2UGxUajZWZFNDSWpCbU01" +
                "eXlEK21ZQmRpaUdyNnNKbGpaTDI5VFFSRmxvT0YrMVA1MVhPZVhtY1lpOEZOc1ZlRWhPeWRBcGRGMnQ0bDRRdnh4YXNaZ0JC" +
                "L2VNVHlwa3gxOEdJaXlzaFliSFdYSS9LRHJ1WTh3U3FtZklsSWk2MWpCaFcxSkpFNGlPQXZwVTNkSS9YZmRyd2krZDlreWc5" +
                "YzI2VFZxRUlwVzRacXJCdWF3eXhYRjF3RTV3aGlvNmkxdTZDdTlsajEvbmhWVXRNY3l3NFlCR1FSMWt6RDg5ZFgxRnk5cFVq" +
                "WEF1NlZCVTVFeU9EanpBblJpQU84cnVpZXBwbmUvREtWTnhFNTdrMlJsWkx2SVdZZml2ODVyS203ZFU8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5aNTE5ZUhPMFJzbTFKcW5sTktxcFJhTVJyN2loZXVKUDI5RkxW" +
                "VHU2YXlabXJ5OWtrU3RsSXlzTjNuM3JONDZVN1hmLzJmMzhxbVlPUjNhN1FWS0djaHR6aFJBZ2RGZkpkbkxaTytHOWtiM1BQ" +
                "SVJsL3lUUlhLZEhveVhMZEwyNDlQQVo2WTdMV0xSck5PckRlaFZFc3lXOXJ2aXE2R1FLcFNyejgzeWNEWlNIUmF3VW1yZU1h" +
                "emRUK3ZiRFpmcUlvdWdFalNENVEvSFRrQzlYaVRnNHp6M0JibGE1NjM1T0xINnhwdU5QWlNPS0ZzTjdjSTE2OFJBazN2YXBP" +
                "dHFQZDV1OGZRNnZiZGJCV1pGaE9EUnU4d01UK0dFSlY1Q3RBWFVQZ1l0amU4eS9kcVZNQWt2ZnBWU0N2S0w1dkNhdStLbmQr" +
                "dmFIajZlWUlJU2Nmam1Pdnc9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
                "ZSB4bWxucz0iIj48d3NzZTpSZWZlcmVuY2UgVVJJPSIjU2VjdXJpdHlUb2tlbi0yMzhlNDM4Ny04YWM0LTQxMTAtOGQ5MS05" +
                "ODZhNjJiY2EwN2QiIFZhbHVlVHlwZT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAw" +
                "NDAxLXdzcy14NTA5LXRva2VuLXByb2ZpbGUtMS4wI1g1MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlPjwv" +
                "S2V5SW5mbz48T2JqZWN0Png8L09iamVjdD48L1NpZ25hdHVyZT48L3dzc2U6U2VjdXJpdHk+PC9zb2FwZW52OkhlYWRlcj48" +
                "c29hcGVudjpCb2R5IHdzdTpJZD0iQm9keS03M2UxN2RiOS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIiPjxlZXQ6T2Rw" +
                "b3ZlZD48ZWV0OkhsYXZpY2thIHV1aWRfenByYXZ5PSIzM2E0ZGUxOS0wMjg5LTQ3MzQtYTM4ZC1hYThmYzY5OGNjZTUiIGRh" +
                "dF9wcmlqPSIyMDI2LTEyLTE2VDE1OjE4OjA5KzAxOjAwIi8+PGVldDpQb3R2cnplbmkgcG9rPSJjMDUxNzhiNy02MDM5LTQ4" +
                "OWUtYWQ1Zi05ODZhNjJiYzFiOTEtZmYiIHRlc3Q9InRydWUiLz48L2VldDpPZHBvdmVkPjwvc29hcGVudjpCb2R5Pjwvc29h" +
                "cGVudjpFbnZlbG9wZT4=",
        ),
        Vektor(
            nazev = "prof_x509data",
            popis = "KeyInfo s X509Data místo SecurityTokenReference",
            kotvy = "TEST",
            pg = "NEOVEREN_KLIC_INFO",
            produkce = "NEOVEREN_KLIC_INFO",
            jdkPlatny = true,
            zdroj = null,
            b64 = "PD94bWwgdmVyc2lvbj0nMS4wJyBlbmNvZGluZz0nVVRGLTgnPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOmRzPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcj" +
                "IiB4bWxuczp3c3U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3Mtd3Nz" +
                "ZWN1cml0eS11dGlsaXR5LTEuMC54c2QiIHhtbG5zOndzc2U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0" +
                "LzAxL29hc2lzLTIwMDQwMS13c3Mtd3NzZWN1cml0eS1zZWNleHQtMS4wLnhzZCIgeG1sbnM6c29hcGVuYz0iaHR0cDovL3Nj" +
                "aGVtYXMueG1sc29hcC5vcmcvc29hcC9lbmNvZGluZy8iIHhtbG5zOnNvYXBlbnY9Imh0dHA6Ly9zY2hlbWFzLnhtbHNvYXAu" +
                "b3JnL3NvYXAvZW52ZWxvcGUvIiB4bWxuczpzb2FwPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VudmVsb3Bl" +
                "LyI+PHNvYXBlbnY6SGVhZGVyPjx3c3NlOlNlY3VyaXR5IHNvYXBlbnY6bXVzdFVuZGVyc3RhbmQ9IjEiPjx3c3NlOkJpbmFy" +
                "eVNlY3VyaXR5VG9rZW4gd3N1OklkPSJTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3" +
                "ZCIgRW5jb2RpbmdUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3Nz" +
                "LXNvYXAtbWVzc2FnZS1zZWN1cml0eS0xLjAjQmFzZTY0QmluYXJ5IiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9w" +
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQr" +
                "RENDQXVDZ0F3SUJBZ0lVZHp0VUhOaDNZWGJFcXljVDk5dnAvZisyZEY4d0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFo" +
                "bGRxc2NhZFRlZ0RvNnY3ODRjQ0F3aEdsbFFzVnZXcE4rekFIaHhpT0R3ajFmRTFrRjgxb3pTTGUyVlNteTA4MFMzWllsUDV0" +
                "eEoxQlV3U0JrelZsd0g3ay9CN0lZdFFLdnFMZFpZQWwrWVE0aFlNVG4rK01kQkdaMkU4REJaWEh0Zkd5WXRFMWxjNHNJeVl2" +
                "ZzFuSmIxNUI0aTQ3U0JNRDhFTjEyV1VhWTNCY25pb0lRYXFGamRYNUJWanByTVRjWGtQZWJMQTZja0l0dW5wME5TcXBCYnlV" +
                "dzdxS2JMWDF4WEJzV09Jb0xidUR6MFFzWTY2SXk2ZGtHaUZWYnpVbVRVY0VoTlpVY3BSMjliQ3pMVDVtbElaaytOYXgzZ1FD" +
                "bElMdlpOQkJDY3FweXZYZHdTNmFZeWZpejJ4YUVPQ0hHUTJvODE4Q3VnaEtLQ213RzdCVVFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUUhJYlFZak9CWTcxRkpub1RTamFLK3E2NTdi" +
                "ekFmQmdOVkhTTUVHREFXZ0JRbGh1VXlLc1Z0bXlXZ0g5TStxczNlZThUemFqQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFCbHN0WE1kNE15TGcwOGNOaWdGcXF6R1lyR0tjNjBXbDN1R3VMZUhsVGNFcGhLTjZDSEdGNHdxN1F4ejNrdmU4b2Fm" +
                "NHJjS0h6aHFwbHRBQWJ1bi9VNzB0c0U0Q0R4Q0tBQVRXOElVNHNLajF4YWRkcXNXMDNWKzQ5Zk5WdmU1K0NaMnBxNklaNG5E" +
                "TjhZbU85bWtmRnNIU1lJaEpSczFHQlg1eWlLMFRRdkUzVjhkWHdDalYxZGhvb3F4aXNaNnhCT0R4c0ZaeE1HZVlmTGs5Sm44" +
                "UDB0Nk9lZ2NWSldlTVd3akJlL3NLTUoxVG8ycWVSelJwM1B2RlltVjQxSUhmSUVZNkRmc1R0L0RoTndDS3FrTGZCYWNXb2dm" +
                "NU9EcnJDSzZyNFVlTHRnODNEeGdvY3JvNUJ1YmllTUU3MDQ3elhSTlhVZmhTcUtXQnZXR3BYdlZENk88L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5WbWpFNis2TXo1YVdiWWZ5UGtZd2xQNURVUmlZOUJqZGtKK05v" +
                "Tm0zOE1kZjE3SHIyRldIVmdaUFlQamlxVDh0Y2dmK3M1TmttK2dGdDFNOFUraXFOTm91NzlsR1NCZnJGdHVKVm12NXp2eGpq" +
                "QXNxT3lUZkY1REFoWkdKcCtkeTBsQTZicWdCRWY3KzNSVVBzN3hGUU9OdThNbHZkZU14cXh4NDh1THVkS0ZhaUNiRFRsQjM2" +
                "MG5LNWxwRDBrN3Q4WUZvaFZvSEpEUDdzbFo5bDVMWlZ0WFdqdEx4MU5mQ2U0YWIwdlJGNEZQclg3TSs4WWI3YTYwSHkzUFB5" +
                "L1lUT1FRMzRQaDQ2UkFDUGE1VE96TEJjVnk3SmRPYzV0M1Joc28zalAxRjFYdzhPMlU0eFBCMVdKcFg1YTFXNWczOEtRNDhl" +
                "eWhNaUorOENUSU1mcmtidVE9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PFg1MDlEYXRhPjxYNTA5Q2VydGlmaWNhdGU+" +
                "TUlJRCtEQ0NBdUNnQXdJQkFnSVVkenRVSE5oM1lYYkVxeWNUOTl2cC9mKzJkRjh3RFFZSktvWklodmNOQVFFTkJRQXdUVEVj" +
                "TUJvR0ExVUVBd3dUVkVWVFZDQkpMa05CSUZCMVlteHBZeUJEUVRFTE1Ba0dBMVVFQmhNQ1Exb3hJREFlQmdOVkJBb01GMU5a" +
                "VGxSRlZFbERTMWtnNG9DVElHcGxiaUIwWlhOME1CNFhEVEkyTURZd09ERTBNVGd3T1ZvWERUSTNNRFl3T0RFME1UZ3dPVm93" +
                "Z1lJeEt6QXBCZ05WQkFNTUlrNUZUMU5VVWtVZ0xTQndiR0Y1WjNKdmRXNWtJSEJ5YjNOMGNtVmthU0JGUlZReEN6QUpCZ05W" +
                "QkFZVEFrTmFNUzB3S3dZRFZRUUtEQ1JIWlc1bGNzT2hiRzdEclNCbWFXNWhic1NOYnNPdElNV1paV1JwZEdWc2MzUjJ3NjB4" +
                "RnpBVkJnTlZCR0VNRGs1VVVrTmFMVGN5TURnd01EUXpNSUlCSWpBTkJna3Foa2lHOXcwQkFRRUZBQU9DQVE4QU1JSUJDZ0tD" +
                "QVFFQWhsZHFzY2FkVGVnRG82djc4NGNDQXdoR2xsUXNWdldwTit6QUhoeGlPRHdqMWZFMWtGODFvelNMZTJWU215MDgwUzNa" +
                "WWxQNXR4SjFCVXdTQmt6Vmx3SDdrL0I3SVl0UUt2cUxkWllBbCtZUTRoWU1UbisrTWRCR1oyRThEQlpYSHRmR3lZdEUxbGM0" +
                "c0l5WXZnMW5KYjE1QjRpNDdTQk1EOEVOMTJXVWFZM0JjbmlvSVFhcUZqZFg1QlZqcHJNVGNYa1BlYkxBNmNrSXR1bnAwTlNx" +
                "cEJieVV3N3FLYkxYMXhYQnNXT0lvTGJ1RHowUXNZNjZJeTZka0dpRlZielVtVFVjRWhOWlVjcFIyOWJDekxUNW1sSVprK05h" +
                "eDNnUUNsSUx2Wk5CQkNjcXB5dlhkd1M2YVl5Zml6MnhhRU9DSEdRMm84MThDdWdoS0tDbXdHN0JVUUlEQVFBQm80R1pNSUdX" +
                "TUE0R0ExVWREd0VCL3dRRUF3SUY0REFKQmdOVkhSTUVBakFBTUIwR0ExVWREZ1FXQkJRSEliUVlqT0JZNzFGSm5vVFNqYUsr" +
                "cTY1N2J6QWZCZ05WSFNNRUdEQVdnQlFsaHVVeUtzVnRteVdnSDlNK3FzM2VlOFR6YWpBZEJnTlZIU1VFRmpBVUJnZ3JCZ0VG" +
                "QlFjREJBWUlLd1lCQlFVSEF3SXdHZ1lEVlIwZ0JCTXdFVEFQQmcwckJnRUVBWUc0U0FvQlJ3RUJNQTBHQ1NxR1NJYjNEUUVC" +
                "RFFVQUE0SUJBUUJsc3RYTWQ0TXlMZzA4Y05pZ0ZxcXpHWXJHS2M2MFdsM3VHdUxlSGxUY0VwaEtONkNIR0Y0d3E3UXh6M2t2" +
                "ZThvYWY0cmNLSHpocXBsdEFBYnVuL1U3MHRzRTRDRHhDS0FBVFc4SVU0c0tqMXhhZGRxc1cwM1YrNDlmTlZ2ZTUrQ1oycHE2" +
                "SVo0bkROOFltTzlta2ZGc0hTWUloSlJzMUdCWDV5aUswVFF2RTNWOGRYd0NqVjFkaG9vcXhpc1o2eEJPRHhzRlp4TUdlWWZM" +
                "azlKbjhQMHQ2T2VnY1ZKV2VNV3dqQmUvc0tNSjFUbzJxZVJ6UnAzUHZGWW1WNDFJSGZJRVk2RGZzVHQvRGhOd0NLcWtMZkJh" +
                "Y1dvZ2Y1T0RyckNLNnI0VWVMdGc4M0R4Z29jcm81QnViaWVNRTcwNDd6WFJOWFVmaFNxS1dCdldHcFh2VkQ2TzwvWDUwOUNl" +
                "cnRpZmljYXRlPjwvWDUwOURhdGE+PC9LZXlJbmZvPjwvU2lnbmF0dXJlPjwvd3NzZTpTZWN1cml0eT48L3NvYXBlbnY6SGVh" +
                "ZGVyPjxzb2FwZW52OkJvZHkgd3N1OklkPSJCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJjLTk4NmE2MmJjZGVmYiI+PGVl" +
                "dDpPZHBvdmVkPjxlZXQ6SGxhdmlja2EgdXVpZF96cHJhdnk9IjMzYTRkZTE5LTAyODktNDczNC1hMzhkLWFhOGZjNjk4Y2Nl" +
                "NSIgZGF0X3ByaWo9IjIwMjYtMTItMTZUMTU6MTg6MDkrMDE6MDAiLz48ZWV0OlBvdHZyemVuaSBwb2s9ImMwNTE3OGI3LTYw" +
                "MzktNDg5ZS1hZDVmLTk4NmE2MmJjMWI5MS1mZiIgdGVzdD0idHJ1ZSIvPjwvZWV0Ok9kcG92ZWQ+PC9zb2FwZW52OkJvZHk+" +
                "PC9zb2FwZW52OkVudmVsb3BlPg==",
        ),
        Vektor(
            nazev = "xsw_body_v_headeru",
            popis = "podepsané Body v Header, podvržené Body v obálce",
            kotvy = "ICA",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
            jdkPlatny = true,
            zdroj = null,
            b64 = "PD94bWwgdmVyc2lvbj0iMS4wIiBlbmNvZGluZz0iVVRGLTgiPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOmRzPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcj" +
                "IiB4bWxuczp3c3U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3Mtd3Nz" +
                "ZWN1cml0eS11dGlsaXR5LTEuMC54c2QiIHhtbG5zOndzc2U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0" +
                "LzAxL29hc2lzLTIwMDQwMS13c3Mtd3NzZWN1cml0eS1zZWNleHQtMS4wLnhzZCIgeG1sbnM6c29hcGVuYz0iaHR0cDovL3Nj" +
                "aGVtYXMueG1sc29hcC5vcmcvc29hcC9lbmNvZGluZy8iIHhtbG5zOnNvYXBlbnY9Imh0dHA6Ly9zY2hlbWFzLnhtbHNvYXAu" +
                "b3JnL3NvYXAvZW52ZWxvcGUvIiB4bWxuczpzb2FwPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VudmVsb3Bl" +
                "LyI+PHNvYXBlbnY6SGVhZGVyPjx3c3NlOlNlY3VyaXR5IHNvYXBlbnY6bXVzdFVuZGVyc3RhbmQ9IjEiPjx3c3NlOkJpbmFy" +
                "eVNlY3VyaXR5VG9rZW4gd3N1OklkPSJTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3" +
                "ZCIgRW5jb2RpbmdUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3Nz" +
                "LXNvYXAtbWVzc2FnZS1zZWN1cml0eS0xLjAjQmFzZTY0QmluYXJ5IiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9w" +
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUhY" +
                "VENDQlVXZ0F3SUJBZ0lKQVFRcHduY0hBQmxPTUEwR0NTcUdTSWIzRFFFQkRRVUFNSG94SXpBaEJnTlZCQU1NR2trdVEwRWdV" +
                "SFZpYkdsaklFTkJMMUpUUVNBd05pOHlNREl5TVMwd0t3WURWUVFLRENSUWNuWnV3NjBnWTJWeWRHbG1hV3RoeEkxdXc2MGdZ" +
                "WFYwYjNKcGRHRXNJR0V1Y3k0eEZ6QVZCZ05WQkdFTURrNVVVa05hTFRJMk5ETTVNemsxTVFzd0NRWURWUVFHRXdKRFdqQWVG" +
                "dzB5TmpBMk1EZ3hOREEyTkRSYUZ3MHlOekEyTURneE5EQTJOREZhTUlHYU1Tc3dLUVlEVlFRRERDSk9SVTlUVkZKRklDMGdj" +
                "R3hoZVdkeWIzVnVaQ0J3Y205emRISmxaR2tnUlVWVU1Rc3dDUVlEVlFRR0V3SkRXakV0TUNzR0ExVUVDZ3drUjJWdVpYTERv" +
                "V3h1dzYwZ1ptbHVZVzdFalc3RHJTREZtV1ZrYVhSbGJITjBkc090TVJjd0ZRWURWUVJoREE1T1ZGSkRXaTAzTWpBNE1EQTBN" +
                "ekVXTUJRR0ExVUVCUk1OU1VOQklDMGdNVEkzTlRnMU16Q0NBaUl3RFFZSktvWklodmNOQVFFQkJRQURnZ0lQQURDQ0Fnb0Nn" +
                "Z0lCQU1pYkIrV05hcGM1dTRqWTh5Zzd6S2JKTThlbDdFUVBJbXFHQ1U1UTcrNzBMclJGTXpaTmNUcnpPRDI5Q0pCMmhRSDB3" +
                "V2FWMnNMTlc1T3FxT2d3K1hYcGxnNmJxdGRYMTJjMGtrL1Y4STdvNUhlN1djWGpyajNPcTJWdmViYTU3QjZmdmRyRWJ0Z1Y5" +
                "K1V1dDN3bnpQWjBwVTBzQTMzcU5CNXduTlljanl5eEpFZlVDNzNIdWFibjkyRFI1WmxGUnVJTEZiZTdoNDVCOGRONkg1UXB5" +
                "OS8yNENYY2lGb09mWlRoQkcyeVh5MlVxSHN4VVRaMXlvM1JYanh0K2JLbmEraGF1YVJkMXBtbHREbms4eXQ3bGY2Nkx5RS9O" +
                "MXVCUElIRTBodnZRSEE1S2VMbWVnRm9URzdGdFF0RFJLZHZSTERWRkloUG5PbjVVUGlKNUNucURpRUhkYUxMVzZ3dDF3bktn" +
                "UE1KQjZ2ZVArKzlRL0tFYjNod01XOCtLOXNYVFB4bHdVa0NnRHArN3c5NlE1NmE0eERwczQ3Y0NINkh5OC9mZzNrbkM5aWhS" +
                "YUlIUGlJUitJd2d3UHJucHVEdUxPSjZVamhjb1IxWmxFQnVMVzBHbU1ON0grZDlpa3JwWU4rQlFHUE9JbHlyQlNIeE9oSFNr" +
                "OGJVTUJvd2JMVUFYdG5Jb1FIcjlJcXFCQ3JWMFJFTVo4aHEzUGJoMDNwVGR1a2RCdkJFY3VEaVQ4Nml3TmpBZ2FyWnlqdlp6" +
                "cXZWL0V3NnVVRE4vM0ZWUlZTbTRwSytlRlprUjVqVTNrdUhmQUZ5ekdFMUtBUGVpMEpmTnBUd3dlZk42RHVPcVJuaHh0MkJ1" +
                "ZHlsR042YnFkWERjOCtPcThJUlBOMitWMFkvbVhPWU1sR2NLZHBWQWdNQkFBR2pnZ0hETUlJQnZ6QTJCZ05WSFJFRUx6QXRn" +
                "UkpsY0c5a2NHOXlZVUJtY3k1bmIzWXVZM3FnRndZS0t3WUJCQUdCdUVnRUJxQUpEQWN4TWpjMU9EVXpNQTRHQTFVZER3RUIv" +
                "d1FFQXdJRjREQkZCZ05WSFNBRVBqQThNREFHRFNzR0FRUUJnYmhJQ2dGSEFRRXdIekFkQmdnckJnRUZCUWNDQVJZUmFIUjBj" +
                "RG92TDNkM2R5NXBZMkV1WTNvd0NBWUdCQUNQZWdFQk1GOEdBMVVkSHdSWU1GWXdLYUFub0NXR0kyaDBkSEE2THk5elkzSnNa" +
                "SEF4TG1sallTNWplaTl3WTJFeU1sOXljMkV1WTNKc01DbWdKNkFsaGlOb2RIUndPaTh2YzJOeWJHUndNaTVwWTJFdVkzb3Zj" +
                "R05oTWpKZmNuTmhMbU55YkRCakJnZ3JCZ0VGQlFjQkFRUlhNRlV3S1FZSUt3WUJCUVVITUFLR0hXaDBkSEE2THk5ekxtbGpZ" +
                "UzVqZWk5d1kyRXlNbDl5YzJFdVkyVnlNQ2dHQ0NzR0FRVUZCekFCaGh4b2RIUndPaTh2YjJOemNDNXBZMkV1WTNvdmNHTmhN" +
                "akpmY25OaE1Ba0dBMVVkRXdRQ01BQXdId1lEVlIwakJCZ3dGb0FVWDBydFZRUnZxUVJ2a0JEVHFzNFJQYWw1V2dvd0hRWURW" +
                "UjBPQkJZRUZGd2RBaXFTakpwd0pONTZYaDZHNWJpd25udUpNQjBHQTFVZEpRUVdNQlFHQ0NzR0FRVUZCd01FQmdnckJnRUZC" +
                "UWNEQWpBTkJna3Foa2lHOXcwQkFRMEZBQU9DQWdFQWZreDdHdW9HMWR5SVFMWWNqekJBMDNzbU9nWG0xV1NkZWs5aWUrVE5F" +
                "VVV3SEREUlIrT2NpUm55dmFQWkdlYUtCUFRVek8rOFRaMi9tVG9YT1Vod3NHakpJVzlVUmQ0QlFSS2dZVlFMRGxXNjNOdjJI" +
                "WVZJQ0VadFpLMlloclorcFJlemtXRGMrdC9BZTNYOSt2emQ5SHJMYXREbGUrWE1tM1Z1alZvUkFUYkNZKzZ1RTlOTko2MjMx" +
                "RmR2SnNyV2M3SnRmM1gxOUU1WFJuanc4Wmp1VEIyNm9lZ3FNcHN3U0ZRSG14MGVqQXBsOTU1aCtiK1NmcklDM042U1BXNGJY" +
                "TmhOZlo0Z2s5dXJrMDRXUVBHYlVXU3Vza2E2WDh6VHVVcDY2T3lCbkxYTGtWc2VNODVxcWgxb3RNVWV4UzdEQ3k4MzRpbTEr" +
                "NEVIejAwcERXcmdoZ0U5VUJ6aFhGRDQzeUI0RlFRSUFKZlJNWVY5NXFXeGt4cmQxaGNWSFlpVnFvQklIM2piT1JQL2Fxd3U4" +
                "Wjh6UEhvUDF0c0lNd2lYMElMd3UwTXh5OElJOURwYkczYmRvZ2l5K0tNeXZmZEMxeEJDTHpDdDhlNDkzUCtiTWR4UWRjOXQ3" +
                "WFpsQmFLQVdPK0gzeUgvZ1RWdURPQzlRbE02WDU4NmxlNzlKM1VDQUFUNWlhZ0FXSnlVQm5oMDBWYnRISGtMQlM4YkJZdy84" +
                "eEFQWHpjY2R3N25PT2s0bXlGUHNicTZRbzI2SjlHcUFaUCtKdTRNYWhid2xOTGJBTy9JRjNCbUoxc0NKQVlVVG1WaFpNQzNX" +
                "U2JBR3RrS3MzbURYcGY0MThFbTRmQmFZVEJmS051YXdQUk9tRDcrL3VNSUE4OEVDODhmMHRtSGVDcnZncFB1eHM0PTwvd3Nz" +
                "ZTpCaW5hcnlTZWN1cml0eVRva2VuPjxTaWduYXR1cmUgeG1sbnM9Imh0dHA6Ly93d3cudzMub3JnLzIwMDAvMDkveG1sZHNp" +
                "ZyMiPgo8U2lnbmVkSW5mbz4KICA8Q2Fub25pY2FsaXphdGlvbk1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3Jn" +
                "LzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1cmVNZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9y" +
                "Zy8yMDAxLzA0L3htbGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+CiAgPFJlZmVyZW5jZSBVUkk9IiNCb2R5LTczZTE3ZGI5LTA1" +
                "YjYtNGI0ZC04YTJjLTk4NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAgICAgPFRyYW5zZm9ybSBBbGdvcml0aG09" +
                "Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAgPC9UcmFuc2Zvcm1zPgogICAgPERpZ2Vz" +
                "dE1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZW5jI3NoYTI1NiIvPgogICAgPERpZ2Vz" +
                "dFZhbHVlPlpNb051bTRQQXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZaXc9PC9EaWdlc3RWYWx1ZT4KICA8L1Jl" +
                "ZmVyZW5jZT4KPC9TaWduZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPlN3MEtTZnlLc25HYkVxdUlHNGxvdk5UZ1JBdHN2" +
                "SEMxcWRFSWNjdzhPbHBSQjMveHRIQ3pMbGVjQkZxNy9tVGFwKzdQMnJzWUJ4R0FQUUZyancvWWVQUFpBODNVbWRCWGtFNGh3" +
                "dnEwRG5Ca0pEMnVFRnJOeGVrQitodXV6aG4rbldpeU9LTTFiREN5OVBlbjZqMGF3eldLbzQyNUVkQjBSRFdLZ2JrYlQ0eHRW" +
                "amJIZWFiOWRTdHluVGM4VWVXQ1NTY2JPWThrd1Fzc005U1gvNWN3QWRUSkZNMTBFRGVRd2kvT3NSaG1iUXVXTkplUUhPd0R4" +
                "THZrMjZGV2NMOXlONzBhVDNrbTZHSmw2Ymk1VmpaQysxbmFqSFpId21CQ1l6UFhxQ2pwdFIyVFFzdnNzYk8wdjRNTHE0cDJh" +
                "NEVrTlhqL3FCRVk2blgvQ3VrUEltWXRlRG9hRE1LRHJ0YjhhRW9hQ2JUOVZSQlBRbVZRU09YeUhiQ1ZadFZURlBiU1dLenFG" +
                "STRja0d3aFpKYXNDQ2FkQzRiWE5yQ21zaUpkRTMvZ3krVlcwdE9hRmhrUkV6Uy9pVkRoNXIydmJITVk3Tnp3M0FaUFFnQmlM" +
                "bGwwZDlzd2c5Um9RL2RGMTRvUi9aOG1na1RlWVJpeno3b1hGYStTOXRPdkZnNmtrZWxOVklWSUtkbW1UNWZQSk02djZIOGpO" +
                "bUhOU1lvVFNaNkExSC9VQTg0MTF5QldoT1RHRDZ6Q1MyTTVMYnJ3bE5tOVVWOGd0amZ1YXV3UEJQNlZ3clN1N2NZekc2ZFZ3" +
                "cVJOSU8wdHVZcVcyMTdVRzkxS0hNejA2OTNuVVozMi9rajRZUXdFd0lkT282eTE1NWZYOUZueS9POGU0NHRsc3o4dmh3R3lM" +
                "MVVMTnQ4PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5jZSB4bWxucz0iIj48" +
                "d3NzZTpSZWZlcmVuY2UgVVJJPSIjU2VjdXJpdHlUb2tlbi0yMzhlNDM4Ny04YWM0LTQxMTAtOGQ5MS05ODZhNjJiY2EwN2Qi" +
                "IFZhbHVlVHlwZT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAwNDAxLXdzcy14NTA5" +
                "LXRva2VuLXByb2ZpbGUtMS4wI1g1MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlPjwvS2V5SW5mbz48L1Np" +
                "Z25hdHVyZT48L3dzc2U6U2VjdXJpdHk+PHNvYXBlbnY6Qm9keSB3c3U6SWQ9IkJvZHktNzNlMTdkYjktMDViNi00YjRkLThh" +
                "MmMtOTg2YTYyYmNkZWZiIj48ZWV0Ok9kcG92ZWQ+PGVldDpIbGF2aWNrYSB1dWlkX3pwcmF2eT0iMzNhNGRlMTktMDI4OS00" +
                "NzM0LWEzOGQtYWE4ZmM2OThjY2U1IiBkYXRfcHJpaj0iMjAyNi0xMi0xNlQxNToxODowOSswMTowMCIvPjxlZXQ6UG90dnJ6" +
                "ZW5pIHBvaz0iYzA1MTc4YjctNjAzOS00ODllLWFkNWYtOTg2YTYyYmMxYjkxLWZmIiB0ZXN0PSJ0cnVlIi8+PC9lZXQ6T2Rw" +
                "b3ZlZD48L3NvYXBlbnY6Qm9keT48L3NvYXBlbnY6SGVhZGVyPjxzb2FwZW52OkJvZHk+PGVldDpPZHBvdmVkPjxlZXQ6SGxh" +
                "dmlja2EgdXVpZF96cHJhdnk9IjMzYTRkZTE5LTAyODktNDczNC1hMzhkLWFhOGZjNjk4Y2NlNSIgZGF0X3ByaWo9IjIwMjYt" +
                "MTItMTZUMTU6MTg6MDkrMDE6MDAiLz48ZWV0OlBvdHZyemVuaSBwb2s9ImQwNTE3OGI3LTYwMzktNDg5ZS1hZDVmLTk4NmE2" +
                "MmJjMWI5MS1mZiIgdGVzdD0idHJ1ZSIvPjwvZWV0Ok9kcG92ZWQ+PC9zb2FwZW52OkJvZHk+PC9zb2FwZW52OkVudmVsb3Bl" +
                "Pg==",
        ),
        Vektor(
            nazev = "xsw_druhe_body",
            popis = "podvržené Body před podepsaným",
            kotvy = "ICA",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
            jdkPlatny = true,
            zdroj = null,
            b64 = "PD94bWwgdmVyc2lvbj0iMS4wIiBlbmNvZGluZz0iVVRGLTgiPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOmRzPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcj" +
                "IiB4bWxuczp3c3U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3Mtd3Nz" +
                "ZWN1cml0eS11dGlsaXR5LTEuMC54c2QiIHhtbG5zOndzc2U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0" +
                "LzAxL29hc2lzLTIwMDQwMS13c3Mtd3NzZWN1cml0eS1zZWNleHQtMS4wLnhzZCIgeG1sbnM6c29hcGVuYz0iaHR0cDovL3Nj" +
                "aGVtYXMueG1sc29hcC5vcmcvc29hcC9lbmNvZGluZy8iIHhtbG5zOnNvYXBlbnY9Imh0dHA6Ly9zY2hlbWFzLnhtbHNvYXAu" +
                "b3JnL3NvYXAvZW52ZWxvcGUvIiB4bWxuczpzb2FwPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VudmVsb3Bl" +
                "LyI+PHNvYXBlbnY6SGVhZGVyPjx3c3NlOlNlY3VyaXR5IHNvYXBlbnY6bXVzdFVuZGVyc3RhbmQ9IjEiPjx3c3NlOkJpbmFy" +
                "eVNlY3VyaXR5VG9rZW4gd3N1OklkPSJTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3" +
                "ZCIgRW5jb2RpbmdUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3Nz" +
                "LXNvYXAtbWVzc2FnZS1zZWN1cml0eS0xLjAjQmFzZTY0QmluYXJ5IiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9w" +
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUhY" +
                "VENDQlVXZ0F3SUJBZ0lKQVFRcHduY0hBQmxPTUEwR0NTcUdTSWIzRFFFQkRRVUFNSG94SXpBaEJnTlZCQU1NR2trdVEwRWdV" +
                "SFZpYkdsaklFTkJMMUpUUVNBd05pOHlNREl5TVMwd0t3WURWUVFLRENSUWNuWnV3NjBnWTJWeWRHbG1hV3RoeEkxdXc2MGdZ" +
                "WFYwYjNKcGRHRXNJR0V1Y3k0eEZ6QVZCZ05WQkdFTURrNVVVa05hTFRJMk5ETTVNemsxTVFzd0NRWURWUVFHRXdKRFdqQWVG" +
                "dzB5TmpBMk1EZ3hOREEyTkRSYUZ3MHlOekEyTURneE5EQTJOREZhTUlHYU1Tc3dLUVlEVlFRRERDSk9SVTlUVkZKRklDMGdj" +
                "R3hoZVdkeWIzVnVaQ0J3Y205emRISmxaR2tnUlVWVU1Rc3dDUVlEVlFRR0V3SkRXakV0TUNzR0ExVUVDZ3drUjJWdVpYTERv" +
                "V3h1dzYwZ1ptbHVZVzdFalc3RHJTREZtV1ZrYVhSbGJITjBkc090TVJjd0ZRWURWUVJoREE1T1ZGSkRXaTAzTWpBNE1EQTBN" +
                "ekVXTUJRR0ExVUVCUk1OU1VOQklDMGdNVEkzTlRnMU16Q0NBaUl3RFFZSktvWklodmNOQVFFQkJRQURnZ0lQQURDQ0Fnb0Nn" +
                "Z0lCQU1pYkIrV05hcGM1dTRqWTh5Zzd6S2JKTThlbDdFUVBJbXFHQ1U1UTcrNzBMclJGTXpaTmNUcnpPRDI5Q0pCMmhRSDB3" +
                "V2FWMnNMTlc1T3FxT2d3K1hYcGxnNmJxdGRYMTJjMGtrL1Y4STdvNUhlN1djWGpyajNPcTJWdmViYTU3QjZmdmRyRWJ0Z1Y5" +
                "K1V1dDN3bnpQWjBwVTBzQTMzcU5CNXduTlljanl5eEpFZlVDNzNIdWFibjkyRFI1WmxGUnVJTEZiZTdoNDVCOGRONkg1UXB5" +
                "OS8yNENYY2lGb09mWlRoQkcyeVh5MlVxSHN4VVRaMXlvM1JYanh0K2JLbmEraGF1YVJkMXBtbHREbms4eXQ3bGY2Nkx5RS9O" +
                "MXVCUElIRTBodnZRSEE1S2VMbWVnRm9URzdGdFF0RFJLZHZSTERWRkloUG5PbjVVUGlKNUNucURpRUhkYUxMVzZ3dDF3bktn" +
                "UE1KQjZ2ZVArKzlRL0tFYjNod01XOCtLOXNYVFB4bHdVa0NnRHArN3c5NlE1NmE0eERwczQ3Y0NINkh5OC9mZzNrbkM5aWhS" +
                "YUlIUGlJUitJd2d3UHJucHVEdUxPSjZVamhjb1IxWmxFQnVMVzBHbU1ON0grZDlpa3JwWU4rQlFHUE9JbHlyQlNIeE9oSFNr" +
                "OGJVTUJvd2JMVUFYdG5Jb1FIcjlJcXFCQ3JWMFJFTVo4aHEzUGJoMDNwVGR1a2RCdkJFY3VEaVQ4Nml3TmpBZ2FyWnlqdlp6" +
                "cXZWL0V3NnVVRE4vM0ZWUlZTbTRwSytlRlprUjVqVTNrdUhmQUZ5ekdFMUtBUGVpMEpmTnBUd3dlZk42RHVPcVJuaHh0MkJ1" +
                "ZHlsR042YnFkWERjOCtPcThJUlBOMitWMFkvbVhPWU1sR2NLZHBWQWdNQkFBR2pnZ0hETUlJQnZ6QTJCZ05WSFJFRUx6QXRn" +
                "UkpsY0c5a2NHOXlZVUJtY3k1bmIzWXVZM3FnRndZS0t3WUJCQUdCdUVnRUJxQUpEQWN4TWpjMU9EVXpNQTRHQTFVZER3RUIv" +
                "d1FFQXdJRjREQkZCZ05WSFNBRVBqQThNREFHRFNzR0FRUUJnYmhJQ2dGSEFRRXdIekFkQmdnckJnRUZCUWNDQVJZUmFIUjBj" +
                "RG92TDNkM2R5NXBZMkV1WTNvd0NBWUdCQUNQZWdFQk1GOEdBMVVkSHdSWU1GWXdLYUFub0NXR0kyaDBkSEE2THk5elkzSnNa" +
                "SEF4TG1sallTNWplaTl3WTJFeU1sOXljMkV1WTNKc01DbWdKNkFsaGlOb2RIUndPaTh2YzJOeWJHUndNaTVwWTJFdVkzb3Zj" +
                "R05oTWpKZmNuTmhMbU55YkRCakJnZ3JCZ0VGQlFjQkFRUlhNRlV3S1FZSUt3WUJCUVVITUFLR0hXaDBkSEE2THk5ekxtbGpZ" +
                "UzVqZWk5d1kyRXlNbDl5YzJFdVkyVnlNQ2dHQ0NzR0FRVUZCekFCaGh4b2RIUndPaTh2YjJOemNDNXBZMkV1WTNvdmNHTmhN" +
                "akpmY25OaE1Ba0dBMVVkRXdRQ01BQXdId1lEVlIwakJCZ3dGb0FVWDBydFZRUnZxUVJ2a0JEVHFzNFJQYWw1V2dvd0hRWURW" +
                "UjBPQkJZRUZGd2RBaXFTakpwd0pONTZYaDZHNWJpd25udUpNQjBHQTFVZEpRUVdNQlFHQ0NzR0FRVUZCd01FQmdnckJnRUZC" +
                "UWNEQWpBTkJna3Foa2lHOXcwQkFRMEZBQU9DQWdFQWZreDdHdW9HMWR5SVFMWWNqekJBMDNzbU9nWG0xV1NkZWs5aWUrVE5F" +
                "VVV3SEREUlIrT2NpUm55dmFQWkdlYUtCUFRVek8rOFRaMi9tVG9YT1Vod3NHakpJVzlVUmQ0QlFSS2dZVlFMRGxXNjNOdjJI" +
                "WVZJQ0VadFpLMlloclorcFJlemtXRGMrdC9BZTNYOSt2emQ5SHJMYXREbGUrWE1tM1Z1alZvUkFUYkNZKzZ1RTlOTko2MjMx" +
                "RmR2SnNyV2M3SnRmM1gxOUU1WFJuanc4Wmp1VEIyNm9lZ3FNcHN3U0ZRSG14MGVqQXBsOTU1aCtiK1NmcklDM042U1BXNGJY" +
                "TmhOZlo0Z2s5dXJrMDRXUVBHYlVXU3Vza2E2WDh6VHVVcDY2T3lCbkxYTGtWc2VNODVxcWgxb3RNVWV4UzdEQ3k4MzRpbTEr" +
                "NEVIejAwcERXcmdoZ0U5VUJ6aFhGRDQzeUI0RlFRSUFKZlJNWVY5NXFXeGt4cmQxaGNWSFlpVnFvQklIM2piT1JQL2Fxd3U4" +
                "Wjh6UEhvUDF0c0lNd2lYMElMd3UwTXh5OElJOURwYkczYmRvZ2l5K0tNeXZmZEMxeEJDTHpDdDhlNDkzUCtiTWR4UWRjOXQ3" +
                "WFpsQmFLQVdPK0gzeUgvZ1RWdURPQzlRbE02WDU4NmxlNzlKM1VDQUFUNWlhZ0FXSnlVQm5oMDBWYnRISGtMQlM4YkJZdy84" +
                "eEFQWHpjY2R3N25PT2s0bXlGUHNicTZRbzI2SjlHcUFaUCtKdTRNYWhid2xOTGJBTy9JRjNCbUoxc0NKQVlVVG1WaFpNQzNX" +
                "U2JBR3RrS3MzbURYcGY0MThFbTRmQmFZVEJmS051YXdQUk9tRDcrL3VNSUE4OEVDODhmMHRtSGVDcnZncFB1eHM0PTwvd3Nz" +
                "ZTpCaW5hcnlTZWN1cml0eVRva2VuPjxTaWduYXR1cmUgeG1sbnM9Imh0dHA6Ly93d3cudzMub3JnLzIwMDAvMDkveG1sZHNp" +
                "ZyMiPgo8U2lnbmVkSW5mbz4KICA8Q2Fub25pY2FsaXphdGlvbk1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3Jn" +
                "LzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1cmVNZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9y" +
                "Zy8yMDAxLzA0L3htbGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+CiAgPFJlZmVyZW5jZSBVUkk9IiNCb2R5LTczZTE3ZGI5LTA1" +
                "YjYtNGI0ZC04YTJjLTk4NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAgICAgPFRyYW5zZm9ybSBBbGdvcml0aG09" +
                "Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAgPC9UcmFuc2Zvcm1zPgogICAgPERpZ2Vz" +
                "dE1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZW5jI3NoYTI1NiIvPgogICAgPERpZ2Vz" +
                "dFZhbHVlPlpNb051bTRQQXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZaXc9PC9EaWdlc3RWYWx1ZT4KICA8L1Jl" +
                "ZmVyZW5jZT4KPC9TaWduZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPlN3MEtTZnlLc25HYkVxdUlHNGxvdk5UZ1JBdHN2" +
                "SEMxcWRFSWNjdzhPbHBSQjMveHRIQ3pMbGVjQkZxNy9tVGFwKzdQMnJzWUJ4R0FQUUZyancvWWVQUFpBODNVbWRCWGtFNGh3" +
                "dnEwRG5Ca0pEMnVFRnJOeGVrQitodXV6aG4rbldpeU9LTTFiREN5OVBlbjZqMGF3eldLbzQyNUVkQjBSRFdLZ2JrYlQ0eHRW" +
                "amJIZWFiOWRTdHluVGM4VWVXQ1NTY2JPWThrd1Fzc005U1gvNWN3QWRUSkZNMTBFRGVRd2kvT3NSaG1iUXVXTkplUUhPd0R4" +
                "THZrMjZGV2NMOXlONzBhVDNrbTZHSmw2Ymk1VmpaQysxbmFqSFpId21CQ1l6UFhxQ2pwdFIyVFFzdnNzYk8wdjRNTHE0cDJh" +
                "NEVrTlhqL3FCRVk2blgvQ3VrUEltWXRlRG9hRE1LRHJ0YjhhRW9hQ2JUOVZSQlBRbVZRU09YeUhiQ1ZadFZURlBiU1dLenFG" +
                "STRja0d3aFpKYXNDQ2FkQzRiWE5yQ21zaUpkRTMvZ3krVlcwdE9hRmhrUkV6Uy9pVkRoNXIydmJITVk3Tnp3M0FaUFFnQmlM" +
                "bGwwZDlzd2c5Um9RL2RGMTRvUi9aOG1na1RlWVJpeno3b1hGYStTOXRPdkZnNmtrZWxOVklWSUtkbW1UNWZQSk02djZIOGpO" +
                "bUhOU1lvVFNaNkExSC9VQTg0MTF5QldoT1RHRDZ6Q1MyTTVMYnJ3bE5tOVVWOGd0amZ1YXV3UEJQNlZ3clN1N2NZekc2ZFZ3" +
                "cVJOSU8wdHVZcVcyMTdVRzkxS0hNejA2OTNuVVozMi9rajRZUXdFd0lkT282eTE1NWZYOUZueS9POGU0NHRsc3o4dmh3R3lM" +
                "MVVMTnQ4PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5jZSB4bWxucz0iIj48" +
                "d3NzZTpSZWZlcmVuY2UgVVJJPSIjU2VjdXJpdHlUb2tlbi0yMzhlNDM4Ny04YWM0LTQxMTAtOGQ5MS05ODZhNjJiY2EwN2Qi" +
                "IFZhbHVlVHlwZT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAwNDAxLXdzcy14NTA5" +
                "LXRva2VuLXByb2ZpbGUtMS4wI1g1MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlPjwvS2V5SW5mbz48L1Np" +
                "Z25hdHVyZT48L3dzc2U6U2VjdXJpdHk+PC9zb2FwZW52OkhlYWRlcj48c29hcGVudjpCb2R5PjxlZXQ6T2Rwb3ZlZD48ZWV0" +
                "OkhsYXZpY2thIHV1aWRfenByYXZ5PSIzM2E0ZGUxOS0wMjg5LTQ3MzQtYTM4ZC1hYThmYzY5OGNjZTUiIGRhdF9wcmlqPSIy" +
                "MDI2LTEyLTE2VDE1OjE4OjA5KzAxOjAwIi8+PGVldDpQb3R2cnplbmkgcG9rPSJkMDUxNzhiNy02MDM5LTQ4OWUtYWQ1Zi05" +
                "ODZhNjJiYzFiOTEtZmYiIHRlc3Q9InRydWUiLz48L2VldDpPZHBvdmVkPjwvc29hcGVudjpCb2R5Pjxzb2FwZW52OkJvZHkg" +
                "d3N1OklkPSJCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJjLTk4NmE2MmJjZGVmYiI+PGVldDpPZHBvdmVkPjxlZXQ6SGxh" +
                "dmlja2EgdXVpZF96cHJhdnk9IjMzYTRkZTE5LTAyODktNDczNC1hMzhkLWFhOGZjNjk4Y2NlNSIgZGF0X3ByaWo9IjIwMjYt" +
                "MTItMTZUMTU6MTg6MDkrMDE6MDAiLz48ZWV0OlBvdHZyemVuaSBwb2s9ImMwNTE3OGI3LTYwMzktNDg5ZS1hZDVmLTk4NmE2" +
                "MmJjMWI5MS1mZiIgdGVzdD0idHJ1ZSIvPjwvZWV0Ok9kcG92ZWQ+PC9zb2FwZW52OkJvZHk+PC9zb2FwZW52OkVudmVsb3Bl" +
                "Pg==",
        ),
        Vektor(
            nazev = "xsw_body_v_podvrzenem",
            popis = "podepsané Body jako dítě podvrženého",
            kotvy = "ICA",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
            jdkPlatny = true,
            zdroj = null,
            b64 = "PD94bWwgdmVyc2lvbj0iMS4wIiBlbmNvZGluZz0iVVRGLTgiPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOmRzPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcj" +
                "IiB4bWxuczp3c3U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3Mtd3Nz" +
                "ZWN1cml0eS11dGlsaXR5LTEuMC54c2QiIHhtbG5zOndzc2U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0" +
                "LzAxL29hc2lzLTIwMDQwMS13c3Mtd3NzZWN1cml0eS1zZWNleHQtMS4wLnhzZCIgeG1sbnM6c29hcGVuYz0iaHR0cDovL3Nj" +
                "aGVtYXMueG1sc29hcC5vcmcvc29hcC9lbmNvZGluZy8iIHhtbG5zOnNvYXBlbnY9Imh0dHA6Ly9zY2hlbWFzLnhtbHNvYXAu" +
                "b3JnL3NvYXAvZW52ZWxvcGUvIiB4bWxuczpzb2FwPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VudmVsb3Bl" +
                "LyI+PHNvYXBlbnY6SGVhZGVyPjx3c3NlOlNlY3VyaXR5IHNvYXBlbnY6bXVzdFVuZGVyc3RhbmQ9IjEiPjx3c3NlOkJpbmFy" +
                "eVNlY3VyaXR5VG9rZW4gd3N1OklkPSJTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3" +
                "ZCIgRW5jb2RpbmdUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3Nz" +
                "LXNvYXAtbWVzc2FnZS1zZWN1cml0eS0xLjAjQmFzZTY0QmluYXJ5IiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9w" +
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUhY" +
                "VENDQlVXZ0F3SUJBZ0lKQVFRcHduY0hBQmxPTUEwR0NTcUdTSWIzRFFFQkRRVUFNSG94SXpBaEJnTlZCQU1NR2trdVEwRWdV" +
                "SFZpYkdsaklFTkJMMUpUUVNBd05pOHlNREl5TVMwd0t3WURWUVFLRENSUWNuWnV3NjBnWTJWeWRHbG1hV3RoeEkxdXc2MGdZ" +
                "WFYwYjNKcGRHRXNJR0V1Y3k0eEZ6QVZCZ05WQkdFTURrNVVVa05hTFRJMk5ETTVNemsxTVFzd0NRWURWUVFHRXdKRFdqQWVG" +
                "dzB5TmpBMk1EZ3hOREEyTkRSYUZ3MHlOekEyTURneE5EQTJOREZhTUlHYU1Tc3dLUVlEVlFRRERDSk9SVTlUVkZKRklDMGdj" +
                "R3hoZVdkeWIzVnVaQ0J3Y205emRISmxaR2tnUlVWVU1Rc3dDUVlEVlFRR0V3SkRXakV0TUNzR0ExVUVDZ3drUjJWdVpYTERv" +
                "V3h1dzYwZ1ptbHVZVzdFalc3RHJTREZtV1ZrYVhSbGJITjBkc090TVJjd0ZRWURWUVJoREE1T1ZGSkRXaTAzTWpBNE1EQTBN" +
                "ekVXTUJRR0ExVUVCUk1OU1VOQklDMGdNVEkzTlRnMU16Q0NBaUl3RFFZSktvWklodmNOQVFFQkJRQURnZ0lQQURDQ0Fnb0Nn" +
                "Z0lCQU1pYkIrV05hcGM1dTRqWTh5Zzd6S2JKTThlbDdFUVBJbXFHQ1U1UTcrNzBMclJGTXpaTmNUcnpPRDI5Q0pCMmhRSDB3" +
                "V2FWMnNMTlc1T3FxT2d3K1hYcGxnNmJxdGRYMTJjMGtrL1Y4STdvNUhlN1djWGpyajNPcTJWdmViYTU3QjZmdmRyRWJ0Z1Y5" +
                "K1V1dDN3bnpQWjBwVTBzQTMzcU5CNXduTlljanl5eEpFZlVDNzNIdWFibjkyRFI1WmxGUnVJTEZiZTdoNDVCOGRONkg1UXB5" +
                "OS8yNENYY2lGb09mWlRoQkcyeVh5MlVxSHN4VVRaMXlvM1JYanh0K2JLbmEraGF1YVJkMXBtbHREbms4eXQ3bGY2Nkx5RS9O" +
                "MXVCUElIRTBodnZRSEE1S2VMbWVnRm9URzdGdFF0RFJLZHZSTERWRkloUG5PbjVVUGlKNUNucURpRUhkYUxMVzZ3dDF3bktn" +
                "UE1KQjZ2ZVArKzlRL0tFYjNod01XOCtLOXNYVFB4bHdVa0NnRHArN3c5NlE1NmE0eERwczQ3Y0NINkh5OC9mZzNrbkM5aWhS" +
                "YUlIUGlJUitJd2d3UHJucHVEdUxPSjZVamhjb1IxWmxFQnVMVzBHbU1ON0grZDlpa3JwWU4rQlFHUE9JbHlyQlNIeE9oSFNr" +
                "OGJVTUJvd2JMVUFYdG5Jb1FIcjlJcXFCQ3JWMFJFTVo4aHEzUGJoMDNwVGR1a2RCdkJFY3VEaVQ4Nml3TmpBZ2FyWnlqdlp6" +
                "cXZWL0V3NnVVRE4vM0ZWUlZTbTRwSytlRlprUjVqVTNrdUhmQUZ5ekdFMUtBUGVpMEpmTnBUd3dlZk42RHVPcVJuaHh0MkJ1" +
                "ZHlsR042YnFkWERjOCtPcThJUlBOMitWMFkvbVhPWU1sR2NLZHBWQWdNQkFBR2pnZ0hETUlJQnZ6QTJCZ05WSFJFRUx6QXRn" +
                "UkpsY0c5a2NHOXlZVUJtY3k1bmIzWXVZM3FnRndZS0t3WUJCQUdCdUVnRUJxQUpEQWN4TWpjMU9EVXpNQTRHQTFVZER3RUIv" +
                "d1FFQXdJRjREQkZCZ05WSFNBRVBqQThNREFHRFNzR0FRUUJnYmhJQ2dGSEFRRXdIekFkQmdnckJnRUZCUWNDQVJZUmFIUjBj" +
                "RG92TDNkM2R5NXBZMkV1WTNvd0NBWUdCQUNQZWdFQk1GOEdBMVVkSHdSWU1GWXdLYUFub0NXR0kyaDBkSEE2THk5elkzSnNa" +
                "SEF4TG1sallTNWplaTl3WTJFeU1sOXljMkV1WTNKc01DbWdKNkFsaGlOb2RIUndPaTh2YzJOeWJHUndNaTVwWTJFdVkzb3Zj" +
                "R05oTWpKZmNuTmhMbU55YkRCakJnZ3JCZ0VGQlFjQkFRUlhNRlV3S1FZSUt3WUJCUVVITUFLR0hXaDBkSEE2THk5ekxtbGpZ" +
                "UzVqZWk5d1kyRXlNbDl5YzJFdVkyVnlNQ2dHQ0NzR0FRVUZCekFCaGh4b2RIUndPaTh2YjJOemNDNXBZMkV1WTNvdmNHTmhN" +
                "akpmY25OaE1Ba0dBMVVkRXdRQ01BQXdId1lEVlIwakJCZ3dGb0FVWDBydFZRUnZxUVJ2a0JEVHFzNFJQYWw1V2dvd0hRWURW" +
                "UjBPQkJZRUZGd2RBaXFTakpwd0pONTZYaDZHNWJpd25udUpNQjBHQTFVZEpRUVdNQlFHQ0NzR0FRVUZCd01FQmdnckJnRUZC" +
                "UWNEQWpBTkJna3Foa2lHOXcwQkFRMEZBQU9DQWdFQWZreDdHdW9HMWR5SVFMWWNqekJBMDNzbU9nWG0xV1NkZWs5aWUrVE5F" +
                "VVV3SEREUlIrT2NpUm55dmFQWkdlYUtCUFRVek8rOFRaMi9tVG9YT1Vod3NHakpJVzlVUmQ0QlFSS2dZVlFMRGxXNjNOdjJI" +
                "WVZJQ0VadFpLMlloclorcFJlemtXRGMrdC9BZTNYOSt2emQ5SHJMYXREbGUrWE1tM1Z1alZvUkFUYkNZKzZ1RTlOTko2MjMx" +
                "RmR2SnNyV2M3SnRmM1gxOUU1WFJuanc4Wmp1VEIyNm9lZ3FNcHN3U0ZRSG14MGVqQXBsOTU1aCtiK1NmcklDM042U1BXNGJY" +
                "TmhOZlo0Z2s5dXJrMDRXUVBHYlVXU3Vza2E2WDh6VHVVcDY2T3lCbkxYTGtWc2VNODVxcWgxb3RNVWV4UzdEQ3k4MzRpbTEr" +
                "NEVIejAwcERXcmdoZ0U5VUJ6aFhGRDQzeUI0RlFRSUFKZlJNWVY5NXFXeGt4cmQxaGNWSFlpVnFvQklIM2piT1JQL2Fxd3U4" +
                "Wjh6UEhvUDF0c0lNd2lYMElMd3UwTXh5OElJOURwYkczYmRvZ2l5K0tNeXZmZEMxeEJDTHpDdDhlNDkzUCtiTWR4UWRjOXQ3" +
                "WFpsQmFLQVdPK0gzeUgvZ1RWdURPQzlRbE02WDU4NmxlNzlKM1VDQUFUNWlhZ0FXSnlVQm5oMDBWYnRISGtMQlM4YkJZdy84" +
                "eEFQWHpjY2R3N25PT2s0bXlGUHNicTZRbzI2SjlHcUFaUCtKdTRNYWhid2xOTGJBTy9JRjNCbUoxc0NKQVlVVG1WaFpNQzNX" +
                "U2JBR3RrS3MzbURYcGY0MThFbTRmQmFZVEJmS051YXdQUk9tRDcrL3VNSUE4OEVDODhmMHRtSGVDcnZncFB1eHM0PTwvd3Nz" +
                "ZTpCaW5hcnlTZWN1cml0eVRva2VuPjxTaWduYXR1cmUgeG1sbnM9Imh0dHA6Ly93d3cudzMub3JnLzIwMDAvMDkveG1sZHNp" +
                "ZyMiPgo8U2lnbmVkSW5mbz4KICA8Q2Fub25pY2FsaXphdGlvbk1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3Jn" +
                "LzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1cmVNZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9y" +
                "Zy8yMDAxLzA0L3htbGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+CiAgPFJlZmVyZW5jZSBVUkk9IiNCb2R5LTczZTE3ZGI5LTA1" +
                "YjYtNGI0ZC04YTJjLTk4NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAgICAgPFRyYW5zZm9ybSBBbGdvcml0aG09" +
                "Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAgPC9UcmFuc2Zvcm1zPgogICAgPERpZ2Vz" +
                "dE1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZW5jI3NoYTI1NiIvPgogICAgPERpZ2Vz" +
                "dFZhbHVlPlpNb051bTRQQXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZaXc9PC9EaWdlc3RWYWx1ZT4KICA8L1Jl" +
                "ZmVyZW5jZT4KPC9TaWduZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPlN3MEtTZnlLc25HYkVxdUlHNGxvdk5UZ1JBdHN2" +
                "SEMxcWRFSWNjdzhPbHBSQjMveHRIQ3pMbGVjQkZxNy9tVGFwKzdQMnJzWUJ4R0FQUUZyancvWWVQUFpBODNVbWRCWGtFNGh3" +
                "dnEwRG5Ca0pEMnVFRnJOeGVrQitodXV6aG4rbldpeU9LTTFiREN5OVBlbjZqMGF3eldLbzQyNUVkQjBSRFdLZ2JrYlQ0eHRW" +
                "amJIZWFiOWRTdHluVGM4VWVXQ1NTY2JPWThrd1Fzc005U1gvNWN3QWRUSkZNMTBFRGVRd2kvT3NSaG1iUXVXTkplUUhPd0R4" +
                "THZrMjZGV2NMOXlONzBhVDNrbTZHSmw2Ymk1VmpaQysxbmFqSFpId21CQ1l6UFhxQ2pwdFIyVFFzdnNzYk8wdjRNTHE0cDJh" +
                "NEVrTlhqL3FCRVk2blgvQ3VrUEltWXRlRG9hRE1LRHJ0YjhhRW9hQ2JUOVZSQlBRbVZRU09YeUhiQ1ZadFZURlBiU1dLenFG" +
                "STRja0d3aFpKYXNDQ2FkQzRiWE5yQ21zaUpkRTMvZ3krVlcwdE9hRmhrUkV6Uy9pVkRoNXIydmJITVk3Tnp3M0FaUFFnQmlM" +
                "bGwwZDlzd2c5Um9RL2RGMTRvUi9aOG1na1RlWVJpeno3b1hGYStTOXRPdkZnNmtrZWxOVklWSUtkbW1UNWZQSk02djZIOGpO" +
                "bUhOU1lvVFNaNkExSC9VQTg0MTF5QldoT1RHRDZ6Q1MyTTVMYnJ3bE5tOVVWOGd0amZ1YXV3UEJQNlZ3clN1N2NZekc2ZFZ3" +
                "cVJOSU8wdHVZcVcyMTdVRzkxS0hNejA2OTNuVVozMi9rajRZUXdFd0lkT282eTE1NWZYOUZueS9POGU0NHRsc3o4dmh3R3lM" +
                "MVVMTnQ4PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5jZSB4bWxucz0iIj48" +
                "d3NzZTpSZWZlcmVuY2UgVVJJPSIjU2VjdXJpdHlUb2tlbi0yMzhlNDM4Ny04YWM0LTQxMTAtOGQ5MS05ODZhNjJiY2EwN2Qi" +
                "IFZhbHVlVHlwZT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAwNDAxLXdzcy14NTA5" +
                "LXRva2VuLXByb2ZpbGUtMS4wI1g1MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlPjwvS2V5SW5mbz48L1Np" +
                "Z25hdHVyZT48L3dzc2U6U2VjdXJpdHk+PC9zb2FwZW52OkhlYWRlcj48c29hcGVudjpCb2R5PjxlZXQ6T2Rwb3ZlZD48ZWV0" +
                "OkhsYXZpY2thIHV1aWRfenByYXZ5PSIzM2E0ZGUxOS0wMjg5LTQ3MzQtYTM4ZC1hYThmYzY5OGNjZTUiIGRhdF9wcmlqPSIy" +
                "MDI2LTEyLTE2VDE1OjE4OjA5KzAxOjAwIi8+PGVldDpQb3R2cnplbmkgcG9rPSJkMDUxNzhiNy02MDM5LTQ4OWUtYWQ1Zi05" +
                "ODZhNjJiYzFiOTEtZmYiIHRlc3Q9InRydWUiLz48L2VldDpPZHBvdmVkPjxzb2FwZW52OkJvZHkgd3N1OklkPSJCb2R5LTcz" +
                "ZTE3ZGI5LTA1YjYtNGI0ZC04YTJjLTk4NmE2MmJjZGVmYiI+PGVldDpPZHBvdmVkPjxlZXQ6SGxhdmlja2EgdXVpZF96cHJh" +
                "dnk9IjMzYTRkZTE5LTAyODktNDczNC1hMzhkLWFhOGZjNjk4Y2NlNSIgZGF0X3ByaWo9IjIwMjYtMTItMTZUMTU6MTg6MDkr" +
                "MDE6MDAiLz48ZWV0OlBvdHZyemVuaSBwb2s9ImMwNTE3OGI3LTYwMzktNDg5ZS1hZDVmLTk4NmE2MmJjMWI5MS1mZiIgdGVz" +
                "dD0idHJ1ZSIvPjwvZWV0Ok9kcG92ZWQ+PC9zb2FwZW52OkJvZHk+PC9zb2FwZW52OkJvZHk+PC9zb2FwZW52OkVudmVsb3Bl" +
                "Pg==",
        ),
        Vektor(
            nazev = "xsw_duplicitni_wsu_id",
            popis = "wsu:Id Body zdvojené na KeyInfo",
            kotvy = "ICA",
            pg = "NEOVEREN_REFERENCE",
            produkce = "NEOVEREN_REFERENCE",
            jdkPlatny = true,
            zdroj = null,
            b64 = "PD94bWwgdmVyc2lvbj0iMS4wIiBlbmNvZGluZz0iVVRGLTgiPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOmRzPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcj" +
                "IiB4bWxuczp3c3U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3Mtd3Nz" +
                "ZWN1cml0eS11dGlsaXR5LTEuMC54c2QiIHhtbG5zOndzc2U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0" +
                "LzAxL29hc2lzLTIwMDQwMS13c3Mtd3NzZWN1cml0eS1zZWNleHQtMS4wLnhzZCIgeG1sbnM6c29hcGVuYz0iaHR0cDovL3Nj" +
                "aGVtYXMueG1sc29hcC5vcmcvc29hcC9lbmNvZGluZy8iIHhtbG5zOnNvYXBlbnY9Imh0dHA6Ly9zY2hlbWFzLnhtbHNvYXAu" +
                "b3JnL3NvYXAvZW52ZWxvcGUvIiB4bWxuczpzb2FwPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VudmVsb3Bl" +
                "LyI+PHNvYXBlbnY6SGVhZGVyPjx3c3NlOlNlY3VyaXR5IHNvYXBlbnY6bXVzdFVuZGVyc3RhbmQ9IjEiPjx3c3NlOkJpbmFy" +
                "eVNlY3VyaXR5VG9rZW4gd3N1OklkPSJTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3" +
                "ZCIgRW5jb2RpbmdUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3Nz" +
                "LXNvYXAtbWVzc2FnZS1zZWN1cml0eS0xLjAjQmFzZTY0QmluYXJ5IiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9w" +
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUhY" +
                "VENDQlVXZ0F3SUJBZ0lKQVFRcHduY0hBQmxPTUEwR0NTcUdTSWIzRFFFQkRRVUFNSG94SXpBaEJnTlZCQU1NR2trdVEwRWdV" +
                "SFZpYkdsaklFTkJMMUpUUVNBd05pOHlNREl5TVMwd0t3WURWUVFLRENSUWNuWnV3NjBnWTJWeWRHbG1hV3RoeEkxdXc2MGdZ" +
                "WFYwYjNKcGRHRXNJR0V1Y3k0eEZ6QVZCZ05WQkdFTURrNVVVa05hTFRJMk5ETTVNemsxTVFzd0NRWURWUVFHRXdKRFdqQWVG" +
                "dzB5TmpBMk1EZ3hOREEyTkRSYUZ3MHlOekEyTURneE5EQTJOREZhTUlHYU1Tc3dLUVlEVlFRRERDSk9SVTlUVkZKRklDMGdj" +
                "R3hoZVdkeWIzVnVaQ0J3Y205emRISmxaR2tnUlVWVU1Rc3dDUVlEVlFRR0V3SkRXakV0TUNzR0ExVUVDZ3drUjJWdVpYTERv" +
                "V3h1dzYwZ1ptbHVZVzdFalc3RHJTREZtV1ZrYVhSbGJITjBkc090TVJjd0ZRWURWUVJoREE1T1ZGSkRXaTAzTWpBNE1EQTBN" +
                "ekVXTUJRR0ExVUVCUk1OU1VOQklDMGdNVEkzTlRnMU16Q0NBaUl3RFFZSktvWklodmNOQVFFQkJRQURnZ0lQQURDQ0Fnb0Nn" +
                "Z0lCQU1pYkIrV05hcGM1dTRqWTh5Zzd6S2JKTThlbDdFUVBJbXFHQ1U1UTcrNzBMclJGTXpaTmNUcnpPRDI5Q0pCMmhRSDB3" +
                "V2FWMnNMTlc1T3FxT2d3K1hYcGxnNmJxdGRYMTJjMGtrL1Y4STdvNUhlN1djWGpyajNPcTJWdmViYTU3QjZmdmRyRWJ0Z1Y5" +
                "K1V1dDN3bnpQWjBwVTBzQTMzcU5CNXduTlljanl5eEpFZlVDNzNIdWFibjkyRFI1WmxGUnVJTEZiZTdoNDVCOGRONkg1UXB5" +
                "OS8yNENYY2lGb09mWlRoQkcyeVh5MlVxSHN4VVRaMXlvM1JYanh0K2JLbmEraGF1YVJkMXBtbHREbms4eXQ3bGY2Nkx5RS9O" +
                "MXVCUElIRTBodnZRSEE1S2VMbWVnRm9URzdGdFF0RFJLZHZSTERWRkloUG5PbjVVUGlKNUNucURpRUhkYUxMVzZ3dDF3bktn" +
                "UE1KQjZ2ZVArKzlRL0tFYjNod01XOCtLOXNYVFB4bHdVa0NnRHArN3c5NlE1NmE0eERwczQ3Y0NINkh5OC9mZzNrbkM5aWhS" +
                "YUlIUGlJUitJd2d3UHJucHVEdUxPSjZVamhjb1IxWmxFQnVMVzBHbU1ON0grZDlpa3JwWU4rQlFHUE9JbHlyQlNIeE9oSFNr" +
                "OGJVTUJvd2JMVUFYdG5Jb1FIcjlJcXFCQ3JWMFJFTVo4aHEzUGJoMDNwVGR1a2RCdkJFY3VEaVQ4Nml3TmpBZ2FyWnlqdlp6" +
                "cXZWL0V3NnVVRE4vM0ZWUlZTbTRwSytlRlprUjVqVTNrdUhmQUZ5ekdFMUtBUGVpMEpmTnBUd3dlZk42RHVPcVJuaHh0MkJ1" +
                "ZHlsR042YnFkWERjOCtPcThJUlBOMitWMFkvbVhPWU1sR2NLZHBWQWdNQkFBR2pnZ0hETUlJQnZ6QTJCZ05WSFJFRUx6QXRn" +
                "UkpsY0c5a2NHOXlZVUJtY3k1bmIzWXVZM3FnRndZS0t3WUJCQUdCdUVnRUJxQUpEQWN4TWpjMU9EVXpNQTRHQTFVZER3RUIv" +
                "d1FFQXdJRjREQkZCZ05WSFNBRVBqQThNREFHRFNzR0FRUUJnYmhJQ2dGSEFRRXdIekFkQmdnckJnRUZCUWNDQVJZUmFIUjBj" +
                "RG92TDNkM2R5NXBZMkV1WTNvd0NBWUdCQUNQZWdFQk1GOEdBMVVkSHdSWU1GWXdLYUFub0NXR0kyaDBkSEE2THk5elkzSnNa" +
                "SEF4TG1sallTNWplaTl3WTJFeU1sOXljMkV1WTNKc01DbWdKNkFsaGlOb2RIUndPaTh2YzJOeWJHUndNaTVwWTJFdVkzb3Zj" +
                "R05oTWpKZmNuTmhMbU55YkRCakJnZ3JCZ0VGQlFjQkFRUlhNRlV3S1FZSUt3WUJCUVVITUFLR0hXaDBkSEE2THk5ekxtbGpZ" +
                "UzVqZWk5d1kyRXlNbDl5YzJFdVkyVnlNQ2dHQ0NzR0FRVUZCekFCaGh4b2RIUndPaTh2YjJOemNDNXBZMkV1WTNvdmNHTmhN" +
                "akpmY25OaE1Ba0dBMVVkRXdRQ01BQXdId1lEVlIwakJCZ3dGb0FVWDBydFZRUnZxUVJ2a0JEVHFzNFJQYWw1V2dvd0hRWURW" +
                "UjBPQkJZRUZGd2RBaXFTakpwd0pONTZYaDZHNWJpd25udUpNQjBHQTFVZEpRUVdNQlFHQ0NzR0FRVUZCd01FQmdnckJnRUZC" +
                "UWNEQWpBTkJna3Foa2lHOXcwQkFRMEZBQU9DQWdFQWZreDdHdW9HMWR5SVFMWWNqekJBMDNzbU9nWG0xV1NkZWs5aWUrVE5F" +
                "VVV3SEREUlIrT2NpUm55dmFQWkdlYUtCUFRVek8rOFRaMi9tVG9YT1Vod3NHakpJVzlVUmQ0QlFSS2dZVlFMRGxXNjNOdjJI" +
                "WVZJQ0VadFpLMlloclorcFJlemtXRGMrdC9BZTNYOSt2emQ5SHJMYXREbGUrWE1tM1Z1alZvUkFUYkNZKzZ1RTlOTko2MjMx" +
                "RmR2SnNyV2M3SnRmM1gxOUU1WFJuanc4Wmp1VEIyNm9lZ3FNcHN3U0ZRSG14MGVqQXBsOTU1aCtiK1NmcklDM042U1BXNGJY" +
                "TmhOZlo0Z2s5dXJrMDRXUVBHYlVXU3Vza2E2WDh6VHVVcDY2T3lCbkxYTGtWc2VNODVxcWgxb3RNVWV4UzdEQ3k4MzRpbTEr" +
                "NEVIejAwcERXcmdoZ0U5VUJ6aFhGRDQzeUI0RlFRSUFKZlJNWVY5NXFXeGt4cmQxaGNWSFlpVnFvQklIM2piT1JQL2Fxd3U4" +
                "Wjh6UEhvUDF0c0lNd2lYMElMd3UwTXh5OElJOURwYkczYmRvZ2l5K0tNeXZmZEMxeEJDTHpDdDhlNDkzUCtiTWR4UWRjOXQ3" +
                "WFpsQmFLQVdPK0gzeUgvZ1RWdURPQzlRbE02WDU4NmxlNzlKM1VDQUFUNWlhZ0FXSnlVQm5oMDBWYnRISGtMQlM4YkJZdy84" +
                "eEFQWHpjY2R3N25PT2s0bXlGUHNicTZRbzI2SjlHcUFaUCtKdTRNYWhid2xOTGJBTy9JRjNCbUoxc0NKQVlVVG1WaFpNQzNX" +
                "U2JBR3RrS3MzbURYcGY0MThFbTRmQmFZVEJmS051YXdQUk9tRDcrL3VNSUE4OEVDODhmMHRtSGVDcnZncFB1eHM0PTwvd3Nz" +
                "ZTpCaW5hcnlTZWN1cml0eVRva2VuPjxTaWduYXR1cmUgeG1sbnM9Imh0dHA6Ly93d3cudzMub3JnLzIwMDAvMDkveG1sZHNp" +
                "ZyMiPgo8U2lnbmVkSW5mbz4KICA8Q2Fub25pY2FsaXphdGlvbk1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3Jn" +
                "LzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1cmVNZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9y" +
                "Zy8yMDAxLzA0L3htbGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+CiAgPFJlZmVyZW5jZSBVUkk9IiNCb2R5LTczZTE3ZGI5LTA1" +
                "YjYtNGI0ZC04YTJjLTk4NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAgICAgPFRyYW5zZm9ybSBBbGdvcml0aG09" +
                "Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAgPC9UcmFuc2Zvcm1zPgogICAgPERpZ2Vz" +
                "dE1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZW5jI3NoYTI1NiIvPgogICAgPERpZ2Vz" +
                "dFZhbHVlPlpNb051bTRQQXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZaXc9PC9EaWdlc3RWYWx1ZT4KICA8L1Jl" +
                "ZmVyZW5jZT4KPC9TaWduZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPlN3MEtTZnlLc25HYkVxdUlHNGxvdk5UZ1JBdHN2" +
                "SEMxcWRFSWNjdzhPbHBSQjMveHRIQ3pMbGVjQkZxNy9tVGFwKzdQMnJzWUJ4R0FQUUZyancvWWVQUFpBODNVbWRCWGtFNGh3" +
                "dnEwRG5Ca0pEMnVFRnJOeGVrQitodXV6aG4rbldpeU9LTTFiREN5OVBlbjZqMGF3eldLbzQyNUVkQjBSRFdLZ2JrYlQ0eHRW" +
                "amJIZWFiOWRTdHluVGM4VWVXQ1NTY2JPWThrd1Fzc005U1gvNWN3QWRUSkZNMTBFRGVRd2kvT3NSaG1iUXVXTkplUUhPd0R4" +
                "THZrMjZGV2NMOXlONzBhVDNrbTZHSmw2Ymk1VmpaQysxbmFqSFpId21CQ1l6UFhxQ2pwdFIyVFFzdnNzYk8wdjRNTHE0cDJh" +
                "NEVrTlhqL3FCRVk2blgvQ3VrUEltWXRlRG9hRE1LRHJ0YjhhRW9hQ2JUOVZSQlBRbVZRU09YeUhiQ1ZadFZURlBiU1dLenFG" +
                "STRja0d3aFpKYXNDQ2FkQzRiWE5yQ21zaUpkRTMvZ3krVlcwdE9hRmhrUkV6Uy9pVkRoNXIydmJITVk3Tnp3M0FaUFFnQmlM" +
                "bGwwZDlzd2c5Um9RL2RGMTRvUi9aOG1na1RlWVJpeno3b1hGYStTOXRPdkZnNmtrZWxOVklWSUtkbW1UNWZQSk02djZIOGpO" +
                "bUhOU1lvVFNaNkExSC9VQTg0MTF5QldoT1RHRDZ6Q1MyTTVMYnJ3bE5tOVVWOGd0amZ1YXV3UEJQNlZ3clN1N2NZekc2ZFZ3" +
                "cVJOSU8wdHVZcVcyMTdVRzkxS0hNejA2OTNuVVozMi9rajRZUXdFd0lkT282eTE1NWZYOUZueS9POGU0NHRsc3o4dmh3R3lM" +
                "MVVMTnQ4PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8gd3N1OklkPSJCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJjLTk4" +
                "NmE2MmJjZGVmYiI+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5jZSB4bWxucz0iIj48d3NzZTpSZWZlcmVuY2UgVVJJPSIj" +
                "U2VjdXJpdHlUb2tlbi0yMzhlNDM4Ny04YWM0LTQxMTAtOGQ5MS05ODZhNjJiY2EwN2QiIFZhbHVlVHlwZT0iaHR0cDovL2Rv" +
                "Y3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAwNDAxLXdzcy14NTA5LXRva2VuLXByb2ZpbGUtMS4wI1g1" +
                "MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlPjwvS2V5SW5mbz48L1NpZ25hdHVyZT48L3dzc2U6U2VjdXJp" +
                "dHk+PC9zb2FwZW52OkhlYWRlcj48c29hcGVudjpCb2R5IHdzdTpJZD0iQm9keS03M2UxN2RiOS0wNWI2LTRiNGQtOGEyYy05" +
                "ODZhNjJiY2RlZmIiPjxlZXQ6T2Rwb3ZlZD48ZWV0OkhsYXZpY2thIHV1aWRfenByYXZ5PSIzM2E0ZGUxOS0wMjg5LTQ3MzQt" +
                "YTM4ZC1hYThmYzY5OGNjZTUiIGRhdF9wcmlqPSIyMDI2LTEyLTE2VDE1OjE4OjA5KzAxOjAwIi8+PGVldDpQb3R2cnplbmkg" +
                "cG9rPSJjMDUxNzhiNy02MDM5LTQ4OWUtYWQ1Zi05ODZhNjJiYzFiOTEtZmYiIHRlc3Q9InRydWUiLz48L2VldDpPZHBvdmVk" +
                "Pjwvc29hcGVudjpCb2R5Pjwvc29hcGVudjpFbnZlbG9wZT4=",
        ),
        Vektor(
            nazev = "vice_podpisu",
            popis = "druhá kopie Signature v Security",
            kotvy = "ICA",
            pg = "NEOVEREN_VICE_PODPISU",
            produkce = "NEOVEREN_VICE_PODPISU",
            jdkPlatny = true,
            zdroj = null,
            b64 = "PD94bWwgdmVyc2lvbj0iMS4wIiBlbmNvZGluZz0iVVRGLTgiPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOmRzPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcj" +
                "IiB4bWxuczp3c3U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3Mtd3Nz" +
                "ZWN1cml0eS11dGlsaXR5LTEuMC54c2QiIHhtbG5zOndzc2U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0" +
                "LzAxL29hc2lzLTIwMDQwMS13c3Mtd3NzZWN1cml0eS1zZWNleHQtMS4wLnhzZCIgeG1sbnM6c29hcGVuYz0iaHR0cDovL3Nj" +
                "aGVtYXMueG1sc29hcC5vcmcvc29hcC9lbmNvZGluZy8iIHhtbG5zOnNvYXBlbnY9Imh0dHA6Ly9zY2hlbWFzLnhtbHNvYXAu" +
                "b3JnL3NvYXAvZW52ZWxvcGUvIiB4bWxuczpzb2FwPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VudmVsb3Bl" +
                "LyI+PHNvYXBlbnY6SGVhZGVyPjx3c3NlOlNlY3VyaXR5IHNvYXBlbnY6bXVzdFVuZGVyc3RhbmQ9IjEiPjx3c3NlOkJpbmFy" +
                "eVNlY3VyaXR5VG9rZW4gd3N1OklkPSJTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3" +
                "ZCIgRW5jb2RpbmdUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3Nz" +
                "LXNvYXAtbWVzc2FnZS1zZWN1cml0eS0xLjAjQmFzZTY0QmluYXJ5IiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9w" +
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUhY" +
                "VENDQlVXZ0F3SUJBZ0lKQVFRcHduY0hBQmxPTUEwR0NTcUdTSWIzRFFFQkRRVUFNSG94SXpBaEJnTlZCQU1NR2trdVEwRWdV" +
                "SFZpYkdsaklFTkJMMUpUUVNBd05pOHlNREl5TVMwd0t3WURWUVFLRENSUWNuWnV3NjBnWTJWeWRHbG1hV3RoeEkxdXc2MGdZ" +
                "WFYwYjNKcGRHRXNJR0V1Y3k0eEZ6QVZCZ05WQkdFTURrNVVVa05hTFRJMk5ETTVNemsxTVFzd0NRWURWUVFHRXdKRFdqQWVG" +
                "dzB5TmpBMk1EZ3hOREEyTkRSYUZ3MHlOekEyTURneE5EQTJOREZhTUlHYU1Tc3dLUVlEVlFRRERDSk9SVTlUVkZKRklDMGdj" +
                "R3hoZVdkeWIzVnVaQ0J3Y205emRISmxaR2tnUlVWVU1Rc3dDUVlEVlFRR0V3SkRXakV0TUNzR0ExVUVDZ3drUjJWdVpYTERv" +
                "V3h1dzYwZ1ptbHVZVzdFalc3RHJTREZtV1ZrYVhSbGJITjBkc090TVJjd0ZRWURWUVJoREE1T1ZGSkRXaTAzTWpBNE1EQTBN" +
                "ekVXTUJRR0ExVUVCUk1OU1VOQklDMGdNVEkzTlRnMU16Q0NBaUl3RFFZSktvWklodmNOQVFFQkJRQURnZ0lQQURDQ0Fnb0Nn" +
                "Z0lCQU1pYkIrV05hcGM1dTRqWTh5Zzd6S2JKTThlbDdFUVBJbXFHQ1U1UTcrNzBMclJGTXpaTmNUcnpPRDI5Q0pCMmhRSDB3" +
                "V2FWMnNMTlc1T3FxT2d3K1hYcGxnNmJxdGRYMTJjMGtrL1Y4STdvNUhlN1djWGpyajNPcTJWdmViYTU3QjZmdmRyRWJ0Z1Y5" +
                "K1V1dDN3bnpQWjBwVTBzQTMzcU5CNXduTlljanl5eEpFZlVDNzNIdWFibjkyRFI1WmxGUnVJTEZiZTdoNDVCOGRONkg1UXB5" +
                "OS8yNENYY2lGb09mWlRoQkcyeVh5MlVxSHN4VVRaMXlvM1JYanh0K2JLbmEraGF1YVJkMXBtbHREbms4eXQ3bGY2Nkx5RS9O" +
                "MXVCUElIRTBodnZRSEE1S2VMbWVnRm9URzdGdFF0RFJLZHZSTERWRkloUG5PbjVVUGlKNUNucURpRUhkYUxMVzZ3dDF3bktn" +
                "UE1KQjZ2ZVArKzlRL0tFYjNod01XOCtLOXNYVFB4bHdVa0NnRHArN3c5NlE1NmE0eERwczQ3Y0NINkh5OC9mZzNrbkM5aWhS" +
                "YUlIUGlJUitJd2d3UHJucHVEdUxPSjZVamhjb1IxWmxFQnVMVzBHbU1ON0grZDlpa3JwWU4rQlFHUE9JbHlyQlNIeE9oSFNr" +
                "OGJVTUJvd2JMVUFYdG5Jb1FIcjlJcXFCQ3JWMFJFTVo4aHEzUGJoMDNwVGR1a2RCdkJFY3VEaVQ4Nml3TmpBZ2FyWnlqdlp6" +
                "cXZWL0V3NnVVRE4vM0ZWUlZTbTRwSytlRlprUjVqVTNrdUhmQUZ5ekdFMUtBUGVpMEpmTnBUd3dlZk42RHVPcVJuaHh0MkJ1" +
                "ZHlsR042YnFkWERjOCtPcThJUlBOMitWMFkvbVhPWU1sR2NLZHBWQWdNQkFBR2pnZ0hETUlJQnZ6QTJCZ05WSFJFRUx6QXRn" +
                "UkpsY0c5a2NHOXlZVUJtY3k1bmIzWXVZM3FnRndZS0t3WUJCQUdCdUVnRUJxQUpEQWN4TWpjMU9EVXpNQTRHQTFVZER3RUIv" +
                "d1FFQXdJRjREQkZCZ05WSFNBRVBqQThNREFHRFNzR0FRUUJnYmhJQ2dGSEFRRXdIekFkQmdnckJnRUZCUWNDQVJZUmFIUjBj" +
                "RG92TDNkM2R5NXBZMkV1WTNvd0NBWUdCQUNQZWdFQk1GOEdBMVVkSHdSWU1GWXdLYUFub0NXR0kyaDBkSEE2THk5elkzSnNa" +
                "SEF4TG1sallTNWplaTl3WTJFeU1sOXljMkV1WTNKc01DbWdKNkFsaGlOb2RIUndPaTh2YzJOeWJHUndNaTVwWTJFdVkzb3Zj" +
                "R05oTWpKZmNuTmhMbU55YkRCakJnZ3JCZ0VGQlFjQkFRUlhNRlV3S1FZSUt3WUJCUVVITUFLR0hXaDBkSEE2THk5ekxtbGpZ" +
                "UzVqZWk5d1kyRXlNbDl5YzJFdVkyVnlNQ2dHQ0NzR0FRVUZCekFCaGh4b2RIUndPaTh2YjJOemNDNXBZMkV1WTNvdmNHTmhN" +
                "akpmY25OaE1Ba0dBMVVkRXdRQ01BQXdId1lEVlIwakJCZ3dGb0FVWDBydFZRUnZxUVJ2a0JEVHFzNFJQYWw1V2dvd0hRWURW" +
                "UjBPQkJZRUZGd2RBaXFTakpwd0pONTZYaDZHNWJpd25udUpNQjBHQTFVZEpRUVdNQlFHQ0NzR0FRVUZCd01FQmdnckJnRUZC" +
                "UWNEQWpBTkJna3Foa2lHOXcwQkFRMEZBQU9DQWdFQWZreDdHdW9HMWR5SVFMWWNqekJBMDNzbU9nWG0xV1NkZWs5aWUrVE5F" +
                "VVV3SEREUlIrT2NpUm55dmFQWkdlYUtCUFRVek8rOFRaMi9tVG9YT1Vod3NHakpJVzlVUmQ0QlFSS2dZVlFMRGxXNjNOdjJI" +
                "WVZJQ0VadFpLMlloclorcFJlemtXRGMrdC9BZTNYOSt2emQ5SHJMYXREbGUrWE1tM1Z1alZvUkFUYkNZKzZ1RTlOTko2MjMx" +
                "RmR2SnNyV2M3SnRmM1gxOUU1WFJuanc4Wmp1VEIyNm9lZ3FNcHN3U0ZRSG14MGVqQXBsOTU1aCtiK1NmcklDM042U1BXNGJY" +
                "TmhOZlo0Z2s5dXJrMDRXUVBHYlVXU3Vza2E2WDh6VHVVcDY2T3lCbkxYTGtWc2VNODVxcWgxb3RNVWV4UzdEQ3k4MzRpbTEr" +
                "NEVIejAwcERXcmdoZ0U5VUJ6aFhGRDQzeUI0RlFRSUFKZlJNWVY5NXFXeGt4cmQxaGNWSFlpVnFvQklIM2piT1JQL2Fxd3U4" +
                "Wjh6UEhvUDF0c0lNd2lYMElMd3UwTXh5OElJOURwYkczYmRvZ2l5K0tNeXZmZEMxeEJDTHpDdDhlNDkzUCtiTWR4UWRjOXQ3" +
                "WFpsQmFLQVdPK0gzeUgvZ1RWdURPQzlRbE02WDU4NmxlNzlKM1VDQUFUNWlhZ0FXSnlVQm5oMDBWYnRISGtMQlM4YkJZdy84" +
                "eEFQWHpjY2R3N25PT2s0bXlGUHNicTZRbzI2SjlHcUFaUCtKdTRNYWhid2xOTGJBTy9JRjNCbUoxc0NKQVlVVG1WaFpNQzNX" +
                "U2JBR3RrS3MzbURYcGY0MThFbTRmQmFZVEJmS051YXdQUk9tRDcrL3VNSUE4OEVDODhmMHRtSGVDcnZncFB1eHM0PTwvd3Nz" +
                "ZTpCaW5hcnlTZWN1cml0eVRva2VuPjxTaWduYXR1cmUgeG1sbnM9Imh0dHA6Ly93d3cudzMub3JnLzIwMDAvMDkveG1sZHNp" +
                "ZyMiPgo8U2lnbmVkSW5mbz4KICA8Q2Fub25pY2FsaXphdGlvbk1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3Jn" +
                "LzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1cmVNZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9y" +
                "Zy8yMDAxLzA0L3htbGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+CiAgPFJlZmVyZW5jZSBVUkk9IiNCb2R5LTczZTE3ZGI5LTA1" +
                "YjYtNGI0ZC04YTJjLTk4NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAgICAgPFRyYW5zZm9ybSBBbGdvcml0aG09" +
                "Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAgPC9UcmFuc2Zvcm1zPgogICAgPERpZ2Vz" +
                "dE1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZW5jI3NoYTI1NiIvPgogICAgPERpZ2Vz" +
                "dFZhbHVlPlpNb051bTRQQXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZaXc9PC9EaWdlc3RWYWx1ZT4KICA8L1Jl" +
                "ZmVyZW5jZT4KPC9TaWduZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPlN3MEtTZnlLc25HYkVxdUlHNGxvdk5UZ1JBdHN2" +
                "SEMxcWRFSWNjdzhPbHBSQjMveHRIQ3pMbGVjQkZxNy9tVGFwKzdQMnJzWUJ4R0FQUUZyancvWWVQUFpBODNVbWRCWGtFNGh3" +
                "dnEwRG5Ca0pEMnVFRnJOeGVrQitodXV6aG4rbldpeU9LTTFiREN5OVBlbjZqMGF3eldLbzQyNUVkQjBSRFdLZ2JrYlQ0eHRW" +
                "amJIZWFiOWRTdHluVGM4VWVXQ1NTY2JPWThrd1Fzc005U1gvNWN3QWRUSkZNMTBFRGVRd2kvT3NSaG1iUXVXTkplUUhPd0R4" +
                "THZrMjZGV2NMOXlONzBhVDNrbTZHSmw2Ymk1VmpaQysxbmFqSFpId21CQ1l6UFhxQ2pwdFIyVFFzdnNzYk8wdjRNTHE0cDJh" +
                "NEVrTlhqL3FCRVk2blgvQ3VrUEltWXRlRG9hRE1LRHJ0YjhhRW9hQ2JUOVZSQlBRbVZRU09YeUhiQ1ZadFZURlBiU1dLenFG" +
                "STRja0d3aFpKYXNDQ2FkQzRiWE5yQ21zaUpkRTMvZ3krVlcwdE9hRmhrUkV6Uy9pVkRoNXIydmJITVk3Tnp3M0FaUFFnQmlM" +
                "bGwwZDlzd2c5Um9RL2RGMTRvUi9aOG1na1RlWVJpeno3b1hGYStTOXRPdkZnNmtrZWxOVklWSUtkbW1UNWZQSk02djZIOGpO" +
                "bUhOU1lvVFNaNkExSC9VQTg0MTF5QldoT1RHRDZ6Q1MyTTVMYnJ3bE5tOVVWOGd0amZ1YXV3UEJQNlZ3clN1N2NZekc2ZFZ3" +
                "cVJOSU8wdHVZcVcyMTdVRzkxS0hNejA2OTNuVVozMi9rajRZUXdFd0lkT282eTE1NWZYOUZueS9POGU0NHRsc3o4dmh3R3lM" +
                "MVVMTnQ4PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5jZSB4bWxucz0iIj48" +
                "d3NzZTpSZWZlcmVuY2UgVVJJPSIjU2VjdXJpdHlUb2tlbi0yMzhlNDM4Ny04YWM0LTQxMTAtOGQ5MS05ODZhNjJiY2EwN2Qi" +
                "IFZhbHVlVHlwZT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAwNDAxLXdzcy14NTA5" +
                "LXRva2VuLXByb2ZpbGUtMS4wI1g1MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlPjwvS2V5SW5mbz48L1Np" +
                "Z25hdHVyZT48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNpZ25lZElu" +
                "Zm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEwL3htbC1l" +
                "eGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8wNC94bWxk" +
                "c2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQtOGEyYy05" +
                "ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8vd3d3Lncz" +
                "Lm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2QgQWxnb3Jp" +
                "dGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5aTW9OdW00" +
                "UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+CjwvU2ln" +
                "bmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5TdzBLU2Z5S3NuR2JFcXVJRzRsb3ZOVGdSQXRzdkhDMXFkRUljY3c4T2xw" +
                "UkIzL3h0SEN6TGxlY0JGcTcvbVRhcCs3UDJyc1lCeEdBUFFGcmp3L1llUFBaQTgzVW1kQlhrRTRod3ZxMERuQmtKRDJ1RUZy" +
                "Tnhla0IraHV1emhuK25XaXlPS00xYkRDeTlQZW42ajBhd3pXS280MjVFZEIwUkRXS2dia2JUNHh0VmpiSGVhYjlkU3R5blRj" +
                "OFVlV0NTU2NiT1k4a3dRc3NNOVNYLzVjd0FkVEpGTTEwRURlUXdpL09zUmhtYlF1V05KZVFIT3dEeEx2azI2RldjTDl5Tjcw" +
                "YVQza202R0psNmJpNVZqWkMrMW5hakhaSHdtQkNZelBYcUNqcHRSMlRRc3Zzc2JPMHY0TUxxNHAyYTRFa05Yai9xQkVZNm5Y" +
                "L0N1a1BJbVl0ZURvYURNS0RydGI4YUVvYUNiVDlWUkJQUW1WUVNPWHlIYkNWWnRWVEZQYlNXS3pxRkk0Y2tHd2haSmFzQ0Nh" +
                "ZEM0YlhOckNtc2lKZEUzL2d5K1ZXMHRPYUZoa1JFelMvaVZEaDVyMnZiSE1ZN056dzNBWlBRZ0JpTGxsMGQ5c3dnOVJvUS9k" +
                "RjE0b1IvWjhtZ2tUZVlSaXp6N29YRmErUzl0T3ZGZzZra2VsTlZJVklLZG1tVDVmUEpNNnY2SDhqTm1ITlNZb1RTWjZBMUgv" +
                "VUE4NDExeUJXaE9UR0Q2ekNTMk01TGJyd2xObTlVVjhndGpmdWF1d1BCUDZWd3JTdTdjWXpHNmRWd3FSTklPMHR1WXFXMjE3" +
                "VUc5MUtITXowNjkzblVaMzIva2o0WVF3RXdJZE9vNnkxNTVmWDlGbnkvTzhlNDR0bHN6OHZod0d5TDFVTE50OD08L1NpZ25h" +
                "dHVyZVZhbHVlPjxLZXlJbmZvPjx3c3NlOlNlY3VyaXR5VG9rZW5SZWZlcmVuY2UgeG1sbnM9IiI+PHdzc2U6UmVmZXJlbmNl" +
                "IFVSST0iI1NlY3VyaXR5VG9rZW4tMjM4ZTQzODctOGFjNC00MTEwLThkOTEtOTg2YTYyYmNhMDdkIiBWYWx1ZVR5cGU9Imh0" +
                "dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxl" +
                "LTEuMCNYNTA5djMiLz48L3dzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5jZT48L0tleUluZm8+PC9TaWduYXR1cmU+PC93c3Nl" +
                "OlNlY3VyaXR5Pjwvc29hcGVudjpIZWFkZXI+PHNvYXBlbnY6Qm9keSB3c3U6SWQ9IkJvZHktNzNlMTdkYjktMDViNi00YjRk" +
                "LThhMmMtOTg2YTYyYmNkZWZiIj48ZWV0Ok9kcG92ZWQ+PGVldDpIbGF2aWNrYSB1dWlkX3pwcmF2eT0iMzNhNGRlMTktMDI4" +
                "OS00NzM0LWEzOGQtYWE4ZmM2OThjY2U1IiBkYXRfcHJpaj0iMjAyNi0xMi0xNlQxNToxODowOSswMTowMCIvPjxlZXQ6UG90" +
                "dnJ6ZW5pIHBvaz0iYzA1MTc4YjctNjAzOS00ODllLWFkNWYtOTg2YTYyYmMxYjkxLWZmIiB0ZXN0PSJ0cnVlIi8+PC9lZXQ6" +
                "T2Rwb3ZlZD48L3NvYXBlbnY6Qm9keT48L3NvYXBlbnY6RW52ZWxvcGU+",
        ),
        Vektor(
            nazev = "a_prijato",
            popis = "skutečná odpověď PG (krok 0)",
            kotvy = "ICA",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
            jdkPlatny = true,
            zdroj = "a_prijato",
            b64 = null,
        ),
        Vektor(
            nazev = "b_varovani",
            popis = "skutečná odpověď PG (krok 0)",
            kotvy = "ICA",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
            jdkPlatny = true,
            zdroj = "b_varovani",
            b64 = null,
        ),
        Vektor(
            nazev = "c_opakovani",
            popis = "skutečná odpověď PG (krok 0)",
            kotvy = "ICA",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
            jdkPlatny = true,
            zdroj = "c_opakovani",
            b64 = null,
        ),
        Vektor(
            nazev = "d_overeni",
            popis = "skutečná odpověď PG (krok 0)",
            kotvy = "ICA",
            pg = "NEOVEREN_CHYBI",
            produkce = "NEOVEREN_CHYBI",
            jdkPlatny = false,
            zdroj = "d_overeni",
            b64 = null,
        ),
        Vektor(
            nazev = "e1_podpis",
            popis = "skutečná odpověď PG (krok 0)",
            kotvy = "ICA",
            pg = "NEOVEREN_CHYBI",
            produkce = "NEOVEREN_CHYBI",
            jdkPlatny = false,
            zdroj = "e1_podpis",
            b64 = null,
        ),
        Vektor(
            nazev = "e2_xsd",
            popis = "skutečná odpověď PG (krok 0)",
            kotvy = "ICA",
            pg = "NEOVEREN_CHYBI",
            produkce = "NEOVEREN_CHYBI",
            jdkPlatny = false,
            zdroj = "e2_xsd",
            b64 = null,
        ),
        Vektor(
            nazev = "e3_eic",
            popis = "skutečná odpověď PG (krok 0)",
            kotvy = "ICA",
            pg = "NEOVEREN_CHYBI",
            produkce = "NEOVEREN_CHYBI",
            jdkPlatny = false,
            zdroj = "e3_eic",
            b64 = null,
        ),
    )
}
