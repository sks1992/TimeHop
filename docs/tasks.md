# TimeHop — Version 1 Task & Use-Case Tracker

**Architecture:** Clean Architecture + MVVM (`UI / Presentation` → `Domain [Models + Repository Interfaces + UseCases]` → `Data [Firebase DTOs + Mappers + Repository Implementations]`) with Feature-First packaging (`core/` + `feature/*`) and Hilt DI.

**Developer Workflow per Task:**
1. Implement Data, Domain (UseCases), and Presentation (ViewModel + Compose UI).
2. Write unit/UI tests for UseCases, ViewModels, and UI behavior.
3. Run tests and verify the feature live on device; fix any issue immediately.
4. Get user confirmation and mark the task `[x] Done` below before starting the next task.

---

## Overall Progress

| Step | Task | Status | Tests Passing | Live Verified |
| --- | --- | --- | --- | --- |
| 1 | App Shell & Clean Architecture Foundation | [x] Done | [x] | [x] |
| 2 | Email Accounts & Session Management | [x] Done | [x] | [x] |
| 3 | Google Sign-In | [x] Done | [x] | [x] |
| 4 | Profiles & Edit Profile | [x] Done | [x] | [x] |
| 5 | Follow & Unfollow + Lists | [x] Done | [x] | [x] |
| 6 | Create a Post | [x] Done | [x] | [x] |
| 7 | Profile Photo Grid & Delete Post | [x] Done | [x] | [x] |
| 8 | Home Feed (Followed Users + Pagination) | [x] Done | [x] | [x] |
| 9 | Likes & Double-Tap | [x] Done | [x] | [x] |
| 10 | Comments | [x] Done | [x] | [x] |
| 11 | Search Users | [x] Done | [x] | [x] |
| 12 | Settings Pass & Final End-to-End Verification | [x] Done | [x] | [x] |

---

## Detailed Task Breakdown

### Task 1: App Shell & Clean Architecture Foundation
- **Status:** `[x] Done`
- **Scope:**
  - Set up `core/` (`designsystem`, `model`, `common`, `firebase`) and `feature/` (`auth`, `home`, `search`, `create`, `profile`) packages with `data`, `domain`, `ui` layers.
  - Configure Hilt DI and Navigation Compose.
  - Light theme with burnt coral (`#C4553A`) accent, `TimeHop` branding, and bottom bar with 4 tabs (`Home`, `Search`, `Create`, `Profile`).
- **UseCases:** None (structural foundation).
- **Verification:**
  - [x] Implementation complete
  - [x] Navigation/UI tests written and passing
  - [x] Live device check passed
  - [x] User confirmed

---

### Task 2: Email Accounts & Session Management
- **Status:** `[x] Done`
- **Scope:**
  - Auth gate routing (logged-in vs logged-out), Email/Password Sign Up (with unique lowercase username + display name), Sign In, persistent session across app restarts, Log Out.
  - Save `User` document in Firestore and update Firestore/Storage security rules from test mode to authenticated rules.
- **UseCases:**
  - [x] `ObserveAuthStateUseCase`
  - [x] `SignUpWithEmailUseCase`
  - [x] `SignInWithEmailUseCase`
  - [x] `CheckUsernameAvailabilityUseCase`
  - [x] `SignOutUseCase`
- **Verification:**
  - [x] Implementation complete
  - [x] UseCase & ViewModel unit tests written and passing
  - [x] Live device check passed (sign up, log out, log in, restart persistence)
  - [x] User confirmed

---

### Task 3: Google Sign-In
- **Status:** `[x] Done`
- **Scope:**
  - Add "Continue with Google" on the login screen using Android Credential Manager and Firebase Auth.
  - Ensure first-time Google users complete unique lowercase username + display name setup and save their Firestore `User` profile.
- **UseCases:**
  - [x] `SignInWithGoogleUseCase`
  - [x] `CompleteProfileSetupUseCase`
- **Verification:**
  - [x] Implementation complete
  - [x] UseCase & ViewModel unit tests written and passing
  - [x] Live device check passed
  - [x] User confirmed

---

### Task 4: Profiles & Edit Profile
- **Status:** `[x] Done`
- **Scope:**
  - View own profile and other users' profiles (photo, display name, username, bio, post/follower/following counts).
  - Edit own profile (display name, bio, upload profile photo via gallery or camera to Firestore Data URI while on Spark plan, render with Coil).
- **UseCases:**
  - [x] `GetUserProfileUseCase`
  - [x] `UpdateProfileUseCase`
  - [x] `UploadProfilePhotoUseCase`
- **Verification:**
  - [x] Implementation complete
  - [x] UseCase & ViewModel unit tests written and passing
  - [x] Live device check passed
  - [x] User confirmed

