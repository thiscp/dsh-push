# companion-app — 变更规格（fab-logo-brand-mark）

## ADDED Requirements

### Requirement: 悬浮鲸鱼钮的 logo SHALL 只取自 sidebar.brand.mark slot

bwFab 的 logo 克隆 SHALL 只认 `[data-slot='sidebar.brand.mark']` 内的 svg/img，MUST NOT 用 sidebar 里第一个 img/svg 兜底
（慢加载时会克隆到账号头像）。brand mark 未出现时 SHALL 保留 🐳 并重试（400ms × ≤20 次），MUST NOT 提前设 __bwLogo。

#### Scenario: 慢加载时不会克隆账号头像

- **WHEN** brand mark 未渲染、sidebar 里已有一个 img（账号头像）时注入 JS
- **THEN** fab 文本仍为 🐳、hasImg=false、__bwLogo=false，并开始 400ms 重试

#### Scenario: brand mark 出现后自动换上正确 logo

- **WHEN** 之后 brand mark 渲染出来
- **THEN** 1.2s 内 fab hasSvg=true、text=''、__bwLogo=true
