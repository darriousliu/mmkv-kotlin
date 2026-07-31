package com.ctrip.flight.mmkv

import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NativeLibraryCacheTest {
    @Test
    fun concurrentExtractionPublishesOneImmutableFile() {
        val cacheDir = Files.createTempDirectory("mmkv-native-cache-test")
        try {
            val bytes = ByteArray(128 * 1024) { index -> (index % 251).toByte() }
            val expectedHash = bytes.sha256()
            val providerCalls = AtomicInteger()
            val start = CountDownLatch(1)
            val executor = Executors.newFixedThreadPool(8)
            try {
                val futures = List(32) {
                    executor.submit<java.nio.file.Path> {
                        start.await()
                        extractNativeLibrary(
                            cacheDir = cacheDir,
                            libraryName = "libmmkvc",
                            extension = "dylib",
                            expectedSha256 = expectedHash,
                        ) {
                            providerCalls.incrementAndGet()
                            bytes
                        }
                    }
                }

                start.countDown()
                val paths = futures.map { it.get(30, TimeUnit.SECONDS) }
                val extracted = paths.first()

                assertEquals(1, paths.distinct().size)
                assertEquals(1, providerCalls.get())
                assertEquals(expectedHash, extracted.toFile().sha256())
                assertTrue(extracted.fileName.toString().contains(expectedHash))
                assertFalse(
                    Files.list(cacheDir).use { files ->
                        files.anyMatch { it.fileName.toString().endsWith(".part") }
                    },
                )
            } finally {
                executor.shutdownNow()
            }
        } finally {
            cacheDir.toFile().deleteRecursively()
        }
    }

    @Test
    fun mismatchedBundledContentIsNeverPublished() {
        val cacheDir = Files.createTempDirectory("mmkv-native-cache-test")
        try {
            val bytes = "actual library".encodeToByteArray()
            val wrongHash = "different library".encodeToByteArray().sha256()

            assertFailsWith<IllegalStateException> {
                extractNativeLibrary(
                    cacheDir = cacheDir,
                    libraryName = "mmkvc",
                    extension = "dll",
                    expectedSha256 = wrongHash,
                ) {
                    bytes
                }
            }

            assertFalse(
                Files.exists(cacheDir.resolve("mmkvc-$wrongHash.dll")),
                "A library with a failed integrity check must not be published",
            )
        } finally {
            cacheDir.toFile().deleteRecursively()
        }
    }

    @Test
    fun corruptCachedFileIsReplacedUnderLock() {
        val cacheDir = Files.createTempDirectory("mmkv-native-cache-test")
        try {
            val bytes = "valid native library".encodeToByteArray()
            val expectedHash = bytes.sha256()
            val target = cacheDir.resolve("libmmkvc-$expectedHash.so")
            Files.writeString(target, "corrupt")

            val extracted = extractNativeLibrary(
                cacheDir = cacheDir,
                libraryName = "libmmkvc",
                extension = "so",
                expectedSha256 = expectedHash,
            ) {
                bytes
            }

            assertEquals(target, extracted)
            assertEquals(expectedHash, extracted.toFile().sha256())
        } finally {
            cacheDir.toFile().deleteRecursively()
        }
    }
}
