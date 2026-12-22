package local.pwrd.pwm

import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourceXml

private val facebookMetadata = mapOf(
    "com.facebook.sdk.AdvertiserIDCollectionEnabled" to "false",
    "com.facebook.sdk.AutoInitEnabled" to "false",
    "com.facebook.sdk.AutoLogAppEventsEnabled" to "false",
)

val facebookTelemetryPatch = patch(
    name = "Facebook Telemetry",
    description = "Disables Facebook SDK automatic initialization, event logging and advertising ID collection.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_PWM)

    execute {
        resourceXml("AndroidManifest.xml").use { xml ->
            val application = xml.elements("application").single()

            for ((name, value) in facebookMetadata) {
                val metadata = application.children.find {
                    it.tag == "meta-data" && it.attribute("android:name") == name
                } ?: application.appendChild("meta-data") {
                    setAttribute("android:name", name)
                }

                metadata.removeAttribute("android:resource")
                metadata.setAttribute("android:value", value)
            }

            application.children
                .filter { it.tag == "provider" }
                .find {
                    it.attribute("android:name") == "com.facebook.internal.FacebookInitProvider"
                }
                ?.setAttribute("android:enabled", "false")
        }
    }
}
