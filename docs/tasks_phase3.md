# TimeHop — Phase 3 (Version 3) Task & Use-Case Roadmap

**Status:** Completed (All Phase 3 Tasks 1–8 Done)  
**Architecture:** Clean Architecture + MVVM (`UI / Presentation` → `Domain [Models + Repository Interfaces + UseCases]` → `Data [Repository Implementations + DTOs + Mappers]`) with Hilt DI and Jetpack Compose.  
**Previous Phases:** See [tasks.md](./tasks.md) (Phase 1: Tasks 1–12) and [tasks_phase2.md](./tasks_phase2.md) (Phase 2: Tasks 1–9).

**Developer Workflow per Task:**
1. Implement Data, Domain (UseCases), and Presentation (ViewModel + Compose UI).
2. Write unit/UI tests for UseCases, ViewModels, and UI behavior.
3. Run all tests and verify the feature live on device; fix any issue immediately.
4. Get user confirmation and mark the task `[x] Done` below before starting the next task.

---

## Phase 3 Overview Table

| Step | Task | Priority | Status | Tests Passing | Live Verified |
| --- | --- | --- | --- | --- | --- |
| 1 | Stories (24-Hour Ephemeral Photo & Short Video Moments) | High | [x] Done | [x] | [x] |
| 2 | Full-Screen Short Video Feed (Reels / Vertical Player) | High | [x] Done | [x] | [x] |
| 3 | 1-to-1 Direct Messaging (In-App Real-Time Chat) | High | [x] Done | [x] | [x] |
| 4 | @Mentions, Threaded Comment Replies & Comment Likes | Medium | [x] Done | [x] | [x] |
| 5 | In-App Video Trimmer & Resilient Background Upload Queue | Medium | [x] Done | [x] | [x] |
| 6 | Safety Controls: Report, Block Users & Deep-Link Post Sharing | Medium | [x] Done | [x] | [x] |
| 7 | Account Security, Push Notifications (FCM) & Crashlytics Telemetry | Medium | [x] Done | [x] | [x] |
| 8 | Phase 3 Release Readiness: Signed AAB (`bundleRelease`), Baseline Profile & UI Suite | Final | [x] Done | [x] | Deferred |

---

## Detailed Phase 3 Task Breakdown

### Task 1: Stories (24-Hour Ephemeral Photo & Short Video Moments)
- **Status:** `[x] Done`
- **Scope:**
  - Add a horizontal Stories bar above the **Home Feed** showing your own **"Your Story"** ring (`+` add badge) followed by active stories from followed creators (unviewed coral gradient ring vs viewed muted ring).
  - Support capturing or picking a photo or short video (`<= 30s`) via Cloudinary under `stories/{storyId}` with `expiresAtMillis = createdAt + 24h`, filtering out expired stories automatically.
  - Build a full-screen **Story Viewer** with segmented top progress bars, tap left/right to jump previous/next, hold-to-pause, and a bottom **"Seen by"** viewer count sheet for your own stories.
- **UseCases:**
  - [x] `GetActiveStoriesUseCase` (group active non-expired stories by author, prioritized by unviewed first)
  - [x] `PublishStoryUseCase` (reuses `ValidateAndUploadMediaUseCase` + `StoryRepository`)
  - [x] `MarkStoryViewedUseCase` & `DeleteStoryUseCase`
- **Verification:**
  - [x] Stories repository, Cloudinary upload integration, `firestore.rules`, and Story Viewer UI implemented
  - [x] Unit tests for 24h expiry filtering, grouping order, and view tracking
  - [x] Live device check passed
  - [x] User confirmed

---

### Task 2: Full-Screen Short Video Feed (Reels / Vertical Player)
- **Status:** `[x] Done`
- **Scope:**
  - Add a dedicated **Videos / Reels** feed (`VerticalPager`) playing uploaded short videos full-screen with smooth snapping, preloading of the next clip, tap-to-pause/play, seekable scrubber bar, and mute/unmute state.
  - Overlay creator avatar + `@username`, inline **Follow** chip, caption with expandable text / clickable `#hashtags`, and vertical right-side actions (**Like**, **Comment**, **Bookmark**, **Share**).
  - Keep existing **Home** video feed playing cleanly without player resource leaks when switching between Home and Reels.
