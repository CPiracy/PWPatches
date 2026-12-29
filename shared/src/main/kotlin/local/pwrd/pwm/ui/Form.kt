package local.pwrd.pwm.ui

enum class ButtonStyle {
    GOLD,
    SILVER,
}

data class Button(
    val action: ActionId,
    val label: String,
    val style: ButtonStyle,
)

data class Form(
    val id: FormId,
    val title: String,
    val rows: List<FormRow>,
    val primary: Button,
    val secondary: Button? = null,
    val close: ActionId? = null,
)
