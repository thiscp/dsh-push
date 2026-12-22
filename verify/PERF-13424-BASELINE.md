# PERF-13424-BASELINE — 注入层性能基线（1.34.23 / 183）+ 1.34.24 优化设计

> 任务：t1 [perf-baseline]；执行：perf-analyst（attempt 1）。
> 仓库：E:\work\work_dsh\dsh-push，HEAD d25f840（1.34.23 / 183，git status 干净）。
> **未改 WebActivity.kt**。仓库改动只有本文件与 verify/perf-13424-* 测量脚本。
> 原始数据：C:\Users\<user>\Desktop\test\261222-dsh-push-perf\perf-13424-run{1,2,3}.json（run2/3 另有 -cpu-direct.json；helpers 见 perf-13424-helpers.json）。
> 复现：§7；脚本：verify/perf-13424-bench.mjs + verify/perf-13424-shim.js（+ helpers 两份）。

## 0. 一句话结论

- **4 个常驻 setInterval 在稳定态都很轻**：20s 内共 123 次回调、回调耗时合计 **15.2–16.2 ms**（≈0.76–0.81 ms/s）。其中 **bwCmpFix 占 12.1–13.1 ms（最大头，0.43–0.47 ms/次）**，bwSess 2.3–3.1 ms，bwQrChk 与 dshDiag(关) ≈0。整页 TaskDuration 的注入增量约 **2.5–3.9 ms/s（0.25–0.39% 单核，headless 桌面 Edge、空会话主页）**。
- **真正贵的是 apply()**：干净态直接调用 **1.5–2.0 ms（中位 1.7 ms；120 连调 1.54–1.56 ms/次）**；但每个独立 DOM 变更批次触发的 apply 约 **4.2–5.1 ms（max 5.2–6.8 ms）**，8 个合成批次 = 8 次 apply = **33.7–40.9 ms**。DOM 从 1930 → 4930 节点时，单次 apply **1.7 → 7.8 ms**（gbcr 283 → 3283，gcs 388 → 3388）。
- **诊断开启（非默认）有自激回路**：dshDiag 每秒写 `H.textContent` → 段2 MutationObserver（body childList subtree）→ 400ms 防抖 → apply。8s 内 **8 次 apply（29.2–35.1 ms）**，TaskDuration 103–116 ms/8s（同轮 idle 5.0–6.8 ms/s），RecalcStyleCount 160–166/8s（≈20/s vs idle ≈5/s）。
- **700ms cbmDone 白扫：实测确认**。代码写 `ga=0.20; e.__dshWhy='bg15'`，而 cbmDone 找 `',0.15)'`；且 CSSOM 序列化带空格（实测 `rgba(44, 44, 46, 0.2)`），改成找 `,0.2)` 也不中。启动 5 次 apply 里 ~727ms 那次就是它（6.5 ms）。应改认 `__dshWhy==='bg15'`。
- **1.34.24 设计优先级**：**P0** apply 增量脏扫（纯新增走增量；删除/resize/侧栏根变化/每 2s 对账走全扫）；**P1** cbmDone 谓词 + dshDiag 仅在开启时存在 interval 且 observer 忽略 HUD 自身变更 + bwCmpFix 事件化（0 常驻定时器）；**P2** bwSess 可改属性 observer，bwQrChk 保持。完整判据见 §5。
- 范围注记：任务说的「4 个常驻 setInterval」只数两段内联 JS；App 的 onPageFinished 还会注入 **docFrameJs + apngFixJs**，它们再带 1 个 30s 自清的 500ms interval、1 个常驻 2500ms interval 与 2 个常驻 MutationObserver（§2.10）。本次主数字按任务口径只含两段，helper 另测。

## 1. 测量条件与方法

| 项 | 值 |
|---|---|
| 仓库 / 版本 | E:\work\work_dsh\dsh-push，HEAD d25f840，versionName 1.34.23 / versionCode 183 |
| 被注入 JS | `node verify/extract-injected-js.mjs --all <前缀>`：段1（Kotlin L631–1277，350 行，22,554 B）→ inject.2.js；段2（L1304–2022，273 行，11,883 B）→ inject.5.js；两段 SYNTAX_OK。sha256 前 16 位：段1 fa78818263629560、段2 ed69ba8fe5ea108c（与审计目录里抽出的 inject.2.js/inject.5.js 逐字节相同） |
| 段2 前缀 | extractor 漏收 L1995 `"var dshDiagOn=" + DiagPrefs.on(...) + ";"`；测量时按真实 App 默认（DiagPrefs 默认 false）在段2前补 `var dshDiagOn=false;`，与真机注入字符串等价 |
| 宿主页面 | http://127.0.0.1:3081/?token=…（token 现取 C:\Users\<user>\.dsh\web.log 最后一条 `dsh web:` 行；本报告不落 token） |
| 浏览器 | C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe，`--headless=new --remote-debugging-port=9344 --disable-gpu --window-size=400,900 --disable-background-timer-throttling --disable-renderer-backgrounding --disable-backgrounding-occluded-windows`，独立 user-data-dir（261222-dsh-push-perf\edge-profile） |
| 视口 | Emulation.setDeviceMetricsOverride 360×720，DPR 4，mobile:true（与 App 一致） |
| DSH 页面状态 | title `DeepSeek Harness`，href `http://127.0.0.1:3081/`（token 已被页面抹掉），visibility visible，会话 `session-b46040cf-e206-4c65-832c-293e6938e9a9`，**空会话主页**（正文：工作区 / 探索未至之境 / 预览版 / test / 描述你想要构建的内容…），1925 节点 → 注入后 1930；1 个 contenteditable；主滚动器 `hHd-Xa_scrollArea` clientHeight 548 / scrollHeight 712 |
| 桥 | 真实 App 在页面加载前 addJavascriptInterface 暴露 bwNative.{barShow, saveSess}（WebActivity.kt L442–452）。headless 页面没有，故注入前 stub `window.bwNative={barShow(v){…}, saveSess(v){…}}` 并记录调用；不 stub 的话 bwQrChk 800ms 与 bwSess 400ms 根本不会创建（它们包在 `if(!window.__bwQR&&window.bwNative)` 里） |
| 仪器（只读测量，不改注入源码） | 注入前安装 verify/perf-13424-shim.js：包 setInterval/setTimeout/requestAnimationFrame/MutationObserver（保持原语义，按回调计时+计数）；对 Document/Element.querySelector(All)、getComputedStyle、getBoundingClientRect、getElementById、getAttribute、CSSStyleDeclaration.setProperty/removeProperty 计数并按当前回调归属；PerformanceObserver(longtask)；window.error/unhandledrejection；把 window.__abpGen 改成 getter/setter 记录每次自增时间；另挂一个原生 pageMO 观察整页 childList/attributes/characterData 变动（只计批次数，确认「空闲」是否真空闲） |
| 控制组 | 注入前 10s（preIdle）与「只装 shim+bwNative、未注入」10s（shimIdle）：TaskDuration 22.3–27.4 ms vs 24.9–29.3 ms /10s ⇒ shim 自身开销约 0.2–0.5 ms/s，可接受 |
| 重复 | 3 次独立运行 run1/run2/run3（每次新 Edge 进程）；run1 较早的滚动模拟写法无效（手工 dispatch 与原生 scroll 事件交错，prev 增量被清零 → 未触发 bar 隐藏），滚动相关数字只取 run2/run3；run2/3 补了 shimIdle、120 连调 profile、contenteditable 触摸、DOM 放大 |
| 错误 | 3 次注入 exceptionDetails 均 null；页面 error/unhandledrejection 0；Runtime.exceptionThrown 0；idle longtask 0 |

