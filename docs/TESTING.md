# Test plan

The 18 JVM tests recorded in [TEST-RESULTS.txt](../TEST-RESULTS.txt) were run on the original 0.2.0 development sources. They cover decoding, path geometry, thresholds, stale fixes, acknowledgement, re-arming and route identity. The rider reported a successful Karoo 3 test of that beta. The matrix below is for the separately signed distribution build. It remains to be run on hardware.

Record device model, Karoo OS version, APK hash and outcome for each case. Use a familiar route and stop before using the touchscreen.

- [ ] Install the signed APK on a clean device. Check the version and test sound.
- [ ] Deny overlay access. Test the fallback **Mute current detour** in settings.
- [ ] Grant overlay access. Preview and dismiss the floating button.
- [ ] Start recording a saved route. Verify silence on track, then a warning after sustained deviation beyond 30 m.
- [ ] With native rerouting enabled, tap **Mute Detour**. Stay off track for 20 seconds. Check that the warning stays silent and Karoo continues updating its own directions.
- [ ] Pause and resume while still off route. Check that the detour stays muted.
- [ ] Rejoin within 19.5 m for two fixes. Leave again and confirm that the alert returns.
- [ ] Test **Resume off-track alerts**, route changes, ride end and breadcrumb navigation.
- [ ] Test installation from the developer account's Extension Library using the hosted manifest. Check that the app icon, description and version display as expected.

Please share only redacted screenshots. An actual photo of the alarm and settings screen can be added to the optional screenshotUrls listing field later.
