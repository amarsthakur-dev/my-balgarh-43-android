# My Balgarh 43 — Fresh Android app project

This repository contains only the Android WebView wrapper. The live website, Firebase project, Apps Script backend, and existing complaint data are not included or modified.

## Website

The app opens the current Cloudflare Pages website:

`https://mybalgarh43.pages.dev/`

The Android project is configured only for the current live website.

## Features in this wrapper

- Android application ID: `com.mybalgarh43.app`
- Minimum Android version: Android 7.0 (API 24); works on Android 10+
- Loads the live website on every fresh app launch (does not restore an old WebView page)
- JavaScript and DOM storage enabled for the web app
- File chooser support for website photo/file uploads
- Location permission bridge for website geolocation
- External links open in the phone's browser/apps
- Existing custom callback scheme `mybalgarh43://auth` retained for the site's app-login flow
- Back button navigates WebView history

## Build APK on GitHub

1. Create a new empty GitHub repository.
2. Upload the **contents of this folder** to the repository root (not the containing folder itself).
3. Open **Actions** and select **Build My Balgarh 43 APK**.
4. Click **Run workflow**. A push to `main` also starts a build.
5. When the run succeeds, open its summary and download `MyBalgarh43-debug-apk` under Artifacts.
6. Extract the artifact ZIP and install `app-debug.apk` on the Android phone.

No GitHub signing secrets are needed for a debug/testing APK.

## Important notes

- This is a debug APK for testing/sideloading. It is not a Play Store release APK.
- Debug builds use a debug signing key. A future production release needs a securely stored release keystore and a stable signing key.
- The native Google sign-in handoff expects the website to provide `app-login.html`, call `AndroidBridge.startGoogleLogin()`, and return to `mybalgarh43://auth?idToken=...&nonce=...`. The website must validate/consume the returned Firebase ID token through its existing secure flow. This Android wrapper alone cannot guarantee Google sign-in unless that website callback is implemented and tested.
- The app is a WebView shell; website features and server-side behavior remain controlled by the live Cloudflare website and existing backend.

## Publish APK to GitHub Releases

The workflow builds a debug APK and publishes/updates a GitHub Release with tag `latest` on every push to `main` or manual workflow run. The repository must allow GitHub Actions to write repository contents.

If the release is public, anyone can download the APK from the repository's Releases page. Direct latest-APK link for the website Download button:

`https://github.com/OWNER/REPOSITORY/releases/download/latest/app-debug.apk`

Replace `OWNER/REPOSITORY` with the actual GitHub account and repository name. Rename the APK to `MyBalgarh43.apk` in the workflow if using the matching direct link.

This build is debug-signed for sideload testing. Keep the same release signing key for future install-over updates; debug APK updates require the same debug signing identity.