---

### Task 5: Follow & Unfollow + Lists
- **Status:** `[x] Done`
- **Scope:**
  - Follow/unfollow button on other users' profiles with atomic follower/following count updates.
  - Followers list and Following list screens.
- **UseCases:**
  - [x] `ObserveFollowStatusUseCase`
  - [x] `ToggleFollowUseCase`
  - [x] `GetFollowersUseCase`
  - [x] `GetFollowingUseCase`
- **Verification:**
  - [x] Implementation complete
  - [x] UseCase & ViewModel unit tests written and passing
  - [x] Live device check passed *(Verified end-to-end after Task 11: Follow/Unfollow counts and Followers list confirmed between `@sandeep_kumar` and `@bdc_12`.)*
  - [x] User confirmed

---

### Task 6: Create a Post
- **Status:** `[x] Done`
- **Scope:**
  - Pick photo from gallery or capture with camera, add caption, compress and save `Post` in Firestore (while on Spark plan), and increment post count.
- **UseCases:**
  - [x] `CreatePostUseCase`
- **Verification:**
  - [x] Implementation complete
  - [x] UseCase & ViewModel unit tests written and passing
  - [x] Live device check passed
  - [x] User confirmed

---

### Task 7: Profile Photo Grid & Delete Post
- **Status:** `[x] Done`
- **Scope:**
  - Photo grid on Profile (newest first), single Post detail view, and Delete own post (deletes Firestore post and updates post count; Storage disabled on Spark plan).
- **UseCases:**
  - [x] `GetUserPostsUseCase`
  - [x] `GetPostByIdUseCase`
  - [x] `DeletePostUseCase`
- **Verification:**
  - [x] Implementation complete
  - [x] UseCase & ViewModel unit tests written and passing
  - [x] Live device check passed
  - [x] User confirmed

---

### Task 8: Home Feed (Followed Users + Pagination)
- **Status:** `[x] Done`
- **Scope:**
  - Home tab showing posts from followed users (newest first), pull-to-refresh, paginated load-more scrolling, and empty state guiding users to Search when following nobody.
- **UseCases:**
  - [x] `GetHomeFeedUseCase`
  - [x] `RefreshHomeFeedUseCase`
- **Verification:**
  - [x] Implementation complete
  - [x] UseCase & ViewModel unit tests written and passing
  - [x] Live device check passed *(Verified end-to-end after Task 11: followed user `@bdc_12` posts rendered newest-first on Home feed.)*
  - [x] User confirmed

---

### Task 9: Likes & Double-Tap
- **Status:** `[x] Done`
- **Scope:**
  - Like and unlike posts via heart control or double-tapping the photo, keeping like state and `likeCount` synchronized.
- **UseCases:**
  - [x] `ObservePostLikeStatusUseCase`
  - [x] `ToggleLikeUseCase`
- **Verification:**
  - [x] Implementation complete
  - [x] UseCase & ViewModel unit tests written and passing
  - [x] Live device check passed
  - [x] User confirmed

---

### Task 10: Comments
- **Status:** `[x] Done`
- **Scope:**
  - Open flat chronological comments list for a post, add a comment, and increment `commentCount`.
- **UseCases:**
  - [x] `GetPostCommentsUseCase`
  - [x] `AddCommentUseCase`
- **Verification:**
  - [x] Implementation complete
  - [x] UseCase & ViewModel unit tests written and passing
  - [x] Live device check passed
  - [x] User confirmed

---

### Task 11: Search Users
- **Status:** `[x] Done`
- **Scope:**
  - Search users by lowercase `username` or `displayName` and open their profile from the results.
  - **Reminder:** After Search works, test **Task 5** (Follow/Unfollow, follower/following counts, Followers/Following lists) and **Task 8** (confirm followed users' posts appear properly on the Home feed screen) end-to-end between accounts.
- **UseCases:**
  - [x] `SearchUsersUseCase`
- **Verification:**
  - [x] Implementation complete
  - [x] UseCase & ViewModel unit tests written and passing
  - [x] Live device check passed
  - [x] User confirmed

---

### Task 12: Settings Pass & Final End-to-End Verification
- **Status:** `[x] Done`
- **Scope:**
  - Dedicated Settings screen with Edit Profile and Log Out, verify Delete Post accessibility on own posts, and perform full end-to-end QA across all Version 1 flows.
- **UseCases:** Reuses `GetUserProfileUseCase`, `SignOutUseCase`, `UpdateProfileUseCase`, and `DeletePostUseCase`.
- **Verification:**
  - [x] Implementation complete
  - [x] Full unit & UI test suite passing (`65` unit tests across `24` suites)
  - [x] Live end-to-end walkthrough passed on device
  - [x] User confirmed