- **UseCases:**
  - [x] `GetShortVideosFeedUseCase` (paginated query for `mediaType == VIDEO` posts)
  - [x] Reuse `ToggleLikeUseCase`, `ToggleSavePostUseCase`, `ToggleFollowUseCase`, and `CreateActivityNotificationUseCase`
- **Verification:**
  - [x] `VerticalPager` Media3 player pool/lifecycle cleanup and overlay controls implemented
  - [x] Unit tests for video feed pagination and optimistic actions
  - [x] Live device check passed
  - [x] User confirmed

---

### Task 3: 1-to-1 Direct Messaging (In-App Real-Time Chat)
- **Status:** `[x] Done`
- **Scope:**
  - Add an **Inbox / Messages** icon in the Home top bar (with unread badge dot) and a **"Message"** button on other users' Profile screens.
  - Store conversations under `chats/{chatId}` (`participantIds`, `lastMessage`, `lastUpdatedAt`, `unreadCounts`) and messages under `chats/{chatId}/messages/{messageId}` (`senderId`, `text`, optional `sharedPostId`, `createdAt`), using deterministic `chatId` (`minUid_maxUid`).
  - Support real-time message streaming, automatic mark-read on open, and sharing any TimeHop post directly into a chat (`"Send to..."` sheet from post cards).
- **UseCases:**
  - [x] `ObserveInboxChatsUseCase` & `ObserveChatUnreadCountUseCase`
  - [x] `ObserveChatMessagesUseCase` & `SendChatMessageUseCase`
  - [x] `MarkChatReadUseCase` & `GetOrCreateChatUseCase`
- **Verification:**
  - [x] Chat Firestore repository, `firestore.rules` (participant-only access), and Inbox/Thread UI implemented
  - [x] Unit tests for deterministic chat IDs, message validation, unread counts, and post sharing
  - [x] Live device check passed across two accounts
  - [x] User confirmed

---

### Task 4: @Mentions, Threaded Comment Replies & Comment Likes
- **Status:** `[x] Done`
- **Scope:**
  - Upgrade captions and comments so typing `@` shows a live **@username autocomplete** popup matching real users, and saved `@username` mentions render in accent color and navigate directly to that user's Profile when tapped.
  - Support **1-level threaded comment replies** (`parentCommentId`, `replyCount`) with expandable `"View N replies"` rows and `"Replying to @user"` composer bar.
  - Let users **like/unlike comments** (`posts/{postId}/comments/{commentId}/likes/{uid}`) and trigger `MENTION` / `COMMENT_REPLY` activity alerts cleanly.
- **UseCases:**
  - [x] `ExtractMentionsUseCase` & `SuggestMentionUsersUseCase`
  - [x] `AddCommentReplyUseCase` & `ToggleCommentLikeUseCase`
- **Verification:**
  - [x] Comment nesting, mention extraction/autocomplete, and `firestore.rules` updated
  - [x] Unit tests for mention parsing, reply validation, and comment like counts
  - [x] Live device check passed
  - [x] User confirmed

---

### Task 5: In-App Video Trimmer & Resilient Background Upload Queue
- **Status:** `[x] Done`
- **Scope:**
  - Integrate **AndroidX Media3 Transformer** inside **Create Post** so if a user selects a gallery video longer than 60 seconds (or wants to trim a clip), a visual range slider lets them pick start/end timestamps (`<= 60s`) and transcode/trim locally before uploading to Cloudinary.
  - Add a persistent **WorkManager / foreground upload queue** so posting continues safely if the user navigates away or momentarily loses network, with clear retry/cancel controls on failed uploads.
