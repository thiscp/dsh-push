# companion-app — 变更规格（webview-apng-preview）

## ADDED Requirements

### Requirement: APNG 预览失败必须修复或给出具体说明

当 DSH 侧栏文档预览对 APNG 因异步解码失败落到占位态（预览面板带稳定属性
`data-document-zoom-surface`、面板 hidden 且 img 解码宽为 0）时，App SHALL 改用非异步解码重试；
重试成功 SHALL 由宿主自身状态机回到显示态，SHALL NOT 依赖宿主的 CSS-module 类名哈希定位面板。
重试后仍解不出时，App SHALL 把占位文案改写为包含「请用 GIF/WebP」的具体提示，
SHALL NOT 只留模糊的「无法显示这张图片」。

#### Scenario: 真机上 APNG 预览修复为可见

- **WHEN** 用户（vivo/iQOO 系 WebView，对 APNG async 解码当场 onError）在内置浏览器打开一个
  首帧可解码的 APNG `.png`，预览面板先显示「无法显示这张图片」
- **THEN** 注入层以 auto 解码重试成功，面板显示图片首帧，错误文案消失

#### Scenario: 真不支持 APNG 的内核出现具体提示

- **WHEN** WebView 内核连 APNG 首帧都无法解码
- **THEN** 占位处文案变为「这个动图（APNG）本机 WebView 解不了，请用 GIF/WebP 版本，或在电脑上看」

#### Scenario: GIF / WebP / 静态 PNG 不受影响

- **WHEN** 预览对象是 GIF、动图 WebP 或普通静态 PNG
- **THEN** 这些预览不进入失败态，补丁不触发任何 DOM 改动，行为与 v1.34.17 一致
