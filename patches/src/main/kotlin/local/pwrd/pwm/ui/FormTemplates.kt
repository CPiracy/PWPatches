package local.pwrd.pwm.ui

import local.pwrd.pwm.unity.UnityScene
import local.pwrd.pwm.unity.find

internal class FormTemplates(scene: UnityScene) {
    val canvas = scene.find("UI Root")
    val camera = canvas.find("Camera-UI")
    val tip = canvas.find("UpdateTip")

    private val offset = tip.find("Offset")
    private val window = offset.find("Sprite")

    val mask = offset.find("Mask_background")
    val background = window.find("background")
    val title = window.find("Title")
    val content = window.find("Content")

    val rightLine = title.find("line01")
    val leftLine = rightLine.find("line01 (1)")

    private val button = window.find("Buttons/01CancelButton")

    val buttonBackground = button.find("Background")
    val buttonLabel = button.find("Label")
}
