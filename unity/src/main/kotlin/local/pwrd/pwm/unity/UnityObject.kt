package local.pwrd.pwm.unity

import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KMutableProperty1
import kotlin.reflect.KProperty
import com.github.jpabscale.asset4j.value.AssetTypeValueField
import com.github.jpabscale.asset4j.value.AssetTypeValue

internal typealias Field = AssetTypeValueField

internal class Record(
    val scene: UnityScene,
    val id: Long,
    val data: Field,
)

abstract class UnityObject internal constructor(
    internal val record: Record,
) {
    val id get() = record.id

    internal val scene get() = record.scene
    internal val data get() = record.data
}

internal class Scalar<T>(
    private val key: String,
    private val accessor: KMutableProperty1<AssetTypeValue, T>,
) : ReadWriteProperty<UnityObject, T> {

    override fun getValue(thisRef: UnityObject, property: KProperty<*>): T =
        accessor.get(checkNotNull(thisRef.data[key].value))

    override fun setValue(thisRef: UnityObject, property: KProperty<*>, value: T) {
        accessor.set(checkNotNull(thisRef.data[key].value), value)
    }
}

internal fun string(key: String) = Scalar(key, AssetTypeValue::asString)
internal fun int(key: String) = Scalar(key, AssetTypeValue::asInt)
internal fun float(key: String) = Scalar(key, AssetTypeValue::asFloat)
internal fun bool(key: String) = Scalar(key, AssetTypeValue::asBool)
internal fun byte(key: String) = Scalar(key, AssetTypeValue::asByte)
internal fun ushort(key: String) = Scalar(key, AssetTypeValue::asUShort)
internal fun uint(key: String) = Scalar(key, AssetTypeValue::asUInt)
