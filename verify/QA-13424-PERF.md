# QA-13424-PERF — 注入层性能优化独立验收（t3，1.34.24）

- 任务：t3 [verify-perf]；执行：verifier（attempt 1，attempt_id 002d816d-631a-45aa-9931-93c24c5a9bb9）。
- 仓库：E:\work\work_dsh\dsh-push，HEAD d25f840（1.34.23 / 183）+ 工作区改动：**仅** android-app/app/src/main/java/xyz/cpyh/dshpush/WebActivity.kt（+73/−113，2733 行）；另有 t1 的 verify/PERF-13424-BASELINE.md 与 verify/perf-13424-* 脚本（本次未动）。
- 被验对象：t2 的 WebActivity.kt 改动（apply 增量脏扫 + bwCmpFix/dshDiag 定时器事件化 + cbmDone 谓词 + 段2 幂等闸）。
- 方法：全部测量由本人独立重跑（不复用 t2 的 after 结果）；基线取自 verify/PERF-13424-BASELINE.md（run1–4）与 perf-13424-run4-verify.json。
- 原始产物：C:\Users\<user>\Desktop\test\261222-dsh-push-perf\qa-13424\（§8）。

## 0. 结论

**PASS** — t3 的 4 项验收全部通过：

1. 语法闸：两段 SYNTAX_OK（漏收 1 行 = 既有 DiagPrefs 插值，基线同样漏）。
2. headless Edge 360×720（DSH 0.3.0-rc.4）：注入 exceptionDetails=null；__dshApply=function、bodyBg=transparent；侧栏展开 0.92/zauto ↔ 收起 0.45/z90/x=-280；__bwDbg `sb=hHd-Xa_root hHd-Xa@280`；Runtime.exceptionThrown=0。
3. 对基线：全量 apply 单次 1.7–1.8ms vs 1.6–1.7ms（持平；每次 gcs 388→369）；启动 apply 5→4；idle 20s interval 回调合计 16.4→2.5/3.0ms（−85%/−82%）；diagOn 8s apply 8→0 次、Task 115.3→40.2/40.6ms；8 批合成 39.0→15.2/15.8ms（−61%/−59.5%）。
4. 无大范围行为变化：状态不变量逐项同基线（glass1 10 / inlineBg 20 / whyBg15 1 / whyBg45 3 / qaCb 3 / bwDbg / rootBg 0.45↔0.92）；增量 vs 强制全扫 shadow diff 3 场景 **0 diff**；同一侧栏探针换基线 JS 复跑逐项一致（连 gen 5→7、glass1 10→14 都一致）；diff 仅 WebActivity.kt 的注入 JS。

⚠️ 另发现 **1 条非阻塞性能回退 F1**：在「距上次全扫 <2s 时一次性纯新增很多节点」的场景，增量路径比全量更慢（3000 节点：65.9–66.9ms vs 全量 7.2–7.9ms，约 8–9 倍；api qsa 6000 次）。它不属 t3 四项验收的失败项（基线 §5 的 C1–C10 也未列该场景），本报告不因此判 FAIL；但这是真实回退，**建议 captain 决定是否在发布前让 developer 加一条 bulk 回退护栏**（§7 F1）。另有 C4 边界（15.2/15.8 vs 目标 ≤15ms）等 3 条低优先备注。

## 1. 环境与测量条件

