package local.pwrd.pwm.ui

internal object Theme {
    const val FIELD = "Chat_bg_input_xinxi"
    const val CLOSE = "common_x_button_close_01"
    const val TOGGLE = "common_x_toggle_02"
    const val CHECKMARK = "common_x_toggle_01"

    const val SLICED = 1
    const val FIELD_BORDER = 2

    const val BUTTON_TEXT_SCALE = 0.8f
    const val DISABLED_BRIGHTNESS = 0.8f

    fun button(style: ButtonStyle) = when (style) {
        ButtonStyle.GOLD -> "tongyong_btn_anniu02"
        ButtonStyle.SILVER -> "tongyong_btn_anniu01"
    }
}
