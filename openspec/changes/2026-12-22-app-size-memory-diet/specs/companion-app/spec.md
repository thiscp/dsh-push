# companion-app — 变更规格（app-size-memory-diet）

## ADDED Requirements

### Requirement: 系统内存吃紧时 SHALL 先丢后台保温的 WebView

WebActivity SHALL 覆写 onTrimMemory：在 TRIM_MEMORY_RUNNING_LOW / RUNNING_CRITICAL / COMPLETE 时销毁所有非当前页的
WebView 并移出 pages；当前页 MUST 保留。TRIM_MEMORY_UI_HIDDEN MUST NOT 触发（那只是退后台，保温还要用）。

#### Scenario: 内存吃紧只丢后台页

- **WHEN** 已保温 3 台设备，系统回调 onTrimMemory(TRIM_MEMORY_RUNNING_LOW)
- **THEN** pages 只剩当前页，另外两块 web.destroy() 且从容器移除；切回那台设备时按 LRU 淘汰后的同一路径重建

### Requirement: 注入 CSS MUST NOT 保留已失效的 CSS-module 哈希锚点

注入样式表 SHALL NOT 引用在当前/上一版 DSH 前端 lib 里已不存在的哈希前缀类名（实测 0 命中的 14 个锚点 SHALL 删除）；
哈希无关的结构/属性选择器（`[class*=_sidebarCol]` / `[data-sidebar-collapsed]` / data-*）保留。

#### Scenario: 删掉死锚点后注入仍通过语法闸与展开/收起往返

- **WHEN** 删除 14 个死锚点后跑 `extract-injected-js.mjs --all` 与 headless 展开/收起
- **THEN** 两段 SYNTAX_OK；收起 alpha 0.45 / 展开 0.92 / rightbarCol z 90↔auto；无 JS 异常

### Requirement: 活立绘动画 SHALL 保持原 33 帧素材（1.34.23 回退）

`res/raw/pose_anim_*.webp` SHALL 与 1.34.21 的 33 帧原素材逐字节一致；隔帧重压方案 MUST NOT 再用于发布。

#### Scenario: 1.34.23 动画素材回退

- **WHEN** 比较 1.34.23 与 1.34.21 的 `res/raw/pose_anim_*.webp`
- **THEN** 6 张文件逐字节相同（33 帧 × 84ms，422×760）
