# TimeHop (`TimePassApp`)

**TimeHop** is a modern, production-structured Android social media application built with **Kotlin**, **Jetpack Compose**, **Clean Architecture + MVVM**, **Hilt DI**, **Firebase**, **Cloudinary**, **WorkManager**, and **Media3 (ExoPlayer & Transformer)**.

Users can share single/multi-photo carousels and trimmed short videos, publish 24-hour Stories, watch full-screen vertical Reels, discover creators, chat in real time 1-to-1, follow and mention other users, and manage account security, privacy, and content moderation.

---

## Architecture Overview: Clean Architecture + MVVM

The codebase follows a **Feature-First** layout paired with **Clean Architecture + MVVM** across all 3 layers:

```mermaid
flowchart LR
    UI["Presentation / UI<br/>(Jetpack Compose Screens + @HiltViewModel + StateFlow)"] --> Domain
    Domain["Domain Layer<br/>(Pure Kotlin Models, Repository Interfaces, Validation, UseCases)"] --> Data
    Data["Data Layer<br/>(Firebase Auth/Firestore/FCM, Cloudinary HTTP, DataStore, WorkManager, Media3)"]
```

### Layer Responsibilities
1. **Presentation / UI (`feature/*/ui`)**
   - Stateless Jetpack Compose screens consuming a single immutable `StateFlow<*UiState>` exposed by `@HiltViewModel`s.
   - Zero direct Firebase, HTTP, or Android Context calls in ViewModels — ViewModels coordinate **UseCases** only.
   - Root auth/session gating and inbound deep-link dispatch live in `TimeHopSessionViewModel` & `TimeHopApp` (`MainActivity`).
2. **Domain (`feature/*/domain`)**
   - **100% pure Kotlin** models (`core/model`), validation rules (`AuthInputValidator`, `PostValidator`), repository contracts (`*Repository`), and single-responsibility UseCases (`GetHomeFeedUseCase`, `ToggleLikeUseCase`, `PublishStoryUseCase`, `ChangePasswordUseCase`, etc.).
   - Uniform `AppResult<T>` (`Success` / `Error`) boundary for predictable error handling and fast JVM unit testing with fake repositories.
3. **Data (`feature/*/data` & `core/firebase`, `core/network`, `core/settings`, `core/telemetry`)**
   - Firestore DTO mapping (`*Dto`), Cloudinary multipart upload (`OkHttp`), `Media3 Transformer` local video trimming, `WorkManager` resilient upload scheduling, DataStore theme preferences, and Firebase Crashlytics / Analytics (`TelemetryTracker`) with sensitive PII parameter filtering.

---

## Core Features & How the App Works

### 1. Authentication, Branded Splash & Account Security (`feature/auth`, `ui`)
- **Custom Logo & Branded Splash Screen:** Custom gradient adaptive/mipmap TimeHop camera-moment app icon, Android 12+ `androidx.core:core-splashscreen` launch theme, and animated `TimeHopSplashScreen` smoothly routing into Home (when signed in) or Login.
- **Email/Password & Google Sign-In:** Unified auth gate (`AuthSessionState.Loading`, `Unauthenticated`, `NeedsProfileSetup`, `Authenticated`) with unique lowercase `@username` reservations (`usernames/{username}`) backed by Firestore transactions and Android Credential Manager (`GoogleIdTokenCredential`).
- **Account Security in Settings:** Email verification status check/resend/refresh, re-authenticated password change for email accounts (`ChangePasswordUseCase`), and permanent account deletion (`DeleteAccountUseCase`) cleaning up profile data, `@username` reservation, and registered push tokens.

### 2. Home Feed, Stories & Reels (`feature/home`, `feature/stories`, `feature/reels`)
- **Smart Prioritized + Discovery Home Feed:** Ranks posts from followed users first (cursor-paginated) and blends recent public discovery posts with inline **Follow** buttons so new users never hit an empty Home screen.
- **24-Hour Stories (`feature/stories`):** Horizontal Stories strip at the top of Home (`expiresAtMillis = createdAt + 24h`) with photo/video (`<= 30s`) publishing, segmented story progress viewer, tap-to-navigate, hold-to-pause, and **"Seen by"** viewer tracking for own stories.
- **Full-Screen Reels (`feature/reels`):** Vertical `VerticalPager` short-video player backed by a bounded `ReelsPlayerPool` (`ExoPlayer` preloading immediate neighbor clips and releasing off-window codecs cleanly), with scrubbable timeline, `-5s`/`+5s`/replay controls, mute toggle, likes, bookmarks, comments, sharing, and moderation menu.

