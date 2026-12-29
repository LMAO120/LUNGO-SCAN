# LingoScan AI — Android source project

Minimal Android application built with Kotlin and Jetpack Compose.

## Included
- OCR from camera preview and gallery images using Google ML Kit Text Recognition (Latin script).
- Automatic source-language identification and manual source/target language selection.
- Translation using Google ML Kit on-device translation models.
- Speech input through Android speech recognition and spoken translation output through Android Text-to-Speech.
- Copy translated text.
- Persistent recent translation history (up to 50 entries) using SharedPreferences.

## Build an APK
1. Open this project folder in Android Studio (a recent version compatible with Android Gradle Plugin 8.7.3).
2. Install Android SDK Platform 35.
3. Allow Gradle to sync and download dependencies.
4. Select **Build → Build Bundle(s) / APK(s) → Build APK(s)**.

This environment does not contain Android SDK or Gradle, so an installable APK could not be compiled here. The ZIP contains the complete Android Studio source project.

## Important limitations
- "All languages" means all language codes exposed by the installed ML Kit Translate SDK, not every language in existence. The app language list is generated from that SDK.
- OCR currently uses ML Kit's Latin recognizer. For non-Latin scripts (e.g. Chinese, Japanese, Korean, Devanagari), add the corresponding ML Kit text-recognition packages and route images to the right recognizer.
- First translation for a language pair may download a model and needs an internet connection. Once downloaded, on-device translation can work offline.
- Speech recognition availability and supported speech languages depend on the Android device and its installed speech service.

## Build APK automatically with GitHub Actions

1. Upload this project folder to a GitHub repository (the `LingoScanAI` folder contents should be at repository root).
2. Open the repository's **Actions** tab and select **Build LingoScan AI APK**.
3. Choose **Run workflow**. The workflow also runs automatically when you push to `main`.
4. When the run succeeds, download the `LingoScanAI-Android-APK` artifact. It contains `app-debug.apk`.

The app's `minSdk` is 23, so Android 10 (API 29) and later are within the declared compatibility range. The generated debug APK is suitable for testing/sideloading, not Play Store release signing.
