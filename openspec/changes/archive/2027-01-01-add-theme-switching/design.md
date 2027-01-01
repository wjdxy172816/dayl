# Design

## Context

见 [proposal.md](proposal.md)。当前实现有三个事实直接决定方案：

1. `core/src/main/java/com/dayl/core/ui/theme/Color.kt` 的 `DaylPalette` 是固定日间常量，`app` 界面有 200 余处直接读取；`Theme.kt` 的 `DaylTheme` 默认按系统暗色切换，但只构造了部分 Material 颜色，页面自身不会随主题换色。
2. 设置由 `AppSettings` 和 DataStore 驱动的 `SettingsRepository` 保存，设置页已有「代理」行及由 `AlertDialog` 承载的选择弹窗。当前没有主题字段。
3. 参考原型 `D:\project\dayl_resources\极速Download-夜间风格原型.html` 及其样式 `night-theme.css` 是 CSS 覆盖层，只定义颜色，不改变 HTML 结构或交互；它没有代理和外观设置行，目录中也没有完整的现有业务实现。

约束来自 `AGENTS.md`：这是界面行为变更，需求只写入 OpenSpec；实现不能顺手改任务、下载、引擎或站点能力，提交前需要双 flavor 构建、引擎测试和真机验证。

## Goals / Non-Goals

**Goals:**

- 三种外观模式可切换、立即生效、可持久化，默认跟随系统。
- 将颜色读取改造成主题驱动，所有应用自绘界面和 Compose 弹窗不留固定日间色块。
- 日间尽量逐像素保持现有设计；夜间把原型的暗面层级和状态色落到现有组件上。
- 保持所有几何、文案、图标、点击区域和业务行为不变。
- 用自动化单元测试锁定模式解析和夜间关键对比度，再用真机确认视觉覆盖。

**Non-Goals:**

- 不实现 Material You、取色、动态色、按时间自动切换、每页独立主题、字体缩放、布局重排或新动画。
- 不改变网页正文、图片/视频像素、系统通知或第三方界面。
- 不实现原型中的进度发光、阴影层级、悬浮态、说明面板和 390 CSS 像素尺寸；当前应用是扁平边框风格，Android 也没有对应 hover 状态。
- 不把现有「代理」「限速」等设置改成别的交互，也不根据主题增删 flavor 功能。
- 不做跨设备主题同步或云备份。

## Decisions

### 1. 三种模式保存在现有设置流中

新增 `ThemeMode`：`SYSTEM`（默认）、`LIGHT`、`DARK`。界面文案分别为「跟随系统」「日间」「夜间」。`AppSettings` 增加 `themeMode`，`SettingsRepository` 用字符串键 `theme_mode` 读写，缺失、空值或未知字符串都解析为 `SYSTEM`，不抛异常、不覆盖其他键。`AppViewModel` 暴露保存方法并沿用现有 DataStore → `StateFlow` 更新路径。

解析只由一个纯规则完成：

| 模式 | 系统浅色 | 系统暗色 |
| --- | --- | --- |
| `SYSTEM` | 日间 | 夜间 |
| `LIGHT` | 日间 | 日间 |
| `DARK` | 夜间 | 夜间 |

保留「跟随系统」而不是只做二态开关，是为了不删除当前 `isSystemInDarkTheme()` 的自动行为；手动两态会丢失这一功能。与原型外置的二态对照器不同，用户设置的是应用偏好，不是设计稿预览。

系统外观由 `isSystemInDarkTheme()` 继续观察，只有解析结果为 `SYSTEM` 时使用；手动模式不随系统变化。选择模式时调用现有设置写入方式，DataStore 发出新值后界面重组，因此不需要重启；即使进程在写入过程中被结束，已提交的值会在下次启动读取。

### 2. 外观入口沿用设置行和选择弹窗

在 `SettingsScreen` 的代理 `GroupCard` 中，代理行后加现有 `Divider`，再加一行 `SettingRow`：新 `ic_appearance` 线性图标（日/月意象，沿用 24 视口、2 宽度描边风格），标题「外观」，右侧用现有 `11.5.sp` 和当前色板的 `Sub` 显示当前模式摘要。它不复制原型外置的分段按钮，也不把该卡片改成其他布局。

