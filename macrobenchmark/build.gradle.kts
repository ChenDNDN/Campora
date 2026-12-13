plugins {
    id("com.android.test") version "9.4.1"
}
android {
    namespace="com.campus.assistant.benchmark.tests"
    compileSdk { version=release(37) { minorApiLevel=1 } }
    defaultConfig {
        minSdk=31
        targetSdk=36
        testInstrumentationRunner="androidx.test.runner.AndroidJUnitRunner"
    }
    targetProjectPath=":app"
    experimentalProperties["android.experimental.self-instrumenting"]=true
    buildTypes {
        create("benchmark") {
            isDebuggable=true
            signingConfig=signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
        }
    }
}
androidComponents {
    beforeVariants(selector().all()) { it.enable=it.buildType=="benchmark" }
}
dependencies {
    implementation("androidx.benchmark:benchmark-macro-junit4:1.4.1")
    implementation("androidx.test.ext:junit:1.3.0")
    implementation("androidx.test.uiautomator:uiautomator:2.3.0")
}
