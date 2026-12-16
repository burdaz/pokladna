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
    )
}
