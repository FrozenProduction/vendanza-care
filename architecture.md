# VendanzaCare architecture

VendanzaCare is an Android health literacy and medication safety app built for patients and caregivers of ULS Barcelos/Esposende (ULSBE). It lets users read health guides with narrated videos, track medication schedules and adherence, generate an offline emergency QR card, prepare consultation questions, and reach emergency numbers through the system dialer. Clinical texts and the local brand dictionary require ULSBE review before public clinical rollout.

## Package layout and dependencies

The Gradle module `:app` uses package [`pt.upca.vendanzacare`](app/src/main/java/pt/upca/vendanzacare/). Dependencies point inward: `ui/` never imports Room, Firebase, or service implementations, `domain/` and `models/` contain pure Kotlin with zero Android or Firebase imports, and `repositories/` has no dependency on `ui/`.

| Package | Responsibility |
| --- | --- |
| `models/` | Pure Kotlin data types and shared constants (`AppLanguages`, `NationalContacts`, `FirestoreSchema`, `GuestImportModels`) for accounts, guest imports, medications, doses, contacts, guides, OCR results, cloud sync payloads, compatibility reports, and `UiError` |
| `domain/` | Framework-independent scheduling, interval generation, expiry rules, generic brand sanitization, ingredient overlap checks, 7-day adherence calculation, emergency card formatting, compatibility PII stripping, WebVTT parsing, text scale policy, question matching, and offline OCR extraction |
| `database/` | Room version 2 (`vendanzacare.db`), `MedicationEntity`, `DoseEntity`, `ContactEntity`, DAOs, explicit `MIGRATION_1_2`, and legacy preferences bootstrap |
| `repositories/` | Interfaces consumed by ViewModels, Room and SharedPreferences adapters, `CloudSyncCoordinator`, `GuestDataImporter` (`DefaultGuestDataImporter`), `AccountDataManager` (`DefaultAccountDataManager`), photo/QR/OCR/compatibility contracts, and `ResultWrapper` |
| `services/` | `cloud/` for `FirestoreSyncGateway`, `local/` for `AssetsContentParser` (including static `R.raw` bundled-video mapping), contacts, `PhotoStorage.copyPhotoFromGuest`, `PhotoStorage.deleteAll`, and ZXing QR generation, `ocr/` for `CloudAiConfig`, `FirebaseGeminiBoxReader`, `FirebaseCompatibilityChecker`, and `MlKitBoxOcrReader`, and `reminders/` for `AlarmManager` scheduling and broadcast receivers |
| `ui/` | Feature screens and ViewModels (`account/`, `contacts/`, `guides/`, `home/`, `medication/`, `questions/`, `settings/`) plus shared `session/`, `navigation/`, `components/`, `theme/`, and `util/` |

[`VendanzaApp`](app/src/main/java/pt/upca/vendanzacare/VendanzaApp.kt) initializes Hilt, observes the active user session, starts or stops cloud sync, and keeps dose alarms synchronized with local medication changes. [`AppModule`](app/src/main/java/pt/upca/vendanzacare/AppModule.kt) provides Room, DAOs, repositories, optional Firebase clients (with safe no-op fallbacks when `google-services.json` is absent), and Android service adapters. `MainActivity` hosts the Jetpack Compose navigation graph.

ViewModels talk only to repository contracts and expose state via `StateFlow`, collected lifecycle-aware in Compose. Operation outcomes use `ResultWrapper` (`Loading`, `Success`, `Error(UiError)`), and the UI resolves messages through `@Immutable interface AppStrings` (`PortugueseStrings` and `EnglishStrings`).

The Compose compiler uses [compose_compiler_config.conf](app/compose_compiler_config.conf) to treat model and domain types and `java.util.Locale` as stable. This lets Compose skip work when inputs stay the same. In release builds, `androidx.profileinstaller` installs the bundled Baseline Profiles so Android can precompile frequently used code paths, including those used during scrolling.

## Privacy model and storage (local guest vs. optional EU cloud sync)

VendanzaCare supports two distinct operating modes:

- Guest mode (`local_guest`): every feature runs locally on the device with zero network dependency. `CloudSyncCoordinator` and `FirestoreSyncGateway` block all cloud reads and writes for `local_guest`.
- Signed-in account (opt-in): creating an account requires checking an explicit GDPR Art. 9 consent box on registration (`AccountView.kt`). Once signed in, Room remains the offline-first source of truth on the device and synchronizes bidirectionally with Cloud Firestore (EU multi-region `eur3`) so patients can recover their list if they lose or replace their phone.

