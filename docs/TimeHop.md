# TimeHop

A learning Android app that follows Instagram’s basic flow. The phone app is the current TimePassApp project. The name on screen is TimeHop.

This document is the plan we agreed on. Coding starts only after Firebase setup is finished, and then one task at a time. After each task you review it before the next task begins.

**Status:** Firebase configuration is in progress. No feature code has been written yet.

---

## 1. What we are building

TimeHop is a photo-sharing app for learning. Two people with accounts can sign in, post a photo, follow each other, and see those photos in a home feed.

It should feel familiar if you have used Instagram: light screens, a large photo, and a bottom bar. The name, icon treatment, and accent color belong to TimeHop.

Version 1 is the core only. Stories, Reels, and messages come later, in a future version, if you ask for them.

---

## 2. Decisions already made

| Topic | Choice |
| --- | --- |
| Platform | Android only. Keep this project. |
| Language and UI | Kotlin and Jetpack Compose, which the project already uses. |
| Who it is for | A learning app on your phone and the emulator. |
| Backend | Firebase, on the free Spark plan. |
| Firebase products | Authentication, Firestore (data), Storage (photo files). |
| Sign-in | Email and password, and Google sign-in. |
| Look | Light, photo-first, Instagram-like layout. |
| Accent color | Burnt coral `#C4553A` on the wordmark, links, and the selected tab. |
| App name on screen | TimeHop |
| Android package | Stays `sk.sksv.timepassapp` |
| Project folder and Gradle name | Stays TimePassApp |
| Accounts | Public. Follow happens immediately. |
| Posts in version 1 | One photo per post, plus a caption. |
| Comments | One flat list. No replies-to-replies. |
| Home feed | Posts from people you follow, newest first. |
| Search | Find people by name or username. |

---

## 3. What version 1 includes

### Account

- Sign up with email and password.
- Sign in with email and password.
- Sign in with Google.
- Stay logged in after the app is closed.
- Log out from Settings.
- On email sign-up, choose a unique username and a display name.

### Profile

- Profile photo, display name, username, and bio.
- Counts for posts, followers, and following.
- A grid of that person’s photos.
- Edit your own profile.
- Open another person’s profile.
- Follow and unfollow.
- Open the followers list and the following list.

### Posts

- Pick one photo from the gallery or take one with the camera.
- Add a caption.
- The photo is stored in Firebase Storage. Firestore stores the link and the caption.
- The post shows on your profile and in the home feed of people who follow you.
- You can delete your own post.

### Home

Bottom tabs:

1. Home
2. Search
3. Create
4. Profile

The feed shows posts from people you follow, newest first.

Each post shows the author, photo, caption, time, like control, and comment control.

You can like by tapping the heart or by double-tapping the photo.

Pull to refresh. More posts load as you scroll.

If you follow nobody, Home tells you to find people in Search.

### Likes

- Like and unlike.
- A like count on the post.

### Comments

- Open a post to read comments.
- Add a comment.
- Comments are a single list, not nested replies.

### Search

- Search people by username or display name.
- Open a profile from the results.

### Settings

- Edit profile.
- Log out.
- Delete post stays available from your own post.

---

## 4. What version 1 does not include

These were discussed and left for a later version:

- Stories
- Reels and in-feed video
- Direct messages
- Push notifications
- Saved posts
- Multi-photo posts (carousels)
- Hashtags
- Locations
- Private accounts and follow requests
- Dark mode
- Explore ranking
- Ads, shopping, and live video
- Filters, stickers, and music

---

## 5. How the app is put together

The Android app talks to Firebase directly. There is no separate server to run.

- **Authentication** creates the account and keeps the session.
- **Firestore** stores users, follows, posts, likes, and comments.
- **Storage** stores the image files.
- Usernames are saved in lowercase so two people cannot take the same name.
- A person can change only their own profile and their own posts.

### Data we will store

**User**

- User id (from Firebase Auth)
- Email
- Username
- Display name
- Bio
- Profile photo link
- Created time

**Follow**

- Who follows whom

**Post**

- Author id
- Caption
- Photo link
- Created time
- Like count
- Comment count

**Like**

- Which user liked which post

**Comment**

- Author id
- Post id
- Text
- Created time

### Feed rule

