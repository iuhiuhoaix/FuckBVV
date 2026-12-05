package com.fuckbvv.xposed.hooks

import com.fuckbvv.xposed.Config
import com.fuckbvv.xposed.MainHook
import com.fuckbvv.xposed.StoryUriRewriter
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers

/**
 * Layer 1: Homepage feed hook.
 * Converts vertical video cards to standard video cards in-place (preserving grid layout),
 * or optionally filters them out before the adapter binds them.
 */
object HomepageFeedHook {
    private const val AV_GOTO = "av"
    private val AV_GOTO_HASH = AV_GOTO.hashCode()

    fun install(cl: ClassLoader) {
        hookCallExecute(cl)
        hookBasicIndexItemGetUri(cl)
    }

    private fun hookCallExecute(cl: ClassLoader) {
        runCatching {
            XposedHelpers.findAndHookMethod(
                "com.bilibili.okretro.call.BiliCall",
                cl,
                "execute",
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        if (!Config.convertHomepageVertical && !Config.hideHomepageVertical) return
                        val response = param.result ?: return
                        val body = runCatching { XposedHelpers.callMethod(response, "body") }.getOrNull() ?: return
                        if (body.javaClass.name != "com.bilibili.okretro.GeneralResponse") return
                        val data = runCatching { XposedHelpers.getObjectField(body, "data") }.getOrNull() ?: return
                        if (data.javaClass.name != "com.bilibili.pegasus.api.modelv2.PegasusFeedResponse") return
                        processFeedResponse(data)
                    }
                }
            )
            XposedBridge.log("${MainHook.TAG}: Hooked homepage feed response")
        }.onFailure {
            XposedBridge.log("${MainHook.TAG}: Failed to hook homepage feed: ${it.message}")
        }
    }

    private fun hookBasicIndexItemGetUri(cl: ClassLoader) {
        runCatching {
            XposedHelpers.findAndHookMethod(
                "com.bilibili.pegasus.api.model.BasicIndexItem",
                cl,
                "getUri",
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        if (!Config.convertHomepageVertical) return
                        val item = param.thisObject ?: return
                        val rawUri = param.result as? String
                        if (!isVerticalItem(item, rawUri)) return

                        val rewritten = convertBasicIndexItem(item, rawUri)
                        if (rewritten != null) {
                            param.result = rewritten
                        }
                    }
                }
            )
            XposedBridge.log("${MainHook.TAG}: Hooked BasicIndexItem.getUri")
        }.onFailure {
            XposedBridge.log("${MainHook.TAG}: Failed to hook BasicIndexItem.getUri: ${it.message}")
        }
    }

    private fun processFeedResponse(feedResponse: Any) {
        val items = runCatching {
            XposedHelpers.getObjectField(feedResponse, "items") as? MutableList<*>
        }.getOrNull() ?: return

        val hideVertical = Config.hideHomepageVertical
        val convertVertical = Config.convertHomepageVertical

        val iterator = items.iterator()
        while (iterator.hasNext()) {
            val item = iterator.next() ?: continue
            val rawUri = runCatching { XposedHelpers.getObjectField(item, "uri") as? String }.getOrNull()
            if (!isVerticalItem(item, rawUri)) continue

            if (hideVertical) {
                iterator.remove()
            } else if (convertVertical) {
                convertBasicIndexItem(item, rawUri)
            }
        }
    }

    private fun isVerticalItem(item: Any, rawUri: String?): Boolean {
        val cardGoto = runCatching { XposedHelpers.getObjectField(item, "cardGoto") as? String }.getOrNull()
        val goTo = runCatching { XposedHelpers.getObjectField(item, "goTo") as? String }.getOrNull()
        if ("vertical_av".equals(cardGoto, ignoreCase = true) || "vertical_av".equals(goTo, ignoreCase = true)) {
            return true
        }
        return StoryUriRewriter.isStoryUri(rawUri)
    }

    private fun convertBasicIndexItem(item: Any, rawUri: String?): String? {
        runCatching {
            val cardGoto = XposedHelpers.getObjectField(item, "cardGoto") as? String
            if ("vertical_av".equals(cardGoto, ignoreCase = true)) {
                XposedHelpers.setObjectField(item, "cardGoto", AV_GOTO)
                XposedHelpers.setIntField(item, "cardGotoType", AV_GOTO_HASH)
            }
            val goTo = XposedHelpers.getObjectField(item, "goTo") as? String
            if ("vertical_av".equals(goTo, ignoreCase = true)) {
                XposedHelpers.setObjectField(item, "goTo", AV_GOTO)
                XposedHelpers.setIntField(item, "gotoType", AV_GOTO_HASH)
            }
        }

        runCatching {
            if (XposedHelpers.findFieldIfExists(item.javaClass, "storyCardIcon") != null) {
                XposedHelpers.setObjectField(item, "storyCardIcon", null)
            }
        }

        val aid = runCatching { XposedHelpers.getObjectField(item, "param") as? String }.getOrNull()
        val newUri = StoryUriRewriter.rewrite(rawUri, fallbackAid = aid)
            ?: if (rawUri.isNullOrBlank() && !aid.isNullOrBlank()) "bilibili://video/$aid" else null

        if (newUri != null && newUri != rawUri) {
            runCatching {
                XposedHelpers.setObjectField(item, "uri", newUri)
                XposedHelpers.setObjectField(item, "stringUriCache", null)
                val uriCache = XposedHelpers.getObjectField(item, "uriCache") as? MutableMap<*, *>
                uriCache?.clear()
            }
        }
        return newUri
    }
}
