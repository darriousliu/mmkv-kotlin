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

import android.content.Context
import android.content.Intent
import android.os.Parcelable
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import androidx.test.filters.SmallTest
import androidx.test.internal.runner.junit4.AndroidJUnit4ClassRunner
import androidx.test.platform.app.InstrumentationRegistry
import com.tencent.mmkv.MMKV
import kotlinx.parcelize.Parcelize
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Android unit test
 * @author yaqiao
 */

@RunWith(AndroidJUnit4ClassRunner::class)
@SmallTest
class MMKVKotlinTestAndroid {

    private lateinit var mmkvTest: MMKVKotlinTest

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        initialize(context)
        mmkvTest = MMKVKotlinTest().apply {
            setUp()
            testDown()
        }
    }

    @After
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
        testStringSet()
        testULong()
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
    fun firstWriteAfterReopeningStoreWithExpiration() {
        val id = "reopen-with-expiration"
        try {
            mmkvWithID(id).withOpen {
                assertTrue(enableAutoKeyExpire(MMKVExpireDuration.NEVER))
                assertTrue(set("existing", "persisted"))
                sync()
            }
            mmkvWithID(id).withOpen {
                assertTrue(set("new", "ABCD"))
                assertEquals("ABCD", getString("new"))
                assertEquals("persisted", getString("existing"))
            }
        } finally {
            MMKV.removeStorage(id)
        }
    }

    @Test
    fun testExpiredKeysFilteredAndTimestampPreserved() {
        val id = "android-expire-filter"
        try {
            mmkvWithID(
                id,
                MMKVConfig(enableKeyExpire = true, expiredInSeconds = MMKVExpireDuration.NEVER),
            ).withOpen {
                assertTrue(set("short", "ephemeral", 1u))
                assertTrue(set("shortRead", "ephemeral-read", 1u))
                assertTrue(set("keep", "permanent", MMKVExpireDuration.NEVER))
                val recordedExpire = getExpireTimeForKey("short")
                val recordedReadExpire = getExpireTimeForKey("shortRead")
                assertTrue(recordedExpire > 0u)
                assertTrue(recordedReadExpire > 0u)

                SystemClock.sleep(2100)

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
            }
        } finally {
            MMKV.removeStorage(id)
        }
    }

    @Parcelize
    private data class TestParcelable(
        val id: Int,
        val name: String,
        val height: Float
    ) : Parcelable

    @Test
    fun testParcelable() = with(mmkvTest) {
        val androidMMKV = mmkv as? MMKVImpl ?: throw IllegalStateException("MMKV type has some problems")
        val testParcelable0 = TestParcelable(
            id = 1,
            name = "Tom",
            height = 176.5f,
        )

        val result = androidMMKV.set("Parcelable", testParcelable0)
        assertEquals(true, result)

        val value0 = androidMMKV.getParcelable("Parcelable", null, TestParcelable::class)
        assertEquals(testParcelable0, value0)

        val value1 = androidMMKV.getParcelable(MMKVKotlinTest.KEY_NOT_EXIST, null, TestParcelable::class)
        assertEquals(null, value1)

        val testParcelable1 = TestParcelable(
            id = 2,
            name = "Jerry",
            height = 180.0f,
        )
        val value2 = androidMMKV.getParcelable(MMKVKotlinTest.KEY_NOT_EXIST, testParcelable1, TestParcelable::class)
        assertEquals(testParcelable1, value2)
    }

    @Test
    fun testParcelableWithExpirationAndReadOnly() {
        val id = "android-parcelable-exp"
        val item = TestParcelable(id = 7, name = "Alice", height = 168.5f)
        try {
            mmkvWithID(
                id,
                MMKVConfig(enableKeyExpire = true, expiredInSeconds = MMKVExpireDuration.NEVER),
            ).withOpen {
                val impl = this as MMKVImpl
                assertTrue(impl.set("p", item, MMKVExpireDuration.IN_HOUR))
                assertEquals(item, impl.getParcelable("p", null, TestParcelable::class))
                assertTrue(impl.getExpireTimeForKey("p") > 0u)

                assertTrue(impl.set("removable", item, MMKVExpireDuration.IN_HOUR))
                assertTrue(impl.set("removable", null as Parcelable?, MMKVExpireDuration.IN_HOUR))
                assertNull(impl.getParcelable("removable", null, TestParcelable::class))
                assertEquals(0u, impl.getExpireTimeForKey("removable"))
                sync()
            }

            mmkvWithID(id, MMKVConfig(mode = MMKVMode.READ_ONLY)).withOpen {
                val impl = this as MMKVImpl
                assertTrue(impl.isReadOnly)
                assertFalse(impl.set("p", null as Parcelable?))
                assertFalse(impl.set("p", null as Parcelable?, MMKVExpireDuration.IN_MINUTE))
                assertFalse(impl.set("p", item, MMKVExpireDuration.IN_MINUTE))
                assertEquals(item, impl.getParcelable("p", null, TestParcelable::class))
            }
        } finally {
            MMKV.removeStorage(id)
        }
    }

    @Test
    fun testConfigCustomRootPath() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val customDir = File(context.cacheDir, "mmkv-config-custom-${System.nanoTime()}")
        val id = "android-custom-root"
        val config = MMKVConfig(
            cryptKey = "android-secret",
            rootPath = customDir.absolutePath,
            rotateIVOnFirstWrite = true,
        )
        try {
            mmkvWithID(id, config).withOpen {
                assertTrue(set("k", "v1"))
                sync()
            }
            mmkvWithID(id, config).withOpen {
                assertEquals("v1", getString("k"))
                assertTrue(set("k2", "v2"))
                sync()
            }
            mmkvWithID(id, config).withOpen {
                assertEquals("v1", getString("k"))
                assertEquals("v2", getString("k2"))
            }
        } finally {
            MMKV.removeStorage(id, customDir.absolutePath)
            customDir.deleteRecursively()
        }
    }

    // @Test
    fun testIPCUpdateInt() {
        val mmkv = mmkvWithID(MMKVTestService.SharedMMKVID, MMKVMode.MULTI_PROCESS)
        mmkv[MMKVTestService.SharedMMKVKey] = 1024
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val intent = Intent(context, MMKVTestService::class.java)
        intent.putExtra(MMKVTestService.CMD_Key, MMKVTestService.CMD_Update)
        context.startService(intent)

        SystemClock.sleep(1000 * 3)
        val intValue = mmkv.getInt(MMKVTestService.SharedMMKVKey)
        assertEquals(1024 + 1, intValue)
    }

    // @Test
    fun testIPCLock() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val intent = Intent(context, MMKVTestService::class.java)
        intent.putExtra(MMKVTestService.CMD_Key, MMKVTestService.CMD_Lock)
        context.startService(intent)

        SystemClock.sleep(1000 * 3)
        val mmkv = mmkvWithID(MMKVTestService.SharedMMKVID, MMKVMode.MULTI_PROCESS) as? MMKVImpl ?: throw IllegalStateException("MMKV type has some problems")
        val result0 = mmkv.tryLock()
        assertEquals(false, result0)

        intent.putExtra(MMKVTestService.CMD_Key, MMKVTestService.CMD_Kill)
        context.startService(intent)
        SystemClock.sleep(1000 * 3)
        val result1 = mmkv.tryLock()
        assertEquals(true, result1)
    }
}
