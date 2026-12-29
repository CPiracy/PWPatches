package local.pwrd.pwm.unity

import com.github.jpabscale.asset4j.io.AssetsFileReader
import com.github.jpabscale.asset4j.io.AssetsFileWriter
import com.github.jpabscale.asset4j.serializedfile.AssetsFile
import com.github.jpabscale.asset4j.typetree.AssetClassID

private val PPtr<*>.isNull: Boolean
    get() = fileID == 0 && pathID == 0L

private fun List<GameObject>.findPath(path: String): GameObject {
    var current: GameObject? = null

    for (name in path.split('/')) {
        current = (current?.children ?: this).single { it.name == name }
    }

    return checkNotNull(current)
}

class UnityScene(source: ByteArray) {
    private val file = AssetsFile().apply {
        read(AssetsFileReader(source))
    }
    private val metadata = file.metadata
    private val objectsByType = metadata.assetInfos.groupBy { it.typeId }

    private val gameObjects by lazyClass(AssetClassID.GameObject, ::GameObject)
    private val transforms by lazyClass(AssetClassID.Transform, ::Transform)
    private val cameras by lazyClass(AssetClassID.Camera, ::Camera)
    private val rigidbodies by lazyClass(AssetClassID.Rigidbody, ::Rigidbody)

    private val roots
        get() = transforms.values.filter { it.father.isNull }
            .map { it.owner }

    private fun <T : UnityObject> Map<Long, T>.resolve(ref: PPtr<T>): T {
        check(ref.fileID == 0)
        return getValue(ref.pathID)
    }

    private fun <T : UnityObject> lazyClass(
        type: AssetClassID,
        constructor: (Record) -> T,
    ) = lazy {
        objectsByType.getValue(type.id).associate {
            val data = Templates.read(type.name, file.getObjectData(it.pathId))
            val record = Record(this, it.pathId, data)

            it.pathId to constructor(record)
        }
    }

    private fun <T : UnityObject> Map<Long, T>.componentOf(gameObject: GameObject): T =
        gameObject.components.mapNotNull { ref ->
            check(ref.fileID == 0)
            this[ref.pathID]
        }.single()

    internal fun transformOf(gameObject: GameObject) =
        transforms.componentOf(gameObject)

    internal fun cameraOf(gameObject: GameObject) =
        cameras.componentOf(gameObject)

    internal fun rigidbodyOf(gameObject: GameObject) =
        rigidbodies.componentOf(gameObject)

    internal fun ownerOf(transform: Transform) =
        gameObjects.resolve(transform.gameObject)

    internal fun childrenOf(parent: GameObject) =
        parent.transform.children.map { transforms.resolve(it).owner }

    internal fun parentOf(child: GameObject): GameObject? {
        val father = child.transform.father
        return if (father.isNull) null else transforms.resolve(father).owner
    }

    fun find(path: String) = roots.findPath(path)

    fun save(): ByteArray {
        val writer = AssetsFileWriter()
        file.write(writer)
        return writer.toByteArray()
    }
}

val Transform.owner: GameObject
    get() = scene.ownerOf(this)

val GameObject.transform: Transform
    get() = scene.transformOf(this)

val GameObject.rigidbody: Rigidbody
    get() = scene.rigidbodyOf(this)

val GameObject.camera: Camera
    get() = scene.cameraOf(this)

val GameObject.children: List<GameObject>
    get() = scene.childrenOf(this)

val GameObject.parent: GameObject?
    get() = scene.parentOf(this)

fun GameObject.find(path: String) = children.findPath(path)
