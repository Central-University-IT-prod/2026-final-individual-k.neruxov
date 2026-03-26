// Файл взят из темплейта команды Хорошо.

import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.allOpen)
    alias(libs.plugins.spring.boot)
    alias(libs.plugins.spring.dependency.management)
    alias(libs.plugins.spring.jpa)
    alias(libs.plugins.spring.kotlin)
    alias(libs.plugins.jacoco)
    alias(libs.plugins.openapi.generator)
    alias(libs.plugins.spotless)
}

group = "xyz.neruxov.abtest"
version = "0.0.1-SNAPSHOT"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(17)
    }
}

repositories {
    mavenCentral()
    maven("https://oss.sonatype.org/content/repositories/snapshots/")
}

dependencies {
    implementation(platform(libs.testcontainers.bom))
    implementation(libs.bundles.testcontainers)
    implementation(libs.bundles.kotlin)

    implementation(libs.caffeine)
    implementation(libs.bucket4j.core)
    implementation(libs.bucket4j.caffeine)
    implementation(libs.jexl)

    implementation(libs.micrometer.prometheus)

    implementation(libs.spring.boot.starter)
    implementation(libs.spring.boot.actuator)
    implementation(libs.spring.boot.validation)
    implementation(libs.spring.boot.cache)
    implementation(libs.spring.boot.jpa)
    implementation(libs.spring.boot.web)
    implementation(libs.spring.boot.data.rest)
    implementation(libs.spring.boot.security)

    implementation(libs.liquibase)

    implementation(libs.jwt.api)
    runtimeOnly(libs.jwt.impl)
    runtimeOnly(libs.jwt.jackson)

    implementation(libs.springdoc.scalar)
    implementation(libs.springdoc.ui)

    developmentOnly(libs.spring.boot.devtools)
    developmentOnly(libs.spring.boot.docker)

    runtimeOnly(libs.postgres)

    testImplementation(libs.testcontainers.junit)
    testImplementation(libs.testcontainers.postgres)
    testImplementation(libs.testcontainers.localstack)

    testImplementation(libs.spring.boot.test)
    testImplementation(libs.spring.boot.testcontainers)
    testImplementation(libs.stove.spring)
    testImplementation(libs.stove.http)

    testImplementation(libs.mockk)
    testImplementation(libs.kotest.runner.junit5)
    testImplementation(libs.kotest.assertions.core)
    testImplementation(libs.bundles.restassured)
}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll("-Xjsr305=strict")
    }
}

spotless {
    kotlin {
        target("src/**/*.kt")
        ktlint()
    }
    kotlinGradle {
        target("*.gradle.kts", "gradle/**/*.gradle.kts")
        ktlint()
    }
}

allOpen {
    annotation("jakarta.persistence.Entity")
    annotation("jakarta.persistence.MappedSuperclass")
    annotation("jakarta.persistence.Embeddable")
}

tasks.withType<Test> {
    useJUnitPlatform()
    finalizedBy(tasks.jacocoTestReport)
}

tasks.register("lint") {
    group = "verification"
    description = "Runs Kotlin lint checks."
    dependsOn("spotlessCheck")
}

tasks.register("format") {
    group = "formatting"
    description = "Formats Kotlin sources and Gradle Kotlin DSL files."
    dependsOn("spotlessApply")
}

tasks.jacocoTestReport {
    dependsOn(tasks.test)

    reports {
        html.outputLocation = file("jacoco")
    }

    doLast {
        println("Test Coverage Report: file://$rootDir/jacoco/index.html")
    }

    classDirectories.setFrom(
        files(
            classDirectories.files.map {
                fileTree(it) {
                    // пока ничего тут нет :)
                }
            },
        ),
    )
}

openApiGenerate {
    generatorName.set("kotlin-spring")
    inputSpec.set("$rootDir/src/main/resources/openapi/openapi.yml")
    outputDir.set("$buildDir/generated")
    apiPackage.set("xyz.neruxov.abtest.api")
    modelPackage.set("xyz.neruxov.abtest.api.model")
    invokerPackage.set("xyz.neruxov.abtest.api.invoker")
    additionalProperties.set(
        mapOf(
            "exceptionHandler" to false,
        ),
    )
    configOptions.set(
        mapOf(
            "interfaceOnly" to "true",
            "useSpringBoot3" to "true",
            "serializationLibrary" to "jackson",
            "useTags" to "true",
            "generateAliasAsModel" to "false",
        ),
    )
}

tasks.withType<KotlinCompile> {
    dependsOn(tasks.openApiGenerate)
}

sourceSets["main"].java.srcDir("$buildDir/generated/src/main/kotlin")

jacoco {
    toolVersion = "0.8.12"
    reportsDirectory = layout.projectDirectory.dir("jacoco")
}
