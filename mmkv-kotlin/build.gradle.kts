import org.gradle.internal.os.OperatingSystem
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.targets.native.tasks.PodBuildTask

plugins {
    alias(libs.plugins.multiplatform)
    alias(libs.plugins.cocoapods)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.kotlin.parcelize)
    alias(libs.plugins.vanniktech.maven.publish)
}

version = findProperty("version").toString()
group = findProperty("group").toString()

@OptIn(ExperimentalKotlinGradlePluginApi::class)
kotlin {
    jvmToolchain(22)
    android {
        namespace = "com.ctrip.flight.mmkv"
        compileSdk = 36
        minSdk = 23
        withDeviceTestBuilder {
            sourceSetTreeName = "test"
        }.configure {
            instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        }
    }
    iosX64()
    iosArm64()
    iosSimulatorArm64()
    @Suppress("DEPRECATION")
    macosX64()
    macosArm64()
    jvm()

    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    cocoapods {
        summary = "Some description for the Shared Module"
        homepage = "Link to the Shared Module homepage"
        ios.deploymentTarget = "15.0"
        osx.deploymentTarget = "12.0"
        framework {
            baseName = "MMKV-Kotlin"
            isStatic = true
        }
        pod(
            name = "MMKV",
            version = libs.versions.mmkv.get(),
        )
    }
    
    sourceSets {
        all {
            languageSettings.optIn("kotlin.RequiresOptIn")
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
        androidMain.dependencies {
            api(libs.mmkv)
        }
        getByName("androidDeviceTest") {
            dependencies {
                implementation(kotlin("test-junit"))
                implementation(libs.junit)
                implementation(libs.androidx.test.core)
                implementation(libs.androidx.test.runner)
                implementation(libs.androidx.test.rules)
            }
        }
        jvmMain.dependencies {
            implementation(libs.kotlinx.atomicfu)
        }
        jvmTest.dependencies {
            val currentOs = OperatingSystem.current()
            val platform = when {
                currentOs.isMacOsX -> "macos"
                currentOs.isWindows -> "windows"
                currentOs.isLinux -> "linux"
                else -> error("Unsupported OS: $currentOs")
            }
            implementation(project(":jvm:$platform"))
            implementation(kotlin("test"))
            implementation(libs.kotlinx.atomicfu)
            implementation(libs.kotlinx.coroutines.core)
        }
    }
}

tasks.withType<PodBuildTask>().configureEach {
    when {
        name.endsWith("Macos") ->
            xcodeBuildSettings.put("MACOSX_DEPLOYMENT_TARGET", "12.0")
        name.endsWith("Ios") || name.endsWith("IosSimulator") ->
            xcodeBuildSettings.put("IPHONEOS_DEPLOYMENT_TARGET", "15.0")
    }
}

mavenPublishing {
    publishToMavenCentral()
    signAllPublications()

    coordinates(
        groupId = group.toString(),
        artifactId = "mmkv-kotlin",
        version = version.toString(),
    )

    pom {
        name.set("MMKV-Kotlin")
        description.set("MMKV for Kotlin Multiplatform")
        url.set("https://github.com/ctripcorp/mmkv-kotlin")
        licenses {
            license {
                name.set("The Apache License, Version 2.0")
                url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
            }
        }
        developers {
            developer {
                id.set("qiaoyuang")
                name.set("Yuang Qiao")
                email.set("qiaoyuang2012@gmail.com")
            }
        }
        scm {
            url.set("https://github.com/ctripcorp/mmkv-kotlin")
            connection.set("scm:git:https://github.com/ctripcorp/mmkv-kotlin.git")
            developerConnection.set("scm:git:https://github.com/ctripcorp/mmkv-kotlin.git")
        }
    }
}
