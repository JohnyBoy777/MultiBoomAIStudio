# Test plan before calling this app usable

1. **Series:** Create a cartoon series, exit the app, relaunch, and confirm the same project appears. Delete a disposable series and confirm its child records disappear.
2. **Cast and storyboard:** Create two heroes, attach owned photos, create an episode, add three scenes, edit/reorder scenes, and verify data persists after restart.
3. **Story template:** Generate a local offline script with a theme and check four draft scenes appear with the heroes' names. Clearly identify it as a template, not an AI-generated show.
4. **Speech:** Tap 'Слушать' on a scene. If Russian TTS isn't installed, the app must not claim speech worked. Check a device with voice data installed.
5. **Video:** Attach three local images, export 640×360 H.264, verify saved MP4 plays in system player, frames move, subtitles do not clip, and output is silent. Check with and without hardware support for flexible input images.
6. **Backup:** Export JSON, import it, verify duplicated project metadata and that media must still be provided separately.
7. **Privacy:** App has no network permission. Confirm no request for accounts, payments, private data collection or automatic YouTube upload.
8. **Failures:** Test cancelled photo picker, empty scene list, export >90 seconds, app background during render, revoked image URI, small phone and large text settings.

Automated compile is necessary but not sufficient. No real-device tests have been executed in this session.
