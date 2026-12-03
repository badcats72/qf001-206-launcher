# Turning on wireless ADB on a QF001 head unit

Everything in this project goes through **ADB** (Android Debug Bridge): a link between your PC and the head unit that lets the PC install apps and change settings. On these units it runs over **Wi-Fi**, so no cable is needed.

Done once, it takes about 10 minutes. Tested on a Hizpo 7" (QF001, Unisoc UIS7862s, real Android 10). Menu names can differ slightly on other firmwares.

> [!CAUTION]
> In the **Factory settings** code box, **never type `22558800` or `22558899`**: they wipe the unit (factory reset). Only use the codes below.

> [!WARNING]
> While wireless ADB is on, any device on the same Wi-Fi network can control the unit. Use your own phone's hotspot or your home network, and turn the unit's Wi-Fi off when you do not need it.

## What you need

- A Windows PC with the [Android platform-tools](https://developer.android.com/tools/releases/platform-tools). Unzip them to `%LOCALAPPDATA%\Android\platform-tools` (the scripts look there).
- The head unit and the PC on the **same Wi-Fi network**. A phone hotspot works well in the car. Some hotspots isolate their clients from each other: if the connection fails, try another network.

## 1. Turn on the developer options

1. On the head unit, open **Settings** (the unit's car settings), then **Factory settings**.
2. Type the code **`114477`**. This turns on Android's developer options.
   *(On some firmwares, tapping 7 times on Settings > About > Build number works too.)*
3. Open Android's **Settings > System > Developer options** and turn on **USB debugging**.

## 2. Open ADB on the network (port 5555)

1. Go back to **Factory settings** and type the code **`4455`**: the engineering menu opens.
   **Do not change anything else in this menu.**
2. Find the command field, type exactly:
   ```
   adb shell setprop service.adb.tcp.port 5555
   ```
   then press **Start** (or the button next to the field).
3. In **Developer options**, turn **USB debugging off, then on again**. ADB restarts and now listens on the network.

## 3. Find the unit's IP address

On the unit: **Settings > Wi-Fi**, touch the connected network. Note its IP address: four numbers separated by dots (written `xxx.xxx.x.x` below).
*(Or look for the unit in your phone hotspot's / router's list of connected devices.)*

## 4. Connect from the PC

In PowerShell, from the project's `autoradio` folder:

```powershell
.\connecter.ps1 -Ip xxx.xxx.x.x
```

or directly:

```powershell
& "$env:LOCALAPPDATA\Android\platform-tools\adb.exe" connect xxx.xxx.x.x:5555
```

The first time, the unit shows **"Allow USB debugging?"**: tick **Always allow from this computer** and press **Allow**.

Check:

```powershell
& "$env:LOCALAPPDATA\Android\platform-tools\adb.exe" devices
```

The unit must be listed as `xxx.xxx.x.x:5555  device`.

## After a sleep or a reboot

- **Ignition off and on (sleep):** wireless ADB stays on. Just connect again.
- **Full reboot** (unit restarted, battery disconnected…): on the tested unit, ADB on the network was off again. Redo step 2 (`4455`, command, USB debugging off/on). The project also sets `persist.adb.tcp.port 5555`, which keeps it on across reboots on some units.
- The IP address can change: check it again (step 3) if the connection fails.

## Troubleshooting

| Message / symptom | What to do |
|---|---|
| `cannot connect … (10060)` or timeout | Not on the same network, wrong IP, unit asleep, or port closed: check the IP, then redo step 2 |
| `unauthorized` | Accept the "Allow USB debugging" prompt on the unit's screen |
| `offline` | `adb kill-server`, then connect again |
| `failed to authenticate` | Turn USB debugging off/on on the unit, connect again, accept the prompt |
| No command field in the `4455` menu | Your firmware's engineering menu differs: look for an entry such as "ADB", "Network ADB" or "Wireless debugging" in Developer options, or connect a USB cable if the unit has a USB OTG port |

## Turning it off

In **Developer options**, turn **USB debugging** off. To also remove the "always on the network" setting: `adb shell setprop persist.adb.tcp.port ""` before turning it off, then reboot.