点击整行后复用现有 `AlertDialog` 模式：标题「外观」，`FlowRow` 提供「跟随系统」「日间」「夜间」三个可选项，选中项沿用现有品牌浅底、品牌描边样式；点击选项立即保存、关闭弹窗并更新摘要，不增加「保存」。底部沿用现有「关闭」按钮。这样与并发数、限速、代理弹窗的习惯一致，也保留窄屏和长文案的换行能力。摘要映射为「跟随系统」「日间」「夜间」，以 `ThemeMode` 为唯一来源，不在界面另存状态。

选择项用 `FlowRow` 而不是原型中的固定两列分段控件，避免新增第三种模式后宽度不足；增加外观行只影响设置页内容，不改卡片圆角、内边距、图标大小和行高。

### 3. 静态日间色板改成不可变的日间/夜间色板

删除界面对 `object DaylPalette` 直接取常量的依赖，改为 `DaylColors` 不可变数据类和 `LocalDaylColors`。`DaylTheme` 根据解析结果向子树提供 `LightDaylColors` 或 `DarkDaylColors`；界面只在 composition 内读取当前值。纯辅助函数（类型、状态、进度色等）显式接收 `DaylColors`，不能自己读取静态对象，也不能把颜色在不知道主题时写进 `remember`。

不采用可变的全局颜色对象或全局 `mutableStateOf` 替换现有取值：这会让不同页面的颜色依赖全局变量，无法被 Compose 可靠订阅，也会让测试和预览互相污染。最终也不保留同名固定浅色常量供旧代码继续调用；但迁移期间为了不中断构建，现有 `object DaylPalette` 暂留为 `@Deprecated` 的临时桥接，仅允许尚未迁移的旧引用继续使用，新代码一律读取 `LocalDaylColors`。全部 UI 迁移后删除桥接，并以编译成功、旧引用清零和设备验收作为主题完成条件；保留桥接的中间构建不代表主题已经完成。

日间值保留现有颜色；仅为当前硬编码的语义补角色，日间值与原字面量一致。夜间值取原型的可用部分，并保持列表的统一命名。所有颜色为 ARGB，表内省略前缀 `FF` 的均为不透明色。

