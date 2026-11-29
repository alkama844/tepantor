# Build & Run Guide — TEPANTORER MATH

## Requirements
- **Android Studio**: Ladybug / Meerkat or newer with JDK 11+
- **Android SDK**: Compile & Target SDK 36 (`minSdk = 21`, Android 5.0.1+)
- **Device / Emulator**: OpenGL ES 2.0 capable Android device or emulator in landscape orientation

## Building from Command Line
> Note: In the AI Studio cloud environment, use `gradle` directly. Locally in Android Studio, you can run tasks via the Gradle panel or your installed Gradle binary.

- **Debug APK**:
  `gradle :app:assembleDebug`
  Output: `app/build/outputs/apk/debug/app-debug.apk`
- **Unit & Robolectric Tests**:
  `gradle :app:testDebugUnitTest`
- **Release APK** (requires signing environment variables `KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`, or local upload keystore configured in `app/build.gradle.kts`):
  `gradle :app:assembleRelease`
- **Android App Bundle (AAB)**:
  `gradle :app:bundleRelease`

## Known Environment Notes
- The cloud build container does not expose a live ADB/Android Emulator directly to the coding agent; visual runtime verification is performed by launching the compiled APK on the AI Studio Streaming Emulator or a physical Android device.
- Release APK/AAB signing requires a release keystore (`KEYSTORE_PATH` / `my-upload-key.jks`). Debug builds sign automatically using `debug.keystore`.
