package com.ctrip.flight.mmkv

actual fun defaultMMKV(): MMKV_KMP {
    return NativeMMKV.defaultMMKV(MMKVMode.SINGLE_PROCESS.rawValue, null)
}

actual fun defaultMMKV(cryptKey: String): MMKV_KMP {
    return NativeMMKV.defaultMMKV(MMKVMode.SINGLE_PROCESS.rawValue, cryptKey)
}

actual fun defaultMMKV(config: MMKVConfig): MMKV_KMP {
    return NativeMMKV.defaultMMKV(config)
}

actual fun mmkvWithID(
    mmapId: String,
    mode: MMKVMode,
    cryptKey: String?,
    rootPath: String?
): MMKV_KMP {
    return NativeMMKV.mmkvWithID(mmapId, mode.rawValue, cryptKey, rootPath)
}

actual fun mmkvWithID(
    mmapId: String,
    config: MMKVConfig,
): MMKV_KMP {
    return NativeMMKV.mmkvWithID(mmapId, config)
}
