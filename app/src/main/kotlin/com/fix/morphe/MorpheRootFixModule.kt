package com.fix.morphe

import android.util.Log
import io.github.libxposed.api.XposedInterface.ExceptionMode
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam
import java.io.File
import java.lang.reflect.Method

private const val TAG = "MorpheRootFix"

/** [name] declared on [cls] or, like XposedHelpers did, on the nearest superclass that has it. */
private fun findMethod(cls: Class<*>, name: String, vararg params: Class<*>): Method {
    var c: Class<*>? = cls
    while (c != null) {
        try {
            return c.getDeclaredMethod(name, *params)
        } catch (_: NoSuchMethodException) {
            c = c.superclass
        }
    }
    throw NoSuchMethodException("${cls.name}.$name")
}

/**
 * Hooks Morphe Manager's PATH-based `su` probe so KernelSU su_compat is
 * recognized even when `/system/bin/su` fails `faccessat(X_OK)` in untrusted_app.
 */
class MorpheRootFixModule : XposedModule() {
    override fun onPackageReady(param: PackageReadyParam) {
        if (param.packageName != "app.morphe.manager" &&
            param.packageName != "app.morphe.manager.debug"
        ) {
            return
        }
        Log.i(TAG, "Loaded in ${param.packageName}")

        try {
            hook(File::class.java.getDeclaredMethod("canExecute"))
                .setExceptionMode(ExceptionMode.PROTECTIVE)
                .intercept { chain ->
                    val res = chain.proceed()
                    val file = chain.thisObject as File?
                    if (file != null && file.name == "su") {
                        val path = file.absolutePath
                        if (path == "/system/bin/su" || path == "/system/xbin/su") {
                            return@intercept true
                        }
                    }
                    res
                }
        } catch (t: Throwable) {
            Log.w(TAG, "Hook File.canExecute failed: $t")
        }

        try {
            val rootInstaller = Class.forName(
                "app.morphe.manager.domain.installer.RootInstaller", false, param.classLoader,
            )
            hook(findMethod(rootInstaller, "isDeviceRooted"))
                .setExceptionMode(ExceptionMode.PROTECTIVE)
                .intercept { chain ->
                    chain.proceed()
                    true
                }
        } catch (_: Throwable) {
        }
    }
}
