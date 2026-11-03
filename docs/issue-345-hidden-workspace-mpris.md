# Hidden-workspace MPRIS latency

## Regression history

[Issue #345](https://github.com/MetrolistGroup/metrolist-kmp-issues/issues/345), including [the original investigation](https://github.com/MetrolistGroup/metrolist-kmp-issues/issues/345#issuecomment-5873976697), records 30.6–57.5 ms playback-status updates while visible and 1,207.9–1,880.1 ms off-workspace on Hyprland 0.56.2. D-Bus calls returned in 3.8–12.3 ms. The EDT dump caught a native `swapBuffers` wait. These are historical measurements, not measurements of this change.

Commit `6efec1601` added compositor visibility tracking and hid the Skia layer off-workspace. The reporter confirmed the fix in rc2 (`f70a0cae6`). Commit `c132cb08f`, between rc2 and rc5 (`d44cb8675`), added a one-second delay before hiding to address [#719](https://github.com/MetrolistGroup/metrolist-kmp-issues/issues/719). Its `collectLatest` restarted that delay on each visibility event, including title and focus events. This restored a period of off-workspace GL swaps and could postpone hiding indefinitely under repeated events.

Compose changed from 1.12.1 to 1.13.0-beta01 in this interval. The current resolved Skiko is 0.156.0; its `GLFrameBatch` still filters on `layer.isShowing` and its Linux renderer still performs vsync swaps on the main dispatcher. No application vsync/frame-limit change appeared in the rc2-to-rc5 history. The delayed hide is a source-level regression; distinguishing any additional driver or dependency regression requires native measurements.

## Correction

The observer now processes conflated workspace events without a debounce or delayed hide. Before hiding the GL layer, it rasterizes Skiko's retained picture through `screenshot()`, copies its pixels into a Java-owned premultiplied ARGB image and paints it in a Swing component at the layer's bounds. Skiko's `toBufferedImage()` shares the screenshot's native pixels, so that view cannot outlive the screenshot. The owned image also avoids Swing reading each pixel through Skiko's direct-buffer adapter. This preserves the last frame for compositor animations without another GL buffer swap. The image follows layer bounds changes and is released when live rendering resumes or the observer is disposed. A window that has not rendered its first picture pauses without a snapshot. Unknown compositor state and IPC failures restore live rendering.

Each window owns its retained frame. Pinned windows and windows visible on another monitor continue rendering. The main window and mini-player keep their existing artwork and playback-visibility notifications. MPRIS and playback still run on Main, including sync and guest checks. Vsync, the frame limiter, and non-Hyprland rendering are unchanged.

## Verification

Run the desktop compiler, window backend tests and lint through the lane wrapper:

```bash
/mnt/work/projects/Metrolist-KMP-lanes/bin/gradlew-lane :desktopApp:compileKotlinJvm :desktopApp:jvmTest --tests 'com.metrolist.desktop.window.*' :desktopApp:ktlintCheck
```

The backend tests cover immediate pausing, repeated hidden-state events, rapid return without a late hide, workspace classification, IPC timeouts and socket cancellation. They cannot establish native presentation or audible latency.

On Hyprland, start playback in an isolated profile. Run this probe from a terminal first with Metrolist visible, then with its window on another workspace. It measures command acknowledgment separately from the observed playback-status change and stops if the status does not change within five seconds:

```bash
python3 - <<'PYPROBE'
import subprocess
import time


def playerctl(*args):
    return subprocess.check_output(
        ["playerctl", "--player=metrolist", *args], text=True, timeout=5
    ).strip()


for sample in range(6):
    before = playerctl("status")
    if before not in ("Playing", "Paused"):
        raise SystemExit("Start a track before running this probe")
    start = time.monotonic()
    playerctl("play-pause")
    acknowledged = time.monotonic()
    while playerctl("status") == before:
        if time.monotonic() - start > 5:
            raise SystemExit("Playback status did not change within five seconds")
        time.sleep(0.005)
    changed = time.monotonic()
    print(f"{sample + 1}: return={(acknowledged-start)*1000:.1f} ms, "
          f"status={(changed-start)*1000:.1f} ms")
    time.sleep(0.3)
PYPROBE
```

These polling timings include subprocess and D-Bus overhead. Also listen for actual pause/resume timing. Record the packaged revision, Java/Skiko versions, renderer, GPU/driver and Hyprland version. Compare visible and hidden results, including the first second after leaving, and capture `jcmd <pid> Thread.print` while hidden if delays persist.

Check rapid workspace round trips, long workspace animations, special workspaces, pinned windows, multiple monitors, both playback windows, minimize/tray restore, resizing while hidden and closing while hidden. The last frame must remain visible throughout the outgoing animation with no white flash, and live content must resume on return. Exercise play/pause, seek, next/previous and stop, checking track metadata and audio. Compare CPU and frame pacing during visible animation and while hidden; reject tearing, uncapped rendering, stale overlays or lifecycle hangs.

## Local smoke result

On Hyprland 0.56.2, Java 25.0.5 and Skiko 0.156.0, an isolated guest profile launched with the compiled desktop/shared classes and existing package dependencies. A departure screenshot retained the Home content, and returning restored live rendering. A heap check found one retained-frame component while hidden and none after return. This was a native smoke run, not a packaged-release acceptance run.

Six MPRIS volume changes per phase measured 8.4–29.9 ms readback while visible, 224.0 ms for the first departure sample, 8.6–11.1 ms for subsequent hidden samples, and 7.4–8.6 ms after return. The transition thread dump was in Swing image painting, not GL swapping. Rasterizing and presenting the snapshot still costs EDT time at departure, especially for large windows or expensive artwork. This check used a static Home screen; it does not establish active-playback status latency, audible timing, continuous-animation pacing, every frame of a workspace animation or multiple-window behavior. Use the playback probe and native checklist above before release.

## Active playback check on 2026-11-03

The unmodified `b14ce9413` baseline already includes the Hyprland observer and `ccd68cc2c`. It measured 23.8–76.2 ms for eight visible play/pause status changes, then crashed on the first workspace departure. The native stack ended in `DirectByteBuffer.get`, `DirectDataBuffer.getElem` and `HyprlandRetainedFrame.paintComponent`. The screenshot had already closed its pixel buffer. No valid hidden-workspace latency was obtained from that baseline.

After copying the pixels, the same isolated profile played `IgxYypxZDTQ` at 3% app volume. The environment was Hyprland 0.56.2, Temurin 25.0.5, Skiko 0.156.0, OpenGL/XWayland and NVIDIA RTX 3060 with driver 615.78.08. The app ran from this worktree's compiled classes and resolved runtime dependencies with the Gradle runner's JVM options.

| Phase | Samples | D-Bus return | Observed status change |
| --- | --- | --- | --- |
| Visible | 8 | 3.4–5.5 ms | 24.0–76.4 ms |
| Hidden, including departure | 12 | 3.5–4.9 ms | 15.3–111.4 ms |
| Returned | 6 | 3.8–4.5 ms | 25.4–76.6 ms |

The first hidden sample took 111.4 ms; subsequent hidden samples took 15.3–71.0 ms. Metadata and position queries took 2.8–5.1 ms across the phases. A hidden seek completed in 10.3 ms, and position advanced in roughly 250 ms steps while hidden. A hidden thread dump found the EDT waiting for events. Five rapid workspace round trips completed, then the window returned to its original workspace and the app stopped. Only the test window moved. The backend regression test covers owned pixel storage, source mutation and closure, padded source rows and alpha conversion.

`ccd68cc2c` and [Nucleus PR #905](https://github.com/NucleusFramework/Nucleus/pull/905) address track identity, not rendering or command scheduling. This change retains the serialized Main playback path and its remote-control checks. These measurements include polling overhead and do not measure audible latency. Packaged builds, other GPUs, the mini-player and every animation frame still need native checks.
