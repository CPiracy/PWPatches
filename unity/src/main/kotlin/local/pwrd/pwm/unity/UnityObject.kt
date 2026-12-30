package local.pwrd.pwm.unity

import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KMutableProperty1
import kotlin.reflect.KProperty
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

internal fun string(key: String) = Scalar(key, AssetTypeValue::asString)
internal fun int(key: String) = Scalar(key, AssetTypeValue::asInt)
internal fun float(key: String) = Scalar(key, AssetTypeValue::asFloat)
internal fun bool(key: String) = Scalar(key, AssetTypeValue::asBool)
internal fun byte(key: String) = Scalar(key, AssetTypeValue::asByte)
internal fun ushort(key: String) = Scalar(key, AssetTypeValue::asUShort)
internal fun uint(key: String) = Scalar(key, AssetTypeValue::asUInt)
internal fun long(key: String) = Scalar(key, AssetTypeValue::asLong)
