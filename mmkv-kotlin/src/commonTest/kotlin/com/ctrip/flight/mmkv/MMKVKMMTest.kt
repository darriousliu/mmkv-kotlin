/*
 * Copyright (C) 2022 Ctrip.com.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.ctrip.flight.mmkv

import kotlin.random.Random
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * MMKV_Kotlin core unit test
 * @author yaqiao
 */

class MMKVKotlinTest {

    companion object {
        const val KEY_NOT_EXIST = "Key_Not_Exist"
    }

    lateinit var mmkv: MMKV_KMP
        private set

    fun setUp() {
        mmkv = mmkvWithID("unitTest", cryptKey = "UnitTestCryptKey")
    }

    fun testDown() {
        mmkv.clearAll()
    }

    fun testBoolean() {
        val result = mmkv.set("Boolean", true)
        assertEquals(true, result)
        val value0 = mmkv.getBoolean("Boolean")
        assertEquals(true, value0)
        val value1 = mmkv.getBoolean(KEY_NOT_EXIST)
        assertEquals(false, value1)
        val value2 = mmkv.getBoolean(KEY_NOT_EXIST, true)
        assertEquals(true, value2)
    }

    fun testInt() {
        val result = mmkv.set("Int", Int.MAX_VALUE)
        assertEquals(true, result)
        val value0 = mmkv.getInt("Int")
        assertEquals(Int.MAX_VALUE, value0)
        val value1 = mmkv.getInt(KEY_NOT_EXIST)
        assertEquals(0, value1)
        val value2 = mmkv.getInt(KEY_NOT_EXIST, -1)
        assertEquals(-1, value2)
    }

    fun testLong() {
        val result = mmkv.set("Long", Long.MAX_VALUE)
        assertEquals(true, result)
        val value0 = mmkv.getLong("Long")
        assertEquals(Long.MAX_VALUE, value0)
        val value1 = mmkv.getLong(KEY_NOT_EXIST)
        assertEquals(0, value1)
        val value2 = mmkv.getLong(KEY_NOT_EXIST, -1)
        assertEquals(-1, value2)
    }

    fun testFloat() {
        val result = mmkv.set("Float", Float.MAX_VALUE)
        assertEquals(true, result)
        val value0 = mmkv.getFloat("Float")
        assertEquals(Float.MAX_VALUE, value0)
        val value1 = mmkv.getFloat(KEY_NOT_EXIST)
        assertEquals(0f, value1)
        val value2 = mmkv.getFloat(KEY_NOT_EXIST, -1f)
        assertEquals(-1f, value2)
    }

    fun testDouble() {
        val result = mmkv.set("Double", Double.MAX_VALUE)
        assertEquals(true, result)
        val value0 = mmkv.getDouble("Double")
        assertEquals(Double.MAX_VALUE, value0)
        val value1 = mmkv.getDouble(KEY_NOT_EXIST)
        assertEquals(0.0, value1)
        val value2 = mmkv.getDouble(KEY_NOT_EXIST, -1.0)
        assertEquals(-1.0, value2)
    }

    fun testString() {
        val str = "Hello\u0000世界🌍"
        val result = mmkv.set("String", str)
        assertEquals(true, result)
        val value0 = mmkv.getString("String")
        assertEquals(str, value0)
        val value1 = mmkv.getString(KEY_NOT_EXIST)
        assertEquals("", value1)
        val emptyStr = "Empty"
        val value2 = mmkv.getString(KEY_NOT_EXIST, emptyStr)
        assertEquals(emptyStr, value2)

        assertEquals(true, mmkv.set("StringBytes", str.encodeToByteArray()))
        assertEquals(str, mmkv.getString("StringBytes"))
    }

    fun testByteArray() {
        val byteArray = byteArrayOf(1, 0, 0, 8, 6)
        val result = mmkv.set("ByteArray", byteArray)
        assertEquals(true, result)
        val value0 = mmkv.getByteArray("ByteArray")
        assertContentEquals(byteArray, value0)
        val value1 = mmkv.getByteArray(KEY_NOT_EXIST)
        assertContentEquals(null, value1)

        val empty = byteArrayOf()
        assertEquals(true, mmkv.set("ByteArray", empty))
        assertContentEquals(empty, mmkv.getByteArray("ByteArray", byteArray))
    }

