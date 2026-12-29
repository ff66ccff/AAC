# Phase 5 | Official Minecraft 1.8.9 launchers on Windows

Both installed launchers have a direct game launch route. The commands below come from the installed Electron bundles and Windows protocol registrations. Logs dated 2026-12-29 confirm earlier official JVM starts. They do not show anyone invoking these routes. This investigation opened neither launcher and did not verify a fresh game start or in-world behavior.

## Run one client at a time

Use PowerShell in `E:\AAC` under the Windows account that owns the launchers. Python 3.13.14 and `psutil` 7.1.3 were present here. Complete any sign-in or update in the official UI. The helper writes just the decimal game PID to stdout, with progress and errors on stderr.

**Check Lunar memory first.** The saved 12,912 MB allocation is risky with 8–10 GiB free. The first command reports available physical memory in MiB. The Lunar example requests 4,096 MB for this launch only. Check `* Memory:` in the new log block to confirm what Lunar applied. Leave room for the JVM's native allocations, graphics and other programs.

```powershell
Set-Location 'E:\AAC'
[math]::Floor((Get-CimInstance Win32_OperatingSystem).FreePhysicalMemory / 1024)
$gamePid = python tools\launch_official_1889.py --launcher lunar --lunar-ram-mb 4096 --wait-timeout 180
```

For CheatBreaker, use a separate run.

```powershell
$gamePid = python tools\launch_official_1889.py --launcher cb --wait-timeout 180
```

After either command, check that the process is still alive. Use `$gamePid` because `$PID` is PowerShell's own process ID.

```powershell
if ($LASTEXITCODE -eq 0 -and $gamePid) {
    Get-CimInstance Win32_Process -Filter "ProcessId=$gamePid" |
        Select-Object ProcessId, Name, CreationDate, ExecutablePath
}
```

- Omit `--lunar-ram-mb` to use Lunar's saved settings after checking available RAM or lowering the allocation in the UI.
- For a manual test, use `--manual` in place of the RAM option or add it to the CB command. This opens the official UI. Select the profile or version below and press Play once. Use `--watch-only` instead to start the watcher **before** launching from a shortcut or another shell.
- The default wait is 180 seconds. The helper snapshots running JVMs before launch and polls for new `java.exe` or `javaw.exe` processes. An existing game is skipped. If two candidates match in a poll, it fails. Timeout or an error returns nonzero. Check sign-in, updates, profile, memory and log timestamps before retrying.
- A PID confirms process creation only. Verify the game reaches the menu and then the test world. Exit the game and quit the launcher, including the tray if needed. The helper never clicks, edits settings, attaches to Java or kills processes, even on timeout. The official apps may write their usual logs and settings. Keep raw command lines and full logs private because they can contain account data.

## Lunar Home 3.8.13-ow

`%USERPROFILE%\.lunarclient\settings\launcher.json` has `settings.gameProfile=b8396065-74d2-4033-b3f9-406d54f062d2`, `allocatedMemory=12912`, `computerStartup=CLOSED` and `afterLaunchAction=SHOW`. The last setting controls window visibility **after** launch. The selected profile row in `.lunarclient\db\profiles.db` (opened read-only) is `Minecraft 1.8`, game version `1.8.9`, module `lunar`. Its `game_directory` is `D:\Minecraft\.minecraft`, overriding the global `%APPDATA%\.minecraft`. The profile has no separate memory override.

### Direct launch alternatives

Use **one** of these only if launching independently of the helper, for example with `--watch-only` in another shell. The first uses the stored allocation. The second requests 4,096 MB.

```powershell
$lunar = "$env:LOCALAPPDATA\Programs\Lunar Client\Lunar Client.exe"
Start-Process -FilePath $lunar -ArgumentList '--launch','b8396065-74d2-4033-b3f9-406d54f062d2','--show-window'
```

```powershell
Start-Process 'lunarclient://launch?profile=b8396065-74d2-4033-b3f9-406d54f062d2&ram=4096&showWindow=true'
```

- `HKCR\lunarclient\shell\open\command` points to `"Lunar Client.exe" -- "%1"` under the installation above. Lunar's Windows shortcut writer also passes `--` followed by a profile URL.
- In `resources\app.asar`, `dist-electron/electron/content-root.js` parses `--launch <profile>` or `--launch=<profile>`, `--show-window`, `--server` and `--world`. A bare `--launch` supplies no target. The parser stops at `--`. `main.js` handles `lunarclient://` on startup and on a second invocation. Its production `launch` and `play` routes resolve a profile ID or name. The `ram` query supplies requested memory for that session.
- `lunarclient://launch` uses the selected profile. There is no separate last-played switch evident here. The handler does not use `version=1.8.9` to select a profile. Use the ID for a reproducible run. Expected routing messages include `[Electron] Deep-link found in app-ready process arguments` and `[DeepLink] Handling route for launch`.

### Identify the correct JVM

Inspect `%USERPROFILE%\.lunarclient\logs\launcher\main.log`. The following excerpts are from lines 4421 and 4471–4500, with timestamps and unrelated lines omitted. The indented fields belong to the preceding `[Launch]` entry. Match the **new** block.

