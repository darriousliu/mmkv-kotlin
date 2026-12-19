# AGENTS.md

面向 AI 编码代理的 **MMKV-Kotlin** 仓库操作指南。本项目是 [Tencent/MMKV](https://github.com/Tencent/MMKV) 的 Kotlin Multiplatform 封装，支持 Android、iOS、macOS 以及 JVM 桌面端（macOS、Linux x86_64/aarch64、Windows x64）。

## 仓库结构

- `MMKV/`：Git 子模块，固定指向官方 `Tencent/MMKV` 发布 tag（`vX.Y.Z`）。用于为 JVM 原生桥接库（`mmkvc`）提供 C++ 核心源码，并作为升级时对比上游变更的基准。
- `mmkv-kotlin/`：主 KMP 库模块（`io.github.darriousliu:mmkv-kotlin`）。
  - `src/commonMain/`：公开 API，包含 `MMKV_KMP` 接口、`MMKVConfig`、`MMKVMode`、`MMKVLogLevel`、`MMKVRecoverStrategic`、`MMKVExpireDuration` 以及 `expect` 工厂与工具函数。
  - `src/androidMain/`：委托调用 Maven Central 上的 `com.tencent:mmkv` AAR。
  - `src/appleMain/`：通过 Kotlin Multiplatform 实验性 Gradle SwiftPM 集成（`swiftPMDependencies`，包名 `swiftPMImport.io.github.darriousliu.mmkv.kotlin`）调用 Tencent MMKV 的 Objective-C API。
  - `src/jvmMain/`：Java 22 Foreign Function & Memory（FFM）绑定（`NativeMMKV.kt`）、原生句柄共享租约管理（`MMKVImpl.kt`）以及带 SHA-256 校验的原生库解压加载器（`Initializer.jvm.kt`）。
  - `src/{common,androidDevice,apple,jvm}Test/`：跨平台公共测试与各平台专属测试。
- `jvm/native/`：共享 C ABI 桥接层（`include/mmkvc.h`、`src/mmkvc.cpp`）、CMake 构建模块（`cmake/MMKVC.cmake`）与符号导出清单（`exports/macos.txt`、`exports/linux.map`）。
- `jvm/{macos,linux,windows}/`：各桌面端原生库资源模块（`mmkv-kotlin-nativelib-{macos,linux,windows}`）。
- `.swiftpm-locks/`：由 Kotlin `swiftPMDependencies` 管理的 SwiftPM 锁定目录（其内部 `.gitignore` 会忽略 `swiftPMCheckout/`）。
- `.github/workflows/`：持续集成测试（`build.yml`）、Maven Central 标签发布（`publish.yml`）及 Linux ABI 校验脚本 `.github/scripts/check-linux-native-abi.sh`。

## 开发环境与验证命令

- **工具链要求**：JDK 22（由 `gradle/gradle-daemon-jvm.properties` 与 `jvmToolchain(22)` 约束）、CMake >= 3.20、带 Swift >= 6.2 的 Xcode（上游 `MMKV/Package.swift` 要求），以及用于运行 Android 设备测试的 Android SDK/模拟器。
- **构建 macOS 通用原生库（`arm64` + `x86_64`）**：
  ```sh
  ./gradlew :jvm:macos:processBuild
  ```
- **组装所有 KMP 产物与 Android 仪器测试 APK**：
  ```sh
  ./gradlew :mmkv-kotlin:assemble :mmkv-kotlin:assembleAndroidDeviceTest
  ```
- **运行各平台测试**：
  ```sh
  ./gradlew :mmkv-kotlin:jvmTest --stacktrace
  ./gradlew :mmkv-kotlin:macosArm64Test --stacktrace
  ./gradlew :mmkv-kotlin:iosSimulatorArm64Test --stacktrace
  ./gradlew :mmkv-kotlin:connectedAndroidDeviceTest --stacktrace
  ```
- **验证 SwiftPM 发布元数据**：
  ```sh
  ./gradlew :mmkv-kotlin:serializeSwiftPMDependenciesMetadata
  ```
- **验证 Linux 动态库 ABI 下限（在 Linux 上执行）**：
  ```sh
  bash .github/scripts/check-linux-native-abi.sh jvm/linux/build/native-resources/linux-*/libmmkvc.so
  ```

## 上游 MMKV 升级操作手册

当上游 `Tencent/MMKV` 发布新版本时，按以下步骤跟进：

1. **拉取并审查上游变更**：
   ```sh
   git -C MMKV fetch origin --tags
   git -C MMKV log --oneline <old-tag>..<new-tag>
   git -C MMKV show <new-tag>:CHANGELOG.md
   ```
   重点 diff `Core/`、`Android/MMKV/mmkv/src/main/`、`iOS/MMKV/MMKV/`、`Package.swift`、`Core/CMakeLists.txt`、`Core/core.vcxproj` 与 `KMP/`。
2. **修改代码前先确认上游产物可用**：
   - 确认 Maven Central 已发布 `com.tencent:mmkv:<new-ver>`。
   - 确认 `https://github.com/Tencent/MMKV.git` 存在对应 tag `v<new-ver>` 及有效的 `Package.swift`。
   - **不要重新引入 CocoaPods**（CocoaPods Trunk 已于 2026-12-02 永久只读，Apple 目标统一使用 Gradle `swiftPMDependencies`）。
3. **全面审计行为、安全、构建与 API 影响**：
   - 检查最低系统版本要求（`iosMinimumDeploymentTarget`、`macosMinimumDeploymentTarget`、`jvm/macos/CMakeLists.txt`、`jvm/macos/build.gradle.kts`、Android `minSdk`/`compileSdk`）。
   - 检查 `MMKV/Package.swift` 是否已在 iOS 平台声明 `.linkedFramework("UIKit", ...)`：若上游已补齐，验证是否可移除 `mmkv-kotlin/build.gradle.kts` 中 `dumpXcodebuildArgsIphone*` 的 `OTHER_LDFLAGS` 临时兼容。
   - 检查 `Core/CMakeLists.txt` 与 `Core/core.vcxproj` 是否有新增/删除的源文件或编译宏，确认是否影响 `jvm/native/cmake/MMKVC.cmake` 或 `jvm/windows/src/native-binding-windows.vcxproj`。
   - 逐条核对上游安全修复与行为变更（加密/IV、过期机制、只读模式、备份/恢复、NUL 处理、Store ID 校验、Apple 类解码校验），判断是否需要同步修复 `androidMain`、`appleMain`、`jvmMain`、`mmkvc.cpp` 或暴露新 API。
4. **更新子模块、版本目录与锁文件**：
   - 将 `MMKV` 子模块切换至官方发布 tag：`git -C MMKV checkout v<new-ver>`。
   - 更新 `gradle/libs.versions.toml` 中的 `mmkv`（按需更新 AGP/Kotlin），并在 `gradle.properties` 中递增项目 `version`。
   - 执行 SwiftPM 相关任务（如 `./gradlew :mmkv-kotlin:macosArm64Test`）刷新 `.swiftpm-locks/default/swiftImport/Package.resolved`，确认锁定的是精确的新版本与 commit。
5. **保持 C ABI 与符号导出同步（涉及 JVM 原生接口改动时）**：
   - 以下五处必须同步更新：
     1. `jvm/native/include/mmkvc.h`
     2. `jvm/native/src/mmkvc.cpp`
     3. `jvm/native/exports/macos.txt`（带前导 `_`，按字母排序）
     4. `jvm/native/exports/linux.map`（按字母排序）
     5. `mmkv-kotlin/src/jvmMain/kotlin/com/ctrip/flight/mmkv/NativeMMKV.kt`
6. **补充与更新测试**：
   - 更新 `MMKVKMMTest.kt` 和 `MMKVImplTest.kt` 中的 MMKV 版本断言。
   - 在 `commonTest/kotlin/com/ctrip/flight/mmkv/MMKVKMMTest.kt` 补充跨平台测试（由 `MMKVKMMTestAndroid.kt`、`MMKVKMMTestIos.kt`、`MMKVKMMTestJvm.kt` 调用），并为各平台相关的上游修复或新 API 补充平台回归测试。
7. **更新文档与 CI 并执行完整验证**：
   - 更新 `CHANGELOG.md`、`README.md`、`README_CN.md` 以及 `.github/workflows/publish.yml` 中的 tag 示例。
   - 完成后执行上方全部本地构建与测试命令验证通过。

## 架构不变量与硬性约束

- **子模块纯净性**：严禁在主分支提交指向私有、未推送或本地魔改 commit 的 `MMKV/` 子模块指针；CI 通过 `submodules: recursive` 直接从 `Tencent/MMKV` 检出。
- **SwiftPM cinterop 模块白名单**：`mmkv-kotlin/build.gradle.kts` 中必须保持 `discoverClangModulesImplicitly.set(false)` 并显式设置 `importedClangModules = setOf("MMKV")`，否则隐式扫描会尝试导入内部 `MMKVCoreOpenSSL` 并在 `openssl_md32_common.h` 报错。
- **内嵌 NUL 字节安全**：
  - JVM 的 `getString`/`setString`（含带过期时间的重载）必须走 `getByteArray`/`setByteArray`，禁止走 C 字符串接口，以保留值中内嵌的 `\u0000`。
  - Android 的 `getString` 优先按严格 UTF-8 解码 `decodeBytes`，仅在非法字节序列时回退到 `decodeString`（兼容历史 JNI Modified UTF-8）。
  - JVM 所有 key 参数必须经由 `Arena.allocateKey()` 传递，拒绝包含 `\u0000` 的 key。
- **C ABI 与 FFM 边界约束**：
  - `mmkvc.cpp` 的每个导出入口都必须用 `guarded` / `guarded_void` 包裹，禁止 C++ 异常跨越 `extern "C"`，错误统一通过 `mmkv_last_error()` 传回 Kotlin。
  - 所有由 `mmkvc` 堆分配并返回给调用方的指针都必须通过 `mmkv_free()` 释放（Windows 上 DLL 与宿主 CRT 堆隔离，此约束为硬要求）。
  - 跨 FFM 边界优先传递扁平标量参数，避免传递 C 结构体导致不同平台/编译器的对齐与 padding 漂移。
  - `mmkvc.cpp` 需同时在 Clang/GCC（`-Wall -Wextra -Wpedantic -Wconversion -Wsign-conversion`）与 MSVC（`/W4 /permissive- /utf-8`，CI 在 `windows-2025` 构建）下零警告编译。
- **只读模式三端一致**：当 `isReadOnly` 为 `true` 时，对可空类型调用 `set(key, null)`（`Set<String>?`、Android `Parcelable?`、Apple `NSObject?` 及对应过期重载）必须返回 `false` 且不修改数据，避免上游空值删除分支错误返回 `true`。
- **JVM 原生句柄生命周期**：所有 JVM 侧 MMKV 指针必须通过 `NativeHandleRegistry` 获取与释放，确保别名共享句柄直到最后一个租约关闭才销毁，并使工厂创建与最终 `close()` 线性化。
- **Linux ABI 兼容下限**：发布的 Linux 动态库在 `ubuntu-22.04` / `ubuntu-22.04-arm` 构建，必须满足 `GLIBC <= 2.35` 且 `GLIBCXX <= 3.4.30`。

## 提交与发布规范

- 提交信息遵循 Conventional Commits（参考仓库历史风格，如 `feat(release): 升级至 1.6.0 并适配 MMKV 2.5.0`、`feat(jvm): ...`、`fix(...): ...`、`test(ci): ...`、`chore(release): ...`）。
- 推送版本 tag `vX.Y.Z` 会触发 `.github/workflows/publish.yml` 将 `:mmkv-kotlin` 与 `:jvm:{linux,macos,windows}` 发布至 Maven Central；除非用户明确要求，不要创建 tag 或推送到远程仓库。
