# Design: unify-task-entry-actions

动机与变更范围见 `proposal.md`；行为契约见 `specs/task-entry-actions/spec.md`。本文只说明实现方式与取舍。

## Context

- 任务页顶部入口位于 `TasksScreen` 的 `LazyColumn` 首个 `item`：一个带 `16.dp / 14.dp` 外边距、`9.dp` 横向间距的 `Row`，按 `showTorrent` / `showSniff` 条件渲染三个 `EntryCard`。
- `EntryCard` 定义在 `ui/components/Components.kt`，当前全仓仅被 `TasksScreen` 使用。它自身带白底、`1.dp` 边框、`12.dp` 圆角和 `12.dp` 纵向内边距，且没有宽度修饰符，宽度由内容撑开。
- 页面底色 `DaylPalette.Bg = #F4F6F9`，容器目标色 `DaylPalette.Card = #FFFFFF`、描边 `Line = #E6EAF0`；现有卡片普遍采用「clip → background → border → clickable → padding」的写法。
- `DaylApp` 继续把 `BuildConfig.FEATURE_TORRENT` / `FEATURE_SNIFF` 经 `showTorrent` / `showSniff` 传入 `TasksScreen`：`full` 两者为 `true`，`base` 均为 `false`，因此 `base` 只有「粘贴链接」。
- `app` 模块目前没有单元测试或仪器测试源码，也没有 Compose UI 测试依赖。本变更不涉及业务逻辑，不新增测试依赖。

## Goals / Non-Goals

**Goals:**

- 三个入口呈现为一块铺满内容宽度的白色容器，入口间无灰色间隔，无分割线。
- 可见入口等宽平分，顺序与文案不变，按 flavor 自适应。
- 只复用现有 Compose、主题色板与既有组件写法，不新增依赖、不改设计令牌。

**Non-Goals:**

- 不调整新建任务页 `WayRow`、嗅探页或其他页面的入口样式。
- 不改导航回调、种子选择流程、下载引擎与数据模型。
- 不重构通用组件库，不引入新的 UI 框架或图标资源。

## Decisions

### D1：一个容器承载多个可点击入口

在 `ui/components/Components.kt` 中用入口组组件替换 `EntryCard`：外层 `Row` 统一 `fillMaxWidth`、`clip(RoundedCornerShape(12.dp))`、`background(DaylPalette.Card)`、`border(1.dp, DaylPalette.Line, 同一圆角)`；每个子项在 `Row` 内使用 `Modifier.weight(1f)`，并各自 `clickable`，点击后执行对应回调。每个子项保留 `Column` 的图标 + 文案结构与内边距。

- 为什么：单个白底容器直接消除灰缝；子项各自 `weight` 与 `clickable` 保证等宽和独立命中区域；父级 `clip` 让水波纹不超出整体圆角。
- 备选：保留三个 `EntryCard`，外面套白色 `Box` 并把间距改小——但单项仍有独立边框，视觉仍是三张卡片，未达成目标。
- 备选：整块容器只设一个 `clickable`——三个入口对应不同动作，不可行。

### D2：列表驱动的组件接口，可见性由调用方决定

新增数据类 `TaskEntryAction(iconRes, label, fg, bg, onClick)` 与 `@Composable fun TaskEntryGroup(actions: List<TaskEntryAction>, modifier: Modifier = Modifier)`（名称可微调，语义不变）。`TasksScreen` 用 `listOfNotNull` 按 `showTorrent` / `showSniff` 组装列表并保留既有回调；外边距仍由 `TasksScreen` 通过 `modifier`（`padding(horizontal = 16.dp, vertical = 14.dp)`）控制，组件内部不写死页面边距。

- 为什么：等宽约束收敛在组件内部，调用方只声明有哪些入口；flavor 判断留在已有位置，不把 `BuildConfig` 逻辑下沉到组件；隐藏入口自然不会生成子项，不产生占位。
- 备选：给 `EntryCard` 加 `modifier` 参数、去掉卡片外观后由 `TasksScreen` 自己套 `Row` 和容器——最小改动，但组件名与实际语义不符，且后续容易被别处误用为独立卡片。由于全仓只有一处调用，直接替换改名是安全的。

### D3：不使用竖向分割线

入口项之间只靠等宽间距、彩色图标色块（蓝 / 紫 / 橙）和文案区分，不绘制 `Line` / `Line2` 竖线。提案允许「很淡的竖线或不使用分割线」，此处定为不使用，更干净；若后续实机观感仍觉得三项融成一块，可在组组件内加极淡竖线作为独立小改动，不影响接口。

### D4：沿用现有视觉令牌

- 容器：白底 `DaylPalette.Card`、`RoundedCornerShape(12.dp)`、`1.dp` 的 `DaylPalette.Line` 描边，与现有卡片体系一致。
- 子项：图标块 `34.dp`、圆角 `10.dp`、色块底色与图标色沿用现有 `fg` / `bg` 参数；`Spacer(7.dp)`；纵向内边距 `12.dp`；文案 `11.5.sp`、`FontWeight.Bold`、`DaylPalette.Ink2`；容器内水平内边距保持 `4.dp` 级别即可。
- 入口顺序固定为：粘贴链接、导入种子、嗅探页面；`base` 下只有第一项，但 `weight(1f)` 使其铺满整条容器，图标与文案居中。

### D5：验证方式

`app` 模块无自动化 UI 测试基础设施，本变更也不引入新依赖，因此验证以编译与真机/模拟器目视为主：

1. `:app:assembleFullDebug`、`:app:assembleBaseDebug` 均通过（构建前按 `AGENTS.md` 显式设置 JDK / SDK / Gradle 用户目录）。
2. 在 `full` 包上确认：三个入口处于同一白底容器、等宽、无灰缝无竖线、各自点击进入对应页面/流程、按压反馈被圆角裁剪。
3. 在 `base` 包上确认：只显示「粘贴链接」且铺满内容宽度，无种子/嗅探入口或占位。
4. 回归确认新建任务页 `WayRow` 与嗅探页样式未受影响；`engine-api:test` 可作为既有基线顺带执行。
5. 按 `AGENTS.md` 的记录要求保存新证据（构建输出、必要时的真机截图/录屏）。

## Risks / Trade-offs

- 无分割线时三项可能被看成一个大按钮 → 每项仍有独立的圆角内水波纹，彩色图标块和等宽节奏提供分组内锚点；实机确认后可再决定是否加淡竖线。
- 删除 `EntryCard` 可能影响未知调用方 → 已全仓检索，仅 `TasksScreen` 使用；完成后两个 flavor 编译会再次兜底。
- `base` 单入口变成整条宽按钮，观感与 `full` 不同 → 这是等宽策略的自然结果，也符合「唯一主操作」的语义；在 `base` 真机/模拟器上确认。
- 大字体或窄屏下文案可能换行 → 保留原字号与不加 `maxLines` 的行为，通过等宽子项自动撑高，验证时顺带查看大字号表现。
- 父级 `clip` 对子项水波纹的裁剪效果需实机确认 → 如出现溢出，可把 `clip` 同时施加到子项点击修饰符上，不改接口与配色。

## Migration Plan

纯 UI 样式改动，无数据、接口或配置迁移。回滚即还原 `TasksScreen.kt` 与 `Components.kt` 两处改动；后续若要恢复为独立卡片，按原 `EntryCard` 实现回退即可。
