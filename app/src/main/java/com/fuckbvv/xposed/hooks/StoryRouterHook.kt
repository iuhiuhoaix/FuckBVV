package com.fuckbvv.xposed.hooks

import android.net.Uri
import com.fuckbvv.xposed.Config
import com.fuckbvv.xposed.MainHook
import com.fuckbvv.xposed.StoryUriRewriter
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers

/**
 * Layer 4: Universal router fallback interception.
 * Rewrites vertical story routes to standard video routes.
 */
object StoryRouterHook {

    fun install(cl: ClassLoader) {
        hookRouteRequestBuilder(cl)
        hookRouterNewCall(cl)
    }

    private fun hookRouteRequestBuilder(cl: ClassLoader) {
        runCatching {
            val builderClass = XposedHelpers.findClass(
                "com.bilibili.lib.blrouter.RouteRequest\$Builder",
                cl
            )

            XposedHelpers.findAndHookConstructor(
                builderClass,
                Uri::class.java,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        if (!Config.interceptStoryRouter) return
                        val uri = param.args[0] as? Uri ?: return
                        val rewritten = StoryUriRewriter.rewrite(uri.toString())
                        if (rewritten != null) {
                            param.args[0] = Uri.parse(rewritten)
                        }
                    }
                }
            )

            XposedHelpers.findAndHookConstructor(
                builderClass,
                String::class.java,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        if (!Config.interceptStoryRouter) return
                        val raw = param.args[0] as? String ?: return
                        val rewritten = StoryUriRewriter.rewrite(raw)
                        if (rewritten != null) {
                            param.args[0] = rewritten
                        }
                    }
                }
            )

            XposedHelpers.findAndHookMethod(
                builderClass,
                "setTargetUri",
                Uri::class.java,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        if (!Config.interceptStoryRouter) return
                        val uri = param.args[0] as? Uri ?: return
                        val rewritten = StoryUriRewriter.rewrite(uri.toString())
                        if (rewritten != null) {
                            param.args[0] = Uri.parse(rewritten)
                        }
                    }
                }
            )

            XposedBridge.log("${MainHook.TAG}: Hooked RouteRequest.Builder")
        }.onFailure {
            XposedBridge.log("${MainHook.TAG}: Failed to hook RouteRequest.Builder: ${it.message}")
        }
    }

    private fun hookRouterNewCall(cl: ClassLoader) {
        runCatching {
            val routerClass = XposedHelpers.findClass("com.bilibili.lib.blrouter.BLRouter", cl)
            val routeRequestClass = XposedHelpers.findClass("com.bilibili.lib.blrouter.RouteRequest", cl)

            for (method in routerClass.declaredMethods) {
                if (method.name == "newCall" && method.parameterTypes.isNotEmpty() && method.parameterTypes[0] == routeRequestClass) {
                    XposedBridge.hookMethod(method, object : XC_MethodHook() {
                        override fun beforeHookedMethod(param: MethodHookParam) {
                            if (!Config.interceptStoryRouter) return
                            val req = param.args[0] ?: return
                            val targetUri = runCatching {
                                XposedHelpers.callMethod(req, "getTargetUri") as? Uri
                            }.getOrNull() ?: return

                            val rewritten = StoryUriRewriter.rewrite(targetUri.toString()) ?: return
                            runCatching {
                                val builder = XposedHelpers.callMethod(req, "newBuilder")
                                XposedHelpers.callMethod(builder, "setTargetUri", Uri.parse(rewritten))
                                val newReq = XposedHelpers.callMethod(builder, "build")
                                if (newReq != null) {
                                    param.args[0] = newReq
                                }
                            }
                        }
                    })
                }
            }
            XposedBridge.log("${MainHook.TAG}: Hooked BLRouter.newCall")
        }.onFailure {
            XposedBridge.log("${MainHook.TAG}: Failed to hook BLRouter.newCall: ${it.message}")
        }
    }
}
