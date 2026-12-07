plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.sqldelight)
    alias(libs.plugins.kotlinSerialization)
}

// iOS solo se compila en un Mac (CI `ios` en macos-14) o pidiéndolo con `-Pfinanzen.ios=true`.
// En Windows el foco es Android, y Smart App Control bloquea la DLL sin firmar que Kotlin/Native
// extrae al compilar (ver docs/REDESIGN_PROGRESS.md, 2026-12-07). El código de iosMain no se toca.
val buildIos =
    System.getProperty("os.name").startsWith("Mac") ||
        providers.gradleProperty("finanzen.ios").orNull == "true"

kotlin {
    jvmToolchain(17)

    compilerOptions {
        // Las clases expect/actual siguen en Beta; el proyecto las usa a propósito (platform/).
        freeCompilerArgs.add("-Xexpect-actual-classes")
        // Un aviso del compilador (API obsoleta, variable sin uso…) rompe el build: ver docs/STANDARDS.md.
        allWarningsAsErrors.set(true)
    }

    androidTarget()

    jvm("desktop")

    if (buildIos) {
        listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
            target.binaries.framework {
                baseName = "Shared"
                isStatic = true
            }
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.material.icons.extended)
            implementation(libs.compose.components.resources)

            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.datetime)
            implementation(libs.kotlinx.serialization.json)

            implementation(libs.sqldelight.runtime)
            implementation(libs.sqldelight.coroutines.ext)

            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)

            implementation(libs.androidx.lifecycle.viewmodel)
            implementation(libs.androidx.navigation.compose)
        }

        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }

        androidMain.dependencies {
            implementation(libs.sqldelight.driver.android)
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.biometric)
            implementation(libs.androidx.work.runtime)
            implementation(libs.koin.android)
        }

        val desktopMain by getting {
            dependencies {
                implementation(libs.sqldelight.driver.sqlite)
                // Provee Dispatchers.Main = AWT EventQueue. Sin esto, viewModelScope/stateIn
                // fallan silenciosamente en JVM Desktop y los StateFlow no propagan a la UI.
                implementation(libs.kotlinx.coroutines.swing)
            }
        }

        if (buildIos) {
            iosMain.dependencies {
                implementation(libs.sqldelight.driver.native)
            }
        }
    }
}

android {
    namespace = "com.finanzen.shared"
    compileSdk = 36
    defaultConfig {
        minSdk = 26
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

sqldelight {
    databases {
        create("FinanzenDb") {
            packageName.set("com.finanzen.db")
            schemaOutputDirectory.set(file("src/commonMain/sqldelight/databases"))
            verifyMigrations.set(true)
        }
    }
}
