# Tasks

## 1. 复现基线与红测试

- [x] 1.1 检查 `app/build.gradle.kts` 与 `app/src/test`、`app/src/androidTest`，确认当前没有可直接复用的 Compose UI 测试及依赖；记录本次为局部视觉修复，不新增依赖，并以真机/模拟器截图加 UI 层级作为验收证据。验证：检查结果与事实一致，依赖声明无改动。
- [x] 1.2 按 `AGENTS.md` 设置 `JAVA_HOME=D:\jdk\jdk-21`、`ANDROID_HOME=D:\Sdk`、`GRADLE_USER_HOME=D:\gradle`，在真机或模拟器上安装当前 `full` 基线包，创建一个用于删除测试的临时任务，打开任务页的删除确认弹窗，保存弹窗截图和 UI 层级，并记录任务卡片操作按钮的高度基线。验证：能从证据中辨认「取消」与「确认删除」两个按钮的边界，当前「取消」明显矮于固定 `44.dp` 的「确认删除」。
- [x] 1.3 在 `openspec/changes/fix-delete-dialog-button-height/verification/` 下编写不引入项目依赖的验收脚本或检查说明，用于比较删除弹窗内「取消」与「确认删除」的实际渲染高度，并检查两者宽度分配是否与基线一致；先用基线截图/UI 层级运行，保存失败或“高度不相等”的原始输出。验证：基线运行明确报告高度不一致，而不是只检查源码文本。

## 2. 局部修复实现

- [x] 2.1 在 `app/src/main/java/com/dayl/app/ui/components/Components.kt` 中为 `MiniButton` 增加带默认值的可选 `Modifier` 参数，并将调用方传入的修饰符放在内部布局修饰符链最前面；不修改默认高度与现有样式。验证：所有既有调用无需修改且语义不变，默认调用仍保持原有紧凑高度，新增参数不改变任务卡片等其他调用处的布局。
- [x] 2.2 在 `app/src/main/java/com/dayl/app/ui/DaylApp.kt` 的删除确认弹窗内定义一个私有高度值 `44.dp`，让「取消」通过传入仅包含高度约束的 `Modifier` 使用它，「确认删除」也引用同一值；不得给「取消」增加 `weight`，不得修改文案、配色、边框、间距、回调或弹窗结构。验证：通读 diff 确认两个按钮引用同一高度、取消的宽度分配不变、没有对通用按钮做全局高度修改。

## 3. 构建与设备验收

- [x] 3.1 按 `AGENTS.md` 显式设置环境变量后运行 `.\gradlew.bat :app:assembleFullDebug`、`.\gradlew.bat :app:assembleBaseDebug` 和 `.\gradlew.bat :engine-api:test`，将最新输出保存到本 change 的 `verification/` 目录。验证：三条命令均以退出码 0 结束并显示 `BUILD SUCCESSFUL`。
- [x] 3.2 安装新的 `full` 包，使用同一弹窗状态重新抓取截图和 UI 层级，运行 1.3 的验收检查；确认「取消」与「确认删除」的实际渲染高度一致，且两个按钮的宽度分配与基线相比没有意外变化。再安装 `base` 包，重复打开同一删除弹窗完成同样的高度检查并保存证据。验证：两个 flavor 的验收均通过，高度比较有可复核的截图或节点边界数据。
- [x] 3.3 在设备上验证操作行为：打开删除弹窗点击「取消」，确认弹窗关闭且任务仍保留；重新打开后对临时任务点击「确认删除」，确认沿用原有删除结果。再查看任务卡片上的操作按钮，与 1.2 记录的基线比较高度。验证：取消与确认行为不变，其他区域按钮高度未被全局修改改变，结果记录在 `verification/` 中。

## 4. 完成前审查

- [x] 4.1 按 `AGENTS.md` 在声称完成前加载并遵循 `superpowers-verification-before-completion`，汇总 1.1–3.3 的最新证据；按 `superpowers-requesting-code-review` 请求独立评审，确认改动仅限删除弹窗所需范围、无 Critical/Important 问题，并运行 `openspec validate "fix-delete-dialog-button-height" --strict`。验证：构建、设备检查、验收脚本输出与评审结论均已记录；规格校验通过；证据不足的任务不得勾选。

## Workflow follow-up

- 审阅并批准本计划后，再按 OpenSpec apply 流程从第一个未勾选任务开始实施；实现阶段不得提前归档本 change。
- 全部任务完成并通过评审后，按 OpenSpec 归档流程归档本 change。
