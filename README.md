# Ads Speed for Android (LSPosed / Vector)

Xposed port of [Un-JailedSpeedAds](https://github.com/SoulRune/Un-JailedSpeedAds): blocks ad SDKs, speeds up ad video and timers, with separate settings for each app.

## Builds

| APK | Framework |
| --- | --- |
| **`AdSpeed-universal-*.apk`** | Main build. Classic Xposed API: LSPosed 1.x and forks, Vector 2.x, LSPatch |
| `AdSpeed-modern-*.apk` | Fallback, libxposed API 101+ only (Vector 2.1+), in case the framework stops loading classic modules |

The hooks are the same; only the link to the framework differs. Install one build at a time; settings don't carry over between them.

## Screenshots
<img width="405" height="817" alt="Screenshot_20261128-164200_Ads Speed" src="https://github.com/user-attachments/assets/66934acd-ad0e-4984-9a72-b397200e2fba" /><img width="405" height="817" alt="Screenshot_20261128-164216_Ads Speed" src="https://github.com/user-attachments/assets/d8565a11-b2a1-4fd1-ac9f-fff5eac9b87d" />

## Settings

Apps are picked in the framework's scope; the module lists them with their own settings.

- **universal:** the scope is read with root from the LSPosed/Vector database (`/data/adb/lspd/config/modules_config.db`). Without root or the database (LSPatch) all installed apps are listed. Settings go through `XSharedPreferences`.
- **modern:** the scope comes from the framework through `XposedService`, no root needed. Long-press removes an app from the scope or adds it (under **Show other apps**).
- **Changing the scope from the module:** in modern always; in universal when Vector is installed, through its CLI (`<cli> scope add|rm com.soulrune.adspeed <pkg>/<user>`, run with root). The CLI is looked up in the module directory of the running Vector daemon, then in `/data/adb/modules/zygisk_vector` (`id=zygisk_vector`), then in any enabled Vector-compatible module, so forks and moved installs are found too. Use the **Add to / Remove from module scope** button on an app's page, or long-press it in the list. This also reaches apps that Vector's own scope screen fails to list. Restart the target app afterwards.

Without access to the settings the defaults apply: 5x speed-up, ad blocking off, store redirects blocked. Settings apply the next time the app starts.

If an app is missing from the framework's scope list, check its filters: LSPosed hides games, system apps and modules by default (⋮ → **Hide**); Vector hides system apps and other modules, and shows games.

## Features

- **Blocking:** "is the ad ready" returns `false`; where there is no such check, loading or showing is skipped. Banners are hidden.
- **Video speed-up:** `MediaPlayer`/`VideoView` and ExoPlayer (Media3, 2.x) while a full-screen ad is in front; when the app comes back, players the module sped up return to 1x. With **Include native video**, all video in the app.
- **WebView:** `playbackRate`, timer and clock speed-up, the same script as the iOS tweak. It idles in hidden web views (preloaded ads), and their video drops back to 1x.
- **Store redirects** (on by default): ads can't open Google Play, Galaxy Store, AppGallery or other stores, including the install overlay on top of the app. A store link counts as the ad's while an ad is on screen, for 3 seconds after it closes, or when ad SDK code opens it (banner clicks); the app's own rate and update buttons still work. While an ad activity is on screen, no link leaves the app. Hooks `Instrumentation.execStartActivity`, which every activity start goes through.

SDKs: Google Mobile Ads (including preloading and GMA Next-Gen), AppLovin MAX, ironSource / LevelPlay, Appodeal, FairBid, Meta Audience Network, Unity Ads, Liftoff/Vungle, Pangle, Mintegral, InMobi, Moloco, DT Exchange, BidMachine, Amazon APS, Chartboost, Yandex, Bigo, Verve HyBid, PubMatic, Ogury, MobileFuse, myTarget, Start.io, Kidoz, Smaato, Tapjoy, AdColony. HyprMX: speed-up only.

Limitations: obfuscated copies of ExoPlayer are sped up only through `MediaPlayer` with **Include native video**; the fallback JS injection works only in the main frame.

## Building with GitHub Actions

1. Create a repository and upload the folder's contents (including `.github`) with **Add file → Upload files**.
2. In the **Actions** tab, wait for the build (or *Build → Run workflow*) and download the **AdSpeed-APKs** artifact.
3. For a release, push a `v*` tag; the APKs are attached automatically.

Signing: set these repository secrets (**Settings → Secrets and variables → Actions**):

| Secret | Value |
| --- | --- |
| `SIGNING_KEYSTORE_BASE64` | the keystore file in base64 (`base64 -w0 release.jks`) |
| `SIGNING_STORE_PASSWORD` | keystore password |
| `SIGNING_KEY_ALIAS` | key alias |
| `SIGNING_KEY_PASSWORD` | key password (if empty, the keystore password is used) |

Without them the build still runs and produces `*-unsigned.apk`. Android won't install an unsigned APK; sign it with `apksigner` first. Keep the same key for every build, or a new build won't install over the old one.

## Installing

1. Install `AdSpeed-universal` (or `modern`). The package is `com.soulrune.adspeed`; uninstall an older `io.github.adspeed.android` build first.
2. Enable the module in LSPosed/Vector and tick the apps.
3. Open **Ads Speed**, grant root and configure the apps.
4. Restart the target app.

The module's **Settings** (⋮ menu): turn the root (Vector CLI) way of changing the scope on or off, pick the language (system, English, Russian), and see the version.

Troubleshooting: **Verbose log** writes to the framework log.

## License

GPL-3.0, like [Un-JailedSpeedAds](https://github.com/SoulRune/Un-JailedSpeedAds).
