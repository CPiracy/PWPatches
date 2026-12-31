import com.squareup.kotlinpoet.asClassName
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.FileSpec
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.TypeName
import com.squareup.kotlinpoet.TypeSpec
import com.squareup.kotlinpoet.TypeVariableName
import com.github.jpabscale.asset4j.io.AssetsFileWriter
import com.github.jpabscale.asset4j.ttmap.Ttmap
import com.github.jpabscale.asset4j.ttmap.TtmapResolver
import com.github.jpabscale.asset4j.ttmap.TtmapType
import com.github.jpabscale.asset4j.ttmap.TypeTreeNodeInline

buildscript {
    repositories {
        mavenCentral()
        maven("https://jitpack.io") {
            content { includeGroup("com.github.jpabscale") }
        }
    }

    dependencies {
        classpath(libs.kotlinpoet)
        classpath(libs.asset4j)
    }
}

plugins {
    kotlin("jvm")
}

val patches = evaluationDependsOn(":patches")

java {
    sourceCompatibility = patches.java.targetCompatibility
}

kotlin {
    compilerOptions {
        jvmTarget.set(patches.kotlin.compilerOptions.jvmTarget)
    }
}

val asset4jSources = configurations.create("asset4jSources")

dependencies {
    asset4jSources(libs.asset4j) {
        isTransitive = false
        artifact { classifier = "sources" }
    }
}

val extractAsset4j = tasks.register<Sync>("extractAsset4j") {
    from({ zipTree(asset4jSources.singleFile) })

    include(
        "**/io/**",
        "**/serializedfile/**",
        "**/typetree/**",
        "**/value/**",
    )
    exclude("**/ValueFieldJson.kt")

    into(layout.buildDirectory.dir("generated/asset4j"))
}

val unityPackage = "${patches.group}.${project.name}"

val unitySchemas = fileTree("src/main/resources/types") {
    include("*.json")
}

val objectTypes by lazy {
    unitySchemas.associate {
        it.nameWithoutExtension to ClassName(unityPackage, it.nameWithoutExtension)
    }
}

val scalarTypes = mapOf(
    "string" to (String::class to "string"),
    "int" to (Int::class to "int"),
    "float" to (Float::class to "float"),
    "bool" to (Boolean::class to "bool"),
    "UInt8" to (Byte::class to "byte"),
    "UInt16" to (Int::class to "ushort"),
    "unsigned int" to (Long::class to "uint"),
    "SInt64" to (Long::class to "long"),
)

val valueTypes = setOf(
    "Vector2", "Vector2f", "Vector3f", "Vector4",
    "Quaternionf", "Color", "ColorRGBA",
    "Rect", "Rectf", "BitField", "AnchorPoint",
)

val memberPrefix = Regex("^m_|^m(?=[A-Z])")
val unprefixedFieldPrefix = "plain"

fun String.toPropertyName(): String {
    val name = replace(memberPrefix, "")
        .split(' ')
        .joinToString("") { it.replaceFirstChar(Char::uppercase) }

    return if (name.all(Char::isUpperCase)) name.lowercase()
    else name.replaceFirstChar(Char::lowercase)
}

fun TtmapType.childrenOf(index: Int): List<TypeTreeNodeInline> {
    val level = nodes[index].level

    return nodes.asSequence()
        .drop(index + 1)
        .takeWhile { it.level > level }
        .filter { it.level == level + 1 }
        .toList()
}

fun TtmapType.arrayElement(field: TypeTreeNodeInline): TypeTreeNodeInline? {
    val array = childrenOf(nodes.indexOf(field))
        .singleOrNull { it.type == "Array" } ?: return null

    return childrenOf(nodes.indexOf(array)).singleOrNull {
        it.name == "data" && it.type == field.type && childrenOf(nodes.indexOf(it)).isNotEmpty()
    }
}

val TypeTreeNodeInline.className: String
    get() = if (referenceType != null) "PPtr" else type

val TypeTreeNodeInline.referenceType: String?
    get() = type.takeIf { it.startsWith("PPtr<") && it.endsWith(">") }
        ?.removeSurrounding("PPtr<", ">")
        ?.removePrefix("$")

