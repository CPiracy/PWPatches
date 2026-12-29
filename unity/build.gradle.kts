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

kotlin.sourceSets.main {
    kotlin.srcDir(extractAsset4j)
}

tasks.processResources {
    val typeTreeVersion = 23L
    val schemas = fileTree("src/main/resources/types") {
        include("*.json")
    }

    inputs.property("typeTreeVersion", typeTreeVersion)
    inputs.files(schemas).withPathSensitivity(PathSensitivity.RELATIVE)
    exclude("types/*.json")

    doLast {
        val dir = destinationDir.resolve("types")
        dir.mkdirs()

        schemas.forEach { schema ->
            val type = Ttmap.mapper.readValue(schema, TtmapType::class.java)
            val blob = checkNotNull(TtmapResolver.toBlob(type))

            val writer = AssetsFileWriter()
            blob.write(writer, typeTreeVersion)

            dir.resolve(schema.nameWithoutExtension)
                .writeBytes(writer.toByteArray())
        }
    }
}
