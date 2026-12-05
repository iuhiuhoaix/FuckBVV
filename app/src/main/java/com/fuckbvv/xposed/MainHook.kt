package com.fuckbvv.xposed

import com.fuckbvv.xposed.hooks.HomepageFeedHook
import com.fuckbvv.xposed.hooks.PlayerStoryHook
import com.fuckbvv.xposed.hooks.RelateFeedHook
import com.fuckbvv.xposed.hooks.StoryRouterHook
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodReplacement
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

class MainHook : IXposedHookLoadPackage {

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        when (lpparam.packageName) {
            Config.MODULE_PACKAGE -> hookSelfStatus(lpparam.classLoader)
            Config.TARGET_PACKAGE -> hookHostApp(lpparam)
        }
    }

    private fun hookSelfStatus(classLoader: ClassLoader) {
        runCatching {
            XposedHelpers.findAndHookMethod(
                "com.fuckbvv.xposed.ui.MainActivity",
                classLoader,
                "isModuleActive",
                XC_MethodReplacement.returnConstant(true)
            )
        }
    }

    private fun hookHostApp(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.processName != Config.TARGET_PACKAGE) return

        val cl = lpparam.classLoader
        XposedBridge.log("$TAG: Hooking ${lpparam.packageName} (process=${lpparam.processName})")

        HomepageFeedHook.install(cl)
        RelateFeedHook.install(cl)
        PlayerStoryHook.install(cl)
        StoryRouterHook.install(cl)
    }

    companion object {
        const val TAG = "FuckBVV"
    }
}