| 项 | 值 |
|---|---|
| 仓库 / 基线 | E:\work\work_dsh\dsh-push，HEAD d25f840f59db5b799ad935eeb118c38d44a5fdb8；git status：仅 WebActivity.kt modified |
| 宿主 | DSH Web 0.3.0-rc.4（C:\Users\<user>\dsh-npm-0.3.0-rc.4\package.json → @deepseek-ai/dsh 0.3.0-rc.4；PID 9944 监听 127.0.0.1:3081），token 现取 ~/.dsh/web.log 最后一条 `dsh web:` 行（报告不落 token） |
| 浏览器 | C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe，`--headless=new --disable-gpu --window-size=400,900 --disable-background-timer-throttling --disable-renderer-backgrounding --disable-backgrounding-occluded-windows`，独立 user-data-dir |
| 视口 | Emulation.setDeviceMetricsOverride 360×720，DPR 4，mobile:true |
| 被注入 JS | `node verify/extract-injected-js.mjs --all <qa-13424>\inject`：段1 350 行 22,878 字符（文件 22,932 B，sha256 前 16 位 097b1f4df980ff31）；段2 227 行 19,978 字符/B（sha256 前 16 位 9d1af564a12c61c8） |
| 段2 前缀 | extractor 漏收 L1955 的 `"var dshDiagOn=" + DiagPrefs.on(this@WebActivity) + ";"`；按真实 App 默认（DiagPrefs 默认 false）在段2前补 `var dshDiagOn=false;`（与基线同法） |
| 页面 | 空会话主页（本次 stateBase nodes 1925（after2）/1931（after1，页面漂移 +6）→ 注入后 1930/1936；与基线 run4 的 1925→1930 同构） |
| 桥 | headless 页面注入前 stub `window.bwNative={barShow,saveSess}`（与基线同法）；注入前装 verify/perf-13424-shim.js 仪器 |
| 运行 | `perf-13424-bench.mjs`（同基线 run4 脚本）跑 2 次（qa-after1 / qa-after2）；另写 4 个专项探针：qa-sidebar / qa-sidebar-baseline / qa-incremental / qa-bulk（全部在 qa-13424\） |

## 2. 语法闸（t3 第 1 项）

命令：`node verify/extract-injected-js.mjs --all C:\Users\<user>\Desktop\test\261222-dsh-push-perf\qa-13424\inject`，exit 0：

```
段 1 L631-1277  收进 350 行  漏收 0  JS 22878 字节  SYNTAX_OK
段 2 L1304-1982  收进 227 行  漏收 1  JS 19978 字节  SYNTAX_OK
   漏 L1955: "var dshDiagOn=" + DiagPrefs.on(this@WebActivity) + ";" +
共 2 段内联注入 JS，语法错 0 段
```

- 基线：段1 350 行 22,554 B；段2 273 行 11,883 B；漏 1 行（L1995 的同一处 DiagPrefs 插值）。→ 段2 收进行数 273→227（实现把多行拼成更长的单行），字节 19,978，漏收不新增。
- 两段在 headless Edge 里 evaluate 均 exceptionDetails=null（§3）。

## 3. headless Edge 360×720 功能验收（t3 第 2 项）

脚本 qa-sidebar.mjs（结果 qa-sidebar-result.json；截图 qa-after-inject.png / qa-after-expand.png / qa-after-collapse.png）。时序：navigate → ready+1.5s → 注入段1+段2（带 dshDiagOn 前缀）→ 2s → 读状态 → 点「打开侧边栏」→ 2s → 读 → 点「收起侧边栏」→ 2s → 读 → 重注入一次。

| 检查 | 期望 | 实测（after） | 基线同脚本复跑 |
|---|---|---|---|
| 注入 exceptionDetails | null | 段1 null / 段2 null | null / null |
| typeof __dshApply | function | function | function |
| bodyBg / htmlBg | transparent | rgba(0, 0, 0, 0) / rgba(0, 0, 0, 0) | 同 |
| veil / diag | true / false | true / false | 同 |
| __bwDbg（收起态） | sb=hHd-Xa_root@280, exp=0 | `pre=pI_x6G sb=hHd-Xa_root hHd-Xa@280 exp=0 pinned=0 vw=360 narrow=0` | 同 |
| 收起态 root bg / rightbarCol z | 0.45 / 90 | rgba(27,27,28,0.45) / 90 | 同 |
| 收起态 sidebar x / w | −280 / 280 | −280 / 280 | 同 |
| 点「打开侧边栏」→ exp / root bg / rightbarCol z | 1 / 0.92 / auto | 1 / rgba(27,27,28,0.92) / auto | 同 |
| 点「收起侧边栏」→ exp / root bg / z / x | 0 / 0.45 / 90 / −280 | 0 / 0.45 / 90 / −280 | 同 |
| Runtime.exceptionThrown | 0 | [] | [] |
| 新增可观测字段 | — | __dshApplyFull/__dshApplyInc/__dshFlushDirty/__bwCmpFixTick 都是 function；__dshGlassInit=1 | 基线为 undefined |
| 重注入两段 | 无异常、不重复生效 | 无异常；gen 7→7（幂等闸生效） | 基线无闸，gen 7→7（此探针重注入时也未见变化） |
| 展开/收起期间的 gen / glass1 / whyBg45 / qaCb | — | 5→7 / 10→14 / 3→4 / 3→10 | **完全相同**（5→7 / 10→14 / 3→4 / 3→10） |

