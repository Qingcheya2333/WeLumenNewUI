package com.wechatglass.lumen

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView

/**
 * Lumen 自建面板页 —— 整个 tab 的内容由我们画，盖在微信原生页上：
 *   - 顶部 LumenPanelChrome（kicker / 标题 / 搜索框 / 加号）
 *   - 下面是我们的 ListView（聊天列表 / 通讯录 / 发现 / 我）
 * 原生页面仍然存在（被盖住）作为数据与点击来源。
 *
 * 对应 design-ref.html:
 *   .panel 26dp 圆角白底；.p-head；.search 33dp；.row 14dp 圆角；.av 42dp 12dp 圆角；
 *   .name 14sp 650；.tag 9.5sp；.time 11sp #86909C；.pv 12.5sp #4E5969；.bd 18dp 红角标
 */
public class LumenPanelPage(
    context: Context,
    private val tab: Int,                  // 0 聊天 / 1 通讯录 / 2 发现 / 3 我
    private val onPlusMenu: (Boolean) -> Unit,
    private val onRowClick: (LumenRow) -> Unit,
    private val onSearch: (String) -> Unit,
    private val onMenuAction: (String) -> Unit = {},
    private val onRowLongClick: (LumenRow, View) -> Boolean = { _, _ -> false }
) : FrameLayout(context) {

    private val d = resources.displayMetrics.density
    val chrome = LumenPanelChrome(context, onPlusMenu, onMenuAction)
    val list = ListView(context)
    private val adapter = RowAdapter()
    private val rows = ArrayList<LumenRow>()

    init {
        setBackgroundColor(LumenTheme.LAYER)  // .panel 白底

        // 垂直布局：chrome 在上、列表在下，无需手算 topMargin，永不被遮
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        root.addView(chrome, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        list.apply {
            setBackgroundColor(LumenTheme.LAYER)
            divider = null
            dividerHeight = 0
            setCacheColorHint(0)
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            // 列表内边距：左右 8dp、底部 14dp（对齐 .scroll），顶部 4dp
            setPadding((8f * d).toInt(), (4f * d).toInt(), (8f * d).toInt(), (14f * d).toInt())
        }
        root.addView(list, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        addView(root, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT))
        list.adapter = adapter
        android.util.Log.i("WeChatGlassLumen", "panel page created tab=$tab")
        list.setOnItemClickListener { _, _, position, _ ->
            if (position in rows.indices) onRowClick(rows[position])
        }
        // 长按会话行 → 转发微信原生会话菜单（删除/置顶/免打扰都走原生逻辑）
        list.setOnItemLongClickListener { _, _, position, _ ->
            if (position in rows.indices) onRowLongClick(rows[position], list)
            else false
        }
        // 搜索框输入 → 过滤
        chrome.searchView.edit.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) { onSearch(s?.toString().orEmpty()) }
        })
    }

    fun setChrome(kicker: String, title: String, searchHint: String?) {
        chrome.setTitle(kicker, title)
        if (searchHint == null) chrome.searchView.visibility = View.GONE
        else {
            chrome.searchView.visibility = View.VISIBLE
            chrome.searchView.edit.hint = searchHint
        }
    }

    fun rowCountInternal(): Int = rows.size

    fun submit(newRows: List<LumenRow>) {
        rows.clear()
        rows.addAll(newRows)
        adapter.notifyDataSetChanged()
        android.util.Log.i("WeChatGlassLumen", "panel submit tab=$tab rows=${rows.size}")
    }

    // ------------------------------------------------------------------
    // 行数据模型 —— 直接映射 design-ref 的 row 结构
    // ------------------------------------------------------------------
    data class LumenRow(
        val kind: Int,             // 0 会话 1 联系人 2 分组标签 3 发现/我 入口 4 我的资料卡
        val title: String,
        val subtitle: String = "",
        val time: String = "",
        val badge: Int = 0,        // 0 无 / -1 红点 / >0 数字
        val tag: String = "",
        val avatarLetter: String = "",
        val avatarColors: Pair<Int, Int> = 0xFF6E7BFF.toInt() to 0xFF4956E3.toInt(),
        val icon: String = "",
        val muted: Boolean = false,
        val username: String = ""
    )

    private inner class RowAdapter : BaseAdapter() {
        override fun getCount() = rows.size
        override fun getItem(position: Int) = rows[position]
        override fun getItemId(position: Int) = position.toLong()
        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val row = rows[position]
            val v = (convertView as? LumenRowView) ?: LumenRowView(context)
            v.bind(row, d)
            return v
        }
    }
}

/**
 * 单行绘制：按 design-ref.html 的 .row 结构 —— 42dp 头像 12dp 圆角 + 正文两行 + 时间 + 角标
 */
public class LumenRowView(context: Context) : View(context) {
    private var row: LumenPanelPage.LumenRow? = null
    private var d = 1f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tp = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bp = Paint(Paint.ANTI_ALIAS_FLAG)

