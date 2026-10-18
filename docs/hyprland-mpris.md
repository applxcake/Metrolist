# Hyprland: hidden-workspace MPRIS latency

Tracked in issue #345. On Hyprland, MPRIS commands to a window on another
workspace took over a second, because Skia presentation blocked the EDT.

## Status

The measurements below describe the original failure. The current candidate uses
Hyprland's local IPC to identify off-workspace windows and stops their Skia layers
from showing. Skiko then skips presentation for those layers; playback ownership,
native vsync and the visible-window frame limiter remain unchanged.

`HyprlandRenderVisibility.kt` observes both the main window and miniplayer. It
matches a unique client by process ID and window title, includes every monitor's
active and special workspaces, and keeps pinned windows rendering. Missing,
ambiguous or unavailable compositor data restores rendering. IPC runs off the EDT
with bounded response size and time; layer visibility and disposal stay on the EDT.
It subscribes to Hyprland's event socket before the initial query, coalesces relevant
events over 100 ms, and stays idle between events. A dropped or unavailable event
socket restores rendering and reconnects with backoff (250 ms to 8 seconds).

This is a Hyprland-specific candidate, **not a measured latency fix yet**. A buffer
swap already in progress cannot be interrupted, and event coalescing adds 100 ms
before a probe. The native acceptance checks below remain required.

## Evidence

An isolated guest-profile probe used Hyprland 0.56.2, Java 25 and
packaged Skiko **0.144.6**. Three play/pause pairs per phase measured:

| Measurement | Visible | Off-workspace |
| --- | --- | --- |
| MPRIS playback-status update | 30.6–57.5 ms | 1207.9–1880.1 ms |

Command return time across both phases was 3.8–12.3 ms. Returning from D-Bus only
acknowledges dispatch, not execution or an audio transition. The accompanying
thread dump places `AWT-EventQueue-0` inside native
`LinuxOpenGLRedrawerKt.swapBuffers`, called by the frame dispatcher at line 155.
It was also verified that `Dispatchers.Main` is the Swing dispatcher.
These are supplied native observations, not results of the headless checks below.

## Original execution path

- `desktopApp/.../utils/MprisManager.kt`: transport methods call `dispatch`, which
  launches on `Dispatchers.Main`. Property observation already runs on IO, but
  reads `PlayerState.currentTrack`/`isPlaying` through `snapshotFlow`.
- `desktopApp/.../state/playback/PlayerState.kt`: the scope and audio-state
  collectors run on Main. Play/pause also coordinate Device Connect interception,
  Listen Together guest permissions, pending-track retry, cast, video and
  persistence. Stop/seek/next additionally mutate transition and queue state.
- UI controls, shortcuts, tray controls, media adapters and synchronization paths
  share this coordinator. `MusicQueue` has multi-step mutable updates; a thread-safe
  individual flow does not make the coordinator or queue transaction thread-safe.
- Skiko 0.144.6 `LinuxOpenGLRedrawer.kt`: `FrameDispatcher(MainUIDispatcher)` waits
  for the frame limiter, draws, then selects a window and calls
  `setSwapInterval(1)`/`swapBuffers()` on that same dispatcher. Its `isShowing`
  filter uses AWT component visibility, not compositor workspace occlusion.

Thus both command execution and subsequent state publication can wait behind
presentation. Changing only MPRIS's property cache cannot unblock commands.

## Rejected shortcuts

- `skiko.vsync.enabled=false` gates off **both** native vsync and
  `limitFramesIfNeeded()`. `skiko.vsync.framelimit.fallback.enabled=true` does not
  restore that limiter in the Linux OpenGL renderer. No independent swap/limit
  control is exposed there.
- `skiko.rendering.linux.waitForFrameVsyncOnRedrawImmediately` affects only
  `renderImmediately()`, not the observed asynchronous frame-dispatcher call.
- `skiko.buffering` is not consumed by `LinuxOpenGLRedrawer`.
- `compose.swing.render.on.graphics` is not an escape hatch for this window:
  Compose 1.11.1 `ComposeWindowPanel` explicitly chooses `RenderSettings.SkiaSurface`.
  Its separate Swing offscreen OpenGL path would require a window integration
  change, not a supported flag on the existing `Window`.
- IO/Default dispatch, or an MPRIS-only single-thread executor, would race the
  existing Main-owned coordinator. Calling `MusicPlayer` directly would bypass
  sync/guest checks, cast/video routing, retry and persistence semantics.
- Hiding content whenever focus is lost confuses an unfocused visible window with
  an off-workspace window. Driver hacks, forced software rendering and reflective
  renderer changes are not acceptable fixes.

## Correction boundary from the original investigation

Prefer a renderer-level correction that prevents compositor-throttled presentation
from blocking the EDT while retaining bounded frame pacing, correct GL context
ownership and window disposal. Separating native presentation from the frame
limiter needs a supported library change and native validation; disabling native
vsync alone must not become an uncapped application default.

An application alternative is a deliberately scoped playback-ownership migration:
all command entry points, queue/transition mutations, sync/guest checks, cast/video
coordination, coherent published state and release must share the new serialized
owner. The current coordinator has no such isolated transport boundary. Moving
just its scope or the MPRIS dispatcher is not that migration. Neither approach is
a safe minimal patch in this investigation.

## Original backend verification

The isolated `:desktopApp:jvmTest` run compiled shared/desktop production and test
sources and passed 12 existing checks: four service-free `MprisManagerTest` methods
and eight `DeviceConnectPlaybackPolicyTest` cases. The MPRIS session-bus test was
excluded because it starts a service. No Kotlin or runtime behavior changed, so no
new tests or ktlint formatting were needed. These checks do not verify native
presentation latency.

## Native acceptance check

Repackage any future candidate and repeat the same
visible/off-workspace probe on the same host and isolated guest profile:

1. Record the actual packaged Skiko/JDK versions and renderer configuration.
2. Compare command-return time, playback-status signal/query latency **and actual
   audio pause/resume timing**, not just the D-Bus return value.
3. Repeat rapid play/pause, next/previous, seek and stop; verify queue/track metadata
   and pending-load behavior. Verify sync/guest permissions separately if those
   paths change.
4. Measure CPU/frame pacing during continuous animation in both phases, then
   restore, minimize, resize and close the window. Reject unbounded rendering,
   tearing/presentation regressions or lifecycle hangs.
5. Capture an EDT dump while hidden if latency persists. Headless backend tests
   cannot establish that native buffer swapping is fixed.
