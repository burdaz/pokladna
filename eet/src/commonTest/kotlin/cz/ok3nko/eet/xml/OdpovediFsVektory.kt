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

    /**
     * Syntetické kotvy (DER, Base64): platná, prošlá k [DAT_PRIJ_A], druhá se jménem první, meze platnosti
     * k [DAT_PRIJ_A] (notAfter =, −1 s, notBefore =, +1 s); klíče zanikly s generátorem.
     */
    val TEST_KOTVY: List<String> = listOf(
        "MIIDbTCCAlWgAwIBAgIUBuR25m3iPcmyl9j35RyGu/8Y67UwDQYJKoZIhvcNAQELBQAwTTEcMBoGA1UEAwwTVEVTVCBJLkNB" +
            "IFB1YmxpYyBDQTELMAkGA1UEBhMCQ1oxIDAeBgNVBAoMF1NZTlRFVElDS1kg4oCTIGplbiB0ZXN0MB4XDTI2MDEwMTAwMDAw" +
            "MFoXDTMwMDEwMTAwMDAwMFowTTEcMBoGA1UEAwwTVEVTVCBJLkNBIFB1YmxpYyBDQTELMAkGA1UEBhMCQ1oxIDAeBgNVBAoM" +
            "F1NZTlRFVElDS1kg4oCTIGplbiB0ZXN0MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEA2cpWJw9gQI10Ds39SAJN" +
            "NTS9myUvxDF9YGOHhHv5lgX+8F1MzEgS2fOCLMZPP2/LHs8Z8xuBCXnofBqWCc1j5uYnTYbqGq1nEmxt5zICeORCEMlSlgbX" +
            "PQd9/H+6NucxBsfMj224nmt9EL1I09E5u3kU/ZURMOWe1NhJAP/TL4IkH/XH5185qaernrWGIyDFCPI9Kf4x1hZ4u5ugX5A6" +
            "3Pp3UNsYkkwyWXhKfeX9LAfxA2r2aaY4BLIb5IrkALr28AIP1zvtMBuI/D9u7dZ1ohJ/IOD3zAZ++OGZLhK0MiOGbGEBceRl" +
            "en5TL/+68gRjazAttF+QZBluznIhP9RY2QIDAQABo0UwQzASBgNVHRMBAf8ECDAGAQH/AgEAMA4GA1UdDwEB/wQEAwIBBjAd" +
            "BgNVHQ4EFgQU+6Zfvdxo7jmIhT4ZdYRZpTCHYd0wDQYJKoZIhvcNAQELBQADggEBANfbiP20IDf1+z0e8qkbrrSTeKS5G+Cb" +
            "C6P+eewdVM4WwTAaeVEqhtBg9RAIV2nqnrTr3vA4xmftLOkW5nzcxSdG6XaiOrM1c8mmMRZzHjku5irz5no+GrP4s7672RDk" +
            "beN287CVpNCXVVk/Zty9mDBPY9owd/U7vmIGNIw1FT0Rn2A/2Eg6yNEscgBmCPury2y/6bHnJLc42Bf+cW/aXbTEwyq8OipR" +
            "kuCncUcHLcFDeOOxZKmv37vfejxGRtOmIXa1C7ZqDdf6rt3r2k1EQLS2VXKya2/2JUrEF84rJgPl20S9REceL/VtUqMJ26al" +
            "NsDrLfriUqI9yOcQUp6yGMY=",
        "MIIDYzCCAkugAwIBAgIUQn5SMZgYtBSMM2iWIx0bmpRs3/AwDQYJKoZIhvcNAQELBQAwSDEXMBUGA1UEAwwOVEVTVCBDQSBw" +
            "cm9zbGExCzAJBgNVBAYTAkNaMSAwHgYDVQQKDBdTWU5URVRJQ0tZIOKAkyBqZW4gdGVzdDAeFw0yNDAxMDEwMDAwMDBaFw0y" +
            "NjA2MDEwMDAwMDBaMEgxFzAVBgNVBAMMDlRFU1QgQ0EgcHJvc2xhMQswCQYDVQQGEwJDWjEgMB4GA1UECgwXU1lOVEVUSUNL" +
            "WSDigJMgamVuIHRlc3QwggEiMA0GCSqGSIb3DQEBAQUAA4IBDwAwggEKAoIBAQC5eCO31PTwOW3HvVO2xIffln1o7pW+yASF" +
            "np18DGYJ51ZdpHSeph4DE3IUWKa4kqA4+X5CgiSecVmKina3rgg+vWWco90nTXkyWddTdkmd7LXaF0x1wEJ4hRJ5aA4p0rUI" +
            "my2CPh2l3fyjqXtRBBKhCgiiW4MatRNJFSX1pAC9NVlVTCaFBY3ac1kZh6V0HjoEXlfXfMa35Hu306ErhzWcxYjtHTwe5+Ze" +
            "v3kK65QKVr3ixx4Yx2cBWiYXqo9VTh4kNro6SPUdpYeK3s93ZA3TdjFTVC5icmOqaWmY8XHNam3Nht1vhbErcJYgwuFl4/4x" +
            "UfWJQ0ai89wUVOZFWHg7AgMBAAGjRTBDMBIGA1UdEwEB/wQIMAYBAf8CAQAwDgYDVR0PAQH/BAQDAgEGMB0GA1UdDgQWBBSA" +
            "spL7QMQZXZPM53ccqQYRodEIjjANBgkqhkiG9w0BAQsFAAOCAQEAC4ZLi0ns+hYTgAI+j3yMF0VirFnNAkl7KXx0rEG0D7pQ" +
            "NLsfO1AqCj02nS/toWgKaaIo/b092HzbQiKEfrifDKjxP3Ur9YOa+Gh5d6dqiiW/42nbk4/LqlMz6/Gpc+Y5OA8tTof/ZwXM" +
            "cF8Nmlap+65Bo8DkLNETS17NE0TCXZt2f8x3UYqf+zoPvTc4KJPADMjFP4Bct0txqqqQ89jIGufdUKN06EXj5r8YA+M9NTOr" +
            "aI2owQXc+WvcbalAcY5rIE/sS5NL55sHY1QkxIv4+/Jou1cYacKFKHQ2YeXkLgECV1IgvQVLxuI35p3oDAWLSJWfHstAaydS" +
            "nYs/4ATD3g==",
        "MIIDbTCCAlWgAwIBAgIUCxeoXYfpmo572GWxxtpXsL4kqucwDQYJKoZIhvcNAQELBQAwTTEcMBoGA1UEAwwTVEVTVCBJLkNB" +
            "IFB1YmxpYyBDQTELMAkGA1UEBhMCQ1oxIDAeBgNVBAoMF1NZTlRFVElDS1kg4oCTIGplbiB0ZXN0MB4XDTI2MDEwMTAwMDAw" +
            "MFoXDTMwMDEwMTAwMDAwMFowTTEcMBoGA1UEAwwTVEVTVCBJLkNBIFB1YmxpYyBDQTELMAkGA1UEBhMCQ1oxIDAeBgNVBAoM" +
            "F1NZTlRFVElDS1kg4oCTIGplbiB0ZXN0MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEA4vmxsz1bzBmvJaZen/jl" +
            "ziVLctLZMOtOx9QbcmqTQtvUFP6YKQQik6o8qEqZodrP45akV539vpg/45F12VtRaYI+Wq2KjG5q+ied4PVkIVmcCnoQpju1" +
            "kCgfeM2X7KZ/oDgmoVrYOGeDW/ZmqMwxtJyPFGhr5EISbTNgJbmLGcaVv3wPF2mxlB13/2gp0oj94cPbHdRzYzf125XBtgXA" +
            "2hHFTzNlmBxtUhYcfDjT7nETrX2z6si9H0X5nw9f66w1smnIrouMNM4eDJbrqfFIABGuk7bGQVLHncu/u7I9Wl1JKpj6k1zH" +
            "8CNPTHpF9mzwRqiFt/8HHWO7RPTmAewMuwIDAQABo0UwQzASBgNVHRMBAf8ECDAGAQH/AgEAMA4GA1UdDwEB/wQEAwIBBjAd" +
            "BgNVHQ4EFgQUTQLTyn3MENDAaTgYtgpXirZdp3AwDQYJKoZIhvcNAQELBQADggEBAJ+1RfSCVPlhz8ePaeQcEfUN8DZvdiGT" +
            "B/RWczdKX2P4iDwly9H7yculrtyG1wczyXzHvL+hAL9FZ+ECYK1iGJTCh/ws7WSvMBMRrYkgKb0mPHlU1ONmqM8pggebTaZZ" +
            "ESunXRkiPOBP9WE/+5dQTo38csH6NwlQhUuv+WNYdPLv60eQf9NR2GrNln86llThLfPcFT83ZG1YcFS44Q+WxN1b7AJsU7S5" +
            "pKlWbhlCt8IZ50uKrJuywZCAKULBWbDvRvbx0In4nfTBhCB7oqZtM0AqQdYTifpKPD+z5Az7BPRL/ylT6MwSP7Do3W4TajWU" +
            "wzFrOlww8fDraNJZjCFvM1Y=",
        "MIIDfTCCAmWgAwIBAgIUShdo+rAFohq8gK5M9txIMfxUKskwDQYJKoZIhvcNAQELBQAwVTEkMCIGA1UEAwwbVEVTVCBDQSBu" +
            "b3RBZnRlciA9IGRhdF9wcmlqMQswCQYDVQQGEwJDWjEgMB4GA1UECgwXU1lOVEVUSUNLWSDigJMgamVuIHRlc3QwHhcNMjUx" +
            "MjE2MTQxODA5WhcNMjYxMjE2MTQxODA5WjBVMSQwIgYDVQQDDBtURVNUIENBIG5vdEFmdGVyID0gZGF0X3ByaWoxCzAJBgNV" +
            "BAYTAkNaMSAwHgYDVQQKDBdTWU5URVRJQ0tZIOKAkyBqZW4gdGVzdDCCASIwDQYJKoZIhvcNAQEBBQADggEPADCCAQoCggEB" +
            "ALXeHXaLsYxD4r8UlmeajgX8lZpKv3CknmRF6D0cIgCZwRJRkhA9gq9l8mx/4oLtmlAQsQf0wVg5Yx2inLvRwsjhL3EfvAMo" +
            "prROruQRWJce8lfYlYKvH6WiyQ1wI8F2fq8JQk5HhN0OSd3czalDFv4oF8XaPQE+iW5RxaZAFSNQYpTqEmvGixxL1SsbGrrM" +
            "KnZ7m8QLQnQiE6jiaUzsQz2pVTxhKh/5vRMOid7f7ypvFl2+ZuBltAjq8m4mC2PpXeuUISESWYrQBLhgANmuN5jTOjJj7zgO" +
            "9/A3l/8/9RqspoRUKGQYksgjqo6wedrUAjxjaKNrcDeT5TjrzzpuCIMCAwEAAaNFMEMwEgYDVR0TAQH/BAgwBgEB/wIBADAO" +
            "BgNVHQ8BAf8EBAMCAQYwHQYDVR0OBBYEFEwRiCK+0CmodxjM455kGzBI4E4xMA0GCSqGSIb3DQEBCwUAA4IBAQA4NJBUQKLe" +
            "pS+7uj7MYEixPfo7FdKlPdtPowOJyUeAxNw2b3iRikvxS6hOp+fQcNZcZ/ZDCX8UQEaHj7ufkpfvuidjM2sbA+HoyIEHQPdf" +
            "lffZDPGH1UbuPkeA2ZfDnt9ueyokR9seMt0dDrcMNyi9iBiI8b0PzWfB78c3c2QsZUKtyMIYJwU+GYcnYRg/8nBILvOIAm9D" +
            "jleD4oyoxqztlMlfp4qB/FBN5Uc1YQ6T2yt7z76sOXj+PGK6TQfpbgXYb5DSCCwhc/p/zAcYCAgAK17eZ3pib4u/D2DY3DNN" +
            "LT0hv10Q6F0E29uYKjOM1NVk6Qj+96gdhpFIsnEKpTlH",
        "MIIDiTCCAnGgAwIBAgIUKYSbJ5oNxJ/NCOZ9pSnxRPyo0cQwDQYJKoZIhvcNAQELBQAwWzEqMCgGA1UEAwwhVEVTVCBDQSBu" +
            "b3RBZnRlciA9IGRhdF9wcmlqIC0gMSBzMQswCQYDVQQGEwJDWjEgMB4GA1UECgwXU1lOVEVUSUNLWSDigJMgamVuIHRlc3Qw" +
            "HhcNMjUxMjE2MTQxODA5WhcNMjYxMjE2MTQxODA4WjBbMSowKAYDVQQDDCFURVNUIENBIG5vdEFmdGVyID0gZGF0X3ByaWog" +
            "LSAxIHMxCzAJBgNVBAYTAkNaMSAwHgYDVQQKDBdTWU5URVRJQ0tZIOKAkyBqZW4gdGVzdDCCASIwDQYJKoZIhvcNAQEBBQAD" +
            "ggEPADCCAQoCggEBANiboCGtos+waICut3zxvoPgipkDhnm8P2A0FOurcEWEiSx45cJ8h+mSxnB/rPLMoyajJ3kRDYtynV2J" +
            "P14nczeS5V2YpWKH7RC18Pqrl9+8y538ExxYU7vDk809wEYrVSVUX3BEaWQkHrmOmv39eMuZgCpCa2J7EvT/F4zSmRTkcG2y" +
            "rayP7m+r2A/tAO9d3LJSm5V5jz6PTum/EXVb14mFKkn1EjeSKgMlH+SyKEo9zje7zn/WOq9NCY1Jj/mrEG075emqXvLlydgu" +
            "XdBql2iz5/ReMdyRBAtZ5IrwmoRkCdDKVCMUrIYZvkq7LDUp+TE4wE3MU9RrKzXQAC/rIL0CAwEAAaNFMEMwEgYDVR0TAQH/" +
            "BAgwBgEB/wIBADAOBgNVHQ8BAf8EBAMCAQYwHQYDVR0OBBYEFFpn71+SHA8oGBvJmO/MnOGXsao6MA0GCSqGSIb3DQEBCwUA" +
            "A4IBAQAGMiP2877VKDhGud60RbS2u9EG6nC7eRhJxylsLajXSZickSxEf6HYsOzHCZ3+tFn0iqQFZ8XlWqn9ACR/bUaf6/WT" +
            "c1kYuMNzJNJ3mbd8sWCAFpyOi1Pm26WJhroYrsFP36PJHtBe+ki80ueEDv0QSSBZpRmvqirlQS4ds+GlbgpURoguEnZUqfgx" +
            "F+/Z9UhMTUzxluS55JVmhU1DAwjT9tJjhHUuDtA2aNS0QyUxHouh4IPMikXi/ND3uKePOI1RgPEOKUdiskz+/92PuHou1vre" +
            "reUrX4UajEBdyR5x9IKas1Vu2a1g07DOnyZQkcjnUbOakC/2hsJ5gF22pmJ/",
        "MIIDfzCCAmegAwIBAgIUe4k1lKttSOiG9cpOdv7Q3ZCRtzMwDQYJKoZIhvcNAQELBQAwVjElMCMGA1UEAwwcVEVTVCBDQSBu" +
            "b3RCZWZvcmUgPSBkYXRfcHJpajELMAkGA1UEBhMCQ1oxIDAeBgNVBAoMF1NZTlRFVElDS1kg4oCTIGplbiB0ZXN0MB4XDTI2" +
            "MTIxNjE0MTgwOVoXDTI5MTIxNTE0MTgwOVowVjElMCMGA1UEAwwcVEVTVCBDQSBub3RCZWZvcmUgPSBkYXRfcHJpajELMAkG" +
            "A1UEBhMCQ1oxIDAeBgNVBAoMF1NZTlRFVElDS1kg4oCTIGplbiB0ZXN0MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKC" +
            "AQEA02twq4s7ajAjsfd/g3n1OGf25n1fCuKf6mCLdGYH9czZsDuP9h9e7w5qgSl2cKjXHUtfi4kjN6Xygxi2nXV1jOtN7VYh" +
            "vPGmh8kskqO+vmxv97ytth9EWgJ7nRI2fUNz1dXb48i4p0Lc0QZHVXW6wmcmjadpN74WGtihIv0kArIRi83sCVdrKem91GLG" +
            "RPb+vqz3fBUfGpADEJEIxqADSi/KdDmmMdtRT8p9V1UrJA/RlP0HtFMOuI0MsoiQcyVu1LWL3VHY2t4Zgesr4WE3W+QcPu9s" +
            "0RuW9ntnV9aP/XvLRF1KMEhuP++39jFdsjxqJ5s2C6o9fhA+1s3/SljDGQIDAQABo0UwQzASBgNVHRMBAf8ECDAGAQH/AgEA" +
            "MA4GA1UdDwEB/wQEAwIBBjAdBgNVHQ4EFgQU8k3FXgJp3t4eFJTR23gzAUcg87MwDQYJKoZIhvcNAQELBQADggEBALOq6aYH" +
            "ooLvm0qobetY8fmhQLYiQvNzBho/qrIUcbSW64u+ociCaHmGiwjkEzKer5k0Q484kBGwUVff6xIP3qZJ8arQgb3OYfn+m7kW" +
            "bZsbVmWyiwSo1VE0RP8w9loTnvT0ibn2X2SNUHB3ofeudbeC5L5KOXKaKub2sMMxLLPsrSbrPtU+DmukE85EmZV/Src/XHIP" +
            "BChPVPqtFLoy71acjMb7xGyVRvCr1F6135e4M2312cwbZhdHKR+Hxy8WPakhIORJTGqWNaCGZbsKE5By5aDBanOpyEXQG8ag" +
            "IhqMGCrI9E3n2lFTb3zCRxHsQqL4LPszno3LJOTPFdPfpeM=",
        "MIIDizCCAnOgAwIBAgIURJUjgRmrObd6e7+NqEJklaX2fcYwDQYJKoZIhvcNAQELBQAwXDErMCkGA1UEAwwiVEVTVCBDQSBu" +
            "b3RCZWZvcmUgPSBkYXRfcHJpaiArIDEgczELMAkGA1UEBhMCQ1oxIDAeBgNVBAoMF1NZTlRFVElDS1kg4oCTIGplbiB0ZXN0" +
            "MB4XDTI2MTIxNjE0MTgxMFoXDTI5MTIxNTE0MTgwOVowXDErMCkGA1UEAwwiVEVTVCBDQSBub3RCZWZvcmUgPSBkYXRfcHJp" +
            "aiArIDEgczELMAkGA1UEBhMCQ1oxIDAeBgNVBAoMF1NZTlRFVElDS1kg4oCTIGplbiB0ZXN0MIIBIjANBgkqhkiG9w0BAQEF" +
            "AAOCAQ8AMIIBCgKCAQEAyaDJ9f7TH5Qf5W6Fn9ATJgSNrW+XY7nqmvD3BrDtzutMAA/6g6HJYOg8Qim4Xl0r4CRTLscNJbVR" +
            "yfQFpLOaGcu14aIgFCl9Z8XWWjryR1c5fmSsmUXhJSbyUNJNH3ipkdVOmQqjQtKXKMG6AX6Us8WvGYsHIizmq4LIa2hwJTVe" +
            "CMZIiqQe4NvXFFzeEgZL49khU1RVOyieDAxZtdAgWa1eIge7o4mHkeAPY6Mm0TgQE6ZaSHOpoZQ7X2tjU6CMNL8JJaWin2dy" +
            "dbG+JhVnmMcXAzL236sBn1toBlpqeiUTf1KAtkzEyPthdqf9H2j8v2/V06uI5NGtaBjebwcwiQIDAQABo0UwQzASBgNVHRMB" +
            "Af8ECDAGAQH/AgEAMA4GA1UdDwEB/wQEAwIBBjAdBgNVHQ4EFgQUqfkr5p2AlhUy1CTCpDq5uz7u14gwDQYJKoZIhvcNAQEL" +
            "BQADggEBAFmPeYOSry5ugsM+COsX5WxzSxet7GFdSwGkyaqcTdUf5f+UNB0GIz2LwpMQeoCaI097nccF5Aiwbj8nheGXy0US" +
            "LrrxoH3KZwRuZhL4piA5F6o7a6DseXsV/udqzNTF9ua/DyF6zTH0kmoMUZ9b569Rp6C6NevvsMW6SYDZ6GXhsATUEwgoauyJ" +
            "EqvxGWBQNP1ZkGu9Aq650Gpn6AznPSL2jGy5I2m+i+e2dC2JXzmrkpMwZoa5PFdfiLIfBh5oU9hYiK7+2bdRES26lXe+PThN" +
            "xUqmK7jW99VuWK/IzeD3/m1W1l8hFC1o0Oe/YVHIIUyVLBJbfZXJe/mGSLOhxhw=",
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
                "RENDQXVDZ0F3SUJBZ0lVT3J0RW5OaFY4ZXJycll4c0tSM1Npdkl6bkY4d0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFu" +
                "WTg3Wmcyc2txWjVydGY5TWhpQW40YVd1TTVleFAwazRXMkwvbnZLQ3Q3a0MzVEJQWHNnRjJDVklnSXJWSTBEQ2Z1VWoyYW0x" +
                "bDlHeXBtSjNuTmlNY25KRkI5Vi9BSEJrMklzajZzOVArZkx0eCtSWjdmNW05VHgvMGgwYjZGNVZmb3BQSld1VStIS0EycjR5" +
                "UTJ2VW9xK1B5LzVhd3FNRDMxUTlIV0kxMmk4VjZ1MS81NUhmSHpFa0IwSFRTSHVuMXN4d1pIcEhMVzFRZDlQWEZzdDVvSmts" +
                "RVRwT1NJMnptT3ZJV243QlB4YllKTkRLK2g1cnVjSmc2Z0J5RGtCSTlmbDNpbWdEejA4R21tYjFFOUMzaVI2UTc2RUVRb21S" +
                "VmVQb1dLRDRSZ05JdjZjNm9aL1pVQnAzUHlnNSt3UG1CbHpuOXJzWGdRVnpMYVh3dEJCSVFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUW9Ha0M0NkovR3oyaW90dERTK2pNUWRqOVlK" +
                "REFmQmdOVkhTTUVHREFXZ0JUN3BsKzkzR2p1T1lpRlBobDFoRm1sTUlkaDNUQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFCVjkrMzBWcGY2dlhwVmdrZHlLZytrNkpVb09tNGZHYndOL3JiWTNpdUZsdnI4T2RuaHZmcE1lanBCRm83M1RYQU9Q" +
                "U3dMY09BaFhHOTBqTE42bXZHUzlIWmVaSEFLRlVNYzhMTzluMzREVkszQkJkUU45WTV2V2I3UHY4a2VmNkFHaFh5ZFRsd25t" +
                "bnh2QTYxbWlvc2QxeGh0SlpCS3ZNMjVWbVh2ZDRTS1pMZS91NFNnMVlRMGFSZlM3eUpqcXEyWGJjLzdRaEkwUWhVRW9ENE9x" +
                "Q3lHaUpRUzVXOXhqZEo5alJiNE9KekM3cTNBUGltK2E1dlFranJFckY2aDhpeVdtaXlVYXIrMTdnOGs3SkFtc3hiZDJ6ZmIx" +
                "N3RMMStUVFpIT0UvaHdqaGZhdi8vbURESjZYSlMzZ2NldllveThEc0lmY1FsVzU3d1VXcE5LallPeXY8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5jTVowRUtKZVVLMmxkNFZVZCsxWWFTajF5V1V1SlNNb3FLdGpq" +
                "Tkx3eTJqN2pOVGt6L0ZDejFzanlVZE5CamRSaC9ic3VTekY1SjV6SFlhcmNGQzM0Z0s2ZmgrK25kOVhXR0xwd1JYZTRRVGFh" +
                "SFdoNkRGWHZIdTlnTThZMG9xdUo2aHVPNVpmUU1OS0VjamRLV0d6ZFhLRGVqNkRKclZpNkM5dWtGYk9BYjdIbFM3bTdZSWlz" +
                "VHY3ZEppaFhoeWtCTURlMXkvQ21TL0RRYWtJSHJuSlZEd1pKbCtyQjZaZHFIZFBYVVc4MzduallZMzJ5cTQwRS9iWDVQeStB" +
                "RzJqK1U5cjA0Y3grU3BtWEVFelJPNUdKRGhDVmRtV0dQd2hYdE9sOHV4SStKYWpHbFlBdFVEZ2RYcG5nTUJJT3BjYVdtZGZY" +
                "WjRpcGhUUjA2K3JVUy9ZV3c9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "akNDQXVxZ0F3SUJBZ0lVYzNwekxCMTZwOW1YanBGelRWTWowejRtM2ZNd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZd3hO" +
                "VEF6QmdOVkJBTU1MRk53YjJ4bFkyNWxJSFJsWTJodWFXTnJaU0I2WVhKcGVtVnVhU0J6Y0hKaGRtTmxJR1JoYm1VZ1JVVlVN" +
                "UXN3Q1FZRFZRUUdFd0pEV2pFdE1Dc0dBMVVFQ2d3a1IyVnVaWExEb1d4dXc2MGdabWx1WVc3RWpXN0RyU0RGbVdWa2FYUmxi" +
                "SE4wZHNPdE1SY3dGUVlEVlFSaERBNU9WRkpEV2kwM01qQTRNREEwTXpDQ0FTSXdEUVlKS29aSWh2Y05BUUVCQlFBRGdnRVBB" +
                "RENDQVFvQ2dnRUJBTHZXbjVRMUViYlp6cFI2eFNMaVBsS25PMWpKOTVVekRhYTdzOEp6TG1NT3lya1U1OE9WbTl5WkV0MWUy" +
                "KzMwQ2RFMUgzU0hYTTMycFl1YzBXVys4QjN0b2xQN0pkZmMzQ2U0cTBIV3dNVWpEclpQMWQzNTVJYnlXWURuNmQyVXJTaDJ3" +
                "OUl4dlk3WHlSTEFrZEp0clNRS0pkRGdoenNNTTBMWWlLSXFlbytZaUd5QmhXYnRVbzkxVGUwUzlxWmdyOE1JQ2wwU3NBZmU5" +
                "c0d6d2ZvQTRrM0c5ZlFKeE8rTjArVHJrQVhzSEw5YXc1VVVjNlBTRXZ2TG5vTDdOcmpoR2p3MGdoazBCSnRGWFcvdnhtcWxU" +
                "ajczRk1ORWFFSmlIUEFyZ0NPV0U3ZVEyYnlSUDcxa2F1cFl5bTdZTnZYQktRUkN2cUZhNkZxNU96SjJPV25wT1EwQ0F3RUFB" +
                "YU9CbVRDQmxqQU9CZ05WSFE4QkFmOEVCQU1DQmVBd0NRWURWUjBUQkFJd0FEQWRCZ05WSFE0RUZnUVV4Wkk4cDAwNXhsdy9P" +
                "TXBqa2VlcnNkSXN5c1V3SHdZRFZSMGpCQmd3Rm9BVSs2WmZ2ZHhvN2ptSWhUNFpkWVJacFRDSFlkMHdIUVlEVlIwbEJCWXdG" +
                "QVlJS3dZQkJRVUhBd1FHQ0NzR0FRVUZCd01DTUJvR0ExVWRJQVFUTUJFd0R3WU5Ld1lCQkFHQnVFZ0tBVWNCQVRBTkJna3Fo" +
                "a2lHOXcwQkFRMEZBQU9DQVFFQWV3RFBRY0NKbXQ4WUZHSksyeTFwMlVmRldpbVFTdFRBN2MvWTZEcm5DL3ZEa0VVTXN4Qko4" +
                "RHpXOXBmVXlsNVNqWDgzM09DYWR0QlA4dGpvajdpRGR1MWNvdlZ4cWZUcGEwdG4vMm9vemw5N05sM3h2M2dxZHlqZ0ErbFRj" +
                "Y3dNZmJDYmRLNnUyVUNCSlNGZ1N6RmVGc1hjSk9VdHhsaWtQdHV0cHRZL01zdVpvYldiQ0Q5bnM4bEFtekVyTWRpNmRxRUlG" +
                "SDc4OWNtdHdQc2lJOXNXdGQ5YUphbFo4NG4zbS8wdmR2dEJKY09mY1Q4V3RFR2wwT0E4ZXlJemUxZ3FRZEsrQlZuSnBRMDln" +
                "UVEwSTFjeGJ5a1RjYVdpK2V5U29pRWdDSUZlaVJwdkVSWkloYXk0S3I5eHFmM1VVNjlKVkQ0V21iL2VwN1d2SXFiTzR1M0sz" +
                "Zz09PC93c3NlOkJpbmFyeVNlY3VyaXR5VG9rZW4+PFNpZ25hdHVyZSB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC8w" +
                "OS94bWxkc2lnIyI+CjxTaWduZWRJbmZvPgogIDxDYW5vbmljYWxpemF0aW9uTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3" +
                "dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgPFNpZ25hdHVyZU1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93" +
                "d3cudzMub3JnLzIwMDEvMDQveG1sZHNpZy1tb3JlI3JzYS1zaGEyNTYiLz4KICA8UmVmZXJlbmNlIFVSST0iI0JvZHktNzNl" +
                "MTdkYjktMDViNi00YjRkLThhMmMtOTg2YTYyYmNkZWZiIj4KICAgIDxUcmFuc2Zvcm1zPgogICAgICA8VHJhbnNmb3JtIEFs" +
                "Z29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgICA8L1RyYW5zZm9ybXM+CiAg" +
                "ICA8RGlnZXN0TWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8wNC94bWxlbmMjc2hhMjU2Ii8+CiAg" +
                "ICA8RGlnZXN0VmFsdWU+Wk1vTnVtNFBBdW1BWitoZkVqMUVjeE0xUEpMb2taejZFd002MnpHV1lpdz08L0RpZ2VzdFZhbHVl" +
                "PgogIDwvUmVmZXJlbmNlPgo8L1NpZ25lZEluZm8+CiAgICA8U2lnbmF0dXJlVmFsdWU+bVJNVnArSFR1aUlQalBBOUtaYVJ5" +
                "M0xCRXNtNU5HRUhNdzdrWEdtaE5NOG1JK0E4eng3QmNnc29ucEg2ZU1kM3dWWHpsanpPTjkwRDhydEducmJFa0RYb0RSU24z" +
                "UmRia2Q4U3R2QVhNbFdxQldWMWNrb3d6ekZFMHFCRHZHczVtSmJaUUJlQndpdWtRdWdaVGVMSmdORVlUMGxLRHdYMWRRQkc0" +
                "dkhYSndWVkZmVmx5Q1BpdzZCeExPc1M0RUUwOUM0L3o5U2VQbEc5MjFLQytpa0hCemhKTTRHcEZBTVhtQkV2OE1FZkhDZEtT" +
                "MW5SbURKRnZTRzVRYU5vV3JUVSt2eTZSS2p6QWVpUmxwdW1jQ1FYazFZRDFZTTJnYmxpMFRuSWpvUER3MkNZOEJvcUxIRW9X" +
                "NDJXaVlGb2c0eWFlTER4Wk5TQm8vN1FmUW1UbnJDNlJnPT08L1NpZ25hdHVyZVZhbHVlPjxLZXlJbmZvPjx3c3NlOlNlY3Vy" +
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
                "RENDQXNpZ0F3SUJBZ0lVTVd6OEZieUg5UEd0WWt6ODhNb0NkRUhaNjF3d0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2F6RVVN" +
                "QklHQTFVRUF3d0xSVVZVSUc1dmRtVWdRMDR4Q3pBSkJnTlZCQVlUQWtOYU1TMHdLd1lEVlFRS0RDUkhaVzVsY3NPaGJHN0Ry" +
                "U0JtYVc1aGJzU05ic090SU1XWlpXUnBkR1ZzYzNSMnc2MHhGekFWQmdOVkJHRU1EazVVVWtOYUxUY3lNRGd3TURRek1JSUJJ" +
                "akFOQmdrcWhraUc5dzBCQVFFRkFBT0NBUThBTUlJQkNnS0NBUUVBMnB4N3Z3TkhidXAzOVJJTGhkZjRzekdsS0tqajFpOFVj" +
                "dzZ3MTFhZTBIS2IzMk83ZHlmUUd6KzFNdU8vWG91a2dwYTV5RGovTUZTY29Cd1JoZEJuRlovZk1NTVRCVDlSaDFhdnBLWUVU" +
                "Nm1tRWxETHYvZitLVnYvTFN2QVArRUZneS9qSTJSM2RtWlA2YmVQQTIzWEJvVmRoUktRSmZtVnB4OHVFaDhwSnlnSUN6WThY" +
                "c0I2T2R6VVNjRnE0MXBNU2svbkJ1d1pqaHk1aXFhRlRiWnJMQTB5anRnT05SR3FPUkl5NWRQLzBTdW1SRzN2S3NiVTFjK1FF" +
                "VGp1ZStSb1h3U294emkxeFpsUGt1WmpzdzZ5aEJENkQwZEhrcVFNV3hJeHdpQ2NYTTk1UDF4NEJKTkx2Z0dBdGU1ZEFLWU9F" +
                "SW5FaGtVeXZrWDhLT0NDUXhFWlp3SURBUUFCbzRHWk1JR1dNQTRHQTFVZER3RUIvd1FFQXdJRjREQUpCZ05WSFJNRUFqQUFN" +
                "QjBHQTFVZERnUVdCQlE1RDVXR2NocWJwSnBaSFpDRFRCZ3A2SWJSSWpBZkJnTlZIU01FR0RBV2dCVDdwbCs5M0dqdU9ZaUZQ" +
                "aGwxaEZtbE1JZGgzVEFkQmdOVkhTVUVGakFVQmdnckJnRUZCUWNEQkFZSUt3WUJCUVVIQXdJd0dnWURWUjBnQkJNd0VUQVBC" +
                "ZzByQmdFRUFZRzRTQW9CUndFQk1BMEdDU3FHU0liM0RRRUJEUVVBQTRJQkFRQnNUWG1wSjAveFBzWFRZemxOenpZakdtd0R6" +
                "OHJCaFU2d1BubEdrOFcraDg5SG9YT0psc0R5RmRSZmJFK1JwS1BHT0dyenlMYnI5RFdWZ0lzS0ZiUFE3VnhsUlVhYURwRHlo" +
                "RjV1dHlTSmMzNE1LZWx0Y3kzMS80Q2dhbmFvUGVWbWE3WGNiTFB6dm8vMEgzWStYTGhmbUVLUlJuV3g5MlhxRi9PQ1JRRW9G" +
                "aTNud1hwcUR0b1B4d2YwdnNqblFXTXRsVmNVd2tEbXlFMXY3N0dxa0NDUlg5dHJ0Z3dSeWtDQWV0NVlOa1hXSDNNTFkwWDUy" +
                "VGRhcENWTktqSVZncW5XSnIrVnFSRWRKL1o1VmV2VVdkZ3ZqWkpNaVlOV05mRHoyRElYSEg5dE53WmhJQUdoTHVxbDQydE92" +
                "czkvRDRBUTFLQ0psQ0NCOGVNM3NJQ1Z6T0ZDPC93c3NlOkJpbmFyeVNlY3VyaXR5VG9rZW4+PFNpZ25hdHVyZSB4bWxucz0i" +
                "aHR0cDovL3d3dy53My5vcmcvMjAwMC8wOS94bWxkc2lnIyI+CjxTaWduZWRJbmZvPgogIDxDYW5vbmljYWxpemF0aW9uTWV0" +
                "aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgPFNpZ25hdHVyZU1l" +
                "dGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZHNpZy1tb3JlI3JzYS1zaGEyNTYiLz4KICA8" +
                "UmVmZXJlbmNlIFVSST0iI0JvZHktNzNlMTdkYjktMDViNi00YjRkLThhMmMtOTg2YTYyYmNkZWZiIj4KICAgIDxUcmFuc2Zv" +
                "cm1zPgogICAgICA8VHJhbnNmb3JtIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4j" +
                "Ii8+CiAgICA8L1RyYW5zZm9ybXM+CiAgICA8RGlnZXN0TWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAw" +
                "MS8wNC94bWxlbmMjc2hhMjU2Ii8+CiAgICA8RGlnZXN0VmFsdWU+Wk1vTnVtNFBBdW1BWitoZkVqMUVjeE0xUEpMb2taejZF" +
                "d002MnpHV1lpdz08L0RpZ2VzdFZhbHVlPgogIDwvUmVmZXJlbmNlPgo8L1NpZ25lZEluZm8+CiAgICA8U2lnbmF0dXJlVmFs" +
                "dWU+blcxaWdnZ3lycTZhcTdrMTlxK09jems2WkZCOEdYd2htZ1NVTjZVeUZIUWpRdzdpRURsRk00ZGFnMEhlYnhzVk9mWW1W" +
                "T3Y4d1VsMk1adW1pZjJtdk8zZ1NXeC9VNEo1UEE3MDFsSEFoQk92UGQvcFpzcUtPb3hjaDlhRFFJR1RZNGoxUjBhVjZqUmRK" +
                "ZUsvbndpK0FiaSszWUU3TENMcUg5TFA3MVZXbTM4MEdMaEtZcU9kSktWQ01wYzNqTzZEaU9iYytXalJneDE3Y25MUi9tMzFH" +
                "cWVZUGlWbnhxYjVrQnQyMXViblJISllCUGgzSXJSVDB3MXFUZ3A2Qms3VHBYMVkvU3RrTjhJTnBQU2UyNWRkQmZNUUNtcGJD" +
                "N1gwcXNqMU5lL010ZTFxSGdJRE5HRzBQWlJqY201NGVVSDJ5cW9raTlYSXhaeW4vb1VuUVFTTFFRPT08L1NpZ25hdHVyZVZh" +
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
                "RENDQXVDZ0F3SUJBZ0lVZHJ5eDZJRmlpb1lHTGxvTk56YmZQVDVLRURRd0RRWUpLb1pJaHZjTkFRRUxCUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFx" +
                "U1dTRXFZSTJVdHdXamNyaHZOS0NocHhKc0lHekllbHN2NURYZ3pCeTRLTFVkYmNBNzk5Q3dBbDVXRDFwM0dHZmh2V1lDVXhL" +
                "Y0tBSU5oUHF1dDZFOEFqbDh3Wk1YMFBvZUhzQW9zNUJ6M0NJajFMRDUwMkJZeWU1dy9PTzlLOWF6emllNGtPVUFBbUxCSHZR" +
                "ejBQZ045Q1M4WTd1N1hCZ3Rja3pkQ0l5V1pxazVoZkNGdC9ZNHh0eXVndzNhWTNwQVZnVEs4THpUR0JadjlMSXRFTmxtelB3" +
                "Wm1aQ2pjaWd4Z0lpcjJhdVkxNjc1NUg1SkIxSFh1Y3BJWWdhWURPRi9XOTkzWUpYdzRPLzRPTG5XcHpHYjhMdW54dnZOS3Vi" +
                "bEJmOFJINjNTeHk5VEp1K1Y5bGEybk1weFc1NG1MUnNOSGZOT2Z1WXd0bDErOTdjWWJDYXdJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUTVBVm1TNXdwaUxRaHZYRHJhZVhOc1czMFJt" +
                "akFmQmdOVkhTTUVHREFXZ0JUN3BsKzkzR2p1T1lpRlBobDFoRm1sTUlkaDNUQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkN3VUFB" +
                "NElCQVFBTUJnYXorY2p5VCtvV3ltMjhwdm1vRnE5eHhyQUdmelErSlpkcTVSNzJDeGxrWGFOUkR0bUkvdnllMHpTSXB5YjlR" +
                "dmtweFlCaGoybmJZOG1EVFRCYnQ3aXkxRStmR1dEQjJSMkdtcTVVM2tzUlh6aTVZQ01rTElkNm94V1hyc3djbWMva21BSXox" +
                "TWlSVndJK1RvVFR5SjBxZjdIYlBuWnY5V25LRTMrNDJmVUNYdnIzMHcxODA0UlUyMUVpMjcwRVNWM0xuSlVzWFJjcytHWnRY" +
                "S3YvUzJsV29keXJTZEI4SVNoZjFMSlNpcHVVcVlQZ0M4V0UvSGZGNWQ1bHJ4RXF5NlcvVDVWdEhtSFB4SHJvdmQ3QVJtMnZP" +
                "Z29DSTZvbnZMU1MySEZYVTZRL1JzbG42UDl4T21pNXNQQWdFZXVIZi92eFBzOXlGZmF4TnF2SjZBZHU8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5wM0NOOWEzaFVTbHNTUE1LcEVFU2Q1RDBtd3diR1JqV1kzRjd0" +
                "RkwzU1BJOTcwdGdPUTZ5ZnNYOFNBVHduaWRUa0hrMVUvMlZHUVBYdzhTbi93cjhHekpFc0NpT2IveHlmL1NvWWkxTTltcmcr" +
                "RFphWGpYSy91dUdXRVJ6OWNsSE9xR1hTTVB4MTNFY21vOGpBdDNEdXRkVFUrQ0djK0hHU2R2K0R0OGpNbjNjK3ZLUWMvWUxa" +
                "NjQ1a1FyMXgwcVRrcWN2aEt5c3lFU0JUSlJOdzVvdU8rWDVETEd0MEphSG1GZUEwS3g2VXBqcWRucXp4RElDR2Z6aVpzUTZQ" +
                "OTNvWWl1Vmc3UnBQLzFOMGVGbEF6bnpPeHQ2UXJLNndvdjVUYUViL0hhQ1UxdFc1K08wQmdRZXlRZy9ZSGZwVGIzWG5DMnZs" +
                "S29SMXhTaUM3UkxPT2FDZFE9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "RENDQXVDZ0F3SUJBZ0lVTUY4N3k5NzYySE9IbFVjQ2RPbFV6alVBUDRFd0RRWUpLb1pJaHZjTkFRRU1CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFt" +
                "YkJHYnlNb3pIZUdYcXZGWnJMYjZSaXFWYVB5UjdtYXh1V29lclhOZlUzN05GT0NMWUtkaHpSYzczdjNLQVprOWR4T1ZCcXUv" +
                "eWJqcUlFcUJIYldPWktjS1M5Sk5Sb1BKL1ZMUFlERnp4cW1sb3h0d0FZdXdZVXFjdmN4eXFlUGtsMUNmKzU2elRBQUZHblk1" +
                "ZE84WVI4Z1pQcGMrWFZ1WDIrNWNobm5mV20zUGFFSXJBOXNXL21hRVg5cldkc1N4cXQzcHo4WldZMEJMRUtGRU9ySmo0VEVO" +
                "eEtwTGVhYmNTU2hPT1NtZ1pKcDZzbHpIRXloUjVFVm94Mjd2T1ZSeTIzZFpHVHU2a294blFuTUxoMUhLRzBDWnAyNVk0aXNz" +
                "T3lMU1kzaWhUZ0h5UTZodGl6R0R1TTZtZkxuV2t0YU5GTjluWFlYSjdIaUVMM0VJY3JmaHdJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCVHYwOGYvU0dyVlI0a0hBTDFVdTNiRUZjanJo" +
                "akFmQmdOVkhTTUVHREFXZ0JUN3BsKzkzR2p1T1lpRlBobDFoRm1sTUlkaDNUQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRBVUFB" +
                "NElCQVFDTTU0UFVnTGJ1dGRkajh1Rm40dFZteDNaNkptQjk0Q3JXTGlmYkJyb2owOWJaOEJjaXdxSlQ0ODM3TVFjQU96RXFG" +
                "SGlXNURjdWhXNjFlZnpJMStBQXpUemxwY2NCZzh0c1cxV2xRM2ZvS0lQL3BqTlZITWRUM2lMaDBPV3dGRFIrM1EvUlhtTllt" +
                "czhsM3FMT2Q4LzNGNUc5YWdoc3FUdUkzSyt6bGxRZHJXNFZQQnF5UzJuYUt0NTNIZ25sRWJLeXorR29lQVptSklUL2tQRlR0" +
                "YUxQMkJqLzNwM085aTA5Sytsb2YzYVFrUzB0Nk1vTW1nc1RwemY3b1NmZm9TNU83WEtSZUxDMEh1OENtTnNtaThlbENiQXNT" +
                "WXpMTEFqd2tJRlYxYXg4RHBqZjZVNjRQbjgrdGlHWEUxejNWaWF3THJMb0NHQm8zVit3YjQzT3oxNWE8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5WZjV3MWR5WDV5MncvWWIxZUZZRDBYNzd6bGlLT2RQRTR5YnRn" +
                "blBMaEFvRTQzQWdEa0hXNmxRWVo0eVkrSWhWelAxSGRPWEtBVUViL3BPc0FvclBKS3hyejVGaFhnVDk2S1JwWWVmVVlvMVdF" +
                "K0h0YVpFSVdtVjhLcU94UGloK0FxRXNhVkl3NjVER2VkVDkxT1B6a0JWTTcyY2JCc0I0cVdwMk5ha1hlQVFmQzFEVVAybFor" +
                "VDVwbFFGS09WRkp1YlZyREJha21NN2Q1U1VlMnlWT3UxVUlVSUdyZnd1L3dPNFY4MWVySXBYYzY4M21ydTRjTUcvUHE5aGF0" +
                "cnFqSE1Pd09DYnJXeEJpRkt4djBibndXNGVCQWhicDBaTHNONmI1WlVIRER4aW42eTZSb1h3dndEOHQ4UTh5bWF5a2Y3Vkl4" +
                "RFhISGpBbFRZUDgxQStGdEE9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "RENDQXhTZ0F3SUJBZ0lVWjFhSkR4anE2ZGxPTGJkaWVQZnU4WTN1blhJd1FRWUpLb1pJaHZjTkFRRUtNRFNnRHpBTkJnbGdo" +
                "a2dCWlFNRUFnRUZBS0VjTUJvR0NTcUdTSWIzRFFFQkNEQU5CZ2xnaGtnQlpRTUVBZ0VGQUtJREFnRWdNRTB4SERBYUJnTlZC" +
                "QU1NRTFSRlUxUWdTUzVEUVNCUWRXSnNhV01nUTBFeEN6QUpCZ05WQkFZVEFrTmFNU0F3SGdZRFZRUUtEQmRUV1U1VVJWUkpR" +
                "MHRaSU9LQWt5QnFaVzRnZEdWemREQWVGdzB5TmpBMk1EZ3hOREU0TURsYUZ3MHlOekEyTURneE5ERTRNRGxhTUlHQ01Tc3dL" +
                "UVlEVlFRRERDSk9SVTlUVkZKRklDMGdjR3hoZVdkeWIzVnVaQ0J3Y205emRISmxaR2tnUlVWVU1Rc3dDUVlEVlFRR0V3SkRX" +
                "akV0TUNzR0ExVUVDZ3drUjJWdVpYTERvV3h1dzYwZ1ptbHVZVzdFalc3RHJTREZtV1ZrYVhSbGJITjBkc090TVJjd0ZRWURW" +
                "UVJoREE1T1ZGSkRXaTAzTWpBNE1EQTBNekNDQVNJd0RRWUpLb1pJaHZjTkFRRUJCUUFEZ2dFUEFEQ0NBUW9DZ2dFQkFOSTJO" +
                "S1N6V0RiTnpTYlFtb3g4ZENkcDU2UEpXdDNtM3pqN25aQmlRTjVVMER4dnpwYmpNclJpR3JJeWxkK2NlMWFIQlJybGJaanNw" +
                "SG53RW9vM2dEWHRBdkVQKzJSdFJWL082aFd5QTFBc2xScXNNUkRsQXA3RTJjQUNoM004NEtxSm90MXM5WE1qNFFrbzZSWEpw" +
                "SG9jeGljM0hUZkVNY0JnaGt3UjhxVmpTWU55a2lZY2g4U3JYdEI5YllFV1VkNTlVSytYb2o1dHQxOGpoa3dMa1dxZDRaRTFT" +
                "dzh1M1BUcmx1eTFONDRCNWdOcUY4LytjRkRjeS8xSUhQM2EyYzRoSGFuV3pRcExDeDhiN1FZUVJQMUhCNlBQUEtEMk44TDBq" +
                "NGQyMTBqc2s4V24rajVKRzZwa0Q2cEhxL3BXWlhFR21haTlScDZLSm1TNXZwMEZOSFVDQXdFQUFhT0JtVENCbGpBT0JnTlZI" +
                "UThCQWY4RUJBTUNCZUF3Q1FZRFZSMFRCQUl3QURBZEJnTlZIUTRFRmdRVUZ5Wlc2Q0l1NEh1d3YzK1ZOSlhSOU5GVHBIUXdI" +
                "d1lEVlIwakJCZ3dGb0FVKzZaZnZkeG83am1JaFQ0WmRZUlpwVENIWWQwd0hRWURWUjBsQkJZd0ZBWUlLd1lCQlFVSEF3UUdD" +
                "Q3NHQVFVRkJ3TUNNQm9HQTFVZElBUVRNQkV3RHdZTkt3WUJCQUdCdUVnS0FVY0JBVEJCQmdrcWhraUc5dzBCQVFvd05LQVBN" +
                "QTBHQ1dDR1NBRmxBd1FDQVFVQW9Sd3dHZ1lKS29aSWh2Y05BUUVJTUEwR0NXQ0dTQUZsQXdRQ0FRVUFvZ01DQVNBRGdnRUJB" +
                "TEI2OU9NVUx6emFvZW5NVDJyZWhuN1llZEt2OHpKa2g3cGNIYzRHelNmelp4OVA0VTRlZVVZWDhYWWNSY0l3bVZjaUlnZGxT" +
                "U1BzSWJSb28rQjZ6dXJzSmFzTEo4REdGZWlnRmVsck84VWw2UkdBZURxY3hlZ21wcWVUSTZjemlpajh1eWNLOVlFM2tzT3Ry" +
                "S2lWQk1sZ2RoMk90RUlYRjNRNVNWcmo5aGM0MDVndjIwUVVTME9CeWhHcnU0QlpCbGhib2xNM2xOR1lhNHA3ZUVCYitacmty" +
                "Vys3TmNReUMvb0RtMWxiM1U4VWFIVzByV3BYcnNSaFd5V2Z4bDBVV0F5MnJsNmhkOXZ2WlBiNjVGYkY5Y0FjMzk3ZHpKMy9S" +
                "ZzFRNFRiUi9hZTZZc2hybW5PeWROaVg0aUp6OCtuQnlSakRWOXRCaVpkckZpSmxLME4wTXJVPTwvd3NzZTpCaW5hcnlTZWN1" +
                "cml0eVRva2VuPjxTaWduYXR1cmUgeG1sbnM9Imh0dHA6Ly93d3cudzMub3JnLzIwMDAvMDkveG1sZHNpZyMiPgo8U2lnbmVk" +
                "SW5mbz4KICA8Q2Fub25pY2FsaXphdGlvbk1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1s" +
                "LWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1cmVNZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3ht" +
                "bGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+CiAgPFJlZmVyZW5jZSBVUkk9IiNCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJj" +
                "LTk4NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAgICAgPFRyYW5zZm9ybSBBbGdvcml0aG09Imh0dHA6Ly93d3cu" +
                "dzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAgPC9UcmFuc2Zvcm1zPgogICAgPERpZ2VzdE1ldGhvZCBBbGdv" +
                "cml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZW5jI3NoYTI1NiIvPgogICAgPERpZ2VzdFZhbHVlPlpNb051" +
                "bTRQQXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZaXc9PC9EaWdlc3RWYWx1ZT4KICA8L1JlZmVyZW5jZT4KPC9T" +
                "aWduZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPkhvYTFuaUNSNGpDVjc0WVlQTkdFdG9ubGxGNUErWTJPcWt0YWRWQWFB" +
                "ZmVzVE9XZDRxVnpDNGJWQWVOWXIzQXRaRWpxMmFBeWNpYmRheWRVUnJEY3FRdzJwa3h0SG5EcWs0UXhlK3BWR2ZYcmFZOXJ5" +
                "NklaeW1qUG5WZnhzVEk4SEZ6NzZjR2RrOVMvRTN1REQrYW5CZCtuVU84SzZKc0svRmRSZ01QYUZOK3VsdmdjTGg4dkpCY0xU" +
                "WVh2MVhzeUYzN0lsL0crd3Nwd2oyQkQ0U2pvb21vMlU3NjJ3K3cyQmxnc2FjSWY3SDdtSEh3Z1JSRGF1b0tTb01aRFFBOENk" +
                "TzVxUkRDTHQ3MXI0Sng1REdhNlFRNlh1MFlucjlmVEp5b0pjN3JjSzBFbTFMY2hLeFRqQ1lzWHdrb0FaTHk3Zk8zdnB3cWZo" +
                "L2FlYW5rVzhtckhWUT09PC9TaWduYXR1cmVWYWx1ZT48S2V5SW5mbz48d3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlIHht" +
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
                "RENDQXZpZ0F3SUJBZ0lVREV6REZadkswMGZockxxM0dLZXY5T0orVVFrd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dab3hL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVVVd1F3WURWUVFLSGp3QVJ3QmxBRzRBWlFCeUFPRUFiQUJ1QU8wQUlBQm1BR2tBYmdCaEFHNEJEUUJ1QU8wQUlBRlpB" +
                "R1VBWkFCcEFIUUFaUUJzQUhNQWRBQjJBTzB4RnpBVkJnTlZCR0VNRGs1VVVrTmFMVGN5TURnd01EUXpNSUlCSWpBTkJna3Fo" +
                "a2lHOXcwQkFRRUZBQU9DQVE4QU1JSUJDZ0tDQVFFQTQ3TFdDYkQ1YmVaWWMrT2M3bDNoU1FBNkNiL0Ywcm9CWUdXeFd4NGZw" +
                "TjBCeXpSTmsyRElXRjhFZjc3dHhSZ2pLdzh0STVlay9ZdEVaZkRxc1BXV21UY1RiUnZIN1p4bVA4WXpFNTlVNGF2dUIyc2Jw" +
                "U0M5RVVtdGdrWVNDNGMyck9iZEhndldRYi80NjJndVdWRHJWV2lUWWRWcXc2Y1JkKzVFbHo4Vi9XbE0zZS9DMGswTjdhWURq" +
                "OFExVytlaENBTkVlZTFmd3RpUW9nWUkxSVF1blR3VGNxR1MyQ3QvbHdPNnJXVERyWFYwWHJhbUQ1RTNZZ0ZRaExpeGlKNVRu" +
                "L0VFOVNqSno5RWpmbVdJUm8yZHRRMFA3Y3dhYzAzcE9Fc0VMYXo1WWFOT25lSG5WblNwems0YzlLMGhXMHhQUG9nRHh3VHRQ" +
                "Wm9KZnZRNHlRZUxQUUlEQVFBQm80R1pNSUdXTUE0R0ExVWREd0VCL3dRRUF3SUY0REFKQmdOVkhSTUVBakFBTUIwR0ExVWRE" +
                "Z1FXQkJSb0JPZk5keFJ5ZEtqQTZJaDRvVUhRYTNQQUtUQWZCZ05WSFNNRUdEQVdnQlQ3cGwrOTNHanVPWWlGUGhsMWhGbWxN" +
                "SWRoM1RBZEJnTlZIU1VFRmpBVUJnZ3JCZ0VGQlFjREJBWUlLd1lCQlFVSEF3SXdHZ1lEVlIwZ0JCTXdFVEFQQmcwckJnRUVB" +
                "WUc0U0FvQlJ3RUJNQTBHQ1NxR1NJYjNEUUVCRFFVQUE0SUJBUUFqWGRnMmhaMEFrNGJGT1dGOUV6RkJIcHBuL3pvZFRoU0hE" +
                "SEtCWEkzbjVsZ2xSMURWOXREbU9CNXd4TkUvbFd0RG1GZlZuQ1BwSUF3TUZoNm1WLzdOc2hVaE8xMXZvb29WK1c1NFlFR3k1" +
                "QnhXMTBoSDlJZ3FiUEt0b2pCTnFKclY0UHY1cFMvTmxoMXpmb1htMys2VTNJeVJzbGorVW0xYWtCNkw4ZkU3UjBKNDBNVmI4" +
                "Wis4VDNOSlhRREhYSmNoREhuS2RqRk8rVDJYdWFZeFBneng4UHBhSGJwMFRRbWdMZCswSWlSODgzZWY3Rjh6a05hQ1ZhVGdR" +
                "UUR2NmRxcXFKb28rM0pUT1FFNXlvTEJON21PbU5oZGh1WGVQc0c5Q0lGaFMzYzRNeEE0Wk1QRkF5ZDJyTjBLSEx0WERBVDRr" +
                "NjFmczRtZzRsOExlZ1kwakZMTjwvd3NzZTpCaW5hcnlTZWN1cml0eVRva2VuPjxTaWduYXR1cmUgeG1sbnM9Imh0dHA6Ly93" +
                "d3cudzMub3JnLzIwMDAvMDkveG1sZHNpZyMiPgo8U2lnbmVkSW5mbz4KICA8Q2Fub25pY2FsaXphdGlvbk1ldGhvZCBBbGdv" +
                "cml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1cmVNZXRob2QgQWxn" +
                "b3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+CiAgPFJlZmVyZW5j" +
                "ZSBVUkk9IiNCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJjLTk4NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAg" +
                "ICAgPFRyYW5zZm9ybSBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAg" +
                "PC9UcmFuc2Zvcm1zPgogICAgPERpZ2VzdE1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1s" +
                "ZW5jI3NoYTI1NiIvPgogICAgPERpZ2VzdFZhbHVlPlpNb051bTRQQXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZ" +
                "aXc9PC9EaWdlc3RWYWx1ZT4KICA8L1JlZmVyZW5jZT4KPC9TaWduZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPktjYTJM" +
                "Y2pUUDdiWmNMSUNKL0R0bjU0Qk1XWXVKT0dkY2djQk9ma0ZFYzNzNHFtR09aN0VtcUhsbEJiSE16NVd1bzMvcHJ2RXpSUVYz" +
                "WkZBcDB4T2VQbnZJNjF2a05wYVFqRVM5NFg1ZktoQ3RidGNvZ3pXUHd4eGtBM1BmQjdNRXVCTHR4Q2k2RWVaWDVlWHc0TTV1" +
                "WUV3VE5mTWgyNVVZOTh5cThQbFNKcTBHQU1BVldCOFUrWHNOZnF5UHBjVDN3RzFrQUE3Nmk1NC9Bd2RGc3lKcGtGSEdkZ05h" +
                "bWpuaCtkbFMwRTNTdUpkRUJpejh3MHJSQ0wxWVNpaHFyYWZESnFBUlJmM0lpYkwvSW9Ub1YyZ1JLYmtldkRpOHA4OXNrZFU3" +
                "S0Uvak5uOXJTNDZtdS9MZzRIbkh0VjFiUFlCZmViL3RBQTh4UkJSUFhSR1ZqcHRvUT09PC9TaWduYXR1cmVWYWx1ZT48S2V5" +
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
                "akNDQXNxZ0F3SUJBZ0lVRWcvQ3ZrbisyVS9QeGZEaXNtT1VMTUZ0MTVzd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2JURXJN" +
                "Q2tHQTFVRUF3d2lUa1ZQVTFSU1JTQXRJSEJzWVhsbmNtOTFibVFnY0hKdmMzUnlaV1JwSUVWRlZERUxNQWtHQTFVRUJoTUNR" +
                "MW94R0RBV0JnTlZCQW9NRDBacGJtRnVZMjVwSUhOd2NtRjJZVEVYTUJVR0ExVUVZUXdPVGxSU1Exb3ROekl3T0RBd05ETXdn" +
                "Z0VpTUEwR0NTcUdTSWIzRFFFQkFRVUFBNElCRHdBd2dnRUtBb0lCQVFEY1lSMEtrN3dWWjNzMTJwOVBqM3FHWEVlTUVKUTha" +
                "K2lyNTRwNlRzSmZxQkhJN2d0dHhxb2NXSklyYVJGL25iUzdQajFFanlXUGNUa2QvbnYrZ3lDRVgrK3NIcVVtWU95aDcvVlc3" +
                "ckw0WmorRmtvK0psMFdjWXBDQ3hlWWg2UzR2SEQrSEJVc0Z2ZEIveXBUaXFkV1NCMjNCWXJOT1d1RGZ1OGttNGNlWUozMW9N" +
                "RzVVOGJlandxdU1iQWpyZk5oVlJubUhWeEpQMzNwY3hqRldDRjRCR0szdWdhSkpMRlV5QnlJZ01sOUYweFowOW9wV1NEV1Iy" +
                "ZXgxb0N3eHZQc09KcFNtZU1HOURySldtaklVQ2ZIUkFOVktwQXpnVXBpbVNFL3Vybmp2UnJYWnE1RGw2MGo5R0x1QWozaUpk" +
                "ZFNwQ0N3MGdCWHRwak41NFcrTWFYMVBBZ01CQUFHamdaa3dnWll3RGdZRFZSMFBBUUgvQkFRREFnWGdNQWtHQTFVZEV3UUNN" +
                "QUF3SFFZRFZSME9CQllFRk9IQ09maWxHTXl1VXAwUzJ5ekNLY2N2dlVLL01COEdBMVVkSXdRWU1CYUFGUHVtWDczY2FPNDVp" +
                "SVUrR1hXRVdhVXdoMkhkTUIwR0ExVWRKUVFXTUJRR0NDc0dBUVVGQndNRUJnZ3JCZ0VGQlFjREFqQWFCZ05WSFNBRUV6QVJN" +
                "QThHRFNzR0FRUUJnYmhJQ2dGSEFRRXdEUVlKS29aSWh2Y05BUUVOQlFBRGdnRUJBRGN0WlQxU1B4Y1VTVTM3dlRMVkJWRWdx" +
                "MVdRZTZOcEptUnBiYVBLTjE4N2lKbXZWdXNOZFBpMmNWdTFENVZYTVVFM3VSTzJjdzczb0dyTThwOFVReWludGs1YU1PajV0" +
                "SEQrVmc1Mm5SSHBhMVhiL3h2ekhLRXRhMmprQWJoYTJTSUJZZUZNVjlRelJQRG42eWwwYnJIemkyNzRDUnZZTlg2c0t0dzgw" +
                "T0tucWFGeU1CWUdBWU5qcWI0WDFzV2tGaEFyWWNjWUVoeWdxUEpOQUhpckxCRS9reHBteUZvSy9rTzBzRGM2WE1na2VVRVE2" +
                "WXpPYVpQSXVMOU5GWjBSVXVNaEpPVVYwWnNhL2NDTWJITjRnbEdLRmU1YVQwVEk5djM0aE5JZ2hIeGtHZ3VvR3czMmkrZkJV" +
                "YUpvbjRPVkNpUVhNYUtVMXJlbkxoOXNsOEhyUEo4PTwvd3NzZTpCaW5hcnlTZWN1cml0eVRva2VuPjxTaWduYXR1cmUgeG1s" +
                "bnM9Imh0dHA6Ly93d3cudzMub3JnLzIwMDAvMDkveG1sZHNpZyMiPgo8U2lnbmVkSW5mbz4KICA8Q2Fub25pY2FsaXphdGlv" +
                "bk1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1" +
                "cmVNZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+" +
                "CiAgPFJlZmVyZW5jZSBVUkk9IiNCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJjLTk4NmE2MmJjZGVmYiI+CiAgICA8VHJh" +
                "bnNmb3Jtcz4KICAgICAgPFRyYW5zZm9ybSBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1j" +
                "MTRuIyIvPgogICAgPC9UcmFuc2Zvcm1zPgogICAgPERpZ2VzdE1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3Jn" +
                "LzIwMDEvMDQveG1sZW5jI3NoYTI1NiIvPgogICAgPERpZ2VzdFZhbHVlPlpNb051bTRQQXVtQVoraGZFajFFY3hNMVBKTG9r" +
                "Wno2RXdNNjJ6R1dZaXc9PC9EaWdlc3RWYWx1ZT4KICA8L1JlZmVyZW5jZT4KPC9TaWduZWRJbmZvPgogICAgPFNpZ25hdHVy" +
                "ZVZhbHVlPlVIaFNackV4blU5ZDlPVWVlVDh4bUwzZlZxYUtEc1pQSVpvcG5qSGwwcjIrc2g5YXVieDU5b1ZNU2xncFpjZzFi" +
                "U1g5NnVta3hiVUlkekx2SkRDT2paVXVUOTBCbU5TUmFpMHlQU3Q3SkhVYm4wekFZajd1L3FvUGNuUVRDdVJQa0tVa0hqT2JZ" +
                "OTRhekZFZGZEYjNBbkdSRm1CWktNUXc5Z0NFa3ozczZhQU0yYjdBK1ptckt5S0pyS0RCblFLU3pmdDRMc1hzTitUWE1IS3Z1" +
                "MzF0aXJjbCtOTGNYc0VVUFNEVmc4UGd6cXdydkQvYnRHMW8yUUJTR3Z3OEJsTk5PTmNoOThMNEdtZEVkTXdGajRVV0lXMzhp" +
                "OHM2QngxWnlVbDlBSHBIeTdReGVUN0IyNi96TEE2OEo1YzV6WElNRXMrV1g3eXNPZXRuWEp5TnIzNHdiQT09PC9TaWduYXR1" +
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
                "RENDQXVDZ0F3SUJBZ0lVVFo0d3ZoQTY4SDJwRmxucXg2L2xoeXVGRC9rd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFEwTUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUF0" +
                "RGswa2JaZXdrS3BDQmFuRXBSdEF0Z1dMN2ZmTWJUTEUrNTB1TDkvNjVmRDcvcFlueGtJdW9sNTJVNk5uL0NicDAyUlRtMzBm" +
                "cFlONEVjUzkrYUNobjNqZUZQMjM4ZktVQWdpRzJHb3BrU013TStaZGsyNWdQQjRENC8zbGpLam53dWJQV3F5SkxKNlZzZk1t" +
                "Vy9LcnhsZXIxYi9OUndWck9tdFBCMzhNOCtld1JidUxWYmZGTHprd1J4SmRWS3E0UGpVRHBxMVlwM0VSVG5ZbEpodHpRTC9L" +
                "M3dKY0VJSXVDd05nNU1qSHhpZThmT0VYVXE4eTdLaDUrOGlKTDNrZnp3SUFwTUkvVnZmaFlsekVkN2tKNnNhazJtNTlta051" +
                "NGlxME1udE9sRkZOeXhVbmQ5MHhTbWEyYWhNeCtrUFRFbCs5QUEzRGMzMTEyRmx2MnJGSHdJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUjVFK0JrdGxEQ0F2SEVxUEYwcThWVHlQcG5p" +
                "VEFmQmdOVkhTTUVHREFXZ0JUN3BsKzkzR2p1T1lpRlBobDFoRm1sTUlkaDNUQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFETHp6b1VIcG1qZk5nZnNHaFJIcHZTVmVYV1hxRm1lcnpsTlNqbkVvaVE2dXVwZkJ1bjNxRERQUWM5TktlWmV4U2RL" +
                "eEdGYkRBTEkvYXdEQVAwYzNLblRRSHg2eE50d3BqZTdyTktnODlOMjJmL0lUSnlDNFp4ZXNBWm4rYXZHaDdjWlhDdm05TjMr" +
                "bXpDUnloSlNKd3VoSmc0aXJOMGpIWVhvN25VY1V2dkNvMHRtS3BlelJFb1RLU3dWRmQvVjlPNXN2UlBEdituclBPejJIZmRz" +
                "TG5vMnVzNU5FNG4wZU44Y1ZMQWpWMThPWU1HekZXTmVUN1hrVkZRQXN5ZmtTaytSNGRVUHgxTUdHSENvTTRhRlFNL05zQUFq" +
                "d2xCQTZNYy9FdjBiZXlzMVpNdTk1MmEybHpaYjNpRCt6Zi84UHgvUlZWdXhqZDB5UUY4K3pJOGVWVEc8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5TQ05YbDJFcnRjMlphN0oybkZ5a0NJWjAvcDZpUlRhYmw3a0d0" +
                "UGJHREVvbERyMDc5YTM2blpyV2JER1BaWUtIZ1cxS2RReU1wOUoxU3Rwb2tQUkdwV3c2Y2JjMzJnM1lBUXkvdUhoK2ZydTNy" +
                "YW9saHlzTWVGWS8yRHdSS1B3ZjhkV0NMeEtzRkRhbzd3eFpJNTI2WGd5S3hIcEQ3dTd6K2xTdndYdVNMRzNSM3lCQmtydlEy" +
                "YVR5YXhrRitoNlRoVEVHQTU5bVlORUN4bGdURWszeU5zWVZhcmc1T01qZitnYzZpMWpKY2dTZUc3Zit6RDJqUytpQ3crWnVi" +
                "aEZyaDNCUFNTc1BFa0pKKzVKYmkwSHMvQnlqYnNrZXBUNWttaVcyS2ZyUmdIQ3VKNkljNEZXd1A1SmtQeDJqMVlUQjNnc1NQ" +
                "S3MvT00xNW5tMTByWm0xM2c9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "akNDQXNhZ0F3SUJBZ0lVVllIdWRSdTkxeTdWTGgzWGVaVXJObmVVNE00d0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2FURXJN" +
                "Q2tHQTFVRUF3d2lUa1ZQVTFSU1JTQXRJSEJzWVhsbmNtOTFibVFnY0hKdmMzUnlaV1JwSUVWRlZERUxNQWtHQTFVRUJoTUNR" +
                "MW94TFRBckJnTlZCQW9NSkVkbGJtVnl3NkZzYnNPdElHWnBibUZ1eEkxdXc2MGd4WmxsWkdsMFpXeHpkSGJEclRDQ0FTSXdE" +
                "UVlKS29aSWh2Y05BUUVCQlFBRGdnRVBBRENDQVFvQ2dnRUJBTFd6ZXJZRkFDMkxaSVJHUlNlckI4LzdZRHN6WCtaNGtIck9L" +
                "cTh4WElxUTdBOVRUQmVZeVhIOFAvWFdiQVFvcXNROHo5MWJVM2pjZDNhRldhOHpuaTB2SGx4VkErbTZpOEw2MW5SMXI4R2JM" +
                "TFptL3FZcmpncWo2dDcrM2hjeXI2TFJxNFFBVUF1ZStLUzlKZHd1L2lRWmJrNnpYQ3ZMWk5venAycDRKQmRRMGdPcUEyZEhL" +
                "dldnR2t4TUg2UE5MUEV1NXdSekxNbDFUVDRzeE1ZUWc5TElFZ3UyQ0VtWDB1TjZ1b2MrZG5OcHhXeldTZTJXYll1aXlNSmRj" +
                "NVlKdjJwaHI1K2kyYnp0RzQ5SWJxRU1mWmZXdy9Mb0lteENaL09INTRVdllZeXNsaFg1ZTU2Ui9JN1U3djdDK2dUUEtkZ2lF" +
                "MHNnVnZJOGVudm1IdzdZaFBzQ0F3RUFBYU9CbVRDQmxqQU9CZ05WSFE4QkFmOEVCQU1DQmVBd0NRWURWUjBUQkFJd0FEQWRC" +
                "Z05WSFE0RUZnUVVkVXB1eVRFdlFTdFBER2Y2N04rdXBldldrS2d3SHdZRFZSMGpCQmd3Rm9BVSs2WmZ2ZHhvN2ptSWhUNFpk" +
                "WVJacFRDSFlkMHdIUVlEVlIwbEJCWXdGQVlJS3dZQkJRVUhBd1FHQ0NzR0FRVUZCd01DTUJvR0ExVWRJQVFUTUJFd0R3WU5L" +
                "d1lCQkFHQnVFZ0tBVWNCQVRBTkJna3Foa2lHOXcwQkFRMEZBQU9DQVFFQXcwNkZtVW53REg4MktvOGpUK3NEOVRUMXJORThv" +
                "Um1yMC8yUXN4NU1JN3dwcnQ5T0FIUjlnREJOdmRUb2JhODY4SEU2SlhaMWo5SGtsWHFtL1dDdmhhZHk0WkxUeTB3U2hOZlB5" +
                "eFp3TEJDVVNOMkVBTXJYL1g5SEdaOEs3Q3Y2YWpYUlNoZlVlTWxCR0hIaXVObDdjREdBSVg0RllPUHVYZURMVVMvaUhOb3Q4" +
                "RU0xWW5yQUlWTm5lbTR1VHVVS3pCd3ZYbUVTQlhJcGUrdXE5L0F5eHVQRFUrUFFCRkhkWHdNMDJRdXQyd2dwQXhWY0lIVVBz" +
                "eTVzdERMcVQyRFZLWThFUk5rR3JrN3dlM1c1ZHhIYk42ZW9USVNEVkJaUnc3Q2tNdlJHMjFaVTB3amtuQjlKNWdyWUZrb2I0" +
                "MWFsdVpiRlFrYzFaSmhXUVpsTU5rOFlLUT09PC93c3NlOkJpbmFyeVNlY3VyaXR5VG9rZW4+PFNpZ25hdHVyZSB4bWxucz0i" +
                "aHR0cDovL3d3dy53My5vcmcvMjAwMC8wOS94bWxkc2lnIyI+CjxTaWduZWRJbmZvPgogIDxDYW5vbmljYWxpemF0aW9uTWV0" +
                "aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgPFNpZ25hdHVyZU1l" +
                "dGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZHNpZy1tb3JlI3JzYS1zaGEyNTYiLz4KICA8" +
                "UmVmZXJlbmNlIFVSST0iI0JvZHktNzNlMTdkYjktMDViNi00YjRkLThhMmMtOTg2YTYyYmNkZWZiIj4KICAgIDxUcmFuc2Zv" +
                "cm1zPgogICAgICA8VHJhbnNmb3JtIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4j" +
                "Ii8+CiAgICA8L1RyYW5zZm9ybXM+CiAgICA8RGlnZXN0TWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAw" +
                "MS8wNC94bWxlbmMjc2hhMjU2Ii8+CiAgICA8RGlnZXN0VmFsdWU+Wk1vTnVtNFBBdW1BWitoZkVqMUVjeE0xUEpMb2taejZF" +
                "d002MnpHV1lpdz08L0RpZ2VzdFZhbHVlPgogIDwvUmVmZXJlbmNlPgo8L1NpZ25lZEluZm8+CiAgICA8U2lnbmF0dXJlVmFs" +
                "dWU+RGpSbyt2YlVoU2Z6Rk0zRmRKRUFHTFdwckN6K0VmZUdNRW04MDFYemlJSzdEVWdRcVFYZVNlTFljTG9MNGN6MHVFVCtP" +
                "T2VHUlB3VG9Sa1RyeDBkWGE5ZTNVQkFXWHI3WVBod2JsZkxmcjUwNWtjUEpFbGVHTjhqTUw0UDV1NFNubVlEYU5BWDduUjVr" +
                "MzE2MFVZd2Q4aFhYSnBjVGxPSUlYQUR5enk4WVBraTg2MjhCRXlMR3dTSkQ3clo0UG9naVVHMkV0WXZ1Q1p1dVVQb3dZSklL" +
                "VGtmQng2SHRFcS9BOENGOGtQTXZrb1hqTXZLR1JrT0RncU1GblNZMzd0SmdWQTN1SkxoYzg4M2VQNjdiamNpS2RNNG40WnBX" +
                "RUkwK3hsdzF2V3QvMy9yYzgzL3A2MmlyMVh3d1E1dHhlOGxoeWtScEp1NFBrSzRPV0hnRDlBV3JnPT08L1NpZ25hdHVyZVZh" +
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
                "akNDQXNLZ0F3SUJBZ0lVY0JwTE8wSFBQQTBJS1hENlJXTVllRlJKRWQ0d0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUEx" +
                "cGwvaXZHeTB1U1ZOKzhNV1hBeTBhWm9Ec3FSNlU0QzUxK20zbWkvK1d4bi9NK3BiUXNFU25YbFg5MDl1bEU0UXkzNmV1TkVj" +
                "bkJucCtnc2FsdUxmVi9ydHlMbjNyaXdoQnlXbUJHa2l4aHFhY2RmZkNtcDNqSVQzT3lvcXJwNEYxVXVLUTI3WW1ER2NicmpP" +
                "Wlk3cERQVVQydTQxODdIWXdpZTZTc1k1aEpEbXB4Wi85Y0ZDV0FUQ044VnJZT0ZQb2R6RXFMTWNQeTZ4SThwUUJjL3dncnp1" +
                "MXpMd3MwRE1DTHY5OWxtUmtSRjR1T2FOcS9hc0pmTi91RnhxNWFyTUREU2Z6TE00L0NLeDFBZC9sRzR3Rk9TTmhZV2h3UWQ5" +
                "elhaUVBmZk1wZUxKWUV2ZFNnTDlFMHFBRG96eWVRdE0zc1QzYnhXMzJvZ0lVQ3FEQitKbVFJREFRQUJvM3d3ZWpBT0JnTlZI" +
                "UThCQWY4RUJBTUNCZUF3Q1FZRFZSMFRCQUl3QURBZEJnTlZIUTRFRmdRVWtGbnZoY2lHQk5Ddk56ZEcvUXhZOGk4Y0Jab3dI" +
                "d1lEVlIwakJCZ3dGb0FVKzZaZnZkeG83am1JaFQ0WmRZUlpwVENIWWQwd0hRWURWUjBsQkJZd0ZBWUlLd1lCQlFVSEF3UUdD" +
                "Q3NHQVFVRkJ3TUNNQTBHQ1NxR1NJYjNEUUVCRFFVQUE0SUJBUUM5cTNTMzZBWDZCL2R4ZkdOTmlzSXRKKzZBdnhWSDByNXM3" +
                "YkgrWUtkbi8vR1N6YXovZXdqN2FwTkxZS2I5cjFKaGtxWXJzdkRJblhuekFHMWZuQmYyRmZ0eDBpOUFGdE8xUDkyajFXTU1x" +
                "VDV5TGtBd0ZteEJvSmpGSmp3QlVsWXV0SXRkRUVNeHQweFl4YmxYT2NTSWJ3RHRPOFc0YkRqemg4SUlSVlRHUWFkMURHMnhW" +
                "RUdFN3djVDhTekwwWFlmQ1ZiWXRQbDJzVjVscHcxQVJnMkZyZUhwSTN5UTRIUFp1U0U1cHRkc3Q2YThIbmQxTXBZS1o4bTRv" +
                "cG81V3lQcGRSS2NpMHUveGM1TWxrajVTOWh3Y2FBVXdNd0lPZm8vQTJ5VWZlTVQ4OTZ4eSswNUJZck9ZOHBTT0pXRmpOVmZu" +
                "eDBKdEczZUhxNENNVm01WmVxbTwvd3NzZTpCaW5hcnlTZWN1cml0eVRva2VuPjxTaWduYXR1cmUgeG1sbnM9Imh0dHA6Ly93" +
                "d3cudzMub3JnLzIwMDAvMDkveG1sZHNpZyMiPgo8U2lnbmVkSW5mbz4KICA8Q2Fub25pY2FsaXphdGlvbk1ldGhvZCBBbGdv" +
                "cml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1cmVNZXRob2QgQWxn" +
                "b3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+CiAgPFJlZmVyZW5j" +
                "ZSBVUkk9IiNCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJjLTk4NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAg" +
                "ICAgPFRyYW5zZm9ybSBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAg" +
                "PC9UcmFuc2Zvcm1zPgogICAgPERpZ2VzdE1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1s" +
                "ZW5jI3NoYTI1NiIvPgogICAgPERpZ2VzdFZhbHVlPlpNb051bTRQQXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZ" +
                "aXc9PC9EaWdlc3RWYWx1ZT4KICA8L1JlZmVyZW5jZT4KPC9TaWduZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPmVyVHFD" +
                "MGpBcndjZmVuM0xZaE1HcjFUbFlqSnQrSmtaVVhqV0xUN2pHNWJEdmxxV01tT21UVzRjZ2IycjlodVFlOUgwVVNmQmltT1Nw" +
                "NHlaL1FmVGorejJzT0JjT0hqVGJpeWNXa01KYkdRUWZVbzdrVVY0b1JBUGlnWTFORTZrejJYYktBVkhHSE9kS0preU9ZMEVK" +
                "Tk5JK00yVy9HSlQ4WDFtZnJ0VlFYR3E0aVVDdmRpdUd6MzJLZi9JeXpmUGwxREtHNTFTQUVpTkNCTVR3eS8vdnpOdU50ZmE3" +
                "bFpHM0V0K2ZvcGtteHFVdTUzTjA5ZjEraHBxV3NTTHBud0U2eXhBUXphL2RYVHFtcXZMSEFYYjN6Ri9pckpVRFd5d3ZkeXhX" +
                "d1ZFWmxWYzRwaW1MUkgrT29EcWFhLzQxY1BKMDNaeXEyRFMyV3dPVW5EZk1NTytaQT09PC9TaWduYXR1cmVWYWx1ZT48S2V5" +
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
                "RENDQXVDZ0F3SUJBZ0lVTXpDRmF3MG9xUG0wTjY5OU4wU04zMmxqM1Vzd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFw" +
                "MFZvUTBFS1dOYmZtY0dmR3lhTVQ2eVNSTTFHTEFDUFhnR241eGRCMkEwMTBqM0hvVk82b2UvcHZVZTlCTjlDNC9EeWFCTnd4" +
                "SnVrVW9GQzFJbGQwMUtTb2h0eGVndTRFc2d1SFQ2QWhobFlOZXU4VjVTV3F0SW8rdG5ZT1U1dXRYZy9QZ3d0cS85elFBZkps" +
                "d3V1VjdLYUlSYmhMQzFhbVgvTmZUcUNYbEtOZWpjME52dElJVC95aFVyaGhGaXRzZmNMd1JHdjg4QnFWSTBNNEJpMlprdWNU" +
                "WER4NnUwdUtJSDVncFU2d1NuN25JSXNLdW4wTExiSG92RWNsR1ZhcEwySjVlQmw5ck9xVFVJUm5NNFc4MW9rczJReWY0emky" +
                "aHNqZkJHVGRaTDRWbDRhdWFEVTlZUU1kZDRQaTFyQmFGejVSUWdMNC9mZSt0T2VScHlpN1FJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGWURBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUnJLV3BoUjlCZ2VTVUxpTHpmcTJBMTI0b2hZ" +
                "REFmQmdOVkhTTUVHREFXZ0JUN3BsKzkzR2p1T1lpRlBobDFoRm1sTUlkaDNUQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFCY1FqY2k5N3RET0VsNmlWQmFFem45TVpZcm9IY2ducElUREtlaE1KU3JQY2R4RnZKTG5KU25zc2RWb05HUHY4d01y" +
                "R0l1c1RKemdtZHJQc0M2OHljUTdYdW5yYjk2cHJ6b1RQSkxHZkdUOWxJbXgySTNtZE9XTlpPRkJmdDhRZ1ZUcWN1Y1lrWlU1" +
                "WkFtcDAxNSt3N2Y1Z1JWSTN3Smx1b0hiL1VXRjhnZVBSa2Eycmt4RjFSS2ZNT0JHUmVzN3p5aWRpZGRreEZ3WnVPSXRFQkZy" +
                "ZFBCV3BRN0VuV0cvV2xET2FDTmVyTVluVXQrcTIzT040UFA1M0pkZkxZM1BKU0IyM2t3T0JOUzNZUlA1dGRQMmh6U2Y0RW9w" +
                "S2NENXVYUXgxY2pJRDRNaUVYU3dlQit5K0paS1RDL1Q3dHcvWHBHajhER3lnakJZQXM2Wkw4c0xtYUg8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5tcHBNVDFpZkEveTRyQk1vcDZjbnRkMTRCejVWMC8zV2VUZ2Rk" +
                "MWEvTU5TWnlIYlozaHJIc3hITGJia2I3b2R4V2FkOGZ0RVJvWDk1Qk1ncGNsMHNlVGpFc3JkbXE0bE9VL0tLRDY2cy8yQlRL" +
                "WUFLYS9XYjhTb21Kc2FaUTNUdWcyaHZLZ0xlRXl5VldKM0dlZldJR24vek9NdVdiS2luUU5TVUVwelROdnpnVHNlcEw1YkFW" +
                "ZkVWcW9FSHVjVlVVblcyZlBOY0tsako1L2MwcHJDRVVrMlpTRTNvdEZGZVFhY0NyN0RuaDBZcGNUTnZWSXBpRmpUaHluR0xm" +
                "WStpaUFjVURPUmh4bGNNK1lhNUE0cW5BOEQ3eHlwSHZwNmNqMGdnb29IbE5wc1FTTkNldWxhUDJBTjArSCtkcGdlM3BHUmxO" +
                "cTFjSGNxWGhBWWxXL1E2TWc9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "ekNDQXVPZ0F3SUJBZ0lVWEg5bXpCT2wrb1BKODFUeUNORzJHTHZ3dGpZd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUF5" +
                "OU15MUtZanhzYzFHRTQrcUNGNU41N2lTZTJnRkNTU2dSVzJUa2NiTUhTZDIvUTQweWVxcGZpWWtLWXZlVS9ubjRoVkFrTUpF" +
                "SHNieDVVeHlTcGZxS3lXZjBpZ0RBc05ObEZxSW9lL2x1N21yMGNZYXFRdmd1azVxc0dUcEJMWFNSVFJVcFFTM2JvSHI2OGVD" +
                "T3dyNmowMFV4dk0venR1R3paZGd4UE81QS8zdFpzemZKSm40YkRSKzR4bzZ4c25sbjhoQW9WNFZicUc4V2lZeEFsaE1PTWhr" +
                "NmZjUkpPUSttTG5ROXRJbC9wTXptVTVYYjMreVcrcFJPM2I5ekZZdlo4SCt3Tm9lczFQbXdWS0Fwa3lDRk1SSUd6N0xCMkZ3" +
                "NFpQazBCeS9JNnJ3K0NNbm9CZ1V0OVhhNDNpOTJVclRNNzlrQ0prRUpHamsxYVJmcU9NVFFJREFRQUJvNEdjTUlHWk1BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBTUJnTlZIUk1FQlRBREFRSC9NQjBHQTFVZERnUVdCQlNiRGd3TUc1dm8xNjFxdEE4MWVhODI1" +
                "Q25CZXpBZkJnTlZIU01FR0RBV2dCVDdwbCs5M0dqdU9ZaUZQaGwxaEZtbE1JZGgzVEFkQmdOVkhTVUVGakFVQmdnckJnRUZC" +
                "UWNEQkFZSUt3WUJCUVVIQXdJd0dnWURWUjBnQkJNd0VUQVBCZzByQmdFRUFZRzRTQW9CUndFQk1BMEdDU3FHU0liM0RRRUJE" +
                "UVVBQTRJQkFRQ1V1L1ZqcXp5NHB4eUNXMmJOekk1SXIvMUVvaW9TMkZ0Z00wV3dEa0FPZ3E2WGNpOEFqNXdhTTF6S29KL0Ju" +
                "UXcrYkt0SzAxL01nR3kvcGY3YnZTaFVrRXNLS3MrMlQvaG1mSUFYYkdJUERWRDZIY2JMR3NCWlVwN1ZxMHVueU84VGtFdHRu" +
                "c0krNHpsRGhueC9iM0FuOHJmVVUzdWJqRVVPRUhGVkF3eHJ2U1ZtUmprNlYzS2l5emZMQTZmOVdLM3IwQ0NQRGpVVllmM1hk" +
                "YlJYSElhREdwMkdSd1dGUzZ0d0NJTnRKa2hIQUZVM0FNWXdzUmZGeFY5TWJSdXVqcDdvTXVjUXE0WVBtQWJKcTc2Uk1mTXQw" +
                "RTA3MzFaOHNPWjQrNmtvaGJLNDZYQ3FNVDkwU0JzK0dTMDUyQS9WWldCRWw2NmtsbkVHbnBnTmZnZ1dQSU5NPC93c3NlOkJp" +
                "bmFyeVNlY3VyaXR5VG9rZW4+PFNpZ25hdHVyZSB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC8wOS94bWxkc2lnIyI+" +
                "CjxTaWduZWRJbmZvPgogIDxDYW5vbmljYWxpemF0aW9uTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAw" +
                "MS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgPFNpZ25hdHVyZU1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIw" +
                "MDEvMDQveG1sZHNpZy1tb3JlI3JzYS1zaGEyNTYiLz4KICA8UmVmZXJlbmNlIFVSST0iI0JvZHktNzNlMTdkYjktMDViNi00" +
                "YjRkLThhMmMtOTg2YTYyYmNkZWZiIj4KICAgIDxUcmFuc2Zvcm1zPgogICAgICA8VHJhbnNmb3JtIEFsZ29yaXRobT0iaHR0" +
                "cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgICA8L1RyYW5zZm9ybXM+CiAgICA8RGlnZXN0TWV0" +
                "aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8wNC94bWxlbmMjc2hhMjU2Ii8+CiAgICA8RGlnZXN0VmFs" +
                "dWU+Wk1vTnVtNFBBdW1BWitoZkVqMUVjeE0xUEpMb2taejZFd002MnpHV1lpdz08L0RpZ2VzdFZhbHVlPgogIDwvUmVmZXJl" +
                "bmNlPgo8L1NpZ25lZEluZm8+CiAgICA8U2lnbmF0dXJlVmFsdWU+TVhvQXEwNVIyS0w2WlQwQ3pVQ1hocDI4Sm9ZYUxyemVF" +
                "emZoNHQvUjhONHo1OXJYV2RBVmhJYm5wNE5nL2kzN1NtaVFMQmxYRXdoT2RuYVZWdE9CZEd1ZE5kcy9xMVlLQmx0ZXUwOFBu" +
                "VjhOQlhiUHp2S09uZ09Qci9xczhqSkl3bTVNTkJWaDA5NGtHUTRIdGNnTFI0cThkcENnc0tNZUlVUkNuQUdWbVN1TW9iZUkz" +
                "V25BRzd6SGJMYjZJU1hXbVYzRmNrcXhSMTloMFFDWk9xZ210WnQ1SGozTGNpSi9Kcm1UTFZCYmRuRzIzWEJZc3hwZlpxcUM3" +
                "MzZnVUw4NE01UXdBK2pJWWRnR3lnN0xrbmxGK05qNnBFeXVmMHAwNmtZcVJweCtGTHd4QVFRRWZYb0dNRDk3Y053SnB0LzVK" +
                "bVJocE1Uck15dDA0d2s5L0QrY0dRPT08L1NpZ25hdHVyZVZhbHVlPjxLZXlJbmZvPjx3c3NlOlNlY3VyaXR5VG9rZW5SZWZl" +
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
                "RENDQXZTZ0F3SUJBZ0lVUWNUOWUrdzdNSWIvSkhSZmZNeGk1OVJaeGlVd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUF2" +
                "MUNaQWs4MHVRR0RhRXM1TVlJeXYxeWxwNVFvYytlRFI0bHZGT3dYZ2FCTTU3Q2UrUmRzZC8zNTVyd3BRbnRpNy9VRHhuZWFr" +
                "MmJoM2s2dHF3YUxzcm5HMnhOYjJyelN4Zk5rQmlXdDJrUGhzcFVvdnY0cVBOelJNeXVoWnZXZXd1TkE4OHFsSW9ZenA0VGd0" +
                "N0RqdjU3V2dGWkJIZ2pxdS9xT0VsN0ptNzh5OE1DWUN0NmZoNk1DNGZZK0xrNzNiU3dVbU5KRFFQbk9iN2w3RG4ySVhPbDA2" +
                "OUc4ZTVxMVdIZFBkYWdxT1hOYXAwNytmTktTVC9WZDAxa2R1VmhlN2RqYkdyN0FtN2UybytsYTE1VmxMeUZZYjVTV1VjWjVy" +
                "VkVGVlZDOUcwdXE3MTJPcEtWdjVjanJwY1paaFE1T3lBSUVPR0R1ZmdTbjM4czAzblFMWXdJREFRQUJvNEd0TUlHcU1BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCVEpSQmdEZVRYN3NqZDA0WVN4MHQ1RjBDbjRS" +
                "ekFmQmdOVkhTTUVHREFXZ0JUN3BsKzkzR2p1T1lpRlBobDFoRm1sTUlkaDNUQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUJJR0NTc0dBUVFCaG8wZkFRRUIv" +
                "d1FDQlFBd0RRWUpLb1pJaHZjTkFRRU5CUUFEZ2dFQkFMei9Rd1Y3eHlGblpGaHVVbFB3OFFiMktNS3d0SE5XZWxMSTN4b3BV" +
                "OEZNY3NqVW9SamJxeWNaUnd4VUxJQndncFdXOTk1WHNWeW1PdmUvZklQOHVLZU8rOGJVOU1Ld1A5YkVGTHdJM2dSZ1BzWTFt" +
                "VFFtRjJJUlZuU1hBMUQ2YWJ2cGpENEtOUU54eDZwMGxyTm9ybldMbG04YzBhR3RvMi9LLzNlZ0dzaElVdU4yeFlUME5iVW5X" +
                "ZzdGRGdBbjJNNGhFYStoODBmOG5OU3BSTEZkdXBvbm5veWs0ZStUdnFjbVhQVlNjZm5BZmgzTEJHR253TVZoeXBqaGF5Y1FE" +
                "MzkzaHJGNVpUWmd2bk5rN0tEM0VUU01held5VzFreXM0RjQ2VFRkQlFzQklUSFVMZU1jenI5dG1Cd2FtcGZTWE95K0s5RjdG" +
                "bVBrR3BaMmRFMFd2TTg9PC93c3NlOkJpbmFyeVNlY3VyaXR5VG9rZW4+PFNpZ25hdHVyZSB4bWxucz0iaHR0cDovL3d3dy53" +
                "My5vcmcvMjAwMC8wOS94bWxkc2lnIyI+CjxTaWduZWRJbmZvPgogIDxDYW5vbmljYWxpemF0aW9uTWV0aG9kIEFsZ29yaXRo" +
                "bT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgPFNpZ25hdHVyZU1ldGhvZCBBbGdvcml0" +
                "aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZHNpZy1tb3JlI3JzYS1zaGEyNTYiLz4KICA8UmVmZXJlbmNlIFVS" +
                "ST0iI0JvZHktNzNlMTdkYjktMDViNi00YjRkLThhMmMtOTg2YTYyYmNkZWZiIj4KICAgIDxUcmFuc2Zvcm1zPgogICAgICA8" +
                "VHJhbnNmb3JtIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgICA8L1Ry" +
                "YW5zZm9ybXM+CiAgICA8RGlnZXN0TWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8wNC94bWxlbmMj" +
                "c2hhMjU2Ii8+CiAgICA8RGlnZXN0VmFsdWU+Wk1vTnVtNFBBdW1BWitoZkVqMUVjeE0xUEpMb2taejZFd002MnpHV1lpdz08" +
                "L0RpZ2VzdFZhbHVlPgogIDwvUmVmZXJlbmNlPgo8L1NpZ25lZEluZm8+CiAgICA8U2lnbmF0dXJlVmFsdWU+dDkxOUNMSUVl" +
                "YVlYMmlxM01zWGFyaCsrL0I5NUZKWS91Y3U0WlkvdXJUbzZqSzV1YmVSa0pyLzVjNnBGNDZJSytpeXduS1VjSXVyQ2s3cHVa" +
                "Rks4ZStQcmdyUXNKeVFOb3lXWE03TjZtbEVkdmZDV2JwL1Q1bjFtY25RbnZFVTRkSjlYVnV2b2p6dUFiYVJQaWkvWWsxK1dI" +
                "RE5VME16d0xreVNrMW5heU1hMCtPdkF2QS9GbURIZjF0UTA0ODdVbW1wK3BFZVc2alZINC9ZTVZNbERSSmRPOGlkdkhBbWFj" +
                "QVdoOTZOeGFlR0Y3OThJVGM3OW5FREM0RU9XQzNzWGRmbUhId1YyZXhkZVBkaGo3RFJaZEF0cGRqN2g3eTB6ZFpxb004ZEVl" +
                "R0Y4OUZGNGRTQkpOaFNyZlNVOFB3U2huU3VscnJ2S01BUlV5RlJjTGV0NjJRPT08L1NpZ25hdHVyZVZhbHVlPjxLZXlJbmZv" +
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
                "RENDQWx5Z0F3SUJBZ0lVS1JJYWV4ZDNSN1k1ZW9xS1R4T2NNUllwWFdNd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlHZk1BMEdDU3FHU0liM0RRRUJBUVVBQTRHTkFEQ0JpUUtCZ1FEU0NLbHFq" +
                "RUZqZElBQktjTm5Vb0VTNGwxaHZYd0JNMm16Ri9JL0JYVE5GWkdQUzFWNlpFbkdiOEE1QlI0NW1Xc2Q5WUJDMTlKejNIeHlR" +
                "Y3dGdkxuVjRFNXd4c1JCenEvcUM3Sm5DZzIxbzZEUDdsLzQ3WmhNQktEOThMRGhEYkoxK24wWlN2MU1lUm85ZWY4RXQ5eUJ5" +
                "Mm5FWEQ1TTNNU1BDTk85dTRRaUd3SURBUUFCbzRHWk1JR1dNQTRHQTFVZER3RUIvd1FFQXdJRjREQUpCZ05WSFJNRUFqQUFN" +
                "QjBHQTFVZERnUVdCQlJ4U2xpZ0t4a0Yvdm8rVFFxV3kvWnBsblJjYVRBZkJnTlZIU01FR0RBV2dCVDdwbCs5M0dqdU9ZaUZQ" +
                "aGwxaEZtbE1JZGgzVEFkQmdOVkhTVUVGakFVQmdnckJnRUZCUWNEQkFZSUt3WUJCUVVIQXdJd0dnWURWUjBnQkJNd0VUQVBC" +
                "ZzByQmdFRUFZRzRTQW9CUndFQk1BMEdDU3FHU0liM0RRRUJEUVVBQTRJQkFRQ0FnVVl1Z3pWZG9Rb0IzemtmdXBMQXBuNE1E" +
                "QXQ1Uk45eHBUTGh0bVd5a3JteUxtcFVtbVZaM1NqemNGalRmaDVQa3QzNjc2WTE5VXJQRDRCdG5ocmNlUERlQ2puZmozcDhR" +
                "emY4R2hNUyttV2JsMW05TzZpRzFRTlpmSUFINEZwTjA0RUNTcmg3Uzh0aFcrWno5Nmd4ODZtTHYwYWw3d3o0ZUlQU3YyMGEz" +
                "N2lUN1VrZGNHaEJnL3dHZ3NOakVIc1FCOVYxVWNqRjJ2bnJKK3Y3T2VEWHVEdnFLZWR3UC9MV0pqV0JReTAvakg5dDJYVXhs" +
                "R1h0TFQ2MnRzaE5oVmhMbEdLYzkyUFM1V281Uy8zazkwenh1dTk0SXgvWm9iRnhVMzdXL2hvZzFxdHkyNHdBVEFVWm10c24y" +
                "eFFSVmpST0VuMXRPZkZmYnVGTkVnNHpUNksxPC93c3NlOkJpbmFyeVNlY3VyaXR5VG9rZW4+PFNpZ25hdHVyZSB4bWxucz0i" +
                "aHR0cDovL3d3dy53My5vcmcvMjAwMC8wOS94bWxkc2lnIyI+CjxTaWduZWRJbmZvPgogIDxDYW5vbmljYWxpemF0aW9uTWV0" +
                "aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgPFNpZ25hdHVyZU1l" +
                "dGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZHNpZy1tb3JlI3JzYS1zaGEyNTYiLz4KICA8" +
                "UmVmZXJlbmNlIFVSST0iI0JvZHktNzNlMTdkYjktMDViNi00YjRkLThhMmMtOTg2YTYyYmNkZWZiIj4KICAgIDxUcmFuc2Zv" +
                "cm1zPgogICAgICA8VHJhbnNmb3JtIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4j" +
                "Ii8+CiAgICA8L1RyYW5zZm9ybXM+CiAgICA8RGlnZXN0TWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAw" +
                "MS8wNC94bWxlbmMjc2hhMjU2Ii8+CiAgICA8RGlnZXN0VmFsdWU+Wk1vTnVtNFBBdW1BWitoZkVqMUVjeE0xUEpMb2taejZF" +
                "d002MnpHV1lpdz08L0RpZ2VzdFZhbHVlPgogIDwvUmVmZXJlbmNlPgo8L1NpZ25lZEluZm8+CiAgICA8U2lnbmF0dXJlVmFs" +
                "dWU+MFRhOTBkVmN1MWF2YkV0KzIxcFRBMStPL0R1YjhNYlpVZVN5T3VIdE1qUURRS3BFRkVvMjltK1l1OEppWHgxWEptRzN0" +
                "bHhDOWZIeVVENW1FQTRraTB4c2FMNGNsUDFTWXh6ZXJVd3dTUk52Z0VWb3NvTCt1cWUrYXVDaHZUcmo5bUoyM3dxeXJPU3Rx" +
                "U2dscUpKVlJ3cjJqcFBoQUdab3V1aUVXc2JOak9FPTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlU" +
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
                "RENDQXVDZ0F3SUJBZ0lVU1ZaL1VWQzE1YVZIamI0VGNTY3RsVWJtMlBvd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkyTVRJeE5qRTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUF3" +
                "VGV1eW1TWlFqZzN6cXNUSmlVV0lIVUx1YzY5dTNLTGNXTjFNK1dTK2ZzQzhkZjcrTXdRdWplRlRmak5VaXVLV1ViOVN6QUlZ" +
                "RElQSEZIRkZJVC9aRnNlVWRZSEFYQ3pPMG5NbTQ3NDJHVHlmYmVDMFlCbW5MTzlUT0llRUF6eDZndzJPdVBXWWUrU0lqRmJt" +
                "c3cydWdycUlWMklaR3JLQmhEdkVVcTVUSklBL1ZsQ1hFdGQ2TWkwRzBLYm5zM08zWjdPUndVQUVNSDJVeTR2TkZTcEJqZ3lT" +
                "Ri9QR3M0djBvUyt4K2lxcG9qOXphOFdIeFhaOENFcG0wak55YlJ4R2RUUk5FZ081OHhaQzY0ODdNTWUxWmxqanR2UUVoZFBv" +
                "MWVocEJXQlB4K0x3MjE0KzZvZGpVcW5Kc2dwOG5TYUVjQkxWcDhQZ3lkWlN1MDdOaG9ZSVFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCVGUzN0tqM2pVUjFNL2czU3p1VnpMOFlCd2Uy" +
                "akFmQmdOVkhTTUVHREFXZ0JUN3BsKzkzR2p1T1lpRlBobDFoRm1sTUlkaDNUQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFDUGZkR25iWHUrNDd5Z2lQQThWc1ZoVmFoeHkxa3lpckYwLy9sdkdRamwyaEJwNmR3NWM1Vno5ZDNqa0dIVFArQm1j" +
                "VG9ZK1hvRmRzZDNUSUlBVm9YS2ZGd2cvK3pFb09EWEpwY3hZdkRwSTlSSWRBSWpKSTRHeTQ0ZmtXSnFmVEE2ZGl4MWNOcEw5" +
                "cm5IYjdxOWx4Wm1EN2gzdFc3YlhURUpPb3RhOXFaWmcvNnJKVFVSazZMamJYc2hoTjdjbGdkN1ZZaFh1TUdEQ0lFYVRQL2h1" +
                "VU5vMlZJS0N5UW5NYkoyTTlPQ3JMa1pSUi9BR3pqZkYzdVhmK2haWXpCVmx6THRrRkU4L0lDL1E4NUVQZzYzZkZUWUhqOTVS" +
                "cnN5Z1M2K0dydTBxTnhialFuaFpJdjBrd2ZGUFlRbDdKRjJ6bmdCSmZ6Q2FGT3UvV1dKajFaL0ZYbEE8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5tYUlZemY4eGdITzFyNndranQrTDBFbmlqbktnL0tFdmhRSDhT" +
                "NnJNb0lJT3drVnFEY1hnSEdyYmxLT2N6OGdiZmZMUm9tZzVibzdSNEJuMDlEWmE0RElWSGFBL2dQMWgyQ0JrM1IwWDhiYXVo" +
                "UDdIQ3JJSFV4WkxhVk9CZU9IVnZnejVpaFFpN20vVG1FU1BaUHVrWWpPYmpINC9yamtVTlppSE9sMWdnVGhZN2NhT0tTdHBW" +
                "b0ZMS0lzYnI4YXpEYWlBRm1GWG1DVW5kajhsajc3R3h0SUd3d3c4RU1Na00ybTArRmdMV2NNQkR4RUdENUd6QitobjZKeUha" +
                "NnBwajFFbjdIU0habVY5NFJ6ZEcyT2QxeXlPS1FkSVN0djVqYzhrbXBZS2FGNGVTQmdqRDBCd2ZnT00walBxRXNaa2hlSG9s" +
                "TFMvdkNLT1lRZlFYelZmMGc9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "RENDQXVDZ0F3SUJBZ0lVUXQzOGV6OUI4Z2lYZFA1cSsxdFd5YkgwT0w0d0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1USXhOakUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFy" +
                "UFpEVlY5RzliMUFHTmVBcU13WHVMR1czdUJOZUkycElsV2E0V1FabERMVU54b21PK2g2WkgwYlV1bDlGYXRVS0h1VmpsSzIw" +
                "MkZCTmVYblRqZlJaQ2VyZFQ1WkJHcUdyTUNIU3JzZk1SZS92YVBvVk9TTS9kVFVDRk1uQzh6SGtXNDBmcEdlRmRBL3dJY1ls" +
                "TWFkSWhZZmVNVTJhRmpsbFVoOC9uMzk4Z1JhSDNpOXlKL29XNXRCYThOZkVkbXJwazdDTWprSmhBTFNtN0ExZjBoOGdzZzNq" +
                "L1Mxdnk1eHM4NmU0MEFYcVhRNmZlMWVEWjlXdlFxQ0lHWlY3VzRPMWJ4WGErdEg0eE82N2hsUzE4OVlBUnJZVW1FVzY4eldY" +
                "WGU0Qk5rSEpwOWNveDRlSGMwQWdRKzNMNWxBOG55clR0eFB0UHNQRXJ2NkxUYWYrQ0M3alFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCU0NKdG1GYTNDMURTdlRIWlJZRDlaY0F0L3FW" +
                "VEFmQmdOVkhTTUVHREFXZ0JUN3BsKzkzR2p1T1lpRlBobDFoRm1sTUlkaDNUQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFDWjlxYnZ6Qk9YR1ZXVTc2dDNoakgwbVpsSmZkVWZma0JFRkVBUUdpZEVSREZhQU5wVGp6VWFid0tBN0Z3Sm1WMjF5" +
                "ajJvcHNvNXp2bGF4Z1hpcnd3R01YcjRVSFJWZStZWkpUSHhHRG5mQnJlb0RCbW9tS1JzYmVzVmNFYXJ6Uks2dkovaGd6aEsv" +
                "U20zeEZtY3lmdVRNV0RLTmhlNVMrMUJTRjFiUVg2UVdpQkR2ZDI2Z1NZWEcyL2tuOWRyV3hET2VLV0dSSlFsa0tLdnRDOVAx" +
                "VmtXL0hqdk84cmw5YzNDMmJUSDFwd3pldTZmQXh1a0F2ZDdBWVBVUFpqT1dTMDdIV1BEK0F4dWFjVUVEa01YMGgwczh2dk1y" +
                "VkhIMUY2RFJiOWNFWnNMelo4SmZiUDhndzc1Q25SdUZWT1Y2d3NuZ29HR0l0NlhXajIvTWUremxBN2o8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5ucTI5REhzUXVYZGJIeTZ5OFNLbUlhRWYxQ2pWSkJLcWdZeWZM" +
                "WVNscGNYVEM5WUVBYm9hdVh0OEt0Q29VdU9mSjAyTnJjZ0NhTTduRDZMNm5Ua1dTZEQweGd2TjFtVC9ZSzNCRytsSWh4QkRn" +
                "VXE0aGRUc2pMc25YSHVqNGFQYVpYa0Y4UDVKRUtZZHl1dXBJb1JxWkkxWmVxZFpKY3Z6SnQ0V3M5NnVnbFZvaWM3am8rc21Q" +
                "RUpJTzU3L0hWdDVlUndsbTN5MFFyUjhFK3l4cGowZGw4Q2NOSTRORytaMTQ5V2lSbWpLbWNWM0xaanZ2Sk5hUmxhK2NFRXg2" +
                "M2llUmVybVBPT2tpVmFtZDFJWmg5emRDTk1WeEJNdEdmS0ptNTNxK1dOa2ZnamZjTldIWTBxOHpEN2JXZXlWZGFmZ1BXeGJ4" +
                "dHZvWGJLVU9WVXZwWThDc3c9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "RENDQXVDZ0F3SUJBZ0lVRThpZlRWb2ZaTkMwYnNXWkVDc0RkZUJ0REI4d0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkyTVRJeE5qRTBNVGd3T0Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUEx" +
                "VjlrcTUyLzdWWmh5TGtkZWZHMWs2bU5yYVFpaExHOThhQktkKzVhZVI2UG55R2t6cUcyRWpaaFluSEkvUjdBUFM3UC9KRXli" +
                "bGNlN3d2Wi83elJrRVBhWjNpZjlUbU5HVEVEa2kxdlpTVll4VEpjaHNpeHpVajU0RmRQRDVEMEVRTk1qVjJvNUUzeStuMk11" +
                "ejZ1b0crVzl2bEd2bjNsdnBJVFVnb2ZkeXFtWnlzWGZVOTF3Y2ltYTViaUhyY01JMVRGNjl5RzcxbU50VEV5YWRnVTA5YmNP" +
                "V2RacFpWZGI4M1hTWnd6a2w3enZvQVgyVEkvT2duTGtYQkdELzBLZ2tRaThhNVRxRzJpcGNxZEYrS0U4Y3Zpdm9qSzgweHE5" +
                "dURObmUxNlF0QzhLcmFhU1RpelE0b1dmbCtNZHQvR2NhN3BOaXo5UU5DNFRTYmRzbkJaYlFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCVGZjcytoQzV0aTZuTmFyVGxUMHVFN0RIWHJ6" +
                "akFmQmdOVkhTTUVHREFXZ0JUN3BsKzkzR2p1T1lpRlBobDFoRm1sTUlkaDNUQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFCeVgvR2wvYTdOQVV5WHdJdUYxeWlFWXJncU9GSVpLTFBlZkQ1Y3NCeGtpMU1NSHFxOERsa1VZaUxaajVXNzBHYWsw" +
                "MUhXNFVGd0pESlFnN2ppY0laZ3B2ZTQwR3lCUkZmKzhxQ0lvQXlvZG5ENjlyVk9HQ0JtUHZiMCswQ01Iem1Pd3I3Y3hJS2E4" +
                "ZXpTN21YTjArQm9HMUZvZTFkQ3Y4bi83NXBVRklrNmwySDVhSU9uVDk1a2pKUTFMeS9yZ0JhQVlCVFdmaGkwbjNBZTRZWFdn" +
                "eDlrZVZDY3I4ZzFVSTZITk5LMmhDL1NNYVdPK3Z1WW5UVjFvSTlHbUM2OHJJcTlHSGMydVYyWUIxeHIza3pRcis1b0czSjg2" +
                "RnpUSSs5RVo3Ri9temtqenExbTBUN3ZTRXpEcFBPcG05SFhlWFNaM25Za2tNbllvZkRvRTJZWHE3SnQ8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5SUm41Z3lZMFV1bmRkakI1cWlZRjk2b04xVGpQeDRUYVdadTlh" +
                "bC9kNzlsV25JQlo4TUkrZWY2UkkzWGNNaVZkcnZrWXNoV3RwNWV3OUMwU2VGWWdhTThOMHdjSkxQS0I3UGNHalJGL2tXQ0F2" +
                "cytlRThQbXo5Qks3eU1OLzZuS2FFVG1Fbi9TTEtBUWIvNmhVMDJ2UUdxVWlMTXZoa3ZEcHp2aDBJQnU3Q0dhc0cyQVY4YnBx" +
                "eTJXZ2ZWVk1peVNwYUV1b01DNVlzc0VyNFBvQ25KM1VaWmtHdEJEOFl3N1lIOWgwbVV6cFkvWWxJS2FxanJ6cHhqbkJqN2cy" +
                "RDAwbWVCOTJFS2FDVTlGckZlajBOY1ozK3diSHY3a0M3blVOS1lTaEtocFJOYm83bnBTZm9SMkZFWGUzdTZaK2kvU3ZOMlNi" +
                "dVQyak11Z1VjcmNOUEdwbnc9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "RENDQXVDZ0F3SUJBZ0lVUGoxN05jQTZ4L1ZjajdRbmdpKy84V2VBb3djd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1USXhOakUwTVRneE1Gb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUEz" +
                "YW5jeVlxNDdwTnVESENkdURiTTV1b0IwUVd2M1RpSGpsbWlpdFVTaTI1OEk4VW9ydkNYVmVBRkpqVjJZUWViZnZPTklsL1ls" +
                "SERyRWJaOWNRRVBXRjlFVWhSam9Dd25BQlByVFhiVkxNakVtWmVYcWdCanZlUmYvQWJPYmxFZm1RTHVUdDlzb25Vd2V6VSt2" +
                "b1Zsa3BVUTNNeEdOajZBT0RUazZobG5iYTliWEtjNDJRNmNPTXhmeUw2dnM0TEJFVVZpbTY5d212S3VLVVF6aE1ZWlZ2QVZi" +
                "aDdHS283OXBOR0pqR3ZXWGxaem9KcFREVU1xb2NBcjFCQUJ6OGZPVEtlZnVhcUc0TnZvaVgxVFZ0SUVrUXBNcTJWaUsxRW90" +
                "UTc0b3Q0WXgyZmswZE9uQy9QTklWNG9HOENISTNkdlpocHNSVWpNdytUVEx5b3dXNzNCN1FJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUktwNmJqZHJwZGtkRkdOM3FiSUtBaEE2cVp4" +
                "ekFmQmdOVkhTTUVHREFXZ0JUN3BsKzkzR2p1T1lpRlBobDFoRm1sTUlkaDNUQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFCZXZieVZJUWhoNEZMUy9DdkFBd2lWNVNob1djZzNUalJVQnFsUFpKOEszNFZhNjRSL3ArSGRPcnBaME50WWdkZGlG" +
                "cDN6YjlWWnI4NWpsK3pNTmFxRlIzckRjUmpxY2hueGwwdERHdWQ2a1l6Q3dZaCt5cVZRbGdHaXhTampaOHduY1RhSjE1Sm56" +
                "NzZadTlNdW1hd29zdnpiNCtleE4xMElHaXJmTzVpK1RDbXYreE41cVZtY0NsNE9aRGQ1eW9xNzR5ODYvVW94RG9NZXo0VXNp" +
                "RmpJK3hza1hrNUZpOTQ5bG82WEFJNndzd1laenVNTlhIZnpOL3NtOWRTb2MweW8vM09tL3BxV0JKNG5tMG1nbnUrdVROOGRI" +
                "aVdHL2V5ek5DaXduZFg0RjM4c01sZGovMG81cWI2cWpobWVldVVoejJWT25wRUFnRVg0QmQrb3I4VGs8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5zbWRhMG41YVNIVktKVTM0QWlMbCtua0F1R2ZmSUJ2Vkt5aWtm" +
                "YzZnd2hpMEZwaGNWT2RWRHRGZ3Y5Sk9YbmxKOXZhWVV5VXNZSjlNMnVRRUNvQ1lUMDVoTnZGbFYxY1BtenU1SHZLNU1hYzJz" +
                "Z3lxZ1ZrYXZLc3doa3ZnNnFxMGxHMUlwY0Z1a0JNb2NaQ0lXaCtFV2JZczNZNzA0ZGMyeEhNNG9CR2pQNUlYNFI5dithVUdj" +
                "V28vK2xyckhHZmdFOU5VRk5qdXRybUVQNmFwM0dYVUNGOTQzWXlTVXMzY1Ntd0I2dWZmU1pUb1ZCUzV4OUZQbUsva3lvYjNB" +
                "aUpZRS84MjBlZEl3dW43TlkvR0lYZzFGdHJtdlpWR1dlNHFaQTFZaVN2TnBVazhiUW0xbDRlWVErYWZGN2M2aVl0WERPUGpo" +
                "TC9hWGxJL01jZGJIZUlxVEE9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "akNDQXhhZ0F3SUJBZ0lVZTdBZDRpZ2tXVzV5a0tWZkJ1bE5FRTdxZ0xzd0RRWUpLb1pJaHZjTkFRRU5CUUF3Z1lJeEt6QXBC" +
                "Z05WQkFNTUlrNUZUMU5VVWtVZ0xTQndiR0Y1WjNKdmRXNWtJSEJ5YjNOMGNtVmthU0JGUlZReEN6QUpCZ05WQkFZVEFrTmFN" +
                "UzB3S3dZRFZRUUtEQ1JIWlc1bGNzT2hiRzdEclNCbWFXNWhic1NOYnNPdElNV1paV1JwZEdWc2MzUjJ3NjB4RnpBVkJnTlZC" +
                "R0VNRGs1VVVrTmFMVGN5TURnd01EUXpNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFr" +
                "OWkwVmowN3BSRGpRbVd4aTYvKzVUbDJLeFVZUnVZcTJYRVRzUUtWMTVLbHVkdDV0dFJjT3RXdi9Bcm8yMmNlSXYycnI2VUhl" +
                "SDg4cFBncGs5SVhRVW1ZWDhJSU9NVVZUcUhGWS9TZjg0Nlh3M2wycUdRQy9JMGdzWkRNTzRoUFU0bzNKMXVHa2xKQ2hFci8z" +
                "MFBTUTF5c2dRRFhWSVprMXZTTDRYOGRJVzdMcCtXZDdaanBQa3dNalRjdTJjRitoSU9udUZkeWtwd2RKaDVDZWxkc096d1J1" +
                "L0Y0ckZreFlYU3pJY0c2RncyOHNBM2xxWk1nUk0zN2NIaDhYOXgrQi94dkdCSzV0QXQ5b0dwQmNHQ3J5QVJIR3Q2RldqQmFv" +
                "bzBCZ3JCVFpwS2QzK1NOWWw2OFljK3pQaHl2WFNLM3JDWXloMk0ydHV3dTlZR1RvREp1SlFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUVNvRVFBZzZvTGtCMFZqMDZsZ2tEUWYvQVlt" +
                "REFmQmdOVkhTTUVHREFXZ0JRU29FUUFnNm9Ma0IwVmowNmxna0RRZi9BWW1EQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFCZ0RCa2NVTkpKell1aDFSQWxBZ0p3RmduR3VibDFzZ25DZWRKL0wyOHhHU0RQdzRTMHorNFp5YmZVUmd0RSt5RlRH" +
                "NS8zZ2gwUzZYU09LeHFPWTgzOFNydEY3NlB4UC9xdzlHNTlVME9ZTm5lN3ZXTG11YmxOWkxWZnpwK0xVZmdLalNZWFY0bysx" +
                "S2d2Nm5COVNqK0RPMXl4SUtFWmd0cGMyeFprKytzbVJHditDbGxhcFVzUlRWV2d6ekFJdGhYeFpBL1FQa3ZSZ3YvMS9wTUEr" +
                "OERyMGNXVHcrR2Z1bHVqVzFKNGtwQ3NpbEkrWVNVOWczZUhSUzl0anVNUjRJdFh3d2N5OXJMM3p5TVFGZmxiZTdEVmJQc1hr" +
                "K2l0bDBGWmg3R0xBblAyU05OLzBaZzhhRnpQa2lTcFgvWWxud1RwdXhMekNsb1l0SU1MaVc3L0FjL088L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5mUjdYeE00dWg1OGwrZmtSY1E5ZWVGbU1nSGhUWnNqdnBPMU9y" +
                "SDRybFhYMjgxUW1nanhjcEVuL3drbG1mdGhsUkRRSHFLbEdQWi8wRmZBQ0hRaEtFR0ZOVkVYanZRUlZwNlVCNFZWSlBRdG5j" +
                "SDBBTG1vRWs0SllrSS8zRFVhN0FDWjRKdXFoTmhtVDhaWHh5R05EOXozTVpIaEUvKzZmQkk4WnRSTUpPWmRObEdlbjVrcFp2" +
                "WkRHQmROb2NvWTdVdTBwVU81VjVNN2MvZEo1bXZibWgzZmZUVEhKUnJKbTRrek9sTVc5WFZlYzZyUlJQY01pOGJ2ZjQyYmtH" +
                "V25YNHVQalVDZEpHNkp6YnRCSkNqRGlkOFlXTUE5TzZuMTl2Q01ObTcwNGoraEVkZGZBK29ibTljZ3RUaGpPNmVvbW9WazBY" +
                "T0F3eVI2aGZhQVcvQ1NUVWc9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "RENDQXVDZ0F3SUJBZ0lVUzhEYklzZnZvNXAzcy9uT212ZTRBZVk2QUI0d0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFw" +
                "WUs5cFBNeWVaVkF1bENCM1A2dEV2UFFSVEdNZ2ZXVE5mR0lUTjNyeVpFWFBCdWErWXBVdVBGdTAxeU0vMk9NZWQ2UW1MWXk1" +
                "WWlvaktkYzM2TmJVZWM3NnZsbGRyMngzN0UyeVVhZXpacXU2RzN6K3hJbE04Ylh2TWZrbElCNUtzYzZ3SUJnRGdBVWNqNW5D" +
                "VUYwUHhpOS9NZlBURFk1YUZyUWxQdzQ0YWRkUmZDRTNXQ0w3SlNvVmFmYWQ1WWdjN2xXa09jZlptS1dUY0N4R2QrTXV2SmFv" +
                "dFdIMHlDT2g3TVppMVhPNVhrRnRMMUU5QmJIQ2hHT2JTajBnVllHZ3ZwcUkrMzB0NUVNdlViRUw4elkrZXJxMXJFNmZPRFNW" +
                "ZUU5UUtQYlRoa3lXKzUyTXlJSWJMQ0ltK05IUjdFR3hZQkoyS2t3OUk5V0s0bmN1M3ZxcFFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCU2dZWTFjTjB2cFJLSkp2d0MwVW5Dd0VjSXVV" +
                "REFmQmdOVkhTTUVHREFXZ0JUN3BsKzkzR2p1T1lpRlBobDFoRm1sTUlkaDNUQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFBUE1HS0gzelFYMnFONjlWYmF0c2pOdU1ua0F6eTk0dVFYcW9tSDRBRWhoR2d0MTNTbjJrNjZhSUp4M0RoR2Y2YXEy" +
                "aDRSa2VvRFVnbjNrNVV6b2MyL1RxbFZOTTJzYWNMak5pNE9oWjM4c3BRRnRBM1ZGdXNTcFpPYlBCZHM0bGNUTGprbFJxeFZp" +
                "TnBRRHdNbW92VXBPWEdJZ3puNFB2OFBUS1N6RHBSY3BZUFJPWFZmWWthejNtVHJwVlVuUTh1OU41SFpnMjhnY09SVUVtb2R2" +
                "ZEJwREl3T2JEdm10RUhQMEF6aHdFVGlzSUQ5SjQ3Q2dkaUc0d2xMaTU1UEpIYktUeDJlVmMxYTlsN2ZxUURYampyOUFSU3ZR" +
                "WlVtTUxuRlJXTDVZZ1hrelpoS2NPTDlyQklQNnRLaEUwWXhjS0tTNm1SUkF3dzlrcmRjU3BzeWY5WEU8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5ZTGs5WEpFUE5WVDFpa1F1MzJSOU9sZ0E4UG00bEhCWlI5K0Vq" +
                "QTNtNlV0OUJpZHZuVTBPb0tLeTdoWXJWZEVqbFgwTXhEdnBYbE85dXpBZ09WUk5DVU5NaUNxcDJQSWY0ZTVxdmczTEdFQ1Qx" +
                "bGp5bWtMSkE4VEFKNy9IOXNidHVWZGVYRTl5VnBsWFdiU0l4cTZVY2cwdFo0QmJpVko0VjF2SSs2VHBPSXZPT25haUdQNmhK" +
                "b1A1ZTBkcklsTi8rc2Y5a1h0Mm9iZEF1KzFGVmpjSVdvRGVGUWJMV0t4c3lGYVM4MnFjbU9ObU5wd1d1dGNrWlFUdUNtd1J4" +
                "Ri9yWkxnaUtPYVF2aCtMa3VQVWJUWlVjbkpSejlHUEU3YVluRWNtMVBlSjhVK212Q3p6dnVBL1ZwVDl4ZnNaNnFUV3BubERt" +
                "ZnJGMXlxWmdONS9Pam1GZWc9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "VENDQXRtZ0F3SUJBZ0lVU3g0MnFVMGtIZDNMM1lKOFZBNWJsTXNEMDNvd0RRWUpLb1pJaHZjTkFRRU5CUUF3UmpFVk1CTUdB" +
                "MVVFQXd3TVZFVlRWQ0JqYVhwcElFTkJNUXN3Q1FZRFZRUUdFd0pEV2pFZ01CNEdBMVVFQ2d3WFUxbE9WRVZVU1VOTFdTRGln" +
                "Sk1nYW1WdUlIUmxjM1F3SGhjTk1qWXdOakE0TVRReE9EQTVXaGNOTWpjd05qQTRNVFF4T0RBNVdqQ0JnakVyTUNrR0ExVUVB" +
                "d3dpVGtWUFUxUlNSU0F0SUhCc1lYbG5jbTkxYm1RZ2NISnZjM1J5WldScElFVkZWREVMTUFrR0ExVUVCaE1DUTFveExUQXJC" +
                "Z05WQkFvTUpFZGxibVZ5dzZGc2JzT3RJR1pwYm1GdXhJMXV3NjBneFpsbFpHbDBaV3h6ZEhiRHJURVhNQlVHQTFVRVlRd09U" +
                "bFJTUTFvdE56SXdPREF3TkRNd2dnRWlNQTBHQ1NxR1NJYjNEUUVCQVFVQUE0SUJEd0F3Z2dFS0FvSUJBUURFNkh1czczb2tp" +
                "WFRpeStPc2I4VHpCN29vMDJPcVJIUStZTFdLWmhRRHRQb0J3ZU5QVXlFU3Y5azRnZlRZNGI5djR5Wks0Vkg4ZXlSc1dUbVRj" +
                "bmpGVUNpUjVpQ0JNOHhHalZ2T2g2VTRiSEdBNDNyVEdoeXRoR0ZuWkF4TVd4TnpFUTgwMFJYU0FGRDkrWExkZFpCNklpcGg1" +
                "TEFqZXRuT1dOd0YxTDl1ZFIxWE8xUUt0RUdPWmQrYit1NDVWM1VtU3RITHgveHh3UWJ5WlBjMHVtbkU4Ukcrb2JQOCtHWlhk" +
                "SGMwbVRWcE5nYVA1dzVtYWZwOUVLMnQwb2NidWNpMGdxQWRaVG44TVMyYnpKS09lOW1oRk1haVlubkduV2tuNlpwcENmditj" +
                "YXJCaE81SzdQdU5PWWQ1L3BzOTB5WlRJOGtEUnNpcW1JUUtlbGEwamFObkFnTUJBQUdqZ1prd2daWXdEZ1lEVlIwUEFRSC9C" +
                "QVFEQWdYZ01Ba0dBMVVkRXdRQ01BQXdIUVlEVlIwT0JCWUVGTnlnM3I4Q1ZnbGFpNEhmeTJHaThWcHdDZkpQTUI4R0ExVWRJ" +
                "d1FZTUJhQUZMNVJmb3E2endhYkcyTWJ3YThsSWVYRzBkVjZNQjBHQTFVZEpRUVdNQlFHQ0NzR0FRVUZCd01FQmdnckJnRUZC" +
                "UWNEQWpBYUJnTlZIU0FFRXpBUk1BOEdEU3NHQVFRQmdiaElDZ0ZIQVFFd0RRWUpLb1pJaHZjTkFRRU5CUUFEZ2dFQkFEaXBV" +
                "RjNSbWJQREFDL0VRd1lrM0xBQ0x6VFlObHZ4YUZmeUdHb0xZNlA0UVY5UWkwam85S05mT1dIcXQwVk9tZmR5RG82NWxPSnl6" +
                "L2tIcDNLOGlxeEgxNTQ3ODdVZHU4MTlHYWZvZ0U1UTZ5RkZsd3pmTHlPMm43eDYyTmRhNDljTU5Kd3Iyd0ljdVJsUC8zY2tE" +
                "RXhYTWdjdlF5blBEOGdTSGRtRVZzNWVtem1oMWVDQ0VYaTk4MW5KSjlnRWRpVHl1SWF1dEhIb3lscHlEMkI5ZXZSOUc0QjlY" +
                "QzFLTlVLdWhqNFBYN0gwLzVoV3hrZ0hkMmFEQitENHhYUm5QRGxaTU1oZmpuaGZ1THZRMjU5QTJrcWpDVDJlSXlxU3VGaVFN" +
                "VHgvcmQrbU5CNy9KejlSZXhTdGN4WVNYU3VEaXlDWERqbG1XNWNxbE5YSFp4N0Y1V009PC93c3NlOkJpbmFyeVNlY3VyaXR5" +
                "VG9rZW4+PFNpZ25hdHVyZSB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC8wOS94bWxkc2lnIyI+CjxTaWduZWRJbmZv" +
                "PgogIDxDYW5vbmljYWxpemF0aW9uTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhj" +
                "LWMxNG4jIi8+CiAgPFNpZ25hdHVyZU1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZHNp" +
                "Zy1tb3JlI3JzYS1zaGEyNTYiLz4KICA8UmVmZXJlbmNlIFVSST0iI0JvZHktNzNlMTdkYjktMDViNi00YjRkLThhMmMtOTg2" +
                "YTYyYmNkZWZiIj4KICAgIDxUcmFuc2Zvcm1zPgogICAgICA8VHJhbnNmb3JtIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5v" +
                "cmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgICA8L1RyYW5zZm9ybXM+CiAgICA8RGlnZXN0TWV0aG9kIEFsZ29yaXRo" +
                "bT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8wNC94bWxlbmMjc2hhMjU2Ii8+CiAgICA8RGlnZXN0VmFsdWU+Wk1vTnVtNFBB" +
                "dW1BWitoZkVqMUVjeE0xUEpMb2taejZFd002MnpHV1lpdz08L0RpZ2VzdFZhbHVlPgogIDwvUmVmZXJlbmNlPgo8L1NpZ25l" +
                "ZEluZm8+CiAgICA8U2lnbmF0dXJlVmFsdWU+Q3RuVmVVR2F0Tko2aGV2VnkrYXZJVk5NcEwxaTUzYTNPQzNDOWlpU2hqU0FC" +
                "a2dtVUlWdWNvUEIwRm5jTVNoK0tRS29INmQ2aXJUZUpkQ3RFVUhNU2xPcW95anlQWUJYa0RIblU1Tzh2eGwzaWVVMkpoTUJk" +
                "V2VHak0zWjF3UWluS2FUY3ZzZ3lkUlR1NGtPazRoRWp6aE9pcDFZN1pJbVlDbnNOcXlnTGhCajRhUXdWdDhDdG94dm8wZUcw" +
                "azlSQW50c0IyQVZqdC9HSFlRNlpCLzRLeFlEcUNVYVhiWVpmR09NZlExZFZEU0l4NmpCWjJBL0l0Z0ZuVTdYWlJmbXF4VnQz" +
                "bFdxbmR0NlQxSnFaS3JHSkk0eWtEOVNCMVFEWTIyUWVQTzRIWVlEckNrcmJtTWpJNlZXdEdSTjUyRGxJYnRlN2xRNVhmVTZZ" +
                "VnFaeVdaNHZBPT08L1NpZ25hdHVyZVZhbHVlPjxLZXlJbmZvPjx3c3NlOlNlY3VyaXR5VG9rZW5SZWZlcmVuY2UgeG1sbnM9" +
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
                "ekNDQXR1Z0F3SUJBZ0lVSnFidy9ZdS82UVdScmo5TVlVczNLN2pWK0xVd0RRWUpLb1pJaHZjTkFRRU5CUUF3U0RFWE1CVUdB" +
                "MVVFQXd3T1ZFVlRWQ0JEUVNCd2NtOXpiR0V4Q3pBSkJnTlZCQVlUQWtOYU1TQXdIZ1lEVlFRS0RCZFRXVTVVUlZSSlEwdFpJ" +
                "T0tBa3lCcVpXNGdkR1Z6ZERBZUZ3MHlOakEyTURneE5ERTRNRGxhRncweU56QTJNRGd4TkRFNE1EbGFNSUdDTVNzd0tRWURW" +
                "UVFERENKT1JVOVRWRkpGSUMwZ2NHeGhlV2R5YjNWdVpDQndjbTl6ZEhKbFpHa2dSVVZVTVFzd0NRWURWUVFHRXdKRFdqRXRN" +
                "Q3NHQTFVRUNnd2tSMlZ1WlhMRG9XeHV3NjBnWm1sdVlXN0VqVzdEclNERm1XVmthWFJsYkhOMGRzT3RNUmN3RlFZRFZRUmhE" +
                "QTVPVkZKRFdpMDNNakE0TURBME16Q0NBU0l3RFFZSktvWklodmNOQVFFQkJRQURnZ0VQQURDQ0FRb0NnZ0VCQUxLeEJlcEZK" +
                "MXMwYU1PRFgzblVkY0x4N2NCUjRLbUhVNXc4MkhxK2ZxY0dMMVo2ak9zSkU0ZzVPNTBTMndzYzdOdXQvSDBNMmJNWEJkZ0V3" +
                "RmVxYzloeGN3TDUreEY1eHpWL0FhWGxpQnY2SkU5Lys5cVBFTVplT1A5WjV4VXdyNG9ZZmNCN2JVdG9Cc0h5ZFZ0Y2xVcnJU" +
                "TFlmUWdyMFRDQS9rdXkwRmtoVG5RdEVicG1zcGhsQlh3bGlHbnMya2J2ZGFZUVVzb3Q2ZFUxSDJYMWM4bWxKeXJwbVJEall1" +
                "dkpPZWtHWU5IMDVXSCtlOG5xcjFHRnlaL2FBUWZ1aDAwZyt4cW92SWNUM2lCNjBKSWNUZHYzUUhIUjFoRG1wMHBrZmtSMS9U" +
                "NGVVL05mU2ROZmJuQjZaZFZubXZxNkVzS0JvOTF3UlVwenpKUVhpSnhrOEcyVUNBd0VBQWFPQm1UQ0JsakFPQmdOVkhROEJB" +
                "ZjhFQkFNQ0JlQXdDUVlEVlIwVEJBSXdBREFkQmdOVkhRNEVGZ1FVaVpNcjNkb0J3eFlpek9DbkJXNm82NjFhZFZnd0h3WURW" +
                "UjBqQkJnd0ZvQVVnTEtTKzBERUdWMlR6T2QzSEtrR0VhSFJDSTR3SFFZRFZSMGxCQll3RkFZSUt3WUJCUVVIQXdRR0NDc0dB" +
                "UVVGQndNQ01Cb0dBMVVkSUFRVE1CRXdEd1lOS3dZQkJBR0J1RWdLQVVjQkFUQU5CZ2txaGtpRzl3MEJBUTBGQUFPQ0FRRUFZ" +
                "Q1huamxtV3BSL1FzUCtFVW4xYWcrVXhUdm03WDlGU0x6bERicmlJYUU4M2ZNSzM2ekd1aytDbitHbHpKMk40VFhOODNXK1V0" +
                "ZjMzYjA1UVRjUnVsZjNTbWdOZ01jRW5qcVBVZDlMMVRFR0NsdENaZ1huZjR2d0pUd01yTWFLbktXY051emhyOWI3YlRhZDBq" +
                "TCswbEdsMVpZNVFiTWtLKzhOT29aRStjbW5wYWlQb1hBT2R1Z1FlbUxKclBpaGlYQ0VnWVF6cng1TktzcUluVXlUb2x2YzU1" +
                "YSsxaTR4b1RhUnBuck1vYzFQWWp2VlNoKy9oYXJMamVZaGJSRDhsT1VULy84QWZPSjZUczNLak1LR3I0SWk4dU5zZTVXNG1j" +
                "bm95Y2R6c0g0ZXh2VXV2U1lrY1B4cm9kN2lZTlYrdGJ4QWhjaHdjb0QxRWJMWkpXTFVxMkE9PTwvd3NzZTpCaW5hcnlTZWN1" +
                "cml0eVRva2VuPjxTaWduYXR1cmUgeG1sbnM9Imh0dHA6Ly93d3cudzMub3JnLzIwMDAvMDkveG1sZHNpZyMiPgo8U2lnbmVk" +
                "SW5mbz4KICA8Q2Fub25pY2FsaXphdGlvbk1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1s" +
                "LWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1cmVNZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3ht" +
                "bGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+CiAgPFJlZmVyZW5jZSBVUkk9IiNCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJj" +
                "LTk4NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAgICAgPFRyYW5zZm9ybSBBbGdvcml0aG09Imh0dHA6Ly93d3cu" +
                "dzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAgPC9UcmFuc2Zvcm1zPgogICAgPERpZ2VzdE1ldGhvZCBBbGdv" +
                "cml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZW5jI3NoYTI1NiIvPgogICAgPERpZ2VzdFZhbHVlPlpNb051" +
                "bTRQQXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZaXc9PC9EaWdlc3RWYWx1ZT4KICA8L1JlZmVyZW5jZT4KPC9T" +
                "aWduZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPk1mZjVOR0tMbHJzTFJpLzJ2K1VPM2E1anZKZktrZDI2RXRqMDNtYlpL" +
                "QUF4Zm1wMDBmcjdPY0lETWhtN29xVUIzSDhTRXlIYlN4MTdDSHZQc2pLTVdYT2k1NnhLMUFPMkQ4Z3lFLyszV2J6ZHE3NEF0" +
                "VEhMQkUzaWhibWEvRWxlQllPNlpJNUlNTWxPZDNiYktkRjVjcEcvTktPM1ZHazBYdlZ2L2lHSnMxQVB5Z25GMS9hNlFiYWk1" +
                "Tzh3NXQwVStQb3J6YktuUks4MkM4SHpRbGFxTFQyNWJRS3E4em5oZ1N6cERVK2p1OGdzbUprOXJ1OU56OVNZYmdSN3RxV1ow" +
                "bjIvaXE1ZUQ1a2gzM2dLamJuM0RFS3lBVEVXOGZPeVBId1dZOStnZGtpbnpoeS9Ub1hkY3BJREQwdWNlQ1E2cVJJY3hqalh1" +
                "T3EwQmh2bHZGWEJJUT09PC9TaWduYXR1cmVWYWx1ZT48S2V5SW5mbz48d3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlIHht" +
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
                "RENDQXVDZ0F3SUJBZ0lVUTAwaCtNMml0V2pBS2orWW1BU1pGa1JvcTVFd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFx" +
                "L3A3SjZtV05iTXVnMkRpVlh0UDl4OEU0aUkyUmRGcTVoVTZkeWR3OUdWcDNhcEwzYnhhSDdTYlJxZGkxazdVcFdyNkY1dFJm" +
                "dHNrYXlkNTVHZm9RSmZzOWp1dEpRWlpZM0NmSkkyMUNkQ29SbUpMcjc5NHpoTmdyelJPU0ZoQllsb0J2ZlcwRU9xQ2VKNm1r" +
                "S09iTkhwN1kwSnRuRHdLOVdIeGVMOFV4VTh1WVRxM2ZjL1dSKzY2THFtNFBsZzJVUS8rRkwwOVN0dUNhaEw5M3hpWjBPVWVE" +
                "YTRTbzJoWTBJTzdHY2UweGN0ai9mc041WDRycjVjT1AzZHJOalVvaVFvTzNncWVqRENNZ1dveGFWakhyNUNDb25EbFQvYkh1" +
                "bGllTVRRK0Y3Mnp5U1VNUm5qdGFXRUI1WHhlNGprck5kU3M1L0hGQlg1N3VSeWRBMkZPOVFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCVEdSQXpUY3REVlp3bm9OMjcxZmR0RzhPczh6" +
                "ekFmQmdOVkhTTUVHREFXZ0JUN3BsKzkzR2p1T1lpRlBobDFoRm1sTUlkaDNUQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFBeXltN0d2ay82b0tVQWtlbU5wUTcyelBhNnV5MS81MnpzMWM5cXJYeTM5UE9yUm5ndm40eEtDdzh3Mk9GYnRxSERv" +
                "SjZ6ZkU3YXlYUm85Nm9CalZiOXlUbmhLSllpbVVZb1pmU0cveFV2bWFGMU1CLzM5V1E1S2Y1SW50REs1TkQzdklDRlFqWGRD" +
                "OEd1dVlidFkrclZNa0hOL0Z4eDJIV3ZUV0FSZys3R0U2a1ltNHhqMzRLK0VTL3UybEF2WUNXb2kzWldyQkRDK1FMYXBiM2hM" +
                "Z2JtV1ZNTXZ1dzh2UXAzU3NuYjNNYzBIR214OCttUUVnbnRvRTU1eXZSd2l6Q05uaDJHK1I3eDZpdHgrZHR6LzI1TGpmREp4" +
                "QkQvaCtCSU9kcTJqb2JuQVJvZjFWYlhZVGxzTUhlUC9QU0NjcGJPR2FmbXd6Q2R6azhkMlY1K0oyd3Q8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjc2hhMSIvPgogICAgPERpZ2VzdFZhbHVlPnNJ" +
                "djJoM3BpcDRuZW1NMkN0cFNJckZtMjVyRT08L0RpZ2VzdFZhbHVlPgogIDwvUmVmZXJlbmNlPgo8L1NpZ25lZEluZm8+CiAg" +
                "ICA8U2lnbmF0dXJlVmFsdWU+Ulg3ZUNCaVEzV1R2dTNtdWQ1V3dKYVB3RE44RmFudURFU3VOM3NWemNlYkNPS2dHVWN0NUhI" +
                "bGl3bDBrUGdaZUpraUhXczFOVE9RZmZIU2xSSlorczB3ZFUvZWZKRVcxakxKb3FicGZRNFFtUGU2a2cyUTg3OG1LeGpGUWE5" +
                "YTJOWlNuUWRycnptRS80STF0cTVNVFNkdjl2NjV3dnJlNzdCMTd2YzBQdFpvZ0Q4cnVzVFhHRmhHMkprdFlVbG5kKzVPRTQv" +
                "Szg0eHBhc2Z5QlNnRmZFZ3RhS0paNGlzWmIvYkNnMGVrRWtqSHBLRzBjM3dCelA4cjg3Uk55eDB2T0hTckE5V1FSVHFZbGtl" +
                "aWNDWk05M2VYQlNtaDkrSzJaNkxRNlh2dHRCcGZxaFVPWVFjWUt4UkFOS3ZydUFkTjgyQWdtVTlHdmN5Zjg4WHpTd1FldVFB" +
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
                "RENDQXVDZ0F3SUJBZ0lVTFpscTBtVHlNbWY2aHhSUU12MWFhRzdyclJvd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFx" +
                "SjFjeXYvVHBHKzlxcWplMzQvcDZjWUl3TWhaN3BsMldDTDRoOTZzZEdpY1FFSG93dnRVOU5pVHRzaE8zVllIL0dIUlVsNzd0" +
                "dHJxek56VTd5cFRTR3hYY1RLN0xyR0ZSeHdCTCs0TGxFNVZrNE9lSC9FRkVKZXhNRUVxYlhrQklDMVRQcGtnWGEyNkRyaWpm" +
                "di83Z0hsUHBiZXZSU3hJN1BXQm9oZXVpRENCZWxXeUE1ODg1dGEyQzNxWFgxa1JFNUxFcEdCc05iZEw2OExMWXNjeVhXSHR1" +
                "VlIyTUNRMmZOellHN1VSYjhDaGN4dVBtaFIrbHdZWDZwZU9YRllFMFNyUkJPVUFlOE0xQ2lqZFF2U3Branc5MUNSd2VOelNt" +
                "a0Y3NnhXQlM0UTRnUk05eW45LzNNd1RaanQrVWEvTW9yVkpTWERyUElvd3g2eWUvS0R4TXdJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUi9EQkh5aDlNcGRqVFI1Rll5UE9SWDNTMnE3" +
                "REFmQmdOVkhTTUVHREFXZ0JUN3BsKzkzR2p1T1lpRlBobDFoRm1sTUlkaDNUQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFCZ2lVb2dUaDFlNXVicTdZMllGMkpsaDZ6RzhrZmkvajVNOGh0RS9hQmlZU0FUd0ZTZ2tJbTBuTnpvbk4xL2V0UVNB" +
                "M2ROZ1hxeEFmVWtSK1J5UWk2M0g2TWpjL3E3Rk0xUE50Zjd4MTlBWXN0VXBsbVRzTSthbWUvNFVLdVNVVk1QVTVjRVlFZmNk" +
                "L1A3VXFVQk4xL2kySGFXc1NiMHpoKzE1THBFQU5lWkZpa0E0RWVBYStkNkp3QXpGNUFTVFBUMFBhTm1xbUFUdTRtMnNOdFhT" +
                "Z0JqY3M0b0VGUVoyWGg5eWRVNW1OTVVYay9vWTlSd3NUZngvZkxwS0JpY1MySDNlY2tWUnUxUWpMdzcxZXNRdmp1TkpVZFJQ" +
                "WTJPeFE1UzdPNm1CL3NrTXNiMVJGUDFmWHEybDQxZUl2MTNiekhPbEdMc0FNZEpkekNsR3hTcGR6RGo8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMC8w" +
                "OS94bWxkc2lnI3JzYS1zaGExIi8+CiAgPFJlZmVyZW5jZSBVUkk9IiNCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJjLTk4" +
                "NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAgICAgPFRyYW5zZm9ybSBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMu" +
                "b3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAgPC9UcmFuc2Zvcm1zPgogICAgPERpZ2VzdE1ldGhvZCBBbGdvcml0" +
                "aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZW5jI3NoYTI1NiIvPgogICAgPERpZ2VzdFZhbHVlPlpNb051bTRQ" +
                "QXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZaXc9PC9EaWdlc3RWYWx1ZT4KICA8L1JlZmVyZW5jZT4KPC9TaWdu" +
                "ZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPm1vNUxSZmt1SUlhemFKOTRMWGExNUh2aFdZb2ZES256U295WWZNY1JUS1J6" +
                "bkdJenBFVEI2VEtpRkxZdlNtMCtzY1UyeUtUYkFQYUVCdHQ2OGd3ejl5cnJON1RRN1lRenk3OUhBcjZFUzdVd1NDL21CbStp" +
                "NWRhcm1Bc2tPamZ6QkZKTDUwQTNSRjBnMkppaktpZExkbjl2cXl2TUwraVd5WXdLRkUzeGxlTjVQVk5leGRsMlVvZy91bnFX" +
                "MjdmaUNZUEVTN2hKOWUrSTRyZG9xWHk5YUZEY3lDVVlLYk1abkViT0UzMFdRbzEwUlBmZDNDb2J5dkJnU1JjWmdWRU1BelM2" +
                "aUxHWk4yc2M4MHBaSGRaVEYyWDZROEF5UElpWTlvQ01tL1dVMFJRRFJlbmtycWpOTlNmREtoUklhS3gyMHAzaGZTN3JYMCth" +
                "bFZUZkdvQUhMdz09PC9TaWduYXR1cmVWYWx1ZT48S2V5SW5mbz48d3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlIHhtbG5z" +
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
                "RENDQXVDZ0F3SUJBZ0lVYWg4bmhtUkdYTkQrMlQxeW1YbDZjdWNyWUlNd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFx" +
                "ckZrbVhSU2RyTy9uYVoySys1TGJ4Q2kwWEZUN2d2S2lGZlFnaDR6eGJuZ2ZNdk9TUkxLcVI0Sm5RQnFlTUtLWGlBNEI3emt2" +
                "QWM1RjRDT0ptK3ZKOGtTTCtxMVdYeHlUajlEb3FEeU4rZHhDcEJGWVVqRWF3MnhTWS9qUTRtemozWXJ0M05WdFZzbzNUYTNv" +
                "ME9pOWNkcVFsODhwVk90blhUZEZKaDl2NGkrSitNZ20vY2JaekxJV2grcC9GdXFPUjFoSmY4K1VDbFpSd1VNaFBhYVNDMUp4" +
                "R2lOT0FpMDR5TXpZTFZoNjFZTDFReW5XTGwyOG84L0dmVmIrelNTZ1VBc1hWbzB4MGNSZzhvSHJtMzFsODdOdVQ3cmhYTy9m" +
                "WXNhMWFpc0pnM3F5aURhbGwwbys4ZUZld3dQQmt5MzZMVGFaaWxJbHZ4dVRINUhFbzJFK1FJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUVAvVk8xelpPQjZRamY2SGhNRmJZWEdEdTBX" +
                "akFmQmdOVkhTTUVHREFXZ0JUN3BsKzkzR2p1T1lpRlBobDFoRm1sTUlkaDNUQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFDWkVtVlJYZS9pMlVGcWQrRnBOc0YwM3VNUVRobkIyUWFiQmNJMG16YTNITXpySUtNVTNzNnBiN05jUnNjVDZIRFFy" +
                "R3A3eWw1Zzd0N3phbWFKZHNjU3FkQlRWYTRxVHlpVDhiNGtNbmI0czl2ZFQ5T3lsVll1aG5sR3JienBsTHhXMm1YUmg2QUNZ" +
                "K3JDczc2bDVLMkMvMFNFRGtBMTlraHlMdDYvd0l3R3pLdmFTRjZFeTk2dng0Z3M3VlRhTU1TU1BEc0ZuZWxkNUdmRHdKUXRO" +
                "eDZDQVNLNXVnZEt0b1k5KzNLTWRRdFNyS1JwN1dwRkEvc0ZTMmpGRWovQmRrbmRzOExIZnJXU1ovWG51aFBMQkx3VFc2V28z" +
                "M25YSHdFMlVqWG1iS3NhNzZmTHpRdGd6SVZDWnAyOFN0NTdHc012WkR6MGE2R1ZVeHBEcG1Hd3l1eVI8L3dzc2U6QmluYXJ5" +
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
                "cmVWYWx1ZT5tRVh1V0t2NDZXZFN0SVM1eHlYbDIvR0NVV2FoMnBIR3FQYk1FekdmKzhnUzNJdHYxOGpZbjRNZWRiZkhlcHFx" +
                "c2U4ZmwxZHhzNEtsOTJqWXk3OGpyRm44bHMvd3JyYlpvd0ptNkpmUlMxWGlpUXBMeWJBblk3K2VGdlhpWU5hbmJpRm9Vb3ln" +
                "b0h6R1B3dS9WMGZ6aDgyR3F4VHRMU1AybFRxNDBZdW1BWHNHUnZxNDd1UXkwdVZ4b3pZQStqMG9ZV1RnVmJUejkraFNZU3ZJ" +
                "bTk5cG9pb1hzbXU1MGl3UDJhL1BheHA4THloaWJtcUJNTEFFdDl3QVl6N3RNZmFIaWF0emdGVnE4QXR1c2xlTGVVY05ZNXhT" +
                "RW56TUNaY2J4bWRQVjEwZ3M4N2k2bnVzUFpzU2VSMmVGSnRXYUROMWg2RHp2L0dwRU5nNXRleHFNc0FjaEE9PTwvU2lnbmF0" +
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
                "RENDQXVDZ0F3SUJBZ0lVVlFzZFFtczdueU1WNVBoeW8yR093VUhwWEljd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUF3" +
                "OHkxN1U5c1NMdDNyMllwVXJhdHJhaklGcG5hc2pxMUkyK3VicGhZaEhsOWVMV1hmLzJ1Wlo0SHN0MHBIMXpGVkdxY2xad1Vq" +
                "ZkI5YjZQSWt2K3NtNm5rcXpGNWhFWTMzUUtZQ0EzeVZsUzNzK2pzTjEyeVlTMlFVTWZURUFUKzZUak4rK1dmMlBReDBZdldh" +
                "TCt5cW1pZGV5NkxjcnM5Rm0vTERjQmtmOEd2TVRRdGZUL0EreHUydVlKb3ZMYnVpMk1sbnVRWDBkTVdzL25STEgwd0hOUGd2" +
                "V2RxUWN4VUd1OFEzMVFuKzd4UUc4ZjJvV3RCNncvb3dlSHh2aUd0aGJ3Q21GeGNtQmF4K0NwaWRJc2xibTFjSTBibzN3ZW90" +
                "cUJOT1RBTXQyaHFDbDRVREtkaDZ0a3ZKdVhnMlk1MWcrSFVkK1BGQ2tuUFo5cWo3S0Ftc1FJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUS90bGVGeWE0SWREY1o0YkR4N0Ztd1JZV3o5" +
                "ekFmQmdOVkhTTUVHREFXZ0JUN3BsKzkzR2p1T1lpRlBobDFoRm1sTUlkaDNUQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFDR1huZ3FzclArV0ZEbGJFYkFhQmxLeDJaTTcrWklPTisyR0JyK2lObVE1bm9sdXRFZ1NybHU4QitaUC9Eb1Y3OTFS" +
                "TkVHMnRLTVhFVnpFMXcxL2RnaDBoUnNISVlmZ2xqcG5lNDFDVUlOcXdqaFRwUExMcEV1VFB4b3gyR0J5bW9xbmhCVFFkRXJ2" +
                "RXFMQW1VZVpWanZOL3d1NzRzUnczUkVYNERSTWcxUVJ4UG82VllFSnNTRXhaYzVqWXFuRWF0YzU0MmxsZFlhaTFzTmNhOGoz" +
                "WGxjZjAzUG9mUHU0S0RnY254V3dEa3EvS2RVNmJYZGpHZWxPc3ZWV2JIK3lVM3NQeGdXVGN0S29XN1FydnhidGl5QlNHdGI4" +
                "ckVIRTcrYzJscUtRaDhSWElvY3k0THBtcFVST2xCYStoLzhMUDJKRElYVWo3aDBMK0N3QU9qVTlBd2g8L3dzc2U6QmluYXJ5" +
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
                "LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5oenNwUVozZHVNdlNrS1J0Z0FVaXAy" +
                "NmNCMGloL2k1d1dmTTIveUdkQlBJPTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+CjwvU2lnbmVkSW5mbz4KICAgIDxT" +
                "aWduYXR1cmVWYWx1ZT5TY3ptcldlV1JuU3ZUMHRkTWUrMUhNU3U1WlBGNlVKNlZyVHI2cEFPd0RTbFVuaHdaaUVCOTJvL0s3" +
                "amV4UER1THZXL3g5cGJaQStXVGh2QWV5T3Nxa3JudUErdlFsTUxXajROSlppdVYvKyt5a0piZTZFeTkvTFRYTW9HbGhzV21r" +
                "dUZ4eFpST0FDanAvUHYycWUwZDlialE2OGdydHcrWkdsY3V5NHBMOGxRR3h2TVI5ckVVVWt2elVoRmdkaTNlM0pLM1RqVTkz" +
                "VU16Q2JXazlUalJvc0Z4bWJHanNLS1lrak5aUnoyMnA1b1NBZUhxWXp1T2JlZmJFV0NIeVlIeElDOXg3bXBMcWxpRVhjYzc1" +
                "T0hHZlFpa29CbUxvcWUwZ212V1AyVEY0Q0M2cm1iaXZUMDZDZHMvYXg5bXgwc0dtaE01amV1anNWZFJtdmhkR2dNVHc9PTwv" +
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
                "RENDQXVDZ0F3SUJBZ0lVSDI2YitNcWowaElYVktjYWFCS2I0UkNXMmVzd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFz" +
                "ZzVUZHVNSmdKWWo3bCt2YWhwVzlLbXdhdHZzMDB6NC9EaHN3aTl3NHVYSGcrLzA3cDh6QVdYK2dOZ3dBb2dINzZmTS9aT25l" +
                "Ymo5cXNhNEs4VHNoYlBlMTBQY20xb1ZJNTkxUWVrZVhmZmw1WGRrSXVXL3BNMDRRWkIxZWd5NmFEQTlLVXhWbVVQZC9LdUZt" +
                "T2JJTTgvaWdnVjNibVdnNjVnV256ZDBOTGRnM0thZHRLdHVHRlBHNFFoZGIzcFNXeTNiSGN0M29iQ0l6R1R0eFRkVEZXZUkv" +
                "MGpqQUFrZ3U1V25rZDVTMTVETW1YbzA1ZW5uWU5uVEI1NCszT0lOaUFLcnVCb3ZHU1FrdzUwZHhzeFBGSE02WW5KNEZuTTBL" +
                "c09mMHZReEN2VUpyK0xJTHlKelpnejhVQmllV3BzNTI5bDZ1OHl5OVZCVmNOUCs0MU80ZndJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUS81ck5HVktHajR2NUNLRXFHd0tkR1UrVHJ1" +
                "ekFmQmdOVkhTTUVHREFXZ0JUN3BsKzkzR2p1T1lpRlBobDFoRm1sTUlkaDNUQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFCbTNUcTFLdFFLTjJXTk02RDZ6K3FJc1pIc1p2d3NXOU5SSC9RYlo1dEpFQ3hqTTFpakdDVTNNVnltUVl2ZlByNU1r" +
                "eThCemZHQ2lseWtjRG5STnJJTzdISzc4Z2xQblRhOU9hMWFxRklIZ2I3QXBkOEtnYTBYdGlkT2pyUnovKzU1WVFDQjFLdHB4" +
                "bHYyZ2hveE50aVRGdkZsQUUydGwzeDROVUNYRGg5UFBHeW82L2xMdExxOHY5UFhGSjNHSGV4cUpLK1laRGpVS3R2b1E0ekda" +
                "QmpSWkZYOGYvZkpQOHRHY01aVU1UWFlrcFl5OWNhc3lxaW04REJSeS9kM3JxbG5yYjM4MWtsS1hpYk03U3pMQ3MweXdyekNq" +
                "NVAwSnhjajNVTFZSZTVvUGEwZExiUWEvNkw3Ni9RNVQ3RU13RFlIMkV6aDhxbnhZY3VLTmkvREV3SHY8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5lenN3cURCd1NvcFY1Z1ROZklqQ015REdYMHFRR0VONW9HcmNU" +
                "TlFsdTJmc2FnYVJjeFVNRStQQnR4V0dmNUdXTlAreXlPTWlmS3kxRFFIblR0NmtTVVBRQmVKSWI3SjlrZ2RtRnJ5cVhkTWxV" +
                "MjQxM2l3WnlyZzZLUi8rZHkzVzd2MkZCVGRrNU9VV090ZlJvUnFCTU5oSHZ5ME10V01PdFdlWXRWR0YzdEdqTm8zM2ZrZCs0" +
                "WHRwcTlVYjVCOGplQXZPWmFWNE1Ld0xJV0QzWnU3YnNha2VSQnVFWkE4NENXaWMycDNUZk5ETjQ0aTRWUjJSSWlCMlRVVlNo" +
                "OGdUWWZwaWxSdTFCNE1pYU15cDArbUVJd3k0T2RjcEU3cmhVa3JIM2x1QkNmSDF2RklMQjBibEE0dXdXbFQ0NWdyd1I1aFVE" +
                "Z01UaGt2MnhZcmprUVo4aWc9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "RENDQXVDZ0F3SUJBZ0lVYlpTL2t6L0V5WnR3K0VsTVFNWmI2VHZhcUZjd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFt" +
                "T3RWRnp0TmFxTnhYMUdDYWxCZ2RxaDdjTXhHL2VPRHFBaEFNMTh6dDAvMW1WTDVVZTNuOE90U1lNd21SVVgvdXlKeWtvbEpW" +
                "R1hOREJWU2Z4YjZ1MmhCUlpXdW4yMC9Vbk9OckhjOXY3ZUFZWEtDNWsyOXBXa2R1eC9hUkVuSDlUNUt1SXcyRFZmTEpGV01h" +
                "dmhCajNtZlFpMWNFMXFpVXlJZTJaV2E2KzFFbFM3NmQwV3phSjgyRm5tYkIwN012NTl0NjRmMzR3cDgxdk5YUXREZ1ZHTWli" +
                "ajZ1Mk80UGxrblM2Zmg3MS9XWDFHU1c3VGphcWp1aTVyejA2V0dvZ3d6cFNmUndnYnhlQkZzSlhsckUwR1p4c1ZqUTdlZmhU" +
                "SU1CNFdnQkNBQlk0YkhIOE90Q2JaMEd0WG9zRnQ3aHBOU1FJZmpHcnhtdjFHdGg1YmdSQlFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCVDU4VHpNaFJYbGkwOVJZNTFmdHptckFKRWJS" +
                "VEFmQmdOVkhTTUVHREFXZ0JUN3BsKzkzR2p1T1lpRlBobDFoRm1sTUlkaDNUQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFEQ1RoeXpySTFNZnZodlcyeGlOa0NkWFNONnE5YzVJVGZJTTh5RjQwTlRnQmtaNUlpTUI0Tkk1M3dmR1pKSzNJTkIw" +
                "eCtRaUJydXNmWXQ2RXU5VStaWWx5WUVYc1IrcFhsVXNRancyYWlVRGttUzVXZjJrbDR1SDdNcVgrR0xyU3VBYmpUK2FQdmhp" +
                "VFRaL25manZ5RllISTRQekg0UjZSRDNEUmhjazlNYTk2dmU1VFlVdi9qU2dodGpUazQyd3FzSDVHTVVPVVJyL05yaHNqZjMz" +
                "aWg0MnhLWHovVzFKVVNpSkVsN05aZlJwT2JCZlZtb0V4N1Jjc2xGeStpTEUyMXp3WHRFRkVjelNZZ2tZMUtQWlYzT3V3MEZD" +
                "WlVlMzc0Q1pwbS9CR3FvQXpFOWJEU3FxcHhOR2xoZzFWd2NBMVFwYnIycWdvcTNXa0Y2OW5EZEpHbVc8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5OczBIUWRkdmxkSmpnUWhjd3U3dCs1d254QktWS0J5ejBUWVBH" +
                "ekRLUldpNU5sNU5Ec1JJelQ1a0FvK2RlV0dmQ2JtTXpwMGRqMEg1MDBDdnhaUGwvSU5KWUFmdXFGZ1hZQWlUZ2piVDNZMU9B" +
                "eTVtbllZUGFKeXVZUldwbVV3YjVVMHhYT1p0bllMamZXdHZMc3RvQTRUOXhMUGVTY0Y1MlJ6SS90VUxLMkx4b0dQckZ4Vnhj" +
                "R0xGWHhVY3hhUEJJUlk5a3NPOGZwdXM2amZqNUo2YThIY1Z1ck1FbGxKd1VIRm54M2R5d1k5V2tPelVkeVdMcVlwakJXSGFJ" +
                "Tkp4azJPUUpTZFc3d1pPOURZQ3o5Y0RyQXJmbjBRNDB4UDhXZW8vWWZ3T1dDM0xGM0M4blI3aHFLU1ptNFVUYzhpeFpKZDFG" +
                "cEVPV2FscERMYXBBUElxZnc9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PFg1MDlEYXRhPjxYNTA5Q2VydGlmaWNhdGU+" +
                "TUlJRCtEQ0NBdUNnQXdJQkFnSVViWlMva3ovRXladHcrRWxNUU1aYjZUdmFxRmN3RFFZSktvWklodmNOQVFFTkJRQXdUVEVj" +
                "TUJvR0ExVUVBd3dUVkVWVFZDQkpMa05CSUZCMVlteHBZeUJEUVRFTE1Ba0dBMVVFQmhNQ1Exb3hJREFlQmdOVkJBb01GMU5a" +
                "VGxSRlZFbERTMWtnNG9DVElHcGxiaUIwWlhOME1CNFhEVEkyTURZd09ERTBNVGd3T1ZvWERUSTNNRFl3T0RFME1UZ3dPVm93" +
                "Z1lJeEt6QXBCZ05WQkFNTUlrNUZUMU5VVWtVZ0xTQndiR0Y1WjNKdmRXNWtJSEJ5YjNOMGNtVmthU0JGUlZReEN6QUpCZ05W" +
                "QkFZVEFrTmFNUzB3S3dZRFZRUUtEQ1JIWlc1bGNzT2hiRzdEclNCbWFXNWhic1NOYnNPdElNV1paV1JwZEdWc2MzUjJ3NjB4" +
                "RnpBVkJnTlZCR0VNRGs1VVVrTmFMVGN5TURnd01EUXpNSUlCSWpBTkJna3Foa2lHOXcwQkFRRUZBQU9DQVE4QU1JSUJDZ0tD" +
                "QVFFQW1PdFZGenROYXFOeFgxR0NhbEJnZHFoN2NNeEcvZU9EcUFoQU0xOHp0MC8xbVZMNVVlM244T3RTWU13bVJVWC91eUp5" +
                "a29sSlZHWE5EQlZTZnhiNnUyaEJSWld1bjIwL1VuT05ySGM5djdlQVlYS0M1azI5cFdrZHV4L2FSRW5IOVQ1S3VJdzJEVmZM" +
                "SkZXTWF2aEJqM21mUWkxY0UxcWlVeUllMlpXYTYrMUVsUzc2ZDBXemFKODJGbm1iQjA3TXY1OXQ2NGYzNHdwODF2TlhRdERn" +
                "VkdNaWJqNnUyTzRQbGtuUzZmaDcxL1dYMUdTVzdUamFxanVpNXJ6MDZXR29nd3pwU2ZSd2dieGVCRnNKWGxyRTBHWnhzVmpR" +
                "N2VmaFRJTUI0V2dCQ0FCWTRiSEg4T3RDYlowR3RYb3NGdDdocE5TUUlmakdyeG12MUd0aDViZ1JCUUlEQVFBQm80R1pNSUdX" +
                "TUE0R0ExVWREd0VCL3dRRUF3SUY0REFKQmdOVkhSTUVBakFBTUIwR0ExVWREZ1FXQkJUNThUek1oUlhsaTA5Ulk1MWZ0em1y" +
                "QUpFYlJUQWZCZ05WSFNNRUdEQVdnQlQ3cGwrOTNHanVPWWlGUGhsMWhGbWxNSWRoM1RBZEJnTlZIU1VFRmpBVUJnZ3JCZ0VG" +
                "QlFjREJBWUlLd1lCQlFVSEF3SXdHZ1lEVlIwZ0JCTXdFVEFQQmcwckJnRUVBWUc0U0FvQlJ3RUJNQTBHQ1NxR1NJYjNEUUVC" +
                "RFFVQUE0SUJBUURDVGh5enJJMU1mdmh2VzJ4aU5rQ2RYU042cTljNUlUZklNOHlGNDBOVGdCa1o1SWlNQjROSTUzd2ZHWkpL" +
                "M0lOQjB4K1FpQnJ1c2ZZdDZFdTlVK1pZbHlZRVhzUitwWGxVc1FqdzJhaVVEa21TNVdmMmtsNHVIN01xWCtHTHJTdUFialQr" +
                "YVB2aGlUVFovbmZqdnlGWUhJNFB6SDRSNlJEM0RSaGNrOU1hOTZ2ZTVUWVV2L2pTZ2h0alRrNDJ3cXNINUdNVU9VUnIvTnJo" +
                "c2pmMzNpaDQyeEtYei9XMUpVU2lKRWw3TlpmUnBPYkJmVm1vRXg3UmNzbEZ5K2lMRTIxendYdEVGRWN6U1lna1kxS1BaVjNP" +
                "dXcwRkNaVWUzNzRDWnBtL0JHcW9BekU5YkRTcXFweE5HbGhnMVZ3Y0ExUXBicjJxZ29xM1drRjY5bkRkSkdtVzwvWDUwOUNl" +
                "cnRpZmljYXRlPjwvWDUwOURhdGE+PC9LZXlJbmZvPjwvU2lnbmF0dXJlPjwvd3NzZTpTZWN1cml0eT48L3NvYXBlbnY6SGVh" +
                "ZGVyPjxzb2FwZW52OkJvZHkgd3N1OklkPSJCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJjLTk4NmE2MmJjZGVmYiI+PGVl" +
                "dDpPZHBvdmVkPjxlZXQ6SGxhdmlja2EgdXVpZF96cHJhdnk9IjMzYTRkZTE5LTAyODktNDczNC1hMzhkLWFhOGZjNjk4Y2Nl" +
                "NSIgZGF0X3ByaWo9IjIwMjYtMTItMTZUMTU6MTg6MDkrMDE6MDAiLz48ZWV0OlBvdHZyemVuaSBwb2s9ImMwNTE3OGI3LTYw" +
                "MzktNDg5ZS1hZDVmLTk4NmE2MmJjMWI5MS1mZiIgdGVzdD0idHJ1ZSIvPjwvZWV0Ok9kcG92ZWQ+PC9zb2FwZW52OkJvZHk+" +
                "PC9zb2FwZW52OkVudmVsb3BlPg==",
        ),
        Vektor(
            nazev = "synt_druha_kotva_stejne_jmeno",
            popis = "vydavatel = třetí testovací kotva se jménem první, jiný klíč a SKI",
            kotvy = "TEST",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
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
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQr" +
                "RENDQXVDZ0F3SUJBZ0lVSWozb2tiYy9YTGRpZFE5Qzd0QjdFdXlIK1JNd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFs" +
                "KzNGRy9tREtoRGUzQTRUOFR3anZmV09oejlSeFdRaDFPNThOVnloZ2pHRUZKaUNkQWtrL2tDdWdpaWEvTFpHM0paZ3Q1KzZG" +
                "ZmxNYTBiUTdjeW9tUDUybUhTTmhKR245c0hQQU9LYkxwVlVSL2lWK2llQ1N6MHNvWFlsNVV3bk9wRXBRWUx1Z3hkM3dMZlky" +
                "OStOV2JPc1pRSkVBaGRJUzgxTGdQQVVzSGZteVBJdTN2QXhGakNlQUgva2lpYUlaWmREYnBHMFY1WU95NXZuQlZWREVBNFA0" +
                "WUoydk9tOU1BTnNOZ2VtNzV3MHVybzMyM0JQbjdTWmhFQUU5RVFuM002bmVlOUpObENlU0xOclozQTRDbk0rNUMwcjJBWVNV" +
                "T2ZSWTdqMXhUeE9pQm9RMGdOV0xIZ0JORHA4SjhENE1WYmp4R2IvckM5TkNNdzAzMk9CWHdJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUXc0bVRYaGN1TXBXSU1sYWlaNnR2VnhaM3VW" +
                "REFmQmdOVkhTTUVHREFXZ0JSTkF0UEtmY3dRME1CcE9CaTJDbGVLdGwybmNEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFDWG1Zc25hZ0tSdDdZR0JYYWpLVEI0cHpFRFV2TVZzT1pqWW9tU2E0U0U4dGVmekF0WG9kS3ZEVldjdnhXOHBWUkNF" +
                "OEUyV1hlc2lkNjVOUGJCMW1zaHppckVwU1VtOFlJUVhRNkJ5WmVWVHlGV2xpbHRSdTlqakx6ZSsxU1lUdnBUS3pZR04zcGE3" +
                "eU00VXhLRHFvN1hVck5rRE5QdXRRU0FSSHhXd2tnN3VsTjBLZ1RacE5Fa1did2huTnFGc3p5Q2ZObVNxU29WR3I2RGhQR3NN" +
                "bUthT2VDT213bkhJaTA2a3N1Si9iRFhnVmFXZFBkaXBvMVoxQUs1UW1yeTIwYlJ3UENkRmU5TjNOQzRFamdlY3ZPVW5PRHVJ" +
                "bEdIcmJ1L1lnMEQxQUZlNkRxUjRCTTFhUjFNWjVTekhuaDVuYjFiblFsUm93aEpsNXFaMVJpLzhvTnk8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5Dakt3eEREVDJWcUppaFNuVFBHVVFIamNSQWRqRnlWM2p2ajZR" +
                "YVpMTFJqTC9FVk1hVmlhQWdyT3h4VG56cVFRNEQycEtpRGJyYnZSa2xXMjJJN2NiajYvclFzNzBTZ3laOHBicGxoOWRENHM0" +
                "UEVvZmd3a3JPbFRRZHUwZExKSy9jd2Z1ejczNWtpRTVtekdjaU9NdFljMUZLbWY0RFFkdmN6S3ZRVlhCSzAvblF0bW1sdTN1" +
                "NUh1Q0xMQ0VJdWZEQjdLZ0NwSFh3N1NoNmNlamFocTkxZXpva0hETnVNZDJTSHNTUE00RW50Qkl5RnNaK2Uxa2ZsVkovb3Jj" +
                "OFMzbFVDK0Nac2dVUGZNZEg3WEt5UWYvN3NYRXJadjJleWdRMkppakluM3hXT05TTDVWZzUyNHJQQ1k5ckM2bVVST01vQi9l" +
                "UlVVTTZOSjdGVHlLY0lVWUE9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
            nazev = "synt_kotva_do_rovno",
            popis = "kotva notAfter = dat_prij (mez včetně)",
            kotvy = "TEST",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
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
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUVB" +
                "RENDQXVpZ0F3SUJBZ0lVZGxvam93dTRLVHptWEVZc2RIYzJDSW1WVWQwd0RRWUpLb1pJaHZjTkFRRU5CUUF3VlRFa01DSUdB" +
                "MVVFQXd3YlZFVlRWQ0JEUVNCdWIzUkJablJsY2lBOUlHUmhkRjl3Y21scU1Rc3dDUVlEVlFRR0V3SkRXakVnTUI0R0ExVUVD" +
                "Z3dYVTFsT1ZFVlVTVU5MV1NEaWdKTWdhbVZ1SUhSbGMzUXdIaGNOTWpZd05qQTRNVFF4T0RBNVdoY05NamN3TmpBNE1UUXhP" +
                "REE1V2pDQmdqRXJNQ2tHQTFVRUF3d2lUa1ZQVTFSU1JTQXRJSEJzWVhsbmNtOTFibVFnY0hKdmMzUnlaV1JwSUVWRlZERUxN" +
                "QWtHQTFVRUJoTUNRMW94TFRBckJnTlZCQW9NSkVkbGJtVnl3NkZzYnNPdElHWnBibUZ1eEkxdXc2MGd4WmxsWkdsMFpXeHpk" +
                "SGJEclRFWE1CVUdBMVVFWVF3T1RsUlNRMW90TnpJd09EQXdORE13Z2dFaU1BMEdDU3FHU0liM0RRRUJBUVVBQTRJQkR3QXdn" +
                "Z0VLQW9JQkFRQ2VQbjNSWUc0WXZ6ajErYlprU3JJRnBQYThGdWVqSWc2L0RiT0ZibG1oOWplU3lLQllSOXIrOGdabjgyYU1y" +
                "TlJCMUR5ZVhTUGJTSUYwajVBS2dxZ3MraGpYZzRzVDAvQzZnRWRNd0RkazJkTGFFY0ZNdmhvTlpBa1ZkWTZ3dm51TjhORXRp" +
                "eHRWZ1lzSUpqZEU1S0xYeTZJcUE3T28wWWo5WnE2RFJTeUhrKzhuZDdtZWFNbVo1SnpXRUdNVzdQMExWWnR1NlI0RExWaVBR" +
                "WXlmdzU3aWVyYUR2TlltQlcyNEtkSkVXUXV3UjU2NXVndXJ5U2FIdVNaTHoyUkdmNWllY1ZpRnFud1BEMUxZaVY2YkxGUERi" +
                "RE95aENGTUs0MHBHaWRudmErUzljWC85YUFZeU0ydnVxMjZYaVNpZDJkVUd6SU9jV21yOVBDSUJObkFINFNoQWdNQkFBR2pn" +
                "Wmt3Z1pZd0RnWURWUjBQQVFIL0JBUURBZ1hnTUFrR0ExVWRFd1FDTUFBd0hRWURWUjBPQkJZRUZGamt6RmlhRDd2U09jU2Na" +
                "ZzJLSlVwL0NpTldNQjhHQTFVZEl3UVlNQmFBRkV3UmlDSyswQ21vZHhqTTQ1NWtHekJJNEU0eE1CMEdBMVVkSlFRV01CUUdD" +
                "Q3NHQVFVRkJ3TUVCZ2dyQmdFRkJRY0RBakFhQmdOVkhTQUVFekFSTUE4R0RTc0dBUVFCZ2JoSUNnRkhBUUV3RFFZSktvWklo" +
                "dmNOQVFFTkJRQURnZ0VCQUNRdXZpMUFuWU1hT09LM2ZSRjZvVUdSQ1FRcFd3eVNRQlJoQVZGVmpMREtVb1hYRkRYS0FTSHFG" +
                "dm42MG13TUIvSTJJUEJLZmlPTU9qNlJjQVV0Syt2S2dsYkhlZGJVVDJXMnR4cmh4Yk0xRUhhWmN4RWFCVk1rTWZselNpZTc4" +
                "Vk1JYitzaU9BbG5FWG4yVnkvSVkyb0dYblJyOFhqUytqTmxPeGRqNkFmM3hrWmw1YWFwUlhJOWc0aDB1VVR0bkZFTjAxTEwx" +
                "N2kyTnUzZVlBWDVrOG5DTWpzNjVQTW9VRDVrT2YwdENlNENmOGd0NUJjblFzZk1GWWNKZmtxV0w0c0d6Ym02NWYvanhaNjIw" +
                "UnZGVGt3QVhSYmovSm1zY0poY2pKZitpMzlLQ3Z0WFo4VUNjYTVqV21oUG1aSENjdlMvZnovZTFtTEdmNTB6S0UveEUwRT08" +
                "L3dzc2U6QmluYXJ5U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3ht" +
                "bGRzaWcjIj4KPFNpZ25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3Lncz" +
                "Lm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53" +
                "My5vcmcvMjAwMS8wNC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2Ri" +
                "OS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3Jp" +
                "dGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxE" +
                "aWdlc3RNZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxE" +
                "aWdlc3RWYWx1ZT5aTW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAg" +
                "PC9SZWZlcmVuY2U+CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5tRzF6NEFGREdwU0VPdkwvbGJIWVMySURw" +
                "ZUErQnZKcEQ1TkZndm5yMXVYemNnWXlzUmlyYll6YWhYSkhIeTdKOXIxcGxDTTdSbDNvRnlvWHhDd0ZIZ05rdXVURUkvUzZ4" +
                "dStEUzNSSmFoYWNlNjloWW5aQlJYR3NQcDhzSDVFUE5yZVpwN3JrVktTQmdhRGpMU0kxSForY1lUOCtwc2E5a25nUmVMb0Z4" +
                "TmpHZDhjall4ZDVqaTFnNjlINzNybHVPbWhudlc4RVZYVktpOVoySk4yZmo4SGF0RGZVRmlLbXRhS3pOejdDb2dCK3RGTE9s" +
                "bHlCSE5FZE4yUWUyRzg5SVVROGFJNHdKenk1TGQzb1lPT3gzc2xlZFNQaTJ3WWVEUHg5WWNtQnhrMzhHMG1jMHUvUDdCOUVI" +
                "elFmZGxoTXVkR0FSQURZR3F6VXZwSmNDMnYrV1E9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlU" +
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
            nazev = "synt_kotva_do_minus",
            popis = "kotva notAfter = dat_prij − 1 s",
            kotvy = "TEST",
            pg = "NEOVEREN_PLATNOST",
            produkce = "NEOVEREN_PLATNOST",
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
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUVC" +
                "akNDQXU2Z0F3SUJBZ0lVVFhvdjcyMzdOYWovWnpFSzBXV2tIdXVsYVZrd0RRWUpLb1pJaHZjTkFRRU5CUUF3V3pFcU1DZ0dB" +
                "MVVFQXd3aFZFVlRWQ0JEUVNCdWIzUkJablJsY2lBOUlHUmhkRjl3Y21scUlDMGdNU0J6TVFzd0NRWURWUVFHRXdKRFdqRWdN" +
                "QjRHQTFVRUNnd1hVMWxPVkVWVVNVTkxXU0RpZ0pNZ2FtVnVJSFJsYzNRd0hoY05Nall3TmpBNE1UUXhPREE1V2hjTk1qY3dO" +
                "akE0TVRReE9EQTVXakNCZ2pFck1Da0dBMVVFQXd3aVRrVlBVMVJTUlNBdElIQnNZWGxuY205MWJtUWdjSEp2YzNSeVpXUnBJ" +
                "RVZGVkRFTE1Ba0dBMVVFQmhNQ1Exb3hMVEFyQmdOVkJBb01KRWRsYm1WeXc2RnNic090SUdacGJtRnV4STF1dzYwZ3habGxa" +
                "R2wwWld4emRIYkRyVEVYTUJVR0ExVUVZUXdPVGxSU1Exb3ROekl3T0RBd05ETXdnZ0VpTUEwR0NTcUdTSWIzRFFFQkFRVUFB" +
                "NElCRHdBd2dnRUtBb0lCQVFDZG9wejVLWEtGYis0UDdEdEU0MmJkNU1kVnQ1K0dVd2VTQUJaeFFXYXVUbWw4TGVXREtGWTV4" +
                "TzhDTkF6emJ3RlNVbEExUDh3SXNUaFRjYkY5MDI2OGozeGh0U2VtLzhsZGFMb3RkV0hCWC9mUWM5QjM3OXQ2NXIranV3TW1N" +
                "YmdlTDFyNVIwdWZSRUVhbzRSZkJpN3I5NWRzRHM3bjlRYkVXaUlGeGhkbVk0c202c1NHNnVvZUJtNmFrTVpZd3hQd2xBakhq" +
                "cmhaWEg2OE5yLzhCdlRaYnB3b0l4TGp4NlI2SGd6dmNoR3gvYlJNMmk1TjQyYlpBdmtXMUgrZHZ1dm5yMmNhWEkyTHBHOGda" +
                "aWtJUHdqb205Ym9xQjJZL25HOHlxNFdnT0RRdGw4VUlocFJmNm9hSnF2bGZ3OW9aeVhLNUZra1ptWTd6by9LRWc0SytuWUpB" +
                "Z01CQUFHamdaa3dnWll3RGdZRFZSMFBBUUgvQkFRREFnWGdNQWtHQTFVZEV3UUNNQUF3SFFZRFZSME9CQllFRkxoaW43V1pw" +
                "aEFpeHo0N284ZUVxVGY5QmVvNE1COEdBMVVkSXdRWU1CYUFGRnBuNzErU0hBOG9HQnZKbU8vTW5PR1hzYW82TUIwR0ExVWRK" +
                "UVFXTUJRR0NDc0dBUVVGQndNRUJnZ3JCZ0VGQlFjREFqQWFCZ05WSFNBRUV6QVJNQThHRFNzR0FRUUJnYmhJQ2dGSEFRRXdE" +
                "UVlKS29aSWh2Y05BUUVOQlFBRGdnRUJBQTJzczg4SUpuUTQ1Y2pDbjdzZStmT0dYSFVoMHE0dy9WdGpOOFJlRk5aM2ErK3NM" +
                "WTQ1T2oxR0dGd3pNdUxhdHpQeG4xd2ltNGNReW0zd1JFcVJYVzJ0R3ZSV3ZuOG40TnBMUXVwT3ZJZTlqRjZ5aWJhSkVVMWdp" +
                "b2QzamlTbnFxZGNzTTVpVUR0TDRWUnRtMkhwcXRqYXloQkk4NnM5bnZ5SnkxS0tqOU4wbTVUSzNxd1ZuOHdIR01VUTMyT3Yx" +
                "VHV3NTFQcW9wQnJkV1E0bG9QZjFFYnhLVGFnYmt0TjhYRkpUZ0FpcTVlOWlpakVIR3dRUG5UTk94dXJwYUJsZTY0aFd2em0x" +
                "UDl1Y2w0NVVxK1hoNy9NZGZOKzJ4alU1Z0IvVDc3UkltNkR3dWt3WFpiOEZzZXRKdFYwdUZSK2lYclBGRlNmQW9uOFlsOUpz" +
                "UjhKNWtvPTwvd3NzZTpCaW5hcnlTZWN1cml0eVRva2VuPjxTaWduYXR1cmUgeG1sbnM9Imh0dHA6Ly93d3cudzMub3JnLzIw" +
                "MDAvMDkveG1sZHNpZyMiPgo8U2lnbmVkSW5mbz4KICA8Q2Fub25pY2FsaXphdGlvbk1ldGhvZCBBbGdvcml0aG09Imh0dHA6" +
                "Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1cmVNZXRob2QgQWxnb3JpdGhtPSJodHRw" +
                "Oi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+CiAgPFJlZmVyZW5jZSBVUkk9IiNCb2R5" +
                "LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJjLTk4NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAgICAgPFRyYW5zZm9y" +
                "bSBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAgPC9UcmFuc2Zvcm1z" +
                "PgogICAgPERpZ2VzdE1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZW5jI3NoYTI1NiIv" +
                "PgogICAgPERpZ2VzdFZhbHVlPlpNb051bTRQQXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZaXc9PC9EaWdlc3RW" +
                "YWx1ZT4KICA8L1JlZmVyZW5jZT4KPC9TaWduZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPmFucmJQRDNPajF4amt5ZzJJ" +
                "azhNWmNIRWVMRllaQnRIaHdKZ1p4d2pCa2RzTFBJemZHcTAzY0hORUxweUN1dnJ1bGpvbTdiTGpQNWF3S3lYMkJENnRjc1Ju" +
                "d1VnRWhEY0JVbnpHZkZuTXFsTTJmS2F5WHlvdlZ3LzFVNzdoYzZYbW1ZdFQyRHZ2TDdQazJpS1FUSUp0enNhMUlVMlUyNWUw" +
                "R3lkU1VhcGlNY3E2bnphc3ovZStRMW5QMEZtcmYwZUY0OUpHTWZWaHRITFFqT3A3REFGY2tjb1dqMk5FNHliOFFiTkNDS1lq" +
                "OUhYYW90akQzTy9CaGM1eXhXQlRrT1NIVXl0K1cybG5RWHlxOGJPdW1sdFNLejJhVnpLeE1JLzVlanlXQUZEVXRWNkF6THpI" +
                "K3FEcjBjRU5mL1Nxd3YwSzQzUVVWbzhzOXBLdmR2YlVxWUtpdz09PC9TaWduYXR1cmVWYWx1ZT48S2V5SW5mbz48d3NzZTpT" +
                "ZWN1cml0eVRva2VuUmVmZXJlbmNlIHhtbG5zPSIiPjx3c3NlOlJlZmVyZW5jZSBVUkk9IiNTZWN1cml0eVRva2VuLTIzOGU0" +
                "Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3ZCIgVmFsdWVUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93" +
                "c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3NzLXg1MDktdG9rZW4tcHJvZmlsZS0xLjAjWDUwOXYzIi8+PC93c3NlOlNlY3Vy" +
                "aXR5VG9rZW5SZWZlcmVuY2U+PC9LZXlJbmZvPjwvU2lnbmF0dXJlPjwvd3NzZTpTZWN1cml0eT48L3NvYXBlbnY6SGVhZGVy" +
                "Pjxzb2FwZW52OkJvZHkgd3N1OklkPSJCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJjLTk4NmE2MmJjZGVmYiI+PGVldDpP" +
                "ZHBvdmVkPjxlZXQ6SGxhdmlja2EgdXVpZF96cHJhdnk9IjMzYTRkZTE5LTAyODktNDczNC1hMzhkLWFhOGZjNjk4Y2NlNSIg" +
                "ZGF0X3ByaWo9IjIwMjYtMTItMTZUMTU6MTg6MDkrMDE6MDAiLz48ZWV0OlBvdHZyemVuaSBwb2s9ImMwNTE3OGI3LTYwMzkt" +
                "NDg5ZS1hZDVmLTk4NmE2MmJjMWI5MS1mZiIgdGVzdD0idHJ1ZSIvPjwvZWV0Ok9kcG92ZWQ+PC9zb2FwZW52OkJvZHk+PC9z" +
                "b2FwZW52OkVudmVsb3BlPg==",
        ),
        Vektor(
            nazev = "synt_kotva_od_rovno",
            popis = "kotva notBefore = dat_prij (mez včetně)",
            kotvy = "TEST",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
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
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUVB" +
                "VENDQXVtZ0F3SUJBZ0lVT2FBbjBSdXF0c3RVdUpmVWY2bTJvTCtsWTNjd0RRWUpLb1pJaHZjTkFRRU5CUUF3VmpFbE1DTUdB" +
                "MVVFQXd3Y1ZFVlRWQ0JEUVNCdWIzUkNaV1p2Y21VZ1BTQmtZWFJmY0hKcGFqRUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZC" +
                "QW9NRjFOWlRsUkZWRWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBN" +
                "VGd3T1Zvd2dZSXhLekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhD" +
                "ekFKQmdOVkJBWVRBa05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNj" +
                "M1IydzYweEZ6QVZCZ05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFN" +
                "SUlCQ2dLQ0FRRUFzUEVDK3dPYjVpV0d2WGVta040NkJPZUo2cGhyc2VkZTNuNTAzL3VIZnIxZnpqY216Y1ZucW44b1l1QkNF" +
                "TG9FTHhEL1pyWXhYVUhLN0JTeEIwZ2dyK2hST3V1VTdXZUV6aWh5NUdCcVUvMGxJSUJJTUVUT2grVFo0eXp2c2JPaTEyd2pT" +
                "YTNUL1lFd2xWZFdBTmQzZ04zVWQxR3hRNUE2ejZtN3IwVHRyYzFtcnJlMDJKdDJWcXlBQTIrVTBtQkFrOFAzNnZOL2VndHlD" +
                "bExVbStpM1lQaVErOFo2akRPUmpXOWZaejNqTUNiSzJTRG9ScTZiUVYreW1nV2dMcFlHQk1aN2JyOWczN2doSy9mZXlpQktC" +
                "L2hMaExBM25xNWRtb3p2WE5UaVFpZkJQME1lMllyeUZTdTVZeE5zSVFiVWdraHVpd2tsdzhQSXliTld0WFFERVFJREFRQUJv" +
                "NEdaTUlHV01BNEdBMVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUVZqYTQrT2QrWkJKeVRm" +
                "c3VKSUdKeTZreWpoakFmQmdOVkhTTUVHREFXZ0JUeVRjVmVBbW5lM2g0VWxOSGJlRE1CUnlEenN6QWRCZ05WSFNVRUZqQVVC" +
                "Z2dyQmdFRkJRY0RCQVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdT" +
                "SWIzRFFFQkRRVUFBNElCQVFERTlHa3JhNXJ6ZWRJMmdUTUVVdDZLNElaS0M4SjlhQkVrRVFlWncvZmNqRmIxMlBWMnpxWXpa" +
                "aWgwb043YjNzUlY4M2NUZjVOdlBGelg3RXNXZ05UTkFCMGh1WmhKRVJET2NrTzRPenhxcDZYYTRySEZmeGczekVXcWNZMEFR" +
                "ZkxJWlhDZHpSbXdINzdYdnVQTUtEQzFyRExsbUcwREFkTmZQK05MMitCRzJmREpsOFFnZENxU05tY2NadVFjSXF2T2taQkpM" +
                "TzlBU1Q1V0RZbk1LeGN1cG4zTHcvVXFyZzVyWlNsSnhjTTZSdjIzY3pXaG0wMnh0Y3ZyZ0hDMGdZUTBuVFZuTWxEYXdxS1NB" +
                "d3VyYkJjUUZTUkhqalRDdmZ6Qi9lYTJzZVN4TGVDeWVEa1NuWUx1YmtscndQQ3Jpamlnem43aDNLcWlvVysyWVBRN0NvaU08" +
                "L3dzc2U6QmluYXJ5U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3ht" +
                "bGRzaWcjIj4KPFNpZ25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3Lncz" +
                "Lm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53" +
                "My5vcmcvMjAwMS8wNC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2Ri" +
                "OS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3Jp" +
                "dGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxE" +
                "aWdlc3RNZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxE" +
                "aWdlc3RWYWx1ZT5aTW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAg" +
                "PC9SZWZlcmVuY2U+CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5iRW53YlNLaXVuM2w1YmcvNHRqb1laWUUy" +
                "cFlZVklnNzZEV29mVVNGSVY1TkJjNHNVZkxNeWtQakNsNlczQUs2NWczckVWc2pqY2pkbjVoblRpbWdIS05wK3N5Yis4K2pk" +
                "WnB2N3ZGK0tKZXkycGtFWVR5V1p6YlNrUlVsZE9VajlNYjE2RnF4SnBmY0czSk1JRExHYzdSbm0xZlZXTVdoc2Z5c21JSHZ1" +
                "MTZ4blFEc3FxZDBMKzZib25BQVRXOHVYTy9CWUp4alI0WTFEM0QydDBuWlR4ZCtncmZaM2hMSWtZU2FMeFVDRmY5d3lQc1lW" +
                "dGptZGdIeE1Db3Y2QmpCVnMrNFFaMXNyTnlPc0NzdUNTVFUyT25hQ0NabSszbHlWUnZPZDhueVRncHM5QUpTZ2hkejA5WlUx" +
                "UkpLWmp2M2FYNEJ0Tko0ejRpVkZQam1MaS9vTUE9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlU" +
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
            nazev = "synt_kotva_od_plus",
            popis = "kotva notBefore = dat_prij + 1 s",
            kotvy = "TEST",
            pg = "NEOVEREN_PLATNOST",
            produkce = "NEOVEREN_PLATNOST",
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
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUVC" +
                "ekNDQXUrZ0F3SUJBZ0lVZTYxN2NPd3B4bllxR2x4TDZ0ZEs1aEVNcVp3d0RRWUpLb1pJaHZjTkFRRU5CUUF3WERFck1Da0dB" +
                "MVVFQXd3aVZFVlRWQ0JEUVNCdWIzUkNaV1p2Y21VZ1BTQmtZWFJmY0hKcGFpQXJJREVnY3pFTE1Ba0dBMVVFQmhNQ1Exb3hJ" +
                "REFlQmdOVkJBb01GMU5aVGxSRlZFbERTMWtnNG9DVElHcGxiaUIwWlhOME1CNFhEVEkyTURZd09ERTBNVGd3T1ZvWERUSTNN" +
                "RFl3T0RFME1UZ3dPVm93Z1lJeEt6QXBCZ05WQkFNTUlrNUZUMU5VVWtVZ0xTQndiR0Y1WjNKdmRXNWtJSEJ5YjNOMGNtVmth" +
                "U0JGUlZReEN6QUpCZ05WQkFZVEFrTmFNUzB3S3dZRFZRUUtEQ1JIWlc1bGNzT2hiRzdEclNCbWFXNWhic1NOYnNPdElNV1pa" +
                "V1JwZEdWc2MzUjJ3NjB4RnpBVkJnTlZCR0VNRGs1VVVrTmFMVGN5TURnd01EUXpNSUlCSWpBTkJna3Foa2lHOXcwQkFRRUZB" +
                "QU9DQVE4QU1JSUJDZ0tDQVFFQTAraHhkV0tHRWFBR2c3aGtSUHc1TWZIcXF5Smk3QzFsTHcva0xGdXFLYWdMaFBUWjJwOEhP" +
                "TDhZeVN5T0t2elMzTkFoNGF6L1dJcTUwZGxadzhhcG9LbEdEMFhybVhEWEFtVlhIa1VTdW44TFdtVjhBZTVSUW9kZzFvQlRC" +
                "eW5HNnQrMFN6cnlaL0V2WlVwMjIrb0NQSTk5dGpIdG0xL0FXZFFNV3QzM1d6d3pCcHpRalJrYVhLNVluRXYzS2RVcFJGVTho" +
                "ZS9PS01ORkt4eWdXaVk3Y2E4THBtbWllenh1U0h4VkMyZnh2WDVLK2MwcHhZeG83bm9EcHI3ZnBhbFJ0c05FaDJpbjBIcGhK" +
                "Zk1NbVZKcStrRUZObkM1ckgxVmRRSnFvT29mNWwxTDVnR3JPS1pjVWRzaVRsbTRHd0RVK21nY0szNDRCSEY5K0YyK0hsL1Z6" +
                "UUlEQVFBQm80R1pNSUdXTUE0R0ExVWREd0VCL3dRRUF3SUY0REFKQmdOVkhSTUVBakFBTUIwR0ExVWREZ1FXQkJRRnBLV1R5" +
                "YkpQdHpJU1pXQnFQelFhQUNjU1BUQWZCZ05WSFNNRUdEQVdnQlNwK1N2bW5ZQ1dGVExVSk1La09ybTdQdTdYaURBZEJnTlZI" +
                "U1VFRmpBVUJnZ3JCZ0VGQlFjREJBWUlLd1lCQlFVSEF3SXdHZ1lEVlIwZ0JCTXdFVEFQQmcwckJnRUVBWUc0U0FvQlJ3RUJN" +
                "QTBHQ1NxR1NJYjNEUUVCRFFVQUE0SUJBUUJCSzlybHFUMzMrZVhhSWt2SGQxazJWN2tRQXpJRExjaWxuNVZQNENsV0N4Qml2" +
                "QzZubkxLKzVUUC9SYTlVdS80K01IaXdRWlZ0UUtCUkxsc3RHam8wRS9iWitEUEdsT3NSNEtnRW02d1Z4UXdjMnBqNkp3OGpz" +
                "bUhjOHdETnVZT1JGK0M5Q2FLQ29nZEp3TWw1RjFtRGc0YTQyT3lpSVlWeVRPR3RwNFN4a3hHTjYvdkhGT1dFZE5uSzNkQXVk" +
                "M3pVUEtJTHZ0Z3Y3VDVVd0ZkVy9qSndBT0FnUlY1WXJmT2RUQUw5akNUcEpzOXlFbjc5Z1RGZE1nZjlxL1pQMnE1SWRpTENU" +
                "UU5UUGUrdzlwdDJmanA5MEdTbVVYWUdteDZ5dDVUS000cmJpUWpJb1VvYXBxaDNLVFJpNVlXbzdSZ0VQbkVVcDVEY1ROSldi" +
                "c1hnQ0laODwvd3NzZTpCaW5hcnlTZWN1cml0eVRva2VuPjxTaWduYXR1cmUgeG1sbnM9Imh0dHA6Ly93d3cudzMub3JnLzIw" +
                "MDAvMDkveG1sZHNpZyMiPgo8U2lnbmVkSW5mbz4KICA8Q2Fub25pY2FsaXphdGlvbk1ldGhvZCBBbGdvcml0aG09Imh0dHA6" +
                "Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1cmVNZXRob2QgQWxnb3JpdGhtPSJodHRw" +
                "Oi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+CiAgPFJlZmVyZW5jZSBVUkk9IiNCb2R5" +
                "LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJjLTk4NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAgICAgPFRyYW5zZm9y" +
                "bSBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAgPC9UcmFuc2Zvcm1z" +
                "PgogICAgPERpZ2VzdE1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZW5jI3NoYTI1NiIv" +
                "PgogICAgPERpZ2VzdFZhbHVlPlpNb051bTRQQXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZaXc9PC9EaWdlc3RW" +
                "YWx1ZT4KICA8L1JlZmVyZW5jZT4KPC9TaWduZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPkNrZEs3WGR4Z3owMzZpMlJo" +
                "UGFFOTBGNk1ZazJncnI2TFZ5akpiTnA5bU10bW82ZmlCNjlOUmoxT0d4L1RoUlFBY1dLVitzWlJudm1rUWs2VEJyWjM5Mmh6" +
                "K2pxcGdWYkZrK0g1ZGJ5dmE2b2xJQ2NpcXZ3bE5kZ3RXcWt6bnJ4Qk92djRSTVFWUHJ3bWxpQm5Kc1B4UFhxT0p3dGNEK2RD" +
                "ZEE2YWg3cU45VlUrSkZacmxCWkFUTWJIZkJvbitMWWlJZExFWFJ6OC9CQ2RoSWdmZm9HMExFLzJEZTVuUnUveEFGWDhaRldE" +
                "TnN3a1lIcEtKS2pFVWV2a3FFK0VoU0ViUmJXYjBDRnF0N2k5blpTaGJ0ZnNJeDd6WE1oZkM3Wkc1Wk44bFdIMUQ5TVQ0RDdD" +
                "T1V4UitNQUQ2K0dndm44ZVdZQWxia1lEdWJ1TnFNT3M4TUdaQT09PC9TaWduYXR1cmVWYWx1ZT48S2V5SW5mbz48d3NzZTpT" +
                "ZWN1cml0eVRva2VuUmVmZXJlbmNlIHhtbG5zPSIiPjx3c3NlOlJlZmVyZW5jZSBVUkk9IiNTZWN1cml0eVRva2VuLTIzOGU0" +
                "Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3ZCIgVmFsdWVUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93" +
                "c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3NzLXg1MDktdG9rZW4tcHJvZmlsZS0xLjAjWDUwOXYzIi8+PC93c3NlOlNlY3Vy" +
                "aXR5VG9rZW5SZWZlcmVuY2U+PC9LZXlJbmZvPjwvU2lnbmF0dXJlPjwvd3NzZTpTZWN1cml0eT48L3NvYXBlbnY6SGVhZGVy" +
                "Pjxzb2FwZW52OkJvZHkgd3N1OklkPSJCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJjLTk4NmE2MmJjZGVmYiI+PGVldDpP" +
                "ZHBvdmVkPjxlZXQ6SGxhdmlja2EgdXVpZF96cHJhdnk9IjMzYTRkZTE5LTAyODktNDczNC1hMzhkLWFhOGZjNjk4Y2NlNSIg" +
                "ZGF0X3ByaWo9IjIwMjYtMTItMTZUMTU6MTg6MDkrMDE6MDAiLz48ZWV0OlBvdHZyemVuaSBwb2s9ImMwNTE3OGI3LTYwMzkt" +
                "NDg5ZS1hZDVmLTk4NmE2MmJjMWI5MS1mZiIgdGVzdD0idHJ1ZSIvPjwvZWV0Ok9kcG92ZWQ+PC9zb2FwZW52OkJvZHk+PC9z" +
                "b2FwZW52OkVudmVsb3BlPg==",
        ),
        Vektor(
            nazev = "synt_vydavatel_ridici_znaky",
            popis = "vydavatel mimo kotvy, CN s řídicími a bidi znaky (detail očištěný, ≤ 120)",
            kotvy = "TEST",
            pg = "NEOVEREN_VYDAVATEL",
            produkce = "NEOVEREN_VYDAVATEL",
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
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUV6" +
                "RENDQTdTZ0F3SUJBZ0lVSjBkZ0t1aTdXRHBudktqcmp0Rys4azlseUNRd0RRWUpLb1pJaHZjTkFRRU5CUUF3Z2dFZk1ZSHRN" +
                "SUhxQmdOVkJBTU1nZUpVUlZOVUFIWjVaR0YyWVhSbGJCdGJNekZ0NG9DdWIySnlZV05sYm5uaWdJdmlnS2gvd29VTkNnbkZ2" +
                "Y1c5eGIzRnZjVzl4YjNGdmNXOXhiM0Z2Y1c5eGIzRnZjVzl4YjNGdmNXOXhiM0Z2Y1c5eGIzRnZjVzl4YjNGdmNXOXhiM0Z2" +
                "Y1c5eGIzRnZjVzl4YjNGdmNXOXhiM0Z2Y1c5eGIzRnZjVzl4YjNGdmNXOXhiM0Z2Y1c5eGIzRnZjVzl4YjNGdmNXOXhiM0Z2" +
                "Y1c5eGIzRnZjVzl4YjNGdmNXOXhiM0Z2Y1c5eGIzRnZjVzl4YjNGdmNXOXhiM0Z2Y1c5eGIzRnZjVzl4YjNGdmNXOThKK1pn" +
                "bmg0ZUhoNGVIaDRlSGg0ZUhoNGVIaDRlSGg0TVFzd0NRWURWUVFHRXdKRFdqRWdNQjRHQTFVRUNnd1hVMWxPVkVWVVNVTkxX" +
                "U0RpZ0pNZ2FtVnVJSFJsYzNRd0hoY05Nall3TmpBNE1UUXhPREE1V2hjTk1qY3dOakE0TVRReE9EQTVXakNCZ2pFck1Da0dB" +
                "MVVFQXd3aVRrVlBVMVJTUlNBdElIQnNZWGxuY205MWJtUWdjSEp2YzNSeVpXUnBJRVZGVkRFTE1Ba0dBMVVFQmhNQ1Exb3hM" +
                "VEFyQmdOVkJBb01KRWRsYm1WeXc2RnNic090SUdacGJtRnV4STF1dzYwZ3habGxaR2wwWld4emRIYkRyVEVYTUJVR0ExVUVZ" +
                "UXdPVGxSU1Exb3ROekl3T0RBd05ETXdnZ0VpTUEwR0NTcUdTSWIzRFFFQkFRVUFBNElCRHdBd2dnRUtBb0lCQVFDdGhJd2xU" +
                "RU03blVCbnVkWE9yeFozUlVNRzdGNjhSNjlDQSt3YmVZZW5pckFxdlZqU1JWWDlMMm9YcE5DL204dzJkKzZib2k1OXhGOUVr" +
                "M29DeXZUMEJMSmRudEZCdnJtd1hNN2tYRDJNRDJleUNSR1Y1UlNSVW9Xc01NUUp0RFpvOUNqRmJsWnhQVXdQbUllakhranFw" +
                "b2xGbWZzREZwNVNKNUlKWVRTZ25ycmlQVnA2M2lxWGptR3l1aExmd0hZVXMzcHdMV2hyaWxqVXlwNzlGT1B6UUNic2ROTnNZ" +
                "UVFOem9INXBuNDdGOStVejh3N0VNcW5LbXFJV1c1WEpKeWJyYSt1MThrZGtBN0M0aHY2YnRhTkFOQzkrak1FUytZcFJ2OTFS" +
                "UlVUMThtQ21lNHJNRzE2MFhBY2tuUlFUMnV0MEVueC9GYVJPcllvSzUveVJPeXJBZ01CQUFHamdaa3dnWll3RGdZRFZSMFBB" +
                "UUgvQkFRREFnWGdNQWtHQTFVZEV3UUNNQUF3SFFZRFZSME9CQllFRkNneTZudkV3UGkzQjA5bXcxN0FBclR5bzRmaU1COEdB" +
                "MVVkSXdRWU1CYUFGTWF0U0ZuMzR2emFLWHZlR21LbVNINnNQWENYTUIwR0ExVWRKUVFXTUJRR0NDc0dBUVVGQndNRUJnZ3JC" +
                "Z0VGQlFjREFqQWFCZ05WSFNBRUV6QVJNQThHRFNzR0FRUUJnYmhJQ2dGSEFRRXdEUVlKS29aSWh2Y05BUUVOQlFBRGdnRUJB" +
                "REw4VGhNczgvMTYrK3ZBSFpPdCt2N3ZaZkdTUitzby96cFpHSnorNUNWQmFoclZIN2M5bDh6Yk0vU0dZbUEyd09qM0ErSkRp" +
                "VWRMSmpPN0FFd1JKblI0NUxLbWtpYUVNZXlwY3Y1bWVHQlFlL3NiN0RWUThJUkNpUVFJdTh6TUJuc1JjdWNBSFQvKzNhUVha" +
                "NjBPS1MzeFkyaVNRVzcyNzA4Vk13VWNtUGpnWWUweWMvVXlVb3VPZXFXK0UyVkh2Q0wveWMwNmVHSXErRDU2YXFOSXZRNWdx" +
                "WlJLdmxsSjlGS0FSY3JpTnhsWW1kVTJwdTgwOVhHRXFLNXdjdnBhZ0pGQTA0VW9EK0hwY1lQRUdReUU3M1ZGdGtQYVBNRE11" +
                "VjlvRWMrbm9OZjllL2hVQ0dpcHpGVTBhTkRpNjBWcVJvRjBBSHlKQmtwbWFZOVlpMGpBQmgwPTwvd3NzZTpCaW5hcnlTZWN1" +
                "cml0eVRva2VuPjxTaWduYXR1cmUgeG1sbnM9Imh0dHA6Ly93d3cudzMub3JnLzIwMDAvMDkveG1sZHNpZyMiPgo8U2lnbmVk" +
                "SW5mbz4KICA8Q2Fub25pY2FsaXphdGlvbk1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1s" +
                "LWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1cmVNZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3ht" +
                "bGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+CiAgPFJlZmVyZW5jZSBVUkk9IiNCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJj" +
                "LTk4NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAgICAgPFRyYW5zZm9ybSBBbGdvcml0aG09Imh0dHA6Ly93d3cu" +
                "dzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAgPC9UcmFuc2Zvcm1zPgogICAgPERpZ2VzdE1ldGhvZCBBbGdv" +
                "cml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZW5jI3NoYTI1NiIvPgogICAgPERpZ2VzdFZhbHVlPlpNb051" +
                "bTRQQXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZaXc9PC9EaWdlc3RWYWx1ZT4KICA8L1JlZmVyZW5jZT4KPC9T" +
                "aWduZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPkNYSUxFY2psZ1lQRTBKV2twcEF2ZHpPREhqZThEdTVUTGNobStxUTN0" +
                "N0k0MGFMS0VOQ3llS1hFclRhVmZkTjFRa0FNUFBta09UZXdSRVJDOEg4VG5KaDE5Q2UreW51dTk2RVF1dHNhR3E4YU9ZVkNW" +
                "bXNYZ3RxTGlWK2lacVdrWDIxZnJzM2RXWEJkUVdSMHVpQjk3U09jSTZFdGFwdzQ3cTdwZVlQSTlNYmdUVXJMcHVRTUs1TzFG" +
                "ZTNZOTdBRzIzeWU3WVZ2VklsUDh6WlB3TFZsSVhsUXdBME1TUVJzbXhTcnAvMWZOMkdwbENERFRGV0ZsdGFKUURaT1JmdDlO" +
                "aGpJS2t3NEFtc0VWeGhxSHA1dHllaWRWME1WQ0psWlgvY1dpaUdWNUZtTUJlUHQzVnNxamY4b0pHbFJ1UFllSmdIaU4rNlg0" +
                "U29hekh1T3dBQVJ6QT09PC9TaWduYXR1cmVWYWx1ZT48S2V5SW5mbz48d3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlIHht" +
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
            nazev = "synt_dve_cn",
            popis = "dvě CN (playground a produkce) → neznámé",
            kotvy = "TEST",
            pg = "OVEREN_CN_NEZNAME",
            produkce = "OVEREN_CN_NEZNAME",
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
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUVM" +
                "ekNDQXhlZ0F3SUJBZ0lVSmc0ZC91M3FidkszaEVLOVJqa1NmaHNCck9jd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dia3hL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhOVEF6QmdOVkJBTU1M" +
                "Rk53YjJ4bFkyNWxJSFJsWTJodWFXTnJaU0I2WVhKcGVtVnVhU0J6Y0hKaGRtTmxJR1JoYm1VZ1JVVlVNUXN3Q1FZRFZRUUdF" +
                "d0pEV2pFdE1Dc0dBMVVFQ2d3a1IyVnVaWExEb1d4dXc2MGdabWx1WVc3RWpXN0RyU0RGbVdWa2FYUmxiSE4wZHNPdE1SY3dG" +
                "UVlEVlFSaERBNU9WRkpEV2kwM01qQTRNREEwTXpDQ0FTSXdEUVlKS29aSWh2Y05BUUVCQlFBRGdnRVBBRENDQVFvQ2dnRUJB" +
                "Skx4bGJCcWlGRWRTbjl6Q3RhYnZsbTVHbzQzOW9MeU5ra2F3cWx6ZWF1YS9mMHV3aWRDYThLdmFseGxnbWFRQTF4dHVlQThn" +
                "aEJ0cFFCVzBiT1pTNDdRWUJrSXY4Mng0S3N6Qm1adXo3YTRpZjd6ajhkZU5zSWtLWXppcWhMRlFaS2FycnhISW9tUVkwUzZ5" +
                "c2J1dlNpbGV0b1NlRDlTVmRjcTErL1N3TEo4MjdWM0ZVb2l3ang4K2dTbFZuUEVMUnVhWXMxUkFJNzg5ZS9FMFR1SGVTblRR" +
                "ZHJFMDhoVnJoam5EUVFjNVYrUTd3U3ljS1NpWUZqU2p3WDA5Y1JwMGlJM1dZN3JIQzdNYVFJMy95MjRxZlhLV0ZyRTl2M0Zo" +
                "MUNBUFpYdTR0STVhelFPM3Ewa0ZLYitoTDhkT3E2ZHNCUG1DU0lyVzFuSVNZaU1yc01NQytrQ0F3RUFBYU9CbVRDQmxqQU9C" +
                "Z05WSFE4QkFmOEVCQU1DQmVBd0NRWURWUjBUQkFJd0FEQWRCZ05WSFE0RUZnUVVvMjNCTEp2MkZJOG5uVkFqTWtERWZRZUpD" +
                "c1l3SHdZRFZSMGpCQmd3Rm9BVSs2WmZ2ZHhvN2ptSWhUNFpkWVJacFRDSFlkMHdIUVlEVlIwbEJCWXdGQVlJS3dZQkJRVUhB" +
                "d1FHQ0NzR0FRVUZCd01DTUJvR0ExVWRJQVFUTUJFd0R3WU5Ld1lCQkFHQnVFZ0tBVWNCQVRBTkJna3Foa2lHOXcwQkFRMEZB" +
                "QU9DQVFFQVZweWllNVNPSmhYM0dOSThwQkZ6aXRXaGU3L295ejg4bDBha1lwWDRqSWxzd0JBaEtyZndzcnJrVmhQZkxFQUNp" +
                "UE5sRTBMK3ZBazNGdDRrUnl0R0hzNEcxa0JHc3I3cGlzYm1kTHplUGMvNGpVVnVza0trbzZUeUFCRmFIaUFIbS9EZUF1UUdn" +
                "VHRjd1lBaVc5VHY5QXF1L1d1b3NldDFXaDF4UldKcE1xaEYwSzhNV2ZVbFlUMVBjNFdJV2FGbDZyS09NN3dTdnRmVXVkRG1W" +
                "T3FpaFp5SkZHbGpTQ3g4NjR2c3NxM1NhTFBwcHFQak1TOW9JdkpkSFpNZGJGSFVJT1VScmV2NGlxdWtIaGF5Z0FmWnNwNkJ4" +
                "OTE0WDNiQ1MvNFp2aWJGN3Iyd2RrTi9kMEdlclc4ZGhlTTh1RDI4OVArTW9TK1BJdDNRd1hmSU1XWWNZQT09PC93c3NlOkJp" +
                "bmFyeVNlY3VyaXR5VG9rZW4+PFNpZ25hdHVyZSB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC8wOS94bWxkc2lnIyI+" +
                "CjxTaWduZWRJbmZvPgogIDxDYW5vbmljYWxpemF0aW9uTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAw" +
                "MS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgPFNpZ25hdHVyZU1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIw" +
                "MDEvMDQveG1sZHNpZy1tb3JlI3JzYS1zaGEyNTYiLz4KICA8UmVmZXJlbmNlIFVSST0iI0JvZHktNzNlMTdkYjktMDViNi00" +
                "YjRkLThhMmMtOTg2YTYyYmNkZWZiIj4KICAgIDxUcmFuc2Zvcm1zPgogICAgICA8VHJhbnNmb3JtIEFsZ29yaXRobT0iaHR0" +
                "cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgICA8L1RyYW5zZm9ybXM+CiAgICA8RGlnZXN0TWV0" +
                "aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8wNC94bWxlbmMjc2hhMjU2Ii8+CiAgICA8RGlnZXN0VmFs" +
                "dWU+Wk1vTnVtNFBBdW1BWitoZkVqMUVjeE0xUEpMb2taejZFd002MnpHV1lpdz08L0RpZ2VzdFZhbHVlPgogIDwvUmVmZXJl" +
                "bmNlPgo8L1NpZ25lZEluZm8+CiAgICA8U2lnbmF0dXJlVmFsdWU+RGVqVFBaZW9CcVBKdSt0Znd1NHd2T2lKa0dJaXBybHIr" +
                "UUp6bk81MHZZbDFtQm0zOFJLRlpjMDlENTlzaUkrMStEM2psTGU3UmtkRU9mQ1Q5YTBqUXFlMkJXUGVvQnVLRFdXaTVRamNE" +
                "VFEvaU4vREdVRVJXMmFaSXF4ZkFYblVpRjN5OFBCYkJsN1lpTDZkU1c2M0l4MVo5TXJNVUJQdzY1WDhpT2xDN0NuSlJIcmw3" +
                "TXl1amJaa2R6cnJCT0xHSlNzd2c2dmlmanJKTVVBcWxlZUVWTFB6ckFITCtEcVdRU0JSR2ZEREx4My9MZjRnNnkvUGZRMzR5" +
                "UEVTT0RwbTAwSkhPcWhJUlJFR1ltREFYWXMvZWp3NzMxcGcranB1RldHYUFIdm04WmE4cXJ5YmM0V1FnbWFLVWxEdlJMSHh1" +
                "MXJGUnV3Sm1kZE0vVVNIaVUzK05nPT08L1NpZ25hdHVyZVZhbHVlPjxLZXlJbmZvPjx3c3NlOlNlY3VyaXR5VG9rZW5SZWZl" +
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
            nazev = "synt_cn_velka_mala",
            popis = "CN playground velkými písmeny → neznámé",
            kotvy = "TEST",
            pg = "OVEREN_CN_NEZNAME",
            produkce = "OVEREN_CN_NEZNAME",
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
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQr" +
                "RENDQXVDZ0F3SUJBZ0lVTmFsQTRXRW9FTjNMTDd1ZXpmU1FGdkRuMlUwd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0JRVEVGWlIxSlBWVTVFSUZCU1QxTlVVa1ZFU1NCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUEw" +
                "STJrbHl5TXJmc3JwWkZwY2JuOTd6UVNLWDNyTFc0Lzl0MUExWVFucHVocXI5a0dxWUZ5TThWalNaL1QyeTVCdHh5Wm1VSzVE" +
                "dXEyVWdUb2Rvbkc5a3RnVDdoQjFnUlV4MDdOaDYydThCVWhkcU04cjRXYzNXNWdVdGlYdEd4WUZpMEdCV3J6R2NsTXlvQ3dQ" +
                "aXpsWlQ4UGt2cWRUMmRGOFFxcU9kZzkvdUM3RVhJUmlYQVlpTm9JWjFuZlRwaHljNU5uYnR6SG04UzNQbEc2bC8rbDFWUWNs" +
                "cFVjVlAwaTBlbHh4azB3STV4NzYwZEdPWUtHbnJMQmdmUjJobVFUQlR5WUdJNDN5Q1JuWmdwVzhNbTRQdG9aVHArRkdBWVZa" +
                "UDBNaEIxU3ljajZ3b24vNkZpRDd6L01aeWJsVWpja0ZqejZKTitsYzJhTThndjV0TXZjaHdJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUWYxNU1QRU9lV25kZnllOVVDNnQ2dy9yUWdP" +
                "akFmQmdOVkhTTUVHREFXZ0JUN3BsKzkzR2p1T1lpRlBobDFoRm1sTUlkaDNUQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFDTjNEOG02d1djTVVSVUdGdXNDbGswMGsxMWJMRzl0eXNRb0NSOXVVenlrVStNdzd6UTB5RDdCa3lZbzJMc0R0SXdT" +
                "YnFqSHRocmJCR1hFaGs1ZmlFZjhBZWg4QWVrcDJxSTJva1o4cXhQbXBON3N3UVB5NzVMSmpSYmJFMk42Z2d3Qjk4NjVGOW1r" +
                "WkVmaFNqbXJNcERpRUFOL0FRVXpoa2lvbnI4YjR0TjVrNjIzbVc2QlN1bVRKdUNVNVRlczNENVBycE9vb3RYdFltMzhWTGFW" +
                "K3FBV2Z4QzJMb2xFMVByZGExK2V1NkdKdzZObXNYTHZBUU9tb1pNRTFqM1AweWZpd3cvalZtZEJueEF2UG9KaUc0dEFXOWpI" +
                "dmlyZ08vclI4MUJ2Y1NyNGlyb0tkeENOYy9qMkFmUTI0TFhPY3FEKzd5a1dwdVFQQWY0dmhTT2lEMzA8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5ZUThUVE1yS090dHZsTllBdVd4Y0RFaE5YNkhmRUFZUEt2UXYy" +
                "V2pyaXJsUEZyNURRcVNvNU1YZWM1d3ZrV2dFWEpuNWVmTVlHNXkwcGthOU9Wei9CS1FUbnROb2pvNnVJY2lRRml0V2RuMVRO" +
                "UHQycTNPWGQvSHFYRzh2U2I2aHJmMFdha3d6dFJJSjcrQUxIbG84N3JRRnRsbTludm9BR0YyNFBrOWlzSVcxK0hhQUVKdWN2" +
                "NnBtNTlSbVJZNEdSYm5UbXpJbmFEeURyNHVzYTl4ZXR1YURJNDJmeCtBQnpoMGhldWlvMVdNbDRyZXRoUXhmbmFVN3VubkhL" +
                "QWVIVXFCSEFpcU1HWllMY090R0RGTWpBZ21CYndPcVpzQlN5bFBvVTg3SkQzYmphOVhGRXFmU3hLUHBNNjR4Y3M4aTV6WWtt" +
                "RitBMVhFYjFCdUo5ZVhQYnc9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
            nazev = "synt_cn_printable_produkce",
            popis = "CN produkce jako PrintableString",
            kotvy = "TEST",
            pg = "JINE_PROSTREDI",
            produkce = "OVEREN",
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
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUVB" +
                "akNDQXVxZ0F3SUJBZ0lVR0Jpd3BtRk8ySFYyL1BWR083N2xubFFpVWpZd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZd3hO" +
                "VEF6QmdOVkJBTVRMRk53YjJ4bFkyNWxJSFJsWTJodWFXTnJaU0I2WVhKcGVtVnVhU0J6Y0hKaGRtTmxJR1JoYm1VZ1JVVlVN" +
                "UXN3Q1FZRFZRUUdFd0pEV2pFdE1Dc0dBMVVFQ2d3a1IyVnVaWExEb1d4dXc2MGdabWx1WVc3RWpXN0RyU0RGbVdWa2FYUmxi" +
                "SE4wZHNPdE1SY3dGUVlEVlFSaERBNU9WRkpEV2kwM01qQTRNREEwTXpDQ0FTSXdEUVlKS29aSWh2Y05BUUVCQlFBRGdnRVBB" +
                "RENDQVFvQ2dnRUJBTmFpU2taNmhpRExiN01WZCthbTJoNEpPUDk3WEgyZXpqNmlHYzhZQXlBenBnTDlYWnlkbVowdGd2MWxm" +
                "QmVlNTBMRmllZHBUQmxzSjBGOWFXY1VseEtaMXVtRCtIUWVSY3BKM0lWaVY3Z0hyTFcxQk5KQ3ZQU1VObHlNbjdpb3NwWG0y" +
                "M3c4ck9FaFF5aXB5WFhFeUhkbjlPcldQTFNQTFFJeGV5SFFGYlF2Tjc5Vmh2Z29nVXgvUGJSak1mTi9IbGxQc3o1N2g5MHNF" +
                "QXRvNzlYTlh4alFxMFpYVGl6VWMva1VNOWJMMjRJMW0zeldZM2VoNjRnY1JIZ1Zkc0QyWE9wT05JWlF2ZHB2NjNPTmhMZ2cr" +
                "d1FaN1o3MnJXQWZkRlpoWFNVS2IvaWhBMDZwbmxXRzJNcU9YOWh4VVF4SVNpQW95ZnorSnRTd3h5LzBMWEhlQytVQ0F3RUFB" +
                "YU9CbVRDQmxqQU9CZ05WSFE4QkFmOEVCQU1DQmVBd0NRWURWUjBUQkFJd0FEQWRCZ05WSFE0RUZnUVVJQnNoRW1lUjhYb0c3" +
                "THpVTElHcE9hNUFBOFV3SHdZRFZSMGpCQmd3Rm9BVSs2WmZ2ZHhvN2ptSWhUNFpkWVJacFRDSFlkMHdIUVlEVlIwbEJCWXdG" +
                "QVlJS3dZQkJRVUhBd1FHQ0NzR0FRVUZCd01DTUJvR0ExVWRJQVFUTUJFd0R3WU5Ld1lCQkFHQnVFZ0tBVWNCQVRBTkJna3Fo" +
                "a2lHOXcwQkFRMEZBQU9DQVFFQUg4bXB3RUZsNkVNNE03N056WENQOU05bW1PYWF0RFFUelRiTzM1Z2VXRUhmRW9nb2JaQVhv" +
                "NXVmNzYyME5aOWpXd3JwU0NXK3haUzFHZndGV1IvNnZiTHQ5a0xoQm8vcjhLV0l3TTNvTFpIc0JtZk5IRnRvS21RSXZyTHF1" +
                "Yzdlbjl3VzdmSGM4OVRSTWlibWlYNkRONHoxTXJOc0hBcUZhaXpONXBVVnp0UVpISDIyMHFQMWVHVTBnY3lsZzhxT1NvOFA0" +
                "Zm1uS0kvNzYrVUJQSEdoblJ1dTRMVUFFblo4RWt3Z28zR0g5N3BsZGdxUW9lb2YyK0dWeWQ3Ky8zOHJnUk5JQmp3ZGpYdDkz" +
                "Sks0ei8zT09ZaGxkSGdZOWJWVHU5ZDZ6WFVub0lPZ0g3UjNKZ2JTbjgzMlNxbWxCVUFsQmpybXhYeFBtNXZ4NEV1dE5QVnI2" +
                "QT09PC93c3NlOkJpbmFyeVNlY3VyaXR5VG9rZW4+PFNpZ25hdHVyZSB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC8w" +
                "OS94bWxkc2lnIyI+CjxTaWduZWRJbmZvPgogIDxDYW5vbmljYWxpemF0aW9uTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3" +
                "dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgPFNpZ25hdHVyZU1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93" +
                "d3cudzMub3JnLzIwMDEvMDQveG1sZHNpZy1tb3JlI3JzYS1zaGEyNTYiLz4KICA8UmVmZXJlbmNlIFVSST0iI0JvZHktNzNl" +
                "MTdkYjktMDViNi00YjRkLThhMmMtOTg2YTYyYmNkZWZiIj4KICAgIDxUcmFuc2Zvcm1zPgogICAgICA8VHJhbnNmb3JtIEFs" +
                "Z29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgICA8L1RyYW5zZm9ybXM+CiAg" +
                "ICA8RGlnZXN0TWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8wNC94bWxlbmMjc2hhMjU2Ii8+CiAg" +
                "ICA8RGlnZXN0VmFsdWU+Wk1vTnVtNFBBdW1BWitoZkVqMUVjeE0xUEpMb2taejZFd002MnpHV1lpdz08L0RpZ2VzdFZhbHVl" +
                "PgogIDwvUmVmZXJlbmNlPgo8L1NpZ25lZEluZm8+CiAgICA8U2lnbmF0dXJlVmFsdWU+Z0Zmc3lkd2RzZGtkL0lqN1VCSFFr" +
                "cm5UMjVEYXlwZzdYR2dsTmhKVGM1Y3pqYjdUSnVJcVk0NlZZN1kxdnVvQ3VvWU5JN1pmcC9xRVhPaWxSV0d1dExYWE04VDJK" +
                "VWVjN1VEN2xYckRvMlR2YVVMa3BseTdpaWxVOVlMYUlxdVhrbDh4UUlPemtvWnRjbjdsMXFTSWpsVHlnYkRsaDVKRE1RUUV4" +
                "L1dBMzNSS1R2dGhtM01nTXZTUzVvT0Y3WFVoc2NPYU9INnJaWDZ1MGNXL2tLT1M2VVZ5TEthbUhSYzMyTjVBR1Eyd1JHektK" +
                "N2k2aHVRblI0YS9LbGRPK240N01Ldm9zQzN4MTE1Wi93TmMrYlg4OUlMRk1xbzlPTUdBeHM4Y1NqejF6dWorZkdMTEhCeWww" +
                "emN6ZEs2VE5yLzdMNmxXdXlkK1BZbGNzVk5UV01lcGF3PT08L1NpZ25hdHVyZVZhbHVlPjxLZXlJbmZvPjx3c3NlOlNlY3Vy" +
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
            nazev = "synt_cn_bmp",
            popis = "CN playground jako BMPString (docs/31: CN jen UTF8String/PrintableString → vadný DER)",
            kotvy = "TEST",
            pg = "NEOVEREN_PODPIS",
            produkce = "NEOVEREN_PODPIS",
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
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUVH" +
                "akNDQXdLZ0F3SUJBZ0lVS3BhUG94aktBczlUb3I0d3pFb1VYWit0NWxJd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dhUXhU" +
                "VEJMQmdOVkJBTWVSQUJPQUVVQVR3QlRBRlFBVWdCRkFDQUFMUUFnQUhBQWJBQmhBSGtBWndCeUFHOEFkUUJ1QUdRQUlBQndB" +
                "SElBYndCekFIUUFjZ0JsQUdRQWFRQWdBRVVBUlFCVU1Rc3dDUVlEVlFRR0V3SkRXakV0TUNzR0ExVUVDZ3drUjJWdVpYTERv" +
                "V3h1dzYwZ1ptbHVZVzdFalc3RHJTREZtV1ZrYVhSbGJITjBkc090TVJjd0ZRWURWUVJoREE1T1ZGSkRXaTAzTWpBNE1EQTBN" +
                "ekNDQVNJd0RRWUpLb1pJaHZjTkFRRUJCUUFEZ2dFUEFEQ0NBUW9DZ2dFQkFQZXU1N0cxeWNjclNMVHRSbDRuS29lR2dpS3hl" +
                "U2FTVEdaaGVOL1ordkF4eW51SGt0bmhpbjlldEtTWkY3eHBoUnNrZmxpRklqYTNRWUdhUnExalFiZGpvR1ZhVC9VZzBwb2Jp" +
                "bTZaSlVuSWpFVE9zQm1MN1lYNnNSRjVRd1ZyVDR5KzUvZWMzbXQ0d2lvZmFTWGR2TGZLUitudFd3NUJOaXpqcGFTMHlZTDM0" +
                "UnlYWkVoZjhIT0owRVhrQmIvMmhQVVkyaGFzKys2MjZhMUhnUG50ZlhCRFcwWENydk90QlJ5Uzc5ZlhMVkJYaVQ3R2RIV0Rv" +
                "WThRaDFpOTFOQjA3SmFOMFBnbzM1R09oV0hvN2ZzRFBHN3BnaGI2VzBVQ1RRTEV4TGZnWlI1UTNnVHBHRDVNVWFsNzUxZjR6" +
                "cEEzRmxYT01Db3l0clZNYW1wdmQzNEJTRGNDQXdFQUFhT0JtVENCbGpBT0JnTlZIUThCQWY4RUJBTUNCZUF3Q1FZRFZSMFRC" +
                "QUl3QURBZEJnTlZIUTRFRmdRVSt0SWhuTmo0NEh6MnVuVk9MeFRBaG5jSjNPUXdId1lEVlIwakJCZ3dGb0FVKzZaZnZkeG83" +
                "am1JaFQ0WmRZUlpwVENIWWQwd0hRWURWUjBsQkJZd0ZBWUlLd1lCQlFVSEF3UUdDQ3NHQVFVRkJ3TUNNQm9HQTFVZElBUVRN" +
                "QkV3RHdZTkt3WUJCQUdCdUVnS0FVY0JBVEFOQmdrcWhraUc5dzBCQVEwRkFBT0NBUUVBVzJjQXVDOGcvenZEOFVKNVZOeEdv" +
                "ZlU0dW1nZGV0ZGM2M2g0TnRPMkJ3alY5MEo4eWFUM3J1dmNwZ2Vtb0VsUG1qT1RQazN6MlRvMXhIeXZYZEpPRHg5VmtoOHdm" +
                "UFFYeXkxYVQrTjVIWWdabm5mbjJ6MS9XRUMzb0pZaVpsZXVQZGk5T2JzTXAxMjVmdlhWYUVLM205VW9XUVZsQkRwN05kVUFm" +
                "clU5RDUxYmdIY3pVSVBzaVRJZzBuVnExdlF3b0ZOeUNHaHdxaHN5c21VY1l5aWVpRGtEQW9Ecjd1YTJnN0Z6TVdYdG9hVE95" +
                "VTFzdmRjQk9ZNFFvK0ZUTTNRZ3ZJejR0Q21QTGo0eXhHMWx3T3FwRUJvTW1xNFgzUFQwcDR4TVd1SFlkaFhmMXVVbEpHTmdm" +
                "d0YyZFVIUmc1aWZiZU1YWm9pSUJxVld0UEJqSFBSUnBBPT08L3dzc2U6QmluYXJ5U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJl" +
                "IHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNpZ25lZEluZm8+CiAgPENhbm9uaWNhbGl6" +
                "YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICA8U2ln" +
                "bmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8wNC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1" +
                "NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIiPgogICAg" +
                "PFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEwL3htbC1l" +
                "eGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3Lncz" +
                "Lm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5aTW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQ" +
                "Skxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+CjwvU2lnbmVkSW5mbz4KICAgIDxTaWdu" +
                "YXR1cmVWYWx1ZT5uaGhtaUNGbnBDWkZEcHVOTFJMTTA1UW0rMmg4TUdCbjE4RXVBemdwS1dpR1dYYnRkNnVTR1UzWm1TOHNY" +
                "RTNUQnFmbDVEQlgzZFFwc0VWUGxtVnBJVjgxamx6Wmg2ZDVrdVN0V29ucG05SXo0b2EzMWFHaVl5M1pESkx0aU4yemNleEwr" +
                "VU5McVpnK3BmOVBFb1N1N2pIemVKUklrTEVEWHFTNWNhakdyREowU1lQZGJXc0UyaThHeVNGbDVwaENMWVBKSlhhQ1FwM0da" +
                "N0gwMVBzcXRjSit3aG02bHlkZVRkc2g1NkZCeDFGNXNSa1d1bmorMDhyUU9Tcld5VU5IUUU3Y1BzSXllQVU3cWwvSHpac2dT" +
                "ZnkvTnZ2Nld1S2tBNEZYSURXYWpyd0ltVWtaS1I1Q3AzdzU3TzIrbkIzSmFsS3BCbzV1NXpYRGZYZTV6MFJwbVE9PTwvU2ln" +
                "bmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5jZSB4bWxucz0iIj48d3NzZTpSZWZlcmVu" +
                "Y2UgVVJJPSIjU2VjdXJpdHlUb2tlbi0yMzhlNDM4Ny04YWM0LTQxMTAtOGQ5MS05ODZhNjJiY2EwN2QiIFZhbHVlVHlwZT0i" +
                "aHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAwNDAxLXdzcy14NTA5LXRva2VuLXByb2Zp" +
                "bGUtMS4wI1g1MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlPjwvS2V5SW5mbz48L1NpZ25hdHVyZT48L3dz" +
                "c2U6U2VjdXJpdHk+PC9zb2FwZW52OkhlYWRlcj48c29hcGVudjpCb2R5IHdzdTpJZD0iQm9keS03M2UxN2RiOS0wNWI2LTRi" +
                "NGQtOGEyYy05ODZhNjJiY2RlZmIiPjxlZXQ6T2Rwb3ZlZD48ZWV0OkhsYXZpY2thIHV1aWRfenByYXZ5PSIzM2E0ZGUxOS0w" +
                "Mjg5LTQ3MzQtYTM4ZC1hYThmYzY5OGNjZTUiIGRhdF9wcmlqPSIyMDI2LTEyLTE2VDE1OjE4OjA5KzAxOjAwIi8+PGVldDpQ" +
                "b3R2cnplbmkgcG9rPSJjMDUxNzhiNy02MDM5LTQ4OWUtYWQ1Zi05ODZhNjJiYzFiOTEtZmYiIHRlc3Q9InRydWUiLz48L2Vl" +
                "dDpPZHBvdmVkPjwvc29hcGVudjpCb2R5Pjwvc29hcGVudjpFbnZlbG9wZT4=",
        ),
        Vektor(
            nazev = "synt_alg_param_null",
            popis = "parametry podpisu vydavatele NULL (jako I.CA)",
            kotvy = "TEST",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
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
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQr" +
                "RENDQXVDZ0F3SUJBZ0lVUEkzcWFCNDFMVmgrMjFHMWlhTHo5MWs3aUN3d0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFr" +
                "aWhBR3lnUk1BSmZZaERLT2kzRGVCQjMwMmEvdm1zNHI1ZnIrdEc5Y2V1NFBaaHhxTXcwVCszUE9SaW11RVpydXR5QTA1eGxv" +
                "T0xJRm45a283ODdIdHFMUk1LWXE2ZGE5M2N3YW9JSWRkNUl3RVNWWXZKLyttcXZNNk0wQXJ2U0VEbWpvSU5OcW5DMHZ5dW5W" +
                "UXNEcVhpbFBWZ09qbUxlUTQ2YmNSQldhazBmUllVcWYxV0EzcXhlK2RZTExLSGZZNmwwVS84T0U3eUxqWG9tamNyVC80U0Zs" +
                "UFZYLzdldFZFdVZGZDNXU0R4M0RnK21RWXpjcFVuWFJwRVJTMGJZTWJqS1Z4Y1hCTTRVN1FhSEsxdHg2eGVXWkhocllBVWk2" +
                "b1RselRaMkM1TWwzVlU0ZWRMZ1Z3RTNUamkvQW12L2EzU3dPMXE4a001dm5teTNpR3VFalFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUjNoMHg3YTl5aDRoRnNISVdOZGxCcjlWTjJD" +
                "VEFmQmdOVkhTTUVHREFXZ0JUN3BsKzkzR2p1T1lpRlBobDFoRm1sTUlkaDNUQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFCQVEyeFlYVGZ1ZHQ0MlkzZHFjT2ljd2VTVWtrYzJuMVUzRkdHUVZQKzAxNEltRk9RT2prcXJGV1BhVlQ0NURBYVJw" +
                "TDFRV0V4czZsQnRLT2Vid2UwWkRrZzI3N3ZnMEVYOXVrYW9LOHhkcFJSQTV1dE1MamlrUnZUR0FxTHlqZlFDVVRRRUh1ZUJN" +
                "aExBRXdQdzZmZzJ6MTJ5cFgyUnZ0MzFIOHN6c1dNaG1IbFhLU0FuRDd6dFFtUFZwRnVraFVhL2ZJUXU4UWh6M04rTi9oUW1H" +
                "aERJQnZ0d0EwYTRHRjFDNmdBem9BZE5adStsM0sySFdVbjE0SXNIMUsvcXZjWGJYYVVWR1ZXWW9mNE5EeDJGVXZIUkUyamxL" +
                "TmFwS0o0cVJDSnJEWWh4Y00zYVhobS9hMGtnYmVqL2lCTGRZcDNsc1Y1bVlMMU5XRXRDbHdZcUtHdGc8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5UenNUYm1kd0xyN1ZNaFhwaHZqMEt3bkhQSjVaWkNtZktSTVE2" +
                "NEVCSU9yQWJ6QkJuODRCaHNYcUhtTG56bTZpaE1NVWdpUTJFeGN1WjhQUTg1Q0RSbGpMK3hDd0lRUjNXbFovSG0wL3JjN2lM" +
                "Q2IxbVI3U2dvZGg3KzN2dlBvd2NCcHIybUZRNzdFNUxTSzdZZXBiVXpQUGtMT1NNSDNWUzJ3SFdtRzlVdGN0Q2ZjVUVqRTd5" +
                "TldYbkx4dnErekR3Y0VLZnBLZHEwZUxEOFZXYWp6Szg0cWE0aDkxd28wVFU0YVFNclE0TWRNY0hBbkJaK1JRajRxYmRuSmN5" +
                "ZDBYVk9VSnJvSm42MjZnS0ZCNGlRbWdRbHVlSkR0VkZkUnNNV1BPV2M1ZG9mekRjR0cyemRyYnVRM1ZoRXB0Y2ExTlNUWkN5" +
                "SDVFVFBPYXZFVStHQUVNZUE9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
            nazev = "synt_alg_param_chybi",
            popis = "parametry podpisu vydavatele chybí",
            kotvy = "TEST",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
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
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQ5" +
                "RENDQXQ2Z0F3SUJBZ0lVRGEzNVRvdEVNRUFyVUFKMEZsUUZ1Mkhjdkcwd0N3WUpLb1pJaHZjTkFRRU5NRTB4SERBYUJnTlZC" +
                "QU1NRTFSRlUxUWdTUzVEUVNCUWRXSnNhV01nUTBFeEN6QUpCZ05WQkFZVEFrTmFNU0F3SGdZRFZRUUtEQmRUV1U1VVJWUkpR" +
                "MHRaSU9LQWt5QnFaVzRnZEdWemREQWVGdzB5TmpBMk1EZ3hOREU0TURsYUZ3MHlOekEyTURneE5ERTRNRGxhTUlHQ01Tc3dL" +
                "UVlEVlFRRERDSk9SVTlUVkZKRklDMGdjR3hoZVdkeWIzVnVaQ0J3Y205emRISmxaR2tnUlVWVU1Rc3dDUVlEVlFRR0V3SkRX" +
                "akV0TUNzR0ExVUVDZ3drUjJWdVpYTERvV3h1dzYwZ1ptbHVZVzdFalc3RHJTREZtV1ZrYVhSbGJITjBkc090TVJjd0ZRWURW" +
                "UVJoREE1T1ZGSkRXaTAzTWpBNE1EQTBNekNDQVNJd0RRWUpLb1pJaHZjTkFRRUJCUUFEZ2dFUEFEQ0NBUW9DZ2dFQkFLNk9N" +
                "ZllBdWxiYVF5a0tKb2NaZ1lzR1ZWVEdLSFNRYXVaZjJCWFI4TFRJMVZ1dHlSTjRGcGs0YUxLZUdJYk55cGxrL1JXcmdPc2ZU" +
                "MC9iSjJjL1RCMnVOZVJ5UW50QlNlNmdjTG9zblJqeDBZSnordEhkbk5xWGtqMVI1aEtkYVpWaDFPVlVjRjdlQm5najI0aE4w" +
                "aDZUZjNZVWF1TnZxSTdLeTZHdzZuNFFlYXpXcFc2Z1dBRUtrem5FM3puTWRwN2RUNmNUVkhFUXNnb2Z0YXdZMEV2MVk5WTVS" +
                "L2pJK2M1ZXZzYUpMUEdjNVVvQVFzYUhHclZtTm5waTVwcGlpTnc4UGl0WlF0ekhMZHFON2duZDd6RUU5TjJUWmhDYWZPbXBp" +
                "KzZhQndKdWhYMDZIL2NpUzkzb3EyTUxGRmNvQVpZeFVyZi9taWF5bUNkS2ltS1E1UDhDQXdFQUFhT0JtVENCbGpBT0JnTlZI" +
                "UThCQWY4RUJBTUNCZUF3Q1FZRFZSMFRCQUl3QURBZEJnTlZIUTRFRmdRVVZKZ2NSMHdwUStqRlJOcnEzMlR2UElldnY0d3dI" +
                "d1lEVlIwakJCZ3dGb0FVKzZaZnZkeG83am1JaFQ0WmRZUlpwVENIWWQwd0hRWURWUjBsQkJZd0ZBWUlLd1lCQlFVSEF3UUdD" +
                "Q3NHQVFVRkJ3TUNNQm9HQTFVZElBUVRNQkV3RHdZTkt3WUJCQUdCdUVnS0FVY0JBVEFMQmdrcWhraUc5dzBCQVEwRGdnRUJB" +
                "QjVFUEJBMUVFSFZWcmZqcS9KWlFGQTRObWkyWGhpc1F1dFRRSUVSN1FXazFwYmFKQ2ttV2Rjc0MxbHJXUEtNdHNWdUxKOGRY" +
                "bEIwaDhCRmY0YXRiRHJ0cFVuKzBrTnlIOGtSMTVPaWdKZGRIY1NsNXlxTkxDWFIwa2Nyb1RzamJ3bVdQYXBOZjMzVUhtUk1O" +
                "ekVSSW1qTmYvaVNkelAwSmhpZXBPV3FnQUdGcDZ5RXVOcS9Ua25zbzhBRy8wVlAxMDRnaVdLMThKaW5kQWFtY0Q0aml1Uyt1" +
                "YThsdHB0QVEzRU9ESysvbUZaOUQxWXdWVEZOcXJhQUVNYS9hSlJ6MWNaNmtKSFdYQjlvaTBjYjBHQUYrdDBZZmIvL0ZwUmE4" +
                "Q0RiUFVzUjNEUmJOQ1c0enFXenhiTzJBTmtwamJoOTJTS2NSbG4zS0lWdkRHRi9UWkg1VWVRPTwvd3NzZTpCaW5hcnlTZWN1" +
                "cml0eVRva2VuPjxTaWduYXR1cmUgeG1sbnM9Imh0dHA6Ly93d3cudzMub3JnLzIwMDAvMDkveG1sZHNpZyMiPgo8U2lnbmVk" +
                "SW5mbz4KICA8Q2Fub25pY2FsaXphdGlvbk1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1s" +
                "LWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1cmVNZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3ht" +
                "bGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+CiAgPFJlZmVyZW5jZSBVUkk9IiNCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJj" +
                "LTk4NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAgICAgPFRyYW5zZm9ybSBBbGdvcml0aG09Imh0dHA6Ly93d3cu" +
                "dzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAgPC9UcmFuc2Zvcm1zPgogICAgPERpZ2VzdE1ldGhvZCBBbGdv" +
                "cml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZW5jI3NoYTI1NiIvPgogICAgPERpZ2VzdFZhbHVlPlpNb051" +
                "bTRQQXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZaXc9PC9EaWdlc3RWYWx1ZT4KICA8L1JlZmVyZW5jZT4KPC9T" +
                "aWduZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPmlWenVveGU2M1N3YWFjQ1F2RTB5cm1NQjh1VElEazk0b3FIamdIUkJw" +
                "SGRqN2NkU0JZYWtDMDFlOGtBYWpmTXBiNUFEbkRUMWhCWjFFQ3pDZThNbFVFZEs0NFZPc25jNGtGVjJXMEMzNVhoWWNFOXNx" +
                "bDYxeExyUHhNZnNpbUJJbVFteHhnUzhZb3VjZWFJOFUzMnhyNGRGTmRIQ1dPS1V3SzdpWmo4RHdjRHVPaFpxUDAzelE2ZUhn" +
                "VVk4aW1mR0dWVE5OOEkzRWJCY0ZZZFN1Rm5xa211YUcvUzFXS0M5ZC9lZXZlcTU0NzBpUEYzV1F6eGZhYlZ4c0p5VUR1bmRY" +
                "QjB2YjFOMjdzVXQwOVBHQXAxRlpRRmhTdWpSTjM5V3ZvK3BzOFVUUmg2bUIzZjhKZWJtanJja1QwWHcvZzVqUDc0a1NBcGFE" +
                "NkxmUG4wZ01hNXNTZz09PC9TaWduYXR1cmVWYWx1ZT48S2V5SW5mbz48d3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlIHht" +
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
            nazev = "synt_alg_param_jine",
            popis = "parametry podpisu vydavatele prázdná SEQUENCE",
            kotvy = "TEST",
            pg = "NEOVEREN_VYDAVATEL",
            produkce = "NEOVEREN_VYDAVATEL",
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
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQr" +
                "RENDQXVDZ0F3SUJBZ0lVSnlUdXhMaUNteU9DQkVMM3kzQUM0NFYvUE1Zd0RRWUpLb1pJaHZjTkFRRU5NQUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUF1" +
                "a0I0bGN1bjRVeWVhZXJjbWRwK0tBRDdPaTZ5N0l1K01hMUxWaWUzZzlaNGh6MStvZ3RaN3hGMUFNa0I4d3BGYnhWaXp3eE1q" +
                "MnVHdVpra2RVZzhPbUFTdUltRDFXcUtmVTNxV3VPV2E1VWJ3b0N4clZlZGNjT0JJdmpXR0xTSDJpcFFEY3hzTGdNSkhYM0dW" +
                "K1BhbVIvdkZqMzNGQmxycjMxbExPZ1YydXQ3VERocTlzNExidTdndktWQmFKakdJSzBUOTBZSkYvVU9qYTE5REk5VVBsUHBG" +
                "RjhENUU5Z2NkS29GS2RlZTBGMFFod3B4emwraEJqc3BwQmc0TzVYNVN6NlZtVUhPUWdZdktiL2lWSXpiV21Rb1lKZ0EyUVI1" +
                "ZjhmdmR5MGhNU3l2R1V4N0FJZytsMi91Y2tRWGw1ODREeWpUSmlGczQyVDc5K3MxR3hxRFFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCU3hLc05HZmE4QjdLalVVRm1yQVpKQk9xN21x" +
                "ekFmQmdOVkhTTUVHREFXZ0JUN3BsKzkzR2p1T1lpRlBobDFoRm1sTUlkaDNUQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRUQUFB" +
                "NElCQVFBdUlxanNXVWgzbkJQUHVXUURZMFM4b05EcmJ1Nll0OUZuVTZUb0FmMUwwc3F1UTMwL3pRZDVNZ3VGVlJKdVhpanI5" +
                "Rm5vTnIvU2g0NWlmQjl5WDVXZFpWVmhkYm8rbFIvNnFhdFRoVlRRSnhsdjMweDRJY1hmcHc5Vm9ZQXpPR0Y1bU5zcTgwWERX" +
                "WDF6SG9OWFlQcEhzU3VCZ1cxMEdRdTM1aGNJc3QrekYyTmdjL0VDcU1hbWRQMFZ3QnFUTXAyMDBPZnNmNFE4dzhCWkY3dEUy" +
                "Q3YwNk9Tb01LbXFwUHFSK3BTd2dHa3pzaWZhRExtMU1qZlVyN0JnZ1ZQTTdNRjJ3cGVLRkN6Y3ZpbFlOV2hHL3g1eXlIUy9Z" +
                "TFNHWGt2dS9VMzRBUDBsSkhWeEQ0T2tXeTNkbVFTV3psVFhXeis1Z0NlVDYxamErRTY5enNjZFFZeUQ8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5pckpLN2FLSEE0cmd4M2xlQ01OcmxKSkN1QU1md2J2NUFWQ25K" +
                "SDJoT1B6OERNQytwUi8vRUc2VWE5N0dxYlJaRjVrajJxOUJFZld1VVZiNGVhS2pTMHFBbWIyeTBwK05xTFl5aWRrL2g3MjMz" +
                "T0pWSUpBRC9HOHhISk96Z1BzZ0FpbWc4eGZvbVV6MzRJMVNMQmwydkZqcFdHbmE5SnBtUEdwQ3Q0dmFJRzV5UEtFa3ZqM0xn" +
                "L3RuNGZnUThyb0RFSERHczRzZm42SWx1ZVZNUmRmM2k3UWJHeVpITUVxYlFPcy9rRlhVOEhEc0NpOVFzZWI1TFhiUlJyOFpr" +
                "TXljdlhoa0JQRG5uOGhkVzZ1TVFpSENuYjBkSEo2YmY5bjJVai9HV080aURtV1d3K0FVS1pFYmxSNnF0cVNBZC9rTDVrQXk0" +
                "bDRqVGJhdk5JUzM5cXR2N0E9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
            nazev = "synt_alg_param_nesoulad",
            popis = "vnitřní AlgorithmIdentifier s NULL, vnější bez parametrů (vadný DER)",
            kotvy = "TEST",
            pg = "NEOVEREN_PODPIS",
            produkce = "NEOVEREN_PODPIS",
            jdkPlatny = false,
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
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQ5" +
                "akNDQXVDZ0F3SUJBZ0lVVndmeFVYZys4OS8xNk42djUvd05Uc2hoaFRzd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFv" +
                "MWpjYVU5ZklqeTJub3BmbEM0SG02dGlZT1FzYmtpa2lBV1VBMWtFUzhzSXZJZ3BRWkl4SXZiYnJ6azRrZlFJa05va2xXcEpj" +
                "TEV3cGlhMmh3R09JelB6bExkcHNqTi9TYTRkMi9JUmllS2YwaTNVWmhZcUlPdE1QaE5uODU4UHZ0aGNXNUtWTFZZYk9HT2t1" +
                "L1FyZCtvZDU0U2lGTFNoSTVTTWRnVk93WHZiWjUxQXNJSHpGNnBlbzhlQ0dWemFBZDU1STBIdjBDUDNsMnVMbk45OEZyd2Vv" +
                "TUZ0ZC9naFV3a05OL2NWdzhtZ1BqN1l6WEh3WUxSUkFwRStyM2Jpbng5bkNhTUtKU29WQTdKTk15eG50djFBaDNzbU1ybnlM" +
                "S2E1K1M5S0t0NXlkSmxleURCaVNJR3JIeE5UeVVuSlZZQ3FOQzJ2M1pNRHozVldyOE52TlFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUjlyUTV4Y2hOenpqMTBBT2NIZEhtd0FuWHJs" +
                "VEFmQmdOVkhTTUVHREFXZ0JUN3BsKzkzR2p1T1lpRlBobDFoRm1sTUlkaDNUQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUFzR0NTcUdTSWIzRFFFQkRRT0NB" +
                "UUVBVGVjLzVqR0cxRE1lU1Y4ZXpxczd5SjQzOWoxVE5WTklzQ0NUTDZjaU95VlROdFJuUktRLzZrSzFWTktlUXQrK2xiVS9I" +
                "L29IandGc0tPYmk1WUkvOGNaKzFSSnZHRk9rZEhmK3M2K2pIa09MSmFsdU8vWHR2b1ZYdFcyVE92L2NtNmluYkkvY253S3ZY" +
                "bVhKb3dMZmUyZUFMSjlIUUZDaDF4SjZvY1lsR1VzaTlRb25qTWJUU0lOVTZ3RVpDU1djY1U3MVBrOEJveHpYVVYveGU3RGVL" +
                "S0liUU04YUlmcldNQVlRdXFUTHNkQWNFRTg0QmxDN1FUVWVmeGJyZXEremduK3RLaXlBZU9xZUlMS1NoaTVHOXpvK2V6OWlV" +
                "MTd3UHN5NmxOYUYrM3Ara2N0N3FlNmtIdGxHMkhFb1dpTEFhNlZDcVhQWUc3WGVLbzJyVjV5ZVRBPT08L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5ZZW12ak8yZXUyQk5rR2NXSUxtY01XYWtIaGRxaWdtZFBoR2FK" +
                "aDRPUXF3MUFYR3FwNHlzWEhtNE1keEpYbitJbzVBNzVkSUdsdU1rU1RhQTZvWEk2YlFPSTA1aUhTWGt1L2xHVWxMWjg4QmxH" +
                "YnZBM29wbWVZSmRHOTVzN1JPa1FpQmFSdjdNTkNaTDlkTXpPOFBNMjZER2lMU2JXaXpCclhtd3E3bnU2aHRDMThkbXJ1NDgv" +
                "ejNwTG52Q3ZTd3hiU2hmNjdjaTlZeVd0SGRHbG5iTWZ5M2NiU0g1b1RybTJPUkh1S2xOMk5tZGFFREdPMDNuMHNKcVAzVHJC" +
                "bWk3bDJlY29lRk82cGJ6MjU4VXQ5eTREbjBKK1FGQnpsRlIzSS9DQWYyRmxYNGJHYlJXV0YyTHZqQzc4ZWRmSU14YUlNSmhL" +
                "eks5b1VERUxJQVc1R2JXVFE9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
            nazev = "synt_body_selc_na_notafter",
            popis = "dat_prij v +02:00, týž okamžik = notAfter",
            kotvy = "TEST",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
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
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQr" +
                "RENDQXVDZ0F3SUJBZ0lVYnVHbFZKR0kxR0ZLT0NrMERiRm15QzJIdVNjd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkyTVRJeE5qRTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUF1" +
                "MDU0a3Z5VCtyRk1ya01IR002VTA4enAzVEZ6Unl6N2ZmeXpkU3lnOEZlaUZmZWF5U3g0NzlIalo4cGhrK0Noc3V5L3lVZTlG" +
                "VVpWOUF4R2ZTWXdZOHN5MmFBaEp1K0tvVHdPamdxU2pGUGdMdHlHZ0ZPcWJ0My9qWUlvWlhZNUJKRndGN2VrRG5INk1RbEZJ" +
                "bHpUaWdJUVkzZCthVDdWOEJMNUZjMEV5UEhFa0c5T2FwUGZCNjJoZkVkcnNScUF0M0hIUlVZQVJwc0M5SVcxYklYeHJ0MC96" +
                "WTdsczFzWVdTa0YvQnppWStyV2V0MElYbk8wZDBVTkE1SkJYSjdKbk8xanB0YlM1dWs4YXdEUXczVTQ3MFllMkJYS2NpODFs" +
                "OWtid2cwOHorSUduMlU1ZEpqTUVZRGRpbTlVUDZYWkxKNnZodVRuRENuUFZLRkkrZjhXcFFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUmZDbEJUczJWeWJKakFvQkoxWnJSTmdpVk9S" +
                "akFmQmdOVkhTTUVHREFXZ0JUN3BsKzkzR2p1T1lpRlBobDFoRm1sTUlkaDNUQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFBRGZBSkg3UTJyYk8rTlVtY1I0U3l4ZmRlSXJkZU1kWlhxUjF6WnhtZTdlVFF3bHNIM1UralNKVXVHd3cyeWcyLzRs" +
                "OFRhT0NwZXB6UUNlTEdrTmN0NCtBQUxKdWZIckNEZTFVYUxKL2ZNdG93V1g0aDZMY0VIemZkUk1TS29yMG5RQmJxbHZSSnFm" +
                "NE9mQjhzdWlZQmtNcm01NFZjVGprWThzaTJGYmZ5dGZ2NmVUbzFmdUZmM2hEZjV4QUFLeUZQY3ZPSU0zY2pnSkxmNGttQzg2" +
                "aC9WR1A2L0Z5RnFnTHRLUUZidzNZVk5lS3FYYTBnV2lmZlU5S1I2aEZ6a05KN283bXo1TWNmbHExVnZFKzV1Q0krOWFrY281" +
                "T0ZSbFhTcktpNEVHbHJEMTFDSGNoaDlVTkdSS0xSYTVkWDRiMWpBZVpTa3U3UUdCYkxwSTlWUnEyZUU8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT51" +
                "SklPTEljd0VIeGRlTUlrUi9BY1RvQS9nTlNEUjJrV2JWY1d2ZEVPRTZ3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5KcUdVZHlFWU1WbzY1VkIwNFBaNE5HR0M4QUJ1bk5XdVF5dGN5" +
                "YzRuSXlySVgwditxNXEzS21CQTcyMmM4RGhNSzV6SGo4VmsrNXJ4S0tQYkl2WFZsanV6N1U1bWZXRUFIbEUwWmFJUEFoZ3Fz" +
                "dGlsK0NnaGtyZG95a3YwOHYxY0hMQU55aHBldm5EYVpFRjdxaXFCZ2hwSTUxMG5OSnhEM0U5WHF5S080UGc5S3NxOEJLMUFO" +
                "dW5VSFMwQ0E3aWREQjdheEhGN2hocHUrajhSdFhSTW14NlNGU1Q3NE5SM1NqZldoL0lPSjF3TmxnWVl3TVhlOURXOXMvU0JO" +
                "S3BYbXpaMFpPTE1qN0g0NnZEamt6M29tTGVpckVZa1lRZFlGMGJ5WTNEUE13VzJUc3lxbUJhbDNPRk1KZlBWcG84MUtnN2JD" +
                "M2VhakJFMHcwZi9JOUtqM1E9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
                "ZSB4bWxucz0iIj48d3NzZTpSZWZlcmVuY2UgVVJJPSIjU2VjdXJpdHlUb2tlbi0yMzhlNDM4Ny04YWM0LTQxMTAtOGQ5MS05" +
                "ODZhNjJiY2EwN2QiIFZhbHVlVHlwZT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAw" +
                "NDAxLXdzcy14NTA5LXRva2VuLXByb2ZpbGUtMS4wI1g1MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlPjwv" +
                "S2V5SW5mbz48L1NpZ25hdHVyZT48L3dzc2U6U2VjdXJpdHk+PC9zb2FwZW52OkhlYWRlcj48c29hcGVudjpCb2R5IHdzdTpJ" +
                "ZD0iQm9keS03M2UxN2RiOS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIiPjxlZXQ6T2Rwb3ZlZD48ZWV0OkhsYXZpY2th" +
                "IHV1aWRfenByYXZ5PSIzM2E0ZGUxOS0wMjg5LTQ3MzQtYTM4ZC1hYThmYzY5OGNjZTUiIGRhdF9wcmlqPSIyMDI2LTEyLTE2" +
                "VDE2OjE4OjA5KzAyOjAwIi8+PGVldDpQb3R2cnplbmkgcG9rPSJjMDUxNzhiNy02MDM5LTQ4OWUtYWQ1Zi05ODZhNjJiYzFi" +
                "OTEtZmYiIHRlc3Q9InRydWUiLz48L2VldDpPZHBvdmVkPjwvc29hcGVudjpCb2R5Pjwvc29hcGVudjpFbnZlbG9wZT4=",
        ),
        Vektor(
            nazev = "synt_body_selc_po_notafter",
            popis = "dat_prij v +02:00 = notAfter + 1 s",
            kotvy = "TEST",
            pg = "NEOVEREN_PLATNOST",
            produkce = "NEOVEREN_PLATNOST",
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
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQr" +
                "RENDQXVDZ0F3SUJBZ0lVTlQvKzVwcVpnTll6aE9lR2w1T0RobWJtSm1Fd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkyTVRJeE5qRTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFu" +
                "MlI2QTRFa0xxd1lOV2t5SnBBWUpBRVBqeE1JWS90OG10c3owN0JlQ3NxeXhDMzJqaFJ6RDVPTWRqL2NEQVFzbVBxNGNmbEEz" +
                "eVR5YjhKZW9mcTBEN251b0JncmxILzJnaWYzWXZ0ZS9Ec1hVS3p1dEtuN2JSV1lxVWd3b05lUWtrY1FiUGhlc2VUWndxWmQw" +
                "VGtYN3hZa1RDcDh0d01RaWh3dTRtUjVsd2lzMnNBR0hlZ0tueDhzaWp5ZG5yR2FjTUN3bEVUYi9LZmtLOEIyQWxSK2FjT292" +
                "Y0ZKSWpaa2syM1FQaUZPeGdUM1lVQmg3MmtYWTIvSGZ5WUowbzIxWnFKbmZOdGZ3Y2c5S1I0Z292aEpNK2VtQnRGTGhEYXNB" +
                "bGcwcE1vVzYrZlc2TGFpSzh3RTBma0VaMERxVHF5eGd3V3R1WG80NnRVQmo1NFgxSHhDclFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUnNmcC84NytxQUNBOEJaWkFYbGtGQUpiNGc5" +
                "akFmQmdOVkhTTUVHREFXZ0JUN3BsKzkzR2p1T1lpRlBobDFoRm1sTUlkaDNUQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFESGxrMDl6NGN6ZVJQYXpDc2dxQnMwdFlQQzNOOG9BM3R3WnluVVZBMGhCOElZc2Nqb29sajV3OWxYd09xUWl6NFd2" +
                "WDlDRnpxSTh2eHdteUNBb1VQbEJaREV6STdzUTcyZTJmWTFYQVV3MXkyRVBrK2dGSFFQWlMrSXJ3NGt1ZldlR1dpcktRQlVz" +
                "N1VjRnlNYjkyQnBWY0VPaE1vVnlFbmVvUGhJLzZ4ZEp4dE5YL1FDc1phOVQxcHY1bTB4V3BXU09OL1hTUTZIVkJQeTVISTkz" +
                "OENEK2l2Nkd2REI3bzB3YkEwTDFhbTk0by9qUXBMRURCL2h6azk4VmQ5TnVwSmlNbTRDZXk1a2dGdDFvZkd5ak02cmlIeDdS" +
                "Mmx5WjRJeWh1cFc2SkQ2Vm5Xd2k3aDV4ODdQb0NmNXRqY3JNS1BVcEtFR0xTSzAweDdmd1Y4elZhT1I8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5J" +
                "SFN1T3M3NlF4SzlGeUtZdTVmcUhNcUZTN1A5elhZYTVzWEhJVG4yYXZvPTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5qWklMaFN2OVlHVGpjckduMkxkYUtDRmhaY1lHL043L01GeFIx" +
                "cjl1cEJvRUVyY0o0Rk02ZmNYcmZLRlhxWGlFeGRJYnhLNFZxK0RySmZza24zOS9xWmwxUjNxVGl1Y0dqdVpMNWVRYWNUR1dY" +
                "V1c5KzZiWXV5Q0toUTNTR05JbXVKNmhoaU4xalMrK2g0QW4wbm9kYUV4SGFIOFVlSDM0eHJqL1ZuOWRjbHVpNTRadzVWdm5E" +
                "aE5BUSsyTkIyY0dwQVhxYndGUWlUMjRLQUV4Sm40K2RGeDJSbDc4Rk1nSEEvWFVxYkhjWFpWaVV6aktkSFZUK2U3RElxbVh6" +
                "SHhKTzFzdHpGcU1FQlhsUTFXL0Z0dllLQy9LWUhRTGNDZ2ZZZHg2bjAwMkVzY3pTNEVKMi8rNG41WG1lZGlVbTVXaDZlT2Q1" +
                "ODRYTDllN3VYNXVHRlFuaFE9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
                "ZSB4bWxucz0iIj48d3NzZTpSZWZlcmVuY2UgVVJJPSIjU2VjdXJpdHlUb2tlbi0yMzhlNDM4Ny04YWM0LTQxMTAtOGQ5MS05" +
                "ODZhNjJiY2EwN2QiIFZhbHVlVHlwZT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAw" +
                "NDAxLXdzcy14NTA5LXRva2VuLXByb2ZpbGUtMS4wI1g1MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlPjwv" +
                "S2V5SW5mbz48L1NpZ25hdHVyZT48L3dzc2U6U2VjdXJpdHk+PC9zb2FwZW52OkhlYWRlcj48c29hcGVudjpCb2R5IHdzdTpJ" +
                "ZD0iQm9keS03M2UxN2RiOS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIiPjxlZXQ6T2Rwb3ZlZD48ZWV0OkhsYXZpY2th" +
                "IHV1aWRfenByYXZ5PSIzM2E0ZGUxOS0wMjg5LTQ3MzQtYTM4ZC1hYThmYzY5OGNjZTUiIGRhdF9wcmlqPSIyMDI2LTEyLTE2" +
                "VDE2OjE4OjEwKzAyOjAwIi8+PGVldDpQb3R2cnplbmkgcG9rPSJjMDUxNzhiNy02MDM5LTQ4OWUtYWQ1Zi05ODZhNjJiYzFi" +
                "OTEtZmYiIHRlc3Q9InRydWUiLz48L2VldDpPZHBvdmVkPjwvc29hcGVudjpCb2R5Pjwvc29hcGVudjpFbnZlbG9wZT4=",
        ),
        Vektor(
            nazev = "synt_body_utc_na_notbefore",
            popis = "dat_prij se zónou Z = notBefore",
            kotvy = "TEST",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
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
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQr" +
                "RENDQXVDZ0F3SUJBZ0lVTXp2aFl6NkpYMG1jQ25vS1loSk9sRTRiVWZrd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1USXhOakUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFs" +
                "YnorNlFLb1hvQXZEZUZjNHcwTVVnUEVLYituUWlyV2k5SW5qWVhzOGlGd3RYUGxvOUNCQUM3UlhXektjOW1LOHkzdzk1QWlK" +
                "U0VDbFBoRmxUWE00YTBZSG5qTjZaMkpDa1lXejl3bWZNM2xlOStyQ0pWTHJjNTNwd1pCKzVyY3VTbEM1RkFBclZ0SEZ2eGd2" +
                "QkNoZnlleStPUmRoa052aDhuOEg3M3JRTDBoVnJNUmFGQ0ZvbmhZUlNOVDBMb1h6b1BxM2hvMHNhT2ppaXhXNHN3N1lZcXNQ" +
                "RGx2VzVVcmRwN0d4K2JRNDc5MW5la0JrcDhoK0R5a25idmxoamJWWnRrZ0pKbmVLS3AzajR3NG5lZUpIdHpza2JrVDRsT2cx" +
                "aEdvenFGN3ZBejQrODlxVUVrRGpjQjNJSmJmRkUzM2VNUVVrdVg3V0JrTDJJa1VHblVHaVFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUWp1emt2K09DSFVlWUVjcU1wdGNIK0VYN0hM" +
                "akFmQmdOVkhTTUVHREFXZ0JUN3BsKzkzR2p1T1lpRlBobDFoRm1sTUlkaDNUQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFESkJZZFRkTXY4NTJ4MG1OWlRTV1VxKzYyU3VnUFdaRkZpUGRqYlIrR3R3MW9jRVQ3QnFPNmE2dmgrRmJ4UEE2TkVP" +
                "VVIxZThGc0RLeXJWK3RVelFpS2xwQUgzZzZzQTlCU1lYSTJBeHUwemRVZnhISGZkMWFaS3lHRTJ0VncwcTcrSjVyTDRxYzJ4" +
                "M0hRM0NxbkltcDNRUXUyVXkwaU9JK0IrSTJhYVdZQ2dKeGR0N2wxQmh6eUM5d1pvZ1d3dWZMWmE1eEVud0FqSVlFYy9Id1Ez" +
                "eXord1hNOXJLVWNrZDg3TG90T2Z1L1J4U3NmMkJ2cXN4VTEzbjdKaUNBZFNoeStmbXdvT2tBRUNMb095bkVwdjBXT0FnN3hj" +
                "WE9wU3A3anpiZ05CR1drUnZxMDQrRTJEano1U3hoelo4WmJndHg3SStndno5OXlHTnRJVitzbFRKTjQ8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5O" +
                "aXM4a0g1a0pISFViWXlQOXJnUjJ0Z3JibHlCSmxkRW9RSms4c1pzYiswPTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5aUmVNSU5jUlljcDllcURTNTVIR2FVQjR6dzVPbjhBTnFwcWNm" +
                "VEV1bGVBQkx6bVpic1B4ZU1rZVl5T0NrdXcrZmpEWTRwNGY5TFU5WWMzNGI1TlNGdHkwcFdTTUFsSHd2eFFwU016SGRvdTRa" +
                "azdLQTRtUlhxSDZhS1FDaTE0a2lCd2JyS2FuN0FMclYrUzFDL3VyN3VIT1l0dWJjYWhtMndFcVMvc0tBaFhTbWg4QXNWMVoz" +
                "akNCV0xaMVFJNmdsc1A4OXRsUHVwcjRxaHZKaUd6cjJVeHg2R1BTcnF1NlVrZ3FtNEt2SE92eTZLbFNxYVZmMURjVlNPUG90" +
                "N0Z0KzBuRERJdUlBVmIvWm40VjVHcWhtOUMybWxic2JQZ1FZbnNaNUttTXZKMUU1Rk03dGdKdlZHbHhFWjQ4VXlOdWlUYita" +
                "bXpJNkg4eHJHVGUxL2VudEE9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
                "ZSB4bWxucz0iIj48d3NzZTpSZWZlcmVuY2UgVVJJPSIjU2VjdXJpdHlUb2tlbi0yMzhlNDM4Ny04YWM0LTQxMTAtOGQ5MS05" +
                "ODZhNjJiY2EwN2QiIFZhbHVlVHlwZT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAw" +
                "NDAxLXdzcy14NTA5LXRva2VuLXByb2ZpbGUtMS4wI1g1MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlPjwv" +
                "S2V5SW5mbz48L1NpZ25hdHVyZT48L3dzc2U6U2VjdXJpdHk+PC9zb2FwZW52OkhlYWRlcj48c29hcGVudjpCb2R5IHdzdTpJ" +
                "ZD0iQm9keS03M2UxN2RiOS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIiPjxlZXQ6T2Rwb3ZlZD48ZWV0OkhsYXZpY2th" +
                "IHV1aWRfenByYXZ5PSIzM2E0ZGUxOS0wMjg5LTQ3MzQtYTM4ZC1hYThmYzY5OGNjZTUiIGRhdF9wcmlqPSIyMDI2LTEyLTE2" +
                "VDE0OjE4OjA5WiIvPjxlZXQ6UG90dnJ6ZW5pIHBvaz0iYzA1MTc4YjctNjAzOS00ODllLWFkNWYtOTg2YTYyYmMxYjkxLWZm" +
                "IiB0ZXN0PSJ0cnVlIi8+PC9lZXQ6T2Rwb3ZlZD48L3NvYXBlbnY6Qm9keT48L3NvYXBlbnY6RW52ZWxvcGU+",
        ),
        Vektor(
            nazev = "synt_body_utc_pred_notbefore",
            popis = "dat_prij se zónou Z = notBefore − 1 s",
            kotvy = "TEST",
            pg = "NEOVEREN_PLATNOST",
            produkce = "NEOVEREN_PLATNOST",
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
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQr" +
                "RENDQXVDZ0F3SUJBZ0lVUzdYQjc0bGtMejIrK0lrTzBmdlJhOXpqVjRjd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1USXhOakUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFw" +
                "ckExQ2plOHlETEp3N2g4ZkJBZ0M5UEdVaURhVmxPT0hPSjdQUlJEcEVWLy9RQTJZVU1JS09oQWJjTXJLdHFsU1h2WDZZVEc4" +
                "WHZDWmxJQVBQRVMrZFZ5SWI4ek55L1ZKSFMzSVhqUlhQZVoxS3oySVpxUS9Na1JjSjM4a29mYm9iT211aDhLT2d5TUtuQjJC" +
                "SU4rUDI0Z0NrVGhkRDI2amNoamF5YU0rMngxd2J2b0p0TXZpTkZWUzJJN1dsOUZYdjRGSmlKNXM3SVRvM0tSRmUwSnBTdWY2" +
                "aWN4T1hESW55YzVLNlBHNmNIa2txUk5idi9YVjdLMHVST0M4bVI2blBsRmVtTEk3TFBCOGVTU1ZLUnlHTmlIa20rRWhxZStj" +
                "c0F3bTlscS8yNG9TM1BGT2NiT3FhaWs0UElQV2gxcFBzbG9xMElOSEVINlRpdnlXczg3dHdJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCVHhYU2h6YVIyUjFVTmg3SkNkSmxCaTRieVpv" +
                "ekFmQmdOVkhTTUVHREFXZ0JUN3BsKzkzR2p1T1lpRlBobDFoRm1sTUlkaDNUQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFDd0FiM29GejFueDdNdDhkRUlZLzlDYWgydXFVS093amEyR3AvbDc2MFpGelRmVGptd3k4MWpRYWY0Z0FibW1XSVhw" +
                "RGdVN3ZMaVdjZWd3YlF1bDdFY2RSK0IzSUxmMW1xNHd0NXlLdDZHdXI0UlBTNTNiTnh3cXY4UU9DSzRxak9jYXFwV0xkdDFk" +
                "WTc0Z2JpT0grbHhtNFhPdHkzbDdRbzB0UlVqRDUwMVVTYjlqUnRHaFFiWGlkaFFMaE9pRHpCMWZseFZzQUc2Q0dGTnVCZVVN" +
                "UlIydmRBQnJscWNyQm5Sd3JyZUp0ZXVEeitnbElQbWYvWGR2YzgrL0czN0QwdlNKemRRcGtjbWNiOE5PdDhYdWR1SDJKSWJQ" +
                "UEg1NEp5OUkvRXQyL2VDOXNaUTE3NkwzOFQ3RlRWREtCbUtrODRQWC9RVVk5Rm5aYUh4cDJtbzUyZk48L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT52" +
                "d0loVm44VW5vZzliQjRhVXRLZWdLZENYcVNSeTJpRFFSQ0dpRjVLYXdNPTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5Jb1pzMTAyTWtFSDZMN1J6eVpYTmhnUEs4cFdjREFPbW1obThv" +
                "RW9XMXJWd3ZVUEtOQ3RMSHkxSlZqYS9YZjhHb3VUM3oxVmJuSHpmSTUrU2RhQytrTUNodzRZengxdmhZelY4enpjcU5Xdnpv" +
                "R1dsMHNGMlZYVi9KeFJqZklQd08vQXFlNFdkcmJaNVF1NlVYUTJ0UGlSeUZ5TDliV2VuYm1MNDNlUm1VVTVFM1V4R3VmSTJI" +
                "VGdSVDg2UFdTdGdYSVNWVWU5dkZpVlltVStwTFNkMXZNbGtaMVIvZVIxQ2xEQ09MKzdtSnNhcEQ1dmczcmE5cjB1YW9iNVpR" +
                "ODNvSWt2MXJWSjZ2NEdwM203bE5FVGZVMzdJSENTZTBsa2cySEFFZjRXd1c4ZnJrdTZSeEZvMkFBYk4vMk83cDNkUWdQd1Rn" +
                "K2ltakdKaG4xcnd3YW9nT1E9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
                "ZSB4bWxucz0iIj48d3NzZTpSZWZlcmVuY2UgVVJJPSIjU2VjdXJpdHlUb2tlbi0yMzhlNDM4Ny04YWM0LTQxMTAtOGQ5MS05" +
                "ODZhNjJiY2EwN2QiIFZhbHVlVHlwZT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAw" +
                "NDAxLXdzcy14NTA5LXRva2VuLXByb2ZpbGUtMS4wI1g1MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlPjwv" +
                "S2V5SW5mbz48L1NpZ25hdHVyZT48L3dzc2U6U2VjdXJpdHk+PC9zb2FwZW52OkhlYWRlcj48c29hcGVudjpCb2R5IHdzdTpJ" +
                "ZD0iQm9keS03M2UxN2RiOS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIiPjxlZXQ6T2Rwb3ZlZD48ZWV0OkhsYXZpY2th" +
                "IHV1aWRfenByYXZ5PSIzM2E0ZGUxOS0wMjg5LTQ3MzQtYTM4ZC1hYThmYzY5OGNjZTUiIGRhdF9wcmlqPSIyMDI2LTEyLTE2" +
                "VDE0OjE4OjA4WiIvPjxlZXQ6UG90dnJ6ZW5pIHBvaz0iYzA1MTc4YjctNjAzOS00ODllLWFkNWYtOTg2YTYyYmMxYjkxLWZm" +
                "IiB0ZXN0PSJ0cnVlIi8+PC9lZXQ6T2Rwb3ZlZD48L3NvYXBlbnY6Qm9keT48L3NvYXBlbnY6RW52ZWxvcGU+",
        ),
        Vektor(
            nazev = "synt_body_zlomek_na_notafter",
            popis = "dat_prij notAfter + 0,999 s: zlomek se zahodí (celé sekundy)",
            kotvy = "TEST",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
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
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQr" +
                "RENDQXVDZ0F3SUJBZ0lVYU5nSk5qeWtpZXluREdXelVaMUU2Wm96L2VZd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkyTVRJeE5qRTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUF2" +
                "WEdvZURtMW40SDBIVnM4UWNMSTg2Z0NMSHdoRng5ZTN0UCtBSDBLcmg0SG9ZSUR6aFg1QjVrQ3Z1RnlUeTBBenlkVExlOVRI" +
                "SXZQY0JqMVdpZHBqU2U2SFlMb1FJVG1wM20vRjJad2NYdEtwLzduV0w4UXlJdGZKblc1THAybkZqQmlHSU8wd2tqS0dNZmpy" +
                "QlFldjF2RHdTWEtoRkR0NlFJclVuUExWN2E2SlV2MkgrQTNvMHZZM1hjOTVBWFZGM3VmalR2SE10N05IeEhReC9FVUJRdW9O" +
                "REZOVW91NCsySFRZbk9sbzNsRzJ6K3lZcXIzbjRsZzRzVTJmR2RaOStPTjlWVEEvcWxmQmZpRThyaWpIcjVPcTJUOStGRGVG" +
                "QWFZQ3BCVnZMcVFwZVVQZmxCOFZCd2NvZDhBNzVIYnppTFRkVzlSK0JndXYwelhtaHBtb1FJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUnpyZmNVbnZjUlFWUVcrUTZzbzVFOG0zd1VS" +
                "ekFmQmdOVkhTTUVHREFXZ0JUN3BsKzkzR2p1T1lpRlBobDFoRm1sTUlkaDNUQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFBKzdnclVRY1AreFFxcUhoWUdKWHRlVWhHYlVBZlo4cVhJTTlhZWJ5SEpRQ3pLcXI3YythSUlQZGIxajhZNWhFTmdR" +
                "aGE4NlBhb1loaEZaR2EvcFpncnk1ZStXMEJvaEYxRnNqWTlhcU5QZm4vWkR0WWtSRDJXRkdFajRmVjFwN3lYS2ZRL1pjU2hq" +
                "cXQrQWtvazFkekcwSGFRbzdibWFZUVArbHloV0pZcWVnRnRQdldPWDNjK1JydGhoT0F6Y20vWnpGQzJXRnVJQlA1ejI1TURV" +
                "ZjdEa3NqejZGTUVySlJTeGd6T2JMc2hJSlNaR1RWZXp1aWNBTWw5RkJibmgrL2pVb2VtVldSL0R1dHdpQ0E4M2krd1l5azFR" +
                "UUNVQTNGNkdqSnVkTDRBUmtRcXh5eHZqODk4ekdOMEZpdHc5ZGRBMHlvS1lzWDhCYnJnOU4xeWdJL2k8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5C" +
                "T2JhVUxIQVBQUW9BWmh3TkkxeEJnOWduMlZZTit5bk5mTkUwZjYxMEhJPTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5sWGNSYnhVeHBIMEQ3L1ZEUFZ0Z0ExdlBoaURoT0daaEV1VWN4" +
                "WlVLNEV0QjJHR0I3WFQ0NzlPVko3czZpQXQ1YVBxYllMMnJ5VFFndmQyV2dEWm5QcFE3anFMOG5hVWZBN3Z3NUMvL1FYQjVG" +
                "L1dSMXlZYUVoQ1NvZSsyOHJ5c0g1M0RVRmN6eVlpQWVscUJKRmZyaDduZnFjZG8zRVRpNmFQQ2Y2V2dhc1ZkRm5mS3VROEpl" +
                "QjJCZnMwTDB3Q1dPa2xueDl5Ry9pejIwWHY0dTlxYkROVFlJQ3J0aytXUmQ2RVdQYTBBQUlTMkZicm1XblFLQTBmeUhMVHZM" +
                "SU83ZVVQcStXOXk2aXE2L3NsdU5xSzB5cHBqVnVBdk1ON0RUenBneEFNbWVaek9nY2lGcVdRdXlJODAyeEtEVWhmRFd6aThM" +
                "aW9Kd1ZvY3B3RmR0NXowWlE9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
                "ZSB4bWxucz0iIj48d3NzZTpSZWZlcmVuY2UgVVJJPSIjU2VjdXJpdHlUb2tlbi0yMzhlNDM4Ny04YWM0LTQxMTAtOGQ5MS05" +
                "ODZhNjJiY2EwN2QiIFZhbHVlVHlwZT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAw" +
                "NDAxLXdzcy14NTA5LXRva2VuLXByb2ZpbGUtMS4wI1g1MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlPjwv" +
                "S2V5SW5mbz48L1NpZ25hdHVyZT48L3dzc2U6U2VjdXJpdHk+PC9zb2FwZW52OkhlYWRlcj48c29hcGVudjpCb2R5IHdzdTpJ" +
                "ZD0iQm9keS03M2UxN2RiOS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIiPjxlZXQ6T2Rwb3ZlZD48ZWV0OkhsYXZpY2th" +
                "IHV1aWRfenByYXZ5PSIzM2E0ZGUxOS0wMjg5LTQ3MzQtYTM4ZC1hYThmYzY5OGNjZTUiIGRhdF9wcmlqPSIyMDI2LTEyLTE2" +
                "VDE1OjE4OjA5Ljk5OSswMTowMCIvPjxlZXQ6UG90dnJ6ZW5pIHBvaz0iYzA1MTc4YjctNjAzOS00ODllLWFkNWYtOTg2YTYy" +
                "YmMxYjkxLWZmIiB0ZXN0PSJ0cnVlIi8+PC9lZXQ6T2Rwb3ZlZD48L3NvYXBlbnY6Qm9keT48L3NvYXBlbnY6RW52ZWxvcGU+",
        ),
        Vektor(
            nazev = "synt_body_letni_cas",
            popis = "dat_prij v letním čase (+02:00) uvnitř platnosti",
            kotvy = "TEST",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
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
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQr" +
                "RENDQXVDZ0F3SUJBZ0lVVlYrVUdoVXVnWXlBczNEZ0FLUGtEaE5qbnhvd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUE0" +
                "QS9pUTNIcDN4OVhMV0MrdnYzTTRMeG55SG43RXo1S1J1Vkp2bXRkaTR3c1FvNjg4RDIwbGpJanVyY0ZxZGI3aWZsLzUrYTFZ" +
                "Y01hOEx6cmlTdVM3OHR5a29zZEpiODl5a0YrZFpFeW5jZlRQSjFiTHBCaVgvWVQrRFpjMlk1MUdCUHJOYkdONDRybW1ISGlD" +
                "b2h2K3FLb3FpdU44WnAvZ0RVVzNwalUwU0IzN1BqZmFyYUNNRkRnTmNTV1ZpWnVIZ01TeENabEpJaFVPUFA5dVJvbTl1cDly" +
                "OEkvaHJNVUw4cmN0Qnd5Q3lsZHU2TmlRQWVZMmRVVStVV0pvWGxqRFRTK1NqTlJMR0pGVm9FdGd6YnNYNkEya1hidWJ1S2FW" +
                "T3FETU5HNURXeXpkVmk4dDN2TUUzaDhoZTgzV3dTbVpjc1ZicnBTWVFvRmFHbkFKVUMzVXdJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCVGtHSldORWZlT28wVUhObGo5M2UrTGFwZGRL" +
                "VEFmQmdOVkhTTUVHREFXZ0JUN3BsKzkzR2p1T1lpRlBobDFoRm1sTUlkaDNUQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFDYlBEZm5WdG9sYmh5aWcxcWlPQWV6RTVPOEdwTGpOend5WDArOGRuMDIwc2pOK1RuTDFLa2xwak9ZQ2Q1UkZzOWJv" +
                "emZDUGpzdFFxZGlWN2M3S0tmZVpjZHVsb05oTVFZNU1yaFRTd1JPZnNPOHdiQTliUVRvaFZpbE1zeU56aGFNZEh5ZGcyTS9t" +
                "cU90MlFudlZtazBDV05BSFN1UmZpMVRuay85c1laeXB6S2RnaWo3WDNqRHYrVlJtNFJmWXM1blhFTU5kWGJ2dHFxaitLY2FC" +
                "Yk1QSGpFZFhqM0lJSTk3bEpmUExyakhjMmpacmFkWVdRQmRsd2JZd1lsSGUwYndwTG9TbW1SRGY4eWRGSktnUE5zSDIxanRy" +
                "TUZjUEdoYmhka3U3TnlQbkM2YzZmRjJMYTN4WWV3dW0wbFQyRTk4alJQS1FHZVozZ0NyK1had1Znd0I8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT43" +
                "QU9TeVBxWjRGck1qSGwrVHZnditSbHpQMmJBNFBydytrZjA0K2xMRkMwPTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5FdlRLMUd2QXVlb1lJRXpPdmNES2Z3blpqQ2h3c0ZZUVJ5WE11" +
                "MVFaMlU4MW1HRkhCKzRobVFPSk1tQ0R3LzZaamNGTWpaNDR4cXFYRzU3RlRjZVhSSlpUTDJVSS9GVWpOOHE2TWw2LzhpYkFw" +
                "MVNTTU5lMFIyZnZHemVFcjQxdDlpUk0vK2VLWmxLaUN1YW9Gb0JNRmVBbmNiS3J1MXNIMkpvUm9xcXMydUpaK0MvQllwaVQy" +
                "MWd5YzZRaVhuSUdubWNXcVo2eGtOczdQeTdmQTJWZUI3MEJacGhCak9ucTA0YVhqeXlIb2tjUmNudE1rYi9nckpEOVN3QjM1" +
                "OTZGYVFwcm80Zmk0VmZzNnBUOXROSksybnJLcjNvN1YxdEl0TE9wNjZaQSt2VjhuQ3dtMm9MTzJPUmJwTzZiamlvRWxlNjRS" +
                "aGdWekpHdnBXbS9WMGw3VGc9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
                "ZSB4bWxucz0iIj48d3NzZTpSZWZlcmVuY2UgVVJJPSIjU2VjdXJpdHlUb2tlbi0yMzhlNDM4Ny04YWM0LTQxMTAtOGQ5MS05" +
                "ODZhNjJiY2EwN2QiIFZhbHVlVHlwZT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAw" +
                "NDAxLXdzcy14NTA5LXRva2VuLXByb2ZpbGUtMS4wI1g1MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlPjwv" +
                "S2V5SW5mbz48L1NpZ25hdHVyZT48L3dzc2U6U2VjdXJpdHk+PC9zb2FwZW52OkhlYWRlcj48c29hcGVudjpCb2R5IHdzdTpJ" +
                "ZD0iQm9keS03M2UxN2RiOS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIiPjxlZXQ6T2Rwb3ZlZD48ZWV0OkhsYXZpY2th" +
                "IHV1aWRfenByYXZ5PSIzM2E0ZGUxOS0wMjg5LTQ3MzQtYTM4ZC1hYThmYzY5OGNjZTUiIGRhdF9wcmlqPSIyMDI2LTA3LTAx" +
                "VDEyOjAwOjAwKzAyOjAwIi8+PGVldDpQb3R2cnplbmkgcG9rPSJjMDUxNzhiNy02MDM5LTQ4OWUtYWQ1Zi05ODZhNjJiYzFi" +
                "OTEtZmYiIHRlc3Q9InRydWUiLz48L2VldDpPZHBvdmVkPjwvc29hcGVudjpCb2R5Pjwvc29hcGVudjpFbnZlbG9wZT4=",
        ),
        Vektor(
            nazev = "synt_body_dat_prij_chybi",
            popis = "podepsané Body bez dat_prij",
            kotvy = "TEST",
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
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQr" +
                "RENDQXVDZ0F3SUJBZ0lVTHg3TytVdUNmN29iUFZQQkJNTndNeDRjQ09jd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUF2" +
                "WWJ1ZFQrQjJwbVZ3dU5YOXhjeldRY1BLajJ5MmhXWFlxZFhVYnZMd0xlUFpibXo2cWhpWVdOM2hZY3ltaVB3UHVHY1Y1bVZn" +
                "UGZKeEMvMzB5VFZyZCt2QkdLbDU4V3lVSVJjc2E2SHpYaHN4STdNd2lTZ3Bja0c1RXFxOGJjNGg5MU11OW9oRFFqa2Iyb3F0" +
                "RXlsZjBTTmZ1Z01oRmV5S0FvcTJWd3hTQzlmMmdCUXpkdTE3K2JPNWJXM2RWS3ZkODNJeVp1bGlSQjRndGVQSTlpQUFleENo" +
                "ZTdJdERrV1pqd3pJZGwyaVV1RS80MnNYK3FoRGJWZlRzSkFQamM5bXp4Mzk1c0wrWkRlUjl4MDZ5TkFjcTJ4VENnWTcydlJu" +
                "dVJwbit6Tk56N0tVZzhvbkhXOU1aVFhKdVpETW5RTDVjTnJObkFrWFdBYW1TVENCb3lxSFFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCVEl0N2J6SnNCUEFrUCt4OG9WREo2Vk84Q05y" +
                "ekFmQmdOVkhTTUVHREFXZ0JUN3BsKzkzR2p1T1lpRlBobDFoRm1sTUlkaDNUQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFBUENsR3NUYTFVSnZYRVVMNWVvQTA3S096WmM5YmI2NXBmWnNBMHp3Vno3OE5PZk1OckRBYjVqUUIvTTlvQU1JMGc4" +
                "L29oKzE1b2t2L216NGxuTVV6VnhXL1ZGMlp2ZUN5bzl5dDVZM3BtUFdIQWppL25aVmxPZ2pFcWo2bVNLNVFjSXVPRFNtallX" +
                "Y3BBdktpcVE3T0JuYXFpdHVpQzE5SHVPcWc4d2JIK0FyK0U5cjBicml3S1B0R2J4VU1HMkphM0ZVRjQxLzV3WGJTNGZBeTda" +
                "MldQM243dEdNNE1VTThyK2VYakpNcTYrMDNmM1BoOXdGcEJhR0Y3U2ZpZCtFYVVoL1NBY0NuZDJKZjg5dG5PRUtkbTB0TjEz" +
                "OTBLb1RjYnhzM1B3RmUyWm9EbytVZGlPdjNQdFdwVTJvbUJIU2FsSHk3cGdLaE5VMEpsZ1hpT0dUYlU8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5P" +
                "b2liY3R3c1AxVjVIcXNTaVFrNEJLdHMxMlFYMWRJQ2I2NzZaYnFnYndFPTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5SWE5FdzBwYktFMlQ3Tm5sam1ZVzFKa2w2ZXhoRFE3QmhDMzg4" +
                "b1hnL1MyRG9WNS80M0pjaUVzQVBVbTdvTUxqdldOb09Ja21RRm1wT1AwTU41TFB4cWdwRmtZaTRSdW13QlhzbWZxSHJBZi9B" +
                "ekpKVVBYenRtaTZuREJZMjZnYjJiOWZnRVlOU0RXZkNUWW94Yi96UktWdzh4YW5ZUVU0WHlrZmVpYVpLc3V0YmR4eExnNFNK" +
                "NENxeDlwRTBpUkkvc1RDWnZCVVRxazRMaG1JMjVPcnBOSWRtVS9nQXJrakdwNzg3aEdmZW8yU2VzSCt1TVd0c2FtYWlCZDJT" +
                "NmN2YWpUVlhEaVNEZDNaNHJpQ25XbmpXZDR2dGJxS3V3RXZTMlp6dDN6cnNrZ2pSVHJDR3pUVGU3Ymg1b2ZhQVRhWEZRTUJu" +
                "MWFmTlpHSnFaUjQzQ3kyZXc9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
                "ZSB4bWxucz0iIj48d3NzZTpSZWZlcmVuY2UgVVJJPSIjU2VjdXJpdHlUb2tlbi0yMzhlNDM4Ny04YWM0LTQxMTAtOGQ5MS05" +
                "ODZhNjJiY2EwN2QiIFZhbHVlVHlwZT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAw" +
                "NDAxLXdzcy14NTA5LXRva2VuLXByb2ZpbGUtMS4wI1g1MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlPjwv" +
                "S2V5SW5mbz48L1NpZ25hdHVyZT48L3dzc2U6U2VjdXJpdHk+PC9zb2FwZW52OkhlYWRlcj48c29hcGVudjpCb2R5IHdzdTpJ" +
                "ZD0iQm9keS03M2UxN2RiOS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIiPjxlZXQ6T2Rwb3ZlZD48ZWV0OkhsYXZpY2th" +
                "IHV1aWRfenByYXZ5PSIzM2E0ZGUxOS0wMjg5LTQ3MzQtYTM4ZC1hYThmYzY5OGNjZTUiLz48ZWV0OlBvdHZyemVuaSBwb2s9" +
                "ImMwNTE3OGI3LTYwMzktNDg5ZS1hZDVmLTk4NmE2MmJjMWI5MS1mZiIgdGVzdD0idHJ1ZSIvPjwvZWV0Ok9kcG92ZWQ+PC9z" +
                "b2FwZW52OkJvZHk+PC9zb2FwZW52OkVudmVsb3BlPg==",
        ),
        Vektor(
            nazev = "synt_body_dat_prij_bez_zony",
            popis = "dat_prij bez časové zóny",
            kotvy = "TEST",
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
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQr" +
                "RENDQXVDZ0F3SUJBZ0lVUkVUbjEyOXZqL2ROYkowTDZwbGxLemNHelA4d0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUF2" +
                "WDl5TnFTOTRwcGViWWpIOFZCRkk5eXVHNGV3SmRySFBUSGhiMmxPb2N4eXg4UE1hTy95a1hpbE52LzdyQXM4K281Y2pzN2VS" +
                "K3dGTmdFVFNoVVhkVERtaDFYQTRrcjRBYm5FOXJJZzQwZlozR0hoN1FkTE5md01RTmFqTXYzQjRHdmI3Q3FhdlRiRjVpV2po" +
                "cnMzM1NyZ1FXdkhoV1lObGNLeXY1SjhZQTRZc01xWElsZXdsY0dvblROLzN2eGVLdlRXZUxDL0lJMlBuQStCOXZqczBSZGJP" +
                "WkN6NVlncGpCK1ZSRGg5Y0tvb3JPK1ljemdxbHN1Sjlad2lqRHFnenBrc3FuOUlsYnpnN2lpUlRxUEF6cUdJT1ZpSXlCR1Fo" +
                "QnhTYXFjWDlYcC9VaTRjVldLZVVDNlpEVWx3VzhYekJwSFlvb0hrdXBFT1NQRzUvTjdNbndJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUWZtTzZkaXhzZk5Lamk2NWxKbWo4M2kxYVRI" +
                "ekFmQmdOVkhTTUVHREFXZ0JUN3BsKzkzR2p1T1lpRlBobDFoRm1sTUlkaDNUQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFCREwxYXFPWFgrRnVRTy9oYU9wUXFWYjJOcE0raktQKzlXdjBPQ1diNktHRStSSkt6ZWVFRml6SGJzQkFqbmk3TXQ1" +
                "VVk0ajhPNG16V05uNE1SWXlTdGU1dkpoMVFyL1pUNVhwZ2Z0MUNzcklnZWNrYUJIUlVhWXJCTlh3eFBTMGFzOEdZY0NaMHdh" +
                "QkRDNUd6UUpsYzJtVkZINTRoZnVnWFlpSHd3SWhVWHFmVU9VZktvYUZVbEVXZ1ZpUzdkYU44NDdVaFR1cW9iWFIrSW5malZX" +
                "d2k2Q3NVenE0aE1aSkdWcTdnSFhyMExoaHVpdHdkL2lhYWlIN3daRjlzRkxYSWNrNjBIS1JQZko5NjlmQWRNL2t4SjAwaml5" +
                "MHkwYnNRMGtFdytmWnV2VXJEeWNjL09YV1ppN1lySHFSOWhFWkRsUUZ6bEphRWVNaG5JWTg1cWRMRkY8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT4z" +
                "VDRRY3lIdkZUMDhObWtvRitwMnNjV0RUWGtQZ1ZEbUR6RW00RTJ5U1Y0PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5KWE9OaWZRaTVPelpMMVFMMWdYcGZ3YWFhdjFEcUJzczUzcVJr" +
                "SXlTQStxOUZURHNob1NGVEZadHB1SWk1VDNkS20weHI5enVVbFg0T3RvRzFETWlWT1pSdWtDZmlHYkx0RWV4UTBZaDFwbjAy" +
                "b1RhaFpxKzFBWGNsUCt0MlN3YVhkUm9wWUYrdUw1T0dVQ1ZXRkwrSkRqbXFzRjFoVGpmTTZ3aFFFSWxod3ZXYnJWeU1DaDlK" +
                "QjFlQW5kMVBnLzBzcUo1V1dyaTNTSWt6WWpWZDRMYTRnUDJNeUtBc3FaaVBYcVV1R1M2Njh6MjkzZjVNWE5SRkhEMktMdXR1" +
                "eGhpOWRlcG94QVh3RXZjL0xqWFJzWkhzN1F4OEUyYzdpanMzWUFOZ2llTjd1T3NHbHVRNnk0eXJ6MkdYM0tnTVBOemFHSExo" +
                "bE5zeWlZdGN0YjZkblZzRlE9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
                "ZSB4bWxucz0iIj48d3NzZTpSZWZlcmVuY2UgVVJJPSIjU2VjdXJpdHlUb2tlbi0yMzhlNDM4Ny04YWM0LTQxMTAtOGQ5MS05" +
                "ODZhNjJiY2EwN2QiIFZhbHVlVHlwZT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAw" +
                "NDAxLXdzcy14NTA5LXRva2VuLXByb2ZpbGUtMS4wI1g1MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlPjwv" +
                "S2V5SW5mbz48L1NpZ25hdHVyZT48L3dzc2U6U2VjdXJpdHk+PC9zb2FwZW52OkhlYWRlcj48c29hcGVudjpCb2R5IHdzdTpJ" +
                "ZD0iQm9keS03M2UxN2RiOS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIiPjxlZXQ6T2Rwb3ZlZD48ZWV0OkhsYXZpY2th" +
                "IHV1aWRfenByYXZ5PSIzM2E0ZGUxOS0wMjg5LTQ3MzQtYTM4ZC1hYThmYzY5OGNjZTUiIGRhdF9wcmlqPSIyMDI2LTEyLTE2" +
                "VDE1OjE4OjA5Ii8+PGVldDpQb3R2cnplbmkgcG9rPSJjMDUxNzhiNy02MDM5LTQ4OWUtYWQ1Zi05ODZhNjJiYzFiOTEtZmYi" +
                "IHRlc3Q9InRydWUiLz48L2VldDpPZHBvdmVkPjwvc29hcGVudjpCb2R5Pjwvc29hcGVudjpFbnZlbG9wZT4=",
        ),
        Vektor(
            nazev = "synt_body_dat_prij_2100",
            popis = "dat_prij 2100-01-01T00:00Z (mimo věrohodný rozsah)",
            kotvy = "TEST",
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
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQr" +
                "RENDQXVDZ0F3SUJBZ0lVV1JiN2psdUJ2dVAwZy9oTzFqc0svaE55dHZNd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFq" +
                "aXFJSC94M3dBdnVEN29PbURsV0Jwd2xyZjQ2QStyWWp2MFZnQ3ZGVUpxaWd4NzVjRmdUa2NwNGtrdTBVMGc2ZmNyRkxPMlQ4" +
                "SnZ6c2JHcTJqL2Q5eURwV2ZxTk5YdUZ3bThyckt1MzJpQ1pITXRlQkRjRDV4MzlJbFRiSlRUMTQ5UXBYS1hOemw4SDNSbU1L" +
                "WU02Nkt2aktiVlNZMUdiUHVmby9Vb0dFaW00QUw1WTNjMlhOYVUzWWZhMUIxOE00cms4Rm9sdlh0SUhkeHVjV3plSGxyQkI4" +
                "c1FIZDhVOS9hTE1nV0RKNGNLYXRYOS9FczF3UVByWC96OW16aGMrR294RDk5aUV3MzNxcUs3cHZQakg5TzFxbEVoWmV3ZDJj" +
                "a2IzWStMdW92WG1DWEFlWjZaMTBzZitGRjdYQVp0cXFXL1pCQ01hZE92VmJaSlVJWEwrUlFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUldBZU8rQy90VGtRSUYrLzNud3dCcUU2Zy9w" +
                "ekFmQmdOVkhTTUVHREFXZ0JUN3BsKzkzR2p1T1lpRlBobDFoRm1sTUlkaDNUQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFDbzJwdVhYZlNzM20xaUM1Z3JyQWJFM1JBZHp5Um1TWEtJQU1Iam4vZFN0dG42RVJxMEZSbmJyb2JoL2djeEYvRkZH" +
                "MVNUcy81MHdIdm1HOGlIMGNqblBjMFl5ZWJ5L2Y1WmJXU0gyRDJuaytLWWFvbm9seWttWVcrRDdPRi9VeC9FVHJPc0U1UjFv" +
                "dUdIYkZuVURUUysrS01UdXZCdnFocWhxTTFtSWpUdTU0ZlMycG1QbG5zZjVIRUIxTE16V0FDNkNYaU43eU94aXpiV2RJb2ls" +
                "QmxJQUlqeW1tdUF5M2lUcjBqQ2dteXc2T0FBUm9VS0RzakNRdlhSVHpOS0NrWGNUaXlHZmY4YXBaUWdraU02TlI0MWxKRjZH" +
                "SnNwODJlU21iaGRyQlBvUnNROW53SS9xVEVaQXFSQUZzT2FjaFlNRS9EbDdFWkh5UFM0NWhORGozeE88L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5V" +
                "SVhYcVE1V29Sa3RzbEdjQTJxVWFFL0xUa1VSOWc1OEFjWlBkU0RQSzY0PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5lUTJnUGtuWkZQaytESFU0d3Z1bHpmczMvZ1p6T3V5MG55eXUy" +
                "WWlBeWtuWHdHbXQzVUdTOFQ3NnJCUlVpa1BkZDBSTGFFL1NuS3JWZlpiSmRBVXNkaXVZR3JzOFRpejRvUkkyTVYxRUplU0FQ" +
                "dDZSOVg0TUNkZ2xoRlMxYytTUDg1azhhSXhnZ0FYenhRMWVYc0FPUTBkK1R5UEp1QnVFT1RQeUFIVElPc3IzT1lERG9LTFlp" +
                "bVdtNUs5SXpSZ0hmd2FHYWxMN0xraVhnZFJ3ZlBMb3lQRlRJTmVQNDZORU0vRy85N2VZZUdDd3l5MmZ6UTZWdGg3NVI3K3JW" +
                "QW01Nkk4akZvOUpwd0czcnFZSVVERlVUbHRqVU1DalcwQ1ZyS3crMWIvTFp0ekRYQlRGOWNUZkY2ZDdvUlFuR3JSZVB6QzIr" +
                "ZHVNTXpyQmF5MGI3b1pJcVE9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
                "ZSB4bWxucz0iIj48d3NzZTpSZWZlcmVuY2UgVVJJPSIjU2VjdXJpdHlUb2tlbi0yMzhlNDM4Ny04YWM0LTQxMTAtOGQ5MS05" +
                "ODZhNjJiY2EwN2QiIFZhbHVlVHlwZT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAw" +
                "NDAxLXdzcy14NTA5LXRva2VuLXByb2ZpbGUtMS4wI1g1MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlPjwv" +
                "S2V5SW5mbz48L1NpZ25hdHVyZT48L3dzc2U6U2VjdXJpdHk+PC9zb2FwZW52OkhlYWRlcj48c29hcGVudjpCb2R5IHdzdTpJ" +
                "ZD0iQm9keS03M2UxN2RiOS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIiPjxlZXQ6T2Rwb3ZlZD48ZWV0OkhsYXZpY2th" +
                "IHV1aWRfenByYXZ5PSIzM2E0ZGUxOS0wMjg5LTQ3MzQtYTM4ZC1hYThmYzY5OGNjZTUiIGRhdF9wcmlqPSIyMTAwLTAxLTAx" +
                "VDAxOjAwOjAwKzAxOjAwIi8+PGVldDpQb3R2cnplbmkgcG9rPSJjMDUxNzhiNy02MDM5LTQ4OWUtYWQ1Zi05ODZhNjJiYzFi" +
                "OTEtZmYiIHRlc3Q9InRydWUiLz48L2VldDpPZHBvdmVkPjwvc29hcGVudjpCb2R5Pjwvc29hcGVudjpFbnZlbG9wZT4=",
        ),
        Vektor(
            nazev = "synt_body_chyba",
            popis = "podepsané Body s Chyba (kód 0) místo Potvrzeni",
            kotvy = "TEST",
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
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQr" +
                "RENDQXVDZ0F3SUJBZ0lVQ3V4VjJ0MUhYV01QRmRjVTJlZStER0RhZ0Rvd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUF4" +
                "SVFQV2Q0aDgwRmROUndTREloYXhKU04zaGJIaEdUMEpNbFlJVElhd0RqQmhXYkswOVU0UTNSTmkwQ0crQmtQQXI0VHlWMGdJ" +
                "WGR0dHkwblU5Tnl4eTlnVldjcGcyRFhOQ2dMczMxVDdHck5BUWVVdkY4eGxVRXZFNmVVNER3bmJYNUExdWRaUXJhMlpiRXhh" +
                "Z3U5dDZpcStXdFdpRXMyS2Q0bUYwNG95OHVFR1lOc3JGVHBhNWNPeW9zUVRrUTRkbU10dUs4UkhaTlNNdWFOaXJCMFA2cXlt" +
                "SmJUb2JpVlBwRE9WcjFYUE91bDd0K0JtT1lwc3JZREpXZU5ydUNMZUErMG9hVDZTZHVQUDVVMitsQ05iclcrRlVpVWxFaWxV" +
                "Z0lkOUdmWmxOV0EwZ2RjY1hMM1BETE1iK29iYk9WM1MrL25VSlRrOW1semNIWGlMcWFjZlFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUloxOUNuWHdEcE1xQVZKRkN1amJjVzh4ZGl0" +
                "akFmQmdOVkhTTUVHREFXZ0JUN3BsKzkzR2p1T1lpRlBobDFoRm1sTUlkaDNUQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFBUlpTa09FS1VoQm5ESDJUM25POW0weFgrYkc0RlQzK2Y5eGtsQlZkTzk0YnVuU3lUWjd1S2ppMnFPUnFPZmhOUXVa" +
                "NFl4ZG5GVnZ6eURZS24yWTN3S2JaaWpyRHZ2MUNFdXNFV1dYdzhlSnZKWHhLWkJYckFmMm0xZTdxaDRKRndvNHRpbmJ5aTFD" +
                "dWt4Ums4Z1hPejJVS2VqVFJ3bGhBZjF5Nk9aenJha0luRnVqYzdPUVhnNExWeDVNQUhnZy81MS9NdmNLTTEyK1NXa08wbkpD" +
                "VmVWM2w2R016OEhRRGc3OXFDWGZwUlEzWGFOeDJaaEd6MVM5RWI2NjNUaDRJUjNDRnZqRHZQbGQ5WUN5T3NIWGs1WnlCbitp" +
                "YXErbFQxRmJ0dWNuY293YkhYYkM4SDRRR25iMzdEem93SllIMTBobm5TZFB3b0E2UTlROW1zd3JqT1U8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5R" +
                "ODNFcUZvbW9pcU9qeVZxSjBaKzJWOUI1YlNVRkErc0YwSEJNK1RyY0xzPTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5FUU1nd0lpNUZuVnhmTTNxT0g5V09FZHRYeDNZM0Z4UVNGUXFv" +
                "bDBsMFpZLzNOQjdCUVFwdWNOQ2Vta2h6VmZXSUhuakFib0poN09vUnRrZTdVUUVOV3VVYVhwY0FCanpiVUdpeVBINTBRODVI" +
                "MlRRMHZlcTl4WWRGc1ZONWNoMFBpZG05YVdPRWhoSkwrYW1vbDFPdXhqTGlFc1FnS1BKOE5oMDFibHVSbHdzSjF2RVlleEtG" +
                "TUl0Zm5jaU44SktONnEzcEJDbXlPbU8yeXpRSGZnVjVFSDZDMG53Sjk2dzIreHpyaGtLcGRQdk1qeDJyQzh3VldzN2xDVFhU" +
                "dFc1K040UEtYcW1sR3llSzFwNUZhY0srQ0RMdFlKT0o4Wm5Ca0RMS2JGbm94cWphZWpmbDVwbTFuR0JDMEQxb1FNWjVRQnBs" +
                "NERISlduWlZheVppem9aNVE9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
                "ZSB4bWxucz0iIj48d3NzZTpSZWZlcmVuY2UgVVJJPSIjU2VjdXJpdHlUb2tlbi0yMzhlNDM4Ny04YWM0LTQxMTAtOGQ5MS05" +
                "ODZhNjJiY2EwN2QiIFZhbHVlVHlwZT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAw" +
                "NDAxLXdzcy14NTA5LXRva2VuLXByb2ZpbGUtMS4wI1g1MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlPjwv" +
                "S2V5SW5mbz48L1NpZ25hdHVyZT48L3dzc2U6U2VjdXJpdHk+PC9zb2FwZW52OkhlYWRlcj48c29hcGVudjpCb2R5IHdzdTpJ" +
                "ZD0iQm9keS03M2UxN2RiOS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIiPjxlZXQ6T2Rwb3ZlZD48ZWV0OkhsYXZpY2th" +
                "IHV1aWRfenByYXZ5PSIzM2E0ZGUxOS0wMjg5LTQ3MzQtYTM4ZC1hYThmYzY5OGNjZTUiIGRhdF9wcmlqPSIyMDI2LTEyLTE2" +
                "VDE1OjE4OjA5KzAxOjAwIi8+PGVldDpDaHliYSBrb2Q9IjAiIHRlc3Q9InRydWUiPk9LPC9lZXQ6Q2h5YmE+PC9lZXQ6T2Rw" +
                "b3ZlZD48L3NvYXBlbnY6Qm9keT48L3NvYXBlbnY6RW52ZWxvcGU+",
        ),
        Vektor(
            nazev = "synt_body_dve_potvrzeni",
            popis = "podepsané Body se dvěma Potvrzeni",
            kotvy = "TEST",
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
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQr" +
                "RENDQXVDZ0F3SUJBZ0lVVXlBU2plbWlEdkh1VE5INEdZSm9LWFFYV0J3d0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFq" +
                "ZWJCanN4Ym8yYjhuck83NE96dlJvSDRXZUxpNkMydU1KTU1YSXF1KzBaUmlROWk0NkVKYkFZVm9HbVNrRUhYcDBaSzAxNml4" +
                "UVhqN1hvKzdHUXVybnNLZjZZd05JUThqUFhIb0RIL2lZMHRrTUUxbTZOY1REZlZmMzNhRE5lNHAwelhuQlU1UEFvRmpUN0ps" +
                "dUtEQTlycUswNXJsRnAzME8zY2hQR2trSklLcWlEUHJCNTRXM1ByaWh4MWZLenRvUG1FamwwNTJoMzM1cEpQQjZ0U2xBeldx" +
                "MWJDZFQ3MGwxL0lQY0ZzS0lSTnBOd0xDRU1NNFRPcVhPTUdpRExjdGJTdkNvVGlHSEh4S3IwM2lKbm5pbjJiTEg5Vkc2cnNl" +
                "VkhQMkt1SmVKUEVHcXlnVWV0ZW9TU3YvcmJHMVlsVytTcS82NWc1Z3lKK25zUENiMGR5YVFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUkFKalY0VUI4UGovQjQ5L1lsVjEzS1pSUkVF" +
                "ekFmQmdOVkhTTUVHREFXZ0JUN3BsKzkzR2p1T1lpRlBobDFoRm1sTUlkaDNUQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFDcFJZT0dlOVNDRVBUbG03TjA3U205ZmhJTVpQVkNqd2lUak1vRlhyUVZvQ0RnQi9GWSt2aG9OaHpQeWxoSmtyMmht" +
                "YmsxbS8zaGc4NklydUZEcGRhM0pSRW9rVm1QY0RjTzdWSjRSKzRtaVJwMkc2SnJla0k5TjhVTjRnWDcyalJzS3B6eWRBZDRl" +
                "MGZJQlZQeGZDWnQ1dDNtcVNZSWtveUVJS1BhcEdYWWpFVmpVbDR2djFWeU1WNE5DUldZOHlLOEhFbG1NOVlCOG8rMjdhbTBp" +
                "UHlkRk5MWEVpSjduczBsVnJUR2kxaVpxbUZIa29Za2JwNTRxelBrbDZ0RGpjVEZHaVF4bTZxUC9sTGZOUkdsRDlTNUp5NHJh" +
                "VDcyVnR4ZjdnS0FNRHpLVEVZaEQyRXc0YkdLM3EyNUQrRFVZUk90NkFidytQUTZqWWkxa05BSFd4d1g8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT4y" +
                "MWFWd1VrclVRYXJ3MzNYUE8vN1BTbTFEOHh1bGgvcTlaL00va0lFbUxrPTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5pdXIyTzZsN1FwTGtBNGlKQ1pjbWQzcUpMZUFGRHZZMEpQYjRn" +
                "bXJtMTZPV3JuVW9COVg1bjhTc1ZyMklrcytlREdVMFJjSmdGT3JLWWFmcyt1VnlrWE5uZ0R6bHFjb3lsSHpRTnphaEZzcVRS" +
                "dWNzaWlHM2IzbFBSYzVMMHlaWmNzUjBTR1gyaTRLSStoTGNyMks5T3l0VlVrR3ZSRFRTZVlYbWFTcmZrM29UTFZYZitTbUpN" +
                "OEl1c2ZyV0NGWThjMlhFL3VtVFRQTkJWUGZRbDNRK0lmVFVjbUdieEdqUWREZVU2ZWlLMFlKTHFuajcySGFPUk96MmhTODlY" +
                "bFdyR3BRbHM1VU1qNWlMa1ZydmptNTlMOS9TU1JwN2xkQ1huRHhYTTlUTHl6bVExNFVqc0tBK1dxUGxQTUtlT1dCcHhQZXY2" +
                "TU0xd0VsQTJpVHBjbi8zY0E9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
                "ZSB4bWxucz0iIj48d3NzZTpSZWZlcmVuY2UgVVJJPSIjU2VjdXJpdHlUb2tlbi0yMzhlNDM4Ny04YWM0LTQxMTAtOGQ5MS05" +
                "ODZhNjJiY2EwN2QiIFZhbHVlVHlwZT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAw" +
                "NDAxLXdzcy14NTA5LXRva2VuLXByb2ZpbGUtMS4wI1g1MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlPjwv" +
                "S2V5SW5mbz48L1NpZ25hdHVyZT48L3dzc2U6U2VjdXJpdHk+PC9zb2FwZW52OkhlYWRlcj48c29hcGVudjpCb2R5IHdzdTpJ" +
                "ZD0iQm9keS03M2UxN2RiOS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIiPjxlZXQ6T2Rwb3ZlZD48ZWV0OkhsYXZpY2th" +
                "IHV1aWRfenByYXZ5PSIzM2E0ZGUxOS0wMjg5LTQ3MzQtYTM4ZC1hYThmYzY5OGNjZTUiIGRhdF9wcmlqPSIyMDI2LTEyLTE2" +
                "VDE1OjE4OjA5KzAxOjAwIi8+PGVldDpQb3R2cnplbmkgcG9rPSJjMDUxNzhiNy02MDM5LTQ4OWUtYWQ1Zi05ODZhNjJiYzFi" +
                "OTEtZmYiIHRlc3Q9InRydWUiLz48ZWV0OlBvdHZyemVuaSBwb2s9ImMwNTE3OGI3LTYwMzktNDg5ZS1hZDVmLTk4NmE2MmJj" +
                "MWI5MS1mZiIgdGVzdD0idHJ1ZSIvPjwvZWV0Ok9kcG92ZWQ+PC9zb2FwZW52OkJvZHk+PC9zb2FwZW52OkVudmVsb3BlPg==",
        ),
        Vektor(
            nazev = "synt_body_bez_test",
            popis = "podepsané Body bez atributu test (test = false)",
            kotvy = "TEST",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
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
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUQr" +
                "RENDQXVDZ0F3SUJBZ0lVRFpoVkh2U0Q5WDUvSk5jK05rZ2hyTGhrVTZVd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUE2" +
                "SnN1cUUwaE5CNkZQbkZQTWN5NGVjMS9NMU43c2hKK1ZNdy9tc3Z4SlVsKzlXOHZ4RnRyeVlobUpoME5QZHJWd3FVcjhySllE" +
                "MmVNS2tQamJqNjhmNmRDTW1VOWMwaE12QUJ6dVhLUEJncW9XR0sxQ0Q1YWRnS2FmeENoTFYrUjNGVlRJckRqNWpwUVdSa014" +
                "WldmSFdnaXZ3aXZXTE1LamFob0xWM1ZJQW9JT2l6Vjg5SUl3QmJLTzM1KzJZNkp4YmVLaHY3eGFKSEFWbU5JbWZIMjBvQmR6" +
                "eExabVBBQ0Jhb1UvNVMvQ1dGK3BMY3EvU2d5cTVPYWpXZTFjYlErbXRneDdpdDA4Q1FWRVJXSHk4U2dqUiszK1Y5YWRSQndP" +
                "eUkxcUtiMmZ4M2VnTVpmVFRUUVpFSVMrWDEzS05JSDMvTENSbjNOazdpa3I1eU9vdmZtNndJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUll3d0FPQ29FUlE4UXE1RGlHM1M2ZS95SDZn" +
                "ekFmQmdOVkhTTUVHREFXZ0JUN3BsKzkzR2p1T1lpRlBobDFoRm1sTUlkaDNUQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFDSDFCVzVsSjlCRFlvZTludGtFcWlBNUdJcHVLakowRGtNaXlPL2lJZVBwK0xBNFh4c3hObk1kcmErQTNaemJJNTNV" +
                "OEZ2UmM1aGt0N2xseS9RNnpSNkgyU2pmZzYxR25abld1T0ZKRWROWDhKblVPSjFHcVRHdFNUYiszdTJCc3FKUXNNRjJtSk1o" +
                "RmY0ZXNzLzdMaWR6enhOR0xFVENzaEJHdHUxMW1DOUJQSUM4cEVpZWJSZGlOZmFFTE0xREF1eTJTM3BaZjIwdS8vTk9VNzRI" +
                "cjZLYlV4RnRIZllXU3Z3Q3IrWXJJbWdWRjZSR3ZDS1pFTy9MdFJDdEhYeEUzbkJ5cHpCS2lLRHY2TXRQYnF6ei91YnNLUXF5" +
                "U3JJVU41Y0N1dlp6bytMNzlzVS9Xekg3dlIyODE5bjNRVmdZVHhDQzR6QTNGM2tRaWJnaUpoTEoyZzU8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5m" +
                "U1krR1VRUzZHd2VnbGtqT2ljMUZhZTE5eW5KaE5oeFB5ajhzeVl6cWpjPTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5SUDRMbXRuTG5LdUZRVzB1dVJhL3V4WmxOcitsVFJ3MjhJOFAz" +
                "a0p6eDl4a1Y2MDJFU1ViVTZtenJpWlJOdzJ4TVFnd3RDalRaZDArNldPOSt3RlVuWFJEWmlwUmJCUWNxSll1UENaaU5KOStu" +
                "YmlCREhHeUEyRTViSXNIc1dxMEFVUUU0QzNyM29kWk5HZUNNM0h5V1gvS25TR3ZPZXhIdEUyUVdYd2pxOEttc3JNZG04ZEs5" +
                "UmRYdVh2a1c3dzFlZGF3TDZuREZIdmNHWkdmdUR5SkYzcHRoQng3THNNN2V4R1UvY0JKQTJTY3BuTWxrcTh6TjNhWnQyZFNP" +
                "Vnh5UVl5ckthYk1aa04rcTFEZDIzOTRTT3NXeHBMNkZkRC9rcUQwYmpSOWxqMTI2ZUdxQzlYQ3MvSXIrd3lKWUNFdU5GV2RR" +
                "U1RWNW43TW05U3E4S3YvOGc9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
                "ZSB4bWxucz0iIj48d3NzZTpSZWZlcmVuY2UgVVJJPSIjU2VjdXJpdHlUb2tlbi0yMzhlNDM4Ny04YWM0LTQxMTAtOGQ5MS05" +
                "ODZhNjJiY2EwN2QiIFZhbHVlVHlwZT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAw" +
                "NDAxLXdzcy14NTA5LXRva2VuLXByb2ZpbGUtMS4wI1g1MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlPjwv" +
                "S2V5SW5mbz48L1NpZ25hdHVyZT48L3dzc2U6U2VjdXJpdHk+PC9zb2FwZW52OkhlYWRlcj48c29hcGVudjpCb2R5IHdzdTpJ" +
                "ZD0iQm9keS03M2UxN2RiOS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIiPjxlZXQ6T2Rwb3ZlZD48ZWV0OkhsYXZpY2th" +
                "IHV1aWRfenByYXZ5PSIzM2E0ZGUxOS0wMjg5LTQ3MzQtYTM4ZC1hYThmYzY5OGNjZTUiIGRhdF9wcmlqPSIyMDI2LTEyLTE2" +
                "VDE1OjE4OjA5KzAxOjAwIi8+PGVldDpQb3R2cnplbmkgcG9rPSJjMDUxNzhiNy02MDM5LTQ4OWUtYWQ1Zi05ODZhNjJiYzFi" +
                "OTEtZmYiLz48L2VldDpPZHBvdmVkPjwvc29hcGVudjpCb2R5Pjwvc29hcGVudjpFbnZlbG9wZT4=",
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

    /**
     * Mutace odpovědi [ZAKLAD_MUTACI] (podpis FS beze změny). [zmeny] = `od:po:Base64` oddělené `;`: úsek základu
     * [od, po) se nahradí dekódovaným Base64 (pozice v základu, vzestupně). [pg], [produkce] = očekávaný
     * výsledek s `KotvyFs.VYCHOZI`: přesně (`NEOVEREN_<důvod>`) u pojmenovaných, hrubě (`NEOVEREN`) u náhodných
     * `nNNN` – tam je to verdikt nezávislého Pythonu.
     */
    class Mutace(val nazev: String, val popis: String, val zmeny: String, val pg: String, val produkce: String)

    /** Základ mutací: název v `C14nVektory.ODPOVEDI` a SHA-256 jeho bajtů. */
    const val ZAKLAD_MUTACI: String = "a_prijato"
    const val ZAKLAD_MUTACI_SHA256: String = "7d498373e1d46b1effe7f0b33a643569027fc15e5e2c6d560c4640967c58e4ab"

    /** Semínko náhodných mutací (`gen_xsw_vectors.py`, 240 mutací). */
    const val SEMINKO: Int = 20261216

    val MUTACE: List<Mutace> = listOf(
        Mutace("u_bez_deklarace", "bez XML deklarace", "0:39:", "OVEREN", "JINE_PROSTREDI"),
        Mutace("u_bom", "BOM UTF-8 na začátku", "0:0:77u/", "OVEREN", "JINE_PROSTREDI"),
        Mutace(
            nazev = "u_komentar_pred_korenem",
            popis = "komentář a PI před kořenem",
            zmeny = "36:36:Pz4KPCEtLWstLT48P3BpIHg=",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace(
            nazev = "u_komentar_za_korenem",
            popis = "komentář a PI za kořenem",
            zmeny = "5312:5312:CjwhLS1rLS0+PD9waSB4Pz4K",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace(
            nazev = "u_crlf",
            popis = "konce řádků CRLF (i v SignedInfo; XML 1.0 §2.11)",
            zmeny = "38:38:DQ==;3460:3460:DQ==;3473:3473:DQ==;3553:3553:DQ==;3636:3636:DQ==;3699:3699:DQ==;3716" +
                ":3716:DQ==;3787:3787:DQ==;3805:3805:DQ==;3877:3877:DQ==;3953:3953:DQ==;3968:3968:DQ==;3982" +
                ":3982:DQ==",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace(
            nazev = "u_cr",
            popis = "konce řádků CR",
            zmeny = "38:39:DQ==;3460:3461:DQ==;3473:3474:DQ==;3553:3554:DQ==;3636:3637:DQ==;3699:3700:DQ==;3716" +
                ":3717:DQ==;3787:3788:DQ==;3805:3806:DQ==;3877:3878:DQ==;3953:3954:DQ==;3968:3969:DQ==;3982" +
                ":3983:DQ==",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace(
            nazev = "u_bile_v_obalce",
            popis = "bílé znaky mezi prvky obálky, Header, Security a KeyInfo",
            zmeny = "523:523:Cg==;565:565:CiAg;4713:4713:Cgk=;4954:4954:Cg==;4976:4976:Cg==;5009:5009:Cgk=;5293" +
                ":5293:Cg==",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace(
            nazev = "u_bile_v_str",
            popis = "bílé znaky v SecurityTokenReference",
            zmeny = "4751:4751:CiA=;4924:4924:IAo=",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace(
            nazev = "u_deklarace_navic_obalka",
            popis = "nepoužité deklarace NS a výchozí NS na Envelope",
            zmeny = "56:56:IHhtbG5zOng9InVybjp4IiB4bWxucz0idXJuOnZ5Y2hvemki",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace(
            nazev = "u_deklarace_na_body",
            popis = "nepoužitá deklarace a výchozí NS na Body (exc-c14n je nevykreslí)",
            zmeny = "5023:5023:eG1sbnM6eD0idXJuOngiIHhtbG5zPSJ1cm46eSIg",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace(
            nazev = "u_redeklarace_soapenv_body",
            popis = "Body znovu deklaruje soapenv (stejné URI)",
            zmeny = "5023:5023:eG1sbnM6c29hcGVudj0iaHR0cDovL3NjaGVtYXMueG1sc29hcC5vcmcvc29hcC9lbnZlbG9wZS8iIA==",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace(
            nazev = "u_redeklarace_wsu_body",
            popis = "Body znovu deklaruje wsu (stejné URI)",
            zmeny = "5023:5023:eG1sbnM6d3N1PSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0" +
                "MDEtd3NzLXdzc2VjdXJpdHktdXRpbGl0eS0xLjAueHNkIiA=",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace(
            nazev = "u_prefix_obalky",
            popis = "Envelope s jiným prefixem téhož URI",
            zmeny = "40:47:Uw==;56:56:IHhtbG5zOlM9Imh0dHA6Ly9zY2hlbWFzLnhtbHNvYXAub3JnL3NvYXAvZW52ZWxvcGUvIg==;" +
                "5295:5302:Uw==",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace(
            nazev = "u_header_alias_soap",
            popis = "Header s prefixem soap (alias URI soapenv)",
            zmeny = "512:515:;4998:5001:",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace(
            nazev = "u_signature_s_prefixem",
            popis = "Signature s prefixem ds, děti ve výchozím NS",
            zmeny = "3407:3407:ZHM6;4966:4966:ZHM6",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace(
            nazev = "u_str_bez_xmlns_prazdne",
            popis = "SecurityTokenReference bez xmlns=\"\"",
            zmeny = "4741:4750:",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace(
            nazev = "u_str_jiny_vychozi",
            popis = "SecurityTokenReference s jiným výchozím NS",
            zmeny = "4749:4749:dXJuOng=",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace("u_mustunderstand_alias", "mustUnderstand s prefixem soap", "542:545:", "OVEREN", "JINE_PROSTREDI"),
        Mutace("u_mustunderstand_0", "mustUnderstand=\"0\"", "562:563:MA==", "OVEREN", "JINE_PROSTREDI"),
        Mutace("u_bez_mustunderstand", "Security bez mustUnderstand", "537:564:", "OVEREN", "JINE_PROSTREDI"),
        Mutace(
            nazev = "u_bst_mime_crlf",
            popis = "BinarySecurityToken s MIME zalomením CRLF po 76 znacích (docs/37 kap. 4.2)",
            zmeny = "859:859:DQo=;935:935:DQo=;1011:1011:DQo=;1087:1087:DQo=;1163:1163:DQo=;1239:1239:DQo=;1315" +
                ":1315:DQo=;1391:1391:DQo=;1467:1467:DQo=;1543:1543:DQo=;1619:1619:DQo=;1695:1695:DQo=;1771" +
                ":1771:DQo=;1847:1847:DQo=;1923:1923:DQo=;1999:1999:DQo=;2075:2075:DQo=;2151:2151:DQo=;2227" +
                ":2227:DQo=;2303:2303:DQo=;2379:2379:DQo=;2455:2455:DQo=;2531:2531:DQo=;2607:2607:DQo=;2683" +
                ":2683:DQo=;2759:2759:DQo=;2835:2835:DQo=;2911:2911:DQo=;2987:2987:DQo=;3063:3063:DQo=;3139" +
                ":3139:DQo=;3215:3215:DQo=;3291:3291:DQo=;3367:3367:DQo=;3379:3379:DQo=",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace(
            nazev = "u_bst_lf_64",
            popis = "BinarySecurityToken zalomený LF po 64 znacích (PEM)",
            zmeny = "923:923:Cg==;987:987:Cg==;1051:1051:Cg==;1115:1115:Cg==;1179:1179:Cg==;1243:1243:Cg==;1307" +
                ":1307:Cg==;1371:1371:Cg==;1435:1435:Cg==;1499:1499:Cg==;1563:1563:Cg==;1627:1627:Cg==;1691" +
                ":1691:Cg==;1755:1755:Cg==;1819:1819:Cg==;1883:1883:Cg==;1947:1947:Cg==;2011:2011:Cg==;2075" +
                ":2075:Cg==;2139:2139:Cg==;2203:2203:Cg==;2267:2267:Cg==;2331:2331:Cg==;2395:2395:Cg==;2459" +
                ":2459:Cg==;2523:2523:Cg==;2587:2587:Cg==;2651:2651:Cg==;2715:2715:Cg==;2779:2779:Cg==;2843" +
                ":2843:Cg==;2907:2907:Cg==;2971:2971:Cg==;3035:3035:Cg==;3099:3099:Cg==;3163:3163:Cg==;3227" +
                ":3227:Cg==;3291:3291:Cg==;3355:3355:Cg==",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace(
            nazev = "u_bst_mezery_taby",
            popis = "BinarySecurityToken s mezerami a tabulátory",
            zmeny = "859:859:IAk=;863:863:IA==;867:867:IA==;871:871:IA==;875:875:IA==;879:879:IA==;883:883:IA==" +
                ";887:887:IA==;891:891:IA==;895:895:IA==;899:899:IA==;903:903:IA==;907:907:IA==;911:911:IA=" +
                "=;915:915:IA==;919:919:IA==;923:923:IA==;927:927:IA==;931:931:IA==;935:935:IA==;939:939:IA" +
                "==;943:943:IA==;947:947:IA==;951:951:IA==;955:955:IA==;959:959:IA==;963:963:IA==;967:967:I" +
                "A==;971:971:IA==;975:975:IA==;979:979:IA==;983:983:IA==;987:987:IA==;991:991:IA==;995:995:" +
                "IA==;999:999:IA==;1003:1003:IA==;1007:1007:IA==;1011:1011:IA==;1015:1015:IA==;1019:1019:IA" +
                "==;1023:1023:IA==;1027:1027:IA==;1031:1031:IA==;1035:1035:IA==;1039:1039:IA==;1043:1043:IA" +
                "==;1047:1047:IA==;1051:1051:IA==;1055:1055:IA==;1059:1059:IA==;1063:1063:IA==;1067:1067:IA" +
                "==;1071:1071:IA==;1075:1075:IA==;1079:1079:IA==;1083:1083:IA==;1087:1087:IA==;1091:1091:IA" +
                "==;1095:1095:IA==;1099:1099:IA==;1103:1103:IA==;1107:1107:IA==;1111:1111:IA==;1115:1115:IA" +
                "==;1119:1119:IA==;1123:1123:IA==;1127:1127:IA==;1131:1131:IA==;1135:1135:IA==;1139:1139:IA" +
                "==;1143:1143:IA==;1147:1147:IA==;1151:1151:IA==;1155:1155:IA==;1159:1159:IA==;1163:1163:IA" +
                "==;1167:1167:IA==;1171:1171:IA==;1175:1175:IA==;1179:1179:IA==;1183:1183:IA==;1187:1187:IA" +
                "==;1191:1191:IA==;1195:1195:IA==;1199:1199:IA==;1203:1203:IA==;1207:1207:IA==;1211:1211:IA" +
                "==;1215:1215:IA==;1219:1219:IA==;1223:1223:IA==;1227:1227:IA==;1231:1231:IA==;1235:1235:IA" +
                "==;1239:1239:IA==;1243:1243:IA==;1247:1247:IA==;1251:1251:IA==;1255:1255:IA==;1259:1259:IA" +
                "==;1263:1263:IA==;1267:1267:IA==;1271:1271:IA==;1275:1275:IA==;1279:1279:IA==;1283:1283:IA" +
                "==;1287:1287:IA==;1291:1291:IA==;1295:1295:IA==;1299:1299:IA==;1303:1303:IA==;1307:1307:IA" +
                "==;1311:1311:IA==;1315:1315:IA==;1319:1319:IA==;1323:1323:IA==;1327:1327:IA==;1331:1331:IA" +
                "==;1335:1335:IA==;1339:1339:IA==;1343:1343:IA==;1347:1347:IA==;1351:1351:IA==;1355:1355:IA" +
                "==;1359:1359:IA==;1363:1363:IA==;1367:1367:IA==;1371:1371:IA==;1375:1375:IA==;1379:1379:IA" +
                "==;1383:1383:IA==;1387:1387:IA==;1391:1391:IA==;1395:1395:IA==;1399:1399:IA==;1403:1403:IA" +
                "==;1407:1407:IA==;1411:1411:IA==;1415:1415:IA==;1419:1419:IA==;1423:1423:IA==;1427:1427:IA" +
                "==;1431:1431:IA==;1435:1435:IA==;1439:1439:IA==;1443:1443:IA==;1447:1447:IA==;1451:1451:IA" +
                "==;1455:1455:IA==;1459:1459:IA==;1463:1463:IA==;1467:1467:IA==;1471:1471:IA==;1475:1475:IA" +
                "==;1479:1479:IA==;1483:1483:IA==;1487:1487:IA==;1491:1491:IA==;1495:1495:IA==;1499:1499:IA" +
                "==;1503:1503:IA==;1507:1507:IA==;1511:1511:IA==;1515:1515:IA==;1519:1519:IA==;1523:1523:IA" +
                "==;1527:1527:IA==;1531:1531:IA==;1535:1535:IA==;1539:1539:IA==;1543:1543:IA==;1547:1547:IA" +
                "==;1551:1551:IA==;1555:1555:IA==;1559:1559:IA==;1563:1563:IA==;1567:1567:IA==;1571:1571:IA" +
                "==;1575:1575:IA==;1579:1579:IA==;1583:1583:IA==;1587:1587:IA==;1591:1591:IA==;1595:1595:IA" +
                "==;1599:1599:IA==;1603:1603:IA==;1607:1607:IA==;1611:1611:IA==;1615:1615:IA==;1619:1619:IA" +
                "==;1623:1623:IA==;1627:1627:IA==;1631:1631:IA==;1635:1635:IA==;1639:1639:IA==;1643:1643:IA" +
                "==;1647:1647:IA==;1651:1651:IA==;1655:1655:IA==;1659:1659:IA==;1663:1663:IA==;1667:1667:IA" +
                "==;1671:1671:IA==;1675:1675:IA==;1679:1679:IA==;1683:1683:IA==;1687:1687:IA==;1691:1691:IA" +
                "==;1695:1695:IA==;1699:1699:IA==;1703:1703:IA==;1707:1707:IA==;1711:1711:IA==;1715:1715:IA" +
                "==;1719:1719:IA==;1723:1723:IA==;1727:1727:IA==;1731:1731:IA==;1735:1735:IA==;1739:1739:IA" +
                "==;1743:1743:IA==;1747:1747:IA==;1751:1751:IA==;1755:1755:IA==;1759:1759:IA==;1763:1763:IA" +
                "==;1767:1767:IA==;1771:1771:IA==;1775:1775:IA==;1779:1779:IA==;1783:1783:IA==;1787:1787:IA" +
                "==;1791:1791:IA==;1795:1795:IA==;1799:1799:IA==;1803:1803:IA==;1807:1807:IA==;1811:1811:IA" +
                "==;1815:1815:IA==;1819:1819:IA==;1823:1823:IA==;1827:1827:IA==;1831:1831:IA==;1835:1835:IA" +
                "==;1839:1839:IA==;1843:1843:IA==;1847:1847:IA==;1851:1851:IA==;1855:1855:IA==;1859:1859:IA" +
                "==;1863:1863:IA==;1867:1867:IA==;1871:1871:IA==;1875:1875:IA==;1879:1879:IA==;1883:1883:IA" +
                "==;1887:1887:IA==;1891:1891:IA==;1895:1895:IA==;1899:1899:IA==;1903:1903:IA==;1907:1907:IA" +
                "==;1911:1911:IA==;1915:1915:IA==;1919:1919:IA==;1923:1923:IA==;1927:1927:IA==;1931:1931:IA" +
                "==;1935:1935:IA==;1939:1939:IA==;1943:1943:IA==;1947:1947:IA==;1951:1951:IA==;1955:1955:IA" +
                "==;1959:1959:IA==;1963:1963:IA==;1967:1967:IA==;1971:1971:IA==;1975:1975:IA==;1979:1979:IA" +
                "==;1983:1983:IA==;1987:1987:IA==;1991:1991:IA==;1995:1995:IA==;1999:1999:IA==;2003:2003:IA" +
                "==;2007:2007:IA==;2011:2011:IA==;2015:2015:IA==;2019:2019:IA==;2023:2023:IA==;2027:2027:IA" +
                "==;2031:2031:IA==;2035:2035:IA==;2039:2039:IA==;2043:2043:IA==;2047:2047:IA==;2051:2051:IA" +
                "==;2055:2055:IA==;2059:2059:IA==;2063:2063:IA==;2067:2067:IA==;2071:2071:IA==;2075:2075:IA" +
                "==;2079:2079:IA==;2083:2083:IA==;2087:2087:IA==;2091:2091:IA==;2095:2095:IA==;2099:2099:IA" +
                "==;2103:2103:IA==;2107:2107:IA==;2111:2111:IA==;2115:2115:IA==;2119:2119:IA==;2123:2123:IA" +
                "==;2127:2127:IA==;2131:2131:IA==;2135:2135:IA==;2139:2139:IA==;2143:2143:IA==;2147:2147:IA" +
                "==;2151:2151:IA==;2155:2155:IA==;2159:2159:IA==;2163:2163:IA==;2167:2167:IA==;2171:2171:IA" +
                "==;2175:2175:IA==;2179:2179:IA==;2183:2183:IA==;2187:2187:IA==;2191:2191:IA==;2195:2195:IA" +
                "==;2199:2199:IA==;2203:2203:IA==;2207:2207:IA==;2211:2211:IA==;2215:2215:IA==;2219:2219:IA" +
                "==;2223:2223:IA==;2227:2227:IA==;2231:2231:IA==;2235:2235:IA==;2239:2239:IA==;2243:2243:IA" +
                "==;2247:2247:IA==;2251:2251:IA==;2255:2255:IA==;2259:2259:IA==;2263:2263:IA==;2267:2267:IA" +
                "==;2271:2271:IA==;2275:2275:IA==;2279:2279:IA==;2283:2283:IA==;2287:2287:IA==;2291:2291:IA" +
                "==;2295:2295:IA==;2299:2299:IA==;2303:2303:IA==;2307:2307:IA==;2311:2311:IA==;2315:2315:IA" +
                "==;2319:2319:IA==;2323:2323:IA==;2327:2327:IA==;2331:2331:IA==;2335:2335:IA==;2339:2339:IA" +
                "==;2343:2343:IA==;2347:2347:IA==;2351:2351:IA==;2355:2355:IA==;2359:2359:IA==;2363:2363:IA" +
                "==;2367:2367:IA==;2371:2371:IA==;2375:2375:IA==;2379:2379:IA==;2383:2383:IA==;2387:2387:IA" +
                "==;2391:2391:IA==;2395:2395:IA==;2399:2399:IA==;2403:2403:IA==;2407:2407:IA==;2411:2411:IA" +
                "==;2415:2415:IA==;2419:2419:IA==;2423:2423:IA==;2427:2427:IA==;2431:2431:IA==;2435:2435:IA" +
                "==;2439:2439:IA==;2443:2443:IA==;2447:2447:IA==;2451:2451:IA==;2455:2455:IA==;2459:2459:IA" +
                "==;2463:2463:IA==;2467:2467:IA==;2471:2471:IA==;2475:2475:IA==;2479:2479:IA==;2483:2483:IA" +
                "==;2487:2487:IA==;2491:2491:IA==;2495:2495:IA==;2499:2499:IA==;2503:2503:IA==;2507:2507:IA" +
                "==;2511:2511:IA==;2515:2515:IA==;2519:2519:IA==;2523:2523:IA==;2527:2527:IA==;2531:2531:IA" +
                "==;2535:2535:IA==;2539:2539:IA==;2543:2543:IA==;2547:2547:IA==;2551:2551:IA==;2555:2555:IA" +
                "==;2559:2559:IA==;2563:2563:IA==;2567:2567:IA==;2571:2571:IA==;2575:2575:IA==;2579:2579:IA" +
                "==;2583:2583:IA==;2587:2587:IA==;2591:2591:IA==;2595:2595:IA==;2599:2599:IA==;2603:2603:IA" +
                "==;2607:2607:IA==;2611:2611:IA==;2615:2615:IA==;2619:2619:IA==;2623:2623:IA==;2627:2627:IA" +
                "==;2631:2631:IA==;2635:2635:IA==;2639:2639:IA==;2643:2643:IA==;2647:2647:IA==;2651:2651:IA" +
                "==;2655:2655:IA==;2659:2659:IA==;2663:2663:IA==;2667:2667:IA==;2671:2671:IA==;2675:2675:IA" +
                "==;2679:2679:IA==;2683:2683:IA==;2687:2687:IA==;2691:2691:IA==;2695:2695:IA==;2699:2699:IA" +
                "==;2703:2703:IA==;2707:2707:IA==;2711:2711:IA==;2715:2715:IA==;2719:2719:IA==;2723:2723:IA" +
                "==;2727:2727:IA==;2731:2731:IA==;2735:2735:IA==;2739:2739:IA==;2743:2743:IA==;2747:2747:IA" +
                "==;2751:2751:IA==;2755:2755:IA==;2759:2759:IA==;2763:2763:IA==;2767:2767:IA==;2771:2771:IA" +
                "==;2775:2775:IA==;2779:2779:IA==;2783:2783:IA==;2787:2787:IA==;2791:2791:IA==;2795:2795:IA" +
                "==;2799:2799:IA==;2803:2803:IA==;2807:2807:IA==;2811:2811:IA==;2815:2815:IA==;2819:2819:IA" +
                "==;2823:2823:IA==;2827:2827:IA==;2831:2831:IA==;2835:2835:IA==;2839:2839:IA==;2843:2843:IA" +
                "==;2847:2847:IA==;2851:2851:IA==;2855:2855:IA==;2859:2859:IA==;2863:2863:IA==;2867:2867:IA" +
                "==;2871:2871:IA==;2875:2875:IA==;2879:2879:IA==;2883:2883:IA==;2887:2887:IA==;2891:2891:IA" +
                "==;2895:2895:IA==;2899:2899:IA==;2903:2903:IA==;2907:2907:IA==;2911:2911:IA==;2915:2915:IA" +
                "==;2919:2919:IA==;2923:2923:IA==;2927:2927:IA==;2931:2931:IA==;2935:2935:IA==;2939:2939:IA" +
                "==;2943:2943:IA==;2947:2947:IA==;2951:2951:IA==;2955:2955:IA==;2959:2959:IA==;2963:2963:IA" +
                "==;2967:2967:IA==;2971:2971:IA==;2975:2975:IA==;2979:2979:IA==;2983:2983:IA==;2987:2987:IA" +
                "==;2991:2991:IA==;2995:2995:IA==;2999:2999:IA==;3003:3003:IA==;3007:3007:IA==;3011:3011:IA" +
                "==;3015:3015:IA==;3019:3019:IA==;3023:3023:IA==;3027:3027:IA==;3031:3031:IA==;3035:3035:IA" +
                "==;3039:3039:IA==;3043:3043:IA==;3047:3047:IA==;3051:3051:IA==;3055:3055:IA==;3059:3059:IA" +
                "==;3063:3063:IA==;3067:3067:IA==;3071:3071:IA==;3075:3075:IA==;3079:3079:IA==;3083:3083:IA" +
                "==;3087:3087:IA==;3091:3091:IA==;3095:3095:IA==;3099:3099:IA==;3103:3103:IA==;3107:3107:IA" +
                "==;3111:3111:IA==;3115:3115:IA==;3119:3119:IA==;3123:3123:IA==;3127:3127:IA==;3131:3131:IA" +
                "==;3135:3135:IA==;3139:3139:IA==;3143:3143:IA==;3147:3147:IA==;3151:3151:IA==;3155:3155:IA" +
                "==;3159:3159:IA==;3163:3163:IA==;3167:3167:IA==;3171:3171:IA==;3175:3175:IA==;3179:3179:IA" +
                "==;3183:3183:IA==;3187:3187:IA==;3191:3191:IA==;3195:3195:IA==;3199:3199:IA==;3203:3203:IA" +
                "==;3207:3207:IA==;3211:3211:IA==;3215:3215:IA==;3219:3219:IA==;3223:3223:IA==;3227:3227:IA" +
                "==;3231:3231:IA==;3235:3235:IA==;3239:3239:IA==;3243:3243:IA==;3247:3247:IA==;3251:3251:IA" +
                "==;3255:3255:IA==;3259:3259:IA==;3263:3263:IA==;3267:3267:IA==;3271:3271:IA==;3275:3275:IA" +
                "==;3279:3279:IA==;3283:3283:IA==;3287:3287:IA==;3291:3291:IA==;3295:3295:IA==;3299:3299:IA" +
                "==;3303:3303:IA==;3307:3307:IA==;3311:3311:IA==;3315:3315:IA==;3319:3319:IA==;3323:3323:IA" +
                "==;3327:3327:IA==;3331:3331:IA==;3335:3335:IA==;3339:3339:IA==;3343:3343:IA==;3347:3347:IA" +
                "==;3351:3351:IA==;3355:3355:IA==;3359:3359:IA==;3363:3363:IA==;3367:3367:IA==;3371:3371:IA" +
                "==;3375:3375:IA==;3379:3379:CSA=",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace(
            nazev = "u_bst_odkazy_crlf",
            popis = "BinarySecurityToken zalomený znakovými odkazy &#13;&#10;",
            zmeny = "935:935:JiMxMzsmIzEwOw==;1011:1011:JiMxMzsmIzEwOw==;1087:1087:JiMxMzsmIzEwOw==;1163:1163:J" +
                "iMxMzsmIzEwOw==;1239:1239:JiMxMzsmIzEwOw==;1315:1315:JiMxMzsmIzEwOw==;1391:1391:JiMxMzsmIz" +
                "EwOw==;1467:1467:JiMxMzsmIzEwOw==;1543:1543:JiMxMzsmIzEwOw==;1619:1619:JiMxMzsmIzEwOw==;16" +
                "95:1695:JiMxMzsmIzEwOw==;1771:1771:JiMxMzsmIzEwOw==;1847:1847:JiMxMzsmIzEwOw==;1923:1923:J" +
                "iMxMzsmIzEwOw==;1999:1999:JiMxMzsmIzEwOw==;2075:2075:JiMxMzsmIzEwOw==;2151:2151:JiMxMzsmIz" +
                "EwOw==;2227:2227:JiMxMzsmIzEwOw==;2303:2303:JiMxMzsmIzEwOw==;2379:2379:JiMxMzsmIzEwOw==;24" +
                "55:2455:JiMxMzsmIzEwOw==;2531:2531:JiMxMzsmIzEwOw==;2607:2607:JiMxMzsmIzEwOw==;2683:2683:J" +
                "iMxMzsmIzEwOw==;2759:2759:JiMxMzsmIzEwOw==;2835:2835:JiMxMzsmIzEwOw==;2911:2911:JiMxMzsmIz" +
                "EwOw==;2987:2987:JiMxMzsmIzEwOw==;3063:3063:JiMxMzsmIzEwOw==;3139:3139:JiMxMzsmIzEwOw==;32" +
                "15:3215:JiMxMzsmIzEwOw==;3291:3291:JiMxMzsmIzEwOw==;3367:3367:JiMxMzsmIzEwOw==",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace(
            nazev = "u_bst_odkaz_znaku",
            popis = "první znak BinarySecurityToken jako znakový odkaz",
            zmeny = "859:860:JiM3Nzs=",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace(
            nazev = "u_sv_mime_crlf",
            popis = "SignatureValue s MIME zalomením CRLF po 76 znacích",
            zmeny = "4003:4003:DQo=;4079:4079:DQo=;4155:4155:DQo=;4231:4231:DQo=;4307:4307:DQo=;4383:4383:DQo=;" +
                "4459:4459:DQo=;4535:4535:DQo=;4611:4611:DQo=;4687:4687:DQo=",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace(
            nazev = "u_bst_poradi_atributu",
            popis = "BinarySecurityToken s jiným pořadím atributů",
            zmeny = "591:651:;857:857:IiB3c3U6SWQ9IlNlY3VyaXR5VG9rZW4tMjM4ZTQzODctOGFjNC00MTEwLThkOTEtOTg2YTYyY" +
                "mNhMDdk",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace(
            nazev = "u_bst_jiny_prefix",
            popis = "BinarySecurityToken a wsu:Id s jinými prefixy týchž URI",
            zmeny = "566:570:dA==;591:591:eG1sbnM6dD0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcv;593:593:cy8yMDA0LzAx" +
                "L29hc2lzLTIwMDQwMS13c3Mtd3NzZWN1cml0eS1zZWNleHQtMS4wLnhzZCIgeG1sbnM6dT0iaHR0cDovL2RvY3Mub2" +
                "FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAwNDAxLXdzcy13c3NlY3VyaXR5LXV0aWxpdHktMS4wLnhz" +
                "ZCIg;3381:3385:dA==",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace(
            nazev = "u_apostrofy_str",
            popis = "atributy wsse:Reference v apostrofech",
            zmeny = "4771:4772:Jw==;4823:4824:Jw==;4835:4836:Jw==;4921:4922:Jw==",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace(
            nazev = "u_odkaz_v_uri_str",
            popis = "URI v SecurityTokenReference se znakovým odkazem",
            zmeny = "4786:4787:JiM0NTs=",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace(
            nazev = "u_odkaz_v_uri_reference",
            popis = "URI v podepsané Reference se znakovým odkazem (c14n stejné)",
            zmeny = "3660:3661:JiM0NTs=",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace(
            nazev = "u_si_par_misto_prazdneho",
            popis = "prázdné prvky SignedInfo jako pár tagů (c14n stejné)",
            zmeny = "3551:3551:Pjw=;3552:3552:Q2Fub25pY2FsaXphdGlvbk1ldGhvZA==",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace(
            nazev = "u_si_redundantni_xmlns",
            popis = "SignedInfo znovu deklaruje výchozí NS (stejné URI)",
            zmeny = "3472:3472:IHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIg==",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace(
            nazev = "u_si_redundantni_xmlns_dite",
            popis = "Transform znovu deklaruje výchozí NS (stejné URI)",
            zmeny = "3734:3734:eG1sbnM9Imh0dHA6Ly93d3cudzMub3JnLzIwMDAvMDkveG1sZHNpZyMiIA==",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace(
            nazev = "u_si_nepouzita_deklarace",
            popis = "nepoužitá deklarace na SignedInfo",
            zmeny = "3472:3472:IHhtbG5zOng9InVybjp4Ig==",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace(
            nazev = "u_body_par_misto_prazdneho",
            popis = "Hlavicka jako pár tagů",
            zmeny = "5188:5188:Pjw=;5189:5189:ZWV0OkhsYXZpY2th",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace("u_body_apostrofy", "pok v apostrofech", "5209:5210:Jw==;5249:5250:Jw==", "OVEREN", "JINE_PROSTREDI"),
        Mutace(
            nazev = "u_body_poradi_atributu",
            popis = "test před pok",
            zmeny = "5205:5205:dGVzdD0idHJ1ZSIg;5249:5261:",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace(
            nazev = "u_body_znakove_odkazy",
            popis = "pok a uuid_zpravy se znakovými odkazy",
            zmeny = "5114:5115:JiM1MTs=;5218:5219:JiM0NTs=",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace(
            nazev = "u_body_mezery_v_tagu",
            popis = "mezery a LF mezi atributy a před />",
            zmeny = "5204:5204:CiA=;5262:5262:ICA=",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace("u_body_mezera_v_koncovem_tagu", "mezera v koncovém tagu", "5277:5277:IA==", "OVEREN", "JINE_PROSTREDI"),
        Mutace(
            nazev = "u_odpoved_redundantni_eet",
            popis = "Odpoved znovu deklaruje eet (stejné URI)",
            zmeny = "5086:5086:IHhtbG5zOmVldD0iaHR0cDovL2ZzLmdvdi5jei9lZXQvc2NoZW1hL3Y0Ig==",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace(
            nazev = "u_eet_jen_na_odpovedi",
            popis = "deklarace eet přesunutá z Envelope na Odpoved",
            zmeny = "56:99:;5086:5086:IHhtbG5zOmVldD0iaHR0cDovL2ZzLmdvdi5jei9lZXQvc2NoZW1hL3Y0Ig==",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace(
            nazev = "u_body_hex_odkazy",
            popis = "pok s hexadecimálním znakovým odkazem",
            zmeny = "5218:5219:JiN4MmQ7",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace(
            nazev = "u_body_mezera_pred_gt",
            popis = "mezera a LF před > v tagu Body",
            zmeny = "5022:5022:Cg==;5073:5073:IA==",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace(
            nazev = "u_si_lf_v_tagu",
            popis = "LF a mezery mezi jménem a atributem v podepsané Reference",
            zmeny = "3649:3649:CiAgICAg",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace(
            nazev = "u_si_apostrofy",
            popis = "atribut SignatureMethod v apostrofech",
            zmeny = "3583:3584:Jw==;3633:3634:Jw==",
            pg = "OVEREN",
            produkce = "JINE_PROSTREDI",
        ),
        Mutace(
            nazev = "r_body_pred_header",
            popis = "Body před Header",
            zmeny = "506:506:Pjxzb2FwZW52OkJvZHkgd3N1OklkPSJCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJjLTk4NmE2MmJjZG" +
                "VmYiI+PGVldDpPZHBvdmVkPjxlZXQ6SGxhdmlja2EgdXVpZF96cHJhdnk9IjMzYTRkZTE5LTAyODktNDczNC1hMzhk" +
                "LWFhOGZjNjk4Y2NlNSIgZGF0X3ByaWo9IjIwMjYtMTItMTZUMTU6MTg6MDkrMDE6MDAiLz48ZWV0OlBvdHZyemVuaS" +
                "Bwb2s9ImMwNTE3OGI3LTYwMzktNDg5ZS1hZDVmLTk4NmE2MmJjMWI5MS1mZiIgdGVzdD0idHJ1ZSIvPjwvZWV0Ok9k" +
                "cG92ZWQ+PC9zb2FwZW52OkJvZHk=;5010:5294:",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace(
            nazev = "r_body_v_security",
            popis = "podepsané Body v Security, podvržené v obálce",
            zmeny = "4977:5010:;5295:5295:d3NzZTpTZWN1cml0eT48L3NvYXBlbnY6SGVhZGVyPjxzb2FwZW52OkJvZHk+PGVldDpPZ" +
                "HBvdmVkPjxlZXQ6SGxhdmlja2EgdXVpZF96cHJhdnk9IjMzYTRkZTE5LTAyODktNDczNC1hMzhkLWFhOGZjNjk4Y2N" +
                "lNSIgZGF0X3ByaWo9IjIwMjYtMTItMTZUMTU6MTg6MDkrMDE6MDAiLz48ZWV0OlBvdHZyemVuaSBwb2s9ImQwNTE3O" +
                "GI3LTYwMzktNDg5ZS1hZDVmLTk4NmE2MmJjMWI5MS1mZiIgdGVzdD0idHJ1ZSIvPjwvZWV0Ok9kcG92ZWQ+PC9zb2F" +
                "wZW52OkJvZHk+PC8=",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace(
            nazev = "r_body_v_headeru_pred_security",
            popis = "podepsané Body první v Header, podvržené v obálce",
            zmeny = "522:522:Pjxzb2FwZW52OkJvZHkgd3N1OklkPSJCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJjLTk4NmE2MmJjZG" +
                "VmYiI+PGVldDpPZHBvdmVkPjxlZXQ6SGxhdmlja2EgdXVpZF96cHJhdnk9IjMzYTRkZTE5LTAyODktNDczNC1hMzhk" +
                "LWFhOGZjNjk4Y2NlNSIgZGF0X3ByaWo9IjIwMjYtMTItMTZUMTU6MTg6MDkrMDE6MDAiLz48ZWV0OlBvdHZyemVuaS" +
                "Bwb2s9ImMwNTE3OGI3LTYwMzktNDg5ZS1hZDVmLTk4NmE2MmJjMWI5MS1mZiIgdGVzdD0idHJ1ZSIvPjwvZWV0Ok9k" +
                "cG92ZWQ+PC9zb2FwZW52OkJvZHk=;5022:5073:;5210:5211:ZA==",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace(
            nazev = "r_body_jen_v_headeru",
            popis = "podepsané Body v Header, obálka bez Body",
            zmeny = "4993:5010:;5303:5303:SGVhZGVyPjwvc29hcGVudjo=",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace(
            nazev = "r_body_v_keyinfo",
            popis = "podepsané Body v KeyInfo, podvržené v obálce",
            zmeny = "4955:5010:;5295:5295:S2V5SW5mbz48L1NpZ25hdHVyZT48L3dzc2U6U2VjdXJpdHk+PC9zb2FwZW52OkhlYWRlc" +
                "j48c29hcGVudjpCb2R5PjxlZXQ6T2Rwb3ZlZD48ZWV0OkhsYXZpY2thIHV1aWRfenByYXZ5PSIzM2E0ZGUxOS0wMjg" +
                "5LTQ3MzQtYTM4ZC1hYThmYzY5OGNjZTUiIGRhdF9wcmlqPSIyMDI2LTEyLTE2VDE1OjE4OjA5KzAxOjAwIi8+PGVld" +
                "DpQb3R2cnplbmkgcG9rPSJkMDUxNzhiNy02MDM5LTQ4OWUtYWQ1Zi05ODZhNjJiYzFiOTEtZmYiIHRlc3Q9InRydWU" +
                "iLz48L2VldDpPZHBvdmVkPjwvc29hcGVudjpCb2R5Pjwv",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace(
            nazev = "r_body_v_obalovem_prvku",
            popis = "Body zabalené do cizího prvku",
            zmeny = "5010:5010:eDpPYmFsIHhtbG5zOng9InVybjp4Ij48;5295:5295:eDpPYmFsPjwv",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace(
            nazev = "r_body_soap12",
            popis = "Body v NS SOAP 1.2",
            zmeny = "5011:5017:MTI=;5022:5022:IHhtbG5zOnMxMj0iaHR0cDovL3d3dy53My5vcmcvMjAwMy8wNS9zb2FwLWVudmVsb" +
                "3BlIg==;5281:5287:MTI=",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace(
            nazev = "r_obalka_soap12",
            popis = "celá obálka v NS SOAP 1.2",
            zmeny = "416:423:d3d3;424:431:dzM=;436:436:MjAwMy8wNS8=;440:441:LQ==;449:450:",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace(
            nazev = "r_body_alias_soap",
            popis = "Body s prefixem soap (c14n vykreslí jiný prefix)",
            zmeny = "5014:5017:;5284:5287:",
            pg = "NEOVEREN_DIGEST",
            produkce = "NEOVEREN_DIGEST",
        ),
        Mutace("r_body_bez_id", "Body bez wsu:Id", "5022:5073:", "NEOVEREN_REFERENCE", "NEOVEREN_REFERENCE"),
        Mutace(
            nazev = "r_token_bez_id",
            popis = "BinarySecurityToken bez wsu:Id",
            zmeny = "590:650:",
            pg = "NEOVEREN_KLIC_INFO",
            produkce = "NEOVEREN_KLIC_INFO",
        ),
        Mutace(
            nazev = "r_token_id_body",
            popis = "BinarySecurityToken s Id Body, STR na něj (duplicitní wsu:Id)",
            zmeny = "599:600:Qm9keS03Mw==;601:612:MTdkYjk=;613:617:MDViNi0=;618:621:YjRk;624:624:Mg==;625:636:;" +
                "645:648:;649:649:ZWZi;4773:4774:Qm9keS03Mw==;4775:4786:MTdkYjk=;4787:4791:MDViNi0=;4792:47" +
                "95:YjRk;4798:4798:Mg==;4799:4810:;4819:4822:;4823:4823:ZWZi",
            pg = "NEOVEREN_REFERENCE",
            produkce = "NEOVEREN_REFERENCE",
        ),
        Mutace(
            nazev = "r_id_body_na_str",
            popis = "wsu:Id Body zdvojené na SecurityTokenReference",
            zmeny = "4742:4742:d3N1OklkPSJCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJjLTk4NmE2MmJjZGVmYiIg",
            pg = "NEOVEREN_REFERENCE",
            produkce = "NEOVEREN_REFERENCE",
        ),
        Mutace(
            nazev = "r_id_body_na_signaturevalue",
            popis = "wsu:Id Body zdvojené na SignatureValue",
            zmeny = "4002:4002:IHdzdTpJZD0iQm9keS03M2UxN2RiOS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIi",
            pg = "NEOVEREN_REFERENCE",
            produkce = "NEOVEREN_REFERENCE",
        ),
        Mutace(
            nazev = "r_id_body_na_header",
            popis = "wsu:Id Body zdvojené na Header",
            zmeny = "522:522:IHdzdTpJZD0iQm9keS03M2UxN2RiOS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIi",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace(
            nazev = "r_id_body_na_obalce",
            popis = "wsu:Id Body zdvojené na Envelope",
            zmeny = "56:56:IHdzdTpJZD0iQm9keS03M2UxN2RiOS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIi",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace(
            nazev = "r_id_body_na_security",
            popis = "wsu:Id Body zdvojené na Security",
            zmeny = "563:563:IiB3c3U6SWQ9IkJvZHktNzNlMTdkYjktMDViNi00YjRkLThhMmMtOTg2YTYyYmNkZWZi",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace(
            nazev = "r_id_body_na_signature",
            popis = "wsu:Id Body zdvojené na Signature",
            zmeny = "3417:3417:d3N1OklkPSJCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJjLTk4NmE2MmJjZGVmYiIg",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace(
            nazev = "r_id_body_na_signedinfo",
            popis = "wsu:Id na SignedInfo",
            zmeny = "3472:3472:IHdzdTpJZD0ic2ki",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace(
            nazev = "r_id_tokenu_jine",
            popis = "BinarySecurityToken s jiným wsu:Id než STR",
            zmeny = "613:649:eA==",
            pg = "NEOVEREN_KLIC_INFO",
            produkce = "NEOVEREN_KLIC_INFO",
        ),
        Mutace(
            nazev = "r_id_body_jiny_prefix",
            popis = "wsu:Id Body s jiným prefixem (c14n vykreslí jiný prefix)",
            zmeny = "5023:5023:eG1sbnM6dT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcv;5025:5025:cy8yMDA0LzAxL29hc2lzL" +
                "TIwMDQwMS13c3Mtd3NzZWN1cml0eS11dGlsaXR5LTEuMC54c2QiIA==",
            pg = "NEOVEREN_DIGEST",
            produkce = "NEOVEREN_DIGEST",
        ),
        Mutace(
            nazev = "r_uri_jina_velikost",
            popis = "Reference URI s velkými písmeny",
            zmeny = "3657:3660:T0RZ;3663:3664:RQ==;3666:3668:REI=;3672:3673:Qg==;3676:3677:Qg==;3678:3679:RA==;" +
                "3681:3682:QQ==;3683:3684:Qw==;3688:3689:QQ==;3691:3697:QkNERUZC",
            pg = "NEOVEREN_REFERENCE",
            produkce = "NEOVEREN_REFERENCE",
        ),
        Mutace(
            nazev = "r_wsu_id_na_strref",
            popis = "wsu:Id navíc na wsse:Reference",
            zmeny = "4767:4767:d3N1OklkPSJyIiA=",
            pg = "NEOVEREN_KLIC_INFO",
            produkce = "NEOVEREN_KLIC_INFO",
        ),
        Mutace(
            nazev = "r_id_bez_ns_body",
            popis = "Body s Id bez NS místo wsu:Id",
            zmeny = "5023:5027:",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace(
            nazev = "r_id_bez_ns_token",
            popis = "BinarySecurityToken s Id bez NS",
            zmeny = "591:595:",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace(
            nazev = "r_ID_na_tokenu",
            popis = "ID navíc na BinarySecurityToken",
            zmeny = "590:590:IElEPSJ0Ig==",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace(
            nazev = "r_id_na_keyinfo",
            popis = "Id na KeyInfo",
            zmeny = "4712:4712:IElkPSJrIg==",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace(
            nazev = "r_id_cizi_ns_token",
            popis = "x:Id v cizím NS na BinarySecurityToken",
            zmeny = "590:590:IHhtbG5zOng9InVybjp4IiB4OklkPSJ0Ig==",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace(
            nazev = "r_signature_v_body",
            popis = "Signature v podepsaném Body",
            zmeny = "5088:5088:U2lnbmF0dXJlIHhtbG5zPSJ1cm46eCIvPjw=",
            pg = "NEOVEREN_VICE_PODPISU",
            produkce = "NEOVEREN_VICE_PODPISU",
        ),
        Mutace(
            nazev = "r_signature_cizi_ns",
            popis = "prázdná Signature v cizím NS v Header",
            zmeny = "522:522:Pjx4OlNpZ25hdHVyZSB4bWxuczp4PSJ1cm46eCIv",
            pg = "NEOVEREN_VICE_PODPISU",
            produkce = "NEOVEREN_VICE_PODPISU",
        ),
        Mutace(
            nazev = "r_signature_kopie_v_headeru",
            popis = "kopie Signature v Header za Security",
            zmeny = "4993:4993:U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNpZ25l" +
                "ZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLz" +
                "EwL3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcv" +
                "MjAwMS8wNC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS" +
                "0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxn" +
                "b3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz" +
                "4KICAgIDxEaWdlc3RNZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEy" +
                "NTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5aTW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PT" +
                "wvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5TdzBL" +
                "U2Z5S3NuR2JFcXVJRzRsb3ZOVGdSQXRzdkhDMXFkRUljY3c4T2xwUkIzL3h0SEN6TGxlY0JGcTcvbVRhcCs3UDJyc1" +
                "lCeEdBUFFGcmp3L1llUFBaQTgzVW1kQlhrRTRod3ZxMERuQmtKRDJ1RUZyTnhla0IraHV1emhuK25XaXlPS00xYkRD" +
                "eTlQZW42ajBhd3pXS280MjVFZEIwUkRXS2dia2JUNHh0VmpiSGVhYjlkU3R5blRjOFVlV0NTU2NiT1k4a3dRc3NNOV" +
                "NYLzVjd0FkVEpGTTEwRURlUXdpL09zUmhtYlF1V05KZVFIT3dEeEx2azI2RldjTDl5TjcwYVQza202R0psNmJpNVZq" +
                "WkMrMW5hakhaSHdtQkNZelBYcUNqcHRSMlRRc3Zzc2JPMHY0TUxxNHAyYTRFa05Yai9xQkVZNm5YL0N1a1BJbVl0ZU" +
                "RvYURNS0RydGI4YUVvYUNiVDlWUkJQUW1WUVNPWHlIYkNWWnRWVEZQYlNXS3pxRkk0Y2tHd2haSmFzQ0NhZEM0YlhO" +
                "ckNtc2lKZEUzL2d5K1ZXMHRPYUZoa1JFelMvaVZEaDVyMnZiSE1ZN056dzNBWlBRZ0JpTGxsMGQ5c3dnOVJvUS9kRj" +
                "E0b1IvWjhtZ2tUZVlSaXp6N29YRmErUzl0T3ZGZzZra2VsTlZJVklLZG1tVDVmUEpNNnY2SDhqTm1ITlNZb1RTWjZB" +
                "MUgvVUE4NDExeUJXaE9UR0Q2ekNTMk01TGJyd2xObTlVVjhndGpmdWF1d1BCUDZWd3JTdTdjWXpHNmRWd3FSTklPMH" +
                "R1WXFXMjE3VUc5MUtITXowNjkzblVaMzIva2o0WVF3RXdJZE9vNnkxNTVmWDlGbnkvTzhlNDR0bHN6OHZod0d5TDFV" +
                "TE50OD08L1NpZ25hdHVyZVZhbHVlPjxLZXlJbmZvPjx3c3NlOlNlY3VyaXR5VG9rZW5SZWZlcmVuY2UgeG1sbnM9Ii" +
                "I+PHdzc2U6UmVmZXJlbmNlIFVSST0iI1NlY3VyaXR5VG9rZW4tMjM4ZTQzODctOGFjNC00MTEwLThkOTEtOTg2YTYy" +
                "YmNhMDdkIiBWYWx1ZVR5cGU9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMD" +
                "QwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiLz48L3dzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
                "ZT48L0tleUluZm8+PC9TaWduYXR1cmU+PA==",
            pg = "NEOVEREN_VICE_PODPISU",
            produkce = "NEOVEREN_VICE_PODPISU",
        ),
        Mutace(
            nazev = "r_signature_mimo_security",
            popis = "Signature v Header mimo Security",
            zmeny = "3407:3407:L3dzc2U6U2VjdXJpdHk+PA==;4978:4994:",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace(
            nazev = "r_signature_pred_tokenem",
            popis = "Signature před BinarySecurityToken",
            zmeny = "564:564:PjxTaWduYXR1cmUgeG1sbnM9Imh0dHA6Ly93d3cudzMub3JnLzIwMDAvMDkveG1sZHNpZyMiPgo8U2lnbm" +
                "VkSW5mbz4KICA8Q2Fub25pY2FsaXphdGlvbk1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEv" +
                "MTAveG1sLWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1cmVNZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy" +
                "8yMDAxLzA0L3htbGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+CiAgPFJlZmVyZW5jZSBVUkk9IiNCb2R5LTczZTE3ZGI5" +
                "LTA1YjYtNGI0ZC04YTJjLTk4NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAgICAgPFRyYW5zZm9ybSBBbG" +
                "dvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAgPC9UcmFuc2Zvcm1z" +
                "PgogICAgPERpZ2VzdE1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZW5jI3NoYT" +
                "I1NiIvPgogICAgPERpZ2VzdFZhbHVlPlpNb051bTRQQXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZaXc9" +
                "PC9EaWdlc3RWYWx1ZT4KICA8L1JlZmVyZW5jZT4KPC9TaWduZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPlN3ME" +
                "tTZnlLc25HYkVxdUlHNGxvdk5UZ1JBdHN2SEMxcWRFSWNjdzhPbHBSQjMveHRIQ3pMbGVjQkZxNy9tVGFwKzdQMnJz" +
                "WUJ4R0FQUUZyancvWWVQUFpBODNVbWRCWGtFNGh3dnEwRG5Ca0pEMnVFRnJOeGVrQitodXV6aG4rbldpeU9LTTFiRE" +
                "N5OVBlbjZqMGF3eldLbzQyNUVkQjBSRFdLZ2JrYlQ0eHRWamJIZWFiOWRTdHluVGM4VWVXQ1NTY2JPWThrd1Fzc005" +
                "U1gvNWN3QWRUSkZNMTBFRGVRd2kvT3NSaG1iUXVXTkplUUhPd0R4THZrMjZGV2NMOXlONzBhVDNrbTZHSmw2Ymk1Vm" +
                "paQysxbmFqSFpId21CQ1l6UFhxQ2pwdFIyVFFzdnNzYk8wdjRNTHE0cDJhNEVrTlhqL3FCRVk2blgvQ3VrUEltWXRl" +
                "RG9hRE1LRHJ0YjhhRW9hQ2JUOVZSQlBRbVZRU09YeUhiQ1ZadFZURlBiU1dLenFGSTRja0d3aFpKYXNDQ2FkQzRiWE" +
                "5yQ21zaUpkRTMvZ3krVlcwdE9hRmhrUkV6Uy9pVkRoNXIydmJITVk3Tnp3M0FaUFFnQmlMbGwwZDlzd2c5Um9RL2RG" +
                "MTRvUi9aOG1na1RlWVJpeno3b1hGYStTOXRPdkZnNmtrZWxOVklWSUtkbW1UNWZQSk02djZIOGpObUhOU1lvVFNaNk" +
                "ExSC9VQTg0MTF5QldoT1RHRDZ6Q1MyTTVMYnJ3bE5tOVVWOGd0amZ1YXV3UEJQNlZ3clN1N2NZekc2ZFZ3cVJOSU8w" +
                "dHVZcVcyMTdVRzkxS0hNejA2OTNuVVozMi9rajRZUXdFd0lkT282eTE1NWZYOUZueS9POGU0NHRsc3o4dmh3R3lMMV" +
                "VMTnQ4PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5jZSB4bWxucz0i" +
                "Ij48d3NzZTpSZWZlcmVuY2UgVVJJPSIjU2VjdXJpdHlUb2tlbi0yMzhlNDM4Ny04YWM0LTQxMTAtOGQ5MS05ODZhNj" +
                "JiY2EwN2QiIFZhbHVlVHlwZT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAw" +
                "NDAxLXdzcy14NTA5LXRva2VuLXByb2ZpbGUtMS4wI1g1MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbm" +
                "NlPjwvS2V5SW5mbz48L1NpZ25hdHVyZQ==;3407:4977:",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace(
            nazev = "r_ref_na_token",
            popis = "Reference na BinarySecurityToken",
            zmeny = "3656:3657:U2VjdXJpdHlU;3658:3660:a2Vu;3661:3661:MjM4ZTQzOA==;3662:3679:;3682:3683:;3684:36" +
                "84:NC00MTEwLThkOTE=;3693:3693:YTA3;3694:3697:",
            pg = "NEOVEREN_REFERENCE",
            produkce = "NEOVEREN_REFERENCE",
        ),
        Mutace("r_ref_prazdna", "Reference URI=\"\"", "3655:3697:", "NEOVEREN_REFERENCE", "NEOVEREN_REFERENCE"),
        Mutace(
            nazev = "r_ref_xpointer",
            popis = "Reference URI=\"#xpointer(/)\"",
            zmeny = "3656:3657:eHA=;3658:3663:aW50;3664:3697:cigvKQ==",
            pg = "NEOVEREN_REFERENCE",
            produkce = "NEOVEREN_REFERENCE",
        ),
        Mutace("r_ref_bez_krizku", "Reference URI bez #", "3655:3656:", "NEOVEREN_REFERENCE", "NEOVEREN_REFERENCE"),
        Mutace(
            nazev = "r_ref_mezera",
            popis = "Reference URI s mezerou na konci",
            zmeny = "3697:3697:IA==",
            pg = "NEOVEREN_REFERENCE",
            produkce = "NEOVEREN_REFERENCE",
        ),
        Mutace("r_ref_dva_krizky", "Reference URI ##", "3656:3656:Iw==", "NEOVEREN_REFERENCE", "NEOVEREN_REFERENCE"),
        Mutace("r_ref_bez_uri", "Reference bez URI", "3649:3698:", "NEOVEREN_REFERENCE", "NEOVEREN_REFERENCE"),
        Mutace(
            nazev = "r_ref_type",
            popis = "Reference s atributem Type",
            zmeny = "3698:3698:IFR5cGU9Imh0dHA6Ly93d3cudzMub3JnLzIwMDAvMDkveG1sZHNpZyNPYmplY3Qi",
            pg = "NEOVEREN_REFERENCE",
            produkce = "NEOVEREN_REFERENCE",
        ),
        Mutace(
            nazev = "r_alg_c14n_inkluzivni",
            popis = "CanonicalizationMethod c14n 1.0",
            zmeny = "3529:3529:VFIv;3534:3537:UkVDLQ==;3540:3544:;3549:3550:LTIwMDEwMzE1",
            pg = "NEOVEREN_ALGORITMUS",
            produkce = "NEOVEREN_ALGORITMUS",
        ),
        Mutace(
            nazev = "r_alg_c14n_s_komentari",
            popis = "CanonicalizationMethod exc-c14n WithComments",
            zmeny = "3550:3550:V2l0aENvbW1lbnRz",
            pg = "NEOVEREN_ALGORITMUS",
            produkce = "NEOVEREN_ALGORITMUS",
        ),
        Mutace(
            nazev = "r_alg_rsa_sha512",
            popis = "SignatureMethod rsa-sha512",
            zmeny = "3630:3630:NTE=;3631:3633:",
            pg = "NEOVEREN_ALGORITMUS",
            produkce = "NEOVEREN_ALGORITMUS",
        ),
        Mutace(
            nazev = "r_alg_hmac",
            popis = "SignatureMethod hmac-sha1",
            zmeny = "3605:3606:MA==;3608:3609:OQ==;3617:3618:I2g=;3619:3625:;3626:3626:Yw==;3630:3633:MQ==",
            pg = "NEOVEREN_ALGORITMUS",
            produkce = "NEOVEREN_ALGORITMUS",
        ),
        Mutace(
            nazev = "r_alg_hmac_delka",
            popis = "SignatureMethod s HMACOutputLength",
            zmeny = "3634:3634:PjxITUFDT3V0cHV0TGVuZ3RoPjg8;3635:3635:SE1BQ091dHB1dExlbmd0aD48L1NpZ25hdHVyZU1ld" +
                "GhvZA==",
            pg = "NEOVEREN_ALGORITMUS",
            produkce = "NEOVEREN_ALGORITMUS",
        ),
        Mutace(
            nazev = "r_alg_digest_sha512",
            popis = "DigestMethod sha512",
            zmeny = "3871:3871:NTE=;3872:3874:",
            pg = "NEOVEREN_ALGORITMUS",
            produkce = "NEOVEREN_ALGORITMUS",
        ),
        Mutace(
            nazev = "r_alg_digest_sha1",
            popis = "DigestMethod sha1",
            zmeny = "3856:3857:MA==;3859:3860:OQ==;3864:3867:ZHNpZw==;3871:3874:MQ==",
            pg = "NEOVEREN_ALGORITMUS",
            produkce = "NEOVEREN_ALGORITMUS",
        ),
        Mutace(
            nazev = "r_alg_mezera",
            popis = "Algorithm s mezerou na konci",
            zmeny = "3633:3633:IA==",
            pg = "NEOVEREN_ALGORITMUS",
            produkce = "NEOVEREN_ALGORITMUS",
        ),
        Mutace(
            nazev = "r_alg_atribut_navic",
            popis = "CanonicalizationMethod s atributem navíc",
            zmeny = "3551:3551:IHg9IjEi",
            pg = "NEOVEREN_ALGORITMUS",
            produkce = "NEOVEREN_ALGORITMUS",
        ),
        Mutace(
            nazev = "r_transform_enveloped",
            popis = "Transform enveloped-signature místo exc-c14n",
            zmeny = "3766:3767:MA==;3768:3769:;3770:3770:OQ==;3774:3774:ZHNpZyNlbnZlbG9wZWQ=;3775:3775:c2lnbmF0" +
                "dXI=;3776:3784:",
            pg = "NEOVEREN_ALGORITMUS",
            produkce = "NEOVEREN_ALGORITMUS",
        ),
        Mutace(
            nazev = "r_transform_navic",
            popis = "druhý Transform enveloped-signature",
            zmeny = "3766:3766:MC8wOS94bWxkc2lnI2VudmVsb3BlZC1zaWduYXR1cmUiLz48VHJhbnNmb3JtIEFsZ29yaXRobT0iaHR0" +
                "cDovL3d3dy53My5vcmcvMjAw",
            pg = "NEOVEREN_ALGORITMUS",
            produkce = "NEOVEREN_ALGORITMUS",
        ),
        Mutace(
            nazev = "r_transform_dvakrat",
            popis = "exc-c14n dvakrát",
            zmeny = "3787:3787:PFRyYW5zZm9ybSBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRu" +
                "IyIvPg==",
            pg = "NEOVEREN_ALGORITMUS",
            produkce = "NEOVEREN_ALGORITMUS",
        ),
        Mutace(
            nazev = "r_transform_xpath",
            popis = "Transform s XPath",
            zmeny = "3785:3785:PjxYUGF0aD4xPA==;3786:3786:WFBhdGg+PC9UcmFuc2Zvcm0=",
            pg = "NEOVEREN_ALGORITMUS",
            produkce = "NEOVEREN_ALGORITMUS",
        ),
        Mutace(
            nazev = "r_transform_inclusive_ns",
            popis = "Transform s InclusiveNamespaces",
            zmeny = "3785:3785:PjxlYzpJbmNsdXNpdmVOYW1lc3BhY2VzIHhtbG5zOmVjPSJodHRwOg==;3786:3786:L3d3dy53My5vc" +
                "mcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIiBQcmVmaXhMaXN0PSJlZXQiLz48L1RyYW5zZm9ybQ==",
            pg = "NEOVEREN_ALGORITMUS",
            produkce = "NEOVEREN_ALGORITMUS",
        ),
        Mutace(
            nazev = "r_bez_transforms",
            popis = "Reference bez Transforms",
            zmeny = "3705:3811:",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace(
            nazev = "r_ki_keyname",
            popis = "KeyInfo s KeyName",
            zmeny = "4714:4717:Sw==;4718:4719:eU5hbWU+Rg==;4720:4924:;4926:4929:Sw==;4930:4938:;4939:4952:TmFt",
            pg = "NEOVEREN_KLIC_INFO",
            produkce = "NEOVEREN_KLIC_INFO",
        ),
        Mutace(
            nazev = "r_ki_x509data",
            popis = "KeyInfo s X509Data (tentýž certifikát)",
            zmeny = "4714:4915:;4919:4919:RGF0YT48WDUwOUNlcnRpZmljYXRlPk1JSUhYVENDQlVXZ0F3SUJBZ0lKQVFRcHduY0hBQ" +
                "mxPTUEwR0NTcUdTSWIzRFFFQkRRVUFNSG94SXpBaEJnTlZCQU1NR2trdVEwRWdVSFZpYkdsaklFTkJMMUpUUVNBd05" +
                "pOHlNREl5TVMwd0t3WURWUVFLRENSUWNuWnV3NjBnWTJWeWRHbG1hV3RoeEkxdXc2MGdZWFYwYjNKcGRHRXNJR0V1Y" +
                "3k0eEZ6QVZCZ05WQkdFTURrNVVVa05hTFRJMk5ETTVNemsxTVFzd0NRWURWUVFHRXdKRFdqQWVGdzB5TmpBMk1EZ3h" +
                "OREEyTkRSYUZ3MHlOekEyTURneE5EQTJOREZhTUlHYU1Tc3dLUVlEVlFRRERDSk9SVTlUVkZKRklDMGdjR3hoZVdke" +
                "WIzVnVaQ0J3Y205emRISmxaR2tnUlVWVU1Rc3dDUVlEVlFRR0V3SkRXakV0TUNzR0ExVUVDZ3drUjJWdVpYTERvV3h" +
                "1dzYwZ1ptbHVZVzdFalc3RHJTREZtV1ZrYVhSbGJITjBkc090TVJjd0ZRWURWUVJoREE1T1ZGSkRXaTAzTWpBNE1EQ" +
                "TBNekVXTUJRR0ExVUVCUk1OU1VOQklDMGdNVEkzTlRnMU16Q0NBaUl3RFFZSktvWklo;4920:4920:Y05BUUVCQlFB" +
                "RGdnSVBBRENDQWdvQ2dnSUJBTWliQitXTmFwYzV1NGpZOHlnN3pLYkpNOGVsN0VRUEltcUdDVTVRNys3MExyUkZNel" +
                "pOY1Ryek9EMjlDSkIyaFFIMHdXYVYyc0xOVzVPcXFPZ3crWFhwbGc2YnF0ZFgxMmMwa2svVjhJN281SGU3V2NYanJq" +
                ";4921:4922:T3EyVnZlYmE1N0I2ZnZkckVidGdWOStVdXQzd256UFowcFUwc0EzM3FOQjV3bk5ZY2p5eXhKRWZVQzc" +
                "zSHVhYm45MkRSNVpsRlJ1SUxGYmU3aDQ1QjhkTjZINVFweTk=;4923:4923:MjRDWGNpRm9PZlpUaEJHMnlYeTJVcU" +
                "hzeFVUWjF5bzNSWGp4dCtiS25hK2hhdWFSZDFwbWx0RG5rOHl0N2xmNjZMeUUvTjF1QlBJSEUwaHZ2UUhBNUtlTG1l" +
                "Z0ZvVEc3RnRRdERSS2R2UkxEVkZJaFBuT241VVBpSjVDbnFEaUVIZGFMTFc2d3Qxd25LZ1BNSkI2dmVQKys5US9LRW" +
                "IzaHdNVzgrSzlzWFRQeGx3VWtDZ0RwKzd3OTZRNTZhNHhEcHM0N2NDSDZIeTgvZmcza25DOWloUmFJSFBpSVIrSXdn" +
                "d1BybnB1RHVMT0o2VWpoY29SMVpsRUJ1TFcwR21NTjdIK2Q5aWtycFlOK0JRR1BPSWx5ckJTSHhPaEhTazhiVU1Cb3" +
                "diTFVBWHRuSW9RSHI5SXFxQkNyVjBSRU1aOGhxM1BiaDAzcFRkdWtkQnZCRWN1RGlUODZpd05qQWdhclp5anZaenF2" +
                "Vi9FdzZ1VUROLzNGVlJWU200cEsrZUZaa1I1alUza3VIZkFGeXpHRTFLQVBlaTBKZk5wVHd3ZWZONkR1T3FSbmh4dD" +
                "JCdWR5bEdONmJxZFhEYzgrT3E4SVJQTjIrVjBZL21YT1lNbEdjS2RwVkFnTUJBQUdqZ2dIRE1JSUJ2ekEyQmdOVkhS" +
                "RUVMekF0Z1JKbGNHOWtjRzl5WVVCbWN5NW5iM1l1WTNxZ0Z3WUtLd1lCQkFHQnVFZ0VCcUFKREFjeE1qYzFPRFV6TU" +
                "E0R0ExVWREd0VCL3dRRUF3SUY0REJGQmdOVkhTQUVQakE4TURBR0RTc0dBUVFCZ2JoSUNnRkhBUUV3SHpBZEJnZ3JC" +
                "Z0VGQlFjQ0FSWVJhSFIwY0RvdkwzZDNkeTVwWTJFdVkzb3dDQVlHQkFDUGVnRUJNRjhHQTFVZEh3UllNRll3S2FBbm" +
                "9DV0dJMmgwZEhBNkx5OXpZM0pzWkhBeExtbGpZUzVqZWk5d1kyRXlNbDl5YzJFdVkzSnNNQ21nSjZBbGhpTm9kSFJ3" +
                "T2k4dmMyTnliR1J3TWk1cFkyRXVZM292Y0dOaE1qSmZjbk5oTG1OeWJEQmpCZ2dyQmdFRkJRY0JBUVJYTUZVd0tRWU" +
                "lLd1lCQlFVSE1BS0dIV2gwZEhBNkx5OXpMbWxqWVM1amVpOXdZMkV5TWw5eWMyRXVZMlZ5TUNnR0NDc0dBUVVGQnpB" +
                "QmhoeG9kSFJ3T2k4dmIyTnpjQzVwWTJFdVkzb3ZjR05oTWpKZmNuTmhNQWtHQTFVZEV3UUNNQUF3SHdZRFZSMGpCQm" +
                "d3Rm9BVVgwcnRWUVJ2cVFSdmtCRFRxczRSUGFsNVdnb3dIUVlEVlIwT0JCWUVGRndkQWlxU2pKcHdKTjU2WGg2RzVi" +
                "aXdubnVKTUIwR0ExVWRKUVFXTUJRR0NDc0dBUVVGQndNRUJnZ3JCZ0VGQlFjREFqQU5CZ2txaGtpRzl3MEJBUTBGQU" +
                "FPQ0FnRUFma3g3R3VvRzFkeUlRTFljanpCQTAzc21PZ1htMVdTZGVrOWllK1RORVVVd0hERFJSK09jaVJueXZhUFpH" +
                "ZWFLQlBUVXpPKzhUWjIvbVRvWE9VaHdzR2pKSVc5VVJkNEJRUktnWVZRTERsVzYzTnYySFlWSUNFWnRaSzJZaHJaK3" +
                "BSZXprV0RjK3QvQWUzWDkrdnpkOUhyTGF0RGxlK1hNbTNWdWpWb1JBVGJDWSs2dUU5Tk5KNjIzMUZkdkpzcldjN0p0" +
                "ZjNYMTlFNVhSbmp3OFpqdVRCMjZvZWdxTXBzd1NGUUhteDBlakFwbDk1NWgrYitTZnJJQzNONlNQVzRiWE5oTmZaNG" +
                "drOXVyazA0V1FQR2JVV1N1c2thNlg4elR1VXA2Nk95Qm5MWExrVnNlTTg1cXFoMW90TVVleFM3REN5ODM0aW0xKzRF" +
                "SHowMHBEV3JnaGdFOVVCemhYRkQ0M3lCNEZRUUlBSmZSTVlWOTVxV3hreHJkMWhjVkhZaVZxb0JJSDNqYk9SUC9hcX" +
                "d1OFo4elBIb1AxdHNJTXdpWDBJTHd1ME14eThJSTlEcGJHM2Jkb2dpeStLTXl2ZmRDMXhCQ0x6Q3Q4ZTQ5M1ArYk1k" +
                "eFFkYzl0N1habEJhS0FXTytIM3lIL2dUVnVET0M5UWxNNlg1ODZsZTc5SjNVQ0FBVDVpYWdBV0p5VUJuaDAwVmJ0SE" +
                "hrTEJTOGJCWXcvOHhBUFh6Y2NkdzduT09rNG15RlBzYnE2UW8yNko5R3FBWlArSnU0TWFoYndsTkxiQU8vSUYzQm1K" +
                "MXNDSkFZVVRtVmhaTUMzV1NiQUd0a0tzM21EWHBmNDE4RW00ZkJhWVRCZktOdWF3UFJPbUQ3Ky91TUlBODhFQzg4Zj" +
                "B0bUhlQ3J2Z3BQdXhzND08L1g1MDlDZXJ0aWZpY2F0ZQ==;4926:4937:WDUwOURh;4938:4953:YQ==",
            pg = "NEOVEREN_KLIC_INFO",
            produkce = "NEOVEREN_KLIC_INFO",
        ),
        Mutace(
            nazev = "r_ki_keyvalue",
            popis = "KeyInfo s KeyValue",
            zmeny = "4714:4717:Sw==;4718:4726:;4727:4825:;4830:4841:;4842:4953:",
            pg = "NEOVEREN_KLIC_INFO",
            produkce = "NEOVEREN_KLIC_INFO",
        ),
        Mutace("r_ki_prazdny", "prázdné KeyInfo", "4712:4841:;4842:4963:", "NEOVEREN_KLIC_INFO", "NEOVEREN_KLIC_INFO"),
        Mutace(
            nazev = "r_ki_dva_str",
            popis = "dvě SecurityTokenReference",
            zmeny = "4955:4955:d3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlIHhtbG5zPSIiPjx3c3NlOlJlZmVyZW5jZSBVUkk9IiNT" +
                "ZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2MmJjYTA3ZCIgVmFsdWVUeXBlPSJodHRwOi" +
                "8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3NzLXg1MDktdG9rZW4tcHJvZmls" +
                "ZS0xLjAjWDUwOXYzIi8+PC93c3NlOlNlY3VyaXR5VG9rZW5SZWZlcmVuY2U+PA==",
            pg = "NEOVEREN_KLIC_INFO",
            produkce = "NEOVEREN_KLIC_INFO",
        ),
        Mutace(
            nazev = "r_ki_keyidentifier",
            popis = "STR s KeyIdentifier",
            zmeny = "4757:4758:Sw==;4759:4759:eUlkZW50aQ==;4760:4760:aQ==;4762:4824:;4922:4922:Pk1JSUhYVENDQlVX" +
                "Z0F3SUJBZ0lKPA==;4923:4923:d3NzZTpLZXlJZGVudGlmaWVy",
            pg = "NEOVEREN_KLIC_INFO",
            produkce = "NEOVEREN_KLIC_INFO",
        ),
        Mutace(
            nazev = "r_ki_embedded",
            popis = "STR s Embedded kopií tokenu (duplicitní wsu:Id)",
            zmeny = "4757:4758:RW1i;4759:4760:ZGQ=;4761:4761:ZD48d3NzZTpCaW5h;4762:4762:eVNlY3VyaXR5VG9r;4764:4" +
                "766:;4767:4769:d3N1Og==;4770:4770:ZA==;4772:4773:;4823:4823:IiBFbmNvZGluZ1R5cGU9Imh0dHA6Ly" +
                "9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3Mtc29hcC1tZXNzYWdlLXNlY3Vy" +
                "aXR5LTEuMCNCYXNlNjRCaW5hcnk=;4922:4922:Pk1JSUhYVENDQlVXZ0F3SUJBZ0lKQVFRcHduY0hBQmxPTUEwR0N" +
                "TcUdTSWIzRFFFQkRRVUFNSG94SXpBaEJnTlZCQU1NR2trdVEwRWdVSFZpYkdsaklFTkJMMUpUUVNBd05pOHlNREl5T" +
                "VMwd0t3WURWUVFLRENSUWNuWnV3NjBnWTJWeWRHbG1hV3RoeEkxdXc2MGdZWFYwYjNKcGRHRXNJR0V1Y3k0eEZ6QVZ" +
                "CZ05WQkdFTURrNVVVa05hTFRJMk5ETTVNemsxTVFzd0NRWURWUVFHRXdKRFdqQWVGdzB5TmpBMk1EZ3hOREEyTkRSY" +
                "UZ3MHlOekEyTURneE5EQTJOREZhTUlHYU1Tc3dLUVlEVlFRRERDSk9SVTlUVkZKRklDMGdjR3hoZVdkeWIzVnVaQ0J" +
                "3Y205emRISmxaR2tnUlVWVU1Rc3dDUVlEVlFRR0V3SkRXakV0TUNzR0ExVUVDZ3drUjJWdVpYTERvV3h1dzYwZ1ptb" +
                "HVZVzdFalc3RHJTREZtV1ZrYVhSbGJITjBkc090TVJjd0ZRWURWUVJoREE1T1ZGSkRXaTAzTWpBNE1EQTBNekVXTUJ" +
                "RR0ExVUVCUk1OU1VOQklDMGdNVEkzTlRnMU16Q0NBaUl3RFFZSktvWklodmNOQVFFQkJRQURnZ0lQQURDQ0Fnb0NnZ" +
                "0lCQU1pYkIrV05hcGM1dTRqWTh5Zzd6S2JKTThlbDdFUVBJbXFHQ1U1UTcrNzBMclJGTXpaTmNUcnpPRDI5Q0pCMmh" +
                "RSDB3V2FWMnNMTlc1T3FxT2d3K1hYcGxnNmJxdGRYMTJjMGtr;4923:4923:VjhJN281SGU3V2NYanJqM09xMlZ2ZW" +
                "JhNTdCNmZ2ZHJFYnRnVjkrVXV0M3duelBaMHBVMHNBMzNxTkI1d25OWWNqeXl4SkVmVUM3M0h1YWJuOTJEUjVabEZS" +
                "dUlMRmJlN2g0NUI4ZE42SDVRcHk5LzI0Q1hjaUZvT2ZaVGhCRzJ5WHkyVXFIc3hVVFoxeW8zUlhqeHQrYktuYStoYX" +
                "VhUmQxcG1sdERuazh5dDdsZjY2THlFL04xdUJQSUhFMGh2dlFIQTVLZUxtZWdGb1RHN0Z0UXREUktkdlJMRFZGSWhQ" +
                "bk9uNVVQaUo1Q25xRGlFSGRhTExXNnd0MXduS2dQTUpCNnZlUCsrOVEvS0ViM2h3TVc4K0s5c1hUUHhsd1VrQ2dEcC" +
                "s3dzk2UTU2YTR4RHBzNDdjQ0g2SHk4L2ZnM2tuQzlpaFJhSUhQaUlSK0l3Z3dQcm5wdUR1TE9KNlVqaGNvUjFabEVC" +
                "dUxXMEdtTU43SCtkOWlrcnBZTitCUUdQT0lseXJCU0h4T2hIU2s4YlVNQm93YkxVQVh0bklvUUhyOUlxcUJDclYwUk" +
                "VNWjhocTNQYmgwM3BUZHVrZEJ2QkVjdURpVDg2aXdOakFnYXJaeWp2WnpxdlYvRXc2dVVETi8zRlZSVlNtNHBLK2VG" +
                "WmtSNWpVM2t1SGZBRnl6R0UxS0FQZWkwSmZOcFR3d2VmTjZEdU9xUm5oeHQyQnVkeWxHTjZicWRYRGM4K09xOElSUE" +
                "4yK1YwWS9tWE9ZTWxHY0tkcFZBZ01CQUFHamdnSERNSUlCdnpBMkJnTlZIUkVFTHpBdGdSSmxjRzlrY0c5eVlVQm1j" +
                "eTVuYjNZdVkzcWdGd1lLS3dZQkJBR0J1RWdFQnFBSkRBY3hNamMxT0RVek1BNEdBMVVkRHdFQi93UUVBd0lGNERCRk" +
                "JnTlZIU0FFUGpBOE1EQUdEU3NHQVFRQmdiaElDZ0ZIQVFFd0h6QWRCZ2dyQmdFRkJRY0NBUllSYUhSMGNEb3ZMM2Qz" +
                "ZHk1cFkyRXVZM293Q0FZR0JBQ1BlZ0VCTUY4R0ExVWRId1JZTUZZd0thQW5vQ1dHSTJoMGRIQTZMeTl6WTNKc1pIQX" +
                "hMbWxqWVM1amVpOXdZMkV5TWw5eWMyRXVZM0pzTUNtZ0o2QWxoaU5vZEhSd09pOHZjMk55YkdSd01pNXBZMkV1WTNv" +
                "dmNHTmhNakpmY25OaExtTnliREJqQmdnckJnRUZCUWNCQVFSWE1GVXdLUVlJS3dZQkJRVUhNQUtHSFdoMGRIQTZMeT" +
                "l6TG1sallTNWplaTl3WTJFeU1sOXljMkV1WTJWeU1DZ0dDQ3NHQVFVRkJ6QUJoaHhvZEhSd09pOHZiMk56Y0M1cFky" +
                "RXVZM292Y0dOaE1qSmZjbk5oTUFrR0ExVWRFd1FDTUFBd0h3WURWUjBqQkJnd0ZvQVVYMHJ0VlFSdnFRUnZrQkRUcX" +
                "M0UlBhbDVXZ293SFFZRFZSME9CQllFRkZ3ZEFpcVNqSnB3Sk41NlhoNkc1Yml3bm51Sk1CMEdBMVVkSlFRV01CUUdD" +
                "Q3NHQVFVRkJ3TUVCZ2dyQmdFRkJRY0RBakFOQmdrcWhraUc5dzBCQVEwRkFBT0NBZ0VBZmt4N0d1b0cxZHlJUUxZY2" +
                "p6QkEwM3NtT2dYbTFXU2RlazlpZStUTkVVVXdIRERSUitPY2lSbnl2YVBaR2VhS0JQVFV6Tys4VFoyL21Ub1hPVWh3" +
                "c0dqSklXOVVSZDRCUVJLZ1lWUUxEbFc2M052MkhZVklDRVp0WksyWWhyWitwUmV6a1dEYyt0L0FlM1g5K3Z6ZDlIck" +
                "xhdERsZStYTW0zVnVqVm9SQVRiQ1krNnVFOU5OSjYyMzFGZHZKc3JXYzdKdGYzWDE5RTVYUm5qdzhaanVUQjI2b2Vn" +
                "cU1wc3dTRlFIbXgwZWpBcGw5NTVoK2IrU2ZySUMzTjZTUFc0YlhOaE5mWjRnazl1cmswNFdRUEdiVVdTdXNrYTZYOH" +
                "pUdVVwNjZPeUJuTFhMa1ZzZU04NXFxaDFvdE1VZXhTN0RDeTgzNGltMSs0RUh6MDBwRFdyZ2hnRTlVQnpoWEZENDN5" +
                "QjRGUVFJQUpmUk1ZVjk1cVd4a3hyZDFoY1ZIWWlWcW9CSUgzamJPUlAvYXF3dThaOHpQSG9QMXRzSU13aVgwSUx3dT" +
                "BNeHk4SUk5RHBiRzNiZG9naXkrS015dmZkQzF4QkNMekN0OGU0OTNQK2JNZHhRZGM5dDdYWmxCYUtBV08rSDN5SC9n" +
                "VFZ1RE9DOVFsTTZYNTg2bGU3OUozVUNBQVQ1aWFnQVdKeVVCbmgwMFZidEhIa0xCUzhiQll3Lzh4QVBYemNjZHc3bk" +
                "9PazRteUZQc2JxNlFvMjZKOUdxQVpQK0p1NE1haGJ3bE5MYkFPL0lGM0JtSjFzQ0pBWVVUbVZoWk1DM1dTYkFHdGtL" +
                "czNtRFhwZjQxOEVtNGZCYVlUQmZLTnVhd1BST21ENysvdU1JQTg4RUM4OGYwdG1IZUNydmdwUHV4czQ9PC93c3NlOk" +
                "JpbmFyeVNlY3VyaXR5VG9rZW4+PC93c3NlOkVtYmVkZGVk",
            pg = "NEOVEREN_REFERENCE",
            produkce = "NEOVEREN_REFERENCE",
        ),
        Mutace(
            nazev = "r_ki_str_bez_valuetype",
            popis = "wsse:Reference bez ValueType",
            zmeny = "4824:4922:",
            pg = "NEOVEREN_KLIC_INFO",
            produkce = "NEOVEREN_KLIC_INFO",
        ),
        Mutace(
            nazev = "r_ki_str_valuetype_jiny",
            popis = "wsse:Reference s ValueType PKCS7",
            zmeny = "4919:4919:UEtJUGF0aA==;4920:4921:MQ==",
            pg = "NEOVEREN_KLIC_INFO",
            produkce = "NEOVEREN_KLIC_INFO",
        ),
        Mutace(
            nazev = "r_ki_str_uri_bez_krizku",
            popis = "wsse:Reference URI bez #",
            zmeny = "4772:4773:",
            pg = "NEOVEREN_KLIC_INFO",
            produkce = "NEOVEREN_KLIC_INFO",
        ),
        Mutace(
            nazev = "r_ki_str_dite",
            popis = "wsse:Reference s dítětem",
            zmeny = "4922:4922:Pjx4OmEgeG1sbnM6eD0idXJuOngi;4923:4923:Pjwvd3NzZTpSZWZlcmVuY2U=",
            pg = "NEOVEREN_KLIC_INFO",
            produkce = "NEOVEREN_KLIC_INFO",
        ),
        Mutace("r_ki_text", "text v KeyInfo", "4713:4713:eA==", "NEOVEREN_KLIC_INFO", "NEOVEREN_KLIC_INFO"),
        Mutace(
            nazev = "r_bst_v_headeru",
            popis = "BinarySecurityToken v Header před Security",
            zmeny = "522:564:;3407:3407:d3NzZTpTZWN1cml0eSBzb2FwZW52Om11c3RVbmRlcnN0YW5kPSIxIj48",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace(
            nazev = "r_bst_za_security",
            popis = "BinarySecurityToken v Header za Security",
            zmeny = "564:564:PjxTaWduYXR1cmUgeG1sbnM9Imh0dHA6Ly93d3cudzMub3JnLzIwMDAvMDkveG1sZHNpZyMiPgo8U2lnbm" +
                "VkSW5mbz4KICA8Q2Fub25pY2FsaXphdGlvbk1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEv" +
                "MTAveG1sLWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1cmVNZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy" +
                "8yMDAxLzA0L3htbGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+CiAgPFJlZmVyZW5jZSBVUkk9IiNCb2R5LTczZTE3ZGI5" +
                "LTA1YjYtNGI0ZC04YTJjLTk4NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAgICAgPFRyYW5zZm9ybSBBbG" +
                "dvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAgPC9UcmFuc2Zvcm1z" +
                "PgogICAgPERpZ2VzdE1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZW5jI3NoYT" +
                "I1NiIvPgogICAgPERpZ2VzdFZhbHVlPlpNb051bTRQQXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZaXc9" +
                "PC9EaWdlc3RWYWx1ZT4KICA8L1JlZmVyZW5jZT4KPC9TaWduZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPlN3ME" +
                "tTZnlLc25HYkVxdUlHNGxvdk5UZ1JBdHN2SEMxcWRFSWNjdzhPbHBSQjMveHRIQ3pMbGVjQkZxNy9tVGFwKzdQMnJz" +
                "WUJ4R0FQUUZyancvWWVQUFpBODNVbWRCWGtFNGh3dnEwRG5Ca0pEMnVFRnJOeGVrQitodXV6aG4rbldpeU9LTTFiRE" +
                "N5OVBlbjZqMGF3eldLbzQyNUVkQjBSRFdLZ2JrYlQ0eHRWamJIZWFiOWRTdHluVGM4VWVXQ1NTY2JPWThrd1Fzc005" +
                "U1gvNWN3QWRUSkZNMTBFRGVRd2kvT3NSaG1iUXVXTkplUUhPd0R4THZrMjZGV2NMOXlONzBhVDNrbTZHSmw2Ymk1Vm" +
                "paQysxbmFqSFpId21CQ1l6UFhxQ2pwdFIyVFFzdnNzYk8wdjRNTHE0cDJhNEVrTlhqL3FCRVk2blgvQ3VrUEltWXRl" +
                "RG9hRE1LRHJ0YjhhRW9hQ2JUOVZSQlBRbVZRU09YeUhiQ1ZadFZURlBiU1dLenFGSTRja0d3aFpKYXNDQ2FkQzRiWE" +
                "5yQ21zaUpkRTMvZ3krVlcwdE9hRmhrUkV6Uy9pVkRoNXIydmJITVk3Tnp3M0FaUFFnQmlMbGwwZDlzd2c5Um9RL2RG" +
                "MTRvUi9aOG1na1RlWVJpeno3b1hGYStTOXRPdkZnNmtrZWxOVklWSUtkbW1UNWZQSk02djZIOGpObUhOU1lvVFNaNk" +
                "ExSC9VQTg0MTF5QldoT1RHRDZ6Q1MyTTVMYnJ3bE5tOVVWOGd0amZ1YXV3UEJQNlZ3clN1N2NZekc2ZFZ3cVJOSU8w" +
                "dHVZcVcyMTdVRzkxS0hNejA2OTNuVVozMi9rajRZUXdFd0lkT282eTE1NWZYOUZueS9POGU0NHRsc3o4dmh3R3lMMV" +
                "VMTnQ4PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5jZSB4bWxucz0i" +
                "Ij48d3NzZTpSZWZlcmVuY2UgVVJJPSIjU2VjdXJpdHlUb2tlbi0yMzhlNDM4Ny04YWM0LTQxMTAtOGQ5MS05ODZhNj" +
                "JiY2EwN2QiIFZhbHVlVHlwZT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAw" +
                "NDAxLXdzcy14NTA5LXRva2VuLXByb2ZpbGUtMS4wI1g1MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbm" +
                "NlPjwvS2V5SW5mbz48L1NpZ25hdHVyZT48L3dzc2U6U2VjdXJpdHk=;3407:4993:",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace(
            nazev = "r_bst_v_signature",
            popis = "BinarySecurityToken v Signature za KeyInfo",
            zmeny = "564:564:PjxTaWduYXR1cmUgeG1sbnM9Imh0dHA6Ly93d3cudzMub3JnLzIwMDAvMDkveG1sZHNpZyMiPgo8U2lnbm" +
                "VkSW5mbz4KICA8Q2Fub25pY2FsaXphdGlvbk1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEv" +
                "MTAveG1sLWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1cmVNZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy" +
                "8yMDAxLzA0L3htbGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+CiAgPFJlZmVyZW5jZSBVUkk9IiNCb2R5LTczZTE3ZGI5" +
                "LTA1YjYtNGI0ZC04YTJjLTk4NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAgICAgPFRyYW5zZm9ybSBBbG" +
                "dvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAgPC9UcmFuc2Zvcm1z" +
                "PgogICAgPERpZ2VzdE1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZW5jI3NoYT" +
                "I1NiIvPgogICAgPERpZ2VzdFZhbHVlPlpNb051bTRQQXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZaXc9" +
                "PC9EaWdlc3RWYWx1ZT4KICA8L1JlZmVyZW5jZT4KPC9TaWduZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPlN3ME" +
                "tTZnlLc25HYkVxdUlHNGxvdk5UZ1JBdHN2SEMxcWRFSWNjdzhPbHBSQjMveHRIQ3pMbGVjQkZxNy9tVGFwKzdQMnJz" +
                "WUJ4R0FQUUZyancvWWVQUFpBODNVbWRCWGtFNGh3dnEwRG5Ca0pEMnVFRnJOeGVrQitodXV6aG4rbldpeU9LTTFiRE" +
                "N5OVBlbjZqMGF3eldLbzQyNUVkQjBSRFdLZ2JrYlQ0eHRWamJIZWFiOWRTdHluVGM4VWVXQ1NTY2JPWThrd1Fzc005" +
                "U1gvNWN3QWRUSkZNMTBFRGVRd2kvT3NSaG1iUXVXTkplUUhPd0R4THZrMjZGV2NMOXlONzBhVDNrbTZHSmw2Ymk1Vm" +
                "paQysxbmFqSFpId21CQ1l6UFhxQ2pwdFIyVFFzdnNzYk8wdjRNTHE0cDJhNEVrTlhqL3FCRVk2blgvQ3VrUEltWXRl" +
                "RG9hRE1LRHJ0YjhhRW9hQ2JUOVZSQlBRbVZRU09YeUhiQ1ZadFZURlBiU1dLenFGSTRja0d3aFpKYXNDQ2FkQzRiWE" +
                "5yQ21zaUpkRTMvZ3krVlcwdE9hRmhrUkV6Uy9pVkRoNXIydmJITVk3Tnp3M0FaUFFnQmlMbGwwZDlzd2c5Um9RL2RG" +
                "MTRvUi9aOG1na1RlWVJpeno3b1hGYStTOXRPdkZnNmtrZWxOVklWSUtkbW1UNWZQSk02djZIOGpObUhOU1lvVFNaNk" +
                "ExSC9VQTg0MTF5QldoT1RHRDZ6Q1MyTTVMYnJ3bE5tOVVWOGd0amZ1YXV3UEJQNlZ3clN1N2NZekc2ZFZ3cVJOSU8w" +
                "dHVZcVcyMTdVRzkxS0hNejA2OTNuVVozMi9rajRZUXdFd0lkT282eTE1NWZYOUZueS9POGU0NHRsc3o4dmh3R3lMMV" +
                "VMTnQ4PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5jZSB4bWxucz0i" +
                "Ij48d3NzZTpSZWZlcmVuY2UgVVJJPSIjU2VjdXJpdHlUb2tlbi0yMzhlNDM4Ny04YWM0LTQxMTAtOGQ5MS05ODZhNj" +
                "JiY2EwN2QiIFZhbHVlVHlwZT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAw" +
                "NDAxLXdzcy14NTA5LXRva2VuLXByb2ZpbGUtMS4wI1g1MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbm" +
                "NlPjwvS2V5SW5mbw==;3407:4965:",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace(
            nazev = "r_bst_misto_str",
            popis = "BinarySecurityToken v KeyInfo místo STR",
            zmeny = "564:564:PjxTaWduYXR1cmUgeG1sbnM9Imh0dHA6Ly93d3cudzMub3JnLzIwMDAvMDkveG1sZHNpZyMiPgo8U2lnbm" +
                "VkSW5mbz4KICA8Q2Fub25pY2FsaXphdGlvbk1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEv" +
                "MTAveG1sLWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1cmVNZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy" +
                "8yMDAxLzA0L3htbGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+CiAgPFJlZmVyZW5jZSBVUkk9IiNCb2R5LTczZTE3ZGI5" +
                "LTA1YjYtNGI0ZC04YTJjLTk4NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAgICAgPFRyYW5zZm9ybSBBbG" +
                "dvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAgPC9UcmFuc2Zvcm1z" +
                "PgogICAgPERpZ2VzdE1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZW5jI3NoYT" +
                "I1NiIvPgogICAgPERpZ2VzdFZhbHVlPlpNb051bTRQQXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZaXc9" +
                "PC9EaWdlc3RWYWx1ZT4KICA8L1JlZmVyZW5jZT4KPC9TaWduZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPlN3ME" +
                "tTZnlLc25HYkVxdUlHNGxvdk5UZ1JBdHN2SEMxcWRFSWNjdzhPbHBSQjMveHRIQ3pMbGVjQkZxNy9tVGFwKzdQMnJz" +
                "WUJ4R0FQUUZyancvWWVQUFpBODNVbWRCWGtFNGh3dnEwRG5Ca0pEMnVFRnJOeGVrQitodXV6aG4rbldpeU9LTTFiRE" +
                "N5OVBlbjZqMGF3eldLbzQyNUVkQjBSRFdLZ2JrYlQ0eHRWamJIZWFiOWRTdHluVGM4VWVXQ1NTY2JPWThrd1Fzc005" +
                "U1gvNWN3QWRUSkZNMTBFRGVRd2kvT3NSaG1iUXVXTkplUUhPd0R4THZrMjZGV2NMOXlONzBhVDNrbTZHSmw2Ymk1Vm" +
                "paQysxbmFqSFpId21CQ1l6UFhxQ2pwdFIyVFFzdnNzYk8wdjRNTHE0cDJhNEVrTlhqL3FCRVk2blgvQ3VrUEltWXRl" +
                "RG9hRE1LRHJ0YjhhRW9hQ2JUOVZSQlBRbVZRU09YeUhiQ1ZadFZURlBiU1dLenFGSTRja0d3aFpKYXNDQ2FkQzRiWE" +
                "5yQ21zaUpkRTMvZ3krVlcwdE9hRmhrUkV6Uy9pVkRoNXIydmJITVk3Tnp3M0FaUFFnQmlMbGwwZDlzd2c5Um9RL2RG" +
                "MTRvUi9aOG1na1RlWVJpeno3b1hGYStTOXRPdkZnNmtrZWxOVklWSUtkbW1UNWZQSk02djZIOGpObUhOU1lvVFNaNk" +
                "ExSC9VQTg0MTF5QldoT1RHRDZ6Q1MyTTVMYnJ3bE5tOVVWOGd0amZ1YXV3UEJQNlZ3clN1N2NZekc2ZFZ3cVJOSU8w" +
                "dHVZcVcyMTdVRzkxS0hNejA2OTNuVVozMi9rajRZUXdFd0lkT282eTE1NWZYOUZueS9POGU0NHRsc3o4dmh3R3lMMV" +
                "VMTnQ4PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8=;3407:4955:",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace(
            nazev = "r_bst_cizi_ns",
            popis = "BinarySecurityToken v cizím NS",
            zmeny = "566:570:eA==;590:590:IHhtbG5zOng9InVybjp4Ig==;3381:3385:eA==",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace(
            nazev = "r_bst_encoding_jiny",
            popis = "EncodingType HexBinary",
            zmeny = "747:750:SA==;751:753:eA==",
            pg = "NEOVEREN_KLIC_INFO",
            produkce = "NEOVEREN_KLIC_INFO",
        ),
        Mutace(
            nazev = "r_bst_valuetype_jiny",
            popis = "ValueType tokenu PKCS7",
            zmeny = "851:857:UEtDUzc=",
            pg = "NEOVEREN_KLIC_INFO",
            produkce = "NEOVEREN_KLIC_INFO",
        ),
        Mutace(
            nazev = "r_bst_bez_encodingtype",
            popis = "BinarySecurityToken bez EncodingType",
            zmeny = "649:759:",
            pg = "NEOVEREN_KLIC_INFO",
            produkce = "NEOVEREN_KLIC_INFO",
        ),
        Mutace(
            nazev = "r_bst_url_safe",
            popis = "Base64 URL-safe abeceda",
            zmeny = "1376:1377:LQ==;1412:1413:LQ==;1455:1456:LQ==;1473:1474:Xw==;1512:1513:LQ==;1585:1586:Xw==;" +
                "1623:1624:LQ==;1628:1629:LQ==;1654:1655:Xw==;1736:1738:LS0=;1740:1741:Xw==;1750:1751:LQ==;" +
                "1766:1767:LQ==;1789:1790:Xw==;1807:1808:LQ==;1844:1845:LQ==;1853:1854:LQ==;1947:1948:Xw==;" +
                "1955:1956:Xw==;1966:1967:LQ==;2029:2030:LQ==;2038:2039:LQ==;2042:2043:Xw==;2159:2160:Xw==;" +
                "2732:2733:LQ==;2744:2745:LQ==;2765:2766:LQ==;2770:2771:Xw==;2822:2823:LQ==;2831:2832:LQ==;" +
                "2833:2834:Xw==;2839:2840:LQ==;2852:2853:LQ==;2868:2869:LQ==;2935:2936:LQ==;2937:2938:LQ==;" +
                "3023:3024:LQ==;3090:3091:Xw==;3135:3136:LQ==;3157:3158:LQ==;3177:3178:LQ==;3182:3183:Xw==;" +
                "3238:3239:Xw==;3274:3275:LQ==;3289:3290:Xw==;3350:3352:LV8=",
            pg = "NEOVEREN_KLIC_INFO",
            produkce = "NEOVEREN_KLIC_INFO",
        ),
        Mutace("r_bst_bez_paddingu", "Base64 bez výplně =", "3378:3379:", "NEOVEREN_KLIC_INFO", "NEOVEREN_KLIC_INFO"),
        Mutace(
            nazev = "r_bst_padding_uprostred",
            popis = "Base64 ze dvou částí s výplní uprostřed",
            zmeny = "992:992:QT09YVdacGEySEVqVzdEclNCaGRYUnZjbWwwWVN3Z1lTNXpMakVYTUJV;993:993:QTFVRVlRd09U;994:" +
                "994:UlNRMW90TWpZME16a3pPVFV4Q3pBSkJnTlZCQVlUQWtOYU1CNFhEVEkyTURZd09ERTBNRFkwTkZvWERUSTNNRF" +
                "l3T0RFME1EWTBNVm93Z1pveEt6QXBCZ05WQkFNTUlrNUZUMU5VVWtVZ0xTQndiR0Y1WjNKdmRXNWtJSEJ5YjNOMGNt" +
                "VmthU0JGUlZReEN6QUpCZ05WQkFZVEFrTmFNUzB3S3dZRFZRUUtEQ1JIWlc1bGNzT2hiRzdEclNC;997:997:NWhic" +
                "1NOYnNP;998:1000:;1001:1003:TVdaWldScGRHVnNjM1Iy;1006:1026:;1049:1052:Y3lN;1053:1053:Z3c=;" +
                "1054:1055:RFF6;1056:1062:Ulk=;1063:1065:RkE=;1070:1071:Rg==;1073:1073:MQ==;1074:1074:UTBFZ" +
                "0xTQXhNamMxTw==;1075:1076:VXpNSUlDSQ==;1078:1080:TkJna3Foa2lHOQ==;1082:1082:QkFRRUZBQU9DQW" +
                "c4QU1JSUNDZ0tDQWdFQQ==;1083:1083:SnNINVkxcWx6bTdp;1085:1085:ektEdk1wc2t6eDZYc1JBOGlhb1lKVG" +
                "xEdjd2UXV0RVV6TmsxeE92TTRQYjBJa0hhRkFmVEJacFhhd3MxYms2cW82REQ1ZGVtV0RwdXExMWZYWnpTU1Q5WHdq" +
                "dWprZDd0WnhlT3VQYzZyWlc5NXRybnNIcCs5MnNSdTJCWDM1UzYzZkNmTTluU2xUU3dEZmVvMEhuQ2MxaHlQTExFa1" +
                "I5UUx2Y2U1cHVmM1lOSGxtVVZHNGdzVnQ3dUhqa0h4MDNvZmxDbkwzL2JnSmR5SVdnNTlsT0VFYmJKZkxaU29lekZS" +
                "Tm5YS2pkRmVQRzM1c3FkcjZGcTVwRjNXbWFXME9lVHpLM3VWL3JvdklUODNXNEU4Z2NUU0crOUFjRGtwNHVaNkFXaE" +
                "1ic1cxQzBORXAyOUVzTlVVaUUrYzZmbFErSW5rS2VvT0lRZDFvc3RickMzWENjcUE4d2tIcTk0Lzc3MUQ4b1J2ZUhB" +
                "eGJ6NHIyeGRNL0dYQlNRS0FPbjd2RDNwRG5wcmpFT216anR3SWZvZkx6OStEZVNjTDJLRkZvZ2MrSWhINGpDREErdW" +
                "VtNE80czRucFNPRnloSFZtVVFHNHRiUWFZdzNzZjUzMktTdWxnMzRGQVk4NGlYS3NGSWZFNkVkS1R4dFF3R2pCc3RR" +
                "QmUyY2loQWV2MGlxb0VLdFhSRVF4bnlHcmM5dUhUZWxOMjZSMEc4RVJ5NE9KUHpxTA==;1088:1088:Q0JxdG5LTzl" +
                "uT3E5WDhU;1089:1091:cTVRTTMvY1ZWRlZLYmlrcjU0Vm1SSG0=;1092:1092:VGVTNGQ4QVhMTVlUVW9BOTZMUWw" +
                "4MmxQ;1093:1103:QjU4M29PNDZwR2VIRzNZRzUzS1VZM3B1cDFj;1105:1105:ejQ2cndoRTgzYjVYUmorWmM1Z3l" +
                "VWndwMmxVQw==;1106:1107:d0VBQWFPQ0FjTXdnZ0cv;1109:1129:;1130:1206:;1210:1210:ZA==;1211:121" +
                "1:UVF2TQ==;1212:1212:MkJFbVZ3YjJSd2IzSmhRR1p6TG1kdmRpNWplcUFYQg==;1213:1213:b3JCZ0VFQVlHNF" +
                "NBUUdvQWtNQnpFeU56VTROVE0=;1214:1222:;1223:1230:;1231:1269:;1272:1272:UjBQQQ==;1273:1275:S" +
                "C9CQVE=;1277:1287:Z1hn;1288:1297:;1298:1302:VQ==;1306:1315:ZA==;1316:1347:;1349:1354:K00=;" +
                "1355:1439:;1440:1746:;1748:1851:QQ==;1853:2119:;2130:2131:S0FVYw==;2132:2133:;2134:2136:VA" +
                "==;2137:2139:Zg==;2140:2150:QjA=;2151:2189:Q0M=;2193:2194:VUZCd0lCRmhGb2RIUndPaTh2ZDNkM0xt" +
                "bGpZUzVqZWpBSQ==;2196:2198:WUVB;2199:2203:OTY=;2207:2209:WHdZRFZSMGZCRmd3Vmo=;2210:2212:cG" +
                "9DZQ==;2213:2225:Sg==;2226:2227:WWo=;2237:2245:TmpjbXhrY0Q=;2247:2247:YVdOaExtTjZMM0Jq;224" +
                "8:2248:VEl5WA==;2249:2250:SnpZUzVqY20=;2251:2278:;2306:2307:eQ==;2336:2336:R01H;2337:2341:" +
                "Q3NH;2342:2350:UVVGQg==;2351:2355:RUJCRg==;2356:2362:;2363:2366:VlRB;2367:2395:;2406:2406:" +
                "d0FvWWRhSFIwY0RvdkwzTXVhV05oTG1ONkwz;2407:2410:allUSXk=;2411:2414:M0p6WVM1alpYSQ==;2416:24" +
                "17:QQ==;2429:2430:Rw==;2432:2433:Rw==;2442:2443:dlkzTnc=;2466:2472:dw==;2473:2480:;2481:25" +
                "45:;2550:2551:VA==;2552:2552:QUl3QURBZg==;2554:2555:TlZIU01FR0RBV2dCUmZTdTFWQkcrcEJHK1FFTk" +
                "9xemhFOXFYbGFDakFkQmdOVkhRNEU=;2556:2558:Z1E=;2560:2560:Qg==;2561:2571:Q0twS01tbkE=;2572:2" +
                "577:M25wZUhvYmx1TENlZQ==;2578:2586:aw==;2594:2595:bA==;2598:2599:dw==;2600:2601:QVlJSw==;2" +
                "602:2603:WUJCUVVI;2604:2610:;2611:2641:;2654:2654:Q01BMEdDU3FHU0liM0RR;2656:2664:RA==;2665" +
                ":2667:VQ==;2668:2669:;2670:2683:NElD;2685:2713:;2714:2732:;2734:2735:SHNhNmdiVjNJaEF0aHlQT" +
                "Q==;2736:2740:;2741:2742:VGV5WTZCZWJWWkoxNlQySjc1TTA=;2744:2746:VEE=;2747:2750:TU5GSDQ1;27" +
                "51:2754:SkdmSzlvOWs=;2755:2773:NQ==;2774:2861:;2862:2871:;2874:2874:VE03N3g=;2875:2875:bmI" +
                "rWk9oYzVTSEN3YU1raGIxUkYzZ0ZCRXFCaFZBc09WYnJjMi9ZZGhVZ0lSbTFrclppR3RuNmxGN09SWU56NjM4QjdkZ" +
                "jM2L04zMGVzdHEwT1Y3NWN5YmRXNk5XaEVCTnM=;2876:2876:ajdxNFQwMDBucmJmVVYyOG15dFp6c20xL2RmWDBU" +
                "bGRHZVBEeG1PNU1IYnFo;2877:2877:Q295bXpCSVZBZWJIUjZNQ21YM25tSDV2NUorc2dMYzNwSTliaHRjMkUxOW5" +
                "pQ1QyNnVUVGhaQThadFJaSzZ5UnJwZnpOTzVTbnJvN0lHY3RjdVJXeDR6em1xcUhXaTB4UjdGTHNNTEx6ZmlLYlg3Z" +
                "1FmUFRTa05hdUNHQVQxUUhPRmNVUGpmSUhnVkJBZ0FsOUV4aFgzbXBiR1RHdDNXRnhVZGlKV3FnRWdmZU5zNUUvOXF" +
                "yQzd4bnpNOGVnL1cyd2d6Q0pmUWd2QzdRekhMd2dqME9sc2JkdDJpQ0xMNG96Szk5MExYRUVJdk1LM3g3ajNjLzVze" +
                "DNGQjF6;2879:2880:dGRtVQ==;2881:2888:b29CWQ==;2889:2891:NA==;2892:2908:ZklmKw==;2909:2944:" +
                ";2945:2948:;2950:2955:TTRMMUNVenA=;2956:2964:bnpxVjd2;2965:2991:;2992:3053:ZA==;3056:3056:" +
                "QlBt;3057:3057:cUFCWW5KUUdlSFRSVnUwY2VRc0ZMeHNGakQvekVBOQ==;3058:3066:Tg==;3067:3068:;3069" +
                ":3069:M0R1YzQ2VGliSVUreHU=;3070:3080:cENqYm9uMGE=;3082:3090:aw==;3091:3092:NG03Z3g=;3093:3" +
                "104:RnZDVTA=;3106:3106:QTc4Z1hjR1luV3c=;3107:3107:a0JoUk9aV0Zrd0xkWkpzQWEyUXF6ZVlOZWwvalh3" +
                "U2JoOEZwaA==;3108:3108:RjhvMjVyQTlFNllQdjcrNA==;3109:3114:Z0R6;3115:3147:UQ==;3149:3149:eC" +
                "9TMllkNEt1Kw==;3150:3157:aw==;3158:3167:;3168:3183:R3o=;3184:3378:PQ==",
            pg = "NEOVEREN_KLIC_INFO",
            produkce = "NEOVEREN_KLIC_INFO",
        ),
        Mutace("r_bst_nbsp", "NBSP (&#160;) v Base64", "899:899:JiMxNjA7", "NEOVEREN_KLIC_INFO", "NEOVEREN_KLIC_INFO"),
        Mutace("r_bst_amp", "znak & v Base64", "899:899:JmFtcDs=", "NEOVEREN_KLIC_INFO", "NEOVEREN_KLIC_INFO"),
        Mutace("r_bst_prazdny", "prázdný BinarySecurityToken", "859:3379:", "NEOVEREN_KLIC_INFO", "NEOVEREN_KLIC_INFO"),
        Mutace(
            nazev = "r_bst_jiny_certifikat",
            popis = "BinarySecurityToken = mezilehlá I.CA (jiný klíč)",
            zmeny = "863:865:R0Q=;868:870:UUM=;878:878:RUJmWGw=;879:879:ekFOQmdrcWhraUc5dzBC;881:887:c0Y=;888:8" +
                "88:RA==;889:963:NA==;965:1071:;1073:1080:SA==;1081:1129:;1136:1137:Qmg=;1138:1144:TGtOQkk=" +
                ";1146:1159:dg==;1161:1165:UWdRMEV2VWxO;1166:1190:SQ==;1191:1207:;1209:1212:THpJd01qSXhMVEF" +
                "yQg==;1213:1217:Tg==;1218:1219:QkFvTUpGQnlkbTdEclNCag==;1221:1224:SjBh;1225:1231:;1232:123" +
                "8:cGEySA==;1245:1252:Qmhk;1254:1254:dmNt;1255:1258:;1259:1266:WVM=;1267:1269:Zw==;1270:127" +
                "7:Uw==;1278:1288:ekw=;1289:1297:;1298:1299:WA==;1301:1302:VQ==;1307:1307:WVF3T1RsUlNRMW90T" +
                "WpZME16a3pPVFV4Q3pBSg==;1308:1309:Z05WQkFZVEFrTmE=;1310:1310:QjRYRFRJeU1EWXlNREV5TURBeU1sb" +
                "1hEVE15TURZeA==;1311:1311:ekV5TURBeU1sb3dlakVqTUNFR0ExVUVBd3dh;1312:1312:UzVEUVNCUWRXSnNhV" +
                "01nUTBFdg==;1313:1313:bA==;1316:1316:REEyTHpJd01qSXhMVEFyQmdOVkJBb01KRkJ5ZG03RHJTQmpaWEowY" +
                "VdacGEySEVqVzdEclNCaGRYUnZjbWwwWVN3Z1lTNXpMakVYTUJVR0ExVUVZUXdPVGxSU1Exb3RNalkwTXprek9UVXg" +
                "=;1317:1317:ekFKQmdOVkJBWVRBa05hTUlJQ0lqQU5CZ2txaGtpRzl3;1318:1318:QkFRRUZBQU9DQWc4QU1JSUN" +
                "DZ0tDQWdFQTBSeDFOVTVraFlTQ0J5T2VCNHVnRGNsWFR5TDhSSFFXWnNvVE1QM0hLSisyN3VnamcyRFNyc2pGTWdzW" +
                "k03bmZzR0o=;1320:1320:NTNQV2poY25VU2tOTlgrQk1RbFF4OHh2bXk5UWpPbGdHdmtMaE15cUNuR21HbW5oeWl3" +
                "cEJxd1pJRzVtY2ZmT1NmZEE4emZLSkZMV1F3anRvWmNuN3JJRldIc3JEZzZOYThXbTIrbHQzZkVxS0JPejNVeW9EOD" +
                "ZSckFqdzl2c1ZiZFNuZ3dTdjVDa3hoSm5uSWVzS0FrZktTdnpLRmd2U29pTmV6dktmK0s0ZlJPaml0aUJtaDdq;132" +
                "1:1321:dDRTS0s5TlJPbnVQeTcydnJTNlZNWVBQMFk4VFM4Nmo2YXdVODhCbw==;1322:1322:cVVENytzc0w1bDBr" +
                "cWtNTXhpdktSTHp3aWQxTTFYUGpPY2ZZbmhJQVhkSFRkYUtVb2Uzb1NtaldFMmNkcWY4MTBWaENFUzlaVTUydmh4Sz" +
                "BWb0NRTHkwbGI4Wkh1K1RWd1IvNDNOd1hRL3BFY05zWW9zckhCdWQrTmhPL1ZhalhIblVPdjVDWXI2WHZnMXJSYS9x" +
                "VGt0MUhkWkxhYWhtV1MvZGpMRVFMZTg2TTVDeGRxWU94OExURjBDa0xpV2NsWktFU1kxSy9DQUdHNXVHV0NXZ3YrNV" +
                "RSQ0F1NHpocVZRalJTUDRYSFFhTVdlaVpZWVYyR3VqUDN1K29UVis3YXdDMk9OS0c0R2dHNjF5V2NBbmJnRDlEdEJn" +
                "S1BJUE9pQ2dNRlBmSW83WGRCR3E0dmdPMFhWbU5jcHMydFhiQzQ3VHlHR3BLcFg=;1325:1326:Tm5vbkEraUVMKyt" +
                "uMDBua0tTRzl4K3JIYjQvVlU=;1327:1328:Lw==;1329:1330:ZG9XSzVkZVNLNnYrNlFM;1332:1332:ZFV0;133" +
                "3:1333:VWQzRUNBd0VBQWFPQ0FhWXdnZ0dpTUJFR0ExVWQ=;1334:1347:;1349:1349:S01BZ3dCZ1k=;1350:135" +
                "3:VlIwZw==;1355:1359:;1360:1864:;1865:2075:;2081:2123:TQ==;2125:2125:ZjhFQ0RB;2126:2129:QV" +
                "FIL0E=;2131:2133:;2134:2147:;2166:2169:;2170:2171:QmpBZA==;2176:2176:UTRFRmdRVVgwcnRWUVJ2c" +
                "VFSdmtCRFRxczRSUGFsNVdnb3dId1lEVlIwakJCZ3dGb0FVKzg3Kzg=;2177:2190:M2hpSXVLRjBhSWFxbTY3cW9p" +
                "Yk9jd2dZdw==;2192:2194:MVVkSHdTQmhEQw==;2196:2199:VEFwbw==;2200:2200:ZQ==;2201:2225:Sg==;2" +
                "226:2227:WWo=;2237:2245:RmpjbXhrY0Q=;2247:2247:YVdOaExtTjZMM0pq;2248:2248:VEl5WA==;2249:22" +
                "50:SnpZUzVqY20=;2251:2278:;2298:2299:eA==;2306:2307:eQ==;2318:2319:eQ==;2356:2357:Vw==;236" +
                "4:2365:eQ==;2376:2377:bQ==;2442:2443:eQ==;2454:2455:eQ==;2516:2517:bQ==;2528:2533:RA==;253" +
                "4:2630:;2638:2639:dQ==;2640:2642:Q3c=;2655:2655:QmdvckJnRUVBWUkzQ2dNTUJnb3JCZ0VFQVlJM0ZBSU" +
                "M=;2685:2686:cw==;2695:2695:WmtEVmhIWUpQbzdUREI2a2FFdjRZemRpZUlrN3RBTVRNVXBhTzVMK1ZjZSt0MA" +
                "==;2696:2699:YVgwaEJxaFRtUEpqczFpdXNvSzlWYm4ralFpQW1neVZQeVAwZmpp;2700:2702:bE1FVWpSYQ==;2" +
                "704:2705:YUZDRXczR0ZBTG44eDgyZjM5S09z;2706:2706:ZW90eW8xTTUxeUhlUEJzZVZoc01TSzJxbDhyd0YvNj" +
                "lPSmpyZUw=;2707:2714:ZQ==;2715:2754:L3I=;2757:2757:ZGpmMGI3RGV3SWJTVU05dzRMbUNCSmJFRw==;27" +
                "58:2758:OHVEbVN5ZQ==;2759:2762:ekg1Rmxl;2763:2768:;2769:2769:QXU1dnJyNVNjQ3Jn;2770:2776:NW" +
                "hpUjdKZHA=;2777:2786:TEFaMw==;2787:2793:VWc=;2794:2826:;2828:2828:TEZyaQ==;2829:2831:;2832" +
                ":2836:;2837:2844:cFVCaQ==;2845:2879:NzR5;2880:2888:;2890:2894:TVE4bHNzaVA3;2897:2897:ZVlWV" +
                "S9CdkE0OE9NK2FqZU9BTG5lbkp2eEtHOW9hbW1UaDltUllRQ0VxNHZ3QjZ3STZtOGowdWhkR2hKVjNsMDJCclZ3;28" +
                "98:2898:TGxCbVQ2R3RjemhSOHcwZE5JRzdMVGJ4MUhCLzY=;2899:2899:MkgrajZDMjE2YnExK2Y=;2900:2900:" +
                "SUF0RFMwVWdhU29RRVM1WnJFaXZHcDI=;2901:2902:M3RBTkN0ZzRXUjgxcW5YbWtsOE12UEo=;2903:2904:a1BE" +
                "Yg==;2905:2907:eVF2ekdmZlU1ek1sdzRXaXFySkpYQnM=;2908:2934:dA==;2935:2943:Vg==;2946:2950:Z1" +
                "ovRw==;2951:2952:ODlx;2953:2954:a2pLZkQ=;2956:2956:bHpG;2957:2957:Tk9JYkFmQWFLaGZHb05SSVNK" +
                "T1kzeWFiMFJFaXBBU3Z6Q00yeVh6RzkzTDlNcWUydFhSU2w3TkphbmRsdGljanBvelBZSkRSMQ==;2958:2965:SA=" +
                "=;2966:2988:cXZS;2989:3037:;3039:3039:ODlqcFM=;3040:3055:SzY=;3056:3061:;3062:3065:Sw==;30" +
                "66:3085:dg==;3088:3104:;3105:3126:RVc=;3127:3183:;3185:3187:Z2ZMOXlx;3188:3188:aUNrdCtNQnh" +
                "jb0hFeEsxZko0TQ==;3189:3191:eg==;3192:3196:cTdzMzNGT3Q0;3198:3200:Z21mUGJXVng=;3201:3202:Q" +
                "jNMV3R5SWFObkc4Tis0cmtjT3FH;3203:3213:dw==;3214:3248:;3250:3253:UjlvVGxUVkh6;3254:3348:;33" +
                "50:3369:SlA=;3370:3372:OQ==;3373:3378:WQ==",
            pg = "NEOVEREN_PODPIS",
            produkce = "NEOVEREN_PODPIS",
        ),
        Mutace(
            nazev = "r_attr_envelope_encodingstyle",
            popis = "soapenv:encodingStyle na Envelope",
            zmeny = "56:56:IHNvYXBlbnY6ZW5jb2RpbmdTdHlsZT0idXJuOngi",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace("r_attr_header", "atribut na Header", "522:522:IGE9IjEi", "NEOVEREN_STRUKTURA", "NEOVEREN_STRUKTURA"),
        Mutace(
            nazev = "r_attr_security_actor",
            popis = "soapenv:actor na Security",
            zmeny = "563:563:IiBzb2FwZW52OmFjdG9yPSJ4",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace(
            nazev = "r_attr_security_cizi",
            popis = "x:a na Security",
            zmeny = "560:560:PSIxIiB4bWxuczp4PSJ1cm46eCIgeDph",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace(
            nazev = "r_attr_bst",
            popis = "atribut navíc na BinarySecurityToken",
            zmeny = "590:590:IGE9IjEi",
            pg = "NEOVEREN_KLIC_INFO",
            produkce = "NEOVEREN_KLIC_INFO",
        ),
        Mutace(
            nazev = "r_attr_signature",
            popis = "atribut na Signature",
            zmeny = "3417:3417:YT0iMSIg",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace(
            nazev = "r_attr_signaturevalue",
            popis = "atribut na SignatureValue",
            zmeny = "4002:4002:IGE9IjEi",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace(
            nazev = "r_attr_keyinfo",
            popis = "atribut na KeyInfo",
            zmeny = "4712:4712:IGE9IjEi",
            pg = "NEOVEREN_KLIC_INFO",
            produkce = "NEOVEREN_KLIC_INFO",
        ),
        Mutace(
            nazev = "r_attr_str",
            popis = "atribut na SecurityTokenReference",
            zmeny = "4742:4742:YT0iMSIg",
            pg = "NEOVEREN_KLIC_INFO",
            produkce = "NEOVEREN_KLIC_INFO",
        ),
        Mutace(
            nazev = "r_attr_str_tokentype",
            popis = "wsse11:TokenType na SecurityTokenReference",
            zmeny = "4747:4747:OncxMT0idXJuOncxMSIgdzExOlRva2VuVHlwZT0ieCIgeG1sbnM=",
            pg = "NEOVEREN_KLIC_INFO",
            produkce = "NEOVEREN_KLIC_INFO",
        ),
        Mutace(
            nazev = "r_attr_strref",
            popis = "atribut na wsse:Reference",
            zmeny = "4767:4767:YT0iMSIg",
            pg = "NEOVEREN_KLIC_INFO",
            produkce = "NEOVEREN_KLIC_INFO",
        ),
        Mutace("r_attr_body", "atribut na Body", "5023:5023:YT0iMSIg", "NEOVEREN_STRUKTURA", "NEOVEREN_STRUKTURA"),
        Mutace(
            nazev = "r_attr_body_xml_lang",
            popis = "xml:lang na Body",
            zmeny = "5023:5023:eG1sOmxhbmc9ImNzIiA=",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace(
            nazev = "r_attr_body_cizi",
            popis = "x:a na Body",
            zmeny = "5023:5023:eG1sbnM6eD0idXJuOngiIHg6YT0iMSIg",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace(
            nazev = "r_attr_odpoved_xml_lang",
            popis = "xml:lang v podepsaném podstromu",
            zmeny = "5086:5086:IHhtbDpsYW5nPSJjcyI=",
            pg = "NEOVEREN_C14N",
            produkce = "NEOVEREN_C14N",
        ),
        Mutace("r_text_v_obalce", "text v Envelope", "5009:5009:eA==", "NEOVEREN_STRUKTURA", "NEOVEREN_STRUKTURA"),
        Mutace("r_text_v_headeru", "text v Header", "523:523:eA==", "NEOVEREN_STRUKTURA", "NEOVEREN_STRUKTURA"),
        Mutace("r_text_v_security", "text v Security", "565:565:eA==", "NEOVEREN_STRUKTURA", "NEOVEREN_STRUKTURA"),
        Mutace("r_text_v_signature", "text v Signature", "4704:4704:eA==", "NEOVEREN_STRUKTURA", "NEOVEREN_STRUKTURA"),
        Mutace(
            nazev = "r_komentar_v_obalce",
            popis = "komentář v Envelope",
            zmeny = "5010:5010:IS0tay0tPjw=",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace(
            nazev = "r_komentar_v_headeru",
            popis = "komentář v Header",
            zmeny = "522:522:PjwhLS1rLS0=",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace(
            nazev = "r_komentar_v_security",
            popis = "komentář v Security",
            zmeny = "564:564:PjwhLS1rLS0=",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace(
            nazev = "r_pi_v_signature",
            popis = "PI v Signature",
            zmeny = "4705:4705:P3BpIHg/Pjw=",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace(
            nazev = "r_komentar_v_keyinfo",
            popis = "komentář v KeyInfo",
            zmeny = "4714:4714:IS0tay0tPjw=",
            pg = "NEOVEREN_KLIC_INFO",
            produkce = "NEOVEREN_KLIC_INFO",
        ),
        Mutace(
            nazev = "r_komentar_v_str",
            popis = "komentář v SecurityTokenReference",
            zmeny = "4752:4752:IS0tay0tPjw=",
            pg = "NEOVEREN_KLIC_INFO",
            produkce = "NEOVEREN_KLIC_INFO",
        ),
        Mutace(
            nazev = "r_komentar_v_strref",
            popis = "komentář v wsse:Reference",
            zmeny = "4922:4922:PjwhLS1rLS0+PA==;4923:4923:d3NzZTpSZWZlcmVuY2U=",
            pg = "NEOVEREN_KLIC_INFO",
            produkce = "NEOVEREN_KLIC_INFO",
        ),
        Mutace(
            nazev = "r_komentar_v_bst",
            popis = "komentář v BinarySecurityToken",
            zmeny = "899:899:PCEtLWstLT4=",
            pg = "NEOVEREN_KLIC_INFO",
            produkce = "NEOVEREN_KLIC_INFO",
        ),
        Mutace(
            nazev = "r_cdata_v_bst",
            popis = "Base64 tokenu v CDATA",
            zmeny = "859:859:PCFbQ0RBVEFb;3379:3379:XV0+",
            pg = "NEOVEREN_KLIC_INFO",
            produkce = "NEOVEREN_KLIC_INFO",
        ),
        Mutace(
            nazev = "r_cdata_v_signaturevalue",
            popis = "SignatureValue v CDATA",
            zmeny = "4003:4003:PCFbQ0RBVEFb;4687:4687:XV0+",
            pg = "NEOVEREN_PODPIS",
            produkce = "NEOVEREN_PODPIS",
        ),
        Mutace(
            nazev = "r_doctype",
            popis = "DOCTYPE bez entit",
            zmeny = "37:37:Pgo8IURPQ1RZUEUgc29hcGVudjpFbnZlbG9wZQ==",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace(
            nazev = "r_doctype_entita",
            popis = "DOCTYPE s interní entitou",
            zmeny = "37:37:Pgo8IURPQ1RZUEUgeCBbPCFFTlRJVFkgZSAiYSI+XQ==",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace(
            nazev = "r_dva_koreny",
            popis = "druhý kořenový prvek",
            zmeny = "5312:5312:PHgvPg==",
            pg = "NEOVEREN_STRUKTURA",
            produkce = "NEOVEREN_STRUKTURA",
        ),
        Mutace("r_text_za_korenem", "text za kořenem", "5312:5312:eA==", "NEOVEREN_STRUKTURA", "NEOVEREN_STRUKTURA"),
        Mutace("n000", "", "445:445:Lw==;458:459:;473:473:Jg==", "NEOVEREN", "NEOVEREN"),
        Mutace("n001", "", "4626:4627:;4632:4633:LQ==;4634:4635:Og==", "NEOVEREN", "NEOVEREN"),
        Mutace("n002", "", "3337:3338:;3358:3358:Ig==", "NEOVEREN", "NEOVEREN"),
        Mutace("n003", "", "5268:5269:;5287:5288:;5292:5293:", "NEOVEREN", "NEOVEREN"),
        Mutace("n004", "", "5252:5253:PA==;5273:5275:", "NEOVEREN", "NEOVEREN"),
        Mutace("n005", "", "3811:3812:LQ==", "NEOVEREN", "NEOVEREN"),
        Mutace("n006", "", "4865:4866:", "NEOVEREN", "NEOVEREN"),
        Mutace("n007", "", "3432:3432:eA==;3450:3450:Og==", "NEOVEREN", "NEOVEREN"),
        Mutace("n008", "", "5190:5191:;5202:5203:Ig==;5216:5217:", "NEOVEREN", "NEOVEREN"),
        Mutace("n009", "", "325:326:LQ==;345:346:CQ==", "NEOVEREN", "NEOVEREN"),
        Mutace("n010", "", "581:582:", "NEOVEREN", "NEOVEREN"),
        Mutace("n011", "", "403:404:", "NEOVEREN", "NEOVEREN"),
        Mutace("n012", "", "2839:2839:Jg==;2846:2846:Lw==", "NEOVEREN", "NEOVEREN"),
        Mutace("n013", "", "5121:5122:;5129:5130:eA==", "NEOVEREN", "NEOVEREN"),
        Mutace("n014", "", "275:276:", "NEOVEREN", "NEOVEREN"),
        Mutace("n015", "", "451:451:Ig==;472:473:", "NEOVEREN", "NEOVEREN"),
        Mutace("n016", "", "3986:3986:Ig==;3994:3995:Jg==;4003:4004:", "NEOVEREN", "NEOVEREN"),
        Mutace("n017", "", "4781:4782:Ow==;4783:4784:CQ==;4788:4789:Jw==", "NEOVEREN", "NEOVEREN"),
        Mutace("n018", "", "1717:1717:Ow==;1744:1745:Og==", "NEOVEREN", "NEOVEREN"),
        Mutace("n019", "", "3046:3046:Lw==;3062:3062:CQ==", "NEOVEREN", "NEOVEREN"),
        Mutace("n020", "", "3873:3874:;3885:3886:", "NEOVEREN", "NEOVEREN"),
        Mutace("n021", "", "3450:3450:Jw==;3454:3455:Ow==;3459:3460:", "NEOVEREN", "NEOVEREN"),
        Mutace("n022", "", "335:335:Pg==", "NEOVEREN", "NEOVEREN"),
        Mutace("n023", "", "2180:2181:", "NEOVEREN", "NEOVEREN"),
        Mutace("n024", "", "1389:1390:Og==", "NEOVEREN", "NEOVEREN"),
        Mutace("n025", "", "585:585:LQ==;591:592:Jg==;605:605:Ig==", "NEOVEREN", "NEOVEREN"),
        Mutace("n026", "", "3885:3886:", "NEOVEREN", "NEOVEREN"),
        Mutace("n027", "", "53:54:;59:60:;65:66:Lw==", "NEOVEREN", "NEOVEREN"),
        Mutace("n028", "", "4750:4750:Og==;4775:4776:Iw==", "NEOVEREN", "NEOVEREN"),
        Mutace("n029", "", "835:835:PA==;846:846:Pg==;857:858:", "NEOVEREN", "NEOVEREN"),
        Mutace("n030", "", "3995:3995:PQ==;3997:3998:", "NEOVEREN", "NEOVEREN"),
        Mutace("n031", "", "5076:5077:", "NEOVEREN", "NEOVEREN"),
        Mutace("n032", "", "5084:5085:Pg==", "NEOVEREN", "NEOVEREN"),
        Mutace("n033", "", "3757:3757:Lw==;3784:3784:LQ==", "NEOVEREN", "NEOVEREN"),
        Mutace("n034", "", "219:220:PA==;223:224:;237:238:", "NEOVEREN", "NEOVEREN"),
        Mutace("n035", "", "633:633:Ow==", "NEOVEREN", "NEOVEREN"),
        Mutace("n036", "", "5092:5093:", "NEOVEREN", "NEOVEREN"),
        Mutace("n037", "", "3557:3558:", "NEOVEREN", "NEOVEREN"),
        Mutace("n038", "", "4726:4727:Lzs=", "NEOVEREN", "NEOVEREN"),
        Mutace("n039", "", "2002:2002:Cg==;2005:2006:Ig==;2014:2015:Cg==", "NEOVEREN", "NEOVEREN"),
        Mutace("n040", "", "448:449:IA==;455:456:", "NEOVEREN", "NEOVEREN"),
        Mutace("n041", "", "494:495:", "OVEREN", "JINE_PROSTREDI"),
        Mutace("n042", "", "5099:5099:eA==;5110:5111:;5128:5129:Jg==", "NEOVEREN", "NEOVEREN"),
        Mutace("n043", "", "4806:4807:IA==;4811:4812:", "NEOVEREN", "NEOVEREN"),
        Mutace("n044", "", "4765:4765:Jg==;4774:4775:", "NEOVEREN", "NEOVEREN"),
        Mutace("n045", "", "2872:2872:CQ==;2882:2882:Cg==", "OVEREN", "JINE_PROSTREDI"),
        Mutace("n046", "", "3551:3551:Cg==;3560:3561:Jg==", "NEOVEREN", "NEOVEREN"),
        Mutace("n047", "", "451:452:LQ==;454:455:Lw==;478:479:Cg==", "NEOVEREN", "NEOVEREN"),
        Mutace("n048", "", "3983:3984:Jw==;3991:3992:IA==", "NEOVEREN", "NEOVEREN"),
        Mutace("n049", "", "4861:4861:Jg==;4866:4867:;4868:4868:IA==", "NEOVEREN", "NEOVEREN"),
        Mutace("n050", "", "4927:4927:Ig==", "NEOVEREN", "NEOVEREN"),
        Mutace("n051", "", "527:527:LQ==;530:531:Jg==", "NEOVEREN", "NEOVEREN"),
        Mutace("n052", "", "2679:2680:;2684:2685:", "NEOVEREN", "NEOVEREN"),
        Mutace("n053", "", "220:221:PA==;231:232:PQ==;237:238:Jw==", "NEOVEREN", "NEOVEREN"),
        Mutace("n054", "", "5177:5178:;5184:5185:;5187:5188:Jw==", "NEOVEREN", "NEOVEREN"),
        Mutace("n055", "", "3664:3665:", "NEOVEREN", "NEOVEREN"),
        Mutace("n056", "", "249:250:;263:263:Jw==", "NEOVEREN", "NEOVEREN"),
        Mutace("n057", "", "3949:3950:;3969:3969:PA==", "NEOVEREN", "NEOVEREN"),
        Mutace("n058", "", "3707:3708:", "NEOVEREN", "NEOVEREN"),
        Mutace("n059", "", "4990:4990:IA==", "NEOVEREN", "NEOVEREN"),
        Mutace("n060", "", "4737:4737:Og==;4755:4755:CQ==", "NEOVEREN", "NEOVEREN"),
        Mutace("n061", "", "3589:3590:PQ==;3607:3608:;3615:3615:CQ==", "NEOVEREN", "NEOVEREN"),
        Mutace("n062", "", "3545:3545:Iw==", "NEOVEREN", "NEOVEREN"),
        Mutace("n063", "", "3514:3515:", "NEOVEREN", "NEOVEREN"),
        Mutace("n064", "", "4701:4702:PQ==", "NEOVEREN", "NEOVEREN"),
        Mutace("n065", "", "5120:5121:", "NEOVEREN", "NEOVEREN"),
        Mutace("n066", "", "5024:5024:Ow==", "NEOVEREN", "NEOVEREN"),
        Mutace("n067", "", "280:281:;289:291:", "NEOVEREN", "NEOVEREN"),
        Mutace("n068", "", "3613:3614:", "NEOVEREN", "NEOVEREN"),
        Mutace("n069", "", "1472:1472:Iw==", "NEOVEREN", "NEOVEREN"),
        Mutace("n070", "", "1222:1222:PA==", "NEOVEREN", "NEOVEREN"),
        Mutace("n071", "", "791:792:Jg==", "NEOVEREN", "NEOVEREN"),
        Mutace("n072", "", "753:754:", "NEOVEREN", "NEOVEREN"),
        Mutace("n073", "", "3402:3403:", "NEOVEREN", "NEOVEREN"),
        Mutace("n074", "", "5020:5021:CQ==;5031:5031:eA==", "NEOVEREN", "NEOVEREN"),
        Mutace("n075", "", "257:257:PA==;267:268:", "NEOVEREN", "NEOVEREN"),
        Mutace("n076", "", "3812:3813:;3817:3817:Og==", "NEOVEREN", "NEOVEREN"),
        Mutace("n077", "", "765:766:Og==;771:772:PA==;783:783:Ow==", "NEOVEREN", "NEOVEREN"),
        Mutace("n078", "", "402:403:Iw==;414:415:Jw==;422:422:Og==", "NEOVEREN", "NEOVEREN"),
        Mutace("n079", "", "93:94:Pg==;100:101:", "NEOVEREN", "NEOVEREN"),
        Mutace("n080", "", "3758:3759:", "NEOVEREN", "NEOVEREN"),
        Mutace("n081", "", "2686:2687:Jg==", "NEOVEREN", "NEOVEREN"),
        Mutace("n082", "", "3966:3967:PA==;3979:3980:", "NEOVEREN", "NEOVEREN"),
        Mutace("n083", "", "620:621:PQ==;624:624:CQ==;634:635:", "NEOVEREN", "NEOVEREN"),
        Mutace("n084", "", "2391:2391:Lw==", "NEOVEREN", "NEOVEREN"),
        Mutace("n085", "", "4841:4842:Ow==;4847:4847:Ig==", "NEOVEREN", "NEOVEREN"),
        Mutace("n086", "", "173:173:Jg==", "NEOVEREN", "NEOVEREN"),
        Mutace("n087", "", "5167:5167:Pg==;5186:5187:;5194:5195:", "NEOVEREN", "NEOVEREN"),
        Mutace("n088", "", "5188:5189:Iw==;5193:5193:IA==", "NEOVEREN", "NEOVEREN"),
        Mutace("n089", "", "3571:3572:Jw==;3581:3581:eA==", "NEOVEREN", "NEOVEREN"),
        Mutace("n090", "", "452:453:;454:454:Pg==", "NEOVEREN", "NEOVEREN"),
        Mutace("n091", "", "3984:3984:Og==;3986:3988:", "NEOVEREN", "NEOVEREN"),
        Mutace("n092", "", "3470:3471:Pg==;3480:3481:Lwo=", "NEOVEREN", "NEOVEREN"),
        Mutace("n093", "", "823:823:IA==;831:832:Lw==;846:846:Jg==", "NEOVEREN", "NEOVEREN"),
        Mutace("n094", "", "3502:3503:LQ==;3515:3516:Cg==", "NEOVEREN", "NEOVEREN"),
        Mutace("n095", "", "5255:5255:Og==;5269:5269:Pic=", "NEOVEREN", "NEOVEREN"),
        Mutace("n096", "", "", "OVEREN", "JINE_PROSTREDI"),
        Mutace("n097", "", "4777:4778:PQ==;4791:4792:", "NEOVEREN", "NEOVEREN"),
        Mutace("n098", "", "3625:3626:IA==;3631:3632:Ig==", "NEOVEREN", "NEOVEREN"),
        Mutace("n099", "", "4284:4285:;4287:4288:Ig==;4295:4295:CQ==", "NEOVEREN", "NEOVEREN"),
        Mutace("n100", "", "4116:4117:IA==;4123:4124:eA==", "NEOVEREN", "NEOVEREN"),
        Mutace("n101", "", "4987:4988:", "NEOVEREN", "NEOVEREN"),
        Mutace("n102", "", "3539:3540:Ig==;3544:3545:eA==", "NEOVEREN", "NEOVEREN"),
        Mutace("n103", "", "39:40:;50:50:Pg==", "NEOVEREN", "NEOVEREN"),
        Mutace("n104", "", "5162:5162:PQ==;5170:5170:IA==;5185:5186:", "NEOVEREN", "NEOVEREN"),
        Mutace("n105", "", "2555:2556:;2562:2562:Iw==;2563:2564:", "NEOVEREN", "NEOVEREN"),
        Mutace("n106", "", "1516:1517:", "NEOVEREN", "NEOVEREN"),
        Mutace("n107", "", "4530:4530:Cg==", "OVEREN", "JINE_PROSTREDI"),
        Mutace("n108", "", "3563:3564:IA==;3565:3566:CQ==;3579:3579:Iw==", "NEOVEREN", "NEOVEREN"),
        Mutace("n109", "", "4697:4698:Jw==", "NEOVEREN", "NEOVEREN"),
        Mutace("n110", "", "3794:3795:Pg==", "NEOVEREN", "NEOVEREN"),
        Mutace("n111", "", "3780:3780:Cg==;3782:3784:", "NEOVEREN", "NEOVEREN"),
        Mutace("n112", "", "641:641:Iw==;669:670:", "NEOVEREN", "NEOVEREN"),
        Mutace("n113", "", "3910:3911:;3923:3923:IA==", "NEOVEREN", "NEOVEREN"),
        Mutace("n114", "", "2054:2055:Cg==;2065:2066:PQ==", "NEOVEREN", "NEOVEREN"),
        Mutace("n115", "", "4538:4539:Iw==;4545:4545:Jg==;4556:4557:Cg==", "NEOVEREN", "NEOVEREN"),
        Mutace("n116", "", "4845:4846:;4865:4865:Pg==;4867:4867:Ow==", "NEOVEREN", "NEOVEREN"),
        Mutace("n117", "", "3989:3989:Cg==", "NEOVEREN", "NEOVEREN"),
        Mutace("n118", "", "1398:1399:;1404:1405:;1422:1422:Jg==", "NEOVEREN", "NEOVEREN"),
        Mutace("n119", "", "400:402:", "NEOVEREN", "NEOVEREN"),
        Mutace("n120", "", "3676:3676:IA==;3689:3689:Iw==;3698:3699:IA==", "NEOVEREN", "NEOVEREN"),
        Mutace("n121", "", "3438:3439:;3462:3463:IA==", "NEOVEREN", "NEOVEREN"),
        Mutace("n122", "", "4888:4888:PQ==", "NEOVEREN", "NEOVEREN"),
        Mutace("n123", "", "3531:3532:Lw==;3534:3535:;3546:3547:", "NEOVEREN", "NEOVEREN"),
        Mutace("n124", "", "3728:3729:LQ==", "NEOVEREN", "NEOVEREN"),
        Mutace("n125", "", "819:820:;830:831:;837:837:LQ==", "NEOVEREN", "NEOVEREN"),
        Mutace("n126", "", "5156:5157:Lw==;5171:5172:", "NEOVEREN", "NEOVEREN"),
        Mutace("n127", "", "268:268:PQ==;275:275:PQ==", "NEOVEREN", "NEOVEREN"),
        Mutace("n128", "", "414:415:", "NEOVEREN", "NEOVEREN"),
        Mutace("n129", "", "3872:3873:;3880:3881:PQ==", "NEOVEREN", "NEOVEREN"),
        Mutace("n130", "", "3628:3628:CQ==;3631:3632:CQ==", "NEOVEREN", "NEOVEREN"),
        Mutace("n131", "", "4847:4848:PA==", "NEOVEREN", "NEOVEREN"),
        Mutace("n132", "", "3780:3781:;3795:3796:Jg==", "NEOVEREN", "NEOVEREN"),
        Mutace("n133", "", "4724:4725:;4747:4748:", "NEOVEREN", "NEOVEREN"),
        Mutace("n134", "", "4906:4907:Ow==;4930:4931:PA==", "NEOVEREN", "NEOVEREN"),
        Mutace("n135", "", "3845:3845:Cg==;3858:3859:;3869:3869:eA==", "NEOVEREN", "NEOVEREN"),
        Mutace("n136", "", "4739:4741:Pg==;4744:4744:Jw==", "NEOVEREN", "NEOVEREN"),
        Mutace("n137", "", "359:360:", "OVEREN", "JINE_PROSTREDI"),
        Mutace("n138", "", "3557:3557:Cg==", "NEOVEREN", "NEOVEREN"),
        Mutace("n139", "", "1884:1884:CQ==;1898:1899:Pg==", "NEOVEREN", "NEOVEREN"),
        Mutace("n140", "", "3380:3381:Jw==", "NEOVEREN", "NEOVEREN"),
        Mutace("n141", "", "2646:2648:Ow==;2652:2653:", "NEOVEREN", "NEOVEREN"),
        Mutace("n142", "", "2644:2645:Og==;2663:2664:", "NEOVEREN", "NEOVEREN"),
        Mutace("n143", "", "356:357:", "OVEREN", "JINE_PROSTREDI"),
        Mutace("n144", "", "4966:4967:Jw==;4979:4980:", "NEOVEREN", "NEOVEREN"),
        Mutace("n145", "", "4977:4978:;4987:4988:Jg==;5006:5006:Iw==", "NEOVEREN", "NEOVEREN"),
        Mutace("n146", "", "857:858:;860:860:LQ==", "NEOVEREN", "NEOVEREN"),
        Mutace("n147", "", "716:717:", "NEOVEREN", "NEOVEREN"),
        Mutace("n148", "", "4997:4998:eA==;5014:5015:Iw==", "NEOVEREN", "NEOVEREN"),
        Mutace("n149", "", "4954:4954:eA==;4964:4965:", "NEOVEREN", "NEOVEREN"),
        Mutace("n150", "", "2962:2963:", "NEOVEREN", "NEOVEREN"),
        Mutace("n151", "", "91:91:Lw==;102:103:", "NEOVEREN", "NEOVEREN"),
        Mutace("n152", "", "3452:3453:;3478:3479:Lw==", "NEOVEREN", "NEOVEREN"),
        Mutace("n153", "", "662:663:Ow==", "NEOVEREN", "NEOVEREN"),
        Mutace("n154", "", "189:189:Iw==;200:200:PQ==", "NEOVEREN", "NEOVEREN"),
        Mutace("n155", "", "4703:4704:", "NEOVEREN", "NEOVEREN"),
        Mutace("n156", "", "455:456:Lw==", "NEOVEREN", "NEOVEREN"),
        Mutace("n157", "", "3839:3840:;3857:3858:CQ==", "NEOVEREN", "NEOVEREN"),
        Mutace("n158", "", "244:245:;257:258:Pg==;265:266:", "NEOVEREN", "NEOVEREN"),
        Mutace("n159", "", "695:696:Og==", "NEOVEREN", "NEOVEREN"),
        Mutace("n160", "", "352:353:Jg==", "NEOVEREN", "NEOVEREN"),
        Mutace("n161", "", "1621:1621:CQ==", "OVEREN", "JINE_PROSTREDI"),
        Mutace("n162", "", "516:516:Og==;533:533:Ig==", "NEOVEREN", "NEOVEREN"),
        Mutace("n163", "", "791:792:Lw==", "NEOVEREN", "NEOVEREN"),
        Mutace("n164", "", "1785:1785:Lw==", "NEOVEREN", "NEOVEREN"),
        Mutace("n165", "", "818:819:", "NEOVEREN", "NEOVEREN"),
        Mutace("n166", "", "3935:3936:;3941:3941:CQ==;3963:3964:", "NEOVEREN", "NEOVEREN"),
        Mutace("n167", "", "4821:4822:", "NEOVEREN", "NEOVEREN"),
        Mutace("n168", "", "124:125:Jw==;151:152:", "NEOVEREN", "NEOVEREN"),
        Mutace("n169", "", "3599:3599:IA==", "NEOVEREN", "NEOVEREN"),
        Mutace("n170", "", "3542:3542:Jw==;3546:3546:Pg==;3553:3554:", "NEOVEREN", "NEOVEREN"),
        Mutace("n171", "", "", "OVEREN", "JINE_PROSTREDI"),
        Mutace("n172", "", "3752:3752:Ow==", "NEOVEREN", "NEOVEREN"),
        Mutace("n173", "", "4833:4834:LQ==;4848:4849:", "NEOVEREN", "NEOVEREN"),
        Mutace("n174", "", "5072:5072:PQ==;5082:5082:IA==", "NEOVEREN", "NEOVEREN"),
        Mutace("n175", "", "3615:3616:CQ==", "NEOVEREN", "NEOVEREN"),
        Mutace("n176", "", "154:155:;167:168:Og==;176:177:Cg==", "NEOVEREN", "NEOVEREN"),
        Mutace("n177", "", "3389:3390:", "NEOVEREN", "NEOVEREN"),
        Mutace("n178", "", "4805:4806:Jg==;4814:4815:", "NEOVEREN", "NEOVEREN"),
        Mutace("n179", "", "2396:2397:", "NEOVEREN", "NEOVEREN"),
        Mutace("n180", "", "5200:5200:LQ==;5214:5215:;5221:5222:IA==", "NEOVEREN", "NEOVEREN"),
        Mutace("n181", "", "5007:5008:;5010:5011:Cg==;5020:5021:Jw==", "NEOVEREN", "NEOVEREN"),
        Mutace("n182", "", "4779:4780:;4781:4782:;4791:4792:", "NEOVEREN", "NEOVEREN"),
        Mutace("n183", "", "5083:5084:Ig==;5086:5087:eA==;5101:5102:", "NEOVEREN", "NEOVEREN"),
        Mutace("n184", "", "230:231:eA==", "NEOVEREN", "NEOVEREN"),
        Mutace("n185", "", "3627:3628:", "NEOVEREN", "NEOVEREN"),
        Mutace("n186", "", "781:782:;788:788:Jg==", "NEOVEREN", "NEOVEREN"),
        Mutace("n187", "", "5081:5082:Lw==;5092:5092:PQ==", "NEOVEREN", "NEOVEREN"),
        Mutace("n188", "", "315:316:Iw==;329:331:Oy8=", "NEOVEREN", "NEOVEREN"),
        Mutace("n189", "", "639:640:;642:643:;654:655:Iw==", "NEOVEREN", "NEOVEREN"),
        Mutace("n190", "", "5169:5170:PQ==;5193:5193:PQ==", "NEOVEREN", "NEOVEREN"),
        Mutace("n191", "", "5022:5024:PQ==;5049:5049:LQ==", "NEOVEREN", "NEOVEREN"),
        Mutace("n192", "", "4423:4423:Jw==", "NEOVEREN", "NEOVEREN"),
        Mutace("n193", "", "164:165:LQ==;168:169:Iw==;170:171:Jg==", "NEOVEREN", "NEOVEREN"),
        Mutace("n194", "", "1497:1498:;1508:1509:", "NEOVEREN", "NEOVEREN"),
        Mutace("n195", "", "1847:1848:", "NEOVEREN", "NEOVEREN"),
        Mutace("n196", "", "5021:5021:Ig==", "NEOVEREN", "NEOVEREN"),
        Mutace("n197", "", "616:617:PQ==", "NEOVEREN", "NEOVEREN"),
        Mutace("n198", "", "3932:3933:Jg==;3950:3951:PC8=", "NEOVEREN", "NEOVEREN"),
        Mutace("n199", "", "175:176:;190:192:PA==", "NEOVEREN", "NEOVEREN"),
        Mutace("n200", "", "5169:5169:PQ==;5183:5183:Og==;5185:5185:Ow==", "NEOVEREN", "NEOVEREN"),
        Mutace("n201", "", "5293:5293:Ig==", "NEOVEREN", "NEOVEREN"),
        Mutace("n202", "", "3735:3736:Pg==;3750:3751:eA==", "NEOVEREN", "NEOVEREN"),
        Mutace("n203", "", "4847:4848:CQ==", "NEOVEREN", "NEOVEREN"),
        Mutace("n204", "", "3415:3416:", "NEOVEREN", "NEOVEREN"),
        Mutace("n205", "", "5112:5113:Iw==", "NEOVEREN", "NEOVEREN"),
        Mutace("n206", "", "3936:3937:IA==", "NEOVEREN", "NEOVEREN"),
        Mutace("n207", "", "499:500:;508:509:PQ==;512:513:Lw==", "NEOVEREN", "NEOVEREN"),
        Mutace("n208", "", "5060:5061:Jw==;5068:5069:PQ==", "NEOVEREN", "NEOVEREN"),
        Mutace("n209", "", "4256:4256:PQ==", "NEOVEREN", "NEOVEREN"),
        Mutace("n210", "", "71:72:", "NEOVEREN", "NEOVEREN"),
        Mutace("n211", "", "2188:2188:CQ==", "OVEREN", "JINE_PROSTREDI"),
        Mutace("n212", "", "780:780:Iw==", "NEOVEREN", "NEOVEREN"),
        Mutace("n213", "", "2059:2059:CQ==;2073:2073:Jw==;2085:2086:Iw==", "NEOVEREN", "NEOVEREN"),
        Mutace("n214", "", "3408:3409:;3419:3421:Ig==", "NEOVEREN", "NEOVEREN"),
        Mutace("n215", "", "3778:3779:Lw==", "NEOVEREN", "NEOVEREN"),
        Mutace("n216", "", "4794:4795:Og==;4800:4801:Iw==", "NEOVEREN", "NEOVEREN"),
        Mutace("n217", "", "4955:4956:;4962:4963:Og==;4975:4976:", "NEOVEREN", "NEOVEREN"),
        Mutace("n218", "", "4948:4948:Ig==;4952:4953:Pg==", "NEOVEREN", "NEOVEREN"),
        Mutace("n219", "", "4788:4789:Iw==;4808:4809:;4815:4815:Jw==", "NEOVEREN", "NEOVEREN"),
        Mutace("n220", "", "4852:4853:Jw==;4859:4859:Jg==", "NEOVEREN", "NEOVEREN"),
        Mutace("n221", "", "779:779:CQ==", "NEOVEREN", "NEOVEREN"),
        Mutace("n222", "", "140:140:Jg==;141:142:;160:160:IA==", "NEOVEREN", "NEOVEREN"),
        Mutace("n223", "", "845:846:;864:864:PQ==", "NEOVEREN", "NEOVEREN"),
        Mutace("n224", "", "4890:4891:", "NEOVEREN", "NEOVEREN"),
        Mutace("n225", "", "189:190:Jw==", "NEOVEREN", "NEOVEREN"),
        Mutace("n226", "", "1487:1488:;1496:1497:;1516:1517:Jw==", "NEOVEREN", "NEOVEREN"),
        Mutace("n227", "", "46:47:eA==;51:52:", "NEOVEREN", "NEOVEREN"),
        Mutace("n228", "", "3349:3350:Pg==;3351:3352:Og==;3355:3356:Ig==", "NEOVEREN", "NEOVEREN"),
        Mutace("n229", "", "4903:4903:Lw==;4904:4905:eA==;4910:4910:Jw==", "NEOVEREN", "NEOVEREN"),
        Mutace("n230", "", "3967:3968:", "NEOVEREN", "NEOVEREN"),
        Mutace("n231", "", "5087:5088:;5090:5091:Ig==;5097:5098:", "NEOVEREN", "NEOVEREN"),
        Mutace("n232", "", "3485:3486:;3493:3493:Ow==", "NEOVEREN", "NEOVEREN"),
        Mutace("n233", "", "413:415:;426:427:PQ==", "NEOVEREN", "NEOVEREN"),
        Mutace("n234", "", "2518:2519:;2545:2546:Jw==", "NEOVEREN", "NEOVEREN"),
        Mutace("n235", "", "4406:4407:PQ==", "NEOVEREN", "NEOVEREN"),
        Mutace("n236", "", "1051:1052:", "NEOVEREN", "NEOVEREN"),
        Mutace("n237", "", "3564:3564:LQ==;3578:3579:;3584:3585:", "NEOVEREN", "NEOVEREN"),
        Mutace("n238", "", "714:715:;721:722:Pg==;723:724:", "NEOVEREN", "NEOVEREN"),
        Mutace("n239", "", "3760:3760:Pg==", "NEOVEREN", "NEOVEREN"),
    )
}
