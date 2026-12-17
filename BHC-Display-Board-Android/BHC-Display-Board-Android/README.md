# Bombay High Court Display Board — Android Widget

A lightweight native Android app + Home Screen Widget that displays live **Court Room (CR No.)**, **Serial Number (SR No.)**, and **Judge's Name (Coram)** from `https://bombayhighcourt.gov.in/bhc/displayboard`.

## Features
- **Scrollable Home Screen Widget** showing CR No., SR No., and Judge's Name
- **One-Tap Refresh (`↻`)** right on the widget
- **Regular Auto-Updates**: every 15 minutes automatically via WorkManager, plus an optional **Live 1-Minute Refresh** switch inside the app for court hours
- **Courtroom Filter**: pin specific courtrooms (e.g., `3, 16A, 46`) or watch all active courts
- **One-Tap "Add Widget"** button inside the app

---

## Option A: Build the APK Free in the Cloud (No PC / No Android Studio Needed)
1. Create a free account at **github.com** and create a new repository (e.g., `bhc-widget`).
2. Extract this ZIP file and upload all files inside `BHC-Display-Board-Android/` (make sure the `.github` folder is included!) to your repository.
3. Open the **Actions** tab on GitHub → click **Build BHC Display Board APK** → click **Run workflow** (it also runs automatically on upload).
4. Wait ~2–3 minutes for the green checkmark, open the finished run, and download **BHC-Display-Board-APK** under **Artifacts**.
5. Unzip and install `app-debug.apk` on your Android phone (allow "Install unknown apps" when prompted).

## Option B: Build with Android Studio (PC / Mac)
1. Unzip this folder and open `BHC-Display-Board-Android` in **Android Studio**.
2. Wait for Gradle Sync to finish.
3. Connect your Android phone with USB Debugging enabled and click **Run ▶** (or click **Build → Generate App Bundles or APKs → Build APK(s)** to export `app-debug.apk`).

## Tip for Reliable Background Updates
After installing the app on your Android phone, open:
**Settings → Apps → BHC Display Board → Battery → Unrestricted**
