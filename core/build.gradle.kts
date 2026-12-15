import org.jetbrains.kotlin.gradle.dsl.JvmTarget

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
    iosSimulatorArm64()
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
    inputs.property("otiskZapis", providers.environmentVariable("POKLADNA_OTISK_ZAPIS").orElse(""))
}

// Dumpy `databases/N.sql` jako zdroj Kotlinu pro commonTest (OtiskMigraceTest na JVM, iOS i Androidu; docs/32 kap. 5.4)
abstract class GenerujDumpySchematu : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val dumpy: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val vystup: DirectoryProperty

    @TaskAction
    fun generuj() {
        val soubory = dumpy.files.filter { Regex("""\d+\.sql""").matches(it.name) }
            .sortedBy { it.name.removeSuffix(".sql").toLong() }
        val adresar = vystup.get().asFile.resolve("cz/ok3nko/pokladna/core/db")
        adresar.deleteRecursively()
        adresar.mkdirs()
        val zdroj = buildString {
            appendLine("// Generováno úlohou generujDumpySchematu z databases/N.sql; neupravovat.")
            appendLine("package cz.ok3nko.pokladna.core.db")
            appendLine()
            appendLine("internal val DUMPY_SCHEMATU: Map<Long, String> = mapOf(")
            for (f in soubory) {
                appendLine("    ${f.name.removeSuffix(".sql")}L to listOf(")
                // kousky kvůli limitu konstanty 64 KiB
                for (kus in f.readText().chunked(KUS)) {
                    val e = kus.replace("\\", "\\\\").replace("\"", "\\\"").replace("$", "\\$")
                        .replace("\r", "\\r").replace("\n", "\\n").replace("\t", "\\t")
                    appendLine("        \"$e\",")
                }
                appendLine("    ).joinToString(\"\"),")
            }
            appendLine(")")
        }
        adresar.resolve("DumpySchematu.kt").writeText(zdroj)
    }

    private companion object {
        const val KUS = 8000
    }
}

val generujDumpySchematu = tasks.register<GenerujDumpySchematu>("generujDumpySchematu") {
    dumpy.from(fileTree(layout.projectDirectory.dir("src/commonMain/sqldelight/databases")) { include("*.sql") })
    vystup.set(layout.buildDirectory.dir("generated/dumpySchematu/kotlin"))
}

kotlin.sourceSets.named("commonTest") {
    kotlin.srcDir(generujDumpySchematu.flatMap { it.vystup })
}
