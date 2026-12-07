# JoduExtended (v3.5.0)

Native Android (Kotlin + Jetpack Compose) companion app for monitoring and managing **Jio 5G ODU (`JODU51641` / `JODU5164x`)** outdoor units.

Designed with a dark telemetry layout inspired by **WrtPulse** for live signal monitoring, diagnostics, and local usage analytics.

---

## Features

- **Live Telemetry Dashboard**
  - Real-time 5G NR / LTE signal metrics (**RSRP**, **RSRQ**, **SINR**, **RSSI**, signal quality %, **CA / MIMO**, **CPU & thermal telemetry**).
  - **ODU Device Status & Operating Mode Status** with modem attach state, SIM/eSIM details (**MSISDN**, **ICCID**, **EID**, **IMEI**, **IMSI**), software/hardware versions, WAN IPv4/IPv6 + CLAT info, and firewall status.
  - **Reorderable Telemetry Widgets** with visibility toggles saved locally (`OduPreferences`).
  - **6 Theme Modes**: Auto System, WrtPulse Navy, Emerald Terminal, AMOLED Black, RF Amber Night, and Slate Light.
- **Cells & Band/PCI Management**
  - Primary Cell (**PCC**) and Secondary Cells (**SCC**) details including band/duplex, bandwidth, NR-ARFCN, PCI, RSRP, RSRQ, and SINR.
  - Cell lock / unlock support.
- **History & Local Data Usage Monitoring**
  - On-device Room database persistence for signal history and data usage logs, with charts and export options.
- **Diagnostics & Interactive Demo**
  - Live WebUI diagnostics and **Interactive Onyx Demo** mode inside the **Diag** tab using synthetic placeholder data so the app can be explored without a physical ODU.
- **Aiming Mode**
  - Alignment view with optional audio beeper feedback (`AimingBeeper`) for positioning the outdoor unit.
- **On-Device Credential Protection**
  - Local encryption helper using Android Keystore (`KeystoreCrypto`).

---

## Protocol & Tech Stack

- **Primary Transport (WebUI HTTPS)**: Authenticates with Sercomm AES-CBC encryption (`SercommCrypto`) over HTTPS and polls the ODU WebUI endpoints.
- **Optional Secondary Transport (Telnet)**: Used when enabled on the ODU for cell locking and lower-level diagnostics.
- **Android Stack**: Kotlin, Jetpack Compose + Material 3, Room (KSP), Coroutines, Gradle (`minSdk 28`, `targetSdk 36`, `compileSdk 37`).

---

## Build & Test

### Prerequisites
- JDK 17
- Android SDK Platform 36 / 37

### Run Unit Tests & Build Debug APK
```bash
./gradlew testDebugUnitTest assembleDebug
```
The debug APK is written to:
```text
app/build/outputs/apk/debug/app-debug.apk
```

### Release Build
```bash
./gradlew assembleRelease
```
Sign the resulting release artifact with your own release keystore (do not commit `.jks`, `.keystore`, or `keystore.properties` files).

---

## Notes & Disclaimer
- **UI Inspiration**: `WrtPulse` network telemetry layout.
- **Disclaimer**: Unofficial utility. Demo mode uses synthetic placeholder values only. Only use on hardware you own or are authorized to manage.
