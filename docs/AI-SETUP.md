# Setup guide for AI assistants

This file is written for an AI assistant (Claude or another) that a user has asked to set up **206 Launcher** on their own head unit. It lists every change this project makes, how to make it, how to check it, and how to undo it. A human can follow it too.

The project was built and tested on **one** unit: Hizpo 7", platform **QF001** (also sold as ROCO K706 and other names), Unisoc **UIS7862s**, real **Android 10** (the unit claims Android 14), screen 1024x600 at 160 dpi, in a Peugeot 206cc. Other QF001 units are likely close but **not identical**: verify every step on the user's unit instead of assuming.

## Rules for the assistant

1. **Talk to the user in their own language**, in plain words. Most users are not developers. Explain each step before doing it, and what they will see on the unit's screen.
2. **Back up before changing anything** (`autoradio/sauvegarde.ps1`). Never skip it.
3. **Never type, suggest or send the factory codes `22558800` or `22558899`**: they wipe the unit. The only codes this guide uses are `114477` (developer options) and `4455` (engineering menu).
4. **Never** install MCU / firmware / CAN box updates, flash anything, or try to modify system partitions (verified boot is locked on these units; it can brick them).
5. Ask the user before each step that changes the unit, and before anything that closes or disables one of their apps. Optional steps (app cleanup, buttons) are the user's choice.
6. **Verify after each step** with the check given below. If a result differs from what this guide expects, stop and tell the user what you see instead of improvising.
7. The user's personal data (fuel log, maintenance, home address in their navigation app) stays on their unit: never copy it elsewhere.

## Environment

- The scripts in `autoradio/` are **Windows PowerShell 5.1** scripts. They expect ADB in `%LOCALAPPDATA%\Android\platform-tools\adb.exe`. On macOS / Linux, run the equivalent `adb` commands given in each step by hand.
- Scripts containing accents must be saved as **UTF-8 with BOM**, or PowerShell 5.1 misreads them.
- Long or quoted shell commands: PowerShell 5.1 mangles quotes passed to `adb shell`. Write a small `.sh` file, `adb push` it to `/data/local/tmp/`, then `adb shell sh /data/local/tmp/file.sh`.
- If `adb devices` shows `offline`: `adb kill-server`, then connect again.
- Use the scripts of this repository (latest version, `autoradio/`) and the APK of the latest release (`Releases` page, `206-launcher-vX.apk`). Building from source instead needs a JDK 17+ and the Android SDK (`launcher206/`, Gradle).

## Step 1. Wireless ADB

The user does this on the unit's screen: follow [ADB-WIFI.md](ADB-WIFI.md) with them, one step at a time. Then connect:

```powershell
.\connecter.ps1 -Ip <unit IP>
```

**Check:** `adb devices` lists `<IP>:5555  device`.

## Step 2. Check that the unit is compatible

Run `.\audit.ps1` (read-only), and these checks:

```
adb shell getprop ro.build.version.release        # expected: 10 (real Android version)
adb shell service list | grep -E "config_service|mcu_service"   # both must exist (QF system)
adb shell getprop persist.sys.qf.launcher         # a launcher package (QF system present)
adb shell ls /great/key/                          # panel_study.xml / .cfg (button map), for step 6
adb shell wm size; adb shell wm density           # 1024x600 / 160 on the tested unit
```

If `config_service` or `mcu_service` is missing, this is not a QF unit: the launcher still runs as a home screen, but the GPS button, button reassignment and LEDs will not work. Tell the user before going on.

## Step 3. Back up

```powershell
.\sauvegarde.ps1
```

