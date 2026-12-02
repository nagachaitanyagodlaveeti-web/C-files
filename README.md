# CFiles

Android app (Kotlin + Jetpack Compose) with Firebase email login and a small file manager
(create / open / edit / save / delete text files).

## Build the APK

1. Open this folder in **Android Studio** (Koala or newer). Let it sync. It creates the Gradle wrapper for you.
2. Go to https://console.firebase.google.com -> **Add project**.
3. In the project: **Add app -> Android**, package name `com.cfiles.app`.
4. Download `google-services.json` and put it in the `app/` folder.
5. Firebase console -> **Authentication -> Sign-in method -> Email/Password -> Enable**.
6. **Build -> Build APK(s)**. The file appears in `app/build/outputs/apk/debug/`.

## Your 20-point checklist: what the app does

| Item | How it's handled |
|---|---|
| Real login / logout | Firebase Auth, session cleared on logout |
| Password reset | Firebase reset email (one-time, expiring link, done server-side) |
| Email verification | Required before the file screen opens |
| Loading / empty / error states | Spinner on buttons, empty-list message, clear error text |
| Form validation | Email format, password length and mix |
| Rate limiting | Firebase throttles server-side + 5 wrong tries = 60s client lockout |
| Wrong email vs wrong password | Same message, so accounts can't be probed |
| JWT / tokens / OTP / refresh | Managed by Firebase (signed, verified, rotated). No hand-made tokens |
| No tokens in localStorage | Firebase SDK stores them in app-private storage; backups disabled |
| No default admin / admin from frontend | No admin concept in the app at all |
| Delete account button | Re-asks password, then deletes |
| Path traversal | File names validated, can't leave the app folder |
| HTTPS only | cleartext traffic disabled |

## Still to do on your side

- Rate limiting, backups and row-level rules matter once you add a database (Firestore rules / Supabase RLS).
- Add a privacy policy and terms page before publishing.
- Files live in the app's private storage. Reaching the whole phone's storage needs
  `MANAGE_EXTERNAL_STORAGE`, which Google Play restricts. Say if you want that version.
