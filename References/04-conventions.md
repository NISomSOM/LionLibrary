# 04 Conventions

**Scope:** the coding rules every change follows: which skill applies, the project's deliberate deviations from those skills, and one example file to imitate per pattern.
**Read this when:** you are about to write or review code of any kind.

## The skills are mandatory

The owner's standing rule: all code and doc work follows the skills in [skills/](skills/). They are
installed for Claude Code at `C:\Users\nisom\.claude\skills\` and were identical to `References/skills/`
on 2026-11-23 (the installed copy has an extra `synced` marker and `.trash` folder; the source has a README).
If `References/skills/` changes, re-sync the installed copy. Load the skill's own `SKILL.md` before
coding; its title alone doesn't describe its rules.

| Skill | Apply when |
| --- | --- |
| `android-module-structure` | Packages, Gradle, dependency decisions |
| `android-data-layer` | Repositories, data sources, entities, DTOs, mappers |
| `android-di-koin` | Koin modules, injection, ViewModel wiring |
| `android-error-handling` | Results, typed failures, recovery |
| `android-navigation` | Routes, NavHost, cross-screen callbacks |
| `android-presentation-mvi` | ViewModels, State/Action/Event, Root/Screen, restoration |
| `android-compose-components` | Any non-Screen composable |
| `android-unit-testing` | Pure-logic tests, fakes, dispatchers |
| `pr-quiz` | Only when opening a PR with a review quiz |

`skills/README.md` is the upstream readme of the skill collection: it says "six skills" and names an
`android-testing` skill. The folder actually holds nine, and the testing one is `android-unit-testing`.

## Project adaptations (deliberate; don't "fix" these)

- One Gradle module, not the multi-module/KMP layout in `android-module-structure`.
- Retrofit 3 + OkHttp, not Ktor.
- The result type is `OperationResult<T, E : AppError>` with `DataError`
  (`domain/model/OperationResult.kt`). Reuse it; don't add a parallel `Result` hierarchy.
- Koin with KSP for Room; both player engines stay.
- Dark-only theme, orange accent.

Why: [08-decisions.md](08-decisions.md).

## Patterns and the file to imitate

| Pattern | Rule | Imitate |
| --- | --- | --- |
| Screen (MVI) | `XState` data class, sealed `XAction`, events only for one-off effects; `XRoot` collects lifecycle-aware state, gets the ViewModel and handles navigation/platform; `XScreen` takes state + callbacks and is previewable | `presentation/home/HomeScreen.kt` (`HomeRoot`, `HomeScreen`) and `presentation/home/HomeViewModel.kt` |
| Screen state lifetime | `stateIn(viewModelScope, WhileSubscribed(5_000))` from screen-local `MutableStateFlow` + Room flows; restore query/filter/selection with `SavedStateHandle` | `presentation/library/LibraryViewModel.kt` |
| Component | Resources for text, theme roles for colour, modifier as first optional parameter, previews per state | `presentation/components/MediaOptionItem.kt`, `presentation/components/MediaShelf.kt` |
| Repository | Implements a domain contract, runs on IO, maps failures to `DataError`, rethrows `CancellationException` | `data/repository/RoomWatchProgressRepository.kt` |
| Mapper | Entity ↔ domain ↔ DTO in one place; review it whenever a model changes | `data/mapper/MediaMappers.kt` |
| Errors in UI | Map typed errors to `UiText.Resource`; never show raw exception messages | `presentation/common/UiText.kt` |
| DI | Constructor injection, register in the right module, `koinViewModel()` only in Roots | `di/PresentationModule.kt`, `di/DataModule.kt` |
| Navigation | `@Serializable` routes, typed arguments, callbacks out of screens | `presentation/navigation/Routes.kt`, `LionLibraryNavHost.kt` |
| Unit test | JUnit 5 + AssertK + Turbine, fakes over mocks, adversarial break vectors | `app/src/test/java/com/singam/lionlibrary/presentation/HomeViewModelTest.kt`, fakes in `testing/Fakes.kt` |
| Strings | Every new user-facing string in a resource file under `res/values/` (feature files such as `player_strings.xml`) | `res/values/player_strings.xml` |
| Design values | Spacing, radii, alpha, motion and colour come from tokens, never inline | `ui/theme/DesignTokens.kt` ([modules/ui-design.md](modules/ui-design.md)) |

## Error handling rules

- `DataError` values: `UNAUTHORIZED`, `OFFLINE`, `SERVER`, `NOT_FOUND`, `PERMISSION`, `STORAGE`, `UNKNOWN`.
- Rethrow `CancellationException` before any broad `catch`.
- Missing optional metadata may degrade quietly; auth and connectivity failures must not look like a
  successful scan.
- Some older APIs still return nullable or `Flow` results. The typed-result migration did not rewrite every method.

## Style

- ktfmt, Kotlin style (`:app:checkKotlinFormat`, `:app:formatKotlin`; config at the end of `app/build.gradle.kts`).
- Immutable state, updated with `StateFlow.update`. Cancel obsolete query jobs. Keep I/O out of UI.
- Use imports, not fully qualified names.
- Read offsets that change every frame (scroll, swipe, parallax) in `graphicsLayer` or draw, not in composition.
- Every new animation must stop when system animations are off (`ui/theme/MotionSettings.kt`).
- Some legacy hard-coded text and lint warnings remain; don't copy them.
- A green build is not proof of skill compliance.

## Working rules from the owner

- Inspect before removing: old workarounds are often contracts ([07-gotchas.md](07-gotchas.md)).
- Don't add features, settings, folder types or screens without a request ([08-decisions.md](08-decisions.md)).
- Nuvio's repo may be read for inspiration only, never copied (GPL-3.0).
- Ask before committing or pushing. Don't disturb the owner's uncommitted work.
- Update the relevant `References/` module in the same change as the behaviour (see `AGENTS.md`).

Last verified: 2026-11-23, commit 6573fe0 plus the uncommitted working tree. UNVERIFIED: none.
