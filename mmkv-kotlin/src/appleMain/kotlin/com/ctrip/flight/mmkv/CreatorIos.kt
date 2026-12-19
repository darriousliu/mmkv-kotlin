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

import kotlinx.cinterop.CValue
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.autoreleasepool
import kotlinx.cinterop.cValue
import platform.Foundation.NSData
import platform.Foundation.NSNumber
import platform.Foundation.numberWithBool
import swiftPMImport.io.github.darriousliu.mmkv.kotlin.MMKV
import swiftPMImport.io.github.darriousliu.mmkv.kotlin.MMKVConfig as NativeMMKVConfig
import swiftPMImport.io.github.darriousliu.mmkv.kotlin.MMKVOnErrorDiscard
import swiftPMImport.io.github.darriousliu.mmkv.kotlin.MMKVOnErrorNotSet
import swiftPMImport.io.github.darriousliu.mmkv.kotlin.MMKVOnErrorRecover

/**
 * MMKV create function iOS actual
 * @author yaqiao
 */

private fun String.asNSDataCryptKey(): NSData = encodeToByteArray().toNSData()

@OptIn(ExperimentalForeignApi::class)
actual fun defaultMMKV(): MMKV_KMP = MMKVImpl(
    MMKV.defaultMMKV() ?: throw IllegalStateException("MMKV.defaultMMKV returned null"),
)

@OptIn(ExperimentalForeignApi::class)
actual fun defaultMMKV(cryptKey: String): MMKV_KMP = MMKVImpl(
    MMKV.defaultMMKVWithCryptKey(cryptKey.asNSDataCryptKey())
        ?: throw IllegalStateException("MMKV.defaultMMKVWithCryptKey returned null"),
)

@OptIn(ExperimentalForeignApi::class)
actual fun defaultMMKV(config: MMKVConfig): MMKV_KMP = MMKVImpl(
    withNativeConfig(config) { nativeConfig ->
        MMKV.defaultMMKVWithConfig(nativeConfig)
            ?: throw IllegalStateException("MMKV.defaultMMKVWithConfig returned null")
    },
)

@OptIn(ExperimentalForeignApi::class)
actual fun mmkvWithID(
    mmapId: String,
    mode: MMKVMode,
    cryptKey: String?,
    rootPath: String?,
): MMKV_KMP = mmkvWithID(
    mmapId = mmapId,
    config = MMKVConfig(
        mode = mode,
        cryptKey = cryptKey,
        rootPath = rootPath,
    ),
)

@OptIn(ExperimentalForeignApi::class)
actual fun mmkvWithID(
    mmapId: String,
    config: MMKVConfig,
): MMKV_KMP = MMKVImpl(
    withNativeConfig(config) { nativeConfig ->
        MMKV.mmkvWithID(mmapId, config = nativeConfig)
            ?: throw IllegalStateException("MMKV.mmkvWithID returned null for '$mmapId'")
    },
)

@OptIn(ExperimentalForeignApi::class)
private inline fun <T> withNativeConfig(
    config: MMKVConfig,
    block: (CValue<NativeMMKVConfig>) -> T,
): T = autoreleasepool {
    val cryptKeyData = config.cryptKey?.takeIf(String::isNotEmpty)?.asNSDataCryptKey()
    val rootPathString = config.rootPath?.takeIf(String::isNotEmpty)
    val enableKeyExpireNumber = config.enableKeyExpire?.let { NSNumber.numberWithBool(it) }
    val effectiveMode = if (config.readOnly) {
        config.mode.rawValue or MMKVMode.READ_ONLY.rawValue
    } else {
        config.mode.rawValue
    }
    val nativeConfig = cValue<NativeMMKVConfig> {
        mode = effectiveMode
        aes256 = config.aes256
        cryptKey = cryptKeyData
        rootPath = rootPathString
        expectedCapacity = config.expectedCapacity.toULong()
        enableKeyExpire = enableKeyExpireNumber
        expiredInSeconds = config.expiredInSeconds
        enableCompareBeforeSet = config.enableCompareBeforeSet
        recover = when (config.recover) {
            null -> MMKVOnErrorNotSet
            MMKVRecoverStrategic.OnErrorDiscard -> MMKVOnErrorDiscard
            MMKVRecoverStrategic.OnErrorRecover -> MMKVOnErrorRecover
        }
        itemSizeLimit = config.itemSizeLimit
        rotateIVOnFirstWrite = config.rotateIVOnFirstWrite
    }
    block(nativeConfig)
}