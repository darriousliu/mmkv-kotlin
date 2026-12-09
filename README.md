# MMKV for Kotlin Multiplatform

中文版本请参看[这里](README_CN.md)

MMKV-Kotlin is a porting of [MMKV](https://github.com/Tencent/MMKV) to Kotlin Multiplatform. Android, iOS, macOS, and JVM Desktop are supported.

## Tutorial

### Installation Via Maven in Gradle

**Kotlin Multiplatform Common (kts):**

```kotlin
dependencies {     
    implementation("io.github.darriousliu:mmkv-kotlin:1.5.3")
}
```

This checkout builds MMKV-Kotlin 1.5.3 with Kotlin 2.4.21, Android Gradle Plugin
9.5.2, and MMKV 2.4.3. Its minimum Apple deployment targets are iOS 15 and macOS 12.

Android depends on the official `com.tencent:mmkv:2.4.3` by default. To include
`armeabi-v7a` and `x86` alongside `arm64-v8a` and `x86_64`, use a local MMKV
checkout with the four-ABI changes applied. Publish it under the same coordinate
by running the following from the repository root.

```sh
cd MMKV/Android/MMKV
./gradlew :mmkv:publishToMavenLocal -PVERSION_NAME_PREFIX=2.4.3
```

The version override selects `2.4.3` for this publication. The custom build
defaults to `2.4.3-32-support`. To use the local AAR and a locally published
MMKV-Kotlin 1.5.3, place `mavenLocal()` before remote repositories in the
consuming project's `dependencyResolutionManagement.repositories`.

**Kotlin Multiplatform for iOS/macOS applications:**

If your Kotlin Multiplatform project supports iOS or macOS, and it would be built to an Apple framework that will be
consumed by an Xcode project. You need to install [MMKV](https://github.com/Tencent/MMKV) into your Xcode project, please refer [that](https://github.com/Tencent/MMKV/wiki/iOS_setup).

**Pure Android platform (kts):**

```kotlin
dependencies {     
    implementation("io.github.darriousliu:mmkv-kotlin-android:1.5.3")
}
```

**Kotlin/Native on macOS：**

```kotlin
dependencies { 
    // Intel Chip
    implementation("io.github.darriousliu:mmkv-kotlin-macosx64:1.5.3")
    
    // Apple Silicon
    implementation("io.github.darriousliu:mmkv-kotlin-macosarm64:1.5.3")
}
```
If your project builds a macOS executable or directly supplies a framework to an iOS app, add the MMKV pod. If you also need to pass MMKV and MMKVCore to the linker, this macOS example uses the default Debug CocoaPods build:

```kotlin
kotlin {
    macosX64 {
        binaries {
            // ......
            all {
                val podProducts = project.layout.buildDirectory.dir("cocoapods/synthetic/macos/build/Debug").get().asFile
                val mmkvPath = podProducts.resolve("MMKV").absolutePath
                val mmkvCorePath = podProducts.resolve("MMKVCore").absolutePath
                linkerOpts += listOf(
                    "-F$mmkvPath",
                    "-rpath", mmkvPath,
                    "-framework", "MMKV",
                    "-F$mmkvCorePath",
                    "-rpath", mmkvCorePath,
                    "-framework", "MMKVCore"
                )
            }
        }
    }
    cocoapods {
        // ......
        pod(name = "MMKV") {
            version = "2.4.3"
            moduleName = "MMKV"
        }
    }
    // ......
}
```

**JVM Desktop:**

The JVM binding uses the Java 22 Foreign Function & Memory API. Add the
platform native resource artifact alongside the root KMP dependency:

```kotlin
kotlin {
    jvm()
    sourceSets {
        commonMain.dependencies {
            implementation("io.github.darriousliu:mmkv-kotlin:1.5.3")
        }
        jvmMain.dependencies {
            // Select exactly one for the host that will run the application.
            implementation("io.github.darriousliu:mmkv-kotlin-nativelib-macos:1.5.3")
            // implementation("io.github.darriousliu:mmkv-kotlin-nativelib-linux:1.5.3")
            // implementation("io.github.darriousliu:mmkv-kotlin-nativelib-windows:1.5.3")
        }
    }
}
```

Launch the JVM with `--enable-native-access=ALL-UNNAMED`. Initialize the
process-wide runtime once (repeating the same configuration is safe):

```kotlin
initialize(rootDir = "/absolute/path/to/mmkv")
val kv = defaultMMKV()
```

The default loader verifies the bundled library SHA-256 and extracts it under a
cross-process lock to a content-addressed path in `~/.cache/mmkv-kotlin`.

The Linux artifact bundles x86-64 and aarch64 libraries and selects one by
`os.arch`. It runs on Ubuntu 22.04, Debian 12 or newer distributions (glibc
2.35 and GCC 12's libstdc++ or newer).

### Initialization and Configure Root Path

You can initialize MMKV when your app or the process initialization. [MMKV-Android](https://github.com/Tencent/MMKV/tree/master/Android/MMKV) initialization API depends on [Context](https://developer.android.com/reference/android/content/Context). So, Android's initialization API is different with iOS.

Android:

```kotlin
import com.ctrip.flight.mmkv.initialize

// In Android source set
fun initializeMMKV(context: Context) {
    val rootDir = initialize(context)
    Log.d("MMKV Path", rootDir)
}
```

iOS:

```kotlin
import com.ctrip.flight.mmkv.initialize

// In iOS source set
fun initializeMMKV(rootDir: String) {
    initialize(rootDir)
    println("MMKV Path: $rootDir")
}
```

You also could call [MMKV-Android](https://github.com/Tencent/MMKV/tree/master/Android/MMKV) (Java) or [MMKV-iOS](https://github.com/Tencent/MMKV/tree/master/iOS) (Objective-C) initialization API in your Android or iOS app project.

### CRUD Operations

- MMKV has a **global instance**, you can use it directly:

```kotlin
import com.ctrip.flight.mmkv.defaultMMKV

fun demo() {
    val kv = defaultMMKV()

    kv.set("Boolean", true)
    println("Boolean: ${kv.getBoolean("Boolean")}")

    kv.set("Int", Int.MIN_VALUE)
    println("Int: ${kv.getInt("Int")}")

    kv.set("Long", Long.MAX_VALUE)
    println("Long: ${kv.getLong("Long")}")

    kv.set("Float", -3.14f)
    println("Float: ${kv.getFloat("Float")}")

    kv.set("Double", Double.MIN_VALUE)
    println("Double: ${kv.getDouble("Double")}")

    kv.set("String", "Hello from mmkv")
    println("String: ${kv.getString("String")}")

    val bytes = byteArrayOf(
        'm'.code.toByte(), 
        'm'.code.toByte(), 
        'k'.code.toByte(), 
        'v'.code.toByte(),
    )
    kv.set("ByteArray", bytes)
    println("ByteArray: ${kv.getByteArray("ByteArray")?.toString()}")
}
```

- **Deleting & Judging (Whether the key is existed):**

```kotlin
kv.removeValueForKey("Boolean")
println("Boolean: ${kv.getBoolean("Boolean")}")

kv.removeValuesForKeys(listOf("Int", "Long"))
println("allKeys: ${kv.allKeys()}")

val hasBoolean = kv.containsKey("Boolean")
```

- If a different modules/logics need **isolated storage**, you can also create your own MMKV instance separately:

```kotlin
import com.ctrip.flight.mmkv.mmkvWithID
...
val kvWithMyId = mmkvWithID("MyID")
kvWithMyId.set("Boolean", true)
```

- If **multi-process accessing** is needed, you can set `MMKVMode.MULTI_PROCESS` when MMKV initialization:

```kotlin
import com.ctrip.flight.mmkv.mmkvWithID
import com.ctrip.flight.mmkv.MMKVMode

...
val kvMultiProcess = mmkvWithID("InterProcessKV", MMKVMode.MULTI_PROCESS)
kvMultiProcess.set("Boolean", true)
```

## Supported Types

* Supported Kotlin types in Kotlin Multiplatform common source set：
  * `Boolean, Int, Long, Float, Double, String, UInt, ULong, ByteArray, Set<String>`
 

* The following types are additionally supported in the Android source set:
  * `Any class that implements Parcelable`


* The following types are additionally supported in the Apple source set:
  * `NSDate and any class that implements NSCoding protocol`


## Note
 
- MMKV-Kotlin currently does not support migrating old data from SharedPreferences and NSUserDefaults.

## License

Distributed under the [Apache License, Version 2.0](https://www.apache.org/licenses/LICENSE-2.0).

See [LICENSE](LICENSE.txt) for more information.
