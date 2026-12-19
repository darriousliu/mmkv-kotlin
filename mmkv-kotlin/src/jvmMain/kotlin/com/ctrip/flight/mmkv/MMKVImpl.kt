package com.ctrip.flight.mmkv

import java.lang.foreign.MemorySegment
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.write

class MMKVImpl private constructor(
    private val handle: NativeHandleLease,
) : MMKV_KMP {
    constructor(ptr: MemorySegment) : this(NativeHandleRegistry.acquire(ptr))

    override fun set(key: String, value: String): Boolean =
        withHandle { NativeMMKV.setString(it, key, value) }

    override fun set(key: String, value: Boolean): Boolean =
        withHandle { NativeMMKV.setBoolean(it, key, value) }

    override fun set(key: String, value: Int): Boolean =
        withHandle { NativeMMKV.setInt(it, key, value) }

    override fun set(key: String, value: Long): Boolean =
        withHandle { NativeMMKV.setLong(it, key, value) }

    override fun set(key: String, value: Float): Boolean =
        withHandle { NativeMMKV.setFloat(it, key, value) }

    override fun set(key: String, value: Double): Boolean =
        withHandle { NativeMMKV.setDouble(it, key, value) }

    override fun set(key: String, value: ByteArray): Boolean =
        withHandle { NativeMMKV.setByteArray(it, key, value) }

    override fun set(key: String, value: UInt): Boolean =
        withHandle { NativeMMKV.setUInt(it, key, value) }

    override fun set(key: String, value: ULong): Boolean =
        withHandle { NativeMMKV.setULong(it, key, value) }

    override fun set(key: String, value: Set<String>?): Boolean =
        withHandle { NativeMMKV.setStringSet(it, key, value) }

    override fun set(key: String, value: String, expireDurationInSecond: UInt): Boolean =
        withHandle { NativeMMKV.setString(it, key, value, expireDurationInSecond) }

    override fun set(key: String, value: Boolean, expireDurationInSecond: UInt): Boolean =
        withHandle { NativeMMKV.setBoolean(it, key, value, expireDurationInSecond) }

    override fun set(key: String, value: Int, expireDurationInSecond: UInt): Boolean =
        withHandle { NativeMMKV.setInt(it, key, value, expireDurationInSecond) }

    override fun set(key: String, value: Long, expireDurationInSecond: UInt): Boolean =
        withHandle { NativeMMKV.setLong(it, key, value, expireDurationInSecond) }

    override fun set(key: String, value: Float, expireDurationInSecond: UInt): Boolean =
        withHandle { NativeMMKV.setFloat(it, key, value, expireDurationInSecond) }

    override fun set(key: String, value: Double, expireDurationInSecond: UInt): Boolean =
        withHandle { NativeMMKV.setDouble(it, key, value, expireDurationInSecond) }

    override fun set(key: String, value: ByteArray, expireDurationInSecond: UInt): Boolean =
        withHandle { NativeMMKV.setByteArray(it, key, value, expireDurationInSecond) }

    override fun set(key: String, value: UInt, expireDurationInSecond: UInt): Boolean =
        withHandle { NativeMMKV.setUInt(it, key, value, expireDurationInSecond) }

    override fun set(key: String, value: ULong, expireDurationInSecond: UInt): Boolean =
        withHandle { NativeMMKV.setULong(it, key, value, expireDurationInSecond) }

    override fun set(key: String, value: Set<String>?, expireDurationInSecond: UInt): Boolean =
        withHandle { NativeMMKV.setStringSet(it, key, value, expireDurationInSecond) }

    @Deprecated(
        message = "Renamed to 'getString' for clarity, as the 'take' prefix could be confusing.",
        replaceWith = ReplaceWith("getString(key, default)"),
    )
    override fun takeString(key: String, default: String): String = getString(key, default)

    @Deprecated(
        message = "Renamed to 'getBoolean' for clarity, as the 'take' prefix could be confusing.",
        replaceWith = ReplaceWith("getBoolean(key, default)"),
    )
    override fun takeBoolean(key: String, default: Boolean): Boolean = getBoolean(key, default)

    @Deprecated(
        message = "Renamed to 'getInt' for clarity, as the 'take' prefix could be confusing.",
        replaceWith = ReplaceWith("getInt(key, default)"),
    )
    override fun takeInt(key: String, default: Int): Int = getInt(key, default)

    @Deprecated(
        message = "Renamed to 'getLong' for clarity, as the 'take' prefix could be confusing.",
        replaceWith = ReplaceWith("getLong(key, default)"),
    )
    override fun takeLong(key: String, default: Long): Long = getLong(key, default)

    @Deprecated(
        message = "Renamed to 'getFloat' for clarity, as the 'take' prefix could be confusing.",
        replaceWith = ReplaceWith("getFloat(key, default)"),
    )
    override fun takeFloat(key: String, default: Float): Float = getFloat(key, default)

    @Deprecated(
        message = "Renamed to 'getDouble' for clarity, as the 'take' prefix could be confusing.",
        replaceWith = ReplaceWith("getDouble(key, default)"),
    )
    override fun takeDouble(key: String, default: Double): Double = getDouble(key, default)

    @Deprecated(
        message = "Renamed to 'getByteArray' for clarity, as the 'take' prefix could be confusing.",
        replaceWith = ReplaceWith("getByteArray(key, default)"),
    )
    override fun takeByteArray(key: String, default: ByteArray?): ByteArray? =
        getByteArray(key, default)

    @Deprecated(
        message = "Renamed to 'getUInt' for clarity, as the 'take' prefix could be confusing.",
        replaceWith = ReplaceWith("getUInt(key, default)"),
    )
    override fun takeUInt(key: String, default: UInt): UInt = getUInt(key, default)

    @Deprecated(
        message = "Renamed to 'getULong' for clarity, as the 'take' prefix could be confusing.",
        replaceWith = ReplaceWith("getULong(key, default)"),
    )
    override fun takeULong(key: String, default: ULong): ULong = getULong(key, default)

    @Deprecated(
        message = "Renamed to 'getStringSet' for clarity, as the 'take' prefix could be confusing.",
        replaceWith = ReplaceWith("getStringSet(key, default)"),
    )
    override fun takeStringSet(key: String, default: Set<String>?): Set<String>? =
        getStringSet(key, default)

    override fun getString(key: String, default: String): String =
        withHandle { NativeMMKV.getString(it, key, default) }

    override fun getBoolean(key: String, default: Boolean): Boolean =
        withHandle { NativeMMKV.getBoolean(it, key, default) }

    override fun getInt(key: String, default: Int): Int =
        withHandle { NativeMMKV.getInt(it, key, default) }

    override fun getLong(key: String, default: Long): Long =
        withHandle { NativeMMKV.getLong(it, key, default) }

    override fun getFloat(key: String, default: Float): Float =
        withHandle { NativeMMKV.getFloat(it, key, default) }

    override fun getDouble(key: String, default: Double): Double =
        withHandle { NativeMMKV.getDouble(it, key, default) }

    override fun getByteArray(key: String, default: ByteArray?): ByteArray? =
        withHandle { NativeMMKV.getByteArray(it, key, default) }

    override fun getUInt(key: String, default: UInt): UInt =
        withHandle { NativeMMKV.getUInt(it, key, default) }

    override fun getULong(key: String, default: ULong): ULong =
        withHandle { NativeMMKV.getULong(it, key, default) }

    override fun getStringSet(key: String, default: Set<String>?): Set<String>? =
        withHandle { NativeMMKV.getStringSet(it, key, default) }

    override fun removeValueForKey(key: String) {
        withHandle { NativeMMKV.removeValueForKey(it, key) }
    }

    override fun removeValuesForKeys(keys: List<String>) {
        withHandle { NativeMMKV.removeValuesForKeys(it, keys) }
    }

    override val actualSize: Long
        get() = withHandle(NativeMMKV::actualSize)

    override val count: Long
        get() = withHandle(NativeMMKV::count)

    override val totalSize: Long
        get() = withHandle(NativeMMKV::totalSize)

    override fun clearMemoryCache() {
        withHandle(NativeMMKV::clearMemoryCache)
    }

    override fun clearAll() {
        withHandle(NativeMMKV::clearAll)
    }

    override fun close() {
        handle.close()
    }

    override fun allKeys(): List<String> = withHandle(NativeMMKV::allKeys)

    override fun allNonExpiredKeys(): List<String> = withHandle(NativeMMKV::allNonExpiredKeys)

    override fun countNonExpiredKeys(): Long = withHandle(NativeMMKV::countNonExpiredKeys)

    override fun containsKey(key: String): Boolean =
        withHandle { NativeMMKV.containsKey(it, key) }

    override fun enableAutoKeyExpire(expireDurationInSecond: UInt): Boolean =
        withHandle { NativeMMKV.enableAutoKeyExpire(it, expireDurationInSecond) }

    override fun disableAutoKeyExpire(): Boolean =
        withHandle(NativeMMKV::disableAutoKeyExpire)

    override fun getExpireTimeForKey(key: String): UInt =
        withHandle { NativeMMKV.getExpireTimeForKey(it, key) }

    override val isReadOnly: Boolean
        get() = withHandle(NativeMMKV::isReadOnly)

    override fun checkReSetCryptKey(key: String?) {
        withHandle { NativeMMKV.checkReSetCryptKey(it, key) }
    }

    override fun mmapID(): String = withHandle(NativeMMKV::mmapID)

    override fun async() {
        withHandle(NativeMMKV::async)
    }

    override fun sync() {
        withHandle(NativeMMKV::sync)
    }

    override fun trim() {
        withHandle(NativeMMKV::trim)
    }

    private fun <T> withHandle(block: (MemorySegment) -> T): T =
        handle.withPointer(block)

    internal companion object {
        /**
         * Keeps native factory lookup and Kotlin lease registration in the same critical section
         * as final native close. No unregistered raw pointer can be closed between those steps.
         */
        fun create(factory: () -> MemorySegment): MMKVImpl =
            MMKVImpl(NativeHandleRegistry.create(factory))
    }
}

