# AGENTS.md

This file provides guidance to Antigravity and other AI coding agents when working with code in this repository.

## Overview

MorpheRootFix is an LSPosed / Vector module using the modern libxposed API (102) with package `com.fix.morphe`, scoped to Morphe Manager (`app.morphe.manager` and `app.morphe.manager.debug`). Morphe's `RootInstaller.isDeviceRooted()` probes for root with `File(path, "su").canExecute()`. Under KernelSU `su_compat` plus SUSFS, `faccessat(X_OK)` returns false from `untrusted_app`, so the probe fails and the Root installer is disabled before `libsu` ever calls `su`. This module fixes that without re-signing the APK. It is one component of the Pixel 5 stack described in `../pixel5-root-suite/`. The Morphe Manager source is checked out at `../morphe-manager/` for reference.

All the logic is in `app/src/main/kotlin/com/fix/morphe/MorpheRootFixModule.kt` (the `XposedModule` entry class named in `META-INF/xposed/java_init.list`):
- It forces `java.io.File.canExecute()` to return `true` for exactly `/system/bin/su` and `/system/xbin/su`.
- It forces `app.morphe.manager.domain.installer.RootInstaller.isDeviceRooted()` to return `true`. This hook only works on non-obfuscated builds, so keep it best-effort inside `try/catch`.

If a Morphe release renames or obfuscates `RootInstaller`, check `../morphe-manager/app/src/main` for the current detection path.

## Build

```bash
./gradlew exportApk   # → MorpheRootFix.apk (copied to the repo root)
```

A standard Gradle Android project (AGP 9.5.3, Gradle 9.9.2 via the wrapper, Kotlin 2.4.21, `compileSdk` 37.2, `minSdk` 26, `targetSdk` 37, JVM 25). The module is `app/`; sources live in `app/src/main/{kotlin,res,assets}`, so it also opens directly in Android Studio. The Xposed API is `compileOnly(libs.libxposed.api)` (`io.github.libxposed:api:102.0.0` from Maven Central), so it is never packaged and Vector/LSPosed supplies the real classes at runtime; `implementation(libs.libxposed.service)` is the module-app side (`XposedProvider` + `XposedServiceHelper`, used by `ModuleApp`). Versions live in the catalog `gradle/libs.versions.toml` (AGP, Kotlin, libxposed). The hook is written in Kotlin using AGP 9's built-in Kotlin, with KGP pinned to 2.4.21 in the root `buildscript` classpath (the 2.2.10 AGP bundles cannot target JVM 25). Three things keep the APK as small as the old Java one: R8 strips the unused stdlib from dex, `packaging.resources.excludes` drops the `kotlin/*.kotlin_builtins` metadata (about 12 KB that R8 does not remove), and `-Xno-param-assertions` / `-Xno-call-assertions` / `-Xno-receiver-assertions` skip the null-check intrinsics. Keep all three if you touch the build. Run Gradle on JDK 25 (e.g. `JAVA_HOME=$(ls -d ~/.gradle/jdks/*25*/*/Contents/Home | head -1) ./gradlew exportApk`; `JavaVersion.VERSION_25` fails on an older JDK). It needs `sdk.dir` in a git-ignored `local.properties` (or `$ANDROID_HOME`) with platform `android-37.2`.

`release` is signed with the repo-local, git-ignored `debug.keystore` (same key as the old `build.sh` APKs, so the new APK installs over an old one without uninstalling). If that file is missing, Gradle falls back to `~/.android/debug.keystore` and the signature changes.

`release` is minified with R8 and resource-shrunk (`isMinifyEnabled` + `isShrinkResources`, rules in `app/proguard-rules.pro`; the module description string survives because the manifest references it). `vcsInfo.include` is true only when `.git/HEAD` exists (a standalone clone): AGP then embeds the git commit in `META-INF/version-control-info.textproto` (about 200 bytes). Inside the suite's submodule checkout `.git` is a gitlink file, AGP cannot read it and fails the build if the option is forced on, so it stays off there. `dependenciesInfo` is off. The size floor is the APK v2 signing block, which is padded to 4096 bytes (about half of the file) and cannot be dropped: `targetSdk` >= 30 requires v2+ signing. R8 flags such as `-repackageclasses` / `-allowaccessmodification` and stripping debug attributes were measured and gave no gain (the latter made the dex larger), so they are not used. The rules are libxposed's own: they keep the public constructor of the `XposedModule` subclass but let R8 rename it, and `-adaptresourcefilecontents` rewrites `META-INF/xposed/java_init.list` to match (the packaged file names a one-letter class). Hook targets are strings naming framework classes and methods, so obfuscation does not affect them. Any new class that the framework or reflection reaches by name needs its own `-keep` rule. Classes are renamed, so read `app/build/outputs/mapping/release/mapping.txt` to de-obfuscate a stack trace.

The built `MorpheRootFix.apk` is **committed to git**. Run `./gradlew exportApk` and commit it together with source changes.


### Module declaration (modern libxposed API 102)

There is no `xposed_init` and no `xposed*` manifest meta-data. The framework reads `app/src/main/resources/META-INF/xposed/`: `java_init.list` names the `XposedModule` entry class, `scope.list` lists the target packages (`system` is the System Framework), and `module.prop` sets `minApiVersion` / `targetApiVersion` = 102, `staticScope=true` and `exceptionMode=protective`. The manager takes the module name from `android:label` and the description from `android:description` (`@string/module_description`) on `<application>`. It needs a framework that implements API 102, such as Vector 2.2+. Hooks use the `hook(Method).setExceptionMode(PROTECTIVE).intercept { chain -> ... }` interceptor model: call `chain.proceed()` (optionally with replaced args) and return the value to use as the result. libxposed has no `XposedHelpers`, so target methods are resolved by plain reflection. Module apps are not hooked by themselves, and `ModuleApp` only logs the `XposedService` the framework hands the app (framework name/version and current scope); that happens when the module app process runs, which these UI-less modules rarely do.

There are no tests. To verify: grant root to Morphe Manager in KernelSU-Next, enable the module with the Morphe scope, force-stop and reopen the app, and confirm the Root installer / Root mount patch mode is selectable.
