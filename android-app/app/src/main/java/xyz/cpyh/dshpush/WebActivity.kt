package xyz.cpyh.dshpush

import android.app.Activity
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/** App 内置网页窗口（v1.9.8）：单实例复用，新链接在原窗口加载。
 *  vivo 浏览器无视 SINGLE_TOP 每次新开标签页（v1.9.7 实测），改为自控窗口彻底解决。 */
class WebActivity : Activity() {
    /**
     * v1.34.16（用户 m01723「跨设备切换要重新加载」）：**一台 DSH 一块 WebView**。
     * 之前整个窗口只有一块 WebView，切到另一台只能 loadUrl 重新拉——那台的分组折叠、滚动位置、
     * 输入草稿、WebSocket 全丢，来回切就是来回重连。现在每台留一块实例，切回来只改 visibility，
     * 页面状态原样还在。活动页的 web / loadedUrl / restoreTarget 等仍走原来的字段名（facade），
     * 老代码基本不动；后台页自己触发的回调一律按 owner 归到它自己那页（见 buildPage）。
     */
    private class Page(val key: String) {
        var web: WebView? = null
        var loadedUrl: String = ""
        var loadedToken: String = ""
        var loadErrored = false
        var restoreTarget: String = ""
        var restoreAt: Long = 0L
        var restoreSkip: Int = 0
        var restoreCanceled: Boolean = false
        var retryAttempt = 0
        var retryPending: Runnable? = null
        var authGuard: Runnable? = null
        var title: String = ""
        var lastUrl: String = ""
        /** 活动页那套老代码用的字段名是 lastUrl，这里给个别名，两边都不用改 */
        var url: String
            get() = lastUrl
            set(v) { lastUrl = v }
        var touchedAt: Long = 0L
    }

    /** 同时保温的页面数：超了销毁最久没碰的那台。两台设备正好都留着；
     *  再多留不住——每块 WebView 几十 MB，手机端 3 块封顶。 */
    private val maxPages = 3

    /** 按 host（scheme://host:port）存活的页面 */
    private val pages = LinkedHashMap<String, Page>()
    private var activeKey: String = ""
    private var shownKey: String = ""
    private val activePage: Page? get() = pages[activeKey]
    /** 正在处理的是不是屏幕上那页：只有它是，才允许动原生 UI（顶栏、错误层、进度） */
    private val onScreen: Boolean get() = activeKey.isNotEmpty() && activeKey == shownKey

    /**
     * 回调上下文：WebChromeClient / WebViewClient / JS 桥的回调可能来自**后台那块 WebView**
     * （它自己也在加载、也在报会话）。处理前把 activeKey 临时指到它的 owner 页，块里所有
     * 走 facade 的老代码就自动落到正确的页上；动 UI 的地方另有 onScreen 把关。
     */
    private inline fun <T> withPage(p: Page, block: () -> T): T {
        val prev = activeKey
        activeKey = p.key
        try {
            return block()
        } finally {
            activeKey = prev
        }
    }

    /** 1.34.24：注入 JS 源文件已迁到 assets/（inject_narrow.js / inject_glass.js）；读一次缓存，占位符在注入时现替换。 */
    private val assetJsCache = HashMap<String, String>()
    private fun assetJs(name: String): String = assetJsCache.getOrPut(name) {
        assets.open(name).use { it.readBytes().toString(Charsets.UTF_8) }
    }

    /** 把一个页面实例挂进容器；错误层是最后一个孩子，新页面插在它前面 */
    private fun attachPage(p: Page) {
        val box = webBox ?: return
        val wv = p.web ?: return
        if (wv.parent === box) return
        box.addView(wv, box.childCount - 1, FrameLayout.LayoutParams(-1, -1))
        wv.visibility = if (p.key == shownKey) View.VISIBLE else View.GONE
    }

    /** 切到某个页面：只改 visibility，不 loadUrl——这就是「切回另一台不重载」的全部秘密 */
    private fun setPage(p: Page) {
        for ((k, other) in pages) {
            if (k == p.key) continue
            other.web?.visibility = View.GONE
            other.web?.onPause()
        }
        shownKey = p.key
        activeKey = p.key
        p.touchedAt = android.os.SystemClock.elapsedRealtime()
        p.web?.visibility = View.VISIBLE
        p.web?.onResume()
        applyInstanceLabel(p.url)
        // 错误层跟着可见页走：那页上次报错就还它错误层
        if (p.loadErrored) showError() else hideError()
        p.web?.evaluateJavascript(
            "window.__dshDiagSet&&window.__dshDiagSet(" + DiagPrefs.on(this) + ")", null)
    }

    /** 超过上限就销毁最久没碰的那台（活动页永不销毁） */
    private fun evictPages() {
        while (pages.size > maxPages) {
            val victim = pages.entries.filter { it.key != shownKey }
                .minByOrNull { it.value.touchedAt } ?: return
            pages.remove(victim.key)
            (victim.value.web?.parent as? ViewGroup)?.removeView(victim.value.web)
            victim.value.web?.destroy()
            android.util.Log.d("dshpage", "evict host=" + victim.key + " keep=" + pages.size)
        }
    }

    /** 每台页面的 WebView 都挂在这个容器里，错误层永远在最上面 */
    private var webBox: FrameLayout? = null
    private var rootView: FrameLayout? = null
    private var contentView: LinearLayout? = null

    /** 当前活动页那块 WebView（facade，见 Page）；不再自己存 */
    private val web: WebView? get() = activePage?.web
    private var errorLayer: View? = null
    private var errText: TextView? = null
    // 标题栏文字（v1.30.0）：随加载的链接刷新成「DSH 网页 · 实例名」
    private var titleView: TextView? = null
    // v1.33.32 Quick Return 顶栏（见注入段 __bwQR）
    private var topBar: View? = null
    private var barFullH = 0
    private var barShown = true

    // v1.34.13（用户 m01157「点推送进网页不要重新加载」+ m01207「任何入口都要走这套」）：
    // 这两个字段只在**我们自己发起 loadUrl** 的那一刻写。不能拿 lastUrl / web.url 去判
    // 「屏幕上是不是同一台」——DSH 的 ?token= 入口会 303 到 Cookie 鉴权地址，两者都被抹成
    // 不带 token 的串，于是「DSH 重启换了 token（那页 WebSocket 已死，必须重载）」永远判不出来。
    private var loadedUrl: String
        get() = activePage?.loadedUrl ?: ""
        set(v) { activePage?.loadedUrl = v }
    private var loadedToken: String
        get() = activePage?.loadedToken ?: ""
        set(v) { activePage?.loadedToken = v }

    /** 原生顶栏收起/展开：动画 height（LinearLayout 里 WebView 随之获得/让出空间）。
     *  160ms，Chrome 地址栏同款手感；重复调用幂等。 */
    private fun setBarShown(show: Boolean) {
        if (barShown == show) return
        barShown = show
        val b = topBar ?: return
        if (barFullH == 0) barFullH = b.height
        if (barFullH == 0) return
        b.animate().cancel()
        android.animation.ValueAnimator.ofInt(b.height, if (show) barFullH else 0).apply {
            duration = 160
            addUpdateListener {
                b.layoutParams = b.layoutParams.apply { height = it.animatedValue as Int }
                b.requestLayout()
            }
            start()
        }
    }
    private var netCallback: ConnectivityManager.NetworkCallback? = null
    // 网络感知（v1.32.8）：
    //   offline     —— 默认网络丢失（onLost）；离线横幅按它显隐
    //   retryAttempt—— 首连失败的退避计数（1s/2s/4s/... 封顶 30s），加载成功清零
    //   retryPending—— 已排期的重试；手动重试/恢复成功时取消，避免双重加载
    //   loadErrored —— 本次加载的主文档出错过（onPageFinished 对错误页也会触发，
    //                  不能拿它当"成功"信号，必须靠这个旗标区分）
    private var offline = false
    private var retryAttempt: Int
        get() = activePage?.retryAttempt ?: 0
        set(v) { activePage?.retryAttempt = v }
    private var retryPending: Runnable?
        get() = activePage?.retryPending ?: null
        set(v) { activePage?.retryPending = v }
    private var loadErrored: Boolean
        get() = activePage?.loadErrored ?: false
        set(v) { activePage?.loadErrored = v }
    private val ui = Handler(Looper.getMainLooper())
    // 最初那次 loadUrl 的地址：WebView 自己报不出可用地址时用它兜底（v1.32.8）
    private var lastUrl: String
        get() = activePage?.lastUrl ?: ""
        set(v) { activePage?.lastUrl = v }
    // 网页文件选择的回调（v1.19.0）：onActivityResult 里喂结果
    private var fileCb: ValueCallback<Array<Uri>>? = null
    // ★ v1.33.41（用户 m07251）：本次进入要落到的会话（空 = 不恢复）。
    //   两个用途：① saveSess 在「还没到位」的窗口里丢弃写盘，防止页面加载初期那个
    //   过渡会话（服务器默认会话/上一次推送的会话）把存盘值覆盖掉——那正是用户报的
    //   「手动切了对话，再进来还是标签那个对话」的一种成因（写盘被抢）；
    //   ② onPageFinished 后复核：时间够久还没落到目标就补一次 `location.hash`，
    //   让 host-plugin 的 revealFromHash 重新切（片段在 replaceState 前后丢过也能救）。
    private var restoreTarget: String
        get() = activePage?.restoreTarget ?: ""
        set(v) { activePage?.restoreTarget = v }
    private var restoreAt: Long
        get() = activePage?.restoreAt ?: 0L
        set(v) { activePage?.restoreAt = v }
    //   ③ 但闸门**最多只拦一次**：页面落定前那个过渡会话只会上报一次；若用户在这几秒里
    //   自己切了对话（第二次不同的上报），就必须认页面为准——否则会出现「刚进来马上切走、
    //   结果没存上」的另一半 bug（v1.33.41 实测踩过这一层的设计取舍）。
    private var restoreSkip: Int
        get() = activePage?.restoreSkip ?: 0
        set(v) { activePage?.restoreSkip = v }
    // v1.34.3（用户 m131328）：补切定时器按值捕获 want，落地后仍会写回旧 hash ->
    // "切过去几秒又被拽回来"。每次触发都要重读状态，用户一动手就整体作废。
    private var restoreCanceled: Boolean
        get() = activePage?.restoreCanceled ?: false
        set(v) { activePage?.restoreCanceled = v }