> 说明：以下 ms 均为 **headless 桌面 Edge** 数字。仓库历史注释里真机/模拟器一次 apply 曾达 450 ms 量级（1237 候选）；桌面 headless 的绝对值不能外推到手机，但**调用次数、每轮 DOM 读取量、随节点数的增长关系**可直接用于优化前后对照（§5 判据）。

## 2. 基线数字（run1–run3）

### 2.1 注入后稳定状态（run3，6.5s 后）

| 量 | 值 |
|---|---|
| nodes | 1925（注入前）→ **1930**（注入后；多出 veil / whale-fab / 等） |
| typeof window.__dshApply | function |
| window.__abpGen | 5（初始 apply + rAF 复核 + 700ms cbmDone + 1500ms + 4000ms） |
| window.__qaCb | 3 条：{cls:'', innerBig:25, cbOk:false, isCode:false, isCB:false}、{cls:'pI_x6G_centerCol', innerBig:4, …}、{cls:'pI_x6G_mainPanel', innerBig:3, …}（本轮无 cand，故直接调用不再自触发 rAF apply） |
| window.__bwDbg | `pre=pI_x6G sb=hHd-Xa_root hHd-Xa@280 exp=0 pinned=0 vw=360 narrow=0` |
| window.__bwBgEl / __bwSbEl | 都是 `hHd-Xa_root hHd-Xa_quietBars@280`（1.34.21 修复生效；不是审计里 1.34.20 的 wSkVaW_scrollBody） |
| 侧栏根 computed bg | 收起态 `rgba(27, 27, 28, 0.45)`；展开后 `rgba(27, 27, 28, 0.92)`；收起恢复 0.45 |
| body / html bg | `rgba(0, 0, 0, 0)` / `rgba(0, 0, 0, 0)` |
| #dsh-theme-veil | 存在 |
| #dsh-diag / diagOn | 不存在 / false（默认关） |
| __dshGlass===1 元素数 / 有内联 bg 的元素数 | 10 / 20 |
| .dshOv / __dshWhy='bg15' / 'bg45' / 'ov' | 0 / 1 / 3 / 0 |
| contenteditable style | maxHeight `36px`、overflowY `hidden`（bwCmpFix 空草稿钳高生效） |
| #bw-whale-fab | 存在 |
| frame data-* | `data-sidebar-collapsed=true,data-sidebar-drawer=true,data-sidebar-instant=true,data-rightbar-collapsed=true` |
| window.__bwScroller | 初始 null；滚动条隐藏并经过一次 4 的倍数 tick 后 = `hHd-Xa_scrollArea@548/712` |
| bwNative 日志 | barShow(true) @6.2ms；saveSess('session-b46040cf-…') @417.8ms（bwSess 600ms 首跑） |

### 2.2 启动阶段（注入后 0–6.5s）

run3 的 __abpGen 自增时间（ms）：**10.2, 28.5, 727.6, 1517.0, 4014.1**（run1：20.2/35.6/740.5/1544.6/4038.6；run2：10.3/21.1/726.7/1517.6/4025.4）⇒ 5 次 apply：

| 触发源 | 时间点 | 实测耗时（run3） | 备注 |
|---|---|---|---|
| 段2 末尾直接 `apply()` | ~10 ms | 未单独计时（同量级 1.5–5 ms） | 首次；因初始 cand 非空排了一对 rAF 复核 → 第 2 次 apply |
| 双 rAF 复核里 `if(ch)apply()` | ~28 ms | rAF 外层回调 2.3 ms | 仅启动时有 |
| `setTimeout(function(){if(!cbmDone())apply();},700)`（L1987） | ~727 ms | **6.5 ms**（含 cbmDone 的 qsa 6 次） | **白扫**：见 §3② |
| `setTimeout(apply,1500)`（L1925） | ~1517 ms | 5.5 ms | |
| `setTimeout(apply,4000)`（L1925） | ~4014 ms | 5.8 ms | |

启动 6.5s 合计（run3 / run1 / run2）：TaskDuration **131.9** / 113.7 / 146.7 ms；ScriptDuration **26.5** / 29.6 / 22.3 ms；LayoutCount 6；RecalcStyleCount 125 / 119 / 121；longtask 0。
启动期其它一次性工作：bwPanelBg 两个定时器 300ms、1200ms 各 1.6–1.8 ms（gbcr 246、qsa 2、qs 4、gcs 26、setProp 1）；bwCmpFix 400ms/1500ms 各 0.4–0.5 ms；bwSess 600ms 0.2 ms。
启动期 4 个 interval 回调次数（6.5s）：bwQrChk 8 次 0.1ms、bwSess 16 次 1.4ms、bwCmpFix 9 次 4.2ms、dshDiag 6 次 0.1ms。

### 2.3 apply() 单次成本（稳定态）

**直接同步调用 window.__dshApply() ×10**（每次间隔 150ms，run1/2/3）：

- 中位 **1.7 ms**；典型 1.5–2.0 ms；run1 均值 1.65 ms（1.5–1.8）；run2 均值 2.16（一次 4.8 离群）；run3 均值 2.09（一次 4.8 离群，与 run2 同一位置，疑似 GC/页面抖动）。
- 每次调用的 DOM 读取/写入计数（10 次逐次相同）：**getComputedStyle 388、getBoundingClientRect 283、querySelectorAll 5、querySelector 1、getAttribute 116、style.setProperty 21、style.removeProperty 6、getElementById 1**。
- 5 次 querySelectorAll 的选择器：主集合 `div,main,section,header,aside,nav,button,textarea,input,ul,li` ×1；几何集合 gu（再加 article,pre,code,table）×1；cbSet 惰性查询 `div,section,main,aside,article,pre,code,table,ul` ×1；浮层交互后代计数 `button,a,li,[role='menuitem'],[role='option'],[tabindex]` ×2（2 个 big 候选各一次）。
- 120 次背靠背直接调用（run2 187.1 ms / 均 1.56 ms；run3 184.4 ms / 均 1.54 ms）；__abpGen 正好 +120（稳定态无 rAF 追加）。

**CPU profile（120 连调，run3，采样 200µs）**：在 184.4 ms 循环内，非 (program) 的自身时间前几位：
apply 自身 **67.6 ms**、querySelectorAll **59.9 ms**、getBoundingClientRect **16.7 ms**、GC 7.9 ms、匿名 6.2 ms、querySelector 5.5 ms、getComputedStyle 4.2+4.2 ms、_cbn 3.1 ms、setProperty 2.9 ms、obj.<computed> 1.6 ms。run2 同构（apply 75.6、qsa 57.6、gbcr 17.8、GC 7.5、gcs 8.3、qs 3.6、setProp 2.9）。
⇒ **全量 querySelectorAll + 主循环 apply 自身 + 逐元素 rect/gcs 是三大头**；它们都随全页候选元素数线性增长（§2.9）。

**变更后立即触发的 apply 更贵**：合成 8 批新增触发的 8 次 apply（每次都在 DOM 变动之后）总 **33.7–40.9 ms**，均值 **4.2–5.1 ms**，max **5.2–6.8 ms**（同页同代码，比干净态直接调用 1.7ms 贵 2.5–3 倍——脏 layout 下 gcs/gbcr 强制样式重算+布局）。诊断 ON 的 8 次 apply 均值 3.7–4.4 ms、max 5.1–5.7 ms。

### 2.4 稳定态 20s：apply / MutationObserver / 4 个 interval

3 次运行一致：**__abpGen 增量 0**（20s 内 0 次 apply）；段2 observer 调用 **0 次**；pageMO 全页变动 **0 条**（calls/records/childList/attrs/charData 全 0）⇒ 页面真空闲，无 DOM 变动可触发 apply；longtask 0；errors []。

