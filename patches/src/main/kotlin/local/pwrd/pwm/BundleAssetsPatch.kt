package local.pwrd.pwm

import java.util.zip.ZipFile

import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.packageMetadata
import app.morphe.patcher.patch.resourceFile
import app.morphe.patcher.patch.deleteResource

val bundleAssetsPatch = patch(
    name = "Bundle Assets",
    description = "Embeds game assets from the OBB into a standalone APK.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_PWM)

    execute {
        val packageName = packageMetadata.packageName
        val versionCode = packageMetadata.versionCode

        val path = "Android/obb/$packageName/patch.$versionCode.$packageName.obb"
        val obb = packageMetadata.obbFiles.getValue(path)

        ZipFile(obb).use { archive ->
            archive.entries().asSequence()
                .filterNot { it.isDirectory }
                .filter { it.name.startsWith("assets/") }
                .forEach { entry ->
                    val file = resourceFile(entry.name, false)

                    archive.getInputStream(entry).use { input ->
                        file.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }
                }
        }

        deleteResource("assets/unity_obb_guid")
    }
}