    // v1.34.3：任何一次真实触摸都视为用户接管，立刻停掉补切
    override fun dispatchTouchEvent(ev: android.view.MotionEvent?): Boolean {
        if (ev != null && ev.actionMasked == android.view.MotionEvent.ACTION_DOWN) restoreCanceled = true
        return super.dispatchTouchEvent(ev)
    }

    companion object {
        private const val REQ_FILE = 119

        /**
         * 主题热切换（v1.34.20，用户 2026-12-10 反馈）：
         * 本窗口是 singleTask + 「关闭 = 退后台保温」（leaveWarm），主页换主题时 MainActivity 的
         * recreate() 只重建主页那一层；这层保温窗口的 setTheme / 壁纸 / 立绘 / 顶栏配色 /
         * WebView 暗色档（forceDark）全都还停在**旧主题那次 onCreate**的结果里 ⇒ 用户看到的是
         * 「主页换好了，进设备网页没换，只有彻底退出 App 再进来才换」。
         *
         * 换主题是极低频动作，正确做法是**把保温实例直接结束**：下次点设备卡 / 点推送都走
         * 全新 onCreate，主题、壁纸、注入与暗色档一次到位。
         * ※ 刻意不用 recreate()：singleTask 的 recreate 复用的是**启动时那条 intent**，
         *   可能把用户刚点的那台设备换成更早的地址。
         */
        private var live: java.lang.ref.WeakReference<WebActivity>? = null

        /** 主页换完主题后调用：结束保温中的网页窗口（它不在前台，用户看不到任何变化）。 */
        fun dropWarmForTheme() {
            val a = live?.get() ?: return
            if (a.isFinishing) return
            a.runOnUiThread { if (!a.isFinishing) a.finish() }
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_FILE) return
        val cb = fileCb ?: return
        fileCb = null
        val uris = ArrayList<Uri>()
        val clip = data?.clipData
        if (clip != null && clip.itemCount > 0) {
            for (k in 0 until clip.itemCount) clip.getItemAt(k).uri?.let { uris.add(it) }
        } else data?.data?.let { uris.add(it) }
        if (resultCode != RESULT_OK || uris.isEmpty()) { cb.onReceiveValue(null); return }
        cb.onReceiveValue(uris.toTypedArray())
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
    private fun c(attr: Int): Int {
        val tv = TypedValue()
        theme.resolveAttribute(attr, tv, true)
        return if (tv.resourceId != 0) resources.getColor(tv.resourceId, theme) else tv.data
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // 同全家规矩：setTheme 必须在 super.onCreate 之前（Android 16）
        setTheme(ThemePrefs.themeRes(this))
        super.onCreate(savedInstanceState)
        // v1.34.20：登记保温实例，供主页换主题时把它结束掉（见 companion 的 dropWarmForTheme）
        live = java.lang.ref.WeakReference(this)
        // 从消息通知「打开 DSH」进来 → 该条消息视为已读（v1.18.0）
        markMsgRead(intent)

        // 主题壁纸叠放（v1.25.0）：场景矢量 + 52% 立绘，与主界面同一套规则；
        // 网页区透明叠在其上，DSH Web 空隙处透出壁纸与鲸鱼娘
        val root = FrameLayout(this)
        rootView = root
        root.addView(ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            val wp = android.util.TypedValue()
            theme.resolveAttribute(R.attr.dshWallpaper, wp, true)
            setImageResource(
                if (wp.resourceId != 0) wp.resourceId else R.drawable.bg_whale)
        }, FrameLayout.LayoutParams(-1, -1))
        val themeKey = ThemePrefs.KEYS[ThemePrefs.current(this)]
        val pose = when (themeKey) {
            "day" -> R.drawable.pose_maid to android.view.Gravity.END
            "night" -> R.drawable.pose_serious to android.view.Gravity.END
            "sakura" -> R.drawable.pose_shy to android.view.Gravity.START
            "matcha" -> R.drawable.pose_confused to android.view.Gravity.END
            "starry" -> R.drawable.pose_starry to android.view.Gravity.START
            "caramel" -> R.drawable.pose_cheerful to android.view.Gravity.END
            else -> 0 to android.view.Gravity.END
        }
        if (pose.first != 0) {
            val poseView = ImageView(this).apply {
                setImageResource(pose.first)
                scaleType = ImageView.ScaleType.FIT_XY
            }
            root.addView(poseView, FrameLayout.LayoutParams(1, 1).apply {
                gravity = android.view.Gravity.BOTTOM or pose.second
            })
            poseView.post {
                val h = (root.height * 0.52f).toInt()
                if (h > 1) {
                    val lp = poseView.layoutParams as FrameLayout.LayoutParams
                    lp.width = (h * 935f / 1682f).toInt()
                    lp.height = h
                    poseView.layoutParams = lp
                }
            }
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            // targetSdk 34 = 传统 inset：DecorView 已把状态栏让掉，这里**不能**再 fitsSystemWindows（会双份）。
        }
        // v1.33.43（用户 m08435「顶部的标签栏风格和我们整体有点不搭」+ m08451 圈定
        //   「显示 DSH 网页·笔电 和 关闭按钮那个标签栏」）：旧顶栏是一行裸文字直接浮在
        //   壁纸色上、关闭钮单独一颗胶囊——既没有底板也和主页的卡片语言脱节。
        //   改成**浮动卡片条**：与消息卡片同源（80% 卡底色 + 1dp 主题描边 + 18dp 圆角），
        //   左侧补一枚主题色鲸鱼标（对应主页顶部头像的位置），右侧关闭钮收进同一条卡片里。
        //   ★ v1.33.44（用户 m09845「顶部栏还有一圈灰色的背景」）：首版做成「浮动圆角卡片 +
        //   四周 10dp 外边距」，实机上一圈灰 = 外边距露出的**壁纸**（浅色主题壁纸 #EEEDF3，
        //   而下方网页玻璃是 #F8F7FC，差一档就成了一道灰框）。⇒ 改**通栏**：左右顶到屏幕边、
        //   零外边距，只留 1dp 底部细线。没有缝就没有灰。
        //   ⚠ 动画：setBarShown 是把 topBar 的 height 收/放到 0，通栏后 barBox 仍只做这件事。
        val barBox = FrameLayout(this)
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            // v1.33.32（用户 m03322/m03479 圈定这块原生顶栏）：97.5dp → 48dp。
            // 状态栏 inset 改由 root 的 fitsSystemWindows 承担（bar 不再被顶到状态栏下方），
            // 标题 16sp→13sp，关闭钮去默认 minHeight（实测原 bar 390px=97.5css，其中
            // Button 默认 48dp minHeight + 10/6 padding 占大头）。
            setBackgroundResource(R.drawable.bg_bar)
            // v1.33.44：去掉 elevation —— 圆角卡片那版留下的投影在浅色壁纸上就是一圈灰；
            // 通栏 + 1dp 底线已经足够分层，不需要影子。
            setPadding(dp(14), dp(6), dp(8), dp(6))
        }
        // 主题色鲸鱼标：纯粹的身份标记，和主页顶部那只头像呼应（不吃点击）
        bar.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_stat_whale)
            setColorFilter(c(R.attr.dshAccent))
            alpha = 0.9f
            layoutParams = LinearLayout.LayoutParams(dp(17), dp(17)).apply {
                rightMargin = dp(8)
            }
        })
        val tv = TextView(this).apply {
            text = "DSH 网页"
            textSize = 13.5f
            setTextColor(c(R.attr.dshTextPrimary))
            setTypeface(android.graphics.Typeface.DEFAULT_BOLD)
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        titleView = tv
        bar.addView(tv)
        // v1.34.13（用户 m01157）：热复用之后必须留一个「我就是要重新拉一次」的出口 ⇒ 顶栏加「刷新」；
        // 「关闭」同时改成收后台保温（见 leaveWarm），页面与 WebSocket 不销毁，下次进来秒开。
        bar.addView(Button(this).apply {
            text = "刷新"
            textSize = 12f
            setBackgroundResource(R.drawable.bg_pill)
            setTextColor(c(R.attr.dshAccent))
            stateListAnimator = null
            minHeight = 0
            minimumHeight = 0
            minWidth = 0
            minimumWidth = 0
            setPadding(dp(13), dp(4), dp(13), dp(4))
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(10) }
            setOnClickListener { manualRefresh() }
        })
        bar.addView(Button(this).apply {
            text = "关闭"
            textSize = 12f
            setBackgroundResource(R.drawable.bg_pill)
            setTextColor(c(R.attr.dshAccent))
            stateListAnimator = null
            minHeight = 0
            minimumHeight = 0
            minWidth = 0
            minimumWidth = 0
            setPadding(dp(13), dp(4), dp(13), dp(4))
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(10) }
            setOnClickListener { leaveWarm() }
        })
        // v1.33.44：通栏——零外边距，bar 自己铺满整行宽度
        barBox.addView(bar, FrameLayout.LayoutParams(-1, -2))
        content.addView(barBox)
        topBar = barBox
        contentView = content

        // 页面实例本体在 buildPage() 里：一台 DSH 一块 WebView（v1.34.16，用户 m01723）
        buildPage(DshHosts.hostOf(intent?.getStringExtra("url") ?: ""))
        buildShell()
        startFirstPage(savedInstanceState)
    }

    /**
     * 造「这台 host」的 WebView 实例并登记成活动页。
     * 下面这一整块是从原 onCreate 里原样搬来的（一字未改逻辑），只有三处不同：
     *   · `web = WebView(...)` → `val w = WebView(...)`，块尾接到 owner 上
     *   · 建之前先 pages[key]=owner; activeKey=key ⇒ 块里那些走 facade 的状态都落在这一页
     *   · 页面上自己触发的回调（标题、会话回传、顶栏）按 owner 归位，后台页不串台
     */
    private fun buildPage(key: String): Page {
        val owner = Page(key)
        pages[key] = owner
        activeKey = key
        // 第一页就是屏幕上那页；后面建的页先挂成 GONE，由 setPage 决定谁可见
        if (pages.size == 1) shownKey = key
        owner.touchedAt = android.os.SystemClock.elapsedRealtime()
        // 深色三档：仅所选主题为深色时开，浅色主题保持亮页（v1.12.0）
        val dark = ThemePrefs.KEYS[ThemePrefs.current(this)] in setOf("night", "starry")
        val w = WebView(this).apply {
            // v1.33.1：调试浮层开着时顺带打开 WebView 远程调试 + 控制台转发（tag dshweb），
            // 这样能用 USB/adb 从电脑直接连进手机里那个页面读真实 DOM 与生效样式。
            if (DiagPrefs.on(this@WebActivity)) {
                android.webkit.WebView.setWebContentsDebuggingEnabled(true)
                android.util.Log.d("dshweb", "WebView 远程调试已开（chrome://inspect 可连）")
            }
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            // v1.33.32：网页 → 原生的单向桥（Quick Return 顶栏，见注入段 __bwQR）。
            // 只暴露一个方法、@JavascriptInterface 注解（API17+ 安全模型），页面自托管无注入面。
            addJavascriptInterface(object {
                @android.webkit.JavascriptInterface
                fun barShow(show: Boolean) {
                    runOnUiThread { if (owner.key == shownKey) setBarShown(show) }
                }

                // v1.33.39（用户 m06190）：页面把「当前停留的对话」报上来，按宿主存盘，
                // 供下次进程被杀后恢复。DSH Web 切会话**不写 URL**（无路由，且 revealFromHash
                // 会 replaceState 抹掉片段），所以只能由页面侧读 DOM 再回传。
                @android.webkit.JavascriptInterface
                fun saveSess(sid: String?) {
                    // v1.34.16：JS 桥是从 JS 线程打进来的，且后台那台也会报，
                    // 先归位到它自己那页再写状态。
                    try { withPage(owner) {
                        val v = sid ?: return
                        if (v.isEmpty()) return
                        // ★ v1.33.41（用户 m07251）：一旦落到目标会话，立刻解除闸门与复核——
                        //   之后用户再手动切走，写盘必须照常进行（否则会「切了不生效」）。
                        if (restoreTarget.isNotEmpty() && v == restoreTarget) {
                            android.util.Log.d("dshsess", "landed v=$v (gate off)")
                            restoreTarget = ""
                        }
                        // ★ v1.33.41（用户 m07251）：本次进入是「恢复到某会话」时，页面落地前的
                        //   过渡会话**不许覆盖存盘值**。窗口取 8s（页面首屏 + revealFromHash 轮询
                        //   都在这之内完成）；超过窗口就认页面为准，避免卡死在旧值上。
                        if (restoreTarget.isNotEmpty() && v != restoreTarget &&
                            System.currentTimeMillis() - restoreAt < 8000L
                        ) {
                            // 只拦第一次（页面自己渲染出来的过渡会话）。用户手动切走属第二次，
                            // 必须放行，否则「进来后立刻切对话」会存不上（v1.33.41）。
                            if (restoreSkip == 0) {
                                restoreSkip = 1
                                android.util.Log.d("dshsess", "skip save (restoring) v=$v want=$restoreTarget")
                                return
                            }
                            android.util.Log.d("dshsess", "user switch while restoring, accept v=$v")
                            restoreTarget = ""
                        }
                        val u = lastUrl
                        val host = if (u.isEmpty()) "" else DshHosts.hostOf(u)
                        if (host.isEmpty()) return
                        DshHosts.saveLastSess(this@WebActivity, host, v)
                        android.util.Log.d("dshsess", "save host=$host sess=$v")
                    } } catch (e: Exception) {
                    }
                }
            }, "bwNative")
            // 去掉 Mobile 标记，DSH Web 按桌面版渲染（v1.9.8）
            settings.userAgentString =
                settings.userAgentString?.replace(" Mobile", "")?.replace("; wv", "")
            // 网页透明，让主题壁纸从空隙透出（v1.25.0）
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
            if (Build.VERSION.SDK_INT >= 33) {
                settings.isAlgorithmicDarkeningAllowed = dark
            } else if (Build.VERSION.SDK_INT >= 29) {
                @Suppress("DEPRECATION")
                settings.forceDark =
                    if (dark) WebSettings.FORCE_DARK_ON else WebSettings.FORCE_DARK_OFF
            }
            // 26–28 无框架深色 API，不动
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?, request: WebResourceRequest?
                ): Boolean {
                    val u = request?.url ?: return false
                    val s = u.scheme ?: return false
                    if (s == "http" || s == "https") return false
                    // 站外协议（intent://、mailto: 等）交还系统
                    try { startActivity(Intent(Intent.ACTION_VIEW, u)) } catch (e: Exception) { }
                    return true
                }

                override fun onPageStarted(
                    view: WebView?, url: String?, favicon: android.graphics.Bitmap?
                ) {
                    // 新的一次导航＝新的一次尝试：成败由回调重新判定（v1.32.8）
                    withPage(owner) {
                        loadErrored = false
                        url?.let {
                            if (it.startsWith("http")) {
                                lastUrl = it
                                owner.url = it
                            }
                        }
                        // 页内跳去别的机器（如下载链、跨实例链接）时标题跟着换（v1.30.0）。
                        // v1.34.16：只有屏幕上那页的跳转才动顶栏，后台那台换页不许抢标题。
                        url?.let { if (onScreen) applyInstanceLabel(it) }
                    }
                }

                // 主框架加载失败 → 人设错误页（v1.12.0）+ 退避自动重试（v1.32.8）
                override fun onReceivedError(
                    view: WebView?, request: WebResourceRequest?, error: WebResourceError?
                ) {
                    if (request?.isForMainFrame == true) {
                        withPage(owner) {
                            loadErrored = true
                            showError()
                            scheduleRetry("onReceivedError")
                        }
                    }
                }

                override fun onReceivedHttpError(
                    view: WebView?, request: WebResourceRequest?,
                    errorResponse: WebResourceResponse?
                ) {
                    if (request?.isForMainFrame == true &&
                        (errorResponse?.statusCode ?: 0) >= 500
                    ) {
                        withPage(owner) {
                            loadErrored = true
                            showError()
                            scheduleRetry("onReceivedHttpError")
                        }
                    }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    // v1.34.16：后台那块 WebView 加载完也走这里，先归位到它自己那页再判
                    withPage(owner) {
                        // 加载成功才清退避；错误页也会走到这里，所以要靠 loadErrored 区分（v1.32.8）
                        if (loadErrored) {
                            scheduleRetry("onPageFinished(error-page)")
                        } else {
                            retryAttempt = 0
                            cancelRetry()
                        }
                        hideError()
                        // ★ v1.33.41（用户 m07251）：本次是「恢复到某会话」就复核落地，没到就补切。
                        recheckRestoreTarget()
                        // 断网期间页面重载过 → 横幅要重新挂上（页面 DOM 是新的）
                        if (offline) showNetBanner()
                    }
                    // 窄屏（≤1023px）修补（v1.32.5）：
                    //   ① 提问卡头部允许换行 + 问题文字占满整行（同 v1.32.2 的做法，但只在窄屏生效）。
                    //   ② 侧栏展开态改成浮层：中心列不被 280px 侧栏压缩，浮层盖在内容上、可滚动、
                    //      点浮层之外的内容区自动收起。
                    //   ③ 关键修复（v1.32.4）：把侧栏祖先链上的 backdrop-filter/filter/transform/contain
                    //      中和掉，并让承载侧栏的 BynINW_sidebarCol overflow:visible。原因：本文件的玻璃化
                    //      注入会给该列加 backdrop-filter:blur(12px)，而 backdrop-filter 会让元素成为
                    //      fixed 后代的包含块 —— 于是 position:fixed 的浮层被锚定在那个 56px 宽、
                    //      overflow:hidden 的网格列里，真机上只画出 56px 一条（getBoundingClientRect 仍
                    //      报 280px，所以只量 computed style 会误判成好的）。
                    //   ④ 展开态面板底色加到 92% 不透明（v1.32.5）：v1.32.4 去掉毛玻璃后，背后聊天文字会
                    //      透上来和侧栏条目混在一起；bwPanelBg() 按当前 computed 色相把 alpha 调到 0.92
                    //      （收起态/桌面宽度仍是毛玻璃的 0.45），并给展开态加 box-shadow 造层次。
                    //      注意玻璃化注入用的是**内联** !important，优先级高于样式表，所以那一步必须
                    //      跳过展开态面板（见下方 skipBg），中间不能只靠样式表压。
                    //   ⑤ 全部规则限定在 @media (max-width:1023px)，桌面宽度零改动。
                    //   ⑥ v1.32.7 修 QA FINDING-1/3（只动这段注入）：
                    //      F1 大字体（font_scale 1.5）：会话标题截断后与时间戳贴死（"…3h" 无间隙）、
                    //        列表末行被底部 Settings 页脚/渐隐压住 → 标题钉死可收缩、时间戳钉死不可收缩并
                    //        留 8px 左间距、滚动列表补 40px 底部留白（上游 hIlkoa_time 本就有 flex-shrink:0。
                    //        注意 [class*='_9lTDKa_list'] 同时命中外层 listArea（不可滚，pb 把裁切折线抬离
                    //        页脚 40px）与真滚动容器 list（pb 给末行滚到底的余量）；1.5 档内容高于视口本来
                    //        就要滚，修完滚到底末行完整露出、距 Settings 顶余量充足）。
                    //      F3 命中区：7 个图标按钮 28×28/23×23/17×23 → 命中框按"相邻中心距"封顶、
                    //        只纵向给 40（QA-ROUND-v1.32.7 FINDING-1/2/3 的教训：横向无脑 40 会让
                    //        相邻框互叠，点 A 的中心实测触发 B——elementFromPoint + 真点击双证据）。
                    //        手法仍是"放大+等量负 margin"，margin box 逐像素不变、整行零位移：
                    //        · 侧栏 Workspaces 行三钮（中心距 32）：min 32×40、margin -6 -2 → 相切零重叠；
                    //        · 头部 Open-in/More-ways 分体钮（实测盒中心距仅 20.2）：main 保自然宽 23、
                    //          chevron min-width:20 且 left margin +1.3（把框推到 main 右缘恰好相切，
                    //          分体钮相邻、纯负 margin 必咬 1.3px）、高都 40——物理上放不进两个 40 宽，
                    //          宽度按中心距封顶（QA 建议）；
                    //        · Agent Team 触发器：撤掉横向扩张（带标签态自然宽 85 已够宽，横向负 margin
                    //          会把框伸进面板/邻居——FINDING-3 的死区+打架），只留纵向 -6 给 40 高；
                    //        · 面板 Collapse 钮与收起态轨道钮无同排邻居，保持 40×40。
                    //          ⚠ 该前提在 CSS360（v1.32.8 起的基线）下不成立——见 F5。
                    //        FINDING-4 那批（More actions 等）本轮不动：它们间距也挤，扩了重演同一个洞。
                    //      F5 命中区（v1.32.15，QA-A14 P1 的 App 侧残留）：v1.32.7 那句"面板 Collapse 钮
                    //        无同排邻居"在 360 宽下是错的。展开态侧栏被改成浮层后，中心列被压到 304、
                    //        头部控件整体左移（实测 智能体团队 203.8→231.8、Open-in 234.6→257.6、
                    //        More-ways 258.9→278.9），而 toggle 的自然盒是 240→268 ⇒ **上游本身就压在一起**；
                    //        再叠加 min-width:40 + margin:-6 的外扩 ⇒ 命中框 234→274，与 Open-in 的
                    //        命中框重叠 23.0px（与 More-ways 15.1px）——实测 elementFromPoint 在
                    //        Open-in 视觉中心 (246.1,25.5) 拿到的是 toggle 而非 Open-in（真页面 + 真注入复现）。
                    //        修法：**展开态**把 toggle 的命中框收回自然宽（28×28，右缘 268 < 浮层右缘 280，
                    //        不再越出面板侵入内容列控件条带）；**收起态（56px 轨道）无同排邻居，40×40 一字不动**。
                    //        实测：展开态重叠 23.0→17.6（残余部分来自上游版面，App 侧无法清零）、toggle 中心/四边
                    //        自命中全 OK；收起态 toggle 仍 40×40、轨道 6 钮 selfHit 6/6 不回归。
                    //        诚实边界：展开态下 Open-in 等 header 控件在 360 宽下**本来就被 280px 浮层盖住**
                    //        （浮层 z-index:60、覆盖 x≤280），用户点不到它们 ⇒ 本修**不声称"消除了用户误触"**，
                    //        只消除命中框越界这一 App 侧缺陷（QA-A14 的判据本身）。
                    //      红线自查：玻璃化大容器 transparent 分支（壁纸唯一通道）没碰；280/0.92/56 没动。
                    // 选择器用 [class*=] 属性包含匹配，不硬编码 CSS-module 哈希；注入幂等（按 id 查重），
                    // 监听器另有标记，onPageFinished 多次触发不会重复挂。
                    // 1.34.24：注入 JS 已迁到 assets/inject_narrow.js（原 ~22.9KB Kotlin 字符串链；逐行设计注释见 git d25f840/1.34.23 的 WebActivity.kt）。
                    view?.evaluateJavascript(assetJs("inject_narrow.js"), null)
                    // HTML 预览兜底（v1.34.17，见 docFrameJs 注释）：DSH 的预览用 blob: iframe，
                    // Android WebView 不加载这种帧 ⇒ 改写成 srcdoc。自带 observer，晚开的 tab 也补得上。
                    view?.evaluateJavascript(docFrameJs(), null)
                    // APNG 预览修复（v1.34.18，DSH 侧栏文档预览「无法显示这张图片」）：
                    // 官方 ImageBody 用 <img decoding='async' onLoad onError>，不支持 APNG **异步**解码的核
                    // （Chrome 106 起才支持；用户 iQOO 13 的 vivo 系统 WebView 走 async 必 onError）直接
                    // setState('failed') 落到占位文案——图本身首帧是能解的。该面板是 DSH 前端画的、官方包
                    // 改不动，修法归我们注入层：认 surface 仍 hidden 且 img.naturalWidth===0 的失败/loading 态
                    // （loading 重试无害），改 decoding='auto'、removeAttribute('src') 后**原 URL 重设**再解一次；
                    // load 成功后官方 React 自己回 ready 显示（React 只 diff prop 与 prevProps，不会把
                    // 我们改的 src/decoding 还原）。⚠️ 别给 src 追加 query——预览 src 是 blob:（官方
                    // ImageBody createObjectURL），blob:?x=1 是非法 URL，1.34.18 真机就这么白修的（§7.66.1）。
                    // 1.6s 后解码宽仍 0（核真不支持 APNG）就把 [role=alert] 文案改成「请用 GIF/WebP」具体提示。
                    // 自带 observer，晚开的 tab / 切走的预览面板补得上。
                    view?.evaluateJavascript(apngFixJs(), null)
                    // 网页玻璃化（v1.25.1）：全屏画布全透，卡片/侧栏/气泡降为 45% 半透
                    // 注意（v1.32.6）：大容器(>50%视口)必须走 else 的**互斥**分支设 transparent——
                    // 这是壁纸能透出来的唯一原因。v1.32.5 重构 skipBg 时丢了 else，
                    // 大容器先 transparent 再被 45% 覆盖，frame/中心列/包裹层每层 45% 白
                    // 叠成 ~91% 白，壁纸整个消失（真机+模拟器都复现，只看面板截图没看出来）。
                    // 注意（v1.32.4）：BynINW_sidebarCol / BynINW_frame 上不加 backdrop-filter ——
                    // 它会让该元素成为 fixed 后代的包含块，把窄屏侧栏浮层锚死在被裁剪的网格列里
                    // + 毛玻璃模糊，壁纸全程可见且文字清晰；CSSOM 写内联样式（页面 CSP
                    // 拦动态 style 标签），MutationObserver 让后渲染的元素也自动玻璃化，
                    // 纱罩深浅按网页文字亮度自动选（深色页配深纱、浅色页配白纱）
                    // 1.34.24：玻璃化/增量脏扫注入 JS 已迁到 assets/inject_glass.js；__DSH_DIAG_ON__ 在此按 DiagPrefs 烘成 true/false（等价旧 Kotlin 字符串插值）。
                    view?.evaluateJavascript(
                        assetJs("inject_glass.js").replace("__DSH_DIAG_ON__", if (DiagPrefs.on(this@WebActivity)) "true" else "false"),
                        null)
                }
            }
            // 上传与下载（v1.19.0）：
            // WebChromeClient——<input type=file> 弹系统文件选择器，顺带恢复 JS alert/confirm
            webChromeClient = object : WebChromeClient() {
                // 调试浮层开着时把网页 console 引到 logcat（tag dshweb），关掉就完全静默
                override fun onConsoleMessage(m: android.webkit.ConsoleMessage): Boolean {
                    if (DiagPrefs.on(this@WebActivity))
                        android.util.Log.d("dshweb", (m.sourceId()?.substringAfterLast('/') ?: "") + " " + m.lineNumber() + " " + m.message())
                    return true
                }
                override fun onShowFileChooser(
                    webView: WebView?, cb: ValueCallback<Array<Uri>>?,
                    params: FileChooserParams?
                ): Boolean {
                    if (cb == null) return false
                    fileCb = cb
                    // 不做 acceptType 过滤：DSH Web 上传本就任意文件，*/* 最稳
                    val pick = Intent(Intent.ACTION_GET_CONTENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        setType("*/*")
                        putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                    }
                    return try {
                        startActivityForResult(
                            Intent.createChooser(pick, "选择文件"), REQ_FILE); true
                    } catch (e: Exception) { fileCb = null; false }
                }
            }
            // DownloadListener——APK 等非网页内容 WebView 渲染不了会无声吞掉。
            // v1.21.1：OriginOS 的系统 DownloadManager 常静默卡死（enqueue 成功但永远不动，
            // 1.21.0 上架实锤），改为 OkHttp 自下载落 MediaStore Downloads（下载列表仍可见），
            // 完成直接拉安装器；API<29 无 MediaStore.Downloads，退回系统 DownloadManager
            setDownloadListener { u, ua, cd, mime, _ ->
                try {
                    // guessFileName 会被 octet-stream 之类泛型 MIME 带偏成 .bin
                    // （.apk 不在系统 MIME 表）；URL 路径自带扩展名时直接信 URL（v1.19.1）
                    val seg = Uri.parse(u).path?.substringAfterLast('/') ?: ""
                    val name = if (seg.contains('.')) seg
                               else URLUtil.guessFileName(u, cd, mime)
                    if (Build.VERSION.SDK_INT >= 29) {
                        val app = applicationContext
                        val main = android.os.Handler(android.os.Looper.getMainLooper())
                        android.widget.Toast.makeText(
                            this@WebActivity, "开始下载 $name", android.widget.Toast.LENGTH_SHORT
                        ).show()
                        Thread {
                            var dlUri: Uri? = null
                            try {
                                val rq = okhttp3.Request.Builder().url(u)
                                    .header("User-Agent", ua ?: "").build()
                                okhttp3.OkHttpClient().newCall(rq).execute().use { resp ->
                                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                                    val values = android.content.ContentValues().apply {
                                        put(android.provider.MediaStore.Downloads.DISPLAY_NAME, name)
                                        put(android.provider.MediaStore.Downloads.MIME_TYPE,
                                            mime ?: "application/octet-stream")
                                        put(android.provider.MediaStore.Downloads.IS_PENDING, 1)
                                    }
                                    dlUri = app.contentResolver.insert(
                                        android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                                        values) ?: error("MediaStore insert 失败")
                                    app.contentResolver.openOutputStream(dlUri!!)!!.use { dst ->
                                        resp.body!!.byteStream().use { src -> src.copyTo(dst) }
                                    }
                                    values.put(
                                        android.provider.MediaStore.Downloads.IS_PENDING, 0)
                                    app.contentResolver.update(dlUri!!, values, null, null)
                                }
                                if (name.endsWith(".apk", true)) {
                                    val install = Intent(Intent.ACTION_VIEW)
                                        .setDataAndType(
                                            dlUri, "application/vnd.android.package-archive")
                                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or
                                            Intent.FLAG_ACTIVITY_NEW_TASK)
                                    try { app.startActivity(install) }
                                    catch (e: Exception) {
                                        main.post {
                                            android.widget.Toast.makeText(app,
                                                "下载完了，但拉不起安装器(${e.javaClass.simpleName})，" +
                                                "去下载列表手动装", Toast.LENGTH_LONG).show()
                                        }
                                    }
                                }
                            } catch (e: Exception) {
                                if (dlUri != null) try {
                                    app.contentResolver.delete(dlUri!!, null, null)
                                } catch (_: Exception) { }
                                main.post {
                                    android.widget.Toast.makeText(app,
                                        "下载失败: ${e.javaClass.simpleName} ${e.message ?: ""}",
                                        Toast.LENGTH_LONG).show()
                                }
                            }
                        }.start()
                    } else {
                        var n = name
                        val dir = Environment.getExternalStoragePublicDirectory(
                            Environment.DIRECTORY_DOWNLOADS)
                        if (java.io.File(dir, n).exists()) {
                            val dot = n.lastIndexOf('.')
                            n = if (dot > 0)
                                n.substring(0, dot) + "-" + System.currentTimeMillis() / 1000 +
                                    n.substring(dot)
                            else n + "-" + System.currentTimeMillis() / 1000
                        }
                        val req = DownloadManager.Request(Uri.parse(u))
                        req.addRequestHeader("User-Agent", ua ?: "")
                        req.setTitle(n)
                        req.setNotificationVisibility(
                            DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                        req.setDestinationInExternalPublicDir(
                            Environment.DIRECTORY_DOWNLOADS, n)
                        getSystemService(DownloadManager::class.java).enqueue(req)
                        android.widget.Toast.makeText(
                            this@WebActivity, "开始下载 $n", android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                } catch (e: Exception) {
                    // 兜底：交系统浏览器处理
                    try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) }
                    catch (_: Exception) { }
                }
            }
        }
        owner.web = w
        owner.url = w.url ?: ""
        attachPage(owner)
        // 验收判据：这台第一次建实例（切回来时不该再有这条）
        android.util.Log.d("dshpage", "new host=" + key + " pages=" + pages.size)
        return owner
    }

    /** 外壳收尾：错误层 + 页面容器 + setContentView（只在第一页之后跑一次） */
    private fun buildShell() {
        // 错误层：盖在 WebView 上的叠放层，默认隐藏（v1.12.0）
        val layer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            setBackgroundColor(c(R.attr.dshBgPage))
            addView(ImageView(this@WebActivity).apply {
                setImageResource(R.drawable.pet_idle)
            }, LinearLayout.LayoutParams(dp(110), dp(110)))
            val tv = TextView(this@WebActivity).apply {
                textSize = 14f
                gravity = Gravity.CENTER
                setTextColor(c(R.attr.dshTextSecondary))
                setPadding(0, dp(16), 0, dp(16))
            }
            errText = tv
            addView(tv, LinearLayout.LayoutParams(-2, -2))
            addView(Button(this@WebActivity).apply {
                text = "重试"
                textSize = 12f
                setBackgroundResource(R.drawable.bg_pill)
                setTextColor(c(R.attr.dshAccent))
                stateListAnimator = null
                setPadding(dp(20), dp(8), dp(20), dp(8))
                setOnClickListener {
                    // 手动重试＝兜底（v1.32.8）：取消已排期的退避、清零计数，避免和自动重试打架
                    cancelRetry()
                    retryAttempt = 0
                    loadErrored = false
                    hideError()
                    val target = currentUrl()
                    if (target.isNotEmpty()) loadFresh(target)
                }
            })
        }
        errorLayer = layer
        val box = FrameLayout(this)
        webBox = box
        activePage?.let { attachPage(it) }
        box.addView(layer, FrameLayout.LayoutParams(-1, -1))
        contentView?.addView(box, LinearLayout.LayoutParams(-1, -1))
        rootView?.addView(contentView, FrameLayout.LayoutParams(-1, -1))
        setContentView(rootView)
    }

    /** 首屏加载与「回到上次停留的对话」那套（原 onCreate 后半段原样搬来） */
    private fun startFirstPage(savedInstanceState: Bundle?) {
        watchNetwork()

        val url0 = intent?.getStringExtra("url") ?: ""
        if (url0.isEmpty()) { finish(); return }
        // ★ v1.33.39（用户 m06190）：重新进入时回到「用户最后手动进入的对话」。
        //   旧行为：进程被系统回收后由任务快照重建（savedInstanceState != null），
        //   onCreate 拿到的还是**当初那条推送通知**的 intent ⇒ 总是弹回推送的会话，
        //   把用户后来自己切过去的那个对话丢掉。
        //   判据只用 savedInstanceState：!= null ⇒ 这是「回来」，用存盘的会话重写片段；
        //   == null ⇒ 新点一次通知（进程已死也是新任务栈）⇒ 必须尊重 intent，仍进推送会话。
        //   活着时点通知走 onNewIntent，不经过这里，也不受影响。
        //   重写方式沿用 host-plugin 既有的 `#session-<uuid>` 协议（client.js revealFromHash
        //   认这个形态，切完自己 replaceState 抹掉），所以不需要新增页面侧钩子。
        // ★ v1.33.40（用户 m06924）：「进入哪台 DSH」选择器也要落到该设备上次的对话。
        //   它与「看这条消息」的区别靠 intent extra revive=true 传递。注意 hosts 里存的
        //   URL **本来就带 #session-<uuid>**（推送时 host-plugin 的 webUrl(sessionId) 拼的，
        //   那是「最后一次推送」的会话，不是「最后一次停留」的），所以 revive 时不能因为
        //   「已有片段」就跳过，必须整段改写——restoreSessUrl 保证只换 fragment。
        //   消息卡片的链接（MainActivity 的另外两处 openWebUrl）不传 revive，精确落点不受影响。
        val revive = intent?.getBooleanExtra("revive", false) == true
        val wantRestore = savedInstanceState != null || revive
        val url = if (wantRestore) restoreSessUrl(url0) else url0
        // ★ v1.33.41（用户 m07251）：把「本次应该落到的会话」记下来，供 saveSess 的写盘
        //   窗口闸与 onPageFinished 的落地复核使用（见 restoreTarget 定义处）。
        //   ⚠ 只在「确实要恢复」时设：点推送进来看的是那条消息的会话，用户随后马上切走
        //   必须立刻能存盘，不能被闸门误拦。
        restoreTarget = if (wantRestore) sessOfUrl(url) else ""
        restoreAt = System.currentTimeMillis()
        restoreSkip = 0
        restoreCanceled = false
        applyInstanceLabel(url)
        lastUrl = url
        // v1.34.13：新建窗口这条路必然要加载，改走 loadFresh 只为登记 host+token 供热复用判定
        loadFresh(url)
    }

    /** 从 URL 片段里取出会话 id（v1.33.41）。没有片段/形态不合法返回空串。 */
    private fun sessOfUrl(url: String): String {
        val raw = url.substringAfter('#', "").trim()
        if (raw.isEmpty()) return ""
        return if (Regex("^session-[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$", RegexOption.IGNORE_CASE).matches(raw)) raw else ""
    }

    /** ★ v1.33.41（用户 m07251）：落地复核与兜底补切。
     *  场景：本次进入本应落到 restoreTarget，但页面自己先渲染出别的会话（服务器默认会话 /
     *  上一次推送的会话），且 host-plugin 的 revealFromHash 因片段被抹掉/侧栏判定失败而没切过去。
     *  做法：两拍（2.5s、7s）读 DOM 的 data-conversation-session；还不是目标就 `location.hash`
     *  补一次——revealFromHash 挂了 hashchange 监听，片段一变就重新切（切完它自己 replaceState）。
     *  只在本 Activity 明确要恢复时才动手，正常打开/推送落点完全不受影响。 */
    private fun recheckRestoreTarget() {
        val want = restoreTarget
        if (want.isEmpty()) return
        val jsOk = "(function(){var e=document.querySelector('[data-conversation-session]');" +
            "var v=e?String(e.getAttribute('data-conversation-session')||''):'';" +
            "return v||'none';})()"
        val jsForce = "(function(){try{location.hash='" + want + "';}catch(e1){}return 'forced';})()"
        val pg = activePage ?: return
        for (delay in longArrayOf(2500L, 7000L)) {
            ui.postDelayed({ withPage(pg) {
                // 三重闸（v1.34.3）：(1) 目标已落地（saveSess 会清空 restoreTarget）；
                // (2) 又要求恢复别的会话（want 已过期）；(3) 用户已动手（碰屏幕或切过会话）。
                if (restoreTarget != want || restoreCanceled) {
                    android.util.Log.d("dshsess", "recheck skip want=" + want + " now=" + restoreTarget + " canceled=" + restoreCanceled)
                    return@postDelayed
                }
                try {
                    web?.evaluateJavascript(jsOk) { r ->
                        val got = (r ?: "").trim().trim('"')
                        android.util.Log.d("dshsess", "recheck want=" + want + " got=" + got)
                        if (got == want) {
                            restoreTarget = ""
                            return@evaluateJavascript
                        }
                        if (restoreTarget != want || restoreCanceled) return@evaluateJavascript
                        web?.evaluateJavascript(jsForce, null)
                        restoreTarget = ""
                    }
                } catch (e: Exception) {
                }
            } }, delay)
        }
    }

    /** 把「上次停留的会话」拼回 URL 片段（v1.33.39，用户 m06190）。
     *  只换/加 fragment，绝不动 path 与 query（DSH Web 的 token 在路径里）。
     *  取不到存盘值或形态不合法就原样返回——退化为旧行为，不会打不开页面。 */
    private fun restoreSessUrl(url: String): String {
        return try {
            val host = DshHosts.hostOf(url)
            val sid = DshHosts.lastSess(this, host)
            if (sid.isEmpty() || !Regex("^session-[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$", RegexOption.IGNORE_CASE).matches(sid))
                return url
            val base = url.substringBefore('#')
            android.util.Log.d("dshsess", "restore host=$host sess=$sid")
            // 已有片段就整段替换（DSH 页面常态是无片段，这里只是兜底）
            base + "#" + sid
        } catch (e: Exception) {
            url
        }
    }

    /** 标题栏与最近任务标签带上实例名（v1.30.0）：
     *  按 host:port 反查实例清单，查不到退化为 host:port——工作 VM 还是本地台式机一眼可辨。
     *
     *  v1.34.11（用户 m134171）：名字要**跟随创建二维码时设的机器名**。那份名字在 `Devices`
     *  （配对/重扫时写入、改名即更新），而 `DshHosts` 是推送 `#name` 喂的另一份，两者可能不一致。
     *  所以这里以 `Devices` 为准，只在它没有这台时退回 `DshHosts`。 */
    private fun applyInstanceLabel(url: String) {
        if (url.isEmpty()) return
        val id = DshHosts.hostOf(url)
        val name = try {
            Devices.nameForWeb(this, url).ifEmpty {
                DshHosts.all(this).firstOrNull { it.id == id }?.name ?: ""
            }
        } catch (e: Exception) {
            ""
        }.ifEmpty { id }
        titleView?.text = "DSH 网页 · $name"
        // 最近任务卡片标题同步——多开时也能分清哪张是哪台
        title = "DSH · $name"
    }

    /** 错误页：睡觉鲸鱼 + 主机名 + 重试胶囊（v1.12.0） */
    private fun showError() {
        val u = web?.url ?: ""
        val host = try { Uri.parse(u).host } catch (e: Exception) { null } ?: u
        // v1.34.16：后台那块 WebView 报错也只登记在它自己那页，别把错误层盖到屏幕上那页
        if (!onScreen) return
        errText?.text = "连不上这台机器\n$host\n可能它睡着了或网络断了"
        errorLayer?.visibility = View.VISIBLE
    }

    private fun hideError() {
        if (!onScreen) return
        errorLayer?.visibility = View.GONE
    }

    // ---- 网络感知（v1.32.8）------------------------------------------------------------
    // 离线横幅：注入到网页 DOM 里（不是原生层），因为原生错误层只在"加载失败"时出现，
    // 而断网时页面往往还好好儿地渲染着（WebSocket 断了、或用的是缓存），用户需要立刻看到提示。
    // 命中区纪律（verify/TESTER.md 规则 6）：横幅 fixed 在顶部、z-index 最高，但 **pointer-events:none**
    // —— 它压在页面头部一排图标按钮上时，点击事件照样穿透给下面的按钮（elementFromPoint 也返回按钮），
    // 所以不会出现"看着能点、点了没反应"；这条要用 elementFromPoint + 真实输入双证来验。
    private fun bannerJs(show: Boolean): String {
        val id = "bw-net-banner"
        return if (show) {
            "(function(){var d=document.getElementById('$id');" +
                "if(!d){d=document.createElement('div');d.id='$id';" +
                "d.textContent='\u7f51\u7edc\u5df2\u65ad\u5f00\uff0c\u6b63\u5728\u7b49\u5f85\u6062\u590d\u2026';" +
                "d.style.cssText='position:fixed;left:0;right:0;top:0;z-index:2147483000;" +
                "background:rgba(18,24,40,0.92);color:#fff;font-size:12px;line-height:1.2;" +
                "padding:8px 10px;text-align:center;pointer-events:none;font-family:inherit;" +
                "box-shadow:0 2px 8px rgba(0,0,0,0.35)';" +
                "(document.body||document.documentElement).appendChild(d);}" +
                "d.style.display='block';return 1;})()"
        } else {
            "(function(){var d=document.getElementById('$id');if(d)d.remove();return 1;})()"
        }
    }

    /**
     * HTML 预览的 blob: 兜底（v1.34.17，用户 2026-11-28「dsh-push 突然无法打开 HTML」）。
     * DSH 0.2.2 的「文档预览」在「显示代码工作视图」开启时，把 HTML 打包成引导文档后以
     * iframe src=blob: 呈现；桌面 Chromium 正常，但 **Android WebView 不把 blob: 当 iframe
     * 文档加载**——静默失败，不触发 load、控制台连报错都没有 ⇒ 预览面板只剩全黑空白。
     * 实测判据（模拟器 WebView 133.0.6943.137，App 内 CDP 三格对照）：
     *   A blob: + sandbox=allow-scripts ⇒ 永不 load（空白）
     *   B srcdoc + sandbox=""          ⇒ 正常
     *   C blob:（不带 sandbox）        ⇒ 同样不 load ⇒ 与 sandbox 无关，是 WebView 不支持 blob 帧
     * 修法：父文档与 blob 同源 ⇒ fetch 回文本改写成 srcdoc（sandbox 原样保留）。同一个
     * WebView 里用真载荷（36 KB 引导文档）验证过：改完完整渲染、SMIL 动画照跑。
     * 只认 DSH 自己打的 [data-html-preview] 标记；__bwDoc 是幂等闸门——我们自己改 src
     * 也会触发那个 observer，没有它就自激。
     */
    private fun docFrameJs(): String =
        "(function(){if(window.__bwDocFix)return;window.__bwDocFix=1;" +
        "function fix(){var fs=document.querySelectorAll('iframe[data-html-preview]'),i,f,s;" +
        "for(i=0;i<fs.length;i++){f=fs[i];if(f.__bwDoc)continue;s=f.getAttribute('src')||'';" +
        "if(s.indexOf('blob:')!==0)continue;f.__bwDoc=1;" +
        "(function(el,url){fetch(url).then(function(r){return r.text();}).then(function(t){" +
        "el.removeAttribute('src');el.setAttribute('srcdoc',t);}).catch(function(){});})(f,s);}}" +
        "try{new MutationObserver(function(){fix();}).observe(document.documentElement," +
        "{childList:true,subtree:true,attributes:true,attributeFilter:['src','srcdoc']});}catch(e){}" +
        "fix();var n=0,t=setInterval(function(){fix();if(++n>60)clearInterval(t);},500);" +
        "setInterval(function(){if(!document.hidden)fix();},2500);})()"

    /** APNG 预览修复（v1.34.18）：官方 ImageBody 因 async 解码失败落到「无法显示这张图片」时，
     *  改 decoding='auto' 重试；仍失败把 [role=alert] 改成具体格式提示。机理见调用处注释。 */
    private fun apngFixJs(): String =
        "(function(){if(window.__bwApngFix)return;window.__bwApngFix=1;" +
        "function alertOf(s){var h=s.parentElement;if(!h)return null;var ks=h.children;" +
        "for(var k=0;k<ks.length;k++){try{if(ks[k].getAttribute&&ks[k].getAttribute('role')==='alert')return ks[k];}catch(e){}}" +
        "return null;}" +
        "function retry(s){var img=s.querySelector('img');if(!img)return;" +
        "var src=img.currentSrc||img.src;if(!src||src.indexOf('data:')===0)return;" +
        "img.__bwApng=1;" +
        "try{img.decoding='auto';img.removeAttribute('src');" +
        "setTimeout(function(){img.src=src;},30);}catch(e){}" +
        // src 是 blob:（官方 ImageBody createObjectURL），blob URL 加 query 会失效 ⇒ 只能原 URL 重设
        // 触发重新解码（removeAttribute+跨任务重置必走一遍解码管线，1.34.19 修 1.34.18 的空修）
        "setTimeout(function(){if((img.naturalWidth|0)>0)return;var a=alertOf(s);" +
        "if(a)a.textContent='这个动图（APNG）本机 WebView 解不了，请用 GIF/WebP 版本，或在电脑上看';},1600);}" +
        "function scan(){var ss=document.querySelectorAll('div[data-document-zoom-surface]');" +
        "for(var i=0;i<ss.length;i++){var s=ss[i];if(!s.hasAttribute('hidden'))continue;" +
        "var img=s.querySelector('img');if(!img||img.__bwApng)continue;" +
        "if(img.complete&&(img.naturalWidth|0)>0)continue;retry(s);}}" +
        "try{new MutationObserver(function(){if(window.__bwApngT)return;" +
        "window.__bwApngT=setTimeout(function(){window.__bwApngT=0;scan();},350);})" +
        ".observe(document.documentElement,{childList:true,subtree:true,attributes:true," +
        "attributeFilter:['hidden','src','srcdoc']});}catch(e){}" +
        "scan();setTimeout(scan,600);setTimeout(scan,2000);})()"

    /** 切对话用的 JS：只写 location.hash，host-plugin 的 revealFromHash 认这个形态（v1.34.13）。 */
    private fun hashJs(sess: String): String = "location.hash='" + sess + "'"

    private fun showNetBanner() {
        web?.evaluateJavascript(bannerJs(true), null)
    }

    private fun hideNetBanner() {
        web?.evaluateJavascript(bannerJs(false), null)
    }

    /** 首连失败的退避重试：1s → 2s → 4s → 8s → 16s → 30s（封顶），成功后清零。 */
    private fun scheduleRetry(why: String) {
        if (retryPending != null) return
        if (isFinishing || isDestroyed) return
        val pg = activePage ?: return
        val secs = when {
            retryAttempt <= 0 -> 1
            retryAttempt >= 5 -> 30
            else -> 1 shl retryAttempt
        }
        val r = Runnable {
            // v1.34.16：到点时用户可能已经切到另一台了，必须回到排期它的那一页，
            // 否则会把后台那台的重载打到屏幕上这块 WebView 上。
            withPage(pg) {
                retryPending = null
                if (isFinishing || isDestroyed) return@Runnable
                val target = currentUrl()
                if (target.isEmpty()) return@Runnable
                retryAttempt += 1
                loadErrored = false   // 本次尝试成败由回调重新判定
                loadFresh(target)
            }
        }
        retryPending = r
        ui.postDelayed(r, secs * 1000L)
    }

    private fun cancelRetry() {
        retryPending?.let { ui.removeCallbacks(it) }
        retryPending = null
    }

    /** URL 里的 token，取不到就空串（v1.34.13）。 */
    private fun tokenOf(url: String): String = try {
        android.net.Uri.parse(url).getQueryParameter("token") ?: ""
    } catch (e: Exception) {
        ""
    }

    /** 发起一次**真正**的加载，顺手登记这次的地址与 token，供热复用判定用（v1.34.13）。 */
    private fun loadFresh(url: String) {
        loadedUrl = url
        loadedToken = tokenOf(url)
        web?.loadUrl(url)
    }

    /**
     * 热复用判定（v1.34.13 引入；v1.34.14 去掉 token 一票否决，用户 m01446
     * 「刚点进去确实是之前缓存的画面，但是差不多 1s 左右就重新加载了」）：
     * 屏幕上已经是这台 DSH 且页面健康，就不 loadUrl 整页重载。
     * 必须重载的只剩两种：① host 不是这台；② 上次加载失败 / 错误层还盖着。
     * ⚠ token 不同**不再**直接重载。DSH 每次重启换 token，而「设备清单里那条链接」与
     *   「这次点进来的那条」是不同时刻抓的，真机上两者经常不相等；模拟器实测（装 173 后
     *   同一台换个 token 再进）走的就是 reload tokenChanged=true，正是用户看到的那次重载。
     *   页面本身靠 Cookie 鉴权，token 只是入口门票 ⇒ 改成先复用缓存画面，再由
     *   scheduleAuthGuard 探一次「页面是否已要求重新鉴权」，确实是那台重启了才跳到来链。
     * 裸链（设备卡里的 d.web 可能不带 token）与「当初进来时就没带 token」都按通配放行——
     * 页面本来就靠 Cookie 鉴权；判错成「该重载却复用」的代价由顶栏「刷新」按钮兜底。
     */
    private fun warmTarget(url: String): Boolean {
        val w = web ?: return false
        val cur = w.url ?: ""
        if (!cur.startsWith("http")) return false
        if (loadedUrl.isEmpty()) return false
        if (loadErrored) return false
        if (errorLayer?.visibility == View.VISIBLE) return false
        // 只认「是不是这台」+「页面是否健康」；token 差异交给 scheduleAuthGuard 探。
        return DshHosts.hostOf(cur) == DshHosts.hostOf(url)
    }

    /**
     * 热复用命中时只切对话、不重载（v1.34.13）：host-plugin 的 revealFromHash 挂着 hashchange
     * 监听（v1.33.41 那套落地机制的补刀就是它），所以写 location.hash 就能落到目标会话。
     * 之后照旧交给 recheckRestoreTarget 复核（2.5s/7s 两拍，用户一碰屏幕就撤闸）。
     */
    private fun warmJump(url: String) {
        val sess = sessOfUrl(url)
        if (sess.isEmpty()) return
        restoreTarget = sess
        restoreAt = System.currentTimeMillis()
        restoreSkip = 0
        restoreCanceled = false
        // 形状沿用 showNetBanner + bannerJs：JS 由助手函数产出（旧版 extract-injected-js.mjs 会解析
        // Kotlin 字符串链、v1.34.13 踩过内联字面量被截成碎串的坑；1.34.24 起语法闸只读 assets，仍保留该写法）。
        web?.evaluateJavascript(hashJs(sess), null)
        recheckRestoreTarget()
    }

    /** 热复用后的一次性鉴权探针（v1.34.14）：让页面自己判断、命中就就地跳转。
     *  不用 evaluateJavascript 的回调取值（保持旧的单行调用形态；1.34.24 起 extractor 只读 assets，不再依赖该形状）。
     *  DSH Web 鉴权失效时页面上那句原文是 "dsh web authentication required; reopen the URL
     *  printed by dsh web."（笔电 web.log 与 geom-matrix 截图都是这句），按小写形态判它。
     *  用 location.replace 而不是 href：不在 WebView 历史里留一层，返回键行为不变。 */
    private fun authGuardJs(url: String): String =
        "(function(){var t=(document.body&&document.body.innerText||'').toLowerCase();" +
        "if(t.indexOf('authentication required')<0&&t.indexOf('reopen the url')<0)return 'ok';" +
        "try{location.replace('" + url + "')}catch(e){}return 'reload';})()"

    /** token 变了但页面看着还健康（v1.34.14）：先秒开缓存画面，2.5s / 6s 各探一次，
     *  只有页面确实变成「需要重新鉴权」才跳到来链——真机上那记 1s 重载就是这么来的。 */
    private fun scheduleAuthGuard(url: String) {
        // 上面那段 JS 用单引号包地址，带单引号的地址会拼坏它：这种链接直接不探（退化成不重载）。
        // 别写 url.indexOf(39)——Kotlin 的 String 没有 indexOf(Int)，编译不过（174 首次构建实测）。
        if (url.contains("'")) return
        // v1.34.16：探针只打回排期它的那块 WebView，不能用 facade 找当前页
        val pg = activePage ?: return
        for (delay in longArrayOf(2500L, 6000L)) {
            ui.postDelayed({
                if (isFinishing || isDestroyed) return@postDelayed
                try {
                    pg.web?.evaluateJavascript(authGuardJs(url), null)
                } catch (e: Exception) {
                }
            }, delay)
        }
    }

    /** 顶栏「刷新」＝用户要的全新加载（v1.34.13）：清掉重试与错误态，重新拉一次入口地址。 */
    private fun manualRefresh() {
        cancelRetry()
        retryAttempt = 0
        loadErrored = false
        hideError()
        hideNetBanner()
        val target = if (loadedUrl.isNotEmpty()) loadedUrl else currentUrl()
        if (target.isNotEmpty()) loadFresh(target)
    }

    /**
     * 顶栏「关闭」＝退到后台保温（v1.34.13，用户 m01157「把已有的缓存起来」）：
     * 不再 finish() 销毁 WebView，而是把消息列表顶回前面，网页窗口留在任务栈下一层活着
     * （onPause 只暂停渲染，页面与 WebSocket 都在）。下次点推送 / 点设备卡走 onNewIntent
     * 的热复用分支 ⇒ 秒开不重载。真要彻底关掉就在最近任务里划掉卡片，那时才走 onDestroy。
     */
    private fun leaveWarm() {
        try {
            val i = android.content.Intent(this, MainActivity::class.java)
            i.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            startActivity(i)
        } catch (e: Exception) {
            finish()
        }
    }

    /** 当前该重载的地址：优先 WebView 正在用的 http(s) 地址，退化到最初那次 loadUrl。 */
    private fun currentUrl(): String {
        val u = web?.url ?: ""
        if (u.startsWith("http://") || u.startsWith("https://")) return u
        return lastUrl
    }

    /** 网络状态变化（v1.32.8）：断网 → ≤2s 出横幅；恢复 → 撤横幅，且页面处于断开态就自动重载。 */
    private fun watchNetwork() {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onLost(network: Network) {
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    offline = true
                    showNetBanner()
                }
            }

            override fun onAvailable(network: Network) {
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    offline = false
                    hideNetBanner()
                    // 断开态（错误层在 / 主文档加载失败 / 还没加载成功过）→ 自动重载，不需要用户手点。
                    // v1.34.16：多实例下每台各修各的——屏幕上那页修它的，后台那台修它的，
                    // 不能只重载活动页让后台那台永远停在错误页。
                    for ((_, pg) in pages.toList()) {
                        val broken = (pg.key == shownKey && errorLayer?.visibility == View.VISIBLE) ||
                            pg.loadErrored || pg.loadedUrl.isEmpty()
                        if (!broken) continue
                        withPage(pg) {
                            cancelRetry()
                            retryAttempt = 0
                            loadErrored = false
                            hideError()
                            val target = currentUrl()
                            if (target.isNotEmpty()) loadFresh(target)
                        }
                    }
                }
            }
        }
        netCallback = cb
        try {
            cm.registerDefaultNetworkCallback(cb)
            // 注册那一刻就断着网的情况：主动问一次，别等下次变化
            if (cm.activeNetwork == null) {
                offline = true
                web?.post { showNetBanner() }
            }
        } catch (e: Exception) {
            netCallback = null
        }
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        // 窗口复用：token 换新等直接在同一窗口加载新链接（v1.9.8）
        markMsgRead(intent)
        var u = intent?.getStringExtra("url") ?: ""
        if (u.isEmpty()) return
        // ★ v1.33.40（用户 m06924）：窗口已活着时从「进入哪台 DSH」切到另一台，
        //   同样要落到那台设备上次停留的对话。hosts 里的 URL 自带 #session- 片段，
        //   所以 revive 时无条件改写（restoreSessUrl 只换 fragment）；
        //   消息卡片那两处调用不传 revive，精确落点一律不动。
        val revive = intent?.getBooleanExtra("revive", false) == true
        if (revive) u = restoreSessUrl(u)
        val tok = tokenOf(u)
        // ★ v1.34.16（用户 m01723「跨设备切换要重新加载」）：一台 DSH 一块 WebView。
        //   先把「这次要显示哪一页」定下来：已有实例只切 visibility（不 loadUrl，切回来
        //   还是原来那个会话、原来滚到哪儿）；从没见过这台才新建一块，并按 LRU 淘汰最旧的。
        //   顺序要紧：lastUrl / loadedUrl / restoreTarget 现在都是**每页自己的账**，
        //   先写账再选页就会把地址记到另一台名下（176 模拟器实测：笔电的会话被存进
        //   工作VM 的 lastSess，就是这个顺序错的指纹）。
        val host = DshHosts.hostOf(u)
        val page = pages[host]
            ?: pages.entries.firstOrNull { it.value.lastUrl.contains(host) }?.value
            ?: buildPage(host)
        if (page.key != shownKey) {
            val brandNew = page.loadedUrl.isEmpty()
            setPage(page)
            evictPages()
            android.util.Log.d("dshpage", "show host=" + host + " pages=" + pages.size +
                if (brandNew) " (fresh)" else " (visibility only)")
        }
        applyInstanceLabel(u)
        lastUrl = u
        // ★ v1.34.13（用户 m01157 + m01207）：这台 DSH 的页面还在屏幕上就别重载整页——
        //   片段不同就改 location.hash 切对话（秒开）；host 换了或上次没加载成功，
        //   才走下面真正的 loadUrl。所有入口（推送按钮 / 消息卡片 / 设备卡 / 实例选择器）
        //   都汇到 onNewIntent，所以只在这一处判一次。
        // ★ v1.34.14（用户 m01446）：token 不同不再等于「该重载」——设备清单那条与这次
        //   点进来的那条常常抓于不同时刻（DSH 每次重启换 token），先复用，两拍后再探鉴权。
        withPage(page) {
            val tokenChanged = tok.isNotEmpty() && loadedToken.isNotEmpty() && tok != loadedToken
            if (warmTarget(u)) {
                android.util.Log.d("dshwarm", "reuse host=" + DshHosts.hostOf(u) +
                    " sess=" + sessOfUrl(u) + " tokenChanged=" + tokenChanged + " (skip reload)")
                warmJump(u)
                if (tokenChanged) {
                    loadedUrl = u
                    loadedToken = tok
                    scheduleAuthGuard(u)
                }
            } else {
                android.util.Log.d("dshwarm", "reload host=" + DshHosts.hostOf(u) +
                    " tokenChanged=" + tokenChanged)
                restoreTarget = if (revive) sessOfUrl(u) else ""
                restoreAt = System.currentTimeMillis()
                restoreSkip = 0
                restoreCanceled = false
                loadErrored = false
                cancelRetry()
                retryAttempt = 0
                loadFresh(u)
            }
        }
    }

    // 消息通知的「打开 DSH」带 mid/ts → 该条标已读并撤掉这条通知（setAutoCancel 只管
    // 点本体不管按钮）；常驻通知入口不带这些 extra，零副作用（v1.18.0/1.18.1；
    // v1.32.10 起撤通知收拢进 markRead 内部，mnid 重复自撤删除——双撤本就幂等，行为不变）
    private fun markMsgRead(i: Intent?) {
        if (i == null) return
        val mid = i.getIntExtra("mmid", 0)
        val ts = i.getLongExtra("mts", 0L)
        if (mid != 0 || ts != 0L) {
            PushService.markRead(this, mid, ts)
        }
    }

    override fun onPause() {
        super.onPause()
        // v1.34.16：App 退后台时把每一块 WebView 都按下暂停键（后台那几块本来已 paused，
        // 重复调用无害），否则留在视图树里的可见页会继续渲染与定时器。
        for ((_, pg) in pages) pg.web?.onPause()
        android.webkit.CookieManager.getInstance().flush()
    }

    override fun onResume() {
        super.onResume()
        // 只有屏幕上那页恢复渲染；后台那几块保持 paused，切过去时由 setPage 唤醒
        web?.onResume()
        // 调试浮层开关（v1.32.28）：主界面「调试浮层」按钮切完回到本页即时生效，不必重开页面。
        // 老注入里没有 __dshDiagSet 时整个表达式是空操作。
        web?.evaluateJavascript(
            "window.__dshDiagSet&&window.__dshDiagSet(" + DiagPrefs.on(this) + ")", null)
    }

    /**
     * v1.34.22：系统内存吃紧时先丢后台保温的 WebView（保留屏幕这页）。
     * 3 块 WebView 每块几十 MB；TRIM_MEMORY_RUNNING_LOW/CRITICAL/COMPLETE 时把没在看的页
     * 摘掉 destroy —— 下次点那台设备会重新建页（和 v1.34.16 的 LRU 淘汰同一条路径）。
     * 不处理 TRIM_MEMORY_UI_HIDDEN（20）：那只是退后台，回来还要保温。
     */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level == android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
            level == android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ||
            level == android.content.ComponentCallbacks2.TRIM_MEMORY_COMPLETE) {
            for (key in pages.keys.filter { it != shownKey }) {
                val pg = pages.remove(key) ?: continue
                (pg.web?.parent as? ViewGroup)?.removeView(pg.web)
                pg.web?.destroy()
            }
            android.util.Log.d("dshpage", "trim level=" + level + " keep=" + pages.size)
        }
    }

    override fun onDestroy() {
        if (live?.get() === this) live = null
        cancelRetry()   // 关窗后别再排期加载（v1.32.8）
        netCallback?.let { cb ->
            try {
                (getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager)
                    ?.unregisterNetworkCallback(cb)
            } catch (e: Exception) { }
        }
        netCallback = null
        // v1.34.16：窗口销毁要把每一块 WebView 都摘掉并 destroy，只清活动页会漏内存
        for ((_, pg) in pages) {
            pg.web?.let { w ->
                (w.parent as? ViewGroup)?.removeView(w)
                w.destroy()
            }
        }
        pages.clear()
        android.webkit.CookieManager.getInstance().flush()
        super.onDestroy()
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (web?.canGoBack() == true) web?.goBack() else super.onBackPressed()
    }
}
