# ViewModel, AYT stub, migration tests & dependency cleanup — Implementation Plan

**Goal:** Move app state into an `AppViewModel` that survives rotation/process death (incl. in-progress exam), add an AYT exam-type selector (stub: type stored, TYT question set unchanged), export the Room schema and test all migrations v1→v6, and clean up deps/radial-menu constants/accessibility.

**Architecture:** `AppViewModel` (AndroidViewModel) owns DB, prefs, and all Compose state; `MainActivity` becomes a thin `setContent { AppRoot(vm) }`. `ExamState` is serialized to prefs via `snapshotFlow` in the VM. Version catalog in `gradle/libs.versions.toml`.

**Tech stack:** Kotlin 2.0.20, AGP 8.10.1, KSP, Jetpack Compose (BOM 2025.06.01), Room 2.6.1, lifecycle 2.9.1, JUnit4 + Robolectric.

**Decisions already made with the user:**
- Item 3 is **stub only**: TYT / AYT Sayısal picker in Add Exam, `Exam.type` stored; question set stays TYT.
- Item 6: version catalog + bump Compose BOM / activity-compose; Room stays 2.6.1.
- Migration tests use real old-version SQLite DBs + the production `MIGRATION_*` chain, because exported schemas only exist from v6 onward (no v1–v5 schema JSONs to feed `MigrationTestHelper.createDatabase`). `exportSchema = true` is turned on so v6+ schemas are committed for future `MigrationTestHelper` use.
- Skipped: `sessions()` aggregate query, store/README changes (item 5 untouched), haptics parity.

## Global constraints
- No new architecture layers beyond what was asked (no repository/usecase layers).
- All existing visual behavior unchanged except the AYT chip row and radial tab `Role.Button`.
- Every behavior change gets a test first (red → green).

## Review focus
- Restoring a saved `ExamState` when the saved JSON is corrupt or from an older shape must not crash.
- Switching tab / deleting the open exam must not leave dangling `openDate` / `openTopic` state.
- Migrations must preserve rows in every table that exists at the old version.

---

### Task 1: Version catalog + deps + schema export
Files: `gradle/libs.versions.toml` (new), `build.gradle.kts`, `app/build.gradle.kts`, `app/schemas/…/6.json` (generated).
- Add catalog: agp 8.10.1, kotlin 2.0.20, ksp 2.0.20-1.0.25, compose-bom 2025.06.01, activity-compose 1.10.1, lifecycle 2.9.1, room 2.6.1, junit 4.13.2, robolectric 4.14.1, androidx-test-core 1.6.1.
- `app/build.gradle.kts`: use `libs.*`; add `lifecycle-viewmodel-compose`, `lifecycle-viewmodel-ktx`, `lifecycle-runtime-compose`; `exportSchema = true`; `ksp { arg("room.schemaLocation", "$projectDir/schemas") }`.
- Verify: `:app:compileDebugKotlin`, `:app:testDebugUnitTest`, schema JSON generated.

### Task 2: Migration tests (v1→v6)
Files: `app/src/test/java/com/example/yks/data/MigrationTest.kt` (new).
- Helper creates an old-version DB via `SQLiteOpenHelper(context, name, null, version)` with that version's exact schema + one sample row per table, closes it.
- Then opens Room with all `MIGRATION_*` and asserts old rows survive and new tables/columns exist; loop old versions 1..5.
- Verify: `:app:testDebugUnitTest --tests "*MigrationTest"`.

### Task 3: ExamState persistence codec + ExamType
Files: `data/Models.kt` (add `enum class ExamType`), `ui/ExamFlow.kt` (`ExamState.examType`), `ui/ExamPersistence.kt` (new: `encodeExamState` / `decodeExamState`), test `ui/ExamPersistenceTest.kt` (Robolectric, org.json).
- Red: roundtrip test (answers, reviews, ri, confirmed, name, mode, examType); malformed JSON → state untouched. Green: implement.

### Task 4: AYT type picker (stub)
Files: `ui/ExamFlow.kt`, `MainActivity.kt`, `data/Models.kt` (add `examType(id)` DAO query), `ui/Strings.kt` (TR entries), test `data/ExamTypeDaoTest.kt` + `ui/ExamFlow` signature.
- Red: DAO stores/returns `Exam.type = "AYT_SAY"`. Green: add `@Query("SELECT type FROM Exam WHERE id = :id") suspend fun examType(id: Long): String?`; `ExamFlow` gets type `FilterChip` row on the final save step and `onDone(name, type, rows)`; `MainActivity` stores `type.code`.

### Task 5: AppViewModel + MainActivity rewiring
Files: `AppViewModel.kt` (new), `MainActivity.kt`, test `AppViewModelTest.kt` (Robolectric).
- VM owns: hue/dark/lang/cur, tab/openDate/openTopic/showLogged, exams/logged/loggedRows/todoNotes/solved/done/sessions + loaded flags, study timer state + actions, update check, clock24, toDelete, `exam: ExamState`, derived `tyt/topicSections/names/slots`.
- `exam` persistence: restore from prefs `"examState"` in init; `snapshotFlow` encodes on every change; cleared on save.
- `MainActivity` keeps only layout + `LaunchedEffect` calling `vm.load()`.
- Red: VM restores persisted exam state from prefs on construction and writes it back on change. Green: implement.

### Task 6: Small cleanup (item 6 remainder)
- Radial constants object for 160/220/80/48/88/115.
- `clickable(role = Role.Button)` on radial tab circles.
- Remove now-unused imports/state after rewiring.
- Verify full `:app:testDebugUnitTest` + `:app:compileDebugKotlin`.
