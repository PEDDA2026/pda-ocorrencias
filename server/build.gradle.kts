plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.ktor)
}

group = "ocorrencias.grupo2.pda.estga"
version = "1.0.0"
application {
    mainClass = "ocorrencias.grupo2.pda.estga.ApplicationKt"
    applicationDefaultJvmArgs = listOf("-Xmx512m")
}

dependencies {
    api(project(":core"))
    implementation(libs.logback)
    implementation(libs.kotlinx.coroutinesCore)
    implementation(libs.ktor.serverCore)
    implementation(libs.ktor.serverNetty)
    implementation(libs.ktor.serverCallLogging)
    implementation(libs.ktor.serverContentNegotiation)
    implementation(libs.ktor.serverStatusPages)
    implementation(libs.ktor.serializationKotlinxJson)
    implementation(libs.hikaricp)
    implementation(libs.flyway.core)
    implementation(libs.flyway.databasePostgresql)
    implementation(libs.ktor.serverAuth)
    implementation(libs.ktor.serverAuthJwt)
    implementation(libs.ktor.serverBodyLimit)

    implementation(libs.postgresql)
    implementation(libs.bcrypt)
    // Cliente HTTP usado pela rota /tiles para ir buscar os PNG ao contentor de tiles (PEDDA-57)
    implementation(libs.ktor.clientCore)
    implementation(libs.ktor.clientOkhttp)
    // Geometria para GET /geo/freguesia: ponto dentro de polígono (limites CAOP2025)
    implementation(libs.jts.core)
    // Envio de notificações push (PEDDA-54)
    implementation(libs.firebase.admin)
    testImplementation(libs.ktor.serverTestHost)
    testImplementation(libs.kotlin.testJunit)
}

tasks.processResources {
    exclude("photos/users/**")
}

tasks.named<JavaExec>("run") {
    workingDir = rootProject.projectDir
}

tasks.withType<Test>().configureEach {
    workingDir = rootProject.projectDir
}

tasks.register<JavaExec>("dbTeste") {
    group = "pda"
    description = "Testa a ligação à base de dados PostgreSQL, extensões, permissões e fn_ping()."
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("ocorrencias.grupo2.pda.estga.bd.DbTesteMainKt")
    workingDir = rootProject.projectDir
}