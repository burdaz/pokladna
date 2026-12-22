import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Sdílená aplikace: Compose Multiplatform UI, tisk (BLE ESC/POS přes Kable), výběr souborů (FileKit).
// iOS framework "Shared" používá Xcode projekt v iosApp/.
plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
}

kotlin {
    listOf(
        iosArm64(),
        iosSimulatorArm64(),
    ).forEach { iosTarget ->
        // Jen testovací binárka (framework aplikace se nemění): systémová SQLite kvůli MazaniCelyTokIosTest.
        iosTarget.binaries.getTest("DEBUG").linkerOpts("-lsqlite3")
        // Pojistka prostředí (docs/27): typ binárky (Platform.isDebugBinary) musí sedět s bundle ID → do release
        // binárek nikdy ladicí volby kompilátoru ani debug build type (hlídá tools/ci/kontrola-prostredi.sh, P6);
        // Archive v Xcode vždy v konfiguraci Release.
        iosTarget.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }

    android {
        namespace = "cz.ok3nko.pokladna.shared"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()
        compilerOptions {
            jvmTarget = JvmTarget.JVM_11
        }
        // Compose resources (strings.xml) se do APK dostanou jen se zapnutými Android resources
        androidResources {
            enable = true
        }
        // commonTest i na JVM hostiteli: :shared:testAndroidHostTest
        withHostTest {}
        // Testy práce na pozadí (WorkManager) na zařízení: :shared:connectedAndroidDeviceTest (docs/32 kap. 11.1)
        withDeviceTestBuilder {
            sourceSetTreeName = "test"
        }.configure {
            instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        }
    }

    compilerOptions {
        optIn.addAll(
            "kotlin.uuid.ExperimentalUuidApi",
            "kotlin.io.encoding.ExperimentalEncodingApi",
        )
    }

    sourceSets {
        commonMain.dependencies {
            implementation(projects.eet)
            implementation(projects.core)
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.compose.components.resources)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.androidx.navigation.compose)
            implementation(libs.koin.core)
            implementation(libs.koin.compose.viewmodel)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kable.core)
            implementation(libs.filekit.dialogs.compose)
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.lifecycle.process)
            implementation(libs.androidx.startup.runtime)
            implementation(libs.kotlinx.coroutines.android)
            implementation(libs.androidx.work.runtime)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.koin.test)
        }
        getByName("androidDeviceTest").dependencies {
            implementation(libs.androidx.test.runner)
            implementation(libs.androidx.work.testing)
        }
    }
}

compose.resources {
    packageOfResClass = "cz.ok3nko.pokladna.resources"
    publicResClass = false
}

dependencies {
    androidRuntimeClasspath(libs.compose.uiTooling)
}

// PribaleneTextyTest porovnává přibalené texty s originály v kořeni; bez těchto vstupů by po jejich změně platil
// starý výsledek z cache
tasks.withType<Test>().configureEach {
    inputs.files(
        layout.projectDirectory.files(
            "../PRIVACY.md",
            "../LICENSE",
            "../gradle/libs.versions.toml",
            "src/commonMain/composeResources/files",
        ),
    ).withPropertyName("pribaleneTexty").withPathSensitivity(PathSensitivity.RELATIVE)
}
