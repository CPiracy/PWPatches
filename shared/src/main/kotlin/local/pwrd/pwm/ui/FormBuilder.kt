package local.pwrd.pwm.ui

@DslMarker
annotation class FormDsl

@FormDsl
class FormBuilder(private val id: String) {
    private lateinit var title: String
    private var close: String? = null
    private var rows: List<FormRow> = emptyList()
    private val actions = ActionsBuilder()

    fun title(key: String) {
        title = key
    }

    fun close(action: String) {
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

fun form(id: String, block: FormBuilder.() -> Unit): Form =
    FormBuilder(id).apply(block).build()
