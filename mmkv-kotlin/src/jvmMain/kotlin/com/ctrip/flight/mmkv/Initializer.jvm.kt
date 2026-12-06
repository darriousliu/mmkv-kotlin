package com.ctrip.flight.mmkv

import com.ctrip.flight.mmkv.JvmTarget.LINUX
import com.ctrip.flight.mmkv.JvmTarget.MACOS
import com.ctrip.flight.mmkv.JvmTarget.WINDOWS
import java.io.File
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

fun initialize(rootDir: String, logLevel: MMKVLogLevel = MMKVLogLevel.LevelDebug) {
    initialize(rootDir, defaultLoader, logLevel)
}

/**
 * Initializes the process-wide MMKV runtime with a custom native-library loader.
 *
 * Repeating this call with the same root directory and library is idempotent. MMKV's native
 * runtime is process-wide, so attempting to replace either value after initialization fails
 * explicitly instead of mixing handles from different native-library instances.
 */
fun initialize(
    rootDir: String,
    loader: MMKVCLibLoader,
    logLevel: MMKVLogLevel = MMKVLogLevel.LevelDebug,
) {
    val libraryPath = loader.load()
    NativeMMKV.initializeRuntime(rootDir, libraryPath, logLevel.ordinal) { level, tag, message ->
        if (level == MMKVLogLevel.LevelNone.ordinal || level < logLevel.ordinal) {
            return@initializeRuntime
        }
        val prefix = when (level) {
            MMKVLogLevel.LevelDebug.ordinal -> "DEBUG"
            MMKVLogLevel.LevelInfo.ordinal -> "INFO"
            MMKVLogLevel.LevelWarning.ordinal -> "WARNING"
            MMKVLogLevel.LevelError.ordinal -> "ERROR"
            else -> "LOG"
        }
        println("[$tag] $prefix: $message")
    }
}

/**
 * MMKV C library loader.
 */
fun interface MMKVCLibLoader {
    /**
     * Returns an absolute or relative path to the native library.
     */
    fun load(): String
}

private val defaultLoader: MMKVCLibLoader by lazy {
    MMKVCLibLoader {
        val name = when (jvmTarget) {
            MACOS, LINUX -> "libmmkvc"
            WINDOWS -> "mmkvc"
        }
        val extension = when (jvmTarget) {
            MACOS -> "dylib"
            LINUX -> "so"
            WINDOWS -> "dll"
        }
        val expectedSha256 = loadBundledLibraryHash()
        val cacheDir = File(System.getProperty("user.home"))
            .resolve(".cache")
            .resolve("mmkv-kotlin")
            .toPath()

        extractNativeLibrary(
            cacheDir = cacheDir,
            libraryName = name,
            extension = extension,
            expectedSha256 = expectedSha256,
        ) {
            loadBundledLibraryBytes(name, extension)
        }.toAbsolutePath().toString()
    }
}

private val extractionLocks = ConcurrentHashMap<Path, ReentrantLock>()

/**
 * Publishes a bundled library to an immutable, content-addressed cache path.
 *
 * A JVM lock prevents overlapping [FileChannel.lock] calls in this process, while the file lock
 * serializes extraction between processes. The final file is never overwritten when its content
 * is valid, which also makes the path safe to load directly on Windows.
 */
internal fun extractNativeLibrary(
    cacheDir: Path,
    libraryName: String,
    extension: String,
    expectedSha256: String,
    bytesProvider: () -> ByteArray,
): Path {
    require(expectedSha256.matches(Regex("[0-9a-fA-F]{64}"))) {
        "Invalid bundled native library SHA-256: $expectedSha256"
    }
    require(libraryName.isNotBlank() && extension.isNotBlank()) {
        "Native library name and extension must not be blank"
    }

    val normalizedHash = expectedSha256.lowercase()
    val normalizedCacheDir = cacheDir.toAbsolutePath().normalize()
    val target = normalizedCacheDir.resolve("$libraryName-$normalizedHash.$extension")
    val jvmLock = extractionLocks.computeIfAbsent(target) { ReentrantLock() }

    return jvmLock.withLock {
        Files.createDirectories(normalizedCacheDir)
        val lockPath = normalizedCacheDir.resolve("$libraryName-$normalizedHash.lock")
        FileChannel.open(
            lockPath,
            StandardOpenOption.CREATE,
            StandardOpenOption.WRITE,
        ).use { lockChannel ->
            lockChannel.lock().use {
                if (target.hasExpectedHash(normalizedHash)) {
                    return@withLock target
                }

                val bytes = bytesProvider()
                val actualBundledHash = bytes.sha256()
                check(actualBundledHash == normalizedHash) {
                    "Bundled native library hash mismatch: expected=$normalizedHash, actual=$actualBundledHash"
                }
                publishAtomically(target, bytes, normalizedHash)
            }
        }
        check(target.hasExpectedHash(normalizedHash)) {
            "Native library cache verification failed: $target"
        }
        target
    }
}

private fun publishAtomically(target: Path, bytes: ByteArray, expectedSha256: String) {
    val staging = Files.createTempFile(
        target.parent,
        "${target.fileName}.",
        ".part",
    )
    try {
        FileChannel.open(
            staging,
            StandardOpenOption.WRITE,
            StandardOpenOption.TRUNCATE_EXISTING,
        ).use { channel ->
            val buffer = ByteBuffer.wrap(bytes)
            while (buffer.hasRemaining()) {
                channel.write(buffer)
            }
            channel.force(true)
        }
        check(staging.hasExpectedHash(expectedSha256)) {
            "Staged native library hash mismatch: $staging"
        }

        // A mismatched content-addressed target is corrupt. Remove it under the process lock so
        // ATOMIC_MOVE never has implementation-specific target-exists behavior.
        Files.deleteIfExists(target)
        try {
            Files.move(staging, target, StandardCopyOption.ATOMIC_MOVE)
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(staging, target, StandardCopyOption.REPLACE_EXISTING)
        }
    } finally {
        Files.deleteIfExists(staging)
    }
}

private fun loadBundledLibraryBytes(name: String, extension: String): ByteArray {
    val resourcePath = nativeResourcePath("$name.$extension")
    val stream = MMKV_KMP::class.java.getResourceAsStream(resourcePath)
        ?: error(missingResourceMessage("Bundled native library", resourcePath))
    return stream.use { it.readAllBytes() }
}

private fun loadBundledLibraryHash(): String {
    val hashResourcePath = nativeResourcePath("build-${jvmTarget.name.lowercase()}.hash")
    val stream = MMKV_KMP::class.java.getResourceAsStream(hashResourcePath)
        ?: error(missingResourceMessage("Bundled native hash file", hashResourcePath))
    return stream.use { it.readAllBytes().decodeToString().trim().lowercase() }
}

private fun nativeResourcePath(fileName: String): String {
    val directory = nativeResourceDirectory()
    return if (directory.isEmpty()) "/$fileName" else "/$directory/$fileName"
}

private fun missingResourceMessage(kind: String, resourcePath: String): String =
    "$kind $resourcePath not found " +
        "(os='${System.getProperty("os.name")}', arch='${System.getProperty("os.arch")}'). " +
        "Add the mmkv-kotlin-nativelib artifact for this platform, " +
        "using the same version as mmkv-kotlin."

private fun Path.hasExpectedHash(expectedSha256: String): Boolean =
    Files.isRegularFile(this) &&
        runCatching { toFile().sha256().equals(expectedSha256, ignoreCase = true) }
            .getOrDefault(false)
