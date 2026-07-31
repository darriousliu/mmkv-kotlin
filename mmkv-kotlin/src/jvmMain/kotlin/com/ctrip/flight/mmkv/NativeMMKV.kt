package com.ctrip.flight.mmkv

import java.io.File
import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.Linker
import java.lang.foreign.MemoryLayout
import java.lang.foreign.MemorySegment
import java.lang.foreign.StructLayout
import java.lang.foreign.SymbolLookup
import java.lang.foreign.ValueLayout.ADDRESS
import java.lang.foreign.ValueLayout.JAVA_BOOLEAN
import java.lang.foreign.ValueLayout.JAVA_BYTE
import java.lang.foreign.ValueLayout.JAVA_DOUBLE
import java.lang.foreign.ValueLayout.JAVA_FLOAT
import java.lang.foreign.ValueLayout.JAVA_INT
import java.lang.foreign.ValueLayout.JAVA_LONG
import java.lang.invoke.MethodHandle
import java.lang.invoke.MethodHandles
import java.lang.invoke.MethodType

internal fun interface MMKVInternalLog {
    fun invoke(level: Int, tag: MemorySegment, message: MemorySegment)
}

private class MMKVLogBridge(
    callback: (Int, String, String) -> Unit,
) : MMKVInternalLog {
    @Volatile
    private var callback: (Int, String, String) -> Unit = callback

    fun update(callback: (Int, String, String) -> Unit) {
        this.callback = callback
    }

    override fun invoke(level: Int, tag: MemorySegment, message: MemorySegment) {
        try {
            callback(level, tag.readNullableString().orEmpty(), message.readNullableString().orEmpty())
        } catch (error: Throwable) {
            // Exceptions must never unwind through a native upcall boundary.
            runCatching {
                System.err.println("MMKV log callback failed: ${error.message}")
            }
        }
    }
}

private data class NativeRuntime(
    val rootDir: String,
    val libraryPath: String,
    val arena: Arena,
    val lookup: SymbolLookup,
    val bindings: NativeBindings,
    val logBridge: MMKVLogBridge,
    val loggerStub: MemorySegment,
)

/**
 * All downcall handles are bound eagerly from one immutable [SymbolLookup].
 *
 * This prevents a repeated initialization from leaving lazy handles attached to different native
 * library instances.
 */
