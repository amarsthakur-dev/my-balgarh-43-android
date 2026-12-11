MY BALGARH 43 — FCM ROOT BUILD FIX

This archive is arranged for direct upload to the ROOT of the GitHub repository.
Do not upload the enclosing folder. Upload the CONTENTS of this archive to the repository root.

Important structure:
  build.gradle
  settings.gradle
  gradle.properties
  app/build.gradle
  app/google-services.json
  app/src/main/AndroidManifest.xml
  app/src/main/java/com/mybalgarh43/app/MainActivity.java
  app/src/main/java/com/mybalgarh43/app/Ward43MessagingService.java
  .github/workflows/build-apk.yml

The workflow now builds the project from repository root (working-directory: .),
and uploads app/build/outputs/apk/debug/app-debug.apk. It also checks required FCM files
exist before compiling.

Steps:
1. Download and extract this ZIP.
2. Open the extracted folder. Select ALL its contents, including the hidden .github folder.
3. Upload/replace those files at the root of amarsthakur-dev/my-balgarh-43-android.
4. Commit to main or run Actions > Build and Publish My Balgarh 43 APK > Run workflow.
5. Download the MyBalgarh43-debug-apk artifact.

This changes the Android repository build layout only. It does not modify the deployed website,
Apps Script, Firebase project, or Google Sheets. A successful build still needs on-device
FCM registration and delivery testing.
