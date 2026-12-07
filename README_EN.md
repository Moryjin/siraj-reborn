<div align="center">

<img src="website/assets/icon.png" alt="Siraj Reborn v2.0.0 Icon" width="112" height="112" />

<h1>Siraj Reborn — Electric Pulse Messenger (<code>v2.0.0</code>)</h1>

<p><strong>60fps Animated Mesh Chat Themes · Live Particle Message Effects (Gift Unwrap, Hearts, Confetti, Fire, Starlight Spoilers) · Spring Swipe-to-Reply &amp; Double-Tap Heart Pop · Chat Streak Flame · Magnetic Call PiP &amp; LAN Radar · Synced <code>38/38</code> with <a href="https://github.com/Moryjin/siraj">Siraj v7.0.0</a></strong></p>

<p>
  <a href="https://github.com/Moryjin/siraj-reborn/releases/latest"><img src="https://img.shields.io/badge/Download_APK-v2.0.0-0084FF?style=for-the-badge&logo=android&logoColor=white" alt="Download APK v2.0.0" /></a>
  <a href="https://moryjin.github.io/siraj-reborn/"><img src="https://img.shields.io/badge/Website-Live_Preview-7C3AED?style=for-the-badge&logo=githubpages&logoColor=white" alt="Static UI Preview" /></a>
  <a href="https://github.com/Moryjin/siraj-reborn/actions/workflows/ci.yml"><img src="https://img.shields.io/github/actions/workflow/status/Moryjin/siraj-reborn/ci.yml?branch=main&style=for-the-badge&label=Kotlin%20CI&color=22C55E" alt="CI Status" /></a>
  <img src="https://img.shields.io/badge/Kotlin-2.1.20-7C3AED?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Siraj_Parity-38%2F38_Synced-22C55E?style=for-the-badge" alt="Shared Parity 38/38" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-0F172A?style=for-the-badge" alt="MIT License" /></a>
</p>

<p>
  <a href="README.md"><strong>اقرأ بالعربية</strong></a> ·
  <a href="https://moryjin.github.io/siraj-reborn/"><strong>Static UI Preview</strong></a> ·
  <a href="https://github.com/Moryjin/siraj-reborn/releases/latest"><strong>Releases (v2.0.0 APK / AAB)</strong></a> ·
  <a href="https://github.com/Moryjin/siraj"><strong>Sister App: Siraj v7.0.0</strong></a>
</p>

<br />

<img src="docs/images/siraj-reborn-hero-banner.png" alt="Siraj Reborn v1.3.0 Hero Banner" width="100%" />

</div>

<br />

<p align="center"><img src="docs/images/divider-pulse.svg" alt="" width="100%" /></p>

## What's New in `Siraj Reborn v2.0.0`

- **60fps Animated Mesh Gradient Chat Backdrops**: Breathing ambient color orbs matched to every Reborn chat theme.
- **Live 60fps Particle Effects Engine**: Haptic Gift Unwrap, rising Hearts/Fire/Confetti particles, and Starlight Particle Spoiler Veil (`SpoilerParticleVeil` + `||spoiler||`).
- **Spring Swipe-to-Reply & Double-Tap Heart Pop**: Critically-damped horizontal slide with haptic detent + spring-scaled ❤️ pop on double-tap.
- **Chat Streak Flame (`🔥`)**: Consecutive daily conversation counter pill in the chat header.
- **Full `Siraj v7.0.0` Upgrades Included**: Magnetically-snapping 4-corner Draggable Call PiP, Call Voice Halo, and 60fps LAN Sonar Radar — while keeping **`38/38 SHA-256 Parity`** 100% GREEN!

---

## Honest Scope, Compatibility & Security Boundaries (`v2.0.0`)

**Siraj Reborn (`com.moryjin.sirajreborn`)** installs side-by-side with **Siraj (`com.app.sirajmessenger`)**, enforces byte-for-byte `38/38` parity across shared security, database, call, and migration files, and runs on the same configurable backend schema.

- **Shipped in `v1.2.0`–`v1.3.0`**: `WorkManager` background scheduled messages, multi-voter group polls (`voterId`), versioned `RebornWireCodec`, hardened `Tink` security core (`OPK` deletion, fail-closed `E2EE` send/edit, persistent replay guard, `SirajMediaCipher` attachment encryption, `Ed25519`-signed DTLS call signaling), RTL-aware `NavHost` transitions, new studio app icon, and jargon-free consumer UI.
- **Explicit Boundaries**:
  - `View-Once` and `Vanish Mode` sending remain intentionally disabled until true server + recipient deletion is implemented.
  - Shared security roadmap items match `Siraj` (`Double Ratchet`, `SQLCipher`, and `VideoTrack` for calls). See [`SECURITY_PLAN.md`](SECURITY_PLAN.md).
  - The GitHub Pages phone demo is a static local JavaScript preview with no backend connection.

## Build & Verify (`JDK 17` + `Android SDK 35`)

```bash
./gradlew :core:model:test :core:common:test :core:security:testDebugUnitTest :core:database:testDebugUnitTest :app:testDebugUnitTest
./gradlew :app:assembleRelease :app:bundleRelease
```

## License

Released under the [MIT License](LICENSE) — zero ads, zero trackers, zero `Google Play Services` / `Firebase`.
