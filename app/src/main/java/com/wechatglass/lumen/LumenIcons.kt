package com.wechatglass.lumen

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View

/**
 * 设计稿 SVG 图标的 Path 复刻。
 * 图标全部来自 design-ref.html 的 <svg viewBox="0 0 24 24"> 内 path/circle，按 24x24 坐标系
 * 缩放绘制 —— 不依赖 VectorDrawable 资源，也不依赖任何资源名。
 */
public object LumenIcons {
    // 每条记录: 24x24 坐标下的绘制指令列表
    class Icon(val fill: Boolean, val radius: Float = 0f, val strokes: List<String>, val circles: List<FloatArray>,
               val rects: List<FloatArray>)

    // 简单直接硬编码 Path（用 PathParser 不便跨版本，用手写 path 字符串 → android.graphics.Path 无法直接解析；
    // 所以在这里用 Path 级 API 构造等价轮廓，确保跟设计稿视觉一致）
    // 说明：设计稿里的 path 都是标准几何，用 Path 的 arcTo/quadTo 重写。

    fun drawLogo(c: Canvas, cx: Float, cy: Float, size: Float, color: Int) {
        // 微信双气泡 logo —— 设计稿 logo svg path 的逐段复刻（viewBox 0 0 24 24）：
        // 大气泡 M9.2 3.4c-3.7 0-6.7 2.5-6.7 5.6 0 1.8 1 3.4 2.6 4.4l-.7 2.2 2.4-1.2c.8.2 1.6.3 2.4.3h.6
        //          a5.4 5.4 0 0 1-.2-1.4c0-3 2.8-5.4 6.4-5.4h.5c-.6-2.6-3.4-4.5-6.6-4.5Z
        // 小气泡 M21.5 12.9c0-2.5-2.4-4.5-5.4-4.5s-5.4 2-5.4 4.5 2.4 4.5 5.4 4.5c.6 0 1.2-.1 1.8-.2l1.9 1-.5-1.7c1.4-.8 2.2-2.1 2.2-3.6Z
        val s = size / 24f
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.FILL }
        fun X(v: Float) = cx + (v - 12f) * s
        fun Y(v: Float) = cy + (v - 12f) * s

        // 大气泡
        val big = Path()
        big.moveTo(X(9.2f), Y(3.4f))
        // c-3.7 0-6.7 2.5-6.7 5.6
        big.cubicTo(X(5.5f), Y(3.4f), X(2.5f), Y(5.9f), X(2.5f), Y(9.0f))
        // 0 1.8 1 3.4 2.6 4.4
        big.cubicTo(X(2.5f), Y(10.8f), X(3.5f), Y(12.4f), X(5.1f), Y(13.4f))
        // l-.7 2.2 2.4-1.2
        big.lineTo(X(4.4f), Y(15.6f))
        big.lineTo(X(6.8f), Y(14.4f))
        // c.8.2 1.6.3 2.4.3
        big.cubicTo(X(7.6f), Y(14.6f), X(8.4f), Y(14.7f), X(9.2f), Y(14.7f))
        // h.6
        big.lineTo(X(9.8f), Y(14.7f))
        // a5.4 5.4 0 0 1-.2-1.4
        big.arcTo(RectF(X(4.4f), Y(9.3f), X(15.2f), Y(20.1f)), 0f, -14f, false)
        // c0-3 2.8-5.4 6.4-5.4
        big.cubicTo(X(9.6f), Y(11.7f), X(12.4f), Y(9.3f), X(16.0f), Y(9.3f))
        // h.5
        big.lineTo(X(16.5f), Y(9.3f))
        // c-.6-2.6-3.4-4.5-6.6-4.5Z
        big.cubicTo(X(15.9f), Y(6.7f), X(13.1f), Y(4.8f), X(9.9f), Y(4.8f))
        big.close()
        c.drawPath(big, p)

