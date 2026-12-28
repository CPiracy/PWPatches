package local.pwrd.pwm.ui

@FormDsl
class ContentBuilder {
    private val rows = mutableListOf<FormRow>()

    fun label(key: String) {
        rows += FormRow.Label(key)
    }

    fun error(fallback: String? = null) {
        rows += FormRow.Error(fallback)
    }

    fun input(id: String, type: InputType = InputType.TEXT) {
        rows += FormRow.Input(id, type)
    }

    fun action(id: String, action: String) {
        rows += FormRow.Action(id, action)
    }

    fun toggle(id: String) {
        rows += FormRow.Toggle(id)
    }

    fun fingerprint() {
        rows += FormRow.Fingerprint
    }

    fun build(): List<FormRow> = rows.toList()
}
