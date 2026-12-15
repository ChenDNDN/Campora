import java.nio.file.Files
import java.security.MessageDigest
import java.util.zip.ZipInputStream

pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS); repositories { google(); mavenCentral() } }
rootProject.name = "Campora"
include(":app")
if(providers.gradleProperty("campusBenchmark").orNull=="true") include(":macrobenchmark")

val glasmioSource = file("third_party/glasmio")
check(glasmioSource.resolve("settings.gradle.kts").isFile) {
    "Initialize Glasmio: git submodule update --init --recursive"
}
// Build from the pinned tree, leaving the upstream checkout and any local edits untouched.
// A new revision or patch gets a fresh directory, shared by sync, Debug and Release.
fun prepareGlassBuild(source: File): File {
    val patch = file("gradle/glasmio-clear-tabs.patch")
    val revision = providers.exec {
        workingDir(source)
        commandLine("git", "rev-parse", "HEAD")
    }.standardOutput.asText.get().trim()
    val hash = MessageDigest.getInstance("SHA-256")
    hash.update(revision.toByteArray())
    val key = hash.digest(patch.readBytes()).take(10).joinToString("") { "%02x".format(it) }
    val cache = file(".gradle/glass").apply { mkdirs() }
    val target = cache.resolve(key)
    if (target.isDirectory) return target

    val stage = Files.createTempDirectory(cache.toPath(), "src-").toFile()
    try {
        val archive = stage.resolve("upstream.zip")
        providers.exec {
            workingDir(source)
            commandLine("git", "-c", "core.autocrlf=false", "archive", "--format=zip",
                "--output=${archive.absolutePath}", revision, "--",
                "build.gradle.kts", "settings.gradle.kts", "gradle.properties", "gradle",
                "glasmio-core", "glasmio-glass", "glasmio-icons", "glasmio-ui", "glasmio-scaffold",
                "glasmio-preference", "sample/build.gradle.kts", "scripts", "licenses", "LICENSE", "THIRD_PARTY_NOTICES.md")
        }.result.get().assertNormalExitValue()
        ZipInputStream(archive.inputStream().buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.isDirectory) continue
                val output = stage.resolve(entry.name).normalize()
                check(output.startsWith(stage)) { "Unexpected Glasmio archive path" }
                output.parentFile.mkdirs()
                output.outputStream().use { zip.copyTo(it) }
            }
        }
        archive.delete()
        providers.exec {
            workingDir(rootDir)
            commandLine("git", "apply", "--directory=${stage.relativeTo(rootDir).invariantSeparatorsPath}",
                "--whitespace=error", patch.absolutePath)
        }.result.get().assertNormalExitValue()
        check(stage.renameTo(target) || target.isDirectory) { "Could not prepare Glasmio sources" }
    } finally {
        stage.deleteRecursively()
    }
    return target
}

includeBuild(prepareGlassBuild(glasmioSource)) {
    name = "glasmio"
    dependencySubstitution {
        listOf("core", "glass", "ui", "scaffold", "preference", "icons").forEach { name ->
            substitute(module("io.github.neoruaa.glasmio:glasmio-$name")).using(project(":glasmio-$name"))
        }
    }
}
