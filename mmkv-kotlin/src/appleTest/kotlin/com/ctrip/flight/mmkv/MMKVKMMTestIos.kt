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

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.*
import platform.darwin.NSObject
import kotlin.experimental.ExperimentalNativeApi
import kotlin.test.*

/**
 * iOS unit test
 * @author yaqiao
 */

class MMKVKotlinTestIos {

    private lateinit var mmkvTest: MMKVKotlinTest

    @BeforeTest
    @OptIn(ExperimentalForeignApi::class)
    fun setUp() {
        initialize("${NSTemporaryDirectory()}/mmkv-kotlin-tests")
        mmkvTest = MMKVKotlinTest().apply {
            setUp()
        }
    }

    @AfterTest
    fun setDown() {
        mmkvTest.testDown()
    }

    @Test
    fun testCommon() = with(mmkvTest) {
        testBoolean()
        testInt()
        testLong()
        testFloat()
        testDouble()
        testString()
        testByteArray()
        testUInt()
        testULong()
        testStringSet()
        testRemove()
        testVersion()
        testExpireDurationConstants()
        testDefaultMMKVWithConfig()
        testExpireTimeAndAutoKeyExpire()
        testConfigOptionsMatrix()
        testConfigAndRotateIVOnFirstWrite()
        testReadOnlyStoreRefusesWrites()
        testCrcSuffixCollisionRejected()
    }

    @Test
    fun testNSDate() {
        val mmkvImpl = mmkvTest.mmkv as? MMKVImpl ?: throw IllegalStateException("MMKV type has some problems")
        val date = NSDate()
        val result = mmkvImpl.set("NSDate", date)
        assertEquals(result, true)

        val value0 = mmkvImpl.getNSDate("NSDate")
        assertEquals(value0?.timeIntervalSince1970, date.timeIntervalSince1970)

        val value1 = mmkvImpl.getNSDate(MMKVKotlinTest.KEY_NOT_EXIST)
        assertEquals(value1, null)
    }

    @Test
    @Suppress("UNCHECKED_CAST")
    @OptIn(BetaInteropApi::class)
    fun testNSObject() {
        val mmkvImpl = mmkvTest.mmkv as? MMKVImpl ?: throw IllegalStateException("MMKV type has some problems")
        val list = listOf("Aa", "Bb", "Cc")
        
        val result = mmkvImpl.set("NSObject", list as? NSArray)
        assertEquals(result, true)

        val value0 = mmkvImpl.getObject("NSObject", NSArray.`class`()!!)
        assertEquals(value0 as? List<String>, list)

        val value1 = mmkvImpl.getObject(MMKVKotlinTest.KEY_NOT_EXIST, NSArray.`class`()!!)
        assertEquals(value1, null)

        // MMKV 2.5.0 rejects decoding an object incompatible with the requested Objective-C class.
        val mismatched = mmkvImpl.getObject("NSObject", NSString.`class`()!!)
        assertNull(mismatched)
    }