    fun bind(r: LumenPanelPage.LumenRow, density: Float) {
        row = r; d = density
        requestLayout()
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val r = row
        val h = if (r?.kind == 2) (24f * d).toInt() else (60f * d).toInt()
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), h)
    }

    override fun onDraw(cv: Canvas) {
        val r = row ?: return
        val w = width.toFloat(); val h = height.toFloat()
        when (r.kind) {
            2 -> { // 分组标签 .glabel
                tp.textSize = 11f * d
                tp.color = LumenTheme.TXT_3
                tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                cv.drawText(r.title, 10f * d, h * 0.62f, tp)
            }
            4 -> { // 我的资料卡 .me-card
                p.color = LumenTheme.LAYER_2
                cv.drawRoundRect(RectF(4f * d, 2f * d, w - 4f * d, h - 2f * d),
                    16f * d, 16f * d, p)
                drawAvatar(cv, 12f * d, 14f * d, 44f * d, r.avatarLetter, r.avatarColors)
                tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                tp.textSize = 15f * d; tp.color = LumenTheme.TXT
                cv.drawText(r.title, 68f * d, 30f * d, tp)
                tp.typeface = Typeface.DEFAULT
                tp.textSize = 11f * d; tp.color = LumenTheme.TXT_3
                cv.drawText(r.subtitle, 68f * d, 48f * d, tp)
            }
            else -> {
                // 头像 42dp 圆角 12dp
                if (r.kind == 0 || r.kind == 1) {
                    val av = (if (r.kind == 1) 34f else 42f) * d
                    val avLeft = if (r.kind == 1) 16f * d else 8f * d
                    drawAvatar(cv, avLeft, (h - av) / 2f, av, r.avatarLetter, r.avatarColors)
                    if (r.badge != 0) drawBadge(cv, r.badge, avLeft + av - 5f * d, h / 2f - av / 2f - 5f * d)
                }
                if (r.kind == 3) {
                    // .ico 34dp 圆角 10dp
                    val s = 34f * d
                    val left = 8f * d
                    p.shader = android.graphics.LinearGradient(left, (h - s) / 2f, left + s, (h - s) / 2f + s,
                        intArrayOf(0xFF28C76F.toInt(), 0xFF0E9E56.toInt()), null,
                        android.graphics.Shader.TileMode.CLAMP)
                    cv.drawRoundRect(RectF(left, (h - s) / 2f, left + s, (h - s) / 2f + s),
                        10f * d, 10f * d, p)
                    p.shader = null
                    LumenIcons.draw(cv, r.icon, left + s / 2f, h / 2f, 18f * d, LumenTheme.WHITE, 1.8f * d)
                }
                val titleX = when (r.kind) {
                    0 -> 58f * d; 1 -> 58f * d; else -> 50f * d
                }
                // 名字 14sp 650
                tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                tp.textSize = 14f * d
                tp.color = LumenTheme.TXT
                cv.drawText(r.title, titleX, h * 0.42f, tp)

                // 时间（右对齐）11sp
                if (r.time.isNotEmpty()) {
                    tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    tp.textSize = 11f * d
                    tp.color = LumenTheme.TXT_3
                    tp.textAlign = Paint.Align.RIGHT
                    cv.drawText(r.time, w - 8f * d, h * 0.42f, tp)
                    tp.textAlign = Paint.Align.LEFT
                }

                // 预览 12.5sp #4E5969
                if (r.subtitle.isNotEmpty()) {
                    tp.typeface = Typeface.DEFAULT
                    tp.textSize = 12.5f * d
                    tp.color = if (r.muted) LumenTheme.TXT_3 else LumenTheme.TXT_2
                    cv.drawText(r.subtitle, titleX, h * 0.72f, tp)
                }
                // 未读数字角标（真角标画在头像右上）
            }
        }
    }

    private fun drawAvatar(cv: Canvas, left: Float, top: Float, size: Float,
                           letter: String, colors: Pair<Int, Int>) {
        val r = 12f * d
        p.shader = android.graphics.LinearGradient(left, top, left + size, top + size,
            intArrayOf(colors.first, colors.second), null, android.graphics.Shader.TileMode.CLAMP)
        cv.drawRoundRect(RectF(left, top, left + size, top + size), r, r, p)
        p.shader = null
        tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        tp.textSize = size * 0.36f
        tp.color = Color.WHITE
        val tw = tp.measureText(letter)
        cv.drawText(letter, left + size / 2f - tw / 2f,
            top + size / 2f - (tp.ascent() + tp.descent()) / 2f, tp)
    }

    private fun drawBadge(cv: Canvas, badge: Int, left: Float, top: Float) {
        if (badge < 0) {
            bp.color = LumenTheme.RED
            cv.drawCircle(left + 4f * d, top + 4f * d, 4.5f * d, bp)
            return
        }
        val text = if (badge > 99) "99+" else badge.toString()
        tp.textSize = 10.5f * d
        tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        val tw = tp.measureText(text)
        val bw = maxOf(18f * d, tw + 10f * d)
        val bh = 18f * d
        bp.color = LumenTheme.RED
        cv.drawRoundRect(RectF(left, top, left + bw, top + bh), 9f * d, 9f * d, bp)
        tp.color = Color.WHITE
        cv.drawText(text, left + bw / 2f - tw / 2f, top + bh / 2f - (tp.ascent() + tp.descent()) / 2f, tp)
    }
}
