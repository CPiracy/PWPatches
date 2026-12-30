package local.pwrd.pwm.unity

import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KMutableProperty1
import kotlin.reflect.KProperty
import com.github.jpabscale.asset4j.io.AssetsFileReader
import com.github.jpabscale.asset4j.value.AssetTypeTemplateField
import com.github.jpabscale.asset4j.value.AssetTypeValue
import com.github.jpabscale.asset4j.value.AssetTypeValueField

internal typealias Template = AssetTypeTemplateField
internal typealias Field = AssetTypeValueField

internal class Record(
    val scene: UnityScene,
    val id: Long,
    val data: Field,
    val fileID: Int = 0,
)

abstract class UnityValue internal constructor(
    internal val record: Record,
    internal val data: Field,
)

abstract class UnityObject internal constructor(
    record: Record,
) : UnityValue(record, record.data) {
    val id get() = record.id
    internal val scene get() = record.scene
}

internal class ObjectIndex<T : UnityObject>(
    private val objects: MutableMap<Long, T>,
    private val constructor: (Record) -> T,
) : Map<Long, T> by objects {

    fun copy(source: T): T {
        check(objects[source.id] === source)
        return add(source.scene.copyRecord(source))
    }

    fun add(record: Record): T {
        val obj = constructor(record)
        objects[record.id] = obj
        return obj
    }
}

internal class Scalar<T>(
    private val key: String,
    private val accessor: KMutableProperty1<AssetTypeValue, T>,
) : ReadWriteProperty<UnityValue, T> {

    override fun getValue(thisRef: UnityValue, property: KProperty<*>): T =
        accessor.get(checkNotNull(thisRef.data[key].value))

    override fun setValue(thisRef: UnityValue, property: KProperty<*>, value: T) {
        thisRef.record.scene.markChanged(thisRef.record)
        accessor.set(checkNotNull(thisRef.data[key].value), value)
    }
}

class ReferenceList<T : UnityObject> internal constructor(
    private val record: Record,
    private val array: Field,
    private val pointer: (Field) -> Field,
) : AbstractList<PPtr<T>>() {

    override val size: Int
        get() = array.children.size

    override fun get(index: Int): PPtr<T> =
        PPtr(record, pointer(array.children[index]))

    internal fun clear() {
        record.scene.markChanged(record)
        array.children.clear()
    }

    internal fun append(target: T) {
        val template = checkNotNull(array.templateField?.get("data"))
        val item = template.makeValue(
            AssetsFileReader(ByteArray(Int.SIZE_BYTES + Long.SIZE_BYTES))
        )

        PPtr<T>(record, pointer(item)).pointTo(target)
        array.children.add(item)
    }
}

internal fun string(key: String) = Scalar(key, AssetTypeValue::asString)
internal fun int(key: String) = Scalar(key, AssetTypeValue::asInt)
internal fun float(key: String) = Scalar(key, AssetTypeValue::asFloat)
internal fun bool(key: String) = Scalar(key, AssetTypeValue::asBool)
internal fun byte(key: String) = Scalar(key, AssetTypeValue::asByte)
internal fun ushort(key: String) = Scalar(key, AssetTypeValue::asUShort)
internal fun uint(key: String) = Scalar(key, AssetTypeValue::asUInt)
internal fun long(key: String) = Scalar(key, AssetTypeValue::asLong)

fun <T : UnityObject> PPtr<T>.pointTo(target: T?) {
    check(target == null || target.scene === record.scene)
    fileID = target?.record?.fileID ?: 0
    pathID = target?.id ?: 0L
}
