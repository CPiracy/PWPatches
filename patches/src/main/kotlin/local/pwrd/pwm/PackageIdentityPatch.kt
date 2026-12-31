package local.pwrd.pwm

import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourceXml
import app.morphe.patcher.patch.stringOption

val packageIdentityPatch = patch(
    name = "Package Identity",
    description = "Changes the package to allow installation alongside the original app.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_PWM)

    val packageName = stringOption(
        key = "packageName",
        title = "Package name",
        description = "Package name for the cloned app.",
        default = "local.pwrd.pwm",
    )

    finalize {
        resourceXml("AndroidManifest.xml").use { xml ->
            val oldPackageName = checkNotNull(xml.root.attribute("package"))
            val newPackageName = checkNotNull(packageName.value)

            for (tag in listOf("permission", "uses-permission")) {
                for (element in xml.elements(tag)) {
                    val name = element.attribute("android:name") ?: continue

                    if (name.startsWith("$oldPackageName.")) {
                        element.setAttribute(
                            "android:name",
                            newPackageName + name.removePrefix(oldPackageName),
                        )
                    }
                }
            }

            for (provider in xml.elements("provider")) {
                val authority = provider.attribute("android:authorities") ?: continue
                val updatedAuthority = when {
                    authority.startsWith("$oldPackageName.") ->
                        newPackageName + authority.removePrefix(oldPackageName)

                    provider.attribute("android:name") == "com.facebook.FacebookContentProvider" ->
                        "$newPackageName.FacebookContentProvider"

                    else -> continue
                }

                provider.setAttribute("android:authorities", updatedAuthority)
            }

            xml.elements("application").single().setAttribute("android:appCategory", "game")
            xml.root.setAttribute("package", newPackageName)
        }
    }
}
