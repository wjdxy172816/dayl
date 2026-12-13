# dayl（极速Download）

Android 本地下载工具，支持三类下载方式：

| 能力 | 引擎 | 状态 |
|---|---|---|
| 直链 / HTTP(S) | `:engine-http` | 骨架已就位，M1 实现 |
| 种子 / 磁力 | `:engine-torrent`（M2） | 未开始 |
| 网页视频嗅探 | `:engine-sniff`（M3） | 未开始 |

## 环境要求

- JDK 21（本机 `D:\jdk\jdk-21`）
- Android SDK：platform `android-37.1`、build-tools 36.0.0
- Gradle Wrapper 9.9.4（自动下载）

## 构建

```bash
# 调试包
gradlew.bat :app:assembleDebug

# 单元测试
gradlew.bat :engine-api:test

# 完整检查
gradlew.bat check
```

> Windows 下如遇工具链下载失败，工程已在 `gradle.properties` 固定本机 JDK 路径
> （`org.gradle.java.installations.paths`），不要打开 auto-download。

## 模块

```
:app            壳：Application、MainActivity、装配容器
:core           设计系统（Theme）、后续放数据库/存储/网络
:engine-api     统一 DownloadEngine 接口、模型、错误码、LinkDetector（纯 JVM 可单测）
:engine-http    HTTP 分片引擎（M1）
```

后续按里程碑增加 `:engine-torrent`、`:engine-sniff`。

## 关键约定

- **状态机**：`WAITING → DOWNLOADING → VERIFYING → COMPLETED`，另有 `PAUSED`、`WAITING_NETWORK`、`FAILED`；只有领域层/调度层能改状态。
- **错误码**：`ErrorCode` 枚举，UI 按码出文案，不直接展示异常。
- **引擎接口**：调度层只依赖 `DownloadEngine`，新增引擎不改调用方。
- **合规**：不内置资源入口、不做 DRM 绕过、不自动爬取站点；`full` 能力（BT / 完整嗅探）走侧载分发。

## 构建版本

| 组件 | 版本 |
|---|---|
| AGP | 9.5.3（内置 Kotlin 2.2.10，**不要**再加 kotlin-android 插件） |
| Gradle | 9.9.4 |
| compileSdk | 37 + `compileSdkMinor` 1（Compose 1.13 要求 ≥ 37.1） |
| targetSdk / minSdk | 36 / 26 |
| Compose BOM | 2026.12.00 |