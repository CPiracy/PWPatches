package local.pwrd.pwm.ui

data class Form(
    val id: FormId,
    val title: String,
    val rows: List<FormRow>,
    val primary: Button,
    val secondary: Button? = null,
    val close: ActionId? = null,
)

data class Button(
    val action: ActionId,
    val label: String,
)
