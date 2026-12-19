package cz.ok3nko.pokladna.export

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AuthorityExportuTest {
    private val pkg = "cz.ok3nko.pokladna"

    @Test
    fun ciziAuthorityJeDovolena() {
        assertTrue(jeCiziAuthority("com.android.providers.downloads.documents", pkg))
        assertTrue(jeCiziAuthority("media", pkg))
        // jen začíná stejným řetězcem, ale není vlastní
        assertTrue(jeCiziAuthority("${pkg}evil", pkg))
    }

    @Test
    fun vlastniAuthorityJeOdmitnuta() {
        assertFalse(jeCiziAuthority(pkg, pkg))
        assertFalse(jeCiziAuthority("$pkg.FileKitFileProvider", pkg))
        assertFalse(jeCiziAuthority("$pkg.debug.x", pkg))
    }

    @Test
    fun uzivatelPracovnihoProfiluSeNeberouVuvahu() {
        assertFalse(jeCiziAuthority("0@$pkg.FileKitFileProvider", pkg))
        assertFalse(jeCiziAuthority("0%40$pkg.FileKitFileProvider", pkg))
        assertFalse(jeCiziAuthority("10@$pkg", pkg))
        assertTrue(jeCiziAuthority("10@com.android.providers.media.documents", pkg))
        assertTrue(jeCiziAuthority("10%40com.android.providers.media.documents", pkg))
        // vlastní jméno jen v uživatelské části nic neznamená
        assertTrue(jeCiziAuthority("$pkg@cizi.provider", pkg))
    }

    @Test
    fun prazdnaAuthorityJeOdmitnuta() {
        assertFalse(jeCiziAuthority(null, pkg))
        assertFalse(jeCiziAuthority("", pkg))
        assertFalse(jeCiziAuthority("0@", pkg))
        assertFalse(jeCiziAuthority("0%40", pkg))
    }
}
