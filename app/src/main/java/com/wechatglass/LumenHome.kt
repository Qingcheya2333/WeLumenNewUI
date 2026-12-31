package com.wechatglass

import android.app.Activity
import android.util.Log
import android.view.Gravity
import android.view.View
import android.widget.TextView
import android.view.ViewGroup
import android.widget.FrameLayout
import com.wechatglass.lumen.LumenPanelPage
import com.wechatglass.lumen.LumenSideRailView
import com.wechatglass.lumen.LumenTheme
import java.lang.ref.WeakReference

/**
 * Lumen 模式宿主（建在 NewUI 之上）—— 把 LauncherUI 的 4 个 tab 换成 design-ref.html 界面。
 *
 *  侧栏   LumenSideRailView：74dp 收起 / 186dp 展开、整栏按设计稿自绘（logo、4 项、高亮条、角标、me-card）
 *  内容   LumenPanelPage ×4：chrome（kicker + 21sp 标题 + 33dp 搜索框 + 加号菜单）+ 自建 ListView
 *
 * 做法照 NewUI 的 M3PageHost：把自建页 addView 到微信 ViewPager 每一页的容器，盖住原生页；
 * 原生页留在下面当数据源和点击目标。
 */
class LumenHome(private val activity: Activity, private val decor: View) {

    companion object {
        private const val TAG = "WeChatGlassLumen"
        private const val MATCH_PARENT = ViewGroup.LayoutParams.MATCH_PARENT
    }

    private var pager: ViewGroup? = null
    private var rail: LumenSideRailView? = null
    private val pages = arrayOfNulls<LumenPanelPage>(4)
    private var selected = 0
    var installed = false
        private set

    private var root: FrameLayout? = null
    private var panelHost: FrameLayout? = null