### 3. Media Creation, Video Trimmer & Resilient Queue (`feature/create`)
- **Multi-Photo Carousels & Short Videos:** Capture via Camera/Video (`FileProvider`) or pick up to 5 photos or 1 video from the gallery.
- **On-Device Media3 Video Trimmer:** Clamps clips locally (`1s..60s`) via `Media3 Transformer` before upload.
- **Background Upload Queue (`WorkManager`):** Enqueues uploads via `MediaUploadWorker` and displays live progress, retry, and cancel/dismiss controls in `PendingUploadsBanner` across Create and Home.

### 4. Social Graph, Discovery & Engagement (`feature/post`, `feature/search`, `feature/notifications`, `feature/profile`)
- **Posts, Likes & Bookmarks:** Single-tap & double-tap heart optimistic toggling synchronized sequentially per post, caption editing, post deletion, and **Saved** bookmarks tab on the user's profile.
- **Threaded Comments & `@Mentions`:** Top-level comments and replies, comment likes, `@mention` autocomplete suggestions while typing, and clickable `#hashtag` / `@mention` tokens in captions and comments.
- **Search & Explore Grid:** Debounced `@username`/display name search, `#hashtag` post search, and a 3-column Explore Grid.
- **Real-Time Activity Feed & FCM Push:** In-app notification center (`LIKE`, `COMMENT`, `FOLLOW`, `MENTION`) + Firebase Cloud Messaging (`users/{uid}/fcmTokens/{tokenId}`) and Android 13+ runtime notification permission + channels (`timehop_social`, `timehop_messages`).

### 5. 1-to-1 Direct Messaging (`feature/chat`)
- **Inbox & Real-Time Chat Threads:** Deterministic room IDs (`uidA_uidB`), unread badges, live message threads, and in-app **Send post in chat** (`SendPostModalSheet`) rendering embedded post preview cards inside messages.

### 6. Safety Controls & Deep Linking (`feature/safety`)
- **External Share & App Links:** Share post/profile links (`https://timehop.app/post/{id}`, `timehop://post/{id}`, `https://timehop.app/user/{uid}`, `/@{username}`) via `Intent.ACTION_SEND`, handled cleanly across cold start and `singleTop` warm intents.
- **Block & Moderation Reports:** Block/Unblock accounts (Profile, Post cards, Post Detail, Reels, Comments, and Settings → **Blocked accounts**), automatically hiding blocked users across Home, Stories, Reels, Search, Comments, DMs, and share sheets; report posts or comments (`Spam`, `Harassment or bullying`, `Inappropriate content`) to `reports/{reportId}`.

### 7. Theme, Offline Resilience & Telemetry (`core/designsystem`, `core/network`, `core/settings`, `core/telemetry`)
- **System / Light / Dark Mode:** Instant theme switching persisted via DataStore Preferences.
- **Offline Connectivity Banner:** Real-time `ConnectivityManager` observer surfacing offline status cleanly while Firestore persistence serves cached content.
- **Crashlytics & Non-PII Analytics:** Integrated Firebase Crashlytics + Analytics (`FirebaseTelemetryTracker`) + compiled ART **Baseline Profile** (`androidx.profileinstaller` + `baseline-prof.txt`).

---

## Project Package Structure

