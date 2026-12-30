package local.pwrd.pwm.unity

import com.github.jpabscale.asset4j.io.AssetsFileReader
import com.github.jpabscale.asset4j.io.AssetsFileWriter
import com.github.jpabscale.asset4j.io.Hash128
import com.github.jpabscale.asset4j.serializedfile.AssetFileInfo
import com.github.jpabscale.asset4j.serializedfile.AssetPPtr
import com.github.jpabscale.asset4j.serializedfile.AssetsFile
import com.github.jpabscale.asset4j.serializedfile.ContentReplacerFromBuffer
import com.github.jpabscale.asset4j.typetree.AssetClassID
import com.github.jpabscale.asset4j.typetree.TypeTreeType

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
    private val scriptHashes by lazy {
        val managers = parseAssets(loadExternal("globalgamemanagers"))
        val type = AssetClassID.MonoManager
        val info = managers.metadata.assetInfos.single { it.typeId == type.id }
        val data = Templates.read(type.name, managers.getObjectData(info.pathId))
        val manager = MonoManager(Record(this, info.pathId, data))

        manager.scriptHashes.map { (id, hash) ->
            id.writeToByteArray() to hash.writeToByteArray()
        }.toList()
    }
    private val scripts by lazy {
        metadata.scriptTypes.asSequence()
            .map { it.fileId }
            .distinct()
            .flatMap { fileID ->
                fileFor(fileID).metadata.assetInfos.asSequence()
                    .filter { it.typeId == AssetClassID.MonoScript.id }
                    .map { readScript(fileID, it.pathId) }
            }
            .groupBy({ it.className }, { it.record.fileID to it.id })
    }
    private val behaviours by lazy {
        val names = mutableMapOf<Pair<Int, Long>, String>()

        objectsByType.getValue(AssetClassID.MonoBehaviour.id).groupBy { info ->
            val header = Templates.readBehaviourHeader(file.getObjectData(info.pathId))
            val script = MonoBehaviour(Record(this, info.pathId, header)).script

            if (script.isNull) return@groupBy null

            names.getOrPut(script.fileID to script.pathID) {
                readScript(script.fileID, script.pathID).className
            }
        }
    }
    internal val atlases by lazy {
        index.sprite.values.asSequence()
            .map { it.atlas }
            .filterNot { it.isNull }
            .distinctBy { it.fileID to it.pathID }
            .map { ref ->
                val bytes = fileFor(ref.fileID).getObjectData(ref.pathID)
                val data = Templates.read(UIAtlas::class.java.simpleName, bytes)
                UIAtlas(Record(this, ref.pathID, data, ref.fileID))
            }
            .toList()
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

    internal inline fun <reified T : UnityObject> addScript(
        owner: GameObject,
        objects: ObjectIndex<T>,
    ): T {
        check(owner.components.none { it.fileID == 0 && it.pathID in objects })

        val name = T::class.java.simpleName
        val data = Templates.create(name)
        val script = findScript(name)

        val info = AssetFileInfo().apply {
            typeIdOrIndex = registerScript(script)
            typeId = AssetClassID.MonoBehaviour.id
            pathId = nextId++
        }

        metadata.addAssetInfo(info)

        val record = Record(this, info.pathId, data)
        val header = MonoBehaviour(record)

        header.gameObject.pointTo(owner)
        header.enabled = 1
        header.script.pointTo(script)

        val component = objects.add(record)
        owner.components.append(component)

        return component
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
        behaviours[name].orEmpty().readObjects(name, constructor)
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

    private fun registerScript(script: MonoScript): Int {
        val type = AssetClassID.MonoBehaviour.id
        val reference = AssetPPtr(script.record.fileID, script.id)
        val index = metadata.scriptTypes.indexOf(reference)

        if (index >= 0) {
            val existing = metadata.findTypeTreeTypeIndexById(type, index)
            if (existing >= 0) return existing
        }

        val hash = script.propertiesHash
        val (id, _) = scriptHashes.single { it.second.contentEquals(hash.data) }

        if (index < 0) metadata.scriptTypes.add(reference)

        metadata.typeTreeTypes.add(
            TypeTreeType().apply {
                typeId = type
                scriptTypeIndex = if (index >= 0) index else metadata.scriptTypes.lastIndex
                scriptIdHash = Hash128(id)
                typeHash = hash
            }
        )

        return metadata.typeTreeTypes.lastIndex
    }

    private fun findScript(name: String): MonoScript {
        val (fileID, pathID) = scripts.getValue(name).single()
        return readScript(fileID, pathID)
    }

    private fun readScript(fileID: Int, pathID: Long): MonoScript {
        val bytes = fileFor(fileID).getObjectData(pathID)
        val data = Templates.read(AssetClassID.MonoScript.name, bytes)
        return MonoScript(Record(this, pathID, data, fileID))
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

fun UISprite.useSprite(name: String) {
    val matches = scene.atlases.filter { candidate ->
        candidate.sprites.any { it.name == name }
    }

    if (matches.none { it.id == atlas.pathID && it.record.fileID == atlas.fileID }) {
        atlas.pointTo(matches.single())
    }

    spriteName = name
}

inline fun <reified T : UnityObject> GameObject.add(): T =
    addScript(T::class.java) as T

@PublishedApi
internal fun GameObject.addScript(type: Class<out UnityObject>): UnityObject =
    when (type) {
        UIButtonActivate::class.java -> scene.addScript(this, scene.index.buttonActivate)
        DontDestroyOnLoad::class.java -> scene.addScript(this, scene.index.dontDestroyOnLoad)
        else -> error("Unsupported script: ${type.name}")
    }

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
