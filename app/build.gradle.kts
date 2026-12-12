// Top-level build file.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    // AGP supplies Kotlin support. The app module applies KSP and Hilt.
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
}
