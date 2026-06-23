// Top-level build file. Plugin versions are declared here with `apply false`
// and applied per-module. See gradle/libs.versions.toml for the version catalog.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}
