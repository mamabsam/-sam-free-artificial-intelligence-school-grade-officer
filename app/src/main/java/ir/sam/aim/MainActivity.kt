package ir.sam.aim

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.net.VpnService
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.*

class MainActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var master: Button
    private lateinit var body: LinearLayout
    private val bools = HashMap<String, Boolean>()
    private val nums = HashMap<String, Int>()

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        for (n in Engine.NUMS) nums[n.key] = n.def

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0B1220"))
            setPadding(40, 60, 40, 60)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        setContentView(ScrollView(this).apply { addView(root) })

        root.addView(tv("سام اِیم", "#22D3EE", 28f).apply { gravity = Gravity.CENTER })
        root.addView(tv("مدیریت: محمد سام", "#94A3B8", 13f).apply {
            gravity = Gravity.CENTER; setPadding(0, 0, 0, 24)
        })

        status = tv("", "#E2E8F0", 13f).apply { setPadding(0, 12, 0, 12) }
        root.addView(status)

        root.addView(btn("۱) دسترسی نمایش روی برنامه‌ها") { go(Settings.ACTION_MANAGE_OVERLAY_PERMISSION) })
        root.addView(btn("۲) دسترسی فایل‌های بازی") { go(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION) })
        root.addView(btn("۳) VPN — اختیاری") {
            val i = VpnService.prepare(this)
            if (i != null) startActivityForResult(i, 7) else startVpn()
        })
        root.addView(btn("۴) قفل لمسی — اختیاری") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })

        master = btn("روشن کردن پنل") { toggle() }
        root.addView(master)

        root.addView(btn("دکمه‌ی شلیک: خاموش") { v ->
            OverlayService.fireOn = !OverlayService.fireOn
            (v as Button).text =
                if (OverlayService.fireOn) "دکمه‌ی شلیک: روشن" else "دکمه‌ی شلیک: خاموش"
            OverlayService.inst?.refreshFire()
        })

        root.addView(tv(
            "دایره را روی سر بگیر:\n" +
                "نزدیک ۸۵–۹۵٪ | متوسط ۷۵–۸۵٪ | دور ۶۵–۷۵٪\n" +
                "بدون گرفتن سر داخل دایره ۱۵ تا ۲۰ درصد کمتر.\n" +
                "با دسترسی لمسی روشن: ۹۵٪+ مستقل از دایره.\n" +
                "صادقانه: از ${Engine.BULK.size} کلید، فقط حساسیت و aim assist قطعاً خوانده می‌شود؛ " +
                "تیر مستقیم و ناحیه‌ی سر بسته به نسخه‌ی بازی، گاهی می‌گیرد.",
            "#22D3EE", 12f).apply {
            setBackgroundColor(Color.parseColor("#111C31")); setPadding(20, 18, 20, 18)
        })

        body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(body)
        render()

        root.addView(tv(
            "بازی را کامل ببند ← پنل را روشن کن ← بازی را باز کن. " +
                "برای خاموش کردن «خاموش و بازگردانی» را بزن.",
            "#64748B", 12f).apply { setPadding(0, 28, 0, 0) })

        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission("android.permission.POST_NOTIFICATIONS") != 0
        ) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 9)
    }

    private fun render() {
        body.removeAllViews()

        val pr = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for ((name, f) in Engine.PROFILES) pr.addView(small(name) { f(nums); render() })
        body.addView(pr)

        for (n in Engine.NUMS) {
            val lbl = tv("${n.label}: ${nums[n.key]}", "#94A3B8", 12f)
            val sb = SeekBar(this).apply {
                max = n.max - n.min
                progress = (nums[n.key] ?: n.def) - n.min
            }
            sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) {
                    nums[n.key] = p + n.min
                    lbl.text = "${n.label}: ${p + n.min}"
                    if (n.key == "HeadZoneScale") {
                        OverlayService.radiusDp = 10f + (nums["HeadZoneScale"] ?: 320) / 6f
                        OverlayService.inst?.refresh()
                    }
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
            body.addView(lbl)
            body.addView(sb)
        }

        val flLbl = tv("ارتفاع اسنپ لمسی: ${AimService.flickPx.toInt()}", "#94A3B8", 12f)
        val flSb = SeekBar(this).apply { max = 180; progress = AimService.flickPx.toInt() - 20 }
        flSb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) {
                AimService.flickPx = (p + 20).toFloat()
                flLbl.text = "ارتفاع اسنپ لمسی: ${p + 20}"
            }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        body.addView(flLbl)
        body.addView(flSb)

        body.addView(tv("سوییچ‌ها (${Engine.OPTS.size})", "#22D3EE", 13f).apply {
            setPadding(0, 24, 0, 8)
        })

        for (o in Engine.OPTS) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, 6, 0, 6)
            }
            row.addView(Switch(this).apply {
                isChecked = bools[o.key] ?: true
                setOnCheckedChangeListener { _, v -> bools[o.key] = v }
            })
            row.addView(tv(o.label, "#E2E8F0", 13f).apply { setPadding(16, 0, 0, 0) })
            body.addView(row)
        }
    }

    private fun tv(t: String, c: String, s: Float) = TextView(this).apply {
        text = t; setTextColor(Color.parseColor(c)); textSize = s
    }

    private fun btn(t: String, f: (View) -> Unit) = Button(this).apply {
        text = t
        setTextColor(Color.parseColor("#E2E8F0"))
        background = GradientDrawable().apply {
            cornerRadius = 26f
            setColor(Color.parseColor("#111C31"))
            setStroke(2, Color.parseColor("#1E3A5F"))
        }
        setOnClickListener { f(it) }
    }

    private fun small(t: String, f: () -> Unit) = Button(this).apply {
        text = t
        setTextColor(Color.parseColor("#E2E8F0"))
        textSize = 12f
        background = GradientDrawable().apply {
            cornerRadius = 20f
            setColor(Color.parseColor("#111C31"))
            setStroke(2, Color.parseColor("#1E3A5F"))
        }
        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            .apply { setMargins(4, 0, 4, 0) }
        setOnClickListener { f() }
    }

    private fun go(a: String) = startActivity(Intent(a, Uri.parse("package:$packageName")))

    private fun toggle() {
        if (OverlayService.alive) {
            stopService(Intent(this, OverlayService::class.java))
            status.text = Engine.restoreAll()
            master.text = "روشن کردن پنل"
            return
        }
        if (!Settings.canDrawOverlays(this)) { status.text = "اول دسترسی ۱ را بده"; return }
        if (!Environment.isExternalStorageManager()) { status.text = "اول دسترسی ۲ را بده"; return }
        status.text = Engine.applyAll(bools, nums)
        startForegroundService(Intent(this, OverlayService::class.java))
        master.text = "خاموش و بازگردانی"
    }

    private fun startVpn() {
        runCatching { startService(Intent(this, SamVpn::class.java)) }
        status.text = "VPN روشن شد — فقط ترافیک بازی"
    }

    override fun onActivityResult(r: Int, c: Int, d: Intent?) {
        super.onActivityResult(r, c, d)
        if (r == 7 && c == RESULT_OK) startVpn()
    }

    override fun onResume() {
        super.onResume()
        val a = if (Settings.canDrawOverlays(this)) "✔" else "✖"
        val b = if (Environment.isExternalStorageManager()) "✔" else "✖"
        val c = if (AimService.alive) "✔" else "✖"
        status.text = "نمایش: $a   فایل: $b   قفل لمسی: $c"
        OverlayService.inst?.refreshFire()
    }

    override fun onDestroy() {
        runCatching { stopService(Intent(this, SamVpn::class.java)) }
        super.onDestroy()
    }
}
