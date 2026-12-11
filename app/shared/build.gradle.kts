import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

// URL do servidor lido por ordem de prioridade e gerado como constante em ServerConfig.kt:
//   1. -Ppda.servidor=<url> (ex.: build de release / APK)
//   2. .env da raiz (PDA_SERVIDOR_URL_ANDROID / PDA_SERVIDOR_URL_DESKTOP)
//   3. valores por omissão
val serverUrlOverride = providers.gradleProperty("pda.servidor").orElse("")
val serverConfigEnv = providers.fileContents(rootProject.layout.projectDirectory.file(".env")).asText.orElse("")
val generateServerConfig = tasks.register("generateServerConfig") {
    val override = serverUrlOverride
    val envText = serverConfigEnv
    val outDir = layout.buildDirectory.dir("generated/serverConfig/kotlin")
    inputs.property("serverOverride", override)
    inputs.property("env", envText)
    outputs.dir(outDir)
    doLast {
        val cliUrl = override.get().trim()
        val vars = envText.get().lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") && '=' in it }
            .associate { it.substringBefore('=').trim() to it.substringAfter('=').trim().removeSurrounding("\"") }
        fun url(key: String, default: String) =
            (cliUrl.ifEmpty { vars[key]?.takeIf { it.isNotEmpty() } ?: default })
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
        val file = outDir.get().file("ocorrencias/grupo2/pda/estga/ServerConfig.kt").asFile
        file.parentFile.mkdirs()
        file.writeText(
            """
            |// Gerado por generateServerConfig a partir do .env — não editar.
            |package ocorrencias.grupo2.pda.estga
            |
            |internal object ServerConfig {
            |    const val ANDROID_URL = "${url("PDA_SERVIDOR_URL_ANDROID", "http://127.0.0.1:8080")}"
            |    const val DESKTOP_URL = "${url("PDA_SERVIDOR_URL_DESKTOP", "http://localhost:8080")}"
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
    sourceSets.commonMain {
        kotlin.srcDir(generateServerConfig)
    }
    jvm()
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
        }
        jvmMain.dependencies {
            implementation(libs.ktor.clientOkhttp)
        }
        commonMain.dependencies {
            api(project(":core"))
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
        }
        getByName("androidDeviceTest").dependencies {
            implementation(libs.androidx.testRunner)
        }
    }
}

dependencies {
    androidRuntimeClasspath(libs.compose.uiTooling)
}