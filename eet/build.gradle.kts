import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType

// EET 2.0 jádro: model, formáty, kanonická serializace, podpis (rozhraní), odesílání (Ktor, internal),
// parser odpovědí. Platformně: import .p12 + podpis (AndroidKeyStore / iOS Security / JVM).
// Cíl jvm() slouží pro rychlé testy (golden testy proti vzorům FS, playground z PC).
plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
}

kotlin {
    iosArm64()
    iosSimulatorArm64()
    jvm()

    android {
        namespace = "cz.ok3nko.eet"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()
        compilerOptions {
            jvmTarget = JvmTarget.JVM_11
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
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.ktor.client.mock)
        }
    }
}

// S2/S3 (SignatureJvmTest, SignatureIosTest): testovací .p12 z CAEET_Playground_2026_v1 nejsou v gitu.
// Adresář existuje → cesta jde testům v EET_P12_DIR a všechny soubory jsou povinné (chybějící = selhání).
// Adresář chybí (CI) → test s .p12 se vynechá filtrem a build vypíše lifecycle hlášku.
// Simulátor vidí soubory Macu absolutní cestou; `xcrun simctl spawn` předá procesu testu jen proměnné
// s prefixem SIMCTL_CHILD_ (prefix odebere).
val eetP12Dir: File = rootProject.layout.projectDirectory
    .dir("docs/zdroje/oficialni/rozbalene/CAEET_Playground_2026_v1").asFile
val eetP12DirExists = eetP12Dir.isDirectory

fun AbstractTestTask.eetP12(setEnv: (String) -> Unit) {
    inputs.property("eetP12DirExists", eetP12DirExists)
    if (eetP12DirExists) {
        inputs.dir(eetP12Dir).optional().withPathSensitivity(PathSensitivity.RELATIVE)
            .withPropertyName("eetP12Dir")
        setEnv(eetP12Dir.absolutePath)
    } else {
        filter.excludeTestsMatching("*podpisTestovacimP12*")
        val msg = "S2/S3 (podpis testovacími .p12) přeskočeny: chybí docs/zdroje/oficialni/rozbalene/" +
            "CAEET_Playground_2026_v1"
        doFirst { logger.quiet(msg) } // quiet: viditelné i s -q
    }
}

tasks.named<Test>("jvmTest") {
    eetP12 { environment("EET_P12_DIR", it) }
}
tasks.withType<org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeSimulatorTest>().configureEach {
    eetP12 { environment("SIMCTL_CHILD_EET_P12_DIR", it) }
}
