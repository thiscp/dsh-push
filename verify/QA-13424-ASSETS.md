# QA-13424-ASSETS — 注入 JS → assets 迁移独立验收（t5，1.34.24）

- 任务：t5 [verify-assets]；执行：verifier（attempt 1，attempt_id abeb01a5-3345-482b-ab28-7a7a393d21e3）。
- 仓库：E:\work\work_dsh\dsh-push，HEAD d25f840（1.34.23 / 183）+ 工作区改动：WebActivity.kt、verify/extract-injected-js.mjs、新目录 android-app/app/src/main/assets/（inject_narrow.js / inject_glass.js）；另有 t1/t3 的 verify 产物（未动）。
- 被验对象：t4 的 JS→assets 迁移 + F1 bulk 护栏（dshBulk）。
- 原始产物：C:\Users\<user>\Desktop\test\261222-dsh-push-perf\qa-assets\（§7）。基线/对照：t3 的 verify/QA-13424-PERF.md + qa-13424 结果、1.34.23 的 perf-13424-run4-verify.json。

## 0. 结论

**PASS** — t5 的 4 项验收 + captain 追加的 F1 复验全部通过：

1. assets 两个 JS 存在；改后的 `extract-injected-js.mjs --all <前缀>` exit 0：两段 SYNTAX_OK（玻璃资产占位符 __DSH_DIAG_ON__ ×1，false/true 双态都编译通过）；无参 stdout 逐字 === inject_narrow.js（geom-matrix HOT 兼容）；`--out` 亦写 narrow。
2. WebActivity.kt 巨型 JS 字面量已消失：222,079 B → 83,674 B（−138,405 B），最大行 152 字符，>300 字符的行 0 条；两个 evaluateJavascript 调用点只剩 `assetJs("inject_narrow.js")` 与 `assetJs("inject_glass.js").replace("__DSH_DIAG_ON__", …true/false)`；diff 仅 +14/−1372（assetJs 缓存助手 + 两处调用 + 注释）。
3. headless Edge 360×720 / DSH 0.3.0-rc.4 用 assets JS（占位符→false）复跑：注入 exceptionDetails=null；bodyBg transparent；展开 root bg 0.92 / rightbarCol z=auto / exp=1；收起 0.45 / z=90 / x=−280 / exp=0；__bwDbg sb=hHd-Xa_root hHd-Xa@280；Runtime.exceptionThrown=0；glass1 10→14→14、whyBg15 1、whyBg45 3→4→4、qaCb 3→10→10、abpGen 5→7→7 与 t3 的迁移前探针/基线探针逐项一致。
4. 内容等价：inject_narrow.js 与 t3 验收过的窄屏段**逐字节相同**（sha256 097b1f4d…，22,932 B）；inject_glass.js（占位符→false）去掉 F1 的 2 段插入（dshBulk 定义 210 字符 + 护栏 91 字符）后 === t3 验收过的玻璃段 19,978 字符，只多出 `var dshDiagOn=false;`（20 字符，位于原 Kotlin DiagPrefs 插值位、旧 extractor 漏收的那一行）；true 态只差该词一处。
5. **F1 复验通过**：<2s 窗口一次性纯新增 3000 节点 → lastMode **full**、lastDirty 0、qsa **5**（不再 6000）、gcs 3369 / gbcr 3283 / getAttr 3116（= 全量 profile）、耗时 **24.6–29.9ms**（dirty layout；修复前 65.9–66.9ms）；小增量不受影响（inc 1.0ms / gbcr 1 / gcs 2）。

## 1. 资产与语法闸（t5 第 1 项）

| 资产 | 字节 | 字符 | 行 | sha256 | 占位符 |
|---|---|---|---|---|---|
| android-app/app/src/main/assets/inject_narrow.js | 22,932 | 22,878 | 1 | 097b1f4df980ff31da7fde99b0dc06cf9f2c31368aa8350991c2c176641be07b | 0 |
| android-app/app/src/main/assets/inject_glass.js | 20,309 | 20,309 | 1 | 0da1f3e27f1d49bd98494c92e6769c36ad3e8a95515b5e0287f27123f1fc0559 | **1**（`var dshDiagOn=__DSH_DIAG_ON__;`） |

