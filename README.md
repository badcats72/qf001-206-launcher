# 206 Launcher

![206 Launcher: an open source launcher for the Peugeot 206 head unit (QF001 / UIS7862)](images/banner.jpg)

A custom home screen and a set of ADB scripts for the cheap Android head units built on the **QF001** platform
(Unisoc **UIS7862s**, 1024x600 screen), sold under many brand names: **Hizpo, Junsun, AWESAFE, Ossuret, Podofo, SMARTY Trend, ROCO K706**… (see [Same unit, other names](#same-unit-other-names)).
Made for **Peugeot 206**, but the launcher works in any car fitted with this kind of unit.

> [!IMPORTANT]
> **Built by an AI, meant to be installed with an AI.**
> This project was created by **Claude**, Anthropic's AI, which wrote all the code and scripts, assisted by a human who tested everything in the car and guided the work.
> Setting it up takes many technical steps, so it is **mainly designed to be installed by an AI assistant such as Claude** (for example Claude Code on a Windows PC). **Just send it the link to this page** and ask it to install the launcher on your head unit: the step-by-step instructions for the AI are in [`CLAUDE.md`](CLAUDE.md) and [`docs/AI-SETUP.md`](docs/AI-SETUP.md). You will only have to turn on wireless ADB on the unit's screen ([how-to](docs/ADB-WIFI.md)), and it will guide you through that too.

| Before: the unit's stock launcher | After: 206 Launcher |
|:---:|:---:|
| <a href="images/before-stock-launcher.png"><img src="images/before-stock-launcher.png" width="420" alt="Stock launcher"></a> | <a href="images/after-206-launcher.png"><img src="images/after-206-launcher.png" width="420" alt="206 Launcher"></a> |

| Fuel log | Maintenance |
|:---:|:---:|
| <a href="images/fuel-log.png"><img src="images/fuel-log.png" width="420" alt="Fuel log"></a> | <a href="images/maintenance.png"><img src="images/maintenance.png" width="420" alt="Maintenance"></a> |
| **Day mode: home screen** | **Day mode: theme and text size** |
| <a href="images/home-day.png"><img src="images/home-day.png" width="420" alt="Home screen in day mode"></a> | <a href="images/customise-day.png"><img src="images/customise-day.png" width="420" alt="Customise menu in day mode: theme and text size"></a> |
| **Customise menu** | **Customise menu (continued)** |
| <a href="images/customise-menu.png"><img src="images/customise-menu.png" width="420" alt="Customise menu"></a> | <a href="images/customise-menu-2.png"><img src="images/customise-menu-2.png" width="420" alt="Customise menu, continued"></a> |

**The interface is available in English, French, German, Italian, Spanish, Portuguese, Dutch and Polish** (Customise menu).

Real screenshots of the unit (1024x600). **Day mode** (white background, readable in full sunlight) switches with the headlights; the other screenshots are in night mode. The Customise menu is shown in blue, one of the available colours. Click an image to see it at its real resolution.

## Why

The stock launcher is a generic one made for every car: a speedometer, a weather widget, a tiny map preview and four app shortcuts. What I actually use while driving is **Waze, big**, and **Spotify, small**. The unit also ships with a dozen useless apps.

## What the launcher does

Black interface, with the red-orange of the 206's dashboard lighting (instruments, clock and trip display, climate control) (other colours available, see [Customising](#customising)).

**Day and night:** by day, a white background with a darker accent colour, much easier to read in full sunlight; at night, the black interface. In **Auto**, the launcher follows the unit, which switches with the headlights. **Text size** can be set too (Small, Normal, Large).

- **Waze in a large frame** on the home screen (a free-form window), started by itself when the unit boots or wakes up (ignition back on). A "close Waze" square (press twice).
- **Compact Spotify strip**: cover, title, artist, progress. Spotify is started in the background with the ignition. No on-screen controls: the steering wheel and the unit's buttons already do that.
- **Its own status bar**, replacing the stock one: home, clock (optional), GPS satellites, Bluetooth, Wi-Fi, mobile network, battery voltage, volume, recent apps, back. Pull down for the notifications. It steps aside for full-screen videos.
- **Fuel log**: fill-ups, L/100 km by the full-tank method, cost per 100 km, history with edit and delete, a warning on unusual values. LCD-style figures.
- **Maintenance reminders** for the 206 2.0 16V (oil and filters, spark plugs, timing belt, brake pads, tyres, MOT), by distance and by date. A small wrench appears next to the fuel figure when something is due.
- **Mileage from the GPS:** once you have entered the odometer reading, it moves on by itself with the distance measured by the GPS, and the distance of the next fill-up is filled in for you. Both are estimates and can be corrected at any time.
- **Physical buttons reassigned** (see `autoradio/boutons.ps1`):

  | Button | Stock | Now |
  |---|---|---|
  | GPS | the navigation app, full screen | the navigation app in its frame on the home screen |
  | BAND | FM radio | Spotify full screen (press again: home) |
  | MODE | source switch | YouTube ↔ Twitch |
  | CALL | phone | GPS reset |

- **GPS reset** without rebooting, on demand: long press on the GPS icon of the status bar, or the CALL button.
- **App drawer**: long press to add an app to the shortcuts or to hide it from the list.
- **Customise menu**: touch the car outline on the fuel screen. Language, theme (day / night), text size, colour, button LEDs, car outline, clock, navigation app, music player.

## Tested unit

| Unit | Platform | Chip | RAM + storage | Real Android | Screen | Car |
|---|---|---|---|---|---|---|
| Hizpo 7" | QF001 (ROCO K706) | Unisoc UIS7862s | 8 GB + 128 GB (as sold) | 10 (announced as 14) | 1024x600, 160 dpi | Peugeot 206cc 2.0 16V |

Other QF001 units should behave the same, but are not tested. If you try one, please [open an issue](../../issues) with your unit's model and what works or not.

### Same unit, other names

This head unit is the same hardware sold under many brands, often as a "7 inch Android car radio for Peugeot 206 / 206 CC / 206 SW" (2-DIN, with a frame for the car). Known names:

| Brand / model | Notes |
|---|---|
| **Hizpo** | tested unit |
| **Junsun** | same hardware |
| **AWESAFE** | same hardware |
| **Ossuret** | same hardware |
| **Podofo** | same hardware |
| **SMARTY Trend** | same hardware |
| **ROCO K706** | name of the platform's reference board |

The same unit is sold in several memory sizes: **1 GB + 32 GB, 2 GB + 32 GB, 3 GB + 32 GB, 4 GB + 32 GB, 6 GB + 64 GB and 8 GB + 128 GB** (RAM + storage, as advertised). The tested one is the 8 GB + 128 GB. On the smaller versions, the launcher should work the same, but Waze in its frame plus Spotify may feel heavier: the app cleanup below helps the most there.

**Lighter and smoother:** in use, the unit feels more fluid after the setup. The optional app cleanup (`menage.ps1`) stops the preinstalled apps that ran all the time for nothing (voice assistant, demo apps, a network test tool…), which frees memory and processor time; on the tested unit, the fan also became much quieter. The launcher itself is a small app (about 1.3 MB) with no third-party library.

How to recognise it: the system settings show a version starting with `QF001`, the factory settings ask for a code (`114477` turns on the developer options), and the unit announces "Android 14" while really running Android 10 on a Unisoc UIS7862s. Seen under another name? Please [open an issue](../../issues) and it will be added.

### Optional equipment: reversing camera, OBD, tyre pressure

These units can take a **reversing camera**, an **OBD dongle** and **tyre pressure sensors (TPMS)**. This project was set up and tested **without** them, but nothing in it removes their support:

- **Reversing camera:** shown by the unit's own system when reverse gear is engaged, above the launcher, as before. The launcher only hides its app ("AUX") from the app drawer: long press > "Show in the list again" if you want it back.
- **OBD:** the preinstalled Torque app is only hidden from the app drawer, same as above.
- **Tyre pressure (TPMS) and camera apps:** `menage.ps1` (optional app cleanup) disables the stock TPMS app and a camera app by default. If you use them, run `.\menage.ps1 -GarderPneus -GarderCamera -Appliquer`, or simply skip `menage.ps1`. An AI assistant following [docs/AI-SETUP.md](docs/AI-SETUP.md) asks you about this first.

## What you need

**The easy way:** a Windows PC and an AI assistant such as **Claude** (Claude Code). Send it this page with the intention of installing the launcher on your head unit: it tells you what to do, step by step, and **installs the tools it needs itself** (ADB, and a Java JDK if it builds the app). PowerShell is already part of Windows.

In detail, the setup uses:

- A Windows PC with PowerShell (built into Windows) and the [Android platform-tools](https://developer.android.com/tools/releases/platform-tools) (ADB) in `%LOCALAPPDATA%\Android\platform-tools`. A JDK 17 or newer only to build the app yourself.
- The unit and the PC on the **same Wi-Fi network** (a phone hotspot works).

### Turning on wireless ADB

Done once on the unit's screen, about 10 minutes: see the step-by-step guide **[docs/ADB-WIFI.md](docs/ADB-WIFI.md)** (developer options, engineering menu, connection, troubleshooting).

> [!CAUTION]
> **Never type the codes 22558800 or 22558899** in the unit's Factory settings: they wipe the unit (factory reset).

## Install

**With an AI assistant (recommended):** send it the link to this repository and ask it to install the launcher. It follows [docs/AI-SETUP.md](docs/AI-SETUP.md), checks each step and asks you before changing anything.

**By hand:** get the scripts (`Code` > `Download ZIP` on this page, folder `autoradio`) and the APK from the [Releases](../../releases/latest) (`206-launcher-vX.apk`), put the APK in the `autoradio` folder, then:

```powershell
.\connecter.ps1 -Ip xxx.xxx.x.x                         # the unit's IP address
.\audit.ps1                                             # read-only: what is on the unit
.\sauvegarde.ps1                                        # DO THIS FIRST: backs up the unit's settings
.\deployer.ps1 -Apk .\206-launcher-v1.3.apk -Freeform   # installs, grants permissions, sets as home (then reboots)
.\menage.ps1                                            # optional: lists the useless stock apps; -Appliquer disables them
.\boutons.ps1                                           # optional: reassigns BAND / MODE / CALL (-GarderAppel keeps CALL)
```

The APK alone is not enough: installed by hand, the launcher works, but without the permissions only ADB can grant (buttons, GPS reset, its own status bar after a reboot), without the GPS button and without Waze in its frame. The scripts do that part. Every change they make is listed, with its manual command, in [docs/AI-SETUP.md](docs/AI-SETUP.md).

To build it yourself instead (JDK 17+), run `.\deployer.ps1 -Freeform` from a clone of this repository: it compiles `launcher206` first.

To undo everything: `.\restaurer.ps1 -Dossier .\sauvegarde_YYYYMMDD_HHMMSS`. It re-enables the apps, and puts back the stock launcher, navigation app, screen density, animations and buttons.

## Customising

### In the launcher (no computer needed)

Touch the car outline at the top of the fuel screen to open the **Customise** menu:

| Setting | Choices |
|---|---|
| Language | Français, English, Deutsch, Italiano, Español, Português, Nederlands, Polski. French and English were written with the project; the other languages were translated by Claude and checked on the unit, corrections from native speakers are welcome (open an issue) |
| Theme | **Auto** (follows the unit: day by default, night when the headlights are on), **Day** (white background, darker accent colour for sunlight) or **Night** (black background) |
| Text size | **Small**, **Normal** (default, 15% larger) or **Large** (25% larger): the whole launcher and the status bar |
| Colour | 206 orange (default), red, amber, green, cyan, blue, purple, pink, white, any hue on the free colour bar, or **RGB** (the whole launcher slowly cycles through the rainbow, in sync with the LEDs: mostly for fun). The whole interface follows, status bar included |
| Button LEDs | **Default** (the colour set in the unit's settings), **Theme** (follows the interface colour; each preset was calibrated by eye on the tested unit, and an "Adjust LEDs" bar fine-tunes it), **Custom** (a colour of your own, independent of the interface, previewed live on the LEDs), **RGB**: a smooth **rainbow** cycle, or the unit's own **breathing** effect |
| Car outline | 206, 206 CC, 206 SW or 206 Sedan (shown on the home screen and the fuel screen) |
| Text under the outline | Free text, up to 28 characters, e.g. `PEUGEOT 206 1.4 HDI` |
| Touch sounds | Off (default) or On. Experimental, see [Known problems](#known-problems) |
| Status bar | With or without the clock |
| Navigation | **Waze** or **Google Maps**: the app shown in the home screen frame and opened by the GPS button |
| Music strip | **Spotify only**, or **any player** (Deezer, YouTube Music, Apple Music, the unit's own player…): the strip shows the one that is playing |

### In the code or the scripts

These need a rebuild (`.\deployer.ps1`) or a script run. They are not tested on my unit: open an issue if one does not behave.

- **Keep the CALL button for phone calls** (or MODE, or BAND): run `.\boutons.ps1 -GarderAppel` (`-GarderMode`, `-GarderBand`) instead of `.\boutons.ps1`. To undo the buttons entirely, `restaurer.ps1` puts back the unit's original button file.
- **Choose the apps of the MODE button:** edit `MODE_CYCLE` at the top of [`KeyActions.kt`](launcher206/app/src/main/java/fr/auto/launcher206/KeyActions.kt). Each line is one step of the cycle (the first installed app of the line is used). For example, to cycle between the unit's USB music, the FM radio and the AUX input:

  ```kotlin
  val MODE_CYCLE = listOf(
      listOf("com.qf.musicplayer"),        // USB / SD music
      listOf("com.android.fmradio.ext"),   // FM radio
      listOf("com.qf.backcar"),            // AUX / video input
  )
  ```

  `.\audit.ps1` lists the package names of every app on the unit.
- **BAND opens another music app:** replace `SPOTIFY` in `toggleSpotify()` of the same file with the app's package name.
- **Another car outline:** draw the car in profile, front on the left, as a coloured line on a transparent background, then run `.\tools\silhouette.ps1 -Source drawing.png -Nom car_outline_xxx` from `launcher206`: it makes the white outline the launcher needs. Add the model to the list in [`CarModels.kt`](launcher206/app/src/main/java/fr/auto/launcher206/CarModels.kt) and it appears in the Customise menu.
- **New colour presets:** the list is `PRESETS` in [`Palette.kt`](launcher206/app/src/main/java/fr/auto/launcher206/Palette.kt). The colour themes themselves are generated by `launcher206/tools/generer_couleurs.ps1`.

## What was changed on the unit

Everything goes through ADB and the permissions a normal app can be granted. **Nothing on the system partitions is modified**: verified boot is locked on this unit.

- The launcher is set as the home screen, and declared to the unit's own system (`config_service`) as its launcher and its **navigation app**: this is how the GPS button reaches Waze.
- Free-form windows are turned on (Waze in its frame).
- Permissions granted by ADB: `WRITE_SECURE_SETTINGS` (the unit clears the accessibility services at every boot: the app turns its own back on), `READ_LOGS` (buttons, see below), location, phone state.
- Useless apps disabled (optional, `menage.ps1`): the TXZ voice assistant and its services, Google app, Android Auto, HERE Maps, the tyre pressure and camera demo apps, the stock weather app, a network test tool. The fan of the unit became much quieter.
- The panel button map (`/great/key/panel_study.*`) is edited to reassign BAND, MODE and CALL.

## How it works (technical notes)

- **Buttons:** the unit filters the panel keys itself, before Android: an accessibility service never sees them. The keys are mapped to arrow keys that do nothing on this unit, and the launcher reads them from the unit's own log (`KeyStudyManager: scancode=… keycode=…`).
- **Wake-up detection:** during deep sleep the CPU stops, so the gap between `elapsedRealtime` and `uptimeMillis` grows. A jump in that gap means the ignition is back on: the launcher comes back to the front and starts Waze and Spotify.
- **Waze in a frame:** started with `ActivityOptions.setLaunchBounds` and the free-form windowing mode, which this unit supports once turned on.
- **Full-screen videos:** the status bar is drawn by the accessibility service; it listens to the system's "full screen" signal and hides itself while a video is full screen.
- **Button LEDs:** the unit's settings send the colour to the microcontroller with `McuManager.RPC_SendSetQicaideng({r, g, b, animation}, 4)` on the `mcu_service` ("qicaideng": seven-colour light). The launcher calls the same method, and sends its colour again after each wake-up, since the unit restores its own colour at start. The unit's stored colour (`persist.sys.color.light.value`) is never changed: a reboot always gives back the original LEDs.
- **Colours:** every colour of the interface is a theme attribute; one theme per hue is generated (`tools/generer_couleurs.ps1`), and the code uses the same formulas.
- **Screenshots with a fake position:** `DemoGps` sets a test GPS position, and can only be triggered from ADB (it requires the `DUMP` permission). Instructions are in the file.

## Known problems

- The GPS button sometimes hides Waze instead of showing it. Under watch.
- The Google Maps and "any player" options are built but not tested in the car (I use Waze and Spotify).
- Touch sounds (off by default) are experimental: the sound is too harsh and lowers the music while it plays. To be reworked.
- The GPS mileage is an estimate: it cuts corners slightly and counts nothing without a GPS fix (tunnels, cold start).
- Return to the home screen at wake-up: fixed (the unit was force-stopping the launcher before sleep), still being confirmed over several days.
- ADB over Wi-Fi must be turned on again after a full reboot of the unit (sleep is fine).

## Organisation

| Folder | Content |
|---|---|
| `launcher206/` | The Android app (Kotlin, no third-party library) |
| `autoradio/` | PowerShell scripts: connect, audit, back up, deploy, app cleanup, buttons, restore |
| `docs/` | [Wireless ADB how-to](docs/ADB-WIFI.md), [setup guide for AI assistants](docs/AI-SETUP.md) |
| `images/` | Screenshots of this page |

## Credits

- [DSEG7](https://www.keshikan.net/fonts-e.html) and [Michroma](https://fonts.google.com/specimen/Michroma) fonts, under the SIL Open Font License (see `launcher206/LICENCES-polices/`).
- The four car outlines (206, 206 CC, 206 SW, 206 Sedan) were drawn by me.

## Legal

A personal project, not affiliated with or endorsed by Peugeot, Stellantis or the makers of these head units. Peugeot and 206 are trademarks of their owners. Use at your own risk: these scripts change settings of your unit (a backup and a restore script are provided).

The code of this repository is under the MIT licence ([LICENSE](LICENSE)). The fonts keep their own licence (SIL OFL).
