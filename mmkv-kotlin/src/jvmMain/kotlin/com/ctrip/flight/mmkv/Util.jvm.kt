package com.ctrip.flight.mmkv

import java.io.File
import java.io.FileInputStream
import java.lang.foreign.Arena
import java.security.MessageDigest

actual fun backupOneToDirectory(
    mmapID: String,
    dstDir: String,
    rootPath: String?
): Boolean {
    return NativeMMKV.backupOneToDirectory(mmapID, dstDir, rootPath)
}

actual fun pageSize(): Long {
    return NativeMMKV.pageSize()
}

actual fun setLogLevel(logLevel: MMKVLogLevel) {
    NativeMMKV.setLogLevel(logLevel.ordinal)
}

actual fun version(): String {
    return NativeMMKV.version()
}

actual fun unregisterHandler() {
    NativeMMKV.unregisterHandler()
}

internal fun <T> useArena(arena: Arena = Arena.ofConfined(), block: Arena.() -> T): T =
    with(arena) {
        use(block)
    }

internal val jvmTarget by lazy {
    val osName = System.getProperty("os.name")
    when {
        osName == "Mac OS X" -> JvmTarget.MACOS
        osName.startsWith("Win") -> JvmTarget.WINDOWS
        osName.startsWith("Linux") -> JvmTarget.LINUX
        else -> error("Unsupported OS: $osName")
    }
}

internal enum class JvmTarget {
    MACOS,
    WINDOWS,
    LINUX;
}

/**
 * Returns the resource directory of the bundled native library, without slashes.
 *
 * macOS ships one universal binary and Windows one x86-64 binary at the resource root. Linux
 * has no universal binary format, so its artifact carries one directory per architecture.
 */
internal fun nativeResourceDirectory(
    target: JvmTarget = jvmTarget,
    osArch: String = System.getProperty("os.arch"),
): String = when (target) {
    JvmTarget.MACOS, JvmTarget.WINDOWS -> ""
    JvmTarget.LINUX -> "linux-${linuxArchitecture(osArch)}"
}

private fun linuxArchitecture(osArch: String): String = when (osArch.lowercase()) {
    "amd64", "x86_64" -> "x86_64"
    "aarch64", "arm64" -> "aarch64"
    else -> throw UnsupportedOperationException(
        "Unsupported Linux architecture: $osArch (supported: x86_64, aarch64)"
    )
}

internal fun File.sha256(): String {
    val buffer = ByteArray(8192)
    val digest = MessageDigest.getInstance("SHA-256")

    FileInputStream(this).use { inputStream ->
        var bytesRead: Int
        while (inputStream.read(buffer).also { bytesRead = it } != -1) {
            digest.update(buffer, 0, bytesRead)
        }
    }

    return digest.digest().joinToString("") { "%02x".format(it) }
}

internal fun ByteArray.sha256(): String =
    MessageDigest.getInstance("SHA-256")
        .digest(this)
        .joinToString("") { "%02x".format(it) }
