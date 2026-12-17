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
     * k [DAT_PRIJ_A] (notAfter =, −1 s, notBefore =, +1 s), obnovená kotva (stará neplatná, pak nová se stejným
     * klíčem); klíče zanikly s generátorem.
     */
    val TEST_KOTVY: List<String> = listOf(
        "MIIDbTCCAlWgAwIBAgIUAlT9eFHN+a3bhjMm7ug3TLQt3cwwDQYJKoZIhvcNAQELBQAwTTEcMBoGA1UEAwwTVEVTVCBJLkNB" +
            "IFB1YmxpYyBDQTELMAkGA1UEBhMCQ1oxIDAeBgNVBAoMF1NZTlRFVElDS1kg4oCTIGplbiB0ZXN0MB4XDTI2MDEwMTAwMDAw" +
            "MFoXDTMwMDEwMTAwMDAwMFowTTEcMBoGA1UEAwwTVEVTVCBJLkNBIFB1YmxpYyBDQTELMAkGA1UEBhMCQ1oxIDAeBgNVBAoM" +
            "F1NZTlRFVElDS1kg4oCTIGplbiB0ZXN0MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAnTPn5z6KY68D/DvVmB0y" +
            "tB0WOB4I0ZwBFR1VsaM9ro6+iUQsROWfho9hDDobBc6QNiXb9WDGbNMNs+otVAaHcsSSP8FX8SvAMlmWJsAaTz+1jG3F1VWz" +
            "ao/h5G+wU3YIE/TRQwbJ/RnSb6kx8Ub7n2ixR7DMcvs0lXgmVN0vnFJriXz6IuIkzGNAtUFnsRiUvDdL3OGUMtwaC0+tmyGh" +
            "ynfTLVelcoGIyh9kaV1OI8FtiA2vB+hs24wlCAZRWQPTyJ0aicQozPgsXKL7faHMOO79lQz6LP2wf43rIX+LL9+5NANkC2Xa" +
            "CiXc82Q0+tw5PyPUVKttYm0I+Zm825m+aQIDAQABo0UwQzASBgNVHRMBAf8ECDAGAQH/AgEAMA4GA1UdDwEB/wQEAwIBBjAd" +
            "BgNVHQ4EFgQUOD8q7DwTvuD/sWX3HX5zpTzZkJAwDQYJKoZIhvcNAQELBQADggEBAGkLf59pnZTt/VEHHRL6Fuw0WsQ5NpMh" +
            "Lr7UhkLBFXnYemdq+uWsMgkdgTwI60yQO9NXwFagix9oH+K2fB3bY/3+kgB+odEkZkwEZhesycW3G3C2j91cjQc0eP/sK7wm" +
            "B6PGL5Oc0ANusTuVsgBVL4EEDogwdrfymbHXfem6OH1i7WWsO9vDN28Fr8ExUnbe/4RI7JqofTQq24S/IN/K6yXSUu0Jy3Pl" +
            "HF9ajnP1JUse4EmEYnaoEhOTt8k9WobufoLG06rqVJGzgFYjW4YxnZXAYu/Zl6CqR/Nxi7Je1FcDeeKyigxqWPbe30D1hQ1K" +
            "LWF9ZLsKgwUVR0/EsUHSkgY=",
        "MIIDYzCCAkugAwIBAgIUewstDQ7tdd7EO7P0cPz6CtSrtIcwDQYJKoZIhvcNAQELBQAwSDEXMBUGA1UEAwwOVEVTVCBDQSBw" +
            "cm9zbGExCzAJBgNVBAYTAkNaMSAwHgYDVQQKDBdTWU5URVRJQ0tZIOKAkyBqZW4gdGVzdDAeFw0yNDAxMDEwMDAwMDBaFw0y" +
            "NjA2MDEwMDAwMDBaMEgxFzAVBgNVBAMMDlRFU1QgQ0EgcHJvc2xhMQswCQYDVQQGEwJDWjEgMB4GA1UECgwXU1lOVEVUSUNL" +
            "WSDigJMgamVuIHRlc3QwggEiMA0GCSqGSIb3DQEBAQUAA4IBDwAwggEKAoIBAQDnBojk+3weJjE7Yr4oOGcazXn3QD2dz094" +
            "0fwaavMekFFs+OhmZgnuEQAyWB0CYmbJIQhNyw1d39qiOSDsW4pXpS9AfkOX1vL0lBRjwueJs6LJg8lzO4QaDttnlvqgPY74" +
            "J/UDAm6USXwtSB/J2v3cq+Njqcq5oELFJChWinYSkypGqq4PdnQUSUgBI9qb+RuMei0fFapSD8Z8fhVUDXs5aYdZ7aXTuozf" +
            "+aib6S0zpz5EHS5Pvk0iFtNi1bOw7NovelmyZY4N77ML7NAGKmI/ubBXu1gvT7DZd/Z8EprrfUvZqL0InkKonjRklLiW42bp" +
            "XBatVIwJSaKQk2WeTkRpAgMBAAGjRTBDMBIGA1UdEwEB/wQIMAYBAf8CAQAwDgYDVR0PAQH/BAQDAgEGMB0GA1UdDgQWBBTe" +
            "1Qo4BDiQivtrzMky61CJX3UKEjANBgkqhkiG9w0BAQsFAAOCAQEAHjRGPaGB10yqHOqOr9bEKwawnPwf2aT3IQPXAwLSg0HB" +
            "rY4AaDp5EK/fIlBHFlY+S2TM7ar/9LbPPNjsMOvYAHAIXyG4gDwpcCtMZVnBxAcLfB5eC2HEPqnsInQqc1BKzwGDWB8SMJmq" +
            "5McjWe4gKC0Ke+8m/NjKFl4zMsckLU2Nq2p55/4RvLRbq3mnNsJ0iHFC6fRzjGkfQl/fNxmEdB67R32CUvKkV9keDThvLqjh" +
            "5m8EnFZe5loQHKLLPwBxFxyQmIywixq50GE2aYmgg/wxD1o/d53vfQRWKajD4LgZ2kGhy5z+78dFH2frciiUYw2vdBD8o2rb" +
            "kVST0X+nyw==",
        "MIIDbTCCAlWgAwIBAgIUcSGZBEDpBTaUujKNZJKDJspUqkgwDQYJKoZIhvcNAQELBQAwTTEcMBoGA1UEAwwTVEVTVCBJLkNB" +
            "IFB1YmxpYyBDQTELMAkGA1UEBhMCQ1oxIDAeBgNVBAoMF1NZTlRFVElDS1kg4oCTIGplbiB0ZXN0MB4XDTI2MDEwMTAwMDAw" +
            "MFoXDTMwMDEwMTAwMDAwMFowTTEcMBoGA1UEAwwTVEVTVCBJLkNBIFB1YmxpYyBDQTELMAkGA1UEBhMCQ1oxIDAeBgNVBAoM" +
            "F1NZTlRFVElDS1kg4oCTIGplbiB0ZXN0MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAyPQe9+oRaQFqVRnPV3PC" +
            "rmEPijPJ9pDsV+zy0Q3z6wzCQMC3PFWz2276SCKf1uHNRuIekkTVRq1/1F6rxs2d4FvjtvVaCnEbLTUgNFKcOOodyhx3Xagw" +
            "nU2qzGvHCHRBcjm82tJaCGoJ/dSqrPbHdxXarKBwKXT+742iyx4qDuRbeVequ9CZbiGo8qIMuYo+U8wMMKjH/4VEpsL55AYX" +
            "vIyI7b5zoYayA/Q47W5PAnVzYXNpJ/2cjXcI+XIF4bwuRUg0TLHlWb/JaoeaNEAjcWV/ZCve7BmIkmNvkg59T+tSfMEqQnXw" +
            "wI7jZPEUaO0M44AA7LoT+nMfKCPau10dxwIDAQABo0UwQzASBgNVHRMBAf8ECDAGAQH/AgEAMA4GA1UdDwEB/wQEAwIBBjAd" +
            "BgNVHQ4EFgQUhLHaDtfOKQmtJq558Gfszt/8sqAwDQYJKoZIhvcNAQELBQADggEBAIfCezYGVmLRsHh+ODXGkeCtLWzqJHVd" +
            "DMrSHzYhFSRwDEv3y61lQV3o7EgnAc89wTP2NMsJDasXR3aNUnCK1VHnxO7IPqDbhj4985gkZNR+UjKt2EyX9dSZcglDBt6L" +
            "DrlYvLc6FP6utkZBCQTOlYiNcG6Mx+qa0GG6owJ1AP3PXWe/PWCW89f51k5+7jh5nYjnBhzuq4lRstL599XjWPhw/8ZlU2cF" +
            "aNt3kAq5EPI9LDj2aIRge6OGdQy4zLfBKVJ89EYe4eMlLOTrxTP80BC84V2rPVdw5tWLajqsWLN3iLyIFPKjnjPClTrLiD0I" +
            "0lOIbMPDonVii1AtmMGzn5w=",
        "MIIDfTCCAmWgAwIBAgIUMU5ZZ9gycLkCTwjm49p6vJMLKWkwDQYJKoZIhvcNAQELBQAwVTEkMCIGA1UEAwwbVEVTVCBDQSBu" +
            "b3RBZnRlciA9IGRhdF9wcmlqMQswCQYDVQQGEwJDWjEgMB4GA1UECgwXU1lOVEVUSUNLWSDigJMgamVuIHRlc3QwHhcNMjUx" +
            "MjE2MTQxODA5WhcNMjYxMjE2MTQxODA5WjBVMSQwIgYDVQQDDBtURVNUIENBIG5vdEFmdGVyID0gZGF0X3ByaWoxCzAJBgNV" +
            "BAYTAkNaMSAwHgYDVQQKDBdTWU5URVRJQ0tZIOKAkyBqZW4gdGVzdDCCASIwDQYJKoZIhvcNAQEBBQADggEPADCCAQoCggEB" +
            "ALUNiB2MJQf8R5hgEoAixBL7ena+IRBIutmRtG67A+/e/bC0ehI2tFouS9MR157eGV7wp8XwJA8EcIxzogMIHcOSSXWs1SAM" +
            "abUMjYjp3+WWE49nndmqjrieAomam7lbpnMDM/ric9lLdXI8duCyLesYYNzmMmqS6NAGGR0cGmSR2MOCwNQYF5UmN84rVz23" +
            "obLRXJAhHv0kAXmtq+JOnjP6XMOFMUDVxLhfrlkzYii8vpMfgU/+RcC58SRzDLdLW2OfbgmLdrWAvs6hPnHiDj2z3HtF1t/j" +
            "/oNT0bGlw5Ibg3oV+mb3EC6iChjKUdEPbx2CIPPpb6lhUyGElXTEmTECAwEAAaNFMEMwEgYDVR0TAQH/BAgwBgEB/wIBADAO" +
            "BgNVHQ8BAf8EBAMCAQYwHQYDVR0OBBYEFGkZDjrH9q+X8cXttcpJvn7HwK4HMA0GCSqGSIb3DQEBCwUAA4IBAQBVAxDTgh+q" +
            "iUvQGIYuQkFKa1o6vAbtnGhYEiQeBtts0LjMD9JMbLYt4CIkm6GyMBUfC+ATKjRyih3vMMyGFvbjOl+sKl779VE7+E/ONIvk" +
            "r3ubMhaCrJ91CspsUnBdtOVSOJxjcdpHIUfClJ8rQmF8f9ZL9N8/BwU1RiwiBI5tgQgbS6OT3xJFoVAXwaHEzXoFAvzApaSH" +
            "2b9bM5CkOXOybkerEmaSdBApEsHvmNDx/gqk/UD99P9q3Qfua4vid/J4BQvgyWhqenDl4F/3GaPdhdNVPwEKEyNTYXRScIy0" +
            "Eyj/UkzSezRSnMfSFoRptasASrfUEq+QExEFjDhpPC2P",
        "MIIDiTCCAnGgAwIBAgIUNU2r2Y0a+zoRWK6YvSHGB63gCBMwDQYJKoZIhvcNAQELBQAwWzEqMCgGA1UEAwwhVEVTVCBDQSBu" +
            "b3RBZnRlciA9IGRhdF9wcmlqIC0gMSBzMQswCQYDVQQGEwJDWjEgMB4GA1UECgwXU1lOVEVUSUNLWSDigJMgamVuIHRlc3Qw" +
            "HhcNMjUxMjE2MTQxODA5WhcNMjYxMjE2MTQxODA4WjBbMSowKAYDVQQDDCFURVNUIENBIG5vdEFmdGVyID0gZGF0X3ByaWog" +
            "LSAxIHMxCzAJBgNVBAYTAkNaMSAwHgYDVQQKDBdTWU5URVRJQ0tZIOKAkyBqZW4gdGVzdDCCASIwDQYJKoZIhvcNAQEBBQAD" +
            "ggEPADCCAQoCggEBAKbK1/8G6vZzPG8/VF4SC5lR8+QU5J4Ey+ZWK6MqpjHx3kzygZBBDHa+7i+I0xYGztgJgTKTWWmjf24K" +
            "ysV7VxJH9j70mIhmkBXwk5aJKYs7MSMmp7nCj0OkaOHX4EqyRk6qpKJmi9uTWHPJdyOMuGk5f1Sf8UMTDeCwfbY9MABZ5CwG" +
            "dvpS/Y64Ymvmi7qk+YvIf96rSOhmiINqO1R/DnU3xO9n2AYpi9ZvHUOomzCnGlgfx4VmgrVvBlkt9jZzQLTyzZsjB+3yfoCR" +
            "95vd2NEfari/PjyAROJQDEtFUXwZlqgDICWXj+WMJ23IvRgWXIRQI/UnEkCKqPiIpRZ0er0CAwEAAaNFMEMwEgYDVR0TAQH/" +
            "BAgwBgEB/wIBADAOBgNVHQ8BAf8EBAMCAQYwHQYDVR0OBBYEFAOn8oE9jboNfCMXW1mRq1Nf3et7MA0GCSqGSIb3DQEBCwUA" +
            "A4IBAQAByPBkQL88XyQp0MYJrm0V1QM5WKglMkiS7dVfxA5iG6b1TyWE3DJ9PsVCUP/Da+nnXuoEoG8aSnX+vPs1zH9LyUVO" +
            "qacfzf0l6Pu02JJenaQ/zTGXbov4ty5rJr5TvLpBCw5WQUM1gx+u8jybiGtCLMPgB0ygmFI5C1ivkeANLd/8wSIeDvcJoNB0" +
            "U2izYaiZUwOMzwR1CxsKHDLWxEYZLXfRxkJhwQLlGSM6aEF5cpovYtV+CWt9j/ALRbNnG98NEZB9Z58vbZFP8RIYdYqXPkg1" +
            "J5eW+RfXsksT6IqSkf8kdYznxwhfSLReOFJeYPqgx3OKXqebsz6cMgSx2iz1",
        "MIIDfzCCAmegAwIBAgIUayy+ryPdlwtri0Yq68Vc0PrF6UIwDQYJKoZIhvcNAQELBQAwVjElMCMGA1UEAwwcVEVTVCBDQSBu" +
            "b3RCZWZvcmUgPSBkYXRfcHJpajELMAkGA1UEBhMCQ1oxIDAeBgNVBAoMF1NZTlRFVElDS1kg4oCTIGplbiB0ZXN0MB4XDTI2" +
            "MTIxNjE0MTgwOVoXDTI5MTIxNTE0MTgwOVowVjElMCMGA1UEAwwcVEVTVCBDQSBub3RCZWZvcmUgPSBkYXRfcHJpajELMAkG" +
            "A1UEBhMCQ1oxIDAeBgNVBAoMF1NZTlRFVElDS1kg4oCTIGplbiB0ZXN0MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKC" +
            "AQEAvfd2AE5W5/N+cSMJrDnB9VWt23hNmJSuqfSRWN2ExP8PcxnHnWXGIXdTtCliRVNPqJAXqEsbFzmKX6leFD6W1Rd5j7KL" +
            "9iBaCz6AERqZ+mgMk9tA6eItCfHJINeYuRNu8zlTyof28eQiVv/04o71NSjqcgzd5vhQBtu0vDicN3t+DjRDoN3BYhMOtg15" +
            "/P3sE7Pu8fRDaelvpGyBywZ/PRvkDKSbJWNyMlovuvaPWeqxXpF7e/JEKZscG6snO+2geigkwwXMJnJpl3tsp/1Erx5gJRMY" +
            "7aiZMzaOjC5tUG+icvy7qgZzDRFHXnBd0Ol048YYCnejt1Ym9mYGF4jtpwIDAQABo0UwQzASBgNVHRMBAf8ECDAGAQH/AgEA" +
            "MA4GA1UdDwEB/wQEAwIBBjAdBgNVHQ4EFgQU5vKvjPpPJmpUWuP7rlOTxsv3kX8wDQYJKoZIhvcNAQELBQADggEBAA5YG7hU" +
            "Ksc+yXnc067Kqx9x3VS8cKIC44O2Y2R1Osqz+8h6yXmu4QIhf/s9W6x64BLOqJWov+1kOBovazuHpWiT4+PYAuiwH/I6Sc/4" +
            "ABpcLrEwZaqkvC5Y13jYHnnRYpcS+pYp1Dmj2ub4bRKD1ZJ0ZbIOadgGzo74YBpnTSBc+o1E26RgjErBIEPnqnKIdSM/7jIy" +
            "qKl8RcOBVQxEMNNtboplB0fG9PamdTKFhQ/OfyGNxOJXIeSBc2/wet6WdgEdPJJOPUM9+fW6lp68skhF34ohrNFwft3mwwgY" +
            "uYJiuCe1oHcIqCl4whDFfZrxiNJqNGPvyN/0673gHoyiHRY=",
        "MIIDizCCAnOgAwIBAgIUdSkdBi2RWTuTVXabL4ktLqZjZ9MwDQYJKoZIhvcNAQELBQAwXDErMCkGA1UEAwwiVEVTVCBDQSBu" +
            "b3RCZWZvcmUgPSBkYXRfcHJpaiArIDEgczELMAkGA1UEBhMCQ1oxIDAeBgNVBAoMF1NZTlRFVElDS1kg4oCTIGplbiB0ZXN0" +
            "MB4XDTI2MTIxNjE0MTgxMFoXDTI5MTIxNTE0MTgwOVowXDErMCkGA1UEAwwiVEVTVCBDQSBub3RCZWZvcmUgPSBkYXRfcHJp" +
            "aiArIDEgczELMAkGA1UEBhMCQ1oxIDAeBgNVBAoMF1NZTlRFVElDS1kg4oCTIGplbiB0ZXN0MIIBIjANBgkqhkiG9w0BAQEF" +
            "AAOCAQ8AMIIBCgKCAQEAov1Z2crn/LUPzRV+Z7wd8DYJcRnCyUcaFmeCTBLk2NxEGhWma6JuRTogp2L9v7hwBB84hGBa8Ojp" +
            "ry9Z27Omwq0t/+syasvuZy9cPuk2AVqiJAodITeYFphKHT8mQ6QB27SF4GBz9PcBkMQwWZJ6mdtDcuKiYG2v0VWpAZ//3k8H" +
            "edGTSHcpZu09wrFJpnE6UyCejQrVJP9rqSgEnK+W5yGvYuSWYPtTti8U63STelPXWpFqSDdrrWv5FJNOIiCXcAWDXDnLenEA" +
            "CbaTofnrximmP+fVpfiG4b3EMv7Y3NIebvz5dR/aAwHMnTfU0c83Fc+RhAvMlMmV2GvA/Hui7QIDAQABo0UwQzASBgNVHRMB" +
            "Af8ECDAGAQH/AgEAMA4GA1UdDwEB/wQEAwIBBjAdBgNVHQ4EFgQUHTcsbrJdVfaIR1E0UYKN4iNt0ecwDQYJKoZIhvcNAQEL" +
            "BQADggEBAC4U/Z7w3kx40fzkQXYaHHaKCmGQVbuZfdDhV7HGgkMNmx0BKhy5rwhyYHBRhj6xg+3Pl/1rLKSgpFzI6ngp4vh2" +
            "YBEFBhfzeipZLZCCK6VZC4kONmC6O8l741Gm100ODvUmccVZyGEn7LeYgLUuOu/wzBR4GBhgUqOtqMfskEYsWfHXPi8ITLtc" +
            "mNUMX+vXP8hG2NEA+6hu27fmoc8ZME//yjopqJtRlY7EZfLdFTL+W/RXRF8eC8nYp8YVQsc3j8TtPx1utmOUPGcjA5sHpkYE" +
            "07UefJqcA+CHwxc/kSb+huzKMR+MkI+M95Occ2IPtrH2f7eA+lPZ4Zh8DaHJDAw=",
        "MIIDZzCCAk+gAwIBAgIUU3kmAuSBL/1vrBghpW0yMj4sGHgwDQYJKoZIhvcNAQELBQAwSjEZMBcGA1UEAwwQVEVTVCBDQSBv" +
            "Ym5vdmVuYTELMAkGA1UEBhMCQ1oxIDAeBgNVBAoMF1NZTlRFVElDS1kg4oCTIGplbiB0ZXN0MB4XDTI0MDEwMTAwMDAwMFoX" +
            "DTI2MDYwMTAwMDAwMFowSjEZMBcGA1UEAwwQVEVTVCBDQSBvYm5vdmVuYTELMAkGA1UEBhMCQ1oxIDAeBgNVBAoMF1NZTlRF" +
            "VElDS1kg4oCTIGplbiB0ZXN0MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAmSHSgcsgspVSO+Ngza3SGPOK3Gxr" +
            "6sLbCwHpqGL36AcQKXY3kDiBk1AV/uE3w1yRyQAQJewzVJIeJvq+kc1VkzFRxqFpsmDo48WMYmtmqsWjco6vvGidBcHQs63g" +
            "KancyosiFsh6alBEY9rbmSdsO8joQO3ItROySwjSeaUw9xidVh//c02mDKwf0IL8biBvrjaIGeKoXTkUoaJJQ2jIHVaulqyo" +
            "0+29Sr16zShKXxIsX0bT0xko3+z4B3At4cSz72MSHu6gP9E8oyX0I/Nzw2gGms0BaCNrGnPjJJo72nKswTqefJc71ucRb07l" +
            "bOygrfVch8nzaAGb/A9baJWgYQIDAQABo0UwQzASBgNVHRMBAf8ECDAGAQH/AgEAMA4GA1UdDwEB/wQEAwIBBjAdBgNVHQ4E" +
            "FgQUlR+DyjlBO5ves7IyBjtkgiKkuSUwDQYJKoZIhvcNAQELBQADggEBAJf8bsjXGWeovFqI23m76uCHsBOMc4G0JwTUQSSd" +
            "1SS07ExGPpTvYYVg2mZGBPLuPdZlcDj/IB76pSGLtY8c5AFBSsSkBIDiYsGNh/9sa1vmT5zbzbR1z6uoSTBpuwS2VISwsYyQ" +
            "2lFePBOc1rGumHgfkTI/8yz11h/xF00bnrfiXJoHYWfAmgjHOGcUAnUpubHnHaAH9CndliVMuHXyuG99Ov105TKYaGiXsEdN" +
            "V/wiDxxVGAAuOf/emY+F0+V8Skr8RJOKjM8xN67+R1m+Cn74Hd7gwFgfyKSh+2Y2kd9RoML46ozxQSCd5/0dcZOIgTvD4IXk" +
            "pxRBHmKnZm5FXaA=",
        "MIIDZzCCAk+gAwIBAgIUfVpqP8AgLv+Zwfg3oIueFAUNJFAwDQYJKoZIhvcNAQELBQAwSjEZMBcGA1UEAwwQVEVTVCBDQSBv" +
            "Ym5vdmVuYTELMAkGA1UEBhMCQ1oxIDAeBgNVBAoMF1NZTlRFVElDS1kg4oCTIGplbiB0ZXN0MB4XDTI2MDUwMTAwMDAwMFoX" +
            "DTMwMDEwMTAwMDAwMFowSjEZMBcGA1UEAwwQVEVTVCBDQSBvYm5vdmVuYTELMAkGA1UEBhMCQ1oxIDAeBgNVBAoMF1NZTlRF" +
            "VElDS1kg4oCTIGplbiB0ZXN0MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAmSHSgcsgspVSO+Ngza3SGPOK3Gxr" +
            "6sLbCwHpqGL36AcQKXY3kDiBk1AV/uE3w1yRyQAQJewzVJIeJvq+kc1VkzFRxqFpsmDo48WMYmtmqsWjco6vvGidBcHQs63g" +
            "KancyosiFsh6alBEY9rbmSdsO8joQO3ItROySwjSeaUw9xidVh//c02mDKwf0IL8biBvrjaIGeKoXTkUoaJJQ2jIHVaulqyo" +
            "0+29Sr16zShKXxIsX0bT0xko3+z4B3At4cSz72MSHu6gP9E8oyX0I/Nzw2gGms0BaCNrGnPjJJo72nKswTqefJc71ucRb07l" +
            "bOygrfVch8nzaAGb/A9baJWgYQIDAQABo0UwQzASBgNVHRMBAf8ECDAGAQH/AgEAMA4GA1UdDwEB/wQEAwIBBjAdBgNVHQ4E" +
            "FgQUlR+DyjlBO5ves7IyBjtkgiKkuSUwDQYJKoZIhvcNAQELBQADggEBAIxIFKFIGE/neelvqFkOLP45ZNhEEo7cJLaeJxbp" +
            "JqNUMnjdCy6bdkjUNQ+xXMbEVRtusNCtytX5SEvDcpWFjoTFWd7xnLzY9T9zcLzA5P98M9rnNUlsX1yGPjP09GH0Hxif4UVj" +
            "dcCwlEII6D80P/YkN/nh5hVjSCSWiyuKCkIqqgodQMZuIaclaSe4VUIiR/w8+d+Y4C4U/tGPPtIfQArEetVmDKjUcpRhlY9w" +
            "OyQDoo1jdbRUFFux8+u++sEP0RoRzVpVWVHW+aRw4KI6MYJ8fVJl63FG31hn8mRayxvN5bWkjXEX/xrnqfzkMFlazdckUY3x" +
            "Iq30x0GIxLjZI38=",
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
                "RENDQXVDZ0F3SUJBZ0lVRWRqQUpPSkVMTDlxMTlEcFI4ZDE3NkllQW9nd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFs" +
                "Y2c5RlpqRnRkOUtFd2I4R1B1VU1yMkNhVEV0bGFoQmZuNmgrZ2xhd2JWczlLZ0QvNjZaQXhUYndSUXc0cnB6WFQyaE1idnY2" +
                "YWE2N0N0UHFLZ0lLaDk4Sm5uVEc3VU16V3RPUlpYU1FDdm9RcjJwWHMrTTYzY3hFK3NXTk1LMUFGY3VIcS8xUVNmaDlkSXdJ" +
                "NURCandpblZ4ZU5odXQ5SmJmVUJIM2ZVdjlFTSszdC9KdDFmQjFhK3daYk1kTVFDblgvQ0dETzg4V3kySGlKQ1Q5YWdDRTZl" +
                "a0VZdWxjOENRYnpDWnMxZmtwaWZjN0I2aU95cHQwblFCcGF3R1BDOGttbmpINFFmV0ZaMnljOG5yMVQ5b0JTMnBmSC9JWk5G" +
                "MWNZNEZaQlRvQm5ybTNIQVd5cUFGWjBRcG85dTJlSmhTVEIzTmJWNzk1YTV2UXlKS3JQMFFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCVGF0TGtwS3Rua205SURoVVF3emdMc2Z2bGE5" +
                "REFmQmdOVkhTTUVHREFXZ0JRNFB5cnNQQk8rNFAreFpmY2Rmbk9sUE5tUWtEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFBSXd2VDZsa0oxZ2hpWUM4b05wM2dOUk5HQ2Y3cmtIQ1UyNGFDOVVkdC93YnZiSzFaVTR5WStldGptL0M2Mzd6NUFq" +
                "TXBIejgvN3dBUmE1TlBmVXZxaXpHbElVL05RMlBJWi9TNGRHZWJxMjNxd1BhZDV6TVlKYmR2bi95Y3IrTUlYNnpydjVhOUFB" +
                "c3FVb0xCSUhlOTFDVjJJZ01TTzlXbFJwSjdiTFBxeXJiZFd1Vk9GZEJ6eVFtSWpJZFdjTGMxZm9oWVRUb0hRRmpzdHJMaVp1" +
                "ajZqeUo3VTFwSkw4Q3F1clRJS0ZlVlBUUVpCQmlCbWlkdDd4M1FCT2JKM0ZtbTdBY2ZFUkRoRElIOXZWZllLcDA3N1VUSGpn" +
                "WmZYeFF6L0tOWVM4bkZDd3BUbFFnTmwybkdxWjRuR0FDZDVmS0lUckVsUWJxNzNtdkc3dzc3WlI0QTQ8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5oMmpaV0VmZ01POUxyb1JHVEl5SnVsZGVWRG8veHdUNU15MFAr" +
                "ZStONXcra2xBYit2M3h0aVpDN0JqU2JKZ1RRek5WbDdsaUh5Q3dlTXIvbE13UzRVWUUvRWJPbktXbTk1dUZDYmVxN0RFcGVE" +
                "R2JpdFZHb29sbndjN3NZL2ZjbitUSHRSOU9yaEVJdnhZRnh1SjRtVW1TcWR2b2tXQ2g3RFNsMHdXM0xWeFFIL3hnaGwrV253" +
                "M3FBYU8xR2QwRk9VNUUxUVhKVG14a1RrVFJLZDNmWUY2RUpJcFArdWgzdDJpcmpDS1h6T0dORUhxcW5rdkpURGdyQlRDQzRD" +
                "bHpjMStyMGl0UW5FMXBIUmswUy9LWmQvOEMvU2JzV1pCRGdKSTg4QzhrcTUxZGNCeVppeTdQeTZyc2VaQkJhZ1FOazdsNmJJ" +
                "bzcxdXphSnErZmthNFFZeUE9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "akNDQXVxZ0F3SUJBZ0lVTGw2SUhGN0c1NVJyeUtvM21INFNxa0ozY2dFd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZd3hO" +
                "VEF6QmdOVkJBTU1MRk53YjJ4bFkyNWxJSFJsWTJodWFXTnJaU0I2WVhKcGVtVnVhU0J6Y0hKaGRtTmxJR1JoYm1VZ1JVVlVN" +
                "UXN3Q1FZRFZRUUdFd0pEV2pFdE1Dc0dBMVVFQ2d3a1IyVnVaWExEb1d4dXc2MGdabWx1WVc3RWpXN0RyU0RGbVdWa2FYUmxi" +
                "SE4wZHNPdE1SY3dGUVlEVlFSaERBNU9WRkpEV2kwM01qQTRNREEwTXpDQ0FTSXdEUVlKS29aSWh2Y05BUUVCQlFBRGdnRVBB" +
                "RENDQVFvQ2dnRUJBTWhrYnUrUjlNZmVGN3ZiVUhtZFRCT0t6MzJWU0lFSWNzSjJxWjc5Qk82d3hrMDcxcnE0ZFF2d0JIdGlH" +
                "VldzV21DdXlJZTNpU1VCTWxxOWtGUzhaNzV6OE1JbmJWM1h1dDUyZGwwUEpLTysxUHJINkxQM1ZqVmNNcUVNTFlUckhtdUly" +
                "OW4vem9BRlRDQU5OQURXeE8rMFVENDV1S1JvU3BkYzB5M1lZdTNqcnVPZURKQW1TZ25lYXkvcExlbjlITFN1QmpEbmUvTy9u" +
                "aWZRalMzR2FlMEh4WjBlT2doTXBZckNXT0ZkN1pQODZYbXErRDhObEVuY2cxOFJ3ZHFTOU1Da2pNM25zVGFvZmR3TXJIbFk5" +
                "S2FZdUhSZS91WTlqWjZXczdlN1R3NG5pR1JyUzhFaUdsL0JjV01RTkRYTDFrKzVpL01kMmRQbkt4NEdCdWFzMFZVQ0F3RUFB" +
                "YU9CbVRDQmxqQU9CZ05WSFE4QkFmOEVCQU1DQmVBd0NRWURWUjBUQkFJd0FEQWRCZ05WSFE0RUZnUVVBTjZnKzZjNGxJN3dT" +
                "elJXejNnTjZtQ1hpdHN3SHdZRFZSMGpCQmd3Rm9BVU9EOHE3RHdUdnVEL3NXWDNIWDV6cFR6WmtKQXdIUVlEVlIwbEJCWXdG" +
                "QVlJS3dZQkJRVUhBd1FHQ0NzR0FRVUZCd01DTUJvR0ExVWRJQVFUTUJFd0R3WU5Ld1lCQkFHQnVFZ0tBVWNCQVRBTkJna3Fo" +
                "a2lHOXcwQkFRMEZBQU9DQVFFQUttdUFIbmFpa3U2cmptVFRieEVxZTJWK1BiNnNmYTlTamlaMjhVRkZIelNEV2VzRVQ0Vkdq" +
                "NXNSNFRPQkJQTkp0eW1MYWtuc0FBeFpSQWZJRVM5Zzc0aHpZWVd1N0pFSXZwVE1xamJUc0dUMGt6all4RHF2Nk9Vekg1VnhS" +
                "TFlPRTNHV1JTRjRtZUlwd0lnaWNpTkxTdnRteGxzTjJ3UVVzaDVFemN4NFBWNHorVVIzczZxZ2g1WCtoZzRra3FzQjNyN3po" +
                "VEFJTHp1cHh3ZW90ckswNEU2eVVMaDdjKzJEWUVMVU5Xc2tCa1VYR0FseUE3MkdaM0g3ZHpUYjBhcWZGUEVkTEhDMGh5UkR5" +
                "aEsvUGNLV3ZKKy9yVm9YMmp2WW1veExTeCtkWDFYNkhWbGRPWVVOL3JKbFZuRVJKTkZibVdUeDY2SFRGbkQvMFVObTZKTHJj" +
                "Zz09PC93c3NlOkJpbmFyeVNlY3VyaXR5VG9rZW4+PFNpZ25hdHVyZSB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC8w" +
                "OS94bWxkc2lnIyI+CjxTaWduZWRJbmZvPgogIDxDYW5vbmljYWxpemF0aW9uTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3" +
                "dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgPFNpZ25hdHVyZU1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93" +
                "d3cudzMub3JnLzIwMDEvMDQveG1sZHNpZy1tb3JlI3JzYS1zaGEyNTYiLz4KICA8UmVmZXJlbmNlIFVSST0iI0JvZHktNzNl" +
                "MTdkYjktMDViNi00YjRkLThhMmMtOTg2YTYyYmNkZWZiIj4KICAgIDxUcmFuc2Zvcm1zPgogICAgICA8VHJhbnNmb3JtIEFs" +
                "Z29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgICA8L1RyYW5zZm9ybXM+CiAg" +
                "ICA8RGlnZXN0TWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8wNC94bWxlbmMjc2hhMjU2Ii8+CiAg" +
                "ICA8RGlnZXN0VmFsdWU+Wk1vTnVtNFBBdW1BWitoZkVqMUVjeE0xUEpMb2taejZFd002MnpHV1lpdz08L0RpZ2VzdFZhbHVl" +
                "PgogIDwvUmVmZXJlbmNlPgo8L1NpZ25lZEluZm8+CiAgICA8U2lnbmF0dXJlVmFsdWU+T3BJaTYyVHhpMXNyaWV0L2d5aU85" +
                "UmE3a1cvSkF5Vm40aWNmRUUrTjl4Rkh1MUtIeVVzV3c4Z1pUcElkZUMzd24vMERIbmN4NnVLVlBHZGxxZ1lxdTltdWhvL2V5" +
                "S0d6L2lLY2FKUTZsTmdwMHU0a1R1UUdTSXN6NHZUZGE2UjdZWUt1TVJOVTVsTVQ4UkxnMXJYdmxISk5xQjNCd3pSejZNMVVL" +
                "OHJtUzJOOE9FOTNsTlFQS2o3L3RZZG9pUzQ2Y1FaeTduQ2wySml4dVdkZE01YVY4OE1pN0xhaWZsY2hXSTdUL2gzSEhwVTlC" +
                "WjlDV2FVbjdkbEREWTMxU2RESDdkeDRyN1lUaTJnSkd0dVFiMDViZUZPSGpYdGJSQk8xTS9HTEdMcEpidXhJY3dQcUVMUW5k" +
                "UTA1ZjFnT01FdnNlcmViWWZSSVgvNEdkMENkcy95SWd3PT08L1NpZ25hdHVyZVZhbHVlPjxLZXlJbmZvPjx3c3NlOlNlY3Vy" +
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
                "RENDQXNpZ0F3SUJBZ0lVUUZKSFFMd1diSjMrVlZ2KytYQ1pjRS9GR0JRd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2F6RVVN" +
                "QklHQTFVRUF3d0xSVVZVSUc1dmRtVWdRMDR4Q3pBSkJnTlZCQVlUQWtOYU1TMHdLd1lEVlFRS0RDUkhaVzVsY3NPaGJHN0Ry" +
                "U0JtYVc1aGJzU05ic090SU1XWlpXUnBkR1ZzYzNSMnc2MHhGekFWQmdOVkJHRU1EazVVVWtOYUxUY3lNRGd3TURRek1JSUJJ" +
                "akFOQmdrcWhraUc5dzBCQVFFRkFBT0NBUThBTUlJQkNnS0NBUUVBbmJhekxua1dycmpzWkZFamVrL1NGOUQ5RC9KYWRvRlBx" +
                "amE2SU5hc0E1d1VSUHJHOEduU09DeVJWbDV4Zm5KNHBpOWhySHNkc0VQUjhVa21HS2t6UVR1bFNzMnI2QkpMTXJUVDdKWGsr" +
                "bjhUZVZRT3VrWVlnLzJLNEVlamJRZFhaOE43cjExeGNPaDlXbkJJWWZ3eFJlbk5pVk8xUXdWYnk0SSt5S3BVZ0VxdEMva3Y2" +
                "V1lPT1BiNk92ZDY0R256KzhsN0c0UTg1dDlHZGVoTkRrS1k2RzBkYkJGVWhrdy95M0VjQWJTOTNvbElERmxJVUQ0MnpsWGVB" +
                "Z2s0ZGdrMS9Lem9IcUdSZ21iQzhiN1piak1QOU1wb09KNysxMnhCWTBEaXh6ZGlYZjR3bDFpNXRCS1JjRWhoeUswUE1LVHk5" +
                "Q3lJRGdYMktsR0xXTW5HaEFjdUVRSURBUUFCbzRHWk1JR1dNQTRHQTFVZER3RUIvd1FFQXdJRjREQUpCZ05WSFJNRUFqQUFN" +
                "QjBHQTFVZERnUVdCQlNyMlhYT25hRUlpWGRmQnBRSUU5TGtEYWgvOVRBZkJnTlZIU01FR0RBV2dCUTRQeXJzUEJPKzRQK3ha" +
                "ZmNkZm5PbFBObVFrREFkQmdOVkhTVUVGakFVQmdnckJnRUZCUWNEQkFZSUt3WUJCUVVIQXdJd0dnWURWUjBnQkJNd0VUQVBC" +
                "ZzByQmdFRUFZRzRTQW9CUndFQk1BMEdDU3FHU0liM0RRRUJEUVVBQTRJQkFRQVEzTFlKUFJIYmhuRTNhK25BY2xqMW9pNlY4" +
                "b2NOVkxuclQzYnlHc3prQkZMcDFyY0dIcDYwZG90dG9YT2xPTytuS1N5ZDd0akZlVlpJSXRjTXpWcklXT3VFVmREOTkva1gr" +
                "M0FWaHRNVXFiZlIrK2FXY2F1MHBVeXBKVDV2eEZxRDVoM2wrWmlidnlGQi9DYXNSMG5UbS85c1BQMHpHVzQyVTQyWHhvdUUx" +
                "aERHazNLR2M1czhvdC9kOXBiQUhaUysyZTA2eExLUVVpSjlrcEFLdlJ0SXF3L3BBVElRMklkcUtiMVZtT3B4Y0RFWmVFY29k" +
                "WlhoakxWL2VVeFA4L2ZMNE5CMUVrbU5lc3BDc3FnSWRHQ1Y5aDFNZTljcndDSTFDcUpoQlY3VkxPOUt5K0NhaFpHbmU4VWlL" +
                "L0NiUktDYU1Dc0JRckJzdzJsd1l0cTFicVNvPC93c3NlOkJpbmFyeVNlY3VyaXR5VG9rZW4+PFNpZ25hdHVyZSB4bWxucz0i" +
                "aHR0cDovL3d3dy53My5vcmcvMjAwMC8wOS94bWxkc2lnIyI+CjxTaWduZWRJbmZvPgogIDxDYW5vbmljYWxpemF0aW9uTWV0" +
                "aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgPFNpZ25hdHVyZU1l" +
                "dGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZHNpZy1tb3JlI3JzYS1zaGEyNTYiLz4KICA8" +
                "UmVmZXJlbmNlIFVSST0iI0JvZHktNzNlMTdkYjktMDViNi00YjRkLThhMmMtOTg2YTYyYmNkZWZiIj4KICAgIDxUcmFuc2Zv" +
                "cm1zPgogICAgICA8VHJhbnNmb3JtIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4j" +
                "Ii8+CiAgICA8L1RyYW5zZm9ybXM+CiAgICA8RGlnZXN0TWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAw" +
                "MS8wNC94bWxlbmMjc2hhMjU2Ii8+CiAgICA8RGlnZXN0VmFsdWU+Wk1vTnVtNFBBdW1BWitoZkVqMUVjeE0xUEpMb2taejZF" +
                "d002MnpHV1lpdz08L0RpZ2VzdFZhbHVlPgogIDwvUmVmZXJlbmNlPgo8L1NpZ25lZEluZm8+CiAgICA8U2lnbmF0dXJlVmFs" +
                "dWU+Ulc2SGh4QTRPaVBab05IUWp5Yiswc3dnOEh0MmJjL0dycEhDTnpjRzVtNDU2TlExR0dya0hZMmtCQ1FYSThicFB5S1FP" +
                "ajNaWDRnNkt3ekRZZStWWUNRVlVySWNiU3JUZFloZjVVRjErc2Q5QzluQ2lzZi9mQzB1eXZJOXQvLy9mVWhyNFRML3NwcTQy" +
                "eWE4Zk9rMkRHbTBxa01kNkY5RFNRR2o0NFRlaGl6UXFyRXpoU3owSU8rNFdsTk9mY3JmdDBHb3lRcGp1S1c3TlQ0eEhjdW9z" +
                "NzZvVEQyWHQrUGJibVlLR1piRXB4aitRSkJBUTZTaTExcFpOUURZTVZoSDROMFM3cWhucVRyU3d1UUtDS2hUNUNiOFlOVTRh" +
                "eWg3K3JsZlprc2FlUHB5ajFIWEIvVVdGa3JzVndCNzd6cEh3aWNHYjBFd1RMK1A1UWIwTklxc3V3PT08L1NpZ25hdHVyZVZh" +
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
                "RENDQXVDZ0F3SUJBZ0lVSFV5d0crSWlFaFZyK1ZObE9sVE5pL2NqYUU4d0RRWUpLb1pJaHZjTkFRRUxCUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFv" +
                "dDhvU1VhTitBeEhoWDMydGFaZFB4Q2tVSFhNVkcwOWNQbzRLZ2xhYWhxSHBsN0RoTWgrd1RmMlYwaDY3UWNremlTV1Y0T2FK" +
                "UW9NT0x1RlY2YjJMNm5YdXRsV3ZjejNXTDJNNUNIazJaZTlaV3ZaRjVZTmxiU3RESlA2b2s2NU9xWnhYNDFyTERjZUZyVGJO" +
                "bEZTY2tENzhhS0N0UFBrVDU0MVI1MFgxRmhZdXAzd2duVWY5cmgrN1FzNkY0NTFpME9rOG53QXZmWG5SaU1wSC91a0VVWFQ5" +
                "TDdSNVFQUkxySGF0Qk0xUHdQL3VNMTFxTnVhYTlQbEJBZVJiRit5eE9IYmJIQVkxK2dka0RQd2lxalNLdnN5UTRFSEtwbUJm" +
                "c0xhaUZsQXR2WnNtcEpjQlNUZko3S09VNy9lNHBFd0xabXV5WFc2dzBWRTQvMzBOcjJsSVFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCVCtvWlcwbWtQcFNDbmFyblZoYUlDVytxampt" +
                "ekFmQmdOVkhTTUVHREFXZ0JRNFB5cnNQQk8rNFAreFpmY2Rmbk9sUE5tUWtEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkN3VUFB" +
                "NElCQVFCNS9UUyswQmFQMTVKaHBoTFN0UjVmQzN0bmdncEtvQmQyeWtwSkJUUEIvRWY1d3RGWUg2Wkx5R0JNKzBlU09XbU9H" +
                "WVhIU2JEdEt5b0M3R3g2cFhXQ0xOck90cXM2NW9kQTg4MkNEb1lINEZQRUEwZ2JabjVrMjU5dXphRUs2S3JJdFRiM3BUZTZU" +
                "cFVzZloreTBjVW51NUk3UysrcVdHR3B2ZXNLa0hOdkpyVndZYlM0SDUxVWt0aVpEMU1PbEMvYUo5dzRnQi9mbXVtUFg3NnJr" +
                "S29PVjhuZ2Z2RWtsUW10Z1pTSTliVk5Pbm16SlRCaTR6QWo4Ny9xSCtZZVRzdzlPa3BMUlluank1RzZreEdScGhoajU0WnY3" +
                "dllJN2taenF2TDdkeTgzZWVkenRocXdTS01FWlR2K1ljc1ZQVDcyY0p3YzY2bU9ZNGdXNTVvZDNZV2w8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5TT1FPTUM1bFB3S252S3psSHBXL3pTWDVYQTYrbTl0OGtPYlNj" +
                "eXFnNVRxN01FSXhsbkxLR3ZrRTJ6Q3VzTkRMOWpIUlNPOEIzdlhHTmpYeUw0MWVaNE11aG9hWndzVk1NY2tyOGVmVFBESHJH" +
                "YUU2Sld0NUc4R2dvb2ZGZUp5OUhoRDlBZVhSK1BuVE1QV3FkcTNjK2h1eDFFQmtHS2ZvWVkrdDNWbXd1aGM4YnZYdFZDaHNS" +
                "Y2tZMFc0Z0Rubi91dDFMR2tzMzRkSTRqQ2lVNytKM0wyRkQ1SnFGc3o5cHN4eXRKVGNld1hqeGs1Q0VoTTJqb3JKN1JSZlRJ" +
                "aTJCZzk1MGdQM2dxYUtLamlYVWR6aWRKdkM3SmFYQXNmTlFCcS90Q1hReWkyZVJiVEN5bThkSWhlcVJMTnlJc1dLdFYrTzRC" +
                "bWFmNkxhWDE4RHphdDlWV0E9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "RENDQXVDZ0F3SUJBZ0lVSVVlME1rOHJ5TEprdE5WVDlVQU1lWlo0aGZRd0RRWUpLb1pJaHZjTkFRRU1CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFs" +
                "WVZqWXhhenU0L0FaUkkrZkdJcWNSeEt4NDVoZmxGMTRGVVl0YktSdmRvam1EckNXTzgyVjRraGlRL2piSEdLTS90Z0F0Rk9D" +
                "TldtS0xOb1lFU3NGQ3kvNktZNGp5NHZRUElTNENLek5yQ3NWU0xBMktFK0V0cVE5MjlHT1o0dyswMXdWWEZPN3NjRUJxRmow" +
                "d3Zsd2JjSmhOQ2o5WDBvVHk1S2VnL2haZmpqUC82Rld3NTFPanEvYW9seTFSREZwRzJXYTBHY2pRbjZZMytNdHAwVU9jMEkx" +
                "NUlpMnFVcDdLVE93KzEzMHVRYUowRE5XMllaeEw1THB6eUFoTjl2WkllWjQ2eFYxdXBtVXY0WVJHOGdDeC9RTm9MZm8rOFJi" +
                "VndCMXpBWVhoenhTV2JOZGpSaU1GYXRNU0lpUXIwU2dqYjEzblA5Y1ZKQjBUMjN0UkJJUHdJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUlcyZDUxNFYvY0VGVW5Hb2x0ZGx6WlJmRXF1" +
                "REFmQmdOVkhTTUVHREFXZ0JRNFB5cnNQQk8rNFAreFpmY2Rmbk9sUE5tUWtEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRBVUFB" +
                "NElCQVFBdmNGOERMU09teVpzcXJWU0ZTbittNSs0cDZtRjVMRmRjVTZ3SFFneDQvOEpqRmgrVnB1anMrSU5XZEpnSmtRazNL" +
                "M1QzT1BkSU5weEhVUEZRQlhuVjloc09UWGRzd0FoZCt6MzVRVmlWVTRsaERWRTZvbVZzck0zdHg1L0I1L0dVZjY3cWgvclZY" +
                "Z3FEbFRBZU5DK29MWDFDT0NtTC9oNHZVcURyQk50cU9jZVNEWUx2ME5HODIyNm45TFJaQnZIVjRwYzhYQkN2YjhRMS9uKzZy" +
                "Z0VIWG5tL2JQenRlQVlhcWtiRXA3eVlFaktPeFZucjFvUS9YeHBpN2oxVHYzUTlveTJxd3BvNG52aEg2NXBjMkI4K1lLUUI3" +
                "Y0R2MVRSMmZBc2FLZ3UrRXR1U0lidjNZWkh0bER0OEtmYmtPVG0za3BvTFljTk4vbHpvc0VYVGt1eHY8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5EQnIwdnd1OGl4N21oV1B0Uzg1cGNGRURPUW11aCtMeUxxcyt2" +
                "MVRpczZTbFRrbGg3U01FOTJRRkNMa2ROWi9sTWx0dEg3Z00zZXFvU2YwV2VGK25idXJVNFlzdGNVa3ZqRmdlczJaaFlDNjFk" +
                "SU5JWjFNc3MrdmMrQUVZSjQrTjBWalcrT2Z6ZS83ajNBeitiTmpZZWRQODJYck5JQzdndTdGKzJOZm1HS1RsT0RRUmkyOVNW" +
                "N3VaaFliYU5ZTStKaGJDRzVTWUtlaW15UDdXUnhpSGM4Q0dlTTNmOENXbCtrckhCTllKRUtGbHVtZWcxT1JVbEJ4TmlnOC90" +
                "M1JmUFo1YUpUSkJndS8rKzNVWEpFQjJvb0NsdlJ1bFpPcUpwSTUvL3laSkFtSVZBNEsxTmozN3QzVFpjbVlJN3NHL1A3dXlD" +
                "R1BGSWxzVC9rVWd4MGdSWXc9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "RENDQXhTZ0F3SUJBZ0lVZXdLcU93dGdOZXlQOW1aVVJZQStyTEgvcnYwd1FRWUpLb1pJaHZjTkFRRUtNRFNnRHpBTkJnbGdo" +
                "a2dCWlFNRUFnRUZBS0VjTUJvR0NTcUdTSWIzRFFFQkNEQU5CZ2xnaGtnQlpRTUVBZ0VGQUtJREFnRWdNRTB4SERBYUJnTlZC" +
                "QU1NRTFSRlUxUWdTUzVEUVNCUWRXSnNhV01nUTBFeEN6QUpCZ05WQkFZVEFrTmFNU0F3SGdZRFZRUUtEQmRUV1U1VVJWUkpR" +
                "MHRaSU9LQWt5QnFaVzRnZEdWemREQWVGdzB5TmpBMk1EZ3hOREU0TURsYUZ3MHlOekEyTURneE5ERTRNRGxhTUlHQ01Tc3dL" +
                "UVlEVlFRRERDSk9SVTlUVkZKRklDMGdjR3hoZVdkeWIzVnVaQ0J3Y205emRISmxaR2tnUlVWVU1Rc3dDUVlEVlFRR0V3SkRX" +
                "akV0TUNzR0ExVUVDZ3drUjJWdVpYTERvV3h1dzYwZ1ptbHVZVzdFalc3RHJTREZtV1ZrYVhSbGJITjBkc090TVJjd0ZRWURW" +
                "UVJoREE1T1ZGSkRXaTAzTWpBNE1EQTBNekNDQVNJd0RRWUpLb1pJaHZjTkFRRUJCUUFEZ2dFUEFEQ0NBUW9DZ2dFQkFLeWlr" +
                "TG14TkFpWE9pMWJvdnhhSENDWWs3YmE5ZFlZQUtCNWR5aExGRFJnVXFDa2V5OFNwTWc2QkRwZHMvMEd6WFYzS004MEVHUEtw" +
                "UUIvMWVuM3RpZEIyT3k5QXpiTUQxaFFRVHh0ZCttS1ZiRUpvc1d4d0dIR3dHaGU5Szdwdk5zdkJRaFFzOUhyK1hHTTJHcENn" +
                "ejFmQ0F4NW1NY2JGM2p3YkJIWHlWaHhuTjhndDlKTytHNGludk1JWWdVQXJ1Mis4cjFzeklKNE9FVGRsdVFQVXJFVWRZdDVp" +
                "WFhvSTExblk0VXNNUi9YOTh3NnBHMy9YMlBtQzI1cEpsUHphR3dkOE1DVi9aS1dENXh2Y1ZVV1ZsZzJFRTZjM1Zpc25QaHNK" +
                "a1ljRVJlQTRDYmpyak1XUWVyTDNKci91ZkQveHlTMHlGWHNMaUcxUVU3YWZLTlprVzhDQXdFQUFhT0JtVENCbGpBT0JnTlZI" +
                "UThCQWY4RUJBTUNCZUF3Q1FZRFZSMFRCQUl3QURBZEJnTlZIUTRFRmdRVUY0VzhRMGV0c1RHY2VPNTBBZzdKWjBnQy82OHdI" +
                "d1lEVlIwakJCZ3dGb0FVT0Q4cTdEd1R2dUQvc1dYM0hYNXpwVHpaa0pBd0hRWURWUjBsQkJZd0ZBWUlLd1lCQlFVSEF3UUdD" +
                "Q3NHQVFVRkJ3TUNNQm9HQTFVZElBUVRNQkV3RHdZTkt3WUJCQUdCdUVnS0FVY0JBVEJCQmdrcWhraUc5dzBCQVFvd05LQVBN" +
                "QTBHQ1dDR1NBRmxBd1FDQVFVQW9Sd3dHZ1lKS29aSWh2Y05BUUVJTUEwR0NXQ0dTQUZsQXdRQ0FRVUFvZ01DQVNBRGdnRUJB" +
                "RWlKclhUQWlvNE9ORDh1RVc1dlVtRi9BVmtQYkNSYTRidFdQeXhzLzJEM1NUcnU2TDc5LytGNnlaRU93Njh3aDR3cEdqTXBq" +
                "bWZTdWcxRFhmTUcvNUFVY0p1eWF0SHk0dXhDMzNVTW42WEQrUThNYS8rYi9Sd3lXcmcxbDRVQlZQb2UxWmlIZUtTT2UrVUhs" +
                "WitWaitEQ0F5WHJLdThIdS84VEdEd1pWNStiODQrb1JWd1BIcS93RGtndjc4NVBkRkdPY2h6SDJNTUhlRktZSEJWeEdEbldC" +
                "UnNvb1VwdUR3akp6TGZWdVZUVUFoOWJudWdrVUpmSGh4ZGZjM3g1b3JGa2k4aDJkRVh3Z3o2SHhiVGQyYjc4d1kwbzNoV0JT" +
                "UldLYU1uMlRlZmx0WFE0dE9ra2hBNWRQUnUxa1YyeXBDZ01mSDY4UWgyNTBkSjBocytpOG9RPTwvd3NzZTpCaW5hcnlTZWN1" +
                "cml0eVRva2VuPjxTaWduYXR1cmUgeG1sbnM9Imh0dHA6Ly93d3cudzMub3JnLzIwMDAvMDkveG1sZHNpZyMiPgo8U2lnbmVk" +
                "SW5mbz4KICA8Q2Fub25pY2FsaXphdGlvbk1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1s" +
                "LWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1cmVNZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3ht" +
                "bGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+CiAgPFJlZmVyZW5jZSBVUkk9IiNCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJj" +
                "LTk4NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAgICAgPFRyYW5zZm9ybSBBbGdvcml0aG09Imh0dHA6Ly93d3cu" +
                "dzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAgPC9UcmFuc2Zvcm1zPgogICAgPERpZ2VzdE1ldGhvZCBBbGdv" +
                "cml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZW5jI3NoYTI1NiIvPgogICAgPERpZ2VzdFZhbHVlPlpNb051" +
                "bTRQQXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZaXc9PC9EaWdlc3RWYWx1ZT4KICA8L1JlZmVyZW5jZT4KPC9T" +
                "aWduZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPmxPU05iNlJLUDNkZEFOUEZuRlhHWmdRL3cydEV4MFZncVE4NElQb3A3" +
                "SUNYWDdtNW5Kd2cwZXBQZzl0dTYzd0JwelliczltQUVUTWxidnBaeUlyTGt2OE9EL28rZ2hVUWdHTjErd0pacXA1dlAvT0hh" +
                "cVZjdGx4bFBmUDhhRkRkMnpFOUVvbVhZSjNGSEx2RmVVbTFTVzNINzFSRmF2WlQvSDFqNE5JT1ROUlV0QTR3N0VwZjVNUy81" +
                "TTg5NTA5Ylc0YWFuTEdDVituQlhNWHBlcjFIR3RkQ1Vncko0VmRJUGlUWHdWTnpYSitUZjM5UUdTRS9FL0Y1a3ROelVtcUJq" +
                "Z0FVaFNLZFlyajFjamJuZzIrSzBnbVJRVnlnS1prY3c1NFZIYUNpRCtYL1JaWVh5b3RRcHFLY3hnRjB5Q3IvWlVQRTZtekJu" +
                "US9ET08yRi9DU1RTdz09PC9TaWduYXR1cmVWYWx1ZT48S2V5SW5mbz48d3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlIHht" +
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
                "RENDQXZpZ0F3SUJBZ0lVUXMxS3V2Q1FOdUpsRVVJQ01RbkNpdnpTYkhBd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dab3hL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVVVd1F3WURWUVFLSGp3QVJ3QmxBRzRBWlFCeUFPRUFiQUJ1QU8wQUlBQm1BR2tBYmdCaEFHNEJEUUJ1QU8wQUlBRlpB" +
                "R1VBWkFCcEFIUUFaUUJzQUhNQWRBQjJBTzB4RnpBVkJnTlZCR0VNRGs1VVVrTmFMVGN5TURnd01EUXpNSUlCSWpBTkJna3Fo" +
                "a2lHOXcwQkFRRUZBQU9DQVE4QU1JSUJDZ0tDQVFFQXpqV2czcGNDb0FBTEtPQWloYVRsYUwwUisxbi9TNzRRZnRnODVnUW83" +
                "OWpxK3lsT0FwUU95L2M1Z3M1cE1BWm51OStBcXVSeGRMOFNtdjdFaVIwOEhIbENVWUFHWE53QjcyM3FXTXlsUUNsYVpMSXpR" +
                "YndZZ2lRVHc2VllDU29iSGVLdm9UR3o5cHVZVVROdE1FYmIzUjJhSXhZd1U3ZGhwL01yTmhJQUNLcFgvWkpsS0Yra3FHNzJp" +
                "eEkvU2UwWjRWZ0tlbE1hR3BudWh3UFFLdm9CZXR5T3N4WW1pckJxN0dKZ2lkWXZWdWdHOVFOeXdVbVJyYytkYmlJSnlDd24w" +
                "R1JnN3oybHFOeDNxUEp1bzNyWG5vRTdhNTF4bEFrWjdrcVFkeFhtWHpieVZyMXVWK3FKazd6K2JGdHowNFlrbHpmWnNyWnhw" +
                "eFJacGxZSU5KN1VBUUlEQVFBQm80R1pNSUdXTUE0R0ExVWREd0VCL3dRRUF3SUY0REFKQmdOVkhSTUVBakFBTUIwR0ExVWRE" +
                "Z1FXQkJUdnV2TDFIOEZwZFkxcWNBdXdYMUg4SDZJU29EQWZCZ05WSFNNRUdEQVdnQlE0UHlyc1BCTys0UCt4WmZjZGZuT2xQ" +
                "Tm1Ra0RBZEJnTlZIU1VFRmpBVUJnZ3JCZ0VGQlFjREJBWUlLd1lCQlFVSEF3SXdHZ1lEVlIwZ0JCTXdFVEFQQmcwckJnRUVB" +
                "WUc0U0FvQlJ3RUJNQTBHQ1NxR1NJYjNEUUVCRFFVQUE0SUJBUUJVRHBveG56WStsSTN0U0RTRXFDVVlaUTFvT2FvYk1yaHlB" +
                "MlNOT1JFYXpTWURMaVBLTDE1Qjc3UHA3cHpWU2NybTB2MVlDbmVkSUVpeVIzdHBWYytiY0Fvb1A5RnIwWW5tcXhrM0RrRDNT" +
                "NjdscHc1eUI0NExQd0oyOGdtQUdvK0hKVzZzZk9TWUloWWdrSXJTL1pkQ2NuL2NMK3VHM3praFVGQllocEJ2UkdRK2VvMGZa" +
                "ek81TUQ0RnNHa3I3bnpJWXZ6di80TDZwck84c25vQ2RpMFVIdTd6Z1NOUktsbVBCcjBCSnRTeUF3UUlrZnZJbUYrcGZOWHhB" +
                "Y20wVnBHSjZMNDRnRmFmSDdFeWRTN0xhaENFY3ZLUU1ESUJ0enYyRkhqRmJYMjVhYzgydHRDUm1GdExrNXBTS01JZmRUWUVr" +
                "My9GYmw0YlpLejYyNlpWZjByMzwvd3NzZTpCaW5hcnlTZWN1cml0eVRva2VuPjxTaWduYXR1cmUgeG1sbnM9Imh0dHA6Ly93" +
                "d3cudzMub3JnLzIwMDAvMDkveG1sZHNpZyMiPgo8U2lnbmVkSW5mbz4KICA8Q2Fub25pY2FsaXphdGlvbk1ldGhvZCBBbGdv" +
                "cml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1cmVNZXRob2QgQWxn" +
                "b3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+CiAgPFJlZmVyZW5j" +
                "ZSBVUkk9IiNCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJjLTk4NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAg" +
                "ICAgPFRyYW5zZm9ybSBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAg" +
                "PC9UcmFuc2Zvcm1zPgogICAgPERpZ2VzdE1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1s" +
                "ZW5jI3NoYTI1NiIvPgogICAgPERpZ2VzdFZhbHVlPlpNb051bTRQQXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZ" +
                "aXc9PC9EaWdlc3RWYWx1ZT4KICA8L1JlZmVyZW5jZT4KPC9TaWduZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPkpUTC9N" +
                "eFAyU0d0Zm1sL0Z6dzZLS0NWQUZnQzBmek1hMXBGbmhrN1lURDA5d3g0VHNBT2VyWnlqL0tzeXVpQjRFdEtrWHI3cW9pUFlM" +
                "aWNaS09OQVdGdlIvSVlJWjJpTEo5aHFicXY3eHlFWjl6UnRMZnZUaTlWMUloT0ZLbjBXSk54MDlmbTFQU29IZ0RPM1cwNldW" +
                "S2dqT3c4cWlYeFNWWis1OGVURUxmRm95SDFtRXNSUHRuNUpNaWdqSGk0cHFsMldRWk9ERlYzUTNBWkUyc2NLclN1K2F0TEtr" +
                "Q3h0bmgySjBoRUI0TVJFNktXQi9ETFlobUFnRE0yNVNxQUQ5eDllT3NlUytDOFFEVUkvNmR5OGUvSDEzTFd2TjVqL0ZZSlBX" +
                "TmdkMG5WaXliZWRKQnNReG80TVlpODgxL3k0ZWVOR0RXZE5OZlVwS2FUcmJHSjkvZz09PC9TaWduYXR1cmVWYWx1ZT48S2V5" +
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
                "akNDQXNxZ0F3SUJBZ0lVUnI1WFdIdkljRm95L1B1d1F6YzNhYXpmRGJZd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2JURXJN" +
                "Q2tHQTFVRUF3d2lUa1ZQVTFSU1JTQXRJSEJzWVhsbmNtOTFibVFnY0hKdmMzUnlaV1JwSUVWRlZERUxNQWtHQTFVRUJoTUNR" +
                "MW94R0RBV0JnTlZCQW9NRDBacGJtRnVZMjVwSUhOd2NtRjJZVEVYTUJVR0ExVUVZUXdPVGxSU1Exb3ROekl3T0RBd05ETXdn" +
                "Z0VpTUEwR0NTcUdTSWIzRFFFQkFRVUFBNElCRHdBd2dnRUtBb0lCQVFEcWxiMzcwazhFbGx1M1kxajdLakVvUXJOcTNLSFRW" +
                "QVFpeS9WbFlFNnUwUE9ndllCRWc5dVVONWp5VWFUdVd4eTE4NXo4blJWd0c1ME90NVJWZm5hMEZOMGJkcHl2b2tueEVkM3p3" +
                "Ujhqc0k3Tld0VnF1TFpUUis4MW1lZTJRU212SWF2TUJPSmcxUEc1VEROZFJlTGJ1SlpVRXQvUXAyVEtxN0JWWk1QTG1WenI1" +
                "OEZOYlFlRDNuU094dmRsOWZDZTZmZ1RTTmtIa0RzR2U4ek0rLzdXN2NGN3VMZkc1MUh3VHA4N1Z3T3grMVVxc2hUVmxhQjlq" +
                "M3pIcEwzbDJVVUhFUzhHbmpQV1FpbFRGRnZUWit5NndMWThSeG51enNxWG5HNHA3SnlvYi8xcjI5ODBpSFRtMHVYMHdmM1gx" +
                "RmlRcDZkSDN3cGdjYTY4OUwxWnRuTkJBZ01CQUFHamdaa3dnWll3RGdZRFZSMFBBUUgvQkFRREFnWGdNQWtHQTFVZEV3UUNN" +
                "QUF3SFFZRFZSME9CQllFRkpFWkRrYkIzQXpremg3Nm5LVEJDdFVoTTZ5U01COEdBMVVkSXdRWU1CYUFGRGcvS3V3OEU3N2cv" +
                "N0ZsOXgxK2M2VTgyWkNRTUIwR0ExVWRKUVFXTUJRR0NDc0dBUVVGQndNRUJnZ3JCZ0VGQlFjREFqQWFCZ05WSFNBRUV6QVJN" +
                "QThHRFNzR0FRUUJnYmhJQ2dGSEFRRXdEUVlKS29aSWh2Y05BUUVOQlFBRGdnRUJBRm5LQ2FBb3NES3VFbHk3blFoS1BaU2dZ" +
                "ZmplVjRsQjNCeWhhKzlGeEdGc3A3MUowVHhyOGF2Y1I5Nk5yb3NDSHB1WWtmYzlIQ3Q2cFdGUVViMFh5eWNKVzZrbFFHaXB3" +
                "enlyamtvaWhZWGtKbUw4S0owQ011SFQ3emZlbGJHWlZXZnRGQXk2aWxOTVBNQlRQRkp2RWorenZWSm9NZTM4UmR0VS9HYmFh" +
                "ZTBxcXF2N3hQZ2NGUXVDV05NU3p3VmRKdUNlVXhqVldhWENLZ3VXdkFiK0VrRHZRTkNTWmpocU5tUHN1NVVpUVEvTjBRZW55" +
                "ejkwT1lGbWwwUjZWdFovVElnZFIzL2o5dDZTcXJiTjVtWE1JNC9LMFZ3NHZFZ0FXRTBwVDdqUTNYSlNWYzBUSUpPN3dUY2sz" +
                "R2NaNUpFekxNa0ZHcU9GU3QyOEQxYTlNVG1ncXNBPTwvd3NzZTpCaW5hcnlTZWN1cml0eVRva2VuPjxTaWduYXR1cmUgeG1s" +
                "bnM9Imh0dHA6Ly93d3cudzMub3JnLzIwMDAvMDkveG1sZHNpZyMiPgo8U2lnbmVkSW5mbz4KICA8Q2Fub25pY2FsaXphdGlv" +
                "bk1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1" +
                "cmVNZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+" +
                "CiAgPFJlZmVyZW5jZSBVUkk9IiNCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJjLTk4NmE2MmJjZGVmYiI+CiAgICA8VHJh" +
                "bnNmb3Jtcz4KICAgICAgPFRyYW5zZm9ybSBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1j" +
                "MTRuIyIvPgogICAgPC9UcmFuc2Zvcm1zPgogICAgPERpZ2VzdE1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3Jn" +
                "LzIwMDEvMDQveG1sZW5jI3NoYTI1NiIvPgogICAgPERpZ2VzdFZhbHVlPlpNb051bTRQQXVtQVoraGZFajFFY3hNMVBKTG9r" +
                "Wno2RXdNNjJ6R1dZaXc9PC9EaWdlc3RWYWx1ZT4KICA8L1JlZmVyZW5jZT4KPC9TaWduZWRJbmZvPgogICAgPFNpZ25hdHVy" +
                "ZVZhbHVlPkpZQjVrNG1RV0RxWjN1cUQ2MlE2R2w1eUlsQ0gwaCt2akM1MGVNdG0yZlBhbEFRU1doSjVwN0N5ZklxbGROQzky" +
                "eGQvOWcyT0RwdXYzcitVRlN4VndnOFVnN0llT2FsQjJnT1ZEakdxamtIUzIzWVNYdjRqMXFMMUhvRmhTVlc3OUhrN01sWjVi" +
                "ZUVxc0E3NnMzUDJlYmhObzZKWnZka2U5R2lmV3cvZlZVanVqN2dZM2pqQlN4R245Ukg3eDZDTVcvRmM5TDBrRFBweldOd3Fi" +
                "bVlNWTZxeHlNeldqT2JVaWVqZVdRZWtYdWdmdTFyZWtvZXZPejRDMXRYYWhTeHpaM2gyYkRWWWtoV2JKbzlTUW40RW5yYTJV" +
                "Z3VwS0VRTi9QRWpvMlN1VUZ5a1pldmNDWGIyS1NkSktGRWRCL2NjVjZTM1V0YkxvdFNVcVNRa2N4UENLUT09PC9TaWduYXR1" +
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
                "RENDQXVDZ0F3SUJBZ0lVVUUrR1poc0hkS1NyTWtQYStYV1ZwSnY4QlVrd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFEwTUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFv" +
                "UVI3Mk05SGdZdEEwcmFySitLMDd2WURPV0VITEdtZDRVYlV6OE5uWnhSd0dmZzRaZS9sNjh6RDFxUlQ0VWVKQkt6bEdHOEpJ" +
                "MXdPSkdVVW5mVUViUG02blBXSW5KRC9RUnpXNDBOUXp3eEo3NmJNaGVmeEhVOVdibmdOQ0dVR3dudjhqa1ZVc1FFM0IzMVZx" +
                "TFNkbU5heXdXVVF2NXpWRVE2ZERhaTN6amZERzg4VUp0QUtMS1ZYSjV5c1NTUEcxM1FQWTlEY1Rva0pUbDJsVGYvcmtFNGVM" +
                "L2RPNzFFdFNzakU0aW45ZXpHWUJTeVNGYmJFZmhDM2tpckdSOXR5WDl6WWtXbkVacHBnT0FzSmJMUFlMS3ovOGlFcjRWNEpo" +
                "VzM1Z05vNENVV0lDQ0svL3JWL1V6NUwrRVlBQ3Z4cG5LeXhTQ0Z6Zi9kM0FLYjRMVFFUK1FJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCVGYzUWVYeWg3QWw0dVR1dE1UcndyRGRnQ3JF" +
                "akFmQmdOVkhTTUVHREFXZ0JRNFB5cnNQQk8rNFAreFpmY2Rmbk9sUE5tUWtEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFDUUhwdFpSckUrZ3JCVEYvRW96Z2FEbjdBY25GeCtxb1lwVzdlQ3lVS2VUTmhNVmpBVEFqcnZ2UFVuZnNjZEtGNS9o" +
                "WldyZjZxSzdVNHBRZW4vMGpuOU16RHY1U3VKVm0zWkhMRWRqQzRCcnVQbHNjR1FyL1VCSGM2Y3VJcHlTcGZEUUw2ZFVTc1dr" +
                "ZUZuMDVIMUpZbzNBZ0NydnAvSlV5QnlrYmZtU3lXaUNhZTFJd1oyNnJrZjNzOE1PRy9oaVk2SVY0ek83RU1iN2tSTE5vQ2VS" +
                "S1A1ZjEyRjU3aUFLbS96QWE1cWRnVFlmenYwRXJLdVdFV1EyZWFNc2wvazZ0Tm0yamNmMEE5dGs5aFhmSm1WN3FNUGpGQ2kx" +
                "c2JHS0RnWCtRU2d3ZUhwRTYxWVZFMGlqclRkc0tqRW0yUCt0RkdYTE1sK2t5MlV0eUpua2JrUjRZaE08L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5QSkk4OTl6WGtGczc5cHRvYVJ6dGU3YXhFQXVCVkRhUGI4YUVH" +
                "M2lMUXovVEtTMDFDTFJackpwWlhweDd2SW9zOS9SM0FMNDJlUEdmVmZCNWpTVG9MbEdERDFJdVdqY2F4UlFEaWVLbTU3QnVq" +
                "NUg2SnIxVEltdzN6YnpvN3B2blpRS3F3Q1c0YkJLbEU2d3FRb3NRbk1UVGRHZzNuemVYb3FVZzFOeTZPb3VGem8rL205S3FL" +
                "N3NkSTZFc3dBU2MxTitpMlMvT0MzT01NYmhUb0JBYnZaWWUwUUZITWxqeGlGN0tKK1lXVzlUckJjc0VBVndEL0V1Q2xiNWJ6" +
                "cmdnZjJWQkVvNkJjaTZ0TTI5VFJ4eXQvNmMrN3VCamtrb0pubEVCb1lnQ3JhOWVicGNmT0V2UllYUFpxL0tjSW5xWnFrS1NO" +
                "US9NRDRmaERLMXZkK2RBMnc9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "akNDQXNhZ0F3SUJBZ0lVUzM2amE0OXJtc2VYMytxMFpqell0dGoyTGtZd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2FURXJN" +
                "Q2tHQTFVRUF3d2lUa1ZQVTFSU1JTQXRJSEJzWVhsbmNtOTFibVFnY0hKdmMzUnlaV1JwSUVWRlZERUxNQWtHQTFVRUJoTUNR" +
                "MW94TFRBckJnTlZCQW9NSkVkbGJtVnl3NkZzYnNPdElHWnBibUZ1eEkxdXc2MGd4WmxsWkdsMFpXeHpkSGJEclRDQ0FTSXdE" +
                "UVlKS29aSWh2Y05BUUVCQlFBRGdnRVBBRENDQVFvQ2dnRUJBTXpBeTV4YWNVV010MVVJNU5senBRQSs2MGFRTWpCMEFneEtl" +
                "US9PZ3VJcGpCNjZYSHFMZHk1bXJTQjRSallqRk1IUEE1VGZxYSt0Q0lZazZtRncvOTNZTU1TTHB1bGsxZ2x1MXB6Y2JmVk1C" +
                "bEdoa1pWUkczbjNkMk1BbncyS3I2UVFrd3U3NXZyKzN1YUs0b1plenJnWjJDTXVySythQXVXK1ZSL2JEcW9XYXl6TkxlMGtX" +
                "eElOWEQrMkhKTi9jL25OcnQ1OWhKNFl0cjJRbUVCbHdCUHB1KysvRnRNZTREa2svMGxWa3QxaGJDaGJsWkZiWnZvUnY1dXNq" +
                "N2pjejZZdWlhNUtNL2pmZnNaTkFGNDhuWUQ1TlR4dVpkODYvRnFMK0Y5dnVmd0tXV3RSZEdGMjNjTFFMODFWL3MyQlN6Qmly" +
                "dEJ6ZHIvUEUwTHZvRFhiamg4Q0F3RUFBYU9CbVRDQmxqQU9CZ05WSFE4QkFmOEVCQU1DQmVBd0NRWURWUjBUQkFJd0FEQWRC" +
                "Z05WSFE0RUZnUVUzL24vNEZxZGNGNFR4dm4xRTdKb3FmNmlRSG93SHdZRFZSMGpCQmd3Rm9BVU9EOHE3RHdUdnVEL3NXWDNI" +
                "WDV6cFR6WmtKQXdIUVlEVlIwbEJCWXdGQVlJS3dZQkJRVUhBd1FHQ0NzR0FRVUZCd01DTUJvR0ExVWRJQVFUTUJFd0R3WU5L" +
                "d1lCQkFHQnVFZ0tBVWNCQVRBTkJna3Foa2lHOXcwQkFRMEZBQU9DQVFFQUk5dHNCZ3NHWkJhZDU1dDZtUWtjRkR2SlFxRkVP" +
                "WkVoZFo1SXRQNkNSZ3o0YzdGd0Y0eExnRHdBUDVLS2ovUlVwYWN3YmREbDBBaVNFM09ETFRNWVhiYzY4UmY2aVZ4a1BoMEtJ" +
                "dlU1Z1pvczNxSzhQdE4yRDNRQ0Iwc1ZWaUt0ZXFBdk01Q0pEdmpIL0FmcUpKVGNMZnRzUld0MldaSVpkeDFVZlBEeXVNS21B" +
                "TXd6OE9qbExjWlVhallVYStoQXV3V2JYWGNDYU5SSTN6M3BrNVBPbHlSeEw2UmhLOHp3M3gxa2tVbk5LNjVrSEFJZDkvR0lP" +
                "RHorRDlYNERFenRZQmlhZmFjUmRQU21OdXFRekVIVXp6NThrOFpSR1lrRGVkeHdlYllLb2JBUXZraGNpWERvVTJNclg0VWVl" +
                "M1FrSVFqd0NuN0VBeVAwRGJYYUF4czBOZz09PC93c3NlOkJpbmFyeVNlY3VyaXR5VG9rZW4+PFNpZ25hdHVyZSB4bWxucz0i" +
                "aHR0cDovL3d3dy53My5vcmcvMjAwMC8wOS94bWxkc2lnIyI+CjxTaWduZWRJbmZvPgogIDxDYW5vbmljYWxpemF0aW9uTWV0" +
                "aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgPFNpZ25hdHVyZU1l" +
                "dGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZHNpZy1tb3JlI3JzYS1zaGEyNTYiLz4KICA8" +
                "UmVmZXJlbmNlIFVSST0iI0JvZHktNzNlMTdkYjktMDViNi00YjRkLThhMmMtOTg2YTYyYmNkZWZiIj4KICAgIDxUcmFuc2Zv" +
                "cm1zPgogICAgICA8VHJhbnNmb3JtIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4j" +
                "Ii8+CiAgICA8L1RyYW5zZm9ybXM+CiAgICA8RGlnZXN0TWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAw" +
                "MS8wNC94bWxlbmMjc2hhMjU2Ii8+CiAgICA8RGlnZXN0VmFsdWU+Wk1vTnVtNFBBdW1BWitoZkVqMUVjeE0xUEpMb2taejZF" +
                "d002MnpHV1lpdz08L0RpZ2VzdFZhbHVlPgogIDwvUmVmZXJlbmNlPgo8L1NpZ25lZEluZm8+CiAgICA8U2lnbmF0dXJlVmFs" +
                "dWU+UWwrMDZyZVpZRjhhSllNd0h1M2tKVWxJREJpSHN3ZTJOdU45Ylo2eHBOVjB0Nmo2cnh2dXBCZnNHQXBoWE80aUpsRlBw" +
                "SGN3ZHhORllJdks3YlJxc2xoeC9aZHFrcUtrMEUycmZacVpsVmRDczdnQ3BhTnN4b2JKR09Bdnc5alR1NzNGYm5jS0w3ejFk" +
                "OFBXclBMdWJxQnNKK0UwU2lydjBSb0gwNHNYbWJqL0VHd1YvODJJeFpGUlE0bm05dUNwc2kyUjFtdnVTUUI2TUVyOTMrSjZ6" +
                "bTZSbVdYUTdaaGR2NnNjWis0dWJ4MXovdkQvb3JQcENEZlpUYVJtY0g5K0VNdHkxWW1ra2NBenBFQXZnMU0reURkTjRrSys5" +
                "Vk56OUFYSGVJQUEzZW1jZStHZHhMQ1Y3YTlIZEt0TVJsK01lVVU0OEZoL2hoN2dRMEhJTGQ0S2NRPT08L1NpZ25hdHVyZVZh" +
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
                "akNDQXNLZ0F3SUJBZ0lVTFBreTVFdjFxWGJuVWJIdnRUM0xFWVo5aUFJd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFw" +
                "UmRaV1N4d2ZUYkc3aVNaYmY4VlBWQXk2azRUb2pJVEpGamJXSWVWQ3lTeFMvQ054VFN3Z3EwOU9KVlZaOTI2ZngwZnF3NVBR" +
                "TUQ4eU9mVXRCUjBrM3R3RmpHL0pPU3R0QlhSUFFGM1RKaDFaeUlZdFJXeGdwT0ZlTTdrNEErNHNJTTd2WmxxRUpYcHlPRUUr" +
                "NGlpWlZ1SFdmQVA5clJ3aEw2T0oraVNqSWJ5M3Y3WmJteVlHS3hFY3pYWWY1UTFJNEZMWFFiSDdOQXZCVUVSZURRRHVVMmFH" +
                "UC9odTJ0dmRNV0hiOXZYNmJXc0VKWk4xR1Y3WDVqN3p6MnB0TjRNN0hhVlhjVnF2L1Z2Qjc3d2diTFBuak9aazU0bmRsOVQr" +
                "ZUNCY000eXI4TWlxY29JbUtnWXVTWlA0U2dyYU1HeUVXMEQzdEJadm16VkRBTGNpWWl4TFFJREFRQUJvM3d3ZWpBT0JnTlZI" +
                "UThCQWY4RUJBTUNCZUF3Q1FZRFZSMFRCQUl3QURBZEJnTlZIUTRFRmdRVXZ1ajh6QTFGYzgwbkt0SmJhYk9tR0Y0bFZqMHdI" +
                "d1lEVlIwakJCZ3dGb0FVT0Q4cTdEd1R2dUQvc1dYM0hYNXpwVHpaa0pBd0hRWURWUjBsQkJZd0ZBWUlLd1lCQlFVSEF3UUdD" +
                "Q3NHQVFVRkJ3TUNNQTBHQ1NxR1NJYjNEUUVCRFFVQUE0SUJBUUFzTlAzTDVzWEwyT2kxekt6RW1rMjZNTjhsVGJQUDdwTWI1" +
                "Z0JnVmZKaDJLUVNEMzJ3eE4rbHlaN2NvOHlHb2g4TUVZVXNzRjF5SFo1YWM4bm5XVWQvWHZuZFpCL1FBOFBrWEkzYzQyZ1Bw" +
                "TktoK2VlN003bEhrNEhqK0QwNEwzVTVMekQ0VWdmaHZSWVdSMXJrcmsrUjFndWV5eUIvUFg2UEc3SXkyZzkyZElybHUrL1Zu" +
                "VWxzdnp4ZDRZMWJ3eFg2UUVJZjFUNjRvdXR6N1hqYllqdG5NNjZuMFBvT24zZGxZMnRqM2FPWk5pdTBWdHhXeXNqR0N0YTk3" +
                "QmNrelpnaElCTDl4YWZLYjN0Yk81c1NWQ2orL0pncXlKTlo2ajZsKzB1c3ZNM3hJUFpkQWZSSHUwcGE0b3NsTytIV1pST2Fp" +
                "V1d1V1JIQlhyKzZBZ2FPb29FSjwvd3NzZTpCaW5hcnlTZWN1cml0eVRva2VuPjxTaWduYXR1cmUgeG1sbnM9Imh0dHA6Ly93" +
                "d3cudzMub3JnLzIwMDAvMDkveG1sZHNpZyMiPgo8U2lnbmVkSW5mbz4KICA8Q2Fub25pY2FsaXphdGlvbk1ldGhvZCBBbGdv" +
                "cml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1cmVNZXRob2QgQWxn" +
                "b3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+CiAgPFJlZmVyZW5j" +
                "ZSBVUkk9IiNCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJjLTk4NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAg" +
                "ICAgPFRyYW5zZm9ybSBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAg" +
                "PC9UcmFuc2Zvcm1zPgogICAgPERpZ2VzdE1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1s" +
                "ZW5jI3NoYTI1NiIvPgogICAgPERpZ2VzdFZhbHVlPlpNb051bTRQQXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZ" +
                "aXc9PC9EaWdlc3RWYWx1ZT4KICA8L1JlZmVyZW5jZT4KPC9TaWduZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPm1RMlRo" +
                "MFdMM2s5SGhvM3h1MTdSQ2xYeEQ1RGZXSFVPU2Y5VUxnT0hUNGd3VWRmdzZ6d1lSWGFaRWVmVXZ4a1U0RU9YR0NHZTBuTnpY" +
                "N2lSK1hSYVMzSkhvL0hpVVdNZG1iblUrMjFzdlBtemZxdWdOUDhFd00ySVVzNGZJQmxoK0tKTHdjYXRzZXA1VkJ5N1NEeTVo" +
                "RGd4UWJvRk9tcXBOSEtDcnVYTUh0czk5c1BtOHdITWJFTzJKT3YwM2JkTWNrdjk1OGhiMTFrR2hGRXNpUDVWbGlYSEFtL0k5" +
                "djhiMVBodDBBTFpCYVBaSnJNUHN4TWhtakdoM04wQnd0QTJldmlWUmJuTHFGYkdvcmoyZVE5RlpnOGRjTzVENG5aMmc1WnBp" +
                "UHhEYWVKU1M4TTc0WTRna3JGM2tWd0p5TGhzZGRaMW9PNkEvKy92WTRrZDc0VkZwdz09PC9TaWduYXR1cmVWYWx1ZT48S2V5" +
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
                "RENDQXVDZ0F3SUJBZ0lVTks0emtLQjhNMllPN04yK0lvYXRsaEd5QjBnd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFt" +
                "NjlkTEdoamprRCtXTFpzVHM2VXdJUkFRTlMrbUJBMXN0dXB4cHlFYldtUGRidG85UG1ZRlg1em9MZGFqaSsxTEdna0crQWEz" +
                "bnRlMXNhbUIydmJEWUUwV2t5QkdMenhjU1l5Vk9FM2EyRkt1eUYxQTdhdVNCM2dXL21JcVlRVS85Q01RNTVyTThOZlBUbFZk" +
                "UDZnWHpDenlsRXd0cFl3ZW91azF0N21Yb0UzZ1BOcFExWm01SXhTVmM4VlJxejdvN1UwQkIrMkFqVk4vSzlVT3pqTzNnZnRK" +
                "YVdWekxZOTVCQzVmY0xRelluQm02aUxkd2dtZVZEd004c0tFdngwTFg0elA2SnRpK3hkbnFvaE1LZDRGaWVxb2ZndEZKSWhN" +
                "UFpSTFdJTXNZa1Y1bmlCbnpUaGZlM1RWTHo3eHQ4c1ZERHNkT3o0SUpZZWo1VXI5MHR1U3dJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGWURBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUlNvVURWTVEzaDJiWFhTWHZuekFDbHhyclA2" +
                "VEFmQmdOVkhTTUVHREFXZ0JRNFB5cnNQQk8rNFAreFpmY2Rmbk9sUE5tUWtEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFDVllReFkydDdLTkNsT3Z3cW01dUZzRnBGZ3k1cjBXYXdFbFdrTzhkTThCUjJualNVZGdBRFRLaE50K0tjU05SeGxY" +
                "NEkreVlIQVI5eW0vSEtHemN3cmRQUTFLNDhYMWIxQlJkOVpOMTdjSFdtQlNIQlp0dTBiZ0lzNUl5a2I5R1AzcEUvQVppVUs1" +
                "aXgwOHZsdjF2RDZNdnoyaFNMRkF3b3d3c0Z1RXVYOVpxOW53KzVHUTJvOHFZSGlYYlFxa3FxeEQrcVFXVFJzS1owL3FKNytN" +
                "enhtZFFLVHMxQzFManBKdDFGWHA1YTFicUt5TEVNQWNQYkNkZjhZTkp3ZVRUMjF0ZzBFTEFSNXRJZkhZZzBYMHc5RGZWU2hi" +
                "QkkxbWJ1Q1gzYUxlanZmU1JucnhGVUhmOFVHQkREN3hTbTY0WmRlZWpvaGdJVXJLcmJFbWhwMkxvaHo8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5TaS9POUROdCs0Z3B6Z2xLNDBiMDdab1BwK3BXQU9FeEJoN0FS" +
                "clZnYWNPQWl1M1RBMFN6NG5OWUxxY1RYQUVBbFBDZzAvalhFUWIySWdqM3MwbW92L1JkdFFqSmM2Z1Q5cW5NMitWZURBbXZa" +
                "UW1hT09PSHQxNi9UVEFrTmFHQVRJRXlGUmZ6WUU5MzFFYVhYU0lKNzNwTWlqUHlldGR2cFBXWXA2bHp2Q3N5ZDFBT2hRVnhV" +
                "cXRPblZrS0c5NlhXcGp4M2k3VENLdFVQN2RzWWR1akFwNG5TamVaRWorZUwxNTBQZkVHQzcyRXd1aS9SRTYvNHpycnFnUHkr" +
                "a2dxeVlVWVRTWUc1bFZMa3ZRYUNMcitOaWMybHVVN2VZRHN0ZHJ4TG9OZUhjelNoL2ZIOWVYLzl6Y2FKY1JqUSsyNWRtUDN3" +
                "b1M1TmhXUTV0eU5tcy9UUXc9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "ekNDQXVPZ0F3SUJBZ0lVTUhscjRwWWpYZ01qcUhON0RrNnJDaWEvaEtNd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUF4" +
                "WnNpTHRWTFBia2FtOXFUMkE2R3YwdmtJTXBtWFNhTEFWZU8xcENhMzB0WUljRTdLN1U0NVBqbU9UN0VUNTQvY2JaVmdOWXo3" +
                "Z3d6VllLRk0vWGloZHhFNXNBdmw5WU1Eakc2c2duZE9rczQ2VHk1NFZWU21WOXlzaHZWOTJzajJzYTFiUmZoNlBqREFMV3d4" +
                "cmszOHhXaFkwVkI4QnlodUR3Z2lZdEdMSnh4QU1WazR1cWhoUXlUYVVwOTRMOHBTWjhFa1lEWlNGeHdsZzlGUjRBRUlGVGhY" +
                "Y2NtWDVUdWZWV05QZnZJZlZ5N0RsS3FHQS9aSXIwbkNwQW5tSEdqNFlVSFU1SHJRYU41K3Z3QWRtOHZKdWN3UmNHYTd3ZzdP" +
                "c2NYZTdsZ2tHRmYyZEFMTkFYT0FsNnJlVmVkTFR1ekNFUWFwTWpGa0NjTzVOYUxoRzFrdlFJREFRQUJvNEdjTUlHWk1BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBTUJnTlZIUk1FQlRBREFRSC9NQjBHQTFVZERnUVdCQlJnVE52aWlId01sLzZQaTAwYkZ6ZnNi" +
                "c3RwdVRBZkJnTlZIU01FR0RBV2dCUTRQeXJzUEJPKzRQK3haZmNkZm5PbFBObVFrREFkQmdOVkhTVUVGakFVQmdnckJnRUZC" +
                "UWNEQkFZSUt3WUJCUVVIQXdJd0dnWURWUjBnQkJNd0VUQVBCZzByQmdFRUFZRzRTQW9CUndFQk1BMEdDU3FHU0liM0RRRUJE" +
                "UVVBQTRJQkFRQ1VKWXgvRFhWdUFCaS9GTmVqcE9ES2s4cTk4UFNUR1VPWXYzeG9RM1JlVVlGRXhrdXdlWTNzSHloOE0zZU1N" +
                "OXVQeEtNVDBCek5ZVlhRc3M4a0ZQQTArUUF0cEVaUWhTMFdPNkg1ajJFRFpEemRrc3lqd0doaEg0Y2czeFRlNVVISmtuMnpC" +
                "V0FaQ1lnQi9oZVNrVVFJS3VPQnZ5ZVJHbzNhRUVwUFhxQWhVRFc1OFVwOWg5b2k2cDUyeWVDSTROc1RTLytvUDgvOG1xcUpZ" +
                "TWVuZUZjTElwVDFlQ0lGY2k1S09kWStDMVFUQSt3dExTYXJTOW5hMnB4NWd6YkQ1Q3FkRVk4anRWUmZza3o0WTRDREdvQXZD" +
                "bmxTcGNIeEVFaXM5TUN6VDdENlpENTU3dmRndXB2ZUFwajNxOE1PWDY1VXdBTm9Iek9STlhveHNlS0FSdWNBPC93c3NlOkJp" +
                "bmFyeVNlY3VyaXR5VG9rZW4+PFNpZ25hdHVyZSB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC8wOS94bWxkc2lnIyI+" +
                "CjxTaWduZWRJbmZvPgogIDxDYW5vbmljYWxpemF0aW9uTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAw" +
                "MS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgPFNpZ25hdHVyZU1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIw" +
                "MDEvMDQveG1sZHNpZy1tb3JlI3JzYS1zaGEyNTYiLz4KICA8UmVmZXJlbmNlIFVSST0iI0JvZHktNzNlMTdkYjktMDViNi00" +
                "YjRkLThhMmMtOTg2YTYyYmNkZWZiIj4KICAgIDxUcmFuc2Zvcm1zPgogICAgICA8VHJhbnNmb3JtIEFsZ29yaXRobT0iaHR0" +
                "cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgICA8L1RyYW5zZm9ybXM+CiAgICA8RGlnZXN0TWV0" +
                "aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8wNC94bWxlbmMjc2hhMjU2Ii8+CiAgICA8RGlnZXN0VmFs" +
                "dWU+Wk1vTnVtNFBBdW1BWitoZkVqMUVjeE0xUEpMb2taejZFd002MnpHV1lpdz08L0RpZ2VzdFZhbHVlPgogIDwvUmVmZXJl" +
                "bmNlPgo8L1NpZ25lZEluZm8+CiAgICA8U2lnbmF0dXJlVmFsdWU+Q2ZLYkJ1VSszQW5waFhaRWFTcEdWSGZCT0owSWZOS2ZZ" +
                "ZE5pR3Q3bXR4MlUyRFllUHdLdnA1bHNLcU9Fbjg3TjE2eWJvYnU1Sk5PSW9oUkJmVlRBSjIyOEF4aUFFcTd6MkQ0UE5xMXlP" +
                "bFpxclVxZ21KYi9VbDNBdFJNdzFzcTBhK3Y2eWpYRWdOa2VRTW1TQW56QjFuYkdpTGZmMm1hNzd4US9oeFQraWVqUlZIbHI1" +
                "cmpaNVZyN0FYTnphZFZZNXNwdkRtZ1RaSml0YkM1TjIvc25MT3JvdTU1b05EMEZRcWgxdEUwOWtxRkFMdVo4T2dFSmw4dW1T" +
                "S3ZtNmMwVjlHcFZCWUhML3Fkb2JVY01CRlkxUDRVdzExM0NNTWZvUHROdDVVYTlVYTRQcW1TWXBXOVJTN0dCVTJnd2Erc0xu" +
                "THNTcUZRZkF1REMwN1NBSE9xaitnPT08L1NpZ25hdHVyZVZhbHVlPjxLZXlJbmZvPjx3c3NlOlNlY3VyaXR5VG9rZW5SZWZl" +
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
                "RENDQXZTZ0F3SUJBZ0lVSk92aXJDeDVvTEtDTGpkUFp4a2pDZlpXVFc4d0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFv" +
                "VjhHcWRnY0d2M2hQT1lFQklHeGxHai8wb2w1d3hZOVFsRmxMNWJ4RlArNXlYRVowenQ1ZDEvUHFCZzVRdUw2Sm9UcG15RDhP" +
                "VkcwcVZYd09QQnhiT3NudERVNHdPTEExK1o2eDh1YzQ0VHZMQnVhdVNXVE1vdVZTck5WRytlWDEweGQ4YVdibjBvejRTeVlM" +
                "RTcvcklGL3BNWTQvS3I4TmZGODVJazlQdWJrMzRFQ1N6OXFkZ3QwNnlkQVdsd1RHeHdNVEE0dWFVYVpzdFZTV0ZKOVI1bE9Y" +
                "VVpGL1lSd2dLdUgrNVBlY09yNzgxZVRickxNcHNobDRTSSs1aGt6VDRJQnp6UlVsUi9XTWloTWE1MDVFWjdvZlRLbGpQS1RB" +
                "cGpKOHRCdkUyd2IyZ0tINUhFbnEveGNmbHFySkpnSGtBRXVHaGJyRk1SaVp4RmhnYnhzMXdJREFRQUJvNEd0TUlHcU1BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUXp5eTE5SmRKdlhlcWttbU95OHpDVHpjck14" +
                "akFmQmdOVkhTTUVHREFXZ0JRNFB5cnNQQk8rNFAreFpmY2Rmbk9sUE5tUWtEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUJJR0NTc0dBUVFCaG8wZkFRRUIv" +
                "d1FDQlFBd0RRWUpLb1pJaHZjTkFRRU5CUUFEZ2dFQkFDYVc1dGRYV1JjVUlOcHZ6bUhSaEVFWlhtMC9VV1l2RzVyWnpNdEpS" +
                "NlpuYW5WMmkxR3VZbCs1SjIraEFlTnA5dlMxZzJySHowd2w3YVVVV3J2QURUemcvK3JIc3NyQmwzYzlFaEppNGVyc1lOQWxE" +
                "NGhvMjJKOHZhL0RjZkYxYko0OUFBbW9QdWZ3WnFPQnJ5NFNLbmZzTlFLWVdPQ1laOFF2ZndQelJnOFNCMXhwSVhBQTFGRDA3" +
                "Ym41M3BDNjVubjNBLy9iTWlRT3NFaVp6RnQ5Qi9pU09jTXFEV0h3Y0NEKzRQODR1U0lJV2VTVG1PVHFFMXo0MjFKclF1NUJQ" +
                "M1diak1Rd3JKQW5wT2NvdzAxUXdCYllxN3VkRXFFbTl1dWpqcXZUTkErQ3hHWHNRcENLQWdtbVVPNXlzNnQ4VHVrSTJLYjNL" +
                "cXdzbk5vOFZuZ2x5Wkk9PC93c3NlOkJpbmFyeVNlY3VyaXR5VG9rZW4+PFNpZ25hdHVyZSB4bWxucz0iaHR0cDovL3d3dy53" +
                "My5vcmcvMjAwMC8wOS94bWxkc2lnIyI+CjxTaWduZWRJbmZvPgogIDxDYW5vbmljYWxpemF0aW9uTWV0aG9kIEFsZ29yaXRo" +
                "bT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgPFNpZ25hdHVyZU1ldGhvZCBBbGdvcml0" +
                "aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZHNpZy1tb3JlI3JzYS1zaGEyNTYiLz4KICA8UmVmZXJlbmNlIFVS" +
                "ST0iI0JvZHktNzNlMTdkYjktMDViNi00YjRkLThhMmMtOTg2YTYyYmNkZWZiIj4KICAgIDxUcmFuc2Zvcm1zPgogICAgICA8" +
                "VHJhbnNmb3JtIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgICA8L1Ry" +
                "YW5zZm9ybXM+CiAgICA8RGlnZXN0TWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8wNC94bWxlbmMj" +
                "c2hhMjU2Ii8+CiAgICA8RGlnZXN0VmFsdWU+Wk1vTnVtNFBBdW1BWitoZkVqMUVjeE0xUEpMb2taejZFd002MnpHV1lpdz08" +
                "L0RpZ2VzdFZhbHVlPgogIDwvUmVmZXJlbmNlPgo8L1NpZ25lZEluZm8+CiAgICA8U2lnbmF0dXJlVmFsdWU+QW5IY0tVakdE" +
                "Sys0VlI4eEx2VU1GbTdCcDR3b0pkM0ZKaGFKc1ArUUxQR0lTcERhRkxQVVF0QmtBTFZTZVloUGhZWlZMNkxjQUpSTVNROU56" +
                "YS9ka3ptaEZEMUdyN2syRDU0bXhMcXc4bUlkalhOcnkxcHhxNlBSTGc0Kzk0THpFUjRYMitQUDhRN01MWkoxNGdmMXIzVHM4" +
                "V0hVU3NobFA1cUYvNEQ2QmhjaW82S2dSQzdKMENEQ3RLcTVZaUxpckpSd2NrUzNnYlQ4UEhmOHgzMm9VdmErRCtTTU44WXpo" +
                "Z3prOWlqK1BZeEJxTEpPa2llM0VGNzQxbnNsV3l5bnNrampUNC9Eai9nQ3owbG1tN2lhVE1OUzFFMTBUTGp6WWFqUWpkbGZT" +
                "bUNFNlkzNWo1cXpwWHViWUJPYk12ZFBUbDBBRGVaU2lYbHJodThUZ3VPVVpnPT08L1NpZ25hdHVyZVZhbHVlPjxLZXlJbmZv" +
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
                "RENDQWx5Z0F3SUJBZ0lVSm1FdkZZNERTRkd5NWQ1d00vOFUybmN0eDhjd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlHZk1BMEdDU3FHU0liM0RRRUJBUVVBQTRHTkFEQ0JpUUtCZ1FDM05aTTdv" +
                "ZXBvOGhEVDIrUE54NFZUS3RyaVhUYVFVaC9wbzJvUitZa0duMTVERE5JZWs3RkZkM1RaVm0rdHUrNjJiZUdzY0VWa1RNdlZk" +
                "OWVsbG0vOGtkbTlnRi9iRjM3YnFRV3JKMjRaYzh3Q25rUWpKY0NSMW5KYTJpc0ZGYTNHTmRwa0FzUkhFVll5S2ZSTW1TcFBp" +
                "QkNVWGp3S0hOTlVZS3pGenJoZ3ZRSURBUUFCbzRHWk1JR1dNQTRHQTFVZER3RUIvd1FFQXdJRjREQUpCZ05WSFJNRUFqQUFN" +
                "QjBHQTFVZERnUVdCQlNyMzR5NUFoTXJJcDhKNlV2UktvdFFYY2JEZlRBZkJnTlZIU01FR0RBV2dCUTRQeXJzUEJPKzRQK3ha" +
                "ZmNkZm5PbFBObVFrREFkQmdOVkhTVUVGakFVQmdnckJnRUZCUWNEQkFZSUt3WUJCUVVIQXdJd0dnWURWUjBnQkJNd0VUQVBC" +
                "ZzByQmdFRUFZRzRTQW9CUndFQk1BMEdDU3FHU0liM0RRRUJEUVVBQTRJQkFRQ0FLaGRsVk9UMHRTdkIyTnJMUVF4V24yWVdT" +
                "TFJvZHk1b3J6Mi9GSGR4bThTT1IrNEFSYm50dHArM0U2V3B5Nk10eHN4MURBQ0NIVTFyeVpINmdnM1pCRHc5MHRLbGtoUklj" +
                "Q1RRVFR3SjdudnFTRFlhZno3aGl3VTZPSmd4cUE3VnNqWmZSSzNvZ3VReDkwSzJqcnN0Qk9BbWIzZXRqUFFvVC85OGNlSGlk" +
                "dWdkby9va0IwUzRQemJTaVprMVByUDQwYWd3bnF2aFBiUTRxaEVwb3pORklPN3djaVYzRTUvaG0zaGFGMGc4SVBROUtLVFVO" +
                "SXVxUDRReGJROWhTZHQrMkJwdmJBZ2d2SW51eGNaMk9RYS9JVkl4K0ZlcFZ6SDJYb1RqcUhFVlhLUEIzZkdnY21adk1Vc0g5" +
                "dElodjVDSXJpcVF0cTcwWU40UnNCT2dkMWRqPC93c3NlOkJpbmFyeVNlY3VyaXR5VG9rZW4+PFNpZ25hdHVyZSB4bWxucz0i" +
                "aHR0cDovL3d3dy53My5vcmcvMjAwMC8wOS94bWxkc2lnIyI+CjxTaWduZWRJbmZvPgogIDxDYW5vbmljYWxpemF0aW9uTWV0" +
                "aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgPFNpZ25hdHVyZU1l" +
                "dGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZHNpZy1tb3JlI3JzYS1zaGEyNTYiLz4KICA8" +
                "UmVmZXJlbmNlIFVSST0iI0JvZHktNzNlMTdkYjktMDViNi00YjRkLThhMmMtOTg2YTYyYmNkZWZiIj4KICAgIDxUcmFuc2Zv" +
                "cm1zPgogICAgICA8VHJhbnNmb3JtIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4j" +
                "Ii8+CiAgICA8L1RyYW5zZm9ybXM+CiAgICA8RGlnZXN0TWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAw" +
                "MS8wNC94bWxlbmMjc2hhMjU2Ii8+CiAgICA8RGlnZXN0VmFsdWU+Wk1vTnVtNFBBdW1BWitoZkVqMUVjeE0xUEpMb2taejZF" +
                "d002MnpHV1lpdz08L0RpZ2VzdFZhbHVlPgogIDwvUmVmZXJlbmNlPgo8L1NpZ25lZEluZm8+CiAgICA8U2lnbmF0dXJlVmFs" +
                "dWU+Rk4xblFGbVVya2NsWTlOR0xDQXVmeFZwU3I2L216TVgrLzkvTk1NeXQ4MWFtUmdjWGpiU3gvWE1sOGp6VTZIK3RqelhK" +
                "WDdEQ1h2S2I1QkQwVGdjYUtoNk5TMWhRME5OWFd1ZWFwQTlIdHkyc2M1czNJWmlHbjltVTZNSmhkZHpvRG1NVGlRbEUrTHlF" +
                "UnNtNHBaYXJUaGUydTEwYjc4eFZXUzNxdlY4c2dnPTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlU" +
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
                "RENDQXVDZ0F3SUJBZ0lVQjJoRVp3UGZGNFRUVXRmNWFOcW10TndxL1ZBd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkyTVRJeE5qRTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFx" +
                "L3lXcmFMNUhzTHZLOGdLL0gyUVhTWGhYa0lEZXFKa1NrbnFPbEJPcVpmMEV1NEtVdW4yTU5XdHZJT1VqVzFkY0c2Y2JnUDUw" +
                "ZGdtTFlUNkhRZGlEbWN2b2YzV3pkK2RIengrWm43cnFjSFlyYjE4elVxUTFucUF2eHI2MHZYRlJzWlV5TFJnRXhtNm8rU3Jt" +
                "cUJEaStsNjNMRVMxeEE0OWcwMUQ3WkpuanpuMTN6d1pkSXJuUlNyMFh1VmtNajdaQzk5SG11a2xnVlBiV1VQWEdzaTdKN21B" +
                "WTV6NDFMVG54dGZQZVlvV21BbURzTzAzZlRERnhLcE9FdytYalE3RHUrdUQ1cjhPNjRZTkNwblZUaDAyNmZCaUhGczdRUk5j" +
                "aGpuc3RId3hnZ1RBZmh3aENaL1BiRFZ0MzhmQnZtMmpkZEZFbmhkMllCTHBYV1FCaDl2Z1FJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUlZXNWtGdG1sRG1YMnRqUE81TUl1amdPZXJM" +
                "REFmQmdOVkhTTUVHREFXZ0JRNFB5cnNQQk8rNFAreFpmY2Rmbk9sUE5tUWtEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFDU214dEZoLzNpWU1BUFdKUWdUYmY1b1F0OFcvL3NpMnY0Q3VUOWNXNG5IN0hLRG9zcFAxdTRJWUNYYXcvNnhDR09m" +
                "ZUN0WHVlMmxTaVJtZ016bzNVMUFIQnJHclQ1V212b01jSWdZbVRJTlE5a3g0ZUl6cm9vWDhDWmxPQmloUVdPOUFsYjRkZlZD" +
                "R0NVSUF0aTRGeWRZOUY2NE1teTFBYnNXeEsyeFEzOU1GMTN4eS9lZk5QMDI3SEFrVlVkKzFXZjR2RXpCVVJTWFJ4L0V4WlJY" +
                "b3kzMmRsWjBXcmJxQ3dZbjhJeGNHL1E3TGlUWWRld0lxTytPeHV4SktIb21CVEFBRS9UMVM2eERWTEZ4RHQ2OTR6MzBybmx5" +
                "SGoxWGhJK0tBaE5WOE9UQ21FZUJyUWJKVUtiUE9CUUV3V25FVlVPa1pqMkxZaHpBUmVlM3lBN1JtcEM8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5jeU1RWXBPc0FRNGJlZUtKUzlRdWZnSjE3NU9qSWZhbzBPSXBZ" +
                "eUpRRkhISUtZNFJZUXF1VDdtS0NGZEJ5cks3djA3K3pXWnVFQ0xIaHNSYTd1UGdXUk5MWkNWNnVaWGdhUHhJYzVSUVRCTE5o" +
                "V3RRd2NCVWxTSkgybGZYc24yeWE4VWtDT3E4Y0YzWVNnU01nUnhFd2t4ZXNQMDB1QVBRY0hsSCt5bnZsci9mdU5aMlRtenU4" +
                "Q0l2QjQzNGo4U2lVSUhQaUhGUisxcEpIaW5MQXpCNHVBNlgxY1pxQUVBVFB2WU9LbjBVeE9qL0VlQy9BOXExL2FwTTRXVDV6" +
                "VjlUL0gwM3dnR0IvUjdlK0tRSXBkeWlvWkJQUTl2dks1dDc5dElLdHNmMCtreUpxY3BHeG1INVpha0NhVzJwUHZKL2pvVWJ4" +
                "MVFpZEw2SExGSTM1RWRGclE9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "RENDQXVDZ0F3SUJBZ0lVZXBpcmNPbWR0MnhRUE9ZYjB1ZXI5MmRlYkZvd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1USXhOakUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUF4" +
                "ay9icXp6V29VVXk5QXdoampscmpDODNrUEwvV2dYb1RuRDJoR0lOWExlRVNvSlo5bUxRTEJWSDB3S1IwV3FQOHB1WXRrd2pp" +
                "Z1Iwc21NMEVxbEVHNldub0diMGhvNWE1ZWJOL2d4MW0zL1V5VlgySDVzQ2Y0ZVZtOFFRS05JV1M2NHcreGhBVXlKYlVZTW5Z" +
                "bFBycEV3bXcwa3UrRlVJTWdIa3I3eDh5QmpkOXRYVldNTEU5cEZLLzkySmdSWTJ2OHJSWWV6RnpibnJHV0ZvMUJlbHA1b2Jj" +
                "RWI2MkVLTVpMTVNKYUgzY3FuMHprVVR2QWl6ajYyMXYzQ3NCUFZlZmJxYmxpZkVrb3dGL3VkbCttUjExbTgzbUtIY0ZFTHlo" +
                "OWRUU2ZYWWtOUWZMWXBxb1gwcXB5WXU0d1krcVNBYkk4c2l5OVVMcjNReEJwWVFnWFgxc1FJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUmpHOE1yNzJCNzJLeHRrU3NnOHNxZWFXaXRJ" +
                "akFmQmdOVkhTTUVHREFXZ0JRNFB5cnNQQk8rNFAreFpmY2Rmbk9sUE5tUWtEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFBbU1rVzBJMUJNV2IyVnhockxzbHdwRTZjSEE4Tk5uR2QxK09CN01kK0ZZZ2U0eFRqcW5Vd0tPMUJBK1FIYVRZbjlK" +
                "WlROZ3lTZDhUOU8yQzllWG85VmhMSXdKcTcrSmx5eDhENjZ2REs1NmFsSjNVeC8xMjdpcXFuZGJ4ZnU0TXJhMnNhd1lBaXJU" +
                "Rmt3dDgzZm81eUJDVWxQTGlLRWw5dTREcGI1eXlpdXQ1R2gyNmh6a3NIbkUwU3k5cXZxOWFJRUE1Zk5KUDd1bWxTekJmdTBk" +
                "dHVMQ1RLSDN5SVA4SlhUWXNxU3Q2dytsUVpOMlpGRnBGK0Z0Ymc2MGI5REhDMXpqamVtYjNRaURwb0tMVklzNDZTT3RvS2pv" +
                "SEkzYVJZVHE5WGRFR20vWEVHSG5WNE9mbTlhK08zU2ZxdnlWZWtocWpyWUI5YittNHBsRUlkazNIZW88L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5wOFJ3SUZ4T0szeWVSYUE3T1dEUWkxQ2tsMTBFSVVYbXltWmpk" +
                "WEVrKzNqSjVKSjJPckxwTHJPVDZUWGJ2bWtiSXdMRUphLysrQWYvdC9jY2l4ZDk5TzRrcWs5VytMcnJDd2NrcGN1SVhTRU5Q" +
                "ei8ySGtGekJMdUl3U2NMb2w2Z1BHeWJ4SFBDRFJtR2dWOHp4NmJQdDN5NWg3V0d5RGFlWDFaZmsvUGRVV3FoVUpmNy9UMnFw" +
                "aUVWZnRRUlN3NGE2YWl3NjYzNDNCbzZkMjNvTlFQQk95WlJtakdIR0RndjcyenA2ZEdLVGczUzVYTGVYY29RdHJSalhjd0hl" +
                "OEwyNHRxT2JpMy9Ud3pPS3YwTUJibW5tSG5rNVBCeXZSaGRwcXNyMU84cldPZUtMMjBkWUprbWxLaXY4eGxtanhpbWZBdW5Y" +
                "SDZPR1NQVnp6QVY5NWJjS2c9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "RENDQXVDZ0F3SUJBZ0lVTkZpakIzblFUWlI3eTFrb1Z6dW51NFRnTkpVd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkyTVRJeE5qRTBNVGd3T0Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFu" +
                "NkxFOG9uYjlaZjRKZ2dHdU1qSE1RbWFKV2xZS0Q1WlZFbVZCLy9VMnZKL055NFhFU1FGVmpnbWMxTHpyZG9oUUtKd2VqWFFz" +
                "OFRMbUxGYmh5K0VCWkNudWZvZndjQnVPUWUxTjRCTDVncjNtQWl4TkErRlVRM3pVT0FVQTN2aUFlK29iNkpid3VISDkvSmNy" +
                "Z0xsQm5zVmtOWi8yVytOSDF1NTd6b3hNZ1V1ZzI3eHc1WDR3R3V6aWRyUkpNM21iTVdGM2tvM3NrbFZpbXFlUXhsSVdPY3pJ" +
                "UGdsSnYxbmNndVJZbUkweTNqT09Uc3Y2c1lNT1FxeFA4cTc2UjhUb2ZZRjNON2pDenhpT1RyYklDT1RCZGhtMllkM2d0MWx6" +
                "eW9TN0s2ZlRCcHFoRDlVWmxWYThqT05RWFZtWDJObTlleVZOc1NQV1duYmF4Qi9lcE0rZlFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUUF5YWdETDIwd0JKTk83ekJ3WDkzWXdIMVov" +
                "VEFmQmdOVkhTTUVHREFXZ0JRNFB5cnNQQk8rNFAreFpmY2Rmbk9sUE5tUWtEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFCS2dRcFl5ZDlENGhyNVd0Um44U0xlYmpzL2Z5N2YzRmdXV3BSeGt2MG13WklvODBGRWZYbGtYdzlZUEF3eEdwY2xv" +
                "VlloclBTdDBML0d6NS9PYmJHejVOaVBIT1B5WjFYcU05Ujlld2c5Z1J4UFZBT3ZPd1NUeXBKeVA1ZmF4bndkVjhydEo4YXI0" +
                "OGdubGJGczVyY0pNR3YzY2htS3NxM2VzUzVZZUFYai83Q04vdHlxOEZsanZKRDU0RUQxQ0plWTJQQzJpZHd5MzB1SmFzdHNG" +
                "RGxVMkdkclF2SzlxTFdaMS8ydVlGMGs2RENtR0ZiZGVMZkFLaXZXSGNENWtxdEtuTDFoZldVMmI0OTVWV25OaUs1UFl2TVMx" +
                "MnR5aGhVVWwvU3BLR21uTTdXY1d4SGJYMnkxNVhtR3h0V2hseG1FeFpjbzNvaHJsRExXQzBuWE1vWjc8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5JV043NzVaeStRcndPVzdRdlJicGwzb2h6UEJaeXFMUldHSVM2" +
                "N0tRYmJYaTdUWktBeGZHWWlWR2xGRnRIeUZQeUdEKzAvcmRBN2dlMFFLNEhicWtTQkNWOHIzV29kU2Y5UnZYS3RXNWp3Q0VX" +
                "YWxlQit4eXR3aG9ndjRydVRPbTBuWmFZV295M3dXaytXeHdRMzI5SGhDc01pV3cyQTJsSzhqdUNOckM3OWNvNUkyejN3WjRV" +
                "eHQ3cXFFSERRQnJCSm1yR01wSFp1S2ZPR01CV0dmRzh4bWFhNCtRbENUZ2hJZlB6bWY3M2Z2dFZ0Q2ZhemhVZlo0VWRxaGdZ" +
                "U0N5NlNveDZLV29HUFRUakVPbW9nSHcvK1d2UmJLSCtQSElwdnpuRWRJM3BmZkxEYWRJcUdxeVJBUjVhdExmUGJoVnRZWWxX" +
                "TXVDSnhFUHU1ZlVRbzdrSEE9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "RENDQXVDZ0F3SUJBZ0lVZnZDWHdheFBXWVJjd01YVlJ5THQ4cnFvQmhFd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1USXhOakUwTVRneE1Gb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFs" +
                "eFl1UGpseGFxSjNUdkhSYndIcmdWcW0yMXNFdTRSd25VbEg5ZVpWdEJFSUtpQ3NBL2huYndmcDNKZ0JCQkU5VFRVWXp4S3Yx" +
                "MnplNEpoa0ROTkxPQUxsaTFxZjM0d25WaENzTWFWTysvV2lZeVlCTGllZ0FhT0V2SVB1ZzlzNGU2NldIdXYrcEpTbEorRmxE" +
                "bHBRWTRWV1JXcE45Q1pKc2Y5UFhqUlYvSkxYU1BXaGFWRk04cVM3T1V3Wm5qd2tCU1lKdVBHU2lJUitPdmRUMkE4Zld3Q3hD" +
                "QlZWa0lYOHp4Z0h6SmczMU12djVaYnVHUDgxY0tlYnJucVA3RUtBSUdBZnFLQWRURnhTUGNiT1hPcGRVS1JPQWR3aW1JQm9y" +
                "di9YcHVVaU5UVWltOUhRbENrMlZ5RHNKMlplSHRmczRseE5FZzRoRzMxdnBvWGlLWDRQendJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUy8rWXA4dGxYSEJrUzFRSk1Xd0U1M0pjWnlS" +
                "VEFmQmdOVkhTTUVHREFXZ0JRNFB5cnNQQk8rNFAreFpmY2Rmbk9sUE5tUWtEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFDQzVpaW9NNy9iRUlxTnFRSUJ1QWc1aHNtQmd2NlIweFlMN1ltaGRwVVdGdjd0bElUK1p5MjhYMUpVdHJzdHpDVGpI" +
                "KzhnTFNTdHZKS1lETlF1VXdKZFVxMUNLWmJQc0FBLzYrUWR4QU50ODlnTnFRRWtDd3J6UzNNeDhvcldZZVc3OEJjeklsUXd1" +
                "V2Z2ajdWMlFJaUpwaEE4dlAvNHFuaHF0WTEyUVJpTk1ybGFNMUMzdEhjRWpVakdwS1g2L2JwVkZ0d0hCdUdRVVZPVkVwR0xv" +
                "dERKdmI0OE41VXJvVHVUNnFtU0llQ3pCMTA2NEs5MVRMZFpjQ28wZ1RsZGxCNGdPdUdYZE5UME9Sb0lvbWhmMDJxY0RIdjNx" +
                "aEZLc1VWeTdPZytOMGhVVVJXRVNIUDIyMmhxL21Sd1dRWmNvMEVJMHNLR0IyUGRQQjk1NEs2djlmZmM8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5jT0JrSExoUGpkR2JhNUo0ZzByQVQ0NTFtc25sL2prcUZHMC90" +
                "bWJadE5EUlBnbGhMOWlVN3NqaFVodWdPcVlPUDdKWitGcjJSTzY0RWhOS3JXWGxsdk1WUldRZFMyQ3FUL3piSFlGQ2UzcWVz" +
                "eEowZU12aHdCQ1R2ZzJjZXZtejE1QVkvRkJnVTUzSHp0d1hkcmdseG5Ud253QVk5MS9zZWhNYkhjZk5lQVZuRmpvZDFYNnVU" +
                "VXdiNU1VNkoxMktmcmU2NXdXUFFDQURaU3libVNtMzZHUFZvVDNQT3RVaXZzc0RUTmIrWTNCVFhyZm9aeW9kYjREM1JVOXZq" +
                "MlpPblhKYVRZeHFDZDRIRGd4cEUvR2pxYjRzdnl6TmlpcDVLR2Q2dWpwQ0ZDMG9YamtrWWpGVi9WWVV3eWtIZ2Y4QkozeUxT" +
                "bTVaYUthYWJwZVdOVkx1MlE9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "akNDQXhhZ0F3SUJBZ0lVSmJ4TUZpU3hxTndTU2FXaklreHRnaU41RHNrd0RRWUpLb1pJaHZjTkFRRU5CUUF3Z1lJeEt6QXBC" +
                "Z05WQkFNTUlrNUZUMU5VVWtVZ0xTQndiR0Y1WjNKdmRXNWtJSEJ5YjNOMGNtVmthU0JGUlZReEN6QUpCZ05WQkFZVEFrTmFN" +
                "UzB3S3dZRFZRUUtEQ1JIWlc1bGNzT2hiRzdEclNCbWFXNWhic1NOYnNPdElNV1paV1JwZEdWc2MzUjJ3NjB4RnpBVkJnTlZC" +
                "R0VNRGs1VVVrTmFMVGN5TURnd01EUXpNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUE0" +
                "T2ZMcG8zbzcrMWNLZEJIZXJRSlRJQStPZjVXckYrVmh0ZjRwamN1R3ppSWxXdFYxTzQ2cDF6Q3R4cDNVcG1NVFdUaXFpeWkx" +
                "czNGR0o2Z1o1Sjc5SEF1TE9leFhhSi95Umw0T3E3WkdTRmxIeHc2SGtoSVNicFpUMHFKQktTM2EyK0JPVjBaT1JCdmFmU0ta" +
                "TWl0ZFhMcHdHV3VuTDR5WGZZTHJsNW1GZEs2dUY3MTNBa0dUQUxuR1lGNngyK1J4dGF5UHFFOE44ZmlrL1ZaQnJzZytBN0Ez" +
                "ckE5ekZOTDhqbDhaS1FZTVpGZW5oVUYxeEd2djR3dEZ6SVJaVm1tcVI4OFNKNFI1eDFTUExHWUM0SWdlSUNFaFlSOUVVWXRy" +
                "T3BSQ0dPUUZEaDdJdkdiM0J3akpCM1k3R1JVYnVKdG81YVNWRWhUTGlBbTRvaFdzWCszSXdJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUVYwS3Axck5jakNrUTFISWR0aTBIbzBzMC9B" +
                "akFmQmdOVkhTTUVHREFXZ0JRVjBLcDFyTmNqQ2tRMUhJZHRpMEhvMHMwL0FqQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFCR1hjbkx3NkRqbDh0YUpuVDRZYi82TW02Y2NPYjNEYnR0UHcwRjRvMXVvZEZIZkx6V08yTFY4ZzhFR0dsQWg0R2w3" +
                "UTVEQU9nQ0wvaE45ZU54amdZUW5jbXMxOEFUcHdPdHVxUVMrWldFczJQNkxrcUhaaG1Xb0IraW1sVThJUGlDdGN0RkpXc29n" +
                "NjJjaENUd01Dc0ZSUHcvQ0pLOXkvVVNIS1NnNHJZUi82V0lENlozMGxwN042aEliMFdTdGhYNHZQdnlRN2lrdWYzb2NWUkdk" +
                "T2h6Yi8vVnlxY1lVNDZkTll2c1pITUdoMFhkS2hxbHpFTlhIbitxODFOK0szMkZ2bmNYdlU2bVRHcU1yNVpTYXdCLzVCRkJv" +
                "eVBoRGxGMEZUT0lsVVIyMmc4MHZGOC85dG5xd1NYK0Q1RGdMY0xyenlXeUJYK3BLcVN3NCtwdFFKSHM8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5uY1pkYzlPL0s2bTRldXVQU2dXemxtSVZLd2thTk9FcVdQL3l4" +
                "bDYzVGxoVGFrbVRjbHVNcTNQYkc5TGgxQXF1ckJPTS9KbU81MkZOSFcwNXk4cVBoVTlISXRZdmYwVkF6V2hvMXBZRnc1ZTNQ" +
                "THpCQkFqWDZGKzA1dUlmVGRhbW1zR3FlNFQ4VHV2OSsxTGRnQk15bkZqVy9tMUxCc1JsUE9DajZVMWFicGpSTE9vVXV5S1lj" +
                "TG94bzlOcGNDQlZCc2VoRjVJRnhJKzF1cmVrc0ZrNktTVWdBQmJVWE4ydGI1YllEZ0haMVNrU1R1Q2hiR0ttNTF4RXVtTTNT" +
                "YnRmakZiODdHNkltbjJNdVZpSVc5VDd4dEtrd1IyR2JXMC9rWkpYRGt2ajliVmQzdkNXZ0lBbll3cjgzSDA0RVZPU0huZkdN" +
                "VnRCRFRVV0tROXdQeWZQRHc9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "RENDQXVDZ0F3SUJBZ0lVUUZqVDBhRVNEYXc1eFVWZTVIMEtLekNjYWdVd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFq" +
                "aFJEb2JJT3d6K3N0TEx6UzY0OE14MjJpTkFCMEhYaDUyTklncFZhbGdIRlVRWXVmNDdtVmhNZWd5TkplYndoV25LR08vS0x4" +
                "RW14RGs3Z1hRQ05ZZHVGRHFPd0FETGZnRkNSNVUyZlV0K0RCaWo4eDlOdkxEamtONU56TXJEbWRJNTdGS0NEbWVuRmREckdl" +
                "bndhMXdrMVVqbzB2UXN0WFliVURHamhKOVVrdUsrdGZ1RVBVVDI1VVlJWS9SNm1SbG0rUlEvdUpjb0R1U0Q0MGUrYmEwWGhW" +
                "ZjdzcHgwTnlLb2t3WGwvUnB1a2Z3d2M1QkppK1k5NWhkL1pwbVFLUzZLKy8vUy82WWRCR1A0YXI5M0VaMEhzUHdIUktGamcy" +
                "TGRKMEhYS3Iwcjd1TDEzVTFNRUtNUHRaRUVqVFN5TGkxbGpFYXJzQS83WjZubklYTW9DdXdJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUmdSVmNYM1MxY1IvSmlvQkY1S3luUTFOV0Vs" +
                "VEFmQmdOVkhTTUVHREFXZ0JRNFB5cnNQQk8rNFAreFpmY2Rmbk9sUE5tUWtEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFCeW1kcE44amNGbkMyT2N1a0RnMEJzandtRm5iSWVRbDNkNTg2eFo0WVpteE82NnN0aTdBZ3MzVitpeUlLcUd5Vnp6" +
                "dG81RUpNa3BvZzMrWlFMS1NEdmQrRzduQ3djUVAyT2pKU2hSTGk2c2VsT05RcUYwZXQ4d1hLRy85YVYvemZKV05Ba2Q5MEtK" +
                "cytyTHcybWZiSUVLNDM4VmVMeHJJQzBydm1NVXdlZTlUUWRFdkQ2bUlHOU5ZenVKNkxhWkJadlBXYkZ1a29yajhiOGp4VTI5" +
                "d1IwQVJETGxjdnhjYXdMYlVnNW96Z0VzL0V6NHNFZ0t4L2tJZmdKRE43L1ZvWjlXWUVCakNKQnVlYmlCZDRYZFRFd3RndTRk" +
                "NUFWdk85Uk5nSVVrRHdEbXZnTlV0OGpZTWdsWkF3M08vencvMUFUMC9Uck5wOXAzTW9BZ3FreXVxTkQ8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5WbnN0R3RaeXhFMEV1WHF4eFdvWTlDVmVsd0JXK1dmMWozUTZp" +
                "eEV2OVJqOCtEdFdmZjJhS0d1QWxZTVZ1WU41bSs4a013WDh5ZkRrQlduSExyK1FZQUtZa0IvQkQ0Nmp4VGtOVTIvQlJwQTJu" +
                "akkrMzlYcXRqRW93dEZaamt5RzcwM2g0TEJEN0VHYVc3WUFvUkFpYzhTS1lHQVhsRmdVQWdsKzBtRkovSE1rbjk5TitIOGl3" +
                "TUZmeDh5bCtPY082OXdURHNWS0xMc0tqOEF1Q2ZyYU1HeitTWGVxajhVZGlneDdyVWNWUnhlS2ptQy95c1BHR1hEOTh6a1Qx" +
                "SUNVemdBUWtnUU5GeHZyRXBlRVFNOHNJbGN3Ny9jMVFHRXZqcXhtR0d6M2hyL3pobjQvbGp3bTJUMWJXd3ZTdy9GYmNneWY5" +
                "dFJQQ3FpYmxidnR4WFZXNlE9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "VENDQXRtZ0F3SUJBZ0lVV3NqZWhNWXFwTEI5TnEwelpQakxmZkdTekxJd0RRWUpLb1pJaHZjTkFRRU5CUUF3UmpFVk1CTUdB" +
                "MVVFQXd3TVZFVlRWQ0JqYVhwcElFTkJNUXN3Q1FZRFZRUUdFd0pEV2pFZ01CNEdBMVVFQ2d3WFUxbE9WRVZVU1VOTFdTRGln" +
                "Sk1nYW1WdUlIUmxjM1F3SGhjTk1qWXdOakE0TVRReE9EQTVXaGNOTWpjd05qQTRNVFF4T0RBNVdqQ0JnakVyTUNrR0ExVUVB" +
                "d3dpVGtWUFUxUlNSU0F0SUhCc1lYbG5jbTkxYm1RZ2NISnZjM1J5WldScElFVkZWREVMTUFrR0ExVUVCaE1DUTFveExUQXJC" +
                "Z05WQkFvTUpFZGxibVZ5dzZGc2JzT3RJR1pwYm1GdXhJMXV3NjBneFpsbFpHbDBaV3h6ZEhiRHJURVhNQlVHQTFVRVlRd09U" +
                "bFJTUTFvdE56SXdPREF3TkRNd2dnRWlNQTBHQ1NxR1NJYjNEUUVCQVFVQUE0SUJEd0F3Z2dFS0FvSUJBUUM5ekZMQlZkNXFE" +
                "alpielIyK3RqdjFVVUVjZ0dvYTZCYlVneHN3c1ExT1kwdHVUQU1rYnRMV3VDYndDcjhZUG9Xc05mWWMwa3k1anhYdUtNRGRi" +
                "NGVWTGNGbXA0eHYyTVVNZHNsdGFMVXlUMUVrdkpXVnVhdEkrM3lkbDI3VTlWTWc5TmhybURIQmx1ZjVDWFl6TGRhdkFCUmVp" +
                "bkZ6SFpOZDZFaHQzdXUyRTdIT2lVNTNZYjNYVklxdVg5S0EvNzZibGdodk1PMWVVR2pIUnJmZnBCUko3SkRoRjhaVEl4Y3Vl" +
                "dm9HVTlmV0I0eE5LazJXYVowUlM1Qk90WjYxbjVnUW5CSDVZNDA0T2FQOStaYlVDSEpYdlI4ZUdodTUrSnhKMVkzcWlUOGFx" +
                "TnJBN1pyWEJKZXJEaW9mcStjcXJvUjdHdklPSXFjZldGZVNwUGpMUENCZEFnTUJBQUdqZ1prd2daWXdEZ1lEVlIwUEFRSC9C" +
                "QVFEQWdYZ01Ba0dBMVVkRXdRQ01BQXdIUVlEVlIwT0JCWUVGRkRESjB5SllURFdkcXNEZlpvekx3VFV4L3Y5TUI4R0ExVWRJ" +
                "d1FZTUJhQUZGOFRBK09EVEgyaXd3em00b3kvZFNWNmI2RjZNQjBHQTFVZEpRUVdNQlFHQ0NzR0FRVUZCd01FQmdnckJnRUZC" +
                "UWNEQWpBYUJnTlZIU0FFRXpBUk1BOEdEU3NHQVFRQmdiaElDZ0ZIQVFFd0RRWUpLb1pJaHZjTkFRRU5CUUFEZ2dFQkFBYXBu" +
                "aW03WlFDZGNyMjl2TWpXWUJVQWd1Qlc4MUx3bWJVK3VkbDVUcmlMdklaL3hrVldoMXNxeUw4MlVieDN2OU44TDNET1hlTDNv" +
                "RGZCREdTTTgwMmpCeXQ5UGQybVRKV2dKSXVxUWRYdHlqQmNiTG9wN3NVZFc0Y25ENi9yTHlsQ05UbmNZZnpGaFZGSURITDdZ" +
                "RysyVjlYK3lZMXVNVDZpMnZ1MnpBSUJ2RURKREdDOU80QU11SVlyc3Y5dVF4TUc1bHVLSGo0dVF0ZUh6OTFQK3JOVmFXNFdi" +
                "SUh2YmJ4STVKSCsrL3VUNHozWUo5djRZSTI0RzFkbnlsUlBvd1plQlJCRGJ5V3VialhWMVpTTy9JcFNjRzBxdGl3NjVtd3Za" +
                "NDZITjdTcHBFQUFCU0I3MnJQVnhaeFlIcFhSOW4rQzRZRno3R0JwR1hRRyt6T1AvZDg9PC93c3NlOkJpbmFyeVNlY3VyaXR5" +
                "VG9rZW4+PFNpZ25hdHVyZSB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC8wOS94bWxkc2lnIyI+CjxTaWduZWRJbmZv" +
                "PgogIDxDYW5vbmljYWxpemF0aW9uTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhj" +
                "LWMxNG4jIi8+CiAgPFNpZ25hdHVyZU1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZHNp" +
                "Zy1tb3JlI3JzYS1zaGEyNTYiLz4KICA8UmVmZXJlbmNlIFVSST0iI0JvZHktNzNlMTdkYjktMDViNi00YjRkLThhMmMtOTg2" +
                "YTYyYmNkZWZiIj4KICAgIDxUcmFuc2Zvcm1zPgogICAgICA8VHJhbnNmb3JtIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5v" +
                "cmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgICA8L1RyYW5zZm9ybXM+CiAgICA8RGlnZXN0TWV0aG9kIEFsZ29yaXRo" +
                "bT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8wNC94bWxlbmMjc2hhMjU2Ii8+CiAgICA8RGlnZXN0VmFsdWU+Wk1vTnVtNFBB" +
                "dW1BWitoZkVqMUVjeE0xUEpMb2taejZFd002MnpHV1lpdz08L0RpZ2VzdFZhbHVlPgogIDwvUmVmZXJlbmNlPgo8L1NpZ25l" +
                "ZEluZm8+CiAgICA8U2lnbmF0dXJlVmFsdWU+QUdHL2p5ckxHKzc2czlzaE9LVitwajlXSWpBYlJlcG1kbW9qOVYveDgwOTVB" +
                "eWE3YmVjWjdSVUpLbEMrV3B1M0VMTlZTNlpjR21obmpLRDVUT0xNT1AvT0FMQVFCMEdORWtDQlI5Q3ZjY0N6cHh0ZXpXRk1R" +
                "WWJla0JrRi92dUtrWS9KREg2b3FST2JhMXlPUWZ6QWIrRGxZYUJOUk5GVmlIbUZOalpOeFN0MHNSMFpGajg2Wk5Gang4aEND" +
                "OGd1blY4TUZTUmowRGpqdmZVUHdqZS93QTZIMHFBMEtFaFE2eDV2TG0zc3N1TGcwckRtSFhwZjBzeFFPeTdPYUFndHg3M0E5" +
                "ODN5Qk1JajhlaGlldkFmRVJUcjg0Rk9nMmdBaWtGUjlIZ0FOSFYvWVRQbXEyZzFJYm9EUEc4TmxhTURNMzEvekZEOW5aTFY4" +
                "blR6Y05LMlBnPT08L1NpZ25hdHVyZVZhbHVlPjxLZXlJbmZvPjx3c3NlOlNlY3VyaXR5VG9rZW5SZWZlcmVuY2UgeG1sbnM9" +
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
                "ekNDQXR1Z0F3SUJBZ0lVUnVZQ1ZIY1hxbHJjam5WaEdZOGJPUFAzWkRFd0RRWUpLb1pJaHZjTkFRRU5CUUF3U0RFWE1CVUdB" +
                "MVVFQXd3T1ZFVlRWQ0JEUVNCd2NtOXpiR0V4Q3pBSkJnTlZCQVlUQWtOYU1TQXdIZ1lEVlFRS0RCZFRXVTVVUlZSSlEwdFpJ" +
                "T0tBa3lCcVpXNGdkR1Z6ZERBZUZ3MHlOakEyTURneE5ERTRNRGxhRncweU56QTJNRGd4TkRFNE1EbGFNSUdDTVNzd0tRWURW" +
                "UVFERENKT1JVOVRWRkpGSUMwZ2NHeGhlV2R5YjNWdVpDQndjbTl6ZEhKbFpHa2dSVVZVTVFzd0NRWURWUVFHRXdKRFdqRXRN" +
                "Q3NHQTFVRUNnd2tSMlZ1WlhMRG9XeHV3NjBnWm1sdVlXN0VqVzdEclNERm1XVmthWFJsYkhOMGRzT3RNUmN3RlFZRFZRUmhE" +
                "QTVPVkZKRFdpMDNNakE0TURBME16Q0NBU0l3RFFZSktvWklodmNOQVFFQkJRQURnZ0VQQURDQ0FRb0NnZ0VCQU1hV0tIRDBy" +
                "Y05BbmFWVzg0WGVIdjIrQWpJQjRxTHJYQ25BNkdiNHdjcitRS01qQ1Zwa0N4b2dQamJhaXNpMGlOUXBTdzJ5M3dIcXhBNUhF" +
                "UkdpTVRZKzdtVkFaN011aGxEbWQvYkpRa2J2U2tFNGJQMjFPZ1lpUUNER1N2OURMaDEwNWx0Mk5MTEpVaUlwMENRVjB3N09p" +
                "OVdlMkhqWm4zdVBuOGlFQ2ZYR2V5TDhZNXp4T3FaeDlCNEdrRDlFdlFJWXFxUG9RUGI1aWhTaEpaSUJUdW5adG1PVmRKQW1q" +
                "QnhzMkdPU0EyRWc0M29kZWNIV2oxS2c2V1NrN3NhNW9UQ3d4bzAwVFhuR1NtUHBmQ00yQTVnSFFRRzZtWThlVUY0VmUwa2hw" +
                "bE1URDVGcEFsa2Z5SUZsSnlIYjZ0Sy9MOFdJTVA5STdjOFFVa1VkY3RnMllpOENBd0VBQWFPQm1UQ0JsakFPQmdOVkhROEJB" +
                "ZjhFQkFNQ0JlQXdDUVlEVlIwVEJBSXdBREFkQmdOVkhRNEVGZ1FVdHl2UHVwT1d5aUx1TEJ4KzJQNGJraEZYbHhvd0h3WURW" +
                "UjBqQkJnd0ZvQVUzdFVLT0FRNGtJcjdhOHpKTXV0UWlWOTFDaEl3SFFZRFZSMGxCQll3RkFZSUt3WUJCUVVIQXdRR0NDc0dB" +
                "UVVGQndNQ01Cb0dBMVVkSUFRVE1CRXdEd1lOS3dZQkJBR0J1RWdLQVVjQkFUQU5CZ2txaGtpRzl3MEJBUTBGQUFPQ0FRRUF4" +
                "cmRod2VidEdrTHBTTHR6U1FKMk04dUVUSEJXTGdPb05vVGdtb2VVSVJaREJuS2hQY3l3RkxpVlJXcmlVTXR4Z0hlRTB1TU42" +
                "UGUrelFHZ2RyVURJQ3JYQmRtOWs1eWdVMTRFeVlTVi9ocEd6UU0zNkZVNTY4OWFzTzJ1cTdYYzJ6V0VaUnZoZTRZVGRUaEtq" +
                "dENubHVRYmtiT1c0czlxcGZEcFgvRmVDaEVQbVhwdHdLcTVGMWh5emMrWWdjOVZGNG9IZEs5NUVjTE0vc2Y5Z3FOemRWNFMy" +
                "MDg5SG1hOXFveUp5V3BZUWVEK0M2em92VDNKNFZvdWRqbHU3UHFraERnNEcrV0IxbXVWdTdHK0VLbmJESGo1S3V0OUpGQTE4" +
                "M2cyaWpuYmI4VmlmZUF0ZFU2K2xaVTJRVEtGSHFuRzdhbXdFallHSFgyYkJvemNaeUh1aGc9PTwvd3NzZTpCaW5hcnlTZWN1" +
                "cml0eVRva2VuPjxTaWduYXR1cmUgeG1sbnM9Imh0dHA6Ly93d3cudzMub3JnLzIwMDAvMDkveG1sZHNpZyMiPgo8U2lnbmVk" +
                "SW5mbz4KICA8Q2Fub25pY2FsaXphdGlvbk1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1s" +
                "LWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1cmVNZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3ht" +
                "bGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+CiAgPFJlZmVyZW5jZSBVUkk9IiNCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJj" +
                "LTk4NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAgICAgPFRyYW5zZm9ybSBBbGdvcml0aG09Imh0dHA6Ly93d3cu" +
                "dzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAgPC9UcmFuc2Zvcm1zPgogICAgPERpZ2VzdE1ldGhvZCBBbGdv" +
                "cml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZW5jI3NoYTI1NiIvPgogICAgPERpZ2VzdFZhbHVlPlpNb051" +
                "bTRQQXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZaXc9PC9EaWdlc3RWYWx1ZT4KICA8L1JlZmVyZW5jZT4KPC9T" +
                "aWduZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPmRxYlJkUVlQM0RHSUx0R3M3bGhScVQ5STArcjlDNGVLT1BzY2QxNkpk" +
                "ajRPTzhybGVtU0NoU0pkNFlpWmlac1pQcEMxYTMyakRNZjdWMGhxaTFKT0VjenZ2QzdJdjdpTVlYOXNNOFhVL0lmdXBiMlFH" +
                "LzhoZ3VUb09KbE55aGV5MXVERGZTV1AvNVBtZzNIOU45cTd5K0gzWm04Uk9PWTFrZjdhbU1OWkZyRFlXU2FsTGxWVDRHZWtY" +
                "Wk50cUh2NE9QMy9xWU5iTkF4SjhuOGlzREZaRWJnNE1GOGFYYnRSTDJwWXNBaHVaam1RODlobElFNXE2NWZCNldEWjNlaXRx" +
                "NG5PME51dDFxRC9zanhOVjZwdEJqcUlYNmNmVmMwZk10TUhPTDlSdGIvSUk1Q0VxYlFhK1I2ZVpTOXN2Z2dYYnFRbnNCZXZB" +
                "K1NOek5IMlNZMTF0QT09PC9TaWduYXR1cmVWYWx1ZT48S2V5SW5mbz48d3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlIHht" +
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
                "RENDQXVDZ0F3SUJBZ0lVQTFVOXVJZ0tHVTdDZkdOYlBBbjBpNmVaWGxRd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUEx" +
                "eFQ0VTN2Y1IvQy9uSURrRW1KaVUvNlhCQ0JPUU5ISXIvQkxJenFoakRFMHlzVW95T2FKT3ZQRVpQMDdSa3p4VjVLN2RBbXUy" +
                "bjByR0dQSmhiRFMyWHpZTmlNR3hTditmOU1wNU9JbTlOVGVjMDFtUWRHODF6QzMvdWxjRk9YVEFIUzVrY1g5QzdlUzRFbldl" +
                "RExiTXFGNkI2Ri82U2xKUDlwbGlpZjJ4c1lGWTJ4RkQyYXM3NUIxVlhXU2NaRER6MTRzOUZOMjJ2ZUdkQVFxbk9HRFJ6c29T" +
                "ak5CNE5maWtoRWpneDQ2eFk1azJ0REpBNEcxWjdXWS9DWURtK0R1THdKRkRubUxCZTNlSk1Nc1pnaFJBeHRrOVdIN2gwZVNX" +
                "bzFuVGw3SWFNaXIyUGRWTHhvb1dxZmJza1EzOE5GMzlZNk8vQzJDcmlZeGYweWN4MUNTWlFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCU1ZEUHNvelJyOUhjNHpnRFFMT21iWWxmczEv" +
                "akFmQmdOVkhTTUVHREFXZ0JRNFB5cnNQQk8rNFAreFpmY2Rmbk9sUE5tUWtEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFCVzhFbHVjbkVWTkxEVHVOZUFiNzVVSlF5d2tyY0NhZzR3MDFpa3pBZzUwdnZMNzhNd2dDVzN4bE1QOGhTM1h3VzhN" +
                "ZURqVjRDSTM3dWprRjJsM0lKZFNuczJSUzlpUXErNWpYT1l3cFdZYmhENVRDbUFwYTIveXZvYWVqS0hFZFA3SW1ZaUlMTXR6" +
                "UjRZWkNNaW1obGduTk93UjI5WU9STEhXc0NzN3dnbVlzWGZIc1M3OHlpN1k4UWJFNjlvZDVIVTFwU0ZyUVYwNmhSM25NcitX" +
                "TmJWbWhZaFk3ZFVyWWdHMzV1MllkYUwxU0xvVUxEVmVSeGJVMW5mbHJUTDNPbEdueVpmbmpHSUc4SlZNaFlmdzhPblQ1VFNI" +
                "M2h2d1FnU0N1V2hZUVVuRmxTckZtRk1CQ0xYODlWOUR3eWtxQ0ozUVhTK0piWUdpc2FJK3hVN3BzSE48L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjc2hhMSIvPgogICAgPERpZ2VzdFZhbHVlPnNJ" +
                "djJoM3BpcDRuZW1NMkN0cFNJckZtMjVyRT08L0RpZ2VzdFZhbHVlPgogIDwvUmVmZXJlbmNlPgo8L1NpZ25lZEluZm8+CiAg" +
                "ICA8U2lnbmF0dXJlVmFsdWU+SjBEUU5udWVmRVJmYXBHVnRyUEpSNFlNajhwb2FnTTY0Wkt4WTdQaHppbzUzcG9oSE4zSHZN" +
                "eDV3MndBakMwWkdXMU9HRVovRlVaMyt3elY4MFR6Y2tKV3cyMGN6OXcwWEFTdmRSZEZKUUJsZW1OT2VoeXBEc3I1S3g5YXRh" +
                "SVMvNm5tbGdZZlVsNUp6Wks4MkZXOUxHblZwSEJEeVg0ZWwwaTI1UU9VKzU4RlpJRG1FRHR3LzlFcnVKT0F2cE12M3BQZ3dP" +
                "MUZ1UWxROHU4ZkR0d1NZQWx1c0ExNmJrWTVscDFhWFVWRXJwT1pZQStqbUtBTnhKb3N3OWNxSmRPQ20yQWpHVnh2V2JNYW5H" +
                "ZU1XWUh4ajJ5c0YxdzRndGRBbldiNUpqMXphZGFRamJqcEllVkFWUmNqOTlLZ01ReEUzR2JybjgvTnZ5VW1leVIwT2N4N2FB" +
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
                "RENDQXVDZ0F3SUJBZ0lVT0lBUnEwNHZFbTdIblBZcUJPTVpUWVNGeHprd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUEy" +
                "WUx4dWlZVFp3d2dIWWk0MUFwTjBHWDhiNzFPSnJsMU5NR29jaHRzajJqSFR6MWhVMVd5SW9tZlFHZVdPRHpweDNPT3UxQXp3" +
                "N3hOcHJFK3VDQi9BTXlPWExwQmF0Q0FPNVZsRGhqMTduQlBsUWYzejliQkJ3VkZHK0puUEZyM0VmQVYxZzlIcHhTMHdpSnpN" +
                "a3dIUkFWVDQ1SzU5SkNNd05zMk5PbjFwYS9HRGlpZUdSLzFjRWpwcnlOQnlBTStxZGdvNy92bngrWkkvN1VMR05sdGxBeW5W" +
                "YzRDT2V1WWN0Z1hIU0lMTy9yb2QxTVMzaHQwcTNNUHRxUDhOR3ptb0g4SnNaSjRLTC9QM0Q4cUNZZUZxYnJQSkJ5RFJ3R1My" +
                "YkpXOUw0RzBpMy9ZcmpEOVlKWkFIL3dncVMzdUlObThyMkF2aVhzWWc1bXM3QVdRVy9KTndJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCU2luQitOYjdwYitvQ2thbWhreTdNOGhSdTdt" +
                "akFmQmdOVkhTTUVHREFXZ0JRNFB5cnNQQk8rNFAreFpmY2Rmbk9sUE5tUWtEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFDUW12SHR1bmlUU01qTjdaT2NybkpZR2VuYXFHclQweWlkajUxekR2UmVUaW1LUTdKUFNSdWVhWExjekV3bzY0VVBh" +
                "WnBTRXMvcjRtRW1idVBRN2ZweTk5YzR0eThwSlJYVm13V01hd1d2VmlvcDY5Q3VheS84V2NCbWhuTjFzNjlLTkJzUE42d2ZJ" +
                "blZabW1oczlOWlVhQWVlVkxvUVB5WlQxTklSRHBXQ3dVZUVzUmZXY1RSdFZzUUlSbzQrSThZTTFERVhUcmx0amhhS1cwNmF5" +
                "cmRxbjhycUdyN21vYnJsM1ZiZnB3dFM0RFJldHdBcUJPMzJRYkJhdTMwZzVacUtQaFJqeEtSNG5pSm00R1J3enZsNFpoSEZP" +
                "R09GT3cvbU04eG1pNnIxOUF0anhMZ3F1cG5pcUhkTjFJZHpvSTQ4TzRLQ29JaS9kaGhqMXpQSmdQazM8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMC8w" +
                "OS94bWxkc2lnI3JzYS1zaGExIi8+CiAgPFJlZmVyZW5jZSBVUkk9IiNCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJjLTk4" +
                "NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAgICAgPFRyYW5zZm9ybSBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMu" +
                "b3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAgPC9UcmFuc2Zvcm1zPgogICAgPERpZ2VzdE1ldGhvZCBBbGdvcml0" +
                "aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZW5jI3NoYTI1NiIvPgogICAgPERpZ2VzdFZhbHVlPlpNb051bTRQ" +
                "QXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZaXc9PC9EaWdlc3RWYWx1ZT4KICA8L1JlZmVyZW5jZT4KPC9TaWdu" +
                "ZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPmVRNHJTc2Z3TXRFOFNWd25GVmNodXZCYzIvN1lEcTdPeVZ2eERtTW5rZnpV" +
                "RnByRGE4UHRWOXUvYVN2bytEdFM0VkJFRHI0ODZvVmd2YWFiY3V3SDdUYXhYZ3FTdTBSMzJRdTVZWkUrR3RQR2plUjh2T3dN" +
                "SFI2dnNKcm5CSEJXWGZxR0dTV0hkczA4UG1sWDR0eGtkVXNOYnF6bkhqdS9TeHE1VnpNUXErV0t6VnlJSGw3TmRXSnhaZXZP" +
                "V0FyOFlBbmZ1OXRERFgxTjg1UTRnWTB3VmxPS3lzTUdpNVVDZ2hMQkVWQmhWWDYwcTB4YUZHVFZBRXV6cDFHTzNrUGlSM0tR" +
                "MGNUdmc4MUJqQWhXMEZhY3hPRFlMWGNJVHBTdm5xaVJCRVBCZmZYL2xtZGxteUtadXhQcFQxcXhsclR4TTRDNTdaTFIrWWwy" +
                "MmRweE1tL1R3Zz09PC9TaWduYXR1cmVWYWx1ZT48S2V5SW5mbz48d3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlIHhtbG5z" +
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
                "RENDQXVDZ0F3SUJBZ0lVUjlhaUlrdVFxUWxHOXlnVDQ1cXBzb3R1VjE0d0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUF3" +
                "RFNHTDEwbmQ0aVZ6SXFBUHBmYnF0bHZPd2lOMnJnTHQ3Qnd3djV3MVNXbDQ3RW5vWDZqRUZ0djR1RTZSYjZ3dFlhQmF0U3NL" +
                "UVptVGFySTFRYnQyMkVJQzFDTWtJTHFQd1hzS0hQc1lMb2xFVVpKWUFTRUlER1UxYlM0T0kzZ0dnbFFsTFpsSjA4dXp0cTRn" +
                "Z0xDRWJIU080Q2tFaU5DRmJTUVJwOHBwV0w1TmE0RVJQOHIwNXpCVWJsSENGZzU1ZFZQSjZmMkhJZkg0clJMelMrRkJKOXBz" +
                "RURSMExJRUh6OHNnZmdGbnFjSHJNZGtYdHJ5WkpnWThsblk1SjRNT2pYY2FtZXQ4UEtQNkdoMUZjVTIyRFhxeEZpV0hjdS9a" +
                "MENzNW1KNU5QdCt0VDVXSDR4LzlLVk1XNER1TjBSQWNBVVRwdzRsNW5TTmhXSk9wbTk4d1FJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUnBYRTlkUjNwVzB6b2R3WHpEQi9kbVFzb1gz" +
                "REFmQmdOVkhTTUVHREFXZ0JRNFB5cnNQQk8rNFAreFpmY2Rmbk9sUE5tUWtEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFCU2dKN290Q3RudmY4UGhDK1RNVnRJaEtmeXQ4SmdOWXo1UEdNNkNJRkR0clphZ1AyYjhyQUQ3bmJkOXk1R0czYTFw" +
                "V3dhSm13ZkhsWVpGSE1iaVBPT2tXcVRFMEl4MUgrWkNlSGNTV1dLNks2VmM4UFY4Q056cTNxU0o2ZmxJOHlOd0VQSVBMamtL" +
                "ZHpDLzQyVjFva1RFWGJNMS85OEZWWjdqdDd1NVdKUUxVQ0JuZmV3TENKNXdVcmRZNWNzc3QwbFN4aFV0dmczUWhUSHZVMEd1" +
                "b1krdS9jMWVIbmdtT1RpQ1cvdExoN3NlNHhwR1cwbHc2dUswTFQvWC9mQWdoNmsxaFdLOUsxb2ZkSE5GaEttWWFDVUR0M2ZB" +
                "K0xIa3hwWVg5SjhyeGVkQ0tPVVl4MUZZaDFQdkovYVk0OXkzMmtaeWhQWS91a0thdlpJQWh4OW9HTSs8L3dzc2U6QmluYXJ5" +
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
                "cmVWYWx1ZT5SRkEzc2V6T1N4aXZuOWN5cy9PKzhpVjJiNS9ISk81bDhBaW1hMTA4dXhWMTQ3WUFVQnl2cFZWUko4c0dTT05k" +
                "M29yWHBpSjFXb1R2WWVNRlJoakV5VXBhTlN2TU5rUG1vWlhwa3VDcjNldHlXS3ZpWU9EWlV2SFc5YlprSGoxTlc1MGRveEpn" +
                "TmZZendvYXBhbWIxMHFmWDVVMVNJdGlIYml5d2ZhOHhaWW95VFNxa1FOTmQvUXhXV0VRLzUxdFo1T2JHVVRtR1VnNVU0a3Z4" +
                "Z3dYUzdseDB2cDFSRGh2MnR4YUt1K09jSDkxY1JneE1sOTREUHhqOE44eDRXajk2eXIxa0d2U2xrWUVqMllFVys5b1p5aE5n" +
                "ZC9Ndm1wVEVvdmkwdXdZWFBxVE1ZV3IvbUVoVDVEbEpmOXBwWC9jOXNlOFlzSUg1S1NkaDlaQWNZSE81bkE9PTwvU2lnbmF0" +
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
                "RENDQXVDZ0F3SUJBZ0lVWHNNUzBhU1NKeTh5dERvdStvc2RBeUI5akpNd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUEw" +
                "dVFzZFhHeWd3WkpFVUM3ZE1GQnBzMTVDU2R4THU0RFlFclI2NHR6RUJGZ0xwSHRkRmtmTmFsVHA0Q3dYN3gwZVBKMWdEd0Rs" +
                "R3hOY0V3QmdqNG1KNEhRTEUwclhDTmxWMnViOXY1UEsrV0RBNlR4cmgrQTdjODJ3M0lvNHhBZHhLZ1h1bG5iKzJmQUVzYzE2" +
                "VHRyYmZZNkNTQlMvU2t4NkRWTGRNZmQwZ1NITzBlRnh1UDVIRUtUK3RaUEJmOU54QzlHR0ZCMHgyaThwS0g5UGpDVk9MeFR3" +
                "OFRuVHpXZ2NQMVRvS0JodURQWlJXdTVnZy9BRmJqaklLSXE2NGM2bnRSYkJmeGJBMUpBcWNTTFhjRHBVd1BXbzFCNDFlVk54" +
                "Wk9ISVRhWFVOTEFyNzBWVDc2bHJtZjhWbThTMGJCenp1SCtkM2dGb3FNZHUzVTJKZTVPTlFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUzJDZkZxQ1NLdFRjQUFBeFBTVVd4eSt0a1Zy" +
                "VEFmQmdOVkhTTUVHREFXZ0JRNFB5cnNQQk8rNFAreFpmY2Rmbk9sUE5tUWtEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFCRWJTTy8vK0RPTUxzaDhuakRFSUo4L0wyMHBibTV6dkcwSGZwemJFU1hqSE41c2lPTWxEL2lqUSsyNDloOGU0SlMy" +
                "a2o2d3BuQnFPV0lJdDhvajlmWXZmL2k5VzE1alYrSXZuanN3WFdZUkY4WW5zSzJnZ01ZTGg0WnJlMUdlOU1vLzBoN2JYTGc0" +
                "RWF3ZXBYWlNBVGlLWVhZRFhtdjZ0Ymxwa0RVY3dxaWliemVPTzlYdlUvUEVUSEVGVDhkUElETkx6TjZMWlk0dU5kbkFnVWNl" +
                "YTJvM2VHblZtbGxGcFRIRktsREc3c1JwU205dzJscjAzY1NlWVNxRktGc3hJUWZOb09hK3ZJdDM2ZlNuSlUrTjlBMlh3d2hC" +
                "Mi9Ta29vU1FZRGU3VFpURjk2UU9kZHZCOUlYZDFHUUdEZHYybXlJNm01WjBhUnV5aTk2T3VoS2t5WDI8L3dzc2U6QmluYXJ5" +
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
                "LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT45eFF3S0g0ZEduQjU5a1ExeklnOGpu" +
                "RzVCajBNN0RiMVAyMTlISXdBT2U0PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+CjwvU2lnbmVkSW5mbz4KICAgIDxT" +
                "aWduYXR1cmVWYWx1ZT5kRWtVTGpzcFdvQ3BYcU55cTMrZ3ZBQ3RrWC9sUXdBckJlTTk2ZFNaQmpXZFQ5T1B6NFEwbFdBZnRp" +
                "S20zZkJVdTJKMWVuZHZrTUMxcnJkclJldG9ZVFVoNmxNalIzUnBPdmpqNDM4Y1JsS3d5N3JTSjZsOFNGVFJDaTRReTNCSnZO" +
                "dWU2b1hVSTVDandrTy9HamVISHhSamtYZzdWL1Y3dzNZM3NvcDU5ZHBzN0s3ajhkRlUyQU9hSEdmcUM4bnJUY1FwdW9WNkti" +
                "dGVvZ0FjbThIVjFCTUpFaGk1YTZMWWpqaW5jUjNGa1ZxNENOMmNmZTcycmdhRzdKbGdBUUdjZ25zcjd2dkJTTTlJVEFjTGpk" +
                "SWkwbUk0ZVRSbkhjd0FyTFQyTFJOUzZJN3VQcUl5L3dLUmFtODhId2kyQ3JUditHNEgxeWtNWnVBNDNDMjBLbXF0N2c9PTwv" +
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
                "RENDQXVDZ0F3SUJBZ0lVSmZ4NEhkaXM3dVFram0vSXhENnpQTWk5SkdNd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFo" +
                "dGZNNVcySmFuUUdSTi9ySXZXbDhrM2VmR0JXdFpPb2xOTEJKL3FhMkNyTDVCdVpqN25IK3VWOU1DMnF2Yi9SVTdmSUo4dHRw" +
                "a2g3S3h4Q0dVRS9NTW1mTy9mQjBvc29EcjNDMGhQbkQ3a1RvN0RLTWVtQlcvOEFoZnZOM2JsTkFpdFlWb055WTdnQ1hQcHJu" +
                "azd5d0Q1SERZb1Q3WmhPL3QyZmJzdnROeGNtdzU2blBtNTh6Wm14S0dMQ2ZQTnRiRVVPbE1Sb0ozYTVQanBSckJrWFJHYzFp" +
                "ZE1BOUEzS1hhZjBVVUl3cThZOC9QRXpuU3VNK29keHdrMmZWeUM1VHg1WDRjWmVTUVRMOUlHekxROS9ZME5NN052WTRDSERi" +
                "Q1ltQ1AvYUxVZDAyWTc0NDE3NUh4MC9ENGQyb1BpOXBtTTA5TEQvN0dMSTZSQ2F2SDVwbXdJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCU1Y3V1hNcStaTEZUYkd4VXFTeGVHTGIyTjBP" +
                "VEFmQmdOVkhTTUVHREFXZ0JRNFB5cnNQQk8rNFAreFpmY2Rmbk9sUE5tUWtEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFBR2VwOVh5aDZVRldGa1VLZWh5MlU4RFh2U0tYQkZUY3RYdFJDSVovb0NxcjFQVVhFbkgxR3dpNzk4YUxwVzZmZnBJ" +
                "WUVmYVkzL2lrc1p3RlNBeURmdmw4Zk95SGFkODc0OVVZR2FmUEJUYm1SV0szbytwOWJQWndMZ2dscm53TU1NUk5WTHJaNG5y" +
                "QzNRNzJ5d0lxaVo2M0N2TGt3bE5QU0MybVY4aGFnY1E1NFJ3NXJVN09zeTN2M2RpWHpQQlpURVdTV1ZKWWRjS2xmTTV4TmVm" +
                "bmpNaXplZUxQYUV0YXQ1MUsyRFVxbkxKQWtZQVVFaWF6YTBOUXp2YVRtYkFwMDVZTTd3cUt3a1l6amovSGhwSis0ZFJiUHla" +
                "clBZQUIzcUhBZmhZbkdEa1c5Vnh2VkprT08zaUZ5Q1ZXT0U3bFJHMzh6TklYOXYrdzJNNENBdGV5eDM8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5iZFBRSUQ3bUJJdk11NHNseVgra295d0ZKcFNJc3M4NzV2d2pN" +
                "WEpjMEpUQldwNittWGNGb1JqRHZPNUhsbnZZZmw4UmpObFAxblBZZkcrZGNDeE1lQkR4cTdiOTU4cUR5cG1Udis3YnFjYk9z" +
                "WFhkTGR1eUJVTUJ2SElJcS9UbDcvaWZRb0tCd0tZN0ZDd1dSbGhqa2tkU1lCVUR4NGs4dCtab29Ia0tyeHZZTlo3bzlxRXdN" +
                "dEZHdVhhMWswVkxIejFRRlBUdk16YktFSm41NENnUFJ6R2d1ZFdqSkxob2QxYVBrUjZuSnZPMHIraUUyNnl4VzZwNUdiQjNa" +
                "MVdWZlByMkVYaTFwc2h1dHVCQ1JJUmR3SXJhb0M4NjRzZllEVmRtS0RobEZMQ3hUMHQ0RDRzRWdFb1NsWnZZbXRCdVJ6TFBk" +
                "WGI1QzlzeVZzSytpOXBBYkE9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "RENDQXVDZ0F3SUJBZ0lVWkUvNGY3NHgxazhTS1JQcmlDOTEwRitXRnVrd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUEw" +
                "aWM3RU93TFZSMGgrdnJXY1NPQ0pqQzZkMXdpQmR6ZHFMeWNkOUVlSkNoZ3MyeFJydHQrSGVjVUREVndNU04wVXZ5ZUlUamo3" +
                "S3RyRnhFTjdiZ2R6alRPUkdDQmlpR2E2KzhWQ2trL1hTQWQwNmVDdUxVWGNQb3ZxMmZEMFQ5MExsdGRjMW0rY2lnMzVBWERn" +
                "WmpDS1VJM1ZOL2F5TjFOa0tZekhKNlpMdHRjaHhWYkg2eFdIeDhhVkRqcFpvZlJCckxqY1FNWHFxMmdSOU1XdW1oMDBlblc1" +
                "ejVFZkpaUG80QVAvNEdmOFVSWTc2ZEV0d3pFdmR5WHUvYmNsUDZIc1hmTUJNTG9la0kvZDFTc2pBTTV3OVFTWjBXOEJBUHdO" +
                "eFdxamhENWVkZDBabko0NEtvTmZ1R2g5aXUyMVZNa0pzRjAzakxCd0xOZVlzVytFb0JLQVFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUTFWUC9mK2I5eXBieDdybHpQVkg5c0RmcnNC" +
                "VEFmQmdOVkhTTUVHREFXZ0JRNFB5cnNQQk8rNFAreFpmY2Rmbk9sUE5tUWtEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFCMW5sK1hlRjZndW1odEQ5dXRmVytsNU9DYUhpbEJhSDkzQjg1WDVodVdHbEZXMUh3MDBpSzJvT28xM0FRelJhZStR" +
                "SXlDZlRQMUpJWHA2OTMxUnBWekQyc2xyQi9VdWpidXlxOGUwN2EybWw5anN1ZjBWZFBqUXNVMzFLaHpQN2RiUkt3S2JVSUV3" +
                "VFhQUDlmUG10ZHhMaEY0U25rMEVuU1hHTC9ybVhVTHF0ZGllS3hIZ1RmQ0VDL2h6UTBLWjRJVjF4Wk1rQ3E4ckJPQ3I0SGpG" +
                "UGN1UzRNT3Q1ejJmMlc5QjVUeEdKdFl6dXIxL01kUWlGSkJjWFNiNU81cEt6aGNDTy9LUmVSclVFOWh6NmFaTVJnb3NrTDNq" +
                "am9yOXE2a0tkby9RT3JpakJSR09qcW4zWG5hM0xTTU5yYzBmOTl0V1pmU0V6OCthZ2RSaW5PRlZON2Y8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5zS2EzUmlRa0pWRWVOTVRQdlR1K3dzYU5tUm5vYUUzWWRoZkN5" +
                "V2xRYU5GVW1rY3BVTEh3cjJpNEhJdlJrQTdtY1BaTWRuOEQwb2MrMS9Ob0p6Q1J3VDQ1YkRHUWVtVDViYTNLTm0wWEpWRTFp" +
                "d2NKRWFSelhpaklLQXA4R3N4MVJrdXNqZnJmeFN5OVV0NVhIK3gyVjdZVEdoMGxaRGJOV2Vuak5RMXIzcURhSnVtTytoMllx" +
                "M1F1bU9HK2FQeTlSQjVFTUtWWXRReUw1Q3d2d0RjVXk0MUwxNFNTc05UTXpjc1RncnJKRk1sV2U3QVhBaVVPUDQ3bmlIODBi" +
                "WEd1Q0c0cmxsTWdwQXhEKzdHSFBVaGdINmVFbW1hR0NwQTRmcTdQNkEveVJBbWh6SDlUNFRWVXdkYUJzRTYvZ0FkMGcrL2xN" +
                "KzlLMTEyR0VZZmpTRFFkS2c9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PFg1MDlEYXRhPjxYNTA5Q2VydGlmaWNhdGU+" +
                "TUlJRCtEQ0NBdUNnQXdJQkFnSVVaRS80Zjc0eDFrOFNLUlByaUM5MTBGK1dGdWt3RFFZSktvWklodmNOQVFFTkJRQXdUVEVj" +
                "TUJvR0ExVUVBd3dUVkVWVFZDQkpMa05CSUZCMVlteHBZeUJEUVRFTE1Ba0dBMVVFQmhNQ1Exb3hJREFlQmdOVkJBb01GMU5a" +
                "VGxSRlZFbERTMWtnNG9DVElHcGxiaUIwWlhOME1CNFhEVEkyTURZd09ERTBNVGd3T1ZvWERUSTNNRFl3T0RFME1UZ3dPVm93" +
                "Z1lJeEt6QXBCZ05WQkFNTUlrNUZUMU5VVWtVZ0xTQndiR0Y1WjNKdmRXNWtJSEJ5YjNOMGNtVmthU0JGUlZReEN6QUpCZ05W" +
                "QkFZVEFrTmFNUzB3S3dZRFZRUUtEQ1JIWlc1bGNzT2hiRzdEclNCbWFXNWhic1NOYnNPdElNV1paV1JwZEdWc2MzUjJ3NjB4" +
                "RnpBVkJnTlZCR0VNRGs1VVVrTmFMVGN5TURnd01EUXpNSUlCSWpBTkJna3Foa2lHOXcwQkFRRUZBQU9DQVE4QU1JSUJDZ0tD" +
                "QVFFQTBpYzdFT3dMVlIwaCt2cldjU09DSmpDNmQxd2lCZHpkcUx5Y2Q5RWVKQ2hnczJ4UnJ0dCtIZWNVRERWd01TTjBVdnll" +
                "SVRqajdLdHJGeEVON2JnZHpqVE9SR0NCaWlHYTYrOFZDa2svWFNBZDA2ZUN1TFVYY1BvdnEyZkQwVDkwTGx0ZGMxbStjaWcz" +
                "NUFYRGdaakNLVUkzVk4vYXlOMU5rS1l6SEo2Wkx0dGNoeFZiSDZ4V0h4OGFWRGpwWm9mUkJyTGpjUU1YcXEyZ1I5TVd1bWgw" +
                "MGVuVzV6NUVmSlpQbzRBUC80R2Y4VVJZNzZkRXR3ekV2ZHlYdS9iY2xQNkhzWGZNQk1Mb2VrSS9kMVNzakFNNXc5UVNaMFc4" +
                "QkFQd054V3FqaEQ1ZWRkMFpuSjQ0S29OZnVHaDlpdTIxVk1rSnNGMDNqTEJ3TE5lWXNXK0VvQktBUUlEQVFBQm80R1pNSUdX" +
                "TUE0R0ExVWREd0VCL3dRRUF3SUY0REFKQmdOVkhSTUVBakFBTUIwR0ExVWREZ1FXQkJRMVZQL2YrYjl5cGJ4N3JselBWSDlz" +
                "RGZyc0JUQWZCZ05WSFNNRUdEQVdnQlE0UHlyc1BCTys0UCt4WmZjZGZuT2xQTm1Ra0RBZEJnTlZIU1VFRmpBVUJnZ3JCZ0VG" +
                "QlFjREJBWUlLd1lCQlFVSEF3SXdHZ1lEVlIwZ0JCTXdFVEFQQmcwckJnRUVBWUc0U0FvQlJ3RUJNQTBHQ1NxR1NJYjNEUUVC" +
                "RFFVQUE0SUJBUUIxbmwrWGVGNmd1bWh0RDl1dGZXK2w1T0NhSGlsQmFIOTNCODVYNWh1V0dsRlcxSHcwMGlLMm9PbzEzQVF6" +
                "UmFlK1FJeUNmVFAxSklYcDY5MzFScFZ6RDJzbHJCL1V1amJ1eXE4ZTA3YTJtbDlqc3VmMFZkUGpRc1UzMUtoelA3ZGJSS3dL" +
                "YlVJRXdUWFBQOWZQbXRkeExoRjRTbmswRW5TWEdML3JtWFVMcXRkaWVLeEhnVGZDRUMvaHpRMEtaNElWMXhaTWtDcThyQk9D" +
                "cjRIakZQY3VTNE1PdDV6MmYyVzlCNVR4R0p0WXp1cjEvTWRRaUZKQmNYU2I1TzVwS3poY0NPL0tSZVJyVUU5aHo2YVpNUmdv" +
                "c2tMM2pqb3I5cTZrS2RvL1FPcmlqQlJHT2pxbjNYbmEzTFNNTnJjMGY5OXRXWmZTRXo4K2FnZFJpbk9GVk43ZjwvWDUwOUNl" +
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
                "RENDQXVDZ0F3SUJBZ0lVWkJPTDgzVyt5d2VWWGtvRDBUbUxRWnl4aTc4d0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUF4" +
                "VnBOZTV6Tzl5TWF5U3grK2VOeEVteDQ1VWtXQVQxTzF3NFdWdnl6N1YvQzZMRmFwWkNqdUgzZmVndklrYWhQSGVWWC9sMWZp" +
                "VU0ya0JhRDRMMmRyaFBqaER3eDNRbGo5eVNBV3hEeWRxM3p4cXZmSVpTTTYwWmZVVnpScjVKbzdEQWhmbWZ2bmN3TXcxNFlB" +
                "VWJEamduS2lIMmhYMU0ySUFWNWdIdHJ0dXlLYWFVdGJyaVVLQVhjSVJRSkxta1R4NG84bmE4bHhtOUc3NVRCY0F6WmVQOC9y" +
                "NGVCMElNMUxJczkrL0JGakVMQzZ5c1dmVlJUZ3ZMb2dQaUZHelFVN3VPTlNYZFFHUjl2OEo4SlhpVW5QUEdBcEZHcjNhTEt5" +
                "UXJ3STJ3cEVBbkJoaHJDOHpvQkpDa3puWFB6QVQzNGpEWWYxR3NkaCs2YWVEZnNYSHltcXdJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCVGJiNDJWYVBhL1FScm4zL211YU9yQStwOHRz" +
                "akFmQmdOVkhTTUVHREFXZ0JTRXNkb08xODRwQ2EwbXJubndaK3pPMy95eW9EQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFCendUM2xvZFh0MENSbmVHOExudXAybDY0cTFFakg4d1cwbnorODJzeERxaExTU1ZlaG5MbW1uNDltQ2FBb3JnQUlI" +
                "MDhBSzR4TzRrYlJVUjZqZDNrSWlCb1BKb0RYdWJvbjJZUDVQRUFkUnE2emhna2RSK2IxQ1dYTjhZL05Jd2p3ZG0vTjlHVlJT" +
                "MjJnRWVYb2hFancxdDhzVyt5aE94VGhvWjVPUWYweWh1anF5M3RsQXl0UnBWbnczUHRnalUwK3FjNWRuVjVYYnhYbjFzRGI0" +
                "KzBaU3YyT1gvQmVxeEJvbHZFbUJ3eDA5eEsyaEE3bmU1bVNlZ09mS2lGM0pmdmxLeVNmaDl1ZHludDhDUHZpMmlyNG91clh6" +
                "NUN0N0VSbDhCL3M1RXRNU1hjN2pEWGVrOUZ5Q2ZNY3F4VmxRZFJBdVlpdkVQdmlHb1U3THBFd29YVk48L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5HeUlPbnR4T2pzQzQwM2haMkNoZU1tbS9GTFVVdllHNWcyRHVN" +
                "RDlDemF3d2FIQ2ZRQzFSRVcxVWdyblJDWVJncXRQZHVmQkZjSWFBQTBkV1ozRUFBSWZMS09GZ0J1b0RqYzNJZW8vQWc3c2or" +
                "akZ1OFpxR21DcHE1Sjk1NDVVRTQwUTVGdVM2c3h6eEhaUUVHU0t5MkpOcmg1V3hTa1IraFl2aURaajRKK0JxNVY5OXlYYjkz" +
                "YjA2My9hU1J5OGszUkUzZjRGcXZKUXRJS0N5b2MyM3VwUEhIejIvWkkzZEZ1N3RrRzhnZW5ZOFJxWVE2WE1LSEhXcEk3elA5" +
                "Q1B0bU1EWkZtYXlxUzlnRzlkaURhN2pQRG1wZ0tzL2RMNFF5bThFV1VLdGg1UUxaSkE1TUFZMFdGWXFIUS9DNHRyeitHRStH" +
                "ZEZVb21kMWo0d0pHQlgzMEE9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "RENDQXVpZ0F3SUJBZ0lVYXhtVVl3UGZWTHdZSG9TZnFKdE1nMktYaHQ0d0RRWUpLb1pJaHZjTkFRRU5CUUF3VlRFa01DSUdB" +
                "MVVFQXd3YlZFVlRWQ0JEUVNCdWIzUkJablJsY2lBOUlHUmhkRjl3Y21scU1Rc3dDUVlEVlFRR0V3SkRXakVnTUI0R0ExVUVD" +
                "Z3dYVTFsT1ZFVlVTVU5MV1NEaWdKTWdhbVZ1SUhSbGMzUXdIaGNOTWpZd05qQTRNVFF4T0RBNVdoY05NamN3TmpBNE1UUXhP" +
                "REE1V2pDQmdqRXJNQ2tHQTFVRUF3d2lUa1ZQVTFSU1JTQXRJSEJzWVhsbmNtOTFibVFnY0hKdmMzUnlaV1JwSUVWRlZERUxN" +
                "QWtHQTFVRUJoTUNRMW94TFRBckJnTlZCQW9NSkVkbGJtVnl3NkZzYnNPdElHWnBibUZ1eEkxdXc2MGd4WmxsWkdsMFpXeHpk" +
                "SGJEclRFWE1CVUdBMVVFWVF3T1RsUlNRMW90TnpJd09EQXdORE13Z2dFaU1BMEdDU3FHU0liM0RRRUJBUVVBQTRJQkR3QXdn" +
                "Z0VLQW9JQkFRQ3cxck9OWmpMcnIzR0x4dlZxQnB4NzNVb3JpUkYzRnJUYVlFNUpoSXdGbi9JNUdaeVoyTUIxK1JKMVhoakd5" +
                "VUgrYWZYckZZQ1YzQUFpM2JwWEFPaklkY3pmajE1SzFXYjh5WUhWYk5VZHU3ZkFaUVN2NzdLSi9DdDBoNnY4dlA1eFREdGVB" +
                "MjhqR1cyS0p2cUNBWmFkY2dTSWFDVktWL0F2NGlidUdGb3FSYnNzMXZ4Skd1SjNvcFdhZTFDSkZHZHYweS9kVkpUS2pjcnpr" +
                "ai9kcnZMTlZYTUdzcysvamZ6MnJ4V2txUWxLb3Q0TTQ5TmNxdFdMTEZWcENhZlA0aVpoRDFkVXp4R2IvaG11K0MwUytqNzBy" +
                "NGR2NWozQjJJRHIrNVJIWVllaHhDM0oreXRpSFBBbGZ3ZXJTMVdZQmgvTkNGU0plcnU0L2Erd1FKTy9LMmJqQWdNQkFBR2pn" +
                "Wmt3Z1pZd0RnWURWUjBQQVFIL0JBUURBZ1hnTUFrR0ExVWRFd1FDTUFBd0hRWURWUjBPQkJZRUZKclZiUkROWEFWMjFVejZs" +
                "Q21seXR0WUppY1BNQjhHQTFVZEl3UVlNQmFBRkdrWkRqckg5cStYOGNYdHRjcEp2bjdId0s0SE1CMEdBMVVkSlFRV01CUUdD" +
                "Q3NHQVFVRkJ3TUVCZ2dyQmdFRkJRY0RBakFhQmdOVkhTQUVFekFSTUE4R0RTc0dBUVFCZ2JoSUNnRkhBUUV3RFFZSktvWklo" +
                "dmNOQVFFTkJRQURnZ0VCQUVrZ2J0OXAvRnJLbmVId0dhVHVxaUlTWW5yWVRkTUdpRndNZ0oxckV1cWw1aWFaUWVRaFN6cThG" +
                "RDZNZDkwUlZQWTBHUi9BUFFYdEtodGt5UXdsOGloNGpjdmdhOVhCNjdTZWwzVzBUd3d6eDdKQkI0YU1abitkUTVKRG5QR2hP" +
                "Ynk0NjZ4NkNneWxzQXVMYlNxdGgrTXljdE5CZ3psS3VLREY0cXh3aXliWkpRUzhlODhOOTFheHVwbU8wM3dDL0F2NzE2QURE" +
                "ZUxHbUtCdkdJK2hDRFNXajFVamRJMFpJSFVXK285amJUY0NGY0xWZzVWU0hpVlFRbktsbmI0SlNISjZNdVlwbENweDNSMmxG" +
                "enpqRVVoNFFTdzRtN2p1eXdwRU41OXZnRTVqeTlqMFhvaWUveVE3bHk4aDVITW9FRHRzMjRRVTlTQmtWWnY4LzhtVzFyTT08" +
                "L3dzc2U6QmluYXJ5U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3ht" +
                "bGRzaWcjIj4KPFNpZ25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3Lncz" +
                "Lm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53" +
                "My5vcmcvMjAwMS8wNC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2Ri" +
                "OS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3Jp" +
                "dGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxE" +
                "aWdlc3RNZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxE" +
                "aWdlc3RWYWx1ZT5aTW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAg" +
                "PC9SZWZlcmVuY2U+CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5tSFk0SjM3cWFyMDdLbWU1Y0dtRkdtODhS" +
                "RW1DUldvdWsrakRjc0NXUFBoRDc4ZDRNQllvOHJvd3NaaitBT0lrOTlXSTVvMStmakI4SzdxTHJjZ1dVM0ZicnIwampRSTRC" +
                "RWdOeGVzWm1JVGZNWFpBZmRPSXE1Ry9uTE90TjdnNzZxM3FweTM3T1lGQ0pHeWRCL2ROYmptN1pHWjVVK0NYMjBVWndUOXJv" +
                "OURsbFhpNndsWjZMaW12TUFjVWV1SncrQ29tS1BpbmxIT2FHYVpUR1FDRjh0WHRiYkw2aEg2bWYwUVN3MVZDV2d6VVlsWUsv" +
                "Sy93aUcxMENzYWxtN2tBYjlOMTU4N0pwdWtxd3c3NlZTRmxqQWN6UkFUSkdYUlovSXNEUUtCTXlpZDdGcVlwdnpJbmJjOEFL" +
                "aFV4UXNKbGZON2k0ajdjZFUxYS8vWWE1TTJnMlE9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlU" +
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
                "akNDQXU2Z0F3SUJBZ0lVTnQxKytXcU9qNnhSWWw4Rk9aVUNsNnU3cDV3d0RRWUpLb1pJaHZjTkFRRU5CUUF3V3pFcU1DZ0dB" +
                "MVVFQXd3aFZFVlRWQ0JEUVNCdWIzUkJablJsY2lBOUlHUmhkRjl3Y21scUlDMGdNU0J6TVFzd0NRWURWUVFHRXdKRFdqRWdN" +
                "QjRHQTFVRUNnd1hVMWxPVkVWVVNVTkxXU0RpZ0pNZ2FtVnVJSFJsYzNRd0hoY05Nall3TmpBNE1UUXhPREE1V2hjTk1qY3dO" +
                "akE0TVRReE9EQTVXakNCZ2pFck1Da0dBMVVFQXd3aVRrVlBVMVJTUlNBdElIQnNZWGxuY205MWJtUWdjSEp2YzNSeVpXUnBJ" +
                "RVZGVkRFTE1Ba0dBMVVFQmhNQ1Exb3hMVEFyQmdOVkJBb01KRWRsYm1WeXc2RnNic090SUdacGJtRnV4STF1dzYwZ3habGxa" +
                "R2wwWld4emRIYkRyVEVYTUJVR0ExVUVZUXdPVGxSU1Exb3ROekl3T0RBd05ETXdnZ0VpTUEwR0NTcUdTSWIzRFFFQkFRVUFB" +
                "NElCRHdBd2dnRUtBb0lCQVFDNHFXUTlUMEp6bFg5S1FxZVNGb3NHN2hZdDcwY1ZxS1lmOTMvU010MEJIa2RUU0FiMi9SVDNu" +
                "V0RzTTZYVFg0czc4WmV2cVVjaUdPU3REQllCZy9KWjVhUVlSNVhna0NuaDNEcW9HdDFXdVp2ZHY4Um9aL1RsQ1VHaUk4bERl" +
                "MzBJQ2gvcEpiYzBRVE9NRUtGZHpNbXpyanY0VEZuU0lzdjNGWlZCc1dMZkpmNjdBaVVuSmlmN2h2ZE95V05sN1JTcnlzTUNB" +
                "K1Y1aUgrOEwvOVlwVGxxOGNtdzYxL1dJRXBCUlUvWklWUGEvS0hreXdTN0IvRTEvZC8wTkE0RDVNQUxjOEhaR0VxMnNFMHZD" +
                "RjVTaEt0YTBoaVZxZms1SDlnY1ZTWjJ5NzhuK21nRWFON1B3VFdna0x4RmdwcEZjZG5NenZGcGlyS2Q3aHVUd2txdzZQTE5B" +
                "Z01CQUFHamdaa3dnWll3RGdZRFZSMFBBUUgvQkFRREFnWGdNQWtHQTFVZEV3UUNNQUF3SFFZRFZSME9CQllFRkxGZlpzMVpS" +
                "Mm9JYW4vYnludWNrVDhCYnV6QU1COEdBMVVkSXdRWU1CYUFGQU9uOG9FOWpib05mQ01YVzFtUnExTmYzZXQ3TUIwR0ExVWRK" +
                "UVFXTUJRR0NDc0dBUVVGQndNRUJnZ3JCZ0VGQlFjREFqQWFCZ05WSFNBRUV6QVJNQThHRFNzR0FRUUJnYmhJQ2dGSEFRRXdE" +
                "UVlKS29aSWh2Y05BUUVOQlFBRGdnRUJBRXl4ZEMxUC80Ty9MS0dUV28rK042Y29hMW1UUnVpNzIzOFZQSHlnaHNyWTU0MGsr" +
                "dTJ2VkdGejVBcnBHaGl5YkU1bHhiY3paZDVQdzdvaVRWRE1sRnF2ODV4M1pxYkdRTGt5Wit4RHBjVHNtaGc2Z0ZZbHlrQTRB" +
                "Qlo1U3VmYzUxVGhvSm5tcFRZazhTQS9qZ3V3RmZ0YmlYOHZqNVlsZnZWNWlxUTNtOU53MHloRlJWYzVwV3IzU2I1K2Ewd2Fi" +
                "K0tUcnlzcCtqUmlaZW9vL0lGS0JWY0t5aVp5VzNnb1dqd1pPaEZnOUpOUUZrWGp6TXBNaWlPMXlZRUZGNkRKdXVVdDJNUzVX" +
                "U0I1VmZqRTZPTFBReHphSW8xY3gxVnhLQjh4c2xBYlYzaFlyaGxsSmlBWTdwRFU1ZVptRzA4dHQ2alJkZU9nVDBMUE1OZnVK" +
                "SFMxbGowPTwvd3NzZTpCaW5hcnlTZWN1cml0eVRva2VuPjxTaWduYXR1cmUgeG1sbnM9Imh0dHA6Ly93d3cudzMub3JnLzIw" +
                "MDAvMDkveG1sZHNpZyMiPgo8U2lnbmVkSW5mbz4KICA8Q2Fub25pY2FsaXphdGlvbk1ldGhvZCBBbGdvcml0aG09Imh0dHA6" +
                "Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1cmVNZXRob2QgQWxnb3JpdGhtPSJodHRw" +
                "Oi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+CiAgPFJlZmVyZW5jZSBVUkk9IiNCb2R5" +
                "LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJjLTk4NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAgICAgPFRyYW5zZm9y" +
                "bSBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAgPC9UcmFuc2Zvcm1z" +
                "PgogICAgPERpZ2VzdE1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZW5jI3NoYTI1NiIv" +
                "PgogICAgPERpZ2VzdFZhbHVlPlpNb051bTRQQXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZaXc9PC9EaWdlc3RW" +
                "YWx1ZT4KICA8L1JlZmVyZW5jZT4KPC9TaWduZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPkNaOHk3azZpOHZOeGdheit6" +
                "MVB0UlI0MjhqSlRQaVFRWXcwV204VlpOQ3dJajdUUVpMT05IVGlMazI2VnNBNzVSbmFDaXhIU2p4c2xQYVdpMU0xNXBIRFJ2" +
                "cFpmS2RVOUxFaDY3SHMyRVJaTDQzQWNNODZ0VTBLaGlKeTZLVXYyZ0NLdFpKOFM1a0syYyt4azF6dmlqcm5kcmlPaUZ0Rkc5" +
                "NkcvQWRZMDY1alQzbUpINTlDTG0yWnNCTDhVVThMT3JrbTFvak1OMm5yNnBLV0pRUjhLVGNZNFRFem5JbG1YZGc0YkZQaWxN" +
                "ejlhY2ZFTDN3ME9HNlNSSVBSQ011R2dUYS95Uk51czRBZDlhZU13aHpmTlFReHVJMGZHK0ZIQUR4WnVPZUgxZldEVi81d0pw" +
                "ZmRYSDJnM0U2SnZoU2FhbHVSQjdodzZoVGQ5OUhZWUFvWm1lZz09PC9TaWduYXR1cmVWYWx1ZT48S2V5SW5mbz48d3NzZTpT" +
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
                "VENDQXVtZ0F3SUJBZ0lVVjZpV09SS0MzR0tjMjFvSDlNUU9ZeHNPTTJFd0RRWUpLb1pJaHZjTkFRRU5CUUF3VmpFbE1DTUdB" +
                "MVVFQXd3Y1ZFVlRWQ0JEUVNCdWIzUkNaV1p2Y21VZ1BTQmtZWFJmY0hKcGFqRUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZC" +
                "QW9NRjFOWlRsUkZWRWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBN" +
                "VGd3T1Zvd2dZSXhLekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhD" +
                "ekFKQmdOVkJBWVRBa05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNj" +
                "M1IydzYweEZ6QVZCZ05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFN" +
                "SUlCQ2dLQ0FRRUF4WDdWU0ZoQVVzYjAxM0kzOFdYMWJOTEVIaGt4V05mb3VXZnl4UlNvNVZNL2l1dDJMZU0yZnFiWVRqUEVC" +
                "ZWRncGRSdWc2bnVVdThwQ1prK1d0djBSbEhFOHRMN1FNYUxPZ29xWWx3U280RjdxVHhlWnRHNnlDOUdrdjRscFk5VEF6cFQ5" +
                "cmRVcXNVMGcwZjJiTkZYZHpWL1Z6V2hWNElYYWRsYnZManhkWEZZZzM4SHZYenVEY1U5SnhSSHdBWEtJditnVkRIQXRZNkhM" +
                "SnRmdFVmYWlZWXlnb3pUY3g1MCtGSGZtK3RzWlhXbWVNc2ljLytQWEJ6TGlsWWVUdkRXNjZQVDhnWjNOUnBVR0dXNStIeDFS" +
                "Mnk2MlRYb1pwVkxhS1QrT0pRRnZER041MHZtVDAyTHF6aXRpRWppdGcwWFZteGgxaURlNjAzSzc0NGhnbUhLNVFJREFRQUJv" +
                "NEdaTUlHV01BNEdBMVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCU09VbXd1VTJYZ3JNc2RT" +
                "SUVDSytCVmc2eGFkekFmQmdOVkhTTUVHREFXZ0JUbThxK00razhtYWxSYTQvdXVVNVBHeS9lUmZ6QWRCZ05WSFNVRUZqQVVC" +
                "Z2dyQmdFRkJRY0RCQVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdT" +
                "SWIzRFFFQkRRVUFBNElCQVFCSGs2anNsdXZleGpJMzh6NDEwUTZXVEFNL2tpR3JvMWRVbXFJQ1FZL3NmRHY3aitndGtqUUtG" +
                "UU1IWG9vcnVRUWRyQWZDY2laM1BVK3UxN0NQRE96MlNrMHZYWjZtWWwraXM1WnBuVmFxNHVwQjdNWEdra1YzUGR4dkR4MHBS" +
                "MVR4bUdEYW9oNTJiOUVGZE5MaWtPc2RIWFl6bkE5Z0IzR1VUOHJDRGIrM09EN3VZL3IxTXMyV2FINk1IRW10OXBsLzNsYlZN" +
                "bVlONW5KMm5IR01IbG5Yd3hHOTVaZ09qaVhxQU5MT2VSODExNDc5NzV6VzU2Q1oxODNXaHpkZkVoWnVQUlF0Y25kK3gxRDBR" +
                "VWwvL0NDMXhURFF1UlQvTzlwb2FkT05zdmRMY3J3VVkvNmpZRk04d3c3UjZET0NtK21ZSXdFa1FKaldJV2RoaVFuc3B3cHY8" +
                "L3dzc2U6QmluYXJ5U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3ht" +
                "bGRzaWcjIj4KPFNpZ25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3Lncz" +
                "Lm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53" +
                "My5vcmcvMjAwMS8wNC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2Ri" +
                "OS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3Jp" +
                "dGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxE" +
                "aWdlc3RNZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxE" +
                "aWdlc3RWYWx1ZT5aTW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAg" +
                "PC9SZWZlcmVuY2U+CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5OU1VJRTlqcU1Nbk9hMzhVczVlZlM2Tkls" +
                "MkpLTytvTHRRMkNyT1BHaEF4ZzJpZ1RlMVY2a3lnYzIyalVDU0JqaXBoeVo4NlE4VVVJeFhpcjRlZEhvdGhyV1BWVzMva1VK" +
                "N1czdE1LUk5EaXFIVnN3aUtnR3VhNkJ5RmVkTUdjNU4rTEZzMXZHd1k1U2tNT044YXpqOG9NWmZJZ1JLV0NjY1A5K1FsdXhD" +
                "d3psOUkvR1htcElsQWFTZzhyS2dsYStLRTJXUFl3MW9uTXBXOStUUE1JRG5vanR3akRhUmVkbnFqam1DcldqV0d5WDhmU0Q3" +
                "bVltV05Db3A5bnpxbmh0bGpYRWpsSTVDTHlibVpQMk82YzE4cTVyQURsQ3dEdkl3TXl4SVFTNHYzV0tZaGVqOGRBbVNob003" +
                "TFNmUDlXNEpDVlNTOW9oRjNoZDZXUzc1RmZGR3c9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlU" +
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
                "ekNDQXUrZ0F3SUJBZ0lVSS80bys5aWVzMi8zWGROTkUvZk15WVhIbW9jd0RRWUpLb1pJaHZjTkFRRU5CUUF3WERFck1Da0dB" +
                "MVVFQXd3aVZFVlRWQ0JEUVNCdWIzUkNaV1p2Y21VZ1BTQmtZWFJmY0hKcGFpQXJJREVnY3pFTE1Ba0dBMVVFQmhNQ1Exb3hJ" +
                "REFlQmdOVkJBb01GMU5aVGxSRlZFbERTMWtnNG9DVElHcGxiaUIwWlhOME1CNFhEVEkyTURZd09ERTBNVGd3T1ZvWERUSTNN" +
                "RFl3T0RFME1UZ3dPVm93Z1lJeEt6QXBCZ05WQkFNTUlrNUZUMU5VVWtVZ0xTQndiR0Y1WjNKdmRXNWtJSEJ5YjNOMGNtVmth" +
                "U0JGUlZReEN6QUpCZ05WQkFZVEFrTmFNUzB3S3dZRFZRUUtEQ1JIWlc1bGNzT2hiRzdEclNCbWFXNWhic1NOYnNPdElNV1pa" +
                "V1JwZEdWc2MzUjJ3NjB4RnpBVkJnTlZCR0VNRGs1VVVrTmFMVGN5TURnd01EUXpNSUlCSWpBTkJna3Foa2lHOXcwQkFRRUZB" +
                "QU9DQVE4QU1JSUJDZ0tDQVFFQW54aGJVQXZTTGlVeS9MZCtYOXlMdWJvU1UrYXMzSUdoYnNYTDJONUlONUlHc0FnVHVySEx4" +
                "V1VsQ0dUSW9SUnBhVEVDOEZXRVpCVzZhR2E5ZGxtRTcwRnVHczZPSW9hNGhNckFBRVRtWkNla0VYNUd1cUJTOXBaRUNNR0Z3" +
                "eHdoNytJNHAyMDVUZTIxWEZHZDFPVG5BN2gydEYyWkZnOFpGby9nTDRzZklUanhNT3o4S0dza0ZKQWNJK1o4dnRYM1dtYmpO" +
                "bmJaNTNHMVM4TkNqN0xWeG1paWR3aDdwSFB3TmNFcjRRV2VRT1V2bFdhZ2RYZFVscHNpZVhnMDlJLytuRXM3bW1FRjBxYXFw" +
                "MGFuTGNoZnQrQXhvdTZTTHNCU3ZIL2JQQUtXQkZ3UnhxN0ZySHZWSmJ0RDNLaVQ4TTBtdjNXeWwzb0lPZ25hTURtdkJzUDhp" +
                "UUlEQVFBQm80R1pNSUdXTUE0R0ExVWREd0VCL3dRRUF3SUY0REFKQmdOVkhSTUVBakFBTUIwR0ExVWREZ1FXQkJRdXh2OFpa" +
                "emhoSTdMV1R0dG8yOENiYzBjcG5EQWZCZ05WSFNNRUdEQVdnQlFkTnl4dXNsMVY5b2hIVVRSUmdvM2lJMjNSNXpBZEJnTlZI" +
                "U1VFRmpBVUJnZ3JCZ0VGQlFjREJBWUlLd1lCQlFVSEF3SXdHZ1lEVlIwZ0JCTXdFVEFQQmcwckJnRUVBWUc0U0FvQlJ3RUJN" +
                "QTBHQ1NxR1NJYjNEUUVCRFFVQUE0SUJBUUNXUDV3WWI1Zk1JTVNqczdDeUI3OVJzWHhUc0VFbWNqRlhxNmVGcTNHZERYVVp0" +
                "Z1pLYnJjT3ZTMWt0RTdFQVQ4UjMzQzVZYS9CSEY0clEvM1E1bnFYZ25DVHVzeittREd5T21LaDZGR0ozMWltQXorRHlFeWRn" +
                "WEdkcW43c2JOVlcyWDVyelh3QTVtdEExTDVydmJyd0RwWVZYQzNHWVVPNjN2R1dNYUJnTTFDNXQvNzA0WEtaSE9kNkpueElx" +
                "aTJTMGF0QlRDclNxZ200akE0ZXlkelc5WmVhNXlCa29DMERDWkhrc001VlREcEtJeVhROGxzUWpZTFEzdG05N1luZEpRZVJz" +
                "MFBqY05tbTRXdlBZZXE2ZWhSREJ4SjNGZSthZndTZEpWVHY1cVg2UTNmVWlidTgrUVR5bUJpbTBRcEgyTUhvMlFPVnM2WXo5" +
                "RkpQNm5QbDwvd3NzZTpCaW5hcnlTZWN1cml0eVRva2VuPjxTaWduYXR1cmUgeG1sbnM9Imh0dHA6Ly93d3cudzMub3JnLzIw" +
                "MDAvMDkveG1sZHNpZyMiPgo8U2lnbmVkSW5mbz4KICA8Q2Fub25pY2FsaXphdGlvbk1ldGhvZCBBbGdvcml0aG09Imh0dHA6" +
                "Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1cmVNZXRob2QgQWxnb3JpdGhtPSJodHRw" +
                "Oi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+CiAgPFJlZmVyZW5jZSBVUkk9IiNCb2R5" +
                "LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJjLTk4NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAgICAgPFRyYW5zZm9y" +
                "bSBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAgPC9UcmFuc2Zvcm1z" +
                "PgogICAgPERpZ2VzdE1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZW5jI3NoYTI1NiIv" +
                "PgogICAgPERpZ2VzdFZhbHVlPlpNb051bTRQQXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZaXc9PC9EaWdlc3RW" +
                "YWx1ZT4KICA8L1JlZmVyZW5jZT4KPC9TaWduZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPkxPeGpMdFF5UWdRR1ZwaCtl" +
                "Y2JOV0kvTWIyVDZmVTFFa1NLMGxiSDMwellwZGhyOHZ1aDVYNVVsVDBRaUVZeVN4UDdYU0s2R0RudEJaRmM4d3A1ekNuVlM4" +
                "S2N2bFh5VkhVcjdpWmZsVmx5T25LWUdNTFhRZ250L2JVNkJkeU93cm9uWkhyUVhXV3RsS2Y5NDdrUDUwalBFTnNnZ0J3MmZL" +
                "ZmtTVkEvdE54OW5LYnk5dEpwTEdzN3hvRERmTGl3R3JyRVV5ZWhoblpaWjlxekNPY1o0OEk2bldwbElLM082TnNiT3VlUWx4" +
                "ZlhUSGx0cDNib1dKaG1MTlplb0lLOVo2bkhVMUpVMTZNSU1MUFhlWlJhL28wNUJ2OUhVek5mcjVKTmxUQ3gzZEEzUldvV1du" +
                "RWdVYTFTenpEOC9KMHJQcUtxUXhZRnUwTTZBWGRUaG1MRmxTQT09PC9TaWduYXR1cmVWYWx1ZT48S2V5SW5mbz48d3NzZTpT" +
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
                "RENDQTdTZ0F3SUJBZ0lVZE44UTdkbC8velZPeVRFczRCcExPY0pWRGNnd0RRWUpLb1pJaHZjTkFRRU5CUUF3Z2dFZk1ZSHRN" +
                "SUhxQmdOVkJBTU1nZUpVUlZOVUFIWjVaR0YyWVhSbGJCdGJNekZ0NG9DdWIySnlZV05sYm5uaWdJdmlnS2gvd29VTkNnbkZ2" +
                "Y1c5eGIzRnZjVzl4YjNGdmNXOXhiM0Z2Y1c5eGIzRnZjVzl4YjNGdmNXOXhiM0Z2Y1c5eGIzRnZjVzl4YjNGdmNXOXhiM0Z2" +
                "Y1c5eGIzRnZjVzl4YjNGdmNXOXhiM0Z2Y1c5eGIzRnZjVzl4YjNGdmNXOXhiM0Z2Y1c5eGIzRnZjVzl4YjNGdmNXOXhiM0Z2" +
                "Y1c5eGIzRnZjVzl4YjNGdmNXOXhiM0Z2Y1c5eGIzRnZjVzl4YjNGdmNXOXhiM0Z2Y1c5eGIzRnZjVzl4YjNGdmNXOThKK1pn" +
                "bmg0ZUhoNGVIaDRlSGg0ZUhoNGVIaDRlSGg0TVFzd0NRWURWUVFHRXdKRFdqRWdNQjRHQTFVRUNnd1hVMWxPVkVWVVNVTkxX" +
                "U0RpZ0pNZ2FtVnVJSFJsYzNRd0hoY05Nall3TmpBNE1UUXhPREE1V2hjTk1qY3dOakE0TVRReE9EQTVXakNCZ2pFck1Da0dB" +
                "MVVFQXd3aVRrVlBVMVJTUlNBdElIQnNZWGxuY205MWJtUWdjSEp2YzNSeVpXUnBJRVZGVkRFTE1Ba0dBMVVFQmhNQ1Exb3hM" +
                "VEFyQmdOVkJBb01KRWRsYm1WeXc2RnNic090SUdacGJtRnV4STF1dzYwZ3habGxaR2wwWld4emRIYkRyVEVYTUJVR0ExVUVZ" +
                "UXdPVGxSU1Exb3ROekl3T0RBd05ETXdnZ0VpTUEwR0NTcUdTSWIzRFFFQkFRVUFBNElCRHdBd2dnRUtBb0lCQVFDNlFSTWE4" +
                "ZVlrSE5SNGdFaXBZMTZjMGxlZVBpbzY2cmwrK3dPSDhIR2ZwN0djL1BOcTQ2bE9EM3hncWowQVdJdDZFMm9CZExkTkZ4UlUx" +
                "Uk0zM1paYXRaeC9BRlcrZGx6STN1MEhIWEFpZElKeGFSSnpOSjR3YTJnR3ZvT2xpME1GSWc3dDNEVDFsRGJQb1dSMjZ3NTZ3" +
                "aTNkTVdWYTF4Y29jb3dmYWtkWGVIK0dpQVpDWEhrdjQ1Q3B6Y0QzdHlDTFpzM2ZPT05abjUzaDFURTJiZkQ4cUhqb1E4bXgx" +
                "OCtMOGx5WXFFUmJKbTNlak9kcFRVTktqV1ZraXhqT05UNk5CYnVCSW9JVHpkNGdpMWFFMC9NWC9Dd3RmNWprMWFxcGcyTlU1" +
                "dEtyaUVaWUJrZ3FQTUZHQUFOL2VnN3RUSTh4WkxPY1VLd3k5WWZJUTBOekNyZWJBZ01CQUFHamdaa3dnWll3RGdZRFZSMFBB" +
                "UUgvQkFRREFnWGdNQWtHQTFVZEV3UUNNQUF3SFFZRFZSME9CQllFRk1RenZMS1ppR2UxTHpUbVdnMkdPbENKdnBNRU1COEdB" +
                "MVVkSXdRWU1CYUFGTUwxUU5mOWNIcDZPQmhheHdpV01YbElWa2l2TUIwR0ExVWRKUVFXTUJRR0NDc0dBUVVGQndNRUJnZ3JC" +
                "Z0VGQlFjREFqQWFCZ05WSFNBRUV6QVJNQThHRFNzR0FRUUJnYmhJQ2dGSEFRRXdEUVlKS29aSWh2Y05BUUVOQlFBRGdnRUJB" +
                "SytDMWdQdWdaMlhVcm5ER0JTODlqRWJWcFdOOGlpZWNTQ2duYkxjZy9iQVQ3NlFZSDBueHlMNVkrTlVIRFpTc3NjN0tZTTln" +
                "bzJaMUljb0JROEN2U09TWjlVVWRzK1JzSkVYNjZwZVlDYXlPajliTkZuMjlRZzlkcmg5dktIUDRnZURRY1JPSnU0NTNCOFJp" +
                "a281Y0pUb0RVRVFXSkwvWGw1NGNnUmkrSjEvVDF4dmw4RDQyMHlOSXoxTEpRdFNwNkxMcHByMXV0NlBuKzZhYWJURUJlZDlV" +
                "dTJ3cHVaN2Z5c1pwc01seXgzYndhTkd5MXo3MDJKSVdTdkRDSEVlVC9ncm1oNHBXZW43Z1E1cmgyQlpPcHViYWVNRG1zV2pU" +
                "VVZGWi80STlNTEtJSGg5N0JJb0pIK1hGY0FqRWZTMGo5azFVZUh2Z2NudVp2VVFVSWNnTUdrPTwvd3NzZTpCaW5hcnlTZWN1" +
                "cml0eVRva2VuPjxTaWduYXR1cmUgeG1sbnM9Imh0dHA6Ly93d3cudzMub3JnLzIwMDAvMDkveG1sZHNpZyMiPgo8U2lnbmVk" +
                "SW5mbz4KICA8Q2Fub25pY2FsaXphdGlvbk1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1s" +
                "LWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1cmVNZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3ht" +
                "bGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+CiAgPFJlZmVyZW5jZSBVUkk9IiNCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJj" +
                "LTk4NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAgICAgPFRyYW5zZm9ybSBBbGdvcml0aG09Imh0dHA6Ly93d3cu" +
                "dzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAgPC9UcmFuc2Zvcm1zPgogICAgPERpZ2VzdE1ldGhvZCBBbGdv" +
                "cml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZW5jI3NoYTI1NiIvPgogICAgPERpZ2VzdFZhbHVlPlpNb051" +
                "bTRQQXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZaXc9PC9EaWdlc3RWYWx1ZT4KICA8L1JlZmVyZW5jZT4KPC9T" +
                "aWduZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPkhZU1ZRYm50VVcvMldaZzFCb2djTnQ0RHpyQzIxd1lERzYvYkd3WG9Y" +
                "dEY1b2hYNnVmRCt3RGZEU0pwQ05ZQksrKzhINitTUlU5aHpYYm9zVVd6UWdUbHZMMTZjMUMva3ZyUkpac1IrRnFuVElNY1Y3" +
                "WGthcUp0YTJEWm5EUlpUODZDOFMxQ2NYMUFDOSs1VlVTY0xIRTJLUkZ0UzNTSzArWXhVZzUwdWZTcVhVQ0JvSlhobTU0K01u" +
                "Tk5BdUt6YXYydU1uZnlQV3p3Y3g1cWRrSHNtcW1aOU95NFpiUitXNThmMkhIMUxBOHJGNkRJbjRSMGx6V1pZamR5VXpUaUlX" +
                "czJ6QXJ1Y2pnbFFNSTVyUFg4SkJGZ2JUMTB6Wm1UOVRZeko0dlc1aEF6NFZzSE0wNmhNWUtYZC9CSHJrbVJTcW9rRThYY043" +
                "K3hLVUxyWHFtbVlZQT09PC9TaWduYXR1cmVWYWx1ZT48S2V5SW5mbz48d3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlIHht" +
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
                "ekNDQXhlZ0F3SUJBZ0lVU1lITE5RN0p3SndZQWR2bFByaEV3QlJWcmVJd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dia3hL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhOVEF6QmdOVkJBTU1M" +
                "Rk53YjJ4bFkyNWxJSFJsWTJodWFXTnJaU0I2WVhKcGVtVnVhU0J6Y0hKaGRtTmxJR1JoYm1VZ1JVVlVNUXN3Q1FZRFZRUUdF" +
                "d0pEV2pFdE1Dc0dBMVVFQ2d3a1IyVnVaWExEb1d4dXc2MGdabWx1WVc3RWpXN0RyU0RGbVdWa2FYUmxiSE4wZHNPdE1SY3dG" +
                "UVlEVlFSaERBNU9WRkpEV2kwM01qQTRNREEwTXpDQ0FTSXdEUVlKS29aSWh2Y05BUUVCQlFBRGdnRVBBRENDQVFvQ2dnRUJB" +
                "TElFU3ZBM1hwSmJKN1pWK0paQVp0TWNOQkJWYXFWOWpSMis3dnUyejVaMHhGclBWRUdLK0tOOUpIemhVSDJVc3RXVzA2cDV4" +
                "VVVlbVZKZTRnSUpsNEtmYWNHOFdDRlZmc3FMdzg5RVB2emw1T2Y1Q3lhQi9zcExmR2JoVjJva3l2WUV1K1EvRCtIaXpzSjk1" +
                "VTdudnpVcjNTNFREN2I0d2lpamwybG5iaHFMRUdLaGtyMlhUSFNKYXNJdjZhcFFlWTVTeDhrZzdoOEZmeFBiZ2JFTHJ3cDVL" +
                "TE5EdXFWQ2ZkODY1UnVQNUU4ZTJCNHg3Nm94WGhnaEZZY0QwUnVPRGsydFo3L0JpTXpsaHYvNi84Wnl2bzBTcVBuZnRZYi9s" +
                "SnJHUE1VOVhYS25SdisxbUJvSE9oa1AyRWoyTmxWbjROUzdoUXQ3c2o2RkIrTGlIeHJwTnk4Q0F3RUFBYU9CbVRDQmxqQU9C" +
                "Z05WSFE4QkFmOEVCQU1DQmVBd0NRWURWUjBUQkFJd0FEQWRCZ05WSFE0RUZnUVVLR2tyQ0Z5UjBQclhROVdFTm5GT0ltSHV5" +
                "ZDB3SHdZRFZSMGpCQmd3Rm9BVU9EOHE3RHdUdnVEL3NXWDNIWDV6cFR6WmtKQXdIUVlEVlIwbEJCWXdGQVlJS3dZQkJRVUhB" +
                "d1FHQ0NzR0FRVUZCd01DTUJvR0ExVWRJQVFUTUJFd0R3WU5Ld1lCQkFHQnVFZ0tBVWNCQVRBTkJna3Foa2lHOXcwQkFRMEZB" +
                "QU9DQVFFQWhzVnNDTWNCUVErYTYyaldtdWd2STQvMDVPVTFSNFRhbisxL0JmYlRTcHFaUGZwUU1la0xGVDRCRG1qd2JkZGtu" +
                "UU56U2pHcm5LOUtRM0Y2dTY2aDNCdEtkY2lnZDZOQnk5bGk2aUFhaStHVWZLOUs1aHFaZm9vbVpsdVZVWHVSWnhqSE9LZXlM" +
                "VGZGYnFkb3ZuNVQxeE5hM2owQ1RudElaR3UyVzJFaSt4UDdUckpkdGF0TW8yY0FkUFlvN3NORTllOU9LMHVJSUN0M3kySi95" +
                "eUZ1VGYwTTN5NUNPOWNGVU9qRVVQSHFoZGlpcWc1VFdFRkZNMDFVaG1yWGhUeHl6Sm5Eb1Zzd2o0TGMvZjJKTDhxb0RvWkJ4" +
                "Q2xQcDZDU1N6QVVmRG9RTzNMd0Fqa29SZk5kYm11WnhUQkpTd2g5Q2t0dHI1K05Fb3ExMmJCVU1aaVB0dz09PC93c3NlOkJp" +
                "bmFyeVNlY3VyaXR5VG9rZW4+PFNpZ25hdHVyZSB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC8wOS94bWxkc2lnIyI+" +
                "CjxTaWduZWRJbmZvPgogIDxDYW5vbmljYWxpemF0aW9uTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAw" +
                "MS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgPFNpZ25hdHVyZU1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIw" +
                "MDEvMDQveG1sZHNpZy1tb3JlI3JzYS1zaGEyNTYiLz4KICA8UmVmZXJlbmNlIFVSST0iI0JvZHktNzNlMTdkYjktMDViNi00" +
                "YjRkLThhMmMtOTg2YTYyYmNkZWZiIj4KICAgIDxUcmFuc2Zvcm1zPgogICAgICA8VHJhbnNmb3JtIEFsZ29yaXRobT0iaHR0" +
                "cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgICA8L1RyYW5zZm9ybXM+CiAgICA8RGlnZXN0TWV0" +
                "aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8wNC94bWxlbmMjc2hhMjU2Ii8+CiAgICA8RGlnZXN0VmFs" +
                "dWU+Wk1vTnVtNFBBdW1BWitoZkVqMUVjeE0xUEpMb2taejZFd002MnpHV1lpdz08L0RpZ2VzdFZhbHVlPgogIDwvUmVmZXJl" +
                "bmNlPgo8L1NpZ25lZEluZm8+CiAgICA8U2lnbmF0dXJlVmFsdWU+Yk1hK1ZOL3JzVHJkQnlaOVlEVjdYeENOeEVMcHg3aTlz" +
                "bThxczVjcCtUTGIxd0lqNUVYdjlHVHpmN0gzZVBrUXFNRmNxb2NucUVubmpDMFR1TkRTWTBMb2tBNlBmTWI1UW5JVDZHdU5U" +
                "cVp1OUNNT25Cc1VqeTltUFRBS3VKVlFqTFppT2tYVEtUM2Rmc0ZObGliZFJuUTFpRjZ4QnVNTXpVajZuL1NyUmR4SXgwV3Y5" +
                "cEJwMUtGS1NqaG9UbFJXamZ2QUhBMHR3TnhUaHJyYkEyNVU3RG55ZUNjQ1M1Si9hZlkwNEZ1L0s1Y2VYUTF0OE8vQnpjSHp3" +
                "a2J3VDY0WWk0a2dwOWI0akd2QXlSN3g5dUtidmo3aUllRFNjWm95U1NiYjFLdWpmbGdiY2hSUHEybjErT1dPcE5uclpjRjR5" +
                "YnIwcG5zT0UrVVc3Q1R2eXBXNDJRPT08L1NpZ25hdHVyZVZhbHVlPjxLZXlJbmZvPjx3c3NlOlNlY3VyaXR5VG9rZW5SZWZl" +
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
                "RENDQXVDZ0F3SUJBZ0lVWTNmRXJNcEVwbmF0U1M5Wkd5Sll0UmtRUVI0d0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0JRVEVGWlIxSlBWVTVFSUZCU1QxTlVVa1ZFU1NCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFx" +
                "cFN3VlZQNkI0NkpCQmVoWUlHaGl4V3hFbVdXdWcyaVVXT1EyekYxZDN1TVFvMnNtR0VjUzJhVUJ3VWlNbWFkT1ZSWUoxbFZJ" +
                "dTJlbzgvcXZmWm5LQkMvZ085ckNUMkZhK0FQZUVnSGVFR2dYc3JablN3NjF5dkdQT0hqdlJjWnpoWDRyZ3gvR0pyejdNMlV1" +
                "MGI3R0FxWWZ5d1plV1hUK2M5cnFWVENneDlnSlJySlVocWlCZDMxNnpDMHV1eVdoRXllcnNDdWxKNjZsekpkWGlQanU3OWg5" +
                "emZaTmMzS1VvVmpkQXdYNWE3MzZjZllmaUdLY1VkVld5TERwRGhBZitJOVJrbm1UN2F1WDRzMHR2WmRYUk8vekZEbUgySzlk" +
                "RmNEU0VDSEJ0Yjk2SmZ4SjlmY3JyeGFWWHNLb0t4Tzg4ZnlvU0hHNkd1Qk15U29mbStFWFFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCVHZTRmtyaTlrSDVqZUxaUG1id0RrdGhJWi94" +
                "REFmQmdOVkhTTUVHREFXZ0JRNFB5cnNQQk8rNFAreFpmY2Rmbk9sUE5tUWtEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFBQVhnS28zREhwRGszcGczeWhnZkI5NmVUNEdEN3lVWGY2TmQ0bWtEY2t5elVOQUd1WkdEWFNNa1dMMXJHQzZwZWk1" +
                "a1FQM3NLanFRaUlzV203U3NTcFRDNUFIVThERGNqS0hoM3VxNk5OTllTSllGK2NiUzcxVTBNeG1ZZmdZZ0FielVMOTlsdytO" +
                "VHh0dW44VEFuenNac0podk1lL1c0Z2pLbHhENjFreFowMUpqN2tuOXUxN3o2MkUwWU11UStabGJIWlJqRzNuVGhPUjJNNGlB" +
                "NW9ISW1xaUhMa1UyVEx3bDJZZml6dW9nbC85SmhBU2ZjN241WW4yNWVYM1YwQmpaa2tXZ3JMOTltb2xkSGZNWnVHaEllc1Bn" +
                "ZndHRUlURW16cmNza0wwY2lidFU4Q3REU045R3pmaEpzb2xtbWZGSWhZSzFHK216SFNuZER6M3NhdFo8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5LOEZUMUcrY2dGcVhnQkdkQU51VWo5MEp5Nm91R1N5MEkveEZM" +
                "QlRZU24xcmZCZHhQWlVhRlhkZ0R5SzBiRVZMV21mSVYrcnpyWTBpMWpvcTFhMXJNWkw0azF2UitVR3RsbmRxMFNkTDVZU0pN" +
                "Vzc0eUJCb2hjOC9iY21odGxDdkJvK21MQW15U1BqQ2xKTEE3VVo4UUNyeTJuK0ZzM1hBUlpBWU4yVi9IcndDNFdZa0I0SWVU" +
                "U1VMZVhpdXdZY1U0T2VNL2s3R3pKbjhBOGI1QUh5WjJQdGR6S3ZEVEhGVGtqa3g4dkh2bW9pM2JKN2RQMm5CM3lrTjNXM25N" +
                "K21XWDVlZmJMVHRUajJtblk5cG9nQTh1MjFIa1pXZjAyL3N3akJSaVh5TXpzcElqekxzMDhYa0xDNUtnVXZab3d2TkVqV1Rn" +
                "UWkzOFBYYW8zK2pTRXc0c1E9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "akNDQXVxZ0F3SUJBZ0lVYjlXK0tkMWJYUUxQY2VacmxyMk9JbzczQnNzd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZd3hO" +
                "VEF6QmdOVkJBTVRMRk53YjJ4bFkyNWxJSFJsWTJodWFXTnJaU0I2WVhKcGVtVnVhU0J6Y0hKaGRtTmxJR1JoYm1VZ1JVVlVN" +
                "UXN3Q1FZRFZRUUdFd0pEV2pFdE1Dc0dBMVVFQ2d3a1IyVnVaWExEb1d4dXc2MGdabWx1WVc3RWpXN0RyU0RGbVdWa2FYUmxi" +
                "SE4wZHNPdE1SY3dGUVlEVlFSaERBNU9WRkpEV2kwM01qQTRNREEwTXpDQ0FTSXdEUVlKS29aSWh2Y05BUUVCQlFBRGdnRVBB" +
                "RENDQVFvQ2dnRUJBTFp1RDJEK2VPQUZPS0FhVEhoOGVBZXdSV2ZUT0EzNGxKVklDYzlOQ2lLcFZ5REtuV3paNnJySUs1K2JH" +
                "S3pJVmlYUHlJclQydmExcUE1SzBPdHVrb3lRUlVaTzdTMWpBTEQ0US8vZlBNdmYxOFBhRFNaYlFTMUhhd3FHc0lhZkdnUGZ5" +
                "eXNMVENJMFVweFlEbWlwaTJzd0J5eXNEbW4zOVZVSVdsS3d1MGplZ3c1SFAyVEx2a0RDcmxkTHZQa0RLR3FpSXFpQ2pXRTEy" +
                "MjlvVHZlZ3BnQ3p6WFk5Mms1aExYMUlSZFJUOHpzWEtmNFNRSTYxV09NT05vYUJVYmU0b05pa3VicWVIZGdvV2hCakJwcjUv" +
                "VDd6a3J4Q3ZJNGZpbXZJb1BXMmdRU3Q5QjU0bjU0ZEtHWUhOM2QyeEJwcFBxZ0p2VWJQdWM2NHRSU3B2Zmo3SktVQ0F3RUFB" +
                "YU9CbVRDQmxqQU9CZ05WSFE4QkFmOEVCQU1DQmVBd0NRWURWUjBUQkFJd0FEQWRCZ05WSFE0RUZnUVU1clFhbUJvTy8wVE5F" +
                "dnovbzI3SjJFYVFid2N3SHdZRFZSMGpCQmd3Rm9BVU9EOHE3RHdUdnVEL3NXWDNIWDV6cFR6WmtKQXdIUVlEVlIwbEJCWXdG" +
                "QVlJS3dZQkJRVUhBd1FHQ0NzR0FRVUZCd01DTUJvR0ExVWRJQVFUTUJFd0R3WU5Ld1lCQkFHQnVFZ0tBVWNCQVRBTkJna3Fo" +
                "a2lHOXcwQkFRMEZBQU9DQVFFQU8vVnJEUkRvRGpaaVc1cUxxQm9JUHZsTFpqTEJ0L1BNTjlkajMvRlF4WUhtOW1XTjdvRXJH" +
                "a0pubXlZdkR4Vkpta01kOTVFUzNQUFlIa3hCYmNFM1ZnQlVTT1dPQWZvY2ZGY0F0Mk83bnFKemcyK1dMRmZ5N2wrS2hhNWZ1" +
                "cFVtamZQejJkWGE1MCtudXY5ekU0S0EvaWwyc3RseXZkMmVPSStEMElnem9kcDNyWk9rc3ZjKy96K2hGU3RRQmp4SEJRMTZN" +
                "Nk85QkkyWDVuSm4xVWt2VmFmbFd0TDZzOCtXSnZpV0lFaFhjcko5L2lDWUNwYjUzSkk0SHhLVjFzZXZULzFadVIwR1IxSXBO" +
                "QU9SQlRTam5MQzJBK0lFOE9Vb3loZHRTczNNVm8vQjV4L0daeUhjbkthMVc1eHI5NlZKTlQ2OUZYeFVHSVQvS1BEMVR5T1Vv" +
                "UT09PC93c3NlOkJpbmFyeVNlY3VyaXR5VG9rZW4+PFNpZ25hdHVyZSB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC8w" +
                "OS94bWxkc2lnIyI+CjxTaWduZWRJbmZvPgogIDxDYW5vbmljYWxpemF0aW9uTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3" +
                "dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgPFNpZ25hdHVyZU1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93" +
                "d3cudzMub3JnLzIwMDEvMDQveG1sZHNpZy1tb3JlI3JzYS1zaGEyNTYiLz4KICA8UmVmZXJlbmNlIFVSST0iI0JvZHktNzNl" +
                "MTdkYjktMDViNi00YjRkLThhMmMtOTg2YTYyYmNkZWZiIj4KICAgIDxUcmFuc2Zvcm1zPgogICAgICA8VHJhbnNmb3JtIEFs" +
                "Z29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgICA8L1RyYW5zZm9ybXM+CiAg" +
                "ICA8RGlnZXN0TWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8wNC94bWxlbmMjc2hhMjU2Ii8+CiAg" +
                "ICA8RGlnZXN0VmFsdWU+Wk1vTnVtNFBBdW1BWitoZkVqMUVjeE0xUEpMb2taejZFd002MnpHV1lpdz08L0RpZ2VzdFZhbHVl" +
                "PgogIDwvUmVmZXJlbmNlPgo8L1NpZ25lZEluZm8+CiAgICA8U2lnbmF0dXJlVmFsdWU+ZmVieVQ2eGhRYy9yYWdTM08xWE9R" +
                "RjhmWk1uVHZJMk9RaE82VGtiSG12RTZ5cnhvayt3bEVQRDlSaTliaHVBR1lIWTdrU2lwcm8rS2QzOEUyb1JIZmZQSFBuTkdj" +
                "eU55d2d0SXIrblZCcUxHeWNPM29VbWJGaVNjUFF5OThabExFN0NIdzh3L1U5akJrVlk5UUJHV2xDM0xZeFdpWGJ3MDVTTkFM" +
                "MVpIL0g0Rmw5QnI2c05yRThQSDJYaENaU00rNk5DS1BpSHpxcDFnbTJ2NGRIUDdkc3YrV3VlYWV6V3hJTjFJUVZZK3U1NGNp" +
                "WHVBMkU3SG93ZU1KQUNsWTYrbUM1MWd1WUhPVGEwTHJEK1ZETGFvZ1ZaTGxWSk9OODFDT2lWWXRwNkVuL2w1dmZHT1RURERX" +
                "ZUFoVzFCYWdKUmN2T3U4dU5pSXlNdnBnVVpHdDB0REJBPT08L1NpZ25hdHVyZVZhbHVlPjxLZXlJbmZvPjx3c3NlOlNlY3Vy" +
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
            pg = "NEOVEREN_CERTIFIKAT",
            produkce = "NEOVEREN_CERTIFIKAT",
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
                "akNDQXdLZ0F3SUJBZ0lVTXdpejhBcVRaam5OQy82M2tOcVd0bWtFbU9Jd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dhUXhU" +
                "VEJMQmdOVkJBTWVSQUJPQUVVQVR3QlRBRlFBVWdCRkFDQUFMUUFnQUhBQWJBQmhBSGtBWndCeUFHOEFkUUJ1QUdRQUlBQndB" +
                "SElBYndCekFIUUFjZ0JsQUdRQWFRQWdBRVVBUlFCVU1Rc3dDUVlEVlFRR0V3SkRXakV0TUNzR0ExVUVDZ3drUjJWdVpYTERv" +
                "V3h1dzYwZ1ptbHVZVzdFalc3RHJTREZtV1ZrYVhSbGJITjBkc090TVJjd0ZRWURWUVJoREE1T1ZGSkRXaTAzTWpBNE1EQTBN" +
                "ekNDQVNJd0RRWUpLb1pJaHZjTkFRRUJCUUFEZ2dFUEFEQ0NBUW9DZ2dFQkFLWEZTbUhxN0d4ckhzSE9LNEFodUFQYXRXbS95" +
                "dVJsaElvb0poZ2E4OVNBR1JvbWJja2FZTGdJUis0S0pCZW9pSHovU2RLQ3I1Mm1aTU1qTVFQcHRYR1RJdmVMK2VYK3RzV2F2" +
                "MUFQWXpwU3hIV2d6MUNzN0NMZmUxWEtNaVRhdTJxSmhUV2t3NFQ3a3dxSHNXZzNpajgxRGZKYno5MGtKSENEb0F4U2p1UGlT" +
                "TFlpMUI2dVhsOWd2Y0dZRFF1M29kVGRNREN5Qm1rMVNOMDBVRU54TkVrVkNRN2w4Z3Z5bXdxeStUVW5TVzNuanZlNGtlTksy" +
                "a1dHeGgrTVNEMlZpZVB5RXBTNFBDcTYwSHV2UVdLMjNJdmkvUjZqcjdZZ0ZJU3VJMytydlVkU2MxUmhtbHg0R0twNDhoS1or" +
                "a2tkY2lxay9NdmxEUXphNEZaVHduSVVIMDBDQXdFQUFhT0JtVENCbGpBT0JnTlZIUThCQWY4RUJBTUNCZUF3Q1FZRFZSMFRC" +
                "QUl3QURBZEJnTlZIUTRFRmdRVVYxRlFFWFZXaVM4bHI0QzFpMlZVZ3VoWCtvUXdId1lEVlIwakJCZ3dGb0FVT0Q4cTdEd1R2" +
                "dUQvc1dYM0hYNXpwVHpaa0pBd0hRWURWUjBsQkJZd0ZBWUlLd1lCQlFVSEF3UUdDQ3NHQVFVRkJ3TUNNQm9HQTFVZElBUVRN" +
                "QkV3RHdZTkt3WUJCQUdCdUVnS0FVY0JBVEFOQmdrcWhraUc5dzBCQVEwRkFBT0NBUUVBT1JNYVpwNFRlaWtnbkhQc0hsYWdF" +
                "MThJNkVCbFdBb2tBSk5VSDVVUVljcmdZNVAwYjNZbVBZV0ZLNXY2YWZIL0RKdytMZHFPak1adDBjVjNZZWMxOFRWRm5kY2NC" +
                "Sm4veHBoTHFDaVVjWE1YaFdjRFIwVFh3T3ZrUmI1MEozQWE2OHEvMUZIQS9COUlCUjhKODBrL0puUnNPU3NNSjRzNVVQcDJj" +
                "L082RkV5RXVnRUM3Z09VM2Q3NHZkT1lTYjljczZxOWpYRWVaNGxGNUtOUmlEYTdZSk1VcVQrVTJMc1JEc1lEVXF1MWZMS1NG" +
                "dGw1RllUV054ZjI3ZnR4NGdpRmV0ak9najltRDJ3ZE8rQkVUbUZBd1N1Y0xNWmFlckhwM0QvNGJPVTVnSk1zMmVjRzlKZFkx" +
                "TEgxZ3c0S2FPV0ZXbVpJSi8zSjBZVVZrYWNmcFZQNndnPT08L3dzc2U6QmluYXJ5U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJl" +
                "IHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNpZ25lZEluZm8+CiAgPENhbm9uaWNhbGl6" +
                "YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICA8U2ln" +
                "bmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8wNC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1" +
                "NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIiPgogICAg" +
                "PFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEwL3htbC1l" +
                "eGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3Lncz" +
                "Lm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5aTW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQ" +
                "Skxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+CjwvU2lnbmVkSW5mbz4KICAgIDxTaWdu" +
                "YXR1cmVWYWx1ZT5tekxwc05iNjQ5NTlQN2Y5dGtOM1J5NnFwbUFRRUR1Z3JCbXBVUUlnSU1jRXpYNFNoWHRuRTBWTEF1YmJ1" +
                "YTBuSFA2d1VFZUdERmszb1JYV1JNc2Z0Y1I0MmlpNytqS2ppeUVtdFp3T2FTQ2dERDRYTzJDdUx3OW0wc2JDZ3pvSWJ5Y09s" +
                "Uk51clNNbU85QlM1YmQ3aVEyMWdRNnRjOXBtcmc5K2ZOQUs4QWpDbVRpbmcyeUhEMjN0S0h0OWhyTFlyVDBPL0dRRkV2c3Zk" +
                "TnZxSzgzS05vSjNvVXdxVGVQcXBnVHpTVVU4NFViblJuaVpGcFhwQVBLdkhoMUxFdUljSHZqbXBjdk54MVJJTzRnMGlTMzZC" +
                "REtjL1NSMmVaUnFkbTJWY0J3QmZyL21tS0RscVhIZW5ldXpVelM1YVFZK2dPMzZsbHNqZzRoRGZscjlYVlRKR3c9PTwvU2ln" +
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
            nazev = "synt_given_name",
            popis = "subjekt s givenName (fyzická osoba, bz N2)",
            kotvy = "TEST",
            pg = "NEOVEREN_SUBJEKT",
            produkce = "NEOVEREN_SUBJEKT",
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
                "akNDQXU2Z0F3SUJBZ0lVRUZMYk1CRGlvTXpNUkZkcUJYdlBRVnJSZ3Rnd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2daQXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TVF3d0NnWURWUVFxREFOS1lXNHdnZ0VpTUEwR0NTcUdTSWIzRFFFQkFRVUFB" +
                "NElCRHdBd2dnRUtBb0lCQVFET2NSZ245SkNraFJRRXRZeUdhVnQzdzB3T21JSTVzdDZ5dERFSlU1ZEFSaGIyb0NkajcxcW9z" +
                "SXFlUlZ3KzZRMlkxZk5OcWRYRVhJMWdKVWpuTjRrUDM0R0k1cTR3U3ZqSUdJT1F2aEZzOUR6M2ZDaXFYYVJ1dVVDMFVnOXJy" +
                "TWNTcHNwenFsVWRuOTJQMmU5WDF3WnRveS9sUWRuQUltRWI2OEl6aHNsUWFsL0o4RmM4aDJmQmkvYTZ2bDlrdVNxMm13TzVx" +
                "bW5PZzk2RmV3b3JBK1JXWjVBTG5YNFVvVUZFZ21KeGs5RFNQZ3VBcWhnU04wdzhsNDBSWjRrYnJ5TVplRWpuczU0N29iRG1n" +
                "TXVyRXhEWis0OTBkZUpFYk1TdEQvUHhyQzBLZkNBSngvSHUyVkM5a0x6U09NbkxVWUpCR2dIZG1yUWpPVFgvVUlJa1BkNGJB" +
                "Z01CQUFHamdaa3dnWll3RGdZRFZSMFBBUUgvQkFRREFnWGdNQWtHQTFVZEV3UUNNQUF3SFFZRFZSME9CQllFRkN1STB3MXlm" +
                "MEg4aE9wa3FEWXRSaGM1cFR3RE1COEdBMVVkSXdRWU1CYUFGRGcvS3V3OEU3N2cvN0ZsOXgxK2M2VTgyWkNRTUIwR0ExVWRK" +
                "UVFXTUJRR0NDc0dBUVVGQndNRUJnZ3JCZ0VGQlFjREFqQWFCZ05WSFNBRUV6QVJNQThHRFNzR0FRUUJnYmhJQ2dGSEFRRXdE" +
                "UVlKS29aSWh2Y05BUUVOQlFBRGdnRUJBSTJvS1pZdTFseG12Ui95bDcyV1VpV3VKZFZZQ3BXTnVjMDk5VnJMTEIyaDdDYkpR" +
                "TlFlMHlSTDN1TmhaVTVZYksrYXFPTVIraTlYcGM5QTc1QjFyeEpPVnlBSTFaL3dwL280eFVoQjZqQmY4KzR3NEt0NFZVSHFQ" +
                "SytiWTk2KzNBY1d5N2M5Z3poT3duZklMWFYyWDdJWEdRbjV1N0RDNUFDNC9CYmU1MndwMjhCZXJTdTJGMm1CTHk0d1BpWXZy" +
                "Vk1HUWlUZGxkaHFCeFZNSitidllqc3NLWnJYUENGZ0g4SGJNNzE0RzRNS1NYZlJOVWNoOFk0ZE5LaVFPaTBIZzZCR0JMbktj" +
                "UE42ekl1OVNxbVNtcjQxQTBCK25Qd05wa3NsOUEzTWF5TEQwTkFCZFgwNmpRbWF6WERKU2RtblZRSS9wSlZXSGlnZDJ4b0Fa" +
                "bmxZU0s0PTwvd3NzZTpCaW5hcnlTZWN1cml0eVRva2VuPjxTaWduYXR1cmUgeG1sbnM9Imh0dHA6Ly93d3cudzMub3JnLzIw" +
                "MDAvMDkveG1sZHNpZyMiPgo8U2lnbmVkSW5mbz4KICA8Q2Fub25pY2FsaXphdGlvbk1ldGhvZCBBbGdvcml0aG09Imh0dHA6" +
                "Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1cmVNZXRob2QgQWxnb3JpdGhtPSJodHRw" +
                "Oi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+CiAgPFJlZmVyZW5jZSBVUkk9IiNCb2R5" +
                "LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJjLTk4NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAgICAgPFRyYW5zZm9y" +
                "bSBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAgPC9UcmFuc2Zvcm1z" +
                "PgogICAgPERpZ2VzdE1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZW5jI3NoYTI1NiIv" +
                "PgogICAgPERpZ2VzdFZhbHVlPlpNb051bTRQQXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZaXc9PC9EaWdlc3RW" +
                "YWx1ZT4KICA8L1JlZmVyZW5jZT4KPC9TaWduZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPkMzUGsvTFZPNW16Q01VRDFx" +
                "Q3FDSVlBeEhhWE9SZmY4Q0xoS0didnVYdzM2Q2JJZ1g3NTVsMWVJTHQ5VDN4RFU3eitxaWY3dzRRWENjMk55NngzdEkzc1Vs" +
                "eW13dUpSRFFMS3doYUFsbEEvdXh2eWxNQ1BFTXRDcVEvL3UzeFl3NExqU0llL1Q3QW55d0VVYmNjeVJhbURJenA1a29Lak0x" +
                "QnNxQlhLQks0bmpOaTQvV0ZGMmJqM0JWdkN6NkJXeGJoN1pFUmNmZXRVRE5Nd3dkY1RrZ0VYbWFOT1h3M2x1Wm9Kbm5IaWda" +
                "RGtwdnhqNjhVWmVRSVM4VDNrZTJ1RXNLWDk1NVVZUjExQ2VtcGV2TFBXVCszT3dKMzRRbzFzbkJ5N3d1RVJxTUx1V2pMQTNO" +
                "Qk5MSzJEMjU5V2FLUWFLekQzcTVXaVA0MnQ2dFJKeUFweVNJUT09PC9TaWduYXR1cmVWYWx1ZT48S2V5SW5mbz48d3NzZTpT" +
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
            nazev = "synt_surname",
            popis = "subjekt se surname (fyzická osoba, bz N2)",
            kotvy = "TEST",
            pg = "NEOVEREN_SUBJEKT",
            produkce = "NEOVEREN_SUBJEKT",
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
                "ZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3MteDUwOS10b2tlbi1wcm9maWxlLTEuMCNYNTA5djMiPk1JSUVD" +
                "RENDQXZDZ0F3SUJBZ0lVZkhId3gxOGhrNUFCRFNOdWZOb1loK3lEN0Nnd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2daSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TVE0d0RBWURWUVFFREFWT2IzWmhhekNDQVNJd0RRWUpLb1pJaHZjTkFRRUJC" +
                "UUFEZ2dFUEFEQ0NBUW9DZ2dFQkFOTU9hVUxhMkp6N2FKYWM1c2tWUTVUOHlBLzVPVjJEVUNnOVVpUWRHdlBVdldLQXN2Vm5t" +
                "M3FSeDl5WHlTV29leVp4TDFjM3Jzd29oeitlS3lyRHZIUFdXNUxOVHcyeVozanVScjlhMng2WEdEZnNIK2FzMk5jSFdaOXAv" +
                "T2I5QkJ4YUx2N2N1alUvWi9DU3c0K0dFWURKTzhYMzY1eGxFU1F1TlpPaHpQSW45UmNacjNieVlIUTNpMW01enNoc25HdDFo" +
                "bEVIenlhT2I0WUx0Uk5TZ1RYLzJSekl5L1FySHBzbE51UVRWMnhSZjU3cmh1aHZrcm5oQ3I3OVV0dUN1Nk5vREE2RWlIWmZh" +
                "cTgwWjFlWXBZcDBUMytyaVJKWm1mOEJXY1RaVWFnLzlFb29pNjhiM1ArY3hLY1dGeExiL0tSNS9sRXlIWWtHa2ZRNkNLaS9B" +
                "NTBDQXdFQUFhT0JtVENCbGpBT0JnTlZIUThCQWY4RUJBTUNCZUF3Q1FZRFZSMFRCQUl3QURBZEJnTlZIUTRFRmdRVUhaQkxt" +
                "U0hROWlRM3lSd1AzQ2RSMFkwRVdqNHdId1lEVlIwakJCZ3dGb0FVT0Q4cTdEd1R2dUQvc1dYM0hYNXpwVHpaa0pBd0hRWURW" +
                "UjBsQkJZd0ZBWUlLd1lCQlFVSEF3UUdDQ3NHQVFVRkJ3TUNNQm9HQTFVZElBUVRNQkV3RHdZTkt3WUJCQUdCdUVnS0FVY0JB" +
                "VEFOQmdrcWhraUc5dzBCQVEwRkFBT0NBUUVBYytkWk90WXl1OEhjaXhLbFRHVkIxYmxydjlZYzdhajJQdlZPbzI1OFZDcmhH" +
                "RGtEMjREN2dCaEl2emp1WElOQlV5ZlJhOXlSMlp0cFNwVDYzK3lRRUl6dDI1dWZTMjZXQWlBdTBmcVpJNXFqSGNvbnpnbVlV" +
                "NVYxditrQS9mUGswNG5SVGhoMThhTlRCRStXKyt2bUxZd2hyS1JJQk1odDFrbHgwQ1NTa3VtdElhTGNWN29wb3R0MmNON2Zl" +
                "OTJ4dzJULzgycm00N2ZSM0dXZlRFdElIdWc2N21Ib25LK2lvS2VMMmxCMXlPUzE5TXczQ0szSmRKVUVyWVZRdlJwVVIyRHNO" +
                "cnQ0dGRnbFZmR29YSHhBUzdYQ1lLL2xacm5aM3Q5aU9iVzdBanhRdGp4YVNnUkU1YmtOaHN6cUxjZlFBdFMvRDBiRFE5SEVU" +
                "c292K3g4RlpBPT08L3dzc2U6QmluYXJ5U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9y" +
                "Zy8yMDAwLzA5L3htbGRzaWcjIj4KPFNpZ25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJo" +
                "dHRwOi8vd3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0i" +
                "aHR0cDovL3d3dy53My5vcmcvMjAwMS8wNC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIj" +
                "Qm9keS03M2UxN2RiOS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFu" +
                "c2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNm" +
                "b3Jtcz4KICAgIDxEaWdlc3RNZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEy" +
                "NTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5aTW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGln" +
                "ZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5ES0JIeFJaajRQak5o" +
                "MkdOKzdUcWdjZzdXVmNWRXpSeUpjTzh6OGxXN253YlVuczl3Wld6bTlycGZLZEMxVjJ4WVJOV0syNWk2SFBncWNUaEFlQ05Z" +
                "ZHREcmowRndYNU5iUHZFSTl2L0hYcGwxc2F5cjlIcG1CWlo5anZKamFiQVhKUEFDdjdSaGJBY1BVb2ZRTUdhTWVseHFpQ2dY" +
                "d2lIbU9BVStOUzhwVHZLUDVYdDE3THR1TWxFenhJaDRoN2gwWCtBVkcvUHlLRWd3d1RxNHE5eFpnb1JBWjVIY1h6L28wVnF0" +
                "Wk51bTNsQTRnck5KWDZSbzIzbEpBYU5CUUpiUklQUkJ6TlFsTEc3cHNJNXFWRGpqaGtuVFQwVnNnMEFnZ083ZDMrWG5wZk5R" +
                "R3BvVmRzc2d1eHhKUlBkYkZpUGEvdmVjK2YvYnhkY3BGMzlNZkZwNnc9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdz" +
                "c2U6U2VjdXJpdHlUb2tlblJlZmVyZW5jZSB4bWxucz0iIj48d3NzZTpSZWZlcmVuY2UgVVJJPSIjU2VjdXJpdHlUb2tlbi0y" +
                "MzhlNDM4Ny04YWM0LTQxMTAtOGQ5MS05ODZhNjJiY2EwN2QiIFZhbHVlVHlwZT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5v" +
                "cmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAwNDAxLXdzcy14NTA5LXRva2VuLXByb2ZpbGUtMS4wI1g1MDl2MyIvPjwvd3NzZTpT" +
                "ZWN1cml0eVRva2VuUmVmZXJlbmNlPjwvS2V5SW5mbz48L1NpZ25hdHVyZT48L3dzc2U6U2VjdXJpdHk+PC9zb2FwZW52Okhl" +
                "YWRlcj48c29hcGVudjpCb2R5IHdzdTpJZD0iQm9keS03M2UxN2RiOS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIiPjxl" +
                "ZXQ6T2Rwb3ZlZD48ZWV0OkhsYXZpY2thIHV1aWRfenByYXZ5PSIzM2E0ZGUxOS0wMjg5LTQ3MzQtYTM4ZC1hYThmYzY5OGNj" +
                "ZTUiIGRhdF9wcmlqPSIyMDI2LTEyLTE2VDE1OjE4OjA5KzAxOjAwIi8+PGVldDpQb3R2cnplbmkgcG9rPSJjMDUxNzhiNy02" +
                "MDM5LTQ4OWUtYWQ1Zi05ODZhNjJiYzFiOTEtZmYiIHRlc3Q9InRydWUiLz48L2VldDpPZHBvdmVkPjwvc29hcGVudjpCb2R5" +
                "Pjwvc29hcGVudjpFbnZlbG9wZT4=",
        ),
        Vektor(
            nazev = "synt_pseudonym",
            popis = "subjekt s pseudonym (bz N2)",
            kotvy = "TEST",
            pg = "NEOVEREN_SUBJEKT",
            produkce = "NEOVEREN_SUBJEKT",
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
                "RENDQXV5Z0F3SUJBZ0lVS3J6cGN2M2tuU3Y0d29RU1BsN3F1MnVIUTFnd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZNHhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TVFvd0NBWURWUVJCREFGWU1JSUJJakFOQmdrcWhraUc5dzBCQVFFRkFBT0NB" +
                "UThBTUlJQkNnS0NBUUVBMEtjaVJVVVh0WUxSRFlvR2xaVHdSQ2dOcW5FMGpnZDUwWW5JWXFvd0NiNEZUbmlDN1plNHdTR3JM" +
                "YldxWHBHVSsvNW5vN2tKSjlwZFhvU2ZGdThxclUxNW9HeGNJWUFVeEhCSjlKQ2x3aXp6Tk5CVzRiUFJiZ084Vm40RmkyVWZL" +
                "QjB4M09sWnh5UXJTSXpvNnhEdFZMd0ZWbStTYUF1ODdZMDRTZVpNUUI3b3pUNk0rMHdneGE0Ykxlc2dkbzBYUnhBUnduTmRZ" +
                "MG5oeG9PYzhKUEdGRHdQOFk0ZGtGQ2Jmd2g5SjVZejd6NXcrRmlEZndmTFhoR2tMUlNKNEZORXFUZzd0OEpmb2xIdE1kVENz" +
                "YzhZTU9QSGwvMEhyMmRkVXZDMzBocmd6RWNETVdFZXU3aDJhcy9Dc2ZKTnFUS2xRSHU3STNicXNacnR0LytSWFhJSU5RSURB" +
                "UUFCbzRHWk1JR1dNQTRHQTFVZER3RUIvd1FFQXdJRjREQUpCZ05WSFJNRUFqQUFNQjBHQTFVZERnUVdCQlIzVnRnUWRPTjcx" +
                "WVZCZk1Rd2lDRzVqMHBuTlRBZkJnTlZIU01FR0RBV2dCUTRQeXJzUEJPKzRQK3haZmNkZm5PbFBObVFrREFkQmdOVkhTVUVG" +
                "akFVQmdnckJnRUZCUWNEQkFZSUt3WUJCUVVIQXdJd0dnWURWUjBnQkJNd0VUQVBCZzByQmdFRUFZRzRTQW9CUndFQk1BMEdD" +
                "U3FHU0liM0RRRUJEUVVBQTRJQkFRQWIyeW9sQ2hoakg2OWI0ZVlicE4zK0pjYUk4ck5ueU5HeWVHcjJpK3BoSHcxT29yZlor" +
                "ck5UU3gvMEhna1FQMCt1aE5EWHlqbFJ5bWN2SFZqMlBLdi91QUtpNm14NkNQQmU2R0xUQ3FPOHNZTGVobzVZM2dTMk9Xakd6" +
                "NHpheUc5RmJMaUVFNExWZ2lXZFlrUUhuQ2F1WnRtTVh2cjdSdG9nSjhTR3VPcGNBczdEaUZXMjkyQnVESkhFcUIza3Q0TEtw" +
                "ZzJ2UC9NTHdlY291ZkZKd3hOSThqZllqMHFuOFJmbXpTWUp1bWg0bmhVRHFvK29WSXVYU3NwcjlQSFVzMFl6MkExRlZQSk9o" +
                "NDV0VUt4WUpWSGVNblZoQ01WZVhMYi9KVldTNWc0dXpXYXNobWxnYTNrS2ROeVU3Y0h6VUpPV2pxb2lYNXg2ek9BaFMzUWE3" +
                "d3MyPC93c3NlOkJpbmFyeVNlY3VyaXR5VG9rZW4+PFNpZ25hdHVyZSB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC8w" +
                "OS94bWxkc2lnIyI+CjxTaWduZWRJbmZvPgogIDxDYW5vbmljYWxpemF0aW9uTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3" +
                "dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgPFNpZ25hdHVyZU1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93" +
                "d3cudzMub3JnLzIwMDEvMDQveG1sZHNpZy1tb3JlI3JzYS1zaGEyNTYiLz4KICA8UmVmZXJlbmNlIFVSST0iI0JvZHktNzNl" +
                "MTdkYjktMDViNi00YjRkLThhMmMtOTg2YTYyYmNkZWZiIj4KICAgIDxUcmFuc2Zvcm1zPgogICAgICA8VHJhbnNmb3JtIEFs" +
                "Z29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8xMC94bWwtZXhjLWMxNG4jIi8+CiAgICA8L1RyYW5zZm9ybXM+CiAg" +
                "ICA8RGlnZXN0TWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8wNC94bWxlbmMjc2hhMjU2Ii8+CiAg" +
                "ICA8RGlnZXN0VmFsdWU+Wk1vTnVtNFBBdW1BWitoZkVqMUVjeE0xUEpMb2taejZFd002MnpHV1lpdz08L0RpZ2VzdFZhbHVl" +
                "PgogIDwvUmVmZXJlbmNlPgo8L1NpZ25lZEluZm8+CiAgICA8U2lnbmF0dXJlVmFsdWU+ZFgvY1hoOUVZajU3NU1kTjc5aUpH" +
                "Zmd5cUZtcEpwVDFkZTl6dklOYkNYV3BaUEVSZkJJMGtkMis1NTNJQ3hYWDFrc0FGdnd2eVFBdXlKaXA5ZmxraXptQ05OWkd0" +
                "VjliTEtOTHJPYlhpSGhJV1VSd0I2TFppSjhnOUJCdWZOdUhMeTF2Nit4UzRkUzlyWGM3YjNRbFFJbitua2lLQVlQM0dPaitV" +
                "eFJ0cUdSOGp0T0ZkRFRCWXFYQ0tIQ2VFbmpJME1vUEZ0R200M01xU3dkRkhNT0JBSjVNdFpnemlyWmdFeE1RTUFFODNPb3oz" +
                "Z2JOc2VWNnlrTm11N3lKK1Q1VXliMlpCZEhzNjFXbHE2TmsvdGxtRmllbjJoelh3OGhPUjV3OXRzS0pvalpUYTkrMHNDRis2" +
                "Wm0xZnZZSi9pM0h2cDdmRjU3M1RhNWNNRU5qcEw1eVlRPT08L1NpZ25hdHVyZVZhbHVlPjxLZXlJbmZvPjx3c3NlOlNlY3Vy" +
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
                "RENDQXVDZ0F3SUJBZ0lVUkV2NzRNYWFKaTkrV1lFcXMrbWZWMVRXUTIwd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFz" +
                "VFlMRkQ4YjZjeko4ZGZ2aDJ0T2daa00zelN4VGxpYmIrVHUyRWROTFAvUmZCNUNNWnNNL0IyVzlWY3FxTWp6dVdGRjJ0eGhF" +
                "dmZqVFZQbUxNVzY4VmFtQ2pkcmRPZXBYWFVrZk03dXZOMS85VThsNHBTaU50RDFWckV6c2NoUlNEQUNxSnlsekpVUkNGcXpJ" +
                "Q1FMSTFiR1QvVXhWZVk4eVlLWXluZ1RyOXlqdUdncDVKK1FUZkVxY2dnZlBqMDltRjQ4ZHV1eDVFOUY0d1BkVG5ZSDVPZjAy" +
                "eHdRZkdzVk91Z0JqYWlBdktUQUtKNDlzS0QzY1ZST3JPMnlZQ1dLSVVuZGp4YUNiQUE1YTM0enByYUthOStTK242WFVxREhp" +
                "RFJBb1d3ZGlSdEJlajYyRzJrTkRRckJiMDhuVnZtcktDYXNtY3N2ekJtS2RQdS9ob0thbFFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUWl6UDJ3N2JqZmVsTnhCa0tTcGxZNlBpTnQr" +
                "ekFmQmdOVkhTTUVHREFXZ0JRNFB5cnNQQk8rNFAreFpmY2Rmbk9sUE5tUWtEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFCYzkzTm1EcDdDSjkzSURJUjdyckdFeUZxZDlta0ZCazRGTUFZZ003bENMejEzN3oybkk2ODVZWFlEY0tPVTF3YXRz" +
                "bW1CRldrTTFUZUtkMTljNm1YSXRmRHkweXZPSC9JWU91UzFlbGtQOUIwczFTcDNHTk9jZ2tnY0ZiUFg4QmQvNVRsamcyMWUw" +
                "TDJ1bWcxRnd3WUdkQytDVXBhcHI4YXczdmlvazJkTVdBY01LMFlkbHZnaHM3ODFrc1RpeUpqK2Rrd2NmQWpQc3BJR1QzemhV" +
                "UjJKcDdPUEYwVVpDNXpKWkRLZUlHcEhxOE1rWjVLZERuQmsvcm1qN0MybUFZaTJxYXpadlNlL0x1Nlo4ZGMyYjJBRmNBeXRV" +
                "NndjYkNNR09keVpaWEtuUTBZN3Y1Wk91S3U2ZGRSeE14dHEwNmhHZ1hlUE92UmxnTThsaENBMWFOSEc8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5OeWN0UFRocis0a2RtWXNRVGczZkVtbjY0dUxGK0h6V25aSE5z" +
                "aVdpaHhNM0IvQmkxeTNYZGVFK3J5NEZsZEM2eW5UUVFCYnAxZHRNdVRhUGJKWDVHU3E4aFdyZFQ2NmRReTBnM2JQUFV3bGZX" +
                "MnlEU0JoaGVoWTN3cWdiS05jMmUzL0hiS0JONUZDWTBIZkM0L09ia1ZHZHQ4YjhQNHJ5K1BkK1QvWGJOVXJVRUgzNlFzYnBz" +
                "d2ZnM0o5aTRtcDJmd2VtZnk4cWhTcE1GcFJac3ZvS3Y3VWw0ZEFBTzJzL2xsT0dBVzBzMGJ5K2lyNTJSSDllZGFWZEZUMGo1" +
                "T0wxZFl1U3NGSmpUWjV0Rmt5N0lTekh2M3pxSklEQW5KZDVjYlNEdVA1Z3FVQkpOSUNpa2FOUThWb2FDVlFvaTQ0Rm1nbXAv" +
                "SkJJdDlLOHpLcEZVU3FZUGc9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "RENDQXQ2Z0F3SUJBZ0lVVmFJOSsxVC9acUFOazYzL2lmUlVpcTUranFFd0N3WUpLb1pJaHZjTkFRRU5NRTB4SERBYUJnTlZC" +
                "QU1NRTFSRlUxUWdTUzVEUVNCUWRXSnNhV01nUTBFeEN6QUpCZ05WQkFZVEFrTmFNU0F3SGdZRFZRUUtEQmRUV1U1VVJWUkpR" +
                "MHRaSU9LQWt5QnFaVzRnZEdWemREQWVGdzB5TmpBMk1EZ3hOREU0TURsYUZ3MHlOekEyTURneE5ERTRNRGxhTUlHQ01Tc3dL" +
                "UVlEVlFRRERDSk9SVTlUVkZKRklDMGdjR3hoZVdkeWIzVnVaQ0J3Y205emRISmxaR2tnUlVWVU1Rc3dDUVlEVlFRR0V3SkRX" +
                "akV0TUNzR0ExVUVDZ3drUjJWdVpYTERvV3h1dzYwZ1ptbHVZVzdFalc3RHJTREZtV1ZrYVhSbGJITjBkc090TVJjd0ZRWURW" +
                "UVJoREE1T1ZGSkRXaTAzTWpBNE1EQTBNekNDQVNJd0RRWUpLb1pJaHZjTkFRRUJCUUFEZ2dFUEFEQ0NBUW9DZ2dFQkFKMk5w" +
                "U04yRmZyM21NdU43aXNRMURCY09sengreCt4VkF6aTlUTjBmdENJc3AwK1FjZkh4WHp4eGM5OW9NQUM4YnErY1Bta29ZMXVX" +
                "bGJqWDFvb0VXK3IwcFpTeU1GM3BWRTRRb3p1aXVla3VzUmUvOTVjK1dtNnRkOFpDSzhqMGVFTit4YURwWW12djI2QXRNWUU4" +
                "U011YVkyeWhLUE5OSUhjb3J2dlU1ZmlXN2d3cVBtcHI5ZXUzVzZkZ1AycVh0bkdrVmx5djQvOWNTSmtXektReEcvTHJaQ1dV" +
                "Y1lhLzVzNU5GZEQ2SVIvcExKbGNRTEwxZXZJbW1TVSt6dFBUVFpOUWRHNWs2eHMrSFBuU3pFRXM5NXJrbWkrUFRNaUpBVnFX" +
                "L2J5QUZIMHlJRi9xY0JvVWh4Wjl1MVc5T0llS0JOZitKSmdUSTFCcnZ6MXA4U01pUVVDQXdFQUFhT0JtVENCbGpBT0JnTlZI" +
                "UThCQWY4RUJBTUNCZUF3Q1FZRFZSMFRCQUl3QURBZEJnTlZIUTRFRmdRVWd5SHBwejE5ektzSUJrems2cWI1Ym0rS2hMd3dI" +
                "d1lEVlIwakJCZ3dGb0FVT0Q4cTdEd1R2dUQvc1dYM0hYNXpwVHpaa0pBd0hRWURWUjBsQkJZd0ZBWUlLd1lCQlFVSEF3UUdD" +
                "Q3NHQVFVRkJ3TUNNQm9HQTFVZElBUVRNQkV3RHdZTkt3WUJCQUdCdUVnS0FVY0JBVEFMQmdrcWhraUc5dzBCQVEwRGdnRUJB" +
                "QzQ1LzNSSERGU1hvT0VVQ3VDZnpjN2d1SkdZd29QdzhNcnd4VVF1b25JeDd5U3VNUGpzTW1teXlwbmtxelk3S1pXMy9MRHFy" +
                "dDBaK2k2Y1RzZmlmTjBqeWFycVEvcDRhb1ZmQWpLbFZvT3pyNXlCeXRlRWlVSXI4TkwzdG9wQVdzM1JMRHptYWRkZW9sMGpF" +
                "TDBQOEkwR290dkdMTy84SHZ4ajRseVg5SzcwN2c5TDZ1ZEt5S2x3cytpUFJUS1ZLc2tmNXRpOFlyTG5sd0M0a1d2TVZuUS9J" +
                "WnBEV3k2c2Q0OUVNTVF5aUIyTWhRZW9tdlIyVktMTVNLMFdyR2RoMnY1bUJuaUFER002cm5Rb1J6Q0wzajZFeTlpUnQxdVN3" +
                "cVlhRkY4ZVJRSCtvRk9UWFBaT2llMnhGLzM2MUJ1MTAvL2k2dWZ0NUdSUkpsZDk2U2pqaVFvPTwvd3NzZTpCaW5hcnlTZWN1" +
                "cml0eVRva2VuPjxTaWduYXR1cmUgeG1sbnM9Imh0dHA6Ly93d3cudzMub3JnLzIwMDAvMDkveG1sZHNpZyMiPgo8U2lnbmVk" +
                "SW5mbz4KICA8Q2Fub25pY2FsaXphdGlvbk1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1s" +
                "LWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1cmVNZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3ht" +
                "bGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+CiAgPFJlZmVyZW5jZSBVUkk9IiNCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJj" +
                "LTk4NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAgICAgPFRyYW5zZm9ybSBBbGdvcml0aG09Imh0dHA6Ly93d3cu" +
                "dzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAgPC9UcmFuc2Zvcm1zPgogICAgPERpZ2VzdE1ldGhvZCBBbGdv" +
                "cml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZW5jI3NoYTI1NiIvPgogICAgPERpZ2VzdFZhbHVlPlpNb051" +
                "bTRQQXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZaXc9PC9EaWdlc3RWYWx1ZT4KICA8L1JlZmVyZW5jZT4KPC9T" +
                "aWduZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPldFMGFBSXFlRlZFaFpUY09UYU50ZFVhNU9UZHUvSE43YVVzMk0vWE1x" +
                "STVDRkl5MUFGU2ZTRGNFTVpXVGF6YS8zY0o3cFd6NTY3N1hTVFJ6LzliaFdENCswekkzNkJVL1NMS1EyVUl4UUs1L3FuNk9o" +
                "dWExdlFsWGRhWlQzYmY4SnFDbU5ZSlpLcEZXZ1NDK3V1aC9WMmhaQk1YVVViWVV4c3hOMEtkeC80c1dtLy9memMxM2QvTTI4" +
                "VHh2QzVsdHZBT1M4Rm5FcFo2MVJmT29tTDZvY28vczRobjZleXhWbVRqbkgxc0p2RXQzMTJUd3dqc3VRbUhIRnN6V2ZkaGQ4" +
                "d2YzYUFDVHUxY2R3RGVLNWtlSkg4NEpaZk00Vnp0SGIwZzV1ckpvenJFS3ZaZFR3K0Q2RTVuWFpBRUw3U042Z2FmczI2ME9M" +
                "VEVtREZSZVc0WjVQUT09PC9TaWduYXR1cmVWYWx1ZT48S2V5SW5mbz48d3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlIHht" +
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
                "RENDQXVDZ0F3SUJBZ0lVZktpektWQmsrTTJCZEtEY0E1RDhRREx5TGlrd0RRWUpLb1pJaHZjTkFRRU5NQUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFu" +
                "cjgxVm9ueTAvRzRnbjN1T3ZMc1hqT1E2SnRwQk93WkNwNnU4cStWNkVYaEJUVm1aeExJTjVuNTJTdGZFVm5YN0JjcSs4Q3Vu" +
                "V2cxUWdCVG5EOE4ycFhxaFVBbDE2d3docjZibzAvNGpZbnpNYnlmUmh0UmF5d0xoRE5rdm9SREJzcklKRDd6SCs1YzB4WGY2" +
                "K3BaM0VWdjJySEkwZzJTa3VPc3lRazgvalViL1oyMmVRVjAzSE9kclIvdWNMNndWM1FCaCtWTWZxYlVrSmZPVzJKdEo5c0Rh" +
                "MVdQbFp1anBTRktpdHRJYkxaWFdNZ2RMQnlDenpOdmhqN1g4YktrbjJoVCtucVJrVEZEbVVNOXF1ZDF5aU1tOHFPNzdveStj" +
                "VHhPMm9zUXhtUFdxK01BaVU5TU1jU1dON2hhbkZGK1BqRTQ3ckhncDY5Q0lxYTh1L3lyR1FJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCVFlYMjluUENUbXErb3l2Q05LblFLT2tuTUtI" +
                "ekFmQmdOVkhTTUVHREFXZ0JRNFB5cnNQQk8rNFAreFpmY2Rmbk9sUE5tUWtEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRUQUFB" +
                "NElCQVFBM3RpcHNqNUQxVnIwbTVIUzZqbkdvdFEwUlRqVWdtQ01qK1Zma09YY1l6NEpvVG80VkVKUW9vK3lvd3l2em82Q05o" +
                "WjRiNm1oYXhLUWY3UjJQM1V4c1N6YVc3K2hEdlVsbURzRTZIMloyTW1SRU1OOCt1bmZnOFA3M28vQXB5VFdTdjNxUkNDUSt4" +
                "SThEUzUxaTdTODJnODFEdjd3eVR4eTZvR29MTG03cGtvb3Q1Z3VkTi83V3BBYkkvR1ZvamhHU29xOU5yQjRHSFlVekVDaXFJ" +
                "NmliNTdhL3M5cEtDNVE0ZWRBR3FYTXR5Vm0yYVZVTW1QUnFmbm55ZFFyVUF0SVJUd1R6ZUVFK3M5dHo3bytRV2xrSi9tMWtP" +
                "RndVdnRzTHhVTG1xNytsZ05VbXdqUDB0MHdybUhyenJmNXJrcktEeTllOWsvVUNYN1hlYlJoRWxiYXA8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5FeFJhMS95dTNHcnZOeEduamRtcWNvSVpYTjlxM0NIWDNBSEdy" +
                "aDNPdERyd0krUyt2OVVGYm1VdUhVM3ByMGs3dndsL2tFbjBYbTJSTzBQTlNZd093LzRPdHRPMUs4VjhMbFdlYkdjTlBna0NT" +
                "ZVYwUVRWSXRMUit4VlVyb1p5VzBkQzJxZU1uRHhQRnJaeFlPcjNqcmR0aEZGNW1MOEhac1BqUjBoL3FZVWZCUXl1dkxkNzhB" +
                "WllLM2xRWlFKWGdNM056RDFvdWtxcTQzUEE1VXBsQm9yRUtTc2E4Ylg3WG1uZVpEei82S1JzTU5ZVGprL05WeUVmR3llZnhw" +
                "T3o4b0lTdlFFNCtiYmI1ZDNqckJ0UGJsM0w1WVkzK3FVN1R6VWxPWWdKT3VKaTM1WnI2NkI5OWlUeWMzUlc5ZFp2RzkvUEZW" +
                "NERIcjZRSDhwR3ladGxOc0E9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
            pg = "NEOVEREN_CERTIFIKAT",
            produkce = "NEOVEREN_CERTIFIKAT",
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
                "akNDQXVDZ0F3SUJBZ0lVUHdsNkVyYjF4NGt6QTNZY0VRMS9LckFWaGI0d0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFr" +
                "T09mQzdMemtUdkZZK3dZWDdPOGswVUUrMUxrb3o5djZLMWZaSTNoUndUU1IxTURNNVY1VHR4dGFlZDRKdFRmWVVqclZZYlZX" +
                "V096b0JIa2dsdDY0Q1VVS1I1T3RUNWNOWVZYYlVSRTI5M2NGc2JVQkZiblZWWXNkaGpOazVVQjhuU2dlc0w1OWhPMjJiQjgw" +
                "WE9hV0RjS1lUb1UrYysrNndudDdaWWUrQ2tDNTdkZlgvTnZ4bEhyeUhtdVprOFE3aWVIMlMzby8rcGptSVJERUtRdEdLckFV" +
                "ejNGRWpYbGduNmFkcWZHK3ZCVDkrTnp2b1FOclByanN6ZkZOaThuMjVHZ3F5Z2s1RzM2MEJlenE4Z0lESWdEdzNhU3dkY1BO" +
                "QUN1YnhFeHBkYzRCQktBOG5rVWQxcjN1R3ltdllSblNuU0RETDIzWVROaS8yZFVia1VzRHdJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUzBtcTdjb0RmM0k3THFjcHVKWHVxZThSL081" +
                "REFmQmdOVkhTTUVHREFXZ0JRNFB5cnNQQk8rNFAreFpmY2Rmbk9sUE5tUWtEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUFzR0NTcUdTSWIzRFFFQkRRT0NB" +
                "UUVBTXlac3ppRHl2aFVwQ3RWOVdIMXZMdHZhcm13WUkrUzdOSHNiQXp1OWxqdGFNK2M0UzFuY2wrYksvY1kySHVMZDhBNFJq" +
                "RktWejBUZEhNSVp5QnpKdUZRQnNIelpqTGhKci9nMUsybytLVjZHZk1ZSlFxeU14bDNRNVBRYkFKN0ZYcnJ0K2lsZmhjYXR0" +
                "cVliOWpzbUlGbUIwVStXa2hCYU9Pc3lpKy83cDZRV1dvOFdseGcwSWVvdzlNR0NZYkxKdmdZZTdvcGRsSWptQnRtQ1dDdDkv" +
                "R2NYMzhCTDlzMGUrRmVPT2RmVmtLczVSYTJxVjV1YzVMUkdDbDlnVEl3YkMvMkMwT3lHdGRkekdRT0dHVXFYY2NOZEEzRWg3" +
                "K0JHL0xzdXVTLzdKcktyak5CQU1OUUg4SGZ0WnJ6eHloZEN6Q1VnVkFpS09YbGI3cW4xbG4vV0hRPT08L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5a" +
                "TW9OdW00UEF1bUFaK2hmRWoxRWN4TTFQSkxva1p6NkV3TTYyekdXWWl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5Jb2k0MFlwWjJ0YTVTSG1kcDMxenN0VFJ2WWdqaVJ6L1FsRklF" +
                "cmxneW5SclphS0hUb0daVFJIVW1VQmQ2YjFmZkhHaVdkRjhiUnVKVVdaTGRvSGZKcG1EWW0wTWJsS2V5aWttL1BqamoybFN3" +
                "WFlCbGdaeHRVWXBLTGNKd0xwcmFjU3BPcDFNNnh2ZFV6a3BGS3FKU3dUbHNpUjdWK0xBMUJXL1lyOWJVTmtuMXYzUVhkUmF0" +
                "TktLalV2Rzcxb3E1SklPSUQwSkFQejhQZWpBRDRWMmNTdEJQWGE1a3MxdFNkQ0FzdTNRTDhiZ0dHdmNWRWZsRUd3YkNPdzNn" +
                "WHB5aW1lclZMVytUWS93ODduSmVCTnNBdUp5K040SXZFWll6VHpFa1V2eEZqZ3VWWERDRmVPaUtCUVZyMWVpcnZIVmZsV3dq" +
                "WTFPREhEM2JOdXd6QmJtN3c9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "RENDQXVDZ0F3SUJBZ0lVZFNTbUVmNTRUdzE3SU9WNGdHamt5TjE2aEljd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkyTVRJeE5qRTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUF1" +
                "NXJSaENjOEVSbG4xek5GNmcwb2JyOGVLZ28vTEkzWWpMY1duaEFYVW9rSXd4Qk1QSWRwczBsVGpYdWdZU1k4bFBSM01MYWxa" +
                "UDB2SWs3MDcyRS9pcnpibzRzV2dGRTNsOWwrV01vZTAweXRwbktGTVVtVlpZd04vMmJlSFd2VFVTc0FVYXhnN3VQemozNzhy" +
                "QkhWN0hKUk1ydE9DRDAwSlFGS2tyaXZzbEZQMEFXd1NNQVQ5ZzRsWWlqNEhjbXlWWHpnZHUvWUpIVGc4SDgyVm11Z0t2NDRS" +
                "dktYUVpZc09PYjFXRitiUzF4SmV0UHR2T0xOYm9HYXU1bjc4MlRLZEFHSjNnY2pGdkRnOWVyb0Y2aEVnYjRHSnArTHZTNkNM" +
                "Um9iSWpoSlltc2JiRVRGK0M5dW96WnJUeVVZNUlxLy9HR2lpeTlpSEdwQXlEVEFGMk01SHdJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCVCswQjBMSU1FWDhWK3lLcmxHeUFJeFFYTFpy" +
                "akFmQmdOVkhTTUVHREFXZ0JRNFB5cnNQQk8rNFAreFpmY2Rmbk9sUE5tUWtEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFCT2pzRGJranZaTnczTCtzNlhCSWtnVjJadUpmVkxHOXZXck9WN3ZENXlUMSs3eEtKUjJRa2JhMW9JbGZvNnMrdFdn" +
                "QTcwcEkzbmhkSE0zWjFtRHpmQkg2a0V6OE1xQm5sb1dMb0JvWGo4S0h0bGlCdnpkaHdyeEhBeFROcmcvM0I0WWNxdUZSeFdV" +
                "cXFXOHo1UmdKWS9URWRjYmNqcDNFTXJKTjZIYzZGNUlJYzgvUzhOY3kzSjNzYlhjTGJSb0h3OXFmeWZPejRrQTlOdlc3SGVa" +
                "aFc2Ukpna09lMnNlVGNLRTEzTnNiWUtGTWZ0RVZnSkpXMGpNZmhBUCtqb3ZXRmpGQ2hzTlNpMmJkUUxDQndlS2k3RXVhK2ZB" +
                "MTZoVWQwVlVmS3YwMzhjSUduUjlETm1yVUpHdTlPdW10aDJrR1dqU3h5dTV0WmxSb1NVUWxvVzBKeXo8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT51" +
                "SklPTEljd0VIeGRlTUlrUi9BY1RvQS9nTlNEUjJrV2JWY1d2ZEVPRTZ3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5pS0I2UndGb29NaVVKT0E3UGsxdENFNTFDemFJTHBZNmJTWXlC" +
                "cWltOFM4MjRWZ3J4NmJCTWhOZ1Z3akVGQVRNckJvcmQ3NmsrVElBS0JwUjlvVXljdE9CQ1BzWVpnQmRwakNUa3RlTlBZYlQ2" +
                "cU9FQzBlcEJQVkVzVEl5NjQwL2I4dzZ2N1h4b1cvZHlLUmNScGFEeGxDZDRLMnRnUTZQTHBMYkRXbTJzMDR4VlZobEUzUzRS" +
                "MXhOVWdnV0pORVM2OTJDMDN6UGxhY0cwSXAyaEIyNmNuVU1RdlkyQUpCUnBway9QNmJmblZWQjZ4WFNwaExMaFJJRHJkYVFT" +
                "UmtSeU56TENremZXNzNmSjVEdmJRTksyYlphL0U2Z29Jd1J5V1lTUHV5TUJvQUtRWjVsbnRsMnhHQ0x4dWVqamxhekpVVmRV" +
                "WUQ1QTlsazFyT1BoY3dhblE9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "RENDQXVDZ0F3SUJBZ0lVUzlZLzRWNkprYWhkeGxadGhvWk9GNmZqczNrd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkyTVRJeE5qRTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFw" +
                "bUIzTE5pWTdJVGh4Ymphc2dVR083b2NwRUtBUllleU5jNkhUWjlFV2JaWTM5aVZJaW9neGdweVp6ZVNKbisvb1krK3pzSG0r" +
                "S2Q2Mmd0THV3K2o1TDhIVGZ1dWhnOXZ2TVlKa21wWlpUb3ZlOUpjOHpSTTNnS0hZajh4ZHluVXI5ckRvZFlqK0RuU3FhTmND" +
                "cENyKzE2bURKTHFSTm5JcmRKRHRUM3didVN6MjFGeC9aR0NkcnVCeDJWNFJtVVhOclAxeEtUaS81VFhjeXpMSGppWFhMMnI1" +
                "QjUxdDIzY2I4ZWQ0TmhHSXVYeE1xWDNtcUlwRWVNemVXRE80S1VhUk5jOWNiUHM5SEhZbUoxTkRXcGhEcnlvRzluS1FwYjJa" +
                "bm9yRktrclFuSlV5NXdQMTIxZDFhbVVlOTF0TW95U1FMdldLWU5oL2g0dXIxMzZrRTQvZndJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCVHE2cDNFWUZQcHNPUzhpR05KSmRvczd0U2h6" +
                "REFmQmdOVkhTTUVHREFXZ0JRNFB5cnNQQk8rNFAreFpmY2Rmbk9sUE5tUWtEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFCQkhkRTNYb2ZJVENVckoyQTgyMzFhNlFLZFY1V3k2UGpXWWJkTnFKQVpHd2ZrVDFRcFVkdFg1RURuOWR5WVZVOVc0" +
                "cmcyRmFBLy8vbXBJaVBMamZ0N3pTMXRPNkJyRHhwZk55YUFBTXFZWXp4R2xkRWJWRkxBd2FWRnowd1M0V2QwVmdFQkc2Z01s" +
                "R2dQbGV1Y3ZaR0hyNWRldytjZEtwSVJZc1ZNQ24yM0RpZmxjUGl6OWpFdHZLbzhqcG9YZWk0MWlPaDViZEJpTzR5bmxhZFdn" +
                "NWdtUVZ6aVFJVHY4Ymk0WEJEaUdiWFFsTlR5ckY0QjBDaERUdEpqMVVzUjZjdTFBd2hqUkYrUkV2b3RJdVV0QnRzYW9nYXNv" +
                "dys2dC9DWTJBWWkvRytvQ1dtNVVFV3JOSGxrOFE2aGRTb2JoaWhwVXpKZzBDVUh3aTRIVzdMVFMvZjY8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5J" +
                "SFN1T3M3NlF4SzlGeUtZdTVmcUhNcUZTN1A5elhZYTVzWEhJVG4yYXZvPTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5lc0VVazlmNXRGU1BGeU9hS2FoUEs0QjAzN0loUDBDSHFPRER3" +
                "RkFiTFk2djloTUJIUDFaK3dXaWx4Qm5TazdESmI5S3h0MURBeTlRcXR0aFBKbUNjTXhDMzNKUU5mcXhrUis5MllrcWg0dW50" +
                "WU1XbVN4eVRlc1J6SGw4a0VHeUhKVE9sUzN0aVdhNVhtV0NnZGhSSG8rY0FSK1ArelBqSGFWd0FwU3BlWCtSc0YvdFFuYlNs" +
                "aWt5T3hjbmszRGM5NXExQ05WdjNOMmYrUCt5SUtGQW1qWnU5UVM2VXJUeTNROTczMDBURjE3VnlUenZ3eERBL2RGZExTZ0dL" +
                "RkVlUGtEZDZTNUM1NzJJS3U4cHN2ZmpkSVpIcis3bzRxeWdSbi93T2Y5a21sY3FWaWJuR2JjczFLS0poQ0U2S25LUXRiNlMy" +
                "bXgyVEt5MXRpNzA4VGxIZHc9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "RENDQXVDZ0F3SUJBZ0lVWEM1dFhobXVaYzg3WGh6WGlaOGZmY09DVHdrd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1USXhOakUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFy" +
                "TDFDV0VWVlNmVTZId21vR0NSSDlNdHBXYXRXUE1BVmxSUmQ1SjRqRHNFWnlJYjdxenYzL0YrYjlJUTQ3ZmRkT1ZGMThvckZ0" +
                "eHk0Z0Nnbm9ueUkybFQzMUs0UER2Q1AzVW9Ca1QrREg3YVNxUnFtZGlLdzkyOXZSeXljbmZ2QWVod2JMb1daN1hTWGI1aTIx" +
                "OHd6VkJvRmllb1hvWTRVQ09pczFGQ21HNjRhaWJiNVhMaVlsSytpVkkrb3hBc0s4WDNReG1jOWNXVXg5bnc0VFphbzAzTjE3" +
                "dTBPYjdldGVReTR1S2hGVnV4ODBnVHhnL1VYaVZGUGJ0OWtXSTlURjN0WHRhMmFtTkJKSVdYSnZ6eWg1Y2ZNMEZ1S280RXha" +
                "RW5ZMHVkSk4wWTVDbldOKzR4VHEvWS9YWFBDODlpY1B5VThmR0owTU0zTjFtbTBWQkNrcVFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUXJCaHFIa1QxemhSWkJrL2s3VHR3d2NnVmNs" +
                "akFmQmdOVkhTTUVHREFXZ0JRNFB5cnNQQk8rNFAreFpmY2Rmbk9sUE5tUWtEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFBWFQrQmlhSjVYY1QxSlNFU0hIQXNJZWdJQW8ybjNSNTE3UjhEN1hLZHU4WnRoblQ2RDZmYWo3UFlGMkI4TSszaFFo" +
                "K0dDZlIxd3pXQWlEZjh5MVZvamhudXVUUGNmOW5YUWNpeWZlempVVVNTcEppNW1VdGVidFAwdWFEa2tpVVJ6bzA5QUFYM2R6" +
                "QUhMWUNLSU9xaUVLZ0xyM3pFb2JPY1hHcmlwZjcweENuZlQ0clJGNk0zSlA0VVYzRWxYM3FPRUxndTJ6M1V3WnhKVHZzRUVT" +
                "VGMrdFpTQ25LMkFlZ1psMERNQkVJSzluenZUUmdiVU1CMmMzc3pXcUhHNTQyQmtqUVAyVUh5R3BPQmR4VllrSVFQSHExS25o" +
                "bzFmNndQdDdaeHlseXFYMzlvSWl2SmUremNOdmlzSSsxalpXZDNKRWc0cTk2enVvK0ZaY3d2UEZDdHg8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5O" +
                "aXM4a0g1a0pISFViWXlQOXJnUjJ0Z3JibHlCSmxkRW9RSms4c1pzYiswPTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5RKzJUSGdLMG9ldWZlWHRJZzltMUFwdFNuWnlIMG16SHRvZ2hR" +
                "V1BVcDg1SEdJdGhFbmJWUFhSYmNHNkl0WmpqWSsrTkVVZmE0TWkvL0R4ek9xbVJ5UE9uNlZkRDFLVkhXdFF3WWNaNWJOOWFL" +
                "MklxVDRNT09JckhuQlBaU2JGd2VqcWo1TmtwRUJkdDJjZmtWU3doSVc5SThxUElNRkhhR1p1TlM5OTFXTzRpTG0rU1dabE4v" +
                "dXFpQkdoQ2xETFp3a3p6QzhMYlJ4cjNoY080cXVqRkVvNmZveXJLRzRuNXhNczZGVGQwNUNzOG50M3UrOUdIK01ZVzBsZ29J" +
                "OXFKMHN2SDhldG9qVHZxellqalhNa3dSdmhHYzc3TEU1TnhRYWZLWXp2aDJ0STREcDNHRE93bUplR1JTZ05jSXFIVWVBeXI3" +
                "dGUxaXlka2VWS0JLazFQd0E9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "RENDQXVDZ0F3SUJBZ0lVUE05azNmenp4Skd6YTNtbHFYWWdDaFBPUFhJd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1USXhOakUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUEx" +
                "ek1sVnZFUXFDWk0xdm8wZlQxZThlV2I5S0dDUFkyYXpkRDZmUGcyVjF4YXRER0hRT1hrWUtJekVGOFE1ZEl5OENpWE9SUHFM" +
                "NUJpTEd4S29YdnFxUkRWS08zWmN2bFlSM2NoN1NaNHNDbGN5UlY0a2xoMWg1ZFA3ZzVCbGhHaTZabndvRnJ6UktVRHhtYU5O" +
                "QmtGekFYdVptZGxsU1pzdkpvajhLL1ptaytkSWoxOHg5amh0M1ZXWkpQL0w4b2RHa3Rrb0Vhd2VrY1VzWndSVE1zdE1McC9v" +
                "d3FJYkhuWE5aeExUSmVBd0tJY0RYTTlYdk1DbXI0eWJlamtJUkdVQjRJb0I3V1Q3Qk1nTmRCZ0VqZnFIRDIyV0tNcllHNUY2" +
                "K290VTcxUklrR0FobXZ3MmFVK0ZrRVc5LzVvdFFWcTQxbzNUc3NHalZURS9vRURjVmdJTXdJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCU21xbVpTaFJSRkozZzZSTEc1c1dUOExEcWRp" +
                "VEFmQmdOVkhTTUVHREFXZ0JRNFB5cnNQQk8rNFAreFpmY2Rmbk9sUE5tUWtEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFBQ0dJRnllbzNnTWZjTHFxSEthQnoxSkhjUU01NitweWFPVFJHZE93Ymg5NnZxbmFXdkRBS2wrYmtlTHBqcjBjWTdy" +
                "UklKYk5Ea1NWOTFIOVNtZS9PcmZmU0FpWDNUWk1seW1PQWc1TDc4YVVsdDBKMDZWeFJjRGxnbzBGVEVhOW1RZGo4T1NMVE1E" +
                "cVM3NXFQekhSMG1lbXZsdXFSamF3Q1lZeTZROU5KcHB3TzZ4cTk3QlZUa1VGZ1VLV2F4ZlM2TlJGZmtKUkh0SU1XWitTcXJy" +
                "TDUza2lTRk9TZXphRWY2U1RGTGFIWDhjSHpvU2tDR3dqc3VPQ3dVZnprM2lGZnJYQzFONk1WY0lOVm1PRlAwbTllWGUwUXRG" +
                "dWx5QXlpTlFuM0Vyc1pnT0Fkb1dSa3U1NkJUczh1c01XOW0rdmNCdjhTRkhZNFpSSWhoRjJ6QXE1cGE8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT52" +
                "d0loVm44VW5vZzliQjRhVXRLZWdLZENYcVNSeTJpRFFSQ0dpRjVLYXdNPTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5zWkNCMXVQN3JOanRyeGI2Yit5b0RaNWNkMWp3QUl3U3hPS1hw" +
                "cFJrMnNEeFFwb1NFUmpIREcvMlJoeVIxQnYyVGNQNzdLNHdiUlV1SmRrR0xhMWFjd1puVm9zQ0ZGcE5sS2hDOW5ZOXNZOGhq" +
                "VUlMRXc0bExMd0xDTTkrT0RBZVVleVdtZ2w3cjJzNmZWcnNsT1h5c0wvSXJxRFNpblBpVXJUWW5GeERVRGRLdHY4bEQ5OWN6" +
                "dzBDbFl1VjNYYWhXa1UwVU56alJEYzdoeEFoT0pQZi9kMGdyTTIxblU3bEpXb2FpQ2g2eHBsbVM4TDB1OWdKcmdHdURZc3gz" +
                "T1FXWk9Eb2hwaWEvV2M3K3E3WksycHRVclJVTW9nREtFdU1HVTlObkxyVThvejV2ZGJQcGx1b1hpRFJSY3M5RnpCRjJ4b3ph" +
                "cTFXb2l6QXNneVh3bXlyMEE9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "RENDQXVDZ0F3SUJBZ0lVZWhoYy9kcWZzYmRpTDE3NmNmcDdCc3FFeTBJd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkyTVRJeE5qRTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUEy" +
                "L09GalR1VitkWm5MMkRKa05aZE5QT3BRYVgrd3Y4L0c1Z1FMcHpCUE5QSnoxaDNMaFhOSk5lOHNUOHpPemhRZUZ5WGlOeG9s" +
                "RG1sdTM2SDZHcFVHaHphSndWemxTQmNOYnNUM2t1Z3V0VnFHT0FqdEVKN2VwZ04wRG5WRGQ1RGxGQnkzUnFnNGwxT2hPZ2ZQ" +
                "cTZWaCtFaU1HL0ZzZjVEZHhJd3RpVTY5VmFzVTVIVDlYd0lVdWd3MXlxc3FReUp4bkROVkRrcnR1N3RDaHlwOFRDMEdVRnNy" +
                "bU5LUmt3MGVFa0JMQnNxUXRRVFlLQitEaWtncGZLRktwWFUycG5NVXhJb2dBbFQxcVZURHdneEpEVXk5R0p6ckpPdjdFYkJm" +
                "aGVvMXRtWkRXOXdyaDA1TVdiYmZCVjd6a3BHMTlZSHNXdXIvcTZpRi9sMDloWUw4VUhLQ3dJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCVE5iUmdqa1FzTGFxZ2xmYk9kMTNaQlVpS2V0" +
                "VEFmQmdOVkhTTUVHREFXZ0JRNFB5cnNQQk8rNFAreFpmY2Rmbk9sUE5tUWtEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFDWVprMjd4bkplc1JwNmU4Rm5BTVNmNkppWkFRRjdCMlRTa3EwSVZvKy9pdnhMUEg2Sy9weWtxRGVGOHA0VXYwWm5y" +
                "S2hvNHhtenJRMGhPYXY2UXRiUzVSaXJ5RXRRZXlac3hLcTdwaHF1NVBmR0hic052c3ZmM0t1aFJTNWJNWG1OcnFIYXdraXpm" +
                "Q2t2ZjRFVUNzeXdQNGluRm0xZEQzdmEzK3c0Y1U4Yk5KS29yRzhuNmtXNUwwSDV3UndhYjRwRHNBK2F5ZUsxRGVqSXVZTFll" +
                "cmlVcmpJYWVvWm9YWUkrTUIyUGE5NDI3Vjk2Y2Y5TGprV3JlRHF3UFMyclhDcXZUd29TdUNFc0xqZGkybUU1U3FoblozdmI3" +
                "OE1tUFAxTkU5UW5acXhNa3ovRjJwUkQwYXk4RmMwZThSYTlSbnNVTXNDS1NQbXcwOUM5eS9nTGtsN2o8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5C" +
                "T2JhVUxIQVBQUW9BWmh3TkkxeEJnOWduMlZZTit5bk5mTkUwZjYxMEhJPTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5JYlB2YTZQZmtPOGdudjNBTlF2SmRxRjlLejlYRGdFYmQ4ZGZt" +
                "NFllTXFLakxrQUpLVW0rcjRyTkV3dGpGVmh6cWh2QlJpdFgzelM2ZENWU3pMUVVBbFNUSFkwK3h0MXR5THZpV00zb0c0c2Yr" +
                "ODF2dWkrdm5PeFVtLzVNczVidUs2NWs5bUdiNmUwK0lWbjdtR0VCTGxYMkpQeER2a2Y1SWorbGlqSnN4T1c1MnkwYkE5OFNs" +
                "M0w3ZFdHbGJrWEhJdHdpUGZVSXlHWlhpa0Z1aGZoYkNMN3IwaGk5NXVJSE9qUlp5amdzcU11YlJ3R1UxN2Y0ZXpFT0lrNWY0" +
                "WVBxS1pPam96SUY0VzBFM1h5NzdqSFMzaDFHSUdjSGRQRWdhNXd1VDZ4cWxiTXRoY05LU2dHc0t3RU04eXczYWlzRElQUUZ2" +
                "OHUzYy9semZMTWdjUk02MkE9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "RENDQXVDZ0F3SUJBZ0lVSExGczJUTkFObWdrQVJZMVdDK0pySGdOTUtRd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUE0" +
                "ZldBeXZJVmFuMS9ySEc2cm9QQzh6dmprYkoyazJCVEV1RHJlQ0ZTYlh5ZGdZV3hCSU5sM1VtakNvYzUyN2diWVJieXp0cWlk" +
                "U1A5Smt0LzJza2N4a0ZrUWo1ZWRDelhZWnpheUVxUzZ4eUVlVk5JTHdPN1N3VkFTM2xDWjdZUkVOdjFOckhobWloUStWMXcy" +
                "cExpZjM4cmlZTHVwR2xUVFA1UVo0WHcrRHVMc1BVTjg0UzBjOHlKSzBKUlduWmMyZ1FmTFVlQ0UrK1VLOTNZU3RBTmc1WlJY" +
                "TzZ4S1lLb1ZzRUdRa2V1ZFhJSVprKzV4anhNTEZmV0hiK2ROd3lENHFoS0NlTVA4UEFjNzVlM21CY2xPN2dzdUUxTjdMOUp1" +
                "STJQL2Y2dm1DU2ZnTzRpdExlR2RjWmFkQVdBUVdrNHNKZTZFQk9ZaXVWZUlHbWgxOFlUeXdJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUVo2QUpnVFNVbEpwL2trNjBocEZ3eFlPM29X" +
                "akFmQmdOVkhTTUVHREFXZ0JRNFB5cnNQQk8rNFAreFpmY2Rmbk9sUE5tUWtEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFDQllSL0tieUp2RTNSV0d0aVpENURzOEpuZlN0c0l2OXB2QzNJRTlmVGlpYmYrUENsT0dBTlUrQ0xFRUFzZjM0WTFm" +
                "eTQyeGQySXUxeGNsZFFMdFdyNU4yN0pOT0YxVXVUQ2pQTUQ3b0M4ZzQ2SFZJRm5nZ1AyNVhjT1c5Zis3dlFwTVJ0UnpzRkNH" +
                "cXE4QjFLeTVicUZ1ZHExRSt6YWNWTjcvNWo0NENXZkJKbUZ4T243WTIxYTRzTmZzanhVdmdOMUJSOFp0MTk0VjQvQyt5cE13" +
                "elZCQ04xTWN5VENkOSs3eThjUUkrNjBPQ3VOYjJYZlFSMkljWEgxN1BPNzRkUktSSXV1Rk1sZW5SUWR3Qk1xRUVnOFRqRm5T" +
                "S0JGUG03dGYzTmF6NlpVVGs0Z01Vdk9HQWFoSENqU01pdE12YUI4Y2ErWWFRR2tVZng2Z1hxdGlCaVg8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT43" +
                "QU9TeVBxWjRGck1qSGwrVHZnditSbHpQMmJBNFBydytrZjA0K2xMRkMwPTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5pdklwYUtsMTI1a3Q1MjlQNVVoRTUzN2RsV1BDMm1nb0YrYlY1" +
                "c1NLTlMrdm1XYkh6RWtOWGJMQjVPTXBBN0k3eTF2d2VvMkl6YVVWMWFXaG5RT3RmVnFSemxtcFhSNGkrSG9lSERXRHJCbHg3" +
                "dWNmcmdGUzZpQnBQTGVZTUxJOEZXeHFUNkhOdVlZVHFPQmtNbDVWeDhaWG9SdzQvNEQ2a2JJYVh2RklzdXlBdXNDNkVidVJ3" +
                "QW9ReWJQYlVWK1hlb0V1TnYrNWtnaGQ3QWtFOXlLSlA2SUFNSGdaUkRINC9sK09HRWgzSW8wMDhHNktoYjM3a3l2Z0RIK01r" +
                "VDdzNHlrNWZzZldIUDJRRkxVajM3MnRRWTRnSm1NaHM2YUhoKzE4dzNWSzBqMHpNTFYwem5EZ1ZhWkIzRlRZUkdYME1aMnAz" +
                "bHF0ZmZ1ZnhNL3QxOFIvNmc9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "RENDQXVDZ0F3SUJBZ0lVVnNsNmF4ZjJQVW1aT1gzbDdLNHVOQ2pJNUdzd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUF1" +
                "Smh3UFlNNVJiMy9UUjVhbzVFUEZKRVdCU3gvOWN4L1hGVnRQbEdGRTdvTCtOR2JEQ25MZ3BNaUZDTitiVU1DaWxCdDJVemVa" +
                "VkZGQ01Mb2JhalZTMlUvOWtKeDV2THJoa3RROUJuZ202MWlIZzArNVYxcDRRTFRwL2pkUVVTL09DeUhBWG1rSlJsNVlUSTlo" +
                "Q1ZzbHd4a0dibzRweUFSQ0NhSGY0elZzK0hDOEI0cHpSdFB3MXE1TjdZdXVCcldCZjR4OGVwczFITDVlU2lad05ZbnhueUM2" +
                "a05aTUw3WTV4Mmw2alg0TkFyaUlUMHpGZUtwTlFGUjNoV2Y0NnJHYS9pNWRId0ppcHVjc0xxTkU0STlmRU1aeWRDaWxZS0Rl" +
                "NHdlWnliUjkvOE0rN09xZ1FvTjFMYXZXeTBoc0ppVk9KK2tYTFhwd1VHTXNnRUxTaC8xcXdJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCU0F0OE8rejFIRG1hdmRlZzlRWFJTN2Z6WTFE" +
                "VEFmQmdOVkhTTUVHREFXZ0JRNFB5cnNQQk8rNFAreFpmY2Rmbk9sUE5tUWtEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFCT3F3bkdoS2JXMEw4SWY2bnpSMENzNi85MmtLNmpXMHpubThDTEo4WHU0YzR0cEZQVWY2UXpOeG1XbmdDOElqUEdQ" +
                "Smk2dkxnazk1NXlmTk9sd1NsMjZzbm1mbWJmZDgzUHd2T001QVlDajV0YitNWVFwdVNQbUdVakt5SzJUOURvdWNJZE5qb1hl" +
                "RGh3cDRLcU5sd0lJcXJLUlk5MlF3Y2RGaHQvS0ZxNEZ0ODYrdjdwakpEOEtRM2FFc3A2cW9QWnVhL0ZRNnN3b2twUjYwRmtQ" +
                "WGVaQ0swQnZTOFRPYjFGdlp3YnZiZjVlS21pSjRzampWT08rVmg0U0toVTFhQ1NvTW9XOG1PYVlEY2E1VHo4MUl6U0hhalVP" +
                "QzdiLzlvSmhubkFoMWN1UDY1Nlp1QnFIZzRRbTJKYlpxYWIvaWNQNXFxYVc0MFRLWStHRXFYUmw5bzQ8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5P" +
                "b2liY3R3c1AxVjVIcXNTaVFrNEJLdHMxMlFYMWRJQ2I2NzZaYnFnYndFPTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5PM2tSZWVnaTJsNDZWOFdjQjZ2eG1HNEpqV3NFK1ZPTHFPb2VK" +
                "b1NqOHpudjJ6b2lyUCtrRGM5VHZTNmZlcFBjcWl6VWVFc3NRNlQ0TDZkT3NEcDJIazkwTWhKaURZTlFnUXg2Ym9CMkVNbUsx" +
                "VEtUQnlwTlN1K0ZrTFN5OVhxVkZGeXN6ZGZQY291Ny9Md0dGQWdUVExobjR1YXZxMjIzWlFzNTVvcnVhVG50Zkw2S2tCV2F6" +
                "eHl4b0lWTnpueTQ3WWZ5aWlhcWhEb01QNEQ2T3BXUENCQlMvd2JUa1hlbm5XdFVPeVlwazk3UXFNaEw1NjBJWWVCY1Q0KzNa" +
                "WlpTOEVORWF6cEdyTktLZktaUWEzWXQ0U0xUcm5vUGZaaVNCLzBhMG81YnJnelpYQ29zUVNyZFR5VHVaRXcram5xVE5YWDli" +
                "ZHZxQTNJMmp0czhsWFRzeWc9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "RENDQXVDZ0F3SUJBZ0lVVGM4OXNMMlFSL0NMVmhidEFzMytwZUd1OW13d0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFz" +
                "THk2ckdDTTAxWXYyS3lybXVlRWwrblBkS0NaeEQ3bWZSb1hYYUVzbjZhaDRqMWhadUljVTZaSThrM05TaGQ3dHFSVmkrdG8r" +
                "RXljdjFXc3V6Y0ZGNHJZY3pnVGViRjlkRGoyWkxoN29LbGJhb3lsd0dUUVdhUDJCZW1lM0NRb280eDM3OVhrUmJLK3ByRnRZ" +
                "aWluVjZ5KzgvVnJXS2hJaHNWcWU3SFB5TldPSEJ6NWxQcHkwV1BLZmlhMHdTY0VqMGI4eUx2K2h3Z2ZEODUzVkg1QXpvMzFZ" +
                "QS9jcjRvK0xuS05KSnBZTEwvUm1yeTlYQWlZNDlGYkFETGZXQ0cyelpici82ZUZwWk15TXJncHhHYXU2KzRVQlVUSWp3b2po" +
                "aldKKzVDUWE4MEFna3FBQzkwVnAyZGpPbFBheXFmdnBCeHE2VStTZHpWY2dFelF6dWQ3dFFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCU3o5bm1UbWdHckIzNHZ4OFQwemxQYmNVcnE3" +
                "REFmQmdOVkhTTUVHREFXZ0JRNFB5cnNQQk8rNFAreFpmY2Rmbk9sUE5tUWtEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFCM0hpL20yODVrZkZySDdTV1JiVWdpcnNHWXd6NElaVDlLak9XeWtlNkowb0hTZExlUDhxUFd1MmJ3S0Q3aUFhY1Ju" +
                "YlhUSExFTDc1Y1NCZlN6eUtvdHJmOFVubGUxb3BRS1BDNDYwNVJlN1h2YkljSFhRVUJmTklDSUNqY1VTL2d3OVdqTllLR2Vj" +
                "Q1BDNitiR1BFelo5SUN0VHltOXg5bit3RW1ZdUtIU2VjMVN0ZUhWeTh1SGhnb0ZhdW9xMmhhUEVEYWlLU0hzNVZWWlU3RFRj" +
                "Z2I5ZzQvQ0FpckpRMkhiZUQ3S3AwZDJsN2wrMmt4UFdocld2OVFqNzZTME0zOXNvUGZUMENURUlxQW5hRncweHJIdzlXNUFr" +
                "WVhKNk9XZkxqRGhlUHhXQ3dRNDRzVHlDTk5udzdzMlI2eklHMm0reHB0WjRwTnlVVklySTR3ZzhNTmk8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT4z" +
                "VDRRY3lIdkZUMDhObWtvRitwMnNjV0RUWGtQZ1ZEbUR6RW00RTJ5U1Y0PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5id1N2MlBsSS9FY1FXL3JBUkpONFVjN1kwZ1M5d1Robm9CUmd4" +
                "cFM2SWIzdmdCcVJSNmcvd3JIRVdrZG1rL24xdmEzOWc1Qm10ZFcydGVKMEZleUtnK1d2eEQxOFk5M0t2aHdWMlBPSjdCTHpW" +
                "bi9ZMkhKM05MbGVVNjlaYUZ3Tkd6ZklPUVplcGtpYzduaHU5WGxYNFcrRWZzYVh0YW1EckdiU0UxUlBpaWQzNjJhK0ZyVTdu" +
                "N0FneVJmS1dwYURFRVFoN2xPOEJoQnFBdDNkOUJVQmlCMWt2dHAxZndHUmxocUFZMmZra2F1RENvZmRUUnAyRG1VcFhFOFNY" +
                "aUw1bnlsb1p4aFB3WmZwSW9vcXc5R1ZJYmF3MHRvWGlMbU5sWEtEakRCU0pBdk9ROFFzRUNjaEtodDJMMFJKQnJZN0NIMExG" +
                "TFRoK1hBSnJLc1grWHZ0aWc9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "RENDQXVDZ0F3SUJBZ0lVSzQvVDZDc3VBOFRKemZBejdnNVByc2JpQk5Jd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUEz" +
                "Q0xuUjZzZDRBY0dqWW1SdE9CQWxGc1lZT1R1UTRVYzFQQ1V1blpxUUQ1S2lmTDZ1VmNGekdXV1VCZC9CbTE0UWFOQlNsQWFV" +
                "d25yOEY4dHhUS1VZaHcvUjl0UWFTeWdhdWRybHlpSFhScEhoc0ExSVZnV3pualh5WlJUck1rcmova1NsMjhaeTJ0M0NxRjRF" +
                "VWtYeCt0K3hTb1ZObEcyR0NkcGZnL09NTGZWdmpjazFiNU1ScHhBbmhwbjVVZkg3RjB5cUpkN21lbng5NVBjZjdRWU5PMU8z" +
                "L1JMcmwyVFJiWEo0M2JVVUgzYldMMmtiN3dCUU1EVGY0SFFtK01JRTNQKzBEWjdFWEVFYXo5Tk1vS3NBYThEdGZRQkt1U2hZ" +
                "SytxZXl2NEdUWG5HQ3NDT3BxckxKNE9ocGZCV0JweldxOG9HOEhxa2ZIL3NXNVBIb0Vab1FJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUUd1dzdqWkVnQVdSWEkvMHFtODV0bFJENm1W" +
                "ekFmQmdOVkhTTUVHREFXZ0JRNFB5cnNQQk8rNFAreFpmY2Rmbk9sUE5tUWtEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFCdzZHbWtlZXMzSjVYS2gvUVVGa2RFRWV5Mk16amoyMzRaTkFmKzZNNWk4dStHQThDQW93WWYwc0FtVFg2RUJkejla" +
                "WTZhWFl6Ti9XMWFCam9rUFE4TjZ2RWhPQjJLNW1YdzBDcDlQTWMwMDBPWktBZlgzUDJRWmwxMVZHQm9CWHFlQ0pQT3BlNElO" +
                "RjRjOHE0dXpTVHZNbWVqazFXdkFKNkNXNkRMVnFSdGNoaW0rd0Y4dHllcERjaGRDSmEvcTYrUFdiUWNNRndDWlQvcHpqTlN3" +
                "Nk1XWTVITHdxYUxFb0hwUmNiTWpLT0FEMGhyRTZFWU1DMXBJTmF4SjNQaks4UjFRNHNnM1ZUanVVeCtMbWRGY081Z2JNYmZq" +
                "T1UrYXR1V2k0d3ZQaDJUUUpZMHQ3aVRaWmgrVWVhZmxLMzlVV2ExRUt3WnRqMTJmVFNOTU5VQTdCMkY8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5V" +
                "SVhYcVE1V29Sa3RzbEdjQTJxVWFFL0xUa1VSOWc1OEFjWlBkU0RQSzY0PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5pNCszOVlScjhRdlR1M09ValFreTRQczJtQ2g1NlBIYmVuZnk5" +
                "ZGhFQndNb1ltbVlDYTdPN2tRL2d5YlFodlJZL2l2cDg4U2tMRnZUYWV4TFNxMlZ2anhsMjZKbUxrY2NMZ1B3aDZNK3RRTUdC" +
                "cGNpTWpsdUlHWUFCVXhBQ0tkSURSZFNHZkVEbElCVDhYVjN0REkrQTdnV0RlcWlrZ0FBcnowRHBPbDNMTmFNRUowUG04WnBr" +
                "UEZRcWdrbVFlYzgva3N3djZra0Z3OWR5OStWNnlYamk4RzdCZm5CdGtPSnBNYUV5cFdXNzZXQ1Y1ZSt2c1ZJclJWejdSQ3Zs" +
                "aVRqM2kyaUpaQ0lZUlh4d1pmcE84RU03OW01SXVTZ0VMcmpCbXFlOTdFbkFwcGhmS0pLRkNmWkdiaDZBOXpBbHlvWUdTU3pB" +
                "anlXeFJ0ZWVFTUh5QmRQbEE9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "RENDQXVDZ0F3SUJBZ0lVVDU1WTF1a3Q3YXI0OFpYWE45L080MURmYUFRd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUEw" +
                "NXlpS3ZLQml1UHF1UU5SZk1ndVBPUjN4bkxQdlVYNXhWSFp5RGh4Q0NUOTBIWDRJdU4ydFBqKzhpM1VYeDcrVFRmUGNTYWI4" +
                "ci9nRkoxL1lNYk9lczRXd1VaRVRxMlJkQVBUY3lhQ0tNUk16cVFEb3BXbGVrWjZqQ3pvdkFseVJyTk40ajVUWSs4TndXdmRV" +
                "Z2RMaGJVQWFvSnZ6bm9Hc1p2LzI0T3VreDRmOW1sOGpvTmV4cHFVOUVkRGt3RnhxcDNWN1FBekxWQmd1WXNnc2lrQTJmZ1NT" +
                "QXVlYVlzNGlQeUN5aTIxUFozeVcxeHUwR3hnclZ1cjNVbDdvNWorV3NMbndGdWIzMHF2NHMwdDA0ZEFRV1Vod2pCalpKK1RP" +
                "ZFpoeGg0SnJNUFFWY3p5NWJKeWRuZ3V5Qk41Y0dWcEVjTkdyRGNlS25wbk5oQ08wVThaS3dJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUjFPQUd4a1d4djM2UUdsNE9URjdvMHBoNUw3" +
                "REFmQmdOVkhTTUVHREFXZ0JRNFB5cnNQQk8rNFAreFpmY2Rmbk9sUE5tUWtEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFBejFIUVhMWi8xVDdBOUdRYWdXL2pKU0dZU0tHZ1FlWUVPRVR2U1ExbmtUbG9Xb1U4UDBGMC9iTkQxMEUwbmRoTzh0" +
                "NThoTDJYdVZwMWs3b3h4Y2p6WXVJME9qOGhLUjNnOVMxTGoxYVh1dWxPaWg2NVAwSXZTREgxTWlqSk1jVm1qamlRQlBMUUNh" +
                "cTR2c29OUkJQRnMwMnc1b25XS2JiSzNvYnFhc09WWGppSmg3RTFLWFpNRCtPMjJXL1pNVjVBVXlITzUwaFJMbVF2bnZVRWVN" +
                "djJzL09MYXZqY0FzdUR1K3VZK2JUbysyTE1PVDJRNzVMT0ZveUFMWlFqeVc0UzgyRHc3b3RxNXBPbllsMlhqQzNRWklubGZx" +
                "Snl1eExRN21VZ1hxVFVHcWxCUHB6TDgrblFwenNxbVdIUWg1RGNxeEE1dFY0VHhkLzVzMXJudGt4d0g8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5R" +
                "ODNFcUZvbW9pcU9qeVZxSjBaKzJWOUI1YlNVRkErc0YwSEJNK1RyY0xzPTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5xSlpJQ216SkxvME8yU3h1b0RpekQ4KzNJTWI3TERSRk1ZNXFy" +
                "OUdCTWhWMlVwMWxZLy81ZUJrYkt0b3FxUGxmNE5FVkExa3I4NUlCQlhsUDBhRHRKZWlYSmZWbjlHQ1FxYXgrVTNXZmF4aHNU" +
                "WjRFLzJIV0Fpc1hxQ3Uyak1rRG9FeEgvbGQ5VjdwL3JPL3VreXlGaHY0ckx5dXZYNEdoVTZVcUx0cGxscFpSSkNWUVVqTVBV" +
                "L0dOdnQ5NFdUa2RHRThsczNZYTJxM3lRVmlrMENjSjNSVi8vKzhYM3U2ZnJsWVR3WnYwNHRvejM2eGoweXpENVpTTWlDVTVz" +
                "N2RnQ1BLY0hmSGQ4Ri9JcWdiQzY0cHB4VjNwRTVXS0lJbjRFSnp4M2RPcVNuT3Y3WVlvVVhLcEV0cXdrc0kvOEFWWllNMFI2" +
                "TlpJK3J2WXZxRjY2UDU2WWc9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "RENDQXVDZ0F3SUJBZ0lVQnhKZEVSQmpwb1ZRV0hhUnR1cDNPT0grQUdzd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFt" +
                "SlpjV0xpWC9RVEU1RnVtM3grczJyam1oVHl0Y0tjWWI4Z01nblYrVklQR01lbE9kQ3doLzU2Q1hHbGR3VlhHT0tLRy9HTlAz" +
                "bjREZTRtcmJUOUlQc1llL1pVckJsd2g3OTNqMUlabWlUR1UyRGVVdXE3RVRLMmtLVUFUTUFaZUdScG1xQWdPcVVtR21CVjdm" +
                "WUZnNkdDZGFtL0hDMWlDNjJJbGZxcW9MUWI4T1JJSDROMkNWR0lDeWN0b2s3ajliaGdRL1BqajhwWmpBMEsvZVJNSDBFaS93" +
                "YjBjQmhyamJaMXNoT3M2MEREZ2wxanZaV3U5Wk1haThYZXdGbXdjS1BsZld2MURQNER5ZVkwSFQ3Slo5L0dSZjB1ZEo3Q1Nm" +
                "KzNIOTRCOGM2Q250SGw2WVdZaEVtbUcwV1A0aHVlQkpHTnZDODYyNWFKdENJbFlsa09BdFFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUzVqb0VWSTVINFlweVlHQjZyUjZCU3dJbm84" +
                "REFmQmdOVkhTTUVHREFXZ0JRNFB5cnNQQk8rNFAreFpmY2Rmbk9sUE5tUWtEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFCdTlOSnhjR0t6WWcxU09sSWcvdUlNK1JaT0pIWGlTdVB1anU3d0JTS0VHTHhGcHJaWFRrdDZwMXJCNDVvK1VDMEZu" +
                "c1VnUUFGSktxZTZnM25QVnc2VW9GZ1c2Z2NXM2NKVU5SVWYvc0FqeUg5K2tBTWdhejFaUHJBdWluOGluQVYyM0l2bVp2NzNz" +
                "K1loQ2xjOC9oY0phSDJxbEpoQlRJaHVxUHcyQm4wMWx2UXpXbG5UckJtcjY3djJPdURJSHkzckFkYTJYZ0lRL0lYbGoxM1ZF" +
                "TEdJVWU5UmQwU3UvQjY4WnVjRFEzak11aVk1QVU3Nm1rd1BXUFVvSUVVRjdkTEI2akM2cUszYllQNCtCNzQrci8wbG96Q2U3" +
                "RGVzQ3ZJWTJoMy9GSlhQeXQrY2xFTlJXNDdwNEMzNkJtVkllN0ZnRjNEem80dENBdFQ2WFF3T0RQYkM8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT4y" +
                "MWFWd1VrclVRYXJ3MzNYUE8vN1BTbTFEOHh1bGgvcTlaL00va0lFbUxrPTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5RYkZoK3Ivd3ZBbUY3cFJERHFoNDRNbFRlNEx4Rys2czYzbU0x" +
                "WURlYjJpR1lLYzdzS3dHWmY4eFJtWVZORHNLRy8vVEx1dk9lSkxZSHN4cWNYQ0g0OEFLWXRBL1lBQXNLZVhMY0U0UWtEbVlz" +
                "VU1vSEduMjJ1ZUhBUHFZVkFPQkQ4YllnL1ZvSTlBcFZwdjgvYkJRSGJiMG5WYVBkeVZJM0JBQVVGUXNpM1BZZlhKNDkxWThs" +
                "TVhZemZjQ2tjK1lxeldvM3BmeVQyMUM2MWkrb0EwN3pxZFdzWlNsaWFHaEJYZys3bi9zcWFkSnNtMnBxT1JoS0srR0U3RjhI" +
                "TmNJTUdNVjlwMHdYVExKQ0dtSGdacmZxSVFvZGxRbjZpaDNqbS9MelVQaTQ2MHkvMFJXMHpIR3RXN3hsQkoxVjk3dVJteHhz" +
                "VzJTSVVYNkdPYitkMUxmQ0E9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
                "RENDQXVDZ0F3SUJBZ0lVQWhHNzRyVXdGVHp5a0kwcUVmT3grUmllTC8wd0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUFx" +
                "T3J0TkxpN1FZTVFtVjNLOE4xbWhzSHBsWnRzcklHcEIreGt1Q1dBZ3B2cUkwcDNIZUNndUdWS0pVNlR1L2JtNTUxRDBHdXMx" +
                "b3lQWWtHQjROL1RCL1ZjY1dsaGJwZVpIQTBRd2ZxYVlNaDBocldTMWg5a0JtSG1aU2M5VEhlckZIayt1b1dzR2RKSElTc1RN" +
                "bGl1OEpaVnVsbkJNTENKTVZldG5wQ2lQWDFSNXdIYVN1eDBQKzdSKzRJSEJYcnNsSmx1cXRLaVlGV1BidmVYSlkyNi9ackto" +
                "VEN5c0xjRWRsZTdCb1lVemduR1k3b2RJcUIvU1hMMDRaa3hURWJHZ055bXhGcUtudW1JNzZ2cUwxbG9wMExzT29GQkk3YUxu" +
                "UHBvdno5WnRnVnVzUG5IY0pMR1pDSzIwNkt5ajQwcXp5MktDK01LUEk4YSs0WnhmcklOaXdJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCVGhrcWd1N3lkejIvdVN0eCtxUE1lL2NwNjlS" +
                "akFmQmdOVkhTTUVHREFXZ0JRNFB5cnNQQk8rNFAreFpmY2Rmbk9sUE5tUWtEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFBdUVFelE0VjhjV2tUTHJ1dHVZSlQwQUczRUlScmVIWVlMRW5RYmJjbzE4WUIxY2hxZnE0NzUvb2lMNThCRHJ3Ty9o" +
                "aTl1eUhldTNjZ001QWdVenBseVdZbW1HbS82dTJKaTFoNHBZNUFOWVhZbnE3NEg0NjA5alNHaWwyUlIxdVcyUlBoZG1MSjBx" +
                "dkxIRFR6aHpxK1Fqa2tuZW9oMWNMNm1peXl3QXdyTXhtaTdTUkFac0tQWnh4ZnIyTWZhTjJPRlhUdTdLTFhlQ21qQXVkU0NU" +
                "VFlGbEpqMmU5RWVjSXBQWlY2RnNDeTROd0FsbGFIS0FtalRvOUJkTjBwWmVJOHBBR2tPTUJqb0ZGSmpCVWppWkV1NURkUWJh" +
                "ZlNyYnhlVSs3MWNtRTdIdXduV2tDanlLZU9Gd0REWGh4aTJxWkZFNVY2Q2VMRS9UWHczK2xyRENqczA8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5m" +
                "U1krR1VRUzZHd2VnbGtqT2ljMUZhZTE5eW5KaE5oeFB5ajhzeVl6cWpjPTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5jUVd5WGQyQktrMWhROEMydFhrVWpMaG92MGlwK2ZheVdYdCs0" +
                "RnRuZFdZSDJTVGtIc0QwOU1PcHMzZGFqa0ZoVU5GU2xmVkZxL2Npb21ZN0VCNU5GZmpIeFZqTEc5STFabVVvanFrVGM1Z0tM" +
                "ZWhxZmtPQUcwWXo4NEhjYlZVanJmTVQzK1hvTnFiRnprN0Z2ZXJOb3VrU044VHhUNmRXMmRzYUlmYS96a0FrZEI3NjFjbWl5" +
                "OFM3TWdDOVpFVVFNT1QyV200b3NlK3I0Z0RGdGNmNkRNNi92WnFsTXpXUjh5Unc5L1JEdUlzaUV6Z1Jjbks2R01XbHFSRjFh" +
                "UkhET1dtcXV1Y2RFYzRSRitTcnBQdjc2WTQ2aTloUC9NcllIWmEvMkQvTDlUY3ZJbmtVU3B1NzdienF6UHF4QlBPQ1hWZHl6" +
                "SDNiQXJnT0NtZU0zcTk1T0E9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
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
            nazev = "synt_body_uuid_chybi",
            popis = "podepsané Body bez uuid_zpravy (uuid povinné, op 2)",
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
                "RENDQXVDZ0F3SUJBZ0lVY1JRWEtMNFNFdUxCOVZ6ZnN0V2w4YXBNZG44d0RRWUpLb1pJaHZjTkFRRU5CUUF3VFRFY01Cb0dB" +
                "MVVFQXd3VFZFVlRWQ0JKTGtOQklGQjFZbXhwWXlCRFFURUxNQWtHQTFVRUJoTUNRMW94SURBZUJnTlZCQW9NRjFOWlRsUkZW" +
                "RWxEUzFrZzRvQ1RJR3BsYmlCMFpYTjBNQjRYRFRJMk1EWXdPREUwTVRnd09Wb1hEVEkzTURZd09ERTBNVGd3T1Zvd2dZSXhL" +
                "ekFwQmdOVkJBTU1JazVGVDFOVVVrVWdMU0J3YkdGNVozSnZkVzVrSUhCeWIzTjBjbVZrYVNCRlJWUXhDekFKQmdOVkJBWVRB" +
                "a05hTVMwd0t3WURWUVFLRENSSFpXNWxjc09oYkc3RHJTQm1hVzVoYnNTTmJzT3RJTVdaWldScGRHVnNjM1IydzYweEZ6QVZC" +
                "Z05WQkdFTURrNVVVa05hTFRjeU1EZ3dNRFF6TUlJQklqQU5CZ2txaGtpRzl3MEJBUUVGQUFPQ0FROEFNSUlCQ2dLQ0FRRUF5" +
                "MnBkTnZnL1RGNEgxaFA4V1BkaEh0M3l1UE9DR2NPNXJnYWJvYUVmTVdnNkVrb1dicUVUOFJ4a2xGWE5pMWdIWS9ISUZOUEFN" +
                "TGhOV1VjU0FFRFdIVXBDRE9uYTl5VnhxVlk4ZUJjOUpIa09CSGprZVJIYllISGdFVUNpUi9Sck9aQ3haN0RSMUFtdlBjRTR2" +
                "REVuVERhWUw4alBxWkpSMThod3JsRmx0LzVYQi9QSVN3bWtiWTBCcVdtL0NHS05hRjc0dXNqbnBCL3BQYlRITE1ZSmZKZWpm" +
                "bERLeS9kUXArQXlNRGk0aENiaVh5KzlSbjhCZmtaYmg5ajNONnErRE8wQ25DZlJhdFJKNW1rWjBwdXRHem5JcktaZ2E2U1dT" +
                "MEJsV2dMVENuaU9PRkcyQlZxeFYyRUd2QmRwakRjUzVkMkFqbUx4VUgvWWZQSzhURWIvSFFJREFRQUJvNEdaTUlHV01BNEdB" +
                "MVVkRHdFQi93UUVBd0lGNERBSkJnTlZIUk1FQWpBQU1CMEdBMVVkRGdRV0JCUXNyck1rWEhIV1hVdlZrYW8yaXVvZ2FxTlVS" +
                "VEFmQmdOVkhTTUVHREFXZ0JRNFB5cnNQQk8rNFAreFpmY2Rmbk9sUE5tUWtEQWRCZ05WSFNVRUZqQVVCZ2dyQmdFRkJRY0RC" +
                "QVlJS3dZQkJRVUhBd0l3R2dZRFZSMGdCQk13RVRBUEJnMHJCZ0VFQVlHNFNBb0JSd0VCTUEwR0NTcUdTSWIzRFFFQkRRVUFB" +
                "NElCQVFDUjNaNzN0b21haVBZdmo2eUpUYnRMaFc0NTJCNjZlUW44anYrSjJpSmFiSDFZTkdDMDBIOGlyUUJGMkRab3VoVnlj" +
                "VWppUnJNL09NWjJUS3MrbGJCREJBQmFrRGxWSDN3ZjBzdTRuazFxalZSUjVkaldyc3N1ejB5bkdmSDFZRkkzeHZ3dHhGMTJF" +
                "T2V3YmlqU2NMUGdUUWVHTCs5TCtnVGhhRWVmSGUySHVmNmxiNnV4UCtLckhhWGZNNkE4S1ZJVXprSCtLY3lmU0ZzeVdoWHB1" +
                "b3dKREtESE5ncWxtRGtJUENiZHVoR0lmZk9NRTVaQkxMVVNsMUdSeGdVSU5LQ2hsVkVGOThsMjZ0SXdtVk0rZGpoeTE3Znp0" +
                "OFh2OFp5STdaU0lwYlVxRThxS1VTbE5GZ3hUTmxFa1BRaVhkdXFtTHhGRDdNczVBVi9CNmVZaXJTZVM8L3dzc2U6QmluYXJ5" +
                "U2VjdXJpdHlUb2tlbj48U2lnbmF0dXJlIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcjIj4KPFNp" +
                "Z25lZEluZm8+CiAgPENhbm9uaWNhbGl6YXRpb25NZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzEw" +
                "L3htbC1leGMtYzE0biMiLz4KICA8U2lnbmF0dXJlTWV0aG9kIEFsZ29yaXRobT0iaHR0cDovL3d3dy53My5vcmcvMjAwMS8w" +
                "NC94bWxkc2lnLW1vcmUjcnNhLXNoYTI1NiIvPgogIDxSZWZlcmVuY2UgVVJJPSIjQm9keS03M2UxN2RiOS0wNWI2LTRiNGQt" +
                "OGEyYy05ODZhNjJiY2RlZmIiPgogICAgPFRyYW5zZm9ybXM+CiAgICAgIDxUcmFuc2Zvcm0gQWxnb3JpdGhtPSJodHRwOi8v" +
                "d3d3LnczLm9yZy8yMDAxLzEwL3htbC1leGMtYzE0biMiLz4KICAgIDwvVHJhbnNmb3Jtcz4KICAgIDxEaWdlc3RNZXRob2Qg" +
                "QWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3htbGVuYyNzaGEyNTYiLz4KICAgIDxEaWdlc3RWYWx1ZT5s" +
                "R0p5TWpWLzMrNTQyZDZlN0JIT25xVVB1NFQxYlFiazNZNERtOUVjZGl3PTwvRGlnZXN0VmFsdWU+CiAgPC9SZWZlcmVuY2U+" +
                "CjwvU2lnbmVkSW5mbz4KICAgIDxTaWduYXR1cmVWYWx1ZT5QZ0hLcmZSZ0p0aGd2Nmh6YnQyNVJzQzdYV2QydWlvV2Q5amJX" +
                "MWJ1VExVRHZvTGRKUlZ4Zk9kMjZBcDcvVUsxQkR3NFBPUTR5V1VIZUF6Mm4vcmxnQzA5M0tjZVV2cW9VTExhdStGdkFJTHpG" +
                "L0hPL0hDK1dMQzd2bjE3VGF2T2IreUdDTmgwZFhWYXBDMm8xVitIR1Fjc3c0WitINnpFY0hQVXpZeFFaYTZGOXBYYjY1SmYy" +
                "ZlV3S2JOTjRqdjJPWXNVTTdHZm1iMEVTZzUwSjVQV0tQZXVJSEQ5bWJvSmJtNFBLRzNKbXdtZXVmbDRyVjQ1NDF0T1ZoZjJ1" +
                "Slc4a1VZS1FmSElTYVRKbTlGTVVrQnl3aGJMOVJKUnJ6c0lQZ243SFN4NCtXbmt4TVhwa2crZFJiNkJDUnpjNE5rVWE5STh5" +
                "YWw4V2t3djRid0dMazY1bFE9PTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5j" +
                "ZSB4bWxucz0iIj48d3NzZTpSZWZlcmVuY2UgVVJJPSIjU2VjdXJpdHlUb2tlbi0yMzhlNDM4Ny04YWM0LTQxMTAtOGQ5MS05" +
                "ODZhNjJiY2EwN2QiIFZhbHVlVHlwZT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAw" +
                "NDAxLXdzcy14NTA5LXRva2VuLXByb2ZpbGUtMS4wI1g1MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlPjwv" +
                "S2V5SW5mbz48L1NpZ25hdHVyZT48L3dzc2U6U2VjdXJpdHk+PC9zb2FwZW52OkhlYWRlcj48c29hcGVudjpCb2R5IHdzdTpJ" +
                "ZD0iQm9keS03M2UxN2RiOS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIiPjxlZXQ6T2Rwb3ZlZD48ZWV0OkhsYXZpY2th" +
                "IGRhdF9wcmlqPSIyMDI2LTEyLTE2VDE1OjE4OjA5KzAxOjAwIi8+PGVldDpQb3R2cnplbmkgcG9rPSJjMDUxNzhiNy02MDM5" +
                "LTQ4OWUtYWQ1Zi05ODZhNjJiYzFiOTEtZmYiIHRlc3Q9InRydWUiLz48L2VldDpPZHBvdmVkPjwvc29hcGVudjpCb2R5Pjwv" +
                "c29hcGVudjpFbnZlbG9wZT4=",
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
        Vektor(
            nazev = "synt_kotva_obnovena",
            popis = "stará kotva (neplatí k dat_prij) před obnovenou se stejným klíčem",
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
                "VENDQXQyZ0F3SUJBZ0lVUnN1Y3MwWjBqeHhUL25nVElqeTIyMGg2NnNRd0RRWUpLb1pJaHZjTkFRRU5CUUF3U2pFWk1CY0dB" +
                "MVVFQXd3UVZFVlRWQ0JEUVNCdlltNXZkbVZ1WVRFTE1Ba0dBMVVFQmhNQ1Exb3hJREFlQmdOVkJBb01GMU5aVGxSRlZFbERT" +
                "MWtnNG9DVElHcGxiaUIwWlhOME1CNFhEVEkyTURZd09ERTBNVGd3T1ZvWERUSTNNRFl3T0RFME1UZ3dPVm93Z1lJeEt6QXBC" +
                "Z05WQkFNTUlrNUZUMU5VVWtVZ0xTQndiR0Y1WjNKdmRXNWtJSEJ5YjNOMGNtVmthU0JGUlZReEN6QUpCZ05WQkFZVEFrTmFN" +
                "UzB3S3dZRFZRUUtEQ1JIWlc1bGNzT2hiRzdEclNCbWFXNWhic1NOYnNPdElNV1paV1JwZEdWc2MzUjJ3NjB4RnpBVkJnTlZC" +
                "R0VNRGs1VVVrTmFMVGN5TURnd01EUXpNSUlCSWpBTkJna3Foa2lHOXcwQkFRRUZBQU9DQVE4QU1JSUJDZ0tDQVFFQW9FWlpF" +
                "VGRzZHNLNU5maXBicEppc0VHWTd2S2N4QUEwY0JycEpyTTZjaU8rd3dGWnV3SDl6bXRmT2NPOUV6c2doWllCV3dWK0NLMzQ3" +
                "amo0SE5SZlVMY2pMRzQ1bEUwbGdLUU5RUndwa1A5UVpsZEdHcmozY0V2c3JibnZwSFEwN0ZEdFY5QkV0MVdsYm9RMkVOY1pH" +
                "ZGJwN2dZbjlwWmdwbGFNUDhycUJGeXArWTF2L0xjTG1WYkgxTTFmUEZYVlU5SWdwWGlMNWRDN2NPNGU2dVU5SWx5VjFucHB5" +
                "Q2RGc25XeE81ZzZXSzlDbWJPYWwxOVB6L3VDRmlsd3ZZdWlIU2ZIczVaUUxUS2FHMzNnK09mcWRaY0tjNFJFV2lLcXRodmVn" +
                "aWJ5YzBsci9rcjA0TWRvZlVlbU1YREdkWmJEYUZUbS9pOG1HV0k4b1NacDhoR3FWUUlEQVFBQm80R1pNSUdXTUE0R0ExVWRE" +
                "d0VCL3dRRUF3SUY0REFKQmdOVkhSTUVBakFBTUIwR0ExVWREZ1FXQkJRUm9XYjJFa1dPUWp3bXlYMmVsWmxYcEd1azREQWZC" +
                "Z05WSFNNRUdEQVdnQlNWSDRQS09VRTdtOTZ6c2pJR08yU0NJcVM1SlRBZEJnTlZIU1VFRmpBVUJnZ3JCZ0VGQlFjREJBWUlL" +
                "d1lCQlFVSEF3SXdHZ1lEVlIwZ0JCTXdFVEFQQmcwckJnRUVBWUc0U0FvQlJ3RUJNQTBHQ1NxR1NJYjNEUUVCRFFVQUE0SUJB" +
                "UUJxNmx3U054R1ZaYlR6V3MzeWg1N0JKL2xDcThYcUJFRXRwRlNlZENCUjI0R0pucEFZNy94dDNNZXNTbC95TUM3YkZFYmdx" +
                "dy9JOXU5MTk5SlM0THlVdk9oZ0FrS09QdFJEeFY0OVBLS0xqN0VXeElEVE0rSTlwMDRIYmRZQk5sQWJPYUo5WHBlWmpmTFo5" +
                "c0lVWTU4TzlYL1NENG1rUlhxU2pOZkIxYlZaaU5qWHZ5RTlNMGg4bThXR29OT29LRk1IS2pRWnFzcjVaeWZ1dXBNUDV2TjN4" +
                "c3R3d3NJOXZGcm5pR1hqM1dmbnQzN2ptOVZoanU1VndvMFlKU0s5dndlNUFpVDV6NEVEbXJqakxONGx5dER6c2J0NTZUeWVh" +
                "dWZSY2YwS2lXbnZSVmN6QzUvRFl1WnZiTDNqUURYMmwvcHFOd0xzeGtEMlZXQkFsWWN0NkpQbDwvd3NzZTpCaW5hcnlTZWN1" +
                "cml0eVRva2VuPjxTaWduYXR1cmUgeG1sbnM9Imh0dHA6Ly93d3cudzMub3JnLzIwMDAvMDkveG1sZHNpZyMiPgo8U2lnbmVk" +
                "SW5mbz4KICA8Q2Fub25pY2FsaXphdGlvbk1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1s" +
                "LWV4Yy1jMTRuIyIvPgogIDxTaWduYXR1cmVNZXRob2QgQWxnb3JpdGhtPSJodHRwOi8vd3d3LnczLm9yZy8yMDAxLzA0L3ht" +
                "bGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+CiAgPFJlZmVyZW5jZSBVUkk9IiNCb2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJj" +
                "LTk4NmE2MmJjZGVmYiI+CiAgICA8VHJhbnNmb3Jtcz4KICAgICAgPFRyYW5zZm9ybSBBbGdvcml0aG09Imh0dHA6Ly93d3cu" +
                "dzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAgPC9UcmFuc2Zvcm1zPgogICAgPERpZ2VzdE1ldGhvZCBBbGdv" +
                "cml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZW5jI3NoYTI1NiIvPgogICAgPERpZ2VzdFZhbHVlPlpNb051" +
                "bTRQQXVtQVoraGZFajFFY3hNMVBKTG9rWno2RXdNNjJ6R1dZaXc9PC9EaWdlc3RWYWx1ZT4KICA8L1JlZmVyZW5jZT4KPC9T" +
                "aWduZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPlZSZVkwcGxyTmNqL0F6b0ZURmlGMmtFV3ZsZ2dDZ3J3Rjk1MmxzYlQ3" +
                "VmdwNG1mK2ltRHNUdWR1WkkvVWVMZWtuK0Q1QjlFbXBLR1RwZWllYzd0MTNuOHh4Tm1ZSTZDSEVQRDZzSkhvcC9wYjVIeTky" +
                "VmVyKzdvUnlyMkRCWlNCeDhJeFdqUGNvem9VaTc1WFBLOGJuQzBPWWdlZTYyMGFSdnIrQXFNZ1pIMnl3M0g0QkpyTE9yRC90" +
                "aTV3YUJSbkJzVVRVd3phZjFtOHhZRUN3WGVwTDIwS0NDcVliRlF0RWxWNzdtT1JwQmVYOU42d2t5b1g3YU12T09NSFhUNHgx" +
                "dHRaSVA3alVoN0RaTDJobUxnazdZYW5OUXlnalVaYTVmRDc5WU4zdmI2NW1pU1pmblhFbFBRYUJsK0Y0cXlzVzRqMHI2ZWZ4" +
                "Tkx0amdoN0xaUzJXQT09PC9TaWduYXR1cmVWYWx1ZT48S2V5SW5mbz48d3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlIHht" +
                "bG5zPSIiPjx3c3NlOlJlZmVyZW5jZSBVUkk9IiNTZWN1cml0eVRva2VuLTIzOGU0Mzg3LThhYzQtNDExMC04ZDkxLTk4NmE2" +
                "MmJjYTA3ZCIgVmFsdWVUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEt" +
                "d3NzLXg1MDktdG9rZW4tcHJvZmlsZS0xLjAjWDUwOXYzIi8+PC93c3NlOlNlY3VyaXR5VG9rZW5SZWZlcmVuY2U+PC9LZXlJ" +
                "bmZvPjwvU2lnbmF0dXJlPjwvd3NzZTpTZWN1cml0eT48L3NvYXBlbnY6SGVhZGVyPjxzb2FwZW52OkJvZHkgd3N1OklkPSJC" +
                "b2R5LTczZTE3ZGI5LTA1YjYtNGI0ZC04YTJjLTk4NmE2MmJjZGVmYiI+PGVldDpPZHBvdmVkPjxlZXQ6SGxhdmlja2EgdXVp" +
                "ZF96cHJhdnk9IjMzYTRkZTE5LTAyODktNDczNC1hMzhkLWFhOGZjNjk4Y2NlNSIgZGF0X3ByaWo9IjIwMjYtMTItMTZUMTU6" +
                "MTg6MDkrMDE6MDAiLz48ZWV0OlBvdHZyemVuaSBwb2s9ImMwNTE3OGI3LTYwMzktNDg5ZS1hZDVmLTk4NmE2MmJjMWI5MS1m" +
                "ZiIgdGVzdD0idHJ1ZSIvPjwvZWV0Ok9kcG92ZWQ+PC9zb2FwZW52OkJvZHk+PC9zb2FwZW52OkVudmVsb3BlPg==",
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
