package cz.ok3nko.eet.certifikat

import cz.ok3nko.eet.api.EetEnvironment

/**
 * Známá CA EET (docs/31 kap. 3.1, docs/02 kap. 2.1). Hodnoty jsou malá hex bez oddělovačů:
 * [otiskSha256] = SHA-256 DER, [ski] = subjectKeyIdentifier, [subjektSha256] = SHA-256 DER subjektu.
 */
class ZnamaCa internal constructor(
    val prostredi: EetEnvironment,
    val role: Role,
    val otiskSha256: String,
    val ski: String,
    val subjektSha256: String,
    val cn: String,
) {
    enum class Role { ROOT, SUB }

    override fun toString(): String = "ZnamaCa($prostredi, $role, $cn)"
}

/**
 * Sada známých CA. Konstruktor je `internal` (bz d7): produkční kód nemůže podvrženou sadou vyrobit
 * `Shoda(PRODUKCE)` pro libovolný certifikát; jiné sady jen v testech `eet`.
 *
 * Zdroj: veřejné CA certifikáty z https://eet.gov.cz/cs/pro-vyvojare/dokumenty-ke-stazeni (docs/02 kap. 2.1).
 * Hodnoty přepočítává `ZnameCaTest` vlastním parserem a [cz.ok3nko.eet.crypto.Sha256] z DER v testech.
 * Při výměně CA doplnit sem, do docs/02 kap. 2.1 a do vektorů (`tools/eet-verify/gen_test_certs.py`).
 */
class ZnameCa internal constructor(ca: List<ZnamaCa>) {

    /** Nemodifikovatelná kopie (ani `VYCHOZI` nejde změnit přetypováním na `MutableList`). */
    val ca: List<ZnamaCa> = NemennySeznam(ca)

    internal fun najdi(otiskSha256: String, role: ZnamaCa.Role): ZnamaCa? =
        ca.firstOrNull { it.otiskSha256 == otiskSha256 && it.role == role }

    internal fun jeZnameSki(skiHex: String): Boolean = ca.any { it.ski == skiHex }

    companion object {
        val VYCHOZI: ZnameCa = ZnameCa(
            listOf(
                ZnamaCa(
                    EetEnvironment.PRODUKCE,
                    ZnamaCa.Role.ROOT,
                    otiskSha256 = "639554d87815d6893eca4419ec25e8c919984a3d89e92f144cecaeb611197a2f",
                    ski = "4fc507c811e603153fb904a735d6c2f87fdb92ba",
                    subjektSha256 = "07d29cab9f343b195aecdff5d3fa250ba05dbb32d5b5a337e6158d8fa04d13f4",
                    cn = "EETv2 NCA Root CA RSA 09/2026",
                ),
                ZnamaCa(
                    EetEnvironment.PRODUKCE,
                    ZnamaCa.Role.SUB,
                    otiskSha256 = "9f54d1fe6df6869d3565e15b86c4eb2d9b93b558420ea1a046f1bc85bc884ae0",
                    ski = "4afeccd23b39402c917563df1111bc96e9156b64",
                    subjektSha256 = "3c9a2fd8f4cf1ff678102aa20f5ec184c11dd3affc560c659581063f4b389596",
                    cn = "EETv2 NCA SubCA RSA 10/2026",
                ),
                ZnamaCa(
                    EetEnvironment.PLAYGROUND,
                    ZnamaCa.Role.ROOT,
                    otiskSha256 = "61c1e3c7229e9d3289f56d5293db2d7909b849ffce871b5ea01c690a7c604619",
                    ski = "27626c8f489def37f8de841387e8e5280b46e541",
                    subjektSha256 = "c95cf00a0687954ef737dc0554cb506dc29df8013ae7bb792a990652b8736c2e",
                    cn = "playground EETv2 NCA RootCA RSA 05/2026",
                ),
                ZnamaCa(
                    EetEnvironment.PLAYGROUND,
                    ZnamaCa.Role.SUB,
                    otiskSha256 = "464ffc1fc4810caef379310c857b163be1ca3288ebbe3a5de3413e24d60627ca",
                    ski = "9ec23a5940f8da086dad336b451e7b6248495177",
                    subjektSha256 = "dcbcb4343476e9acaa6e0e961eacdff612fa11e32954edd9e25e658f4db8a0ff",
                    cn = "playground EETv2 NCA SubCA RSA 05/2026",
                ),
            ),
        )
    }
}
