# Desktop resource profile

Measured on 2026-09-10. Linux/Hyprland, Ryzen 9 5950X (32 logical CPUs), RTX 3060 12 GiB, NVIDIA 610.57.04, Java 21. Window: 1912 × 1032 physical pixels.

## 2026-09-17 track-transition follow-up

A four-track normal-playback pass reproduced the reported process growth with the packaged Linux allocator settings: the app reached 1,035 MiB RSS and retained 781 MiB after pausing. Live Java heap remained below 80 MiB. A direct allocator pressure release returned 129 MiB immediately, identifying freed native pages retained by the OS allocator rather than a growing Kotlin object graph.

Metrolist now requests the platform allocator to release unused pages five seconds after track changes, once decoder teardown has settled. This uses `malloc_trim` on Linux, `_heapmin` on Windows, and `malloc_zone_pressure_relief` on macOS; it does not use JavaCPP's unsafe `Pointer.trimMemory()` deallocation path. The desktop heap/direct-memory limits are now 384/128 MiB, and the decoded-artwork memory cache is 64 MiB.

Repeating the same transition pass without profiler intervention peaked at 908 MiB and retained 651 MiB after pausing. Including the 66 MiB token sidecar and 7 MiB settings helper kept the observed product tree below 1 GiB. This comparison was measured on Linux; the common runtime bounds and native pressure-release implementation cover Windows and macOS, but those allocators still require platform-specific field measurements.

### Native-memory attribution

A second run combined HotSpot Native Memory Tracking, `/proc/<pid>/smaps`, Heaptrack, Skia counters and NVIDIA process counters over the same four-track sequence. Process PSS grew by 117 MiB from settled idle to paused-after-playback, while all HotSpot-tracked categories grew by only 8.8 MiB. Approximately 108 MiB of the transition growth was therefore outside the JVM's heap, metadata, JIT, thread and GC allocators.

At the final 629 MiB PSS sample, HotSpot reported 329 MiB committed: 73 MiB Java heap, 87 MiB metaspace, 43 MiB JIT code, 39 MiB GC bookkeeping, 37 MiB symbols, 13 MiB class space and 9 MiB thread stacks, plus smaller categories. File-backed mappings contributed 115 MiB PSS. Their largest native owners were the NVIDIA driver at roughly 59 MiB, FFmpeg/JNI at 13 MiB, Skiko at 12 MiB, and WebKit/JavaScriptCore at 7 MiB. These figures overlap slightly with HotSpot's mapped categories and must not be summed as an exact partition.

The remaining approximately 180–200 MiB was external anonymous/native memory. Heaptrack found only 81 MiB of live `malloc` allocations at peak, including 62 MiB from HotSpot, about 7 MiB from the NVIDIA OpenGL stack, 7 MiB from JVM ZIP handling, 1.5 MiB from SQLite and 1.3 MiB from fontconfig. It found no large retained FFmpeg allocation. Live Skia caches were only 5.5 MiB of resources and 0.2 MiB of fonts; GPU framebuffer use was 48–56 MiB. The gap is predominantly anonymous mappings, graphics buffers, allocator fragmentation and freed pages that remain resident, which is why allocator pressure release lowers RSS while ordinary heap collection does not.

A class-source inventory found that the desktop runtime loaded 1,010 classes from `kotlin-reflect`, pulled in transitively by Ktor's embedded server. Matched fresh launches measured 495.7 MiB PSS with that JAR and 479.1 MiB without it, including a 5 MiB metaspace reduction. Desktop Ktor dependencies now exclude `kotlin-reflect`; Device Connect and Listen Together server integration tests pass without it.

Allocator pressure release is also scheduled after playback pauses, video decoder teardown, and delayed Skia cache purges. Software video decoding is capped at four FFmpeg threads instead of allowing FFmpeg to allocate one frame pipeline per host CPU. The thread cap limits high-core-count video peaks; it does not affect hardware-accelerated decoding.

The earlier measurements below are retained for comparison.

## Before / after (first pass)

Each cell is **original → patched**. RAM is process-tree RSS, not Java heap size. CPU uses **100% = one logical CPU**, not the whole computer. VRAM is NVIDIA's per-process framebuffer-memory counter. Values are 30-second means after settling; compilation/build processes are excluded.

| State | RAM (MiB) | CPU (%) | VRAM (MiB) |
| --- | ---: | ---: | ---: |
| Home, paused, before video | 638 → 541 | 12.54 → 0.59 | 47 → 43 |
| Home, audio only | 642 → 556 | 19.32 → 17.89 | 79 → 71 |
| Expanded 1080p video, 25 fps | 871 → 795 | 27.46 → 25.60 | 380 → 351 |
| Home, paused after closing video | 688 → 657 | 11.33 → 0.69 | 139 → 118 |

