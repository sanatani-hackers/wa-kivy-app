# WA power (`kt.sanatani.wapower`) — Engineering Handoff Guide

**Last Updated:** 2026-12-03  
**Active Git Repository:** `wa_app/` (`origin`: `https://github.com/sanatani-hackers/wa-kivy-app.git`)  
**Active Branch:** `kotlin-native` (latest release: `v0.12.0` after `bb655b9`)  
**Frozen Legacy Branch:** `main` (`92a6fe7`, Python/Kivy v0.3.0 — reference only via `git show main:<path>`)  
**Current App Release:** `v0.12.0` (`versionCode = 13`, R8 Release APK w/ ART Baseline Profiles)  
**Latest Verified Local APK:** `/sdcard/Download/wa-power-v0.12.0.apk` (`13M`, SHA-256 `319c9c5d00826f8eaa8517272f8125953ccdefc3c49825ad1a2d4b2cfd932aa7`)  

---

## 1. Workspace Layout & Key Documents

### Parent Workspace (`/data/data/com.termux/files/home/whatsapp-chuuuu/`)
- `GEMINI.md` — Workspace rule pointing to `wa_app/` and requiring branch verification before edits.
- `VERSIONING.md` — SemVer + monotonic `versionCode` + `CHANGELOG.md` release checklist.
- **Reference WhatsApp UX & Feature Specs (provided by user):**
  - `whatsapp_ui_ux_spec.md` (628 lines)
  - `whatsapp_settings_profile_spec.md` (695 lines)
  - `whatsapp_ui_ux_gaps_and_deep_dive.md` (906 lines)
  - `whatsapp_user_features.md` (641 lines)
  - `whatsapp_features_spec.md` (954 lines)
- **Legacy Reference Artifacts:** `ss/` (screenshots), `plugins_manual/`, `waapp-0.1.0-arm64-v8a-signed.apk`, `waapp-0.2.0-arm64-v8a-signed.apk`.

### Active Android Project (`wa_app/`)
- `AGENTS.md`, `GEMINI.md`, `ARCHITECTURE.md`, `ROADMAP.md`, `FEATURES_INVENTORY.md`, `WHATSAPP_PARITY_AUDIT.md`, `CHANGELOG.md`
- `gradle/libs.versions.toml` — Version catalog (AGP `8.7.3`, Kotlin `2.0.21`, KSP `2.0.21-1.0.27`, Compose BOM `2024.10.01`, Room `2.6.1`, DataStore `1.1.1`, Coil `2.7.0`, Media3 ExoPlayer `1.4.1`, OkHttp `4.12.0`, Protobuf Lite `3.25.5`, ZXing `3.5.3`)
- `app/build.gradle.kts` — `compileSdk = 34`, `minSdk = 26`, `targetSdk = 34`, `abiFilters += "arm64-v8a"`, `ndkVersion = "28.2.13676358"`
- `app/proguard-rules.pro` — R8 keep rules for JNI (`NeonizeBridge`, `CallBridge`, `WaMediaTranscoder`), Protobuf Lite (`GeneratedMessageLite`), Room `@Entity`/`@Dao`/`@Database`, and Coroutines.

---

## 2. System Architecture & Complete File Inventory

**WA power** is a **pure Kotlin + Jetpack Compose + C++ JNI + Go (`whatsmeow`/`neonize`)** Android Linked-Companion WhatsApp client with zero Python/Kivy runtime overhead.

### A. Native Go Bridge (`wa_app/go_bridge/`) -> `libneonize.so` (`arm64-v8a`, `22.3 MB`)
- `go_bridge/build_so.sh` — Cross-compiles `neonize` v0.12.4 + `purpshell/meowcaller` (rewiring `hypermeow` imports to `whatsmeow@v0.0.0-20261116172437-19d61352436f`), adds RTP video keyframe micro-pacing, hooks `initCallClient`/`deleteClient` into `goneonize/main.go`, and outputs `app/src/main/jniLibs/arm64-v8a/libneonize.so`.
- `go_bridge/call_bridge.go` — VoIP/Video + live PCM/H.264 streaming engine:
  - Call lifecycle: `CallPlace`, `CallAnswer`, `CallDecline`, `CallHangup`, `RejectCall`
  - **2-Way Audio & Mixer:** `CallStartMicStream`, `CallStopMicStream`, `CallSetAudioMix` (`"mic"` | `"media"` | `"mix"` with mic/media gain scaling and mute/pause gating), `CallStartRemoteAudioStream` (TCP local relay to Android `AudioTrack`)
  - **Video & Strict Exclusive Video Lock:** `CallStartCameraVideoStream`, `CallStopCameraVideoStream`, `CallStartRemoteVideoStream` (TCP local relay to Android `MediaCodec`), `CallPlayAV`, `CallPlayAVStream`, `CallStopVideoStream` (`videoMediaActive` locks camera while video media plays; stopping video stops both video and its audio)
  - Recording & Reactions: `CallRecordAudio`, `CallRecordVideo`, `CallSendReaction`, `CallToggleVideo`, `CallListActive`
