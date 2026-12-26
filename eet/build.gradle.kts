import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType
import java.io.OutputStream
import java.util.Base64

// EET 2.0 jádro: model, formáty, kanonická serializace, podpis (rozhraní), odesílání (Ktor, internal),
// parser odpovědí. Platformně: import .p12 + podpis (AndroidKeyStore / iOS Security / JVM).
// Cíl jvm() slouží pro rychlé testy (golden testy proti vzorům FS, playground z PC).
plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
}

// S2/S3 (SignatureJvmTest, SignatureTestovacimP12IosTest): testovací .p12 z CAEET_Playground_2026_v1 nejsou v gitu.
// Adresář existuje → cesta jde testům v EET_P12_DIR a všechny soubory jsou povinné (chybějící = selhání).
// Adresář chybí (CI) → test s .p12 se vynechá filtrem a build vypíše lifecycle hlášku.
// Simulátor vidí soubory Macu absolutní cestou; `xcrun simctl spawn` předá procesu testu jen proměnné
// s prefixem SIMCTL_CHILD_ (prefix odebere).
val eetP12Cesta = "docs/zdroje/oficialni/rozbalene/CAEET_Playground_2026_v1"
val eetP12Dir: File = rootProject.layout.projectDirectory.dir(eetP12Cesta).asFile
val eetP12DirExists = eetP12Dir.isDirectory

// Zařízení (ImportTestovacimP12AndroidTest) soubory Macu nevidí: .p12 a heslo dostane v argumentech
// instrumentace (Base64; `eetP12_<EIČ>`, `eetP12Heslo`). Bez adresáře se třída vynechá (`notClass`).
// EIČ = FsVzory.ALL; chybějící soubor = chybějící argument = selhání testu. Čte Gradle, ne test.
// Jen veřejné PG certifikáty FS: obsah jde do konfigurace (a configuration cache). Pro produkční certifikát
// se tento postup použít NESMÍ – tam jen cesta, čtení za běhu, bez cache (bz d10, docs/31 kap. 6.2).
val eetP12Eic = listOf("CZ00000019", "CZ683555118", "CZ8551015704")
val eetP12AndroidTest = "cz.ok3nko.eet.crypto.ImportTestovacimP12AndroidTest"

fun eetP12ArgumentyInstrumentace(): Map<String, String> {
    if (!eetP12DirExists) return mapOf("notClass" to eetP12AndroidTest)
    fun base64(nazev: String): String? =
        providers.fileContents(rootProject.layout.projectDirectory.file("$eetP12Cesta/$nazev"))
            .asBytes.orNull?.let { Base64.getEncoder().encodeToString(it) }
    val soubory = eetP12Eic.map { "eetP12_$it" to "CA_EET-Playground-$it.p12" } +
        ("eetP12Heslo" to "password_pokladni_cert_playground.txt")
    return soubory.mapNotNull { (klic, nazev) -> base64(nazev)?.let { klic to it } }.toMap()
}

kotlin {
    iosArm64()
    // Keychain v testech na simulátoru (docs/31 kap. 8.2, R2): testovací binárka nese entitlements v sekci
    // __TEXT,__entitlements (jako simulátorové buildy Xcode) a běží v nabootovaném simulátoru (níže).
    iosSimulatorArm64 {
        binaries.withType<org.jetbrains.kotlin.gradle.plugin.mpp.TestExecutable>().configureEach {
            val entitlements = layout.projectDirectory.file("simulator-test.entitlements").asFile
            linkerOpts("-sectcreate", "__TEXT", "__entitlements", entitlements.absolutePath)
            linkTaskProvider.configure {
                inputs.file(entitlements).withPathSensitivity(PathSensitivity.NONE).withPropertyName("entitlements")
            }
        }
    }
    jvm()

    android {
        namespace = "cz.ok3nko.eet"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()
        compilerOptions {
            jvmTarget = JvmTarget.JVM_11
        }
        // Úložiště klíčů v AndroidKeyStore: kontrakt (commonTest) i na zařízení –
        // :eet:connectedAndroidDeviceTest (docs/31 kap. 8.2)
        withDeviceTestBuilder {
            sourceSetTreeName = "test"
        }.configure {
            instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
            instrumentationRunnerArguments.putAll(eetP12ArgumentyInstrumentace())
        }
    }

    // Společný kód OkHttp pro android + jvm (docs/19 kap. 3.1). Výchozí šablona hierarchie se rozšiřuje,
    // ne nahrazuje: dependsOn by ji vypnul a iosMain by se nepřekládal.
    @OptIn(ExperimentalKotlinGradlePluginApi::class)
    applyDefaultHierarchyTemplate {
        common {
            group("okhttp") {
                withCompilations {
                    it.target.platformType in setOf(KotlinPlatformType.jvm, KotlinPlatformType.androidJvm)
                }
            }
        }
    }

    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
        optIn.addAll(
            "kotlin.io.encoding.ExperimentalEncodingApi",
            "kotlin.uuid.ExperimentalUuidApi",
        )
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.ktor.client.core) // veřejné API typy Ktoru nevystavuje (docs/20 B4)
            implementation(libs.kotlinx.coroutines.core)
        }
        getByName("okhttpMain").dependencies {
            implementation(libs.ktor.client.okhttp)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
        // JCA (KeyStore PKCS12, Signature) společné pro JVM a Android: stejný adresář v obou kompilacích
        // (jako core/src/jvmCommon; vlastní zdrojová sada by vypnula výchozí hierarchii KMP)
        jvmMain { kotlin.srcDir("src/jvmCommon/kotlin") }
        androidMain { kotlin.srcDir("src/jvmCommon/kotlin") }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.ktor.client.mock)
        }
        jvmTest { kotlin.srcDir("src/jvmCommonTest/kotlin") }
        getByName("androidDeviceTest").kotlin.srcDir("src/jvmCommonTest/kotlin")
        getByName("androidDeviceTest") {
            dependencies {
                implementation(libs.androidx.test.runner)
            }
        }
    }
}

