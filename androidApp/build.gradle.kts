import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.PosixFileAttributeView
import java.nio.file.attribute.PosixFilePermissions
import java.util.Properties

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
}

dependencies {
    implementation(projects.shared)
    // Rozhraní core/eet a Koin: `startPokladnaDi(app, moduly)` a vývojové náhrady ve zdrojové sadě debug (docs/32 kap. 8a.2)
    implementation(projects.core)
    implementation(projects.eet)
    implementation(libs.koin.core)
    // Configuration.Provider v PokladnaApplication (WorkManager na požádání, docs/32 kap. 7.4)
    implementation(libs.androidx.work.runtime)
    // Test vývojových náhrad (src/testDebug, jen debug)
    testDebugImplementation(kotlin("test-junit"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.compose.uiToolingPreview)
    implementation(libs.compose.foundation)
}

// --- Podpis release (docs/21) ---
// Cesta ke keystore a alias: proměnná prostředí, jinak local.properties (ne-tajné údaje).
// Hesla JEN z prostředí (build-release.sh je bere z Keychain pro jeden příkaz), nikdy local.properties ani -P,
// a čtou se jen tehdy, když požadované úlohy obsahují release – u assembleDebug, signingReport apod.
// se tak hesla nedostanou do položky configuration cache.
// Bez hesel vznikne nepodepsaný release s varováním; kontroly dělá úloha checkReleaseSigning až při release buildu.
// Hesla se nikdy nevypisují (ani v hláškách) a nejsou vstupem žádné úlohy.
class ReleaseSigning(val storeFile: String?, val keyAlias: String?, val storePw: String?, keyPwEnv: String?) {
    val hasStorePw = storePw != null
    val hasKeyPw = keyPwEnv != null
    val keyPw: String? = keyPwEnv ?: storePw
    val complete = storeFile != null && keyAlias != null && storePw != null
    val storeType: String? = when (storeFile?.substringAfterLast('.', "")?.lowercase()) {
        "p12" -> "pkcs12"
        "jks" -> "jks"
        else -> null
    }
}

// Jen zjistí, zda jsou hesla v prostředí nastavená. Čtení uvnitř ValueSource není vstupem configuration
// cache – do položky CC se uloží jen výsledek (true/false), ne hodnoty.
abstract class SigningPasswordEnvSet : ValueSource<Boolean, ValueSourceParameters.None> {
    override fun obtain(): Boolean =
        listOf("POKLADNA_KEYSTORE_PASSWORD", "POKLADNA_KEY_PASSWORD").any { !System.getenv(it).isNullOrEmpty() }
}

val releaseSigning: ReleaseSigning = run {
    val local = Properties()
    providers.fileContents(rootProject.layout.projectDirectory.file("local.properties")).asText.orNull
        ?.let { text -> local.load(text.reader()) }
    val passwordKeys = local.stringPropertyNames().filter {
        it.contains("password", ignoreCase = true) || it.contains("passwd", ignoreCase = true) ||
            it.endsWith("pw", ignoreCase = true)
    }
    if (passwordKeys.isNotEmpty()) {
        throw GradleException(
            "local.properties obsahuje klíč s heslem (${passwordKeys.sorted().joinToString()}). " +
                "Hesla patří jen do proměnných prostředí POKLADNA_KEYSTORE_PASSWORD a POKLADNA_KEY_PASSWORD " +
                "pro jeden příkaz (tools/release/build-release.sh, viz docs/21); řádek z local.properties smaž.",
        )
    }
    fun env(name: String): String? = providers.environmentVariable(name).orNull?.takeIf { it.isNotEmpty() }
    fun value(envName: String, localKey: String): String? = env(envName)?.trim()?.takeIf { it.isNotEmpty() }
        ?: local.getProperty(localKey)?.trim()?.takeIf { it.isNotEmpty() }
    val home = System.getProperty("user.home")
    val storeFile = value("POKLADNA_KEYSTORE_FILE", "pokladna.signing.storeFile")
        ?.let { if (it.startsWith("~/")) home + it.substring(1) else it }
    // Release = název úlohy obsahuje „release“, nebo holé assemble/bundle/build (sestaví i release).
    val releaseRequested = gradle.startParameter.taskNames.any { requested ->
        val task = requested.substringAfterLast(':')
        task.contains("release", ignoreCase = true) || task in setOf("assemble", "bundle", "build")
    }
    if (!releaseRequested && providers.of(SigningPasswordEnvSet::class) {}.get()) {
        logger.warn(
            "VAROVÁNÍ: POKLADNA_KEYSTORE_PASSWORD / POKLADNA_KEY_PASSWORD jsou nastavené, ale pro tyto úlohy " +
                "se nepoužijí (čtou se jen u release). Hesla neexportuj do shellu – build-release.sh je předává " +
                "jen jednomu příkazu Gradle (docs/21).",
        )
    }
    ReleaseSigning(
        storeFile = storeFile,
        keyAlias = value("POKLADNA_KEY_ALIAS", "pokladna.signing.keyAlias"),
        storePw = if (releaseRequested) env("POKLADNA_KEYSTORE_PASSWORD") else null,
        keyPwEnv = if (releaseRequested) env("POKLADNA_KEY_PASSWORD") else null,
    )
}

android {
    namespace = "cz.ok3nko.pokladna"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "cz.ok3nko.pokladna"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = rootProject.extra["appVersionCode"] as Int
        versionName = rootProject.extra["appVersionName"] as String
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    signingConfigs {
        if (releaseSigning.complete) {
            create("release") {
                storeFile = File(releaseSigning.storeFile!!)
                storePassword = releaseSigning.storePw
                keyAlias = releaseSigning.keyAlias
                keyPassword = releaseSigning.keyPw
                releaseSigning.storeType?.let { storeType = it }
            }
        }
    }
    buildTypes {
        getByName("debug") {
            applicationIdSuffix = ".debug"
        }
        getByName("release") {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

// Kontrola údajů pro podpis release; běží před každým release buildem (preReleaseBuild).
// Vstupy jsou jen cesta, alias a příznaky přítomnosti hesel – hesla nikdy.
// Chování (docs/21): nic nebo jen cesta + alias = nepodepsaný release s varováním; cesta bez aliasu
// (nebo naopak), heslo bez cesty a aliasu a neplatná cesta = chyba; vše = podepsaný release.
val checkReleaseSigning = tasks.register("checkReleaseSigning") {
    group = "verification"
    description = "Ověří údaje pro podpis release (docs/21); bez hesel jen varuje, že release bude nepodepsaný."
    val storeFile = releaseSigning.storeFile
    val keyAlias = releaseSigning.keyAlias
    val hasStorePw = releaseSigning.hasStorePw
    val hasKeyPw = releaseSigning.hasKeyPw
    val home = System.getProperty("user.home")
    inputs.property("storeFile", storeFile ?: "").optional(true)
    inputs.property("keyAlias", keyAlias ?: "").optional(true)
    inputs.property("hasStorePassword", hasStorePw)
    inputs.property("hasKeyPassword", hasKeyPw)
    if (hasStorePw || hasKeyPw) {
        notCompatibleWithConfigurationCache("podpisová hesla – položka CC se neuloží")
    }
    doLast {
        fun banner(vararg lines: String) = logger.warn(
            (listOf("", "=".repeat(86)) + lines.map { "  $it" } + "=".repeat(86)).joinToString("\n"),
        )
        val pwGiven = hasStorePw || hasKeyPw
        if (storeFile == null && keyAlias == null && !pwGiven) {
            banner(
                "VAROVÁNÍ: release se sestaví NEPODEPSANÝ – chybí údaje pro podpis (docs/21).",
                "Takový APK/AAB nejde nainstalovat ani nahrát, Google Play ho odmítne.",
                "Podepsaný release sestavuje jen autor přes tools/release/build-release.sh.",
            )
            return@doLast
        }
        if (pwGiven && (storeFile == null || keyAlias == null)) {
            throw GradleException(
                "Heslo pro podpis je zadané, ale chybí " +
                    listOfNotNull(
                        "cesta ke keystore (POKLADNA_KEYSTORE_FILE / pokladna.signing.storeFile)".takeIf {
                            storeFile == null
                        },
                        "alias (POKLADNA_KEY_ALIAS / pokladna.signing.keyAlias)".takeIf { keyAlias == null },
                    ).joinToString(" a ") + ". Viz docs/21.",
            )
        }
        if (storeFile == null || keyAlias == null) {
            throw GradleException(
                if (storeFile == null) {
                    "Alias klíče je zadaný bez cesty ke keystore " +
                        "(POKLADNA_KEYSTORE_FILE / pokladna.signing.storeFile). " +
                        "Zadej obojí, nebo nic. Viz docs/21."
                } else {
                    "Cesta ke keystore je zadaná bez aliasu (POKLADNA_KEY_ALIAS / pokladna.signing.keyAlias). " +
                        "Zadej obojí, nebo nic. Viz docs/21."
                },
            )
        }
        val file = File(storeFile)
        if (!file.isAbsolute) {
            throw GradleException("Cesta ke keystore musí být absolutní (lze ~/…): $storeFile")
        }
        if (!file.isFile) {
            throw GradleException("Keystore neexistuje nebo není soubor: $storeFile")
        }
        val ext = file.extension.lowercase()
        if (ext != "p12" && ext != "jks") {
            throw GradleException("Keystore musí mít příponu .p12 nebo .jks: $storeFile")
        }
        val canonical = file.canonicalFile
        // Keystore nesmí ležet v žádném git repozitáři (ani v pracovním stromu worktree uvnitř repa).
        var dir: File? = canonical.parentFile
        while (dir != null) {
            if (dir.name == ".git" || File(dir, ".git").exists()) {
                throw GradleException(
                    "Keystore leží uvnitř git repozitáře ($dir) – přesuň ho mimo repo, např. do ~/.pokladna-signing/: $canonical",
                )
            }
            dir = dir.parentFile
        }
        val path = canonical.path
        val cloud = path.contains("/Library/Mobile Documents/") || path.contains("/Library/CloudStorage/") ||
            generateSequence(canonical.parentFile) { it.parentFile }.any { it.name.startsWith("Dropbox") }
        if (cloud) {
            throw GradleException(
                "Keystore leží v cloudové složce (iCloud, CloudStorage, Dropbox) – přesuň ho mimo ni: $canonical",
            )
        }
        // ~/Documents a ~/Desktop synchronizuje iCloud („Plocha a Dokumenty“), pokud je zapnutý.
        val synced = listOf("Documents", "Desktop").map { File(home, it).canonicalPath + File.separator }
        if (synced.any { path.startsWith(it) }) {
            logger.warn(
                "VAROVÁNÍ: keystore leží v ~/Documents nebo ~/Desktop – při zapnuté iCloud „Plocha a Dokumenty“ " +
                    "se nahrává do cloudu. Doporučeno ~/.pokladna-signing/: $canonical",
            )
        }
        val view = Files.getFileAttributeView(canonical.toPath(), PosixFileAttributeView::class.java)
        if (view != null) {
            val filePerms = PosixFilePermissions.toString(Files.getPosixFilePermissions(canonical.toPath()))
            if (filePerms != "rw-------") {
                logger.warn("VAROVÁNÍ: keystore má práva $filePerms, doporučeno 600 (chmod 600 '$canonical').")
            }
            val parent = canonical.parentFile
            val dirPerms = PosixFilePermissions.toString(Files.getPosixFilePermissions(parent.toPath()))
            if (dirPerms != "rwx------") {
                logger.warn("VAROVÁNÍ: adresář keystore má práva $dirPerms, doporučeno 700 (chmod 700 '$parent').")
            }
        }
        if (!hasStorePw) {
            if (hasKeyPw) {
                throw GradleException("POKLADNA_KEY_PASSWORD je zadané bez POKLADNA_KEYSTORE_PASSWORD. Viz docs/21.")
            }
            banner(
                "VAROVÁNÍ: release se sestaví NEPODEPSANÝ – hesla chybí (keystore $canonical, alias $keyAlias).",
                "Podepsaný release jen přes tools/release/build-release.sh (hesla z Keychain, docs/21).",
            )
            return@doLast
        }
        logger.lifecycle("Podpis release: $canonical, alias $keyAlias.")
    }
}
tasks.configureEach {
    if (name == "preReleaseBuild") dependsOn(checkReleaseSigning)
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
    }
}
