# Build
| | |
|---|---|
| minSdk / targetSdk / compileSdk | 26 / 35 / 35 |
| NDK | 29.0.14206865 |
| CMake | 3.31.1 |
| ABI | arm64-v8a only |
| JDK | 17+ |
| Gradle / AGP / Kotlin | 8.14.3 / 8.13.2 / 2.0.21 |
| Core commit | fcca0c4ad8dc6cbc4f182194a067247a9c564f7c |

```sh
sh scripts/fetch_core.sh          # once
./gradlew assembleDebug           # app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease         # or bundleRelease
```
Release signing: define `WE49_STORE_FILE`, `WE49_STORE_PASSWORD`, `WE49_KEY_ALIAS`, `WE49_KEY_PASSWORD`
in `~/.gradle/gradle.properties`. Never commit a keystore. Without them the release output is unsigned.

Host tests: see the `host-tests` job in `.github/workflows/android.yml`.
