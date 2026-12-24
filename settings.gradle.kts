import java.util.Properties

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven {
            url = uri("https://jitpack.io")
            content {
                includeGroup("com.github.d4rken-org.porter-api")
                includeGroup("com.github.CSAbhiOnline")
                includeGroup("com.github.topjohnwu.libsu")
            }
        }
    }
}

rootProject.name = "Essentials"
include(":app")
include(":stub")
include(":island-sdk")
include(":island-bridge")
include(":island-sdk-compose")

val localProps = Properties().apply {
    val file = file("local.properties")
    if (file.isFile) file.inputStream().use(::load)
}

val islandDir: File = file(
    providers.gradleProperty("islandDir").orNull?.takeIf { it.isNotBlank() }
        ?: localProps.getProperty("island.dir")?.takeIf { it.isNotBlank() }
        ?: "../Island",
)

if (!File(islandDir, "island-core/build.gradle.kts").isFile) {
    throw GradleException(
        "Island directory '${islandDir.absolutePath}' has no island-core module. " +
            "Clone https://github.com/sameerasw/Island next to this repository, " +
            "or set 'island.dir=/path/to/Island' in local.properties (or -PislandDir=...).",
    )
}

include(":island-core")
project(":island-core").projectDir = File(islandDir, "island-core")