- `go_bridge/call_bridge_pcm_test.go` — Go unit tests (`TestLivePCMSourceLargeBuffer`, `TestLiveVideoSourceFraming`, `TestCallAudioMixerAndRemoteStreams`).

### B. C++ JNI & Kotlin Bindings
- `app/src/main/cpp/CMakeLists.txt` & `app/src/main/cpp/wa_jni.cpp` -> compiles `libwa_jni.so` (`dlopen`s `libneonize.so`, dynamically resolves optional symbols via `resolveOptionalSym`, dispatches native callbacks `onNativeQr`, `onNativeLoginStatus`, `onNativeEvent`, `onNativeLog`, `onNativeCallEvent`).
- `app/src/main/java/kt/sanatani/wapower/jni/NeonizeBridge.kt` — Kotlin JNI surface: pairing, messaging (`sendMessage`, `buildEdit`, `buildRevoke`, `pinMessage`, `buildReaction`), media upload/download (`upload`, `downloadAny`), presence, contacts/QR (`isOnWhatsApp`, `getContactQrLink`, `resolveContactQrLink`, `getUserInfo`, `setProfilePhoto`, `setPushName`, `setStatusMessage`), groups (`createGroup`, `getGroupInfo`, `updateGroupParticipants`, `setGroupName`, `setGroupPhoto`, `setGroupTopic`, `setGroupAnnounce`, `setGroupLocked`, `setGroupJoinApprovalMode`, `setGroupMemberAddMode`, `getGroupInviteLink`, `joinGroupWithLink`, `leaveGroup`), communities (`getSubGroups`, `getLinkedGroupsParticipants`, `linkGroup`, `unlinkGroup`), newsletters/channels (`getSubscribedNewsletters`, `createNewsletter`, `getNewsletterMessages`, `followNewsletter`, `unfollowNewsletter`, `newsletterToggleMute`, `newsletterSendReaction`, `newsletterMarkViewed`), privacy (`getPrivacySettings`, `setPrivacySetting`, `getBlocklist`, `updateBlocklist`, `setDisappearingTimer`, `setDefaultDisappearingTimer`), and call symbols.
- `app/src/main/java/kt/sanatani/wapower/jni/CallBridge.kt` — Kotlin JNI bindings for VoIP signaling & stream/mixer commands.

### C. Local Persistence (`app/src/main/java/kt/sanatani/wapower/db/`)
- `Entities.kt`: `ChatEntity`, `MessageEntity`, `ContactEntity`, `CallLogEntity`, `ProfileHistoryEntity`, `ScheduledMessageEntity`, `NewsletterEntity`, `NewsletterMessageEntity`, `BlockedContactEntity`, plus joined `ChatListRow`.
- `Daos.kt`: `ChatDao`, `MessageDao` (`observeAllStarredMessages`, `observeChatStarredMessages`, `observeDeleted/Edited/ViewOnceVaultMessages`, `getMessagesForChat`, `getMessagesWithMedia`, receipt rank upgrades, global search), `ContactDao`, `CallLogDao`, `ProfileHistoryDao`, `ScheduledMessageDao`, `NewsletterDao`, `BlockedContactDao`.
- `WaDatabase.kt`: Room v2 (`MIGRATION_1_2_SQL`).

