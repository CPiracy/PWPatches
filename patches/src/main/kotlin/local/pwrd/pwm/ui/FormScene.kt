package local.pwrd.pwm.ui

import local.pwrd.pwm.unity.*

private const val FORMS_LAYER = 29L
private const val CAMERA_DEPTH = 250f

internal class FormScene(private val scene: UnityScene) {
    private val layout = Layout()
    private val templates = FormTemplates(scene)

    private val canvas by lazy { createCanvas() }
    private val panel by lazy { createPanel() }
    private val background by lazy { createBackground() }

    fun build() {
        createCamera()
        createHeader(background)
        createSwitch(panel)
        createPages()
    }

    private fun createCanvas() = scene.create("FormsRoot", templates.canvas).apply {
        layer = FORMS_LAYER
        copy(templates.canvas.root)
        copy(templates.canvas.panel)
        add<DontDestroyOnLoad>()
    }

    private fun createPanel() =
        scene.create(UiNames.PANEL, templates.tip, canvas).apply {
            layer = FORMS_LAYER
            isActive = false
            copy(templates.tip.panel)
            copy(templates.tip.rigidbody)
        }

    private fun createCamera() {
        val source = templates.camera
        val camera = scene.create("UiCamera", source, panel)

        camera.layer = FORMS_LAYER
        camera.isActive = true
        camera.copy(source.camera).apply {
            depth = CAMERA_DEPTH
            cullingMask.bits = 1L shl FORMS_LAYER.toInt()
        }
    }

    private fun createBackground(): GameObject {
        node(panel, "UiMask").copy(templates.mask.sprite)

        val background = node(panel, "UiBackground")
        background.copy(templates.background.texture).apply {
            width = layout.width
            height = layout.height
        }

        return background
    }

    private fun createHeader(background: GameObject) {
        val title = node(panel, "UiTitle", y = layout.titleY)

        title.copy(templates.title.label).apply {
            height = layout.headerHeight
            maxLineCount = 1
            text = ""
        }

        val left = node(panel, "LeftLine", y = layout.titleY)
            .copy(templates.leftLine.sprite)

        val right = node(panel, "RightLine", y = layout.titleY)
            .copy(templates.rightLine.sprite)

        left.updateAnchors = Anchor.ON_UPDATE
        right.updateAnchors = Anchor.ON_UPDATE

        left.leftAnchor.bind(background, Anchor.LEFT, layout.closeOffset)
        left.rightAnchor.bind(title, Anchor.LEFT, -layout.headerLineGap)

        right.leftAnchor.bind(title, Anchor.RIGHT, layout.headerLineGap)
        right.rightAnchor.bind(background, Anchor.RIGHT, -layout.closeOffset)
    }

    private fun createButton(page: GameObject, button: Button, x: Float) {
        val root = node(page, button.action.name, x, layout.buttonY)

        root.copy(templates.buttonBackground.sprite).apply {
            useSprite(Theme.button(button.style))
            width = layout.buttonWidth
            height = layout.buttonHeight
        }

        val caption = node(root, "Label")

        caption.transform.localScale.apply {
            this.x = Theme.BUTTON_TEXT_SCALE
            y = Theme.BUTTON_TEXT_SCALE
        }

        caption.copy(templates.buttonLabel.label).apply {
            text = ""
            maxLineCount = 1
        }
    }

    private fun createButtons(page: GameObject, form: Form) {
        form.secondary?.let {
            createButton(page, it, -layout.buttonX)
        }

        val x = if (form.secondary == null) 0f else layout.buttonX
        createButton(page, form.primary, x)
    }

    private fun createSwitch(target: GameObject) {
        for (visible in listOf(false, true)) {
            val name = UiNames.visibility(target.name, visible)

            node(canvas, name).add<UIButtonActivate>().apply {
                this.target.pointTo(target)
                state = if (visible) 1 else 0
            }
        }
    }

    private fun createText(
        root: GameObject,
        width: Int = layout.contentWidth,
        height: Int = layout.textHeight,
    ) {
        root.copy(templates.content.label).apply {
            this.width = width
            this.height = height
            maxLineCount = 1
            text = ""
        }
    }

    private fun createFrame(root: GameObject, width: Int, height: Int) {
        val border = root.copy(templates.buttonBackground.sprite).apply {
            useSprite(Theme.FIELD)
            type = Theme.SLICED
            this.width = width
            this.height = height
        }

        node(root, "Fill").copy(border).apply {
            this.width = width - 2 * Theme.FIELD_BORDER
            this.height = height - 2 * Theme.FIELD_BORDER
            depth = border.depth + 1
        }

        val tint = templates.content.label.color
        border.color.apply {
            r = tint.r
            g = tint.g
            b = tint.b
        }
    }

    private fun createField(root: GameObject) {
        createFrame(root, layout.fieldWidth, layout.fieldHeight)
        createText(node(root, "Label"))
    }

    private fun createToggle(root: GameObject) {
        val box = node(root, "Box", x = layout.toggleX.toFloat())

        val background = box.copy(templates.buttonBackground.sprite).apply {
            useSprite(Theme.TOGGLE)
            width = layout.toggleSize
            height = layout.toggleSize
        }

        val mark = node(box, "Checkmark")
        mark.isActive = false

        mark.copy(templates.buttonBackground.sprite).apply {
            useSprite(Theme.CHECKMARK)
            width = layout.toggleSize
            height = layout.toggleSize
            depth = background.depth + 1
        }

        createText(node(root, "Label"))
    }

    private fun createFingerprint(root: GameObject) {
        createFrame(root, layout.fingerprintWidth, layout.fingerprintHeight)

        repeat(layout.fingerprintLines) { index ->
            val line = node(root, "Hex$index", y = layout.fingerprintY(index))
            createText(line, layout.fingerprintWidth, layout.fingerprintStep)
        }
    }

    private fun createContent(page: GameObject, form: Form) {
        val positions = layout.rowPositions(form.rows)

        form.rows.forEachIndexed { index, row ->
            val root = node(page, UiNames.row(index), y = positions[index])

            when (row) {
                is FormRow.Text -> createText(root)
                is FormRow.Field -> createField(root)
                is FormRow.Toggle -> createToggle(root)
                FormRow.Fingerprint -> createFingerprint(root)
            }
        }
    }

    private fun createClose(page: GameObject) {
        val root = node(page, "UiClose", layout.closeX, layout.closeY)

        root.copy(templates.buttonBackground.sprite).apply {
            useSprite(Theme.CLOSE)
            width = layout.closeSize
            height = layout.closeSize
            depth = templates.rightLine.sprite.depth + 1
        }
    }

    private fun createPage(form: Form, switching: Boolean) {
        val page = node(panel, UiNames.page(form.id, switching))
        page.isActive = false

        createContent(page, form)
        createButtons(page, form)
        createSwitch(page)

        if (form.close != null) {
            createClose(page)
        }
    }

    private fun createPages() {
        for (switching in listOf(false, true)) {
            createPage(Forms.server(switching), switching)
            createPage(Forms.trust(switching), switching)
            createPage(Forms.retrust(switching), switching)
            createPage(Forms.fingerprint(switching), switching)
            createPage(Forms.login(switching), switching)
            createPage(Forms.code(switching), switching)
        }

        createPage(Forms.account(), false)
    }

    private fun node(
        parent: GameObject,
        name: String,
        x: Float = 0f,
        y: Float = 0f,
    ) = scene.create(name, templates.content, parent).apply {
        layer = FORMS_LAYER
        isActive = true
        transform.localPosition.x = x
        transform.localPosition.y = y
    }
}
