// Top-level build file.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    // KSP and Hilt are declared here so the versions resolve once for the whole build; the app module
    // applies them. AGP 9 carries the Kotlin compiler itself, so there is no `kotlin.android` plugin.
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
}
