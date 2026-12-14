package cz.ok3nko.pokladna.log

import cz.ok3nko.pokladna.core.log.Logovani

/**
 * Logování procesu, pokud ho start už inicializoval (`InstanceLogovani.aktualni`), jinak `null`.
 * Pro vstupní body mimo start (worker, BGTask – PR 7); `inicializujLogovani` volá jen start (docs/27 kap. 2.4).
 */
internal expect fun logovaniProcesu(): Logovani?
