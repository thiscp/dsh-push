package xyz.cpyh.dshpush

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.RemoteInput
import android.app.Service
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.net.Uri
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLDecoder
import java.util.concurrent.TimeUnit

interface MsgListener { fun onNewMsg() }

/**
 * 一张通行证解析出来的三件事（v1.33.0）：中继地址、topic、只读令牌。
 * base/topic 为 null 表示通行证里没写 —— 一律退回老行为（默认中继 + topic dsh），
 * 这样老的一串 tk_… 粘贴进来和 v1.32.x 完全一致，不会把已经用着的手机搞坏。
 */
data class PassCfg(
    val base: String?,
    val topic: String?,
    val token: String,
    /** 插件「扫码配对」带上的网页入口（v1.33.53）：手机直接能打开的那台 DSH。 */
    val web: String? = null,
    /** 那台机器的名字，用来在实例列表里显示（可空）。 */
    val name: String? = null,
)

class PushService : Service() {
    companion object {
        const val BASE = "https://ntfy.cpyh.xyz"
        // 老版写死的订阅地址（v1.33.0 起只是兜底）：真实地址由 baseOf()/topicOf() 从偏好派生，
        // 因为多人自助发号后每人一个 topic，写死 dsh 就只能服务一个人。
        const val WS_URL = "wss://ntfy.cpyh.xyz/dsh/ws"
        const val DEFAULT_TOPIC = "dsh"
        // 通行证里带来的两项（v1.33.0）：缺省即老行为（默认中继 + topic dsh）。
        const val KEY_BASE = "base"
        const val KEY_TOPIC = "topic"
        const val PREF = "dshpush"
        const val KEY_TOKEN = "token"
        const val CH_NORMAL = "dsh2"
        const val CH_URGENT = "dsh_urgent2"
        const val CH_SERVICE = "dsh_svc"
        const val NOTIF_SERVICE_ID = 2
        // 常驻通知「DSH 入口」动作给主界面的标记（v1.29.0）
        const val EXTRA_SHOW_HOSTS = "showHosts"
        // 常驻通知「回到上次的现场」用的 PendingIntent 请求码（v1.32.36）。必须与
        // activityIntent() 的 cls.hashCode()+extras.hashCode() 错开，否则 FLAG_UPDATE_CURRENT 会互相覆盖。
        private const val RC_RESTORE_SCENE = 0x51E57
        // 版本号**唯一真值** = app/build.gradle.kts 的 versionName。显示处必须运行时派生，禁止再写死
        // （§6.4：v1.32.15 与 v1.32.16 两版都因为写死而把状态卡片显示成旧版本号——设备装的是
        // 82/1.32.16，卡片写 v1.32.15，用户看得见）。取不到一律兜底 "?"，不得显示空、不得崩。
        // 不走 BuildConfig.VERSION_NAME：AGP 8 要 buildFeatures { buildConfig = true }，那得动
        // build.gradle.kts（发版才碰的文件）。发布脚本原先"三处同步"里的 APP_VER 一处就此消失，
        // 只剩 build.gradle.kts 两处 —— 脚本在 verify/**（不在本次写域），发版前要同步改。
        @Volatile private var appVerCache: String? = null
        fun appVer(ctx: android.content.Context): String {
            appVerCache?.let { return it }
            val v = try {
                ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: ""
            } catch (e: Exception) { "" }
            if (v.isEmpty()) return "?"
            appVerCache = v
            return v
        }
        // ---- v1.33.0：一人一 topic。地址从偏好派生，缺省 = 老行为（默认中继 + topic dsh）----
        // v1.34.0：多设备后「发一条出去」（作答、答题回声）走主设备，所以先问设备清单；
        // 清单为空时才退回旧偏好，保证升级前的老状态照样能发出去。
        fun topicOf(ctx: android.content.Context): String {
            Devices.primary(ctx)?.let { return it.topic }
            val t = ctx.getSharedPreferences(PREF, android.content.Context.MODE_PRIVATE)
                .getString(KEY_TOPIC, "")?.trim() ?: ""
            return if (t.isEmpty()) DEFAULT_TOPIC else t
        }

        fun baseOf(ctx: android.content.Context): String {
            Devices.primary(ctx)?.let { return it.base }
            val b = ctx.getSharedPreferences(PREF, android.content.Context.MODE_PRIVATE)
                .getString(KEY_BASE, "")?.trim() ?: ""
            return if (b.isEmpty()) BASE else b
        }

        /** 发推送用的通行证：主设备优先（v1.34.0） */
        fun tokenOf(ctx: android.content.Context): String {
            Devices.primary(ctx)?.let { return it.token }
            return ctx.getSharedPreferences(PREF, android.content.Context.MODE_PRIVATE)
                .getString(KEY_TOKEN, "")?.trim() ?: ""
        }

        /** 订阅地址：把 base 的 scheme 换成 ws/wss，再接上本机存着的 topic。 */
        fun wsUrlOf(ctx: android.content.Context): String {
            val b = baseOf(ctx).trimEnd('/')
            val host = b.removePrefix("https://").removePrefix("http://")
            val scheme = if (b.startsWith("http://")) "ws://" else "wss://"
            return "$scheme$host/${topicOf(ctx)}/ws"
        }

        /** 多设备版（v1.34.0）：地址由**这台设备自己的** base/topic 拼，不读偏好里的单套凭据。 */
        fun wsUrl(base: String, topic: String): String {
            val b = base.trim().trimEnd('/').ifEmpty { BASE }
            val host = b.removePrefix("https://").removePrefix("http://")
            val scheme = if (b.startsWith("http://")) "ws://" else "wss://"
            val t = topic.trim().ifEmpty { DEFAULT_TOPIC }
            return "$scheme$host/$t/ws"
        }

        /**
         * 通行证解析（v1.33.0）：接受插件「通行证」面板给的 dshpush://v1?base=…&topic=…&token=tk_…，
         * 也接受老的一串 tk_…（此时 topic 走默认 dsh，与 v1.32.x 行为完全一致）。
         * 返回 (配置, 错误)：错误非空时配置为 null，错误文案是要直接给用户看的话。
         * 容忍前后带杂字（用户常连说明一起复制），只认第一个 dshpush:// 之后的部分。
         */
        fun parsePass(raw: String): Pair<PassCfg?, String> {
            val s = raw.trim()
            if (s.isEmpty()) return null to "先填上通行证"
            val at = s.indexOf("dshpush://")
            if (at >= 0) {
                val q = s.substring(at).substringAfter("?", "").trim()
                if (q.isEmpty()) return null to "这条通行证链接里没有参数，回插件面板重新复制一条"
                val parts = q.split("&").mapNotNull {
                    val k = it.substringBefore("=", "").trim().lowercase()
                    val v = it.substringAfter("=", "").trim()
                    if (k.isEmpty() || v.isEmpty()) null else k to v
                }.toMap()
                val token = parts["token"] ?: ""
                if (token.isEmpty()) return null to "这条通行证链接里没有 token，回插件面板重新复制一条"
                if (!token.startsWith("tk_")) return null to "令牌一般以 tk_ 开头，检查一下吧"
                val topic = parts["topic"] ?: ""
                if (topic.isNotEmpty() && !Regex("^[A-Za-z0-9_-]{1,64}$").matches(topic)) {
                    return null to "这条通行证的 topic 名字用不了：" + topic
                }
                // base 可能被 percent-encoding 过（第三方二维码工具、手工拼的链接都会这么做），
                // 2026-10-30 实测：`base=https%3A%2F%2Fntfy.cpyh.xyz` 会被判成"中继地址不对"。
                // 这里先解码再看协议头，插件原样给的和编码过的都能吃。
                val baseRaw = parts["base"] ?: ""
                val base = if (baseRaw.isEmpty()) "" else
                    runCatching { java.net.URLDecoder.decode(baseRaw, "UTF-8") }.getOrDefault(baseRaw)
                if (base.isNotEmpty() && !base.startsWith("http://") && !base.startsWith("https://")) {
                    return null to "这条通行证的中继地址不对（要以 http:// 或 https:// 开头）"
                }
                // 扫码配对（v1.33.53）多带 web / name：老版通行证没有这两项，仍然为 null。
                // 插件侧对 web/name 做了 percent-encoding（里面有 ?k= 与 /），这里必须解码。
                val web = java.net.URLDecoder.decode(parts["web"] ?: "", "UTF-8")
                if (web.isNotEmpty() && !web.startsWith("http://") && !web.startsWith("https://")) {
                    return null to "这条通行证里的网页地址不对（要以 http:// 或 https:// 开头）"
                }
                val name = java.net.URLDecoder.decode(parts["name"] ?: "", "UTF-8")
                return PassCfg(
                    base.ifEmpty { null },
                    topic.ifEmpty { null },
                    token,
                    web.ifEmpty { null },
                    name.ifEmpty { null },
                ) to ""
            }
            if (s.startsWith("tk_")) return PassCfg(null, null, s) to ""
            return null to "看不懂这条通行证：要么整串以 tk_ 开头，要么粘插件面板给的 dshpush:// 链接"
        }

        const val KEY_WEB = "webUrl"
        val listeners = java.util.Collections.synchronizedList(ArrayList<MsgListener>())
        @Volatile var state = "未启动"
        @Volatile var lastMessage = ""
        /**
         * 每个 `base|topic` 的最近连接状态（v1.34.0）。
         * 放 companion 是为了让主界面的设备清单不必持有 Service 实例就能读到「已连接 / 通行证被拒」。
         */
        val subStates = java.util.Collections.synchronizedMap(HashMap<String, String>())
        fun stateOfTopic(topicKey: String): String = subStates[topicKey] ?: ""
        val linkRegex = Regex("https://ntfy\\.cpyh\\.xyz/answer/(\\S+)")
        // 机器 trailer 用 MULTILINE：#web 在 #opts 之前，行序不敏感（v1.9.2）
        val optsRegex = Regex("\n#opts (.+)$", RegexOption.MULTILINE)
        val webRegex = Regex("\n#web (\\S+)$", RegexOption.MULTILINE)
        // 自由作答落点的问题 id：#qid <首问id>（v1.11.0 钩子追加；旧 hook 没这行，降级 q0）
        val qidRegex = Regex("\n#qid (\\S+)$", RegexOption.MULTILINE)
        // 实例友好名：#name <标签>（v1.29.0 钩子按各台 WEB_NAME 追加，多 DSH 入口清单用）
        val nameRegex = Regex("\n#name (.+)$", RegexOption.MULTILINE)

        // 任意入口作答成功/过期都回写消息状态，主界面开着即时重排（v1.9.6）。
        // v1.28.0：作答即已读——亲手答过=看过；唯一例外是监督者代答（read=false），
        // 用户没亲眼见过这条，未读点留着
        fun markAnswered(ctx: android.content.Context, callId: String, label: String,
                         read: Boolean = true) {
            try {
                val p = ctx.getSharedPreferences(PREF, android.content.Context.MODE_PRIVATE)
                val arr = JSONArray(p.getString("msgs", "[]") ?: "[]")
                var changed = false
                for (k in 0 until arr.length()) {
                    val o = arr.optJSONObject(k) ?: continue
                    if (o.optString("callId") == callId) {
                        o.put("answered", label)
                        if (read) o.put("read", true)
                        changed = true
                    }
                }
                if (changed) {
                    p.edit().putString("msgs", arr.toString()).apply()
                    listeners.forEach { it.onNewMsg() }
                }
            } catch (e: Exception) { }
        }

        // 显式已读（v1.18.0；v1.32.10 起同时撤销该条通知）：点通知/卡片的「已读」或「打开 DSH」
        // 把该条标已读并撤掉它的通知——与「一键全部已读」语义统一（真机反馈 + QA FINDING-4）。
        // mid 为主键，老消息没这字段时按 ts 兜底；通知 id 优先取 nid，缺失按 mid 兜底
        // （v1.18.0 起两者同哈希，任务结束消息只存 mid），都没有（0）跳过。
        // cancel 幂等：已答题通知本就已撤，静默无害（QA-A25 已证）；其它条通知与常驻通知（ID=2）不动。
        fun markRead(ctx: android.content.Context, mid: Int, ts: Long) {
            try {
                val p = ctx.getSharedPreferences(PREF, android.content.Context.MODE_PRIVATE)
                val arr = JSONArray(p.getString("msgs", "[]") ?: "[]")
                var changed = false
                var hitNid = 0
                for (k in 0 until arr.length()) {
                    val o = arr.optJSONObject(k) ?: continue
                    val hit = if (mid != 0) o.optInt("mid", 0) == mid else o.optLong("ts") == ts
                    if (hit) {
                        if (hitNid == 0)
                            hitNid = o.optInt("nid", 0).let { if (it == 0) o.optInt("mid", 0) else it }
                        if (!o.optBoolean("read", false)) { o.put("read", true); changed = true }
                    }
                }
                if (changed) {
                    p.edit().putString("msgs", arr.toString()).apply()
                    listeners.forEach { it.onNewMsg() }
                }
                if (hitNid != 0) ctx.getSystemService(NotificationManager::class.java).cancel(hitNid)
            } catch (e: Exception) { }
        }

        // 一键全部已读（v1.32.9）：把 msgs 里当前未读的全部翻成已读，并逐条撤掉消息通知
        // （含未答的提问通知——一键全部已读=清未读+撤消息通知，未答问题在 App 卡片上仍可作答）。
        // 未读判定与 MainActivity.refresh() 一致：!optBoolean("read", true)——老消息没字段默认已读，
        // 既不翻也不撤其通知。通知 id：提问消息存 nid，任务结束消息只存 mid（v1.18.0 起两者同哈希），
        // nid 缺失按 mid 兜底，都没有（0）跳过。常驻服务通知（ID=2）不在 msgs 里，天然不受影响。
        // 返回本次翻条数；0 条不写回也不吵 listeners。
        fun markAllRead(ctx: android.content.Context): Int {
            var flipped = 0
            try {
                val p = ctx.getSharedPreferences(PREF, android.content.Context.MODE_PRIVATE)
                val arr = JSONArray(p.getString("msgs", "[]") ?: "[]")
                val nm = ctx.getSystemService(NotificationManager::class.java)
                for (k in 0 until arr.length()) {
                    val o = arr.optJSONObject(k) ?: continue
                    if (!o.optBoolean("read", true)) {
                        o.put("read", true)
                        flipped++
                        val nid = o.optInt("nid", 0).let { if (it == 0) o.optInt("mid", 0) else it }
                        if (nid != 0) nm.cancel(nid)
                    }
                }
                if (flipped > 0) {
                    p.edit().putString("msgs", arr.toString()).apply()
                    listeners.forEach { it.onNewMsg() }
                }
            } catch (e: Exception) { }
            return flipped
        }
    }

