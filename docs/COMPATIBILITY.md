# Compatibility

## Core choice
| | Play! | PCSX2 forks for ARM64 (e.g. ARMSX2) |
|---|---|---|
| License | BSD 2-Clause | GPL-3.0: the whole app must be released under GPL-3.0 |
| BIOS | None needed (built-in HLE) | User must dump their console BIOS |
| Android | Official Android build, content-URI streaming | Android app |
| Renderers | OpenGL ES, Vulkan | Custom Adreno/Mali backends |
| Game compatibility | Generally lower than PCSX2 | Generally higher (PCSX2 lineage) |
| Embedding | Small core API (`CPS2VM`) | Not evaluated at source level |

**Decision:** Play!, for licence, no BIOS and a clean embedding API.
**Main risk:** it may not run this game well or at all. No Play! report for Winning Eleven 10 was found.
**Fallback:** if Phase 7 fails on Play!, implement `EmulationCore` over a PCSX2-based core, accept GPL-3.0
and add BIOS import. The Kotlin app and the JNI contract stay; the C++ wrapper is rewritten.

The ARMSX2 column comes from its project page only. AetherSX2/NetherSX2 were not considered as a base.

Play!'s dependencies (zlib, zstd, xxHash, libchdr, LZMA, CodeGen, Nuanceur, Framework and others) keep their
own licences in `engine/ps2_core/play/deps`. Audit them before publishing a release; the app currently shows
only the Play! licence.

## Disc checks
ISO9660 with 2048-byte sectors: volume descriptor, recorded size, `SYSTEM.CNF`, `BOOT2`, MIPS ELF header.
UDF-only images, raw BIN and compressed formats are rejected. A passing check does not mean the game will run.

## Test log
| Date | Device | ISO serial | Result |
|---|---|---|---|
| — | — | — | No device testing yet |