| interval（源码名） | 周期 | 20s 调用 | 总耗时（3 次范围） | 均值 | 最大 | 每次 tick 的 DOM API |
|---|---|---|---|---|---|---|
| bwQrChk（L1211，仅 bwNative 存在时创建） | 800 ms | 25 | 0–0.1 ms | ~0.004 ms | 0–0.1 | 无（bar 可见时 `if(!hidden)return` 早退） |
| bwSess（L1236） | 400 ms | 50 | **2.3–3.1 ms** | 0.046–0.062 ms | 0.2 | querySelector 1 + getAttribute 1 |
| bwCmpFix（L1276） | 700 ms | 28 | **12.1–13.1 ms** | 0.43–0.47 ms | 0.5–0.7 | querySelector 2 + getBoundingClientRect 1（+ innerText 读） |
| dshDiag（L2022，默认关） | 1000 ms | 20 | 0.1–0.3 ms | 0.005–0.015 ms | 0.1 | getElementById 1（H 不存在直接 return） |
| **合计** | 123 次回调/20s | | **15.2–16.2 ms** | | | ≈0.76–0.81 ms/s 回调时间 |

整页 Performance.getMetrics（ms）：

| 阶段（同 run） | 时长 | TaskDuration | ScriptDuration | RecalcStyleDuration | RecalcStyleCount |
|---|---|---|---|---|---|
| preIdle（未装 shim） | 10s | 22.3 / 22.4 / 27.4 | 0.7 / 0.7 / 0.6 | 3.2 / 2.6 / 3.4 | 28 / 31 / 31 |
| shimIdle（装 shim，未注入；run2/3） | 10s | — / 24.9 / 29.3 | — / 0.3 / 0.5 | — / 3.1 / 4.1 | — / 41 / 35 |
| idle（已注入） | 20s | **171.2 / 100.8 / 136.8** | 13.8 / 12.3 / 12.6 | 11.4 / 11.0 / 12.6 | 93 / 104 / 98 |

- 扣掉 shim 对照后，注入的稳定态 TaskDuration 增量 = run2 5.04−2.49 = **+2.55 ms/s**；run3 6.84−2.93 = **+3.91 ms/s** ⇒ **2.5–3.9 ms/s（0.25–0.39% 单核）**，其中 Script 只占约 **0.58–0.63 ms/s**（与上表 0.76–0.81 ms/s 回调时间同量级，差异来自四舍五入/计时分辨率），其余是 style recalc 与定时器任务开销。TaskDuration 噪声较大（run1 171 vs run2 101），判据用「同 run 的 shimIdle 对照 + 回调总时长」更稳。

### 2.5 诊断 ON：HUD 自激 + 常驻 interval

`window.__dshDiagSet(true)` 后等 1.5s，再取 8s 窗口（run1/2/3）：

- dshDiag interval：**8 次**，总 **3.5–3.9 ms**，max 0.6 ms；每次 API：getElementById 1、querySelectorAll('.dshOv') 1、querySelector('[contenteditable=true]') 1、getComputedStyle 7。
- 段2 MutationObserver：**8 次回调**，0.2–0.4 ms，8 条 record（每条 1 个 mutation，来自 #dsh-diag 的 textContent 替换）。
- 由 400ms 防抖触发的 **apply：8 次，总 29.2–35.1 ms，max 5.1–5.7 ms**；8 次合计 API：setProperty 168、gcs 3112、qsa 40、gbcr 2272、qs 8、getAttribute 936、removeProperty 48、getElementById 8。__abpGen **+8**。
- 同 8s：TaskDuration **103.3 / 110.7 / 115.9 ms**（12.9–14.5 ms/s）；Script 33.1–39.2 ms；RecalcStyleCount **160–166**（≈20/s，idle ≈5/s）；LayoutCount 8。
- 机制：`dshDiag()` 每 1000ms 执行 `H.textContent=o.join('\n')`（L2020）→ 替换 #dsh-diag 的子文本节点 → 属于 document.body 的 childList mutation → 段2 observer 末尾无条件 `clearTimeout(t); t=setTimeout(apply,hit?0:400)`（L1975）→ 每 ~1.4s 一次全量 apply（8s 里 8 次）。
- `window.__dshDiagSet(false)` 之后：HUD 被移除；**仅 1 次尾随 apply（+412–416 ms）**，之后 1.6s 内无 apply；但 1000ms interval 仍继续跑（2 次/2s，0ms）——因为 L2022 是无条件 `dshDiag();setInterval(dshDiag,1000);`。

### 2.6 bwQrChk 的「贵分支」只在 bar 隐藏且缓存失效时发生

默认（bar 可见）：25 次/20s ≈0ms，无 API。模拟下滑（原生 scroll 事件，scrollTop 100→120→140→160）：barShow(false) 被记录；4.5s 窗口内 bwQrChk **5–6 次调用，总 2.3–2.5 ms，max 2.3–2.4 ms**，其中 **querySelectorAll('*') 恰好 1 次** → 扫全页 1930 节点约 2.2–2.4 ms，并把 `window.__bwScroller` 缓存为 `hHd-Xa_scrollArea@548/712`。把缓存置 null 强制 miss：3.6s 窗口 5 次调用，总 2.6 ms，max 2.2–2.5 ms，同样 1 次 qsa('*')。缓存命中时每个 tick 只做 isConnected/clientHeight/scrollHeight 检查 ≈0 ms。上滑恢复 barShow(true)。整个过程 __abpGen 增量 0（滚动本身不触发 apply，只有 pending 时才在滚动结束 240ms 后补跑）。

### 2.7 侧栏展开/收起（属性变化，不触发 apply）

- 点「打开侧边栏」：5s 窗口 __abpGen 增量 **0**；段1 的 `__bwSidebarAttrObs`（L1150，body attributes subtree，attributeFilter data-sidebar-collapsed/data-sidebar-drawer）**1 次回调 0.6–0.8 ms**，其中 API：getElementById 1、querySelector 4、**getBoundingClientRect 244**、querySelectorAll 2、getComputedStyle 13、setProperty 1（= bwPanelBg → bwFind 全量 div/section/main 指纹扫描）。root bg 0.45→**0.92**，__bwDbg exp=0→1。
- 点「收起侧边栏」：同样 1 次回调 0.7–0.8 ms，root bg 0.92→**0.45**，exp=1→0。
- 结论：1.34.21 的 data-sidebar-* 修复在 1.34.23 实测有效（审计 §3.2 第 5 条在 1.34.20 上成立，现已不复现）；侧栏开关只改属性，玻璃化 observer 只观察 childList，因此不触发 apply，只有 bwPanelBg 0.7ms 级开销。

### 2.8 合成变更批次（8 批独立 childList，间隔 500ms）

在 body 追加 8 个 `div.perf-synth-node`（120×12，带文本），每 500ms 一个（每批在上一批 apply 完成后到达）：

| 项 | 值（run1 / run2 / run3） |
|---|---|
| 段2 observer | 8 次回调，**12.2–12.8 ms** 总，max 1.7–1.9 ms，8 条 record；API 仅 gcs 8（每回调 1 次；其余耗时来自 hasOv 里的 offsetWidth/offsetHeight 强制布局） |
| apply（400ms 防抖，timeout name=apply） | **8 次，33.7–40.9 ms 总，均值 4.2–5.1 ms，max 5.2–6.8 ms**；8 次合计 setProperty 168、gcs 3140、qsa 40、gbcr 2300、qs 8、getAttribute 964、removeProperty 48、getElementById 8 |
| __abpGen 自增时刻（run3，相对窗口起点 ms） | 417.1, 913.2, 1439.4, 1934.7, 2447.7, 2958.4, 3484.5, 3980.0（≈每批 +420–520ms，一批一次全扫） |
| 移除 8 个节点 | 再 +1 次 observer / +1 次 apply（gen 154→155；run2/3） |
| 同窗口 metrics | TaskDuration 142.2 / 92.5 / 107.1 ms；Script 41.1 / 34.8 / 41.0；RecalcStyleCount 148 / 138 / 141；LayoutCount 8 |
| longtask | 0（单次都 <50ms；手机上会被放大） |

