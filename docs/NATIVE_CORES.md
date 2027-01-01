# Native cores

RoamTV embeds two native components. The Android build consumes a prebuilt
`libv2ray.aar` for Xray and locally compiled HEV libraries; the source archives
include the matching submodule revisions.

| Component | Version | Revision | Build source |
|---|---|---|---|
| Xray-core (AndroidLibXrayLite) | 26.12.31 | `3cb2f5d2` (`v26.12.31`) | `AndroidLibXrayLite` submodule; CI downloads `libv2ray.aar` from the matching release tag |
| hev-socks5-tunnel | 2.21.0 | `74a76b9e` | `hev-socks5-tunnel` submodule, built by `compile-hevtun.sh` for all four ABIs |

AndroidLibXrayLite `v26.12.31` updates Xray-core to 26.12.31, bumps the
library version to 41, updates the xray-core, x/mobile and Go dependency
versions, and adds a per-call timeout to the delay probes (0 uses the 12-second
default, values above 60 seconds are capped at 60). Delay probes now stop
retrying immediately after an HTTP error instead of repeating until the
timeout. It carries the `v26.12.22` Xray-core / quic-go updates, stats access
adaptation, console log handler initialization, and the previous `v26.12.11`
HTTP probe timeout and active-probe cancellation fixes.

hev-socks5-tunnel 2.21.0 updates the bundled core and task system, releases
idle session stacks, adds a two-stage UDP session timeout, drops non-zero FRAG
datagrams and datagrams from other source IPs, and fixes delayed-ACK stalls,
tunnel stop hangs and the maximum-session off-by-one check.

sing-box is not embedded. Adding it would be a second core integration, not a
version bump.

## Update procedure

1. Pick a **stable** upstream tag; do not update to preview/alpha builds.
2. Fetch the tag in the submodule and check it out; confirm
   `git describe --tags --exact-match` reports the tag. CI refuses to build if
   the submodule is not exactly on a tagged release.
3. For Xray, download `libv2ray.aar` from the same AndroidLibXrayLite release
   into `android/app/libs/libv2ray.aar` (the file is gitignored; CI downloads it
   from the submodule tag automatically).
4. For HEV, run `compile-hevtun.sh` with the NDK version from
   `.github/workflows/build.yml`; verify four ABIs.
5. Confirm the component versions:
   - `unzip -l android/app/libs/libv2ray.aar` contains `jni/<abi>/libgojni.so`
     for `armeabi-v7a`, `arm64-v8a`, `x86` and `x86_64`;
   - `aapt2 dump badging` on each APK lists the expected `native-code`;
   - About/logcat shows the new Xray version after connecting.
6. Run the full validation (`testPlaystoreDebugUnitTest`, `lintPlaystoreDebug`,
   `assemblePlaystoreDebug`), the signed release, and a real-TV protocol smoke
   test (VLESS plus any available profiles; HEV and Xray TUN modes).
7. Publish a patch release with the source archive; never replace a published
   APK in place.

The CI uses the AndroidLibXrayLite tag from the submodule to download the AAR,
so the submodule gitlink and the AAR release must always move together.