**Check:** a folder `autoradio\sauvegarde_YYYYMMDD_HHMMSS\` exists, with `paquets_actives.txt`, `settings_*.txt`, `lanceur.txt`, `qf_maps.txt`, `qf_launcher.txt`, `getprop.txt`. Keep this folder: `restaurer.ps1` needs it.

## Step 4. Install the launcher

```powershell
.\deployer.ps1 -Apk .\206-launcher-v1.3.apk -Freeform
```

(Without `-Apk`, it builds from `launcher206/` first.) What it does, with the manual equivalent:

| Change | Manual command | Check |
|---|---|---|
| Install | `adb install -r app.apk` | `adb shell pm path fr.auto.launcher206` |
| Notification access (music strip, Waze state) | `adb shell cmd notification allow_listener fr.auto.launcher206/fr.auto.launcher206.MediaListener` | `settings get secure enabled_notification_listeners` contains it |
| Accessibility service (status bar, buttons, wake-up, "close Waze") | `settings put secure enabled_accessibility_services fr.auto.launcher206/fr.auto.launcher206.ForceStopService` and `settings put secure accessibility_enabled 1` | the orange status bar appears |
| Wireless ADB kept after reboot (if the firmware allows) | `setprop persist.adb.tcp.port 5555` | `getprop persist.adb.tcp.port` |
| Permissions | `pm grant fr.auto.launcher206 android.permission.<P>` for `WRITE_SECURE_SETTINGS`, `READ_LOGS`, `ACCESS_FINE_LOCATION`, `READ_PHONE_STATE` | `dumpsys package fr.auto.launcher206 \| grep granted=true` |
| Home screen | `cmd package set-home-activity fr.auto.launcher206/.MainActivity` | Home button shows the launcher |
| QF launcher + navigation app (GPS button) | `setprop persist.sys.qf.launcher fr.auto.launcher206`, `setprop persist.sys.maps fr.auto.launcher206`, `service call config_service 3 s16 launcher_default_app s16 fr.auto.launcher206`, `service call config_service 3 s16 navi_default_app s16 fr.auto.launcher206` | `getprop persist.sys.maps` |
| Not killed before sleep | append `fr.auto.launcher206` to `/great/sleep/sleep_whitelist` (create `/great/sleep`, owner `system`, file mode 644) | `cat /great/sleep/sleep_whitelist` |
| Back to home at wake-up | `setprop persist.sys.navi_boot true` ("start navigation at boot": at wake-up the unit opens the navigation app, i.e. the launcher) | `getprop persist.sys.navi_boot` |
| Free-form windows (Waze in its frame), then reboot | `settings put global enable_freeform_support 1`, `settings put global force_resizable_activities 1` | after reboot, touching the frame opens Waze inside it |

After the reboot, wireless ADB may be off again: redo step 2 of ADB-WIFI.md with the user if needed.

Why these are needed:
- The unit **clears the accessibility services at every boot**. With `WRITE_SECURE_SETTINGS`, the launcher turns its own service back on.
- **Before every sleep** (ignition off), the unit force-stops every running app that is not in its whitelists (`android.qf.os.QFSleepWakeup.killAppsBeforeSleep`; lists: `/system/config/NotKillAppsBeforeSleep.ini`, read-only, and `/great/sleep/sleep_whitelist`, one process-name prefix per line, re-read at each sleep). A force-stopped launcher loses its accessibility service, so at wake-up whatever was on top (often a Settings screen) stays on screen. Hence the whitelist entry and `persist.sys.navi_boot`.
- `READ_LOGS`: the unit filters the panel keys before Android, so the launcher reads them from the unit's log (step 6).
- The QF system re-applies its own config at boot: launcher and navigation must also be written through `config_service` (code 3 = write, code 4 = read).

## Step 5. Optional: app cleanup

```powershell
.\menage.ps1            # dry run: shows what would be disabled
.\menage.ps1 -Appliquer # disables (pm disable-user), reversible
```

**Before that, ask the user which optional equipment their car has**: a reversing camera, tyre pressure sensors (TPMS), an OBD dongle. With TPMS sensors add `-GarderPneus`, with a camera app in use add `-GarderCamera` (or skip `menage.ps1`). The reversing camera image itself is handled by the unit's system and is not affected; the OBD app (Torque) and the camera app ("AUX", `com.qf.backcar`) are only hidden from the launcher's app drawer, never disabled.

Show the dry-run list to the user and ask before applying. Notable entries: the TXZ voice assistant (runs constantly, heats the unit, the fan gets loud), Google app, Android Auto, **ZLink (wireless CarPlay / Android Auto: keep it if the user uses it)**, HERE Maps, demo apps, the stock weather app, Magic iPerf.

Never disable: `com.qf.*` apps other than `com.qf.weather2` (car settings, Bluetooth, CAN box `com.qf.vehicle`, `com.qf.keystudy` which holds the button map, `com.qf.framework` which hosts the MCU service), `com.android.*` system apps, Google Play services.

Hiding apps from the launcher's app drawer needs no ADB: long press an app in the drawer.

## Step 6. Optional: physical buttons

```powershell
.\boutons.ps1                    # BAND, MODE and CALL
.\boutons.ps1 -GarderAppel       # keep CALL for phone calls (also -GarderMode, -GarderBand)
```

How it works: the unit maps panel keys in `/great/key/panel_study.xml` and `.cfg` (`keycode=…, whereRoad=…, adNum=…`; `adNum` is the resistor value of the key and **differs between units**: the script finds it by key name). BAND (`panel.key.radio`), CALL (`panel.key.call.accept`) and MODE (`panel.key.mode`) are remapped to scancodes 103 / 108 / 105 (DPAD up / down / left), which do nothing on the unit. The reload broadcast is `am broadcast -a com.qf.action.UPDATE_KEY_STUDY_ACTION`. The launcher reads each press from the log line `KeyStudyManager: scancode=… keycode=… isLongPress=…`.

**Check without touching the unit:**

```
adb shell log -p d -t KeyStudyManager "scancode=153 keycode=19 lowData=1 isLongPress=false"   # = BAND -> Spotify opens
```

Then ask the user to press each button.

The original files are saved by the script in `autoradio\sauvegarde_boutons_<date>\`.

## Step 7. Final checks with the user

- Home button: the launcher. Touch the frame: the navigation app opens inside it.
- GPS button: opens the navigation app in its frame (`adb shell am start -n com.qf.carsettings/.activity.NavigationStartupActivity` simulates it).
- Ignition off, wait one minute, ignition on: the launcher comes back with the navigation app in its frame (wake-up is detected by a jump between `elapsedRealtime` and `uptimeMillis`).
- If the music strip says "Music access needed", notification access was not granted (step 4).

Then show the user the **Customise** menu (touch the car outline on the fuel screen): language, colour, button LEDs, car outline, clock, navigation app (Waze / Google Maps), music player (Spotify / any).

## Undo everything

```powershell
.\restaurer.ps1 -Dossier .\sauvegarde_YYYYMMDD_HHMMSS
```

Re-enables the disabled apps, restores the stock launcher and navigation app (props and `config_service`), density, animations, free-form setting, accessibility list, and the original button files. Then reboot. The LED colour is never changed permanently (a reboot restores it), and the launcher can be uninstalled with `adb uninstall fr.auto.launcher206`.

## Reference: facts about the QF001 platform

| Topic | Fact |
|---|---|
| Developer options | Factory settings code `114477` |
| Engineering menu | Factory settings code `4455` (command field: `adb shell setprop service.adb.tcp.port 5555`) |
| Wipe codes | `22558800`, `22558899`: **never** |
| QF config | `service call config_service 3 s16 <item> s16 <value>` writes, `… 4 s16 <item>` reads. Items: `launcher_default_app`, `navi_default_app`, `default_volume`, `color_picker_set`, `color_dynamic_trans` |
| Navigation app | `persist.sys.maps`. The GPS button opens `com.qf.carsettings/.activity.NavigationStartupActivity`, which launches that package (with category LAUNCHER) |
| Button LEDs | `McuManager.RPC_SendSetQicaideng(byte[]{r, g, b, animation}, 4)` on `mcu_service` (hosted by `com.qf.framework`), sent as MCU command 24 `[9, r, g, b, anim]`. Stored colour: `persist.sys.color.light.value` (re-sent at boot). On the tested unit, the green LED is ~4.5 times brighter than the red one |
| Day / night | The system night mode follows the headlights (`persist.sys.dark_mode_headlight`) |
| Battery voltage | `sys.qf.update_battery_power` (tenths of a volt); volume shown by the unit: `sys.media.vol` |
| At wake-up | The unit restores whatever task was on top (often Settings). With `persist.sys.navi_boot=true` it also opens the navigation app (`persist.sys.maps`, here the launcher). The launcher also brings itself back to the front if it was not force-stopped (sleep whitelist) |
| ADB shell | Runs as **root** on the tested unit (`uid=0`): tell the user to keep the unit's Wi-Fi off when not needed |
| Hidden APIs | `ActivityOptions.setLaunchWindowingMode` is blocked: put `android.activity.windowingMode` (5 = free-form) in the options bundle instead |
| Verified boot | Locked: no RRO overlays, no system changes |

## Adapting the project

See the README's **Customising** section: MODE button apps (`MODE_CYCLE` in `KeyActions.kt`), car outlines (`tools/silhouette.ps1`, `CarModels.kt`), colour presets (`Palette.kt`, `tools/generer_couleurs.ps1`), translations (`tr("français", "English")` next to each text; other languages in `Translations*.kt`, keyed by the English text, `{}` for inserted values).