private class NativeBindings(
    private val lookup: SymbolLookup,
    private val libraryPath: String,
) {
    private val linker = Linker.nativeLinker()

    val initialize = bind(
        "mmkv_initialize",
        FunctionDescriptor.ofVoid(ADDRESS, JAVA_INT, ADDRESS),
    )
    val defaultMMKV = bind(
        "mmkv_defaultMMKV",
        FunctionDescriptor.of(ADDRESS, JAVA_INT, ADDRESS),
    )
    val mmkvWithID = bind(
        "mmkv_mmkvWithID",
        FunctionDescriptor.of(ADDRESS, ADDRESS, JAVA_INT, ADDRESS, ADDRESS),
    )
    val getInt = bind(
        "getInt",
        FunctionDescriptor.of(JAVA_INT, ADDRESS, ADDRESS, JAVA_INT),
    )
    val setInt = bind(
        "setInt",
        FunctionDescriptor.of(JAVA_BOOLEAN, ADDRESS, ADDRESS, JAVA_INT),
    )
    val getString = bind(
        "getString",
        FunctionDescriptor.of(ADDRESS, ADDRESS, ADDRESS, ADDRESS),
    )
    val setString = bind(
        "setString",
        FunctionDescriptor.of(JAVA_BOOLEAN, ADDRESS, ADDRESS, ADDRESS),
    )
    val getFloat = bind(
        "getFloat",
        FunctionDescriptor.of(JAVA_FLOAT, ADDRESS, ADDRESS, JAVA_FLOAT),
    )
    val setFloat = bind(
        "setFloat",
        FunctionDescriptor.of(JAVA_BOOLEAN, ADDRESS, ADDRESS, JAVA_FLOAT),
    )
    val getLong = bind(
        "getLong",
        FunctionDescriptor.of(JAVA_LONG, ADDRESS, ADDRESS, JAVA_LONG),
    )
    val setLong = bind(
        "setLong",
        FunctionDescriptor.of(JAVA_BOOLEAN, ADDRESS, ADDRESS, JAVA_LONG),
    )
    val getDouble = bind(
        "getDouble",
        FunctionDescriptor.of(JAVA_DOUBLE, ADDRESS, ADDRESS, JAVA_DOUBLE),
    )
    val setDouble = bind(
        "setDouble",
        FunctionDescriptor.of(JAVA_BOOLEAN, ADDRESS, ADDRESS, JAVA_DOUBLE),
    )
    val getBoolean = bind(
        "getBoolean",
        FunctionDescriptor.of(JAVA_BOOLEAN, ADDRESS, ADDRESS, JAVA_BOOLEAN),
    )
    val setBoolean = bind(
        "setBoolean",
        FunctionDescriptor.of(JAVA_BOOLEAN, ADDRESS, ADDRESS, JAVA_BOOLEAN),
    )
    val getByteArray = bind(
        "getByteArray",
        FunctionDescriptor.of(ADDRESS, ADDRESS, ADDRESS, ADDRESS),
    )
    val setByteArray = bind(
        "setByteArray",
        FunctionDescriptor.of(JAVA_BOOLEAN, ADDRESS, ADDRESS, ADDRESS, JAVA_LONG),
    )
    val getUInt = bind(
        "getUInt",
        FunctionDescriptor.of(JAVA_INT, ADDRESS, ADDRESS, JAVA_INT),
    )
    val setUInt = bind(
        "setUInt",
        FunctionDescriptor.of(JAVA_BOOLEAN, ADDRESS, ADDRESS, JAVA_INT),
    )
    val getULong = bind(
        "getULong",
        FunctionDescriptor.of(JAVA_LONG, ADDRESS, ADDRESS, JAVA_LONG),
    )
    val setULong = bind(
        "setULong",
        FunctionDescriptor.of(JAVA_BOOLEAN, ADDRESS, ADDRESS, JAVA_LONG),
    )
    val getStringSet = bind(
        "getStringSet",
        FunctionDescriptor.of(ADDRESS, ADDRESS, ADDRESS),
    )
    val setStringSet = bind(
        "setStringSet",
        FunctionDescriptor.of(JAVA_BOOLEAN, ADDRESS, ADDRESS, ADDRESS, JAVA_LONG),
    )
    val removeValueForKey = bind(
        "mmkv_removeValueForKey",
        FunctionDescriptor.ofVoid(ADDRESS, ADDRESS),
    )
    val removeValuesForKeys = bind(
        "mmkv_removeValuesForKeys",
        FunctionDescriptor.ofVoid(ADDRESS, ADDRESS, JAVA_LONG),
    )
    val actualSize = bind(
        "mmkv_actualSize",
        FunctionDescriptor.of(JAVA_LONG, ADDRESS),
    )
    val count = bind(
        "mmkv_count",
        FunctionDescriptor.of(JAVA_LONG, ADDRESS),
    )
    val totalSize = bind(
        "mmkv_totalSize",
        FunctionDescriptor.of(JAVA_LONG, ADDRESS),
    )
    val clearMemoryCache = bind(
        "mmkv_clearMemoryCache",
        FunctionDescriptor.ofVoid(ADDRESS),
    )
    val clearAll = bind(
        "mmkv_clearAll",
        FunctionDescriptor.ofVoid(ADDRESS),
    )
    val close = bind(
        "mmkv_close",
        FunctionDescriptor.ofVoid(ADDRESS),
    )
    val allKeys = bind(
        "mmkv_allKeys",
        FunctionDescriptor.of(ADDRESS, ADDRESS),
    )
    val containsKey = bind(
        "mmkv_containsKey",
        FunctionDescriptor.of(JAVA_BOOLEAN, ADDRESS, ADDRESS),
    )
    val checkReSetCryptKey = bind(
        "mmkv_checkReSetCryptKey",
        FunctionDescriptor.ofVoid(ADDRESS, ADDRESS),
    )
    val mmapID = bind(
        "mmkv_mmapID",
        FunctionDescriptor.of(ADDRESS, ADDRESS),
    )
    val sync = bind(
        "mmkv_sync",
        FunctionDescriptor.ofVoid(ADDRESS, JAVA_BOOLEAN),
    )
    val trim = bind(
        "mmkv_trim",
        FunctionDescriptor.ofVoid(ADDRESS),
    )
    val backupOneToDirectory = bind(
        "mmkv_backupOneToDirectory",
        FunctionDescriptor.of(JAVA_BOOLEAN, ADDRESS, ADDRESS, ADDRESS),
    )
    val pageSize = bind(
        "mmkv_pageSize",
        FunctionDescriptor.of(JAVA_LONG),
    )
    val setLogLevel = bind(
        "mmkv_setLogLevel",
        FunctionDescriptor.ofVoid(JAVA_INT),
    )
    val version = bind(
        "mmkv_version",
        FunctionDescriptor.of(ADDRESS),
    )
    val unregisterHandler = bind(
        "mmkv_unregisterHandler",
        FunctionDescriptor.ofVoid(),
    )
    val onExit = bind(
        "mmkv_on_exit",
        FunctionDescriptor.ofVoid(),
    )
    val free = bind(
        "mmkv_free",
        FunctionDescriptor.ofVoid(ADDRESS),
    )
    val lastError = bind(
        "mmkv_last_error",
        FunctionDescriptor.of(ADDRESS),
    )

    fun createLoggerStub(logger: MMKVInternalLog, arena: Arena): MemorySegment =
        linker.upcallStub(
            LOGGER_ADAPTER.bindTo(logger),
            FunctionDescriptor.ofVoid(
                JAVA_INT,
                ADDRESS,
                ADDRESS,
            ),
            arena,
        )

    private fun bind(name: String, descriptor: FunctionDescriptor): MethodHandle {
        val symbol = lookup.find(name).orElseThrow {
            IllegalArgumentException("Native symbol '$name' not found in $libraryPath")
        }
        return linker.downcallHandle(symbol, descriptor)
    }

    fun throwIfError(operation: String) {
        val pointer = lastError.invoke() as MemorySegment
        val message = pointer.readNullableString()
        if (!message.isNullOrEmpty()) {
            throw IllegalStateException("$operation failed in native MMKV: $message")
        }
    }

    private companion object {
        val LOGGER_ADAPTER: MethodHandle = MethodHandles.lookup().findVirtual(
            MMKVInternalLog::class.java,
            "invoke",
            MethodType.methodType(
                Void.TYPE,
                Integer.TYPE,
                MemorySegment::class.java,
                MemorySegment::class.java,
            ),
        )
    }
}

