// Vygenerováno: .venv/bin/python tools/eet-verify/gen_c14n_vectors.py (docs/37 kap. 5.4). Ručně neupravovat;
// shodu se zdroji a lxml ověří: gen_c14n_vectors.py --kontrola <tento soubor>.
package cz.ok3nko.eet.xml

/** Vektory exc-c14n: skutečné odpovědi PG z kroku 0 a okraje profilu; očekávané bajty z lxml (libxml2). */
internal object C14nVektory {

    /**
     * Surové tělo odpovědi PG ([b64] = Base64, bajty beze změny, [sha256] hex). U podepsané [body] a [signedInfo] =
     * exc-c14n `soapenv:Body` a `SignedInfo` z lxml (UTF-8); SHA-256([body]) = DigestValue v dokumentu.
     */
    class Odpoved(val nazev: String, val sha256: String, val b64: String, val body: String?, val signedInfo: String?)

    /** Textové XML [xml], prvek [apex] v pořadí dokumentu (kořen 0), [c14n] = exc-c14n z lxml. */
    class Okraj(val nazev: String, val xml: String, val apex: Int, val c14n: String)

    val ODPOVEDI: List<Odpoved> = listOf(
        Odpoved(
            nazev = "a_prijato",
            sha256 = "7d498373e1d46b1effe7f0b33a643569027fc15e5e2c6d560c4640967c58e4ab",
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
                "Z25hdHVyZT48L3dzc2U6U2VjdXJpdHk+PC9zb2FwZW52OkhlYWRlcj48c29hcGVudjpCb2R5IHdzdTpJZD0iQm9keS03M2Ux" +
                "N2RiOS0wNWI2LTRiNGQtOGEyYy05ODZhNjJiY2RlZmIiPjxlZXQ6T2Rwb3ZlZD48ZWV0OkhsYXZpY2thIHV1aWRfenByYXZ5" +
                "PSIzM2E0ZGUxOS0wMjg5LTQ3MzQtYTM4ZC1hYThmYzY5OGNjZTUiIGRhdF9wcmlqPSIyMDI2LTEyLTE2VDE1OjE4OjA5KzAx" +
                "OjAwIi8+PGVldDpQb3R2cnplbmkgcG9rPSJjMDUxNzhiNy02MDM5LTQ4OWUtYWQ1Zi05ODZhNjJiYzFiOTEtZmYiIHRlc3Q9" +
                "InRydWUiLz48L2VldDpPZHBvdmVkPjwvc29hcGVudjpCb2R5Pjwvc29hcGVudjpFbnZlbG9wZT4=",
            body = "<soapenv:Body xmlns:soapenv=\"http://schemas.xmlsoap.org/soap/envelope/\" xmlns:wsu=\"http" +
                "://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-utility-1.0.xsd\" wsu:Id=\"" +
                "Body-73e17db9-05b6-4b4d-8a2c-986a62bcdefb\"><eet:Odpoved xmlns:eet=\"http://fs.gov.cz/eet/" +
                "schema/v4\"><eet:Hlavicka dat_prij=\"2026-12-16T15:18:09+01:00\" uuid_zpravy=\"33a4de19-02" +
                "89-4734-a38d-aa8fc698cce5\"></eet:Hlavicka><eet:Potvrzeni pok=\"c05178b7-6039-489e-ad5f-98" +
                "6a62bc1b91-ff\" test=\"true\"></eet:Potvrzeni></eet:Odpoved></soapenv:Body>",
            signedInfo = "<SignedInfo xmlns=\"http://www.w3.org/2000/09/xmldsig#\">\n  <CanonicalizationMethod Algor" +
                "ithm=\"http://www.w3.org/2001/10/xml-exc-c14n#\"></CanonicalizationMethod>\n  <SignatureMe" +
                "thod Algorithm=\"http://www.w3.org/2001/04/xmldsig-more#rsa-sha256\"></SignatureMethod>\n " +
                " <Reference URI=\"#Body-73e17db9-05b6-4b4d-8a2c-986a62bcdefb\">\n    <Transforms>\n      <" +
                "Transform Algorithm=\"http://www.w3.org/2001/10/xml-exc-c14n#\"></Transform>\n    </Transf" +
                "orms>\n    <DigestMethod Algorithm=\"http://www.w3.org/2001/04/xmlenc#sha256\"></DigestMet" +
                "hod>\n    <DigestValue>ZMoNum4PAumAZ+hfEj1EcxM1PJLokZz6EwM62zGWYiw=</DigestValue>\n  </Ref" +
                "erence>\n</SignedInfo>",
        ),
        Odpoved(
            nazev = "b_varovani",
            sha256 = "d4b227818bb9775633c84eabad58a02e3436a2109dde4f6a2fd50d98365743de",
            b64 = "PD94bWwgdmVyc2lvbj0iMS4wIiBlbmNvZGluZz0iVVRGLTgiPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOmRzPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcj" +
                "IiB4bWxuczp3c3U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3Mtd3Nz" +
                "ZWN1cml0eS11dGlsaXR5LTEuMC54c2QiIHhtbG5zOndzc2U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0" +
                "LzAxL29hc2lzLTIwMDQwMS13c3Mtd3NzZWN1cml0eS1zZWNleHQtMS4wLnhzZCIgeG1sbnM6c29hcGVuYz0iaHR0cDovL3Nj" +
                "aGVtYXMueG1sc29hcC5vcmcvc29hcC9lbmNvZGluZy8iIHhtbG5zOnNvYXBlbnY9Imh0dHA6Ly9zY2hlbWFzLnhtbHNvYXAu" +
                "b3JnL3NvYXAvZW52ZWxvcGUvIiB4bWxuczpzb2FwPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VudmVsb3Bl" +
                "LyI+PHNvYXBlbnY6SGVhZGVyPjx3c3NlOlNlY3VyaXR5IHNvYXBlbnY6bXVzdFVuZGVyc3RhbmQ9IjEiPjx3c3NlOkJpbmFy" +
                "eVNlY3VyaXR5VG9rZW4gd3N1OklkPSJTZWN1cml0eVRva2VuLTk4ODI3Mzk2LTdhZjUtNGUzNy1iYWY5LTk4NmE2MmJjMzU4" +
                "YyIgRW5jb2RpbmdUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3Nz" +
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
                "Zy8yMDAxLzA0L3htbGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+CiAgPFJlZmVyZW5jZSBVUkk9IiNCb2R5LTY3NTc3MzZjLTk0" +
                "NjEtNDE4My04NGM0LTk4NmE2MmJjNTcwMiI+CiAgICA8VHJhbnNmb3Jtcz4KICAgICAgPFRyYW5zZm9ybSBBbGdvcml0aG09" +
                "Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAgPC9UcmFuc2Zvcm1zPgogICAgPERpZ2Vz" +
                "dE1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZW5jI3NoYTI1NiIvPgogICAgPERpZ2Vz" +
                "dFZhbHVlPklDWVVFdTVFK3FSdWYvMWc4enhlN1NhaUpORWQ5dVVxMlFOZ2FyRGFpL0E9PC9EaWdlc3RWYWx1ZT4KICA8L1Jl" +
                "ZmVyZW5jZT4KPC9TaWduZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPlJqbWZEaHRRaHdwYjdsdHgvNDVyYzdNWXVENGxP" +
                "WWZGM0ZHWmhpUWNMV2hDZXFpUmJPRzk4cG1OaFlscW1hRlZxNlh3SHh2WkordndLVXBMM2cwd3MwV0kydE5oVWMvS0NHSWdY" +
                "aVpqeHU3L0lpdlhWSEEwQ2N4QWFSdzZxdDhLRDF0ZXM5R2U0WWxBbUhLNlVNVTJWL3RWNGhJRmVtem5aYythcnRCbXo5aUto" +
                "RnRoanpvdDNMaVdqMXJQaUdFMVAwRWw4VktqeTJHcSt5NXhRdXJob3FUV1paVUwxUnVPUlVUNFg1Y25qUUphZ3VKaHl1aU9t" +
                "UWdGVVppbGdyWllOdGlQRUlZT3A2OEpWTnluNVVoaWI0K2R0bXlDeEJ4NjdPWUVuMFNJMHJKcHpnOGY1bnV0ditEQnFMMlBC" +
                "TUhoOWtBZGhrU0E1azJIeStDaHFOZ2MvSGhWbTZHa2h5eDRpOXl5UUkzcDdvMkRsZUpCQVFwM01NWHY4SlNRcXN6a0tFMWhL" +
                "QXhWaUN1ZE5hNzJkcGkzNnM4QUpWb2VxUEc0a3hvcERZSEtQQXIxak02YUwwN3krVDhCTmdhMWpibVh5d3JsWFEyOGcvTnpF" +
                "Z3Z0amdjSENpRjErUHZEbFR1L24vRUVrdGpQYThFM0c4M2Q0bDZ4MjYvZDJtN3pXd0t0Q3RkMTFtUkxDRDRuajdCQ2JyNTVW" +
                "ZkZMdXN6R3QzKzlsZUU0Mk1DTW8rZC9QZ1dqZ2FxMzdPbk9sMnVkelYwVUVVTmFYQ0hVTVdsNzFyaFNiei9LZTVkeU5IWGxI" +
                "cWxtQUdXRklPK0xRLzJyeU0xblRGb0NqY0ZYV0hFYmhlMSs2TEw0UlZxQ0ZsMXdUZHRNTzJYdEtIZzhFTUtRMzMzZUJmdjhE" +
                "d2wraFJFPTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5jZSB4bWxucz0iIj48" +
                "d3NzZTpSZWZlcmVuY2UgVVJJPSIjU2VjdXJpdHlUb2tlbi05ODgyNzM5Ni03YWY1LTRlMzctYmFmOS05ODZhNjJiYzM1OGMi" +
                "IFZhbHVlVHlwZT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAwNDAxLXdzcy14NTA5" +
                "LXRva2VuLXByb2ZpbGUtMS4wI1g1MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlPjwvS2V5SW5mbz48L1Np" +
                "Z25hdHVyZT48L3dzc2U6U2VjdXJpdHk+PC9zb2FwZW52OkhlYWRlcj48c29hcGVudjpCb2R5IHdzdTpJZD0iQm9keS02NzU3" +
                "NzM2Yy05NDYxLTQxODMtODRjNC05ODZhNjJiYzU3MDIiPjxlZXQ6T2Rwb3ZlZD48ZWV0OkhsYXZpY2thIHV1aWRfenByYXZ5" +
                "PSI1MzExOTQ4Yy02MjVlLTQyZjQtYmFkNC0wOWFkNDM1MmQzYWUiIGRhdF9wcmlqPSIyMDI2LTEyLTE2VDE1OjE4OjA5KzAx" +
                "OjAwIi8+PGVldDpQb3R2cnplbmkgcG9rPSI4MWM2MWEwMy1jNWM2LTQ5Y2YtODY4ZS05ODZhNjJiY2Q5ODYtZmYiIHRlc3Q9" +
                "InRydWUiLz48ZWV0OlZhcm92YW5pIGtvZF92YXJvdj0iMSI+RUlDIHBvcGxhdG5pa2EgdiBkYXRvdmUgenByYXZlIHNlIG5l" +
                "c2hvZHVqZSBzIEVJQyB2IGNlcnRpZmlrYXR1PC9lZXQ6VmFyb3Zhbmk+PGVldDpWYXJvdmFuaSBrb2RfdmFyb3Y9IjYiPmlk" +
                "X2plZG5vdGt5IG5lb2Rwb3ZpZGEgZm9ybWF0ZW0gcHJpZGVsZW5lbXUgYy4gZXZpZGVuY25pIGplZG5vdGt5PC9lZXQ6VmFy" +
                "b3Zhbmk+PC9lZXQ6T2Rwb3ZlZD48L3NvYXBlbnY6Qm9keT48L3NvYXBlbnY6RW52ZWxvcGU+",
            body = "<soapenv:Body xmlns:soapenv=\"http://schemas.xmlsoap.org/soap/envelope/\" xmlns:wsu=\"http" +
                "://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-utility-1.0.xsd\" wsu:Id=\"" +
                "Body-6757736c-9461-4183-84c4-986a62bc5702\"><eet:Odpoved xmlns:eet=\"http://fs.gov.cz/eet/" +
                "schema/v4\"><eet:Hlavicka dat_prij=\"2026-12-16T15:18:09+01:00\" uuid_zpravy=\"5311948c-62" +
                "5e-42f4-bad4-09ad4352d3ae\"></eet:Hlavicka><eet:Potvrzeni pok=\"81c61a03-c5c6-49cf-868e-98" +
                "6a62bcd986-ff\" test=\"true\"></eet:Potvrzeni><eet:Varovani kod_varov=\"1\">EIC poplatnika" +
                " v datove zprave se neshoduje s EIC v certifikatu</eet:Varovani><eet:Varovani kod_varov=\"" +
                "6\">id_jednotky neodpovida formatem pridelenemu c. evidencni jednotky</eet:Varovani></eet:" +
                "Odpoved></soapenv:Body>",
            signedInfo = "<SignedInfo xmlns=\"http://www.w3.org/2000/09/xmldsig#\">\n  <CanonicalizationMethod Algor" +
                "ithm=\"http://www.w3.org/2001/10/xml-exc-c14n#\"></CanonicalizationMethod>\n  <SignatureMe" +
                "thod Algorithm=\"http://www.w3.org/2001/04/xmldsig-more#rsa-sha256\"></SignatureMethod>\n " +
                " <Reference URI=\"#Body-6757736c-9461-4183-84c4-986a62bc5702\">\n    <Transforms>\n      <" +
                "Transform Algorithm=\"http://www.w3.org/2001/10/xml-exc-c14n#\"></Transform>\n    </Transf" +
                "orms>\n    <DigestMethod Algorithm=\"http://www.w3.org/2001/04/xmlenc#sha256\"></DigestMet" +
                "hod>\n    <DigestValue>ICYUEu5E+qRuf/1g8zxe7SaiJNEd9uUq2QNgarDai/A=</DigestValue>\n  </Ref" +
                "erence>\n</SignedInfo>",
        ),
        Odpoved(
            nazev = "c_opakovani",
            sha256 = "112accc1b3277a3bdbaa08e9a7571fc868f057d87ed19f418fd27ad9a3f72115",
            b64 = "PD94bWwgdmVyc2lvbj0iMS4wIiBlbmNvZGluZz0iVVRGLTgiPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOmRzPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwLzA5L3htbGRzaWcj" +
                "IiB4bWxuczp3c3U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0LzAxL29hc2lzLTIwMDQwMS13c3Mtd3Nz" +
                "ZWN1cml0eS11dGlsaXR5LTEuMC54c2QiIHhtbG5zOndzc2U9Imh0dHA6Ly9kb2NzLm9hc2lzLW9wZW4ub3JnL3dzcy8yMDA0" +
                "LzAxL29hc2lzLTIwMDQwMS13c3Mtd3NzZWN1cml0eS1zZWNleHQtMS4wLnhzZCIgeG1sbnM6c29hcGVuYz0iaHR0cDovL3Nj" +
                "aGVtYXMueG1sc29hcC5vcmcvc29hcC9lbmNvZGluZy8iIHhtbG5zOnNvYXBlbnY9Imh0dHA6Ly9zY2hlbWFzLnhtbHNvYXAu" +
                "b3JnL3NvYXAvZW52ZWxvcGUvIiB4bWxuczpzb2FwPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VudmVsb3Bl" +
                "LyI+PHNvYXBlbnY6SGVhZGVyPjx3c3NlOlNlY3VyaXR5IHNvYXBlbnY6bXVzdFVuZGVyc3RhbmQ9IjEiPjx3c3NlOkJpbmFy" +
                "eVNlY3VyaXR5VG9rZW4gd3N1OklkPSJTZWN1cml0eVRva2VuLThkMjc5OWZmLTJjMDItNDE4Ni1hZjRjLTk4NmE2MmJjNWNi" +
                "NyIgRW5jb2RpbmdUeXBlPSJodHRwOi8vZG9jcy5vYXNpcy1vcGVuLm9yZy93c3MvMjAwNC8wMS9vYXNpcy0yMDA0MDEtd3Nz" +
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
                "Zy8yMDAxLzA0L3htbGRzaWctbW9yZSNyc2Etc2hhMjU2Ii8+CiAgPFJlZmVyZW5jZSBVUkk9IiNCb2R5LTllMGE1YzE0LWFh" +
                "ZGMtNDM3Mi1hYmY3LTk4NmE2MmJjMzYzNSI+CiAgICA8VHJhbnNmb3Jtcz4KICAgICAgPFRyYW5zZm9ybSBBbGdvcml0aG09" +
                "Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMTAveG1sLWV4Yy1jMTRuIyIvPgogICAgPC9UcmFuc2Zvcm1zPgogICAgPERpZ2Vz" +
                "dE1ldGhvZCBBbGdvcml0aG09Imh0dHA6Ly93d3cudzMub3JnLzIwMDEvMDQveG1sZW5jI3NoYTI1NiIvPgogICAgPERpZ2Vz" +
                "dFZhbHVlPnJTR2pGNTdvRVJlTjNHME1BRGNHNmFuenFIYWozVlJObi84ZHNBYk1zekU9PC9EaWdlc3RWYWx1ZT4KICA8L1Jl" +
                "ZmVyZW5jZT4KPC9TaWduZWRJbmZvPgogICAgPFNpZ25hdHVyZVZhbHVlPnNyZGpiYXlHblJ2MXowQ2pMRiszcE9TdmhLcGVR" +
                "dE5xTlR0TVVJUTliRzdsYVN5NlR3UHdpdkUrMjRpYWNjQzZxOHhMb1ZoT0ZhVjdWR0VCVjhNa3E5d01ITTBzWkw5TjArTXVB" +
                "cThpWDQ0Z3g5eW4wRHlaYnRRWXZsWmd4ekttZHQ0cUcyUkRnT1I1RVJFZjFRUjhnYVJFMEZib2J0SzBwRmd6MWFnRUlSK0Q2" +
                "aGF6Y1d1VDhIWUVIeXlnUTVSbXhzeUxnbVRDZDkzakFnVFJBS2UrVlNrZk8wNXNCSFM0L1ZBaVEzb2lvdVNVNmNqLzNURHJO" +
                "S2c5enNiUVBRWlROeUh6aW1rVUU1dmttOC8zYnlZZkxhZ0NYQiszSit1SUpRWmxwMVJpMEo5Q3NZMS96OEprVGNNa0d2STQ0" +
                "UitKSkdqZWM1aWRySHZVbWhPaFl0MmpXYk5xSnJtSmJMRmQzT3NGQ3JFT3pLcHFUSjRNcUxXTS9uVmZyOVRBUzh0a2p2RVlP" +
                "SEttSUdLekk5eHhadzE1MmpydnpSdW9hZUVweTJjY0Y4dTNML28ycGVNa3R2MjZocUliREVKMnpNVGZjUTNNZ0VhWTlsVXE3" +
                "bFRaUVZXUFRza3hGb0pSSFZNYnM1R1VNZnE0VnMwMzZXbER1eWlJRzVIdUFzUjhCR0hHQ2czYlVCVVVrQlBIMXYvUklJUDg4" +
                "UGRTM2EyS2ZUUlozbDBIUHBXMnJPdjRMS3lpQ2VBTkdQZmNOazV5MDN1K0N1Z0JrSVRQdDk4bnc1d0MzOXROWmFEVy9TcTBT" +
                "N3B6VU5ONHU0RzJCUGZhVkE1Um9VWVo2SGIxd0tTRjgzVEZJRy9XZW5qcEZxK3RsS2I4UDlielRPOXU1bTlZOC9RWlQ5TUpn" +
                "WnBtazZvPTwvU2lnbmF0dXJlVmFsdWU+PEtleUluZm8+PHdzc2U6U2VjdXJpdHlUb2tlblJlZmVyZW5jZSB4bWxucz0iIj48" +
                "d3NzZTpSZWZlcmVuY2UgVVJJPSIjU2VjdXJpdHlUb2tlbi04ZDI3OTlmZi0yYzAyLTQxODYtYWY0Yy05ODZhNjJiYzVjYjci" +
                "IFZhbHVlVHlwZT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAwNDAxLXdzcy14NTA5" +
                "LXRva2VuLXByb2ZpbGUtMS4wI1g1MDl2MyIvPjwvd3NzZTpTZWN1cml0eVRva2VuUmVmZXJlbmNlPjwvS2V5SW5mbz48L1Np" +
                "Z25hdHVyZT48L3dzc2U6U2VjdXJpdHk+PC9zb2FwZW52OkhlYWRlcj48c29hcGVudjpCb2R5IHdzdTpJZD0iQm9keS05ZTBh" +
                "NWMxNC1hYWRjLTQzNzItYWJmNy05ODZhNjJiYzM2MzUiPjxlZXQ6T2Rwb3ZlZD48ZWV0OkhsYXZpY2thIHV1aWRfenByYXZ5" +
                "PSI1MDMzOGFjZS1kYWEyLTQ3ZTctYTcwMi1lMmVjODViYThmNGQiIGRhdF9wcmlqPSIyMDI2LTEyLTE2VDE1OjE4OjE1KzAx" +
                "OjAwIi8+PGVldDpQb3R2cnplbmkgcG9rPSI3M2U3ZmMwZS0zNDUyLTQzZWItOGU5NS05ODZhNjJiYzMwMjUtZmYiIHRlc3Q9" +
                "InRydWUiLz48L2VldDpPZHBvdmVkPjwvc29hcGVudjpCb2R5Pjwvc29hcGVudjpFbnZlbG9wZT4=",
            body = "<soapenv:Body xmlns:soapenv=\"http://schemas.xmlsoap.org/soap/envelope/\" xmlns:wsu=\"http" +
                "://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-utility-1.0.xsd\" wsu:Id=\"" +
                "Body-9e0a5c14-aadc-4372-abf7-986a62bc3635\"><eet:Odpoved xmlns:eet=\"http://fs.gov.cz/eet/" +
                "schema/v4\"><eet:Hlavicka dat_prij=\"2026-12-16T15:18:15+01:00\" uuid_zpravy=\"50338ace-da" +
                "a2-47e7-a702-e2ec85ba8f4d\"></eet:Hlavicka><eet:Potvrzeni pok=\"73e7fc0e-3452-43eb-8e95-98" +
                "6a62bc3025-ff\" test=\"true\"></eet:Potvrzeni></eet:Odpoved></soapenv:Body>",
            signedInfo = "<SignedInfo xmlns=\"http://www.w3.org/2000/09/xmldsig#\">\n  <CanonicalizationMethod Algor" +
                "ithm=\"http://www.w3.org/2001/10/xml-exc-c14n#\"></CanonicalizationMethod>\n  <SignatureMe" +
                "thod Algorithm=\"http://www.w3.org/2001/04/xmldsig-more#rsa-sha256\"></SignatureMethod>\n " +
                " <Reference URI=\"#Body-9e0a5c14-aadc-4372-abf7-986a62bc3635\">\n    <Transforms>\n      <" +
                "Transform Algorithm=\"http://www.w3.org/2001/10/xml-exc-c14n#\"></Transform>\n    </Transf" +
                "orms>\n    <DigestMethod Algorithm=\"http://www.w3.org/2001/04/xmlenc#sha256\"></DigestMet" +
                "hod>\n    <DigestValue>rSGjF57oEReN3G0MADcG6anzqHaj3VRNn/8dsAbMszE=</DigestValue>\n  </Ref" +
                "erence>\n</SignedInfo>",
        ),
        Odpoved(
            nazev = "d_overeni",
            sha256 = "a199540e9ad4f34d4805584d4595c38bd4c4fb62bec7b13fa76b318a5a62e341",
            b64 = "PD94bWwgdmVyc2lvbj0iMS4wIiBlbmNvZGluZz0iVVRGLTgiPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOndzdT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIw" +
                "MDQvMDEvb2FzaXMtMjAwNDAxLXdzcy13c3NlY3VyaXR5LXV0aWxpdHktMS4wLnhzZCIgeG1sbnM6d3NzZT0iaHR0cDovL2Rv" +
                "Y3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAwNDAxLXdzcy13c3NlY3VyaXR5LXNlY2V4dC0xLjAueHNk" +
                "IiB4bWxuczpzb2FwZW5jPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VuY29kaW5nLyIgeG1sbnM6c29hcGVu" +
                "dj0iaHR0cDovL3NjaGVtYXMueG1sc29hcC5vcmcvc29hcC9lbnZlbG9wZS8iPjxzb2FwZW52OkhlYWRlci8+PHNvYXBlbnY6" +
                "Qm9keT48ZWV0Ok9kcG92ZWQ+PGVldDpIbGF2aWNrYSB1dWlkX3pwcmF2eT0iMmNiOWM0MmUtMmE4Mi00MWFlLWE5YTgtYWRm" +
                "ZDIxMDc3N2NmIiBkYXRfb2RtaXQ9IjIwMjYtMTItMTZUMTU6MTg6MTUrMDE6MDAiLz48ZWV0OkNoeWJhIGtvZD0iMCIgdGVz" +
                "dD0idHJ1ZSI+RGF0b3ZvdSB6cHJhdnUgZXZpZG92YW5lIHRyemJ5IHYgb3Zlcm92YWNpbSBtb2R1IHNlIHBvZGFyaWxvIHpw" +
                "cmFjb3ZhdDwvZWV0OkNoeWJhPjwvZWV0Ok9kcG92ZWQ+PC9zb2FwZW52OkJvZHk+PC9zb2FwZW52OkVudmVsb3BlPg==",
            body = null,
            signedInfo = null,
        ),
        Odpoved(
            nazev = "e1_podpis",
            sha256 = "a3ab0a36b86526b97e33cc70e4efe54d7d864ab6577c4c4b3df7d52b092aade8",
            b64 = "PD94bWwgdmVyc2lvbj0iMS4wIiBlbmNvZGluZz0iVVRGLTgiPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOndzdT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIw" +
                "MDQvMDEvb2FzaXMtMjAwNDAxLXdzcy13c3NlY3VyaXR5LXV0aWxpdHktMS4wLnhzZCIgeG1sbnM6d3NzZT0iaHR0cDovL2Rv" +
                "Y3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAwNDAxLXdzcy13c3NlY3VyaXR5LXNlY2V4dC0xLjAueHNk" +
                "IiB4bWxuczpzb2FwZW5jPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VuY29kaW5nLyIgeG1sbnM6c29hcGVu" +
                "dj0iaHR0cDovL3NjaGVtYXMueG1sc29hcC5vcmcvc29hcC9lbnZlbG9wZS8iPjxzb2FwZW52OkhlYWRlci8+PHNvYXBlbnY6" +
                "Qm9keT48ZWV0Ok9kcG92ZWQ+PGVldDpIbGF2aWNrYSB1dWlkX3pwcmF2eT0iMmM1YWRlODctNDcwYy00Yzg5LTlkYTktYzE4" +
                "Nzk0YTM1YTk1IiBkYXRfb2RtaXQ9IjIwMjYtMTItMTZUMTU6MTg6MTUrMDE6MDAiLz48ZWV0OkNoeWJhIGtvZD0iNCIgdGVz" +
                "dD0idHJ1ZSI+TmVwbGF0bnkgcG9kcGlzIFNPQVAgenByYXZ5PC9lZXQ6Q2h5YmE+PC9lZXQ6T2Rwb3ZlZD48L3NvYXBlbnY6" +
                "Qm9keT48L3NvYXBlbnY6RW52ZWxvcGU+",
            body = null,
            signedInfo = null,
        ),
        Odpoved(
            nazev = "e2_xsd",
            sha256 = "fcb4341c542f82e5417b56f85ce2c7dea59713ccff91251fd762d288c0a7f46f",
            b64 = "PD94bWwgdmVyc2lvbj0iMS4wIiBlbmNvZGluZz0iVVRGLTgiPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOndzdT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIw" +
                "MDQvMDEvb2FzaXMtMjAwNDAxLXdzcy13c3NlY3VyaXR5LXV0aWxpdHktMS4wLnhzZCIgeG1sbnM6d3NzZT0iaHR0cDovL2Rv" +
                "Y3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAwNDAxLXdzcy13c3NlY3VyaXR5LXNlY2V4dC0xLjAueHNk" +
                "IiB4bWxuczpzb2FwZW5jPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VuY29kaW5nLyIgeG1sbnM6c29hcGVu" +
                "dj0iaHR0cDovL3NjaGVtYXMueG1sc29hcC5vcmcvc29hcC9lbnZlbG9wZS8iPjxzb2FwZW52OkhlYWRlci8+PHNvYXBlbnY6" +
                "Qm9keT48ZWV0Ok9kcG92ZWQ+PGVldDpIbGF2aWNrYSB1dWlkX3pwcmF2eT0iNmRjNzY3ZTQtOTU2Yy00MTA3LWJlMDQtYzEw" +
                "N2ZhYWQ1ZjI2IiBkYXRfb2RtaXQ9IjIwMjYtMTItMTZUMTU6MTg6MTYrMDE6MDAiLz48ZWV0OkNoeWJhIGtvZD0iMyIgdGVz" +
                "dD0idHJ1ZSI+WE1MIHpwcmF2YSBuZXZ5aG92ZWxhIGtvbnRyb2xlIFhNTCBzY2hlbWF0dTwvZWV0OkNoeWJhPjwvZWV0Ok9k" +
                "cG92ZWQ+PC9zb2FwZW52OkJvZHk+PC9zb2FwZW52OkVudmVsb3BlPg==",
            body = null,
            signedInfo = null,
        ),
        Odpoved(
            nazev = "e3_eic",
            sha256 = "1ecd7761907ae95e17a0aecfcae7f5d4e1ae4a26b0f8c695a16003d74f81552b",
            b64 = "PD94bWwgdmVyc2lvbj0iMS4wIiBlbmNvZGluZz0iVVRGLTgiPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
                "Oi8vZnMuZ292LmN6L2VldC9zY2hlbWEvdjQiIHhtbG5zOndzdT0iaHR0cDovL2RvY3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIw" +
                "MDQvMDEvb2FzaXMtMjAwNDAxLXdzcy13c3NlY3VyaXR5LXV0aWxpdHktMS4wLnhzZCIgeG1sbnM6d3NzZT0iaHR0cDovL2Rv" +
                "Y3Mub2FzaXMtb3Blbi5vcmcvd3NzLzIwMDQvMDEvb2FzaXMtMjAwNDAxLXdzcy13c3NlY3VyaXR5LXNlY2V4dC0xLjAueHNk" +
                "IiB4bWxuczpzb2FwZW5jPSJodHRwOi8vc2NoZW1hcy54bWxzb2FwLm9yZy9zb2FwL2VuY29kaW5nLyIgeG1sbnM6c29hcGVu" +
                "dj0iaHR0cDovL3NjaGVtYXMueG1sc29hcC5vcmcvc29hcC9lbnZlbG9wZS8iPjxzb2FwZW52OkhlYWRlci8+PHNvYXBlbnY6" +
                "Qm9keT48ZWV0Ok9kcG92ZWQ+PGVldDpIbGF2aWNrYSB1dWlkX3pwcmF2eT0iOTAzYzU0NzAtMmI4Ni00NjcwLTg0NWUtMTQ0" +
                "NGI1NWRiNDU0IiBkYXRfb2RtaXQ9IjIwMjYtMTItMTZUMTU6MTg6MTYrMDE6MDAiLz48ZWV0OkNoeWJhIGtvZD0iNiIgdGVz" +
                "dD0idHJ1ZSI+RUlDIHBvcGxhdG5pa2EgbWEgY2h5Ym5vdSBzdHJ1a3R1cnU8L2VldDpDaHliYT48L2VldDpPZHBvdmVkPjwv" +
                "c29hcGVudjpCb2R5Pjwvc29hcGVudjpFbnZlbG9wZT4=",
            body = null,
            signedInfo = null,
        ),
    )

