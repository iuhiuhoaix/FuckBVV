package com.fuckbvv.xposed.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import com.fuckbvv.xposed.Config

class MainActivity : Activity() {

    private lateinit var prefs: SharedPreferences

    /**
     * Replaced at runtime by MainHook to return true when LSPosed is active.
     */
    fun isModuleActive(): Boolean = false

    @Suppress("DEPRECATION")
    @SuppressLint("WorldReadableFiles")
    private fun openPrefs(): SharedPreferences {
        return try {
            getSharedPreferences(Config.PREFS_NAME, MODE_WORLD_READABLE)
        } catch (_: SecurityException) {
            getSharedPreferences(Config.PREFS_NAME, MODE_PRIVATE)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = openPrefs()

        val dp = resources.displayMetrics.density
        fun Int.dp(): Int = (this * dp).toInt()

        val root = ScrollView(this).apply {
            isFillViewport = true
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16.dp(), 16.dp(), 16.dp(), 24.dp())
        }
        root.addView(container)

        val active = isModuleActive()
        val statusCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16.dp(), 14.dp(), 16.dp(), 14.dp())
            background = GradientDrawable().apply {
                cornerRadius = 12.dp().toFloat()
                setColor(if (active) Color.parseColor("#E8F5E9") else Color.parseColor("#FFF3E0"))
            }
        }
        statusCard.addView(TextView(this).apply {
            text = if (active) "FuckBVV 模块已激活 (LSPosed)" else "FuckBVV 模块未激活"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setTypeface(null, Typeface.BOLD)
            setTextColor(if (active) Color.parseColor("#1B5E20") else Color.parseColor("#E65100"))
        })
        statusCard.addView(TextView(this).apply {
            text = if (active) {
                "修改设置后，强行停止并重新打开目标应用即可生效。"
            } else {
                "请在 LSPosed 管理器中启用本模块，勾选推荐作用域中的目标应用后重启即可。"
            }
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(if (active) Color.parseColor("#2E7D32") else Color.parseColor("#BF360C"))
            setPadding(0, 4.dp(), 0, 0)
        })
        container.addView(statusCard, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = 16.dp() })

        val switches = mutableListOf<Switch>()
        fun addSwitchRow(
            title: String,
            subtitle: String,
            key: String,
            defaultValue: Boolean,
            isMaster: Boolean = false
        ): Switch {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(14.dp(), 12.dp(), 14.dp(), 12.dp())
                background = GradientDrawable().apply {
                    cornerRadius = 10.dp().toFloat()
                    setStroke(1.dp(), Color.parseColor("#22888888"))
                }
            }
            val textCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
            }
            textCol.addView(TextView(this).apply {
                text = title
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                setTypeface(null, Typeface.BOLD)
            })
            textCol.addView(TextView(this).apply {
                text = subtitle
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                alpha = 0.72f
                setPadding(0, 3.dp(), 8.dp(), 0)
            })
            row.addView(textCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

            val sw = Switch(this).apply {
                isChecked = prefs.getBoolean(key, defaultValue)
                setOnCheckedChangeListener { _, checked ->
                    prefs.edit().putBoolean(key, checked).apply()
                    if (isMaster) {
                        switches.forEach { it.isEnabled = checked }
                    }
                    Toast.makeText(this@MainActivity, "已保存，重启目标应用生效", Toast.LENGTH_SHORT).show()
                }
            }
            row.addView(sw)
            row.setOnClickListener {
                if (sw.isEnabled) sw.toggle()
            }

            container.addView(row, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 10.dp() })

            if (!isMaster) {
                switches.add(sw)
            }
            return sw
        }

        val masterSwitch = addSwitchRow(
            title = "启用屏蔽竖屏模式",
            subtitle = "模块总开关",
            key = Config.KEY_ENABLED,
            defaultValue = true,
            isMaster = true
        )

        addSwitchRow(
            title = "首页竖屏视频转为普通播放器",
            subtitle = "将首页竖屏卡片原位转为普通视频并去掉竖屏角标，保证双列布局不乱",
            key = Config.KEY_HOMEPAGE_CONVERT,
            defaultValue = true
        )

        addSwitchRow(
            title = "直接隐藏首页竖屏卡片",
            subtitle = "开启后在数据层直接过滤首页竖屏卡片（不留空白占位）；关闭则保留卡片并转为普通播放",
            key = Config.KEY_HOMEPAGE_HIDE,
            defaultValue = false
        )

        addSwitchRow(
            title = "屏蔽播放页与后续推荐竖屏模式",
            subtitle = "转换后续推荐中的竖屏链接，隐藏播放器内竖屏入口并禁用自动进入竖屏",
            key = Config.KEY_RELATE_AND_PLAYER,
            defaultValue = true
        )

        addSwitchRow(
            title = "路由层强制拦截",
            subtitle = "全局兜底拦截竖屏路由并重定向到普通视频播放页，防止任意入口误入竖屏模式",
            key = Config.KEY_ROUTER_INTERCEPT,
            defaultValue = true
        )

        val masterEnabled = masterSwitch.isChecked
        switches.forEach { it.isEnabled = masterEnabled }

        container.addView(TextView(this).apply {
            text = "FuckBVV（去你妈的竖屏视频）v1.0.0"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            alpha = 0.6f
            setPadding(4.dp(), 8.dp(), 4.dp(), 0)
        })

        setContentView(root)
    }
}