    fun testUInt() {
        val result = mmkv.set("UInt", UInt.MAX_VALUE)
        assertEquals(true, result)
        val value0 = mmkv.getUInt("UInt")
        assertEquals(UInt.MAX_VALUE, value0)
        val value1 = mmkv.getUInt(KEY_NOT_EXIST)
        assertEquals(0U, value1)
        val value2 = mmkv.getUInt(KEY_NOT_EXIST, 99U)
        assertEquals(99U, value2)
    }

    fun testULong() {
        val result = mmkv.set("ULong", ULong.MAX_VALUE)
        assertEquals(true, result)
        val value0 = mmkv.getULong("ULong")
        assertEquals(ULong.MAX_VALUE, value0)
        val value1 = mmkv.getULong(KEY_NOT_EXIST)
        assertEquals(0UL, value1)
        val value2 = mmkv.getULong(KEY_NOT_EXIST, 999UL)
        assertEquals(999UL, value2)
    }

    fun testRemove() {
        val byteArray = byteArrayOf(2, 0, 0 ,8, 8, 8)
        with(mmkv) {
            var result = set("Boolean_1", true)
            result = result && set("Int_1", Int.MAX_VALUE)
            result = result && set("Long_1", Long.MAX_VALUE)
            result = result && set("Float_1", Float.MAX_VALUE)
            result = result && set("Double_1", Double.MAX_VALUE)
            result = result && set("String_1", "hello")
            result = result && set("UInt_1", UInt.MAX_VALUE)
            result = result && set("ULong_1", ULong.MAX_VALUE)
            result = result && set("ByteArray_1", byteArray)
            assertEquals(true, result)
        }

        val oldCount = mmkv.count
        mmkv.removeValueForKey("Boolean_1")
        mmkv.removeValuesForKeys(listOf("Int_1", "Long_1"))
        assertEquals(mmkv.count, oldCount - 3)

        val resultB = mmkv.getBoolean("Boolean_1", false)
        assertEquals(false, resultB)

        val resultI = mmkv.getInt("Int_1")
        assertEquals(0, resultI)

        val resultL = mmkv.getLong("Long_1")
        assertEquals(0L, resultL)

        val resultF = mmkv.getFloat("Float_1")
        assertEquals(Float.MAX_VALUE, resultF)

        val resultD = mmkv.getDouble("Double_1")
        assertEquals(Double.MAX_VALUE, resultD)

        val resultS = mmkv.getString("String_1")
        assertEquals("hello", resultS)

        val resultUI = mmkv.getUInt("UInt_1")
        assertEquals(UInt.MAX_VALUE, resultUI)

        val resultUL = mmkv.getULong("ULong_1")
        assertEquals(ULong.MAX_VALUE, resultUL)

        val resultBA = mmkv.getByteArray("ByteArray_1")
        assertContentEquals(byteArray, resultBA)
    }

    fun testStringSet() {
        val strSet0 = setOf("t", "r", "i", "p")
        val result = mmkv.set("StringSet", strSet0)
        assertEquals(true, result)

        val value0 = mmkv.getStringSet("StringSet")
        assertEquals(strSet0, value0)

        val value1 = mmkv.getStringSet(KEY_NOT_EXIST)
        assertEquals(null, value1)

        val value2 = mmkv.getStringSet(KEY_NOT_EXIST)
        assertEquals(null, value2)
    }

    fun testVersion() {
        assertEquals("v2.5.0", version())
    }

    fun testExpireDurationConstants() {
        assertEquals(0u, MMKVExpireDuration.NEVER)
        assertEquals(60u, MMKVExpireDuration.IN_MINUTE)
        assertEquals(3600u, MMKVExpireDuration.IN_HOUR)
        assertEquals(86400u, MMKVExpireDuration.IN_DAY)
        assertEquals(2592000u, MMKVExpireDuration.IN_MONTH)
        assertEquals(31536000u, MMKVExpireDuration.IN_YEAR)
    }

    fun testDefaultMMKVWithConfig() {
        assertFailsWith<IllegalArgumentException> {
            MMKVConfig(expectedCapacity = -1L)
        }

        val key = "default-config-${Random.nextInt(1, Int.MAX_VALUE)}"
        defaultMMKV(MMKVConfig()).withOpen {
            try {
                assertFalse(isReadOnly)
                assertEquals("mmkv.default", mmapID())
                assertTrue(set(key, "ok"))
                assertEquals("ok", getString(key))
            } finally {
                removeValueForKey(key)
            }
        }
    }

