# Miko 5.1 — Play Protect and privacy audit

Audit date: 2026-12-26
Branch: `miko/5.1-phone-aware`
Scope: static source review of the Android manifest, capability flavor manifests, Accessibility service configuration and implementation, wake-word service, one-shot screen-capture flow, provider transport and encrypted provider-key storage.

## Findings

### 1. Capability split
The common app manifest contains the ordinary companion permissions: display-over-other-apps, foreground services (including microphone and special-use types), notifications, Internet/network state, microphone and camera.

The `core` flavor sets `PHONE_CONTROL_ENABLED=false` and does not merge the Accessibility service declaration. The `phoneControl` flavor sets it true and adds `.MikoAccessibilityService` with Android's `BIND_ACCESSIBILITY_SERVICE` permission and the service metadata. This is the important distinction for diagnosing a Play Protect block associated with Accessibility access.

The Core build still has microphone, camera, overlay and network capabilities. It is therefore permission-reduced, not permission-free, and this audit does not claim it will be accepted by Play Protect.

### 2. Accessibility behavior (Phone Control flavor only)
The service configuration now subscribes only to window-state changes; it can retrieve window content and perform gestures, and retains interactive-window retrieval because the implementation must distinguish the foreground app from Miko's own overlay. It no longer requests view-ID reporting, window-content-change events or view-focus events. The current event callback itself is a no-op. Explicit commands use the service to summarize visible non-password labels, tap a visible label, type into a focused non-password field, scroll, or invoke navigation actions. Trusted Actions defaults to off and must be enabled before cross-app taps and typing. The implementation does not itself send the accessibility tree to an AI provider.

This is a powerful Android capability and is the leading permission-related area to isolate when the warning is option 3. It is not proof that this caused the user's warning.

### 3. Microphone / wake word
The common manifest declares `RECORD_AUDIO` and microphone foreground-service capability. Wake-word listening is optional, uses sherpa-onnx keyword spotting on-device, and displays an ongoing notification with a stop action. Audio frames are consumed by the local keyword spotter; the wake-word service does not send raw microphone audio to the configured AI provider. Voice chat and wake-word listening are separate flows.

### 4. Screen capture
The screen-capture path uses Android MediaProjection consent and captures one frame. That JPEG is held in memory and is passed to the configured vision provider only when the user explicitly requests screen analysis. This is separate from the Accessibility service. Provider requests contain the user's prompt and recent chat context; image analysis includes the selected frame.

### 5. Network and credentials
Built-in provider URLs use HTTPS. Custom OpenAI-compatible endpoints are rejected unless they start with `https://`. Provider API keys are encrypted at rest with Android Keystore AES-GCM. This source review did not perform live packet capture or exhaustively enumerate network activity from every third-party library, so it does not certify all runtime network traffic.

### 6. Third-party runtime
The build downloads the sherpa-onnx Android AAR and packages an ONNX keyword model. The source review identifies these as the principal native/model dependencies in the build workflow. A complete SBOM, native-binary vulnerability scan and independent malware scan have not been performed.

## Build and verification gates

The CI workflow for this branch is configured to build Core and Phone Control for ARM64 and ARMv7, inspect the packaged manifests to ensure Core excludes `MikoAccessibilityService` while Phone Control includes it, and verify that release APK signing certificates match the permanent GitHub keystore.

A green CI build proves compilation, packaging, manifest assertions and signing checks only. It does not prove Play Protect acceptance, malware-free status, runtime correctness on a Galaxy A31, or that every third-party library is benign.

## Distribution guidance

- For a diagnostic sideload intended to isolate an Accessibility-related Play Protect block, use the **Core** variant, not Phone Control.
- Keep Play Protect enabled. Do not bypass a harmful-app warning.
- Do not uninstall an existing Miko installation to work around an update/signature problem.
- Do not claim that the Core variant is guaranteed to install. If Play Protect still blocks it, capture the exact warning and use Google's review/reporting path.
- Keep this PR separate and unmerged until the owner tests it on the Galaxy A31 / Android 12.
