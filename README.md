<img src="docs/icon.png" alt="" width="76" align="right">

# Track Guard for Karoo

Track Guard sounds three short beeps if you ride away from a saved route. Take a side road on purpose? Tap **Mute Detour** once. Karoo can keep recalculating and giving directions while Track Guard waits for you to rejoin.

[Releases](https://github.com/heroseloi/karoo-track-guard/releases) · [Privacy](PRIVACY.md) · [Report a problem](https://github.com/heroseloi/karoo-track-guard/issues) · [Release history](CHANGELOG.md)

## Install the beta on Karoo 3

1. Download the signed APK from [Releases](https://github.com/heroseloi/karoo-track-guard/releases) to your phone. Select **Share → Hammerhead Companion** and accept the installation on Karoo. See [Hammerhead's sideloading guide](https://support.hammerhead.io/hc/en-us/articles/31576497036827-Companion-App-Sideloading).
2. Open **Apps → Extensions → Track Guard**. Test the warning sound before the ride.
3. For the floating button, select **Enable on-screen mute button**, grant Track Guard permission to display over other apps, then test the button. You can also mute a detour from Track Guard settings without granting this permission.
4. Choose a saved route and start recording. Leave your preferred Karoo rerouting settings in place.

**Moving from the early development APK?** The public build uses a different signing certificate. Record your settings, uninstall the earlier Track Guard build and install the new one. Removing the app clears its preferences. This is a one-time migration if the maintainer keeps the same release key.

## On a ride

| Setting | Default | Other options |
| --- | --- | --- |
| Distance from the saved route | 30 m | 15, 20, 40, 50, 75, 100 or 150 m |
| Time outside that distance | 2 s | Two fixes only, or 4, 6 or 10 s |
| Repeat warning | Every 5 s | Once, or every 3, 10, 15, 30 or 60 s |
| First warning banner | On | Off |
| Chime when back on track | Off | On |
| Only while recording | On | Off |

The alarm requires at least two location samples. Acknowledging a detour stops future warning beeps. A sound already playing can finish. Karoo's own audio alerts are independent. If you want to hear warnings again during a detour, choose **Resume off-track alerts** in settings.

Track Guard re-arms after two location samples within 65% of your alert distance (19.5 m at the default setting). Choosing a different saved route, reversing it or ending the ride also clears an accepted detour. A recalculated return path leaves it muted. A brief GPS outage or pause preserves the mute. Restarting the extension clears it.

## What to expect

The developer tested the earlier 0.2.0 build on a Karoo 3. This independent beta has no Hammerhead or SRAM endorsement. Check the release build on a familiar route before relying on it. Turn-by-turn directions to a pin and rides without a saved route are outside its scope.

Track Guard measures distance to the nearest segment anywhere on the saved route. Parallel roads, crossings, loops and GPS drift can affect detection. The extension relies on Karoo for current position, route and ride state. It suspends alarms when position events go stale for 12 seconds or route data for 25 seconds. Continuous monitoring may affect battery life.

## Development

Use JDK 17, Android SDK Platform 34 and Build Tools 34.0.0. Set ANDROID_HOME or configure the SDK in Android Studio.

```sh
python3 tools/check_manifest.py
./gradlew :app:testDebugUnitTest :app:assembleRelease
```

On Windows use gradlew.bat. The build produces an unsigned release APK under app/build/outputs/apk/release. Sign it with your own key before installation. Read the [release checklist](docs/RELEASING.md) and [test plan](docs/TESTING.md).

The bundled [Hammerhead SDK](https://github.com/hammerheadnav/karoo-ext) 1.1.10 builds locally without a GitHub Packages token. See the [SDK license](karoo-sdk/LICENSE) and [dependency notices](app/src/main/assets/THIRD-PARTY-NOTICES.txt). Those licenses apply to their respective components. No separate open-source license has been selected for the Track Guard application code.
