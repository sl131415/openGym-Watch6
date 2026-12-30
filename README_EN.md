<div align="center">

<img src="docs/images/app-icon.png" width="112" height="112" alt="openGym-Watch6 Icon" />

# openGym-Watch6

**Evidence-graded training readiness, 50Hz IMU rep/VBT tracking, daily rhythm protocols & 3-second EMA check-ins for Redmi Watch 6**

*Every metric labeled with A / B+ / B / B·EMA confidence · On-wrist 50Hz accelerometer · Zero ads & zero telemetry · MIT Open Source*

[![Release](https://img.shields.io/badge/Release-v0.2.0--rw6-30D158?style=flat-square&logo=github)](https://github.com/sl131415/openGym-Watch6/releases/tag/v0.2.0-rw6)
[![Author](https://img.shields.io/badge/Author-SLZ-1C1C1E?style=flat-square&logo=github&logoColor=white)](#author--contact)
[![Contact](https://img.shields.io/badge/Contact-3179382863%40qq.com-0A84FF?style=flat-square&logo=maildotru&logoColor=white)](mailto:3179382863@qq.com)
[![Watch](https://img.shields.io/badge/Redmi%20Watch%206-432%C3%97514%20%C2%B7%20Vela%204.0-30D158?style=flat-square)](#four-core-modules)
[![Android](https://img.shields.io/badge/Android-8.0%E2%80%9316-3DDC84?style=flat-square&logo=android&logoColor=white)](#quick-install)
[![License](https://img.shields.io/badge/License-MIT-white?style=flat-square)](LICENSE)

[**简体中文**](README.md) · [**English**](README_EN.md) · [**Changelog**](docs/CHANGELOG.md) · [**Algorithm Whitepaper**](docs/ALGORITHMS.md) · [**Download**](https://github.com/sl131415/openGym-Watch6/releases/latest)

<br />

<img src="docs/images/hero-banner.png" width="100%" alt="openGym-Watch6 Hero Banner" />

</div>

---

## Five Evidence-Graded Algorithms

> Full equations, dynamic confidence logic, and Xiaomi Vela 4.0 sensor boundaries are documented in [`docs/ALGORITHMS.md`](docs/ALGORITHMS.md).

| # | Metric | Grade | Confidence | Methodology | Runs On | Honest Boundary |
| :-: | :--- | :---: | :---: | :--- | :---: | :--- |
| 1 | **Training Readiness** | **A** | High | 28d RHR Z-score + 7d sleep debt + EWMA ACWR + deload streak | Self-hosted server | Not a medical diagnosis; auto-downgrades when history < 7 days |
| 2 | **Energy Battery** | **B+** | Mod–High | Transparent charge/drain model: sleep − (stress + steps + sets) | Self-hosted server | Full itemized breakdown shown on every sync |
| 3 | **50Hz IMU Reps & VBT** | **B+** | Mod–High (`50Hz`) | Rotation-invariant scalar gravity filter + peak detection + velocity loss | **On-wrist (Vela)** | Manual weight/rep steppers always available as fallback |
| 4 | **Cardiorespiratory Age** | **B** | Mod / Low–Mod | Public regression formula (RHR + VO₂max estimate + waist + age) | Self-hosted server | **NOT a PPG vascular age**; clearly flags missing waist |
| 5 | **Arousal × 3s EMA Mood** | **B·EMA** | Self-report | Physiological deviation trigger + 3-second wrist mood/energy tap | Server + Watch | **Sensors measure arousal only, never mood valence** |

---

## Four Core Modules · Native 432×514

> Rendered directly from `wearable/src/pages/index/index.ux`.

<div align="center">
<img src="docs/images/screens-showcase.png" width="100%" alt="openGym-Watch6 Screens Showcase" />
</div>

1. **Strength & 50Hz IMU Pro (`#30D158`)**: Unilateral `L/R` tracking, offline outbox queue, **in-workout exercise switcher**, rest haptics, and 50Hz accelerometer with **velocity-loss bar**, **20%/35% two-tier haptic alerts**, and one-tap **Apply Reps**.
2. **Scientific Readiness & Transparent Drill-Down (`#0A84FF`)**: Displays readiness, energy battery, cardiorespiratory fitness age, and arousal — tap any card for a full-screen **factor breakdown & confidence ledger**.
3. **Daily Rhythm Protocols Pro (`#A291FF`)**: 26/22m N2 nap timer, **10m morning sunlight anchor**, 4h topical care guard, **E27 calcium-iron `<2h` conflict blocker**, 14:00 caffeine cutoff, and 6-step bedtime wind-down — all 7 synced to cloud.
4. **3s EMA Check-in & Drills (`#40C8E0`)**: 3-second wrist energy/mood check-in (lifts confidence `42% → 82%`), quick weight/waist loggers, **60s Physiological Sigh**, and **5m blind haptic Pelvic Floor drill**.
5. **Android Companion Bridge `v0.2.0`**: Native **7-day Sleep & RHR dual-track trend chart**, copyable **Bluetooth diagnostic logs**, boot/upgrade auto-restore, and `trimBiometricsForWatch()` packet budgeting (`≤ 3500 B`).

---

## Architecture

```mermaid
flowchart LR
    A["Wearable Health Data"] --> B["Self-hosted openGym Server<br/>(/api/watch/readiness & wellness)"]
    B <-->|HTTPS + X-Watch-Token| C["Android Companion Bridge<br/>(BLE packet compaction ≤3500B)"]
    C <-->|"Xiaomi Interconnect SDK (BT 5.4)"| D["Redmi Watch 6<br/>(Xiaomi Vela 4.0 · 240KB)"]
    D --> E["On-wrist 50Hz IMU<br/>Reps / Tempo / VBT Proxy"]
    D --> F["Honest Evidence-Graded<br/>Readiness Dashboard"]
```

---

## Quick Install

1. Download **`Watch6-openGym-0.2.0-rw6.rpk`** (`~270 KB`), **`Phone-openGymBridge-0.2.0.apk`**, and **`SHA256SUMS.txt`** from [**Releases · v0.2.0-rw6**](https://github.com/sl131415/openGym-Watch6/releases/tag/v0.2.0-rw6). Same signing key as `v0.1.0-rw6` — install directly over your previous build.
2. Sideload the `.rpk` onto your Redmi Watch 6 via [**AstroBox-NG**](https://github.com/AstralSightStudios/AstroBox-ng), then reconnect your watch to Mi Fitness.
3. Install the Android bridge APK (Android 8.0–16), tap **Connect & Authorize Watch**, and either push local demo data for a 5-second preview or pair with your self-hosted server URL + 12-char pairing code.

---

## Build from Source

```bash
npm test
npm run check:public
npm run build:wearable
npm run check:package
npm run preview
cd android && ./gradlew :app:testDebugUnitTest :app:assembleDebug
```

> Private signing keys, proprietary SDK binaries (`android/app/libs/*.aar`), and personal server URLs are strictly excluded. See [`PRIVACY.md`](PRIVACY.md) and [`SECURITY.md`](SECURITY.md).

---

## Author & Contact

- **Author / Maintainer**: **SLZ**
- **Email**: [**`3179382863@qq.com`**](mailto:3179382863@qq.com)
- **Repository**: [https://github.com/sl131415/openGym-Watch6](https://github.com/sl131415/openGym-Watch6)

---

## Acknowledgments & License

- Independently designed and crafted by **SLZ**. Thanks to the open-source **`openGym`** ecosystem and [**`AstroBox-NG`**](https://github.com/AstralSightStudios/AstroBox-ng).
- Algorithm inspiration draws from **NTNU HUNT Fitness Age** (Nes et al., *MSSE*), clinical **EMA** methodology, and open-source communities including **`NeuroKit2`**, **`pyhrv`**, **`heartpy`**, **`Smart-Workout-Tracking-ML`**, and **`LFTVBT`**.
- Licensed under the [**MIT License**](LICENSE).

<div align="center">
<sub>Designed &amp; Crafted by <b>SLZ</b> · Contact: <a href="mailto:3179382863@qq.com">3179382863@qq.com</a></sub>
</div>