### D. Core Engine, Media, Notifications & Utilities (`app/src/main/java/kt/sanatani/wapower/`)
- `WaApp.kt`: App entry point implementing Coil `ImageLoaderFactory` (`25%` memory cache, `64 MB` disk cache at `cacheDir/coil_image_cache`, hardware bitmaps, zero crossfade lag).
- `service/WaForegroundService.kt`: Foreground data-sync engine service (`NOTIFICATION_ID = 1001`, `ACTION_STOP` clean teardown w/ `isStopping` flag + collector cancellation to avoid `"Engine idle"` resurrection).
- `core/WaClientManager.kt`: Singleton lifecycle coordinator (`WaUiState` incl. `manuallyStopped` flag, App-Only DND, Hidden Vault PIN/JID state, OTA release check, media cache cleanup, diagnostics log export).
- `core/WaRepository.kt`: Main reactive protocol & business repository — event router (`handleProtoEvent`), presence/receipts, messaging, edits, revokes, pinning, polls (`PollCreationMessageV3`), locations (`LocationMessage`), contacts/profile/DP/privacy, groups/communities, status auto-vault + posting, channels, global search, chat export (`.txt`), and storage stats.
- `core/MessagePayloadExtractor.kt`: Unwraps `viewOnce`, `ephemeral`, `documentWithCaption`, `deviceSent`, `edited`, and extracts `text`, `image`, `video`/`ptv`, `audio`, `document`, `sticker`, `contact`, `poll`, and `location`.
- `core/ProtocolEventMappers.kt`: Protobuf -> Room mappers for history sync, chats, contacts, newsletters, blocklist, and profile history.
- `core/SyncStateMachine.kt` & `core/OutboundQueue.kt`: Multi-device sync readiness gating & outbound buffering.
- `core/GhostPolicy.kt`: Global + per-chat Ghost Read, Ghost Presence, Ghost Typing, Ghost View-Once, and Blue-Tick-After-Reply state.
- `core/MediaAttachmentHelper.kt`: vCard v3 builder/parser, photo compression (`HD` vs standard), **`prepareAvatarJpeg`** (`ImageDecoder` EXIF orientation -> alpha black flatten -> `640x640` square center crop -> baseline JPEG `< 220 KB`), camera temp URI, gallery saving (`MediaStore`), and Android ShareSheet intent (`FileProvider`).
- `core/VoiceNoteEngine.kt`: `VoiceNoteRecorder` (OGG Opus API 29+ / AAC fallback, pause/resume, live amplitude, 64-byte waveform) & `VoiceNotePlayerController` (`ExoPlayer`, `1x/1.5x/2x`, seek fraction).
- `core/WaFileManager.kt`: Dedicated media indexer classifying files across `media_cache/`, `status_vault/`, `view_once_inline/`, `call_recordings/`, and `call_tracks/` into 8 categories (`All | Photos | Videos | Voice & Audio | Documents | Status Vault | View-Once | Call Recordings`), per-contact size summaries, 24h archived flagging, search/filtering, and single/bulk deletion.
- `core/WaUxPolish.kt`: `WaUxPolishHelper` (deterministic 8-color group sender palette, 15m edit window & 60h revoke window guards, group member subtitle, status backdrop colors), `WaDraftStore`, `WaPinnedMessageStore`, `WaPollHelper`, `WaLocationHelper`.
- `core/WaNotificationHelper.kt` & `core/WaNotificationReceiver.kt`: Grouped Android `MessagingStyle` notifications (`wa_messages_v1`, `wa_groups_v1`, `wa_hidden_vault_v1`) w/ circular bitmap avatars, `FLAG_MUTABLE` `RemoteInput` direct reply, `Mark as read`, notification-tap deep linking (`EXTRA_OPEN_CHAT_JID`), and discreet `"New hidden message"` vault privacy.
- `core/ChatSearchHelper.kt`, `core/LinkPreviewFetcher.kt`, `core/UpdatesAndProfileHelper.kt`, `core/WaDisplayFormatter.kt`.

### E. Calling & Power Features
- `WaMediaTranscoder.java`: Hardware `MediaExtractor`/`MediaCodec` -> raw 16kHz mono PCM & Annex-B H.264 transcoder for in-call media streaming.
- `calls/CallController.kt`, `calls/CallHardwareEngine.kt`, `calls/CallGuardEngine.kt`, `calls/YouTubeInnerTube.kt`: Full VoIP call orchestration, `AudioRecord` (AEC+NS) + `AudioTrack` (`MODE_IN_COMMUNICATION`, speaker/earpiece routing), `Camera2` H.264 encoder & decoder to `Surface`, YouTube search/stream extraction, queue, and Call Guard automation.
- `features/`: `PowerConfig.kt`, `AiAssistantFeature.kt`, `AntiDeleteHandler.kt`, `AntiViewOnceHandler.kt`, `AutoResponderFeature.kt`, `CommandRouter.kt`, `ReminderFeature.kt`, `SessionBackupManager.kt`.

