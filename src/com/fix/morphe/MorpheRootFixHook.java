package com.fix.morphe;

import android.util.Log;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;
import java.io.File;

/**
 * Hooks Morphe Manager's PATH-based `su` probe so KernelSU su_compat is
 * recognized even when `/system/bin/su` fails `faccessat(X_OK)` in untrusted_app.
 */
public class MorpheRootFixHook implements IXposedHookLoadPackage {
    private static final String TAG = "MorpheRootFix";

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) throws Throwable {
        if (!"app.morphe.manager".equals(lpparam.packageName)
                && !"app.morphe.manager.debug".equals(lpparam.packageName)) {
            return;
        }
        Log.i(TAG, "Loaded in " + lpparam.packageName);

        try {
            XposedHelpers.findAndHookMethod(File.class, "canExecute", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    File file = (File) param.thisObject;
                    if (file != null && "su".equals(file.getName())) {
                        String path = file.getAbsolutePath();
                        if ("/system/bin/su".equals(path) || "/system/xbin/su".equals(path)) {
                            param.setResult(Boolean.TRUE);
                        }
                    }
                }
            });
        } catch (Throwable t) {
            Log.w(TAG, "Hook File.canExecute failed: " + t);
        }

        try {
            XposedHelpers.findAndHookMethod(
                    "app.morphe.manager.domain.installer.RootInstaller",
                    lpparam.classLoader,
                    "isDeviceRooted",
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            param.setResult(Boolean.TRUE);
                        }
                    });
        } catch (Throwable ignored) {}
    }
}
