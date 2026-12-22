# companion-app — 变更规格（inject-perf-and-assets）

## ADDED Requirements

### Requirement: 注入层 apply SHALL 对纯新增做增量脏扫，批量新增 SHALL 回退全量

玻璃化 apply SHALL 共用同一套单元素判定（processEl）；纯新增（无 removed、无 resize/侧栏根/cbmT 变化、距上次全扫 <2s）
SHALL 只重算新增子树 + 脏祖先 + 受影响的上一轮 big/候选；removed / resize / 侧栏根变化 / cbmT 变化 / 2s 对账 SHALL 回全量。
一次新增的 roots >200（或累计子树元素 >200）SHALL 直接走全量 apply，MUST NOT 逐 root querySelectorAll。

#### Scenario: 8 批合成变更与基线同结果且更快

- **WHEN** 注入 1.34.24 JS 后做 8 批合成 DOM 变更（每批 500ms）
- **THEN** 总耗时 39.0 → 15.2–15.8ms（−60%），与强制全扫 shadow diff 0

#### Scenario: 一次性 bulk 3000 节点回退全量

- **WHEN** 距上次全扫 <2s 时一次 append 3000 节点
- **THEN** lastMode=full、qsa 5（不是 6000）、耗时 21.7–28.7ms（修前 66.9ms）

### Requirement: 注入层常驻定时器 SHALL 按需存在（无空转）

dshDiag SHALL 仅在诊断开启时创建 interval、关闭即 clear；observer SHALL 忽略 #dsh-diag 自身变更；
bwCmpFix MUST NOT 再有 700ms 常驻 interval（改 resize/visibilitychange/新增 docmp 事件触发）；
cbmDone SHALL 认 __dshWhy==='bg15'（MUST NOT 依赖 CSSOM 字符串）。

#### Scenario: diag ON 无自激、OFF 无尾随 apply

- **WHEN** __dshDiagSet(true) 8s 再 (false)
- **THEN** genDelta 0（基线 8）、Task 115→40ms、OFF 后 interval 停、无尾随 apply

### Requirement: 注入 JS SHALL 存于 assets 并由占位符现替换诊断开关

两段注入 JS SHALL 存于 `android-app/app/src/main/assets/inject_narrow.js` / `inject_glass.js`（LF、无 BOM、单行、无尾换行）；
glass SHALL 含且仅含 1 个 `__DSH_DIAG_ON__` 占位符，注入时按 `DiagPrefs.on(...)` 现替换 true/false；
`extract-injected-js.mjs` SHALL 直读 assets 做 false/true 双态语法闸，`--all` 仍写 .2.js/.5.js，无参 stdout === inject_narrow.js。

#### Scenario: 迁移后与 1.34.23 逐字等价

- **WHEN** 比较 assets 与 t3 验收的 JS
- **THEN** narrow 逐字节相同；glass(false) 去掉 dshBulk/占位符差异后 === 1.34.23 玻璃段；WebActivity.kt 2733→1415 行
