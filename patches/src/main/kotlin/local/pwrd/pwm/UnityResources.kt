package local.pwrd.pwm

import java.io.ByteArrayOutputStream

import app.morphe.patcher.patch.resourceFile
import local.pwrd.pwm.unity.UnityScene

private const val DATA = "assets/bin/Data"

internal fun editUnityScene(name: String, edit: UnityScene.() -> Unit) {
    val file = resourceFile("$DATA/$name")
    val scene = UnityScene(file.readBytes(), ::readAsset)
    scene.edit()
    file.writeBytes(scene.save())
}

private fun readAsset(name: String): ByteArray {
    val path = "$DATA/$name"
    val file = resourceFile(path)
    if (file.isFile) return file.readBytes()

    val output = ByteArrayOutputStream()
    var index = 0

    while (true) {
        val part = resourceFile("$path.split$index")
        if (!part.isFile) break

        part.inputStream().use { it.copyTo(output) }
        index++
    }

    check(index > 0) { "Missing Unity asset: $name" }
    return output.toByteArray()
}