Paused app GPU activity went from a sampled 0.6–1.3% to below the NVIDIA counter's detection threshold. A separate render-delegate count confirmed **633 redraws in roughly 10 seconds before, zero in 10 seconds after** once paused title scrolling had finished.

Additional patched checks, after the video experiment:

- Audio with the lyrics drawer: 723 MiB RSS, 27.1% of one CPU, 116 MiB VRAM.
- Paused with the lyrics drawer: 728 MiB RSS, 0.39% of one CPU, no measured GPU activity. Pausing stops animation; it does not unload the lyrics screen.
- Audio-only and closed-video states reported no video-decoder activity. The tested configuration used solid player backgrounds with animated covers and automatic music videos disabled.

## Confirmed costs and changes

### Endless paused title scrolling

The desktop player used `basicMarquee(iterations = Int.MAX_VALUE)` even when paused. This kept rendering the window although the track and playback position were static. Profiling identified the Skia rendering path; the before/after redraw counter confirmed the cause.

The main player, expanded player, mini-player and video controls now scroll overflowing text once when paused, then stop. Playback retains continuous scrolling. This preserves a chance to read the complete title without perpetual idle redraws.

### JVM worker sizing and native allocation peaks

The default JVM sized its worker pools for all 32 logical CPUs, despite the application's 512 MiB maximum Java heap. It selected 15 JIT compiler workers. Native Memory Tracking showed about 99 MiB of peak compiler-arena allocation and 83 MiB committed to GC bookkeeping in the original idle run.

Development and packaged launch configurations now use:

```text
-XX:+UseG1GC
-XX:ParallelGCThreads=2
-XX:ConcGCThreads=1
-XX:CICompilerCount=2
```

The corresponding compiler-arena peak fell to about 50 MiB and GC bookkeeping to about 40 MiB. Limiting GC workers alone produced only a small RSS improvement; limiting parallel JIT compilation produced the larger measured cold-idle reduction. The first pass left the Java heap and direct-memory limits unchanged.

### Retained GPU textures

Skiko's 256 MiB GPU resource cache could retain textures after video stopped. Exploratory runs reached approximately 533 MiB VRAM during video and 325 MiB afterward, although the decoder had stopped. Retention varied with allocation/collection history; these exploratory highs are **not** the controlled comparison above.

All launch configurations now set:

```text
-Dskiko.gpu.resourceCacheLimit=64m
```

This bounds the reusable GPU cache, not total VRAM. Window surfaces, active video textures and decoder buffers still consume memory. The controlled run showed a smaller reduction than the theoretical 192 MiB cache-limit difference. Video continued advancing at its 25 fps source rate; both baseline and patched runs had at most one dropped frame around seeking.

## Method and limits

- Built the desktop app, then launched its runtime classpath directly to exclude Gradle/Kotlin daemons from app measurements. Saved the original desktop JAR privately before rebuilding for the comparison.
- Used `/proc/<pid>/stat` and `smaps_rollup` at one-second intervals for the app and its descendants. Collected `nvidia-smi pmon -s um` in parallel. PSS was also collected: original/patched cold-idle means were 578/481 MiB.
- Used `jcmd VM.native_memory summary`, heap information, JFR and native `perf` sampling for attribution. Native Memory Tracking was enabled on both comparison processes. No JFR recording or profiler-requested full GC ran during the final comparison windows.
- Compared the same restored track, homepage, window size and video source. Video resolution was 1920 × 1080, viewport-scaled to 1834 × 1032. Seek and startup transients were allowed to settle before video samples; post-video paused samples waited 40 seconds.
- These are matched single-run measurements, not statistical confidence intervals. Network timing, thumbnail/cache contents, native allocator history and JIT warm-up introduce variation. Small active-playback CPU differences should not be treated as established performance wins.
- The large reduction is **idle rendering**. RAM remains substantial: roughly 540 MiB before video and 650–730 MiB after video/lyrics use in this session. A diagnostic full collection in the original process left only about 40 MiB of live Java objects. RSS also includes JVM metadata/code, native graphics/media libraries, pixel buffers and allocator-retained pages; reducing `-Xmx` would not address most of that footprint.
- This session does not establish long-duration leak behavior, 4K/multiple-window behavior, or Windows/macOS performance. Animated backgrounds/covers and other lyrics languages were not exhaustively profiled. No playback quality or image-cache functionality was removed.

Raw local profiles and the temporary sampling script remain in the owner-only `/tmp/metrolist-profile/` directory. They are not repository artifacts and must not be uploaded unreviewed: recordings, application logs and screenshots can contain private data. This report includes no account credentials, signed URLs or track metadata.

## Verification

```sh
./gradlew :desktopApp:cleanJvmTest :shared:cleanDesktopTest :desktopApp:build :shared:desktopTest
```

