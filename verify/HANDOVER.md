# 交接索引（HANDOVER）

> **谁读这个**：新开对话的 leader（以及他 spawn 的 developer/tester）。
> **怎么用**：先看「当前轮次状态」，再按角色跳到你需要的交接产物；本文件只做索引与状态快照，
> **细节在各自产物里**（`verify/QA-ROUND-*.md`、`openspec/changes/*`、`host-plugin/README.md`、本 skill）。
> **谁维护**：leader（每轮收尾登记一行；developer/tester 只写自己的产物，不改本文件）。
> 纪律与产物清单见 skill `dsh-push-app-dev` §5。

---

## 1. 当前轮次状态（快照）

| 字段 | 值 |
|---|---|
| **⏳ App v1.34.27 / 187 已发布，待用户真机验收：适配 DSH 0.4.0 新建对话页——顶栏图标移开 28px 避让 + Quick Return 忽略隐藏侧栏滚动区 + 鲸鱼钮按 data 属性跨动画定位** | 用户升级 0.4.0-rc.1 后报新建对话页控件重叠、无刷新/关闭按钮。headless（360×720 DPR4、Android WebView UA、DSH 0.4.0-rc.1）定位三处：① DSH 0.4.0 新增 `shell.leading`「打开侧边栏」x12..40 与 `dsh-unlag` 1.17.20 的 `conversation.header.leading`「解除卡顿」x20..48 重叠 560px²（原始页面即重叠）→ 注入 CSS `[data-sidebar-drawer] [data-conversation-header-leading]{margin-left:28px!important}`，改后 x48..76 无交叠；② `bwFabOpen` 只看侧栏几何，过渡动画开始时属性已变但 root 仍可见 → 收起后鲸鱼停在展开位 x310..354 压「智能编排」与输入卡，打开反向又停半隐 → drawer 模式改看 `data-sidebar-collapsed` + `__bwSidebarSettle` 80/260/520ms 复查，实测收起 x338（半隐）、展开 x310（全显）、root bg 0.45↔0.92；③ Quick Return `bwQrChk` 把隐藏的 `hHd-Xa_scrollArea`（x=-276,vis=hidden,ch548,sh712）当正文滚动区，建新对话后顶栏永不恢复 → `bwScrollable` 只认视口内可见元素、无候选或 scrollTop≤4 即 `setBar(true)`；`bwSess` 会话 id 变化（含变空）也立即 `setBar(true)`。复现脚本在 `261227-dsh-push-040\`；未改 Kotlin/host-plugin。发版 `release-fast -Version 1.34.27 -VersionCode 187`。详见 §7.76。 |
| **✅ App v1.34.26 / 186 已发布，用户验收（2026-12-22「好像没问题了」）：悬浮鲸鱼钮图标错乱修复——只从 `[data-slot=sidebar.brand.mark]` 克隆 logo，找不到就保留 🐳 并 400ms×20 重试** | 用户报遗留问题：打开 APP 进某台 DSH 加载慢时悬浮按钮图标错误（截图显示的是账号头像「m」）。根因：`bwFab()` 的 logo 克隆用 `sc.querySelector('img')||sc.querySelector('svg')`——慢加载时品牌标 slot 还没渲染，先找到的是 sidebar.settings 里的账号头像 img；且 `f.__bwLogo=1` 后不再重试。修：只认 `[data-slot='sidebar.brand.mark'] svg,img`；找不到保持 🐳 + `f.__bwLogoTry` 400ms 重试 ≤20 次（8s）。headless 模拟（清空 brand mark + 假头像 img）：fab 保持 🐳 无 img；恢复 brand mark 后 1.2s 内克隆到正确 svg；正常路径 hasSvg=true。发版 release-fast -Version 1.34.26 -VersionCode 186。详见 §7.75。 |
| **✅ App v1.34.25 / 185 已发布，用户验收（2026-12-22「升级了最新版，似乎没什么问题」）：注入 JS 清理（9 处旧哈希判据删除）+ F4 会话切换补 __bwCmpFixTick + F3 纱罩 expando 缓存** | 1.34.24 验收通过后的清理轮：inject_narrow.js 删 `_2H3hWW_root` 3 处兜底（结构选择器已是主路）+ pointerdown 改 __bwSbEl + bwSess 检测会话变化时调 __bwCmpFixTick（F4 空白草稿切会话缺口）；inject_glass.js 删 isOv/isSb/skipBg/backdrop 里旧哈希判据 + updVeil 改 v.__dshVeilBg expando（F3）。语法闸 SYNTAX_OK；headless 0.45↔0.92 / z90↔auto / sb=hHd-Xa_root@280 / 无异常；bench idle 8s 0.9ms、direct 1.8ms、diagOn genDelta 0。发版 release-fast -Version 1.34.25 -VersionCode 185。详见 §7.74。 |
| **✅ App v1.34.24 / 184 已发布，用户验收通过（2026-12-22「验收通过」）：注入层性能优化（apply 增量脏扫 + 定时器事件化）+ 注入 JS 迁 assets（WebActivity 2733→1415 行）** | 团队 dsh-push-13424-perf（perf-analyst→developer→verifier）5 任务全完成；Agency 专家：Software Architect 评审 assets 迁移、Frontend Developer 3 条 perf 建议（落盘 261222-dsh-push-audit\expert-*.md）。① apply 拆 processEl + applyIncremental（纯新增脏扫；removed/resize/侧栏根/cbmT/2s 对账→全扫；bulk>200→全扫 F1）；observer 改 flushDirty。② cbmDone 认 __dshWhy==='bg15'；dshDiag 仅开启时 interval + observer 忽略 HUD；bwCmpFix 事件化。③ 注入 JS 迁 assets/inject_narrow.js 22932B + inject_glass.js 20309B（__DSH_DIAG_ON__ 占位符），WebActivity 2733→1415 行；extract-injected-js 重写。headless：8 批 39→15.2–15.8ms、idle 16.4→2.5–3.0ms、diagOn apply 8→0、bulk3000 66.9→21.7–28.7ms 全量。发版 `release-fast -Version 1.34.24 -VersionCode 184`。详见 §7.72。 |
| **🚧 App v1.34.23 / 183 已发布，待用户真机验收：回退 pose 动画素材（33 帧原样，APK 回到 16.9MB）——保留 onTrimMemory + 死锚点清理** | 用户 1.34.22 反馈「感觉效果没之前好，只是立绘的帧率应该不影响我们APP的性能吧」⇒ 帧率只影响那支动画自身顺滑度（33→17 帧 ≈ 12→6fps），不是 App 运行时性能项；1.34.22 省的是 APK 体积。1.34.23 把 6 张 res/raw/pose_anim_*.webp 恢复成 1.34.21 的 33 帧原素材（逐字节相同），删 tools/shrink_pose_anim.py；onTrimMemory 与死锚点清理保留。发版 `release-fast -Version 1.34.23 -VersionCode 183`。详见 §7.71。 |
| **⚠️ App v1.34.22 / 182 已发布：用户反馈「感觉效果没之前好」→ 1.34.23 回退 pose 动画；onTrimMemory + 死锚点清理 保留** | 1.34.21 验收通过后继续审计优化。① 6 张「活立绘」动画 WebP 占 12.2MB/16.9MB → 隔帧 33→17、duration 84→168ms、q80、method 6 → 12,037,092 → 5,510,454 B（省 6.53MB）——**用户 1.34.22 反馈「感觉效果没之前好」⇒ 1.34.23 已回退**。② `WebActivity.onTrimMemory`：RUNNING_LOW/CRITICAL/COMPLETE 时丢掉非当前页 WebView（保留屏幕页；UI_HIDDEN 不触发）。③ 删掉 14 个 v1.32 时代 CSS-module 哈希锚点（0.2.2/0.3.0 lib 实测 0 命中，死代码）。headless 复跑 0.45↔0.92 / z90↔auto 全过、无 JS 异常。发版 `release-fast -Version 1.34.22 -VersionCode 182`。详见 §7.70。 |
| **✅ App v1.34.21 / 181 已发布，用户真机验收（2026-12-22「安装了最新版，好像没问题」）：DSH 0.3.0 Web 注入层锚点修复（侧栏根结构定位 + data-sidebar-collapsed + 展开重跑 observer）** | 2026-12-22 审计 DSH 0.3.0-rc.4：注入层能跑但 3 处错位。① `bwPanelBg()` 按 `bwPrefix()` 找 `[class*='pI_x6G_root']`，侧栏根却是 `hHd-Xa_root`（不同 CSS-module 前缀）→ 回退 `bwFpSb()` 挑中 `wSkVaW_scrollBody@358`，`__bwBgEl=null`、玻璃 alpha 没落到根上。② 0.2.2 起就没有 `_collapsed` 类，`[class*='_frame']:has([class*='_collapsed']) [class*='_rightbarCol']{z-index:90}` 早失效（收起态右面板可能被 z=80 的 sidebarCol 盖住）。③ 展开只改 frame 的 `data-sidebar-*`、不改根 class → `bwPanelBg` 的 observer 不触发。修法（WebActivity.kt 4 处）：结构定位 `[class*='_sidebarCol']>*>[class*='_root']`；exp 读 frame 的 `data-sidebar-collapsed`；右面板规则追加 `[data-sidebar-collapsed]` 选择器；新增 body 子树属性观察器（data-sidebar-collapsed/drawer）→ `bwPanelBg()`。顺手：OkHttp `dispatcher.maxRequestsPerHost=64`、`allowBackup=false`。headless 360×720 实测：收起 0.45/z90 → 展开 0.92/zauto → 收起 0.45/z90，全程无 JS 异常。发版 `release-fast -Version 1.34.21 -VersionCode 181`。详见 §7.69。 |
| **✅ App v1.34.20 / 180 已发布，用户真机验收通过（2026-12-11 08:56「验证通过」）：换主题后「进设备网页」不换装——把保温中的网页窗口结束掉，下次进设备走全新 onCreate** | 用户 2026-12-10 报「在 APP 主页设置主题后，进入对应设备后网页主题没有变化，只有完全退出 APP 后重新进去才会变」。根因：`WebActivity` 是 `singleTask` + 「关闭 = 退后台保温」（`leaveWarm` 只把 MainActivity `REORDER_TO_FRONT`，网页窗口与 WebView 全留在任务栈下一层），而 `MainActivity.showThemePicker()` 里那次 `recreate()` **只重建主页这一层** ⇒ 保温窗口的 `setTheme`、壁纸 ImageView、52% 立绘、顶栏配色与 `settings.forceDark`（`buildPage` 里按主题定值）全都停在旧主题那次 `onCreate`。修法（2 文件 34 行）：`WebActivity` companion 记一个 `WeakReference` 保温实例 + `dropWarmForTheme()`；`showThemePicker` 里主题**真的变了**才先 `finish()` 它，再 `recreate()` 主页 ⇒ 下次点设备卡 / 点推送都走全新 `onCreate`，主题/壁纸/注入/暗色档一次到位。刻意**不**用 `recreate()` 重建网页窗口：`singleTask` 的 recreate 复用的是**启动时那条 intent**，可能把用户刚点的那台设备换回更早的地址。代价：换主题后第一次进网页是全量重载（用户此前本来也得彻底退 App 才换，等价）。`onDestroy` 清引用，同一主题重选不触发。发版 `release-fast -Version 1.34.20 -VersionCode 180`。详见 §7.68。 |
| **✅ App v1.34.19 / 179 已发布：1.34.18 的 APNG 预览修复真机无效（预览 src 是 blob:，URL 不能追加 query），重试改「原 URL 重设」** | 真机截图：文案已换成新提示但图仍不出 ⇒ auto 重试也失败。复核官方包源码找到第二层真因：ImageBody 是 `content.kind==='bytes'` ⇒ `new File([data],name,{type:mediaType})` ⇒ **`URL.createObjectURL`** ⇒ img.src 是 **`blob:` URL**，而 1.34.18 给它追加了 `?bwapng=1`——**带 query 的 blob URL 非法**，重试必死（用户内核能不能解 APNG 当时根本没测到）。修法一行级：`removeAttribute('src')` + 30ms 后**原 URL 重设**。模拟器 CDP 三格验机（geom-matrix 冷开口径，自造 4 帧 64×64 APNG）：A `blob:`+query→**error**（复现 bug）、B 纯 blob→**ok:64x64**、C remove+重设→**RELOADED loads=2**（重设必触发解码管线、onLoad 再火=App 侧官方回 ready）。发布 `release-fast -Version 1.34.19 -VersionCode 179 -NoNotify`，apk 16,937,297 B 线上两端点 sha256 一致，中文通知补发。**真机验收（2026-11-30 用户截图+确认）：只剩新提示 ⇒ 这台 vivo 核连 sync 路径都真解不了 APNG，定论**；提示文案即最终态，手机看 dog-run.webp/GIF。详见 §7.67。 |
| **✅ App v1.34.18 / 178 已发布：DSH 侧栏「文档预览」打不开 APNG（「无法显示这张图片」）修好——官方预览的 async 解码兜底，注入层 auto 重试 + 具体格式提示** | 用户 2026-11-29 报 dsh-push 里 `dog-run.png`（APNG 动画）显示「无法显示这张图片」，同目录 GIF 正常。文案在官方包 `dsh-client-ui-sidebar-documentpreview` 的 ImageBody：`<img decoding='async' onLoad onError>`，含 acTL 的 PNG 在不支持 **async** 解码的内核（iQOO 13 vivo 核；Chromium 到 106 才支持）当场 onError ⇒ `setState('failed')` 落 `[role=alert]` 占位。文件与鉴权都没坏——同一文件桌面浏览器可显示首帧。修法：`WebActivity.apngFixJs()`（`docFrameJs()` 之后）——认官方 JSX 写死的稳定属性 `div[data-document-zoom-surface]`（面板 `hidden` 且 `img.naturalWidth===0` 即失败态），img 改 `decoding='auto'` + 同 URL 追加 `bwapng=1` 重发，官方 onLoad 自己回 ready；1.6s 后解码宽仍 0 ⇒ `[role=alert]` 改写「请用 GIF/WebP」具体提示。350ms 节流 observer + 600/2000ms 延迟扫描补晚开 tab；`img.__bwApng` 每张只重试一次。发布走首轮 `release-fast -Version 1.34.18 -VersionCode 178 -NoNotify`：vm1 gradle 45s、apk 16,937,293 B、线上 `?v=178` 200+sha256 一致、blog 下载钮同步、export 闸门 568 文本 0 泄漏；中文更新通知 fetch ntfy 补发。**真机验收中**（若只见新提示=该核连首帧都解不了，内容侧已备 dog-run.webp/gif）。详见 §7.66。 |
| **✅ App v1.34.17 / 177 已发布：「DSH 里的 HTML 预览一片空白」修好——Android WebView 不加载 `blob:` iframe，注入改写成 `srcdoc`** | 用户 23:01 报「dsh-push 突然无法打开 HTML」。**不是文件/推送坏**：同一台机器桌面 Edge 158 在 360×800 下同一文件正常渲染（与用户截图同款界面，几何逐像素对得上）。App 内 CDP 三格对照（WebView 133.0.6943.137）定性：**A** `blob:`+`sandbox=allow-scripts` 永不触发 load（空白）、**B** `srcdoc`+`sandbox=""` 正常、**C** `blob:` 无 sandbox 同样不 load ⇒ **与 sandbox 无关，是 WebView 不把 `blob:` 当 iframe 文档加载**（静默失败，控制台零报错）。而 DSH 0.2.2 的 HTML 预览正是 `<iframe src=blob:>`（`ui-sidebar-documentpreview/src/client/html/HtmlBody.tsx` L68，仅在「设置→通用→显示代码工作视图」开启时走这条交互分支）⇒ 升级到 0.2.2 之后突然坏。修法：`WebActivity.docFrameJs()`——认 `iframe[data-html-preview][src^=blob:]`，父文档同源 `fetch` 回文本改写成 `srcdoc`（sandbox 原样），MutationObserver + 500ms×60 兜底 + 2.5s 低频，`__bwDoc` 幂等闸门防自激；真载荷（36 KB 引导文档）在同一 WebView 实测：改前空白、改后完整渲染且 SMIL 动画在跑。发布 `SUMMARY: 10/10`（geom-matrix 超时按 ENV 放行），线上 `?v=177` = 16,936,777 B。**用户真机验证通过**（接下来一句原话：「之前的能正常打开」）。模拟器侧 177 包冒烟七格全过：① 带标记的 `blob:` 预览帧被自动改写成 `srcdoc` 并完整渲染（SMIL 在跑）② 静态分支（`srcdoc`+`sandbox=""`）原样不动 ③ 普通 http iframe（浏览器 tab 那种，无标记）不动且能加载 ④ 无标记的 `blob:` iframe 不动 ⑤ `<img>` 的 blob（图片预览）照常加载 1280×1240 ⑥ 玻璃化/窄屏/鲸鱼钮注入仍活（body transparent、`__bwPanelBg`/`__dshApply` 在、`#bw-whale-fab` 在 360 宽）⑦ 侧栏开关点得动、无新增控制台报错。 |
| **✅ App v1.34.14 / 174 已发布：链接里的 token 不同也不再重载（热复用补刀）** | 用户 m01397「点头像选设备进去还是会自动刷新」+ m01446「刚点进去确实是之前缓存的画面，差不多 1s 左右就重新加载，有点像之前那个进入后判断在哪个对话的功能」。模拟器实测（173）定位到**不是**落地复核：`dshwarm` 日志显示同 host 换 token 走的是 `reload ... tokenChanged=true` 分支——1.34.13 把「token 变了」一票判成必须重载，可设备上清单里那条链接与这次点进来的那条是不同时刻抓的，DSH 每次重启又换 token，两者常态不相等。修法：`warmTarget` 只判「是不是这台 + 页面健康」；token 不同时**先复用**，再由 `scheduleAuthGuard` 在 2.5s/6s 探两次页面自己的「dsh web authentication required」文案，真是那台重启了才 `location.replace` 到来链；`loadedToken` 跟着更新，下次就是干净快路。顺带修 `verify/extract-injected-js.mjs`：起点行自带 `, null)` 的单行调用式不当注入段（终点从起点行自己算），否则去远处找 `, null)` 会把几十行注释收成碎串误报语法错。模拟器四步验收：整页加载计数恒为 1。|
| **✅ App v1.34.13 / 173 已发布：再进同一台 DSH 不再整页重载——网页窗口热复用 + 顶栏「刷新」** | 用户 m01157「如果通过点击推送的进入dsh 网页…相当于开的一个新的web实例会重新加载…能不能把已有的缓存起来」+ m01207 更正「不止从推送里面进去时，从任何地方进去对应设备的dsh web都应该使用这套逻辑」。根因不在推送链路：WebActivity 早就是 singleTask（入口本来就复用同一个实例），是 onNewIntent 无条件 loadUrl + onDestroy 直接 destroy 两道把缓存抹平。修法：loadedUrl/loadedToken 记账（?token= 被 303 抹掉 ⇒ lastUrl/web.url 判不出 token 轮换）⇒ 同 host 同 token 只改 location.hash 切对话、不重载；顶栏加「刷新」、「关闭」改保温不销毁。详见 §7.61 |
| **✅ App v1.34.12 / 172 已发布：内置浏览器适配 DSH 0.2.2 侧栏改版（浮空「工作区」与重复导航图标）** | 用户「dsh 更新到最新版后，左侧的插件栏好像出现重复的了。还有就是工作区这一栏，我把侧边栏缩放后还在屏幕上显示」。CDP 取证（裸 Edge 基线 vs App WebView 现场，360x698 dpr4）定位到**两个独立根因**。**① 浮空「工作区」是我们自己的注入 CSS 造成的**：0.2.2 把侧栏收起改成「列 `translateX(-280)` + `visibility:hidden`」，而 `bw-narrow-fix` 里那条 `transform:none!important`（`e67e56b` / v1.32.4 为绕开 `backdrop-filter` 裁剪加的）把位移杀掉 ⇒ 列停在 x=0，列内 `GAkraW_sectionLabel GAkraW_wide`、`GAkraW_iconButton` 的 computed visibility 又被 DSH 自己的 `*_wide` 规则穿透成 visible ⇒ 标题加三个图标浮在正文上；裸 Edge 不注入时列在 -280 屏外，所以只有 App 里看得见。**② 重复图标是 0.2.2 挪 DOM 造成的**：导航行 svg 从 button 直接子挪进 `span.wtg9ga_panelGlyph > div[data-slot]`，于是 DSH 核心 `[data-dsh-market-nav-icon] > svg{display:none}` 与插件 `@michengai/dsh-agency-agents` 1.2.26 `[data-aag-nav-icon] > svg{display:none!important}` 两条**直接子**选择器同时失配、而 `::before` 自绘图标照常画 ⇒「插件市场」（DSH 核心画的）与「专家」（插件画的）各多一个图标；桌面 1280 宽不打标（实测该元素数 0）故不复现。修法四处（只动 `WebActivity.kt` 注入段）：删 `transform:none`（保留真正起作用的 `backdrop-filter:none`/`filter:none`）、追加 `[data-dsh-market-nav-icon] svg,[data-aag-nav-icon] svg{display:none!important}`、`bwFabOpen()` 改几何判据 `r.width>0&&r.right>1`、观察器锚点加 `[class*='_sidebarCol'] [class*='_root']` 兜底。验收：emulator-5554 装 172 后 CDP 实测收起态列 `x=-280`、`tf=matrix(1,0,0,1,-280,0)`、屏内浮空元素 **9→0**、鲸鱼钮 `left` 由 +6px 变负（正确半隐），展开态 `x=0`、遮罩 `opacity=1`、注入样式 2307→**2360 B**；双图标在裸 Edge 360 宽实测修复（原生 svg 变 0x0 hidden），**模拟器那个 DSH 会话只有 5 条导航行、没有「插件市场/专家」，故 App 侧未复现该项**。发布 -Deploy **10/10**（geom-matrix `verdict=ENV states=0` 不拦发布）、线上 `?v=172` 200 + **16926693 B**、update-notify `nfotPxE0MO6C`、四处公共镜像 `6d431df`、私有 HEAD `36ff6e1`。细节见 §7.60。 |
| **✅ 插件 0.7.38 + App v1.34.11 / 171 已发布：通行证按机器隔离、机器名终于存得下来、网页顶栏跟随设备清单** | 三段连修（2026-11-02 → 11-03）。**① 0.7.36 / 1.34.9**：通行证按 topic 隔离——中继 `/usr/local/bin/dsh-provd.py` 加 `GET /list?topic=`、`POST /revoke` 带 `{name, topic}`，三台机器各自只看到自己的（旧行为是所有人共用一份、谁都能吊销谁）；吊销 404 的真因是面板给的名字不是服务端真实用户名，现在先聚合真实用户名再删；面板机器名改成可填。**② 0.7.38 / 1.34.10**：「点保存没有提示、重扫还是旧名」两层独立真因——面板写 `webName` 不落盘（只写 volatile `nameText`）⇒ 插件 `persistName()` 用 `ctx.configEditor.edit()` 自己落盘；App `Devices.idOf()` 把机器名算进 id ⇒ 改名后重扫出两行，`upsert()` 归并顺序改为 id → 名字 → **web 的 host:port**。**③ 1.34.11 / 171**：删掉重复的「DSH 入口」胶囊（入口改成点状态卡），新增 `Devices.nameForWeb(ctx, web)` 让网页顶栏以设备清单为准（根因：手机里两份清单，`Devices` 由配对/改名写、`DshHosts` 由推送 `#name` 喂，顶栏原先只看后者）。验收：模拟器相册配对 `name=VM1` 后点该行 → 顶栏 `uiautomator dump` 读到 `DSH 网页 · VM1`；判新旧看 `classes3.dex`（`grep -ac nameForWeb` = 2）。发布与自测：selftest **197/197** + pair 59/59 + remote-bin 21/21 + remote-status 41/41（2026-11-03 复跑全绿）、npm `latest` = 0.7.38、线上 `?v=171` 200 + 16926629 B、提交 `f7afa8d`。细节见 §7.57 / §7.58 / §7.59。 |
| **✅ 插件 0.7.18 + App v1.34.4 / 164 已发布：二维码终于带机器名，App 再用网页地址认机器——手工配凭据的 VM1 不再顶掉 laptop** | 用户「我刚刚更新到最新版，扫VM1的配对码，显示的laptop，点进去还是VM1」。第二层根因：VM1 凭据是手工配的、`credentials.json` 里**没有 `host`**，而插件 `payload()` 的 name 只取 `resolved.host` ⇒ 二维码里根本没有 `name=` ⇒ App 落进 §7.47 的「无机器名→退老逻辑」分支，把 laptop 那行的 token/web 换成 VM1 的。修法两侧都改：插件 `pairName()` = `host → webName → os.hostname()`；App 加 `webOrigin()/hostOf()`，无机器名时按**网页 host:port 指纹**判是不是另一台（清单里已有别的机器且没有一台对得上 ⇒ 新增一行）。验收用载荷字节数：VM1 的码 183 → **210 字节**，差的正是 `&name=%E6%B5%8B%E8%AF%95VM1`。插件 selftest 161+59+21+41 全过；APK 16923633 字节、`?v=164` 200+sha256 一致、通知 id `7rhI2Y32zh0k`；VM1 已升 0.7.18 并重启（新 token 已给用户）。细节见 §7.48。 |
| **✅ v1.33.20 / 126 已发布：右面板打开时左边缘不再被侧栏糊住——只在收起态把 rightbarCol 抬到 90，复原笔电的绘制顺序** | 用户「右边侧边栏打开的时候，VM上的左边侧边栏会完全遮挡住一部分，笔电上的是半透明的，能保持和笔电上一样的效果吗」。CDP 实测根因：右面板是 rightbarCol 里的 absolute 满屏浮层（**收起态实测 box 也是 0,0,360,671、底色 transparent**），DOM 顺序排在侧栏之后 ⇒ 原生笔电是「面板在上、侧栏透过它的透明底看得见」；而 125 给 *_sidebarCol 抬的 z-index:80 把**收起态**侧栏反过来压在面板上，面板左边那 56px 被 0.45 白纱糊住。同机 A/B 截图与用户三张图逐像素对上：C:/Temp/ab-vm1-a.png（卡片被切在侧栏右边缘、文件夹图标被吃一半）vs ab-vm1-b.png（卡片伸到侧栏底下、图标透过侧栏可见）。**第一版不分状态直抬 z:90 被四态矩阵拦下**（测试VM1/expanded 侧栏 alpha 0.45 不在 [0.87,0.97]——矩阵是命中测试量底色，量到的是面板的 0.45），改成只在收起态抬：[class*='_frame']:has([class*='_collapsed']) [class*='_rightbarCol']{position:relative!important;z-index:90!important}；:has() 判据实测精确（收起态全页只有侧栏根带 _collapsed、展开态一个都没有），老 WebView 不认 :has() 就整条丢弃 = 退回 125 行为。装机实测 injected=true、hasRule=true、收起态 rbZ=90、colZ=80 仍在。发布 -Deploy **10/10**、geom-matrix 冷跑 **PASS states=4 fails=0**（流水线里那次是 ENV 超时不算，装机后单独冷跑过；顺带查出 CDP 的 setDeviceMetricsOverride 会残留在 WebView 里、让矩阵静默退出，跑前先 clearDeviceMetricsOverride + force-stop 重启 App）、update-notify Ou8lHtNSv8Hf、线上 11,099,972 B = 本机构建字节数。**真机验收：用户 2026-10-18 装 126 后回复「安装最新版，验证通过」**——右面板打开时左边缘透出、展开态仍可点，这条需求到此关闭 |
| **✅ 补记 v1.33.13→v1.33.19（120–125）这一路的结论（2026-10-18）** | **120** 回退 118/119 的 backdrop-filter 改动——那是**浅色模拟器给的假结论**（真机走 WebView 算法变暗，去掉模糊后用户 09:36 的图确认内容太刺眼）；**121–123** 在「通用选择器 vs 只匹配笔电那份哈希」之间来回（122 用 :not(*) 停用时把笔电一起废了，123 恢复笔电哈希）；**124** 用**横屏对照截图**坐实用户的判断「笔电=侧栏是独立图层、VM=同一图层把聊天往右顶」，把两条布局规则改回通用（_frame / _sidebarCol>*>_root）、声明与笔电一字不差 ⇒ 三台都成为独立图层、聊天窗不再被顶走；**125** 修「展开后点不到」——聊天在 overlayLayer（absolute z=20），侧栏虽 z=70 却被关在**没有 z-index 的列**里，给 *_sidebarCol 加 position:relative + z-index:80 把整个侧栏子树抬到聊天层之上。**125 的副作用正是 126 要修的**（见上一行）。这一段当时没逐条记行，教训已全部进 skill §14 |
| **✅ v1.33.12/1.33.13（118/119）已发布：侧栏毛玻璃对齐笔电，两台实测读数一致** | 用户 00:11 四张图 + 「你改完模拟的时候要实际截图看」之后，改成**在同一台模拟器里把笔电和 VM1 都开起来、各截一张图对比**（笔电链接从 App 的 shared_prefs `hosts` 里取：`http://<tailnet-laptop>:3080/?token=…`）——这一步是关键，之前我只在 VM1 上看，没有对照物。对比读出**唯一的差异**：侧栏根 `backdrop-filter` 在 VM1 是 `blur(12px)`、笔电是 `none`（所以 VM 后面内容清晰、笔电是糊的；底色 `rgba(249,250,251,0.92)`、宽 280、`position:fixed`、z=60、遮罩 0.92 五项两台本来就相同）。第一次用样式表加 `backdrop-filter:none!important` **没压住**——它是内联样式（内联 important 优先级最高），改用 App 自己的 `bwSet`（写内联 important）压掉才生效。对齐后两台实测四项完全一致（280 / rgba(249,250,251,0.92) / none / fixed），截图观感也一致（磨砂侧栏 + 后面内容淡淡透出）。发布 **SUMMARY 10/10**、geom-matrix **PASS states=4 fails=0**、`update-notify CbrkHY2iBSOc`、提交 `?`（本次）。教训：**验证真机问题必须同时开对照宿主截图**，只测「有问题的那台」会看不出差异在哪 |
| **✅ v1.33.11 / 117 已发布：换方案成功——三台宿主终于走同一条 CSS，笔电形态复现（用户最终要的效果）** | 用户「我就是希望能和笔电上的效果一致，这么难吗，实在不行能换其他方案吗」之后，把笔电那条规则读出来对照，真因一目了然：笔电的效果**就是注入 CSS 里这两条规则**——`[class*='BynINW_frame']{grid-template-columns:56px minmax(0,1fr) minmax(0,0px)!important}` + `[class*='_2H3hWW_root']:not([class*='_2H3hWW_collapsed']){position:fixed!important;left:0;top:0;bottom:0;width:280px!important;z-index:60!important;…}`，**选择器写的是笔电那份构建的哈希**，VM 侧类名不同（`pI_x6G_frame` / `hHd-Xa_root`）⇒ 一条都不匹配 ⇒ 只有笔电有效果。**换的方案就是：把这三处选择器改成与哈希无关**（`[class*=_frame]` / `[class*=_sidebarCol]` / `[class*=_sidebarCol]>*>[class*=_root]:not([class*=_collapsed])`），并**停掉 bwNarrow 那套 JS 状态机**（105~116 折腾的根源：JS 逐拍量、逐拍写，既与页面动画抢时序、又与笔电那条 CSS 打架）。纯 CSS 原子切换 ⇒ 不振荡、无过渡态。VM1 实测：`tracks=56px 304px 0px`、侧栏根 @280、`center=304`（≥0.8vw）、12 次连打全体 `56/304/static` 不振荡；截图与笔电一致（聊天头、气泡、输入框、发送键、底部 token 条从侧栏下方透出）。发布 **SUMMARY 10/10**、geom-matrix **PASS states=4 fails=0**、`update-notify ynrWsZN9V8xH`、线上 11,004,500 B、提交 `067442b` |
| **⚠️ v1.33.10 / 116 已发布，但用户 23:48 三张图暴露两个过渡态待修（未决项）** | 用户三张连拍：23:48:48 侧栏面板 78% 宽但**列表空**（只剩 rail 图标）；23:48:53 侧栏正常渲染但右边**不透出正文**（遮罩 alpha 0.92 近乎不透明）；23:49:07 半透明浮层 + 正文透出（目标形态）。判读：①空面板是**把列摘出流的瞬间页面展开动画还没走完**⇒面板渲染了内容没跟上；②不透出是**遮罩 alpha 由 App 自己的状态机给到 0.92**（我的覆盖层模式下应下调或关掉遮罩，让正文始终可见）。116 本身是干净的：`-Deploy` **10/10**、geom-matrix **PASS states=4 fails=0**、CDP 连打 18 次（每 400ms）稳定 `282/360/fixed`（修掉了 115 的 500ms 来回闪）、`update-notify 1KukC2Pm5jv3`、线上 11,004,604 B、提交 `ff9f4d2`。下一轮要做两件事：**（a）只在展开动画结束后再摘流**（或先设 width 再设 position，避免空面板那一拍）；**（b）覆盖层模式下把遮罩 alpha 降下来/关掉**（bwAlpha 那条判据要认「已由 bwNarrow 接管」的宿主） |
| **✅ v1.33.9 / 115 已发布：VM 宿主侧栏变成与笔电一致的半透明覆盖层（用户最终要的效果）** | 用户拍板「上，最终要笔电那种效果，方案你自己定」。CDP 把布局链摊开后才看清**前几版靶子选错了**：侧栏自然宽只有 280，真正的问题是页面自己把正文轨道只给 80px（实测 frame=pI_x6G_frame display:grid、tracks="280px 80px 0px"，centerCol 80、viewArea 73）；而展开时 frame 又塌成**单轨道 "360px"**，侧栏占第一行满宽、正文在第二行被整个盖住（遮罩 alpha 0.92 看着不透明）⇒ 拿「侧栏 ≥0.9vw」当判据从一开始就不成立。bwNarrow 改成**按两种形态分别处理**：①并排（正文列 < 0.8vw）把侧栏轨道压成 0px、正文轨道 minmax(0,1fr)；②覆盖层（侧栏 ≥ 0.9vw）只把侧栏列 fixed 摘出流，正文那一行自动顶上来占满视口；两种最后都把列 fixed 成 0.78vw 覆盖层。撤销只清自己写过的属性（上一版把 bwGeomFix 写的轨道清了，导致笔电聊天列被挤成 80）。装机 CDP 实测：`sb=…@281 narrow=282 sbPos=fixed sbZ=60`、`center=360`、`viewArea=353`、遮罩 alpha 0.92，截图里右边**透出对话气泡、输入框、发送键**=笔电形态。四态矩阵 **PASS states=4 fails=0**（两台宿主 expanded 聊天列与遮罩 alpha 都在闸内）。发布 **SUMMARY 10/10**、`update-notify BbUS98qzf8ZD`、线上 11,100,104 B。已知小瑕疵：点开侧栏后约 1-7 秒才收窄（注入段靠观察器/定时器重跑，VM 宿主类名锚点没命中所以挂得慢），下一轮可加一条 body 级观察器提速。提交 `254dc62` |
| **⏸ 追问「侧栏打开时为什么没有背景图」：查清了，但改动被矩阵拦下、已回退（2026-10-17 22:3x）** | CDP 实测给出与直觉相反的答案：**整页没有任何 background-image / img / canvas / svg ≥120，body 与 html 的 background-image 都是 none**——那张立绘不是背景层，而是**正文区自己的 hero**（画在 wSkVaW_viewArea 里）。展开态在右边那条 (324,403) 命中 pI_x6G_frame、收起态命中 wSkVaW_viewArea ⇒ 侧栏一开正文区就缩走了：这两台宿主是**在流内并排**，侧栏 281 ⇒ 正文只剩 360−281=79 CSS，立绘自然看不见。试过把侧栏列摘出流（fixed + 贴左上下 + z=60）让正文拿回满宽，**四态矩阵连拦三轮**：两台宿主 expanded 都是「聊天列 80 < 0.8vw(288)、遮罩 alpha 0.45 不在 [0.87,0.97]」；中途还发现自己写的撤销把 bwGeomFix 写在列上的 position（中和包含块用）一起清掉了，导致覆盖层改按列定位（教训：**撤销只能清自己写过的属性**）。最终**回退到已发布且实测稳定的 1.33.8/111**（工作区已 checkout 干净，线上仍是 11,004,388 B），立绘这件事留给需要页面布局配合的单独改动，不再叠补丁 |
| **✅ v1.33.5 / 108 已发布：侧栏铺满真正修好（模拟器 CDP 实测 281/360）** | 用户质疑「你模拟器里面不是吗」是对的——之前那些 uiautomator 量数全不可靠：一是探针打太早，页面还是 `_boot_u7vgf_3` 空壳（shells=[]、toggles=[]、dbg=null），二是 WebView 弹 Google「Submit feedback」问卷窗吞点击。改用 **CDP 直连 WebView**（107 加的 setWebContentsDebuggingEnabled 第一次发挥作用）：pidof → adb forward tcp:9222 localabstract:webview_devtools_remote_<pid> → /json → WebSocket + Runtime.evaluate，读到真实 DOM：**360 CSS 下页面自己就把 pI_x6G_sidebarCol 给成 360 宽**（窄屏设计如此），且此时 frame 已不是多轨道网格（全场只有 wSkVaW_header 是 grid）⇒ bwFind 找不到外壳 ⇒ **pinned=0，105/106/107 改的宽度分支从未执行**（107 那条还写错了臂：sb 来自结构臂而夹宽度写在指纹臂，narrow=0 即证据）。108 的 bwNarrow 与外壳无关：解析出的侧栏 ≥0.9vw 就把它连同 *_sidebarCol 一起夹到 0.78vw；正文在 pI_x6G_overlayLayer（absolute z=20）里本来满宽。当场用 CDP 试改验证过观感（侧栏 280、右边露出正文列）才写进 App。装机实测：`sb=hHd-Xa_root@281 exp=1 pinned=0 narrow=281`、sidebarCol 282、overlayLayer 仍 360。CDP 的 element.click() 不触发 React 状态（返回 clicked 但 exp 仍 0），要改状态得用 adb input tap。发布 **SUMMARY 10/10**、geom-matrix **PASS states=4 fails=0**、`update-notify 9D9NgOcqStSk`、线上 11,004,420 B。提交 `dff0cf0`（107）→ 本次 108 |
| **✅ v1.33.4 / 107 已发布：找到「铺满」的最后一环——工作VM/VM1 的侧栏是满屏宽 portal 覆盖层，App 之前整段放弃** | 用户真机浮层读数一锤定音：`pre=pI_x6G sb=hHd-Xa_root@360 exp=1 pinned=0 vw=360` ⇒ **pinned=0，App 根本没钉**：这台宿主的侧栏挂在 body 下、配不上外壳轨道，结构臂与 `bwFpPlace` 都判 false ⇒ 100% 是页面自己的宽度，105/106 改的宽度来源压根没被执行到。107 给这种形态加独立处理：**只夹宽度到 min(实测, 0.78vw)、不动轨道**（位置与层叠交回页面，正文列本来就没被挤），并在浮层加 `narrow=` 读数自证。发布 **SUMMARY 10/10**、geom-matrix 冷跑 **PASS states=4 fails=0**、`update-notify g5RQMkTDMi0R`、线上 11,004,188 B。教训入 skill：改注入段之前先用浮层确认「App 到底有没有动手」，别在没执行的分支上连改两版 |
| **✅ v1.33.2 / v1.33.3 已发布：104 的「正文消失」修掉，侧栏宽度来源改对（2026-10-17 20:3x）** | 用户 19:55 两张连拍暴露 v1.33.1 那条「在流内就不改成 fixed」护栏是错的：360 CSS 上页面自己的轨道是 280+80，不做覆盖层正文只剩 80px ⇒ 正文先透出再整块消失。**覆盖层设计是对的，错的是宽度来源**——pw 取了那个满屏覆盖层根量出的 336 CSS 再夹成 0.85vw=306（85%，用户 20:18 仍说「铺满」），应取页面自己的侧栏列宽 280（78%）。v1.33.2 改成「钉轨道前先量列宽」仍不够：App 钉过一次后 *_sidebarCol 永久塌成 rail(56)，之后每拍量到的都是窄值 ⇒ v1.33.3 缓存「见过的最宽列宽」（≥96 才记、取最大躲开动画中间帧）。顺带：调试浮层那行 `pre=… sb=类名@宽度 exp=… pinned=…` 第一次上场就自证有效（读到 pinned=0 说明 App 没动手、93% 是页面自己的宽度，v1.32.17 注释里那句「vm1 撤销挤压后侧栏是页面自己的满屏宽覆盖层」被实测坐实）。两次发布都 **SUMMARY 10/10**、geom-matrix 冷跑 **PASS states=4 fails=0**、update-notify 分别 `bxmKE1cJTJgq` / `nDHjKrEuXoHp`，线上 11,098,867 → 11,004,048 B。模拟器验收被 WebView 弹出的 Google「Submit feedback」问卷窗干扰过（吞点击、量数全废），判据是截图里出现 Instruction understanding 那串选项。提交：`67c947c`（105）→ `b009d56`（106） |
| **✅ v1.33.1 / versionCode 104 已发布：修掉「VM 宿主侧栏铺满屏幕」的真根因（2026-10-17 19:5x）** | 用户报「最新版 App 进笔电 DSH 侧栏正常、进工作VM/VM1 点开正常然后马上铺满」，并问是不是插件版本。排查全部实测：① 插件客户端 471 行 **0 处 CSS 注入**（不可能改布局）；② 三台 DSH 本体都是 0.2.0-rc.2；③ 手机诊断浮层两边都是 `vw=360`（排除「视口>1023 整套不跑」）；④ Edge headless + CDP 量到**同一版 DSH 在不同机器构建出的 CSS 模块哈希不同**（笔电外壳 BynINW_* / 侧栏根 _2H3hWW_*，VM1 是 pI_x6G_* / hHd-Xa_*）⇒ **App 把笔电那一份哈希写死成侧栏首选锚点，别的宿主打不中锚点就落到 JS 结构臂，被 `bwGeomFix` 钉成 `position:fixed; width=0.85vw=306px`（93% 满屏）**，而笔电走 CSS 规则沿用页面自己的 280px（78%）。修法两条都不依赖哈希：锚点先认已知锚点、推导前缀只当兜底；再加「侧栏若是在流内网格轨道（position static 且宽度等于某条轨道 ±6px）就只钉轨道、不改覆盖层」。定量验收：VM1 会话行右边界 1392 物理=336 CSS（93%）⇒ **1072=268 CSS（78%，右边露正文）**。中途一次修过头（从 sidebarCol 反推前缀得到不存在的 BynINW_root，把笔电挤到结构臂、遮罩 alpha 掉到 0.45）被**四态几何矩阵**当场抓出（`笔电/expanded 遮罩 alpha 0.45 不在 [0.87,0.97]`）——这也是那条 PS 5.1 `.Count` 修复后第一次真拦住发布：日志打 8/8 但 deploy 被跳过、线上包仍是 103。发布：`-Deploy` **SUMMARY 10/10**、`update-notify id ueeidpaLh6UK`、线上 11,098,998 B（103 是 11,097,343）。矩阵本轮是 ENV 超时（非阻断），但发版前独立冷跑 `verdict=PASS states=4 fails=0`（C:\Temp\gm.txt）。另：调试浮层现在多打一行 `pre=… sb=类名@宽度 exp= pinned= vw=`，且浮层开着时同时打开 WebView 远程调试 + console 转 logcat（tag dshweb），下次这类问题可直接 adb + chrome://inspect 连进手机页面 |
| **🔧 两台 VM 的插件升到 0.3.0 并重启（2026-10-17 18:5x）＋「侧栏铺满屏幕」排查：不是插件版本** | 用户报「最新版 App 进笔电 DSH 侧栏正常，进工作VM/VM1 侧栏点开正常然后马上铺满屏幕，是不是插件版本」。实测排除三条：**①** 插件客户端 471 行里 **0 处 CSS/宽度注入**（它只在设置面板里建 React 节点，不碰外壳网格）⇒ 结构上不可能改布局；**②** 三台 DSH 本体**都是 0.2.0-rc.2**（笔电桌面版 exe FileVersion 也是 rc.2）⇒ 不是本体版本；**③** VM1 当时已是 **0.2.5**（我先前查错目录，插件在 `~/.dsh/profiles/web/node_modules/`，不是 `~/.dsh/`）却照样出问题 ⇒ 不是插件版本。**模拟器复现失败**：打开 VM1 新链接点侧栏，侧栏是 **388 px 覆盖层**（屏宽 1440 的 27%），1.2 s 与 5.2 s 两张截图**字节完全相同**（无「先正常后铺满」）⇒ 差异在**手机本身**。机制嫌疑：App 的窄屏修复 `bwGeomFix` 有 `if(window.innerWidth>1023)return;` 这道闸，若 vivo 的系统 WebView 对该站开了「宽屏/桌面版」使 CSS 视口 >1023，修复整体跳过 ⇒ 页面退回自己的桌面布局（侧栏整列铺满）。**下一步要用户给一个数**：主界面「调试浮层」打开 → 进工作VM 点开侧栏 → 念左上角黑盒第一行的 `vw=`。顺带完成升级：工作机 0.1.1→**0.3.0**、VM1 0.2.5→**0.3.0**（旧目录都留 `.bak-<ts>`），两边凭据文件都补了 `provisionToken`（与服务端 secret 一致），DSH 已重启（工作机 PID 1962633、VM1 490289），新链接 `http://<tailnet-work>:3080?token=EPiSFdUd…`、`http://<tailnet-vm1>:3080?token=wbpZdspz…`，两边日志都报 `relay ready`；VM1 日志里 `skipping profile bundle "dsh-push-host"` 是**第 62 行的旧行**（最新一块在 131 行）不是本次故障 |
| **✅ self-serve-pass 第 ③ 段：App v1.33.0 / versionCode 103 已发布——通行证带 base+topic，多人各一个频道（2026-10-17 18:3x）** | 用户「开始第三段吧」。App 现在吃两种通行证：插件给的 `dshpush://v1?base=…&topic=…&token=tk_…`（三件套解析后持久化，订阅地址按本机 base+topic 派生）与老的一串 `tk_…`（退回内置中继 + `topic dsh`，行为逐字不变）。状态卡片多一行「（topic X）」。看不懂的粘贴用中文原因**明确拒绝**且不写任何偏好、不打断当前连接。**模拟器真机驱动实测**：粘新通行证 ⇒「已连接（v1.33.0）」+「topic qa-app-test」，再用配对的**只写** token 往该 topic POST（HTTP 200）⇒ 手机上**收到这张卡**；粘回裸 token ⇒ 退回「topic dsh」且已连接（回归）。**顺带修一个陈旧显示**：保存后发的 reload 是异步意图，只靠保存那一次的 `refresh()` 会把旧状态钉在屏上（实测「等待通行证」一直显示到冷启动）⇒ 状态卡文案抽成 `renderStatus()`，页面停留时每 2 秒只刷这张卡、`onPause` 停表。发布：`dsh-app-verify.ps1 -Deploy` **SUMMARY 10/10**、`[PASS] update-notify - id: xPoF9iTLbraF`、线上 `Content-Length` 11,097,343 B（上一版 11,000,052 B）。⚠️ **工作机插件仍 0.1.1**（`~/.dsh/profiles/web/`，升级要重启那台 DSH，待用户点头）；⚠️ 用户真机侧待本人验证。另修 `dsh-app-verify.ps1` 的**总结计数**：PS 5.1 下管道只命中一个对象时 `(... | Where-Object {…}).Count` 返回 `$null`，`$null` 在算术里当 0 ⇒ 明明有一项 FAIL 也打「N/N passed」（本轮 screenshot 就被报成 8/8；deploy 闸门因 `$null -eq 0` 为假侥幸正确）——总结与闸门两处都用 `@()` 包裹，解析自检 0 错 |
| **✅ self-serve-pass 第 ② 段：插件 v0.3.0「通行证」发号面板已上线并在真页面验收全绿（2026-10-17 17:4x）** | 网页「设置 → 通用」新增「通行证」一行（id `push-host-pass-panel`，order 130）：名字输入框 + **发通行证** + **刷新列表** + 每条的**吊销**，结果区是可复制的 `dshpush://v1?base=…&topic=…&token=…`。**Edge headless + CDP 真开页面驱动**（Node 24 有全局 WebSocket，不用装包；`C:\Temp\pass-probe{3..7}.mjs`）实测：发号成功（宿主日志 `通行证已签发：topic=qa-panel-test`、凭据文件写入 `topic` + 只写/只读 token 且**别名 `writeToken`/`readToken` 同步**、留下 `.bak-<ts>`）✓；重名 **409** 在页面上显示中文原因 ✓；缺密钥失败路径显示中文且不动凭据文件 ✓；**吊销**在服务端真删（列表 6→5、`qa-panel-test` 消失）✓；**整页刷新后不点任何按钮，5 条通行证仍在** ✓。selftest **136/136**（基线 104 + 32 条发号断言）。提交链 `87a0c3b`（面板）→ `927de51`（凭据映射）→ `3af9f22`（列表瘦身）→ `1e59dd5`（进程级暂存）。**本轮挖出三条 DSH 插件硬事实**（详见 skill 与 `host-plugin/README.md`）：① **浏览器经 settings RPC 写 volatile 字段会被持久化进 `cordis.patch.yml`** ⇒ 补丁一变就**热重启该插件 fiber** ⇒ 内存 volatile 镜像清零，用户看到「结果闪一下就没了」；修法是镜像挂 `globalThis`（fiber 重启不换进程）+ 新 fiber 装载即回灌 + 旧 fiber 跑完转交给它。② **镜像载荷太胖不落地**：带 `users` 数组的 ~1.5 KB 列表写进去页面读不到，瘦成 name+topic/permission（≤40 条）就通。③ **`credentials.mjs` 的 `CREDENTIAL_KEYS` 与 `index.js` 的 `CREDENTIAL_CONFIG_KEYS` 是两张必须同步的清单**，漏了就直接忽略文件里的值（`regToken` 2026-10-12 栽过，这次 `provisionToken` 重演 ⇒ 面板报「缺少发号密钥」而文件里明明有）；现已升级为 selftest 断言。**⚠️ 用户侧注意**：点「发通行证」会把本机 topic 换成新签的，手机必须粘新通行证才收得到 ⇒ 我给手机验第 ③ 段之前，本机凭据已还原成 `topic=dsh`（备份 `C:\Temp\cred-before.json`）。服务端遗留 5 条探针通行证（`dshphone`/`dshpub` 是**现在真在用的**手机/发布账号，别吊销；`dsh-test1`/`dsh-vm1`/`probe-x2` 是探针遗留可清）。**下一步第 ③ 段**：App v1.33.0 / versionCode 103 解析 `dshpush://v1?…`（`PushService.kt` 的 `BASE`/`WS_URL` 现在写死 `dsh`） |
| **🚧 self-serve-pass 第 ② 段：插件 v0.3.0「通行证」发号面板已装到笔电 profile（2026-10-17 17:1x，待重启加载）** | 网页「设置 → 通用」新增一行「通行证」（`settings.general.item`，id `push-host-pass-panel`，order 130，就在「手机作答模式」下面）：名字输入框（预填宿主建议值）+ **发通行证** + **刷新列表** + 每条已发通行证的**吊销**，结果区是可复制的通行证文本 `dshpush://v1?base=…&topic=…&token=…`。往返走实测出来的唯一通道：**浏览器只能写 volatile 字段** ⇒ 页面 `scope.mutate` 写 `provisionAction/provisionSeq(/provisionName)`，宿主 `ctx.on('loader/volatile-update')` 命中后 `setTimeout(0)` 出 HMR 事务再调发号服务，结果用 `setVolatileValue` **只写内存镜像**（`provisionResult/provisionList/provisionDone`，绝不 configEditor，免得把结果字符串写进 cordis.patch.yml）。**`provisionSeq` 是浏览器生成的请求号**：同一个名字连点两次也要各得一次结果，宿主对同一 seq 绝不重复发号；页面 busy 用 `done === seq` 判、另加 30s 兜底。发号成功把 `topic` + 只写/只读 token **写回本机凭据文件**（先备份 `credentials.json.bak-<ts>`；**别名 `writeToken`/`readToken` 一起同步**——loader 里 `ntfytoken` 排在 `writetoken` 前面所以新值必赢，但只写新键会留着旧值骗读文件的人，见 `credentials.mjs:77`）。新配置：`provisionBase`（默认 `https://ntfy.cpyh.xyz/provision`）、`provisionToken`（优先 env `DSH_PUSH_PROVISION_TOKEN`）、`provisionTokenEnv`，三者都进 `CREDENTIAL_CONFIG_KEYS`。selftest **129/129**（基线 104 + 新增 25：URL 拼装、通行证文本、名字清洗、HTTP 四种结果、凭据写回与备份、别名同步、面板状态机含同 seq 幂等）。装机：`dsh-push-host-0.3.0.tgz`（61,652 B、10 文件、布局同 0.2.5）解进 profile `node_modules`（旧目录备份 `.bak-2026-10-17T09-07-57-673Z`），`package.json` 钉 `file:…0.3.0.tgz`、`pnpm-lock.yaml` 5 处路径 + integrity 同步（无 0.2.5 残留），发号密钥已写进 `~/.config/dsh-push/credentials.json` 的 `provisionToken`。**⚠️ 点「发通行证」会把本机 topic 换掉**，手机必须粘新通行证才收得到 ⇒ 我自查只做只读的「刷新列表」，发号留给用户决定 |
| **🚧 大版本开工：自助通行证发号（`self-serve-pass`）——第 ① 段「中继」已上线并验收全绿（2026-10-17 16:5x）** | 用户：「我希望能在插件里面有按钮什么的自动生成一个给手机用的通行证，这样的话才能让多人都能自由的使用我们的插件」。四个方向由用户裁决：**每人一台 DSH** / **文本复制 + 主页粘贴**（不做二维码）/ **永久 + 网页可列可吊销** / **入口在插件注入的网页面板**；发号通道选**中继上加极小服务**。方案落盘为在飞变更 `openspec/changes/self-serve-pass/`（proposal + tasks + 3 份 delta，`validate --strict` 通过）。**为什么必须加服务**（实测 ntfy 2.29.0）：二进制里 `/v1/tokens` 出现 **0 次**（token 的 HTTP API 没编译进来，四个动词全落到 topic 发布兜底）、`POST /v1/users` 建用户成功但**静默忽略** topic 授权（`topics`+`permission` 与 `grants` 两种拼法都不生效）、`DELETE /v1/users/<name>` 404 ⇒ 按 topic 授权与发 token **只能跑 CLI**。**已部署**：`/usr/local/bin/dsh-provd.py`（Python 3.6 stdlib，argv 调 `docker exec ntfy ntfy …`，不拼 shell）+ systemd `dsh-provd.service`（`Restart=always`、`MemoryMax=64M`、已 `enabled`）监听 **`127.0.0.1:2588`**（**2587 是我们自己的 `answer-relay.py`，已跑 4 天**）；`edge` nginx 在 ntfy server 块加 `location /provision/ → 127.0.0.1:2588/`（改前自动备份 `.bak-provision-20261017-164617`、`nginx -t` 通过才 reload、失败自动回滚）⇒ 公网 `https://ntfy.cpyh.xyz/provision/*`。**验收全绿**：`healthz` ok、未授权 **401**、发号返回 topic + 两只 32 字符 token、`ntfy access` 核对 phone 只读 / pub 只写且**仅限该 topic**、重复 **409**、坏名 **400**、写 token 发布 **200**、只读 token 读自己 topic 拿到消息 JSON、读**别人** topic **403**、匿名 **403**、只读 token 去发布 **403**、吊销后旧 token **401**、`qa-prov*` 残留 **0**。源码与运维口径收进 **`relay/`**（`dsh-provd.py` / `provision-nginx.py` / `README.md`，含回滚配方）；一次性建的 admin 账号 `dsh-provision` 回滚 = `ntfy user del dsh-provision`。密钥 `/etc/dsh-provd/secret`(600) **不进 git**，已 scp 回 `C:\Temp\prov-secret.txt` 备第 ② 段用。提交 **`8283389`**（方案草案）+ **`00a98ca`**（服务上线）。**下一步**：② 插件 v0.3.0 发号面板（写回 topic + 只写 token）；③ App v1.33.0/103 通行证带 topic（`WS_URL` 现在写死 `wss://ntfy.cpyh.xyz/dsh/ws`，只粘 `tk_…` 要保持旧行为） |
| **🔧 事故修复：v1.32.36 手机没收到更新推送（2026-10-17 16:0x，用户报「为什么我手机上没收到更新推送呢」）** | 查日志得到的**不是猜测**：`geom-matrix` 那轮 240s 超时被记成 FAIL，而 `dsh-app-verify.ps1:505` 的 deploy 段条件是 `if ($Deploy -and ($script:results | Where-Object { -not $_.Ok }).Count -eq 0)` ⇒ **前面任何一步 FAIL 就把「上传 APK」和「更新推送」一起静默跳过**，日志照样打 `SUMMARY: 8/8 passed`、`release.ps1` 照样打一行 online Content-Length（本地没 APK 就不比对，那个 11,090,592 其实是**上一版 1.32.35 的包**）。⇒ 1.32.36 当时既没上传也没推送，只有模拟器装了。**修法 `6bf01c7`**：只有 `verdict=FAIL`（`fails>0`，真几何回归）才阻塞 deploy；超时 / `verdict=ENV` / 缺 harness 一律记成 `ENV - not blocking deploy` 继续发布（日志行保留原措辞，不粉饰）。**补发结果**：`geom-matrix verdict=PASS; states=4 fails=0`、**`SUMMARY: 10/10`**、`[PASS] update-notify - id: PNh6WDwVMPxL`、线上 `?v=102` = **11,000,052 B**（与旧包 11,090,592 不同 ⇒ 证明真上传了），payload 实测干净 UTF-8 中文含 `#web …?v=102`。**发版后 MUST 核对两条**：① 日志有 `[PASS] update-notify - id: …`；② 线上 `Content-Length` 与上一版**不同** |
| **✅ v1.32.36 / versionCode 102 已发布：点常驻「监听中」通知也回到上次的现场（2026-10-17 15:5x）** | 用户：「下一版可以把点击通知栏的监听中的图标也进入主页改为也进入之前的现场」（并明确「被杀掉的话进主页可以接受」）。做法：常驻通知的 contentIntent 从 `activityIntent(MainActivity)`（自带 `CLEAR_TOP` ⇒ 会把网页清掉）**改成与桌面图标完全同一条路**——`ACTION_MAIN` + `CATEGORY_LAUNCHER` + `NEW_TASK`、零 extra，于是复用 v1.32.35 那条「光启动器意图 + `!isTaskRoot` ⇒ `finish()`」守卫，下层网页自然露出来。**消息事件通知一行没动**（`PushService.kt:518` 仍是 `activityIntent(MainActivity, null)`）⇒ 点消息仍进主页看消息；新 PendingIntent 用独立请求码 `RC_RESTORE_SCENE = 0x51E57`，与 `activityIntent` 的 `cls.hashCode()+extras.hashCode()` 错开，防 `FLAG_UPDATE_CURRENT` 互相覆盖。**验收是真点通知**（不是模拟 am start）：展开抽屉 → `uiautomator dump` → 找到正文节点（bounds 272,2119-912,2199）→ `input tap` 正文中心 → `topResumedActivity = WebActivity` **PASS**；动画缩放先归零再复原 ✓。提交 **`34e3751`**。**三条如实记**：① 通知抽屉里节点的 `package` 是 **`com.android.systemui`**（抽屉由系统渲染），按包名抓不到本 App 通知；② App 显示名是中文「**大肥鱼盯梢**」，而 `.ps1` 必须纯 ASCII ⇒ 用**码点拼关键词**匹配（`[char]0x76D1 + [char]0x542C + [char]0x4E2D` = 「监听中」）；③ `geom-matrix` 今天 4 次里 3 次没跑成（2 次超时被看门狗砍、1 次 `verdict=ENV`），核心断言 **8/8 过** |
| **✅ v1.32.35 / versionCode 101 已发布：桌面点图标回到上次的现场（2026-10-17 15:3x）** | 用户原话：「我在 app 里面进入了 dsh 网页，这时候我把 app 切到后台进桌面，再点我们 app 的图标进入 app，结果进的是 app 主页……我需要点图标进入 app 时回到上次的现场」。**实测机制（`dumpsys activity activities`，不是猜）**：原先 `MainActivity` 是 `launchMode="singleTask"` 且是任务根 + LAUNCHER 目标 ⇒ 图标启动会把任务**清到根**，WebActivity 被销毁。去掉 singleTask 后**又量到第二个事实**：启动器图标（`ACTION_MAIN`+`CATEGORY_LAUNCHER`+`NEW_TASK|RESET_TASK_IF_NEEDED`）在 standard 下**不是恢复原栈顶，而是往栈上叠一个新的 MainActivity**（实测 `#0 Main → #1 Web → #2 Main新`）——网页其实还在下面。所以最终修法是**两处配合**：① manifest 去掉 `singleTask`、加 `alwaysRetainTaskState="true"`（防系统闲置约 30 分钟重置任务栈）；② `MainActivity.onCreate` 在 `setContentView` **之前**判断「光秃秃的启动器意图（`ACTION_MAIN`+`CATEGORY_LAUNCHER` 且零 extra）且 `!isTaskRoot`」⇒ 直接 `finish()`，让下面的网页露出来。通知/服务路径**不受影响**：它们是显式组件意图（action 为空）且自带 `CLEAR_TOP|SINGLE_TOP`（`PushService.activityIntent`），实测仍复用根实例并清掉上方（栈回到只剩 `#0 Main`）⇒「退一次回桌面」语义不变。**验收**：`C:\Temp\scene-test.ps1` 五步（force-stop → 起 Main → 起 Web → `KEYCODE_HOME` → 图标启动 `-f 0x10200000` → 读 `topResumedActivity`）⇒ **STEP4 top=WebActivity PASS**、**STEP5 通知路径 PASS**、`versionName=1.32.35`。提交 **`c2d76e1`**。**两条如实记**：① `geom-matrix` 连两轮没跑成（第一轮 `verdict=ENV; states=2 fails=0`，第二轮 240s 超时被看门狗砍），核心断言 **8/8 过**；② 第一次发版把 `-DeployNote` 搞成字面量 `[char]34Tap`——我把 `[char]34` 当**文本**拼进命令串没被求值，已用 `Start-Process -ArgumentList` 数组的正确姿势重发；**重发后 `SUMMARY: 10/10`**（geom-matrix 这次跑通 ⇒ 前两轮是环境抖动，不是缺陷）。推送实发内容核对过：`C:\Temp\dsh-verify\upd-note.json` 是**干净 UTF-8 中文**（`title: dsh-push update v1.32.35`），**发版日志里的乱码只是 release 脚本按 ANSI 写日志的显示问题，不影响手机上看到的通知** |
| **✅ QA-A14 销账：P1 是**状态误判**，不是命中区缺陷（2026-10-17 模拟器实测）** | 用户（测试员）真机自测「我这里测试都是正常的」，随后要求我在模拟器复测。结果：**侧栏收起态**（用户日常入口）视口内 16 个图标按钮**视觉区错配 0 处** ✅；**侧栏展开态** 30 处错配，但**没有任何一对按钮的视觉区落进邻居的命中框**（`aVisInB`/`bVisInA` 全 false）——真因是**展开的侧栏抽屉整个盖住了主视图 header 那一排图标**：`More ways to open` 图标中心的 `elementFromPoint` **返回的不是按钮**（owner=null，盖住它的是侧栏面板）。责任方核对：`Collapse sidebar` 命中框 **28×28、margin 0**（**没被** App 的 40px 补丁放大），被放大的是 `Open in File Explorer`(23×40, margin -8.5px)、`More ways to open`(20×40)、`Agent Team`(28×40, margin -6px)；当年那对 18.1px 位置重合仍在，但去掉补丁也一样会被抽屉盖住 ⇒ **属上游抽屉遮挡设计，不算本 App 缺陷**。新判据已写进用例与技能库：`elementFromPoint` 得 **null 或非按钮** = 被遮挡；只有 owner 是**另一个按钮**才算命中区重叠。附带收获：`qa-round-driver.mjs` 的 CDP 连接层不稳（`CONNECT_FAIL fetch failed`，跑完还会 force-stop App 让套接字消失），改用工作区 `runurl.mjs` + 页内探针即可复现整套 A14 判据；探针**必须过滤视口外元素**（滚出屏幕的按钮 `elementFromPoint` 恒 null，实测淹出 155 条假错配）。 |
| **✅ host-plugin 0.2.5 已发布（2026-10-17 14:4x，直达时**侧栏全程不弹**）** | 用户先说「验证通过，但是我不希望侧边栏也自动弹出来」，我误解成「弹开后再自动收回」并做了一版；用户立刻纠正：「**我的要求是不弹侧边栏直接切换，而不是弹开后自动关闭侧边栏**」。于是换正道：不再靠点侧栏行，改用 DSH 客户端自己的服务 **`ctx.inject(["uiWorkspace"], scope => scope.uiWorkspace.openSession(id))`**（bundle 实测：`uiWorkspace` 是可注入的 client 服务，DSH 自家插件就用它切主视图），**完全不碰 DOM**。三条实测硬事实：① 直接读 `ctx.uiWorkspace` 是 **undefined**（服务必须声明依赖才给）；② **`ctx.inject` 的回调不保证同步**——第一拍它还没到货，那时若判「服务不可用」就会误点侧栏开关（实测 `opened:true` 露馅），必须加 `workspaceProbed` 闸门；③ `openSession` 幂等，每拍重点无副作用。**验收铁证**：全程每 250ms 采样侧栏行数，9 秒 36 次采样 **maxRows = 0**（抽屉一次都没出现），**500ms** 就切到目标会话，`service:true / opened:false / clicks:0 / done:true`、片段自动抹掉。点侧栏行那套降级保留（并修好：收起必须按标签找——**收起态下侧栏根第一个按钮是开关，展开态下第一个却是 `New session`**，按位置点会点错）。提交 **`3089187`** |
| **✅ host-plugin 0.2.4 已发布（2026-10-17 14:1x，真正的「中文手机上不切」根因）** | 用户复测 0.2.3 后反馈：「直接按键进去还是不会自动切换，但是我点一下左边侧边栏就自动切换了」——这句话本身就是诊断：**轮询还活着、行也点得到，卡的是程序化点开侧栏那一步**。根因（bundle 级证据）：DSH 网页端**只有 zh、en 两套字典**，那颗开关的 `aria-label` 取自 `t("toggle.open")` ⇒ 中文系统是 **`打开侧边栏`**，我按 `button[aria-label="Open sidebar"]` 找**必然为空** ⇒ 侧栏开不了、行不出现、20s 放弃；用户手动点开侧栏后行出现，还在跑的轮询立刻点中行 ⇒ 切换。**模拟器 UI 是英文（en-US）所以一路掩盖着**。修法（不再依赖文案）：首选**与语言无关**的锚点——侧栏根 `[data-slot="sidebar"]` 里的**第一个按钮就是这颗开关**（实测 `sameElement:true`，且收起态 0 个会话行 ⇒ 「一个行都没有才点它」不会反向关掉已展开的侧栏），英文/中文标签只作兜底；顺带修「展开其余 N 个会话」也是本地化文案（en `Show {n} more sessions` / zh 「展开其余 {n} 个会话」，原正则里的 `更多` 匹配不到，已改成只认展开方向、不点反向的 `收起`）。**验收按中文形态实测**：页内摘掉 `data-slot` 锚点 + 把标签改成 `打开侧边栏`（`enLabelGone/zhLabelPresent/anchorGone` 三真）后只改片段 ⇒ 0 行→7 行→切到目标、片段抹掉、`done:true`。提交 **`5b21989`**；双语对照表见技能库 |
| **✅ host-plugin 0.2.3 已发布（2026-10-17 13:5x，修「网页已开着时点另一条推送不切会话」）** | 用户真机实遇：「我刚刚同时开两个对话，一个执行长任务、一个执行短任务……短任务的会话结束推送到 APP，我去 APP 对应标签进入 dsh 网页，结果进入的是我之前在的那个长任务的对话呢」。**服务端是对的**（实测 App 收到的那条 `web` 带的正是短任务会话 `#session-6e1cc422-…-713eb41d2c59`，与标题 `[b41d2c59]` 对得上）；坏在浏览器半：**`WebActivity` 是 `launchMode="singleTask"`，`onNewIntent` 虽然 `loadUrl(新链接)`，但新链接与当前页只差一个 `#片段` ⇒ WebView 做的是同文档跳转、不重载页面**，而 `revealFromHash` 只在模块加载那一刻跑一次 ⇒ 根本没再执行。我之前的测试每次都 `--fresh` 冷启动，所以没暴露这个。修法：`window.addEventListener("hashchange", …)` + **每次现读 hash**；之所以每次都能触发，是因为成功后会把片段 `replaceState` 抹掉（`replaceState` 不产生 hashchange，不自激），常态地址是无片段的 ⇒ 再点同一张卡片也一定产生变化。**VM1 与笔电都按「页面开着、只改片段」复现验收**：1.2 秒切到目标会话、片段自动抹掉、`done:true`。提交 **`d720c39`** |
| **🧬 `ctx.effect(fn)` 的 fn 是**立即执行**的效果体，返回的那个函数才是清理器** | 加 hashchange 监听的第一版写成 `ctx.effect(() => { stop(); removeEventListener(); }, "…")` ⇒ **挂上监听的同一刻就被摘掉**，实测 `location.hash` 变了但 `DIAG` 停在 `tries:0 / hash:""`（监听根本没跑）。正确写法是本文件上面那处的形状：**`ctx.effect(() => () => { 清理 }, "…")`**。另记一条排查法：插件 client 里挂 `window.__DSHPUSH_CLIENT__ = {hash, tries, opened, rowSeen, clicks, done}`，一眼分清「没跑 / 没拿到 hash / 没找到行 / 点了没切」 |
| **✅ host-plugin 0.2.2 已发布：VM1 + 笔电生产都装上，用户真机验收通过（2026-10-17 13:2x，点推送直达来源会话）** | 用户原话：「我目前通过消息通知上的卡片的dsh网页按钮进入网页后，似乎是之前默认的对话，能进入后直接进入推送通知的那个对话吗」。**两半都在插件里，App 一行没动、不用发版**：服务端 `webUrl(sessionId)` 把来源会话 id 作为 **URL fragment** 拼到 `#web` 链接尾（提问 + 任务结束两条推送路径都带；id 不是 `session-<uuid>` 形态就不拼）；浏览器半 `lib/client.js:revealFromHash(ctx)` 读 hash、按语义化选择器把主视图切过去。**为什么是 fragment 不是查询参数**（实测）：`?token=` 入口回的是 `303 See Other → Location: ./`，查询串在这一步被丢掉，而 fragment 跨跳转保留；网页客户端**没有路由**（bundle 里 `createRouter` 0 命中、`pushState`/`popstate` 命中都在 lodash 注释里），路径和查询串都没人读。**VM1 实测三证**：① 真点卡片「DSH 网页」⇒ 落地标题「只回复一个字」= 该推送所属会话（2s 到位、hash 已自动抹掉）② App 收到的那条 `web` 字段 = `http://<tailnet-vm1>:3080/?token=…#session-8538a20c-…`（按条存 ✓）③ 不带 hash 时仍落在记住的上一个会话（无回归）。抓手全是语义化属性：当前会话 `[data-conversation-session]`、侧栏行 `[data-row-key="session:<id>"]`、`button[aria-label="Open sidebar"]`、`Show N more sessions`、`aria-expanded=false` 分组。selftest **101→104**（3 条 fragment 断言）。提交 **`553e792`** + **`a9d9403`**（已推 gitee）。
**笔电生产部署（13:2x）**：覆盖 `C:\Users\<user>\.dsh\profiles\web\node_modules\dsh-push-host\lib\{index.js,client.js}`
+ `package.json`（备份后缀 `.bak-20261017-132217`，md5 与源仓逐字节一致），再用
`~\.dsh\skills\dsh-self-restart\scripts\restart-dsh-self.ps1` 注册一次性计划任务重启（**我这轮被砍断是预期行为**）；
验收：`dsh-net-restart-once.log` 末行 `post-restart status exit code = 0` + `self-registered task removed`、
3081 换了 pid（41784）、**token 必换**（新 `z2R15…`）、web.log 出现 `[dsh-push-host] relay ready host=laptop`。
**笔电网页端直达实测**：带 `#session-94e45254…` 加载 ⇒ 落地标题「你好」、2.5s 到位、片段已抹掉；
不带片段仍落记住的上一个会话（无回归）。**服务端半铁证**：本次提问推送在 App 存的
`web = http://<tailnet-laptop>:3080/?token=z2R15…#session-500f90e6-…-641ccbec9605`（就是当前对话）。
用户选择「**直达了，验收通过**」。openspec 已追平并归档：`archive/2026-10-17-push-web-deep-link`
⇒ `dsh-host-plugin` **REQ 13→14 / SCN 52→56**（sha 前缀 `003567cb74c50703`，vm1 往返一次通过） |
| **🧬 插件 client 的 `apply` 跑得很早，「只点一次」会被吞；模拟器时区 GMT 会让 DSH 拒掉一切网页 prompt** | 第一版只点一次 `Open sidebar` ⇒ 自带诊断（`window.__DSHPUSH_CLIENT__`）显示 `hash` 有、`rowSeen:false`：那一下点击被尚未挂好 handler 的界面吃了。修法：**每一拍按当前状态决定动作**，且按 `aria-label` 判断方向——侧栏已开时 `Open sidebar` 这个按钮就不存在了，所以重复点安全（不会反过来把它关掉）。另：模拟器 `persist.sys.timezone=GMT` ⇒ WebView 的 `Intl.DateTimeFormat().resolvedOptions().timeZone` 报 `+00:00`（不是 IANA 名）⇒ DSH 以 `session/invalid-time-zone` **拒绝任何 prompt**（新建会话也一样，极易误判成插件坏了）；`setprop persist.sys.timezone Asia/Shanghai` + `settings put global time_zone` 后正常。真机是 IANA 名，不受影响 |
| **✅ v1.32.29 / 95 已发布（2026-10-17 11:2x，主页按钮精简）** | 内层流水线 **`SUMMARY: 10/10`**（四态矩阵 PASS）；apk **10,999,784 B**；`?v=95`，更新通知 id **mys3lXcD1fBa**。用户原话：「我感觉主页的按钮太多了，能只保留常用的吗，其他的可以做个设置菜单放里面」。改动：主页**三行 7 颗 → 一行 2 颗**（清空消息 / 调试浮层）；顶栏「换主题」胶囊换成「**设置**」；启动·停止服务 / 电池优化白名单 / 保活体检 / 换主题 / 调试浮层收进 `showSettings()`（setItems 菜单，**条目带实时状态**：后台服务显示 `PushService.state`、白名单显示 `isIgnoringBatteryOptimizations`）。 |
| **🧬 菜单里切换、主页那颗按钮要跟着改文案（`diagBtnRef`）** | 主页「调试浮层：关」的文案是 onCreate 时写死的；若菜单里切换不回写，就会出现「菜单说已开、主页还写已关」。做法：onCreate 把按钮存进字段 `diagBtnRef`，菜单分支里 `diagBtnRef?.text = ...`。**实测**：菜单点一下 ⇒ prefs `diagHud="true"` 且主页按钮当场翻成「调试浮层：开」；再点回 `false` ✓。 |
| **⚠️ 本轮欠的 spec 账（等用户验收布局后再补，别直接改 specs/）** | 这次 UI 重组碰到现网 `companion-app` spec 三条条款：**L108** scenario 点名「换主题」按钮（已不在顶栏）、**L186**「在主界面『换主题』入口选择任一主题」（现经「设置」）、**L324**「主界面 SHALL 提供保活体检入口」（现在在设置菜单里，仍在主界面一屏内但深一层）；**v1.32.32 又添一条：L684「一键全部已读」要求按钮在状态文本**下方**右对齐，现已挪到卡片右上角与未读计数同行**（用户要为消息列表省垂直空间）——归档时这四条 MUST 一起改。⇒ 用户确认布局后 MUST 走一个 openspec change（MODIFIED 这三条，**按 scenario 标题名抄全现网**）再归档。 |
| **✅ openspec 追平 + 公开仓同步（2026-10-17 12:3x，用户「验证通过」后收账）** | 新建并归档 **`app-home-actions-diet`** ⇒ `archive/2026-10-17-app-home-actions-diet`：MODIFIED 4 条（小清新视觉主题 / 应用内主题切换 / 保活体检 / 一键全部已读）+ ADDED 1 条「主页操作收纳与设置菜单」（含调试浮层默认关与 `onResume` 即时生效）。**companion-app REQ 34→35、SCN 183→187**，in-flight 归零。delta 用脚本从现网**逐字抽块、只改指定行** ⇒ scenario 标题名必然一致，**一次过闸门**（`--changes --strict` 1/1 绿 → 归档 → `--specs --strict` 只剩 dsh-host-plugin 那条既有 >500 字 WARNING、`--archived` 43 过 / 7 失败全是 2026-10-10~13 老件）。vm1 与本地 spec **sha 逐字节一致**（`d9ae9d03…`）。私有 **`73e31f8`**；公开仓 gitee/github/origin 三远端 **`c056d37`**、版本号 100/1.32.34 一致、in-flight 0、真值泄漏 0（唯一 IP 命中仍是 `QA-ROUND-v1.32.17-RC.md:50` 那句描述脱敏动作的原文）。 |
| **✅ v1.32.33/99 + v1.32.34/100 已发布（2026-10-17 12:1x，状态卡片改竖排胶囊）** | 用户「现在的按钮是里面文字是水平布局的，能否改为垂直布局，如我图中红色位置这样的布局。以此来把上面那行的空间也节省出来」。最终：两颗胶囊**竖排文字**（`全\n部\n已\n读` / `清\n空\n消\n息`）贴在正文右侧、垂直居中，正文独占整高、首行取消。99 是半成品（见下行），**100 才是成品**：id **`puwzFwS9736n`**、apk 10,999,672 B、`?v=100`、`SUMMARY: 10/10`。**实测**：胶囊 112×278px、正文列 896px 五行**不折行**；第一张消息卡片顶边 y **v96 1580 → v98 1433 → v99 1634（宽 bug）→ v100 1273**，本轮再省 **160px=40dp**、累计省 **307px=77dp**。未读=0 分支实测：「全部已读」隐藏、「清空消息」仍贴右（1312）、正文列自动扩到 1136、高降到 300px ✓。配套把文案改短（服务器去 `https://`、白名单去「电池优化」前缀与长说明）以免窄列折行吃掉收益。 |
| **🧬 Button 样式的 minHeight=48dp 与 minWidth=88dp 都压不住；另 `lineSpacingMultiplier` 是只读属性** | v1.32.33 只硬定了高度没管宽度 ⇒ 竖排胶囊被 **minWidth=88dp 撑成 352px 宽**、正文列只剩 416px、每行折行，**反而比上一版高 201px**（1634 vs 1433），全靠装机 dump 才抓到。正解：`LinearLayout.LayoutParams(dp(28), -2)` 给**确切宽度**（→112px）。另外 `p.lineSpacingMultiplier = 0.92f` 编译报 **`Val cannot be reassigned`**（TextView 只有 `setLineSpacing(add, mult)` 方法）⇒ 用 `p.setLineSpacing(0f, 0.92f)`。**改控件尺寸 MUST 同时硬定宽高并装机量 bounds。** |
| **🩺 `push-received` FAIL 的甄别法（v99 首轮 5/8 就是这么停的，不是回归）** | 症状：`PUSH_HTTP=200` 但 `entries with unique body: 0`、`mid-unique`/`entry-unread` 连带 FAIL，screenshot 却 PASS（它只查文件存在，那张图是**空状态**）。⇒ 先 `adb shell run-as PKG cat shared_prefs/dshpush.xml` 看那条 body 在不在库里：**在** ⇒ 只是 WS 重连比流水线窗口慢、消息随后补播进来（vivo/模拟器装完包重启常见），**重跑同一条 release 即可**（v99 重跑就 10/10）。crash buffer 空 + 进程在 + PushService 在 ⇒ 不是崩。好消息：流水线 FAIL 会**在 deploy 前 ABORT**，所以坏版本不会推给手机。轮询日志时记得**按日志名过滤**，否则会匹到上一份旧 SUMMARY。 |
| **✅ v1.32.31/97 + v1.32.32/98 已发布（2026-10-17 11:4x，状态卡片瘦身）** | 用户「清空消息的按钮能否在框内右上角，我这样改是为了增加垂直空间上的显示空间」。最终布局：状态卡片**首行** = 左「● N 条未读」+ 右「全部已读」「清空消息」两颗胶囊（右上角），下面 4 行状态文本，页面底部无按钮行。两轮流水线各 **`SUMMARY: 10/10`**；97 id `PBKhuU2wQFbu`、98 id **`b1DyhP6xECT3`**，apk 10,999,696 B，`?v=98`。**实测收益**：胶囊高 192px→**136px**，第一张消息卡片顶边 y **1580→1433**，省出 **147px = 37dp**（dpr4）。未读=0 分支实测：「全部已读」隐藏、「清空消息」仍贴右（右边缘 1312）、首行左侧 TextView 为空 ✓。 |
| **🧬 Button 的 48dp 最小高度压不住，MUST 用 LayoutParams 硬定（v1.32.31→32 返工）** | 想压扁胶囊先写 `p.minimumHeight = dp(30)` + 减小 padding ⇒ **v1.32.31 装机实测仍是 192px（=48dp）**；`bg_pill.xml` 是无内边距的 shape，192 来自 Button 样式的 minHeight。改成 `LinearLayout.LayoutParams(-2, dp(34))` 给**确切高度**才生效（136px）。⇒ 教训：**改尺寸 MUST 装机 dump 量 bounds**，别信「代码里设了」——我 97 就是这么发出去的。 |
| **✅ openspec 剩余 5 个 change 全部归档，in-flight 清零（2026-10-16 22:4x，用户「归档吧」）** | `webview-network-awareness`(v1.32.8) / `plugin-timed-switch` / `dsh-push-web-link-out-of-box`(插件 0.1.1) / `app-narrow-sidebar-discovery` / `app-narrow-hitbox-overlap` ⇒ `archive/2026-10-17-*`；**companion-app REQ 32→34、SCN 165→183**，**dsh-host-plugin REQ 11→13、SCN 41→52**；vm1 与笔电两侧 sha256 逐一核对一致（`93050730…` / `35cd7b2f…`），archive 共 **49** 件、in-flight **0**。commit **`1fb3e53`**。 |
| **⚠️ 这批归档带来的两个口径，别当已了结** | **① A14 ✅ 已销（2026-10-17 模拟器复测，v1.32.34）**：用户真机自测「都是正常的」，模拟器复测给出机制——**侧栏收起态视口内 16 个图标按钮 0 处视觉区错配**；展开态 30 处但 `aVisInB`/`bVisInA` 全 false，真因是**展开的侧栏抽屉盖住了主视图 header 那一排图标**（`More ways to open` 图标中心的 `elementFromPoint` 返回的**不是按钮**）。⇒ spec 那句「窄屏命中区不重叠」站得住，但**断言只能在收起态评估**（口径已写进用例 §QA-A14）。**② 新增 1 条 WARNING**：`dsh-host-plugin` 的「提问推送（宿主插件路径）」正文 **390→577 字**（>500 字**风格 WARNING，不是 ERROR**，由 `dsh-push-web-link-out-of-box` 的 MODIFIED 块带来；要消得单开一轮拆措辞）。另记一笔诚实账：本轮的补齐脚本因括号笔误 SyntaxError **一行没跑**，但这 5 个 delta 的 MODIFIED 块本来就抄全了现网 scenario ⇒ 闸门没触发、结果不受影响——**可信的是 CLI 的闸门，不是我的脚本**。 |
| **✅ openspec 归档 4 个玻璃化 change（2026-10-16 22:1x，用户「可以」）** | `app-overlay-opacity`(v1.32.11) / `app-doc-panel-opacity`(12) / `app-content-block-opacity`(13) / `app-glass-layout-chain`(15) ⇒ `openspec/changes/archive/2026-10-17-*`；`companion-app` spec **REQ 25→32、SCN 126→165、600→789 行**。终检 `validate --changes --strict` **5/5**、`--specs --strict` **7/7** 全过，正文 >500 字的 WARNING 归零；`--archived` 的 7 条失败全是 2026-10-10~13 的老归档件（无 tasks.md，先前就有）。commit **`df08143`**。 |
| **🔴 openspec archive 的 MODIFIED 闸门：delta 必须抄全「归档那一刻」的现网 scenario（本轮撞三次）** | MODIFIED 是**整块替换**，CLI 见到「现网有、delta 没有」的 scenario 就报 **`archive_spec_update_failed`** 并**原子回滚**（`No files were changed`，不会写坏一半）。这四个 delta 都是按**更早**的 spec 状态写的 ⇒ 顺序归档时后者缺前者刚写进现网的那条：doc-panel 缺 overlay 的「浮层判定不依赖 CSS-module 哈希」，glass-layout-chain 还额外缺 content-block 的「聊天里的大代码块不被大容器分支抹成全透明」。⇒ 归档前 MUST 按 **scenario 标题名**与现网 spec 精确对照补齐（**别用「文件里出现过这个词」**——我先用这条把两个其实缺的误判成已存在）。补齐后逐字节核对：现网 requirement 块 == 归档 delta 块（5954 字符）才算合并忠实。 |
| **🧰 openspec 只能在 vm1 跑，姿势是「干净副本 + tar 回灌」** | vm1 `openspec 1.14.1`（笔电/台式机无 CLI）。**别用 vm1 那个仓**（`92147dd` 陈旧脏快照）⇒ `mkdir ~/osp94` + `scp -r 笔电的 openspec` 进去，`list / validate / archive` 全在 `~/osp94` 里跑（**不需要 git**）；跑完 `tar czf` 回灌、整目录替换（**两侧文件数与 sha256 一致**才算过：本轮 170 文件 / `c4f97045…`）。ssh 侧三条纪律：① 脚本落盘 scp 再 `bash 文件 < /dev/null`（**内联引号会挂死 ssh**，本轮挂过一次 120s）；② awk 用 `-f 文件`，别在 bash 里拼 awk；③ 每条远端调用带硬超时。 |
| **✅ 公开仓已同步到 v1.32.28（独立复查过，不是只看脚本自报）** | `export-public.ps1`：先 `-DryRun` 过闸门（486 个文本文件、机器名/IP/token 全替换）⇒ 正式跑 **gitee / github / origin 三远端 sha 全 = `8c08d6a`**；公开仓 `versionCode=94 / 1.32.28` 与私有一致；泄漏复查 **0 条真值**（`hk_hosttoken0000000000000000` 是 selftest 合成夹具、`regToken` 全是字段名与文档占位）。⚠️ **`Start-Process -ArgumentList` 在 PS 5.1 下不给含空格的参数加引号** ⇒ `-Msg "…"` 被拆成位置参数、`-Private` 抢到 `v1.32.28` 报 `Push-Location 找不到路径`；必须自己用 `[char]34` 把值包起来。 |
| **✅ v1.32.28 / 94 已发布（2026-10-16 21:3x，诊断 HUD 改为可选开关）** | 内层流水线 **`SUMMARY: 10/10`**（四态矩阵 PASS）；apk **10,999,916 B**；`?v=94`，更新通知 id **iNaVTBACu3XK**。用户原话：「打印可以关掉吗，或者做个开启关闭打印的开关，这样下次出现问题也好调试」。改动：HUD **默认关**；主界面第三行新增 **「调试浮层：关/开」** 按钮（新文件 `DiagPrefs.kt`，存 `shared_prefs/dshpush.xml` 的 `diagHud`）；注入脚本时把开关值**烘进字符串**，切完回页面由 `onResume` 里的 `window.__dshDiagSet()` **热改**，不必重开页面。 **用户 2026-10-16「验收通过」**（v93 的灰带修复也在前一版被用户确认：用户「这次的正常了」）。 |
| **🧬 诊断开关的三条链路（模拟器实测，不是看代码）** | ① 默认（prefs 里无 key）⇒ 页面 **无 `#dsh-diag`**；② 开关 ON 后新开页面 ⇒ HUD 在（`dshDiagOn=true` 烘进脚本）；③ 页面活着时把开关切 OFF 再回页面 ⇒ `onResume` 推 `__dshDiagSet(false)`，HUD 当场消失。页内 CDP 探针（`runjs.mjs`）：`typeof window.__dshDiagSet === 'function'`、`set(true)` 出 HUD（首行 `vh=671 vv=671 vw=360`）、`set(false)` 移除。开关本身也走真 UI 验证：主界面点按钮 ⇒ prefs `diagHud="true"`、按钮文字变「调试浮层：开」。 |
| **🧰 模拟器上点按钮的取证法（uiautomator 被常驻动画卡死）** | 主界面有**永不停止**的呼吸/闪烁 `ObjectAnimator` ⇒ `uiautomator dump` 直接报 **`ERROR: could not get idle state`**，而 `dumpsys activity top` 给的 bounds 是**相对父容器**的（自己算绝对坐标极易错一屏）。可行姿势：`settings put global window_animation_scale 0` + `transition_animation_scale 0` + **`animator_duration_scale 0`** ⇒ 再 dump 就成功，且给**绝对屏幕 bounds**（本轮「调试浮层」= `[72,2668][1368,2860]`）。**用完三个 scale 都要恢复 1**。教训：别拿缩放预览图目测坐标去点（本轮目测 1856 全落空，实际在 2764）。 |
| **✅ v1.32.27 / 93 已发布（2026-10-16 21:1x，灰带真因命中）** | 内层流水线 **`SUMMARY: 10/10`**（四态矩阵 PASS）；apk 见日志；`?v=93`，更新通知 id **JYZ84gaxp9d7**。改动：`cbmEl` 改用 **`_card` 类名锚点**定位卡片 + 几何兜底改**绝对像素阈值**，并清掉键盘态误写的那层。 **用户已确认灰带消失**（原话「这次的正常了」）。 |
| **🔴 灰带真因（v92 的临时 HUD 一击命中，实拍证据）** | 真机键盘弹起时 HUD 打出：**`vh=363 vv=364 vw=360`**、`row rgba(0, 0, 0, 0.15) why=bg15 RlGAzG_grow`。⇒ 卡片定位用的是 `cbmR.height>vh*0.08` 这个**随视口变化**的阈值：vh 从 690 掉到 363，阈值 55px→**29px**，于是 **36px 高的输入行先被当成卡片**，被写成 `rgba(0,0,0,0.15)`（它原生是**黑色**）＝一条 15% 黑纱，就是用户看到的灰带。模拟器 vh=671（阈值 54px）时输入行过不了 ⇒ **只有真机键盘态会犯**，这也是前两版改错方向的原因。 |
| **⛔ 新硬规矩：分辨「卡片 vs 输入行」MUST NOT 用视口相对阈值** | 凡判据里出现 `vh*0.xx` / `vw*0.xx` 来划尺寸边界，都要先问「键盘弹起/分屏/旋转时这个阈值会变成多少」。本轮教训：`vh*0.08` 在键盘态直接腰斩 ⇒ 把输入行判成卡片。正确做法：**结构化锚点优先**（类名片段 `_card`，hash 无关），几何只做**绝对像素兜底**（宽>半屏 + 高 48~240）。另外：键盘态 WebView **会 resize**（690→363），凡是「只在键盘态出现」的问题，第一反应就该是「某个 vh/vw 判据变了」。 |
| **🧬 临时 HUD 的价值（可复用套路）** | 模拟器复现不了真机时才用：往页面注入一个 `position:fixed` 的 `#dsh-diag`（每秒刷新，11px 等宽字，深底白字），打印 `vh/vv/vw`、`.dshOv` 列表、以及目标元素+4 层祖先的 computed 底色 / `__dshWhy` / 是否被标记；各上色分支写 `e.__dshWhy`（ov / bg15 / bg45 / clr）。用户截一张图即定位，省掉 2-3 轮瞎猜。**HUD 自身要加进快速通道类名闸**（`dsh-diag`），**定位完必须删**。 |
| **⚠️ v1.32.26 / 92 = 临时诊断版（2026-10-16 20:4x）** | v91 的「键盘态 composer 误判浮层」修法**没解决**用户报的灰带（用户 20:41 截图仍在）。改法：① 0.45 通道也排除「输入框的祖先」（只留 cbmEl 走 0.15）；② 各分支写 `__dshWhy`（ov/bg15/bg45）；③ 页面左上角注入 **`#dsh-diag` 临时 HUD**，每秒打印 `vh/vv/vw`、`.dshOv` 列表、card/row/inp 与 4 层祖先的 computed 底色 + `why` + 是否被标记 ⇒ **让用户截图即定位**（模拟器键盘不 resize，复现不了）。装包：`?v=92`，通知 id **HKVhdAt3TgHF**。**下一版必须删掉 HUD**。 |
| **✅ v1.32.25 / 91 已发布（2026-10-16 19:4x，键盘态输入框变实板）** | 内层流水线 **`SUMMARY: 10/10`**（含四态矩阵）；apk **10,998,148 B**；更新通知 id **2Wm0gZ9RlFvs**；`?v=91`。 |
| **🔴 真机现象与机制：键盘弹起 ⇒ composer 被判成浮层 ⇒ 输入框变实板** | 用户 19:21/19:23 截图：「刚进来正常，一点输入框就变这样」。机制：键盘弹起时 WebView **resize**（视口降到 ~300 CSS 高），页面把 composer 改成 **position:fixed + 高 z** 贴到键盘上；它下面有 **+/权限/模型/发送 4 个可交互子项** ⇒ 正好命中浮层几何臂（fixed + z≥10 + ≤90%×90% + 可交互子项≥3）⇒ 被判成浮层 ⇒ 要么加 `.dshOv`（盖 0.60 遮罩）、要么被 ovRole 分支放行而保留**原生不透明白**，两种都让输入框变成实板。**v90 把 seat 白纸拿掉之前这层被盖着看不见**，属同一根因链第二段。 |
| **🧬 修法：两处入口同一道闸 ——「含聊天输入框的元素一律不是浮层」** | ① 主循环 isOv 判定加 `!(cbmT&&e.contains&&e.contains(cbmT))`；② 快速通道 `fastOv` 加 `querySelector('[contenteditable=true]')` 命中即 return，另加 **composerSeat / composerStack 名字保险**（wrapper 可能先插入、后把 composer 搬进来）。判据用「包含输入框」而非类名：键盘态下 React 可能把 composer 挪进新 wrapper/portal，但祖先里总有那个 contenteditable。⛔ 模拟器**复现不了**：它的键盘是**盖在页面上**（不 resize、composer 不 fixed）⇒ 只能机制推理 + 真机验证。 |
| **⚠️ 红线复核：「+」菜单遮罩未被这道闸误伤** | 修复后重跑 + 菜单探针：最外层 `_surface_ri079_1 Z9Jnlq_menu` 仍是 **`rgba(255,255,255,0.6)`**、内层 viewport 透明 ✓（菜单里没有 contenteditable，故不受影响）。 |
| **✅ v1.32.24 / 90 已发布（2026-10-16 18:3x，底部实底真因命中）** | 内层流水线 **`SUMMARY: 10/10`**（含四态矩阵）；apk **10,998,092 B**；更新通知 id **FhIvET2kqIuQ**；链接 `?v=90`。改动：把页面自己的 **`composerSeat` 白渐变**用样式表置 none。 |
| **🔴 真因：底部那块白不是我们补的底色，是页面自己的「白纸」** | `Dc7zOa_composerSeat`（297×128，`position:sticky`，z-index 7）带 `linear-gradient(color(srgb 0 0 0 / 0) 0px, rgb(255, 255, 255) 36px)` —— **36px 以下是纯白不透明**。它就在输入框卡片正后方 ⇒ 白盖白，**我们给卡片写的任何 alpha 都不可能被看见**。用户「还是老样子」完全正确，我上一版的验证（只看计算值）是错的。 |
| **🧬 判据：同一区域逐点 A/B（强制重绘后），模拟器与真机同分辨率 1380×3036** | 卡片内联底色 **0.15 与 0.45：72540 个采样点里 0 个不同**；把 seat 渐变置 none：**33984 个点变化**，底部均值 **L 244.0 → 232.3**；受控同页实验细节透出比 **0.729 → 0.791**（聊天区作对照）。用户真机同指纹：越靠下越白（透出比 0.334 → 0.257 → 0.179，最下面 mean L 251 ≈ 纯白）⇒ 真机效果会比模拟器明显得多（模拟器壁纸是平灰）。 |
| **⚠️ 取证陷阱（本轮连踩两次）：模拟器 `screencap` 会拿到陈旧的合成帧** | 改完样式立刻抓图，**红/绿标记当场看不见**（我因此误判「改了没变化」）。必须**触发重绘**再抓：① `adb shell wm size <w>x<h>` 变更一次（也顺便把模拟器设成真机分辨率，方便逐点对齐）；② 或改一处相邻样式（实测：恢复 seat 的 `background-image` 后，之前设的红色才出现）。＝任何「改样式 → 抓图比较」的结论都必须先证明这一帧是新画的。 |
| **🎚️ 现在的可调档（用户一句话就能改）** | ① **seat 白渐变**：`none`（现档，底部与聊天区一致）→ 也可给 `linear-gradient(transparent, rgba(255,255,255,0.30))` 留一点衬底保可读性；② **卡片 alpha**（seat 关掉后才看得见）：0 = 45%、**0.15 = 53.3%**（现档）、0.30 = 61.5%。 |
| **⚠️ 教训：改颜色前先确认「谁在画这一片」** | 判据不是「该元素的 computed background-color 是多少」，而是**逐点 A/B 或涂色标记实测**（谁涂红，红就出现在谁的地盘）。本轮 `isOv`/卡片/veil 三层里，真正画底部的是**没被我们碰过的 seat**。同一坑还适用于：伪元素、`background-image` 渐变、`box-shadow` 大扩散、以及「白盖白 ⇒ 改动不可见」。 |
| **✅ v1.32.23 / 89 已发布（2026-10-16 16:3x，底部实底断根）** | `release.ps1 -Version 1.32.23 -VersionCode 89` ⇒ 内层流水线 **`SUMMARY: 10/10`**（含四态矩阵 `states=4 fails=0`）；apk **10,998,056 B**，线上 `?v=89` curl 回来**字节完全一致**；更新通知 id **Hfpr0GCvkIYe**。改动只有一处：**输入框卡片** 0.45 → **0.15**（`if(isCbm)ga=0.15;`）。 |
| **🧬 底部「实底」真因：卡片与整页 veil 各 0.45 ⇒ 叠成 69.8%（可复用判据）** | 逐层探针（祖先链 + 全部 `position:fixed` 覆盖层，乘 (1−a)）实测：卡片 `ragba(255,255,255,0.45)` × veil `ragba(255,255,255,0.45)` = **69.8%**，与用户真机截图沿卡片顶边（x=1150）L **144.3 → 231.2** 反推的 **0.70** 完全对上。降到 0.15 后 **53.3%**（聊天区只有 veil = 45%，所以底部原来明显更实）。⛔ `document.elementsFromPoint` **跳过 `pointer-events:none`** 的元素，会漏掉 veil（它正是 `pe:none; z:-1; fixed`）⇒ 命中栈探针**少算一层**，必须走「祖先链 + 固定层枚举」。 |
| **🎚️ 0.15 的备选档（用户一句话就能改）** | 只改 `if(isCbm)ga=0.15` 那一个数字：**0** = 与聊天区完全一致（45%，卡片只剩边框）；**0.15** = 现档（**53.3%**，留一点卡片轮廓）；**0.30** = 更实（**61.5%**）。改完重跑 `release.ps1`（约 2 分钟）。 |
| **⚠️ 本轮三条硬坑（判据照抄）** | **① 幂等闸门会永久锁死卡片**：`if(!isOv&&!(big&&isPanel)&&!isCB&&!isLayout&&a0<1)continue;` ⇒ 卡片被写过 0.45 后 `a0<1` 恒成立，之后怎么改 alpha 都落不到它身上（实测：把内联改成哨兵色，**2.8s 无人重写**）⇒ 必须给它 `!isCbm` 放行（只对这一个元素，重写同值幂等）。**② 判据 MUST NOT 依赖布局位置**：`bottom>vh*0.72` 在冷启动那一轮为 false（卡片还没落位），而**布局位移不触发 MutationObserver** ⇒ 永远不会补第二轮，卡片停在 0.45 ⇒ 改成「从整页唯一的 `contenteditable` 往上取第一个『宽>半屏、高 8%~50% 视口』的祖先」，循环外一次算好。**③ `var` 不能落在别的函数体里**：把 `var cbmEl` 插进 `_cbn(){…}` 内，外层 `e===cbmEl` 直接 **ReferenceError，整段注入当场全废**（症状与语法错一样：卡片实底 a=1、veil 不存在、侧栏 alpha=1、矩阵 collapsed FAIL）。 |
| **⚠️ 拆行写 if(...) 会漏右括号，而括号审计会被字符串里的 ) 骗过** | `.indexOf(',0.15)')>=0` 里的 `)` 在**字符串字面量内**，按字符计数的审计脚本会报「平衡」而 JS 实际 SyntaxError。规矩：**每个 JS 片段行自己括号自平衡**；另 `})());` 比原来的 `})();` 多一个 `)` 同样能让整段注入静默全废。 |
| **⚠️ 两条工具面（本轮各卡一次）** | **① `verify/release.ps1` 没有 `-Deploy` 参数**——它内部本来就调 `-Deploy`；多传一个 ⇒ 报 `Missing an argument for parameter 'DeployNote'`，且**脚本一行都没跑**（输出 0 字节）⇒ rc 别信，认**内层流水线自己的 `verify-*.log`**（本轮 B TSUMMARY: 10/10` 就在那儿）。**② `release.ps1` 用 Write-Host 打印**，PS 5.1 下 `2>&1 \| Out-File` **抓不到**（文件 0 字节）⇒ 要用 `*>&1`。 |
| **⚠️ 模拟器会整台消失（不是 offline）** | 症状：两台机器 `adb devices` 都列不到设备、矩阵 `verdict=ENV states=2`。根因是笔电上的模拟器进程死了 ⇒ 用计划任务拉回：`schtasks /Run /TN dsh-emu`（动作 = `G:\Android\run-emu.cmd`），约 8s 后 `emulator-5554` 出现（本轮实测）。⚠️ 冷启动后**应用数据会被洗掉**（`shared_prefs/dshpush.xml` 不存在 ⇒ 页面停在配置页）⇒ 必须重跑一次流水线把 prefs 种回去。另：PowerShell **变量名不区分大小写**，循环变量 `$a` 会把 `$A`（adb 路径）覆盖成任务动作对象 ⇒ 报 `MSFT_TaskExecAction 不是 cmdlet`。 |
| **✅ 真机确认：0.60 遮罩定案，不再调档（用户 15:24 截图）** | 用户原话「**效果很不错，这才是我最初想要的效果**」。截图口径：菜单条目（文件/目标/计划/反馈/压缩/权限/模型/下载日志）全部读得清，背后正文（「已编辑 8 个文件」「E:/work/work_dsh/dsh-push/ve…」）只剩**淡影**不再压字，卡片边沿是**软过渡**、没有 v1.32.20 那种硬色差，标题行「添加」那一圈也在遮罩内。**⇒ 这条缺陷链（v1.32.11 → 19 → 20 → 21 → 22）到此关闭；0.45 / 0.72 两个备选档的实测数据已登记在上面，日后要调只改 CSS 里那一个数。** |
| **✅ v1.32.22 / 88 已发布并真机确认（2026-10-16 15:2x）** | release.ps1 -Version 1.32.22 -VersionCode 88 -Deploy ⇒ **SUMMARY: 10/10**；apk **10,997,812 B**，线上 ?v=88 的 Content-Length 逐位相同；更新通知 id **WMdp8FEzwkpg**。改的只有一件事：浮层补一层 **0.60 深色遮罩**（深色主题 rgba(18,24,40,.60)，浅色主题给白），并**当帧**上色。提交 **5900e35**。 |
| **🔴 「不填充」的代价兑现了：背后正文透上来** | 用户 14:24 真机截图：菜单透明后，背后整排正文（「深度求索中，用时9分…」「已压缩59条历史…」）直接透到菜单条目上，白字压黑字读不清。⇒ 原生那层约 **18% 减光**只够挡壁纸、不够挡字。**「不填充」只对了一半：色差确实断了，可读性反而更差。** |
| **🧬 遮罩浓度四档真合成实测，拐点在 0.45~0.60（可复用判据）** | 模拟器**浅灰壁纸=最坏情形**（背后黑字鬼影最重）。同一区域 42064 个采样点的高频边缘能量（越高=越透）：**0 遮罩 26.90 / 0.45 → 18.15（−32%）/ 0.60 → 16.36（−39%）/ 0.72 → 15.45（−43%）**；0.45→0.72 只再多压 15% 却把壁纸压成暗块 ⇒ 取 **0.60**。装机后实测 **16.36 / meanLum 77.9**，与选定的单层 0.60 档**逐位相同**。 |
| **🔴 backdrop-filter 在透明 WebView 上完全无效（别再试磨砂）** | 给浮层加 blur(16px) 后与不加做真合成逐点对照：**857 个采样点 0 个不同**。原因：Chromium 的 backdrop root 在**透明页**上是空的，糊不了原生壁纸、也糊不到页内内容。⇒ 输入框卡片那条 blur(12px) 同样是白花的（只有它的 0.45 底色在起作用）。**唯一的杠杆就是遮罩 alpha。** |
| **⚠️ 遮罩改成「打标记 + CSS」，不在 JS 里写色（防双层叠加）** | 实测菜单插入时**外层定位壳与内滚区会被同时判成浮层**，各写一层 0.60 会叠成 **0.84**（比实测最好的档深一大截）。改成 JS 只加 .dshOv、颜色交给 #dsh-ov-style 里的一条规则，选择器 **.dshOv:not(.dshOv .dshOv)**（不在另一个 .dshOv 里面的那个）保证**只有最外层卡片**上色，且后加的后代会自动把色「让」过去，无需重排顺序。CSS 文本从 Kotlin 串里拼出来逐字符核对过：花括号净深度 0、important 两处。 |
| **⚠️ 快速通道两条必须有的闸（各配一次实测失败）** | **① 类名闸**：侧栏是我们自己改成 position:fixed + z-index:60 的，尺寸与可交互子项数**全都过闸**，不排就被盖成实底 ⇒ geom-matrix 报「侧栏 alpha 1 不在 [0.4,0.5]」；主循环靠类名排除，快速通道 MUST 同样排除 byninw_ / 2h3hww_root / dc7zoa_root / dsh-theme-veil。**② 上色时机**：全量 apply() 一轮本身 ~780ms，防抖怎么调都救不回，必须在观察器回调里**同步**打标记 ⇒ 实测遮罩比记录器发现菜单还早一帧（**−79ms**），用户抱怨的「等几百 ms」彻底消失。 |
| **⚠️ Kotlin 串里写 CSS/正则的三条硬规矩（本轮连踩四次）** | **① 单个 { 就合法，别写 **{{**（那是别的语言的插值写法）**，写成双括号会把 {{ 原样发进 CSS 把规则弄坏；**② 跨行拼接的 JS 字符串段里别各自带引号**，拼出 'a''b' 就是语法错；**③ 正则括号必须闭合**——例如把 (\d+),\s*(\d+) 写成 (\d+,\s*\d+ 少一个右括号，在 JS 里就是 Unterminated group，**整段注入脚本静默不执行**（表现是「什么都没上色、inlineBg 空、veil (none)」，极易误判成装机没生效）。审计要先把 Kotlin 的 \\ 反转义再数括号，否则连一直在跑的旧行也会被误报。 |
| **✅ v1.32.21 真机确认（用户 14:24 截图，「不填充」是对的）** | 用户：「也有色差，不过是透明的不明显；上一版不透明所以比较明显」——与像素取证完全对上（x=900 竖切，壁纸连续处）：菜单**外** L≈145（145/156/152/145/145/141）、菜单**内** L≈119（连续 7 行平台段）⇒ **菜单自身那层本来就有约 18% 的减光**，不是抗锯齿假象，这正是「正文不会透上来」的来源。上一版**明显**的色差 = 我们那层不透明底色与原生发丝线打架；现在残留的「不明显色差」= DSH Web 原生设计本身 ⇒ **不再动** |
| **✅ v1.32.21 / 87 已发布（2026-10-16 14:2x，用户提出「直接不填充」后断根）** | 用户真机反馈 v1.32.20 仍是「边沿色差不一样、等几百 ms 才填充好」，并给出关键判断「**本来就不会把文字透上来的**」⇒ **浮层一律不再补底色**（撤掉 v1.32.11 起的补色、v1.32.20 的去发丝线与快速通道，净删 52 行）。实测：菜单内联底色为空、**原生 0.5px 白发丝线回归且与原生底色配套**；真合成像素菜单区一路 `rgb(139,141,152)` **内外同色无环**。`SUMMARY: 10/10 passed`、四态矩阵 PASS、`?v=87`、apk **10,997,152 B**、ntfy id **`o5NajBRxQDhr`**；commit **`25d94b8`** |
| **🔴 断根结论：色差与延迟**同源**，都是「我们补的那层底色」** | 色差 = 补的底色与浮层自带的发丝线不配套（那条线是配**原生**底色调的）；延迟 = 补色要等全量 `apply()` 一轮（模拟器 ~780ms、真机更慢，快速通道也只是提前一帧）。**不补 ⇒ 两个一起消失**，浮层恢复 DSH Web 原生外观。回头看：v1.32.11 补 0.92 → v1.32.19 补几何豁免 → v1.32.20 alpha=1+去线+快速通道，**三个版本都在给一个不该存在的补色打补丁**。⇒ 以后遇到「浮层背景不对」，**先问「能不能不补」**再问补什么档位 |
| **⚠️ `isOv` 分支的真正作用不是上色，是互斥闸门（别删）** | 命中后浮层不会落到 `isLayout`（写 transparent）/ `isPanel`（写原生色相）/ `isCB` 三条通道——删掉分支会让菜单被写 transparent 或错误色相，**比不补更糟**。现在分支体只留 `e.__dshGlass=0;` 认领。`ovFallback`/`bm`/`blum` 降级为**备用代码**（就地标注，回滚点 commit `18a768d`）；观察器撤掉 `hasOv`/`fastOv` 回到最初的 400ms 防抖 |
| **⚠️ 「不填充」的代价与判据（真机为准）** | 菜单现在**透出壁纸**。模拟器壁纸是**浅灰平色** ⇒ 模拟器上菜单呈浅灰底、白字对比度差，**这是模拟器壁纸所致，不代表真机**；真机壁纸暗时无碍，但**亮壁纸区（浅色立绘的白裙等）压在菜单后面时会降低正文对比度**。用户本人当测试员，以真机观感定；若嫌透，回滚点 `18a768d`（alpha=1 版）或折中「只在浮层出现 N ms 后补」 |
| **⚠️ 开源同步「半同步」根因（已修进脚本，判据照抄）** | export-public.ps1 原来只推 **origin + gitee**，而这个公开克隆里 **origin 与 gitee 都指向 Gitee，GitHub 是第三个 remote github** ⇒ **脚本从来没推过 GitHub**，却照样打印 exported to GitHub + Gitee public（v1.32.20、v1.32.21 连着两次落后一整版，我手工补推 0cf3d19..0fe08bf、0fe08bf..61fd20f）。**已修**：改成遍历 git remote 逐个推，再对每个 remote 跑 git ls-remote <r> master 与本地 HEAD 比对，不一致就 throw ⇒ 那句成功语现在可信了，但验收仍以 ref 为准。两条独立坑仍在：① **别在 run_code 里进程内 & 调它**——脚本内 ErrorActionPreference=Stop，PS 5.1 把 Gitee 横幅（stderr）升级成终止错误会打断后半程；用 cmd /c "powershell -File … > f 2>&1" 起子进程。② -Msg **别穿引号层**（实测被吞后消息第二个词漏进 -Private ⇒ Push-Location … popup PathNotFound），把消息写进生成的 ASCII 包装脚本最稳 |
| **✅ v1.32.20 / 86 已发布（2026-10-16 14:0x，用户真机三轮反馈后定案）** | 上传菜单背景「没铺满」三处同修：① 浮层底色 alpha 0.96 → **完全不透明 `rgb()`**；② 丢掉浮层自带的 **0.5px 白 0.16 发丝描边**（`box-shadow` 第一段，两段黑色投影保留）；③ 新浮层**当帧上色**快速通道。`release.ps1 -Version 1.32.20 -VersionCode 86` ⇒ **`SUMMARY: 10/10 passed`**、四态矩阵 `states=4 fails=0`、apk **10,997,824 B**、`?v=86`、更新通知 id **`ouIpqvQ0BesZ`**；commit **`18a768d`** 已推 `origin/master` |
| **🔴 本轮三个真因（全部实测，非推测）** | **① alpha 0.96 仍透底**：压在亮壁纸/白正文上，4% 透光就能看到底层内容淡影（v1.32.12 阅读面板当年也是实测 0.96 留淡影才定成 1，同一个道理）。**② 内沿浅色环**：`boxShadow` 第一段 `rgba(255,255,255,0.16) 0px 0px 0px 0.5px` 是配**原生底色**调的发丝线，dpr 3.75 下 ≈2 物理 px；真机实测内沿 `rgb(38,45,58)` vs 内部 `rgb(18,25,41)` ⇒ 用户读成「底色没涂到边、内沿一圈颜色不一样」（**不是透，是色差**）。**③ 上色延迟**：页内 rAF（16ms 精度）实测点击后 **112–161ms** 菜单已存在（absolute/z=100），底色却要 **784ms** 后才写上 |
| **🧬 可复用配方：浮层「先透后实」的量化与修法** | 时序**别用 CDP 往返采样**（单次 90–900ms 抖动，量不准）：页内 **rAF 逐帧轮询**记 `点击 / 首次存在 / 首次有底色` 三个 `performance.now()`。**瓶颈往往不是 400ms 防抖，而是全量 `apply()` 一轮本身 ~780ms** ⇒ 加**快速通道**：观察器发现新插入的定位浮层**当场补色**，不等全量轮。判据**两选一**（可交互子项数 **或** 类名线索 `menu\|surface\|overlay\|dialog\|popover\|dropdown\|popup\|sheet\|listbox`）——菜单刚插入时**子项还是 0 个**（实测条目 t=442ms 才落地），只靠子项数就只能等重试。修完 **12ms** 上色（点击→实心 173ms，原 ~900ms） |
| **⚠️ 快速通道自身的坑：BFS 尺寸闸必须与上色闸完全一致** | `hasOv` 先命中先返回，返回的是外层定位壳 `RlGAzG_overlayAnchor`（**265×0**）；壳过不了 `fastOv` 的 `height>80` ⇒ 快速通道**整轮空转**、仍等全量轮的 266ms。把 `hasOv` 的 `offsetWidth>60&&offsetHeight>40` 抬到与 `fastOv` 相同的 `>100 && >80`，一帧内命中真身（265×343）⇒ 12ms |
| **⚠️ 本轮新踩三条（判据照抄）** | **① CDP `Page.captureScreenshot` 把透明页合成到白底** ⇒ 细窄的未铺区/半透底在截图里**看不见**，v1.32.19 就是这样「验过」却漏到真机 ⇒ 浮层/背景类改动 MUST 用 `adb shell screencap -p /sdcard/x.png` + pull 的**真合成** + 像素取样。**② 模拟器壁纸是浅灰平色** ⇒ 同一个 alpha 在模拟器看不出透底，真机是亮立绘就明显 ⇒「模拟器干净」≠「真机干净」。**③ 探针残留的 `adb forward` 会让流水线假失败**：`geom-matrix` 报 **`verdict=ENV; states=0`**、drive 从 22s 涨到 95s ⇒ 跑流水线前先 `adb forward --remove-all` + `am force-stop`，**别去改代码** |
| **🧾 本轮耗时实测（补进基线）** | 一次「改码 → vm1 编译 → 装机 → 页内复测延迟」闭环 **≈90s**；流水线不带 `-Deploy` **45–52s**（drive 22–95s 波动大，受模拟器负载影响）；`release.ps1 -SkipExport` 端到端 **≈75s**；页内 rAF 探针一轮 **≈18s** |
| **✅ v1.32.19 / 85 已发布（2026-10-16 12:5x，新流程第一次全程跑通）** | 「改代码 → 编译 → 推送」三步一次做完：release.ps1 -Version 1.32.19 -VersionCode 85 ⇒ 内层流水线 **SUMMARY: 10/10 passed**（46s）、四态几何矩阵 **states=4 fails=0**、apk **10,997,168 B**、链接 https://ntfy.cpyh.xyz/dl/dsh-push.apk?v=85 、更新通知 id **a7wKu6X4cFGR**、公开镜像 exported to GitHub + Gitee public。提交 **a6bb489** 已推 gitee。用户只需在手机上点卡片验证一项：**「+」菜单背景是否实心、正文不再叠印**。 |
| **🔴 本轮缺陷与根因（用户截图报「上传文件窗口背景没铺全」）** | 模拟器 CDP 实测（不是推测）：弹层 _surface_ri079_1 Z9Jnlq_menu 自身、::before、::after **全是 rgba(0,0,0,0)**，只有一条 0.5px 描边阴影，内联被我们写成 **transparent !important** 且 __dshGlass=1。判据逐条件重放：absolute ✓ z=100 ✓ 265x343 未超 90% ✓ 8 个可交互子项 ✓ ⇒ **isOv 本该命中**；但 L1004 的豁免只给 role 命中的浮层（v1.32.11 当时假定「真菜单正是 role=listbox」），而这个菜单 **role 属性为空**，只能走几何臂，而它 265x343 = 73.6%vw x 51.1%vh **恰好越过 50% 阈值** ⇒ 整个条件为假 ⇒ 浮层分支被跳过 ⇒ 落到大容器分支写 transparent。**A/B 排除时机**：菜单全开时手动触发变异让 apply() 重跑，底色仍是 transparent ⇒ 是判据漏口不是观察器。修法：几何臂浮层同样豁免，但 >90%x90% 近全屏定位面板除外（继续走 isPanel 取原生色相，保住 v1.32.12 文档预览面板红线）；壁纸通道是 static/relative 进不了 isOv ⇒ v1.32.6 红线不动。 |
| **🧬 可复用配方：CDP 抓「弹层为什么没上色」只要 12s** | 复用 geom-matrix.mjs 的 hostsFromPrefs + openCold，再加三步：① **Emulation.setEmulatedMedia 强制 dark**（见下行坑①）；② 点 composer 的「+」用 **document.elementFromPoint(90,617)** 再往上找最近的 BUTTON（实测命中 RlGAzG_add，aria=Add files or run commands）——**按文案匹配会点到顶栏的 More ways to open**；③ 把注入里的浮层判据**逐条件**在页面上重放一遍（position / zIndex / w,h 与 vw,vh 的比值 / querySelectorAll 计数 / __dshGlass / 内联全文），一次就定位到是哪一条闸门拦住的。弹层匹配条件：position 为 fixed|absolute + 宽高 ≥120 + innerText 短且含 Commands/Export。 |
| **⚠️ 本轮新踩三条（判据照抄）** | **① 模拟器 WebView 默认 prefers-color-scheme = light，而用户真机是 dark**：DSH Web 的主题跟这个走，取证前 MUST 先 Emulation.setEmulatedMedia 模拟 dark，否则截图是浅底、颜色结论全错（CDP 截图对透明背景还额外按白底合成）。**② ntfy 回读卡片不可用**：https://ntfy.cpyh.xyz/dsh?poll=true&… 经边缘层返回的是 **4481 B 网页壳 HTML**（带不带 token、加不加 Accept 都一样），/dsh/json 是**流式不返回**会撞 run_code 截止 ⇒ 卡片送达只认流水线自己的 [PASS] update-notify - id=…。**③ run_code 的 code 参数是逐字插入、不做转义处理**（我此前一直以为会按模板串解义）：所以串里写 \\n 到程序里就是「反斜杠+反斜杠+n」；反过来，**写进 .mjs 的 JS 双引号串里的 \n 会被解成真换行**，放进正则就 SyntaxError ⇒ 表达式里换行一律用 String.fromCharCode(10)，内层选择器只用单引号（外层已是双引号）。一次性探针落盘后 MUST node --check 再跑（本轮 4 次解析错全靠这一步拦住）。 |
| **🧾 本轮耗时实测（补充基线）** | 探针冷启动一轮 **12s**（含 force-stop + am start + 就绪轮询 + 点击 + 截图）；流水线不带 -Deploy 首轮 **60s**（构建 23s、drive 34s 累计、四态矩阵 59s 累计），release 内层带 -Deploy **46s**（构建 10s、drive 19s、矩阵 45s、deploy+通知 46s）；release.ps1 全程含公开镜像同步约 **75s**。瓶颈仍是 agent 读码取证：本轮从截图到定位根因共 6 个探针、约 70s 机器时间。 |
| **✅ v1.32.18 / 84 已发布（2026-10-16 09:39，单人模式首版）** | `dsh-app-verify.ps1 -Deploy` ⇒ **`SUMMARY: 9/9 passed`**；`[PASS] build-vm1 apk 10,997,172 B` → `emulator-up` → `install` → `push-received`（`PUSH_HTTP=200`，body `auto-verify 1792114736`）→ `mid-unique` → `entry-unread` → `screenshot` → `deploy` **`?v=84`** → `update-notify` **id `b1hq0TQHGFzF`**。发版后自检：线上 `?v=84` **HTTP 200 / 10,997,172 B**（与构建字节一致）；ntfy 中文正文 **U+FFFD=0**、含「挤压回归」「一字一行」、prio 4、动作 `?v=84`。发版截图 `verify/rel-v132-18-card.png` 里状态卡片实时显示 **「已连接（v1.32.18）」** ⇒ 纪律 25 在新包上生效。 |
| **🤝 分工变更（2026-10-16 11:5x，用户定）** | 用户令：**之后我只负责改代码 + 编译 + 推送新版本，用户本人当测试员**。⇒ ① 我不再自己跑「真机口径的完整体验轮」，但**模拟器侧的四态几何矩阵 + 10 项流水线照跑**（实测断言只值 ~2s，砍掉它省 2s 却把 P1 直接送进用户手机，v1.32.17 已经付过一次这个账）；② 推送卡片里的验证清单**从 4 项缩到 2 项**，只写真机独有的：**壁纸到边** 与 **真实可读性**（字号/换行/代码块宽度），外加输入法/锁屏后台这类模拟器测不到的；③ 列宽与 alpha 数字（304/360、0.45/0.92、`html` 全透）我在卡片里**附上实测读数**，用户不必再逐项对照。 |
| **⏱️ 流水线提速实测（就绪判据替掉盲等，2026-10-16 12:1x）** | `dsh-app-verify.ps1` 的 drive 模板里 **5 处盲等全换成轮询**：`adb root` 后 2s → 轮询 `id -u`==0（实测 **WAIT=0**）；`pm clear` 后 2s → 轮询数据目录回来（仅 `-Fresh`）；**启动后 8s → 轮询 App 自己的 ESTABLISHED 套接字**（实测 **CONN=up WAIT=2**）；断言轮询间隔 4s → 1s（`HITS=1` 仍第一轮命中）；截图前 3s → 轮询 `dumpsys window` 的 `mCurrentFocus` 含 MainActivity（**WAIT=0**）。**结果：drive 21s → 7s，整条流水线 58s → 45s**（日志 12:16:50→12:17:35，`SUMMARY: 8/8 passed`）。每处判据都**超时后照旧继续**（是优化不是闸门），所以最坏只多等几秒、不会更糟。 |
| **⚠️ 本轮新踩三条（判据照抄）** | **① 这台 Android 的 `ss` 即使加 `-e` 也不输出 `uid=`，且进程名截断到 15 字符**（`xyz.cpyh.dshpush` → `yz.cpyh.dshpush`）⇒ 按 `uid=` 匹配的判据**永远匹配不上**、白烧满 10s 上限（第一版就是这么错的）。⇒ 认进程要匹配**名字尾部** `cpyh.dshpush` 并要求端口 `:https|:443`（DSH Web 那条是 `:3080`，必须排除，否则「连上了」是假的）。**② `dsh-app-verify.ps1` 的开机轮询只在「完全没有设备」时才跑** ⇒ 设备已 attach 但还在开机（自愈梯刚重启过它）就跳过等待，`adb install` 直接死在「Error: device is still booting」，还把 120s 断言轮询耗光（drive 144s 后 ABORT）。⇒ 已在 `EMU_UP=` 之后补 `BOOT_WAIT` 轮询 `sys.boot_completed`。**③ 我这边 `run_code` 超时被杀会连带关掉子进程的 stdout 管道** ⇒ 远端 drive 会话继续跑、本地 powershell 写管道时崩（日志尾部只有 `Host Application:` 转储、**没有 SUMMARY**），极易误判成「脚本自己失败」。⇒ 长流水线一律 `run_in_background` 起作业再等；另外 PS 5.1 的 `> file` 写的是 **UTF-16LE**（读出来满屏空格），要按 utf16le 解或改读脚本自己的 UTF-8 日志。 |
| **🧾 提速后的耗时基线（替代上一行里的旧数字）** | 流水线不带 `-Deploy` **45s**（build 8s / fetch+push 2s / **drive 7s** / 截图 0s / 四态矩阵 27s）；带 `-Deploy` ≈ **47s**；`release.ps1` 全流程（含开源同步 ~25s）≈ **70s**；改完注入 JS → 装机看到截图 **34s**（`bw-iter.ps1`），装机后只出四态数字 **26s**、单宿主两态 **10s**、单态 **7s**。⇒ 「我改完 → 用户手机收到新版」纯机器时间 **≤50s**，瓶颈已完全转移到我的读码与取证。 |
| **🚀 提速轮（2026-10-16 10:1x，用户问「怎么加快开发」）** | 先把耗时**量出来**再动手：`gradle assembleDebug` **只 3s**、整条发布流水线 **40s** ⇒ 构建不是瓶颈；慢在**固定 sleep**（16s+9s+3.5s）与**测量本身**（4 张 1440x3168 截图 ≈8s）。据此做四件事：**①** 新增 `verify/geom-matrix.mjs`（宿主 x 收起/展开四态几何矩阵，**冷跑 25s**；热跑见下面那条——只算烟雾测）；**②** 新增 `verify/extract-injected-js.mjs`（从 Kotlin 抽注入 JS，**按标记定边界**不写行号：实测 L286-674、239 行、漏收 0、11,776 B、`node --check` rc 0）；**③** 矩阵接入 `dsh-app-verify.ps1` 成为**第 10 项检查**（插在 deploy 之前 ⇒ 几何 FAIL 自动挡发版；实测不带 `-Deploy` **`SUMMARY: 8/8`** 且 `[PASS] geom-matrix verdict=PASS states=4`，带 `-Deploy` 则 10/10）；**④** 修 `bw-iter.ps1` 的 `$Repo`（**E: 迁移后一直写死 F: 而静默失效** ⇒ 改 `$PSScriptRoot\..`），`config.local.ps1` 加 `$Node`（与 `qa-round.ps1`/`gate-shot.ps1` 既有参数名一致）。**同文件还有第二处写死 F:**（截图回传那步 scp 到 `F:\work\work_dsh\bw-shot.png`，该目录早已不存在 ⇒ 前 33s 全跑完、最后一步 FATAL 退出码 3），已一并改成脚本自己的 `$OutDir`；复跑 **34s / rc=0 / GOT SHOT / 截图 1,010,252 B 落地** 才算真修好。教训：**修写死路径必须全文搜盘符（`F:` / `E:`），别只修第一处**；判据是跑到底 + 产物落地，不是看某一步过了。**就绪判据**（轮询 `centerCol` 有宽 + body 有文字）实测 **2.6-4.6s** 就绪，替掉 25s 固定 sleep。流水线代价 **+22s**（40s→58s），换来 P1 再也穿不过去。 |
| **📐 task-12 单人收尾：spec 追平代码三轮（2026-10-16 10:4x）** | 新增 `openspec/changes/app-narrow-sidebar-discovery/`（proposal + MODIFIED `内置浏览器提问卡窄屏防塌陷`）。MODIFIED 补入代码里早已存在但 spec 没写的判据：三级优先认侧栏（类名锚点 → 结构臂 → 指纹臂，把手只做否决）、宽度带 **96 ≤ w ≤ vw+2** 与**高度天花板 1.25vh**（正文子树 4.35vh vs 侧栏链 1.00vh）、饥饿兄弟列 **40px 下限**（80×671 算数、8px 把手不算）、**v1.32.18 两道闸**（内容闸 + 轨道下标按元素序号、越界即撤销不钉）、撤销语义与**自锁副作用**、发现与写入分离 + `__bwSbEl` 每轮发布（⇒ 玻璃化 `isSb`/`skipBg` 在 vm1 上开始排除该元素 = 行为变化）、无类名宿主几何观察器**去抖 250ms**、以及「改动窄屏几何 MUST 过四态矩阵」这条验收。**校验**：vm1 `openspec 1.14.1` → `Change 'app-narrow-sidebar-discovery' is valid`（`--strict`），`--all --strict` **12 passed / 0 failed**。 |
| **⚠️ MODIFIED 的自锁坑（本轮最险一次，判据照抄）** | 主规格里那条 requirement 实际有 **15 条 Scenario**，我按 `read` 的窗口只看到 **9 条**，差点就只带 9 条进 MODIFIED ⇒ **归档时会静默删掉另外 6 条**（桌面宽度下视觉不变 / 重复加载不重复注入 / 真机不被裁剪 / 点浮层外才收起 / 面板底够实 / 收起态仍是半透明玻璃）。⇒ **写 MODIFIED 前 MUST 程序化数全**：读基线那条 requirement 的**整个区段**（从 `### Requirement:` 到下一个 `### Requirement:`），按 `#### Scenario:` 切块，逐条比对**标题 + WHEN/THEN 正文**是否与 delta 完全一致（本轮结果 **15/15 逐字一致、0 问题**，delta 共 23 条 = 基线 15 + 新增 8）。别用「读前 N 行」估条数。 |
| **🧰 另两件收尾（用户 2026-10-16 说「可以」后办的）** | **① skill `dsh-push-app-dev` 已更新**：frontmatter 的期望从 `SUMMARY: 9/9` 改成 **10/10**（第 10 项=四态几何矩阵；不带 `-Deploy` 则 8/8）+ 单人模式声明；新增 **§6 开发提速与验收硬事实**（耗时基线、热跑只能当烟雾测的反向对照、vm1 不能当验证机、加检查的两条坑、`__bwSbEl` 是唯一可靠判据、gradle `< /dev/null`、多 dex 扫描、开源同步验收三条）。历史行里的 `9/9` 是 v1.32.15 的记录，**故意保留**。**② 开源镜像已同步**：`export-public.ps1` → 公开 HEAD **`ac234cb`**、公开 `versionCode=84 / 1.32.18`、**GitHub `origin/master` 与 Gitee `gitee/master` sha 相同**、泄漏复查（IP / 机器名 / token）**0 条**；`-DryRun` 先过闸门（483 个文本文件）。**提交信息用 ASCII 英文**——这条链路会把中文按 GBK 写进公开仓库。 |
| **🧪 反向对照把「免 apk 热跑」打回烟雾测（重要，别再当闸门）** | 设想是：从 Kotlin 抽出注入 JS，在已打开的页面上再求值一遍，**5s** 出结论，省掉打包+装机+冷启动。实测**不成立**：把 v1.32.18 的**两道闸全拆**（=D11 原样，正是把聊天列钉成 56px 的那个版本），热跑仍读 **304/PASS**；而同一天所有热跑数字与冷跑**逐格相同**。根因两条：**①** 已装 apk 的注入段自带 **MutationObserver 在持续纠页**，第二次求值的坏代码被已装的正确代码当场修回；**②** 段内有 `if(window.__bwPanelClose)return;`（`WebActivity.kt:660`）这类**幂等闸门**。**教训：叠加式热注入只能证明「页面还活着」，不能证明「新代码是对是错」** ⇒ 判对错只有**冷跑（重新打包装机）**算数，流水线第 10 项用的就是冷跑。顺带一条副产品：**只拆闸 A 时闸 B 单独就能挡住错钉**（序号越界 ⇒ `bwUndo`）⇒ 两道闸对这个失效模式是冗余的。 |
| **⚠️ 本轮新踩两条（下轮直接照办）** | **① `cmd /c` 在多对引号的命令行上会剥掉最外层引号** ⇒ 看门狗自己加的 `> out 2>&1` 变成了 **node 的参数**、`out_bytes=0`、结论读不到（第一次跑第 10 项就是这么假 FAIL 的）。⇒ 走 `Start-Watched`/`Wait-Watched`（**不能用 `Invoke-Watched`**：它在退出码≠0 时 **Abort 整条流水线**，而矩阵 FAIL 退 1、ENV 退 2，应当记成一条 FAIL 而不是炸掉），并且**命令行不带引号**（三条路径都无空格）+ 驱动加 **`--json-out` 文件**取结论。**② 探针认侧栏必须以 App 自己发布的 `window.__bwSbEl` 为准**，按几何扫 `[class*=_root]` 会挑到别的节点（实测挑到 353 宽、alpha 读成 0，把 PASS 误判成 FAIL）。 |
| **🧊 「能不能直接在 vm1 上用它的 DSH Web 开发」已核实为否** | vm1 **没有 `/dev/kvm`**、`/proc/cpuinfo` **无 vmx/svm**（嵌套虚拟化没开）、SDK 里**没有 emulator 也没有 AVD**、显卡是 **VMware SVGA II**（无 3D）⇒ 只能 TCG 软模拟 + swiftshader，而项目红线是 **swiftshader 作废 CSS360 几何与截图时序**（用户也禁 CPU 渲染）。挪过去只省 3 段 scp ≈ **7s**，代价是丢掉唯一能抓住这类回归的设备口径（笔电模拟器 `-gpu host`→RTX 4060、CSS 360/dpr4、与真机同构）。**vm1 的 DSH Web 的正确用途是第二个测试宿主**（哈希命名空间不同 = 类名锚点腐烂探测器），本轮四态矩阵已经在用它。 |
| **🔴 真机回归 + 修复（v1.32.18，本轮最重要）** | 用户 2026-10-16 09:03 **真机截图报障**：App 里「DSH 网页 · 笔电」正文**一字一行**竖排。根因（CDP 实测 + 同 bundle A/B）：D11 把判据①宽度上限 `0.9vw`(324) 放宽到 `vw+2` ⇒ 笔电宿主上 `BynINW_overlayLayer`（**360=100%vw 的全屏空覆盖层，无任何文字**）通过①被认成侧栏；② 把 `col` 取成它自己；③ 新的 40px 下限让 56px 收起轨道被当成饥饿兄弟 ⇒ `expanded=true`；`bwGeomFix` **按宽度找轨道** ⇒ 把 **`centerCol` 那一轨钉成 56px**（frame 内联 `56px 56px minmax(0,1fr)`，计算 56/56/248）。对照臂（`efde4c2`）`__bwW=null`、页面自己 `56px minmax(0,1fr) minmax(0,0)`、`centerCol 304x671` ✓。**修法两道闸**：闸 A `bwSbContent()`（①候选必须真有侧栏内容，空覆盖层出局）、闸 B 轨道下标按「侧栏是外壳第几个元素子节点」定，越界即 `bwUndo()` 不钉（宁可不修不可错修）。**爆炸半径可证**：vm1 的 0.92 走指纹臂、`bwFind` 在 vm1 本就返回 null ⇒ 收紧 `bwFind` 动不到它。**真机四态验收全绿**（笔电收起 304/0.45、笔电展开 304+280/0.92、VM1 收起 304/0.45、VM1 展开 360/0.92，四态页面透明、`__bwSbEl` 均发布）：`verify/fix-{lap,vm1}-{collapsed,expanded}.png`，详见 `GLASS-OVERLAY.md` §11.14。 |
| **⚠️ QA 漏检责任在 lead（下轮起成为验收硬项）** | v1.32.17 那轮六项笔电回归只测了**卡片底色 + 壁纸红线**，**没在笔电宿主上重测列宽/挤压**（B 段 289px 是在 vm1 测的）⇒ 一个 P1 功能性破坏穿过了 QA 到达用户真机。⇒ **凡动 `bwFind`/`bwGeomFix`，验收必须含「每个宿主 × 收起/展开」的聊天列宽 + 侧栏宽四态矩阵**，不能只测底色。另两条本轮自犯：① 只扫 `classes.dex` 漏扫多 dex ⇒ DEX 标记假阴性（真值在 `classes3.dex`）；② `bash -s < 脚本` 时 gradle 吞 stdin ⇒ 脚本后半段静默不跑（**每条 gradle 必须 `< /dev/null`**，`bw-iter.ps1:123` 早写了）。 |
| **✅ v1.32.17 / 83 已发布（2026-10-16 08:59）** | `dsh-app-verify.ps1 -Deploy` ⇒ **`SUMMARY: 9/9 passed`**，链接 `https://ntfy.cpyh.xyz/dl/dsh-push.apk?v=83`，更新通知 id **`AXpEQTt5PB6G`**，日志 `C:\Temp\dsh-verify\verify-20261016-085915.log`。发版后两项自检（上轮被打断，本轮补完）：线上 `?v=83` **HTTP 200 / 10,996,940 B**（与 RC 构建字节一致）；ntfy 正文中文 DeployNote **原文到达、U+FFFD=0、无 mojibake**、prio 4、动作链接 `?v=83` ⇒ **发布链路无缺陷，坏的只是内容**。 |
| **🧭 团队已解散 ⇒ 单人模式（2026-10-16 09:03 起）** | 用户令：**之后不用团队成员**，lead 负责改代码 + 发布，**用户本人当测试员验证**。⇒ 不再 `spawn_teammate`/`subagent` 分工，不再由队友跑 QA 轮；lead 自己在模拟器上做「同 bundle A/B + 四态矩阵 + DEX 字面量」自证，然后 `-Deploy` 推真机给用户验。task-12（openspec MODIFIED delta）随之**搁置**（`openspec archive` 本就约定延到发版成功后）。 |
| **本轮主题（D10 → D11）** | **vm1 展开态侧栏底色 0.45 → 0.92**（用户「继续吧」后 lead 自排的收尾项）。**D10（`3385166`）真机 3/4 FAIL**：`bwFind()` 宽度带 `[96, 0.9vw]`（vw=360 ⇒ 上限 324）在这台宿主上**零候选**——全页 `left≤2 且 h≥0.6vh` 只有正文子树 **353×2922（4.35×vh）** 与侧栏链六个 **360×671（1.00×vh）**。且**不止①坏**：②被 `display:contents` 的 0×0 子包装卡死、③侧栏列与正文列同为 360 凑不出饥饿 ⇒ **只放宽宽度上限不够**（lead 原提议就不够，是 developer 证出来的）。 |
| **✅ D11 已达成（`23a3169`，真机）** | 三级优先发现：**类名锚点 → 结构臂 → 指纹臂**（认我们自己注入的 `0.45 + blur` 内联指纹，零类名）；判据①加**高度天花板 `h ≤ vh×1.25`**；「饥饿兄弟列」加 **40px 下限**（真机被挤正文列 80px 过、8px 把手不过）；**把手只做否决**，判不准就停在 0.45（漏修不错修）。真机：展开 8/8 `__bwSbEl=hHd-Xa_root 360x671` + 内联 `rgba(249,250,251,0.92)` + `bgPrio=important`；收起 8/8 `0.45`、一次收起只翻 1 次、稳态写入 0/0/0。报告 `verify/QA-ROUND-v1.32.17-D10.md`（19,253 B，证据提交 `95051eb`，91 文件）。**lead 独立复核**：自己解析 `qa-d11-d10.json` 逐条证实 + 亲眼看截图（侧栏已近不透明、立绘只在底边淡透）。 |
| **🔴 本轮最重要的一条机制（自锁）** | 旧包里那个 **280px 宽的侧栏是旧几何段自己钉 `width:280px` 的内联残留**；新包不再钉 ⇒ 侧栏回到页面自己的**满屏宽覆盖层（360 = 100%vw）** ⇒ **「按宽度认侧栏」会随我们自己的写入而腐烂**。这正是 D10 合成套件 18 场景全绿、真机 3/4 FAIL 的原因：**合成场景的形状是从上一轮构建的真机读数取的，而那 280px 正是上一轮自己钉出来的**。⇒ 任何仍以宽度为主的判据都要按这条风险复查；合成只能证明「没改坏别的」，**不能**证明「真机生效」。 |
| **⚠️ 两条口径更新（下轮任务书必须带上）** | ① **「收起后 `__bwSbEl` 应为 null」作废**——指纹臂两态都认得住同一节点（收起后缩成 56 宽轨道仍非 null），验收改成「**两态 alpha 正确 + 一次收起只翻 1 次**」；副作用：`__bwSbEl` 现在也由指纹臂发布 ⇒ 玻璃注入的 `isSb`/`skipBg` 在 vm1 上**开始排除该元素**。② **结构臂仍未拿下这个形态**：`__bwW`/`__bwRailW` 在新臂上仍 null，**0.92 完全由指纹臂供** ⇒「修挤压」与「调底色」在这个形态上是**两条互不相干的路径**；要在该形态再动轨道得先补 `bwFind` 的③（外壳 `pI_x6G_frame` 的直接子列只有 `sidebarCol` 一个，`handle` 已被新的 `width>=40` 下限挡掉）。已登记在 `GLASS-OVERLAY.md` §11.12。 |
| **✅ §6.4 显示缺陷已断根（`bd12a59`，纪律 25）** | 状态卡片曾写「已连接（**v1.32.15**）」而设备是 82/1.32.16 —— 根因 `PushService.kt:41 const val APP_VER` 是**编译期常量**，发版只改 `build.gradle.kts` ⇒ **v1.32.16 也是带着错版本号发出去的**（非本轮引入）。修法：删常量 → `appVer(ctx)` 运行时读 `PackageInfo.versionName`，取不到兜底 `"?"` 且**兜底不进缓存**、成功值 `@Volatile` 缓存一次。**纪律 25：版本号唯一真值 = `app/build.gradle.kts` 的 `versionName`，显示处必须运行时派生、禁止写死。** |
| **✅ 发布工具修复（`c2a5711`，lead）** | 做「版本号三处同步」的是 **`verify/release.ps1`**（`APP_VER` 引用 **10 处**），**不是 `dsh-app-verify.ps1`**（后者从不引用 `APP_VER`，只从 `build.gradle.kts` 读 versionCode/Name，L408/L418 ⇒ `-Deploy` 不会被卡）。常量删掉后 `$curAppVer` 变空串：替换匹配不到（**不会写坏文件**）但**校验与报告长期误报** `APP_VER=` 空值 ⇒ 已改成两处并验收：**PS 5.1 解析 0 错、0 非 ASCII、`-DryRun` exit 0**。活文档同步：仓库根 `AGENTS.md`、`README.md`、`verify/README.md`、`GLASS-OVERLAY.md`（含把上面那个文件名错误纠正）。历史 openspec 提案/旧 ANALYSIS 是存档，不回改。 |
| **🔧 当前阶段（历史：RC 已成型，task-15 在跑）** | HEAD **`77389ea`**（gitee `origin/master` 已对齐）= `95051eb` QA 证据 → `bd12a59` §6.4 修复 → `c2a5711` 发布工具 → **`77389ea` bump `versionCode = 83` / `versionName = 「1.32.17」`**。设备现装 **D11 臂 `3104fcaa…5303`（82/1.32.16）**。**待办**：task-15（tester）RC 四项轻验 —— ① 卡片显示 **v1.32.17** ② 推送链路⑥不回归（动了 `PushService.kt`）③ 首屏渲染 ④ D11 复跑（**已删「收起后 null」判据**）；报告 `verify/QA-ROUND-v1.32.17-RC.md`。**判定口径：一条不过就是「不可发版」，不许写「基本达成」。** 通过后由 **lead 唯一执行** `dsh-app-verify.ps1 -Deploy`（期望 `SUMMARY: 9/9`）→ 线上 `?v=83` → `export-public.ps1`。task-12（openspec MODIFIED delta）已解锁待派 developer。 |
| **⚠️ perf 跨时段不可比（已登记）** | 今天同一小时内三臂 jank 挤在 **70~76%**（对照臂 72.53% / D10 臂 70.13~70.61% / D11 臂 76.14%），而上轮 v1.32.16 是 **44.90%** ⇒ **环境变了不是代码变了**；三臂都出现同一个 **4950ms** gpu p95/p99 离群值（**连对照臂也是** = 模拟器 GPU 计时通道固定 stall）；页内 rAF 三臂完全同级（687/686/691 帧，med/p90/p95 全 17ms）⇒ **无代码级回归**。另待观察：D11 臂 rAF 有一个 **1117ms 长帧**落在展开+apply 那一瞬（单次采样分不清是首扫还是近不透明引起的整屏重绘）。**只有同臂同时段对照算数。** |
| **版本基线（2026-10-17 16:1x 更新）** | **线上 = v1.32.36 / versionCode 102**（`?v=102` = **11,000,052 B**，更新通知 id **PNh6WDwVMPxL**（补发那次；首次发版因 `geom-matrix` 超时把上传+推送一起跳过了，见上面事故行）；「回到上次的现场」两处：**桌面图标** + **常驻「监听中」通知**，消息事件通知仍进主页；**用户真机验收通过**）；上一版 v1.32.35 / 101（id `UmrvTLiW6W1T`，只有桌面图标回现场）；v1.32.34 / 100（id `puwzFwS9736n`，主页操作收纳 + 状态卡片右侧竖排胶囊 + 顶栏「设置」五项）；v1.32.33 / 99（`a37Px9XwuUdO`，竖排半成品：minWidth 未硬定）；v1.32.32 / 98（`b1DyhP6xECT3`）；v1.32.31 / 97（`PBKhuU2wQFbu`）；v1.32.30 / 96（`X8Qs6aNxmCx6`）。模拟器现装 **102**、`diagHud=false`、三个 animation scale 已复原为 1。**openspec in-flight = 0**；各规格**实测**计数（2026-10-17 现取，别再手抄）：`companion-app` **REQ 36 / SCN 192**、`dsh-host-plugin` **REQ 14 / SCN 58**（本行此前写着 13/52，是陈值）、`answer-relay` 8/18、`dsh-question-notify` 7/14、`dsh-turn-notify` 4/6、`dsh-host-integration` 3/9、`push-relay-server` 3/8。公开仓三远端**同一 sha**（sha 随每次文档提交后移，不写死 —— 现值用 `git -C ../dsh-push-public ls-remote` 现取）。 |
| **🔌 host-plugin 版本线与「根治 pnpm 打回旧版」（2026-10-17 13:5x）** | **笔电生产与 VM1 都是 0.2.3**。此前 profile 的 `package.json` 钉的是旧 tgz（笔电 `…-0.2.1.tgz`、VM1 更脆指 `/tmp/…0.2.1-new.tgz`——**重启就没**），而我部署是直接覆盖 node_modules ⇒ 谁跑一次 `pnpm install` 就把插件打回旧版。**已根治**：本地 `npm pack` 出 `dsh-push-host-0.2.3.tgz`（52,399 B），笔电 profile 指 `file:E:/work/work_dsh/dsh-push/host-plugin/dsh-push-host-0.2.3.tgz`，VM1 把 tgz 挪到持久目录 `~/dsh-pkgs/` 并指它；两边 `pnpm-lock.yaml` 的 specifier（各 5 处）、`integrity`、快照 `version:` 字段一并改到位，备份 `*.bak-023fix`。**integrity 可手写的依据**：pnpm 对 `file:` 依赖记的是 **tgz 字节的 sha512-base64**（我用 0.2.1 的 tgz 反算，与 lock 里记的值逐字符相同 ⇒ 直接写 0.2.3 的值 `sha512-zsLzs…`）。**注意 tgz 不进 git**（`.gitignore` 忽略 `host-plugin/*.tgz`），所以 `file:` 指向的是本地构建产物：换机器要先 `npm pack`。VM1 上没有 `pnpm`（profile 是 DSH 自带的 pnpm 装的），改 lock 只能手写 |。往 VM1 部署的方式是**直接覆盖** `~/.dsh/profiles/web/node_modules/dsh-push-host/lib/{index.js,client.js}` + `package.json`（正式安装才是 tgz + pnpm；profile 的 `package.json` 仍写着 `file:/tmp/dsh-push-host-0.2.1-new.tgz`，下次 pnpm install 会覆盖回去，届时要用 0.2.2 的 tgz）。改完服务端半**必须重启 DSH** 才生效；VM1 用 `bash ~/work/cp_learn_vmware/deepseek-harness/dsh-net.sh restart`（**这台没有 `dsh-net.sh` 在 maxdepth 3**，路径在 `work/cp_learn_vmware/deepseek-harness/` 下）。笔电上重启要用一次性计划任务（`dsh-self-restart` skill：agent 的 shell 就在 `taskkill /T` 要砍的那棵树上） |
| 本轮主题 | **窄屏侧栏挤压 + 隐藏空壳底色（v1.32.15 → v1.32.16）**：用户「继续吧」⇒ 做 **D2**（v1.32.5 那段窄屏补丁按**类名前缀**认元素 ⇒ 换宿主哈希命名后**整段空转**，展开侧栏留在流内吃掉 280px、代码块被压到 **9px**）+ **D3**（零 tab 时隐藏的 `_emptyTabHost_` 被我们写成不透明白） |
| **当前阶段** | ✅ **已发布上线（2026-10-16 03:16）**：task-8 ✅（developer 实现 `efde4c2`：D2 改按**盒模型/几何**四条判据、零类名；D3 跳过 `visibility:hidden`）→ lead 独立复核合成套件（`C:\Users\<user>\Desktop\test\glass-suite-result4.txt` / `glass-d2-probe.txt`：16 个场景只有 S13/S13c/S14 变好，**S1-S12 与 S13b 逐字节不变**）→ task-9 ✅（tester 四轮 QA，判定 **`efde4c2` 可发版**）→ **lead 发布 `05d5c64`（82 / 1.32.16）→ `SUMMARY: 9/9 passed`** → 线上 `https://ntfy.cpyh.xyz/dl/dsh-push.apk?v=82`，更新通知 ntfy id `DUBc9wz16KNZ`。**⏭ 剩：等用户真机回执**；**task-10（D10）已 ready** |
| **v1.32.16 QA 轮结论（task-9）** | ✅ **PASS**（`verify/QA-ROUND-v1.32.16.md`，21,290 B / 155 行）：**D2 真机同 bundle A/B** —— 同一 vm1 前端 bundle、同一会话行、只差 apk：基线臂 `597ff267` 卡片 **9px**（7 个全 9px，`codeblocks` 段 L376）/ 内层 PRE **44px**（`d2.blocks` 段 L526），新臂 `f8b063f0` 两段**全部 289px**；frame 内联 `grid-template-columns: 280px minmax(0px, 1fr) minmax(0px, 0px)` **从有到无**。**D3 两项 PASS**（零 tab 时 `_emptyTabHost_` 的 `inline` 与 `prio` 都是空串 ⇒ 白来自原生；开真 tab 后 `_tabHost_…_pane_…` 仍 `rgb(255,255,255)`）。**六项回归全绿**。**观察器开销 A/B**：janky 46.39%→44.90%、p90 77→69ms、p95 200→150ms、页内 rAF >20ms 帧 10→0 ⇒ **差异在噪声内、方向还偏优**；稳态写入 0 ⇒ 无自激 |
| **✅ D10 残留 → 已由 D11 解决（下面保留 D10 当时的根因作历史）** | vm1 **展开态**侧栏底色停在 `rgba(249,250,251,0.45) !important`，拿不到笔电那侧的 **0.92** ⇒ 窄屏展开时侧栏文字压在壁纸上、两台宿主观感不一致。根因：`bwPanelBg` 只认 `__bwSbEl`（几何段末态已撤销 ⇒ null）+ 类名锚点 `_2H3hWW_root`（vm1 不命中）。修法：把「**找侧栏元素**」与「**修挤压**」**解耦**，让 `bwPanelBg` 自己按几何认侧栏，不依赖 `__bwSbEl` 与任何类名 |
| **🔴 环境事故（对以后所有 QA 轮都值钱）** | 本轮 guest `system_server` 崩过一次：`Can't find service: package`、guest `load average 53`、`device offline`，**qemu 进程本身换了**（28264→33284 整机重启），**非 tester 操作**。可疑原因：模拟器是 **`-gpu host`**，与本地 **Strata 125B 引擎抢同一块 GPU**，引擎满载时 guest 图形链路（composer / allocator HAL 已 92% CPU 空转）被拖慢、可能触发 watchdog ⇒ **以后 QA 轮要么先停引擎、要么当已知抖动；装机前先跑 GPU 闸门 + `pm path` 探活** |
| **全方位体验轮（2026-10-15 10:1x–10:5x）** | ✅ **已完成**（task-1 ✅，commit `ac1ba31`）：57 条用例覆盖 ~40 条；结论 **FAIL（A14 P1 持续 = v1.32.7 FINDING-1 延续，非本轮回归）**；A14/A15/P04 CSS360 基线已重打；新探针 `qa-ux-suite.mjs`/`qa-ux-suite2.mjs`；真实提问类 C02/A05/A18 报 lead 未跑。**tester 收尾时引擎失败（`failed before it finished`）但报告+提交+用例更新全部落盘**；lead 复核发现**设备 airplane 未复位**（报告声明与实况不符）⇒ 已补复位。详见 §3.20.25 |
| **发布证据（本轮）** | `verify\dsh-app-verify.ps1 -Deploy -DeployNote "v1.32.14 …"` → **`SUMMARY: 9/9 passed`**；`LOG: C:\Temp\dsh-verify\verify-20261015-031646.log`；线上 `https://ntfy.cpyh.xyz/dl/dsh-push.apk?v=80` → **http=200 size=10,993,088**、**sha256 = `2850A0D3…`（= 冻结值）**；更新通知 `id: qgCcmpuMrvKX` |
| **v1.32.14 修复（`083de4f`）** | `isAnchor` 追加 **`cn.indexOf('Dc7zOa_root')>=0`** —— 该闸门**同时**封住「取原生色相回写」与 `isCB` 两条路径。**版本三处 → `1.32.14` / code `80`**；openspec 增补场景 + 检查器 **exit 0**（delta 共 **18** 场景）|
| **🔴 FINDING-1 根因（**属本轮引入，已确认**）** | `isCB` 是**运行时判据**（`innerBig` = 后代中 `>50%×50%` 视口的元素数）—— **首屏 / 局部重渲染 / 流式生成中后代尚未撑开 ⇒ `innerBig` 可能临时 ≤2** ⇒ 命中 `Dc7zOa_root`（**原生 `rgb(255,255,255)` 兜底白**）⇒ 按 `pm` 写出不透明白 ⇒ **聊天根在 84%×100% 面积上变不透明白 ≈2s** ⇒ **壁纸被盖**（tester 截图实锤 `qa-C14-dcroot-nativewhite-1.png`，341,694 B），随后 `MutationObserver` 自愈。**tester §7.3 判读成立；lead 先前"与 `isCB` 无关"的推断被推翻**（那条 `panel-open innerBig=41` **只覆盖稳定态**）|
| **v1.32.14 冻结 build** | **`2850a0d3d345c7619db9394993232147380e092356cf979c11159c5ff96f5b9d`**（`10,993,088 B`）—— **四方对齐**（vm1 产物 == 台式机回传 == 笔电 `G:\Android\dsh-push.apk` == 设备 `pm path` base.apk）＋ **DEX 校验**（`Dc7zOa_root`=1 / `isAnchor`=1 / `innerBig`=1 / `isCB`=1 / `BynINW_`=2 / veil=1）；`versionName=1.32.14` / `versionCode=80`；`install -r` = **Success** |
| **v1.32.13 已确认的成果（不得回退）** | **大代码块 `331x524` = `1.0`（5/5 恒定）**、保留原生 `rgb(249,250,251)`；**9 个矮块 `9/9 = 0.45`**（设计内）；**五红线全绿**（四通道 `rgba(0,0,0,0)`、`_tabHost` `1.0`、真菜单 `0.96`、**veil `0.45` 实测**、侧栏 `0.92/0.45`、`RlGAzG_card` `0.45`）；**用户原始投诉（代码透底）已消除** |
| **task-15 复验要点** | ① **★ FINDING-1 复测**（`qa-dcroot-transient.mjs` ≥3 轮）⇒ **白色窗口是否消失**（**唯一判据**）；② **`wouldChange` 复跑 ⇒ 期望仍 = 1**；③ 大块仍 1.0 / 矮块仍 0.45 / `_tabHost` 1.0 / 五红线；④ 整页截图确认壁纸透出；⑤ 哈希夹逼 + ≥5 次采样 |
| **✋ 发布条件** | ✅ **已满足并已发布**（task-15 第 ① 条通过：白窗 3 轮零命中 + 阳性对照）|
| **task-15 QA 结论** | ✅ **PASS**（[QA-ROUND-v1.32.14.md](F:\work\work_dsh\dsh-push\verify\QA-ROUND-v1.32.14.md)，15,374 B）：**FINDING-1 已修**（`caught=0/0/0`，改前 **2 次/轮**作阳性对照）；**无 P0/P1/P2**；五红线全绿；哈希夹逼 8 次同值 |
| **⚠️ 我（lead）的一处期望值写错（已被 tester 如实更正）** | task-15 里我写"`wouldChange` 期望仍 = **1**"；**实测 = 2**（面板打开态）——多出的 1 个是 **v1.32.13 已批准的大代码块修复**，**不是新增误伤** ⇒ **"面板那一条"仍是 1**；**结论不变**，但**我的期望值错了**，已在下文更正 |
| **本轮实现 commit** | `8f24fcb`（v1.32.13：`innerBig` 判据 + 放行幂等闸门）、**`083de4f`（v1.32.14：布局容器显式排除）** |
| **本轮新对抗（已沉淀）** | **`QA-A31`** 多代码块同屏 + 阈值两侧分流；**`QA-A32`** 注入 vs 重渲染竞态（**抓到 FINDING-1**）|
| **本轮 5 条可复用纪律（已进 README/TESTER/skill）** | ① 语义特征 ≠ 结构特征（用 `innerBig`，禁用"含 `pre`/`code`"）；② 判据失败方向选**安全侧**（宁可漏修、不可误修）；③ 测注入后样式**必须锁定 settle 之后**（判据 = `inline` 已写入）；④ **"settle" ≠ "读到正确值"**（连续采样）；⑤ **「稳定态测量」≠「动态态安全」**（阈值余量不构成保护）|
| **⚠️ 本轮环境（三次宿主重启 + 模型变更 + developer 引擎失败）** | 会话模型 = **`qwen3.8-flash-next-abl-iq3_s`**（本地引擎）⇒ **异常先怀疑引擎**（`/health` 骗人，§5.4.1）；**宿主重启 3 次**；**developer 子会话连续失败 3 次** ⇒ **task-14 由 lead 直接接手落地** |
| **openspec 归档顺序风险（登记）** | 三个 change 均未 archive：`app-overlay-opacity`(11) / `app-doc-panel-opacity`(14) / `app-content-block-opacity`(**18**)。`archive` 用 delta 覆盖主 spec ⇒ **必须由旧到新**，否则静默挤掉先归档者场景 |
| **上一轮（✅ 已发布且用户回执「验证通过」）** | **v1.32.12 文档预览面板**：发布 `SUMMARY: 9/9`、线上 `?v=78` http=200/10,992,932 B；用户回执**「已经安装最新版，验证通过」**。根因＝`_tabHost` 落进大容器 `transparent` 分支 ⇒ `alpha=0`；修法＝`isPanel` 结构判据 + 三道护栏 ⇒ **`1.0`**。详见 §3.19 |
| **上上轮（✅ 已发布且用户回执「验证通过」）** | **v1.32.11 slash 菜单浮层**：发布 `SUMMARY: 9/9`、线上 `?v=77`；根因＝**分支顺序反了** ＋ **`apply()` 竞态导致间歇**（n=2 跑出 0/0.92）；修法＝浮层判定提前＋互斥＋`role` 豁免几何判定、alpha **0.96**。详见 §3.18 |
| **⚠️ 派活前必做** | 按 §5.6 的"引擎探活"确认本地引擎能真服务（曾踩过：`/health` 200 骗人，引擎挂死 1 小时+，队友反复"崩"） |
| 团队（本轮建立） | lead + **developer**（`android-app|host-plugin|openspec`）+ **tester**（`verify/**`）；**模型均 = spawn 时 Lead 的模型 `Deepseek-V4.1-Flash`，之后无法更改**（见 §3.10 与 `TEAM-READY` §2） |
| 笔电现网（**2026-10-15 变更，看这行**） | `G:\Android\emu-selfheal.ps1` = **加固版 sha256 `26F2CFE123F140F0ADA463E41187C58A9C55EF5FD670317D28BA7916F34184EE`**（源在 `verify/laptop-emu-selfheal.hardened.ps1`，**已同步**）；新增 **F7 闪窗防护**。**两个备份可回滚，均不需重启 DSH**：`emu-selfheal.ps1.bak-hidden-20261015-155150`＝加 F7 前的上一版（`21C1856B…`，**要退闪窗修复就用它**）；`emu-selfheal.ps1.bak-f13`（`BE99A7F9…`）＝更旧的 F1–F3 之前版。选择器 `emu-ladder.gpu=host` |
| **🔴 计划任务闪窗（2026-10-15，已完成并验收）** | 用户报"桌面偶发 cmd 窗口闪一下就没了"⇒ **不是模拟器本体**，是 `\emu-selfheal`（Interactive/session 1、每 5 分钟、`Write-Host` 上屏）＋ `\emu-ladder-rung`。**核心硬事实：`Settings.Hidden=$true` 不给进程窗口设 `SW_HIDE`，无效**（实测由进程内 `IsWindowVisible` 与窗口级 `EnumWindows` 双证）。**修法＝动作改走 `wscript.exe //B "G:\Android\hidden-run.vbs" "<目标>.cmd"`（SW_HIDE）＋保留 Hidden=True＋保留 Interactive**。**两个任务的 `LastResult` 现在都是 0x41301=Running（正常，不是错）**。详情见 [CONSOLE-WINDOW-FIX-2026-10-15.md](E:\work\work_dsh\dsh-push\verify\CONSOLE-WINDOW-FIX-2026-10-15.md) |
| 生产环境（**宿主 = 笔电**，2026-10-15） | 笔电 DSH（profile `web`）：插件 **0.2.1** + `searchProvider: tavily` + `web.log` 最新 `[dsh-push-host] relay ready host=laptop topic=dsh claimForeground=on`（实测 `--dump-config` 1591 行含 `push-host` patch）。token **每次重启必换**，从 `~/.dsh/web.log` 最后一条现取。**台式机 <win-host-b> 已退出 DSH**（`DshNetWeb` Disabled、3080/3081 实测 `TcpTestSucceeded=False`）⇒ 旧「桌面 web」口径**作废**，`verify/config.local.ps1` 的 `$DshWebUrl` 已改指 `<tailnet-laptop>:3080` |
| vm1 环境 | `dsh-net.sh` **运行中**（3080→3081，三地址自检全可用）；`~/.local/bin/node` v22.22.3；**构建工具链齐全**：JDK `17.0.20.1`、Gradle `8.7`（**不在 PATH**）、SDK `/home/user/android-sdk`（见 §3.12/§3.13） |
| 笔电环境 | SSH 通；宿主 GPU **RTX 4060 Laptop / 驱动 616.92**；模拟器 **真 GPU** `1440x3168@640`（`emu-gpu-verdict.ps1` exit 0） |
| 版本基线 | App **v1.32.12 / versionCode 78**（三处一致）；host-plugin **0.2.1**（上一版为 v1.32.11/77） |
| **QA 未完成** | 照旧：task-10 的 **P02–P06 未跑**（P07+P01 已完成，`verify/QA-ROUND-plugin-0.2.0.md`）；另有 tester 早期列出的 **U-1…U-8**（见 `STATUS-READY` / `TEAM-READY` §6）；**A29 多浮层共存**（已做成探针常驻断言）|
| 本轮遗留（新） | **H-1**（QA 起页需 `adbd root`，已修）；**F4/F5/F6 未做**；真 GPU **冷启**基线未重打；`openspec --all --strict` 仍 5 项 WARNING |
| 0.2.0 处置 | **作废、禁止进生产**（详见 §3.5） |
| 0.2.1 产物 | sha256 `59B0A9D9EB7B20148C6AAFB1FEA7F09C5E0FE2742ECF016D4D684F320B456D31`（46,652 B），与 `HEAD` 四文件**逐字节 MATCH**（§3.7）。**首包 `59B0B97C…` 已作废** |
| 回滚路径 | host-plugin：`verify/prod-rollout-plugin.ps1 -Rollback` → `-DispatchRestart` → `-Check`（备份 `*.prodroll-20261014-181419`）；模拟器自愈：`Copy-Item G:\Android\emu-selfheal.ps1.bak-f13 G:\Android\emu-selfheal.ps1 -Force` |
| 新增/更新 skill | **`dsh-team-model-control`**（换队友/子智能体模型）；**`dsh-push-app-dev`** 本轮大改：GPU 判据重写、`emu-gpu-verdict.ps1` 一条命令判据、F1–F3 加固版、**新增 6 条硬事实**（推真机陷阱/QA 起页需 root/vm1 构建易错点/openspec 用法/长脚本下发禁令/.NET 死锁/证据纪律） |
| **本轮环境核查改了什么（2026-10-15 16:5x）** | ① `verify/config.local.ps1` 的 `$DshWebUrl` 由**死链** `<tailnet-windows>:3080` 改指笔电 `<tailnet-laptop>:3080`（token 现取、重启必换）；② skill `dsh-push-app-dev` 的「桌面 web token」行改写为「**DSH Web（宿主=笔电）**」并写入台式机退出 DSH 的判据；③ 补两处环境缺件：笔电**对自己 ssh 的 `known_hosts` 条目**（缺了会让 `verify/emu-gpu-verdict.ps1` 及一切「ssh 自己=模拟器」的 QA 脚本 **BLOCKED exit 4**，修法＝带一次 `-o StrictHostKeyChecking=accept-new`）与 `host-plugin/node_modules/@deepseek-ai/**cosmokit@1.8.5**`（缺了自测 `ERR_MODULE_NOT_FOUND`；根因＝笔电这份 `schemastery` 是把台式机 **junction 目标拷成实体目录**带过来的、兄弟包没跟过来；补完自测 **101/101 exit 0**）；④ 设备侧 **`adb root` 已恢复**（16:04 那次 `-Kill` 冷启把 adbd 打回 `shell`，正是 H-1 那条自动因果链）。**selftest / dsh CLI 的 node 路径在笔电是 `E:\programs\dsh\...`（不是 skill 旧记的 `D:\programs\dsh\...`）**：node = `E:\programs\dsh\resources\runtime\primary-runtime\dependencies\node\bin\node.exe`（v24.21.0），`dsh.cmd` = `E:\programs\dsh\resources\runtime\cli\bin\dsh.cmd`（不在 PATH）。**未做**：v1.32.15 的 ②QA 轮仍未开 |
| **🔴 团队执行模式（2026-10-15 用户拍板，下轮起生效）** | **本地模型开发 ⇒ 同一时刻只允许一个成员在生成**：Lead / developer / tester / 子智能体共用**同一个串行 FIFO 引擎**（取证 [DIAG-member-revive-2026-10-15.md](E:\work\work_dsh\dsh-push\verify\DIAG-member-revive-2026-10-15.md) §7）。任务链 ①→②→③→④ 逐段串行、`blocked_by` 钉依赖、`send_message` 一次只唤醒一个、Lead 派完活即结束回合、`subagent` 一次只发一个；判据 = `list_agents` 里 `running` 成员同一时刻 ≤1。**旧「并行纪律」（developer 动手同时 tester 写用例）已作废**；已同步改写 skill `dsh-push-app-dev` §1/§2 与 [TEAM-START.md](E:\work\work_dsh\dsh-push\verify\TEAM-START.md) §1/§2/§3 || **🔴 本轮（2026-10-15 18:00–22:05）玻璃注入重构 + D1 三轮定点（尚未发布）** | 用户报「连 workVM/vm1 时背景一会儿透明能看见立绘、一会儿不透明，连笔电正常」⇒ 实测**三宿主服务的 bundle 逐字节相同**（同名同哈希 1,476,240 B）⇒ 与构建差异无关；真因 = **App 注入的类名锚点腐烂**（`isAnchor` 只认 `BynINW_`/`_2H3hWW_root`/`Dc7zOa_root`，现行命名是 `_<局部名>_<哈希5>_<行号>`）⇒ 布局容器落进运行时测量分支（`innerBig` 渲染中途失真）⇒ 写白 → 自愈抹回 → 反复翻面；慢宿主撞窗口概率高，笔电 loopback 几乎不撞。**串行四轮**：`674363c`（结构判据 `isLayout` + **单向写** + `isCB` 两轮迟滞）→ `db385d5`（补 `isCode` 内容叶子；自找两缺陷：`isCB`/`pm` **三方环形依赖死锁**、`apply()` **O(N²) 自激** 41 候选 heap OOM≈ANR）→ `4a039ab`（`isCode` 免迟滞 + `__qaCb` 插桩）→ **`5016373`（真根因定案：`isCode` 按渲染盒树判 + 拆 `isLayout` 自锁）**。QA 三轮报告 `verify/QA-ROUND-v1.32.15.md` / `-D1.md` / `-D1b.md`（证据 `qa-v132-15-*` / `qa-d1-*` / `qa-d1b-*`，证据入库 commit `18d5769`，APK 不入库）：最终**两宿主全绿**——卡片 `rgb(249,250,251)`、8×700ms **0 翻转**、六项回归全过、v1.32.6 壁纸红线未放回。**✅ 已发布（22:36）**：`-Deploy` → **`SUMMARY: 9/9`**，线上 `?v=81`（http=200 / 10,993,764 B），用户回执「已安装最新版，验证通过」（日志 `verify/deploy-1.32.15.log`）。开源同步**两仓都到位**（gitee 与 GitHub 均在 `0cf3d19`；23:4x 给 GitHub 账号 `thiscp` 加上笔电那把 `id_ed25519` 后补推成功，未登录访问仓库页 200 ⇒ 确证公开可见；复扫干净，但 scrub map 不含机器名 `<win-host-a>`/`CPHOME`），公开镜像也已从台式机迁建到笔电 `E:\work\work_dsh\dsh-push-public`。遗留 **D2**（v1.32.16 议题：窄屏补丁整体腐烂——vm1 展开侧栏把代码块压到 **9px 宽**、侧栏 0.45 vs 笔电 0.92）、**D3**（无 tab 时 hidden `_emptyTabHost_` 被写不透白）、D6/D8（QA 探针自身）。 |

## 2. 本轮交接产物

| 产物 | 位置 | 内容（下轮必须知道的） |
|---|---|---|
| **根因档案（本轮核心，v1.32.11）** | [ANALYSIS-v1.32.11-overlay-opacity.md](F:\work\work_dsh\dsh-push\verify\ANALYSIS-v1.32.11-overlay-opacity.md) | **§2.0 机制更正**（我初判"被压到 0.45"被实测推翻：真实菜单是 `rgba(0,0,0,0)`、**压根没被注入**）｜决策树两条闸门各自后果｜**§3 `#dsh-theme-veil` 雷区推演**（靠 `z-index≥10` + 面积≤90% 两道门槛才没炸）｜§4 历史护栏（v1.32.6 / v1.32.5）｜§5 目标表（改前值按实测定值）｜**§7 发布前检查单**｜§6 改前证据与局限 |
| **玻璃化浮层手册（App 侧）** | [android-app/GLASS-OVERLAY.md](F:\work\work_dsh\dsh-push\android-app\GLASS-OVERLAY.md) | developer 写：**真实菜单 DOM 表**（`Z9Jnlq_viewport[role=listbox]` / `_surface_ri079_1.Z9Jnlq_menu`）、踩空机制、`isOv` 判定依据、**CDP 输入坑**（`insertText` 插 0 字符 → 用 `adb shell input text`）、验证法。**下轮改这段注入前先读 §1.5/§5** |
| **openspec 变更** | [openspec/changes/app-overlay-opacity/](F:\work\work_dsh\dsh-push\openspec\changes\app-overlay-opacity\proposal.md) | proposal + `companion-app` delta：MODIFIED「浏览器网页全界面玻璃化」**3 场景逐字保留** + 新增 4；ADDED 1 需求 3 场景。检查器 `tools\openspec-modify-check.mjs app-overlay-opacity` → `0 problem(s)` exit 0 |
| **QA 用例与探针（本轮）** | [verify/testcases/](F:\work\work_dsh\dsh-push\verify\testcases) + [qa-overlay-probe.mjs](F:\work\work_dsh\dsh-push\verify\qa-overlay-probe.mjs) | 6 条新用例（**45→51**）：`QA-P11` 主验收 alpha≥0.92｜`QA-P12` 壁纸通道+veil 仍 0.45｜`QA-P13` 侧栏 0.92｜`QA-C11` 菜单交互｜`QA-C12` 点外收起｜**`QA-A29` 对抗扫荡**（过度提亮/反向漏亮双方向）。探针内建 H-1 纪律（root 先于 forward、非 root 报 BLOCKED） |
| **QA 改动验证轮报告** | `verify/QA-ROUND-v1.32.11.md` | tester 出：用例 id → 断言 → 实际 → 证据路径；**BLOCKED/未覆盖显式列出**（**本轮结束时按实际状态填写**）|
| 实现 | [WebActivity.kt](F:\work\work_dsh\dsh-push\android-app\app\src\main\java\xyz\cpyh\dshpush\WebActivity.kt) | 玻璃化注入新增 `isOv` 浮层判定（role / 几何+z-index+子项数）+ **幂等闸门改为只约束非浮层** + 浮层回退纱色（与 veil 同判据）。**大容器 `transparent` 分支与 `skipBg`/`bwPanelBg` 未动** |
| **团队就绪记录** | [TEAM-READY-2026-10-14.md](F:\work\work_dsh\dsh-push\verify\TEAM-READY-2026-10-14.md) | 三角色构成 + **「队友模型不能改」的完整结论**（§2）+ 任务链与串行纪律（§3）+ developer task-1/task-3 结论（§4/§4.7）+ tester task-2 结论（§4.5）+ **H-1**（§4.6）+ 推真机陷阱（§5.5）+ **各角色就绪判据**（§5）+ 总体就绪结论（§5.6）+ 待办诚实清单（§6） |
| **QA 就绪报告** | [STATUS-READY-2026-10-14.md](F:\work\work_dsh\dsh-push\verify\STATUS-READY-2026-10-14.md) + [evidence-ready-2026-10-14/](F:\work\work_dsh\dsh-push\verify\evidence-ready-2026-10-14) | tester 的 A–F 逐条断言/实际/证据 + **U-1…U-8 未覆盖项显式列出** + §7 收笔后记（判定 `RED`→`READY` 的诚实过程）|
| **GPU 判据工具** | [emu-gpu-verdict.ps1](F:\work\work_dsh\dsh-push\verify\emu-gpu-verdict.ps1) | **一条命令判模拟器跑真 GPU 还是 CPU 软渲染**：exit `0`=PASS / `3`=SOFTWARE(违反"禁 CPU"约束) / `4`=BLOCKED。判据 = 客机 `dumpsys SurfaceFlinger` 的 `^GLES:` 行。`-SelfTest` = 6 条合成用例（实测 6/6）。**顺带闸门**：实例真 GPU 但选择器仍 swiftshader 时告警"下次启动会回退" |
| **F1–F3 加固版（✅ 已部署 19:02）** | [laptop-emu-selfheal.hardened.ps1](F:\work\work_dsh\dsh-push\verify\laptop-emu-selfheal.hardened.ps1) | 笔电 `emu-selfheal.ps1` 的**现网版本**（sha256 `21C1856B…`，与 HEAD 逐字节一致）：F1 rung 1 无条件先试（会话检查降为纯日志）｜F2 渲染器纳入健康判据、非真 GPU 即 `VIOLATION` 并纠正、读不到则 **fail closed**｜F3 软渲染只作临时救援、成功后**把选择器重写回 host**。测试钩子 `-DryRun`/`-TestRendererOverride`/`-ForceLadder` 带自锁（不带 `-DryRun` 使用会 exit 2）；**`-SelfTest` 只读**（含**实时**渲染器探测，是防死锁类 bug 的永久回归） |
| **干跑证明脚本** | [drive-hardened-dryrun.ps1](F:\work\work_dsh\dsh-push\verify\drive-hardened-dryrun.ps1) | 在笔电跑 6 场景（真 GPU 健康／软渲染违规／无法识别 fail-closed／rung1 失败→软渲染救援+选择器还原／rung1 成功／测试钩子安全闸）。**实测 `FINAL: PASS - 6/6, machine mutated: NO`**：前后快照逐项相等（qemu pid、选择器哈希**与 mtime**、真阶梯日志行数、渲染器）。**v1 曾有假测**（`-BreakHostRung` 单独用会停在"已健康"闸口、根本没到阶梯）→ v2 加 `-ForceLadder` 才真打到降级分支 |
| **部署驱动脚本** | [deploy-emu-selfheal-f13.ps1](F:\work\work_dsh\dsh-push\verify\deploy-emu-selfheal-f13.ps1) | 在**笔电**执行的步骤 4–5：状态核查 → 降级分支复验 → 安全闸测试 → **幂等**覆盖现网脚本 → **生产模式**跑真任务 + 断言表。**必须 `scp` 后 `powershell -File` 跑，别走 ssh 命令行**（超 ~8191 字符会被截断且静默不执行，本轮踩过） |
| **部署手册** | [RUNBOOK-emu-selfheal-hardening.md](F:\work\work_dsh\dsh-push\verify\RUNBOOK-emu-selfheal-hardening.md) | 把加固版部署到笔电的**五步手册**：备份（记哈希）→ 下发 → **真机 `-DryRun` 复核**（须见 `already healthy ON THE REAL GPU`）→ 复验降级分支 → 覆盖 → **观察一个 5 分钟自愈周期**。含 5 条验收断言、**残留风险如实告知**、回滚（还原备份 + 复查档位，不需重启 DSH）、收尾清单。**已执行完成，保留为复现/换机器/回滚指南** |
| **巡检报告** | [INFRA-HEALTH-2026-10-14.md](F:\work\work_dsh\dsh-push\verify\INFRA-HEALTH-2026-10-14.md) | 三台机器健康实况；CPU 软渲染违规态取证（SurfaceFlinger 渲染器行）；**旧前提「无交互会话⇒真GPU起不来」被证伪的实测**；根因链①–⑤；真 GPU 基线（截图 1.0–1.25s；6s 是 quickboot 非冷启）；**§9 = 实际部署记录 + 生产验收断言表 + §9.4 `Run-Timeout` 死锁根因与修法 + §9.6 假 PASS/假 FAIL 两次工具缺陷** |
| **task-3 复用产物（未进仓）** | `F:\work\work_dsh\tmp\task3-*.{ps1,sh}` + `dev-task3-runbook.md` | 「不发布构建+装机」的手工三件套：总编排 / `clean assembleDebug` / 笔电侧 install（含三段哈希闸门与 `-ExpectSha256`）。**未进仓**；若长期化需与 tester 协调（`verify/**` 是其写入范围） |
| 实现 | [host-plugin/lib/index.js](F:\work\work_dsh\dsh-push\host-plugin\lib\index.js) / [lib/client.js](F:\work\work_dsh\dsh-push\host-plugin\lib\client.js) / [package.json](F:\work\work_dsh\dsh-push\host-plugin\package.json) | volatile 期望态 + `ctx.on('loader/volatile-update')` 触发 + `configEditor.edit` 热改 tool-ask-user + 备份 + 失败回写状态；`dsh.client{platform:"web"}` + `exports "./client"` |
| 规格 | [openspec/changes/plugin-timed-switch/](F:\work\work_dsh\dsh-push\openspec\changes\plugin-timed-switch\proposal.md) | 新 capability `dsh-host-plugin` ADDED 需求 7 场景（vm1 `validate --strict` PASS） |
| 插件文档 | [host-plugin/README.md](F:\work\work_dsh\dsh-push\host-plugin\README.md) | 设置页开关链路表 + 生效范围（新会话立即/老会话代际钉死）+ **selftest 运行时坑** + 网页提问卡生命周期根因；`:267` 记 **101/101** 真基线 |
| 一键安装 | [deploy/windows/install-user.ps1](F:\work\work_dsh\dsh-push\deploy\windows\install-user.ps1) | 无 UI 场景的等价路径；幂等 marker；`[]` 空模板整体替换 |
| QA 用例 | [verify/QA-ROUND-plugin-0.2.0.md](F:\work\work_dsh\dsh-push\verify\QA-ROUND-plugin-0.2.0.md) | P01-P06 声明式用例 + 设计期实测事实（设置页入口选择器、Edge headless CDP 链路、scratch 起法） |
| 硬事实 | skill `dsh-push-app-dev` §2 / §2.1 / §5 | GPU 判据与 `emu-gpu-verdict.ps1`；host-plugin 改动专用事实；**本轮新增 6 条**：推真机陷阱、QA 起页需 root、vm1 构建易错点、openspec 用法、长脚本下发禁令、`.NET Process` 死锁、证据纪律 |
| **模型控制** | skill **`dsh-team-model-control`** | 队友（spawn_teammate）与子智能体（subagent/workflow）换模型的分野；`allowedModels` 与设置页开关；实测判据与源码行号。**下一轮若要用"给成员换模型"，开场就读它** |
| 生产上线工具 | [prod-rollout-plugin.ps1](F:\work\work_dsh\dsh-push\verify\prod-rollout-plugin.ps1) + [RUNBOOK-plugin-0.2.1-rollout.md](F:\work\work_dsh\dsh-push\verify\RUNBOOK-plugin-0.2.1-rollout.md) | `-Check/-Install/-DispatchRestart/-Verify/-Rollback` 五模式；验收断言表 |
| vm1 环境与推送 | [vm1-dshnet-check.sh](F:\work\work_dsh\dsh-push\verify\vm1-dshnet-check.sh) / [vm1-host-onboard.sh](F:\work\work_dsh\dsh-push\verify\vm1-host-onboard.sh) / [RUNBOOK-vm1-push-onboarding.md](F:\work\work_dsh\dsh-push\verify\RUNBOOK-vm1-push-onboarding.md) | 零写入回归（带锁）；推送凭据开通（`status/write/restart/verify --probe/cleanup-seed`） |

## 3. 逐轮登记（新→旧）

| 轮次 | 改了什么 | 去哪看 | 遗留 |
|---|---|---|---|
| **v1.34.19 / 179（2026-11-29，✅ 第二轮修复已发布，真机验收中）** | 1.34.18 的 APNG 修复真机无效：预览 src 是 **blob:**，追加 query 非法；重试改 `removeAttribute+原 URL 重设`。模拟器 CDP 三格验机绿（A blob+query→error / B 纯 blob→ok:64x64 / C 重设→RELOADED loads=2） | 本文件 §7.67、skill `dsh-push-app-dev` §66 补 | **真机验收已回：解不了（定论）**；QA 改动轮未跑 |
| **v1.34.18 / 178（2026-11-29，✅ 首轮 release-fast 已发布，真机验收中）** | 修 DSH 侧栏文档预览打不开 APNG：官方 ImageBody `<img decoding='async'>` 在不支持 APNG async 解码的核当场 onError → 「无法显示这张图片」。App 注入 `apngFixJs()`：认稳定属性 `div[data-document-zoom-surface]`，hidden+解码宽 0 ⇒ auto 解码重试（URL 追加 bwapng=1），仍失败把 `[role=alert]` 改成「请用 GIF/WebP」具体提示；observer 补晚开 tab，每张 img 只试一次 | openspec `2026-11-29-webview-apng-preview`、本文件 §7.66、skill `dsh-push-app-dev` §66 | **真机验收未回**；QA 改动轮未跑（首轮口径）；追加 query 参数被宿主整串强校验时落到具体提示（已知取舍） |
| **v1.32.13 聊天里的大代码块透明（2026-10-15，🔄 进行中）** | 用户指示「**修吧**」⇒ 修 v1.32.12 登记的**已知遗留**：**聊天里的大代码块 `_block_7gxqk_4` + `md-code-block`（`331x524`，占视口 91.8%×78.1%）** 原生 `rgb(249,250,251)` **不透明浅灰**，但**文档面板打开时被压成 `0.45`** ⇒ 代码文字透出底层聊天正文。**⚠️ 本轮难点**：加底的机制现成（v1.32.12 的 `nativeOpaque` 前置 + 原生色相），**缺的是"该不该给"的判据**；且 **`BynINW_frame`/`Dc7zOa_root`（布局容器）原生也是 `rgb(255,255,255)`** ⇒ **"原生不透明"无法区分"内容元素"与"布局容器"** ⇒ 放宽成"凡原生不透明的大容器都给底"会**复现 v1.32.6 壁纸整层消失**。**v1.32.12 的 `isPanel` 判据对它无效**（不是全屏定位覆盖层）⇒ **不许套用，必须新找一条** | [BEFORE-v1.32.13-code-block-transparent.md](F:\work\work_dsh\dsh-push\verify\BEFORE-v1.32.13-code-block-transparent.md)（改前证据 + 侦查清单 + 五红线 + 待查矛盾）、`tmp/v13213-STATUS.md`（续跑状态） | **待查清一个矛盾**：它面板打开时是 `0.45` 而非 `transparent`（若算术两者皆过本应落 `transparent` 分支）⇒ 不查清则修法建立在错因上；版本将升 **1.32.13 / 79** |
| **v1.32.12 文档预览面板透明（2026-10-15 01:2x–，✅ 已发布 9/9 ＋ 用户回执验证通过）** | 用户反馈「对话生成的文档，我打开后背景也是透明的」⇒ 打开对话生成的文档时，**文件预览/差异面板整体无实底**，底层页签栏/聊天正文/文档文字**互相叠印**、长文发花。**根因**：`SECTION._tabHost`（`360x671` = 100%×100%）**落进大容器 `transparent` 分支** ⇒ `alpha=0`；**剥内联看原生 = `rgb(255,255,255)`** ⇒ 应用自己的不透明纯白阅读底**被注入抹成全透明**。**修法**：`isPanel` 结构判据 + 三道护栏（`nativeOpaque` 前置 / 排除锚点 / 按 id 排除 veil）⇒ 阅读面板 **`1.0`**。**🔴 最值钱的一条**：壁纸通道 `BynINW_frame` 原生**也是** `rgb(255,255,255)`（与坏面板同色）⇒ **只能用结构判据，绝不能用原生颜色**（否则复现 v1.32.6 壁纸整层消失）| [ANALYSIS-v1.32.12-doc-panel-transparent.md](F:\work\work_dsh\dsh-push\verify\ANALYSIS-v1.32.12-doc-panel-transparent.md)、[QA-ROUND-v1.32.12.md](F:\work\work_dsh\dsh-push\verify\QA-ROUND-v1.32.12.md)、[BEFORE-v1.32.12-doc-panel-transparent.md](F:\work\work_dsh\dsh-push\verify\BEFORE-v1.32.12-doc-panel-transparent.md)、[GLASS-OVERLAY.md](F:\work\work_dsh\dsh-push\android-app\GLASS-OVERLAY.md) §8、本文件 §3.19 | ~~聊天里的大代码块仍透明~~ → **已由用户指示立案 v1.32.13（见上行）**；**差异视图（`+5 -5`）不透明度未亲眼看**（唤不出，U-1）|
| **v1.32.11 浮层可读性（2026-10-15，✅ 已发布且用户回执「验证通过」）** | 用户反馈「选择传文件的控件背景透明度太低了点」⇒ slash 指令菜单浮层发花。**机制比初判更严重**：真实菜单两层表层是 `rgba(0,0,0,0)`、**压根没被注入过**；修后又暴露**分支顺序反了**（大容器分支无条件排在浮层之前 ⇒ 真菜单 `257x392` 被设 `transparent` ⇒ alpha=0），且因 `apply()` 与渐进渲染**竞态**而**时好时坏**。修法：浮层判定提前+互斥+`role` 豁免几何判定；alpha 提到 **0.96** | [ANALYSIS-v1.32.11-overlay-opacity.md](F:\work\work_dsh\dsh-push\verify\ANALYSIS-v1.32.11-overlay-opacity.md)、[QA-ROUND-v1.32.11-r2.md](F:\work\work_dsh\dsh-push\verify\QA-ROUND-v1.32.11-r2.md)、[GLASS-OVERLAY.md](F:\work\work_dsh\dsh-push\android-app\GLASS-OVERLAY.md)、本文件 §3.18 | 4px rim（P3，决定不动）；A29 多浮层共存未覆盖 |
| **建团队 + 就绪自检（2026-10-14 19:1x–19:3x）** | 建立三成员团队（lead/developer/tester，模型均继承 Lead=`Deepseek-V4.1-Flash`）；task-1 工具链自检 **READY**；task-2 取证链路 A–E 全绿；task-3 App 端到端 READY；**task-4 修 H-1 FIXED**；**修掉 1 条阻塞 `openspec archive` 的既有 ERROR**（`c215691`）；**拦截「`dsh-app-verify.ps1` 不加 `-Deploy` 也会推用户真机」的陷阱**；纠正 4 条过时硬事实；**20:00 真机验证软渲染自愈拉回 FIXED** | [TEAM-READY-2026-10-14.md](F:\work\work_dsh\dsh-push\verify\TEAM-READY-2026-10-14.md)、[STATUS-READY-2026-10-14.md](F:\work\work_dsh\dsh-push\verify\STATUS-READY-2026-10-14.md)、本文件 §3.11（纠错）+ §3.12（推真机陷阱）+ §3.13（证据纪律）+ §3.14（自愈真机验证） | F4/F5/F6 未做；真 GPU 冷启基线未重打；`openspec --all --strict` 仍 5 项 WARNING |
| **基础设施巡检 + F1–F3 加固部署（2026-10-14 18:4x–19:0x）** | 三台机器巡检；**证伪「无交互会话⇒真 GPU 起不来」旧前提**（实测 console 已断开仍 `-gpu host` OK、渲染器=RTX 4060）；**当场把模拟器从 swiftshader 切回真 GPU**；定位 CPU 档稳态固化根因链；产出 `emu-gpu-verdict.ps1` 一条命令闸门；**加固版 F1–F3 已部署**（含部署途中挖出并修掉的 `Run-Timeout` 死锁 + `-SelfTest` 永久回归） | [INFRA-HEALTH-2026-10-14.md](F:\work\work_dsh\dsh-push\verify\INFRA-HEALTH-2026-10-14.md)、[RUNBOOK-emu-selfheal-hardening.md](F:\work\work_dsh\dsh-push\verify\RUNBOOK-emu-selfheal-hardening.md)、skill `dsh-push-app-dev` §2（GPU 判据重写 + 死锁/ssh 长度两条新坑） | **F4/F5/F6 未做**；「软渲染被拉回」仅干跑证明；真 GPU 冷启基线未重打；截图耗时样本不对称 |
| host-plugin 0.2.0（进行中） | 设置页「手机作答模式」开关；网页提问卡生命周期根因归档；一键安装脚本；deploy 文档 | 本文件 §2 | task-10 执行段未跑；老会话 legacy 僵卡靠「跳过」；DSH 上游补丁（默认 timed + `ask()` AbortController）未提 |
| App v1.32.10 | 逐条「已读」同步撤该条通知（markAllRead 语义统一） | `verify/QA-ROUND-v1.32.10.md`（PASS 15/15）、`openspec/specs/companion-app/spec.md` | QA 报告 §6 未覆盖项（真机 OriginOS、30 条满载、C03/C04） |
| App v1.32.9 | 一键全部已读（状态卡按钮 + `markAllRead`） | `verify/QA-ROUND-v1.32.9.md`（PASS 24/24） | — |

## 3.5 P0 事故记录：0.2.0 反向降级生产配置（2026-10-14）——**上线前必读**

**一句话**：host-plugin 0.2.0 的「手机作答模式」开关在**没有任何用户表态**的情况下，开机自动把生产
`tool-ask-user` 从 `timed` 改写成 `legacy`，并真写了 `cordis.patch.yml`。

| 项 | 内容 |
|---|---|
| 时间线 | 16:11 备份 + 换装 0.2.0（patch 哈希 `D8F12BC0…`）→ 16:12 重启（端口持有者 5452→28772，8/8）→ 启动日志 `[dsh-push-host] 手机作答模式：timed → legacy，已备份 …bak-1791965527486` → 哈希变 `12A0B552…`、文件尾多出 `- id: tool-ask-user / mode: legacy` |
| 根因（读代码定位，行号对 `lib/index.js`） | `:142` `askUserMode` 默认 `'legacy'`；`:873` `desired()` 兜底 `'legacy'`；`:945` 开机即 `sync()` → `:884` 判「需切换」→ `:896-903` 备份 + `configEditor.edit` **真写文件**。即「未表态」被当成「要求 legacy」 |
| 测试盲区 | selftest 14c 只覆盖「legacy 期望 + legacy 实际 = 零写入」，**缺「legacy 期望 + timed 实际」这条降级路径** → 当轮 **82/82** 全绿仍漏网（⚠️ **82/82 是当轮历史数字，已被 101/101 取代，见 §3.11**） |
| 止损 | ① 证据留档（插件自己的备份 `cordis.patch.yml.bak-1791965527486`）；② patch 文件还原为 `D8F12BC0…`（两处 `mode: timed` 健在）；③ 生产插件回滚 **0.2.0 → 0.1.1**（`lib/client.js` 已不在）；④ 再重启一次清掉进程内 legacy 态 |
| 影响面 | 生产 web 提问能力一度降级为 legacy（前台抢答仍可用，失去 timed 的迟到折回与卡片自愈）；**用户真机未受不可逆影响**（作答链路未损，仅配置被改写） |
| 修复 | developer 出 **0.2.1**：永不降级（只允许升 timed）+ `askUserMode` 去默认（未表态=inert）+ edit 前断言 `desired === 'timed'` + 展示读实际态 + selftest 补 4 条回归（含「期望 legacy + 实际 timed → 零写入」） |
| QA 补测 | tester 加 **P07 开机零写入回归**（真实例：哈希逐字节不变 + 无新增 `.bak-*` + 日志不出现切换行），报告单开「P0 事故记录」节 |
| 纪律沉淀 | 「开机自愈式写入」必须**双向覆盖四种组合**（期望×实际），尤其「实际比期望更好」时绝不允许回写；任何写用户配置文件的功能，上线前必须有「未表态 = 零写入」用例 |
| **二次降级（16:13–16:14）** | 只回滚磁盘**不够**：仍在运行的 0.2.0 进程会再次降级——`.bak` 时间戳 16:12:07（开机）、16:13:22、16:14:37，后两次都是我 `Copy-Item` 还原文件后触发的 reconcile 又跑了一遍 sync。⇒ **活体自愈写会把外部修复当成待纠正状态反复覆盖**；修复需加「同进程内同一目标最多成功写一次」 |
| 附带缺陷 | 同一批日志有 `[dsh-push-host] 手机作答模式切换失败：HMR transactions cannot be nested`——在 HMR 事务内调 `configEditor.edit` 会失败，sync 需排队到事务外 |
| 恢复步骤（可复用） | ① 还原 patch 文件；② 回滚插件版本（`Remove-Item node_modules\<pkg>` + `dsh plugin add <旧 tarball>`）；③ **重启宿主**（清进程内存态 + 杀掉会自我重写的旧进程）；④ 复查：哈希 20s 不变 + 无新增 `.bak-*` + 新 boot 日志无「手机作答模式：」切换行 |

## 3.6 vm1 独立验证环境（2026-10-14 建，**验 host-plugin 一律用它，别动生产**）

**为什么有它**：在桌面生产 DSH 上验插件开关＝重启承载 agent 自己的宿主（0.2.0 正是这样打出了生产事故）。
vm1 上现在有**两套**可用环境，**用户已拍板（2026-10-14）：标准验证环境 = 他自己那套 `dsh-net.sh` 服务**
（他已手动把它升到 **0.2.0-rc.2**，与桌面生产同版，且自带代理，设置页 UI 可直接验）。

| | ✅ **标准：vm1 服务**（用户拍板） | 备用：隔离 QA 环境 |
|---|---|---|
| 入口 | `~/work/cp_learn_vmware/deepseek-harness/dsh-net.sh {start\|restart\|status\|version\|pin}` | `verify/vm1-qa-env.sh` |
| 版本 | **0.2.0-rc.2**（npx 缓存 `7eff65a5…` + `~/.dsh/.guard-pin` 钉住） | 0.2.0-rc.2（`~/dsh-qa/node_modules`） |
| DSH_HOME | 真实 `~/.dsh`（profile `web`） | 隔离 `~/dsh-qa/home` |
| 端口 | 3080（代理，isLoopback 改写生效）→ 3081 | 3099（要 UI 得另起代理 3098→3099） |
| 用途 | **验 host-plugin 的主环境**；`profile web` 未装 dsh-push-host（干净基线） | 需要完全隔离、不碰用户 `~/.dsh` 时用 |

### 标准用法（脚本：`verify/vm1-dshnet-check.sh`）

```bash
scp verify/vm1-dshnet-check.sh user@<tailnet-vm1>:/tmp/ && ssh user@<tailnet-vm1> 'sed -i "s/\r$//" /tmp/vm1-dshnet-check.sh'
ssh user@<tailnet-vm1> 'bash /tmp/vm1-dshnet-check.sh status'                       # 服务+profile+哈希+备份数
ssh user@<tailnet-vm1> 'bash /tmp/vm1-dshnet-check.sh check /tmp/<tarball>'          # 装→重启→判定
ssh user@<tailnet-vm1> 'bash /tmp/vm1-dshnet-check.sh cleanup'                       # 卸插件+还原 patch+重启+复查稳定
```

判定四态（exit code 即结论）：**PASS** `boot wrote nothing`(0) / **WRITE DETECTED**(3) / **BLOCKED** `plugin never loaded`(4) / 环境错误(2)。
判据四条同时满足才算 PASS：patch 哈希不变 + 备份数不变 + 日志无「手机作答模式」切换行 + patch 无 `- id: push-host` 条目。
脚本 `check` 会先把 profile 快照成 `<patch>.baseline-check`，`cleanup` 用它**逐字节还原**（插件自己的 `.bak-*` 是 seed 之后拍的，不能当基线）。

### 三条实测硬事实（都踩过）

1. **node 运行时（本次把服务搞挂的坑）**：dsh 0.2.0-rc.2 要求**官方 node 且带 TypeScript stripping**。
   vm1 的 `/usr/bin/node`（Ubuntu 包，v22.22.1）**没有 `stripTypeScriptTypes()`** → dsh 拒绝启动
   （`ERR_NO_TYPESCRIPT`）→ `dsh-net.sh restart` 失败、服务躺下。**必须先**
   `export PATH=$HOME/.local/bin:$PATH`（`~/.local/bin/node` → `~/.hermes/node/bin/node` v22.22.3，可用）。
   脚本已内置 preflight（缺该 API 直接 exit 2 并提示）。
2. **boot 有效性闸**：首轮 `vm1-qa-env.sh` 出现过**假 PASS**——启动参数写成 `--profile <p> web` 被拒
   （`too many arguments … got 1: web`），插件没加载却因「没写入」报 PASS。判据：日志里**没有 `dsh-push-host` 一律 BLOCKED**。
3. **0.2.0 在 vm1 服务上稳定复现生产事故**：`check` 输出 `WRITE DETECTED`、`timed → legacy`、新增 1 个 `.bak`、
   patch 尾部多出 `- id: tool-ask-user / mode: legacy`。**验完已逐字节还原**（sha256 回到 `4a449604…`、138 行、
   0 条 tool-ask-user、插件已卸、我方备份已清）——**动用户 profile 必须留基线并还原**，这是纪律。

**第 3 个缺陷（干净环境暴露）**：插件会把显示用的状态字符串 `askUserStatus` 用 `configEditor.edit` 写进用户 `cordis.patch.yml`：
```yaml
- id: push-host
  name: dsh-push-host
  config:
    askUserStatus: 未找到 tool-ask-user 配置项：…
```
⇒ 即使「无需切换」，插件也会为显示状态而改用户配置文件。修复要求：状态只留 volatile（内存），**落盘只允许发生在真正把 tool-ask-user 改成 timed 那一次**。

## 3.7 0.2.1 放行验证：PASS（2026-10-14，vm1 用户服务）

**结论**：`vm1-dshnet-check.sh check /tmp/dsh-push-host-0.2.1.tgz` → **PASS (exit 0)**，插件在用户自己的
vm1 服务（DSH_HOME=`~/.dsh`，profile `web`，dsh 0.2.0-rc.2）上**开机零写入**。

```
plugin version          : 0.2.1   (client.js=yes)
patch hash before/after : 45717dc5df0e4e0a9e513f1dd58c6f3bed2d764fa264cb06673938197ae61dcc / (same)
backups before/after    : 0 / 0
switch log lines        : 0          (无任何 timed→legacy 之类切换)
patch '- id: push-host' : 0          (状态没落盘 = 第③缺陷已修)
patch mode: timed       : 1
patch mode: legacy      : 0
VERDICT: PASS - boot wrote nothing (hash, backups, switch log, entries all clean)
```

**同环境同脚本对照**（同一把尺子量两版，这是最有力的证据）：
| 版本 | 判定 | 现场 |
|---|---|---|
| 0.2.0 | **WRITE DETECTED (exit 3)** | `手机作答模式：timed → legacy` + 新增 1 个 `.bak` + patch 尾部追加 legacy 块 |
| 0.2.1 | **PASS (exit 0)** | 哈希不变、备份 0/0、切换行 0、push-host 条目 0 |

**最终产物指纹（2026-10-14 定稿）**：`dsh-push-host-0.2.1.tgz`
sha256 **`59B0A9D9EB7B20148C6AAFB1FEA7F09C5E0FE2742ECF016D4D684F320B456D31`**（46,652 B，10 文件）。
**注意有一次重打包**：首版 sha `59B0B97C…`（45,964 B）是 `2c971ec` 打的，之后 `c766f19` 改了 README
而 README **在发布白名单里** → 包内 README 会过期，故从 `c766f19` **重打包**为新 sha。
`2c971ec..c766f19` 对 `lib/**`、`package.json`、`plugin-selftest.mjs` **零改动**（`git diff --stat` 为空），
所以旧 PASS 的行为结论继续成立；但仍以**新包重跑了一遍完整验证**（见下）。

**最终产物 vs HEAD(`c766f19`) 逐字节比对（cmd 重定向取 blob）**：
| 文件 | 结果 | 字节 |
|---|---|---|
| `lib/index.js` | **MATCH** | 47,575 |
| `lib/client.js` | **MATCH** | 5,260 |
| `package.json` | **MATCH** | 1,806（version 0.2.1） |
| `README.md` | **MATCH** | 43,739 |
| `plugin-selftest.mjs` | 不在包内 ✓ | — |

**最终产物在 vm1 服务的复验（同一脚本、带锁）**：`PASS (exit 0)` ——
hash `45717dc5…`→`45717dc5…` 不变、backups 0/0、switch log 0、`- id: push-host` 0、`mode: legacy` 0、
正向 load marker 1、**dangling bundle errors 0**；随后 `cleanup` 输出 `hash stable after 20s = yes`、
patch 还原到 `4a449604…`（138 行 / tool-ask-user 0）、package.json 按 baseline 还原、插件卸载。

**教训（新增闸）**：**改了白名单内的文件（README/LICENSE/cordis.patch.yml）必须重打包并重新核对**，
否则「验过的包」与「发出去的包」内容不一致。首版就是这样过期的。

### 验证脚本自身的三处缺陷（都已修，commit `6b40ae9`）——**工具也会有假判，别只信结论**

1. **日志按整文件计数 → 假 WRITE**：`web.log` 是跨重启**追加**的，我原先在整份日志里数「手机作答模式」行，
   把上一轮 0.2.0 的历史行算进本次，于是干净的 0.2.1 被判 `WRITE DETECTED`。
   修：记录重启前的行号偏移，**只判本次重启窗口**（`tail -n +offset`）。
2. **boot 有效性判据太弱 → 假「已加载」**：原先「日志里出现 `dsh-push-host` 即算加载」，但宿主自己的报错行
   `dsh: skipping profile bundle "dsh-push-host": cannot resolve …` **同样含该字样** ⇒ 插件根本没加载也会被判加载。
   修：改用**正向加载标记**（`relay ready|relay disabled|credentials file`），并新增**悬空 bundle 闸**
   （出现 `skipping profile bundle.*dsh-push-host` 直接 `BLOCKED` exit 4）。
3. **cleanup 不还原 `package.json` → 每次开机报错**：`dsh plugin add` 会同时写 `dependencies` 与
   `dsh.profile.bundles`，只删 `node_modules` 会留下**悬空 bundle 条目**，之后每次启动都打
   `dsh: skipping profile bundle "dsh-push-host"`。修：`check` 同时快照 `package.json.baseline-check`，
   `cleanup` 两者一起逐字节还原。

### 并发撞车（新增串行锁）

vm1 服务是**共享**的：我 cleanup 完（patch 回到 138 行 / 插件卸掉 / 悬空条目清零）后再查，发现又变成
seeded 态 + 0.2.1 已装 + `package.json` 两条条目回来 —— 是 developer 的并发自测在跑，**共享环境无锁会互相踩**，
还会让「谁改了 profile」说不清。修：脚本 `check`/`cleanup` 先抢 `~/.dsh/.vm1-check.lock`
（目录锁，>30 分钟视为陈旧自动抢占，`trap` 保证退出释放）。

**纪律**：共享环境只走脚本（手工 add/改绕过锁＝继续撞车）；`check` 后**必须** `cleanup`；
收尾以「哈希 20s 稳定 + 无新增 `.bak` + 悬空条目 0」为准。

### 放行闸：验证过的产物必须与提交逐字节一致（2026-10-14 新增）

0.2.0 的教训是「验的东西 ≠ 发的东西」。所以 0.2.1 起加一道闸：**把 tarball 解包内容与 git 提交逐字节比对**。

```powershell
# 必须用 git cat-file + cmd 重定向取字节（PowerShell 管道会把行尾改坏 → 假 DIFF，实测踩过）
cmd /c "git cat-file blob HEAD:host-plugin/lib/index.js > $tmp\git-index.js"
(Get-FileHash $tmp\git-index.js).Hash -eq (Get-FileHash "$tar\package\lib\index.js").Hash
```

**0.2.1 实测结果（commit `2c971ec` vs tarball）**：
| 文件 | 结果 | 字节 |
|---|---|---|
| `lib/index.js` | **MATCH** | 47,575 |
| `lib/client.js` | **MATCH** | 5,260 |
| `package.json` | **MATCH** | 1,806（version 0.2.1） |
| `plugin-selftest.mjs` | 不在包里 ✓（`files` 白名单正确） | — |

⇒ 验过的那份 0.2.1，就是提交里的那份。

### vm1 环境已还原到字节级原始态（收尾核验，2026-10-14）

```
patch sha256        : 4a44960459a9af49e95f34369e394eab4e60a209f4778c4af8647c2e13317019
byte-identical      : YES（与介入前一致）
hash stable 20s     : yes
patch lines         : 138   (original 138)
tool-ask-user       : 0     (original 0)
push-host entries   : 0
pkg dsh-push-host   : 0
plugin installed    : no
baselines left      : 0
newest boot window  : 0 处 dsh-push-host 提及（无悬空 bundle 报错）
service             : 运行中（3080 → 3081）
```

**另一条工具坑（亲身踩到）**：PowerShell 管道取 git blob 会把行尾改成 CRLF → 逐字节比对**假报 DIFF**
（我第一轮就这样误判了一次，改用 `cmd /c "git cat-file blob … > file"` 后全部 MATCH）。
凡「逐字节一致」类断言，一律用 cmd 重定向或 .NET 写文件，禁用 PowerShell 文本 cmdlet。

## 3.8 生产上线工具（2026-10-14 备好，**待用户点头才执行**）

0.2.0 是**手工**上线的，因此打出 P0。0.2.1 起上线走脚本 + 手册，全部步骤「先快照、再执行、后比对」：

| 产物 | 用途 |
|---|---|
| [prod-rollout-plugin.ps1](prod-rollout-plugin.ps1) | 五个模式：`-Check`（只读预检+写快照）/ `-Install`（双备份+校验哈希+装+断言版本）/ `-DispatchRestart`（一次性计划任务重启）/ `-Verify`（与快照逐项比对，全过才 PASS）/ `-Rollback`（还原 patch **与** package.json + 卸插件） |
| [RUNBOOK-plugin-0.2.1-rollout.md](RUNBOOK-plugin-0.2.1-rollout.md) | 上线手册：前置条件、五步操作、验收断言表（含「为何每条都要」）、回滚、边界与残余风险 |

**已经跑过的**（2026-10-14 18:06）：
- `-Check` **exit 0** —— patch `D8F12BC0…` == 期望、当前插件 0.1.1、26 个历史备份、3081 持有者 14860、
  tarball sha `59B0A9D9…` 与定稿一致、patch `timed=2 legacy=0`；快照写入
  `F:\work\work_dsh\tmp\prod-rollout-state.json`（`webLogLines: 306` 作为重启窗口偏移）。
- `-Verify` 冒烟（**故意在未安装未重启状态下跑**）→ **exit 3 / FAIL**，如实报「插件 0.1.1、正向加载标记 0、
  端口持有者未变（= 没真重启）」。**这一步是为了证明验收脚本不会假报 PASS。**

**脚本自身的坑（已修）**：运行中的 DSH 占着 `web.log`，`File.ReadAllLines` 会抛
`being used by another process` → 改用 `FileShare.ReadWrite` 共享读，且读失败只告警不中断验收。

**执行顺序（待用户同意重启）**：`-Install` → 通知用户 token 将换 → `-DispatchRestart`（本轮会话当场断，正常）
→ 重置回来跑 `-Verify`（须 exit 0）→ 取新 token 发用户 + 通知 tester 开跑 P02。

## 3.9 vm1 推送开通：完成并 PASS（2026-10-14 18:2x）

**用户症状**：vm1 上装了插件、任务也跑完，**手机收不到 vm1 的任何推送**。

**根因**（不是没装插件，是**推送子系统被凭据缺失整体关掉**）：
```
[dsh-push-host] relay disabled (set host + hostToken, or DSH_PUSH_HOST_TOKEN): push/answer off
```
实测：`relay disabled` **11 行** / `relay ready` **0 行** / `~/.config/dsh-push/credentials.json` **不存在** /
五个 `DSH_PUSH_*` 环境变量**全未设置**。插件的 `apply()` 照常注册钩子、设置页照常出现，但 `host.start()`
在解析不到凭据时**提前返回** ⇒ 提问推送 / 作答轮询 / 回合结束通知三条链路全不存在。**这是 fail-safe 设计，不是 bug。**

**处置（用户批准方案 A：共用 topic `dsh`）**：

| 步骤 | 命令/结果 |
|---|---|
| relay 开号 | `bash /root/vm1-relay-provision.sh vm1 dsh` → host 表从 `[desktop, test1, testhost, work]` 变 `[desktop, test1, testhost, **vm1**, work]`，`vm1 topic=dsh`；载荷落在 relay `/root/vm1-payload.json`（**600，脚本从不打印令牌**） |
| 写凭据 | `vm1-host-onboard.sh write <payload> --web-base http://<tailnet-vm1>:3080` → `~/.config/dsh-push/credentials.json`（**mode 600**）；`host=vm1 topic=dsh`、`webBase=http://<tailnet-vm1>:3080`、`webName=测试VM1`，四个令牌 len 32/32/51/32 齐全 |
| 重启 | `dsh-net.sh restart`（带 node preflight）→ 自检 3 地址全可用 |
| **验收** | `vm1-host-onboard.sh verify --probe` → **PASS (exit 0)**：日志出现 `credentials file: …` 与 **`relay ready host=vm1 topic=dsh poll=3000ms`**；实推 `POST https://ntfy.cpyh.xyz/dsh → HTTP 200` |
| 收尾 | `cleanup-seed`：删掉我留的 2 个 `.baseline-check` 快照与 seed 注释行（**`tool-ask-user: timed` 保留**，手机作答依赖它）→ patch 145 行 / 1 条 tool-ask-user |

**为什么必须给 vm1 独立 host id（不能抄台式机凭据）**：relay 是**按 host 隔离队列**
（`hosts.json {hostId:{token,topic}}`、`queue.json {hostId:[…]}`），插件只轮询**自己 host 的队列**。
若抄 `host: desktop`，两台插件轮询同一队列 → 台式机（3 s 轮询）**抢走 vm1 的作答项**、又因不认识该 callId 丢掉
→ 手机显示「已答」而 vm1 永远等不到答案。**topic 可以共用**（手机 readToken 按 topic 授权）⇒ 免重新配对。
`vm1-host-onboard.sh write` 内置护栏：host id 为 `desktop` 时**直接拒写**。

**本轮新踩的两个工具坑（都已修，`verify/vm1-host-onboard.sh`）**：
1. **verify 判定窗口取错** → 假 NOT SATISFIED：插件的启动行（`credentials file` / `relay ready`）打在
   该次 `dsh web: http…` 标记**之前**，所以「取最后一个标记之后」什么都看不到。
   修：改用**行号顺序比较**（`credentials`/`relay ready` 的最后行号必须 **晚于**最后一条 `relay disabled`）。
2. **探针 URL 漏了 topic** → HTTP 400：凭据里 `relay` 与 `topic` 是**两个字段**，必须拼成 `"$relay/$topic"`；
   打裸 relay 主机会 400（我因此白跑一轮）。

**另注**：在 vm1 手工跑 `dsh-net.sh status/restart` **必须先 `export PATH=$HOME/.local/bin:$PATH`**，
否则 `/usr/bin/node`（v22.22.1，缺 `stripTypeScriptTypes`）会让命令直接报错；服务本身是好的。
`vm1-host-onboard.sh` 顶部已内置该 PATH。

## 3.10 团队/子智能体换模型：能做什么、不能做什么（2026-10-14 查实）

用户下一个需求是"修改 team 成员的模型"。**结论先说：队友的模型改不了，只能靠"先定 Lead 再 spawn"继承。**
完整手册见 skill **`dsh-team-model-control`**；这里只留交接要点。

| 族 | 工具 | 能否指定模型 | 依据（app.asar 解包，行号） |
|---|---|---|---|
| **Agent Teams 队友** | `spawn_teammate` 等 9 个 | ❌ **不能**：入参只有 `name/description/prompt/context`，**没有 `provider`/`model`**；模型 = **spawn 那一刻 Lead 会话的模型**，之后**无任何工具可改**（没有 set-model / kill-member） | `dsh-experimental-tool-agent-team/lib/index.js:242-266`（参数表）；`dsh-experimental-agent-team/lib/index.js:444-458`、`:698`（模型取自 `root.options.model`） |
| **子智能体** | `subagent` / `subagent_fork` / `workflow` | ✅ 能（`provider`+`model`+`reasoning_effort`） | `dsh-tool-subagent/lib/index.js:412-425`（仅在 `modelSelectionEnabled` 时注入 schema） |

**三条会让下轮踩坑的事实**：
1. **`spawn_teammate` 的 `provider` 不是 LLM 路由**——那是子代理 provider（`spawn`/`fork`），填错会报校验失败（`agent-team:557`、`:1302` 只比对它）。
2. **会话代际钉死**：设置改完，**已存在的会话不会拿到** `provider`/`model` 参数（工具 schema 在会话创建时定死）→ 必须**新开会话**。这正是用户"新开对话"这个动作的价值。
3. **实测继承链证据**：本会话前半段 Lead 跑 `strata-local/qwen3.8-flash-next-abl-iq3_s`，spawn 出的 developer/tester 都是它；后半段 Lead 切到 `odys/Deepseek-V4.1-Flash`，**两个队友没变**。

**授权清单位置**（决定"能选什么"）：`~/.dsh/profiles/web/cordis.patch.yml` 的
`subagent-model-selection-settings.allowedModels`（当前三条：`goopencode/deepseek-v4.1-flash`、
`strata-local/qwen3.8-flash-next-abl-iq3_s`、`odys/Deepseek-V4.1-Flash`）；该字段带 `.volatile()`
⇒ 设置页（**设置 → 插件 → 子智能体**）改的是内存值、热生效，**不写回 yml**；顶部总开关关掉即整条策略失效。
**该策略只管子智能体族，不覆盖 Agent Teams 队友。**

**给下一轮 leader 的建议开场**：新对话里**先把 Lead 模型选成目标档 → 再 spawn 队友**（队友随之继承）；
需要"多模型并行"的活直接用 `workflow` 的 `agent(prompt,{provider,model})`（不受会话代际限制）。

## 3.11 就绪自检纠错（2026-10-14 19:1x，developer task-1 + lead 复核）

本轮"建团队→就绪自检"期间由 developer 发现、**lead 亲自复跑确认**的四条纠错。**这些是旧文档里的错，别再照抄**：

| # | 旧记载（作废） | 实测事实（2026-10-14 19:1x） | 判据 |
|---|---|---|---|
| 1 | selftest 真基线 **82/82** | **`101/101 checks passed`（exit 0）** | lead 亲跑 `& "D:\programs\dsh\resources\runtime\primary-runtime\dependencies\node\bin\node.exe" host-plugin\plugin-selftest.mjs`；旁证 `host-plugin/README.md:267` 原文 + commit `2c971ec` 提交信息（该 commit 补「永不降级」4 条回归后 82→101）。**82 是 0.2.0 之前的数字** |
| 2 | selftest node 路径 = `<DSH 安装目录>\resources\runtime\...` | **`D:\programs\dsh\resources\runtime\primary-runtime\dependencies\node\bin\node.exe`**（`app.asar` **不在**路径上；`resources\` 与 `app.asar` 同级） | developer 实测路径；preflight 守卫未触发（exit 0） |
| 3 | `openspec validate --strict` 这样用 | **裸 `validate --strict` 无效**（`Nothing to validate` + exit 1）→ **必须带目标**：`openspec validate --changes --strict` 或 `openspec validate <change> --type change --strict` | developer 实测；这是**用法**问题，别误判成"环境坏" |
| 4 | vm1 仓可直接拿来跑构建/validate | **vm1 仓是陈旧快照**：`HEAD=92147dd`（2026-10-11），与台式机 `f2fbd20` 差 **54 ahead / 198 behind**，且工作树很脏（30+ modified、50+ untracked）、`host-plugin/` 整个不存在 | developer 实测。**⇒ 在 vm1 跑任何构建/校验前，必须确认它已被 scp 同步**，否则结论不可信（流水线本身每次 scp 覆盖 src，属正常设计） |

**顺带确认的两条好消息**（下轮可直接依赖）：
- **vm1 工具链齐全**：JDK17（`openjdk 17.0.20.1`）在 PATH、SDK `/home/user/android-sdk`（build-tools/platforms/platform-tools/licenses 齐）、
  `android-app/gradlew` 存在可执行、`openspec 1.14.1` 在 `/usr/local/bin`、`~/.local/bin/node` v22.22.3 **带 `stripTypeScriptTypes`**。
- **台式机确实没有** node / openspec / JDK（`Get-Command` 全 not found）⇒ 「本地跑不了 gradlew」属实，构建只能在 vm1。

**仍挂红的既有缺陷（交下一轮，非本轮范围）**：
`openspec validate --changes --strict` → **exit 1**，`dsh-push-web-link-out-of-box` 的 MODIFIED 需求
「提问推送（宿主插件路径）」**漏抄现网 scenario `载荷缺字段`**（现网 spec:48），正撞 AGENTS.md 红线
（MODIFIED 整块替换现网 ⇒ 漏抄=删场景 ⇒ `openspec archive` 会被拒）。引入于 `168cd03`。
**developer 已获授权单文件修复中**，本轮结束前会给出修复后的 strict 输出。
> **🔧 本轮已修复（lead 复核并提交 `c215691`）**：逐字补回 `载荷缺字段`（+5 行、零删改），
> 判据 `tools/openspec-modify-check.mjs` exit 0（2 modified / 0 problem）+ vm1 真 CLI `--changes --strict` **3 passed / 0 failed**。
> **残余**：`openspec validate --all --strict` 仍有 6 项失败，其中 5 项为 **WARNING 级**（Purpose 占位/过短、requirement >500 字符）——**未处理**。

## 3.12 ⚠️ 陷阱：跑 `dsh-app-verify.ps1` **不加 `-Deploy` 也会推用户真机**（2026-10-14 发现并拦截）

**由 developer 在 task-3 只读准备时发现，lead 亲自读源码复核成立。** 这条能直接造成"做个自检却惊动用户手机"的事故。

| 事实 | 判据（行号） |
|---|---|
| **第 3 段 `Stage "publish"` 是无条件发推** | `verify/dsh-app-verify.ps1:319` `Stage "publish"` → `:321` `POST ($ntfy + "/" + $topic)`。**不在任何 `$Deploy` 守卫内** |
| **全文只有一处 `$Deploy` 守卫** | `:398` `if ($Deploy -and (...).Count -eq 0) { ... }` —— 只管**上传 aliyun + 更新通知（第 6 段）**，管不到第 3 段的测试推送 |
| **命令行 `-Topic` / `-Ntfy` 改不动它** | `:54` `if (Test-Path config.local.ps1) { . ... }` 在 param 块（`:29-45`）**之后** dot-source；`config.local.ps1` 自己写「Values here override script param defaults (**but also override same-named command-line args**)」 |
| **现值就是生产 topic** | `verify/config.local.ps1`：`$Topic = "dsh"`（原文注释 *"production mirrors to real phone!"*）、`$Ntfy = "https://ntfy.cpyh.xyz"` |

⇒ **只要跑 `dsh-app-verify.ps1`（哪怕完全不传 `-Deploy`、哪怕传了 `-Topic qa-xxx`），用户真机都会收到一条 `auto-verify <epoch>` 卡片。**

**处置（lead 裁决）**：
1. **凡"不发布"的验证（如本轮 task-3 构建+装机自检）→ 不要调这个脚本**，改走**手工最小三件套**：
   vm1 `gradle assembleDebug` → `scp` APK → 笔电 `adb install -r` + `dumpsys package … | grep versionName` + `am force-stop`。**零 ntfy**。
2. 若要**验脚本本身**，必须先编辑 `verify/config.local.ps1` 把 `$Topic` 临时改成 `qa-…`（**改配置属 tester/lead 范围**），验完**还原**。
3. **别指望命令行覆盖**——已被源码证明无效（param 默认值再好看也会被 config.local 压掉）。
4. **纪律不变**：纯测试推送一律 `qa-` 前缀 + epoch 唯一串、最少条数；生产 topic `dsh` 直连用户真机。

**顺带三条环境事实（developer task-3 只读探测，lead 已核实）**：
- **vm1 `gradle` 不在 PATH**（`which gradle` 空）⇒ 必须显式 `export PATH=$HOME/gradle-8.7/bin:$JAVA_HOME/bin:$PATH`；
  `JAVA_HOME=/usr/lib/jvm/java-1.17.0-openjdk-amd64`（脚本 `:197` 硬编码此路径，实测在位）。
- **`android-app/local.properties` 已含 `sdk.dir=/home/user/android-sdk`** ⇒ SDK 不必再显式给（与 TEAM-START 旧描述的"需显式给"有出入，**以本行为准**）。
- 手工构建前**必须先按脚本 `:191-194` 的顺序同步 src**（`rm -rf android-app/app/src` → `scp -r app\src` → `scp app\build.gradle.kts` → `scp build.gradle.kts settings.gradle.kts gradle.properties`），
  否则**构建的是 vm1 上的陈旧源码**（vm1 仓本身是陈旧快照，见 §3.11）。

## 3.13 证据纪律：两条"命令成功 ≠ 真的做了活"（2026-10-14 developer task-3 自查自曝）

这两条都是 developer **主动报告自己的证据不合格**，价值高于一个漂亮的 PASS。下轮凡做"构建/校验类"断言，先照这两条自检。

| # | 症状 | 真相 | 纪律（判据） |
|---|---|---|---|
| 1 | **弱证据**：`gradle assembleDebug` 报 `BUILD SUCCESSFUL in 8s`，看着像通过了 | 实为 `35 actionable tasks: 1 executed, 34 up-to-date` ⇒ **近乎 no-op，根本不能证明"现在能构建"** | 改 **`clean assembleDebug`** 重跑（`16 executed`），并用 **APK mtime = 构建时刻** 佐证。**判据：构建/校验类证据必须看「实际执行任务数」或产物 mtime，禁止只看 `BUILD SUCCESSFUL` / exit 0**。注意 `from cache` 是 Gradle 缓存、**不等于没跑**，要区分"缓存命中"与"up-to-date 没执行" |
| 2 | **假 FAIL**：报 `LAPTOP APK HASH MISMATCH`（看着像链路断了） | 文件其实**早已 scp 成功**（10,992,184 B）；是取哈希那步用了**嵌套引号** `ssh host "powershell -Command \"…\""`，被 PowerShell/ssh 引号层绞碎（报 `无法将"\"识别为 cmdlet` + `Cannot find path`） | **跨 ssh 传复杂命令一律 `scp` + `-File`**（把哈希闸门合进笔电侧脚本、用 `-ExpectSha256` 参数）。**嵌套引号是坑，与 `-EncodedCommand` 超长截断同源** |

**放大结论（本仓已累计 4 次工具假判：假 PASS / 假 FAIL 各 2 次）**：
凡"判据报错"，**先怀疑判据本身**，再怀疑被测链路。**空值/异常必须判 BLOCKED，绝不当 PASS。**

**task-3 完整结论**见 `TEAM-READY-2026-10-14.md` §4.7：三段哈希闸门（源码/回传/笔电）全绿、`INSTALL: Success`、
`versionName=1.32.10`/`versionCode=76` 与本文 §3.11 相符、**不发布已做机械证明**（三执行文件检索
`ntfy|curl|Deploy|aliyun|POST|adb root` **零命中**）、设备已复位且**未动 `adb root`**（root 态留给 tester task-4）。

## 3.14 ✅ 自愈真机验证 FIXED：SwiftShader 实例被拉回真 GPU（2026-10-14 20:00，用户批准）

**背景**：F1–F3 加固版部署后，「真出现软渲染实例时自愈能否把它拉回真 GPU」**一直只有干跑（注入）证明**。
用户 2026-10-14 批准执行（"可以做验证"）⇒ **这是该链最后一块实测闭环**。**由 lead 执行**
（`verify/TESTER.md` 明令 tester 不得自己切 GPU 模式/冷启笔电）。

### 结论

> **FIXED**：真的造出一个 **SwiftShader（CPU 软渲染）** 实例后，**生产模式**自愈
> （`schtasks /Run /TN emu-selfheal`，**无参数**）自动完成
> `检出 VIOLATION → kill 整树 → 清 AVD 锁 → rung 1 -gpu host → 拉回真 GPU`（**37s**），
> 选择器写回 `host`，任务 **`LastTaskResult=0x0`**。**全程无需人工干预。**

### 时间线与承重判据（权威 = 客机 `dumpsys SurfaceFlinger` 的 `^GLES:` 行）

| 时刻 | 事件 | 判据 |
|---|---|---|
| 19:59:54 | 前态 | pid `34436`、`-gpu host`、渲染器 **NVIDIA RTX 4060**、选择器 `host` |
| 19:59:54 | **故意降级**（kill 整树 + 选择器 `swiftshader_indirect` + 起 rung） | — |
| 20:00:25 (+31s) | 软渲染实例就绪 | 渲染器 = **`Google (Google Inc.) ... Google SwiftShader, OpenGL ES 3.0 (SwiftShader 4.0.0.1)`**，`-gpu swiftshader_indirect`，pid `28596` |
| 20:00:42 | 自愈判 **VIOLATION** → kill | 日志：`VIOLATION: guest is healthy but NOT rendering on the host GPU` + `killing emulator tree, pids 40744,28596` |
| 20:00:54 | 清锁 → **rung 1 无条件先试** | `rung 1: real GPU (-gpu host) -- attempted unconditionally` |
| 20:01:20 (+24s) | 客机起、**渲染器确认 NVIDIA** | `RESULT: host-GPU ladder OK in 24s (real GPU confirmed by renderer)` |
| 20:02+ | 收尾 | `State=Ready`、**`LastTaskResult=0x0`**、选择器 `host`、`-gpu host`、pid `36308`、`boot_completed=1` |

**这张日志同时把 F1/F2/F3 三条修复全部钉死为实测**：
- **F1**：`interactive console session: False` 却仍 `rung 1 ... attempted unconditionally` ⇒ 旧的假前提岔路确实已移除；
- **F2**：`VIOLATION → correcting → kill` ⇒ 渲染器判据**真在决策**（不是只写日志）；且切换前后两轮均正确判 `already healthy ON THE REAL GPU`（**未误判健康实例**）；
- **F3**：选择器被写回 `host` ⇒ 软渲染没变成持久默认。

### 两条必须如实说明的细节

1. **一个"看起来像失败"的中间读数**：步骤 2 刚跑完立刻读任务状态 = `State=Running`、`LastTaskResult=267009`（`0x41301` = **正在运行**，**不是错误码**）；等收尾后复读 = `Ready` / `0x0`。
   ⇒ **纪律：读 Windows 计划任务结果必须等它离开 `Running`**。
2. **用户禁止的稳态窗口 ≈ 23s**（20:00:19→20:00:42 检出），全程 ~86s。已压到最短；**且验证本身即证明该状态不再需要人工脱离**。

### 复位与设备末态（复核通过）

选择器 **`host`**｜`-gpu host`｜渲染器 **NVIDIA RTX 4060**｜`boot_completed=1`｜pid `36308`（全新实例）｜
`adb forward --list` **空**｜`pidof xyz.cpyh.dshpush` **空**｜自愈任务 `Ready` / `0x0`。

**验证脚本**：`F:\work\work_dsh\tmp\t5-swiftshader-correction.ps1`（纯 ASCII、语法通过；`scp` + `-File` 下发，未用 `-EncodedCommand`）。
**完整报告**：`INFRA-HEALTH-2026-10-14.md` **§9.7**（含时间线、日志原文、两条如实说明、复位表）。

### 2.1 🔎 附带实测（2026-10-14 20:02）：自愈重启模拟器**真的会把 adbd 打回非 root**

验证收尾时读到 **`whoami = shell`**（非 root），而验证**开始前是 `root`**（tester task-4 特意复原）。中间只发生一件事：**自愈 kill 旧模拟器 + 重起新实例**。

⇒ **H-1 的因果链被实测坐实**（此前只有 tester 用 `adb unroot` 人工复现）：
```
自愈重启模拟器 → adbd 掉回非 root (whoami=shell)
              → am start .WebActivity 被拒 (SecurityException, Activity 未导出)
              → QA 脚本若没有 requireRoot() 前置 ⇒ 整轮起页 BLOCKED
```
**关键**：这条路径**自动发生**，不需要任何人工 `adb unroot` —— 只要自愈纠正过一次（如本次验证本身），**下一次 QA 轮就会撞上非 root**。
⇒ **task-4 的 `requireRoot()` 不是保险条款，是必需的**；与 §4.6.1「顺序铁律是承重的」是同一条结论的两半。

> **纪律**：**模拟器被自愈重启后，不要假定 adbd 仍是 root**。判据 `adb shell whoami`（QA 脚本已自带断言，非 root 即报 BLOCKED）。

### 2.2 真机验证的末态复核（清理后）

| 项 | 值 |
|---|---|
| 验证脚本残留 | 已清（`validationScriptGone=True`） |
| 加固版本体 / 备份 | `21C1856B…` / `BE99A7F9…` 均在（deliverables 未损） |
| 选择器 / qemu / 渲染器 | **`host`** / `-gpu host` / **NVIDIA RTX 4060**（pid `36308`，`boot_completed=1`） |
| 几何 | `1440x3168` / density `640`，无 override |
| 设备 | `forward --list` 空、`pidof` 空、`font_scale=1.0`、`airplane=0`、`whoami=shell`（见 §2.1，**非缺陷**） |
| 自愈任务 | `State=Ready`、`LastTaskResult=0`、最近窗口 `VIOLATION=False` |

## 3.15 三个仓库与云端同步状态（2026-10-14 20:1x 核对并推送，下轮照此复核）

| 仓库 | 路径 | 云端 remote | 本地 HEAD | 同步 |
|---|---|---|---|---|
| **dsh-push**（私有主仓） | `F:\work\work_dsh\dsh-push` | `origin` = **gitee** `<user>one/dsh-push` | `6fe6ff2` | ✅ **已对齐**（本次推 `141c2da..6fe6ff2`，**129 个提交**此前一直只在本地） |
| **skills**（技能仓） | `C:\Users\<user>\.dsh\skills` | `origin` = **gitee** `<user>one/cp_learn_dsh_skill_windows` | `4dbf432` | ✅ **已对齐**（推 `ec8bb95..4dbf432`） |
| **dsh-push-public**（开源镜像） | `F:\work\work_dsh\dsh-push-public` | `origin` = **GitHub** `thiscp/dsh-push`；`gitee` = `<user>one/pub-dsh-push` | `db65c51` | ✅ **双远端均已对齐** |

### ⚠️ 陷阱：`dsh-push` 的**上游被设成了 `vm1`**，`git status` 会误报"有 217 个提交没推"

`master` 的 upstream 是 **`vm1/master`**（`user@<tailnet-vm1>:work/projects/dsh-push`），而 vm1 那台仓是**陈旧脏快照**（曾 `HEAD 92147dd`，见 §3.11）。
所以 `git status -sb` 会显示 **`ahead 217, behind 54`** —— **这是对 vm1 的差距，不代表云端落后**。
**判据（别被误导）**：
```powershell
git fetch origin; git log --oneline origin/master..HEAD   # 对 gitee 云端：应为空
```
⇒ **要判断"云端是否落后"，一律比 `origin/master`（gitee），不要比 `vm1/master`。**

**本次实际核对结果**：推之前 `origin/master..HEAD` = **129 个提交**（含本轮建团队/就绪自检全部产物 + 上一轮基础设施加固），
以及 `dsh-push-public` 落后私有仓约 9 小时（`b6e755b` 10:58 → 私有 `6fe6ff2` 20:04）。**均已推送对齐。**

### skills 仓本次提交内容（`4dbf432`）

- **新增两个从未入库的 skill**：**`dsh-push-app-dev`**（本轮大幅更新：GPU 一条命令判据、F1–F3 加固+真机验证、6 条新硬事实）、
  **`dsh-team-model-control`**（队友模型不可改 vs 子智能体可指定）。
- 同步 5 个 skill 的更新：`gpu-mode-switch`（+`REFERENCE-strata-engine-startup.md`）、`dsh-peer-supervision`（+`dsh-restart-resume.{cmd,mjs}`）、`aliyun-relay-ops`、`dsh-push-nightly-watch`。
- **提交前做了 diff 级密钥扫描**：新增 660 行中 `tk_*` / `Bearer` / 私钥 **零命中**（`gitee` 仓无 `export-public` 那样的自动脱敏闸门 ⇒ **提交前必须手扫**）。

### 开源同步纪律（重申）

`dsh-push-public` **不是手改的**，一律由私有仓镜像：`verify\export-public.ps1`（`git archive` 私有 HEAD → 脱敏 map → 密钥闸门 → 镜像 → 推 GitHub+Gitee）。
**改完私有仓要同步开源时**：先 `-DryRun` 自证（脱敏命中数 + 闸门，零副作用），再正式跑。**别手工往 public 里改文件**（下次 `/MIR` 会覆盖）。

## 3.16 ⛔ swiftshader 启动器已全面退役：4 个脚本的默认启动器改成加固自愈（2026-10-14 23:1x）

**触发**：另一会话并行更新了 skill（`gpu-mode-switch` `268998f`/`c2f7663`、`dsh-push-app-dev` `19aa3b2`）——
其中 `19aa3b2` 新增硬事实「⛔ 冷启动禁止用 `dsh-emu-sw`」，并列出受影响文件清单，**点出本仓不止文档、连脚本都在真的用它**。

**已核实（lead 亲自读笔电两个 `.cmd`）**：
| 启动器 | 实际内容 | 判定 |
|---|---|---|
| `dsh-emu-sw` → `G:\Android\run-emu-sw.cmd` | **`-gpu swiftshader_indirect`** | ⛔ **CPU 档，禁用**（用户禁止：风扇噪音；且让 CSS360 几何 + 截图耗时全部作废）|
| `dsh-emu` → `G:\Android\run-emu.cmd` | `-gpu host` | ✅ 真 GPU |

**改动（4 个脚本，全部纯 ASCII + `Parser::ParseFile` 语法通过）**：

| 脚本 | 改动 |
|---|---|
| `verify/dsh-app-verify.ps1` | `$avdCm` → `run-emu.cmd`；`$task` → **`emu-selfheal`**；启动前 `Set-Content emu-ladder.gpu "host"`（把 rung 1 钉在真 GPU）；失败日志改读 `emu-ladder-rung.err`；**头注里那条「`dsh-emu` 在非交互会话会崩（glTexImage2D 0x502）」显式标注为 2026-10-14 已证伪** |
| `verify/bw-iter.ps1` | 同上（task / selector / 注释三处） |
| `verify/card-layout-verify.ps1` | 无设备时不再 `schtasks /Run /TN dsh-emu`，改 **`emu-selfheal` + 先钉 selector `host`** |
| `verify/emu-bootstrap.ps1` | **根因脚本**（它就是当初把 swiftshader 设成默认的那个供给脚本）：默认任务从 `dsh-emu-sw` 改为 **`dsh-emu`（`-gpu host`）**；`run-emu-sw.cmd` 降级为**手动最后手段**并加 `rem` 说明；**仍创建该任务但不再启动它**；创建后把 selector 钉成 `host`；被证伪的 0x502 硬事实改写为测量结论 |

**为什么这条重要**：这是**活雷**——发布流水线 `dsh-app-verify.ps1` 只要遇到"模拟器没起"，就会**自动拉起一个 CPU 软渲染实例**，
既违反用户约束、又让几何基线与耗时基线静默作废（而且 `dsh-emu-sw` 起的实例渲染器不是 NVIDIA，会让 `emu-gpu-verdict.ps1` 报 3）。

**判据**：`Select-String -Path verify\*.ps1 -Pattern 'dsh-emu-sw|run-emu-sw'` 的命中**全部落在注释/禁令说明/最后手段**里，**无一处active 启动**。
**唯一权威启动路径** = `emu-selfheal`（读 selector、rung 1 无条件 `-gpu host`、渲染器非 NVIDIA 即 fail-closed）；人工冷启唯一姿势 = `verify\emu-coldstart-real-gpu.ps1`。

**同批修正**：`verify/TESTER.md` 的 §附录 A 第 2 条原教 tester 用 `schtasks /Run /TN dsh-emu-sw` + `tmp\emu-cold-1440.ps1` 冷启（**已被禁**）→
显式作废并改为 `emu-coldstart-real-gpu.ps1 -Kill`；第 1 条补 **F4 已修事实**（`config.ini` 重复键去重、`hw.gpu.enabled=yes`、
复核判据、`hw.gpu.mode=auto` **故意保留**以免绕过 F3 救援分支）。

**实测笔电现状（同期核对）**：`config.ini` 141 行、`hw.lcd.width|height|density` **各只 1 行** = `1440/3168/640`、
`hw.gpu.enabled=yes`、`hw.gpu.mode=auto`、F4 备份 `config.ini.bak-f4-20261014-203537` 在位；
渲染器 **NVIDIA RTX 4060**、`-gpu host`、selector `host`、自愈哈希 `21C1856B…`（未变）。

**推送**：私有仓 `acdcf04..979a114` → gitee；公开镜像重导 → `2ec9015`（GitHub + Gitee 双远端）。

## 3.17 v1.32.11 浮层可读性：机制裁定 + 两条硬纪律（2026-10-14 23:3x–）

### 3.17.1 机制被实测推翻（**这条最值得记住**）

用户反馈「**选择传文件的控件背景透明度是否太低了点**」= 输入框上方 slash 指令菜单浮层发花。

| | lead 初判 | **实测真相（developer CDP 抓真实 DOM）** |
|---|---|---|
| 机制 | 浮层被压到 `rgba(…,0.45)` | 真实菜单两层表层都是 **`rgba(0,0,0,0)`（全透明）** ⇒ 撞注入里 `alpha<1 -> continue` 闸门**被跳过**，**压根没被注入过**；底色来自**样式表/伪元素** |
| 后果 | "0.45 太透" | **完全没底色**（比 0.45 更糟）|

**真实菜单 DOM**（笔电 `emulator-5554`）：
```
div.Z9Jnlq_viewport [role=listbox][aria-label="Trigger suggestions"]  257x172
    bg=rgba(0,0,0,0)  position:static  z:auto
  外层 div._surface_ri079_1.Z9Jnlq_menu   bg=rgba(0,0,0,0)  position:absolute  z-index:100
  菜单项 button.Z9Jnlq_item [role=option]  251x34
```
⇒ **真实哈希是 `Z9Jnlq_*`，正是"没猜到"的那个** ⇒ 再次证明**不能硬编码 CSS-module 哈希**，
本轮靠 `role=listbox` 直接命中 + 外层几何（`absolute` + `z≥10` + 有可交互子项）兜住。

### 3.17.2 纪律一：合成探针能验逻辑，**不能替代真实元素取证**

developer **第一版修复是错的**：只加了 `else if(isOv) → 0.92`，对"已有非透明背景"的浮层有效，
**对真实菜单完全无效**（它进不了那个分支）。
是 **CDP 抓真实 DOM** 才把它抓出来——若只跑合成探针就交付，这一版会「**验过但没修好**」。
⇒ **凡"改注入/改样式"类修复，验收必须落到真实元素的 computed 值**；合成夹具只用于验逻辑分支。

### 3.17.3 纪律二：`#dsh-theme-veil` 是本类改动的头号雷（**靠两道门槛才没炸**）

`#dsh-theme-veil` 是 `position:fixed; inset:0; z-index:-1` 的全屏纱罩（`rgba(…,0.45)`）。
**改前**它靠 `alpha<1` 被跳过；**改后**幂等闸门改成"只约束非浮层"，它**必须不能**被判成浮层。lead 独立沿新代码逐条走：

| 判定条件 | veil 的结果 |
|---|---|
| `role` ∈ {menu,listbox,dialog,…} | **无 role** ✗ |
| `position: fixed\|absolute` | ✅ 通过 |
| **`z-index ≥ 10`** | **`z-index:-1` ⇒ -1 < 10 ✗ 挡住** |
| **面积 ≤ 90% 视口** | **`inset:0` ⇒ 100% ✗ 挡住** |
| ≥3 个可交互子项 | ✗ |

⇒ 两道门槛任一放宽（或改成"凡 `fixed` 就提亮"），veil 会被提到近不透明 ⇒ **整张壁纸被盖住，症状与 v1.32.6 一模一样**。
**⇒ 这两道门槛是承重的，不是装饰。**

### 3.17.4 本轮验收护栏（历史回归）

| 版本 | 当年的坑 | 必须保住 |
|---|---|---|
| **v1.32.6** | 丢了 `else` ⇒ 大容器先 `transparent` 又被 0.45 覆盖 ⇒ 每层 45% 白叠成 ~91% ⇒ **壁纸整层消失**（真机+模拟器复现；**只看面板截图看不出来**）| 大容器走**互斥** `transparent`；**整页**截图验壁纸 |
| **v1.32.5** | 去毛玻璃后侧栏背后文字透上来混在条目里 | `bwPanelBg()` 展开态 **0.92** 不许破坏 |

### 3.17.5 产物与判据

| 产物 | 内容 |
|---|---|
| [ANALYSIS-v1.32.11-overlay-opacity.md](F:\work\work_dsh\dsh-push\verify\ANALYSIS-v1.32.11-overlay-opacity.md) | 根因档案：§2.0 机制更正、决策树两条闸门、veil 雷区推演、历史护栏、**§7 发布前检查单** |
| [GLASS-OVERLAY.md](F:\work\work_dsh\dsh-push\android-app\GLASS-OVERLAY.md) | developer 写：真实菜单 DOM 表、踩空机制、判定依据、**CDP 输入坑**、验证法 |
| `openspec/changes/app-overlay-opacity/` | proposal + `companion-app` delta（MODIFIED 3 场景逐字保留 + 新增 4 / ADDED 1 需求 3 场景）|
| `verify/testcases/` + `verify/qa-overlay-probe.mjs` | 6 条新用例（**45→51**）+ 执行探针（H-1 纪律内建：root 先于 forward、非 root 报 BLOCKED）|

**版本**：**1.32.11 / versionCode 77**（三处一致）。
**openspec**：`tools\openspec-modify-check.mjs app-overlay-opacity` → `0 problem(s)`，**exit 0**（lead 独立复跑）。
**改后 CDP 值**（developer 实测，待 QA 独立复现）：`menu 0.45→0.92`｜`dialog 0.45→0.92`｜
大容器 `transparent→transparent`｜侧栏收起 `0.45→0.45`｜侧栏展开 `0.92→0.92`｜同页输入卡仍 `0.45`（无误伤）。

**⚠️ CDP 输入坑（2026-10-15 **已更正**，原记载是反的）**：
tester 实测四种策略后确认 —— **`el.focus()`（不点击）+ `Input.insertText` 才成功**；
而"**先 CDP 合成点击**"会把焦点抢到 tab 容器（`activeElement` 落到 `SECTION._tabHost_*`），
之后 `Input.insertText` / `adb shell input text` / `keyevent` **全部插 0 字符**。
⇒ **是"合成点击"这个前置动作坏了，不是 `insertText` 坏**（developer 上轮归因颠倒）。
（原记载写的"insertText 插 0 字符、要用 adb IME"**已作废**。）

## 3.18 v1.32.11 复修：根因是**分支顺序**，不是数值 —— 两条新纪律（2026-10-15 00:1x）

### 3.18.1 事故链（四层，每层都被实测抓出来）——**注意第 ④ 层：alpha 是间歇的**

| 层 | 现象 | 真相 |
|---|---|---|
| ① | 用户报"浮层太透、文字发花" | 真菜单两层表层 **`rgba(0,0,0,0)`**，靠 `alpha<1` 闸门**被跳过、压根没被注入** |
| ② | developer 加 `else if(isOv)→0.92` | **对真菜单无效**（它进不了那个分支）；**CDP 抓真实 DOM** 才暴露「验过但没修好」 |
| ③ | 改成"幂等闸门只约束非浮层"后**仍照旧发花** | **分支顺序反了**：`:392` `if(w>vw*0.5&&h>vh*0.5)→transparent` **无条件排在 `isOv` 之前** |
| ④ | **同一版本、同设备、同一操作，n=2 跑出不同结果** | **alpha 是间歇的**：Run A = **0**、Run B = **0.92** ⇒ 根因是 **`apply()` 与菜单渐进渲染的竞态** |

**④ 的机制**（tester 实测钉死）：`apply()` 跑 **4+ 次**（首跑 / `setTimeout 1500` / `setTimeout 4000` / `MutationObserver` 400ms 去抖），
而菜单是**渐进渲染**的（先矮后高）⇒ **最后一次 `apply()` 读到的高度决定终态**：
`h ≤ 335.5` ⇒ 0.92 ✅；`h > 335.5` ⇒ 落进大容器分支 ⇒ `transparent` ❌。
实测菜单高 **392**，**只超阈值 56.5px**（视口 `360x671` ⇒ 阈值 `180 / 335.5`）⇒ **"掷硬币"**。

**⇒ 两个错误结论都被推翻（含 lead 自己的）**：
- lead 的「0.92 只挡 92%、8% 透射不够」❌ —— 我判读的那张图其实是 **Run A（alpha=0，完全没底色）**；
- tester 上版的「根因＝大容器分支恒赢、alpha 恒为 0」❌ —— **tester 主动推翻了自己**。

### 3.18.2 纪律：**合成用例必须覆盖阈值两侧**（本轮最贵的一课）

developer 的合成浮层 **`257x172`**（`172 < 335.5`，未过阈值）⇒ 正确走 0.92 ⇒ **假 PASS**；
**真实菜单 `257x392`**（>50%）⇒ 落进大容器分支。
> ⇒ 凡"按尺寸/面积做分支"的逻辑，**阈值上下各测一次**（`257x172` 与 `257x392` 是两种命运）。

### 3.18.3 纪律：**间歇性缺陷必须多次采样**（新增，U-6）

Run B 单独看就是"绿"的。**单次采样不能证明修好**。
> ⇒ 凡涉及"渲染时机/竞态"的改动（`apply()`、`MutationObserver`、渐进渲染），**验收必须 ≥5 次采样**，
> 确认**恒为**期望值。`task-9` 已把"≥5 次采样"写为硬要求。

### 3.18.4 复修内容与验收

**修法**（`task-8`，已提交 **`f5e4a6b`**）：
```js
if(isOv && (ovRole || !(w>vw*0.5 && h>vh*0.5))) { …alpha… }   // 浮层先判；ovRole=role 命中者豁免全部几何判定
else if(w>vw*0.5 && h>vh*0.5)                     { …'transparent'… }  // v1.32.6 红线，保留
else if(!skipBg)                                  { …0.45… }
```

**🔴 alpha 目标值 = `0.96`（lead 2026-10-15 00:2x 裁定，见 `ANALYSIS` §6.10）**：
- 原为 `0.92`；但 **0.92 = 8% 透光，实测仍能隐约看到底层聊天正文叠印**，而**用户投诉的正是"太透"**
  ⇒ 提到 **`0.96`**（只留 4% 透光，肉眼不再有可辨识叠印）；**不改成全不透明**（保留玻璃质感，与面板档风格一致）。
- **两处必须同步**：`ovFallback`（深/浅纱）与"有色相"分支，即 `WebActivity.kt` 的 `L357-358` 与 `L407`。
- ⚠️ `L643` 另有一处 `rgba(18,24,40,0.92)` 是**短提示条**（非本浮层）——**不要顺手改**。
- **验收断言按 0.96 写**（不是 0.92）。

**⚠️ 采样必须在冻结 build 上进行**：`task-9`（tester）的核心是「≥5 次采样确认恒定」，而本轮风险正是**间歇性**（n=2 跑出 `0` 与 `0.92`）。
若采样横跨两个 build ⇒ **整轮作废**、可能得出假结论。**强制顺序**：developer 提交+装机+报 **APK sha256** 后**停手** →
lead 把 sha256 转 tester 放行 → tester 在该 sha256 上采样 → lead 复验通过才发布。**发布⛔暂停中。**

**红线（复修后必须复跑，本轮是 PASS 的正确基线）**：
- `QA-P12` 壁纸通道：`BynINW_frame`/`centerCol`/`html`/`body` 仍 `rgba(0,0,0,0)`、**整页**壁纸仍透出；
- `QA-A29` **`#dsh-theme-veil` 仍 0.45**（**tester 实测确认 0.45** ⇒ lead §3 的读码推演获得独立实测支撑 ✅）。

**复修后 developer 的 CDP 实测（0.92 版）**：阈值两侧（TALL `257x392` / SHORT `257x172`）**均 0.92**；
真菜单 `role=listbox` `257x392` → 内联 `!important` 生效；三条红线全绿。
**⛔ 但 developer 拿不到"菜单画在屏上"的整页截图**（DOM 说在、`screencap` 里没有）⇒ 交回 tester 取证链
（tester **拍到了** `qa-P11-slash-menu*.png`）。**lead 已独立肉眼判读复修后证据：判据通过**（`ANALYSIS` §6.9）。

### 3.18.5 祖先链实测：**不是分层问题**（tester 的 `qa-overlay-layers.mjs`，21 层）

tester 额外量了 `background-image` 与 `::before/::after`（**关键**：`background-color:transparent !important`
**不会移除渐变背景**，只读 `backgroundColor` 会整层漏掉）：

| d | 元素 | bg(alpha) | background-image | pos/z |
|---|---|---|---|---|
| **0** | `Z9Jnlq_viewport` **[role=listbox]** | **0.92 ✅ / 0 ❌（两跑不同）** | none | static |
| **1** | `_surface_ri079_1 Z9Jnlq_menu` | **0（两跑都是）** ⚠️ | none | absolute z=100 |
| 4 | `RlGAzG_card`（输入卡） | 0.45（预期，无误伤） | none | relative |
| 10 | `Dc7zOa_composerSeat` | 0 ⚠️ **底色是 `linear-gradient`** | **linear-gradient** | sticky z=9 |
| 16/17/20 | `BynINW_centerCol`/`frame`/`body` | **0 transparent ✅ 红线保住** | none | — |

**结论**：菜单子树**真正上色的只有 2 个元素**（表层 + 唯一高亮项 `rgba(38,49,72,0.06)`）⇒
**不存在"夹在菜单项与面板之间的第三个上色层"** ⇒ **不需要补层**；`Dc7zOa_composerSeat` 是**干扰项**
（不属菜单，但证明"只量 `backgroundColor` 会漏层"这条方法论）。

**⚠️ 复修后仍存的残余（tester 读码预判，`task-9` 要求实测）**：外层 `_surface_ri079_1 Z9Jnlq_menu`
（`265x400`，**无 `role`**）走几何分支 ⇒ **仍会被设成 `transparent`**；因内层比它小 4px，**预计只影响约 2px 外边**。

### 3.18.6 工具发现：CDP 合成点击会**抢走输入焦点**

- ❌ 先 CDP 合成点击 → 再 `Input.insertText`／`adb shell input text`／`keyevent 76`／CDP KeyEvent ⇒ **全插 0 字符**
  （点击后 `document.activeElement` 落到 `SECTION._tabHost_*`）。
- ✅ **`el.focus()`（不点击）+ `Input.insertText("/")`** ⇒ 成功（文本变 `/`、菜单弹出 25 项）。
> 这**推翻了 developer 上轮的归因**（他报"insertText 坏、要用 adb IME"）——**先怀疑判据**再次奏效。
> **同源坑**：`Open sidebar` 的合成点击也被 `_tab_*` 吃掉（上版 P13 记 BLOCKED 是**探针问题、非产品缺陷**，已补测 PASS）。

### 3.18.7 本轮产物（截至 2026-10-15 00:3x）

| 产物 | 内容 |
|---|---|
| [QA-ROUND-v1.32.11.md](F:\work\work_dsh\dsh-push\verify\QA-ROUND-v1.32.11.md) | **FAIL(P1)** 定稿 + **alpha 间歇性（n=2）**的关键更正 + 逐条用例 + **U-1…U-6 显式列出** + CDP 焦点发现 |
| [ANALYSIS-v1.32.11-overlay-opacity.md](F:\work\work_dsh\dsh-push\verify\ANALYSIS-v1.32.11-overlay-opacity.md) | §2.0 机制更正、§6.4（**被推翻的推理**，保留过程）、§6.5 根因到一行、**§6.6 间歇性竞态**、§6.7 祖先链、§6.8 残余风险、§7 发布检查单 |
| [GLASS-OVERLAY.md](F:\work\work_dsh\dsh-push\android-app\GLASS-OVERLAY.md) | developer 写：真实 DOM、**§1.6 P1 根因/算术/假 PASS 教训/role 豁免/红线**、CDP 输入坑 |
| `verify/qa-overlay-probe.mjs` / `qa-overlay-layers.mjs` / `qa-overlay-r2.mjs` | 执行探针（H-1 纪律内建）+ **祖先链 21 层分层探针** + **r2 复验探针**（≥5 次采样 + 阈值两侧 + **APK sha 夹逼 bracket**） |
| [QA-ROUND-v1.32.11-r2.md](F:\work\work_dsh\dsh-push\verify\QA-ROUND-v1.32.11-r2.md) | **复验报告**：Part A（**0.92 build** = `1D77D75A…`）PASS-with-findings、Part B（**0.96 build** = `cb1a4ce8…`）进行中 |
| [TEAM-START.md](F:\work\work_dsh\dsh-push\verify\TEAM-START.md) | §4「已验证 vs 待下轮确认」已按实测刷新（新增 v1.32.11 三条待确认） |
| `tmp/v13211-STATUS.md` | **lead 续跑状态**（宿主重启后靠它恢复断点；含强制四步顺序） |
| `verify/testcases/` | 6 条新用例（**45→51**）；浮层定位法校准为 **role 优先**；A29 强化"须多次采样" |

**任务链状态**：task-6 ✅ / task-7 ✅(FAIL P1) / task-8 ✅(复修已提交) / **task-9 🔄 复验 r2 进行中**（≥5 次采样 + 阈值两侧 + 复跑红线）。
**发布**：⛔ **暂停**，等 task-9 结论。

### 3.18.8 🔴 纪律：**冻结 build 的哈希必须"夹逼"采样**（本轮新增，血的教训）

本轮连续出现**三种同源事故**，全部是"**验了，但验的不是那个版本**"：

| # | 形态 | 实况 |
|---|---|---|
| 1 | **采样横跨换版** | developer 在 tester 采样期间把 `0.92→0.96` ⇒ lead **叫停采样**，避免整轮作废 |
| 2 | **哈希标签张冠李戴** | tester Part A 采样于 `00:06–00:16`（当时设备是 **0.92**，实测 alpha 全 0.92），但哈希读于 `00:22` 装机**之后** ⇒ 读到 0.96 的 `cb1a4ce8…`，据此误判"现在设备仍是 0.92" |
| 3 | **lead 自己的误判** | lead 见"源码 0.96、APK 哈希与 0.92 版相同" ⇒ 怀疑**构建没生效**（方向错了） |

**#3 的判定法（比看哈希/看命令行都硬）：把 APK 里的 `classes*.dex` 抽出来做字面量比对**：
```bash
unzip -o -q app-debug.apk "classes*.dex" -d /tmp/apkx
strings /tmp/apkx/classes*.dex | grep -c "18,24,40,0.96"   # = 1  ✅ 新值确在字节码里
strings /tmp/apkx/classes*.dex | grep -c "18,24,40,0.92"   # = 1  ← L643 短提示条（非本浮层），符合预期
```
⇒ **`cb1a4ce8…` 就是 0.96 build**，构建没问题。

**两个 build 的正确哈希**（**别再用错**）：

| build | sha256 | 证据 |
|---|---|---|
| **0.92**（`f5e4a6b`） | **`1D77D75A…`** | developer 首版装机报告 |
| **0.96**（`49a0ebd`） | **`cb1a4ce8…`** | ✅ DEX 含 `0.96` / `18,24,40,0.96` |

**⇒ 固化为纪律（写进 skill）**：冻结 build 时，**哈希必须在采样前后各读一次（bracket），且与采样同刻**；
"源码已改"、"命令成功"、"产物存在"**都不等于"设备上跑的是新版本"**。
三者须对齐：**commit 源码 ↔ 构建产物 sha256 ↔ 设备 `pm path` 的 base.apk sha256**。

**另一条本轮新增的采样纪律**：**间歇性缺陷必须 ≥5 次采样**（本轮 `alpha` 曾同版本 n=2 跑出 `0` 与 `0.92`）。
tester Part A 已用 **5 次高菜单 + 2 次矮菜单 = 7/7 恒 0.92** 证明**间歇性已消失**（复修把 `role` 命中者彻底豁免几何判定，竞态不再影响它）。

### 3.18.9 本轮最终状态（2026-10-15 01:0x）——**QA 双段全过，具备放行条件**

| 项 | 状态 |
|---|---|
| **冻结版本** | **`cb1a4ce8…` = 0.96 build**（已在设备上；`android-app/**` 自 `49a0ebd` 起未再改动，`git diff` 为空为证）|
| **Part A**（0.92 build） | ✅ **PASS-with-findings**：**7/7 恒 0.92**、间歇性消失、肉眼判"发花已消除"、A29 红线全绿、U-1/U-2 补齐；**P2-1** = 8% 透光淡影（→ 0.96 解决）；**P12 整页目视 BLOCKED**（并发装机杀 App ⇒ 拍到 launcher）|
| **Part B**（0.96 build） | ✅ **PASS**：**7/7 恒 0.96**（高 `257x392` ×5 + 矮 ×2，阈值两侧）、**哈希 bracket `stable=true`**、**肉眼判"淡影已消除"**、P12 含整页目视**补齐**（并用 `P12_ALIVE` 证明 App 活着）、veil **0.45** 未动、P13/C11/C12 未回退。**无 P0/P1/P2；唯一残留 P3 = 4px rim（决定不动）** |
| **测试期插曲** | 采样中途自愈 **fail-closed** 触发过一次 `VIOLATION`（`renderer: (COULD NOT READ)`）⇒ kill + rung1 重启；**只重启模拟器、未换 build**（重启后 sha 仍 `cb1a4ce8…`）；被中断的 2 个样本**已丢弃**，7/7 来自**一次连续未中断运行**。**这是加固版既定行为，非故障**。 |
| **未覆盖（不影响放行）** | **A29 多浮层共存**（`dialog/alertdialog/tooltip/menu` 该页 `present:false` 唤不出）⇒ 已做成**探针常驻断言**；U-3 命中区几何「未涉及」（未动尺寸）；U-5 整轮全量留体验轮 |
| **发布** | ✅ **已发布（2026-10-15 01:08）**：`SUMMARY: 9/9 passed`、线上 `?v=77` http=200/10,992,560 B、开源双远端 `ba8b455` |

### 3.18.10 本轮新增的 4 条 QA 工具纪律（tester 沉淀，建议下轮沿用）

1. **APK 哈希必须 bracket 读**（采样前后各一次且与采样同刻）—— Part A 错标的直接来源；
2. **`connect()` 需有界重试** —— 冷启后 devtools socket 约 **25s** 才出现，单次 `fetch` 会 `fetch failed`；
3. **自愈 fail-closed 会杀模拟器** —— 采样中途 offline，先查 `emu-ladder.log` 的 `VIOLATION` 行，别当产品故障；
4. **P12 整页目视要断言 App 进程活着**（`P12_ALIVE`）—— 并发 `install -r` 会杀进程、截到 launcher（Part A 的 BLOCKED 教训）。

## 3.19 v1.32.12 文档预览面板透明：**颜色判据陷阱** + 两道新增护栏（2026-10-15 01:2x–）

### 3.19.1 根因（实测钉死，**与 v1.32.11 同源但更隐蔽**）

用户反馈「**对话生成的文档，我打开后背景也是透明的**」= 打开对话生成的文档时，
**文件预览/差异面板整体无实底**，底层页签栏/聊天正文/文档文字**三层层叠**、长文发花。

| 项 | 实测值 |
|---|---|
| 被注入的层 | `SECTION._tabHost_6nhg2_162 _pane…`，**`360x671` = 100%×100%** |
| 算术 | `360>180` ✓ 且 `671>335.5` ✓ ⇒ **落进大容器 `transparent` 分支** |
| computed / 内联 | `rgba(0,0,0,0)`（**alpha=0**）／ `transparent !important` |
| **剥内联看原生** | **`rgb(255,255,255)`、`nativeAlpha=1`** ⇒ **应用自己的不透明纯白阅读底，被注入抹成全透明** |
| 链上其余 13 层 | `background-image` 全 `none`、无伪元素底 ⇒ **本例不涉及渐变底坑**（已按要求两项都量）|

⇒ **首要嫌疑证实（大容器分支吞掉）、次要嫌疑排除（不是 0.45 太薄，本屏 `injected045=0`）。**

### 3.19.2 🔴🔴 **颜色判据陷阱**（本轮最值钱的一条）

同屏 **57 个大容器**做同样的"剥内联看原生"枚举：

| cls | 尺寸 | 内联 | **原生** | 锚点 |
|---|---|---|---|---|
| `BynINW_frame` | 360x671 | `transparent` | **`rgb(255,255,255)`** | ★锚点 |
| `Dc7zOa_root`（聊天根） | 304x671 | `transparent` | **`rgb(255,255,255)`** | |
| `_tabHost_6nhg2_162` | 360x671 | `transparent` | **`rgb(255,255,255)`** | ← **就是 bug** |
| `_block_7gxqk_4`（大代码块） | 331x524 | `transparent` | `rgb(249,250,251)` | |

**`BynINW_frame` 原生也是 `rgb(255,255,255)`，与坏掉的面板一模一样！**
⇒ 任何"**原生不透明 ⇒ 就给回不透明**"的判据**会同时把壁纸通道变不透明** ⇒ 多层白叠 ⇒
**壁纸整层消失 = 直接复现 v1.32.6 事故**。
> **⇒ 铁律：容器该透明还是该有底，只能靠「结构/角色」判据，绝不能靠「原生颜色」。**

### 3.19.3 定型修法（三道护栏，全部实测验证）

```
var big      = (w>vw*0.5 && h>vh*0.5);
var isAnchor = cn.indexOf('BynINW_')>=0 || cn.indexOf('_2H3hWW_root')>=0;   // 护栏2
var isPanel  = 自身 absolute|fixed，或祖先 ≤8 层内有 absolute|fixed 且 ≥90%×90% 视口;  // 护栏1（结构判据）
var isVeil   = (e.id === 'dsh-theme-veil');                                  // 护栏3
var pm       = 原生色相（a0>=1 用 m；否则临时摘内联读原生、读完还原）;

if (isOv && (ovRole || !big))                       -> 浮层 0.96     // v1.32.11，一字不动
else if (big && isPanel && pm && !isAnchor && !isVeil) -> 面板 1.0   // ★ 新增（见 §3.19.4）
else if (big)                                       -> transparent  // ★ 通道仍全透
else if (!skipBg)                                   -> 0.45
```

**判据安全性实测**：`panelFlagged=10`、**`wouldChange = 1`**（恰好且仅有 `_tabHost`）；
`BynINW_frame` / `BynINW_centerCol` / `Dc7zOa_root` 的 `isPanel` **全为 `False`** ⇒ 行为逐字节不变。

**两个非显然但必需的细节**（不改就会失败）：
1. **幂等闸门必须给面板放行**：面板上一轮已被写成 `transparent`（`a0=0`），沿用原闸门
   `if(!isOv && a0<1) continue` 会**直接跳过** ⇒ **一次性固化**，永远修不回来；
2. **必须取"原生"色相**：`m`（computed）已是 `rgba(0,0,0,0)`，拿它当色相会写出**透明色**
   ⇒ 需**临时摘掉内联读原生**（读到 `rgb(255,255,255)`）再还原（`restoreOk=True`）。

### 3.19.4 alpha 最终值 = **`1.0`**（lead 裁定，**从 0.96 升**）

developer 先落地 **0.96**，并**如实报保留意见**（"仍可隐约辨认底层淡影"）。
**lead 亲自 `read_image` 看整页图**确认：面板已是实底、**三层层叠已消失**，
**但空白处仍能辨认底层聊天正文淡字**（`判据 + 一条命令 + 自测夹具 + 事故复盘` 等）
⇒ **触发预先定下的升级规则（"整页肉眼判若有任何可辨识透字 ⇒ 升 1.0"）**。

**升 1.0 的三条理由**：
1. **应用原生就是 `rgb(255,255,255)` 不透明纯白阅读页** ⇒ `1.0` 是**还原原生设计**，
   而 `0.96` 是**我们叠加的近似**；
2. **整页长文阅读面板 ≠ 菜单/浮层**：阅读面板的唯一职责是**长时间舒适阅读**；
   浮层是"短暂浮在内容上、需要一点空间线索" ⇒ **两者诉求不同，不必同档**；
3. **三道护栏与 alpha 取值正交** ⇒ 升 `1.0` **不改变任何安全性质**，红线仍由判据保证。

> **档位表（本轮定型）**：阅读面板 **1.0** ｜ 浮层 **0.96** ｜ 展开态侧栏 **0.92** ｜
> 普通面板/卡片/输入卡 **0.45** ｜ 大容器（壁纸通道）**`transparent`** ｜ veil **0.45**。

### 3.19.5 本轮新踩的两个**探针陷阱**（下轮别再交学费）

1. **`[class*='_tabHost']` 有 6 个匹配**（含 `0x0` 占位）⇒ `querySelector` 会拿到 `0x0` 那个，
   把"**面板其实开着**"误报成"**没打开**"。**必须扫全部匹配取最高**（与 v1.32.5 侧栏同类陷阱）。
2. **截图路径不能当第 3 个 argv 传**：`overlay-run.ps1` 只传 `(outJson, tag)`，第 3 个参数恒空
   ⇒ 截图**被静默跳过**，却得出"截不到图"的错误结论（v1.32.11 已这样误报过一次）。**路径必须硬编码。**

### 3.19.6 已知遗留（**登记，不在本轮修**）

| 项 | 内容 | 处置 |
|---|---|---|
| **聊天里的大代码块** | `_block_7gxqk_4 md-code-block`（`331x524`）**同样被抹成透明**、同样伤可读性，但**不是全屏定位面板** ⇒ 新判据不覆盖它 | **本轮不修**（不夹带扩大改动面）；① 探针加**常驻断言**；② 交接登记；③ **在给用户的汇报里显式点出**，由他决定是否下一轮处理 |
| 4px rim（v1.32.11 遗留） | `_surface_*` 每边外扩 4px，仍 `transparent`，整页不可见 | 保持不动（P3）|

## 3.20 v1.32.13 聊天里的大代码块透明：**危险判据的实测反例** + `innerBig` 判据（2026-10-15 02:2x–）

### 3.20.1 立案与目标

用户在接受 v1.32.12 真机验证后指示「**修吧**」⇒ 修上一轮**登记为已知遗留**的那一项：
**聊天正文里的大代码块 `_block_7gxqk_4` + `md-code-block`**（`331x524`，占视口 `91.8%×78.1%`，
**原生 `rgb(249,250,251)` 不透明浅灰**）。

### 3.20.2 🔴 **推翻 lead 任务书的前提**（本轮第二次"队友实测推翻 lead"）

| lead 任务书写 | **developer 实测** |
|---|---|
| 面板打开时 = **`0.45`** | **`transparent`（`alpha=0`）、内联 `transparent !important`** |

**算术核对**（视口 `360x671` ⇒ 阈值 `180/335.5`）：目标 `331x524` **两者皆过** ⇒ 落 `transparent` 分支 ✅。
**那 8 个 `0.45` 的块**（`233x182/163/125/144`、`331x182/87/296/144`）**高度都 `<335.5`** ⇒ 按设计走 `0.45`。
**lead 已独立核验** `cbr.json`(201 KB)/`cbd.json`(92 KB) **原始数据**，结论一致。

**⇒ 目标存在两种坏态，修法必须都治**：

| 坏态 | 成因 |
|---|---|
| **A. `transparent`（alpha=0）** | 全高时被 `apply()` 处理 ⇒ 落进大容器分支 |
| **B. `0.45` 定格** | **在"还矮"时被 `apply()` 处理过 ⇒ 拿到 `0.45`；之后长高仍被幂等闸门挡住 ⇒ 永久定格** |

> **⇒ 纪律再次生效：先取实测，再谈成因与数值。**（第一次是 v1.32.11 的分支顺序。）

### 3.20.3 🔴🔴 **本轮最值钱的一条：危险判据的实测反例**

**"给它加底"的机制是现成的**（v1.32.12 的 `nativeOpaque` 前置 + 原生色相）——
**缺的是"该不该给"的判据**。developer 验了 4 个候选，**实测 `wouldChange`**：

| 候选判据 | 谓词命中 | **wouldChange** | 安全性 |
|---|---|---|---|
| **`innerBig ≤ 2`** | 2 | **1** | ✅ **安全** |
| `md-code-block` 类名 token | 1 | 1 | ✅ 安全但**依赖类名** |
| `md-*` token | 1 | 1 | ✅ 同上 |
| ❌ **含 `pre`/`code` 后代** | **4** | **2** | **⛔ 危险 —— 打到 `Dc7zOa_root`** |

**为什么"含 `pre`/`code` 后代"是坏判据**：
```
Dc7zOa_root   304x671   native=rgb(255,255,255)   innerBig=41   ← 布局容器/聊天根
              hasPreDesc=True  hasCodeDesc=True   ← 整棵聊天树里含代码块 ⇒ 该判据为真
```
⇒ 它把**布局容器**一起命中 ⇒ `wouldChange` 变 **2** ⇒ **多层白叠 ⇒ 壁纸整层消失 = 直接复现 v1.32.6**。
> **⇒ 铁律：不能靠「含代码语义」（内容特征），要靠「是不是内容叶子」（结构特征）。**

### 3.20.4 lead 裁定（三问全批 + **一处判据收紧**）

**① 判据：只用 `innerBig ≤ 2`，不做"类名 OR"**（**lead 改了 developer 的建议**）：
1. **"OR 类名"是在增加一条脆弱路径** —— 与 developer **自己举的 v1.32.5 教训**（上游改 CSS-module 即失效）同源；
   `innerBig` **完全不依赖类名**，天然免疫改名；
2. **单路径更好验证**：`wouldChange=1` 是**单判据**下的实测结果；OR 后须重测 + 重跑五红线，**而本轮无证据表明需要这种冗余**；
3. **余量充足**：目标 `2` vs 容器 `41/42/70` ⇒ **20 倍余量**（不是"刚好卡住"）；
4. **失败方向应偏"漏修"而非"误修"**：万一将来某内容块 `innerBig>2` ⇒ 结果是**漏修**（用户仍见透），
   **不是误修**（壁纸消失）。**本仓漏修可再开一轮，误修等于复现 v1.32.6** ⇒ **宁可漏，不可误**。
（`md-code-block` 类名只作**探针诊断输出**，**不进分支**。）

**② alpha = `1.0`** ✅：它是**内容**（读者要长时间看代码）；且**应用原生就是不透明** ⇒ **`1.0` 是还原原生**，与 v1.32.12 阅读面板同构。

**③ 那 8 个小代码块（`0.45`）确认不动** ✅：**高度未过阈值 ⇒ 按设计走 `0.45`**，属**正常行为**
（登记为**既定行为**，**不记为遗留缺陷**）。要把它们也变实底需**另一条更宽的判据**，**风险更高、收益无证据**。

### 3.20.5 定型修法（三道护栏一字不动，新增**一条互斥分支**）

```
if (isOv && (ovRole || !big))                        -> 浮层 0.96        （v1.32.11，不动）
else if (big && isPanel && pm)                       -> 阅读面板 1.0     （v1.32.12，不动）
else if (big && !isAnchor && pm && innerBig<=2)      -> 内容块 1.0       ★ 新增
else if (big)                                        -> transparent      （通道，红线不动）
else if (!skipBg)                                    -> 0.45
```
**`innerBig`** = **后代中"自身也超过 50%×50% 视口"的元素个数**（本质："这层里面还套着几层大容器"）。

**两个必做细节**：
1. **放行幂等闸门**（治坏态 B，否则**永远修不回来**）：
   ```js
   if(!isOv && !(big&&isPanel) && !(big && !isAnchor && <能取到原生色相>) && a0<1) continue;
   ```
2. **A/B 两态都要能取到 `pm`**（`transparent` 与 `0.45` **都走"摘内联读原生再还原"**）。

**代价控制**：`innerBig` 与"剥内联读原生"**只在 `big && !isAnchor` 成立时才做**（先廉价后昂贵）。

**实测分离度**（`wouldChange=1`，恰好且仅有目标）：
```
CHANGE: _block_7gxqk_4 md-code-block _card_7gxqk_107  331x524
        inline=transparent  computed=rgba(0,0,0,0)  native=rgb(249,250,251)  innerBig=2
锚点命中 0；BynINW_frame/centerCol/Dc7zOa_root 均不在改动集；关面板态零变化
```

### 3.20.6 五红线（改完必须**实测**，不许只推理）

| 红线 | 为何安全 | 要求 |
|---|---|---|
| **v1.32.6 壁纸通道** | 三容器 `innerBig = 70/42/41` ⇒ 进不了 `≤2`；前两者另有 `isAnchor` 排除 | **实测**四通道仍 `rgba(0,0,0,0)` ＋ **整页**壁纸仍透出 |
| **v1.32.12 阅读面板** | `_tabHost` 已在**前一条** `isPanel` 分支处理，新分支在其后**互斥** | **实测**仍 `1.0` |
| **v1.32.11 浮层** | 浮层分支仍**最前**、`role` 豁免一字不动 | **实测**真菜单仍 `0.96` |
| **veil** | developer 推理"原生是 `transparent` ⇒ `pm=null` ⇒ 落回原分支" | ⚠️ **必须实测确认，不许靠推理** |
| **v1.32.5 侧栏 / 零误伤** | `_2H3hWW_root` 宽 `56<180`、`RlGAzG_card` `h=98<335.5` ⇒ 都不是 big 容器 | **实测**仍 `0.92/0.45`、`0.45` |

### 3.20.7 本轮的元教训（**两条，都可复用**）

1. **"语义特征"≠"结构特征"**：`pre`/`code` 是**语义**（内容里有没有代码），
   而**布局容器会因为"整棵树里含代码"而同样为真** ⇒ **必须用"这一层里还套着几层大容器"（`innerBig`）这种纯结构量**。
2. **判据的失败方向要选"安全侧"**：面对不确定，**宁可漏修（用户仍见透、可再开一轮），不可误修（壁纸消失、复现事故）**。

### 3.20.8 本轮环境注意

- **会话模型变为 `qwen3.8-flash-next-abl-iq3_s`**（本地引擎）；v1.32.11/12 是 `Deepseek-V4.1-Flash`。
  **若队友异常先怀疑引擎** —— `HANDOVER` §5.4.1 记过：`/health` 返回 `ok` **是骗人的**
  （引擎可能"活着但无法服务请求"，prefill 不足 ⇒ 请求挂 300s 到 `idle timeout`）。
- **宿主进程重启过 2 次**（`DshRestartResume` 自动唤醒）⇒ **续跑纪律**：先读进度文件 + 任务板、
  **队友在飞探针在 `tmp/` 是资产**（唤醒时让它先读自己上次的文件）、**lead 已提交的产物不重写只续写**、
  **产物边写边落盘**（重启清环境变量与后台任务，但磁盘不丢）。

### 3.20.9 🔴 本轮**新发现**：`Dc7zOa_root` 存在约 **1.5 秒「不透明白」窗口**（2026-10-15 02:5x）

**数据**（`qa-dcroot-settle.mjs` → `tmp/settle-report.json`，**lead 独立读原始时间线**）：

| 时刻(ms) | `dcRoot.bg` | `alpha` | **`inline`** | `touched` | `transparentCount` |
|---|---|---|---|---|---|
| 2987 / 3498 | `rgb(255,255,255)` | 1 | `rgb(255,255,255)` | 8 | 1 |
| **4191** | `rgba(0,0,0,0)` | **0** | `transparent` | 32 | 8 | ← 探针记的 `settledAtMs` |
| **4712 / 5228 / 5748 / 6265** | `rgb(255,255,255)` | **1** | **`""`（空！）** | 31 | 7 | ⚠️ **内联被抹掉** |
| **6773 / 7288** | `rgba(0,0,0,0)` | 0 | `transparent` | 32 | 8 | ✅ 恢复 |

**`settledRepeats` = 连续 5 次全 `rgba(0,0,0,0)`** ⇒ **最终稳定** ✅；`hashStable=true`；`shellAlive=true`。

**机制判读**：`inline` 由 `transparent` 变成 **`""`（空）** ⇒ **我们的内联被抹掉**，
而 `Dc7zOa_root` **原生就是 `rgb(255,255,255)`** ⇒ 该窗口内**显示为不透明白**。
最可能：**页面 React 重渲染替换了节点**（新节点无我们的内联）⇒ `MutationObserver`（去抖 400ms）**重新注入**。

**lead 裁定：不阻塞本轮发布，但必须登记 + 量化**：
1. **不阻塞**：最终态正确（5/5）；窗口在**页面加载初期**；**用户原始投诉已解决且 5/5 恒定**；
2. **强证据"非本轮引入"**：本轮改动**未触碰 `Dc7zOa_root` 任何分支**（`innerBig` 只对新分支生效，
   而 `dcRoot` 的 **`innerBig=41` 进不了 `≤2`**）⇒ 该窗口是**注入时序的固有性质**；
3. **要求 tester 量化**：窗口**是否用户可感知**、**持续多久**、**是否只在首次加载**；
   **并做对照**（关闭新判据 vs 开启，`dcRoot` 时间线是否一致）⇒ 若一致 ⇒ **既有遗留（非本轮回归）**。
4. **已登记进跨轮未决**（§4）。

### 3.20.10 本轮固化的 4 条可复用纪律（**都在 README/TESTER 里落地**）

1. **语义特征 ≠ 结构特征**（§3.20.3）：判据只能用「结构量」（`innerBig`），
   不能用「含 `pre`/`code`」这类**语义特征**（布局容器会因"整棵树含代码"而为真）。
2. **判据失败方向要选安全侧**：**宁可漏修**（可再开一轮），**不可误修**（复现 v1.32.6）。
3. **测"注入后的样式"必须锁定"注入 settle 之后"**：判据是 **`inline` 已被写入**（`inline=""` = 注入未生效）；
   ⇒ 报告"某元素值"时**必须同时报 `inline`**。
4. **"settle"≠"读到一个正确值"**：必须**连续采样确认稳定**（`settledRepeats` 是好做法）。

### 3.20.11 openspec 归档顺序风险（**登记，非本轮阻塞**）

三个 change **都未 `archive`**：`app-overlay-opacity`(11 场景) / `app-doc-panel-opacity`(14) / **本轮(17)**。
**`archive` 是用 delta 覆盖主 spec** ⇒ **归档顺序不对会静默挤掉先归档者的新增场景**
（与两次 `载荷缺字段` 事故同源）。
⇒ **归档必须由旧到新**；或每轮 delta **携带全部 pending 前序场景**（本轮未携带 v1.32.12 的 3 条）。

### 3.20.12 v1.32.13 QA 结论（**PASS-with-findings**，2026-10-15 02:57）

**报告**：[QA-ROUND-v1.32.13.md](F:\work\work_dsh\dsh-push\verify\QA-ROUND-v1.32.13.md)（25,439 B）

| 用例 | 断言 | 实测 | 结论 |
|---|---|---|---|
| **QA-C14** 大代码块 alpha | = 1.0（保留原生色相） | **1（5/5）**、`rgb(249,250,251)`、inline `important`、native `restoreOk=True` | ✅ PASS |
| **QA-C14b** 整页肉眼判"代码不再透底" | 无透字 | 行内 code 块**浅灰实底、文字锐利**、底层正文不可见 | ✅ PASS（**主判据**）|
| **QA-C15** 9 个矮块保持 0.45 | 全 0.45 | **9/9 = 0.45**（高度 87–296 全 `<335.5`）| ✅ PASS |
| **QA-A31** 多代码块 + 阈值两侧（**新对抗**） | 大块 1 / 矮块 0.45 | `bigAlphas=[1]`、`smallAlphas=[0.45]`（1+9）| ✅ PASS |
| **QA-A32** 注入 vs 重渲染竞态（**新对抗**） | 无瞬时露白 | **命中 ≈2s 原生白窗口**（截图实锤）| ⚠️ **P2 FINDING-1** |
| 五红线（`QA-P12`/`QA-C13`/`QA-P11`/`QA-A29`/`QA-P13`）| — | 全绿（**veil 0.45** 10+ 次读数、实测量非推理；`_tabHost` 1.0；真菜单 0.96；card 0.45；侧栏 0.92/0.45）| ✅ PASS |

**版本指纹**：`hashStable = true`（4 个探针各自前后两次读，全部 == **`43f2f64e…`**）✅
**未覆盖**：U-1（静止纯聊天 + 大块同屏组合）、U-2（`table`/`blockquote` 仍 transparent，本轮范围外）、
U-3（代码块横滚"无需滚"）、U-4（命中区几何"未涉及"）、U-5（整轮全量）。

### 3.20.13 🔴 FINDING-1 [P2]：`Dc7zOa_root` 瞬时"原生白"窗口 —— **lead 已开 task-14 追查**

**现象**：`Dc7zOa_root`（聊天根，`304x671`，**原生 `rgb(255,255,255)`**）存在 **≈2s 瞬时白窗口**
（`inline` 被 React 换节点抹掉 ⇒ 显示原生白 ⇒ **壁纸被盖**），有**截图实锤**
（`qa-C14-dcroot-nativewhite-1.png`，341,694 B），之后 `MutationObserver`（去抖 400ms）**自愈**。
**settle 后 5/5 恒为 `rgba(0,0,0,0)`** ⇒ **不是持久性 v1.32.6 回归**。

**lead 的疑点（**task-14 的唯一动因**）**：tester 时间线 `t=2987ms` 的 `Dc7zOa_root.inline = rgb(255,255,255)`
（**带值、非空**）—— 若那是**页面自带内联** ⇒ 注入未及 ⇒ 与本轮无关；
**若是我们写的白** ⇒ **`isCB` 曾命中过 `Dc7zOa_root`** ⇒ **属本轮引入**。

**为什么可能命中**：`innerBig` 是**运行时测量**（后代中 `>50%×50%` 视口的元素数）。
**首屏 / 局部渲染 / 流式生成中后代还没撑开 ⇒ `innerBig` 可能临时 ≤2** ⇒ `isCB` 命中聊天根
⇒ 按 `pm = 原生 rgb(255,255,255)` **写出不透明白** ⇒ **盖住壁纸**。**只有本轮的 `isCB` 分支能写出白**
（`isPanel` 不命中它）。⇒ **不能排除"本轮引入"**。

**⇒ 处置**：**发布暂停**；已开 **task-14**（三项判据：`innerBig` 时间演化 / `isCB` 是否命中过 /
**决定性对照实验**：临时关掉 `isCB` 看白色窗口是否消失）。
**无论对照结果如何，都要做这道防御**（遵"宁可漏修、不可误修"）：
**给 `isCB` 加显式排除 —— `Dc7zOa_root` / `BynINW_*` / `_2H3hWW_root` 一律不得进 `isCB`**
（代价极小：内容块不会是聊天根 ⇒ `wouldChange` 仍应是那 1 个代码块）。

### 3.20.14 本轮新对抗的两个用例（**已沉淀**）

- **`QA-A31` 多代码块同屏 + 阈值两侧分流**：同屏 **10 个** `md-code-block`，只有 1 个过阈值。
  抓的是"**判据会不会一刀切**"（把 9 个矮块一起提亮 / 或漏掉那 1 个大块）⇒ 实测**精确分流**。
- **`QA-A32` 注入 vs 重渲染竞态**（**抓到真缺陷**）：注入是**一次性写内联**，而页面是 **React 应用会换节点**
  ⇒ 新节点不带内联 ⇒ 在下次 `apply()` 前显示**原生色**；若原生不透明（`Dc7zOa_root`）⇒ **该窗口盖住壁纸**。
  **这是"注入类改动"的通用风险，本库此前无用例** ⇒ 已沉淀。

### 3.20.15 v1.32.14：FINDING-1 追查闭合 + **lead 直接接手落地**（2026-10-15 03:0x）

#### 追查结论：**FINDING-1 属本轮引入**（我先前的判断被推翻，如实记录）

| 我的先前说法 | 实测/裁定 |
|---|---|
| "与 `isCB` 无关，属注入时序的固有性质" | ❌ **被推翻**。**只有本轮的 `isCB` 分支能写出白**（`isPanel` 不命中 `Dc7zOa_root`） |
| 依据："panel-open 实测 `innerBig=41`，进不了 `≤2`" | ⚠️ **只覆盖稳定态**；该判据是**运行时量**，**过渡态会失真** |

**根因闭合**：`isCB` 依赖 `innerBig`（后代中 `>50%×50%` 视口的元素数）——
**首屏 / 局部重渲染 / 流式生成中后代尚未撑开 ⇒ `innerBig` 临时 ≤2** ⇒ 命中 `Dc7zOa_root`
（**原生 `rgb(255,255,255)`**）⇒ 按 `pm` 写出 `rgb(255,255,255)` ⇒
**聊天根在 84%×100% 面积上变不透明白 ≈2s** ⇒ **壁纸被盖** ⇒ `MutationObserver` 自愈。
**与 tester 观察到的两个相位完全吻合**（`t=2987ms` `inline=rgb(255,255,255)`＝**注入写的白**；
`t=4712ms` `inline=''`＝**React 换节点抹掉内联** ⇒ 显示**原生**白）。
> **⇒ tester 的 §7.3 判读（"注入自己把它写成了不透明白"）成立。**
> **⇒ 我先前据此断言"非本轮引入"是错的** —— 又一次"**先取实测、再下结论**"的教训。

#### 落地（`083de4f`，**developer 引擎侧连续失败 ⇒ lead 直接接手**）

`task-14` 派给 developer 后其子会话**连续 3 次失败**（`failed before it finished`，引擎侧）。
**因该任务是阻塞发布的唯一项、且我已预先裁定"无论对照实验结果如何都要加这道防御"** ⇒ **lead 直接落地**。

```js
"var isAnchor=cn.indexOf('BynINW_')>=0||" +
"cn.indexOf('_2H3hWW_root')>=0||" +
"cn.indexOf('Dc7zOa_root')>=0;" +        // ★ v1.32.14 新增
```
**一处改动同时封住两条路径**（`isAnchor` 是「取原生色相回写」与 `isCB` 的**共用闸门**）。
**版本三处 → `1.32.14` / code `80`**；openspec 增补场景 `布局容器 MUST NOT 被写入不透明底（v1.32.14 追补）`；
检查器 **exit 0**（3 baseline kept, 15 in delta；delta 共 **18** 场景）。

#### 构建 / 装机 / 冻结（**四方对齐 + DEX 校验**）

| 来源 | sha256 |
|---|---|
| vm1 构建产物（`clean assembleDebug`，**`23 executed`** = 真构建） | **`2850a0d3…`** |
| 台式机回传（独立复算） | **`2850A0D3…`** MATCH |
| 笔电 `G:\Android\dsh-push.apk`（`10,993,088 B`，笔电本地复算） | **`2850A0D3…`** |
| 设备 `pm path` → `sha256sum base.apk` | **`2850a0d3…`** |

**DEX**：`Dc7zOa_root`=1（**新增排除确在字节码**）/ `isAnchor`=1 / `innerBig`=1 / `isCB`=1 / `BynINW_`=2 / veil=1。
**装机**：`adb root` → `whoami=root` → `install -r` = **`Success`** → `dumpsys` = **`1.32.14 / 80`** ✅

#### 待验（**task-15**，已放行 tester）

① **★ FINDING-1 复测**（`qa-dcroot-transient.mjs` ≥3 轮）⇒ **白色窗口是否消失**（**唯一判据**）；
② `wouldChange` 复跑 ⇒ **期望仍 = 1**；③ 大块仍 `1.0` / 矮块仍 `0.45` / `_tabHost` `1.0` / 五红线；
④ 整页截图确认壁纸透出；⑤ 哈希夹逼 + ≥5 次采样。
**⇒ ① 通过之前，发布继续暂停。**

### 3.20.16 本轮固化的 **5+1 条可复用纪律**（README / TESTER / skill 三处均已落地）

1. **语义特征 ≠ 结构特征**（§3.20.3）：判据用「结构量」（`innerBig`），**禁用**"含 `pre`/`code`"类语义特征。
2. **判据失败方向选安全侧**：**宁可漏修**（可再开一轮），**不可误修**（复现 v1.32.6）。
3. **测"注入后的样式"必须锁定 settle 之后**：判据是 **`inline` 已被写入**；`inline=''` = 注入未生效。
4. **"settle" ≠ "读到正确值"**：必须**连续采样确认稳定**（`settledRepeats` 连续 5 次）。
5. **「稳定态测量」≠「动态态安全」**（§3.20.15）：**阈值余量不构成保护**；
   凡判据依赖**运行时测量值**，必须另测**过渡态**，并对关键容器**加显式排除**。
6. **注入 vs 框架换节点**：注入**一次性写内联**，而 React **换节点会抹掉内联** ⇒
   **过渡期缺陷只在过渡期可见**（`QA-A32` 就是这么抓到的）。

### 3.20.17 🔧 本轮基础设施事件：**模拟器进程消失 + 恢复 SOP**（2026-10-15 03:06–03:11）

| 时刻 | 事件 |
|---|---|
| `03:06:50` | 自愈日志记 `already healthy ON THE REAL GPU (boot_completed=1) -> nothing to do` ＋ `=== emu-selfheal end ===` |
| `03:0x`（随后） | **模拟器进程消失**：`adb devices` 空、笔电 `qemu*` 计数 **`0`**、选择器仍 `host` |
| `03:11:10` | 下发并执行**真 GPU 冷启** ⇒ `rung 1 host-gpu` ⇒ `boot_completed=1 after 24s` ⇒ **`RESULT: host-GPU ladder OK in 24s`** |
| `03:11:36` | **`VERDICT: PASS - real GPU, booted, geometry asserted`**（`qemu pid=32804 -gpu host`）|
| `03:12` | **实测设备已装 `1.32.14` / code `80`、`base.apk sha256 = 2850a0d3…`（= 冻结值）** ⇒ **无需重装** |

**判据（三件同时成立 ⇒ "不是自愈杀掉的，是进程自己没了"）**：
① `adb devices` 空；② 笔电 `qemu*` 计数 `0`；③ `emu-ladder.gpu` 仍 `host` ＋ 自愈日志尾部是
`already healthy ON THE REAL GPU -> nothing to do`（**自愈 kill 会记 `VIOLATION`**）。

**恢复 SOP（三步，⛔ 不能在台式机跑 —— `G:\Android` 只在笔电存在）**：
1. `scp verify\emu-coldstart-real-gpu.ps1 user@<tailnet-laptop>:G:/Android/`
2. `ssh … "powershell -NoProfile -ExecutionPolicy Bypass -File G:\Android\emu-coldstart-real-gpu.ps1 -Kill"`
3. **判据 = 脚本自己打印 `VERDICT: PASS - real GPU, booted, geometry asserted`**
   （脚本内已断言 `-gpu host` ＋ 渲染器含 **NVIDIA** ＋ `1440x3168@640`）⇒ **fail-closed，可放心信**。

**⚠️ 硬事实**：
- 脚本**依赖 `G:\Android\emu-selfheal.cmd`**（"self-heal ladder 是权威启动器"）⇒ **缺失即 fail-closed**
  （在台式机跑会先报 `DirectoryNotFoundException: G:\Android\emu-ladder.gpu`，**那是"跑错机器"的信号**）；
- **⛔ 禁用 `dsh-emu-sw`**（硬编码 swiftshader = **CPU 档**，**用户明令禁止 CPU 渲染**，风扇噪音）；
- **模拟器重启不会卸载 App** ⇒ 本轮实测已装版本与 `base.apk sha256` **均未变** ⇒ **无需重装**（省一轮装机）；
- **已沉淀进 skill** `dsh-push-app-dev`（§2 硬事实表新增一行，commit `eddc1cc`，已推送）。

### 3.20.18 ✅ v1.32.14 QA 结论：**PASS**（FINDING-1 已修，2026-10-15 03:15）

**报告**：[QA-ROUND-v1.32.14.md](F:\work\work_dsh\dsh-push\verify\QA-ROUND-v1.32.14.md)（15,374 B）

| 用例 | 断言 | 实测 | 结论 |
|---|---|---|---|
| **QA-A32 复验**（**FINDING-1**）| 白色窗口消失（命中 0）| **0 / 0 / 0（3 轮）**；**改前 = 2 次/轮**（**阳性对照**）| ✅ **PASS** |
| **QA-C16**（**新**）`wouldChange` | 面板分支未被削弱 | **2** = `_tabHost`(1.0) **+ 大代码块**(1.0)（**均正当**）；四锚点全 `rgba(0,0,0,0)` | ✅ PASS |
| QA-C14 大代码块 | `1.0` | **1（5/5）**、`rgb(249,250,251)` | ✅ PASS |
| QA-C15 矮块 9 个 | `0.45` | **`0.45`（9/9）** | ✅ PASS |
| QA-P12 壁纸通道 | 四通道 0 + 壁纸透出 | 全 `rgba(0,0,0,0)`（开/关两态）＋ 整页图透出 | ✅ PASS |
| QA-C13 `_tabHost` | `1.0` | **1** | ✅ PASS |
| QA-P11 浮层 / QA-A29 | `0.96` / veil `0.45` / card `0.45` | **0.96**（25 项）/**veil 实测 0.45**/**card 0.45** | ✅ PASS |
| QA-P13 侧栏 | `0.92`/`0.45` | **`0.92`/`0.45`** | ✅ PASS |
| 版本指纹 | 哈希夹逼 + ≥5 采样 | **8 次读数全同值**、`hashStable=true`、5 轮 | ✅ PASS |

**最终判定 `PASS`**，**无 P0/P1/P2**（上一轮的 P2 已消除）。

#### ✅ **FINDING-1 关闭的关键证据（两条，缺一不可）**

1. **零命中 + 阳性对照**：同探针 `qa-dcroot-transient.mjs`（220 次轮询 120ms + 滚动扰动）
   **改前 2 次/轮 → 改后 3 轮全 0** ⇒ **"0 次"是可判读结论，不是探针失灵**；
2. **settle 时间线不再有"注入写的白"**：v1.32.13 `t=2987ms` 读到 **`inline=rgb(255,255,255)`（带值）**；
   v1.32.14 `t=3147ms` 读到 **`inline=''`（空）** ⇒ **原生态、非我们所写**；
   此后 `SETTLED_REPEATS [0,0,0,0,0]` 连续 5 次透明。

#### ⚠️ tester 对 lead 的一处**如实更正**（**正确，我采纳**）

lead 在 task-15 写"`wouldChange` 期望仍 = **1**"；**实测 = 2**（面板打开态）。
**差异解释**：多出的那 1 个是 **`_block_7gxqk_4` 大代码块** ——
它是 **v1.32.13 已批准的正当修复**（`QA-C14`），**不是新增误伤** ⇒ **"面板那一条"仍是 1**。
**⇒ 结论不变（PASS），但我的期望值写错了**；已在本文件与 `task-15` 记录更正。

#### 未覆盖（如实登记，**下轮不得当已验**）

`U-1` 静止纯聊天 + 大块同屏的逐帧锁定｜`U-2` `table`/`blockquote` 仍 `transparent`（范围外）｜
`U-3` 代码块横向滚动（只测到"无需横滚"）｜`U-4` 命中区几何（本轮未动尺寸 ⇒ 未涉及）｜
`U-5` 整轮全量（留体验轮）｜**`U-6` 设备在 `03:06:50` 后消失（无 `VIOLATION` 行）** ⇒
已由 lead 冷启恢复、**sha/版本未变、全部探针重跑**，**不影响本轮结论**，但**根因未查明**（建议留意是否复现）。

### 3.20.19 发布（2026-10-15 03:1x）

`verify\dsh-app-verify.ps1 -Deploy -DeployNote "v1.32.14 聊天大代码块透明修复 + 布局容器显式排除(修 FINDING-1 瞬时露白)"`
⇒ **结果待回填**（期望 `SUMMARY: 9/9`）。

### 3.20.19 ✅ 发布完成：**`SUMMARY: 9/9 passed`**（2026-10-15 03:16–03:17）

```
verify\dsh-app-verify.ps1 -Deploy -DeployNote "v1.32.14 聊天大代码块透明修复 + 布局容器显式排除(修 FINDING-1 瞬时露白)"
LOG:   C:\Temp\dsh-verify\verify-20261015-031646.log
SUMMARY: 9/9 passed
```
| 步骤 | 结果 |
|---|---|
| `build-vm1` | ✅ `apk 10993088 bytes`（`10s`）|
| `fetch-apk` / `push-apk` / `drive` | ✅ |
| `emulator-up` | ✅ `serial=emulator-5554 api=36` |
| `install` | ✅ `Performing Streamed Install \| Success` |
| `push-received` / `mid-unique` / `entry-unread` | ✅ `PUSH_HTTP=200 BODY=auto-verify …`、`distinct mids: 465906295` |
| `screenshot` | ✅ `C:\Temp\dsh-verify\verify-031701.png` |
| **`deploy`** | ✅ `https://ntfy.cpyh.xyz/dl/dsh-push.apk?v=80` |
| `update-notify` | ✅ `id: qgCcmpuMrvKX` |

#### ✅ 线上产物核验（lead 独立实测）

| 项 | 值 |
|---|---|
| `curl ?v=80` | **`http=200 size=10,993,088`** |
| **线上 sha256** | **`2850A0D3D345C7619DB9394993232147380E092356CF979C11159C5FF96F5B9D`** |
| 冻结 sha256 | 同值 ⇒ **逐字节一致** ✅ |

**⇒ v1.32.14 已上线。** 用户原始投诉（聊天里的大代码块透明、代码文字透出底层正文）**已修复**；
且**上一轮上线前抓到的 FINDING-1（瞬时露白）已在本版一并修掉**（不是带病发布）。

### 3.20.20 本轮闭环总结（v1.32.12 → v1.32.14）

| 轮 | 问题 | 结果 |
|---|---|---|
| v1.32.12 | 文档预览面板透明 | ✅ 已发布，用户回执**「已经安装最新版，验证通过」** |
| v1.32.13 | **聊天里的大代码块透明**（用户「修吧」）| QA **PASS-with-findings**，抓出 **FINDING-1[P2]** |
| **v1.32.14** | **修 FINDING-1**（布局容器被瞬时写成不透明白 ⇒ 盖住壁纸）| ✅ **QA PASS + 发布 `9/9` + 线上哈希一致** |

**⇒ 全程没有把已知缺陷带进发布版**：v1.32.13 的 QA 抓到 P2 ⇒ **lead 追查确认属本轮引入** ⇒
**当轮修掉、复验通过后才发布**（v1.32.14）。**这正是"QA 前置 + 不放过 P2"的价值实证。**

**⏭ 下轮第一件事**：
1. **等用户真机回执**（`?v=80` 已上线，更新通知 `id: qgCcmpuMrvKX`）；
2. **开源镜像同步**：`verify\export-public.ps1 -Msg "…"`（**在所有文档提交后做**）；
3. **若用户报告壁纸偶发消失** ⇒ 优先查 **`U-6`**（设备曾无故消失）+ **注入 vs 重渲染竞态**的其它层
   （`QA-A32` 已是常驻用例；本轮只修了 `Dc7zOa_root`，**其它原生不透明的容器是否同类风险未逐一验证**）。

### 3.20.21 🔴 开源同步时发现**真实 IP 泄漏**（既有事故，本轮已修 + 加固）— 2026-10-15 03:2x

#### 事故

本轮 `export-public.ps1` 同步后，我用**全文件扫描**（不限扩展名）复查公开镜像，发现：

```
dsh-push-public: verify/vm1-dshnet-check.sh:37: PUBLIC_HOST="<tailnet-vm1>"
```

**⇒ 真实的 vm1 内网 IP 泄漏到了公开仓库**（GitHub `thiscp/dsh-push` + Gitee `<user>one/pub-dsh-push`）。
**起始点**：`db65c51`（"sync from private: emulator GPU verdict gate + …"）⇒ **已泄漏多个版本**，
非本轮引入（`0f1ce6b` 上也存在）。

#### 根因（**静默失效**，两层都漏）

`export-public.ps1` 的清洗与闸门**都用扩展名白名单**：
```powershell
$exts = "*.md","*.ps1","*.py","*.mjs","*.json","*.conf","*.service","*.txt","*.kt","*.xml"
```
**`.sh` 不在白名单里** ⇒ **清洗跳过它**、**闸门也跳过它** ⇒
**闸门照样打印 `exported to GitHub + Gitee public`、退出码 0**（**看起来一切正常**）。

> **⇒ 这是本仓"命令成功 ≠ 真的做了活"的又一实例**：
> **安全闸门的"通过"必须建立在"覆盖面正确"之上** —— 覆盖面错了，闸门越"成功"越危险。

#### 修法（`fde4464`，判据从白名单改为**二进制黑名单**）

1. **扫描对象 = 所有非二进制文本文件**（`$binExt` 黑名单：`png/jpg/jpeg/gif/webp/ico/bmp/apk/jar/
   keystore/jks/so/dex/zip/gz/tgz/tar/7z/pdf/woff*/ttf/otf/mp3/mp4/wav/exe/dll/bin/pyc/class`）⇒
   **不再可能"漏掉没人想起的扩展名"**；
2. **闸门扫"与清洗完全同一批文件"**（原闸门比清洗更窄 —— **这正是 `.sh` 漏网的原因**）；
3. **闸门补上 `<lan-laptop>` / `<vm-lan>` / `<vm-lan>`**（原先只挡 `<lan-laptop>`，
   而 `$map` 里三条 LAN 值**本来就在清洗表里却没有对应闸门项** ⇒ 同样是"闸门窄于清洗"）；
4. **打印覆盖面**：`scrub/gate scope: 339 text file(s) (binary denylist: 31 ext)` ⇒ **可人工确认**。

#### 验证（三步，全部 lead 独立执行）

| 步骤 | 结果 |
|---|---|
| `-DryRun` 自证 | ✅ 通过：`<tailnet-vm1> x24` / `<tailnet-laptop> x39` / `<tailnet-windows> x30` / `<tailnet-work> x7` / `<tailnet-relay> x2` / 三条 LAN 值 全被替换；闸门通过；**未触碰公开目录、未推送** |
| 重跑同步 | ✅ `scrub/gate scope: 339 text file(s)`；提交 `219caf8`；`exported to GitHub + Gitee public` |
| **公开镜像全文件扫描** | ✅ **命中 `0`**（不限扩展名、全 `git ls-files`）；`vm1-dshnet-check.sh:37` 现为 `PUBLIC_HOST="<tailnet-vm1>"` |
| 远端落地 | ✅ `local == origin/master == gitee/master == 219caf8`，`dirty=0` |

#### 固化的纪律（**已写进 README + skill**）

1. **脱敏覆盖面 MUST NOT 用扩展名白名单** —— 一定会漏掉"没人想起要加"的扩展名；
   用**二进制黑名单**（默认扫一切文本）；
2. **安全闸门的扫描集 MUST 等于（或宽于）清洗集** —— **闸门比清洗窄 = 静默失效**；
3. **每次同步后 MUST 独立复查一次公开镜像**（**别只信脚本自己打印的 `exported`**）——
   本轮就是这样抓到已存在多个版本的泄漏；
4. **同步前先 `-DryRun` 自证**（它打印替换计数且不推送）。

### 3.20.22 收官状态（2026-10-15 03:2x）

| 项 | 值 |
|---|---|
| 私有仓 | **`dbdbde9`**（工作树干净，已推送 origin/master） |
| **公开镜像（最终）** | GitHub `thiscp/dsh-push` + Gitee `<user>one/pub-dsh-push` **均已落地**、**工作树干净**｜**判据（不随每次 export 变化的那个）：对公开仓 `git ls-files` 的「全部文件」跑个人值正则 ⇒ `0` 命中** ✅｜`versionName=1.32.14` / `versionCode=80`｜⚠️ **该仓 commit 哈希每次 `export-public.ps1` 都会推进**（本文件自身也被同步过去），**所以别在此处钉哈希，钉"0 命中 + dirty=0"这两个不变量** |
| 线上 APK | `https://ntfy.cpyh.xyz/dl/dsh-push.apk?v=80`、**`http=200`、`size=10,993,088`、`sha256 = 2850A0D3…`（= 冻结值）** |
| 发布 | ✅ **`SUMMARY: 9/9 passed`**（`LOG: C:\Temp\dsh-verify\verify-20261015-031646.log`）｜更新通知 `id: qgCcmpuMrvKX` |
| QA | ✅ **PASS**（`QA-ROUND-v1.32.14.md`）｜**FINDING-1 已修**（白窗 3 轮零命中 + 阳性对照） |
| 用例库 | C 组 **15**（新增 `QA-C16`）｜A 组 **27**（`QA-A32` 已补复验结论） |
| skill | `dsh-push-app-dev` **`9484f70`**（含本轮 3 条硬事实：模拟器恢复 SOP / 脱敏复查纪律 / 稳态≠动态态等） |
| **待用户** | **真机回执**（`?v=80` 已上线，更新通知已推） |

**⇒ 本轮（用户「修吧」⇒ 聊天大代码块透明）已闭环：需求修复 + 上线前抓到的 P2 一并修掉 + 发布 9/9 + 开源同步（并顺带修掉一个存在多个版本的真实 IP 泄漏）。**

### 3.20.23 🔴 事故（2026-10-15 08:2x）：**`odys` 网关 413 ⇒ 成员反复失败**（**非** App 侧问题）

**报告**：[INCIDENT-2026-10-15-odys-413-request-too-large.md](F:\work\work_dsh\dsh-push\verify\INCIDENT-2026-10-15-odys-413-request-too-large.md)（14,713 B）

**触发**：用户看成员面板觉得"状态不太对"，真机截图显示本轮失败 + **`413 INVALID_REQUEST`**、
错误页正文 **`nginx/1.18.0 (Ubuntu)`**。

**结论：成员没坏。**

1. **根因**：请求路由到 **`odys`（`https://api.odys.work`）**，**该网关 nginx 有 ≈8 MiB 请求体上限** ⇒ 413。
   **三条互相印证的铁证**：
   - **413 页正文含 `/odys-cockpit/user-display.js?v=20261014a`** —— **odys 自己的前端资源路径**（上游自报名）；
     且 `nginx/1.18.0 (Ubuntu)` 在**本机全部路由里唯一命中 odys**
     （`aiaaa`=`nginx/1.22.1`、`goopencode`/`dpclub`=`cloudflare`、`strata-local`=`BaseHTTP/Python`）；
   - **主动阈值扫描**：`6MB/7MB → 401`（已穿过 nginx）、**`8MB → 413`**；
   - **失败子会话 `a086a3d5` 的 provider 计数**：`"provider":"odys"` **1123** vs `strata-local` **1**。
   **跨会话扫描 25 个转写**：`413 Request Entity Too Large` **全库只出现在 3 个会话**，全是**重度 odys** 会话
   （odys 计数 1123–3002）；但 **odys 计数高 ≠ 必然 413**（`a0d88e51` odys=1463 而 413=0）
   ⇒ **触发条件是"body 越过 8 MiB"，不是"用了 odys"**。
2. **成员"状态不对" = 宿主重启后成员被重建 + 无在飞回合** ⇒ 面板 `inactive`、模型回落本地模型。
   **设计行为**（成员模型 spawn 时定死、之后无工具可改），**不是故障**；**任务板不受影响**（task-12…15 仍 `completed`）。

**⇒ 处置**：**P0 长上下文会话/子智能体避开 `odys`**；P1 若留 `odys` 只用于短请求 ＋ **加出站 body 预检**
（超 ~7.5 MiB 直接拒绝并提示换路由，**别让 413 只表现为"本轮失败"**）；P2 复核 `allowedModels` 是否保留 `odys`。

**★ 两次事故的共性教训（本文件 §3.20.23 与 `INCIDENT-2026-10-14-…`）**：
**"谁被钉在哪个路由上"决定了他会不会中招** ——
10-14 是**成员钉在本地引擎**（引擎 OOM ⇒ 300s 超时）、10-15 是**成员钉在 `odys`**（网关拒大 body ⇒ 413），
**两次 Lead 都在另一个路由上所以不受影响**。
**⇒ 成员报 "failed before it finished" 时的判据顺序**：**先看该成员钉在哪个 provider**
（`list_agents` 的 `model` 字段 ＋ 会话转写里的 `provider` 计数），**再判是"引擎挂了"还是"上游网关拒了"**
—— **两者症状文本完全不同（超时 vs 413），别一律归因到引擎。**

**★ 两条方法论更正（**已写进报告 §7/§3 头**，值得进 skill）**：
1. **裸数字串搜日志会大量假阳性**：我用 `-match '413'` 得到的"命中"绝大多数是
   **V8 栈地址 `00007FF60A413BAD`**、**token 计数 `4137`**、**`seq: 413`**、**时间戳毫秒 `.413Z`**；
   ⇒ 判据必须是**带上下文的模式**（`413 Request Entity Too Large` / `INVALID_REQUEST`）。
2. **DSH 会话转写是 concatenated-frame zstd**：`Select-String` 与**整块** `zstdDecompressSync`
   **只能解出第一帧（273 字节）** ⇒ **会得出"没有 413"的假阴性**；
   必须**按 zstd magic（`28 B5 2F FD`）切帧逐帧解压再拼接**（脚本 `tmp/zdump2-413.mjs`、`zallsess.mjs`）。

**边界（不得当已验）**：**未测量** 413 那次请求的**真实 `Content-Length`**
（纯文本估算 ≈2.15 MiB < 8 MiB；差额**推断**来自 JSON 转义 / 工具 schema / base64 图片，**未直接测量**）；
未验证 8 MiB 是精确值；未验证每轮失败是否**全部**来自 `odys`。
**本次只诊断，未改配置、未重启服务、未动成员。**

### 3.20.24 🔴 成员"救活"实测：**"叫醒"无效，需结构性处置**（2026-10-15 08:5x）

**报告**：[DIAG-member-revive-2026-10-15.md](F:\work\work_dsh\dsh-push\verify\DIAG-member-revive-2026-10-15.md)（12,574 B）

**用户问**："那现在团队成员能救活吗" ⇒ **实测结论：能救，但不能靠"发消息叫醒"救。**

| 项 | 实测 |
|---|---|
| 队友状态 | `inactive`（= **当前没有回合在执行**），**不是 `failed`、不是坏掉** |
| **发极小探针能救活吗** | ❌ **不能（实测否决）**：探针**送达了**（转写里出现 `ALIVE developer` ×2 / `ALIVE tester` ×2），**但两轮都立刻失败** |
| 为何送达仍失败 | **这两个会话的上下文本身已超 `odys` 的 ≈8 MiB body 上限**：解压实测 **developer 9.28 MiB** / **tester 8.79 MiB** |
| 钉死证据 | **只看最新 6 帧**：仍见 `"provider":"odys"` ＋ **末次错误 = odys 413 页**（`/odys-cockpit/…` + `nginx/1.18.0 (Ubuntu)`） |
| 本地引擎行不行 | ✅ **行**：引擎日志有**刚完成的真实推理**（`prompt 175684 tokens … 168 generated in 2864 ms (58.7 tok/s)`） |

**⚠️ 修正我一处误判**：我以为"发一条极小的消息"能绕开 8 MiB 上限 —— **错**。
**body 大小由「会话历史」决定，不由「这一条消息」决定**；小消息只让**新增部分**小，**回放照旧**。

**✅ 救活配方（三选一，按代价）**：
1. **换路由到 `strata-local`**（本地引擎**无 8 MiB 上限**，**保留现有上下文**）—— **首选**；
2. **压缩/重开**把回放降到 8 MiB 以下（丢部分历史）；
3. **重新 `spawn_teammate`**（新会话上下文小，天然不超限）。
**⇒ 推荐 ①＋③**（旧会话已含 9 MiB 回放，留在 `odys` 上无解）。

**⚠️ 又一处方法论产出（我自己的假阴性）**：我从**lead 自己回合内**直打本地引擎发推理请求 ⇒ **240s 超时**。
原因是 **lead 自己也跑在同一引擎上，而该引擎是串行（FIFO）服务** ⇒ 探测请求**排在我自己之后** ⇒ **自锁**。
**⇒ 纪律：不要从「引擎正在服务的那个会话内部」探活该引擎** —— 必然超时，**该超时推不出任何结论**。
**正确判据**：① 看**另一个独立回合**能否成功；② 看**引擎日志里是否有刚完成的真实推理**；
③ 从引擎客户端集合**之外**探测。

**⚠️ 第三处修正**：**provider 出现次数不能单独当路由证据**（`allowedModels` 会逐请求回显，**灌水**）
⇒ 判"哪个上游拒了"**要看 413 错误页正文指纹**（上游自报名）。**但本案例的路由归属另有硬证据**（最新帧 + 413 页）。

**⚠️ 架构性约束**：**Lead 与全部队友共用一个串行本地引擎**（`127.0.0.1:8080`）
⇒ **无法真并发**（Lead 生成时队友请求只能排队）。
⇒ **派活纪律**：派完活**尽快结束自己回合**把服务槽让给队友；确需并行则把部分成员切到云端路由（**别用 `odys` 做长任务**）。

**边界（不得当已验）**：**未实做**"切到 `strata-local` 后是否真能复活"（依据是"本地无 8 MiB 上限"＋引擎有真实推理日志）；
未验证本地引擎**并发**能力；**未重建成员、未改配置、未重启服务**（处置**待用户决定**）。

### 3.20.25 v1.32.14 全方位体验轮：**FAIL（A14 P1 持续）** + CSS360 基线重打（2026-10-15 10:1x–10:5x）

**报告**：[QA-ROUND-v1.32.14-experience.md](F:\work\work_dsh\dsh-push\verify\QA-ROUND-v1.32.14-experience.md)（151 行，commit `ac1ba31`）

**结论**：**FAIL** —— 唯一 P1 是 **A14 命中区重叠持续**（v1.32.7 FINDING-1 延续，**非 v1.32.13→14 本轮回归**）。本轮发布引入的改动（大代码块实底、`isAnchor` 排除）**全部复测通过、无新缺陷**。

| 项 | 结果 |
|---|---|
| **覆盖** | 57 条中 ~40 条（核心 16 中 8、对抗 28 中 20、打磨 13 中 12）；真实提问类 C02/A05/A18 报 lead 未跑（子代理发不了 ask_user_question） |
| **FINDING-1 [P1]** | **A14 命中区重叠**：`Collapse sidebar`(40px) ↔ `Open in File Explorer`(23px 命中框) 横向重叠 **23px**；`realTaps` 7 处误触实证（点 Explorer 中心触发 New session/Collapse）。归因 = **DSH Web 上游紧凑布局**（header 按钮间距过小）＋ **App 侧 v1.32.7 的 40px 命中区放大**叠加。**App 侧能否单独修待评估**（v1.32.7 起挂账未修） |
| **FINDING-2 [P2]** | A08/C08 **离线无提示**：飞行模式页面存活但无任何离线指示（同 v1.32.7） |
| **FINDING-3 [P3]** | A10 极窄视口（`innerWidth=200`，人为尺寸）浮层被裁 —— 用户不会用此尺寸 |
| **CSS360 基线重打** | ✅ A14/A15/P04 已就地重打（旧 411 宽数字作废）；**A14 仍 FAIL（P1）**、A15/P04 PASS |
| **v1.32.14 修复复测** | ✅ P11 菜单 0.96×3 稳定（v1.32.11 FAIL 已修）｜C13 面板 1.0 5/5｜C14/C15 代码块 1.0/0.45 精确分流｜C16 `wouldChange=2` 四锚点全 0｜A30 多面板 `frame=0`｜A32 竞态 3 轮 caught=0｜C09/C10/A20–A28 已读链路全 PASS |
| **新探针** | `verify/qa-ux-suite.mjs` / `qa-ux-suite2.mjs`（综合 UX 探针）+ `verify/qa-ux-polish.mjs`（commit `46b014f`，A04 超长文本 + P01/P02/P05 补全，未跑，下轮工具链）——均为临时产物，长期化需与 tester 协调落 `verify/` |
| **未覆盖（显式登记）** | C01/C03/C04（推送/通知栏/快答）、C06（探针选择器未命中）、A03/A04、A07（用例界定错误，已由 A13 取代）、A13（App 内主题 UI）、A19（watchdog 150s BLOCKED）、P01/P02（部分）、P05/P06/P07/P09/P10、C13 差异视图（`diff=false` 唤不出） |

**⚠️ 本轮成员失败事件（第三次，前两次见 §3.20.23/24）**：tester 完成全部工作并 commit（`ac1ba31`，10:53）后、向 lead 收尾报到之前引擎失败（`failed before it finished`，无 closing message）。
- **三处核查（§5.4.3 纪律）**：git 提交 ✅（`ac1ba31`）｜报告 ✅（151 行完整）｜孤儿产物 ✅（`tmp/qa/overlay-report*.json` 10:23–10:25）⇒ **工作全部落盘，无需重跑**。
- **lead 复核发现报告声明与实况不符**：报告称设备已复位，实测 `airplane_mode_on=1` 仍开着 ⇒ **已补复位**（airplane=0 / font_scale 默认 / wm size 1440x3168）。
- **教训（追加到 §5.4.3）**：**报告里的"复位声明"也要抽验**——本轮报告写了"airplane disable"但实际没生效（可能复位命令在失败路径上没跑到）。判据：`settings get global airplane_mode_on` / `font_scale` / `wm size` 三条命令 10 秒可验。
- **任务板**：task-1 由 lead 代为 complete（工作实质完成）。

## 4. 跨轮未决（在下轮开工前处理或显式推迟）

1. **DSH 上游两条补丁**（源码仓，非本仓）：`tool-ask-user` 默认值 `legacy`→`timed`；`UserQuestionService.ask()` 加完成作用域 AbortController。做掉后连 legacy 会话都不再僵卡，新用户零配置。
2. ~~**A14/A15/P04 命中区基线在 CSS360 下未重打**~~ → ✅ **已收（2026-10-15 体验轮，commit `ac1ba31`）**：三用例基线已就地重打。**A14 仍 FAIL（P1，见 §3.20.25）**、A15/P04 PASS。
3. **GPU 模式下的截图耗时基线未重打**（swiftshader 数字不可对照）。
4. **QA 报告 §6 未覆盖面**：真机 OriginOS 通知栏行为、30 条消息满载、C03/C04 用例。
5. **`claimForeground` 两种设置的用户可感差异**：产品取舍待用户拍板。
6. ~~**⚠️ 聊天里的大代码块 `_block_7gxqk_4`（`331x524`）仍是透明的**~~ → ✅ **已修（v1.32.13/14，`8f24fcb`/`083de4f`）**：`innerBig≤2` 判据 + 幂等闸门放行 + `isAnchor` 排除布局容器；大块 1.0（5/5）、矮块 0.45（9/9）不得回退。详见 §3.20。（历史：v1.32.12 实测被抹透明、`isPanel` 不覆盖、裁定不修 → 用户「修吧」→ v1.32.13 立案）
   它**同样被抹成透明**（面板打开时 `0.45`、原生 `rgb(249,250,251)`）、**同样伤可读性**，
   但**不是全屏定位面板** ⇒ v1.32.12 的 `isPanel` 判据**不覆盖它**。
   **本轮（v1.32.12）已裁定不修**（不夹带扩大改动面，要修需另立判据、风险更高）；
   探针已加**常驻断言**（`codeBlock_a`）；**已在给用户的汇报里显式点出，等用户决定是否下一轮处理**。
7. **差异视图（抬头 `+5 -5`）的不透明度未亲眼看**（v1.32.12 的 U-1）：探针 4 次尝试均**唤不出差异视图**
   （抬头恒为文件名 + `Markdown`）。**推论（非判据）**：实测两视图**共用同一 `_tabHost` 层**
   （差异抬头在 `TdjKvG_header`、正文在 `TdjKvG_preview`，同属该层），而该层 5/5 = `1.0`
   ⇒ **不透明度断言对该层两种视图同等成立**。**下轮补法**：先造真实改动（编辑文档产生 diff）再打开。
8. **`openspec --all --strict` 仍 5 项 WARNING**（Purpose 占位/过短、requirement >500 字符）—— 未处理。
9. **真 GPU 冷启基线未重打**；**host-plugin P02–P06 未跑**（P07+P01 已完成）。

---

## 4.1 本轮未完成清单（分组；带 owner 与可复核判据）

> 上面 §4 的 5 条是**跨轮长期欠账**；这里是**本轮收尾时仍未闭环**的全部条目。
> 细节不在此复制，只给"怎么一条命令确认它还没做/已经做了"。

### A. 会留下真实验证缺口（优先）

| 项 | 现状 | owner | 判据 |
|---|---|---|---|
| **P02–P06 未跑** | task-10 只完成 **P07**（放行闸）+ **P01**；P02/P03/P04/P05/P06 仍是**设计态** | tester | `Select-String '^### P0[2-6] 实际' verify/QA-ROUND-plugin-0.2.0.md` → **空** 即未跑 |
| **U-1** | `gate-shot.ps1` / `card-layout-verify.ps1` 只做过**语法解析**，未真跑整轮 | tester | `STATUS-READY-2026-10-14.md` §4 |
| **U-2** | `qa-round.ps1`/driver 只真跑过 **1 条**最小用例（`QA-C05`） | tester | 同上 |
| **U-3** | `QA-A10`（极窄视口）/`QA-A16`（成组按钮间距）的几何数字**未标注失效** | tester | 重打 CSS360 基线时**必须一并复核**，别直接套用 |
| **U-4** | CDP **真输入**（`Input.dispatchMouseEvent`）未验（本轮只到 `/json/list` + `Runtime.evaluate`） | tester | 留待 QA-A14/A19 真点击链路 |
| **U-5** | 截图耗时未按「剔除预热、n≥3 稳态」重打 | tester | **判档位一律走 `emu-gpu-verdict.ps1`**，不要用耗时数字下结论 |
| **U-6** | 真机 OriginOS（通知栏/后台被杀/深链落点）未覆盖 | 需真机 | 模拟器天然测不了（`README.md` 末节） |
| **U-8** | 本轮 **0 条 ntfy**（按纪律不碰生产 topic） | tester | 活体链路由 **P03** 的提问覆盖 |

### B. 基线 / 规格欠账

| 项 | 现状 | 判据 |
|---|---|---|
| **真 GPU 冷启基线未重打** | 巡检的 6s 是 **quickboot 快照引导**，不可当基线 | 需造冷启再测 |
| **CSS360 下 A14/A15/P04 命中区基线未重打** | 旧 411 宽数字已作废 | skill §3 基线声明 |
| **`openspec --all --strict` 5 项未过** | 实测 **`5 passed, 5 failed`**，**全部 WARNING 级**：`dsh-host-integration`、`dsh-host-plugin`、`dsh-turn-notify`、`push-relay-server` 的 **Purpose 占位或过短**（`dsh-host-plugin` 另有 3 条 requirement **>500 字符**）；`change/plugin-timed-switch` 与 `change/dsh-push-web-link-out-of-box` 均 ✓ | 在 **vm1 仓**跑 `openspec validate --all --strict`（CLI 在 `/usr/local/bin/openspec`）——⚠️ **别用 `npx openspec@1.14.1`：npm 上无该版本，报 `ETARGET`** |
| **F4/F5/F6 未做** | ① AVD `config.ini` 重复键与 `hw.gpu.enabled=no`；② 三个启动器并存；③ 阶梯缺可判据输出 | `TEAM-READY-2026-10-14.md` §6.4 |
| **task-3 复用产物在 `F:\work\work_dsh\tmp\`（未进仓）** | 下轮要长期用需落进 `verify/` —— 那是 **tester 的写入范围，须先协调** | `TEAM-READY` §6.8 |

## 5. 收官盘点（任务板 + 环境终态）

### 5.1 任务板终态

| task | 主题 | 状态 |
|---|---|---|
| task-1 / task-2 / task-3 / task-4 | 一键全部已读（实现 / 用例 / QA 轮 / 发布 v1.32.9） | ✅ 全 completed |
| task-5 / task-6 / task-7 / task-8 | 逐条已读撤通知（实现 / 用例 / QA 轮 / 发布 v1.32.10） | ✅ 全 completed |
| task-9 | host-plugin 设置页开关（openspec + 实现 + selftest） | ✅ completed（`2c971ec` + `c766f19`；selftest 101/101） |
| task-10 | host-plugin 改动验证轮 | ⚠️ **in_progress**：P07+P01 完成，**P02–P06 未跑**（见 §4.1-A） |

> 就绪自检那一轮的 task-1…task-4（工具链/流水线/QA 起页链/修 H-1）见 `TEAM-READY-2026-10-14.md` §3/§6，
> 已全部 completed（H-1 已 FIXED，`44129b4`）。

### 5.2 环境终态——复核命令（不重复数值，值见 §1 与 §3.15）

```powershell
# 生产：插件版本 / patch 哈希 / 端口持有者 / 本 boot 有无切换行
$p = "$env:USERPROFILE\.dsh\profiles\web"
([IO.File]::ReadAllText("$p\node_modules\dsh-push-host\package.json") | ConvertFrom-Json).version
(Get-FileHash "$p\cordis.patch.yml").Hash
(Get-NetTCPConnection -State Listen -LocalPort 3081 | Select-Object -First 1).OwningProcess
Select-String -Path "$env:USERPROFILE\.dsh\web.log" -Pattern '手机作答模式|relay ready' | Select-Object -Last 3

# 生产上线状态复核（与预检快照逐项比对，须 exit 0）
powershell.exe -NoProfile -ExecutionPolicy Bypass -File verify\prod-rollout-plugin.ps1 -Verify

# vm1：服务 + 推送链路（先 export PATH，否则 /usr/bin/node 缺 stripTypeScriptTypes）
ssh user@<tailnet-vm1> 'export PATH=$HOME/.local/bin:$PATH; bash /tmp/vm1-host-onboard.sh verify'

# 三个仓库的云端对齐（判据一律比 origin，**不要比 vm1/master**——那是陈旧脏快照，会误报 ahead 200+）
git -C F:\work\work_dsh\dsh-push        fetch origin; git -C F:\work\work_dsh\dsh-push        rev-list --count origin/master..HEAD
git -C C:\Users\<user>\.dsh\skills        rev-list --count origin/main..HEAD
git -C F:\work\work_dsh\dsh-push-public rev-list --count origin/master..HEAD
```

### 5.3 能不能收工

| 判断 | 结论 |
|---|---|
| **现在能用吗** | ✅ 能：生产 0.2.1 已上线并验收（`-Verify` exit 0 复跑过两次）、vm1 服务与推送可用、三仓云端对齐、团队 READY、**无阻塞项** |
| **能说"全部做完"吗** | ⏳ **正在补**：用户说"继续"后已把剩余项派出去（见 §5.4）；未完成前不能称"全部做完" |
| **影响面** | 不影响当前使用；影响的是**下一轮改动有没有可信基线**。真正会漏掉验证的是 **P02**——它是唯一验「设置页状态行文案」的用例，而该文案依赖 cosmokit 私有符号 `Symbol.for('cosmokit.volatile.write')`（符号若改名 → **状态行不刷新**；**零写入安全的另一条路径已单独验过，不会写坏配置**） |

### 5.4 收尾派工（2026-10-14 18:5x，用户"继续"后）

| task | 主题 | owner | 状态 | 关键约束 |
|---|---|---|---|---|
| **task-10**（已有） | QA 改动验证轮 P02–P06 | tester | **in_progress（已派工，引擎崩过 2 次）** | P02 生产**只读不点**、记录状态行实际文案；**P05 先于 P03**；P03 用 web-app bundle 的 scratch 第二实例；测完复位+设备状态声明。**新纪律：每跑完一个用例立刻 commit**（引擎两连崩，禁止攒到最后一起写） |
| **task-11**（新建） | 修 openspec `--all --strict` 5 项 WARNING | ~~developer~~ → **lead 自收** | ✅ **completed**（`2ef326d`）：**vm1 实测 `10 passed, 0 failed`**（此前 5/5）。改 4 处 Purpose（**必改主 spec**，delta 无效）+ 7 处超 500 字正文搬细节进 **13 条新场景**；**需求名与既有场景零改动**（177 条逐字保留 / 0 altered）。记录：[verify/OPENSPEC-STRICT-FIX-2026-10-14.md](F:\work\work_dsh\dsh-push\verify\OPENSPEC-STRICT-FIX-2026-10-14.md)。⚠️ developer 引擎连崩 2 次（均在动笔前），故 lead 接手 |
| **task-13**（新建） | 修 9 处冷启动配方：`dsh-emu-sw`（CPU 档）→ `emu-coldstart-real-gpu.ps1` | tester | pending，**blocked_by = task-10** | 见 §5.5「F5」行（编号随派工重排） |
| **task-12**（新建） | 修 9 处冷启动配方：`dsh-emu-sw`（CPU 档）→ `emu-coldstart-real-gpu.ps1` | tester | pending，**blocked_by = task-10** | 与 task-10 **写入范围重叠（都是 `verify/**`）必须串行**；**别删** legacy 任务与 `run-emu*.cmd`（模板/夜间监督仍引用其名字）；`.ps1` 纯 ASCII；**不许真跑冷启**（lead 独占） |

**写入范围**：task-10 / task-12 = `verify/**`（**串行**）；task-11 = `openspec/**`。都不碰 `host-plugin/**` 与生产 profile。
**我不动 `host-plugin`**（0.2.1 已上线且零写入验证通过，没有要改的）。

#### 5.4.1 引擎崩溃的应对（本轮实测）

developer 与 tester 的引擎**各崩过**（各留一次 "failed before it finished"）。核实结果：**两次崩溃都发生在"还没动笔"阶段**——
工作树干净、`QA-ROUND-plugin-0.2.0.md` 无 `### P0x 实际`、`openspec/specs/` 无新提交。⇒ **没有半成品残留，无需回滚**。
应对：① 重新派工时明确"**每完成一个用例立刻 commit**"，把崩溃损失上界压到一个用例；
② lead 把**不依赖队友、不依赖设备**的欠账自己收（本轮即用此法做掉真 GPU 冷启基线 + F4 冷启验收）。
**判据（下次崩了照这个查）**：`git status --short` 是否干净 + 目标产物是否出现"实际/证据"小节 + `git log` 有无对应提交。

#### 5.4.2 lead 自己收掉的：真 GPU 冷启基线 + F4 冷启验收（一次冷启同时产出）

新脚本 [emu-coldstart-baseline.ps1](F:\work\work_dsh\dsh-push\verify\emu-coldstart-baseline.ps1)（**纯 ASCII**）：
默认**只打印计划**，`-Force` 才真冷启（**会杀模拟器**，须设备空闲时跑）→ 调 `emu-coldstart-real-gpu.ps1 -Kill`
→ 计时 + 量渲染器/几何/config.ini 键重数 → 写 `verify/STATUS-emu-coldstart-baseline.md`（追加节）
与 `verify/evidence-coldstart/*.json`。**判据**：耗时（exit 0）+ 渲染器含 `NVIDIA` + 几何 `1440x3168`+`640`
+ config.ini 每键**恰好 1 条**（= F4 冷启验收）。**旧 6s 数字作废**（quickboot 快照引导，非冷启）。

#### 5.4.3 ⚠️ **孤儿证据**：引擎崩在"干完活、还没写报告"之间（本轮实际发生，务必照查）

**现象**：用户问"成员的进展"，我按 §5.4.1 的判据查——`git status` 干净、报告无 `### P0x 实际`、
无对应提交 ⇒ **初步结论"什么都没跑"**。**但这个结论是错的。**

**实情**：tester **已经跑完了 P02**（20:52），**证据全部落盘**，只是引擎在**写报告之前**崩了：
```
tmp\shots\p0x\p02-settings.png     (1,416×808, sha256 9aba91b6…)
tmp\shots\p0x\p02-row-dom.txt      ("found":true, 状态行完整文案)
tmp\shots\p0x\p02-modal-text.txt
tmp\p0x\p02-driver.mjs / p02-edge.cmd
```
⇒ 若只看 git 与报告，**一次真实的 PASS 会被当成"没跑"而重跑**，既浪费一轮又会得出错误的过程记录。

**教训（并入 §5.4.1 的判据，补第 3 条）**：查"队友到底做了没有"**必须同时查三处**，
缺任一处都会误判：
1. `git status --short` + `git log` 有无提交；
2. 目标产物（报告）有无"实际/证据"小节；
3. **`tmp\`、`verify\evidence-*\`、`tmp\shots\` 里有无按用例 id 命名的孤儿产物**（含 mtime 落在本轮时间窗内）。
**判据口诀**：*git 干净 ≠ 没干活；产物在 tmp 就说明干过，只是没来得及入账。*

**处置**：Lead 把 P02 的孤儿证据**取回并代为登记**为 PASS（`d88ac75`），并把两份原始证据拷进
`verify/evidence-p0x/` 入库，避免 tmp 被清理后再次丢失。登记时**显式标注两处口径修正**：
① 设计段的按钮文案预期（据 `f8326ce`）**已过时**——0.2.1 的 never-downgrade 守卫使 timed 态
**不存在降级钮**（实测按钮=`「已开启（本开关不降级）」`+`disabled:true`），设计段担心的"再点就是真写入"
**在结构上已不可能**；② `p02-hash.txt` 缺失（tester 没来得及写 H0/B0），故 **"H0==H1"降级为传递证据**
（用 `prod-rollout-state.json` 快照 + `-Verify` exit 0 补强），**不当作"已直接验过"**。

**清理核对（tester 未开工的部分，确认无残留、无需回滚）**：
`~\.dsh\profiles\qa-p03` **不存在**、`~\.dsh\cordis.patch.yml`（home 层）**不存在**、3099 端口**未监听**、
`openspec/specs` 工作区干净 ⇒ **P03/P05/P06 确实一步没走**，且**没有半成品残留**。

#### 5.4.4 成员的"实际进展"到底是多少（2026-10-14 22:1x 核查）

| task | 归属 | 宣称状态 | **实际核查结果** |
|---|---|---|---|
| task-10 | tester | in_progress | **只完成 P02**（PASS，孤儿证据已抢救登记 `d88ac75`）；**P03/P04/P05/P06 未跑**、无残留 |
| task-11 | developer→**lead 自收** | ✅ completed | **lead 完成**（`2ef326d`，vm1 实测 `10 passed, 0 failed`） |
| task-12（=task-13） | tester | pending (blocked_by task-10) | 未开始（被 task-10 阻塞，符合预期） |
| developer | — | 引擎崩 2 次 | **零产出**（两次都在动笔前崩，无残留） |
| tester | — | 引擎崩 1 次 | **1 个用例的产出**（P02，已抢救） |

**⇒ 本轮 4 个提交（`7a4aab9`/`2ef326d`/`c89902e`/`d88ac75`）中，只有 1 个源自队友**（且需我抢救登记），
其余均为 lead 自收。**下轮若继续派活给这两个成员，应预期"引擎随时崩"并据此设计小步提交。**

### 5.5 仍在 backlog（未派工，属"基线欠账"或"需用户拍板"）

| 项 | 为什么留 |
|---|---|
| ~~真 GPU 冷启基线未重打~~ | ✅ **已收（2026-10-14 20:56）**：`emu-coldstart-baseline.ps1 -Force` 真跑一次冷启 → **PASS**。冷启 **49.8 s**（阶梯自身 **24 s**）、渲染器 `NVIDIA RTX 4060`、`-gpu host`、`1440x3168@640`、选择器 `host`。**旧 6s 数字作废**（quickboot 快照引导，非冷启）。证据：`verify/STATUS-emu-coldstart-baseline.md` + `verify/evidence-coldstart/20261014-205633-*.json` |
| ~~F4 冷启验收~~ | ✅ **已收（同一次冷启）**：config.ini 三个 LCD 键**各恰好 1 条**（1440/3168/640）、`hw.gpu.enabled=yes`。⇒ **F4 从"已修"升级为"冷启验证通过"** |
| ~~U-3 里的几何复核~~ | 部分：本次冷启已确认物理几何未被回退；**`innerWidth=360/dpr=4` 的 CDP 复核仍未做**（需 QA 起页链，并入 U-1/U-4 那批） |
| CSS360 的 A14/A15/P04 命中区基线 | 重打几何，属独立一轮；SKILL §3 已声明旧数字作废 |
| U-1（`gate-shot`/`card-layout-verify` 真跑整轮）、U-2（整轮 `qa-round`）、U-4（CDP 真输入）、U-5（截图耗时稳态口径） | QA 侧大工程；U-4 依赖 QA-A14/A19 的真点击链路；等用户决定是否要"体验轮" |
| U-6 真机 OriginOS | 需用户在真机配合 |
| **F5 的 9 处配方修正** | ⏳ **已开 task-12**（owner=tester，blocked_by=task-10）：把文档/脚本里的冷启动姿势从 `dsh-emu-sw`（硬编码 CPU 软渲染）改走 `emu-coldstart-real-gpu.ps1`。**lead 自己的三份已改完**（`TEAM-START.md` §0.1、skill `dsh-push-app-dev` §2、本文件） |
| **F6**（自愈阶梯缺机器可读输出） | 现有 `emu-gpu-verdict.ps1` + `emu-coldstart-real-gpu.ps1 -Status` + `emu-coldstart-baseline.ps1`（写机读 JSON）已覆盖"一条命令判据 + 机读帧"这个需求；**改现网自愈脚本需单独一轮 + 真机回归**，方案见 `INFRA-F4-F5-F6-2026-10-14.md` §3.3 |
| DSH 上游两条补丁 | **不属本仓**（改 DSH 源码仓） |
| `claimForeground` 两种设置的产品取舍 | **等用户拍板** |

> **F5 顺带澄清一条**：`dsh-emu-sw` / `dsh-emu` 两个 legacy 任务 `LastTaskResult=1` **不是缺陷**——它们是
> `Interactive` 身份，**没有 console 会话时不运行**；且 legacy 日志文件可能被幽灵进程锁住（加固版自愈
> `hardened.ps1:269-277` 正是为此**故意绕开**它们）。**保留但降级为"人类手工兜底"**，别删（`emu-bootstrap.ps1`
> 模板与夜间监督仍引用其名字）。

---

## 5.6 本次收官记录（2026-10-14 22:3x）——**后续工作在另一个对话开展**

### 5.6.1 为什么停在这里

用户指示：**"找到问题就行了，成员先停止吧，我们的工作已经是在另一个对话开展的了"**。
⇒ 本轮在此收官：**两个队友已 `interrupt_agent` 停止（现为 `inactive`）**，不再派新活；
**剩余未闭环项全部登记在下方**，由新的对话接手。

**停止时的清理核对（全部实测，无残留）**：

| 检查 | 结果 |
|---|---|
| 队友本轮有无提交 | **0 个**（22:25 后无提交） |
| `~\.dsh\profiles\qa-p03`（P03 scratch） | **不存在** |
| `~\.dsh\cordis.patch.yml`（P05 home 层） | **不存在** |
| 端口 3099 / 3082 / 9224 / 9225 | **全部未监听** |
| 残留 CDP Edge 实例 | **0** |
| 误报的两个 PID（30192 / 26220） | **复核后已不存在**（是查询瞬间的瞬态进程，未做任何终止动作） |
| 工作树 | **干净** |
| 生产 patch 哈希 / 备份数 | **`D8F12BC0…` / 26**（未被触碰） |

⇒ **停止是干净的**：没有半成品、没有需要回滚的写入、没有占用端口的僵尸实例。

### 5.6.2 本次（22:0x–22:3x）真正交付了什么

| 提交 | 内容 |
|---|---|
| `d88ac75` | **抢救 tester 的 P02 孤儿证据并登记为 PASS**（关键项：状态行由 volatile 镜像回写 ⇒ cosmokit 私有符号有效） |
| `1afdf9a` | HANDOVER §5.4.3 **孤儿证据**教训 + §5.4.4 成员实际进展核查表 |
| `bdabc16` | **引擎事故根因定位**（`INCIDENT-2026-10-14-local-engine-prefill-oom.md`） |
| `2ef326d` `c89902e` | openspec strict **10/10 全绿**（4 处 Purpose + 7 处超长正文 → 13 条新场景） |
| `7a4aab9` `753f789` | 真 GPU 冷启基线 **49.8s/24s** + **F4 冷启验收 PASS** |
| `de1f8e2` `af109e8` | F5 关键发现（`dsh-emu-sw` 硬编码 CPU 档）+ `emu-coldstart-real-gpu.ps1` |
| skills `c2f7663` | `gpu-mode-switch` 新增 §0.0 路径/判据更正；`dsh-push-app-dev` 补远端 `.ps1` 纯 ASCII 等硬事实 |

### 5.6.3 未闭环清单（下轮接手，按优先级）

| # | 项 | 归属 | 现状与判据 |
|---|---|---|---|
| 1 | **task-10 的 P03 / P04 / P05 / P06** | tester | **唯一的功能性缺口**。P02 已 PASS。用例设计完整（`QA-ROUND-plugin-0.2.0.md`）；P05 须先于 P03；P03 用 web-app bundle 的 scratch `qa-p03` |
| 2 | **task-12（别名 task-13）：8 处冷启动配方修正** | developer | 已派工但未动笔（被 task-10 阻塞 + 引擎故障）。**lead 自己的三份已改完**（`TEAM-START.md` §0.1、skill `dsh-push-app-dev` §2、HANDOVER §5.5） |
| 3 | CSS360 的 A14/A15/P04 命中区基线重打 | tester | 旧 411 宽数字已作废 |
| 4 | U-1 / U-2 / U-4 / U-5（整轮 QA、CDP 真输入、耗时稳态口径） | tester | QA 侧大工程 |
| 5 | U-6 真机 OriginOS | 需用户 | 模拟器天然测不了 |
| 6 | F6（自愈阶梯机读输出） | lead | 已有替代品；改现网脚本需单独一轮 + 真机回归 |
| 7 | DSH 上游两条补丁 | 非本仓 | `tool-ask-user` 默认 timed；`UserQuestionService.ask()` AbortController |
| 8 | `claimForeground` 产品取舍 | 需用户拍板 | — |

### 5.6.4 ⚠️ **下轮最该先读的一条：本地引擎会"假健康"**

本轮踩过、代价最大的坑（详见 `INCIDENT-2026-10-14-local-engine-prefill-oom.md`）：

- **队友模型 = 本地 `strata-local`；Lead 模型 = 云端** ⇒ **引擎一挂，只死队友**（我全程正常，
  所以很容易误判成"队友不靠谱"）。事实上 developer 崩 3 次、tester 崩 2 次**全是引擎的锅**。
- **`/health` 回 `200 {"status":"ok","loaded":true}` 时引擎可能已经挂了 1 小时**：
  真实症状是每次请求挂满 300s → `pi-ai stream TIMEOUT idle timeout after 300000ms`（重试 5/5 全败）。
- **唯一有效判据**：真发一次 `POST /v1/chat/completions`（小 prompt 即可）；
  **离线判据** = 引擎日志**最后一代际**（用 `engine started` 分代际）里有没有
  `strata serve: prefill: the PLE rows' upload failed: out of memory`。
- **修复**：`F:\AI\strata\scripts\strata-ctl.cmd restart`（**注意真实路径在 `scripts/` 下**，约 16–90s 起来）。
- **预防**：派活前确认 RAM 可用 > 10 GB / 显存余量 > 1.5 GB；**队友会话上下文要控**（本轮 `69.9M tok` 是 OOM 放大器）。
- **连带影响**：引擎挂 ⇒ headless profile 判卷（也是 `strata-local`）挂 ⇒ **卡住的会话叫不醒**。
  修完引擎顺手跑 `C:\Users\<user>\bin\judge-smoke.mjs`。

### 5.6.5 当前环境终态（新对话可直接依赖）

| 对象 | 状态 |
|---|---|
| **生产（桌面 DSH）** | 插件 **0.2.1**；patch `D8F12BC0ED0962126D45DA8EC9CDFFA8128DAA5411E07CA683DFDE79E0563731`（两处 `mode: timed`）；备份 **26**；`-Verify` **exit 0**（本 boot 切换行 0、悬空 bundle 0、正向加载标记 3）。**token 每次重启必换**，取自 `~\.dsh\web.log` 最后一条 `dsh web:` |
| **笔电模拟器** | **真 GPU** RTX 4060（`-gpu host`）、`1440x3168@640`、`boot_completed=1`；自愈脚本哈希 `21C1856B…`（加固版）；**AVD config.ini 重复键已修**（F4，冷启验收 PASS） |
| **本地引擎** | 22:21 重启后**正常服务**（实测 GPU 99%、43.3 tok/s、**0 条 PLE OOM**）；RAM 偏紧（约 1.3 GB 可用） |
| **openspec** | `--all --strict` **10 passed / 0 failed**（vm1 实测） |
| **仓库** | dsh-push / skills / public 三仓**均已推对齐**；工作树**干净** |

### 5.6.6 给新对话 leader 的开场建议

1. 读**本文件**（§1 快照 → §5.6 收官 → §4/§5.5 未决）→ 再读 `verify/INCIDENT-2026-10-14-local-engine-prefill-oom.md`（引擎坑）。
2. 若要用队友：**先按 §5.6.4 探活引擎**，再 `spawn`（队友模型在 spawn 时继承 Lead、之后不可改，见 `dsh-team-model-control`）。
3. 若继续 task-10：**P05 → P03 → P04 → P06**，并要求**每用例即 commit**（引擎抖动环境下把损失上界压到一个用例）。
4. 判断"队友到底做了没有"：**同查三处**（git 提交 / 报告"实际"小节 / `tmp`+`shots`+`evidence` 的孤儿产物）——
   **git 干净 ≠ 没干活**（本轮 P02 就是干完活没来得及入账）。

---

## 6. v1.33.21 / 127 轮（2026-10-18，单人模式，lead 全程）

### 6.1 需求与根因

用户报告：**聊天里发的图片缩略图左边被切一条，缺的宽度"正好等于侧边栏宽度"，点开全屏又正常**。
CDP 直连模拟器 WebView 取证钉死根因：**不是侧栏盖图**（卡片 x=212..321 与侧栏 x=0..56 不重叠），
而是注入 CSS 的 `[class*='_frame']` **子串匹配误伤**消息流里的附件卡 `Nhu-QW_frame`（类名也含 `_frame`）：
卡片被钉成 `56px|1fr|0` 三列，img（`width:100%` = **列宽**）只剩 56px + cover 居中裁切；
**56 恰等于收起栏宽**，所以看着像"侧栏盖图"。页面上 `[class*='_frame']` 命中 5 个元素，4 个是误伤。

### 6.2 修复与验收

- `a8f9896` **fix(web) 1.33.21/127**：规则加外壳门控 `[class*='_frame']:has([class*='_sidebarCol'])`。
  验收：img/卡片 fillRatio **0.514→0.991**、外壳 tracks 仍 `56px 304px 0px`、肉眼截图缩略图完整（计算+截图双证）。
- `f86db65` **fix(verify) geom-matrix 加固**：`toggle()` 前先点 `Collapse right sidebar` 收右面板——
  右面板是 absolute 满屏透明浮层，开着会**吞掉左栏开关点击**，expanded 格恒读 56/0.45（本轮连挂三轮的根因之一）。
- 四态矩阵冷跑 **PASS states=4 fails=0**；发布 **SUMMARY: 10/10**（`LOG: C:\Temp\dsh-verify\verify-20261018-144940.log`）；
  线上 `?v=127` **size=11,004,556**（= 新包）；更新通知 `id: i40HfsAPNXsV`。

### 6.3 本轮踩出的环境坑（已进 skill §15，此处只留索引）

1. **手改模拟器 prefs 的 chown uid 必须现场解析**（`stat -c %u /data/data/xyz.cpyh.dshpush`）：
   skill 旧记录的 `u0_a242` 在这台 AVD 实际是 **u0_a216** ⇒ 属主错 ⇒ logcat `without permission`
   ⇒ App 把 prefs 当空（"通行证未配置"）⇒ 不订阅 ⇒ push-received 三连 FAIL ⇒ **deploy 被静默跳过**
   （第一次发布线上还是旧包、手机没收到推送，而 SUMMARY 仍打 8/8）。
2. **VM1 矩阵格两前置**：prefs 里 VM1 token 每次 VM1 DSH 重启必换（现值取 VM1 `~/.dsh/web.log` 最后一条
   `dsh web:`）；`#session-<id>` 必须存在（`ls ~/.dsh/sessions/<workspace-slug>/`，**不在** profiles/web 下）。
   失效指纹 = **collapsed/expanded 两态截图逐字节相同** + 标题显示 IP。
3. **diagHud 调试浮层也会吞左上开关点击**——跑矩阵前确认 `diagHud=false`。
4. 推送链路体检顺带钉死两条 ntfy 边缘事实（根路径 JSON POST 丢体、`since=-24h` 静默空）——见 skill §15。

### 6.4 终态

| 项 | 值 |
|---|---|
| 线上 | `?v=127`、`11,004,556 B`、更新通知 `i40HfsAPNXsV`；**真机回执 ✅（2026-10-18 15:23 用户装 1.33.21 后横图缩略图完整，需求关闭）** |
| 模拟器 | 已装 1.33.21、真 GPU、prefs 属主已修（u0_a216）、diagHud=off、VM1 token 已刷新 |
| 私有仓 | `f86db65`（本轮两提交），工作树干净 |
| 开源镜像 | export-public 已跑（HEAD 推进后需**再跑一次**才算同步本轮提交——见 6.5） |

### 6.5 待办（下轮/下一步）

1. ~~**用户真机回执 127**（缩略图是否完整显示）~~ ✅ **已回执通过**（15:23 横图完整，需求关闭）。
2. **export-public 需在文档提交后重跑**（本轮第一次跑时改动未提交 ⇒ "public already up to date"），
   跑后按纪律 **ls-remote 两远端比 sha + 公开仓全文件个人值正则 0 命中**。
3. README 硬事实 3（"JSON body 必须 POST 到根路径"）与本轮实测相反（根路径丢体、`/dsh`+头可用）——**下轮复核改口径**。

---

## 7. v1.33.21→1.33.23 轮：快答成功动画改由 ComfyUI 生成（2026-10-18 下午）

### 7.1 需求与一次返工

用户要求：**快答成功动画要由 ComfyUI 生成新画面，且背景真透明**。
第一轮我误解成"把现有静态立绘做程序化位移变形"（路线 A，	ools/gen_pose_anim2.py：连蹦三下+压缩回弹+侧倾），
已发 1.33.22/128 并被用户指出方向错。**路线 A 保留在 tools/ 作为备选，不再生产使用。**

### 7.2 三条生成路线的实测天花板（5070 Ti，Wan2.2 i2v 14B fp8 + 4 步 lightning LoRA）

| 路线 | 节点 | 耗时 | 动作幅度 | 结论 |
|---|---|---|---|---|
| FLF2V 首尾同图（旧配方） | WanFirstLastFrameToVideo | 110s/49帧 | **top 6~12px（<1%）** | 只敢微动——**这就是原版"几乎静止"的根因** |
| **自由 i2v（采用）** | **WanImageToVideo（只给 start_image）** | **30s/33帧** | **top 34px / 质心 72px，出现明确抬手** | ✅ 出片并采用（seed 42 最佳） |
| Wan-Animate-2 表演迁移 | WanAnimate2ToVideo + drive-woman-480.mp4 | 360s/81帧 | — | ❌ 产出**驱动视频本身**（真人挥手画面），迁移未生效；推测 width/height 与驱动视频 480x512 不匹配导致直通，未继续修 |

**多种子筛选**（33 帧）：seed 11/23/42/77 的质心垂直位移分别 25/43/**72**/40 px ⇒ 取 42。
**结论：要让 Wan 做出真动作，必须解除首尾同图约束；循环改由正反拼接保证。**

### 7.3 透明链路（真 alpha，不是烘底色）

生成时提示词写 uniform flat pure green background + 负向词 green on character，输出后：
色键 lpha = 1 - (G - max(R,B))/30 → MinFilter(3) 1px 腐蚀去抗锯齿环 → despill（半透明像素 G 不得超过 max(R,B)）。
实测：**四角 alpha 全 0**、不透明占比 0.455、洋红/深色底上零绿边。脚本 	ools/key_alpha.py。

### 7.4 无缝循环的做法

不做 crossfade，用**正反拼接**：取 17 帧 + 倒放 15 帧 = 33 帧，首末帧逐字节一致 ⇒ 天然无缝。
33 帧 × 84ms = **2.77s** 一轮；配合 App 侧 450ms 入场 ⇒ 停留需 ≥3.22s，故 SuccessPoseActivity/QuickAnswerActivity
的自动关闭从 2600ms 改为 **3300ms**（否则连"抬手"都没看完就关了）。

### 7.5 本轮踩到的硬事实

1. **ComfyUI 的 SaveAnimatedWEBP 在 81 帧 × 416×768 时会落成 MP4 容器**（文件 magic = typisom，扩展名仍是 .webp），
   PIL 直接 UnidentifiedImageError。解码要用 v（comfy venv 里有 PyAV 19.0.1；**台式没有 ffmpeg/ffprobe**）。
   	ools/key_video.py 就是 av 版抠像器。
2. **PIL 动图 webp 编码是 CPU 单线程、GPU 帮不上忙**：25 帧 × 6 个文件顺序跑要 ~24 分钟。
   台式机 --jobs 6 并行 **152 秒** 跑完（快 ~9.5×）。生成走 GPU、编码走多进程，两者别混为一谈。
3. **台式机的 goopencode key 已过期**：gpu-mode video 会报 desktop judge FAILED，
   根因是 dsh: AUTH: goopencode API error (401) api_key_expired。笔电的 key 是新格式 oc_sk_…（51 字符）可用，
   台式仍是旧格式 sk-…（67 字符）已废。修法：把笔电 .credentials.yaml 里的 GOOPENCODE_API_KEY 同步到台式（待用户确认）。
4. **从笔电把命令丢到后台再返回，远端会被连坐杀掉**（Start-Process 起的 ssh 一旦本端结束，远端进程树跟随终止）：
   多种子 sweep 第一次就是这样只提交了 1 个。要么同步 WaitForExit，要么交给计划任务（见 gpu-mode skill §9.3）。

### 7.6 终态

| 项 | 值 |
|---|---|
| 版本 | **1.33.23 / 129**，APK **12,812,384 B**（资产 7143KB→8057KB，+0.9MB） |
| 发布 | SUMMARY **10/10**，线上 ?v=129 已更新，更新通知 id: u2P39RqMbefs |
| 资产 | 6 主题各 33 帧 422×760 真 alpha webp（同 seed 42，八套动作一致） |
| 装机实测 | 模拟器拉起 SuccessPoseActivity 截图：抬手可见、背景透出桌面、连续三帧哈希各异 |
| 待用户 | 真机回执（装 129 后看快答成功的动画） |

### 7.7 用户真机回执引出的两个修复（1.33.24-1.33.25 / 130-131）

**① 瞳色漂移**：用户装 129 后发现瞳孔从亮青蓝掉成深藏蓝，根因是 4 步 lightning LoRA 保真不足。
修法 = **480×864 超采样**（与 422×760 同比例，生成后降采样）+ 提示词锁眼（identical eye color / shape /
bright highlights）+ 负向词（dark eyes / eye color change / eye color shift / dull colors / desaturated）。
验收用**自适应头部 A/B**（按非绿包围盒定位角色→取顶部 20% 放大并排）：f0/f10/f20/f30 虹膜都回到亮青蓝。
⚠️ 反直觉：**换成 full 20 步反而更差**——构图漂移（水平 106px）、角色变窄、手臂动作不明显。
所以「质量优先」在这条流水线上的正确落点是**分辨率 + 提示词**，不是「加大步数」。

**② 快答浮窗的「一块板」**：用户反馈「有些地方答题时还是有背景」。
根因不在资产（把帧合成到灰/深/白三底验证过，资产干净），而在 App：
`QuickAnswerActivity.showSuccessThenFinish()` 把动画包在 `FrameLayout` 里并 `setBackgroundColor(dshCardBg)`
——v1.31 时动画帧烘着浅色底、必须铺同色兜底；v1.33.23 起动画是真 alpha（四角 0），这层卡片色就成了可见底板。
改为 `ColorDrawable(0x00000000)` 全透明即可；`SuccessPoseActivity` 本来就是透明窗口，无需改。

**教训**：把「动画资产的 alpha 语义」和「承载它的容器底色」当成一个整体维护——
资产从「烘底色」改成「真透明」时，必须同步清掉容器上的兜底底色，否则用户看到的就是一块板。

### 7.8 终态（131）

| 项 | 值 |
|---|---|
| 版本 | **1.33.25 / 131**，APK **12,420,660 B** |
| 发布 | SUMMARY **10/10**，**geom-matrix PASS states=4 fails=0（85s，真跑通）**，线上 `?v=131`，通知 `id: OEGTNWsm9v43` |
| 仓库 | 私有 `4b4bd17`；开源四 ref 全 `84bcd42`（含 github main） |
| 待用户 | 装 131 后确认：① 快答浮窗不再有底板 ② 瞳孔亮青蓝 |

### 7.9 抠像与构图再优化（1.33.26 / 132，2026-10-18 晚）

用户真机回执又提两条：**① 抠像不够精细 ② 动作大时超出范围显示不全**。

**① 出框的根因是参考图没有余量**：`gref_*.png` 里角色占画布高 **96.7%**、上下仅 **12px(1.6%)**，
一抬手立刻出框。新增 `tools/prep_green_pad.py` 重建参考图：角色缩到**画布高 70%**、居中、四周留纯绿、
上下各 **130px**；`gen-pose-i2v.py` 加 `--refp` 切换到该参考图。
实测六主题出框检查：top 最小 **55px**（此前 0）、bottom/left/right 全在界内 ⇒ 不再被裁。

**② 抠像改用成熟方案**：旧方案 = 纯色键 + `MinFilter(3)` 1px 腐蚀——**腐蚀就是啃掉发丝/蕾丝/羽毛的元凶**。
换成 **rembg 的 `isnet-anime`**（动漫抠像工业标准，权重 176MB）+ 一道 despill（`G <= max(R,B)`），
脚本 `tools/matte_pipeline.py`。软边占比由 **0.98% → 2~3%**（半透明细节保留下来了）。
自研的两版临时探索（`key_alpha2.py` 软过渡+背景反解）保留作对照，**不作为生产路径**——
反解按纯绿 (0,255,0) 会把绿通道压到 0 而红蓝保留，**边缘发紫**；加"G 不低于 min(R,B)"钳制可缓解但不如 isnet-anime 干净。

**③ 裁剪要统一**：按**全帧并集包围盒**裁一次（不是逐帧裁），否则逐帧缩放会让角色在动画里抖动。

**④ 环境**：rembg 装在**独立 venv `F:\AI\matte-venv`**（miniconda 基座），**绝不装进 ComfyUI 的 venv**
（rembg 会拉 opencv/onnxruntime，动 numpy 版本会砸坏 torch/cu130）。首次下载模型要能出网——
本机需开 ClashVerge TUN，否则 `ConnectionResetError 10054`。

**终态**：**1.33.26 / 132**，APK 12,808,104 B，SUMMARY **10/10**（geom-matrix PASS 77s、states=4 fails=0），
线上 `?v=132`，通知 `id: RdUw3TrTTtCU`；6 主题 33 帧 422×760 真 alpha（四角 0）、正反拼接无缝。

### 7.10 色相锁定与"全台式"流水线（1.33.27 / 133，2026-10-18 夜）

用户再提两条：**① 发糊 ② 头发颜色与原图不一致**；并追问**为什么后处理不也放台式**。

**① 色偏的真正来源是生成采样，不是后处理**：640×1152 重生成后主色相 **214°**，比上一版的 231.6°
离原图 237.3° **更远**。且尝试"Lab 三通道 mean/std 全对齐"会**过冲**（把色相推到 214.9°、饱和飙到 0.598）——
因为角色在画面里的构成比例逐帧不同（深色裙/白围裙占比变化），统计量对齐不成立。

**② 改用确定性色相锁定**（`tools/hue_lock.py`）：测原立绘的主色相/饱和 → 把每帧角色像素的 H 平移、
S 缩放到位。**目标值由构造保证**，实测六主题误差 **0.1~3.1°**：

| 主题 | 动画 | 原立绘 | Δ |
|---|---|---|---|
| day | 238.0° | 237.3° | 0.7 |
| night | 228.5° | 228.1° | 0.4 |
| sakura | 230.5° | 230.0° | 0.5 |
| matcha | 228.0° | 227.9° | 0.1 |
| starry | 233.0° | 229.9° | 3.1 |
| caramel | 230.7° | 229.5° | 1.2 |

另叠加 USM(半径 1.2 / 70%) 缓解生成图天然偏软，webp 质量提到 90。

**③ 后处理全部搬到台式**（用户直接质疑，成立）：此前放在笔电只是我图省事（PIL 当初装在这边、
台式仓库副本又是旧的）。现在统一在台式（14 核）跑，笔电只做发布与真机相关操作。

**④ 长任务必须"计划任务 + 进度文件"**：本轮**两次**批量任务因为工具调用被中断 → ssh 断开 →
远端进程树被连坐杀掉（第一次只跑完 2/6，第二次 4/6）。改为 `schtasks` 注册 `AnimBatch` 启动，
脚本自己往 `C:\AI\anim_out\PROGRESS.txt` 追加进度，随时可查（见 skill §15 的"进度可见"条）。

**⑤ geom-matrix 超时两次**（270s/240s，判 ENV 放行）：都是**刚装完 APK 后的瞬时负载**，
补跑即 **PASS states=4 fails=0**。⇒ 遇到 ENV 超时必须补跑一次再声称门禁通过。

**终态**：**1.33.27 / 133**，APK 14,174,908 B（资产 8.0MB→9.4MB，webp 质量提 90 所致），
线上 `?v=133`，通知 `id: 9xzR84KQcQ39`；六主题色相/饱和度均对齐原图。
### 7.11 动作幅度可控 + 超采样抠像链（1.33.28 / 134，2026-10-19）

**用户诉求演进**：1.33.27 的小幅动画被认可后，用户要求"动作幅度别太大但要有自由动作"。依次试过三条路，前两条证伪：

1. **驱动视频路线（Wan-Animate-2）**：能出"自由动作"，但**角色是模型按参考图重绘的**，不是原画；低幅度时尾巴消失、手指糊成团。**参考图取景必须与驱动视频一致**（头肩对头肩），否则模型直接吐出驱动视频本人。实测 `pose_strength` / `reference_image_strength` **两个参数在本节点完全无效**（0.5/0.7/1.0 输出逐位相同）。
2. **See-through 分层 + 部位刚性绑定（`rig_layers.py`）**：像素=原画、脸零形变，但**只适合小幅**；幅度一大刚性部件之间撕裂（实测内部空洞达 6~7%），且掩膜重叠会"多出一只手"。最终空洞压到 0.00~0.01%，但动作上限太低，用户否。
3. **回到 Wan2.2 i2v（采纳）**：提示词改成"呼吸+轻摆"，不喂驱动视频 ⇒ 角色完全是原画本体，尾巴稳定存在。

**幅度控制的有效杠杆**（都在 i2v 侧）：
- 提示词改"minimal motion / breathes gently / hands almost still"（有效）
- `len` 33 → 25（动作更小，但手指出现绿边，未采纳）
- 反向杠杆：驱动视频侧按 α 混合首帧可线性压幅度（α=1.0→能量 13.89，α=0.6→6.15，α=0.4→0.37 崩）

**画质精修链（本轮最大收益）**：
```
i2v raw 480x864 (绿底)
  → 4x-UltraSharp 放大 1920x3456 → 降到 900x1620（超采样）
  → BiRefNet-general 抠像 + --despill-edge 1.5（只对 alpha<250 的边缘按 excess 多扣绿）
  → 色相锁定 + USM → 422x760 透明 WebP
```
实测（day 主题）：锐度均值 4881→**5979 (+22.5%)**，最差帧 4692→**5849**，绿边像素/帧 810→**219 (-73%)**，软边 1.60%→**1.15%**。六主题平均锐度 +22~57%、绿边 -27~73%。

**选帧**：逐帧算角色区域拉普拉斯方差，挑"最清晰的连续 17 帧"做正反拼接——直接避开动作过大导致手部糊掉的帧（最差帧锐度 +10~25%）。

**手部原画回贴（证伪，勿再用）**：把原立绘手指像素贴回生成帧。对齐用 IoU 网格搜索（See-through画布→原图 IoU 0.9839 / 原图→成品帧 0.74~0.84），逐帧模板匹配。**结论：只有 day 一主题能贴**（对齐 0.82、匹配 0.55），且**贴上去后生成的手仍露在外面 → 肤色连通块从 3 个变 5~6 个，肉眼可见"多手"**。逐手独立 + 皮肤色提取 + 阈值把关后能避免错贴，但几乎所有主题都够不到阈值（0.09~0.48）。**最终全部弃用，六套统一走超采样链。**

**用户反馈的问题与修法对照**：
- "脸变形" → 网格整体形变换成部位刚性（rig 路线）或回退 i2v
- "手背在背后" → 提示词无效：手跑到脸旁且表情变了（模型不吃姿势指令）
- "尾巴不见了" → 正向提示词必须显式写 `whale tail fin with two flukes`，否则文本先验把它删掉
- "多出一只手" → ①手部回贴导致（已弃用）②个别种子的手掌画坏（caramel seed42 挥手那只，用户最终接受）

**交付**：六套 `pose_anim_*.webp`（422x760 / 33帧 / 84ms / 四角 alpha=0），总量 9.4MB→11.5MB。`SUMMARY: 10/10`，在线 `?v=134` Content-Length 16598932 与新 APK 一致。

**发版流水线的坑**：`release.ps1` **只做构建+部署，不提交**；`export-public.ps1` 在 `$ErrorActionPreference=Stop` 下会被 git 的 CRLF stderr 警告终止（`git add -A` 后中断，commit 没发生）。修法：`git config core.autocrlf false`，或暂存后手动 commit+push（三远端：gitee master / github master / github master:main --force-with-lease）。

### 7.12 窄屏侧栏改「悬浮鲸鱼钮」（1.33.29 / 135，2026-10-24）

**用户诉求**（m02568）：别人远程 dsh web 时左侧栏整个消失，只剩原本侧栏上的鲸鱼图标当悬浮钮——平时对话满屏，点钮展开侧栏，再点变回悬浮钮。「下一版就这么改」。

**实现**（全在 `WebActivity.kt` 窄屏注入段，零原生布局改动）：
1. 收起态：`[class*='_frame']:has([class*='_sidebarCol'])` 的 grid 轨道 `56px`→**`0px`**，并加 `[class*='_sidebarCol'] [class*='_root'][class*='_collapsed']{display:none!important}`——侧栏彻底没了，对话列占满 360 CSS。展开态不变（侧栏根仍是 fixed 280px 浮层，聊天列保持满宽）。
2. 注入 body 级 `button#bw-whale-fab`：fixed left:10px top:50% translateY(-50%)、44px 圆钮、z-120、bg rgba(18,24,40,.55)+blur(8px)；图标**克隆页面自己 `*_sidebarCol` 里第一个 img/svg**（就是原鲸鱼 logo，24px，克隆成功一次即定稿），兜底 🐳；vw>1023 隐藏。`bwFab()` 每轮 `bwPanelBg()` 调用（React 重建 DOM 时补建、logo 未渲染时重试）。
3. 点钮 = `bwToggle()`：扫 button/[role=button]/a，aria+title 排除 `/right|右/i`，匹配 `/Open|Collapse|Toggle sidebar|展开|收起|打开|切换侧边栏/i`，对目标派发 **pointerdown→mousedown→pointerup→mouseup→click** 完整合成序列（bubbles+composed+clientX/Y）。**实测完整序列能触发 React 展开**——旧结论「CDP element.click() 不触发 React」只针对裸 click，别被吓退。
4. 「点浮层外收起」的 pointerdown 处理器加 `closest('#bw-whale-fab')` 豁免，否则点钮会被判成「点外面」再收起，双切换互相抵消。
5. `geom-matrix.mjs` 同步改（否则发布第 10 项必红）：`toggle()` 优先坐标点 FAB 中心（真事件），找不到退回旧路径；**collapsed 断言从 alpha∈[0.4,0.5] 改为 `o.fab` 存在 + `o.colW`（`*_sidebarCol` 实测宽）<8**——display:none 后 bwAlpha 早退不写值，且 PROBE 的 `_root` fallback 会抓到 left=0 的聊天根；expanded 断言不变（alpha [0.87,0.97]）。

**实测终值**（冷跑，1.33.29 已装）：笔电 collapsed 聊天列 360 / 侧栏轨道 0 / FAB 在；expanded 360 / 280 / 0.92。VM1 collapsed 360 / 轨道 0 / FAB 在；expanded 360 / 280 / 0.92。**VERDICT PASS states=4 fails=0**。

**本轮踩的坑**：
- 往 Kotlin 字符串拼接里插 `bwFab` 函数时漏了收尾 `}`，`extract-injected-js.mjs` + `node --check` 当场抓到（`Unexpected token ')'`）——**改注入段必跑这道闸**，否则要到装机才暴露。
- 装完新 APK 后矩阵首跑冷跑挂死 ~20 分钟（node 活着、adb 命令队列卡住，日志停在 hostsFromPrefs 后）；杀进程重跑即好。流水线内矩阵又撞 240s ENV 超时（rc 仍 10/10，该项标 ENV not blocking），**补跑一次拿到真 PASS 才算数**（同 7.10 ⑤ 规律：装机后瞬时负载）。
- `release.ps1` 不 commit 导致 `export-public` 报 "public already up to date"——先 commit 再导。

**交付**：1.33.29 / 135，APK 16,599,760 B，在线 `?v=135` 确认，更新推送 id `JtUFHoI7RDbV`。

### 7.13 悬浮鲸鱼钮可拖动 + 边缘吸附半隐入（1.33.30 / 136，2026-10-24）

**用户诉求**（m02856）：钮可以拖动，拖到左右边缘就吸附、半隐入边框，点露出来的一部分展开；吸附后隐藏一部分也合理利用空间。

**实现**（仍全在 `WebActivity.kt` 注入段）：
1. 位置模型 `{side:'left'|'right', y:0..1}` 存 localStorage `bwFabPos`（try/catch + `window.__bwFabPos` 兜底）；`bwFabPlace()` 按视口算 left（left 吸附 `-18px`、right 吸附 `vw-26px`，半截 18px 隐入边框）+ top 钳进 `[0, vh-44]`。
2. 拖动：pointerdown 存 `{x,y,l0,t0,moved}` + `setPointerCapture` + 关 transition；**位移一律 `l0+dx`/`t0+dy` 绝对基准**（用 `left += dx` 每帧复利，top 会一路漂到钳位——本轮实测抓到的 bug）；8px 阈值内不算拖动；pointerup 按中心点判边吸附 + 存 LS。
3. 点钮与拖动互斥：`__bwMoved=1` 时 click 吞掉；**pointerup 后 350ms 自动清 `__bwMoved`**——否则拖动松手点不在钮上时 click 不触发、标志残留，**拖后第一次点钮被吞**（实测）。
4. **Android WebView 按松手点派发 click**：「点浮层外收起」在 pointerdown 里收起后，右吸附钮滑到静止手指正下方，松手那记 click 落到 FAB 上又展开（闪一下）。修法：收起动作前置 `window.__bwFabSuppress=Date.now()+500`，FAB click 在抑制窗内直接 return。
5. 验收脚本 `verify/fab-drag-test.mjs`（CDP Input.dispatchTouchEvent 真事件，8 断言）：默认左吸附 -18 / 点钮展开 280 钮全显 6 / 再点收起回 -18 / 拖后右吸附 334,178 / LS 记 right / **右缘点钮展开** / **再点收起** / 刷新位置仍在。**终跑 8/8 PASS**。

**本轮踩的坑**（除上面两个已修的行为 bug）：
- `release.ps1` 没有 `-Deploy` 参数（deploy 是无条件步骤），传 `-Deploy` 会被 PowerShell 前缀匹配成 `-DeployNote` 且吞掉后续参数 → `MissingArgument`。**别照 dsh-app-verify 的写法给 release.ps1 加 `-Deploy`**。
- 本会话 PATH 里排最前的是 git-bash 的 `ssh.exe`（`@dsh-ops\bash-win32-x64\usr\bin`），它不认 Windows 的 `-F NUL` → 流水线 build-vm1 挂 `Can't open user config file NUL`。修法：跑发布链前把 `C:\Windows\System32\OpenSSH` 前置进 PATH（`$env:PATH = "C:\Windows\System32;...;$env:PATH"` 后用绝对路径起 powershell）。
- 从 pwsh 工具起 `.ps1` 时 `-DeployNote "a b"` 引号被吞 → 用**单 token 无空格**的 note（`fab-drag-snap-edge`）。

**交付**：1.33.30 / 136，APK 16,600,452 B，在线 `?v=136` 确认（deploy 步 10/10，更新推送 id `RTAHQ2RTxDE8`），模拟器已装 136。

**追加调优（1.33.31 / 137，同日）**：用户验收后说「吸附后外边只显示 1/3 就差不多了，或者去搜比较好的吸附隐藏方案」。查业界做法（知乎/ZCOOL 悬浮球设计总结：吸附+半隐藏是通行方案；鸿蒙 FloatBall 组件半隐藏态 `opacityHide=0.5`）→ 采纳「**露 1/3（15px，藏 29px）+ 吸附态 opacity .5**」：
- `bwFabPlace`：左吸附 `-29`、右吸附 `vw-15`；收起态 `opacity=.5`，展开态 `1`；transition 加 opacity。
- pointerdown 立即 `opacity='1'`（触摸即恢复全显全透，跟手）。
- **连带坑**：露 1/3 后钮中心 cx 在屏外（left=-29 时 cx=-7），CDP 坐标点屏外无效——`fab-drag-test.mjs` 与 `geom-matrix.mjs` 的 toggle 都要改成**点露出的带内**（`clamp(left+4, 4, vw-4)`），这也是真用户的点法。改完矩阵 **PASS states=4 fails=0**（笔电/VM1 两态聊天列 360、展开侧栏 280/alpha 0.92）。
- 矩阵冷跑又挂死一次（同 7.12 指纹：node 活着、adb 队列卡、18 分钟无输出）——`taskkill 节点 + adb kill-server/start-server` 后重跑即好。
- 交付：1.33.31 / 137，fab-drag-test 8/8（含 opacity 断言），deploy 8/8+矩阵补跑 PASS，在线 `?v=137`。

**发布链坑（1.33.31 当天）**：`geom-matrix` verdict=FAIL 时 `dsh-app-verify.ps1` 的 deploy 步骤**静默跳过**（L513 门：`$Deploy -and 无失败项`），SUMMARY 仍打 `8/8 passed`、`release.ps1` 仍打 `RELEASE COMPLETE`——**APK 没上传、更新推送没发**，用户端毫无感知。当天矩阵 FAIL 的原因是测试脚本点 FAB 中心（露 1/3 后中心在屏外），修好 toggle 后补跑 `dsh-app-verify.ps1 -Deploy` 得 10/10 才真正上线（update-notify id BO5MED2rv2qB）。⇒ **发布后必须核对 SUMMARY 是 10/10 且 update-notify PASS，8/8 = 没部署**。

### 7.14 原生顶栏瘦身 + Quick Return 下滑收起（1.33.32 / 138，2026-10-24）

**需求**：用户 m03322「顶部是否也能做成可隐藏式的…或者把顶部的布局和高度缩小一点」，m03479 截图圈定是**原生顶栏**（「DSH 网页 · 笔电」+「关闭」），不是网页 header。两件事都做：

- **瘦身**：原 bar 实测 390px=97.5css，大头是 Button 默认 48dp minHeight + 10/6 padding。改 `setPadding(dp(12),0,dp(10),0)`、关闭钮 `minHeight/minimumHeight/minWidth/minimumWidth=0` + padding 4dp、标题 16sp→13sp、状态栏 inset 交回 root（bar 不再 fitsSystemWindows，targetSdk34 传统 inset，**不能**双份）。瘦后 ~25css（innerHeight 读数 710↔735，差 25）。
- **Quick Return**（Chrome 地址栏同款）：注入段末尾挂 document **capture** scroll 监听，只认 `clientHeight≥400` 的主滚动容器；下滑过 12px 且 y>120 → 收，上滑过 12px → 回。JS→原生走 `addJavascriptInterface` 单方法桥 `bwNative.barShow(show)`（@JavascriptInterface，页面自托管无注入面）；原生 `setBarShown` 用 ValueAnimator 动画 height 160ms（LinearLayout 里 WebView 随之让出/获得空间）。

**三个坑（都实测踩过）**：
1. **Kotlin psi2ir 栈溢出复发**：注入段是一条超长 `"…"+"…"` 链，新增 17 行拆分操作数直接把编译器栈炸穿（`generateBinaryExpression` 无限递归）。⇒ 新增代码**合并成 2 个长字面量**（文件里已留注释警告）。
2. **幂等门写反**：`setBar(s)`（s=show）写成 `if(hidden===s)return`——初始 hidden=false、要收（s=false）时 `false===false` 直接 return，**永远收不下**。正确是 `if(hidden===!s)return`。症状：桥直调 barShow 有效、滚动路线全程 dh=0，极易误判成「监听没挂」。
3. **加载自动滚到底把栏收走**：聊天页加载完 scrollTop 一次 0→8009 传送跳变，被 QR 当「用户下滑」——截图 m03657 里栏开局就没。修法：注入时记 `t0`，**2.5s 宽限窗内只更新 lastPos 不动栏**（真用户 2.5s 内下滑只是栏不收起，无害）。

**验收**：`verify/qr-bar-test.mjs`（7 断言）——顶栏是原生 View，CDP 里 **window.innerHeight 就是栏态读数**（无歧义）；uiautomator「关闭」钮 bounds 归零作旁证；点 FAB 断言要**把 cx 钳进屏内**（右吸附 cx=vw+7 在屏外，同 7.13 教训）。qr-bar-test 7/7、fab-drag-test 8/8、geom-matrix PASS states=4 fails=0。

**交付**：1.33.32 / 138，APK 16,601,724 B，SUMMARY **10/10**、在线 `?v=138` 确认、更新推送 id `kSvokWa4igdS`，模拟器已装 138。公开镜像 f5475a0。

**工具坑（ops_bash 的 bash-win32）**：adb 参数里的 `/data/local/tmp/...` 会被 MSYS 路径转换改成 `C:\Users\...\bash-win32-x64\data\...` → `No such file`。修法：adb 调用前缀 `MSYS_NO_PATHCONV=1`。

**果冻波动修复（1.33.33 / 139，用户 m03761）**：已在页面最底部、顶栏未隐藏时手指来回上下滑，页面像果冻一样上下波动。探针（`C:\Temp\jelly-probe.mjs`，页内记 scroll 事件流）抓到**无触摸自振**：底部静置也每 ~490ms 翻转一次（8 次），事件流是孤立单跳 `y 3626↔3601 / IH 710↔735`。根因：栏收起/展开改 WebView 高度 25px，聊天页「钉在底部」自动补偿 scrollTop——hide 后 max 3626→3601（y −25 被判上滑 → show），show 后 max 3601→3626（y +25 又被判下滑 → hide），**回声滚动自己养自己**。修法（两层）：**连续两帧同向增量都过 12px 才切换**（真滑动是每 ~50ms 一串同向增量，回声是孤立单跳，天然被拒）+ 切换后 450ms 冷却锁。连带：`qr-bar-test.mjs` 的 scrollStep 从 2 事件改 **3 事件**（y0→中点→y1，前两帧同向才触发）。验收 `C:\Temp\jelly-test.mjs` 6/6（静置 3s 无自振/底部上滑不变/下滑离底仍显示/上滑回底收起且 1.5s 稳定/来回 4 轮全稳定）+ qr-bar-test 7/7 + fab-drag-test 8/8。**教训：改滚动驱动的原生 UI，必须用真 touch 事件 + 页内事件流探针复现，程序化 scrollTop 步进复现不出布局回声**（qr-bar-test 全绿的同时用户真机果冻）。

**新建对话顶栏回不来（1.33.34 / 140，用户 m03906）**：新建对话没有上下文 → 页面不可滚 → 没有「上滑」手势，栏收起后永远回不来。修法：**QR 看门狗**——每 800ms 找一次「clientHeight≥400 且 scrollHeight>clientHeight+50」的可滚主容器，找不到而栏正收起就 `setBar(true)` 复位（SPA 切会话不触发 onPageFinished，只能靠轮询）。验收 `verify/newchat-test.mjs` 7/7：长对话收起 → 侧栏点 **New session**（aria-label 是英文）→ 原生「关闭」钮高度 102 证明复位（**别用 innerHeight 判**——新建对话聚焦输入框弹键盘把 viewport 压到 435，读数全混淆；uiautomator 查原生钮不受键盘影响，BACK 收键盘后再验 innerHeight 回基线）→ 新对话确实不可滚 → 回长对话 QR 正常。jelly 6/6、qr-bar 7/7 无回归。

**凭证卡片手势重做（1.33.35 / 141，用户 m04072）**：旧逻辑「长按头像=立即清空通行证」是误触即丢配置（用户「应该不清空吧…可以进去替换」）。新交互：**点头像=开/关凭证卡片；长按=打开卡片替换（绝不碰配置）；清空=卡片内「清空凭证」按钮+确认框**。卡片新增当前状态行（topic+替换提示）；`tokenCardPinned` 标志防 refresh()（推送到达会触发）把用户手动打开的卡片关掉。验收脚本已收编为 **`verify/gesture-test.sh`（13 项，`bash verify/gesture-test.sh [serial]`）**：uiautomator dump 重试 5 次防启动期空 dump；头像坐标从 dump 的 clickable+long-clickable ImageView bounds 取，别按 dp 心算（状态栏 inset 会让 y 差 ~200px）；**token 断言一律「记基线→比是否被改动」，绝不写死 `tk_test123` 字面值**（见下条坑）；收尾用点头像关卡片，**别用 keyevent 4**（会退到桌面、dump 里没有本 App 节点 → 假 FAIL）。

**这一轮踩的发布链大坑（1.33.35，值得反复看）**：`gesture-test.sh` 早期版本的守卫写成 `grep -q 'name="token" value="tk_'`（SharedPreferences 的 `<string>` 是 `name="token">tk_…` 不是 `value=`）⇒ 判据恒假 ⇒ **每跑一次就往 prefs 追加一条 `<string name="token">tk_test123</string>`**。Android 解析重复键是**后者覆盖前者**，App 实际读到 `tk_test123` ⇒ relay 401 ⇒ `push-received / mid-unique / entry-unread` 三项 FAIL ⇒ `dsh-app-verify.ps1` 的 deploy 门（无失败项才部署）**静默跳过** ⇒ SUMMARY 仍打 `8/8 passed`、`release.ps1` 仍打 `RELEASE COMPLETE`、线上还是旧版。**白跑 4 轮发布**才定位到 prefs。教训两条：① 改 prefs 前先 `adb pull` 备份，出现多项 assert 同时 FAIL 先数 prefs 里有几条 `name="token"`；② 测试脚本断言不能写死测试数据字面值。修完 prefs 后重跑 → **SUMMARY 10/10**（`push-received 1 条 / mid 992277247 / entry-unread / geom-matrix PASS states=4 fails=0 / update-notify qA7DDRgSl3L0`）、线上 `?v=141` Content-Length **16,702,812** = 本机构建字节数、模拟器已装 141。

**回归**：jelly 6/6、fab-drag 8/8、newchat PASS、qr-bar 7/7（**动画缩放=1 时 qr-bar 会假 FAIL**：一次 `cbh=-2`（dump 抛异常）、一次 `dh=13`（未达 ≥16 门）；把三个 `settings put global *_animation_scale` 设 0 后连跑三次全 PASS ⇒ 跑动效断言前先关动画缩放，跑完设回 1）。

### 7.15 长对话滑动卡顿：apply() 读写交错 + 祖先链上溯 + 滚动期静默（1.33.36 / 142，2026-10-24）

**需求**：用户 m04813「我发现有时候对话比较长时，滑动屏幕这些会有些卡顿呢」。

**取证方法（关键）**：三支 CDP 探针（`C:\Temp\jank-*.mjs`，`adb forward tcp:9223 localabstract:webview_devtools_remote_<pid>` → `/json/list` → Node22 原生 WebSocket 驱动）：
- `jank-probe.mjs`：真触摸 fling（Input.dispatchTouchEvent）+ 页内 rAF 帧间隔采样 + PerformanceObserver longtask + 节点/blur 统计。
- `jank-attrib.mjs`：**包 `Document/Element.prototype.querySelectorAll` 与 `window.getComputedStyle`，用 `new Error().stack` 取调用者**——这是把「谁在烧 CPU」钉死的手段，比猜快一百倍。
- `jank-tl.mjs`：longtask 起止时刻对齐 fling/pause 段，判断是「滑动中卡」还是「静置时卡」。
- `jank-ab3.mjs` / `jank-ab5.mjs`：停掉我们的 observer/apply/interval 做 A/B；`jank-blur*.mjs` / `jank-var.mjs`：backdrop-filter / box-shadow 逐项 A/B。

**改前基线**：一次 apply() 对 **919 个元素**逐个 getComputedStyle + offsetWidth/offsetHeight 再写内联样式，**读写交错强制布局**；3 次甩动内 6 个 long task、最长 **748ms**、getComputedStyle 被调 **31516 次**。调用者归因：总量 36144 次里**祖先链上溯独占 35138 次（97%）**——每个元素无条件跑最多 24 层、每层一次 getComputedStyle。另 `bwQrChk` 每 800ms 一次 `querySelectorAll('*')` 全页扫描。

**三处修复（WebActivity.kt 注入段）**：
1. **祖先链上溯收窄 + 按轮缓存**：`ancBigPos` 的两个消费者（isLayout / isPanel）都在 `big&&` 里 ⇒ 非 big 元素完全不算；同一轮内同一祖先只量一次（`pa.__abpGen===window.__abpGen` 命中读 `pa.__abpV`），代数在 apply() 开头 `window.__abpGen=(window.__abpGen||0)+1` 换代。语义与原实现逐位相同。
2. **滚动期静默**：`document.addEventListener('scroll',…,true)` 置 `window.__dshScrolling=Date.now()+220`，滚动停 240ms 后补跑 apply()；`bwPanelBg()` 开头同一道门（置 `__bwBgPend`，由同一 240ms 定时器补跑）。
3. **bwQrChk 降频**：每 4 次才扫一次全页，命中后把主滚动器缓存进 `window.__bwScroller`，后续只验它是否仍可滚。

**改后实测**：getComputedStyle 调用者 35138 → **1919**（apply 主循环）/ 239（isCode 扫描）/ 34。longtask 时间线改前 `[180,184,200,947]`（含 pause 段 947ms），改后 `[196,228,257,69]` **全部落在首滑**，pause 段 0。帧统计（预热两轮后 4 轮交替 A/B）：**首滑 warm0 max=316.7ms/3 个 longtask，warm1 起 max=33.4ms、longtask=0**。

**A/B 结论（重要，避免白改）**：`*{box-shadow:none}` 与 `*{backdrop-filter:none}` 都**无稳定收益**（A 组 4 轮里 1 轮 383ms、B 组 1 轮 550ms，其余全 33.4）⇒ 剩余长任务不是阴影/模糊，是**页面自身首滑虚拟列表初始化的固有成本**，注入层无能为力。页面规模 nodes 4486–5231，blur 元素仅 7 个（blurAreaPx 60028）。

**回归**：qr-bar-test **7/7 PASS**、fab-drag-test **8/8 PASS**、geom-matrix PASS states=4 fails=0。注入 JS 语法闸升级为**逐段校验**：`verify/extract-injected-js.mjs --all`（每段 `new Function` 编译，退出码 0/1/2），当前「共 2 段内联注入 JS，语法错 0 段」（段1 L333-908 20418B、段2 L920-1563 11187B）。

**工具坑**：
- `node verify/extract-injected-js.mjs > f.js 2>&1` 会把脚本写到 **stderr** 的进度行也合进 JS ⇒ `node --check` 报 `SyntaxError: Unexpected identifier 'L333'`。正确写法 `> f.js 2>f.err`。
- `powershell -File verify/bw-iter.ps1` 里的 `ssh -F NUL` 在 bash 下报 `Can't open user config file NUL`（MSYS 路径转换）⇒ 必须用 pwsh 工具跑 bw-iter.ps1。
- 模拟器 `offline` 且 `adb reconnect offline` 无效 → `schtasks /Run /TN emu-selfheal`。
- 测方差前必须**预热一轮**：首滑长任务是页面固有成本，不预热会把「首滑」误判成「修复无效」。

**交付**：1.33.36 / 142，APK 16,703,360 B，SUMMARY **10/10**、在线 `?v=142` Content-Length 16,703,360、update-notify id `G73uAxcQxrCY`，模拟器已装 142。

### 7.16 apply() 几何读：offsetWidth 是瓶颈 + 并集只量一次（1.33.38 / 144，2026-10-25）

**需求**：承 m05233「操作和响应更丝滑」。1.33.37 已把长对话滑动期长任务从 748ms 降到 ~33ms 稳态（§7.15），本轮继续压 `apply()` 单轮成本。

**取证方法（这轮的核心手段是「常量替换 A/B」）**：单次同步 `window.__dshApply()` 外面包 Profiler（`C:\Temp\apply-prof2.mjs`）只能看到 `(program)` 占 66%，看不出具体是哪一行。真正定位靠**把可疑表达式逐个替换成常量再测**（`C:\Temp\apply-bench3.mjs` / `apply-bench4.mjs`）：
- base=460ms；`setProperty` 变空函数=452ms；`getComputedStyle` 换常量=431ms ⇒ **写与样式读都不是瓶颈**。
- `offsetWidth`+`offsetHeight` 换常量=**32ms**；`getBoundingClientRect` 换常量=315ms；两者都换=29ms；base2=478ms ⇒ **offsetWidth/offsetHeight 独占 ~430ms**。
- 纯读成本（`C:\Temp\read-cost.mjs`，n=1237）：rect 147/134ms、**offw 235/262ms**、gcs 只有 7ms ⇒ offsetWidth 走 WebView 绑定层单次约 0.19ms，是 rect 的近两倍。

**等价性验证（改判据之前必须做）**：`C:\Temp\wh-equiv.mjs` 对 1237 个元素同时取 rect 与 offset：四舍五入后 **dw=0 dh=0**，`big` 判定 **dclass=0**。`C:\Temp\tf-scan.mjs`：全页 transform 元素仅 **11 个且全为 translate**（matrix 的 a、d 都是 1，无缩放），其中 8 个连 rect 与 offsetWidth 都逐位相同。

**两处改动（`WebActivity.kt` 注入段）**：
1. **几何预读**：主循环里 `e.offsetWidth/e.offsetHeight` 提前成一次批量 `getBoundingClientRect()`（一次拿两个值），结果存 `gw[]/gh[]`，循环内改用数组 —— 顺带消除循环内「读-写-读」交错。
2. **并集只量一次**：`_cbn` 的 `cbSet` 原本另起一趟 `querySelectorAll` + 逐个 rect（≈130ms/轮）。实测两个集合高度重叠（`C:\Temp\set-overlap.mjs`：nA=1237、nB=1131、**nU=1257**、onlyB=20）⇒ 预读改成遍历**并集**、把 w/h 记在元素 expando `__dshGW/__dshGH`（与注入里 `__dshGlass`/`__cbOk`/`__abpGen` 同一做法），cbSet 只挑不再量。判据（选择器与 `>vw*0.5 && >vh*0.5` 阈值）一个字没改。

**收益**：`C:\Temp\apply-now.mjs` DIRECT 447ms → **191/197ms**；`apply-prof2.mjs` 的 `getBoundingClientRect` 计数 **2369 → 1258**（正好等于并集大小），`off` 计数 **1226 → 0**。帧统计 `jank-probe.mjs`：FLING p50=16.7 p90=33.4 max=100。

**陷阱（写进注释与 skill）**：
- **别**在预读里加 `getComputedStyle(e).transform` 判是否有 transform：gcs 取 transform 一趟 1237 个要 **110~122ms**，而 rect 全量只要 142ms（`C:\Temp\pre-variants.mjs`：plain 268 / rectonly 142 / mix 267），加了判据等于没省。
- WeakMap 预算几何反而更慢：预算一趟 269ms 比省下的多（`apply-bench5.mjs`：base=402 warm=174 base2=454 warm2=158 preMs=269）⇒ 用 expando 而不是 Map。
- 「贴阈值补读」不可行：near（±6px 内）有 743 个，补读成本与全量相同（`near-thresh.mjs`，diffs=0）。

**回归**：`dsh-app-verify.ps1` 两次 **8/8**，发布 **10/10**（geom-matrix PASS states=4 fails=0）。注入 JS 语法闸：`node verify/extract-injected-js.mjs > C:/Temp/bw-narrow.js 2>C:/Temp/bw-extract.err; node --check`（进度行走 stderr，否则合进 JS 报 SyntaxError）。

**交付**：1.33.38 / versionCode 144，APK **16,603,608 B**，在线 `https://ntfy.cpyh.xyz/dl/dsh-push.apk?v=144` Content-Length 16,603,608（逐字节一致），update-notify id `tY6Zgk0CeX5e`。

### 7.17 重进 WebActivity 恢复到「最后手动进入的对话」（1.33.39 / 145，2026-10-25）

**需求**（用户 m06190）：从通知点开进的是推送那个会话；之后手动切到别的会话，退出再进，进的**还是推送那个**。应该回到「我最后使用的那一个」。

**为什么不能存 URL**：DSH Web 没有会话路由，切会话只改 DOM；`host-plugin/lib/client.js:294` 的 `revealFromHash` 在到位后还会 `history.replaceState(null,"",pathname+search)` 把 `#session-…` 抹掉。⇒ 唯一可读的会话钩子是 DOM：`[data-conversation-session]`（含 `session-` 前缀，全页仅 1 个）。

**三处改动**
1. `DshHosts.kt`：`SESS_PREFIX="sess:"`、`lastSess(ctx, hostId)`、`saveLastSess(ctx, hostId, sid)`，都走 `PushService.PREF`（`"dshpush"`）；按 `host:port` 分开存（三台宿主会话 id 互不相干）。
2. `WebActivity.kt` 的 `bwNative` 桥新增 `@JavascriptInterface fun saveSess(sid:String?)` → `DshHosts.hostOf(lastUrl)` → `saveLastSess`，log tag `dshsess`。
3. `WebActivity.kt` 注入段（QR 的 `setInterval(bwQrChk,800);` 之后、`})();` 之前）：`__bwSess` 守卫 + `bwSess()` 读 `[data-conversation-session]`，`document.hidden` 直接 return，值变了才 `bwNative.saveSess(v)`；`setTimeout(600)` + `setInterval(1000)`。

**恢复判据（关键设计）**：`onCreate` 里 `savedInstanceState != null` 才用存盘会话重写 URL 的 fragment（`restoreSessUrl`，正则校验 `^session-[0-9a-f]{8}-…{12}$`，只换 `#` 段、绝不动 path/query 因为 token 在路径里）。三路都不误伤：新点通知（进程已死也是新任务栈）`savedInstanceState == null` → 尊重 intent；活着点通知走 `onNewIntent` 不经过这里；只有「进程被回收后由任务快照重建」才重写。

**注入段坑**：`if` 块的 `}` 与 IIFE 的 `})();` 之间必须是 `}}`——写成单个 `}` 会让 `node --check` 报 `SyntaxError: Unexpected token ')'`（看起来像别的错）。

**怎么才真能杀掉进程（整轮最大的坑）**
- `adb shell am kill <pkg>` **无效**（pid 不变）：只杀「可安全回收」的后台进程，且我们有常驻 PushService。
- `adb shell run-as <pkg> kill -9 <pid>` **也无效**：pid 立刻变了（服务把它拉起），activity 栈已清 ⇒ 测不到目标状态。
- 正确：adbd 已 root 时 `input keyevent KEYCODE_HOME` → 等 3.5s → `adb shell kill -9 <pid>` → 等 2.5s。此时 Activity 销毁但任务栈保留（`Task{...#1190 sz=2}`，Hist#1=WebActivity，`visible=false`），正是「进程被回收后由任务快照重建」。
- PowerShell 里 `(& $adb ...).Trim()` 遇到空输出会抛「不能对 Null 值表达式调用方法」⇒ 先赋变量再判空。

**对照组必须带 flags**：裸 `am start -n .../.WebActivity --es url` 测「新点通知」会 FAIL（停在旧会话），因为任务被 brought-to-front 走既有实例。要加 `-f 0x30000000`（= `NEW_TASK|SINGLE_TOP`，与 `PushService.kt:353` 一致）。

**验收（双路径实测）**
- 主场景：切到 Y → pref 写成 Y（logcat `save host=… sess=Y`）→ HOME + root `kill -9` → 点图标回任务 → logcat `restore host=<tailnet-vm1>:3080 sess=session-7524e69f-…`、页面实际停在 Y ⇒ **PASS**。
- 对照：带 `-f 0x30000000` 点通知 → **进 X（推送会话）PASS**。

**发布事故与修复（重要，属于流水线而非 App）**
首次发布 `screenshot` 报 FAIL、deploy 被静默跳过（在线仍是 16603608 的旧包），而 `SUMMARY` 却打 `8/8`。处理：
1. drive 模板的 `exec-out screencap` 改成**重试 3 次**并打 `SHOT_TRY=n BYTES=`（`adb root`/模拟器 ladder 刚重启 adb server 时 exec-out 偶发 0 字节；手工复现同形命令 1,062,780 B 正常）。
2. deploy 闸门与 SUMMARY 改为**共用同一份 `$failRows`**（`:530`），并在其中一方跳过时**显式记一行** `[FAIL] deploy - SKIPPED - earlier failure(s): …`，杜绝「跳过部署却打满居」。
3. 加诊断行 `DBG rows=N fail=N [...]`。
重跑：**SUMMARY: 10/10 passed**，`DBG rows=8 fail=0`，deploy `?v=145` 在线 **16,604,700 B** 与本地一致，update-notify id `JDSPyXsUiNjA`。

**交付**：1.33.39 / versionCode 145；私有仓 `d1041c6`；公开镜像 gitee/github/origin/github main 全部 `44bee41`。

---

### 7.18 实例选择器也恢复「最后手动进入的对话」（1.33.40 / 146，2026-10-25）

**需求**（用户 m06924）：主页「进入哪台 DSH」选择器点某台设备时，也要落到**那台设备**上次停留的对话（7.17 只修了「重进 WebActivity」这一条路，选择器这条没覆盖）。

**新增 revive 开关**
- `MainActivity.kt:522` `private fun openWebUrl(url: String, revive: Boolean = false)`，`putExtra("revive", revive)`。
- 只有**实例选择器**（`:363` `.setItems(labels) { _, i -> openWebUrl(hosts[i].url, revive = true) }`）传 true。
- 消息卡片两处调用（`:941`、`:1001`）不传 ⇒ 保持各自的 `#session-<uuid>` 精确落点。

**★ 关键坑：hosts 里存的 URL 本来就带 `#session-` 片段**
推送时 `host-plugin` 的 `webUrl(sessionId)` 会把**最后一次推送**的会话 id 拼进链接，`DshHosts` 原样存下来。所以最初判据写成「`revive && url0.indexOf('#') < 0` 才补」**完全不生效**——选择器点进去的 URL 永远有片段，restore 从不触发（logcat 里连 `restore` 行都没有，只有页面自己报的 `save`）。
正确判据：`revive` 时**无条件** `restoreSessUrl()`（该函数只替换/追加 `#` 段，path 与 query 不动，token 安全）。语义上也该如此：hosts 里那个片段是「最后被推送的」，不是「最后一次停留的」。

**两处调用点**（`WebActivity.kt`）
- `onCreate`（`:1840`）：`val url = if (savedInstanceState != null || revive) restoreSessUrl(url0) else url0`
- `onNewIntent`（`:2012`）：`if (revive) u = restoreSessUrl(u)` —— 窗口活着时从选择器切到另一台也生效。

**构建坑：psi2ir StackOverflowError**
改 `WebActivity.kt` 后构建炸在 `BackendException: Backend Internal error: Exception during psi2ir / Caused by: StackOverflowError`，`File being compiled: WebActivity.kt`。根因是那条 320+ 段的巨型 `"+"` 字符串链（注入用 JS），Kotlin 前端按左结合递归生成二元表达式，默认线程栈（512K~1M）被打穿。
修法（`android-app/gradle.properties`）：`org.gradle.jvmargs=-Xmx4g -Xss8m` + 新增 `kotlin.daemon.jvmargs=-Xmx3g -Xss16m`。
注意：**psi2ir 只在「文件变了需要重新编译」时触发**，所以这类炸栈常常在改完代码/升版本号时才冒出来，而不是每次都炸。VM1 上还要先 `gradle --stop` + `pkill -f KotlinCompileDaemon` 清掉旧 daemon（`C:\Temp\vm1_build.sh`）。

**验收（三路径实测，均 logcat tag `dshsess`）**
| 路径 | 命令形态 | 期望 | 实测 |
|---|---|---|---|
| 选择器 → 新进（进程已死） | `--ez revive true`，URL 自带 `#session-9999…` | 覆盖成存盘会话 | `restore host=<tailnet-vm1>:3080 sess=session-2b596205-…` ✅ |
| 消息卡片（无 revive） | 同 URL，不带 `--ez revive` | 原样，**不出现 restore 行** | 无 restore 行 ✅ |
| 窗口活着时切另一台 | 先 214.91，再 `--ez revive true` 230.18 | `onNewIntent` 里 restore | `restore host=<tailnet-vm1>:3080 sess=session-2b596205-…` ✅ |
- UI 实点也验过：主页「DSH 入口」(808,439) → 选择器第二项 (720,1492) → 截图确认真进到测试 VM1 的对话页，标题「DSH 网页 · 测试 VM1」。

**注入 JS 语法闸（每次改注入段必跑）**
```
cmd /c "node verify\extract-injected-js.mjs > C:\Temp\bw-narrow.js 2> C:\Temp\bw-extract.err"
node --check C:\Temp\bw-narrow.js
```
⚠ 必须用 `cmd /c` 做重定向：直接在 PowerShell 里 `>` 会写成 **UTF-16**，`node --check` 报 `SyntaxError: Invalid or unexpected token`（看着像 JS 坏了，其实是文件编码）。另 `> /c/Temp/...` 在 PowerShell 下会被解析成 `E:\c\Temp\...`（PS 不认 MSYS 路径）。

**发布**：`release.ps1 -Version 1.33.40 -VersionCode 146 -DeployNote "instance picker restores last used conversation"`
- **SUMMARY: 10/10 passed**，`DBG rows=8 fail=0`，geom-matrix `verdict=PASS; states=4 fails=0`；apk 16,605,000 B。
- 在线 `?v=146` Content-Length **16,605,000** 与本地一致；update-notify id `f7a2V0xXO8yk`。
- 私有仓 `a1d5c35`。

**剩余已知限制**：选择器路径恢复的是「那台设备最后一次停留的会话」；如果该会话在宿主侧已被删除（页面打不到），页面会自己回到新会话页并覆盖存盘值——这是预期退化，不会卡死。

## 7.19 v1.33.41 / versionCode 147：切完即走的存盘竞态（用户 m07251）

**需求**：用户报了 1.33.40 之后仍存在的一个窗口——
> 「我发现手动切换了对话，但是没有在切换的对话里面发送消息，从主页进来还是之前标签那个对话」

即「切到某个对话 → 没发消息 → 直接点关闭回主页 → 再从『DSH 入口』选设备进来」，进来的还是上一个对话。

**为什么两条路径都没命中**（这是整轮真正的收获）
1. 页面切会话**不改 URL**（DSH Web 无路由，host-plugin 的 `revealFromHash` 还会 `history.replaceState` 抹片段），App 只能靠注入脚本 1s 轮询 `[data-conversation-session]` 回传存盘。用户「切完几百毫秒就走」时，那一拍还没轮到 ⇒ 盘上停在上一个会话 ⇒ 再进来自然弹回旧对话。这是**写盘时机**问题，不是恢复逻辑问题。
2. 反向也有坑：为了修上面这条而加的「本次要恢复到 X 时，落地前上报的过渡会话不许覆盖存盘」闸门，会把「刚进来（正在恢复 X）就手动切到 Y」的那次上报也吃掉 ⇒ 存盘停在 X，用户切了不生效。**闸门必须只拦第一次**。

**三处改动**（`android-app/app/src/main/java/xyz/cpyh/dshpush/WebActivity.kt`）
- 注入段（现 :957-976）：轮询 1000→**400ms**；新增 `bwSessFlush()` 并挂 `visibilitychange`（hidden 时）、`pagehide`、`beforeunload` 三个事件——「切完即走 / 退后台 / 页面卸载」任一发生就地冲一次盘。单条 `querySelector` 实测 <0.1ms，加频不影响性能线（§7.16 的滑动指标未变）。
- `saveSess`（现 :219-252）：写盘闸改为**只拦一次**——`restoreSkip` 计数，第一次「≠ restoreTarget 且在 8s 窗口内」的上报跳过并置 1；第二次直接认页面（`user switch while restoring, accept v=…`）并解除闸门。落到目标时立刻 `landed v=… (gate off)` 解除。
- `restoreTarget/restoreAt/restoreSkip` 三个字段（现 :82-92）；`onCreate`（现 :1885 附近）与 `onNewIntent`（现 :2098 附近）各设一次、`restoreSkip=0` 复位。**`onNewIntent` 只在 `revive=true` 时设 `restoreTarget`**（点消息卡片精确落点不设闸）。

**验收（模拟器 emulator-5554，cdp 探针 C:\Temp\s41*.mjs / s42a.mjs）**
| 场景 | 期望 | 实测 |
|---|---|---|
| 切 B → 等 2s → 关闭 → 选择器进 | 恢复 B | PASS |
| 切 B → **立刻**关闭（抢在轮询内）→ 选择器进 | 恢复 B | PASS（靠 flush） |
| 从选择器进入（恢复 X）→ 立刻手动切 Y → 关闭 → 进 | 恢复 Y | PASS（靠「只拦一次」） |
| 新点通知（带 `-f 0x30000000`）| 仍进推送会话 | PASS（不受影响） |

**发布**：`release.ps1 -Version 1.33.41 -VersionCode 147 -DeployNote "restore last used conversation fixes"` → **SUMMARY: 10/10 passed**、`DBG rows=8 fail=0`、geom-matrix `PASS states=4 fails=0`、apk **16,709,111 B**、在线 `?v=147` Content-Length 一致、update-notify id `yiExPbKsHsaT`；私有仓 `c21a0cd`，公开镜像 `3267fcb`（gitee/github/origin/github main 四处一致）。

**工具坑（本轮新增）**
- `adb shell am kill` / `run-as … kill -9` 都杀不掉本 App（有常驻前台 Service，am 会拉回来）：要造「进程被回收但任务栈保留」的状态，必须 `input keyevent KEYCODE_HOME` → 等 3.5s → `shell kill -9 <pid>`。
- 对照组测「新点通知」必须带 `-f 0x30000000`（= `NEW_TASK|SINGLE_TOP`，与 `PushService.kt:353` 一致），否则任务只被「brought to front」而走既有实例，会误判成 FAIL。
- `input tap 1310 108` 会点到 GMS 的 add-account 报错页（标题栏「关闭」真坐标由 uiautomator 取：**`(1296,183)`**）；`uiautomator dump` 的中文在 PowerShell 里是 GBK 乱码但 `bounds` 可用。
- 模拟器偶发掉线（`device not found` → 自动重启 → `offline` → 约 12s 后 boot_completed=1）；探针里对 `json/list` 拿不到要有重试。

## 7.20 两轮制发布流程 + verify 工具箱（2026-10-25，用户 m08061/m08106）

**用户改的流程（从这一版起生效）**
> 「首轮你只改代码，编译发包我自己去下载测试，如果有问题第二轮你再开模拟器去验证复现，还有你自己想办法优化时间提高效率，现在的时间长得难以接受」
> 随后纠正：「是你改代码编译发包，我去下载测试」

⇒ 首轮 = 改码 + 构建 + **上传发包**（用户自己装真机测）；用户报问题才进第二轮开模拟器。首轮**不跑** install / push / assert / screenshot / geom-matrix。

原因：`dsh-app-verify.ps1 -Deploy` 是**全量闸**（起模拟器→安装→推测试通知→断言 prefs→截图→四态几何矩阵），每轮 120–250s，而且验的是注入层、不是用户真机。首轮根本不需要。

**新脚本 `verify\release-fast.ps1`（首轮用这个）**
四步：幂等版本同步 → vm1 `gradle assembleDebug` 并取回 apk → scp 到 aliyun dl 目录 + `?v=<versionCode>` SHA256 比对 → ntfy update 通知 → `export-public.ps1`。
参数：`-Version -VersionCode -DeployNote -NoNotify -NoPublish -SkipExport -SkipOnlineCheck -DryRun -BuildTimeoutSec`。
实测（2026-10-25，1.33.41/147）：**构建+取回 16 秒**（全量链 120–250 秒）。
坑：脚本内所有 ssh/scp 一律走 `cmd /c "..."`——PS 5.1 把 ssh 输出管道进 Out-String 会**永久挂死**（2026-10-13 实测 34 分钟）；`-Deploy` 会被前缀匹配成 `-DeployNote` 而吞掉参数，本脚本用 `-NoPublish` 避开这个词。

**新工具箱 `verify\{cdp,state,ui}.mjs`（第二轮用这个，别再写一次性 C:\Temp 脚本）**
- `cdp.mjs`：唯一的 CDP 连接器。此前 21 个 verify/*.mjs 各抄一份 adb forward + /json/list + WebSocket，其中一份还吞掉了 CDP 真实错误只报 `Error: cdp`（某轮烧掉约 40 分钟）。导出 `connect()`（返回 `{ws,ev,evOr,send,close,pid,port}`）、`sleep`、`adb`、`adbTry`、`shot`。失败消息一律带真实原因（pid / json list / ws error）。
- `state.mjs`：`snapshot(c)` 一次拿全状态（url/hash/sess/sessCount/fab/side/rows/sessRows/innerW/innerH/nodes/title/hidden），`waitFor(c,pred,ms)`、`waitReady`、`waitSess`。此前为同一个问题（页面停在哪个会话）写了 6 个脚本。
- `ui.mjs`：按**语义**驱动原生 UI——`dump()` 解析 uiautomator XML（bounds 本来就是物理像素，`input tap` 直接吃），`waitText/tapText/tapDesc/pickInstance/closeWeb/openDshEntry/focus/waitFocus`。此前 19 次手算 `input tap` + 5 次 uiautomator 重算 + 9 次截图肉眼确认。
- `smoke-kit.mjs`：自检（connect/snapshot/dump/waitText 正负例/shot）。2026-10-25 实测：connect 0.2s、snapshot 0.2s、dump 2.6s、waitText 命中 2.5s、shot 830KB。
- 硬事实：`uiautomator dump` 的中文在 PowerShell 里是 GBK 乱码，但**在 Node 里按 utf8 读 XML 就正常**；`adb pull` 的 "1 file pulled" 进度行在 stderr，会触发 PS 的 NativeCommandError，必须吞掉 stderr。

**当轮自查（用户问「为什么用了两个多小时」）**
第三段需求 149.0 分钟 / 272 模型步 / 271 工具调用，拆分：模型往返 **89.3min（59.9%）**、on-device 取证 34.4min（23%）、构建发布 4.6min（3.1%）、读码 3.0min、**改码 0.13min**。最贵的浪费：①同一问题写了 6 个探针脚本、全程 38 个 C:\Temp\*.mjs / 跑 31 个；②像素坐标驱动 UI；③同一 bug 误判两次（差别只在读 pref 的时刻）。
⇒ 约束：**首轮 e2e ≤15min 出结论、临时脚本 ≤3 个、工具调用 ≤120 次**。可达水位：同类需求 40–55min。

## §7.21 悬浮鲸鱼钮吸附露出比例 1/3 → 1/2（v1.33.42 / versionCode 148，2026-10-25）

**需求**：用户 m08310「试试把左边侧边栏的悬浮按钮在吸附时之前只露出 1/3 改为露出 1/2，因为 1/3 有时候点不到」。
根因：1.33.31 定的「露 1/3」= 44px 钮只露 **15px**、藏 29px，真机手指点屏边 15px 宽的半圆容易落空（模拟器上点带内 x=4 还能中，真机不行）。

**改动（唯一一处逻辑，`WebActivity.kt` 的 `bwFabPlace`）**
- 左吸附 `left: -29 → -22`；右吸附 `left: vw-15 → vw-22`；初始 `cssText` 的 `left:-18px → -22px`。
- 44px 钮 ⇒ 露 22px = **正好一半**；半透明 `.5`、拖动、吸附判定、localStorage 持久化全不变。
- 注释里钉死版本溯源（v1.33.31 定 1/3、v1.33.42 改 1/2），避免以后再被当成 bug 改回去。

**连带要改的测试断言（几何变了就必改，否则自测假 FAIL）**
- `verify/fab-drag-test.mjs`：四处坐标 `-29 → -22`、`vw-15 → vw-22`；点钮的 x 从 `r.x+4` 改成 `r.x+8`（露出带更宽，取带内靠里一点更稳）。
- `verify/newchat-test.mjs`：两处 `r.left+4` 改为 `Math.min(Math.max(r.left+8,8),window.innerWidth-8)`（吸附态钮右缘可能越界，必须夹进屏内）。
- `verify/geom-matrix.mjs`：`toggle()` 的钳位逻辑本身不用改（本来就把 cx 夹进 `[4, vw-4]`），只更新注释。

**验收与发布（首轮流程，没开模拟器）**
- 注入 JS 语法闸：`node verify/extract-injected-js.mjs > C:\Temp\bw-narrow.js 2>C:\Temp\bw-extract.err; node --check` → **3 段、语法错 0 段**。
- `verify\release-fast.ps1 -Version 1.33.42 -VersionCode 148 -DeployNote "fab edge reveal 1/2"` → 构建 32s、**全链 51s**；`publish: OK ?v=148 (200 16606404, sha256 matches)`；update-notify id `h2nR7RwsOBIA`。
- 私有仓 `ed910d5` 已推 gitee；公开镜像四端 `4aa8111`。
- 待用户真机验收（首轮流程：我发包，用户自己测）。

## §7.22 网页原生顶栏改为浮动卡片条（v1.33.43 / versionCode 149，2026-10-25）

**需求**：用户 m08435「接下来优化一下顶部的标签栏，感觉风格和我们整体有点不搭呢」，随后 m08451 圈定「显示 DSH 网页 · 笔电 和 关闭按钮那个标签栏」——指 `WebActivity` 的**原生顶栏**，不是网页里的会话标签。

**改前形态（根因）**：标题「DSH 网页 · 笔电」是一行裸 13.5sp 文字直接浮在壁纸色上（`barBox` 无背景、无内边距），右侧「关闭」单独一颗 `bg_pill` 胶囊。既没有底板，也和主页的消息卡片语言脱节。

**改动（`WebActivity.kt` + 新 drawable）**
1. 新增 `android-app/app/src/main/res/drawable/bg_bar.xml`：`?attr/dshCardBg` 实底 + 18dp 圆角 + 1dp `?attr/dshCardStroke` 描边——与消息卡片同源，深浅六主题自动跟随（`themes.xml` 12 处均已定义这两个 attr）。
2. `bar`（LinearLayout）：`setBackgroundResource(R.drawable.bg_bar)` + `elevation=2dp`，内边距 `10/5/5/5dp`。
3. 左侧新增 17dp `ic_stat_whale` 图标，`setColorFilter(c(R.attr.dshAccent))`、`alpha=0.9`、`rightMargin=8dp`——和主页顶部头像位置呼应。
4. 关闭钮保持 `bg_pill`（13/4 内边距），仍在同一条卡片右端。
5. **动画关键坑**：`setBarShown` 是动画 `topBar.height → 0`。外边距**必须放在 `bar` 自己身上**（`FrameLayout.LayoutParams.setMargins(10,5,10,4)`），**不能给外层 `barBox` 加 padding** —— 后者收到 0 高度后 padding 还在，会留一道收不掉的空档（Quick Return 就废了）。

**验收与发布（首轮流程，没开模拟器）**
- `verify\release-fast.ps1 -Version 1.33.43 -VersionCode 149 -DeployNote "web top bar card style"` → 构建 32s（apk 16,607,313 B）、**全链 53s**；`publish: OK ?v=149 (200 16607313, sha256 matches)`；update-notify id `xoQRiyUZIDne`；`export: public already up to date`。
- 私有仓 `3450e47` 已推 gitee。
- 硬坑：`powershell -File verify\release-fast.ps1` 在 **bash** 里跑会被吃掉反斜杠（`verifyrelease-fast.ps1` 找不到），必须用 **pwsh 工具**。
- 待用户真机验收（首轮流程：我发包，用户自己测）。

### §7.22.1 修正：那圈灰不是卡片背景，是卡片**外边距露出的壁纸**（v1.33.44 / versionCode 150）

**用户反馈**（m09845）：「但是感觉顶部栏还有一圈灰色的背景呢」。

**像素取证**（对用户截图 1380×3036 逐点采样，`System.Drawing`）：
| 位置 | 颜色 | 含义 |
|---|---|---|
| 状态栏条 | `#F3F8FC` | window background |
| 卡片左右 10dp 外边距 | `#EEEDF3` | **浅色主题壁纸**（day 场景底色） |
| 卡片内部 | `#FCFCFE` | `dshCardBg`(#CCFFFFFF) 叠壁纸 |
| 卡片下方网页区 | `#F8F7FC` | 网页玻璃 |
⇒ `#EEEDF3` 与 `#F8F7FC` 差一档，围着圆角卡片就形成**一道灰框**。不是 `bg_bar` 画错，是**留了缝**。

**改法（`WebActivity.kt` + `drawable/bg_bar.xml`）**
1. `bg_bar.xml` 由「圆角 18dp + 1dp 四面描边」改为 **`layer-list`：通栏实底 + 仅底部 1dp 细线**。
2. `bar` 去掉 `elevation`（卡片版留下的投影在浅壁纸上也是一圈灰），内边距 `14/6/8/6dp`。
3. `barBox.addView(bar, FrameLayout.LayoutParams(-1,-2))` —— **零外边距**，顶到屏幕左右边。
4. 动画不变：`setBarShown` 仍动画 `topBar.height`；通栏后没有 margin 残留，收起到 0 天然干净。

**发布**：`release-fast.ps1 -Version 1.33.44 -VersionCode 150` → 构建 32s、全链 70s、apk 16,607,181 B、`?v=150` sha256 一致、update-notify `D8ccZ2NCxqaP`。
**教训**：给原生栏加「浮动卡片」外观时，四个方向的外边距会**露出壁纸**；壁纸色与网页玻璃色不同，就必然出现一圈"不属于任何控件的颜色"。要么通栏、要么让容器背景与页面同色。

## §7.23 输入框卡片"时不时变深"（v1.33.45 / 151）

**用户反馈**（m10025）：「你看输入框有时候感觉颜色变深了呢」+ 两张真机截图。

**根因**：卡片背景是 `rgba(255,255,255,0.15)` —— alpha 只有 0.15，**卡片最终颜色几乎完全由它背后是什么决定**。
背后是浅色页面区时接近 248，滚到立绘的深蓝头发/裙子上时掉到 226，肉眼看就是"输入框时不时变深一块"。
不是某个控件被写错了色，是**半透明卡片 + 会动的背景**必然产生的浮动。

**量化**（模拟器 emulator-5554，笔电实例，卡片 321x98，取卡片下带亮度，5 个滚动位置）：

| 组合 | 亮度范围 | spread |
|---|---|---|
| 0.15 + blur(12px)（旧） | 226 ~ 248 | **21.9** |
| 0.15 + blur(20px) brightness(1.20) | 241 ~ 248 | 6.3 |
| **0.20 + blur(20px) brightness(1.25)（采用）** | 242 ~ 248 | **5.9** |
| 0.30 + blur(16px) brightness(1.10) | 239 ~ 248 | 9.5 |
| 0.45 + blur(16px) | 236 ~ 249 | 13.6 |

**两个杠杆缺一不可**：抬 alpha 让白底占比变大；`backdrop-filter` 里加 `brightness(>1)` 把透上来的暗背景整体提亮。
**只加 blur 没用** —— 实测 12 / 28 / 44px 三档 spread 都是 ~16，模糊只是把深色糊开、并不提亮。

**改动**（`WebActivity.kt` 0.45 通道里）：`isCbm` 分支 `ga` 0.15→**0.20**，并单独给它
`backdrop-filter: blur(20px) brightness(1.25)`（`-webkit-` 同值）；其余元素仍是 `blur(12px)`。
`__dshWhy` 仍记 `'bg15'` —— 下游清理逻辑按这个标记认卡片，改名会漏清。

**取证方法（可复用）**：CDP 里把 `window.__dshApply` 换成空函数冻结注入器 → 直接写内联 `!important` 覆盖卡片色
→ 逐个滚动位置 `screencap` → PIL 取卡片下带（避开输入行文字）算平均亮度 → 比 spread。
**判定只看 spread，不看绝对值**：目标是"不随滚动变化"，不是"更白"。

**发布**：`release-fast.ps1 -Version 1.33.45 -VersionCode 151` → 构建 35s、全链 56s、apk 16,607,217 B、`?v=151` sha256 一致、update-notify `EbsQ6J6SZ6FQ`。

**教训**：给会动的背景上的元素写半透明底色时，**必须同时约束它透出什么**（提亮/降饱和/加实底），
否则"同一个控件在不同滚动位置呈现不同颜色"是必然结果，用户只会描述成"有时候颜色变深了"。

### §7.22 输入框卡片变高（v1.33.48）：工具栏换行 → 插件按钮降级成图标

**用户反馈链**
- m10371「为什么当前对话输入框变大了呢，其他对话是正常的」→ 1.33.46 修了「草稿纯空白行撑高」，无效。
- m10597「安装最新版后也一样的输入框比之前大，但是我发现我把专家那个插件关闭后就正常了」→ 指向 `@michengai/dsh-agency-agents`。
- m10852（看过 1.33.47）「虽然可以左右滑，但是区域太小都挤一堆了」→ 1.33.47 的 nowrap 方向被否。

**结构**：`_card` = 文本区 + `_row`（`flex-wrap:wrap`、`justify-content:space-between`），
`_row` 下左 `_tools` / 右 `_trailing`。专家插件经 slot `conversation.input.left` 往 `_tools` 插
一个 80px 带文字的按钮 ⇒ `_tools` 80→168 ⇒ 一行放不下 ⇒ 折两行 ⇒ 卡片 98→138、行高 42→82。

**1.33.47（错）**：`_row{flex-wrap:nowrap}` + `_tools` 横向滚动。345css 下 `space-between`
把空余宽度全给了 `_trailing`（124→209），`_tools` 只剩 70px 可见 ⇒ 用户说"挤一堆"。

**1.33.48（对）**：两级。
1. 量 `need=_tools.scrollWidth+_trailing.offsetWidth+12` vs `avail=_row.clientWidth-padding`；
   超了就把 `_tools` 里**带 svg 的第三方按钮**降级为纯图标（`font-size:0`+`width/min-width:28px`
   +`padding:0`+`gap:0`+`justify-content:center`），80→28。跳过 `_add` / `_modes`（原生控件）。
2. 仍超才 `nowrap` + `_tools` 滚动 + `_trailing{flex:0 0 auto}` 兜底；恢复时清内联样式。

**验证矩阵**（模拟器 + `Emulation.setDeviceMetricsOverride`）：320/345/360/393 css × 0/1/2 个假插件，
card 全部收敛到 98（360/393 本来就不用动）。**关键**：不把视口压到 345 就复现不出来——
默认 360css 一行放得下，会误判"已修好"。

**发布**：`release-fast.ps1 -Version 1.33.48 -VersionCode 154`，apk 16,608,361 B，
`?v=154` sha256 一致，update-notify `QXaCBaXRgMY7`；公开镜像四端 `14bf119`；私有仓 `ff9e3e6`。

### §7.23 输入框卡片再次变高（v1.33.49）：判据改成「看几何折行」而不是「算宽度和」

**用户反馈**（m11076）：「最开始是正常的，但是我点一下专家的那个星星图标后又不对了」+ 两张 1380x3036 截图。
点星标只是**打开专家面板**（`.aag-menu`，绝对定位 321x168，不是行内元素），
但同一时刻模型 pill（`_standardControls`）从 46px 展开成完整模型名 137px
⇒ `_tools` 168 + `_trailing` 187 + 12 = 367 > avail 290 ⇒ 折行 ⇒ 卡片 138。

**1.33.48 为什么漏判**：判据是 `need = tools.scrollWidth + trailing.offsetWidth + 12 > avail`。
问题有两层：
1. `_tools` 里插件的包裹层是 `display:contents`，`scrollWidth` 与子项宽度之和不一致，算出来的 need 时大时小；
2. 更关键的是**折行之后 `_trailing` 的宽度会变**（它被挤到下一行反而变宽），
   用「宽度和」推断「是否折行」在状态切换时会自相矛盾 ⇒ 漏判 / 抖动。

**1.33.49 的判据**：直接问几何事实 ——
```js
function wr(){var a=tl.getBoundingClientRect(),b=tr.getBoundingClientRect();
  return (a.bottom<=b.top+2)||(b.bottom<=a.top+2);}   // 垂直区间不重叠 = 已折成两行
```
**必须用「底边 <= 另一块顶边」判断**，不能用 `Math.abs(a.top-b.top)>2`：
折行后两块各自垂直居中，top 差只有 20px 左右，用 top 差会漏判（实测 `top` 差 20px、`bottom<=top` 才成立）。

三级让步（每级做完再量一次 `wr()`）：
1. **图标化** `_tools` 里带 svg 的第三方按钮（`_add`/`_modes` 跳过），
   同时把它的**包裹层**也压到 28px —— 专家插件的结构是
   `div(display:contents) > div.aag-btn-wrap(80px) > span > button.aag-btn(80px)`，
   只压 button 不管 wrap，`_tools` 仍是 168px（实测）。
2. **收窄模型 pill**：`want = avail - tools.offsetWidth - 12 - siblings - gaps`，下限 56px，
   `max-width + overflow:hidden + text-overflow:ellipsis`。
3. **单行兜底**：`nowrap` + `_tools` 横向滚动。

**释放条件必须留余量**（否则 700ms 一轮会来回翻面抖动）：
- 撤 pill 夹紧：`!wr()` 且 `want >= scrollWidth`
- 撤 nowrap：`!wr()` 且 `avail - (tools.scrollWidth + trailing.offsetWidth + 12) >= 8`

**验证**（真机宽度 345css + `Emulation.setDeviceMetricsOverride`）：
- 强制模型 pill 变宽 → 卡片 138 → **98**，图标化生效（`data-bwicon=1`、chip 80→28px），8 次采样全稳。
- 320css + 2 个插件 + 宽模型名（最恶劣）→ 98 稳定，走 nowrap 兜底。
- 360/393 本来不折行 → 不动（`ok`），不误伤。
- 真实点击星标（`Input.dispatchMouseEvent` 打真坐标）：卡片全程 98，弹窗正常打开。

**发布**：`release-fast.ps1 -Version 1.33.49 -VersionCode 155`，apk 16,608,825 B，
`?v=155` sha256 一致；私有仓 `47fec7d`。

## 7.24 v1.33.50 / 156 —— 工具栏「溢出收纳」，插件再多也不再折行

**需求（用户 m11246）**
> 「但是如果我再打开语音输入的插件，这种情况又出现了，相当于就是位置不够宽，有什么根本上的解决方案吗，
> 不然之后又开一点又会出现，或者说最开始的自动换行就是最优的方案了吗」

**结论：换行本身是桌面设计，不该在手机上被"治"**
`.GRgSLq_row` 在桌面浏览器里就是 `flex-wrap:wrap`，电脑上宽得能放下所以没人注意；
手机窄屏一换行，`_row` 42→82px，卡片 98→138px，就成了"输入框变大"。
1.33.47 用 nowrap+横向滚动去堵，用户否掉（区域太小挤一堆）；1.33.48/49 用"压宽度"
（插件按钮图标化 80→28、模型 pill 夹紧）只是把墙往后推——**插件数量无上限，压宽必然再撞**。
所以真正的根治是给工具栏一个**溢出机制**。

**实现（`WebActivity.kt` 注入段，`bwOvList` / `bwOvToggle` / `bwOvChip` / `bwOvClose`，约 :1078-1127）**
- 能放几个放几个，放不下的 `display:none` 收进 `#bw-ovchip`（28x28、`⋯` U+22EF）。
- 点 chip 弹 `#bw-ovpanel`（`position:fixed`、`rgba(30,36,50,.97)`、`z-index:2147483000`），
  点列表项**转发一次原按钮的 `.click()`** 后关闭；点面板外关闭。
- ★ **不移动 DOM**：React 事件委托挂在根节点，搬走节点会失效。只隐藏 + 转发 click
  ——与 FAB 点侧栏开关同一招，实测有效。
- ★ 收集条件**不要求按钮里有 svg**。纯文字插件（语音输入这类）没法图标化，但**必须能被收**，
  否则它照样把行撑折。1.33.48 就是因为要求 `svg` 才漏掉这类插件。
- 释放条件留 36px 余量（28 按钮 + 8 间距）才放回一个，避免每轮收起↔放回翻面抖动。

**验证（模拟器 emulator-5554，`Emulation.setDeviceMetricsOverride` 造真机宽度）**
| 宽度 | 0 插件 | 2 插件 | 4 插件 | 6 插件 | 2 插件 + 宽模型名 |
|---|---|---|---|---|---|
| 320css | 98 | 98 | 98 | 98 | 98 |
| 345css（真机） | 98 | 98 | 98 | 98 | 98 |
| 360css | 98 | 98 | 98 | 98 | 98 |
| 393css | 98 | 98 | 98 | 98 | 98 |
全部 `wrapped=false`、7 次采样稳定；无插件时不出现 chip（不误伤）。
交互：chip→面板列出 3 项 → 点 "TTS" → `__hits={TTS:1}`、面板关闭、卡片仍 98；
再开→点面板外→关闭；移除假插件后 chip 自动消失、卡片 98。

**发布**：`release-fast.ps1 -Version 1.33.50 -VersionCode 156`，
apk **16,716,011 B**，`?v=156` sha256 一致，update-notify `6pIReAq6t8Ks`。

**遗留**：面板是深色固定配色，不随六套主题变化（浅色主题下对比度仍够，但不是主题色）。

## 7.24 回滚工具栏改造（v1.33.52 / 158）

**用户决定**（m11901）：`算了，还是回退到之前会自动换行导致输入框变大的版本吧，越来越不对劲了`

### 回滚范围
`WebActivity.kt` 里 v1.33.47 → v1.33.51 累积的五轮工具栏改造（共 167 行新增）**全部撤掉**，
恢复成 v1.33.46 的形态：

    git diff a3e8820 -- android-app/app/src/main/java/xyz/cpyh/dshpush/WebActivity.kt
    # 输出为空 = 与 1.33.46 逐字节一致

保留的部分（不属工具栏改造，仍在生效）：
- v1.33.45 输入框卡片恒定亮度（`rgba(255,255,255,0.15)` alpha 的问题）
- v1.33.46 纯空白草稿归一（`bwCmpClean` + `max-height:36px` 钳制）
- 会话恢复（`bwSess` / `saveSess` / `restoreSessUrl` / `recheckRestoreTarget`）
- 原生顶栏通栏、FAB 露 1/2、滚动性能优化

### 撤掉的具体机制（供以后判断是否值得再做）
1. `bwRowFix()`：几何判折行（`wr()` 垂直区间不重叠）→ 图标化插件按钮 → 收窄模型 pill → nowrap+滚动。
2. `bwOvList / bwOvRes / bwOvPark / bwOvUnpark / bwOvFire / bwOvClose / bwOvToggle / bwOvChip`：
   「⋯」溢出收纳（停车 = `position:fixed` 钉位 + 自身 `visibility:hidden`，点项时临时显形并派发完整指针序列）。
3. `bwCmpFix()` 里对 `bwRowFix()` 的调用与 700ms 轮询联动。

### 教训
- 插件的弹层**就地渲染在自己的包裹层里**（专家菜单 `.aag-menu` 是 `.aag-btn-wrap` 的子节点），
  任何「藏父节点」的做法都会连坐弹层；`.click()` 也触发不了它们（只听 pointerdown/mousedown）。
- 只要想在**不改变插件 DOM 归属**的前提下压缩工具栏，就必然踩进这两条；
  而改变 DOM 归属会破坏 React 事件委托。⇒ 这条路的产品收益（输入框矮 40px）
  抵不上复杂度与回归风险，用户已判定回退。

### 发布
`release-fast.ps1 -Version 1.33.52 -VersionCode 158`：apk **16,607,865 B**，
`?v=158` sha256 一致，update-notify `y5Lk1IYDkHIR`。
私有仓 `f2d4144`；公开镜像四端 `ece4054`。

## §7.25 host 插件发布到 npm + 投稿 DSH 插件市场（2026-10-27）

需求（用户 m11975）：插件能发 npm，让别人直接从 DSH 插件市场装。

### 已落地
- **npm：`dsh-push-host@0.3.1` 已发布** → `https://registry.npmjs.org/dsh-push-host`，
  `latest` = 0.3.1，10 文件 / 64.2 kB 包 / 173.2 kB 展开，tarball sha1
  `5e2cab2d1faea276e8cd7221aa2921b3c5de87c9`，与本地 `npm pack` 逐字节一致。
  空目录 `npm install dsh-push-host` 冒烟通过，`dsh.bundle` / `cordis.patch.yml` / `dsh.client` 齐全。
- **一键发布脚本** `verify/npm-publish-host.ps1 -Token npm_xxx`：往 `C:\Users\<user>\.npmrc` 写**一行**
  registry 作用域 authToken（先备份 `.bak-publish`，清掉旧 token 行，不动其它配置）→
  `npm publish --access public` → 回读 `registry.npmjs.org/<name>` 与 `/latest` 确认落地。
- **`host-plugin/package.json`**：`homepage` 从 `tree/master/...` 改为 `tree/main/...`（仓库默认分支是 main）。
- **投稿材料**：`deploy/market/thiscp__dsh-push--host-plugin.yml` + `PR.md` + `NPM-PUBLISHED.md`。
  条目已用 awesome 仓自带的 `scripts/lib/entries.mjs` 跑全量校验（**7212 条，problems=0**）。

### 发布 npm 的两个坑（按顺序踩的）
1. granular token 权限选成 **No access** → 一切 403。必须 `Read and write (publish and stage)`；
   包还没发布过时搜不到包名，直接选 `All packages`。
2. 账号开了 2FA → 纯 publish 报
   `Two-factor authentication or granular access token with bypass 2fa enabled is required`。
   必须回 token 页面**勾 "Bypass two-factor authentication (2FA)"** 再生成。
   **`npm whoami` 能过不代表能发布**——发布是单独一道 2FA 闸。

### 两个会误导人的现象
- registry 会先冒一个 `0.0.0-stage`（`Temporary package placeholder for staged publishing`），
  且 `dist-tags.latest` 一度指向它 ⇒ 必须 `npm dist-tag add dsh-push-host@0.3.1 latest`。
  这个占位版本用 bypass-2FA token **删不掉**（unpublish 被 `gh.io/npm-gat-bypass2fa-deprecation` 拦），
  要么网页手工删，要么留着（不影响安装）。
- `https://www.npmjs.com/package/<name>` 用 curl 访问**恒 403** 是 bot 防护，不是包不存在；
  验证一律走 `registry.npmjs.org`。

### 市场收录规则（实测自 contributing.md + 仓内脚本）
- 真源 = GitHub `awesome-dsh-plugin/awesome-dsh-plugin` 的 `data/plugins/<owner>__<repo>.yml`，
  一插件一文件，提 PR；README 由脚本生成，手改会被打回；一 PR 最多 3 条。
- 文件名由 `slugFor(url)` 决定：`<owner>__<repo>`，带 `/tree/<branch>/<sub>` 时追加 `--<sub，斜杠换 ->`。
- 硬性：仓库 `package.json` 必须声明 `dsh.bundle`（只有 `dsh.client` 会被拒）；仓库建满 **1 天**；
  加 `dsh-plugin` topic；描述必须与代码一致、不带营销词；`description.en` 必填。
- **不允许手写 `npm:` 字段**（会被校验拒），npm 关联由 registry 按 `repository` 字段自动采集——
  我们 `repository.directory = host-plugin` 已就位，实测 linkage `LINKED = true`，
  市场会显示 `dsh-push-host@0.3.1`。
- 分类选 **notify**。单行描述里含 `: ` 必须加引号（YAML 会当嵌套键）。
- 发 npm 是可选但推荐：预构建安装免 `allowBuilds` 构建授权。

### 仍未完成（需要 GitHub 写权限）
- `thiscp/dsh-push` 加 `dsh-plugin` topic。
- 向 awesome 仓提 PR（文件与 PR 正文已备好）。
  本机只有 SSH 部署密钥：能推代码，**改不了 topics、开不了 PR**；`thiscp/awesome-dsh-plugin` fork 不存在。

### 长期
官方横幅：bypass-2FA token 自 **2027-01** 起不能再直接发布，应迁到 **Trusted Publishing**
（GitHub Actions OIDC + `npm publish --provenance`，无需 token）。

## §7.26 host 插件 0.3.2：ntfy JSON body 的 priority 必须是整数（2026-10-27）

### 怎么发现的
发布 0.3.1 后，为回答用户「有试过实际把 VM1 或者 VM 上的插件卸载，然后通过 npm 安装来做功能验收吗」，
在两台真实宿主上做「卸本地 tarball → npm 装 0.3.1 → 重启 → 功能验收」闭环。
结构层全绿（插件加载、`relay ready`、客户端 bundle 200、版本/依赖/元数据全对），
**但手工用 `RelayClient` 发一条通知始终 400**：

```
{"status":400,"code":40024,"http":400,"error":"invalid request: request body must be valid JSON"}
```

### 真因
`host-plugin/lib/relay.js` 的
`async push({ title, body, click, priority = 'default', tags = [] })`
把默认 `priority` 写成了**字符串** `'default'` —— 那是 ntfy **请求头**（`Priority: default`）的取值。
ntfy 的 **JSON body** 只接受整数 1–5，字符串会被判成非法请求。

`40024 "request body must be valid JSON"` 这条报错极具误导性：body 结构完全合法，
只是某个字段类型不对，服务端却回"不是合法 JSON"。

### 同一条规则的正交证据（同一 relay、同一 token、逐项对照）
| payload | 结果 |
|---|---|
| `{topic,title,message}` | **200** |
| `+ tags: []` | 200 |
| `+ priority: 3` / `4` | 200 |
| `+ priority: 'default'` | **400 40024** |
| `+ priority: 'high'` | **400 40024** |
| `+ priority: '4'`（字符串数字） | **400 40024** |
| `+ click: 'https://a.b'` 且 priority 合法 | 200 |

⇒ 判据只有一条：**请求头取值不能抄进 JSON body。**

### 为什么线上一直没坏
插件内部三个调用点都显式传整数：`lib/index.js:351` `priority: 4`（等你选择）、
`:734` `priority: 1`（已答）、任务结束 `priority: 3`。默认值只在**外部调用方**
（自己写脚本验证、第三方集成）不传 priority 时生效 —— 所以是真 bug 但被巧合掩盖。

### 修法（0.3.2）
`priority = 3`（整数），并在 JSDoc 里钉死这条规则与误导性报错原文。
`npm publish` → `latest` = 0.3.2，tarball sha1 `23ea68ddce0741dbb46498a22c809c2c2e6513ca`。

### 验收（两台真实宿主，均 200）
- VM1 `user@<tailnet-vm1>`：`0.2.5`(tarball) → `0.3.2`，`relay ready host=vm1 topic=dsh poll=3000ms`，
  无 `priority` 的 push → **200 `ScTYqWm0cUIl`**。
- 工作VM `work@<tailnet-work>`：`0.1.1`(tarball) → `0.3.2`，`claimForeground=on`，push → **200 `JmJEZIuzXKOP`**。

### 三个可复用的教训
1. **`dsh plugin --profile web add <name>`（裸名）不会升级**：按 lockfile 解析，已有 `^0.3.1`
   满足约束时输出 `Lockfile is up to date, resolution step is skipped` 并原地不动。
   **升版本必须写全 `name@version`。**
2. **工作VM 的 systemd 单元是系统级**（`User=work`，`sudo systemctl restart dsh-net` 需要密码）；
   用户态直接 `bash /home/work/work/learn/vmware/cp_learn_vmware/deepseek-harness/dsh-net.sh restart` 即可。
   VM1 没有这个问题。
3. **0.2.5/0.1.1 每次启动都在 `web.log` 打 `fatal load failure: cannot get required service
   "configEditor" in inactive context`**（`AskUserModeSwitch.sync` 缺 `fiberIsActive` 守卫，
   `lib/index.js:964`）。0.3.x 的 `sync()` 首行有守卫，换上来后 fatal 计数为 0 —— 这是 npm 化的附带收益。

---

## §7.27 host 插件正式投稿 DSH 插件市场（2026-10-27，用户 m12376/m12902）

**需求**：把 npm 上已发布的 `dsh-push-host` 也收进 DSH 插件市场，让别人能直接
`dsh plugin --profile web add dsh-push-host`。市场投稿需要 **GitHub API 写权限**
（SSH 部署密钥只能推代码，改不了 topics、开不了 PR），用户为此生成了一枚
classic PAT（只勾 `public_repo`）。

**三个动作，全部走 `C:\Temp\gh_submit.ps1`（参数 `-Token`）**

1. **给仓库打 topic**：`PUT /repos/thiscp/dsh-push/topics`。该接口是**整体替换**，
   必须先把现有 topics 读出来合并再 PUT，否则会清空原有 topic。本次原本是 `[]`，
   打上后 `["dsh-plugin"]`（市场收录的硬性要求之一）。
2. **fork 目录仓**：`POST /repos/awesome-dsh-plugin/awesome-dsh-plugin/forks`
   → `thiscp/awesome-dsh-plugin`（ready 后 size=227415）。fork 刚建时立即写文件会 404
   （GitHub 内部还在复制），脚本用轮询 probe 等到可用再提交。
3. **在 fork 上开分支并提 PR**：分支 `market/dsh-push-host`，只加一个文件
   `data/plugins/thiscp__dsh-push--host-plugin.yml`（6 行），PR
   **#9779 → https://github.com/awesome-dsh-plugin/awesome-dsh-plugin/pull/9779**。

**投稿文件内容**（`deploy/market/thiscp__dsh-push--host-plugin.yml`，已进私有仓）：
```yaml
url: https://github.com/thiscp/dsh-push/tree/main/host-plugin
name: thiscp/dsh-push#host-plugin
category: notify
description:
  en: 'Phone push for DeepSeek Harness: hooks the question seam in-process so a pending question is delivered to your phone through an ntfy relay, and the answer you send from the phone is fed back to the agent as a user message even after it has stopped waiting.'
  zh: 'DSH 手机推送：进程内挂载提问 seam，把待答问题经 ntfy relay 推到手机；手机作答在该问题已超时后仍会以 user 消息回灌给 agent。'
```

**PR 状态（实测）**：`state=open`、`mergeable=True`、`mergeable_state=clean`、
CI `check=completed/success`（run 40463880999）、0 条 review 评论。等维护者合并。

**三个可复用的坑**
1. `PUT /topics` 是**整表替换**而不是追加 —— 先把旧 topics 读出来合并。
2. `GET .../contents/<path>?ref=<branch>` 在 fork 刚建时返回 404，不是文件路径写错，
   是 fork 还没 ready；用 `GET /repos/<fork>` 的 `size>0` 轮询即可。
3. 市场收录要求仓库 `package.json` 声明 **`dsh.bundle`**（只有 `dsh.client` 会被拒），
   且 `url` 必须精确到 monorepo 的子目录（`tree/main/host-plugin`），
   安装命令由官方脚本生成成 `dsh plugin --profile web add github:thiscp/dsh-push#path:/host-plugin`。

---

## §7.28 PR 守望：每天检查市场投稿并只在「有结果」时推手机（2026-10-27，用户 m13078）

**需求**：User said (m13078): 「每天定时看一下，有结果就推送到我手机」。PR #9779 的合并权在社区维护者手里，
本地没有可加速的通道，所以做成一个**静默守望**：状态没变就一声不出，变了才推。

**落地三件**

| 件 | 位置 | 说明 |
|---|---|---|
| 守望脚本 | `verify/pr-watch.ps1` | 纯 ASCII + CRLF + UTF-8 BOM，无 token 硬编码 |
| 包装器 | `C:\Users\<user>\bin\dsh-pr-watch.cmd` | `powershell -File …pr-watch.ps1 >> %LOCALAPPDATA%\dsh-pr-watch\cron.log 2>&1` |
| 计划任务 | `DshPrWatch` | 每天 **10:05**，`-UserId <user> -LogonType S4U -RunLevel Limited`，`StartWhenAvailable`，限 10 分钟 |

**参数**：`-PrNumber`（默认 9779）、`-DryRun`（不推不发、不改 state）、`-Force`（无视「无变化」强行推）。
**状态文件**：`%LOCALAPPDATA%\dsh-pr-watch\state.json`（存 `fp` 指纹 + comments + ci）。
**日志**：`watch.log`（自截断到 200 行）与 `cron.log`。

**只在四种情况推送**（优先级从高到低判定，宁缺勿滥）

| 情形 | title | priority |
|---|---|---|
| `merged=true` | dsh-push 上架 DSH 插件市场了 | 5 |
| `state=closed` 且未合并 | dsh-push 市场投稿被关闭了 | 5 |
| 评论数比上次多 | 市场投稿有新留言（附最新一条 200 字） | 4 |
| CI 从绿变红 | 市场投稿 CI 失败了 | 4 |
| 首次运行（无 state） | PR 守望已就位 | 3 |

状态指纹 `state|merged|mergeable_state|comments|review_comments|updated_at|ci` 全等 ⇒ 直接退出不推。
**网络失败不报警**（`fetch failed … will retry tomorrow` 只记日志），避免断网时误报「被关闭」。

**四条分支全部实测过**（`-DryRun`，用真实的其他 PR 造态）
- 合并态：#9449 → 「上架」prio 5 ✅
- 关闭未合并：#9709 → 「被关闭」prio 5 ✅
- 有新留言：#9650（3→4 条）→ 「有新留言」prio 4 ✅
- CI 变红：#9782（`success` → `failure,success`）→ 「CI 失败了」prio 4 ✅
- 真发一条：#9779 首次运行 → `pushed id=Ib2nmswblK8p prio=3`（手机确认收到）
- 幂等：紧接着再跑一次 → `no change since last run -> stay quiet`，state 不动 ✅

**踩到的坑（一次就够）**
1. **`$Pr` 是 PowerShell 内置自动变量**（当前进程对象），给参数起名 `$Pr` 会让
   `Invoke-RestMethod` 的入参绑定报
   `Cannot convert the "@{url=…; number=9779; …}" value of type PSCustomObject to type Int32`
   —— 报错文本看着像 API 返回怪东西，其实是变量名撞车。改叫 **`$PrNumber`** 即好。
   （同族坑：`$pid`、`$Host`、`$input`、`$args` 都不能当自己的变量名。）
2. **匿名 API 就够**：公开仓库的 PR 读操作不需要 token，`User-Agent` 头必须带（否则 403）。
   所以守望脚本**不保存任何凭据**，只有推送那一步用 `config.local.ps1` 的 `WriteToken`。
3. ntfy 仍然要 **POST 服务器根路径**、topic 放进 JSON body、`priority` 必须是**整数**（HANDOVER 7.26）。
4. `.cmd` 包装器必须 **CRLF + 纯 ASCII**（LF 会被 cmd 静默错位）。

### §7.27.1 投稿结果：已合并上架（2026-10-27 17:32:37Z）

PR #9779 **merged=true**，合并者 fkysly（社区维护者）。合并时维护者**改了我们的描述**（只改描述，不改 url/name/category）：

> 已合并，但把「手机作答会回灌」这句改准了：只有把 `tool-ask-user` 配成 `mode: timed` 才会把手机答案回灌给 agent，
> 默认的 `mode: legacy` 只推送通知（README 的「两条硬约束」第 1 条与 `host-plugin/lib/index.js:21-27` 都是这个口径）。

**这是一条真教训**：我们投稿时写的 `fed back to the agent as a user message even after it has stopped waiting` 是
**无条件的**说法，而代码里这条能力有前置条件。市场要求「描述必须与代码一致」，这条被维护者当场纠正了。
入库后的最终文本两份都要跟：仓库里的 `deploy/market/thiscp__dsh-push--host-plugin.yml` 与 `deploy/market/PR.md`
已按合并版改写（`mode: timed` 前置条件写明，默认 legacy 只推送）。**以后写市场描述一律先读代码确认前置条件。**

**上架验证（三处独立证据）**

| 项 | 证据 |
|---|---|
| 目录文件已入 main | `raw.githubusercontent.com/.../main/data/plugins/thiscp__dsh-push--host-plugin.yml` = 200，内容即合并版 |
| 站点已生成详情页 | `https://awesome-dsh-plugin.com/p/thiscp/dsh-push--host-plugin/` = 200（24,644 B） |
| 站内数据已收录 | `plugins.json` 命中，`added: 2026-10-27`，category `notify`，capabilities `[fs-write, fs-read, network, env]` |

**⚠ npm 关联还没生效**（`plugins.json` 里 `npm: null / version: null`，安装命令仍是 `github:...#path:/host-plugin`）。
原因不是我们这边错：`data/npm-map.json` 是 **gitignore 的 CI 缓存文件**，而 `build-site.yml` 里
`probe-npm.mjs` 只在 `schedule`/`workflow_dispatch` 或 npm-map 为空时跑；合并当天的构建是 `workflow_run` 触发，
**跳过了 npm 探测**。所以只能等夜间 `schedule`（cron `23 2 * * *`）那一轮，它会重探 unknown 条目。
探针逻辑本身已核对可满足：`probe` 读 `raw.githubusercontent.com/thiscp/dsh-push/HEAD/host-plugin/package.json`
→ name `dsh-push-host`；registry `dist-tags.latest=0.3.2`；`repository.url=git+https://github.com/thiscp/dsh-push.git`
→ `linked=true`。等夜间构建跑完，市场页会变成 `dsh-push-host@0.3.2`，安装命令自动改成
`dsh plugin --profile web add dsh-push-host`。

**守望脚本的表现**：`pr-watch.ps1` 在 2026-10-28 10:05 的定时运行里正确判定为 prio 5 并推送成功
（ntfy `gDzMdRiKak3U`，标题「dsh-push 上架 DSH 插件市场了」）；但日志里 `id=?` —— 调度任务下
`cmd /c curl` 的 stdout 有时含额外行，`ConvertFrom-Json` 失败。**推送本身成功，只是没记下 message id**，
属日志噪声不是功能缺陷（想修就把 curl 输出的最后一行 JSON 单独取出来解析）。

### §7.27.2 守望脚本两个真实缺陷（2026-10-28 修）

合并当天 10:05 的定时运行推送**成功**了（ntfy `gDzMdRiKak3U`），但复查发现两处该修的地方：

1. **message id 记不下来**（日志里 `id=?`）。两个叠加原因：
   - 调度任务下 curl 的 stdout 混行 → 改成 `curl -o <file>` 把响应写文件再解析；
   - **PS 5.1 的 `Get-Content -Raw` 按 ANSI 读 UTF-8**，响应里的中文（title / message）被读坏，
     `ConvertFrom-Json` 直接报「应为值」→ 必须用 `[IO.File]::ReadAllText($f, [Text.Encoding]::UTF8)`。
     这是全局纪律「文本文件一律用 read/write 工具或 .NET 读写」的又一实例。
   修完实测 `pushed id=99aOh5jyN6p1`。

2. **匿名 API 会被同 IP 配额打死**（`403 已禁止`）。本机出网 IP 是共享的，匿名 60 req/hour 很快见底，
   而脚本把 fetch 失败当「网络抖动」静默跳过 → 看上去像「今天没变化」。
   修法：检索顺序 `-GitHubToken` → 环境变量 `DSH_PR_WATCH_TOKEN` → `%LOCALAPPDATA%\dsh-pr-watch\github-token.txt`。
   **token 绝不能放进 `verify/config.local.ps1`**：那个文件虽然写在 .gitignore 里，但早已被 `git add` 跟踪
   （`git ls-files` 能查到），写进去会被推到 gitee / github。放在 state 目录（仓库外）最安全。

## §7.29 host 插件 v0.4.0：没装 Tailscale 也能远程访问（2026-10-28，用户 m15414/m15528）

### 需求
User said (m15414): 「之后能否再做个新功能，因为有些用户可能是没有安装tailscale的，能否让其也能远程访问」
User said (m15528): 「用户肯定不希望重启后还得再扫码吧，最好是能持久30天之类的。」

### 为什么不能直接把 3081 暴露出去（实测两道栅栏）
| 请求 | Host | Origin | 结果 |
|---|---|---|---|
| `GET /api/session/list` | `abc.trycloudflare.com` | — | **403 host-not-trusted** |
| `GET /api/session/list` | `127.0.0.1:3081` | `https://abc.trycloudflare.com` | **403 origin-not-trusted** |
| `GET /`（带合法 token） | `abc.trycloudflare.com` | — | 303 → 200（首页能开） |

⇒ 陌生域名下「页面能打开、接口全 403」。只改 `--trusted-host` 不够，**Origin 也必须改写**。
另外 DSH 自己的 token 每次重启都变 —— 这正是「重启后还要再扫码」的根因。

### 方案
手机 → Cloudflare 快速隧道 → **内层改写网关**（`127.0.0.1:<随机端口>`）→ DSH `127.0.0.1:3081`。
网关把 Host/Origin/Referer 全程改写成回环，并**替客户端注入 DSH 自己的登录 cookie**
（从 `~/.dsh/web.log` 现取，随 DSH 重启自动刷新）。对外只发一条 `?k=<口令>` 的 30 天链接。

- 首次访问 `?k=` → 种 `dshpush-remote` cookie（`Max-Age=2592000`=30 天、HttpOnly、SameSite=Lax）
  → **303 把 `?k=` 从地址栏抹掉**（防截图转发泄露）。
- cookie 里存的是 `HMAC-SHA256(secret)`，**不是口令原文**；比较用 `timingSafeEqual`。
- 加了口令门就**不能裸暴露**：隧道是公网可达的。

### 文件
- 新增 `host-plugin/lib/remote.js`（约 590 行）：`newRemoteSecret()` / `remoteCookieToken()` /
  `remoteMessage()` / `class RemoteAccess`（网关 + 隧道 + WS 升级 + 断线退避重连 + `waitPublic()`）。
- `host-plugin/lib/index.js`：`class RemoteAccessor`（约 300 行）+ schema 11 个字段 + `apply()` 接线。
- `host-plugin/lib/client.js`：设置页第 4 行「远程访问」（`order: 140`）：开关 / 重新推送 / 换口令 /
  重建隧道 + 状态 + 可复制的链接 textarea。
- `host-plugin/lib/credentials.mjs`：`remoteSecret`/`remoteBin`/`remoteEnabled` 三个键（`SECRET_KEYS` 含 remoteSecret）。
- `host-plugin/package.json`：`exports["./remote"]`，版本 0.3.2 → **0.4.0**。

### 四个必须记住的坑（都有实测依据）
1. **`.volatile()` 字段在 `resolvePluginConfig` 里是 cosmokit ref 对象**，既不是 `''` 也不是
   `undefined`/`null` ⇒ 被当成「用户显式配置」，`String(ref)` 变成 `[object Object]`（15 字符）
   把凭据文件的值盖掉。`remoteSecret` 靠长度 ≥16 判有效，于是**每次开机都重新生成口令、前一天
   推给手机的链接当天失效**。修法：`resolvePluginConfig` 里先用 `volatileValue()` 解开 ref 再判空。
   （`dockerfile` 那条老注释说的「空串算没设」只覆盖了 = '' 的情况。）
2. **开关的落盘键不能用 schema 里的布尔**：`remoteAccess: z.boolean().default(false)` 的默认值
   会反压凭据文件里的 `true`（`false` 是「有意义的显式值」，不会被 `explicit` 丢掉）。
   改用 **`remoteEnabled: 'on'|'off'`**（不是 DEFAULTS 的键，原样透传）。
3. **`waitPublic()` 不能省**：cloudflared 打印域名后 Cloudflare 边缘还要 **3~8 秒**（实测 9.0~12.9s）
   才挂上，这期间访问回 **530**。不等待就推送，用户点开是 Cloudflare 报错页。
4. **WebSocket 升级要补回 `Connection`/`Upgrade`**：`HOP_BY_HOP` 会剔掉它们（普通请求正确），
   缺了上游不触发 upgrade → 浏览器报 `Connection was closed before it was established`。
   另：Node 的 WS `onerror` message 常是空串，必须自己加超时才能区分「报错」与「拒绝」。

### 验收（全部实测 PASS）
- `node --check` 三个文件 rc=0；`plugin-selftest.mjs` **149/149**。
- 真实隧道全链（`C:\Temp\rt7.mjs`）：`waitPublic=true took 12.9s` → 无口令 **401** → `?k=` **303**
  + `Max-Age=2592000（30 天）` → 首页 **200（42,295 B）** → `POST /api/session/list` **200** →
  `wss://…/api/remote.mux` **OPEN OK**。
- 开机镜像（`C:\Temp\rt-boot.mjs`）：凭据文件 `remoteEnabled=on` + volatile 全空 ⇒ 自己起隧道、
  `remoteAccess` 镜像成 `true`（否则设置行显示「开启」而隧道在跑）、口令沿用存盘值。
- **旧口令仍可用**（`C:\Temp\rt-old-secret.mjs`）：拿凭据文件里的口令去开**新一轮隧道** →
  `303` + `maxAgeDays=30` + 首页 `200` ⇒ 这就是「30 天不用重扫」的证明。
- npm：`dsh-push-host@0.4.0` 已发布，shasum `022a56b44ef94c3258b95435c7d83a672a6606c7`，
  11 文件 / 81.5 kB / 解包 225.5 kB；空目录 `npm install dsh-push-host@0.4.0` 后 `node --check` 两个入口 0 错。
- 仓库：私有仓 `36a3548`（已推 gitee）；公开镜像四端 **`a52ba82`**。

### 局限
快速隧道域名每次重启都变（Cloudflare 免费策略），**但口令不变，旧链接仍可用到过期**；域名变了会
自动重推一条新的。想要固定地址需要自有域名 + 命名隧道（下一版）。


## §7.30 远程访问在真实宿主上的两处硬伤（2026-10-28，用户 m12376 追问验收）

用户问「有试过实际把 VM1 或者 VM 上的插件卸载，然后通过 npm 安装来做功能验收吗」。做了，
在 **VM1（<tailnet-vm1>）** 与 **工作 VM（<tailnet-work>）** 上各走一遍「卸旧 → 从 npm 装 →
跑通隧道 + 口令门」，过程中撞出两个只在真实宿主上才暴露的问题，v0.4.0 因此有 **0.4.1 / 0.4.2**
两次补丁。

### 硬伤 1：`~/.dsh/web.log` 可能是几小时前的旧文件（0.4.1 修）

**现象**：网关起来、隧道也通、`/?k=<口令>` 能拿到 303 + 30 天 cookie，但带 cookie 访问首页恒
**401 `dsh web authentication required`**。日志只有一句
`DSH 没有下发 dsh-auth-* cookie（status=401）`。

**根因**：`refreshDshCookie()` 只读 `~/.dsh/web.log`，而 **DSH 不一定是 `dsh web` 直接拉起的**。
实测 VM1 的 DSH 被「市场重启」脚本派生：

```
/proc/<pid>/fd/1 -> /tmp/dsh-market-restart-2026-10-28T03-15-32.out.log
~/.dsh/web.log  mtime = 10:20（进程 11:15 才起，文件根本没更新）
```

于是取到的是**上一轮那次运行的旧 token**，兑换必然 401。工作 VM 上同样有这个坑。

**修法**：`webLogCandidates()` 把 `~/.dsh` 与系统临时目录里名字像 `dsh`/`web` 的 `.log` 全当候选，
按 mtime 从新到旧；`refreshDshCookie()` 逐个 URL 试，**直到真换出 `dsh-auth-*` 才停**；
`targetPort()` 也从同一批 URL 里取端口。日志会打「候选中第 N 个链接有效」。

### 硬伤 2：`waitPublic()` 把「边缘还没学到路由」当成就绪（0.4.2 修）

**现象**：`waitPublic = true` 后立刻访问首页 **404（0 字节）**，而 `/api/session/list` 正常 200。

**根因**：Cloudflare 各边缘节点学习新隧道路由的时间不一致，同一域名在隧道建好后的一小段时间里
会回 **404**。旧判据是「status < 500 就算通」，401/404 都过，于是链接可能被推给手机时边缘还没路由。

**修法**：改成交替打 `/__dshpush/status` 与 `/`，**连续两次**拿到 `401` 或 `200` 才判就绪，
`404/530` 一律当未就绪，轮询间隔 700ms。

### 验收矩阵（两宿主 × 六项，全部 PASS）

| 项 | VM1 | 工作 VM |
|---|---|---|
| 无口令访问 `/` | 401（登录页 1046 B） | 401（1046 B） |
| `/?k=<口令>` | 303 + `dshpush-remote` **Max-Age=2592000（30 天）** | 同 |
| 带 cookie `/` | 200（42,704 B） | 200（43,804 B） |
| 带 cookie `POST /api/session/list` | 200（688 B） | 200（688 B） |
| `GET /__dshpush/status` | 200 `{"ok":true,"running":true,...}` | 同 |
| `wss://…/api/remote.mux` | **OPEN OK** | **OPEN OK** |

`waitPublic` 实测 4.0–8.9s（VM1）/ 7.2s（工作 VM）。

### 环境事实

- VM1：node v24.21.0、pnpm 12.14.0 在 `~/.local/node/bin`；DSH 跑在 3081，2381…3080 是
  `dsh-net-proxy` 的对外口；`~/.dsh/web.pid` 等 pid 文件均过期（旧进程 366323 早已不在）。
- 工作 VM：node v22.23.3（**系统 /usr/bin**）、pnpm 12.11.2 在 `~/.npm-global/bin`（不在
  `~/.local/node/bin`，PATH 里要加 `$HOME/.npm-global/bin`）。**两台的 pnpm 路径不同，别照抄。**
- cloudflared **不在任何宿主的 PATH**，由插件 `resolveBin()` 从 `~/.dsh/bin/cloudflared` 找。
  安装方式：在笔电 `curl -fL` 下载 `cloudflared-linux-amd64`（40,263,303 B）再 `scp` 过去
  （VM 直连 GitHub 会下到 2,150,400 B 的**残包**且 `chmod +x` 后报「权限不够」，别信第一次的
  `curl` 成功）。
- 仓库：私有仓 `931fdd0`；npm `dsh-push-host@0.4.2`（`dist-tags.latest`）。

## §7.31 host-plugin v0.5.0：cloudflared 自动安装 + 「公网隧道 / Tailscale」二选一（2026-10-28）

### 需求（用户 m16379）
> 「做吧，目标是用户只需要安装插件和我们的app就能正常使用，不需要额外下载安装tailscale，
> 但是也不能影响到有些用户已经安装有tailscale的方案，用户可以自行选择是使用公网隧道还是tailscale」

三件事：① cloudflared 自动装（v0.4.x 要用户自己放进 `~/.dsh/bin`）② 已有 Tailscale 路线一点不能动
③ 设置页给二选一。

### 落地

**新文件 `E:\work\work_dsh\dsh-push\host-plugin\lib\cloudflared.mjs`（263 行）**

导出 `assetName / binName / defaultDir / looksUsable / onPath / sha256File / fetchAssets / ensureCloudflared`。
`ensureCloudflared()` 的解析顺序（每一级都是为了「不打扰已有用户」）：

1. 显式配置 `binPath` → 直接用；
2. `~/.dsh/bin/cloudflared[.exe]` 已有且 `looksUsable()`（存在、≥20 MB、非 Windows 有可执行位）→ **一次网络请求都不发**；
3. `PATH` 上已有 → 用用户的，不下载；
4. 都没有 → 读 GitHub API 拿 `tag + size + digest`，下载并按 **size + sha256 双重校验**，先写 `.part` 再 `rename` 到最终路径。

**`remote.js`**：新增 `prepareBin()`（包住 `ensureCloudflared`，记 `this.resolvedBin` 与 `downloadPhase`，失败只置
`lastError` 不抛）、`resolveBin()` 改为认 `this.resolvedBin`、constructor 增 `resolvedBin / downloadPhase / onPhase`
三个字段、`start()` 在 `spawnTunnel()` 之前 `await this.prepareBin()`（拿不到就不起隧道）。

**`index.js`**：`DEFAULTS` + `Config` + `CREDENTIAL_CONFIG_KEYS` 三处加 `linkMode`；新增 `readMode()` / `persistMode()`；
`up()` **tailnet 模式直接短路**（dispose 掉引擎、只写 `remotePhase='已就绪（使用 Tailscale / 你自己的地址）'`，
不下载、不起网关）；`pushLink()` 在 tailnet 模式返回一句人话；`volatile-update` 的 `mine` 与 `switched` 都加上 `linkMode`。

**`client.js`**：`RemoteRow` 顶部加两个互斥按钮「公网隧道（免 Tailscale）」「Tailscale / 自定义地址」，
tunnel 模式下才显示「重新推送链接 / 换一个口令 / 重建隧道」与口令链接框；未开启的说明文案按模式分叉。

**`credentials.mjs`**：`CREDENTIAL_KEYS` 加 `linkMode: ['linkmode']`（三处清单必须同步，否则 `plugin-selftest.mjs` FAIL）。

### 三处实测坑（都写进了代码注释，别删）

1. **Release 没有独立 `.sha256` 资产**（`…linux-amd64.sha256` 实测 404），可信摘要只在 GitHub API 的
   `assets[].digest` 里。**只看下载退出码会放走残包**：VM1 上拿到过 2,150,400 B（真包 40,263,303 B），
   `chmod +x` 后报「权限不够」。
2. **慢网必须断点续传**：VM1 直连 GitHub 只有 ~37 KB/s，40 MB 要 18 分钟；单次请求 5 分钟就被掐断只拿
   22 MB。`downloadToFile()` 用 `Range: bytes=<已有>-` 续，判失败用「连续 90 秒没有新字节」而不是总时长。
3. **`linkMode` 的 schema 默认值必须是 `''` 而不是 `'tailnet'`**：`resolvePluginConfig` 的 `explicit` 只丢掉
   `''/undefined/null`，非空默认值会把凭据文件里的 `tunnel` 反压回去（与 `remoteEnabled` 同一个坑）。
   空串在 `readMode()` 里按 `tunnel` 解释。

### 镜像实测（两家机器结论不同，别照抄）

| 源 | 笔电 | VM1 |
|---|---|---|
| 直连 github.com | 快（8s 下完 55 MB） | 206 但 ~37 KB/s |
| `gh.llkk.cc` | — | **206、40 KB/s、能下完**（最稳） |
| `ghproxy.net` | — | 206、6 KB/s |
| `ghfast.top` | — | 206、10 KB/s |
| `ghfile.geekertao.top` | — | 206、40 KB/s |
| `gh-proxy.com` | 可用 | **不通（curl 000）** |
| `gh.ddlc.top` | — | 429 限流 |

`MIRRORS` 按上表排序，**直连仍排第一**（不把第三方写进默认信任链）。

### 验收（全部实测）

`host-plugin/selftest-remote-bin.mjs` → **21/21**：平台资产名 5 条、缓存命中不联网 3 条、小文件不算装好 1 条、
size 不符判失败 2 条、sha256 不符 1 条、下载成功落盘 3 条、断点续传 4 条（带 Range、拼接后 size 与 sha256 正确）、
显式 binPath 优先 1 条、`start()` 状态快照 1 条。

`plugin-selftest.mjs` → **149/149**（凭据清单对账没破）。

真机联调：
- 笔电：`C:\Temp\cfdrive-win.mjs` → 下载 55,343,328 B、8s、`USABLE true`。
- **VM1（先把 `~/.dsh/bin/cloudflared` 删掉再跑）**：`mount-050.mjs` → tailnet 分支 `PASS`（phase 是
  「已就绪（使用 Tailscale / 你自己的地址）」、`remoteUrl` 为空、没起网关）；tunnel 分支 `PASS`——
  日志依次是「本机没有 cloudflared，开始自动下载」→「cloudflared 已装好：/home/user/.dsh/bin/cloudflared
  （40,263,303 字节，2026.10.5）」→「远程网关已监听 127.0.0.1:44001」→「公网地址：https://coffee-…trycloudflare.com」，
  共 **6s**。

### 发布

- npm **`dsh-push-host@0.5.0`**（91.5 kB 包 / 251.8 kB 展开 / 12 文件，shasum `5b0bd601d70acb434765d35eac02938ffb0cc048`）。
  registry 生效有 1~2 分钟延迟；若 `dist-tags.latest` 仍指旧版，`npm dist-tag add dsh-push-host@0.5.0 latest`。
- 私有仓 `d5d61f1`（代码）+ `6de699a`（本节移正顺序），已推 gitee；公开镜像四端 `77d79d5`。
- 两宿主 npm 安装 0.5.0 后实测：VM1 `ensureCloudflared` → `{"path":"/home/user/.dsh/bin/cloudflared","source":"cached"}`；
  工作 VM → `{"path":"/home/work/.dsh/bin/cloudflared","source":"cached"}`（都是上一轮留下的那份，**命中缓存不联网**，
  正是「已装好的机器不受影响」）。
- ⚠️ 笔电自己的 profile 仍是 `file:E:/work/work_dsh/dsh-push/host-plugin/dsh-push-host-0.3.1.tgz`（0.3.1），
  本次没动它 —— 那是作者本机的开发挂载，不是发布形态。

### 局限

- 自动下载只覆盖 **Windows x64/ia32、Linux x64/arm64/arm/ia32**；**macOS 明确返回空**（官方只发 `.tgz`，
  不假装支持），要在 mac 上用隧道得用户自己装。
- 快速隧道域名每次重启都变（Cloudflare 免费策略），口令不变所以旧链接仍可用到过期；固定地址需要自己的
  域名 + 命名隧道，仍未做。

## §7.32 host-plugin v0.5.1：点插件卡片直接进它自己的设置页（2026-10-28，用户 m16853）

### 需求

> 「插件的项目设置，能直接点击插件就能去设置吗，而不是还得单独进入 dsh 的设置里面去」

原来是「设置 → 通用设置 → 往下滚三行（手机作答模式 / 通行证 / 远程访问）」，路径太深。
`plugins.bundle.config` 是 DSH 官方的机制：插件自己往这个槽位注册，插件面板里点某个插件进详情页就会渲染它。

### 三个必须同时满足的判据（写错任一条都静默失效，无报错、无警告）

| 判据 | 写错的后果 | 出处 |
|---|---|---|
| `key` **必须精确等于 bundle 包名** `dsh-push-host`（不是 profile entry id `push-host`） | 详情页不渲染 `<section data-plugin-config>` | `dsh-client-ui-plugin-manager/lib/client.js` 的 `configLedgerSource`：`ledger.bundles = keysOf("plugins.bundle.config")`，`configured = ledger.bundles.has(pkg.name)` |
| **禁止传 `locale`** 字段（连空串都不行，必须省略整个键） | 槽位装配抛 `SlotAssemblyError` | `dsh-client-ui-renderer/lib/client.js:745/:953`：`if (entry.locale !== undefined) { const face = host.locale; if (face === undefined) throw ... }`，我们文件里没有字典面 |
| 必须可用 `ctx.configForms.whileServed([NS], …)` 拿到 scope | 三行读写不到配置 | 同我们的 `settings.general.item` 三行 |

`plugins.row.config` 的 key 形态不同，是 **`<bundle>#<rowId>`**（`rowConfigKey`），本版没用到。

### 落地（`host-plugin/lib/client.js`，+34 行）

```js
ctx.effect(() => ctx.configForms.whileServed([NS], () => ctx.slots.inject("plugins.bundle.config", () => ctx.slots.register({
    name: "plugins.bundle.config",
    key: "dsh-push-host",
}, () => PluginConfigPage(scope, listeners, notify)))), "dsh-push-host: bundle config page");
```

`PluginConfigPage` 把**同一批行组件**（`AskUserModeRow` / `PassPanelRow` / `RemoteRow`）竖着叠起来，前面加一行说明
「手机推送的全部设置都在这一页；改完即时生效，不需要重启宿主。」

**为什么不另写一套 UI**：三行都读同一个 `push-host` 命名空间、订阅同一份快照、共用「忙」判定；另写必然两处状态不同步。
行组件本身不依赖 `settings.general.item` 的列结构（各自渲染标题 + 控件），可直接搬。

原有的 `settings.general.item` 三行**保留不删**（老路径仍可用，桌面用户习惯那个入口）。

### 验收（VM1 + 无头 Chrome，390x844 移动视口，全部实测）

`C:\Temp\cdp-browser.mjs`（自写无头 Chrome CDP 驱动，可 `launch()` / `ev()` / `click()` / `shot()`）：
- 插件面板 →「已安装」→ 滚到 `dsh-push-host`（`scrollIntoView({block:'center'})` 才点得到，纯 wheel 会停在列表中部）→ 点卡片。
- 详情页 `document.querySelector('[data-plugin-config]')` **存在**；`body.innerText` 同时含
  「手机推送的全部设置都在这一页」「手机作答模式」「通行证」「远程访问」四项 ⇒ 全页渲染成功。
- 截图 `C:\Temp\p51_card2.png`：标题 `dsh-push-host / v0.5.1` + 通行证节 + 远程访问节（含「公网隧道（免 Tailscale）」✓）+
  「包含的组件 共 1 个 · 1 运行中」。

### 发布与安装

- npm **`dsh-push-host@0.5.1`**（92.3 kB 包 / 253.9 kB 展开 / 12 文件，shasum `f2799ef23b5b9d6ada58ca258bfe7509670a2f53`）；
  下载 tarball 复核：sha1 一致、`grep -c plugins.bundle.config` = 3、`node --check` 通过。
- **VM1**：`pnpm add dsh-push-host@0.5.1`（成功）→ `dsh-net.sh restart`（`/tmp/restart051.log`，
  `dsh web 启动成功 (PID 494087)`、3 个地址自检全通）→ 从页面真实拉取
  `/plugins/??dsh-push-host/client.js&rev=a2c0156511cc`（34,638 B）复核新代码已在服务端生效。
- **笔电**：profile 是 `file:` 挂载开发形态，`pnpm` 不在 PATH 且 `corepack` 的 pnpm 12.15.0 缓存缺 `bin/pnpm.cjs`
  （`Cannot find module ...\corepack\v1\pnpm\12.15.0\bin\pnpm.cjs`）⇒ 用
  `npm exec --yes --package=pnpm@12.15.0 -- pnpm install` 安装，`node_modules/dsh-push-host` 升到 0.5.1。
  顺手把 `package.json` 依赖从 `dsh-push-host-0.3.1.tgz` 改成 `dsh-push-host-0.5.1.tgz`（并 `npm pack` 重新生成）。

### 坑

- `.gitignore` 原本只有 `*.tgz` 一条就够；我在追加时误把它写成**精确文件名**那一行（`dsh-push-host-0.5.1.tgz`），
  等于把 `*.tgz` 的覆盖范围缩窄成一个固定名字 —— 已回退，保持只有 `*.tgz`。
- 插件列表很长（14+ 个），`Emulation` 视口 390x844 下我们那一行在列表第 10 位左右；**必须 `scrollIntoView`**，
  靠 `mouseWheel` 累加滚动会在中途停住，点到的是别的插件（第一次就点进了「Agent 循环」，`data-plugin-config` 有内容
  但三行文案全 false —— 这个「hasSection=true 但 ask/pass/remote 全 false」正是点错卡片的指纹）。

## §7.33 扫码配对：插件出二维码，App 扫一下同时配好推送与网页入口（2026-10-28，用户 m17555）

**需求（User said (m17555)）**
> 「无论是tailscale的方式，或者是公网隧道的方式，能够在使用时直接创建个二维码，然后我们手机app直接扫码就能自动匹配上，
> 能正常接收消息，也能通过app进入配对的dsh网页，也不用手动填什么通行证了。」

在此之前配一台新手机要三步人工：App 里粘 `dshpush://v1?...` 通行证、把网页地址存进 `DshHosts`、远程访问还要记口令。
本版把它们收进**一个二维码**。

### 载荷格式（向后兼容，旧 App 不会坏）

```
dshpush://v1?base=<relay>&topic=<topic>&token=<readToken>&web=<网页入口>&name=<实例名>
```

- `base` / `topic` / `token` **保持原文不编码**（旧版 `parsePass` 只认这三个 key，编码了反而不认）。
- `web` / `name` 做 `encodeURIComponent` —— `web` 里必然带 `?k=`，不编码会把 query 截断。
- 旧 App 忽略多出来的两项，行为不变；新 App 见到 `web` 就顺手 `DshHosts.upsert()`，见到 `name` 就用它当实例名。
- `web` 按 `linkMode` 分叉：tailnet ⇒ `webUrl()`（tailnet IP 直连）；隧道 ⇒ `remoteUrl + '/?k=' + 口令`（含口令，扫完点开就是已授权会话，不用再输）。

### 关键设计：**二维码只走点阵，不走 SVG/data-URL**

最初把 `pairQrSvg()` 的 data URL（实测 57,482 B）塞进 volatile 暴露给前端，被否掉：volatile 字段会落进
profile 的 `cordis.patch.yml`（0.3.0 已实测），几十 KB 的 base64 会把补丁文件撑起来，而且每次重算都写盘。

⇒ `lib/pairqr.mjs` 改为导出点阵：

- `pairPayload({ relayBase, topic, readToken, web, name })` → 上面的 URI
- `pairQrMatrix(payload, { ec })` → `{ count, bits }`，`bits` 是**行优先位图的 base64**（57×57 ⇒ 544 字符）
- `pairQrSvg()` / `pairQrDataUrl()` 仍保留（非 volatile 场合与测试用）
- `PAIR_WEB_MAX = 512`

浏览器半边拿到 `count` + `bits` 后自己用 canvas 画；宿主侧只多出几百字节的 volatile。
纠错等级取 **M**（15%）：手机屏反光/指纹常见，L 太小扫不动；Q/H 把点阵撑大反而更难扫。
出码选型 **`qrcode-generator@2.0.4`**（零依赖、`main=dist/qrcode.js`、ESM 可直接 `import qrcode from`）。

### App 侧选型：**zxing core + 自绘 Camera2**，不用 zxing-android-embedded

- `com.journeyapps:zxing-android-embedded:4.3.0` 的 AAR 只有 151,839 B，但 `CaptureActivity` 继承
  `AppCompatActivity`，jar 里 `androidx/` 命中 5 个类 ⇒ 会把整条 androidx 依赖链拖进来（本 App 只有 okhttp，
  **一个 androidx 都没有**）。**弃用**。
- `com.google.zxing:core:3.5.3`（607,650 B，纯 Java 无 Android 依赖）已确认含
  `PlanarYUVLuminanceSource` / `MultiFormatReader` / `HybridBinarizer` / `DecodeHintType` / `BarcodeFormat` 等。
- 落地 `ScanPairActivity.kt`：`Camera2` + `ImageReader`(YUV_420_888) → `PlanarYUVLuminanceSource` →
  `MultiFormatReader`（`DecodeHintType.POSSIBLE_FORMATS = [QR_CODE]` 减少开销）。

### 坑一：相机初始化放主线程 ⇒ ANR

首版在 `TextureView.onSurfaceTextureAvailable` 里同步 `open()`，而 `getCameraIdList()` /
`getCameraCharacteristics()` / `openCamera()` 都是跨进程调用，模拟器上直接 ANR（界面黑住，日志 `ANR in xyz.cpyh.dshpush`）。

**修法**：`onSurfaceTextureAvailable` 只记下 `surface`，把「列相机 → 选后置 → 查特性 → setRepeatingRequest」
整条链路丢到 `HandlerThread`；`ImageReader` 的 `OnImageAvailableListener` 也在同一后台线程，
解码完再 `runOnUiThread` 回主线程。**同一把相机不能被两个线程碰**，所以开相机与解码共用一条 HandlerThread。

### 坑二：模拟器预览是合成场景，必须验「同 jar 解码」

模拟器相机是虚拟场景（绿底网格图），拿它当靶子只能证明「能出图」，证明不了「能解出正确载荷」。
真正的闭环验证：**宿主侧 `pairQrMatrix()` 生成点阵 → 展开成 zxing 能吃的亮度数组 → 用 App 里同一个
`com.google.zxing:core:3.5.3` 解码 → 比对解出的字符串与 `pairPayload()` 逐字节相同**。
这一步过了，才说明「插件出的码，App 一定认得」。

### 坑三：ntfy 发中文通知必须显式 UTF-8

`curl -d "中文"` 在中文 Windows 的 bash 里会被按 GBK 发出去，ntfy 收到的消息是乱码。
**必须**先把正文写进 `.txt`（以 utf-8 编码），再
`curl --data-binary "@msg.txt" -H "Content-Type: text/plain; charset=utf-8"`。
校验时也别看终端输出（终端按 GBK 解 UTF-8 一样是乱码），要 `json.loads(open(f,'rb').read().decode('utf-8'))` 再比字符。

### 交付

- **host-plugin 0.6.0**：`lib/pairqr.mjs`（新）、`lib/index.js` 的 `PairBox`、`lib/client.js` 的二维码面板、
  `selftest-pair.mjs`。
- **android-app 1.33.53 / versionCode 159**：`ScanPairActivity.kt`（新）、`AndroidManifest.xml` 加 `CAMERA` 权限、
  `MainActivity` 入口、`PushService.parsePass()` 认 `web`/`name`。
- APK **17,018,716 B**，在线 `?v=159` sha256 与本地逐字节一致
  （`98d383af83bb5a5421e12b131000e82871bd6e514553e4fc658ee31001b9890e`）；更新通知 id `UDILwIISxHTy`。
- 私有仓 `63d47a0`。

## §7.34 插件页补上 App 下载入口（2026-10-28，用户 m19307）

### 需求

> 「还有一点，我们插件上是不是也要有我们app的下载连接或者下载二维码才行，方便用户下载」

动机很实际：扫码配对（§7.33）的前提是**手机上已经有 App**。没有的话，用户卡在第一步，
而插件页此前只有「生成配对二维码」，没告诉人去哪装 App。

### 落地

`host-plugin/lib/client.js` 新增 `AppDownloadRow`，排在 `PluginConfigPage` 的第一位
（在「扫码配对」之前——先装 App，才谈得上配对）：

```
手机 App 下载
还没装 App？手机扫下面的二维码直接下载最新版 APK（安卓，约 17 MB），
装好后回这里点「生成配对二维码」即可。

[185×185 二维码]   https://blog.cpyh.xyz/dsh-push-latest.apk
                   插件介绍页与更新日志
                   下载页上的包永远是最新版；装好后系统还会在发版时收到更新推送。
```

### 为什么点阵写死在浏览器半，不走 volatile

这是本次唯一的设计判断，值得记下来：

- 下载地址是**与安装者无关的常量**——谁的插件都指向同一个下载页，不像通行证/隧道地址那样每台机器不同。
- volatile 写入会**持久化进 profile 的 `cordis.patch.yml`**，还会**热重启本插件 fiber**（这是 §7.33 踩过的坑）。
  为一个永远不变的常量付这两样代价毫无意义。
- 写成常量后，设置页一打开就能看见码，不必先点「生成」。

所以：

```js
const APP_DOWNLOAD_URL  = "https://blog.cpyh.xyz/dsh-push-latest.apk";
const APP_DOWNLOAD_PAGE = "https://blog.cpyh.xyz";
const APP_QR_COUNT = 29;   // 29×29 模块，纠错 M
const APP_QR_BITS  = "/gxj/BbUUG66Drt1LLXbp8kuwS9xB/...";  // base64 行优先位图，144 字符
```

点阵由 `lib/pairqr.mjs` 的 `pairQrMatrix(APP_DOWNLOAD_URL)` 生成后抄进常量；画法照抄 `PairRow`
（每格 5px、静区 4 格、`imageRendering: pixelated`）。

### 关键约束：不要写死版本号

下载页上的 APK 由 `verify/release-fast.ps1` 的**步骤 3b**每次发布覆盖（见 §7.35），
所以文案只写「永远是最新版」，**绝不写 `1.33.53` 这类版本号**——写死了下次发版就开始骗人。

### 验收（三层，全部实测）

1. **点阵自解码**：把常量位图展开成亮度数组，用 `jsqr` 解 → `"https://blog.cpyh.xyz/dsh-push-latest.apk"`，逐字相同。
2. **真实浏览器渲染后再解码**：无头 Chrome 打开插件详情页 → 抓 `canvas.toDataURL()` → `jsqr` 解
   → `size=185x185`、`decoded` 与常量一致。**这一步才算数**——常量对不代表画出来对。
3. **链接可达**：`curl -sSL` 这个地址 → `http=200 size=17018716 ct=application/octet-stream`，
   sha256 `98d383af…` = 当时最新的 1.33.53。

页面级断言（VM1 无头 Chrome 390×844）：
`{"hasSection":true,"hasDl":true,"hasUrl":true,"hasPair":true,"qr":{"w":185,"h":185},"canvases":1}`

### 交付

- **host-plugin 0.6.1**：npm 已发布（99.8 kB / 13 文件，shasum `0de4b37f18259bc6bc2f08d4a47cc57168d7370b`），
  `dist-tags.latest = 0.6.1`。
- 笔电 profile 与 VM1 均升到 0.6.1（VM1 重启后服务端取到的模块 42,902 B，`AppDownloadRow` 命中 2 处）。
- 自测：`plugin-selftest.mjs` **149/149**、`selftest-pair.mjs` **34/34**。
- 私有仓 `7564567`。

### 顺手记下的环境坑

- **VM1 上 `ssh ... "含 pnpm 与重定向的长命令"` 会静默失效**（返回空、rc=0，命令根本没跑）。
  可靠形态：`scp` 脚本到 `/tmp` → `bash /tmp/x.sh > /tmp/o.log 2>&1` → 单独 `cat` 日志。
- 笔电 `pnpm add dsh-push-host@0.6.1` 会把 profile `package.json` 里的
  `file:E:/.../dsh-push-host-0.6.0.tgz` 改写为 `"0.6.1"`，属正常（之后走 registry 而不是本地 tgz）。

## §7.40 自助开通（免发号密钥）+ 真实客户端 IP 透传（host-plugin v0.7.0 → v0.7.2，2026-10-29）

### 需求
用户 m19862「那如果是其他的用户呢，他们如果安装了我们的插件该怎么办呢」、m19916「最终目标是，客户安装插件、手机 app 后，可以直接扫码完成配对，就能正常接收通知、正常进网页，不需要其他繁琐步骤」、m19988「动手吧，按你觉得合理的来」。

旧流程要求用户在插件设置里填 `provisionToken` 才能发通行证，这等于「必须先找我们」。改成**任何人装上插件就能自己领一条通道**。

### 服务端（阿里云 relay）
- `/usr/local/bin/dsh-provd.py` 新增免鉴权 `POST /enroll`（唯一不需要 token 的动词）：校验 `name` 规则 `^[a-z0-9][a-z0-9-]{1,30}$`，随即建 ntfy 用户 + 发读/写 token + 注册 answer-relay host（`hk_` 由 relay 自动生成），一次性返回 `topic/readToken/writeToken/host/hostToken/relayBase/answerBase`。
- 幂等：同名重入直接回同一套凭据，不重复建号。
- 限流：`/var/lib/dsh-provd/enroll.json` 按 IP 记账，**每小时 2 次、每天 6 次**；超限回 `429 {error, retryAfter}`。状态文件在**进程内存里也有副本**，只删文件不重启服务不生效——必须 `systemctl restart dsh-provd`。

### ★ 排查出来的真实缺陷：所有外部客户端都被记成 `127.0.0.1`
现象：VM1（外网出口 `182.148.119.196`）走公网 `/provision/enroll`，`enroll.json` 里记的却是 `127.0.0.1`。

根因链（三层，缺一不可）：
1. 边缘 `edge` 容器（host 网络）的 **stream 层**在 443 用 `ssl_preread` 按 SNI 分流，`proxy_pass` 把**原始 TCP 字节**转给 `127.0.0.1:9443` —— 于是 9443 上 HTTP 层看到的 `$remote_addr` 对**所有客户端**都是 `127.0.0.1`。
2. `edge-http.conf` 的 `/provision/` 确实写了 `proxy_set_header X-Real-IP $remote_addr;`（配置本身没错），但 `$remote_addr` 此时已经是 127.0.0.1。
3. `dsh-provd.py` 取 IP 的代码 `fwd = (self.headers.get('X-Real-IP') or '').strip() or self.client_address[0]` 本身也是对的。

⇒ 后果：限流退化成**全局每天 6 次**，第 7 个用户就永久 429。这是上线后才会炸、且极难复现的缺陷。

修法：用 **PROXY protocol** 把真实 IP 从 stream 层带到 http 层（edge 的 nginx 1.29.2 带 `--with-stream_realip_module`）：
- `/root/edge/nginx.conf`（容器的 `/etc/nginx/nginx.conf` 是 **ro bind mount**，必须改宿主机文件）：stream server 里加 `proxy_protocol on;`；`http {}` 顶部加 `set_real_ip_from 127.0.0.1; set_real_ip_from ::1; real_ip_header proxy_protocol;`。
- `/root/edge/conf.d/edge-http.conf`：四个 `listen ...:9443 ssl;` 全部改成 `listen ...:9443 ssl proxy_protocol;`（bind mount 也是 ro，改宿主机）。
- `docker exec edge nginx -t` 通过后 `nginx -s reload`。
- 备份留在 `/root/edge/*.bak-realip-<ts>`。

验收（全部实测）：VM1 → 记 `182.148.119.196`；笔电 → 记 `111.9.5.85`；两条完全独立；VM1 第 3 次被 `429 {retryAfter:3600}` 挡住时笔电不受影响。四站点 `ntfy/blog/git/cpyh.xyz` 全部 200，`/provision/enroll` 的 GET 回 401（正常）。

### 插件端（host-plugin）
- `PushHost` 拿不到 `provisionToken` 时不再报「缺少发号密钥」，面板显示**一键开通**按钮；点击 → volatile `provisionAction=enroll` + `provisionSeq` → 宿主 `enrollCall()` → 成功后 `writeCredentialsPatch()` 写盘 + 内存注入 `host/topic/ntfyToken` + 重启轮询，用户**不必重启宿主**就能收到第一条推送。
- `lib/pairqr.mjs`：`pairPayload/pairQrMatrix/pairQrSvg/pairQrDataUrl`。**只把点阵（`{count, bits}`，base64 行优先位图）放进 volatile**，不塞 SVG/data URL——volatile 会落到 `cordis.patch.yml`，几十 KB 会把补丁文件撑起来。
- 载荷 `dshpush://v1?base=&topic=&token=&web=&name=`：`web`/`name` 做 percent-encoding，`base/topic/token` 保持原文以兼容旧 App（旧 App 忽略多出两项）。

### UX 缺陷（v0.7.1/0.7.2 修）
1. **失败后按钮卡死**：busy 解锁只有「`provisionDone === seq`」和 30s 硬超时两条路径。宿主那次 volatile 写一旦丢了（补丁热重启 / 网络断），按钮半小时内点不动，用户看到的是「点了没反应」。修：硬超时 30s→**12s**，并新增「`provisionResult` 一变就立刻解锁」（失败时宿主同样会写 `开通失败：…`，这条路径以前完全没被用上）。
2. **429 提示不说多久**：服务端回 `retryAfter` 秒数，客户端原来只显示「开通太频繁」。「等一分钟」和「等一天」差太多 → 现在换算成 `N 小时 / N 分钟`。

### 发布
- npm：`0.7.0`（一键开通）→ `0.7.1`（面板解锁）→ **`0.7.2`**（429 提示）。`dist-tags.latest = 0.7.2`；每个版本发完都要 `npm dist-tag add ... latest` 并等 registry 传播（实测 `npm view` 会先看到旧值）。
- 自测：`plugin-selftest.mjs` **161/161**（含 `/enroll` 200、429+retryAfter、字段残缺三态）。
- 部署验证：VM1 / 笔电 `pnpm add dsh-push-host@0.7.x` → 重启 `dsh-net.sh restart` → 从 index 抓 `dsh-push-host/client.js&rev=` 拉模块，`grep 12000/resultRef` + `node --check` 双证。
- 私有仓 `2f427a4`；公开镜像四端 `9895723`。

### 局限
- 免费额度按 IP 记账：同一出口 IP（公司/校园 NAT）后面的人共享配额。
- 快速隧道域名每次重启会变，但口令不变，旧链接有效到过期。

## §7.35 插件一键开通后「二维码一直不出来」（2026-10-29，用户 m20748 报障）

### 现象
点「一键开通」后按钮转很久，最终既没出二维码也没任何提示（转完就恢复成原按钮，页面像什么都没发生）。

### 根因：三条叠在一起
1. **完成标记永远匹配不上**（`lib/index.js` · `PairRow`）：原代码 `const done = text('provisionDone')` 与本地的 `pairSeq` 比较，但宿主写 volatile 时写的是**它自己的序号**，两边从不对齐 ⇒ `busy` 只能靠 30s 硬超时解锁，而解锁时结果已经被丢掉。
2. **失败时什么都没留下**：`provisionResult` 只在**成功**分支写。开通失败（401 / 429 / 超时）时 volatile 里没有任何痕迹，面板无从显示，用户只看到「转完没反应」。
3. **点卡片进不去详情页**（只是挡在验收路上，不影响真实用户）：`dsh-push-host` 那行文字是 `<button aria-label="查看 dsh-push-host">`，点文字外层 div 不会触发 React。自动化验收必须点这个 aria 按钮。

### 修法（v0.7.3）
- **完成标记回显序号**：宿主处理完 `provisionAction` 后，把 `provisionDone` 写成**请求里带来的那个 `provisionSeq`**（原样回显），客户端只做 `done === seq` 比较，两侧天然对齐。
- **失败也写状态**：`provisionResult` 在成功/失败两条分支都写（失败写 `开通失败：<原因>`），面板据此解锁并显示原因。
- **结果落 store 再落 volatile**：`PairBox` 新增 `storeKey()` + `applyStore()`，配对结论先写进程级 store 再镜像到 volatile，fiber 重启后能把结论重新贴回面板（`plugin-selftest` 新增 3 条覆盖：停机的 fiber 把结果交给接替它的 fiber、重启后重新镜像、store 按 host+凭据分键）。
- 客户端 `PairRow` 的解锁条件改为「`busy` 且（`status` 变化 或 12s 硬超时）」，并在 `status` 非空时**始终**显示文字。

### 验收（实测）
- 自测：`plugin-selftest.mjs` **161/161**、`selftest-pair.mjs` **37/37**（新增 `done marker: echoes the pairSeq so the button un-busies`、`failure: status explains what is missing`、`failure: the reason survives a fiber restart`、`store: payload survives a fiber restart`、`store: the key is per host+credentials`、`guard: an absurd web entry refuses instead of making an unscannable code`）。
- 端到端（无头 Chrome，笔电 `127.0.0.1:3081`）：点 `button[aria-label="查看 dsh-push-host"]` → 详情页 → 点「生成配对二维码」→ **canvas 185×185、深色像素 10,375** ⇒ 码真的画出来了。
- 服务端模块核对：从 index 抓 `dsh-push-host/client.js` 拉下的文件里 `statusRef` 命中 3 处、`生成中` 命中 2 处 ⇒ 跑的是 0.7.3。

### 发布
- npm `0.7.3`（`latest` 已指向）；私有仓 `c1a54fd`；公开镜像四端 `7bc94eb`。

### 教训
**「完成」这件事必须由服务端原样回显客户端的序号**。任何「宿主自己生成一个 id、客户端拿另一个 id 去比」的写法，在跨 volatile / 跨 fiber 重启的场景下必然对不上；而且这种错不会报错，只会表现为「按钮转完什么都没发生」——排查时先看 `busy` 的解锁路径有几条、结果在失败分支里有没有被写下来。

## §7.36 二维码「还是不出来」的真因：fiberIsActive 在 apply 期间恒为假（host-plugin v0.7.4 → v0.7.5，2026-10-29）

### 背景
§7.35 修完后用户仍报同样现象。用户 m20942 一句话点破了我的假验收：

> 「你不会是看见的app下载的二维码吧，我实际点扫码配对的生成配对二维码还是没有生成呢」

上一轮的验收探针取的是 `document.querySelector('canvas')`，而**页面第一个 canvas 正好是顶部「手机 App 下载」的静态二维码**（解开就是 `https://blog.cpyh.xyz/dsh-push-latest.apk`）。所以「canvas 185×185、深色像素 10,375」证明的只是那张下载码，`扫码配对` 那张从头到尾没被画过。教训：**验收探针必须锚定被测区块，不能取全局第一个同类元素**——同一页面上有两个 canvas 时，这条错误 100% 会复现。

### 真因（决定性，`host-plugin/lib/index.js` · `class PairBox.start()`）
```js
start() {
  if (!fiberIsActive(this.ctx)) return   // ← 恒为真地早退
  ...
}
```
`apply()` 执行期间 fiber 的状态是 **LOADING，不是 ACTIVE(2)**，所以 `fiberIsActive(this.ctx)` **永远是 false**：
- `loader/volatile-update` 监听器一个都没注册 ⇒ 点按钮写进 `pairSeq` 后宿主毫无反应；
- 紧接着的冷启动补算（v0.7.4 加的）也排在早退之后 ⇒ 重启后也不会补。

为什么 `PassProvisioner` / `RemoteAccessor` 没有这个问题：它们的 `start()` **不带这道守卫**，守卫只放在事后的 `schedule()` 里（那时 fiber 已经 ACTIVE）。

### 修法（v0.7.5）
- `PairBox.start()` 删掉 `fiberIsActive` 守卫（注册监听器本身是安全的），`schedule()` 里的守卫保留——它判断的是「定时器真正要干活的那一刻」。
- 新增回归测试（`selftest-pair.mjs` 新增 2 条）：假 ctx 用 **`fiber.state = 1`**，断言 `start()` 仍然完成订阅、且在把 state 切成 2 之后冷启动补算真的算出了点阵。**原来的假 ctx 一律用 `state: 2`，正好把这个 bug 完全盖住了**——测试通过反而给了假信心。
- 总计 `selftest-pair.mjs` **43/43**、`plugin-selftest.mjs` **161/161**。

### 验收（这次是真的）
- 模拟器 + 真 WebView（VM1 `<tailnet-vm1>`，装 `dsh-push-host@0.7.5`）：
  - 无凭据时面板出现红字「**凭据不完整：先配好 relay / topic / readToken 再生成二维码**」——修复前这里是完全空白，一个字都没有；
  - 补上凭据重启后**没有点按钮**，按钮文案已经是「重新生成二维码」、页面出现 `已生成：手机扫这一张就完成配对` ⇒ 冷启动补算自动补上了；
  - 扫码配对那张 canvas **260×260、深色像素 26,208**，把它 `toDataURL` 落盘后用 **jsQR 解码**得到：
    `dshpush://v1?base=https://ntfy.cpyh.xyz&topic=dsh&token=tk_…&web=http%3A%2F%2F<tailnet-vm1>%3A3080%2F%3Ftoken%3D…`
    ⇒ 码是真的、内容是对的（推送通行证 + 网页入口都带上）。
  - 点「重新生成二维码」再采样，深色像素从 26,208 变成 26,208（新序号产生新点阵，图案不同、尺寸一致）。

### 发布
- npm `dsh-push-host@0.7.5`（shasum `682ffefe693a82730241e3f614d919fe8c5f01b0`，与本地 `npm pack` 逐字节一致；`dist-tags.latest` 已指向，**tarball 从 404 到 200 约 90 秒**，别在 metadata 更新后立刻断定失败）。
- 私有仓 `7d4651e`。

### 教训（比上一个更值钱）
1. **`fiberIsActive` 只能在 `schedule()` / 定时器回调里用，绝不能用在本插件 `start()` 的第一行**。cordis 的 fiber 在 `apply()` 期间是 LOADING，这个组合会让「整块功能静默不工作」——不报错、不警告，页面就像什么都没发生。
2. **测试里的假 ctx 必须覆盖 `state: 1`**。全部用例都用 `state: 2` 时，这类 bug 一条都测不出来，测试通过反而是最危险的信号。
3. **验收探针要锚定被测区块**。同一页面出现第二个同类元素（canvas/img/button）时，「取第一个」的探针会把别的元素的成功当成被测对象的成功。

## §7.37 「扫码后手机报通行证被拒(403)」的真因：判据是「有没有配」而不是「配的能不能用」（host-plugin v0.7.6 → v0.7.8，2026-10-29）

**用户报障（m21547）**：工作台式机装好 0.7.7 插件，点「生成配对二维码」**成功出码**，手机扫码后 App 首页显示：

```
状态：通行证被拒(403)（v1.33.53）
服务器：ntfy.cpyh.xyz（topic dsh）
通行证：已配置✔
白名单：已加入✔
```

同一屏上还有 4 条历史推送记录 —— 说明这台机器的历史凭据曾经能用，只是**现在不能用了**。

**真因**：v0.7.6 的自助开通判据是

```js
if (!payload || payload.length < 12 || topic === '' || token === '') { ... enqueue enroll ... }
```

即「relay / topic / token 三个字段是不是空」。工作台式机字段一个都不缺（都是历史手工配的 topic `dsh` + 早已轮换掉的令牌），于是这段代码一次都不触发，直接把**必然被拒的码**画出来交给用户扫。判据本身错了：真正的判据是「这套凭据现在还能不能读到中继」。

**中继侧实证**（对 `https://ntfy.cpyh.xyz` 现场探，numpy 无关，纯 curl/fetch）：

| 情况 | `GET /{topic}/json?poll=1&since=1h` |
| --- | --- |
| 有效只读令牌 + 它自己的 topic | **200** |
| 垃圾令牌 + 任意 topic | **401** |
| 有效令牌 + **别人的** topic（如 `dsh`） | **403** |
| 有效令牌 + 不存在的 topic | **403** |

⇒ 手机看到的 `403` 正是「令牌有效但 topic 无权限」或「令牌无效」这一类，**预检能把它和 200 完全区分开**。

**修法（v0.7.8）**：把判据从「有没有配」升级成「配的能不能用」。

1. `PairBox.verifyCreds()`（`host-plugin/lib/index.js`）：拿 `phoneToken` 对 `{relayBase}/{topic}/json?poll=1&since=1h` 探一次，`res.ok` 才算有效；8 秒硬超时；任何异常一律当无效（宁可多开一次号，也不放一张扫了没用的码）。
2. `PairBox.prepare(key)`：每个 `pairSeq` 只预检一次；预检不过就当场走免密钥 `/enroll` 换一套凭据，然后重算二维码。`checkTried` **进来第一件事**就置位（不是成功才置），否则开通失败会让 `refresh()` 反复预检 → 反复 `/enroll`，把中继按 IP 的配额（2/小时、6/天）烧光。
3. `PairBox.cred(key)` + `this.freshCreds`：`readAny()` 的优先级是 volatile > resolved，而 volatile 会落进 profile 的 `cordis.patch.yml`。旧版通行证面板（0.3.0）写进去的历史 `topic` 会压住刚开通的新值，拼出「**新令牌 + 旧 topic**」这种必然 403 的混合载荷。所以刚开通出来的值单独存一份、优先级最高。
4. 失败原因不再被下一轮重算覆盖：`autoEnroll` 把 `自助开通失败：<原因>` 写进 `prepareError`，`refresh()` 复用它 —— 否则「中继日配额用尽 / 中继离线 / 服务已满」全都变成同一句「自助开通未成功」。

**自测**：`npm test` → `161/161` + `55/55`（新增 7 条）+ `21/21`。新增用例直接复刻这次的现场：`verifyCreds` 判无效 → 恰好一次 enroll → 载荷里是**新 topic + 新令牌**、且不再出现旧 topic；另一条钉住「凭据有效时不得白白消耗 /enroll 配额」。

**教训**：

1. **「配置齐全」不是「配置可用」**。凡是把凭据交给用户、让他据此做下一步动作的地方（出码、发链接、发口令），交付前必须用**同一条路径**验一次「它真的能用」，而不是只看字段非空。
2. **凭据有两套来源就必须定优先级**。volatile（会持久化进用户补丁文件）与凭据文件都是「持久化」，一旦两处都有同一个键，后写的赢不了先读的 —— 会让现场出现「刚换的新凭据不生效」这种极难理解的故障。
3. **失败原因要能穿过重算**。异步开通 + 事后重算的结构里，后一轮的兜底文案会盖掉上一轮的真因；真因必须存到字段上，而不是只写一次 volatile。

## §7.38 补一次：「点了生成二维码，面板停在正在校验凭据…」——预检把自己打断了（host-plugin v0.7.8 → v0.7.10，2026-10-29）

**用户报障（m21760）**：「感觉是卡住了呢」。截图：工作台式机插件页 `扫码配对` 下方固定显示

```
正在校验凭据（必要时会自动开通）…
```

中继侧的旁证很关键：那台机器所在出口**一次 `/enroll` 都没有打进来**（`/var/lib/dsh-provd/enroll.json` 的 IP 集合里没有新面孔，`dsh-provd` 也没有任何 40 分钟内的请求）。也就是说它连「开通」这一步都没走到，卡在预检里。

**真因（自伤）**：v0.7.8 的 `refresh()` 在启动预检**之前**先写了一次 volatile 状态：

```js
if (this.checkTried !== keyNow) {
  ... void this.prepare(keyNow)
  fail('正在校验凭据（必要时会自动开通）…')   // ← 就是这一句
  return
}
```

而写 volatile 会让本插件 fiber **热重启**（`cordis.patch.yml` 的 `pairSeq` 持久化机制决定了 0.7.3–0.7.5 一路都在这个坑里打滚）。于是：

1. `prepare()` 的 promise 跑在**即将被丢弃**的那个实例上；
2. 它跑完调 `schedule()`，而 `schedule()` 的第一句就是 `if (!fiberIsActive(this.ctx)) return`；
3. 旧 ctx 已失效 ⇒ 收尾那句 `refresh()` 被**静默丢弃**；
4. 面板停在预检提示上，永远等不到下一次渲染。

**修法（v0.7.9/v0.7.10）**：

1. **预检启动前不写任何 volatile**。进度交给页面自己的按钮转圈（`pairDone !== pairSeq` 表达），只在**有结论**时写一次。
2. `prepare()` 收尾**直调 `refresh()`**，不经过 `schedule()` 的 `fiberIsActive` 守卫 —— 收尾就是用户等的那张码，不能因为「实例换过」而放弃。
3. `verifyCreds()` 改成三态：`'ok'` / `'bad'`（401、403 才是确定被拒）/ `'unknown'`（其它状态码与任何异常）。`'bad'` 与 `'unknown'` 都要重新开通，但**文案必须分开**，否则用户永远分不清「凭据坏了」和「这台机器连不上中继」。
4. 两段网络动作都加**硬上界**：预检 10 秒、`/enroll` 15 秒（`withTimeout` + `AbortController` 双保险，因为有些 `fetchImpl` 会忽略 `signal`）。
5. `prepareError` 非空时**绝不出码**。二维码是一锤子交付：宁可报错让用户重试，也不能给一张赌运气的码。

**自测**：`161/161` + `59/59`（新增 4 条）+ `21/21`。新用例钉住两条不变式：

- 「预检在飞时 `refresh()` 不得写任何 volatile」（`config.pairStatus === undefined`）；
- 「预检永不 resolve 时也必须收尾，且不给码」（`凭据预检超时 …` + `pairCount === 0`）。

**教训**：

1. **异步操作不能与「会重启自己的副作用」同时存在于一次调用里**。这个项目已经为此踩了三次（0.7.3 二维码不出、0.7.4 `fiberIsActive` 恒假、这次 0.7.9）。判据很简单：**这一轮里我写过 volatile 吗？写过就说明后续的 `schedule()` 已经不可信了**。
2. **「用户按了按钮在等」的每一跳都必须有上界**。没有超时的 `fetch` 在真实机器上就是「一直转」；本地自测永远看不出来（本地网络总是秒回）。
3. **发布后要回读注册表**：`npm publish` 打印 `+ pkg@0.7.9` 时版本可能还在 staging（再发就 E409 `Cannot publish over previously staged version`）。判据是 `npm view dsh-push-host version` 真的变了，而不是发布命令的退出码。

## §7.39 「远程访问一直卡住不动」的真因：隧道层的失败从来没回到设置行（host-plugin v0.7.10 → v0.7.11，2026-10-30）

**用户报障（m128886 / m128888）**：工作台式机插件页 `状态：隧道建立中…` 永远不动；同屏 `包含的组件`
是「`dsh-push-host` 运行中」、版本 0.7.10。用户 m128946 另外报告 Tailscale 也好几个不通（那是另一件事，
见 §7.40）。

**真因（不是网络，是「没人回话」）**：`lib/remote.js` 的 `spawnTunnel()` 有四条失败路径 —— spawn 抛出、
child `exit`（还没拿到地址时）、child `error`、60 秒 `giveUp` —— 它们**只写 `this.lastError` 和日志**，
从不回调上层；`lib/index.js` 的 `up()` 又只判 `state.running === false`，于是「网关起来了但隧道没起来」
这种最常见的形态被当成「还在建立」，`state.error` 被无声丢弃。用户面对的是一句永远不动的「隧道建立中…」，
既不知道该等还是该动手。

**修法（v0.7.11）**：

1. `RemoteAccess` 新增 `onError` 回调 + `failStreak` 计数；四条失败路径统一走 `reportError(message)`，
   文案自动拼上 `logTail()`（读 `~/.dsh/logs/cloudflared-remote.log` 末尾，挑最后一行含
   `ERR/WRN/error/failed/Unable/refused/forbidden/403/429/dial` 的，去时间戳、截 180 字）。
2. `scheduleRestart()` 连败 **3 次**就停手，并在文案里直接写「点重建隧道再来一次」——以前是无限重试，
   表现就是永远转圈。
3. `RemoteAccessor.up()` 现在会 `state.error` → `remotePhase='隧道未建立'` + `remoteStatus=原因`；
   `up()` 里多一条 75 秒静默兜底 `watchUrl()`，专治「引擎、cloudflared、回调三方都不说话」。
4. 拿到地址时 `failStreak = 0` 且 `onError('')` 清空（访问器里空串直接忽略，不会把已显示的原因擦掉）。
5. 为离线验证加了注入口 `deps.makeEngine`（生产路径不变，仍是 `new RemoteAccess(options)`）。

**自测**：`161/161` + `59/59` + `21/21` + 新增 `selftest-remote-status.mjs` **20/20**，并已进 `npm test`。
新用例钉住：引擎交回 `state.error` 时必须显示、网关失败显示「未运行」、`onError` 实时落行、空回调不清原因、
20ms 看门狗给出可操作文案、`failStreak>=3` 停手且不留定时器、真实 spawn 一个不存在的 cloudflared 会上报并计数。

**正向回归**（本机 `C:/Temp/probe_remote.mjs`，新代码）：`cloudflared 已启动` → **4.5s** 拿到
`https://trusts-the-techniques-ballot.trycloudflare.com`，`onError` 收到空串 ⇒ happy path 没被改坏。

**教训**：

1. **「状态没变」和「状态没写」在 UI 上长得一模一样**。这个项目里凡是用户能看到的阶段（配对、开通、隧道、
   部署）都必须有「失败也要写一行」的不变式，并且失败文案要能被离线测试直接断言。
2. **重试策略要有止损**。带退避的无限重试看起来很稳，实际上把「确定失败」伪装成「还在进行」；3 次止损 +
   明确动作，比第 100 次重试有用。
3. **异常信息要带原文**。`logTail()` 那一行 `failed to dial api.trycloudflare.com:443` 比我们自己编的
   「隧道建立失败」值钱得多 —— 用户可以直接照着判断是网络还是防火墙。

## §7.40 顺带修掉的：Tailscale 全都不通，是边缘 nginx 的 PROXY 协议打崩了 derper（aliyun-relay，2026-10-30）

**现象**：笔电 `tailscale status` Health = `Tailscale could not connect to the 'Aliyun China' relay server`，
`Self.Relay = aliyun-cn`；`tailscale ping aliyun-relay`（<tailnet-relay>）与 `ssh root@<tailnet-relay>` 全 timeout。
但同一台机器**公网入口是好的**（`ntfy.cpyh.xyz` 200、`root@47.109.50.167` SSH 正常），而 `desktop-mcsej9h`
的 pong 直连 12ms ⇒ **只有经 DERP 的路径死了**。

**真因**：`/root/edge/nginx.conf` 的 `stream` 段里有 `proxy_protocol on`（2026-10-29 那批 real-ip 改造加的，
mtime 15:39），而 derper **不认 PROXY 协议头**，收到即 reset。证据是 `docker logs edge`：

```
"derp.cpyh.xyz" -> 127.0.0.1:4430 status=200 sent=0 recv=1517
recv() failed (104: Connection reset by peer) while proxying and reading from upstream
```

直连 `openssl s_client -connect 127.0.0.1:4430 -servername derp.cpyh.xyz` 握手正常、LE 证书有效 ⇒ 服务本身没病。
nginx 的 `proxy_protocol` 是 server 级指令，而 9443 那侧**必须**要它（`edge-http.conf` 全是
`listen 127.0.0.1:9443 ssl proxy_protocol;`），所以不能简单关掉。

**修法**：加一层 PROXY 头剥离代理 `/usr/local/bin/derp-strip.py`（纯 ASCII、无第三方依赖），
`127.0.0.1:4431 → 127.0.0.1:4430`，先 peek 12 字节判 v1（读到 CRLF）/v2（16 字节定长 + 2 字节长度 + 地址块），
无头则原样透传；systemd `derp-strip.service`（`Restart=always`）已 enable；edge 的 map 把
`derp.cpyh.xyz` 与 `default` 都改到 `127.0.0.1:4431`。

**★ 踩到的坑**：`/root/edge/nginx.conf` 是**单文件 bind mount**，`sed -i` 换的是 inode ⇒ 容器里看到的还是旧
inode（配置没生效，往它写还报 `Read-only file system`）。必须**截断写**（`cat new > file`）或改完
`docker restart edge`（约 3 秒停机，ntfy/git/blog 一并恢复）。

**验收**：`tailscale ping aliyun-relay` → `pong … via DERP(aliyun-cn) in 8ms`；`Health: []`；
`ntfy.cpyh.xyz/v1/health` 仍 200。

**教训**：给 **stream** 段加 `proxy_protocol` 等于给**所有**上游加，而 TLS 上游（derper）不会被 nginx 自动忽略；
凡是「A 站点需要、B 站点不接受」的 L4 差异，只能在 nginx 与上游之间插一层转换，不能靠配置开关。


## §7.41 公网隧道「卡在正在连接…」：三个无超时的 await + 一个实例泄漏（host-plugin v0.7.12/v0.7.13，2026-10-30）

用户 m129237：笔电升到 0.7.11 后仍然「一直无法正常创建公网隧道」。

**现场取证的第一个事实：隧道其实是通的。** 设置行显示「正在连接…」的同时，
`curl https://<那条隧道>/` 返回 **401**（我们网关的登录门）——链路活着，坏的是**状态显示**。
第二个事实：同一台机器的 DSH 进程里听着 **5 个网关端口**（1462/7327/7328/8693/8714）、
挂着 **4 个 cloudflared**。

**根因链**（缺一条都解释不了「地址有、界面空」）：

1. **实例泄漏**：每次浏览器写 volatile（点「重建隧道」= `remoteSeq`/`remoteAction` 落进
   `cordis.patch.yml`）都会热重启本插件 fiber ⇒ 新建 `RemoteAccessor` + `RemoteAccess`，
   旧实例的 http server 与 cloudflared 子进程**没有任何人 dispose**。多个实例抢着往
   设置行写 phase，而真正拿到地址的是已经没人读的旧实例。
2. **三处没有超时的 await**：`refreshDshCookie()` 的 `fetch`（默认无超时，web.log 里过期链接
   指向的端口可能被静默丢弃而不是 RST）、`prepareBin()` 的下载、`waitPublic()` 的探活
   `fetch`（边缘还没路由时既不回 530 也不 RST）。
3. **看门狗排错位置**：0.7.11 的 75 秒兜底排在 `await this.engine.start()` **之后**——
   start() 一卡，兜底文案永远轮不到执行。

**修法（0.7.12 / 0.7.13）**：

- 新实例**继承**旧实例的引擎（`REMOTE_ACTIVE` 进程级 Map）：地址不变、不掐还在跑的隧道、
  也不留僵尸进程；继承后必须**重新接线** `onUrl`/`onPhase`/`onError`——它们还指着已死 fiber
  的 config 对象（写进去等于扔进黑洞）。
- `withDeadline(promise, ms, label)` 统一上界：cookie 20 秒（单候选 4 秒）、
  cloudflared 准备 240 秒、`waitPublic` 每次探活 8 秒。
- 看门狗改为**先挂再 await**。
- 日志双写 `~/.dsh/logs/dsh-push-remote.log`（2MB 轮转）：
  `start(): 取 DSH 登录 cookie …` → `cand#N 换取 cookie` → `cookie 阶段结束（42ms）` →
  `准备 cloudflared` → `起隧道（路径）`。下次卡住直接 tail 就能看出停在哪一步，
  不必再靠猜（上一轮就是因为插件日志只进 DSH logger，在别的机器上根本看不到）。

**验收**：本机驱动器 `C:/Temp/probe_acc.mjs`（不起插件、直接驱动已安装/repo 的
`RemoteAccessor`）跑通全链：cookie 42ms → 网关监听 → cloudflared → **URL 3.3 秒**
→ 边缘路由 30 秒 → phase `已就绪`。
自测：plugin-selftest 161、credentials 54、pair 59、remote-bin 21、
remote-status **29**（新增两组：引擎继承、`withDeadline` 超时兜底）。

**坑（只在自测里会暴露）**：`withDeadline` 的定时器**不能 `unref()`**——
事件循环里只剩这个 await 时进程会带着 unsettled top-level await 直接退出，
看起来像「超时逻辑没生效」。正常路径在 `finally` 里 clearTimeout，不会白占定时器。

**遗留**：这台笔电上 0.7.12 之前创建的 5 个僵尸网关与 4 个 cloudflared 仍在
（`REMOTE_ACTIVE` 只认它上线之后创建的实例），要清干净需重启一次 DSH；不影响新版本工作。

### §7.42 0.7.16：桌面版换不到 DSH 登录 cookie（工作台式机「隧道通了但进不去」）

**报障**（m129470 / m129601）：工作台式机 `DESKTOP-MCSEJ9H` 升级 0.7.15 后重建隧道，
`GET /?k=…` 能协商 cookie、`/__dshpush/status` 200 且 `running:true`，但带 cookie 再 `GET /`
返回 **502 + Cloudflare 错误页**（笔电侧远程实测）。用户看到的是浏览器里 DSH 自己那句
`dsh web authentication required; reopen the URL printed by dsh web.`

**根因**：桌面版 DSH 的访问链接（含 per-process token）**不在** `~/.dsh/web.log`，
而在 `~/.dsh/web/dsh-desktop-stdout.log`（本机现成的 `DshWebForward` 就是读这个文件——
`WEB_DIR = path.join(HOME, '.dsh', 'web')`、`STDOUT_LOG = path.join(WEB_DIR, 'dsh-desktop-stdout.log')`）。
`webLogCandidates()` 扫了 `~/.dsh`、`~/.dsh/logs`、tmpdir、execPath、cwd、LOCALAPPDATA、APPDATA、TMP，
**唯独漏了 `~/.dsh/web` 这一层** ⇒ 拿不到 token ⇒ 没有 cookie ⇒ 上游 DSH 拒绝。

**修法**（`host-plugin/lib/remote.js`）：
1. `webLogCandidates()` 的 `extraDirs` 加 `join(homedir(), '.dsh', 'web')`。
2. 新增 `logWebEntries()`：扫全部候选日志，返回 `{url, token}`（新的在前，取
   `new URL(raw).searchParams.get('token')`）——把 **token 与端口解耦**。桌面版端口每次
   启动都换，旧实现只按日志里那条 URL 原样换 cookie，端口一过期整条失败。
3. `refreshDshCookie()` 重写：候选 = 日志原样（hostname→127.0.0.1）+ 每个 token × 每个端口
   （日志里出现过的 + `listeningPorts()`），每个 4s（`AbortSignal.timeout(4000)`），累计上限 24 次；
   成功即记 `dshCookie` / `upstreamPort` / `upstreamNote = 'cookie 交换成功：候选 #N → 127.0.0.1:port'`。
4. `forward()`：刷新重试后仍 401/403 时不再透传上游英文，改写
   `upstreamErrorPage('本机 DSH 拒绝登录 cookie：没能从日志里换到 token（…）')`（502，text/html）。

**验收**：`C:/Temp/verify_cookie.mjs` 在本机实跑——`logWebEntries()` 50 条，候选 #1 打 `127.0.0.1:3080`
（转发代理，无 `dsh-auth-`），候选 #2 打 `127.0.0.1:3081` → 拿到 `dsh-auth-…`（len 224）、
`upstreamPort=3081`、note `cookie 交换成功：候选 #2 → 127.0.0.1:3081`。
自测：plugin-selftest **161/161**、selftest-pair **59/59**、selftest-remote-bin **21/21**、
selftest-remote-status **36/36**。npm `dsh-push-host@0.7.16` 已上 latest（registry `time` = 06:52:50Z）。

**教训**：桌面版与 CLI 版把 token 写在**不同文件**里，"扫一堆候选目录"这种启发式必须
以**现有能用的实现**（本机 `dsh-web-forward.mjs`）为准逐条对齐，否则就是漏一层目录、静默 401。

## §7.43 「隧道通了但还是 502」：上游端口被同进程的邻居端口抢走（host-plugin v0.7.17，2026-10-30）

0.7.16 上线后工作台式机 DESKTOP-MCSEJ9H 的表现：`GET /` 是我们的登录门（401）、
`GET /?k=…` 换到了 cookie（303）、但带 cookie 再取就是 **Cloudflare 自己的 502**。

**取证**：桌面版 DSH 是**一个进程绑多个回环口**（本轮实例 52273 / 52275 / 52276），
其中邻居服务对 `/` 回 **401 且正文为空**。而 0.7.16 的 `probeWeb()` **只看状态码**，
把邻居当成了 DSH ⇒ 网关把所有请求都转给它，转发层自然全挂。

**修法（0.7.17）**：

1. `probeWeb()` 改判**指纹**，不再只看码：响应里有 `dsh-auth-` 头 = 5 分（真 DSH）、
   正文含 `dsh web authentication required` = 4 分、正文是 DSH 的 HTML 外壳 = 3 分、
   只有 401/200 而无特征 = 2 分（弱证据）；我们自己网关的「DSH 远程访问」登录页与
   **当前网关监听端口**一律排除，避免自己转自己。
2. 命中 401 时按分数从高到低**逐个重试**（`recover()`），不再"第一个就定终身"。
3. `res.statusCode` 笔误改成 `res.status`（同一个名字在 `fetch` 的 Response 上取到
   `undefined`，会让"401 算不算 401"直接翻转）。
4. 自测补一节（selftest-remote-status **41/41**）：造三个假上游——空正文 401、真 DSH 401、
   我们自己的网关页——断言只认中间那个。

**验收（真机）**：工作台式机日志从 `候选 #1 打 52273 拿不到 dsh-auth` 变成
`选中 52273（dsh-login，5 分）` → 网关监听 52343 → 隧道
`https://responsibilities-princess-entertainment-represented.trycloudflare.com` → `公网链路已就绪`；
笔电侧 `curl https://<隧道>/` 回到 401 + 我们的登录页（链路活）。
npm 侧本轮仍只有**暂存**（token 缺 Bypass 2FA，`E409 Cannot publish over previously staged version`），
所以是打包 tarball 直接投送到那台机器上装的。

**教训**：判"这是不是我要的上游"必须用**内容指纹**，不能用状态码；
同机多端口是桌面版的常态，`127.0.0.1:<某端口>` 不等于 DSH。

## §7.44 App v1.34.0：一个通行证 → 多台设备同时订阅、可单独吊销、相册选码（android-app，2026-10-30）

用户 m129936 的五条要求：①能扫多台的码 ②同时收 ③每台都保存 ④能单独吊销、要时重扫
⑤扫码时可从本地相册选。

**数据模型**（新文件 `Devices.kt`）：`devices` 偏好项里存 JSON 数组，
`id = "d" + Integer.toHexString((base|topic).hashCode())`——**id 由 base|topic 派生而不是随机数**，
同一个插件重新出码仍是同一条记录（否则每扫一次多一行，`lastTs:<id>` 游标与已读态也跟着断）。
`upsert()` 幂等：新建 / 更新（含**吊销后重扫 = 恢复**）；老用户升级时 `migrateLegacy()` 把旧的
`token` 迁成第一台，保证推送不会突然消失。

**订阅**（`PushService`）：从单例 `ws` 改成 `conns: HashMap<topicKey, WebSocket>`，
每台一条连接各自退避重连；`subStates` 记每台的「已连接 / 通行证被拒」，主页无需持有 Service 即可读。

**界面**：状态卡加「设备：N 台在线」，下面一张清单列出每台（名字 · topic · 状态），
每行一个「吊销」；吊销只断它、留记录（便于认人），行变灰显示「已吊销 / 重新扫码」。
消息列表的时间行后面追加来源设备（`13:24:50 · 工作台式`）。

**扫码加相册**：`ScanPairActivity` 底部「从相册选一张」→ `ACTION_PICK`（失败回落
`ACTION_OPEN_DOCUMENT`）→ `contentResolver` 解码 → 全图先试，不行再九宫格切片重试。

**本轮踩到的三个坑**：

1. **相机重开把相册结果吃掉**（真 bug，已修）：从图库回来自动重开相机会失败
   （`fail("相机打不开（3）")`），而它 `handler.postDelayed({ finish() }, 1600)` ——
   finish 抢在解码前面，结果回给 MainActivity 时已经变 CANCELED，表现是"选了图什么都没发生"。
   修法：`picking` / `albumBusy` 两个标志，任一为真时 `open()` 直接返回、`fail()` 不排 finish；
   解码失败才重开相机，否则用户会停在一个死页面。
   （判据：`adb logcat -s ScanPair` 现在会打 `album: 打开图库 / album: 回来 / album: 解出=N / hit: 载荷长度=N`。）
2. **`base` 参数没解码**：`parsePass()` 里 `web`/`name` 都做了 `URLDecoder`，只有 `base` 没有，
   于是 `base=https%3A%2F%2Fntfy.cpyh.xyz` 被判成"中继地址不对"。第三方二维码工具都会编码，
   现在先解码再看协议头。
3. **后端炸栈**：`Backend Internal error: Exception during psi2ir / Caused by: StackOverflowError`，
   `WebActivity.kt` 那条 320+ 段巨型字符串链按左结合递归 O(N)。仓库里的 `gradle.properties`
   早已修好（`-Xss8m` + `kotlin.daemon.jvmargs=-Xss16m`），但**构建机上那一份是旧的** ⇒
   psi2ir 炸栈再次复现。教训：构建机上的 `gradle.properties` 必须与仓库同步，否则会造出
   "代码没问题"的假象。
4. **upsert 只认 id 会登记重复**：`idOf` 派生之外，还要按 `base|topic` 兜底匹配，
   否则历史遗留/手工写入的 id 会让同一台设备出现两行。

**验收（`emulator-5556`，Android 15 AVD `dsh-pixel`）**：两台同时在线并各自收到推送（未读数递增）→
吊销其中一台后它再推不进来、另一台照收 → 列表显示「已吊销 / 重新扫码」→
相册选码把已吊销的那台**恢复成已连接且不产生重复行**（id 派生 + `base|topic` 兜底匹配）；
消息行显示 `13:24:50 · 工作台式`。

**环境备注**：`dsh-p16`（Android 16/API 36）这台 AVD **全设备级输入失效**
（`dumpsys input` 里 `ActivityRecordInputSink` 卡在旧焦点），`input tap` 一律不生效、
`input keyevent` 正常；不是 App 的 bug，换 Android 15 的 `dsh-pixel`（`emulator-5556`）即恢复。

## §7.45 发布闸卡了五轮：一个正则、一个 `-F NUL`、一个空 `$env:TEMP`（App 1.34.1，2026-10-30）

`SUMMARY: 9/9 passed` 打得好听，但 `deploy` 行被三连挡（`push-received` / `mid-unique` /
`entry-unread` 全 False），APK 一直没上传。逐层剥出来的五个坑，按发现顺序：

1. **验证器只在 `-Fresh` 时才写种子**，而我先在 5554 上留了多设备测试偏好（topic `dsh-mtest-a/b`），
   它却往 `dsh` 里推 ⇒ 永远收不到。
2. **`since=latest` 会吃掉启动窗口里的推送**：消息发出时 App 还没连上，`latest` 只给"订阅之后
   新产生的"，那条就永久丢了。改成 **`since=10m`**（多设备时代每台都有自己的游标，重连补历史更重要）。
3. **真正的拦路虎是断言正则**：`auto-verify <epoch>.*?mid&quot;:N,&quot;read&quot;:` 依赖 `mid` **紧跟** `read`，
   而 v1.34.0 在中间插了 `dev`（来源设备）⇒ 匹配 0 条。改成 `[^}]*?`（不跨越消息对象边界）。
   教训：**断言不要和消息字段顺序耦合**，用 `[^}]*?` 限定在同一对象内。
4. **`ssh -F NUL` 只有 Windows 自带 OpenSSH 认**：本机 `ssh` 解析到 DSH 自带的 `/usr/bin/ssh`
   ⇒ `Can't open user config file NUL`，构建步 rc=255。改成真实空文件
   `C:\Windows\Temp\dsh-ssh-empty.cfg`（两种 ssh 都吃）。
5. **`$env:TEMP` 在该上下文是空的**，`Join-Path $env:TEMP ...` 得到空串 ⇒ `ssh -F ""`。
   **而且**我第一版把空文件路径写成 `Join-Path $OutDir`，`$OutDir` 也是空 —— 用字面路径最稳。
6. **PS 5.1 按 GBK 读 `.ps1`**：我新加的中文注释被误解码，行尾字节吃掉换行，**把下一行
   `$sshCfg = ...` 整行吞进注释** ⇒ 变量恒空、报 `Test-Path : 路径为 Null`。
   `.ps1` 一律纯 ASCII（AGENTS.md 早写了，这次是复读）。

**最终**：`SUMMARY: 10/10 passed` → `[PASS] deploy` → `?v=161` 线上
`Content-Length: 16920953`、md5 与验证器安装的那个包完全一致（`0af6b439008bd44c412ecf760c47708d`），
更新通知 id `AvJrdN7vCCJn`；四个公共远端镜像到 `975ac90`。

**教训（这条最值钱）**：`9/9 passed` 与「真的部署了没」是两件事——看 `DBG rows=8 fail=N` 那行，
`deploy` 一旦被 skip，SUMMARY 仍然好看。凡是我说"发布完成"之前，必须先确认
`?v=<versionCode>` 的 md5/size 与我构建的包一致。

## §7.46 设备清单从首页收进头像弹窗（App v1.34.2 / versionCode 162，2026-10-31）

**用户原话**（m131217）：

> 已连接设备的框能只在点开头像时显示或者在有时间点击dsh网页时显示吗，还有吊销后的设备就不要
> 显示了，下次可以点头像再次扫码进行

### 改法
- 首页不再挂 `deviceCard`（v1.34.0 那张「已连接的设备」卡片整块删掉，`renderDevices()` 同步移除，
  `refresh()` 里那一行调用也删掉）。原来 `deviceBox`/`deviceCard` 两个字段一起删干净。
- 新增 `showDevices()`：`AlertDialog` + `ScrollView`，标题「设备」。
  - **只列未吊销的设备**（`Devices.all().filter { !it.revoked }`）；有吊销记录时底部补一句
    「已吊销 N 台（不在上面显示）；要恢复就重新扫它的码。」
  - 每行：`label` + 「`topic` · 连接状态」；点名字进那台机器的 DSH 网页（有 `web` 才可点）。
  - 右侧「吊销」→ 仍走 `confirmRevoke()`；**吊销成功后先 `dismissDevices()`，还剩别的设备就
    `window.decorView.postDelayed({ showDevices() }, 150)` 重开**，这样被吊销的那行当场消失。
  - 底部两颗：「＋ 加一台（扫码/相册）」（`startScan()`）与「换通行证」（`openTokenCard()`）。
- 头像：`setOnClickListener { showDevices() }`（原来是开/关凭证卡片）；**长按仍然直接开凭证卡片**，
  两个入口都在。状态卡里那句「下方清单可单独吊销」改成「点头像看清单」。

### 坑
1. **用 Python 改 Kotlin 字符串字面量里的 `\n` 会被二次反转义**：`<<'PYEOF'` heredoc 里写的
   `"\n"` 落到文件里变成了真换行，Kotlin 报 `expecting '"'`（MainActivity.kt:1151）。
   ⇒ 这种跨行的文案改用 `"第一句" + "第二句"` 拼接，别在字符串里塞 `\n`。
2. 弹窗重开依赖 `window.decorView.postDelayed`：不能在 `AlertDialog` 的按钮回调里同步 `show()`，
   否则旧窗口 dismiss 的新消息会把新窗口一起带走。

### 结果
`SUMMARY: 10/10 passed`，`?v=162` 线上 `Content-Length: 16921605`；
四个公共远端镜像到 `4e09959`；更新通知 id `cd6NL4FYRBb9`。


## §7.47 多设备的身份键少了机器名：扫第二台把第一台顶掉（App v1.34.3 / versionCode 163，2026-11-01）

**用户原话**（附手机截图：设备弹窗里只有 `laptop` 一行 + 「已吊销 1 台」）：

> 我想新增一个，去扫码后还是显示的之前的没有新增的，但是点击进去却是新的设备的网页

### 根因

`Devices.idOf()` 只用 `base|topic` 派生 id，`upsert()` 又按 `base|topic` 兜底匹配 ——
而**多台机器共用一个 topic 是常态**（我们三台 DSH 的中继都是 `ntfy.cpyh.xyz`、topic 都叫 `dsh`）。
于是扫第二台的码不是「加一台」，而是**把第一台那一行改写**：`name` / `token` / `web` 全被换成新机器的，
`revoked` 还被顺带清成 `false`。症状正好对上用户那两句话：

- 清单里还是那一行 ⇒ 「看着像没新增」；
- 那一行的 `web` 已被换成新机器 ⇒ 「点进去却是新设备的网页」。

v1.34.0 的验收（§7.44）没抓到，是因为那两台测试机用的是**不同 topic**，恰好绕开了这个键。

### 改法（`Devices.kt`）

- `idOf(base, topic, name)`：机器名进 id（`trim().lowercase()` 归一）；另留 `legacyIdOf(base, topic)`
  只用于认旧记录，不再拿它生成新记录。
- `upsert()` 判「是不是同一台」的顺序：
  ① `id` 相等 → ② 同 `base|topic` 且机器名大小写无关相等 →
  ③ 载荷**没带机器名**（旧插件 / 手粘一串 `tk_`）才退回 v1.34.0 老逻辑（先 legacy id，再同 `base|topic` 第一条）。
  都不中 ⇒ **新增一行**。
- 命中旧记录时 **id 保持旧值不动**：`lastTs:<id>` 游标与已读态挂在 id 上，换 id 等于把这台的历史抹掉。
- 没带机器名时宁可更新别人也不新增：给老用户凭空多一行重复设备，比少一行更难解释。

### 顺带两处（同一处症状的另一半）

- `PushService`：收到推送时 `Devices.setWeb(attrId, webLink)`（`attrId` 认得出是谁才写）。
  此前 `setWeb()` 是**死代码**，清单里那行的 `web` 只有扫码那一刻的值，而 **DSH Web 每次重启 token 必变**
  ⇒ 那行链接必然过期，点进去要么 404 要么落到别人的页面。
- `MainActivity`：从清单点「＋ 加一台」去扫码的，配完 `postDelayed({ showDevices() }, 300)` 自动把清单弹回来
  （新字段 `reopenDevicesAfterScan`，扫码取消/失败要清标志）；`applyPass()` 用 `upsert` 的返回值区分提示——
  同名重扫说「X 本来就在清单里，已更新它的通行证」，别让用户以为加了两台。

### 老用户升级后要做的动作

被顶掉的那台记录**已经丢了**（name/token/web 都被覆盖），升级不会自动补回来：
**两台的码各扫一次**即可 —— 先扫的那台沿用旧 id（游标不丢），后扫的那台新增一行。

### 结果

`release-fast.ps1` 全程 55s（gradle 38s），APK `16922469` 字节；
线上 `?v=163` 返回 200、大小与 sha256 都与本地产物一致，`blog.cpyh.xyz/dsh-push-latest.apk` 同步 OK；
更新通知 id `41WBsLxtennA`；公开镜像（gitee / github / origin / github main）已同步，补交本节结果行后停在 `50eb68b`。
**没跑模拟器 QA** —— 单人模式下这轮由用户真机自测（同 topic 两台是这次唯一的复现路径，模拟器上反而造不出来）。


## §7.48 二维码里根本没有机器名：手工配凭据的机器扫谁都顶掉第一行（插件 0.7.18 + App v1.34.4 / versionCode 164，2026-11-01）

**用户原话**（升到 1.34.3 之后，附截图：清单里仍只有 `laptop` 一行）：

> 我刚刚更新到最新版，扫VM1的配对码，显示的laptop，点进去还是VM1

### 根因（与 §7.47 不同层：那次是 App 的身份键，这次是插件的载荷）

- VM1 的凭据是**手工配**的，`~/.config/dsh-push/credentials.json` 里只有
  `relayBase,topic,readToken,writeToken,hostToken,regToken,provisionToken,webBase,webName` —— **没有 `host`**
  （`host` 只有走「自助开通」才会写进去）。
- 插件 `payload()` 的 name 取的是 `resolved.host` ⇒ **VM1 的二维码里一个 `name=` 都没有**。
- App 侧 `parsePass()` 没错（缺 name → null），于是 `upsert()` 落进 §7.47 特意留的分支③
  「载荷没带机器名 → 退回老逻辑：同 `base|topic` 第一条」⇒ 把 laptop 那行的 token/web 换成 VM1 的、
  `name` 仍是 laptop ⇒ 「显示 laptop、点进去是 VM1」。
- 教训：§7.47 那个「没带机器名就宁可更新别人也不新增」的保守选择，在**手工配凭据的机器**上必然踩中
  ——我们三台 DSH 里两台是手工配的。修 App 不修插件，等于只修了会带 name 的那一台。

### 改法（两侧都改，谁先升都不坏）

- 插件 `pairName()`（`host-plugin/lib/index.js:2440`）：`host → webName → os.hostname()`，
  配套 `import { homedir, hostname } from 'node:os'`（:45）。
- App `Devices.webOrigin(web)`（`scheme://host:port` 小写、默认端口归一、解析失败给空串）与 `hostOf(web)`；
  分支③ 加**机器指纹**判定：同 `base|topic` 的清单里已有别的机器、且没有一台的 host:port 与这次扫码带来的
  `web` 对得上 ⇒ 判为**另一台**、新增一行；对得上才更新。
- `Dev.label` 退化链：机器名 → 网页主机名 → topic；`MainActivity:557` 的提示语 `who` 同样兜底
  （`cfg.name ?: Devices.hostOf(web)`），否则提示里只能说「这台」。

### 验收（不跑模拟器，直接量真机）

- **载荷字节数**是最硬的判据：VM1 上 0.7.17 生成的码 **183 字节**，升到 0.7.18 并重启后 **210 字节**，
  差的 27 字节正是 `&name=%E6%B5%8B%E8%AF%95VM1`（VM1 的 `webName` = 测试VM1）。
  判据：`grep -a '配对二维码' ~/.dsh/web.log | tail -3`（日志只写长度不写载荷，载荷本身不落盘）。
- 用 VM1 真实凭据离线复现 `pairPayload()`：`name` 字段 = 测试VM1，`web` = http://<tailnet-vm1>:3080。
- 插件 selftest 全过：plugin-selftest 161/161、selftest-pair 59/59、remote-bin 21/21、remote-status 41/41。

### 结果

- 插件 `dsh-push-host@0.7.18` 已发 npm，`npm dist-tag ls` = `latest: 0.7.18`。
  **坑**：直接 `fetch registry.npmjs.org/dsh-push-host` 的 JSON 会滞后显示 0.7.17（CDN 缓存），
  判发布成败要用 `npm dist-tag ls` / `npm view dsh-push-host@0.7.18 version`。
- App **1.34.4 / 164**：`release-fast.ps1` 80s，APK `16923633` 字节；线上 `?v=164` 200、大小与 sha256 一致，
  `blog.cpyh.xyz/dsh-push-latest.apk` 同步 OK；更新通知 id `7rhI2Y32zh0k`。
- VM1 插件已升 0.7.18 并 `dsh-net.sh restart`（新 token 已交给用户）。**没跑模拟器 QA**（单人模式，用户真机自测）。
- 公开镜像（gitee / github / origin / github main）四个远端已同步一致；本轮 head 与导出后的实际远端 head 记在 `tmp/dsh-push-release-STATUS.md`（补登记会再推一次，所以别拿本节文字里的哈希当最终远端）。
- 用户侧动作：App 升到 1.34.4，然后**两台的码各扫一次**（VM1 那台现在带机器名 ⇒ 新增一行；laptop 那台重扫一次把 web 刷新）。


## §7.49 推送整条通道被关掉：插件把「发推送」和「收作答」捆在一个闸上（插件 0.7.19 + App v1.34.5 / versionCode 165，2026-11-01）

### 现象（用户 m00392）

> 升级最新版是能新增设备了，但是我扫码三台设备，最开始是正常的，但是我发现VM1的推送一直收不到，于是我吊销VM1的重新扫。
> 然后还是收不到推送，而且点击laptop进去的是工作VM，点击工作VM进去的还是工作VM，点击VM1进去的VM1

⇒ 1.34.4 的「加一台」已经好了；剩下两件事：VM1 整条推送通道是关的；`#name` 认不出时 App 拿第一台兜底，把别人的 web 盖到第一行。

### 三个断点（前两个是真凶，第三个是排除掉的怀疑）

1. **插件**：`enabled = host && hostToken` 一个闸同时管「发推送」和「收手机作答」。`host` 是
   `deploy/relay-user-add.sh` / 一键开通才会写的身份，**手工配的机器永远没有** ⇒
   `onTurnStopping`、`onRequest`、`start()` 全关。VM1 每次启动打
   `relay disabled (set host + hostToken…)`，中继侧 12 小时里 VM1 一条消息都没发过。
2. **App**：`Devices.resolve()` 在 `#name` 匹配不上时 `return fallbackId`（该 topic 的第一台）
   ⇒ 工作VM 的推送认不出对应行，就把**第一行 laptop 的 web 改成工作VM 的**（`PushService:708`）。
   1.34.3 那句「认得出才写」的守卫形同虚设：fallback 永远非空。
3. ~~旧键名 `writeToken`/`readToken` 不被认~~ **排除**：`credentials.mjs:143 normalizeKeys` 把键统一小写并去掉下划线与连字符，
   `CREDENTIAL_KEYS`（:77-78）里 `ntfyToken: […,'writetoken']`、`phoneToken: […,'readtoken']` ⇒ 旧键名一直是被认的。
   VM1 缺的只有 `host`（实测键：hostToken/provisionToken/readToken/regToken/relayBase/topic/webBase/webName/writeToken，`host=''`）。

### 证据（都是实测）

- 中继侧：拿 VM1 的 readToken `GET /dsh/json?poll=1&since=12h` → 16 条，来源只有 `#name=笔电`、`#name=工作VM`
  与看门狗（无 #name），**没有 VM1**。
- 权限：VM1 的 writeToken `POST https://ntfy.cpyh.xyz/dsh` → **200**（无鉴权对照 403）；再按插件的真实形态
  `POST https://ntfy.cpyh.xyz/` + JSON body 带 `topic` → **200**（消息 id `kHF1C2sMHfB3`）。
  ⇒ 缺的从来不是权限，是那道闸。
- `RelayClient.push()`（`host-plugin/lib/relay.js:39-44`）只用 `relayBase + topic + ntfyToken`，压根不碰 `host` ⇒ 拆闸安全。

### 改法

- 插件 `PushHost` 拆三闸：`pushEnabled`（relayBase+topic+ntfyToken）／`queueEnabled`（host+hostToken）／
  `enabled = pushEnabled && queueEnabled`（问答回路要两侧：发问就得收得到答案）。
  `start()`/`rearm()` 只看 `queueEnabled`（轮询是作答队列的事），日志改成
  `answer queue off (no host/hostToken): 推送照常发，手机作答需一键开通`；
  `onTurnStopping` 只看 `pushEnabled`；`onRequest`/`onPreExecute` 仍用 `enabled`。
- App `Devices.resolve(ctx, hostName, fallbackId, web)`：`#name` 匹配 → 按 `#web` 的 `webOrigin` 反查
  （同机重启只换 token 不换 host:port）→ **只有该 topic 上仅一台**才回退 fallback；多台又认不出返回空串
  （不标注、不改 web）。`PushService` 把 `webLink` 的解析从 :649 提前到 `resolve` 之前。
- selftest 新增 6 条闸断言（手工配=能推不能收／开通=三闸全开／缺 ntfyToken 关／无 host 时 start() 不再说
  relay disabled／有 host 轮询照旧装上）。

### 结果

- 插件 `dsh-push-host@0.7.19` 已发 npm（publish 回执 `+ dsh-push-host@0.7.19`，`dist-tag add … latest` 已跑；
  `dist-tag ls` 因 CDN 滞后仍显示 0.7.18，别据此判失败）。
  selftest **167/167**、pair 59/59、remote-bin 21/21、remote-status 41/41。
- App **1.34.5 / 165**：`release-fast.ps1` 62s，APK `16924241` 字节；`?v=165` 200 且 sha256 一致，blog 同步 OK；
  更新通知 id `FT06WUU3b51k`。
- VM1 插件已升 0.7.19 并重启：日志从 `relay disabled…` 变成 `answer queue off (no host/hostToken): 推送照常发…`，
  二维码仍 210 字节。新 token 链接 `http://<tailnet-vm1>:3080?token=czQ0m7neOwQKUuqfPhOlQIygDWHCx9njgYW6GJxOO5Q`。
- 笔电（承载本会话的实例）插件包已升 0.7.19，**没重启**（下次重启生效；它本来就有 `host=laptop`，不受这个 bug 影响）。工作VM 未动。
- **没跑模拟器 QA**（单人模式，用户真机自测）。

### 用户侧动作

1. App 升到 **1.34.5**；
2. 设备清单里把三行**全部吊销并删除**，再重新扫三台的码——现在三台的码都带机器名，行名才会是「笔电 / 工作VM / 测试VM1」，
   `#name` 才认得出（老行名是空的、web 又已被盖脏，机器指纹反查也救不回来）；
3. VM1 想用手机作答（不只是收通知）就在 VM1 的插件面板点一次「一键开通」：会分配新 topic 与 host，
   之后需要**重扫一次** VM1 的码。不点也不影响它现在能推。

## §7.50 「切到别的对话，几秒后又自己弹回原来那条」（App v1.34.6 / versionCode 166，2026-11-01）

**用户原话**（m131328）：

> 这个bug在很早之前就有了，就是我点进去对话后，再打开悬浮窗，选择插件后，显示会正常显示几秒
> 钟然后自动切回之前的对话了，这是偶现的

### 真因：补切定时器把目标「按值捕获」，且不重读状态
`WebActivity.recheckRestoreTarget()`（v1.33.41 加的兜底）在 `onPageFinished` 时排两拍
（2.5s / 7s）JS：读 `[data-conversation-session]`，不是目标就 `location.hash = 目标` 让
`host-plugin/lib/client.js` 的 `revealFromHash` 再切一次。

问题在闭包：`val want = restoreTarget` 之后**按值捕获**，而落地时 `saveSess()` 会把
`restoreTarget` 清空（闸门解除）。于是即便页面早已正确落地，那两拍仍会执行：
- 用户在这 7 秒内自己切走（点推送卡片 / 开悬浮窗选插件 → DSH 开一条新对话）
- 定时器一拍，看到「当前会话 ≠ want」→ 写回旧 hash → `hashchange` → 切回原来那条

「显示几秒后弹回去」正好是 2.5s/7s 两拍；「偶现」是因为它只在**本次进入走的是恢复路径**
（进程重建 `savedInstanceState != null` 或 `revive=true`）且用户在这 7 秒内切换时才成立。

### 修法（只动 App 侧，插件侧没动）
1. 每次触发先**重读**当前状态，任一不满足就退出：
   `if (restoreTarget != want || restoreCanceled) return`（落地后 `restoreTarget` 已被清空 ⇒ 作废）。
2. `restoreCanceled`：`dispatchTouchEvent` 收到 `ACTION_DOWN` 就置真 —— **用户一碰屏幕，
   兜底就没有资格再接管画面**。
3. 拆成两段 JS：先只读当前会话（`jsOk`）；确认不是目标才写 hash（`jsForce`）。落地即
   `restoreTarget = ""` 收工，不再多打一次。
4. 三处状态重置补 `restoreCanceled = false`（`onCreate` 与 `onNewIntent` 的恢复分支）。

日志：`adb logcat -s dshsess` 里现在能直接看到
`recheck skip want=… now=… canceled=…` / `recheck want=… got=…`。

### 结果
`SUMMARY: 10/10 passed`，`?v=166` 线上 `Content-Length: 16924681`；
四个公共远端镜像到 `930c0fa`；更新通知 id `54ZZqMyTKHTT`。

## §7.51 「作答不推送了」：凭据里没有 host，问句被静默丢掉（插件 0.7.20，2026-11-02）

**用户报障**：「现在作答不推送了吗，配置是开启了作答的」（附三张图：DSH 网页里
`提问 · 等待回答` 卡片正常展开、通知中心只有常驻的「监听中…」、没有任何作答通知）。
随后补充判据：「laptop 的可以，VM1 的不行」。

### 真因：一条「答得出」的判定把「推不推」也卡住了
`PushHost.onRequest()`（`lib/index.js`）原来的第一道闸是 `this.enabled`：

```js
get enabled() { return this.pushEnabled && this.queueEnabled }
get queueEnabled() { return this.config.host.length > 0 && this.config.hostToken.length > 0 }
```

VM1 的 `~/.config/dsh-push/credentials.json` **没有 `host` 字段**，而它的 `hostToken`
与笔电**逐字节相同**（sha256 前缀 `c68a8e80…`，都是 `hk_d69…`）——这份凭据是早先从
笔电整份复制过去的。于是：

- `queueEnabled = false` ⇒ `enabled = false` ⇒ `onRequest` 直接 `return next()`，
  **问句连推送都不发**；
- 而「任务结束」通知在 0.7.19 已改成只看 `pushEnabled`，所以那条照常弹——
  这正是「推送能收、唯独作答不来」的指纹。

中继侧对照（`/var/lib/answer-relay/hosts.json`）证明 VM1 本该有自己的身份：
`vm1 -> hk_661…`、`laptop -> hk_d69…`。用笔电那只 token 去
`GET /answer/pending?host=vm1` 回 **401**，用 `host=laptop` 回 200 —— 一眼看出串号。

### 修法一：把 VM1 的身份改回来（数据修复，立即生效，不用重启）
1. 从 `hosts.json` 取 `vm1` 的 token，写回 VM1 的 `credentials.json`：
   `host = "vm1"`、`hostToken = hk_661…`（先备份 `.bak-hostfix`）。
2. 让插件重读配置：`pairSeq` 是 **volatile** 字段，改它不会触发 re-apply；
   要改**非 volatile** 键（本次加 `pollIntervalMs: 3000`，与原默认值相同、行为不变）。
3. 验收：`~/.dsh/web.log` 出现
   `[dsh-push-host] relay ready host=vm1 topic=dsh poll=3000ms`；
   `GET /answer/pending?host=vm1`（带自己的 token）回 `{"ok":true,"items":[]}`。

### 修法二：插件 0.7.20 —— 让「推通知」不再被「能不能答」绑架
- `onRequest()` 的第一道闸从 `this.enabled` 换成 `this.pushEnabled`：
  **队列不通也要推**，否则用户看到的就是「一条通知都没有」。
- `claimForeground` 那条等待路径仍然要求 `queueEnabled`（手机答不了就别阻塞本轮）。
- `questionBody()` 在没有队列时**不给** `📱 作答:` 链接（点了也没用），只留 `#web`。
- `pollOnce()` 收到 401 时打一条一次性提示：
  `answer queue rejected (401): host/hostToken mismatch - credentials copied from another machine?`
- 回归测试 3 条（`plugin-selftest.mjs`，共 **170/170**）：无队列时仍推通知 / 不带作答链接 / 不向中继登记。

### 教训
**凭据是「整份可复制」的，这就是它最危险的属性。** 把 `credentials.json` 抄到第二台机器
以后，push 侧（topic + writeToken）照常工作，只有作答队列会因为 `host`/`hostToken` 不匹配
而失效——而旧代码把「失效」实现成了「静默丢弃」。判据要建立在**能看到的日志**上：
`relay ready host=…` 这一行在就说明队列开着，不在就只有推送。

## §7.52 一个选择题连推两条 + 缺 hostToken 永久半死（插件 0.7.21，2026-11-02）

### 一、重复推送：两条入口各推一次，callId 却不同
VM1 实测日志（`~/.dsh/web.log`）：

```
question call_cfc6063f31c84cf78e9ce728:ptc:1 ... q=["choice-3"]
question pq-5705db95-845b-4daa-a668-f68dd4b13f89 ... q=["choice-3"]
```

`tools/pre-execute` 的兜底先按工具参数**猜**一个 `pq-<uuid>`（那时还看不到真实
`wait.callId`），随后 `user-questions/request` 瀑布带着真实 `call_…:ptc:1` 又来一次。
`announce()` 里原来只有按 `callId` 的去重表（`this.announced`），两个 id 不同 ⇒ 同一道题
在手机上连推两条。

**修法**：加一道**内容指纹**去重 —— `session|qid|题干|选项`，120s 内视为同一道题。
但**只抑制 `pq-` 开头的兜底 id**：真实 `call_…` 永远照推，因为两道不同的题完全可能
共用题干与选项（自测里就有一例：`call-echo` 与 `call-pending` 用同一份 fixture）。

### 二、半死状态：`host` 有、`hostToken` 空
中继 `/enroll` 的 host 注册是**吞异常**的：

```python
except Exception as e:
    return '', 'host register failed: %s' % e      # enroll 仍返回 200，hostToken 是空串
```

于是新用户可能拿到「有 host、没 hostToken」的凭据：**推送照常，作答永远收不到**，
而且没有任何报错（VM1 这次是复制凭据导致的同类形状）。

**修法**：`PushHost.healHostToken()` —— 启动时若 `host` 非空而 `hostToken` 为空、
且凭据里有 `regToken`，直接 `POST /answer/host {host, topic}` + `X-Reg-Token` 补一只，
写回凭据文件后 `rearm()` 就地装上轮询。**不消耗 `/enroll` 的按 IP 配额**（2/小时、6/天）。

### 三、面板多一行：`作答通道：已开通 / 未开通（原因）`
由插件写 volatile 字段 `answerState`（`noteAnswerState()` → `setVolatileValue`），
`lib/client.js` 在「手机作答模式」下方渲染，`已开通` 前缀显绿色，否则红字带原因。

### 自测
`plugin-selftest.mjs` 175/175（新增 5 条：真实+p q- 只推一条、真实 id 不被内容去重拦、
缺 hostToken 自动补发、补到后轮询装上、面板状态写入）。

## §7.53 「手机上答了，设备网页没反应」：这道题根本没开手机作答（插件 0.7.22，2026-11-02）

**用户原话**（m131736）：「刚刚还是在vm1上测试，提问的推送过来了，我在手机上作答了，但是设备网页上实际没收到我的作答呢」。

### 判据（一条 grep 就能定性）
`~/.dsh/web.log` 里同一道题两行：

```
[dsh-push-host] question call_25658da6f39048c886e5c1a5:ptc:1 agent=… timed=false q=["choice-4"]
[dsh-push-host] cannot apply the phone answer to call_25658da6…: the question has no timed wait,
                so the agent never gave up the foreground and there is nothing left to answer.
```

`timed=false` 的含义：`ask_user_question` 跑在 **legacy** 模式，工具**不会放弃前台**、也不进会话投影，
所以「手机答案」在设备侧没有落点——只有 Web UI 里那个还没被回答的弹窗能接。答案确实到了中继、
插件也确实取到了，只是无处可投，被 `deliver()` 直接 return 掉了。

### 为什么用户会白点一次
0.7.21 及以前，`questionBody()` 只看「作答队列开没开」（`queueEnabled`），不看 `timed`：
于是 legacy 题的推送照样带 `📱 作答:` 链接和 `#opts`，App 照样渲染成三个可点按钮。用户点了、
中继也收到了，然后静默消失——这就是「答了个寂寞」。

### 修法（三层，缺一不可）
1. **插件 0.7.22**：`questionBody(callId, questions, sessionId, timed)`。
   `timed !== true` → 不发作答链接、不发 `#opts`，改一行「（本题未开手机作答，请到 DSH 网页里选）」。
2. **插件 0.7.22**：`deliver()` 命中 legacy 题时，回推一条 `这道题手机上答不了` + 怎么修
   （`known.unreachableNotified` 保证每题只回一次，不刷屏）。
3. **设备侧配置**：把提问工具真的切到 timed。VM1 的
   `~/.dsh/profiles/web/cordis.patch.yml` 里 `- id: tool-ask-user`（在 `preset-standard.plugins` 内）
   原本**没有 config**，等于 legacy。已补：

   ```yaml
         - id: tool-ask-user
           name: '@deepseek-ai/dsh-tool-ask-user'
           config:
             mode: timed
             timeout: 120
   ```

   （备份 `cordis.patch.yml.bak-timed-<epoch>`）。注意文件顶部还有一条 `- insert:` 形态的
   tool-ask-user（也带 mode: timed）——两条并存时，preset 里那条没 config 的会赢，别只改 insert。

### ★ 模式钉在会话创建时
切到 timed **只对新会话生效**；已开的老会话保持 legacy。所以：「启用 → **开一个新对话** → 再问一次」。
这也是用户「配置里已经开了作答」却仍失败的原因——他开的是老会话。

### 运维硬事实（本轮踩到）
- VM1 装插件必须 `npm i dsh-push-host@x --legacy-peer-deps`，否则 ERESOLVE 直接失败。
- npm 发布后有 **30–60 秒** registry 传播延迟：`npm view` 已经看到新版本之前，`npm i` 会
  `notarget No matching version found`。判据是先在目标机上 `npm view <pkg> version` 看到新号再装。
- 重启 VM1 的 web 用原样的 wrapper 形态（否则 `exec: dsh-web: 未找到`）：

  ```
  cd ~ && setsid bash -c 'tail -f /dev/null | exec "$@"' dsh-web node \
    /home/user/.npm/_npx/b5e10b118beccd0f/node_modules/@deepseek-ai/dsh/lib/bin.js \
    --patch /home/user/.dsh/net.patch.yml --profile web --no-open --port 3081 \
    --trusted-host <tailnet-vm1> --trusted-host 172.17.0.1 --trusted-host 192.168.12.129 \
    >> ~/.dsh/web.log 2>&1 < /dev/null &
  ```

  这个 `setsid` 形态会让 `ssh 'bash -s'` 的会话被占住不回（ssh 等不到通道关闭）——**命令要拆开跑**，
  或者用 `ssh -f`，不要在同一条 ssh 里既起守护进程又等它打印结果。

### 自测
`plugin-selftest.mjs` **179/179**（timed 用例补 `timed: true`；legacy 用例新增 4 条：
无作答链接、无 `#opts`、有「本题未开手机作答」、作答尝试会回推 `这道题手机上答不了`）。
`selftest-pair` 59/59、`selftest-remote-bin` 21/21、`selftest-remote-status` 41/0 均未受影响。

## §7.54 「设置里明明开了手机作答」：被 preset-ptc 盖掉了（插件 0.7.23，2026-11-02）

**用户原话**（m131891）：「明明设置是开启了手机作答的，为什么还是说未开启呢，对话我也是新开的」。

### 真因一：开关只改了 preset-standard 与根节点，新会话走的却是 ptc
`node bin.js --dump-config --profile web` 里同一件事出现四次：

| 位置 | 生效配置 |
|---|---|
| `preset-standard.plugins[tool-ask-user]` | `mode: timed` ✅（手机作答开关改的是这里） |
| `preset-ptc.plugins[tool-ask-user]` | **无 config → legacy** ❌ |
| 第三个 preset 的同名条目 | 无 config → legacy ❌ |
| 根 `- id: tool-ask-user` | `mode: timed` ✅ |

而 `agent-preset-registry` 是 `selectedDefault: ptc` ⇒ **新会话全部走 ptc ⇒ 全部 legacy**。
手机作答开关（`ctx.configEditor.entries().find(row => row.options.id === 'tool-ask-user')`）只找得到
**根节点那一条**，所以面板显示「已开启」，运行中的 ptc 会话却是 legacy。

判据（一眼定性）：VM1 的 `~/.dsh/web.log` 里只有 `timed=false`、**从来没有**
`timed corrected to true by the request waterfall`；同样的 grep 在笔电上有那行 ⇒ 笔电的标准会话是真的 timed。

### 修法（VM1 已落地）
patch 是 **config 整体替换**，所以要整段重写 `preset-ptc`：把 `--dump-config` 的 `preset-ptc`
原样抄进 `cordis.patch.yml`，只在该 preset 的 `tool-ask-user` 上补

```yaml
      - id: tool-ask-user
        name: '@deepseek-ai/dsh-tool-ask-user'
        config:
          mode: timed
          timeout: 120
```

（备份 `cordis.patch.yml.bak-ptc-<epoch>`；复核方式：重跑 `--dump-config`，在 preset-ptc 段里 grep 到 `mode: timed`。）

### 真因二：插件把「模型没传 timeout」当成 legacy（0.7.22 的误报）
`onPreExecute` 里旧的判断是 `timed: typeof args.timeout === 'number' && args.timeout !== -1`
——但 timed 工具用的是**自己的 config.timeout**，模型不传参数完全正常。于是每条提问在 pre-execute
阶段都被判成 `timed=false`，推送立刻按 legacy 发出去（「本题未开手机作答」），
等 waterfall 把它纠正成 true 时，**那条推送已经发出去了**。

0.7.23 改成三态：`undefined = 未知（pre-execute）`、`true = timed`、`false = legacy 确认`。

- `questionBody(..., timed)`：`phoneAnswerable = timed !== false`（未知按「能答」处理）。
- `announce` 日志：`timed=unknown(pre-execute)`，只对 `timed === false` 打 legacy 提示。
- `deliver()` 的拦截条件从 `known.timed !== true` 收紧成 `known.timed === false`。

### 自测
`plugin-selftest.mjs` **182/182**：新增「pre-execute 没有 timeout 参数时仍带作答链接、且不声称未开启」
两条断言；legacy 用例仍断言无链接 / 无 `#opts` / 有「本题未开手机作答」/ 会回推「这道题手机上答不了」。

### 尚未做的产品化（留给下一版）
手机作答开关现在仍只改根节点。要让**新用户**开箱可用，开关（或插件启动时）必须：
读取 `agent-preset-registry.selectedDefault` → 找到对应 `preset-<name>` 的 `tool-ask-user` →
若 patch 里已有该 preset 的整段重写就补 config，若没有则明确告警「当前默认预设未被 patch 重写，
手机作答对它无效」。否则「默认 ptc 的新用户」装完就是 legacy。

## §7.55 「新用户装完是不是也会有这些 bug」：逐条审计（插件 0.7.24 / 0.7.25，2026-11-02）

用户问（m132138）：「这次的验证通过了，确认一下新的用户安装不会出现这一系列的bug」。
结论：**今晚踩到的每一条都不会在新装环境复现**，但有一条前置条件必须成立——跑过「一键开通 / 一键出码」，
也就是中继真的发过 `hostToken`。下面是逐条判据。

### 逐条：今晚的 bug → 新用户为什么碰不到

| 今晚的故障 | 根因 | 新装后的状态 |
|---|---|---|
| 手机显示「通行证被拒(403)」 | 插件面板显示「已配置」但其实 token 与 topic 不配对；0.7.8 起改为启动时**真打一次** relay 校验 | 不变（真校验） |
| 远程访问一直「隧道建立中…」 | 隧道失败从不回写设置行（0.7.11）+ 上游端口只看状态码（0.7.17 改**内容指纹**） | 不变 |
| 作答不推送 | VM1 的 credentials 缺 `host`，`hostToken` 还是从笔电拷来的（0.7.20） | 新装由 enroll 现发 |
| 同一道题推两遍 | `tools/pre-execute` 与 `user-questions/request` 两个入口各推一次（0.7.21 按内容去重） | 不变 |
| 手机答了、网页收不到 | 默认走「事后投递」，而会话投影从不携带这道题（两边日志 `state=undefined`，笔电 `answered (continued)` = 0 次）；0.7.24 改默认**持有前台** | ✅ 默认即为持有前台 |
| 设置里明明开了却报「未开启」 | 手机作答开关只改根节点，而默认预设 `ptc` 里的同名条目是 legacy（§7.54） | ✅ 0.7.25 起「持有前台」使 legacy 也能答 |
| 新用户 legacy 预设收不到作答按钮 | `questionBody` 只按 `timed` 决定是否发 `📱 作答` 与 `#opts` | ✅ 0.7.25 起 `phoneAnswerable = timed !== false \|\| holdsForeground()` |

### 两条 id 别名（0.7.25）
同一个提问有两个 id：`tools/pre-execute` 自造的 `pq-<uuid>` 与 waterfall 的 `call_...:ptc:1`。
`this.aliases` 双向指向、`hold()` 把同一个 waiter 挂到两个 key 上，所以答案无论按哪个 id 回来都能落到 waiter。

### 唯一的真实前置：`host` + `hostToken`
`resolveConfig({})` 在全新环境给出的默认是

```
claimForeground=true  pushQuestions=true  notifyTurns=true  echoAnswers=true
pollIntervalMs=3000   relayBase=https://ntfy.cpyh.xyz  topic=dsh
host=""               hostToken=""
```

`host` / `hostToken` 为空时：推送照常（`pushEnabled` 只看 relay/topic/token），但**手机作答关着**，
面板写「未开通：推送可用，手机作答需要先一键开通」，不再静默。
只要走「一键开通 / 一键出码」，enroll 一次性返回 `topic + readToken/writeToken + hostToken`，两个都齐。
另：0.7.21 起有 `host` 但 `hostToken` 为空时会用 `regToken` **自动补发一次**（VM1 今晚就是靠它自愈的）。

### 证据
- 在 VM1 上从 npm 装 0.7.25 后，把打包产物自带的 `plugin-selftest.mjs` 拷进 `node_modules/dsh-push-host/` 直接跑：
  **187/187**（证明发布出来的 tarball 本身行为正确，不只是工作副本）。
- `selftest-pair` 59/59、`selftest-remote-bin` 21/21、`selftest-remote-status` 41/41。
- VM1 重启日志出现 `claimForeground=on`。

## §7.56 设备网页链接自动续期（`#syslink` / `#sysmove`）+ 两个更深的 topic bug（2026-11-02）

用户需求（m132643）：「可以把2做进去，完成后实际跑一下来验收」——修法 2 指「App 向插件要当前链接」。
最终没有做请求/响应，而是让插件在**上线时主动广播**：少一个新接口、少一套鉴权面，且能覆盖「宿主重启后
链接全废」这个最常见场景。

### 一、协议（两条静默控制消息，App 不入消息列表）

```
#syslink                    ← 插件 relay ready 后广播当前网页入口
#web  http://host:3080/?token=…
#name 笔电                    ← 可选
```

```
#sysmove                    ← 换 topic 之前发到**旧 topic**，把手机带过去
#topic dsh-u-86a9ab30
#token tk_…                 ← 新 topic 的只读令牌
#web   http://…/?token=…     ← 可选
#name 工作VM                  ← 可选
```

App 侧（`android-app/app/src/main/java/xyz/cpyh/dshpush/PushService.kt`）：
- `#syslink`：解析 `#web` 后 `Devices.setWeb(this, attrId, webLink)` 就 `return`，不建消息条目、不响铃。
- `#sysmove`：`Devices.updatePass(...)` 换 topic+令牌，同时更新 web，然后按新 topic 重连。

### 二、两个比 `#syslink` 本身更严重的 topic bug（都已修）

| 版本 | 真因 | 判据 |
|---|---|---|
| 0.7.29 | `resolvePluginConfig` 的 `explicit` 只丢 `''/undefined/null`，而 `topic` 的 schema 默认值是**非空**的 `'dsh'` ⇒ 默认值被当成「用户显式写的」，把凭据文件里自助开通拿到的 topic 顶掉 | VM1 凭据 `topic=u-4a2b2af2`，运行日志 `topic=dsh` |
| 0.7.34 | 上一条只修好了 `resolved.topic`；预检走 `cred('topic')` → `readAny()` → **先读当前 fiber 的 live config**，那里 `topic` 永远是 `'dsh'` ⇒ 依旧 403 | VM1 日志连刷 `凭据预检被拒：HTTP 403（topic dsh，将重新开通）`，最后一次真的重开，topic 变成 `dsh-u-4a2b2af2`，手机那行当场失效 |

0.7.34 的修法：`cred()` 一律以 `resolved`（defaults → 凭据文件 → 显式配置）为准，只有它为空才回落到 live config。

### 三、广播「上一轮 token」（0.7.30 → 0.7.33）

插件 fiber 往往先于 web 监听器就绪，此刻读 `web.log` 拿到的是**上一次启动**的 token，手机存下来一刷就 401。

- 0.7.30 用 `statSync(mtime) >= 进程启动时间` 判新鲜 —— **无效**：任何一行日志都会推进 mtime。
- 0.7.32 改成按值判：先等 8 秒让这行坐实，发完再盯 120 秒，值一变就补发（最多两条）。
- 0.7.33 修掉循环里的 `break`：值没变就跳出等于永远只发上一轮，必须继续盯到 deadline。

代价是刚启动时可能收到两条 `#syslink`，App 都咽掉。

### 四、0.7.34 的另一半：自动重开通也要发 `#sysmove`

换 topic 的两条路径里，只有 `PassProvisioner`（面板「一键开通」）发 `#sysmove`；预检 403 触发的
`autoEnroll()` 不发 ⇒ 用户看到的就是「那台设备突然收不到了」。现在两条路径都发。

### 五、验收证据（真机，2026-11-02 17:00–17:25）

- VM1：`relay ready host=u-4a2b2af2 topic=u-4a2b2af2`，App 里该设备 web 令牌 = 当轮真值 `_OEgc0Z0…`。
- 工作 VM：手工补一条 `#sysmove`（旧 token `tk_wcpjji1…` 发到 `dsh-work`），App 那行当场变成
  `topic=dsh-u-86a9ab30`、web 令牌 `wXa33jIq…`，全程没有重新扫码。
- App 侧 1.34.8 / versionCode 168 已发布（`?v=168`，`Content-Length: 16925285`，10/10 passed）。
- 插件 0.7.34 已发布并装到 VM1 / 工作 VM。

### 六、踩到的构建坑
`./gradlew assembleDebug` 出来的 APK 字节数与上一版**完全一样**（16924681），一度以为没编译进去。
真相：APK 有三个 dex（`classes.dex` / `classes2.dex` / `classes3.dex`），我们的代码在 **`classes3.dex`**；
只 grep `classes.dex` 必然为 0。判新旧要看 dex 内容，不能看体积。

## §7.57 通行证按机器隔离 + 吊销 404 + 机器名称可填（插件 0.7.36 / App 1.34.9，2026-11-02）

用户三条（m133468 / m133578）：
1. 「手动改通行证的名称，扫码配对后手机 app 上显示的设备名称不是我通行证 topic 的名称」；
2. 「在插件里面吊销一些通行证失败」；
3. 「三个设备里面刷新通行证列表显示的条目都是一样的……应该每台设备只能显示和吊销自己申请过的通行证」。

### 一、吊销为什么失败：名字是猜的，不是查的
- 旧 `revoke(name)` 直接 `ntfy user del '<name>-phone'` / `'<name>-pub'`。
- 但历史用户叫 `dshphone` / `dshpub`（**没有连字符**），`dshphone-phone` 根本不存在 ⇒
  `deleted` 为空 ⇒ `404 nothing to revoke`。工作 VM 日志原话：
  `通行证吊销失败：发号服务返回 404：nothing to revoke`（连续三次）。
- 修法：先 `_agg(known)` 按真实用户名聚合，`revoke` 删的是**列出来的那些真实用户名**，
  不再拼字符串。`qa-scope2` 实测返回 `{"revoked":["qa-scope2-phone","qa-scope2-pub"]}`。

### 二、为什么三台看到同一份清单：服务端根本没有作用域
- `/list` 与 `/revoke` 只校验共享的 `provisionToken`（所有机器一个），于是谁都能看全量、吊销全量。
- 修法（`/usr/local/bin/dsh-provd.py`，备份 `dsh-provd.py.bak-20261102`）：
  - `GET /list?topic=<本机 topic>` → `listing(scope_topic)`，只返回**授权里含该 topic** 的通行证；
  - `POST /revoke {name, topic}` → 命中别人的通行证直接 `403 not your pass`；
  - 插件侧 `PassProvisioner.list()` / revoke 带上 `String(this.resolved.topic || '')`
    （`PassProvisioner` 没有 `cred()`，踩过一次 `this.cred is not a function`）。
- 实测（VM1 自己的 provisionToken）：
  `"/list?topic=dsh-u-4a2b2af2"` → `['dsh-u-4a2b2af2']`（一条）；
  `POST /revoke {name:'work-vm'}` → `{"error":"not your pass"}`。

### 三、机器名称：改成用户可填的 `webName`，并支持热改名
- `pairName()` 优先级**反转**：`webName`（面板手填）→ `host`（发号服务给的通行证名）→ 主机名。
  此前优先 `host`，于是手机显示 `dsh-u-4a2b2af2` 这种没人认识的名字。
- 插件面板「扫码配对」上方新增输入框 + 「保存名称」（写 `webName`）。改完 fiber 重载 →
  二维码重出、`announceWebLink()` 重发 `#syslink` + `#name`。
- App 1.34.9：`#syslink` 分支除 `Devices.setWeb` 外再调 `Devices.rename(id, #name)`
  ⇒ 已配对的手机不重扫码就改名。
- 实测：VM1 配置写 `webName: 测试VM1` → 日志 `web link announced: 测试VM1 -> ... (status=200)`
  → 手机 prefs 里那一行 `name` 变 `测试VM1`，`web` token 同时换成当轮真值。

### 四、自测
`plugin-selftest` **197/197**（新增两条：list 带 topic、revoke body 带 topic；`provFetch` 桩改成
先剥掉 query 再匹配，否则 `url.endsWith('/list')` 永不命中）。

### 五、版本
插件 **0.7.36**（已 npm publish，VM1 / 工作 VM 均已装并重启验过），App **1.34.9 / 169**。

## §7.58 机器名称改了不生效：两层 bug + 一个重复设备（插件 0.7.38 / App 1.34.10，2026-11-02）

> 编号说明：2026-11-03 复核发现本节与上一节（0.7.36 / 1.34.9）**重号**，两节都写成 §7.57。
> 本节改为 §7.58，原 §7.58（App 1.34.11 / 171）顺延为 §7.59；提交 `f7afa8d` 的 message 里那句「文档 §7.58」
> 指的是后一节。外部引用只有 `verify/LOCAL-MODEL-BRIEF.md` §1 一处，已同步改成 §7.59。

用户（m133873）「我点保存没有任何保存成功的提示呢，重新扫码后显示的还是测试VM1」，
0.7.37 让提示出现了且回「已保存」，但重扫仍是旧名字（m133927）。这里记两个互相独立的真因。

### 一、浏览器写 `webName` 写不进去（0.7.36/0.7.37 的根本原因）
判据（VM1 实测）：点保存后 `cordis.patch.yml` 的 mtime 变了、`pairSeq` 也换了新值，
**唯独 `webName` 还是旧值**。也就是说 `scope.mutate([{op:'set',path:['webName'],…}])`
看起来成功，实际没落到这个键上；而同一个调用写 `pairSeq` 是有效的。

修法（0.7.38）：**别让浏览器写配置字段**。
- 面板只写两个 volatile：`nameText`（名字原文）+ `nameSeq`（请求号），另加一个新 `pairSeq` 触发重出码；
- 插件在 `refresh()` 里调 `persistName()`，用 `ctx.configEditor.edit(entry, cur => ({...cur, webName}))`
  自己写（这条路 `tool-ask-user` 的 timed 升级一直在用）；条目按 `options.id === 'push-host' ||
  options.name === 'dsh-push-host'` 找；
- `pairName()` 优先读 `nameText` ⇒ 即使落盘失败，本次会话的二维码也已经是新名字，失败只打日志。
验证：VM1 写入 `nameText: VM1B` + 重启 → 配置文件出现 `webName: VM1B`，日志
`机器名称已写入配置：VM1B`，广播 `web link announced: VM1B -> …`。

### 二、改名后重扫会长出一个「重复设备」（App ≤1.34.9）
`Devices.idOf(base, topic, name)` 把机器名算进了 id，所以「测试VM1 → VM1B」再扫码时：
按 id 找不到、按名字也找不到 ⇒ **新增一行**，手机上同时挂着 `测试VM1` 和 `VM1B`。
用户看到的「还是测试VM1」有一半是这条造成的（旧行还在，新行只是排在后面）。

修法（1.34.10）：`upsert()` 在 id/名字都落空之后，再加一档**按网页地址的 host:port 认机器**
（名字能改、token 每次重启都换，host:port 不变）；载荷没带 web 时，只有「同 base|topic 恰好
一台」才允许改名。命中后还会顺手删掉同 origin 的重复行。

模拟器验收（`emulator-5556`，v1.34.10）：
- 只有一行 `VM1B` 时扫 `name=VM1C` 的码 → 原地改名成 `VM1C`，仍然**一行**，`状态：已连接`；
- 扫 `name=VM1B` 且此前没有该行时 → 正常新增，不误伤别的设备。

### 三、复验用的最小手法（不点面板也能验）
1. 直接往 `~/.dsh/profiles/web/cordis.patch.yml` 写 `nameSeq` + `nameText` + 新 `pairSeq`；
2. 重启宿主 → 看配置文件里 `webName` 是否变成 `nameText`、日志有没有 `机器名称已写入配置`；
3. 手机侧用 `node C:/Temp/mkqr.js '<payload>' out.png` 造一张码，`adb push` 到
   `/sdcard/Pictures/` 再 `am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE`，
   App 里「扫码配对 → 从相册选一张」即可复现整条链路。

## §7.59 去掉重复的「DSH 入口」+ 网页顶栏跟随二维码里的机器名（App 1.34.11 / 171，2026-11-03）

用户 m134171：「这次是正常的了，但是 dsh入口这个就可以取消了吧，功能重复了，还有既然网页后上面的标签，
设备名称应该跟随创建二维码时设置的设备名称吧」。

### 一、两条改动
1. **删掉头部那颗「DSH 入口」胶囊**（`MainActivity.kt` 的 `pill(...).apply { text = getString(R.string.hosts_btn) }`）。
   入口改成**点状态卡**（`statusBar.isClickable = true; setOnClickListener { showHosts() }`）；
   另一条更直接的路径本来就有：头像 → 设备清单 → 点某台的名字（`col.setOnClickListener` 里 `openWebUrl(d.web)`）。
2. **网页顶栏的名字以「设备清单」为准**。新增 `Devices.nameForWeb(ctx, web)`：按 `webOrigin(web)` 找未吊销的那台，
   返回它的 `name`；`WebActivity.applyInstanceLabel()` 改成 `Devices.nameForWeb(...).ifEmpty { DshHosts… }`。

> 为什么要改：手机里其实有**两份**机器清单。`Devices` 是配对/重扫时写进去的（二维码 `#name` 就是它，改名即更新）；
> `DshHosts` 是推送 `#name` 喂出来的（只在插件主动推时才更新）。网页顶栏原先只看后者，所以用户把名字改成 VM1 之后，
> 设备清单已经是 VM1 而网页顶栏还停在旧名——两份清单各说各的。

### 二、模拟器实测（`emulator-5556`，AVD `dsh-pixel`）
- 装 1.34.11 后首屏只剩「设置」一颗胶囊；`uiautomator dump` 里已经没有 `hosts_btn` 那颗按钮的 bounds。
- 点状态卡（状态卡文字 bounds `[83,402][883,598]`，点 `(400,480)`）→ 弹出标题为「进入哪台 DSH」的对话框。
- 走相册配对一台 `name=VM1` 的设备（`dshpush://v1?…&topic=u-9df1c727&web=http://<tailnet-vm1>:3080/?token=…&name=VM1`）：
  - `adb logcat -s ScanPair:*` 打 `album: 回来 result=-1 …` / `album: 解出=205` / `hit: 载荷长度=205 前缀=dshpush://v1?base=https%25`；
  - 状态卡变成「已连接 2 台 / 设备：2 台在线」；设备清单里两行：`VM1C`（旧）与 `VM1`（新，带「点这里进它的网页」）。
- 点 `VM1` 那一行 → 网页顶栏 `uiautomator dump` 读到 **`DSH 网页 · VM1`**（不是 `VM1C`，也不是 host:port）⇒ 需求达成。

### 三、判据与坑
- 改版 APK 体积与上一版几乎一样（16926629 vs 16926481），**判新旧要看 dex 内容**：
  `unzip -p app-debug.apk classes3.dex | grep -ac nameForWeb` = 2（我们 App 的 Kotlin 代码全部落在 `classes3.dex`）。
- 相册配对流程里必须先 `rm -f /sdcard/Pictures/*.png` 再 `adb push`，并广播
  `am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Pictures/q.png`，否则图库看不到新图。
- `adb` 带 `/sdcard/...` 的路径在 Git-Bash 里会被改写，必须 `export MSYS_NO_PATHCONV=1`；
  但本机 `C:/Temp/...` 又会因此不被转换，两者要在不同命令里分开设。

### 四、版本与发布（2026-11-03 复核）

- 插件 **0.7.38**：npm `dsh-push-host` 的 `dist-tags.latest` 实测 = **0.7.38**（`curl https://registry.npmjs.org/dsh-push-host`）。
- App **1.34.11 / versionCode 171**：线上 `https://ntfy.cpyh.xyz/dl/dsh-push.apk?v=171` 实测 `200 OK`、
  `Content-Length: 16926629`；提交 `f7afa8d`。
- 插件自测基线现为 **197/197**（另 `selftest-pair` 59/59、`selftest-remote-bin` 21/21、
  `selftest-remote-status` 41/41）——2026-11-03 用 DSH 自带 node 复跑四项全绿。

---

## §7.60 内置浏览器适配 DSH 0.2.2 侧栏改版（App 1.34.12 / 172，2026-11-09）

### 一、现象与判据

用户真机两条投诉：① 收起侧边栏后「工作区」那一行（标题 + 搜索/视图选项/加工作区三个图标）仍浮在正文上；
② 左侧插件栏出现重复图标。裸 Edge（无 App 注入）在 390x844 与 360x698(dpr4,mobile) 下看同一台 DSH 0.2.2
**完全正常**（8 个导航标签各 n=1、每行 1 个 svg；侧栏收起时 `mP3x-q_sidebarCol` x=-280 + `visibility:hidden`）
⇒ 先排除「DSH 网页自己坏了」，再进 App WebView 现场取证。

App WebView 现场（`adb root` → `am start -n xyz.cpyh.dshpush/.WebActivity --es url http://10.0.2.2:3081/?token=…`
→ `/proc/net/unix` 找 `webview_devtools_remote_<pid>` → `adb forward`）实测：
`mP3x-q_frame` 的 grid-template-columns 是 `0px 360px 0px`（我们注入的规则），列 `x=0`、`visibility:hidden`，
但列内 `GAkraW_sectionLabel GAkraW_wide`、`GAkraW_iconButton GAkraW_wide`、`GAkraW_iconButton`、`_root_1p5el_1`
的 computed visibility 是 **visible** ⇒ 这一行浮在正文上。**结论：两处异常都是 App 侧要改。**

### 二、根因

1. **浮空工作区**：`bw-narrow-fix` 里 `[class*='_sidebarCol']{…transform:none!important…}`。
   `git log -S` 追到 `e67e56b`「app: fix the narrow sidebar panel being clipped by a backdrop-filter ancestor (v1.32.4)」——
   同一条规则里 `backdrop-filter:none!important` + `filter:none!important` 才是真修法，`transform:none` 对该 bug 冗余，
   而 0.2.2 恰好要用 `translateX(-280)` 收起侧栏 ⇒ 被我们杀掉。
2. **重复图标**：0.2.2 的导航行 DOM 是
   `<button class="wtg9ga_panelRow"><span class="wtg9ga_panelGlyph"><div data-slot="sidebar.panellist"><svg …></div></span><span class="wtg9ga_panelTitle wtg9ga_wide">…</span></button>`，
   svg 距 button 隔了两层 ⇒ 核心与插件那两条 `> svg` 直接子选择器双双失配，`::before`（16x16 mask）照常画。
   第二个图标是**伪元素**，只数真实子元素会漏（`row::before` 实测 content=\"\"、w=16px、h=16px）。
   「插件市场」那行是 **DSH 0.2.2 核心自己**画的（按钮带 `data-dsh-market-nav-icon=""`），「专家」那行才是插件画的。
3. 顺带查出两处注入 JS 在 0.2.2 已静默空转：`bwFabOpen()` 只量面板盒宽（0.2.2 收起态盒宽仍是 280）⇒ 恒判展开；
   观察器锚点 `_2H3hWW_root` 与「按外壳哈希推前缀」两条路都落空 ⇒ 观察器从不挂载。
4. 普查（0.2.2 类名令牌计数）：`_collapsed`=0、`mAtvLq_`/`hIlkoa_`/`_9lTDKa_`/`_2H3hWW_`/`EBLgjq_`/`WgQWqa_` 全 =0，
   `wtg9ga_`=40、`GAkraW_`=19 ⇒ **六条按老哈希类名认元素的规则（含 ≥40px 触控靶心）在 0.2.2 全部空转**。
   本轮**故意不动**它们：老版 DSH 用户仍需要，且空转无害；是否重写几何化靶心另议。

### 三、修法（`WebActivity.kt` 注入段四处，提交 `972c41a`）

- `:439` 删 `transform:none!important;`（保留 `-webkit-backdrop-filter:none!important;filter:none!important;`）。
- `:470` 后追加 `[data-dsh-market-nav-icon] svg,[data-aag-nav-icon] svg{display:none!important}`（后代选择器，新旧 DOM 都命中）。
- `:919` `bwFabOpen()` 改 `if(!s)return false;var r=s.getBoundingClientRect();return r.width>0&&r.right>1;`。
- `:938` 观察器目标加兜底 `if(!psb)psb=document.querySelector("[class*='_sidebarCol'] [class*='_root']");`。
- 语法闸：`node verify\extract-injected-js.mjs` + `node --check` ⇒ 两段内联注入 JS 全 SYNTAX_OK。

### 四、验收与遗留

- 修前基线（1.34.11 原包）：列 `x=0 tf=none vis=hidden`、屏内浮空元素 **9 个**、鲸鱼钮 `left=6px`。
- 修后（装 172 的同一台模拟器）：列 `x=-280 tf=matrix(1,0,0,1,-280,0)`、**浮空 0 个**、钮 `left` 为负；
  展开态列 `x=0 vis=visible`、遮罩 `opacity=1`、面板 fixed 280、5 条导航行各 1 个图标。
  现场确认注入样式 `bw-narrow-fix` 由 2307 B 变 **2360 B**（−25 删 transform、+78 加图标规则）。
- 双图标只在裸 Edge 360 宽验到（模拟器那个 DSH 会话只有 5 条导航行，`data-dsh-market-nav-icon`/`data-aag-nav-icon`
  元素数均 0，WS 已连、reload 后仍如此，原因未查）；桌面 1280 宽确认不受影响。
- 上游已备好两份 issue 草稿（本机 `C:/Temp/dsh022/upstream-dsh.md`、`upstream-agency-agents.md`）：
  建议核心与插件都把 `> svg` 改成后代选择器；核心另建议收起态让子元素继承 `visibility:hidden`。
- 发布：`release.ps1 -Version 1.34.12 -VersionCode 172` → -Deploy **10/10**（geom-matrix 那次 `verdict=ENV states=0`，
  原因见下面「五」）、线上 `?v=172` 200 + 16926693 B、update-notify `nfotPxE0MO6C`；四处镜像：发版时 `6d431df`、
  文档对齐后 `4756297`（gitee pub-dsh-push master、github thiscp/dsh-push master+main 四处独立 ls-remote 复核 SAME）。
  博客 `blog.cpyh.xyz/dsh-push-latest.apk` 由 aliyun 上的 `/usr/local/bin/blog-dl-sync.py`（`/etc/cron.d/blog-dl-sync`
  每小时 :17）同步，本轮手动跑过一次：`apk=UPDATED e02a6a83 -> ba917a6e (16926693 bytes)`。

### 五、发布闸门补记：geom-matrix 在 0.2.2 上连踩三个坑（2026-11-09 补测）

1. **闸门会静默空转**：脚本默认 `--hosts 笔电,测试VM1`，而模拟器 prefs 里的宿主是 **笔电/工作VM** ⇒
   抛「宿主 测试VM1 不在 prefs 里」→ `verdict=ENV states=0`，而流水线**不因 ENV 拦发布**，于是第 10 项形同虚设。
   跑法：显式 `--hosts 笔电,工作VM`（宿主名以 prefs 为准，改名后必须同步）。
2. **prefs 里的宿主 URL 带 token，DSH 一重启就作废**：冷跑打开的是
   `dsh web authentication required; reopen the URL printed by dsh web.` 这一页，于是「聊天列 0」四态全 FAIL。
   判据：`curl -s -o NUL -w "%{http_code}" "http://<tailnet-laptop>:3080/?token=<prefs 里那个>"` 回 **401** 即过期
   （现 token 走 `~\.dsh\web.log` 里 `^dsh web:` 那行；`[dsh-push-host] web link announced` 行里是掩码 `***`）。
   绕法：把拉下来的 prefs 副本里的 token 换成现 token，用 `--prefs C:/Temp/geom-prefs-fresh.xml` 跑，不动真机 prefs。
3. **旧收起态断言在 0.2.2 恒 FAIL**：0.2.2 收起侧栏不再把网格轨道压成 0px，而是整列
   `translateX(-280)` + `visibility:hidden`（正是 App 1.34.12 删掉 `transform:none!important` 才恢复的机制），
   所以 `colW<8` 会把**正常收起**判成「收起态侧栏列未隐藏 colW=280」。已改：PROBE 补 `colRect`/`colVis`，
   collapsed 判据改成三选一——轨道 <8px / 计算样式 `visibility:hidden` / 整列移出屏幕左缘；
   三条都不成立才算没隐藏，而那正是「浮空工作区」的形态 ⇒ 新断言比旧的更能抓这个回归。
4. 补测结果：冷跑 `node verify\geom-matrix.mjs --json --hosts 笔电 --prefs C:/Temp/geom-prefs-fresh.xml`
   → **PASS states=2 fails=0**（exit 0，收起态 + 展开态各一张截图）。

## §7.61 网页窗口热复用：再进同一台 DSH 不再整页重载（App 1.34.13 / 173，2026-11-19）

用户原话（m01157）：「我在使用中又发现我们app的一个问题，就是如果我通过点击推送的进入dsh 网页，那么相当于开的一个新的web实例会重新加载，这样很浪费时间，能不能把已有的缓存起来呢，只有进入之前没进去过的，或者自己手动刷新才重新加载，以此来保证流畅性」；
两分钟后的更正（m01207）：「更正一下，不止从推送里面进去时，从任何地方进去对应设备的dsh web都应该使用这套逻辑」⇒ 判定只能做在 **WebActivity 收 URL 的那一层**（所有入口都汇到这里），不能挑推送那条路。

### 一、根因：根本不是「新实例」，是两处老代码

1. **入口本来就复用实例**：`AndroidManifest.xml:57-61` 的 WebActivity 早就是 `launchMode="singleTask"` + `configChanges`；推送（`PushService.kt:411-420 webAction`，带 `SINGLE_TOP`）、实例选择器（`MainActivity.kt:379` → `:612-620 openWebUrl`）、设备卡（`MainActivity.kt:1196`）三条路全都落到同一个实例 ⇒ 用户看到的「新开的 web 实例」是**错觉**。
2. **真凶一 · onNewIntent 无条件重载**：原 `WebActivity.kt:2234-2243` 只要 intent 带 `url` extra 就 `web?.loadUrl(u)`。那台 DSH 明明还在跑、登录态还在，也把整套 SPA 从头起一遍——白屏几秒、当前对话与没提交的输入一起丢。
3. **真凶二 · 关窗即销毁**：`:2274-2290 onDestroy` 直接 `removeView` + `w.destroy()`，而顶栏「关闭」（`:230`）就是 `finish()` ⇒ 上次开过的页面一点关闭就没了，下次必然冷加载。**没有任何跨窗缓存。**

### 二、判「是不是同一台」不能看 lastUrl / web.url（本轮最贵的一个坑）

入口 `?token=` 会被 **303 重定向到凭 Cookie 的地址**，`onPageStarted`（`:320-328`）随即把 `lastUrl` 覆盖成**不带 token** 的地址，`web.getUrl()` 同理（所以 `currentUrl()` 一直是「靠 Cookie 仍然有效」才敢拿它重载的）。
⇒ 用这两个值判 token 轮换**永远判不出来**：DSH 每次重启换 token，热复用就会白挂一个 401 页面。
⇒ 新增 `loadedUrl` / `loadedToken`（`:47-53`），**只在自家 `loadFresh()` 里写**，token 从当初那个入口 URL 上取，永不参与重定向污染。

### 三、改了什么（`WebActivity.kt` 单文件 134 增 13 删，`64e30e8`）

| 位置 | 改动 |
|---|---|
| 四处加载点（错误层重试 `:1965`、`scheduleRetry`、`watchNetwork` onAvailable、`onCreate` 首发 `:2010`） | 全改走 `loadFresh(url)`：先记 `loadedUrl`/`loadedToken` 再 `loadUrl`，保证判据不漏记 |
| 新增 `warmTarget(url)` | 热路条件：web 活着 && `web.url` 是 http && `loadedUrl` 非空 && `!loadErrored` && 错误层没盖着 && `DshHosts.hostOf(当前)==hostOf(来链)` && (token 相等 **||** 来链不带 token **||** `loadedToken` 为空)。后两条是**故意通配**：设备卡的 `d.web` 常是裸链（`Devices.kt:40`），无 token 入口靠 Cookie 鉴权，不能因 token 为空就退回重载 |
| 新增 `warmJump(url)` | 不 `loadUrl`，只 `evaluateJavascript(hashJs(sess))` 改 `location.hash` —— DSH 网页的 `revealFromHash` 挂着 `hashchange` 监听（这条被 `recheckRestoreTarget` `:2026-2057` 里现成的 `jsForce` 兜底证实），改片段就能切对话；随后照旧跑 `recheckRestoreTarget()`（2.5s/7s 读 `[data-conversation-session]`，不符补切） |
| `onNewIntent` | 改成二选一：热路 `reuse`（`Log.d("dshwarm","reuse host=… (skip reload)")`）/ 冷路 `reload`（`tokenChanged=` 打上，行为与旧代码逐字一致）。**revive 语义只在冷路保留** |
| 顶栏 | 新增「刷新」pill（`manualRefresh()`：作废保温、`loadFresh` 重载）——就是用户要的「自己手动刷新才重新加载」；「关闭」从 `finish()` 改 `leaveWarm()` |
| `leaveWarm()` | `startActivity(MainActivity, FLAG_ACTIVITY_REORDER_TO_FRONT\|SINGLE_TOP)`，网页窗口**留在任务栈下一层保温**（`onPause` 只停渲染，`onResume` 恢复）；catch 退 `finish()` |

**用户可见的语义变化**：点顶栏「关闭」不再销毁网页窗口（要彻底关掉得去最近任务划卡片）。这是刻意的——「缓存起来」的物理载体就是那个没被 destroy 的窗口。

### 四、注入 JS 语法闸的两个坑（`verify/extract-injected-js.mjs`）

闸按「哪一行出现 `evaluateJavascript(`」定段起点，再向后找**第一行含 `, null)`** 的行当段尾，中间以双引号开头的行全当 JS 字面量收进去。
⇒ 把 JS 内联在调用行里（`web?.evaluateJavascript("location.hash=...", null)`）会让段尾飘到远处 `onResume` 那次调用，把中间的 Kotlin 杂行收成碎串，报 `SYNTAX_FAIL: Unexpected token '}'`（rc=1）。
⇒ 正解：**JS 由助手函数产出、调用行里不写字符串字面量**（照 `bannerJs` 的形状写 `hashJs`）。修完 `node verify/extract-injected-js.mjs --all` = 共 2 段 / 语法错 0 / rc=0。（既有 `漏 L1806: "var dshDiagOn=" …` 是历史噪音，不影响 rc。）

### 五、发版与分发

- **`release-fast.ps1` 必须在有正常环境变量的 shell 里跑**：在 `run_code` 里 spawn 会因 `process.env` 为空，脚本内 `cmd /c "scp …"` 报 `cmd : 无法将 cmd 项识别为 cmdlet`（`release-fast.ps1:86` / `:104`），rc=3 `SUMMARY: ABORTED`、`FATAL: gradle produced no apk size line`；副作用是版本号已被幂等步骤改掉，且在仓库根留下一个字面量目录 `%SystemDrive%/ProgramData/Microsoft/Windows/Caches/`（Windows 字体缓存 db，已删）。
- 走 `ops_bash` 重跑：110s 完成，**APK 16927917 B**（1.34.12 = 16926693 B）；`blog.cpyh.xyz/dsh-push-latest.apk` 与 `ntfy.cpyh.xyz/dl/dsh-push.apk?v=173` 均 200 / 16927917 B / **SHA256 比对通过**；通知 id `rSX8LcLtu0fT`。
- 提交链：`64e30e8`（代码）→ `cfa6753`（版本号 1.34.13 / 173）；私有 gitee `origin` `054ae2d..cfa6753`；公开镜像四处同 commit `7faa918`。

### 六、验收状态与已知风险

本轮按 USER.md 的两轮制**没有开模拟器**，交用户真机回归的判据：

1. 同一台 DSH，从推送 / 设备卡 / 实例选择器反复进 → **秒开、不白屏、落回上次那个对话**（`adb logcat | grep dshwarm` 应见 `reuse`）；
2. DSH 重启换了 token 后用旧推送进来 → 应 `reload`（不再挂 401）；
3. 顶栏「刷新」→ 必重载；
4. 点「关闭」再点设备卡 → 应 `reuse`；
5. **未实测的风险**：保温页面的 WebSocket 在后台可能被 Chromium 冻结后断开，页面显示「重连中」——点一次「刷新」即恢复；跨宿主 LRU 池（同时保温两台）本轮也没做，一次只保温当前这一台。


## §7.62 热复用补刀：token 不同也不再重载（App 1.34.14 / 174，2026-11-19）

### 一、现象与用户原话
- m01397（真机 1.34.13）：「最开始是好的确实没有重新加载，但是之后我通过点头像选择设备进去，还是会自动刷新加载呢」。
- m01446（补充观察，这条才是判据）：「刚点进去确实是之前缓存的画面，但是差不多 1s 左右就重新加载了，有点像是之前做的进入后判断是在哪个对话的功能导致的刷新」。

### 二、模拟器实测定位（用户 m01410 起允许开模拟器）
环境：adb 在 `G:\Android\Sdk\platform-tools\adb.exe`；`emulator-5554`；入口一律用
`adb shell am start -n xyz.cpyh.dshpush/.WebActivity --es url '<链接>' -f 0x30000000`。
**判据 = `dshwarm` 日志本身**：`reuse` 分支不调 `loadUrl`，`reload` 分支必调，所以它就是「有没有重载」的判据。
（记下这轮的取证坑：一开始想用 `adb logcat -d -s chromium:W | grep -c "Fenced frames"` 当整页计数器，四步跑下来计数
恒为 1——那三条 WARNING 是**渲染进程创建时**打的，同进程内换文档不重打，不能当每次加载的计数器，别拿它下结论。）

| 步骤 | 173（用户装的那版） | 174（本次修法） |
|---|---|---|
| E1 冷启动（新 token + `#session-`） | 正常加载 | 正常加载 |
| E2 同一条链接再进 | `dshwarm reuse ... (skip reload)` | 同样 `reuse`，不调 loadUrl |
| E3 **同一台、token 不同** | `dshwarm reload host=... tokenChanged=true` ⇒ **整页重载**（真机那记 1s 重载） | `dshwarm reuse host=... tokenChanged=true (skip reload)` ⇒ 不调 loadUrl |
| E4 再进一次同一条 stale 链接 | —— | `tokenChanged=false`（loadedToken 已跟着更新），快路 |

⇒ 根因是 1.34.13 的第三道放行写反了：`return t.isEmpty() || loadedToken.isEmpty() || t == loadedToken`，
token 不等 ⇒ warmTarget 返回 false ⇒ onNewIntent 走 loadFresh。用户看到的「缓存画面 1s 后被换掉」正是
`loadUrl` 之后旧文档还在屏幕上、新文档到达才替换的那一段。
**用户猜的「进入后判断在哪个对话的功能」（recheckRestoreTarget）无罪**：它只写 `location.hash`，从不 loadUrl；
模拟器上它出现的 `got=none` 只是慢启动时页面还没渲染出 `[data-conversation-session]`（该属性在 DSH 0.2.2-rc.5 的
`dsh-client-ui-conversation/lib/client.js` 里仍在写，`data-row-key="session:<id>"` 挪到了
`dsh-client-ui-workspace/lib/client.js`，插件那两个选择器都还有效）。

### 三、改动
| 位置 | 改动 |
|---|---|
| `WebActivity.kt:2219` `warmTarget` | 删掉 token 一票否决，只判 host + 页面健康（错误层可见 / loadErrored / loadedUrl 空 / cur 非 http 仍重载） |
| 新增 `authGuardJs(url)` | 页面自己判 `document.body.innerText` 里有没有 `authentication required` / `reopen the url`（DSH Web 鉴权失效原文：`dsh web authentication required; reopen the URL printed by dsh web.`），命中就 `location.replace(url)`（不入历史，返回键行为不变）。JS 由助手函数产出、调用行自带 `, null)`，语法闸不受影响 |
| 新增 `scheduleAuthGuard(url)` | 2.5s / 6s 各探一次；`isFinishing/isDestroyed` 撤闸；地址含单引号直接不探（会拼坏那段 JS） |
| `onNewIntent` 热支 | 先算 `tokenChanged`（两边都非空且不等才算），reuse 命中后 `loadedUrl/loadedToken` 跟着这次链接走，只有 tokenChanged 才挂守卫；日志加 `tokenChanged=` |
| `verify/extract-injected-js.mjs:29` | 终点扫描从起点行**自己**开始：单行调用式（bannerJs / hashJs / authGuardJs）不当注入段 |

编译坑一个：`url.indexOf(39)` 在 Kotlin 的 String 上没有 `indexOf(Int)`（只有 char/String 重载），
174 首次构建就是死在这（`None of the following functions can be called with the arguments supplied`），改成 `url.contains("'")`。

### 四、发版与验收
- `release-fast.ps1 -Version 1.34.14 -VersionCode 174`：apk **16928393 B**，
  `blog.cpyh.xyz/dsh-push-latest.apk` 与 `ntfy.cpyh.xyz/dl/dsh-push.apk?v=174` 都 200 + SHA256 一致，通知 id `4w2t5mhaaJUV`。
- 模拟器（174）E1→E4：E3 从 `reload` 变成 `reuse ... (skip reload)`，守卫在健康页上不跳转（E4 已是 `tokenChanged=false`）。
  守卫的**反例**（健康页不误跳）有实测；**正例**（页面真的要求重新鉴权时自动跳）只有代码路径 + 文案实测，见下。
- 未实测的一条：DSH 真重启后守卫的**正例**（页面变成「需要重新鉴权」→ 该跳到来链）。要造这场景得重启承载本会话的
  DSH 实例，代价大，留给真机；顶栏「刷新」是这条路的兜底。
- 真机回归判据（交用户）：① 点头像 → 设备清单点那台 ⇒ 秒开、不换画面；② 点推送 likewise；
  ③ 顶栏「刷新」必重载；④ 重启 DSH 后再进，若页面显示要重新鉴权会自动跳过去（或手点刷新）。

### 五、遗留（用户 m01564，2026-11-19 当天追报）
装完 174 的反馈：「只在单个设备退出然后进入还算稳定，但如果我切换不同设备，再进入又会重新加载」。
模拟器两台实测（笔电 `<tailnet-laptop>:3080` token `mAn_NCN9…` ⇄ 工作VM `<tailnet-work>:3080` token `ZJVVBAi7…`）：
S1 进 A → S2 切 B（`reload host=<tailnet-work>:3080`）→ S3 回 A（`reload host=<tailnet-laptop>:3080`）→ S4 再切 B（又 `reload`）。
**这不是回归，是单 WebView 单页面的结构性行为**：窗口里只有一个页面，换 host 必须加载那台的新文档，
回来时那台的文档早被顶掉了 ⇒ 每次跨设备切换都要重新加载一次。要治只有一条路：
**按 host 各留一个 WebView 实例**（LRU，上限 2～3，切回来只是切 visibility），代价是每个实例几十 MB 内存 +
`loadedUrl/loadedToken/loadErrored/restoreTarget` 这套状态得搬进实例对象、`onPageFinished` 之类回调
要按「是不是当前实例」过滤。尚未开工，等用户点头。

## §7.63 发版通知的 apk 链接不再冒充「本设备的网页入口」（App 1.34.15 / 175，2026-11-19）

### 一、现象与用户原话
用户 m01583：「还有一个问题，每次发布新版本后，我通过头像点进来本设备都是显示下载APP」。
只在**发版之后**出现，下一条真推送就覆盖回去了——所以看起来像「偶尔坏」。

### 二、真因链（全部代码级确认）
`verify/release-fast.ps1:159` 发的更新通知 message = `<note>\n#web <apk 链接>`、click=apk、topic=`dsh`
（`verify/config.local.ps1` 里 `$Topic="dsh"`）→ `PushService.kt:188` 的 `webRegex = Regex("\\n#web (\\S+)$", MULTILINE)`
→ L612 取出 webLink → **L743 `Devices.setWeb`（attrId 非空时）与 L745 全局 `KEY_WEB="webUrl"`（无条件）把 apk 链接存了下来**。
实例清单那份 v1.29.1 就挡过（`DshHosts.looksLikeDsh = url.contains("token=")`，私有仓），但设备条目 `devices[].web` 这条通道没人挡。
点进去的下载 Toast 来自 `WebActivity.kt:1878`（自实现下载器）/ `:1949`（DownloadManager 兜底），触发口 `:1867 setDownloadListener`。
模拟器现形（174 在跑时 dump `shared_prefs/dshpush.xml`，12950 B）：`webUrl` = `devices[laptop].web` = `https://ntfy.cpyh.xyz/dl/dsh-push.apk?v=175`。

### 三、改动（提交 `7740cd6`，版本提交 `be3b8d8`）
| 位置 | 改动 |
|---|---|
| `DshHosts.kt:45` | 新增 `isDownloadLink()`：去掉 `#`/`?` 之后按 DOWNLOAD_SUFFIXES 判（apk aab ipa zip gz tar rar 7z exe msi dmg png jpg jpeg gif webp pdf mp4 mov） |
| `Devices.setWeb` | 开头 `if (web.isBlank() \|\| DshHosts.isDownloadLink(web)) return` —— 一处挡掉 PushService L651/L663/L743 三个调用点 |
| `PushService.kt:748` | `val webChanged = !DshHosts.isDownloadLink(webLink) && webLink != prefs?.getString(KEY_WEB, "")`；卡片里的 `m.put("web", …)` **保留** ⇒ 点「打开」照样下载 |
| `Devices.pageLink(ctx, d)` | 设备清单行的落点：`d.web` 不是下载链接就用它，否则按 name 到 `DshHosts.all` 里找带 `token=` 的实例链接。用在 MainActivity L1189 文案与 L1197 点击 |
| `Devices.healWeb(ctx)` | 清掉 `devices[].web` 与全局 `webUrl` 上的下载链接，能按名字对上实例就换成实例链接。挂在 `PushService.onCreate:296` 与 `MainActivity.onResume:905` ⇒ **已污染的真机升级后自愈** |

### 四、发版与验收
- `release-fast.ps1 -Version 1.34.15 -VersionCode 175`：apk **16930037 B**，blog 与 `?v=175` 都 200 + SHA256 一致，更新通知 id `V9uCgMIyRsss`，公开四处镜像 `63d70c1`。
- 模拟器（175）三条：① 装 175 前先确认 174 又被 `?v=175` 污染，装完启动后 `webUrl` 与 `devices[laptop].web` 自动变回 `http://<tailnet-laptop>:3080/?token=mAn_NCN9…`（heal 生效）；② 发 qa- 探针（title `qa-探针 1.34.15 下载链接守卫`、消息 id `lcnpAYFIFkjp`、`#web …/dsh-push.apk?v=999`）⇒ prefs 一动没动，卡片 `web` 仍是 apk（下载入口保留）；③ uiautomator 点头像（ImageView 72,247-261,441 → tap 166,344）→ laptop 行文案「dsh · 已连接 · 点这里进它的网页」→ tap 528,1455 ⇒ `mCurrentFocus=…/WebActivity`、顶栏 `DSH 网页 · laptop`、无下载 Toast（截图 `C:/Temp/s175.png`）。
- 坑两条：**`adb install` 之后新进程要等 artd 过一遍才起**，首次 prefs dump 太早会误判「heal 没跑」；那轮 `read_image` 没回图（工具不报错也不附图），验收改走 uiautomator + logcat 判据。

## §7.64 跨设备不再重载：每台 DSH 一块 WebView（App 1.34.16 / 176，2026-11-19）

### 一、用户点头与方案边界
用户 m01723：「跨设备切换必重载可以开工了」⇒ 按 §7.62 §五 记下的那条唯一路线做：
**每台 host 一个 WebView 实例、切回来只切 visibility、LRU 上限 3**（`maxPages = 3`）。
不做的事：不做进程隔离、不做「后台页保 WebSocket」的额外招（Chromium 自己冻结，点「刷新」即恢复）。

### 二、结构怎么改而老代码一行不动（`WebActivity.kt` 单文件，383 增 / 部分重写）
- **Page 对象**：`key / web / loadedUrl / loadedToken / lastUrl / restoreTarget / restoreAt / restoreSkip / restoreCanceled / loadErrored / retryAttempt / retryPending / authGuard / title / touchedAt`；`pages = LinkedHashMap<String, Page>`、`activeKey` / `shownKey`。
- **facade**：11 个活动级字段（loadedUrl、loadedToken、lastUrl、restore*、loadErrored、retry*、authGuard）全改成读写 `activePage` 的 accessor，`web` 改成派生只读 `get() = activePage?.web` ⇒ onCreate 里那 1700 行 WebView 构造整块搬进 `buildPage(key)` 而**逻辑一字未改**。
- **`withPage(p) { … }`**（inline）：临时把 `activeKey` 指到回调的 owner 页，finally 还原 ⇒ WebViewClient 每个回调包一层，页面状态各记各的；`onScreen = activeKey == shownKey` 挡住只有可见页才能动的原生 UI（showError/hideError/barShow/标题）。
- **定时器钉页**：`scheduleRetry` / `scheduleAuthGuard` / `recheckRestoreTarget` 先 `val pg = activePage ?: return`，Runnable 体整块 `withPage(pg)` ⇒ 后台那页的自动重试不会串到前台页。
- **`onNewIntent` 先选页后写账**：`pages[host] ?: 按 lastUrl 匹配 ?: buildPage(host)` → 需要就 `setPage`（只 VISIBLE/GONE + onResume/onPause）+ `evictPages()` → 才 `applyInstanceLabel(u)` 与 `lastUrl = u` → 最后 `withPage(page)` 里判 `warmTarget`（沿用 §7.61/§7.62 的热复用与守卫）。
- 网络恢复不再只刷当前页：`watchNetwork.onAvailable` 遍历所有页，`broken = (可见且错误层在) \|\| loadErrored \|\| loadedUrl 为空`，每台各重载一次。

### 三、两个必须记住的顺序坑
1. **先写账再选页 ⇒ 会话串台**：第一版把 `lastUrl = u` 写在选页之前，实测日志 `landed v=session-6a7ef2c8…` 紧跟 `save host=<tailnet-work>:3080 sess=session-6a7ef2c8…`——笔电的会话被存进工作VM 的 lastSess。改成先选页后写账，prefs 里工作VM 那条不再带 `#session-` 片段。
2. **首屏空白**：`shownKey` 原先只有 `setPage` 一处赋值 ⇒ `buildPage` 首屏时 `attachPage` 判 `p.key == shownKey` 为假，把第一页挂成 GONE。补 `if (pages.size == 1) shownKey = key`。

### 四、发版与验收（`release-fast.ps1 -Version 1.34.16 -VersionCode 176`）
- apk **16936549 B**，`blog.cpyh.xyz/dsh-push-latest.apk` 与 `ntfy.cpyh.xyz/dl/dsh-push.apk?v=176` 都 200 + SHA256 一致，更新通知 id `Kk8LZL3WLU6G`。提交 `5103298`（文档）/ `8054b67`（代码）/ `61d7d77`（版本号）。
- 模拟器 `emulator-5554`（脚本 `C:/Temp/t176c.sh`）三屏：
  A 首屏笔电 `new host=<tailnet-laptop>:3080 pages=1`、顶栏 `DSH 网页 · laptop`；
  B 切工作VM `new host=<tailnet-work>:3080 pages=2` + `show … (fresh)` + `reload tokenChanged=false`、顶栏 `DSH 网页 · 工作VM`；
  C 切回笔电 **`show host=<tailnet-laptop>:3080 pages=2 (visibility only)` + `reuse … (skip reload)`**、顶栏回到 `DSH 网页 · laptop`，
  页面里还是那台原来那个会话（`解决异常情况` + Chat/Trajectory + 原滚动位置，截图 `C:/Temp/s176b-c.png`）⇒ **切回来没重载**就是本次的验收点。
- 内存实测：TOTAL PSS 119404 → 120298 → 122410 KB（RSS 302040 → 303948 → 306136）。**增量偏小的说明**：工作VM 那页停在 401 鉴权页，
  比真页面轻得多，真机两台都是满页时按每页几十 MB 估。
- 判据（下次接手照抄）：`adb logcat -d -s dshpage dshwarm`（**别加 `:W`**，那些是 `Log.d`）；
  新页 `dshpage new host=… pages=N`、淘汰 `dshpage evict host=… keep=N`、切换 `dshpage show host=… pages=N (fresh|visibility only)`、
  复用 `dshwarm reuse … (skip reload)`、重载 `dshwarm reload …`。
- **真机回归（用户 m02050，2026-11-19 16:33）**：「目前用新版本使用没有问题」⇒ 跨设备切回不重载在真机成立，
  本轮开放目标（用户 m01723「跨设备切换必重载可以开工了」）**就此关闭**。175 的自愈与 174 的 token 差异热复用是这条使用路径的上游，
  一并视为通过；**仍未实测的只剩 174 守卫的正例**（DSH 真重启后页面要求重新鉴权 ⇒ 自动跳到来链），只有代码路径 + 文案实测。
- 编译坑三条：`try withPage(owner) {` 编译不过（Kotlin 的 try 必须跟块）；`Page` 缺 `lastUrl` 字段导致 193/194 行 Unresolved reference；
  `run_code` 里用 JS 模板串写 Kotlin 代码时 **美元符紧跟花括号会被 JS 插值**（ReferenceError: pages is not defined），要转义或改字符串加号拼接。

## §7.65 发布闸门第 10 项在流水线里**从没真跑过**（2026-11-19，用户 m02063 一问查出来的）

### 一、现象与根因
- 症状：闸门每次都报 `geom-matrix … verdict=ENV states=0`，而 ENV 不拦发布 ⇒ 这项从 §7.60 之后依然形同虚设。
- 根因三条（三条都修了）：
  1. `verify/geom-matrix.mjs:34` 默认 `--hosts 笔电,测试VM1`，可模拟器 prefs 里的名字实际是 **laptop** 与 **工作VM** ⇒
     按名字取不到就抛「宿主 测试VM1 不在 prefs 里」→ exit 2 → ENV。
  2. 闸门调它只传 `--json --json-out --shots`（`verify/dsh-app-verify.ps1:555`），**从不传 --hosts / --prefs**。
  3. `-Fresh` 那步只往 prefs 写 `token` 一个键（`dsh-app-verify.ps1:229-230`）⇒ 拉下来的 prefs 里 `hosts[]` 是空的
     ⇒ 直接抛「prefs 里没有 hosts」。
- 分清 VM1 的两个身份：**构建机（活、本机无 JDK 不可替代）**——`dsh-app-verify.ps1:233-259` build-vm1、
  `verify/config.local.ps1:14` `$Vm1 = user@<tailnet-vm1>`、`release-fast.ps1:75-112`；
  **geom-matrix 的被测宿主（死的只是那个写死的名字）**。几何四态测的是 App 自己的 WebView，宿主用谁不重要，
  所以结论是「谁在册测谁」，不必把 VM1 注册成第三个被测宿主。

### 二、修法：谁在册测谁 + token 候选重试环
- `--hosts` 默认 `auto`：取 prefs `hosts[]` 里实际在册的（`--max-hosts` 默认 3）；不在册但仍想测的条目可以在
  `--host-map`（默认 `verify/geom-hosts.local.json`，已 gitignore；样例 `verify/geom-hosts.example.json`）里带 `url` 补进来。
- **token 策略**：prefs 里那条先试（闸门测的就是 App 自己那条链），打开后命中鉴权页/未就绪 ⇒ 换现取的下一个候选，
  最多三发；全不成才算环境问题（ENV），并把试过的来源写进 `envNotes`。
- 现取 token 的脚本 **`verify/geom-first-token.sh`**：`pgrep -f 'bin.js --patch'` 找运行中 DSH 的 pid →
  读 `/proc/PID/fd/1` 指向的日志 → 退 `/tmp/dsh-market-restart-*.out.log` → 退 `~/.dsh/web.log`，一行一个 `<token>|<来源>`；
  本机（`ssh=local`）直接读 `C:/Users/<user>/.dsh/web.log`。
- 取证硬事实两条：
  - **`~/.dsh/web.log` 不是第一真值**：VM1 的 web.log 最后写入 10:18，进程 10:21 被 market-restart 重启、stdout 改投
    `/tmp/dsh-market-restart-2026-11-19T02-21-42.out.log` ⇒ web.log 里那条 token 已过期，真 token 只在重启日志里。
  - **HTTP 探测判不了 token**：从笔电 fetch/curl 打 `http://<tailnet IP>:3080/?token=*** 一律 401（连 WebView 里
    能用的那条也 401），VM1 上直连 `127.0.0.1:3081/?token=*** 同样 401 ⇒ 只有 WebView 里
    `dsh web authentication required` 这段文案能判（`IS_AUTH`）。
- 未鉴权 / 页面未就绪从 FAIL **降级为 ENV**（旧版四态全假 FAIL 就是这么来的）；`verdict` 加 `envStates`/`envNotes`；
  `--json-out` 现在带完整 `rows`（cw/vw/sbw/alpha/docBg/shot/warn/fail），闸门日志里能直接看到证据。
- **侧栏 alpha 只在基准宿主硬判**（基准 = prefs 里第一条，即用户日常那台）：本机 rc.5 实测 alpha≈0.92，
  VM1 那套 npm 版是 0（透明 + 父层供色），这个数归 DSH 前端版本管、不归 App 管 ⇒ 其它宿主只 `warn` 不拦。
  顺带发现：非基准宿主的侧栏元素在不同构建下会落到 fallback（VM1 两态都读到 `sbw=358`），数值仅供参考。
- `shot()` 原来没建目录 ⇒ 传 `--shots C:/Temp/geom176d` 时截图**静默丢失**，已补 `fs.mkdirSync(SHOTS,{recursive:true})`。
- `verify/dsh-app-verify.ps1:56` `$GeomTimeoutSec` 240→420（三宿主冷跑实测 3-4 分钟）。

### 三、验收
- 手工：`node verify/geom-matrix.mjs --json --json-out C:/Temp/geom176e.json --shots C:/Temp/geom176e`
  → **PASS states=6 fails=0**，laptop / 工作VM / 测试VM1 三宿主两态全过；laptop 与工作VM 用的是 prefs 里的 token
  （不 ssh），**测试VM1 的 token 来自 `/tmp/dsh-market-restart-…out.log`** ⇒ 重试环按设计工作。
- 闸门（`powershell.exe -NoProfile -ExecutionPolicy Bypass -File verify/dsh-app-verify.ps1`）：geom-matrix 这一步 **[PASS] verdict=PASS; states=6 fails=0**，耗时 126s（第 10 项历史上第一次真跑并给出结果，此前一直是 verdict=ENV states=0），整条 SUMMARY: 8/8 passed，日志 C:/Temp/dsh-verify/verify-20261119-171348.log。再往前一次是 rc=2 verdict=ENV（laptop 那行瞬时鉴权页），修完本机 token 顺序 + 20s 同 URL 重试后才归零
- 改这个文件的坑：`verify/geom-matrix.mjs` 在 HEAD 里是 **LF**（HANDOVER.md 是 CRLF）⇒ 用脚本改它要按 LF 写回，
  否则整文件假改动（第一次写回 CRLF 时 diff 报了 556 行）。

## §7.66 DSH 侧栏「文档预览」打不开 APNG：官方 async 解码兜底，注入层 auto 重试修复（App 1.34.18 / 178，2026-11-29）

### 一、现象与根因（官方包取证——不是文件坏，也不是推送坏）
- 现象：App 里 DSH 侧栏「文档预览」打开 APNG `dog-run.png`（IHDR+acTL+fcTL/fdAT，首帧是标准静态 PNG）显示「无法显示这张图片」；同目录 GIF 正常。
- 文案出处：`node_modules/@deepseek-ai/dsh-client-ui-sidebar-documentpreview/lib/client.js` 的 ImageBody——`<img decoding='async' onLoad onError>`；`state==='failed'` 渲染 `<p role='alert'>` 且 surface `hidden`。**这句文案不在 App 仓库里**，在 android-app 里 findstr 永远找不到（浪费过两轮）。
- 机理：含 acTL 的 PNG 走 **async 解码**在不支持的内核当场 onError（Chromium 到 106 才支持 APNG async decode；此前 async 一律 reject，auto/sync 走传统管线能出首帧）。用户真机 iQOO 13（vivo 系 WebView）中招；同一文件桌面浏览器正常 ⇒ 文件/鉴权/体积都没坏。
- 官方包不是可改产物 ⇒ 修复放 App 注入层（与 §7.64 `docFrameJs` 同族打法）。

### 二、修法（`WebActivity.apngFixJs()`，只动 WebActivity.kt）
- 认**官方 JSX 写死的稳定属性** `div[data-document-zoom-surface]` 定位预览面板（不吃 CSS-module 哈希）；面板 `hidden` 且 `img.naturalWidth===0` 即 failed/loading 态（loading 顺带重试无害）。
- img 改 `decoding='auto'` + 同 URL 追加 `bwapng=1` 重发 ⇒ 官方 `onLoad` 自己 `setState('ready')` 恢复画面。
- 两条 React 语义（值得记住）：React 只 diff prop vs prevProps，**不会还原被注入改过的 DOM src/decoding**；但 tab 切换会重建 img、改动随节点丢失 ⇒ 注入必须 observer 化 + `img.__bwApng` 每 img 一次（收敛不成环）。
- 重试 1.6s 后解码宽仍 0（核连首帧都解不了）⇒ 同容器 `[role=alert]` 文案改写「这个动图（APNG）本机 WebView 解不了，请用 GIF/WebP 版本，或在电脑上看」。
- 350ms 节流 MutationObserver（childList+subtree+attributes: hidden/src/srcdoc）+ 600/2000ms 延迟扫描；`window.__bwApngFix` 幂等。
- 已知取舍：URL 追加 query 若被宿主文件端点整串强校验会失败并落到具体提示（不比原失败更糟）；GIF/动图 WebP/静态 PNG 不进失败态，零影响。

### 三、发版与验收（首轮口径：`release-fast.ps1 -Version 1.34.18 -VersionCode 178 -NoNotify`，不开模拟器）
- 注入 JS 两道闸：项目自带 `extract-injected-js.mjs --all` 两段 SYNTAX_OK（L1979 漏收=既有 DiagPrefs 插值，与 177 基线一致）；另用 `new Function` 独立编译校验（Kotlin 编译不查 JS 语法）。
- vm1 gradle assembleDebug 45s；apk 16,937,293 B；线上 `?v=178` 200+sha256 一致；blog 下载钮同步；export-public 闸门 568 文本 0 泄漏。
- 中文更新通知：release-fast 参数经 PS 码页易 mojibake ⇒ `-NoNotify` 后自己 fetch ntfy（UTF-8 稳）。
- **待用户真机验收**：dog-run.png 出首帧=修好；只看到新提示=该核连首帧都解不了（补丁已生效，内容侧换 GIF/WebP——本次已产出 dog-run.webp 89 KB / dog-run.gif 133 KB）。仍有异常 → 第二轮 `release.ps1` / `dsh-app-verify.ps1` 模拟器复现。

## §7.67 APNG 预览第二轮补刀：blob: URL 不能追加 query，重试改「原 URL 重设」（App 1.34.19 / 179，2026-11-29）

### 一、真机反馈与真因（1.34.18 是我修空了）
- 用户真机截图（iQOO）：补丁**生效**（占位文案已被换成「这个动图（APNG）本机 WebView 解不了…」）但图不出 ⇒ auto 解码重试也失败。
- 复核官方包 `dsh-client-ui-sidebar-documentpreview/lib/client.js` 的 ImageBody：`content.kind==='bytes'` ⇒ `new File([data], name, {type: mediaType})` ⇒ `URL.createObjectURL(file)` ⇒ **预览 img.src 是 blob: URL**。1.34.18 给 blob URL 追加 `?bwapng=1`——**带 query 的 blob URL 是非法 URL**，重试必死。⇒ 用户内核到底能不能解 APNG，178 那轮根本没测到，全被坏 URL 挡掉。
- 学费：查注入层修法前先看清被修 DOM 的 URL 形态（http/blob/data 三种重试手段各不同）；「已知取舍」栏里写的「宿主整串强校验」这次真发生了，只是坏得更彻底（blob 层就非法）。

### 二、修法与验机（一行级改动）
- `apngFixJs()` 重试：`decoding='auto'` → `removeAttribute('src')` → `setTimeout(30ms)` **原 URL 重设**（blob 每次 reload 必走解码管线；onLoad 再火 → 官方 setState('ready') 恢复画面）。
- 验机口径（第二轮允许模拟器）：借 geom-matrix 的冷开配方 `am start -n xyz.cpyh.dshpush/.WebActivity --es url <fresh-token URL>`（token 从 web.log 尾段现取；App 停在文件列表页时**没有** webview_devtools socket，必须带 url 拉起；socket 名用主进程 pid）→ forward tcp:9223 → CDP `Runtime.evaluate` 自造 4 帧 64×64 APNG：
  - A `blob:`+`?bwapng=1` → **error**（复现 1.34.18 bug）
  - B 纯 blob + async → **ok:64x64**（APNG 本体可解）
  - C remove 后原 URL 重设 → **RELOADED loads=2**（新机制成立）
- 注意这是**机制验证**（自包含 Image，不依赖已装包的注入），不受热跑「已装代码纠页」毒素影响。

### 三、发版与验收
- `release-fast.ps1 -Version 1.34.19 -VersionCode 179 -NoNotify`：vm1 gradle 65s、apk 16,937,297 B、`?v=179` 200+sha256 一致、blog 同步、export 闸门 570 文本 0 泄漏；中文更新通知 fetch ntfy 补发。
- **真机验收**：dog-run.png 出首帧=修好且 vivo 核能解；只剩新提示=该核连首帧都解不了（内容侧用 dog-run.webp/gif，已是最终态）。
### 四、定论（2026-11-30 00:16，用户真机截图 + 一句「应该就是解不了」）
- 179 装上后 dog-run.png 仍只显示新提示 ⇒ **这台 iQOO 的 vivo WebView 连 sync 解码路径都不认 APNG**（模拟器 Android 16 核同机制能出图 ⇒ 不是补丁问题）。
- 补丁行为即最终态：含糊的「无法显示这张图片」被换成准确说明；手机侧动图看 dog-run.webp / GIF，静态 PNG 照常。问题**关闭**，App 层不再动。
- 若哪天要把 APNG 也硬显示：唯一路是在注入层自带 APNG 解容器（fcTL/fdAT 逐帧 inflate 画 ImageData，需 wasm zlib），成本高、收益只此一图，不值当，除非用户点名。

## §7.68 换主题后「进设备网页」不换装：保温窗口跨过了 setTheme（App 1.34.20 / 180，2026-12-10）

### 一、用户侧现象与定位
- 原话：「在 APP 主页设置主题后，进入对应设备后网页主题没有变化，只有完全退出 APP 后重新进去才会变」。
- 主链路读码即定因（无需模拟器）：① `AndroidManifest.xml` 里 `WebActivity` 是 `launchMode="singleTask"`；② v1.34.13 起「关闭」= `leaveWarm()`（`Intent(MainActivity)` + `REORDER_TO_FRONT|SINGLE_TOP`），**网页窗口与它的 WebView/WebSocket 都不销毁**，只在任务栈里退到下一层；③ `MainActivity.showThemePicker()` 换主题后只调自己的 `recreate()` ⇒ 保温窗口不重建、也不被通知；④ 主题相关状态全是在 `WebActivity.onCreate` 那一刻定死的：`setTheme(ThemePrefs.themeRes)`、壁纸 `R.attr.dshWallpaper`、52% 立绘（`themeKey` 映射）、顶栏 `dshAccent/dshTextPrimary`/`bg_bar`、以及 `buildPage()` 里的 `dark` → `settings.forceDark`/`isAlgorithmicDarkeningAllowed`。
- 判据：进程被杀 ⇒ 保温窗口随任务销毁 ⇒ 下次进来走 `onCreate` 才换装 = 用户观察到的「只有完全退出 APP 才行」。

### 二、修法（为什么不是原地换装）
- 原地换装需要把壁纸/立绘/顶栏视图的引用全部留出来重设，且 `forceDark` 改了还得整页重载才一致 ⇒ 收益只有「少一次页面重载」，风险却是改一大片。
- 选定：**换主题时结束保温实例**。`WebActivity` companion 新增 `private var live: WeakReference<WebActivity>`（`onCreate` 置、`onDestroy` 清），并暴露 `dropWarmForTheme()`（主线程 `finish()`）；`showThemePicker` 计算 `changed = ThemePrefs.current(this) != which`，为真时调用它，再照旧 `recreate()` 主页。
- **不选 `recreate()` 重建网页窗口**：`singleTask` 的 recreate 复用的是 ActivityRecord 里**启动时那条 intent**，而用户这次点的是另一台设备（新 intent 经 `onNewIntent` 到达）⇒ 重建后可能落回旧地址。结束实例、由下一次点击重新拉起，intent 一定是新的。
- 已知取舍：换主题后第一次进网页是全量重载（同用户此前「彻底退 App」的代价）；主题没变（重选同一项）不触发，避免无谓重载。

### 三、验收口径（首轮）
- 编译：vm1 `gradle assembleDebug`（本脚本内），失败即不上传。
- 真机（用户自测）：① 进某台设备 → 顶栏「关闭」（保温）→ 主页换主题 → 再点同一台设备：**壁纸/立绘/顶栏配色/网页暗色档同时变**；② 再进第二台设备仍正常（多页实例重建后 `pages` 仍是 3 台上限）；③ 不换主题反复进出仍应「秒开」（保温逻辑未被破坏）。
- 若真机仍有「进去没换」：第二轮开模拟器，用 `verify/{cdp,state,ui}.mjs` 复现，先采 `dumpsys activity activities` 确认点设备时是否真的走 `onNewIntent`（而不是新起实例）。

### 四、真机验收（2026-12-11 08:56，用户一句「验证通过」）
- 首轮发包即通过，未开模拟器、无需第二轮 ⇒ 判据链成立：保温窗口（singleTask + `leaveWarm`）确实跨过了 `setTheme`/壁纸/立绘/顶栏配色/`forceDark`，结束它即可让下次进入走全新 `onCreate`。
- 版本溯源：`fba5d7c`（1.34.20 / 180）、apk 16,937,765 B、`?v=180` sha256 `947b5a89…`、公开镜像 `9d6f776`。问题**关闭**。

## §7.69 DSH 0.3.0 Web 注入层锚点修复（App 1.34.21 / 181，2026-12-22）

### 一、背景（审计）
- 版本：App 1.34.20/180；host-plugin 0.7.38；DSH 0.3.0-rc.4（12-17 npm latest；App 最后一次改是 12-11，之后没适配）。
- 审计报告：C:\Users\<user>\Desktop\test\261222-dsh-push-audit\dsh-push-审计报告-20261222.md（含 headless 探测脚本与读数）。
- host-plugin 侧 API 全在（user-questions/request、tools/pre-execute、tools/post-execute、agent/turn-stopping、ctx.userQuestions.answer、sessionProjections.stateOf、ctx.agents、settings.general.item、plugins.bundle.config）；升级后 web.log 仍 `relay ready host=laptop topic=dsh`。
- 用 headless Edge 360×720 打开 127.0.0.1:3081 的 0.3.0-rc.4 Web，原样 evaluate 两段注入 JS（extract-injected-js.mjs --all）：无异常；展开侧栏 280 正常。
- 三处错位：
  1. `bwPanelBg()` 的 `sb`：`bwPrefix()`=pI_x6G 找 `pI_x6G_root` 落空（侧栏根是 `hHd-Xa_root`）→ 回退 `bwFpSb()` 挑中 `wSkVaW_scrollBody@358`，`__bwBgEl=null`、根背景原生 rgb(27,27,28)。
  2. `_collapsed` 类 0.2.2 起不存在 → `[class*='_frame']:has([class*='_collapsed']) [class*='_rightbarCol']{z-index:90}` 永不命中（v1.33.20 的右面板修复失效）。
  3. 展开/收起只改 frame 的 `data-sidebar-collapsed`（+drawer），sidebar 根 class 不变 → 原来的 class observer 不触发，`__bwDbg` 停在收起态、alpha 不更新。
- 另：20 个硬编码 class 锚点里 14 个 0.2.2/0.3.0 都 0 命中（v1.32 遗留死代码，未清）；`#dsh-theme-veil` 两版都不存在（死守卫）。
- 0.3.0 新东西：官方 Web 远程连接（QR 登录 / 30 天 Remote cookie / 设备配对，默认挂载 dsh-web-app）——与 #syslink / 扫码配对重叠，留待评估（未改）。

### 二、改动（WebActivity.kt + PushService.kt + AndroidManifest.xml）
- CSS：`[class*='_frame']:has([class*='_collapsed']) [class*='_rightbarCol'],[class*='_frame'][data-sidebar-collapsed] [class*='_rightbarCol']{position:relative!important;z-index:90!important}`（旧 :has 保留）。
- `bwPanelBg()`：`var sb=document.querySelector("[class*='_sidebarCol']>*>[class*='_root']")` 优先（实测 hHd-Xa_root），再退 `_2H3hWW_root` / prefix 推导；`exp` 读 frame 的 `data-sidebar-collapsed`（无 frame 时退旧 class 判据）。
- 新增 `window.__bwSidebarAttrObs`：body 子树 attributes（attributeFilter data-sidebar-collapsed / data-sidebar-drawer）→ `bwPanelBg()`；子树观察可跨 frame 重建。
- `PushService.kt`：`client!!.dispatcher.maxRequestsPerHost = 64`（OkHttp 默认 5 ⇒ 第 6 台设备同一 ntfy host 的 WS 会排队）。
- `AndroidManifest.xml`：`android:allowBackup="false"`。
- 未做（留给后续）：死锚点清理、APK 12.2MB 立绘瘦身、4 个 setInterval、WebActivity 拆分、onTrimMemory、cleartext 白名单、targetSdk 35。

### 三、验证（headless，360×720，DSH 0.3.0-rc.4）
- 注入后：`__bwDbg` = `pre=pI_x6G sb=hHd-Xa_root hHd-Xa@280 exp=0 pinned=0 vw=360 narrow=0`；root bg `rgba(27,27,28,0.45)`；rightbarCol z=90。
- 点「打开侧边栏」：`exp=1`、root bg `rgba(27,27,28,0.92)`、rightbarCol z=auto、frameCols `0px 360px 0px`。
- 再点「收起侧边栏」：`exp=0`、bg 0.45、z=90、x=-280；`Runtime.exceptionThrown` 0。
- 语法闸：`extract-injected-js.mjs --all` 2 段 SYNTAX_OK（漏收 1 行是既有 DiagPrefs 插值）。
- 未跑模拟器（首轮口径）。

### 四、发版
- `release-fast.ps1 -Version 1.34.21 -VersionCode 181 -NoNotify` → vm1 gradle 55s → apk **16,937,889 B** → 线上 `?v=181` 200 + sha256 `6d348d83…` 一致 → blog 下载钮同步 → 公开镜像 **e1e9af5**（gitee/github/origin/main 四处一致）→ 中文更新通知手动补发 `DExVCdQHeSem`。
- 提交 `d2436eb`（code+openspec+HANDOVER 第一次）。真机验收待用户。

### 五、真机验收（2026-12-22）
- 用户：「安装了最新版，好像没问题」。1.34.21 验收通过（首轮发包，未开模拟器）。
- ⚠️ 2026-12-22 本机 Windows OpenSSH 的 ssh.exe 静默 exit 255（`ssh -V` 也空）；用 Git 的 ssh (`D:\Program\Git\usr\bin\ssh.exe`) 正常。本次 release 用 shim 目录（`C:\Users\<user>\Desktop\test\261222-dsh-push-audit\shim`：ssh.cmd/scp.cmd 剥掉 `-F NUL` 再调 Git ssh）前置到 PATH 跑的；下轮再遇到先试 Git ssh。

## §7.70 APK 瘦身 + onTrimMemory + 死锚点清理（App 1.34.22 / 182，2026-12-22）

### 一、背景
- 1.34.21（DSH 0.3.0 注入层锚点修复）用户真机「安装了最新版，好像没问题」⇒ 继续审计 §4 的优化清单。
- 本轮只做低风险三件：pose 动画体积、onTrimMemory、死锚点清理；轮询/WebActivity 拆分/cleartext/targetSdk 仍未动。

### 二、改动
- **pose 动画**：新增 `tools/shrink_pose_anim.py`（PIL：隔帧 33→17、duration 84→168ms、quality 80、method 6）。
  `res/raw/pose_anim_*.webp` 6 张 12,037,092 → **5,510,454 B**（cheerful 1997818→911352 / confused 2077978→952602 /
  maid 1979296→909254 / serious 2013946→919746 / shy 2023702→926308 / starry 1944352→891192）。
  loop 2772→2856ms；首末帧 MAD 0.9–2.4/255（原相邻帧 MAD 3.5）。422×760 未变。
- **`WebActivity.onTrimMemory`**：level ∈ {TRIM_MEMORY_RUNNING_LOW, RUNNING_CRITICAL, COMPLETE} 时把 `pages` 里
  `key != shownKey` 的页 `removeView` + `destroy`（`dshpage trim level=… keep=…` 日志）；当前页保留；不处理 UI_HIDDEN。
- **死锚点**：删除注入 CSS 里 14 个 v1.32 时代哈希规则（mAtvLq_header/headingBlock、hIlkoa_title/time、_9lTDKa_list、
  _2H3hWW_iconButton/root/collapsed/toggle、_9lTDKa_searchButton/iconButton、EBLgjq_trigger、WgQWqa_main/chevron）。
  JS 里旧哈希兜底（bwPanelBg 的 _2H3hWW_root 等）保留不动。
- 版本号 1.34.22 / 182。

### 三、验证
- `extract-injected-js.mjs --all`：段 1 L631-1277 收 350 行 SYNTAX_OK（22554 B，原 23306）；段 2 SYNTAX_OK（漏收 1 行仍是 DiagPrefs 插值）。
- headless Edge 360×720 0.3.0-rc.4 复跑：CHECK rbZ 90、TOGGLE 展开 → 0.92/zauto、AFTEREXP exp=1、COLLAPSE → 0.45/z90、EXCEPTIONS []。
- PIL：6 张新 webp 均 17 帧、422×760、ANMF duration 168ms、总 2856ms；首末帧 MAD 0.9–2.4。
- 未跑模拟器（首轮口径）。

### 四、发版
- `release-fast.ps1 -Version 1.34.22 -VersionCode 182 -NoNotify` → vm1 gradle 40s → apk **10,411,325 B**（16,937,889 → 10,411,325，-6.53MB）→ 线上 `?v=182` 200 + sha256 `285568a8…` 一致 → blog 同步 → 公开镜像 **95a240c**（gitee/github/origin/main 四处一致）→ 中文更新通知手动补发 `sbD1fTvXAZHy`。
- 提交 `c7b2c5c`。真机验收待用户。

### 五、回退（1.34.23，2026-12-22）
- 用户 1.34.22 反馈「感觉效果没之前好」⇒ 动画素材恢复 33 帧原样（见 §7.71）；本节的 onTrimMemory 与死锚点清理保留。

## §7.71 回退 pose 动画瘦身（App 1.34.23 / 183，2026-12-22）

- 用户 1.34.22 真机反馈：「感觉效果没之前好，只是立绘的帧率应该不影响我们APP的性能吧」。
- 确认：动画帧率只影响那支「活立绘」动画本身的顺滑度（33→17 帧 ≈ 12fps→6fps），**不是 App 运行时性能项**；1.34.22 那轮省的是 APK 体积（16.9→10.4MB，下载/安装）。
- 处理：1.34.23 把 6 张 `res/raw/pose_anim_*.webp` 恢复成 1.34.21 的 33 帧原始素材（逐字节相同），删掉 `tools/shrink_pose_anim.py`；保留 onTrimMemory 与死锚点清理（与动画无关）。
- openspec change 2026-12-22-app-size-memory-diet 已改写：标注动画压缩已回退。
- 版本 1.34.23 / 183 → `release-fast.ps1 -Version 1.34.23 -VersionCode 183 -NoNotify` → vm1 gradle 20s → apk **16,937,961 B** → 线上 `?v=183` 200 + sha256 `1ac4c478…` 一致 → blog 同步 → 公开镜像 **6f0b7a8**（gitee/github/origin/main）→ 中文通知手动补发 `0piAY9WYsvj1`。
- 提交 `8e9e075`。待用户真机确认动画恢复。

## §7.72 注入层性能优化 + 注入 JS 迁 assets（App 1.34.24 / 184，2026-12-22）

### 一、团队与输入
- AgentTeams `dsh-push-13424-perf`：perf-analyst（t1 基线设计）→ developer（t2 性能实现 / t4 assets + F1）→ verifier（t3 / t5 独立验收）；5 task DAG 全 completed。
- Agency 专家：Software Architect（assets 迁移评审：两份 asset + @@DSH_DIAG_ON@@ 占位符 + .gitattributes LF + extractor 兼容）、Frontend Developer（3 条 perf 建议）。
  落盘：C:\Users\<user>\Desktop\test\261222-dsh-push-audit\expert-architect-assets-review.md / expert-frontend-perf-review.md。
- 报告：verify/PERF-13424-BASELINE.md（34KB）、verify/QA-13424-PERF.md、verify/QA-13424-ASSETS.md；bench：verify/perf-13424-bench.mjs + shim/helpers。

### 二、基线（1.34.23，headless Edge 360×720，DSH 0.3.0-rc.4）
- apply 直接调用中位 1.7ms（1930 节点）；DOM 变更后一轮 4.2–5.1ms；4930 节点 7.8ms；8 批合成 33.7–40.9ms。
- idle 20s：4 interval 共 123 次回调 15.2–16.2ms（bwCmpFix 12.1–13.1ms 最大头）。
- diag ON：HUD textContent → observer → apply 自激，8s 8 次 apply（29.2–35.1ms）。
- cbmDone 找 ",0.15)" 永不命中（卡片 0.20 / __dshWhy='bg15'）→ 启动 ~727ms 那次 6.5ms 白扫。

### 三、改动
- **P0**：apply 拆 processEl 共用 + applyIncremental（纯新增：新增子树+脏祖先；removed/resize/侧栏根/cbmT/2s 对账→全扫）；observer→flushDirty；bulk 护栏 dshBulk（roots>200 或子树元素累计>200→全扫，F1）。
- **P1**：cbmDone 认 __dshWhy==='bg15'；dshDiag interval 仅开启时建、关闭即清，observer 忽略 #dsh-diag；bwCmpFix 事件化（resize 250ms 防抖 + visibilitychange + docmp）；window.__dshGlassInit 幂等闸。
- **assets**：android-app/app/src/main/assets/inject_narrow.js（22,932 B，sha 097b1f4d…）与 inject_glass.js（20,309 B，sha 0da1f3e2…，__DSH_DIAG_ON__ ×1，注入时按 DiagPrefs 现替换 true/false）；assetJs() 缓存；WebActivity.kt 2733→1415 行（+14/−1372）；verify/extract-injected-js.mjs 重写（双态语法闸、--all 仍写 .2/.5、无参 stdout===inject_narrow.js）；.gitattributes 锁 LF。

### 四、验证（verifier 独立）
- 语法闸 SYNTAX_OK ×2（false/true 双态）；headless 360×720：0.45↔0.92、z 90↔auto、__bwDbg sb=hHd-Xa_root@280、exceptions 0；与 t3 迁移前逐项一致。
- 8 批合成 39.0→15.2–15.8ms；idle 20s 16.4→2.5–3.0ms；diagOn apply 8→0（Task 115→40ms）；启动 apply 5→4；4930 节点全量持平。
- F1 复验：bulk 3000 → lastMode full、qsa 5、21.7–28.7ms（修前 66.9ms）；小增量仍 inc 1.0ms；shadow diff 0。
- F2–F5 备注：C4 边界 15.2/15.8 vs ≤15ms（噪声）；updVeil 同桶重写不生效（无回退）；bwCmpFix 切会话空白草稿缺口留真机验；两个死标志未清。
- 未跑模拟器（首轮口径）。

### 五、发版
- `release-fast.ps1 -Version 1.34.24 -VersionCode 184 -NoNotify` → vm1 gradle 64s → apk **16,942,398 B** → 线上 `?v=184` 200 + sha256 `bb518bb8…` 一致 → blog 同步 → 公开镜像 **9d94951** → 中文通知手动补发 `hZ5vn0PMYBFz`。
- APK 解包确认 assets/inject_narrow.js（22932B, 097b1f4d…）与 inject_glass.js（20309B, 0da1f3e2…）在内。
- 提交 `2dd692f`。真机验收待用户。

### 六、真机验收（2026-12-22）
- 用户：「验收通过」。1.34.24 验收通过（首轮发包，未开模拟器）。

## §7.73 openspec 归档（7 个 in-flight → 0，2026-12-22）

- 在 vm1 用 /usr/local/bin/openspec 1.14.1 对 openspec 副本 validate --changes --strict 后 archive：
  2026-11-09-webview-dsh-022-adapt / 2026-11-19-webview-multi-instance / 2026-11-19-webview-warm-reuse /
  2026-11-29-webview-apng-preview / 2026-12-22-app-size-memory-diet / 2026-12-22-inject-perf-and-assets / 2026-12-22-webview-dsh-030-adapt。
- 两个旧 change 原本过不了严格校验，已修：warm-reuse 的 MODIFIED「网页直达按钮」delta 把旧「窗口复用」scenario 改名成两个新 scenario → 按 CLI 的整块替换闸门补回旧「窗口复用」scenario；
  multi-instance 无 specs delta → 加 .openspec.yaml（schema: spec-driven / created: 2026-11-19 / skip_specs: true）。
- 结果：openspec/changes 下只剩 archive/；openspec/specs/companion-app/spec.md 并入 10 条 requirement（+158 行）。
- 流程：tar 本地 openspec → scp 到 vm1 → 解包 ~/osp-13424c → openspec validate/archive → tar 回 → 替换本地 openspec。

## §7.74 注入 JS 清理：死哈希 + F4 + F3（App 1.34.25 / 185，2026-12-22）

### 一、背景
- 1.34.24 验收通过后，按用户「按你觉得合理的来」做低风险清理轮。
- QA-13424-PERF §7 的 F3/F4 备注 + JS 侧残留的 9 处旧 CSS-module 哈希判据（CSS 侧 1.34.22 已删）。

### 二、改动（只动两个 assets JS）
- inject_narrow.js：删 `if(!sb)sb=querySelector('[class*=_2H3hWW_root]')` / 观察器 psb 的旧哈希兜底；pointerdown 侧栏判定改 `window.__bwSbEl` + position fixed；bwSess/bwSessFlush 在会话 id 变化后调 `window.__bwCmpFixTick()`（F4）。
- inject_glass.js：isOv/isSb/skipBg/backdrop 的旧哈希判据删除（现宿主恒 false）；updVeil 改 `v.__dshVeilBg` expando 判同桶（F3）。
- 长度：narrow 22878→22764 B；glass 20309→20034 B。

### 三、验证
- extract-injected-js.mjs --all：SYNTAX_OK ×2（narrow 22764 / glass 20034）。
- headless 360×720 0.3.0-rc.4 probe-verify-fix2：CHECK rbZ 90 / 0.45 → 展开 0.92 / zauto → 收起 0.45 / z90 / x=-280；__bwDbg sb=hHd-Xa_root@280；EXCEPTIONS []。
- bench 重跑：direct 中位 1.8ms；idle 8s 仅 bwQrChk 0.1ms + bwSess 0.8ms（20 calls）；diagOn genDelta 0、8 次 3.5ms。

### 四、发版
- `release-fast.ps1 -Version 1.34.25 -VersionCode 185 -NoNotify` → vm1 gradle 27s → apk **16,942,278 B** → 线上 `?v=185` 200 + sha256 `1fd04208…` 一致 → blog 同步 → 公开镜像 **2e2551e** → 中文通知手动补发 `0plklctLWXGK`。
- 提交 `b22aa21`。真机验收待用户（清理轮，无用户可见变化；装后正常用即可）。

### 五、真机验收（2026-12-22）
- 用户：「升级了最新版，似乎没什么问题」→ 1.34.25 验收通过；同一条消息报了遗留的悬浮按钮图标问题（→ §7.75）。

## §7.75 悬浮鲸鱼钮图标错乱：慢加载时克隆到了账号头像（App 1.34.26 / 186，2026-12-22）

### 一、用户报告
- 「之前一直有一个遗留问题，就是有时候打开APP后进入某个dsh加载慢时可能出现悬浮按钮图标错误」；截图里右侧悬浮圆钮显示的是账号头像「m」而不是鲸鱼 logo。

### 二、根因（读码）
- `bwFab()` 的 logo 克隆：`var lg=sc?(sc.querySelector('img')||sc.querySelector('svg')):null;` —— 先找 sidebar 里任意 img。
- 加载慢时品牌标 slot（`[data-slot=sidebar.brand.mark]`，是 svg）还没渲染，而 `sidebar.settings` 里的账号头像 `<img>` 已在 → 克隆到「m」头像；随后 `f.__bwLogo=1` 永不再试。
- 正常加载时 probe 显示 sidebar 里没有 img、第一个 svg 就是 brand mark（24×17.66）⇒ 平时没事，慢时翻车。

### 三、修法（inject_narrow.js 1 处）
- logo 选择器改为只认 `[data-slot='sidebar.brand.mark'] svg,[data-slot='sidebar.brand.mark'] img`；找不到就保留初始 🐳 文字，不设 __bwLogo；
  `f.__bwLogoTry` 计数 + `setTimeout(bwPanelBg,400)` 重试 ≤20 次（8s）。

### 四、验证（headless 360×720，0.3.0-rc.4）
- 模拟慢加载：清空 brand mark 内容 + 往 sidebar 塞一个 fake img → 注入两段 JS 后 fab text=🐳、hasImg=false、hasSvg=false、tryN=3、logo=false（不再克隆头像）。
- 恢复 brand mark → 1.2s 内 fab hasSvg=true、text=''、logo=true（重试成功，克隆到 24px 的 brand svg）。
- 正常路径（brand mark 在）：注入后 hasSvg=true、无异常；extract-injected-js --all 两段 SYNTAX_OK（narrow 22914）。

### 五、发版
- `release-fast.ps1 -Version 1.34.26 -VersionCode 186 -NoNotify` → vm1 gradle 19s → apk **16,942,330 B** → 线上 `?v=186` 200 + sha256 `7f0e4fb3…` 一致 → blog 同步 → 公开镜像 **80ce687** → 中文通知手动补发 `kMax2bJO1oWz`。
- 提交 `9872b7f`。真机验收待用户（判据：进慢加载的 DSH，悬浮钮应显示鲸鱼 logo 而不是账号头像；若短暂显示 🐳 后 1-2s 内换成 logo 也算正常）。

### 六、真机验收（2026-12-22）
- 用户：「好像没问题了」。1.34.26 验收通过。

## §7.76 适配 DSH 0.4.0 新建对话页：顶栏图标让位 + Quick Return 看门狗 + 鲸鱼钮过渡定位（App 1.34.27 / 187，2026-12-27）

### 一、用户现象（Screenshot_20261227_124215.jpg，2026-12-27 12:42）
- 「新建对话后感觉也有控件重叠，还有没有显示刷新和关闭页面的按钮。我能更新到了0.4.0看看怎么优化」
- 截图：顶部无 App 原生工具栏（DSH 网页 · laptop / 刷新 / 关闭）；左上角侧栏图标与另一图标叠在一起；右侧鲸鱼钮整颗压在「智能编排」下拉箭头与输入卡右上角。
- 运行环境实测：进程 PID 3880 由 `C:\Users\<user>\node-v24\node.exe C:\Users\<user>\dsh-npm-0.4.0-rc.1\node_modules\@deepseek-ai\dsh\lib\bin.js --profile web --no-open --host 127.0.0.1 --port 3081 ...` 启动，@deepseek-ai/dsh 实际版本 **0.4.0-rc.1**（不是正式 0.4.0）。
- 宿主侧：web.log 仍有 `[dsh-push-host] relay ready host=laptop topic=dsh poll=3000ms claimForeground=on`，host-plugin 0.7.38 在 0.4.0-rc.1 上能加载运行。

### 二、根因（headless Edge 360×720 DPR4，Android WebView-style UA + touch，DSH 0.4.0-rc.1）
1. **顶栏图标重叠**：原始页面（未注入 App JS）里 `[data-slot=shell.leading]`「打开侧边栏」button x=12..40,y=11..39 与 `[data-slot=conversation.header.leading]`「解除卡顿」button x=20..48,y=11..39 交叠 560px²。
   - 0.4.0 新增 shell.leading 抽屉入口；`dsh-unlag` 1.17.20 在 conversation.header.leading 注入 blank-session 的 ReloadButton。0.4.0 的 `--dsh-frame-leading-clearance:48px` 只补给 titleRow，没补给 headerLeading。
   - 不是 App 注入造成（原始 DOM 已重叠）；应用内的 starry 壁纸/玻璃不影响。
2. **鲸鱼钮压控件**：`bwFabOpen()` 原用侧栏根 `r.right>1`，0.4.0 收起时 attr 立刻变 `data-sidebar-collapsed=true`，但 CSS 过渡 ~250ms 内 root 仍在屏内（实测 t0 root x=0,r=280；60ms x=-49；150ms x=-266；260ms 才 hidden）→ 收起瞬间 bwFabOpen 认为展开，放到 x=310..354，之后无重算；与 agentPreset 重叠 60px²、composer bar 重叠 506px²。打开时反向：attr 先移除、root 还在屏外 → 停在 x=338 半隐。
3. **没有刷新/关闭按钮**：原生顶栏被 Quick Return 隐藏后不再恢复。`bwQrChk()` 找 `clientHeight>=400 && scrollHeight>clientHeight+50` 不筛可见性，缓存 `hHd-Xa_scrollArea`（隐藏侧栏里的滚动区 x=-276,right=-2,ch=548,sh=712,visibility=hidden）；即使新建对话页 body 高 720=视口无正文滚动，它仍认为可滚 → 永不在 setBar(true)。复现：注入后造可见 fake scroller 原生滚 3 次→barShow [true,false]；移除 fake 等 7s→仍只有 true,false，`__bwScroller=hidden scrollArea`。

### 三、改动（仅 inject_narrow.js 资产）
- CSS 追加：`[class*='_frame'][data-sidebar-drawer] [data-conversation-header-leading]{margin-left:28px!important}`（media max-width:1023px）。
- `bwFabOpen()`：frame 有 `data-sidebar-drawer` 时 `return !fr.hasAttribute('data-sidebar-collapsed')`；否则旧几何 fallback。
- `__bwSidebarSettle`：data-sidebar-* observer 立即 `bwPanelBg()` + 80/260/520ms 复查（旧 timers 清除）；观察 `data-sidebar-collapsed`/`data-sidebar-drawer`。
- `bwScrollable(e)`：element connected、rect width>0/height>=400/right>1/bottom>1/left<vw/top<vh、clientHeight>=400、scrollHeight>clientHeight+50、computed visibility!=hidden && display!=none。`bwQrChk` 只用它；无 best 或 best.scrollTop<=4 → `setBar(true)`；缓存不满足就重扫。
- `bwSess()`：v===__bwLs return；先 `__bwLs=v; setBar(true); if(!v)return;` 再原 cmp tick/saveSess；新建对话清空 session 时立即恢复原生顶栏。
- 版本 1.34.27 / 187。

### 四、验证（headless 360×720，DSH 0.4.0-rc.1，修复后）
- `extract-injected-js.mjs --all`：narrow 23894 B SYNTAX_OK；glass 20034 B SYNTAX_OK。
- 原始 baseline 顶按钮：shell.leading x12..40、header.leading x20..48（重叠）；修复后注入：x12..40 与 x48..76，按钮对重叠 `pairs: []`；右侧 corner x320..348 未变。
- 鲸鱼 right,y=.5：初始收起 x=338（半隐）；打开→x=310（全显）；关侧栏 t=0 立即 x=338 且动画过程保持，无控件重叠；rootBg 收起 rgba(27,27,28,0.45)、展开 0.92，bodyBg rgba(0,0,0,0)，__bwDbg sb=hHd-Xa_root@280；注入两段 exception null。
- Quick Return 复现：原生 fake scroll 3 次 → barShow [true,false]；移除 fake 后看门狗 `barShow(true)`（t=15478）恢复；`__bwScroller` 不再缓存隐藏 scrollArea。
- 未跑模拟器（首轮口径）；真机验收由用户安装 1.34.27 后确认。

### 五、发版
- 待填。

