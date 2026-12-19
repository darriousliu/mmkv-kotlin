/*
 * Copyright (C) 2026 Ctrip.com.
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

/**
 * All-in-one configuration for opening or creating an MMKV instance.
 *
 * Note: Encryption (AES-CFB) only protects against unauthorized data reading (confidentiality),
 * not against intentional tampering, corruption, or rollback by someone with write access to
 * the storage files.
 *
 * @property mode Process access mode ([MMKVMode.SINGLE_PROCESS], [MMKVMode.MULTI_PROCESS],
 *   or [MMKVMode.READ_ONLY]).
 * @property cryptKey Optional encryption key (up to 16 bytes for AES-128, or 32 bytes when
 *   [aes256] is true).
 * @property aes256 Use AES-256 key length instead of AES-128 when [cryptKey] is set.
 * @property rootPath Optional custom directory for the store; null uses the initialized root dir.
 * @property expectedCapacity Initial file size hint in bytes (0 uses MMKV's default page size).
 * @property enableKeyExpire Explicitly enables (`true`) or disables (`false`) key expiration on
 *   open, or leaves the store's existing expiration setting untouched (`null`).
 * @property expiredInSeconds Default expiration duration in seconds when [enableKeyExpire] is
 *   `true` ([MMKVExpireDuration.NEVER] means keys do not expire unless given a per-key duration).
 * @property enableCompareBeforeSet Skip writes when the stored value is unchanged. Disabled
 *   automatically by MMKV when encryption or key expiration is enabled.
 * @property recover Optional per-instance recovery strategy; `null` falls back to MMKV's handler.
 * @property itemSizeLimit Maximum allowed size in bytes for a single key-value entry (`0u` = no limit).
 * @property rotateIVOnFirstWrite Opt-in IV rotation for encrypted stores: rewrites the store with
 *   a fresh IV on the first write after each load (triggers a full rewrite on first write).
 * @property readOnly Opens the store in read-only mode (may be combined with [MMKVMode.MULTI_PROCESS]).
 */
data class MMKVConfig(
    val mode: MMKVMode = MMKVMode.SINGLE_PROCESS,
    val cryptKey: String? = null,
    val aes256: Boolean = false,
    val rootPath: String? = null,
    val expectedCapacity: Long = 0L,
    val enableKeyExpire: Boolean? = null,
    val expiredInSeconds: UInt = MMKVExpireDuration.NEVER,
    val enableCompareBeforeSet: Boolean = false,
    val recover: MMKVRecoverStrategic? = null,
    val itemSizeLimit: UInt = 0u,
    val rotateIVOnFirstWrite: Boolean = false,
    val readOnly: Boolean = false,
) {
    init {
        require(expectedCapacity >= 0L) {
            "expectedCapacity must be non-negative: $expectedCapacity"
        }
    }
}
