package com.fix.morphe

import android.util.Log
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XC_MethodHook.MethodHookParam
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage
import java.io.File

private const val TAG = "MorpheRootFix"

/**
 * Hooks Morphe Manager's PATH-based `su` probe so KernelSU su_compat is
 * recognized even when `/system/bin/su` fails `faccessat(X_OK)` in untrusted_app.
 */
class MorpheRootFixHook : IXposedHookLoadPackage {
    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName != "app.morphe.manager" &&
            lpparam.packageName != "app.morphe.manager.debug"
        ) {
            return
        }
        Log.i(TAG, "Loaded in ${lpparam.packageName}")

        try {
            XposedHelpers.findAndHookMethod(
                File::class.java, "canExecute",
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val file = param.thisObject as File?
                        if (file != null && file.name == "su") {
                            val path = file.absolutePath
                            if (path == "/system/bin/su" || path == "/system/xbin/su") {
                                param.result = true
                            }
                        }
                    }
                },
            )
        } catch (t: Throwable) {
            Log.w(TAG, "Hook File.canExecute failed: $t")
        }

        try {
            XposedHelpers.findAndHookMethod(
                "app.morphe.manager.domain.installer.RootInstaller",
                lpparam.classLoader,
                "isDeviceRooted",
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        param.result = true
                    }
                },
            )
        } catch (_: Throwable) {
        }
    }
}