说明：这个「刚加载就点侧栏」的探针里，展开时页面会补渲染侧栏内容 → 触发一次 apply（gen 5→7，glass1 10→14）。换基线 JS 在同一时序复跑结果逐项一致 ⇒ 是页面自身的渲染节奏，不是本次改动引入。等页面稳定后的 bench expand 阶段：genDelta=0（基线 run4 也是 0）。

## 4. 性能对照（t3 第 3 项）

脚本：`node verify/perf-13424-bench.mjs <token> --jsdir <qa-13424> --out <qa-13424>\perf-after-qa1.json --label qa-after1`（qa2 同）。每轮 ~114s。基线列 = perf-13424-run4-verify.json（同一脚本、同一视口；括号内为报告 run1–3 范围）。

### 4.1 总表（基线 run4 → after1 / after2）

| 指标 | 基线 run4（run1–3 范围） | after1 | after2 | 判定 |
|---|---|---|---|---|
| 启动 6.5s 内 apply 时刻 ms | 5 次：10.2, 28, 728.6, 1517.6, 4028.1 | **4 次**：10.8, 34.2, 1519.4, 4029.7 | **4 次**：10.6, 31.8, 1521.9, 4029.8 | C5 ✅（~700ms cbmDone 白扫消失） |
| 启动 Task / Script / Recalc | 131.7 / 24.7 / 123 | 129.4 / 17.3 / 96 | 144.5 / 19.8 / 93 | Task 持平，Script/Recalc 降 |
| idle 20s interval 回调 | bwQrChk 25/0.3ms、bwSess 50/2.9、**bwCmpFix 28/13.0**、**dshDiag 20/0.2** = 16.4ms | **bwQrChk 25/0 + bwSess 50/2.5 = 2.5ms** | **bwQrChk 25/0 + bwSess 50/3.0 = 3.0ms** | C6 ✅（−85% / −82%） |
| idle genDelta / 段2 observer / pageMO / longtask | 0 / 0 / 0 / 0 | 0 / 0 / 0 / 0 | 0 / 0 / 0 / 0 | 无退化 |
| idle TaskDuration ms/20s | 136.1（shimIdle 20.9/10s → +4.7ms/s） | 55.0（shimIdle 该轮异常 103.9/10s，见下） | 61.1（shimIdle 28.2/10s → **+0.24ms/s**） | C7 ✅（基线报告 +2.5–3.9ms/s） |
| 直接 apply ×10 中位（范围） | 1.6（1.5–2.0） | 1.8（1.7–2.1） | 1.7（1.5–2.3） | 持平（噪声内） |
| 直接 apply 每次 API 计数 | gcs 388、gbcr 283、qsa 5、qs 1、getAttr 116、setProp 21、rmProp 6、gebi 1 | **gcs 369**，其余同 | **gcs 369**，其余同 | 少 19 次 gcs（csE 复用） |
| 120 连调直接 apply 均 ms | 1.546（185.5ms） | 1.561（187.3ms） | 1.668（200.1ms） | 持平~+8%（见备注） |
| 8 批合成新增 flush/apply 合计 | apply 8 次 **39.0ms**（max 6.8；gcs 3140 / gbcr 2300 / qsa 40 / getAttr 964 / setProp 168 / rmProp 48） | flushDirty 8 次 **15.2ms**（max 6.5；gcs 756 / gbcr 578 / qsa 22 / getAttr 244 / setProp 54 / rmProp 12） | 8 次 **15.8ms**（max 6.9；同 api） | C4 边界（−61% / −59.5%，目标 ≤15） |
| 合成 observer（8 次） | 11.9ms | 12.6ms | 12.1ms | 持平 |
| diagOn 8s：genDelta | 8 | **0** | **0** | C8 ✅ |
| diagOn 8s：Task / Script / Recalc | 115.3 / 38.6 / 166 | **40.2 / 5.9 / 34** | **40.6 / 5.6 / 34** | C8 ✅（Task −65%，≤50 目标） |
| diagOn 8s：dshDiag interval | 8 次 3.9ms | 8 次 4.6ms | 8 次 4.6ms | HUD 仍 ≤1s 刷新 |
| diagOn 8s：observer | 8 次 0.1ms（HUD 自激） | 0 | 0 | ✅ |
| diagOff 后 2s：genDelta / dshDiag interval | +1 尾随 apply / 仍 2 次 | **0 / 0 次** | **0 / 0 次** | C8 ✅ |
| 触摸 composer 后 5s | bwCmpFix 7/1.4ms、dshDiag 5 次 | 仅 bwQrChk 7 + bwSess 13 | 仅 bwQrChk 6 + bwSess 12 | C9 ✅（无 bwCmpFix/dshDiag） |
| pointerdown 后 contenteditable maxHeight / overflowY | '' / '' | '' / '' | '' / '' | 与基线同（bwCmpMark 立即释放） |
| 空草稿钳高（启动态） | 36px / hidden | 36px / hidden | 36px / hidden | C9 ✅ |
| qrChk 隐藏分支（缓存 miss） | 5 次 2.2ms，qsa('*') 1 | 5 次 2.7ms，qsa 1 | 5 次 2.4ms，qsa 1 | 持平 |
| qrChk 强制 miss | 5 次 2.4ms | 5 次 2.1ms | 5 次 0.7ms | 持平 |
| 侧栏展开/收起 genDelta | 0 / 0 | 0 / 0 | 0 / 0 | 与基线同 |
| 侧栏 attr observer 1 次 | 1.8ms（gbcr 244） | 0.8ms（gbcr 244） | 0.7ms（gbcr 244） | 同量级 |
| 放大到 4930 节点直接 apply ×5 | 7.2, 7.3, 17.4, 7.6, 7.7（gcs 3388 / gbcr 3283） | 7.8, 7.3, 7.4, 7.4, 7.4（gcs 3369） | 8.6, 7.8, 7.7, 7.5, 7.7（gcs 3369） | 持平 |
| Runtime.exceptionThrown / 注入异常 | 0 / null | 0 / null | 0 / null | ✅ |

