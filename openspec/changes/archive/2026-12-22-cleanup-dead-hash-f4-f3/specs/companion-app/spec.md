# companion-app — 变更规格（cleanup-dead-hash-f4-f3）

## ADDED Requirements

### Requirement: 注入 JS MUST NOT 保留已失效的 CSS-module 哈希锚点

注入 JS SHALL NOT 用 `_2H3hWW_root` / `_2H3hWW_collapsed` / `BynINW_` / `Dc7zOa_root` 等旧哈希判据；
侧栏根/侧栏态 SHALL 只用 `window.__bwSbEl` 与几何/属性判据。

#### Scenario: 清理后行为不变

- **WHEN** 删除 9 处旧哈希判据后跑语法闸与 headless 展开/收起
- **THEN** SYNTAX_OK；0.45↔0.92、z 90↔auto、__bwDbg sb=hHd-Xa_root@280、无异常

### Requirement: 会话切换 SHALL 触发 bwCmpFix 复检（F4）

`bwSess` 检测到 `data-conversation-session` 变化 SHALL 调 `window.__bwCmpFixTick()`（bwCmpFix 事件化后对 SPA 切会话空白草稿的兜底）。

#### Scenario: 切会话时空白草稿卡片被复检

- **WHEN** bwSess 发现会话 id 变化
- **THEN** 调一次 __bwCmpFixTick（若存在）

### Requirement: 纱罩 SHALL 只在色相桶变化时重写

updVeil SHALL 用元素 expando `v.__dshVeilBg` 判同桶（MUST NOT 用 CSSOM 序列化字符串 indexOf）。

#### Scenario: 纱罩同桶不重写

- **WHEN** 连续两次 updVeil 的色相桶相同
- **THEN** 不重写 v.style.cssText；桶变化或元素新建时重写并设 v.__dshVeilBg
