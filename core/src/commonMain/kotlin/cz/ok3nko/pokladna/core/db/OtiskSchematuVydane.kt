package cz.ok3nko.pokladna.core.db

/**
 * Otisky schématu **vydaných** verzí (docs/32 kap. 5.4): verze → objekt (`typ:název:tabulka`) → povolené otisky.
 * Generátor (`OtiskSchematuGenerator`) je jen přidá k reprodukovaným otiskům (nic navíc nelegalizuje; klíče vydané
 * verze musí přesně odpovídat `databases/N.db`). Mění se **jen při vydání**
 * (checklist `docs/21`); CI (`tools/ci/kontrola-otisku.sh`) ověří, že verze schématu každého tagu `v*` je tady klíčem
 * s neprázdnou mapou a že všechny otisky z `OtiskSchematuData.kt` v tagu jsou i v aktuálním souboru.
 * Dnes nic nevydáno.
 */
internal val OTISKY_VYDANE: Map<Long, Map<String, Set<String>>> = emptyMap()