| 角色 | 日间 | 夜间 | 用途 |
| --- | --- | --- | --- |
| Brand | `#2B6CB0` | `#62A8FF` | 品牌、直链、选中强调 |
| BrandDark | `#245A92` | `#85BEFF` | 品牌深阶、Material 映射 |
| BrandLight | `#E8F1FB` | `#1B2E48` | 品牌浅容器/选中底 |
| Bt | `#805AD5` | `#B794F6` | BT、磁力、校验 |
| BtLight | `#F2EDFB` | `#2A2242` | BT 浅容器 |
| Sniff | `#C05621` | `#F4A565` | 视频嗅探、解析 |
| SniffLight | `#FDF3E8` | `#3A281C` | 嗅探浅容器 |
| Green | `#2F855A` | `#5FD39B` | 完成、成功 |
| GreenBright | `#38A169` | `#48C78E` | 开关开启、完成进度 |
| GreenLight | `#EEF8F2` | `#173427` | 成功浅容器 |
| Red | `#C53030` | `#FF8585` | 失败、危险操作 |
| RedLight | `#FFF5F5` | `#3D2028` | 错误浅容器 |
| Amber | `#C05621` | `#F0B25C` | 暂停、警告 |
| AmberLight | `#FFFAF0` | `#382A19` | 警告浅容器 |
| Ink | `#1A202C` | `#E8EDF5` | 主文字 |
| Ink2 | `#2D3748` | `#C7D1E0` | 次级正文 |
| Sub | `#718096` | `#93A1B5` | 说明文字 |
| Mute | `#A0AEC0` | `#7A889D` | 弱化文字、非活动图标 |
| Hint | `#A0AEC0` | `#93A1B5` | 输入占位和弱提示文字，在较亮容器上仍须可读 |
| Bg | `#F4F6F9` | `#0F141D` | 页面底 |
| Card | `#FFFFFF` | `#171F2B` | 卡片、分组容器 |
| Line | `#E6EAF0` | `#283345` | 常规描边 |
| Line2 | `#EDF0F4` | `#222C3B` | 分隔线 |
| Track | `#EDF0F4` | `#232D3C` | 进度轨道 |
| Bar | `#FFFFFF` | `#131A25` | 顶栏、底部标签栏 |
| Control | `#FFFFFF` | `#1E2735` | 输入框、次级紧凑按钮 |
| Sheet | `#FFFFFF` | `#263144` | 底部删除弹层；夜间 Material 弹窗容器 |
| OnBrand | `#FFFFFF` | `#091321` | 品牌主按钮文字/图标 |
| OnDanger | `#FFFFFF` | `#22080B` | 红色危险按钮文字 |
| LogoStart / LogoEnd | `#2B6CB0` / `#805AD5` | `#2563EB` / `#6D28D9` | 顶部固定深色 Logo 渐变 |
| OnLogo | `#FFFFFF` | `#FFFFFF` | 固定 Logo 上的图标 |
| ToastBg / ToastInk | `#F01A202C` / `#FFFFFF` | `#263144` / `#E8EDF5` | 短暂提示条 |
| Scrim | `#800F141E` | `#B803060B` | 删除弹层遮罩 |
| ToggleOff | `#CBD5E0` | `#2F3B4D` | 开关关闭轨道 |
| ToggleThumbOff | `#FFFFFF` | `#FFFFFF` | 开关关闭态滑块 |
| ToggleThumbOn | `#FFFFFF` | `#091321` | 开关开启态滑块 |
| NeutralBg | `#EEF1F5` | `#222C3A` | 等待状态标签底 |
| BadgeBg | `#E8ECF2` | `#222C3A` | 分组数量标记底 |
| WarnBorder / WarnInk | `#F6DFAB` / `#7B341E` | `#61472A` / `#F5C684` | 警告提示边框/文字 |
| InfoBorder / InfoInk | `#CFE0F4` / `#2A4365` | `#2D4B72` / `#A6CEFF` | 信息提示边框/文字 |
| ErrorBorder / ErrorInk | `#FED7D7` / `#9B2C2C` | `#6B3540` / `#FFABAB` | 错误提示边框/文字 |

日间 `Control`/`Bar`/`Sheet` 与原 `Card` 相同，不改变现有浅色外观；夜间用原型 `surface-4`/`bar`/`surface-5`，因此只有新增外观行会让日间发生可见变化。原型的 `surface-1` 和舞台背景属于设计说明面板，不进入应用；`on-sniff` 只用于网页 hover，当前 Android 界面没有该状态，不新增无用角色。夜间能力色和状态色取原型值，正文不使用纯白；按钮文字使用 `OnBrand`/`OnDanger`，解决亮蓝或亮红底配白字对比不足。

原型弱化色 `Mute` 在夜间 `Control` 和 `Sheet` 上只有约 4.18:1 和 3.64:1，不能用于这些表面的占位或说明文字，因此增加 `Hint`；它在日间与原来的 `Mute` 同值，夜间使用 `Sub` 值（对 `Control` 为 5.73:1，对 `Sheet` 为 4.99:1）。禁用内容、装饰图标及不承担文字阅读的弱化标识仍可使用 `Mute`，并按无障碍规则豁免。

开关关闭态轨道和开启态轨道都不承担单独的识别任务，但滑块要表达开关状态，属于承诺 3:1 的非文字标记。原型夜间开启态的白色滑块对 `GreenBright` 只有约 2.14:1，因此夜间把开启态滑块改为 `#091321`（对 `GreenBright` 为 8.73:1），日间继续使用现有白色滑块；关闭态滑块保持白色（对 `ToggleOff` 为 11.33:1）。这是有意的对比度修正，不更改开关尺寸、轨道色、动画或点击行为。

