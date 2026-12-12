plugins {
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.androidMultiplatformLibrary) apply false
    alias(libs.plugins.composeCompiler) apply false
    alias(libs.plugins.composeMultiplatform) apply false
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.kotlinSerialization) apply false
    alias(libs.plugins.sqldelight) apply false
}

// ---------------------------------------------------------------------------------------------
// Lint: ktlint + detekt jako CLI přes JavaExec, ne jako Gradle pluginy (docs/11, „Lint: ktlint a detekt“).
// Detekt 2.0 je zatím alpha a jeho plugin by přinesl jiný Kotlin na classpath buildscriptu.
// Fáze A (neblokující): NÁLEZY build neshodí (jen varování s odkazem na report),
// PÁD nástroje (neplatná konfigurace, interní chyba, nevyřešená závislost) build shodí vždy.
// Blokující režim: -Plint.strict=true, trvale přepnutím výchozí hodnoty níže.
// ---------------------------------------------------------------------------------------------
val lintStrictDefault = false

val ktlintCli = configurations.register("ktlintCli") {
    isCanBeConsumed = false
    isCanBeResolved = true
}
val detektCli = configurations.register("detektCli") {
    isCanBeConsumed = false
    isCanBeResolved = true
}
listOf(ktlintCli, detektCli).forEach { cli ->
    cli.configure {
        // ktlint-cli publikuje i variantu „shadowed“ (fat jar) – vybrat běžnou JVM runtime variantu
        attributes {
            attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
            attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category.LIBRARY))
            attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.EXTERNAL))
            attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, objects.named(LibraryElements.JAR))
            attribute(
                TargetJvmEnvironment.TARGET_JVM_ENVIRONMENT_ATTRIBUTE,
                objects.named(TargetJvmEnvironment.STANDARD_JVM),
            )
        }
    }
}
dependencies {
    add("ktlintCli", libs.ktlint.cli)
    add("detektCli", libs.detekt.cli)
}

// ktlint: exit 0 = bez nálezů, 1 = nálezy NEBO chyba (stejný kód) → rozlišuje se podle plain reportu
// (vzniká až na konci běhu; před během se maže). Nečitelný soubor a interní chyba pravidla jsou pád.
listOf(false, true).forEach { format ->
    tasks.register<JavaExec>(if (format) "ktlintFormat" else "ktlintCheck") {
        group = if (format) "formatting" else "verification"
        description = if (format) {
            "Opraví formát Kotlinu ktlintem (-F). Plošně spouštět JEN v plánovaném jednorázovém PR (docs/11)."
        } else {
            "Kontrola formátu Kotlinu ktlintem (neblokující: nálezy jen varováním, -Plint.strict=true blokuje)."
        }
        val strict = providers.gradleProperty("lint.strict").map { it.toBoolean() }.getOrElse(lintStrictDefault)
        val reportDir = layout.buildDirectory.dir("reports/ktlint").get().asFile
        val plain = reportDir.resolve(if (format) "ktlint-format.txt" else "ktlint.txt")
        classpath = ktlintCli.get()
        mainClass.set("com.pinterest.ktlint.Main")
        workingDir = rootDir
        isIgnoreExitValue = true
        args(
            buildList {
                if (format) add("-F")
                add("--relative")
                add("--reporter=plain,output=$plain")
                if (!format) {
                    add("--reporter=plain-summary,output=${reportDir.resolve("ktlint-summary.txt")}")
                    add("--reporter=sarif,output=${reportDir.resolve("ktlint.sarif")}")
                }
                addAll(listOf("*/src/**/*.kt", "*.gradle.kts", "*/*.gradle.kts"))
                // EetXml.kt: kanonické šablony exc-c14n (CLAUDE.md, EET); vzory/: golden data FS
                addAll(listOf("!**/build/**", "!eet/src/commonMain/kotlin/cz/ok3nko/eet/xml/EetXml.kt", "!**/vzory/**"))
            },
        )
        doFirst { reportDir.deleteRecursively() }
        doLast {
            val exit = (this as JavaExec).executionResult.get().exitValue
            val lines = if (plain.isFile) plain.readLines() else emptyList()
            val findings = lines.count { Regex("^.+:\\d+:\\d+: ").containsMatchIn(it) }
            val crash = lines.filter { "Internal Error (rule" in it || "Not a valid Kotlin file" in it }
            val crashText = crash.joinToString("\n")
            val error = "ktlint skončil chybou (exit $exit, nálezů v reportu: $findings) – viz výstup výše"
            val warning = "ktlint: $findings nálezů (neblokující, fáze A) – report: $plain"
            when {
                exit == 0 && crash.isEmpty() -> {}
                crash.isNotEmpty() -> throw GradleException("ktlint: nečitelný soubor / chyba pravidla:\n$crashText")
                exit == 1 && findings > 0 && !strict -> logger.warn(warning)
                exit == 1 && findings > 0 -> throw GradleException("ktlint: $findings nálezů – report: $plain")
                else -> throw GradleException(error)
            }
        }
    }
}

