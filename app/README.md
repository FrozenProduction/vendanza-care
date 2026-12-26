# VendanzaCare for Android

Open this directory (`app/`) in Android Studio. It holds `settings.gradle.kts`, the Gradle wrapper, and the `:app` module (`pt.upca.vendanzacare`). Building requires JDK 21 and Android SDK Platform 37. The app runs on Android 7.0 (API 24) and above.

## Build and test

Run commands from this folder. On Windows PowerShell, use `.\gradlew.bat` instead of `./gradlew`.

```sh
./gradlew testDebugUnitTest assembleDebug assembleDebugAndroidTest
```

This runs all JVM unit tests and builds both APKs under `app/build/outputs/apk/`:

- `debug/app-debug.apk`: the Android application (including the bundled ML Kit model, 12 guide videos, and 24 PT/EN subtitle files).
- `androidTest/debug/app-debug-androidTest.apk`: the on-device instrumentation tests.

To run the on-device tests on a connected Android phone or emulator:

```sh
./gradlew connectedDebugAndroidTest
```

On devices that block `-g` permission auto-grants during ADB install (such as MIUI/HyperOS), install both APKs with `adb install -r` and invoke `androidx.test.runner.AndroidJUnitRunner` directly:

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -e class pt.upca.vendanzacare.LocalStorageTest pt.upca.vendanzacare.test/androidx.test.runner.AndroidJUnitRunner
```

The JVM test suite reads [ai/data/sample_eval.json](../ai/data/sample_eval.json) and writes `app/build/reports/ocr/predictions.json` for the Python evaluator in [ai/](../ai/README.md), so keep the sibling `ai/` directory alongside `app/`.

## Running in guest mode vs. enabling Firebase

A fresh clone compiles and runs out of the box without any Firebase credentials. All local features work immediately under `local_guest`, including Room storage, reminders, offline ML Kit box reading, local compatibility checks, offline emergency QR codes, and all 12 bundled guide videos with PT/EN subtitles.

To enable optional accounts, cloud sync, and cloud-assisted AI on your own Firebase project (Spark free tier):

1. Register `pt.upca.vendanzacare` in Firebase Console and place the downloaded `google-services.json` at `app/app/google-services.json` (gitignored).
2. Enable **Authentication** (Email/Password), **Cloud Firestore**, and **Firebase AI Logic** (Gemini Developer API).
3. Publish the security rules from [docs/firestore.rules](../docs/firestore.rules) in Firestore.
4. Rebuild the app. The Gradle script applies the Google Services plugin automatically when `google-services.json` is present.

No raw Gemini API key is placed in `local.properties` or source code; cloud AI requests authenticate through Firebase AI Logic.

## Source layout

Under [app/src/main/java/pt/upca/vendanzacare/](app/src/main/java/pt/upca/vendanzacare/), the root package contains `VendanzaApp.kt` (Hilt entry point and sync/alarm observer), `AppModule.kt` (dependency wiring), and `MainActivity.kt` (Compose host).

| Package | Contents |
| --- | --- |
| `models/` | Pure Kotlin values: `Medication`, `Contact`, `OcrExtraction`, `CloudSyncModels`, `CompatibilityReport`, `UiError`, and guide/account models |
| `domain/` | Pure Kotlin rules: `MedicationRules`, `MedicationExtractor`, `AdherenceCalculator`, `EmergencyCardFormatter`, `CompatibilitySanitizer`, `WebVttParser`, `TextScalePolicy`, `AlarmPolicy`, `QuestionMatcher`, `BrandDictionary` |
| `database/` | Room v2 `VendanzaDatabase` (`MIGRATION_1_2`), `MedicationEntity`, `DoseEntity`, `ContactEntity`, DAOs, and `DatabaseBootstrap` |
| `repositories/` | Repository interfaces, Room and SharedPreferences implementations, `CloudSyncCoordinator`, and `ResultWrapper` |
| `services/` | `cloud/` (`FirestoreSyncGateway`), `local/` (`AssetsContentParser`, `PhotoStorage`, `QrCodeGenerator`, `PhoneContactsReader`, `LocalStoragePaths`), `ocr/` (`FirebaseGeminiBoxReader`, `FirebaseCompatibilityChecker`, `MlKitBoxOcrReader`), and `reminders/` (`AlarmReminderScheduler`, `AlarmReceiver`, `DoseActionReceiver`, `BootReceiver`) |
| `ui/` | Feature screens and ViewModels under `account/`, `contacts/`, `guides/`, `home/`, `medication/`, `questions/`, and `settings/`, plus `session/`, `navigation/`, `components/`, `theme/`, and `util/` |

Key resource and asset directories:

- [app/src/main/assets/](app/src/main/assets/): `conteudo.json`, `conteudo_en.json`, `perguntas.json`, `perguntas_en.json`, `medicamentos_pt.json`, and `subtitles/{pt,en}/*.vtt`
- `app/src/main/res/raw/`: 12 bundled guide videos (`guia_<id>.mp4`)
- `app/src/main/res/values-en/`: English Android notification strings
- [AppStrings.kt](app/src/main/java/pt/upca/vendanzacare/ui/util/AppStrings.kt): `@Immutable interface AppStrings` with `PortugueseStrings` and `EnglishStrings`

For layer boundaries, sync rules, and safety decisions, read [architecture.md](../architecture.md).
