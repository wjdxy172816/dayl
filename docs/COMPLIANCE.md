# 合规与发布说明

本文档记录**能力边界、权限、隐私、第三方许可**与**发布检查清单**。它不替代法律意见；对外分发前请按所在地区法规复核。

## 1. 版本与能力边界

| flavor | 能力 | 不含 |
|---|---|---|
| `full` | 直链下载、BT/磁力、网页 HLS 嗅探 | — |
| `base` | 仅直链下载 | BT/磁力引擎、HLS 引擎、嗅探页面 |

`base` 的隔离是构建级隔离：`libtorrent4j.so` 不打包，dex 中不存在 `BtEngine` / `HlsDownloader` / `SniffScreen` 等符号。

明确不做的事：

- 不破解 DRM（SAMPLE-AES、Widevine、FairPlay 一律拒绝并报错）；
- 不下载直播流；
- 不内置任何资源站、种子站或搜索接口；
- 不包含遥测、统计 SDK、广告 SDK；
- 不代理用户网络，不提供翻墙能力。

## 2. 权限

| 权限 | 用途 |
|---|---|
| `INTERNET` | 下载与嗅探页面加载 |
| `ACCESS_NETWORK_STATE` | 判断 WiFi、实现「仅 WiFi 下载」 |
| `POST_NOTIFICATIONS` | 前台下载通知 |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_DATA_SYNC` | 后台继续下载 |
| `WAKE_LOCK` | 下载期间保持唤醒 |
| `WRITE_EXTERNAL_STORAGE`（maxSdk 28） | Android 9 及以下的旧式导出 |

Android 10+ 通过 MediaStore 写入系统下载目录，不申请全盘存储权限。

## 3. 数据与隐私

- 无账号体系，无登录；
- 不收集设备标识、不埋点、不上传统计；
- 任务列表、设置、代理配置仅保存在本机（Room + DataStore）；
- 嗅探只处理用户主动打开的页面，抓到的媒体地址仅在本机展示与下载；
- 下载内容只写入系统下载目录或应用私有目录；
- 卸载应用会删除应用私有目录中的任务数据（已导出的文件保留）。

## 4. 第三方组件

| 组件 | 版本 | 许可 |
|---|---|---|
| libtorrent4j | 2.1.0-35 | BSD-3-Clause |
| libtorrent（随 libtorrent4j 原生库） | 2.1.x | BSD-3-Clause |
| OkHttp | 5.5.1 | Apache-2.0 |
| AndroidX / Jetpack Compose | BOM 2026.12.00 | Apache-2.0 |
| Room | 2.8.5 | Apache-2.0 |
| DataStore | 1.3.0 | Apache-2.0 |
| Kotlin / kotlinx.coroutines | 2.2.10 / 1.11.0 | Apache-2.0 |

M3 的 TS→MP4 合并使用系统 `MediaExtractor` / `MediaMuxer`，不引入 ffmpeg，因此没有 GPL/LGPL 传递问题。

发布 APK 时应同时提供本文件的副本或应用内「关于 → 开源许可」页面。

## 5. 用户责任与免责

- 工具仅用于下载用户有权获取的内容；
- 用户对下载、传播的内容承担全部责任；
- BT 下载会向其他节点上传数据，请在合规网络与授权内容范围内使用；
- 嗅探功能仅解析用户主动访问页面中的媒体地址，应用不存储、不分发这些地址。

## 6. 发布检查清单

1. 构建：`gradlew :app:assembleFullRelease`（或 `BaseRelease`）；
2. 校验 `base` 包不含 `libtorrent4j.so`：
   `jar tf app-base-arm64-v8a-release.apk | findstr libtorrent` 应无输出；
3. 签名：使用发布密钥，不要用 debug 签名侧载给他人；
4. 版本号：`versionCode` 递增，`versionName` 与发布说明一致；
5. ABI：至少提供 `arm64-v8a`；如需兼容旧机再加 `armeabi-v7a`；
6. 真机回归：直链下载、暂停/继续、断点恢复、BT（full）、嗅探（full）、通知操作、仅 WiFi；
7. 分发渠道：当前仅侧载/内测，不声称已上架应用商店。

## 7. 已知交互缺口（截至 2026-12）

- 详情页与列表的「打开」已可用：`content://` 直接打开，应用私有文件经 FileProvider 打开，目录仅提示路径；
- 合并阶段显示「校验中」，但速度/剩余时间在合并期间保持最后值；
- 多文件种子勾选在任务启动/继续时生效，运行中修改需暂停再继续；
- 「打开」对目录（多文件种子）不拉起文件管理器，仅提示保存路径。