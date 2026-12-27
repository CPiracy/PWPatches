package local.pwrd.pwm

import java.io.File
import java.io.InputStream

import app.morphe.patcher.xml.XmlElement

private val componentTags = setOf(
    "activity",
    "activity-alias",
    "service",
    "receiver",
    "provider",
)

internal fun File.writeFrom(input: InputStream) {
    input.use {
        parentFile?.mkdirs()
        outputStream().use { output -> it.copyTo(output) }
    }
}

internal fun XmlElement.setMetadata(values: Map<String, String>) {
    for ((name, value) in values) {
        val metadata = children.find {
            it.tag == "meta-data" && it.attribute("android:name") == name
        } ?: appendChild("meta-data") {
            setAttribute("android:name", name)
        }

        metadata.removeAttribute("android:resource")
        metadata.setAttribute("android:value", value)
    }
}

internal fun XmlElement.disableComponents(names: Set<String>) {
    children
        .filter { it.tag in componentTags }
        .filter { it.attribute("android:name") in names }
        .forEach { it.setAttribute("android:enabled", "false") }
}

internal fun XmlElement.removePermissions(names: Set<String>) {
    children("uses-permission")
        .filter { it.attribute("android:name") in names }
        .forEach { it.remove() }
}
