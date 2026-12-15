package cz.ok3nko.eet.certifikat

/**
 * Nemodifikovatelná kopie seznamu pro veřejné API (`X509Udaje`, `ZnameCa`, prefixy OID): na rozdíl od
 * `toList()`/`listOf()` (na JVM `ArrayList`/`Arrays.asList`) nejde změnit přetypováním na `MutableList`
 * (implementuje jen `List`, přetypování selže); iterátor je jen pro čtení.
 */
internal class NemennySeznam<T>(prvky: Collection<T>) : AbstractList<T>() {
    private val kopie: List<T> = prvky.toList()

    override val size: Int get() = kopie.size

    override fun get(index: Int): T = kopie[index]
}

/** Nemodifikovatelná kopie množiny (viz [NemennySeznam]); iterátor bez `remove`. */
internal class NemennaMnozina<T>(prvky: Collection<T>) : AbstractSet<T>() {
    private val kopie: Set<T> = prvky.toSet()

    override val size: Int get() = kopie.size

    override fun contains(element: T): Boolean = element in kopie

    override fun iterator(): Iterator<T> = object : Iterator<T> by kopie.iterator() {}
}
