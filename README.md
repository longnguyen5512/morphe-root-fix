# MorpheRootFix

LSPosed / Vector module (`com.fix.morphe`) that exposes KernelSU `su_compat` root detection to **Morphe Manager** (`app.morphe.manager` / `app.morphe.manager.debug`) without modifying or re-signing the APK.

## Why

In release builds like Morphe Manager `v2.8.0`, `RootInstaller.isDeviceRooted()` probes `PATH` via `File(path, "su").canExecute()` (`faccessat(X_OK)`), which returns `false` inside `untrusted_app` under KernelSU `su_compat` + SUSFS, disabling the Root installer option before `libsu` ever invokes `su`.

## What It Hooks

- `java.io.File.canExecute()`: returns `true` for `/system/bin/su` and `/system/xbin/su`.
- `app.morphe.manager.domain.installer.RootInstaller.isDeviceRooted()`: returns `true` when un-obfuscated.

## Build

```bash
./build.sh
```

Requires Android SDK Build-Tools `37.0.0` and `android-37.2` platform (`MorpheRootFix.apk` is signed with a local `debug.keystore` generated on first build). Note that Xposed API stubs in `stubs/` are compile-only and excluded from `classes.dex` so Vector/LSPosed bridges load `IXposedHookLoadPackage` against the framework's `IXposedMod`.

## Usage

1. Grant root to `app.morphe.manager` in KernelSU-Next Manager.
2. Install `MorpheRootFix.apk`.
3. Enable **Morphe Root Fix** in Vector / LSPosed Manager and scope **Morphe** (`app.morphe.manager`).
4. Force-stop Morphe Manager and reopen it; **Root installer** and **Root mount** patch mode will now be available.
