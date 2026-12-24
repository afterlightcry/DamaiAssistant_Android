
package com.example.damaiassistant

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var packageInput: EditText
    private lateinit var timeInput: EditText
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences(
            DamaiAccessibilityService.PREFS,
            MODE_PRIVATE
        )

        val pad = (16 * resources.displayMetrics.density).toInt()

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        val title = TextView(this).apply {
            text = "大麦助手"
            textSize = 25f
            setPadding(0, 0, 0, pad)
        }
        layout.addView(title)

        // 目标 APP 包名
        layout.addView(label("目标 APP 包名"))

        packageInput = EditText(this).apply {
            isSingleLine = true
            setText(
                prefs.getString(
                    DamaiAccessibilityService.KEY_PACKAGE,
                    "cn.damai"
                )
            )
            hint = "例如：cn.damai（以手机实际包名为准）"
        }
        layout.addView(packageInput, matchWidth())

        // 演出页面识别关键词
        layout.addView(label("演出页面识别关键词"))

        val eventInput = EditText(this).apply {
            isSingleLine = true
            setText(
                prefs.getString(
                    DamaiAccessibilityService.KEY_EVENT_KEYWORD,
                    "万物安生时"
                )
            )
            hint = "例如：演出名称中的独特关键词"
        }
        layout.addView(eventInput, matchWidth())

        // 最早允许点击时间
        layout.addView(label("最早允许点击时间（手机本地时间）"))

        timeInput = EditText(this).apply {
            isSingleLine = true
            setText(
                prefs.getString(
                    DamaiAccessibilityService.KEY_TIME,
                    "2026-12-25 18:48:00"
                )
            )
            hint = "yyyy-MM-dd HH:mm:ss"
        }
        layout.addView(timeInput, matchWidth())

        // 购票按钮文字正则
        layout.addView(label("购票按钮文字正则（完整匹配）"))

        val regexInput = EditText(this).apply {
            isSingleLine = true
            setText(
                prefs.getString(
                    DamaiAccessibilityService.KEY_REGEX,
                    "^(立即购票|立即购买|购票|抢票)$"
                )
            )
        }
        layout.addView(regexInput, matchWidth())

        // 使用说明
        val info = TextView(this).apply {
            text = "使用方法：先保存并启用监控，再手动打开大麦并停留在目标演出页面。达到设定时间后，服务监测到匹配的可点击购票入口时只点击一次。不会自动处理排队、验证码、订单确认或付款。"
            textSize = 14f
            setPadding(0, pad, 0, pad)
        }
        layout.addView(info)

        // 打开无障碍设置
        val accessibilityButton = Button(this).apply {
            text = "打开无障碍设置"
            setOnClickListener {
                startActivity(
                    Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                )
            }
        }
        layout.addView(accessibilityButton, matchWidth())

        // 保存配置并开始监控
        val startButton = Button(this).apply {
            text = "保存配置并开始监控"

            setOnClickListener {

                val pkg = packageInput.text.toString().trim()
                val eventKeyword = eventInput.text.toString().trim()
                val time = timeInput.text.toString().trim()
                val regex = regexInput.text.toString().trim()

                // 检查必填项
                if (
                    pkg.isBlank() ||
                    eventKeyword.isBlank() ||
                    regex.isBlank() ||
                    !time.matches(
                        Regex("""\d{4}-\d{2}-\d{2} \d{2}:\d{2}:\d{2}""")
                    )
                ) {
                    status.text =
                        "请填写完整配置，并检查时间格式：yyyy-MM-dd HH:mm:ss"
                    return@setOnClickListener
                }

                // 检查正则表达式
                try {
                    Regex(regex)
                } catch (e: Exception) {
                    status.text = "按钮正则表达式无效：${e.message}"
                    return@setOnClickListener
                }

                // 解析时间
                val dateFormat = SimpleDateFormat(
                    "yyyy-MM-dd HH:mm:ss",
                    Locale.getDefault()
                ).apply {
                    isLenient = false
                }

                val parsePosition = ParsePosition(0)

                val parsedDate = dateFormat.parse(time, parsePosition)

                val targetMillis = if (
                    parsedDate != null &&
                    parsePosition.index == time.length
                ) {
                    parsedDate.time
                } else {
                    0L
                }

                if (targetMillis <= 0L) {
                    status.text = "时间格式无效，请检查日期和时间。"
                    return@setOnClickListener
                }

                // 保存配置
                prefs.edit()
                    .putString(
                        DamaiAccessibilityService.KEY_PACKAGE,
                        pkg
                    )
                    .putString(
                        DamaiAccessibilityService.KEY_EVENT_KEYWORD,
                        eventKeyword
                    )
                    .putString(
                        DamaiAccessibilityService.KEY_TIME,
                        time
                    )
                    .putString(
                        DamaiAccessibilityService.KEY_REGEX,
                        regex
                    )
                    .putLong(
                        DamaiAccessibilityService.KEY_TIME_MILLIS,
                        targetMillis
                    )
                    .putBoolean(
                        DamaiAccessibilityService.KEY_ARMED,
                        true
                    )
                    .putBoolean(
                        DamaiAccessibilityService.KEY_CLICKED,
                        false
                    )
                    .putString(
                        DamaiAccessibilityService.KEY_STATUS,
                        "监控已启用，等待目标时间和购票入口"
                    )
                    .apply()

                status.text =
                    "配置已保存。请确认无障碍服务已开启，然后手动打开大麦目标页面。"
            }
        }
        layout.addView(startButton, matchWidth())

        // 停止监控
        val stopButton = Button(this).apply {
            text = "停止监控"

            setOnClickListener {
                prefs.edit()
                    .putBoolean(
                        DamaiAccessibilityService.KEY_ARMED,
                        false
                    )
                    .putString(
                        DamaiAccessibilityService.KEY_STATUS,
                        "用户已停止监控"
                    )
                    .apply()

                status.text = "监控已停止"
            }
        }
        layout.addView(stopButton, matchWidth())

        // 状态显示
        status = TextView(this).apply {
            textSize = 14f
            gravity = Gravity.START
            setPadding(0, pad, 0, 0)
            text = prefs.getString(
                DamaiAccessibilityService.KEY_STATUS,
                "尚未开始"
            )
        }
        layout.addView(status)

        setContentView(layout)
    }

    // 创建标签
    private fun label(value: String) = TextView(this).apply {
        text = value
        textSize = 15f
        setPadding(0, 12, 0, 4)
    }

    // 匹配父布局宽度
    private fun matchWidth() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    )
}
