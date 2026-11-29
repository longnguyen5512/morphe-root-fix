# AGENTS.md

This file provides guidance to Antigravity and other AI coding agents when working with code in this repository.

## Overview

MorpheRootFix is an LSPosed / Vector (Xposed API) module with package `com.fix.morphe`, scoped to Morphe Manager (`app.morphe.manager` and `app.morphe.manager.debug`). Morphe's `RootInstaller.isDeviceRooted()` probes for root with `File(path, "su").canExecute()`. Under KernelSU `su_compat` plus SUSFS, `faccessat(X_OK)` returns false from `untrusted_app`, so the probe fails and the Root installer is disabled before `libsu` ever calls `su`. This module fixes that without re-signing the APK. It is one component of the Pixel 5 stack described in `../pixel5-root-suite/`. The Morphe Manager source is checked out at `../morphe-manager/` for reference.

All the logic is in `src/com/fix/morphe/MorpheRootFixHook.java` (entry point: `assets/xposed_init`):
- It forces `java.io.File.canExecute()` to return `true` for exactly `/system/bin/su` and `/system/xbin/su`.
- It forces `app.morphe.manager.domain.installer.RootInstaller.isDeviceRooted()` to return `true`. This hook only works on non-obfuscated builds, so keep it best-effort inside `try/catch`.

If a Morphe release renames or obfuscates `RootInstaller`, check `../morphe-manager/app/src/main` for the current detection path.

## Build

```bash
./build.sh   # → MorpheRootFix.apk
```

There is no Gradle. The script runs aapt2, then `javac --release 11`, then d8, then `apksigner` with the auto-generated, git-ignored `debug.keystore`. It needs build-tools `37.0.0` and platform `android-37.2`. Unlike the sibling modules (`romfeature-hide`, `sbrowser-fix`), d8 here is called with `--lib android.jar --classpath build/classes`, and only `com/**` classes are dexed. The Xposed stubs in `stubs/` **must stay out of `classes.dex`**. If they are dexed, Vector/LSPosed fails to load `IXposedHookLoadPackage` against the framework's own copy.

The built `MorpheRootFix.apk` is **committed to git**. Rebuild it and commit it together with source changes.

There are no tests. To verify: grant root to Morphe Manager in KernelSU-Next, enable the module with the Morphe scope, force-stop and reopen the app, and confirm the Root installer / Root mount patch mode is selectable.