### F. Jetpack Compose UI (`app/src/main/java/kt/sanatani/wapower/ui/`)
- `ui/theme/Theme.kt`: AMOLED Obsidian `#000000`, Obsidian Crystal Glass tokens (`GlassTop`, `GlassBottom`, `GlassChromeTop`, `GlassGoldTop`, `GlassHighlightEdge`, `GlassGoldEdge`, `GlassSheet`), Warm Gold `#E5C17B`, bubble tokens (`#2B2214` / `#1A1D21`).
- `ui/components/WaGlass.kt`, `WaCommonUi.kt` & `WaMarkdown.kt`: GPU-cached `WaAmbientBackdrop`, `Modifier.waGlass` (translucent gradient + specular bevel rim), `WaGlassCard`, floating frosted glass capsule `WaBottomBar` w/ scroll-behind `LocalBottomOverlayPadding`, frosted `WaTabHeader`/`WaSearchBar`/`WaFilterChip`/`WaFlatMenuRow`, pixel-sized `WaAvatar`, `ThreadLocal` cached date/time formatters, rich inline markdown & clickable `LinkAnnotation.Url` spans.
- **Root Activity:** `MainActivity.kt` — edge-to-edge host, route-isolated `Flow` collection (prevents root recomposition storms), instant tab switching, `175ms` horizontal chat push/pop transitions, `ActiveCallOverlay` + minimized call return banner, `InAppFileManagerDialog` trigger, and complete system `BackHandler` stack (`overlayCall` minimize -> chat sub-states -> detail/info/settings -> tab filter/search -> non-Chats tab to `Chats` -> exit).
- **Screens & Dialogs (`ui/screens/`):**
  - `ChatsScreen.kt` (72dp rows, `Draft:` preview, flat top `Archived (N)`, multi-select action bar, Global Chats+Messages search, Live 24h Status Vault filter w/ File Manager link, biometric/PIN Hidden Vault, Select Contact / New Group / Unsaved Number / QR Lookup / Message Yourself sheets)
  - `ChatDetailScreen.kt`, `ChatDetailSheets.kt`, `MediaViewerAndSheets.kt` (sticky Pinned Message banner, reverse-layout message list w/ `contentType` recycling, swipe-to-reply no-bounce spring, tap quoted reply to jump & flash, `@` mention autocomplete, `"Read more"` collapse, inline voice waveform player, PTT hold-to-record + lock, HD caption preview, Poll & Location composers/cards, fullscreen pinch-zoom gallery pager, captured Deleted/Edited/View-Once & Protocol info sheets)
  - `UpdatesScreen.kt` (WhatsApp flat Status/Channels/Communities layout, auto-advancing 5s segmented Ghost status viewer w/ hold-to-pause & left/right tap, Text/Media status upload, Channel feed & Community sub-groups)
  - `ContactsScreen.kt` (flat contact rows w/ `contentType`, filter chips, squircle FAB + Number checker bottom sheet)
  - `CallsScreen.kt` & `ActiveCallOverlay.kt` (flat Recent calls list w/ `↙/↗` + callbacks, squircle New Call sheet, YouTube Stream Deck modal sheet, fullscreen Video PiP call UI w/ `Mic | Media | Mix` audio mixer & camera lock)
  - `ToolsScreen.kt` (Protection toggle card + flat `WaFlatMenuRow` hub opening AI, Call Guard, Auto-Responder, Reminders, Backup sheets + File Manager)
  - `ProfileAndSettingsScreen.kt` ("You" flat hero header, QR share/fallback `wa.me/<digits>`, Name/About counters + presets, Official Privacy + Default Disappearing Timer, Blocked contacts, Ghost toggles, Storage/File Manager, Global Starred Messages)
  - `ContactAndGroupInfoScreen.kt` (clickable fullscreen hero DP, Mute/Disappearing/Starred, Export Chat `.txt`, Saved files filter shortcut, Media/Links/Docs tabs, Group icon editor, Join Approval, Admins-only add/message/edit, Member management)
  - `InAppFileManagerDialog.kt` (per-contact + 8-category file explorer, search, open/share/delete/bulk cleanup)
  - `ConnectScreen.kt` & `SubScreens.kt` (linked companion hero setup w/ 8-digit pairing code + QR card, backup restore, telemetry strip, bottom-sheet logs).

