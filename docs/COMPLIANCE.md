# 合规与发布说明

本文档记录**能力边界、权限、隐私、第三方许可**与**发布检查清单**。它不替代法律意见；对外分发前请按所在地区法规复核。

## 1. 版本与能力边界

| flavor | 能力 | 不含 |
|---|---|---|
| `full` | 直链下载、BT/磁力、网页 HLS 嗅探 | — |
| `base` | 仅直链下载 | BT/磁力引擎、HLS 引擎、嗅探页面 |

`base` 的隔离是构建级隔离：`libtorrent4j.so`、ffmpeg 相关 so 不打包，dex 中不存在 `BtEngine` / `HlsDownloader` / `SniffScreen` 等符号。ABI 仅保留 arm64-v8a 与 x86_64（ffmpeg-kit-min 无 armeabi-v7a）。

明确不做的事：

- 不破解 DRM（SAMPLE-AES、Widevine、FairPlay 一律拒绝并报错）；
- 不下载直播流；`fMP4（EXT-X-MAP + m4s）已支持：init 分片 + 媒体分片直接拼接为可分片 MP4；`
- 不内置任何资源站、种子站或搜索接口；站点解析仅处理用户主动粘贴的 YouTube / 哔哩哔哩链接，不提供搜索或推荐；
- 站点解析不追求清晰度：不登录、不选画质、不绕过付费/会员，能拿到匿名可访问的流就下，拿不到就报错；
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

| 组件 | 版本 | 许可 | 使用方 |
|---|---|---|---|
| libtorrent4j（Java 封装） | 2.1.0-35 | MIT | 仅 full：BT/磁力 |
| libtorrent（原生库，静态打进 .so） | 2.1.x | BSD-3-Clause | 仅 full：BT/磁力 |
| OpenSSL（静态链接进 libtorrent4j.so，已检出 `OpenSSL 3.4` 符号） | 3.4.x | Apache-2.0 | 仅 full：BT/磁力 |
| Boost（已检出 `boost::` 符号，静态链接） | — | BSL-1.0 | 仅 full：BT/磁力 |
| ffmpeg-kit-min（`dev.ffmpegkit-maintained`） | 8.1.9 | LGPL-3.0 | 仅 full：HLS 合并 |
| FFmpeg（随 ffmpeg-kit-min 打包） | 8.x | LGPL-2.1 及以后 | 仅 full：HLS 合并 |
| OkHttp | 5.5.1 | Apache-2.0 | 直链、嗅探分片、代理 |
| Okio | 3.x | Apache-2.0 | 同上（OkHttp 依赖） |
| AndroidX / Jetpack Compose / Room / DataStore / Lifecycle | BOM 2026.12.00 等 | Apache-2.0 | 全部版本 |
| Kotlin 标准库 / kotlinx.coroutines | 2.2.10 / 1.11.0 | Apache-2.0 | 全部版本 |
| jspecify / listenablefuture / annotations | 随依赖 | Apache-2.0 | 全部版本 |

Android 平台 API（WebView、MediaExtractor、MediaMuxer、MediaStore、Notification）属于系统组件，随 OS 分发，应用本身不承担再分发义务。

### 许可义务

- **Apache-2.0**：随包提供许可证全文；保留上游 NOTICE（如有）；如修改代码需说明。本项目未修改这些库。
- **MIT（libtorrent4j）**：保留版权声明与许可声明。
- **BSD-3（libtorrent）**：保留版权声明、三条款与免责声明；不得用作者名义背书。
- **OpenSSL**：附对应版本许可证全文。
- 不含 GPL 组件；**含 LGPL-3.0**（ffmpeg-kit-min + FFmpeg）。对外分发时需提供对应源码或可重新链接方式，详见 `docs/THIRD_PARTY_LICENSES.txt` 第 5 节。

许可全文见 `docs/THIRD_PARTY_LICENSES.txt`，应用内入口：设置 → 开源许可（读取 `assets/third_party_licenses.txt`）。`base` 版本只包含 Apache-2.0 组件，`full` 额外包含 libtorrent4j(MIT)、libtorrent(BSD-3)、OpenSSL 3.4 与 Boost(BSL-1.0)。

M3 的合并优先使用 ffmpeg（LGPL 构建），系统 `MediaExtractor` / `MediaMuxer` 作为回退路径。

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

## 7. 交互状态（截至 2026-12-14）

- 「打开」：弹出「打开方式」——视频/其他交给系统应用；图片可在应用内预览；zip 可「解压到下载目录」后浏览；目录用系统文档界面打开；
- 合并阶段状态为「校验中」，进入该阶段时速度/剩余时间清零，详情页显示「—」；
- 多文件种子勾选通过 `APPLY_SELECTION` 动作即时生效，无需暂停/继续；进度按「已选文件字节数」计算，未选文件不请求；
- 合并/导出期间的百分比停在 100%，进度条与状态行会显示处理中；`查找同名同目录条目（含 "(数字)" 变体）并复用覆盖`，不再产生 (1)(2)(3)。