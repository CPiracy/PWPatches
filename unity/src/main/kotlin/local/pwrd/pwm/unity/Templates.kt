package local.pwrd.pwm.unity

import com.github.jpabscale.asset4j.io.AssetsFileReader
import com.github.jpabscale.asset4j.typetree.TypeTreeBlob
import com.github.jpabscale.asset4j.value.AssetTypeTemplateField
import com.github.jpabscale.asset4j.value.AssetTypeValueField

internal object Templates {
    private const val VERSION_FROM_HEADER = 0xFFFFFFFFL

    private val cache = mutableMapOf<String, AssetTypeTemplateField>()

    private fun load(name: String): AssetTypeTemplateField {
        val bytes = checkNotNull(javaClass.getResourceAsStream("/types/$name"))
            .use { it.readBytes() }

        val blob = TypeTreeBlob().apply {
            read(AssetsFileReader(bytes), VERSION_FROM_HEADER)
        }

        return AssetTypeTemplateField().apply {
            fromTypeBlob(blob)
        }
    }

    fun read(name: String, data: ByteArray): AssetTypeValueField {
        val template = cache.getOrPut(name) { load(name) }
        val reader = AssetsFileReader(data)
        val field = template.makeValue(reader)

        check(reader.position == data.size)
        check(field.writeToByteArray().contentEquals(data))

        return field
    }
}