### 2.9 规模放大（合成 3000 个普通 div → 4930 节点；run2/3）

直接同步调用 apply ×5：run2 [8.4, 7.3, 18.6, 7.4, 7.8] ms；run3 [7.5, 7.1, 8.7, 7.9, 7.9] ms ⇒ 典型 **7.1–8.7 ms（中位 7.8–7.9）**，偶发 18.6。每次：**gcs 3388、gbcr 3283、getAttribute 3116、qsa 5、setProperty 21、removeProperty 6、getElementById 1**。
对比 1930 节点基线（gbcr 283、gcs 388、1.7 ms）：候选元素 ×11.6 → 耗时 ×4.6。**全量扫描成本随 DOM 线性增长**；空会话主页只是最轻的一档，长对话会更贵。

### 2.10 范围注记：docFrameJs + apngFixJs（onPageFinished 的另外两段 helper）

用同一 shim 在段1/段2 之后再注入 docFrameJs（Kotlin L2380–2389）与 apngFixJs（L2394–2415），单独跑 10s idle + 8 批合成（原始数据 perf-13424-helpers.json）：

- 两者注入均无异常；页面节点 1930、__abpGen 5 不变。
- 10s idle 新增：**docFrameJs 500ms 启动 interval 20 次 0.9 ms**（qsa 20；60 次 ≈30s 后自清）、**docFrameJs 2500ms 常驻 interval 4 次 ≈0 ms**（qsa 4）；原有 4 个 interval 照常（bwSess 25 次 1.6ms、bwCmpFix 14 次 5.8ms、dshDiag 10 次 0.2ms、bwQrChk 13 次 0ms）。idle 10s TaskDuration 49.1 ms、Script 7.8 ms（在 run2/3 的 idle 区间内，helper 增量很小）。
- 8 批合成：段2 observer 8 次 12.7 ms；**docFrame observer（documentElement childList+attributes src/srcdoc）8 次 0.2 ms；apng observer（同 +hidden）8 次 0.1 ms**；apply 仍 8 次 30.3 ms max 5.1。
- ⇒ **完整注入层（App 实况）在启动后 30s 内有 6 个 interval 在跑**（4 个 + docFrame 500ms + 2500ms；30s 后 5 个常驻），**6 个常驻 MutationObserver**（段1 的 3 个 + 段2 的 1 个 + helper 2 个）。helper 开销很小，但 1.34.24 的「事件化/降频」建议把 docFrameJs 的 2500ms 也纳入（它已有 document.hidden 守卫；500ms 那个可改为 0/400/1500ms 一次性或复用 observer），至少列入后续项。

### 2.11 三次运行一致性

| 指标 | run1 | run2 | run3 |
|---|---|---|---|
| 启动 5 次 apply 时刻（ms） | 20.2/35.6/740.5/1544.6/4038.6 | 10.3/21.1/726.7/1517.6/4025.4 | 10.2/28.5/727.6/1517.0/4014.1 |
| 直接 apply 中位 / 均值（ms） | 1.7 / 1.65 | 1.8 / 2.16 | 1.7 / 2.09 |
| idle 20s genDelta | 0 | 0 | 0 |
| idle interval 回调合计（ms/20s） | 16.2 | 15.4 | 15.2 |
| idle TaskDuration（ms/20s） | 171.2 | 100.8 | 136.8 |
| diagOn 8s apply 次数 / 总 ms | 8 / 29.2 | 8 / 35.1 | 8 / 34.2 |
| 合成 8 批 apply 总 ms | 40.9 | 33.7 | 40.7 |
| 合成 observer 总 ms | 12.3 | 12.2 | 12.8 |

> run4（用仓库 verify/perf-13424-bench.mjs 从仓库目录跑通，验证交付脚本的自动抽取路径）：nodesBase 1925；direct 中位 1.6ms（1.5–2.0）；idle 回调 25/50/28/20 合计 16.4ms/20s、genDelta 0、longtask 0；diagOn genDelta 8；injectErr null——与 run1–3 一致。

## 3. 对专家评审意见的核对（captain 转来）

### ① apply 增量脏扫（expert-frontend-perf-review #1）— 认可，补充安全护栏

- 基线支持：干净态全量 1.7ms（120 连调 qsa 59.9ms + apply 自身 67.6ms + gbcr 16.7ms 占大头）；变更后单次 4.2–5.1ms；8 批 = 33.7–40.9ms；4930 节点单次 7.8ms（gbcr 3283/gcs 3388）。长对话/连续流式新增下，全量扫描是主要矛盾，增量是正确方向。
- 同意「只让纯新增批次走增量，重算新增子树、祖先及上轮 big/候选；含删除、resize 仍全扫兜底」。补充 4 条护栏（详见 §4.1）：(a) 抽公共 `processEl(e, ctx)`，全量/增量同一判定代码；(b) 纯新增时还要检查 **cbmT/cbmEl 是否变化**、**window.__bwSbEl 是否变化**（skipBg 依赖）、**任一脏祖先的宽度是否变化**（横向布局副作用）→ 任一命中就追加全扫；(c) **时间对账**：距上次全扫超过 2s 的下一批（或每 N 批）走一次全扫，兜住属性/class 漂移与未观测到的布局变化；(d) 保留 __qaCb 记录形状与 __qaN/__qaSeq 语义（老 QA 探针依赖）。
- 判据：增量后强制全扫对比逐元素 __dshWhy/__dshGlass/__cbOk/内联 bg+backdrop 值/优先级/veil → 0 diff；单批 gbcr/gcs 随脏集而非总节点增长（§5）。

### ② 700ms cbmDone 白扫 — 实测确认（且比专家说的更糟一层）

- 代码：L1858 `if(isCbm){ga=0.20;e.__dshWhy='bg15';}`；L1982 cbmDone 遍历 `document.querySelectorAll('[style]')` 的 `style.getPropertyValue('background-color')` 找 `',0.15)'`；L1987 `setTimeout(function(){if(!cbmDone())apply();},700)`。
- 实测（run3，稳定态）：__dshWhy==='bg15' 元素 **1 个**；它的内联 background-color 序列化为 **`rgba(44, 44, 46, 0.2)`**；cbmDone 原谓词结果 **false**；页面里含 `,0.15)` 的内联背景 0 个、含 `,0.2)` 的也是 0 个（CSSOM 序列化在逗号后带空格，所以即使把 0.15 改 0.2 仍不中）。
- 启动 genLog 第 3 个（~727ms）就是 700ms 定时器触发的 apply；run3 实测该 timeout 回调 6.5ms（qsa 6 次，其中 cbmDone 自己扫了一遍 [style]）。
- 改法：**cbmDone 改认元素 expando `__dshWhy==='bg15'`**（可保留正则 `/,\s*0\.(15|2)\)/` 作兼容兜底，但主判据用 expando）。判据：默认页启动 genLog 只剩 4 次（初始、rAF、1500、4000），~700ms 无 apply；若 700ms 前确实已有 bg15 元素则跳过补扫；若页面没有 cbm 卡（cbmDone=false）仍保留补扫。

### ③ bwCmpFix / dshDiag 停空转 — 确认，并补充 dshDiag 的 HUD 自激回路

