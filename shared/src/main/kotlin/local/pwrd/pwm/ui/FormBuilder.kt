package local.pwrd.pwm.ui

@DslMarker
annotation class FormDsl

@FormDsl
class FormBuilder(private val id: FormId) {
    private lateinit var title: String
    private var close: ActionId? = null
    private var rows: List<FormRow> = emptyList()
    private val actions = ActionsBuilder()

    fun title(key: String) {
        title = key
    }

    fun close(action: ActionId) {
        close = action
    }

    fun content(block: ContentBuilder.() -> Unit) {
        rows = ContentBuilder().apply(block).build()
    }

    fun actions(block: ActionsBuilder.() -> Unit) {
        actions.apply(block)
    }

    fun build() = Form(
        id = id,
        title = title,
        close = close,
        rows = rows,
        primary = actions.primary,
        secondary = actions.secondary,
    )
}

fun form(id: FormId, block: FormBuilder.() -> Unit): Form =
    FormBuilder(id).apply(block).build()
