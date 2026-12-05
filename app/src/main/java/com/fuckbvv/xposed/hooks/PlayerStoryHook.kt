package com.fuckbvv.xposed.hooks

import com.fuckbvv.xposed.Config
import com.fuckbvv.xposed.MainHook
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers

/**
 * Layer 3: In-player vertical Story entrance & auto-story setting hook.
 */
object PlayerStoryHook {
    @Volatile
    private var cachedFalseKBoolValue: Any? = null

    fun install(cl: ClassLoader) {
        hookKPlayConfig(cl)
        hookStoryEntranceService(cl)
    }

    private fun getFalseKBoolValue(cl: ClassLoader): Any? {
        cachedFalseKBoolValue?.let { return it }
        return runCatching {
            val clazz = XposedHelpers.findClass("com.bapis.bilibili.app.distribution.KBoolValue", cl)
            val instance = clazz.getDeclaredConstructor().apply { isAccessible = true }.newInstance()
            cachedFalseKBoolValue = instance
            instance
        }.getOrNull()
    }

    private fun hookKPlayConfig(cl: ClassLoader) {
        runCatching {
            val playConfigClass = XposedHelpers.findClass(
                "com.bapis.bilibili.app.distribution.setting.play.KPlayConfig",
                cl
            )
            val hook = object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    if (!Config.blockRelateAndPlayerStory) return
                    val falseVal = getFalseKBoolValue(cl) ?: return
                    param.result = falseVal
                }
            }
            XposedHelpers.findAndHookMethod(playConfigClass, "getShouldAutoStory", hook)
            runCatching {
                XposedHelpers.findAndHookMethod(playConfigClass, "getLandscapeAutoStory", hook)
            }
            XposedBridge.log("${MainHook.TAG}: Hooked KPlayConfig auto-story settings")
        }.onFailure {
            XposedBridge.log("${MainHook.TAG}: Failed to hook KPlayConfig: ${it.message}")
        }
    }

    private fun hookStoryEntranceService(cl: ClassLoader) {
        runCatching {
            val serviceClass = XposedHelpers.findClass(
                "com.bilibili.ship.theseus2.united.page.story.StoryEntranceService",
                cl
            )
            val controlSourceClass = XposedHelpers.findClassIfExists(
                "com.bilibili.ship.theseus2.united.page.story.StoryEntranceService\$StoryControlSource",
                cl
            )

            if (controlSourceClass != null) {
                for (method in serviceClass.declaredMethods) {
                    val params = method.parameterTypes
                    if (params.size == 1 && params[0] == controlSourceClass) {
                        XposedBridge.hookMethod(method, object : XC_MethodHook() {
                            override fun beforeHookedMethod(param: MethodHookParam) {
                                if (!Config.blockRelateAndPlayerStory) return
                                param.result = null
                            }
                        })
                    }
                }
            }

            for (flowName in listOf(
                "com.bilibili.ship.theseus2.united.page.story.StoryEntranceService\$verticalStoryVisibleBaseFlow\$1",
                "com.bilibili.ship.theseus2.united.page.story.StoryEntranceService\$landscapeStoryVisibleBaseFlow\$1"
            )) {
                runCatching {
                    val flowClass = XposedHelpers.findClassIfExists(flowName, cl) ?: return@runCatching
                    XposedHelpers.findAndHookMethod(
                        flowClass,
                        "invokeSuspend",
                        Any::class.java,
                        object : XC_MethodHook() {
                            override fun beforeHookedMethod(param: MethodHookParam) {
                                if (!Config.blockRelateAndPlayerStory) return
                                param.result = java.lang.Boolean.FALSE
                            }
                        }
                    )
                }
            }

            XposedBridge.log("${MainHook.TAG}: Hooked StoryEntranceService")
        }.onFailure {
            XposedBridge.log("${MainHook.TAG}: Failed to hook StoryEntranceService: ${it.message}")
        }
    }
}
