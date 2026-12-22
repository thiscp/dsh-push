# App 内存优化 + 死锚点清理（v1.34.22 / 1.34.23）

## Why

1.34.21（DSH 0.3.0 注入层锚点修复）用户真机验收通过后，继续审计里剩下的 P1/P2 优化项。

- WebActivity 没有 `onTrimMemory`：3 块保温 WebView（v1.34.16 的 LRU 3）每块几十 MB，系统内存吃紧时不会让位。
- 注入 CSS 里还留着 14 个 v1.32 时代的 CSS-module 哈希锚点（`hIlkoa_*` / `_9lTDKa_*` / `_2H3hWW_*` /
  `EBLgjq_*` / `WgQWqa_*` / `mAtvLq_*`）；0.2.2-rc.5 与 0.3.0-rc.4 的 lib 里都已不存在（实测 0 命中）——死代码。
- **已回退**：1.34.22 曾把 6 张「活立绘」动画 WebP 隔帧重压（33→17 帧，12.0→5.5MB，APK 16.9→10.4MB）。
  用户真机反馈「感觉效果没之前好」⇒ 1.34.23 把 6 张动画素材恢复成 33 帧原样、删掉 `tools/shrink_pose_anim.py`。
  注意：动画帧率只影响那支动画自身的顺滑度，**不是 App 性能项**；那轮省的是 APK 体积（下载/安装），不是运行时性能。

## What Changes

- `WebActivity.onTrimMemory`：TRIM_MEMORY_RUNNING_LOW / RUNNING_CRITICAL / COMPLETE 时把**非当前页**的
  WebView 摘掉 destroy（保留屏幕这页）；不处理 TRIM_MEMORY_UI_HIDDEN（只是退后台，还要保温）。
- 删除 14 个已失效的 CSS-module 哈希锚点规则（纯 CSS 字符串；JS 里的旧哈希兜底保留不动）。
- 回退（1.34.23）：`res/raw/pose_anim_*.webp` 恢复为 33 帧原始素材（与 1.34.21 相同）；删除 shrink 脚本。
- 版本：1.34.22 / 182 → 1.34.23 / 183（回退后）。

## Impact

- 最终净影响面：`WebActivity.kt`（CSS 字符串 2 处删除、onTrimMemory 新增）；动画素材与 1.34.21 一致。
- 不碰 host-plugin / 推送 / 状态机 / 注入行为。
- 验证：`extract-injected-js.mjs --all` 两段 SYNTAX_OK；headless Edge 360×720 复跑 0.3.0-rc.4 的展开/收起往返
  （0.45 → 0.92 → 0.45、rightbarCol 90 → auto → 90、无 JS 异常）。
- 未跑模拟器（首轮口径）。
