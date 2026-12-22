# companion-app — 变更规格（webview-dsh-030-adapt）

## ADDED Requirements

### Requirement: 窄屏侧栏的收起状态 SHALL 读 DSH 的 data 属性，侧栏根 SHALL 用结构选择器定位

注入层判断窄屏侧栏是收起还是展开 SHALL 以 frame 上的 `data-sidebar-collapsed` 属性为准（无该属性时退回旧的
`_collapsed` 类判据）；侧栏根 SHALL 优先用结构选择器 `[class*='_sidebarCol']>*>[class*='_root']` 定位，
MUST NOT 假设外壳与侧栏根共享 CSS-module 哈希前缀。侧栏根收起/展开的玻璃 alpha SHALL 分别为 0.45 / 0.92，
且展开/收起 MUST 触发重新计算（观察 `data-sidebar-collapsed` / `data-sidebar-drawer` 的 body 子树属性变化），
MUST NOT 只在初始化时算一次。收起态下 rightbarCol 的 z-index SHALL 为 90（盖过被注入抬到 80 的 sidebarCol），
展开态 MUST NOT 被抬到 90。

#### Scenario: 收起态右面板不被侧栏盖住

- **WHEN** 窄屏（≤1023px）下侧栏收起（frame 带 `data-sidebar-collapsed=true`），用户打开右面板
- **THEN** `[class*='_rightbarCol']` 的 computed z-index 为 90、position 为 relative（实测），右面板在 sidebarCol（z=80）之上
- **AND** 展开态（无 `data-sidebar-collapsed`）下 rightbarCol 的 z-index 回到 auto

#### Scenario: 展开/收起后侧栏根玻璃 alpha 正确且无需额外触发

- **WHEN** 注入完成后点「打开侧边栏」，再点「收起侧边栏」（DSH 0.3.0-rc.4，360×720）
- **THEN** 展开后 `window.__bwDbg` 显示 `sb=hHd-Xa_root…@280 exp=1`，根 background 为 `rgba(…,0.92)`；收起后 `exp=0`、0.45、x=-280
- **AND** 全程无 JS 异常；`window.__bwBgEl` 指向侧栏根（不是 `wSkVaW_scrollBody` 之类的滚动体）

#### Scenario: 多设备订阅超过 5 台仍能各自建连

- **WHEN** App 订阅了 6 台以上 DSH，全部连到同一个 ntfy host
- **THEN** OkHttp 的 `Dispatcher.maxRequestsPerHost` 已抬到 64，WebSocket 不再因默认的 5 上限排队

#### Scenario: 应用数据不参与系统备份

- **WHEN** 系统执行 Android Auto Backup / 设备迁移
- **THEN** `android:allowBackup="false"` ⇒ shared_prefs 里的 token 不被带进备份