`node verify/extract-injected-js.mjs --all C:\Users\<user>\Desktop\test\261222-dsh-push-perf\qa-assets\ext` → **exit 0**：

```
段 1 assets/inject_narrow.js  1 行  JS 22878 字节  SYNTAX_OK
段 2 assets/inject_glass.js  1 行  JS 20299 字节（占位符 __DSH_DIAG_ON__ ×1→false/true）  SYNTAX_OK
共 2 段资产注入 JS，语法错 0 段
```

- 写出 ext.2.js 22,932 B（sha 097b1f4d…，= inject_narrow.js）与 ext.5.js 20,299 B（sha 5549dac322d87fec，= glass 占位符→false）。
- 无参 `node verify/extract-injected-js.mjs` → exit 0，stdout 22,878 字符，`=== inject_narrow.js` 为 **true**（geom-matrix.mjs L285 HOT 模式 `execFileSync(...).trim()` 依赖）；stderr 仅 2 行 SYNTAX_OK 进度。`--out <文件>` 也写出 narrow（逐字相等）。
- 双态独立校验：`node --check glass.false.js` / `glass.true.js` / `narrow.asset.js` 均 exit 0；true/false 仅 `var dshDiagOn=false;` → `true` 一处不同（首个差异下标 18415）。
- 占位符计数：inject_glass.js 中 `__DSH_DIAG_ON__` 恰好 1 个（`var dshDiagOn=__DSH_DIAG_ON__;`，位于 `setTimeout(...,700);` 之后、`var dshDiagTimer=null;` 之前——与旧 Kotlin 的 DiagPrefs 插值位一致）；inject_narrow.js 0 个。

## 2. WebActivity.kt 不再有巨型 JS 字面量（t5 第 2 项）

| 量 | 1.34.23（HEAD） | 迁移后 |
|---|---|---|
| 文件字节 | 222,079 | **83,674**（−138,405） |
| 行数 | 2733 | **1415** |
| 最大行长 | 1124 | **152** |
| >300 字符的行 | 大量（两段字符串链） | **0** |
| git diff | — | **+14 / −1372** |

- 新增助手（L93–97）：`private val assetJsCache = HashMap<String, String>()`；`private fun assetJs(name: String): String = assetJsCache.getOrPut(name) { assets.open(name).use { it.readBytes().toString(Charsets.UTF_8) } }`（读一次缓存；assets 默认源集 `src/main/assets`，build.gradle.kts 无自定义 sourceSets/aaptOptions 排除）。
- 调用点（grep evaluateJavascript 共 15 行）：
  - L637 `view?.evaluateJavascript(assetJs("inject_narrow.js"), null)`（原 L630–1277 的 ~22.9KB 字符串链）
  - L640 `docFrameJs()`、L652 `apngFixJs()`（原样，顺序/时机不变）
  - L664–666 `view?.evaluateJavascript(assetJs("inject_glass.js").replace("__DSH_DIAG_ON__", if (DiagPrefs.on(this@WebActivity)) "true" else "false"), null)`（原 L1303–1982 的 ~20KB 字符串链）
  - 其余仍是小段：bannerJs（~1.7KB）/ hashJs / authGuardJs（~0.5KB）/ jsOk / jsForce / `__dshDiagSet(...)` 两处 / 123 行同款 diag set；均为迁移前既有、非本次对象。
- 残留 JS 助手函数（未迁，体积小、本次范围外）：docFrameJs 1,093 字符、apngFixJs 1,899、bannerJs 1,737、hashJs 112、authGuardJs 477。
- diff 里新增的 14 行 = assetJs 助手（5 行）+ 两处调用/注释（7 行）+ 2 行旧 extractor 相关注释更新；删除 1372 行全是两段字符串链与其设计注释。**没有改任何判定逻辑/阈值/alpha**。

## 3. headless Edge 360×720 功能验收（t5 第 3 项）

脚本 qa-assets\qa-sidebar-assets.mjs（输入 = 本次抽出的 ext.2/ext.5；结果 qa-sidebar-assets-result.json，截图 qa-assets-after-{inject,expand,collapse}.png）；视口 360×720 DPR4 mobile；DSH Web 0.3.0-rc.4 @127.0.0.1:3081；token 现取 ~/.dsh/web.log。

