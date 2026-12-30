# Proposal: unify-task-entry-actions

## Why

任务页顶部的「粘贴链接 / 导入种子 / 嗅探页面」目前是三张各自独立的白色小卡片：卡片宽度由内容决定，彼此之间有 `9.dp` 间隔，右侧还留出一块空白，页面灰底（`#F4F6F9`）从卡片之间和周围漏出来。三个入口本就是同一组「开始一次下载」的入口，现在看起来却像三块零散、没排满的按钮，视觉上不够整洁。

## What Changes

- 把任务页顶部的三种新建入口合并为一个整体白色容器：一整块白底、整体圆角、整体描边，入口之间不再出现灰色间隔，容器铺满内容宽度。
- 三个入口在容器内等宽平分，保持各自的彩色图标和文案，点击行为不变（仍分别进入粘贴链接、导入种子、嗅探页面）。
- 去掉单个入口各自的白底、边框与圆角，消除「三张卡片」的观感；入口之间的分割仅使用很淡的竖线或不使用分割线。
- 保持 flavor 差异：`full` 显示全部三个入口；`base` 隐藏不支持的入口后，剩余入口仍在该容器内等宽排布。
- 不改动新建任务页、嗅探页等其他页面的同类入口样式，也不改任何下载行为。

## Capabilities

### New Capabilities

- `task-entry-actions`: 任务页顶部新建入口组的视觉形态与布局约束——统一白色容器、无灰色间隔、入口等宽、按 flavor 显示、点击行为保持。

### Modified Capabilities

（无。仓库当前没有既有 spec。）

## Impact

- 主要涉及任务页及其入口组件：`app/src/main/java/com/dayl/app/ui/screens/TasksScreen.kt`、`app/src/main/java/com/dayl/app/ui/components/Components.kt`（`EntryCard`）。
- 仅影响 UI 呈现与布局，不涉及下载引擎、数据模型、导航路由、权限或依赖变更。
- 两个 flavor（`full` / `base`）均受影响，`base` 仍只显示其支持的入口。
