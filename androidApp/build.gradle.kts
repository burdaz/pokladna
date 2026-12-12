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
    implementation(libs.androidx.activity.compose)
    implementation(libs.compose.uiToolingPreview)
    implementation(libs.compose.foundation)
}

// --- Podpis release (docs/21) ---
// Cesta ke keystore a alias: proměnná prostředí, jinak local.properties (ne-tajné údaje).
// Hesla JEN z prostředí (build-release.sh je bere z Keychain pro jeden příkaz), nikdy local.properties ani -P.
// Bez údajů vznikne nepodepsaný release s varováním; kontroly dělá úloha checkReleaseSigning až při release buildu.
// Hesla se nikdy nevypisují (ani v hláškách) a nejsou vstupem žádné úlohy.
class ReleaseSigning(
    val storeFile: String?,
    val keyAlias: String?,
    val storePw: String?,
    val keyPw: String?,
    val keyPwExplicit: Boolean,
) {
    val complete = storeFile != null && keyAlias != null && storePw != null
    val anyGiven = storeFile != null || keyAlias != null || storePw != null || keyPwExplicit
    val storeType: String? = when (storeFile?.substringAfterLast('.', "")?.lowercase()) {
        "p12" -> "pkcs12"
        "jks" -> "jks"
        else -> null
    }
}

val releaseSigning: ReleaseSigning = run {
    val local = Properties()
    providers.fileContents(rootProject.layout.projectDirectory.file("local.properties")).asText.orNull
        ?.let { text -> local.load(text.reader()) }
    val passwordKeys = local.stringPropertyNames()
        .filter { it.startsWith("pokladna.signing.") && it.endsWith("password", ignoreCase = true) }
    if (passwordKeys.isNotEmpty()) {
        throw GradleException(
            "local.properties obsahuje podpisové heslo (${passwordKeys.sorted().joinToString()}). " +
                "Hesla patří jen do proměnných prostředí POKLADNA_KEYSTORE_PASSWORD a POKLADNA_KEY_PASSWORD " +
                "(viz docs/21); řádek z local.properties smaž.",
        )
    }
    fun env(name: String): String? = providers.environmentVariable(name).orNull?.takeIf { it.isNotEmpty() }
    fun value(envName: String, localKey: String): String? =
        env(envName)?.trim()?.takeIf { it.isNotEmpty() }
            ?: local.getProperty(localKey)?.trim()?.takeIf { it.isNotEmpty() }
    val home = System.getProperty("user.home")
    val storeFile = value("POKLADNA_KEYSTORE_FILE", "pokladna.signing.storeFile")
        ?.let { if (it.startsWith("~/")) home + it.substring(1) else it }
    val storePw = env("POKLADNA_KEYSTORE_PASSWORD")
    val keyPw = env("POKLADNA_KEY_PASSWORD")
    ReleaseSigning(
        storeFile = storeFile,
        keyAlias = value("POKLADNA_KEY_ALIAS", "pokladna.signing.keyAlias"),
        storePw = storePw,
        keyPw = keyPw ?: storePw,
        keyPwExplicit = keyPw != null,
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
// Vstupy jsou jen cesta, alias a příznaky úplnosti – hesla nikdy.
val checkReleaseSigning = tasks.register("checkReleaseSigning") {
    group = "verification"
    description = "Ověří údaje pro podpis release (docs/21); bez údajů jen varuje, že release bude nepodepsaný."
    val storeFile = releaseSigning.storeFile
    val keyAlias = releaseSigning.keyAlias
    val hasStorePw = releaseSigning.storePw != null
    val anyGiven = releaseSigning.anyGiven
    val complete = releaseSigning.complete
    inputs.property("storeFile", storeFile ?: "").optional(true)
    inputs.property("keyAlias", keyAlias ?: "").optional(true)
    inputs.property("hasStorePassword", hasStorePw)
    inputs.property("anyGiven", anyGiven)
    if (complete) {
        notCompatibleWithConfigurationCache("podpisová hesla – položka CC se neuloží")
    }
    doLast {
        if (!anyGiven) {
            logger.warn(
                """
                |
                |==================================================================================
                |  VAROVÁNÍ: release se sestaví NEPODEPSANÝ – chybí údaje pro podpis (docs/21).
                |  Takový APK/AAB nejde nainstalovat ani nahrát, Google Play ho odmítne.
                |  Podepsaný release sestavuje jen autor přes tools/release/build-release.sh.
                |==================================================================================
                """.trimMargin(),
            )
            return@doLast
        }
        val missing = buildList {
            if (storeFile == null) add("POKLADNA_KEYSTORE_FILE / pokladna.signing.storeFile")
            if (keyAlias == null) add("POKLADNA_KEY_ALIAS / pokladna.signing.keyAlias")
            if (!hasStorePw) add("POKLADNA_KEYSTORE_PASSWORD (jen prostředí)")
        }
        if (missing.isNotEmpty()) {
            throw GradleException(
                "Neúplné údaje pro podpis release – chybí: ${missing.joinToString()}. " +
                    "Doplň je, nebo odstraň všechny (pak vznikne nepodepsaný release). Viz docs/21.",
            )
        }
        val file = File(storeFile!!)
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
            throw GradleException("Keystore leží v cloudové složce (iCloud, CloudStorage, Dropbox) – přesuň ho mimo ni: $canonical")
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
