plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.maven.publish)
}

description = "Draw a pattern to confirm the action, unlock the screen etc., for Jetpack Compose."

android {
    namespace = "com.alimuzaffar.lib.widgets.connectpattern.compose"
}

dependencies {
    // api: both show up in the signature of ConnectPattern.
    api(libs.compose.foundation)
    api(project(":connectpattern-core"))

    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}
