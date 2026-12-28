plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.maven.publish)
}

description = "Draw a pattern to confirm the action, unlock the screen etc."

android {
    namespace = "com.alimuzaffar.lib.widgets.connectpattern"
}

dependencies {
    // These two make the dots available to screen readers.
    implementation(libs.androidx.core)
    implementation(libs.androidx.customview)
    implementation(project(":connectpattern-core"))
}
