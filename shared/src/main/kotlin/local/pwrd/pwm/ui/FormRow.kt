package local.pwrd.pwm.ui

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
    ) : Text

    data class Error(
        val fallback: String? = null,
    ) : Text

    sealed interface Field : FormRow {
        val id: String
    }

    data class Input(
        override val id: String,
        val type: InputType = InputType.TEXT,
    ) : Field

    data class Action(
        override val id: String,
        val action: String,
    ) : Field

    data class Toggle(
        val id: String,
    ) : FormRow

    data object Fingerprint : FormRow
}
