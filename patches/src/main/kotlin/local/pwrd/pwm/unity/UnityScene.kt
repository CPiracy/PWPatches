package local.pwrd.pwm.unity

import com.github.jpabscale.asset4j.io.AssetsFileReader
import com.github.jpabscale.asset4j.io.AssetsFileWriter
import com.github.jpabscale.asset4j.serializedfile.AssetsFile
import com.github.jpabscale.asset4j.typetree.AssetClassID
import com.github.jpabscale.asset4j.value.AssetTypeValueField

internal class UnityScene(source: ByteArray) {
    private val file = AssetsFile().apply {
        read(AssetsFileReader(source))
    }

    private val metadata = file.metadata
    private val objectsByType = metadata.assetInfos.groupBy { it.typeId }
    private val gameObjects = readClass(AssetClassID.GameObject)
    private val transforms = readClass(AssetClassID.Transform)
    private val childrenByParent = transforms.entries.groupBy {
        it.value.ref("m_Father")
    }

    private fun readClass(type: AssetClassID) =
        objectsByType.getValue(type.id).associate {
            it.pathId to Templates.read(type.name, file.getObjectData(it.pathId))
        }

    private fun AssetTypeValueField.ref(key: String) =
        this[key]["m_PathID"].asLong

    fun find(path: String): Long {
        var parent = 0L

        for (name in path.split('/')) {
            val matches = childrenByParent[parent].orEmpty().filter { (_, transform) ->
                val gameObject = gameObjects.getValue(transform.ref("m_GameObject"))
                gameObject["m_Name"].asString == name
            }

            check(matches.size == 1)
            parent = matches.single().key
        }

        return transforms.getValue(parent).ref("m_GameObject")
    }

    fun save(): ByteArray {
        val writer = AssetsFileWriter()
        file.write(writer)
        return writer.toByteArray()
    }
}