fun TypeTreeNodeInline.valueType(): TypeName? {
    referenceType?.let { target ->
        val argument = objectTypes[target] ?: ClassName(unityPackage, "UnityObject")

        return ClassName(unityPackage, "PPtr").parameterizedBy(argument)
    }

    return if (type in valueTypes) ClassName(unityPackage, type) else null
}

fun TypeTreeNodeInline.valueList(): PropertySpec {
    val item = ClassName(unityPackage, type)
    val entries = Sequence::class.asClassName().parameterizedBy(item)

    return PropertySpec.builder(name.toPropertyName(), entries)
        .getter(
            FunSpec.getterBuilder()
                .addStatement(
                    "return data[%S].children.asSequence().map { %T(record, it) }",
                    "$name.Array", item,
                )
                .build()
        )
        .build()
}

fun TypeTreeNodeInline.referenceList(): PropertySpec? {
    val (property, target, item) = when (name) {
        "m_Children" -> Triple("children", "Transform", "it")
        "m_Component" -> Triple("components", "UnityObject", "it[\"component\"]")
        else -> return null
    }

    val listType = ClassName(unityPackage, "ReferenceList")
        .parameterizedBy(ClassName(unityPackage, target))

    return PropertySpec.builder(property, listType)
        .delegate("lazy { %T(record, data[%S]) { %L } }", listType, "$name.Array", item)
        .build()
}

fun TypeTreeNodeInline.mapEntries(): PropertySpec {
    val field = ClassName(unityPackage, "Field")
    val pair = Pair::class.asClassName().parameterizedBy(field, field)
    val entries = Sequence::class.asClassName().parameterizedBy(pair)

    return PropertySpec.builder(name.toPropertyName(), entries)
        .addModifiers(KModifier.INTERNAL)
        .getter(
            FunSpec.getterBuilder()
                .addStatement(
                    "return data[%S].children.asSequence().map { it[%S] to it[%S] }",
                    "$name.Array", "first", "second",
                )
                .build()
        )
        .build()
}

fun TypeTreeNodeInline.hash128(): PropertySpec {
    val hash = ClassName("com.github.jpabscale.asset4j.io", "Hash128")

    return PropertySpec.builder(name.toPropertyName(), hash)
        .addModifiers(KModifier.INTERNAL)
        .getter(
            FunSpec.getterBuilder()
                .addStatement("return %T(data[%S].writeToByteArray())", hash, name)
                .build()
        )
        .build()
}

fun TypeTreeNodeInline.toProperty(): PropertySpec? {
    if (type == "vector") return referenceList()
    if (type == "map") return mapEntries()
    if (type == "Hash128") return hash128()

    valueType()?.let { valueType ->
        return PropertySpec.builder(name.toPropertyName(), valueType)
            .delegate("lazy { %T(record, data[%S]) }", valueType, name)
            .build()
    }

    val (propertyType, delegate) = scalarTypes[type] ?: return null

    return PropertySpec.builder(name.toPropertyName(), propertyType)
        .mutable()
        .delegate("%L(%S)", delegate, name)
        .build()
}

fun TtmapType.propertiesOf(index: Int): List<PropertySpec> {
    val fields = childrenOf(index)
    val members = fields.filter { memberPrefix.containsMatchIn(it.name) }
        .map { it.name.toPropertyName() }
        .toSet()

    return fields.mapNotNull { field ->
        val property = if (arrayElement(field) != null) {
            field.valueList()
        } else {
            field.toProperty() ?: return@mapNotNull null
        }

        if (!memberPrefix.containsMatchIn(field.name) && property.name in members) {
            val name = unprefixedFieldPrefix + property.name.replaceFirstChar(Char::uppercase)
            property.toBuilder(name).build()
        } else property
    }
}

fun TtmapType.toKotlin(index: Int = 0): TypeSpec {
    val node = nodes[index]
    val nested = index != 0
    val unityObject = ClassName(unityPackage, "UnityObject")

    val constructor = FunSpec.constructorBuilder()
        .addModifiers(KModifier.INTERNAL)
        .addParameter("record", ClassName(unityPackage, "Record"))

    val type = TypeSpec.classBuilder(node.className)
        .superclass(if (nested) ClassName(unityPackage, "UnityValue") else unityObject)
        .addSuperclassConstructorParameter("record")

    if (nested) {
        constructor.addParameter("data", ClassName(unityPackage, "Field"))
        type.addSuperclassConstructorParameter("data")
    }

    if (node.referenceType != null) {
        type.addTypeVariable(TypeVariableName("T", unityObject))
    }

    return type
        .primaryConstructor(constructor.build())
        .addProperties(propertiesOf(index))
        .build()
}

