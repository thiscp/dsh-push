# 适配 DSH 0.4.0：新建对话页顶栏、悬浮钮与控件重叠（v1.34.27）

## Why

用户升级到 DSH 0.4.0 后反馈：新建对话页控件重叠，并且页面顶部没有显示 App 原生的「刷新 / 关闭」按钮。
实机截图（Screenshot_20261227_124215.jpg）显示：左上角两个图标叠在一起，右侧悬浮鲸鱼钮整颗压在「智能编排」下拉与输入卡右上角，顶部没有原生工具栏。

在本机 DSH 0.4.0-rc.1（C:\Users\<user>\dsh-npm-0.4.0-rc.1，运行在 127.0.0.1:3081）用 headless Edge 360x720 DPR4 + Android 12-class touch UA 复现并定位到三个独立问题：

1. **左上角图标重叠（DSH 0.4.0 与已装插件 dsh-unlag 1.17.20 的座位冲突）**：
   - 0.4.0 新增 `shell.leading` 抽屉模式侧栏入口 `打开侧边栏`，位置 x=12,y=11,w=28。
   - `dsh-unlag` 在 `conversation.header.leading` 里放「解除卡顿」按钮，位置 x=20,y=11,w=28（header 有 20px 左内边距，没有避让 leadingSeat）。
   - 两个按钮重叠 20x28=560 px²；不注入 App 脚本的原始页面就重叠，不是 App 自己加的控件。
   - DSH 0.4.0 的 `--dsh-frame-leading-clearance:48px` 只作用于 header 的 titleRow，不作用于 headerLeading 槽位。
2. **悬浮鲸鱼钮压住新控件**：`bwFabOpen()` 只看侧栏根 `getBoundingClientRect().right>1`；0.4.0 的侧栏开合走 CSS 过渡，`data-sidebar-collapsed` 在动画开始时就已经改掉，而侧栏根还有约 250ms 在屏内可见。
   - 实测：打开→收起时，attr=true 那一刻 root 仍 x=0,r=280 → `bwFabOpen()` 误判展开 → 鲸鱼落到展开态位置 x=310..354；动画结束后没有重算，收起态鲸鱼整颗露在 x=310..354,y=338..382，压住「智能编排」右下角（与 `conversation.hero.agentPreset` 重叠 60px²）和输入卡顶边（与 composer bar 重叠 506px²）。
   - 反向同样错：收起→打开时，在 attr 移除那一拍 root 仍在屏外，鲸鱼停在半隐位置 x=338..382；打开后也不回全显。
3. **新建对话后原生顶栏不回来（Quick Return 看门狗找错滚动容器）**：
   - 原生 WebActivity 顶栏由注入层 `bwNative.barShow` 控制；下滑两次隐藏后，`bwQrChk()` 试图在「没有可滚动内容」时恢复。
   - 它扫描全页所有元素，只看 `clientHeight>=400 && scrollHeight>clientHeight+50`，不检查可见性/是否在视口内。
   - DSH 0.4.0 隐藏的侧栏里留着一个可滚动子区 `hHd-Xa_scrollArea`（x=-276, right=-2, h=548, scrollHeight=712, visibility:hidden），被当作正文滚动容器缓存进 `window.__bwScroller` → 即使已回到无正文可滚的新建对话页，看门狗也认为「还有滚动区」而永远不 `setBar(true)`。
   - 实测复现：注入后在页面内造一个可见可滚动区并原生滚动 3 次 → `barShow(false)`；移除该区再等 7s → `__bwScroller` 仍是隐藏侧栏的 `hHd-Xa_scrollArea`，`barShow` 只有 true→false，始终没有 true。

此外 `bwSess` 只保存非空 session id：新建对话后 `data-conversation-session` 变为空时直接 return，没有任何「会话切换 / 回空白页就恢复顶栏」的即时信号，只能靠上述看门狗（而它恰好坏了）。

## What Changes

仅改 `android-app/app/src/main/assets/inject_narrow.js`（资产字符串）：

- **窄屏 CSS**：`[class*='_frame'][data-sidebar-drawer] [data-conversation-header-leading]{margin-left:28px!important}`。
  - 只作用在 DSH drawer 模式（0.4.0 窄屏），把 headerLeading 从 x20 推到 x48：官方侧栏入口在 x12..40，空 8px 给「解除卡顿」（x48..76）。官方 `conversation.session.header.corner` 的右栏按钮在 x320..348 不受影响。
- **鲸鱼位置**：`bwFabOpen()` 在 frame 带 `data-sidebar-drawer` 时直接以 `!data-sidebar-collapsed` 为准（几何 fallback 保留）。
  - `data-sidebar-*` 属性观察器增加 `__bwSidebarSettle`：立即 `bwPanelBg()`，再在 80/260/520ms 各复查一次（清旧 timer 防抖），跨过 0.4.0 侧栏 ~250ms 的过渡动画。
- **Quick Return 看门狗**：新增 `bwScrollable(e)` —— 必须 `isConnected`、`rect.width>0`、`rect.height>=400`、`rect.right>1`、`rect.bottom>1`、`rect.left<innerWidth`、`rect.top<innerHeight`、`clientHeight>=400`、`scrollHeight>clientHeight+50`、computed visibility 非 hidden、display 非 none。`bwQrChk` 只认这样的元素；缓存失效时重新扫描；没有任何候选、或唯一候选 `scrollTop<=4` 时立即 `setBar(true)`。
- **会话切换即时回顶栏**：`bwSess` 对任意会话 id 变化（包含变空 = 新建对话）先 `setBar(true)`，再保持原 saveSess / cmp tick 逻辑。
- 版本 1.34.27 / versionCode 187。

## Impact

- 影响面：只改注入资产 `inject_narrow.js`；Kotlin WebActivity / host-plugin / 推送链路 / 玻璃化资源不动。
- 0.4.0 玻璃化验证保持：收起侧栏根 `rgba(27,27,28,0.45)`、展开 `0.92`、body transparent，`__bwDbg sb=hHd-Xa_root@280`。
- 行为变化是纠错：收起态鲸鱼回到半隐边缘位置（x=vw-22），不再压控件；展开态恢复全显（x=vw-50）；新建对话/切会话原生顶栏立即恢复；顶栏图标可独立点击。
- 不修改用户已装插件 dsh-unlag，不隐藏它的功能，只给它的 headerLeading 座位让位。
