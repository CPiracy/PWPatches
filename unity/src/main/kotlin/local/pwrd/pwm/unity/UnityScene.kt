package local.pwrd.pwm.unity

import com.github.jpabscale.asset4j.io.AssetsFileReader
import com.github.jpabscale.asset4j.io.AssetsFileWriter
import com.github.jpabscale.asset4j.serializedfile.AssetsFile
import com.github.jpabscale.asset4j.typetree.AssetClassID

class UnityScene(source: ByteArray) {
    private val file = AssetsFile().apply {
        read(AssetsFileReader(source))
    }

    private val metadata = file.metadata
    private val objectsByType = metadata.assetInfos.groupBy { it.typeId }
    private val gameObjects = readClass(AssetClassID.GameObject, ::GameObject)
    private val transforms = readClass(AssetClassID.Transform, ::Transform)
    private val childrenByParent = transforms.entries.groupBy {
        it.value.ref("m_Father")
    }

    private fun <T : UnityObject> readClass(
        type: AssetClassID,
        constructor: (Record) -> T,
    ) = objectsByType.getValue(type.id).associate {
        val data = Templates.read(type.name, file.getObjectData(it.pathId))
        val record = Record(this, it.pathId, data)

        it.pathId to constructor(record)
    }

    private fun UnityObject.ref(key: String) =
        data[key]["m_PathID"].asLong

    fun find(path: String): Long {
        var parent = 0L

        for (name in path.split('/')) {
            val matches = childrenByParent[parent].orEmpty().filter { (_, transform) ->
                val gameObject = gameObjects.getValue(transform.ref("m_GameObject"))
                gameObject.name == name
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