fun TtmapType.toByteArray(version: Long): ByteArray {
    val blob = checkNotNull(TtmapResolver.toBlob(this))
    val writer = AssetsFileWriter()

    blob.write(writer, version)
    return writer.toByteArray()
}

fun TtmapType.addComponent(index: TypeSpec.Builder, file: FileSpec.Builder) {
    val type = nodes.first().className
    val fields = childrenOf(0)

    if (type == "MonoBehaviour" || fields.none { it.name == "m_GameObject" }) return

    val target = objectTypes.getValue(type)
    val name = type.removePrefix("UI").toPropertyName()
    val indexType = ClassName(unityPackage, "ObjectIndex").parameterizedBy(target)
    val property = PropertySpec.builder(name, indexType)

    if (fields.any { it.name == "m_Script" }) {
        property.delegate("scene.lazyBehaviour(::%T)", target)
    } else {
        val ids = ClassName("com.github.jpabscale.asset4j.typetree", "AssetClassID")
        property.delegate("scene.lazyClass(%T.%N, ::%T)", ids, type, target)
    }

    index.addProperty(property.build())

    file.addProperty(
        PropertySpec.builder(name, target)
            .receiver(objectTypes.getValue("GameObject"))
            .getter(
                FunSpec.getterBuilder()
                    .addStatement("return componentIn(scene.index.%N)", name)
                    .build()
            )
            .build()
    )

    if (type == "Transform") return

    file.addFunction(
        FunSpec.builder("copy")
            .receiver(objectTypes.getValue("GameObject"))
            .addParameter("source", target)
            .returns(target)
            .addStatement(
                "return copyComponent(source, scene.index.%N) { it.gameObject }",
                name,
            )
            .build()
    )
}

val generateUnityTypes = tasks.register("generateUnityTypes") {
    val typeTreeVersion = 23L
    inputs.property("typeTreeVersion", typeTreeVersion)
    inputs.property("unityPackage", unityPackage)
    inputs.files(unitySchemas).withPathSensitivity(PathSensitivity.RELATIVE)

    val output = layout.buildDirectory.dir("generated/unity")
    outputs.dir(output)

    doLast {
        val root = output.get().asFile
        val sources = root.resolve("kotlin")
        val resources = root.resolve("resources/types")

        resources.mkdirs()

        val file = FileSpec.builder(unityPackage, "UnityTypes")
        val generated = mutableSetOf<String>()
        val components = TypeSpec.classBuilder("ComponentIndex")
            .addModifiers(KModifier.INTERNAL)
            .primaryConstructor(
                FunSpec.constructorBuilder()
                    .addParameter("scene", ClassName(unityPackage, "UnityScene"))
                    .build()
            )

        unitySchemas.sortedBy { it.name }.forEach { schema ->
            val type = Ttmap.mapper.readValue(schema, TtmapType::class.java)

            resources.resolve(schema.nameWithoutExtension)
                .writeBytes(type.toByteArray(typeTreeVersion))

            file.addType(type.toKotlin())
            type.addComponent(components, file)
            type.childrenOf(0).mapNotNull { field ->
                type.arrayElement(field) ?: field.takeIf {
                    it.type in valueTypes || it.referenceType != null
                }
            }.forEach { node ->
                if (generated.add(node.className)) {
                    file.addType(type.toKotlin(type.nodes.indexOf(node)))
                }
            }
        }

        file.addType(components.build()).build().writeTo(sources)
    }
}

kotlin.sourceSets.main {
    kotlin.srcDir(extractAsset4j)
    kotlin.srcDir(generateUnityTypes.map {
        it.outputs.files.singleFile.resolve("kotlin")
    })
}

tasks.processResources {
    exclude("types/*.json")
    from(generateUnityTypes.map { it.outputs.files.singleFile.resolve("resources") })
}
