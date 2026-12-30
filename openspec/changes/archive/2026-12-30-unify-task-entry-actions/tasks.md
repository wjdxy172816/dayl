# Tasks

## 1. 统一入口组件与任务页接入

- [x] 1.1 确认 `app` 模块没有既有 UI 测试源码与 Compose 测试依赖（检查 `app/build.gradle.kts`、`app/src/test`、`app/src/androidTest`），并记录本变更为纯样式调整、不新增依赖、以编译 + 双 flavor 实机/模拟器目视为验收方式。验证：检查结果与上述事实一致，且未改动依赖声明。
- [x] 1.2 在 `app/src/main/java/com/dayl/app/ui/components/Components.kt` 中用统一的入口组替换 `EntryCard`：新增 `TaskEntryAction` 数据类与 `TaskEntryGroup` 组件；外层 `Row` 使用 `fillMaxWidth` + 页面传入的 `modifier`（外边距由调用方提供）+ `clip(RoundedCornerShape(12.dp))` + `background(DaylPalette.Card)` + `border(1.dp, DaylPalette.Line, RoundedCornerShape(12.dp))`；每个子项 `Modifier.weight(1f)` 且各自 `clickable`，无独立白底/边框/圆角卡片，无竖向分割线，保留 34dp 图标色块、7dp 间距、12dp 纵向内边距与 11.5sp 文案。验证：通读改动确认修饰符顺序为容器裁剪/白底/描边在前、子项等宽与点击独立，视觉令牌未新增且未引入新依赖。
- [x] 1.3 在 `app/src/main/java/com/dayl/app/ui/screens/TasksScreen.kt` 中把顶部 `Row` 三个 `EntryCard` 替换为 `TaskEntryGroup`：用 `listOfNotNull` 按 `showTorrent` / `showSniff` 组装入口，顺序为粘贴链接、导入种子、嗅探页面；保留原有回调（`onNew` / `onImportTorrent` / `onSniff`）与容器外边距（横向 16dp、纵向 14dp）。验证：对照变更前确认三个文案、顺序、回调与 flavor 开关完全一致，`base` 下列表只剩「粘贴链接」且不产生占位。
- [x] 1.4 按 `AGENTS.md` 显式设置 `JAVA_HOME=D:\jdk\jdk-21`、`ANDROID_HOME=D:\Sdk`、`GRADLE_USER_HOME=D:\gradle` 后编译两个 flavor：`.\gradlew.bat :app:assembleFullDebug` 与 `.\gradlew.bat :app:assembleBaseDebug`。验证：两条命令均 `BUILD SUCCESSFUL`，并保存最新构建输出作为证据。

## 2. 双 flavor 实机/模拟器验收

- [x] 2.1 安装 `full` 的 `arm64-v8a` 调试包并停留在任务页（模拟器需带 `ANDROID_AVD_HOME=D:\Android\avd`）。验证：三个入口位于同一块连续白底容器内、铺满内容宽度且等宽、入口之间无灰色间隔无竖线、单项无独立边框；分别按住入口确认按压反馈仅出现在该项且不超出容器圆角；保存最新截图或录屏证据。
- [x] 2.2 在 `full` 包上依次点击三个入口并返回：粘贴链接进入新建任务页，导入种子打开系统文件选择/种子导入流程，嗅探页面进入嗅探页；前后行为与变更前一致。验证：三次跳转结果符合预期且返回后入口组布局保持正常，记录结果。
- [x] 2.3 安装 `base` 的 `arm64-v8a` 调试包并停留在任务页。验证：只显示「粘贴链接」且其图标与文案居中、入口占据整条容器宽度，不出现导入种子/嗅探页面入口或空白占位；点击后进入新建任务页；保存最新截图证据。
- [x] 2.4 回归检查其他页面未受影响：`full` 包下新建任务页的「从文件导入 .torrent」「打开页面嗅探视频」仍为原有独立行式入口，嗅探页样式未变。验证：目视确认与变更前一致，并记录检查结果。

## 3. 基线验证与质量门禁

- [x] 3.1 运行 `.\gradlew.bat :engine-api:test` 作为项目既有基线并记录结果。验证：保存该命令的最新输出（通过或如实记录失败原因，不得无证据声称通过）。
- [x] 3.2 按 `AGENTS.md` 在声称完成前加载并遵循 `superpowers-verification-before-completion`，汇总任务 1.4、2.1–2.4、3.1 的最新证据；按 `superpowers-requesting-code-review` 做一次独立复核（有 DSH `subagent` 工具时让评审者在独立上下文工作）。验证：列出构建输出、截图/录屏与测试结果，复核确认仅改动了预期文件且无遗留未用代码/导入；证据不全的任务不得勾选。

## Workflow follow-up

- 审阅并批准本计划后，再按 OpenSpec apply 流程从第一个未勾选任务开始实施。
- 全部任务完成并通过评审后，按 OpenSpec 归档流程归档本 change。
