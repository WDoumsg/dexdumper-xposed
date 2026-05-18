# DexDumper - Memory-based DEX Extraction Library

---

## 📖 Overview

DexDumper is an advanced Android library that performs runtime memory analysis to detect and extract DEX files from within applications. Unlike traditional methods that require root privileges or external tools, DexDumper operates entirely within the application's own process space.

This repository is based on the original DexDumper project by [muhammadrizwan87](https://github.com/muhammadrizwan87/dexdumper). This version keeps the original native dumping logic and adds a Gradle-based Android project plus an Xposed / LSPosed module, so the dumper can be injected into selected apps directly without manually patching the target APK.

## ✨ Main Features

- **🕵️‍♂️ Non-Root Operation** - Works on standard Android devices without root access
- **🔒 Self-Contained** - Pure C implementation with no external dependencies
- **🎯 Smart Memory Scanning** - Intelligent region filtering and DEX signature detection
- **🛡️ Safe Memory Access** - Signal-handled memory reading prevents crashes
- **📊 Duplicate Prevention** - SHA1 checksum and inode-based duplicate detection
- **🧹 Exclusion Control** - SHA1-based exclusion list to skip unwanted DEX files
- **⚙️ Runtime Configuration** - Dynamic configuration without recompiling via external config files
- **🧩 Xposed / LSPosed Injection** - Build an installable module APK and select target apps from LSPosed scope instead of modifying APK files manually

## 💡 Why Choose DexDumper?

### 🚀 Special Advantages

**🔄 Complete Isolation Operation**
DexDumper is specifically designed for non-root devices.
If this library is implemented in a sandbox or virtual machine, it can dump the dex files of official apps without breaking their integrity. The process is simple:

- Implement the library in a sandbox or virtual machine.
- Clone and run the official/test apps inside the sandbox or virtual machine.
- The dex files of the official/test apps will be dumped and saved.

**🔧 Dynamic Runtime Configuration**
DexDumper features an advanced runtime configuration system that allows you to customize behavior without recompiling:

- Automatically detects and pairs configuration files with library names.
- If no config exists, DexDumper creates a detailed, commented configuration file.

*How it works:* The library automatically extracts its own filename (e.g., `libdexdumper.so` → `dexdumper.conf`) and searches for matching configuration files. This ensures that even when you rename the library for stealth, the configuration system remains functional.

## 🛠️ Build & Installation

### Prerequisites

- JDK 17
- Android SDK with Android Gradle Plugin support
- Android NDK and CMake installed through Android Studio SDK Manager

The project uses the checked-in Gradle wrapper. You do not need to run `ndk-build` manually; Android Gradle Plugin invokes CMake for `native-dumper`.

### Build Instructions

#### Project Modules

The repository now has two Gradle build modules:

- `native-dumper` - wraps the existing C/NDK dumper and builds `libdexdumper.so` as a standalone Android library.
- `xposed-module` - Kotlin Android APK module for Xposed/LSPosed injection. It depends on `native-dumper` and packages the generated `libdexdumper.so` into the APK.

#### Clone

```bash
git clone git@github.com:WDoumsg/dexdumper.git
cd dexdumper
```

If Gradle cannot find the Android SDK, create `local.properties`:

```properties
sdk.dir=/path/to/Android/sdk
```

#### Build Native Library AAR

Use this when you only need the native library module output:

```bash
./gradlew :native-dumper:assembleDebug
```

Output:

```text
native-dumper/build/outputs/aar/native-dumper-debug.aar
```

#### Build Xposed / LSPosed Module APK

Use this for direct injection through LSPosed/Xposed. This task also builds `native-dumper` and packages `libdexdumper.so` for all configured ABIs into the APK.

```bash
./gradlew :xposed-module:assembleDebug
```

Output:

```text
xposed-module/build/outputs/apk/debug/xposed-module-debug.apk
```

The APK contains the Xposed entrypoint and the native `libdexdumper.so` for all configured ABIs.

The Xposed API is declared as `compileOnly("de.robv.android.xposed:api:82")` in `xposed-module/build.gradle.kts` and resolved from `https://artifactory.appodeal.com/appodeal-public/`. It is not packaged into the APK because the framework provides it at runtime.

### Installation & Usage

For most LSPosed/Xposed use cases, build and install `xposed-module-debug.apk` directly. The manual integration options below are only needed when you want to embed or patch `libdexdumper.so` yourself.

#### Option A: Integration in Android App

Build `native-dumper-debug.aar` first, then add it to your Android project or extract the JNI libraries from the AAR if your project still uses a `jniLibs` folder.

**1. Add to your project:**
```java
public class MyApp extends Application {
    static {
        System.loadLibrary("dexdumper");
    }

    @Override
    public void onCreate() {
        super.onCreate();
        // Dumping starts automatically when library loads
    }
}
```

**2. Update build.gradle / build.gradle.kts:**
```gradle
android {
    sourceSets {
        main {
            jniLibs.srcDirs = ['libs']
        }
    }
}
```

#### Option B: Patch on Android App

**1. Smali code to load library:**
```smali
.method static constructor <clinit>()V
    .registers 1
    
    const-string v0, "dexdumper"
    
    invoke-static {v0}, Ljava/lang/System;->loadLibrary(Ljava/lang/String;)V

    return-void
.end method
```

**2. Add library in android app:**

- lib/armeabi-v7a/libdexdumper.so
- lib/arm64-v8a/libdexdumper.so
- lib/x86/libdexdumper.so
- lib/x86_64/libdexdumper.so

#### Option C: Xposed / LSPosed Module

This is the recommended workflow for direct injection. It avoids modifying the target APK and relies on an Xposed-compatible environment such as LSPosed, Magisk/Zygisk-based setups, or a compatible virtual Xposed environment.

**1. Build and install the module APK:**

```bash
./gradlew :xposed-module:assembleDebug
adb install -r xposed-module/build/outputs/apk/debug/xposed-module-debug.apk
```

**2. Enable the module in LSPosed/Xposed.**

For LSPosed, set the module scope to the app you are authorized to test. No hard-coded package list is required in this project. The module filters out system apps and secondary processes by default.

**3. Run the target app.**

The Xposed entry hooks `Application.attach(Context)`, extracts the matching ABI `libdexdumper.so` from the module APK into the target app code cache, and calls `System.load(...)` with the extracted absolute path. The native constructor then starts the normal DexDumper scan thread.

## 📁 Output Locations

DexDumper will automatically try these directories in order. You can change the order if you want, or add a custom directory.

1. `/data/data/[PACKAGE]/files/dex_dump/` (Primary)
2. `/data/user/0/[PACKAGE]/files/dex_dump/` (Multi-user)
3. `/storage/emulated/0/Android/data/[PACKAGE]/files/dex_dump/` (External)
4. `/sdcard/Android/data/[PACKAGE]/files/dex_dump/` (Legacy external)

## 🔧 Configuration

### Build-time Configuration (config.h)

```c
// Enable/disable region filtering
// Effect of disabling: Scans ALL memory regions including system areas
#define ENABLE_REGION_FILTERING 1 // Enabled

// Enable/disable second scan after initial dump
#define ENABLE_SECOND_SCAN 0 // Disabled by default

// Timing configuration (in seconds)
#define THREAD_INITIAL_DELAY 8   // Delay before first scan
#define SECOND_SCAN_DELAY 7      // Delay before second scan (if enabled)

// Output directory templates (order of preference)
#define OUTPUT_DIRECTORY_TEMPLATES { \
    "/data/data/%s/files/dex_dump", \
    "/data/user/0/%s/files/dex_dump", \
    "/storage/emulated/0/Android/data/%s/files/dex_dump", \
    "/sdcard/Android/data/%s/files/dex_dump" \
}

// SHA1 exclusion list
// Any DEX with matching SHA1 will be skipped
#define EXCLUDED_SHA1_LIST { \
    "da39a3ee5e6b4b0d3255bfef95601890afd80709", /* Empty file SHA1 */ \
    /* Add your excluded SHA1 hashes here */ \
}

// DEX file size limits
#define DEX_MIN_FILE_SIZE 1024
#define DEX_MAX_FILE_SIZE (50 * 1024 * 1024)

// Memory scanning limits  
#define DEFAULT_SCAN_LIMIT (2 * 1024 * 1024)
#define MAX_REGION_SIZE (200 * 1024 * 1024)
```

### Runtime Configuration ([LIBRARY_NAME].conf)

DexDumper automatically creates and reads configuration files at runtime. No recompilation needed!

**Configuration File Locations:**
- `/data/data/[PACKAGE]/files/[LIBRARY_NAME].conf`
- `/data/user/0/[PACKAGE]/files/[LIBRARY_NAME].conf` 
- `/storage/emulated/0/Android/data/[PACKAGE]/files/[LIBRARY_NAME].conf`

**First Run Behavior:**
- Automatically generates a detailed configuration file with explanations
- Uses compile-time defaults until you customize the file  
- File includes comprehensive comments for every setting

**To customize:** Edit the generated `.conf` file, save, and restart the app. The library will use your new settings immediately.

## 📊 Performance Considerations

- **Memory Usage**: Minimal impact (typically < 10MB)
- **CPU Usage**: Single background thread with yield operations
- **Storage**: Automatic cleanup of output directory
- **Battery**: Short-lived operation with sleep intervals

## 🛡️ Security & Privacy

### What DexDumper DOES NOT Do:
- ❌ No network communication
- ❌ No data exfiltration
- ❌ No root escalation attempts
- ❌ No app modification
- ❌ No permanent system changes

### Safety Features:
- ✅ Signal-protected memory access
- ✅ Bounds checking on all operations
- ✅ Safe directory traversal
- ✅ Resource cleanup on completion
- ✅ No persistent background services

## 🤝 Contributing

We welcome contributions! Please see our contributing guidelines:

1. Fork the repository
2. Create a feature branch
3. Follow the code style and add comments
4. Test thoroughly on multiple architectures
5. Submit a pull request

## 🔮 TODO / Roadmap

### 🎯 Short Term Goals
- [ ] **Lite Version** - Optimized for low memory and battery usage
- [ ] **Enhanced Stealth** - Improved anti-analysis techniques
- [ ] **Performance Metrics** - Scanning performance optimization

### 🚀 Long Term Vision
- [ ] **Root Version** - Full system memory scanning capabilities
- [ ] **Encrypted DEX Support** - Brute force to runtime decrypt and dump
- [ ] **GUI Interface** - User-friendly analysis dashboard with thread start/stop controls, support for standard and deep scanning modes, and multi-scan capabilities
- [ ] **Crash Prevention Plugin** - Helper module to prevent app crashes or premature exits, ensuring dex files can load and be dumped
- [ ] **SO Dumper (Idea Phase)** - Concept for dumping native so (shared object) libraries, planned for future exploration

**⭐ If you find this project useful, please consider giving it a star!**

---

## 📄 License

This project is licensed under the **MIT License**. You can view the license details in the [LICENSE](https://github.com/muhammadrizwan87/dexdumper/blob/main/LICENSE) file.

*Disclaimer: This library is intended for educational purposes, security research, and legitimate reverse engineering activities. Users are responsible for complying with applicable laws and terms of service.*

---

## Author

**MuhammadRizwan**


- **Telegram Channel**: [TDOhex](https://TDOhex.t.me)
- **Second Channel**: [Android Patches](https://Android_Patches.t.me)
- **Discussion Group**: [Discussion of TDOhex](https://TDOhex_Discussion.t.me)
- **GitHub**: [MuhammadRizwan87](https://github.com/MuhammadRizwan87)

---
