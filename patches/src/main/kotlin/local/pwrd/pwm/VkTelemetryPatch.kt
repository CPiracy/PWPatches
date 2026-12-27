package local.pwrd.pwm

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourceXml
import app.morphe.patcher.util.matchSingle
import app.morphe.patcher.util.returnEarly

private val vkComponents = setOf(
    "com.vk.api.sdk.internal.VKInitProvider",
)

private object VkTrackVisitor : Fingerprint(
    definingClass = "Lcom/vk/api/sdk/VK;",
    returnType = "V",
    parameters = emptyList(),
    strings = listOf("stats.trackVisitor"),
)

val vkTelemetryPatch = patch(
    name = "VK Telemetry",
    description = "Disables VK SDK automatic initialization and visitor tracking.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_PWM)

    execute {
        VkTrackVisitor.matchSingle().method.returnEarly()

        resourceXml("AndroidManifest.xml").use { xml ->
            val application = xml.elements("application").single()
            application.disableComponents(vkComponents)
        }
    }
}
