package local.pwrd.pwm.unity

import com.github.jpabscale.asset4j.io.AssetsFileReader
import com.github.jpabscale.asset4j.typetree.AssetClassID
import com.github.jpabscale.asset4j.typetree.TypeTreeBlob

internal object Templates {
    private const val VERSION_FROM_HEADER = 0xFFFFFFFFL

    private val cache = mutableMapOf<String, Template>()

    private fun load(name: String): Template {
        val bytes = checkNotNull(javaClass.getResourceAsStream("/types/$name"))
            .use { it.readBytes() }

        val blob = TypeTreeBlob().apply {
            read(AssetsFileReader(bytes), VERSION_FROM_HEADER)
        }

        return Template().apply {
            fromTypeBlob(blob)
        }
    }

    private fun template(name: String) =
        cache.getOrPut(name) { load(name) }

    fun read(name: String, data: ByteArray): Field {
        val reader = AssetsFileReader(data)
        val field = template(name).makeValue(reader)

        check(reader.position == data.size)
        check(field.writeToByteArray().contentEquals(data))

        return field
    }

    fun readBehaviourHeader(data: ByteArray): Field =
        template(AssetClassID.MonoBehaviour.name)
            .makeValue(AssetsFileReader(data))
}
