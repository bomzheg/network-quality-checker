# Net Checker (network-quality-checker)

Android app that pings your own lists of IP addresses and domains, grouped the way you like,
and shows a colored status for every entry and every group.

## Features

- **Groups** of targets you create yourself (e.g. "Home LAN", "VPN", "Public DNS").
- **Targets**: IPv4, IPv6 or domain names. Paste several at once (newline / space / comma separated);
  pasted URLs are reduced to their host.
- **Toggles** on every group and every entry — disabled ones are not checked.
- **Colored indication**: 🟢 OK · 🟡 warning (packet loss or latency above threshold) · 🔴 error ·
  🔵 checking · ⚪ not checked / disabled. Groups show the worst status of their entries.
- **Details** for every entry, in any state (including OK): DNS resolution time and addresses,
  packets sent/received, loss %, RTT min/avg/max, jitter, TTL, ICMP errors
  (e.g. *Destination Host Unreachable*), exit code and the raw `ping` output.
- Check all / per group / per entry, pull-to-refresh, optional auto re-check while the app is open.
- Settings: pings per check, reply timeout, latency warning threshold, auto re-check interval.

Checks use the device's system `ping` binary (ICMP, no root needed). If `ping` cannot be
executed, the app falls back to a TCP connect to port 443/80 and says so in the details.
Data is stored locally in the app's private storage.

## Download

Every pull request and every push to `main` builds the APKs in GitHub Actions (`.github/workflows/android.yml`):
open the workflow run → **Artifacts** → `net-checker-apk`.
Pushing a tag `v*` (e.g. `v1.0.0`) also publishes a GitHub Release with the APKs attached.

## Release signing (optional)

Without secrets the release APK is signed with the CI runner's throw-away debug key, so it installs,
but each build has a different signature (you'd need to uninstall before updating).
For updatable builds add these repository secrets:

| Secret | Value |
| --- | --- |
| `SIGNING_KEYSTORE_BASE64` | `base64 -w0 release.jks` |
| `SIGNING_STORE_PASSWORD` | keystore password |
| `SIGNING_KEY_ALIAS` | key alias |
| `SIGNING_KEY_PASSWORD` | key password |

Create a keystore with:

```sh
keytool -genkeypair -v -keystore release.jks -alias netchecker -keyalg RSA -keysize 4096 -validity 10000
```

## Build locally

Requires JDK 17+ and the Android SDK (API 35).

```sh
./gradlew testDebugUnitTest assembleDebug
# app/build/outputs/apk/debug/app-debug.apk
```