- **bwCmpFix**：idle 28 次/20s、12.1–13.1ms、0.43–0.47ms/次，qs 56 + gbcr 28；对 contenteditable 派发 pointerdown 后（bwCmpMark → __bwCmpT=1、maxHeight 清空）：5s 内 7 次、1.5–1.8ms、每次仅 qs 1 —— 激活后仍在每 700ms 轮询。改法见 §4.4：**推荐事件驱动**（删 interval，bwCmpFix 顶部 `if(__bwCmpT||document.hidden)return;`，bwCmpMark 里清任何已存 timer，由初始 0/400/1500ms + childList 观察后的防抖钩子 + resize 钩子驱动），才能达到专家判据「默认及激活态定时器为 0」；最小改法（保留 interval，仅早退+激活时 clearInterval）只去掉激活后的轮询，未触摸时仍 1.4 次/s。
- **dshDiag**：默认关仍 20 次/20s（gebi 20，0.1–0.3ms）；开启后 8s 8 次 apply 29.2–35.1ms、RecalcStyle 160–166、Task 103–116ms（见 §2.5）。改法见 §4.3：**interval 仅在 dshDiagOn 时创建、关闭即 clearInterval**；**并且 observer 必须忽略 target/added/removed 为 #dsh-diag 的 mutation**，否则仅把 interval 门控住、开启态仍有 8 次/8s 的自激 apply（专家条目没提这条，这是实测新增发现）。
- 判据：默认及激活后无 bwCmpFix/dshDiag 的 interval 记录；默认空草稿仍钳 36px；触摸后清空且不再有 DOM 查询；HUD 开关 ≤1s 生效；开启态 genDelta 0（HUD 不引发 apply）。

### ④ bwSess / bwQrChk 暂留 — 同意

- 实测 bwSess 50 次/20s 2.3–3.1ms（0.046–0.062ms/次，qs+getAttr）；bwQrChk 默认 25 次/20s ≈0ms；隐藏 bar 时每 4 tick 才检查一次，缓存 miss 才扫全页 2.2–2.5ms（1930 节点），缓存命中 ≈0。可后续把 bwSess 改 attributeFilter 观察者（可选，§4.5）；1.34.24 不动它们风险最低。

### ⑤ 与 assets 迁移（t4，expert-architect-assets-review）的衔接

- 本设计全部在 JS 语义层（函数名/expando/observer），不依赖 Kotlin 行号；assets 迁移时把改动写进对应的 narrow_fix.js / glass.js 即可。
- 保留调试/测试接口：window.__dshApply（建议 = 全量 apply，兼容旧探针）、window.__dshApplyFull、window.__dshDiagSet、新增 window.__bwCmpFixTick（或等价钩子）；保留 __dshWhy/__dshGlass/__cbOk/__qaCb/__qaN/__qaSeq/__abpGen 语义。
- glass.js 的 `@@DSH_DIAG_ON@@` 占位符仍在 L1995 位置；narrow_fix.js 无占位符；extract-injected-js.mjs 无参 stdout 兼容不变（本报告脚本只用 --all 抽到临时前缀）。
- 若 assets 迁移后 extract-injected-js 不再输出 .2/.5.js：perf-13424-bench.mjs 支持 `--jsdir <目录>` 直接指向两份抽好的 JS；或按新 extractor 的输出顺序传入。

## 4. 优化设计（1.34.24 可执行）

> 原则：**不改任何 alpha/阈值/玻璃化判定语义**；只改「何时算、算哪些元素、哪些定时器该存在」。所有改动先在 1.34.23 的两段内联 JS 上做（t2），assets 迁移（t4）原样搬。

### 4.1 P0 — apply() 增量脏扫（主改段2：L1321–1925 apply，L1413–1424 cbSet/_cbn，L1967–1977 observer，L1925 时间点）

#### 目标
单次 apply 的 DOM 读取量从 O(全页候选) 降到 O(新增子树 + 脏祖先 + 上轮 big/候选)；纯新增批次走增量，其它（删除、resize、侧栏根/可编辑区变化、周期对账）走全量兜底。

#### 现状锚点
- 全量 apply 每次：qsa 5、gcs 388、gbcr 283、getAttribute 116、setProp 21（1930 节点页）；4930 节点时 gbcr 3283、gcs 3388。
- 触发源：初始、1500ms、4000ms、700ms cbmDone、滚动结束 240ms 补跑、observer 防抖（hit?0:400）、rAF 候选复核。
- 稳定态页面的 3 个 qa 候选 innerBig 均 >2，cand 为空，所以直接调用不会递归。

#### 改法（按顺序）

1. **抽出单元素判定函数 `processEl(e, ctx)`**：把 L1444–1884 主循环体（从 visibility 判断、m 正则、isOv/big/ancBigPos/isCode/isLayout/isPanel/qa/cand/__cbOk、浮层探测、写样式分支；cbmT/cbmEl 定位在 L1436–1443）原样搬进一个函数；full 与 incremental 共用。ctx 提供 {vw, vh, gen, cbmT, cbmEl, cbSet, qa, cand, qaSeq, …}。**这是等价性的根**：两边只差「对哪些元素调用」，不差「怎么判」。

2. **full apply 增加记账**（不改变行为）：
   - 结束时保存：window.__dshCbSet = cbSet（大 C 元素数组，仅「w>vw/2 && h>vh/2」的 C 选择器元素）、window.__dshBigEls = 本轮 big 元素数组、window.__dshLastFullAt = performance.now()、window.__dshLastVW/VH = innerWidth/innerHeight、window.__dshLastSb = window.__bwSbEl、window.__dshLastCbmT = cbmT、window.__dshLastMode='full'。
   - 暴露 window.__dshApplyFull = apply（原函数）；window.__dshApply 保持指向它（旧探针/外部调用拿到的仍是全量，最安全）。

3. **observer 改为累积脏信息**（L1967–1977）：
   - 先过滤诊断 HUD 记录（§4.3）：target.id==='dsh-diag' 或 added/removed 含 #dsh-diag 的 record 直接跳过；全被过滤则 return（不排 apply）。
   - 令 `dirty = {addedRoots:Set, ancestors:Set, full:false, pending:false}`（闭包变量）。
   - 对每条 record：若 removedNodes.length>0 → dirty.full=true；若 addedNodes 里有 element：push 到 addedRoots，把该元素及从 parentElement 到 body（不含 body）的祖先加入 ancestors；若 addedNodes 里是 text：把 record.target 及其祖先加入 ancestors（文本会改父级布局）。hasOv 命中 → fastOv 后 dirty.full=true（浮层出现属少数，保守走全扫）。
   - 防抖逻辑保留：`clearTimeout(t); t=setTimeout(flushDirty, hit?0:400);`；dirty.pending=true。
   - 若 flush 时 Date.now()<window.__dshScrolling：置 __dshScrollPend=1、dirty.pending=true 并 return（沿用滚动结束后 240ms 再补跑：补跑时调用 flushDirty 而不是 apply）。

4. **flushDirty() 选路**：
   - 若 !dirty.pending 或 !document.body → return。
   - 若 dirty.full || innerWidth/Height 与 __dshLastVW/VH 不同 || window.__bwSbEl !== __dshLastSb || 当前 document.querySelector('[contenteditable=true]') !== __dshLastCbmT || (performance.now()-__dshLastFullAt > 2000) → 清 dirty 后调用 applyFull()。
   - 否则 → 清 dirty 后调用 applyIncremental(addedRoots, ancestors)。

