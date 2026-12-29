import com.squareup.kotlinpoet.FileSpec
import com.squareup.kotlinpoet.TypeSpec
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.TypeName
import com.squareup.kotlinpoet.TypeVariableName
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy
import com.squareup.kotlinpoet.LIST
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
    "Rect", "Rectf", "BitField",
)

fun String.toPropertyName(): String {
    val name = replace(Regex("^m_|^m(?=[A-Z])"), "")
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

fun TypeTreeNodeInline.referenceList(): PropertySpec? {
    val (property, target, item) = when (name) {
        "m_Children" -> Triple("children", "Transform", "it")
        "m_Component" -> Triple("components", "UnityObject", "it[\"component\"]")
        else -> return null
    }

    val pointer = ClassName(unityPackage, "PPtr")
        .parameterizedBy(ClassName(unityPackage, target))

    val getter = FunSpec.getterBuilder()
        .addStatement(
            "return data[%S].children.map { %T(record, %L) }",
            "$name.Array",
            pointer,
            item,
        )
        .build()

    return PropertySpec.builder(property, LIST.parameterizedBy(pointer))
        .getter(getter)
        .build()
}

fun TypeTreeNodeInline.toProperty(): PropertySpec? {
    if (type == "vector") return referenceList()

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
        .addProperties(childrenOf(index).mapNotNull(TypeTreeNodeInline::toProperty))
        .build()
}

fun TtmapType.toByteArray(version: Long): ByteArray {
    val blob = checkNotNull(TtmapResolver.toBlob(this))
    val writer = AssetsFileWriter()

    blob.write(writer, version)
    return writer.toByteArray()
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

        unitySchemas.sortedBy { it.name }.forEach { schema ->
            val type = Ttmap.mapper.readValue(schema, TtmapType::class.java)

            resources.resolve(schema.nameWithoutExtension)
                .writeBytes(type.toByteArray(typeTreeVersion))

            file.addType(type.toKotlin())
            type.nodes.forEachIndexed { index, node ->
                val supported = node.type in valueTypes || node.referenceType != null
                if (node.level == 1 && supported && generated.add(node.className)) {
                    file.addType(type.toKotlin(index))
                }
            }
        }

        file.build().writeTo(sources)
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
