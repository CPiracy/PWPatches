package local.pwrd.pwm.unity

import com.github.jpabscale.asset4j.io.AssetsFileReader
import com.github.jpabscale.asset4j.io.AssetsFileWriter
import com.github.jpabscale.asset4j.serializedfile.AssetFileInfo
import com.github.jpabscale.asset4j.serializedfile.AssetsFile
import com.github.jpabscale.asset4j.serializedfile.ContentReplacerFromBuffer
import com.github.jpabscale.asset4j.typetree.AssetClassID

class UnityScene(
    source: ByteArray,
    loadExternal: (String) -> ByteArray,
) {
    private val file = parseAssets(source)
    private val metadata = file.metadata
    private val externalFiles = metadata.externals.map { entry ->
        lazy { parseAssets(loadExternal(entry.pathName)) }
    }

    private var nextId = metadata.assetInfos.maxOf { it.pathId } + 1
    private val changes = mutableMapOf<Long, Field>()
    private val objectsByType = metadata.assetInfos.groupBy { it.typeId }
    private val behaviours by lazy {
        val names = mutableMapOf<Pair<Int, Long>, String>()

        objectsByType.getValue(AssetClassID.MonoBehaviour.id).groupBy { info ->
            val header = Templates.readBehaviourHeader(file.getObjectData(info.pathId))
            val script = MonoBehaviour(Record(this, info.pathId, header)).script

            if (script.isNull) return@groupBy null

            names.getOrPut(script.fileID to script.pathID) {
                val bytes = fileFor(script.fileID).getObjectData(script.pathID)
                val data = Templates.read(AssetClassID.MonoScript.name, bytes)
                val record = Record(this, script.pathID, data, script.fileID)

                MonoScript(record).className
            }
        }
    }

    private val gameObjects by lazyClass(AssetClassID.GameObject, ::GameObject)
    internal val index = ComponentIndex(this)
    private val roots
        get() = index.transform.values.filter { it.father.isNull }
            .map { it.owner }

    fun find(path: String) = roots.findPath(path)

    fun create(
        name: String,
        template: GameObject,
        parent: GameObject? = null,
    ): GameObject {
        check(parent == null || parent.scene === this)

        val source = template.transform
        val father = parent?.transform
        val node = gameObjects.copy(template)
        val transform = index.transform.copy(source)

        node.name = name
        node.components.clear()
        node.components.append(transform)

        transform.gameObject.pointTo(node)
        transform.children.clear()
        transform.father.pointTo(father)
        father?.children?.append(transform)

        return node
    }

    fun save(): ByteArray {
        changes.forEach { (id, data) ->
            val info = checkNotNull(metadata.getAssetInfo(id))
            info.replacer = ContentReplacerFromBuffer(data.writeToByteArray())
        }

        val writer = AssetsFileWriter()
        file.write(writer)
        return writer.toByteArray()
    }

    internal fun copyRecord(source: UnityObject): Record {
        check(source.scene === this && source.record.fileID == 0)

        val original = checkNotNull(metadata.getAssetInfo(source.id))
        val info = AssetFileInfo().apply {
            pathId = nextId++
            typeIdOrIndex = original.typeIdOrIndex
            typeId = original.typeId
        }

        val copy = Record(this, info.pathId, source.data.clone())
        metadata.addAssetInfo(info)
        markChanged(copy)
        return copy
    }

    internal fun markChanged(record: Record) {
        check(record.fileID == 0)
        changes[record.id] = record.data
    }

    internal fun ownerOf(transform: Transform) =
        gameObjects.resolve(transform.gameObject)

    internal fun childrenOf(parent: GameObject) =
        parent.transform.children.map { index.transform.resolve(it).owner }

    internal fun parentOf(child: GameObject): GameObject? {
        val father = child.transform.father
        return if (father.isNull) null else index.transform.resolve(father).owner
    }

    internal fun <T : UnityObject> lazyClass(
        type: AssetClassID,
        constructor: (Record) -> T,
    ) = lazy {
        objectsByType.getValue(type.id).readObjects(type.name, constructor)
    }

    internal inline fun <reified T : UnityObject> lazyBehaviour(
        noinline constructor: (Record) -> T,
    ) = lazy {
        val name = T::class.java.simpleName
        behaviours.getValue(name).readObjects(name, constructor)
    }

    private fun <T : UnityObject> List<AssetFileInfo>.readObjects(
        name: String,
        constructor: (Record) -> T,
    ): ObjectIndex<T> {
        val objects = associateTo(mutableMapOf()) { info ->
            val data = Templates.read(name, file.getObjectData(info.pathId))
            info.pathId to constructor(Record(this@UnityScene, info.pathId, data))
        }

        return ObjectIndex(objects, constructor)
    }

    private fun <T : UnityObject> Map<Long, T>.resolve(ref: PPtr<T>): T {
        check(ref.fileID == 0)
        return getValue(ref.pathID)
    }

    private fun fileFor(fileID: Int): AssetsFile =
        if (fileID == 0) file else externalFiles[fileID - 1].value
}

val Transform.owner: GameObject
    get() = scene.ownerOf(this)

val GameObject.children: List<GameObject>
    get() = scene.childrenOf(this)

val GameObject.parent: GameObject?
    get() = scene.parentOf(this)

fun GameObject.find(path: String) = children.findPath(path)

internal fun <T : UnityObject> GameObject.componentIn(index: Map<Long, T>): T =
    components.mapNotNull { ref ->
        check(ref.fileID == 0)
        index[ref.pathID]
    }.single()

internal fun <T : UnityObject> GameObject.copyComponent(
    source: T,
    index: ObjectIndex<T>,
    owner: (T) -> PPtr<GameObject>,
): T {
    check(components.none { it.fileID == 0 && it.pathID in index })

    val copy = index.copy(source)
    owner(copy).pointTo(this)
    components.append(copy)

    return copy
}

private val PPtr<*>.isNull: Boolean
    get() = fileID == 0 && pathID == 0L

private fun List<GameObject>.findPath(path: String): GameObject {
    var current: GameObject? = null

    for (name in path.split('/')) {
        current = (current?.children ?: this).single { it.name == name }
    }

    return checkNotNull(current)
}

private fun parseAssets(source: ByteArray) = AssetsFile().apply {
    read(AssetsFileReader(source))
}
