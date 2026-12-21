package local.pwrd.pwm

import java.io.File
import java.io.InputStream

import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.ImageSize
import app.morphe.patcher.patch.imageOption
import app.morphe.patcher.patch.resourceFile
import app.morphe.patcher.patch.resourceXml

private object IconResources {
    val layerSource get() = checkNotNull(javaClass.getResourceAsStream("/icon/icon.xml"))
    val maskSource get() = checkNotNull(javaClass.getResourceAsStream("/icon/mask.png"))

    val layerTarget get() = resourceFile("res/drawable/app_layer.xml", false)
    val maskTarget get() = resourceFile("res/drawable-nodpi/app_mask.png", false)
}

private fun File.writeFrom(input: InputStream) {
    input.use {
        parentFile?.mkdirs()
        outputStream().use { output -> it.copyTo(output) }
    }
}

val packageIconPatch = patch(
    name = "Package Icon",
    description = "Applies an overlay to the application icon.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_PWM)

    val mask = imageOption(
        key = "mask",
        title = "Icon mask",
        description = "Custom PNG overlay for the application icon.",
        allowedExtensions = listOf("png"),
        recommendedSize = ImageSize(192, 192),
    )

    execute {
        with(IconResources) {
            layerTarget.writeFrom(layerSource)
            maskTarget.writeFrom(mask.file?.inputStream() ?: maskSource)
        }

        resourceXml("AndroidManifest.xml").use { xml ->
            val application = xml.elements("application").single()
            application.setAttribute("android:icon", "@drawable/app_layer")
        }
    }
}
