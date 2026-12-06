# Miko 3.0 — redesign and architecture

## Product direction

Miko 3.0 replaces the current multi-card, neon-heavy interface with a calm, companion-first experience. The silver-haired, blue-eyed chibi remains the visual centrepiece. Use restrained midnight surfaces, soft silver-blue accents, generous spacing, clear labels, and a small number of primary actions. Avoid decorative glyphs as labels, duplicate navigation, dense dashboards, and settings scattered through chat headers.

## Experience map

- **Home:** Miko, one primary action to chat, one floating-companion toggle, and two everyday shortcuts. Less-used features live in Library.
- **Chat:** persistent conversation, compact header, one composer, attachments grouped behind one attachment action, voice input as an optional action, and clear speech-engine status.
- **Library:** tasks, notes, games, files, gallery, downloads, reader, media, room and web exploration. The home screen must not expose every feature as a separate button.
- **Settings:** a short settings hub for voice, companion visibility and advanced configuration. Advanced controls are grouped into expandable sections and stay out of the everyday flow.
- **Navigation:** four text-only destinations (Home, Chat, Library, Settings). Feature screens share the same navigation; duplicate back-to-home buttons are removed.

## Architecture target

Keep Android overlay, notification, wake-word, assistant-role and Quick Settings integrations as platform adapters. Do not let UI Activities own business rules or directly construct network/voice engines.

1. **Presentation:** Activities and reusable view components render state and forward user intent. Chat text replies and screen analysis are delegated through the local-first conversation repository. Android permissions and platform lifecycle remain in the Activity/service adapters.
2. **Domain:** MikoOrchestrator and focused use cases own reply routing, action policy, voice selection, and companion lifecycle decisions.
3. **Data:** `MikoConversationRepository` owns chat history writes, text reply orchestration and screen-analysis persistence. Existing focused stores own encrypted provider credentials, memories, tasks, notes, preferences and imported assets. Keep the existing on-device-first data behaviour.
4. **Platform:** adapters isolate Android TextToSpeech, sherpa-onnx/Supertonic, AudioTrack, WindowManager overlays, speech recognition, screen capture and notifications.
5. **Background work:** model downloads and AI requests run off the main thread, expose progress/errors, support cancellation where possible, and never silently swallow failures.

## Voice reliability requirements

- Distinguish not installed, downloading, ready, synthesizing, failed, and Android fallback states.
- Never label Android TextToSpeech as Miko's natural voice.
- Queue speech requests rather than silently dropping a reply because another utterance is active.
- Surface initialization, synthesis and audio playback errors in settings and logs.
- Verify the model files and initialize the engine before reporting setup as complete.
- Keep Android TTS as an explicit fallback, not the default success path.

## Preservation and migration

Preserve working overlay drag/position, double-tap quick chat, Quick Settings tile, assistant entry point, local history, attachments, tasks, notes, games, reader, file access, encrypted cloud-provider keys, Japanese/romaji handling and the optional cloud-provider architecture. Move features behind a Library or settings destination rather than deleting them. Keep ARM64 and ARMv7 build flavours until device coverage is confirmed.

## Acceptance gates

- Clean debug and signed release builds for both ABIs (ARM64 and ARMv7).
- No regression in existing features; validate each destination and permission flow.
- Natural voice download, engine initialization, playback, fallback and Japanese/English tests are distinguishable.
- Galaxy A31 Android 12 installation and overlay/chat/voice smoke test.
- No claims of device verification until the owner confirms it on-device.
- Final release artifacts, version metadata, changelog, privacy/permission explanation and rollback path are present.