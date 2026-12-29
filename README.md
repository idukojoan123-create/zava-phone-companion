# ZAVA Phone Companion

A native Android starter app for ZAVA. Built with Kotlin and Jetpack Compose.

## Current scope
- Launch supported apps installed on the device.
- Open the browser with a real web search.
- Voice input using Android speech recognition when available.
- Spoken replies using Android text-to-speech.
- Local notes saved on the device.
- Clear messages when an app is not installed or a capability is unavailable.

## Build
Pushes to the default branch trigger the GitHub Actions workflow in `.github/workflows/android-apk.yml`. It builds a debug APK and uploads it as a downloadable workflow artifact.

No API keys or paid services are required for this starter build.