5. **applyIncremental(roots, ancestors)**：
   - 构建 dirtyEls：对每个 root：若 root 匹配 A 选择器加入；加入 root.querySelectorAll(A选择器)（root 若是 element；用与 full 相同的 A 字符串）。对每个 ancestor：若匹配 A 加入。再加入上轮 window.__dshBigEls、window.__dshCandEls、window.__qaCb 对应元素中仍 isConnected 的（候选复核兜底）。用 expando（如 e.__dshDirtyGen=gen）去重，按 document order 排序（compareDocumentPosition；祖先自然在前）。
   - 预读几何（全部在写样式之前）：对 dirtyEls 每个元素 getBoundingClientRect 一次写入 __dshGW/__dshGH；另外对 roots 子树里匹配 G 选择器（gu）与 C 选择器（cbSet 用）的新元素也量一次（root.querySelectorAll(G/C)，只取新增子树；量完写 expando）。
   - 维护 cbSet：从 window.__dshCbSet 里剔除 !isConnected 或不再 big 或本轮 dirty 的（dirty 的重新判定）；把本轮量过且 w>vw/2 && h>vh/2 的 C 元素加入。_cbn(e) 改为数 cbSet 中 e.contains(x) 且 x!==e 的个数（与 full 的语义相同）。
   - window.__abpGen = (window.__abpGen||0)+1（每轮一代；祖先缓存 __abpGen/__abpV 按原逻辑即可：dirtyEls 按文档序处理，祖先先算，后代命中同代缓存）。
   - 对每个 dirtyEls 调 processEl(e, ctx)（ctx 用本轮 vw/vh/cbSet/qa/cand）。**未进 dirtyEls 的元素一律不碰**。
   - qa/cand 维护：对进入 qa 分支的 dirty 元素，复用 e.__qaRec（没有则新建并分配 __qaSeq=++__qaN）；更新 rec 字段并确保它在 window.__qaCb 数组里；不再满足的旧记录从数组移除；cand 仅收集本轮 dirty 里 innerBig<=2 的；若 cand 非空，照原样排一对 rAF 复核（回调里 _cbn 重算后若变好则 __cbOk=1 并调用 apply？此处调用 **full apply** 或 flush 均可——保守用 full）。保持 window.__qaCb 字段：{cls, innerBig, cbOk, nodeSeq, isCode, isCB}（可加 e 引用但不改旧字段）。
   - 尾段：veil 创建/更新同原代码；更新 __dshLast* 记账、__dshLastMode='inc'、__dshLastDirty=dirtyEls.length（便于 QA/bench 断言）。
   - 若任一脏祖先的新宽度与旧缓存（__dshGW）不同 → 标记 window.__dshNeedFull=true，并在本轮增量后 setTimeout(applyFull, 0) 做一次对账（覆盖横向 flex/grid 兄弟受挤压的情形）。

6. **安全护栏汇总**（进入全扫的条件）：removedNodes 非空；vw/vh 变化；__bwSbEl 变化；cbmT/cbmEl 变化；hasOv 命中；距上次全扫 >2000ms；脏祖先宽度变化（增量后追加一次全扫）；显式 window.__dshForceFull=true。初始/1500/4000/700ms/滚动补跑全部仍走 full。

#### 为什么安全
- 纯新增时，唯一可能改变「已有元素」判定输入的是：其几何（祖先→dirty，上轮 big/候选→dirty）、其子树内新增元素（祖先→dirty，_cbn 用新 cbSet 重算）、其 cbmT/cbmEl（变化则 full）、skipBg（__bwSbEl 变化则 full）。这些都在脏集或回退条件里。
- 未变元素上轮已经由同一 processEl 写过同样样式/expando；full 对它们再跑一遍是幂等的（实测 120 连调每次 API 计数相同、无额外样式分支）。增量跳过它们不改变结果。
- 删除、resize、属性漂移、横向挤压等不确定性全部由全扫兜底；周期 2s 对账把属性/class 漂移的窗口限制在 2s 内。

#### 残余风险与对策
- 非脏兄弟元素因 flex/grid 布局被压缩导致 big/overlay 阈值翻转：用「脏祖先宽度变化→追加全扫」+ 2s 对账覆盖；若 QA 仍发现，把「上轮所有 __dshWhy 已设置的元素」也并入 dirtyEls（成本高于现方案但低于全扫）。
- 增量维护 qa/__qaCb/__qaN 的复杂度：要求复用 e.__qaRec、保持字段与 nodeSeq 稳定；老 QA 探针（qa-v132-15-probe.mjs 等）读这些字段。
- rAF 候选复核回调调用 full apply 可能带来额外一次全扫（只在 cand 非空时；当前页面 cand=0，罕见）。
- 只对 childList 做增量；如果未来加入 attributes 观察，需同步扩展脏集或一律 full。

### 4.2 P1 — cbmDone 谓词（段2 L1982–1988）

**改法**（把 cbmDone 函数体换成）：
    function cbmDone(){
      var dd=document.querySelectorAll('[style]');
      for(var xi=0;xi<dd.length;xi++){
        if(dd[xi].__dshWhy==='bg15')return true;
      }
      return false;
    }
（可选兜底：再测 /,\s*0\.(15|2)\)/.test(bv)；但主判据用 expando，避免 CSSOM 空格/alpha 变化。）
**为什么安全**：bg15 正是 isCbm 分支（L1858）写在卡片上的标记；cbmDone 的目的就是「卡片已按 0.20 着色则不再补扫」。若页面没有 cbm 卡，cbmDone=false → 仍按原逻辑在 700ms 补一次 apply（无害）。
**判据**：默认页启动 genLog 4 次（无 ~700ms）；有 bg15 元素时 700ms 无 apply；无 cbm 卡时 700ms 补扫仍在；卡片 alpha 仍 0.20。

### 4.3 P1 — dshDiag：按需 interval + observer 忽略 HUD（段2 L1995–2022 + L1967–1977）

**改法**：
- 用 `var dshDiagTimer=null;` 替换无条件 setInterval：
    function dshDiagStart(){ if(!dshDiagTimer) dshDiagTimer=setInterval(dshDiag,1000); }
    function dshDiagStop(){ if(dshDiagTimer){ clearInterval(dshDiagTimer); dshDiagTimer=null; } }
    window.__dshDiagSet=function(v){
      v=!!v; dshDiagOn=v;
      if(v){ dshDiag(); dshDiagStart(); }
      else { dshDiagStop(); dshDiag(); }
    };
    尾部： if(dshDiagOn){ dshDiag(); dshDiagStart(); }
- observer 过滤 HUD（L1967 回调开头）：
    var ms2=[];
    for(var i=0;i<ms.length;i++){
      var m=ms[i];
      if(m.target&&m.target.id==='dsh-diag')continue;
      var skip=false, j;
      for(j=0;j<m.addedNodes.length;j++)if(m.addedNodes[j].id==='dsh-diag')skip=true;
      for(j=0;j<m.removedNodes.length;j++)if(m.removedNodes[j].id==='dsh-diag')skip=true;
      if(!skip)ms2.push(m);
    }
    if(!ms2.length)return;  // 用 ms2 继续原来的 hasOv/防抖
- （可选）dshDiag 里 `var s=o.join('\n'); if(H.textContent!==s)H.textContent=s;` 少写一次。
**为什么安全**：__dshDiagSet 立即刷新/立即移除 HUD 的语义不变；开启时 1s 刷新不变；关闭时清 timer 且 HUD 已移除；onResume 热切换（L118/L2723）仍生效。HUD 是 fixed、pointer-events:none、自身 cssText 固定，apply 从不改它，所以 observer 忽略它不会漏玻璃化。
**判据**：diag off → 无 1000ms interval、无 #dsh-diag；__dshDiagSet(true) → HUD 立即出现、8s 8 次 interval、**genDelta 0**、无 apply timeout、TaskDuration 显著下降；__dshDiagSet(false) → HUD 立即消失、**无尾随 apply**、之后 interval 0 次；页面加载时 dshDiagOn=true（Prefs 开）→ HUD + interval 正常。

### 4.4 P1 — bwCmpFix 事件化（段1 L1262–1276、L1268 bwCmpMark）