- **UseCases:**
  - [x] `TrimVideoClipUseCase` (Media3 `Transformer` wrapper behind domain abstraction)
  - [x] `EnqueueMediaUploadUseCase` & `ObservePendingUploadsUseCase`
- **Verification:**
  - [x] Local video trimmer UI, `WorkManager` upload worker, and status banner implemented
  - [x] Unit tests for trim range validation (`1s..60s`) and queue state transitions
  - [x] Live device check passed
  - [x] User confirmed

---

### Task 6: Safety Controls: Report, Block Users & Deep-Link Post Sharing
- **Status:** `[x] Done`
- **Scope:**
  - Add a **Share** button (`Icons.Outlined.Share`) on post cards and Profile top bar using Android `Intent.ACTION_SEND` + custom `timehop://post/{postId}` / HTTPS **App Link** routing directly into `PostDetailScreen` or `ProfileScreen`.
  - Let users **Block / Unblock** accounts (`users/{uid}/blockedUsers/{targetUid}`) from Profile / Post overflow menus, automatically filtering blocked users' posts, comments, search results, and DMs.
  - Let users **Report** posts or comments (`reports/{reportId}` with reason selector: Spam, Harassment, Inappropriate Content) stored safely in Firestore.
- **UseCases:**
  - [x] `ToggleBlockUserUseCase` & `ObserveBlockedUserIdsUseCase`
  - [x] `ReportContentUseCase`
  - [x] `ParseDeepLinkUseCase`
- **Verification:**
  - [x] Manifest deep-link intent filters, block filtering across feeds/search/comments, and `firestore.rules` updated
  - [x] Unit tests for deep-link parsing, block filtering, and report validation
  - [x] Live device check passed
  - [x] User confirmed

---

### Task 7: Account Security, Push Notifications (FCM) & Crashlytics Telemetry
- **Status:** `[x] Done`
- **Scope:**
  - Upgrade **Settings -> Account** with Email Verification badge/resend action, **Change Password** (for email/password accounts), and **Delete Account** confirmation flow (re-authenticate + clean user metadata).
  - Integrate **Firebase Crashlytics** + **Firebase Analytics** (respecting privacy, non-PII screen/action events).
  - Wire **Firebase Cloud Messaging (FCM)** token registration (`users/{uid}/fcmTokens/{token}`) and local Android 13+ (`POST_NOTIFICATIONS`) permission prompt + notification channels for likes, comments, follows, and DMs *(note: server-side push dispatch triggers via Cloud Functions once Firebase Blaze is enabled)*.
- **UseCases:**
  - [x] `SendEmailVerificationUseCase` & `ChangePasswordUseCase`
  - [x] `DeleteAccountUseCase`
  - [x] `SyncPushTokenUseCase`
- **Verification:**
  - [x] Account management flows, FCM service + channels, and Crashlytics integrated
  - [x] Unit tests for password validation and account security UseCases
  - [x] Live device check passed
  - [x] User confirmed

---

### Task 8: Phase 3 Release Readiness: Signed AAB (`bundleRelease`), Baseline Profile & UI Suite
- **Status:** `[x] Done`
- **Scope:**
  - Expand automated Compose UI tests (`androidTest` with Hilt test module fakes covering Home, Create Post, Video Player, Search/Explore, Profile Saved tab, Activity, and Dark Mode) so end-to-end UI flows run deterministically without affecting live Firebase data.
  - Add **AndroidX Baseline Profile** module/profile generation for faster cold app launch and smoother scrolling.
  - Sync final `firestore.rules` (and `storage.rules` if applicable), verify release signing config guidance (`keystore.properties` template), and pass clean `:app:bundleRelease` (AAB) + full test suite.
- **UseCases:** End-to-end QA & store-ready build validation across Phases 1, 2, and 3.
- **Verification:**
  - [x] Hilt-backed Compose UI test suite passing
  - [x] Baseline Profile & `:app:bundleRelease` passing with zero shrinker regressions
  - [x] Security rules audited & synced
  - [ ] User confirmed *(live device test deferred by user)*