Passed: 69 desktop tests, 1,280 shared tests; one shared test skipped. No failures or errors. Changed Kotlin/build files were formatted with `ktlint --format` using the project's Compose naming/KDoc rules. UI behavior was checked on the running desktop; no coded UI tests were added. No backend behavior or corresponding backend test expectations changed.

## Follow-up: retained idle memory

The first pass still used about half a GiB when idle. Further profiling attributed most of that to the JVM and native allocations rather than live application objects. A settled process had about 53 MiB of used Java heap but 114 MiB committed to it, about 83 MiB of live class metadata, compiled code, graphics-driver mappings, and native malloc arenas. A profiling-only `malloc_trim` experiment returned approximately 54 MiB of unused native pages. No periodic trimming was added to the app.

### 2026-09-10 second-pass measurements

Same machine, track, window size and sampling approach. Cells are **first-pass patch → second-pass patch**, not original → latest. These remain single-run comparisons, with normal native allocator, driver and warm-up variability.

| State | RAM/RSS (MiB) | CPU, one core (%) | VRAM (MiB) |
| --- | ---: | ---: | ---: |
| Home, paused, before video | 541 → 449 | 0.59 → 0.64 | 43 → 43 |
| Home, audio only | 556 → 461 | 17.89 → 20.88 | 71 → 51 |
| Expanded video, 25 fps | 795 → 696 | 25.60 → 33.01 | 351 → 333 |
| Home, paused after closing video | 657 → 504 | 0.69 → 0.43 | 118 → 103 |
| Audio with lyrics | 723 → 563 | 27.11 → 32.93 | 116 → 105 |
| Paused with lyrics | 728 → 565 | 0.39 → 0.49 | 116 → 105 |

Cold-idle PSS was about **389 MiB**. A final normal Gradle launch, without profiling agents or Native Memory Tracking, confirmed approximately **445 MiB RSS / 383 MiB PSS**, with the intended JVM and allocator settings active. Paused GPU activity remained below detection. The current video sample advanced at 25 fps with zero reported dropped frames; one frame was recorded as dropped around closing/seeking outside that sample.

**Trade-off:** active-playback CPU was higher in these samples, by approximately 3–7 percentage points of one logical CPU. This is a memory reduction, not a claim of improved active-playback CPU efficiency. Idle CPU remained low. There were no post-warm-up full collections in the retained configuration; logged stop-the-world pauses had a median of about 1.44 ms and maximum of 10.31 ms during the audio/video/lyrics checks.

### Changes retained in that pass

At that point, the JVM still used G1 and the full optimizing compiler. The 512 MiB maximum heap, direct-memory limit and image quality were unchanged. The minimum heap was smaller, and GC retained less spare heap:

```text
-Xms32m
-Xmx512m
-XX:MinHeapFreeRatio=10
-XX:MaxHeapFreeRatio=20
-XX:+ExplicitGCInvokesConcurrent
```

Skiko's `FrameWatcher` requests `System.gc()` at 30-second checks when more than 1,000 frames have accumulated. Allowing G1 to satisfy those requests concurrently avoids the approximately 26–40 ms full-GC pauses observed with the smaller-heap configuration. An even smaller measured idle footprint, around 433 MiB, was rejected in favor of the concurrent variant's lower pause times and active CPU cost.

Linux launchers also set an overridable allocator default:

```sh
export MALLOC_MMAP_THRESHOLD_="${MALLOC_MMAP_THRESHOLD_:-131072}"
```

This keeps glibc's mmap threshold from growing dynamically, allowing more large allocations to be returned through their own mappings instead of being retained in malloc arenas. It is applied before JVM startup in development, Linux wrappers and AppImage launchers. It does not apply to macOS/Windows allocators.

Other experiments were not retained: Serial GC alone gave no meaningful idle reduction; disabling the optimizing compiler was unnecessary; compiling Kotlin lambdas as ordinary classes did not improve RSS. The native media backend was already substantially lazy, and FFmpeg's resident library mappings were too small to justify a playback lifecycle rewrite solely for idle RAM.

### Follow-up validation and limits

The backend suites passed under the new 32/512 MiB heap and GC policy, using a temporary Gradle test-task override: **1,349 passed, one skipped, no failures or errors**. `:desktopApp:build` and `:shared:verifyDesktopJarIntegrity` passed, verifying that the experimental compiler outputs were replaced by the normal compiler configuration. The changed build file was formatted, and the Linux allocator default/override behavior was checked. No coded UI tests or production profiling agents were added.

This does not make Compose/JVM a small native-player runtime. Hundreds of MiB remain in class metadata, machine code, native libraries, graphics resources and necessary live objects. Large libraries, other lyrics languages, long-duration sessions and other operating systems still need separate profiling. No app version, authentication policy, playback quality or translation coverage changed.
