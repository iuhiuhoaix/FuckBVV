package com.fuckbvv.xposed.hooks

import com.fuckbvv.xposed.Config
import com.fuckbvv.xposed.MainHook
import com.fuckbvv.xposed.StoryUriRewriter
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers

/**
 * Layer 2: Video detail & subsequent recommendation feed hook.
 */
object RelateFeedHook {

    fun install(cl: ClassLoader) {
        hookViewUniteCardBasicInfo(cl)
        hookLegacyViewRelate(cl)
        hookTheseusRelateRepository(cl)
    }

    private fun hookViewUniteCardBasicInfo(cl: ClassLoader) {
        runCatching {
            XposedHelpers.findAndHookMethod(
                "com.bapis.bilibili.app.viewunite.common.CardBasicInfo",
                cl,
                "getUri",
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        if (!Config.blockRelateAndPlayerStory) return
                        val uri = param.result as? String ?: return
                        val rewritten = StoryUriRewriter.rewrite(uri)
                        if (rewritten != null) {
                            param.result = rewritten
                        }
                    }
                }
            )
            XposedBridge.log("${MainHook.TAG}: Hooked CardBasicInfo.getUri")
        }.onFailure {
            XposedBridge.log("${MainHook.TAG}: Failed to hook CardBasicInfo.getUri: ${it.message}")
        }
    }

    private fun hookLegacyViewRelate(cl: ClassLoader) {
        runCatching {
            val relateClass = XposedHelpers.findClass("com.bapis.bilibili.app.view.v1.Relate", cl)
            XposedHelpers.findAndHookMethod(
                relateClass,
                "getUri",
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        if (!Config.blockRelateAndPlayerStory) return
                        val uri = param.result as? String ?: return
                        val rewritten = StoryUriRewriter.rewrite(uri)
                        if (rewritten != null) {
                            param.result = rewritten
                        }
                    }
                }
            )
            XposedHelpers.findAndHookMethod(
                relateClass,
                "getGoto",
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        if (!Config.blockRelateAndPlayerStory) return
                        val goTo = param.result as? String ?: return
                        if ("vertical_av".equals(goTo, ignoreCase = true)) {
                            param.result = "av"
                        }
                    }
                }
            )
            XposedBridge.log("${MainHook.TAG}: Hooked legacy Relate")
        }.onFailure {
            XposedBridge.log("${MainHook.TAG}: Failed to hook legacy Relate: ${it.message}")
        }
    }

    private fun hookTheseusRelateRepository(cl: ClassLoader) {
        runCatching {
            val repoClass = XposedHelpers.findClass(
                "com.bilibili.ship.theseus2.united.page.intro.module.relate.DetailRelateRepository",
                cl
            )
            val moduleClass = XposedHelpers.findClass(
                "com.bilibili.ship.theseus2.united.page.intro.module.relate.RelateCardsModule",
                cl
            )
            for (method in repoClass.declaredMethods) {
                val params = method.parameterTypes
                if (params.size == 1 && params[0] == moduleClass) {
                    XposedBridge.hookMethod(method, object : XC_MethodHook() {
                        override fun beforeHookedMethod(param: MethodHookParam) {
                            if (!Config.blockRelateAndPlayerStory) return
                            val module = param.args[0] ?: return
                            sanitizeRelateCardsModule(module)
                        }
                    })
                }
            }
            XposedBridge.log("${MainHook.TAG}: Hooked DetailRelateRepository")
        }.onFailure {
            XposedBridge.log("${MainHook.TAG}: Failed to hook DetailRelateRepository: ${it.message}")
        }
    }

    private fun sanitizeRelateCardsModule(module: Any) {
        runCatching {
            for (field in module.javaClass.declaredFields) {
                if (!List::class.java.isAssignableFrom(field.type)) continue
                field.isAccessible = true
                val list = field.get(module) as? List<*> ?: continue
                for (tab in list) {
                    if (tab == null) continue
                    sanitizeRelateTab(tab)
                }
            }
        }
    }

    private fun sanitizeRelateTab(tab: Any) {
        runCatching {
            for (field in tab.javaClass.declaredFields) {
                if (!List::class.java.isAssignableFrom(field.type)) continue
                field.isAccessible = true
                val cards = field.get(tab) as? List<*> ?: continue
                for (card in cards) {
                    if (card == null) continue
                    sanitizeRelateCard(card)
                }
            }
        }
    }

    private fun sanitizeRelateCard(card: Any) {
        runCatching {
            for (field in card.javaClass.declaredFields) {
                field.isAccessible = true
                val value = field.get(card) ?: continue
                if (value is String) {
                    val rewritten = StoryUriRewriter.rewrite(value)
                    if (rewritten != null) {
                        field.set(card, rewritten)
                    }
                } else if (value.javaClass.name.startsWith("com.bilibili.ship.theseus2.united.page.intro.module.relate.")) {
                    rewriteStringFieldsOnObject(value)
                }
            }
        }
    }

    private fun rewriteStringFieldsOnObject(obj: Any) {
        runCatching {
            for (field in obj.javaClass.declaredFields) {
                if (field.type != String::class.java) continue
                field.isAccessible = true
                val s = field.get(obj) as? String ?: continue
                val rewritten = StoryUriRewriter.rewrite(s)
                if (rewritten != null) {
                    field.set(obj, rewritten)
                }
            }
        }
    }
}
