package cz.ok3nko.eet.xml

import kotlin.io.encoding.Base64

/** Bajty základu mutací [OdpovediFsVektory.ZAKLAD_MUTACI] (pravá odpověď PG a_prijato). */
internal val ZAKLAD_MUTACI: ByteArray by lazy {
    Base64.decode(C14nVektory.ODPOVEDI.single { it.nazev == OdpovediFsVektory.ZAKLAD_MUTACI }.b64)
}

/**
 * Bajty mutace: úseky základu [od, po) nahrazené dekódovaným Base64, pozice vzestupně (stejně jako `aplikuj`
 * v `gen_xsw_vectors.py`).
 */
internal fun OdpovediFsVektory.Mutace.bajty(): ByteArray {
    val zaklad = ZAKLAD_MUTACI
    val out = ArrayList<Byte>(zaklad.size + 64)
    var pos = 0
    for (z in zmeny.split(';').filter { it.isNotEmpty() }) {
        val (od, po, b64) = z.split(':')
        val o = od.toInt()
        val p = po.toInt()
        check(o >= pos && p >= o && p <= zaklad.size) { "$nazev: změna $o:$p mimo pořadí nebo rozsah" }
        for (i in pos until o) out += zaklad[i]
        out += Base64.decode(b64).toList()
        pos = p
    }
    for (i in pos until zaklad.size) out += zaklad[i]
    return out.toByteArray()
}