---

## 3. Verified Build, Test & Release Playbook

### Important Environment Quirks (GitHub Codespace `glowing-winner-q7wxv64qww6xc9v77` — upgraded to `standardLinux32gb`, 4 cores / 16 GB RAM)
1. **Default JDK 25 crashes Gradle Kotlin DSL (`IllegalArgumentException: 25.0.5.0.2`).** Always export JDK 17 explicitly:
   ```bash
   export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64
   export PATH="$JAVA_HOME/bin:$PATH"
   ```
2. **Gradle Memory & Workers (`4-core / 16 GB` `standardLinux32gb`):** On the upgraded 16 GB VM, `--max-workers=4 -Dorg.gradle.jvmargs='-Xmx4g -XX:MaxMetaspaceSize=768m' -Dkotlin.daemon.jvm.options='-Xmx3g'` completes `assembleRelease` cleanly in ~80s. (On an 8 GB VM, cap to `--max-workers=1 -Xmx1536m`.)
3. **Preserve `libneonize.so` on Codespace:** Codespace holds the freshly compiled `/home/codespace/wapower_src/app/src/main/jniLibs/arm64-v8a/libneonize.so` (`22,314,600` bytes). Upload tarballs excluding binaries/build dirs:
   ```bash
   tar --exclude='.git' --exclude='.gradle' --exclude='app/build' --exclude='app/.cxx' --exclude='libneonize.so' \
     -czf /tmp/wa_app.tar.gz -C /data/data/com.termux/files/home/whatsapp-chuuuu/wa_app .
   gh codespace cp -e -c glowing-winner-q7wxv64qww6xc9v77 /tmp/wa_app.tar.gz remote:/tmp/wa_app.tar.gz
   ```
   When rebuilding `libneonize.so` via `go_bridge/build_so.sh`, remember `pkill` caution (never `pkill -f` matching your own SSH command string) and sync the resulting `.so` back into local git before committing.
4. **Release APK Signing & Verification:**
   - `release` build type uses `signingConfig = signingConfigs.getByName("debug")` so users can **update cleanly over existing installs** without uninstalling, while benefitting from **R8 minification + non-debuggable ART + Baseline Profiles** (`13M` vs `34M`).
   - Verify SHA-256 matches Codespace (`app/build/outputs/apk/release/app-release.apk`), `unzip -l` confirms `assets/dexopt/baseline.prof`, `lib/arm64-v8a/libneonize.so`, `lib/arm64-v8a/libwa_jni.so`, zero `CHANGELOG.md` bundled, and `"APK Sig Block 42"` v2 signature present.
   - Always stop Codespace when done: `gh cs stop -c glowing-winner-q7wxv64qww6xc9v77`.

### Current Test Suite (`18` Suites, `68` Unit Tests Passing)
All JVM tests under `app/src/test/java/kt/sanatani/wapower/`:
- `calls/Sprint4YouTubeAndCallTest.kt` (`8`)
- `core/`: `GhostGuardTest` (`2`), `MessagePayloadExtractorTest` (`2`), `Step2FoundationTest` (`4`), `SyncStateMachineTest` (`3`)
- `db/DbHelpersTest.kt` (`2`)
- `features/`: `SessionBackupTest` (`4`), `Sprint5FeaturesTest` (`6`), `Step2FormattersAndVaultTest` (`7`), `Step4MediaAndVoiceTest` (`3`), `Step5ManagementSearchInfoTest` (`3`), `Step6UpdatesProfilePrivacyTest` (`4`), `Step7CallsMixerAndNotificationTest` (`4`), `Step8UxAuditAndReleaseTest` (`4`), `Step9FileManagerAndFeaturesTest` (`4`)
- `jni/NeonizeBridgeTest.kt` (`3`)
- `ui/`: `Sprint3ModelsTest` (`2`), `Step3MessagingAndRichTextTest` (`3`)

