plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kotlin.ksp)
}

kotlin {
    // Standard KMP configuration for Android
    android {
        namespace = "com.metrolist.shared"
        compileSdk = 36
        minSdk = 26
    }

    jvm("desktop")

    jvmToolchain(21)

    sourceSets {
        all {
            languageSettings.optIn("kotlin.RequiresOptIn")
            languageSettings.optIn("kotlin.ExperimentalStdlibApi")
        }
        val commonMain by getting {
            dependencies {
                // Explicit compose dependencies (replacing deprecated shorthand properties)
                implementation("org.jetbrains.compose.runtime:runtime:1.7.3")
                implementation("org.jetbrains.compose.foundation:foundation:1.7.3")
                implementation("org.jetbrains.compose.material:material:1.7.3")
                implementation("org.jetbrains.compose.material3:material3:1.7.3")

                implementation(libs.ktor.client.core)
                implementation(libs.ktor.client.content.negotiation)
                implementation(libs.ktor.serialization.json)

                implementation(libs.kotlinx.serialization.json)
                implementation(libs.kotlinx.coroutines.core)
                implementation(libs.kotlinx.datetime)

                implementation(libs.datastore)

                // Room KMP
                implementation(libs.room.runtime)
                implementation(libs.sqlite.bundled)

                // QuickJS for cipher deobfuscation
                implementation(libs.quickjs.kt)

                // Koin DI
                implementation(libs.koin.core)
            }
        }
        val androidMain by getting {
            dependencies {
                api(libs.room.runtime)
                implementation(libs.appcompat)
                implementation(libs.activity)
                implementation(libs.ktor.client.okhttp)
                implementation(libs.koin.android)
                implementation(libs.timber)
            }
        }
        val desktopMain by getting {
            dependencies {
                implementation(compose.desktop.currentOs)
                implementation(libs.ktor.client.cio)
                implementation(libs.jna)
            }
        }
    }

    targets.all {
        compilations.all {
            compileTaskProvider.configure {
                compilerOptions {
                    freeCompilerArgs.add("-Xexpect-actual-classes")
                }
            }
        }
    }
}

dependencies {
    add("kspAndroid", libs.room.compiler)
    add("kspDesktop", libs.room.compiler)
    add("kspCommonMainMetadata", libs.room.compiler)
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}
