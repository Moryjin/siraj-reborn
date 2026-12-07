<div align="center">

<img src="website/assets/icon.png" alt="Siraj Reborn v1.2.0 Icon" width="112" height="112" />

<h1>Siraj Reborn — Electric Pulse Messenger (<code>v1.2.0</code>)</h1>

<p><strong>Messenger-Style Arabic &amp; English Native Kotlin Client Sharing the <a href="https://github.com/Moryjin/siraj">Siraj v6.2.0</a> Supabase Schema</strong></p>

<p>
  <a href="https://moryjin.github.io/siraj-reborn/"><img src="https://img.shields.io/badge/Static_Preview-GitHub_Pages-0084FF?style=for-the-badge&logo=githubpages&logoColor=white" alt="Static UI Preview" /></a>
  <a href="https://github.com/Moryjin/siraj-reborn/releases/latest"><img src="https://img.shields.io/badge/Release-v1.2.0-EC4899?style=for-the-badge&logo=android&logoColor=white" alt="Release v1.2.0" /></a>
  <a href="https://github.com/Moryjin/siraj-reborn/actions/workflows/ci.yml"><img src="https://img.shields.io/github/actions/workflow/status/Moryjin/siraj-reborn/ci.yml?branch=main&style=for-the-badge&label=Kotlin%20CI&color=22C55E" alt="CI Status" /></a>
  <img src="https://img.shields.io/badge/Kotlin-2.1.20-7C3AED?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Siraj_Schema-v6.2.0_Shared-22C55E?style=for-the-badge" alt="Shared Siraj v6.2.0 Schema" />
  <img src="https://img.shields.io/badge/Crypto-Tink_Primitives_(In_Hardening)-D97706?style=for-the-badge" alt="Tink Primitives In Hardening" />
</p>

<p>
  <a href="README.md"><strong>اقرأ بالعربية</strong></a> ·
  <a href="https://moryjin.github.io/siraj-reborn/"><strong>Static UI Preview (No Server)</strong></a> ·
  <a href="https://github.com/Moryjin/siraj-reborn/releases/latest"><strong>Releases (v1.2.0 APK / AAB)</strong></a> ·
  <a href="https://github.com/Moryjin/siraj"><strong>Sister App: Siraj v6.2.0</strong></a>
</p>

<br />

<img src="docs/images/siraj-reborn-hero-banner.png" alt="Siraj Reborn v1.2.0 Hero Banner" width="100%" />

</div>

<br />

<p align="center"><img src="docs/images/divider-pulse.svg" alt="" width="100%" /></p>

## Honest Scope, Compatibility & Security Boundaries (`v1.2.0`)

**Siraj Reborn (`com.moryjin.sirajreborn`)** installs side-by-side with **Siraj (`com.app.sirajmessenger`)** and connects to the same configurable Supabase schema (`0001..0009` + additive hardening migration `0011`). Important verified limitations:

- **`View-Once` & `Vanish Mode` Are Local-Only Display Hiding (NOT Server/Peer Deletion):** Both are encoded via unversioned Arabic-prefixed text in `RebornWireCodec` without `expires_at` or cloud deletion. Messages remain stored in `Supabase`, remain visible as plain prefixed text in `Siraj v6.2.0`, and remain in the recipient's local `Room` database. Do not rely on them for ephemeral secrecy.
- **Scheduled Messages & Reminders:** Currently dispatched by an in-memory `SirajViewModel` coroutine loop (`delay(10_000L)`) **only while the app process is open** — they do not run when the app is closed or suspended under Android `12+` Doze mode (planned migration to `WorkManager`).
- **Shared Security & Calling Boundaries (Same as `Siraj v6.2.0`):** Uses `Google Tink 1.15.0` primitives in a one-shot X3DH-style handshake with symmetric `HKDF` derivation for 1:1 chats when a peer bundle is fetched, **but has no `Double Ratchet` and does not delete consumed `OPK` private keys after decryption (`C-04`) — so it does not provide true Forward Secrecy or Post-Compromise Security**. It also silently falls back to plaintext on failure, sends edited messages in plaintext, has no `SQLCipher`, uploads `siraj-media` attachment bytes unencrypted, and runs audio-only `WebRTC` (no `VideoTrack`, no background/killed-app ringing, unsigned signaling DTLS fingerprints). See [`SECURITY_PLAN.md`](SECURITY_PLAN.md).
- **Migrations (`0010`, `0011`, `1001`):** [`0010_siraj_reborn_messenger.sql`](supabase/migrations/0010_siraj_reborn_messenger.sql) is additive and currently **not wired into `SirajCloudClient`**. Shared hardening migration [`0011_security_rls_hardening.sql`](supabase/migrations/0011_security_rls_hardening.sql) is byte-for-byte identical to `siraj`, while `reborn_bubble_notes` RLS hardening lives in Reborn-only [`1001_reborn_bubble_notes_rls.sql`](supabase/migrations/1001_reborn_bubble_notes_rls.sql) (`1000+` range, requires `0010`). See [`supabase/migrations/README.md`](supabase/migrations/README.md) and [`docs/RLS_TEST_MATRIX_0011.md`](docs/RLS_TEST_MATRIX_0011.md).
- **Screenshot Protection & 100 Roasts:** `ScreenCaptureCallback` works on **Android 14+ only** and shows **one random local banner** from a 100-item list after `>3` attempts — it never sends messages to the peer over Supabase.
- **Static Showcase Site (`website/index.html`):** The phone demo on GitHub Pages is a **static local JavaScript simulation** and does not connect to any live backend.

## Features Implemented in `v1.2.0`

- **Messenger-Style Layout**: Slide-in Navigation Drawer, 4 tabs (`Chats`, `Stories`, `Calls`, `People`), per-chat local gradient themes (`8`), local peer nicknames, customizable quick-reaction emoji, and Chat Info sheet.
- **`RebornWireCodec` Text Widgets**: Gift Wrap, Spoiler, Fire/Hearts/Confetti tags, Giant Emoji, In-Chat Polls (note: group poll tally currently deduplicates only two voter buckets `__me__` vs `__peer__`), 24 Stickers, Location Pins, and Contact Cards — rendered as readable Arabic text on `Siraj v6.2.0`.
- **Local Productivity Tools**: Quick reply templates (`/`), Shared Media/Links/Saved hub, local Chat Insights & cache cleaner, offline local Catch-Up summary, pin/archive folders, `1x / 1.5x / 2x` voice playback speed, and Android `11+` Floating Chat Bubbles API.

<p align="center"><img src="docs/images/divider-pulse.svg" alt="" width="100%" /></p>

<div align="center">

## Four-Screen Showcase (`v1.2.0`)

<img src="docs/images/siraj-reborn-screens-showcase.png" alt="Siraj Reborn v1.2.0 Showcase" width="100%" />

</div>

<p align="center"><img src="docs/images/divider-pulse.svg" alt="" width="100%" /></p>

## Build & Verify (`JDK 17` + `Android SDK 35`)

```bash
./gradlew :core:model:test :core:common:test :core:security:testDebugUnitTest :core:database:testDebugUnitTest :app:testDebugUnitTest
./gradlew :app:assembleRelease :app:bundleRelease
```

- **Latest Release (`v1.2.0`)**: Download `siraj-reborn-v1.2.0-kotlin.apk` or `siraj-reborn-v1.2.0-play.aab` from the [Releases Page](https://github.com/Moryjin/siraj-reborn/releases/latest).
- **License & Privacy**: Released under the [MIT License](LICENSE). Zero ads, zero analytics SDKs, and zero `Google Play Services` / `Firebase` dependencies.
