# Kanakku Pulla (கணக்கு புள்ள)

An offline-first Android fixed-deposit organiser built with Kotlin, Jetpack Compose and Room (SQLite).

## Build an installable APK without Android Studio

This repository includes a GitHub Actions workflow that builds the Android APK in GitHub's cloud.

1. Create a **new empty GitHub repository** (for example, `kanakku-pulla`). Keep it private if you prefer.
2. On the new repository page, choose **Add file → Upload files**.
3. Upload the contents of this project folder (including the hidden `.github` folder). If using the ZIP, extract it first and upload the files inside the `KanakkuPulla` folder, not the outer folder itself.
4. Commit the files to the `main` branch.
5. Open the repository's **Actions** tab and select **Build Kanakku Pulla APK**.
6. If it did not start automatically, choose **Run workflow → Run workflow**.
7. Wait for the workflow to finish with a green check mark. Open the completed run and download the **KanakkuPulla-debug-apk** artifact.
8. Extract the downloaded artifact ZIP. It contains `app-debug.apk`.
9. Transfer `app-debug.apk` to the Android phone and open it. Android may ask you to allow installation from that source; enable it only for the file app/browser you used, then install.

The workflow uses Java 17, Android SDK 35 and Gradle 8.11.1. No Android Studio installation is needed on your computer.

## Included in this starter

- Local Room database for fixed-deposit records (no cloud account or network permission).
- Add FD form with bank, branch, reference, principal, annual interest rate, opening/maturity dates, payout frequency and Form 121 status.
- Dashboard totals for principal and estimated monthly interest equivalent.
- Group deposits by bank, expand/collapse bank groups, or switch to individual list.
- Sort by maturity, amount, interest rate or bank.
- Initial display settings entry point.

## Important limitations in this first starter

- Dates are currently entered as `YYYY-MM-DD` text; date pickers and stronger validation are still to be added.
- Monthly interest is an estimate calculated as principal × annual rate ÷ 1200. It is not a guaranteed bank payout. Actual payout can vary by bank, payout convention, compounding and tax deductions.
- The font-size setting is currently a UI placeholder; app-wide persisted font scaling is still to be implemented.
- Backup/restore, editing/deleting records, maturity notifications, PIN/biometric protection and receipt attachments are not yet implemented.
- Records are stored in the app's private internal database. Android app data can be lost if the app is uninstalled or app data is cleared. Do not enter important real financial records until backup/restore is implemented and tested.

## Package details

- Application ID: `com.kanakkupulla.app`
- Version: `0.1.0` (version code 1)
- Minimum Android: Android 8.0 (API 26)
