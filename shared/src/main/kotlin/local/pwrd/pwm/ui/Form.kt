package local.pwrd.pwm.ui

data class Form(
    val id: String,
    val title: String,
    val rows: List<FormRow>,
    val primary: Button,
    val secondary: Button? = null,
    val close: String? = null,
)

data class Button(
    val action: String,
    val label: String = action,
)
