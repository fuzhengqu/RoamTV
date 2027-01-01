[简体中文](README.md) | **English**

![RoamTV — an Xray/V2Ray proxy client for Android TV and Google TV, with a remote key map](docs/assets/readme/hero-en.svg)

RoamTV is an Xray/V2Ray proxy client for **Android TV and Google TV**. Import the
nodes or subscriptions you already have, then select, connect, and troubleshoot
with a TV remote: no phone-style touch UI and no separate remote app.

RoamTV does not provide proxy servers, accounts, or a VPN service. You need
your own server or subscription.

[![Release](https://img.shields.io/github/v/release/fuzhengqu/RoamTV?label=release&labelColor=0B1420&color=4FD1C5&logo=github)](https://github.com/fuzhengqu/RoamTV/releases)
[![API](https://img.shields.io/badge/API-26%2B-4FD1C5?labelColor=0B1420)](https://developer.android.com/about/versions/oreo)
[![Downloads](https://img.shields.io/github/downloads/fuzhengqu/RoamTV/total?label=downloads&labelColor=0B1420&color=4FD1C5&logo=github)](https://github.com/fuzhengqu/RoamTV/releases)
[![License](https://img.shields.io/badge/license-GPLv3-4FD1C5?labelColor=0B1420)](LICENSE)

## The remote is the interface

![RoamTV Home screen in English: navigation, node list, action pane, and key hints](docs/assets/ui/en/home.png)

One screen per task, with a fixed edge-safe margin close to the screen border;
focus rings and the key-hint bar stay visible. The D-pad moves focus, OK
selects, Back returns one level, and Menu (or the on-screen More button) opens
the actions for the focused item. On the home screen, Play/Pause connects or
disconnects.

With a node selected, the action pane keeps Connect, Test, Edit, QR,
subscription update, and Delete in one place. Settings offers Monet dynamic
colour on Android 12+ (colour only).

## Three steps

![Three steps: import a node or subscription, select a node, connect](docs/assets/readme/flow-en.svg)

Import on the TV, pick a node, and connect. See [Install](#install) for the full
setup.

## What it does

**Nodes and subscriptions** — Manual nodes and groups; update, rename, and
delete subscriptions; search, sort, latency tests, and live proxy speed; xdrive
transport with service, remote folder, secrets and extra JSON.

**Import** — Clipboard, local file, a full JSON configuration, or a camera-free
phone pairing page with a QR code and one-time code.

**Node editor** — VMess, VLESS, Shadowsocks, SOCKS, HTTP, Trojan, WireGuard,
MASQUE (+WARP), Hysteria2, and custom configurations, plus custom outbound JSON
and full custom client configurations. Hysteria2 is kept for editing and import
compatibility; see [Protocols and ABIs](#protocols-and-abis) for what the
bundled core can carry.

**Routing and DNS** — Domain, IP, port, process, and inbound-tag rules; domain
strategy, DNS servers, DNS routing; per-app proxy.

**Assets and operations** — `geoip.dat` and `geosite.dat` in the app-private
`app_assets` directory, with size and date shown and updates from a URL, a local
file, or Download all; connection logs, level selection and search;
configuration backup and restore through the system document picker; update
check, open-source licenses, and About with the bundled core versions.

**Connection modes** — VPN mode builds a system TUN through Xray and
hev-socks5-tunnel; proxy-only mode serves a local SOCKS/HTTP proxy; root mode
builds a TUN through the bundled `libhevsockstun.so`.

## Settings and more

| Settings | More |
|---|---|
| ![English Settings screen: UI settings and toggles](docs/assets/ui/en/settings.png) | ![English More screen: logs, backup, update check, and About](docs/assets/ui/en/more.png) |

## Protocols and ABIs

The bundled **Xray-core 26.12.31** carries VLESS (including Reality and XTLS
flows), VMess, Shadowsocks, Trojan, WireGuard, MASQUE (+WARP), xdrive (Google
Drive, S3, template, local), SOCKS/HTTP outbound, and custom JSON through
single-outbound injection.

Hysteria2 fields and share-link parsing remain for imported configurations, but
the bundled Xray core has no Hysteria2 outbound. TUIC is not implemented. Use
one of the protocols above for a working connection.

Release APKs are built for:

| ABI | Typical device |
|---|---|
| `arm64-v8a` | Current 64-bit TVs and TV boxes (recommended) |
| `armeabi-v7a` | Older 32-bit TVs and TV boxes |
| `x86` / `x86_64` | Emulators and Intel-based boxes |
| `universal` | Any device; larger download |

## Install

For Android TV, Google TV, and TV boxes running Android 8.0 (API 26) or newer.

1. Open [Releases](https://github.com/fuzhengqu/RoamTV/releases) and download
   `RoamTV_<version>_arm64-v8a.apk` first; use `armeabi-v7a` only for older
   32-bit devices, or `universal` when the ABI is unknown.
2. Allow installation from the file manager or browser you use, then open the
   APK on the TV.
3. Or sideload with ADB:

   ```sh
   adb install -r RoamTV_<version>_arm64-v8a.apk
   ```

4. Start RoamTV, import a server or subscription, select a node, and press
   Connect. The first VPN connection asks for Android's VPN consent.

Each release also publishes a `.sig` file for every APK and
`RoamTV-public-key.asc`. Verify the signature before installing a build you did
not compile yourself.

## Import from a phone

1. On the TV, open Import and choose the phone/pairing option.
2. The TV shows a QR code and a short pairing code.
3. Scan the QR code with the phone, enter the pairing code, and paste the
   configuration or subscription URL.
4. The phone encrypts the payload with a one-time session key and pairing code,
   then sends it to the TV over the local network. The pairing session expires
   after a short time.

The TV never opens a camera, and pairing needs no account or cloud relay. The
phone page is served by the TV and does not load third-party scripts.

## Privacy

RoamTV has no analytics, advertising, or telemetry. It stores profiles,
settings, and logs on the device. Network requests go to the servers,
subscriptions, update endpoint, and asset URLs that you configure. See
[PRIVACY.md](PRIVACY.md) for the exact data and endpoints.

## Limitations

- No servers, accounts, or subscription service is included.
- Hysteria2 profiles can be stored and edited, but the bundled Xray core cannot
  connect with them. TUIC is not implemented.
- Some streaming services block proxy/VPN traffic regardless of the client.
- The interface is designed for a television. It runs on phones and tablets but
  is not a touch-first phone client.
- Root mode depends on the device's root implementation and is not available on
  stock TVs.
- Live testing has covered VLESS on a physical Sony BRAVIA and emulator runs for
  UI, import, routing, backup, and settings. Other protocols and servers have
  unit-test coverage but not a live server in the release record.

## Development

- Android project: `android/` (Kotlin, Gradle Kotlin DSL, Compose for TV).
- Toolchain, native build steps, release reproduction:
  [docs/COMPLIANCE.md](docs/COMPLIANCE.md).
- Native core versions and update procedure:
  [docs/NATIVE_CORES.md](docs/NATIVE_CORES.md).
- Frozen TV layout: [docs/UI_BASELINE.md](docs/UI_BASELINE.md).
- v2rayNG upstream tracking and feature matrix:
  [docs/UPSTREAM_V2RAYNG.md](docs/UPSTREAM_V2RAYNG.md).
- All build tools live under the repository's `.tooling/` directory; no system
  environment variable is changed.

## License

RoamTV is free software under the **GNU General Public License, version 3**.
See [LICENSE](LICENSE), [NOTICE](NOTICE), and
[docs/COMPLIANCE.md](docs/COMPLIANCE.md) for the modification notice, upstream
attribution, third-party license texts, and the Corresponding Source offer.

This project is an independent derivative. The upstream authors are not
affiliated with and do not endorse these modifications. There is no warranty.
