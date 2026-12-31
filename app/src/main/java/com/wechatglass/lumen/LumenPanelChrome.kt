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
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Lumen 面板头部（对应 design-ref.html 的 .p-head）：
 *   kicker 「WECHAT · 消息」11.5sp 700 #86909C
 *   h2    「聊天」21sp 800 #1D2129 letter-spacing -0.04em
 *   搜索框 .search 高 33dp 圆角 10dp 底 #F2F3F5 内嵌 1px 5% 黑描边
 *   右上 34dp 圆形加号按钮 #E5E6EB → 点击展开 .radial-menu（4 项：发起群聊/添加朋友/扫一扫/收付款）
 *
 * 这是纯自绘的 chrome，盖在微信原生页上方。
 */
public class LumenPanelChrome(
    context: Context,
    private val onPlusMenu: (Boolean) -> Unit,
    private val onMenuAction: (String) -> Unit = {}
) : FrameLayout(context) {

    private val d = resources.displayMetrics.density
    val kickerView = TextView(context).apply {
        text = "WECHAT · 消息"
        textSize = 11.5f
        setTextColor(LumenTheme.TXT_3)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        letterSpacing = 0.02f
        setLineSpacing(0f, 1f)
    }
    val titleView = TextView(context).apply {
        text = "聊天"
        textSize = 21f
        setTextColor(LumenTheme.TXT)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        letterSpacing = -0.04f
    }
    val searchView = LumenSearchBox(context)
    private val plusBtn = LumenPlusButton(context) { onPlusMenu(it) }
    private val menu = LumenPlusMenu(context) { action ->
        onPlusMenu(false)   // 先收起菜单
        onMenuAction(action) // 再执行动作（发起群聊/添加朋友/扫一扫/收付款）
    }

    init {
        setBackgroundColor(LumenTheme.BG)
        setPadding(0, 0, 0, 0)

        val left = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT).also { lp ->
                lp.gravity = Gravity.START or Gravity.TOP
                lp.leftMargin = (15f * d).toInt()
                lp.rightMargin = (15f * d + (34f * d).toInt() + (8f * d).toInt()).toInt()
                lp.topMargin = (16f * d).toInt()
            }
        }
        left.addView(kickerView)
        left.addView(titleView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).also {
            it.topMargin = (5f * d).toInt()
            it.bottomMargin = (12f * d).toInt()
        })
        left.addView(searchView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, (33f * d).toInt()).also {
            it.topMargin = (12f * d).toInt()
        })

        addView(left)
        addView(plusBtn, LayoutParams((34f * d).toInt(), (34f * d).toInt()).also {
            it.gravity = Gravity.END or Gravity.TOP
            it.rightMargin = (15f * d).toInt()
            it.topMargin = (20f * d).toInt()
        })
        addView(menu, LayoutParams((180f * d).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT).also {
            it.gravity = Gravity.END or Gravity.TOP
            it.rightMargin = (15f * d).toInt()
            it.topMargin = (64f * d).toInt()
        })
    }

    fun setTitle(kicker: String, title: String) {
        kickerView.text = kicker
        titleView.text = title
    }

    /** 加号菜单展开/收起（由 LumenThemeFeature 的 onPlusMenu 回调驱动） */
    fun showPlusMenu(show: Boolean) {
        menu.visibility = if (show) VISIBLE else GONE
        plusBtn.setOpen(show)
        if (show) {
            menu.bringToFront()
            menu.translationZ = 24f * d
            addOverlayCloser()
        } else {
            removeOverlayCloser()
        }
    }

    private var overlayCloser: View? = null
    private fun addOverlayCloser() {
        if (overlayCloser != null) return
        val v = View(context)
        v.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        v.setOnClickListener {
            showPlusMenu(false)
        }
        v.layoutParams = LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        addView(v, 0)
        v.translationZ = 20f * d
        v.bringToFront()
        overlayCloser = v
    }
    private fun removeOverlayCloser() {
        overlayCloser?.let { (it.parent as? ViewGroup)?.removeView(it) }
        overlayCloser = null
    }
}

/** .search —— 33dp 高、圆角 10dp、底 #F2F3F5、内嵌 1px 5% 黑描边、放大镜 14dp */
public class LumenSearchBox(context: Context) : FrameLayout(context) {
    private val d = resources.displayMetrics.density
    val edit = android.widget.EditText(context).apply {
        textSize = 12.5f
        setTextColor(LumenTheme.TXT)
        setHintTextColor(LumenTheme.TXT_3)
        hint = "搜索聊天记录"
        background = null
        setPadding(0, 0, 0, 0)
        isSingleLine = true
    }

