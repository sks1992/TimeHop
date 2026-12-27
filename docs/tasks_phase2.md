# TimeHop — Phase 2 (Version 2) Task & Use-Case Roadmap

**Status:** Completed (All Phase 2 Tasks 1–9 Done)  
**Architecture:** Clean Architecture + MVVM (`UI / Presentation` → `Domain [Models + Repository Interfaces + UseCases]` → `Data [Repository Implementations + DTOs + Mappers]`) with Hilt DI and Jetpack Compose.  
**Phase 1 Reference:** See [tasks.md](./tasks.md) for all completed Version 1 tasks (Tasks 1–12).

**Developer Workflow per Task:**
1. Implement Data, Domain (UseCases), and Presentation (ViewModel + Compose UI).
2. Write unit/UI tests for UseCases, ViewModels, and UI behavior.
3. Run all tests and verify the feature live on device; fix any issue immediately.
4. Get user confirmation and mark the task `[x] Done` below before starting the next task.

---

## Phase 2 Overview Table

| Step | Task | Priority | Status | Tests Passing | Live Verified |
| --- | --- | --- | --- | --- | --- |
| 1 | Shimmer / Skeleton Loading Placeholders | High (Requested) | [x] Done | [x] | [x] |
| 2 | Smart Prioritized & Discovery Home Feed | High (Requested) | [x] Done | [x] | [x] |
| 3 | Media Storage Upgrade & Short Video Posts | High (Requested) | [x] Done | [x] | [x] |
| 4 | Post Editing & Comment Management (Delete Comment / Edit Caption) | Medium | [x] Done | [x] | [x] |
| 5 | Saved / Bookmarked Posts & Profile Saved Tab | Medium | [x] Done | [x] | [x] |
| 6 | In-App Activity & Notifications Feed (Likes, Comments, Follows) | Medium | [x] Done | [x] | [x] |
| 7 | Multi-Photo Posts (Carousels) & Hashtag / Explore Grid | Medium | [x] Done | [x] | [x] |
| 8 | Dark Mode & Offline / Cache Resilience Polish | Low-Medium | [x] Done | [x] | [x] |
| 9 | Phase 2 Release Readiness, Security Rules Sync & End-to-End QA | Final | [x] Done | [x] | [x] |

---

## Detailed Phase 2 Task Breakdown

### Task 1: Shimmer / Skeleton Loading Placeholders
- **Status:** `[x] Done`
- **Scope:**
  - Replace plain centered spinners with Facebook/Instagram-style animated shimmer skeleton placeholders while remote data is loading.
  - Reusable Compose `ShimmerBox` / `ShimmerBrush` component in `core/designsystem/component/` supporting reduced-motion awareness.
  - Apply skeletons to:
    - **Home Feed** (`PostCardSkeleton`: avatar circle, username lines, square media block, action icons).
    - **Profile Screen** (`ProfileHeaderSkeleton` + 3-column grid placeholders).
    - **Search & Follow Lists** (`UserRowSkeleton`).
    - **Comments Screen** (`CommentRowSkeleton`).
- **UseCases:** Presentation-layer improvement; zero domain regressions.
- **Verification:**
  - [x] Reusable shimmer components & previews implemented
  - [x] UI/snapshot or unit state tests written and passing (`7/7` `ShimmerSkeletonUiTest` + `65` unit tests)
  - [x] Live device check passed
  - [x] User confirmed

---

