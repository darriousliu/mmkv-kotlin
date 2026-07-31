package com.ctrip.flight.mmkv

import java.io.File

internal object JvmTestEnvironment {
    val workDir: File = File(
        System.getProperty("java.io.tmpdir"),
        "mmkv-kotlin-jvm-test-${ProcessHandle.current().pid()}",
    )

    val rootDir: File = workDir.resolve("root")
}
