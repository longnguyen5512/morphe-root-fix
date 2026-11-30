package com.fix.morphe

import android.app.Application
import android.util.Log
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper

private const val TAG = "MorpheRootFix"

/**
 * The module app's side of the libxposed link. Once the app process runs, the framework
 * hands it an [XposedService] through the library's XposedProvider; the hooks themselves
 * live in [MorpheRootFixModule] and run inside the target processes, not here. This runs before
 * the user unlocks the device, so it must not touch credential-protected storage.
 */
class ModuleApp : Application() {
    override fun onCreate() {
        super.onCreate()
        XposedServiceHelper.registerListener(object : XposedServiceHelper.OnServiceListener {
            override fun onServiceBind(service: XposedService) {
                val scope = runCatching { service.scope }.getOrNull()
                Log.i(
                    TAG,
                    "Bound to ${service.frameworkName} ${service.frameworkVersion} " +
                        "(API ${service.apiVersion}), scope=$scope",
                )
            }

            override fun onServiceDied(service: XposedService) {
                Log.i(TAG, "Xposed service died")
            }
        })
    }
}