```text
[Launch] Starting new session (ID: 78185a8a-1001-478f-b4e5-59b0505062cd)
[Launch] Spawning JVM process with following configuration...
         * Subversion: 1.8.9
         * Directory: D:\Minecraft\.minecraft
         * Memory: 12912MB
         * Profile ID: b8396065-74d2-4033-b3f9-406d54f062d2
[Launch] System info: Profile: Lunar 1.8.9, branch master
[Launch] JVM process started with following outputs...
         * PID: 71984
         * Start Time: 2026/12/29 22:32:54
```

- This log records selected properties, the Java path and PID. It omits the full command line. Lines 4489 and 4495 show `-Dlunar.dataDir=C:\Users\66ccff\.lunarclient`, `-Djava.library.path=…\offline\multiver\natives\2c1ff92b89616ced` and Zulu 17.0.21.1 `bin\javaw.exe`. In `profiles\1.8\logs\ichor-boot.log`, lines 64 and 67 show `offline\multiver\lunar.jar` and `Launching Minecraft 1.8.9 v1_8`.
- `main.js` builds `--version 1.8.9`, `--classpathDir`, `--ichorClassPath` and `--launchId`. On Windows without a wrapper, it moves `-cp` into the `CLASSPATH` environment variable before spawning Java. The helper checks the data directory, version and multiver directory, then matches `--launchId` to the log session containing both the profile ID and the candidate PID. The profile ID and launch ID are different.
- The three starts at 06:23:11, 22:17:13 and 22:32:54 had PIDs 69500, 31252 and 71984. All exited. Each `%USERPROFILE%\.lunarclient\profiles\1.8\logs\session-*.jsonl` has `-XX:+DisableAttachMechanism` on lines 9–11 via `JDK_JAVA_OPTIONS`, `JAVA_TOOL_OPTIONS` and `_JAVA_OPTIONS`. Searching `main.log` alone misses this. Expect standard JVM attach to be disabled.
- `session-1798553828900-447ce927-d21f-42a0-b2c1-b063eb6cb585.jsonl` lines 258–262 record `OutOfMemoryError: Unable to allocate 1048576 bytes` in `ByteBuffer.allocateDirect` for PID 31252. Lines 320–321 show `-Xmx12912m` and the attach flag. This was a native buffer allocation failure. The heap limit alone does not establish the cause.

## CheatBreaker 2026.11.0

`%APPDATA%\CheatBreaker\launcher\settings.json` has `version=1.8.9`, `ram=4096`, a `25u36` JRE installation, `game_dir=D:\Minecraft\.minecraft`, `startup_action=disabled`, `launch_action=minimize`, `deep_link_launch_behavior=use_current` and `deep_link_default_version=recommended`. Minimizing after launch is expected. The Start menu shortcut has no arguments and opens the launcher.

### Direct launch alternative

```powershell
$cb = "$env:LOCALAPPDATA\Programs\cheatbreaker\CheatBreaker.exe"
Start-Process -FilePath $cb -ArgumentList 'cheatbreaker://launch?version=1.8.9'
```

`HKCR\cheatbreaker\shell\open\command` points to `"CheatBreaker.exe" "%1"`. In `resources\app.asar`, `index.js` accepts the URL on startup and second invocation. The `launch` host sends `launch-game-custom` to `js/app.513d97ce.js`, which waits for login and connection, maps `version` or `ver` containing `1.8` to `1.8.9` and calls the game launcher. Look for `Launching custom game with options:` on a link run. No dedicated last-version CLI was found. `--hidden` controls window visibility. The EXE string scans for both clients found generic Electron switches such as `--profile-electron-init`. The game-specific argument handling was in the bundles.

### Identify the correct JVM

The launcher log is `%APPDATA%\CheatBreaker\logs\renderer.log`, with `rendererOld.log` alongside it. There was no separate log under `launcher\`. Lines 54–89 contain the following argument sequence, abbreviated to omit account fields.

```text
[DEBUG] [GameLauncher] Launching with Arguments:
 C:\Users\66ccff\AppData\Roaming\CheatBreaker\jres\26738921646a110b\bin\javaw.exe
-Djava.library.path=C:\Users\66ccff\AppData\Roaming\CheatBreaker\downloads\natives
-Xmx4096M
-Xms1024M
-cp
…;C:\Users\66ccff\AppData\Roaming\CheatBreaker\downloads\versions\1.8.9\1.8.9.patch
Start
--gameDir
D:\Minecraft\.minecraft
--launcherVersion
2026.11.0
```

The renderer logs the arguments immediately before `spawn`. Line 121 and `downloads\logs\1.8.9\latest.log` line 9 show `OptiFine_1.8.9_HD_U_M6_pre2` at 22:06:00. Neither renderer log recorded a game PID or `-XX:+DisableAttachMechanism`. Absence from logged arguments does not prove attach availability.

The helper requires the exact installed patch as a semicolon-delimited classpath entry, main class `Start` and `--launcherVersion`. Since an offline process can use the same patch, it also checks that the Java parent image is the installed `CheatBreaker.exe`. The returned PID always belongs to Java. The renderer can be a different process from the launcher invocation. A custom wrapper, inaccessible parent, changed installation path or changed log format can cause a timeout.

## Verification scope

Read-only `--watch-only` checks timed out cleanly for both clients. With process creation mocked, the matcher accepted all three Lunar sessions using reconstructed argument fields and accepted CB's logged classpath with a simulated official parent. It rejected wrong sessions, a non-launcher CB parent and ambiguous matches. A fresh official launch and a live PID comparison remain Phase 5 checks.
