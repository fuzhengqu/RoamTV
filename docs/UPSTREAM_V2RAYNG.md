# v2rayNG upstream tracking

RoamTV is an independent Android TV derivative of
[v2rayNG](https://github.com/2dust/v2rayNG). This document records the upstream
baseline, the feature-porting policy, and the recurring review procedure.

## Baseline

| Item | Value |
|---|---|
| Upstream project | `2dust/v2rayNG` |
| Stable baseline | `2.3.15` |
| Baseline commit | `57907cf354d9769200ed4717b4430d605abe0952` |
| Baseline date | 2026-11-01 |
| Last reviewed | 2027-01-01 |
| Reviewed pre-release | `2.4.10` (2026-12-31); `2.4.9` (2026-12-25); `2.4.8` (2026-12-23) |
| Xray core in RoamTV | `26.12.31` (AndroidLibXrayLite `v26.12.31`) |

RoamTV is not a general-purpose phone client. The TV screens, navigation,
focus model and layout are the frozen v1.14 baseline. Upstream UI refactors are
not ported. Protocol, transport, import/export, routing, DNS, subscription and
security behavior is ported through the existing screens.

## Porting policy

1. Port protocol and transport support, import/export formats, subscription
   behavior, routing/DNS behavior, and security/stability fixes.
2. Keep the v1.14 layout, navigation, focus and operation semantics unchanged.
3. Add new protocol types/fields through the existing server editor, type
   picker and dialogs. Do not add a new screen for a protocol field.
4. Do not port phone-only or TV-launcher UI work, floating pill tabs, snackbars,
   dynamic layout changes, or upstream's dedicated TV main/settings screens.
5. Every port needs JVM tests for parsers/builders and a TV/emulator check.
6. Update `NOTICE` and `docs/COMPLIANCE.md` when the upstream baseline changes.
7. Sync only non-UI layers: `handler/`, `core/`, `service/`, `util/`, `fmt/`,
   `dto/`, `root/`, CI and native cores. A commit that needs a change under
   `ui/`, `res/`, the manifest, navigation, focus, layout or copy is deferred,
   even when its data layer is portable. The v1.14 baseline is not part of
   upstream sync.

## Feature matrix

Status: **Ported** means code and a named check exist in this repository;
**Present** means the feature already existed before the upstream review;
**Not applicable** means a phone/TV-launcher-only feature; **Pending** means a
known gap.

| Area | Upstream feature | Status | Notes |
|---|---|---|---|
| Transport | xdrive | Ported (v1.18) | Service, remote folder, secrets, extra JSON; Mux forced; VLESS flow dropped; no xdrive share-link parameters |
| Protocol | MASQUE (+WARP) | Ported (v1.17) | `masque://`, WARP keys, local address, remote DNS, headers, ALPN h2/h3 |
| Protocol | MASQUE transport | Present | Added with Xray 26.11.9; current core is 26.12.31 |
| Protocol | VLESS, VMess, Shadowsocks, Trojan, WireGuard, SOCKS, HTTP | Present | Existing core and editor |
| Protocol | Hysteria2/TUIC | Pending upstream core | Editor/share parsing only; no Hysteria2/TUIC outbound in Xray |
| Import | Custom outbound JSON | Ported (v1.17) | `CUSTOM_OUTBOUND`, raw outbound injected by the config builder |
| Import | Full custom client JSON | Present | `CUSTOM` path |
| Import | `v2rayn://` internal share | Present | Unsupported entries now skip instead of failing the batch |
| Import | Ruleset from network URL in clipboard/QR | Ported (v1.17) | Existing clipboard import detects HTTP(S) and fetches the JSON |
| Subscription | Custom HTTP headers | Present | Per-subscription JSON headers |
| Subscription | Header leak across redirects | Fixed (v1.17) | Custom headers and embedded credentials only on the original origin |
| Subscription | Auto-test/delete-invalid/sort after update | Present | Existing settings and update pipeline |
| Subscription | Usage info (traffic/expiry/support link) | Data present; UI pending | Upstream's info box is UI-only and is not ported; data is parsed/stored |
| Diagnostics | TCP ping with concurrency | Present | `onlyTcp` path and `PREF_REAL_PING_CONCURRENCY` |
| Diagnostics | Real-delay test timeout setting | Ported (v1.23) | Upstream 2.4.10: `PREF_REAL_PING_TIMEOUT` (default 0 = core 12 s, core caps at 60 s), passed to both outbound and active-connection delay probes; TV Settings field with 10 locale labels |
| Transport | WireGuard remoteDNS | Present | Existing WireGuard builder |
| Security | HTTPS→HTTP redirect blocked | Ported (v1.17) | `HttpUtil.getUrlContentWithUserAgent` |
| Fix | Proxy chain member remarks containing commas | Ported (v1.18) | Added `proxyChainProfileList`; legacy comma string migrated once |
| Fix | Routing rule IDs unique after import | Ported (v1.18) | Blank/duplicate IDs regenerated; order preserved |
| Fix | Imported profiles found in Default group | Pending | Needs import destination review |
| Fix | Hy2 global port hopping interval | Not applicable | Hysteria2 has no outbound in the bundled Xray core |
| DNS | Validate region, parallel query, serve stale | Pending | Behavior-changing; needs a dedicated DNS test matrix |
| Subscription | Traffic info, update options and single-subscription refresh | Pending/UI | Upstream 2.4.5 adds the info box, update choices and per-subscription refresh; the data layer already updates one subscription by GUID, the TV UI is deferred |
| DNS | Trim whitespace in comma-separated DNS lists | Ported (v1.19) | `SettingsManager.parseDnsServers`; covers domestic, remote and VPN DNS |
| Service | Dynamic SOCKS port persistence | Ported (v1.19) | `PREF_RUNTIME_SOCKS_PORT`; stable across service restarts, refreshed on every app-initiated start |
| Security | Certificate probe SNI and port validation | Ported (v1.19) | Original hostname is sent as SNI and invalid ports are rejected; the handler has no TV caller yet |
| Native | AndroidLibXrayLite `v26.12.2` security fixes | Ported (v1.19) | zstd CVE-2026-116591, GO-2026-6278, bounded certificate probes and process/asset race fixes; Xray core remains 26.11.9 |
| Fix | Root hotspot DNS when LAN sharing is off | Ported (post-v1.19) | Marked DNS queries are DNATed and an IPv6 fallback is added; app-specific exceptions stay out of the global DNS/LAN policy |
| Routing | App-specific exceptions in global DNS/LAN policy | Ported (post-v1.19) | All-app rulesets are kept out of per-app DNS/LAN policy; process-scoped rules are skipped when no UID can match |
| Routing | Routing rule edit/import failures and unchanged domains | Ported (post-v1.19) | Failed list edits, imports and preset writes are reported and rolled back; unchanged domains are preserved; the Iran rules source uses the FDeghy fork |
| Subscription | Group refresh and cached profiles | Ported (post-v1.19) | Group tabs refresh after updates; switching groups reuses cached profiles; link/QR imports keep the default group |
| Service | Root service startup off the main thread | Ported (post-v1.19) | Foreground is entered first; core and root setup run on a service-owned IO scope |
| Backup | WebDAV save and restore consistency | Ported (post-v1.19) | Failed saves keep the stored configuration; restore reloads WebDAV settings; archive creation runs off the main thread |
| Diagnostics | Logcat command failure | Fixed (post-v1.19) | Displayed entries are kept when the logcat command fails; filtering uses the active query |
| Security | Malformed download URL | Fixed (post-v1.19) | Invalid URLs are rejected before OkHttp request construction |
| Assets | Downloaded asset preservation | Fixed (post-v1.19) | Downloaded files are kept when saving an unchanged or failed source; asset writes are checked |
| Per-app | Routing switch applies to running service | Fixed (post-v1.19) | Saved switch changes restart or reload the running service; failed writes roll back |
| Server | Transport change and editor restore | Fixed (post-v1.19) | Incompatible TCP/KCP headers are reset on transport change; hidden fields and numeric text survive editor restore |
| Subscription | Auto-remove invalid and auto-sort after test | Ported (post-v1.19) | Existing test pipeline; switches exposed in Settings without changing the TV layout |
| Native | AndroidLibXrayLite `v26.12.11` core fixes | Ported (post-v1.19) | HTTP probe timeout and active probe cancellation on core stop; Xray core remains 26.11.9 |
| Import | Policy-group load-balancing strategy on v2rayN import | Ported (post-v1.21) | Upstream 2.4.8 (#6648): policy groups store numeric strategy values while other profiles keep Xray names; stored legacy values are normalized on read; v2rayN `MultipleLoad` 2/3/4 map to RANDOM/ROUND_ROBIN/LEAST_LOAD |
| Fix | Inactive XHTTP extra on save | Ported (post-v1.21) | Upstream 2.4.8 (#6650): `xhttpExtra` is validated and saved only when the selected network is XHTTP; switching transport keeps the draft but does not persist the hidden value |
| Security | Stale certificate lookup guard | Ported (post-v1.21) | Upstream 2.4.8 (#6651): a certificate response is discarded when address, port, SNI, security, pin or MASQUE ALPN changed while fetching; the TV editor exposes the existing fetch action and reports success/failure |
| Assets | Geo asset 404 fallback | Ported (post-v1.21) | Upstream 2.4.8 (#6658): `HttpUtil.downloadToFile` distinguishes 404 from other failures; built-in Geo files retry lazily from the previous non-prerelease GitHub release |
| Import | Base64 decode compatibility | Ported (post-v1.21) | Upstream 2.4.8: `Base64Util` uses `kotlin.io.encoding.Base64`, accepts optional padding, strips BOM/whitespace and tries standard then URL-safe Base64; parsers migrated with tests |
| Native | AndroidLibXrayLite `v26.12.22` and Xray core 26.12.22 | Ported (post-v1.21) | Upstream 2.4.8: submodule and `libv2ray.aar` on `v26.12.22` (Xray core 26.12.22, quic-go/Go dependencies, app/stats access and console log handler initialization) |
| Native | AndroidLibXrayLite `v26.12.31` and Xray core 26.12.31 | Ported (v1.23) | Upstream 2.4.10: library version 41, delay-probe timeout parameter, Xray/Go dependency updates; delay probes stop retrying immediately after an HTTP error |
| Transport | Per-profile Mux settings | Ported (post-v1.21) | Upstream 2.4.9 (#6534): global Mux settings/preferences removed; VLESS/VMess profiles carry Mux fields, v2rayN `MuxExtraObj.Xray` imports them, outbound writes `settings.multiplex` (maxInnerConns, xudpMaxInnerConns, reuse limits, xudpProxyUDP443); xdrive still forces Mux; TV editor exposes the fields |
| Import | v2rayN import destination subscription | Ported (post-v1.21) | Upstream 2.4.9 (#6676): `V2rayNFmt` assigns `subscriptionId = subId`; regression test covers imported profiles joining the destination subscription |
| Routing | Built-in block outbound on freedom firewall | Ported (post-v1.21) | Upstream 2.4.9 (#6683): both config templates use `freedom` with `firewall` action `block` and reply type `http`; DTO carries the firewall rule |
| UI | Upstream TV outbound editor, Mux resource keys and Azerbaijani translation | Not applicable | Upstream 2.4.8-2.4.9 TV editor Batch 8 (#6653), Mux copy keys and Azerbaijani translation are UI/copy-only; RoamTV keeps the v1.14 baseline and its own editor |
| UI | TV drawer mouse click, Logcat untagged stack frames, file-picker recreation, AppNotification style, Persian strings | Not applicable | Upstream 2.4.10: RoamTV has a persistent nav rail, displays raw Logcat lines, uses ActivityResult launchers with IO-thread reads, has no AppNotification component and does not carry those upstream string keys |
| UI | Monet dynamic colour | Ported (v1.17) | Settings switch; Android 12+ system palette; default brand palette otherwise |
| UI | Phone Compose migration, TV main/settings screens, pill tabs, snackbars | Not applicable | Frozen TV baseline |
| Phone | Camera QR scan, widgets, phone-only navigation | Not applicable | TV has no camera and uses the phone pairing flow |

## Review log

- 2027-01-01: released v1.23 (`chore(release): v1.23`, annotated tag `v1.23`,
  GitHub Release `RoamTV v1.23`). The tag run of `Build APK` passed and
  uploaded 10 release-signed APKs (Play Store and F-Droid), 10 `.sig` files,
  `RoamTV-public-key.asc` and `RoamTV-v1.23-source.zip`. All 10 detached
  signatures verify with GPG key `D0BB 2B50 A02D 764C 6AC6 401D 29D5 4B8B 1387 36F0`;
  the source archive contains the `AndroidLibXrayLite` submodule reference and
  `android/app/libs/libv2ray.aar` without `.tooling` or a root `.git`. The
  official universal APK (`versionCode=4000123`, `versionName=1.23`) installed
  and launched on an API 37 x86_64 emulator and About showed
  `Version v1.23 (Lib v41, Xray-core v26.12.31)` with no crash entries.
- 2027-01-01: verified v1.23 on a physical Sony BRAVIA 4K VH2 (Android 12 /
  API 31, `armeabi-v7a`) upgraded in place from v1.22 with the local
  release-signed `RoamTV_1.23_armeabi-v7a.apk` via `adb install -r`; all three
  existing profiles were preserved. About showed
  `版本 v1.23 (Lib v41, Xray-core v26.12.31)`. Settings showed the new
  real-delay test timeout field (default `0`); saving `5` displayed `5` and
  survived a force-stop and relaunch before being restored to `0`. Batch
  real-delay testing refreshed all three profile results (1429 ms / 181 ms /
  319 ms). Non-root VPN connections to TZ (Hysteria2) and FCKCCP-qjypi81i75
  (VLESS) created `tun0` with a foreground `CoreVpnService` and
  `Xray 26.12.31 started` core logs; the active-connection delay test while
  connected showed `连接成功：延时 178 ms`. Disconnect destroyed
  `CoreVpnService`, removed `tun0` and restored `未连接`. No `tv.roam.client`
  crash entries were recorded; root mode (the production TV has no `su`) and
  real-phone QR pairing remain not run.
- 2027-01-01: verified v1.23 on an API 37 x86_64 emulator upgraded in place
  from v1.22 with the local release-signed `RoamTV_1.23_x86_64.apk`; the
  existing `sub-c` / `sub-d` profiles were preserved. About showed
  `Version v1.23 (Lib v41, Xray-core v26.12.31)` and Check for update showed
  the current version `v1.23`. Settings showed the new
  `Real-delay test timeout (seconds, default: 12)` field with default `0`;
  saving `5` survived a force-stop and relaunch before being restored to `0`.
  VPN Connect created `tun0` (10.10.14.1/30) with `CoreVpnService` in the
  foreground and Home showed `Connected · sub-d`; Disconnect removed `tun0`,
  destroyed `CoreVpnService` and restored `Not connected`. No `tv.roam.client`
  crash entries were recorded. 61 JVM suites / 310 tests pass;
  `:app:lintPlaystoreDebug`, `:app:assemblePlaystoreDebug`,
  `:app:assemblePlaystoreRelease` and `git diff --check` pass.
- 2027-01-01: reviewed pre-release `2.4.10` (2026-12-31), covering 9 commits
  and 33 files after `2.4.9`; the stable baseline remains `2.3.15`. Ported the
  approved changes: configurable real-delay test timeout (`PREF_REAL_PING_TIMEOUT`,
  default 0 = core 12 s, core caps at 60 s) with a TV Settings field and 10
  locale labels, and AndroidLibXrayLite `v26.12.31` / Xray core 26.12.31
  (library version 41, per-call delay probe timeout, Xray/Go dependency
  updates). Not ported: upstream TV drawer mouse click (#6702), file-picker
  recreation (#6690), Logcat untagged stack frames (#6708), AppNotification
  style (#6711) and Persian translation (#6715), which are inapplicable to
  RoamTV's persistent nav rail, existing ActivityResult launchers, raw Logcat
  rendering, absence of AppNotification and string set.
- 2027-01-01: released v1.22 (`chore(release): v1.22`, annotated tag `v1.22`,
  GitHub Release `RoamTV v1.22`). The tag run of `Build APK` passed and
  uploaded 10 release-signed APKs (Play Store and F-Droid), 10 `.sig` files,
  `RoamTV-public-key.asc` and `RoamTV-v1.22-source.zip`. All 10 detached
  signatures verify with GPG key `D0BB 2B50 A02D 764C 6AC6 401D 29D5 4B8B 1387 36F0`;
  the published universal APK (`versionCode=4000122`, `versionName=1.22`)
  installed and launched on an API 37 x86_64 emulator and About showed
  `Version v1.22 (Lib v40, Xray-core v26.12.22)` with no crash entries.
- 2027-01-01: verified v1.22 on a physical Sony BRAVIA 4K VH2 (Android 12 /
  API 31, `armeabi-v7a`) upgraded in place from v1.21 with the release-signed
  `armeabi-v7a` APK. About showed `v1.22 (Lib v40, Xray-core v26.12.22)`;
  VPN Connect created `tun0` and Disconnect stopped the core, destroyed
  `CoreVpnService` and removed `tun0`; per-profile Mux fields appeared and
  persisted across force-stop before being restored to off; external import
  showed a redacted preview, ignored an invalid `roamtv://` host and opened
  valid links; API 31 pairing opened directly and its HTTP server stopped on
  cancel; Geo asset download succeeded via direct fallback. No
  `tv.roam.client` crash entries were recorded. QR scanning with a real phone
  and root mode (the production TV has no `su`) remain not run.
- 2026-12-31: completed the v1.22 emulator verification and fixes. On an
  API 37 x86_64 release-signed build upgraded in place from v1.21, verified
  About `v1.22 (Lib v40, Xray-core v26.12.22)`, per-profile Mux display and
  persistence across restart, no global Mux settings, external-import
  redacted confirmation and invalid-host rejection, subscription UpdateAll
  with empty headers refreshing Home without a restart, TLS certificate
  fingerprint matching the local test server, API 37 local-network permission
  prompt, per-app toggles and VPN Connect/Disconnect removing `tun0` and
  destroying `CoreVpnService`. Fixed the two emulator-discovered defects:
  empty/null request headers in `JsonUtil.parseHeadersToMap` and missing
  Home/group refresh after `SubscriptionRepository.updateAll` / `updateOne`.
  Also fixed Disconnect not tearing down a bound `VpnService` by letting
  `ManagedServiceLifecycle.requestStop()` release resources without waiting
  for `onDestroy`, with JUnit coverage. 60 JVM suites / 306 tests pass;
  `:app:lintPlaystoreDebug`, `:app:assemblePlaystoreRelease` and
  `git diff --check` pass. On the release emulator, Geo download and QR
  pairing were not completed end to end (GitHub unreachable / NAT address
  without Wi-Fi or Ethernet); Geo download was subsequently verified on the
  physical TV above.
- 2026-12-29: ported the approved `2.4.8`/`2.4.9` items: policy-group
  strategy import (#6648), inactive XHTTP extra save (#6650), stale certificate
  lookup guard (#6651), Geo asset 404 fallback (#6658), Base64 compatibility,
  per-profile Mux (#6534), v2rayN destination subscription (#6676),
  freedom/firewall block rule (#6683) and AndroidLibXrayLite `v26.12.22` /
  Xray core 26.12.22. JVM tests cover the parsers, builders, editor mapper,
  settings state and asset fallback. `:app:testPlaystoreDebugUnitTest`,
  `:app:lintPlaystoreDebug` and `:app:assemblePlaystoreDebug` pass. An
  x86_64 API 37 emulator smoke test confirmed the localized Mux fields and
  persistence across restart, the certificate-fetch button in TLS settings,
  no global Mux settings and Xray-core `26.12.22` in About. No app version
  bump or release was made; physical TV testing remains deferred at the
  user's request.
- 2026-12-28: reviewed pre-releases `2.4.9` (2026-12-25) and `2.4.8`
  (2026-12-23), covering 20 commits after `2.4.7` (`c149b06`..`49a17b3`);
  the stable baseline remains `2.3.15`. Nine items are pending approval:
  v2rayN policy-group strategy import (#6648), inactive XHTTP extra save
  (#6650), stale certificate lookup guard (#6651), Geo asset 404 fallback
  (#6658), Base64 decode compatibility, per-profile Mux (#6534), v2rayN
  destination subscription (#6676, already present in the working tree),
  blackhole-to-freedom firewall rule (#6683) and AndroidLibXrayLite
  `v26.12.22` / Xray core 26.12.22. Not ported: upstream TV editor (#6653),
  copy/translation-only changes, repo housekeeping and four dependency bumps.
  No app code or UI was changed for this review.
- 2026-12-18: reviewed pre-releases `2.4.6` (2026-12-13) and `2.4.7`
  (2026-12-18), covering 50 commits after `2.4.5`. Applied 21 code fixes and
  6 build/native updates; 2 items were already present, 1 optional test-only
  item was skipped, and 20 were not applicable. The stable baseline remains
  `2.3.15`.
- 2026-12-19: real-device check on Sony BRAVIA 4K VH2 (Android 12/API 31,
  `armeabi-v7a`, 1920x1080). A release-key-signed version 1.19 build installed
  over the existing install with all profiles preserved; About shows
  `v1.19 (Lib v40, Xray-core v26.11.9)`. Home, group, routing, per-app, assets,
  settings, more, backup/restore, logcat and About screens opened; the new
  auto-remove and auto-sort switches toggled and were restored off. Non-root
  VPN start/stop with a live profile started Xray 26.11.9 and disconnected
  cleanly with no crash log. Root-mode lifecycle was not run because the
  production TV has no `su`.

## Review procedure

1. Check `https://api.github.com/repos/2dust/v2rayNG/releases/latest` and the
   tag list. Pre-releases are reviewed but are not treated as the stable
   baseline without an explicit decision.
2. Compare the release notes and commits since the last reviewed commit.
3. Classify each change as protocol/feature, security/fix, UI-only, or
   phone-only.
4. Port protocol/feature/security items through the existing TV screens; add
   JVM tests and a TV/emulator check.
5. Update this matrix, `NOTICE` and `docs/COMPLIANCE.md` when needed.
6. Publish a patch release; never replace a published APK in place.

## Recurring review

A weekly agent task checks the upstream stable and pre-release tags, compares
them with this document, and reports new gaps. It must not modify app code or
UI without approval.