说明：after1 的 shimIdle 窗口 TaskDuration 103.9ms/10s（Script 77.8ms）是离群点：同轮 preIdle 27.4ms/10s、idle 55.0ms/20s；after2 同一窗口 28.2ms/10s。该窗口尚未注入任何代码，只能是页面自身活动 → C7 以 after2 的 shimIdle 对照为准（+0.24ms/s）。

### 4.2 8 批合成的结构（证明是 2 次对账全扫 + 6 次增量）

- after1 genLog（ms）：416.4, 913, 1438.7, 1934.9, 2460.6, 2957.3, 3468.5, 3978.1；after2：403.9, 930.9, 1440.7, 1937.2, 2448.2, 2973.4, 3485.1, 3995.6。
- 第 1 批（距上次全扫 >2s）与第 5 批（距第 1 批 2044ms >2s）走全量；其余 6 批走增量。
- 8 次 flushDirty 的 API 合计反推：2×全量（gcs≈369、gbcr 283、getAttr 116、qsa 5、setProp 21） + 6×增量（每次 gcs 3、gbcr 2、qsa 2、getAttr 2、setProp 2）≈ 观测值 756 / 578 / 22 / 244 / 54。max 6.5–6.9ms 就是那两次全扫。

### 4.3 CPU profile（120 连调，200µs 采样）

- 基线 run4：apply 自身 67.6ms、qsa 59.9、gbcr 16.7、GC 7.9。
- after1：processEl 71.2、qsa 57.2、gbcr 13.7、apply 12.4、gcs 6.6、GC 5.4。
（after2 同构：processEl 71.1、qsa 52.7、gbcr 23.5、apply 14.0、gcs 8.1。）→ 全量 apply 的成本结构未变，无新热点。

