# AGENTS.md — dayl 项目环境与协作约定

## 硬规则

1. **编译环境全部放 D 盘，不往 C 盘写**（SDK / JDK / NDK / Gradle 缓存 / AVD / IDE 索引都不例外）。
2. 构建脚本里显式设置环境变量，不依赖终端继承。
3. 不可逆操作（删仓库、强推、改签名配置）先问人。

## 环境清单（2026-12-13 核实）

| 组件             | 路径                      | 说明                                                              |
| ---------------- | ------------------------- | ----------------------------------------------------------------- |
| JDK 21           | `D:\jdk\jdk-21`           | Temurin 21.0.13.1 LTS，`JAVA_HOME`                                |
| Android SDK      | `D:\Sdk`                  | platform 37.1 / 37.0、build-tools 36.0.0、platform-tools 37.0.3   |
| NDK r28c         | `D:\ndk\android-ndk-r28c` | 版本 28.2.13676358；`D:\Sdk\ndk\28.2.13676358` 是指向它的目录联接 |
| Gradle 安装      | `D:\gradle\gradle-9.9.4`  | 命令行用这个，不依赖 PATH                                         |
| Gradle 用户目录  | `D:\gradle`               | `GRADLE_USER_HOME`，含 `caches/` `wrapper/` `daemon/`             |
| Android Studio   | `D:\AndroidStudio`        | 2026.2.3，自带 JBR 25                                             |
| Studio 缓存/索引 | `D:\AndroidStudioData`    | `bin/idea.properties` 已指向这里                                  |
| 模拟器 AVD       | `D:\Android\avd`          | `ANDROID_AVD_HOME`；AVD 名 `Medium_Phone_API_37.0`                |
| 项目             | `D:\project\dayl`         | 远端 github.com/wjdxy172816/dayl                                  |

## 构建

```powershell
$env:JAVA_HOME      = 'D:\jdk\jdk-21'
$env:ANDROID_HOME   = 'D:\Sdk'
$env:GRADLE_USER_HOME = 'D:\gradle'
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :engine-api:test
```

## 已知坑（都踩过）

- **AGP 9.5 内置 Kotlin**：模块里不能再应用 `org.jetbrains.kotlin.android`，否则构建直接失败；`kotlinOptions{}` 也要换成 `kotlin.compilerOptions{}`。
- **compileSdk 必须带 minor**：Compose 1.13 要求 `compileSdk 37.1`，写成 `compileSdk = 37` + `compileSdkMinor = 1`，否则报 `requires ... 37.1 or later`。
- **不要开 Gradle 工具链自动下载**：`gradle.properties` 已关闭并指向本机 JDK；开启会去下 JDK 25 并在解压时被占用卡死。
- **kapt 不可用**：Hilt/Room 用 KSP。
- `local.properties` 里 `sdk.dir=D:\Sdk`，该文件不进 Git。
- 模拟器必须带 `ANDROID_AVD_HOME=D:\Android\avd` 启动。
- 本机无管理员权限：机器级环境变量需用户手动改。

## 验收

- 提交前至少跑：`:app:assembleDebug` + `:engine-api:test`。
- 新增依赖前先确认版本在 Maven/Google 仓库真实存在。
- 构建产物只出现在 `D:\project\dayl\**\build` 与 `D:\gradle`，C 盘不应有新增大文件。

## 真机联调（踩过的坑）

- **不要用 `adb shell input text` 往手机输入框打字**：中文输入法（搜狗/Gboard 拼音）会把 ASCII 转成拼音。用 VIEW intent 直接发链接：
  `adb shell am start -n com.dayl.app/.MainActivity -d "https://..."`。
- **`adb reverse` 在部分 Windows + USB 组合下不通**，本机测试服务器还会被防火墙拦截；做真实下载验证优先用公网镜像（清华 TUNA 的 `ubuntu-releases/.../SHA256SUMS`、`.zsync` 可用；ISO 路径返回 403）。
- 测试期间保持屏幕常亮：`adb shell svc power stayon true`，否则截图是黑的。
- 完成下载后文件会迁到系统下载目录 `/sdcard/Download/`（同名自动加 `(1)`）。