    @Test
    @Suppress("UNCHECKED_CAST")
    @OptIn(BetaInteropApi::class, ExperimentalForeignApi::class)
    fun testAppleExtensionsWithExpirationAndReadOnly() {
        val id = "apple-ext-exp-${NSUUID.UUID().UUIDString}"
        val date = NSDate()
        val list = listOf("One", "Two")

        mmkvWithID(
            id,
            MMKVConfig(enableKeyExpire = true, expiredInSeconds = MMKVExpireDuration.NEVER),
        ).withOpen {
            val impl = this as MMKVImpl
            assertTrue(impl.set("expDate", date, MMKVExpireDuration.IN_HOUR))
            assertEquals(date.timeIntervalSince1970, impl.getNSDate("expDate")?.timeIntervalSince1970)
            assertTrue(impl.getExpireTimeForKey("expDate") > 0u)

            assertTrue(impl.set("expObj", list as? NSArray, MMKVExpireDuration.IN_HOUR))
            assertEquals(list, impl.getObject("expObj", NSArray.`class`()!!) as? List<String>)
            assertTrue(impl.getExpireTimeForKey("expObj") > 0u)

            assertTrue(impl.set("removableObj", list as? NSArray, MMKVExpireDuration.IN_HOUR))
            assertTrue(impl.set("removableObj", null as NSObject?, MMKVExpireDuration.IN_HOUR))
            assertNull(impl.getObject("removableObj", NSArray.`class`()!!))
            assertEquals(0u, impl.getExpireTimeForKey("removableObj"))
            sync()
        }

        // Verify legacy mmkvWithID preserves READ_ONLY even when cryptKey is passed via custom config/overload.
        mmkvWithID(id, MMKVConfig(mode = MMKVMode.READ_ONLY)).withOpen {
            val impl = this as MMKVImpl
            assertTrue(impl.isReadOnly)
            assertFalse(impl.set("expObj", null as NSObject?))
            assertFalse(impl.set("expObj", null as NSObject?, MMKVExpireDuration.IN_MINUTE))
            assertFalse(impl.set("expDate", NSDate(), MMKVExpireDuration.IN_MINUTE))
            assertEquals(list, impl.getObject("expObj", NSArray.`class`()!!) as? List<String>)
        }

        // Verify legacy mmkvWithID(mmapId, mode, cryptKey, rootPath) preserves mode alongside cryptKey and rootPath.
        val customRoot = "${NSTemporaryDirectory()}/mmkv-kotlin-custom-${NSUUID.UUID().UUIDString}"
        val secretId = "apple-mode-crypt-${NSUUID.UUID().UUIDString}"
        mmkvWithID(secretId, mode = MMKVMode.SINGLE_PROCESS, cryptKey = "apple-secret", rootPath = customRoot).withOpen {
            assertTrue(set("k", "v"))
            sync()
        }
        mmkvWithID(secretId, mode = MMKVMode.READ_ONLY, cryptKey = "apple-secret", rootPath = customRoot).withOpen {
            assertTrue(isReadOnly)
            assertEquals("v", getString("k"))
            assertFalse(set("k", "mutated"))
        }
    }

    @Test
    fun testExpiredKeysFilteredAndTimestampPreserved() {
        val id = "apple-expire-filter-${NSUUID.UUID().UUIDString}"
        mmkvWithID(
            id,
            MMKVConfig(enableKeyExpire = true, expiredInSeconds = MMKVExpireDuration.NEVER),
        ).withOpen {
            try {
                assertTrue(set("short", "ephemeral", 1u))
                assertTrue(set("shortRead", "ephemeral-read", 1u))
                assertTrue(set("keep", "permanent", MMKVExpireDuration.NEVER))
                val recordedExpire = getExpireTimeForKey("short")
                val recordedReadExpire = getExpireTimeForKey("shortRead")
                assertTrue(recordedExpire > 0u)
                assertTrue(recordedReadExpire > 0u)

                NSThread.sleepForTimeInterval(2.1)

                // getExpireTimeForKey inspects the stored timestamp without removing an expired entry.
                assertEquals(recordedExpire, getExpireTimeForKey("short"))
                assertEquals(recordedExpire, getExpireTimeForKey("short"))

                // Reading an expired entry returns the default value and lazily removes it.
                assertEquals(recordedReadExpire, getExpireTimeForKey("shortRead"))
                assertEquals("", getString("shortRead"))
                assertEquals(0u, getExpireTimeForKey("shortRead"))

                // Filtering expired keys removes remaining expired entries and updates counts/lists.
                assertEquals(listOf("keep"), allNonExpiredKeys())
                assertEquals(1L, countNonExpiredKeys())
                assertEquals(0u, getExpireTimeForKey("short"))
            } finally {
                clearAll()
            }
        }
    }

    @Test
    @OptIn(ExperimentalNativeApi::class)
    fun emptyNsDataToByteArray() {
        @Suppress("CAST_NEVER_SUCCEEDS")
        val data = ("" as NSString).dataUsingEncoding(NSUTF8StringEncoding) as NSData
        val bytes = data.toByteArray()
        assert(bytes.isEmpty())
    }
}