**推荐（0 常驻定时器）**：
- 删 `setInterval(bwCmpFix,700)`（L1276）。
- bwCmpFix 第一行：`if(__bwCmpT||document.hidden)return;`（在 bwCmpBox() 之前）。
- 保留现有初始 `bwCmpFix(); setTimeout(bwCmpFix,400); setTimeout(bwCmpFix,1500);`（L1089–1092）——实测这三次足以在加载时把空草稿钳到 36px（ceMaxHeight='36px'）。
- 新增钩子：`window.__bwCmpFixTick=function(){ if(!__bwCmpT&&!document.hidden) bwCmpFix(); };`，在段2 observer 的 flush（apply 之后/之前）里调用它；以及 window resize 防抖 250ms 调用一次（段1 已有 resize 监听在 bwPanelBg 的 observer 分支里，可复用）。
- bwCmpMark（L1268）已做 `__bwCmpT=1; bwCmpFree(bwCmpBox());`；若保留任何 timer 在这里 clearInterval。
**最小改法**（若不想动 observer 接线）：保留 interval，但第一行早退 + bwCmpMark 里 clearInterval(bwCmpIv)；默认未触摸时仍每 700ms 一次（≈0.45ms/次）——不推荐作为最终态。
**为什么安全**：__bwCmpT=1 之后原 interval 本来只做 `bwCmpBox()+bwCmpFree` 空操作；用户交互（pointerdown/keydown/input 三监听都调 bwCmpMark）后 cap 已清空，不再需要任何轮询。首次加载的钳高由初始/400/1500ms 三次保证；新出现/切换会话带来的 composer 是 childList 变更，flush 钩子在 400ms 防抖内再查一次。
**判据**：idle 与触摸后均无 700ms bwCmpFix interval；加载后 ceMaxHeight='36px'；pointerdown/keydown/input 后 =''；触摸后 bwCmpFix 的 DOM API 调用 0；document.hidden 时 0；模拟切换会话（内容区重建）后新空草稿在 ≤400ms+防抖内被钳到 36px。

### 4.5 P2 — bwSess / bwQrChk（可选，不在 1.34.24 必做）

- **bwSess**：改由 MutationObserver（body subtree attributes，attributeFilter ['data-conversation-session']）触发同一读取函数 + 初始检查 + visibilitychange/pagehide/beforeunload 现有 flush。可省 2.5 次/s 唤醒与 2.3–3.1ms/20s。风险：切换会话若通过替换元素而非改属性，新元素的 attribute 出现也会触发（attributes 观察会捕获新节点属性设置）；再加一个 2s 低频兜底即可。收益很小（0.05ms/次），**可留到后续**。
- **bwQrChk**：默认 25 次/20s ≈0ms；仅 bar 隐藏时每 4 tick 干活、缓存 miss 才 2.2–2.5ms 扫全页。若要优化，可在 setBar(false) 时启动 interval、setBar(true) 时 clearInterval 并清 __bwScroller；收益是隐藏时省掉 800ms 空转与 1/4 tick 的缓存检查，风险低但收益也低。**建议保留原样**（专家也同意暂留）。

### 4.6 P2 — 全量扫描微优化（若增量推迟可先做，或与增量叠加）

- 合并 all 与 gu：只跑一次 gu 的 querySelectorAll（G 选择器），再从结果过滤掉 article/pre/code/table 得到 all（保持原文档顺序）；cbSet 也直接从 gu 结果里筛 C 选择器 + big 阈值，省掉第三次全页 qsa。每轮 qsa 5→3，profile 里 qsa 占 59.9ms/184ms，预计可省 ~20–25% 的 qsa 时间（~0.2ms/轮）。必须逐项验证 all/gu/cbSet 元素集合与顺序不变。
- 浮层交互后代计数 qsa（2 次/轮）只在 big 候选上跑；可先用 e.querySelector 看是否有 3 个交互元素？不可靠，保持现状。
- 注意：微优化不改变 O(N)，长对话仍应做增量。

### 4.7 不建议

- 不要只把 apply 丢进 requestIdleCallback/降频：只改变卡顿分布，不减总量，且会让玻璃化收敛延迟；若采用，必须保留 400ms 上限与滚动补跑。
- 不要改 alpha（0.45/0.92/0.20）、big 阈值（vw*0.5/vh*0.5）、overlay 判据、isCode 深度；不要删 hasOv/fastOv。
- 不要去掉全量兜底；不要在没有 shadow 等价验证的情况下直接上增量。

## 5. 回归判据 / 验收清单（给 t3 verifier）

> 建议 verifier 用 verify/perf-13424-bench.mjs 在优化前后各跑一次同 token/同页面，比较 JSON；下列「基线」取自本报告 run1–3。

### A. 静态/运行时闸门
- node verify/extract-injected-js.mjs --all <前缀> → 两段 SYNTAX_OK、漏收不新增（当前只漏 L1995 的 dshDiagOn 插值；assets 迁移后应消失）。
- 两段（段2 带 dshDiagOn 前缀）在 headless Edge 360×720 DPR4 evaluate：exceptionDetails null；runtimeErrors 0；页面 error/unhandledrejection 0；idle longtask 0。

### B. 功能不变量（默认页，注入后稳定态；与 §2.1 基线对比）
| 项 | 期望 |
|---|---|
| nodes | 约 1930（±个位数；新增调试节点需说明） |
| __dshApply / __abpGen / __qaCb | function；启动后 4 次（cbmDone 修后）；__qaCb 3 条、字段 cls/innerBig/cbOk/nodeSeq/isCode/isCB 齐全，__qaN 对旧元素不递增 |
| __bwDbg | 收起态 exp=0、sb=hHd-Xa_root@280；展开后 exp=1；root bg 0.45↔0.92 |
| __bwBgEl / __bwSbEl | hHd-Xa_root hHd-Xa_quietBars@280（两态都是） |
| body/html bg、veil | transparent / transparent；veil 存在且 fixed inset 0 z-index -1 |
| 玻璃化标记 | glass1=10、inlineBg=20、whyBg15=1、whyBg45=3、dshOv=0（同页同主题下；若页面内容变了记录新值并逐元素对照） |
| 空草稿 | contenteditable maxHeight=36px overflowY=hidden；pointerdown/keydown/input 后清空为 '' |
| 侧栏 | 展开/收起 __abpGen 增量 0；段1 attr observer 各 1 次（0.6–0.8ms，gbcr≈244）；bwPanelBg 生效 |
| 滚动 | 下滑 barShow(false) → 4 tick 内出现 1 次 qsa('*')、__bwScroller=hHd-Xa_scrollArea@548/712；缓存命中≈0；上滑 barShow(true) |
| 诊断 | 默认无 #dsh-diag、diagOn=false；__dshDiagSet(true) 后 HUD 存在、≤1s 刷新；false 后立即移除 |
| 会话 | saveSess 在首屏调用一次，session id 正确；切会话（如测）更新 |