    fun testExpireTimeAndAutoKeyExpire() {
        val id = "expire-time-${Random.nextInt(1, Int.MAX_VALUE)}"
        mmkvWithID(id).withOpen {
            try {
                assertTrue(set("disabled", true))
                assertEquals(0u, getExpireTimeForKey("disabled"))
                assertEquals(0u, getExpireTimeForKey(KEY_NOT_EXIST))

                // Default parameter uses MMKVExpireDuration.NEVER (per-key expiration only).
                assertTrue(enableAutoKeyExpire())
                assertTrue(set("per-key-default", "v"))
                assertEquals(0u, getExpireTimeForKey("per-key-default"))

                assertTrue(enableAutoKeyExpire(MMKVExpireDuration.IN_MINUTE))
                assertEquals(0u, getExpireTimeForKey(KEY_NOT_EXIST))

                assertTrue(set("never", true, MMKVExpireDuration.NEVER))
                assertTrue(getBoolean("never"))
                assertEquals(0u, getExpireTimeForKey("never"))

                assertTrue(set("default", "hello"))
                val defaultExpire = getExpireTimeForKey("default")
                assertTrue(defaultExpire > MMKVExpireDuration.IN_MINUTE)
                assertTrue(defaultExpire < UInt.MAX_VALUE)
                assertEquals(defaultExpire, getExpireTimeForKey("default"))

                assertTrue(set("unsigned-max", 42, UInt.MAX_VALUE))
                assertEquals(42, getInt("unsigned-max"))
                assertEquals(UInt.MAX_VALUE, getExpireTimeForKey("unsigned-max"))

                // Verify every typed per-key expiration overload persists both value and expiry.
                assertTrue(set("str-exp", "Hello\u0000世界", MMKVExpireDuration.IN_HOUR))
                assertEquals("Hello\u0000世界", getString("str-exp"))
                assertTrue(getExpireTimeForKey("str-exp") > 0u)

                assertTrue(set("bool-exp", false, MMKVExpireDuration.IN_HOUR))
                assertFalse(getBoolean("bool-exp", true))
                assertTrue(getExpireTimeForKey("bool-exp") > 0u)

                assertTrue(set("int-exp", Int.MIN_VALUE, MMKVExpireDuration.IN_HOUR))
                assertEquals(Int.MIN_VALUE, getInt("int-exp"))
                assertTrue(getExpireTimeForKey("int-exp") > 0u)

                assertTrue(set("long-exp", Long.MIN_VALUE, MMKVExpireDuration.IN_HOUR))
                assertEquals(Long.MIN_VALUE, getLong("long-exp"))
                assertTrue(getExpireTimeForKey("long-exp") > 0u)

                assertTrue(set("float-exp", -3.14f, MMKVExpireDuration.IN_HOUR))
                assertEquals(-3.14f, getFloat("float-exp"))
                assertTrue(getExpireTimeForKey("float-exp") > 0u)

                assertTrue(set("double-exp", -2.71828, MMKVExpireDuration.IN_HOUR))
                assertEquals(-2.71828, getDouble("double-exp"))
                assertTrue(getExpireTimeForKey("double-exp") > 0u)

                val sampleBytes = byteArrayOf(1, 0, 2, 3)
                assertTrue(set("bytes-exp", sampleBytes, MMKVExpireDuration.IN_HOUR))
                assertContentEquals(sampleBytes, getByteArray("bytes-exp"))
                assertTrue(getExpireTimeForKey("bytes-exp") > 0u)

                assertTrue(set("uint-exp", UInt.MAX_VALUE, MMKVExpireDuration.IN_HOUR))
                assertEquals(UInt.MAX_VALUE, getUInt("uint-exp"))
                assertTrue(getExpireTimeForKey("uint-exp") > 0u)

                assertTrue(set("ulong-exp", ULong.MAX_VALUE, MMKVExpireDuration.IN_HOUR))
                assertEquals(ULong.MAX_VALUE, getULong("ulong-exp"))
                assertTrue(getExpireTimeForKey("ulong-exp") > 0u)

                assertTrue(set("set-exp", setOf("a", "b"), MMKVExpireDuration.IN_HOUR))
                assertEquals(setOf("a", "b"), getStringSet("set-exp"))
                assertTrue(getExpireTimeForKey("set-exp") > 0u)

                assertTrue(set("empty-set-exp", emptySet(), MMKVExpireDuration.IN_HOUR))
                assertEquals(emptySet(), getStringSet("empty-set-exp", setOf("fallback")))
                assertTrue(getExpireTimeForKey("empty-set-exp") > 0u)

                // Passing null removes the string-set entry even with an expiration duration.
                assertTrue(set("set-exp", null as Set<String>?, MMKVExpireDuration.IN_HOUR))
                assertNull(getStringSet("set-exp"))
                assertEquals(0u, getExpireTimeForKey("set-exp"))

                assertTrue(
                    allNonExpiredKeys().containsAll(
                        listOf("never", "default", "unsigned-max", "str-exp", "bytes-exp", "empty-set-exp"),
                    ),
                )
                assertEquals(allNonExpiredKeys().size.toLong(), countNonExpiredKeys())

                assertTrue(set("default", "hello", MMKVExpireDuration.NEVER))
                assertEquals(0u, getExpireTimeForKey("default"))

                removeValueForKey("unsigned-max")
                assertEquals(0u, getExpireTimeForKey("unsigned-max"))

                assertTrue(disableAutoKeyExpire())
                assertEquals(0u, getExpireTimeForKey("str-exp"))
            } finally {
                clearAll()
            }
        }
    }

