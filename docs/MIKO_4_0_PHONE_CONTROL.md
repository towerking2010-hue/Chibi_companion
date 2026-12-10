# Miko 4.0 — Phone Control

Miko 4.0 adds a user-enabled Android Accessibility Service so the assistant can interact with supported controls in other installed apps.

## Setup

1. Install Miko 4.0 and open it.
2. Open Settings → Miko Control.
3. Choose **Review disclosure & enable Miko Control**.
4. Read the in-app screen-access disclosure. Choose **Not now** to decline, or **Agree & continue** to proceed.
5. Android Accessibility settings opens. Find **Miko Control** and enable it only if you agree to the described access.
6. Return to Miko. The Miko Control screen reports whether Android has enabled the service.

This is a separate permission from the floating overlay permission.

## Supported commands

- `open WhatsApp` — launches an installed app (the existing launcher intent route).
- `open YouTube and search for Counting Stars and play the first or second result` — runs the bounded YouTube workflow: opens YouTube, opens Search, enters the query, activates the visible keyboard Search/Go/Enter action, checks that the query appears in the results, then selects the first visible clickable matching title. It stops when a step cannot be verified. The selected result normally begins playback automatically; Miko does not claim that audio playback was heard or independently verified.
- `what's on my screen` — reads visible, exposed labels from the foreground app's accessibility tree.
- `tap Chats` / `click Search` — taps a visible control whose label matches.
- `type hello there` — enters text into the currently focused, non-password text field. It does not submit the form.
- `scroll down` / `scroll up` — scrolls the active screen.
- `go back`, `go home`, `open notifications`, `open quick settings` — invokes the corresponding Android global action.

For labels that look consequential (for example Send, Delete, Pay, Purchase, Call, Share, or Publish), Miko asks for a second confirmation. Say `confirm tap` only after checking the current screen, or `cancel action` to cancel. The confirmation expires after 45 seconds.

## Boundaries and privacy

- Android requires the owner to enable the Accessibility Service manually. Miko cannot silently grant itself this permission.
- The service reads the current accessibility tree only when a screen-reading or control command is requested; it does not maintain a transcript of screen events or upload screen contents.
- Password fields are excluded from Miko's text-entry target and screen summary.
- Some apps expose little or no accessibility information. Protected, secure, DRM, banking, custom-drawn, and certain system screens may block reading or interaction.
- This is not unrestricted remote control. Android, individual apps, and the device manufacturer retain control over protected operations.
- Miko does not silently send messages, make calls, purchase items, publish posts, or delete data. Review consequential actions in the app before confirming.
- The first implementation is command-driven. It includes one bounded multi-step workflow for YouTube search and result selection; other apps use screen-label matching and direct actions, not a general autonomous agent that can reliably complete every arbitrary multi-app workflow.

## Device acceptance

CI compilation is not device verification. Test on the Samsung Galaxy A31 / Android 12:
- Enable and disable Miko Control in Android Accessibility settings.
- Try a visible button tap, text entry, scrolling, Back/Home, and notification shade.
- Test at least two apps from different developers, including one newly installed app.
- Confirm password fields are not targeted and sensitive buttons request confirmation.
- Confirm Miko remains stoppable and the floating companion still works.

## Hands-free wake phrase (without Android default assistant)

Miko does not need to be selected as the phone's default Digital Assistant app. In Miko → Settings → Voice, the user can enable an on-device wake phrase and choose either **Hey Miko** (recommended) or **Miko** (shorter, with a higher chance of accidental activation). The microphone foreground-service notification remains visible while wake-word detection is enabled.

When the selected phrase is detected, Miko opens the floating quick-chat panel directly through the overlay service. The listener then re-arms for the next wake phrase. This requires microphone permission and Android's Display over other apps permission. If overlay access is unavailable or Android blocks the service start, the notification provides a manual Talk to Miko fallback. Wake-word matching runs locally; it does not upload microphone audio to a cloud wake-word service.

The Android assistant role, ASSIST intent activity, and VoiceInteractionService registration are not part of the setup anymore. Wake phrase activation is independent of Google's or Samsung's default assistant selection.


## Accessibility disclosure and Play policy notes

Miko is a general-purpose companion, not an accessibility tool whose primary purpose is assisting people with disabilities. The service therefore does not declare `android:isAccessibilityTool="true"`. Before opening Android Accessibility settings, Miko displays a separate in-app disclosure and requires the user to choose **Agree & continue**. **Not now** leaves the service disabled and the user can revisit the disclosure later.

When a user requests a screen-reading or control task, Android exposes visible text, labels and control structure to Miko. The accessibility service and bounded task executor process that screen information on-device; they do not send it to an AI provider or keep a screen-history log. Password fields are excluded from Miko's extraction and text-entry paths, but other private information may be visible. Users are warned not to use the feature on banking, payment, authentication or other sensitive screens.

Miko's cross-app actions are command-driven and bounded. The current multi-step workflow is a fixed YouTube search-and-select script; it is not a general autonomous agent that plans arbitrary actions. The user enables the Android service manually and remains able to disable it in system settings.

Google Play distribution still requires the developer to complete any applicable AccessibilityService declaration, Data safety and privacy-policy requirements, and provide the review demonstration requested by Play Console. This code change does not itself constitute Google approval or a Play Protect reclassification.
