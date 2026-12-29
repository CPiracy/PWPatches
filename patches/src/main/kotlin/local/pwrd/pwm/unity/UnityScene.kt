package local.pwrd.pwm.unity

import com.github.jpabscale.asset4j.io.AssetsFileReader
import com.github.jpabscale.asset4j.io.AssetsFileWriter
import com.github.jpabscale.asset4j.serializedfile.AssetsFile
import com.github.jpabscale.asset4j.typetree.AssetClassID

internal class UnityScene(source: ByteArray) {
    private val file = AssetsFile().apply {
        read(AssetsFileReader(source))
    }

    private val metadata = file.metadata
    private val objectsByType = metadata.assetInfos.groupBy { it.typeId }
    private val gameObjects = readClass(AssetClassID.GameObject)
    private val transforms = readClass(AssetClassID.Transform)

    private fun readClass(type: AssetClassID) =
        objectsByType.getValue(type.id).associate {
            it.pathId to Templates.read(type.name, file.getObjectData(it.pathId))
        }

    fun save(): ByteArray {
        val writer = AssetsFileWriter()
        file.write(writer)
        return writer.toByteArray()
    }
}
