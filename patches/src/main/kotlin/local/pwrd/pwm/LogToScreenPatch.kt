package local.pwrd.pwm

import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourceXml

val logToScreenPatch = patch(
    name = "Log to Screen",
    description = "Enables the game's on-screen logging flag.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_PWM)

    execute {
        resourceXml("res/values/strings.xml").use { xml ->
            xml.resource("isLogToScreen").text = "1"
        }
    }
}
