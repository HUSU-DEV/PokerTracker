# Poker Auto Tracker

A native Android application written in Kotlin that acts as a passive background Poker Auto Tracker. The app captures the screen while you play a poker game in the foreground, extracts game data (actions, cards, balance) using OCR and image processing, and logs it into a local Room database for later analysis.

## Features
- **Passive Background Tracking:** Runs as a Foreground Service to maintain activity while other apps are in use.
- **Media Projection:** Uses Android's MediaProjection API and ImageReader for real-time screen capture.
- **OCR Integration:** Leverages Google ML Kit (Text Recognition) for detecting actions like FOLD, CALL, RAISE, and WINNER notifications.
- **Custom Image Processing:** Implements fixed-region cropping to isolate player cards, board cards, and action buttons.
- **Template Matching:** Uses a lightweight pixel-comparison algorithm to detect card ranks with high precision.
- **Heuristic Agent:** Includes a state machine to track game stages (Pre-flop, Flop, Turn, River) and filter out noise.
- **Local Storage:** Persists hand history and session data using Room Database.
- **Modern UI:** Features a structured, real-time updated history table.

## Tech Stack
- **Language:** Kotlin
- **Min SDK:** 26 (Android 8.0)
- **Target SDK:** 35 (Android 15/16 ready)
- **Architecture:** MVVM (Service-driven)
- **Database:** Room
- **OCR:** Google ML Kit Vision

## Setup
1. Clone the repository.
2. Open in Android Studio (Ladybug or newer recommended).
3. Add rank templates (A.png, K.png, etc.) to `app/src/main/assets/templates/` for precise card detection.
4. Sync Gradle and run on a device (Android 14+ supported).

## Permissions
The app requires the following permissions:
- `FOREGROUND_SERVICE`: To run in the background.
- `FOREGROUND_SERVICE_MEDIA_PROJECTION`: For screen capture.
- `POST_NOTIFICATIONS`: For service visibility.
- `Media Projection`: Granted at runtime by the user.

## Disclaimer
This app is for analytical and tracking purposes only. It does not interact with any game client nor does it provide real-time strategic advice. Always check the terms of service of your poker platform.
