@file:OptIn(ExperimentalEncodingApi::class)

package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.api.PodpisOdpovedi
import cz.ok3nko.eet.odesilani.OdeslaniVysledek
import cz.ok3nko.eet.xml.EetResponseParser
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * Skutečná podepsaná odpověď PG `a_prijato` z kroku 0 (docs/37 kap. 3, 10.3, Q3 A): kopie Base64 z
 * `eet/src/commonTest/.../xml/C14nVektory.kt` (SHA-256 7d498373…58e4ab), protože `PodpisOdpovedi.Overen` má
 * `internal` konstruktor a vznikne jen ověřením v parseru. Platnost certifikátu se měří k `dat_prij` vektoru – test
 * nemá časovanou bombu.
 */
internal object OdpovedPgVektor {
    /** `uuid_zpravy` odpovědi. */
    const val UUID = "33a4de19-0289-4734-a38d-aa8fc698cce5"

    /** `pok` odpovědi (PG, `-ff`). */
    const val POK = "c05178b7-6039-489e-ad5f-986a62bc1b91-ff"

    /** `dat_prij` = 2026-12-16T15:18:09+01:00, s od epochy. */
    const val DAT_PRIJ = 1_797_430_689L

    private const val B64 =
        "PD94bWwgdmVyc2lvbj0iMS4wIiBlbmNvZGluZz0iVVRGLTgiPz4KPHNvYXBlbnY6RW52ZWxvcGUgeG1sbnM6ZWV0PSJodHRw" +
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
            "InRydWUiLz48L2VldDpPZHBvdmVkPjwvc29hcGVudjpCb2R5Pjwvc29hcGVudjpFbnZlbG9wZT4="

    /** Surové tělo odpovědi (UTF-8). */
    val telo: String by lazy { Base64.decode(B64).decodeToString() }

    /** Parser s prostředím (jako `KtorEetOdesilac.mapuj`): PG → `Overen`, PRODUKCE → `JineProstredi`. */
    fun prijato(prostredi: EetEnvironment?): EetResult.Prijato =
        EetResponseParser.parse(200, telo, "tx", prostredi) as EetResult.Prijato

    /** `Overen` ze skutečné odpovědi (jen parserem, konstruktor je `internal`). */
    val overen: PodpisOdpovedi.Overen by lazy { prijato(EetEnvironment.PLAYGROUND).podpis as PodpisOdpovedi.Overen }

    fun vysledek(r: EetResult): OdeslaniVysledek = OdeslaniVysledek(r, 40, 1_000)
}
