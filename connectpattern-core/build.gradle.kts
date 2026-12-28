plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.maven.publish)
}

description = "Geometry and motion shared by the ConnectPattern widgets."

android {
    namespace = "com.alimuzaffar.lib.widgets.connectpattern.core"
}

dependencies {
    implementation(libs.androidx.annotation)
}