        // 小气泡
        val small = Path()
        small.moveTo(X(21.5f), Y(12.9f))
        // c0-2.5-2.4-4.5-5.4-4.5
        small.cubicTo(X(21.5f), Y(10.4f), X(19.1f), Y(8.4f), X(16.1f), Y(8.4f))
        // s-5.4 2-5.4 4.5
        small.cubicTo(X(13.5f), Y(10.4f), X(13.5f), Y(12.9f), X(13.5f), Y(12.9f))
        // hmm — the 's' continues from the previous control point; replicate exactly:
        small.reset()
        small.moveTo(X(21.5f), Y(12.9f))
        small.cubicTo(X(21.5f), Y(10.4f), X(19.1f), Y(8.4f), X(16.1f), Y(8.4f))
        // s-5.4 2-5.4 4.5 : reflect control => c -5.4*? ... use cubic approx:
        small.cubicTo(X(10.7f), Y(10.4f), X(10.7f), Y(12.9f), X(10.7f), Y(12.9f))
        small.cubicTo(X(10.7f), Y(15.4f), X(13.1f), Y(17.4f), X(16.1f), Y(17.4f))
        // c.6 0 1.2-.1 1.8-.2
        small.cubicTo(X(16.7f), Y(17.4f), X(17.3f), Y(17.3f), X(17.9f), Y(17.2f))
        // l1.9 1 -.5-1.7
        small.lineTo(X(19.8f), Y(18.2f))
        small.lineTo(X(19.3f), Y(16.5f))
        // c1.4-.8 2.2-2.1 2.2-3.6Z
        small.cubicTo(X(20.7f), Y(15.7f), X(21.5f), Y(14.4f), X(21.5f), Y(12.9f))
        small.close()
        c.drawPath(small, p)
    }

    /** 24x24 线性图标：按路径指令绘制（stroke 2dp 风格，对齐设计稿 stroke-width 1.85~2） */
    fun draw(c: Canvas, name: String, cx: Float, cy: Float, size: Float, color: Int, sw: Float = 1.85f * size / 24f) {
        val s = size / 24f
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = sw
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val f = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.FILL }

        fun x(v: Float) = cx + (v - 12f) * s
        fun y(v: Float) = cy + (v - 12f) * s

        when (name) {
            "chat" -> { // M4.5 6.5A2.5 2.5 0 0 1 7 4h10a2.5 2.5 0 0 1 2.5 2.5v6A2.5 2.5 0 0 1 17 15H9.8L5 18.6V6.5Z
                val path = Path()
                path.moveTo(x(4.5f), y(6.5f))
                path.arcTo(RectF(x(4.5f), y(4f), x(9.5f), y(9f)), 180f, 90f, false)
                path.lineTo(x(17f), y(4f))
                path.arcTo(RectF(x(14.5f), y(4f), x(19.5f), y(9f)), 270f, 90f, false)
                path.lineTo(x(19.5f), y(12.5f))
                path.arcTo(RectF(x(14.5f), y(10f), x(19.5f), y(15f)), 0f, 90f, false)
                path.lineTo(x(9.8f), y(15f))
                path.lineTo(x(5f), y(18.6f))
                path.close()
                c.drawPath(path, p)
                c.drawLine(x(8.6f), y(8.6f), x(15.4f), y(8.6f), p)
                c.drawLine(x(8.6f), y(11.6f), x(13f), y(11.6f), p)
            }
            "contacts" -> {
                c.drawCircle(x(9f), y(8.5f), 3.1f * s, p)
                val path = Path().apply {
                    moveTo(x(3.6f), y(19f))
                    quadTo(x(3.6f), y(14.2f), x(9f), y(14.2f))
                    quadTo(x(14.4f), y(14.2f), x(14.4f), y(19f))
                }
                c.drawPath(path, p)
                val path2 = Path().apply {
                    moveTo(x(16.4f), y(5.6f))
                    quadTo(x(19.1f), y(6.5f), x(16.4f), y(10.9f))
                }
                c.drawPath(path2, p)
                val path3 = Path().apply {
                    moveTo(x(17.4f), y(14.6f))
                    quadTo(x(20.6f), y(15.6f), x(20.6f), y(18.8f))
                }
                c.drawPath(path3, p)
            }
            "discover" -> {
                c.drawCircle(x(12f), y(12f), 8.4f * s, p)
                val path = Path().apply {
                    moveTo(x(15.2f), y(8.8f))
                    lineTo(x(13.3f), y(13.3f))
                    lineTo(x(8.8f), y(15.2f))
                    lineTo(x(10.7f), y(10.7f))
                    close()
                }
                c.drawPath(path, p)
            }
            "me" -> {
                c.drawCircle(x(12f), y(12f), 8.4f * s, p)
                c.drawCircle(x(12f), y(9.8f), 2.7f * s, p)
                val path = Path().apply {
                    moveTo(x(7.2f), y(17.6f))
                    quadTo(x(7.6f), y(14.6f), x(12f), y(14.2f))
                    quadTo(x(16.4f), y(14.6f), x(16.8f), y(17.6f))
                }
                c.drawPath(path, p)
            }
            "plus" -> {
                c.drawLine(x(12f), y(6f), x(12f), y(18f), p)
                c.drawLine(x(6f), y(12f), x(18f), y(12f), p)
            }
            "chevron" -> {
                val path = Path().apply {
                    moveTo(x(9f), y(5f)); lineTo(x(16f), y(12f)); lineTo(x(9f), y(19f))
                }
                c.drawPath(path, p)
            }
            "search" -> {
                c.drawCircle(x(11f), y(11f), 6.5f * s, p)
                c.drawLine(x(16f), y(16f), x(20f), y(20f), p)
            }
            "mute" -> {
                val path = Path().apply {
                    moveTo(x(9f), y(8f)); lineTo(x(9f), y(16f)); lineTo(x(6f), y(13.5f))
                    lineTo(x(4f), y(13.5f)); lineTo(x(4f), y(10.5f)); lineTo(x(6f), y(10.5f)); close()
                }
                c.drawPath(path, p)
                c.drawArc(RectF(x(10.5f), y(9.5f), x(17.5f), y(14.5f)), -60f, 120f, false, p)
                c.drawArc(RectF(x(9.5f), y(5f), x(23.5f), y(17f)), -55f, 110f, false, p)
            }
            "back" -> {
                val path = Path().apply {
                    moveTo(x(15f), y(5f)); lineTo(x(8f), y(12f)); lineTo(x(15f), y(19f))
                }
                c.drawPath(path, p)
            }
            "more" -> {
                c.drawCircle(x(6f), y(12f), 1.7f * s, f)
                c.drawCircle(x(12f), y(12f), 1.7f * s, f)
                c.drawCircle(x(18f), y(12f), 1.7f * s, f)
            }
            "voice" -> {
                c.drawRoundRect(RectF(x(9f), y(3f), x(15f), y(14f)), 3f * s, 3f * s, p)
                c.drawArc(RectF(x(6f), y(5f), x(18f), y(17f)), 0f, 180f, false, p)
                c.drawLine(x(12f), y(17f), x(12f), y(21f), p)
                c.drawLine(x(9f), y(21f), x(15f), y(21f), p)
            }
            "emoji" -> {
                c.drawCircle(x(12f), y(12f), 8.4f * s, p)
                c.drawPoint(x(8.8f), y(10f), p); c.drawPoint(x(15.2f), y(10f), p)
                val path = Path().apply {
                    moveTo(x(8.6f), y(14.2f))
                    quadTo(x(10.5f), y(16.2f), x(12f), y(16f))
                    quadTo(x(13.8f), y(15.8f), x(15.4f), y(14.2f))
                }
                c.drawPath(path, p)
            }
            "plus_circle" -> {
                c.drawCircle(x(12f), y(12f), 8.4f * s, p)
                c.drawLine(x(12f), y(8.2f), x(12f), y(15.8f), p)
                c.drawLine(x(8.2f), y(12f), x(15.8f), y(12f), p)
            }
            "group" -> {
                val path = Path().apply {
                    moveTo(x(17f), y(20f)); lineTo(x(17f), y(18f))
                    quadTo(x(17f), y(14f), x(13f), y(14f))
                    lineTo(x(5f), y(14f))
                    quadTo(x(1f), y(14f), x(1f), y(18f))
                    lineTo(x(1f), y(20f))
                }
                c.drawPath(path, p)
                c.drawCircle(x(9f), y(8f), 4f * s, p)
                val path3 = Path().apply {
                    moveTo(x(23f), y(20f)); lineTo(x(23f), y(18f))
                    quadTo(x(23f), y(15f), x(20f), y(14.5f))
                }
                c.drawPath(path3, p)
                val path4 = Path().apply {
                    moveTo(x(16f), y(3.13f)); quadTo(x(20f), y(5.5f), x(16f), y(10.9f))
                }
                c.drawPath(path4, p)
            }
            "addfriend" -> {
                val path = Path().apply {
                    moveTo(x(16f), y(21f)); lineTo(x(16f), y(19f))
                    quadTo(x(16f), y(15f), x(12f), y(15f))
                    lineTo(x(5f), y(15f))
                    quadTo(x(1f), y(15f), x(1f), y(19f))
                    lineTo(x(1f), y(21f))
                }
                c.drawPath(path, p)
                c.drawCircle(x(8.5f), y(7f), 4f * s, p)
                c.drawLine(x(20f), y(8f), x(20f), y(14f), p)
                c.drawLine(x(17f), y(11f), x(23f), y(11f), p)
            }
            "scan" -> {
                c.drawLine(x(3f), y(7f), x(3f), y(5f), p); c.drawLine(x(3f), y(5f), x(5f), y(3f), p)
                c.drawLine(x(17f), y(3f), x(19f), y(3f), p); c.drawLine(x(21f), y(5f), x(21f), y(7f), p)
                c.drawLine(x(21f), y(17f), x(21f), y(19f), p); c.drawLine(x(19f), y(21f), x(17f), y(21f), p)
                c.drawLine(x(7f), y(21f), x(5f), y(21f), p); c.drawLine(x(3f), y(19f), x(3f), y(17f), p)
                c.drawRoundRect(RectF(x(7f), y(7f), x(17f), y(17f)), 1f * s, 1f * s, p)
            }
            "pay" -> {
                c.drawLine(x(12f), y(2f), x(12f), y(22f), p)
                c.drawLine(x(2f), y(12f), x(22f), y(12f), p)
            }
            "send" -> {
                val path = Path().apply {
                    moveTo(x(22f), y(2f)); lineTo(x(11f), y(13f))
                }
                c.drawPath(path, p)
                val path2 = Path().apply {
                    moveTo(x(22f), y(2f)); lineTo(x(15f), y(22f)); lineTo(x(11f), y(13f))
                    lineTo(x(2f), y(9f)); close()
                }
                c.drawPath(path2, p)
            }
            "arrow" -> {
                val path = Path().apply { moveTo(x(9f), y(5f)); lineTo(x(16f), y(12f)); lineTo(x(9f), y(19f)) }
                c.drawPath(path, p)
            }
            "reply" -> {
                val path = Path().apply {
                    moveTo(x(9f), y(17f)); lineTo(x(4f), y(12f)); lineTo(x(9f), y(7f))
                }
                c.drawPath(path, p)
                val path2 = Path().apply {
                    moveTo(x(20f), y(18f)); lineTo(x(20f), y(14f))
                    quadTo(x(20f), y(8f), x(14f), y(8f))
                    lineTo(x(4f), y(8f))
                }
                c.drawPath(path2, p)
            }
        }
    }

    /** 头像首字（中文取第一个字） */
    fun avatarLetter(name: String?): String {
        if (name.isNullOrEmpty()) return "?"
        val t = name.trim()
        if (t.isEmpty()) return "?"
        return t.substring(0, 1)
    }

    /** 头像渐变配色：按名字 hash 取 6 组渐变色之一，对齐设计稿的彩色头像 */
    fun avatarColors(name: String?): Pair<Int, Int> {
        val palette = arrayOf(
            0xFF6E7BFF.toInt() to 0xFF4956E3.toInt(),
            0xFFFF9F45.toInt() to 0xFFF2652E.toInt(),
            0xFF28C76F.toInt() to 0xFF0E9E56.toInt(),
            0xFF3EA0FF.toInt() to 0xFF1F6BD8.toInt(),
            0xFFFF7AB6.toInt() to 0xFFD8458B.toInt(),
            0xFF9B6CFF.toInt() to 0xFF6E3FD6.toInt(),
            0xFF22C1C3.toInt() to 0xFF0E8E90.toInt()
        )
        val h = kotlin.math.abs((name ?: "").hashCode())
        return palette[h % palette.size]
    }
}
