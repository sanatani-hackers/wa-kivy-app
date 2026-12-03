# Changelog

All notable changes to **WA power** (`kt.sanatani.wapower`) are documented here following [VERSIONING.md](../VERSIONING.md).

## [0.12.0] - 2026-12-03 (versionCode 13)
### Changed
- **Obsidian Crystal Glassmorphism Design System (`Theme.kt`, `WaGlass.kt`, `WaCommonUi.kt`):**
  - Added translucent Obsidian & Warm Gold frosted glass tokens (`GlassTop`, `GlassBottom`, `GlassChromeTop`, `GlassGoldTop`, `GlassHighlightEdge`, `GlassGoldEdge`, `GlassSheet`) preserving `>= 4.5:1` WCAG contrast (`TextMuted` calibrated to `#7D8390`) on AMOLED `#000000`.
  - Created GPU-cached `WaAmbientBackdrop` (`Modifier.drawWithCache` warm gold & slate radial depth orbs), `Modifier.waGlass(...)` (translucent frosted fill gradient + diagonal specular bevel rim), and `WaGlassCard` (with top specular light reflection sheen).
  - Upgraded `WaTabHeader`, `WaSectionCard`, `WaSearchBar`, `WaLabeledInput`, `WaFilterChip`, `WaSecondaryButton`, and `WaFlatMenuRow` icon tiles to refractive frosted obsidian glass.
  - Replaced opaque boxed `WaBottomBar` with a floating frosted obsidian glass capsule dock (`RoundedCornerShape(28.dp)`) with gold specular top edge + frosted active indicator pill, allowing scrolling `LazyColumn` feeds across Chats, Updates, Contacts, Calls, and Tools to glide smoothly underneath the floating dock via `LocalBottomOverlayPadding`.
- **Full-App Glassmorphic Screen Pass (`MainActivity`, `ConnectScreen`, `ChatsScreen`, `UpdatesScreen`, `ContactsScreen`, `CallsScreen`, `ToolsScreen`, `ChatDetailScreen`, `ActiveCallOverlay`, `ProfileAndSettingsScreen`, `ContactAndGroupInfoScreen`, `MediaViewerAndSheets`, `ChatDetailSheets`):**
  - **`ChatDetailScreen`:** Added translucent `WaAmbientBackdrop`, frosted obsidian top header + pinned message glass banner, crystal bevel-rimmed outgoing/incoming bubbles, floating glass date divider pill, frosted composer pill, and scroll-behind `LazyColumn` insets.
  - **`ActiveCallOverlay` & `CallsScreen`:** Added API 31+ blurred caller avatar ambient backdrop (`Modifier.blur`) with gradient scrim fallback for API 26–30, floating frosted glass bottom call control dock & mixer drawer, and frosted gold `ActiveCallCard` / minimized call banner.
  - Unified all `ModalBottomSheet` containers onto `WaColors.GlassSheet` across every screen.
- **Compiler Warning Fix:** Replaced deprecated `Icons.Rounded.ReplyAll` with `Icons.AutoMirrored.Rounded.ReplyAll` in `ToolsScreen.kt`.

## [0.11.0] - 2026-12-03 (versionCode 12)
### Changed
- **Complete Remaining-Screen UI Overhaul + Frosted Obsidian Chrome (`CallsScreen`, `ToolsScreen`, `ContactsScreen`, `ConnectScreen`, `WaCommonUi`):**
  - **`CallsScreen`:** Replaced boxy dialer & YouTube deck cards with a crisp WhatsApp Calls layout (`Calls` header + YouTube Deck sheet button, flat filter chips, clean recent call rows with callbacks, bottom-right squircle Gold call FAB -> New Call sheet, and dedicated Stream Deck modal sheet).
  - **`ToolsScreen`:** Replaced 6 heavy form cards with a sleek Protection quick-toggle card + flat WhatsApp-style menu rows (`WaFlatMenuRow`) opening focused modal bottom sheets for Universal AI, Call Guard, Auto-Responder, Reminders, and Session Backup, plus prominent In-App File Manager entry.
  - **`ContactsScreen`:** Moved the number registration checker into a sleek bottom sheet & squircle FAB, leaving clean searchable flat contact rows with `contentType` recycling.
  - **`ConnectScreen`:** Centered linked-companion hero header, status pill badge, unified `8-Digit Code / QR Code` pairing surface, 3-column telemetry bar, and bottom-sheet engine logs.
  - **`WaBottomBar`:** Added subtle frosted obsidian glass top hairline (`Brush.horizontalGradient` + translucent surface) while preserving 120fps scrolling.