    val OKRAJE: List<Okraj> = listOf(
        Okraj(
            nazev = "vychozi_ns",
            xml = "<r xmlns=\"urn:a\"><a><b/></a></r>",
            apex = 1,
            c14n = "<a xmlns=\"urn:a\"><b></b></a>",
        ),
        Okraj(
            nazev = "xmlns_prazdny_pod_vychozim",
            xml = "<r xmlns=\"urn:a\"><a><b xmlns=\"\"><c/></b></a></r>",
            apex = 1,
            c14n = "<a xmlns=\"urn:a\"><b xmlns=\"\"><c></c></b></a>",
        ),
        Okraj(
            nazev = "xmlns_prazdny_apex",
            xml = "<r xmlns=\"urn:a\"><a><b xmlns=\"\"><c/></b></a></r>",
            apex = 2,
            c14n = "<b><c></c></b>",
        ),
        Okraj(
            nazev = "xmlns_prazdny_pres_prefixovany",
            xml = "<a xmlns=\"urn:1\"><p:b xmlns:p=\"urn:p\"><c xmlns=\"\"/></p:b></a>",
            apex = 0,
            c14n = "<a xmlns=\"urn:1\"><p:b xmlns:p=\"urn:p\"><c xmlns=\"\"></c></p:b></a>",
        ),
        Okraj(
            nazev = "str_jako_keyinfo",
            xml = "<r xmlns:w=\"urn:w\"><Sig xmlns=\"urn:ds\"><KI><w:STR xmlns=\"\"><w:Ref URI=\"#x\"/></w:ST" +
                "R></KI></Sig></r>",
            apex = 1,
            c14n = "<Sig xmlns=\"urn:ds\"><KI><w:STR xmlns:w=\"urn:w\"><w:Ref URI=\"#x\"></w:Ref></w:STR></KI>" +
                "</Sig>",
        ),
        Okraj(
            nazev = "predeklarace_prefixu",
            xml = "<p:r xmlns:p=\"urn:1\"><p:a><p:b xmlns:p=\"urn:2\"><p:c xmlns:p=\"urn:1\"/></p:b></p:a></p" +
                ":r>",
            apex = 1,
            c14n = "<p:a xmlns:p=\"urn:1\"><p:b xmlns:p=\"urn:2\"><p:c xmlns:p=\"urn:1\"></p:c></p:b></p:a>",
        ),
        Okraj(
            nazev = "zmena_vychoziho",
            xml = "<a xmlns=\"urn:1\"><b xmlns=\"urn:2\"><c xmlns=\"urn:1\"/></b></a>",
            apex = 0,
            c14n = "<a xmlns=\"urn:1\"><b xmlns=\"urn:2\"><c xmlns=\"urn:1\"></c></b></a>",
        ),
        Okraj(
            nazev = "vychozi_az_u_potomka",
            xml = "<a xmlns=\"urn:1\" xmlns:p=\"urn:p\"><p:b><c/></p:b></a>",
            apex = 1,
            c14n = "<p:b xmlns:p=\"urn:p\"><c xmlns=\"urn:1\"></c></p:b>",
        ),
        Okraj(
            nazev = "nepouzite_deklarace",
            xml = "<r xmlns:x=\"urn:x\" xmlns:y=\"urn:y\"><a xmlns:z=\"urn:z\" xmlns:q=\"urn:q\" q:at=\"1\"><" +
                "b/></a></r>",
            apex = 1,
            c14n = "<a xmlns:q=\"urn:q\" q:at=\"1\"><b></b></a>",
        ),
        Okraj(
            nazev = "alias_uri_soap_soapenv",
            xml = "<soapenv:E xmlns:soap=\"urn:s\" xmlns:soapenv=\"urn:s\"><soapenv:B><soap:X/><soapenv:Y/></" +
                "soapenv:B></soapenv:E>",
            apex = 1,
            c14n = "<soapenv:B xmlns:soapenv=\"urn:s\"><soap:X xmlns:soap=\"urn:s\"></soap:X><soapenv:Y></soap" +
                "env:Y></soapenv:B>",
        ),
        Okraj(
            nazev = "stejny_prefix_prvek_atribut",
            xml = "<r xmlns:p=\"urn:p\"><p:a p:x=\"1\"><p:b p:y=\"2\"/></p:a></r>",
            apex = 1,
            c14n = "<p:a xmlns:p=\"urn:p\" p:x=\"1\"><p:b p:y=\"2\"></p:b></p:a>",
        ),
        Okraj(
            nazev = "razeni_atributu_a_ns",
            xml = "<a xmlns:b=\"urn:b\" xmlns:a=\"urn:a\" z=\"1\" b:y=\"2\" a:y=\"3\" a:x=\"4\" y=\"5\"/>",
            apex = 0,
            c14n = "<a xmlns:a=\"urn:a\" xmlns:b=\"urn:b\" y=\"5\" z=\"1\" a:x=\"4\" a:y=\"3\" b:y=\"2\"></a>",
        ),
        Okraj(
            nazev = "razeni_podle_uri_ne_prefixu",
            xml = "<e xmlns:z=\"urn:a\" xmlns:a=\"urn:z\" a:k=\"1\" z:k=\"2\" k=\"3\"/>",
            apex = 0,
            c14n = "<e xmlns:a=\"urn:z\" xmlns:z=\"urn:a\" k=\"3\" z:k=\"2\" a:k=\"1\"></e>",
        ),
        Okraj(
            nazev = "razeni_velka_mala",
            xml = "<a xmlns:p=\"urn:a\" xmlns:Q=\"urn:B\" p:x=\"1\" Q:x=\"2\" b=\"3\" B=\"4\" _=\"5\"/>",
            apex = 0,
            c14n = "<a xmlns:Q=\"urn:B\" xmlns:p=\"urn:a\" B=\"4\" _=\"5\" b=\"3\" Q:x=\"2\" p:x=\"1\"></a>",
        ),
        Okraj(
            nazev = "escapovani",
            xml = "<a at=\"&amp;&lt;&gt;&quot;'&#9;&#10;&#13;\">&amp;&lt;&gt;\"'&#13;&#9;\t</a>",
            apex = 0,
            c14n = "<a at=\"&amp;&lt;>&quot;'&#x9;&#xA;&#xD;\">&amp;&lt;&gt;\"'&#xD;\t\t</a>",
        ),
        Okraj(
            nazev = "apostrofy_v_atributu",
            xml = "<a b='x\"y' c=\"'\"/>",
            apex = 0,
            c14n = "<a b=\"x&quot;y\" c=\"'\"></a>",
        ),
        Okraj(
            nazev = "normalizace_atributu",
            xml = "<a at=\"x\ty\nz\r\nw\rv\" bt=\"&#9;&#10;&#13;&#32;\"/>",
            apex = 0,
            c14n = "<a at=\"x y z w v\" bt=\"&#x9;&#xA;&#xD; \"></a>",
        ),
        Okraj(
            nazev = "normalizace_koncu_radku",
            xml = "<a>l1\r\nl2\rl3\n\r\n</a>",
            apex = 0,
            c14n = "<a>l1\nl2\nl3\n\n</a>",
        ),
        Okraj(
            nazev = "bile_uzly",
            xml = "<r>\n  <a>\n    <b> </b>\n\t<c/>\n  </a>\n</r>",
            apex = 1,
            c14n = "<a>\n    <b> </b>\n\t<c></c>\n  </a>",
        ),
        Okraj(
            nazev = "xml_atributy_na_predcich",
            xml = "<r xml:lang=\"cs\" xml:space=\"preserve\"><a><b/></a></r>",
            apex = 1,
            c14n = "<a><b></b></a>",
        ),
        Okraj(
            nazev = "apex_hluboko_s_predky",
            xml = "<r xmlns=\"urn:d\" xmlns:p=\"urn:p\"><m><p:n><k p:at=\"1\"/></p:n></m></r>",
            apex = 2,
            c14n = "<p:n xmlns:p=\"urn:p\"><k xmlns=\"urn:d\" p:at=\"1\"></k></p:n>",
        ),
        Okraj(
            nazev = "prazdne_hodnoty",
            xml = "<a b=\"\"><c></c></a>",
            apex = 0,
            c14n = "<a b=\"\"><c></c></a>",
        ),
        Okraj(
            nazev = "unicode",
            xml = "<a t=\"${Char(0x017E)}lu${Char(0x0165)}ou${Char(0x010D)}k${Char(0x00FD)} &#x1F600;\">k" +
                "${Char(0x016F)}${Char(0x0148)} ${Char(0xD83D)}${Char(0xDE00)} &#x10FFFF;</a>",
            apex = 0,
            c14n = "<a t=\"${Char(0x017E)}lu${Char(0x0165)}ou${Char(0x010D)}k${Char(0x00FD)} " +
                "${Char(0xD83D)}${Char(0xDE00)}\">k${Char(0x016F)}${Char(0x0148)} " +
                "${Char(0xD83D)}${Char(0xDE00)} ${Char(0xDBFF)}${Char(0xDFFF)}</a>",
        ),
        Okraj(
            nazev = "signedinfo_jako_odpoved",
            xml = "<Envelope xmlns:ds=\"urn:ds\"><Signature xmlns=\"urn:ds\">\n<SignedInfo>\n  <M A=\"x\"/>\n" +
                "  <R URI=\"#B\">\n    <T><X A=\"y\"/></T>\n  </R>\n</SignedInfo>\n    <V>v</V></Signature>" +
                "</Envelope>",
            apex = 2,
            c14n = "<SignedInfo xmlns=\"urn:ds\">\n  <M A=\"x\"></M>\n  <R URI=\"#B\">\n    <T><X A=\"y\"></X>" +
                "</T>\n  </R>\n</SignedInfo>",
        ),
        Okraj(
            nazev = "prefix_jen_atributem_predeklarovany_u_potomka",
            xml = "<r xmlns:p=\"urn:1\"><a p:x=\"1\"><b xmlns:p=\"urn:2\" p:y=\"2\"><c p:z=\"3\"/></b></a></r" +
                ">",
            apex = 1,
            c14n = "<a xmlns:p=\"urn:1\" p:x=\"1\"><b xmlns:p=\"urn:2\" p:y=\"2\"><c p:z=\"3\"></c></b></a>",
        ),
        Okraj(
            nazev = "prefix_jen_atributem_stejna_predeklarace",
            xml = "<r xmlns:p=\"urn:1\"><a p:x=\"1\"><b xmlns:p=\"urn:1\" p:y=\"2\"><c xmlns:p=\"urn:2\"/></b" +
                "></a></r>",
            apex = 1,
            c14n = "<a xmlns:p=\"urn:1\" p:x=\"1\"><b p:y=\"2\"><c></c></b></a>",
        ),
        Okraj(
            nazev = "dva_prefixy_stejne_uri_prvek_atribut",
            xml = "<r xmlns:p=\"urn:s\" xmlns:q=\"urn:s\"><p:a q:x=\"1\" p:y=\"2\"><q:b p:z=\"3\"/></p:a></r>",
            apex = 1,
            c14n = "<p:a xmlns:p=\"urn:s\" xmlns:q=\"urn:s\" q:x=\"1\" p:y=\"2\"><q:b p:z=\"3\"></q:b></p:a>",
        ),
        Okraj(
            nazev = "dva_prefixy_stejne_uri_razeni",
            xml = "<a xmlns:q=\"urn:s\" xmlns:p=\"urn:s\" xmlns:r=\"urn:r\" q:b=\"1\" r:a=\"2\" p:a=\"3\"/>",
            apex = 0,
            c14n = "<a xmlns:p=\"urn:s\" xmlns:q=\"urn:s\" xmlns:r=\"urn:r\" r:a=\"2\" p:a=\"3\" q:b=\"1\"></a" +
                ">",
        ),
        Okraj(
            nazev = "xmlns_prazdny_u_prefixovaneho_pod_vychozim",
            xml = "<a xmlns=\"urn:d\"><p:b xmlns:p=\"urn:p\" xmlns=\"\"><c/><p:d/></p:b><e/></a>",
            apex = 0,
            c14n = "<a xmlns=\"urn:d\"><p:b xmlns:p=\"urn:p\"><c xmlns=\"\"></c><p:d></p:d></p:b><e></e></a>",
        ),
        Okraj(
            nazev = "xmlns_prazdny_u_prefixovaneho_apex",
            xml = "<a xmlns=\"urn:d\"><p:b xmlns:p=\"urn:p\" xmlns=\"\"><c/><p:d/></p:b><e/></a>",
            apex = 1,
            c14n = "<p:b xmlns:p=\"urn:p\"><c></c><p:d></p:d></p:b>",
        ),
        Okraj(
            nazev = "vychozi_nepouzity_prefixovanym_prvkem_ani_atributem",
            xml = "<p:a xmlns=\"urn:d\" xmlns:p=\"urn:p\" x=\"1\"><b y=\"2\"/></p:a>",
            apex = 0,
            c14n = "<p:a xmlns:p=\"urn:p\" x=\"1\"><b xmlns=\"urn:d\" y=\"2\"></b></p:a>",
        ),
        Okraj(
            nazev = "deklarace_o_dve_urovne_vys",
            xml = "<p:r xmlns:p=\"urn:p\" xmlns=\"urn:d\"><a><b><c p:x=\"1\"><p:d/></c></b></a></p:r>",
            apex = 0,
            c14n = "<p:r xmlns:p=\"urn:p\"><a xmlns=\"urn:d\"><b><c p:x=\"1\"><p:d></p:d></c></b></a></p:r>",
        ),
        Okraj(
            nazev = "deklarace_o_dve_urovne_vys_apex_uprostred",
            xml = "<p:r xmlns:p=\"urn:p\" xmlns=\"urn:d\"><a><b><c p:x=\"1\"><p:d/></c></b></a></p:r>",
            apex = 2,
            c14n = "<b xmlns=\"urn:d\"><c xmlns:p=\"urn:p\" p:x=\"1\"><p:d></p:d></c></b>",
        ),
        Okraj(
            nazev = "deklarace_predka_az_u_sourozencu",
            xml = "<r xmlns:p=\"urn:p\"><a><b><p:c><p:d/></p:c><p:e/></b></a></r>",
            apex = 1,
            c14n = "<a><b><p:c xmlns:p=\"urn:p\"><p:d></p:d></p:c><p:e xmlns:p=\"urn:p\"></p:e></b></a>",
        ),
        Okraj(
            nazev = "sourozenci_nepreberou_deklarace",
            xml = "<r><a xmlns=\"urn:1\"/><b/><p:a xmlns:p=\"urn:1\"/><p:a xmlns:p=\"urn:2\"/><c><p:f xmlns:p" +
                "=\"urn:2\"/></c></r>",
            apex = 0,
            c14n = "<r><a xmlns=\"urn:1\"></a><b></b><p:a xmlns:p=\"urn:1\"></p:a><p:a xmlns:p=\"urn:2\"></p:a" +
                "><c><p:f xmlns:p=\"urn:2\"></p:f></c></r>",
        ),
        Okraj(
            nazev = "znakove_odkazy_cr_tab_lf",
            xml = "<a x=\"&#13;&#9;&#10;\" y=\"a&#13;&#10;b&#9;c\" z=\"&#xD;&#xA;&#x9;\">&#13;&#9;&#10;x&#13;" +
                "&#10;y&#xD;</a>",
            apex = 0,
            c14n = "<a x=\"&#xD;&#x9;&#xA;\" y=\"a&#xD;&#xA;b&#x9;c\" z=\"&#xD;&#xA;&#x9;\">&#xD;\t\nx&#xD;\ny" +
                "&#xD;</a>",
        ),
        Okraj(
            nazev = "znakove_odkazy_vs_doslovne",
            xml = "<a x=\"\t\n\r\n\" y=\"&#9;&#10;&#13;&#10;\">\t\n\r\n|&#9;&#10;&#13;&#10;</a>",
            apex = 0,
            c14n = "<a x=\"   \" y=\"&#x9;&#xA;&#xD;&#xA;\">\t\n\n|\t\n&#xD;\n</a>",
        ),
        Okraj(
            nazev = "specialni_znaky_text_atribut",
            xml = "<a x=\"&gt;&amp;&lt;&quot;\" y='\"&gt;>' z=\"&apos;'\">&gt;&amp;&lt;&quot;\"&apos;'>]&gt;<" +
                "/a>",
            apex = 0,
            c14n = "<a x=\">&amp;&lt;&quot;\" y=\"&quot;>>\" z=\"''\">&gt;&amp;&lt;\"\"''&gt;]&gt;</a>",
        ),
        Okraj(
            nazev = "base64_s_cr_lf",
            xml = "<v a=\"QUJD&#13;\nREVG\">QUJD&#13;\nREVG&#13;\nR0g=</v>",
            apex = 0,
            c14n = "<v a=\"QUJD&#xD; REVG\">QUJD&#xD;\nREVG&#xD;\nR0g=</v>",
        ),
        Okraj(
            nazev = "base64_s_cr_lf_v_potomcich",
            xml = "<r xmlns=\"urn:ds\"><SignatureValue>QUJD&#13;\nREVG&#13;\n</SignatureValue><X509Certificat" +
                "e>\nTUlJ&#xD;\n</X509Certificate></r>",
            apex = 0,
            c14n = "<r xmlns=\"urn:ds\"><SignatureValue>QUJD&#xD;\nREVG&#xD;\n</SignatureValue><X509Certificat" +
                "e>\nTUlJ&#xD;\n</X509Certificate></r>",
        ),
        Okraj(
            nazev = "prazdne_prvky_samouzavrene_vs_par",
            xml = "<r><a/><a></a><a> </a><a\n/><a\t></a\n></r>",
            apex = 0,
            c14n = "<r><a></a><a></a><a> </a><a></a><a></a></r>",
        ),
        Okraj(
            nazev = "razeni_atributu_uri_a_lokalni_jmeno",
            xml = "<a xmlns:z=\"urn:a\" xmlns:y=\"urn:b\" xmlns:x=\"urn:a2\" y:b=\"1\" z:c=\"2\" x:a=\"3\" z:" +
                "a=\"4\" c=\"5\" a=\"6\"/>",
            apex = 0,
            c14n = "<a xmlns:x=\"urn:a2\" xmlns:y=\"urn:b\" xmlns:z=\"urn:a\" a=\"6\" c=\"5\" z:a=\"4\" z:c=\"" +
                "2\" x:a=\"3\" y:b=\"1\"></a>",
        ),
        Okraj(
            nazev = "razeni_uri_ascii_interpunkce",
            xml = "<a xmlns:a=\"urn:x-\" xmlns:b=\"urn:x.\" xmlns:c=\"urn:x_\" xmlns:d=\"urn:xA\" d:k=\"1\" c" +
                ":k=\"2\" b:k=\"3\" a:k=\"4\"/>",
            apex = 0,
            c14n = "<a xmlns:a=\"urn:x-\" xmlns:b=\"urn:x.\" xmlns:c=\"urn:x_\" xmlns:d=\"urn:xA\" a:k=\"4\" b" +
                ":k=\"3\" d:k=\"1\" c:k=\"2\"></a>",
        ),
        Okraj(
            nazev = "atributy_bez_ns_a_s_ns_stejne_lokalni",
            xml = "<a xmlns:p=\"urn:p\" p:a=\"1\" a=\"2\" b=\"3\" p:b=\"4\"><b xmlns:q=\"urn:p\" q:b=\"5\" b=" +
                "\"6\"/></a>",
            apex = 0,
            c14n = "<a xmlns:p=\"urn:p\" a=\"2\" b=\"3\" p:a=\"1\" p:b=\"4\"><b xmlns:q=\"urn:p\" b=\"6\" q:b=" +
                "\"5\"></b></a>",
        ),
        Okraj(
            nazev = "inclusive_namespaces_jen_data",
            xml = "<ds:SignedInfo xmlns:ds=\"urn:ds\" xmlns:soap=\"urn:s\" xmlns=\"urn:d\"><ds:Canonicalizati" +
                "onMethod Algorithm=\"http://www.w3.org/2001/10/xml-exc-c14n#\"><ec:InclusiveNamespaces xml" +
                "ns:ec=\"http://www.w3.org/2001/10/xml-exc-c14n#\" PrefixList=\"#default soap\"/></ds:Canon" +
                "icalizationMethod></ds:SignedInfo>",
            apex = 0,
            c14n = "<ds:SignedInfo xmlns:ds=\"urn:ds\"><ds:CanonicalizationMethod Algorithm=\"http://www.w3.or" +
                "g/2001/10/xml-exc-c14n#\"><ec:InclusiveNamespaces xmlns:ec=\"http://www.w3.org/2001/10/xml" +
                "-exc-c14n#\" PrefixList=\"#default soap\"></ec:InclusiveNamespaces></ds:CanonicalizationMe" +
                "thod></ds:SignedInfo>",
        ),
    )

