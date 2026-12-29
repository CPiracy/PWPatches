import com.squareup.kotlinpoet.FileSpec
import com.squareup.kotlinpoet.TypeSpec
import com.github.jpabscale.asset4j.io.AssetsFileWriter
import com.github.jpabscale.asset4j.ttmap.Ttmap
import com.github.jpabscale.asset4j.ttmap.TtmapResolver
import com.github.jpabscale.asset4j.ttmap.TtmapType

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

fun TtmapType.toKotlin(): TypeSpec =
    TypeSpec.classBuilder(nodes.first().type)
        .build()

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

        schemas.sortedBy { it.name }.forEach { schema ->
            val type = Ttmap.mapper.readValue(schema, TtmapType::class.java)

            resources.resolve(schema.nameWithoutExtension)
                .writeBytes(type.toByteArray(typeTreeVersion))

            file.addType(type.toKotlin())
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
