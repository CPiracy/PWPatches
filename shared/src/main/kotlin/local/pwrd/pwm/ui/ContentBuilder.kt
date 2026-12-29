package local.pwrd.pwm.ui

@FormDsl
class ContentBuilder {
    private val rows = mutableListOf<FormRow>()

    fun label(key: String, style: TextStyle = TextStyle.NORMAL) {
        rows += FormRow.Label(key, style)
    }

    fun value(id: ValueId) {
        rows += FormRow.Value(id)
    }

    fun error(fallback: ValueId? = null) {
        rows += FormRow.Error(fallback)
    }

    fun input(id: FieldId, type: InputType, label: String) {
        rows += FormRow.Input(id, type, label)
    }

    fun action(id: FieldId, action: ActionId, label: String) {
        rows += FormRow.Action(id, action, label)
    }

    fun toggle(id: FieldId, label: String) {
        rows += FormRow.Toggle(id, label)
    }

    fun fingerprint() {
        rows += FormRow.Fingerprint
    }

    fun build(): List<FormRow> = rows.toList()
}
