package com.ctrip.flight.mmkv

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.File
import java.lang.foreign.MemorySegment
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MMKVImplTest {
    val tempFolder = JvmTestEnvironment.workDir

    private lateinit var mmkvRootDir: File
    private lateinit var mmkv: MMKV_KMP

    @BeforeTest
    fun setup() {
        mmkvRootDir = JvmTestEnvironment.rootDir
        initialize(mmkvRootDir.absolutePath)
        mmkv = defaultMMKV()
    }

    @AfterTest
    fun tearDown() {
        mmkv.clearAll()
        mmkv.clearMemoryCache()
        mmkv.close()
    }

    // 字符串值测试
    @Test
    fun testStringOperations() {
        // 设置和获取字符串
        val key = "stringKey"
        val value = "Hello MMKV"

        assertTrue(mmkv.set(key, value))
        assertEquals(value, mmkv.getString(key, ""))

        // 默认值测试
        assertEquals("default", mmkv.getString("nonExistentKey", "default"))

        // 更新值
        val newValue = "Updated MMKV String"
        assertTrue(mmkv.set(key, newValue))
        assertEquals(newValue, mmkv.getString(key, ""))

        // 移除值
        mmkv.removeValueForKey(key)
        assertEquals("", mmkv.getString(key, ""))
    }

    // 布尔值测试
    @Test
    fun testBooleanOperations() {
        val key = "boolKey"

        assertTrue(mmkv.set(key, true))
        assertTrue(mmkv.getBoolean(key, false))

        assertTrue(mmkv.set(key, false))
        assertFalse(mmkv.getBoolean(key, true))

        // 默认值测试
        assertTrue(mmkv.getBoolean("nonExistentKey", true))
    }

    // 整数值测试
    @Test
    fun testIntOperations() {
        val key = "intKey"
        val value = 42

        assertTrue(mmkv.set(key, value))
        assertEquals(value, mmkv.getInt(key, 0))

        // 边界值测试
        assertTrue(mmkv.set(key, Int.MAX_VALUE))
        assertEquals(Int.MAX_VALUE, mmkv.getInt(key, 0))

        assertTrue(mmkv.set(key, Int.MIN_VALUE))
        assertEquals(Int.MIN_VALUE, mmkv.getInt(key, 0))
    }

    // 长整型测试
    @Test
    fun testLongOperations() {
        val key = "longKey"
        val value = 1234567890L

        assertTrue(mmkv.set(key, value))
        assertEquals(value, mmkv.getLong(key, 0))

        // 边界值测试
        assertTrue(mmkv.set(key, Long.MAX_VALUE))
        assertEquals(Long.MAX_VALUE, mmkv.getLong(key, 0))

        assertTrue(mmkv.set(key, Long.MIN_VALUE))
        assertEquals(Long.MIN_VALUE, mmkv.getLong(key, 0))
    }

    // 浮点数测试
    @Test
    fun testFloatOperations() {
        val key = "floatKey"
        val value = 3.14159f

        assertTrue(mmkv.set(key, value))
        assertEquals(value, mmkv.getFloat(key, 0f))

        // 特殊值测试
        assertTrue(mmkv.set(key, Float.MAX_VALUE))
        assertEquals(Float.MAX_VALUE, mmkv.getFloat(key, 0f))

        assertTrue(mmkv.set(key, Float.MIN_VALUE))
        assertEquals(Float.MIN_VALUE, mmkv.getFloat(key, 0f))
    }

    // 双精度浮点数测试
    @Test
    fun testDoubleOperations() {
        val key = "doubleKey"
        val value = 2.718281828459045

        assertTrue(mmkv.set(key, value))
        assertEquals(value, mmkv.getDouble(key, 0.0))

        // 特殊值测试
        assertTrue(mmkv.set(key, Double.MAX_VALUE))
        assertEquals(Double.MAX_VALUE, mmkv.getDouble(key, 0.0))

        assertTrue(mmkv.set(key, Double.MIN_VALUE))
        assertEquals(Double.MIN_VALUE, mmkv.getDouble(key, 0.0))
    }

    // 字节数组测试
    @Test
    fun testByteArrayOperations() {
        val key = "byteArrayKey"
        val value = byteArrayOf(-1, 2, -3, 4, -5)

        assertTrue(mmkv.set(key, value))
        assertContentEquals(value, mmkv.getByteArray(key, null))

        // 空数组测试
        val emptyArray = byteArrayOf()
        assertTrue(mmkv.set(key, emptyArray))
        assertContentEquals(emptyArray, mmkv.getByteArray(key, null))

        // 默认值测试
        val defaultArray = byteArrayOf(9, 8, 7)
        assertContentEquals(defaultArray, mmkv.getByteArray("nonExistentKey", defaultArray))
    }

    // 无符号整型测试
    @Test
    fun testUIntOperations() {
        val key = "uintKey"
        val value = 42u

        assertTrue(mmkv.set(key, value))
        assertEquals(value, mmkv.getUInt(key, 0u))

        // 边界值测试
        assertTrue(mmkv.set(key, UInt.MAX_VALUE))
        assertEquals(UInt.MAX_VALUE, mmkv.getUInt(key, 0u))

        assertTrue(mmkv.set(key, UInt.MIN_VALUE))
        assertEquals(UInt.MIN_VALUE, mmkv.getUInt(key, 0u))
    }

    // 无符号长整型测试
    @Test
    fun testULongOperations() {
        val key = "ulongKey"
        val value = 1234567890uL

        assertTrue(mmkv.set(key, value))
        assertEquals(value, mmkv.getULong(key, 0uL))

        // 边界值测试
        assertTrue(mmkv.set(key, ULong.MAX_VALUE))
        assertEquals(ULong.MAX_VALUE, mmkv.getULong(key, 0uL))

        assertTrue(mmkv.set(key, ULong.MIN_VALUE))
        assertEquals(ULong.MIN_VALUE, mmkv.getULong(key, 0uL))
    }

    // 字符串集合测试
    @Test
    fun testStringSetOperations() {
        val key = "stringSetKey"
        val value = setOf("one", "two", "three", "one")

        assertTrue(mmkv.set(key, value))
        assertEquals(value, mmkv.getStringSet(key, null))

        // 空集合测试
        val emptySet = emptySet<String>()
        assertTrue(mmkv.set(key, emptySet))
        assertEquals(emptySet, mmkv.getStringSet(key, null))

        // 默认值测试
        val defaultSet = setOf("default")
        assertEquals(defaultSet, mmkv.getStringSet("nonExistentKey", defaultSet))

        // null值测试
        assertTrue(mmkv.set(key, null as Set<String>?))
        assertNull(mmkv.getStringSet(key, null))
    }

    // 移除多个键测试
    @Test
    fun testRemoveValuesForKeys() {
        // 设置多个键值对
        mmkv["key1"] = "value1"
        mmkv["key2"] = 2
        mmkv["key3"] = true

        // 验证设置成功
        assertEquals("value1", mmkv.getString("key1", ""))
        assertEquals(2, mmkv.getInt("key2", 0))
        assertTrue(mmkv.getBoolean("key3", false))

        // 批量移除
        mmkv.removeValuesForKeys(listOf("key1", "key3"))

        // 验证被移除的键
        assertEquals("", mmkv.getString("key1", ""))
        assertTrue(!mmkv.containsKey("key1"))
        assertEquals(2, mmkv.getInt("key2", 0)) // 未移除
        assertFalse(mmkv.getBoolean("key3", false))
        assertTrue(!mmkv.containsKey("key3"))
    }

    // 获取所有键测试
    @Test
    fun testAllKeys() {
        // 清除所有可能存在的键
        mmkv.clearAll()

        // 设置多个键值对
        mmkv["key1"] = "value1"
        mmkv["key2"] = 2
        mmkv["key3"] = true

        // 获取所有键并验证
        val keys = mmkv.allKeys()
        assertEquals(3, keys.size)
        assertTrue(keys.containsAll(listOf("key1", "key2", "key3")))

        // 移除一个键后再验证
        mmkv.removeValueForKey("key2")
        val updatedKeys = mmkv.allKeys()
        assertEquals(2, updatedKeys.size)
        assertTrue(updatedKeys.containsAll(listOf("key1", "key3")))
        assertFalse(updatedKeys.contains("key2"))
    }

    // 键存在性测试
    @Test
    fun testContainsKey() {
        val key = "testKey"

        // 初始状态下键不存在
        assertFalse(mmkv.containsKey(key))

        // 设置值后键存在
        mmkv[key] = "value"
        assertTrue(mmkv.containsKey(key))

        // 移除后键不存在
        mmkv.removeValueForKey(key)
        assertFalse(mmkv.containsKey(key))
    }

    // 存储大小测试
    @Test
    fun testStorageSize() {
        // 清空存储
        mmkv.clearAll()

        // 初始状态
        assertEquals(0, mmkv.count)

        // 添加数据
        mmkv["key1"] = "value1"
        assertEquals(1, mmkv.count)

        mmkv["key2"] = "value2"
        assertEquals(2, mmkv.count)

        // 验证总大小和实际大小非零
        assertTrue(mmkv.totalSize > 0)
        assertTrue(mmkv.actualSize > 0)

        // 移除数据
        mmkv.removeValueForKey("key1")
        assertEquals(1, mmkv.count)

        // 清空所有
        mmkv.clearAll()
        assertEquals(0, mmkv.count)
    }

    // 清理内存缓存测试
    @Test
    fun testClearMemoryCache() {
        // 设置一些值
        mmkv["cacheKey1"] = "value1"
        mmkv["cacheKey2"] = 42

        // 清理内存缓存
        mmkv.clearMemoryCache()

        // 验证值仍然可以读取（从磁盘读取）
        assertEquals("value1", mmkv.getString("cacheKey1", ""))
        assertEquals(42, mmkv.getInt("cacheKey2", 0))
    }

    // 加密测试
    @Test
    fun testEncryption() {
        val encryptedId = "encryptedMMKV"
        val cryptKey = "my-secret-key"
        mmkvWithID(encryptedId, cryptKey = cryptKey).withOpen {
            assertTrue(set("key", "first"))
            assertTrue(set("key", "updated"))
            sync()
        }

        mmkvWithID(encryptedId, cryptKey = cryptKey).withOpen {
            assertEquals("updated", getString("key"))
            // checkReSetCryptKey changes the active key without re-encrypting stored data.
            clearAll()
            checkReSetCryptKey(null)
            assertTrue(set("key", "plain"))
            sync()
        }
        mmkvWithID(encryptedId).withOpen {
            assertEquals("plain", getString("key"))
        }
    }

    @Test
    fun testBackupToAliasOfSourceDirectoryPreservesData() {
        val id = "backup-alias"
        mmkvWithID(id).withOpen {
            assertTrue(set("key", "persisted"))
            sync()
        }

        assertTrue(backupOneToDirectory(id, mmkvRootDir.resolve(".").absolutePath, null))

        mmkvWithID(id).withOpen {
            assertEquals("persisted", getString("key"))
        }
    }

    @Test
    fun testCloseIsIdempotentAndRejectsFurtherUse() {
        val closeTest = mmkvWithID("close-${System.nanoTime()}")
        closeTest["key"] = "value"

        closeTest.close()
        closeTest.close()

        assertFailsWith<IllegalStateException> {
            closeTest.containsKey("key")
        }
    }

    @Test
    fun testAliasesShareNativeHandleUntilLastLeaseCloses() {
        val id = "alias-${System.nanoTime()}"
        val first = mmkvWithID(id)
        val second = mmkvWithID(id)
        try {
            first["key"] = "value"
            first.close()

            assertFailsWith<IllegalStateException> {
                first.getString("key")
            }
            assertEquals("value", second.getString("key"))
        } finally {
            first.close()
            second.close()
        }
    }

    @Test
    fun testConcurrentFactoryAndLastCloseAreLinearized() {
        val id = "factory-close-${System.nanoTime()}"
        val executor = Executors.newFixedThreadPool(2)
        try {
            repeat(250) { generation ->
                val current = mmkvWithID(id)
                current["generation"] = generation
                val start = CountDownLatch(1)
                val closeFuture = executor.submit {
                    start.await()
                    current.close()
                }
                val createFuture = executor.submit<MMKV_KMP> {
                    start.await()
                    mmkvWithID(id)
                }

                start.countDown()
                closeFuture.get(30, TimeUnit.SECONDS)
                val replacement = createFuture.get(30, TimeUnit.SECONDS)
                try {
                    replacement["verified"] = generation
                    assertEquals(generation, replacement.getInt("verified"))
                } finally {
                    replacement.close()
                }
            }
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun testInitializeIsIdempotentButRejectsRootReplacement() {
        initialize(mmkvRootDir.absolutePath)

        val error = assertFailsWith<IllegalStateException> {
            initialize(tempFolder.resolve("different-root").absolutePath)
        }
        assertTrue(error.message.orEmpty().contains("already initialized"))
    }

    @Test
    fun testVersionUsesBorrowedNativeString() {
        repeat(10) {
            assertEquals("v2.5.0", version())
        }
    }

    @Test
    fun testNativeExceptionsIncludeOperationAndCause() {
        val error = assertFailsWith<IllegalStateException> {
            NativeMMKV.getInt(MemorySegment.NULL, "key", 0)
        }

        assertTrue(error.message.orEmpty().contains("getInt"))
        assertTrue(error.message.orEmpty().contains("handle is null"))
    }

    // MMKV ID测试
    @Test
    fun testMMAPID() {
        val customId = "customMMKV"
        val customMMKV = mmkvWithID(customId)

        try {
            // 验证MMKV ID
            assertEquals(customId, customMMKV.mmapID())
        } finally {
            customMMKV.close()
        }
    }

    // 同步操作测试
    @Test
    fun testSync() {
        // 设置一些数据
        mmkv["syncKey"] = "syncValue"

        // 执行同步
        mmkv.sync()

        // 验证数据仍然可用
        assertEquals("syncValue", mmkv.getString("syncKey", ""))
    }

    // 异步操作测试
    @Test
    fun testAsync() {
        // 设置一些数据
        mmkv["asyncKey"] = "asyncValue"

        // 执行异步操作
        mmkv.async()

        // 延迟一小段时间确保异步操作完成
        Thread.sleep(100)

        // 验证数据仍然可用
        assertEquals("asyncValue", mmkv.getString("asyncKey", ""))
    }

    // 整理空间测试
    @Test
    fun testTrim() {
        // 添加然后删除一些数据以创建碎片
        for (i in 1..100) {
            mmkv["trimKey$i"] = "value$i"
        }

        for (i in 1..50) {
            mmkv.removeValueForKey("trimKey$i")
        }

        // 记录整理前大小
        val sizeBefore = mmkv.actualSize

        // 执行整理
        mmkv.trim()

        // 验证整理后的大小可能有所变化
        // 注意：实际大小可能不会立即变化，因为整理是对内部碎片的处理
        assertEquals(mmkv.actualSize, sizeBefore)
    }

    // 并发访问测试
    @Test
    fun testConcurrentThreadAccess() {
        val threadCount = 10
        val operationsPerThread = 100
        val latch = CountDownLatch(threadCount)
        val executor = Executors.newFixedThreadPool(threadCount)

        // 并发写入
        for (t in 0 until threadCount) {
            executor.submit {
                try {
                    for (i in 0 until operationsPerThread) {
                        val key = "concurrent_thread_${t}_$i"
                        mmkv[key] = "value_${t}_$i"
                    }
                } finally {
                    latch.countDown()
                }
            }
        }

        // 等待所有线程完成
        assertTrue(latch.await(30, TimeUnit.SECONDS))

        // 验证所有值都被正确写入
        for (t in 0 until threadCount) {
            for (i in 0 until operationsPerThread) {
                val key = "concurrent_thread_${t}_$i"
                assertEquals("value_${t}_$i", mmkv.getString(key, ""))
            }
        }

        executor.shutdown()
    }

    @Test
    fun testConcurrentCoroutineAccess() = runBlocking {
        val coroutineCount = 10
        val operationsPerCoroutine = 100

        // 并发写入
        val jobs = List(coroutineCount) { t ->
            launch(Dispatchers.IO) {
                for (i in 0 until operationsPerCoroutine) {
                    val key = "concurrent_coroutine_${t}_$i"
                    mmkv[key] = "value_${t}_$i"
                }
            }
        }

        // 等待所有协程完成
        jobs.joinAll()

        // 验证所有值都被正确写入
        for (t in 0 until coroutineCount) {
            for (i in 0 until operationsPerCoroutine) {
                val key = "concurrent_coroutine_${t}_$i"
                assertEquals("value_${t}_$i", mmkv.getString(key, ""))
            }
        }
    }


    // 使用自定义路径的MMKV测试
    @Test
    fun testCustomPathMMKV() {
        val customDir = tempFolder.resolve("custom-mmkv-dir")
        val customId = "customPathMMKV"

        val customMMKV = mmkvWithID(customId, MMKVMode.SINGLE_PROCESS, null, customDir.absolutePath)

        try {
            // 写入数据
            customMMKV["pathKey"] = "pathValue"

            // 读取并验证
            assertEquals("pathValue", customMMKV.getString("pathKey", ""))

            // 验证文件确实在自定义路径创建
            val mmkvFiles = customDir.listFiles { _, name -> name.startsWith(customId) }
            assertNotNull(mmkvFiles)
            assertTrue(mmkvFiles.isNotEmpty())
        } finally {
            customMMKV.close()
        }
    }

    // 边缘情况测试 - 空键
    @Test
    fun testEmptyKey() {
        val emptyKey = ""

        // 设置空键
        assertFalse(mmkv.set(emptyKey, "emptyKeyValue"))

        // 验证不可以取回
        assertNotEquals("emptyKeyValue", mmkv.getString(emptyKey, ""))

        // 验证存在性
        assertFalse(mmkv.containsKey(emptyKey))

        // 移除
        mmkv.removeValueForKey(emptyKey)
        assertFalse(mmkv.containsKey(emptyKey))
    }

    @Test
    fun testNulInKeyDoesNotOverwriteOrRemoveItsPrefix() {
        val key = "prefix"
        val invalidKey = "prefix\u0000suffix"
        mmkv[key] = "original"
        mmkv["other"] = 1

        assertFailsWith<IllegalArgumentException> { mmkv[invalidKey] = "changed" }
        assertFailsWith<IllegalArgumentException> { mmkv.set(invalidKey, "changed", 60u) }
        assertFailsWith<IllegalArgumentException> { mmkv.set(invalidKey, true, 60u) }
        assertFailsWith<IllegalArgumentException> { mmkv.set(invalidKey, 1, 60u) }
        assertFailsWith<IllegalArgumentException> { mmkv.set(invalidKey, 1L, 60u) }
        assertFailsWith<IllegalArgumentException> { mmkv.set(invalidKey, 1f, 60u) }
        assertFailsWith<IllegalArgumentException> { mmkv.set(invalidKey, 1.0, 60u) }
        assertFailsWith<IllegalArgumentException> { mmkv.set(invalidKey, byteArrayOf(1), 60u) }
        assertFailsWith<IllegalArgumentException> { mmkv.set(invalidKey, 1u, 60u) }
        assertFailsWith<IllegalArgumentException> { mmkv.set(invalidKey, 1uL, 60u) }
        assertFailsWith<IllegalArgumentException> { mmkv.set(invalidKey, setOf("a"), 60u) }
        assertFailsWith<IllegalArgumentException> { mmkv.set(invalidKey, null as Set<String>?, 60u) }
        assertFailsWith<IllegalArgumentException> { mmkv.getString(invalidKey) }
        assertFailsWith<IllegalArgumentException> { mmkv.getExpireTimeForKey(invalidKey) }
        assertFailsWith<IllegalArgumentException> { mmkv.removeValuesForKeys(listOf("other", invalidKey)) }
        assertEquals("original", mmkv.getString(key))
        assertTrue(mmkv.containsKey("other"))
    }

    @Test
    fun testConfigCustomAndEmptyRootPath() {
        val customDir = tempFolder.resolve("config-custom-root-${System.nanoTime()}")
        val customId = "custom-config-store"
        val config = MMKVConfig(
            cryptKey = "custom-root-secret",
            rootPath = customDir.absolutePath,
            rotateIVOnFirstWrite = true,
        )

        mmkvWithID(customId, config).withOpen {
            assertTrue(set("k", "v1"))
            sync()
        }

        val customFiles = customDir.listFiles { _, name -> name.startsWith(customId) }
        assertNotNull(customFiles)
        assertTrue(customFiles.isNotEmpty())

        val crcBefore = customDir.resolve("$customId.crc").readBytes()
        mmkvWithID(customId, config).withOpen {
            assertEquals("v1", getString("k"))
            assertTrue(set("k2", "v2"))
            sync()
        }
        val crcAfter = customDir.resolve("$customId.crc").readBytes()
        assertFalse(crcBefore.contentEquals(crcAfter))

        // Empty rootPath falls back to the default initialized root directory.
        val emptyRootId = "empty-root-${System.nanoTime()}"
        mmkvWithID(emptyRootId, MMKVConfig(rootPath = "")).withOpen {
            try {
                assertTrue(set("a", "b"))
                assertEquals("b", getString("a"))
            } finally {
                clearAll()
            }
        }
    }

    @Test
    fun testExpiredKeysFilteredAndTimestampPreserved() {
        val id = "jvm-expire-filter-${System.nanoTime()}"
        mmkvWithID(
            id,
            MMKVConfig(enableKeyExpire = true, expiredInSeconds = MMKVExpireDuration.NEVER),
        ).withOpen {
            try {
                assertTrue(set("short", "ephemeral", 1u))
                assertTrue(set("shortRead", "ephemeral-read", 1u))
                assertTrue(set("keep", "permanent", MMKVExpireDuration.NEVER))
                assertTrue(set("emptyBytes", byteArrayOf(), MMKVExpireDuration.IN_HOUR))
                assertContentEquals(byteArrayOf(), getByteArray("emptyBytes", byteArrayOf(1)))
                assertTrue(getExpireTimeForKey("emptyBytes") > 0u)
                val recordedExpire = getExpireTimeForKey("short")
                val recordedReadExpire = getExpireTimeForKey("shortRead")
                assertTrue(recordedExpire > 0u)
                assertTrue(recordedReadExpire > 0u)

                Thread.sleep(2100)

                // getExpireTimeForKey inspects the stored timestamp without removing an expired entry.
                assertEquals(recordedExpire, getExpireTimeForKey("short"))
                assertEquals(recordedExpire, getExpireTimeForKey("short"))

                // Reading an expired entry returns the default value and lazily removes it.
                assertEquals(recordedReadExpire, getExpireTimeForKey("shortRead"))
                assertEquals("", getString("shortRead"))
                assertEquals(0u, getExpireTimeForKey("shortRead"))

                // Filtering expired keys removes remaining expired entries and updates counts/lists.
                assertEquals(setOf("keep", "emptyBytes"), allNonExpiredKeys().toSet())
                assertEquals(2L, countNonExpiredKeys())
                assertEquals(0u, getExpireTimeForKey("short"))
            } finally {
                clearAll()
            }
        }
    }

    @Test
    fun testRotateIVOnFirstWriteUpdatesMetaFile() {
        val id = "jvm-rotate-iv-${System.nanoTime()}"
        val config = MMKVConfig(
            cryptKey = "rotate-iv-secret",
            rotateIVOnFirstWrite = true,
        )
        val crcFile = mmkvRootDir.resolve("$id.crc")

        mmkvWithID(id, config).withOpen {
            assertTrue(set("k1", "v1"))
            sync()
        }
        val crcBefore = crcFile.readBytes()

        mmkvWithID(id, config).withOpen {
            assertEquals("v1", getString("k1"))
            assertTrue(set("k2", "v2"))
            sync()
        }
        val crcAfter = crcFile.readBytes()

        assertFalse(crcBefore.contentEquals(crcAfter))

        mmkvWithID(id, config).withOpen {
            try {
                assertEquals("v1", getString("k1"))
                assertEquals("v2", getString("k2"))
            } finally {
                clearAll()
            }
        }
    }

    // 边缘情况测试 - 超长键和值
    @Test
    fun testLongKeyAndValue() {
        // 创建一个很长的键
        val longKey = "a".repeat(1000)
        // 创建一个很长的值
        val longValue = "b".repeat(10000)

        // 设置
        assertTrue(mmkv.set(longKey, longValue))

        // 验证
        assertEquals(longValue, mmkv.getString(longKey, ""))
    }

    // 边缘情况测试 - 特殊字符
    @Test
    fun testSpecialCharacters() {
        val specialKey = "!@#$%^&*()_+{}|:<>?~`-=[];',./\""
        val specialValue = "特殊值：!@#$%^&*()_+{}|:<>?~`-=[];',./\""

        // 设置
        assertTrue(mmkv.set(specialKey, specialValue))

        // 验证
        assertEquals(specialValue, mmkv.getString(specialKey, ""))
    }
}