internal object NativeMMKV {
    internal val MMKV_STRING_SET_RETURN_STRUCT: StructLayout = MemoryLayout.structLayout(
        ADDRESS.withName("items"),
        JAVA_LONG.withName("size"),
    )

    private val lifecycleLock = Any()

    @Volatile
    private var activeRuntime: NativeRuntime? = null

    internal val isInitialized: Boolean
        get() = activeRuntime != null

    internal fun initializeRuntime(
        rootDir: String,
        libraryPath: String,
        logLevel: Int,
        logFunc: (Int, String, String) -> Unit,
    ) {
        val canonicalRootDir = File(rootDir).canonicalFile.absolutePath
        val canonicalLibrary = File(libraryPath).canonicalFile
        require(canonicalLibrary.isFile) {
            "MMKV native library does not exist: ${canonicalLibrary.absolutePath}"
        }

        synchronized(lifecycleLock) {
            activeRuntime?.let { current ->
                check(
                    current.rootDir == canonicalRootDir &&
                        current.libraryPath == canonicalLibrary.absolutePath,
                ) {
                    "MMKV is already initialized with rootDir='${current.rootDir}' and " +
                        "library='${current.libraryPath}'. Its process-wide native runtime cannot " +
                        "be replaced with rootDir='$canonicalRootDir' and " +
                        "library='${canonicalLibrary.absolutePath}'."
                }
                current.logBridge.update(logFunc)
                current.bindings.setLogLevel.invoke(logLevel)
                current.bindings.throwIfError("mmkv_setLogLevel")
                return
            }

            val arena = Arena.ofShared()
            try {
                val lookup = try {
                    SymbolLookup.libraryLookup(canonicalLibrary.absolutePath, arena)
                } catch (error: Exception) {
                    val sha256 = runCatching { canonicalLibrary.sha256() }.getOrElse { "unavailable" }
                    throw IllegalArgumentException(
                        "Cannot open MMKV native library " +
                            "'${canonicalLibrary.absolutePath}' " +
                            "(os='${System.getProperty("os.name")}', " +
                            "arch='${System.getProperty("os.arch")}', " +
                            "size=${canonicalLibrary.length()}, sha256=$sha256)",
                        error,
                    )
                }
                val bindings = NativeBindings(lookup, canonicalLibrary.absolutePath)
                val logBridge = MMKVLogBridge(logFunc)
                val loggerStub = bindings.createLoggerStub(logBridge, arena)

                useArena {
                    bindings.initialize.invoke(
                        allocateFrom(canonicalRootDir),
                        logLevel,
                        loggerStub,
                    )
                }
                bindings.throwIfError("mmkv_initialize")
                activeRuntime = NativeRuntime(
                    rootDir = canonicalRootDir,
                    libraryPath = canonicalLibrary.absolutePath,
                    arena = arena,
                    lookup = lookup,
                    bindings = bindings,
                    logBridge = logBridge,
                    loggerStub = loggerStub,
                )
            } catch (error: Throwable) {
                arena.close()
                throw error
            }
        }
    }

