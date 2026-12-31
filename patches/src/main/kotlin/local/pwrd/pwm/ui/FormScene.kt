package local.pwrd.pwm.ui

import local.pwrd.pwm.unity.*

private const val FORMS_LAYER = 29L
private const val CAMERA_DEPTH = 250f

internal class FormScene(private val scene: UnityScene) {
    private val layout = Layout()
    private val templates = FormTemplates(scene)

    fun build() {
        val canvas = createCanvas()
        val panel = createPanel(canvas)

        createCamera(panel)

        val background = createBackground(panel)
        createHeader(panel, background)
    }

    private fun createCanvas() = scene.create("FormsRoot", templates.canvas).apply {
        layer = FORMS_LAYER
        copy(templates.canvas.root)
        copy(templates.canvas.panel)
        add<DontDestroyOnLoad>()
    }

    private fun createPanel(canvas: GameObject) =
        scene.create("FormsPanel", templates.tip, canvas).apply {
            layer = FORMS_LAYER
            isActive = false
            copy(templates.tip.panel)
            copy(templates.tip.rigidbody)
        }

    private fun createCamera(panel: GameObject) {
        val source = templates.camera
        val camera = scene.create("UiCamera", source, panel)

        camera.layer = FORMS_LAYER
        camera.isActive = true
        camera.copy(source.camera).apply {
            depth = CAMERA_DEPTH
            cullingMask.bits = 1L shl FORMS_LAYER.toInt()
        }
    }

    private fun createBackground(panel: GameObject): GameObject {
        node(panel, "UiMask").copy(templates.mask.sprite)

        val background = node(panel, "UiBackground")
        background.copy(templates.background.texture).apply {
            width = layout.width
            height = layout.height
        }

        return background
    }

    private fun createHeader(panel: GameObject, background: GameObject) {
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
