rootProject.name = "stankova-pokladna"
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

// :eet        – EET 2.0 jádro (Kotlin Multiplatform: Android, iOS, JVM pro testy)
// :core       – doména a data (KMP bez Compose): SQLDelight, fronta EET, číselná řada (docs/16)
// :shared     – sdílená aplikace (Compose Multiplatform UI, tisk, platformní integrace)
// :androidApp – Android aplikace (tenká vrstva nad :shared)
// iosApp/     – Xcode projekt (tenká vrstva nad frameworkem Shared)
include(":eet")
include(":core")
include(":shared")
include(":androidApp")