// detekt (light mode – bez classpath a pluginů): exit 0 = OK, 2 = nálezy, 1 = neočekávaná chyba,
// 3 = neplatná konfigurace (dev.detekt.cli.Main, AnalysisResult.exitCode()).
listOf(false, true).forEach { createBaseline ->
    tasks.register<JavaExec>(if (createBaseline) "detektBaseline" else "detekt") {
        group = "verification"
        description = if (createBaseline) {
            "Vytvoří config/detekt/baseline.xml ze současných nálezů detektu (páruje se podle signatury)."
        } else {
            "Statická analýza detektem (neblokující: nálezy jen varováním, -Plint.strict=true blokuje)."
        }
        val strict = providers.gradleProperty("lint.strict").map { it.toBoolean() }.getOrElse(lintStrictDefault)
        val root = rootDir
        val reportDir = layout.buildDirectory.dir("reports/detekt").get().asFile
        val baseline = root.resolve("config/detekt/baseline.xml")
        val sources = listOf("eet/src", "core/src", "shared/src", "androidApp/src")
            .map { root.resolve(it) }
            .filter { it.isDirectory }
        classpath = detektCli.get()
        mainClass.set("dev.detekt.cli.Main")
        workingDir = root
        isIgnoreExitValue = true
        // detekt-cli.jar deklaruje v manifestu Add-Opens (platí jen pro java -jar)
        jvmArgs("--add-opens=java.base/java.lang=ALL-UNNAMED")
        args(
            buildList {
                addAll(listOf("--input", sources.joinToString(File.pathSeparator) { it.path }))
                addAll(listOf("--excludes", "**/build/**"))
                addAll(listOf("--config", root.resolve("config/detekt/detekt.yml").path))
                add("--build-upon-default-config")
                if (createBaseline) {
                    addAll(listOf("--create-baseline", "--baseline", baseline.path))
                } else {
                    if (baseline.isFile) addAll(listOf("--baseline", baseline.path))
                    addAll(listOf("--report", "html:${reportDir.resolve("detekt.html")}"))
                    // id „markdown“ (nápověda CLI uvádí „md“, ten se ale tiše ignoruje – MarkdownOutputReport.id)
                    addAll(listOf("--report", "markdown:${reportDir.resolve("detekt.md")}"))
                    addAll(listOf("--report", "sarif:${reportDir.resolve("detekt.sarif")}"))
                    addAll(listOf("--report", "checkstyle:${reportDir.resolve("detekt.xml")}"))
                }
                addAll(listOf("--base-path", root.path))
                add("--parallel")
            },
        )
        if (!createBaseline) doFirst { reportDir.deleteRecursively() }
        doLast {
            val exit = (this as JavaExec).executionResult.get().exitValue
            val checkstyle = reportDir.resolve("detekt.xml")
            val findings = if (checkstyle.isFile) Regex("<error ").findAll(checkstyle.readText()).count() else 0
            val report = reportDir.resolve("detekt.html")
            val warning = "detekt: $findings nových nálezů (neblokující, fáze A) – report: $report"
            when {
                exit == 0 -> {}
                exit == 2 && !createBaseline && !strict -> logger.warn(warning)
                exit == 2 && !createBaseline -> throw GradleException("detekt: $findings nálezů – report: $report")
                exit == 3 -> throw GradleException("detekt: neplatná konfigurace (exit 3) – viz výstup výše")
                else -> throw GradleException("detekt skončil chybou (exit $exit) – viz výstup výše")
            }
        }
    }
}

// Verze aplikace (docs/21): jediný zdroj je version.properties v kořeni. Soubor je zároveň
// xcconfig (#include v iosApp/Configuration/Config.xcconfig), proto přesně jeden řádek bez komentářů
// (komentář .properties „#“ by xcconfig nepřečetl). Kontrola běží při každé konfiguraci,
// tedy i v kroku embedAndSignAppleFrameworkForXcode při buildu z Xcode.
// Známé omezení: předání přes rootProject.extra není kompatibilní s Isolated Projects.
val appVersionText = providers.fileContents(layout.projectDirectory.file("version.properties")).asText.orNull
    ?: throw GradleException(
        "Chybí soubor version.properties v kořeni projektu (obsah: MARKETING_VERSION=X.Y.Z).",
    )
val appVersionMatch = Regex("MARKETING_VERSION=(0|[1-9]\\d?)\\.(0|[1-9]\\d?)\\.(0|[1-9]\\d?)\\n?")
    .matchEntire(appVersionText)
    ?: throw GradleException(
        "Neplatný version.properties: čeká se přesně jeden řádek MARKETING_VERSION=X.Y.Z s koncem řádku LF " +
            "(X, Y, Z = 0–99 bez úvodních nul, bez přípon, bez mezer, komentářů a CRLF), např. MARKETING_VERSION=0.1.0.",
    )
val (appVersionMajor, appVersionMinor, appVersionPatch) = appVersionMatch.destructured.toList().map { it.toInt() }
val appVersionCode = appVersionMajor * 10000 + appVersionMinor * 100 + appVersionPatch
if (appVersionCode < 1) {
    throw GradleException(
        "Neplatný version.properties: verze 0.0.0 dává versionCode 0, Android vyžaduje ≥ 1 (např. 0.0.1).",
    )
}
extra["appVersionName"] = "$appVersionMajor.$appVersionMinor.$appVersionPatch"
extra["appVersionCode"] = appVersionCode
