---
name: dayl-sites
description: dayl 站点解析（native）测试角色：国内站点直连、海外站点开 VPN 与参考基准。
whenToUse: 改动或验证站点解析（native）、国内/海外站点下载行为，或需要按参考基准复现测试结果时加载。
---

# dayl-sites — 站点解析测试角色

## 网络分流

- **国内站点必须直连**：系统 VPN（tun 模式）会让接口返回 -404/412；测试前用 `adb shell am force-stop <VPN 包名>` 停 VPN，测完用 `monkey -p <VPN 包名> -c android.intent.category.LAUNCHER 1` 恢复。
- **海外站点必须开 VPN**：`visitorData` 等接口和媒体清单域名都需要代理。
- 设备的 adb 路径与序列号由 `AGENTS.local.md` 提供；设备操作见 `dayl-device`。

## 参考基准

- 国内 `BV1GJ411x7h7` → 26.3 MB / 212s。
- 海外 `shorts/<视频 ID>` → 10.2 MB / 15.6s。
