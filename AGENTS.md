# AGENTS.md — VendanzaCare Architectural Contract

- **Architecture:** Clean Architecture + MVVM + Dagger Hilt + Android Room (`ui/` → `ui/vm/` → `dominio/` + `dominio/repositorios/` ← `dados/`).
- **Composition Root:** `VendanzaApp` (`@HiltAndroidApp`), `AppModule` (`@Module @InstallIn(SingletonComponent::class)`), `MainActivity` (`@AndroidEntryPoint`).
- **Hard Layer Rules:**
  1. `dominio/` MUST remain pure Kotlin/JVM — **zero** imports from `android.*`, `androidx.*`, `com.google.*`, `dagger.*`, or `dados.*`.
  2. `ui/ecras/` (Compose screens) MUST NEVER import `AuthRepository`, `Firebase`, `Room`, `Dao`, or `Conteudo.ler` directly — always go through a `@HiltViewModel` (`hiltViewModel()`) and observe `StateFlow`.
  3. Data migrations (`ArranqueDados` / `MigracaoBd`) stay encapsulated inside `dados/repositorios/`, never in ViewModels.
  4. Never weaken ULSBE privacy rules: clinical data stays local per-UID in Room; only the optional profile (`users/{uid}`) touches Firestore.
- **Verification Commands (must pass after any code change):**
  - Pure domain check: `Select-String -Path app/app/src/main/java/pt/upca/vendanzacare/dominio/*.kt -Pattern "^import (android|androidx|firebase|dagger|com\.google)"` (must return nothing)
  - Android build + JVM tests: `cd app; .\gradlew.bat testDebugUnitTest assembleDebug --no-daemon`
  - OCR tests: `python -m unittest discover -s ai; python ai/eval_ocr.py --check-targets`
