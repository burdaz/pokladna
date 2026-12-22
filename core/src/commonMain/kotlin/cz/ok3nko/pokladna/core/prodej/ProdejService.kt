package cz.ok3nko.pokladna.core.prodej

import cz.ok3nko.pokladna.core.model.Doplnek
import cz.ok3nko.pokladna.core.model.DuvodBezVazby
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.NovaPolozka
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.ZpusobVraceni

/**
 * Prodej (docs/25 kap. 2.1, 5): hotově (T1), QR (T2, T2a, T2b), storno (T3), vratka bez vazby (docs/38 kap. 6).
 * Tržba vzniká `CEKA` s Daty serializovanými jednou (první pokus o odeslání je PR 6). Výsledky jsou typované
 * – ven propadá jen `CancellationException`, a to jen před vstupem do transakce; transakce a kroky po commitu běží
 * v `NonCancellable` a po commitu je výsledek vždy [ProdejVysledek.Ok] (kap. 3.2).
 *
 * **Požadavek fáze 4:** UI volá prodej ve scope nezávislém na obrazovce; po zrušení nebo nejasném výsledku
 * načte [posledniTrzba], aby nevznikl dvojí prodej.
 */
@Suppress("TooManyFunctions") // jedna veřejná služba prodeje (docs/25 kap. 2.1)
interface ProdejService {
    /** T1: celá částka hotově; [doplnek] zaokrouhlení (spočítá `core`) nebo spropitné. */
    suspend fun prodejHotove(
        polozky: List<NovaPolozka>,
        celkem: Halere,
        doplnek: Doplnek? = null,
    ): ProdejVysledek<NovaTrzba>

    /** T2: přidělí číslo (= VS v QR) a rezervuje; [castHotove] = hotovostní část kombinované platby (N3). */
    suspend fun rezervujQr(
        polozky: List<NovaPolozka>,
        celkem: Halere,
        castHotove: Halere = Halere(0),
        doplnek: Doplnek? = null,
    ): ProdejVysledek<RezervaceQr>

    /** T2a: ruční „Zaplaceno“ – tržba z rezervace; částky se musí shodovat s rezervací. */
    suspend fun zaplacenoQr(poradCis: String, celkem: Halere, castHotove: Halere): ProdejVysledek<NovaTrzba>

    /**
     * QR zaplacená před restartem řady (docs/25 kap. 5.4, 0.9; rozhodnutí autora 14. 12. 2026, Q1, Q3–Q5 A): Zaplaceno
     * vrátilo `RestartRady` (core zapsal čas stisku), rezervace propadla při volbě nového Z a obsluha potvrdí „platba
     * už přišla“. V jedné transakci vznikne nové QR číslo nového Z (rezervace hned použitá) a tržba `CEKA` s
     * `dat_trzby` = čas stisku, Daty z aktuální konfigurace, položkami propadlé rezervace a auditem vazby
     * `QR_PO_RESTARTU`. Jen pro způsobilé číslo ([ProdejVysledek.RezervaceNeplatna]), jen jednou
     * ([ProdejVysledek.UzVyrizeno]) a s částkami rezervace ([ProdejVysledek.NesouladCastky]).
     *
     * **Požadavek UI fáze 4:** před potvrzením varovat „pokud jste platbu zaevidovali v jiné kopii nebo na jiném
     * zařízení, nepokračujte“ a ukázat čas přidělení čísla.
     */
    suspend fun zaevidujPropadlouQr(poradCis: String, celkem: Halere, castHotove: Halere): ProdejVysledek<NovaTrzba>

    /**
     * Q4 A: obsluha platbu propadlé QR po restartu odmítla (platba nepřišla). Audit a smazání položek rezervace,
     * částky v `rezervace_qr` zůstanou; jen jednou a jen pro způsobilé číslo. Trvalé upozornění
     * `UpozorneniPriOtevreni.PropadlaQrPoRestartu` tím zmizí (stejně jako po [zaevidujPropadlouQr]).
     */
    suspend fun odmitniPropadlouQr(poradCis: String): ProdejVysledek<Unit>