Home loads posts written by people you follow. It does not show every post in the database. To see someone, follow them. Your own photos always appear on your profile.

### Security rules

Firestore and Storage can be created in **test mode** so the early tasks can read and write. Test mode is open for about 30 days. The first task that saves a user replaces those rules: only the signed-in user can edit their profile and their posts. Likes and comments are stored under the signed-in user.

### Android libraries we add as the tasks need them

The empty project already has Jetpack Compose and Material 3. Later tasks add only what that task uses:

- Navigation Compose, ViewModel, and a Firebase connection for the shell and accounts
- Google sign-in (Credential Manager) for task 3
- An image loader (Coil) when profile photos and post photos appear
- CameraX when taking a photo in the create-post task
- Paging when the home feed needs to load in pages

---

## 6. Firebase setup (in progress)

Do this in the browser before task 1. Use the free Spark plan. The same project serves the emulator and a debug build on your phone.

### 6.1 Create the project and register the Android app

1. Open https://console.firebase.google.com and sign in.
2. Create a project named **TimeHop**. Google Analytics can stay off.
3. Add an Android app.
4. Package name: `sk.sksv.timepassapp`
5. Nickname: TimeHop
6. Add both debug fingerprints from this PC:

SHA-1:

```
BD:D9:C5:DD:18:5B:F8:E7:6A:AB:BD:E4:2E:49:B4:0E:4C:A6:23:D5
```

SHA-256:

```
16:A5:B6:81:95:35:A1:0B:14:0E:32:5C:2E:4B:B1:CB:6B:09:77:D2:6D:F3:5E:DB:4A:8C:A6:7D:1E:BD:D8:09
```

7. Download `google-services.json`.
8. Save it as:

`D:\Android App\TimePassApp\app\google-services.json`

Do not rename the file. Tell me when it is in that folder. You do not need to paste the file into chat.

If Google sign-in fails later, add the fingerprints again, download a new `google-services.json`, and replace the file.

### 6.2 Authentication

1. Build → Authentication → Get started.
2. Sign-in method → enable **Email/Password**. Leave email-link sign-in off.
3. Enable **Google**. Choose your email as the support email and save.

### 6.3 Firestore

1. Build → Firestore Database → Create database.
2. Start in **test mode** for this learning project.
3. Location: **asia-south1 (Mumbai)**. This cannot be changed later.

### 6.4 Storage

1. Build → Storage → Get started.
2. Same location, test mode, so photo uploads work while we build.

### 6.5 Skip for version 1

Cloud Functions, Analytics, and Cloud Messaging are not required for the task list below.

---

## 7. Implementation steps

Twelve tasks. We finish them in this order. After a task is done, you say whether it is what you wanted. The next task starts only after that.

| Step | Name | What you will be able to do when it is done |
| --- | --- | --- |
| 1 | App shell | See the TimeHop name, light theme, coral accent, and four tabs: Home, Search, Create, Profile. The screens behind them are empty. |
| 2 | Email accounts | Connect Firebase. Sign up, log in, stay logged in, and log out with email and password. |
| 3 | Google sign-in | Use “Continue with Google” on the same login screen. |
| 4 | Profiles | Save username, display name, bio, and photo. Edit profile. See post, follower, and following counts. |
| 5 | Follow | Follow and unfollow. Open followers and following lists. |
| 6 | Create a post | Choose one photo from the gallery or camera, add a caption, and upload it. |
| 7 | Your grid | See your photos on your profile. Delete your own post. |
| 8 | Home feed | See posts from people you follow, newest first, with pull to refresh and load more. Empty home explains how to find people. |
| 9 | Likes | Like, unlike, double-tap, and see the like count. |
| 10 | Comments | Open a post and add a comment. |
| 11 | Search | Find people by name or username and open their profile. |
| 12 | Settings pass | Log out from a clear Settings place, with edit profile and delete post easy to find. |

### Working rule

1. You finish the Firebase steps in section 6 and confirm `app/google-services.json` is in place.
2. Task 1 starts only when you say to start it.
3. Each later task waits for your review of the one before it.

---

## 8. Where we are now

- The product decisions in sections 2, 3, and 4 are confirmed.
- You are doing the Firebase configuration in section 6.
- The next thing you tell me is that `google-services.json` is in the `app` folder.
- The next thing I build, after you approve it, is task 1 (the app shell).
