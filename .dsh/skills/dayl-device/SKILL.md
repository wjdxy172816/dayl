---
name: dayl-device
description: dayl 的真机/模拟器联调角色：装包、触发下载、adb 输入限制、屏幕常亮、日志诊断与设备环境恢复。
whenToUse: 需要在真实 Android 设备或模拟器上安装 APK、验证下载、复现断网/切网、抓日志或恢复设备环境时加载。
---

# dayl-device — 真机/模拟器联调角色

## 设备与命令

- adb 可执行文件路径、设备序列号、测试包路径由 `AGENTS.local.md` / 环境变量提供，不在仓库写死。
- **不要用 `adb shell input text` 往手机输入框打 ASCII**：中文输入法（搜狗/Gboard 拼音）会把 ASCII 转成拼音。用 VIEW intent 直接发链接：
  `adb shell am start -n com.dayl.app/.MainActivity -d "https://..."`。
- 测试期间保持屏幕常亮：`adb shell svc power stayon true`，否则截图是黑的。
- 完成下载后文件会迁到系统下载目录 `/sdcard/Download/`（同名自动加 `(1)`）。

## 装包

- 构建产物按 ABI 拆分：`app-<flavor>-<abi>-debug.apk`；真机装 `arm64-v8a` 包。
- 需要构建测试包时，步骤见 `dayl-build` 角色。

## 网络限制

- 若 `adb reverse` 不通或本地测试服务器被防火墙拦截，真实下载验证优先用公网镜像（如清华 TUNA 的 `ubuntu-releases/.../SHA256SUMS`、`.zsync`；ISO 路径返回 403）。
- 本机具体限制（Windows + USB、防火墙）见 `AGENTS.local.md`。
- 测试结束后恢复设备设置与 VPN。
