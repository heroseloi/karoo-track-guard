# Publishing and Hammerhead submission

## First release

Use the distribution kit outside this repository for the initial upload, or build and sign the APK yourself. Do not commit the signing key, password, local configuration or personal contact details. Keep an encrypted backup of the release key and store its password separately. Android updates must use a compatible signing certificate.

The following links are reserved for this project. They become usable after the corresponding publication steps.

| Destination | Value |
| --- | --- |
| Developer or project website | https://github.com/heroseloi/karoo-track-guard |
| Add Extension → manifest URL | https://raw.githubusercontent.com/heroseloi/karoo-track-guard/main/manifest.json |
| Release tag | v0.2.0-beta |
| Signed GitHub release asset | TrackGuard-0.2.0.apk |
| Public listing icon | https://raw.githubusercontent.com/heroseloi/karoo-track-guard/main/docs/icon.png |
| Package ID | com.trackguard.karoo |

1. Push the main branch. Check that the repository is public. Review CI results.
2. Sign the release APK with a privately held key, verify the signature and test it on Karoo. For this release the publisher uses a version-specific GitHub prerelease link. Make the release public with the exact asset name above.
3. Run `python3 tools/check_manifest.py --live` to check the public listing, icon and APK without authentication. Compare the displayed APK checksum against your local signed file. The raw link can take a few minutes to refresh.
4. Follow [Hammerhead's developer guide](https://support.hammerhead.io/hc/en-us/articles/53739708787099-Extensions-Self-Service-for-Developers). Enter accurate developer contact details, add the manifest URL in Extensions, and test installation on the Karoo signed into that developer account.
5. Request review from hammerhead.integrations@sram.com. Include the manifest, repository URL, tested hardware and firmware, and the reason for the optional overlay. Both parties must sign SRAM's SDK agreement before public approval. Track progress in the dashboard.

## Subsequent releases

Increment the Android version code, update the version name and matching strings in the service, settings and notices. Update the changelog and manifest. Run the tests and verify the APK with Android Build Tools. Use the same private release key. Publish the new versioned asset before switching the public manifest to its URL. Keep previous release assets intact. Verify the live manifest again.

See the [manifest fields](https://hammerheadnav.github.io/karoo-ext/karoo-ext/io.hammerhead.karooext.models/-karoo-app-manifest/index.html) and [Android app signing guidance](https://developer.android.com/studio/publish/app-signing).
