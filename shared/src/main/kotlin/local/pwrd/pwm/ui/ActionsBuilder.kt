package local.pwrd.pwm.ui

@FormDsl
class ActionsBuilder {
    lateinit var primary: Button
        private set

    var secondary: Button? = null
        private set

    fun primary(action: ActionId, label: String) {
        primary = Button(action, label)
    }

    fun secondary(action: ActionId, label: String) {
        secondary = Button(action, label)
    }
}