    fun testConfigOptionsMatrix() {
        // 1. expectedCapacity & enableCompareBeforeSet (identical writes do not grow actualSize).
        val compareId = "config-compare-${Random.nextInt(1, Int.MAX_VALUE)}"
        mmkvWithID(
            compareId,
            MMKVConfig(
                expectedCapacity = 65536L,
                enableCompareBeforeSet = true,
                recover = MMKVRecoverStrategic.OnErrorRecover,
            ),
        ).withOpen {
            try {
                assertTrue(totalSize >= 65536L)
                assertTrue(set("same", "payload-value"))
                val sizeAfterFirstWrite = actualSize
                repeat(10) {
                    assertTrue(set("same", "payload-value"))
                }
                assertEquals(sizeAfterFirstWrite, actualSize)
                assertEquals("payload-value", getString("same"))
            } finally {
                clearAll()
            }
        }

        // 2. enableKeyExpire: true -> null (preserve) -> false (explicitly disable).
        val expireConfigId = "config-expire-toggle-${Random.nextInt(1, Int.MAX_VALUE)}"
        mmkvWithID(
            expireConfigId,
            MMKVConfig(
                enableKeyExpire = true,
                expiredInSeconds = MMKVExpireDuration.IN_HOUR,
                recover = MMKVRecoverStrategic.OnErrorDiscard,
            ),
        ).withOpen {
            assertTrue(set("k", "v"))
            assertTrue(getExpireTimeForKey("k") > 0u)
            sync()
        }
        mmkvWithID(expireConfigId, MMKVConfig(enableKeyExpire = null)).withOpen {
            assertTrue(getExpireTimeForKey("k") > 0u)
        }
        mmkvWithID(expireConfigId, MMKVConfig(enableKeyExpire = false)).withOpen {
            try {
                assertEquals(0u, getExpireTimeForKey("k"))
                assertEquals("v", getString("k"))
            } finally {
                clearAll()
            }
        }

        // 3. Empty cryptKey behaves identically to unencrypted across all platforms.
        val emptyCryptId = "config-empty-crypt-${Random.nextInt(1, Int.MAX_VALUE)}"
        mmkvWithID(emptyCryptId, MMKVConfig(cryptKey = "")).withOpen {
            assertTrue(set("plain", "visible"))
            sync()
        }
        mmkvWithID(emptyCryptId).withOpen {
            try {
                assertEquals("visible", getString("plain"))
            } finally {
                clearAll()
            }
        }

        // 4. Multi-process store reopened with readOnly = true.
        val mpReadOnlyId = "config-mp-ro-${Random.nextInt(1, Int.MAX_VALUE)}"
        mmkvWithID(mpReadOnlyId, MMKVConfig(mode = MMKVMode.MULTI_PROCESS)).withOpen {
            assertFalse(isReadOnly)
            assertTrue(set("shared", "initial"))
            sync()
        }
        mmkvWithID(mpReadOnlyId, MMKVConfig(mode = MMKVMode.MULTI_PROCESS, readOnly = true)).withOpen {
            assertTrue(isReadOnly)
            assertEquals("initial", getString("shared"))
            assertFalse(set("shared", "blocked"))
            assertEquals("initial", getString("shared"))
        }
        mmkvWithID(mpReadOnlyId, MMKVConfig(mode = MMKVMode.MULTI_PROCESS)).withOpen {
            clearAll()
        }
    }