    init {
        setWillNotDraw(false)
        addView(edit, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT).also {
            it.leftMargin = (31f * d).toInt()
            it.rightMargin = (10f * d).toInt()
        })
    }

    override fun onDraw(cv: Canvas) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val r = (10f * d)
        p.color = LumenTheme.LAYER_2
        cv.drawRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), r, r, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1f * d
        p.color = 0x0D000000
        cv.drawRoundRect(RectF(0.5f * d, 0.5f * d, width - 0.5f * d, height - 0.5f * d), r, r, p)
        p.style = Paint.Style.FILL
        LumenIcons.draw(cv, "search", 17f * d, height / 2f, 14f * d, LumenTheme.TXT_3, 2f * d)
    }
}

/** .plus-main-btn —— 34dp 圆形 #E5E6EB，点击展开 .radial-menu；展开时 + 旋转 45° */
public class LumenPlusButton(context: Context, private val onClick: (Boolean) -> Unit) : View(context) {
    private val d = resources.displayMetrics.density
    private var open = false
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    init {
        setWillNotDraw(false)
        isClickable = true
    }

    fun setOpen(v: Boolean) { open = v; invalidate() }

    override fun onDraw(cv: Canvas) {
        p.color = if (LumenTheme.DARK) 0xFF2A2A2C.toInt() else 0xFFE5E6EB.toInt()
        cv.drawCircle(width / 2f, height / 2f, width / 2f, p)
        cv.save()
        cv.rotate(if (open) 45f else 0f, width / 2f, height / 2f)
        LumenIcons.draw(cv, "plus", width / 2f, height / 2f, 18f * d, LumenTheme.TXT, 2f * d)
        cv.restore()
    }

    override fun onTouchEvent(ev: android.view.MotionEvent): Boolean {
        if (ev.action == android.view.MotionEvent.ACTION_UP) {
            open = !open
            invalidate()
            onClick(open)
        }
        return true
    }

    override fun performClick(): Boolean {
        // 触发无障碍点击路径，保持与触摸一致
        open = !open
        invalidate()
        onClick(open)
        return true
    }
}

/** .radial-menu —— 180dp 宽 16dp 圆角 白底 + 4 项 + 分割线 */
public class LumenPlusMenu(context: Context, private val onPick: (String) -> Unit) : LinearLayout(context) {
    private val d = resources.displayMetrics.density
    private val items = arrayOf(
        "group" to "发起群聊", "addfriend" to "添加朋友",
        "scan" to "扫一扫", "pay" to "收付款"
    )
    private val icons = arrayOf("group", "addfriend", "scan", "pay")

    init {
        orientation = VERTICAL
        setBackgroundColor(Color.WHITE)
        setPadding(0, (4f * d).toInt(), 0, (4f * d).toInt())
        visibility = GONE
        for (i in items.indices) {
            addView(LumenMenuRow(context, items[i].second, icons[i]) { onPick(items[i].first) },
                LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (48f * d).toInt()))
            if (i < items.size - 1) {
                addView(View(context).apply { setBackgroundColor(LumenTheme.LINE) },
                    LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1).also {
                        it.leftMargin = (12f * d).toInt(); it.rightMargin = (12f * d).toInt()
                    })
            }
        }
    }
}

public class LumenMenuRow(context: Context, label: String, icon: String,
                            private val onClick: () -> Unit) : LinearLayout(context) {
    private val d = resources.displayMetrics.density
    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding((16f * d).toInt(), 0, (16f * d).toInt(), 0)
        isClickable = true
        addView(LumenIconView(context, icon, 20f * d, LumenTheme.TXT),
            LayoutParams((20f * d).toInt(), (20f * d).toInt()).also {
                it.rightMargin = (12f * d).toInt()
            })
        addView(TextView(context).apply {
            text = label
            textSize = 14f
            setTextColor(LumenTheme.TXT)
        }, LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
    }
    override fun onTouchEvent(ev: android.view.MotionEvent): Boolean {
        if (ev.action == android.view.MotionEvent.ACTION_UP) onClick()
        return true
    }
}

public class LumenIconView(context: Context, private val icon: String,
                             private val sizePx: Float, private val color: Int) : View(context) {
    override fun onDraw(cv: Canvas) {
        LumenIcons.draw(cv, icon, width / 2f, height / 2f, sizePx, color)
    }
    init { setWillNotDraw(false) }
}