## 5. 增量路径专项（qa-incremental-result.json、qa-bulk-result.json）

探针：shim + 注入 → 等 6.5s → 用「追加一个合成节点」触发 observer → 读 __dshLastMode / __dshLastDirty / shim 的 flushDirty 记录 / genLog；每步后与 `window.__dshApply()`（强制全扫）做逐元素 shadow diff。

| 场景 | 结果 | 数字 |
|---|---|---|
| 纯新增小节点（距上次全扫 <2s） | lastMode **inc**，lastDirty 1，incSeq 1 | flushDirty 1 次 **1.1ms**；api setProp 2 / **gcs 2** / qsa 2 / **gbcr 1** / getAttr 1 / gebi 1 → **C2 ✅**（gbcr ≤60、gcs ≤90） |
| ↑ 之后 vs 强制全扫 shadow diff | **0 diff** | 284 个主选择器元素 × (__dshWhy/__dshGlass/__cbOk/background-color+priority/backdrop-filter+priority/-webkit-backdrop-filter/max-height/overflow-y) + veil cssText + __qaCb 字段；sigEqual=true，veilEqual=true，qaEqual=true |
| 新增到 big 祖先（centerCol）内 | lastMode inc，lastDirty 5 | 0.7ms；gcs 20 / gbcr 5 / qsa 2 / setProp 4；shadow diff **0** |
| 新增一个 big 元素（200×400，>50%×50%） | bigNew 护栏 → lastMode **full**（gen +2：apply + 候选 rAF 复核） | shadow diff **0**；big 14→15、cbSet 27→28 |
| 删除节点 | lastMode **full** | flushDirty 3.4ms；gcs 372 / gbcr 285 |
| 4930 节点页 + 小新增（先 __dshApply 刷新 lastFullAt） | lastMode **inc**，lastDirty 1 | flushDirty **1.0ms**；gcs 2 / **gbcr 1** / qsa 2 → **C3 ✅** |
| resize 720×720 后新增 | lastMode **full**（vw 变化 → 全扫） | 5.7ms；gcs 372 / gbcr 285 |
| 回到 360×720 后新增 | lastMode **full** | 5.6ms；gcs 373 / gbcr 286 |
| **一次性新增 3000 个普通 div（距上次全扫 <2s）** | lastMode **inc**，lastDirty 3000 | **66.9 / 65.9 / 63.9ms**（三次）；gcs 3001 / gbcr 3000 / **qsa 6000** / getAttr 3000；同一 DOM 直接全量 apply 只要 **7.2–7.9ms** → ⚠️ **F1** |
| 一次性新增 100 个 div | inc，lastDirty 100 | 1.4ms；gcs 101 / gbcr 100 / qsa 200 |
| 删除 3000 个 div | lastMode full | 6.0ms；gcs 371 / gbcr 284 |
| 探针全程 exceptionThrown | 0 | — |

## 6. 判据对照（verify/PERF-13424-BASELINE.md §5）

