# Codex Usage Dial

Check your five-hour and weekly usage from your Android home screen. Tap **Left ⇄ Used** to change the view, or tap the widget to open the app and refresh.

<img src="docs/widget.png" width="360" alt="Usage Dial on Android showing sample five-hour and weekly percentages and reset times">

*Sample readings from the Android widget test.*

**[Download the signed Android APK](https://github.com/95rajasekar/codex-usage-dial/raw/refs/heads/main/downloads/UsageDial.apk)** · [Download the project ZIP](https://github.com/95rajasekar/codex-usage-dial/archive/refs/heads/main.zip)

This independent project reads the Codex usage allowance. It reflects ChatGPT usage on accounts with [shared limits](https://help.openai.com/en/articles/20001625). Compare your first readings with **ChatGPT → Settings → Usage**. If your limits are separate, the automatic display covers Codex only.

## What works

| Setup | Availability |
| --- | --- |
| Windows PC → Android | Desktop helper and native Android widget included |
| Mac → Android | Same helper and widget |
| Android without a computer | Manual percentages and optional reset times |
| Windows or Mac → iPhone | Concept for a future iOS app and WidgetKit extension |
| Native Mac desktop widget | Concept only |

Automatic checks need an awake computer running the helper on the same trusted home network. Android schedules checks about every 15 minutes and can defer them. Check the last-sync time when you return from being offline.

## Set up automatic tracking

1. Install the APK on your Android 8+ phone. This is a self-signed test build. If you prefer to review and build the code yourself, see the build notes below.
2. On Windows or macOS, install [Node.js 22 or later](https://nodejs.org/). Download and extract the project ZIP, then open a terminal **inside the desktop folder**. Use Command Prompt on Windows.
3. Run the following commands. Skip the global installation if you already have a recent [Codex CLI](https://developers.openai.com/codex/cli/).

```sh
npm install -g @openai/codex
npm ci --ignore-scripts
npm run login
npm start
```

4. Choose **Sign in with ChatGPT** using your personal account. The login command uses the installed CLI. A developer API key alone cannot retrieve these readings.
5. Wait for the private pairing page and the message **Ready. Usage limits received.** If the page does not open, use the local path printed by the helper.
6. On your phone, scan the QR code, copy the full text into Usage Dial and tap **Connect**. Treat the QR and pairing text as private. Close the page and clear the clipboard after pairing.
7. Tap **Add to Home screen** or long-press an empty area of the launcher and select **Widgets → Usage Dial**.

Keep the helper terminal open. Press Ctrl+C to stop and run `npm start` again in the desktop folder to resume. Credentials are reused across restarts. If you only want manual readings, skip desktop setup and select **Enter limits manually**.

## Troubleshooting

- **Windows cannot find codex.** The login script checks the standard npm installation folder directly. For custom installations, run `npm prefix -g` and add the printed folder to your user Path. Reopen Command Prompt.
- **Offline.** Check the computer is awake and the helper is running. Guest networks, client isolation, VPNs and firewalls can prevent pairing. Use a trusted private network. Never forward TCP port 48761 to the internet.
- **Wrong adapter or changed IP.** Pass your computer's actual private IPv4 address, for example `npm start -- 192.168.1.42`. If the IP changes, disconnect in the app and pair again.
- **No supported limits.** Check your account, update the CLI and check `codex login status`. A missing window stays unavailable. When a reset passes, the app clears the old percentage on refresh.
- **Revoke codes.** Stop the helper, rename the local Usage Dial data directory and restart it to create fresh credentials. Re-pair each device. Keep the old directory private. The same procedure renews the two-year certificate.

## Data flow and privacy

The helper runs a local Codex app-server over standard input and output and calls [account/rateLimits/read](https://developers.openai.com/codex/app-server/). It selects only the 300-minute and 10,080-minute windows. The Android client verifies the exact paired certificate before it sends the pairing secret. The helper responds with percentages, reset times and the reading timestamp, or a short error code. The mobile app does not receive the Codex login credentials.

Local pairing material lives in `%LOCALAPPDATA%\UsageDial` on Windows or `~/.usage-dial` on macOS. The phone stores its pairing code and latest readings in app-private preferences. Anyone with the code and network access can request readings. Never post the code in an issue or video.

## Build and checks

- In `desktop/`, run `npm ci --ignore-scripts` and `npm test`. Node dependencies are pinned in the lockfile.
- In `android/`, use Bash, JDK 21, zip and Android SDK platform 36 with Build Tools 36.0.0. Set `ANDROID_HOME` and set `SIGN_PASS` privately to a strong password. Run `bash build.sh`. The output is `build/UsageDial.apk`. Keep your generated signing key and password private and backed up. A different signing key requires uninstalling the previous build, which removes local settings.
- The Android test in `android/tests/` uses Robolectric 4.14.1 and JUnit 4.13.2 with compiled Android resources. It is separate from the APK build.
- The widget, expiry handling and helper connection were tested with simulated readings. The connection test also rejected a mismatched TLS certificate. Physical-device pairing with a live account still needs verification.

**Version 1.1 APK SHA-256**

```
c21546406a8659184d556cdb25c93227280d0d125b06d9091ca3b4511a4c7830
```
