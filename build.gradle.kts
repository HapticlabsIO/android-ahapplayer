import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    `maven-publish`
    // For the example app
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
}

description = "A module to play .ahap haptic files with their audio on Android"

val repositoryPath = "github.com/HapticlabsIO/android-ahapplayer"

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
    }
}

android {
    namespace = "io.hapticlabs.ahapplayer"
    // Like haptics-engine's
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        minSdk = 24
        aarMetadata {
            // haptics-engine's, so that apps don't have to compile against 37.2
            minCompileSdk = 36
        }

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    sourceSets {
        // The instrumented tests play the .ahap files of the example app
        getByName("androidTest").assets.srcDir("example/src/main/assets")
    }

    publishing {
        singleVariant("release") {
            withSourcesJar()
            withJavadocJar()
        }
    }
}

publishing {
    publications {
        register<MavenPublication>("release") {
            pom {
                name = "Hapticlabs AHAP Player"
                description = project.description
                url = "https://$repositoryPath"
                inceptionYear = "2026"
                licenses {
                    license {
                        name = "MIT License"
                        url = "https://$repositoryPath/blob/main/LICENSE.txt"
                    }
                }
                scm {
                    connection = "scm:git:git://$repositoryPath.git"
                    developerConnection = "scm:git:git://$repositoryPath.git"
                    url = "https://$repositoryPath"
                }
            }

            afterEvaluate {
                from(components["release"])
            }
        }
    }
}

dependencies {
    // AhapPlayer is the engine's HapticPlayer for .ahap files
    api(libs.haptics.engine)
    testImplementation(libs.junit)
    testImplementation(libs.json)
    androidTestImplementation(libs.junit)
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
