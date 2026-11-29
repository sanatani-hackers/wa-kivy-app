# WhatsApp Web + GB-Style Feature Audit

**Branch reviewed:** `kotlin-native`  
**Reviewed commit:** `733214654b020a523bdd54672d29fff7e590685d` (`feat(chats,search,info): Step 5 multi-select management, search & contact/group info (v0.5.0)`)  
**Scope:** Practical WhatsApp Web-style messaging/client features plus local GB-style power features. This is a source-code inventory, not a claim of full protocol or on-device verification.

## Scope decisions

Included: pairing and sync, chats/messages, media, contacts, groups/communities/channels, status, calls, search, client UX, and local privacy/power tools.

Excluded from parity scoring: Business tools and payments; session backup/restore; linked-device/multi-device management. The app does have session backup UI/code, but it is intentionally outside this comparison. Normal WhatsApp companion pairing is still in scope as a way to connect the client.

**Status meanings:**
- **Implemented:** visible app flow and/or repository/native bridge implementation exists in this branch.
- **Partial:** a basic flow exists, but functionality, reliability, or UX is incomplete.
- **Missing / not evidenced:** no complete user-facing implementation was found in the reviewed branch. A native bridge method alone does not count as a finished feature.

## Feature checklist

| Area | Status | What is present / remaining |
|---|---|---|
| Pairing and session connection | Implemented | QR and phone pairing, foreground service, session connect/disconnect and sync-state UI. Long-term protocol compatibility still needs device testing. |
| Initial chat/contact sync | Partial | History/contact/group sync and Room-backed lists exist. Verify pagination, large-history performance, delete/clear event parity, and resync recovery on a real account. |
| Chat list and local management | Implemented | Search, All/Unread/Groups/Archived/Status Vault filters, pin/archive/mute, mark read/unread, multi-select, local deletion and hidden-chat vault. |
| Text messaging | Implemented | Text send, optimistic local messages, reply/quote, edit, forward, delete/revoke, star, reactions, receipt state and protocol inspector are present. Verify edge cases (unsupported payloads, retries, expired revoke windows) on device. |
| Global and in-chat search | Partial | Global body search and in-chat match navigation exist. Global search limits to 120 matches before hidden chats are filtered, so hidden matches can crowd out visible ones. Search indexing/highlighting and large-database performance need work. |
| Photos, video, documents and audio | Partial | Attachment selection, upload/download, image preparation, media viewer, audio playback/voice notes and document sharing exist. No complete WhatsApp-style media editor, crop/draw/sticker composer, or robust large-file/background-transfer UX was found. |
| Contact cards and quick chats | Partial | Contact sharing, contact lookup, chat creation, contact list and quick call actions exist. Verify contact identity resolution and card rendering against varied JID formats. |
| Group conversations and management | Partial | Group info, participant list, add/promote/demote/remove, subject/topic, announce/locked settings, invite link and leave actions are wired. Group creation/joining and complete group UX are not demonstrated in the reviewed screens. Leaving a group currently does not remove/archive its local chat/history. |
| Communities | Partial | Community/subgroup data and bridge APIs exist. A complete community browsing, linking, announcement, and management workflow was not found in the reviewed UI. |
| Channels / newsletters | Partial | Subscribe/follow, sync, message storage, mute, view and reaction APIs/data exist. End-to-end channel browsing, media rendering, and full interaction parity need validation. |
| Status | Partial | A local Status Vault and media capture/download path exist. Status creation, audience/privacy selection, viewer/reply/reaction workflow, and complete expiration behavior were not evidenced as a finished feature set. |
| Voice/video calls | Partial | meowcaller bridge and call deck include call controls, incoming calls, local/YouTube media streaming and call history. This is a power-feature implementation, not yet demonstrated as a polished, reliable WhatsApp Web call experience (device routing, permissions, network changes, call lifecycle, and interoperability require live tests). |
| Privacy controls | Partial | Ghost read/presence/typing/view-once controls and per-chat read-receipt options exist. Settings parity for profile photo/about/last-seen/status audience, groups/invites, and other privacy options needs a complete UI audit and live validation. |
| GB-style local tools | Implemented / Partial | Anti-delete/edit, anti-view-once, hidden-chat vault, scheduled messages, reminders, auto-responder/commands, AI assistant and call guard are present. Reliability and user-facing disclosure/consent behavior should be tested; some tools depend on server protocol behavior. |
| Notifications and background operation | Partial | Foreground service and notification flows exist. Validate Android versions/OEM battery restrictions, action behavior, delivery after process death, and notification permission states. |
| Accessibility, localization, and UX polish | Missing / not evidenced | No broad accessibility/localization audit was found. Add screen-reader labels, scalable text/layout checks, keyboard/focus behavior, and error/retry states. |

## Priority roadmap

### P0 — Correctness and safe daily use
- Fix local cleanup/state after leaving a group; make UI and local membership/history behavior explicit.
- Move hidden-chat filtering into global-search SQL (or page/over-fetch) so hidden results cannot starve visible results.
- Run a clean Android build and unit tests, then test pairing, reconnect, send/receive, receipts, media upload/download, and process restart on a real device.
- Exercise sync with large histories, duplicate/out-of-order events, offline recovery, and database migration from existing installs.

### P1 — WhatsApp Web practical parity
- Complete status viewing/reply/reaction and privacy/audience flows, or mark unsupported items clearly.
- Finish group creation/join flows and improve community/channel screens beyond bridge/API coverage.
- Improve media workflows: thumbnails, upload/download progress/cancel/retry, large-file handling, and common attachment previews.
- Complete chat UX gaps such as robust drafts, message navigation/context, and clear failure/retry states.
- Validate call lifecycle and call UX under permissions, backgrounding, network changes, and different Android audio devices.

### P2 — GB-style power-feature hardening
- Add per-feature status, failure explanations, and recovery controls for local privacy tools.
- Test scheduled sends/reminders across reboot, force-stop, battery optimization, and disconnected sessions; clearly report missed/failed sends.
- Add privacy-focused local storage controls for captured media, vault data, AI keys, and logs.
- Add accessibility, localization, and device-size checks across all core screens.

## Verification limits and protocol caveats

- This review used repository source at the commit above; it did not build/install the APK or log into WhatsApp.
- `whatsmeow`/Neonize and `meowcaller` are unofficial protocol implementations. A method exposed in the bridge does not prove that the server currently accepts it, that it matches WhatsApp Web behavior, or that it is stable across protocol changes.
- Feature status should be upgraded to **verified** only after device/account tests, including failure and reconnect paths. Avoid presenting privacy or capture features as guaranteed when protocol events may be unavailable.

## Summary

The branch already has a broad messaging foundation and an unusually large set of local power tools. It is not yet a complete WhatsApp Web-equivalent client: status, media UX, group/community/channel workflows, and live call reliability are the clearest parity gaps. Business/payments, backup/restore, and linked-device management are deliberately not counted in this audit.