    /**
     * QR zaplacená před restartem řady starého telefonu a propadlá obnovou ze zálohy (docs/43 kap. 2.4,
     * `PokladnaCore.zaplaceneQrPoObnove`): v jedné transakci nové QR číslo (nové Z), tržba s `dat_trzby` = čas stisku
     * „Zaplaceno“ na starém telefonu, částky a položky z původní rezervace, odebrání ze seznamu a audit
     * (`OPRAVA_PLATBY`). Jen jednou: číslo, které už v seznamu není, vrací [ProdejVysledek.RezervaceNeplatna].
     * Prodej blokovaný čekající volbou Z vrací stejný výsledek jako prodej a nic nezmění.
     */
    suspend fun zaevidujQrPoObnove(poradCis: String): ProdejVysledek<NovaTrzba>

    /** Obsluha platbu z [zaevidujQrPoObnove] odmítla (platba nepřišla): audit, položky pryč, odebráno ze seznamu. */
    suspend fun odmitniQrPoObnove(poradCis: String): ProdejVysledek<Unit>

    /**
     * T2b: zrušení rezervace (číslo propadne: `ZRUSENO` v tomto běhu, jinak `NEDOKONCENO`). Je-li u rezervace zapsaný
     * stisk „Zaplaceno“ před restartem řady (docs/25 kap. 0.9), nezruší ji a vrátí
     * [ProdejVysledek.ZaplacenoPredRestartem] (platba mohla přijít; vyřídí se `zaevidujPropadlouQr` /
     * `odmitniPropadlouQr`; docs/36 REQ 22).
     */
    suspend fun zrusQr(poradCis: String): ProdejVysledek<Unit>

    /**
     * Kombinovaná platba, QR nepřišla a hotovost je převzatá (docs/50 kap. 2): v **jedné transakci** číslo QR propadne
     * (jako [zrusQr]) a vznikne hotovostní tržba na `celkem − castka_qr` z rezervace pod novým číslem, **bez položek**,
     * s `dat_trzby` = okamžik potvrzení; vazba jen v auditu `OPRAVA_PLATBY`. Čistá QR → `CastHotoveNeplatna`; zapsaný
     * stisk „Zaplaceno“ → [ProdejVysledek.ZaplacenoPredRestartem]. Po chybě se nic v číslech, rezervaci ani tržbách
     * nezmění.
     */
    suspend fun zrusQrProdejHotove(poradCis: String): ProdejVysledek<NovaTrzba>

    /**
     * Jako [zrusQrProdejHotove] pro QR propadlou po restartu řady: platba nepřišla (audit odmítnutí jako
     * [odmitniPropadlouQr]) a převzatá hotovost se zaeviduje jako samostatná tržba. Způsobilost a jednorázovost jako
     * [odmitniPropadlouQr] ([ProdejVysledek.RezervaceNeplatna], [ProdejVysledek.UzVyrizeno]).
     */
    suspend fun odmitniPropadlouQrProdejHotove(poradCis: String): ProdejVysledek<NovaTrzba>

    /**
     * T3: storno jako samostatná záporná tržba (`celk_trzba = −castka`). [doplnek] jen [Doplnek.Zaokrouhleni]
     * a jen [ZpusobVraceni.HOTOVE] (kontrolor N5). P3 A: storno odmítnuté tržby jde (varování).
     *
     * U10 (docs/34): UI nesmí z původní tržby kopírovat syntetickou položku doplňku (název „Zaokrouhlení“ /
     * „Spropitné“ je vyhrazený a v [polozky] ho validace odmítne jako [ChybaVstupu.Polozka]); doplněk předává
     * jen jako [doplnek] ([Doplnek.Zaokrouhleni]).
     */
    suspend fun storno(
        puvodni: TrzbaId,
        castka: Halere,
        zpusob: ZpusobVraceni,
        polozky: List<NovaPolozka> = emptyList(),
        doplnek: Doplnek? = null,
    ): ProdejVysledek<NovaTrzba>

