package com.wechatglass.lumen

import android.graphics.Color

/** Lumen 设计 token —— 全部取自 design-ref.html 的 CSS 变量 */
public object LumenTheme {
    // 调色板 —— 浅色为设计稿原值，深色为同结构反转（跟随系统 night mode）
    var BG = 0xFFF7F8FA.toInt()
        private set
    var LAYER = 0xFFFFFFFF.toInt()
        private set
    var LAYER_2 = 0xFFF2F3F5.toInt()
        private set
    var LINE = 0x14000000
        private set
    var TXT = 0xFF1D2129.toInt()
        private set
    var TXT_2 = 0xFF4E5969.toInt()
        private set
    var TXT_3 = 0xFF86909C.toInt()
        private set
    var WHITE = 0xFFFFFFFF.toInt()
        private set

    val GREEN = 0xFF07C160.toInt()
    val GREEN_HI = 0xFF35E08A.toInt()
    val GREEN_LO = 0xFF059B4C.toInt()
    val RED = 0xFFFA5151.toInt()
    var BUBBLE_ME = 0xFF95EC69.toInt()
        private set
    var BUBBLE_OTHER = 0xFFFFFFFF.toInt()
        private set

    /** 深色模式 token */
    var DARK = false
        private set

    /** 按系统 night mode 切换调色板；返回 true 表示发生了切换 */
    fun applyNight(night: Boolean): Boolean {
        if (DARK == night) return false
        DARK = night
        if (night) {
            BG = 0xFF111111.toInt()
            LAYER = 0xFF1C1C1E.toInt()
            LAYER_2 = 0xFF2A2A2C.toInt()
            LINE = 0x1FFFFFFF
            TXT = 0xFFE8E8EA.toInt()
            TXT_2 = 0xFFB8B8BC.toInt()
            TXT_3 = 0xFF8A8A8E.toInt()
            WHITE = 0xFF1C1C1E.toInt()   // “白底面板”在深色下变成深灰面板
            BUBBLE_ME = 0xFF2A5A38.toInt()   // 深绿气泡（微信深色规范）
            BUBBLE_OTHER = 0xFF2A2A2C.toInt()
        } else {
            BG = 0xFFF7F8FA.toInt()
            LAYER = 0xFFFFFFFF.toInt()
            LAYER_2 = 0xFFF2F3F5.toInt()
            LINE = 0x14000000
            TXT = 0xFF1D2129.toInt()
            TXT_2 = 0xFF4E5969.toInt()
            TXT_3 = 0xFF86909C.toInt()
            WHITE = 0xFFFFFFFF.toInt()
            BUBBLE_ME = 0xFF95EC69.toInt()
            BUBBLE_OTHER = 0xFFFFFFFF.toInt()
        }
        return true
    }

    // 尺寸 dp
    const val RAIL_W = 74
    const val RAIL_W_WIDE = 186
    const val RAIL_RADIUS = 26
    const val RAIL_PAD_X = 9
    const val RAIL_PAD_TOP = 12
    const val LOGO_SIZE = 34
    const val LOGO_RADIUS = 11
    const val LOGO_MARGIN_L = 7
    const val TOP_ROW_H = 42
    const val TOP_ROW_MB = 12
    const val TOG_W = 28
    const val TOG_H = 36
    const val TOG_TOP = 15
    const val ITEM_H = 48
    const val ITEM_STEP = 52
    const val ITEM_RADIUS = 15
    const val ITEM_PAD_L = 14
    const val ICON_SIZE = 22
    const val LBL_SIZE_SP = 14.5f
    const val LBL_GAP = 13
    const val ME_H = 52
    const val ME_BOTTOM = 11
    const val ME_RADIUS = 16
    const val AVATAR = 32
    const val AVATAR_RADIUS = 10
    const val BADGE_MIN_W = 17
    const val BADGE_H = 17
    const val BADGE_R = 9
    const val BADGE_FONT_SP = 10.5f
    const val DOT = 9
    const val PANEL_RADIUS = 26
    const val PANEL_GAP = 8
    const val APP_SIDE = 10
    const val APP_BOTTOM = 12
    const val BUBBLE_RADIUS = 13
    const val AVATAR_LIST_RADIUS = 12
    const val AVATAR_LIST_SIZE = 42

    // tags
    const val TAG_RAIL = "welumen.rail"
    const val TAG_GLASS = "welumen.glass"
    const val TAG_PREDRAW = 0x4C554D20
    const val TAG_LAST_STYLE = 0x4C554D21
    const val TAG_PANEL_ROOT = 0x4C554D22
    const val TAG_ROW_STYLED = 0x4C554D23
    const val TAG_BUBBLE_STYLED = 0x4C554D24
    const val TAG_AVATAR_STYLED = 0x4C554D25
}
