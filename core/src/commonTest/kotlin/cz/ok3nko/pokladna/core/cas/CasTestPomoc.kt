package cz.ok3nko.pokladna.core.cas

import cz.ok3nko.eet.api.EetEnvironment

/** Pomůcky testů hlídání času (docs/29 kap. 13). Čas v s od epochy; 1. 3. 2027 12:00 UTC. */
internal const val TED = 1_803_902_400L

/**
 * `PrijetiFs` z měření: požadavek trval [trvaniMs] (monotónní), hodiny zařízení ukazují [tedOdeslani], FS vrátil
 * `dat_prij` = [datPrij]. [tedOdpovedi] se dopočte z trvání (skok hodin se zadá výslovně).
 */
@Suppress("LongParameterList") // test builder: každé pole `PrijetiFs` jde změnit
internal fun prijeti(
    prostredi: EetEnvironment = EetEnvironment.PLAYGROUND,
    datPrij: Long = TED,
    tedOdeslani: Long = TED,
    monoOdeslani: Long = 100_000L,
    trvaniMs: Long = 0L,
    tedOdpovedi: Long = tedOdeslani + trvaniMs / 1000,
    datTrzby: Long = tedOdeslani,
    datOdesl: Long = tedOdeslani,
    prvni: Boolean = true,
    podpis: Boolean? = true,
    varovani: Set<Int> = emptySet(),
    pokusId: Long = 1,
    trzbaId: Long = 1,
) = PrijetiFs(
    prostredi = prostredi,
    pokusId = pokusId,
    trzbaId = trzbaId,
    datOdeslS = datOdesl,
    datPrijS = datPrij,
    datTrzbyS = datTrzby,
    tedOdeslaniS = tedOdeslani,
    odeslaniMonoMs = monoOdeslani,
    tedOdpovediS = tedOdpovedi,
    odpovedMonoMs = monoOdeslani + trvaniMs,
    varovaniKody = varovani,
    fsNemohlVidet = prvni,
    podpisOveren = podpis,
)

internal fun Mereni.platne(): Mereni.Platne = this as Mereni.Platne

/** Platné měření s odchylkou [odchylkaMs] a nejistotou [nejistotaMs] (kotva v monotónním čase [mono]). */
internal fun platne(
    odchylkaMs: Long,
    nejistotaMs: Long = 1_000,
    mono: Long = 100_000,
    pokus: Long = 1,
    trzba: Long = 1,
    casFsMs: Long = TED * 1000 + 500,
) = Mereni.Platne(odchylkaMs, nejistotaMs, Kotva(casFsMs, mono, nejistotaMs, pokus, trzba))