| 检查 | 期望 | 实测（assets JS） | t3 迁移前（同探针） |
|---|---|---|---|
| 注入 exceptionDetails（段1/段2） | null | null / null | null / null |
| Runtime.exceptionThrown | 0 | [] | [] |
| typeof __dshApply / __dshApplyFull / __dshApplyInc / __dshFlushDirty / __bwCmpFixTick | function | 全 function | 同 |
| bodyBg / htmlBg | transparent | rgba(0,0,0,0) / rgba(0,0,0,0) | 同 |
| veil / diag | true / false | true / false | 同 |
| __bwDbg 收起态 | sb=hHd-Xa_root@280 exp=0 | `pre=pI_x6G sb=hHd-Xa_root hHd-Xa@280 exp=0 pinned=0 vw=360 narrow=0` | 同 |
| 收起态 root bg / rightbarCol z / sidebar x | 0.45 / 90 / −280 | 0.45 / 90 / −280 | 同 |
| 点「打开侧边栏」→ exp / root bg / rbZ | 1 / 0.92 / auto | 1 / 0.92 / auto | 同 |
| 点「收起侧边栏」→ exp / root bg / rbZ / x | 0 / 0.45 / 90 / −280 | 0 / 0.45 / 90 / −280 | 同 |
| glass1 / whyBg15 / whyBg45 / qaCb / abpGen 注入后 | — | 10 / 1 / 3 / 3 / 5 | 10 / 1 / 3 / 3 / 5 |
| 展开后 | — | 14 / 1 / 4 / 10 / 7 | 14 / 1 / 4 / 10 / 7 |
| 收起后 | — | 14 / 1 / 4 / 10 / 7 | 14 / 1 / 4 / 10 / 7 |
| 重注入两段 | 幂等 | exc null；gen 7→7；__dshGlassInit=1 | 同 |

说明：探针是「刚加载就点侧栏」时序，展开会补渲染侧栏内容触发 apply（gen 5→7，glass1 10→14）——基线 JS 在同一时序也是 5→7 / 10→14（t3 §3 已验证）。

### 3.1 顺带复跑完整 perf bench（assets JS，perf-after-assets.json，~114s）

| 指标 | t3 after1 / after2 | assets（本次） |
|---|---|---|
| 启动 apply 时刻（6.5s） | 4 次：10.8/34.2/1519.4/4029.7；10.6/31.8/1521.9/4029.8 | 4 次：11.3 / 22.1 / 1527 / 4031.1 |
| idle 20s interval | bwQrChk 25 + bwSess 50 = 2.5 / 3.0ms | bwQrChk 25 + bwSess 50 = **2.6ms**；genDelta 0；longtask 0 |
| idle Task / shimIdle | 55.0（离群）/ 61.1（+0.24ms/s） | 51.7ms/20s（2.58ms/s）vs shimIdle 26.4/10s（2.64ms/s）→ **−0.06ms/s** |
| 直接 apply ×10 中位 / 范围 | 1.8（1.7–2.1）/ 1.7（1.5–2.3） | 1.9（1.8–2.1） |
| 每次 apply API | gcs 369，gbcr 283，qsa 5，qs 1，getAttr 116，setProp 21，rmProp 6，gebi 1 | 同（gcs 369…） |
| 120 连调均 | 1.561 / 1.668ms | 1.780ms |
| diagOn 8s | genDelta 0；Task 40.2 / 40.6ms；Recalc 34；dshDiag 8 次 4.6ms | genDelta 0；Task 39.2ms；Recalc 33；dshDiag 8 次 4.5ms |
| diagOff 后 | gen 0；dshDiag 0 | gen 0；dshDiag 0 |
| 触摸 composer 5s | 仅 bwQrChk+bwSess | 仅 bwQrChk 7 + bwSess 13/0.7ms |
| 8 批合成 | flushDirty 8 次 15.2 / 15.8ms（max 6.5 / 6.9） | flushDirty 8 次 **16.0ms**（max 6.6）；api 同（gcs 756 / gbcr 578 / qsa 22 / getAttr 244 / setProp 54 / rmProp 12） |
| 合成 observer | 12.6 / 12.1ms | 10.8ms |
| 侧栏展开/收起 genDelta | 0 / 0 | 0 / 0；attr observer 1 次 0.7ms；root 0.92↔0.45 |
| 4930 节点全量 ×5 | 7.8,7.3,7.4,7.4,7.4 / 8.6,7.8,7.7,7.5,7.7 | 8.3, 7.2, 7.3, 7.3, 22.8（末次离群，同基线 run4 的 17.4） |
| Runtime.exceptionThrown | 0 | 0 |
| finalState | glass1 10 / inlineBg 20 / whyBg15 1 / whyBg45 3 / qaCb 3 / bwDbg 同 | 同（nodes 1931，页面漂移 ±6） |

