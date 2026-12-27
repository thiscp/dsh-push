# 悬浮鲸鱼钮图标错乱：只认 brand mark slot（v1.34.26）

## Why

用户报遗留问题：「有时候打开APP后进入某个dsh加载慢时可能出现悬浮按钮图标错误」——截图里右侧悬浮圆钮显示的是账号头像「m」而不是鲸鱼 logo。

根因：`bwFab()` 的 logo 克隆是 `sc.querySelector('img')||sc.querySelector('svg')`，慢加载时 `[data-slot=sidebar.brand.mark]`（svg）还没渲染，
先找到 `sidebar.settings` 里的账号头像 `<img>` → 克隆到「m」；随后 `f.__bwLogo=1` 不再重试。

## What Changes

- inject_narrow.js：logo 选择器只认 `[data-slot='sidebar.brand.mark'] svg,[data-slot='sidebar.brand.mark'] img`；
  找不到就保留初始 🐳 文字（不设 __bwLogo），`f.__bwLogoTry` 计数 + `setTimeout(bwPanelBg,400)` 重试 ≤20 次（8s）。
- 版本 1.34.26 / 186。

## Impact

- 只改 inject_narrow.js 一处。
- headless 模拟：清空 brand mark + 塞 fake img → fab 保持 🐳、无 img；恢复 brand mark 后 1.2s 内克隆到正确 svg；正常路径 hasSvg=true；SYNTAX_OK。
