# MMKV for Kotlin Multiplatform

MMKV-Kotlin 是对 [MMKV](https://github.com/Tencent/MMKV) 到 Kotlin Multiplatform 的移植。当前支持 Android、iOS、macOS 与 JVM 桌面端。

## 使用指南

### 在 Gradle 中使用 Maven 安装引入

**Kotlin Multiplatform Common (kts):**

```kotlin
dependencies { 
    implementation("io.github.darriousliu:mmkv-kotlin:1.6.0")
}
```

当前源码使用 Kotlin 2.4.21、Android Gradle Plugin 9.5.3 和 MMKV 2.5.0 构建
MMKV-Kotlin 1.6.0。Apple 平台最低支持 iOS 15 和 macOS 12。

Android 默认依赖 Maven Central 上官方发布的 `com.tencent:mmkv:2.5.0`。

**支持 iOS/macOS 的 Kotlin Multiplatform:**

从 `1.6.0` 起，Apple 目标已从 CocoaPods 迁移至 Kotlin Multiplatform 实验性的
Gradle SwiftPM 导入功能（`swiftPMDependencies`），通过 Swift Package Manager
引入 [MMKV](https://github.com/Tencent/MMKV)（`2.5.0+`）。如果你的 KMP 工程导出
Apple framework 供 Xcode 工程使用，请集成生成的 SwiftPM linkage package（或在
Xcode 中通过 Swift Package Manager 添加 `https://github.com/Tencent/MMKV.git`，
参考[这里](https://github.com/Tencent/MMKV/wiki/iOS_setup_cn)）。

> 注意：上游 MMKV 2.5.0 的 `Package.swift` 在 iOS 上使用了 `UIApplication`，但未在
> `linkerSettings` 中声明 `.linkedFramework("UIKit")`。若在 KMP 的 `swiftPMDependencies`
> 构建 iOS 目标时遇到 `UIApplication` 未定义符号错误，请在 `dumpXcodebuildArgsIphone*`
> 任务中追加 `OTHER_LDFLAGS=$(inherited) -framework UIKit`（参见 `mmkv-kotlin/build.gradle.kts`）。

**纯 Android 平台（kts）：**

```kotlin
dependencies { 
    implementation("io.github.darriousliu:mmkv-kotlin-android:1.6.0")
}
```

**Kotlin/Native on macOS：**

```kotlin
dependencies { 
    // Intel 芯片
    implementation("io.github.darriousliu:mmkv-kotlin-macosx64:1.6.0")
    
    // Apple Silicon
    implementation("io.github.darriousliu:mmkv-kotlin-macosarm64:1.6.0")
}
```
Kotlin Multiplatform 的 `swiftPMDependencies` 会自动向 Apple 目标传递 `MMKV` 的
SwiftPM 依赖。如果需要在自定义 KMP 模块中直接声明 `MMKV` 的 `swiftPMDependencies`，
建议显式指定 `MMKV` Clang 模块以避免 cinterop 扫描内部 OpenSSL 头文件：

```kotlin
kotlin {
    swiftPMDependencies {
        iosMinimumDeploymentTarget.set("15.0")
        macosMinimumDeploymentTarget.set("12.0")
        discoverClangModulesImplicitly.set(false)
        swiftPackage(
            url = url("https://github.com/Tencent/MMKV.git"),
            version = from("2.5.0"),
            products = listOf(
                product(
                    name = "MMKV",
                    importedClangModules = setOf("MMKV"),
                ),
            ),
        )
    }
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
            implementation("io.github.darriousliu:mmkv-kotlin:1.6.0")
        }
        jvmMain.dependencies {
            // 按实际运行平台只选择一个。
            implementation("io.github.darriousliu:mmkv-kotlin-nativelib-macos:1.6.0")
            // implementation("io.github.darriousliu:mmkv-kotlin-nativelib-linux:1.6.0")
            // implementation("io.github.darriousliu:mmkv-kotlin-nativelib-windows:1.6.0")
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

Linux 产物同时包含 x86-64 和 aarch64 动态库，运行时按 `os.arch` 选择。
支持 Ubuntu 22.04、Debian 12 及更新的发行版（glibc 2.35 及以上，
GCC 12 及以上的 libstdc++）。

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

- **配置、键过期与首次写入 IV 轮换（`MMKVConfig`）：**

```kotlin
import com.ctrip.flight.mmkv.MMKVConfig
import com.ctrip.flight.mmkv.MMKVExpireDuration
import com.ctrip.flight.mmkv.mmkvWithID

val kv = mmkvWithID(
    "SecureStore",
    MMKVConfig(
        cryptKey = "my-secret-key",
        aes256 = false,
        enableKeyExpire = true,
        expiredInSeconds = MMKVExpireDuration.IN_HOUR,
        rotateIVOnFirstWrite = true,
    ),
)

kv.set("token", "abc", MMKVExpireDuration.IN_MINUTE)
val expireAtUnixSeconds: UInt = kv.getExpireTimeForKey("token")
val activeKeys: List<String> = kv.allNonExpiredKeys()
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
