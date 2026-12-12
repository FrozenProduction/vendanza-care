# VendanzaCare architecture

VendanzaCare is an Android health-literacy prototype for ULS Barcelos/Esposende. Patients and caregivers can review medication, record doses, prepare questions, read educational guides and open the system dialer. Clinical content and dictionary coverage require ULSBE validation before distribution.

## Layers and ownership

The single Gradle module `:app` uses the package [`pt.upca.vendanzacare`](app/app/src/main/java/pt/upca/vendanzacare/). Paths below are relative to that package.

| Package | Responsibility |
| --- | --- |
| `models/` | Kotlin values shared by the features, including account identity, medication, contact details, guide content, OCR output and typed UI errors |
| `domain/` | Framework-independent time and dose calculations, ingredient overlap, alarm policy, validated question matching and extraction of printed medication details |
| `database/` | Room version 1, three entities with corresponding DAOs, migration from legacy preferences |
| `repositories/` | Contracts used by ViewModels, adapters for authentication, local records, preferences, content and photos, and the shared `ResultWrapper` |
| `services/` | Asset parsing, contact lookup and private photos in `local/`, ML Kit in `ocr/`, alarms and broadcast receivers in `reminders/` |
| `ui/` | Screens and ViewModels grouped by feature, with shared navigation, components, theme and utilities |

[`VendanzaApp`](app/app/src/main/java/pt/upca/vendanzacare/VendanzaApp.kt) is the Hilt application entry point. [`AppModule`](app/app/src/main/java/pt/upca/vendanzacare/AppModule.kt) provides the database, DAOs, repositories, optional Firebase clients and adapters for Android services. `MainActivity` hosts the Compose navigation tree.

ViewModels use repository contracts and publish state through `StateFlow`. Compose collects it with lifecycle awareness. `repositories/ResultWrapper` represents loading, success or failure. Its `Error` carries a `models/UiError`, which the UI translates using `ui/util/AppStrings`. The UI has no direct dependencies on Room, service implementations or Firebase.

## D2 · Optional identity and local clinical data

| Destination | Data and ownership |
| --- | --- |
| Firebase Authentication | Email/password authentication and a cached session UID |
| Firestore `users/{uid}` | Exactly `nomeUtilizador`, ISO `dataNascimento`, `email` and server-generated `createdAt`. Profile updates preserve the original timestamp. Only the owner may read the document. |
| Room `vendanzacare.db` | Medication, dose and contact tables. Each primary key contains `userId` and each user-facing query filters by that UID. |
| Private app files and preferences | Per-user photo drafts and confirmed images, language, text scale, selected questions and guest identification |

The guest UID is `local_guest`. A fresh installation can use every local feature without Firebase configuration. With a default Firebase app, Hilt provides Auth and a Firestore client with persistent profile caching. Losing network connectivity preserves the active UID. Switching users recreates the navigation tree. Android backup and data transfer are disabled. The access policy is versioned in [firestore.rules](docs/firestore.rules).

## Storage compatibility

Room retains the original table names `medicamentos`, `tomas` and `contactos` and their version-1 column names. English entity properties use explicit column mappings where names differ. Each Room repository calls `DatabaseBootstrap.ensureMigrated` before accessing a user's records. It serializes imports and marks a UID ready only after `LegacyPrefsMigration` succeeds.

`LocalStoragePaths` assigns unscoped preferences and photos to the guest and rewrites photo URIs. The importer saves records in Room before clearing the corresponding preferences. Retrying an interrupted import reuses the same primary keys. Confirmed photos live in `files/fotos/<uid>/` and drafts in `cache/fotos/<uid>/`.

## Medication, OCR and reminders

The bundled ML Kit Latin model reads a private photo on the device. `OcrReaderViewModel` passes the recognized lines to `domain/MedicationExtractor`. It matches brand and ingredient names against the dictionary and parses printed strength and dosage form from the text. Ambiguous fields stay blank. The user enters the dose and schedule and confirms the form before saving. `MedicationRules` compares medication names using the dictionary to flag potential ingredient overlap.

The application observes the active UID and medication list on an IO coroutine and delegates alarm changes to `ReminderScheduler`. `BootReceiver` handles boot, package update, clock changes and exact-alarm permission changes. `AlarmReceiver` checks the current UID, medication, time and dose record before posting. `DoseActionReceiver` records a confirmed dose or snoozes the original occurrence. A snooze keeps its original day across midnight. Receivers use `goAsync()` and finish their pending result after the work completes. The alarm policy falls back to approximate delivery when exact alarms are unavailable.

`ui/navigation/VendanzaCareApp.kt` calls `MedicationViewModel.refreshDay()` on resume and every 30 seconds while the user navigation is in composition. When the local date or UID changes, the ViewModel switches the dose query to the new user and day. Marking or unmarking a dose removes records older than the 14-day cutoff for that user.

## Navigation and accessibility

Home shows today's doses and emergency contacts. The other main tabs lead to guides, medication and settings. The medication form, guide detail, questions, contacts and account are nested destinations. Calls open the system dialer for user confirmation. Consultation lists are displayed locally.

The light theme uses the brand palette, custom icons and Atkinson Hyperlegible Next. The interface supports 56 dp touch targets, text scaling up to 200% and PT/EN controls. Educational material stays in Portuguese pending ULSBE review. Speech requires an installed offline Portuguese voice. The guide player looks for a local MP4 in the app's external files directory under `guias/`.

Patients can select questions for a consultation. `QuestionMatcher` returns an answer only when exactly one approved entry with a nonblank answer meets the similarity threshold. The [17 bundled questions](app/app/src/main/assets/perguntas.json) currently have no approved answers.

## Verification

From the Gradle root `app/`, run `./gradlew testDebugUnitTest assembleDebug assembleDebugAndroidTest`. JVM tests cover domain rules, OCR samples, content assets, typed results and ViewModels. This command builds both debug APKs. Run `./gradlew connectedDebugAndroidTest` on a connected device or emulator to exercise image recognition, legacy migration and user isolation. See the [Android build guide](app/README.md) and [OCR evaluation](ai/README.md).