`DaylTheme` 除了提供 `DaylColors`，还要为夜间构造完整的 Material 颜色映射，而不是继续使用当前缺项的暗色方案：主色/次级/三级、背景、表面、错误及其容器与 on 色，以及弹窗使用的 `surfaceContainerHigh` 等容器阶都从夜间色板派生。日间则复用变更前的 Material 主题参数，不覆盖 Material 自己派生或默认的 `surfaceTint`、`surfaceContainer*` 等角色，从而保留现有日间 `AlertDialog` 表面与默认层级；自定义底部删除弹层始终使用 `Sheet`。`AlertDialog`、`TextButton` 和点击涟漪随主题；应用自己的边框和阴影不新增。关键夜间配对的最低对比度如下，作为实现测试的下限：

| 配对 | 对比度 |
| --- | --- |
| Ink / Card | 14.10:1 |
| Ink2 / Card | 10.75:1 |
| Sub / Card | 6.32:1 |
| Mute / Card | 4.61:1 |
| Hint / Control | 5.73:1 |
| Hint / Sheet | 4.99:1 |
| OnBrand / Brand | 7.60:1 |
| OnDanger / Red | 8.08:1 |
| Brand / BrandLight | 5.59:1 |
| Green / GreenLight | 7.24:1 |
| Red / RedLight | 6.23:1 |
| WarnInk / AmberLight | 8.78:1 |
| InfoInk / BrandLight | 8.42:1 |
| ErrorInk / RedLight | 8.13:1 |
| Brand / Bg | 7.53:1 |
| ToggleThumbOff / ToggleOff | 11.33:1 |
| ToggleThumbOn / GreenBright | 8.73:1 |
| Sub / Sheet | 4.99:1 |

日间现有 `Mute`、`Sub` 等小字对比度并未全部达到 AA，本次按用户要求保留现有日间样式，不对其顺带改色；AA 验收下限只用于夜间新增色板，禁用项和装饰性文字除外。

### 4. 入口迁移到主题宿主，系统栏随解析结果更新

在 `MainActivity` 收集设置，把 `DaylApp` 包在携带模式的 `DaylTheme` 中。当前 `enableEdgeToEdge()` 保持，状态栏和导航栏仍透明，窗口的 system bar appearance 通过 `WindowCompat.getInsetsController` 切换浅色/深色图标，不在各页面分别设置系统栏。`DaylTheme` 不直接访问 Activity，窗口配置放在 `MainActivity` 的 Compose 副作用中，便于预览和测试。主题宿主先完成首次读取门控和主题包裹；系统栏副作用与启动资源在颜色迁移、删除临时色板桥接之后接入，避免用仍未迁移的浅色页面做系统栏验收。

图片预览继续使用固定黑色全屏画布、不改写图片内容；因此预览可见期间它向宿主报告这一状态，由 `MainActivity` 强制系统栏使用浅色图标，退出预览后恢复当前应用主题对应的图标明暗。这样日间主题下打开深色图片预览时，系统栏仍可读；这是系统栏图标规则唯一的全屏内容例外。

冷启动时 DataStore 首次发值之前不能把 `AppSettings()` 的默认 `SYSTEM` 当作已恢复的主题，否则保存了日间、系统却是暗色时会先闪出夜间内容。设置流之外暴露一个可空的首次主题读取状态：未读到持久化值时只保留由启动主题提供的窗口背景，随后一次进入正确的主题树；首个应用界面必须使用已保存结果。启动窗口的系统主题由 `values`/`values-night` 提供页面底色，与系统一致；对于与系统相反的手动模式，原生启动窗口仍可能在应用内容出现前短暂使用系统底色，这是窗口创建早于 DataStore 读取的限制，但应用不会先绘制错误主题的内容。首次安装无键时会自然得到 `SYSTEM`，不依赖空值回退。

`Theme.Dayl` 当前继承浅色父主题并固定白色窗口背景。实现时保留现有透明系统栏，日间资源沿用浅色父主题并显式声明深色系统图标（`windowLightStatusBar=true`、`windowLightNavigationBar=true`）；`values-night` 使用深色父主题（如 `Theme.Material.NoActionBar`）或等效显式属性，窗口背景使用夜间页面底色 `#0F141D`，并将 `windowLightStatusBar`、`windowLightNavigationBar` 设为 `false`，使系统暗色冷启动首帧也使用浅色图标。日/夜页面底色作为资源供启动窗口使用，不引入新的启动页框架。手动主题的系统栏图标仍由运行时副作用按实际解析结果更新，不能只靠资源目录，因为“系统浅色 + 应用夜间”同样需要浅色系统图标。

