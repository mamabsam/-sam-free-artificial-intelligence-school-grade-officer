package ir.sam.aim

import org.json.JSONObject
import java.io.File

object Engine {

    val PKGS = listOf("com.dts.freefireth", "com.dts.freefiremax")
    private const val BAK = ".sam.bak"

    data class Opt(val key: String, val label: String)
    data class Num(val key: String, val label: String, val min: Int, val max: Int, val def: Int)

    val OPTS = listOf(
        Opt("AimAssist", "قفل کمک نشانه"),
        Opt("AimPrecision", "دقت نشانه"),
        Opt("HeadshotAssist", "کمک هدشات"),
        Opt("HeadshotPriority", "اولویت سر"),
        Opt("AimLockHead", "قفل روی سر"),
        Opt("AimSnapHead", "اسنپ روی سر"),
        Opt("AutoAim", "نشانه‌گیری خودکار"),
        Opt("AimSticky", "چسبندگی روی هدف"),
        Opt("AimTapFire", "شلیک تک‌ضربه‌ای"),
        Opt("AimVerticalBias", "تصحیح عمودی"),
        Opt("AimHorizontalBias", "تصحیح افقی"),
        Opt("AimRecoilDamp", "میرایی لگد"),
        Opt("AimScopeBoost", "تقویت در اسکوپ"),
        Opt("AimHipBoost", "تقویت در شلیک کمری"),
        Opt("HitBoxHead", "هیت‌باکس سر"),
        Opt("BulletStraight", "تیر مستقیم"),
        Opt("SpreadZero", "حذف پخش گلوله"),
        Opt("RecoilZero", "حذف لگد"),
        Opt("NoBulletDrop", "حذف افت گلوله"),
        Opt("ScopeSwayZero", "حذف لرزش اسکوپ"),
        Opt("ScopeAssist", "کمک اسکوپ"),
        Opt("SniperSteady", "تثبیت اسنایپر"),
        Opt("ShotgunSpreadTight", "جمع‌کردن ساچمه"),
        Opt("KnifeLunge", "جهش چاقو"),
        Opt("HighFPS", "FPS بالا"),
        Opt("GraphicsSmooth", "گرافیک روان")
    )

    val NUMS = listOf(
        Num("AimAssistStrength", "قدرت قفل", 60, 100, 100),
        Num("AimFOV", "زاویه‌ی مخروط", 40, 130, 115),
        Num("AimSmoothness", "نرمی حرکت", 0, 60, 2),
        Num("AimAssistRange", "برد قفل", 60, 260, 220),
        Num("AimHeadOffset", "ارتفاع نقطه‌ی قفل", 0, 100, 90),
        Num("AimSnapUpBias", "تمایل مخروط به بالا", 0, 100, 100),
        Num("AimConeUp", "بالا بردن مخروط", 0, 100, 100),
        Num("HeadZoneScale", "بزرگی ناحیه‌ی سر", 150, 400, 320),
        Num("HeadHitBoxScale", "بزرگی هیت‌باکس سر", 150, 400, 340),
        Num("BulletSpreadScale", "کاهش پخش تیر", 0, 100, 92),
        Num("BulletStraightness", "مستقیمی تیر", 0, 100, 100),
        Num("RecoilControl", "کنترل لگد", 0, 100, 100),
        Num("HeadPriorityWeight", "وزن اولویت سر", 60, 100, 100),
        Num("SnapSpeed", "سرعت اسنپ", 60, 100, 100),
        Num("AimSensitivity", "حساسیت نشانه", 50, 100, 100),
        Num("FireSensitivity", "حساسیت شلیک", 50, 100, 100),
        Num("DragSensitivity", "حساسیت کشیدن", 50, 100, 100),
        Num("ScopeSensitivity", "حساسیت اسکوپ", 50, 100, 75),
        Num("FreeLookSensitivity", "حساسیت نگاه آزاد", 50, 100, 100),
        Num("GyroSensitivity", "حساسیت ژیرو", 0, 100, 100),
        Num("DPI", "DPI", 50, 120, 100)
    )

    val PROFILES: List<Pair<String, (MutableMap<String, Int>) -> Unit>> = listOf(
        "هدشات" to { m ->
            m["AimAssistStrength"] = 100; m["AimFOV"] = 108; m["AimSmoothness"] = 0
            m["AimHeadOffset"] = 100; m["AimSnapUpBias"] = 100; m["AimConeUp"] = 100
            m["HeadZoneScale"] = 400; m["HeadHitBoxScale"] = 400
            m["AimAssistRange"] = 260; m["SnapSpeed"] = 100
            m["BulletSpreadScale"] = 100; m["RecoilControl"] = 100
        },
        "نزدیک" to { m ->
            m["AimAssistStrength"] = 100; m["AimFOV"] = 130; m["AimSmoothness"] = 0
            m["AimHeadOffset"] = 75; m["AimSnapUpBias"] = 92; m["AimConeUp"] = 85
            m["HeadZoneScale"] = 360; m["HeadHitBoxScale"] = 380
            m["AimAssistRange"] = 120; m["SnapSpeed"] = 100; m["RecoilControl"] = 100
        },
        "متوسط" to { m ->
            m["AimAssistStrength"] = 100; m["AimFOV"] = 100; m["AimSmoothness"] = 4
            m["AimHeadOffset"] = 95; m["AimSnapUpBias"] = 100; m["AimConeUp"] = 100
            m["HeadZoneScale"] = 340; m["HeadHitBoxScale"] = 360
            m["AimAssistRange"] = 200; m["BulletSpreadScale"] = 95
        },
        "دور" to { m ->
            m["AimAssistStrength"] = 100; m["AimFOV"] = 62; m["AimSmoothness"] = 14
            m["AimHeadOffset"] = 100; m["AimSnapUpBias"] = 100; m["AimConeUp"] = 100
            m["HeadZoneScale"] = 380; m["HeadHitBoxScale"] = 400
            m["AimAssistRange"] = 260; m["ScopeSensitivity"] = 64
            m["SnapSpeed"] = 92; m["BulletSpreadScale"] = 100
        },
        "تعادل" to { m ->
            m["AimAssistStrength"] = 92; m["AimFOV"] = 92; m["AimSmoothness"] = 10
            m["AimHeadOffset"] = 88; m["AimSnapUpBias"] = 88; m["AimConeUp"] = 85
            m["HeadZoneScale"] = 240; m["HeadHitBoxScale"] = 260
            m["AimAssistRange"] = 170
        }
    )

