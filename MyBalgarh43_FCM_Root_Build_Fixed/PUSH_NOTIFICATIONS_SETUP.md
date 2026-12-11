# My Balgarh 43 – Push notifications deployment

This package contains the Android FCM app, matching Cloudflare website, Apps Script backend and deployment steps.

## A. Apps Script backend (do this first)
1. Keep your existing Google Sheet and its data. You already created the `FCMDevices` tab with `setupFCMDevices`; do not run `setup()` again.
2. In Apps Script `Code.gs`, replace the entire file with the ZIP-root file `Code_GS_FCM_Ready.txt`, then Save.
3. In Project Settings, enable “Show appsscript.json manifest file”. Replace its full contents with ZIP-root `appsscript.json`, then Save.
4. You already verified Firebase Cloud Messaging API is enabled. Ensure the Google account executing this Apps Script has a project role that includes `cloudmessaging.messages.create` (Firebase Cloud Messaging API Admin is sufficient; Project Owner normally has the permission).
5. Run `authorizeAll` once and accept permissions. It should log `Saari permissions OK`.
6. Deploy → Manage deployments → edit the existing Web app deployment → select **New version** → Deploy. Keep **Execute as: Me** and **Who has access: Anyone**. Do not create a different URL; the website uses the existing `/exec` URL.

## B. Cloudflare Pages website
1. Extract the ZIP.
2. In `website-cloudflare`, upload the folder contents to the existing Cloudflare Pages project `mybalgarh43` (not the outer `website-cloudflare` folder itself).
3. This version waits briefly for the Android FCM token after staff login, then registers it through the authenticated Apps Script session. Normal browsers do not register as staff devices.

## C. Android APK
1. In the extracted ZIP, open `my-balgarh-43-android-main/MyBalgarh43_GitHub_Ready_Fresh`.
2. Copy the **contents** of `my-balgarh-43-android-main` (including `.github`) to the root of the existing GitHub repository `amarsthakur-dev/my-balgarh-43-android`. The folder `MyBalgarh43_GitHub_Ready_Fresh` must be at repository root, alongside `.github`.
3. Commit/push to `main`, or run GitHub → Actions → Build and Publish My Balgarh 43 APK → Run workflow.
4. Download `MyBalgarh43-debug-apk` from the successful workflow run. This is a debug-signed testing APK, not a Play Store release.
5. Install/update it on both the Super Admin phone and Parshad phone. Package ID remains `com.mybalgarh43.app`; install as an update over the same-signature existing test APK. If Android reports signature conflict, do not uninstall until app data/credentials are backed up and we decide the safest route.
6. Open each app, allow notifications, and sign in once using that phone's Super Admin/Parshad login. The authenticated login registers that phone's FCM token in `FCMDevices`.

## D. Test
1. Check `FCMDevices` has one row per logged-in staff device, with Role `admin` or `parshad`.
2. Submit a test complaint using a citizen account.
3. Both registered staff phones should receive the alert, including while the app is backgrounded. For a fully closed app, Android/FCM can show the notification from the system tray; battery restrictions or disabled notification permission can still delay/block it.
4. If no alert arrives, inspect Apps Script → Executions for `FCM send failed` and verify the `FCMDevices` rows and IAM role.

## Safety
- Do not run `setup()` again; it can alter initial admin setup and is not needed for this update.
- Do not publish or share service-account private keys. No private key is needed in this implementation.
- FCM send is best-effort: a notification error does not cancel a successfully submitted complaint.
- Do not change the existing Apps Script Web App URL unless we deliberately migrate it.
