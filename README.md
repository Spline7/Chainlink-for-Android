# Chainlink for Android

A website blocker for Chrome and Firefox on Android that uses a [Brick](https://getbrick.com) as a physical key. Companion to [Chainlink for Windows](https://github.com/Spline7/Chainlink).

- **Linked:** sites on your blocklist are covered in Chrome and Firefox. The rest of the browser works normally. The blocklist can't be edited and the app can't be uninstalled.
- **Unlinked:** nothing is blocked, and you can edit the blocklist or uninstall.
- **To switch:** open Chainlink and tap your Brick. There is no other way to link, and the only other way to unlink is with your recovery words.

Not affiliated with Brick. Chainlink doesn't talk to the Brick app; it only recognises the same physical tag. Any NFC tag with a fixed ID works too.

> **Status:** early version, written with Claude for a Xiaomi 17 Pro Max.

## Install

1. Download `Chainlink.apk` from this repo's **Releases** page, open it on your phone and allow the install.
2. Open Chainlink and follow the setup steps: site blocking, uninstall protection, pairing your Brick, and recovery words. If the site blocking switch is greyed out, open **App info**, tap the menu and choose **Allow restricted settings**.
3. On Xiaomi phones, open App info, turn on **Autostart** and set battery to **No restrictions**.
4. Tap your Brick to link.

## Recovery words

Pairing your Brick shows six random words. Send them to someone you trust and delete your own copy, including from Recently deleted. If your Brick goes missing, choose **Use recovery words** in the app and enter them to unlink and uninstall. Wrong guesses add a short delay.

If you lose both the Brick and the words, see the limits below.

## Privacy

There is no internet permission, account or telemetry. The accessibility service receives events only from Chrome, Firefox and the Settings apps it guards, and saves nothing it reads. The Brick's ID and the recovery words are stored as salted hashes. New words are kept readable only until you confirm you've sent them.

## Limits

Chainlink adds friction; it isn't unbreakable.

- Only Chrome (`com.android.chrome`) and Firefox (`org.mozilla.firefox`) are covered, including their private modes. Block other browsers with Brick.
- It reads the address bar, so a browser update that changes it can stop blocking until Chainlink is updated.
- Android refuses to uninstall an active device admin app. While linked, Chainlink also closes the Settings screens that would switch it off. App info is recognised by its English "Force stop" button.
- Safe mode, a computer with ADB, or a factory reset can still get around it.
- If Android stops the service, blocking stops until it's turned back on.

## Build

Run `sh build.sh` on Ubuntu or Debian. The packages it needs are listed at the top. It runs the tests, then builds `Chainlink.apk`.

The first build creates `signing.jks` if there isn't one. Android only installs an update signed with the same key as the installed version, so back it up and **never commit it**.

## License

MIT. See [LICENSE](LICENSE).
