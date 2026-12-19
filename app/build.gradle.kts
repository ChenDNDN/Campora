plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "cn.campora.app"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    defaultConfig {
        applicationId = "cn.campora.app"
        minSdk = 31
        targetSdk = 36
        versionCode = 123
        versionName = "1.3.29"
        val apiBaseUrl=System.getenv("CAMPORA_API_BASE_URL").orEmpty().trim().trimEnd('/').ifBlank { "https://api.campora.cn" }
        require(apiBaseUrl.startsWith("https://") && apiBaseUrl.length in 10..256) { "Invalid CAMPORA_API_BASE_URL" }
        buildConfigField("String", "CAMPORA_API_BASE_URL", "\"$apiBaseUrl\"")
        val casHost=System.getenv("CAMPUS_CAS_HOST").orEmpty().trim().lowercase().ifBlank { "campora.invalid" }
        require(casHost.matches(Regex("[a-z0-9][a-z0-9.-]{1,251}[a-z0-9]"))) { "Invalid CAMPUS_CAS_HOST" }
        manifestPlaceholders["campusCasHost"] = casHost
        val cloudId=System.getenv("CAMPUS_UCLOUD_CLIENT_ID").orEmpty().trim()
        val cloudSecret=System.getenv("CAMPUS_UCLOUD_CLIENT_SECRET").orEmpty().trim()
        require(cloudId.matches(Regex("[A-Za-z0-9_.-]*")) && cloudSecret.matches(Regex("[A-Za-z0-9_.~-]*"))) { "Invalid ucloud client configuration" }
        buildConfigField("String","CAMPUS_UCLOUD_CLIENT_ID","\"$cloudId\"")
        buildConfigField("String","CAMPUS_UCLOUD_CLIENT_SECRET","\"$cloudSecret\"")
        buildConfigField("String", "CAMPUS_CAS_HOST", "\"$casHost\"")
    }
    signingConfigs {
        create("release") {
            // Campora release APKs use V2 + V3 only; V1 is unnecessary at minSdk 31.
            enableV1Signing = false
            enableV2Signing = true
            enableV3Signing = true
            enableV4Signing = false
            val ksPath = System.getenv("CAMPUS_KEYSTORE_PATH")
            if (!ksPath.isNullOrBlank()) {
                storeFile = file(ksPath)
                storePassword = System.getenv("CAMPUS_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("CAMPUS_KEY_ALIAS")
                keyPassword = System.getenv("CAMPUS_KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (!System.getenv("CAMPUS_KEYSTORE_PATH").isNullOrBlank()) signingConfig = signingConfigs.getByName("release")
        }
    }
    // Optional local benchmark variant; never part of the signed release pipeline.
    if(providers.gradleProperty("campusBenchmark").orNull=="true") {
        buildTypes.create("benchmark") {
            initWith(buildTypes.getByName("release"))
            isDebuggable=false
            signingConfig=signingConfigs.getByName("debug")
            applicationIdSuffix=".benchmark"
            matchingFallbacks += listOf("release")
        }
    }
    sourceSets {
        named("main") {
            res.directories.clear()
            res.directories.addAll(
                listOf(
                    "src/main/res/brand",
                    "src/main/res/launcher",
                    "src/main/res/notification",
                    "src/main/res/school",
                    "src/main/res/ui",
                    "src/main/res/theme",
                    "src/main/res/system"
                )
            )
        }
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_21; targetCompatibility = JavaVersion.VERSION_21 }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.09.00"))
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.metrics:metrics-performance:1.0.0")
    implementation("androidx.compose.ui:ui")
    implementation("io.github.neoruaa.glasmio:glasmio-scaffold:0.1.6")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.navigation:navigation-compose:2.9.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.0")
    implementation("androidx.datastore:datastore-preferences:1.1.7")
    implementation("androidx.browser:browser:1.8.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jsoup:jsoup:1.18.3")
    implementation("io.coil-kt.coil3:coil-compose:3.2.0")
    implementation("io.coil-kt.coil3:coil-network-okhttp:3.2.0")
    // Official Tencent SDK 3.5.20; fetch via scripts/prepare_qq_sdk.py before building.
    implementation(files("libs/qq-open-sdk-3.5.20.jar"))
    implementation("io.github.zxing-cpp:android:3.1.1")
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}

/** Inventory resolved release dependencies without claiming absent POM metadata is a license. */
tasks.register("scanRuntimeLicenses") {
    val report=layout.buildDirectory.file("reports/licenses/runtime-licenses.txt")
    outputs.file(report)
    outputs.upToDateWhen { false }
    doLast {
        val components=configurations.getByName("releaseRuntimeClasspath").incoming.resolutionResult.allComponents
        val ids=components.mapNotNull { it.id as? org.gradle.api.artifacts.component.ModuleComponentIdentifier }.distinct()
        val poms=dependencies.createArtifactResolutionQuery().forComponents(ids)
            .withArtifacts(org.gradle.maven.MavenModule::class.java,org.gradle.maven.MavenPomArtifact::class.java).execute()
        val lines=mutableListOf("Resolved release runtime license inventory; inspect UNKNOWN and embedded notices.",
            "Local binary: QQ Open SDK 3.5.20 (third-party SDK; not an OSS license).",
            "Included Glasmio project sources: see docs/LICENSE_AUDIT.md and pinned THIRD_PARTY_NOTICES.md.")
        val byId=poms.resolvedComponents.associateBy { it.id }
        ids.sortedBy { it.displayName }.forEach { id ->
            val declarations=runCatching {
                val artifact=byId[id]?.getArtifacts(org.gradle.maven.MavenPomArtifact::class.java)
                    ?.filterIsInstance<org.gradle.api.artifacts.result.ResolvedArtifactResult>()?.firstOrNull()
                    ?: return@runCatching emptyList<String>()
                val factory=javax.xml.parsers.DocumentBuilderFactory.newInstance()
                factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true)
                factory.isExpandEntityReferences=false
                val doc=factory.newDocumentBuilder().parse(artifact.file)
                val licenses=doc.getElementsByTagName("license")
                (0 until licenses.length).map { i ->
                    val node=licenses.item(i) as org.w3c.dom.Element
                    val name=node.getElementsByTagName("name").item(0)?.textContent.orEmpty().trim()
                    val url=node.getElementsByTagName("url").item(0)?.textContent.orEmpty().trim()
                    listOf(name,url).filter { it.isNotBlank() }.joinToString(" | ")
                }.filter { it.isNotBlank() }
            }.getOrDefault(emptyList())
            lines.add(id.displayName+"\t"+declarations.ifEmpty { listOf("UNKNOWN (inspect upstream / parent POM)") }.joinToString("; "))
        }
        components.filter { it.id !is org.gradle.api.artifacts.component.ModuleComponentIdentifier }
            .forEach { lines.add("PROJECT\t"+it.id.displayName) }
        report.get().asFile.apply { parentFile.mkdirs();writeText(lines.joinToString("\n",postfix="\n")) }
        logger.lifecycle("Runtime license inventory: "+report.get().asFile)
    }
}

// Signing always executes against the current fixed key; never store signed APK outputs in the task cache.
tasks.matching { it.name == "packageRelease" || it.name == "validateSigningRelease" }.configureEach {
    outputs.doNotCacheIf("Fixed release signing must be performed for this run") { true }
}
