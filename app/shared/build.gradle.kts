import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
}

// The Android app supplies its URL through BuildConfig. Generate the Desktop fallback from .env.
val desktopServerUrl = providers.fileContents(rootProject.layout.projectDirectory.file(".env"))
    .asText.orElse("").map { env ->
        env.lineSequence()
            .filter { '=' in it && it.substringBefore('=').trim() == "PDA_SERVIDOR_URL_DESKTOP" }
            .map { it.substringAfter('=').trim().removeSurrounding("\"") }
            .lastOrNull()?.takeIf(String::isNotEmpty) ?: "http://localhost:8080"
    }
val generateServerConfig = tasks.register("generateServerConfig") {
    val serverUrl = desktopServerUrl
    val outDir = layout.buildDirectory.dir("generated/serverConfig/kotlin")
    inputs.property("desktopUrl", serverUrl)
    outputs.dir(outDir)
    doLast {
        val desktopUrlLiteral = serverUrl.get()
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("$", "\\$")
        val file = outDir.get().file("ocorrencias/grupo2/pda/estga/ServerConfig.kt").asFile
        file.parentFile.mkdirs()
        file.writeText(
            """
            |// Gerado por generateServerConfig a partir do .env — não editar.
            |package ocorrencias.grupo2.pda.estga
            |
            |internal object ServerConfig {
            |    const val DESKTOP_URL = "$desktopUrlLiteral"
            |}
            |""".trimMargin()
        )
    }
}

// O Android Studio corre esta tarefa ao sincronizar: assim o ServerConfig existe no IDE.
tasks.matching { it.name == "prepareKotlinIdeaImport" }.configureEach {
    dependsOn(generateServerConfig)
}

kotlin {
    jvm()
    sourceSets.named("jvmMain") {
        kotlin.srcDir(generateServerConfig)
    }
    android {
        namespace = "ocorrencias.grupo2.pda.estga.app.shared"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()
        compilerOptions {
            jvmTarget = JvmTarget.JVM_11
        }
        androidResources {
            enable = true
        }
        withHostTest {
            isIncludeAndroidResources = true
        }
        withDeviceTestBuilder {
            sourceSetTreeName = "test"
        }.configure {
            instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        }
    }
    sourceSets {
        androidMain.dependencies {
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.compose.uiTooling)
            implementation(libs.ktor.clientOkhttp)
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.core.ktx)
            implementation(libs.androidx.exifinterface)
        }
        jvmMain.dependencies {
            implementation(libs.ktor.clientOkhttp)
        }
        commonMain.dependencies {
            api(project(":core"))
            implementation(libs.kotlinx.coroutinesCore)
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.ktor.clientCore)
            implementation(libs.ktor.clientContentNegotiation)
            implementation(libs.ktor.serializationKotlinxJsonCommon)
            implementation(libs.compose.materialIconsExtended)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutinesTest)
        }
        getByName("androidDeviceTest").dependencies {
            implementation(libs.androidx.testRunner)
        }
    }
}

dependencies {
    androidRuntimeClasspath(libs.compose.uiTooling)
}