| Store | Contents and scoping |
| --- | --- |
| Firebase Authentication | Email/password sign-in and cached session UID |
| Cloud Firestore `users/{uid}` | Required profile fields (`nomeUtilizador`, ISO `dataNascimento`, `email`, server `createdAt`) plus optional preference fields (`language`, `textScale`, `selectedQuestions`, `cloudAiEnabled`) |
| Cloud Firestore subcollections under `users/{uid}/` | Owner-only `medications/{medId}` (including optional `endDate` and compressed `<= 480 px` Base64 thumbnail `photoBase64` capped at 150,000 chars), `doses/{doseDocId}` (14-day rolling window), and `contacts/{contactId}` |
| Room `vendanzacare.db` (v2) | Tables `medicamentos` (with `fimTratamento`), `tomas`, and `contactos`. Every primary key starts with `userId` and every query filters by active UID. |
| Scoped files and SharedPreferences | Confirmed photos in `files/fotos/<uid>/`, camera drafts in `cache/fotos/<uid>/`, and per-UID preferences |

`FirestoreSyncGateway` streams real-time updates through `callbackFlow`, `addSnapshotListener`, and `awaitClose`. `RoomMedicationRepository`, `RoomContactRepository`, and `RoomDoseRepository` each use a `localMutex` to reconcile Firestore snapshots with Room. They release the lock before network calls. The first two track pending saves. The dose repository counts pending marks and unmarks by user, day, and dose key so a snapshot cannot undo a change in progress. After initial sync, it removes local marks that were cleared or deleted remotely.

`PhotoStorage` hashes image bytes so thumbnails are Base64-encoded before local save and uploaded only when a photo changes, and decoded on restore only when missing or updated. Access validation lives in [docs/firestore.rules](docs/firestore.rules). Android auto-backup is disabled in the manifest.

Users who start in guest mode can explicitly import their local records into a signed-in account through `DefaultGuestDataImporter`. The import copies verified `local_guest` JPEGs via `PhotoStorage.copyPhotoFromGuest` without re-compression, deduplicates medications and contacts, remaps 14-day dose keys to target medication IDs, merges `selectedQuestions` capped at 50 entries to match [docs/firestore.rules](docs/firestore.rules), and leaves all `local_guest` data untouched.

`DefaultAccountDataManager` supports two erasure options under GDPR Article 17. `deleteAllAccountData` reads Firestore records with `Source.SERVER` and deletes medications, doses, and contacts in batches of up to 400. It clears selected questions, local records, saved and draft photos, and reminders while keeping the profile and sign-in session active. `deleteAccount` first reauthenticates the user with their password, then erases cloud and local data, including the profile and preferences, and finally deletes the Firebase Auth user. Both operations leave `local_guest` untouched.

## Room schema evolution

Room keeps its original Portuguese table and column names (`medicamentos`, `tomas`, `contactos`) with explicit `@ColumnInfo` mappings to English Kotlin properties. Version 2 adds `fimTratamento TEXT NOT NULL DEFAULT ''` via `VendanzaDatabase.MIGRATION_1_2` without discarding existing records. Each repository invokes `DatabaseBootstrap.ensureMigrated` before reading so legacy SharedPreferences records from early builds migrate once per UID.

## Medication workflow, hybrid AI, and safety checks

Adding or editing a medication uses a 3-step wizard (`MedicationDetailView.kt`):

1. Photo and automatic reading: camera capture or gallery pick triggers `OcrReaderViewModel` and advances to step 2 (manual entry stays one tap away).
2. Review and edit the name, active ingredient, strength, form, dose, and note alongside the photo, scan source, and TTS readout. Empty scans never overwrite fields the user already typed. When editing an existing medication, users can save directly from step 2 or continue to step 3 to adjust the schedule.
3. Schedule and end date: meal presets (`08:00`, `13:00`, `20:00`, `22:00`), custom time picker, interval generator (`6/6 h`, `8/8 h`, `12/12 h`, `24/24 h` from a chosen first dose), and optional treatment end date (`Sem limite`, 7/10/14 days, or custom date).

Medication reading runs in hybrid mode:

- When `cloudAiEnabled` is on and Firebase is configured, `FirebaseGeminiBoxReader` calls Firebase AI Logic (`firebase-ai`, `GenerativeBackend.googleAI()`, `gemini-3.5-flash-lite`) with `temperature = 0f`, a 12-second timeout, and a strict JSON schema. Its prompt extracts only visibly printed text, enforces an occlusion guard (returning an empty active ingredient if hidden by a pharmacy sticker or shadow instead of recalling it from the brand name), and forbids inventing doses or schedules. `MedicationRules.sanitizeGenericBrand` prevents Portuguese generic manufacturer logos (such as Zentiva or Generis) from replacing the medicine name, and `MedicationRules.formatBrandCasing` normalizes all-lowercase brand logos.
- When offline, disabled, timed out, or empty, `OcrReaderViewModel` automatically falls back to on-device `MlKitBoxOcrReader` plus `domain/MedicationExtractor` (76-brand Portuguese dictionary, combination ingredient matching, unit/form parsing, and printed schedule/duration extraction with PRN/SOS guards).

