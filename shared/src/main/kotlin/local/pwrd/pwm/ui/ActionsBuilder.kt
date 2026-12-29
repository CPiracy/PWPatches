package local.pwrd.pwm.ui

@FormDsl
class ActionsBuilder {
    lateinit var primary: Button
        private set

    var secondary: Button? = null
        private set

    fun primary(
        action: ActionId,
        label: String,
        style: ButtonStyle = ButtonStyle.GOLD,
    ) {
        primary = Button(action, label, style)
    }

    fun secondary(
        action: ActionId,
        label: String,
        style: ButtonStyle = ButtonStyle.SILVER,
    ) {
        secondary = Button(action, label, style)
    }
}
