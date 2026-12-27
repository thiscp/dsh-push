# 注入 JS 清理：死哈希锚点 + F4 会话切换补刀 + F3 纱罩缓存（v1.34.25）

## Why

1.34.24 的性能优化验收通过后，清掉遗留的 JS 侧死哈希锚点与 QA 备注里的小尾巴：

- 注入 JS 里还有 9 处 `_2H3hWW_root` / `_2H3hWW_collapsed` / `BynINW_` / `Dc7zOa_root` 的旧 CSS-module 哈希判据；
  0.2.2-rc.5 与 0.3.0-rc.4 的 lib 里都已不存在（实测 0 命中）—— CSS 侧 1.34.22 已删，JS 侧留着。
- F4（QA-13424-PERF §7）：bwCmpFix 事件化后，SPA 内切会话若复用同一 contenteditable 改文字（无新增元素、无 docmp）
  且空白草稿多行 → 不触发 tick → 卡片可能保持撑高。基线 700ms interval 会兜住。
- F3：updVeil 的「同桶不重写」判据用 `v.style.cssText.indexOf(vb)`，CSSOM 序列化带空格 → 恒 <0 → 每轮仍重写 cssText（无回退，只是没省到）。

## What Changes

- `inject_narrow.js`：删 `_2H3hWW_root` 兜底 querySelector（3 处，结构选择器优先已是主路）；pointerdown 的 sidebar 判定改用 `window.__bwSbEl` + position fixed；
  `bwSess` / `bwSessFlush` 在检测到会话变化（`__bwLs` 更新）时调 `window.__bwCmpFixTick()`（F4）。
- `inject_glass.js`：删 isOv / isSb / skipBg / backdrop 里的旧哈希判据（现宿主这些条件本来就恒 false）；
  `updVeil` 改用元素自有 expando `v.__dshVeilBg` 判同桶（F3）。
- 版本 1.34.25 / 185。

## Impact

- 只改两个 assets JS；不碰 Kotlin / host-plugin。
- 验证：语法闸两段 SYNTAX_OK；headless 360×720 展开/收起 0.45↔0.92、z 90↔auto、__bwDbg sb=hHd-Xa_root@280、无异常；
  bench 重跑 idle 8s 仅 bwQrChk 0.1ms + bwSess 0.8ms，direct 中位 1.8ms，diagOn genDelta 0。
