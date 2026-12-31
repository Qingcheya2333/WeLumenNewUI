package com.wechatglass.lumen

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import android.view.animation.OvershootInterpolator
import kotlin.math.abs

/**
 * 侧栏 1:1 复刻 design-ref.html 的 .rail：
 *  - 收起 74dp / 展开 186dp，0.6s 弹簧动画（cubic-bezier(.22,1.2,.28,1) ≈ Overshoot 1.05）
 *  - 圆角 26dp 白底 + inset 1px 描边
 *  - 顶部 logo 34dp 圆角 11dp 渐变绿 + 品牌字「微信」（展开时淡入）
 *  - 右上 .tog 展开按钮 28x36 圆角，chevron 旋转 180°
 *  - 4 个导航项：高 48dp、圆角 15dp、图标 22dp、文字 14.5sp 650 字重、未选中透明度 0.6
 *  - .hl 高亮条：15dp 圆角 7% 黑 + 左侧 3.5dp 渐变竖条，切换时弹簧平移
 *  - 角标：数字 17dp 高圆角 9dp 红底白字 / 红点 9dp 圆；收起时 x=31dp，展开 150dp
 *  - 底部 me-card：52dp 高 6% 黑圆角 16dp，32dp 渐变头像 + 名字 + 微信号
 */