    /**
     * 多设备（v1.34.0）：一个 `base|topic` 一条 WebSocket。
     *
     * 为什么按 topic 而不是按设备：同一个 topic 的多台机器共用一条订阅流（历史上三台都用 `dsh`），
     * 开两条就是同一批消息收两遍、通知互相顶替。设备与消息的对应关系由正文 trailer 反查
     * （见 [attribute]）—— 每条推送自带 `#name` / `#web`，天然指认它来自哪台机器。
     */
    private val conns = HashMap<String, WebSocket>()
    /** 每个频道的重连退避：一台机器网络差不该把另一台也拖慢 */
    private val backoff = HashMap<String, Long>()
    private var client: OkHttpClient? = null
    private var prefs: SharedPreferences? = null
    private var running = false
    private var gen = 0
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate() {
        super.onCreate()
        prefs = getSharedPreferences("dshpush", MODE_PRIVATE)
        // v1.34.15：老版本把发版通知的 apk 链接存成了网页入口，起来先清一次（详见 Devices.healWeb）
        Devices.healWeb(this)
        client = OkHttpClient.Builder()
            .pingInterval(25, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .build()
        // v1.34.21: OkHttp 默认 Dispatcher.maxRequestsPerHost=5 —— 订阅 6 台以上时，同一 ntfy host 的
        // 第 6 条 WebSocket 会在 Dispatcher 队列里排队，永远连不上。抬到 64。
        client!!.dispatcher.maxRequestsPerHost = 64
        createChannels()
        // 旧版本残留的服务通知（ID=1，顶着 vivo 主题化的旧图标）显式清掉，
        // 新通知换 ID=2 重发，确保小图标真正换成鲸鱼剪影
        getSystemService(NotificationManager::class.java).cancel(1)
        // 转正放 onStartCommand 做：startForegroundService 起的实例系统要求 5 秒内 startForeground，
        // 在 onCreate 里把异常吞掉不调用会换来 ForegroundServiceDidNotStartInTimeException 首崩
        // （Android 16 模拟器实测，v1.22.2）
        // v1.34.0：老用户那套单凭证先迁成一台设备，免得升级后"推送突然没了"
        Devices.migrateLegacy(this)
        connectAll()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // 尝试转正前台：界面（MainActivity）起的必然允许，常驻通知随之出现；
        // 开机广播普通启动的被拒就吞掉——那次启动没有转正义务，不会触发 5 秒超时崩溃（v1.22.2）
        try {
            startForeground(NOTIF_SERVICE_ID, serviceNotification())
        } catch (_: Exception) {
        }
        // MainActivity 保存/清空通行证后发来 reload：掐掉旧连接，带新令牌重连
        if (intent?.action == "reload") {
            gen++
            backoff.clear()
            // 换主题后 MainActivity 也发 reload：刷新渠道着色并重发常驻通知换色
            createChannels()
            getSystemService(NotificationManager::class.java)
                .notify(NOTIF_SERVICE_ID, serviceNotification())
            connectAll()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        handler.removeCallbacksAndMessages(null)
        conns.values.forEach { it.cancel() }
        conns.clear()
        state = "已停止"
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createChannels() {
        val m = getSystemService(NotificationManager::class.java)
        // v1.4 及以前的旧渠道：声音挂不上，删掉避免设置页重复
        m.deleteNotificationChannel("dsh")
        m.deleteNotificationChannel("dsh_urgent")
        val aa = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        // 渠道着色跟随所选主题（同 id 重建可更新，v1.7.0）
        val nc = ThemePrefs.color(this, R.attr.dshNotif)
        m.createNotificationChannel(
            NotificationChannel(CH_NORMAL, "DSH 通知（任务结束）",
                NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "DSH 轮次结束的轻快提示"
                lightColor = nc
                setSound(Uri.parse("android.resource://$packageName/raw/notify_done"), aa)
            })
        m.createNotificationChannel(
            NotificationChannel(CH_URGENT, "DSH 紧急（等你选择）",
                NotificationManager.IMPORTANCE_HIGH).apply {
                description = "DSH 提问待答的急促提示"
                lightColor = nc
                setSound(Uri.parse("android.resource://$packageName/raw/notify_question"), aa)
            })
        // 前台服务常驻通知：低优先级渠道=天然静音、不弹横幅
        m.createNotificationChannel(
            NotificationChannel(CH_SERVICE, "DSH 后台服务",
                NotificationManager.IMPORTANCE_LOW).apply {
                description = "监听服务常驻通知（静音）"
                lightColor = nc
                setSound(null, null)
            })
    }

    private fun serviceNotification(): Notification {
        val b = Notification.Builder(this, CH_SERVICE)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(if (state == "等待通行证") "等待通行证…" else "监听中…")
            .setSmallIcon(R.drawable.ic_stat_whale)
            // 常驻通知也带主题色徽章（v1.7.8）
            .setLargeIcon(themedLargeIcon(R.drawable.pet_idle))
            .setColor(ThemePrefs.color(this, R.attr.dshNotif))
            // 点常驻通知 = 点桌面图标：回到上次的现场（v1.32.36，用户「把点击通知栏的监听中的图标也进入主页改为也进入之前的现场」）
            .setContentIntent(restoreSceneIntent())
        // 常驻一键直达 DSH 网页：用最近一次推送带来的新鲜链接（v1.9.2）
        val web = prefs?.getString(KEY_WEB, "") ?: ""
        if (web.isNotEmpty()) b.addAction(webAction(web))
        // 多 DSH 常驻入口（v1.29.0）：登记过实例才挂选择器动作——不打开 App 也能选进哪台
        if (DshHosts.all(this).isNotEmpty()) b.addAction(chooseAction())
        return b.build()
    }

    // 「DSH 入口」（v1.29.0）：拉起主界面并让它弹实例选择器
    // （request code 与内容意图错开，防 FLAG_UPDATE_CURRENT 互相覆盖 extras）
    private fun chooseAction(): Notification.Action {
        val i = Intent(this, MainActivity::class.java).putExtra(EXTRA_SHOW_HOSTS, true)
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pi = PendingIntent.getActivity(this, NOTIF_SERVICE_ID * 1000 + 7, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return Notification.Action.Builder(
            android.R.drawable.ic_menu_sort_by_size, "DSH 入口", pi).build()
    }

    // 网页直达落点：App 内置 WebActivity 单实例窗口（v1.9.8）——
    // vivo 浏览器无视 SINGLE_TOP 每次新开标签页（v1.9.7 实测），自控窗口彻底复用
    // v1.18.0：消息通知的网页按钮带 mid/ts，WebActivity 打开即把该条标已读；
    // 常驻通知不带（request code 也分开，防 FLAG_UPDATE_CURRENT 互相覆盖 extras）
    private fun webAction(url: String, mid: Int = 0, ts: Long = 0): Notification.Action {
        val i = Intent(this, WebActivity::class.java).putExtra("url", url)
        if (mid != 0 || ts != 0L)
            i.putExtra("mmid", mid).putExtra("mts", ts).putExtra("mnid", mid)
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pi = PendingIntent.getActivity(this, url.hashCode() + mid, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return Notification.Action.Builder(
            android.R.drawable.ic_menu_view, "打开 DSH", pi).build()
    }

    // 已读按钮（v1.18.0）：广播给 AnswerReceiver——标已读 + 撤掉这条通知
    private fun readAction(mid: Int, ts: Long): Notification.Action {
        val i = Intent(this, AnswerReceiver::class.java).putExtra("act", "read")
            .putExtra("mid", mid).putExtra("ts", ts).putExtra("nid", mid)
        val pi = PendingIntent.getBroadcast(this, mid, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return Notification.Action.Builder(
            android.R.drawable.ic_menu_view, "已读", pi).build()
    }

    /**
     * 「回到上次的现场」用的内容意图（v1.32.36）：走和桌面图标**完全同一条路**——
     * ACTION_MAIN + CATEGORY_LAUNCHER + NEW_TASK，且不带任何 extra。系统会把已有任务按当前栈顶恢复；
     * 若它选择往栈上叠一个新的 MainActivity，MainActivity 自己的「光启动器意图 + !isTaskRoot ⇒ finish()」
     * 守卫会把它收掉，于是露出下层（通常是 DSH 内置网页）。原先用 activityIntent(MainActivity) 自带
     * CLEAR_TOP，点常驻通知会把网页清掉、只能回主页。消息事件通知（另一处 contentIntent）**不变**：
     * 点消息就该看到消息，仍进主页。
     */
    private fun restoreSceneIntent(): PendingIntent {
        val i = Intent(this, MainActivity::class.java)
            .setAction(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(
            this, RC_RESTORE_SCENE, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun activityIntent(cls: Class<*>, extras: Intent?): PendingIntent {
        val i = extras ?: Intent()
        i.setClass(this, cls)
        // 点通知不叠实例：singleTask + 清栈置顶，退一次就回桌面（v1.6.1）
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or
            Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(
            this, cls.hashCode() + (i.extras?.hashCode() ?: 0), i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    /**
     * 全量（重）连：按设备清单逐条建连。
     *
     * v1.34.0 起一个 App 可以同时订阅多台机器，所以「连接」从单例变成 N 条；
     * 每条的退避、游标、状态各自独立，一台掉线不牵连其它（旧实现共用一个 `reconnectDelay`）。
     */
    private fun connectAll() {
        running = true
        gen++
        conns.values.forEach { runCatching { it.cancel() } }
        conns.clear()
        backoff.clear()
        subStates.clear()
        val devs = Devices.subs(this)
        if (devs.isEmpty()) {
            // 还没把通行证交给大肥鱼：服务保持前台运行，不连接、不重连
            state = "等待通行证"
            getSystemService(NotificationManager::class.java)
                .notify(NOTIF_SERVICE_ID, serviceNotification())
            return
        }
        state = "连接中…"
        devs.forEach { connectOne(it) }
        notifyService()
    }

    /** 建一条订阅（按 topic 归并：同 topic 的若干设备共用一条流） */
    private fun connectOne(dev: Devices.Dev) {
        val key = dev.topicKey
        if (conns.containsKey(key)) return
        val myGen = gen
        // 游标按设备存：换设备、重连都只补自己那台漏掉的
        val since = prefs?.getLong("lastTs:" + dev.id, 0L) ?: 0L
        // 还没有游标时不要用 latest：`latest` 只给「订阅之后新产生的」，而订阅本身要花时间
        // （首次启动、pm clear 后重启、弱网重连都可能几秒到几十秒）。这段时间里推来的消息
        // 会被永久错过 —— 2026-10-30 的 QA 就是这么假的：推送 21:48:13 发出、12 秒后订阅才成，
        // 消息在 21:48:46 才补进来，而断言早已读过 prefs。改成回看 10 分钟，宁可多补几条历史，
        // 也不要丢通知（ntfy 的 since 支持 `10m` 这种时长写法）。
        val url = wsUrl(dev.base, dev.topic) + "?since=" + if (since > 0) since.toString() else "10m"
        val req = Request.Builder().url(url)
            .header("Authorization", "Bearer ${dev.token}").build()
        subStates[key] = "连接中…"
        conns[key] = client!!.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                subStates[key] = "已连接"
                backoff[key] = 2000L
                publishState(notify = true)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleMessage(text, key, dev.id)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                retryLater(key, "对端关闭($code)", myGen)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                val code = response?.code ?: 0
                val st = if (code == 401 || code == 403) "通行证被拒($code)"
                else "断开: ${t.message}"
                retryLater(key, st, myGen)
            }
        })
    }

    /** 单个频道失败后按自己的退避重连 */
    private fun retryLater(key: String, st: String, myGen: Int) {
        subStates[key] = st
        publishState(notify = false)
        val d = backoff[key] ?: 2000L
        backoff[key] = minOf(d * 2, 60000L)
        handler.postDelayed({
            if (!running || myGen != gen) return@postDelayed
            conns.remove(key)
            val dev = Devices.subs(this).firstOrNull { it.topicKey == key } ?: return@postDelayed
            connectOne(dev)
        }, d)
    }

    /** 把各频道状态汇总成一句话（老的 [state] 仍是这句话，界面兼容） */
    private fun publishState(notify: Boolean) {
        val devs = Devices.subs(this)
        state = when {
            devs.isEmpty() -> "等待通行证"
            else -> {
                val sts = devs.map { subStates[it.topicKey] ?: "连接中…" }
                val ok = sts.count { it == "已连接" }
                val bad = sts.firstOrNull { it.startsWith("通行证被拒") }
                when {
                    ok == devs.size && devs.size == 1 -> "已连接"
                    ok == devs.size -> "已连接 ${devs.size} 台"
                    bad != null && ok == 0 && devs.size == 1 -> bad
                    else -> "已连接 $ok/${devs.size} 台"
                }
            }
        }
        runCatching { listeners.forEach { it.onNewMsg() } }
        if (notify) notifyService()
    }

    private fun notifyService() {
        runCatching {
            getSystemService(NotificationManager::class.java)
                .notify(NOTIF_SERVICE_ID, serviceNotification())
        }
    }

    // 立绘合成到主题色圆角底：OriginOS 无视 colorized 卡片染色（v1.7.6 实测），
    // 但 largeIcon 归 App 管——右侧徽章保证跟随主题（v1.7.7）
    private fun themedLargeIcon(resId: Int): android.graphics.Bitmap {
        val src = BitmapFactory.decodeResource(resources, resId)
        val size = maxOf(src.width, src.height)
        val out = android.graphics.Bitmap.createBitmap(size, size,
            android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(out)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        p.color = ThemePrefs.color(this, R.attr.dshNotif)
        val r = size * 0.22f
        c.drawRoundRect(0f, 0f, size.toFloat(), size.toFloat(), r, r, p)
        c.drawBitmap(src, (size - src.width) / 2f, (size - src.height) / 2f, p)
        return out
    }

    /**
     * 处理一条推送。
     *
     * @param key   这条流对应的 `base|topic`（[connectOne] 建立时知道的）
     * @param devId 该频道首选设备的 id，用于「同 topic 多台机器」无法靠 `#name` 区分时兜底
     */
    private fun handleMessage(raw: String, key: String, devId: String) {
        try {
            val o = JSONObject(raw)
            if (o.optString("event") != "message") return
            val title = o.optString("title", "DSH")
            val body = o.optString("message", "")
            val prio = o.optInt("priority", 3)
            val ts = o.optLong("time", System.currentTimeMillis() / 1000)
            prefs?.edit()?.putLong("lastTs:" + devId, ts + 1)?.apply()
            // 这台机器是谁（v1.34.5 重排）：`#name` 精确匹配 → 按 `#web` 的机器指纹
            // （scheme://host:port，同机重启只换 token 不换它）反查 → 只有「这个 topic 上仅一台」
            // 才回指频道首选设备。多台时认不出就**不标注、不改 web**：v1.34.3 之前那种
            // 「匹配不上就拿第一台兜底」会把别人的链接盖到这一行上（2026-11-01：laptop 行
            // 被工作VM 的网页顶掉，点 laptop 进的是工作VM）。
            val hostName0 = nameRegex.find(body)?.groupValues?.get(1)?.trim() ?: ""
            // 网页直达链接：#web <url>，钩子现取 token 拼 tailnet 基址（v1.9.2）；
            // v1.34.5 起提前到这里解析，认机器要用它
            val webLink = webRegex.find(body)?.groupValues?.get(1) ?: ""
            val attrId = Devices.resolve(this, hostName0, devId, webLink)
            lastMessage = "$title：$body"

            // 作答回声（v1.13.0）：relay 在任意端作答成功后发 priority=1 静默消息——
            // 撤掉该提问的通知、卡片入已答态；不渲染新卡片、不弹通知
            if (body.startsWith("#ans ")) {
                val rest = body.substring(5).trim()
                val ansCallId = rest.substringBefore(" ")
                val ansLabel = rest.substringAfter(" ", "")
                if (ansCallId.isNotEmpty()) {
                    try {
                        val arr = JSONArray(prefs?.getString("msgs", "[]") ?: "[]")
                        for (k in 0 until arr.length()) {
                            val m = arr.optJSONObject(k) ?: continue
                            if (m.optString("callId") == ansCallId) {
                                getSystemService(NotificationManager::class.java)
                                    .cancel(m.optInt("nid"))
                                break
                            }
                        }
                    } catch (e: Exception) { }
                    // 网页/relay 端作答也走这条回声：作答即已读（v1.28.0）；
                    // 监督者代答前缀除外——用户没看过，未读留着
                    val auto = ansLabel.startsWith("【监督者自动唤醒】")
                    markAnswered(this, ansCallId,
                        if (ansLabel.isEmpty()) "已作答" else ansLabel, read = !auto)
                }
                return
            }

            // 换通行证（v1.34.8）：插件重新开通（/enroll）后 topic 与 token 全换，旧订阅立刻 403。
            // 插件在换之前会往**旧 topic** 补一条 `#sysmove`（带新的 topic/token/网页），
            // 这里就地改掉这台设备的凭据并重连，用户不必重扫码。
            if (body.startsWith("#sysmove")) {
                val newTopic = Regex("\n#topic (\\S+)").find(body)?.groupValues?.get(1) ?: ""
                val newToken = Regex("\n#token (\\S+)").find(body)?.groupValues?.get(1) ?: ""
                if (attrId.isNotEmpty() && newTopic.isNotEmpty() && newToken.isNotEmpty()) {
                    Devices.updatePass(this, attrId, newTopic, newToken)
                    if (webLink.isNotEmpty()) Devices.setWeb(this, attrId, webLink)
                    handler.post { connectAll() }
                }
                return
            }

            // 网页入口自动续期（v1.34.7）：插件每次上线广播一条 `#syslink` + `#web`，
            // 这里只更新这台设备存的网页链接，**不入消息列表、不弹通知**。
            // 为什么需要：DSH 一重启 token 全换，手机上存的旧链接点进去就是 401，
            // 用户只能重新扫码；有了这条，重启后链接自动换成新的。
            if (body.startsWith("#syslink")) {
                if (attrId.isNotEmpty() && webLink.isNotEmpty()) {
                    Devices.setWeb(this, attrId, webLink)
                }
                // v1.34.9：机器名称改了也要跟着变——插件在面板里改完「机器名称」后会重发这条，
                // 手机上不重扫码就能看到新名字（旧插件不带 `#name`，这里自然跳过）。
                if (attrId.isNotEmpty() && hostName0.isNotEmpty()) {
                    Devices.rename(this, attrId, hostName0)
                }
                return
            }

            val callId = linkRegex.find(body)?.groupValues?.get(1)?.let {
                try { URLDecoder.decode(it, "UTF-8") } catch (e: Exception) { it }
            }
            // 直答载荷：#opts qid=标签|标签（钩子仅单问题 2-3 选项时追加，v1.9.0）
            val trailer = optsRegex.find(body)?.groupValues?.get(1)
            var directQid = ""
            var directLabels: List<String> = emptyList()
            if (trailer != null && trailer.contains("=")) {
                val qid = trailer.substringBefore("=")
                val labels = trailer.substringAfter("=").split("|").filter { it.isNotEmpty() }
                if (qid.isNotEmpty() && labels.size in 2..3) { directQid = qid; directLabels = labels }
            }
            // 自由作答落点的问题 id：#opts 的 qid 优先，其次 #qid trailer，都没有降级 q0（v1.11.0）。
            // 服务端按注册的问题 id 校验，单问题场景 q0 常见；猜错只会走"没递出去"toast，不崩
            val qidLine = qidRegex.find(body)?.groupValues?.get(1) ?: ""
            val freeQid = if (directQid.isNotEmpty()) directQid
                          else if (qidLine.isNotEmpty()) qidLine else "q0"
            // 自研 App 原生渲染，通知里不展示裸链接与机器 trailer（#qid 也算 trailer，v1.11.0）
            // #name 同为机器 trailer（v1.29.0）：它只喂实例清单，不进正文
            val displayBody = body.replace(Regex("\n*📱 作答: https?://\\S+"), "")
                .replace(Regex("\n#opts .*$", RegexOption.MULTILINE), "")
                .replace(Regex("\n#web .*$", RegexOption.MULTILINE), "")
                .replace(Regex("\n#name .*$", RegexOption.MULTILINE), "")
                .replace(Regex("\n#qid .*$", RegexOption.MULTILINE), "").trim()
            // v1.21.0：掺入 ts——同标题正文的重复推送（如连续两轮任务结束）
            // 不再共用 mid：已读互不牵连，通知也不再互相顶替
            val nid = (title + body + ts).hashCode()

            // 保留最近 30 条供主页渲染（v1.9.9 由 10 扩容）
            try {
                val old = JSONArray(prefs?.getString("msgs", "[]") ?: "[]")
                val m = JSONObject()
                m.put("title", title); m.put("body", displayBody); m.put("ts", ts)
                // 显式已读的主键（v1.18.0）：所有消息都存，不再只挂在 callId 分支里
                m.put("mid", nid)
                // 来源设备（v1.34.0）：主页据此排序/标注「哪台发来的」，吊销时也能看清是谁
                if (attrId.isNotEmpty()) m.put("dev", attrId)
                // 新消息默认未读：主界面标题前带强调色圆点，看过后由 MainActivity 置 true（v1.9.9）
                m.put("read", false)
                // 每条消息自带自己那台机器的网页直达链接（v1.9.4）
                if (webLink.isNotEmpty()) m.put("web", webLink)
                if (callId != null) {
                    m.put("callId", callId)
                    m.put("nid", nid)
                    // 自由作答的问题 id 随消息存一份：通知输入框提交与后续入口都用它（v1.11.0）
                    m.put("qid", freeQid)
                    // 主界面直答：选项存进消息记录（v1.9.1）
                    if (directLabels.isNotEmpty()) {
                        val o = JSONObject()
                        o.put("qid", directQid)
                        o.put("labels", JSONArray(directLabels))
                        m.put("opts", o)
                    }
                }
                val updated = JSONArray().put(m)
                for (i in 0 until minOf(old.length(), 29)) updated.put(old.getJSONObject(i))
                prefs?.edit()?.putString("msgs", updated.toString())?.apply()
                listeners.forEach { it.onNewMsg() }
            } catch (e: Exception) { }

            val ch = if (prio >= 4) CH_URGENT else CH_NORMAL
            // 网页直达链接换新（DSH Web 重启后 token 必变）：持久化并重发常驻通知跟随（v1.9.2）
            if (webLink.isNotEmpty()) {
                // 实例清单登记（v1.29.0）：每台推送过的 DSH 都留一条，供主页/常驻通知的
                // 「DSH 入口」选择器用；名称取 `#name` 尾巴（缺省 host:port）
                val hostName = hostName0.takeIf { it.isNotEmpty() }
                val grew = DshHosts.upsert(this, webLink, hostName)
                // v1.34.3：设备清单里那一行的「点这里进它的网页」要跟**这台机器**的最新链接走。
                // DSH Web 每次重启 token 必变，扫码那一刻存的 web 会过期；认得出这条推送是谁发的
                // （attrId 非空）才写，认不出不瞎写，免得又把别人的链接盖到这一行上。
                if (attrId.isNotEmpty()) Devices.setWeb(this, attrId, webLink)
                // v1.34.15：发版通知的 `#web` 是 apk 下载链接——这一次点击拿去下载可以，
                // 但不能覆盖全局网页入口，否则每次发完版，点常驻通知/状态卡进本设备就是下载。
                val webChanged = !DshHosts.isDownloadLink(webLink) && webLink != prefs?.getString(KEY_WEB, "")
                if (webChanged) prefs?.edit()?.putString(KEY_WEB, webLink)?.apply()
                // 清单变了也要重发常驻通知，否则新增的「DSH 入口」动作要等下次状态刷新才出现
                if (webChanged || grew)
                    getSystemService(NotificationManager::class.java)
                        .notify(NOTIF_SERVICE_ID, serviceNotification())
            }
            val largeArt = if (prio >= 4) R.drawable.pet_please else R.drawable.pet_success
            val b = Notification.Builder(this, ch)
                .setContentTitle(title)
                .setContentText(displayBody)
                .setStyle(Notification.BigTextStyle().bigText(displayBody))
                .setSmallIcon(R.drawable.ic_stat_whale)
                .setLargeIcon(themedLargeIcon(largeArt))
                .setColor(ThemePrefs.color(this, R.attr.dshNotif))
                // 整条通知穿主题色——vivo 折叠态下普通着色几乎不可见（v1.7.4）
                .setColorized(true)
                .setAutoCancel(true)
                .setContentIntent(activityIntent(MainActivity::class.java, null))
            // 按钮编排（AOSP action limit 3）：2-3 选项直答；≤2 选项时留"肥鱼快答"兜底位
            if (callId != null) {
                if (directLabels.isNotEmpty()) {
                    for (lb in directLabels) b.addAction(Notification.Action.Builder(
                        android.R.drawable.ic_menu_send, lb,
                        answerIntent(callId, directQid, lb, nid)).build())
                    if (directLabels.size <= 2)
                        b.addAction(quickAction(callId, freeQid, nid, directLabels))
                } else b.addAction(quickAction(callId, freeQid, nid, directLabels))
            }
            // 网页直达补位：任务结束、或提问直答选项<2 时名额有空（v1.9.2）
            val web = if (webLink.isNotEmpty()) webLink
                      else (prefs?.getString(KEY_WEB, "") ?: "")
            if (web.isNotEmpty() && (callId == null || directLabels.size < 2))
                b.addAction(webAction(web, nid, ts))
            // 已读按钮（v1.18.0）：任务结束通知专属——提问通知动作位被作答占满，
            // 且作答本身即已读语义，无需再加
            if (callId == null) b.addAction(readAction(nid, ts))
            getSystemService(NotificationManager::class.java).notify(nid, b.build())
        } catch (e: Exception) {
            // ignore malformed frames
        }
    }

    // 通知栏"肥鱼快答"（v1.11.0）：挂 RemoteInput，点按钮直接弹 SystemUI 输入框——
    // choices 是前 3 个选项标签（点 chip 即以该文本提交），空数组则只有输入框；
    // 提交走 AnswerReceiver 广播（custom 字段）。SystemUI 不弹框时结果为 null，
    // AnswerReceiver 降级拉起 QuickAnswerActivity，行为等同旧版，零回归。
    private fun quickAction(callId: String, qid: String, nid: Int,
                            labels: List<String>): Notification.Action {
        // allowFreeInput 默认 true（有 choices 时输入框与 chips 共存），无需显式设；
        // setRemoteInputs 是隐藏方法，公开路径用 addRemoteInput（API 24）
        val ri = RemoteInput.Builder("reply")
            .setLabel("自由作答")
            .setChoices(labels.take(3).toTypedArray())
            .build()
        return Notification.Action.Builder(
            android.R.drawable.ic_menu_send, "肥鱼快答", replyIntent(callId, qid, nid))
            .addRemoteInput(ri).build()
    }

    // 回复 PendingIntent（v1.15.0）：改 activity 直达 QuickAnswerActivity——Android 14+
    // 禁止"通知→广播→拉活动"蹦床，广播降级路径在 Android 16 会被静默拦死；
    // activity PendingIntent 无此限制，且 RemoteInput 结果同样随 intent 送达。
    // 必须 FLAG_MUTABLE（SystemUI 要把输入结果写回 intent）
    private fun replyIntent(callId: String, qid: String, nid: Int): PendingIntent {
        val i = Intent(this, QuickAnswerActivity::class.java)
            .putExtra("callId", callId).putExtra("qid", qid)
            .putExtra("nid", nid).putExtra("replySlot", true)
        return PendingIntent.getActivity(this, (callId + "#reply").hashCode(), i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
    }

    private fun answerIntent(callId: String, qid: String, label: String, nid: Int): PendingIntent {
        val i = Intent(this, AnswerReceiver::class.java)
            .putExtra("callId", callId).putExtra("qid", qid)
            .putExtra("label", label).putExtra("nid", nid)
        return PendingIntent.getBroadcast(this, (callId + qid + label).hashCode(), i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}
