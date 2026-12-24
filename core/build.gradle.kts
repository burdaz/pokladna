import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.io.OutputStream

// Doména a data pokladny (docs/16): SQLDelight (DB pro každé prostředí), fronta EET, číselná řada.
// Bez Compose a Koinu; DI ručně. Cíl jvm() slouží pro rychlé DB testy (JdbcSqliteDriver).
// Android část používá nové DSL `android {}` (`androidLibrary {}` je od AGP 9.1 deprecated).
plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.sqldelight)
}

kotlin {
    iosArm64()
    // Trezor v Keychainu (docs/52 kap. 2.6, vzor eet): testovací binárka nese entitlements v sekci
    // __TEXT,__entitlements a běží v nabootovaném simulátoru (níže); jinak Keychain vrací −34018.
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
        namespace = "cz.ok3nko.pokladna.core"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()
        compilerOptions {
            jvmTarget = JvmTarget.JVM_11
        }
        // S7: společné testy (commonTest) i na zařízení – :core:connectedAndroidDeviceTest (docs/09)
        withDeviceTestBuilder {
            sourceSetTreeName = "test"
        }.configure {
            instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        }
    }

    compilerOptions {
        optIn.add("kotlin.uuid.ExperimentalUuidApi")
    }

    // Testy zachytávají log přes Kermit TestLogWriter (experimentální API); jen testovací sady, ne aplikace
    sourceSets.matching { it.name.endsWith("Test") }.configureEach {
        languageSettings.optIn("co.touchlab.kermit.ExperimentalKermitApi")
    }

    sourceSets {
        commonMain.dependencies {
            api(projects.eet)
            api(libs.sqldelight.runtime)
            // logování (core/log): Logger ve veřejném API, rotační soubor jen interně
            api(libs.kermit)
            implementation(libs.kermit.io)
            // core/log (Mutex, Channel, Dispatchers); StateFlow (zdraví, upozornění), Mutex registru
            // a zápisový dispečer otevření DB (docs/22 kap. 5, 10)
            implementation(libs.kotlinx.coroutines.core)
        }
        androidMain.dependencies {
            implementation(libs.sqldelight.android.driver)
            // FrameworkSQLiteOpenHelperFactory: android-driver ho má jen v runtime scope
            implementation(libs.androidx.sqlite.framework)
        }
        iosMain.dependencies {
            implementation(libs.sqldelight.native.driver)
        }
        // Kód nad java.nio společný pro JVM a Android: stejný adresář v obou kompilacích, ne vlastní
        // zdrojová sada (ta by vypnula výchozí hierarchii KMP; dříve dvě ruční kopie)
        jvmMain { kotlin.srcDir("src/jvmCommon/kotlin") }
        androidMain { kotlin.srcDir("src/jvmCommon/kotlin") }
        // totéž pro testy: `actual` testovacích primitiv ZIP kontejneru nad java.util.zip (docs/53 kap. 11.1)
        jvmTest { kotlin.srcDir("src/jvmCommonTest/kotlin") }
        getByName("androidDeviceTest") { kotlin.srcDir("src/jvmCommonTest/kotlin") }
        jvmMain.dependencies {
            // xerial sqlite-jdbc jen tady: nesmí se dostat do aplikace (B5, kontrola :androidApp:dependencies)
            implementation(libs.sqldelight.sqlite.driver)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kermit.test)
            implementation(libs.kotlinx.coroutines.test)
        }
        getByName("androidDeviceTest").dependencies {
            implementation(libs.androidx.test.runner)
        }
    }
}

sqldelight {
    databases {
        create("PokladnaDb") {
            packageName.set("cz.ok3nko.pokladna.core.db")
            // Android 12 (API 31–33) má SQLite 3.32 → dialekt 3.30 hlídá syntaxi (docs/16 3.1)
            dialect(libs.sqldelight.dialect.sqlite330)
            schemaOutputDirectory.set(file("src/commonMain/sqldelight/databases"))
            deriveSchemaFromMigrations.set(false)
            // 1.db = schéma v1 (docs/16 kap. 8); bez .sqm ho úloha porovná s čerstvou DB z .sq
            verifyMigrations.set(true)
        }
    }
}

// Schema1DbJvmTest: 1.db z repa (docs/16 kap. 8); změna 1.db = nový běh testu
tasks.named<Test>("jvmTest") {
    val databases = layout.projectDirectory.dir("src/commonMain/sqldelight/databases")
    inputs.files(databases).withPropertyName("schemaDatabases").withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("pokladna.schema1db", databases.file("1.db").asFile.absolutePath)
    // OtiskSchematuGenerator (docs/32 kap. 5.4): adresář `N.db`/`N.sql` a cíl generovaného `OtiskSchematuData.kt`
    systemProperty("pokladna.schemaDatabases", databases.asFile.absolutePath)
    systemProperty(
        "pokladna.otiskData",
        layout.projectDirectory
            .file("src/commonMain/kotlin/cz/ok3nko/pokladna/core/db/OtiskSchematuData.kt").asFile.absolutePath,
    )
    // commitnutý zdroj dumpů pro commonTest (DumpSchematuJvmTest ho hlídá, generátor zapisuje)
    val dumpyData = layout.projectDirectory
        .file("src/commonTest/kotlin/cz/ok3nko/pokladna/core/db/DumpySchematuData.kt")
    inputs.file(dumpyData).withPropertyName("dumpyData").withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("pokladna.dumpyData", dumpyData.asFile.absolutePath)
    inputs.property("otiskZapis", providers.environmentVariable("POKLADNA_OTISK_ZAPIS").orElse(""))
    // MazaniJenVBalikuJvmTest čte produkční zdroje core i shared: změna kteréhokoli = nový běh testu
    inputs.files(
        listOf("src", "../shared/src").map { zdroje ->
            layout.projectDirectory.dir(zdroje).asFileTree.matching {
                include("**/*.kt")
                exclude("*Test*/**")
            }
        },
    ).withPropertyName("produkcniZdroje").withPathSensitivity(PathSensitivity.RELATIVE)
}

// Keychain (trezor) funguje jen v nabootovaném simulátoru: `simctl spawn --standalone` nemá služby Security
// (−25291). Simulátor (výchozí zařízení pluginu) se před testy nabootuje (`bootstatus -b`: běžící nechá být)
// a zůstane běžet. Vzor eet/build.gradle.kts (docs/31 kap. 8.2, docs/52 kap. 2.6).
interface SpousteniProcesuCore {
    @get:Inject
    val exec: ExecOperations
}

tasks.withType<org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeSimulatorTest>().configureEach {
    standalone.set(false)
    val procesy = objects.newInstance<SpousteniProcesuCore>()
    val zarizeni = device
    doFirst {
        procesy.exec.exec {
            commandLine("xcrun", "simctl", "bootstatus", zarizeni.get(), "-b")
            standardOutput = OutputStream.nullOutputStream()
        }
    }
}
