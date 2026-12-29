# Performance
No measurements exist yet. Do not quote frame rates or minimum devices until Phase 7.

## Threads
| Thread | Owner of |
|---|---|
| Android main | UI, lifecycle, JNI calls, input events |
| Play! emulation | EE/IOP/VU, SPU mixing, disc reads; commands arrive through the core's mailbox |
| Play! GS | OpenGL ES / Vulkan context and presentation |
| OpenSL ES callback | audio buffer queue |

Input crosses threads as lock-free atomics. Pause, save state and load state block the main thread until the
emulation thread answers; if that proves slow on devices, move them off the main thread (ANR risk).

## What to record per device
FPS during a match, app CPU, memory, thermal status after 30 minutes, audio stutter, input feel.