结论：assets + F1 之后性能/行为与 t3 验收过的版本同量级（direct 1.9 vs 1.7–1.8、120 连调 1.78 vs 1.56–1.67 略高，但全量 apply 代码未变、gcs 369 逐项相同、同轮 shimIdle/idle 正常 → 判为噪声/机器负载；其它指标一致）。

## 4. 内容等价（t5 第 4 项）

对照物：t3 验收过的迁移前 JS = C:\Users\<user>\Desktop\test\261222-dsh-push-perf\t2-final.2.js / t2-final.5.js（sha 097b1f4d… / 9d1af564a12c61c8，后者 19,978 字符；旧 extractor 漏收 DiagPrefs 那一行）。

- **inject_narrow.js**：22,932 B / sha256 097b1f4d… → 与 t2-final.2.js **逐字节相同**（`narrow.asset.js === narrow.pre.js` = true）。
- **inject_glass.js（占位符→false，20,299 字符）**：
  - 去掉 2 段插入后 = 19,998 字符；再删掉 `var dshDiagOn=false;`（20 字符）后 **=== t2-final.5.js（19,978 字符）**（逐字符相等，已验）。
  - 插入 1（210 字符）：`function dshBulk(roots){if(roots.length>200)return true;var n=0;for(var i=0;i<roots.length;i++){var r=roots[i];if(r&&r.nodeType===1){n+=1+r.getElementsByTagName('*').length;if(n>200)return true;}}return false;}`，位于 `function flushDirty(force){` 之前。
  - 插入 2（91 字符）：`if(dshBulk(roots)){apply();if(docmp&&window.__bwCmpFixTick)window.__bwCmpFixTick();return;}`，位于 cheap-full 分支之后、`var cf;` 之前。
  - `var dshDiagOn=false;` 位于 `setTimeout(function(){if(!cbmDone())apply();},700);` 之后、`var dshDiagTimer=null;` 之前——旧 Kotlin 里 DiagPrefs 插值的原位置（旧 extractor 漏收的就是这一行；t3 测量时用 `var dshDiagOn=false;` 前缀补上，语义等价：都在 IIFE 内被闭包引用）。
- **inject_glass.js（占位符→true）**：与 false 态仅 1 处不同（`var dshDiagOn=false;` → `true`）；`node --check` exit 0。
- 与 1.34.23（t2 之前）的差异 = t3 已验收的 t2 优化（22,608/11,883 B → 22,932/19,978 B）+ 本轮的 `var dshDiagOn` 实体化 + F1 两段；无其他内容变化。

## 5. F1 bulk 护栏复验（captain 追加）

探针 qa-assets\qa-bulk-assets.mjs（结果 qa-bulk-assets-result.json）与 qa-incremental-assets.mjs（qa-incremental-assets-result.json），均用 assets JS。

