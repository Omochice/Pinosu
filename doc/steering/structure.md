# Project Structure

## Organization Philosophy

**Package-by-Feature Architecture** with Clean Architecture principles within each feature.
Features are self-contained vertical slices containing domain, data, and presentation layers.
Shared infrastructure lives in `core/` package.
Entry points (`MainActivity.kt`, `PinosuApplication.kt`) live at the package root (`io.github.omochice.pinosu/`).

## Architecture Diagram

```mermaid
graph TB
    subgraph "Feature Module (e.g., auth)"
        subgraph "presentation/"
            UI[LoginScreen<br/>Composable]
            VM[LoginViewModel<br/>StateFlow]
            State[LoginUiState<br/>Sealed Interface]
            UI -->|observes state| VM
            VM -->|emits| State
            State -->|renders| UI
        end

        subgraph "domain/"
            UC_Login[LoginUseCase<br/>Interface]
            UC_Logout[LogoutUseCase<br/>Interface]
            Model[User, AuthEvent<br/>ErrorTypes]
            Repo[AuthRepository<br/>Interface]

            UC_Login -.implements.- UC_Login_Impl[Nip55LoginUseCase]
            UC_Logout -.implements.- UC_Logout_Impl[Nip55LogoutUseCase]
        end

        subgraph "data/"
            RepoImpl[Nip55AuthRepository]
            LocalDS[LocalAuthDataSource<br/>DataStore]

            Repo -.implements.- RepoImpl
            RepoImpl --> LocalDS
        end

        subgraph "di/"
            AuthMod[AuthModule<br/>Hilt]
        end
    end

    subgraph "core/ (Shared Infrastructure)"
        Nip55Client[Nip55SignerClient<br/>NIP-55]
        Nip65Fetcher[Nip65RelayListFetcher<br/>Kind 10002]
        RelayPool[RelayPool<br/>WebSocket]
        TinkKeyManager[TinkKeyManager<br/>AES256-GCM AEAD]
        Navigation[Navigation<br/>NavHost]
        UiText[UiText<br/>Context-free text]
    end

    subgraph "External Dependencies"
        Nip55Signer[NIP-55 Signer App<br/>com.greenart7c3.nostrsigner]
        AndroidKeystore[Android Keystore<br/>Master Key]

        Nip55Client -->|Intent/ActivityResult| Nip55Signer
        LocalDS -->|encrypted via| TinkKeyManager
        TinkKeyManager -->|master key from| AndroidKeystore
    end

    VM -->|calls| UC_Login
    UC_Login_Impl -->|uses| Repo
    RepoImpl --> Nip55Client
    Nip65Fetcher --> RelayPool

    classDef presentation fill:#e1f5ff,stroke:#01579b
    classDef domain fill:#f3e5f5,stroke:#4a148c
    classDef data fill:#fff3e0,stroke:#e65100
    classDef core fill:#e8f5e9,stroke:#2e7d32
    classDef external fill:#f1f8e9,stroke:#33691e
    classDef di fill:#fce4ec,stroke:#880e4f

    class UI,VM,State presentation
    class UC_Login,UC_Logout,UC_Login_Impl,UC_Logout_Impl,Model,Repo domain
    class RepoImpl,LocalDS data
    class Nip55Client,Nip65Fetcher,RelayPool,TinkKeyManager,Navigation,UiText core
    class Nip55Signer,AndroidKeystore external
    class AuthMod di
```

**Flow**: UI → ViewModel → UseCase → Repository → DataSource → External Services

**Dependency Direction**: Outer layers depend on inner layers (Presentation → Domain ← Data)

## Directory Patterns

### Feature Modules (`feature/`)

**Location**: `app/src/main/java/io/github/omochice/pinosu/feature/`
**Purpose**: Self-contained vertical slices with internal Clean Architecture layers

**Features**:

- `auth/` - Login, logout, session management
- `feed/` - RSS/Atom feed subscriptions, timeline by category, and the in-app article reader
- `bookmark/` - Bookmark listing and display
- `postbookmark/` - Creating and posting new bookmarks
- `comment/` - Bookmark detail screen with kind 1111/1 comments viewing and posting
- `settings/` - User preferences and display mode
- `shareintent/` - Android share intent handling (receive shared URLs/text from other apps)
- `main/` - Main screen container
- `appinfo/` - Application information
- `license/` - Open source license display