Latest verified test run (`v0.12.0`): **68/68 debug + 68/68 release passed (`18` suites each, `0` skipped, `0` failures, `0` errors)**, 0 Kotlin compiler warnings.

---

## 4. Solved Bug Catalog (Do Not Regress!)

| Version | Bug / Constraint | Root Cause & Permanent Fix |
|---|---|---|
| `v0.6.1` | QR Code blank (`MethodNotFound` / `404`) | Companion devices often reject `GetContactQRLink`; `WaRepository.fetchMyContactQrLink` falls back to `https://wa.me/<digits>`. |
| `v0.7.0` | About change returns `404` | WhatsApp server restricts `SetStatusMessage` Mex mutation `"9152604461510864"` on linked companion devices. Mapped to friendly explanation + About presets & `139`-char counter. |
| `v0.7.0` | Pressing Stop leaves notification stuck on `"Engine idle"` | `stopEngineAndWait()` emitted `STOPPED` triggering `WaForegroundService`'s collector to re-post notification, and `MainActivity` auto-restarted on saved devices. Fixed with `manuallyStopped` in `WaUiState` + `isStopping` & `statusCollectorJob.cancel()` in `WaForegroundService`. |
| `v0.9.0` | Biometric Vault unlock fails with `USE_BIOMETRIC` SecurityException | Missing manifest permissions; added `USE_BIOMETRIC` and `USE_FINGERPRINT` to `AndroidManifest.xml`. |
| `v0.9.0` | DP upload fails with `"file is not an image"` (HTTP `406`) | `whatsmeow`'s `w:profile:picture` rejects non-square, `>640px`, EXIF-raw, or alpha-channel images. `MediaAttachmentHelper.prepareAvatarJpeg` forces EXIF decode -> black canvas alpha strip -> `640x640` square baseline JPEG `< 220 KB`. |
| `v0.9.0` | Old captured vault media cluttering main UI | Main `UpdatesScreen` & `ChatsScreen` Status Vault tabs filter to live 24h items; all saved/archived files across disk + DB live isolated inside `InAppFileManagerDialog`. |
| `v0.10.0` | Sluggish UI / not matching WhatsApp 120fps feel | Fixed by R8 `release` build w/ ART Baseline Profiles (`34M -> 13M`), hardware Coil `ImageLoaderFactory`, `ThreadLocal` date formatters, route-level `Flow` isolation in `MainActivity`, `contentType` + `remember(...)` scroll guards, and removing bottom-tab bounce/fade. |
| `v0.11.0` | Phone Back button exits entire app from sub-screens/tabs | Added complete nested `BackHandler` stack across `MainActivity`, `ChatDetailScreen`, `ChatsScreen`, `UpdatesScreen`, `ContactsScreen`, and `CallsScreen`. |
| `v0.12.0` | Matte opaque surfaces & `ToolsScreen.kt:285` deprecation warning | Added `WaGlass.kt` Obsidian Crystal Glassmorphism (`WaAmbientBackdrop`, `waGlass` specular bevels, floating frosted dock w/ scroll-behind `LocalBottomOverlayPadding`, API 31+ blurred avatar call backdrop) + `Icons.AutoMirrored.Rounded.ReplyAll`. |

---

## 5. Known Boundaries & Future Candidates

### Linked-Companion (`whatsmeow`) Boundaries (Cannot Be Fixed Client-Side)
- Primary phone OTP signup, Change Number, Delete Account, Passkeys, Email 2FA, Google Drive `crypt14` backup, India UPI Payments, Official Meta AI (`@Meta AI`), 60-digit E2E fingerprint verification, Server `/locked` sync folder, Status viewer privacy enforcement, and companion About write (`404`).

### Clean Future Polish Candidates (`v0.13.0+`)
1. **Interactive Poll Voting:** Parse incoming `PollUpdateMessage` votes cleanly in `WaRepository` and allow tapping Poll options to vote (`buildPollVote`).
2. **Hardware Android `Telecom` / `ConnectionService`:** Expose active VoIP calls to Bluetooth headsets, Android Auto, and native lockscreen call controls.
3. **Group `GroupInfo` UI Read-Back:** Hydrate `joinApprovalToggle` & `memberAddAdminToggle` switches in `ContactAndGroupInfoScreen` directly from protobuf fields (`GroupIsJoinApprovalRequired` / `GroupMemberAddMode`) if exposed by `Neonize.proto`.