    private val GUNS = "AK SCAR M4A1 GROZA PARAFAL UMP MP40 P90 M1014 M1887 AWM KAR98K".split(" ")
    private val PER_GUN = "AimAssist AimAssistStrength AimSnap AimSnapHead AimHeadBias AimFOV AimRange AimSticky".split(" ")
    private val CLASSES = "AR SMG LMG SNIPER SHOTGUN PISTOL KNIFE MELEE THROWABLE LAUNCHER CROSSBOW SPECIAL".split(" ")
    private val PER_CLASS = "AimAssist AimAssistStrength AimSnapHead AimHeadBias AimVerticalBias AimFOV AimRange HeadZoneScale HeadHitBoxScale HitBoxHead SnapSpeed RecoilControl SpreadTight BulletStraight".split(" ")

    private val GLOBALS = (
        "AimSnapBone AimSnapTarget AimSnapHeight AimSnapUpBias AimConeUp AimConeWidth " +
            "AimConeDepth HeadZoneScale HeadHitBoxScale HitZoneHead HeadPriorityWeight " +
            "HeadshotPriority HeadshotAssist AimLockHead AimPrecisionLock AimAssist " +
            "AimAssistStrength AimAssistRange AimFOV AimSmoothness AimRecoilDamp AimScopeBoost " +
            "AimHipBoost AimTapFire AimSticky AimVerticalBias AimHorizontalBias AimFollowSpeed " +
            "AutoAim TrackSpeed SnapSpeed RecoilControl SpreadTight BulletStraight " +
            "BulletSpreadScale BulletStraightness NoBulletDrop ScopeSwayZero ScopeAssist " +
            "SniperSteady KnifeLunge ShotgunSpreadTight HighFPS GraphicsSmooth Sensitivity " +
            "AimSensitivity FireSensitivity DragSensitivity ScopeSensitivity " +
            "FreeLookSensitivity DPI GyroSensitivity FrameRateLimit ShadowQuality " +
            "TextureQuality AntiAlias RenderScale PingOptimize NetTickRate HitRegPriority " +
            "BulletTrace CrosshairRedBoost RedCrossRange RedCrossSensitivity"
        ).split(" ")

    val BULK: List<String> = buildList {
        for (g in GUNS) for (p in PER_GUN) add("${p}_$g")
        for (c in CLASSES) for (p in PER_CLASS) add("${p}_$c")
        addAll(GLOBALS)
    }.distinct()

    private val NUMWORD = "Strength FOV Smoothness Range Sensitivity Bias Scale Weight Speed Offset Damp Control Quality Limit Rate Width Depth Straight".split(" ")

    private fun roots() =
        PKGS.map { File("/sdcard/Android/data/$it/files") }.filter { it.isDirectory }

    fun applyAll(bools: Map<String, Boolean>, nums: Map<String, Int>): String {
        val roots = roots()
        if (roots.isEmpty()) return "پوشه بازی پیدا نشد — بازی نصب نیست یا دسترسی فایل ندادی"

        val p = JSONObject()
        for (k in BULK) p.put(k, if (NUMWORD.any { k.contains(it) }) 100 else true)
        for (o in OPTS) p.put(o.key, bools[o.key] ?: true)
        for (n in NUMS) p.put(n.key, nums[n.key] ?: n.def)

        val out = StringBuilder()
        for (r in roots) {
            val f = File(r, "setting.json")
            try {
                val bak = File(r, "setting.json$BAK")
                if (f.exists() && !bak.exists()) f.copyTo(bak, overwrite = true)
                val base = if (f.exists() && f.length() > 0) {
                    try { JSONObject(f.readText()) } catch (e: Exception) {
                        out.append("✖ فایل نامعتبر\n"); continue
                    }
                } else JSONObject()
                val it = p.keys()
                while (it.hasNext()) { val k = it.next(); base.put(k, p.get(k)) }
                f.writeText(base.toString(2))
                out.append("✔ ${r.parentFile?.parentFile?.name} — ${p.length()} کلید\n")
            } catch (e: Exception) { out.append("✖ ${e.message}\n") }
        }
        return out.toString()
    }

    fun restoreAll(): String {
        val out = StringBuilder()
        for (r in roots()) {
            val f = File(r, "setting.json")
            val bak = File(r, "setting.json$BAK")
            try {
                if (bak.exists()) {
                    bak.copyTo(f, overwrite = true); bak.delete()
                    out.append("✔ ${r.parentFile?.parentFile?.name} برگشت\n")
                }
            } catch (e: Exception) { out.append("✖ ${e.message}\n") }
        }
        return if (out.isEmpty()) "چیزی برای بازگردانی نبود" else out.toString()
    }
}