    /**
     * Vratka bez vazby (O10, docs/38 kap. 6): storno, jehož prodej v této DB není – prodej z jiného zařízení
     * ([DuvodBezVazby.JINE_ZARIZENI]) nebo ze smazaného roku / jiné DB ([DuvodBezVazby.PRODEJ_NEDOSTUPNY]). Záporná
     * tržba (`celk_trzba = −castka`) v téže číselné řadě (účel STORNO), okamžitý první pokus; kontroly (čas, zařízení,
     * brána B-2, restart řady, `JenOvereni` …), [zpusob], [polozky] a [doplnek] jako u [storno].
     *
     * [puvodniPoradCis] nepovinné: u PRODEJ_NEDOSTUPNY 10 číslic, u JINE_ZARIZENI `porad_cis` podle XSD (1–25 znaků
     * `[0-9a-zA-Z.,:;/#_ -]`), jinak [ChybaVstupu.PuvodniCislo] (prázdný řetězec také; bez čísla = `null`); totéž
     * u budoucího čísla vlastní řady (rok a Z pokladny, pořadí nad posledním vydaným podle DB i trezoru). Je-li k číslu
     * prodej v této DB (číslo prodeje, nebo propadlé QR zaevidované po restartu řady pod novým číslem), vrátí
     * [ProdejVysledek.StornoNelze] s [DuvodStorna.PRODEJ_V_POKLADNE] a tržbou v `prodej` – UI otevře Detail a nabídne
     * storno; jiné číslo této DB (storno, vratka, QR bez tržby) → [DuvodStorna.CISLO_TETO_POKLADNY].
     * Odmítnutí číslo dokladu nespotřebuje. Limit částky core nemá (jen měkké varování v UI).
     */
    @Suppress("LongParameterList") // API podle docs/38 kap. 6.1 (vazba, důvod a číslo + parametry storna)
    suspend fun vratkaBezVazby(
        castka: Halere,
        zpusob: ZpusobVraceni,
        duvod: DuvodBezVazby,
        puvodniPoradCis: String? = null,
        polozky: List<NovaPolozka> = emptyList(),
        doplnek: Doplnek? = null,
    ): ProdejVysledek<NovaTrzba>

    /**
     * Poslední tržba (id, číslo, čas, `celkem`, `typ`) – UI ji načte po zrušeném nebo ztraceném výsledku prodeje
     * (kap. 3.2). Novou tržbu pozná podle `id` proti stavu před operací; `celkem` a `typ` jen doplňují (u storna je
     * `celkem` záporné; QR po restartu má nové číslo a `datTrzby` = čas stisku, nerozhodovat podle času).
     * `Ok(null)` = žádná tržba; chyba čtení je `DbNedostupna`/`Chyba`, nikdy `null` (oponent S2).
     */
    suspend fun posledniTrzba(): ProdejVysledek<NovaTrzba?>

    suspend fun otevrenaRezervace(): ProdejVysledek<RezervaceQr?>

    /** Propadlá čísla uzavřená v `[od, doExkl)` (kap. 7); chyba čtení ≠ prázdný seznam. */
    suspend fun propadlaCisla(od: Long, doExkl: Long): ProdejVysledek<List<PropadleCislo>>

    /**
     * Kontrola hodin **bez prodeje** (docs/36 REQ 1): stejné vstupy jako přidělení čísla (rozhodnutí o zařízení,
     * vlastní záznamy, kotva 2a, odložené DB, trezor v PRODUKCI, jedno čtení v zápisové transakci), ale číslo se
     * nepřidělí, tržba ani rezervace nevznikne a nezapíše se **žádný audit** (ani blokace, ani automatické potvrzení
     * kotvou – ten se zapíše až při dalším prodeji). Jediné vedlejší efekty jsou paměťové, stejné jako u prodeje:
     * přepočet pásma a `StavCasu` z kotvy.
     *
     * [ProdejVysledek.Ok] znamená **jen „hodiny jsou věrohodné“**, ne „prodej projde“: nevrací `RestartRady` (krok (b)
     * přidělení), `RadaVycerpana` ani varování (ta UI bere ze `StavCasu`). [ProdejVysledek.NeverohodnyCas] nese token
     * (lze-li potvrdit) použitelný v [potvrdCasTelefonu] stejně jako token z prodeje. Pořadí jako u přidělení:
     * neověřené zařízení (`ZarizeniNeovereno`), `Nenakonfigurovano` (bez pokladny žádný token), pak hodiny; režim
     * `JenOvereni` jako u prodeje. Nezapíše žádný audit, takže nespotřebuje 10min rate-limit blokace 2a (následný
     * prodej ji zapíše). `core` žádný PIN nevyžaduje – ověření obsluhy je věcí UI.
     */
    suspend fun overCas(): ProdejVysledek<Unit>

    /** P2 A / P1 A: potvrzení času nebo data obsluhou (UI za PINem); verdikt se v transakci přepočítá. */
    suspend fun potvrdCasTelefonu(token: TokenPotvrzeni): ProdejVysledek<Unit>
}