Three safety and adherence tools build on the same medication data:

- Treatment expiry: medications with `today > endDate` stop scheduling alarms, leave the Home screen, and appear under finished treatments with a confirmed delete action.
- Compatibility and timing check: when at least two active medications exist, `CompatibilitySanitizer` strips all personal identity, photos, and personal notes before calling `FirebaseCompatibilityChecker` (`gemini-3.5-flash-lite`, non-diagnostic disclaimer). Alongside duplicate active ingredients and timing cautions, the prompt flags established high-alert drug-class interactions (such as oral anticoagulants taken with SSRIs or NSAIDs). Offline or disabled, it falls back locally to `MedicationRules.findOverlaps`, which compares both `activeIngredient` and normalized medication names.
- Offline emergency card and 7-day adherence strip: `EmergencyCardFormatter` and `QrCodeGenerator` (`com.google.zxing:core`) render a scannable offline QR payload (`<= 900` chars) and shareable summary covering active and recently finished (`<= 14` days) treatments plus the primary emergency contact. `AdherenceCalculator` computes a 7-day adherence summary directly from the existing `tomas` table, starting from the earliest day with a recorded taken dose in the window (or today on Day 1) so prior untracked days remain neutral instead of deflating adherence.

## Reminders and day rollover

`AlarmReminderScheduler` schedules reminders per active non-expired medication and falls back to inexact alarms if exact-alarm permission is unavailable. `BootReceiver` reschedules after reboot, package updates, or clock changes. `AlarmReceiver` verifies the active UID, expiry status, and taken state before notifying. `DoseActionReceiver` records "Taken" or snoozes by 10 minutes while preserving the original dose day across midnight. All receivers use `goAsync()`.

`VendanzaCareApp` triggers `MedicationViewModel.refreshDay()` on resume and every 30 seconds so midnight rollovers and account switches immediately refresh daily doses. Marking or unmarking a dose prunes local records older than 14 days.

## Guides, narrated videos, and accessibility

All 12 health guides and 17 consultation questions exist in both Portuguese (`conteudo.json`, `perguntas.json`) and English (`conteudo_en.json`, `perguntas_en.json`), paired with `res/values-en/strings.xml` and bilingual offline `TtsReader` voice selection (`pt-PT` / `en-GB` / `en-US`). `ContentRepository` and `GuidesViewModel` reactively switch content when the user changes language.

Each guide includes a bundled 854x480 moving video in `res/raw/guia_<safe_id>.mp4` (with optional override in external `files/guias/`) and 1-to-1 timestamp-matched WebVTT subtitle files in `assets/subtitles/pt/` and `assets/subtitles/en/`. `GuideVideoPlayer` uses Android's standard `VideoView` (no ExoPlayer dependency), stops TTS when playback starts, and provides a seekable Material 3 `Slider`, `-10 s` / `+10 s` jump chips, Play/Pause and Replay controls, and high-contrast Compose subtitles that scale up to 200%.

The UI uses Atkinson Hyperlegible Next, 56 dp touch targets, and three text scale tiers defined in `domain/TextScalePolicy.kt` (`Normal` 1.0x, `Large` 1.5x, `Very large` 2.0x). The bottom bar automatically switches to a 2-column grid at 1.5x and above.

## Verification

From the repository root:

```sh
./gradlew testDebugUnitTest assembleDebug assembleDebugAndroidTest assembleRelease
```

The 15 JVM unit test suites contain 93 tests. `ArchitectureBoundaryTest` checks import boundaries, `AccountDataManagerTest` covers both erasure options and guest isolation, and `CloudSyncTest` checks how remote changes interact with pending writes. `MedicationViewModelTest` covers account changes, error recovery, reminder cleanup, and date entry. Other suites cover domain rules, text scaling, OCR, guest imports, compatibility checks, emergency cards, adherence, and Portuguese and English content and subtitle parity.

The command builds the debug app and test APKs. The R8-optimized `app-release.apk` includes Baseline Profiles, all 12 guide videos referenced by the static `R.raw` map in `AssetsContentParser`, and 24 WebVTT subtitle files.

On a connected device, run `LocalStorageTest` (ML Kit OCR, legacy migration, multi-user isolation, and real SQLite Room v1-to-v2 migration) and `DualEngineAiBenchmarkTest` (15-case Cloud AI vs. local ML Kit benchmark). See [README.md](README.md) and [ai/README.md](ai/README.md).
