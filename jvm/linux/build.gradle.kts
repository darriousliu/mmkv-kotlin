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

val isLinux = System.getProperty("os.name").startsWith("Linux")
val nativeBuildDirectory = layout.buildDirectory.dir("native")
val nativeLibrary = nativeBuildDirectory.map { it.file("libmmkvc.so") }
val nativeHash = nativeBuildDirectory.map { it.file("build-linux.hash") }

val configureNative = tasks.register<Exec>("configureNative") {
    onlyIf {
        isLinux
    }
    commandLine(
        "cmake",
        "-S", project.projectDir.absolutePath,
        "-B", nativeBuildDirectory.get().asFile.absolutePath,
        "-DCMAKE_BUILD_TYPE=Release",
    )
}

val buildNative = tasks.register<Exec>("buildNative") {
    onlyIf { isLinux }
    dependsOn(configureNative)
    commandLine(
        "cmake",
        "--build", nativeBuildDirectory.get().asFile.absolutePath,
        "--config", "Release",
        "--parallel",
    )
}

val processBuild = tasks.register("processBuild") {
    onlyIf { isLinux }
    dependsOn(buildNative)
    doLast {
        nativeHash.get().asFile.writeText(
            nativeLibrary.get().asFile.sha256() + System.lineSeparator()
        )
    }
}

tasks.named<ProcessResources>("processResources") {
    if (isLinux) {
        dependsOn(processBuild)
        from(nativeLibrary)
        from(nativeHash)
    }
}

tasks.named<Jar>("jar") {
    doFirst {
        check(isLinux) {
            "The Linux native artifact must be built and published on Linux."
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
        artifactId = "mmkv-kotlin-nativelib-linux",
        version = version.toString(),
    )

    pom {
        name.set("MMKV-Kotlin Linux")
        description.set("MMKV for Kotlin Multiplatform (Linux Native Library)")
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
