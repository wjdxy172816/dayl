---
name: dayl-build
description: dayl（极速Download）的构建、出包与单元测试角色：Gradle 任务、工具链约束、flavor/ABI 产物与验收命令。
whenToUse: 需要构建 APK、跑单元测试、新增依赖、调整 Gradle/AGP/Kotlin/KSP 配置或准备提交时加载。
---

# dayl-build — 构建与验收角色

> 本角色只写与机器无关的步骤；工具链路径、环境变量设置与盘符由 `AGENTS.local.md` / 环境变量提供。

## 环境前置

- 在仓库根目录执行 Gradle；确认 `JAVA_HOME`、`ANDROID_HOME`、`GRADLE_USER_HOME` 已按本机配置设置。
- Windows 用 `.\gradlew.bat`，POSIX 用 `./gradlew`。
- 不在仓库里写死盘符或默认工具链路径。

## 常用任务

- 构建：`:app:assembleFullDebug`（full）/ `:app:assembleBaseDebug`（base）。
- 单测：`:engine-api:test`。
- 提交前至少：`:app:assembleDebug` + `:engine-api:test`。
- 新增依赖前先确认版本在 Maven/Google 仓库真实存在。

## 工具链约束

- **AGP 9 内置 Kotlin**：模块里不能再应用 `org.jetbrains.kotlin.android`，否则构建直接失败；`kotlinOptions{}` 也要换成 `kotlin.compilerOptions{}`。
- **compileSdk 必须带 minor**：Compose 1.13 要求 `compileSdk 37.1`，写成 `compileSdk = 37` + `compileSdkMinor = 1`，否则报 `requires ... 37.1 or later`。
- **不要开 Gradle 工具链自动下载**：开启会下载 JDK 并在解压时被占用卡死；JDK 位置由本机环境提供。
- **kapt 不可用**：Hilt/Room 用 KSP。

## 产物与 flavor

- `full`：直链 + BT + 嗅探；`base`：仅直链，不含 libtorrent/HLS。
- 产物按 ABI 拆分：`app-<flavor>-<abi>-debug.apk`；真机装 `arm64-v8a`。
- `base` 包内没有 `libtorrent4j.so`，dex 里也搜不到 `BtEngine`/`HlsDownloader`，可用作 flavor 隔离的合规验证。
