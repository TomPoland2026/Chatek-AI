# Chatek AI — voice assistant

A Polish-language voice assistant for Android and Windows, with local speech recognition and web-powered factual answers, without a generative LLM or mandatory paid API.

## UI refresh 2.7 / 1.1
A more focused conversation screen, accessible categorized tools, separate settings and clearer typography. Android retains its package ID and signing key.

## Features
- Configurable activation name (“Busia” or “Chatek”), voice acknowledgement, adjustable response window and microphone sensitivity.
- Concise answers, source links, “more” follow-up, Polish and English Wikipedia, page lookup and local history.
- Offline calculator, percentages, unit conversions, date tools and random draws.
- Android 2.6: background listening, alarms, timers, reminders, on-demand GPS and routes, nearby places, recipes, sports fixtures, events, films, TV, music, games, country and culture lookup.

## Installation
- Android 8+ (API 26): download [Chatek_AI_2.7.apk](downloads/Chatek_AI_2.7.apk) or the [Android Studio ZIP](downloads/Chatek_AI_2.7_Android_Studio.zip). To build from source, open [android/](android/) in Android Studio with JDK 17 and Android SDK 35. Build a debug APK with the Gradle wrapper. A self-signed build may not update an existing signed installation. Download the Polish ASR model and grant microphone access. Background use requires starting the visible foreground service; exact alarms, notifications and location require the relevant permissions.
- Windows 10/11 x64: download [Chatek_AI_Windows_1.1.zip](downloads/Chatek_AI_Windows_1.1.zip), fully extract it and start `START.bat`. Python 3.12, requirements and local Vosk model may be installed/downloaded on first run. Windows is not feature-identical to Android.
- See the detailed [Android](android/README_PL.md) and [Windows](windows/PRZECZYTAJ_PL.txt) documentation.

## Privacy and limitations
Audio recognition runs locally. Web queries and translated text may be sent to public services for online features; location is used only on demand and map queries can include coordinates. Local TTS depends on installed system voices. Network services can change or impose limits. Data can be incomplete or out of date; estimated driving routes do not include live traffic. Test the alarm on your device before relying on it. Automated tests passed in the original build environment, but full end-to-end testing on physical phones and Windows has not been completed.

Source available for review; a license for the original project has not yet been selected. Third-party components retain their own licenses. Report issues [here](https://github.com/TomPoland2026/Chatek-AI/issues).
