# Beanmark 0.1.0
Personal coffee wishlist, roaster bookmarks and purchased coffee collection. Kotlin / Jetpack Compose, Android 10+.

## Build on GitHub
1. Create a GitHub repository (private is fine).
2. Extract this ZIP. Upload the **contents** of the Beanmark directory, including `.github/workflows/build.yml`, to the repository root. You can also use Git from that directory: `git init -b main`, `git add .`, `git commit -m "Initial Beanmark"`, `git remote add origin YOUR_REPOSITORY_URL`, `git push -u origin main`.
3. Open Actions > Build Beanmark APK > Run workflow (or use the run triggered by the push).
4. When the build succeeds, open the run and download the Beanmark-APK artifact. Extract it to obtain app-debug.apk.
5. On Android, open the APK with your file manager and follow Android's installation prompts. Only install builds from your own trusted repository.

## Local development
Open in Android Studio with JDK 17, Android SDK 35 and Gradle 8.9. No Gradle wrapper is included; use installed Gradle 8.9 (`gradle :app:assembleDebug`) or generate a wrapper (`gradle wrapper --gradle-version 8.9`).

## Implementation and limits
Data is stored locally using SharedPreferences JSON (not Room). JSON backup import merges entries by ID, keeping existing entries. Product import reads Open Graph and product price meta tags; it cannot guarantee metadata from every site. Images are remote and may require internet. Search covers name, roaster, URL and notes, with alphabetical/recent sorting and collection tabs. Share a URL from Chrome to start an entry. No background price tracking, accounts or ads. This source has not been compiled or device-tested in the generation environment. Debug signing keys on ephemeral CI runners can differ across builds, so back up your data before uninstalling an older build if Android refuses an update. For stable upgrades, configure a persistent signing key privately.