    /** Náhodné dokumenty v profilu (semínko 20261216) pro diferenciální srovnání s lxml. */
    val NAHODNE: List<Okraj> = listOf(
        Okraj(
            nazev = "n00",
            xml = "<a.b\nId='> \" '><a-b\nxmlns:p.1='urn:a-'><p.1:b p.1:a-b=''  p.1:a.b=\"\r&gt;&#10;\r\n\"/>" +
                "\r\n&#9;&#9;'</a-b\n><Id  p:Id=''\np.1:_='${Char(0x017E)}'  xmlns:p='urn:a' p:B=\"#\" xmln" +
                "s:p.1=\"urn:b\"><a-b xmlns:soap='http://x.cz/n#'><B\r_=\"${Char(0x017E)}\"\nId=\"'" +
                "${Char(0x017E)}\" p.1:a.b='&#x1F600;/'><p:a-b\nB='#${Char(0x017E)}&#9;'\tId='\r\n\n\"'  xm" +
                "lns=\"\"></p:a-b ><x>&lt;&#10;'<_\na.b=\"x''\"\rxmlns:soap='urn:a-'>&apos;<soap:a  a-b='&#" +
                "13;${Char(0x017E)}' />\n</_ ></x></B>&apos;&amp;\t</a-b></Id >&#13;\r\n</a.b>",
            apex = 9,
            c14n = "<soap:a xmlns:soap=\"urn:a-\" a-b=\"&#xD;${Char(0x017E)}\"></soap:a>",
        ),
        Okraj(
            nazev = "n01",
            xml = "<soap:a a.b=\"&gt;x=\t\"\rB=\"\"\nxmlns:soap='urn:a'\nsoap:_=''><Id\nb=''>QUJD&#13;\n<B\r" +
                "\nxmlns=\"urn:a:b\">&quot;\r&gt;</B ><p:a\tId=\"'\r\n#=\" xmlns:p='urn:a-'>x&quot;&lt;\tQU" +
                "JD&#13;\n</p:a\n></Id >&#10;\"</soap:a >",
            apex = 2,
            c14n = "<B xmlns=\"urn:a:b\">\"\n&gt;</B>",
        ),
        Okraj(
            nazev = "n02",
            xml = "<a\rp:x=\"&#10;>&#x1F600;\"\rxmlns:p=\"http://x.cz/n#\"\txmlns='urn:a:b'  xmlns:soapenv=\"" +
                "urn:a:b\"\n/>",
            apex = 0,
            c14n = "<a xmlns=\"urn:a:b\" xmlns:p=\"http://x.cz/n#\" p:x=\"&#xA;>${Char(0xD83D)}${Char(0xDE00)}" +
                "\"></a>",
        ),
        Okraj(
            nazev = "n03",
            xml = "<x\tId=\"=\r\n&quot;\">&#9;&gt;&amp;<a  x='${Char(0x017E)}'\na.b='\t=\"'>\"&#xD;&#xA;<x\r" +
                "\nb='=#'  _=\"\" a=\"&lt;${Char(0x017E)}>\">'&apos;x<a-b\r\nx='${Char(0x017E)}x'  xmlns:p." +
                "1='urn:a'><_ p.1:a.b='&#10;'\nb='\t'>${Char(0x017D)}&quot;QUJD&#13;\n" +
                "${Char(0xD83D)}${Char(0xDE00)}</_ ><x\r\np.1:Id='\t'\nb=\"\r\"  p.1:_='' /></a-b ><a-b  _x" +
                ":x=\"&amp;\"  xmlns=\"urn:a-\"\rId=\"&#9;'/\"\txmlns:_x=\"urn:b\">&#13;${Char(0x017D)}'>&#" +
                "13;<soapenv:b  xmlns:soapenv=\"urn:b\"\ra.b=\"&quot;>\"><a  xmlns:q='urn:a-'>>&apos; </a>" +
                "${Char(0x017D)}<B\rxmlns:soapenv=\"urn:b\"/>>${Char(0xD83D)}${Char(0xDE00)}QUJD&#13;\n</so" +
                "apenv:b ></a-b></x>\tQUJD&#13;\n \"</a>'&#xD;&#xA;</x\n>",
            apex = 6,
            c14n = "<a-b xmlns=\"urn:a-\" xmlns:_x=\"urn:b\" Id=\"&#x9;'/\" _x:x=\"&amp;\">&#xD;" +
                "${Char(0x017D)}'&gt;&#xD;<soapenv:b xmlns:soapenv=\"urn:b\" a.b=\"&quot;>\"><a>&gt;' </a>" +
                "${Char(0x017D)}<B></B>&gt;${Char(0xD83D)}${Char(0xDE00)}QUJD&#xD;\n</soapenv:b></a-b>",
        ),
        Okraj(
            nazev = "n04",
            xml = "<soap:b\nsoap:Id='>\r\n/&amp;'\nxmlns:soap=\"urn:A\">\t&#x1F600;<a.b\rxmlns:q=\"urn:a:b\"" +
                "\ta.b='${Char(0x017E)}\r\n'\rId='>' a-b=\"\"><x\r\nxmlns:A='urn:a:b'\r\nsoap:_=\"\">x'</x" +
                "\n><soap:a  a-b='&#x1F600;>'\tsoap:Id=''>&apos;</soap:a\n></a.b\n></soap:b>",
            apex = 2,
            c14n = "<x xmlns:soap=\"urn:A\" soap:_=\"\">x'</x>",
        ),
        Okraj(
            nazev = "n05",
            xml = "<_\r\na-b=\"#&lt;&gt;\"\r\n_='\n&#x1F600;' a=\"/&amp;\"><_  xmlns:_x=\"urn:b\"\t_x:a=''\ra" +
                "=\"\"  a-b=\"\n/\"><a.b\nxmlns:soapenv='urn:a-'>\n<soapenv:a>\r&#13;QUJD&#13;\n&#x1F600;<s" +
                "oapenv:x\nxmlns:p.1=\"http://x.cz/n#\"\r\nxmlns=\"urn:a\"\tx=\"&amp;&gt;&#13;\"\nxmlns:soa" +
                "penv='urn:A' /></soapenv:a\n><soapenv:x  _='&#x1F600;'\rsoapenv:B=\"\">&#9;&gt;<_x:a.b\t_x" +
                ":a-b=\"&#13;\r\n&#10;&amp;\"  _x:x='\"#\t'\r\na='&#10;&#32;'>QUJD&#13;\n \r\n<x\rsoapenv:I" +
                "d=\"/\"\r\n_x:x='&#10;&gt;&amp;'\nb=\"\"></x\n></_x:a.b ><soapenv:B xmlns='urn:a'><_\tsoap" +
                "env:_=\"${Char(0x017E)}&quot;\r\n/\"> \"${Char(0x017D)}\n\tx&#x1F600;&#13;&lt;&#10;" +
                "${Char(0xD83D)}${Char(0xDE00)}</_> ${Char(0x017D)}&#9;</soapenv:B >${Char(0x017D)}</soapen" +
                "v:x></a.b\n></_\n> &#9;${Char(0xD83D)}${Char(0xDE00)}x</_>",
            apex = 6,
            c14n = "<_x:a.b xmlns:_x=\"urn:b\" a=\"&#xA; \" _x:a-b=\"&#xD; &#xA;&amp;\" _x:x=\"&quot;# \">QUJD" +
                "&#xD;\n \n<x xmlns:soapenv=\"urn:a-\" b=\"\" soapenv:Id=\"/\" _x:x=\"&#xA;>&amp;\"></x></_" +
                "x:a.b>",
        ),
        Okraj(
            nazev = "n06",
            xml = "<B\rsoapenv:x=''\nxmlns:p='urn:a:b'\nxmlns:soapenv=\"urn:b\" xmlns=\"urn:a-\"><b  a.b='\t&" +
                "lt;&#13;'><a\rB=\"&#32; #\"\ra.b='&#9;\r\r>' xmlns:soapenv=\"urn:A\"\na=\"\"><Id\rxmlns:_x" +
                "=\"urn:b\"\tb='&lt;&gt;' x='&#9;xx'><B\rxmlns='urn:b'><x xmlns:A=\"urn:A\"\txmlns:p=\"http" +
                "://x.cz/n#\"  x='${Char(0x017E)}\r\n\n&apos;'><b\tsoapenv:B='&#10;&apos; ' a=\"\r\"></b\n>" +
                "&#9;x&amp;<a-b soapenv:Id=\"#\r\n\n\" a-b=\"${Char(0x017E)}\"\txmlns:q=\"urn:A\"\r\nxmlns:" +
                "soap=\"urn:a:b\"  xmlns='' /></x\n>&#13;&#10;\r&#13;&apos;&#x1F600;&apos;</B\n></Id\n><soa" +
                "penv:a p:_=\"${Char(0x017E)}x#\"\rxmlns:q='urn:b'\r\nxmlns:soapenv=\"urn:b\"/></a ><A:b\nx" +
                "mlns:A=\"http://x.cz/n#\"\nxmlns:q='urn:a-'\r\na.b=\"&amp;\"  p:B=\"&#x1F600;&#32;#\"\tB=" +
                "\"\">&gt;\r\n&#9;</A:b >&gt;&#x1F600;&gt;&lt;\"</b>&#xD;&#xA;\rx&#xD;&#xA;&quot; " +
                "${Char(0xD83D)}${Char(0xDE00)}</B>",
            apex = 3,
            c14n = "<Id xmlns=\"urn:a-\" b=\"&lt;>\" x=\"&#x9;xx\"><B xmlns=\"urn:b\"><x x=\"${Char(0x017E)}  " +
                "'\"><b xmlns:soapenv=\"urn:A\" a=\" \" soapenv:B=\"&#xA;' \"></b>\tx&amp;<a-b xmlns=\"\" x" +
                "mlns:soapenv=\"urn:A\" a-b=\"${Char(0x017E)}\" soapenv:Id=\"#  \"></a-b></x>&#xD;\n\n&#xD;" +
                "'${Char(0xD83D)}${Char(0xDE00)}'</B></Id>",
        ),
        Okraj(
            nazev = "n07",
            xml = "<Id  B=\"\" a-b='\t\"'\n_='&#9;'>${Char(0x017D)}&#13;</Id>",
            apex = 0,
            c14n = "<Id B=\"\" _=\"&#x9;\" a-b=\" &quot;\">${Char(0x017D)}&#xD;</Id>",
        ),
        Okraj(
            nazev = "n08",
            xml = "<b b='&apos; #'\nId='&gt; \"' xmlns:soapenv='urn:a'><Id\nxmlns=''><soapenv:a\ra=\"&#10;&#1" +
                "0;=\"><soapenv:b\nsoapenv:a.b=' =>\"'>${Char(0xD83D)}${Char(0xDE00)}" +
                "${Char(0xD83D)}${Char(0xDE00)}<soap:a.b\r\nxmlns:soap=\"urn:b\">&#xD;&#xA;&#9;&gt;xQUJD&#1" +
                "3;\n\"</soap:a.b\n>&#9;x</soapenv:b>x&apos;${Char(0x017D)}&#10;\r</soapenv:a></Id\n>&#x1F6" +
                "00;\tx&#x1F600;\t</b >",
            apex = 2,
            c14n = "<soapenv:a xmlns:soapenv=\"urn:a\" a=\"&#xA;&#xA;=\"><soapenv:b soapenv:a.b=\" =>&quot;\">" +
                "${Char(0xD83D)}${Char(0xDE00)}${Char(0xD83D)}${Char(0xDE00)}<soap:a.b xmlns:soap=\"urn:b\"" +
                ">&#xD;\n\t&gt;xQUJD&#xD;\n\"</soap:a.b>\tx</soapenv:b>x'${Char(0x017D)}\n\n</soapenv:a>",
        ),
        Okraj(
            nazev = "n09",
            xml = "<a b=\"x\"><B\na-b=\"&#10;#\r\n'\"  Id=''></B ><a-b\t_='&#x1F600;\t${Char(0x017E)}'\tId=''" +
                "\txmlns:p.1=\"urn:a\"\ta-b=\"=>${Char(0x017E)}&gt;\"></a-b\n><b\rxmlns:soapenv=\"urn:a\" s" +
                "oapenv:a.b=''\ta-b=\"&#10;&lt;&lt;=\"\r\nx='&#32;#'><soapenv:a-b\tx='#&#9; '\na=\"\"></soa" +
                "penv:a-b><soapenv:a>&gt;<soapenv:a.b\nsoapenv:a.b='&amp;&#9;'>>&#xD;&#xA;&amp;<x\rxmlns='u" +
                "rn:a:b'\ta-b=\"\">> \"&quot;&lt;</x\n><_\nxmlns:q=\"http://x.cz/n#\">&#x1F600;&#x1F600;&#1" +
                "0;x<_\tId=\"\"  xmlns:p.1='urn:A'>${Char(0xD83D)}${Char(0xDE00)}&gt;x&#xD;&#xA;</_ >&#x1F6" +
                "00;></_\n></soapenv:a.b >\r\n&#13;${Char(0x017D)}\r\n</soapenv:a >QUJD&#13;\n\"" +
                "${Char(0x017D)}</b\n></a>",
            apex = 4,
            c14n = "<soapenv:a-b xmlns:soapenv=\"urn:a\" a=\"\" x=\"#&#x9; \"></soapenv:a-b>",
        ),
        Okraj(
            nazev = "n10",
            xml = "<a\r\na-b=\"&#13;>\t\t\"><a\ra=\"\t\n\">&apos;<x\r\nxmlns:soap='urn:a-'><soap:a-b  _=\"\r&" +
                "#32;\r\n\t\">\r\n&quot;</soap:a-b\n>QUJD&#13;\n\"</x ><soap:b\r\nxmlns='urn:a-'\rxmlns:soa" +
                "p=\"urn:a:b\">\t\"&#9;x</soap:b><_x:b\nxmlns:A='urn:a-'\n_x:a-b=\"\r\n&lt;&#9;\"\rxmlns:q=" +
                "'urn:b'  xmlns:_x=\"urn:a\">\t\n&lt;&gt;\n</_x:b\n></a><_><a-b\ra=\"#\r&#13;\"><Id\r\na=\"" +
                "\"><a.b>x'&quot;\r\nQUJD&#13;\n</a.b >&lt;&quot;\r\n</Id>&quot;&#10;" +
                "${Char(0xD83D)}${Char(0xDE00)}</a-b\n>\r\n\n>&#9;\"\"</_ ></a>",
            apex = 8,
            c14n = "<Id a=\"\"><a.b>x'\"\nQUJD&#xD;\n</a.b>&lt;\"\n</Id>",
        ),
        Okraj(
            nazev = "n11",
            xml = "<a.b\r\na.b='&#10;>'\r\na-b='&#32;\t&#13;'><b\rxmlns:soapenv=\"urn:a-\"><b\r\nxmlns=\"urn:" +
                "b\"\tsoap:a=\"\r\"\nxmlns:soap=\"http://x.cz/n#\">&quot;'&#9;&lt;<B  soap:Id=\"&#10;'\"  x" +
                "mlns=\"\"\tb=\"&#13;\"><soapenv:a\r\nxmlns:_x=\"http://x.cz/n#\"\r\nxmlns:soap=\"urn:a:b\"" +
                "\r\nxmlns:p.1='urn:a-'>&#10;<_\rsoap:Id=\"\"\ta.b=\"&lt;&quot;&#32;\" /></soapenv:a\n>&#10" +
                ";&amp;\n&#13;</B></b\n></b></a.b >",
            apex = 1,
            c14n = "<b><b xmlns=\"urn:b\" xmlns:soap=\"http://x.cz/n#\" soap:a=\" \">\"'\t&lt;<B xmlns=\"\" b=" +
                "\"&#xD;\" soap:Id=\"&#xA;'\"><soapenv:a xmlns:soapenv=\"urn:a-\">\n<_ xmlns:soap=\"urn:a:b" +
                "\" a.b=\"&lt;&quot; \" soap:Id=\"\"></_></soapenv:a>\n&amp;\n&#xD;</B></b></b>",
        ),
        Okraj(
            nazev = "n12",
            xml = "<B\rxmlns:soap='urn:A'\nB='&apos;&apos;${Char(0x017E)}&lt;'\nxmlns:A=\"urn:a:b\"  a.b='" +
                "${Char(0x017E)}'></B>",
            apex = 0,
            c14n = "<B B=\"''${Char(0x017E)}&lt;\" a.b=\"${Char(0x017E)}\"></B>",
        ),
        Okraj(
            nazev = "n13",
            xml = "<A:a\txmlns:p=\"urn:b\" xmlns:A='urn:b'>&#xD;&#xA;<A:Id A:B=\"'\t'\"\rxmlns:q='urn:a:b'\rB" +
                "=\">&#x1F600;#&amp;\"\rA:a-b=\"\n==&quot;\"\txmlns=\"\"><p:a-b\tp:x='&#32;\t'/><_ xmlns=\"" +
                "urn:a:b\"\nxmlns:_x=\"urn:A\" xmlns:soapenv=\"urn:a:b\" x=\"\">\t<q:_\rq:b='&lt;&#x1F600;>" +
                "='\rxmlns:soap='urn:b'><a><A:_  xmlns:p=\"urn:A\"\n_x:x=\"\"\rxmlns=\"\"\na-b=\"&#32;\">&q" +
                "uot;>&lt;<p:a\rxmlns:soap=\"http://x.cz/n#\">${Char(0x017D)}&quot;&quot;${Char(0x017D)}xx " +
                "</p:a ><a.b\r\nxmlns:soap=\"urn:A\" xmlns:q=\"urn:a\"\n_x:B='=&apos;&#9;'>&amp;&gt;</a.b >" +
                "</A:_ >&quot;'\"<p:b\tsoapenv:x=\"&#13; \"\rsoapenv:B=\"x${Char(0x017E)}\r\"\txmlns:q='urn" +
                ":A'>\r&gt;QUJD&#13;\n&#13;&gt;\"&quot;x\r\n</p:b>&lt;&lt;\"</a\n>&#x1F600;&#9;''&#13;</q:_" +
                " >&lt;</_\n>\r\n\"&amp;</A:Id\n>&lt;QUJD&#13;\n\r</A:a\n>",
            apex = 9,
            c14n = "<p:b xmlns:p=\"urn:b\" xmlns:soapenv=\"urn:a:b\" soapenv:B=\"x${Char(0x017E)} \" soapenv:x" +
                "=\"&#xD; \">\n&gt;QUJD&#xD;\n&#xD;&gt;\"\"x\n</p:b>",
        ),
        Okraj(
            nazev = "n14",
            xml = "<Id\r\nx=\"\"><B  b=\"x\"><x\nId=\"&#9;'\" xmlns:q='urn:a:b'\r\nxmlns:soapenv='urn:a:b'\tx" +
                "mlns:p=\"urn:A\"><q:B\rx=\">\" Id=\"\r\n&#10;x\">'</q:B ><B  xmlns:p.1=\"urn:a\"><soapenv:" +
                "x\txmlns:soapenv=\"urn:A\"\nB=\"#\"\r\nId='&#13;\r\n' xmlns=''>\"${Char(0x017D)}\t<p.1:a-b" +
                ">&#xD;&#xA;&quot;>&quot;&apos;<Id\np:_=\"\"\nq:_=\"&#32;&#13;\" p:B=\"\">&#x1F600;&#13;x&#" +
                "xD;&#xA;&gt;</Id></p.1:a-b >>&#xD;&#xA;\r\n</soapenv:x><p.1:a-b\nb=\"=&lt;#\"\na.b=\"&quot" +
                ";\r\n\t&amp;\"\np:b=\"&#10;&gt;\">&#10;<a\rxmlns=\"urn:a\"\txmlns:soap=\"urn:a-\">\"&#x1F6" +
                "00;QUJD&#13;\n\t</a >\"\"&#9;</p.1:a-b\n>${Char(0x017D)}\r&gt;</B>&amp;&#9;</x></B> \"QUJD" +
                "&#13;\n&#xD;&#xA;</Id >",
            apex = 6,
            c14n = "<p.1:a-b xmlns:p.1=\"urn:a\">&#xD;\n\"&gt;\"'<Id xmlns:p=\"urn:A\" xmlns:q=\"urn:a:b\" p:B" +
                "=\"\" p:_=\"\" q:_=\" &#xD;\">${Char(0xD83D)}${Char(0xDE00)}&#xD;x&#xD;\n&gt;</Id></p.1:a-" +
                "b>",
        ),
        Okraj(
            nazev = "n15",
            xml = "<x p:a.b=\"\"\nx='  &#10;'\rxmlns:p=\"urn:a:b\" p:x=''><B\ta.b='&gt;&gt;#'\r\nxmlns:_x='ur" +
                "n:a:b'><_\r\np:a='>&#10;#/'>\t&#10;\"x>>QUJD&#13;\n<p:Id\r\nxmlns:p.1=\"urn:a-\"\txmlns:q=" +
                "\"urn:A\"\n_x:a-b=\"'\"  xmlns:soapenv=\"urn:a\"></p:Id></_ >\n</B><a\nxmlns:A=\"urn:A\"\r" +
                "\nxmlns:soap='urn:A'\nsoap:x='&#x1F600;&#x1F600;='\tA:b=\"&lt;\"\tp:_='='>\r\n\"</a><p:x\n" +
                "xmlns='urn:a:b'><_\ra.b='#\r\n\"&apos;' xmlns:q=\"urn:a\"><soap:a\nxmlns:soap='urn:a'><soa" +
                "p:x\rxmlns:_x='urn:a'  xmlns='urn:a'>QUJD&#13;\n<a.b\tq:Id=\"> \" b='&amp;&#10;'\r\nxmlns:" +
                "q=\"urn:a:b\"\tB=\"\"> &amp;&#13;&amp;\r \t&#9;</a.b >&#xD;&#xA;>>\"</soap:x\n>\t> &#10;&#" +
                "13;</soap:a >\n&#13;&apos;&amp;>x</_ >&#9;&#13;&apos;&amp;\r\nxQUJD&#13;\n</p:x></x\n>",
            apex = 2,
            c14n = "<_ xmlns:p=\"urn:a:b\" p:a=\">&#xA;#/\">\t\n\"x&gt;&gt;QUJD&#xD;\n<p:Id xmlns:_x=\"urn:a:b" +
                "\" _x:a-b=\"'\"></p:Id></_>",
        ),
        Okraj(
            nazev = "n16",
            xml = "<q:a-b\txmlns:q='urn:b' xmlns=\"urn:a\"><q:_\r\nq:_=''  xmlns:_x='urn:a-'><q:_\nxmlns:soap" +
                "='urn:a:b'  xmlns:A=\"urn:A\"\r\nxmlns:q='urn:a'><x\r\nq:a.b=\">&amp;# \">&quot;&#9;&#9;<s" +
                "oap:b>&#10;${Char(0x017D)}</soap:b ><soapenv:a-b\ra.b=\"#'\"  xmlns:q='urn:b'\txmlns:soape" +
                "nv='urn:a-' a=\"&#9;\"><B  xmlns:p='urn:a-'\txmlns:p.1=\"urn:A\"\tp.1:x=\"\"></B\n><_>&quo" +
                "t;'<q:x\rB=''\t_=\"&#x1F600; \"  soapenv:Id=\"x\n/\"\nxmlns:p.1='urn:b'\rxmlns:soapenv='ur" +
                "n:a'></q:x><_x:a.b\ta=\"\r x\" xmlns:soapenv='urn:a:b'\nxmlns:p.1='urn:a-'>&apos;&#x1F600;" +
                "\t${Char(0xD83D)}${Char(0xDE00)}&apos;${Char(0xD83D)}${Char(0xDE00)}&#x1F600;</_x:a.b ></_" +
                "\n></soapenv:a-b ></x\n>\n</q:_ >x\n${Char(0xD83D)}${Char(0xDE00)}</q:_>x>&apos;\r\"" +
                "${Char(0xD83D)}${Char(0xDE00)}</q:a-b >",
            apex = 7,
            c14n = "<_ xmlns=\"urn:a\">\"'<q:x xmlns:q=\"urn:b\" xmlns:soapenv=\"urn:a\" B=\"\" _=\"" +
                "${Char(0xD83D)}${Char(0xDE00)} \" soapenv:Id=\"x /\"></q:x><_x:a.b xmlns:_x=\"urn:a-\" a=" +
                "\"  x\">'${Char(0xD83D)}${Char(0xDE00)}\t${Char(0xD83D)}${Char(0xDE00)}'" +
                "${Char(0xD83D)}${Char(0xDE00)}${Char(0xD83D)}${Char(0xDE00)}</_x:a.b></_>",
        ),
        Okraj(
            nazev = "n17",
            xml = "<p.1:b\nxmlns:p.1=\"urn:a\"\r\np.1:b=\"&lt;&#x1F600;&lt;&amp;\"\nxmlns=\"urn:A\"\rxmlns:A=" +
                "'urn:a:b'>&quot;&amp;<A:b  xmlns:soap='urn:A'\rsoap:B=\"'&#x1F600;&#32;\"\rxmlns:_x=\"urn:" +
                "a:b\"\ta.b='\n\r&#32;\r\n'\tA:a-b=\"\"><b xmlns:soapenv=\"urn:A\"><_x:Id\txmlns=\"\"\txmln" +
                "s:p.1='urn:a-'>\"&amp;&quot;QUJD&#13;\n\t</_x:Id ><A:x\txmlns=\"\" xmlns:q=\"urn:a\" xmlns" +
                ":p=\"urn:b\">${Char(0x017D)}&apos;&lt;<p.1:B\nxmlns:A='urn:b'\nxmlns:p.1='urn:b'><Id\nB=\"" +
                "\"  soap:a=''\n_x:a.b='#\"\"'></Id\n>&amp;${Char(0x017D)}</p.1:B >&apos;QUJD&#13;\n</A:x>&" +
                "#13;</b ><a.b\rp.1:Id=\"\"><b xmlns:A='urn:a-'>&lt;\"<p.1:_\rx='' xmlns:soapenv='urn:b' xm" +
                "lns='urn:a:b'\nb=\"${Char(0x017E)}x\">\r&#9;&gt;\t&amp;QUJD&#13;\n</p.1:_ >&#9;\r&gt;</b >" +
                "&#9;\"&#9;QUJD&#13;\n\t</a.b >&#13;\n&apos;</A:b\n>\"${Char(0xD83D)}${Char(0xDE00)}" +
                "${Char(0xD83D)}${Char(0xDE00)}</p.1:b >",
            apex = 2,
            c14n = "<b xmlns=\"urn:A\"><_x:Id xmlns:_x=\"urn:a:b\">\"&amp;\"QUJD&#xD;\n\t</_x:Id><A:x xmlns:A=" +
                "\"urn:a:b\">${Char(0x017D)}'&lt;<p.1:B xmlns:p.1=\"urn:b\"><Id xmlns=\"\" xmlns:_x=\"urn:a" +
                ":b\" xmlns:soap=\"urn:A\" B=\"\" soap:a=\"\" _x:a.b=\"#&quot;&quot;\"></Id>&amp;" +
                "${Char(0x017D)}</p.1:B>'QUJD&#xD;\n</A:x>&#xD;</b>",
        ),
        Okraj(
            nazev = "n18",
            xml = "<a-b a='&#32;&#9;>'><p.1:a-b\rxmlns:p.1='urn:a-' xmlns:soapenv=\"urn:A\"\n/><a-b></a-b\n><" +
                "/a-b\n>",
            apex = 1,
            c14n = "<p.1:a-b xmlns:p.1=\"urn:a-\"></p.1:a-b>",
        ),
        Okraj(
            nazev = "n19",
            xml = "<A:a-b\rxmlns:A='http://x.cz/n#'\txmlns:_x='urn:a:b'><B\r\nxmlns:p.1=\"urn:a\"\np.1:a-b='/" +
                "'></B><x xmlns:soapenv='urn:a'\r_=\"\"\nA:b='&apos;#/' /><b\rxmlns:soapenv=\"urn:A\"><_x:B" +
                "  xmlns:A='urn:b'\rA:a='&gt;=>'/><Id\r\nxmlns='urn:A' x=\"&lt;&#9;&#10;\" xmlns:q='urn:a:b" +
                "'\txmlns:soapenv=\"urn:a-\"><A:b\na.b=''\txmlns:soapenv='urn:a-'  xmlns:p.1='urn:A'  xmlns" +
                ":A='http://x.cz/n#' b='\r\r'>&amp;${Char(0xD83D)}${Char(0xDE00)}&#xD;&#xA;\t&#9;&gt;<B xml" +
                "ns:p=\"urn:a-\"\r\na-b=\"\" xmlns:_x='urn:A'  xmlns:A=\"urn:a\"><p:Id\txmlns:p.1='urn:a:b'" +
                "\ra.b=\"&#13;&#32;\"\tA:a-b='&amp;${Char(0x017E)}#&#32;'  xmlns:soapenv=\"urn:a:b\"\rA:B=" +
                "\"\"\txmlns:A='urn:A'> <q:a\na-b=\"\"\r\nxmlns:soapenv='urn:a:b'>&amp;&#x1F600;&amp;&apos;" +
                "&#10;\r&#9;</q:a>${Char(0x017D)}</p:Id>&#10;\r\r\n&#13;\t</B\n></A:b\n>\t>&quot;&lt;QUJD&#" +
                "13;\n</Id>QUJD&#13;\n&gt;</b ></A:a-b >",
            apex = 5,
            c14n = "<Id xmlns=\"urn:A\" x=\"&lt;&#x9;&#xA;\"><A:b xmlns:A=\"http://x.cz/n#\" a.b=\"\" b=\"  \"" +
                ">&amp;${Char(0xD83D)}${Char(0xDE00)}&#xD;\n\t\t&gt;<B a-b=\"\"><p:Id xmlns:A=\"urn:A\" xml" +
                "ns:p=\"urn:a-\" a.b=\"&#xD; \" A:B=\"\" A:a-b=\"&amp;${Char(0x017E)}# \"> <q:a xmlns:q=\"u" +
                "rn:a:b\" a-b=\"\">&amp;${Char(0xD83D)}${Char(0xDE00)}&amp;'\n\n\t</q:a>${Char(0x017D)}</p:" +
                "Id>\n\n\n&#xD;\t</B></A:b>\t&gt;\"&lt;QUJD&#xD;\n</Id>",
        ),
        Okraj(
            nazev = "n20",
            xml = "<a\nId=\">&#32; &#9;\"><_\tId='&amp;'\ta=\"&#32;\" b=\"&amp;\r\n&lt;\"></_\n><soapenv:a.b " +
                " soapenv:B=\"\t&lt;\" xmlns:soapenv=\"http://x.cz/n#\"><a-b>&quot;&amp;</a-b\n><a\r_=\"&#1" +
                "3;&#9;/\"\r\nxmlns=''>>${Char(0xD83D)}${Char(0xDE00)}<Id\r\nsoapenv:B=\"\">&gt;x&#x1F600;<" +
                "/Id></a >&lt;</soapenv:a.b\n><_ Id='>&#32;${Char(0x017E)}'\n_=\"&#10;${Char(0x017E)}\" a-b" +
                "='\"&gt;x&#9;'><_x:a.b\nxmlns:_x='http://x.cz/n#'\tx=' '>\n&#10;<A:Id\n_=\"\" xmlns:soapen" +
                "v='urn:a:b'  xmlns:A=\"urn:a\"><x>\n&#9;\r\n\r\n</x\n>>\r\n&quot;\r&amp;</A:Id\n></_x:a.b " +
                ">&apos; \n</_>${Char(0xD83D)}${Char(0xDE00)}&amp;</a>",
            apex = 3,
            c14n = "<a-b>\"&amp;</a-b>",
        ),
        Okraj(
            nazev = "n21",
            xml = "<soap:b  xmlns:p.1=\"urn:a-\"\rId=\"&#x1F600;# \" p.1:_=\">#\nx\" a-b=\"&gt;&#x1F600;\" xm" +
                "lns:soap=\"http://x.cz/n#\">&apos;QUJD&#13;\n&apos; </soap:b\n>",
            apex = 0,
            c14n = "<soap:b xmlns:p.1=\"urn:a-\" xmlns:soap=\"http://x.cz/n#\" Id=\"" +
                "${Char(0xD83D)}${Char(0xDE00)}# \" a-b=\">${Char(0xD83D)}${Char(0xDE00)}\" p.1:_=\"># x\">" +
                "'QUJD&#xD;\n' </soap:b>",
        ),
        Okraj(
            nazev = "n22",
            xml = "<B  a='&apos;'><b\ta=' &lt;&apos;'><Id\ta.b='#\r\n\t '>'>'<Id  x='&#9;&amp;\r\n'></Id\n></" +
                "Id\n>&#13;</b><p.1:x\r\nB='&gt;=\r\n&#32;'\r\nxmlns:p.1=\"urn:b\"\r\nxmlns:soap='urn:A'\tb" +
                "=\"&lt;&#32;\">&amp;&#13;QUJD&#13;\n<B>&#xD;&#xA;${Char(0xD83D)}${Char(0xDE00)}&quot; QUJD" +
                "&#13;\n</B><p.1:a-b\r\nsoap:_=\"\"  soap:a.b=\"&gt;\"\rsoap:x=\"${Char(0x017E)}>&quot;\"><" +
                "B\rsoap:a=\"\" a.b=\"#&lt;&#x1F600;&#9;\"\r\nxmlns:q=\"urn:A\"\rq:b=\"&#10; \"><soap:a.b\t" +
                "xmlns:soap=\"urn:a\"\r\nq:B='\t'\r\np.1:a=''>&#9;&amp;<Id\r\n_='&#x1F600; \n&lt;'\nxmlns:s" +
                "oap=\"urn:a\"\ra=''>&#13;QUJD&#13;\n\r\n&gt;x\r\n&#13; &#9;</Id >x${Char(0x017D)}</soap:a." +
                "b\n>&quot;&apos;></B >&quot;\"&apos;</p.1:a-b>&#10;\r\n&#x1F600;</p.1:x ></B >",
            apex = 9,
            c14n = "<Id _=\"${Char(0xD83D)}${Char(0xDE00)}  &lt;\" a=\"\">&#xD;QUJD&#xD;\n\n&gt;x\n&#xD; \t</I" +
                "d>",
        ),
        Okraj(
            nazev = "n23",
            xml = "<a\rx=''\r\n_=\"\n&#32;\"><soapenv:a-b\r\nxmlns=\"urn:b\"\r\nxmlns:soapenv=\"urn:a-\" x='&" +
                "#13;' soapenv:a=\"${Char(0x017E)}>&amp;\"\nsoapenv:B='#&#9;'\n/></a>",
            apex = 0,
            c14n = "<a _=\"  \" x=\"\"><soapenv:a-b xmlns:soapenv=\"urn:a-\" x=\"&#xD;\" soapenv:B=\"#&#x9;\" " +
                "soapenv:a=\"${Char(0x017E)}>&amp;\"></soapenv:a-b></a>",
        ),
    )
}
