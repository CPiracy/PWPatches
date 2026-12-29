package local.pwrd.pwm.ui

enum class TextStyle {
    NORMAL,
    WARNING,
}

enum class InputType {
    TEXT,
    PASSWORD,
    NUMBER,
    URI,
}

sealed interface FormRow {

    sealed interface Text : FormRow

    data class Label(
        val key: String,
        val style: TextStyle,
    ) : Text

    data class Value(
        val id: ValueId,
    ) : Text

    data class Error(
        val fallback: ValueId? = null,
    ) : Text

    sealed interface Field : FormRow {
        val id: FieldId
    }

    data class Input(
        override val id: FieldId,
        val type: InputType,
        val label: String,
    ) : Field

    data class Action(
        override val id: FieldId,
        val action: ActionId,
        val label: String,
    ) : Field

    data class Toggle(
        val id: FieldId,
        val label: String,
    ) : FormRow

    data object Fingerprint : FormRow
}
