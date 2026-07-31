# MMKV for Kotlin Multiplatform

MMKV-Kotlin 是对 [MMKV](https://github.com/Tencent/MMKV) 到 Kotlin Multiplatform 的移植。当前支持 Android、iOS、macOS 与 JVM 桌面端。

## 使用指南

### 在 Gradle 中使用 Maven 安装引入

**Kotlin Multiplatform Common (kts):**

```kotlin
dependencies { 
    implementation("io.github.darriousliu:mmkv-kotlin:1.5.1")
}
```

1.5.1 基于 `Kotlin 2.4.10` 与 `MMKV 2.4.1`。Apple 平台最低版本为
iOS 15 与 macOS 12。

使用本地发布的 1.5.1 时，请把 `mavenLocal()` 放在远程仓库之前。Android
也会因此优先解析本地构建、包含 32 位 ABI 的 `com.tencent:mmkv:2.4.1`。

**支持 iOS/macOS 的 Kotlin Multiplatform:**

如果你的 Kotlin Multiplatform 支持 iOS 或者 macOS，并且它会被构建为一个 Apple framework 供一个 Xcode 工程消费。那么你需要在你的 Xcode
工程中安装 [MMKV](https://github.com/Tencent/MMKV)，请参考[这里](https://github.com/Tencent/MMKV/wiki/iOS_setup_cn)。

**纯 Android 平台（kts）：**

```kotlin
dependencies { 
    implementation("io.github.darriousliu:mmkv-kotlin-android:1.5.1")
}
```

**Kotlin/Native on macOS：**

```kotlin
dependencies { 
    // Intel 芯片
    implementation("io.github.darriousliu:mmkv-kotlin-macosx64:1.5.1")
    
    // Apple Silicon
    implementation("io.github.darriousliu:mmkv-kotlin-macosarm64:1.5.1")
}
```
注意，如果你的工程为 macOS 的 Kotlin/Native 可执行程序工程，或者它直接向一个 iOS 应用程序工程提供 framework，那么您需要手动在工程中添加对 MMKV 的依赖，并可能需要添加对 MMKV 及 MMKVCore 的 `linkerOpts`：

```kotlin
kotlin {
    macosX64 {
        binaries {
            // ......
            all {
              val moduleName = "mmkv_operator"
              val mmkvPath = "${buildDir.absolutePath}/cocoapods/synthetic/OSX/$moduleName/build/Release/MMKV"
              val mmkvCorePath = "${buildDir.absolutePath}/cocoapods/synthetic/OSX/$moduleName//build/Release/MMKVCore"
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
            version = "2.4.1"
            moduleName = "MMKV"
        }
    }
    // ......
}
```

**JVM 桌面端：**

JVM binding 使用 Java 22 Foreign Function & Memory API。除根 KMP 依赖外，
还需要为运行平台添加一个原生资源工件：

```kotlin
kotlin {
    jvm()
    sourceSets {
        commonMain.dependencies {
            implementation("io.github.darriousliu:mmkv-kotlin:1.5.1")
        }
        jvmMain.dependencies {
            // 按实际运行平台只选择一个。
            implementation("io.github.darriousliu:mmkv-kotlin-nativelib-macos:1.5.1")
            // implementation("io.github.darriousliu:mmkv-kotlin-nativelib-linux:1.5.1")
            // implementation("io.github.darriousliu:mmkv-kotlin-nativelib-windows:1.5.1")
        }
    }
}
```

启动 JVM 时添加 `--enable-native-access=ALL-UNNAMED`。进程内初始化一次即可；
使用相同参数重复初始化是安全的：

```kotlin
initialize(rootDir = "/absolute/path/to/mmkv")
val kv = defaultMMKV()
```

默认 loader 会校验动态库 SHA-256，并通过跨进程文件锁将其发布到
`~/.cache/mmkv-kotlin` 下的内容寻址路径。

### 初始化与配置根目录

可在 App 或进程启动时初始化 MMKV。由于 [MMKV-Android](https://github.com/Tencent/MMKV/tree/master/Android/MMKV) 的初始化 API 依赖 [Context](https://developer.android.com/reference/android/content/Context)，因此 Android 与 iOS 平台初始化 API 有所不同。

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

当然，您也可以在您的 Android 或 iOS app 工程中调用 [MMKV-Android](https://github.com/Tencent/MMKV/tree/master/Android/MMKV)（Java）或 [MMKV-iOS](https://github.com/Tencent/MMKV/tree/master/iOS)（Objective-C）的初始化 API 完成初始化。

### CRUD 操作

- MMKV 提供一个**全局的实例**，可以直接使用：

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

- **删除 & 判断键是否存在：**

```kotlin
kv.removeValueForKey("Boolean")
println("Boolean: ${kv.getBoolean("Boolean")}")

kv.removeValuesForKeys(listOf("Int", "Long"))
println("allKeys: ${kv.allKeys()}")

val hasBoolean = kv.containsKey("Boolean")
```

- 如果不同业务需要**区别存储**，也可以单独创建自己的实例：

```kotlin
import com.ctrip.flight.mmkv.mmkvWithID
...
val kvWithMyId = mmkvWithID("MyID")
kvWithMyId.set("Boolean", true)
```

- 如果业务需要**多进程访问**，那么在初始化的时候加上标志位 `MMKVMode.MULTI_PROCESS`：

```kotlin
import com.ctrip.flight.mmkv.mmkvWithID
import com.ctrip.flight.mmkv.MMKVMode

...
val kvMultiProcess = mmkvWithID("InterProcessKV", MMKVMode.MULTI_PROCESS)
kvMultiProcess.set("Boolean", true)
```

## 支持的数据类型

* 在 Kotlin Multiplatform common source set 中支持以下 Kotlin 类型：
  * `Boolean、Int、Long、Float、Double、String、UInt、ULong、ByteArray、Set<String>`
 

* 在 Android source set 中额外支持以下类型：
  * `Parcelable 的实现者`


* 在 Apple source set 中额外支持以下类型：
  * `NSDate 以及 NSCoding 协议的实现者`


## 注意
 
- MMKV-Kotlin 暂时不支持从 SharedPreferences 与 NSUserDefaults 中迁移旧数据。

## 开源许可

本项目于 [Apache License, Version 2.0](https://www.apache.org/licenses/LICENSE-2.0) 协议下开源。

查看 [LICENSE](LICENSE.txt) 获取更多信息。
