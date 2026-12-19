# Technical Steering

## Development Environment

### Java/Gradle Execution

This project uses a **Nix flake** (`flake.nix`) for managing development dependencies including Java.

**IMPORTANT:** Run Gradle inside the dev shell, because Java may not be available in the system PATH, and the shell sets `JAVA_HOME` to its JDK and `ANDROID_HOME` to its Android SDK.
The shell is entered with `nix develop`, or loaded by direnv through `.envrc`.
From a shell that has not entered it, prefix each command with `nix develop --command`.

```bash
# Enter the dev shell (or use direnv)
nix develop

# Build
./gradlew :app:assembleDebug

# Test
./gradlew :app:test

# Android Instrumentation Test
./gradlew :app:connectedDebugAndroidTest

# Lint
./gradlew :app:lintDebug
```

## Technology Stack

### Android

- **Min SDK**: 30
- **Target SDK**: 37
- **Hilt** (metadata compatibility workaround for recent Kotlin versions; see the `kotlin-metadata-jvm` note in `app/build.gradle.kts`)

### Architecture

- **Clean Architecture**: Domain, Data, Presentation layers
- **MVVM**: ViewModel + UI State pattern
- **Dependency Injection**: Hilt

### Security

- **Tink Android**: Encryption library
- **Encrypted Login Session**: The login session is the only encrypted store; its DataStore serializer encrypts with an AES256-GCM AEAD from `TinkKeyManager`
- **Android Keystore**: Hardware-backed master key that wraps the Tink keyset
- **Unencrypted Stores**: Settings (SharedPreferences) and feed data (DataStore) hold no secrets and are stored as they are

### Nostr Integration

- **Amethyst Quartz**: Nostr protocol library
- **NIP-B0**: Bookmark list protocol (Kind 39701); constants in `core/nip/nipb0/NipB0`
- **NIP-01**: User metadata fetching from kind 0 events, fetched in batches and cached in memory
- **NIP-19**: Bech32 entity parsing for nevent references (via Quartz Nip19Parser)
- **NIP-22**: Comment system for kind 1111 replies and kind 1 text note references; constants in `core/nip/nip22/Nip22`
- **NIP-55**: External signer integration (default: Amber)
- **NIP-65**: Relay list fetching from kind 10002 events (bootstrap relays: a built-in default set of indexer relays that the user can replace in Settings)
- **NIP-78**: Feed subscription list as kind 30078 app data (d tag `pinosu/rss-subscriptions`); constants in `core/nip/nip78/Nip78`
    - Which feed items are read is deliberately not published to Nostr and stays on the device, so that reading needs no signer prompt (see `doc/adr/rss-feed-subscription-and-unread.md`)
- **NIP-89**: Client tag identification; opt-in setting to include `["client", "Pinosu"]` tag in published events
- **WebSocket Client**: OkHttp for relay connections
- **Auth Modes**: `LoginMode` sealed interface (`Nip55Signer` for full access, `ReadOnly` for browse-only via npub entry)

### Serialization

- **kotlinx-serialization-json**: Type-safe JSON handling
- **Custom Serializers**: `KSerializer<T>` for Nostr protocol array-based messages

### Network & HTTP

- **OkHttp**: Hilt singleton injection
- **Connection Timeouts**: Configured once in `NetworkModule`
- **HTML Parsing**: Jsoup for Open Graph metadata extraction
- **Caching**: In-memory LruCache for URL metadata
- **Feed Cache**: Feeds are downloaded with a `@FeedHttp` OkHttpClient carrying a size-bounded disk `Cache` that follows the server's `Cache-Control`; pull-to-refresh sends `max-age=0`, and an unreachable feed is answered from the cache however stale
    - Site pages fetched for feed discovery and article pages stay on the uncached client
    - Article image (`og:image`) lookups are kept in a DataStore, bounded in age and count
- **Logout Cleanup**: Features delete what they keep for the user by contributing a `core/logout/LogoutCleanup` with Hilt `@IntoSet`, which the logout use case runs
- **Image Loading**: Coil with OkHttp integration

### Testing

