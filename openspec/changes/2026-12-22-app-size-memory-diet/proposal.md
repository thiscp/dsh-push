# App 体积与内存优化（v1.34.22）

## Why

1.34.21（DSH 0.3.0 注入层锚点修复）用户真机验收通过后，继续审计里剩下的 P1/P2 优化项。

- **APK 里 12.2MB 是 6 张「活立绘」动画 WebP**（1.33.28 的 Wan2.2 i2v：422×760、33 帧 × 84ms、~2.0MB/张），
  占 16.9MB APK 的 72%。逐帧平均差只有 ~3.5/255（小幅呼吸/轻摆）⇒ 隔帧取样 + 重压损失很小。
- WebActivity 没有 `onTrimMemory`：3 块保温 WebView（v1.34.16 的 LRU 3）每块几十 MB，系统内存吃紧时不会让位。
- 注入 CSS 里还留着 14 个 v1.32 时代的 CSS-module 哈希锚点（`hIlkoa_*` / `_9lTDKa_*` / `_2H3hWW_*` /
  `EBLgjq_*` / `WgQWqa_*` / `mAtvLq_*`）；0.2.2-rc.5 与 0.3.0-rc.4 的 lib 里都已不存在（实测 0 命中）——死代码。

## What Changes

- 新增 `tools/shrink_pose_anim.py`：把 `res/raw/pose_anim_*.webp` 隔帧取样（33→17 帧）、duration 84→168ms、
  quality 80、method 6 重压。结果：6 张 12,037,092 → **5,510,454 B**（-6.53MB，每张 ~0.89–0.95MB）；
  loop 2772→2856ms（+3%）；首帧/末帧与源帧的平均绝对差 0.9–2.4/255。
- `WebActivity.onTrimMemory`：在 TRIM_MEMORY_RUNNING_LOW / RUNNING_CRITICAL / COMPLETE 时把**非当前页**的
  WebView 摘掉 destroy（保留屏幕这页）；不处理 TRIM_MEMORY_UI_HIDDEN（只是退后台，还要保温）。
- 删除 14 个已失效的 CSS-module 哈希锚点规则（纯 CSS 字符串；JS 里的旧哈希兜底保留不动）。
- 版本号 1.34.22 / 182（release-fast.ps1 同步）。

## Impact

- 影响面：`res/raw/pose_anim_*.webp` ×6、`WebActivity.kt`（CSS 字符串 2 处、onTrimMemory 新增）、`tools/shrink_pose_anim.py` 新增。
- 不碰 host-plugin / 推送 / 状态机 / 注入行为（CSS 删除的选择器实测在 0.2.2-rc.5 与 0.3.0-rc.4 的 lib 里都不存在）。
- 验证：`extract-injected-js.mjs --all` 两段 SYNTAX_OK；headless Edge 360×720 复跑 0.3.0-rc.4 的展开/收起往返
  （0.45 → 0.92 → 0.45、rightbarCol 90 → auto → 90、无 JS 异常）。PIL 验证 6 个新 webp：17 帧、422×760、168ms。
- 未跑模拟器（首轮口径）。
