# VendanzaCare for Android

Open this directory in Android Studio. It contains `settings.gradle.kts`, the Gradle wrapper and the single `:app` module. The application ID is `pt.upca.vendanzacare`. The Gradle daemon uses JDK 21. Install Android SDK Platform 37 to build. The app targets API 37 and runs on Android 7.0 (API 24) or later.

## Build and test

Run from this directory. On Windows, use `.\gradlew.bat` in place of `./gradlew`.

```sh
./gradlew testDebugUnitTest assembleDebug assembleDebugAndroidTest
```

This runs the JVM tests and builds two APKs under `app/build/outputs/apk/`.

- `debug/app-debug.apk` contains the app.
- `androidTest/debug/app-debug-androidTest.apk` contains the instrumentation tests.

With a device or emulator connected, run `./gradlew connectedDebugAndroidTest` to execute the instrumentation suite. Android Studio manages the machine-specific SDK location in `local.properties`.

The JVM suite reads [synthetic OCR cases](../ai/data/sample_eval.json) from the repository and writes `app/build/reports/ocr/predictions.json` for the [Python evaluation](../ai/README.md). Keep the sibling `ai/` directory when running the tests.

## Guest mode and optional accounts

A fresh checkout builds in guest mode with the OCR model bundled in the APK. For accounts, register the Android application ID in Firebase, enable email/password authentication and create a Firestore database. Deploy the [profile access rules](../docs/firestore.rules). Place the private configuration at `app/google-services.json` relative to this directory and rebuild. Git ignores the file.

The user profile is the only Firestore document the app reads or writes. Medication, dose records, contacts, private images and preferences stay on the device, scoped to the current UID. The guest uses `local_guest`.

## Source guide

The [Kotlin package](app/src/main/java/pt/upca/vendanzacare/) contains `VendanzaApp.kt` (Hilt application), `AppModule.kt` (dependency providers) and `MainActivity.kt` (Compose host).

| Package | Contents |
| --- | --- |
| `models/`, `domain/` | Framework-independent values, `UiError`, scheduling, question matching and medication extraction |
| `database/` | Room entities, DAOs, database bootstrap and legacy migration |
| `repositories/` | Contracts, implementations and `ResultWrapper` |
| `services/` | `local/` for assets, files and contacts, `ocr/` for ML Kit, `reminders/` for alarms and receivers |
| `ui/` | Features in `account/`, `contacts/`, `guides/`, `home/`, `medication/`, `questions/` and `settings/`. Shared state and presentation code in `session/`, `navigation/`, `components/`, `theme/` and `util/` |

The [navigation host](app/src/main/java/pt/upca/vendanzacare/ui/navigation/VendanzaCareApp.kt) shares ViewModel state across screens. For example, Home and Medication use the same `MedicationViewModel`. The PT/EN interface copy is in [AppStrings.kt](app/src/main/java/pt/upca/vendanzacare/ui/util/AppStrings.kt). The [assets directory](app/src/main/assets/) contains `conteudo.json`, `perguntas.json` and `medicamentos_pt.json`. See the [architecture and privacy decisions](../architecture.md).