## 构建与安装（2026-12 起）

- 两个 flavor：`full`（直链+BT+嗅探）、`base`（仅直链，不含 libtorrent/HLS）。
- 构建：`gradlew :app:assembleFullDebug` / `:app:assembleBaseDebug`。
- 产物按 ABI 拆分：`app-<flavor>-<abi>-debug.apk`；真机装 `arm64-v8a`。
- `base` 包内没有 `libtorrent4j.so`，dex 里也搜不到 `BtEngine`/`HlsDownloader`（可用作合规验证）。

## 站点解析（native）测试注意

- 国内站点必须直连：系统 VPN（tun 模式）会让接口返回 -404/412；测试前用 `adb shell am force-stop <VPN 包名>` 停 VPN，测完用 `monkey -p <VPN 包名> -c android.intent.category.LAUNCHER 1` 恢复。
- 海外站点必须开 VPN：`visitorData` 等接口和媒体清单域名都需要代理。
- 参考基准：国内 `BV1GJ411x7h7` → 26.3 MB / 212s；海外 `shorts/<视频 ID>` → 10.2 MB / 15.6s。
- 文档里只保留路径/ID，不写具体主机地址；需要复现时由执行者按上述规则自行补全。

# 项目协作规则（OpenSpec）

## 方法与边界

- 本仓库以 OpenSpec 作为唯一的需求、规格与任务规划系统。
- 本仓库不使用 Spec Kit。
- 导入的 `superpowers-*` 技能只用于代码质量和验证。不要启用、模拟或另行创建 Superpowers 的 brainstorming、writing-plans、subagent-driven-development、using-git-worktrees、finishing-a-development-branch 等规划或编排流程。

## 计划与执行

- 收到功能、行为变更或"接下来做什么"的问题时，先加载并遵循 `openspec` 路由技能或对应的具体技能。
- `openspec/` 中的 proposal、specs、design、tasks 和 `openspec/config.yaml` 是需求与任务的唯一来源。
- 探索和提案阶段不实现生产代码。先让用户审阅提案，再执行已批准的变更。
- 实施时只处理当前 change 的任务。不要另建 `docs/plans`、Superpowers 计划文件或第二份任务清单。
- 每个实现会话开始或恢复时，先读当前 change 的工件和任务状态，从第一个未勾选任务继续。
- 不修改 `.agents/skills/openspec-*` 下的生成技能。项目约定写在本文件或 `openspec/config.yaml`。

## 代码质量门禁

- 编写或修改生产代码前，加载并遵循 `superpowers-test-driven-development`。
- 遇到 bug、测试失败或异常行为，先加载并遵循 `superpowers-systematic-debugging`；找到根因后再修复。
- 在勾选任务、提交、合并或声称完成之前，加载并遵循 `superpowers-verification-before-completion`，实际运行所需命令并保存新证据。
- 完成一个变更或重要里程碑之前，加载并遵循 `superpowers-requesting-code-review`。处理评审意见时遵循 `superpowers-receiving-code-review`。有 DSH `subagent` 工具时，让评审者在独立上下文中工作；没有时做独立复核并如实说明，不要假装派出了子代理。
- 无法运行测试、缺少环境或任务不涉及代码时，明确说明限制和原因，不得伪造验证结果或无证据勾选任务。

## 优先级与完成标准

- 直接用户指示和已审阅的需求工件优先。若质量门禁与规格冲突，报告冲突并请用户裁决，不得自行绕过。
- OpenSpec 决定"做什么、做到什么算完成"；Superpowers 决定"如何可靠实现和证明"。
- 只有相关测试、构建和任务验收都有最新证据时，才能把任务记为完成。