- **Unit Tests**: `kotlin.test` API (`@Test` annotation and assertions) running on the JUnit 4 platform via `kotlin-test-junit`; MockK for mocking, Robolectric for Android framework stubs. Prefer `kotlin.test` over `org.junit.Assert`.
- **Coroutine Testing**: kotlinx-coroutines-test
- **Instrumentation Tests**: AndroidX Test (JUnit, Espresso), Compose UI Test (`createComposeRule` v2 API)
- **DI Testing**: Hilt Android Testing
- **Test Fixtures**: Gradle `testFixtures` source set (`app/src/testFixtures/`) shares test helpers between `test` and `androidTest` via `testFixtures(project(":app"))`
- **Architecture Tests**: Konsist for enforcing Clean Architecture dependency rules (e.g., `core` must not depend on `feature`, domain must not depend on data/presentation); tests live in `architecture/` test package

## Technical Conventions

### Dependency Injection Pattern

- **Singleton Pattern**: Network clients (OkHttpClient, RelayPool) are @Singleton scoped
- **Constructor Injection**: Prefer @Inject constructor over field injection
- **Interface Binding**: Repositories and use cases defined as interfaces, bound to their implementations with `@Binds` in Hilt modules declared as interfaces; `@Provides` is for objects that have to be constructed by hand and for `@IntoSet` contributions
- **Time Source**: The feed feature reads the current time from an injected `java.time.Clock` so that tests can fix it; older features still call `System.currentTimeMillis()`
- **Feature-Scoped Modules**: A feature that has bindings keeps its Hilt modules in its own `di/` package, one module per concern when there are several (e.g., `AuthModule` and `DataStoreModule` in auth, `AppearanceModule` and `NostrModule` in settings)
- **Core Modules**: Cross-feature infrastructure in `core/di/` (NetworkModule, RelayPoolModule)
- **Root Modules**: Cross-feature bindings in `di/` (RepositoryModule for NIP-65)

### Network & Async Patterns

- **Relay Queries**: `RelayPool` exposes one-shot `suspend` functions that return the events collected before a relay ends its stream or times out, not a Flow
- **Flow for Observation**: Locally stored state (settings, read items, feed titles) is exposed as Kotlin Flow from the data layer up to the ViewModel
- **Timeout Handling**: Use `withTimeoutOrNull` for network operations
- **Error Propagation**: Wrap operations in Result<T> for explicit error handling; chain a step that can fail on its own with `andThen` from `core/result` rather than `mapCatching`, which would also catch cancellation and bugs
- **Coroutine Contexts**: Blocking IO runs on `Dispatchers.IO`, and CPU-bound parsing on `Dispatchers.Default`

### UI State Pattern

- **Data Class by Default**: A screen's UI state is an immutable data class of independent fields (e.g., `BookmarkUiState`, `PostBookmarkUiState`)
- **Sealed Interface for Exclusive States**: Mutually exclusive states are a sealed interface, either as the whole state (`LoginUiState`: `Idle`, `Loading`, `Success`, nested `Error`) or as one field of the data class (`FeedUiState.Content`), so that `when` is exhaustive
- **Separate Files**: Extract UI state classes to dedicated `*UiState.kt` files for clarity

### Release Build

- **R8 Minification and Resource Shrinking**: Enabled for release builds to reduce APK size
- **Obfuscation**: Enabled; R8 renames classes and members, so a release stack trace has to be retraced with the build's mapping file
- **ProGuard Rules**: `app/proguard-rules.pro` keeps source file names and line numbers for readable crash stack traces
- **Retracing**: Original file names preserved (no `-renamesourcefileattribute`) to support AGP's automatic `r8-map-id` injection for mapping file retracing

### Code Quality

- **Documentation**: Public APIs documented with KDoc comments
- **Null Safety**: Prefer elvis operator (?:) over !! assertion
- **Thread Safety**: Use java.time API instead of SimpleDateFormat for thread safety
- **External Libraries**: Use established libraries (Quartz for Bech32) instead of custom implementations
- **Code Coverage**: Kover for unit test coverage, Jacoco for instrumentation test reports
- **Version Tracking**: BuildConfig.COMMIT_HASH for git commit identification
- **License Management**: AboutLibraries for open-source license display

### Development Tooling

- **Formatter**: `nix fmt` runs treefmt with the formatter set defined in `flake.nix`; ktfmt is the version nixpkgs ships, run with its default style
- **Linting**: detekt for Kotlin; the linters for GitHub Actions files, Markdown, and typos are listed in `flake.nix`
- **Dependency Updates**: renovate
- **Flake Checks**: `nix flake check` verifies formatting, GitHub Actions files, the Renovate configuration, and the git hooks
- **Scripts**: `nix run .#version-up` increments `versionCode` in `version.json`

---