| 场景 | 修复前（t3） | 修复后（本次） |
|---|---|---|
| 距上次全扫 <2s，一次性 append 3000 个普通 div（第 1 次） | inc，lastDirty 3000，**66.9ms**，qsa 6000，gcs 3001，gbcr 3000，getAttr 3000 | **full**，lastDirty 0，**29.9ms**，**qsa 5**，gcs 3369，gbcr 3283，getAttr 3116，setProp 21（= 全量 profile） |
| 同上（第 2 次，去重后重复） | 65.9ms | **full，24.6ms，qsa 5**，同全量 profile |
| qa-incremental 的 inflate 步（3000 节点） | inc，63.9ms | **full，29.8ms，qsa 5**，gcs 3371，gbcr 3284 |
| 同一 4930 节点 DOM 直接 `__dshApply()` | 7.2–7.9ms | 7.0–7.9ms（参考） |
| 一次性新增 100 个 div（未触发护栏） | inc，1.4ms | inc，lastDirty 100，2.6ms，qsa 200，gcs 101，gbcr 100 |
| 纯新增小节点（C2） | inc，1.1ms，gbcr 1，gcs 2 | **inc，1.0ms，gbcr 1，gcs 2，lastDirty 1** |
| 新增到 big 祖先（centerCol） | inc，0.7ms，lastDirty 5 | inc，0.6ms，lastDirty 5 |
| 删除 / resize 720→360 / 新增 big | full | full（同） |
| 4930 页小新增（C3） | inc，1.0ms，gbcr 1 | inc，0.9ms，gbcr 1，gcs 2 |
| 与强制全扫 shadow diff（3 场景） | 0 diff | **0 diff**（sigEqual/veilEqual/qaEqual 全 true） |
| exceptionThrown | 0 | 0 |

→ F1 修复生效：bulk 走全量，qsa 5、耗时 ~25–30ms（dirty layout 下的全量；与全量 profile 一致），不再是 66ms 的增量；≤200 的增量路径不变。

## 6. 备注 / 残余

- assets 迁移后 perf bench 的 120 连调 1.78ms 略高于 t3（1.56–1.67）、direct 中位 1.9 vs 1.7–1.8：全量 apply 的 JS 代码相对 t3 只多了 dshBulk 定义与 var 语句（flushDirty 内），direct API 计数逐项相同（gcs 369…），同轮 shimIdle/idle 正常 → 判为噪声/机器负载，不视为回归。
- t3 已列、本次未变：C4 合成 8 批 16.0ms（目标 ≤15，边界）；updVeil 微优化不生效；bwCmpFix 切会话空白草稿未实测；C10 真机/模拟器未跑。
- 未构建 APK（本机无 JDK/模拟器，按既有口径只做 headless + 语法闸）；Kotlin 侧只加了 `assetJs`（assets.open + readBytes + UTF-8）与两处调用，默认 Gradle assets 源集可用。
- 说明：t4 曾把新 extractor 的 `--all` 输出写进 t3 的 qa-13424\inject.{2,5}.js（时间 03:31Z），t3 的旧抽取文件已被覆盖；t3 报告里的 sha 是历史值，迁移前 JS 仍可从 perf\t2-final.{2,5}.js 取到（本报告用它做对照）。

## 7. 复现与产物（C:\Users\<user>\Desktop\test\261222-dsh-push-perf\qa-assets\）

```
cd E:\work\work_dsh\dsh-push
node verify/extract-injected-js.mjs --all ...\qa-assets\ext       # exit 0，两段 SYNTAX_OK，写 ext.2.js / ext.5.js
node verify/extract-injected-js.mjs > ...\qa-assets\stdout.js 2> ...\qa-assets\extract.err   # stdout === inject_narrow.js
node verify/extract-injected-js.mjs --out ...\qa-assets\out.narrow.js
node --check ...\qa-assets\glass.false.js ; node --check ...\qa-assets\glass.true.js ; node --check ...\qa-assets\narrow.asset.js
node ...\qa-assets\qa-sidebar-assets.mjs <token>      # → qa-sidebar-assets-result.json + 3 png
node ...\qa-assets\qa-incremental-assets.mjs <token>  # → qa-incremental-assets-result.json
node ...\qa-assets\qa-bulk-assets.mjs <token>         # → qa-bulk-assets-result.json
node verify/perf-13424-bench.mjs <token> --jsdir ...\qa-assets --out ...\qa-assets\perf-after-assets.json --label qa-assets
```

产物：ext.2.js / ext.5.js（抽出的资产 JS）、glass.false.js / glass.true.js / glass.pre.js / narrow.pre.js / narrow.asset.js（等价对照）、qa-sidebar-assets-result.json + qa-assets-after-*.png、qa-incremental-assets-result.json、qa-bulk-assets-result.json、perf-after-assets.json（+ -cpu-direct.json）、3 个探针 .mjs。

仓库内本次只新增本文件 verify/QA-13424-ASSETS.md（未改任何代码）。
