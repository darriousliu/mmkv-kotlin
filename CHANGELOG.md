# MMKV-Kotlin Change Log

- Date format: YYYY-MM-dd

## v1.6.0 / 2026-12-20

* Updated MMKV to 2.5.0 and Android Gradle Plugin to 9.5.3 (Kotlin 2.4.21, Gradle 9.9.2)
* Migrated Apple targets from CocoaPods to Kotlin Multiplatform's experimental
  Gradle SwiftPM import (`swiftPMDependencies`, resolving `https://github.com/Tencent/MMKV.git`
  from `2.5.0`) and removed `MMKV_Kotlin.podspec`
* Expanded the cross-platform `MMKV_KMP` API for MMKV 2.5.0 capabilities:
  * Added `MMKVConfig`, `MMKVRecoverStrategic`, `MMKVExpireDuration`, `MMKVMode.READ_ONLY`,
    `defaultMMKV(config)`, and `mmkvWithID(mmapId, config)` (including `rotateIVOnFirstWrite`,
    `aes256`, `expectedCapacity`, `enableKeyExpire`, `enableCompareBeforeSet`, `itemSizeLimit`,
    and `readOnly`)
  * Added key expiration APIs (`enableAutoKeyExpire`, `disableAutoKeyExpire`,
    `getExpireTimeForKey`, `allNonExpiredKeys`, `countNonExpiredKeys`, per-key expiring
    `set(..., expireDurationInSecond)` overloads) and `isReadOnly`
  * Extended the JVM `mmkvc` C ABI and Java 22 FFM bindings to expose all new configuration,
    expiration, and read-only operations
* Standardized read-only `set(key, null)` refusal across Android, Apple, and JVM
* Added cross-platform and platform-specific tests covering `getExpireTimeForKey`,
  expiration filtering, `rotateIVOnFirstWrite`, read-only write refusal, `.crc` suffix
  store ID collision rejection, and Apple `getObject` class compatibility validation
* Added `AGENTS.md` documenting repository invariants and the upstream MMKV upgrade workflow

## v1.5.3 / 2026-12-09

* Built the Linux JVM native library on Ubuntu 22.04 so it no longer requires
  GCC 13's `GLIBCXX_3.4.31`, restoring compatibility with Ubuntu 22.04 and
  Debian 12 (`glibc >= 2.35`, `GLIBCXX <= 3.4.30`)
* Added Linux `aarch64` native library support alongside `x86_64`, staged under
  `linux-<arch>/` and selected by `os.arch` at runtime
* Added a release ABI check verifying Linux shared library `GLIBC` and
  `GLIBCXX` requirements before publishing

## v1.5.2 / 2026-11-21

* Updated MMKV to 2.4.3, Kotlin to 2.4.21, Android Gradle Plugin to 9.5.2,
  and the Gradle wrapper to 9.9.2
* Ported the four-ABI Android build to MMKV 2.4.3 for local Maven publication
* Preserved embedded NUL characters in JVM string values and in UTF-8 values
  read on Android. The JVM binding now rejects keys containing NUL to prevent
  a key from addressing another entry with the same prefix
* Added regression coverage for the first write after reopening an Android
  store with key expiration enabled, encrypted JVM writes, backups to the
  source directory through an alternate path, and empty byte arrays

## v1.5.1 / 2026-07-31

* Based on `Kotlin 2.4.10` and `MMKV 2.4.1`
* Migrated the Kotlin Multiplatform Android target to AGP 9.1 and the
  `com.android.kotlin.multiplatform.library` plugin
* Added Xcode 27 build compatibility; the minimum deployment targets are now
  iOS 15 and macOS 12
* Fixed concurrent JVM native-library extraction and made the cache
  content-addressed and integrity-checked
* Reworked the JVM FFM/native binding ABI, memory ownership, error propagation,
  and shared MMKV handle lifecycle
* Built the macOS JVM native library as a self-contained Universal 2 artifact
* The private Android `com.tencent:mmkv:2.4.1` artifact can be built with
  `armeabi-v7a`, `arm64-v8a`, `x86`, and `x86_64`

## v1.3.1 / 2025-10-25

* Based on `Kotlin 2.2.21`, `MMKV 2.2.4`

