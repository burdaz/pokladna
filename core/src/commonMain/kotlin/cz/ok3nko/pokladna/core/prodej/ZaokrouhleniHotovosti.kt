package cz.ok3nko.pokladna.core.prodej

import cz.ok3nko.pokladna.core.model.Halere

/**
 * Zaokrouhlení hotovostní platby na celé koruny (docs/36 REQ 2) – **jediný zdroj pravidla** pro UI i `core`
 * (`Doplnek.Zaokrouhleni` v prodeji i storně přepočítá `core` toutéž funkcí).
 *
 * Vrací **doplněk** [Halere], který se k [suma] přičte, aby byla výsledná částka celé Kč: kladný (zaokrouhlení nahoru)
 * nebo záporný (dolů), |doplněk| ≤ 50 haléřů. Polovina (50 hal.) se zaokrouhluje **od nuly**, symetricky pro prodej
 * a storno (rozhodnutí 14. 12. 2026): `10,50 → 11 Kč` (+50), `−10,50 → −11 Kč` (−50), `10,49 → 10 Kč` (−49).
 * Celé koruny dávají 0.
 */
fun zaokrouhleniHotovosti(suma: Halere): Halere = Halere(ValidaceProdeje.zaokrouhleni(suma.hodnota))

/** Částka po zaokrouhlení hotovosti: [suma] + [zaokrouhleniHotovosti] (vždy násobek 100 haléřů). */
fun zaokrouhlenaHotovost(suma: Halere): Halere = Halere(suma.hodnota + zaokrouhleniHotovosti(suma).hodnota)
