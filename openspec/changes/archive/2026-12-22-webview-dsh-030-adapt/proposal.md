# DSH 0.3.0 Web 注入层锚点修复（v1.34.21）

## Why

DSH 0.3.0-rc.4（2026-12-17，npm latest）之后，App 上一次改还是 1.34.20（12-11）；最后一次四态几何矩阵是 11-19（0.2.2 时代）。
2026-12-22 的审计（headless Edge 360×720 打开正在运行的 0.3.0-rc.4 Web，原样 evaluate 两段注入 JS）确认了三处注入层错位：

1. **侧栏根取错元素**：`bwPanelBg()` 用 `bwPrefix()` 从 `pI_x6G_sidebarCol` 推出 `pI_x6G`，再找 `[class*='pI_x6G_root']`；
   但侧栏根是另一个 CSS 模块（`hHd-Xa_root hHd-Xa_quietBars`），永远查不到，回退 `bwFpSb()` 挑中的是
   `wSkVaW_scrollBody@358`（宽 358 的滚动体，不是 280 的根）⇒ `__bwBgEl` 为 null、根背景保持原生 rgb(27,27,28)，
   玻璃 alpha（0.45 / 0.92）没有落到侧栏根上。实测 `__bwDbg`：`pre=pI_x6G sb=wSkVaW_scrollBody@358 exp=1 pinned=0 vw=360 narrow=0`。
2. **`_collapsed` 类规则早失效**（0.2.2 起就没有该类；现在收起态写在 frame 的 `data-sidebar-collapsed=true` 上）：
   `[class*='_frame']:has([class*='_collapsed']) [class*='_rightbarCol']{position:relative!important;z-index:90!important}`
   永不命中 ⇒ 注入把 sidebarCol 抬到 z=80 后，收起态打开右面板可能又被侧栏盖住（v1.33.20 的修复回归）。
3. **展开/收起不触发 `bwPanelBg` 重跑**：0.3.0 展开只改 frame 的 `data-sidebar-*` 与列内联样式，不改 sidebar 根 class；
   而观察器是 `observe(psb,{attributes:true,attributeFilter:['class']})`，所以展开后 `__bwDbg` 还是收起态那条、alpha 不更新。

另有两处低成本加固顺手做：`PushService` 的 OkHttp 默认 `Dispatcher.maxRequestsPerHost=5`（第 6 台设备同一 ntfy host 的 WebSocket 会排队）；
manifest 没写 `allowBackup`（默认 true，shared_prefs 里存着 token）。

## What Changes

- `WebActivity.kt` 注入 CSS：右面板 z-index 规则追加 `[class*='_frame'][data-sidebar-collapsed] [class*='_rightbarCol']` 选择器（保留旧 `:has([class*='_collapsed'])`，两条都留）。
- `WebActivity.kt` `bwPanelBg()`：`sb` 先结构定位 `[class*='_sidebarCol']>*>[class*='_root']`（实测匹配 `hHd-Xa_root`），再退旧的 `_2H3hWW_root` / 前缀推导；
  `exp` 改为读 frame 的 `data-sidebar-collapsed`（没有该属性时退旧 class 判据）。
- 新增 body 子树属性观察器（`data-sidebar-collapsed` / `data-sidebar-drawer`，subtree），属性变化即 `bwPanelBg()` ⇒ 展开后重跑 alpha/几何；
  子树观察可跨 frame 重建。
- `PushService.kt`：`client!!.dispatcher.maxRequestsPerHost = 64`。
- `AndroidManifest.xml`：`android:allowBackup="false"`。
- 版本号 1.34.21 / 181（release-fast.ps1 同步）。

## Impact

- 影响面：`android-app/.../WebActivity.kt`（注入字符串 4 处）、`PushService.kt`（1 行 + 2 行注释）、`AndroidManifest.xml`（1 属性）与本 change。
- 不碰 host-plugin、推送契约、几何矩阵脚本。
- 验证（headless，360×720，DSH 0.3.0-rc.4）：注入两段 JS 无异常；收起态 `sb=hHd-Xa_root@280 exp=0`、根 bg `rgba(27,27,28,0.45)`、
  rightbarCol z=90；点「打开侧边栏」后（无额外调用）`exp=1`、bg `rgba(27,27,28,0.92)`、rightbarCol z=auto；
  再点「收起侧边栏」→ `exp=0`、bg 0.45、z=90、x=-280；`Runtime.exceptionThrown` = 0。
- 真机：按既定首轮流程（release-fast 发包，用户下载安装验证）。