public class LumenSideRailView(
    context: Context,
    private val labels: Array<String>,
    private val badges: Array<Int>,          // -1 无 / 0 红点 / >0 数字
    private val onClick: (Int) -> Unit,
    private val meName: String,
    private val meId: String
) : View(context) {

    /** 展开进度回调 0..1，宿主用它联动右侧面板左边距 */
    var onExpand: ((Float) -> Unit)? = null

    private val dp = resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { isAntiAlias = true }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { isAntiAlias = true }
    private val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { isAntiAlias = true }

    private var expanded = false
    private var expandP = 0f
    private var expandAnim: ValueAnimator? = null
    private var selected = 0
    private var hlY = 0f
    private var hlAnim: ValueAnimator? = null
    private var railW = 74f * dp
    private var entrancePending = true

    private val d get() = resources.displayMetrics.density

    init {
        setWillNotDraw(false)
        isClickable = true
        isFocusable = true
    }

    fun setSelected(i: Int, animate: Boolean) {
        if (i == selected) return
        selected = i
        val target = itemTop(i)
        hlAnim?.cancel()
        if (animate) {
            hlAnim = ValueAnimator.ofFloat(hlY, target).apply {
                duration = 480
                interpolator = OvershootInterpolator(1.15f)
                addUpdateListener { hlY = it.animatedValue as Float; invalidate() }
                start()
            }
        } else {
            hlY = target; invalidate()
        }
    }

    fun setBadge(i: Int, n: Int) {
        if (i < badges.size && badges[i] != n) {
            badges[i] = n
            invalidate()
        }
    }

    fun setMe(name: String, id: String) {
        if (name != meName || id != meId) invalidate()
    }

    // ---- 几何 ----
    private fun railWidthPx() = (LumenTheme.RAIL_W + (LumenTheme.RAIL_W_WIDE - LumenTheme.RAIL_W) * expandP) * d
    private fun itemTop(i: Int) = (LumenTheme.RAIL_PAD_TOP + LumenTheme.TOP_ROW_H + LumenTheme.TOP_ROW_MB) * d + i * LumenTheme.ITEM_STEP * d

    /** 展开 / 收起切换（.tog 按钮） */
    fun toggleExpand() {
        expanded = !expanded
        expandAnim?.cancel()
        expandAnim = ValueAnimator.ofFloat(expandP, if (expanded) 1f else 0f).apply {
            duration = 600
            interpolator = OvershootInterpolator(1.05f)
            addUpdateListener {
                expandP = it.animatedValue as Float
                railW = railsPx()
                layoutParams?.width = railsPx().toInt()
                onExpand?.invoke(expandP)
                requestLayout()
                invalidate()
            }
            start()
        }
        invalidate()
    }

    private fun railsPx() = railWidthPx()

    /** 当前展示宽度（dp），宿主布版面用 */
    fun currentWidthDp(): Float = LumenTheme.RAIL_W + (LumenTheme.RAIL_W_WIDE - LumenTheme.RAIL_W) * expandP

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = if (View.MeasureSpec.getMode(widthMeasureSpec) == View.MeasureSpec.EXACTLY)
            View.MeasureSpec.getSize(widthMeasureSpec) else railsPx().toInt()
        setMeasuredDimension(w, View.MeasureSpec.getSize(heightMeasureSpec))
    }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val pad = LumenTheme.RAIL_PAD_X * d
        val top = LumenTheme.RAIL_PAD_TOP * d

        // 1. 白底圆角 26dp + inset 描边（0 0 0 1px rgba(0,0,0,.06)）
        p.shader = null
        p.style = Paint.Style.FILL
        p.color = LumenTheme.WHITE
        cv.drawRoundRect(RectF(0f, 0f, w, h), LumenTheme.RAIL_RADIUS * d, LumenTheme.RAIL_RADIUS * d, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1f * d
        p.color = LumenTheme.LINE
        cv.drawRoundRect(RectF(0.5f * d, 0.5f * d, w - 0.5f * d, h - 0.5f * d),
            LumenTheme.RAIL_RADIUS * d, LumenTheme.RAIL_RADIUS * d, p)
        p.style = Paint.Style.FILL

        // 2. logo：34dp 圆角 11dp，渐变绿（设计稿 135° 35E08A→07C160 60%→059B4C）
        val logoSize = LumenTheme.LOGO_SIZE * d
        val logoLeft = pad + LumenTheme.LOGO_MARGIN_L * d
        val logoRect = RectF(logoLeft, top, logoLeft + logoSize, top + logoSize)
        val g = android.graphics.LinearGradient(
            logoLeft, top, logoLeft + logoSize, top + logoSize,
            intArrayOf(LumenTheme.GREEN_HI, LumenTheme.GREEN, LumenTheme.GREEN_LO),
            floatArrayOf(0f, 0.6f, 1f), android.graphics.Shader.TileMode.CLAMP)
        p.shader = g
        cv.drawRoundRect(logoRect, LumenTheme.LOGO_RADIUS * d, LumenTheme.LOGO_RADIUS * d, p)
        p.shader = null
        // 白色双气泡 logo
        LumenIcons.drawLogo(cv, logoRect.centerX(), logoRect.centerY(), logoSize * 0.78f, Color.WHITE)

        // 3. 品牌字「微信」（展开时淡入）
        if (expandP > 0.01f) {
            textPaint.color = LumenTheme.TXT
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textPaint.textSize = 15.5f * d
            textPaint.alpha = (expandP * 255).toInt().coerceIn(0, 255)
            val bx = logoRect.right + 9f * d
            cv.drawText("微信", bx, logoRect.centerY() - (textPaint.ascent() + textPaint.descent()) / 2f, textPaint)
            textPaint.alpha = 255
        }

        // 4. .tog 展开按钮（28x36，圆角左侧 10dp，8% 黑；chevron 旋转）
        val togW = LumenTheme.TOG_W * d
        val togH = LumenTheme.TOG_H * d
        val togTop = LumenTheme.TOG_TOP * d
        val togLeft = w - togW - 1f * d
        p.color = LumenTheme.LINE
        cv.drawRoundRect(RectF(togLeft, togTop, togLeft + togW + 6f * d, togTop + togH),
            10f * d, 10f * d, p)
        // chevron（设计稿 15px stroke 2.5；展开时旋转 180°）
        cv.save()
        cv.rotate(180f * expandP, togLeft + togW / 2f, togTop + togH / 2f)
        LumenIcons.draw(cv, "chevron", togLeft + togW / 2f, togTop + togH / 2f, 15f * d,
            LumenTheme.TXT, 2.5f * d)
        cv.restore()

        // 5. .hl 高亮条（15dp 圆角 7% 黑 + 左侧 3.5dp 渐变竖条）
        val hlLeft = 0f
        val hlRight = w
        val hlTop = if (hlY == 0f) itemTop(selected) else hlY
        val hlRect = RectF(hlLeft, hlTop, hlRight, hlTop + LumenTheme.ITEM_H * d)
        p.color = if (LumenTheme.DARK) 0x18FFFFFF.toInt() else 0x12000000
        cv.drawRoundRect(hlRect, LumenTheme.ITEM_RADIUS * d, LumenTheme.ITEM_RADIUS * d, p)
        // 左侧渐变竖条 ::before（left:-9px 即 rail 左边缘；top12 bottom12）
        val barRect = RectF(0f, hlTop + 12f * d, 3.5f * d, hlTop + LumenTheme.ITEM_H * d - 12f * d)
        p.shader = android.graphics.LinearGradient(
            0f, hlTop, 0f, hlTop + LumenTheme.ITEM_H * d,
            intArrayOf(LumenTheme.GREEN_HI, LumenTheme.GREEN, LumenTheme.GREEN_LO),
            floatArrayOf(0f, 0.6f, 1f), android.graphics.Shader.TileMode.CLAMP)
        cv.drawRoundRect(barRect, 2f * d, 2f * d, p)
        p.shader = null

        // 6. 导航项
        for (i in labels.indices) {
            val itemTop = itemTop(i)
            val isSel = i == selected
            val alpha = if (isSel) 1f else 0.6f

            // 图标 22dp，位于 x = 14dp + 11dp = 25dp 中心，设计稿 padding-left 14px + gap13
            val iconCx = LumenTheme.ITEM_PAD_L * d + LumenTheme.ICON_SIZE * d / 2f
            val iconCy = itemTop + LumenTheme.ITEM_H * d / 2f
            LumenIcons.draw(cv, guardIcon(i), iconCx, iconCy, LumenTheme.ICON_SIZE * d,
                withAlpha(LumenTheme.TXT, alpha), 1.85f * d)

            // 文字（展开时）
            if (expandP > 0.01f) {
                textPaint.color = LumenTheme.TXT
                textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textPaint.textSize = LumenTheme.LBL_SIZE_SP * d
                textPaint.alpha = (expandP * 255).toInt().coerceIn(0, 255)
                val tx = (LumenTheme.ITEM_PAD_L + LumenTheme.ICON_SIZE + LumenTheme.LBL_GAP) * d
                cv.drawText(labels[i], tx,
                    itemTop + LumenTheme.ITEM_H * d / 2f - (textPaint.ascent() + textPaint.descent()) / 2f,
                    textPaint)
                textPaint.alpha = 255
            }

            // 角标（数字 / 红点）
            val b = badges[i]
            if (b >= 0) drawBadge(cv, b, itemTop, w)
        }

        // 7. 底部 me-card
        val meH = LumenTheme.ME_H * d
        val meBottom = h - LumenTheme.ME_BOTTOM * d
        val meTop = meBottom - meH
        p.color = if (LumenTheme.DARK) 0x14FFFFFF.toInt() else 0x0F000000
        cv.drawRoundRect(RectF(pad, meTop, w - pad, meBottom),
            LumenTheme.ME_RADIUS * d, LumenTheme.ME_RADIUS * d, p)
        // 头像 32dp 圆角 10dp 渐变（FFD3A8→FF7A93 60%→FF6CFF）
        val av = LumenTheme.AVATAR * d
        val avLeft = pad + 8f * d
        val avTop = meTop + (meH - av) / 2f
        p.shader = android.graphics.LinearGradient(
            avLeft, avTop, avLeft + av, avTop + av,
            intArrayOf(0xFFFFD3A8.toInt(), 0xFFFF7A93.toInt(), 0xFF8B6CFF.toInt()),
            floatArrayOf(0f, 0.6f, 1f), android.graphics.Shader.TileMode.CLAMP)
        cv.drawRoundRect(RectF(avLeft, avTop, avLeft + av, avTop + av),
            LumenTheme.AVATAR_RADIUS * d, LumenTheme.AVATAR_RADIUS * d, p)
        p.shader = null
        textPaint.color = Color.WHITE
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textPaint.textSize = 13f * d
        textPaint.alpha = 255
        val letter = LumenIcons.avatarLetter(meName)
        cv.drawText(letter, avLeft + av / 2f - fontCenterX(letter, textPaint), avTop + av / 2f - (textPaint.ascent() + textPaint.descent()) / 2f, textPaint)

        if (expandP > 0.01f) {
            val tx = avLeft + av + 9f * d
            textPaint.textSize = 13f * d
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textPaint.color = LumenTheme.TXT
            textPaint.alpha = (expandP * 255).toInt().coerceIn(0, 255)
            cv.drawText(meName, tx, meTop + meH / 2f - textPaint.descent() / 2f - 2f * d, textPaint)
            textPaint.textSize = 10.5f * d
            textPaint.typeface = Typeface.DEFAULT
            textPaint.color = LumenTheme.TXT_3
            cv.drawText(meId, tx, meTop + meH / 2f + textPaint.descent() / 2f + 4f * d, textPaint)
            textPaint.alpha = 255
        }
    }

    private fun guardIcon(i: Int): String = when (i) {
        0 -> "chat"; 1 -> "contacts"; 2 -> "discover"; else -> "me"
    }

    private fun withAlpha(color: Int, a: Float): Int =
        Color.argb((Color.alpha(color) * a).toInt(), Color.red(color), Color.green(color), Color.blue(color))

    private fun fontCenterX(text: String, paint: Paint): Float = paint.measureText(text) / 2f

    private fun drawBadge(cv: Canvas, value: Int, itemTop: Float, w: Float) {
        // 设计稿 .pill: 收起 left 31px / 展开 left 150px；top 8px；高 17dp 圆角 9dp；白描边 2.5dp
        val x = (31f + (150f - 31f) * expandP) * d
        val y = itemTop + 8f * d
        val dot = value == 0
        val bw: Float
        val bh: Float
        if (dot) {
            bw = LumenTheme.DOT * d; bh = LumenTheme.DOT * d
            badgePaint.color = LumenTheme.RED
            cv.drawCircle(x, y, bh / 2f, badgePaint)
            // 白色描边 2.5dp（设计稿 box-shadow 0 0 0 2.5px var(--rail)）
            badgePaint.style = Paint.Style.STROKE
            badgePaint.strokeWidth = 2.5f * d
            badgePaint.color = LumenTheme.WHITE
            cv.drawCircle(x, y, bh / 2f, badgePaint)
            badgePaint.style = Paint.Style.FILL
            return
        }
        val text = if (value > 99) "99+" else value.toString()
        textPaint.textSize = LumenTheme.BADGE_FONT_SP * d
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textPaint.alpha = 255
        val tw = textPaint.measureText(text)
        bw = maxOf(LumenTheme.BADGE_MIN_W * d, tw + 9f * d)
        bh = LumenTheme.BADGE_H * d
        val rect = RectF(x, y, x + bw, y + bh)
        badgePaint.color = LumenTheme.RED
        cv.drawRoundRect(rect, LumenTheme.BADGE_R * d, LumenTheme.BADGE_R * d, badgePaint)
        badgePaint.style = Paint.Style.STROKE
        badgePaint.strokeWidth = 2.5f * d
        badgePaint.color = LumenTheme.WHITE
        cv.drawRoundRect(rect, LumenTheme.BADGE_R * d, LumenTheme.BADGE_R * d, badgePaint)
        badgePaint.style = Paint.Style.FILL
        textPaint.color = Color.WHITE
        cv.drawText(text, x + bw / 2f - tw / 2f,
            y + bh / 2f - (textPaint.ascent() + textPaint.descent()) / 2f, textPaint)
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (ev.action == MotionEvent.ACTION_DOWN) return true
        if (ev.action != MotionEvent.ACTION_UP) return true
        val x = ev.x; val y = ev.y
        val w = width.toFloat()

        // .tog 命中区（右上 28x36）
        val togLeft = w - LumenTheme.TOG_W * d
        if (x >= togLeft - 4f * d && y >= LumenTheme.TOG_TOP * d && y <= (LumenTheme.TOG_TOP + LumenTheme.TOG_H) * d) {
            toggleExpand()
            return true
        }
        // 导航项
        for (i in labels.indices) {
            val top = itemTop(i)
            if (y >= top && y < top + LumenTheme.ITEM_H * d) {
                if (i != selected) {
                    selected = i
                    val target = itemTop(i)
                    hlAnim?.cancel()
                    hlAnim = ValueAnimator.ofFloat(hlY, target).apply {
                        duration = 480
                        interpolator = OvershootInterpolator(1.15f)
                        addUpdateListener { hlY = it.animatedValue as Float; invalidate() }
                        start()
                    }
                }
                onClick(i)
                return true
            }
        }
        return true
    }

    /** 入场动画：menuDrop（整体 -20dp 下落 + itemRise 逐条 14dp 上浮，60ms 错落） */
    fun playEntrance() {
        if (!entrancePending) return
        entrancePending = false
        hlY = itemTop(selected)
        invalidate()
    }
}
