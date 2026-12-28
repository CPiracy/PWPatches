package local.pwrd.pwm.ui

@FormDsl
class ActionsBuilder {
    lateinit var primary: Button
        private set

    var secondary: Button? = null
        private set

    fun primary(action: String, label: String = action) {
        primary = Button(action, label)
    }

    fun secondary(action: String, label: String = action) {
        secondary = Button(action, label)
    }
}