    fun defaultMMKV(mode: Int, cryptKey: String?): MMKV_KMP {
        return MMKVImpl.create {
            val pointer = useArena {
                val cryptKeyPointer =
                    if (cryptKey == null) MemorySegment.NULL else allocateFrom(cryptKey)
                checked("mmkv_defaultMMKV") {
                    it.defaultMMKV.invoke(mode, cryptKeyPointer) as MemorySegment
                }
            }
            pointer.requireNativePointer("mmkv_defaultMMKV")
        }
    }

    fun mmkvWithID(
        id: String,
        mode: Int,
        cryptKey: String?,
        rootPath: String?,
    ): MMKV_KMP {
        return MMKVImpl.create {
            val pointer = useArena {
                val cryptKeyPointer =
                    if (cryptKey == null) MemorySegment.NULL else allocateFrom(cryptKey)
                val rootPathPointer =
                    if (rootPath == null) MemorySegment.NULL else allocateFrom(rootPath)
                checked("mmkv_mmkvWithID") {
                    it.mmkvWithID.invoke(
                        allocateFrom(id),
                        mode,
                        cryptKeyPointer,
                        rootPathPointer,
                    ) as MemorySegment
                }
            }
            pointer.requireNativePointer("mmkv_mmkvWithID")
        }
    }

    fun getInt(mmkv: MemorySegment, key: String, default: Int): Int = useArena {
        checked("getInt") { it.getInt.invoke(mmkv, allocateFrom(key), default) as Int }
    }

    fun setInt(mmkv: MemorySegment, key: String, value: Int): Boolean = useArena {
        checked("setInt") { it.setInt.invoke(mmkv, allocateFrom(key), value) as Boolean }
    }

    fun getString(mmkv: MemorySegment, key: String, default: String): String {
        val pointer = useArena {
            checked("getString") {
                it.getString.invoke(
                    mmkv,
                    allocateFrom(key),
                    allocateFrom(default),
                ) as MemorySegment
            }
        }
        if (pointer.isNullPointer()) {
            return default
        }
        return try {
            pointer.readRequiredString("getString")
        } finally {
            free(pointer)
        }
    }

    fun setString(mmkv: MemorySegment, key: String, value: String): Boolean = useArena {
        checked("setString") {
            it.setString.invoke(
                mmkv,
                allocateFrom(key),
                allocateFrom(value),
            ) as Boolean
        }
    }

    fun getFloat(mmkv: MemorySegment, key: String, default: Float): Float = useArena {
        checked("getFloat") {
            it.getFloat.invoke(mmkv, allocateFrom(key), default) as Float
        }
    }

    fun setFloat(mmkv: MemorySegment, key: String, value: Float): Boolean = useArena {
        checked("setFloat") {
            it.setFloat.invoke(mmkv, allocateFrom(key), value) as Boolean
        }
    }

