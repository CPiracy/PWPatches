package local.pwrd.pwm.ui

object UiNames {
    const val PANEL = "FormsPanel"

    fun visibility(name: String, visible: Boolean) =
        if (visible) "UiOn$name" else "UiOff$name"

    fun page(id: FormId, switching: Boolean) =
        if (switching) "UiSwitch${id.name}" else "UiPage${id.name}"

    fun row(index: Int) = "UiRow$index"
}
