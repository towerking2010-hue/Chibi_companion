# Miko 5.0 — Complete Reimagining

## Product direction
Miko is a companion-first personal space, not a utility dashboard and not a generic chatbot. The app should feel like opening a small world that Miko inhabits.

## Visual identity
- Name: Miko
- Brand mark: a luminous four-point aurora star.
- Palette: warm porcelain (#F9F7FD), ink-plum (#2B2542), periwinkle (#6C5BD6), soft lilac (#B9A9F6), ice-cyan (#82CFE2), and blush (#F4A9CB).
- Retire the midnight/navy card-heavy visual system.
- Use spacious editorial hierarchy, light surfaces, subtle gradients, gentle motion and thumb-sized controls.
- Avoid dashboard grids, dense labels, excessive borders and repeated large cards.

## Character direction
Keep Miko recognisable as the user's silver-white-haired, blue-eyed chibi companion with a playful tsundere edge, but evolve her presentation into a polished aurora streetwear character: pearl-white and lavender layers, icy-cyan details, expressive eyes and a distinct star accessory. The new character sheet is the approved visual direction reference. The existing animated expression pipeline remains available during the migration; replace its artwork pack as a separate verified asset task rather than silently breaking animation.

## Information architecture
- **Home** — Miko's personal space, her expression, one primary invitation to talk, floating presence, and a tiny number of useful shortcuts.
- **Talk** — a conversation-first surface with one integrated composer, attachments and voice controls. Keep full chat history.
- **Studio** — the feature collection: tasks, notes, gallery, reader, games, files, tools and room. Group by intent instead of exposing every utility as a top-level destination.
- **You** — voice, presence, privacy, provider and app preferences in plain language.

## Feature principles
- Keep local-first conversation history and existing provider choices.
- Keep user-configured AI providers; don't invent a paid dependency.
- Keep voice input/output and optional offline wake word, with clear microphone controls.
- Keep tasks, reminders, notes, files, reader, games, gallery and companion room, but move them into Studio.
- Make the floating companion optional and lightweight.
- Keep cross-app Accessibility control absent from the sideload edition. Never re-add its permission to this branch.
- Do not claim screen automation in this edition.
- Prefer progressive disclosure: everyday actions first, advanced controls only when needed.
- Every permission must be explained at the point of use; no surprise prompts on first launch except essential Android runtime prompts.

## Performance and accessibility
- Target Galaxy A31-class hardware and Android 12.
- Avoid heavy always-running animations, large image decoding and unnecessary background services.
- Respect system font scaling, touch targets, contrast and reduced-motion preferences.
- Keep scrolling smooth and avoid loading all feature screens on Home.

## Migration scope
This branch is the new Miko 5.0 visual and interaction foundation. It deliberately leaves the previous 4.0.3 sideload release branch untouched. New work should migrate Studio, provider settings, room and floating companion surfaces to the same visual system, then replace the animated character asset pack and add character customisation only after memory/performance checks.

## Current implementation in this branch
- New light aurora visual tokens and Android theme.
- New star launcher mark wired into the application manifest.
- New floating four-destination navigation dock.
- New companion-first Home layout.
- New settings hierarchy and language.
- Softer conversation styling and a single integrated message composer.
- Accessibility-free sideload manifest and inert phone-control compatibility layer inherited from 4.0.3.

## Acceptance gates
- CI compiles ARM64 and ARMv7 variants.
- No Accessibility Service declaration or BIND_ACCESSIBILITY_SERVICE permission in merged manifest.
- Existing provider, conversation, voice, task, reminder, note, media, reader, game and floating companion flows remain reachable.
- Manual visual review on Galaxy A31 / Android 12, including keyboard, scrolling, font scaling, overlay and permission prompts.
- No release APK is called final until signing continuity and on-device install are verified.
