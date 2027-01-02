# AGENTS.md — dayl 项目协作约定

> 本文件只放跨机器、跨操作系统、所有角色都适用的规则。
> 本机环境（工具链路径、模拟器、权限、Windows 注意事项）在 `AGENTS.local.md`（不入库，由 DSH 自动叠加加载）。
> 构建、真机验证、站点解析测试的操作细节在角色技能中按需加载。

## 协作底线

- 不可逆操作（删仓库、强推、改签名配置）先问人。
- 文档里只保留路径/ID，不写具体主机地址；需要复现时由执行者按规则自行补全。

## 可移植性约定

- 仓库内不写死盘符、绝对路径、用户名或特定机器的工具链位置；工具链位置由环境变量或本机配置（如 `AGENTS.local.md`）提供。
- 构建脚本显式读取并校验环境变量（如 `JAVA_HOME`、`ANDROID_HOME`、`GRADLE_USER_HOME`），不依赖终端继承，也不默认指向某个盘。
- 命令写跨平台任务名，或同时给出不同平台的等价写法；本机 Shell/OS 特例放在 `AGENTS.local.md`。
- 工具链、缓存、模拟器、构建产物与 IDE 索引放在本机配置指定的数据目录，不写入系统盘（Windows 不写 C 盘）。

## 角色与按需加载

- 构建、出包、单测、依赖与 Gradle/AGP/Kotlin 配置：加载 `dayl-build`。
- 真机/模拟器联调、装包、屏幕常亮、日志诊断、设备环境恢复：加载 `dayl-device`。
- 站点解析（native）与国内/海外站点测试：加载 `dayl-sites`。
- 本机环境：读本地覆盖 `AGENTS.local.md`（由 DSH 自动叠加；不入库）。

## 验收

- 提交前至少跑：`:app:assembleDebug` + `:engine-api:test`。
- 新增依赖前先确认版本在 Maven/Google 仓库真实存在。
- 构建与单测的具体步骤见 `dayl-build` 角色技能；本机命令与路径见 `AGENTS.local.md`。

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