    fun testConfigAndRotateIVOnFirstWrite() {
        val id = "config-rotate-${Random.nextInt(1, Int.MAX_VALUE)}"
        val config = MMKVConfig(
            cryptKey = "0123456789abcdef0123456789abcdef",
            aes256 = true,
            expectedCapacity = 4096L,
            enableKeyExpire = true,
            expiredInSeconds = MMKVExpireDuration.IN_HOUR,
            itemSizeLimit = 256u,
            rotateIVOnFirstWrite = true,
        )

        mmkvWithID(id, config).withOpen {
            assertFalse(isReadOnly)
            assertTrue(set("initial", "first-value"))
            assertFalse(set("too-large", "x".repeat(512)))
            assertFalse(containsKey("too-large"))
            assertTrue(getExpireTimeForKey("initial") > 0u)
            sync()
        }

        // Reopen with rotateIVOnFirstWrite: the first write triggers a full writeback with a fresh IV.
        mmkvWithID(id, config).withOpen {
            assertEquals("first-value", getString("initial"))
            assertTrue(set("after-reopen", "second-value"))
            sync()
        }

        mmkvWithID(id, config).withOpen {
            try {
                assertEquals("first-value", getString("initial"))
                assertEquals("second-value", getString("after-reopen"))
            } finally {
                clearAll()
            }
        }
    }

    fun testReadOnlyStoreRefusesWrites() {
        val id = "readonly-${Random.nextInt(1, Int.MAX_VALUE)}"
        mmkvWithID(id, MMKVConfig(enableKeyExpire = true, expiredInSeconds = MMKVExpireDuration.IN_HOUR)).withOpen {
            assertFalse(isReadOnly)
            assertTrue(set("persisted", "original"))
            assertTrue(set("setKey", setOf("a", "b")))
            sync()
        }

        mmkvWithID(id, MMKVConfig(mode = MMKVMode.READ_ONLY)).withOpen {
            assertTrue(isReadOnly)
            assertEquals("original", getString("persisted"))
            val originalExpire = getExpireTimeForKey("persisted")
            assertTrue(originalExpire > 0u)

            assertFalse(set("persisted", "mutated"))
            assertFalse(set("persisted", "mutated", MMKVExpireDuration.IN_MINUTE))
            assertFalse(set("newBool", true, MMKVExpireDuration.IN_MINUTE))
            assertFalse(set("newInt", 123))
            assertFalse(set("newInt", 123, MMKVExpireDuration.IN_MINUTE))
            assertFalse(set("newLong", 123L, MMKVExpireDuration.IN_MINUTE))
            assertFalse(set("newFloat", 1.5f, MMKVExpireDuration.IN_MINUTE))
            assertFalse(set("newDouble", 2.5, MMKVExpireDuration.IN_MINUTE))
            assertFalse(set("newBytes", byteArrayOf(1), MMKVExpireDuration.IN_MINUTE))
            assertFalse(set("newUInt", 1u, MMKVExpireDuration.IN_MINUTE))
            assertFalse(set("newULong", 1uL, MMKVExpireDuration.IN_MINUTE))
            assertFalse(set("setKey", null as Set<String>?))
            assertFalse(set("setKey", null as Set<String>?, MMKVExpireDuration.IN_MINUTE))
            assertFalse(set("setKey", setOf("x"), MMKVExpireDuration.IN_MINUTE))

            assertEquals("original", getString("persisted"))
            assertEquals(originalExpire, getExpireTimeForKey("persisted"))
            assertEquals(setOf("a", "b"), getStringSet("setKey"))
            assertFalse(containsKey("newInt"))
        }

        mmkvWithID(id, MMKVConfig(readOnly = true)).withOpen {
            assertTrue(isReadOnly)
            assertEquals("original", getString("persisted"))
            assertFalse(set("newKey", "blocked"))
        }
    }

    fun testCrcSuffixCollisionRejected() {
        val id = "crc-collision-${Random.nextInt(1, Int.MAX_VALUE)}"
        mmkvWithID(id).withOpen {
            assertTrue(set("safe", "value"))
            sync()
        }

        assertFails {
            mmkvWithID("$id.crc").close()
        }

        mmkvWithID(id).withOpen {
            try {
                assertEquals("value", getString("safe"))
            } finally {
                clearAll()
            }
        }
    }
}