- **Complete System Back Navigation Hierarchy (`MainActivity` + All Tabs & Chat):**
  - Fixed system Back button unexpectedly closing the app across sub-screens: pressing Back now cleanly minimizes active call overlay, closes emoji/reply/edit/search/selection states inside conversations, clears active search/filters on Chats/Updates/Contacts/Calls, returns from Updates/Contacts/Calls/Tools back to Chats (`MainTab.CHATS`), and exits only from the root Chats screen.

## [0.10.0] - 2026-12-03 (versionCode 11)
### Changed
- **120fps Smoothness & Native WhatsApp Feel Overhaul:**
  - **R8-Optimized Non-Debuggable Release Build (`app/build.gradle.kts`, `proguard-rules.pro`):** Built signed `release` APK (`isMinifyEnabled = true`, `debuggable = false`) eliminating Compose debug live-literals and ART debug interpreter overhead, while keeping the same debug signing certificate for seamless update installs.
  - **Shared Hardware Coil Image Pipeline (`WaApp.kt`, `WaCommonUi.kt`):** Added `ImageLoaderFactory` (`25%` memory cache + `64 MB` disk cache + hardware bitmaps + instant zero-fade avatar rendering) and exact pixel-sized `ImageRequest` downsampling inside `WaAvatar`.
  - **Zero-Alloc UI & Recomposition Isolation (`MainActivity.kt`, `WaCommonUi.kt`, `ChatsScreen.kt`, `ChatDetailScreen.kt`):** Moved tab/screen-specific `Flow` collections out of the `MainActivity` root into their own routes, cached `SimpleDateFormat` & `Calendar` in `ThreadLocal`, eliminated per-row `Regex`/`File.exists()` allocations during `LazyColumn` scroll, added `contentType` recycling to chat/message lists, replaced floaty bottom-tab fade/slide with instant WhatsApp tab switching, and tuned `175ms` horizontal push/pop chat navigation + no-bounce swipe-to-reply springs.

## [0.9.0] - 2026-12-02 (versionCode 10)
### Added
- **In-App File Manager (`WaFileManager` + `InAppFileManagerDialog`):**
  - Dedicated standalone file browser accessible from **Tools**, **Settings → Storage & File Manager**, **Contact/Group Info**, and **Status Vault** banner.
  - Shows total saved storage + ranked **per-contact filter chips** (`All Contacts` or any single contact with MB + file count) and **category filters** (`All | Photos | Videos | Voice & Audio | Documents | Status Vault | View-Once | Call Recordings`), plus search, open/share, single delete, and bulk filtered cleanup.
  - **Real-Time UI Separation:** Expired/older archived Status Vault updates (`> 24h`) and historical saved media stay out of the main live feed (`UpdatesScreen` / `ChatsScreen`) and remain neatly organized inside the In-App File Manager.
- **Full Feature Expansion from `NeonizeBridge` + E2E Protobuf:**
  - **Pin Message (`pinMessage`):** Pin messages (`24h / 7d / 30d`) / Unpin from Message Actions + sticky gold Pinned Message banner in `ChatDetailScreen`.
  - **Polls & Static Location (`PollCreationMessageV3` & `LocationMessage`):** Create & render multi/single-choice polls and location pin cards (`Open Maps`) directly from the chat attachment sheet.
  - **Group Admin Expansion (`setGroupPhoto`, `setGroupJoinApprovalMode`, `setGroupMemberAddMode`):** Admins can change group icon (auto-normalized 640x640 JPEG), require new-member join approval, and restrict member additions to admins.
  - **Account, Privacy & Utilities:** Global **Starred Messages** list, **Export Chat (`.txt`)** via Android ShareSheet, **Default Message Timer** (`setDefaultDisappearingTimer`), **Resolve Contact QR link** (`resolveContactQrLink`), **Message Yourself (`You`)**, **Group `@` Mention Autocomplete**, and **`"Read more"`** long-text collapse (`> 900` chars).

### Fixed
- **Hidden Vault Biometrics (`AndroidManifest.xml`):** Added missing `android.permission.USE_BIOMETRIC` and `USE_FINGERPRINT` permissions so `BiometricPrompt` unlocks Hidden Vault without security errors.
- **Profile & Group DP `"file is not an image"` Fix (`MediaAttachmentHelper.prepareAvatarJpeg`):** Decodes images with orientation handling (`ImageDecoder` on API 28+), flattens alpha onto opaque canvas, center-crops to `640x640`, and re-encodes fresh baseline JPEG (`< 220 KB`) matching WhatsApp's `w:profile:picture` validation.

