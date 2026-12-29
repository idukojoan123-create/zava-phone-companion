# ZAVA Phone Companion

A native Android companion for ZAVA, built with Kotlin and Jetpack Compose.

## Version 0.3.0 upgrade
- Voice shortcuts can open the Android alarm setup and prefill a spoken time for review.
- Voice can open the phone dialer with a spoken number; the user must confirm the call.

## Version 0.2.0 upgrade
- Refined dark navy and blue visual design with a clearer assistant panel.
- In-app Google web search using the phone's internet connection.
- Dynamic app discovery: list launchable apps installed on the phone.
- Quick entry point to the existing ZAVA Telegram bot.
- Voice input, Android text-to-speech and local notes retained.

## Current scope and honest limitations
- The Telegram entry point opens the existing bot in Telegram; it is not yet an embedded authenticated bot chat.
- Web search requires an internet connection.
- App shortcuts only open apps installed on the phone.
- Full conversational AI inside the app, reminders, background assistant and deeper phone controls are future work and are not claimed as working.

## Build
Pushes to the default branch trigger GitHub Actions. The workflow builds a debug APK and uploads it as an artifact.
No API keys or paid services are required for this build.


## ZAVA Phone Companion 1.0.0

The 1.0.0 command center combines an animated home screen, installed-app library, voice-command shortcuts, web search, local notes, phone tools (Clock, timer, Calendar, camera, photos and dialer), and settings shortcuts. The Telegram assistant remains an external handoff; secure in-app AI chat is not yet connected. Build APKs with the GitHub Actions workflow.
