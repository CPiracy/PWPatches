package local.pwrd.pwm.ui

object UiNames {
    const val PANEL = "FormsPanel"

    fun visibility(name: String, visible: Boolean) =
        if (visible) "UiOn$name" else "UiOff$name"
}
