# Miko 4.0.2 security review

## Scope

This review records the source-level hardening made for the 4.0.2 candidate. It is not a Google Play Protect verdict, a malware scan, or a claim that every dependency has been independently audited.

## Changes in this candidate

- Reduced the Accessibility Service event subscription to window-state changes. The service does not subscribe to continuous window-content-change or focus events.
- Removed the accessibility flags for reporting view IDs and retrieving interactive windows. The implementation uses the active window's visible node tree and does not query view IDs.
- Kept window-content access because explicit screen-inspection and user-requested control features need the active app's visible interface.
- Kept gesture support because the existing scroll command uses Android's accessibility gesture API when a scrollable node does not expose a scroll action.
- Expanded the in-app disclosure to explain that screen access is optional, user-enabled, request-driven, local to the device, and not automatically uploaded by the Accessibility Service. It warns users not to use the feature on sensitive screens.
- Incremented the candidate to version 4.0.2 / versionCode 34.

## Permission review notes

The manifest currently requests network access for configured AI providers and online functionality, microphone access for voice features, camera access for the camera feature, overlay access for the floating companion, notification access for foreground-service notices, and foreground-service permissions for the corresponding background features. These permissions should only be removed after tracing all call sites and verifying the associated feature behavior. This change intentionally does not remove permissions speculatively.

## Important implementation boundaries

- Password fields are excluded from Miko's text-entry and screen-summary traversal.
- Screen summaries and accessibility node traversal run locally in the app process. The Accessibility Service does not send screen nodes to an AI provider.
- Cross-app operations are initiated by explicit user requests. The current task runner implements a bounded YouTube search flow rather than unrestricted autonomous browsing.
- Sensitive tap labels use the existing confirmation flow.
- Android still requires the user to enable the Accessibility Service manually.

## Required verification before distribution

1. Run the Android CI build and unit tests for both ARM64 and ARMv7 variants.
2. Inspect the final APK manifest and native-library contents; confirm only expected permissions and ABIs are present.
3. Verify APK signing certificate continuity against the previously installed Miko build. A different signing key will prevent an in-place update.
4. Scan each final APK separately with a reputable multi-engine scanner and retain the exact SHA-256 values.
5. Test installation and all affected features on the Galaxy A31 / Android 12.
6. If Google Play Protect still says "Harmful app blocked", collect the exact APK hash and warning details. Do not assume this source change clears Google's classification.

## Known limitations

- This is a focused source-level review, not a complete third-party dependency audit.
- The sherpa-onnx AAR and its native libraries must be checked in the produced APK.
- The Google Play Protect classification is server-side and cannot be predicted from source review alone.
- No physical-device test or Play Protect reclassification is claimed by this document.
