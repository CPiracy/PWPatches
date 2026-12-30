package local.pwrd.pwm.unity

import com.github.jpabscale.asset4j.io.AssetsFileReader
import com.github.jpabscale.asset4j.io.AssetsFileWriter
import com.github.jpabscale.asset4j.serializedfile.AssetsFile
import com.github.jpabscale.asset4j.serializedfile.AssetFileInfo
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

private fun parseAssets(source: ByteArray) = AssetsFile().apply {
    read(AssetsFileReader(source))
}

class UnityScene(
    source: ByteArray,
    loadExternal: (String) -> ByteArray,
) {
    private val file = parseAssets(source)
    private val metadata = file.metadata
    private val objectsByType = metadata.assetInfos.groupBy { it.typeId }
    private val externalFiles = metadata.externals.map { entry ->
        lazy { parseAssets(loadExternal(entry.pathName)) }
    }

    private val gameObjects by lazyClass(AssetClassID.GameObject, ::GameObject)
    private val transforms by lazyClass(AssetClassID.Transform, ::Transform)
    private val rigidbodies by lazyClass(AssetClassID.Rigidbody, ::Rigidbody)
    private val cameras by lazyClass(AssetClassID.Camera, ::Camera)

    private val roots
        get() = transforms.values.filter { it.father.isNull }
            .map { it.owner }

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

    private val labels by lazyBehaviour(::UILabel)
    private val sprites by lazyBehaviour(::UISprite)
    private val panels by lazyBehaviour(::UIPanel)
    private val textures by lazyBehaviour(::UITexture)
    private val anchors by lazyBehaviour(::UIAnchor)
    private val uiRoots by lazyBehaviour(::UIRoot)

    private fun <T : UnityObject> Map<Long, T>.resolve(ref: PPtr<T>): T {
        check(ref.fileID == 0)
        return getValue(ref.pathID)
    }

    private fun <T : UnityObject> List<AssetFileInfo>.readObjects(
        name: String,
        constructor: (Record) -> T,
    ) = associate { info ->
        val data = Templates.read(name, file.getObjectData(info.pathId))
        info.pathId to constructor(Record(this@UnityScene, info.pathId, data))
    }

    private fun <T : UnityObject> lazyClass(
        type: AssetClassID,
        constructor: (Record) -> T,
    ) = lazy {
        objectsByType.getValue(type.id).readObjects(type.name, constructor)
    }

    private inline fun <reified T : UnityObject> lazyBehaviour(
        noinline constructor: (Record) -> T,
    ) = lazy {
        val name = T::class.java.simpleName
        behaviours.getValue(name).readObjects(name, constructor)
    }

    private fun fileFor(fileID: Int): AssetsFile =
        if (fileID == 0) file else externalFiles[fileID - 1].value

    private fun <T : UnityObject> Map<Long, T>.componentOf(gameObject: GameObject): T =
        gameObject.components.mapNotNull { ref ->
            check(ref.fileID == 0)
            this[ref.pathID]
        }.single()

    internal fun transformOf(gameObject: GameObject) =
        transforms.componentOf(gameObject)

    internal fun rigidbodyOf(gameObject: GameObject) =
        rigidbodies.componentOf(gameObject)

    internal fun cameraOf(gameObject: GameObject) =
        cameras.componentOf(gameObject)

    internal fun labelOf(gameObject: GameObject) =
        labels.componentOf(gameObject)

    internal fun spriteOf(gameObject: GameObject) =
        sprites.componentOf(gameObject)

    internal fun panelOf(gameObject: GameObject) =
        panels.componentOf(gameObject)

    internal fun textureOf(gameObject: GameObject) =
        textures.componentOf(gameObject)

    internal fun anchorOf(gameObject: GameObject) =
        anchors.componentOf(gameObject)

    internal fun uiRootOf(gameObject: GameObject) =
        uiRoots.componentOf(gameObject)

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

val GameObject.label: UILabel
    get() = scene.labelOf(this)

val GameObject.sprite: UISprite
    get() = scene.spriteOf(this)

val GameObject.panel: UIPanel
    get() = scene.panelOf(this)

val GameObject.texture: UITexture
    get() = scene.textureOf(this)

val GameObject.anchor: UIAnchor
    get() = scene.anchorOf(this)

val GameObject.uiRoot: UIRoot
    get() = scene.uiRootOf(this)

val GameObject.children: List<GameObject>
    get() = scene.childrenOf(this)

val GameObject.parent: GameObject?
    get() = scene.parentOf(this)

fun GameObject.find(path: String) = children.findPath(path)
