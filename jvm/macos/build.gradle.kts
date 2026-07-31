import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.security.MessageDigest

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.vanniktech.maven.publish)
}

version = findProperty("version").toString()
group = findProperty("group").toString()

kotlin {
    jvmToolchain(22)
    compilerOptions {
        jvmTarget = JvmTarget.JVM_22
    }
}

val isMacOS = System.getProperty("os.name").startsWith("Mac")
val deploymentTarget = providers.gradleProperty("mmkv.macos.deploymentTarget").orElse("12.0")
val nativeBuildRoot = layout.buildDirectory.dir("native")
val universalLibrary = nativeBuildRoot.map { it.file("libmmkvc.dylib") }
val nativeHash = nativeBuildRoot.map { it.file("build-macos.hash") }

fun registerMacSlice(architecture: String): TaskProvider<Exec> {
    val capitalizedArchitecture = architecture.replaceFirstChar(Char::uppercaseChar)
    val sliceDirectory = nativeBuildRoot.map { it.dir(architecture) }
    val configure = tasks.register<Exec>("configureNative$capitalizedArchitecture") {
        onlyIf { isMacOS }
        commandLine(
            "cmake",
            "-S", project.projectDir.absolutePath,
            "-B", sliceDirectory.get().asFile.absolutePath,
            "-DCMAKE_BUILD_TYPE=Release",
            "-DCMAKE_OSX_ARCHITECTURES=$architecture",
            "-DCMAKE_OSX_DEPLOYMENT_TARGET=${deploymentTarget.get()}",
        )
    }
    return tasks.register<Exec>("buildNative$capitalizedArchitecture") {
        onlyIf { isMacOS }
        dependsOn(configure)
        commandLine(
            "cmake",
            "--build", sliceDirectory.get().asFile.absolutePath,
            "--config", "Release",
            "--parallel",
        )
    }
}

val buildNativeArm64 = registerMacSlice("arm64")
val buildNativeX86_64 = registerMacSlice("x86_64")

val processBuild = tasks.register<Exec>("processBuild") {
    onlyIf {
        isMacOS
    }
    dependsOn(buildNativeArm64, buildNativeX86_64)
    val arm64Library = nativeBuildRoot.map { it.file("arm64/libmmkvc.dylib") }
    val x86_64Library = nativeBuildRoot.map { it.file("x86_64/libmmkvc.dylib") }
    commandLine(
        "lipo",
        "-create",
        arm64Library.get().asFile.absolutePath,
        x86_64Library.get().asFile.absolutePath,
        "-output",
        universalLibrary.get().asFile.absolutePath,
    )
    doFirst {
        universalLibrary.get().asFile.parentFile.mkdirs()
    }
    doLast {
        nativeHash.get().asFile.writeText(
            universalLibrary.get().asFile.sha256() + System.lineSeparator()
        )
    }
}

tasks.named<ProcessResources>("processResources") {
    if (isMacOS) {
        dependsOn(processBuild)
        from(universalLibrary)
        from(nativeHash)
    }
}

tasks.named<Jar>("jar") {
    doFirst {
        check(isMacOS) {
            "The macOS native artifact must be built and published on macOS."
        }
    }
}

fun File.sha256(): String {
    val digest = MessageDigest.getInstance("SHA-256")
    inputStream().buffered().use { input ->
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            digest.update(buffer, 0, read)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

mavenPublishing {
    publishToMavenCentral()
    signAllPublications()

    coordinates(
        groupId = group.toString(),
        artifactId = "mmkv-kotlin-nativelib-macos",
        version = version.toString(),
    )

    pom {
        name.set("MMKV-Kotlin MacOS")
        description.set("MMKV for Kotlin Multiplatform (MacOS Native Library)")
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
