import org.gradle.api.provider.ListProperty
import org.gradle.internal.os.OperatingSystem
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeSimulatorTest

plugins {
    alias(libs.plugins.multiplatform)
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

    swiftPMDependencies {
        iosMinimumDeploymentTarget.set("15.0")
        macosMinimumDeploymentTarget.set("12.0")
        discoverClangModulesImplicitly.set(false)
        swiftPackage(
            url = url("https://github.com/Tencent/MMKV.git"),
            version = from(libs.versions.mmkv.get()),
            products = listOf(
                product(
                    name = "MMKV",
                    importedClangModules = setOf("MMKV"),
                ),
            ),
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

tasks.matching { it.name.startsWith("dumpXcodebuildArgsIphone") }.configureEach {
    // Upstream MMKV 2.5.0's Package.swift references UIApplication on iOS without declaring
    // .linkedFramework("UIKit") in linkerSettings, which breaks linking Kotlin's synthetic
    // dynamic package during SwiftPM cinterop discovery on iOS targets.
    @Suppress("UNCHECKED_CAST")
    val additionalXcodeArgs =
        javaClass.getMethod("getAdditionalXcodeArgs").invoke(this) as ListProperty<String>
    additionalXcodeArgs.add("OTHER_LDFLAGS=\$(inherited) -framework UIKit")
}

providers.gradleProperty("mmkv.ios.simulatorDevice").orNull
    ?.takeIf(String::isNotBlank)
    ?.let { simulatorDevice ->
        tasks.withType<KotlinNativeSimulatorTest>().configureEach {
            device.set(simulatorDevice)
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
