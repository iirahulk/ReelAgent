# ReelAgent (Samsung S24 · 9:16 AI Video Editor)

**ReelAgent** is a native Kotlin + Jetpack Compose Android app that picks videos from your **Gallery** or **Downloads** folder, analyzes them with a **Hybrid AI Agent** (offline smart rules + optional Gemini API), edits them into **9:16 (1080×1920)** vertical videos using hardware-accelerated **AndroidX Media3**, and saves the finished MP4 straight to **Samsung Gallery (`Movies/ReelAgent`)**.

## Features Included
1. **Smart 9:16 Framing** — Choose **Blur Fill** (blurred vertical background behind crisp original video) or **Smart Crop** (edge-saliency horizontal crop bias toward the action).
2. **Auto-Trim Silence & Slow Parts** — On-device audio RMS energy scanner detects pauses and trims dead air while preserving natural speech padding.
3. **Dynamic Zooms & Smooth Transitions** — Single-pass OpenGL ES 2.0 shader adds Slow Zoom In/Out, Punch In, Dip Fade, Flash Cut, and Zoom Pulse between clips.
4. **Auto-Captions & Opening Hook** — Styled Reels/Shorts-style captions rendered safely in the 9:16 vertical safe zone, fully editable before export.
5. **Color Grading** — Presets (`Auto Punchy`, `Cinematic`, `Warm Vibrant`, `Clean Bright`, `Moody`, `Natural`) auto-tuned from measured brightness & saturation.
6. **Background Music & Fade In/Out** — 4 offline copyright-free stereo WAV beats generated locally (`Upbeat Pulse`, `Chill Lo-Fi`, `Cinematic Pad`, `Soft Groove`), or pick any audio file from your phone, mixed with smooth fade-in and fade-out envelopes.

## Two AI Modes (Hybrid)
- **Offline Smart Mode (Default, Free, No Internet):** Works completely on your Samsung S24 using audio energy analysis, scene-change detection, lighting analysis, and editable starter captions.
- **Gemini AI Mode (Optional):** Open **Settings** inside the app and paste your Gemini API key (default model `gemini-2.5-flash`). The agent sends up to 4 small keyframe thumbnails + the audio silence map to generate a smarter edit plan, visual captions, hook title, and reasoning. If offline or over quota, it falls back seamlessly to Offline Smart Mode.

## How to Install the APK on Samsung S24
1. Download or copy `app-debug.apk` to your Samsung S24.
2. Tap `app-debug.apk` in **My Files**.
3. If prompted, allow **Install unknown apps** for My Files (one-time toggle).
4. Tap **Install**, open **ReelAgent**, and pick a video from **Gallery** or **Downloads** (you can also share any video straight from Samsung Gallery → **Share → ReelAgent**).
5. After export, tap **Open in Editor / Share** if you want to add final touches in Samsung Studio, CapCut, Instagram Reels, or YouTube Shorts.

## How to Build From Source
- **Option 1 (Android Studio):** Open `/ReelAgent`, let Gradle sync, and click **Run** or **Build → Build APK(s)**.
- **Option 2 (Command Line):** With JDK 17+ and Android SDK 35 installed, run:
  ```bash
  gradle assembleDebug
  ```
  The APK is created at `app/build/outputs/apk/debug/app-debug.apk`.
- **Option 3 (GitHub Actions):** Push this repo to GitHub and download `ReelAgent-debug-apk` from the **Actions** tab.
