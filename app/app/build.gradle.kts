plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.services) apply false
    // PDM architecture: KSP generates the Room DAO implementations and the Hilt graph; Hilt injects them.
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

if (file("google-services.json").isFile) apply(plugin = "com.google.gms.google-services")

android {
    namespace = "pt.upca.vendanzacare"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "pt.upca.vendanzacare"
        // Android 7.0 — the oldest version still plausible on the hand-me-down phones the brief describes
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            // R8 shrinks and optimises the code; Compose without it (or in a debug build) is visibly slower,
            // which is what "the app is slow" on a real phone usually is.
            optimization {
                enable = true
            }
            // Signed with this machine's debug key so the release build can be installed on a test phone
            // straight from Android Studio. Swap for a real keystore before any store upload.
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

// Room's generated code is checked against the schema at build time; without this the compiler only warns and
// a query/column mismatch shows up at runtime instead.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.mlkit.text)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    // ViewModel + collectAsStateWithLifecycle: the MVVM half of the architecture
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    // Dagger Hilt: the injection graph the PDM architecture asks for
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)

    // Android Room: the local database, replacing the SharedPreferences JSON blobs
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation(libs.androidx.room.testing)

    testImplementation(libs.junit)
    testImplementation("com.google.code.gson:gson:2.11.0")
    testImplementation(libs.kotlinx.coroutines.test)

    debugImplementation(libs.androidx.compose.ui.tooling)
}

tasks.withType<Test>().configureEach {
    inputs.file(rootProject.file("../ai/data/sample_eval.json"))
    inputs.file(project.file("src/main/assets/medicamentos_pt.json"))
    outputs.file(layout.buildDirectory.file("reports/ocr/predictions.json"))
}
