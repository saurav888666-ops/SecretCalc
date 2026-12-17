# SecretCalc (Android)

A simple Samsung-inspired calculator with a private encrypted file vault. Enter `0508` then `=` to open the vault.

## Build an APK with Android Studio
1. Install Android Studio (current stable) on a computer.
2. Extract this ZIP.
3. In Android Studio choose **Open** and select the extracted `SecretCalc` folder (the folder containing `settings.gradle`).
4. Allow Gradle sync and install any requested Android SDK Platform 35 / Build Tools.
5. Select **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
6. Android Studio will show a notification with **locate**. The APK is at `app/build/outputs/apk/debug/app-debug.apk`.
7. Transfer the APK to your phone, open it, and allow installation from that source if Android asks.

## Build without installing Android Studio (GitHub Actions)
1. Create a private GitHub repository and upload the contents of this folder.
2. Open the repository's **Actions** tab and run **Build Android APK** (or push to `main`).
3. Open the completed workflow run, scroll to **Artifacts**, and download `SecretCalc-debug-apk`.
4. Extract the downloaded ZIP; it contains `app-debug.apk`.

## Notes
- Vault contents are encrypted with AES-GCM using a key held in Android Keystore.
- Imported originals are not deleted. The app stores encrypted copies in its private app storage.
- Uninstalling the app or clearing its storage deletes the vault. Back up important originals elsewhere.
- This is a Samsung-inspired calculator, not Samsung's proprietary calculator app or an exact clone. The vault currently supports importing and deleting files; it does not yet include in-app photo/video preview or export.