## [0.8.0] - 2026-12-02 (versionCode 9)
### Changed
- **Final Mobile UI/UX Audit & WhatsApp Spec Parity Polish (`WaUxPolishHelper` + `WaDraftStore`):**
  - **Conversation Micro-UX:** Added tap-quoted-reply-to-jump with transient highlight flash (`1.6s`), deterministic per-sender color palette in group chats, member-name fallback subtitle in group headers, `15`-minute edit window guard in message actions, per-chat persistent composer drafts (`WaDraftStore`), and upgraded header/composer touch targets (`>= 44–48dp`).
  - **Chats List Polish:** Added WhatsApp-style flat top `Archived (N)` entry row when archived chats exist, `Draft:` indicator in chat previews, and an actionable `"Start chatting"` empty state.
  - **Updates Status Viewer & Info Polish:** Upgraded `FullscreenStatusViewerDialog` with a 5-second auto-advancing segmented progress bar, press-and-hold pause, tap left/right navigation, and deterministic text status palette; made contact/group hero avatars in `ContactAndGroupInfoScreen` tappable for fullscreen photo inspection.
  - **Release Hygiene:** Verified stable Compose `LazyRow`/`LazyColumn` item keys across all 16 UI files, zero debug `Log.d`/`println` leaks, full `64`-test regression suite, and clean APK v2 signature.

## [0.7.0] - 2026-12-02 (versionCode 8)
### Added
- **2-Way Live Call Audio/Video Engine (`libneonize.so` + `CallHardwareEngine` + `ActiveCallOverlay`):**
  - Added bidirectional caller audio (`AudioRecord` w/ AEC+NS capture -> `CallStartMicStream` + `AudioTrack` playback <- `CallStartRemoteAudioStream` with `MODE_IN_COMMUNICATION` earpiece/speaker routing).
  - Added live caller camera + remote H.264 video (`Camera2` H.264 `MediaCodec` encoder -> `CallStartCameraVideoStream` + `MediaCodec` H.264 decoder <- `CallStartRemoteVideoStream` rendered to full-screen `SurfaceView` with `setZOrderMediaOverlay(true)` local PiP preview and camera flip).
  - Built a unified Go-side **Call Audio Mixer** (`CallSetAudioMix` across `Mic only | Media only | Mic + Media` with `0–150%` Mic and Media gain sliders) plus **strict exclusive video lock** (camera locks automatically while video media plays; stopping video stops both video and its audio).
  - Upgraded `CallsScreen` with `All | Missed | Incoming | Outgoing` filter chips, `↙/↗` directional call indicators, resolved contact avatars/names, callback buttons, and live mixer controls, plus a full-screen minimizable `ActiveCallOverlay`.
- **Rich Grouped Notifications (`WaNotificationHelper` + `WaNotificationReceiver`):**
  - Posted grouped Android `MessagingStyle` notifications (`Direct Messages`, `Group Messages`, and `Protected Alerts`) with circular contact avatar icons, `Direct Reply` (`RemoteInput`), and `Mark as read`, automatically opening the tapped conversation in `MainActivity`.
  - Enforced strict **Hidden Vault privacy** on notifications (`"New hidden message"`, zero sender/body leak).

### Fixed
- **Clean Stop Lifecycle (`WaForegroundService` + `WaClientManager`):** Fixed race where tapping Stop briefly stopped the bot before the notification collector resurrected `"Engine idle"`; Stop now marks `manuallyStopped = true`, cancels the status collector, removes the foreground notification, and cleanly stops the service.
- **Linked Companion About Error (`ProfileAndSettingsScreen` + `WaRepository`):** Explained WhatsApp's `404` companion restriction on `SetStatusMessage` clearly instead of raw server errors, and added `25`-char name counter, `139`-char About counter, and standard WhatsApp About preset chips.

## [0.6.1] - 2026-12-02 (versionCode 7)
### Changed
- **WhatsApp Visual Parity Polish (`AMOLED #000000 + Warm Gold #E5C17B`):**
  - **Updates Screen:** Replaced boxed wrapper cards with WhatsApp's flat scrollable `Status`, `Channels`, and `Communities` layout plus dual bottom-right squircle FABs (`Text` pencil above Gold `Camera+`).
  - **Profile & Settings Screen:** Redesigned to match WhatsApp's "You" flat hero header (speech-bubble About pill, `88dp` avatar with unclipped Gold camera badge) and clean `66dp` icon-title-subtitle list rows opening focused bottom sheets; added automatic `wa.me/<digits>` QR fallback when WhatsApp Web companion devices reject `GetContactQRLink`.
  - **Contacts & New Chat Sheet:** Replaced clunky header chips with Search/Refresh icon actions, filtered out nameless raw `@lid` duplicates (`WaDisplayFormatter.isNamelessRawLid`), and upgraded the Chats `+` squircle FAB to a WhatsApp-style **Select contact** sheet with `New group` (`createNewGroup`) and `Message or call unsaved number`.
  - **Conversation Screen:** Tightened bubble density and darker contrast (`#2B2214` / `#1A1D21`), added inline trailing timestamps/ticks for short messages, standalone large emoji bubbles, `Media, links and docs` menu item, Camera shortcut inside the composer pill, and bright Gold Mic/Send circle.