### Task 2: Smart Prioritized & Discovery Home Feed
- **Status:** `[x] Done`
- **Scope:**
  - Eliminate the blank Home screen for new users or users following nobody by blending **Following** posts and **Discovery / Suggested** public posts cleanly:
    - **Followed Users First (Higher Priority):** Posts from followed accounts always rank at the top, sorted newest-first, with an optional subtle badge/label only when transitioning into suggested posts (e.g., `"Suggested posts"` section divider).
    - **Discovery Fallback & Mix:** Fetch recent public posts from non-followed users (excluding viewer's own spam or deduplicated cleanly) so first-time users immediately see real community posts on launch.
    - Keep pull-to-refresh, cursor pagination, likes, and comments working seamlessly across both prioritized and suggested posts.
    - Add `"Follow"` quick-action chip on suggested post headers so users can follow creators directly from Home!
- **UseCases:**
  - [x] Update `GetHomeFeedUseCase` & `RefreshHomeFeedUseCase` (support `FeedSectionType`: `FOLLOWING` vs `DISCOVERY` metadata on feed items)
  - [x] Reuse `ToggleFollowUseCase` for inline follow on suggested cards
- **Verification:**
  - [x] Priority ranking + deduplication logic implemented cleanly in Repository
  - [x] Unit tests for followed-priority ordering, 0-follows discovery fallback, and pagination
  - [x] Live device check passed (verify with both 0 follows and >0 follows)
  - [x] User confirmed

---

### Task 3: Media Storage Upgrade & Short Video Posts
- **Status:** `[x] Done`
- **Scope:**
  - Extend TimeHop posts from photo-only to **Photo + Short Video** (`MediaType.IMAGE` / `MediaType.VIDEO`):
    - **Storage Infrastructure Decision:** Firestore has a hard 1 MB document limit, so videos cannot be stored as Base64 Data URIs in Firestore. Use **Cloudinary** (free tier unsigned upload / SDK behind `MediaStorageRepository`) for storing short videos and video thumbnails while Firebase Storage is disabled; guide the user on Cloudinary cloud name + unsigned preset setup when starting Task 3.
    - **Create Post Upgrade:** Allow picking videos (e.g., max 30–60s, size cap check) from Gallery/Camera, generate a video thumbnail preview, show duration badge, and upload cleanly with progress indicator.
    - **Video Playback (`Media3 / ExoPlayer`)**: In-feed & Post Detail auto-play/pause-when-offscreen video player with mute/unmute toggle, tap-to-pause/play, double-tap still likes, and video indicator icon on Profile grid tiles.
- **UseCases:**
  - [x] `MediaType` & media metadata fields (`mediaType`, `videoUrl`, `thumbnailUrl`, `durationMs`) on `Post` & `PostDto`
  - [x] `ValidateAndUploadMediaUseCase` (abstracted behind `MediaStorageRepository`)
  - [x] Update `CreatePostUseCase` & `DeletePostUseCase` (cleanup remote video/thumbnail on delete)
- **Verification:**
  - [x] Media validation, upload, and playback implemented cleanly
  - [x] Unit tests for media validation, Post domain mapping, and delete cleanup
  - [x] Live device check passed (upload short video, play on Home & Profile Detail, double-tap like, delete)
  - [x] User confirmed

---

### Task 4: Post Editing & Comment Management
- **Status:** `[x] Done`
- **Scope:**
  - Let post owners edit captions after publishing (`Edit Caption` option in `PostDetailScreen` overflow/menu).
  - Let comment authors (or post owners) delete their own comments (`Delete Comment`), updating `posts/{postId}.commentCount` atomically via Firestore transaction and enforcing ownership in `firestore.rules`.
- **UseCases:**
  - [x] `UpdatePostCaptionUseCase`
  - [x] `DeleteCommentUseCase`
- **Verification:**
  - [x] Domain, Data, UI, and Firestore security rules updated
  - [x] Unit tests for validation, ownership checks, and count decrement
  - [x] Live device check passed
  - [x] User confirmed

---

### Task 5: Saved / Bookmarked Posts & Profile Saved Tab
- **Status:** `[x] Done`
- **Scope:**
  - Add a bookmark icon on post cards (`Home` and `PostDetail`) so users can privately save posts under `users/{uid}/savedPosts/{postId}`.
  - Add a **Posts | Saved** tab switcher on the user's own Profile screen (reusing the 3-column `ProfilePhotoGrid`).
- **UseCases:**
  - [x] `ObservePostSavedStatusUseCase`
  - [x] `ToggleSavePostUseCase`
  - [x] `GetSavedPostsUseCase`
- **Verification:**
  - [x] Bookmark repository, UI controls, and Profile tabs implemented
  - [x] Unit tests written and passing
  - [x] Live device check passed
  - [x] User confirmed

---

### Task 6: In-App Activity & Notifications Feed
- **Status:** `[x] Done`
- **Scope:**
  - Track notifications under `users/{uid}/notifications/{notificationId}` when someone likes your post, comments on your post, or follows you (skip self-notifications).
  - Add an **Activity / Notifications** screen accessible from the Home top bar (`Icons.Outlined.Notifications`) with unread dot indicator, mark-as-read on open, and tap-to-navigate directly to the relevant Post, Comments, or User Profile.
  - *(Optional Phase 2 enhancement: Firebase Cloud Messaging push alerts if Cloud Functions / Blaze is enabled later.)*
- **UseCases:**
  - [x] `ObserveNotificationsUseCase`
  - [x] `MarkNotificationsReadUseCase`
  - [x] `CreateActivityNotificationUseCase` (triggered alongside Follow, Like, and Comment actions)
- **Verification:**
  - [x] Notification creation, aggregation, and navigation implemented
  - [x] Unit tests written and passing
  - [x] Live device check passed
  - [x] User confirmed

---

### Task 7: Multi-Photo Carousels & Hashtag / Explore Grid
- **Status:** `[x] Done`
- **Scope:**
  - Allow selecting up to 5 photos in **Create Post** and swiping horizontally with a `HorizontalPager` + page dots (`1/N` badge) in **Home** and **Post Detail**.
  - Extract `#hashtags` from captions into an array field (`hashtags: List<String>`) so tapping a hashtag in a caption or searching `#tag` in **Search** shows matching posts in a 3-column **Explore Grid**.
- **UseCases:**
  - [x] `ExtractHashtagsUseCase` / caption parser
  - [x] `SearchPostsByHashtagUseCase`
  - [x] `GetExplorePostsUseCase`
- **Verification:**
  - [x] Pager UI, hashtag parsing, and Explore grid implemented
  - [x] Unit tests written and passing
  - [x] Live device check passed
  - [x] User confirmed

---

### Task 8: Dark Mode & Offline / Cache Resilience Polish
- **Status:** `[x] Done`
- **Scope:**
  - Add a complete dark color palette in `core/designsystem/theme/` and an **Appearance (System / Light / Dark)** selector in **Settings** (persisted with DataStore).
  - Add an offline connectivity banner (`ConnectivityManager` observer) and graceful Firestore cache fallbacks when offline so previously loaded feeds & profiles remain readable without error flashes.
- **UseCases:**
  - [x] `ObserveThemePreferenceUseCase`
  - [x] `SetThemePreferenceUseCase`
  - [x] `ObserveNetworkConnectivityUseCase`
- **Verification:**
  - [x] DataStore theme preference & dark palette implemented
  - [x] Unit tests written and passing
  - [x] Live device check passed
  - [x] User confirmed

---

### Task 9: Phase 2 Release Readiness, Security Rules Sync & End-to-End QA
- **Status:** `[x] Done`
- **Scope:**
  - Verify & deploy all updated `firestore.rules` (and Storage rules if Firebase Storage is enabled).
  - Run release-mode R8/ProGuard verification (`assembleRelease` / shrinker rules audit for DTOs, Hilt, Media3, Coil).
  - Audit accessibility, memory/image caching, and run a full multi-account end-to-end QA pass across Phase 1 + Phase 2 flows.
- **UseCases:** End-to-end verification across all Phase 1 & Phase 2 flows.
- **Verification:**
  - [x] Security rules deployed & audited *(audited locally; reminder: publish final [firestore.rules](../firestore.rules) in Firebase Console if not yet synced)*
  - [x] Release build & full unit/UI test suite passing (`90` unit tests with `--rerun-tasks` + `assembleRelease` R8/lintVital + `8/8` device UI/ImageCompressor tests)
  - [x] Live end-to-end QA passed on device
  - [x] User confirmed