**Internal Structure Pattern** (per feature; a feature has only the layers it needs, so one that only shows a screen has `presentation/` alone):

```kotlin
feature/{name}/
├── domain/
│   ├── model/       // Feature-specific entities
│   ├── repository/  // Repository interfaces (abstractions)
│   └── usecase/     // Business use cases (interface + implementation)
├── data/
│   ├── repository/  // Repository implementations only
│   ├── local/       // On-device storage (DataStore, SharedPreferences)
│   └── {role}/      // Other sources, named by role (e.g., feed's http/, parser/, discovery/, codec/)
├── presentation/
│   ├── viewmodel/   // ViewModel + *UiState.kt files (default)
│   ├── model/       // *UiState.kt only, for simple features without ViewModel (e.g., appinfo)
│   └── ui/          // Compose screens
└── di/              // Feature-scoped Hilt modules
```

### Core Package (`core/`)

**Location**: `app/src/main/java/io/github/omochice/pinosu/core/`
**Purpose**: Shared infrastructure, cross-cutting concerns

**Subpackages**:

- `crypto/` - Encryption utilities (TinkKeyManager)
- `di/` - Core Hilt modules — distinct from the root `di/` package below
- `logout/` - Hook through which features delete the data they keep for the user on logout (LogoutCleanup)
- `metadata/` - Open Graph metadata of web pages (UrlMetadataFetcher)
- `model/` - Shared DTOs (NostrEvent, UnsignedNostrEvent, Pubkey, UserProfile)
- `navigation/` - App navigation (NavHost, animations)
- `nip/` - Nostr protocol implementations
    - `nip01/` - NIP-01 user metadata fetcher (kind 0, cached batch)
    - `nip19/` - NIP-19 Bech32 entity resolver
    - `nip22/` - NIP-22 protocol constants (Kind 1111 comments)
    - `nip55/` - NIP-55 signer client
    - `nip65/` - NIP-65 relay list fetcher
    - `nip78/` - NIP-78 protocol constants (Kind 30078 app data)
    - `nip89/` - NIP-89 client tag identification (constants + repository interface)
    - `nipb0/` - NIP-B0 protocol constants (Kind 39701 bookmark lists)
- `relay/` - WebSocket relay client (RelayPool, PublishResult)
- `result/` - Extensions on Kotlin `Result`
- `timestamp/` - Timestamp formatting utilities (java.time based)
- `url/` - URL utilities (tracking query parameter stripping)
- `ui/` - Core UI abstractions (UiText for context-free text handling)

### Shared UI (`ui/`)

**Location**: `app/src/main/java/io/github/omochice/pinosu/ui/`
**Purpose**: Shared Compose components and theme

**Subdirectories**:

- `theme/` - Material Design 3 theme
- `component/` - Composables used by more than one feature, such as dialogs and the parts of a list card
- `drawer/` - Navigation drawer components

### Root DI (`di/`)

**Location**: `app/src/main/java/io/github/omochice/pinosu/di/`
**Purpose**: Cross-feature Hilt bindings

**Example**: `RepositoryModule.kt` - NIP-65 parser/fetcher bindings

## Naming Conventions

- **Files**: PascalCase matching class names (e.g., `Nip55LoginUseCase.kt`)
- **Packages**: Lowercase, grouped by feature then layer (`feature/auth/domain/usecase`)
- **Classes**: PascalCase with descriptive suffixes (`LoginViewModel`, `AuthRepository`)
- **Interfaces**: PascalCase without "I" prefix (e.g., `LoginUseCase`, `AuthRepository`)
- **Implementations**: A use case implementation is its interface name plus `Impl` (`PostBookmarkUseCaseImpl`), except in auth, where it is prefixed with `Nip55`; a repository implementation is prefixed with the technology or source it is built on (`RelayBookmarkRepository`, `LocalSettingsRepository`, `HttpFeedRepository`)
- **Hilt Modules**: Feature-scoped (e.g., `AuthModule`, `BookmarkModule`)

## Code Organization Principles

- **Dependency Rule**: Domain layer has no dependencies on data or presentation
- **Dependency Inversion**: Repository interfaces live in `domain/repository/`, implementations in `data/repository/`
- **Interface Segregation**: Use cases and repositories defined as interfaces
- **Single Responsibility**: Each class/file has one clear purpose
- **Core for Sharing**: Only infrastructure shared across features lives in `core/`
- **State Management**: Immutable data classes with StateFlow for reactive UI updates

---
