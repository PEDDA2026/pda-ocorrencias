plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.ktor)
}

group = "ocorrencias.grupo2.pda.estga"
version = "1.0.0"
application {
    mainClass = "ocorrencias.grupo2.pda.estga.ApplicationKt"
}

dependencies {
    api(project(":core"))
    implementation(libs.logback)
    implementation(libs.ktor.serverCore)
    implementation(libs.ktor.serverNetty)
    implementation(libs.postgresql)
    testImplementation(libs.ktor.serverTestHost)
    testImplementation(libs.kotlin.testJunit)
}

tasks.register<JavaExec>("dbTeste") {
    group = "pda"
    description = "Testa a ligação à base de dados PostgreSQL, extensões, permissões e fn_ping()."
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("ocorrencias.grupo2.pda.estga.db.DbTesteMainKt")
    workingDir = rootProject.projectDir
}