fun AbstractTestTask.eetP12(setEnv: (String) -> Unit) {
    inputs.property("eetP12DirExists", eetP12DirExists)
    if (eetP12DirExists) {
        inputs.dir(eetP12Dir).optional().withPathSensitivity(PathSensitivity.RELATIVE)
            .withPropertyName("eetP12Dir")
        setEnv(eetP12Dir.absolutePath)
    } else {
        // testy s .p12 mají v názvu „TestovacimP12“ (S2/S3 podpis, P12Import nad PG .p12)
        filter.excludeTestsMatching("*TestovacimP12*")
        val msg = "S2/S3 (testovací .p12) přeskočeny: chybí docs/zdroje/oficialni/rozbalene/" +
            "CAEET_Playground_2026_v1"
        doFirst { logger.quiet(msg) } // quiet: viditelné i s -q
    }
}

// S6 (ProdukcniCertifikatIT, docs/31 kap. 6.2): jen CESTY k produkčnímu .p12 a souboru s heslem mimo repo
// (EET_PROD_P12, EET_PROD_P12_HESLO). Soubory čte test za běhu – nejsou vstupem úlohy (configuration cache)
// a úloha se s nimi nikdy nepovažuje za aktuální. Bez proměnné se test vynechá.
val eetProdP12: Provider<String> = providers.environmentVariable("EET_PROD_P12")
val eetProdP12Heslo: Provider<String> = providers.environmentVariable("EET_PROD_P12_HESLO")

tasks.named<Test>("jvmTest") {
    eetP12 { environment("EET_P12_DIR", it) }
    val prod = eetProdP12.orNull
    val prodHeslo = eetProdP12Heslo.orNull
    if (prod != null && prodHeslo != null) {
        environment("EET_PROD_P12", prod)
        environment("EET_PROD_P12_HESLO", prodHeslo)
        outputs.upToDateWhen { false }
        outputs.cacheIf { false }
    } else {
        filter.excludeTestsMatching("*ProdukcniCertifikatIT*")
    }
}
// Testovací binárka pro iPhone (kontrakt trezoru, tools/ios/kontrakt-zarizeni.sh) nesmí obsahovat testy s .p12
// ani cesty k nim (docs/54 kap. 3.1): soubory *TestovacimP12* se pro iosArm64 nepřekládají. Hlídá to i skript.
tasks.named<org.jetbrains.kotlin.gradle.tasks.KotlinNativeCompile>("compileTestKotlinIosArm64") {
    exclude("**/*TestovacimP12*")
}

// Keychain (KlicoveUloziste, P12Import s kSecImportItemCertChain) funguje jen v nabootovaném simulátoru:
// `simctl spawn --standalone` nemá služby Security (−25291). Simulátor (výchozí zařízení pluginu) se před testy
// nabootuje (`bootstatus -b`: už běžící nechá být) a zůstane běžet. docs/31 kap. 8.2, R2.
interface SpousteniProcesu {
    @get:Inject
    val exec: ExecOperations
}

tasks.withType<org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeSimulatorTest>().configureEach {
    eetP12 { environment("SIMCTL_CHILD_EET_P12_DIR", it) }
    standalone.set(false)
    val procesy = objects.newInstance<SpousteniProcesu>()
    val zarizeni = device
    doFirst {
        procesy.exec.exec {
            commandLine("xcrun", "simctl", "bootstatus", zarizeni.get(), "-b")
            standardOutput = OutputStream.nullOutputStream()
        }
    }
}
