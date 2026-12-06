# Miko — Android companion

Miko is a native Android companion for Android 8+ with a floating chibi assistant, compact chat, local-first conversation history, and optional AI integrations.

## Miko 3.0 redesign

The 3.0 branch replaces the previous home and navigation experience with a companion-first interface:
- A focused home screen with Miko as the centrepiece, one primary chat action, a floating companion toggle, and two everyday shortcuts.
- Four clear destinations: Home, Chat, Library and Settings.
- A grouped Library for tasks, notes, files, downloads, gallery, browser, PDF reader, games, Miko's room, local media and phone controls.
- A small Settings hub with a dedicated natural-voice setup screen.
- A restrained midnight / silver-blue visual system instead of the previous neon-heavy treatment.
- A local-first conversation repository boundary between the chat UI and assistant routing.

Architecture and acceptance criteria: [docs/MIKO_3_0_REDESIGN_ARCHITECTURE.md](docs/MIKO_3_0_REDESIGN_ARCHITECTURE.md).

## Core capabilities

- Native Kotlin Android app; no WebView-based avatar.
- Floating chibi companion overlay with drag-to-position, saved position, double-tap quick chat, and Quick Settings tile.
- Local conversation history and basic offline responses.
- Optional cloud AI providers (Gemini, Groq, OpenRouter and custom OpenAI-compatible HTTPS endpoints); credentials are encrypted on-device.
- Tasks, reminders, notes, file access, downloads, gallery, web exploration, PDF reading, local media and mini-games.
- Japanese script recognition and English/Japanese response paths, with existing romaji handling in the assistant layer.
- Android assistant entry point and optional wake-word service.

## Voice

Miko 3.0 includes a Supertonic 3 / sherpa-onnx offline voice path:
- The natural voice model is **not bundled in the APK**. Open Settings → Voice and download it once while online.
- After installation, synthesis runs locally on the phone.
- If the model is absent or the engine fails, Android Text-to-Speech is used as an explicit fallback.
- The voice screen reports model state and playback errors; it does not call Android TTS the natural voice.
- English and Japanese script are supported by the configured model path. Romaji-only text may be detected as English by the current script-based language selector.

Runtime licensing: sherpa-onnx Apache-2.0. Supertonic model OpenRAIL-M. Review the model licence before redistribution.

## Build

Open this project in Android Studio with JDK 17 and allow Gradle sync. Build the ARM64 or ARMv7 product flavour. GitHub Actions builds debug APKs and permanently signed release APK artifacts for both supported ABIs.

## Device verification

CI compilation and APK packaging are not the same as physical-device validation. Miko 3.0 still requires installation and smoke testing on a Samsung Galaxy A31 running Android 12, especially:
- Floating overlay permission, summon/hide, saved position and double-tap quick chat.
- Chat history, screen capture, voice input and attachments.
- Natural voice model download, initialization, English/Japanese playback and Android fallback.
- Notifications, Quick Settings tile, assistant entry point and battery behaviour.

Do not mark the app device-verified until those checks have been completed on the phone.

## Privacy and permissions

Miko's local conversation, tasks, notes and settings are stored on-device. Cloud providers are optional and are not called until configured. Overlay, microphone, camera, notification and other Android permissions are requested only for the feature that needs them. Calls, messages, purchases, deletion and sharing remain under the user's direct control.