```text
app/src/main/java/sk/sksv/timepassapp/
├── core/
│   ├── common/         # AppResult, DispatcherProvider
│   ├── designsystem/   # TimeHopTheme, VideoPlayer, Shimmer skeletons, PostMediaGrid, UserAvatar
│   ├── firebase/       # FirebaseModule, Firestore DTOs, image compression
│   ├── model/          # Pure Kotlin domain models (User, Post, Comment, Story, Chat, Safety, etc.)
│   ├── network/        # ConnectivityManager observer
│   ├── settings/       # DataStore ThemePreference repository & use cases
│   └── telemetry/      # TelemetryTracker (Crashlytics & non-PII Analytics)
├── feature/
│   ├── auth/           # Email/Google auth, profile setup, password/verification/account deletion
│   ├── chat/           # 1-to-1 Inbox, real-time threads, SendPostModalSheet
│   ├── create/         # Media picker/camera, Media3 video trimmer, WorkManager upload queue
│   ├── home/           # Prioritized + discovery feed pagination & stories strip
│   ├── notifications/  # Activity feed & FCM push service + notification channels
│   ├── post/           # Post detail, likes, bookmarks, threaded comments & @mentions
│   ├── profile/        # Profile grids (Posts/Saved), Edit Profile, Follow lists, Settings
│   ├── reels/          # Full-screen vertical short-video pager & bounded ExoPlayer pool
│   ├── safety/         # Deep-link parser, Block/Unblock, Content reporting
│   ├── search/         # User & #hashtag search + 3-column Explore grid
│   └── stories/        # 24-hour Stories creation, active grouping & Story Viewer
├── navigation/         # AppRoutes, TopLevelDestination, TimeHopNavHost
└── ui/                 # TimeHopSessionViewModel, TimeHopApp, TimeHopMainShell
```

---

## Tech Stack

- **Language & Build:** Kotlin `2.5.0`, Android Gradle Plugin `9.5.3`, KSP `2.3.15`, `minSdk 24` / `targetSdk 37`
- **UI:** Jetpack Compose (BOM `2026.02.01`), Material 3, Navigation Compose `2.10.2`, Coil 3 (`3.4.0`)
- **DI & Concurrency:** Hilt `2.61`, Kotlin Coroutines `1.10.2`
- **Firebase (BoM `35.2.0`):** Authentication (+ Google Credential Manager), Cloud Firestore, Cloud Messaging (FCM), Crashlytics (`3.0.8` Gradle plugin), Analytics
- **Media & Background Work:** Media3 ExoPlayer & Transformer `1.6.1`, WorkManager `2.10.0`, DataStore Preferences `1.1.4`, OkHttp `4.12.0` (Cloudinary uploads)
- **Performance & Release:** AndroidX `profileinstaller` `1.4.1`, `baseline-prof.txt`, R8 optimization & ProGuard rules

---

## Setup & Running Locally

1. **Firebase Configuration**
   - Add your Android Firebase app in Firebase Console and place `google-services.json` under `app/`.
   - Publish [firestore.rules](firestore.rules) (and [storage.rules](storage.rules) if Firebase Storage is enabled) in Firebase Console.
2. **Cloudinary Configuration**
   - Create an unsigned upload preset in Cloudinary and copy [local.properties.example](local.properties.example) entries into `local.properties`:
     ```properties
     CLOUDINARY_CLOUD_NAME=your_cloud_name
     CLOUDINARY_UPLOAD_PRESET=your_unsigned_preset
     ```
3. **Run Unit Tests, Android UI Tests & Build**
   ```powershell
   # JVM unit tests
   .\gradlew.bat :app:testDebugUnitTest

   # On-device Compose + Hilt instrumentation tests (device/emulator connected)
   .\gradlew.bat :app:connectedDebugAndroidTest

   # Play-ready release bundle (AAB) with R8 & Baseline Profile
   .\gradlew.bat :app:bundleRelease
   ```
4. **Release Signing (Play Store)**
   - See [docs/release_signing_guide.md](docs/release_signing_guide.md) and [keystore.properties.example](keystore.properties.example).

---

## Verification & Roadmaps

- **Unit Tests (`testDebugUnitTest`):** `39` test suites, `120` passing tests (UseCases, ViewModels, validation, feed/Reels pagination, deep-link parsing, block filtering, moderation reporting, account security & FCM token sync).
- **Instrumentation UI Tests (`connectedDebugAndroidTest`):** `17` passing Compose & Hilt instrumentation tests across Splash, Auth, Home, Create Post / Video Trimmer, Video Player / Reels, Search / Explore, Profile Saved tab, Notifications, Settings Security dialogs, and Dark Mode.
- **Release Bundle (`bundleRelease`):** Builds signed/unsigned `app-release.aab` with R8 minification, Crashlytics mapping upload, and compiled ART Baseline Profile (`assets/dexopt/baseline.prof` inside bundle metadata).
- **Development Task Trackers:**
  - [Phase 1 Roadmap (Tasks 1–12)](docs/tasks.md)
  - [Phase 2 Roadmap (Tasks 1–9)](docs/tasks_phase2.md)
  - [Phase 3 Roadmap (Tasks 1–8)](docs/tasks_phase3.md)
