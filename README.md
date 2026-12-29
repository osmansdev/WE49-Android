# WE49 Android

A small, dedicated PlayStation 2 runtime for **Winning Eleven 49 Addon** (a mod of World Soccer Winning Eleven 10),
built on the [Play!](https://github.com/jpd002/Play-) emulator core (BSD 2-Clause).

**Status: development build. Nobody has run Winning Eleven on it yet.** The Android APK has not been built
or run either; only the parts listed under "Verified" have.

No game, BIOS or proprietary asset is included. Import your own legally obtained ISO.

## Get an APK
Push this folder to a GitHub repository. The `build` workflow runs the tests and uploads `we49-debug-apk`
(Actions tab > the run > Artifacts). To build locally see [docs/BUILD.md](docs/BUILD.md).

## Verified (Linux x86-64 host)
- ISO inspection: valid disc, six kinds of bad input, a disc whose boot ELF sits beyond 4 GiB.
- `EmulationCore` on the real Play! core: boots a hand-written test ELF from a disc image; pause, resume,
  save state, load state, reset, second session.
- Touch logic: 9 tests (pointer tracking, sliding, d-pad, deadzone, left-handed layout, overlap).
- Type-check of the Kotlin files that do not use Compose (AndroidX activity classes stubbed).
- Syntax check of the JNI bridge against stubbed Android headers; JNI names match Kotlin.

## Not verified
Gradle/NDK build, Compose screens, rendering, audio, content-URI disc loading, gamepads, lifecycle,
thermals, performance, and the game itself.

## Known gaps against the specification
| Item | State |
|---|---|
| 0.5x / 0.75x / 1.5x resolution | Not offered: the core's OpenGL renderer takes whole factors only |
| Vulkan as primary renderer | Selectable, experimental. Automatic = OpenGL ES, which is the only one with upscaling |
| Low-latency audio (AAudio) | Uses the core's OpenSL ES backend; latency not measured |
| VSync, frame pacing modes, frame skip, accuracy levels, drift control | Not implemented |
| Shader cache with size limit / LRU / invalidation | Not implemented (core behaviour unchanged) |
| Battery / Balanced / Maximum profiles | Only change resolution and filtering |
| GPU usage / GPU name | Not shown |
| Per-profile controller configurations | One layout, adjustable and saved |
| Strip unused emulator modules | Not done |
| Native crash backtraces | Only Android's own exit records (API 30+) |

## Layout
`app/src/main/java` UI, import, input · `app/src/main/cpp` JNI, `EmulationCore`, ISO inspector ·
`engine/ps2_core/play` fetched core (renderers, audio backend) · `engine/game_profiles` · `tests` · `docs`
