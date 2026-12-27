# companion-app — 变更规格（webview-dsh-040-controls）

## ADDED Requirements

### Requirement: DSH 0.4 drawer 模式下 conversation.header.leading SHALL 为 shell.leading 让位

当 frame 带 `data-sidebar-drawer` 且窄屏时，注入 CSS SHALL 给 `[data-conversation-header-leading]` 增加至少 28px 的左外边距，
使该槽位的控件不与 `shell.leading` 的 `打开侧边栏` 按钮重叠；MUST NOT 影响右侧 `conversation.session.header.corner` 控件位置。

#### Scenario: 新建对话页两个左上按钮不再重叠

- **WHEN** DSH 0.4.0-rc.1 窄屏（360px）drawer 模式，加载 dsh-unlag 1.17.20 时注入 App 资产
- **THEN** `打开侧边栏` 在 x=12..40、`解除卡顿` 在 x=48..76，按钮交叠面积 0；右侧按钮仍在 x=320..348

### Requirement: 悬浮鲸鱼钮 SHALL 在侧栏过渡期间按最终状态定位并始终半边入边

drawer 模式下 `bwFabOpen()` SHALL 优先读 frame 的 `data-sidebar-collapsed`，MUST NOT 依据过渡动画中的侧栏几何误判；
`data-sidebar-*` 变化后 SHALL 在过渡结束后（约 0.5s 内）再次按最终状态定位。
收起态鲸鱼钮仍是半隐（right 侧 left=vw-22，左侧 left=-22），SHALL NOT 整颗露在屏内压住正文控件；展开态恢复全显。

#### Scenario: 收起动画开始就按收起态摆放

- **WHEN** 360px 页面侧栏从展开变为收起，frame 立刻置 `data-sidebar-collapsed=true`
- **THEN** 鲸鱼 `left` 立即为 `vw-22`（338px），不随侧栏过渡残留 x=310 的展开位置

#### Scenario: 展开后鲸鱼恢复全显

- **WHEN** 点「打开侧边栏」
- **THEN** 鲸鱼 `left` 变为 `vw-50`（310px），并保持无控件交叠的展开态行为

### Requirement: Quick Return SHALL 忽略隐藏/屏外的滚动容器并在无正文可滚时恢复原生顶栏

`bwQrChk` 判定可滚动正文 SHALL 只考虑 connected、在视口内、可见、宽>0 且高>=400 的元素；
隐藏侧栏里的滚动区（visibility:hidden / 屏外）MUST NOT 计入。若隐藏顶栏后无这样的元素，或唯一滚动容器 `scrollTop<=4`，SHALL 调用 `bwNative.barShow(true)`。
`bwSess` 检测到会话 id 变化（包括变空=新建对话）SHALL 立即 `setBar(true)`。

#### Scenario: 建新对话后刷新/关闭按钮回来

- **WHEN** 正文滚动触发 `barShow(false)` 后回到新建对话页（无可见正文滚动容器，仅隐藏侧栏 scrollArea）
- **THEN** 最多 3.2s 看门狗调用 `barShow(true)`；若发生会话 id 变化则约 0.4s 内恢复；原生顶栏（刷新/关闭）重新可见

#### Scenario: 玻璃化在 0.4.0 保持

- **WHEN** 注入修改后的 `inject_narrow.js` + `inject_glass.js`
- **THEN** `__dshApply`/`__bwPanelBg`/`__bwCmpFixTick` 存在、body transparent、收起 root bg rgba(27,27,28,0.45)、展开 0.92，无 JS 异常
