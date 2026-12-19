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
| Last reviewed | 2026-12-18 |
| Reviewed pre-release | `2.4.7` (2026-12-18); `2.4.6` (2026-12-13) |
| Xray core in RoamTV | `26.11.9` (AndroidLibXrayLite `v26.12.11`) |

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
| Protocol | Xray 26.11.9 MASQUE transport | Present | AndroidLibXrayLite `v26.12.11` |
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
| UI | Monet dynamic colour | Ported (v1.17) | Settings switch; Android 12+ system palette; default brand palette otherwise |
| UI | Phone Compose migration, TV main/settings screens, pill tabs, snackbars | Not applicable | Frozen TV baseline |
| Phone | Camera QR scan, widgets, phone-only navigation | Not applicable | TV has no camera and uses the phone pairing flow |

## Review log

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