private class NativeHandleLease private constructor(
    private val shared: SharedNativeHandle,
) {
    private val closed = AtomicBoolean(false)

    fun <T> withPointer(block: (MemorySegment) -> T): T {
        check(!closed.get()) { "MMKV instance is closed" }
        return shared.withPointer {
            // Linearize a concurrent operation against close after acquiring the shared read lock.
            check(!closed.get()) { "MMKV instance is closed" }
            block(it)
        }
    }

    fun close() {
        if (closed.compareAndSet(false, true)) {
            NativeHandleRegistry.release(shared)
        }
    }

    internal companion object {
        fun from(shared: SharedNativeHandle): NativeHandleLease = NativeHandleLease(shared)
    }
}

private class SharedNativeHandle(
    val address: Long,
    private val pointer: MemorySegment,
) {
    private val lifecycleLock = ReentrantReadWriteLock()
    private var nativeClosed = false

    // Access is guarded by NativeHandleRegistry's monitor.
    var leases: Int = 1

    fun retain() {
        check(!nativeClosed) { "Native MMKV handle is closed" }
        leases += 1
    }

    fun <T> withPointer(block: (MemorySegment) -> T): T = lifecycleLock.read {
        check(!nativeClosed) { "Native MMKV handle is closed" }
        block(pointer)
    }

    fun closeNative() {
        lifecycleLock.write {
            if (!nativeClosed) {
                nativeClosed = true
                NativeMMKV.close(pointer)
            }
        }
    }
}

private object NativeHandleRegistry {
    private val handles = mutableMapOf<Long, SharedNativeHandle>()

    fun acquire(pointer: MemorySegment): NativeHandleLease {
        return synchronized(handles) {
            acquireLocked(pointer)
        }
    }

    fun create(factory: () -> MemorySegment): NativeHandleLease {
        return synchronized(handles) {
            acquireLocked(factory())
        }
    }

    fun release(shared: SharedNativeHandle) {
        synchronized(handles) {
            check(shared.leases > 0) { "MMKV native handle lease count underflow" }
            shared.leases -= 1
            if (shared.leases == 0) {
                handles.remove(shared.address, shared)
                // Keep the registry monitor until the native close completes. A concurrent acquire
                // cannot attach to the address while its previous native object is being destroyed.
                shared.closeNative()
            }
        }
    }

    private fun acquireLocked(pointer: MemorySegment): NativeHandleLease {
        require(pointer.address() != 0L) { "Cannot create MMKVImpl from a NULL native handle" }
        val shared = handles[pointer.address()]?.also(SharedNativeHandle::retain)
            ?: SharedNativeHandle(pointer.address(), pointer).also {
                handles[pointer.address()] = it
            }
        return NativeHandleLease.from(shared)
    }
}