    fun getLong(mmkv: MemorySegment, key: String, default: Long): Long = useArena {
        checked("getLong") {
            it.getLong.invoke(mmkv, allocateFrom(key), default) as Long
        }
    }

    fun setLong(mmkv: MemorySegment, key: String, value: Long): Boolean = useArena {
        checked("setLong") {
            it.setLong.invoke(mmkv, allocateFrom(key), value) as Boolean
        }
    }

    fun getDouble(mmkv: MemorySegment, key: String, default: Double): Double = useArena {
        checked("getDouble") {
            it.getDouble.invoke(mmkv, allocateFrom(key), default) as Double
        }
    }

    fun setDouble(mmkv: MemorySegment, key: String, value: Double): Boolean = useArena {
        checked("setDouble") {
            it.setDouble.invoke(mmkv, allocateFrom(key), value) as Boolean
        }
    }

    fun getBoolean(mmkv: MemorySegment, key: String, default: Boolean): Boolean = useArena {
        checked("getBoolean") {
            it.getBoolean.invoke(mmkv, allocateFrom(key), default) as Boolean
        }
    }

    fun setBoolean(mmkv: MemorySegment, key: String, value: Boolean): Boolean = useArena {
        checked("setBoolean") {
            it.setBoolean.invoke(mmkv, allocateFrom(key), value) as Boolean
        }
    }

    fun getByteArray(mmkv: MemorySegment, key: String, default: ByteArray?): ByteArray? = useArena {
        val sizePointer = allocate(JAVA_LONG)
        val memoryPointer = checked("getByteArray") {
            it.getByteArray.invoke(
                mmkv,
                allocateFrom(key),
                sizePointer,
            ) as MemorySegment
        }
        if (memoryPointer.isNullPointer()) {
            return@useArena default
        }

        try {
            val size = sizePointer.get(JAVA_LONG, 0)
            check(size >= 0L && size <= Int.MAX_VALUE) {
                "Native byte array length is unsupported: $size"
            }
            if (size == 0L) {
                ByteArray(0)
            } else {
                memoryPointer.reinterpret(size).toArray(JAVA_BYTE)
            }
        } finally {
            free(memoryPointer)
        }
    }

    fun setByteArray(mmkv: MemorySegment, key: String, value: ByteArray): Boolean = useArena {
        // Native code distinguishes NULL/0 (remove) from non-NULL/0 (store an empty value).
        val valuePointer = allocate(maxOf(1, value.size).toLong())
        if (value.isNotEmpty()) {
            valuePointer.copyFrom(MemorySegment.ofArray(value))
        }
        checked("setByteArray") {
            it.setByteArray.invoke(
                mmkv,
                allocateFrom(key),
                valuePointer,
                value.size.toLong(),
            ) as Boolean
        }
    }

    fun getUInt(mmkv: MemorySegment, key: String, default: UInt): UInt = useArena {
        (checked("getUInt") {
            it.getUInt.invoke(
                mmkv,
                allocateFrom(key),
                default.toInt(),
            ) as Int
        }).toUInt()
    }

    fun setUInt(mmkv: MemorySegment, key: String, value: UInt): Boolean = useArena {
        checked("setUInt") {
            it.setUInt.invoke(
                mmkv,
                allocateFrom(key),
                value.toInt(),
            ) as Boolean
        }
    }

    fun getULong(mmkv: MemorySegment, key: String, default: ULong): ULong = useArena {
        (checked("getULong") {
            it.getULong.invoke(
                mmkv,
                allocateFrom(key),
                default.toLong(),
            ) as Long
        }).toULong()
    }

    fun setULong(mmkv: MemorySegment, key: String, value: ULong): Boolean = useArena {
        checked("setULong") {
            it.setULong.invoke(
                mmkv,
                allocateFrom(key),
                value.toLong(),
            ) as Boolean
        }
    }

    fun getStringSet(
        mmkv: MemorySegment,
        key: String,
        default: Set<String>?,
    ): Set<String>? {
        val pointer = useArena {
            checked("getStringSet") {
                it.getStringSet.invoke(mmkv, allocateFrom(key)) as MemorySegment
            }
        }
        return readOwnedStringList(pointer)?.toSet() ?: default
    }

