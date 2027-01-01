import com.vanniktech.maven.publish.JavadocJar
import com.vanniktech.maven.publish.KotlinMultiplatform
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.jetbrains.compose)
    alias(libs.plugins.jetbrains.compose.compiler)
    alias(libs.plugins.dokka)
    alias(libs.plugins.kotlin.nativeCocoaPods)
    alias(libs.plugins.maven.publish)
}

kotlin {
    @OptIn(ExperimentalKotlinGradlePluginApi::class)
    applyDefaultHierarchyTemplate {
        common {
            group("nonMobile") {
                withJvm()
                withJs()
                withWasmJs()
            }
        }
    }

    android {
        namespace = ProjectConfiguration.Alarmee.namespace
        compileSdk = ProjectConfiguration.Alarmee.compileSDK
        minSdk = ProjectConfiguration.Alarmee.minSDK

        // The library ships drawables (ic_notification), which the KMP Android plugin doesn't package by default.
        androidResources.enable = true

        withHostTest {}

        optimization {
            consumerKeepRules.file("consumer-rules.pro")
            consumerKeepRules.publish = true
        }

        compilerOptions {
            jvmTarget.set(JvmTarget.fromTarget(ProjectConfiguration.Compiler.jvmTarget))
        }
    }

    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach {
        it.binaries.framework {
            baseName = "alarmee"
            isStatic = true
        }
    }

    jvm()

    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        browser()
    }

    js(IR) {
        browser()
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.kmpkit)
            implementation(libs.kotlin.coroutines.core)
            implementation(compose.foundation)
        }

        androidMain {
            dependencies {
                implementation(libs.android.startup)
            }
        }

        getByName("androidHostTest").dependencies {
            implementation(kotlin("test-junit"))
        }
    }
}

// Compose 1.12.2 fails web test runs on a target without an executable binary. This library has no web tests and ships no executable.
tasks.matching { it.name.startsWith("checkComposeUiTestConfigurationFor") }.configureEach { enabled = false }

// region Publishing

group = ProjectConfiguration.Alarmee.Maven.group
version = ProjectConfiguration.Alarmee.versionName

mavenPublishing {
    publishToMavenCentral(automaticRelease = true)

    // Only disable signing if the flag is explicitly set to false
    val signAllPublicationsProperty = findProperty("mavenPublishing.signAllPublications")
    if (signAllPublicationsProperty == null || signAllPublicationsProperty.toString().toBoolean()) {
        signAllPublications()
    }

    coordinates(groupId = group.toString(), artifactId = ProjectConfiguration.Alarmee.Maven.name.lowercase(), version = version.toString())
    configure(
        platform = KotlinMultiplatform(
            javadocJar = JavadocJar.Dokka("dokkaGeneratePublicationHtml"),
            sourcesJar = true,
        )
    )

    pom {
        name = ProjectConfiguration.Alarmee.Maven.name
        description = ProjectConfiguration.Alarmee.Maven.description
        url = ProjectConfiguration.Alarmee.Maven.packageUrl

        licenses {
            license {
                name = "The Apache License, Version 2.0"
                url = "http://www.apache.org/licenses/LICENSE-2.0.txt"
            }
        }

        issueManagement {
            system = "GitHub Issues"
            url = "${ProjectConfiguration.Alarmee.Maven.packageUrl}/issues"
        }

        developers {
            developer {
                id = ProjectConfiguration.Alarmee.Maven.Developer.id
                name = ProjectConfiguration.Alarmee.Maven.Developer.name
                email = ProjectConfiguration.Alarmee.Maven.Developer.email
            }
        }

        scm {
            connection = "scm:git:https://${ProjectConfiguration.Alarmee.Maven.gitUrl}"
            developerConnection = "scm:git:ssh://git@${ProjectConfiguration.Alarmee.Maven.gitUrl}"
            url = ProjectConfiguration.Alarmee.Maven.packageUrl
        }
    }
}

// endregion Publishing
