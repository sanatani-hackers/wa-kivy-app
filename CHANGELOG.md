# Changelog

All notable changes to **WA power** (`kt.sanatani.wapower`) are documented here following [VERSIONING.md](../VERSIONING.md).

## [0.3.0] - 2026-11-29 (versionCode 3)
### Added
- Native JNI (`wa_jni.cpp` / `NeonizeBridge.kt`) protocol hooks for message editing/revoking/pinning, disappearing timers, user info, official privacy settings, blocklist management, profile/status/QR links, groups, communities, newsletters, and `RejectCall`, plus Room database `MIGRATION_1_2` and `FileProvider` / mic / camera permissions.
- Overhauled Conversation screen with WhatsApp asymmetric bubbles (`#241F16` outgoing, `#141517` incoming), zero harsh borders, vector receipt ticks (`✓`, `✓✓`, gold `✓✓`), day date dividers (`Today`, `Yesterday`), and scroll-to-bottom FAB with unread counter.
- Full message interactions: haptic swipe-to-reply, quick/extended emoji reaction picker, message Edit (`BuildEdit`), Delete for me / Delete for everyone (`BuildRevoke`), single & multi-select Forward with optional **Hide "Forwarded" tag**, Star/Bookmark, Copy, and multi-select contextual top bar.
- Inline markdown formatting (`*bold*`, `_italic_`, `~strike~`, `` `mono` ``), clickable links, and cached OpenGraph link preview cards (`LinkPreviewFetcher`).
- Tappable `Deleted` / `Edited` / `Saved View-Once` capture pills opening full history bottom sheet, Protocol Info Inspector (IDs, timestamps, inferred sender platform), Per-Chat Privacy Overrides (**Blue ticks only after reply**, per-chat ghost read), and Silent Scheduled Messages composer/queue.
- Floating pill-shaped composer with quick emoji strip, schedule shortcut, and circular 48dp Send action button.

## [0.2.0] - 2026-11-29 (versionCode 2)
### Added
- AMOLED `#000000` + `#111214` tonal surface palette with `#E5C17B` Warm Gold accents and edge-to-edge `WindowInsets`.
- Redesigned Chats List with 48dp pill search bar, horizontal filter chips (`All`, `Unread`, `Groups`, `Archived`, `Status Vault`), 72dp borderless rows, and WhatsApp inline markdown previews.
- JID/@lid contact resolution and Status Auto-Vault (`status@broadcast` isolated from main chat list).
- App-Only DND WebSocket toggle, Biometric/PIN-gated Hidden Chats vault, unlimited local pinned chats, and Quick Chat/Call without saving contacts.

## [0.1.0] - 2026-11-28 (versionCode 1)
### Added
- Native Kotlin + Jetpack Compose + Go JNI (`libneonize.so` + `meowcaller`) Android release.
- Pairing (QR + 8-digit phone code), session backup/restore, Ghost Mode, Anti-Delete/Anti-Edit/Anti-ViewOnce, Universal AI assistant, and YouTube live voice/video call streaming.
