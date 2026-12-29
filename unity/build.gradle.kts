import com.squareup.kotlinpoet.FileSpec
import com.squareup.kotlinpoet.TypeSpec
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.PropertySpec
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

val scalarTypes = mapOf(
    "string" to (String::class to "string"),
    "int" to (Int::class to "int"),
    "float" to (Float::class to "float"),
    "bool" to (Boolean::class to "bool"),
    "UInt8" to (Byte::class to "byte"),
    "UInt16" to (Int::class to "ushort"),
    "unsigned int" to (Long::class to "uint"),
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

fun TypeTreeNodeInline.toProperty(packageName: String): PropertySpec? {
    if (type in valueTypes) {
        val valueType = ClassName(packageName, type)
        return PropertySpec.builder(name.toPropertyName(), valueType)
            .delegate("lazy { %T(record, data[%S]) }", valueType, name)
            .build()
    }

    val (propertyType, delegate) = scalarTypes[type]
        ?: return null

    return PropertySpec.builder(name.toPropertyName(), propertyType)
        .mutable()
        .delegate("%L(%S)", delegate, name)
        .build()
}

fun TtmapType.toKotlin(packageName: String, index: Int = 0): TypeSpec {
    val record = ClassName(packageName, "Record")
    val field = ClassName(packageName, "Field")
    val nested = index != 0

    val constructor = FunSpec.constructorBuilder()
        .addModifiers(KModifier.INTERNAL)
        .addParameter("record", record)

    val type = TypeSpec.classBuilder(nodes[index].type)
        .addSuperclassConstructorParameter("record")

    if (nested) {
        constructor.addParameter("data", field)
        type.superclass(ClassName(packageName, "UnityValue"))
            .addSuperclassConstructorParameter("data")
    } else {
        type.superclass(ClassName(packageName, "UnityObject"))
    }

    return type
        .primaryConstructor(constructor.build())
        .addProperties(
            childrenOf(index).mapNotNull { it.toProperty(packageName) }
        )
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

    val packageName = "${patches.group}.${project.name}"
    inputs.property("packageName", packageName)

    val schemas = fileTree("src/main/resources/types") {
        include("*.json")
    }
    inputs.files(schemas).withPathSensitivity(PathSensitivity.RELATIVE)

    val output = layout.buildDirectory.dir("generated/unity")
    outputs.dir(output)

    doLast {
        val root = output.get().asFile
        val sources = root.resolve("kotlin")
        val resources = root.resolve("resources/types")

        resources.mkdirs()

        val file = FileSpec.builder(packageName, "UnityTypes")
        val generated = mutableSetOf<String>()

        schemas.sortedBy { it.name }.forEach { schema ->
            val type = Ttmap.mapper.readValue(schema, TtmapType::class.java)

            resources.resolve(schema.nameWithoutExtension)
                .writeBytes(type.toByteArray(typeTreeVersion))

            file.addType(type.toKotlin(packageName))
            type.nodes.forEachIndexed { index, node ->
                if (node.level == 1 && node.type in valueTypes && generated.add(node.type)) {
                    file.addType(type.toKotlin(packageName, index))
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
