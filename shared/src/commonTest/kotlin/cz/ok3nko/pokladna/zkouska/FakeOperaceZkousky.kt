package cz.ok3nko.pokladna.zkouska

import kotlinx.coroutines.CompletableDeferred

/** Falešná platforma s modelem skutečnosti: značka na disku, běžící zkušební proces a záznam kroků. */
internal class FakeOperaceZkousky(var znackaNaDisku: Boolean = false, var procesBezi: Boolean = false) :
    OperaceZkousky {
    val kroky = mutableListOf<String>()
    var ukonceniSelze = false
    var zapisSelze = false
    var smazaniSelze = false
    var cteniSelze = false
    var spusteniSelze = false
    var posledniKontext: Any? = null

    /** Je-li nastaveno, krok čeká na dokončení. */
    var branaUkonceni: CompletableDeferred<Unit>? = null
    var branaSpusteni: CompletableDeferred<Unit>? = null

    override suspend fun ukonciProces(): Boolean {
        kroky += "ukonci"
        branaUkonceni?.await()
        if (ukonceniSelze) return false
        procesBezi = false
        return true
    }

    /** Kontrakt platformy: chyba čtení = existuje. */
    override fun znackaExistuje(): Boolean = cteniSelze || znackaNaDisku

    override fun zapisZnacku(): Boolean {
        kroky += "zapis"
        if (!zapisSelze) znackaNaDisku = true
        return !zapisSelze
    }

    override fun smazZnacku(): Boolean {
        kroky += "smaz"
        if (!smazaniSelze) znackaNaDisku = false
        return !smazaniSelze
    }

    var pripravaSelze = false
    var branaPripravy: CompletableDeferred<Unit>? = null

    override suspend fun priprav(nova: Boolean): Boolean {
        kroky += "priprav"
        branaPripravy?.await()
        return !pripravaSelze
    }

    override suspend fun spust(nova: Boolean, kontext: Any?): Boolean {
        kroky += if (nova) "spust-nova" else "spust-dal"
        posledniKontext = kontext
        branaSpusteni?.await()
        if (!spusteniSelze) procesBezi = true
        return !spusteniSelze
    }
}