### 5. 页面迁移按组件责任逐层进行

1. `Color.kt` 和 `Theme.kt`：颜色数据、解析、CompositionLocal 和 Material 映射。
2. `Components.kt`：类型/状态/进度辅助函数改为由调用方传入当前色板，连同所有调用点（包括暂未整体迁移的页面）一次性更新，保证每一步都能构建；`ProgressBar`、`Chip`、`MiniButton`、`TaskCard`、`TaskEntryGroup`、`BannerBox`、`EmptyState`、`SectionHeader`、`DaylToggle`、`SettingRow`、`GroupCard`、`InfoRow` 读取当前色板。原 `Color.White` 的按钮文字改 `OnBrand`，危险文字改 `OnDanger`，占位/弱提示改 `Hint`，硬编码等待底、横幅边框/文字、数量底、开关轨道和滑块关闭/开启角色改用表中角色。
3. `DaylApp.kt`：根背景 `Bg`、顶栏/标签栏 `Bar`、删除底部弹层 `Sheet`、遮罩 `Scrim`、Toast `ToastBg/ToastInk`、固定 Logo 使用 `LogoStart/LogoEnd/OnLogo`、危险确认文字 `OnDanger`。
4. `SettingsScreen.kt`：外观行/选择弹窗；文本输入和未选控件使用 `Control`，选中项继续 `Brand`/`BrandLight`；协议等行传当前色板，不把颜色作为顶层常量缓存。新选择弹窗的选中态、摘要和 Material 弹窗颜色都来自当前主题。
5. `NewTaskScreen.kt`、`FilesScreen.kt`、`DetailScreen.kt`、`TorrentFilesScreen.kt`、`TasksScreen.kt`：输入区用 `Control`，输入占位和弱提示用 `Hint`，普通/主操作分别用 `Control`/`Brand` 与 `OnBrand`，原有取消/删除文案、尺寸、圆角、布局不动；合规提示使用警告角色的背景/边框/文字。
6. `full` 的 `SniffScreen.kt`：地址输入使用 `Control`，输入占位用 `Hint`，主「打开」文字使用 `OnBrand`，网页容器不注入样式，捕获列表和边框读取当前色板。`base` 不增加该页面。
7. `ImagePreviewScreen.kt` 保留固定黑色画布和浅色提示；它不是主题界面的一部分，不为它增加调色角色。`ImagePreviewScreen` 是唯一允许保留独立固定黑白的自绘页面。

全部页面迁移后删除临时 `DaylPalette` 桥接；应用界面不再直接引用任何固定色板或主题相关色值字面量，只有媒体画布、`Color.Transparent` 这类明确非主题用途可以保留。状态辅助函数不能保留接受零参却返回固定浅色的版本。新增外观图标属于新入口的必要资源，其他图标、字体、圆角和尺寸不替换。原型中的独立入口卡片、进度微光、阴影化层级均不采用：当前 `TaskEntryGroup` 继续是一整块容器，`ProgressBar` 继续绘制纯色轨道和填充，不改写已有成立的设计。

### 6. 验证分层

