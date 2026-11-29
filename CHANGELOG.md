# Changelog

All notable changes to **WA power** (`kt.sanatani.wapower`) are documented here following [VERSIONING.md](../VERSIONING.md).

## [Unreleased] - Step 2 (JNI Bridge + Room DB Foundation)
### Added
- Native JNI (`wa_jni.cpp` / `NeonizeBridge.kt`) protocol hooks for message editing/revoking/pinning, disappearing timers, user info, official privacy settings, blocklist management, profile photo/status/QR links, group administration, communities (`GetSubGroups`, `LinkGroup`, `UnlinkGroup`), channels/newsletters (`CreateNewsletter`, `FollowNewsletter`, `GetSubscribedNewsletters`, `GetNewsletterMessages`, `NewsletterSendReaction`, `NewsletterToggleMute`), and `RejectCall`.
- Expanded `DEFAULT_SUBSCRIBED_EVENTS` to cover privacy settings, blocklist updates, newsletter live updates, star/pin/archive/mute sync actions, and contact bio/DP changes.
- Room database `MIGRATION_1_2` adding starred/forwarded/timestamp/platform fields, disappearing/community chat fields, `profile_history`, `scheduled_messages`, `newsletters`, `newsletter_messages`, and `blocked_contacts` tables.
- Added `FileProvider` configuration and runtime declarations for `RECORD_AUDIO`, `CAMERA`, and `MODIFY_AUDIO_SETTINGS`.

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
