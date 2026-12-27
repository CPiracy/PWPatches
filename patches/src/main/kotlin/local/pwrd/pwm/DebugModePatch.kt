package local.pwrd.pwm

import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourceXml

val debugModePatch = patch(
    name = "Debug Mode",
    description = "Enables the built-in game debug mode.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_PWM)

    execute {
        resourceXml("res/values/strings.xml").use { xml ->
            xml.resource("isEnableDebugMode").text = "1"
        }
    }
}
