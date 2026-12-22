# 内置浏览器修复 DSH 侧栏 APNG 图片预览（v1.34.18）

## Why

用户真机反馈（2026-11-29）：App 里 DSH 侧栏「文档预览」打开 `dog-run.png`（APNG 动画，首帧是标准
静态 PNG 兜底）显示「无法显示这张图片」，同目录 `dog-run.gif` 页签正常。

取证（官方包 `@deepseek-ai/dsh-client-ui-sidebar-documentpreview/lib/client.js`）：该文案是 ImageBody
的 `failed` 兜底——它用 `<img decoding='async' onLoad onError>` 加载，任何对 APNG **异步**解码不支持的
内核都会当场 onError（Chrome 到 106 才支持 APNG 的 async 解码，此前对含 acTL 的 png 直接报错）。
用户真机 iQOO 13（vivo 系统 WebView）属此类核：同一文件在电脑浏览器可显示首帧，说明文件与鉴权都没
问题，坏的只是 async 解码这一条路径。预览面板由 DSH 前端在 App 的 WebView 里渲染，官方包不是我们能
改的产物 ⇒ 修复放自家注入层（WebActivity 注入序列，与 v1.34.17 docFrameJs 同族打法）。

## What Changes

- 新增 `apngFixJs()` 注入，紧跟 `docFrameJs()` 调用之后：用**稳定属性**
  `div[data-document-zoom-surface]`（非 CSS-module 哈希）定位预览面板，surface 仍 `hidden` 且
  `img.naturalWidth===0` 即失败/loading 态（loading 顺带重试无害）；把 img 的 `decoding` 改
  `'auto'` 并给同 URL 追加 `bwapng=1` 参数重发。load 成功 ⇒ 官方 `onLoad` 自己 `setState('ready')`
  恢复画面（React 只 diff prop 与 prevProps，不会把改过的 src/decoding 还原）。
- 1.6s 后解码宽仍为 0（该核连首帧都解不了）⇒ 把同容器 `[role=alert]` 文案改写为
  「这个动图（APNG）本机 WebView 解不了，请用 GIF/WebP 版本，或在电脑上看」，不再只留模糊文案。
- MutationObserver 350ms 节流 + 600/2000ms 延迟扫描：晚开 tab / 切走的预览面板也修；
  每张 img 打 `__bwApng` 标记只重试一次（React 重建 img 允许再试一次，收敛不成环）。
- 已知取舍：重试给 URL 追加 query 参数，若宿主对文件端点做整串 query 强校验会失败并落到具体文案
  （不比原失败更糟）；GIF / WebP / 普通静态 PNG 从不进入该失败态 ⇒ 行为与 v1.34.17 一致。
- 版本号不在本变更内写死：release-fast.ps1 同步 versionCode 178 / versionName 1.34.18。

## Impact

- 影响面：仅 `android-app/.../WebActivity.kt`（调用处 1 行 + 注释 8 行 + 注入函数 ~22 行）与本 openspec 变更；
  推送契约、host-plugin、几何矩阵、桌面浏览器一行未碰。
- 验收：用户真机（iQOO 13）装 v1.34.18 后打开其桌面测试目录里的 APNG `dog-run.png`
  应显示首帧（不再占位文案）；GIF 页签行为不变；反例路径（真不支持的核）出现具体格式提示。
