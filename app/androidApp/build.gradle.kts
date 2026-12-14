import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.googleServices)
}

val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.isFile) file.reader().use { load(it) }
}
val androidUrlFromEnv = providers.fileContents(rootProject.layout.projectDirectory.file(".env"))
    .asText.orElse("").map { env ->
        env.lineSequence()
            .filter { '=' in it && it.substringBefore('=').trim() == "PDA_SERVIDOR_URL_ANDROID" }
            .map { it.substringAfter('=').trim().removeSurrounding("\"") }
            .lastOrNull().orEmpty()
    }
val serverUrl = listOf(
    providers.gradleProperty("pda.servidor").orNull,
    localProperties.getProperty("pda.servidor"),
    androidUrlFromEnv.get(),
).firstOrNull { !it.isNullOrBlank() }?.trim() ?: "http://127.0.0.1:8080"
val serverUrlLiteral = serverUrl
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")
    .replace("\n", "\\n")
    .replace("\r", "\\r")

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
    }
}

dependencies {
    implementation(project(":app:shared"))
    implementation(libs.kotlinx.coroutinesCore)
    implementation(libs.kotlinx.serializationJson)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodelCompose)
    implementation(libs.androidx.lifecycle.runtimeCompose)
    implementation(libs.androidx.material3)

    implementation(libs.compose.uiToolingPreview)
    implementation(libs.navigation.compose)
    debugImplementation(libs.compose.uiTooling)

    // Notificações push (FCM)
    implementation(libs.androidx.core.ktx)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)

    testImplementation(libs.kotlin.testJunit)
}

android {
    namespace = "ocorrencias.grupo2.pda.estga"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "ocorrencias.grupo2.pda.estga"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0"
        buildConfigField("String", "SERVIDOR_URL", "\"$serverUrlLiteral\"")
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}
