# Miko 5.2 — UI makeover

## Scope
This branch layers a visual redesign over `miko/5.1-phone-aware`. It does not merge or rewrite the 5.1 phone-control work.

## Visual direction
- Midnight-first palette: deep navy surfaces, lavender/cyan accents, soft borders and restrained gradients.
- Dark is the default appearance to reduce glare. The existing System and Light options remain available in appearance settings.
- Reuse the existing Miko sprite renderer and character moods rather than replacing the character with emoji art.
- Keep controls touch-sized and layouts scrollable for compact Android phones.

## Navigation
The bottom dock now has five destinations:
1. Home
2. Talk
3. Space
4. Studio
5. You

Space now has its own persistent destination instead of being buried in the tools collection. Studio continues to expose the existing tools and collections. You contains companion, voice, appearance and phone-control settings.

## Screens updated
- Home: dark companion stage, existing animated Miko sprite, less oversized character area and darker profile/feature surfaces.
- Talk: consistent dark message bubbles and composer surfaces; existing AI, speech, attachment and screen-sharing behaviour is retained.
- Space: dark room palettes while retaining room themes, weather, activity, decorations and bond unlocks.
- Studio: active navigation destination and existing tasks, notes, files, downloads, gallery, reader, web, games and device controls.
- You: active navigation destination and existing appearance, voice, companion presence, memory, provider and phone-control settings.

## Implementation notes
- Shared appearance palette defaults to Dark for new installs; a user's saved theme preference remains authoritative.
- Existing users with a saved System or Light preference are not silently overwritten.
- No permissions, AI provider behaviour, screen capture flow, phone-control policy or data-storage model were changed by this UI pass.
- The MagicPath prototype workspace was inspected, but its external-agent API quota was exhausted (50/50). The Android-native implementation is being updated directly in this branch instead.

## Validation still required
- Android CI build and lint/compile checks.
- Visual review on a 360–412 dp wide device, including keyboard-open Talk layout and all five navigation destinations.
- Galaxy A31 / Android 12 device testing.
