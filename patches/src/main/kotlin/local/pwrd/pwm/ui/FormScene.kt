package local.pwrd.pwm.ui

import local.pwrd.pwm.unity.*

private const val FORMS_LAYER = 29L
private const val CAMERA_DEPTH = 250f

internal class FormScene(private val scene: UnityScene) {
    private val layout = Layout()
    private val original = scene.find("UI Root")
    private val tip = original.find("UpdateTip")
    private val offset = tip.find("Offset")
    private val window = offset.find("Sprite")
    private val template = window.find("Content")

    fun build() {
        val canvas = createCanvas()
        val panel = createPanel(canvas)

        createCamera(panel)
    }

    private fun createCanvas() = scene.create("FormsRoot", original).apply {
        layer = FORMS_LAYER
        copy(original.root)
        copy(original.panel)
        add<DontDestroyOnLoad>()
    }

    private fun createPanel(canvas: GameObject) =
        scene.create("FormsPanel", tip, canvas).apply {
            layer = FORMS_LAYER
            isActive = false
            copy(tip.panel)
            copy(tip.rigidbody)
        }

    private fun createCamera(panel: GameObject) {
        val source = original.find("Camera-UI")
        val camera = scene.create("UiCamera", source, panel)

        camera.layer = FORMS_LAYER
        camera.isActive = true
        camera.copy(source.camera).apply {
            depth = CAMERA_DEPTH
            cullingMask.bits = 1L shl FORMS_LAYER.toInt()
        }
    }

    private fun node(
        parent: GameObject,
        name: String,
        x: Float = 0f,
        y: Float = 0f,
    ) = scene.create(name, template, parent).apply {
        layer = FORMS_LAYER
        isActive = true
        transform.localPosition.x = x
        transform.localPosition.y = y
    }
}
