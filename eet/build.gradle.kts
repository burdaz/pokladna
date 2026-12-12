import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// EET 2.0 jádro: model, formáty, kanonická serializace, podpis (rozhraní), Ktor klient,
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

    androidLibrary {
        namespace = "cz.ok3nko.eet"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()
        compilerOptions {
            jvmTarget = JvmTarget.JVM_11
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
            api(libs.ktor.client.core)
            implementation(libs.kotlinx.coroutines.core)
        }
        androidMain.dependencies {
            implementation(libs.ktor.client.okhttp)
        }
        jvmMain.dependencies {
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

// S2/S3 na iOS simulátoru (SignatureIosTest): testovací .p12 z CAEET_Playground_2026_v1 nejsou v gitu.
// Simulátor vidí soubory Macu absolutní cestou; `xcrun simctl spawn` předá procesu testu jen proměnné
// s prefixem SIMCTL_CHILD_ (bez prefixu). Nastavuje se jen, když adresář existuje – v CI se test přeskočí.
val eetP12Dir = rootProject.layout.projectDirectory
    .dir("docs/zdroje/oficialni/rozbalene/CAEET_Playground_2026_v1").asFile
tasks.withType<org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeSimulatorTest>().configureEach {
    if (eetP12Dir.isDirectory) {
        environment("SIMCTL_CHILD_EET_P12_DIR", eetP12Dir.absolutePath)
    }
}