    fun setStringSet(mmkv: MemorySegment, key: String, value: Set<String>?): Boolean = useArena {
        val keyPointer = allocateFrom(key)
        if (value == null) {
            return@useArena checked("setStringSet") {
                it.setStringSet.invoke(
                    mmkv,
                    keyPointer,
                    MemorySegment.NULL,
                    0L,
                ) as Boolean
            }
        }

        // A non-null pointer with count 0 represents an empty vector.
        val valuePointers = allocate(ADDRESS.byteSize() * maxOf(1, value.size).toLong())
        value.forEachIndexed { index, item ->
            valuePointers.setAtIndex(ADDRESS, index.toLong(), allocateFrom(item))
        }
        checked("setStringSet") {
            it.setStringSet.invoke(
                mmkv,
                keyPointer,
                valuePointers,
                value.size.toLong(),
            ) as Boolean
        }
    }

    fun removeValueForKey(mmkv: MemorySegment, key: String) {
        useArena {
            checked("mmkv_removeValueForKey") {
                it.removeValueForKey.invoke(mmkv, allocateFrom(key))
            }
        }
    }

    fun removeValuesForKeys(mmkv: MemorySegment, keys: List<String>) {
        if (keys.isEmpty()) {
            return
        }
        useArena {
            val keyPointers = allocate(ADDRESS.byteSize() * keys.size.toLong())
            keys.forEachIndexed { index, key ->
                keyPointers.setAtIndex(ADDRESS, index.toLong(), allocateFrom(key))
            }
            checked("mmkv_removeValuesForKeys") {
                it.removeValuesForKeys.invoke(
                    mmkv,
                    keyPointers,
                    keys.size.toLong(),
                )
            }
        }
    }

    fun actualSize(mmkv: MemorySegment): Long =
        checked("mmkv_actualSize") { it.actualSize.invoke(mmkv) as Long }

    fun count(mmkv: MemorySegment): Long =
        checked("mmkv_count") { it.count.invoke(mmkv) as Long }

    fun totalSize(mmkv: MemorySegment): Long =
        checked("mmkv_totalSize") { it.totalSize.invoke(mmkv) as Long }

    fun clearMemoryCache(mmkv: MemorySegment) {
        checked("mmkv_clearMemoryCache") { it.clearMemoryCache.invoke(mmkv) }
    }

    fun clearAll(mmkv: MemorySegment) {
        checked("mmkv_clearAll") { it.clearAll.invoke(mmkv) }
    }

    fun close(mmkv: MemorySegment) {
        checked("mmkv_close") { it.close.invoke(mmkv) }
    }

    fun allKeys(mmkv: MemorySegment): List<String> {
        val pointer = checked("mmkv_allKeys") {
            it.allKeys.invoke(mmkv) as MemorySegment
        }
        return readOwnedStringList(pointer)
            ?: error("mmkv_allKeys returned NULL")
    }

    fun containsKey(mmkv: MemorySegment, key: String): Boolean = useArena {
        checked("mmkv_containsKey") {
            it.containsKey.invoke(mmkv, allocateFrom(key)) as Boolean
        }
    }

    fun checkReSetCryptKey(mmkv: MemorySegment, key: String?) {
        useArena {
            val keyPointer = if (key == null) MemorySegment.NULL else allocateFrom(key)
            checked("mmkv_checkReSetCryptKey") {
                it.checkReSetCryptKey.invoke(mmkv, keyPointer)
            }
        }
    }

    fun mmapID(mmkv: MemorySegment): String {
        val pointer = checked("mmkv_mmapID") {
            it.mmapID.invoke(mmkv) as MemorySegment
        }
        pointer.requireNativePointer("mmkv_mmapID")
        return try {
            pointer.readRequiredString("mmkv_mmapID")
        } finally {
            free(pointer)
        }
    }

    fun sync(mmkv: MemorySegment) {
        checked("mmkv_sync") { it.sync.invoke(mmkv, true) }
    }

    fun async(mmkv: MemorySegment) {
        checked("mmkv_sync") { it.sync.invoke(mmkv, false) }
    }

