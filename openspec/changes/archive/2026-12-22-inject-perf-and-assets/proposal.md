# 注入层性能优化 + 注入 JS 迁 assets（v1.34.24）

## Why

1.34.21-1.34.23 修完 DSH 0.3.0 锚点 / 内存 / 死锚点后，继续审计的 P1 项：

- 注入层 apply() 每次全量 querySelectorAll + 几何读：DOM 变更后一轮 4.2–5.1ms（空会话主页 1930 节点），
  4930 节点 7.8ms；8 批合成 33.7–40.9ms（PERF-13424-BASELINE.md，headless 360×720 0.3.0-rc.4）。
- 4 个常驻 setInterval：bwSess 400ms / bwQrChk 800ms / bwCmpFix 700ms / dshDiag 1000ms。
  idle 20s 合计 15–16ms，bwCmpFix 最大头；diag ON 时 HUD textContent 写 → observer → apply 自激 8 次/8s。
- cbmDone 找 `",0.15)"` 永不命中（卡片是 0.20，__dshWhy='bg15'）→ 启动 ~727ms 那次 6.5ms apply 白扫。
- WebActivity.kt 2733 行，两段注入 JS 是 ~34KB 巨型 Kotlin 字符串（-Xss8m 保命；extractor 按 `, null)` 猜段）。

## What Changes

- **P0 apply 增量脏扫**：抽出 processEl 共用；apply 拆 full + applyIncremental（纯新增走增量：新增子树 + 脏祖先；
  removed / resize / 侧栏根 / cbmT / 2s 对账 → 全扫）；observer 改 flushDirty；bulk 护栏（roots>200 或子树元素累计>200 → 全扫，F1）。
- **P1**：cbmDone 改认 `__dshWhy==='bg15'`；dshDiag interval 仅开启时建、关闭即清，observer 忽略 #dsh-diag；
  bwCmpFix 事件化（0 常驻 interval：resize 250ms 防抖 + visibilitychange + 新增 docmp）；加 window.__dshGlassInit 幂等闸。
- **assets 迁移**：`android-app/app/src/main/assets/inject_narrow.js`（22,932 B）与 `inject_glass.js`（20,309 B，
  含 `__DSH_DIAG_ON__` 占位符 ×1，注入时按 DiagPrefs 现替换 true/false）；`assetJs()` 缓存读入；
  WebActivity.kt 2733 → 1415 行；`verify/extract-injected-js.mjs` 改为直读 assets 做双态语法闸（--all 仍写 .2/.5，无参 stdout === inject_narrow.js）。
- `.gitattributes`：`android-app/app/src/main/assets/*.js text eol=lf`。
- 版本 1.34.24 / 184。

## Impact

- 影响面：WebActivity.kt、assets/inject_*.js、verify/extract-injected-js.mjs、verify/PERF-13424-BASELINE.md、
  verify/QA-13424-{PERF,ASSETS}.md、verify/perf-13424-*.mjs、.gitattributes。不碰 host-plugin。
- 验证（独立 verifier）：语法闸 SYNTAX_OK ×2（false/true 双态）；headless 360×720 0.3.0-rc.4 展开/收起 0.92↔0.45、
  z 90↔auto、__bwDbg sb=hHd-Xa_root@280、无异常；8 批合成 39.0 → 15.2–15.8ms；idle 20s 16.4 → 2.5–3.0ms；
  diagOn apply 8 → 0（Task 115 → 40ms）；bulk 3000 66.9 → 21.7–28.7ms 走全量（qsa 5）；shadow diff 0。
- 未跑模拟器（首轮口径）；F4（切会话空白草稿）留真机验。