    fun install() {
        // 深色模式跟随系统（Ui.isNight 已是 NewUI 的现成工具）
        LumenTheme.applyNight(Ui.isNight(activity))
        if (installed) {
            update()
            return
        }
        val dg = decor as? ViewGroup ?: return
        val pg = findViewPager(dg) ?: return
        pager = pg

        val overlay = FrameLayout(activity)
        overlay.tag = LumenTheme.TAG_RAIL
        overlay.setBackgroundColor(LumenTheme.BG)
        overlay.isClickable = true
        dg.addView(overlay, ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        // 顶到最前：NewUI 的顶栏 overlay、液态玻璃底栏、M3 页都会往 DecorView 上加视图，
        // 我们必须永远在它们之上
        overlay.post { overlay.bringToFront() }
        root = overlay

        // 面板容器：左侧留出侧栏宽度 + 间距，右侧 10dp，上下留白
        val host = FrameLayout(activity)
        host.setBackgroundColor(LumenTheme.BG)
        overlay.addView(host, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        panelHost = host

        val railView = LumenSideRailView(
            activity,
            arrayOf("聊天", "通讯录", "发现", "我"),
            arrayOf(-1, -1, -1, -1),
            { idx -> selectTab(idx) },
            readMeName(),
            readMeId()
        )
        railView.tag = LumenTheme.TAG_RAIL
        overlay.addView(railView, railLayoutParams())
        railView.onExpand = { p ->
            // 展开时内容区跟着左移，跟设计稿 .panel 联动
            panelHost?.layoutParams = (panelHost?.layoutParams as? FrameLayout.LayoutParams ?: FrameLayout.LayoutParams(-1, -1)).also { lp ->
                lp.leftMargin = Ui.dp(activity, 10f + LumenTheme.RAIL_W + (LumenTheme.RAIL_W_WIDE - LumenTheme.RAIL_W) * p + 8f)
                panelHost?.layoutParams = lp
            }
        }
        rail = railView
        installed = true
        update()
        ensureDataWatcher()
    }

    private val dataHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var dataWatcherRunning = false

    /**
     * 会话/联系人索引是异步加载的（NewUI 启动后 2.5s 才开始读库），
     * 未读数也会变。每 2s 刷新一次当前可见页的数据。
     */
    private fun ensureDataWatcher() {
        if (dataWatcherRunning) return
        dataWatcherRunning = true
        val runnable = object : Runnable {
            override fun run() {
                try {
                    if (!installed) {
                        dataWatcherRunning = false
                        return
                    }
                    val page = pages[selected] ?: return
                    val fresh = when (selected) {
                        0 -> buildChatRows()
                        1 -> buildContactRows()
                        2 -> buildDiscoverRows()
                        else -> buildMeRows()
                    }
                    val cur = currentPageRows(page)
                    if (cur != fresh.size) {
                        page.submit(fresh)
                    } else {
                        // 内容可能变了（未读/预览），低频强制刷一次
                        if (System.currentTimeMillis() % 10000 < 2000) page.submit(fresh)
                    }
                    val wasDark = LumenTheme.DARK
                    LumenTheme.applyNight(Ui.isNight(activity))
                    if (wasDark != LumenTheme.DARK) {
                        // 深浅切换：整层重建（chrome/列表颜色都来自 token）
                        rebuildAll()
                    }
                } catch (_: Throwable) {
                }
                dataHandler.postDelayed(this, 2000L)
            }
        }
        dataHandler.postDelayed(runnable, 500L)
    }

    private fun currentPageRows(page: LumenPanelPage): Int =
        try {
            val m = page.javaClass.getDeclaredMethod("rowCountInternal")
            m.isAccessible = true
            m.invoke(page) as Int
        } catch (_: Throwable) {
            -1
        }

    /** 深浅切换后整层重建：面板 chrome、列表、侧栏颜色全部重取 token */
    private fun rebuildAll() {
        try {
            panelHost?.let { host ->
                for (t in 0..3) {
                    val old = pages[t]
                    if (old != null) {
                        host.removeView(old)
                        pages[t] = rebuildPage(t)
                        host.addView(pages[t], FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                        pages[t]?.visibility = if (t == selected) View.VISIBLE else View.GONE
                    }
                }
            }
            // 侧栏颜色在 onDraw 里每次取 token，invalidate 即可
            rail?.invalidate()
        } catch (_: Throwable) {}
    }

    private fun railLayoutParams(): FrameLayout.LayoutParams {
        val lp = FrameLayout.LayoutParams(
            Ui.dp(activity, LumenTheme.RAIL_W + 10f),
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        lp.gravity = Gravity.START
        lp.leftMargin = Ui.dp(activity, 10f)
        lp.topMargin = Ui.statusBarHeight(decor) + Ui.dp(activity, 8f)
        lp.bottomMargin = Ui.dp(activity, 12f)
        return lp
    }

    fun update() {
        // 每次同步都把自己顶到最前（NewUI 的 keepNativeBarHidden 会 bringToFront 它的 overlay）
        root?.post { root?.bringToFront() }
        hideLiquidTabBar()
        val host = panelHost ?: return
        val lp = host.layoutParams as? FrameLayout.LayoutParams ?: FrameLayout.LayoutParams(-1, -1)
        lp.leftMargin = Ui.dp(activity, 10f + LumenTheme.RAIL_W + 8f)
        lp.rightMargin = Ui.dp(activity, 10f)
        lp.topMargin = Ui.statusBarHeight(decor) + Ui.dp(activity, 8f)
        lp.bottomMargin = Ui.dp(activity, 10f)
        host.layoutParams = lp
        for (tab in 0..3) {
            val page = pages[tab] ?: rebuildPage(tab).also { pages[tab] = it }
            if (page.parent == null) {
                host.addView(page, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            }
            page.visibility = if (tab == selected) View.VISIBLE else View.GONE
        }
    }

    private fun rebuildPage(tab: Int): LumenPanelPage {
        val page = LumenPanelPage(activity, tab,
            { open ->
                pages[tab]?.chrome?.showPlusMenu(open)
            },
            { row -> onRowClick(tab, row) },
            { q -> applySearch(tab, q) },
            { action -> onMenuAction(action) },
            { row, anchorView ->
                // 长按会话 → 微信原生会话菜单（删除/置顶/免打扰）
                if (tab == 0 && row.username.isNotEmpty()) {
                    HomeGlassHook.openLumenNativeMenu(activity, row.username, anchorView)
                } else false
            }
        )
        when (tab) {
            0 -> {
                page.setChrome("WECHAT · 消息", "聊天", "搜索聊天记录")
                page.submit(buildChatRows())
            }
            1 -> {
                page.setChrome("WECHAT · 联系人", "通讯录", "搜索联系人")
                page.submit(buildContactRows())
            }
            2 -> {
                page.setChrome("WECHAT · 探索", "发现", null)
                page.submit(buildDiscoverRows())
            }
            else -> {
                page.setChrome("WECHAT · 个人", "我", null)
                page.submit(buildMeRows())
            }
        }
        return page
    }

    /** 外部 tab 同步（微信原生 tab/ViewPager 变化时调用） */
    fun onTabChanged(tab: Int) {
        ensureDataWatcher()

        if (tab < 0 || tab > 3) return
        if (selected == tab) return
        selected = tab
        rail?.setSelected(tab, false)
        for (t in 0..3) {
            pages[t]?.visibility = if (t == tab) View.VISIBLE else View.GONE
        }
    }

    private fun selectTab(idx: Int) {
        if (idx < 0 || idx > 3) return
        selected = idx
        rail?.setSelected(idx, true)
        // 同步微信原生 pager，让原生数据/状态跟着走
        try {
            val pg = pager
            if (pg != null) {
                val m = pg.javaClass.getMethod("setCurrentItem",
                    Int::class.javaPrimitiveType, Boolean::class.javaPrimitiveType)
                m.invoke(pg, idx, true)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "setCurrentItem: ${t.message}")
        }
        for (t in 0..3) {
            pages[t]?.visibility = if (t == idx) View.VISIBLE else View.GONE
        }
    }

    private fun onRowClick(tab: Int, row: LumenPanelPage.LumenRow) {
        try {
            // 发现 / 我 的入口行：转发给微信原生对应页面
            if (tab == 2 || tab == 3) {
                openEntry(row.title)
                return
            }
            if (row.username.isEmpty()) return
            val i = android.content.Intent()
            if (tab == 0) {
                i.setClassName(activity, "com.tencent.mm.ui.chatting.ChattingUI")
                i.putExtra("Chat_User", row.username)
            } else if (tab == 1) {
                i.setClassName(activity, "com.tencent.mm.plugin.profile.ui.ContactInfoUI")
                i.putExtra("Contact_User", row.username)
            } else return
            activity.startActivity(i)
        } catch (t: Throwable) {
            Log.w(TAG, "rowClick: ${t.message}")
        }
    }

    /**
     * 发现 / 我 的入口跳转 —— 与 NewUI M3GridPage 相同的做法：
     * 在微信原生页的列表里找到标题匹配的那一行，调它的 performClick()。
     * 原生页一直活着（只是被 Lumen 面板盖住），点击行为/回退与微信完全一致。
     */
    private fun startNative(cls: String, warm: Boolean = true): Boolean {
        try {
            if (warm) {
                activity.startActivity(activity.intent)   // 确保 LauncherUI 在前台
            }
            val i = android.content.Intent()
            i.setClassName(activity, cls)
            i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or
                       android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP)
            activity.startActivity(i)
            return true
        } catch (t: Throwable) {
            Log.w(TAG, "startNative $cls: ${t.message}")
            return false
        }
    }

    private fun openEntry(name: String) {
        try {
            val pg = pager ?: return
            val tabIndex = when (name) {
                    // 朋友圈走 SnsUserUI 直启（已实测可用）
                "朋友圈" -> {
                    startNative("com.tencent.mm.plugin.sns.ui.SnsUserUI")
                    return
                }
                // 其余发现页条目 → pager tab 2；我页条目 → tab 3
                "视频号", "扫一扫", "小程序", "游戏" -> 2
                "服务", "收藏", "卡包", "设置" -> 3
                else -> return
            }
            val container = pg.getChildAt(tabIndex) as? ViewGroup ?: return
            val nativeList = findNativeList(container)
            if (nativeList == null) {
                Log.w(TAG, "openEntry: native list not found for $name")
                return
            }
            // 切到那一页（微信自己也会把 pager 滑过去），再点原生行
            try {
                val m = pg.javaClass.getMethod("setCurrentItem",
                    Int::class.javaPrimitiveType, Boolean::class.javaPrimitiveType)
                m.invoke(pg, tabIndex, true)
            } catch (_: Throwable) {}
            // 等微信把页滑过去、原生列表可见后再点
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                try {
                    if (!clickNativeRow(nativeList, name)) {
                        Log.w(TAG, "openEntry: native row '$name' not found")
                    }
                } catch (t: Throwable) {
                    Log.w(TAG, "openEntry click: ${t.message}")
                }
            }, 350L)
        } catch (t: Throwable) {
            Log.w(TAG, "openEntry $name: ${t.message}")
        }
    }

    /** 在原生列表里按标题找行并 performClick */
    private fun clickNativeRow(listView: View, title: String): Boolean {
        // RecyclerView / ListView 都按 adapter 遍历
        try {
            val adapter = when (listView) {
                is android.widget.AbsListView -> listView.adapter
                else -> {
                    val m = listView.javaClass.getMethod("getAdapter")
                    m.invoke(listView)
                }
            } ?: return false
            val countM = adapter.javaClass.getMethod("getCount")
            val count = (countM.invoke(adapter) as Number).toInt()
            for (pos in 0 until count) {
                val item = try {
                    adapter.javaClass.getMethod("getItem", Int::class.javaPrimitiveType)
                        .invoke(adapter, pos)
                } catch (_: Throwable) { null } ?: continue
                val titleFromItem = readStringField(item, "h", "title", "name")
                if (titleFromItem == title) {
                    // 找到数据对象，需要让列表滚到该位置再点可见行
                    scrollToPosition(listView, pos)
                    android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                        try { clickVisibleRow(listView, title, pos) } catch (_: Throwable) {}
                    }, 250L)
                    return true
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "clickNativeRow: ${t.message}")
        }
        return false
    }

    private fun scrollToPosition(listView: View, pos: Int) {
        try {
            when (listView) {
                is android.widget.AbsListView -> {
                    listView.setSelection(pos)
                    listView.smoothScrollToPosition(pos)
                }
                else -> {
                    // RecyclerView
                    val lm = listView.javaClass.getMethod("getLayoutManager").invoke(listView)
                    lm?.javaClass?.getMethod("scrollToPosition", Int::class.javaPrimitiveType)
                        ?.invoke(lm, pos)
                }
            }
        } catch (_: Throwable) {}
    }

    private fun clickVisibleRow(listView: View, title: String, adapterPos: Int) {
        // 在可见子 View 里找标题匹配的行，取行内第一个含该标题的 TextView 的祖先点击
        try {
            val texts = ArrayList<Pair<TextView, android.view.ViewParent>>()
            collectTitleViews(listView, title, texts)
            if (texts.isEmpty()) return
            val tv = texts[0].first
            // 沿父链找可点击容器
            var p: android.view.ViewParent = tv.parent
            var guard = 0
            while (p is View && guard++ < 12) {
                if (p.isClickable) {
                    p.performClick()
                    return
                }
                p = p.parent
            }
            tv.performClick()
        } catch (_: Throwable) {}
    }

    private fun collectTitleViews(root: View, title: String,
                                  out: ArrayList<Pair<TextView, android.view.ViewParent>>) {
        if (root is TextView && root.text?.toString() == title) {
            out.add(root to root.parent)
            return
        }
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                collectTitleViews(root.getChildAt(i), title, out)
                if (out.size >= 3) return
            }
        }
    }

    private fun readStringField(obj: Any, vararg names: String): String? {
        for (n in names) {
            try {
                val f = obj.javaClass.getDeclaredField(n)
                f.isAccessible = true
                val v = f.get(obj)
                if (v is CharSequence && v.isNotBlank()) return v.toString()
            } catch (_: Throwable) {}
        }
        return null
    }

    private fun findNativeList(v: ViewGroup): View? {
        if (v is android.widget.AbsListView) return v
        if (v.javaClass.name.contains("RecyclerView")) return v
        for (i in 0 until v.childCount) {
            val c = v.getChildAt(i) as? ViewGroup ?: continue
            val f = findNativeList(c)
            if (f != null) return f
        }
        return null
    }

    private fun onMenuAction(action: String) {
        when (action) {
            // 扫一扫：NewUI HomeGlassHook 已有原生扫一扫入口（复制了原生 toolbar 图标的点击）
            "scan" -> HomeGlassHook.openScanForLumen(activity)
            // 发起群聊：选人页（实机验证可直启，需微信在前台）
            "group" -> startNative("com.tencent.mm.ui.contact.SelectContactUI")
            // 添加朋友：搜索主页（含添加朋友入口，实机验证可直启）
            "addfriend" -> startNative("com.tencent.mm.plugin.search.ui.FTSInfoUI")
            // 收付款：服务页（收付款二维码在服务页里）
            "pay" -> startNative("com.tencent.mm.plugin.mall.ui.MallIndexUIv2")
        }
    }

    private fun applySearch(tab: Int, query: String) {
        val page = pages[tab] ?: return
        val all = when (tab) {
            0 -> buildChatRows()
            1 -> buildContactRows()
            2 -> buildDiscoverRows()
            else -> buildMeRows()
        }
        page.submit(if (query.isBlank()) all
        else all.filter { it.title.contains(query, true) || it.subtitle.contains(query, true) })
    }

    // ------------------------------------------------------------------
    // 数据：从 NewUI 的 ConversationIndex 读真实会话/联系人
    // ------------------------------------------------------------------
    private fun buildChatRows(): List<LumenPanelPage.LumenRow> {
        val out = ArrayList<LumenPanelPage.LumenRow>()
        try {
            val all = ArrayList<ConversationIndex.Entry>()
            all.addAll(ConversationIndex.groups())
            all.addAll(ConversationIndex.friends())
            // 带会话的排前面（有 preview 的）
            all.sortByDescending { it.hasConversation }
            for (e in all) {
                if (e == null) continue
                val name = e.display ?: ""
                if (name.isEmpty()) continue
                out.add(LumenPanelPage.LumenRow(
                    0, name,
                    e.preview ?: "",
                    timeText(e.time),
                    e.unread.coerceAtLeast(0),
                    "", firstLetter(name), colorFor(name),
                    "", false, e.username
                ))
            }
        } catch (t: Throwable) {
            Log.w(TAG, "buildChatRows: ${t.message}")
        }
        if (out.isEmpty()) {
            out.add(LumenPanelPage.LumenRow(0, "暂无会话", "打开聊天后自动加载"))
        }
        return out
    }

    private fun buildContactRows(): List<LumenPanelPage.LumenRow> {
        val out = ArrayList<LumenPanelPage.LumenRow>()
        try {
            for (e in ConversationIndex.contacts()) {
                val name = e.display ?: e.username
                out.add(LumenPanelPage.LumenRow(
                    1, name, "", "", 0, "",
                    firstLetter(name), colorFor(name), "", false, e.username
                ))
            }
        } catch (t: Throwable) {
            Log.w(TAG, "buildContactRows: ${t.message}")
        }
        return out
    }

    private fun buildDiscoverRows(): List<LumenPanelPage.LumenRow> = listOf(
        LumenPanelPage.LumenRow(3, "朋友圈", icon = "discover"),
        LumenPanelPage.LumenRow(3, "视频号", icon = "scan"),
        LumenPanelPage.LumenRow(3, "扫一扫", icon = "scan"),
        LumenPanelPage.LumenRow(3, "小程序", icon = "me"),
        LumenPanelPage.LumenRow(3, "游戏", icon = "discover")
    )

    private fun buildMeRows(): List<LumenPanelPage.LumenRow> = listOf(
        LumenPanelPage.LumenRow(4, readMeName(), "微信号：" + readMeId(),
            avatarLetter = firstLetter(readMeName()),
            avatarColors = 0xFFFFD3A8.toInt() to 0xFFFF7A93.toInt()),
        LumenPanelPage.LumenRow(3, "服务", icon = "pay"),
        LumenPanelPage.LumenRow(3, "收藏", icon = "chat"),
        LumenPanelPage.LumenRow(3, "卡包", icon = "pay"),
        LumenPanelPage.LumenRow(3, "设置", icon = "me")
    )

    private fun readMeName(): String = "我"

    private fun readMeId(): String {
        try {
            return ConversationIndex.selfUsername()
        } catch (_: Throwable) {
        }
        return ""
    }

    private fun firstLetter(s: String): String = if (s.isEmpty()) "?" else s.substring(0, 1)

    private fun colorFor(name: String): Pair<Int, Int> {
        val pal = arrayOf(
            0xFF6E7BFF.toInt() to 0xFF4956E3.toInt(),
            0xFFFF9F45.toInt() to 0xFFF2652E.toInt(),
            0xFF28C76F.toInt() to 0xFF0E9E56.toInt(),
            0xFF3EA0FF.toInt() to 0xFF1F6BD8.toInt(),
            0xFFFF7AB6.toInt() to 0xFFD8458B.toInt(),
            0xFF9B6CFF.toInt() to 0xFF6E3FD6.toInt(),
            0xFF22C1C3.toInt() to 0xFF0E8E90.toInt()
        )
        val h = kotlin.math.abs(name.hashCode()) % pal.size
        return pal[h]
    }

    /** 设计稿时间格式：10:24 / 昨天 / 周二 / 12/24 */
    private fun timeText(t: Long): String {
        if (t <= 0) return ""
        val now = System.currentTimeMillis()
        val diff = now - t
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = t }
        val nowCal = java.util.Calendar.getInstance()
        return when {
            diff < 24 * 3600_000L && cal.get(java.util.Calendar.DAY_OF_YEAR) == nowCal.get(java.util.Calendar.DAY_OF_YEAR) ->
                String.format(java.util.Locale.ROOT, "%02d:%02d",
                    cal.get(java.util.Calendar.HOUR_OF_DAY), cal.get(java.util.Calendar.MINUTE))
            diff < 48 * 3600_000L -> "昨天"
            diff < 7 * 24 * 3600_000L -> {
                val week = arrayOf("周日","周一","周二","周三","周四","周五","周六")
                week[cal.get(java.util.Calendar.DAY_OF_WEEK) - 1]
            }
            else -> String.format(java.util.Locale.ROOT, "%d/%d",
                cal.get(java.util.Calendar.MONTH) + 1, cal.get(java.util.Calendar.DAY_OF_MONTH))
        }
    }

    /** Lumen 模式下隐藏 NewUI 的液态玻璃底栏（它挂在原生 tab bar 的父容器上） */
    private fun hideLiquidTabBar() {
        try {
            val dg = decor as? ViewGroup ?: return
            // LiquidGlassHostLayout 是 NewUI 底栏宿主；找到就 GONE
            fun scan(v: View) {
                if (v.javaClass.name.endsWith("LiquidGlassHostLayout")) {
                    if (v.visibility != View.GONE) v.visibility = View.GONE
                    return
                }
                if (v is ViewGroup) for (i in 0 until v.childCount) scan(v.getChildAt(i))
            }
            scan(dg)
        } catch (_: Throwable) {}
    }

    private fun findViewPager(vg: ViewGroup): ViewGroup? {
        if (vg.javaClass.name.contains("ViewPager") && vg.childCount >= 3) return vg
        for (i in 0 until vg.childCount) {
            val c = vg.getChildAt(i) as? ViewGroup ?: continue
            if (c.visibility != View.VISIBLE) continue
            val f = findViewPager(c)
            if (f != null) return f
        }
        return null
    }

    fun destroy() {
        try {
            root?.let { r -> (r.parent as? ViewGroup)?.removeView(r) }
            root = null
            panelHost = null
            for (t in 0..3) {
                pages[t] = null
            }
        } catch (_: Throwable) {
        }
        installed = false
    }
}
