package com.ctrip.flight.mmkv

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class NativeResourceDirectoryTest {
    @Test
    fun linuxSelectsDirectoryByArchitecture() {
        assertEquals("linux-x86_64", nativeResourceDirectory(JvmTarget.LINUX, "amd64"))
        assertEquals("linux-x86_64", nativeResourceDirectory(JvmTarget.LINUX, "x86_64"))
        assertEquals("linux-aarch64", nativeResourceDirectory(JvmTarget.LINUX, "aarch64"))
        assertEquals("linux-aarch64", nativeResourceDirectory(JvmTarget.LINUX, "arm64"))
    }

    @Test
    fun linuxRejectsUnsupportedArchitecture() {
        val error = assertFailsWith<UnsupportedOperationException> {
            nativeResourceDirectory(JvmTarget.LINUX, "riscv64")
        }
        assertEquals(
            "Unsupported Linux architecture: riscv64 (supported: x86_64, aarch64)",
            error.message,
        )
    }

    @Test
    fun macosAndWindowsKeepLibraryAtResourceRoot() {
        assertEquals("", nativeResourceDirectory(JvmTarget.MACOS, "aarch64"))
        assertEquals("", nativeResourceDirectory(JvmTarget.WINDOWS, "amd64"))
    }
}
