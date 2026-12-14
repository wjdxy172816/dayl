# dayl（极速Download）

Android 本地下载工具。

| 能力 | 引擎 | 状态 |
|---|---|---|
| 直链 / HTTP(S) | `:engine-http` | 已实现（M1）：分片并发、断点续传、ETag 校验、代理、速度/ETA |
| 种子 / 磁力 | `:engine-torrent` | 已实现（M2）：磁力/种子、进度、暂停删除、导出到 Download/<种子名>/ |
| 网页嗅探 | `:engine-sniff` | 已实现（M3）：WebView 抓流、HLS 下载/AES-128/MediaMuxer 合并 |

- 直链下载：有 Content-Length 时分片并发 + 断点续传；无 Content-Length（chunked）自动切换流式下载`n- 种子任务次级页：任务卡片「查看每个文件」进入，展示整体进度 + 每个文件进度条（每秒持久化，按种子内文件归档导出）`n- 可靠性（R1）：分片字节数与 Content-Range 校验、磁盘空间预检、BT 文件名路径清洗、`.part` 原子落盘、启动清理残留 pending`n- 可靠性（R2）：HTTP 429/5xx 重试退避（尊重 Retry-After）、断网自动等待并恢复、每主机并发上限与自适应分片、断点续传不再重复探测`n- R3：下载限速（设置项，HTTP/HLS/BT 生效）、HLS 分片重试、BT 会话配置（6881 端口/DHT/LSD/连接数/UPnP/NAT-PMP）、优先级调度（手动 > 普通 > 自动恢复）、诊断导出（设置 → 导出诊断）
- 站点解析（full）：常见视频站点的专用提取器，产出 `Plan`（hls / pair / direct / parts）后复用下载与 ffmpeg 合并
  - 只做「能下就下」：不登录、不选画质、不保证清晰度，拿到匿名可访问的流即可
  - 站点 A（API + DASH 双轨）：需直连，VPN 出口会被风控
  - 失败自愈：412/5xx 单次重试；DASH 无结果时换 `fnval` 重试；媒体走 `bilivideo` 优选 + 备用地址，候选全失败再重试一轮
  - 失败提示聚合：所有错误码统一翻译成「问题 + 可执行建议」（如「B 站风控（412）→ 关闭 VPN/代理后重试」），列表与详情一致
  - 站点 B（播放器接口 + 自适应流）：需要代理网络

## 合规

许可、隐私、能力边界与发布检查清单见 [docs/COMPLIANCE.md](docs/COMPLIANCE.md)；第三方许可全文见 [docs/THIRD_PARTY_LICENSES.txt](docs/THIRD_PARTY_LICENSES.txt)，应用内入口在「设置 → 开源许可」。

## 发行版本

| flavor | 能力 | arm64 体积 | 依赖 |
|---|---|---|---|
| `full` | 直链 + BT/磁力 + 网页嗅探 | 约 30 MB | 含 libtorrent4j 与 HLS 引擎 |
| `base` | 仅直链 | 约 14 MB | 不含任何 BT/嗅探代码与原生库 |

构建：

```
gradlew :app:assembleFullDebug   # 完整包
gradlew :app:assembleBaseDebug   # 轻量包
```

产物在 `app/build/outputs/apk/<flavor>/debug/`，按 ABI 拆分，手机装 `app-<flavor>-arm64-v8a-debug.apk`。

## 已实现功能

- 前台服务下载（`dataSync`），通知实时显示进度，带「暂停 / 取消」操作
- Room 持久化任务与分片；进程被杀后自动把非终态任务标记为「已暂停」，支持继续
- 设置持久化（DataStore）：同时下载任务数、仅 WiFi、后台续传、代理
- 代理：HTTP / SOCKS5，仅作用于下载请求（WebView 走系统代理）
- 完成后自动归档到系统下载目录 `/sdcard/Download/`
- 支持磁力链接、.torrent URL 与本地 .torrent 文件导入；磁力无 tracker 时自动补公共 tracker`n- BT 任务完成后停止做种；删除任务会同时从会话移除`n- BT 多文件勾选：详情页选择要下载的文件，未选文件不再请求`n- 打开方式：视频/图片/压缩包分类处理；图片内置预览，zip 可解压到下载目录，其余走系统应用`n- 我的文件：m3u8/ts 条目提供「转为MP4」，转换后替换原文件并更新列表名称与状态；长按条目可删除文件（弹窗显示绝对路径）；已完成任务的大小会按实际文件刷新`n- 合并阶段显示「校验中」，不再停留在「下载中 100%」`n- 按 ABI 拆包：仅 arm64-v8a / x86_64（ffmpeg-kit-min 不提供 armeabi-v7a）
- 网页嗅探：WebView 捕获 + 页面静态扫描（HTML/iframe/performance）；HLS 分片并发下载、AES-128 解密；**ffmpeg 本地合并**（TS 走 concat，fMP4 走 remux），失败回退 MediaMuxer
- 支持 VIEW intent：浏览器「打开链接」可直接发起下载
- Android 13+ 运行时申请通知权限

## 环境要求

- JDK 21：`D:\jdk\jdk-21`
- Android SDK：platform `android-37.1`、build-tools 36.0.0
- Gradle Wrapper 9.9.4（自动下载）

## 构建

```bash
gradlew.bat :app:assembleDebug
gradlew.bat :engine-api:test :engine-http:testDebugUnitTest
gradlew.bat :app:assembleRelease
```

> 工程已在 `gradle.properties` 固定本机 JDK 路径（`org.gradle.java.installations.paths`），不要开启工具链自动下载。

## 模块

```
:app            壳：Application、Activity、前台服务、ViewModel、UI、代理客户端
:core           Room 数据库、仓库、DataStore 设置、设计系统
:engine-api     模型、状态机、错误码、LinkDetector、SpeedMeter（纯 JVM）
:engine-http    HTTP 分片下载（探测 / Range / 续传 / 错误分类）
:engine-torrent BitTorrent（libtorrent4j，磁力/种子）
:engine-sniff   HLS 解析/下载/合并（AES-128，MediaMuxer）
```

## 关键约定

- **状态机**：`WAITING → DOWNLOADING → VERIFYING → COMPLETED`，另有 `PAUSED`、`WAITING_NETWORK`、`FAILED`；只有调度层能改状态。
- **错误码**：失败原因落库为 `NET_UNREACHABLE` / `HTTP_403` / `RESOURCE_CHANGED` 等，UI 按码出文案。
- **合规**：不内置资源入口、不做 DRM 绕过、不自动爬取站点；BT / 完整嗅探走侧载分发。

## 构建版本

| 组件 | 版本 |
|---|---|
| AGP | 9.5.3（内置 Kotlin 2.2.10，不要加 kotlin-android） |
| Gradle | 9.9.4 |
| compileSdk | 37 + `compileSdkMinor = 1`（Compose 1.13 要求 ≥ 37.1） |
| targetSdk / minSdk | 36 / 26 |
| Compose BOM | 2026.12.00 |
| Room / KSP | 2.8.5 / 2.2.10-2.0.2 |
| OkHttp | 5.5.1 |
| libtorrent4j | 2.1.0-35（arm64 / arm / x86_64） |
| DataStore | 1.3.0 |