- **核心纯测试**：新增 `core` 单元测试，覆盖三种模式 × 系统浅/暗解析、缺失/非法存储值回退、模式字符串往返，以及夜间色板关键配对的对比度下限。测试先写并确认失败，再实现最小代码使它们通过；使用 `engine-api` 已有的 `kotlin("test")` 来源，不新增运行时依赖。
- **构建验证**：`core` 单元测试、`:app:assembleFullDebug`、`:app:assembleBaseDebug`、`:engine-api:test`。UI 迁移按组编译，不等到最后才暴露跨文件类型问题；需要 `AGENTS.md` 规定的 D 盘环境变量。
- **静态覆盖检查**：用代码搜索核对主题路径之外没有 `DaylPalette`、固定 `Color.White` 或主题相关 `Color(0x...)` 残留，并核对所有可见页面的颜色入口都已改为 composition 的当前色板。
- **真机视觉与行为矩阵**：至少覆盖系统浅/暗 × 跟随系统、手动日间/夜间、跨进程重启；每个模式检查任务页（空态与含不同状态任务）、我的文件、设置、新建、详情、种子文件页，以及代理/并发/限速/许可/删除等弹窗、删除任务底部弹层、Toast、图片预览和 `full` 嗅探页的控件与网页正文。分别安装 `full` 与 `base` 验证各自入口，确认主题菜单在代理下方且同卡、代理等旧入口未变、按钮高度/布局未变、任务状态和下载不受切换影响。
- **评审**：完成实现和设备验收后派独立只读评审，按项目质量规则处理 Critical/Important，再勾选验证任务。

### 7. 迁移与回滚

先加模式和色板并通过纯测试，保留临时桥接接入主题宿主与首次读取门控，随后按入口、组件、页面替换颜色；全部页面迁移后删除桥接并核对引用清零，最后接入系统栏和启动资源。没有数据库或任务迁移；旧安装没有 `theme_mode` 时按跟随系统。若实现需要回滚，回退代码即可，多出的未知 DataStore 键会被忽略，或继续被旧版本保留，不会影响既有设置。归档同步时还要手工修正两个主规格 Purpose，因为 Purpose 不属于 delta 操作、不能在提案阶段越权改写：`task-entry-actions` 的 Purpose 整段改为「定义任务页顶部「粘贴链接、导入种子、嗅探页面」新建入口组的视觉形态与布局约束，使这些入口在任何 flavor 下都呈现为一整块随主题取色的操作区，并保持既有文案、图标与点击行为不变。」；`task-deletion-dialog` 的 Purpose 整段改为「定义任务页删除任务确认弹窗中并排操作按钮的视觉一致性，确保「取消」与「确认删除」等高显示，同时保持按钮的原有高度、布局与操作语义，颜色跟随当前主题。」。

## Risks / Trade-offs

| 风险 | 缓解 |
| --- | --- |
| 200 余处颜色引用漏迁，夜间出现白色条块 | 迁移期桥接只供旧引用过渡；全部迁移后删除桥接，在编译和搜索两层检查，并按页面真机逐项看，不只检查任务页 |
| 非 composable 辅助函数无法读取 composition，误退回固定浅色 | 辅助函数显式收 `DaylColors` 或改成 composable；禁止全局可变颜色对象 |
| Material 暗色映射不完整，弹窗或按钮文字仍用旧深色方案 | 完整映射颜色及 on 容器角色；真机打开每一类弹窗检查，而非只看页面 |
| Compose 弹窗/底部删除层和页面处于不同颜色层级 | 专用 `Sheet` 角色和 Material 容器映射；按原型 surface-5 保留浮层层级，不新增阴影 |
| 冷启动先显示默认主题或启动窗口颜色不一致 | 以首次读取值控制应用内容出现；资源处理系统主题，接受原生窗口先按系统主题的短暂过渡 |
| 夜间强制网页或图片反色，破坏内容 | 页面级明确非目标，只调应用控件；图片预览保持黑底，WebView 不注入反色 CSS |
| 原型与本项目组件不同，照搬会重做布局 | 在提案和本文固定冲突清单；只接受颜色角色，拒绝发光/阴影/分段器/独立入口卡片 |
| 日间对比度遗留问题被“统一修色”带出回归 | 日间色值保持原样；AA 规则仅约束新增夜间色板，现有日间不改色 |
| 系统栏只在主题资源中设置，手动模式失效 | 按实际解析结果在运行时更新系统栏图标明暗；真机覆盖系统浅色+应用夜间和系统暗色+应用日间 |

## Open Questions

无。需要在评审中确认的是用户是否接受「跟随系统」作为第三种模式、默认模式，以及夜间采用原型的颜色而不采用发光等装饰；这些已作为明确方案写入提案和规格，若需改变应先修改本 change 再实施。