## v1.3.0 / 2025-09-05

* Based on `Kotlin 2.2.10`, `MMKV 2.2.3`
* Deprecated all `takeXxx` functions, renamed to `getXxx` to avoid confusion ([issue#29](https://github.com/ctripcorp/mmkv-kotlin/issues/29))

## v1.2.18/ 2025-07-07

* Based on `Kotlin 2.2.0`, `MMKV 2.2.2`
* Fixed a bug of function `initilize()` ([issue#44](https://github.com/ctripcorp/mmkv-kotlin/issues/44))
* All overload versions of function `initialize` could pass `null` as their parameter `rootDir`

## v1.2.17/ 2025-04-23

* Based on `Kotlin 2.1.20`, `MMKV 2.1.0`

## v1.2.16/ 2025-02-06

* Based on `Kotlin 2.1.10`, `MMKV 2.0.2`

## v1.2.15/ 2024-12-06

* Based on `Kotlin 2.1.0`, `MMKV 2.0.0`

## v1.2.14/ 2024-08-31

* Fixed the function `MMKV_KMP.withOpen`
* Based on `Kotlin 2.0.20`, `MMKV 1.3.9`

## v1.2.13 / 2024-07-16

* Based on `Kotlin 1.9.24`, `MMKV 1.3.7`

## v1.2.12 / 2024-04-30

* Based on `Kotlin 1.9.23`, `MMKV 1.3.5`

## v1.2.11 / 2024-01-08

* Update Kotlin version to `1.9.22`

## v1.2.10 / 2023-11-28

* Update Kotlin version to `1.9.21` for fixing this [issue](https://youtrack.jetbrains.com/issue/KT-62515)

## v1.2.9 / 2023-11-24

* Based on `Kotlin 1.9.20`, `MMKV 1.3.2`

## v1.2.8 / 2023-08-28

* Based on `Kotlin 1.9.10`, `MMKV 1.3.1`

## v1.2.7 / 2023-06-09

* Based on `Kotlin 1.8.20`, `MMKV 1.2.16`

## v1.2.6 / 2023-03-10

* Based on `Kotlin 1.8.10`

* Android Gradle Plugin: 7.4.0 -> 7.3.1 (temporary)
* Android Build Tools: 33.0.1 -> 33.0.2

## v1.2.5 / 2023-01-23

### Update MMKV Version

* Based on `MMKV 1.2.15`

### Update Other Build Tools

* Android Gradle Plugin: 7.3.0 -> 7.4.0

* Android Build Tools: 33.0.0 -> 33.0.1

## v1.2.5-alpha01 / 2022-12-28

* Test Github Action Publishing

## v1.2.4 / 2022-10-14

### Update Kotlin Version

* Based on `Kotlin 1.7.20`

### Update Other Build Tools

* Gradle: 7.4.2 -> 7.5.1

* Android Gradle Plugin: 7.2.1 -> 7.3.0

* *com.gradle.enterprise*: 3.7 -> 3.11.2

* Android Target SDK API: 32 -> 33

* Android Build Tools: 32.0.0 -> 33.0.0

### Bug Fix

* Fix the bug about empty `NSData` convert to `ByteArray` ([PR#2](https://github.com/ctripcorp/mmkv-kotlin/pull/2))

## v1.2.2 / 2022-08-25

### Update MMKV Version

* Based on `MMKV 1.2.14`

## v1.2.1 / 2022-07-17

### Update Kotlin Version

* Based on `Kotlin 1.7.10`

### Update Other Build Tools

* Update Android Target SDK to API 32

## v1.2.0 / 2022-06-13

### Update Kotlin Version

* Based on `Kotlin 1.7.0`

## v1.1.1 / 2022-05-05

### macOS Support

* Add the macOS(x64/arm64) supported

## v1.1.0 / 2022-04-25

### Update Kotlin and MMKV Version

* Based on `Kotlin 1.6.21`, `MMKV 1.2.13`

### Name Fix

* Reamed the `MMKVModel` to `MMKVMode`

## v1.0.0 / 2022-04-19

### Initial Release

* Based on `Kotlin 1.6.10`, `MMKV 1.2.12`
