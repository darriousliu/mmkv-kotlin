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

// Linux has no universal binary format, so the artifact carries one resource directory per
// architecture: linux-<arch>/libmmkvc.so and linux-<arch>/build-linux.hash. The ELF machine
// numbers guard against a library staged under the wrong architecture.
val elfMachines = mapOf("x86_64" to 62, "aarch64" to 183)
val hostArchitecture = when (System.getProperty("os.arch").lowercase()) {
    "amd64", "x86_64" -> "x86_64"
    "aarch64", "arm64" -> "aarch64"
    else -> null
}

// Libraries built on other machines, laid out as linux-<arch>/libmmkvc.so. The release
// workflow builds aarch64 on an arm64 runner and hands it to the x86-64 publish job.
val prebuiltDirectory = providers.gradleProperty("mmkv.linux.prebuiltDir").orNull
    ?.let { rootDir.resolve(it) }

// Architectures the artifact must contain, e.g. "x86_64,aarch64" when publishing.
val requiredArchitectures = providers.gradleProperty("mmkv.linux.architectures")
    .map { value -> value.split(',').map(String::trim).filter(String::isNotEmpty) }
    .orElse(emptyList())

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

val nativeResources = layout.buildDirectory.dir("native-resources")

val stageNativeLibraries = tasks.register<Sync>("stageNativeLibraries") {
    onlyIf { isLinux }
    dependsOn(buildNative)
    into(nativeResources)
    duplicatesStrategy = DuplicatesStrategy.FAIL
    inputs.property("hostArchitecture", hostArchitecture ?: "unsupported")
    inputs.property("requiredArchitectures", requiredArchitectures)

    val host = hostArchitecture
    val prebuilt = prebuiltDirectory
    if (host != null) {
        from(nativeLibrary) {
            into("linux-$host")
        }
    }
    if (prebuilt != null) {
        from(prebuilt) {
            include(elfMachines.keys.map { "linux-$it/libmmkvc.so" })
        }
    }

    doFirst {
        checkNotNull(host) {
            "Unsupported Linux architecture: ${System.getProperty("os.arch")} " +
                "(supported: ${elfMachines.keys.joinToString()})"
        }
        if (prebuilt != null) {
            check(prebuilt.isDirectory) {
                "mmkv.linux.prebuiltDir does not exist: $prebuilt"
            }
            check(!prebuilt.resolve("linux-$host/libmmkvc.so").exists()) {
                "mmkv.linux.prebuiltDir must not contain the host architecture ($host), " +
                    "which is built here: $prebuilt"
            }
        }
    }

    doLast {
        val outputDirectory = nativeResources.get().asFile
        val staged = elfMachines.keys.filter {
            outputDirectory.resolve("linux-$it/libmmkvc.so").isFile
        }
        staged.forEach { architecture ->
            val library = outputDirectory.resolve("linux-$architecture/libmmkvc.so")
            val expectedMachine = elfMachines.getValue(architecture)
            val machine = library.elfMachine()
            check(machine == expectedMachine) {
                "$library has ELF machine $machine, expected $expectedMachine for $architecture"
            }
            library.resolveSibling("build-linux.hash").writeText(
                library.sha256() + System.lineSeparator()
            )
        }
        val missing = requiredArchitectures.get() - staged.toSet()
        check(missing.isEmpty()) {
            "Linux native libraries missing for: ${missing.joinToString()} " +
                "(staged: ${staged.joinToString().ifEmpty { "none" }})"
        }
        logger.lifecycle("Staged Linux native libraries: ${staged.joinToString()}")
    }
}

tasks.named<ProcessResources>("processResources") {
    if (isLinux) {
        from(stageNativeLibraries)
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

fun File.elfMachine(): Int {
    val header = inputStream().use { it.readNBytes(20) }
    check(
        header.size == 20 &&
            header[0] == 0x7f.toByte() &&
            header[1] == 'E'.code.toByte() &&
            header[2] == 'L'.code.toByte() &&
            header[3] == 'F'.code.toByte()
    ) { "$this is not an ELF file" }
    // EI_CLASS = ELFCLASS64, EI_DATA = ELFDATA2LSB
    check(header[4] == 2.toByte() && header[5] == 1.toByte()) {
        "$this is not a 64-bit little-endian ELF file"
    }
    return (header[18].toInt() and 0xff) or ((header[19].toInt() and 0xff) shl 8)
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
