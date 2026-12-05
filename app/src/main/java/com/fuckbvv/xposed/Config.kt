package com.fuckbvv.xposed

import de.robv.android.xposed.XSharedPreferences

object Config {
    const val MODULE_PACKAGE = "io.github.iuhiuhoaix.fuckbvv"
    const val TARGET_PACKAGE = "tv.danmaku.bili"
    const val PREFS_NAME = "fuckbvv_prefs"

    const val KEY_ENABLED = "enabled"
    const val KEY_HOMEPAGE_CONVERT = "homepage_convert"
    const val KEY_HOMEPAGE_HIDE = "homepage_hide"
    const val KEY_RELATE_AND_PLAYER = "relate_and_player"
    const val KEY_ROUTER_INTERCEPT = "router_intercept"

    private var prefs: XSharedPreferences? = null

    private fun getPrefs(): XSharedPreferences? {
        if (prefs == null) {
            runCatching {
                val p = XSharedPreferences(MODULE_PACKAGE, PREFS_NAME)
                p.makeWorldReadable()
                prefs = p
            }
        }
        prefs?.reload()
        return prefs
    }

    val isEnabled: Boolean
        get() = getPrefs()?.getBoolean(KEY_ENABLED, true) ?: true

    val convertHomepageVertical: Boolean
        get() = isEnabled && (getPrefs()?.getBoolean(KEY_HOMEPAGE_CONVERT, true) ?: true)

    val hideHomepageVertical: Boolean
        get() = isEnabled && (getPrefs()?.getBoolean(KEY_HOMEPAGE_HIDE, false) ?: false)

    val blockRelateAndPlayerStory: Boolean
        get() = isEnabled && (getPrefs()?.getBoolean(KEY_RELATE_AND_PLAYER, true) ?: true)

    val interceptStoryRouter: Boolean
        get() = isEnabled && (getPrefs()?.getBoolean(KEY_ROUTER_INTERCEPT, true) ?: true)
}