## [0.6.0] - 2026-12-02 (versionCode 6)
### Added
- **5-Tab Bottom Navigation:** Reorganized primary navigation to `Chats | Updates | Contacts | Calls | Tools`, with a quick top-right Profile & Settings avatar shortcut on every tab.
- **Updates Tab (`UpdatesScreen`):**
  - **Status Rings, Auto-Vault & Status Upload:** View status updates passively without sending seen receipts via interactive fullscreen story viewer (`HorizontalPager` + `ExoPlayer` video), or publish your own **Text Status** (with AMOLED/Gold background swatches) and **Photo / Video Status** (`status@broadcast`).
  - **Channels (Newsletters):** Follow channels via invite link or JID, create new channels, browse channel post feeds with view counts, send quick reactions, mute/unmute, and unfollow.
  - **Communities:** Inspect parent communities and browse/open linked announcement and sub-groups (`getSubGroups`).
- **My Profile & Account Privacy (`ProfileAndSettingsScreen`):** Edit display name (`setPushName`), About bio (`setStatusMessage`), profile photo (`setProfilePhoto`), view/share/reset personal WhatsApp Contact QR code, configure official WhatsApp privacy settings (`Last seen`, `Online`, `Profile photo`, `About`, `Groups`, `Calls`, `Read receipts`), manage Blocked Contacts, and consolidate App Stealth / Ghost Controls cleanly without duplicate Privacy sections across Connect/Tools/Settings.

## [0.5.0] - 2026-11-29 (versionCode 5)
### Added
- **Multi-Select Chat Management:** Long-press chats to select multiple conversations with a contextual action bar supporting unlimited Pin/Unpin, Mute (`8 hours`, `1 week`, `Always`, or `Unmute`), Archive/Unarchive, Mark Read/Unread, Delete Chat confirmation, Select All, and Secret Vault Hide/Unhide.
- **Global & In-Chat Search:** Search bar on Chats now queries both conversations and message bodies across all non-hidden chats via Room, opening any message result directly inside its conversation; added an in-chat Search bar with match count and Up/Down message jump navigation.
- **Contact & Group Info Screen (`ContactAndGroupInfoScreen`):** Clean AMOLED + Warm Gold detail view accessed from chat headers and menu with quick Audio/Video/Search/Mute actions, live About/Bio + DP/Bio Time-Machine history, Disappearing Messages timer controls, Starred Messages sheet with jump-to-message, Block/Unblock, and **Media / Links / Docs** tabs.
- **Group Controls (`@g.us`):** Live participant list with Owner/Admin badges, Add participant picker, Admin member actions (Promote, Dismiss, Remove, Private Message), Admins-only messaging/edit toggles, editable group name & description, invite link copy, and Exit Group confirmation.

## [0.4.0] - 2026-11-29 (versionCode 4)
### Added
- Structured Attachment Bottom Sheet in conversations with dedicated tiles for Gallery (`PickVisualMedia`), Camera (`TakePicture` + `FileProvider`), Document, Audio, and Contact sharing.
- Media Caption Preview dialog before sending attachments, including an **HD Quality** toggle for images (`2560px @ 92%` vs standard `1280px @ 80%`).
- Hold-to-record Voice Notes (`VoiceNoteRecorder`) with haptic feedback, slide-left to cancel, slide-up to lock hands-free recording (Trash / Pause-Resume / live amplitude meter / Send PTT), OGG Opus encoding (`API 29+`) / AAC fallback, and 64-byte waveform upload.
- In-bubble interactive `VoiceNoteBubblePlayer` with shared `ExoPlayer`, 28-bar clickable waveform seekbar, duration display, and `1x / 1.5x / 2x` speed switcher.
- Contact Card (`vCard`) sending and bubble rendering (`ContactMessage`) with one-tap phone copy.
- Fullscreen pinch-to-zoom & pan Media Viewer (`HorizontalPager`, double-tap 1x/2.5x zoom, inline `ExoPlayer` video controller, Save to Gallery via `MediaStore`, and Android Share sheet via `FileProvider`).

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