    fun trim(mmkv: MemorySegment) {
        checked("mmkv_trim") { it.trim.invoke(mmkv) }
    }

    fun backupOneToDirectory(mmapID: String, dstDir: String, rootPath: String?): Boolean =
        useArena {
            val rootPathPointer =
                if (rootPath == null) MemorySegment.NULL else allocateFrom(rootPath)
            checked("mmkv_backupOneToDirectory") {
                it.backupOneToDirectory.invoke(
                    allocateFrom(mmapID),
                    allocateFrom(dstDir),
                    rootPathPointer,
                ) as Boolean
            }
        }

    fun pageSize(): Long = checked("mmkv_pageSize") { it.pageSize.invoke() as Long }

    fun setLogLevel(logLevel: Int) {
        checked("mmkv_setLogLevel") { it.setLogLevel.invoke(logLevel) }
    }

    fun version(): String {
        val pointer = checked("mmkv_version") {
            it.version.invoke() as MemorySegment
        }
        // MMKV_VERSION is static storage owned by the native library.
        return pointer.readRequiredString("mmkv_version")
    }

    fun unregisterHandler() {
        checked("mmkv_unregisterHandler") { it.unregisterHandler.invoke() }
    }

    private fun readOwnedStringList(pointer: MemorySegment): List<String>? {
        if (pointer.isNullPointer()) {
            return null
        }

        var itemsPointer = MemorySegment.NULL
        var size = 0L
        try {
            val struct = pointer.reinterpret(MMKV_STRING_SET_RETURN_STRUCT.byteSize())
            val itemsOffset = MMKV_STRING_SET_RETURN_STRUCT.byteOffset(
                MemoryLayout.PathElement.groupElement("items"),
            )
            val sizeOffset = MMKV_STRING_SET_RETURN_STRUCT.byteOffset(
                MemoryLayout.PathElement.groupElement("size"),
            )
            size = struct.get(JAVA_LONG, sizeOffset)
            itemsPointer = struct.get(ADDRESS, itemsOffset)
            check(size >= 0L && size <= Int.MAX_VALUE) {
                "Native string list length is unsupported: $size"
            }
            if (size == 0L) {
                return emptyList()
            }
            check(!itemsPointer.isNullPointer()) {
                "Native string list has size=$size but a NULL items pointer"
            }
            val items = itemsPointer.reinterpret(Math.multiplyExact(size, ADDRESS.byteSize()))
            return List(size.toInt()) { index ->
                val item = items.getAtIndex(ADDRESS, index.toLong())
                item.readRequiredString("native string list item $index")
            }
        } finally {
            if (!itemsPointer.isNullPointer()) {
                if (size in 1..Int.MAX_VALUE.toLong()) {
                    val bytes = Math.multiplyExact(size, ADDRESS.byteSize())
                    val items = itemsPointer.reinterpret(bytes)
                    repeat(size.toInt()) { index ->
                        free(items.getAtIndex(ADDRESS, index.toLong()))
                    }
                }
                // If native reports an impossible size, the array itself is still safe to free,
                // but iterating an untrusted count to free its elements would read out of bounds.
                free(itemsPointer)
            }
            free(pointer)
        }
    }

    private fun free(pointer: MemorySegment) {
        if (!pointer.isNullPointer()) {
            runtime().bindings.free.invoke(pointer)
        }
    }

    private inline fun <T> checked(
        operation: String,
        invocation: (NativeBindings) -> T,
    ): T {
        val bindings = runtime().bindings
        val result = invocation(bindings)
        bindings.throwIfError(operation)
        return result
    }

    private fun runtime(): NativeRuntime = activeRuntime
        ?: error("MMKV is not initialized. Call initialize(rootDir) before using it.")
}

private fun MemorySegment.isNullPointer(): Boolean = address() == 0L

private fun MemorySegment.requireNativePointer(operation: String): MemorySegment {
    check(!isNullPointer()) { "$operation returned NULL" }
    return this
}

private fun MemorySegment.readNullableString(): String? =
    if (isNullPointer()) null else reinterpret(Long.MAX_VALUE).getString(0)

private fun MemorySegment.readRequiredString(operation: String): String =
    readNullableString() ?: error("$operation returned NULL")