| # | 判据 | 结果 | 证据 |
|---|---|---|---|
| C1 | 增量 vs 强制全扫 shadow diff 0 | **部分通过**（3 场景 0 diff） | §5：纯新增 / big 祖先 / big 新增；未跑：菜单浮层、diag on/off 的逐元素 diff、contenteditable 增删 |
| C2 | 增量轮 gbcr ≤60、gcs ≤90；__dshLastMode='inc'、__dshLastDirty 有值 | **PASS** | gbcr 1、gcs 2、lastDirty 1 |
| C3 | 4930 节点页增量 ≤2ms、gbcr ≤80 | **PASS**（基线口径：单批小新增） | 1.0ms、gbcr 1；⚠️ 但大批量新增见 F1 |
| C4 | 8 批合成 ≤15ms（≥55% 降幅，允许 1–2 次对账全扫） | **边界**：15.2 / 15.8ms | 较基线 run4 39.0ms −61% / −59.5%；距 ≤15 目标 +0.2 / +0.8ms（噪声量级）；2 次全扫 6.5–6.9ms 是主因 |
| C5 | 启动 4 次 apply | **PASS** | 4 次，无 ~700ms |
| C6 | 默认 idle 仅 bwQrChk 25 + bwSess 50；回调 ≤4ms/20s | **PASS** | 2.5 / 3.0ms；genDelta 0；longtask 0 |
| C7 | idle TaskDuration 增量 ≤1.5–2ms/s | **PASS** | after2：3.05−2.82 = **+0.24ms/s**（基线 +2.5–4.7） |
| C8 | diagOn genDelta 0；dshDiag 8 次；HUD 可见；Task ≤50ms/8s；关闭后无尾随、interval 0 | **PASS** | genDelta 0；8 次 4.6ms；Task 40.2/40.6ms；Recalc 34；off 后 gen 0、dshDiag 0 次 |
| C9 | bwCmpFix 无 interval；空草稿 36px；触摸后释放；hidden 0 | **PASS**（idle/touch） | idle 无 bwCmpFix；启动 ceMaxHeight 36px；pointerdown 后 ''；5s 窗口无 bwCmpFix |
| C10 | 真机/模拟器 | **未执行** | 本轮只做 headless Edge；无模拟器/真机 |

## 7. 发现 / 备注

### F1（中，非阻塞）— 一次性大批量纯新增走增量路径反而比全量慢 8–9 倍

- 复现：qa-incremental.mjs 的 inflate 步 与 qa-bulk.mjs：在距上次全扫 <2s 的窗口内，`document.body.appendChild(fragment)` 一次加 3000 个 `div`（40×10，透明）→ observer 累积 3000 roots → flushDirty 选增量 → `applyIncremental`。
- 数字：flushDirty 回调 **63.9 / 65.9 / 66.9ms**（3 次），api **qsa 6000**（addDirty 循环 + roots 循环各 `rt.querySelectorAll(GSEL)` 一次）、gcs 3001、gbcr 3000、getAttr 3000；同一 4930 节点 DOM 上直接 `window.__dshApply()` 全量 **7.2 / 7.9 / 7.8ms**（gcs 3369、gbcr 3283、qsa 5）。增量 100 节点 1.4ms（与全量 ~1.6ms 持平），3000 节点就是 8–9 倍。
- 机制：增量路径对每个 root 单独 querySelectorAll（2 次/root）+ dirtyEls 用 compareDocumentPosition 排序（3000 元素 O(n log n)），而全量是 1 次 bulk qsa；逐元素成本 ~22µs vs 全量 ~1.6µs。
- 影响面：只在「距上次全扫 <2s 且纯新增（无 removedNodes、无新 big 元素）」时发生。流式小增量、删节点、切会话（有 removed）、新 big 元素都走全量或小增量，无影响。长会话里一次渲染几百~几千节点的大块内容时可能撞到。
- **建议修复（若 captain 决定修）**：在 flushDirty 选路处加 bulk 护栏——例如 `roots` 的元素总数 > 200（或 > 页面节点数的 ~10%）就直接 `apply()`；或把 addDirty/roots 的逐 root `querySelectorAll` 改成一次 bulk 收集 + `__dshNewGen===gen` 过滤，并去掉大集合上的 compareDocumentPosition 排序。改完重跑 qa-bulk.mjs + bench 即可（~3 分钟）。

### F2（低）— C4 略超目标

- 15.2 / 15.8ms vs 目标 ≤15ms（差 0.2–0.8ms，属噪声量级）；较同基线 run4 39.0ms −61% / −59.5%。2 次 2s 对账全扫（6.5–6.9ms）是主因，属设计允许的 1–2 次全扫。若要压到 ≤15 以内，可考虑把对账全扫放到空闲或降低频率（不建议为 0.2ms 改）。

### F3（低）— updVeil 的「同桶不重写」实际不生效（不是回退）

- `if(window.__dshVeilBg!==vb||v.style.cssText.indexOf(vb)<0)`：vb 无空格（`rgba(18,24,40,0.45)`），CSSOM 的 cssText 带空格（`rgba(18, 24, 40, 0.45)`）→ indexOf 恒 <0 → 每轮仍重写 cssText（与旧代码一致，没省到）。实测 veil cssText 序列化即带空格。

