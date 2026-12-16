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
        "MIIDbTCCAlWgAwIBAgIUWlkk8WEFpFzcf0Zuc/6QPJ+kdn4wDQYJKoZIhvcNAQELBQAwTTEcMBoGA1UEAwwTVEVTVCBJLkNB" +
            "IFB1YmxpYyBDQTELMAkGA1UEBhMCQ1oxIDAeBgNVBAoMF1NZTlRFVElDS1kg4oCTIGplbiB0ZXN0MB4XDTI2MDEwMTAwMDAw" +
            "MFoXDTMwMDEwMTAwMDAwMFowTTEcMBoGA1UEAwwTVEVTVCBJLkNBIFB1YmxpYyBDQTELMAkGA1UEBhMCQ1oxIDAeBgNVBAoM" +
            "F1NZTlRFVElDS1kg4oCTIGplbiB0ZXN0MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEA5fkkB2TeIevctZVj2ZpF" +
            "l6iPi33W0VvicBLG/fx/87NwVxSVm4zx1rVBNzsU8uS7mozt2Vgg1ijtV13/9YBUUHLDsRRmnpILuQbmkCeSIGBu7nEdv9T6" +
            "xg9eomzSZWB4vuzadWRMUUq1V305/2+NvEgQuCpHdg//CgWWmE6iplixmTkbFVyQMEqrVIKE1/h5BgLhMmN6VM0tI4/Is3n6" +
            "rtELvTYY4YoTjpkSbx1nZRI08SPF4aHeSG83EnABOJCGr7QvS6c4nLqpRebb3XeXebH0cNK6OuGplQhuTXsh5uNTtN/oe6ay" +
            "fM/mpEj1fuYTuezsnKBAFcKSgDLP6NAXiwIDAQABo0UwQzASBgNVHRMBAf8ECDAGAQH/AgEAMA4GA1UdDwEB/wQEAwIBBjAd" +
            "BgNVHQ4EFgQUrMhWF3tG90Xp0sz6NjZme3uXbAgwDQYJKoZIhvcNAQELBQADggEBAK/Zzx/egOnLPvVzfzaQ14pJtSqVuEr4" +
            "+9/AwxkCm8E4s2MNYqqCyJTlqXopAczeZ3wDjH8DeUct/wL/0Lt5SWO0kacnZfedueMmsPHYJkgSulNBa6DG/d3/bB73Hmtr" +
            "EfhvaHjWbJpsM7be/RqBraTxUaKI5Pq711yrbyzW+zBsLHpIzDtUSDj/Ds6oGducRqEFE8xLKeaAqV1nGb5qvSzKTNJREy6E" +
            "wfHqxtWJnk4GDVsNrfA/1XOuAXIniygRub26eWzbqikpn75KleR5DGppYRCJRgBNBvacsQvinQZcPcw0npGX9XuSnCDePgNu" +
            "+w1c9MfIXJ6HN/uVnMtuLLY=",
        "MIIDYzCCAkugAwIBAgIURhbvISm27I601ezTIkIEdggBddAwDQYJKoZIhvcNAQELBQAwSDEXMBUGA1UEAwwOVEVTVCBDQSBw" +
            "cm9zbGExCzAJBgNVBAYTAkNaMSAwHgYDVQQKDBdTWU5URVRJQ0tZIOKAkyBqZW4gdGVzdDAeFw0yNDAxMDEwMDAwMDBaFw0y" +
            "NjA2MDEwMDAwMDBaMEgxFzAVBgNVBAMMDlRFU1QgQ0EgcHJvc2xhMQswCQYDVQQGEwJDWjEgMB4GA1UECgwXU1lOVEVUSUNL" +
            "WSDigJMgamVuIHRlc3QwggEiMA0GCSqGSIb3DQEBAQUAA4IBDwAwggEKAoIBAQCU2i57QqYV4sAAOI9Ms2xdjZgGuYcFWOGi" +
            "LlgebkeDXV0PiadGiq+JPl/71jiZcTf1TmPnrcJ3Skmgi27wJybK5aRzJpZOJOerlfKWQRmvEk6ZWwMfhUJ3ysj3BzU97mkU" +
            "MQgh1Rfj5nqGuJYaHr8NNj+f0DF6uwCK3UmDm8Id4o4So+Cf6jgrS0E4a5ztSHpVpWuq9sy4s6IWDrC1JNfedOsOlajkfaf3" +
            "DP5UixwUGFIV6U/zG+pnpynd2m8efiWg2dkeNIHxakeIwmzWDIezY4m5rM7I4dWjASC+2rDZGiGHUE8FgaIsXVcjllH99/HH" +
            "K0mQahj5tXmNzxta8kQdAgMBAAGjRTBDMBIGA1UdEwEB/wQIMAYBAf8CAQAwDgYDVR0PAQH/BAQDAgEGMB0GA1UdDgQWBBTU" +
            "CXiE9IweZXYIjqxPZU/2+s3i/TANBgkqhkiG9w0BAQsFAAOCAQEAiQU3QoUnUpzdnQt3ClvPlGgsmmyNqkf9AApbZiPJo9nx" +
            "4QUFb6COh6sSTPN26hoBuyVQ4nOf7dxfkSwrMDNMHYxh8aMD3WmF6S240f9KDTvdplccj9TYccqv9Pq1PbMvLiUyClxnCtTD" +
            "J+J2PTKZK4QBgJXnHVsWNCXCZOGPeY43npJTKg1m7v6TGbbAPUYnKCzbCXEzFXgxGIruQZkrU4trpZ7VOpo5gtM9dYSfe46F" +
            "CKTT/k2TiWcHV19Ip7/sgYsXCgqaDyyV1J6nM5UZuXBT8dYK9zLbSFDE0qMUBxyTWrlebEfXRr5ezL6PrGqCm0RCZ0bLZqSW" +
            "ynKIFxghkA==",
    )

    /** `I.CA Root CA/RSA 05/2022` (DER, Base64), SHA-256 d279c01a12e8dd9a…; jen testy (docs/37 kap. 6.1). */
    val KOREN_ICA_05_2022: String = "MIIFwzCCA6ugAwIBAgIEBfXhAjANBgkqhkiG9w0BAQ0FADB4MSEwHwYDVQQDDBhJLkNBIFJvb3QgQ0Ev" +
        "UlNBIDA1LzIwMjIxLTArBgNVBAoMJFBydm7DrSBjZXJ0aWZpa2HEjW7DrSBhdXRvcml0YSwgYS5zLjEX" +
        "MBUGA1UEYQwOTlRSQ1otMjY0MzkzOTUxCzAJBgNVBAYTAkNaMB4XDTIyMDUwMzEyMDUwMFoXDTQ3MDUw" +
        "MzEyMDUwMFoweDEhMB8GA1UEAwwYSS5DQSBSb290IENBL1JTQSAwNS8yMDIyMS0wKwYDVQQKDCRQcnZu" +
        "w60gY2VydGlmaWthxI1uw60gYXV0b3JpdGEsIGEucy4xFzAVBgNVBGEMDk5UUkNaLTI2NDM5Mzk1MQsw" +
        "CQYDVQQGEwJDWjCCAiIwDQYJKoZIhvcNAQEBBQADggIPADCCAgoCggIBALI/FKJKQK/bDCQ4rD4u2Y3X" +
        "3Zo4vey4yPbde1t0CRgVlZnR1y5inR4vB41NFBxi/QOVsos0n68i/Ap2yI8TJWrOTxKCo6gELj1H4cL7" +
        "zJ4XrheMdbQZ9bkM3j5jbg1dg1fU+zjmQjLPJbQyk9sImf/eq7x/hjPsNr1Uo2Mz1XBa6KY7Svmlx2Bt" +
        "+P22IptmGAgANpZO91s5TwfHXBJCUSG5s5xr/CdKd/AeXAlh1d7bcfhjkBEMyaAcILqK/TKOh9L8rFKt" +
        "94s2a98qPXFKIh5fof/qp6hzlIGrnJMibK0g8uEJGv9vqQgdECQ4tJfAF+b2vAFHtYsrBEbH9uxYmu01" +
        "SKa0KK5XzVvpvHhdm6AnEPG3wSnkKnoteITnS765oxryT6xz9c+E0sO+B3Mau8bdHUUOLwc0Mprn17es" +
        "gEyGFaivx21NdKRh7hrBoEqTgo4jrS9C+ipqM1x+jbKudDxDG7rv2GQOnJkHctxkUSEh7clq7rrwetU1" +
        "A/x4Udr2EC+lOhEhse0FS9ffLsux1NpyJv4fEr1n+fg/P4CzrowIpiB+8UTPBAkFafjbUFkLQ5GdNZMk" +
        "AbkyVBZSC5HdBA9/JmHT/I+lgGzQVUwaL6hba2W+Li3bQB04o6OXj9gLWjmqdSHEiYB9qWXN/dXwPgRw" +
        "mJyjaBr2syfSVjHo6PZnAgMBAAGjVTBTMBEGA1UdIAQKMAgwBgYEVR0gADAPBgNVHRMBAf8EBTADAQH/" +
        "MA4GA1UdDwEB/wQEAwIBBjAdBgNVHQ4EFgQU+87+8S3hiIuKF0aIaqm67qoibOcwDQYJKoZIhvcNAQEN" +
        "BQADggIBAFnSddf9L7Ll0uqS+B5+t4vG9c0FigKTOqbal7dfZTbzlxLmd2lMT+97FAkcb7KaXpzSW3of" +
        "w0/4yqRxS2RHYwKGzcetZPBho33tgWd+Sq4WB8vcYSpFwnwg7SCFKMNbIQskQJoyLHPQAeEZ6NZd4Tsn" +
        "+UfRvvuKpHCakYXiw2SNRZrWfwCkmEpECc2wjQPqcwhpuw4POYHdUFlehLVsJJvVRrT8cjuarM86G5RF" +
        "NUN3mt9o7cAtlRomkbZwHymWkkyTDP0wCanfu09krPdxiHgj9Ti5y+/H6+akmSWuwARvwuY5y47Sxv4e" +
        "0Icc4HJyzZLduzMMGLn93gVe5SXC6ika3wp2fP+FakFYKUlFO8hqUVSl6Mx+rmzzhsCP2B5cSLFpxdQe" +
        "omZEh7EZ+rxpb0wE0y9MR7ebn1NJHdoRouq+T2LYR5faoXH6EAh9GFnp8WpTnqogZiYouakkwjUnkpD7" +
        "7nSF0vaUHbiXOPDN6IujHRlT3bTlJu5u/pNg3wJfEP7Dfh5EDvcSsNT8cTZU9pzoqgwQW/7jJ5jjILRQ" +
        "vNSczzUrKstlu4D2iRYfEo7YmOYWH/KH6n2FJkrZV2L2lxpwrVZz/DCjK6qklzSHBTDguFZ6JcNaPPlu" +
        "O21Zr2CPXwm5JhBwqzyAcF4/c7+vXjOtwYGxiLmIq1RZUjtQ1iJz"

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
                "RENDQXVDZ0F3SUJBZ0lVQXMzbEUwM1hmVDZ6VmI3SG5Pd1VId1plVFA4d0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUF4" +
                "RHgyZGRlMWsxVjVmT2NNMDhnQldzdE9acFluRUU1Ylp6YUM3NDVhVTJMMWdweG1xaFVvd2I1OXJzNklCUlJzZXFUNDRVYUVT" +
                "Z3VEK2kvUGtqb1VCNVR4THZWaGU4dzMyZzVKQ3MvWTZ2c3JzTWdycEwyZzlGWTd1K3ZnZEJ5VzUvcFZ6ay9tV3gvdW1XY2Rs" +
                "d2xlckU0WFMyL1VVYmpiYmZxUVhMcWtIZXdIMnN2MGpBTDVMVEx6SFVGUHdZNG5NR0IrSGcxaDdQRGlveVE5N2ZINDJmTk5X" +
                "WngyQVVMdzZRdW9yNmdaNVFqYmNOaHRVQkRVdERhUEFLTTJwVVJ5bmhZb0VSMDVBYm1jbDhTUTV0RUVhQ3FDNEJhME1XbnFF" +
                "eGZmT3BRbUppeCtsYUY2cmgrdmpDN1htUisxQjc3MG9DZGZqbHA5QkhPOTQ5aTFmT2ZUbHdJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCVGQzakJhdWNmb0tWVzFpSmF0TC90ZmorV3Ni" +
                "VEFmQmdOVkhTTUVHREFXZ0JTc3lGWVhlMGIzUmVuU3pQbzJObVo3ZTVkc0NEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFCMnk4REhjQ2VNdGxhdEd2TysvL2NVS1Q0SDFjNWZrTWxWL25VSGxDa2YvN1hBRk9tVTEwUzhnUEluNkl5a2JwdHNG" +
                "VEJORDJSSlR1dmNxY2FCOFdHZ2pETEI0QWVuZFVSQTRPMUU1dUJ3M2R4V1NwTDk0bEp6dXc1Zy9WYkV5K0pvMmxRVmNuK3BF" +
                "UjNsRWlOS2RldklPbUE1OURLMWpKZHpuYktpdFN4K1hZL2JoUG8xcXNsQjFwMGg5WnY1OWdrTUVzVzRFQkV0TVREcGMrRGRL" +
                "eWRkNW10V1ZXZzRYaE1SNVEvNkNKakdmNzhQUVlBNDZ2Mi9hVGFoSGZnb3hnaHVpaGNyR3pKUmdsL0FRVUI3bXhuaWNvaWRU" +
                "YzJNZEtkVmlXUVFyT21KUGVlWGp0VksxSG41WjNjNStCM0tkL2ozL2NRUmh4WUpnZWdIOTQ2ZnFCRXg8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT51UjVNSGJzZ1pDWnBkYWhsdEVYNTY4MUwxdm9IYUpNOFc1dG5a" +
                "cnl2REoxYTBwWVRBd3dJVC9VUHVON1JSZk1JSXllSEw0UCtzazN3eUZ3UW5QRmNtY1RZYXhhSWV5SHArUzg1YTJJbGczUlox" +
                "b2RUcDlTa24zOWE1UnRhZVA0UFZKS1ZZczAwWmVka2lsNXYxMGJmNXk1SGo3UzNBR0dlY1JLSzRId1UxbVhBVXZZdFVxNlAx" +
                "dWJPZkkxN2E0bHBSeiswYzBHWWJwQlI3N3FNdUZNa2hvTUxOR1R5eklrRHZGNGR2SUVXLzlhNXl1VE1kSGhjYkJTS0lnL2Jt" +
                "clNNdThzVUtaV2lBWGQxS29qQzZyQmR5MXZNdUE4WVNxZ21RcmJIblpJR3lWZlFmVkRHa0tWbTUrdXo5dDFlc3JJMU0zRE9j" +
                "Zmh2YjNHejhDU3FIR09ha0E9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "akNDQXVxZ0F3SUJBZ0lVYVFmWnRZNERNaldlQTBZQlZUNWl3d0RHdytrd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZd3hO" +
                "VEF6QmdOVkJBTU1MRk53YjJ4bFkyNWxJSFJsWTJodWFXTnJaU0I2WVhKcGVtVnVhU0J6Y0hKaGRtTmxJR1JoYm1VZ1JVVlVN" +
                "UXN3Q1FZRFZRUUdFd0pEV2pFdE1Dc0dBMVVFQ2d3a1IyVnVaWExEb1d4dXc2MGdabWx1WVc3RWpXN0RyU0RGbVdWa2FYUmxi" +
                "SE4wZHNPdE1SY3dGUVlEVlFSaERBNU9WRkpEV2kwM01qQTRNREEwTXpDQ0FTSXdEUVlKS29aSWh2Y05BUUVCQlFBRGdnRVBB" +
                "RENDQVFvQ2dnRUJBS29VVWJsZEVzSjVkTDNRVlE3MTZocmcrcFd0MHlnZTRMd1A5TmxFYmg3R0kvdUhxbnRuaTQwTXh2Ynp1" +
                "T254NUJGZTdRVmg4a1VQYWx3Z1QrSytQdklWc3dlRE5TSlFrTVNoM2t4RGZjalFrYjFTMlpkK1l1MWliZ0t0bGtSdkVIdit5" +
                "dy9xM1lpMVBoVEE2Q1JyS25FOEQ5RlhnNHpkbmp6TWVoVE52dDhBd3pkNFlRVWhMMmtMa1VmUUpKaFB0RWZwNjcxU3B4ZnBl" +
                "dWFIdTRreUduSGhwQlhWcDJ0T0ozdnRmT2gzbG9OV1RsMDFBSndJeGtOQWkrMkZrZHVMSFdYM29iamtoQ25rUEkzeG5vVk84" +
                "ZlhvODU2d2tqTE5GY2VrbTRVMzVpOHgyWGV0anJ4UUpsY0g5amlxdDFua1VTRjlUZTJPLzVvbXFXbkdJTFFIbjZzQ0F3RUFB" +
                "YU9CbVRDQmxqQU9CZ05WSFE4QkFmOEVCQU1DQmVBd0NRWURWUjBUQkFJd0FEQWRCZ05WSFE0RUZnUVVRcmg0Nm0yRHk1eFEx" +
                "MmM0cHNtaFdzTXZYOTB3SHdZRFZSMGpCQmd3Rm9BVXJNaFdGM3RHOTBYcDBzejZOalptZTN1WGJBZ3dIUVlEVlIwbEJCWXdG" +
                "QVlJS3dZQkJRVUhBd1FHQ0NzR0FRVUZCd01DTUJvR0ExVWRJQVFUTUJFd0R3WU5Ld1lCQkFHQnVFZ0tBVWNCQVRBTkJna3Fo" +
                "a2lHOXcwQkFRMEZBQU9DQVFFQWRkYmVTZ3Mwb2VKSDNMMnYvbEhZNEtsWHJwUmJMODY1a0QzaUl3Q0hwa3FObWJsbWdvcWQv" +
                "UFZRYjRDZEV1Mm1oT0ZMNC9mYTFzMXJuVk95eldVUHZXRmJLRzFNclNPK3k3KzdqdVJNT1p0ZWpsNFR0NDVoaDhGd3Fxc3Vv" +
                "RFZ4TlZqQktrdEZaaUhZUmYwSGJvQXJsbGgrN3RaUVhxS3dLVkNNVGI0Z2VrM3BZbk9RdWFZTFU3Sk1OdkI3RXE5bzVhMFFz" +
                "QXNmNDlXQ1k4bXdaSnEzZzdFckdQRzluMGlWMFFkUVpkaVRBUmdMWEhWS2ZRSEgyaFJlSHdObkVHd0tzTmpTZ1p1Sys3S1ZM" +
                "UG12MktsWVdyVmNvSXY1NllldzNNWkpRQ01uOUlxRkE2WVpIdU02YTAwYmltQnQxVWdKQ3N4eVN2dDlqdVdvYlVOc1AwWUsy" +
                "QT09PC93c3NlOkJpbmFyeVNlY3VyaXR5VG9rZW4+PFNpZ25hdHVyZSB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC8w" +
                "OS94bWxkc2lnIyI+CjxTaWduZWRJbmZvPgogIDxDYW5vbmljYWxpemF0aW9uTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3" +
                "dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgPFNpZ25hdHVyZU1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93" +
                "d3cudzMub3JnLzIwMDEvMDQveG1sZHNpZy1tb3JlI3JzYS1zaGEyNTYiLz4KICA8UmVmZXJlbmNlIFVSST0iI0JvZHktNzNl" +
                "MTdkYjktMDViNi00YjRkLThhMmMtOTg2YTYyYmNkZWZiIj4KICAgIDxUcmFuc2Zvcm1zPgogICAgICA8VHJhbnNmb3JtIEFs" +
                "Z29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgICA8L1RyYW5zZm9ybXM+CiAg" +
                "ICA8RGlnZXN0TWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8wNC94bWxlbmMjc2hhMjU2Ii8+CiAg" +
                "ICA8RGlnZXN0VmFsdWU+Wk1vTnVtNFBBdW1BWitoZkVqMUVjeE0xUEpMb2taejZFd002MnpHV1lpdz08L0RpZ2VzdFZhbHVl" +
                "PgogIDwvUmVmZXJlbmNlPgo8L1NpZ25lZEluZm8+CiAgICA8U2lnbmF0dXJlVmFsdWU+VlRkNW00WkJra0l6TjgvaTJLTUZK" +
                "QzdpQllOOFRudEthODMrTDdtamNwOFdzTjMwNnJVMnVZdUJtRHpoTThRM0NQcEVFazV1WVMyNmVPYVZQSkFMcGErQy8zbFJn" +
                "VHlUclBQczJTZExSajMzc3pmUS9uWkM1K051Sy9HY3Z4T2VEOE1RZld1eVdpc3pXS2drbFI0dEZ0SzNiaDY1UlpnbXRsaGU1" +
                "QVltSW1lblFqcGtUQXVWSGNJODBmY2NtMktWajVXVll4OExCREoxNWNsVVJwQXFOZExLYWlGVWRTb25iVFdRY3BpblJucW11" +
                "STU2bG9KUWtub0k0TDBOL1RtNENQMlVNT0h4MVRvd0t1L1BSbXRERi8rMEJZS2JMYTBqM1hmc1VmM2xvWWJzU0pGLzI4M1E2" +
                "aFJRVUpzWFJNdWp0WENwdmpzVzZMbFZZLzg5YTJoTDRnPT08L1NpZ25hdHVyZVZhbHVlPjxLZXlJbmZvPjx3c3NlOlNlY3Vy" +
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
                "RENDQXNpZ0F3SUJBZ0lVY3E5cmZvMTB5Qkl5VDZnTHZiT2xRVGQ4ZjNJd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2F6RVVN" +
                "QklHQTFVRUF3d0xSVVZVSUc1dmRtVWdRMDR4Q3pBSkJnTlZCQVlUQWtOYU1TMHdLd1lEVlFRS0RDUkhaVzVsY3NPaGJHN0Ry" +
                "U0JtYVc1aGJzU05ic090SU1XWlpXUnBkR1ZzYzNSMnc2MHhGekFWQmdOVkJHRU1EazVVVWtOYUxUY3lNRGd3TURRek1JSUJJ" +
                "akFOQmdrcWhraUc5dzBCQVFFRkFBT0NBUThBTUlJQkNnS0NBUUVBdjVxL1dWUG5vUVl2OVltdm9oUlZhNlBCcXpBZkFtUkM5" +
                "QnFZWTVleFRJTTBrNU54QkZJNXB4L3k1bWFXaHl5NUtWK2JEMVIyS3lqOUdLanFqM1JhRmYxR1lNcTdSRXpYSmZFL2xWMVhG" +
                "SXp6TEFzc25qYlk2eXN4TWZITVFFdlNIa3JwR2pVQ2xkNVltR3E3SE9VcFlJb0RuYjF6cmthMTJrK21LamJhVWR0d0VqSVNV" +
                "YzNhWE9JWklxZThOQS9UcGlPQTdIN0JaRlR6cXk2bmZSeVdFM2VlZEYxVVJ0aCtYdml1UW5Ob0ZrcWRrekxBa2NHK0xLcC9u" +
                "ZlRkN1lTaGlUeHpKZGhKUGxKUlVBYnh3V2VUQUlsQkRob0lGRXJYVGdqRVFScmltSHBnN0J5dFZOZkV0VXNnbVAzMFRvZ2J1" +
                "K3ppUjNzUTQ4aGgzNEwvWWh0Zjh3SURBUUFCbzRHWk1JR1dNQTRHQTFVZER3RUIvd1FFQXdJRjREQUpCZ05WSFJNRUFqQUFN" +
                "QjBHQTFVZERnUVdCQlJFTStqczlsM3E0dkRONFZ2WTNlQ2pwZVk3bkRBZkJnTlZIU01FR0RBV2dCU3N5RllYZTBiM1JlblN6" +
                "UG8yTm1aN2U1ZHNDREFkQmdOVkhTVUVGakFVQmdnckJnRUZCUWNEQkFZSUt3WUJCUVVIQXdJd0dnWURWUjBnQkJNd0VUQVBC" +
                "ZzByQmdFRUFZRzRTQW9CUndFQk1BMEdDU3FHU0liM0RRRUJEUVVBQTRJQkFRQ3JoNmo3Y3NobklLckhmT3VEc0JjaWVaY283" +
                "bVFTZ3pSNjZJV2h0WDhtbDIxWmRDZFNMejJqd0xFMkR6RTNEdkRxSTVyTGN1NzhkWURVZ3cwcU52UjZRZGFUcm9nZ01OLzJp" +
                "VEtkcjJaRDJkL3VEa1p5a1hyN0piand1b0pEVnE1ZVI2LytSTDZza3RtTUZjQmFCYlVkOXN5a2NVWFVOcjNiMkZDTXZudFpr" +
                "V0ltQWo0cm9SQXhobUw0WnNITEtVQ2lvNnA1V2hWZTd1czlPdFhLL0NzdlNBbVliZkFrNzdMWFdtTG01YWNsR3JWZFZmeGZO" +
                "aVd5d1RVWmtESVAxQWxzWkI3ei92ZStLbHo2QVBodlYwMTZBTHl1UjZsc29YN3RITTloNFJVVWlzQzQ1cjFRT0NIdnlZTHBR" +
                "My9yZkJReDVXallNd1FzZkl6RldQNWRLQW9uPC93c3NlOkJpbmFyeVNlY3VyaXR5VG9rZW4+PFNpZ25hdHVyZSB4bWxucz0i" +
                "aHR0cDovL3d3dy53My5vcmcvMjAwMC8wOS94bWxkc2lnIyI+CjxTaWduZWRJbmZvPgogIDxDYW5vbmljYWxpemF0aW9uTWV0" +
                "aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgPFNpZ25hdHVyZU1l" +
                "dGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZHNpZy1tb3JlI3JzYS1zaGEyNTYiLz4KICA8" +
                "UmVmZXJlbmNlIFVSST0iI0JvZHktNzNlMTdkYjktMDViNi00YjRkLThhMmMtOTg2YTYyYmNkZWZiIj4KICAgIDxUcmFuc2Zv" +
                "cm1zPgogICAgICA8VHJhbnNmb3JtIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4j" +
                "Ii8+CiAgICA8L1RyYW5zZm9ybXM+CiAgICA8RGlnZXN0TWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAw" +
                "MS8wNC94bWxlbmMjc2hhMjU2Ii8+CiAgICA8RGlnZXN0VmFsdWU+Wk1vTnVtNFBBdW1BWitoZkVqMUVjeE0xUEpMb2taejZF" +
                "d002MnpHV1lpdz08L0RpZ2VzdFZhbHVlPgogIDwvUmVmZXJlbmNlPgo8L1NpZ25lZEluZm8+CiAgICA8U2lnbmF0dXJlVmFs" +
                "dWU+cEdnbXVVU3NaK25rWmVNNzM5TjVmeHN1TTFaUnozMElTcnFqZkU2SHVxbzF0MGM2NXhrMXdZTUZPRzBUM0VObG5Memgz" +
                "UFo5cUhGdjJEMm5FQzJKa0NVVEhxRmFhdTQ5ZWoxZEJEY3RIT3ovTUZ3blJ5aFB3Y05EMzNIa1ljTnFLTFZZSTliVjgyWVZK" +
                "ZVExRWY1U0txL2dRM0QrdUVYQzAwUGt5SGlweTZSc2hkV3ROb0lmZ1ZJMkhTT3YzN2ZtbGhWSWQvOUI2V0EyUzB3aU9GVkI3" +
                "WkFjL1FhdXp3NmNsV0EzQkxhbUVxOEZSTktOQmFLc1l1S3kzZnlxTWVrZE5nenRhMzlSbGhpZFlocDZEMUpzT3JJdTZNeTE3" +
                "ckFFZyswYm5rNHAyRFlWdjlVTzhqYitOWncvQWhRSGxNMTNENmV0ZVlwVzkwQ3BkeHpDNU1oRjJRPT08L1NpZ25hdHVyZVZh" +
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
                "RENDQXVDZ0F3SUJBZ0lVUlRMS2JTVDRVbGdXS0NYZmtOMVNEOXdUTmYwd0RRWUpLb1pJaHZjTkFRRUxCUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFv" +
                "ZVZBbXJTQ0l2akJJcFF4eEtYdmFDdmpMYlNOclZBMDZaakJkOXROSlZScXFoYlBaVmM0SktmeEl3SlJ2eWFvQVZBbmtUUmI2" +
                "SkFaMlVwZmI0RUtkNTRDQnlUMWZtUVZadDQ4S1hSS2lZZkJ6MGExdDc4OUFua3JmMS9RcUJnM2xGb3lMaDNHMm9DRFFUL2pC" +
                "VjhTY1orYkQwMytuUjE4UDBpWDFlbE10ZDNoTkl0Vm5vYzFkd2lHZHFBVzdmMGZYQ0FNcERJREU5SEdDWFBDT05DTFFFc1Fw" +
                "YjJyeVQzd3A4VzZXdUl1U2Y3ZGFUb2tlMlJtZlN4Z3JHVHZaWlBMTituUWNwUlNrY1BPb2huTjNNUTFaY3BKeFByMlY5aEZj" +
                "bzdla2dvV0s5NWZQZmtqMWJIVzQ1M1ROdDl0a0tyckFMNkRWL0dLOEdIN0tvVUtQd0ZaVndJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUTBVWVp0TitkWWJXbms2RUUreGNiK1B1RHha" +
                "ekFmQmdOVkhTTUVHREFXZ0JTc3lGWVhlMGIzUmVuU3pQbzJObVo3ZTVkc0NEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkN3VUFB" +
                "NElCQVFDTWNPQVpxSS9NWm1PVHB0Q0pwaWlmUnFGeFdRSUdGK1NIdzY1WDAwWDArblNlVEROdHA0SmJXeWVTbFBLUkgxM0pj" +
                "NGk3MFFyc05PUE42VnBpVlpBMzd3SkRZTndQczJ3V2YzalFLZithaU4wSVVRRFZoNlYyVFN4RGtjUHBnbzh2Y3lQcXlmeGV4" +
                "ZGloTk5SbllEOUxlaXlQZUd4TVdsWGk2VWpIMHZpK1pkSjdWSFlmVFZHSWZTWkdMeEttOWFERnhEK0JYQXN3bVBaMW5oSGlJ" +
                "SG5wcStvU2tDbzhBZGhKZzNFNmZpaXl5SHI5dmcxV1pJb3JEaTRPcHdOQ2hNVEtqTW9ra21GdjMxbXdYM0NLVjFHY1J4YXJJ" +
                "bVJnMEg1T3VqcGZ3V3VmM0dNZ3BPZzNSL2t5bVJSU1JWcldqNmFmNVhKcGI0d0pJKy9MbktzN1lYa2Y8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5Ec1lDT2pkNzBsTmpFcU8rZWlMNk9tMmdUSDR5OWd5QUM3NlQ3" +
                "ejJEK2lNWmUrbDdnUzd4MjJMay9rOXNDOGNHclVkTVVaVDEzWkhaLzRJYUhYNmFuemtab05vb0lGeUxXTmpoN1d0a2ROWE1U" +
                "YXJmNTQ0WGw2MEQxVkkwRHMwdmlpZG5WblduT2RpN2JuVHpuQU56VDZ5WU43R1JxbWNDbGxaTGtCYnl5a1c4ZHVRNlhYeXVD" +
                "K0VYZllTZk85ZVdSQTNRV3dJT2tEWXQ3WnB5UnVjR0dkbi9QUUhtTHd1YTFnSFpWanVqejVsemQvNFZpR0EzTlh1dk8xSGpR" +
                "dGJSaGE1aFk0RGZ0cVpKVk96Yk1LbHNqR001QmcyUEhuMmxScUEzRlQ4aXo2OXVjOW1XQjUrSDF0MEROZ001MExzWEVqYjRi" +
                "c0UvR2dQUU5sTHJuNlZrd0E9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "RENDQXVDZ0F3SUJBZ0lVUXh3MlY2TlBOTE1lRWo3WTV5bW1BWWVRNXhNd0RRWUpLb1pJaHZjTkFRRU1CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUF1" +
                "OFdDVHlrTEcxYktNTnFMSS9lMm9QUnd1OENwVTAyb3ZUTndSeGFHQWdZRlFuSit5WTJjSmRXZmFBS2VhY3hNbngyZDJVZWpU" +
                "T2tUWGFKeUVvLzFJakFOZVBGRlBwQnlQWlNwYkJqanhBM1VodGNjVkU3WjlqL1M0SUpTNzlZSmlRWFh6QnhJYkxId0Nzb3I2" +
                "SnpjVWQ1dytGQlVGZHNJNTBLdXJoenpiS0xjSFRVQk1rVUlMcHBad3Z3WTE5VFFhNnkyNk5Ja2ZldnF6V3Vnbm4vKzY2cUc5" +
                "Zmgrc0IzTWEvQjNxK2JiK245TmsvbE13MFJrc2hXbVdFOXVGeXRybkFPVkIzNDY1S0lER2taVkZ0VkFGZEZBWDllamhCdXUv" +
                "NWpsVnVSYzRkeVQzSVp4R0V0V3cxUzFNN2l4dW1Hb3NlU2c5OHVEekExclRGT0JDRmdTelFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCVG9mUU13bjlmMUszbGkraDhTdXFkZFZheW8x" +
                "ekFmQmdOVkhTTUVHREFXZ0JTc3lGWVhlMGIzUmVuU3pQbzJObVo3ZTVkc0NEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRBVUFB" +
                "NElCQVFES2JkM056UWNUU0Z3UEFaT1VIZVdRZ3FlZmU1QVNITjg5MnlPaWMrbXVTdDM4SHkxWEJrQ0pMUGxaRkY0OWhkRFlU" +
                "ZXE0OWJiMGFlSjFjSFIyZWxpSnUxamVOb2JNbi9QWWtzbWVXYnpZZ0d1UmlQTzNnUHBQUXN2RmdPeVVITGJ5dkR5ckNiMFVH" +
                "Q3BDa0tzUFNNaDVsNFliclM2bm1GcnBsTDZYVEtiSG1XTm45SHdMWTA5eldUWEYvN1VvTHJRY0xyMFUxdU1hK0FCRjBTTyth" +
                "alRZWTB5aExMUkdOS1J5SFdHZnFkTHFxaUZqMHpuRzRJTWtEcmpmZEVXSFkraC9LdWFzSVVwbmRkckliOGs0a1RyUGVqRzhG" +
                "aDRJWnBpTXBXUlBwVlJYUTF2TC9NWTZsaGpZeStGNUZxcDgvZml0NTJGTEZIYlpnUlhucUxidXdWN0c8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5YS2VpbDhrSVNsV1lzem0zWTJKcURQanYrbUZ4TkpZNTZHd0J2" +
                "NDl0Mk05T1BUQ3lzVFRBOUNIOFFCd0pramxXQ1VBZjBpQnphWTEydzNDWHFENysvdis2c1YxaFdUN3V6NTZxb0NlakpodGdC" +
                "anJsbmwwbzU1Y2IxY1VuK2k2eUZvdXluOVpJY2dXNGNJb0FXSjJ4MmxSN0ovU1ZDenBXcjNBUEpEakF1U0lrQ0tSTTMreDNs" +
                "aE5LY1ZDMjBKaGs5T0RTS3ZRMXpiZWpVQndkeHhSblc3eGtCVDlTZitzV2ZwazFzKzdzYk92T09lVmVGWXlJRGZqSjcwdkhx" +
                "ZTVJeDQ5emlnZmtFdHlyTThmcXpzb2NLcWZaSklZajZDQjVyby9CVjFlc1JsN2htUzIza1Q3SGFncWxNbDRqcmN5Um9CN25Y" +
                "bi9Bb3FzNVJEb281NlRpNmc9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "RENDQXhTZ0F3SUJBZ0lVTkpyazNpK0pBM1NZK1RkZ2V0Qzl2THBCdzcwd1FRWUpLb1pJaHZjTkFRRUtNRFNnRHpBTkJnbGdo" +
                "a2dCWlFNRUFnRUZBS0VjTUJvR0NTcUdTSWIzRFFFQkNEQU5CZ2xnaGtnQlpRTUVBZ0VGQUtJREFnRWdNRTB4SERBYUJnTlZC" +
                "QU1NRTFSRlUxUWdTUzVEUVNCUWRXSnNhV01nUTBFeEN6QUpCZ05WQkFZVEFrTmFNU0F3SGdZRFZRUUtEQmRUV1U1VVJWUkpR" +
                "MHRaSU9LQWt5QnFaVzRnZEdWemREQWVGdzB5TmpBMk1EZ3hOREU0TURsYUZ3MHlOekEyTURneE5ERTRNRGxhTUlHQ01Tc3dL" +
                "UVlEVlFRRERDSk9SVTlUVkZKRklDMGdjR3hoZVdkeWIzVnVaQ0J3Y205emRISmxaR2tnUlVWVU1Rc3dDUVlEVlFRR0V3SkRX" +
                "akV0TUNzR0ExVUVDZ3drUjJWdVpYTERvV3h1dzYwZ1ptbHVZVzdFalc3RHJTREZtV1ZrYVhSbGJITjBkc090TVJjd0ZRWURW" +
                "UVJoREE1T1ZGSkRXaTAzTWpBNE1EQTBNekNDQVNJd0RRWUpLb1pJaHZjTkFRRUJCUUFEZ2dFUEFEQ0NBUW9DZ2dFQkFMSEha" +
                "Qmw2a1RWV0tVU0Nxb1YzZkRRNW1sSGw2WENtVE5qL01BMkVQeFJSNE5FOEFCNWtTZGdGWTN4RVFtZDV2WVVMNFlFWVIydlYr" +
                "c1d1cnNIcllSeTl0b0pzVU5lU3VHNWpSc29Ec2loZjdjRGxCLzJYZE51WUtvZml2OFBHZUgzcFE5dExadWlZbmk2WHZIVHl0" +
                "Vk91YXJhZWlkb1hBcGRWdW9mZ2JDM1pGNFpuQitvK01PVlQ0eEJTUnViUUpZOTdua00wOXBTbFV3UzhqWlBRR3ZScmQ4Szlj" +
                "MjFScVhLNURPeVo2WGNEdnNpU1c3Yk9ya003UHJSdENLaTZjT2tHZXZQaU5Xa1IvK0hkVmpBZnBvU2FXZTlvTm42TU8yTG15" +
                "SjFNQmcrRUQ0RWNpUGRSdWZmMEprN2hpUzJSQ3RNUjkvTkEvN3JhbTQwNk8rVVVLYmtDQXdFQUFhT0JtVENCbGpBT0JnTlZI" +
                "UThCQWY4RUJBTUNCZUF3Q1FZRFZSMFRCQUl3QURBZEJnTlZIUTRFRmdRVWhDWGJDRm9pNXE0bEZkTzZJeTlTZDNGY1Ewa3dI" +
                "d1lEVlIwakJCZ3dGb0FVck1oV0YzdEc5MFhwMHN6Nk5qWm1lM3VYYkFnd0hRWURWUjBsQkJZd0ZBWUlLd1lCQlFVSEF3UUdD" +
                "Q3NHQVFVRkJ3TUNNQm9HQTFVZElBUVRNQkV3RHdZTkt3WUJCQUdCdUVnS0FVY0JBVEJCQmdrcWhraUc5dzBCQVFvd05LQVBN" +
                "QTBHQ1dDR1NBRmxBd1FDQVFVQW9Sd3dHZ1lKS29aSWh2Y05BUUVJTUEwR0NXQ0dTQUZsQXdRQ0FRVUFvZ01DQVNBRGdnRUJB" +
                "QjhYaTdyYm9lbmtZU3hDbWh6UTM1Y0hGV3NlREhQNkpwUVk5bWg0NEJ4bGJ5M2pEY1k5Z3V4RDRyU1VWY2p4V2NOVkNhKy9B" +
                "cjJQYktldkZ4d2wyT0xhTFVCK1pVcE9aSHRoenBlK2NzbEdXTktrcmJvakorQ0p5RCtNMmcwWWc0RUp3SlZzQ0tneU56SkZQ" +
                "T1dXeDFubC96QXR0OFJWWHUzbXRSLy83TGNLS29sUmtxYS9mUnlGbWZ1QUc3bi9QOWNJSWpWUFU3VFUwc3M4NmRqcWdqSHlO" +
                "RTI0ci9DWU54ZnorWTcvbFFBRi83UTIvbmFqbFhMd3FEV0JoVGM2ZktVWWZyR2Vlb1FUd2ZKUDBJNEE1d2IvbkxnMjByVzNV" +
                "WFEzM0xGS3pRQlQxT3R4dTlnYy8xY0NmMG9PdTRiYUk5RE9jcyt4UGZ3NGkzUUxuRE0rRGFRPTwvd3NzZTpCaW5hcnlTZWN1" +
                "cml0eVRva2VuPjxTaWduYXR1cmUgeG1sbnM9Imh0dHA6Ly93d3cudzMub3JnLzIwMDAvMDkveG1sZHNpZyMiPgo8U2lnbmVk" +
                "SW5mbz4KICA8Q2Fub25pY2FsaXphdGlvbk1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1s" +
                "LWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1cmVNZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3ht" +
                "bGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+CiAgPFJlZmVyZW5jZSBVUkk9IiNCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJj" +
                "LTk4NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAgICAgPFRyYW5zZm9ybSBBbGdvcml0aG09Imh0dHA6Ly93d3cu" +
                "dzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAgPC9UcmFuc2Zvcm1zPgogICAgPERpZ2VzdE1ldGhvZCBBbGdv" +
                "cml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZW5jI3NoYTI1NiIvPgogICAgPERpZ2VzdFZhbHVlPlpNb051" +
                "bTRQQXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZaXc9PC9EaWdlc3RWYWx1ZT4KICA8L1JlZmVyZW5jZT4KPC9T" +
                "aWduZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPkdMZnZHT2svUTBZNVZsaGg2L0xLT3MvYlpHcG40ODloSVloK0VWQm1H" +
                "SHhUZGNWaDRrcEs3aGI4RWtmeTZTRjJHaVVPdXE0U3UvR0kzVW4xcXRWMjZITWlzbGd4MDk5cXFoOHQ2VkV4ZXdLNS80V2pL" +
                "TkovM1M5NXBEdUs1cnZZUEFKYjE2NzFpNjgweDBITTZNdmVzTTBEYitnUmJYNGsxUnRFOEoxTlpPa1YrTjRDZFVvRjR6ckNs" +
                "dUpPUEswRTFZRU16RXN1UWk3QmJEQWdEWkFpQ2dkaERnVWpMSlRnYldENFdRZ1A5MWNlaktYYWg1Z0FSWWFNQ08zSlpiaGpU" +
                "RGVmZm5ZMXc0UVlqWVViSk9iYVF2MHRYb05LeFZrb250OUhmRzNPbWpuYXFTOEV1bytPQzdoWVpEUVp5ZWhpSkYrVG93Mmpn" +
                "OW1MWHdoK1psb01QUT09PC9TaWduYXR1cmVWYWx1ZT48S2V5SW5mbz48d3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlIHht" +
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
                "RENDQXZpZ0F3SUJBZ0lVY2dUejMyek9iUHFUYVJwTFdKZ2UyUXk4M1lZd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dab3hL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVVVd1F3WURWUVFLSGp3QVJ3QmxBRzRBWlFCeUFPRUFiQUJ1QU8wQUlBQm1BR2tBYmdCaEFHNEJEUUJ1QU8wQUlBRlpB" +
                "R1VBWkFCcEFIUUFaUUJzQUhNQWRBQjJBTzB4RnpBVkJnTlZCR0VNRGs1VVVrTmFMVGN5TURnd01EUXpNSUlCSWpBTkJna3Fo" +
                "a2lHOXcwQkFRRUZBQU9DQVE4QU1JSUJDZ0tDQVFFQW1zVkIxekwvVDF1cEQ3ZnphREUvS1JtMXNkYTBMZ3JpVURJY0pQYUNu" +
                "NitFSXplV1lnRGNVNFJZS21NQlJyOCtsa2JLamllY1h4bE43U09OMTEzNGl6WXphckc2SGZBbC9zeGJhMmRKYUtzR1RXWUpi" +
                "SmhMUnF4alNYcFJCMmpIMlhadFRlKzduYmZOUDc2ZW9ZVUdQNFlVQnQrcUVJYVJPSlE4SUw0ZU5pQnlud0R5NERCNmpKczVY" +
                "MHNlTTQzMFhxaE82L0M3ZldlalB5UzMwc253cEdLcUQ0cXg3ZkMzRFU2UmovTkxQU3Mrd3RaM1IxUjZQZk1WbW1Yam4xOExT" +
                "RGh1UTNraU5vK0txdnkzN2J0WC91eEV5Q3kxRndKZ3libkJFQVRiZGZLZHI4djNrV1hteEhFMUkwQTRTZlFRd0lPOU4vam8x" +
                "RmxJaWRUc3FLb0dnd0lEQVFBQm80R1pNSUdXTUE0R0ExVWREd0VCL3dRRUF3SUY0REFKQmdOVkhSTUVBakFBTUIwR0ExVWRE" +
                "Z1FXQkJRQm5YN1ZJaXQ1VUpIWUpMTDlSVXA3U1JRQkVqQWZCZ05WSFNNRUdEQVdnQlNzeUZZWGUwYjNSZW5TelBvMk5tWjdl" +
                "NWRzQ0RBZEJnTlZIU1VFRmpBVUJnZ3JCZ0VGQlFjREJBWUlLd1lCQlFVSEF3SXdHZ1lEVlIwZ0JCTXdFVEFQQmcwckJnRUVB" +
                "WUc0U0FvQlJ3RUJNQTBHQ1NxR1NJYjNEUUVCRFFVQUE0SUJBUUJXNDJJdEV6WU9xZnJQYktCSVA1LzdiRUlNVE9LbnJ0V2NE" +
                "cHMvQjNSZjAvdG43ek1ZcHpRR1RxVUphdU5ySFFWLzhzZTQrQkxjSnBQN08wZDl2eXJtdE8xZ3hnK1FzY1EvUGNKWGtjeENE" +
                "YVFwbi92S1I3MkNKNURva0hZL2JuQ0wwSmNybkg4LzJXMWRYd001WGxtRU04elVKWkVQVFg2M2FtTm12RHZjMnRvTCtQK2JK" +
                "ak1MaVU5enZvdXdwV1JmZmNnVWc5aW9aT001a1F1eVFpTFpoaUlsMGJnNk9NRVRKMDVrT2JtNW1XMWVIY3RGSHUwVnJGRjFH" +
                "MHFCWmZxSVhkWE9BWnQrK1U1cStCUFJ0TUlxRzNzQlpLVTdOUkl3N2x4djZseXIwMm12UXkxVm54OUQydHNBc3JQbCt6SGhE" +
                "YkVDbllqQng5VHJMd3U3ZkVMbjwvd3NzZTpCaW5hcnlTZWN1cml0eVRva2VuPjxTaWduYXR1cmUgeG1sbnM9Imh0dHA6Ly93" +
                "d3cudzMub3JnLzIwMDAvMDkveG1sZHNpZyMiPgo8U2lnbmVkSW5mbz4KICA8Q2Fub25pY2FsaXphdGlvbk1ldGhvZCBBbGdv" +
                "cml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1cmVNZXRob2QgQWxn" +
                "b3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+CiAgPFJlZmVyZW5j" +
                "ZSBVUkk9IiNCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJjLTk4NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAg" +
                "ICAgPFRyYW5zZm9ybSBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAg" +
                "PC9UcmFuc2Zvcm1zPgogICAgPERpZ2VzdE1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1s" +
                "ZW5jI3NoYTI1NiIvPgogICAgPERpZ2VzdFZhbHVlPlpNb051bTRQQXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZ" +
                "aXc9PC9EaWdlc3RWYWx1ZT4KICA8L1JlZmVyZW5jZT4KPC9TaWduZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPmtkQ0Rx" +
                "WG1pTVB3SDN4ZkhGWGpUK1orV3VOZ0o3cy9HTGRzQmN6SVZ5VW9SY1ZzTDZWNUUyM2I5eDJJMlBkRXBYTGZWQk9aejRoSUtC" +
                "VENWRDJNM0psRXNJc2s3dW1tTlRXdll0VWk2Q1duWWZOVTBnZVphYndtWnFMemRGSHNmdjIxY05IdnVSNU5sRnVQMlhYTTFr" +
                "VUFkU1Y1anVBTjhTcEUwclFCT0xHOGR4dld5SXZrU3dIVTRZbWNYZmRrejJvTWxQVnY2MTR0VGtMRVZDamRMNnBDQmN1RlYv" +
                "b3lzc1A0KzMvbWdEM1JuaWs1c3ZCdkVmNkVBWUZpYmFNRmtkMmo5KzNvbmt5QUN3cExjVkJRaFJacUQzelZwY2tUb2VPMC9r" +
                "V2VwdlJqc0psWmVjQUZka1ROK3hVaW9YYTgxSkt3YUpNaHFUQmNhU1UxTnhQOEVhUT09PC9TaWduYXR1cmVWYWx1ZT48S2V5" +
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
                "akNDQXNxZ0F3SUJBZ0lVZjdzdVgrblBzcG44ZVltSkJWcytzREtycnVJd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2JURXJN" +
                "Q2tHQTFVRUF3d2lUa1ZQVTFSU1JTQXRJSEJzWVhsbmNtOTFibVFnY0hKdmMzUnlaV1JwSUVWRlZERUxNQWtHQTFVRUJoTUNR" +
                "MW94R0RBV0JnTlZCQW9NRDBacGJtRnVZMjVwSUhOd2NtRjJZVEVYTUJVR0ExVUVZUXdPVGxSU1Exb3ROekl3T0RBd05ETXdn" +
                "Z0VpTUEwR0NTcUdTSWIzRFFFQkFRVUFBNElCRHdBd2dnRUtBb0lCQVFDUW8wSHBGcjAzbExRajZ6c1lqWVFOWWpKbFJiUXl1" +
                "eVZBQy9TWDdxUjJwY3ZtMDBmRGNBZDdQbVhkQjh2U3ZNMTZtUlBMeHQyUWRoODVKcS9LakJjd05SYkJxaWFjRGJJajFBYmtW" +
                "dWZ3MXE5Tm4vMWZCak9YMzBHbVVKWVhPR3phZHUrTVVDL3dDR2xHc3pPK3ZQbm0wd2lFcDhHYUlKUE1CbVpUdzVkeG5hV0hS" +
                "UFREc0I5WlorS0hKWTlQU2EwNE9XMHAwWFlCZHRPZWpyZzlXOFlUSlI3ODNnTk52alppVnVlSEF5OEVJU2lwTmxpaG1PeExS" +
                "Q2RhZ0tpL3VrSWpCYWhxSncyQ3JuT0syQjN5TGkyNE90R1B0N1A2S3cyUExVcU1HTStwejZtcVhMUzYyNjl1eVVRak1FODJD" +
                "Q01pV2ZUNEpMWlN3dGw3L0FBOUxnY0JBZ01CQUFHamdaa3dnWll3RGdZRFZSMFBBUUgvQkFRREFnWGdNQWtHQTFVZEV3UUNN" +
                "QUF3SFFZRFZSME9CQllFRkV1NnZQMEo5a1JRYW1ERy9rWlZEWWV4TmtHV01COEdBMVVkSXdRWU1CYUFGS3pJVmhkN1J2ZEY2" +
                "ZExNK2pZMlpudDdsMndJTUIwR0ExVWRKUVFXTUJRR0NDc0dBUVVGQndNRUJnZ3JCZ0VGQlFjREFqQWFCZ05WSFNBRUV6QVJN" +
                "QThHRFNzR0FRUUJnYmhJQ2dGSEFRRXdEUVlKS29aSWh2Y05BUUVOQlFBRGdnRUJBRTdFL1ltMnNERWdmQmVIZ1U1cEh0RVk5" +
                "cVFwWEdJd3htSlhZanNPb3VqaU9wZW01RThONTRGQ01uMGY1NzhuOWhWaE5MZE8vU0pNVkQzdUNHa1lzR1F1dWVvcVNwYy85" +
                "RTJ0VXMwQzVSVzBaS2JBenhlRFlaUGhuOHhJNVphejFBaHlhdnBUZzQzUjZrREdNTFZaTkFsbE5NTldIcGNDS1I2Z2pnS0Vu" +
                "L1ZDdGZPVVBxRTlXZmV0MUV0T1Z4RzQ0Z3Ywd0haZ3BIM0I3WUlCdkc0UEJIOXV0ZWR1eGlJNTlzQjZCMHVkeVZCWGRKV1FV" +
                "TjF3cGNURGRTNDBsOGdTeENCV0JTQkZVQzUraUtJWWExMEFvUUJZSTdya3U0VkIrclNmdnFISHJ1Z0JObDF3L2JPUnd6QTBx" +
                "YTg5bFZzY0JPQ05XTzJEa290RnZxSkxyOWdmWUVFPTwvd3NzZTpCaW5hcnlTZWN1cml0eVRva2VuPjxTaWduYXR1cmUgeG1s" +
                "bnM9Imh0dHA6Ly93d3cudzMub3JnLzIwMDAvMDkveG1sZHNpZyMiPgo8U2lnbmVkSW5mbz4KICA8Q2Fub25pY2FsaXphdGlv" +
                "bk1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1" +
                "cmVNZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+" +
                "CiAgPFJlZmVyZW5jZSBVUkk9IiNCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJjLTk4NmE2MmJjZGVmYiI+CiAgICA8VHJh" +
                "bnNmb3Jtcz4KICAgICAgPFRyYW5zZm9ybSBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1j" +
                "MTRuIyIvPgogICAgPC9UcmFuc2Zvcm1zPgogICAgPERpZ2VzdE1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3Jn" +
                "LzIwMDEvMDQveG1sZW5jI3NoYTI1NiIvPgogICAgPERpZ2VzdFZhbHVlPlpNb051bTRQQXVtQVoraGZFajFFY3hNMVBKTG9r" +
                "Wno2RXdNNjJ6R1dZaXc9PC9EaWdlc3RWYWx1ZT4KICA8L1JlZmVyZW5jZT4KPC9TaWduZWRJbmZvPgogICAgPFNpZ25hdHVy" +
                "ZVZhbHVlPmRvbzVNUFo1dENaK25wS3VETnY3ZGY3bTd1WVI3anJKcGwzb3VpbW15YXN0ZUZUZGpDcUoySUFReVhuNSt3N0hs" +
                "V29oYlNaVEo3NWEyNHpUcldES3F2Tm15d05kbEtpNGhVRTJHRTFsVk5XZC9QbmhSdTk5QlpCdEt3RlJYcEV5NW1GZjZQTlFE" +
                "cmpGOUZVaEpPR2NnTE14b0Izem8xdjgzamZQbWxFYWpNTkdaYTlJMVZkU0NJWG1OSG5aUGUzWTBka29WcmZydGp1a0RtWE5Q" +
                "YTRxRUVhNmcvR0RDV0JJQ3l1c0VVRVdHamw5K3RqNi9DNzJrd3FINDFkMVdOeW9VOWpqemtJU0hvUDBLN28vYUVQcllmVzFB" +
                "ZUpQWEEvU2tqcERTWHRMN25xOHBsdkkzMEllTGVMUkpKWmlsZTY1Vit5djlMYWsrdkg0VGxBdkYyaFAzdz09PC9TaWduYXR1" +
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
                "RENDQXVDZ0F3SUJBZ0lVQ09hazZsYTQ2N1V1Qk1KSmxwZEQ4OUw0eWp3d0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFEwTUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUF0" +
                "V0Z0TjNDTU80TnF5dXBKbENicFFaaHpvVVdXVHcyV1gwMWNPS2p1R3RCcmZTUVc5UUR1djNMRVB5M21mZGxmV1Zta0ZydVl2" +
                "Q0U3eTNJcDhQaTNJTWtmdFpReHJJeFo1Q0JaYkd3ZUtWQjNPZDJTbkdFTFRCbzYza1ppZGxXSnVxTGRaaXpjQ2FLVndTSElk" +
                "ZFhGd3RqVDNEUTd5bGhvV242YlVZUW9ZQXhRYTZicGhWdzF3MGZ3NTFzZmpRaHVoM0JWdVREZ0tSUE1sclZCSldoYUc0U3Vk" +
                "K2g2RmlpeEFtMldPUTBwREpaNGhEOVRmOEFIK1pMVUp4eHArdDhTSWEyQUxzd0FSNGNpSTBjWUZFcFFlSUxHdWFBMHc3ajlv" +
                "cVRPeitJaEZsbkpvZzJ4Z2cyZlVRNCtMNEpkeDV3RGpxbGZBTE9FWng2L2VxNHZDU21KM1FJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUU5SNVByaDI2cG1OakJOemZ1K25IR2ZPa2pz" +
                "ekFmQmdOVkhTTUVHREFXZ0JTc3lGWVhlMGIzUmVuU3pQbzJObVo3ZTVkc0NEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFEajh6bDltREdQU2oxaXZPOVkvNHBTa21qUmpKVzJtOWlhMGVRMStDOFhFKzd3SkJLYld1QU1kcGkzNWducUxDQmsx" +
                "c2VYMjkzRXltZmhkekQ2bllyZ2ZEeE5maG4zQXhhczRsODNVSS9qa3pkNWlvL09NRm9kdGFGMkNuOHRlTzBSbmJ2SG02ZnNS" +
                "Yzg5NmxsTmhiMWpYRHNkM0JSN09XKzh4US8vNjhIUy9WR2lOclFNTGdVY0FJM2lXdThBYXRIcGdSTlEwcXR5dTZoUWVYNXBh" +
                "M0NRYy9xbjhLeGc4UStvUTM1REVyTURCd3dPMmEwMGlUYVJlSVoza3ZWUUJqbG9jR1NjbndKbkJxWENVOG9oajRJS0VqNGxw" +
                "NWhJR2d1elBLS2FGZlNTSGZYSm5SeHgwMG90MFZuMlphQWhUZGNvbGtGWUh3RlNXOTMrOU1NN25rd1Q8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5xSnQvdnZ4WWl2MjRpb2RmODRCYklKUVRudFl0ZFM3eHRlNjgy" +
                "R2JsaUNXNm5Rdnk0RjN5dXhselAwMlc2ay8ySTd0b1BNejQrdTE2MnBCM0t4V2g4c0ltWXlBSWJLYVBsRjFibU1HYTFiV1k1" +
                "VHN3NitUVWMrcnpNWlZiY1ZRWmRKamFCTHhWSkZaYzNDK0Vaai9aVUc2bHFUbUo1U2tVOG1ER3Nrb0RxN0RHOFdKM2VWd28r" +
                "b2dNOWdoVnRsQ2FrRlM4TlNMTUpTY2dwcWl6WllQc285Tlg2LzBpTzd5c0hMQ1NDd1NwSFA3OVd3cFNUZ0JteG9GVS8rTmIy" +
                "TVNlNi9GY3JnbEwyS00yWVNNQnJkS2VEYnhRSkFYU3JRT2xCeGNWMkV1K2pxWnBSZ3VMNENUOUNVY3ZjR3Q0ZXpnVEJsSzN4" +
                "akt6ZzgxcWVRbkZBV2IxYUE9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "akNDQXNhZ0F3SUJBZ0lVQkFtNXIrM29DQVJnSnB5SVpvaTl1UFZXMEk0d0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2FURXJN" +
                "Q2tHQTFVRUF3d2lUa1ZQVTFSU1JTQXRJSEJzWVhsbmNtOTFibVFnY0hKdmMzUnlaV1JwSUVWRlZERUxNQWtHQTFVRUJoTUNR" +
                "MW94TFRBckJnTlZCQW9NSkVkbGJtVnl3NkZzYnNPdElHWnBibUZ1eEkxdXc2MGd4WmxsWkdsMFpXeHpkSGJEclRDQ0FTSXdE" +
                "UVlKS29aSWh2Y05BUUVCQlFBRGdnRVBBRENDQVFvQ2dnRUJBT1VIVFZueTVSU3c4L3J3aEdjZ1RMdlNvUnVRajErUTBpUjVt" +
                "S0UxekJ3T0lyNW9oSUlHSEcwMTRyRWhiWVJpNnlXVmZvMC9pamF5NmFEcURjNmVRRlByWllwK3NDd2kxNFlxVGd3bmJYeXho" +
                "TXQ1Z1FFcjVkZzlyb0R6QnFpZEZXdExJaytQMDgwL3lYUitVaUx6MHVxVjFkTnNHVVRrcDhwQnlnR1pqT3Fyc2pMOWE5ZlFP" +
                "dmJXSlExTno0SnVuZTZua2ptOHlETDJyU3VBa2xvRkFuazJXdndxR3RiNDdCM1hZa3Q2REJ4bEd4aXB4ZTJSQzNKa21JTjdS" +
                "N1haalBCWnZwZ2t3VXR1WHlOYjNKOXZGaDltMEhLMkNQVDZIY21LamF3aS9TT1k1RUtReGN1TWIyNkdTcjA4d1dvUEVvelVE" +
                "VjV0TVRkb1lDdTV4MTEzRXlFQ0F3RUFBYU9CbVRDQmxqQU9CZ05WSFE4QkFmOEVCQU1DQmVBd0NRWURWUjBUQkFJd0FEQWRC" +
                "Z05WSFE0RUZnUVVUSEt3eENsczJLRFJuczBScHArSzA4R3ZyaVV3SHdZRFZSMGpCQmd3Rm9BVXJNaFdGM3RHOTBYcDBzejZO" +
                "alptZTN1WGJBZ3dIUVlEVlIwbEJCWXdGQVlJS3dZQkJRVUhBd1FHQ0NzR0FRVUZCd01DTUJvR0ExVWRJQVFUTUJFd0R3WU5L" +
                "d1lCQkFHQnVFZ0tBVWNCQVRBTkJna3Foa2lHOXcwQkFRMEZBQU9DQVFFQXJtNkZCM1JvVzJzblV0bmJQdkFobkMwSmMxVWtp" +
                "dkVmSkYzSkhLZFBKZUJ0RXFDM2ppUUtCbFlteElIWjVhdG9TMEwvdGdLTFkyUFFacUVtMlM2ZGp0Q3FkWVpMcGVNRGlOeENU" +
                "ZkRXZDNxSncvNXVBR2ZSOURLVzg0Z0ZJUmViK2VQa0hrUU1lTGpTZ0tLc3ZRZWdNVVhsbit5enlrankwYmh0dCtsQTZBSUIx" +
                "S2tDL1pzUHl1LzhJVnJFdXMrOHMyd2hQWEtrdFhsWVlNMkJIRm56RUd4TkRXZ3piQ3JNdVBLZFU5b1NUTTdpRExVTHF1ZVFL" +
                "SzZnWWM0eDRNR1ZBT0pwMEFzZUZ4SlA3TVhqdXoybmozbzdLaWR5Y1pwYjU5TUt1dmRjUUdUbHcrYXhBalQyL3RBdmEyWW1F" +
                "c2RMc05keitONzV1Y25iNkZjY0pxeFJ6dz09PC93c3NlOkJpbmFyeVNlY3VyaXR5VG9rZW4+PFNpZ25hdHVyZSB4bWxucz0i" +
                "aHR0cDovL3d3dy53My5vcmcvMjAwMC8wOS94bWxkc2lnIyI+CjxTaWduZWRJbmZvPgogIDxDYW5vbmljYWxpemF0aW9uTWV0" +
                "aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgPFNpZ25hdHVyZU1l" +
                "dGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZHNpZy1tb3JlI3JzYS1zaGEyNTYiLz4KICA8" +
                "UmVmZXJlbmNlIFVSST0iI0JvZHktNzNlMTdkYjktMDViNi00YjRkLThhMmMtOTg2YTYyYmNkZWZiIj4KICAgIDxUcmFuc2Zv" +
                "cm1zPgogICAgICA8VHJhbnNmb3JtIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4j" +
                "Ii8+CiAgICA8L1RyYW5zZm9ybXM+CiAgICA8RGlnZXN0TWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAw" +
                "MS8wNC94bWxlbmMjc2hhMjU2Ii8+CiAgICA8RGlnZXN0VmFsdWU+Wk1vTnVtNFBBdW1BWitoZkVqMUVjeE0xUEpMb2taejZF" +
                "d002MnpHV1lpdz08L0RpZ2VzdFZhbHVlPgogIDwvUmVmZXJlbmNlPgo8L1NpZ25lZEluZm8+CiAgICA8U2lnbmF0dXJlVmFs" +
                "dWU+b09VRW5wZHdROU52ckc4cUIrK1oreWhiSGJhNm1Ha2RxdUwzOFVldys1ZGNMb3AwSllvRjNzeHhXeTJOTmpvRFJPdXht" +
                "TnJKRDlGejVWb0dhNmJRSWIrMzgvR3ExL2hta0I4YjhNZWlTVkZtK1pvRHY1b1VEMHJUV2QwYXlSM0ZIY1I5TGRNMm1IT0Zn" +
                "VDdvaDRBQmQ0ZzBxdjFNb2xrNzFpMDdXcFpjMmk0Wlo0cTBIUGNEb05QcHZBUzE0RHo3SzAySHk1bkFTWGV5UUV2V3AvN0Ex" +
                "VzQybndhc1ppMUtBakg4ZXZyOWJWanUzOXRxUGM0SmpwdXMvRk1kT1QzZ2lwclZWcFJVeHhsMkIwNVpxSUVTdTRqYTlISnZO" +
                "WjB6ZGVtR1Fpa3R1dW1rd0tBSWFYWGg5WkttM0NDZlJteGxyQ2ZsMjRHa2Y2YUJ2dEQzNlRBY1pnPT08L1NpZ25hdHVyZVZh" +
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
                "akNDQXNLZ0F3SUJBZ0lVTTN6LzlGeUNVUEVoUzZHOVBtQTg2ZWd5WEp3d0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUE2" +
                "VjRDVmJYRThaUWNpeVBvbE82bWVSUDIwUnpRc3JuZjZmcWRIclVQVlJlTjhCZDRNY1lrSVJGT3h6emR0RTRHSUR2RWVKZzZ3" +
                "VHZDU0NtSDhDK2dKTjgwNldGdHVXNUNaSkg0VWFCTXlnWVY1RGEvSWw2OHRBT0tSbFNIRU5pMFBtdlMzamJKU0dtWEczWWlN" +
                "UUFWQ2tNWVhkRDhLcU5peE5DQ0NmUGtOSHhhSnNUdkdqUkMxSmhTOVdVRmFMQTRXR2FBQ0x1QmNCTEJBQ2hsS0RDSXJJTE5Q" +
                "RXBJbDJuMlB4aTg4UVhqaDRNY2ovUVVCRG5qcDVaLzdHRnBWaTUzaGtkT2tOWUkvaFB4OFpSNFF4OEZIbDVySmpYendISFFY" +
                "NDR6MWJ1RVNTRG55b0hHWVZybVloWDRlS2UwamJwak9GbDg3Z2lHOG1Xc0lOMDVvVDdnS1FJREFRQUJvM3d3ZWpBT0JnTlZI" +
                "UThCQWY4RUJBTUNCZUF3Q1FZRFZSMFRCQUl3QURBZEJnTlZIUTRFRmdRVXVadXRWYWtnY29OV0xDbHB3NUM4a2RCZnJjd3dI" +
                "d1lEVlIwakJCZ3dGb0FVck1oV0YzdEc5MFhwMHN6Nk5qWm1lM3VYYkFnd0hRWURWUjBsQkJZd0ZBWUlLd1lCQlFVSEF3UUdD" +
                "Q3NHQVFVRkJ3TUNNQTBHQ1NxR1NJYjNEUUVCRFFVQUE0SUJBUUI5eGEvSDUrWVJRL1FwQktVZnUva2xpSTI0SUY1UEZQOHJw" +
                "bnE3TXkrOFVrMmtpbFVJVG9weStzNjNuOGMwYTYzN3U0Rk5NcHBUVG0rNWF2UWhDK3BGMVlDVlFYUTJoMmExQnU0Tzg1L1Vr" +
                "S0UxTmcxZElTN0hUWVFVL3lVU2ZYL3NxVCtKUnBSOGtqeVYxSFVSaUorR2lEdE1jbE84MHZtMGp0VkdKd05ZV1hIZHZ0dExx" +
                "OU50Y2VKenVjLzNzdTlpSC91N1R0VEw3b3FGQTIzeksxK1BQMnV6dTcwemNoM29nSU1Wc0FTVXEzSndhT0NEM0VTMDIzYVBm" +
                "WnhQdmw1RWl2aEM3SXFhNEpCRUYxOE5wZEs3Rms5bER2MTdzMWNQQW04SWhEVmp6MVY1K2ZINndmTTdLZnFzOEd0M3JwbkpU" +
                "aDVrek5ueStWYUhjVU8yL1VtNjwvd3NzZTpCaW5hcnlTZWN1cml0eVRva2VuPjxTaWduYXR1cmUgeG1sbnM9Imh0dHA6Ly93" +
                "d3cudzMub3JnLzIwMDAvMDkveG1sZHNpZyMiPgo8U2lnbmVkSW5mbz4KICA8Q2Fub25pY2FsaXphdGlvbk1ldGhvZCBBbGdv" +
                "cml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1cmVNZXRob2QgQWxn" +
                "b3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+CiAgPFJlZmVyZW5j" +
                "ZSBVUkk9IiNCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJjLTk4NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAg" +
                "ICAgPFRyYW5zZm9ybSBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAg" +
                "PC9UcmFuc2Zvcm1zPgogICAgPERpZ2VzdE1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1s" +
                "ZW5jI3NoYTI1NiIvPgogICAgPERpZ2VzdFZhbHVlPlpNb051bTRQQXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZ" +
                "aXc9PC9EaWdlc3RWYWx1ZT4KICA8L1JlZmVyZW5jZT4KPC9TaWduZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPmoxZFhJ" +
                "VHVkUnhzSUJacTErMk9BelgrR1BTYzVBNGthOGQrMGs1ZHFTNXVnbm5vOUtlTlJjWWREZEN3RUlJSHEyS0ZXZVlYQ1I5cDUr" +
                "d3hWSC9yNDdnaS9qbGI3Tlh4QmZzU2JXak9mY2I2djJ6T04zOXBlZHUzMXFaUE4yNFFWRFAxOEYzVEV2a0dOSGFSOXU1KzdG" +
                "RXRQL29kNVVEOEx6aVM4cDFBcmdEdjBFbHB3Y2c2YkpWc3VpTTdpY05CUy9Hazg0US9naEdDd3RnVVRVL3NEMVAwZ1RkeERs" +
                "QnRDVmt4NHU0MUw5QmdmbHN4bk5DYk56aDJWTnZYZjAwN0pleitWbXB1SXZWSE1wMldwNmdNTENXd0tCRVROa2M2aVJNNkNX" +
                "SklVWE53eVpXeTgzTllHU3JBZ0J6RHJ6ZG5STGtYWTY0R3FaWEFlbmM4ZHVtRVRtUT09PC9TaWduYXR1cmVWYWx1ZT48S2V5" +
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
                "RENDQXVDZ0F3SUJBZ0lVRUVzaGE2T3FiRVZzSk9pMHUvWGRybG5hNzkwd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUEy" +
                "SForTEx4Yzh4UHg0RWU3L0hjay9EdjlCa3c0WTZYWXREMGwxSnNZTlBCV2dLWG5STGF0Z2V5TjFCZjdPLzRWOTNaVzdIbVYv" +
                "UC9vWE5WTUZHNENmQkxoaWxtbVQzQjduZm16bXF5RTdYbEIzQnNIYUdHaEtBQlkyekx0eUNUTktSdXNvRnU3OGZFVEI4R044" +
                "dlRsZlB0T1BtVjJneHNSTE5zWHlZK2MxNDZDRE5XQVpVdVZaZWlvUEwyazVadGxvOXJNSENHbm5MQjM5ZDBvR25KWVNJY0Iz" +
                "SDN0ZU1Ja281WXFvZ013TmpvdzJjTk1FL0xadC9WSWloRS8xbndyWGhuU25vVTU0ZGhXTzY0bzJFckNrdkJQbHFjeWJqcjQ4" +
                "N0tnUStQRG9YN2ZabFJocEtxeFJPRGsrUlNpbGc1cnFyV09HSDhIYkpnM0VkVXBqZ2dESXdJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGWURBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUkVZUGNNRHBFc0kyWDRJMnZZK1hwTDNvVXJr" +
                "VEFmQmdOVkhTTUVHREFXZ0JTc3lGWVhlMGIzUmVuU3pQbzJObVo3ZTVkc0NEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFBcEVIU0pabXh1MGoxZG5XSWxRT21KQUl4NkhHMkNCSUxHSTJITlJDT1I2TmF4QUI3K1ZGd2Zaa211SUFqZ1ljMm9n" +
                "QzZsQ3BYYkJUajNTYzhXM2crcWFOVGdDNXU5N1h3Q1ZFQzdLejdydnNQZGxBR0ZWUWErOVFWUTZXQzN4eUlWd2YwN0Q5dG5m" +
                "MEgxbENsQkpMY3JqVk43c09jYTFTeDBveXNrL0FjeDdzaWFXeG9vREtveFBUdWxUSzFobWNSakdwZDhPRnRycjRIS3YvMkJ2" +
                "YU1qL3NYWTA0TUl6QS8vVStqajdSQ1R4b1FZNVB0eVhIZzlwYVdmY0NFTE1rMU96ZjhQaERmNGR1TXU3RDFyQmhlQkRqTmtt" +
                "c3RIeGl2a2E3c2pqc1BCajlPUGoxWlFnWE5VLzllZEFjMUVGYjlmYTBoaXRleThrT2kxOEVWdDA3NW48L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5LTG0yTEI3Sm5aZVZoSzlZaWgxZmVQb1RHRHZjclNEcTRoOSts" +
                "RWx5N1c1ZGxsaTBUdGRYTkd4dVR5VGQ5empwTlRCd21iMXQzODk3T0pvcE9zeFA2ejI5SXB5cFhRcm85N204QzgzMTJ6cHp3" +
                "OWc5dEdHV2NRYjg2L0pWSjdhZjZUa2RGSURESWxRVElmdGV5ZGg4QUdiUlV1TG1GSFFPZERpWnY3WkVEWStnNmRHVnVpNTdT" +
                "VU1HYm9wZEdBaGJUU0diNkgreU1rMkUwQkZRcloxRCt0WWdiYXdvUXcralJRVEU3alQ2ZmZGcEZheHA2ZWZaNG9qeUd3Q1RQ" +
                "RGlNQXNqMVdhZ1ZTOVZsOCtwV2FkR0JzSmxaclBzcjg2OXBrNlVpcldHb0NqekxVckdHdUNJMWJrTmJIc1FrNUQvVzJCbTRj" +
                "ZnBrNnRFV29yU0ROYWFyUVE9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "ekNDQXVPZ0F3SUJBZ0lVUjZrKzZxbUdYOC9uT09NbWlTenpBVS9iVU5Fd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFs" +
                "a1BDUUtaYzQvMS9UQlg3a1hOWUE5ajJZdHkxbVBQeEhXY05lYVMrWVlZTHFZaDRXN1RBcE1ldGpoZGpkajJ0RTFBZ3NoVkZj" +
                "c293cVNWdjZUT01Nd01WdG9HRkYyQmhodVJxQm9CM29NY2ltWWFuc3ZoMkNObmo0dmFqTFhuNXc1MjNoYkNlTmJGTjhObHNI" +
                "TE9BNkFhOUZHWXhCaHpLM3YvLzFVVkRvMWp4Y1cwZU1YNDU5c3hqOUcwWXNzeUt1T25oaGM4YVVCYlpBL3BoY2xlTjhtR214" +
                "VXZOdUZCT2ZNQUdyVUpWa05ZTjIwamd1N21JUDdVaUl0NDZXcllFK0RCdzdYL21ZR1pnem5EL2ZVSmdUL2cwMkxTNmNNVXZD" +
                "cEI1RFk4RnNRVUsrQkh0Q01aNXY3MS9ZeWwyUVF1SEFBa2IrUkc2eUJsakpzc2ZTZ0lkMFFJREFRQUJvNEdjTUlHWk1BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBTUJnTlZIUk1FQlRBREFRSC9NQjBHQTFVZERnUVdCQlRjV1duMXQwVVBNcWtqV0RidDhJTjh3" +
                "T1JOVFRBZkJnTlZIU01FR0RBV2dCU3N5RllYZTBiM1JlblN6UG8yTm1aN2U1ZHNDREFkQmdOVkhTVUVGakFVQmdnckJnRUZC" +
                "UWNEQkFZSUt3WUJCUVVIQXdJd0dnWURWUjBnQkJNd0VUQVBCZzByQmdFRUFZRzRTQW9CUndFQk1BMEdDU3FHU0liM0RRRUJE" +
                "UVVBQTRJQkFRQUtRZlJYU3hlOUg1c2IxRWdzbEw1eFVnSmpkV1FSa29POTVVaHZtRFMrUm9nb3ROOFFJV3l3L1crZUFOd1Js" +
                "cVg1RVZmTDdFK2VmQXhsN1ZCbjgxWmxTOXdZak5NamdkWUxQM09GdEZEc3JLd1Rzc29rSVltVU15RmhmSC9xYTBxNURJaEFW" +
                "Z3RXd2dFZ21UaTdkVStIYkpIZWhKdVJWNkNUOFNacDVGTWNwNXFEdEZvT1dDKy9uOWkyczhhQTZ5cGVYZHl1V1JIZTR1dUp1" +
                "bzBhdndnSGhxeDNVVUxOdWRCSjV1TWowK0oxREI5TGRDRnF4bGZDZUY0UFhaTVQ2WTFzbGlLNFFFVXlWRnpqYW95Ty9Ed3lU" +
                "aEpuS2JGUEtPWnNXU3M0cWN5Q0hSUzljbzBpSDA3d0dKSkdDNUZKV0hsayswbHIvdW9sVmdGU21LcUZQZk1aPC93c3NlOkJp" +
                "bmFyeVNlY3VyaXR5VG9rZW4+PFNpZ25hdHVyZSB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC8wOS94bWxkc2lnIyI+" +
                "CjxTaWduZWRJbmZvPgogIDxDYW5vbmljYWxpemF0aW9uTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAw" +
                "MS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgPFNpZ25hdHVyZU1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIw" +
                "MDEvMDQveG1sZHNpZy1tb3JlI3JzYS1zaGEyNTYiLz4KICA8UmVmZXJlbmNlIFVSST0iI0JvZHktNzNlMTdkYjktMDViNi00" +
                "YjRkLThhMmMtOTg2YTYyYmNkZWZiIj4KICAgIDxUcmFuc2Zvcm1zPgogICAgICA8VHJhbnNmb3JtIEFsZ29yaXRobT0iaHR0" +
                "cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgICA8L1RyYW5zZm9ybXM+CiAgICA8RGlnZXN0TWV0" +
                "aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8wNC94bWxlbmMjc2hhMjU2Ii8+CiAgICA8RGlnZXN0VmFs" +
                "dWU+Wk1vTnVtNFBBdW1BWitoZkVqMUVjeE0xUEpMb2taejZFd002MnpHV1lpdz08L0RpZ2VzdFZhbHVlPgogIDwvUmVmZXJl" +
                "bmNlPgo8L1NpZ25lZEluZm8+CiAgICA8U2lnbmF0dXJlVmFsdWU+Y2oySXRoMFJkVHdXbDI4ZHhoYkxyQnBScC9sRUVSUUlJ" +
                "RXh3RW1VREkrN3hJdVcrdGNMVlRnZzhMWTVSaWRuY1g1TzNsRmx3N1hoc1c4N0kyUXFNRFYxVGpNdDJkV1Q2enh6WHNRWnZs" +
                "N3NBZ2h1UThBNERkRmJkVWZjMTBWNHloNERXRVdTNEF3ZVBrcUdBcDZCZ1REWm40a1Q1SEZrNFYyTUREUXJZVmRHK3BQWDV3" +
                "NUFLZDd3UHdVa0tJWC9tbGhVNnpmeEtESVJpTk5od2NlMUtDUnA0S1pYK2pKMDE1NjZzVUhUVFE4alJiZ3ZERTQ1YVorQjZI" +
                "TlRGaHVzeDdwbWUzbGoyTmVRWEY4SkhYZm1nbzhwbHd6WHVqUjRRZXhNY2NUTG0zNmVCeGt5dGV6ZGN6b1ZZTi8ybm9CWE02" +
                "d3VwV0ZYcFhqOGNnTmllWjlaUUlBPT08L1NpZ25hdHVyZVZhbHVlPjxLZXlJbmZvPjx3c3NlOlNlY3VyaXR5VG9rZW5SZWZl" +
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
                "RENDQXZTZ0F3SUJBZ0lVZERoNllwK3FRbzdQYldVb3YvMWV1WTVtcHFvd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUF4" +
                "WkMyR0Y4by9qUUx4eHBJZ3BaUDdjODAxRFBub3UxeXh0WXA1T2R2QUxSaG43dHZrQTVnVFkxRVo4YWlDcU11ZnRFQ0JKS3RC" +
                "SVpsNSswYUw4ZVE3ckl5cUtBMFUzbkhOamxFandSalRKVFZIRk9yUnM4akE2QWh6N1BBa3oxc20vbG1BSkxIM3RYUnZkWjdR" +
                "d0svckc4c1lWaElRVEl4a3lxQ21Da2hWa2s5QStscGhrMVRxc0czNUNLTGZuckRrRkhwajdiUllyMUw3T1hKWXk1TUNRdlQz" +
                "cjNrQnJxNWhWbmpob2V6Mkl6cjN6ZkMyc09BV1hseGlRc0NQQWlkZUwvWGNoamJXajZWMFBYK2pIaHBxMkVTRFB6Q0lPYlQ5" +
                "WUIwclIxZHZpcTh3SXBSdmhzTjhUQXZxaXROTTlYamtpUHprVDJTYnVOZnJiMmxYMVF1bXdJREFRQUJvNEd0TUlHcU1BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCU0lJWTExRThFVUhMTmNuNW1ieEJVMnVpU05V" +
                "akFmQmdOVkhTTUVHREFXZ0JTc3lGWVhlMGIzUmVuU3pQbzJObVo3ZTVkc0NEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUJJR0NTc0dBUVFCaG8wZkFRRUIv" +
                "d1FDQlFBd0RRWUpLb1pJaHZjTkFRRU5CUUFEZ2dFQkFEQzhJcVYwenFpSWEzL0wyRmVIKzFPcGxIZXpDUXkzNVAweVdDcjVF" +
                "Z29wUnpSRWZMYUJ2dlFtWHNDUTVPOUxrZXBZUWVyaC9JOGFZVER6aVRpaWVCRnBkYlNtWFZBNmNCbFYxREZJTmo1YVZLQ3JB" +
                "VWkrRXdXMFppUFZvOE1WT0hxTmFQbmNVWVo2V0tWbm44WVYyTHZuemFuMGpvMmRtdVVocTdSSFNzNEVVY1lOaXExUThNWkI1" +
                "RFhjZmVHbVRqY1RYY3AzSk80UmtYdExPOHhVUHRuYUtEMHZkUE9IaWlzeWhQaDdkNHRtN2duYmVvaW9MOFUxWVpJZVRYUGln" +
                "UGx1UGhaeFltUCtaMGJ2bnQ4OVZ3aVd6cFlpWWc1Z285N0N0MGhFVWFQeWU4akNwL0dVdEFMM3NuRUhJUDVGemNSZGdDZ2FF" +
                "dXhqSmhrdXRvZ0FEVUk9PC93c3NlOkJpbmFyeVNlY3VyaXR5VG9rZW4+PFNpZ25hdHVyZSB4bWxucz0iaHR0cDovL3d3dy53" +
                "My5vcmcvMjAwMC8wOS94bWxkc2lnIyI+CjxTaWduZWRJbmZvPgogIDxDYW5vbmljYWxpemF0aW9uTWV0aG9kIEFsZ29yaXRo" +
                "bT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgPFNpZ25hdHVyZU1ldGhvZCBBbGdvcml0" +
                "aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZHNpZy1tb3JlI3JzYS1zaGEyNTYiLz4KICA8UmVmZXJlbmNlIFVS" +
                "ST0iI0JvZHktNzNlMTdkYjktMDViNi00YjRkLThhMmMtOTg2YTYyYmNkZWZiIj4KICAgIDxUcmFuc2Zvcm1zPgogICAgICA8" +
                "VHJhbnNmb3JtIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgICA8L1Ry" +
                "YW5zZm9ybXM+CiAgICA8RGlnZXN0TWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8wNC94bWxlbmMj" +
                "c2hhMjU2Ii8+CiAgICA8RGlnZXN0VmFsdWU+Wk1vTnVtNFBBdW1BWitoZkVqMUVjeE0xUEpMb2taejZFd002MnpHV1lpdz08" +
                "L0RpZ2VzdFZhbHVlPgogIDwvUmVmZXJlbmNlPgo8L1NpZ25lZEluZm8+CiAgICA8U2lnbmF0dXJlVmFsdWU+dXlFWmRvWklU" +
                "MW4rUzBDdHN6K0lEWWIyQ3BnOXg1RHJENzFpS1hRSEJtbmdKK05wdk5YSThNYVVURHp2aXpSLzFMZHpKMHR0a2xhTnV0cXRj" +
                "VytTYmR0MkpxZndGUEYvdTBNRWdFWVVCTXZuT3ZTNzVBSmZlVGlTMWhSTE93K1VEeVVHM2ZXamZHVmdBMnVPR2V6Njh4YlZ1" +
                "SlMwaTd6eVRGQkJ1ZU15REhCQ1cvTTFQUFl0MmtKNjdzVGQ2eFNhNWs3S0NKMkR6bmRCNllETW56ZEY0OTh0UXl1aFpIT29H" +
                "NDFBK0FONHBJNXpwaDVMY2UwUXFLaUUxbmV0U0gvSExvc21KQWFsUHFFbWNPVE9OMzRURk8vWVBXSEVrQlVMSGRLeGJCS2Qx" +
                "K09sVUpIaTVaZGJUNm9ua0Z2elFtcVMxdzVSeExPMTMxOVJrbkhoMEVad1dnPT08L1NpZ25hdHVyZVZhbHVlPjxLZXlJbmZv" +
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
                "RENDQWx5Z0F3SUJBZ0lVSzRDbStKcXFoaElaOUZKSXV1UjlyYi9TWldnd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlHZk1BMEdDU3FHU0liM0RRRUJBUVVBQTRHTkFEQ0JpUUtCZ1FDMVl2N0lw" +
                "aWpsdldHWS9tbGRyZHNZSVRJeXV6VlhiMXljL2wwK045YlNRZWhPSWtGMldsbTRDYmtBOTdEK0JhVmZtTEQwTGVselkycWkv" +
                "dEZiTk96VUpEZ2RNUjBzVmdnYnhVd2FRZ0FWamFpTmp1K09mRkxVYkcza1FQNkdiV29kb0Mvdi9uelhvUnJESjZqUU1ydngz" +
                "QWFCeldhWU4xczd1N0xvUEhWVkdRSURBUUFCbzRHWk1JR1dNQTRHQTFVZER3RUIvd1FFQXdJRjREQUpCZ05WSFJNRUFqQUFN" +
                "QjBHQTFVZERnUVdCQlF2VU00U1hzZ3RwUUY0SDNnNlVmMU5ZeXdJNlRBZkJnTlZIU01FR0RBV2dCU3N5RllYZTBiM1JlblN6" +
                "UG8yTm1aN2U1ZHNDREFkQmdOVkhTVUVGakFVQmdnckJnRUZCUWNEQkFZSUt3WUJCUVVIQXdJd0dnWURWUjBnQkJNd0VUQVBC" +
                "ZzByQmdFRUFZRzRTQW9CUndFQk1BMEdDU3FHU0liM0RRRUJEUVVBQTRJQkFRQTJzbTVheS9ydk52QXJCNWhuK0w2K0ZkOGJj" +
                "czY3eW5MMnY0RGh3VWtQci9FcjdXRnVaK050ZEQzc1lvUW9IL3NSZXorTC91aHE0eUVLaktqTGxwcnhJalcxdWVGRWVZZXY5" +
                "UXZGWWtxMXQzOWxDYVpndWpjMW9zTTUyL0IxalV4ZkZERHJWNDFlRDQycmZoVmc3L1pNWmFqYm9lOFJpQmNsWmV0MXZvMWZw" +
                "RzNyUTBTVklPRUxrdzNvRnV5Uzlqbmg2UmduOVVDbDRNQk5lZGxZVzlkdENjbkM1SThnb3V2Y2RzQ2dJQS95WUpCYm9waVll" +
                "ZE5xQTA1OTl1MHd2THpWUU9QdElmRm9BS0ViS0tlcU5lUlIwc2lDZkNKODBlakh2QndhTmU5THNhb2w3YmY4UFR5MjA5cXhU" +
                "ZjE0bG4yaW9tZ29RSkt1cHFSQ0pIb0xvTUhSPC93c3NlOkJpbmFyeVNlY3VyaXR5VG9rZW4+PFNpZ25hdHVyZSB4bWxucz0i" +
                "aHR0cDovL3d3dy53My5vcmcvMjAwMC8wOS94bWxkc2lnIyI+CjxTaWduZWRJbmZvPgogIDxDYW5vbmljYWxpemF0aW9uTWV0" +
                "aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgPFNpZ25hdHVyZU1l" +
                "dGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZHNpZy1tb3JlI3JzYS1zaGEyNTYiLz4KICA8" +
                "UmVmZXJlbmNlIFVSST0iI0JvZHktNzNlMTdkYjktMDViNi00YjRkLThhMmMtOTg2YTYyYmNkZWZiIj4KICAgIDxUcmFuc2Zv" +
                "cm1zPgogICAgICA8VHJhbnNmb3JtIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4j" +
                "Ii8+CiAgICA8L1RyYW5zZm9ybXM+CiAgICA8RGlnZXN0TWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAw" +
                "MS8wNC94bWxlbmMjc2hhMjU2Ii8+CiAgICA8RGlnZXN0VmFsdWU+Wk1vTnVtNFBBdW1BWitoZkVqMUVjeE0xUEpMb2taejZF" +
                "d002MnpHV1lpdz08L0RpZ2VzdFZhbHVlPgogIDwvUmVmZXJlbmNlPgo8L1NpZ25lZEluZm8+CiAgICA8U2lnbmF0dXJlVmFs" +
                "dWU+cXFqNWQrOWJrRkNTUWNLUktlWERQNlRNYlNkanNMZ1pTcG83dlRVOTN1T0ttUU5hMTNUc09kT0lsVmVCL3VlekozcnlF" +
                "VCtnQzh0c2lTanQwb2J3RzhxTDEyYkZ4M3JuR2Rrd1FMR2NJekQyQmJnb1ZnblJnbzBmSTVaZlhwS3BIWW1hRjhaN25ZWThQ" +
                "cmlTb3EyN3oxazJ6a1hMS2VDL2ZHYk54elBuVFZJPTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlU" +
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
                "RENDQXVDZ0F3SUJBZ0lVV1pKd292cXhkM3ByaS9TQVZHT2RucTR1WjdZd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkyTVRJeE5qRTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUEw" +
                "WWNPVTBVcENNRmNBK2dsaXBGTnNaNitzZ3FNeFkxWithb0ZVWTFrU3NLSHk3TzhPRi9uVU9zcFo5eWVHLzh3QnQzZTFkV1Nk" +
                "OEJldGpBRXRwMi9kdDlOTmdXemxYdGtyRGdNU2xHYTVqOFY5V0ZEdXk5ZTBXL3pmcGRwNTNjRW1oOXg1SDU3Mm0yTVVPV1Yx" +
                "MHRVekcvNk9XTTdiOEs3N3c2OTZLMC9DZ0VROURGNUdJRi80WUJLT1pORkFCWURaWFRqbWtxQ0NHcWlFbHVURDNxSUU4dGFH" +
                "UVNkWThkeGR0RFFjTFFOZ1JJMERoZFM1ektJVlJPQnROZDhmSGZ6ZHdUY3g0TlpFYTVxRkI2cmVEb0lUdWhRdEFwZVIvV3dN" +
                "d0Q5UFd6d2IxSU9zZVRpTGpsenRPR3kvdFN3V0syYkFsSWt5WTExT3hyZDdpQ1dHYmR5eFFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUURncFlWR2VUNGR2bzlkcms3OUF0MjIzVFpp" +
                "REFmQmdOVkhTTUVHREFXZ0JTc3lGWVhlMGIzUmVuU3pQbzJObVo3ZTVkc0NEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFCdjUzNmFWc1cyN3dNd0R4RktKcEl5Tk1tWEd2ejd0Tm94cTFqWXlSWGphK1lhcWJQaGZwMm91bXd1TklxWm5sTFhS" +
                "Zkl1UEVJbGN4NVRremxOQVNMMEFxaEsxQ2pGcjRrU0RNYURaNGVFczJDYUpaT0J1djJlbDQ2U2s0VWxIUG1Dbm5SVHpsUGdl" +
                "Y1lyeTJvVmRoZExkR1RUWlQ0WUtucytqNDhjT25SRW5laE9MK2l4OUZFVDRqajg0NmNWd2JuRnUyeDhrVmp3MG1WUGpzYUtE" +
                "L1BXWHpvWDMwYkNVK0RocEV1NDliR0NZYytrV29mT3FHVjdCOGo0M0FSNXR0UWFJNkQ3Q2xvTmJSeWRlS3Fsd2xWdEx4My9L" +
                "a1FWcjUxcjBObWo3OEJFaGJqZjZzMy9BWkttMmxLTTZ1cjdTVVVXZml3akYyV0tMN3FiVkZ0UlV3OXQ8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT53OUI0TjVsd1hMS2xjRG9QMVg0ZkxveE9Mazkvclp6WXRveEdI" +
                "U2VCWjlqQ3JPM3hKTDAzcTJia1ZDeDdOOVVZVENqQTNyZk4rellMeXZlelJDZnozeGgrQUpmUDExUnBncGJOVFlCeWg4YWx6" +
                "V3dFblUxNE9ZTi9lcjM4UWZCTzB2bHUrNmNGQUlzRHcwUnlqdlk2WGI2RDNuNWlsWEUvY0dBcGtWYXBzR2NJdmhZRXFqdFQz" +
                "SjZMZlNFWTlYRkl0UWYxL1RsN2lqeHptcjIwZDZvSW5YU1JwK3BZUVJuNk94Sm03STFsU21TYXhrRkdaMUIvanRnZnMwSTU5" +
                "aTBqUHEzOEYyWjF3aVJjN0ttdDJUZ05qLzI5b1owcTRaT0xZMDRVbnJTR2VycTY5ZE9jYUV4N2dhUFpmQjVUS0dXcStnMHVv" +
                "d1lmNXErOHJKZjVhOGRnYlE9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "RENDQXVDZ0F3SUJBZ0lVWGRJMjM4UzBkZThpdDJGTks0KzhFZk5udEdzd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1USXhOakUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFx" +
                "cERhMnI0MTdXdldVWEpKZzdXTWdRTEJscUUzVityY0JQbjI0VENJS1VHeS9SZjIxVExjV2ZwSFQrL21oRytFUTFKWVBHSGQw" +
                "YTNYSWc0MGVvTm80K1hCbkQyZ2llL2NTWXg0TEU5QmUreFpHU0lFZ3V0cFM1dzJ4NTlVekpZc0JGRWYwL3Q0RUEvdnhQQWox" +
                "N0RFam9pYTFTVnZwaTB2V01QQWNBVzk5RU9NNExTdThaeVhrYXkrY2FkbWkwTkZBS0FCb040T2IvWndoT2VFRkU5U09iL1F2" +
                "ZXZ1eDdMcXNmWDFwQ0FRN0xNWWZKUlJOV0FmTU0ybTcwNkNOYldtdmJreGJYRHV5a01nWHJxdys4dUdqQWUvZzhLM2Q0ZkFY" +
                "ZDBGY2t6dEdoUjRoMU93VnFPRjhtUkF5Z3QzcmZ5RUMyM1hsSnhxSnBGZStiN1ZLb0tTWndJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUWpjUUtKb2loWERPT0pkU2EwdVdmRW40UEhY" +
                "akFmQmdOVkhTTUVHREFXZ0JTc3lGWVhlMGIzUmVuU3pQbzJObVo3ZTVkc0NEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFBZHNmUEFhdFRneUhSZmh4enZMMGE2ZWxMZGRHeUxqTktCcWszK0laWlZsbjFicW1VbnQwTXJiMUc1V0tmZ0orenUr" +
                "ZWJxaWFyKzlOcXRDUTdDeFF2cUU0R1hKQ2Q1b2RmbnV2aVRmRDlNVk9MbTRxSDFEUFBqaE40cmJKVUJLUEdEOHRGYWYyamU5" +
                "dWtnQ0Nkd0ZsQkhaNk5uL2tHQkVSN042ek1uaEdPbHJqN1Q1N2loN3BrVktRSnJ6TC9vSFRVcnFHd0s5TFY0dFVVOEg4Y1hE" +
                "bTdpMi96QncwM2s1ZWF3cjQwcU1SNFNRSlpQelRoNThOeWU4QUdFZ2k3d0drWnlma2dwdDl6UHNBcXUwQytzTVFDU1kxOUpw" +
                "Wm9GWXdNQWFvM0E0dFZIakh4Yit6RTNzVlUyTUhsME45NitSWWxxWjJtUmhTT1V4dGtZelp3NC9nY2Y8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5TVXNpcExqbUdQWEtreHY3VmliTGZvOFNyQTQ3R1V1MUlxbUt1" +
                "ZUZhU3N2N213L0tPSk56SWp6U2Jnb2FEWjhBa09uQzQ0MjZ0N21EdUlIZURySDkxTGsvaldOYTBtQTRIOGlNWnM0S3NPVnMr" +
                "dEd6SitPMExmU3hRbmtWR0o0L1dHYTFwUzBoMFBSQ3o2V3VWd0xqZGNERTlxOXV4dXdRdktLQkkwV2dEdTRlOVVWb3FyWWIr" +
                "cFpyMC92ZUxtREp3WlpTQWhNOTdVaDh2TTAyM1Jia1E2VkQySkZlR2c0Q3pEMlJIeS9iMThzbWRuNVUrMzJkbU9pTGZ3di84" +
                "RTQySUpnQnRpVlN6dW1WVzRCUG11SzVZeERNK01DdEZ3cGFrMUtqN1YxWWNYRVFnU3c4MmlCcGJuc0lEQU5Kb20yZEx3U1ly" +
                "UGR5SDJFY3cwL2FCU3loZVE9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "RENDQXVDZ0F3SUJBZ0lVS01jOEQ4S1hQR0tvaGFtRlg3N0tTaE5UNTJvd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkyTVRJeE5qRTBNVGd3T0Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFv" +
                "ZW00ZmxLYXMzQlBsbERjQ0xiOWNFS0dpeExPcXFkUUlxc3Y1VkhFcVFvSUFEdE1VNlVLZFpOc25DT3VIVmZ0djdtc3ZvaXZG" +
                "YjVLOUtlUjVOeVZwQjVMN2hYNjJpODEvbWtacllmSXZ6bElKUlNUUHVKcWhjN3dtVXVVcDZGUVBYYVpNeC92Ukx5TWhSZ1pC" +
                "UW1hRzdBVS85V3ljLy9MQTgvV3ZUb1MrU0VWNU5iSmRaNlhMNDZvT1IxdjVjSFo2M3pYS2l3MUIzeTZjY1lXZUhJQi9VZ0E5" +
                "aVFIRmZWSzFjdzFGa1BFa3Q1K3VVeExHTkcySm9vZitiYmJPRzNLdE9wbklrTnZZTTYrY3dxaFBldHFPNVQ2ZTJMODdPSlhK" +
                "QVVlV3Z6VUl0dXVDWHhwTE02c1poWmFtWDRlUEtmWmNDc2l2bGx4OHlhdUQ2S0xIQ2tMbVFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUjkvR0RjdWVKTmZPdklFQVJQbHRoQ0FXZU1l" +
                "REFmQmdOVkhTTUVHREFXZ0JTc3lGWVhlMGIzUmVuU3pQbzJObVo3ZTVkc0NEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFCcEZWaFFMd2RsVXRhb0pmaUk4Z1BtTVhxSWtoL21KTE0wc3ZTbkVOaXJXVnFsTzVuVWZYVW8wTVg5ejBrb1FSOW50" +
                "TVpGdzZIRUZ1MjlzMGNpZGpEOWx2U29ueE1vYTVmYUZqdmNUWDRNNytVNk8xNGZoWitNcjhTY1NRSHU1bTVQSU9SMG5Wa0lU" +
                "eXU1WGUrRGozSlhFQXh1SU92SURSeGJPcEp4RVBDbzQwejBEOEFzdjZVbEFBZ0grRVNYRnpYVWpXTmcwS2VRRGJBQ3FMV0Nz" +
                "TGtEYVo2TGRab21nVGZOTzZzWXdoOVpoUzl3Tm5xQlFkbEZ0QzBSelR3aWtTcm1iVGhEN0RhY1pRVW91RDZKNDJ2cWwzTzRi" +
                "VWduVnlvbG53UWpDYW9hb3JuTlljc0ZWaThSU0lhVGZMbCthWW9FLzhobHBLbGRRMTBvYUh1ZGwyS088L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5PRkZvamF5NU03VS94UG5NSzlSUXBaT3dqMG5ScVB2ankrcFlJ" +
                "UFY3TFhHYUk4UWgrdWxOK1BwVk1NMTdsdFV1QzRpeXNSZWMvWU1WWUdwLzZLWFJNMUxrU2d2Tm9jT3JUajRiVVd5a3BDZFhB" +
                "UFJia1ZGTG5QcmpMZ2VLeWNMNUV4L0dFRkpLcVZ1cmk2QXJGYWFkVzB6NllXRlpwOU96NlZUVmltNjBKUGRVYU1Vcng5Wmoy" +
                "bEFsY3VqbGZNN0YyN2I0emlLT0FhM0kwaCtVb2J5R3ZnRXZXRVZLK05kTnY3VkM5ZzUzUEdsQ2NJYmJmak1rcUJCRC9oMHk3" +
                "NEM2ZnZWakJUMlB4NFpXdWVwams0TkFSTWFjRUR0SmtIQmZTVTNyZE5hMWlLd2JOOEV5SVM5S2ZsVjRydnoraTM3aXYrWTho" +
                "NkZaQ3ZhMGt0THJCNnYxK2c9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "RENDQXVDZ0F3SUJBZ0lVQnRRTlhuYkpZWUNWcDJLWjg2d1dITEJ5ZUpvd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1USXhOakUwTVRneE1Gb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFv" +
                "dHR0UU1zMHBKMnNkTURRMEV2YWZBK240THpPYzhVdnNwWm83NXBaOHdmQm1BNGQ1NUlqZG5FNzM1eDFQc2x5WU1LUmY1RlIx" +
                "cmVzVVdhck5ibDE2clhyaXFMQ2paaGtCMDdVOTVVSURsUmhFelk3T1lPanhEYW40eFdVUCtpTlJvWjRveVdtb00zNmh5cGVu" +
                "S000ZTcwSnFuMEpPRzRXTnJrTVlvejMwcWVVTHZmMHU4Q1hWdFYwMG9UOG5NV2VWOFkwYkRYcU9DazUycXhVaUJpZTZzd2d0" +
                "V0xlemRWWlRudXNHTmdVaUNsZDBiWU9EdFlxOFpDc3NENlhpWUhsQ2ZLTjJtbXZLWWRNU1dYbkJ0cnJ4NVBFU1BPc3BqQWo1" +
                "QmxrZ0h2K2VNb1dEVXZlVWRVbjJHUEI1bm1JRnQreEVZSkxsbmRoS0J0RmZJNHlKbkhhK3dJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCVENjVktiUG8xRjYyRnJsZThHeUg2QnVocTRq" +
                "REFmQmdOVkhTTUVHREFXZ0JTc3lGWVhlMGIzUmVuU3pQbzJObVo3ZTVkc0NEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFEWTF2UnZPZWxEVnkyRXRWR1ZrNlcwRXdqbGJZK1NjbzgrMGZSa2h3Wk1pYW9udlpqdHFpMzE4bE5HczdqRllMZnIw" +
                "SEwwMUw5RjlrZkRNcVZOOGw0dU1IOTE4R1ozMldzQ2dWZ292VGZYYnBpR0h2eVBpSXUzdjZjYUg5RU1DZW9MeWNXdEFzUndm" +
                "RUNObVFaSFR2aEtlZm92bWNrTi9CNTdHYzBtYnk4c09BNHJYZVA0bnJwcEtneVc5U1M4dm9pNzZyTWFJYWI2a01mUVVOMHNy" +
                "SEFyNG9iUGt1OE9Ka1RUWW5rNXFDcElkeHc1UUFzbENmSmpFR2g5dTRMOEdId01GT2ZsdlJJY3RqMEJWODVLMnpwanREdmZ0" +
                "QkNHdzl1dHl0L2hibkN0ZnlidDkvbUxOTng3cURtK1dhMlpWK2l1czJhVStYSGVyUDBsRGQwNnlBRVY8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5vZWxXZlkxbVl3V3NBYzF0bDZHVE1tMDUrMVkzZTh4WDA3bGRJ" +
                "RjhJQWtJaWVCcTAwSkxHNzVCaTVIanFjcXRvRlVxbDFOR3A5YWVGS2lVc2dDSzNMTnV4L1RLbDlDTGZXZythMkJHLzUwQlF6" +
                "b1VYMGo1dEc5YURBVWlKZDVmdGU1Rm5xM2UvYzc3eURxQTFKdzZLbnNkeU9MUDBXWnl3WmRWSEpYd1JVa3RJU1dVQVE5UlNJ" +
                "NDRLWlRPdUNlQUZQWmxGZWxCNXRrVkY4ak9VNWluSk1GVzNLRTdLL3dNZFhON3lEdUxoRlNjUlJQVkRNdkFBWHIyYjVCZCsy" +
                "NDlHTW1QZ1Q2T1ROUHRQVkI2bTBqWXQ5UHFPa2FidXRGMTdyaXhQT05JTVV1UXFGNGpTcHhXTTBXMmNVd042OEhzUVc4c00y" +
                "N0RhczRsQmxkcW5FMTNxd2c9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "akNDQXhhZ0F3SUJBZ0lVTUJBaHdXbkFsLzIxSEg5Nlh1ZWRqV3Q2WHNRd0RRWUpLb1pJaHZjTkFRRU5CUUF3Z1lJeEt6QXBC" +
                "Z05WQkFNTUlrNUZUMU5VVWtVZ0xTQndiR0Y1WjNKdmRXNWtJSEJ5YjNOMGNtVmthU0JGUlZReEN6QUpCZ05WQkFZVEFrTmFN" +
                "UzB3S3dZRFZRUUtEQ1JIWlc1bGNzT2hiRzdEclNCbWFXNWhic1NOYnNPdElNV1paV1JwZEdWc2MzUjJ3NjB4RnpBVkJnTlZC" +
                "R0VNRGs1VVVrTmFMVGN5TURnd01EUXpNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUEz" +
                "c2NRTXhKUDFDTUM2MXlQSlo3bUhBZEZnSGpsQlRTVlljR3lSb2p3L2dSUVE5Q2xrL3dnMi9VV1krWkVGWmlqUDVMenUwY3Bs" +
                "WDFLeWdqeWFpSktTa1hKYVg5ekR4WGdvV0UzdU5pUVFmZnhhaDNNUk8vWU0yL0JBYk1mbEFGdkRSWkhvRDF4UWVLakw3T2hV" +
                "UjVheU13Zkd0YkJLWUxBUHpJdnpIZUh5SThkNEtLdHBXQUtHbDZ3QkhVem1vWDByVUtCQ2xzd3FNOG1tMGNPT2duTUFnalpL" +
                "MTNTRjdLODFDeFdNaXpsYm4yaUNLWXBwb2t6TWlEOVJHZzlCV2NEY1Jaelk4VDI4YVBrUWRlejdqR05YYVlZVFRKQjk3Mkd0" +
                "YTRoRTU4QWdiRkVTeEpOczdFUHdrSkRMV1dLYU81aEQ2Qi82S1U1STdIZHdMRFVvdW1BTXdJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCU1FEOCtrRDBOSGJxdU40bE0vVFk5dGNLOFht" +
                "akFmQmdOVkhTTUVHREFXZ0JTUUQ4K2tEME5IYnF1TjRsTS9UWTl0Y0s4WG1qQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFDNWFvVU8wYXc5emFiV2JwWDFPZzFtZWdBN0V0WjhHZ2I4WmJWR2srOGs1L2FCU0x5cldjQXVrRzhmNExQZHQxNXUv" +
                "ZmlIdzVubjRESWZ1MDl6OGRXcnFPV1FIanlNM3V1TklFNENyNy9tZmtxaEhNNmYxMmcxM1FPSmpJU0x1eDYxN0pLU25xbklt" +
                "Um5uYThlVFcvYWtEQkd2aDZPY1AwYTh2QStWSnhZcXJjL09rQ05kdlF6by9oK0VVRWtiWjNtb2c4eGhUUSs2MmZKZCt2bmc2" +
                "YTYxZjQ0U1V0b05PVG93eWY4c0gyWG1jenM5ZWVFTjN0VG00dlRFU2VyZndzNGptN0hySHBFeHVmN2FnSDJjZjdrTDd0SS9P" +
                "SjZtK0Q3RjlVeWlEcDJlSjlLWjZWM1YwSDJpMmg3M01pbTlSb3pwOWUzTjljNi9hbStha2EyY2JNUjE8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5ld1FQckZZWXZzb2EvVDhjNmpWZTEyQWJJd0NjWm1vWGxnd0pS" +
                "c2hrSVpCK2RaYmpNNVlJb0NFeWh2WjhlVDhmbXB6ekl0WEh0aG1DUzhDVVVaaVpHRkova3JUUlFaZzc0NjRKM1dSTmlVVmFP" +
                "MDRqMm5Ib0Q4dHM1cjZGSGlnbkRUL1ViaS9EQlFCdUNNMjgyZngvZjVXWWhER291WERaZ3grc3NLdU8yR2FNZTF5SFMxUTZT" +
                "K05UM3QxL2hSaHVzNmpBbWhURUxRMHFPOGt2TTBDNlcxL29aQmY2OWNvNFJNWDByOGdHRlR6RmNwaFZxUDdvM1R0QjkybTRq" +
                "MTZqZS8wMlU1SGVnWkRMQ04vNFJmdFJ1WHRYbDBPNElYUWhPdUhYVFloN21DOWdFVnNKa0FJUDhmdFl4TVFJbE92eGZ6MThi" +
                "cStkbnNQbW8vODdabWg2dWc9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "RENDQXVDZ0F3SUJBZ0lVUjFEa1NjYlR2MXcrc1B0V0I3NG9tOW1BSmV3d0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUF4" +
                "UHduUkdrbU9nandlbzQySDNNYTFMbnh2VzlkNmxFOEtzQUVWUGIwR2NHVVV4Ynk1M0RKRnN1enFuVlorZWk2S0tsd085L09p" +
                "TFArZVhRa1V5TGFPN05wM3p4UXJxMWRNOHJhaXRIbXdOeStuSGJ1VW0zMDVrNDExbGpvVnR4WXdadjRFOFNRZjZIYlFZelJm" +
                "YW9VcnlKOGYrQkRRM2IxdGZpWWU1dS9QWnFWOHhKb05obENyTlYvL01mSWN5Sjc4TjRkRWp2cFFySmVPUUM4dXBjc3pidWo0" +
                "aGxtd2lGVGlRNjJlQ08wTFBvcHZLTWl0V1kwdVBlRGI2bURlRXkxc2JScVV1Tlp4ZWJqdkdqT2RJYm9wTm5UcGxSaTFXWFJU" +
                "NnV3SDFTbHhSTkdWN0lpMTVhTlBoRUFOdXFCNkt2YUYrcVl2bFllS2lMOU5vRzhlR00vcXdJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUzRucUw2UG80d05rMytDM3RkSy8xYWJWZml5" +
                "VEFmQmdOVkhTTUVHREFXZ0JTc3lGWVhlMGIzUmVuU3pQbzJObVo3ZTVkc0NEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFDSG5kb3Z4c1h5d3c4REpNNVhvK2VocEYweHhhVGpwTzZ5UFVrRGNFYnArU09MaDhjeTFZODJmSUFwc2pwQURqeWZv" +
                "OVE5ZWJjTEdwRlJlNlE0dHgzYWpXcm1pNWVvWU1DRklLeElQM2NNblJmb01jeHZVZzlQcExWUzRZcGE4VklBaitNc09DeUZ2" +
                "UE9yeU9Lcmc3c0szbTROZm51anJKejA5OVdWUW8za0N3Tlg1cDVySW5BS3dZQWVnbnJ2UTZJTCtuRU9KVlNsY3pOWE9LTXds" +
                "RE16Um10NUJhK1RaOEZqOFptSytTbGpmRWJ0UFZqNlpaRVFCLzUxNWNNZWFxcTRaQ1h3OWREOFROT1dQWlUxTy9ybXFRc3pj" +
                "RndKVzd5OXJaMEw2dFQxM1RDSzFwWGlmUzFhSldmbWIvalZDMUZNMEZIVURiR2lHeXBzSHJNdHhCZ1A8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5Tc2xhTzZzRGc3eTU4Z0NqV2c0TmdGd1F0NlRza1JuYWgzSHhC" +
                "WEZEdHpJZzREcDZxV014VDJ3M1pnVy9MYVJXWS81TzE5bTZkTzFBUTNLSHdVVDM1NkhMZzFSaEZvcFpaM3V4bTI5TGhWNUZV" +
                "ck5WTXJNZDBIL2lweXZmSk9YZkNJNlMzK1JXOFBrS0p2WHk1Mm5Bdk9tbG9CdTNqTUhISlhDaE9zZG5KWUVZaUk0Y3c2OUth" +
                "bnIrN1RRYnVsaDhpdkkrMjFTOUxwbzJ4dmtJN1poNjZCU282ZHhONStJYU5MSEM4c25tdEFsUU5wRjZreXVTanh1RkI3alRn" +
                "YUFqdmU0a3lQdzBsZGNiSlN4aStVWmQ0T3dBWSt4QmxRTkFsSzRpelQ1VlRId1pMUXkrb2NBK2lISWRSY1NSV1I2b3lWN0Nm" +
                "cC9vL0lKbnBKR1k2NDhzWkE9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "VENDQXRtZ0F3SUJBZ0lVZjdGR1NWUDQ5Z01FWGVoNjRKTEYyNXJGM3cwd0RRWUpLb1pJaHZjTkFRRU5CUUF3UmpFVk1CTUdB" +
                "MVVFQXd3TVZFVlRWQ0JqYVhwcElFTkJNUXN3Q1FZRFZRUUdFd0pEV2pFZ01CNEdBMVVFQ2d3WFUxbE9WRVZVU1VOTFdTRGln" +
                "Sk1nYW1WdUlIUmxjM1F3SGhjTk1qWXdOakE0TVRReE9EQTVXaGNOTWpjd05qQTRNVFF4T0RBNVdqQ0JnakVyTUNrR0ExVUVB" +
                "d3dpVGtWUFUxUlNSU0F0SUhCc1lYbG5jbTkxYm1RZ2NISnZjM1J5WldScElFVkZWREVMTUFrR0ExVUVCaE1DUTFveExUQXJC" +
                "Z05WQkFvTUpFZGxibVZ5dzZGc2JzT3RJR1pwYm1GdXhJMXV3NjBneFpsbFpHbDBaV3h6ZEhiRHJURVhNQlVHQTFVRVlRd09U" +
                "bFJTUTFvdE56SXdPREF3TkRNd2dnRWlNQTBHQ1NxR1NJYjNEUUVCQVFVQUE0SUJEd0F3Z2dFS0FvSUJBUURBVXNXL0xacTR0" +
                "YkpCWkg0ZStkTWV2bzdmRXg3cXlqeUlSRXdydCtiRUtmVndHeE4xajJBNm45dDlwbTVvYzFpcy9RRi9ZcGZRMFpacjR4QlFI" +
                "aFV6RDJ2UUVRaG5PY2huaEtPa2NnWjNkNVU0K2pBK3hvVVQrbjJRUkVSVm1lVVhOVkFpYVIrRzR4QlZKSndYVHJTc3NvcGhX" +
                "NGNYQ3ZmaUFHR0QrSGtpM1JydUFWZ1dvTlNzUy91V2Q2eG0rTXkzeDk2TUc3Q3NDMDExSjU0d0RyUVFZVlhib2ZGMTRkdStl" +
                "YnlxZmQ5M1NWSlp1dFhZZ3A3dVByRFhROVRUQWcxbGtQdDBxeitWSzA1VktQYzFCa0dSRnBtcTB3Qm5jMDFtOGFkeXN1Z0p6" +
                "dHNPZXlvNXduNExDRENQN2lhN21KNG11U2RVczBtMFlSNGpEUDN2WGc2REFnTUJBQUdqZ1prd2daWXdEZ1lEVlIwUEFRSC9C" +
                "QVFEQWdYZ01Ba0dBMVVkRXdRQ01BQXdIUVlEVlIwT0JCWUVGSHlTQ3UwUzdJUmQxdVBaaGYxY29iM3RIdjhjTUI4R0ExVWRJ" +
                "d1FZTUJhQUZGejBSWWlES1NCOGdMekpVclAxejFDS0gvdCtNQjBHQTFVZEpRUVdNQlFHQ0NzR0FRVUZCd01FQmdnckJnRUZC" +
                "UWNEQWpBYUJnTlZIU0FFRXpBUk1BOEdEU3NHQVFRQmdiaElDZ0ZIQVFFd0RRWUpLb1pJaHZjTkFRRU5CUUFEZ2dFQkFBVm50" +
                "VGZTS1IvY1lxUExZUUo1M0htWHBtSTA1T29OTThVcnhBUk11UU9RM01MK2hDQ0hYVktsQjJHdk02aUh5L09sWGg3dkw5dWVS" +
                "OWZSOWIwTzFoZUdvNStZRU0xaVMxV3dnS293K244aXV1eWVXczV1b1F6YVI1R2VZSUlVOStXRDVDSkdrWStjU0NlVGxwTlZG" +
                "WVBNU1pEbFp1R2ZFSzFtODFETDN6eWQ0bWJ5ekkxYkNXa0dLSXNuODZQN3RBcHJOVSt5M2JIRUxuSElpd0w5RGsvWTEzblAr" +
                "dE1kdi9SWHZxQ2RHb1YyK053RWlCNEtJOCtLenE1T2paRmxYN0pIbkV4L1dvVXprVEJSTStveElSSS9zYVBJdnA4SStDMkRj" +
                "WU43YkYzMkFGcGc1aVNtbmRMUEV5UklZWXgxZTRCQnVCcVQzQXk4VzRaWHRBWERvS2M9PC93c3NlOkJpbmFyeVNlY3VyaXR5" +
                "VG9rZW4+PFNpZ25hdHVyZSB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC8wOS94bWxkc2lnIyI+CjxTaWduZWRJbmZv" +
                "PgogIDxDYW5vbmljYWxpemF0aW9uTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhj" +
                "LWMxNG4jIi8+CiAgPFNpZ25hdHVyZU1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZHNp" +
                "Zy1tb3JlI3JzYS1zaGEyNTYiLz4KICA8UmVmZXJlbmNlIFVSST0iI0JvZHktNzNlMTdkYjktMDViNi00YjRkLThhMmMtOTg2" +
                "YTYyYmNkZWZiIj4KICAgIDxUcmFuc2Zvcm1zPgogICAgICA8VHJhbnNmb3JtIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5v" +
                "cmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgICA8L1RyYW5zZm9ybXM+CiAgICA8RGlnZXN0TWV0aG9kIEFsZ29yaXRo" +
                "bT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8wNC94bWxlbmMjc2hhMjU2Ii8+CiAgICA8RGlnZXN0VmFsdWU+Wk1vTnVtNFBB" +
                "dW1BWitoZkVqMUVjeE0xUEpMb2taejZFd002MnpHV1lpdz08L0RpZ2VzdFZhbHVlPgogIDwvUmVmZXJlbmNlPgo8L1NpZ25l" +
                "ZEluZm8+CiAgICA8U2lnbmF0dXJlVmFsdWU+SmdyUnlWa203M0t1eEFvR3BBajJKTlBEc0cyTGZlYzQ5bGlISjNmM25uZlZX" +
                "VHg5Nk5aTkxZeFpWMm0yVnpZQWNReks5ZHR6YUpsNVZEVTRsaDhkSi9IOFowWENuT1krWndnOWRHNDFCMXdPTnJabVFmWnJH" +
                "Y3haY2ZrZUpMaXBoT0RlQ1gvcFJ2K0VYZEVNWEhNSFdXc2xXTkhQR2FSOXAwRXF4WWc1MWl0eW9GeEFFYTFGaTRpOXZBSU4w" +
                "bzIxSHNkK29hdWQ1OG4ya3VMK2Z3UFJBc1ZlU2cwNmdUcmVWT3YxWVFYUWI5aVFGdi9lMjRNd1B4TnpTTkJYVzZ1RStnbUI0" +
                "OWtqakFTa1lWK0lHejdxNXhSZWdrUlpFWXo2bGtrRmlDaEViQUc3cElxdkwxVWNuWW1iQ1E1Z0dEOWtudGtZdTl0RExZTUFy" +
                "OE5wUXpNZzVnPT08L1NpZ25hdHVyZVZhbHVlPjxLZXlJbmZvPjx3c3NlOlNlY3VyaXR5VG9rZW5SZWZlcmVuY2UgeG1sbnM9" +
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
                "ekNDQXR1Z0F3SUJBZ0lVRFBIemNyOWJzeFBVSEM2anlzUFUwcXpiVEpJd0RRWUpLb1pJaHZjTkFRRU5CUUF3U0RFWE1CVUdB" +
                "MVVFQXd3T1ZFVlRWQ0JEUVNCd2NtOXpiR0V4Q3pBSkJnTlZCQVlUQWtOYU1TQXdIZ1lEVlFRS0RCZFRXVTVVUlZSSlEwdFpJ" +
                "T0tBa3lCcVpXNGdkR1Z6ZERBZUZ3MHlOakEyTURneE5ERTRNRGxhRncweU56QTJNRGd4TkRFNE1EbGFNSUdDTVNzd0tRWURW" +
                "UVFERENKT1JVOVRWRkpGSUMwZ2NHeGhlV2R5YjNWdVpDQndjbTl6ZEhKbFpHa2dSVVZVTVFzd0NRWURWUVFHRXdKRFdqRXRN" +
                "Q3NHQTFVRUNnd2tSMlZ1WlhMRG9XeHV3NjBnWm1sdVlXN0VqVzdEclNERm1XVmthWFJsYkhOMGRzT3RNUmN3RlFZRFZRUmhE" +
                "QTVPVkZKRFdpMDNNakE0TURBME16Q0NBU0l3RFFZSktvWklodmNOQVFFQkJRQURnZ0VQQURDQ0FRb0NnZ0VCQUttZzVYRXhh" +
                "NEJ2bkh4OEp4dHJIUkE4V3hMeWJMMDNKZFR5VEx0U05zeHZZanhIR3MrckI1emlyQktoUCt0S2hpSHI4NVA2RTBBaVl5QTVK" +
                "UG1za1p5SDhKaW5tTmpNKzNzaGJ0QzFpbWsrbDZPL2Q4UGRZOEcrcnBmZFJOMUZqS0ZzTmpoVXduZzF3MGtFdEhuK2ZJYW9L" +
                "a0NwblBSNDN0Vk1pK1lvZzBJRWhUbXhTQ01hKy9pcXdSdWJUK1JUSHAveG5Pd3JNTEl4OUlFMUEvSVlkKzZpTWFvYTJYZDlN" +
                "d0p5NldKaVpXM1NROFBrS3c3dVNqbXovUVVGVTNuZDBRQmNqd1hlN0hWTitMVGdOdHlCT3RKeUp0Z2R4TEpaVFRHRU5pNWRX" +
                "Wng4YjhjemtWVjMwNWJjWjdteHQyTnhuZGxYNG9Va3dLSHB6M3I0dCtJVmZhRUNBd0VBQWFPQm1UQ0JsakFPQmdOVkhROEJB" +
                "ZjhFQkFNQ0JlQXdDUVlEVlIwVEJBSXdBREFkQmdOVkhRNEVGZ1FVc2pmeERBSGpNZ1VSK3h4QVN4TjFvK0lnY3RRd0h3WURW" +
                "UjBqQkJnd0ZvQVUxQWw0aFBTTUhtVjJDSTZzVDJWUDl2ck40djB3SFFZRFZSMGxCQll3RkFZSUt3WUJCUVVIQXdRR0NDc0dB" +
                "UVVGQndNQ01Cb0dBMVVkSUFRVE1CRXdEd1lOS3dZQkJBR0J1RWdLQVVjQkFUQU5CZ2txaGtpRzl3MEJBUTBGQUFPQ0FRRUFE" +
                "UFRWVFh2bjRtNHgyQVFRdml1RjNpb3B5ZFhyUHlhSGovM0pUbzNNV25nNkhscThXajI5TlNPcWdjZ0Uybk1IVUMrQnV4bjM3" +
                "Um8xUlhUTUdFSWV5S01UZ1N4RDdjQTRibUF5a0RkeVR2WDd3QVZCTnN5OWlJRWVMdXdRSXhEUVNIS2VPRVBHcjhhMUFOSm1o" +
                "QTZyblViUzNlNUl4dU93WmtZVzNBYlAydDIxc0JQV1VlU3h2NkNtMGN1bEU4bFJaQkdiM0picjhNMWVxd1p6THFud1Bsa1Np" +
                "VGx3RWVUb3Z6dy96bnA4OHJsK0d2WTJGN2ZVdHhFa0dqWVdzM2FBbWpXelZVbFBJclJWRDFVa25VbEwyakdrOG5YeFNSMDNh" +
                "cmlkZEJWTkFEY1F1bXdPMm1rNGhyNFNsUFpISFBRVGhCdmVoK1NJQUtCN3Y5bVcrZWdXdWc9PTwvd3NzZTpCaW5hcnlTZWN1" +
                "cml0eVRva2VuPjxTaWduYXR1cmUgeG1sbnM9Imh0dHA6Ly93d3cudzMub3JnLzIwMDAvMDkveG1sZHNpZyMiPgo8U2lnbmVk" +
                "SW5mbz4KICA8Q2Fub25pY2FsaXphdGlvbk1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1s" +
                "LWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1cmVNZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3ht" +
                "bGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+CiAgPFJlZmVyZW5jZSBVUkk9IiNCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJj" +
                "LTk4NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAgICAgPFRyYW5zZm9ybSBBbGdvcml0aG09Imh0dHA6Ly93d3cu" +
                "dzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAgPC9UcmFuc2Zvcm1zPgogICAgPERpZ2VzdE1ldGhvZCBBbGdv" +
                "cml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZW5jI3NoYTI1NiIvPgogICAgPERpZ2VzdFZhbHVlPlpNb051" +
                "bTRQQXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZaXc9PC9EaWdlc3RWYWx1ZT4KICA8L1JlZmVyZW5jZT4KPC9T" +
                "aWduZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPkYydXpaN1dLWisvM2gyMzhsN3Irc1ZaMkJOdGtEVTVqUHVteVk1ODVn" +
                "RjV3NmtCMXRheXJDMFllVDFEUlQyMG5ldEJ0ZFI0SFk0QUlrNjRBWG9hVjM5Wmc0SVg5bmxyU0pBTnFwdUdXRkNZUzJPSEln" +
                "eloxZGhWYW9QQklWc0ZvVkErakZTYTJ3NDJuZDNoY29ZNHExTXlPWmV1dVIrbHNGUUgvYmVkVkJ3ZlpnZjdjVytjSFVtRjVu" +
                "R3FoTVdzbXdNc3VpRFNab2phbi9WZlRpMWlXNmUwa1c5dzVjcU5XODRwNjd4M3JnUXVnVWtDTzZ4K1cyRjNUS2JjY2dEQ0hz" +
                "bWFyUzUwWTVMbjdwZkdjL3cxVVk2QVJ6RWJ0VVNwcTlJdDc0UmlmRkx1eEJzTlc2SHN4MXBrZ0NrTllKbVhhNDZTeTdBZElE" +
                "dkNlclhTTUVTTFJqQT09PC9TaWduYXR1cmVWYWx1ZT48S2V5SW5mbz48d3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlIHht" +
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
                "RENDQXVDZ0F3SUJBZ0lVT3h3WDU5SWRSRXpGcjJSMlBldjhRUkliOWo4d0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFs" +
                "VDNvUFVMQzg5OGoyTXduamNIdUpMYnk4dzAyU2l3emhSZDl3c1pZTmp0TzlkU1FPS0ZZTTlkRlEvZ0x4Yy9ibWtnVzBSQlp2" +
                "a1gzbHVFQUJ0MDZycGJ5TDFXbDZwdGFjZlZ0OEJMSlJzTUZRVHlqTU50ZnVRRHdNR0UwS3JydmxocHlpYzNjMHJ2YXFrazFu" +
                "SXZmbDlxTW9qN3VBS0lXbytITy9ETHpRTFZFNG1ZdWdxYmR3L0N5U3hmZHJGdCt0UTRqZEt6TXRPTUx1aThTOHRYemVzMnMz" +
                "amVvL2NTNXFVQVZOWHd6VWpmOXBNMGlnNEV1amV2NU91Rmt1d0RNM3BUN3J5SXBZKzlrWVpKZVprUFlVaVhWV0Q3ZWtmdlA0" +
                "Ym5uclQ1M3I0RUNDQTNWN3BBdUhUcms5RkJML0Uway9NTnNVUkVmYWd5WGp6T0xSdjZoc1FJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUzF6TEd1UmVyK3VtbFhtTlFsb0VodmcweE1L" +
                "REFmQmdOVkhTTUVHREFXZ0JTc3lGWVhlMGIzUmVuU3pQbzJObVo3ZTVkc0NEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFBZ0FGcnd6VVZPZFpqWWpVbStTNVAySmZ3bDkwbDFRWVozUW1MY0RYdzVSR1NpSHZZbGl3bWpoNkYvQ1k4Nk9WeEEy" +
                "Y1g5N051RUhlZWsrbHhmRmpHcVdtdS9vN3RBNzQvUS9DQzZIUlZzQ2JrTVlLVVdON2hVb3k0c3Awd1BQenhFZUI5aWY1UnpC" +
                "cXBYanEvVTM1cjNtRkVnamhNTWNMUkJReXNQaUI2WTgwa0hlbSs1eG5RN0REVnJpOFlNMm00N2RCU2E0QlRnb1p5MW5ZYUdT" +
                "NFVpZ1BKWXh4OUlvL1FXamhkMmJjZjkrbjF0VFdCTUcrYk41Yk9FWiszZENUbDVWZGd5VmdSVWVmTkVwa0RheHFCN2xBYlJY" +
                "SmFVS0J3c3pWWXhPUUMzQ0Jodzd6RkdDTlE2QUxkZkJkWW81UFRFWHl6S0dsdHlXL3A3VDkxZGJIbTE8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjc2hhMSIvPgogICAgPERpZ2VzdFZhbHVlPnNJ" +
                "djJoM3BpcDRuZW1NMkN0cFNJckZtMjVyRT08L0RpZ2VzdFZhbHVlPgogIDwvUmVmZXJlbmNlPgo8L1NpZ25lZEluZm8+CiAg" +
                "ICA8U2lnbmF0dXJlVmFsdWU+WmdVdEttd2pKc3BWRjZDSnZvYnc2SGtLdTc2UVVOOTdZd3NEcmNFRm5oVkxWay9sZ3N2WUFN" +
                "Q3gwYUtpeXBXMjJ1K051ZmV6REY0RzNidnhPbVNKTUhvYTRSSGpaOHllTkVLU05DV0h1ZnM3TWNYdVg1SGR4UDNSMmNTUWl2" +
                "bkpCUTk5My9qRHVrcHRUc3duYzV2SkhxYzFoSmdqc0lzQzVsQjVKWFYwWlhneWwrVjAwbGRyMEVxdy9YaW1LRlFuYWZQRXRR" +
                "WHNvSmRXRHhsTi93cVUxcnFadEhzZVZUQ2JuNHgrNTFvYUVxMUhIYVNvNjNCRkx2bzFKcnNDUWc1dzFQMkdKQ2xkSmZLbTd0" +
                "aXROY2o3dm4yVXlKbHozWFQyRjVCQ3FVQUZhSVFrb0wxSC9SOHZtbExTb1V5T3JxRkgvRWppdEwzUmhpQVorK25pT0tybEN3" +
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
                "RENDQXVDZ0F3SUJBZ0lVQjZzTHdEay81WmsvcVo2R0JzTUhFa09XMytzd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFx" +
                "L3pQMDQvTm1LaXhOd3lLR2g3RVdzUHVDVU5HazBCRlRENnNqREtoQlYvY1lnM043Z3NHMVl5V2NNbUZBZDI2cXJmK2NLb3Vq" +
                "Mi81Ymx0UlVIOHc4NDlnZ0JSZnUxWnpMYnZsczF4elZ2MHh6SXNnREM0S3d6WWVYMXV0cU1nbVpkYkVIVVhUQ1JwY25YbStl" +
                "b0pzZ0d5bzdWNDVzbGZHUkZNNDlMTyt6b2grakUwUmhpUzJkdldpL1VPT2F5MGx6cUlGNWo5c3l5Rk9tYjludVEzekhCTTFP" +
                "WXl2TEJGYnA1QXk4bFlhSmE3a3pJUG5lbGRXWFdaeHNPMUFmNDEweXBxdEFTVWxQTlFwTjVncHd3TjQxZFF2cEhTRjBpRGo1" +
                "TTNkRUZGT2lrcTluOEdVUHAvb2JPSTFJQXpuSmJCU0gvWDc2ZlA4bmFINm9XeXhvTVVDcVFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUjl1QVo1TzlTUjgzZWJEb21RdkhPUGczNWEx" +
                "akFmQmdOVkhTTUVHREFXZ0JTc3lGWVhlMGIzUmVuU3pQbzJObVo3ZTVkc0NEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFCL1BxWktFL2tqbkxsU0hGTC9HV0p5MG8vdUxrRmxkT0RvL2dMWVpuZ3kzTUlaUzlheUthaTNMb1Rva202SU5TbkpU" +
                "bjdxdnRtdzczbGVjb2dEdmZyZ2NjaitZcXZxbEV3cy85amlndTlxTEMrVEE2RU9BTmZSd2t2TXUwMkJPTnJiTEhqZ09lZ1lX" +
                "T0ttU2tRWnhZSEtaaTdEUncrcTcwYmh6eFljOE95M1R5ZUVrTFZpZjF6QStkeWxWTjA0NmZ3TWtRWVROYWdweXVGdHlIN2h5" +
                "b1RRSG9IemN3dEtQNjcyQmxxbERCQVQzd3doZkN1Nmp1L0tFVFdyVmg1Y1N5ZGFlM2xpbmhFcCs2K01aV0tWcmt2RjdqT0ZR" +
                "Z1hlaTdsUzVhWkh1ZU5uNXAxdGIzNnNXSXZmenpFbkZlZkltVDU1NXo3a3RWTmpMOGRKQUJWaUQ3THo8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMC8w" +
                "OS94bWxkc2lnI3JzYS1zaGExIi8+CiAgPFJlZmVyZW5jZSBVUkk9IiNCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJjLTk4" +
                "NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAgICAgPFRyYW5zZm9ybSBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMu" +
                "b3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAgPC9UcmFuc2Zvcm1zPgogICAgPERpZ2VzdE1ldGhvZCBBbGdvcml0" +
                "aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZW5jI3NoYTI1NiIvPgogICAgPERpZ2VzdFZhbHVlPlpNb051bTRQ" +
                "QXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZaXc9PC9EaWdlc3RWYWx1ZT4KICA8L1JlZmVyZW5jZT4KPC9TaWdu" +
                "ZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPkNjcmVZL0trdkFtWTRNVUpRek5DYlovcytmM2ZzN25lZGpLZDFVMWIzQmFE" +
                "YzZvNjAxZkhVd2NyOFlaTTI0aGo1MDR3V1FZQmhaKzZVYnZ6K0Z2aDNPRUpTYjViQU5iTUxnaEdESmRHS2x0dGM3cFZZbjJk" +
                "bHRIVEZTZHYrWStoUnhrWjZhZVhsdnUzUEdHWjlhYXBveUhSMVNRNVdhU1pYSXFWQ0lBZ25kdGhXTHB4MHhrTll4SG1qREg4" +
                "b2w2Unh0Tjh6Qm80YXBhZXp5N0s4K2JLTUExVzdJTHFuYi9MVm5XMDMxSFBKcmlsVytHeTZSSG56eDJwdHVnWVhydmpmR0pX" +
                "UTZwbGw0ZjZmMWpSSVFuaTZsTlF1MTNWaytFWUFLOWVsMSt0Z25oMi9QdEExN3I1UGN0VHdBbExDaUF0TTJDSEE3eVdSbXdM" +
                "d0FvZWhNaGEwZz09PC9TaWduYXR1cmVWYWx1ZT48S2V5SW5mbz48d3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlIHhtbG5z" +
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
                "RENDQXVDZ0F3SUJBZ0lVRCsySmRaS3ZqYzdIMEltSGQxUUw5dTkyZE9Zd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUF4" +
                "dmV6VFVDZ1ZKRkxDSlVldFNrSUNjK1dLZEZUSUg1MndpK09JSkYxeXB2SnEvUHRlTm5sMjE0SEtKTkp5OGZXbkxQeWtOYm5w" +
                "cjczcnl0cmV3UlVFMDgyQ25zVVZwdTlxMzJNUGxvWk5TbEJ2S1hYZjVhQ3o3aGlSeDRVZnZTc2QvbzRFSE9NQ2k2ZTF2MUo3" +
                "Y2RYaUdRUGdibXZQRTV2M05hUVZEYjZWS0dvaForWVMrRzdZa1VCMCthOFQydGw0aFlKNUZUMCtiQXpaSzVnUlM4UUZkbUpC" +
                "Y3k0c0IraTFTOWdLd3NTNG5pRVovYWR2MmNRRjNlSmdqNXNXQm5aZHh5aXhRNmdCbWZvN2pFRnIrbDNLNWFwc2FEZXZhSHZF" +
                "UVU1SmEyd24rbkNaWWZXNnBRS3FWM2svMEJ3V1piYXlZYjZiWDdFbzhPMjZyYnVIdUJrUndJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCVFZQRjJENUFjaW5Kcm5wdE5MMTdzbzJCMUxK" +
                "akFmQmdOVkhTTUVHREFXZ0JTc3lGWVhlMGIzUmVuU3pQbzJObVo3ZTVkc0NEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFDb2d5WkhqZEhERDI1eXVXNk5GR3ZxNUFxZVFrUTNqRGplQVFmc1MrVzh5bTkwYkxJMWNITGk0N2RSN3NaQlYzdnQ2" +
                "RXIwaUdnT1Vua3laeHAvdS96cWU5VHFYeVNHak5adm4rZDFuQm9xQk9od29LMVo3bSswVlZDWjMrZ1N3WURTOVhIa2VyRXRL" +
                "cEtMdUp6WUU3R2NEVEgxQWFTRVY1MEwrVS9hL0Q2aUFDQ2dXZXIyazhGcXZWdzY3Um95dThBWnRENmduSVpUb0FGYU1EM1cx" +
                "eHJDbkNTZFo2dG5BYmRHdTZaYzJYT0FqMWdoOEMrQzN4VDhUWVBCSXFiY2ZHY0ZsUU5nM3lYOGY5Y2Z1OGIwTWRDL1Q1MllM" +
                "ZkxyY0g0WXVvK2diOXB5SWpFZVlZWlJGc0RBeG84dG5lK210dno0VDNseGdnYmJZeUNKeTkybGNVbGc8L3dzc2U6QmluYXJ5" +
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
                "cmVWYWx1ZT5ZaU5WcnZIWE13L3FiazViRC9EVE94NjU4QjdFNEx4aDdqTTBteWI1MFZmNWFXRU5IL2dBMDhISEtsQncvM3pi" +
                "OWV5eWlMVkhiaG1yK1dCbEwwVjlLa2ZsK1pRWURjUnFzWWxUZnc4Y1M5OEp1UFhENjEvc2tZNStzb2ZUbnNJTWF4a1NReDJR" +
                "SW9xRE1oeGdvUzdOU0JBdmMxZEQ2Q1lycXJlV0NRQlYzc2F1ZUgxSTlSbHNNYmdaN21jNmorMjhRcjVKVFdUOFM4NTYyaUZZ" +
                "YmNYeHE1U0lXdzZCZ0pOY2NwRnh3Q253Vm04b1phaXErRTZjUkVKYWdBUGFGaVdjTEd5eFJkd1VKVVo0blRKejRuREV5TjRk" +
                "Y1VVdDdyTkJwc1BwRTFmdTdRaWxaazN1OTRnNlE0RU1hc1Bwem9maDQ4czk4R0RtN0R1YktGM0ZFN0VDUmc9PTwvU2lnbmF0" +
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
                "RENDQXVDZ0F3SUJBZ0lVRmZBUXN6QUwrQUhBL0JxTFBFaERWYUpyREFzd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUE0" +
                "bWpMKzlRODNwbUNsMzdMV2FBclY3UC96OVhQdjdMU3BMM2RHMGNLZ0pnTXZVcHpFVVVtMnM5U0NuME4wQlR4SzVYaUFick0x" +
                "TjNkQWJYSFNjWEkyTUdOTkRocmlMSldNbzA0VmYwNkxHQXBTdmwvTUEyc1VoYkxlZklSaDA5RHlwWUtxTFhjZTdxdzN5Nkp5" +
                "d2JiVVFSVkh0ekFpOE50WmtsbS9DTkdyeU45NWRFS1FyRDdkV3J4S2FhUmFRQkwrMjFRd2VvMnE0aDA2dFR6aHROVW5ON01i" +
                "UmVENXdoelp1V2FWMDNqbXo0TitnSzFtd05Scmw1RzJoMUtVbDhiY0E5dUJFZXRiU21razRsRkJFMG52dnUvUzkzRmNWL3c3" +
                "Z3NiNUE5bG0rRzVQcGgzQTRFWDgwcXFzOUpYSmxZK3pOU1lBWUVPU0owRExpVDJmb3hEbXdJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCU2x3REJvMmFYOEJhbnRZWjl2dzV5SXZnaThC" +
                "ekFmQmdOVkhTTUVHREFXZ0JTc3lGWVhlMGIzUmVuU3pQbzJObVo3ZTVkc0NEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFDaysvMU9lUExWb2ZMOU03bkowa0l4V08yTTUwTERBSExja0dtaStwcUpIeTFIeG9pcldBVmNVVTFLcStWaWRER3c3" +
                "OG01THhKQjI0UXB0Mmtna0IzMm5Vd2VYNXUreXVESlQ5bm93aktPVHJwTEhYRCt6OGhHRU1EMys2N0NiUnFGckI0cDBhK1VI" +
                "L2dnMWRDUk1DVkRzVE5oTjZZSjh4MGtOSjZlUFBEeUUyb3dOVndGQVppczNZNnZjbGliTEZIc2hTM05kMHVuQlhEV0hHbVRT" +
                "UlFBdUtqUXc4NWxPZXFSditvMkcrZGtiTkpQWkpYdFFIMTZ4Q3FKdldMdHh2aHpYZzRYNEd5SG9ua1I1N0FiUEhhTUJ5M0hm" +
                "TlRXUlh1WGpCVVpIa1JKU1JMeWJPT0txV2x1WGVGN2pQRzAreTlnZjFOeHM5eEtBMmRLTS9jd3VZNUk8L3dzc2U6QmluYXJ5" +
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
                "LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5PblpSZ3BXVDFZWW5YR25kVjRicW10" +
                "TXdpRzRlMGIrTnFlOUZDdEh2SktVPTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+CjwvU2lnbmVkSW5mbz4KICAgIDxT" +
                "aWduYXR1cmVWYWx1ZT5jbDVVSWIrVWwrWHpnK09rR1BoY0tKZC91TlRramZyTG1xNEFFbjVPZlpiRHhGRTlLQnhtbjZQMmF1" +
                "Sk83MmpXUU9xZWl1K28xLzJ0bnpkejlJbVlOQ29udUlIRzV5SkxDK0pMVHVlMzgzV0k4L0doRkJEWStGUUJnangxSG1kd2FK" +
                "VTFVMEd6bDZ3S3I1SWgxVXYyNEQzWXZFSkd2ZjNWQWlZNkIzcnZXS3J2Vjh5VGNUdW4wTFFHTU5aQ2R5bGU5dW1TN21mVEpG" +
                "OElJU0pRbHZBak5NdkQzMy9nRHZUdTdxeThpZGM0NVA4RWtueFdQcTh3KzZnY003cTA4WDRobGZiQzRsekY4SUhoS2JVZ1pp" +
                "T1cxUVhkT3hSSVI0eHRFdHltNkxKVC9VQXIrRmc5QXB1anYwTGtTRDdMZzVPYzB3VGtsaWxzbUIvcm5FakkyZys5RlE9PTwv" +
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
                "RENDQXVDZ0F3SUJBZ0lVQjNBTnJRS0VlV3hSSUxKVW84U2pScEFzUEtZd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFv" +
                "Zm5BaThxQXo4djNObTN4THhhOVdXcVhBVGJtUUhZSDFOcVp5MlBTeUZSZzFKUEN1elZkaUpwek9QK2ZhTkNoTjBCTnN6ZDli" +
                "VU95NmVubnhvVFN2TzdsejUvQzhSOWlhODlscmlKVm1PanEraklmcGQ2R1RDUHhhY28vcFpQaC9wbnVVY0M1NlpCU0xiUWVh" +
                "c25PazVsT1daZFFjV3M3dWg4eGVsL0toVHVYZGlFblRJNXBBakVhSHNqdU5zbW0wdldzNlFLa2tGU1daYkd1UHBCckRDanFT" +
                "NnV6Wk91Q0lvMGg1M2RlWHhQbXh2dEU1ZEJSVVpJeSt1bHpNWWszazd5YW1sUDVucUhuclZCVXgxTGVqbDlwUEJYc2xPT1RU" +
                "L2t6SXVMNFMrUDYyQndobVBLZ0VsNzNsZFRXNzNyd1oxZ2xoNnQvc2Q2VVRBaHVBRDZLOVFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUW14UHhKVXY1YVkvcmNwTVlUODdoN1UzNmw3" +
                "VEFmQmdOVkhTTUVHREFXZ0JTc3lGWVhlMGIzUmVuU3pQbzJObVo3ZTVkc0NEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFBSDhTYndSRzBoR0NNdTB4VSsyazZoWTZYT3AyVkMreFRkdnNiTlFSdUx5NW5BZys5MmdNZW9kU2k0K0tjN2o0RStz" +
                "QnFLY2lnWGtUY3AxYWg4V0FqcUxwRGJQUEt0aitlRGpaWDhQQWVJdHVUVGFxdVAvVEh5NCtUcC9pSnpXdDNKZ3JnM3BKUVha" +
                "Tmsvbmk0MTBBOTg0UlNvZk8xODZMclUxWGk5ZzAzaGZ2cnZiNnBVZlFsTkNBcjVnWWQzdTRzVnpyQ0tyNU5udDU5MXZzalJQ" +
                "dVVqNlRRcFpXYlZZREcrbjNBUUtXTEd4UHJrQjEweWdRL1YyamNPTVVUY2Y1VE53K0ZqakQ2NWh2NGhTTlR0SVlneGtFRzFD" +
                "Vkg5SFRma1BzSTh6S01PdzIxWHloYWVibjRPS1E2YytJSDJlRnNYb0lXb2lYNE9PNDE3blVXaUh1OUk8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5PNWx3Q09ES3YwbVZ2bzh0WXA5MG1Hb0FucDBPOFFEVlA0a3FR" +
                "QWxhcGdHNjF6TnNFQnZYcWtwYzE3VDBxVi9PdHEyOTE0RkExNkY4MndBTEdxa0JtaitSeUxvam11R05DTkJBdXgwN2JRb05l" +
                "TFk4UUtrU3FCeis4TlkreEdMZk45M2tUaWtFcHgvZUJyME82VXZJMFlCeGlOK2F1VlpJUVQzV25ULzZxd1Izbmc3WWtidlRj" +
                "d1p1WkE2Y3VpclJQZmhVWmZFK3RyNCtEdW1JMHlqeVUvWHBTb29qaFowQ1RaRmFzVm1zaGFIakJLaVdISm00OERPV3M4dVRL" +
                "ajlDbE5xempxdmJWRm41K1Y5bDV4ODJpdDZybWxQRU5xRDg2WUNFUnNWWmlNTmJIRHZEMGp0U3Iwa1lSeG1xcEYrS3hGL21V" +
                "Uzh3WUZ0RDJZSGtjeS9ZOUE9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "RENDQXVDZ0F3SUJBZ0lVSS9udW1ST3JQSmZUZENEbUdqS245NWpjNmJFd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFq" +
                "OUQ4WmNZWEs2b0lSSU1TQVptN1BqcnVyWXlzd2JITXA0YmZMUmxoTUlOQ0hyNkdPSHQzSE5FTllldU9Pa3Z6cXZKaUsvMFlO" +
                "OSs0bGFPbjJqcFBCYVNsQnN4dzArR0lyQUhvU2NNWEo1a3R3OFdwOUFkcWVENzJsZVd1dXYwemFnSEgxVFhuVVFlUm5MZWdP" +
                "cUxGRDBsbW1IaDRwREtBWWVaZEpYS29kUXIyZW5wQkM1NDRPQXEvbHRuTllrSEo1ZFJDQ3VwQldvMTI0NGF4MHFVNm9GYnc3" +
                "UHFHS0hSUnZ2dk5VSEVNcHBXSjRUS2d1QStMVGR6Wmwra3d0LzdEK0lxdTh0c3o2bS8xcWFycUxsdWx2NUlvSG1SbnFlY1lh" +
                "dG5IdEVwdGRZaGtMN2M2YXZYZDBrVllENHdiOWw3UE1uQlJWc25XWHJaRVZCSDBlRmthbHdJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCVDRWK1BwSTA1eDhkWHRZQXVhVEFaZHlTbU9i" +
                "akFmQmdOVkhTTUVHREFXZ0JTc3lGWVhlMGIzUmVuU3pQbzJObVo3ZTVkc0NEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFCT3dQLytyQ1BBWE1TMFdZUERLRGdSUnVuZVNHeFhueXJMNzRReVQ1eDlNTzNYcEtzN2l4TU9IOTUycWtJMlhwUkdz" +
                "Nmhka3p2RVEyZ3BLdHhZSzBDSm5sVkxERGplaDZRK04zM3pqaGpZdHliYnpMTG9INnVHNWxSb0lMaVJwMThKUExxcTduSnhE" +
                "em9OUEROQk9Vc3VKZlJseEJDbE1yQ0NyenRWeVkreEdVZHVhQmp5Vks1K3phTUoydExlVFRTNDNUTW83cjJXM0d6dEdtL1hh" +
                "bjZHRmtuSVJmcVh0dmF0aGdDUlozQ2hGWEpNU3pkanF1N2hQdWEvcWVnWlZwSXhWOHZQNmQzaExxZ3Z2VUVWZVFmbXkxWE5U" +
                "bFNLZ0x4V3FsTjlsTmtkVy9mMFhhMTBLaWZvVjRUNDBlL25STTdYS0hKL1dUUEhWcUtxWnc5WHloWWs8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5EU24vSTlON1cwTFpmRFV4V0xKSy85ZFI4aURxM0EzeGl1OEhZ" +
                "NlFJY3ZYak8yQUxFdWJjY2FpTEdsWllOTFQxMjRtWHlUTjdDaGNpbmxENW5BbldTNHBoZE50d1NyUjdBaDd0blpvYVFBOXBK" +
                "T3R3V2R1Vi9HMC8zREtXbTQ1RmxaeEJxSktNcmx6c29vdUlXSWJyQnhTMVVZcTlDODdENGV4UVA3U0pTSFVoOHExS1N3RGw4" +
                "R0xkN3pHZkRVTmpPMjhaUXR3MXVqMkx2SXo0RHY3WDFDYjlsT2x6RndSVkRtYnNpdXkrVHVBOUVzbVFCYjlOR3h5WDJuUWJY" +
                "SG5XVWh4ZldUZ00rOStHOW1zbnNieUhFUWYvb3d0RzZXSVdXRXBNZGIrUkRSbWNwRlpKK3VaQ2hBUWlwRk5wWXRPRWZnMDF2" +
                "UnlFUXBRYlQvWEVVempmS0E9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PFg1MDlEYXRhPjxYNTA5Q2VydGlmaWNhdGU+" +
                "TUlJRCtEQ0NBdUNnQXdJQkFnSVVJL251bVJPclBKZlRkQ0RtR2pLbjk1amM2YkV3RFFZSktvWklodmNOQVFFTkJRQXdUVEVj" +
                "TUJvR0ExVUVBd3dUVkVWVFZDQkpMa05CSUZCMVlteHBZeUJEUVRFTE1Ba0dBMVVFQmhNQ1Exb3hJREFlQmdOVkJBb01GMU5a" +
                "VGxSRlZFbERTMWtnNG9DVElHcGxiaUIwWlhOME1CNFhEVEkyTURZd09ERTBNVGd3T1ZvWERUSTNNRFl3T0RFME1UZ3dPVm93" +
                "Z1lJeEt6QXBCZ05WQkFNTUlrNUZUMU5VVWtVZ0xTQndiR0Y1WjNKdmRXNWtJSEJ5YjNOMGNtVmthU0JGUlZReEN6QUpCZ05W" +
                "QkFZVEFrTmFNUzB3S3dZRFZRUUtEQ1JIWlc1bGNzT2hiRzdEclNCbWFXNWhic1NOYnNPdElNV1paV1JwZEdWc2MzUjJ3NjB4" +
                "RnpBVkJnTlZCR0VNRGs1VVVrTmFMVGN5TURnd01EUXpNSUlCSWpBTkJna3Foa2lHOXcwQkFRRUZBQU9DQVE4QU1JSUJDZ0tD" +
                "QVFFQWo5RDhaY1lYSzZvSVJJTVNBWm03UGpydXJZeXN3YkhNcDRiZkxSbGhNSU5DSHI2R09IdDNITkVOWWV1T09rdnpxdkpp" +
                "Sy8wWU45KzRsYU9uMmpwUEJhU2xCc3h3MCtHSXJBSG9TY01YSjVrdHc4V3A5QWRxZUQ3MmxlV3V1djB6YWdISDFUWG5VUWVS" +
                "bkxlZ09xTEZEMGxtbUhoNHBES0FZZVpkSlhLb2RRcjJlbnBCQzU0NE9BcS9sdG5OWWtISjVkUkNDdXBCV28xMjQ0YXgwcVU2" +
                "b0ZidzdQcUdLSFJSdnZ2TlVIRU1wcFdKNFRLZ3VBK0xUZHpabCtrd3QvN0QrSXF1OHRzejZtLzFxYXJxTGx1bHY1SW9IbVJu" +
                "cWVjWWF0bkh0RXB0ZFloa0w3YzZhdlhkMGtWWUQ0d2I5bDdQTW5CUlZzbldYclpFVkJIMGVGa2Fsd0lEQVFBQm80R1pNSUdX" +
                "TUE0R0ExVWREd0VCL3dRRUF3SUY0REFKQmdOVkhSTUVBakFBTUIwR0ExVWREZ1FXQkJUNFYrUHBJMDV4OGRYdFlBdWFUQVpk" +
                "eVNtT2JqQWZCZ05WSFNNRUdEQVdnQlNzeUZZWGUwYjNSZW5TelBvMk5tWjdlNWRzQ0RBZEJnTlZIU1VFRmpBVUJnZ3JCZ0VG" +
                "QlFjREJBWUlLd1lCQlFVSEF3SXdHZ1lEVlIwZ0JCTXdFVEFQQmcwckJnRUVBWUc0U0FvQlJ3RUJNQTBHQ1NxR1NJYjNEUUVC" +
                "RFFVQUE0SUJBUUJPd1AvK3JDUEFYTVMwV1lQREtEZ1JSdW5lU0d4WG55ckw3NFF5VDV4OU1PM1hwS3M3aXhNT0g5NTJxa0ky" +
                "WHBSR3M2aGRrenZFUTJncEt0eFlLMENKbmxWTEREamVoNlErTjMzempoall0eWJiekxMb0g2dUc1bFJvSUxpUnAxOEpQTHFx" +
                "N25KeER6b05QRE5CT1VzdUpmUmx4QkNsTXJDQ3J6dFZ5WSt4R1VkdWFCanlWSzUremFNSjJ0TGVUVFM0M1RNbzdyMlczR3p0" +
                "R20vWGFuNkdGa25JUmZxWHR2YXRoZ0NSWjNDaEZYSk1TemRqcXU3aFB1YS9xZWdaVnBJeFY4dlA2ZDNoTHFndnZVRVZlUWZt" +
                "eTFYTlRsU0tnTHhXcWxOOWxOa2RXL2YwWGExMEtpZm9WNFQ0MGUvblJNN1hLSEovV1RQSFZxS3FadzlYeWhZazwvWDUwOUNl" +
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
