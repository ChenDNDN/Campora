pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS); repositories { google(); mavenCentral() } }
rootProject.name = "Campora"
include(":app")
if(providers.gradleProperty("campusBenchmark").orNull=="true") include(":macrobenchmark")

val glasmioSource = file("third_party/glasmio")
check(glasmioSource.resolve("settings.gradle.kts").isFile) {
    "Initialize Glasmio: git submodule update --init --recursive"
}
// Stage the UI sources outside the pinned submodule. All other modules
// still build from their original directories, including the native renderer.
val staged = file(".gradle/campora-glasmio")
fun stageText(path: String, value: String) {
    val output = staged.resolve(path)
    if (!output.isFile || output.readText() != value) {
        output.parentFile.mkdirs()
        output.writeText(value)
    }
}
fun copyInput(path: String) = stageText(path, glasmioSource.resolve(path).readText())
listOf("build.gradle.kts", "gradle.properties", "LICENSE", "THIRD_PARTY_NOTICES.md",
    "licenses/Apache-2.0.txt", "scripts/package_sfcompose.py", "scripts/generate_sf_symbol_catalog.py",
    "glasmio-ui/build.gradle.kts").forEach { copyInput(it) }

stageText("settings.gradle.kts", glasmioSource.resolve("settings.gradle.kts").readText() + """
    |rootProject.children.filterNot { it.name == "glasmio-ui" }.forEach {
    |    it.projectDir = file("../../third_party/glasmio").resolve(it.name)
    |}
    |""".trimMargin().let { "\n" + it + "\n" })

val uiRoot = "glasmio-ui/src/main"
val bar = "$uiRoot/java/io/github/neoruaa/glasmio/ui/GlassBottomBar.kt"
val uiFiles = glasmioSource.resolve(uiRoot).walkTopDown().filter { it.isFile }
    .associateBy { it.relativeTo(glasmioSource).invariantSeparatorsPath }
staged.resolve(uiRoot).walkTopDown().filter { it.isFile }.forEach { output ->
    if (output.relativeTo(staged).invariantSeparatorsPath !in uiFiles) output.delete()
}
uiFiles.forEach { (path, source) ->
    if (path != bar) {
        val output = staged.resolve(path)
        if (!output.isFile || !output.readBytes().contentEquals(source.readBytes())) {
            source.copyTo(output, overwrite = true)
        }
    }
}

// Reapply a reviewed unified diff only when an input changes. Fail the build
// on upstream conflicts instead of silently falling back to stock tinted icons.
val patchPath = "gradle/glasmio-tab-icons.patch"
val patchText = file(patchPath).readText().replace("\r\n", "\n")
val original = uiFiles.getValue(bar).readText().replace("\r\n", "\n")
val stamp = staged.resolve("tab-icons.inputs")
val inputs = original + patchText
if (!staged.resolve(bar).isFile || !stamp.isFile || stamp.readText() != inputs) {
    stamp.delete()
    stageText(bar, original)
    stageText("icons.patch", patchText)
    providers.exec {
        workingDir(settingsDir)
        commandLine("git", "apply", "--no-index", "--directory=.gradle/campora-glasmio",
            ".gradle/campora-glasmio/icons.patch")
    }.result.get().assertNormalExitValue()
    check(staged.resolve(bar).readText().contains("val LocalNavigationLensIcon"))
    stageText("tab-icons.inputs", inputs)
}

includeBuild(staged) {
    dependencySubstitution {
        listOf("core", "glass", "ui", "scaffold", "preference", "icons").forEach { name ->
            substitute(module("io.github.neoruaa.glasmio:glasmio-$name")).using(project(":glasmio-$name"))
        }
    }
}
