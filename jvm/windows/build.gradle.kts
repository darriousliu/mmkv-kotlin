import org.jetbrains.kotlin.gradle.dsl.JvmTarget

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

val isWindows = System.getProperty("os.name").startsWith("Win")
val nativeBuildDirectory = layout.buildDirectory.dir("native")
val nativeLibrary = nativeBuildDirectory.map { it.file("mmkvc.dll") }
val nativeHash = nativeBuildDirectory.map { it.file("build-windows.hash") }

val processBuild = tasks.register<Exec>("processBuild") {
    onlyIf {
        isWindows
    }
    workingDir = project.file("src")
    environment("MMKVC_RESOURCE_DIR", nativeBuildDirectory.get().asFile.absolutePath)
    commandLine("pwsh", "-NoProfile", "-NonInteractive", "-Command", """
        ${'$'}ErrorActionPreference = 'Stop'
        ${'$'}library = Join-Path ${'$'}PWD 'x64/Release/mmkvc.dll'
        ${'$'}resourceDir = ${'$'}env:MMKVC_RESOURCE_DIR
        if (Test-Path ${'$'}library) {
            Remove-Item -Force ${'$'}library
        }
        & msbuild native-binding-windows.sln /m /p:Configuration=Release /p:Platform=x64
        if (${'$'}LASTEXITCODE -ne 0) {
            throw "msbuild failed with exit code ${'$'}LASTEXITCODE"
        }
        if (-not (Test-Path ${'$'}library)) {
            throw "msbuild succeeded without producing ${'$'}library"
        }
        New-Item -ItemType Directory -Force -Path ${'$'}resourceDir | Out-Null
        ${'$'}resourceLibrary = Join-Path ${'$'}resourceDir 'mmkvc.dll'
        ${'$'}hashFile = Join-Path ${'$'}resourceDir 'build-windows.hash'
        Copy-Item -Force ${'$'}library ${'$'}resourceLibrary
        ${'$'}hash = (Get-FileHash -Algorithm SHA256 -Path ${'$'}resourceLibrary).Hash.ToLowerInvariant()
        [System.IO.File]::WriteAllText(
            ${'$'}hashFile,
            ${'$'}hash + [Environment]::NewLine,
            [System.Text.UTF8Encoding]::new(${'$'}false)
        )
    """.trimIndent())
}

tasks.named<ProcessResources>("processResources") {
    if (isWindows) {
        dependsOn(processBuild)
        from(nativeLibrary)
        from(nativeHash)
    }
}

tasks.named<Jar>("jar") {
    doFirst {
        check(isWindows) {
            "The Windows native artifact must be built and published on Windows."
        }
    }
}

mavenPublishing {
    publishToMavenCentral()
    signAllPublications()

    coordinates(
        groupId = group.toString(),
        artifactId = "mmkv-kotlin-nativelib-windows",
        version = version.toString(),
    )

    pom {
        name.set("MMKV-Kotlin Windows")
        description.set("MMKV for Kotlin Multiplatform (Windows Native Library)")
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
