# Miko 5.1 — Phone awareness and control

## Interaction model

Miko uses two separate Android capabilities:

1. **Accessibility service (opt-in):** reads the foreground app's exposed accessibility tree and performs narrowly scoped actions only after the user enables Miko Control in Android Settings.
2. **MediaProjection (one-shot):** Android displays its screen-sharing consent UI when the user chooses Share my screen in chat. Miko captures one frame, analyses it with the configured vision provider, clears the in-memory image after analysis, and stops the projection.

Neither capability runs as a hidden continuous screen recorder.

## Supported chat commands

- `what's on my screen`, `describe my screen`, `read this screen`
- `open WhatsApp` (or another installed app by its launcher name); ordinary app launching does not require Accessibility permission and works for apps that expose a launcher activity
- `scroll up`, `scroll down`
- `go back`, `go home`
- `open notifications`, `open quick settings`
- `tap Search`, `click Settings` (requires Trusted Actions; sensitive labels are refused)
- `type hello there` (requires Trusted Actions; only a focused non-password field; does not submit)
- Bounded YouTube search-and-select workflow (requires Trusted Actions; stops when a step cannot be verified)

Commands are deterministic and bounded. Miko does not infer arbitrary screen coordinates or run open-ended scripts.

## Safety boundaries

- Ordinary app launching uses Android launcher intents and does not require Accessibility permission. Apps without a launcher activity cannot be opened by name.
- The owner must open Android Accessibility settings and enable Miko Control manually.
- The in-app disclosure explains that screen labels and control structure become available to Miko on-device.
- Screen reading occurs in response to a user request; no screen-event transcript is kept.
- Password fields are excluded from screen summaries and text entry.
- Miko refuses automated taps for labels associated with sending, deleting, paying, purchasing, calling, sharing, publishing, and similar consequential actions.
- Typing never presses Send/Submit. The user reviews and submits.
- Banking, authentication, payment, DRM, secure and custom-drawn screens may expose no usable accessibility information and should not be used for this feature.
- The user can disable the service in Android Accessibility settings at any time.

## Architecture

- `MikoAccessibilityService`: Android bridge for visible labels, tap, focused text entry, scroll and global navigation actions.
- `MikoTaskExecutor`: deterministic command parser and bounded task runner, called before AI fallback by `MikoOrchestrator`.
- `MikoControlActivity`: permission disclosure and manual controls.
- `ScreenCaptureActivity` / `ScreenCaptureStore`: one-shot visual capture path.
- `MikoConversationRepository.analyzeScreenCapture`: sends a user-selected frame to the configured vision-capable provider. This is separate from the on-device accessibility-tree summary.

## Not yet claimed

- No unrestricted autonomous agent or arbitrary multi-app task planner.
- No background continuous screen understanding.
- No guaranteed control of every app; Android and individual apps can restrict accessibility.
- No physical Galaxy A31 / Android 12 validation until the owner tests the APK.
- The exact supplied circular Miko logo still needs its source image asset integrated into Android launcher resources.
