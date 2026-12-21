# Miko 4.0.3 permission-minimized sideload edition

## Purpose
This build variant is intended for direct sideload distribution. It removes the Android Accessibility Service declaration rather than attempting to reduce or disguise its permissions.

## Changes
- Removed the `.MikoAccessibilityService` service declaration from the application manifest.
- The manifest no longer binds an Accessibility Service or declares its accessibility metadata.
- Replaced the implementation with inert compatibility stubs so shared command-routing code cannot inspect or operate other apps.
- Disabled the bounded YouTube cross-app automation path with a clear user-facing explanation.
- Updated Settings and Phone Control screens to disclose that cross-app control is not part of this edition.
- Removed the now-unused Accessibility disclosure strings.
- Bumped version to 4.0.3 / versionCode 35.

## Preserved
The app's in-app chat, companion, floating overlay, voice features, notes, tasks, games, files and other in-app features remain in the build, subject to normal runtime permissions.

## Important limitations
- Miko cannot read other apps' screens, tap their controls, type into them, scroll them, or perform cross-app YouTube automation in this edition.
- This change does not remove unrelated permissions such as microphone, camera, notifications, overlay, or internet. Those remain only where other Miko features require them.
- Removing Accessibility Service access is expected to address the specific Play Protect sensitive-data warning shown for Miko, but does not guarantee Play Protect approval. Google may assess other permissions, behavior, signing, SDKs or reputation.
- Do not bypass a Play Protect warning if it persists.

## Release gates
- CI build succeeds for ARM64 and ARMv7.
- Inspect the built APK manifest to confirm there is no `android.accessibilityservice.AccessibilityService` service, `BIND_ACCESSIBILITY_SERVICE` permission binding, or accessibility-service metadata.
- Compare signing certificate against the user's installed Miko package before recommending in-place installation.
- Scan APKs and test on the user's Galaxy A31 / Android 12.
- Ask the user to report the exact Play Protect result.