### C. 性能判据（硬性/目标）
| # | 判据 | 基线 | 目标 |
|---|---|---|---|
| C1 | 增量 vs 强制全扫的逐元素等价（shadow diff） | — | **0 diff**：对 A 选择器全部元素比 __dshWhy/__dshGlass/__cbOk、内联 background-color/backdrop-filter 的 value+priority、veil 的 style、__qaCb 字段；场景：加载、8 批纯新增、移除节点、resize 360→720→360、侧栏展开/收起、菜单/浮层、diag on/off、contenteditable 增删 |
| C2 | 单批纯新增的 apply DOM 读取量（1930 节点页） | gbcr 283、gcs 388、qsa 5（全量） | 增量轮 **gbcr ≤ 60、gcs ≤ 90**（随脏集走）；window.__dshLastMode==='inc'、__dshLastDirty 记录脏元素数 |
| C3 | 4930 节点页单批增量 vs 全量 | 全量 7.8ms / gbcr 3283 / gcs 3388 | 增量轮 **≤ 2ms、gbcr ≤ 80**（不随总节点数增长）；每 ≥2s 的全扫对账除外 |
| C4 | 合成 8 批（500ms 间隔）apply 总耗时（1930 页） | 33.7–40.9 ms（8 次全量） | **≤ 15 ms**（≥55% 降幅；允许 1–2 次对账全扫） |
| C5 | 启动 apply 次数（6.5s） | 5 次（~727ms 那次是 cbmDone 白扫） | **4 次**（初始、rAF、1500、4000；无 ~700ms apply） |
| C6 | 默认 idle 20s 的 interval | bwQrChk 25 / bwSess 50 / bwCmpFix 28 / dshDiag 20；回调合计 15.2–16.2ms | **无 bwCmpFix、无 dshDiag interval**；仅 bwQrChk 25 + bwSess 50；回调合计 **≤ 4 ms/20s**；genDelta 0；longtask 0 |
| C7 | 默认 idle TaskDuration 增量 | 2.5–3.9 ms/s（同 run shimIdle 对照） | 同法重测 ≤ 1.5–2 ms/s（噪声大，以 C6 回调时长为主判据） |
| C8 | 诊断 ON 8s | 8 次 apply 29.2–35.1ms；Task 103–116ms；Recalc 160–166；genDelta 8 | **genDelta 0**（HUD 不引发 apply）；dshDiag 8 次；HUD 可见；Task 显著下降（目标 ≤50ms/8s 或较基线 −50%）；关闭后无尾随 apply、interval 0 次 |
| C9 | bwCmpFix 事件化 | idle 28 次/20s 12.1–13.1ms；触摸后 7 次/5s 1.5–1.8ms | 无 interval；空草稿仍 36px；触摸后清空且 0 次 DOM 查询；hidden 0 次 |
| C10 | 真机/模拟器 | 历史注释 450ms 量级（不可直接比） | 用既有 dsh-app-verify/geom-matrix 走一遍（10/10 或 8/8）；有条件时用 WebView 远程调试采一次 apply 时长与 gcs/gbcr 计数做相对对照 |

### D. 测量方法（给 verifier）
- node verify/perf-13424-bench.mjs <token> --out <json> --label before|after（脚本会在同目录找不到 inject.2/5.js 时自动调 verify/extract-injected-js.mjs --all 到临时前缀；也可 --jsdir 指向预先抽好的目录）。
- 关键 JSON 字段：phases.startup.snap.genLog；phases.idle.{genDelta,snap.intervals,snap.observers,snap.pageMO,metrics}；phases.diagOn.{genDelta,snap,metrics}；phases.diagOffAfter；phases.cmpAfterTouch；phases.qrChk；phases.expand/collapse；phases.synth；phases.scale；phases.profileLoop；stateBase/finalState。
- 需在优化后新增/保留的可观测字段：window.__dshLastMode（'full'|'inc'）、__dshLastDirty、__dshApplyFull、__dshLastFullAt、__bwCmpFixTick。若字段缺失，C2/C3 用 shim 的 per-apply API 计数从 bench 的 timeouts(name=apply) 里读。

## 6. 风险与边界

1. **headless 桌面 ≠ 手机**：本次绝对值（apply 1.7ms、4 interval 0.8ms/s）远小于仓库历史真机/模拟器注释（apply 450ms 量级）；优化收益在手机上通常被 CPU/WebView 放大，但**最终必须真机/模拟器验收**（至少既有 verify 流程 + 一次真机滑动/展开体验）。判据 C2–C9 的计数是设备无关的，优先用计数。
2. **页面是空会话主页**（1925 节点、283 个 gu 元素、3 个 qa 候选）：长对话/代码块/文档预览面板的节点数更高（历史 1237 候选），全量 apply 更贵、增量收益更大；但本次未打开长对话（避免动用户会话状态），请 verifier/真机补一档长对话对照。
3. **shim 开销**：包了 DOM API/定时器/MutationObserver；控制组显示 +0.2–0.5ms/s；直接 apply 时间含包装器（约 0.1–0.2ms），120 连调均值 1.54ms 与直接中位 1.7ms 互相印证。生产代码无 shim。
4. **仪器改变时序**：setTimeout/setInterval 包装多一层调用；未改变回调顺序/延迟（返回原生 id，clearTimeout/clearInterval 直通）。diagOn 的 8 次 apply 也通过原生防抖触发，计数可信。
5. **token / 页面漂移**：token 从 web.log 现取；3 次运行页面节点 1925/1926/1930 略有浮动（会话列表等），所以判据用同页前后对比而不是绝对值。测量期间页面 0 mutation（pageMO 0），无流式输出干扰。
6. **段2 无顶层幂等闸门**（顺带发现）：段2 IIFE 只在滚动监听处用 __dshScrollT 防重；apply/observer/timeout/interval 没有整体 guard。若 onPageFinished 对同一文档触发两次，会注册第二套 observer/interval（每 tick 双份）。段1 有 `if(document.getElementById('bw-narrow-fix'))return;`。建议 1.34.24 顺手在段2开头加 `if(window.__dshGlassInit)return;window.__dshGlassInit=1;`（或 assets 加载器保证每文档一次）。不影响本次单次注入数字，但属性能/正确性隐患。
7. **assets 迁移（t4）**：迁移后 extract-injected-js 输出/行号会变；本报告的 Kotlin 行号只对 1.34.23 有效。设计以函数名/锚点为准。@@DSH_DIAG_ON@@ 占位符在 glass.js 的 L1995 位置；测量脚本的 `var dshDiagOn=false;` 前缀在 assets 迁移后应由资产本身提供，bench 需相应改为不再手加（否则重复 var 无害但不必要）。
8. **cbmDone 改认 expando** 依赖 isCbm 分支先跑过；若首轮 apply 因页面无 contenteditable 未设置 bg15，cbmDone 仍 false → 保留原补扫；若 contenteditable 晚到，补扫逻辑照旧（一次 700ms）。无功能风险。
9. **bwCmpFix 事件化** 的风险是「无任何 DOM 变更但高度自己变」的极端情况（字体加载、CSS 动画）；用初始 0/400/1500ms + resize 钩子 + 2s 对账（或保留 2s 低频兜底）覆盖；若真机发现空草稿偶发变高，再补一个 visibilitychange/resize 触发。

## 7. 复现与产物

- 抽 JS：在仓库根运行 `node verify/extract-injected-js.mjs --all C:\Users\<user>\Desktop\test\261222-dsh-push-perf\inject`（本报告所用 inject.2.js / inject.5.js 即来自此；与审计目录的副本 sha 一致）。
- token：读 C:\Users\<user>\.dsh\web.log 最后一条 `dsh web:` 行的 token 参数。
- 跑基线：`node verify/perf-13424-bench.mjs <token> --out C:\Users\<user>\Desktop\test\261222-dsh-push-perf\perf-13424-runN.json --label runN`（约 110s；默认还会做 activity/scale；--activity 0 可跳过；--idle-ms 20000 可调；--jsdir 可指定已抽好的 JS 目录）。
- helper 补测：`node verify/perf-13424-helpers.mjs <token>`（读取 perf-13424-helper-docFrame.js / perf-13424-helper-apngFix.js；约 45s；输出 perf-13424-helpers.json）。
- 原始产物（scratch，不进仓库）：perf-13424-run1/2/3.json、perf-13424-run4-verify.json、perf-13424-run2/3-cpu-direct.json、perf-13424-helpers.json、inject.*.js、inject.*.pretty.js、edge-profile*。
- 仓库新增：verify/PERF-13424-BASELINE.md（本文件）、verify/perf-13424-bench.mjs、verify/perf-13424-shim.js、verify/perf-13424-helpers.mjs、verify/perf-13424-helper-docFrame.js、verify/perf-13424-helper-apngFix.js。
- 附：本次 HEAD 下 extractor 输出——段1 L631–1277（350 行，22,554 B，SYNTAX_OK）；段2 L1304–2022（273 行，11,883 B，SYNTAX_OK，漏收 1 行 L1995 的 dshDiagOn 拼接）。
