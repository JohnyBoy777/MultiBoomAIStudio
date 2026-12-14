# MULTI BOOM AI Studio 🎬

**Android 10+ · Kotlin / Jetpack Compose / Material 3 / Room · 0.1.0-alpha**

A standalone, local-first Russian-language animation studio for original children's series. This is a **source project, not a finished production application**. No prior user's repositories or applications were modified.

## What is actually implemented

| Feature | Status | Notes |
|---|---|---|
| Dark/light UI, drawer, navigation | In source | Compose UI |
| Many series, characters, reference images | In source | Stored locally in Room |
| Seasons, episodes, script descriptions | In source | CRUD through UI |
| Storyboard scenes and dialogue | In source | Manual editing and reorder |
| Local story idea assistant | In source | **Template**, not cloud LLM |
| Preview Russian dialogue | In source | Android system TextToSpeech, dependent on installed voice |
| Attach scene images | In source | Android Storage Access Framework |
| Local animated video | In source, **untested on device** | Ken Burns style image pan/zoom, AVC/MP4 **without audio**, max 90s |
| Save to gallery / share video | In source, **untested on device** | MediaStore `Movies/MultiBoom` and system share sheet |
| Persistent project storage | In source | Room database survives app restarts |
| Export/import project metadata | In source | JSON; images and videos are **not included** |
| Connected AI image/video generation | **Not implemented** | Requires provider credentials, legal rights, backend or secure account flow |
| Automatic voiced video including AAC | **Not implemented** | TTS preview works separately from MP4 |
| YouTube OAuth + uploading | **Not implemented** | Manual export and upload supported |
| Cloud job queue surviving app termination | **Not implemented** | Render history persisted, render itself is foreground-scoped |
| Automatic captions and monetization | **Not implemented** | No guarantees or false claims |

An APK **has not been compiled or run** in the assistant's current environment: Gradle/Android SDK and package download are unavailable there. The GitHub Actions build is included for a first real compiler pass, followed by device testing. Code not verified by Android compilation should not be described as ready to install.

## Install / build in GitHub

1. In GitHub, create a **new empty private repository** `MultiBoomAIStudio`. Do **not** initialize with a README.
2. Download and unpack this project's ZIP. From the directory containing `settings.gradle.kts`:
   ```bash
   git init
   git add .
   git commit -m "Initial standalone Multi Boom MVP"
   git branch -M main
   git remote add origin https://github.com/YOUR_USERNAME/MultiBoomAIStudio.git
   git push -u origin main
   ```
3. Go to **Actions → Build MULTI BOOM Android APK**. If the action passes, download **MultiBoomAIStudio-debug-APK** from the workflow run's Artifacts section.
4. Install the APK on an Android 10+ device. Test the five workflows in `docs/QA.md` before trusting the output.

For Windows, GitHub Desktop can upload the extracted folder to a new repository instead of using commands. Android Studio can also open the project directly; sync and build there.

## Architecture

- `data/StudioDatabase.kt`: Room entities and DAO for series/characters/episodes/scenes/render job history.
- `data/ProjectBackup.kt`: non-destructive JSON project export/import.
- `StudioViewModel.kt`: UI state, CRUD, local story draft and rendering orchestration.
- `MainActivity.kt`: native Compose Material 3 screens, responsive menu, file selection.
- `ai/StoryEngine.kt`: local *template* engine plus interface for future providers; no hidden external calls.
- `media/SpeechManager.kt`: device TTS preview.
- `media/VideoExporter.kt`: image pan/zoom rendered with Android bitmap and encoded via MediaCodec YUV420 to H.264 in an MP4 container.

## Technical caveats

- The local video encoder uses `MediaCodec` **YUV420Flexible input images** and may not be supported by all device encoders. An unsupported device receives an error rather than a false "success".
- The video export is a silent H.264 MP4, 640×360 or 1280×720, 12fps, up to 90 seconds. Frame generation is computationally expensive on older phones.
- Android may revoke persisted URI access if a chosen image is deleted or moved. JSON backup does not copy original media.
- Narration is audible in *preview only*. No synthetic character lip motion, no audio mixing.
- Offline scripted suggestions are deterministic templates, **not artificial-intelligence inference**.
- Google API credentials and paid AI subscriptions are neither requested nor embedded.
- Publishing content 'Made for Kids' depends on the actual audience and YouTube policy. Consult current YouTube requirements before manual uploading.
- Keep projects original and use owned/licensed character references, voices, and audio.

## Next engineering phases

1. First successful GitHub Action build, fix compiler errors, add instrumented UI tests.
2. WorkManager / durable render queue and robust hardware codec fallbacks.
3. AAC muxing, synchronized voice, subtitle tracks and local background sound.
4. A secure, separately deployed backend for LLM, image and video providers (with cost confirmation).
5. YouTube OAuth verified upload API with `status.selfDeclaredMadeForKids` and explicit user approval.
6. Production-grade artwork consistency, moderation, backups including owned media, and paid service budgeting.

This repository is standalone and can be extended without touching CryptoPulseWidget or Tarot Atlas.