### F4（低，残余风险）— bwCmpFix 事件化后的覆盖缺口（未实测）

- 旧代码 700ms interval 在 `__bwCmpT` 置位后仍会 `bwCmpFree`；新代码 `if(__bwCmpT||document.hidden)return;`，靠 bwCmpMark 自己 free。初始 0/400/1500ms 定时器 + resize(250ms 防抖) + visibilitychange + 观察器 docmp（新增节点匹配 contenteditable/_card/composer 或含 contenteditable）触发 `__bwCmpFixTick`。
- 缺口：SPA 内切会话时若只是复用同一 contenteditable 并改文字（无新增元素、无 docmp），且该会话草稿是纯空白（多行）→ 不会触发 tick → 卡片可能保持撑高。基线有 700ms interval 会兜住。未实测（需切会话，未动用户状态）。建议真机/模拟器验收时补一档「切到有空白草稿的会话」。

### F5（信息）— 两个死标志

- `window.__dshForceFull` 只被清零/读取、无人置 1；`window.__dshNeedFull` 只被置 1/清零、无人读。无功能影响（wch 分支已有 setTimeout(apply,0)）。

### 其他观察

- after2 的 120 连调均值 1.668ms vs 基线 1.546ms（+8%），after1 1.561（+1%）；直接 ×10 中位 1.8 / 1.7 vs 1.6。全量 apply 经 processEl 拆分后多一层函数调用，属噪声~小开销，量级不变。
- startup TaskDuration after2 144.5ms 比基线 131.7ms 高 ~10%（after1 129.4 持平）；Script 24.7→17.3/19.8、Recalc 123→96/93 均下降 → 噪声。
- 段2 幂等闸 `window.__dshGlassInit`：重注入两段后 gen 不变（7→7）、无异常。

## 8. 复现与产物（C:\Users\<user>\Desktop\test\261222-dsh-push-perf\qa-13424\）

```
# 语法闸 + 抽 JS
cd E:\work\work_dsh\dsh-push
node verify/extract-injected-js.mjs --all C:\Users\<user>\Desktop\test\261222-dsh-push-perf\qa-13424\inject
# 性能对照（每次 ~114s；token 取 ~/.dsh/web.log 最后一条 dsh web: 行的 token）
node verify/perf-13424-bench.mjs <token> --jsdir C:\Users\<user>\Desktop\test\261222-dsh-push-perf\qa-13424 --out ...\qa-13424\perf-after-qa1.json --label qa-after1
node verify/perf-13424-bench.mjs <token> --jsdir ...\qa-13424 --out ...\qa-13424\perf-after-qa2.json --label qa-after2
# 专项探针（各自起独立 headless Edge 端口 9347/9350/9348/9349）
node ...\qa-13424\qa-sidebar.mjs <token>            # → qa-sidebar-result.json + 3 png
node ...\qa-13424\qa-sidebar-baseline.mjs <token>   # 基线 JS 同时序对照 → qa-sidebar-baseline-result.json
node ...\qa-13424\qa-incremental.mjs <token>        # → qa-incremental-result.json
node ...\qa-13424\qa-bulk.mjs <token>               # → qa-bulk-result.json
```

产物：
- perf-after-qa1.json / perf-after-qa2.json（+ 各自 -cpu-direct.json）— bench 全量结果
- qa-sidebar-result.json / qa-sidebar-baseline-result.json / qa-after-{inject,expand,collapse}.png — 侧栏功能验收
- qa-incremental-result.json — 增量路径 + shadow diff + C2/C3
- qa-bulk-result.json — F1 bulk 复测
- inject.2.js / inject.5.js — 本次抽出的注入 JS（sha 见 §1）
- qa-sidebar.mjs / qa-sidebar-baseline.mjs / qa-incremental.mjs / qa-bulk.mjs — 探针源码
- 基线原始数据仍在 C:\Users\<user>\Desktop\test\261222-dsh-push-perf\perf-13424-run{1,2,3,4-verify}.json

仓库内本次只新增本文件 verify/QA-13424-PERF.md（未改任何代码）。
