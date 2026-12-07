<div align="center">

<img src="website/assets/icon.png" alt="Siraj Reborn v1.0.0 Icon" width="112" height="112" />

<h1>Siraj Reborn — Electric Pulse Messenger</h1>

<p><strong>Facebook Messenger-Inspired Arabic &amp; English Native Kotlin Chat — 100% Live-Interoperable with <a href="https://github.com/Moryjin/siraj">Siraj</a></strong></p>

<p>
  <a href="https://moryjin.github.io/siraj-reborn/"><img src="https://img.shields.io/badge/Live_Playground-GitHub_Pages-0084FF?style=for-the-badge&logo=githubpages&logoColor=white" alt="Live Playground" /></a>
  <a href="https://github.com/Moryjin/siraj-reborn/releases/latest"><img src="https://img.shields.io/badge/Release-v1.1.0-EC4899?style=for-the-badge&logo=android&logoColor=white" alt="Release v1.1.0" /></a>
  <a href="https://github.com/Moryjin/siraj-reborn/actions/workflows/ci.yml"><img src="https://img.shields.io/github/actions/workflow/status/Moryjin/siraj-reborn/ci.yml?branch=main&style=for-the-badge&label=Kotlin%20CI&color=22C55E" alt="CI Status" /></a>
  <img src="https://img.shields.io/badge/Kotlin-2.1.20-7C3AED?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Siraj_Sync-100%25_Compatible-22C55E?style=for-the-badge" alt="Siraj Sync" />
</p>

<p>
  <a href="README.md"><strong>اقرأ بالعربية</strong></a> ·
  <a href="https://moryjin.github.io/siraj-reborn/"><strong>Interactive Live Playground</strong></a> ·
  <a href="https://github.com/Moryjin/siraj-reborn/releases/latest"><strong>Download APK / AAB</strong></a> ·
  <a href="https://github.com/Moryjin/siraj"><strong>Sister App: Siraj</strong></a>
</p>

<br />

<img src="docs/images/siraj-reborn-hero-banner.png" alt="Siraj Reborn Hero Banner" width="100%" />

</div>

<br />

<p align="center"><img src="docs/images/divider-pulse.svg" alt="" width="100%" /></p>

## 100% Live Interoperability with `Siraj` + Complete Messenger Experience

**Siraj Reborn (`com.moryjin.sirajreborn`)** installs cleanly side-by-side with **Siraj (`com.app.sirajmessenger`)**, shares the exact same **Supabase Realtime backend, Google Tink E2EE (`X25519 + Ed25519 + AES-256-GCM`), WebRTC Audio/Video Calls, and Wi-Fi LAN / Bluetooth offline mesh**, and layers a full **Facebook Messenger-grade** interactive experience on top via backward-compatible `RebornWireCodec`:

- **Active Now & 24h Floating Thought Bubble Notes** rail above Chats with emerald presence indicators.
- **8 Per-Chat Live Gradient Themes** (`Electric Cobalt`, `Aurora Violet`, `Sunset Rose`, `Emerald Glass`, `Obsidian Gold`, `Cyber Cyan`, `Crimson Velvet`, `Classic Ink`), custom **Peer Nicknames**, and customizable **Quick Reaction Emoji** (tap to send, long-press for a giant `52sp` burst).
- **Interactive Message Effects**: tap-to-unwrap **Gift Wrap 🎁**, tap-to-reveal **Spoiler Blur 🕶️**, plus **Fire / Hearts / Confetti** bursts — all gracefully readable on legacy `Siraj v6.1.0` clients.
- **Interactive In-Chat Polls** with live deduplicated vote counts and animated percentage bars.
- **Vanish Mode** (pitch-black auto-purging chat on exit) paired directly with the **100 Sarcastic Anti-Screenshot Roasts Engine** (`FLAG_SECURE` + attempt `>3` randomized roasts).
- **Seen Peer Avatar Dot** beneath the latest read outgoing message, **`1x / 1.5x / 2x` Voice Playback Speed**, and **Android Floating Chat Bubbles API** (`NotificationCompat.BubbleMetadata`).
- **True 1:1 Facebook Messenger Layout (`v1.1.0`)**: Slide-in Navigation Drawer (`☰`), borderless edge-to-edge chat rows, dedicated 4-tab Messenger bar (`Chats`, `2-Column Visual Stories Grid`, `Dedicated Calls Tab`, `Active People`), grouped live-gradient outgoing bubbles with 28dp peer group-tail avatars, authentic single-row composer, and `ⓘ` Messenger Chat Info Hub.
- **10 Everyday Power Features (`v1.1.0`)**: Auto-dispatched **Scheduled Messages**, **Message Reminders** with local notifications, **View-Once Secret Messages (`1️⃣`)**, **24 Stickers + Custom Quick Replies (`/`)**, **Interactive Location Pins & Contact Cards**, **Shared Media/Links/Saved Hub**, **Chat Insights & 1-Tap Cache Cleaner**, **100% Offline Chat Catch-Up Summary**, plus **Pin/Archive Chat Folders**.

<p align="center"><img src="docs/images/divider-pulse.svg" alt="" width="100%" /></p>

<div align="center">

## Four-Screen Showcase

<img src="docs/images/siraj-reborn-screens-showcase.png" alt="Siraj Reborn Showcase" width="100%" />

</div>

<p align="center"><img src="docs/images/divider-pulse.svg" alt="" width="100%" /></p>

## Build & Verify

```bash
# Run multi-module unit tests (including RebornWireCodec, Tink E2EE & 100 Screenshot Roasts)
./gradlew :core:model:test :core:common:test :core:security:testDebugUnitTest :core:database:testDebugUnitTest :app:testDebugUnitTest

# Build Release APK and Google Play AAB
./gradlew :app:assembleRelease :app:bundleRelease
```

- **Latest Release (`v1.0.0`)**: Download `siraj-reborn-v1.0.0-kotlin.apk` and `siraj-reborn-v1.0.0-play.aab` with verified `SHA-256` checksums on the [Releases Page](https://github.com/Moryjin/siraj-reborn/releases/latest).
- **License**: Released under the [MIT License](LICENSE).
