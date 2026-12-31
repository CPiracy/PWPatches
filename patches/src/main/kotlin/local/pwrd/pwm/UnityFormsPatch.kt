package local.pwrd.pwm

import app.morphe.patcher.patch.patch
import local.pwrd.pwm.ui.FormScene

val unityFormsPatch = patch(
    name = "Unity Forms",
    description = "Adds server and account forms.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_PWM)

    execute {
        editUnityScene("level0") {
            FormScene(this).build()
        }
    }
}
